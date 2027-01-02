package com.android.purebilibili.feature.download

internal fun resolveDownloadTaskProgress(task: DownloadTask): Float {
    return sanitizeDownloadTask(task).progress
}

internal fun resolveDownloadTaskProgressPercent(task: DownloadTask): Int {
    return (resolveDownloadTaskProgress(task) * 100f).toInt()
}

/** 统一汇总任务已下载字节数，供前台通知和列表速度采样共享同一口径。 */
internal fun resolveDownloadTaskDownloadedBytes(task: DownloadTask): Long {
    val assetBytes = task.assets.sumOf { it.downloadedBytes.coerceAtLeast(0L) }
    return maxOf(task.downloadedSize.coerceAtLeast(0L), assetBytes)
}

internal fun sanitizeDownloadTask(task: DownloadTask): DownloadTask {
    val sanitizedVideoProgress = sanitizeDownloadProgressValue(task.videoProgress)
    val sanitizedAudioProgress = sanitizeDownloadProgressValue(task.audioProgress)
    val sanitizedOverallProgress = when {
        task.progress.isFinite() -> sanitizeDownloadProgressValue(task.progress)
        task.isAudioOnly -> sanitizedAudioProgress
        else -> sanitizeDownloadProgressValue((sanitizedVideoProgress + sanitizedAudioProgress) / 2f)
    }
    return task.copy(
        progress = sanitizedOverallProgress,
        videoProgress = sanitizedVideoProgress,
        audioProgress = sanitizedAudioProgress
    )
}

private fun sanitizeDownloadProgressValue(progress: Float): Float {
    return if (progress.isFinite()) {
        progress.coerceIn(0f, 1f)
    } else {
        0f
    }
}
