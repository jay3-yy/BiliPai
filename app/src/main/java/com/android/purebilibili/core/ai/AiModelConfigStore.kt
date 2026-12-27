package com.android.purebilibili.core.ai

import android.app.Application
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.android.purebilibili.core.network.NetworkModule
import com.android.purebilibili.core.network.buildAppDns
import com.android.purebilibili.core.store.AccountSessionIdentity
import com.android.purebilibili.core.store.SessionStorageCipher
import com.android.purebilibili.core.store.TokenManager
import java.io.File
import java.io.IOException
import java.net.Proxy
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import okhttp3.Call
import okhttp3.Callback
import okhttp3.CookieJar
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response

internal data class AiSharedModelConfig(
    val identity: AccountSessionIdentity,
    val endpoint: String = AiModelProvider.DEEPSEEK.endpoint,
    val model: String = AiModelProvider.DEEPSEEK.defaultModel,
    val hasApiKey: Boolean = false,
    val revision: Long = 0,
    val provider: AiModelProvider = AiModelProvider.forEndpoint(endpoint),
    val customSystemPrompt: String = "",
    val reasoningEffort: AiReasoningEffort = AiReasoningEffort.AUTO,
    val temperaturePreset: AiTemperaturePreset = AiTemperaturePreset.DEFAULT,
) {
    /** 公网 HTTPS 必须配置密钥；本地回环 HTTP（Ollama / llama.cpp 等）允许免密钥直接可用。 */
    val isReady: Boolean
        get() = hasApiKey || !requiresApiKeyForEndpoint(endpoint)
}

internal data class AiProviderSlotSnapshot(
    val provider: AiModelProvider,
    val endpoint: String,
    val model: String,
    val hasApiKey: Boolean,
    val isActive: Boolean,
) {
    val isReady: Boolean
        get() = hasApiKey || (endpoint.isNotBlank() && !requiresApiKeyForEndpoint(endpoint))

    val isCustomEndpoint: Boolean
        get() = provider != AiModelProvider.CUSTOM &&
            endpoint.isNotBlank() &&
            endpoint != provider.endpoint
}

internal data class AiSceneAuthorization(
    val identity: AccountSessionIdentity,
    val scene: AiSceneId,
    val granted: Boolean = false,
    val authorizedEndpoint: String = "",
    val consentVersion: Long = 0L,
) {
    fun isValidFor(config: AiSharedModelConfig): Boolean =
        granted &&
            identity == config.identity &&
            config.isReady &&
            authorizedEndpoint.isNotBlank() &&
            authorizedEndpoint == config.endpoint
}

/**
 * 复用 `noBackupFilesDir/settings_assistant.preferences_pb` 的单一 DataStore 实例，
 * 保留原有键名、`v1:` 密文与 `revision`，无需复制或重加密，回退兼容旧版本。
 */
private object AiSharedModelStorage {
    @Volatile
    private var instance: DataStore<Preferences>? = null

    fun get(app: Application): DataStore<Preferences> = instance ?: synchronized(this) {
        instance ?: PreferenceDataStoreFactory.create {
            File(app.noBackupFilesDir, "settings_assistant.preferences_pb")
        }.also { instance = it }
    }
}

internal class AiModelConfigStore(private val identity: AccountSessionIdentity) {
    private fun checkSession() {
        if (TokenManager.accountIdentity.value != identity) throw CancellationException()
    }

    private val scope = identity.mid?.toString() ?: "guest"
    private val endpointKey = stringPreferencesKey("endpoint_$scope")
    private val modelKey = stringPreferencesKey("model_$scope")
    private val apiKeyKey = stringPreferencesKey("api_key_$scope")
    private val revisionKey = longPreferencesKey("revision_$scope")
    private val activeProviderKey = stringPreferencesKey("active_provider_$scope")
    private val slotSchemaVersionKey = intPreferencesKey("slot_schema_ver_$scope")
    private val customSystemPromptKey = stringPreferencesKey("custom_system_prompt_$scope")
    private val reasoningEffortKey = stringPreferencesKey("reasoning_effort_$scope")
    private val temperaturePresetKey = stringPreferencesKey("temperature_preset_$scope")

    private fun slotEndpointKey(provider: AiModelProvider) =
        stringPreferencesKey("slot_${provider.name.lowercase()}_endpoint_$scope")

    private fun slotModelKey(provider: AiModelProvider) =
        stringPreferencesKey("slot_${provider.name.lowercase()}_model_$scope")

    private fun slotApiKeyKey(provider: AiModelProvider) =
        stringPreferencesKey("slot_${provider.name.lowercase()}_api_key_$scope")

    private fun sceneGrantedKey(scene: AiSceneId) =
        booleanPreferencesKey("scene_auth_${scene.storageKey}_$scope")

    private fun sceneEndpointKey(scene: AiSceneId) =
        stringPreferencesKey("scene_auth_endpoint_${scene.storageKey}_$scope")

    private fun sceneVersionKey(scene: AiSceneId) =
        longPreferencesKey("scene_auth_rev_${scene.storageKey}_$scope")

    companion object {
        fun configFlow(context: Application): Flow<AiSharedModelConfig> = combine(
            TokenManager.accountIdentity,
            AiSharedModelStorage.get(context).data,
        ) { identity, prefs ->
            AiModelConfigStore(identity).readConfig(prefs)
        }.distinctUntilChanged().flowOn(Dispatchers.IO)

        fun slotsFlow(
            context: Application,
        ): Flow<Pair<AiSharedModelConfig, Map<AiModelProvider, AiProviderSlotSnapshot>>> = combine(
            TokenManager.accountIdentity,
            AiSharedModelStorage.get(context).data,
        ) { identity, prefs ->
            val store = AiModelConfigStore(identity)
            val active = store.readConfig(prefs)
            active to store.readProviderSlots(prefs, active)
        }.distinctUntilChanged().flowOn(Dispatchers.IO)

        // 配置与授权必须来自同一份偏好快照，避免混用两个版本或两个账号。
        fun sceneAccessFlow(
            context: Application,
            scene: AiSceneId,
        ): Flow<Pair<AiSharedModelConfig, AiSceneAuthorization>> = combine(
            TokenManager.accountIdentity,
            AiSharedModelStorage.get(context).data,
        ) { identity, prefs ->
            val store = AiModelConfigStore(identity)
            val config = store.readConfig(prefs)
            config to store.readSceneAuthorization(prefs, scene, config)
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
                    if (!isLocalAiHost(hostname)) throw java.net.UnknownHostException()
                    val address = if (hostname == "localhost") "127.0.0.1" else hostname
                    return listOf(java.net.InetAddress.getByName(address))
                }
            }).build()
        }

        private fun transport(target: String, ping: Boolean = false): OkHttpClient {
            if (!isLocalAiHttpEndpoint(target)) return if (ping) pingClient else client
            return if (ping) {
                loopbackClient.newBuilder().callTimeout(25, TimeUnit.SECONDS).build()
            } else {
                loopbackClient
            }
        }
    }

    private fun Preferences.resolveActiveProvider(endpoint: String): AiModelProvider {
        val raw = this[activeProviderKey]
        val parsed = raw?.let { name -> AiModelProvider.entries.firstOrNull { it.name == name } }
        return parsed ?: AiModelProvider.forEndpoint(endpoint)
    }

    private fun Preferences.config(): AiSharedModelConfig {
        val ep = this[endpointKey].orEmpty().ifBlank { AiModelProvider.DEEPSEEK.endpoint }
        val mdl = this[modelKey].orEmpty().ifBlank { AiModelProvider.DEEPSEEK.defaultModel }
        val provider = resolveActiveProvider(ep)
        val effort = this[reasoningEffortKey]?.let { raw ->
            AiReasoningEffort.entries.firstOrNull { it.name == raw }
        } ?: AiReasoningEffort.AUTO
        val temp = this[temperaturePresetKey]?.let { raw ->
            AiTemperaturePreset.entries.firstOrNull { it.name == raw }
        } ?: AiTemperaturePreset.DEFAULT
        return AiSharedModelConfig(
            identity = identity,
            endpoint = ep,
            model = mdl,
            hasApiKey = !this[apiKeyKey].isNullOrBlank(),
            revision = this[revisionKey] ?: 0L,
            provider = provider,
            customSystemPrompt = this[customSystemPromptKey].orEmpty(),
            reasoningEffort = effort,
            temperaturePreset = temp,
        )
    }

    private fun readConfig(prefs: Preferences): AiSharedModelConfig =
        prefs.config().copy(hasApiKey = prefs.key().isNotBlank())

    private fun Preferences.slotKey(provider: AiModelProvider): String =
        this[slotApiKeyKey(provider)]?.takeIf { it.startsWith("v1:") }
            ?.let(SessionStorageCipher::decrypt).orEmpty()

    private fun readProviderSlots(
        prefs: Preferences,
        active: AiSharedModelConfig = readConfig(prefs),
    ): Map<AiModelProvider, AiProviderSlotSnapshot> = linkedMapOf<AiModelProvider, AiProviderSlotSnapshot>().apply {
        for (provider in AiModelProvider.entries) {
            val savedEp = prefs[slotEndpointKey(provider)].orEmpty()
            val savedModel = prefs[slotModelKey(provider)].orEmpty()
            val savedSlotKey = prefs.slotKey(provider)
            val useLegacyMirror = savedEp.isBlank() && active.provider == provider &&
                (prefs[endpointKey] != null || prefs[apiKeyKey] != null)
            val resolvedEndpoint = when {
                savedEp.isNotBlank() -> savedEp
                useLegacyMirror -> active.endpoint
                else -> provider.endpoint
            }
            val resolvedModel = when {
                savedModel.isNotBlank() -> savedModel
                useLegacyMirror -> active.model
                else -> provider.defaultModel
            }
            val hasKey = when {
                savedSlotKey.isNotBlank() -> true
                useLegacyMirror -> active.hasApiKey
                else -> false
            }
            put(
                provider,
                AiProviderSlotSnapshot(
                    provider = provider,
                    endpoint = resolvedEndpoint,
                    model = resolvedModel,
                    hasApiKey = hasKey,
                    isActive = active.provider == provider,
                )
            )
        }
    }

    private fun readSceneAuthorization(
        prefs: Preferences,
        scene: AiSceneId,
        currentConfig: AiSharedModelConfig = readConfig(prefs),
    ): AiSceneAuthorization {
        if (scene == AiSceneId.SETTINGS_ASSISTANT) {
            return AiSceneAuthorization(
                identity = identity,
                scene = scene,
                granted = true,
                authorizedEndpoint = currentConfig.endpoint,
                consentVersion = 1L,
            )
        }
        val granted = prefs[sceneGrantedKey(scene)] == true
        val authorizedEndpoint = prefs[sceneEndpointKey(scene)].orEmpty()
        val version = prefs[sceneVersionKey(scene)] ?: 0L
        return AiSceneAuthorization(
            identity = identity,
            scene = scene,
            granted = granted && authorizedEndpoint == currentConfig.endpoint && currentConfig.isReady,
            authorizedEndpoint = authorizedEndpoint,
            consentVersion = version,
        )
    }

    private fun Preferences.key(): String = this[apiKeyKey]?.takeIf { it.startsWith("v1:") }
        ?.let(SessionStorageCipher::decrypt).orEmpty()

    suspend fun save(
        context: Application,
        endpoint: String,
        model: String,
        apiKey: String,
    ): AiSharedModelConfig {
        val target = normalizeAiChatEndpoint(endpoint)
        return saveForProvider(
            context = context,
            provider = AiModelProvider.forEndpoint(target),
            endpoint = target,
            model = model,
            apiKey = apiKey,
        )
    }

    /**
     * 按服务商分槽保存配置；当 [activate] 为 true 时同时设为当前激活配置并镜像到原有单槽键（`endpoint_$scope` 等），
     * 保证版本回退可继续读取。当 [activate] 为 false 时仅加入该服务商配置槽位，不影响当前激活路由。
     * 变更端点时绝不向新地址转发旧密钥；本地回环 HTTP 允许免填密钥。
     */
    suspend fun saveForProvider(
        context: Application,
        provider: AiModelProvider,
        endpoint: String,
        model: String,
        apiKey: String,
        activate: Boolean = true,
    ): AiSharedModelConfig {
        val target = normalizeAiChatEndpoint(endpoint)
        val trimmedModel = model.trim()
        if (trimmedModel.isBlank()) throw AiConfigException(AiConfigErrorKind.EMPTY_MODEL)
        val trimmedKey = apiKey.trim()
        val encrypted = if (trimmedKey.isBlank()) {
            null
        } else {
            SessionStorageCipher.encrypt(trimmedKey)
                ?: throw AiConfigException(AiConfigErrorKind.KEYSTORE_FAILED)
        }
        val needsKey = requiresApiKeyForEndpoint(target)
        return AiSharedModelStorage.get(context).edit { prefs ->
            checkSession()
            val previousActive = prefs.config()
            val existingSlotEndpoint = prefs[slotEndpointKey(provider)].orEmpty().ifBlank {
                if (previousActive.provider == provider) previousActive.endpoint else ""
            }
            val existingSlotEncrypted = prefs[slotApiKeyKey(provider)]
                ?: if (previousActive.provider == provider) prefs[apiKeyKey] else null
            val existingSlotDecrypted = existingSlotEncrypted?.takeIf { it.startsWith("v1:") }
                ?.let(SessionStorageCipher::decrypt).orEmpty()

            val effectiveEncrypted: String? = when {
                encrypted != null -> encrypted
                existingSlotEndpoint == target && existingSlotDecrypted.isNotBlank() -> existingSlotEncrypted
                !needsKey -> null
                else -> throw AiConfigException(AiConfigErrorKind.EMPTY_KEY)
            }

            // 写入独立槽位与版本字段（向后兼容旧版读取）
            prefs[slotSchemaVersionKey] = 2
            prefs[slotEndpointKey(provider)] = target
            prefs[slotModelKey(provider)] = trimmedModel
            if (effectiveEncrypted != null) {
                prefs[slotApiKeyKey(provider)] = effectiveEncrypted
            } else {
                prefs.remove(slotApiKeyKey(provider))
            }

            if (activate || previousActive.provider == provider) {
                prefs[activeProviderKey] = provider.name
                // 同步镜像到既有激活键，保证所有消费方与回退版本完全兼容
                val previousKeyText = prefs.key()
                val nextKeyText = effectiveEncrypted?.takeIf { it.startsWith("v1:") }
                    ?.let(SessionStorageCipher::decrypt).orEmpty()
                if (effectiveEncrypted != null) {
                    prefs[apiKeyKey] = effectiveEncrypted
                } else {
                    prefs.remove(apiKeyKey)
                }
                if (previousKeyText != nextKeyText ||
                    previousActive.endpoint != target ||
                    previousActive.model != trimmedModel ||
                    previousActive.provider != provider
                ) {
                    prefs[revisionKey] = previousActive.revision + 1
                }
                // 端点变更后强制使伴读等扩展场景的旧端点授权失效，避免未确认即发送到新地址。
                if (previousActive.endpoint != target) {
                    for (scene in AiSceneId.entries) {
                        if (scene == AiSceneId.SETTINGS_ASSISTANT) continue
                        val prevRev = prefs[sceneVersionKey(scene)] ?: 0L
                        prefs[sceneGrantedKey(scene)] = false
                        prefs.remove(sceneEndpointKey(scene))
                        prefs[sceneVersionKey(scene)] = prevRev + 1L
                    }
                }
                prefs[endpointKey] = target
                prefs[modelKey] = trimmedModel
            }
        }.let(::readConfig)
    }

    /**
     * 同服务商下快速切换模型编号，不改动端点与密钥、不递增 revision，从而保留当前进行中的对话上下文。
     */
    suspend fun switchActiveModel(
        context: Application,
        model: String,
    ): AiSharedModelConfig = withContext(Dispatchers.IO) {
        val trimmedModel = model.trim()
        if (trimmedModel.isBlank()) throw AiConfigException(AiConfigErrorKind.EMPTY_MODEL)
        AiSharedModelStorage.get(context).edit { prefs ->
            checkSession()
            val active = prefs.config()
            prefs[modelKey] = trimmedModel
            prefs[slotModelKey(active.provider)] = trimmedModel
        }.let(::readConfig)
    }

    /**
     * 一键切换当前生效服务商（仅对已配置就绪的槽位生效，不修改其他槽位）。
     */
    suspend fun switchActiveProvider(
        context: Application,
        provider: AiModelProvider,
    ): AiSharedModelConfig = withContext(Dispatchers.IO) {
        val prefs = AiSharedModelStorage.get(context).data.first()
        checkSession()
        val slot = readProviderSlots(prefs)[provider]
            ?: throw AiConfigException(AiConfigErrorKind.EMPTY_KEY)
        if (!slot.isReady || slot.endpoint.isBlank() || slot.model.isBlank()) {
            throw AiConfigException(AiConfigErrorKind.EMPTY_KEY)
        }
        saveForProvider(
            context = context,
            provider = provider,
            endpoint = slot.endpoint,
            model = slot.model,
            apiKey = "",
            activate = true,
        )
    }

    suspend fun grantSceneAuthorization(
        context: Application,
        scene: AiSceneId,
        expectedConfig: AiSharedModelConfig,
    ): AiSceneAuthorization = withContext(Dispatchers.IO) {
        val normalized = normalizeAiChatEndpoint(expectedConfig.endpoint)
        AiSharedModelStorage.get(context).edit { prefs ->
            checkSession()
            val current = readConfig(prefs)
            if (current != expectedConfig || !current.isReady || current.endpoint != normalized) {
                throw AiConfigException(AiConfigErrorKind.EMPTY_KEY)
            }
            val prevVersion = prefs[sceneVersionKey(scene)] ?: 0L
            prefs[sceneGrantedKey(scene)] = true
            prefs[sceneEndpointKey(scene)] = normalized
            prefs[sceneVersionKey(scene)] = prevVersion + 1L
        }.let { readSceneAuthorization(it, scene) }
    }

    suspend fun revokeSceneAuthorization(
        context: Application,
        scene: AiSceneId,
    ): AiSceneAuthorization = withContext(Dispatchers.IO) {
        AiSharedModelStorage.get(context).edit { prefs ->
            checkSession()
            val prevVersion = prefs[sceneVersionKey(scene)] ?: 0L
            prefs[sceneGrantedKey(scene)] = false
            prefs.remove(sceneEndpointKey(scene))
            prefs[sceneVersionKey(scene)] = prevVersion + 1L
        }.let { readSceneAuthorization(it, scene) }
    }

    suspend fun saveCustomSystemPrompt(
        context: Application,
        prompt: String,
    ): AiSharedModelConfig = withContext(Dispatchers.IO) {
        val sanitized = prompt.trim().take(2000)
        if (sanitized.isNotEmpty() && containsSensitiveAiSecret(sanitized)) {
            throw IllegalArgumentException("自定义提示词不能包含 API Key、Cookie 或登录凭据")
        }
        checkSession()
        lateinit var updated: AiSharedModelConfig
        AiSharedModelStorage.get(context).edit { prefs ->
            checkSession()
            if (sanitized.isEmpty()) {
                prefs.remove(customSystemPromptKey)
            } else {
                prefs[customSystemPromptKey] = sanitized
            }
            updated = readConfig(prefs)
        }
        updated
    }

    suspend fun saveGenerationPrefs(
        context: Application,
        reasoningEffort: AiReasoningEffort,
        temperaturePreset: AiTemperaturePreset,
    ): AiSharedModelConfig = withContext(Dispatchers.IO) {
        checkSession()
        lateinit var updated: AiSharedModelConfig
        AiSharedModelStorage.get(context).edit { prefs ->
            checkSession()
            prefs[reasoningEffortKey] = reasoningEffort.name
            prefs[temperaturePresetKey] = temperaturePreset.name
            updated = readConfig(prefs)
        }
        updated
    }

    suspend fun listAffectedScenesForKeyClear(context: Application): List<AiSceneId> =
        withContext(Dispatchers.IO) {
            val prefs = AiSharedModelStorage.get(context).data.first()
            checkSession()
            val config = readConfig(prefs)
            buildList {
                add(AiSceneId.SETTINGS_ASSISTANT)
                for (scene in AiSceneId.entries) {
                    if (scene == AiSceneId.SETTINGS_ASSISTANT) continue
                    if (readSceneAuthorization(prefs, scene).isValidFor(config)) {
                        add(scene)
                    }
                }
            }
        }

    suspend fun clearApiKey(
        context: Application,
        provider: AiModelProvider? = null,
    ): AiSharedModelConfig =
        withContext(Dispatchers.IO) {
            var affectedActive = false
            val updated = AiSharedModelStorage.get(context).edit { prefs ->
                checkSession()
                val previous = prefs.config()
                val targetProvider = provider ?: previous.provider
                prefs.remove(slotApiKeyKey(targetProvider))
                if (provider == null || targetProvider == previous.provider) {
                    affectedActive = true
                    prefs.remove(apiKeyKey)
                    prefs[revisionKey] = previous.revision + 1
                    for (scene in AiSceneId.entries) {
                        if (scene == AiSceneId.SETTINGS_ASSISTANT) continue
                        val prevRev = prefs[sceneVersionKey(scene)] ?: 0L
                        prefs[sceneGrantedKey(scene)] = false
                        prefs.remove(sceneEndpointKey(scene))
                        prefs[sceneVersionKey(scene)] = prevRev + 1L
                    }
                }
            }.let(::readConfig)
            if (affectedActive) {
                AiSessionRuntime.onSharedKeyCleared()
            }
            updated
        }

    private suspend fun resolveKeyForAction(
        context: Application,
        targetEndpoint: String,
        inlineKey: String,
        provider: AiModelProvider? = null,
    ): String {
        val inline = inlineKey.trim()
        if (inline.isNotEmpty()) return inline
        val prefs = AiSharedModelStorage.get(context).data.first()
        val storedKey = if (provider != null) {
            val slotEp = prefs[slotEndpointKey(provider)].orEmpty()
            when {
                slotEp == targetEndpoint -> prefs.slotKey(provider)
                prefs.config().provider == provider && prefs.config().endpoint == targetEndpoint -> prefs.key()
                else -> ""
            }
        } else {
            if (prefs.config().endpoint == targetEndpoint) prefs.key() else ""
        }
        if (storedKey.isNotBlank()) return storedKey
        if (!requiresApiKeyForEndpoint(targetEndpoint)) return ""
        throw AiConfigException(AiConfigErrorKind.EMPTY_KEY)
    }

    suspend fun fetchModels(
        context: Application,
        endpoint: String,
        apiKey: String,
        provider: AiModelProvider? = null,
    ): List<String> = withContext(Dispatchers.IO) {
        val target = normalizeAiChatEndpoint(endpoint)
        val modelsUrl = resolveAiModelsEndpoint(target)
        val key = resolveKeyForAction(context, target, apiKey, provider)
        val requestBuilder = Request.Builder()
            .url(modelsUrl)
            .header("Accept", "application/json")
        if (key.isNotBlank()) {
            requestBuilder.header("Authorization", "Bearer $key")
            if (modelsUrl.startsWith("https://api.anthropic.com/")) {
                requestBuilder.header("x-api-key", key)
                requestBuilder.header("anthropic-version", "2023-06-01")
            }
        }
        val request = requestBuilder.get().build()
        checkSession()
        val metadataList = transport(target, ping = true).newCall(request).awaitModelsWithMetadata()
        AiModelMetadataCache.putAll(target, metadataList)
        metadataList.map { it.id }
    }

    suspend fun testConnection(
        context: Application,
        endpoint: String,
        model: String,
        apiKey: String,
        provider: AiModelProvider? = null,
    ): Unit = withContext(Dispatchers.IO) {
        val target = normalizeAiChatEndpoint(endpoint)
        val trimmedModel = model.trim()
        if (trimmedModel.isBlank()) throw AiConfigException(AiConfigErrorKind.EMPTY_MODEL)
        val key = resolveKeyForAction(context, target, apiKey, provider)
        val body = buildAiPingRequestBody(trimmedModel)
        val requestBuilder = Request.Builder()
            .url(target)
            .header("Accept", "application/json")
            .post(body.toString().toRequestBody(jsonMediaType))
        if (key.isNotBlank()) {
            requestBuilder.header("Authorization", "Bearer $key")
            if (target.startsWith("https://api.anthropic.com/")) {
                requestBuilder.header("x-api-key", key)
                requestBuilder.header("anthropic-version", "2023-06-01")
            }
        }
        checkSession()
        transport(target, ping = true).newCall(requestBuilder.build()).awaitPing()
    }

    suspend fun measureConnectionLatencyMs(
        context: Application,
        endpoint: String,
        model: String,
        apiKey: String,
        provider: AiModelProvider? = null,
    ): Long {
        val startNs = System.nanoTime()
        testConnection(context, endpoint, model, apiKey, provider)
        return ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
    }

    private suspend fun prepareChatCall(
        context: Application,
        config: AiSharedModelConfig,
        requestBody: JsonObject,
        authorization: AiSceneAuthorization?,
        current: () -> Boolean,
    ): Call {
        val prefs = AiSharedModelStorage.get(context).data.first()
        checkSession()
        check(readConfig(prefs) == config && current())
        if (authorization != null) {
            check(authorization.isValidFor(config) &&
                authorization == readSceneAuthorization(prefs, authorization.scene, config))
        }
        val target = normalizeAiChatEndpoint(config.endpoint)
        val key = prefs.key()
        if (key.isBlank() && requiresApiKeyForEndpoint(target)) {
            throw AiConfigException(AiConfigErrorKind.EMPTY_KEY)
        }
        val requestBuilder = Request.Builder()
            .url(target)
            .header("Accept", "text/event-stream, application/json")
            .header("Accept-Encoding", "identity")
            .header("Cache-Control", "no-cache")
            .post(requestBody.toString().toRequestBody(jsonMediaType))
        if (key.isNotBlank()) {
            requestBuilder.header("Authorization", "Bearer $key")
            if (target.startsWith("https://api.anthropic.com/")) {
                requestBuilder.header("x-api-key", key)
                requestBuilder.header("anthropic-version", "2023-06-01")
            }
        }
        val call = transport(target).newCall(requestBuilder.build())
        checkSession()
        check(current())
        return call
    }

    suspend fun streamRawRequest(
        context: Application,
        config: AiSharedModelConfig,
        requestBody: JsonObject,
        authorization: AiSceneAuthorization? = null,
        budget: AiTextBudget = AiTextBudget(),
        current: () -> Boolean,
        onReasoning: () -> Unit,
        onReasoningText: (String) -> Unit = {},
        onText: (String) -> Unit,
    ): AiTextResponse = withContext(Dispatchers.IO) {
        val call = prepareChatCall(context, config, requestBody, authorization, current)
        call.awaitTextResponse(
            budget = budget,
            onReasoning = onReasoning,
            onReasoningText = onReasoningText,
            onText = onText,
        )
    }

    suspend fun streamRawRequestWithTools(
        context: Application,
        config: AiSharedModelConfig,
        requestBody: JsonObject,
        authorization: AiSceneAuthorization? = null,
        budget: AiTextBudget = AiTextBudget(),
        current: () -> Boolean,
        onReasoning: () -> Unit,
        onReasoningText: (String) -> Unit = {},
        onText: (String) -> Unit,
    ): AiToolStreamResponse = withContext(Dispatchers.IO) {
        val call = prepareChatCall(context, config, requestBody, authorization, current)
        call.awaitToolResponse(
            budget = budget,
            onReasoning = onReasoning,
            onReasoningText = onReasoningText,
            onText = onText,
        )
    }

    suspend fun streamChat(
        context: Application,
        config: AiSharedModelConfig,
        messages: List<AiChatMessage>,
        authorization: AiSceneAuthorization,
        budget: AiTextBudget = AiTextBudget(),
        current: () -> Boolean,
        onReasoning: () -> Unit = {},
        onText: (String) -> Unit = {},
    ): AiTextResponse {
        validateAiInputBudget(messages, budget)
        require(!containsSensitiveAiSecret(messages.map { it.content }))
        val body = buildAiChatRequestBody(
            model = config.model,
            messages = messages,
            stream = true,
            maxOutputTokens = budget.maxOutputTokens,
            reasoningEffort = config.reasoningEffort,
            temperaturePreset = config.temperaturePreset,
            provider = config.provider,
            endpoint = config.endpoint,
        )
        return streamRawRequest(
            context = context,
            config = config,
            requestBody = body,
            authorization = authorization,
            budget = budget,
            current = current,
            onReasoning = onReasoning,
            onText = onText,
        )
    }
}

private const val MAX_MODELS_RESPONSE_BYTES = 2L * 1024 * 1024

private suspend fun Call.awaitModelsWithMetadata(): List<AiRemoteModelMetadata> =
    suspendCancellableCoroutine { continuation ->
        continuation.invokeOnCancellation { cancel() }
        enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (continuation.isActive) continuation.resumeWithException(e)
            }

            override fun onResponse(call: Call, response: Response) {
                val models = try {
                    response.use {
                        if (!it.isSuccessful) throw AiHttpError(it.code)
                        val source = it.body.source()
                        if (source.request(MAX_MODELS_RESPONSE_BYTES + 1)) {
                            throw IOException("Oversized models response")
                        }
                        parseAiModelsWithMetadata(source.readUtf8())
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
                        if (!it.isSuccessful) throw AiHttpError(it.code)
                    }
                } catch (error: Exception) {
                    if (continuation.isActive) continuation.resumeWithException(error)
                    return
                }
                if (continuation.isActive) continuation.resume(Unit)
            }
        })
    }

private suspend fun Call.awaitTextResponse(
    budget: AiTextBudget,
    onReasoning: () -> Unit,
    onReasoningText: (String) -> Unit = {},
    onText: (String) -> Unit,
): AiTextResponse =
    suspendCancellableCoroutine { continuation ->
        continuation.invokeOnCancellation { cancel() }
        enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (continuation.isActive) continuation.resumeWithException(e)
            }

            override fun onResponse(call: Call, response: Response) {
                val answer = try {
                    response.use {
                        if (!it.isSuccessful) throw AiHttpError(it.code)
                        readAiTextResponse(
                            source = it.body.source(),
                            isJson = it.body.contentType()?.subtype == "json",
                            budget = budget,
                            onReasoning = { if (continuation.isActive) onReasoning() },
                            onReasoningText = { partial -> if (continuation.isActive) onReasoningText(partial) },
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

private suspend fun Call.awaitToolResponse(
    budget: AiTextBudget,
    onReasoning: () -> Unit,
    onReasoningText: (String) -> Unit = {},
    onText: (String) -> Unit,
): AiToolStreamResponse =
    suspendCancellableCoroutine { continuation ->
        continuation.invokeOnCancellation { cancel() }
        enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (continuation.isActive) continuation.resumeWithException(e)
            }

            override fun onResponse(call: Call, response: Response) {
                val parsed = try {
                    response.use {
                        if (!it.isSuccessful) throw AiHttpError(it.code)
                        readAiResponseWithTools(
                            source = it.body.source(),
                            isJson = it.body.contentType()?.subtype == "json",
                            budget = budget,
                            onReasoning = { if (continuation.isActive) onReasoning() },
                            onReasoningText = { partial -> if (continuation.isActive) onReasoningText(partial) },
                            onText = { partial -> if (continuation.isActive) onText(partial) },
                        )
                    }
                } catch (error: Exception) {
                    if (continuation.isActive) continuation.resumeWithException(error)
                    return
                }
                if (continuation.isActive) continuation.resume(parsed)
            }
        })
    }
