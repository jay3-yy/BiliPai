package com.android.purebilibili.feature.video.ui.section

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import com.android.purebilibili.core.ui.blur.ChromeBackdropSource
import com.android.purebilibili.core.ui.blur.LocalChromeBackdropRecordingAllowed
import com.android.purebilibili.core.ui.blur.rememberChromeBackdropSource
import com.android.purebilibili.core.ui.motion.continuityTween
import com.android.purebilibili.feature.home.components.liquid.rememberCombinedBackdrop
import com.android.purebilibili.feature.video.ui.overlay.PLAYER_GLASS_VISIBILITY_DURATION_MS
import top.yukonga.miuix.kmp.blur.Backdrop

/**
 * Capture the player page in paint order, excluding all glass consumers.
 * Each source modifier belongs to exactly one sibling container. Miuix owns
 * coordinates and layer lifetime; detached optional layers draw nothing.
 */
@Stable
internal class PlayerPageBackdrop(
    val video: ChromeBackdropSource,
    val cover: ChromeBackdropSource,
    val danmaku: ChromeBackdropSource,
    val subtitles: ChromeBackdropSource,
    val backdrop: Backdrop,
)

@Composable
internal fun rememberPlayerPageBackdrop(
    recordingEnabled: Boolean = LocalChromeBackdropRecordingAllowed.current,
    includeDanmaku: Boolean = true,
): PlayerPageBackdrop {
    val video = rememberChromeBackdropSource(recordingEnabled = recordingEnabled)
    val cover = rememberChromeBackdropSource(recordingEnabled = recordingEnabled)
    val danmaku = rememberChromeBackdropSource(recordingEnabled = recordingEnabled && includeDanmaku)
    val subtitles = rememberChromeBackdropSource(recordingEnabled = recordingEnabled)
    val videoAndCover = rememberCombinedBackdrop(video.backdrop, cover.backdrop)
    val withDanmaku = if (includeDanmaku) {
        rememberCombinedBackdrop(videoAndCover, danmaku.backdrop)
    } else {
        videoAndCover
    }
    val page = rememberCombinedBackdrop(withDanmaku, subtitles.backdrop)
    return remember(video, cover, danmaku, subtitles, page) {
        PlayerPageBackdrop(video, cover, danmaku, subtitles, page)
    }
}

@Stable
internal class PlayerPageBackdropCapture {
    var activePage by mutableStateOf<PlayerPageBackdrop?>(null)

    // Resolve the recording modifier in its own scope. Showing chrome must not
    // invalidate the composition that owns the PlayerView and its first-frame state.
    val videoModifier = Modifier.composed { activePage?.video?.modifier ?: Modifier }
    val coverModifier = Modifier.composed { activePage?.cover?.modifier ?: Modifier }
    val danmakuModifier = Modifier.composed { activePage?.danmaku?.modifier ?: Modifier }
    val subtitlesModifier = Modifier.composed { activePage?.subtitles?.modifier ?: Modifier }

    val readyBackdrop: Backdrop?
        get() = activePage?.takeIf { it.video.isReady }?.backdrop
}

@Composable
internal fun PlayerPageBackdropCaptureEffect(
    capture: PlayerPageBackdropCapture,
    glassSupported: Boolean,
    visualWorkActive: Boolean,
    miniMode: Boolean,
    overlaysSuppressed: Boolean,
    firstFrameReady: Boolean,
    requestCapture: () -> Boolean,
    hasTextureView: () -> Boolean,
    includeDanmaku: Boolean = true,
) {
    val captureAllowed = firstFrameReady && visualWorkActive && !overlaysSuppressed
    val requested = captureAllowed && requestCapture()
    val visibility = animateFloatAsState(
        targetValue = if (glassSupported && requested) 1f else 0f,
        animationSpec = if (!captureAllowed || !glassSupported) {
            snap()
        } else {
            continuityTween(PLAYER_GLASS_VISIBILITY_DURATION_MS)
        },
        label = "playerPageCaptureVisibility",
    )
    val exitVisible by remember(visibility) { derivedStateOf { visibility.value > 0f } }
    val capturing = shouldCapturePlayerPageBackdrop(
        glassSupported = glassSupported,
        controlsRequestCapture = requested,
        controlsExitVisible = exitVisible,
        visualWorkActive = visualWorkActive,
        miniMode = miniMode,
        overlaysSuppressed = overlaysSuppressed,
        firstFrameReady = firstFrameReady,
    )
    val page = rememberPlayerPageBackdrop(
        recordingEnabled = capturing && LocalChromeBackdropRecordingAllowed.current,
        includeDanmaku = includeDanmaku,
    )
    SideEffect { capture.activePage = page.takeIf { capturing } }

    val outlet = LocalStagePageBackdropOutlet.current
    if (outlet != null) {
        val backdrop = page.backdrop.takeIf { capturing && page.video.isReady && hasTextureView() }
        DisposableEffect(outlet) {
            onDispose {
                outlet.backdrop = null
                outlet.visible = false
            }
        }
        SideEffect {
            outlet.backdrop = backdrop
            outlet.visible = requested
        }
    }
}

/**
 * 大屏竖屏舞台互动 dock 的播放页 backdrop 出口：VideoPlayerSection 在控制条
 * 显隐变化时写入（见 LocalStagePageBackdropOutlet），舞台层据此消费真实折射。
 * [visible] 跟随控制条显隐请求，dock 与控制条同起同落；[backdrop] 是当前
 * 采样窗口内的实时画面，采样停止后即为 null。
 */
@Stable
internal class PlayerPageBackdropOutlet {
    var backdrop by mutableStateOf<Backdrop?>(null)
    var visible by mutableStateOf(false)
}

internal val LocalStagePageBackdropOutlet = compositionLocalOf<PlayerPageBackdropOutlet?> { null }

internal fun supportsPlayerPageGlass(
    liquidGlassEnabled: Boolean,
    fullscreen: Boolean,
    portraitFullscreen: Boolean,
    hdr: Boolean,
    anime4k: Boolean,
    audioOnly: Boolean,
    pip: Boolean,
    detailInline: Boolean = false,
): Boolean = liquidGlassEnabled && (fullscreen || portraitFullscreen || detailInline) &&
    !hdr && !anime4k && !audioOnly && !pip

internal fun shouldUsePlayerPageTexture(
    glassSupported: Boolean,
    retainedGlassTexture: Boolean,
    hdr: Boolean,
    existingTextureRequest: Boolean,
): Boolean = !hdr && (glassSupported || retainedGlassTexture || existingTextureRequest)

/** 有实际画面后才给可见控制层录制；采样许可不控制媒体准备或播放。 */
internal fun shouldCapturePlayerPageBackdrop(
    glassSupported: Boolean,
    controlsRequestCapture: Boolean,
    controlsExitVisible: Boolean,
    visualWorkActive: Boolean,
    miniMode: Boolean,
    overlaysSuppressed: Boolean,
    firstFrameReady: Boolean = true,
): Boolean = firstFrameReady && glassSupported && visualWorkActive && !miniMode && !overlaysSuppressed &&
    (controlsRequestCapture || controlsExitVisible)
