package com.android.purebilibili.feature.settings

import android.app.Application
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.android.purebilibili.core.store.AccountSessionIdentity
import com.android.purebilibili.core.store.TokenManager
import kotlinx.coroutines.flow.combine
import java.net.Proxy
import java.io.File
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.android.purebilibili.core.network.NetworkModule
import com.android.purebilibili.core.network.buildAppDns
import com.android.purebilibili.core.store.SessionStorageCipher
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.CookieJar
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response

internal data class SettingsAssistantModelConfig(
    val identity: AccountSessionIdentity,
    val endpoint: String = AssistantProvider.DEEPSEEK.endpoint,
    val model: String = AssistantProvider.DEEPSEEK.defaultModel,
    val hasApiKey: Boolean = false,
    val revision: Long = 0,
)

private object AssistantStorage {
    @Volatile private var instance: androidx.datastore.core.DataStore<Preferences>? = null

    fun get(app: Application) = instance ?: synchronized(this) {
        instance ?: PreferenceDataStoreFactory.create {
            File(app.noBackupFilesDir, "settings_assistant.preferences_pb")
        }.also { instance = it }
    }
}

internal class SettingsAssistantStore(private val identity: AccountSessionIdentity) {
    private fun checkSession() {
        if (TokenManager.accountIdentity.value != identity) throw kotlinx.coroutines.CancellationException()
    }

    private val scope = identity.mid?.toString() ?: "guest"
    private val endpointKey = stringPreferencesKey("endpoint_$scope")
    private val modelKey = stringPreferencesKey("model_$scope")
    private val apiKeyKey = stringPreferencesKey("api_key_$scope")
    private val revisionKey = longPreferencesKey("revision_$scope")

    companion object {
        fun configFlow(context: Application) = combine(
            TokenManager.accountIdentity, AssistantStorage.get(context).data,
        ) { identity, prefs ->
            SettingsAssistantStore(identity).readConfig(prefs)
        }.distinctUntilChanged().flowOn(Dispatchers.IO)

        private val jsonMediaType = "application/json".toMediaType()

        private val client by lazy {
            OkHttpClient.Builder()
                .cookieJar(CookieJar.NO_COOKIES)
                .proxySelector(NetworkModule.buildAppProxySelector())
                .dns(buildAppDns())
                .followRedirects(false)
                .followSslRedirects(false)
                .retryOnConnectionFailure(false)
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(60, TimeUnit.SECONDS)
                .callTimeout(3, TimeUnit.MINUTES)
                .build()
        }

        private val pingClient by lazy {
            client.newBuilder()
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(20, TimeUnit.SECONDS)
                .callTimeout(25, TimeUnit.SECONDS)
                .build()
        }

        private val loopbackClient by lazy {
            client.newBuilder().proxy(Proxy.NO_PROXY).dns(object : okhttp3.Dns {
                override fun lookup(hostname: String): List<java.net.InetAddress> {
                    if (!isLocalAssistantHost(hostname)) throw java.net.UnknownHostException()
                    val address = if (hostname == "localhost") "127.0.0.1" else hostname
                    return listOf(java.net.InetAddress.getByName(address))
                }
            }).build()
        }

        private fun transport(target: String, ping: Boolean = false): OkHttpClient {
            if (!isLocalHttpEndpoint(target)) return if (ping) pingClient else client
            return if (ping) loopbackClient.newBuilder().callTimeout(25, TimeUnit.SECONDS).build() else loopbackClient
        }
    }

    private fun Preferences.config() = SettingsAssistantModelConfig(
        identity = identity,
        endpoint = this[endpointKey].orEmpty().ifBlank { AssistantProvider.DEEPSEEK.endpoint },
        model = this[modelKey].orEmpty().ifBlank { AssistantProvider.DEEPSEEK.defaultModel },
        hasApiKey = !this[apiKeyKey].isNullOrBlank(),
        revision = this[revisionKey] ?: 0L,
    )

    private fun readConfig(prefs: Preferences) = prefs.config().copy(hasApiKey = prefs.key().isNotBlank())

    private fun Preferences.key(): String = this[apiKeyKey]?.takeIf { it.startsWith("v1:") }
        ?.let(SessionStorageCipher::decrypt).orEmpty()

    suspend fun save(context: Application, endpoint: String, model: String, apiKey: String): SettingsAssistantModelConfig {
        val target = validateAssistantEndpoint(endpoint)
        val trimmedModel = model.trim()
        if (trimmedModel.isBlank()) throw AssistantConfigException(AssistantConfigErrorKind.EMPTY_MODEL)
        val trimmedKey = apiKey.trim()
        val encrypted = if (trimmedKey.isBlank()) {
            null
        } else {
            SessionStorageCipher.encrypt(trimmedKey)
                ?: throw AssistantConfigException(AssistantConfigErrorKind.KEYSTORE_FAILED)
        }
        return AssistantStorage.get(context).edit { prefs ->
            checkSession()
            val previous = prefs.config()
            if (encrypted == null) {
                if (previous.endpoint != target || prefs.key().isBlank()) {
                    throw AssistantConfigException(AssistantConfigErrorKind.EMPTY_KEY)
                }
            } else {
                prefs[apiKeyKey] = encrypted
            }
            if (encrypted != null || previous.endpoint != target || previous.model != trimmedModel) {
                prefs[revisionKey] = previous.revision + 1
            }
            prefs[endpointKey] = target
            prefs[modelKey] = trimmedModel
        }.config()
    }

    suspend fun clearApiKey(context: Application): SettingsAssistantModelConfig =
        withContext(Dispatchers.IO) {
            AssistantStorage.get(context).edit { prefs ->
                checkSession()
                val previous = prefs.config()
                prefs.remove(apiKeyKey)
                prefs[revisionKey] = previous.revision + 1
            }.config().copy(hasApiKey = false)
        }

    private suspend fun resolveKeyForAction(
        context: Application,
        targetEndpoint: String,
        inlineKey: String,
    ): String = inlineKey.trim().ifBlank {
        val prefs = AssistantStorage.get(context).data.first()
        if (prefs.config().endpoint != targetEndpoint) {
            throw AssistantConfigException(AssistantConfigErrorKind.EMPTY_KEY)
        }
        prefs.key()
    }.also {
        if (it.isBlank()) throw AssistantConfigException(AssistantConfigErrorKind.EMPTY_KEY)
    }

    suspend fun fetchModels(
        context: Application,
        endpoint: String,
        apiKey: String,
    ): List<String> = withContext(Dispatchers.IO) {
        val target = validateAssistantEndpoint(endpoint)
        val modelsUrl = resolveAssistantModelsEndpoint(target)
        val key = resolveKeyForAction(context, target, apiKey)
        val requestBuilder = Request.Builder()
            .url(modelsUrl)
            .header("Authorization", "Bearer $key")
            .header("Accept", "application/json")
        if (modelsUrl.startsWith("https://api.anthropic.com/")) {
            requestBuilder.header("x-api-key", key)
            requestBuilder.header("anthropic-version", "2023-06-01")
        }
        val request = requestBuilder.get().build()
        checkSession()
        transport(target, ping = true).newCall(request).awaitModels()
    }

    suspend fun testConnection(
        context: Application,
        endpoint: String,
        model: String,
        apiKey: String,
    ): Unit = withContext(Dispatchers.IO) {
        val target = validateAssistantEndpoint(endpoint)
        val trimmedModel = model.trim()
        if (trimmedModel.isBlank()) throw AssistantConfigException(AssistantConfigErrorKind.EMPTY_MODEL)
        val key = resolveKeyForAction(context, target, apiKey)
        val body = assistantPingRequestBody(trimmedModel)
        val request = Request.Builder()
            .url(target)
            .header("Authorization", "Bearer $key")
            .header("Accept", "application/json")
            .post(body.toString().toRequestBody(jsonMediaType))
            .build()
        checkSession()
        transport(target, ping = true).newCall(request).awaitPing()
    }

    suspend fun ask(
        context: Application,
        config: SettingsAssistantModelConfig,
        question: String,
        history: List<AssistantTurn>,
        entries: List<SettingsAssistantContextEntry>,
        pluginSummary: String = "",
        current: () -> Boolean,
        onReasoning: () -> Unit,
        onText: (String) -> Unit,
    ): AssistantResponse = withContext(Dispatchers.IO) {
        val prefs = AssistantStorage.get(context).data.first()
        check(prefs.config() == config && current())
        val key = prefs.key()
        if (key.isBlank()) throw AssistantConfigException(AssistantConfigErrorKind.EMPTY_KEY)
        require(!containsAssistantSecret(question, history, entries, pluginSummary))
        val target = validateAssistantEndpoint(config.endpoint)
        val body = assistantRequestBody(config.model, question, history, entries, pluginSummary)
        val request = Request.Builder()
            .url(target)
            .header("Authorization", "Bearer $key")
            .header("Accept", "text/event-stream, application/json")
            .post(body.toString().toRequestBody(jsonMediaType))
            .build()
        val call = transport(target).newCall(request)
        checkSession()
        check(current())
        call.awaitAnswer(onReasoning, onText)
    }
}

private const val MAX_MODELS_RESPONSE_BYTES = 512L * 1024

private suspend fun Call.awaitModels(): List<String> =
    suspendCancellableCoroutine { continuation ->
        continuation.invokeOnCancellation { cancel() }
        enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (continuation.isActive) continuation.resumeWithException(e)
            }

            override fun onResponse(call: Call, response: Response) {
                val models = try {
                    response.use {
                        if (!it.isSuccessful) throw AssistantHttpError(it.code)
                        val source = it.body.source()
                        if (source.request(MAX_MODELS_RESPONSE_BYTES + 1)) {
                            throw IOException("Oversized models response")
                        }
                        parseAssistantModelsResponse(source.readUtf8())
                    }
                } catch (error: Exception) {
                    if (continuation.isActive) continuation.resumeWithException(error)
                    return
                }
                if (continuation.isActive) continuation.resume(models)
            }
        })
    }

private suspend fun Call.awaitPing(): Unit =
    suspendCancellableCoroutine { continuation ->
        continuation.invokeOnCancellation { cancel() }
        enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (continuation.isActive) continuation.resumeWithException(e)
            }

            override fun onResponse(call: Call, response: Response) {
                try {
                    response.use {
                        if (!it.isSuccessful) throw AssistantHttpError(it.code)
                    }
                } catch (error: Exception) {
                    if (continuation.isActive) continuation.resumeWithException(error)
                    return
                }
                if (continuation.isActive) continuation.resume(Unit)
            }
        })
    }

private suspend fun Call.awaitAnswer(
    onReasoning: () -> Unit,
    onText: (String) -> Unit,
): AssistantResponse =
    suspendCancellableCoroutine { continuation ->
        continuation.invokeOnCancellation { cancel() }
        enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (continuation.isActive) continuation.resumeWithException(e)
            }

            override fun onResponse(call: Call, response: Response) {
                val answer = try {
                    response.use {
                        if (!it.isSuccessful) throw AssistantHttpError(it.code)
                        readAssistantResponse(
                            source = it.body.source(),
                            isJson = it.body.contentType()?.subtype == "json",
                            onReasoning = { if (continuation.isActive) onReasoning() },
                            onText = { partial -> if (continuation.isActive) onText(partial) },
                        )
                    }
                } catch (error: Exception) {
                    if (continuation.isActive) continuation.resumeWithException(error)
                    return
                }
                if (continuation.isActive) continuation.resume(answer)
            }
        })
    }
