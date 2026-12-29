package com.android.purebilibili.feature.live

import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import com.android.purebilibili.data.model.response.CodecInfo
import com.android.purebilibili.data.model.response.LivePlayUrlData
import com.android.purebilibili.data.model.response.LiveQuality
import com.android.purebilibili.feature.video.ui.components.VideoAspectRatio

internal data class LivePlaybackCandidate(
    val protocolName: String,
    val formatName: String,
    val codecName: String,
    val urls: List<String>,
    val currentQuality: Int,
    val qualityList: List<LiveQuality>
)

internal data class ResolvedLivePlayback(
    val requestedQuality: Int,
    val candidates: List<LivePlaybackCandidate>
) {
    val primaryUrl: String?
        get() = candidates.firstOrNull()?.urls?.firstOrNull()
    val currentQuality: Int
        get() = candidates.first().currentQuality
    val qualityList: List<LiveQuality>
        get() = candidates.first().qualityList
}

internal sealed interface LiveAdvanceResult {
    data class NextSource(
        val candidateIndex: Int,
        val urlIndex: Int,
        val playUrl: String
    ) : LiveAdvanceResult

    data class ReloadCurrentQuality(
        val qualityQn: Int
    ) : LiveAdvanceResult
}

internal enum class LivePlaybackErrorRecovery {
    SEEK_TO_LIVE_EDGE,
    TRY_NEXT_SOURCE,
    NONE
}

internal fun resolveLivePlaybackErrorRecovery(
    errorCode: Int,
    httpResponseCode: Int?
): LivePlaybackErrorRecovery {
    if (errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW) {
        return LivePlaybackErrorRecovery.SEEK_TO_LIVE_EDGE
    }
    if (httpResponseCode in setOf(403, 404, 412, 500, 502, 503, 504)) {
        return LivePlaybackErrorRecovery.TRY_NEXT_SOURCE
    }
    return if (errorCode in setOf(
            PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS,
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
            PlaybackException.ERROR_CODE_IO_UNSPECIFIED,
            // 音频/视频解码器瞬时失败（硬件解码器被系统回收等）：切换源会重新 prepare，
            // 强制解码器重新初始化并走软件兜底，避免"画面正常、声音丢失"后一直哑着。
            PlaybackException.ERROR_CODE_DECODING_FAILED,
            PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
            PlaybackException.ERROR_CODE_AUDIO_TRACK_INIT_FAILED,
            PlaybackException.ERROR_CODE_AUDIO_TRACK_WRITE_FAILED
        )
    ) {
        LivePlaybackErrorRecovery.TRY_NEXT_SOURCE
    } else {
        LivePlaybackErrorRecovery.NONE
    }
}

internal fun shouldRecoverUnexpectedLiveEnd(
    playbackState: Int,
    playWhenReady: Boolean,
    isRoomLive: Boolean,
    isMiniLiveMode: Boolean
): Boolean {
    return playbackState == Player.STATE_ENDED &&
        playWhenReady &&
        isRoomLive &&
        !isMiniLiveMode
}

internal fun shouldAutoExitLiveFullscreenOnEnded(
    playbackState: Int,
    autoExitFullscreenEnabled: Boolean,
    isRoomConfirmedEnded: Boolean,
    fullscreenRequested: Boolean,
): Boolean {
    return playbackState == Player.STATE_ENDED &&
        autoExitFullscreenEnabled &&
        isRoomConfirmedEnded &&
        fullscreenRequested
}

/** Maps the app's Wi-Fi/mobile video-quality preference to a live-room quality tier. */
internal fun resolveLiveDefaultQualityQn(videoQualityId: Int): Int = when {
    videoQualityId >= 80 -> 400
    videoQualityId >= 64 -> 250
    videoQualityId >= 32 -> 150
    else -> 80
}

internal fun resolveLivePlayback(
    data: LivePlayUrlData,
    requestedQn: Int
): ResolvedLivePlayback? {
    val qualities = (data.playurl_info?.playurl?.gQnDesc.orEmpty() + data.quality_description.orEmpty())
        .filter { it.qn > 0 }
        .distinctBy { it.qn }
    val candidates = data.playurl_info?.playurl?.stream
        .orEmpty()
        .flatMap { stream ->
            stream.format.orEmpty().flatMap { format ->
                format.codec.orEmpty().mapNotNull { codec ->
                    val urls = codec.url_info
                        .orEmpty()
                        .mapNotNull { urlInfo ->
                            val host = urlInfo.host.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                            val baseUrl = codec.baseUrl.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                            val extra = urlInfo.extra.orEmpty()
                            host + baseUrl + extra
                        }
                        .distinct()
                    if (urls.isEmpty()) {
                        null
                    } else {
                        LivePlaybackCandidate(
                            protocolName = stream.protocolName,
                            formatName = format.formatName,
                            codecName = codec.codecName,
                            urls = urls,
                            currentQuality = codec.currentQn.takeIf { it > 0 }
                                ?: data.current_quality.takeIf { it > 0 }
                                ?: requestedQn,
                            qualityList = resolveLiveQualityList(codec, qualities)
                        )
                    }
                }
            }
        }
        .sortedWith(
            compareBy<LivePlaybackCandidate> { streamProtocolPriority(it.protocolName) }
                .thenBy { streamFormatPriority(it.formatName) }
                .thenBy { streamCodecPriority(it.codecName) }
        )

    if (candidates.isEmpty()) {
        val urls = data.durl.orEmpty().map { it.url }.filter { it.isNotBlank() }.distinct()
        if (urls.isEmpty()) return null
        return ResolvedLivePlayback(
            requestedQuality = requestedQn,
            candidates = listOf(
                LivePlaybackCandidate(
                    protocolName = "http_stream",
                    formatName = "flv",
                    codecName = "",
                    urls = urls,
                    currentQuality = data.current_quality.takeIf { it > 0 } ?: requestedQn,
                    qualityList = qualities
                )
            )
        )
    }


    return ResolvedLivePlayback(
        requestedQuality = requestedQn,
        candidates = candidates
    )
}

internal fun advanceLivePlayback(
    resolved: ResolvedLivePlayback,
    candidateIndex: Int,
    urlIndex: Int,
    isHostCooling: (String) -> Boolean = { false },
): LiveAdvanceResult {
    val candidate = resolved.candidates.getOrNull(candidateIndex)
        ?: return LiveAdvanceResult.ReloadCurrentQuality(resolved.requestedQuality)

    // 同候选内优先跳到尚未冷却的备用线路，避免连续撞击同一故障域名。
    val remainingIndices = (urlIndex + 1 until candidate.urls.size)
    val preferredNextUrlIndex = remainingIndices.firstOrNull { idx -> !isHostCooling(candidate.urls[idx]) }
        ?: remainingIndices.firstOrNull()
    if (preferredNextUrlIndex != null) {
        return LiveAdvanceResult.NextSource(
            candidateIndex = candidateIndex,
            urlIndex = preferredNextUrlIndex,
            playUrl = candidate.urls[preferredNextUrlIndex]
        )
    }

    val nextCandidateIndex = candidateIndex + 1
    val nextCandidate = resolved.candidates.getOrNull(nextCandidateIndex)
    if (nextCandidate != null) {
        val nextCandidateUrlIndex = nextCandidate.urls.indices.firstOrNull { idx ->
            !isHostCooling(nextCandidate.urls[idx])
        } ?: 0
        return LiveAdvanceResult.NextSource(
            candidateIndex = nextCandidateIndex,
            urlIndex = nextCandidateUrlIndex,
            playUrl = nextCandidate.urls[nextCandidateUrlIndex]
        )
    }

    return LiveAdvanceResult.ReloadCurrentQuality(resolved.requestedQuality)
}

private fun resolveLiveQualityList(
    codec: CodecInfo,
    qualities: List<LiveQuality>
): List<LiveQuality> {

    val acceptQn = codec.acceptQn.orEmpty().filter { it > 0 }
    if (acceptQn.isNotEmpty()) {
        return acceptQn.distinct().map { qn ->
            LiveQuality(
                qn = qn,
                desc = qualities.firstOrNull { it.qn == qn }?.desc?.takeIf { it.isNotBlank() }
                    ?: livePreferredQualityOptions.firstOrNull { it.first == qn }?.second
                    ?: qn.toString()
            )
        }
    }

    return qualities
}

private fun streamProtocolPriority(protocolName: String): Int {
    return when (protocolName) {
        "http_hls" -> 0
        "http_stream" -> 1
        else -> 2
    }
}

private fun streamFormatPriority(formatName: String): Int {
    return when (formatName) {
        "fmp4" -> 0
        "ts" -> 1
        "flv" -> 2
        else -> 3
    }
}

private fun streamCodecPriority(codecName: String): Int {
    return when (codecName) {
        "avc" -> 0
        "hevc" -> 1
        else -> 2
    }
}

/** 只记忆协议、格式与编码；房间地址和签名不进入设置。 */
internal fun resolveLivePreferredCandidateIndex(candidates: List<LivePlaybackCandidate>, preference: String?): Int {
    val names = preference?.split('|') ?: return 0
    if (names.size != 3) return 0
    val (protocol, format, codec) = names
    val protocolIndex = candidates.indexOfFirst { it.protocolName == protocol }
    if (protocolIndex < 0) return 0
    val formatIndex = candidates.indexOfFirst { it.protocolName == protocol && it.formatName == format }
    if (formatIndex < 0) return protocolIndex
    val codecIndex = candidates.indexOfFirst {
        it.protocolName == protocol && it.formatName == format && it.codecName == codec
    }
    return if (codecIndex >= 0) codecIndex else formatIndex
}

/**
 * 构建直播 MediaItem：锁定直播播放倍速在 1.0x，禁用 Media3 默认的 0.97x~1.03x 追帧变速，
 * 避免触发软件 Sonic 重采样引入额外音频缓冲延迟与原画流音画漂移。
 */
internal fun buildLiveMediaItem(playUrl: String): MediaItem =
    MediaItem.Builder()
        .setUri(playUrl)
        .setLiveConfiguration(
            MediaItem.LiveConfiguration.Builder()
                .setMinPlaybackSpeed(1.0f)
                .setMaxPlaybackSpeed(1.0f)
                .build()
        )
        .build()

internal const val LIVE_FIRST_FRAME_TIMEOUT_MS = 7_000L

internal fun hasAlternativeLivePlaybackSource(
    resolved: ResolvedLivePlayback?,
    candidateIndex: Int,
    urlIndex: Int,
    fallbackUrlCount: Int,
): Boolean {
    if (resolved != null) {
        return advanceLivePlayback(resolved, candidateIndex, urlIndex) is LiveAdvanceResult.NextSource
    }
    return urlIndex + 1 < fallbackUrlCount
}

/**
 * 仅在存在有效播放地址、用户保持播放意图、尚未进入可播放态且仍有备用线路或候选协议时，
 * 启动首帧等待超时预算；暂停、已就绪/已出帧或仅剩最后一路源时不打断当前加载。
 */
internal fun shouldScheduleLiveFirstFrameTimeout(
    playUrl: String?,
    playWhenReady: Boolean,
    hasPlaybackReady: Boolean,
    hasAlternativeSource: Boolean,
): Boolean = !playUrl.isNullOrBlank() &&
    playWhenReady &&
    !hasPlaybackReady &&
    hasAlternativeSource

/** 自动小窗只接管仍有播放意图的有效直播，退出即停开关优先。 */
internal fun shouldAutoEnterLiveMiniPlayer(
    enabled: Boolean,
    isActive: Boolean,
    isMatchingLiveRoom: Boolean,
    playWhenReady: Boolean,
    playbackState: Int,
    stopPlaybackOnExit: Boolean,
): Boolean = enabled && isActive && isMatchingLiveRoom && playWhenReady && !stopPlaybackOnExit &&
    (playbackState == Player.STATE_READY || playbackState == Player.STATE_BUFFERING)

internal data class LiveFastestProbedTarget(
    val candidateIndex: Int,
    val urlIndex: Int,
    val latencyMs: Long,
)

/**
 * 从探测结果中选择实际切换目标：优先当前协议/格式候选内延迟最低的可达线路，
 * 当前候选无可达结果时再回退其余候选，供线路弹窗展示与一键切换共用。
 */
internal fun resolveFastestProbedLiveTarget(
    candidates: List<LivePlaybackCandidate>,
    activeCandidateIndex: Int,
    probes: Map<String, LiveHostProbeResult>,
): LiveFastestProbedTarget? {
    if (candidates.isEmpty() || probes.isEmpty()) return null
    val candidatesToCheck = buildList {
        candidates.getOrNull(activeCandidateIndex)?.let { add(activeCandidateIndex to it) }
        candidates.forEachIndexed { idx, candidate ->
            if (idx != activeCandidateIndex) add(idx to candidate)
        }
    }
    var bestTarget: LiveFastestProbedTarget? = null
    for ((candIdx, candidate) in candidatesToCheck) {
        candidate.urls.forEachIndexed { urlIdx, url ->
            val result = probes[extractLiveHost(url)] ?: return@forEachIndexed
            val latency = result.latencyMs ?: return@forEachIndexed
            if (!result.reachable) return@forEachIndexed
            val currentBest = bestTarget
            if (currentBest == null || latency < currentBest.latencyMs) {
                bestTarget = LiveFastestProbedTarget(
                    candidateIndex = candIdx,
                    urlIndex = urlIdx,
                    latencyMs = latency,
                )
            }
        }
        if (candIdx == activeCandidateIndex && bestTarget != null) break
    }
    return bestTarget
}
