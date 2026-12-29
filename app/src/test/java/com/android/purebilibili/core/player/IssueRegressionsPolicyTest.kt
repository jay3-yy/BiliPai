package com.android.purebilibili.core.player

import androidx.lifecycle.Lifecycle
import com.android.purebilibili.core.store.PlaybackBandwidthLimitPreset
import com.android.purebilibili.core.store.PlaybackBandwidthLimitScope
import com.android.purebilibili.core.store.PlayerInteractionSettings
import com.android.purebilibili.core.store.isLocalAudioId
import com.android.purebilibili.core.theme.Md3Typography
import com.android.purebilibili.data.repository.extractFirstDynamicIdFromCacheHead
import com.android.purebilibili.feature.video.playback.session.PlaybackWindowLifecycle
import com.android.purebilibili.feature.video.screen.isWindowBoundsSmallerThanMaximum
import com.android.purebilibili.feature.video.screen.shouldInferFloatingWindowFromBounds
import com.android.purebilibili.feature.video.state.shouldRestoreCachedUiState
import com.android.purebilibili.feature.video.state.shouldReuseMiniPlayerAtEntry
import com.android.purebilibili.feature.video.ui.components.VideoCommentTextRole
import com.android.purebilibili.feature.video.ui.components.resolveVideoCommentFontSize
import com.android.purebilibili.feature.video.ui.overlay.formatPlaybackBandwidthTelemetryLabel
import com.android.purebilibili.feature.video.viewmodel.shouldReuseActiveLocalAudioPlayback
import com.android.purebilibili.shouldNavigateFromActivePlaybackNotification
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class IssueRegressionsPolicyTest {

    @Test
    fun flymeMiniWindowBounds_inferFloatingModeAndDeferPauseUntilStop() {
        // Meizu 21 Pro Flyme pinWindowToMini: frame=1368x2577 on 1368x3192 screen
        val smaller = isWindowBoundsSmallerThanMaximum(
            currentWidth = 1368,
            currentHeight = 2577,
            maximumWidth = 1368,
            maximumHeight = 3192,
        )
        assertTrue(smaller)
        assertTrue(shouldInferFloatingWindowFromBounds(smaller, isFoldableCoverWindow = false))
        assertFalse(shouldInferFloatingWindowFromBounds(smaller, isFoldableCoverWindow = true))

        val lifecycle = PlaybackWindowLifecycle()
        assertEquals(null, lifecycle.playbackEvent(Lifecycle.Event.ON_PAUSE, isInMultiWindow = true))
        assertEquals(Lifecycle.Event.ON_RESUME, lifecycle.playbackEvent(Lifecycle.Event.ON_RESUME, isInMultiWindow = true))
        assertEquals(null, lifecycle.playbackEvent(Lifecycle.Event.ON_PAUSE, isInMultiWindow = true))
        assertEquals(Lifecycle.Event.ON_PAUSE, lifecycle.playbackEvent(Lifecycle.Event.ON_STOP, isInMultiWindow = true))
    }

    @Test
    fun localAudioPlayback_reusesActiveTrackOnMiniBarAndNotificationReturn() {
        val trackId = "local_audio_42"
        assertTrue(isLocalAudioId(trackId))
        assertTrue(
            shouldReuseMiniPlayerAtEntry(
                isMiniPlayerActive = true,
                miniPlayerBvid = trackId,
                miniPlayerCid = 0L,
                hasMiniPlayerInstance = true,
                requestBvid = trackId,
                requestCid = 0L,
            )
        )
        assertTrue(
            shouldRestoreCachedUiState(
                cachedBvid = trackId,
                cachedCid = 0L,
                requestBvid = trackId,
                requestCid = 0L,
            )
        )
        assertFalse(
            shouldReuseMiniPlayerAtEntry(
                isMiniPlayerActive = true,
                miniPlayerBvid = "BV1normal",
                miniPlayerCid = 0L,
                hasMiniPlayerInstance = true,
                requestBvid = "BV1normal",
                requestCid = 0L,
            )
        )
        assertTrue(
            shouldReuseActiveLocalAudioPlayback(
                trackId = trackId,
                force = false,
                ignoreSavedProgress = false,
                isPlayerHealthy = true,
                currentBvid = "",
                uiBvid = null,
                miniPlayerBvid = trackId,
                miniPlayerActive = true,
                isRemoteBackgroundAudioActive = false,
            )
        )
        assertFalse(
            shouldReuseActiveLocalAudioPlayback(
                trackId = "local_audio_99",
                force = false,
                ignoreSavedProgress = false,
                isPlayerHealthy = true,
                currentBvid = "",
                uiBvid = null,
                miniPlayerBvid = trackId,
                miniPlayerActive = true,
                isRemoteBackgroundAudioActive = false,
            )
        )
        assertFalse(
            shouldReuseActiveLocalAudioPlayback(
                trackId = trackId,
                force = false,
                ignoreSavedProgress = false,
                isPlayerHealthy = true,
                currentBvid = "",
                uiBvid = null,
                miniPlayerBvid = trackId,
                miniPlayerActive = true,
                isRemoteBackgroundAudioActive = true,
            )
        )
        assertFalse(shouldNavigateFromActivePlaybackNotification(isInVideoDetail = false, isInAudioModeRoute = true))
        assertFalse(shouldNavigateFromActivePlaybackNotification(isInVideoDetail = true, isInAudioModeRoute = false))
        assertTrue(shouldNavigateFromActivePlaybackNotification(isInVideoDetail = false, isInAudioModeRoute = false))
        assertEquals(
            "1098765432109876543",
            extractFirstDynamicIdFromCacheHead("""[{"id_str":"1098765432109876543","type":"DYNAMIC_TYPE_AV"}]"""),
        )
    }

    @Test
    fun commentReadingScale_scalesOnlyBodyAndSubReply_andCollectionSwipeDefaultsOff() {
        val bodyBase = resolveVideoCommentFontSize(Md3Typography, VideoCommentTextRole.BODY, 1.0f)
        val bodyScaled = resolveVideoCommentFontSize(Md3Typography, VideoCommentTextRole.BODY, 1.25f)
        val subScaled = resolveVideoCommentFontSize(Md3Typography, VideoCommentTextRole.SUB_REPLY, 1.25f)
        val authorScaled = resolveVideoCommentFontSize(Md3Typography, VideoCommentTextRole.AUTHOR, 1.25f)

        assertEquals(bodyBase.value * 1.25f, bodyScaled.value, 0.001f)
        assertEquals(bodyScaled, subScaled)
        assertEquals(Md3Typography.bodySmall.fontSize, authorScaled)
        assertFalse(PlayerInteractionSettings().collectionSwipeSwitchEnabled)
    }

    @Test
    fun playbackBandwidthLimiter_respectsScopeAdaptiveBitrateAndFixedTiers() {
        assertEquals(
            0L,
            resolveEffectivePlaybackBandwidthLimitBytesPerSec(
                preset = PlaybackBandwidthLimitPreset.OFF,
                scope = PlaybackBandwidthLimitScope.ALWAYS,
                isDataSaverActive = true,
                isOnWifi = false,
                activeMediaBitrateBps = 4_000_000L,
            )
        )
        assertEquals(
            0L,
            resolveEffectivePlaybackBandwidthLimitBytesPerSec(
                preset = PlaybackBandwidthLimitPreset.KB_500,
                scope = PlaybackBandwidthLimitScope.FOLLOW_DATA_SAVER,
                isDataSaverActive = false,
                isOnWifi = true,
                activeMediaBitrateBps = 4_000_000L,
            )
        )
        assertEquals(
            500L * 1024L,
            resolveEffectivePlaybackBandwidthLimitBytesPerSec(
                preset = PlaybackBandwidthLimitPreset.KB_500,
                scope = PlaybackBandwidthLimitScope.FOLLOW_DATA_SAVER,
                isDataSaverActive = true,
                isOnWifi = true,
                activeMediaBitrateBps = 4_000_000L,
            )
        )
        assertEquals(
            0L,
            resolveEffectivePlaybackBandwidthLimitBytesPerSec(
                preset = PlaybackBandwidthLimitPreset.MB_1,
                scope = PlaybackBandwidthLimitScope.MOBILE_ONLY,
                isDataSaverActive = false,
                isOnWifi = true,
                activeMediaBitrateBps = 4_000_000L,
            )
        )
        assertEquals(
            1024L * 1024L,
            resolveEffectivePlaybackBandwidthLimitBytesPerSec(
                preset = PlaybackBandwidthLimitPreset.MB_1,
                scope = PlaybackBandwidthLimitScope.MOBILE_ONLY,
                isDataSaverActive = false,
                isOnWifi = false,
                activeMediaBitrateBps = 4_000_000L,
            )
        )
        // Adaptive: 4 Mbps -> 500_000 B/s * 1.35 = 675_000 B/s
        assertEquals(
            675_000L,
            resolveEffectivePlaybackBandwidthLimitBytesPerSec(
                preset = PlaybackBandwidthLimitPreset.AUTO_BITRATE,
                scope = PlaybackBandwidthLimitScope.ALWAYS,
                isDataSaverActive = false,
                isOnWifi = true,
                activeMediaBitrateBps = 4_000_000L,
            )
        )
        // Adaptive low-bitrate floor: 500 kbps -> floor 256 KB/s
        assertEquals(
            AUTO_BANDWIDTH_MIN_BYTES_PER_SEC,
            resolveEffectivePlaybackBandwidthLimitBytesPerSec(
                preset = PlaybackBandwidthLimitPreset.AUTO_BITRATE,
                scope = PlaybackBandwidthLimitScope.ALWAYS,
                isDataSaverActive = false,
                isOnWifi = true,
                activeMediaBitrateBps = 500_000L,
            )
        )
        // Adaptive fallback when bitrate not yet known
        assertEquals(
            AUTO_BANDWIDTH_FALLBACK_BYTES_PER_SEC,
            resolveEffectivePlaybackBandwidthLimitBytesPerSec(
                preset = PlaybackBandwidthLimitPreset.AUTO_BITRATE,
                scope = PlaybackBandwidthLimitScope.ALWAYS,
                isDataSaverActive = false,
                isOnWifi = true,
                activeMediaBitrateBps = 0L,
            )
        )

        val telemetry = formatPlaybackBandwidthTelemetryLabel(
            forwardBufferMs = 12_400L,
            realtimeBytesPerSec = 480L * 1024L,
            limitBytesPerSec = 500L * 1024L,
        )
        assertTrue(telemetry.contains("500 KB/s"))
        assertTrue(telemetry.contains("12.4s"))
        assertTrue(telemetry.contains("480 KB/s"))
    }
}
