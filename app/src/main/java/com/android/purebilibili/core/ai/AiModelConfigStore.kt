package com.android.purebilibili.core.ai

import android.app.Application
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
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
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import okhttp3.Call
import okhttp3.Callback
import okhttp3.CookieJar
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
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
    val activeProfileId: String = "",
    val profileName: String = "",
    val apiFormat: AiApiFormat = AiApiFormat.OPENAI_CHAT,
    val fallbackEndpoints: List<String> = emptyList(),
    val savedModels: List<String> = emptyList(),
    val customHeaders: Map<String, String> = emptyMap(),
    val timeoutSeconds: Int? = null,
    val customTemperature: Double? = null,
    val topP: Double? = null,
    val maxOutputTokens: Int? = null,
    val extraBodyJson: String = "",
) {
    /** 公网 HTTPS 必须配置密钥；本地回环及局域网 HTTP（Ollama / LM Studio / Magpie 等）允许免密钥直接可用。 */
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

private val aiProfileStorageJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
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
    private val profilesJsonKey = stringPreferencesKey("profiles_json_$scope")
    private val activeProfileIdKey = stringPreferencesKey("active_profile_id_$scope")

    private fun profileApiKeyKey(profileId: String) =
        stringPreferencesKey("profile_api_key_${profileId}_$scope")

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

    private fun sceneProfileKey(scene: AiSceneId) =
        stringPreferencesKey("scene_profile_${scene.storageKey}_$scope")

    companion object {
        fun configFlow(context: Application): Flow<AiSharedModelConfig> = combine(
            TokenManager.accountIdentity,
            AiSharedModelStorage.get(context).data,
        ) { identity, prefs ->
            AiModelConfigStore(identity).readConfig(prefs)
        }.distinctUntilChanged().flowOn(Dispatchers.IO)

        fun configFlowForScene(
            context: Application,
            scene: AiSceneId,
        ): Flow<AiSharedModelConfig> = combine(
            TokenManager.accountIdentity,
            AiSharedModelStorage.get(context).data,
        ) { identity, prefs ->
            AiModelConfigStore(identity).readConfigForScene(prefs, scene)
        }.distinctUntilChanged().flowOn(Dispatchers.IO)

        fun sceneBindingsFlow(context: Application): Flow<Map<AiSceneId, String>> = combine(
            TokenManager.accountIdentity,
            AiSharedModelStorage.get(context).data,
        ) { identity, prefs ->
            AiModelConfigStore(identity).readSceneBindings(prefs)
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

        fun profilesFlow(
            context: Application,
        ): Flow<Pair<AiSharedModelConfig, List<AiProviderProfileSnapshot>>> = combine(
            TokenManager.accountIdentity,
            AiSharedModelStorage.get(context).data,
        ) { identity, prefs ->
            val store = AiModelConfigStore(identity)
            val active = store.readConfig(prefs)
            active to store.readProfileSnapshots(prefs, active)
        }.distinctUntilChanged().flowOn(Dispatchers.IO)

        fun profilesWithBindingsFlow(
            context: Application,
            scene: AiSceneId? = null,
        ): Flow<Triple<AiSharedModelConfig, List<AiProviderProfileSnapshot>, Map<AiSceneId, String>>> = combine(
            TokenManager.accountIdentity,
            AiSharedModelStorage.get(context).data,
        ) { identity, prefs ->
            val store = AiModelConfigStore(identity)
            val active = store.readConfigForScene(prefs, scene)
            val globalActive = store.readConfig(prefs)
            val snapshots = store.readProfileSnapshots(prefs, if (scene != null) active else globalActive)
            val bindings = store.readSceneBindings(prefs)
            Triple(active, snapshots, bindings)
        }.distinctUntilChanged().flowOn(Dispatchers.IO)

        // 配置与授权必须来自同一份偏好快照，避免混用两个版本或两个账号；若场景独立绑定了档案则优先解析绑定档案。
        fun sceneAccessFlow(
            context: Application,
            scene: AiSceneId,
        ): Flow<Pair<AiSharedModelConfig, AiSceneAuthorization>> = combine(
            TokenManager.accountIdentity,
            AiSharedModelStorage.get(context).data,
        ) { identity, prefs ->
            val store = AiModelConfigStore(identity)
            val config = store.readConfigForScene(prefs, scene)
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

        private val privateLanClient by lazy {
            client.newBuilder()
                .proxy(Proxy.NO_PROXY)
                .dns(okhttp3.Dns.SYSTEM)
                .build()
        }

        private fun transport(
            target: String,
            ping: Boolean = false,
            timeoutSeconds: Int? = null,
        ): OkHttpClient {
            val base = when {
                isLocalAiHttpEndpoint(target) -> {
                    val parsedHost = target.trim().removeSuffix("#").toHttpUrlOrNull()?.host
                        ?.removePrefix("[")?.removeSuffix("]").orEmpty()
                    if (isLocalAiHost(parsedHost)) loopbackClient else privateLanClient
                }
                else -> if (ping) pingClient else client
            }
            if (ping) {
                return if (base === pingClient) base else base.newBuilder()
                    .connectTimeout(10, TimeUnit.SECONDS)
                    .readTimeout(20, TimeUnit.SECONDS)
                    .callTimeout(25, TimeUnit.SECONDS)
                    .build()
            }
            val customSec = timeoutSeconds?.coerceIn(15, 300) ?: return base
            return base.newBuilder()
                .readTimeout(customSec.toLong(), TimeUnit.SECONDS)
                .callTimeout((customSec + 30).toLong(), TimeUnit.SECONDS)
                .build()
        }
    }

    private fun Preferences.resolveActiveProvider(endpoint: String): AiModelProvider {
        val raw = this[activeProviderKey]
        val parsed = raw?.let { name -> AiModelProvider.entries.firstOrNull { it.name == name } }
        return parsed ?: AiModelProvider.forEndpoint(endpoint)
    }

    private fun Preferences.decryptKeyValue(raw: String?): String =
        raw?.takeIf { it.startsWith("v1:") }?.let(SessionStorageCipher::decrypt).orEmpty()

    private fun Preferences.key(): String = decryptKeyValue(this[apiKeyKey])

    private fun Preferences.slotKey(provider: AiModelProvider): String =
        decryptKeyValue(this[slotApiKeyKey(provider)])

    private fun Preferences.profileEncryptedKey(profile: AiProviderProfile): String? {
        val direct = this[profileApiKeyKey(profile.id)]
        if (!direct.isNullOrBlank()) return direct
        if (profile.id == legacySlotProfileId(profile.provider)) {
            val slotEnc = this[slotApiKeyKey(profile.provider)]
            if (!slotEnc.isNullOrBlank()) return slotEnc
            val legacyEp = this[endpointKey].orEmpty()
            if (legacyEp == profile.endpoint) return this[apiKeyKey]
        }
        return null
    }

    private fun Preferences.profileDecryptedKey(profile: AiProviderProfile): String =
        decryptKeyValue(profileEncryptedKey(profile))

    private fun Preferences.decodeStoredProfiles(): List<AiProviderProfile> {
        val raw = this[profilesJsonKey].orEmpty().trim()
        if (raw.isEmpty()) return emptyList()
        return runCatching {
            aiProfileStorageJson.decodeFromString(ListSerializer(AiProviderProfile.serializer()), raw)
        }.getOrDefault(emptyList())
    }

    private fun Preferences.readAllProfiles(): List<AiProviderProfile> {
        if (this[profilesJsonKey] != null) return decodeStoredProfiles()
        // 首次升级迁移：从原有按枚举保存的槽位与单槽配置自动合成命名档案（零数据丢失）
        val activeEp = this[endpointKey].orEmpty()
        val activeMdl = this[modelKey].orEmpty()
        val activeProv = resolveActiveProvider(activeEp.ifBlank { AiModelProvider.DEEPSEEK.endpoint })
        val activeHasKey = key().isNotBlank()
        val synthesized = mutableListOf<AiProviderProfile>()
        for (provider in AiModelProvider.entries) {
            val slotEp = this[slotEndpointKey(provider)].orEmpty()
            val slotMdl = this[slotModelKey(provider)].orEmpty()
            val slotHasKey = slotKey(provider).isNotBlank()
            val isLegacyMirror = slotEp.isBlank() && activeProv == provider && (activeEp.isNotBlank() || activeHasKey)
            val ep = when {
                slotEp.isNotBlank() -> slotEp
                isLegacyMirror -> activeEp.ifBlank { provider.endpoint }
                else -> ""
            }
            val mdl = when {
                slotMdl.isNotBlank() -> slotMdl
                isLegacyMirror -> activeMdl.ifBlank { provider.defaultModel }
                else -> ""
            }
            val hasKey = slotHasKey || (isLegacyMirror && activeHasKey)
            val ready = ep.isNotBlank() && mdl.isNotBlank() && (hasKey || !requiresApiKeyForEndpoint(ep))
            if (ready || slotEp.isNotBlank() || slotHasKey) {
                synthesized += AiProviderProfile(
                    id = legacySlotProfileId(provider),
                    name = if (provider == AiModelProvider.CUSTOM) {
                        inferAiProviderSlotVendor(provider, ep, mdl).displayName
                    } else {
                        provider.toVendor().displayName
                    },
                    provider = provider,
                    apiFormat = inferAiApiFormatFromEndpoint(ep),
                    endpoint = ep,
                    model = mdl.ifBlank { provider.defaultModel },
                    savedModels = listOfNotNull(mdl.takeIf { it.isNotBlank() }),
                )
            }
        }
        return synthesized
    }

    private fun Preferences.resolveActiveProfile(profiles: List<AiProviderProfile>): AiProviderProfile? {
        val activeId = this[activeProfileIdKey].orEmpty()
        if (activeId.isNotEmpty()) {
            profiles.firstOrNull { it.id == activeId }?.let { return it }
        }
        val ep = this[endpointKey].orEmpty()
        val prov = resolveActiveProvider(ep.ifBlank { AiModelProvider.DEEPSEEK.endpoint })
        return profiles.firstOrNull { it.id == legacySlotProfileId(prov) }
            ?: profiles.firstOrNull { it.endpoint == ep && ep.isNotBlank() }
    }

    private fun Preferences.configForProfile(
        targetProfile: AiProviderProfile?,
    ): AiSharedModelConfig {
        val ep = targetProfile?.endpoint?.ifBlank { null }
            ?: this[endpointKey].orEmpty().ifBlank { AiModelProvider.DEEPSEEK.endpoint }
        val mdl = targetProfile?.model?.ifBlank { null }
            ?: this[modelKey].orEmpty().ifBlank { AiModelProvider.DEEPSEEK.defaultModel }
        val provider = targetProfile?.provider ?: resolveActiveProvider(ep)
        val effort = this[reasoningEffortKey]?.let { raw ->
            AiReasoningEffort.entries.firstOrNull { it.name == raw }
        } ?: AiReasoningEffort.AUTO
        val temp = this[temperaturePresetKey]?.let { raw ->
            AiTemperaturePreset.entries.firstOrNull { it.name == raw }
        } ?: AiTemperaturePreset.DEFAULT
        val hasKey = if (targetProfile != null) {
            profileDecryptedKey(targetProfile).isNotBlank()
        } else {
            key().isNotBlank()
        }
        return AiSharedModelConfig(
            identity = identity,
            endpoint = ep,
            model = mdl,
            hasApiKey = hasKey,
            revision = this[revisionKey] ?: 0L,
            provider = provider,
            customSystemPrompt = this[customSystemPromptKey].orEmpty(),
            reasoningEffort = effort,
            temperaturePreset = temp,
            activeProfileId = targetProfile?.id.orEmpty(),
            profileName = targetProfile?.name.orEmpty(),
            apiFormat = targetProfile?.apiFormat ?: inferAiApiFormatFromEndpoint(ep),
            fallbackEndpoints = targetProfile?.fallbackEndpoints.orEmpty(),
            savedModels = targetProfile?.savedModels.orEmpty(),
            customHeaders = targetProfile?.customHeaders.orEmpty(),
            timeoutSeconds = targetProfile?.timeoutSeconds,
            customTemperature = targetProfile?.customTemperature,
            topP = targetProfile?.topP,
            maxOutputTokens = targetProfile?.maxOutputTokens,
            extraBodyJson = targetProfile?.extraBodyJson.orEmpty(),
        )
    }

    private fun Preferences.config(): AiSharedModelConfig {
        val profiles = readAllProfiles()
        return configForProfile(resolveActiveProfile(profiles))
    }

    private fun readSceneBindings(prefs: Preferences): Map<AiSceneId, String> {
        val validIds = prefs.readAllProfiles().mapTo(mutableSetOf()) { it.id }
        return buildMap {
            for (scene in AiSceneId.entries) {
                val bound = prefs[sceneProfileKey(scene)].orEmpty().trim()
                if (bound.isNotEmpty() && bound in validIds) {
                    put(scene, bound)
                }
            }
        }
    }

    private fun readConfigForScene(
        prefs: Preferences,
        scene: AiSceneId?,
    ): AiSharedModelConfig {
        if (scene == null) return prefs.config()
        val profiles = prefs.readAllProfiles()
        val boundId = prefs[sceneProfileKey(scene)].orEmpty().trim()
        val boundProfile = boundId.takeIf { it.isNotEmpty() }?.let { id ->
            profiles.firstOrNull { it.id == id }
        }
        return if (boundProfile != null) {
            prefs.configForProfile(boundProfile)
        } else {
            prefs.configForProfile(prefs.resolveActiveProfile(profiles))
        }
    }

    private fun readConfig(prefs: Preferences): AiSharedModelConfig = prefs.config()

    private fun readProfileSnapshots(
        prefs: Preferences,
        active: AiSharedModelConfig = readConfig(prefs),
    ): List<AiProviderProfileSnapshot> {
        val profiles = prefs.readAllProfiles()
        return profiles.map { profile ->
            AiProviderProfileSnapshot(
                profile = profile,
                hasApiKey = prefs.profileDecryptedKey(profile).isNotBlank(),
                isActive = active.activeProfileId == profile.id && profile.id.isNotBlank(),
            )
        }
    }

    private fun readProviderSlots(
        prefs: Preferences,
        active: AiSharedModelConfig = readConfig(prefs),
    ): Map<AiModelProvider, AiProviderSlotSnapshot> = linkedMapOf<AiModelProvider, AiProviderSlotSnapshot>().apply {
        val profiles = prefs.readAllProfiles()
        for (provider in AiModelProvider.entries) {
            val matchingProfile = profiles.firstOrNull { it.id == active.activeProfileId && it.provider == provider }
                ?: profiles.firstOrNull { it.provider == provider }
            val savedEp = matchingProfile?.endpoint?.ifBlank { null } ?: prefs[slotEndpointKey(provider)].orEmpty()
            val savedModel = matchingProfile?.model?.ifBlank { null } ?: prefs[slotModelKey(provider)].orEmpty()
            val savedSlotKey = matchingProfile?.let { prefs.profileDecryptedKey(it) }?.ifBlank { null }
                ?: prefs.slotKey(provider)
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

    private fun MutablePreferences.writeProfilesList(profiles: List<AiProviderProfile>) {
        this[slotSchemaVersionKey] = 3
        this[profilesJsonKey] = aiProfileStorageJson.encodeToString(
            ListSerializer(AiProviderProfile.serializer()),
            profiles,
        )
    }

    private fun MutablePreferences.mirrorActiveProfileToLegacyKeys(
        previousActive: AiSharedModelConfig,
        profile: AiProviderProfile,
        effectiveEncryptedKey: String?,
    ) {
        this[activeProfileIdKey] = profile.id
        this[activeProviderKey] = profile.provider.name
        this[slotEndpointKey(profile.provider)] = profile.endpoint
        this[slotModelKey(profile.provider)] = profile.model
        if (effectiveEncryptedKey != null) {
            this[slotApiKeyKey(profile.provider)] = effectiveEncryptedKey
            this[apiKeyKey] = effectiveEncryptedKey
        } else {
            remove(slotApiKeyKey(profile.provider))
            remove(apiKeyKey)
        }
        val previousKeyText = key()
        val nextKeyText = decryptKeyValue(effectiveEncryptedKey)
        if (previousKeyText != nextKeyText ||
            previousActive.endpoint != profile.endpoint ||
            previousActive.model != profile.model ||
            previousActive.provider != profile.provider ||
            previousActive.apiFormat != profile.apiFormat ||
            previousActive.activeProfileId != profile.id
        ) {
            this[revisionKey] = previousActive.revision + 1L
        }
        if (previousActive.endpoint != profile.endpoint) {
            for (scene in AiSceneId.entries) {
                if (scene == AiSceneId.SETTINGS_ASSISTANT) continue
                val prevRev = this[sceneVersionKey(scene)] ?: 0L
                this[sceneGrantedKey(scene)] = false
                remove(sceneEndpointKey(scene))
                this[sceneVersionKey(scene)] = prevRev + 1L
            }
        }
        this[endpointKey] = profile.endpoint
        this[modelKey] = profile.model
    }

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
     * 开放式保存（新建或更新）任意命名服务商配置档案。
     * - 支持多协议（OpenAI Chat / Responses / Anthropic / Gemini）、备用地址、自定义请求头与生成参数；
     * - 变更端点时绝不把旧地址密钥转发给新地址；
     * - 本地回环和私有局域网 HTTP 允许免密钥保存。
     */
    suspend fun saveProfile(
        context: Application,
        profile: AiProviderProfile,
        apiKey: String,
        activate: Boolean = true,
    ): AiSharedModelConfig = withContext(Dispatchers.IO) {
        val normalizedEndpoint = normalizeAiEndpointForFormat(profile.endpoint, profile.apiFormat)
        val trimmedModel = profile.model.trim()
        if (trimmedModel.isBlank()) throw AiConfigException(AiConfigErrorKind.EMPTY_MODEL)
        validateExtraBodyJson(profile.extraBodyJson)
        val normalizedFallbacks = profile.fallbackEndpoints
            .mapNotNull { previewNormalizedAiEndpointForFormat(it, profile.apiFormat) }
            .filter { it != normalizedEndpoint }
            .distinct()
        val normalizedSavedModels = buildList {
            add(trimmedModel)
            profile.savedModels.forEach { m ->
                val clean = m.trim()
                if (clean.isNotEmpty() && clean !in this) add(clean)
            }
        }
        val trimmedKey = apiKey.trim()
        val encrypted = if (trimmedKey.isBlank()) {
            null
        } else {
            SessionStorageCipher.encrypt(trimmedKey)
                ?: throw AiConfigException(AiConfigErrorKind.KEYSTORE_FAILED)
        }
        val needsKey = requiresApiKeyForEndpoint(normalizedEndpoint)
        val now = System.currentTimeMillis()
        val cleanProfile = profile.copy(
            id = profile.id.ifBlank { newAiProfileId() },
            name = profile.name.trim().ifBlank {
                if (profile.provider != AiModelProvider.CUSTOM) {
                    profile.provider.toVendor().displayName
                } else {
                    inferAiProviderSlotVendor(profile.provider, normalizedEndpoint, trimmedModel).displayName
                }
            },
            endpoint = normalizedEndpoint,
            fallbackEndpoints = normalizedFallbacks,
            model = trimmedModel,
            savedModels = normalizedSavedModels,
            customTemperature = profile.customTemperature?.coerceIn(0.0, 2.0),
            topP = profile.topP?.coerceIn(0.0, 1.0),
            maxOutputTokens = profile.maxOutputTokens?.takeIf { it > 0 },
            timeoutSeconds = profile.timeoutSeconds?.coerceIn(15, 300),
            extraBodyJson = profile.extraBodyJson.trim(),
            notes = profile.notes.trim().take(500),
            updatedAtMs = now,
        )

        AiSharedModelStorage.get(context).edit { prefs ->
            checkSession()
            val previousActive = prefs.config()
            val existingProfiles = prefs.readAllProfiles().toMutableList()
            val existingIndex = existingProfiles.indexOfFirst { it.id == cleanProfile.id }
            val existingProfile = existingProfiles.getOrNull(existingIndex)
            val existingEncKey = existingProfile?.let { prefs.profileEncryptedKey(it) }
            val existingDecKey = prefs.decryptKeyValue(existingEncKey)

            val effectiveEncrypted: String? = when {
                encrypted != null -> encrypted
                existingProfile != null && existingProfile.endpoint == normalizedEndpoint && existingDecKey.isNotBlank() ->
                    existingEncKey
                !needsKey -> null
                else -> throw AiConfigException(AiConfigErrorKind.EMPTY_KEY)
            }

            if (effectiveEncrypted != null) {
                prefs[profileApiKeyKey(cleanProfile.id)] = effectiveEncrypted
            } else {
                prefs.remove(profileApiKeyKey(cleanProfile.id))
            }

            val finalProfile = if (existingProfile != null) {
                cleanProfile.copy(createdAtMs = existingProfile.createdAtMs)
            } else {
                cleanProfile.copy(createdAtMs = now)
            }
            if (existingIndex >= 0) {
                existingProfiles[existingIndex] = finalProfile
            } else {
                existingProfiles += finalProfile
            }
            prefs.writeProfilesList(existingProfiles)

            val isAlreadyActive = previousActive.activeProfileId == finalProfile.id
            if (activate || isAlreadyActive) {
                prefs.mirrorActiveProfileToLegacyKeys(previousActive, finalProfile, effectiveEncrypted)
            }
        }.let(::readConfig)
    }

    /**
     * 批量导入多个配置（例如 Magpie 多协议链接、CC Switch / OpenCode / JSON 批量导出）。
     * 每条导入都创建独立档案（或在用户选择覆盖时复用既有 ID），不覆盖无关配置。
     */
    suspend fun importProfilesBatch(
        context: Application,
        candidates: List<AiImportedProfileCandidate>,
        activateFirst: Boolean = true,
    ): AiSharedModelConfig = withContext(Dispatchers.IO) {
        val valid = candidates.filter { it.canDirectSave }
        if (valid.isEmpty()) throw AiConfigException(AiConfigErrorKind.EMPTY_KEY)
        val encryptedKeys = valid.map { item ->
            val key = item.apiKey.trim()
            if (key.isBlank()) {
                null
            } else {
                SessionStorageCipher.encrypt(key)
                    ?: throw AiConfigException(AiConfigErrorKind.KEYSTORE_FAILED)
            }
        }
        val now = System.currentTimeMillis()
        AiSharedModelStorage.get(context).edit { prefs ->
            checkSession()
            val previousActive = prefs.config()
            val existingProfiles = prefs.readAllProfiles().toMutableList()
            var firstSaved: Pair<AiProviderProfile, String?>? = null

            valid.forEachIndexed { idx, item ->
                val ep = normalizeAiEndpointForFormat(item.endpoint, item.apiFormat)
                val fallbacks = item.fallbackEndpoints
                    .mapNotNull { previewNormalizedAiEndpointForFormat(it, item.apiFormat) }
                    .filter { it != ep }
                    .distinct()
                val model = item.model.trim()
                val savedModels = (listOf(model) + item.savedModels).map { it.trim() }.filter { it.isNotEmpty() }.distinct()
                val sanitizedExtraBody = item.extraBodyJson.trim().takeIf { raw ->
                    raw.isNotEmpty() && runCatching { validateExtraBodyJson(raw) }.isSuccess
                }.orEmpty()
                val profile = AiProviderProfile(
                    id = newAiProfileId(),
                    name = item.name.trim().ifBlank { item.provider.toVendor().displayName },
                    provider = item.provider,
                    apiFormat = item.apiFormat,
                    endpoint = ep,
                    fallbackEndpoints = fallbacks,
                    model = model,
                    savedModels = savedModels,
                    customHeaders = item.customHeaders,
                    timeoutSeconds = item.timeoutSeconds?.coerceIn(15, 300),
                    customTemperature = item.customTemperature?.coerceIn(0.0, 2.0),
                    topP = item.topP?.coerceIn(0.0, 1.0),
                    maxOutputTokens = item.maxOutputTokens?.takeIf { it > 0 },
                    extraBodyJson = sanitizedExtraBody,
                    notes = item.notes.trim().take(500),
                    createdAtMs = now + idx,
                    updatedAtMs = now + idx,
                )
                val enc = encryptedKeys[idx]
                if (enc != null) {
                    prefs[profileApiKeyKey(profile.id)] = enc
                }
                existingProfiles += profile
                if (idx == 0) firstSaved = profile to enc
            }
            prefs.writeProfilesList(existingProfiles)
            if (activateFirst && firstSaved != null) {
                prefs.mirrorActiveProfileToLegacyKeys(previousActive, firstSaved!!.first, firstSaved!!.second)
            }
        }.let(::readConfig)
    }

    suspend fun switchActiveProfile(
        context: Application,
        profileId: String,
    ): AiSharedModelConfig = withContext(Dispatchers.IO) {
        AiSharedModelStorage.get(context).edit { prefs ->
            checkSession()
            val previousActive = prefs.config()
            val profiles = prefs.readAllProfiles()
            val target = profiles.firstOrNull { it.id == profileId }
                ?: throw AiConfigException(AiConfigErrorKind.EMPTY_KEY)
            val enc = prefs.profileEncryptedKey(target)
            val dec = prefs.decryptKeyValue(enc)
            if (target.endpoint.isBlank() || target.model.isBlank() ||
                (dec.isBlank() && requiresApiKeyForEndpoint(target.endpoint))
            ) {
                throw AiConfigException(AiConfigErrorKind.EMPTY_KEY)
            }
            if (prefs[profilesJsonKey].isNullOrBlank()) {
                prefs.writeProfilesList(profiles)
            }
            if (enc != null) {
                prefs[profileApiKeyKey(target.id)] = enc
            }
            prefs.mirrorActiveProfileToLegacyKeys(previousActive, target, enc)
        }.let(::readConfig)
    }

    suspend fun duplicateProfile(
        context: Application,
        profileId: String,
    ): AiProviderProfile = withContext(Dispatchers.IO) {
        lateinit var duplicated: AiProviderProfile
        val now = System.currentTimeMillis()
        AiSharedModelStorage.get(context).edit { prefs ->
            checkSession()
            val profiles = prefs.readAllProfiles().toMutableList()
            val source = profiles.firstOrNull { it.id == profileId }
                ?: throw AiConfigException(AiConfigErrorKind.EMPTY_KEY)
            val enc = prefs.profileEncryptedKey(source)
            duplicated = source.copy(
                id = newAiProfileId(),
                name = "${source.name.ifBlank { source.provider.toVendor().displayName }} 副本",
                createdAtMs = now,
                updatedAtMs = now,
            )
            if (enc != null) {
                prefs[profileApiKeyKey(duplicated.id)] = enc
            }
            profiles += duplicated
            prefs.writeProfilesList(profiles)
        }
        duplicated
    }

    suspend fun deleteProfile(
        context: Application,
        profileId: String,
    ): AiSharedModelConfig = withContext(Dispatchers.IO) {
        var affectedActive = false
        val updated = AiSharedModelStorage.get(context).edit { prefs ->
            checkSession()
            val previousActive = prefs.config()
            val profiles = prefs.readAllProfiles().toMutableList()
            val target = profiles.firstOrNull { it.id == profileId } ?: return@edit
            profiles.removeAll { it.id == profileId }
            prefs.remove(profileApiKeyKey(profileId))
            if (profileId == legacySlotProfileId(target.provider)) {
                prefs.remove(slotApiKeyKey(target.provider))
                prefs.remove(slotEndpointKey(target.provider))
                prefs.remove(slotModelKey(target.provider))
            }
            for (scene in AiSceneId.entries) {
                if (prefs[sceneProfileKey(scene)] == profileId) {
                    prefs.remove(sceneProfileKey(scene))
                    if (scene != AiSceneId.SETTINGS_ASSISTANT) {
                        val prevRev = prefs[sceneVersionKey(scene)] ?: 0L
                        prefs[sceneGrantedKey(scene)] = false
                        prefs.remove(sceneEndpointKey(scene))
                        prefs[sceneVersionKey(scene)] = prevRev + 1L
                    }
                }
            }
            prefs.writeProfilesList(profiles)
            if (previousActive.activeProfileId == profileId) {
                affectedActive = true
                val fallback = profiles.firstOrNull { p ->
                    p.endpoint.isNotBlank() && p.model.isNotBlank() &&
                        (prefs.profileDecryptedKey(p).isNotBlank() || !requiresApiKeyForEndpoint(p.endpoint))
                }
                if (fallback != null) {
                    val enc = prefs.profileEncryptedKey(fallback)
                    prefs.mirrorActiveProfileToLegacyKeys(previousActive, fallback, enc)
                } else {
                    prefs.remove(activeProfileIdKey)
                    prefs.remove(apiKeyKey)
                    prefs[revisionKey] = previousActive.revision + 1L
                    for (scene in AiSceneId.entries) {
                        if (scene == AiSceneId.SETTINGS_ASSISTANT) continue
                        val prevRev = prefs[sceneVersionKey(scene)] ?: 0L
                        prefs[sceneGrantedKey(scene)] = false
                        prefs.remove(sceneEndpointKey(scene))
                        prefs[sceneVersionKey(scene)] = prevRev + 1L
                    }
                }
            }
        }.let(::readConfig)
        if (affectedActive) {
            AiSessionRuntime.onSharedKeyCleared()
        }
        updated
    }

    suspend fun clearProfileApiKey(
        context: Application,
        profileId: String,
    ): AiSharedModelConfig = withContext(Dispatchers.IO) {
        var affectedActive = false
        val updated = AiSharedModelStorage.get(context).edit { prefs ->
            checkSession()
            val previousActive = prefs.config()
            val profiles = prefs.readAllProfiles()
            val target = profiles.firstOrNull { it.id == profileId }
            prefs.remove(profileApiKeyKey(profileId))
            if (target != null && profileId == legacySlotProfileId(target.provider)) {
                prefs.remove(slotApiKeyKey(target.provider))
            }
            if (previousActive.activeProfileId == profileId) {
                affectedActive = true
                prefs.remove(apiKeyKey)
                prefs[revisionKey] = previousActive.revision + 1L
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

    suspend fun readProfileApiKeyForExport(
        context: Application,
        profileId: String,
    ): String = withContext(Dispatchers.IO) {
        val prefs = AiSharedModelStorage.get(context).data.first()
        checkSession()
        val profile = prefs.readAllProfiles().firstOrNull { it.id == profileId } ?: return@withContext ""
        prefs.profileDecryptedKey(profile)
    }

    /**
     * 按旧版服务商槽位兼容保存（映射到对应 `legacy_<provider>` 档案，保持向后兼容）。
     */
    suspend fun saveForProvider(
        context: Application,
        provider: AiModelProvider,
        endpoint: String,
        model: String,
        apiKey: String,
        activate: Boolean = true,
    ): AiSharedModelConfig {
        val prefs = AiSharedModelStorage.get(context).data.first()
        val existing = prefs.readAllProfiles().firstOrNull { it.id == legacySlotProfileId(provider) }
        val target = normalizeAiChatEndpoint(endpoint)
        val draft = (existing ?: AiProviderProfile(
            id = legacySlotProfileId(provider),
            name = if (provider == AiModelProvider.CUSTOM) {
                inferAiProviderSlotVendor(provider, target, model).displayName
            } else {
                provider.toVendor().displayName
            },
            provider = provider,
            apiFormat = AiApiFormat.OPENAI_CHAT,
        )).copy(
            provider = provider,
            endpoint = target,
            model = model.trim(),
        )
        return saveProfile(context, draft, apiKey, activate)
    }

    /**
     * 同配置下快速切换模型编号，不改动端点与密钥、不递增 revision，从而保留当前进行中的对话上下文。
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
            val profiles = prefs.readAllProfiles().toMutableList()
            val idx = profiles.indexOfFirst { it.id == active.activeProfileId }
            if (idx >= 0) {
                val curr = profiles[idx]
                val nextSaved = (listOf(trimmedModel) + curr.savedModels).distinct()
                profiles[idx] = curr.copy(
                    model = trimmedModel,
                    savedModels = nextSaved,
                    updatedAtMs = System.currentTimeMillis(),
                )
                prefs.writeProfilesList(profiles)
            }
        }.let(::readConfig)
    }

    /**
     * 一键切换当前生效服务商（兼容旧调用方，优先查找该服务商的就绪档案）。
     */
    suspend fun switchActiveProvider(
        context: Application,
        provider: AiModelProvider,
    ): AiSharedModelConfig = withContext(Dispatchers.IO) {
        val prefs = AiSharedModelStorage.get(context).data.first()
        checkSession()
        val matchingProfile = prefs.readAllProfiles().firstOrNull { p ->
            p.provider == provider && p.endpoint.isNotBlank() && p.model.isNotBlank() &&
                (prefs.profileDecryptedKey(p).isNotBlank() || !requiresApiKeyForEndpoint(p.endpoint))
        }
        if (matchingProfile != null) {
            return@withContext switchActiveProfile(context, matchingProfile.id)
        }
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

    /**
     * 为指定场景绑定独立默认档案；传入 null 或空白表示恢复“跟随全局默认档案”。
     * 当该场景最终解析的端点变化时，自动作废该场景旧的端点授权，避免静默发送到新地址。
     */
    suspend fun saveSceneProfileBinding(
        context: Application,
        scene: AiSceneId,
        profileId: String?,
    ): AiSharedModelConfig = withContext(Dispatchers.IO) {
        val cleanId = profileId?.trim().orEmpty()
        AiSharedModelStorage.get(context).edit { prefs ->
            checkSession()
            val previousResolved = readConfigForScene(prefs, scene)
            val profiles = prefs.readAllProfiles()
            if (cleanId.isEmpty()) {
                prefs.remove(sceneProfileKey(scene))
            } else {
                val target = profiles.firstOrNull { it.id == cleanId }
                    ?: throw AiConfigException(AiConfigErrorKind.EMPTY_KEY)
                val dec = prefs.profileDecryptedKey(target)
                if (target.endpoint.isBlank() || target.model.isBlank() ||
                    (dec.isBlank() && requiresApiKeyForEndpoint(target.endpoint))
                ) {
                    throw AiConfigException(AiConfigErrorKind.EMPTY_KEY)
                }
                if (prefs[profilesJsonKey] == null) {
                    prefs.writeProfilesList(profiles)
                }
                prefs[sceneProfileKey(scene)] = target.id
            }
            val nextResolved = readConfigForScene(prefs, scene)
            if (previousResolved.endpoint != nextResolved.endpoint ||
                previousResolved.activeProfileId != nextResolved.activeProfileId
            ) {
                prefs[revisionKey] = (prefs[revisionKey] ?: 0L) + 1L
                if (scene != AiSceneId.SETTINGS_ASSISTANT && previousResolved.endpoint != nextResolved.endpoint) {
                    val prevRev = prefs[sceneVersionKey(scene)] ?: 0L
                    prefs[sceneGrantedKey(scene)] = false
                    prefs.remove(sceneEndpointKey(scene))
                    prefs[sceneVersionKey(scene)] = prevRev + 1L
                }
            }
        }.let { readConfigForScene(it, scene) }
    }

    /**
     * 在特定场景内快速切换档案：若该场景已设置独立绑定，则更新该场景绑定；否则切换全局默认档案。
     */
    suspend fun switchActiveProfileForScene(
        context: Application,
        scene: AiSceneId,
        profileId: String,
    ): AiSharedModelConfig = withContext(Dispatchers.IO) {
        val prefs = AiSharedModelStorage.get(context).data.first()
        checkSession()
        val hasExplicitBinding = !prefs[sceneProfileKey(scene)].isNullOrBlank()
        if (hasExplicitBinding) {
            saveSceneProfileBinding(context, scene, profileId)
        } else {
            switchActiveProfile(context, profileId)
        }
    }

    /**
     * 在特定场景内快速切换模型编号，作用于该场景当前实际解析到的档案（独立绑定档案或全局默认档案）。
     */
    suspend fun switchActiveModelForScene(
        context: Application,
        scene: AiSceneId,
        model: String,
    ): AiSharedModelConfig = withContext(Dispatchers.IO) {
        val trimmedModel = model.trim()
        if (trimmedModel.isBlank()) throw AiConfigException(AiConfigErrorKind.EMPTY_MODEL)
        AiSharedModelStorage.get(context).edit { prefs ->
            checkSession()
            val resolved = readConfigForScene(prefs, scene)
            val profiles = prefs.readAllProfiles().toMutableList()
            val idx = profiles.indexOfFirst { it.id == resolved.activeProfileId }
            if (idx >= 0) {
                val curr = profiles[idx]
                val nextSaved = (listOf(trimmedModel) + curr.savedModels).distinct()
                profiles[idx] = curr.copy(
                    model = trimmedModel,
                    savedModels = nextSaved,
                    updatedAtMs = System.currentTimeMillis(),
                )
                prefs.writeProfilesList(profiles)
            }
            val globalActive = prefs.config()
            if (resolved.activeProfileId.isBlank() || resolved.activeProfileId == globalActive.activeProfileId) {
                prefs[modelKey] = trimmedModel
                prefs[slotModelKey(resolved.provider)] = trimmedModel
            }
        }.let { readConfigForScene(it, scene) }
    }

    /**
     * 手动调整档案在列表中的排序位置（delta = -1 上移，+1 下移）。
     */
    suspend fun moveProfileOrder(
        context: Application,
        profileId: String,
        delta: Int,
    ): List<AiProviderProfile> = withContext(Dispatchers.IO) {
        if (delta == 0) return@withContext emptyList()
        var result: List<AiProviderProfile> = emptyList()
        AiSharedModelStorage.get(context).edit { prefs ->
            checkSession()
            val profiles = prefs.readAllProfiles().toMutableList()
            val idx = profiles.indexOfFirst { it.id == profileId }
            if (idx >= 0) {
                val targetIdx = (idx + delta).coerceIn(0, profiles.lastIndex)
                if (targetIdx != idx) {
                    val item = profiles.removeAt(idx)
                    profiles.add(targetIdx, item)
                    prefs.writeProfilesList(profiles)
                }
            }
            result = profiles
        }
        result
    }

    suspend fun grantSceneAuthorization(
        context: Application,
        scene: AiSceneId,
        expectedConfig: AiSharedModelConfig,
    ): AiSceneAuthorization = withContext(Dispatchers.IO) {
        val normalized = normalizeAiEndpointForFormat(expectedConfig.endpoint, expectedConfig.apiFormat)
        AiSharedModelStorage.get(context).edit { prefs ->
            checkSession()
            val current = readConfigForScene(prefs, scene)
            if (current != expectedConfig || !current.isReady || current.endpoint != normalized) {
                throw AiConfigException(AiConfigErrorKind.EMPTY_KEY)
            }
            val prevVersion = prefs[sceneVersionKey(scene)] ?: 0L
            prefs[sceneGrantedKey(scene)] = true
            prefs[sceneEndpointKey(scene)] = normalized
            prefs[sceneVersionKey(scene)] = prevVersion + 1L
        }.let { readSceneAuthorization(it, scene, readConfigForScene(it, scene)) }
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
    ): AiSharedModelConfig = withContext(Dispatchers.IO) {
        val prefs = AiSharedModelStorage.get(context).data.first()
        val active = readConfig(prefs)
        val targetId = when {
            provider == null && active.activeProfileId.isNotBlank() -> active.activeProfileId
            provider != null -> prefs.readAllProfiles().firstOrNull { it.provider == provider }?.id
                ?: legacySlotProfileId(provider)
            else -> legacySlotProfileId(active.provider)
        }
        clearProfileApiKey(context, targetId)
    }

    private suspend fun resolveKeyForAction(
        context: Application,
        targetEndpoint: String,
        inlineKey: String,
        provider: AiModelProvider? = null,
        profileId: String? = null,
    ): String {
        val inline = inlineKey.trim()
        if (inline.isNotEmpty()) return inline
        val prefs = AiSharedModelStorage.get(context).data.first()
        val profiles = prefs.readAllProfiles()
        val storedKey = when {
            !profileId.isNullOrBlank() -> {
                val prof = profiles.firstOrNull { it.id == profileId }
                if (prof != null && prof.endpoint == targetEndpoint) prefs.profileDecryptedKey(prof) else ""
            }
            provider != null -> {
                val prof = profiles.firstOrNull { it.provider == provider && it.endpoint == targetEndpoint }
                val slotEp = prefs[slotEndpointKey(provider)].orEmpty()
                when {
                    prof != null -> prefs.profileDecryptedKey(prof)
                    slotEp == targetEndpoint -> prefs.slotKey(provider)
                    prefs.config().provider == provider && prefs.config().endpoint == targetEndpoint -> prefs.key()
                    else -> ""
                }
            }
            else -> {
                if (prefs.config().endpoint == targetEndpoint) prefs.key() else ""
            }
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
        apiFormat: AiApiFormat = AiApiFormat.OPENAI_CHAT,
        customHeaders: Map<String, String> = emptyMap(),
        profileId: String? = null,
    ): List<String> = withContext(Dispatchers.IO) {
        val target = normalizeAiEndpointForFormat(endpoint, apiFormat)
        val modelsUrl = resolveAiModelsEndpointForFormat(target, apiFormat)
        val key = resolveKeyForAction(context, target, apiKey, provider, profileId)
        val requestBuilder = Request.Builder()
            .url(modelsUrl)
            .header("Accept", "application/json")
        applyAiAuthHeaders(requestBuilder, apiFormat, key, modelsUrl, customHeaders)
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
        apiFormat: AiApiFormat = AiApiFormat.OPENAI_CHAT,
        customHeaders: Map<String, String> = emptyMap(),
        profileId: String? = null,
    ): Unit = withContext(Dispatchers.IO) {
        val target = normalizeAiEndpointForFormat(endpoint, apiFormat)
        val trimmedModel = model.trim()
        if (trimmedModel.isBlank()) throw AiConfigException(AiConfigErrorKind.EMPTY_MODEL)
        val key = resolveKeyForAction(context, target, apiKey, provider, profileId)
        val body = buildAiPingRequestBodyForFormat(trimmedModel, apiFormat)
        val requestUrl = resolveAiRequestUrl(target, apiFormat, trimmedModel, stream = false)
        val requestBuilder = Request.Builder()
            .url(requestUrl)
            .header("Accept", "application/json")
            .post(body.toString().toRequestBody(jsonMediaType))
        applyAiAuthHeaders(requestBuilder, apiFormat, key, requestUrl, customHeaders)
        checkSession()
        transport(target, ping = true).newCall(requestBuilder.build()).awaitPing()
    }

    suspend fun measureConnectionLatencyMs(
        context: Application,
        endpoint: String,
        model: String,
        apiKey: String,
        provider: AiModelProvider? = null,
        apiFormat: AiApiFormat = AiApiFormat.OPENAI_CHAT,
        customHeaders: Map<String, String> = emptyMap(),
        profileId: String? = null,
    ): Long {
        val startNs = System.nanoTime()
        testConnection(context, endpoint, model, apiKey, provider, apiFormat, customHeaders, profileId)
        return ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
    }

    private suspend fun resolveRequestCandidates(
        context: Application,
        config: AiSharedModelConfig,
        authorization: AiSceneAuthorization?,
        scene: AiSceneId?,
        current: () -> Boolean,
    ): Pair<List<String>, String> {
        val prefs = AiSharedModelStorage.get(context).data.first()
        checkSession()
        val effectiveScene = scene ?: authorization?.scene
        val currentConfig = readConfigForScene(prefs, effectiveScene)
        check(currentConfig == config && current())
        if (authorization != null) {
            check(authorization.isValidFor(config) &&
                authorization == readSceneAuthorization(prefs, authorization.scene, config))
        }
        val primaryTarget = normalizeAiEndpointForFormat(config.endpoint, config.apiFormat)
        val profiles = prefs.readAllProfiles()
        val targetProfile = config.activeProfileId.takeIf { it.isNotBlank() }?.let { id ->
            profiles.firstOrNull { it.id == id }
        } ?: prefs.resolveActiveProfile(profiles)
        val key = if (targetProfile != null) {
            prefs.profileDecryptedKey(targetProfile).ifBlank {
                if (prefs[endpointKey] == primaryTarget) prefs.key() else ""
            }
        } else {
            prefs.key()
        }
        if (key.isBlank() && requiresApiKeyForEndpoint(primaryTarget)) {
            throw AiConfigException(AiConfigErrorKind.EMPTY_KEY)
        }
        val endpoints = buildList {
            add(primaryTarget)
            config.fallbackEndpoints.forEach { fb ->
                val norm = previewNormalizedAiEndpointForFormat(fb, config.apiFormat)
                if (norm != null && norm !in this) add(norm)
            }
        }
        return endpoints to key
    }

    private fun buildPreparedCall(
        targetEndpoint: String,
        key: String,
        config: AiSharedModelConfig,
        adaptedBody: JsonObject,
        stream: Boolean,
    ): Call {
        val requestUrl = resolveAiRequestUrl(targetEndpoint, config.apiFormat, config.model, stream = stream)
        val requestBuilder = Request.Builder()
            .url(requestUrl)
            .header("Accept", "text/event-stream, application/json")
            .header("Accept-Encoding", "identity")
            .header("Cache-Control", "no-cache")
            .post(adaptedBody.toString().toRequestBody(jsonMediaType))
        applyAiAuthHeaders(requestBuilder, config.apiFormat, key, requestUrl, config.customHeaders)
        return transport(targetEndpoint, ping = false, timeoutSeconds = config.timeoutSeconds)
            .newCall(requestBuilder.build())
    }

    private fun isFailoverEligibleError(error: Exception): Boolean = when (error) {
        is AiHttpError -> error.code == 429 || error.code in 500..599
        is IOException -> error !is AiEmptyAnswerException
        else -> false
    }

    suspend fun streamRawRequest(
        context: Application,
        config: AiSharedModelConfig,
        requestBody: JsonObject,
        authorization: AiSceneAuthorization? = null,
        scene: AiSceneId? = null,
        budget: AiTextBudget = AiTextBudget(),
        current: () -> Boolean,
        onReasoning: () -> Unit,
        onReasoningText: (String) -> Unit = {},
        onText: (String) -> Unit,
    ): AiTextResponse = withContext(Dispatchers.IO) {
        val (endpoints, key) = resolveRequestCandidates(context, config, authorization, scene, current)
        val overriddenBody = applyAiProfileRequestOverrides(
            requestBody = requestBody,
            customTemperature = config.customTemperature,
            topP = config.topP,
            maxOutputTokens = config.maxOutputTokens,
        )
        val adaptedBody = mergeAiExtraBodyIntoAdaptedRequest(
            adaptedBody = adaptAiRequestBodyForFormat(overriddenBody, config.apiFormat),
            extraBodyJson = config.extraBodyJson,
        )
        var lastError: Exception? = null
        for ((index, target) in endpoints.withIndex()) {
            checkSession()
            check(current())
            var emittedAny = false
            val call = buildPreparedCall(target, key, config, adaptedBody, stream = true)
            try {
                return@withContext call.awaitTextResponse(
                    format = config.apiFormat,
                    budget = budget,
                    onReasoning = {
                        emittedAny = true
                        onReasoning()
                    },
                    onReasoningText = {
                        emittedAny = true
                        onReasoningText(it)
                    },
                    onText = {
                        emittedAny = true
                        onText(it)
                    },
                )
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (error: Exception) {
                lastError = error
                val canFailover = !emittedAny && index < endpoints.lastIndex && isFailoverEligibleError(error)
                if (!canFailover) throw error
            }
        }
        throw lastError ?: IOException("No available AI endpoint")
    }

    suspend fun streamRawRequestWithTools(
        context: Application,
        config: AiSharedModelConfig,
        requestBody: JsonObject,
        authorization: AiSceneAuthorization? = null,
        scene: AiSceneId? = null,
        budget: AiTextBudget = AiTextBudget(),
        current: () -> Boolean,
        onReasoning: () -> Unit,
        onReasoningText: (String) -> Unit = {},
        onText: (String) -> Unit,
    ): AiToolStreamResponse = withContext(Dispatchers.IO) {
        val (endpoints, key) = resolveRequestCandidates(context, config, authorization, scene, current)
        val overriddenBody = applyAiProfileRequestOverrides(
            requestBody = requestBody,
            customTemperature = config.customTemperature,
            topP = config.topP,
            maxOutputTokens = config.maxOutputTokens,
        )
        val adaptedBody = mergeAiExtraBodyIntoAdaptedRequest(
            adaptedBody = adaptAiRequestBodyForFormat(overriddenBody, config.apiFormat),
            extraBodyJson = config.extraBodyJson,
        )
        var lastError: Exception? = null
        for ((index, target) in endpoints.withIndex()) {
            checkSession()
            check(current())
            var emittedAny = false
            val call = buildPreparedCall(target, key, config, adaptedBody, stream = true)
            try {
                return@withContext call.awaitToolResponse(
                    format = config.apiFormat,
                    budget = budget,
                    onReasoning = {
                        emittedAny = true
                        onReasoning()
                    },
                    onReasoningText = {
                        emittedAny = true
                        onReasoningText(it)
                    },
                    onText = {
                        emittedAny = true
                        onText(it)
                    },
                )
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (error: Exception) {
                lastError = error
                val canFailover = !emittedAny && index < endpoints.lastIndex && isFailoverEligibleError(error)
                if (!canFailover) throw error
            }
        }
        throw lastError ?: IOException("No available AI endpoint")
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
            maxOutputTokens = config.maxOutputTokens ?: budget.maxOutputTokens,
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
    format: AiApiFormat,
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
                        readAiTextResponseForFormat(
                            source = it.body.source(),
                            isJson = it.body.contentType()?.subtype == "json",
                            format = format,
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
    format: AiApiFormat,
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
                        readAiResponseWithToolsForFormat(
                            source = it.body.source(),
                            isJson = it.body.contentType()?.subtype == "json",
                            format = format,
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
