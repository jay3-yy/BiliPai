package com.android.purebilibili.feature.video.ui.components

import androidx.compose.runtime.staticCompositionLocalOf
import com.android.purebilibili.core.store.SettingsManager

internal enum class PlayerPipEntryAction {
    SystemPip,
    InAppMini,
}

internal val LocalPlayerPipEntryAction = staticCompositionLocalOf {
    PlayerPipEntryAction.SystemPip
}

internal fun resolvePlayerPipEntryAction(
    mode: SettingsManager.MiniPlayerMode,
    systemPipSupported: Boolean,
    stopPlaybackOnExit: Boolean = false,
    backgroundPlaybackEnabled: Boolean = true,
): PlayerPipEntryAction {
    return if (!stopPlaybackOnExit && backgroundPlaybackEnabled && systemPipSupported && mode.supportsSystemPip) {
        PlayerPipEntryAction.SystemPip
    } else {
        PlayerPipEntryAction.InAppMini
    }
}
