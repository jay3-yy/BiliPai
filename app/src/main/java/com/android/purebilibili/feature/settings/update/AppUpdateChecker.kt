package com.android.purebilibili.feature.settings

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import org.json.JSONTokener
import java.io.IOException
import java.time.Instant
import java.util.concurrent.TimeUnit
import com.android.purebilibili.R
import com.android.purebilibili.core.network.NetworkModule
import com.android.purebilibili.core.network.GithubMirrorInterceptor
import com.android.purebilibili.core.network.buildAppDns
import com.android.purebilibili.core.network.policy.resolveGithubMirrorPrefix
import com.android.purebilibili.core.store.GithubMirrorStore
import com.android.purebilibili.core.util.localizedString

data class AppUpdateAsset(
    val name: String,
    val downloadUrl: String,
    val sizeBytes: Long,
    val contentType: String,
    val digest: String = ""
) {
    val isApk: Boolean
        get() = name.endsWith(".apk", ignoreCase = true) ||
            contentType.equals("application/vnd.android.package-archive", ignoreCase = true)

    val isBuildMetadata: Boolean
        get() = name.equals("build-metadata.json", ignoreCase = true) ||
            name.endsWith("-build-metadata.json", ignoreCase = true)

    val isChecksumsFile: Boolean
        get() = name.equals("checksums.txt", ignoreCase = true) ||
            name.endsWith("-checksums.txt", ignoreCase = true)

    val isVerificationMetadata: Boolean
        get() = name.equals("verification-metadata.json", ignoreCase = true) ||
            name.endsWith("-verification-metadata.json", ignoreCase = true)

    val sha256Digest: String?
        get() = digest
            .takeIf { it.startsWith("sha256:", ignoreCase = true) }
            ?.substringAfter(':')
            ?.trim()
            ?.takeIf { it.isNotBlank() }
}

data class AppReleaseBuildArtifact(
    val name: String,
    val sha256: String,
    val sizeBytes: Long
)

data class AppReleaseBuildMetadata(
    val schemaVersion: Int = 1,
    val appId: String = "",
    val versionName: String = "",
    val versionCode: Int = 0,
    val gitCommitSha: String = "",
    val gitRef: String = "",
    val workflowRunId: String = "",
    val workflowRunUrl: String = "",
    val releaseTag: String = "",
    val generatedAt: String? = null,
    val artifacts: List<AppReleaseBuildArtifact> = emptyList()
)

data class AppReleaseVerificationMetadata(
    val attestationUrl: String = "",
    val bundleFileName: String = "",
    val predicateType: String = ""
)

data class AppUpdateCheckResult(
    val isUpdateAvailable: Boolean,
    val currentVersion: String,
    val latestVersion: String,
    val releaseUrl: String,
    val releaseNotes: String,
    val publishedAt: String?,
    val assets: List<AppUpdateAsset>,
    val message: String,
    val releaseIsImmutable: Boolean = false,
    val buildMetadata: AppReleaseBuildMetadata? = null,
    val verificationMetadata: AppReleaseVerificationMetadata? = null
)

internal data class AppUpdateReleaseCandidate(
    val tagName: String,
    val releaseUrl: String,
    val releaseNotes: String,
    val publishedAt: String?,
    val assets: List<AppUpdateAsset>,
    val isPrerelease: Boolean,
    val isImmutable: Boolean = false,
    val buildMetadata: AppReleaseBuildMetadata? = null
)

/**
 * GitHub REST API 未认证请求被限流（HTTP 403/429，未登录每小时仅 60 次，共享出口 IP 很容易用尽）。
 * 抛出后更新检查会退回不限额的 Release 网页源（releases.atom + expanded_assets）。
 */
internal class GitHubRateLimitException(message: String) : IOException(message)

object AppUpdateChecker {
    // 自动更新源指向本 fork 自己的 GitHub Release（owner/name 由 BuildConfig 注入）。
    private val RELEASES_API: String get() = AppUpdateRepository.apiReleasesUrl
    private const val CONNECT_TIMEOUT_MS = 6000L
    private const val READ_TIMEOUT_MS = 8000L
    private const val CALL_TIMEOUT_MS = 15000L
    private val releaseJson = Json { ignoreUnknownKeys = true }
    // 自定义镜像也只能接收公开请求，不附带业务 Cookie。
    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectionPool(NetworkModule.okHttpClient.connectionPool)
            .dns(buildAppDns())
            .proxySelector(NetworkModule.buildAppProxySelector())
            .addInterceptor(GithubMirrorInterceptor())
            .connectTimeout(CONNECT_TIMEOUT_MS, TimeUnit.MILLISECONDS)
            .readTimeout(READ_TIMEOUT_MS, TimeUnit.MILLISECONDS)
            .callTimeout(CALL_TIMEOUT_MS, TimeUnit.MILLISECONDS)
            .build()
    }

    suspend fun check(
        currentVersion: String,
        currentVersionCode: Int,
        includePrerelease: Boolean = false
    ): Result<AppUpdateCheckResult> = withContext(Dispatchers.IO) {
        try {
            val release = loadReleaseCandidate(GithubMirrorStore.getSync(), includePrerelease, ::fetchRemoteText)
                ?: throw IllegalStateException(
                    if (includePrerelease) {
                        localizedString(R.string.w16a_upd_no_pre_apk, "未获取到包含安装包的测试版 Release")
                    } else {
                        localizedString(R.string.w16a_upd_no_rel_apk, "未获取到包含安装包的稳定版 Release")
                    }
                )

            val latestTag = release.tagName
            val latestVersion = normalizeVersion(latestTag)
            if (latestVersion.isEmpty()) {
                throw IllegalStateException(localizedString(R.string.w16a_upd_no_ver, "未获取到有效版本号"))
            }

            val releaseUrl = release.releaseUrl
            val releaseNotes = release.releaseNotes
            val publishedAt = release.publishedAt
            val assets = release.assets
            val buildMetadata = assets
                .firstOrNull { it.isBuildMetadata }
                ?.downloadUrl
                ?.let { metadataUrl ->
                    fetchOptionalMetadata(metadataUrl)
                }
                ?.let(::parseBuildMetadata)
            val verificationMetadata = assets
                .firstOrNull { it.isVerificationMetadata }
                ?.downloadUrl
                ?.let { metadataUrl ->
                    fetchOptionalMetadata(metadataUrl)
                }
                ?.let(::parseVerificationMetadata)
            val updateAvailable = shouldOfferUpdate(
                currentVersion = currentVersion,
                currentVersionCode = currentVersionCode,
                latestVersion = latestVersion,
                buildMetadata = buildMetadata
            )
            val message = if (updateAvailable) {
                localizedString(R.string.w16a_upd_found_fmt, "发现新版本 v$latestVersion", latestVersion)
            } else {
                localizedString(R.string.w16a_upd_up_to_date, "已是最新版本")
            }

            Result.success(
                AppUpdateCheckResult(
                    isUpdateAvailable = updateAvailable,
                    currentVersion = normalizeVersion(currentVersion),
                    latestVersion = latestVersion,
                    releaseUrl = releaseUrl,
                    releaseNotes = releaseNotes,
                    publishedAt = publishedAt,
                    assets = assets,
                    message = message,
                    releaseIsImmutable = release.isImmutable,
                    buildMetadata = buildMetadata,
                    verificationMetadata = verificationMetadata
                )
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            Result.failure(error)
        }
    }

    // 仅本仓库公开 Release 列表可回退到用户指定的镜像，不开放通用 GitHub API 代理。
    internal suspend fun loadReleaseCandidate(
        settings: AppUpdateMirrorPreference,
        includePrerelease: Boolean,
        fetch: suspend (String) -> String,
    ): AppUpdateReleaseCandidate? {
        val mirror = if (settings.enabled) resolveGithubMirrorPrefix(settings.source, settings.customPrefix) else null
        val direct = try {
            selectLatestReleaseCandidate(fetch(RELEASES_API), includePrerelease)
        } catch (error: IOException) {
            // GitHub API 被限流时，先退回不限额的 Release 网页源（Atom + 资产列表），
            // 避免共享出口 IP 用尽 60 次/小时配额后“检查更新”直接报 HTTP 403。
            val webFallback = if (error is GitHubRateLimitException) {
                try {
                    loadReleaseCandidateFromWeb(fetch, includePrerelease)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (webError: IOException) {
                    null
                }
            } else {
                null
            }
            if (webFallback != null) return webFallback
            if (mirror == null) throw error
            null
        }
        if (direct != null || mirror == null) return direct
        currentCoroutineContext().ensureActive()
        val candidate = selectLatestReleaseCandidate(fetch(mirror + RELEASES_API), includePrerelease)
            ?: return null
        return officialReleaseFromMirror(candidate)
    }

    /**
     * 不经过 GitHub REST API 的更新源：
     * 1. 读取 `releases.atom`（与 Releases 页面同一份公开数据，不受 API 配额限制）拿到标签、时间与说明；
     * 2. 读取 `releases/expanded_assets/<tag>` 网页片段拿到资产名、下载地址、大小与 sha256。
     * 资产下载链接仍固定为本仓库官方 Release 地址，校验逻辑与 API 源一致。
     */
    internal suspend fun loadReleaseCandidateFromWeb(
        fetch: suspend (String) -> String,
        includePrerelease: Boolean,
    ): AppUpdateReleaseCandidate? {
        val atom = fetch("${AppUpdateRepository.webReleasesUrl}.atom")
        val entries = parseReleaseAtomFeed(atom)
        for (entry in entries) {
            if (!includePrerelease && (entry.isPrerelease || isPrereleaseVersion(entry.tagName))) continue
            val assets = try {
                parseExpandedAssetsHtml(
                    html = fetch("${AppUpdateRepository.webReleasesUrl}/expanded_assets/${entry.tagName}"),
                    tagName = entry.tagName,
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: IOException) {
                continue
            }
            if (assets.none(AppUpdateAsset::isApk)) continue
            return entry.copy(assets = assets)
        }
        return null
    }

    /** 解析 GitHub `releases.atom` 订阅源；条目按发布时间倒序返回。 */
    internal fun parseReleaseAtomFeed(atomXml: String): List<AppUpdateReleaseCandidate> {
        return Regex("<entry>(.*?)</entry>", RegexOption.DOT_MATCHES_ALL)
            .findAll(atomXml)
            .mapNotNull { match ->
                val entry = match.groupValues[1]
                val hrefs = Regex("<link[^>]*href=\"([^\"]+)\"[^>]*>").findAll(entry)
                    .map { it.groupValues[1] }
                    .toList()
                val releaseLink = hrefs.firstOrNull { it.contains("/releases/tag/") }.orEmpty()
                val tagName = releaseLink.substringAfter("/releases/tag/", "").trim().ifBlank {
                    Regex("<id>[^<]*/([^/<]+)</id>").find(entry)?.groupValues?.get(1).orEmpty().trim()
                }
                if (tagName.isBlank()) return@mapNotNull null
                val updated = Regex("<updated>([^<]+)</updated>").find(entry)
                    ?.groupValues?.get(1)?.trim()?.takeIf { it.isNotBlank() }
                val contentHtml = Regex("<content[^>]*>(.*?)</content>", RegexOption.DOT_MATCHES_ALL)
                    .find(entry)?.groupValues?.get(1).orEmpty()
                AppUpdateReleaseCandidate(
                    tagName = tagName,
                    releaseUrl = releaseLink.ifBlank { "${AppUpdateRepository.webReleasesUrl}/tag/$tagName" },
                    releaseNotes = atomHtmlToReleaseNotes(contentHtml),
                    publishedAt = updated,
                    assets = emptyList(),
                    isPrerelease = isPrereleaseVersion(tagName),
                    isImmutable = false,
                )
            }
            .sortedByDescending { it.publishedAt.orEmpty() }
            .toList()
    }

    /** 解析 `releases/expanded_assets/<tag>` 网页片段中的资产列表（名称、下载地址、大小、sha256）。 */
    internal fun parseExpandedAssetsHtml(html: String, tagName: String): List<AppUpdateAsset> {
        return Regex("<li[^>]*>(.*?)</li>", RegexOption.DOT_MATCHES_ALL)
            .findAll(html)
            .mapNotNull { match ->
                val row = match.groupValues[1]
                val href = Regex("href=\"([^\"]*/releases/download/[^\"]+)\"").find(row)
                    ?.groupValues?.get(1)?.trim().orEmpty()
                if (href.isBlank()) return@mapNotNull null
                val encodedName = href.substringAfterLast('/').substringBefore('?')
                val name = runCatching { java.net.URLDecoder.decode(encodedName, "UTF-8") }
                    .getOrDefault(encodedName)
                if (name.isBlank()) return@mapNotNull null
                val downloadUrl = if (href.startsWith("http://") || href.startsWith("https://")) {
                    href
                } else {
                    "https://github.com$href"
                }
                val digest = Regex("sha256:[0-9a-fA-F]{64}").find(row)?.value.orEmpty()
                val sizeBytes = parseAssetSizeBytes(
                    Regex(">\\s*([0-9]+(?:\\.[0-9]+)?)\\s*(Bytes|KB|MB|GB)\\s*<", RegexOption.IGNORE_CASE)
                        .find(row)?.let { "${it.groupValues[1]} ${it.groupValues[2]}" }
                )
                AppUpdateAsset(
                    name = name,
                    downloadUrl = downloadUrl,
                    sizeBytes = sizeBytes,
                    contentType = assetContentTypeForName(name),
                    digest = digest,
                )
            }
            .toList()
    }

    private fun parseAssetSizeBytes(text: String?): Long {
        if (text.isNullOrBlank()) return 0L
        val parts = text.trim().split(Regex("\\s+"))
        val value = parts.getOrNull(0)?.toDoubleOrNull() ?: return 0L
        val multiplier = when (parts.getOrNull(1)?.lowercase()) {
            "gb" -> 1024.0 * 1024.0 * 1024.0
            "mb" -> 1024.0 * 1024.0
            "kb" -> 1024.0
            else -> 1.0
        }
        return (value * multiplier).toLong()
    }

    private fun assetContentTypeForName(name: String): String = when {
        name.endsWith(".apk", ignoreCase = true) -> "application/vnd.android.package-archive"
        name.endsWith(".json", ignoreCase = true) -> "application/json"
        name.endsWith(".txt", ignoreCase = true) -> "text/plain"
        else -> "application/octet-stream"
    }

    /** 把 Atom 中的转义 HTML 说明还原成更新弹窗可解析的 Markdown 风格文本。 */
    private fun atomHtmlToReleaseNotes(rawContent: String): String {
        var text = decodeHtmlEntities(rawContent)
        text = Regex("<h[1-6][^>]*>(.*?)</h[1-6]>", RegexOption.DOT_MATCHES_ALL).replace(text) { match ->
            "## " + match.groupValues[1].replace(Regex("<[^>]+>"), "").trim()
        }
        text = Regex("<li[^>]*>(.*?)</li>", RegexOption.DOT_MATCHES_ALL).replace(text) { match ->
            "- " + match.groupValues[1].replace(Regex("<[^>]+>"), "").trim()
        }
        text = text.replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), "\n")
        text = text.replace(Regex("</(p|div|pre|ul|ol)>", RegexOption.IGNORE_CASE), "\n")
        text = text.replace(Regex("<[^>]+>"), "")
        return text
            .lineSequence()
            .map { it.trimEnd() }
            .joinToString("\n")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
            .take(4000)
    }

    private fun decodeHtmlEntities(text: String): String {
        var result = text
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&#x27;", "'")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
        result = Regex("&#(\\d+);").replace(result) { match ->
            match.groupValues[1].toIntOrNull()?.let { codePoint -> String(Character.toChars(codePoint)) } ?: match.value
        }
        return result
    }

    // 镜像只能提示版本。下载链接固定为该仓库、该标签的官方 APK，不能由镜像自证校验值。
    private fun officialReleaseFromMirror(candidate: AppUpdateReleaseCandidate): AppUpdateReleaseCandidate? {
        val tag = candidate.tagName
        if (!tag.matches(Regex("[vV]?[0-9][A-Za-z0-9._+ -]*"))) return null
        val releases = AppUpdateRepository.webReleasesUrl.toHttpUrl()
        val assets = candidate.assets.mapNotNull { asset ->
            if (!asset.name.endsWith(".apk", ignoreCase = true) ||
                asset.name.any { it == '/' || it == '\\' || it.isISOControl() }
            ) return@mapNotNull null
            val official = releases.newBuilder().addPathSegment("download").addPathSegment(tag)
                .addPathSegment(asset.name).build()
            if (asset.downloadUrl != official.toString()) return@mapNotNull null
            asset.copy(digest = "")
        }
        if (assets.isEmpty()) return null
        return candidate.copy(
            releaseUrl = releases.newBuilder().addPathSegment("tag").addPathSegment(tag).build().toString(),
            assets = assets,
            isImmutable = false,
            buildMetadata = null,
        )
    }

    private suspend fun fetchOptionalMetadata(url: String): String? = try {
        fetchRemoteText(url)
    } catch (error: IOException) {
        currentCoroutineContext().ensureActive()
        com.android.purebilibili.core.util.Logger.w("AppUpdate", "Optional metadata unavailable: ${error.javaClass.simpleName}")
        null
    }

    private suspend fun fetchRemoteText(url: String): String {
        currentCoroutineContext().ensureActive()
        val isApiRequest = url.toHttpUrl().host.equals("api.github.com", ignoreCase = true)
        val requestBuilder = Request.Builder()
            .url(url)
            .get()
            .header("User-Agent", "BiliPai-UpdateChecker")
        if (isApiRequest) {
            requestBuilder
                .header("Accept", "application/vnd.github+json")
                .header("X-GitHub-Api-Version", "2022-11-28")
        } else {
            requestBuilder.header("Accept", "*/*")
        }
        return httpClient.newCall(requestBuilder.build()).execute().use { response ->
            val bodyText = response.body.string()
            if (!response.isSuccessful) {
                if (isRateLimitedResponse(
                        code = response.code,
                        remaining = response.header("X-RateLimit-Remaining"),
                        retryAfter = response.header("Retry-After"),
                        body = bodyText,
                    )
                ) {
                    throw GitHubRateLimitException(
                        localizedString(
                            R.string.w16a_upd_rate_limited,
                            "GitHub 更新接口暂时被限流，请稍后重试",
                        )
                    )
                }
                throw IOException(
                    localizedString(
                        R.string.w16a_upd_api_err_fmt,
                        "更新接口异常: HTTP ${response.code}",
                        response.code,
                    )
                )
            }
            bodyText
        }
    }

    private fun isRateLimitedResponse(
        code: Int,
        remaining: String?,
        retryAfter: String?,
        body: String,
    ): Boolean {
        if (code == 429) return true
        if (code != 403) return false
        return remaining == "0" ||
            !retryAfter.isNullOrBlank() ||
            body.contains("rate limit", ignoreCase = true)
    }

    internal fun normalizeVersion(version: String): String = com.android.purebilibili.data.repository.ReleaseVersionPolicy.normalizeVersion(version)
    internal fun isRemoteNewer(localVersion: String, remoteVersion: String): Boolean = com.android.purebilibili.data.repository.ReleaseVersionPolicy.isRemoteNewer(localVersion, remoteVersion)

    internal fun shouldOfferUpdate(
        currentVersion: String,
        currentVersionCode: Int,
        latestVersion: String,
        buildMetadata: AppReleaseBuildMetadata?
    ): Boolean {
        val remoteVersionCode = buildMetadata?.versionCode ?: 0
        if (currentVersionCode > 0 && remoteVersionCode > 0) {
            return remoteVersionCode > currentVersionCode
        }

        val currentEpoch = parseVersionParts(normalizeVersion(currentVersion)).firstOrNull()
        val latestEpoch = parseVersionParts(normalizeVersion(latestVersion)).firstOrNull()
        return currentEpoch != null &&
            currentEpoch == latestEpoch &&
            isRemoteNewer(currentVersion, latestVersion)
    }

    internal fun parseVersionParts(version: String): List<Int> = com.android.purebilibili.data.repository.ReleaseVersionPolicy.parseVersionParts(version)

    private fun isPrereleaseVersion(version: String): Boolean {
        val normalized = normalizeVersion(version).lowercase()
        return normalized.contains("alpha") || normalized.contains("beta") || normalized.contains("rc")
    }

    internal fun selectLatestReleaseCandidate(
        rawReleaseJson: String,
        includePrerelease: Boolean = false
    ): AppUpdateReleaseCandidate? {
        val releasesJson = runCatching {
            releaseJson.parseToJsonElement(rawReleaseJson).jsonArray
        }.getOrNull() ?: return null

        val candidates = releasesJson
            .mapNotNull { releaseElement ->
                parseReleaseCandidateElement(releaseElement)
            }
            .filter { (includePrerelease || !it.isPrerelease) && it.assets.any(AppUpdateAsset::isApk) }

        return candidates
            .mapNotNull { candidate ->
                candidate.publishedAt
                    ?.let { publishedAt -> runCatching { Instant.parse(publishedAt) }.getOrNull() }
                    ?.let { publishedAt -> candidate to publishedAt }
            }
            .maxByOrNull { (_, publishedAt) -> publishedAt }
            ?.first
            ?: candidates.firstOrNull()
    }

    private fun parseReleaseCandidateElement(
        releaseElement: JsonElement
    ): AppUpdateReleaseCandidate? {
        val releaseObject = releaseElement.jsonObject
        val isDraft = releaseObject["draft"]?.jsonPrimitive?.content?.toBooleanStrictOrNull() ?: false
        if (isDraft) return null
        val tagName = releaseObject["tag_name"]?.jsonPrimitive?.content.orEmpty().trim()
        if (tagName.isBlank()) return null
        val releaseUrl = releaseObject["html_url"]?.jsonPrimitive?.content
            ?.takeIf { it.isNotBlank() }
            ?: AppUpdateRepository.webReleasesUrl
        val releaseNotes = releaseObject["body"]?.jsonPrimitive?.content.orEmpty().trim()
        val publishedAt = releaseObject["published_at"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
        val isPrerelease = releaseObject["prerelease"]?.jsonPrimitive?.content?.toBooleanStrictOrNull() ?: false
        val isImmutable = releaseObject["immutable"]?.jsonPrimitive?.content?.toBooleanStrictOrNull() ?: false
        val assets = parseReleaseAssets(releaseObject.toString())
        return AppUpdateReleaseCandidate(
            tagName = tagName,
            releaseUrl = releaseUrl,
            releaseNotes = releaseNotes,
            publishedAt = publishedAt,
            assets = assets,
            isPrerelease = isPrerelease,
            isImmutable = isImmutable
        )
    }

    internal fun parseReleaseAssets(rawReleaseJson: String): List<AppUpdateAsset> {
        val assetsJson = runCatching {
            releaseJson
                .parseToJsonElement(rawReleaseJson)
                .jsonObject["assets"]
                ?.jsonArray
        }.getOrNull() ?: return emptyList()

        return buildList {
            for (assetElement in assetsJson) {
                val assetJson = assetElement.jsonObject
                val asset = AppUpdateAsset(
                    name = assetJson["name"]?.jsonPrimitive?.content.orEmpty().trim(),
                    downloadUrl = assetJson["browser_download_url"]?.jsonPrimitive?.content.orEmpty().trim(),
                    sizeBytes = assetJson["size"]?.jsonPrimitive?.content?.toLongOrNull() ?: 0L,
                    contentType = assetJson["content_type"]?.jsonPrimitive?.content.orEmpty().trim(),
                    digest = assetJson["digest"]?.jsonPrimitive?.content.orEmpty().trim()
                )
                if (asset.name.isBlank() || asset.downloadUrl.isBlank()) continue
                add(asset)
            }
        }
    }

    internal fun parseReleaseAssets(releaseJson: JSONObject): List<AppUpdateAsset> {
        return parseReleaseAssets(releaseJson.toString())
    }

    internal fun parseBuildMetadata(rawMetadataJson: String): AppReleaseBuildMetadata? {
        val metadataObject = runCatching {
            releaseJson.parseToJsonElement(rawMetadataJson).jsonObject
        }.getOrNull() ?: return null

        val artifacts = metadataObject["artifacts"]
            ?.jsonArray
            ?.mapNotNull { element ->
                val artifact = element.jsonObject
                val name = artifact["name"]?.jsonPrimitive?.content.orEmpty().trim()
                val sha256 = artifact["sha256"]?.jsonPrimitive?.content.orEmpty().trim()
                if (name.isBlank() || sha256.isBlank()) return@mapNotNull null
                AppReleaseBuildArtifact(
                    name = name,
                    sha256 = sha256,
                    sizeBytes = artifact["sizeBytes"]?.jsonPrimitive?.content?.toLongOrNull() ?: 0L
                )
            }
            .orEmpty()

        return AppReleaseBuildMetadata(
            schemaVersion = metadataObject["schemaVersion"]?.jsonPrimitive?.content?.toIntOrNull() ?: 1,
            appId = metadataObject["appId"]?.jsonPrimitive?.content.orEmpty(),
            versionName = metadataObject["versionName"]?.jsonPrimitive?.content.orEmpty(),
            versionCode = metadataObject["versionCode"]?.jsonPrimitive?.content?.toIntOrNull() ?: 0,
            gitCommitSha = metadataObject["gitCommitSha"]?.jsonPrimitive?.content.orEmpty(),
            gitRef = metadataObject["gitRef"]?.jsonPrimitive?.content.orEmpty(),
            workflowRunId = metadataObject["workflowRunId"]?.jsonPrimitive?.content.orEmpty(),
            workflowRunUrl = metadataObject["workflowRunUrl"]?.jsonPrimitive?.content.orEmpty(),
            releaseTag = metadataObject["releaseTag"]?.jsonPrimitive?.content.orEmpty(),
            generatedAt = metadataObject["generatedAt"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() },
            artifacts = artifacts
        )
    }

    internal fun parseVerificationMetadata(rawMetadataJson: String): AppReleaseVerificationMetadata? {
        val metadataObject = runCatching {
            releaseJson.parseToJsonElement(rawMetadataJson).jsonObject
        }.getOrNull() ?: return null

        val attestationUrl = metadataObject["attestationUrl"]
            ?.jsonPrimitive
            ?.content
            .orEmpty()
            .trim()
        if (attestationUrl.isBlank()) return null

        return AppReleaseVerificationMetadata(
            attestationUrl = attestationUrl,
            bundleFileName = metadataObject["bundleFileName"]
                ?.jsonPrimitive
                ?.content
                .orEmpty()
                .trim(),
            predicateType = metadataObject["predicateType"]
                ?.jsonPrimitive
                ?.content
                .orEmpty()
                .trim()
        )
    }
}
