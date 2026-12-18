package com.android.purebilibili.feature.video.ambient

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.MutableState
import androidx.media3.common.Player
import androidx.media3.ui.PlayerView

/** 竖屏和直播没有外部采样宿主。玻璃可独立请求底图，不开启额外的氛围光。 */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
internal fun rememberStandaloneAmbientPresentation(
    player: Player,
    playerView: PlayerView?,
    identity: Any,
    quality: Int,
    width: Int,
    height: Int,
    enabled: Boolean,
    firstFrameReady: Boolean,
    hdr: Boolean,
    anime4k: Boolean,
    glassFrame: MutableState<AmbientRenderFrame?>? = null,
    glassFeedbackVisible: Boolean = false,
): AmbientPresentation? {
    if (!enabled && glassFrame == null) return null
    val presentation = remember(player, identity) { AmbientPresentation() }
    val controller = remember(presentation) { AmbientFrameController(presentation) }
    CompositionLocalProvider(
        LocalAmbientPresentation provides presentation,
        LocalAmbientController provides controller,
    ) {
        BindPlayerAmbient(
            player = player,
            playerView = playerView,
            identity = identity,
            quality = quality,
            width = width,
            height = height,
            foreground = true,
            excluded = false,
            hdr = hdr,
            anime4k = anime4k,
            transitioning = false,
            firstFrameReady = firstFrameReady,
            statusBar = false,
            glassFrame = glassFrame,
            glassFeedbackVisible = glassFeedbackVisible,
            allowGlow = enabled,
            diagnosticLogging = false,
        )
    }
    return presentation.takeIf { enabled }
}
