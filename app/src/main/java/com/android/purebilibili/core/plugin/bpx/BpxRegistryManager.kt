package com.android.purebilibili.core.plugin.bpx

import android.content.Context
import com.android.purebilibili.R
import com.android.purebilibili.core.network.GithubMirrorInterceptor
import com.android.purebilibili.core.network.NetworkModule
import com.android.purebilibili.core.util.localizedString
import java.security.KeyFactory
import java.security.PublicKey
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import java.util.Base64
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.CookieJar
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request

private const val PREFS_BPX_REGISTRIES = "bpx_registries"
private const val KEY_REGISTRY_URLS = "subscribed_urls"
private const val KEY_REGISTRY_PIN_PREFIX = "key_pin_"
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

object BpxRegistryManager {
    private val json = Json { ignoreUnknownKeys = true }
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
        val url = validateHttpsPublicUrl(rawUrl, "订阅源")
        val prefs = context.applicationContext.getSharedPreferences(PREFS_BPX_REGISTRIES, Context.MODE_PRIVATE)
        val next = (getSubscribedUrls(context) + url).toSet()
        prefs.edit().putStringSet(KEY_REGISTRY_URLS, next).apply()
        next.toList()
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
        val prefs = context.applicationContext.getSharedPreferences(PREFS_BPX_REGISTRIES, Context.MODE_PRIVATE)
        val next = (getSubscribedUrls(context) - url).filter { it != OFFICIAL_STARTER_REGISTRY_URL }.toSet()
        prefs.edit()
            .putStringSet(KEY_REGISTRY_URLS, next)
            .remove(pinPrefKey(url))
            .apply()
        return getSubscribedUrls(context)
    }

    suspend fun fetchAllSubscribedRegistries(context: Context): List<LoadedBpxRegistry> =
        withContext(Dispatchers.IO) {
            getSubscribedUrls(context).map { url ->
                runCatching {
                    val req = Request.Builder()
                        .url(url)
                        .header("User-Agent", "BiliPai-BPX-Registry/2.0")
                        .get()
                        .build()
                    httpClient.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}")
                        require(!resp.body.source().request(2L * 1024 * 1024 + 1)) { "仓库清单超过 2 MiB" }
                        val manifest = json.decodeFromString(BpxRegistryManifest.serializer(), resp.body.string())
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
                    LoadedBpxRegistry(
                        sourceUrl = url,
                        manifest = null,
                        error = err.message ?: localizedString(R.string.w11_load_failed, "加载失败"),
                    )
                }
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
                require(entry.minAppVersionCode <= com.android.purebilibili.BuildConfig.VERSION_CODE) {
                    "此扩展需要更新版本的应用"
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

    fun hasNewerVersion(remoteVersion: String, installedVersion: String?): Boolean {
        if (installedVersion.isNullOrBlank()) return false
        val r = parseSemVerTriplet(remoteVersion) ?: return remoteVersion != installedVersion
        val i = parseSemVerTriplet(installedVersion) ?: return remoteVersion != installedVersion
        if (r.first != i.first) return r.first > i.first
        if (r.second != i.second) return r.second > i.second
        return r.third > i.third
    }

    private fun parseSemVerTriplet(v: String): Triple<Int, Int, Int>? {
        val core = v.trim().removePrefix("v").substringBefore('-')
        val parts = core.split('.')
        if (parts.size < 3) return null
        val major = parts[0].toIntOrNull() ?: return null
        val minor = parts[1].toIntOrNull() ?: return null
        val patch = parts[2].toIntOrNull() ?: return null
        return Triple(major, minor, patch)
    }
}
