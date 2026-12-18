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
    "https://raw.githubusercontent.com/jay3-yy/BiliPai/main/plugins/bpx-cookbook/registry.json"

data class LoadedBpxRegistry(
    val sourceUrl: String,
    val manifest: BpxRegistryManifest?,
    val error: String? = null,
) {
    val isOfficial: Boolean
        get() = sourceUrl.trim() == OFFICIAL_STARTER_REGISTRY_URL
}

/**
 * 显式加密验签策略：
 * 当仓库提供公钥与签名时进行 RSA/ECDSA 严格验证；缺少公钥或签名绝不伪造为已验签，
 * 而是明确标记为 `COMMUNITY_UNVERIFIED` 或 `OFFICIAL_REGISTRY`（仅限官方内置仓库 + SHA-256 一致）。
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
        if (hasSig != hasPubKey) {
            return BpxTrustStatus.SIGNATURE_INVALID
        }
        if (hasPubKey && hasSig) {
            val verified = verifyPayloadSignature(
                publicKeyPem = registryPublicKeyPem.orEmpty(),
                signatureBase64 = entry.signature.orEmpty(),
                payload = rawPayloadBytes,
            )
            return if (verified) {
                if (isOfficial) BpxTrustStatus.OFFICIAL_REGISTRY else BpxTrustStatus.SIGNATURE_VERIFIED
            } else {
                BpxTrustStatus.SIGNATURE_INVALID
            }
        }
        return if (isOfficial && entry.sha256.isNotBlank()) {
            BpxTrustStatus.OFFICIAL_REGISTRY
        } else {
            BpxTrustStatus.COMMUNITY_UNVERIFIED
        }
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

    fun hasPinnedKey(context: Context, sourceUrl: String): Boolean =
        !readPinnedFingerprint(context, sourceUrl).isNullOrBlank()

    fun clearPinnedKey(context: Context, sourceUrl: String) {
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
                        when (val decision = BpxRegistryKeyPinPolicy.evaluate(readPinnedFingerprint(context, url), manifest.publicKeyPem)) {
                            is BpxRegistryPinDecision.Trusted -> {
                                if (decision.newlyPinned && decision.fingerprint != null) {
                                    writePinnedFingerprint(context, url, decision.fingerprint)
                                }
                            }
                            is BpxRegistryPinDecision.KeyChanged -> {
                                val reason = if (decision.actualFingerprint.isEmpty()) {
                                    "订阅源移除了已钉扎的签名公钥，请确认来源安全后移除并重新添加"
                                } else {
                                    "订阅源签名公钥已变化，已拦截静默信任；确认安全后请移除并重新添加"
                                }
                                throw SecurityException(reason)
                            }
                        }
                        LoadedBpxRegistry(sourceUrl = url, manifest = manifest)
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
