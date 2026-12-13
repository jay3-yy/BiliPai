package com.android.purebilibili.navigation3

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.unit.IntSize
import com.android.purebilibili.core.ui.transition.CardMotionTiming
import top.yukonga.miuix.kmp.nav.transition.NavMotion
import top.yukonga.miuix.kmp.nav.transition.NavSettleSpec

internal val ChatSpaceOpenCurve = CubicBezierEasing(0.30f, 0.06f, 0.22f, 1f)
// 自动返回起步即有速度，松手路径仍由导航驱动匹配实际速度。
internal val ChatSpaceButtonCloseCurve = CubicBezierEasing(0.24f, 0.22f, 0.26f, 1f)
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
        programmatic = if (closing) NavSettleSpec.Tween(ChatSpaceCloseMillis, ChatSpaceButtonCloseCurve)
            else NavSettleSpec.Tween(ChatSpaceOpenMillis, ChatSpaceOpenCurve),
        commit = NavSettleSpec.Tween(260, ChatSpaceCloseCurve, matchReleaseVelocity = true),
        cancel = NavSettleSpec.Spring(stiffness = 720f, visibilityThreshold = 0.0005f),
    )
}

internal fun chatSpacePhase(start: Float, end: Float, progress: Float): Float {
    val t = ((progress - start) / (end - start)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

internal fun chatSpaceShellHorizontalProgress(open: Float): Float {
    val p = open.coerceIn(0f, 1f)
    return 1f - (1f - p) * (1f - p)
}

internal fun chatSpaceShellVerticalProgress(open: Float): Float {
    val p = open.coerceIn(0f, 1f)
    // 纵向起跑略晚于横向，形成胶囊先横拉再下展的轮廓；末段不做二次平滑减速，避免与自定义曲线叠加拖尾。
    val verticalRamp = ((p - 0.08f) / 0.92f).coerceIn(0f, 1f)
    return verticalRamp * verticalRamp
}

internal fun chatSpaceShell(avatar: Rect, host: IntSize, rtl: Boolean, open: Float): Rect {
    val p = open.coerceIn(0f, 1f)
    val width = host.width.toFloat().coerceAtLeast(0f)
    val height = host.height.toFloat().coerceAtLeast(0f)
    val pad = avatar.height * CHAT_SPACE_CAPSULE_PAD_RATIO
    val minTitleSpan = avatar.height * 3.5f
    val start = if (rtl) {
        val right = (avatar.right + pad).coerceIn(0f, width)
        val symmetricLeft = width - avatar.right.coerceAtMost(width)
        val desiredLeft = (avatar.left - pad - minTitleSpan)
            .coerceAtLeast(pad.coerceAtMost((avatar.left - pad).coerceAtLeast(0f)))
        val left = minOf(symmetricLeft, desiredLeft).coerceIn(0f, right)
        Rect(
            left = left,
            top = avatar.top - pad,
            right = right,
            bottom = avatar.bottom + pad,
        )
    } else {
        val left = (avatar.left - pad).coerceIn(0f, width)
        val symmetricRight = width - avatar.left.coerceAtLeast(0f)
        val desiredRight = (avatar.right + pad + minTitleSpan)
            .coerceAtMost((width - pad).coerceAtLeast((avatar.right + pad).coerceAtMost(width)))
        val right = maxOf(symmetricRight, desiredRight).coerceIn(left, width)
        Rect(
            left = left,
            top = avatar.top - pad,
            right = right,
            bottom = avatar.bottom + pad,
        )
    }
    val full = Rect(0f, 0f, width, height)
    val horizontal = chatSpaceShellHorizontalProgress(p)
    val vertical = chatSpaceShellVerticalProgress(p)
    val wide = lerp(start, full, horizontal)
    return Rect(wide.left, wide.top, wide.right, start.bottom + (full.bottom - start.bottom) * vertical)
}

internal fun isChatSpaceIdentityTargetVisible(
    measuredTarget: Rect?,
    hostSize: IntSize,
): Boolean = measuredTarget != null &&
    measuredTarget.width > 0f &&
    measuredTarget.height > 0f &&
    measuredTarget.left >= 0f && measuredTarget.right <= hostSize.width.toFloat() &&
    measuredTarget.top >= 0f &&
    measuredTarget.bottom <= hostSize.height.toFloat()

/**
 * 解析私信→空间转场中头像/标题的落点：
 * - 若空间页已测量出可视区域内的真实锚点，直接使用；
 * - 展开阶段首帧允许回退到估算落点；返回阶段若空间页处于错误/加载态或头部已滚出视口，
 *   不凭空生成虚拟头像与标题飞出。
 */
internal fun resolveChatSpaceIdentityTarget(
    measuredTarget: Rect?,
    hostSize: IntSize,
    fallbackTarget: Rect,
    returning: Boolean,
): Rect? {
    if (isChatSpaceIdentityTargetVisible(measuredTarget, hostSize)) return measuredTarget
    return if (returning) null else fallbackTarget
}

internal data class ChatSpaceFallbackIdentityTargets(
    val avatar: Rect,
    val title: Rect,
)

/**
 * 空间页首次加载尚未完成布局时，按真实 SpaceHeader 外边距与横竖屏排布估算头像与标题落点，
 * 并同步支持 RTL 镜像，避免真实头部挂载时横向大幅跳变。
 */
internal fun resolveChatSpaceFallbackIdentityTargets(
    hostSize: IntSize,
    statusBarTopPx: Float,
    heroHeightPx: Float,
    avatarOverlapPx: Float,
    avatarSizePx: Float,
    startInsetPx: Float,
    titleGapCompactTopPx: Float,
    titleGapExpandedStartPx: Float,
    titleGapExpandedTopPx: Float,
    maxTitleWidthPx: Float,
    titleHeightPx: Float,
    compactHeader: Boolean,
    rtl: Boolean,
): ChatSpaceFallbackIdentityTargets {
    val hostWidth = hostSize.width.toFloat().coerceAtLeast(0f)
    val avatarTop = statusBarTopPx + (heroHeightPx - avatarOverlapPx).coerceAtLeast(0f)
    val avatarLeft = if (rtl) {
        (hostWidth - startInsetPx - avatarSizePx).coerceAtLeast(0f)
    } else {
        startInsetPx.coerceAtMost((hostWidth - avatarSizePx).coerceAtLeast(0f))
    }
    val avatar = Rect(
        left = avatarLeft,
        top = avatarTop,
        right = avatarLeft + avatarSizePx,
        bottom = avatarTop + avatarSizePx,
    )
    val titleWidth = maxTitleWidthPx.coerceAtLeast(0f)
    val titleTop = if (compactHeader) {
        avatar.bottom + titleGapCompactTopPx
    } else {
        avatar.top + titleGapExpandedTopPx
    }
    val titleLeft = if (compactHeader) {
        if (rtl) (hostWidth - startInsetPx - titleWidth).coerceAtLeast(0f) else avatarLeft
    } else {
        if (rtl) {
            (avatar.left - titleGapExpandedStartPx - titleWidth).coerceAtLeast(0f)
        } else {
            avatar.right + titleGapExpandedStartPx
        }
    }
    val title = Rect(
        left = titleLeft,
        top = titleTop,
        right = titleLeft + titleWidth,
        bottom = titleTop + titleHeightPx,
    )
    return ChatSpaceFallbackIdentityTargets(avatar = avatar, title = title)
}

/**
 * 空间页顶栏返回按钮首帧尚未完成测量时，按起始胶囊的起始边估算等高圆形返回钮落点，
 * 避免带未读数胶囊首帧误按等宽拉伸后在第二帧突跳回缩。
 */
internal fun resolveChatSpaceBackTargetRect(
    start: Rect,
    measuredTarget: Rect?,
    rtl: Boolean,
): Rect {
    if (measuredTarget != null && measuredTarget.width > 0f && measuredTarget.height > 0f) {
        return measuredTarget
    }
    val diameter = start.height.coerceAtLeast(1f)
    return if (rtl) {
        Rect(
            left = start.right - diameter,
            top = start.top,
            right = start.right,
            bottom = start.bottom,
        )
    } else {
        Rect(
            left = start.left,
            top = start.top,
            right = start.left + diameter,
            bottom = start.bottom,
        )
    }
}

/** 收口时整体交还私信顶栏，玻璃采样、壁纸与头像不能独立淡出。 */
internal fun chatSpaceShellOpacity(open: Float): Float =
    chatSpacePhase(BACK_MORPH_HANDOFF_MIN, 0.045f, open)

internal fun chatSpaceContentAlpha(open: Float): Float = chatSpacePhase(0.14f, 0.76f, open)

private const val CHAT_SPACE_HANDOFF_START = 0.80f

/** 头像与昵称抵达后再交接给空间页。 */
internal fun chatSpaceIdentityHandoffProgress(open: Float): Float =
    chatSpacePhase(CHAT_SPACE_HANDOFF_START, 0.96f, open)

// 两层采用普通 SrcOver 合成。先补齐底层再淡出上层，避免两者同时半透明露出白底。
internal fun chatSpaceDestinationIdentityAlpha(open: Float): Float =
    (2f * chatSpaceIdentityHandoffProgress(open)).coerceAtMost(1f)

internal fun chatSpaceFlightIdentityAlpha(open: Float): Float =
    (2f - 2f * chatSpaceIdentityHandoffProgress(open)).coerceAtMost(1f)

/**
 * 计算私信↔空间飞行头像与标题帧：
 * 纵向位移与尺寸缩放与 [chatSpaceShell] 的纵向展开曲线保持同步，并约束在壳层垂直范围内，
 * 避免胶囊已收拢至顶栏高度时头像与标题仍悬垂在胶囊下方遮挡聊天内容。
 */
internal fun chatSpaceIdentityFrame(
    start: Rect,
    end: Rect,
    shell: Rect,
    open: Float,
    avatar: Boolean,
): Rect {
    val p = open.coerceIn(0f, 1f)
    // 交叉淡入开始时两份头像和文字必须已经重合，收回时沿同一路径反向移动。
    val travel = (p / CHAT_SPACE_HANDOFF_START).coerceIn(0f, 1f)
    val vertical = chatSpaceShellVerticalProgress(travel)
    val horizontal = if (avatar) travel else travel * (0.86f + 0.14f * travel)
    val width = start.width + (end.width - start.width) * vertical
    val height = start.height + (end.height - start.height) * vertical
    val left = start.left + (end.left - start.left) * horizontal
    val rawTop = start.top + (end.top - start.top) * vertical
    val minTop = shell.top
    val maxTop = (shell.bottom - height).coerceAtLeast(minTop)
    val top = rawTop.coerceIn(minTop, maxTop)
    return Rect(left, top, left + width, top + height)
}

/** 窄屏昵称从头像侧边移至下方，两者仍在同一行时留出头像的实际绘制宽度。 */
internal fun chatSpaceTitleLeft(title: Rect, drawnWidth: Float, avatar: Rect, rtl: Boolean): Float {
    val gap = avatar.width * 0.10f
    val separated = chatSpacePhase(-gap, gap, title.top - avatar.bottom)
    val beside = if (rtl) {
        minOf(title.left, avatar.left - gap - drawnWidth)
    } else {
        maxOf(title.left, avatar.right + gap)
    }
    return beside + (title.left - beside) * separated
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

internal fun chatSpaceBlurFraction(open: Float): Float =
    (0.32f + 0.68f * chatSpacePhase(0f, 0.38f, open)) * (1f - chatSpacePhase(0.76f, 1f, open))

internal fun chatSpaceSurfaceAlpha(
    glass: Boolean,
    open: Float,
    realtimeBackdropActive: Boolean,
): Float {
    val enter = chatSpacePhase(0f, 0.08f, open)
    if (!glass) return enter
    val base = if (realtimeBackdropActive) {
        0.34f + 0.36f * chatSpacePhase(0.06f, 0.38f, open)
    } else 0.82f
    val settle = chatSpacePhase(0.68f, 1f, open)
    return enter * (base + (1f - base) * settle)
}

internal fun chatSpaceScrimFraction(open: Float): Float {
    return 0.18f * chatSpacePhase(0f, 0.85f, open)
}

/** 私信顶栏沿当前导航进度变形，拖回、取消和落位共用同一只按钮。 */
internal fun chatSpaceBackMorph(
    open: Float,
    returning: Boolean,
    glass: Boolean,
    lowBlurBudget: Boolean,
    iconsMatch: Boolean,
    hasLabel: Boolean,
): NavBackButtonMorphFrame {
    val p = open.coerceIn(0f, 1f)
    val base = resolveNavBackButtonMorphFrame(
        open = p,
        returning = returning,
        glass = glass,
        lowBlurBudget = lowBlurBudget,
        reducedMotion = false,
        hasSourceBack = true,
        hasDestinationBack = true,
        iconsMatch = iconsMatch,
        hasSourceLabel = hasLabel,
    )
    if (!glass || !base.showOverlay) return base

    // 导航曲线前快后慢。让外壳在行程中段鼓起，返回末段越过静止宽度再连续收稳。
    val position = base.geometryOpen ?: p
    val close = 1f - position
    val travel = if (returning) close * close else position * position
    val swell = 4f * travel * (1f - travel)
    val widthProgress = if (returning) 1f - chatSpacePhase(0f, 0.98f, close)
        else travel * position
    val overshoot = if (returning) {
        chatSpacePhase(0.42f, 0.86f, close) * (1f - chatSpacePhase(0.86f, 1f, close))
    } else 0f
    val blur = if (lowBlurBudget) 0f else swell * swell
    val towardSpace = if (returning) 1f - travel else travel
    val label = if (hasLabel) 1f - chatSpacePhase(0.06f, 0.82f, towardSpace) else 0f
    val iconMix = if (iconsMatch) 0f else chatSpacePhase(0.32f, 0.68f, towardSpace)
    return base.copy(
        capsuleWidthProgress = widthProgress,
        heightBreathRatio = 0.20f * swell,
        trailingStretchRatio = if (returning) 0.26f * overshoot else 0.05f * swell,
        sourceIconAlpha = (1f - iconMix) * (1f - 0.20f * blur),
        destinationIconAlpha = iconMix,
        iconBlurRadiusDp = 6.5f * blur,
        sourceLabelAlpha = label,
        sourceLabelSlideFraction = 0.36f * (1f - label),
        sourceLabelScale = (0.92f + 0.08f * label) * base.landingScale,
        labelBlurRadiusDp = 7.5f * blur,
    )
}
