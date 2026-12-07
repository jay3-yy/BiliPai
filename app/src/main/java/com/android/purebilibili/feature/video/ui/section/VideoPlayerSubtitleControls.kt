package com.android.purebilibili.feature.video.ui.section

import android.media.AudioManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R
import androidx.media3.common.Player
import com.android.purebilibili.feature.video.subtitle.SubtitleAutoPreference
import com.android.purebilibili.feature.video.subtitle.SubtitleDisplayMode
import com.android.purebilibili.feature.video.subtitle.SubtitleTextSizeSpec
import com.android.purebilibili.feature.video.subtitle.buildSubtitleTrackOptions
import com.android.purebilibili.feature.video.subtitle.isSubtitleFeatureEnabledForUser
import com.android.purebilibili.feature.video.subtitle.normalizeSubtitleDisplayMode
import com.android.purebilibili.feature.video.subtitle.resolveSubtitleControlAvailability
import com.android.purebilibili.feature.video.subtitle.resolveSubtitleDisplayModeByAutoPreference
import com.android.purebilibili.feature.video.subtitle.resolveSubtitleTrackDisplayLabel
import com.android.purebilibili.feature.video.ui.overlay.SubtitleControlUiState
import com.android.purebilibili.feature.video.viewmodel.VideoPlaybackUiState

internal data class VideoPlayerSubtitleControls(
    val featureEnabled: Boolean,
    val controlState: SubtitleControlUiState,
    val textSize: SubtitleTextSizeSpec,
    val onModePreferenceChange: (SubtitleDisplayMode) -> Unit,
    val onLargeTextChange: (Boolean) -> Unit,
)

@Composable
internal fun rememberVideoPlayerSubtitleControls(
    uiState: VideoPlaybackUiState,
    bvid: String,
    player: Player,
    audioManager: AudioManager,
    uiLayoutWidthDp: Int,
    subtitleAutoPreference: SubtitleAutoPreference,
    subtitleDisplayModePreferenceOverride: SubtitleDisplayMode?,
    onSubtitleDisplayModePreferenceOverrideChange: (SubtitleDisplayMode) -> Unit,
    positionLocked: Boolean,
): VideoPlayerSubtitleControls {
    val subtitleFeatureEnabled = isSubtitleFeatureEnabledForUser()
    val subtitleBelongsToCurrentVideo = remember(uiState, subtitleFeatureEnabled) {
        if (!subtitleFeatureEnabled) return@remember false
        val success = uiState as? VideoPlaybackUiState.Success ?: return@remember false
        success.subtitleOwnerBvid == success.info.bvid &&
            success.subtitleOwnerCid == success.info.cid &&
            success.info.cid > 0L
    }
    val subtitlePrimaryAvailable = remember(uiState, subtitleFeatureEnabled) {
        if (!subtitleFeatureEnabled) return@remember false
        val success = uiState as? VideoPlaybackUiState.Success ?: return@remember false
        subtitleBelongsToCurrentVideo && success.subtitlePrimaryCues.isNotEmpty()
    }
    val subtitleSecondaryAvailable = remember(uiState, subtitleFeatureEnabled) {
        if (!subtitleFeatureEnabled) return@remember false
        val success = uiState as? VideoPlaybackUiState.Success ?: return@remember false
        subtitleBelongsToCurrentVideo && success.subtitleSecondaryCues.isNotEmpty()
    }
    val subtitlePrimaryTrackBound = remember(uiState, subtitleFeatureEnabled) {
        if (!subtitleFeatureEnabled) return@remember false
        val success = uiState as? VideoPlaybackUiState.Success ?: return@remember false
        subtitleBelongsToCurrentVideo &&
            (!success.subtitlePrimaryTrackKey.isNullOrBlank() || !success.subtitlePrimaryLanguage.isNullOrBlank())
    }
    val subtitleSecondaryTrackBound = remember(uiState, subtitleFeatureEnabled) {
        if (!subtitleFeatureEnabled) return@remember false
        val success = uiState as? VideoPlaybackUiState.Success ?: return@remember false
        subtitleBelongsToCurrentVideo &&
            (!success.subtitleSecondaryTrackKey.isNullOrBlank() || !success.subtitleSecondaryLanguage.isNullOrBlank())
    }
    val subtitlePrimaryLikelyAi = remember(uiState, subtitleFeatureEnabled) {
        if (!subtitleFeatureEnabled) return@remember false
        val success = uiState as? VideoPlaybackUiState.Success ?: return@remember false
        subtitleBelongsToCurrentVideo && success.subtitlePrimaryLikelyAi
    }
    val subtitleSecondaryLikelyAi = remember(uiState, subtitleFeatureEnabled) {
        if (!subtitleFeatureEnabled) return@remember false
        val success = uiState as? VideoPlaybackUiState.Success ?: return@remember false
        subtitleBelongsToCurrentVideo && success.subtitleSecondaryLikelyAi
    }
    val subtitleControlAvailability = remember(
        subtitleFeatureEnabled,
        subtitlePrimaryTrackBound,
        subtitleSecondaryTrackBound,
        subtitlePrimaryAvailable,
        subtitleSecondaryAvailable
    ) {
        if (!subtitleFeatureEnabled) {
            com.android.purebilibili.feature.video.subtitle.SubtitleControlAvailability(
                trackAvailable = false,
                primarySelectable = false,
                secondarySelectable = false
            )
        } else {
            resolveSubtitleControlAvailability(
                primaryTrackBound = subtitlePrimaryTrackBound,
                secondaryTrackBound = subtitleSecondaryTrackBound,
                primaryCueAvailable = subtitlePrimaryAvailable,
                secondaryCueAvailable = subtitleSecondaryAvailable
            )
        }
    }
    val subtitleAutoModeMuted = runCatching {
        audioManager.getStreamVolume(AudioManager.STREAM_MUSIC) <= 0
    }.getOrDefault(false) || player.volume <= 0f
    val subtitleToggleKey = remember(uiState, bvid, subtitleAutoPreference) {
        val success = uiState as? VideoPlaybackUiState.Success
        if (success == null) {
            "no-subtitle"
        } else {
            "${bvid}_${success.info.cid}_${success.subtitlePrimaryLanguage}_${success.subtitleSecondaryLanguage}_${success.subtitlePrimaryLikelyAi}_${success.subtitleSecondaryLikelyAi}_${subtitleAutoPreference.name}"
        }
    }
    var localSubtitleDisplayModePreference by rememberSaveable("${subtitleToggleKey}_mode") {
        mutableStateOf(
            if (subtitleFeatureEnabled) {
                val subtitleSuccess = uiState as? VideoPlaybackUiState.Success
                resolveSubtitleDisplayModeByAutoPreference(
                    preference = subtitleAutoPreference,
                    hasPrimaryTrack = subtitlePrimaryTrackBound,
                    hasSecondaryTrack = subtitleSecondaryTrackBound,
                    primaryTrackLikelyAi = subtitlePrimaryLikelyAi,
                    secondaryTrackLikelyAi = subtitleSecondaryLikelyAi,
                    isMuted = subtitleAutoModeMuted,
                    primaryTrackLanguage = subtitleSuccess?.subtitlePrimaryLanguage,
                    secondaryTrackLanguage = subtitleSuccess?.subtitleSecondaryLanguage
                )
            } else {
                SubtitleDisplayMode.OFF
            }
        )
    }
    var subtitleLargeTextByUser by rememberSaveable("${subtitleToggleKey}_large") {
        mutableStateOf(false)
    }
    val subtitleTextSizeSpec = remember(uiLayoutWidthDp, subtitleLargeTextByUser) {
        com.android.purebilibili.feature.video.subtitle.resolveSubtitleTextSizeSpec(
            playerWidthDp = uiLayoutWidthDp,
            largeTextEnabled = subtitleLargeTextByUser
        )
    }
    val subtitleDisplayModePreference = subtitleDisplayModePreferenceOverride ?: localSubtitleDisplayModePreference
    val applySubtitleDisplayModePreferenceChange: (SubtitleDisplayMode) -> Unit = remember(
        subtitleDisplayModePreferenceOverride,
        onSubtitleDisplayModePreferenceOverrideChange
    ) {
        if (subtitleDisplayModePreferenceOverride != null) {
            onSubtitleDisplayModePreferenceOverrideChange
        } else {
            { mode -> localSubtitleDisplayModePreference = mode }
        }
    }
    val subtitleDisplayMode = remember(
        subtitleFeatureEnabled,
        subtitleBelongsToCurrentVideo,
        subtitleDisplayModePreference,
        subtitlePrimaryAvailable,
        subtitleSecondaryAvailable,
        subtitlePrimaryTrackBound,
        subtitleSecondaryTrackBound
    ) {
        if (!subtitleFeatureEnabled || !subtitleBelongsToCurrentVideo) {
            SubtitleDisplayMode.OFF
        } else {
            normalizeSubtitleDisplayMode(
                preferredMode = subtitleDisplayModePreference,
                hasPrimaryTrack = subtitlePrimaryTrackBound || subtitlePrimaryAvailable,
                hasSecondaryTrack = subtitleSecondaryTrackBound || subtitleSecondaryAvailable
            )
        }
    }
    val subtitleOverlayEnabled = subtitleFeatureEnabled && subtitleDisplayMode != SubtitleDisplayMode.OFF
    val primaryFallbackLabel = stringResource(R.string.w10v_lang_zh)
    val subtitlePrimaryLabel = remember(uiState, primaryFallbackLabel) {
        val success = uiState as? VideoPlaybackUiState.Success
        val selectedTrack = success?.subtitleTracks?.firstOrNull {
            it.trackKey == success.subtitlePrimaryTrackKey
        }
        if (selectedTrack != null) {
            return@remember resolveSubtitleTrackDisplayLabel(selectedTrack)
        }
        resolveSubtitleLanguageLabel(
            languageCode = success?.takeIf {
                it.subtitleOwnerBvid == it.info.bvid && it.subtitleOwnerCid == it.info.cid
            }?.subtitlePrimaryLanguage,
            fallbackLabel = primaryFallbackLabel
        )
    }
    val secondaryFallbackLabel = stringResource(R.string.w10v_lang_en)
    val subtitleSecondaryLabel = remember(uiState, secondaryFallbackLabel) {
        val success = uiState as? VideoPlaybackUiState.Success
        val selectedTrack = success?.subtitleTracks?.firstOrNull {
            it.trackKey == success.subtitleSecondaryTrackKey
        }
        if (selectedTrack != null) {
            return@remember resolveSubtitleTrackDisplayLabel(selectedTrack)
        }
        resolveSubtitleLanguageLabel(
            languageCode = success?.takeIf {
                it.subtitleOwnerBvid == it.info.bvid && it.subtitleOwnerCid == it.info.cid
            }?.subtitleSecondaryLanguage,
            fallbackLabel = secondaryFallbackLabel
        )
    }
    val subtitleTrackOptions = remember(uiState) {
        val success = uiState as? VideoPlaybackUiState.Success ?: return@remember emptyList()
        if (success.subtitleOwnerBvid != success.info.bvid || success.subtitleOwnerCid != success.info.cid) {
            return@remember emptyList()
        }
        buildSubtitleTrackOptions(
            tracks = success.subtitleTracks,
            selectedTrackKey = success.subtitlePrimaryTrackKey
        )
    }

    return VideoPlayerSubtitleControls(
        featureEnabled = subtitleFeatureEnabled,
        controlState = SubtitleControlUiState(
            trackAvailable = subtitleControlAvailability.trackAvailable,
            primaryAvailable = subtitleControlAvailability.primarySelectable,
            secondaryAvailable = subtitleControlAvailability.secondarySelectable,
            enabled = subtitleOverlayEnabled,
            displayMode = subtitleDisplayMode,
            primaryLabel = subtitlePrimaryLabel,
            secondaryLabel = subtitleSecondaryLabel,
            trackOptions = subtitleTrackOptions,
            largeTextEnabled = subtitleLargeTextByUser,
            positionLocked = positionLocked,
        ),
        textSize = subtitleTextSizeSpec,
        onModePreferenceChange = applySubtitleDisplayModePreferenceChange,
        onLargeTextChange = { subtitleLargeTextByUser = it },
    )
}
