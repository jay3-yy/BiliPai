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
            if (mirror == null) throw error
            null
        }
        if (direct != null || mirror == null) return direct
        currentCoroutineContext().ensureActive()
        val candidate = selectLatestReleaseCandidate(fetch(mirror + RELEASES_API), includePrerelease)
            ?: return null
        return officialReleaseFromMirror(candidate)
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
        val request = Request.Builder()
            .url(url)
            .get()
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .header("User-Agent", "BiliPai-UpdateChecker")
            .build()
        return httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException(
                    localizedString(
                        R.string.w16a_upd_api_err_fmt,
                        "更新接口异常: HTTP ${response.code}",
                        response.code,
                    )
                )
            }
            response.body.string()
        }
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
