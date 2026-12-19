package com.android.purebilibili.core.plugin.bpx

import android.content.Context
import android.util.AtomicFile
import com.android.purebilibili.R
import com.android.purebilibili.core.coroutines.AppScope
import com.android.purebilibili.core.network.GithubMirrorInterceptor
import com.android.purebilibili.core.network.NetworkModule
import com.android.purebilibili.core.util.localizedString
import java.io.File
import java.security.KeyFactory
import java.security.PublicKey
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import java.util.Base64
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.CookieJar
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request

private const val PREFS_BPX_REGISTRIES = "bpx_registries"
private const val KEY_REGISTRY_URLS = "subscribed_urls"
private const val KEY_REGISTRY_PIN_PREFIX = "key_pin_"
private const val REGISTRY_CACHE_DIR = "bpx_registries"
private const val REGISTRY_CACHE_FILE = "registry_cache.json"
const val OFFICIAL_STARTER_REGISTRY_URL =
    "https://jay3-yy.github.io/BiliPai-Plugins/registry.json"

/**
 * 官方插件市场 `publicKeyPem.trim()` 的 UTF-8 SHA-256 指纹（ECDSA P-256）。
 * 官方源跳过首次联网 TOFU，仅信任匹配此指纹且签名验证通过的扩展。
 */
internal const val OFFICIAL_STARTER_REGISTRY_KEY_FINGERPRINT =
    "4dd089a0933c207302c3c5973bac9c1a9739f2b7dd2d2dc72e238cb6c39f1a26"

data class LoadedBpxRegistry(
    val sourceUrl: String,
    val manifest: BpxRegistryManifest?,
    val error: String? = null,
    val revokedInstalledIds: List<String> = emptyList(),
) {
    val isOfficial: Boolean
        get() = sourceUrl.trim() == OFFICIAL_STARTER_REGISTRY_URL
}

/**
 * 显式加密验签策略：
 * - 官方内置源强制要求公钥与扩展签名同时存在、公钥指纹匹配内置官方指纹，且验签通过，否则一律判为 `SIGNATURE_INVALID`；
 * - 第三方订阅源同时提供公钥与签名时执行严格验签，缺失任一判为 `SIGNATURE_INVALID`，均未提供则明确标记为 `COMMUNITY_UNVERIFIED`。
 */
internal object BpxSignatureVerifier {
    fun evaluateTrust(
        registrySourceUrl: String,
        registryPublicKeyPem: String?,
        entry: BpxRegistryExtensionEntry,
        rawPayloadBytes: ByteArray,
    ): BpxTrustStatus {
        val isOfficial = registrySourceUrl.trim() == OFFICIAL_STARTER_REGISTRY_URL
        val hasPubKey = !registryPublicKeyPem.isNullOrBlank()
        val hasSig = !entry.signature.isNullOrBlank()
        if (isOfficial) {
            if (!hasPubKey || !hasSig) {
                return BpxTrustStatus.SIGNATURE_INVALID
            }
            val keyFingerprint = BpxRegistryKeyPinPolicy.fingerprintOf(registryPublicKeyPem)
            if (!OFFICIAL_STARTER_REGISTRY_KEY_FINGERPRINT.equals(keyFingerprint, ignoreCase = true)) {
                return BpxTrustStatus.SIGNATURE_INVALID
            }
            val verified = verifyPayloadSignature(
                publicKeyPem = registryPublicKeyPem.orEmpty(),
                signatureBase64 = entry.signature.orEmpty(),
                payload = rawPayloadBytes,
            )
            return if (verified) BpxTrustStatus.OFFICIAL_REGISTRY else BpxTrustStatus.SIGNATURE_INVALID
        }
        if (hasSig != hasPubKey) {
            return BpxTrustStatus.SIGNATURE_INVALID
        }
        if (hasPubKey && hasSig) {
            val verified = verifyPayloadSignature(
                publicKeyPem = registryPublicKeyPem.orEmpty(),
                signatureBase64 = entry.signature.orEmpty(),
                payload = rawPayloadBytes,
            )
            return if (verified) BpxTrustStatus.SIGNATURE_VERIFIED else BpxTrustStatus.SIGNATURE_INVALID
        }
        return BpxTrustStatus.COMMUNITY_UNVERIFIED
    }

    internal fun verifyPayloadSignature(
        publicKeyPem: String,
        signatureBase64: String,
        payload: ByteArray,
    ): Boolean = runCatching {
        val cleanKey = publicKeyPem
            .replace("-----BEGIN PUBLIC KEY-----", "")
            .replace("-----END PUBLIC KEY-----", "")
            .replace(Regex("\\s+"), "")
        val keyBytes = Base64.getDecoder().decode(cleanKey)
        val sigBytes = Base64.getDecoder().decode(signatureBase64.trim())
        val spec = X509EncodedKeySpec(keyBytes)

        val candidates = listOf(
            "EC" to "SHA256withECDSA",
            "Ed25519" to "Ed25519",
            "RSA" to "SHA256withRSA",
        )
        for ((keyAlg, sigAlg) in candidates) {
            val publicKey: PublicKey = runCatching {
                KeyFactory.getInstance(keyAlg).generatePublic(spec)
            }.getOrNull() ?: continue
            val verified = runCatching {
                Signature.getInstance(sigAlg).run {
                    initVerify(publicKey)
                    update(payload)
                    verify(sigBytes)
                }
            }.getOrDefault(false)
            if (verified) return@runCatching true
        }
        false
    }.getOrDefault(false)
}

/**
 * TOFU（首次信任）订阅源公钥指纹钉扎决策：
 * - 首次见到某订阅源的 publicKeyPem 时记录 SHA-256 指纹；
 * - 后续公钥指纹不一致时阻断静默信任，避免源被劫持或无提示换钥。
 */
internal sealed interface BpxRegistryPinDecision {
    data class Trusted(val fingerprint: String?, val newlyPinned: Boolean = false) : BpxRegistryPinDecision
    data class KeyChanged(val expectedFingerprint: String, val actualFingerprint: String) : BpxRegistryPinDecision
}

internal object BpxRegistryKeyPinPolicy {
    fun fingerprintOf(publicKeyPem: String?): String? =
        publicKeyPem?.trim()?.takeIf { it.isNotEmpty() }?.let { BpxOfflineCodec.sha256Hex(it.toByteArray(Charsets.UTF_8)) }

    fun evaluate(pinnedFingerprint: String?, candidatePublicKeyPem: String?): BpxRegistryPinDecision {
        val candidate = fingerprintOf(candidatePublicKeyPem)
        val pinned = pinnedFingerprint?.trim()?.takeIf { it.isNotEmpty() }
        return when {
            pinned == null && candidate == null -> BpxRegistryPinDecision.Trusted(null)
            pinned == null -> BpxRegistryPinDecision.Trusted(candidate, newlyPinned = true)
            candidate == null -> BpxRegistryPinDecision.KeyChanged(pinned, "")
            pinned.equals(candidate, ignoreCase = true) -> BpxRegistryPinDecision.Trusted(pinned)
            else -> BpxRegistryPinDecision.KeyChanged(pinned, candidate)
        }
    }
}

/**
 * 吊销匹配策略：
 * 仅对来源严格匹配当前订阅源且当前仍处于启用状态的已安装扩展生效，
 * 避免第三方订阅源伪造 `revokedIds` 影响官方扩展、其他订阅源或本地导入扩展。
 */
internal object BpxRegistryRevocationPolicy {
    fun findRevokedInstalledRecords(
        registrySourceUrl: String,
        revokedIds: Set<String>,
        installed: List<InstalledBpxRecord>,
    ): List<InstalledBpxRecord> {
        if (revokedIds.isEmpty() || installed.isEmpty()) return emptyList()
        val expectedOrigin = "registry:${registrySourceUrl.trim()}"
        return installed.filter { record ->
            record.enabled &&
                record.sourceOrigin.trim() == expectedOrigin &&
                record.manifest.id in revokedIds
        }
    }
}

@Serializable
internal data class CachedBpxRegistryEntry(
    val sourceUrl: String,
    val manifest: BpxRegistryManifest,
)

internal object BpxRegistryCachePolicy {
    fun restoreForSubscribedUrls(
        cached: List<CachedBpxRegistryEntry>,
        subscribedUrls: List<String>,
    ): List<LoadedBpxRegistry> {
        if (cached.isEmpty() || subscribedUrls.isEmpty()) return emptyList()
        val byUrl = cached.associateBy { it.sourceUrl.trim() }
        return subscribedUrls.mapNotNull { url ->
            val entry = byUrl[url.trim()] ?: return@mapNotNull null
            if (entry.manifest.registryVersion != BpxCompatibility.REGISTRY) return@mapNotNull null
            LoadedBpxRegistry(sourceUrl = url, manifest = entry.manifest)
        }
    }

    fun filterForSubscribedUrls(
        current: List<LoadedBpxRegistry>,
        subscribedUrls: List<String>,
    ): List<LoadedBpxRegistry> {
        val allowed = subscribedUrls.map { it.trim() }.toSet()
        return current.filter { it.sourceUrl.trim() in allowed }
    }

    fun mergeForDiskCache(
        previousCached: List<CachedBpxRegistryEntry>,
        fetched: List<LoadedBpxRegistry>,
        subscribedUrls: List<String>,
        securityFailedUrls: Set<String> = emptySet(),
    ): List<CachedBpxRegistryEntry> {
        val allowed = subscribedUrls.map { it.trim() }.toSet()
        val blocked = securityFailedUrls.map { it.trim() }.toSet()
        val previousByUrl = previousCached
            .filter { it.sourceUrl.trim() in allowed && it.sourceUrl.trim() !in blocked }
            .associateBy { it.sourceUrl.trim() }
        val fetchedByUrl = fetched.associateBy { it.sourceUrl.trim() }
        return subscribedUrls.mapNotNull { url ->
            val key = url.trim()
            if (key in blocked) return@mapNotNull null
            val fresh = fetchedByUrl[key]
            when {
                fresh?.manifest != null && fresh.error == null ->
                    CachedBpxRegistryEntry(sourceUrl = url, manifest = fresh.manifest)
                else -> previousByUrl[key]
            }
        }
    }
}

object BpxRegistryManager {
    private val json = Json { ignoreUnknownKeys = true }
    private val _subscribedUrlsFlow = MutableStateFlow(listOf(OFFICIAL_STARTER_REGISTRY_URL))
    val subscribedUrlsFlow: StateFlow<List<String>> = _subscribedUrlsFlow.asStateFlow()

    private val _loadedRegistriesFlow = MutableStateFlow<List<LoadedBpxRegistry>>(emptyList())
    val loadedRegistriesFlow: StateFlow<List<LoadedBpxRegistry>> = _loadedRegistriesFlow.asStateFlow()

    private val _isSyncingFlow = MutableStateFlow(false)
    val isSyncingFlow: StateFlow<Boolean> = _isSyncingFlow.asStateFlow()

    @Volatile
    private var cacheLoaded = false
    private val cacheLoadMutex = Mutex()
    private val cacheWriteMutex = Mutex()
    private val syncLock = Any()
    private var stateGeneration = 0L
    private var lastAppliedGeneration = 0L
    private var activeSyncCount = 0
    private var inFlightSync: InFlightRegistrySync? = null

    private data class InFlightRegistrySync(
        val generation: Long,
        val urlSnapshot: List<String>,
        val deferred: Deferred<List<LoadedBpxRegistry>>,
    )

    private val httpClient by lazy {
        BpxNetworkGuard.restrict(OkHttpClient.Builder().addInterceptor(GithubMirrorInterceptor()))
            .cookieJar(CookieJar.NO_COOKIES)
            .protocols(NetworkModule.resolveSharedNetworkProtocols())
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()
            .also { NetworkModule.registerIdleConnectionPool(it.connectionPool) }
    }

    internal fun downloadSource(request: Request, errorMessage: (Int) -> String): String =
        httpClient.newCall(request).execute().use { response ->
            require(response.isSuccessful) { errorMessage(response.code) }
            require(!response.body.source().request(2L * 1024 * 1024 + 1)) { "插件文件超过 2 MiB" }
            response.body.string()
        }

    suspend fun ensureLoaded(context: Context) {
        if (cacheLoaded) return
        val appContext = context.applicationContext
        withContext(Dispatchers.IO) {
            cacheLoadMutex.withLock {
                if (cacheLoaded) return@withLock
                val genAtStart = synchronized(syncLock) { stateGeneration }
                val urls = getSubscribedUrls(appContext)
                val cached = readRegistryCache(appContext)
                val restored = BpxRegistryCachePolicy.restoreForSubscribedUrls(cached, urls)
                synchronized(syncLock) {
                    if (stateGeneration == genAtStart) {
                        _subscribedUrlsFlow.value = urls
                        if (_loadedRegistriesFlow.value.isEmpty() && restored.isNotEmpty()) {
                            _loadedRegistriesFlow.value = restored
                        }
                    } else {
                        _subscribedUrlsFlow.value = getSubscribedUrls(appContext)
                    }
                    cacheLoaded = true
                }
            }
        }
    }

    fun getSubscribedUrls(context: Context): List<String> {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_BPX_REGISTRIES, Context.MODE_PRIVATE)
        val stored = prefs.getStringSet(KEY_REGISTRY_URLS, null)
        if (stored == null) return listOf(OFFICIAL_STARTER_REGISTRY_URL)
        return (listOf(OFFICIAL_STARTER_REGISTRY_URL) + stored).distinct()
    }

    private fun validateHttpsPublicUrl(rawUrl: String, label: String): String {
        val url = rawUrl.trim()
        val parsed = url.toHttpUrlOrNull()
        require(
            parsed != null && parsed.isHttps && parsed.username.isEmpty() &&
                parsed.password.isEmpty() && !BpxNetworkGuard.isBlockedHostName(parsed.host)
        ) { "请输入有效的公网 HTTPS ${label}链接" }
        return url
    }

    fun addSubscribedUrl(context: Context, rawUrl: String): Result<List<String>> = runCatching {
        val appContext = context.applicationContext
        val url = validateHttpsPublicUrl(rawUrl, "订阅源")
        val prefs = appContext.getSharedPreferences(PREFS_BPX_REGISTRIES, Context.MODE_PRIVATE)
        val next = (getSubscribedUrls(appContext) + url).distinct()
        prefs.edit().putStringSet(KEY_REGISTRY_URLS, next.toSet()).apply()
        synchronized(syncLock) {
            stateGeneration += 1
            _subscribedUrlsFlow.value = next
        }
        next
    }

    private fun pinPrefKey(sourceUrl: String): String =
        KEY_REGISTRY_PIN_PREFIX + BpxOfflineCodec.sha256Hex(sourceUrl.trim().toByteArray(Charsets.UTF_8))

    private fun readPinnedFingerprint(context: Context, sourceUrl: String): String? {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_BPX_REGISTRIES, Context.MODE_PRIVATE)
        return prefs.getString(pinPrefKey(sourceUrl), null)
    }

    private fun writePinnedFingerprint(context: Context, sourceUrl: String, fingerprint: String) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_BPX_REGISTRIES, Context.MODE_PRIVATE)
        prefs.edit().putString(pinPrefKey(sourceUrl), fingerprint).apply()
    }

    fun hasPinnedKey(context: Context, sourceUrl: String): Boolean {
        if (sourceUrl.trim() == OFFICIAL_STARTER_REGISTRY_URL) return false
        return !readPinnedFingerprint(context, sourceUrl).isNullOrBlank()
    }

    fun clearPinnedKey(context: Context, sourceUrl: String) {
        if (sourceUrl.trim() == OFFICIAL_STARTER_REGISTRY_URL) return
        val prefs = context.applicationContext.getSharedPreferences(PREFS_BPX_REGISTRIES, Context.MODE_PRIVATE)
        prefs.edit().remove(pinPrefKey(sourceUrl)).apply()
    }

    fun removeSubscribedUrl(context: Context, url: String): List<String> {
        val appContext = context.applicationContext
        val prefs = appContext.getSharedPreferences(PREFS_BPX_REGISTRIES, Context.MODE_PRIVATE)
        val next = (getSubscribedUrls(appContext) - url).filter { it != OFFICIAL_STARTER_REGISTRY_URL }.toSet()
        prefs.edit()
            .putStringSet(KEY_REGISTRY_URLS, next)
            .remove(pinPrefKey(url))
            .apply()
        val updated = getSubscribedUrls(appContext)
        synchronized(syncLock) {
            stateGeneration += 1
            _subscribedUrlsFlow.value = updated
            _loadedRegistriesFlow.value = BpxRegistryCachePolicy.filterForSubscribedUrls(
                _loadedRegistriesFlow.value,
                updated,
            )
        }
        AppScope.ioScope.launch {
            cacheWriteMutex.withLock {
                val latestUrls = getSubscribedUrls(appContext)
                val kept = readRegistryCache(appContext).filter { entry ->
                    latestUrls.any { it.trim() == entry.sourceUrl.trim() }
                }
                writeRegistryCache(appContext, kept)
            }
        }
        return updated
    }

    suspend fun fetchAllSubscribedRegistries(
        context: Context,
        forceNew: Boolean = false,
    ): List<LoadedBpxRegistry> {
        val appContext = context.applicationContext
        val deferred = synchronized(syncLock) {
            val urls = getSubscribedUrls(appContext)
            _subscribedUrlsFlow.value = urls
            val existing = inFlightSync
            if (!forceNew && existing != null && existing.deferred.isActive && existing.urlSnapshot == urls) {
                existing.deferred
            } else {
                val myGen = ++stateGeneration
                activeSyncCount += 1
                _isSyncingFlow.value = true
                AppScope.ioScope.async {
                    try {
                        val securityFailedUrls = mutableSetOf<String>()
                        val fetched = urls.map { url ->
                            fetchSingleRegistry(appContext, url) { isSecurityFailure ->
                                if (isSecurityFailure) securityFailedUrls += url
                            }
                        }
                        val latestUrls = getSubscribedUrls(appContext)
                        val visibleResults = BpxRegistryCachePolicy.filterForSubscribedUrls(fetched, latestUrls)
                        val shouldApply = synchronized(syncLock) {
                            if (myGen >= lastAppliedGeneration) {
                                lastAppliedGeneration = myGen
                                _subscribedUrlsFlow.value = latestUrls
                                _loadedRegistriesFlow.value = visibleResults
                                cacheLoaded = true
                                true
                            } else {
                                false
                            }
                        }
                        if (shouldApply) {
                            cacheWriteMutex.withLock {
                                val currentUrls = getSubscribedUrls(appContext)
                                val previous = readRegistryCache(appContext)
                                val merged = BpxRegistryCachePolicy.mergeForDiskCache(
                                    previousCached = previous,
                                    fetched = visibleResults,
                                    subscribedUrls = currentUrls,
                                    securityFailedUrls = securityFailedUrls,
                                )
                                writeRegistryCache(appContext, merged)
                            }
                        }
                        visibleResults
                    } finally {
                        synchronized(syncLock) {
                            if (inFlightSync?.generation == myGen) {
                                inFlightSync = null
                            }
                            activeSyncCount = (activeSyncCount - 1).coerceAtLeast(0)
                            _isSyncingFlow.value = activeSyncCount > 0
                        }
                    }
                }.also { created ->
                    inFlightSync = InFlightRegistrySync(
                        generation = myGen,
                        urlSnapshot = urls,
                        deferred = created,
                    )
                }
            }
        }
        return deferred.await()
    }

    private suspend fun fetchSingleRegistry(
        context: Context,
        url: String,
        onErrorKind: (isSecurityFailure: Boolean) -> Unit,
    ): LoadedBpxRegistry = runCatching {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "BiliPai-BPX-Registry/2.0")
            .get()
            .build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}")
            require(!resp.body.source().request(2L * 1024 * 1024 + 1)) { "仓库清单超过 2 MiB" }
            val manifest = json.decodeFromString(BpxRegistryManifest.serializer(), resp.body.string())
            require(manifest.registryVersion == BpxCompatibility.REGISTRY) {
                "不支持订阅源格式 v" + manifest.registryVersion + "，请检查订阅源或更新 BiliPai"
            }
            val isOfficial = url.trim() == OFFICIAL_STARTER_REGISTRY_URL
            val pinnedFingerprint = if (isOfficial) {
                OFFICIAL_STARTER_REGISTRY_KEY_FINGERPRINT
            } else {
                readPinnedFingerprint(context, url)
            }
            when (val decision = BpxRegistryKeyPinPolicy.evaluate(pinnedFingerprint, manifest.publicKeyPem)) {
                is BpxRegistryPinDecision.Trusted -> {
                    if (!isOfficial && decision.newlyPinned && decision.fingerprint != null) {
                        writePinnedFingerprint(context, url, decision.fingerprint)
                    }
                }
                is BpxRegistryPinDecision.KeyChanged -> {
                    val reason = when {
                        isOfficial -> "官方扩展源签名公钥校验未通过，已拦截信任；请确认网络环境或升级应用"
                        decision.actualFingerprint.isEmpty() ->
                            "订阅源移除了已钉扎的签名公钥，请确认来源安全后移除并重新添加"
                        else -> "订阅源签名公钥已变化，已拦截静默信任；确认安全后请移除并重新添加"
                    }
                    throw SecurityException(reason)
                }
            }
            val revokedInstalledIds = enforceRevocations(
                context = context,
                sourceUrl = url,
                revokedIds = manifest.revokedIds.toSet(),
            )
            LoadedBpxRegistry(
                sourceUrl = url,
                manifest = manifest,
                revokedInstalledIds = revokedInstalledIds,
            )
        }
    }.getOrElse { err ->
        if (err is CancellationException) throw err
        onErrorKind(err is SecurityException)
        LoadedBpxRegistry(
            sourceUrl = url,
            manifest = null,
            error = err.message ?: localizedString(R.string.w11_load_failed, "加载失败"),
        )
    }

    private fun registryCacheFile(context: Context): AtomicFile =
        AtomicFile(File(File(context.applicationContext.filesDir, REGISTRY_CACHE_DIR), REGISTRY_CACHE_FILE))

    private fun readRegistryCache(context: Context): List<CachedBpxRegistryEntry> {
        val atomicFile = registryCacheFile(context)
        if (!atomicFile.baseFile.exists()) return emptyList()
        return runCatching {
            atomicFile.openRead().bufferedReader(Charsets.UTF_8).use { reader ->
                json.decodeFromString<List<CachedBpxRegistryEntry>>(reader.readText())
            }
        }.getOrDefault(emptyList())
    }

    private fun writeRegistryCache(context: Context, entries: List<CachedBpxRegistryEntry>) {
        val atomicFile = registryCacheFile(context)
        if (entries.isEmpty()) {
            atomicFile.delete()
            return
        }
        atomicFile.baseFile.parentFile?.mkdirs()
        val stream = atomicFile.startWrite()
        try {
            stream.writer(Charsets.UTF_8).use { writer ->
                writer.write(json.encodeToString(entries))
                writer.flush()
            }
            atomicFile.finishWrite(stream)
        } catch (error: Exception) {
            atomicFile.failWrite(stream)
            throw error
        }
    }

    suspend fun downloadExtensionPreview(
        entry: BpxRegistryExtensionEntry,
        registrySourceUrl: String,
        registryPublicKeyPem: String? = null,
        revokedIds: Set<String> = emptySet(),
    ): Result<BpxPreviewPackage> =
        withContext(Dispatchers.IO) {
            runCatching {
                if (entry.id in revokedIds) {
                    throw SecurityException("该扩展已被订阅源吊销，已拦截安装")
                }
                BpxCompatibility.reason(entry)?.let { throw IllegalArgumentException(it) }
                val downloadUrl = validateHttpsPublicUrl(entry.downloadUrl, "扩展下载")
                val req = Request.Builder()
                    .url(downloadUrl)
                    .header("User-Agent", "BiliPai-BPX-Registry/2.0")
                    .get()
                    .build()
                val rawSource = httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        throw IllegalStateException(
                            localizedString(R.string.w17_dl_http_err_fmt, "下载失败: HTTP ${resp.code}", resp.code)
                        )
                    }
                    require(!resp.body.source().request(MAX_BPX_SOURCE_BYTES.toLong() + 1)) { "扩展文件过大" }
                    resp.body.string()
                }
                val rawBytes = rawSource.trim().toByteArray(Charsets.UTF_8)
                val trustStatus = BpxSignatureVerifier.evaluateTrust(
                    registrySourceUrl = registrySourceUrl,
                    registryPublicKeyPem = registryPublicKeyPem,
                    entry = entry,
                    rawPayloadBytes = rawBytes,
                )
                if (trustStatus == BpxTrustStatus.SIGNATURE_INVALID) {
                    throw SecurityException("扩展签名校验失败，已拦截安装")
                }
                val parsed = BpxOfflineCodec.parseBpxSource(
                    rawSource = rawSource,
                    sourceOrigin = "registry:$registrySourceUrl",
                    trustStatus = trustStatus,
                    changelog = entry.changelog.takeIf { it.isNotBlank() },
                    sourceFileName = entry.downloadUrl.substringAfterLast('/').takeIf { it.isNotBlank() },
                ).getOrThrow()
                if (entry.sha256.isNotBlank() && !entry.sha256.equals(parsed.sha256, ignoreCase = true)) {
                    throw SecurityException(localizedString(R.string.w17_bpx_sha_mismatch, "扩展包 SHA-256 校验不一致，已拦截安装"))
                }
                require(entry.id == parsed.manifest.id && entry.version == parsed.manifest.version) {
                    "仓库条目与扩展身份或版本不一致"
                }
                val fingerprint = if (!entry.signature.isNullOrBlank() && !registryPublicKeyPem.isNullOrBlank()) {
                    BpxOfflineCodec.sha256Hex(registryPublicKeyPem.trim().toByteArray())
                } else null
                parsed.copy(signerFingerprint = fingerprint)
            }
        }

    private suspend fun enforceRevocations(
        context: Context,
        sourceUrl: String,
        revokedIds: Set<String>,
    ): List<String> {
        if (revokedIds.isEmpty()) return emptyList()
        BpxInstaller.ensureLoaded(context)
        val targets = BpxRegistryRevocationPolicy.findRevokedInstalledRecords(
            registrySourceUrl = sourceUrl,
            revokedIds = revokedIds,
            installed = BpxInstaller.extensionsFlow.value,
        )
        if (targets.isEmpty()) return emptyList()
        val reason = "该扩展已被订阅源吊销，已自动停用"
        val disabledIds = mutableListOf<String>()
        for (record in targets) {
            BpxInstaller.disableForRevocation(context, record, reason)
            BpxRuntimeLogStore.append(record.manifest.id, "registry:revoked", BpxLogLevel.ERROR, reason)
            disabledIds += record.manifest.id
        }
        return disabledIds
    }

    fun hasNewerVersion(remoteVersion: String, installedVersion: String?): Boolean =
        BpxCompatibility.isNewer(remoteVersion, installedVersion)
}
