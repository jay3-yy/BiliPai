package com.android.purebilibili.feature.settings

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.json.JSONObject
import org.json.JSONTokener
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant
import com.android.purebilibili.R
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
    private const val RELEASES_API = "https://api.github.com/repos/jay3-yy/BiliPai/releases"
    private const val CONNECT_TIMEOUT_MS = 6000
    private const val READ_TIMEOUT_MS = 8000
    private val releaseJson = Json { ignoreUnknownKeys = true }

    suspend fun check(
        currentVersion: String,
        currentVersionCode: Int,
        includePrerelease: Boolean = false
    ): Result<AppUpdateCheckResult> = withContext(Dispatchers.IO) {
        runCatching {
            val release = fetchRemoteText(RELEASES_API, required = false)
                ?.let { selectLatestReleaseCandidate(it, includePrerelease = includePrerelease) }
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
                    fetchRemoteText(metadataUrl, required = false)
                }
                ?.let(::parseBuildMetadata)
            val verificationMetadata = assets
                .firstOrNull { it.isVerificationMetadata }
                ?.downloadUrl
                ?.let { metadataUrl ->
                    fetchRemoteText(metadataUrl, required = false)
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
        }
    }

    private fun fetchRemoteText(
        url: String,
        required: Boolean
    ): String? {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            setRequestProperty("User-Agent", "BiliPai-UpdateChecker")
        }
        return try {
            val responseCode = connection.responseCode
            if (responseCode !in 200..299) {
                if (required) {
                    throw IllegalStateException(localizedString(R.string.w16a_upd_api_err_fmt, "更新接口异常: HTTP $responseCode", responseCode))
                }
                return null
            }
            connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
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
            ?: "https://github.com/jay3-yy/BiliPai/releases"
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
