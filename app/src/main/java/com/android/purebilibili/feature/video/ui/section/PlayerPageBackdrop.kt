package com.android.purebilibili.feature.video.ui.section

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.MutableState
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.android.purebilibili.core.ui.blur.ChromeBackdropSource
import com.android.purebilibili.core.ui.blur.LocalChromeBackdropRecordingAllowed
import com.android.purebilibili.core.ui.blur.LocalFoldableChromeBackdropPaused
import com.android.purebilibili.core.ui.blur.rememberChromeBackdropSource
import com.android.purebilibili.core.ui.liquidglass.policy.LocalGlassQualityTier
import com.android.purebilibili.core.ui.motion.continuityTween
import com.android.purebilibili.feature.home.components.liquid.rememberCombinedBackdrop
import com.android.purebilibili.feature.video.ambient.AmbientRenderFrame
import com.android.purebilibili.feature.video.ui.overlay.PLAYER_GLASS_VISIBILITY_DURATION_MS
import kotlin.math.roundToInt
import top.yukonga.miuix.kmp.blur.Backdrop

/**
 * Capture the player page in paint order, excluding all glass consumers.
 * Each source modifier belongs to exactly one sibling container. Miuix owns
 * coordinates and layer lifetime; detached optional layers draw nothing.
 */
@Stable
internal class PlayerPageBackdrop(
    val video: ChromeBackdropSource,
    val surfaceFrame: MutableState<AmbientRenderFrame?>?,
    val cover: ChromeBackdropSource,
    val danmaku: ChromeBackdropSource?,
    val subtitles: ChromeBackdropSource,
    val backdrop: Backdrop,
) {
    val ready by derivedStateOf {
        video.isReady && (surfaceFrame == null || surfaceFrame.value?.videoBoundsInWindow != null)
    }
}

@Composable
internal fun rememberPlayerPageBackdrop(
    recordingEnabled: Boolean = LocalChromeBackdropRecordingAllowed.current,
    drawVideoDirectly: Boolean = true,
    surfaceOutput: Boolean,
): PlayerPageBackdrop {
    // 重新开始采样时使用空的帧槽，上一轮迟到的采样不能使新一轮提前就绪。
    val surfaceFrame = if (surfaceOutput && recordingEnabled) {
        remember { mutableStateOf<AmbientRenderFrame?>(null) }
    } else null
    val video = androidx.compose.runtime.key(surfaceOutput) {
        rememberChromeBackdropSource(
            recordingEnabled = recordingEnabled,
            drawContentToScreen = !surfaceOutput,
            drawScreenContentDirectly = drawVideoDirectly,
        )
    }
    val cover = rememberChromeBackdropSource(recordingEnabled = recordingEnabled)
    // 弹幕宿主内含 AndroidView(DanmakuRenderView)，必须直接绘制到屏幕，避免启停录制时切换离屏层导致弹幕抖动。
    val danmaku = if (surfaceOutput) null else rememberChromeBackdropSource(
        recordingEnabled = recordingEnabled,
        drawScreenContentDirectly = true,
    )
    val subtitles = rememberChromeBackdropSource(recordingEnabled = recordingEnabled)
    val videoAndCover = rememberCombinedBackdrop(video.backdrop, cover.backdrop)
    val withDanmaku = if (danmaku == null) videoAndCover else rememberCombinedBackdrop(videoAndCover, danmaku.backdrop)
    val page = rememberCombinedBackdrop(withDanmaku, subtitles.backdrop)
    return remember(video, surfaceFrame, cover, danmaku, subtitles, page) {
        PlayerPageBackdrop(video, surfaceFrame, cover, danmaku, subtitles, page)
    }
}

internal val LocalPlayerFeedbackCapture = compositionLocalOf<PlayerPageBackdropCapture?> { null }

@Stable
internal class PlayerPageBackdropCapture {
    // 进度、长按倍速和双指倍速可能同时退场，各自释放自己的采样请求。
    var feedbackConsumers by androidx.compose.runtime.mutableIntStateOf(0)
    var activePage by mutableStateOf<PlayerPageBackdrop?>(null)
    val gestureGlassVisible = mutableStateOf(false)
    val feedbackVisible: Boolean get() = gestureGlassVisible.value || feedbackConsumers > 0

    // 隐藏底图的录制节点只能挂在采样 Canvas 上，绝不能包住真实的 SurfaceView。
    val videoModifier = Modifier.composed { activePage?.takeIf { it.surfaceFrame == null }?.video?.modifier ?: Modifier }
    val coverModifier = Modifier.composed { activePage?.cover?.modifier ?: Modifier }
    val danmakuModifier = Modifier.composed { activePage?.danmaku?.modifier ?: Modifier }
    val subtitlesModifier = Modifier.composed { activePage?.subtitles?.modifier ?: Modifier }

    val surfaceFrame: MutableState<AmbientRenderFrame?>? get() = activePage?.surfaceFrame

    val readyBackdrop: Backdrop?
        get() = activePage?.takeIf { it.ready }?.backdrop
}

@Composable
internal fun PlayerPageBackdropCaptureEffect(
    capture: PlayerPageBackdropCapture,
    glassSupported: Boolean,
    visualWorkActive: Boolean,
    miniMode: Boolean,
    overlaysSuppressed: Boolean,
    requestCapture: () -> Boolean,
    hasTextureView: () -> Boolean,
    drawVideoDirectly: Boolean = true,
) {
    val outlet = LocalStagePageBackdropOutlet.current
    // 舞台按钮显隐独立于材质，降级或无采样能力时仍能操作。
    val requested = (glassSupported || outlet != null) && visualWorkActive &&
        !overlaysSuppressed && requestCapture()
    val recordingAllowed = glassSupported && playerBackdropRecordingAllowed()
    val visibility = if (recordingAllowed && visualWorkActive && !miniMode && !overlaysSuppressed) {
        animateFloatAsState(
            targetValue = if (requested) 1f else 0f,
            animationSpec = continuityTween(PLAYER_GLASS_VISIBILITY_DURATION_MS),
            label = "playerPageCaptureVisibility",
        )
    } else null
    val exitVisible by remember(visibility) { derivedStateOf { (visibility?.value ?: 0f) > 0f } }
    val capturing = shouldCapturePlayerPageBackdrop(
        glassSupported = glassSupported,
        controlsRequestCapture = requested,
        // 手势胶囊还会停留并退场，独立于控制条，不能延长舞台按钮的可见时间。
        controlsExitVisible = exitVisible || capture.gestureGlassVisible.value,
        feedbackConsumers = capture.feedbackConsumers,
        visualWorkActive = visualWorkActive,
        miniMode = miniMode,
        overlaysSuppressed = overlaysSuppressed,
        recordingAllowed = recordingAllowed,
    )
    // 同一播放器的控件反复显隐时复用图层，原生路径无需创建四组背景源。
    val page = if (glassSupported) {
        rememberPlayerPageBackdrop(
            recordingEnabled = capturing,
            drawVideoDirectly = drawVideoDirectly,
            surfaceOutput = !hasTextureView(),
        )
    } else null
    SideEffect { capture.activePage = page.takeIf { capturing } }

    if (outlet != null) {
        val backdrop = if (capturing && page != null && page.ready) page.backdrop else null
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
    hdr: Boolean,
    existingTextureRequest: Boolean,
    inWindowFullscreenHost: Boolean = false,
    glassSupported: Boolean = false,
): Boolean = !hdr &&
    (inWindowFullscreenHost || glassSupported || existingTextureRequest)

/** 只在是否允许录制发生变化时更新采样层。画质切档不改变视频输出面。 */
@Composable
internal fun playerBackdropRecordingAllowed(): Boolean {
    if (!LocalChromeBackdropRecordingAllowed.current || LocalFoldableChromeBackdropPaused.current ||
        com.android.purebilibili.core.ui.performance.isLowBlurBudgetForced()
    ) return false
    val tier = LocalGlassQualityTier.current
    return remember(tier) { derivedStateOf { tier.value.allowsRealtimeBackdrop } }.value
}

/** 采样只服务活跃页面的可见控制层；视觉许可与后台音频播放许可分别控制。 */
internal fun shouldCapturePlayerPageBackdrop(
    glassSupported: Boolean,
    controlsRequestCapture: Boolean,
    controlsExitVisible: Boolean,
    visualWorkActive: Boolean,
    miniMode: Boolean,
    overlaysSuppressed: Boolean,
    recordingAllowed: Boolean = true,
    feedbackConsumers: Int = 0,
): Boolean = glassSupported && recordingAllowed && visualWorkActive && !miniMode && !overlaysSuppressed &&
    (controlsRequestCapture || controlsExitVisible || feedbackConsumers > 0)

/** 仅录入玻璃的隐藏底图，绝不把低分辨率帧叠到实际播放画面上。 */
@Composable
internal fun BoxScope.PlayerSurfaceGlassLayer(capture: PlayerPageBackdropCapture) {
    val page = capture.activePage ?: return
    PlayerSurfaceGlassLayer(page.video, page.surfaceFrame ?: return)
}

internal fun resolvePlayerSurfaceGlassBounds(
    liveBounds: androidx.compose.ui.geometry.Rect?,
    capturedBounds: androidx.compose.ui.geometry.Rect?,
): androidx.compose.ui.geometry.Rect? = liveBounds?.takeIf {
    it.width > 0f && it.height > 0f
} ?: capturedBounds?.takeIf {
    it.width > 0f && it.height > 0f
}

@Composable
internal fun BoxScope.PlayerSurfaceGlassLayer(
    source: ChromeBackdropSource,
    frame: MutableState<AmbientRenderFrame?>,
) {
    val presentation = com.android.purebilibili.feature.video.ambient.LocalAmbientPresentation.current
    val ready by remember(frame) { derivedStateOf { frame.value?.videoBoundsInWindow != null } }
    if (!ready) return
    var origin by remember { mutableStateOf<Offset?>(null) }
    val originReady by remember { derivedStateOf { origin != null } }
    // 先取得窗口原点再挂载采样 Canvas，避免首帧以 Offset.Zero 偏移录制导致玻璃折射跳变/穿帮。
    Box(
        Modifier
            .matchParentSize()
            .onGloballyPositioned { origin = it.positionInWindow() },
    ) {
        if (!originReady) return@Box
        Canvas(
            Modifier
                .matchParentSize()
                .then(source.modifier),
        ) {
            // 暂停态 SurfaceView 固定缓冲尺寸时不触发 surfaceChanged；订阅实时几何修订号，
            // 在折叠/放大返回等布局变化后立即按当前视频矩形重绘玻璃底图。
            presentation?.videoBoundsRevision
            val sample = frame.value ?: return@Canvas
            val bounds = resolvePlayerSurfaceGlassBounds(
                liveBounds = presentation?.videoBoundsInWindow?.invoke(),
                capturedBounds = sample.videoBoundsInWindow,
            ) ?: return@Canvas
            val measuredOrigin = origin ?: return@Canvas
            drawRect(androidx.compose.ui.graphics.Color.Black)
            drawImage(
                image = sample.raw,
                dstOffset = IntOffset(
                    (bounds.left - measuredOrigin.x).roundToInt(),
                    (bounds.top - measuredOrigin.y).roundToInt(),
                ),
                dstSize = IntSize(
                    bounds.width.roundToInt().coerceAtLeast(1),
                    bounds.height.roundToInt().coerceAtLeast(1),
                ),
            )
        }
    }
}
