package com.android.purebilibili.feature.download

/** 批量缓存画质列表末尾的纯音频选项，与单集音频任务的 quality=0 一致。 */
internal const val BATCH_DOWNLOAD_AUDIO_QUALITY_ID = 0

internal fun isBatchAudioDownloadQuality(qualityId: Int): Boolean =
    qualityId == BATCH_DOWNLOAD_AUDIO_QUALITY_ID

/** 音频挂在画质选项之后，不参与按清晰度从高到低的数值排序。 */
internal fun appendBatchAudioDownloadOption(
    qualities: List<Pair<Int, String>>,
    audioLabel: String,
): List<Pair<Int, String>> {
    if (qualities.any { isBatchAudioDownloadQuality(it.first) }) return qualities
    return qualities + (BATCH_DOWNLOAD_AUDIO_QUALITY_ID to audioLabel)
}

internal fun resolvePreferredDownloadQuality(
    availableQualities: List<Int>,
    preferredQuality: Int?,
    currentQuality: Int,
): Int {
    if (
        preferredQuality == BATCH_DOWNLOAD_AUDIO_QUALITY_ID &&
        BATCH_DOWNLOAD_AUDIO_QUALITY_ID in availableQualities
    ) {
        return BATCH_DOWNLOAD_AUDIO_QUALITY_ID
    }
    if (preferredQuality == null) return currentQuality
    val videoQualities = availableQualities.filterNot(::isBatchAudioDownloadQuality)
    if (videoQualities.isEmpty()) return availableQualities.firstOrNull() ?: currentQuality
    return videoQualities.filter { it <= preferredQuality }.maxOrNull()
        ?: videoQualities.min()
}
