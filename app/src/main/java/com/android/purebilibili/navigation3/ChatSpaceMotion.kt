package com.android.purebilibili.navigation3

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.unit.IntSize
import com.android.purebilibili.core.ui.transition.CardMotionTiming
import top.yukonga.miuix.kmp.nav.transition.NavMotion
import top.yukonga.miuix.kmp.nav.transition.NavSettleSpec

internal val ChatSpaceOpenCurve = CubicBezierEasing(0.30f, 0.06f, 0.22f, 1f)
internal val ChatSpaceCloseCurve = CubicBezierEasing(0.28f, 0.08f, 0.24f, 1f)
internal const val ChatSpaceOpenMillis = 360
internal const val ChatSpaceCloseMillis = 300
private const val CHAT_SPACE_CAPSULE_PAD_RATIO = 0.22f

internal fun chatSpaceMotion(
    closing: Boolean,
    cardTiming: CardMotionTiming? = null,
): NavMotion {
    if (cardTiming != null && !cardTiming.config.isDefaultStandard) {
        return sharedCardMotion(cardTiming, closing)
    }
    return NavMotion(
        programmatic = if (closing) NavSettleSpec.Tween(ChatSpaceCloseMillis, ChatSpaceCloseCurve)
            else NavSettleSpec.Tween(ChatSpaceOpenMillis, ChatSpaceOpenCurve),
        commit = NavSettleSpec.Tween(260, ChatSpaceCloseCurve, matchReleaseVelocity = true),
        cancel = NavSettleSpec.Spring(stiffness = 720f, visibilityThreshold = 0.0005f),
    )
}

internal fun chatSpacePhase(start: Float, end: Float, progress: Float): Float {
    val t = ((progress - start) / (end - start)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

internal fun chatSpaceShell(avatar: Rect, host: IntSize, rtl: Boolean, open: Float): Rect {
    val p = open.coerceIn(0f, 1f)
    val width = host.width.toFloat()
    val pad = avatar.height * CHAT_SPACE_CAPSULE_PAD_RATIO
    val start = Rect(
        left = if (rtl) width - avatar.right else avatar.left - pad,
        top = avatar.top - pad,
        right = if (rtl) avatar.right + pad else width - avatar.left.coerceAtLeast(0f),
        bottom = avatar.bottom + pad,
    )
    val full = Rect(0f, 0f, width, host.height.toFloat())
    val horizontal = 1f - (1f - p) * (1f - p)
    // 纵向起跑略晚于横向，形成胶囊先横拉再下展的轮廓；末段不做二次平滑减速，避免与自定义曲线叠加拖尾。
    val verticalRamp = ((p - 0.08f) / 0.92f).coerceIn(0f, 1f)
    val vertical = verticalRamp * verticalRamp
    val wide = lerp(start, full, horizontal)
    return Rect(wide.left, wide.top, wide.right, start.bottom + (full.bottom - start.bottom) * vertical)
}

internal fun chatSpaceCornerRadius(
    source: Rect,
    open: Float,
    targetCornerRadiusPx: Float = 0f,
): Float {
    val startHeight = source.height * (1f + CHAT_SPACE_CAPSULE_PAD_RATIO * 2f)
    val startRadius = startHeight * 0.5f
    val settle = chatSpacePhase(0.55f, 1f, open)
    return startRadius + (targetCornerRadiusPx - startRadius) * settle
}

internal fun chatSpaceSurfaceAlpha(
    glass: Boolean,
    open: Float,
    realtimeBackdropActive: Boolean,
): Float {
    val enter = chatSpacePhase(0f, 0.08f, open)
    if (!glass) return enter
    val base = if (realtimeBackdropActive) 0.70f else 0.82f
    val settle = chatSpacePhase(0.68f, 1f, open)
    return enter * (base + (1f - base) * settle)
}

internal fun chatSpaceEdgeAlpha(glass: Boolean, open: Float): Float {
    if (!glass) return 0f
    return 0.22f * chatSpacePhase(0f, 0.10f, open) * (1f - chatSpacePhase(0.72f, 0.98f, open))
}

internal fun chatSpaceScrimFraction(open: Float): Float {
    return 0.18f * chatSpacePhase(0f, 0.85f, open)
}

internal data class ChatSpaceBackMorphFrame(
    val scaleX: Float,
    val scaleY: Float,
    val pillAlpha: Float,
    val spaceIconAlpha: Float,
    val chatIconAlpha: Float,
    val edgeAlpha: Float,
)

/**
 * 空间页与聊天页顶栏返回按钮的跨页液态形变：
 * 返回阶段（Space -> Chat）横向拉出胶囊张力并轻微纵向收腰，中段软淡交接图标；
 * 非玻璃模式保持轻量原生缩放与图标交叉淡入淡出，不额外绘制玻璃描边。
 */
internal fun chatSpaceBackMorph(
    open: Float,
    returning: Boolean,
    glass: Boolean,
): ChatSpaceBackMorphFrame {
    val p = open.coerceIn(0f, 1f)
    val activeEnvelope = chatSpacePhase(0f, 0.06f, p) * (1f - chatSpacePhase(0.94f, 1f, p))
    val bell = 4f * p * (1f - p)
    val spaceIcon = chatSpacePhase(0.45f, 0.85f, p) * activeEnvelope
    val chatIcon = (1f - chatSpacePhase(0.15f, 0.55f, p)) * activeEnvelope
    if (!glass) {
        val nativeScale = 1f + (if (returning) 0.06f else 0.04f) * bell
        return ChatSpaceBackMorphFrame(
            scaleX = nativeScale,
            scaleY = nativeScale,
            pillAlpha = 0f,
            spaceIconAlpha = spaceIcon,
            chatIconAlpha = chatIcon,
            edgeAlpha = 0f,
        )
    }
    val stretchX = if (returning) 0.28f else 0.18f
    val squeezeY = if (returning) 0.08f else 0.05f
    return ChatSpaceBackMorphFrame(
        scaleX = 1f + stretchX * bell,
        scaleY = 1f - squeezeY * bell,
        pillAlpha = activeEnvelope,
        spaceIconAlpha = spaceIcon,
        chatIconAlpha = chatIcon,
        edgeAlpha = 0.26f * bell * activeEnvelope,
    )
}
