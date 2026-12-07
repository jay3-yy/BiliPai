package com.android.purebilibili.feature.settings

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.android.purebilibili.MainActivity
import com.android.purebilibili.R
import com.android.purebilibili.core.notification.liveupdate.LiveUpdateDownloadState
import com.android.purebilibili.core.notification.liveupdate.LiveUpdateNotificationFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import com.android.purebilibili.core.util.localizedString

private const val APP_UPDATE_WORK_NAME = "app_update_download"
private const val APP_UPDATE_WORK_TAG = "app_update_download"
private const val KEY_ASSET_NAME = "asset_name"
private const val KEY_ASSET_URL = "asset_url"
private const val KEY_MIRROR_URL = "mirror_url"
private const val KEY_ASSET_SIZE = "asset_size"
private const val KEY_EXPECTED_SHA256 = "expected_sha256"
private const val KEY_RELEASE_VERSION = "release_version"
private const val KEY_DOWNLOADED_BYTES = "downloaded_bytes"
private const val KEY_TOTAL_BYTES = "total_bytes"
private const val KEY_FILE_PATH = "file_path"
private const val KEY_ERROR_MESSAGE = "error_message"
private const val KEY_GITHUB_FALLBACK = "github_fallback"

private class AppUpdateChecksumException : IOException(localizedString(R.string.w16a_upd_sha_fail, "安装包 SHA-256 校验失败"))

internal class AppUpdateDownloadWorker(
    context: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(context, workerParams) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val assetName = inputData.getString(KEY_ASSET_NAME)?.takeIf(String::isNotBlank)
            ?: return@withContext Result.failure(errorData(localizedString(R.string.w16a_upd_missing_name, "更新安装包名称缺失")))
        val assetUrl = inputData.getString(KEY_ASSET_URL)?.takeIf(String::isNotBlank)
            ?: return@withContext Result.failure(errorData(localizedString(R.string.w16a_upd_missing_url, "更新下载地址缺失")))
        val expectedSha256 = inputData.getString(KEY_EXPECTED_SHA256)
            ?.lowercase()
            ?.takeIf(String::isNotBlank)
        val mirrorUrl = inputData.getString(KEY_MIRROR_URL)?.takeIf(String::isNotBlank)
        if (mirrorUrl != null && !isAppUpdateSha256(expectedSha256)) {
            return@withContext Result.failure(errorData(localizedString(R.string.w16a_upd_no_sha_gh, "此版本未提供 SHA-256，请使用 GitHub 下载")))
        }
        val declaredSize = inputData.getLong(KEY_ASSET_SIZE, 0L).coerceAtLeast(0L)
        val releaseVersion = inputData.getString(KEY_RELEASE_VERSION).orEmpty().trim()
        val updateDir = resolveAppUpdateCacheDir(applicationContext.cacheDir).apply { mkdirs() }
        val outputFile = File(updateDir, sanitizeAppUpdateFileName(assetName))
        val officialPartFile = File(updateDir, "$id.part")
        val mirrorPartFile = File(updateDir, "$id.mirror.part")
        val workContext = currentCoroutineContext()

        try {
            setForeground(createForegroundInfo(releaseVersion = releaseVersion, progressPercent = 0))
            var completedPart = officialPartFile
            var usedGitHubFallback = false
            val totalBytes = if (mirrorUrl == null) {
                downloadApk(assetUrl, officialPartFile, declaredSize, expectedSha256, releaseVersion)
            } else {
                try {
                    downloadApk(mirrorUrl, mirrorPartFile, declaredSize, expectedSha256, releaseVersion).also {
                        completedPart = mirrorPartFile
                    }
                } catch (error: IOException) {
                    workContext.ensureActive()
                    mirrorPartFile.delete()
                    usedGitHubFallback = true
                    setForeground(createForegroundInfo(releaseVersion, progressPercent = 0))
                    downloadApk(
                        url = assetUrl,
                        partFile = officialPartFile,
                        declaredSize = declaredSize,
                        expectedSha256 = expectedSha256,
                        releaseVersion = releaseVersion,
                        usedGitHubFallback = true,
                    )
                }
            }
            workContext.ensureActive()
            Files.move(completedPart.toPath(), outputFile.toPath(), StandardCopyOption.REPLACE_EXISTING)
            officialPartFile.delete()
            mirrorPartFile.delete()
            Result.success(
                Data.Builder()
                    .putString(KEY_FILE_PATH, outputFile.absolutePath)
                    .putLong(KEY_DOWNLOADED_BYTES, outputFile.length())
                    .putLong(KEY_TOTAL_BYTES, totalBytes)
                    .putBoolean(KEY_GITHUB_FALLBACK, usedGitHubFallback)
                    .build()
            )
        } catch (error: CancellationException) {
            throw error
        } catch (error: AppUpdateChecksumException) {
            officialPartFile.delete()
            Result.failure(errorData(error.message.orEmpty()))
        } catch (error: IOException) {
            Result.retry()
        } catch (error: Exception) {
            officialPartFile.delete()
            mirrorPartFile.delete()
            Result.failure(errorData(error.message ?: localizedString(R.string.w8s_update_download_failed_msg, "更新下载失败")))
        } finally {
            if (!workContext.isActive) {
                officialPartFile.delete()
                mirrorPartFile.delete()
            }
        }
    }

    private suspend fun downloadApk(
        url: String,
        partFile: File,
        declaredSize: Long,
        expectedSha256: String?,
        releaseVersion: String,
        usedGitHubFallback: Boolean = false,
    ): Long {
        val downloadContext = currentCoroutineContext()
        var existingBytes = partFile.length()
        var connection = openDownloadConnection(url, existingBytes)
        try {
            setProgress(progressData(existingBytes, declaredSize, usedGitHubFallback))
            var responseCode = connection.responseCode
            if (responseCode == 416 && existingBytes > 0L) {
                connection.disconnect()
                partFile.delete()
                existingBytes = 0L
                connection = openDownloadConnection(url, existingBytes)
                responseCode = connection.responseCode
            }
            val partialResponse = responseCode == HttpURLConnection.HTTP_PARTIAL
            if (responseCode != HttpURLConnection.HTTP_OK && !partialResponse) {
                throw IOException(localizedString(R.string.w16a_upd_dl_http_fmt, "更新下载失败: HTTP $responseCode", responseCode))
            }
            if (partialResponse && connection.getHeaderField("Content-Range")?.startsWith("bytes $existingBytes-") != true) {
                partFile.delete()
                throw IOException(localizedString(R.string.w16a_upd_range_mismatch, "更新下载的续传范围不匹配"))
            }
            if (!partialResponse) existingBytes = 0L
            val totalBytes = declaredSize.takeIf { it > 0L }
                ?: connection.contentLengthLong.takeIf { it > 0L }?.plus(existingBytes)
                ?: 0L
            var downloadedBytes = existingBytes
            var lastProgressReport = SystemClock.elapsedRealtime()
            var lastNotifiedPercent = resolveDownloadPercent(downloadedBytes, totalBytes)
            var lastNotificationReport = lastProgressReport
            setProgress(progressData(downloadedBytes, totalBytes, usedGitHubFallback))
            if (lastNotifiedPercent > 0) {
                setForeground(createForegroundInfo(releaseVersion, lastNotifiedPercent))
            }
            connection.inputStream.use { input ->
                FileOutputStream(partFile, partialResponse && existingBytes > 0L).use { output ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    while (true) {
                        downloadContext.ensureActive()
                        val read = input.read(buffer)
                        if (read < 0) break
                        downloadedBytes += read
                        if (totalBytes > 0L && downloadedBytes > totalBytes) {
                            throw IOException(localizedString(R.string.w16a_upd_size_exceeded, "安装包超过预期大小"))
                        }
                        output.write(buffer, 0, read)
                        val now = SystemClock.elapsedRealtime()
                        if (now - lastProgressReport >= 250L) {
                            setProgress(progressData(downloadedBytes, totalBytes, usedGitHubFallback))
                            lastProgressReport = now
                            val currentPercent = resolveDownloadPercent(downloadedBytes, totalBytes)
                            if (currentPercent != lastNotifiedPercent &&
                                (currentPercent >= 100 || now - lastNotificationReport >= 500L)
                            ) {
                                lastNotifiedPercent = currentPercent
                                lastNotificationReport = now
                                setForeground(createForegroundInfo(releaseVersion, currentPercent))
                            }
                        }
                    }
                }
            }
            if (downloadedBytes == 0L || (totalBytes > 0L && downloadedBytes != totalBytes)) {
                throw IOException(localizedString(R.string.w16a_upd_incomplete, "安装包下载不完整"))
            }
            if (expectedSha256 != null && !sha256(partFile).equals(expectedSha256, ignoreCase = true)) {
                throw AppUpdateChecksumException()
            }
            return downloadedBytes
        } finally {
            connection.disconnect()
        }
    }

    override suspend fun getForegroundInfo(): ForegroundInfo = createForegroundInfo(
        releaseVersion = inputData.getString(KEY_RELEASE_VERSION).orEmpty().trim(),
        progressPercent = 0,
    )

    private fun createForegroundInfo(
        releaseVersion: String = "",
        progressPercent: Int = 0,
    ): ForegroundInfo {
        val notificationId = APP_UPDATE_WORK_NAME.hashCode()
        val baseTitle = applicationContext.getString(R.string.live_update_app_update_title)
        val title = if (releaseVersion.isNotEmpty()) "$baseTitle v$releaseVersion" else baseTitle
        val launchIntent = PendingIntent.getActivity(
            applicationContext,
            notificationId,
            Intent(applicationContext, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = LiveUpdateNotificationFactory.buildDownloadNotification(
            context = applicationContext,
            state = LiveUpdateDownloadState(
                title = title,
                progressPercent = progressPercent,
            ),
            contentIntent = launchIntent,
        )
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(notificationId, notification, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            ForegroundInfo(notificationId, notification)
        }
    }

    private fun resolveDownloadPercent(downloadedBytes: Long, totalBytes: Long): Int {
        if (totalBytes <= 0L) return 0
        return ((downloadedBytes * 100L) / totalBytes).toInt().coerceIn(0, 100)
    }

    private fun openDownloadConnection(url: String, existingBytes: Long): HttpURLConnection {
        return (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 30_000
            setRequestProperty("Accept", "application/octet-stream")
            setRequestProperty("Accept-Encoding", "identity")
            setRequestProperty("User-Agent", "BiliPai-AppUpdate")
            if (existingBytes > 0L) setRequestProperty("Range", "bytes=$existingBytes-")
        }
    }

    private fun progressData(downloadedBytes: Long, totalBytes: Long, usedGitHubFallback: Boolean): Data = Data.Builder()
        .putLong(KEY_DOWNLOADED_BYTES, downloadedBytes.coerceAtLeast(0L))
        .putLong(KEY_TOTAL_BYTES, totalBytes.coerceAtLeast(0L))
        .putBoolean(KEY_GITHUB_FALLBACK, usedGitHubFallback)
        .build()

    private fun errorData(message: String): Data = Data.Builder()
        .putString(KEY_ERROR_MESSAGE, message)
        .build()

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString(separator = "") { byte -> "%02x".format(byte) }
    }
}

internal object AppUpdateDownloadCoordinator {
    fun enqueue(
        context: Context,
        asset: AppUpdateAsset,
        releaseVersion: String,
        expectedSha256: String?,
        mirrorUrl: String? = null,
    ) {
        val request = OneTimeWorkRequestBuilder<AppUpdateDownloadWorker>()
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 10, TimeUnit.SECONDS)
            .setInputData(
                Data.Builder()
                    .putString(KEY_ASSET_NAME, asset.name)
                    .putString(KEY_ASSET_URL, asset.downloadUrl)
                    .putString(KEY_MIRROR_URL, mirrorUrl)
                    .putLong(KEY_ASSET_SIZE, asset.sizeBytes)
                    .putString(KEY_EXPECTED_SHA256, expectedSha256.orEmpty())
                    .putString(KEY_RELEASE_VERSION, releaseVersion)
                    .build()
            )
            .addTag(APP_UPDATE_WORK_TAG)
            .addTag(releaseTag(releaseVersion))
            .build()
        WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
            APP_UPDATE_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    fun cancel(context: Context) {
        WorkManager.getInstance(context.applicationContext).cancelUniqueWork(APP_UPDATE_WORK_NAME)
    }

    fun observeState(
        context: Context,
        releaseVersion: String,
        checksumProvided: Boolean,
    ): Flow<AppUpdateDownloadState> = WorkManager.getInstance(context.applicationContext)
        .getWorkInfosForUniqueWorkFlow(APP_UPDATE_WORK_NAME)
        .map { infos ->
            infos.firstOrNull { releaseTag(releaseVersion) in it.tags }
                ?.toAppUpdateDownloadState(checksumProvided)
                ?: AppUpdateDownloadState()
        }.distinctUntilChanged()
}

private fun releaseTag(releaseVersion: String): String = "$APP_UPDATE_WORK_TAG:$releaseVersion"

private fun WorkInfo.toAppUpdateDownloadState(checksumProvided: Boolean): AppUpdateDownloadState {
    val data = if (state == WorkInfo.State.SUCCEEDED || state == WorkInfo.State.FAILED) outputData else progress
    val downloadedBytes = data.getLong(KEY_DOWNLOADED_BYTES, 0L)
    val totalBytes = data.getLong(KEY_TOTAL_BYTES, 0L)
    val status = when (state) {
        WorkInfo.State.ENQUEUED, WorkInfo.State.BLOCKED -> AppUpdateDownloadStatus.QUEUED
        WorkInfo.State.RUNNING -> AppUpdateDownloadStatus.DOWNLOADING
        WorkInfo.State.SUCCEEDED -> AppUpdateDownloadStatus.COMPLETED
        WorkInfo.State.FAILED -> AppUpdateDownloadStatus.FAILED
        WorkInfo.State.CANCELLED -> AppUpdateDownloadStatus.IDLE
    }
    return AppUpdateDownloadState(
        status = status,
        progress = if (totalBytes > 0L) (downloadedBytes.toFloat() / totalBytes).coerceIn(0f, 1f) else 0f,
        downloadedBytes = downloadedBytes,
        totalBytes = totalBytes,
        filePath = data.getString(KEY_FILE_PATH),
        errorMessage = data.getString(KEY_ERROR_MESSAGE),
        checksumProvided = checksumProvided,
        usedGitHubFallback = data.getBoolean(KEY_GITHUB_FALLBACK, false),
    )
}

internal fun sanitizeAppUpdateFileName(name: String): String =
    name.replace(Regex("[^A-Za-z0-9._-]"), "_")
