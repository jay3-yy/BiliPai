package com.android.purebilibili.feature.video.ui.overlay

import com.android.purebilibili.core.ui.liquidglass.primitives.GlassCapsuleShape
import com.android.purebilibili.core.ui.liquidglass.primitives.withGlassCorners
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.ui.LocalAppThemeConfig
import com.android.purebilibili.core.ui.LocalComponentMotionEnabled
import com.android.purebilibili.core.ui.LocalSystemReduceMotion
import com.android.purebilibili.core.ui.blur.rememberContinuousBackdrop
import com.android.purebilibili.core.ui.liquidglass.policy.LocalGlassQualityTier
import com.android.purebilibili.feature.home.components.liquid.lens
import com.android.purebilibili.feature.home.components.rememberMaterialBackdropBlur
import com.android.purebilibili.feature.video.ui.section.playerBackdropRecordingAllowed
import top.yukonga.miuix.kmp.blur.BackdropEffectScope
import top.yukonga.miuix.kmp.blur.drawBackdrop
import com.android.purebilibili.core.ui.components.LocalElasticPressEnabled
import com.android.purebilibili.core.ui.components.LocalAppTopBarIconDecorationEnabled
import com.android.purebilibili.core.ui.components.LocalAppIconButtonGlassSurfaceProvided
import com.android.purebilibili.core.ui.components.appElasticPress
import com.android.purebilibili.core.ui.components.rememberAppElasticPressState
import com.android.purebilibili.feature.home.components.biliPaiFloatingDockShell
import com.android.purebilibili.feature.home.components.LocalLiquidGlassRenderConfig
import com.android.purebilibili.feature.home.components.resolveBiliPaiBottomBarContainerColor
import top.yukonga.miuix.kmp.blur.Backdrop

private val LocalPlayerGlassGroupSurface = compositionLocalOf { false }

internal val LocalPlayerControlGlassEnabled = compositionLocalOf { false }
internal val LocalPlayerLevelGestureActive = compositionLocalOf { false }

/** The page owns capture; the controls only consume sibling content layers. */
internal val LocalPlayerPageBackdrop = compositionLocalOf<Backdrop?> { null }

@Composable
internal fun PlayerControlsBackdropHost(
    enabled: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val glass = enabled && LocalAppThemeConfig.current.liquidGlassEnabled
    val backdrop = LocalPlayerPageBackdrop.current
    Box(modifier = modifier) {
        CompositionLocalProvider(
            // 按钮只提供菜单锚点与交互，滑块和弹窗共享播放器底图。
            com.android.purebilibili.core.ui.components.LocalAppGlassMenuBackdrop provides backdrop.takeIf { glass },
            LocalPlayerControlGlassEnabled provides glass,
        ) { content() }
    }
}

internal const val PLAYER_GLASS_VISIBILITY_DURATION_MS = 300

/** The progress track retains pointer ownership; this thumb is visual only. */
@Composable
internal fun PlayerControlGlassThumb(size: Dp, dragging: Boolean, modifier: Modifier) {
    if (size <= 0.dp) return
    val motion = LocalComponentMotionEnabled.current && !LocalSystemReduceMotion.current
    val scale = androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (dragging && motion) 1.18f else 1f,
        animationSpec = androidx.compose.animation.core.spring(dampingRatio = 0.8f, stiffness = 400f),
        label = "playerGlassSeekThumb",
    )
    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
            }
            .playerThumbMaterial(size),
    )
}

// 滑块只消费播放器已就绪的底图，不额外请求视频帧或创建独立录制源。
@Composable
private fun Modifier.playerThumbMaterial(diameter: Dp): Modifier {
    val backdrop = LocalPlayerPageBackdrop.current
    if (backdrop == null || !playerBackdropRecordingAllowed()) return background(Color.White, GlassCapsuleShape)

    val tuning = LocalLiquidGlassRenderConfig.current.tuning
    val tier = LocalGlassQualityTier.current.value
    val density = LocalDensity.current
    val materialBlur = rememberMaterialBackdropBlur(tuning)
    val effects = remember(diameter, density, tier, tuning, materialBlur) {
        // 限制移动采样区的外扩；小滑块无需使用整块浮层的模糊与折射半径。
        val radius = with(density) { minOf(tuning.backdropBlurRadius.dp, diameter * 0.25f, 3.dp).toPx() }
        val depth = if (tier.allowsRefraction) tuning.contentDistortionScale * 0.3f else 0f
        val height = with(density) { minOf((tuning.refractionHeight * depth).dp, diameter * 0.4f).toPx() }
        val amount = with(density) { minOf((tuning.refractionAmount * depth).dp, diameter * 0.2f).toPx() }
        val block: BackdropEffectScope.() -> Unit = {
            if (radius > 0.5f) materialBlur(radius)
            if (height > 0f && amount > 0f) lens(height, amount, qualityTier = tier)
        }
        block
    }
    return drawBackdrop(
        backdrop = rememberContinuousBackdrop(backdrop),
        shape = { GlassCapsuleShape },
        effects = effects,
        onDrawSurface = { drawRect(Color.White.copy(alpha = 0.46f)) },
    ).border(0.8.dp, Color.White.copy(alpha = 0.82f), GlassCapsuleShape)
}

/** 玻璃单图标采用等宽高槽位；文字胶囊与原生控件保留各自尺寸。 */
internal val PlayerGlassIconButtonSize = 34.dp

/** 常驻按钮保留尺寸、点击与回弹。只有临时提示显式提供底图时才绘制玻璃。 */
@Composable
internal fun PlayerControlGlassDock(
    enabled: Boolean,
    modifier: Modifier = Modifier,
    shape: Shape = CircleShape,
    feedbackBackdrop: Backdrop? = null,
    minimumReadabilityScrimAlpha: Float = 0f,
    content: @Composable BoxScope.() -> Unit,
) {
    val glassLayout = enabled && LocalAppThemeConfig.current.liquidGlassEnabled && !LocalPlayerGlassGroupSurface.current
    val contour = shape.withGlassCorners(glassLayout)
    val glass = glassLayout && feedbackBackdrop != null
    val feedbackEnabled = enabled && LocalComponentMotionEnabled.current && LocalElasticPressEnabled.current
    val elastic = rememberAppElasticPressState(feedbackStrength = if (shape == CircleShape || shape == GlassCapsuleShape) 1f else 0.6f)
    val ownsDrag = remember { mutableStateOf(false) }
    val shellSource = if (glass) {
        com.android.purebilibili.core.ui.blur.rememberChromeBackdropSource()
    } else null
    Box(
        modifier = modifier
            .appElasticPress(
                enabled = enabled,
                state = elastic,
                transformInBackdrop = glass,
                immediatePress = glassLayout,
                highlightShape = contour,
                // Observe the dock's own scroll gesture as well as its background drag.
                allowConsumedDrag = { feedbackEnabled || ownsDrag.value },
            )
            .then(if (enabled) Modifier.pointerInput(Unit) {
                // Controls claim drags inside their hit region; video gestures stay outside.
                // Descendant horizontal scrolling still gets first refusal in Main.
                detectDragGestures(
                    onDragStart = { ownsDrag.value = true },
                    onDragEnd = { ownsDrag.value = false },
                    onDragCancel = { ownsDrag.value = false },
                    onDrag = { change, _ -> change.consume() },
                )
            } else Modifier),
        // 内容层接收与原控件相同的最小尺寸，固定圆形按钮中的对齐与触控范围保持一致。
        propagateMinConstraints = glassLayout,
    ) {
        if (glass) {
            val tuning = LocalLiquidGlassRenderConfig.current.tuning
            val shellTuning = remember(tuning, minimumReadabilityScrimAlpha) {
                tuning.copy(contentReadabilityScrimAlpha = maxOf(tuning.contentReadabilityScrimAlpha, minimumReadabilityScrimAlpha))
            }
            val containerColor = resolveBiliPaiBottomBarContainerColor(
                darkTheme = true,
                liquidGlassTuning = shellTuning,
            )
            // 外壳单独录制，正文与子控件只消费录制结果，避免背景源包含自身。
            Box(
                Modifier.matchParentSize()
                    .then(shellSource?.modifier ?: Modifier)
                    .biliPaiFloatingDockShell(
                        backdrop = feedbackBackdrop,
                        shape = contour,
                        containerColor = containerColor,
                        pressProgress = 0f,
                        lensIntensity = 1f,
                        liquidGlassTuning = shellTuning,
                        darkTheme = true,
                        interactionLayerBlock = elastic.layerBlock,
                        interactionState = elastic,
                    ),
            )
        }
        val dockContent: @Composable BoxScope.() -> Unit = {
            CompositionLocalProvider(
                LocalElasticPressEnabled provides (!feedbackEnabled && LocalElasticPressEnabled.current),
                LocalAppTopBarIconDecorationEnabled provides false,
                // 播放器控件保留媒体表面的白色前景，不跟随外部页面明暗取色。
                LocalAppIconButtonGlassSurfaceProvided provides true,
                androidx.compose.material3.LocalContentColor provides Color.White,
                top.yukonga.miuix.kmp.theme.LocalContentColor provides Color.White,
            ) {
                com.android.purebilibili.core.ui.blur.AppGlassContainerContent(
                    enabled = glass && shellSource != null,
                    backdrop = shellSource?.takeIf { it.isReady }?.backdrop ?: feedbackBackdrop,
                    ownsDeformation = feedbackEnabled,
                ) { content() }
            }
        }
        if (glass) {
            Box(Modifier.graphicsLayer(elastic.layerBlock), content = dockContent)
        } else dockContent()
    }
}

/** 竖屏相邻操作共用按压反馈，保留各自的弹窗锚点。 */
@Composable
internal fun PlayerControlGlassGroup(
    enabled: Boolean,
    content: @Composable () -> Unit,
) {
    if (enabled && LocalAppThemeConfig.current.liquidGlassEnabled) {
        PlayerControlGlassDock(enabled = true, shape = GlassCapsuleShape) {
            CompositionLocalProvider(LocalPlayerGlassGroupSurface provides true) { content() }
        }
    } else content()
}
