package com.android.purebilibili.navigation3

import android.os.Build
import android.view.View
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.structuralEqualityPolicy
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.LocalAppThemeConfig
import com.android.purebilibili.core.ui.LocalComponentMotionEnabled
import com.android.purebilibili.core.ui.LocalSystemReduceMotion
import com.android.purebilibili.core.ui.adaptive.MotionTier
import com.android.purebilibili.core.ui.blur.LocalAppLowBlurBudgetForced
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.isAppInDarkTheme
import com.android.purebilibili.core.ui.rememberAppBackIcon
import com.android.purebilibili.core.ui.transition.AppBackCapsuleLabelChip
import com.android.purebilibili.core.ui.transition.NavBackButtonAnchorRegistry
import com.android.purebilibili.core.ui.transition.NavBackButtonLabelSpec
import com.android.purebilibili.core.ui.transition.NavBackButtonRealTransform
import com.android.purebilibili.feature.home.components.LocalLiquidGlassRenderConfig
import com.android.purebilibili.feature.home.components.resolveBiliPaiBottomBarContainerColor
import top.yukonga.miuix.kmp.nav.transition.NavTransitionScope
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt

internal const val BACK_MORPH_HANDOFF_MIN = 0.005f
internal const val BACK_MORPH_HANDOFF_MAX = 0.995f
private const val BACK_MORPH_MAX_BLUR_DP = 6.5f
private const val BACK_MORPH_LABEL_MAX_BLUR_DP = 7.5f
private const val BACK_MORPH_LEADING_ANCHOR_SHARE = 0.15f
// 带标签胶囊内图标为 20dp，单图标圆钮内图标为 24dp；跨页过渡按比例平滑过渡避免端点大小跳变。
private const val BACK_MORPH_LABELED_ICON_SCALE = 20f / 24f

internal data class NavBackButtonCapsuleGeometry(
    val capsuleRect: Rect,
    val iconCenter: Offset,
    val labelAnchor: Offset,
)

internal data class NavBackButtonMorphFrame(
    val showOverlay: Boolean,
    val hideSourceReal: Boolean,
    val hideDestinationReal: Boolean,
    val destinationRealTransform: NavBackButtonRealTransform,
    val iconScale: Float,
    val pillAlpha: Float,
    val topSheenAlpha: Float,
    val edgeAlpha: Float,
    val sourceIconAlpha: Float,
    val destinationIconAlpha: Float,
    val iconBlurRadiusDp: Float,
    val trailingStretchRatio: Float,
    val heightBreathRatio: Float,
    val sourceLabelAlpha: Float = 0f,
    val destinationLabelAlpha: Float = 0f,
    val labelBlurRadiusDp: Float = 0f,
    val sourceLabelSlideFraction: Float = 0f,
    val destinationLabelSlideFraction: Float = 0f,
    val sourceLabelScale: Float = 1f,
    val destinationLabelScale: Float = 1f,
    val capsuleWidthProgress: Float? = null,
    val geometryOpen: Float? = null,
    val landingScale: Float = 1f,
)

internal fun backMorphSmoothstep(edge0: Float, edge1: Float, x: Float): Float {
    val u = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
    return u * u * (3f - 2f * u)
}

private fun backButtonLandingScale(remaining: Float, labeled: Boolean, glass: Boolean): Float {
    if (remaining >= 0.14f) return 1f
    val compression = when {
        !glass -> 0.04f
        labeled -> 0.065f
        else -> 0.10f
    }
    val rebound = compression * 0.32f
    return when {
        remaining >= 0.065f -> 1f - compression * (1f - backMorphSmoothstep(0.065f, 0.14f, remaining))
        remaining >= 0.020f -> 1f + rebound -
            (compression + rebound) * backMorphSmoothstep(0.020f, 0.065f, remaining)
        else -> 1f + rebound * backMorphSmoothstep(BACK_MORPH_HANDOFF_MIN, 0.020f, remaining)
    }
}

/**
 * 计算真实体育场胶囊几何（True Stadium RoundRect）：
 * - 支持等宽圆形互切（`40dp ↔ 40dp`）以及带父页标题/未读计数的真宽度跨页形变（如 `88dp [< 1219] ↔ 40dp [<]`）；
 * - 起始边锚定（LTR 稳左缘、RTL 稳右缘），尾端按真宽度差平滑收缩/舒展，两端恒保持正半圆弧；
 * - 当两端本身存在显著宽度差时自动衰减额外拉伸量，避免宽胶囊反向鼓胀；
 * - 图标中心锚定在起始侧半圆内，文字锚点紧贴图标尾侧，两者均不被横向拉伸。
 */
internal fun resolveNavBackButtonCapsuleGeometry(
    startRect: Rect,
    endRect: Rect,
    open: Float,
    frame: NavBackButtonMorphFrame,
    rtl: Boolean = false,
): NavBackButtonCapsuleGeometry {
    val p = frame.geometryOpen ?: if (open.isFinite()) open.coerceIn(0f, 1f) else 1f
    val widthDelta = abs(endRect.width - startRect.width)
    val baseHeight = ((startRect.height + endRect.height) * 0.5f).coerceAtLeast(1f)
    // 真宽度跨页形变（如 < 1219 -> <）自带显著宽幅变化：宽度略领先平滑收拢，并衰减人工拉伸避免先胀后缩。
    val hasTrueWidthMorph = widthDelta > baseHeight * 0.18f
    val widthProgress = frame.capsuleWidthProgress ?: if (hasTrueWidthMorph) {
        1f - (1f - p).pow(1.18f)
    } else {
        p
    }
    val posRect = lerp(startRect, endRect, p)
    val morphedWidth = startRect.width + (endRect.width - startRect.width) * widthProgress
    val morphedHeight = posRect.height
    val base = if (rtl) {
        Rect(
            left = posRect.right - morphedWidth,
            top = posRect.top,
            right = posRect.right,
            bottom = posRect.bottom,
        )
    } else {
        Rect(
            left = posRect.left,
            top = posRect.top,
            right = posRect.left + morphedWidth,
            bottom = posRect.bottom,
        )
    }
    val extraStretchDamping = (1f - (widthDelta / baseHeight).coerceIn(0f, 1f) * 0.65f).coerceIn(0.35f, 1f)
    val breathPx = morphedHeight * frame.heightBreathRatio
    val stretchPx = if (frame.capsuleWidthProgress != null) {
        // 私信胶囊的高度与宽度同步膨起，收成圆钮时不能让高度超过宽度。
        maxOf(morphedHeight * frame.trailingStretchRatio, morphedHeight + breathPx - morphedWidth)
    } else {
        (morphedHeight * frame.trailingStretchRatio * extraStretchDamping).coerceAtLeast(0f)
    }
    val leading = if (frame.capsuleWidthProgress != null) breathPx * 0.72f
        else stretchPx * BACK_MORPH_LEADING_ANCHOR_SHARE
    val trailing = stretchPx - leading
    val left = base.left - (if (rtl) trailing else leading)
    val right = base.right + (if (rtl) leading else trailing)
    val top = base.top - breathPx * 0.5f
    val bottom = base.bottom + breathPx * 0.5f
    val insetX = (right - left) * (1f - frame.landingScale) * 0.5f
    val insetY = (bottom - top) * (1f - frame.landingScale) * 0.5f
    val capsule = Rect(left + insetX, top + insetY, right - insetX, bottom - insetY)
    val leadingSlotDiameter = if (frame.capsuleWidthProgress != null) capsule.height
        else morphedHeight * frame.landingScale
    val iconCenterX = if (rtl) {
        capsule.right - leadingSlotDiameter * 0.5f
    } else {
        capsule.left + leadingSlotDiameter * 0.5f
    }
    val labelAnchorX = if (rtl) {
        capsule.right - leadingSlotDiameter * 0.825f
    } else {
        capsule.left + leadingSlotDiameter * 0.825f
    }
    return NavBackButtonCapsuleGeometry(
        capsuleRect = capsule,
        iconCenter = Offset(iconCenterX, capsule.center.y),
        labelAnchor = Offset(labelAnchorX, capsule.center.y),
    )
}

/**
 * 计算全局顶栏返回按钮跨页联动帧：
 * - 两端均有返回按钮时使用单一原子互斥区间 `p ∈ (0.005, 0.995)`：
 *   叠层接管期间胶囊外壳保持恒定 1.0 实体密度，真实按钮同帧隐藏，彻底消除双层叠加与半透明闪烁；
 * - 支持父/子任一端或两端携带标题/未读计数文字（如 `< 1219` ↔ `<` 或 `< 动态` ↔ `< 设置`），
 *   文字在中段以最高 7.5dp 液态模糊融解并随尾缘轻移，与录屏节奏一致；
 * - 液态玻璃下施加起始边锚定的体育场延展、顶光折射层及 Android 12+ 图标模糊融解；
 * - 非玻璃（MD3/Miuix）保持干净原生轻呼吸与文字/图标交接，零玻璃底壳/描边/模糊；
 * - 仅目标页有返回按钮时（如首页→设置/详情），目标按钮平滑水滴浮现、返回提前收起。
 */
internal fun resolveNavBackButtonMorphFrame(
    open: Float,
    returning: Boolean,
    glass: Boolean,
    lowBlurBudget: Boolean,
    reducedMotion: Boolean,
    hasSourceBack: Boolean,
    hasDestinationBack: Boolean,
    iconsMatch: Boolean = true,
    hasSourceLabel: Boolean = false,
    hasDestinationLabel: Boolean = false,
    labelsMatch: Boolean = false,
): NavBackButtonMorphFrame {
    val raw = if (open.isFinite()) open.coerceIn(0f, 1f) else 1f
    if (reducedMotion || !hasDestinationBack) {
        return NavBackButtonMorphFrame(
            showOverlay = false,
            hideSourceReal = false,
            hideDestinationReal = false,
            destinationRealTransform = NavBackButtonRealTransform.Identity,
            iconScale = 1f,
            pillAlpha = 0f,
            topSheenAlpha = 0f,
            edgeAlpha = 0f,
            sourceIconAlpha = 0f,
            destinationIconAlpha = 0f,
            iconBlurRadiusDp = 0f,
            trailingStretchRatio = 0f,
            heightBreathRatio = 0f,
        )
    }
    if (!hasSourceBack) {
        val destTransform = if (raw >= BACK_MORPH_HANDOFF_MAX) {
            NavBackButtonRealTransform.Identity
        } else if (!returning) {
            val u = backMorphSmoothstep(0.35f, 0.82f, raw)
            val scale = 0.72f + 0.28f * u
            NavBackButtonRealTransform(alpha = u, scaleX = scale, scaleY = scale)
        } else {
            val u = backMorphSmoothstep(0.28f, 0.68f, raw)
            val scale = 0.74f + 0.26f * u
            NavBackButtonRealTransform(alpha = u, scaleX = scale, scaleY = scale)
        }
        return NavBackButtonMorphFrame(
            showOverlay = false,
            hideSourceReal = false,
            hideDestinationReal = false,
            destinationRealTransform = destTransform,
            iconScale = 1f,
            pillAlpha = 0f,
            topSheenAlpha = 0f,
            edgeAlpha = 0f,
            sourceIconAlpha = 0f,
            destinationIconAlpha = 0f,
            iconBlurRadiusDp = 0f,
            trailingStretchRatio = 0f,
            heightBreathRatio = 0f,
        )
    }
    // 原子互斥交接：叠层显示与真实按钮隐藏共用同一阈值，绝不出现重叠过亮或空帧暗闪。
    val overlayOwns = raw > BACK_MORPH_HANDOFF_MIN && raw < BACK_MORPH_HANDOFF_MAX
    if (!overlayOwns) {
        return NavBackButtonMorphFrame(
            showOverlay = false,
            hideSourceReal = false,
            hideDestinationReal = false,
            destinationRealTransform = NavBackButtonRealTransform.Identity,
            iconScale = 1f,
            pillAlpha = 0f,
            topSheenAlpha = 0f,
            edgeAlpha = 0f,
            sourceIconAlpha = 0f,
            destinationIconAlpha = 0f,
            iconBlurRadiusDp = 0f,
            trailingStretchRatio = 0f,
            heightBreathRatio = 0f,
        )
    }
    // 先让轮廓接近目标，避免残余拉伸抵消压缩。按同一导航进度压入、回升、收稳。
    val remaining = if (returning) raw else 1f - raw
    val travel = remaining * backMorphSmoothstep(0.052f, 0.14f, remaining)
    val p = if (returning) travel else 1f - travel
    val landsOnLabel = if (returning) hasSourceLabel else hasDestinationLabel
    val landingScale = backButtonLandingScale(remaining, landsOnLabel, glass)
    val bell = (4f * p * (1f - p)).coerceIn(0f, 1f)
    val blurBell = bell * bell
    val sourceIconAlpha = if (iconsMatch) {
        if (glass) 1f - 0.18f * blurBell else 1f
    } else {
        1f - backMorphSmoothstep(0.22f, 0.56f, p)
    }
    val destIconAlpha = if (iconsMatch) {
        0f
    } else {
        backMorphSmoothstep(0.44f, 0.78f, p)
    }
    // 文字/未读计数融解节奏（对齐录屏 < 1219 <-> <）：
    // - 源端文字在 0.08..0.46 快速模糊淡出并向起始边轻滑；
    // - 目标端文字在 0.54..0.92 从雾化态迅速收清显现。
    val sourceLabelAlpha = when {
        !hasSourceLabel -> 0f
        labelsMatch -> if (glass) 1f - 0.20f * blurBell else 1f
        else -> 1f - backMorphSmoothstep(0.08f, 0.46f, p)
    }
    val destLabelAlpha = when {
        !hasDestinationLabel || labelsMatch -> 0f
        else -> backMorphSmoothstep(0.54f, 0.92f, p)
    }
    val sourceLabelSlide = if (hasSourceLabel && !labelsMatch) backMorphSmoothstep(0.04f, 0.48f, p) else 0f
    val destLabelSlide = if (hasDestinationLabel && !labelsMatch) 1f - backMorphSmoothstep(0.52f, 0.96f, p) else 0f
    // 水滴凝聚缩放：消散时微微收拢、浮现时随清晰度同步饱满，对齐录屏 0.26s..0.34s / 0.56s..0.62s 质感。
    val sourceLabelScale = if (hasSourceLabel && !labelsMatch) 0.78f + 0.22f * sourceLabelAlpha else 1f
    val destLabelScale = if (hasDestinationLabel && !labelsMatch) 0.78f + 0.22f * destLabelAlpha else 1f
    val startIconScale = if (hasSourceLabel) BACK_MORPH_LABELED_ICON_SCALE else 1f
    val endIconScale = if (hasDestinationLabel) BACK_MORPH_LABELED_ICON_SCALE else 1f
    val baseIconSizeScale = startIconScale + (endIconScale - startIconScale) * p
    val anyLabel = hasSourceLabel || hasDestinationLabel
    val labelBlurDp = if (glass && !lowBlurBudget && anyLabel) {
        BACK_MORPH_LABEL_MAX_BLUR_DP * bell
    } else 0f

    if (!glass) {
        return NavBackButtonMorphFrame(
            showOverlay = true,
            hideSourceReal = true,
            hideDestinationReal = true,
            destinationRealTransform = NavBackButtonRealTransform(alpha = 0f),
            geometryOpen = p,
            landingScale = landingScale,
            iconScale = landingScale * baseIconSizeScale * (1f + (if (returning) 0.04f else 0.03f) * bell),
            pillAlpha = 0f,
            topSheenAlpha = 0f,
            edgeAlpha = 0f,
            sourceIconAlpha = sourceIconAlpha,
            destinationIconAlpha = destIconAlpha,
            iconBlurRadiusDp = 0f,
            trailingStretchRatio = 0f,
            heightBreathRatio = 0f,
            sourceLabelAlpha = sourceLabelAlpha,
            destinationLabelAlpha = destLabelAlpha,
            labelBlurRadiusDp = 0f,
            sourceLabelSlideFraction = sourceLabelSlide,
            destinationLabelSlideFraction = destLabelSlide,
            sourceLabelScale = sourceLabelScale * landingScale,
            destinationLabelScale = destLabelScale * landingScale,
        )
    }
    val stretchMax = if (returning) 0.42f else 0.28f
    val heightBreath = if (returning) -0.08f else -0.05f
    return NavBackButtonMorphFrame(
        showOverlay = true,
        hideSourceReal = true,
        hideDestinationReal = true,
        destinationRealTransform = NavBackButtonRealTransform(alpha = 0f),
        geometryOpen = p,
        landingScale = landingScale,
        iconScale = landingScale * baseIconSizeScale * (1f - 0.08f * bell),
        pillAlpha = 1f,
        topSheenAlpha = if (lowBlurBudget) 0f else 0.10f + 0.08f * bell,
        edgeAlpha = if (lowBlurBudget) 0f else 0.14f + 0.16f * bell,
        sourceIconAlpha = sourceIconAlpha,
        destinationIconAlpha = destIconAlpha,
        iconBlurRadiusDp = if (lowBlurBudget) 0f else BACK_MORPH_MAX_BLUR_DP * bell,
        trailingStretchRatio = stretchMax * bell,
        heightBreathRatio = heightBreath * bell,
        sourceLabelAlpha = sourceLabelAlpha,
        destinationLabelAlpha = destLabelAlpha,
        labelBlurRadiusDp = labelBlurDp,
        sourceLabelSlideFraction = sourceLabelSlide,
        destinationLabelSlideFraction = destLabelSlide,
        sourceLabelScale = sourceLabelScale * landingScale,
        destinationLabelScale = destLabelScale * landingScale,
    )
}

internal data class NavBackButtonAnchorSnapshot(
    val token: Any,
    val rectInHost: Rect,
    val explicit: Boolean,
    val isCloseIcon: Boolean,
    val label: NavBackButtonLabelSpec? = null,
)

internal class ActiveNavBackMorphSession(
    val sourceOwner: BiliPaiNavKey,
    val destinationOwner: BiliPaiNavKey,
    val navScopeState: State<NavTransitionScope>,
    val isReturning: () -> Boolean,
    val liquidGlassEnabled: () -> Boolean,
    val lowBlurBudgetForced: () -> Boolean,
    val motionTier: () -> MotionTier,
    val reducedMotion: () -> Boolean,
)

internal class NavBackButtonMorphRegistry(
    override val hostView: View?,
) : NavBackButtonAnchorRegistry {
    private val anchors = mutableMapOf<Any, MutableMap<Any, NavBackButtonAnchorSnapshot>>()
    private val sessions = mutableListOf<ActiveNavBackMorphSession>()

    var anchorVersion by mutableIntStateOf(0)
        private set

    var activeSession by mutableStateOf<ActiveNavBackMorphSession?>(null)
        private set

    fun resolveAnchor(owner: Any): NavBackButtonAnchorSnapshot? {
        val entries = anchors[owner] ?: return null
        // 显式锚点（如聊天页返回按钮或带标题/未读计数胶囊）优先于顶栏自动槽位。
        return entries.values.firstOrNull { it.explicit } ?: entries.values.firstOrNull()
    }

    override fun updateAnchor(
        owner: Any,
        token: Any,
        rectInHost: Rect,
        explicit: Boolean,
        isCloseIcon: Boolean,
        label: NavBackButtonLabelSpec?,
    ) {
        val previous = resolveAnchor(owner)
        val map = anchors.getOrPut(owner) { mutableMapOf() }
        map[token] = NavBackButtonAnchorSnapshot(
            token = token,
            rectInHost = rectInHost,
            explicit = explicit,
            isCloseIcon = isCloseIcon,
            label = label,
        )
        val updated = resolveAnchor(owner)
        if (previous == null ||
            updated == null ||
            previous.isCloseIcon != updated.isCloseIcon ||
            previous.label != updated.label
        ) {
            anchorVersion += 1
        }
    }

    override fun clearAnchor(owner: Any, token: Any) {
        val map = anchors[owner] ?: return
        val removed = map.remove(token)
        if (map.isEmpty()) {
            anchors.remove(owner)
        }
        if (removed != null && anchors[owner] == null) {
            anchorVersion += 1
        }
    }

    fun attachSession(session: ActiveNavBackMorphSession) {
        sessions.removeAll { it === session }
        sessions.add(session)
        activeSession = sessions.lastOrNull()
    }

    fun detachSession(session: ActiveNavBackMorphSession) {
        sessions.removeAll { it === session }
        activeSession = sessions.lastOrNull()
    }

    override fun resolveRealButtonTransform(owner: Any, token: Any): NavBackButtonRealTransform {
        val session = activeSession ?: return NavBackButtonRealTransform.Identity
        if (owner != session.sourceOwner && owner != session.destinationOwner) {
            return NavBackButtonRealTransform.Identity
        }
        val activeAnchor = resolveAnchor(owner) ?: return NavBackButtonRealTransform.Identity
        if (activeAnchor.token !== token) return NavBackButtonRealTransform.Identity
        val scope = session.navScopeState.value
        val morphing = isDeterministicSharedContainerMorphing(
            relativeDepth = scope.relativeDepth,
            isRunning = scope.isRunning,
            isRemoving = scope.isRemoving,
            gestureActive = scope.gesture != null,
        )
        if (!morphing) return NavBackButtonRealTransform.Identity
        val sourceAnchor = resolveAnchor(session.sourceOwner)
        val destAnchor = resolveAnchor(session.destinationOwner)
        val openFraction = (1f + scope.relativeDepth.coerceAtMost(0f)).coerceIn(0f, 1f)
        val frame = resolveNavBackButtonMorphFrame(
            open = openFraction,
            returning = session.isReturning() || scope.isRemoving || scope.gesture != null,
            glass = session.liquidGlassEnabled(),
            lowBlurBudget = session.lowBlurBudgetForced(),
            reducedMotion = session.reducedMotion() || session.motionTier() == MotionTier.Reduced,
            hasSourceBack = sourceAnchor != null,
            hasDestinationBack = destAnchor != null,
            iconsMatch = (sourceAnchor?.isCloseIcon ?: false) == (destAnchor?.isCloseIcon ?: false),
            hasSourceLabel = sourceAnchor?.label != null,
            hasDestinationLabel = destAnchor?.label != null,
            labelsMatch = sourceAnchor?.label != null && sourceAnchor.label == destAnchor?.label,
        )
        return when (owner) {
            session.sourceOwner -> if (frame.hideSourceReal) {
                NavBackButtonRealTransform(alpha = 0f)
            } else {
                NavBackButtonRealTransform.Identity
            }
            session.destinationOwner -> frame.destinationRealTransform
            else -> NavBackButtonRealTransform.Identity
        }
    }
}

/**
 * 将处于形变期的共享容器转场注册到顶栏返回按钮跨页形变宿主；
 * 仅在粗粒度布尔状态 `morphing` 翻转时挂载/卸载会话，不在逐帧深度变化时重组页面。
 */
@Composable
internal fun BindNavBackButtonMorphSession(
    registry: NavBackButtonMorphRegistry,
    sourceOwner: BiliPaiNavKey,
    destinationOwner: BiliPaiNavKey,
    navScope: NavTransitionScope,
    isReturning: () -> Boolean,
    liquidGlassEnabled: () -> Boolean,
    lowBlurBudgetForced: () -> Boolean,
    motionTier: () -> MotionTier,
    reducedMotion: () -> Boolean,
) {
    val latestScope = rememberUpdatedState(navScope)
    val morphing by remember(navScope) {
        derivedStateOf(structuralEqualityPolicy()) {
            val s = latestScope.value
            isDeterministicSharedContainerMorphing(
                relativeDepth = s.relativeDepth,
                isRunning = s.isRunning,
                isRemoving = s.isRemoving,
                gestureActive = s.gesture != null,
            )
        }
    }
    DisposableEffect(registry, sourceOwner, destinationOwner, morphing) {
        if (!morphing) {
            onDispose {}
        } else {
            val session = ActiveNavBackMorphSession(
                sourceOwner = sourceOwner,
                destinationOwner = destinationOwner,
                navScopeState = latestScope,
                isReturning = isReturning,
                liquidGlassEnabled = liquidGlassEnabled,
                lowBlurBudgetForced = lowBlurBudgetForced,
                motionTier = motionTier,
                reducedMotion = reducedMotion,
            )
            registry.attachSession(session)
            onDispose { registry.detachSession(session) }
        }
    }
}

internal class DynamicCapsuleClipShape(
    private val rectProvider: () -> Rect?,
) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val rect = rectProvider() ?: return Outline.Rectangle(Rect(Offset.Zero, size))
        val r = rect.height * 0.5f
        return Outline.Rounded(RoundRect(rect = rect, cornerRadius = CornerRadius(r, r)))
    }
}

@Composable
internal fun NavBackMorphLabelContent(
    label: NavBackButtonLabelSpec,
    iconTint: Color,
) {
    AppBackCapsuleLabelChip(
        label = label,
        contentColor = iconTint,
    )
}

/**
 * 导航宿主顶层跨页返回按钮液态形变叠层：
 * - 外壳以真实体育场 `RoundRect` 在宿主坐标系绘制，支持 `40dp ↔ 40dp` 与带标题/未读计数的真宽度跨页融解；
 * - 图标与可选文字负载均裁切在实时胶囊轮廓内，独立等比定位并叠加 Android 12+ 柔和液态模糊。
 */
@Composable
internal fun NavBackButtonMorphOverlay(
    registry: NavBackButtonMorphRegistry,
) {
    val session = registry.activeSession ?: return
    val componentMotionEnabled = LocalComponentMotionEnabled.current
    val systemReduceMotion = LocalSystemReduceMotion.current
    if (!componentMotionEnabled || systemReduceMotion) return

    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val isDarkTheme = isAppInDarkTheme()
    val renderConfig = LocalLiquidGlassRenderConfig.current
    val pillSurface = resolveBiliPaiBottomBarContainerColor(
        darkTheme = isDarkTheme,
        liquidGlassTuning = renderConfig.tuning,
        surfaceColor = AppSurfaceTokens.surfaceContainer(),
    )
    val iconTint = MaterialTheme.colorScheme.onSurface
    val backIcon = rememberAppBackIcon()
    val glassEnabled = LocalAppThemeConfig.current.liquidGlassEnabled
    val lowBlurBudgetState = LocalAppLowBlurBudgetForced.current

    // 仅在锚点首次挂载、图标类型或文字负载变化时触发一次轻重组。
    @Suppress("UNUSED_VARIABLE")
    val observedAnchorVersion = registry.anchorVersion
    val initialSource = registry.resolveAnchor(session.sourceOwner) ?: return
    val initialDest = registry.resolveAnchor(session.destinationOwner) ?: return
    val sourceIconVector = if (initialSource.isCloseIcon) Icons.Filled.Close else backIcon
    val destIconVector = if (initialDest.isCloseIcon) Icons.Filled.Close else backIcon
    val iconsMatch = initialSource.isCloseIcon == initialDest.isCloseIcon
    val sourceLabel = initialSource.label
    val destLabel = initialDest.label
    val labelsMatch = sourceLabel != null && sourceLabel == destLabel
    val iconBlurCache = remember(session) { NavBackButtonBlurEffectCache() }
    val labelBlurCache = remember(session) { NavBackButtonBlurEffectCache() }

    fun resolveLiveFrameAndGeometry(): Pair<NavBackButtonMorphFrame, NavBackButtonCapsuleGeometry>? {
        val scope = session.navScopeState.value
        val start = registry.resolveAnchor(session.sourceOwner)?.rectInHost ?: return null
        val end = registry.resolveAnchor(session.destinationOwner)?.rectInHost ?: return null
        val morphing = isDeterministicSharedContainerMorphing(
            relativeDepth = scope.relativeDepth,
            isRunning = scope.isRunning,
            isRemoving = scope.isRemoving,
            gestureActive = scope.gesture != null,
        )
        if (!morphing) return null
        val p = (1f + scope.relativeDepth.coerceAtMost(0f)).coerceIn(0f, 1f)
        val frame = resolveNavBackButtonMorphFrame(
            open = p,
            returning = session.isReturning() || scope.isRemoving || scope.gesture != null,
            glass = glassEnabled && session.liquidGlassEnabled(),
            lowBlurBudget = lowBlurBudgetState.value || session.lowBlurBudgetForced(),
            reducedMotion = session.reducedMotion() || session.motionTier() == MotionTier.Reduced,
            hasSourceBack = true,
            hasDestinationBack = true,
            iconsMatch = iconsMatch,
            hasSourceLabel = sourceLabel != null,
            hasDestinationLabel = destLabel != null,
            labelsMatch = labelsMatch,
        )
        if (!frame.showOverlay) return null
        val geom = resolveNavBackButtonCapsuleGeometry(start, end, p, frame, rtl = rtl)
        return frame to geom
    }

    val capsuleClipShape = remember(session, rtl, glassEnabled, iconsMatch, sourceLabel, destLabel) {
        DynamicCapsuleClipShape { resolveLiveFrameAndGeometry()?.second?.capsuleRect }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clearAndSetSemantics {}
            .drawBehind {
                val (frame, geom) = resolveLiveFrameAndGeometry() ?: return@drawBehind
                if (frame.pillAlpha <= 0.005f) return@drawBehind
                val rect = geom.capsuleRect
                val corner = CornerRadius(rect.height * 0.5f, rect.height * 0.5f)
                drawRoundRect(
                    color = pillSurface.copy(alpha = pillSurface.alpha * frame.pillAlpha),
                    topLeft = rect.topLeft,
                    size = rect.size,
                    cornerRadius = corner,
                )
                if (frame.topSheenAlpha > 0.005f) {
                    val sheenBrush = Brush.verticalGradient(
                        0f to Color.White.copy(alpha = frame.topSheenAlpha),
                        0.52f to Color.Transparent,
                        startY = rect.top,
                        endY = rect.bottom,
                    )
                    drawRoundRect(
                        brush = sheenBrush,
                        topLeft = rect.topLeft,
                        size = rect.size,
                        cornerRadius = corner,
                    )
                }
                if (frame.edgeAlpha > 0.005f) {
                    val rimBrush = Brush.verticalGradient(
                        0f to Color.White.copy(alpha = frame.edgeAlpha),
                        0.45f to Color.White.copy(alpha = frame.edgeAlpha * 0.45f),
                        1f to Color.White.copy(alpha = frame.edgeAlpha * 0.16f),
                        startY = rect.top,
                        endY = rect.bottom,
                    )
                    drawRoundRect(
                        brush = rimBrush,
                        topLeft = rect.topLeft,
                        size = rect.size,
                        cornerRadius = corner,
                        style = Stroke(0.75.dp.toPx()),
                    )
                }
            },
    ) {
        Box(
            contentAlignment = Alignment.Center,
            // 预留 12dp 溢出画布供 6.5dp 高斯模糊自由羽化，避免被 24dp 图标框硬裁成方块。
            modifier = Modifier
                .size(48.dp)
                .graphicsLayer {
                    val resolved = resolveLiveFrameAndGeometry()
                    if (resolved == null || size.width <= 0f || size.height <= 0f) {
                        alpha = 0f
                        renderEffect = null
                        return@graphicsLayer
                    }
                    val (frame, geom) = resolved
                    transformOrigin = TransformOrigin.Center
                    translationX = geom.iconCenter.x - size.width * 0.5f
                    translationY = geom.iconCenter.y - size.height * 0.5f
                    scaleX = frame.iconScale
                    scaleY = frame.iconScale
                    alpha = 1f
                    renderEffect = iconBlurCache.resolve(frame.iconBlurRadiusDp * this.density)
                },
        ) {
            AppIcon(
                imageVector = sourceIconVector,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.graphicsLayer {
                    val resolved = resolveLiveFrameAndGeometry()
                    alpha = resolved?.first?.sourceIconAlpha ?: 0f
                },
            )
            if (!iconsMatch) {
                AppIcon(
                    imageVector = destIconVector,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.graphicsLayer {
                        val resolved = resolveLiveFrameAndGeometry()
                        alpha = resolved?.first?.destinationIconAlpha ?: 0f
                    },
                )
            }
        }
        if (sourceLabel != null || destLabel != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val active = resolveLiveFrameAndGeometry() != null
                        clip = active
                        shape = capsuleClipShape
                        alpha = if (active) 1f else 0f
                    },
            ) {
                if (sourceLabel != null) {
                    Box(
                        contentAlignment = if (rtl) Alignment.CenterEnd else Alignment.CenterStart,
                        modifier = Modifier
                            .graphicsLayer {
                                val resolved = resolveLiveFrameAndGeometry()
                                if (resolved == null || size.width <= 0f || size.height <= 0f) {
                                    alpha = 0f
                                    renderEffect = null
                                    return@graphicsLayer
                                }
                                val (frame, geom) = resolved
                                val slidePx = (if (rtl) 10.dp.toPx() else -10.dp.toPx()) *
                                    frame.sourceLabelSlideFraction
                                val contentOffsetX = if (rtl) {
                                    geom.labelAnchor.x - size.width + 12.dp.toPx() + slidePx
                                } else {
                                    geom.labelAnchor.x - 12.dp.toPx() + slidePx
                                }
                                translationX = contentOffsetX
                                translationY = geom.labelAnchor.y - size.height * 0.5f
                                transformOrigin = TransformOrigin(if (rtl) 1f else 0f, 0.5f)
                                scaleX = frame.sourceLabelScale
                                scaleY = frame.sourceLabelScale
                                alpha = frame.sourceLabelAlpha
                                renderEffect = labelBlurCache.resolve(frame.labelBlurRadiusDp * this.density)
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        NavBackMorphLabelContent(label = sourceLabel, iconTint = iconTint)
                    }
                }
                if (destLabel != null && !labelsMatch) {
                    Box(
                        contentAlignment = if (rtl) Alignment.CenterEnd else Alignment.CenterStart,
                        modifier = Modifier
                            .graphicsLayer {
                                val resolved = resolveLiveFrameAndGeometry()
                                if (resolved == null || size.width <= 0f || size.height <= 0f) {
                                    alpha = 0f
                                    renderEffect = null
                                    return@graphicsLayer
                                }
                                val (frame, geom) = resolved
                                val slidePx = (if (rtl) 10.dp.toPx() else -10.dp.toPx()) *
                                    frame.destinationLabelSlideFraction
                                val contentOffsetX = if (rtl) {
                                    geom.labelAnchor.x - size.width + 12.dp.toPx() + slidePx
                                } else {
                                    geom.labelAnchor.x - 12.dp.toPx() + slidePx
                                }
                                translationX = contentOffsetX
                                translationY = geom.labelAnchor.y - size.height * 0.5f
                                transformOrigin = TransformOrigin(if (rtl) 1f else 0f, 0.5f)
                                scaleX = frame.destinationLabelScale
                                scaleY = frame.destinationLabelScale
                                alpha = frame.destinationLabelAlpha
                                renderEffect = labelBlurCache.resolve(frame.labelBlurRadiusDp * this.density)
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        NavBackMorphLabelContent(label = destLabel, iconTint = iconTint)
                    }
                }
            }
        }
    }
}

internal class NavBackButtonBlurEffectCache {
    private var lastHalfPx = 0
    private var cached: RenderEffect? = null

    fun resolve(radiusPx: Float): RenderEffect? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
        val quantizedHalfPx = if (radiusPx.isFinite() && radiusPx >= 0.5f) {
            (radiusPx * 2f).roundToInt()
        } else 0
        if (quantizedHalfPx <= 0) {
            lastHalfPx = 0
            cached = null
            return null
        }
        if (quantizedHalfPx != lastHalfPx) {
            lastHalfPx = quantizedHalfPx
            val r = quantizedHalfPx * 0.5f
            cached = BlurEffect(r, r, TileMode.Decal)
        }
        return cached
    }
}
