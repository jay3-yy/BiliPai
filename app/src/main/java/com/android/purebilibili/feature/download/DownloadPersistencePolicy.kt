package com.android.purebilibili.feature.download

internal fun normalizeRestoredDownloadTask(task: DownloadTask): DownloadTask {
    val normalizedStatusTask = when (task.status) {
        DownloadStatus.QUEUED,
        DownloadStatus.PENDING,
        DownloadStatus.DOWNLOADING,
        DownloadStatus.MERGING -> task.copy(status = DownloadStatus.QUEUED)
        else -> task
    }
    return sanitizeDownloadTask(normalizedStatusTask)
}

internal fun shouldPersistDownloadTaskUpdate(
    previous: DownloadTask,
    updated: DownloadTask
): Boolean {
    return previous.status != updated.status ||
        previous.workToken != updated.workToken ||
        previous.videoUrl != updated.videoUrl ||
        previous.audioUrl != updated.audioUrl ||
        previous.videoBackupUrls != updated.videoBackupUrls ||
        previous.audioBackupUrls != updated.audioBackupUrls ||
        previous.urlsRefreshedAt != updated.urlsRefreshedAt ||
        previous.downloadAttempts != updated.downloadAttempts ||
        previous.automaticRetries != updated.automaticRetries ||
        previous.retryNotBeforeMs != updated.retryNotBeforeMs ||
        previous.queuePriority != updated.queuePriority ||
        previous.filePath != updated.filePath ||
        previous.localAudioTrackPath != updated.localAudioTrackPath ||
        previous.fileSize != updated.fileSize ||
        previous.downloadedSize != updated.downloadedSize ||
        previous.errorMessage != updated.errorMessage ||
        previous.localCoverPath != updated.localCoverPath ||
        previous.customSaveDir != updated.customSaveDir ||
        previous.exportedFileUri != updated.exportedFileUri ||
        previous.exportedAsSplitArchive != updated.exportedAsSplitArchive ||
        previous.exportedSubtitleUris != updated.exportedSubtitleUris ||
        previous.lastPlaybackPositionMs != updated.lastPlaybackPositionMs ||
        previous.lastPlayedAt != updated.lastPlayedAt ||
        previous.options != updated.options ||
        previous.assets != updated.assets ||
        previous.localDanmakuSegmentPaths != updated.localDanmakuSegmentPaths ||
        previous.localDanmakuMetadataPath != updated.localDanmakuMetadataPath ||
        previous.localSubtitlePaths != updated.localSubtitlePaths ||
        previous.localSubtitleManifestPath != updated.localSubtitleManifestPath ||
        previous.viewPoints != updated.viewPoints ||
        previous.sponsorSnapshot != updated.sponsorSnapshot
}
