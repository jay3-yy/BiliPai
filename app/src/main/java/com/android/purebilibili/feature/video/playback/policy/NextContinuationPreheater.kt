package com.android.purebilibili.feature.video.playback.policy

import android.content.Context
import com.android.purebilibili.core.player.dash.AdaptiveDashPlaybackSource
import com.android.purebilibili.core.store.DataSaverState
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.util.Logger
import com.android.purebilibili.data.repository.VideoRepository
import com.android.purebilibili.data.repository.playableVideoQualityIds
import com.android.purebilibili.data.repository.videoPlaybackAccountScope
import com.android.purebilibili.feature.plugin.buildPlaybackCdnCacheKeys
import com.android.purebilibili.feature.video.playback.next.NextWatchSuggestion
import com.android.purebilibili.feature.video.usecase.VideoPlaybackUseCase
import com.android.purebilibili.plugin.sdk.PlaybackCdnCandidate
import com.android.purebilibili.plugin.sdk.PlaybackCdnCandidateSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

internal const val NEXT_CONTINUATION_PREWARM_LEAD_MS = 25_000L
internal const val NEXT_CONTINUATION_MIN_DURATION_MS = 10_000L
internal const val NEXT_CONTINUATION_END_MARGIN_MS = 1_000L

internal data class NextContinuationPrewarmKey(
    val accountScope: String,
    val sourceBvid: String,
    val sourceCid: Long,
    val targetBvid: String,
    val targetCid: Long,
    val targetQuality: Int,
)

/**
 * 仅对明确连播目标（下一分 P、合集下一集、顺序/外部播放队列下一项）启用尾段预热；
 * 单视频底部的推测性相关推荐不自动预取，避免未点击时浪费带宽与缓存配额。
 */
internal fun isExplicitContinuationSuggestion(suggestion: NextWatchSuggestion): Boolean {
    if (suggestion.bvid.isBlank()) return false
    if (suggestion.bvid == suggestion.sourceBvid && suggestion.cid == suggestion.sourceCid) return false
    return suggestion.pageIndex != null || suggestion.playlistIndex != null || suggestion.cid > 0L
}

/**
 * 计算触发下一项尾段预热前的单次等待时长（毫秒）；返回 null 表示当前不安排预热。
 * 采用按倍速折算的单次 delay，长视频前段零轮询、零额外唤醒。
 */
internal fun resolveNextContinuationPrewarmDelayMs(
    durationMs: Long,
    positionMs: Long,
    playbackSpeed: Float,
    leadMs: Long = NEXT_CONTINUATION_PREWARM_LEAD_MS,
): Long? {
    if (durationMs < NEXT_CONTINUATION_MIN_DURATION_MS || positionMs < 0L) return null
    val remainingMs = durationMs - positionMs
    if (remainingMs <= NEXT_CONTINUATION_END_MARGIN_MS) return null
    if (remainingMs <= leadMs) return 0L
    val safeSpeed = playbackSpeed.takeIf { it.isFinite() && it > 0f } ?: 1f
    return ((remainingMs - leadMs) / safeSpeed).toLong().coerceAtLeast(0L)
}

internal fun shouldPrewarmNextContinuation(
    prefetchVideoEnabled: Boolean,
    isOnWifiWithoutCellular: Boolean,
    isDataSaverActive: Boolean,
    isAudioOnlyMode: Boolean,
    isPortraitPlaybackSessionActive: Boolean,
    suggestion: NextWatchSuggestion?,
    isSlowNetwork: Boolean = false,
): Boolean {
    if (!prefetchVideoEnabled || !isOnWifiWithoutCellular || isDataSaverActive || isSlowNetwork) return false
    if (isAudioOnlyMode || isPortraitPlaybackSessionActive) return false
    val target = suggestion ?: return false
    return isExplicitContinuationSuggestion(target)
}

internal fun buildNextContinuationCacheKeys(
    videoUrl: String,
    audioUrl: String?,
    adaptiveDashSource: AdaptiveDashPlaybackSource? = null,
): Map<String, String> = buildPlaybackCdnCacheKeys(
    candidates = listOf(
        PlaybackCdnCandidate(
            videoUrl = videoUrl.trim(),
            audioUrl = audioUrl?.trim()?.takeIf { it.isNotEmpty() },
            source = PlaybackCdnCandidateSource.ORIGINAL,
        )
    ),
    adaptiveDashSource = adaptiveDashSource,
)

internal suspend fun prewarmNextContinuationPlayback(
    context: Context,
    suggestion: NextWatchSuggestion,
    targetQuality: Int,
    audioQualityPreference: Int,
    playbackSpeed: Float,
    videoCodecPreference: String,
    videoSecondCodecPreference: String,
    expectedAccountScope: String,
    playbackUseCase: VideoPlaybackUseCase,
): Boolean {
    val appContext = context.applicationContext
    val prefetchEnabled = SettingsManager.getPrefetchVideo(appContext).first()
    val saverState = DataSaverState.get(appContext)
    if (!shouldPrewarmNextContinuation(
            prefetchVideoEnabled = prefetchEnabled,
            isOnWifiWithoutCellular = saverState.isOnWifiWithoutCellular,
            isDataSaverActive = saverState.active.value,
            isAudioOnlyMode = false,
            isPortraitPlaybackSessionActive = false,
            suggestion = suggestion,
            isSlowNetwork = com.android.purebilibili.core.util.NetworkQualityGuard.isSlowNetwork(),
        )
    ) {
        return false
    }
    if (videoPlaybackAccountScope() != expectedAccountScope) return false

    return try {
        val resolvedCid = if (suggestion.bvid != suggestion.sourceBvid || suggestion.cid <= 0L) {
            val info = VideoRepository.getVideoInfoOnly(
                bvid = suggestion.bvid,
                requestedCid = suggestion.cid,
            ).getOrNull() ?: return false
            info.cid.takeIf { it > 0L } ?: suggestion.cid
        } else {
            suggestion.cid
        }
        if (resolvedCid <= 0L || videoPlaybackAccountScope() != expectedAccountScope) return false

        val playData = VideoRepository.getInitialPlayUrlData(
            bvid = suggestion.bvid,
            cid = resolvedCid,
            targetQuality = targetQuality,
        ) ?: return false
        if (videoPlaybackAccountScope() != expectedAccountScope) return false

        val resolvedTargetQn = if (targetQuality >= 127) {
            val isHdrSupported = com.android.purebilibili.core.util.MediaUtils.isHdrSupported(appContext)
            val isDolbyVisionSupported = com.android.purebilibili.core.util.MediaUtils.isDolbyVisionSupported(appContext)
            playbackUseCase.resolveAutoHighestTargetQuality(
                playableQualities = playData.playableVideoQualityIds().ifEmpty { listOf(playData.quality) },
                isHdrSupported = isHdrSupported,
                isDolbyVisionSupported = isDolbyVisionSupported,
            )
        } else if (targetQuality > 0) {
            targetQuality
        } else {
            playData.quality
        }

        val selection = withContext(Dispatchers.Default) {
            playbackUseCase.resolvePlaybackSelection(
                playUrlData = playData,
                targetQuality = resolvedTargetQn,
                audioQualityPreference = audioQualityPreference,
                playbackSpeed = playbackSpeed,
                videoCodecPreference = videoCodecPreference,
                videoSecondCodecPreference = videoSecondCodecPreference,
                allowPremiumApiOnlyQualities = !VideoRepository.isAppApiCoolingDown(),
                lockSelectedQuality = true,
            )
        } ?: return false
        if (videoPlaybackAccountScope() != expectedAccountScope) return false

        val headTargets = resolveEntryPlaybackHeadPrefetchTargets(
            videoUrl = selection.videoUrl,
            audioUrl = selection.audioUrl,
            cdnCacheKeysByUrl = buildNextContinuationCacheKeys(
                videoUrl = selection.videoUrl,
                audioUrl = selection.audioUrl,
                adaptiveDashSource = selection.adaptiveDashSource,
            ),
            hasProvisionalPlayer = false,
            playbackStartAllowed = false,
            isDataSaverActive = DataSaverState.get(appContext).active.value,
            isAudioOnlyMode = false,
        )
        if (headTargets.isNotEmpty()) {
            prefetchEntryPlaybackHead(appContext, headTargets, entryHead = false)
        }
        Logger.d(
            "NextContinuationPrewarm",
            "Prewarmed next continuation: ${suggestion.bvid}/$resolvedCid targets=${headTargets.size}",
        )
        true
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Logger.d("NextContinuationPrewarm", "Skipped next continuation prewarm: ${error.message}")
        false
    }
}
