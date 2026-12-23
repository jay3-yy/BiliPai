package com.android.purebilibili.navigation3

import com.android.purebilibili.core.ui.liquidglass.primitives.glassVerticalCornerSpan
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.unit.IntSize
import com.android.purebilibili.core.ui.effect.LiquidLensEdgePull
import com.android.purebilibili.core.ui.transition.CardMotionTiming
import kotlin.math.abs
import top.yukonga.miuix.kmp.nav.transition.NavGesture
import top.yukonga.miuix.kmp.nav.transition.NavMotion
import top.yukonga.miuix.kmp.nav.transition.NavSettlePhase
import top.yukonga.miuix.kmp.nav.transition.NavSettleSpec
import top.yukonga.miuix.kmp.nav.transition.NavSwipeEdge

internal val ChatSpaceOpenCurve = CubicBezierEasing(0.30f, 0.06f, 0.22f, 1f)
// 自动返回起步即有速度，松手路径仍由导航驱动匹配实际速度。
internal val ChatSpaceButtonCloseCurve = CubicBezierEasing(0.24f, 0.22f, 0.26f, 1f)
internal val ChatSpaceCloseCurve = CubicBezierEasing(0.28f, 0.08f, 0.24f, 1f)
internal const val ChatSpaceOpenMillis = 360
internal const val ChatSpaceCloseMillis = 300
private const val CHAT_SPACE_PREVIEW_FRACTION = 0.36f
private const val CHAT_SPACE_CAPSULE_PAD_RATIO = 0.22f

internal fun chatSpaceMotion(
    closing: Boolean,
    cardTiming: CardMotionTiming? = null,
    glass: Boolean = false,
): NavMotion {
    val motion = if (cardTiming != null && !cardTiming.config.isDefaultStandard) {
        sharedCardMotion(cardTiming, closing)
    } else NavMotion(
        programmatic = if (closing) NavSettleSpec.Tween(ChatSpaceCloseMillis, ChatSpaceButtonCloseCurve)
            else NavSettleSpec.Tween(ChatSpaceOpenMillis, ChatSpaceOpenCurve),
        commit = NavSettleSpec.Tween(260, ChatSpaceCloseCurve, matchReleaseVelocity = true),
        cancel = NavSettleSpec.Spring(stiffness = 720f, visibilityThreshold = 0.0005f),
    )
    if (!glass) return motion
    // 手指仍在屏幕上时保留资料内容，松手后再越过玻璃交接点。手势判定仍使用完整行程。
    return NavMotion(
        programmatic = motion.programmatic,
        commit = motion.commit,
        cancel = motion.cancel,
        previewFraction = CHAT_SPACE_PREVIEW_FRACTION,
    )
}

internal fun chatSpacePhase(start: Float, end: Float, progress: Float): Float {
    val t = ((progress - start) / (end - start)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

/** 横向跟随实际拖距，靠近上限时逐渐增加阻力。无触点的平台沿手势起始边估算。 */
private fun chatSpaceDragDistance(anchor: Float, delta: Float, limit: Float): Float {
    val remaining = if (delta >= 0f) limit - anchor else limit + anchor
    return if (remaining > 0f) anchor + delta / (1f + abs(delta) / remaining) else anchor
}

/** 每个空间条目只保留最近一次绘制的位移。松手后以实际导航深度为起点，避免预览比例造成跳变。 */
internal class ChatSpaceReturnDrag {
    private var last = Offset.Zero
    private var anchor = Offset.Zero
    private var releaseOpen = 1f
    private var settling = false
    private var grabY: Float? = null
    private var contactFraction: Float? = null
    private var previousTouch: NavGesture? = null
    private var releasedStrain = 0f
    var edgeStrain: Float = 0f
        private set
    var contactY: Float? = null
        private set

    fun reset() {
        last = Offset.Zero
        anchor = Offset.Zero
        releaseOpen = 1f
        settling = false
        grabY = null
        contactFraction = null
        previousTouch = null
        releasedStrain = 0f
        edgeStrain = 0f
        contactY = null
    }

    // 只在输入变化时采样，按真实时间差平滑，不随屏幕刷新率改变响应速度。
    private fun trackStrain(touch: NavGesture, density: Float) {
        val old = previousTouch
        previousTouch = touch
        if (old == null) return
        val dt = touch.eventTimeMillis - old.eventTimeMillis
        if (dt <= 0L || old.eventTimeMillis == 0L) return
        val dx = touch.touchX - old.touchX
        val dy = touch.touchY - old.touchY
        val vx = if (dx.isFinite()) dx * 1000f / dt else touch.velocityX
        val vy = if (dy.isFinite()) dy * 1000f / dt else touch.velocityY
        val speed = maxOf(abs(vx), abs(vy) * 0.55f) / density
        val target = 0.26f * chatSpacePhase(100f, 1500f, speed)
        edgeStrain += (target - edgeStrain) * (1f - kotlin.math.exp(-dt.toFloat() / 32f))
    }

    // 余波与导航收束共用进度。快甩先拉长，再短暂回缩；取消时只消除手指留下的形变。
    private fun settleStrain(travel: Float, speed: Float): Float {
        val held = releasedStrain * (1f - chatSpacePhase(0f, 0.62f, travel))
        if (speed <= 0f) return held
        val fling = chatSpacePhase(0.4f, 3.5f, speed / CHAT_SPACE_PREVIEW_FRACTION)
        val peak = chatSpacePhase(0f, 0.17f, travel) * (1f - chatSpacePhase(0.17f, 0.44f, travel))
        val recovery = chatSpacePhase(0.32f, 0.54f, travel) * (1f - chatSpacePhase(0.54f, 0.88f, travel))
        return (held + fling * (0.25f * peak - 0.15f * recovery)).coerceIn(-0.15f, 0.38f)
    }

    /** 按住时对齐指尖，松手后保留在玻璃上的相对高度，重新按下时从当前屏幕位置交接。 */
    fun localContactY(shell: Rect, height: Float, scale: Float): Float? {
        val touch = contactY ?: return null
        val fraction = contactFraction
        val pivot = height * 0.32f
        if (settling && fraction != null) {
            val local = shell.top + shell.height * fraction
            contactY = pivot + (local - pivot) * scale + last.y
            return local
        }
        val local = pivot + (touch - last.y - pivot) / scale
        contactFraction = if (shell.height > 0f) (local - shell.top) / shell.height else null
        return local
    }

    fun sample(
        gesture: NavGesture?,
        phase: NavSettlePhase?,
        open: Float,
        width: Float,
        height: Float,
        density: Float,
        rtl: Boolean,
        buttonReturn: Boolean,
        releaseVelocity: Float = 0f,
    ): Offset {
        val maxX = minOf(width * 0.28f, 120f * density)
        val maxY = minOf(height * 0.10f, 72f * density)
        if (phase == NavSettlePhase.Commit || phase == NavSettlePhase.Cancel) {
            if (!settling) {
                anchor = last
                releasedStrain = edgeStrain
                previousTouch = null
                settling = true
            }
            val committing = phase == NavSettlePhase.Commit
            val travel = when {
                releaseOpen >= 1f -> 1f
                !committing -> (open - releaseOpen) / (1f - releaseOpen)
                releaseOpen <= 0.28f -> 1f
                else -> (releaseOpen - open) / (releaseOpen - 0.28f)
            }.coerceIn(0f, 1f)
            val speed = if (committing && releaseVelocity.isFinite()) releaseVelocity.coerceIn(0f, 3f) else 0f
            edgeStrain = settleStrain(travel, speed)
            val weight = 1f - chatSpacePhase(0f, 1f, travel)
            val coast = speed * travel * (1f - travel) * (1f - travel)
            last = if (weight == 0f) Offset.Zero else Offset(
                (anchor.x * (weight + coast)).coerceIn(-maxX, maxX),
                (anchor.y * (weight + coast)).coerceIn(-maxY, maxY),
            )
        } else if (gesture != null) {
            if (settling) {
                anchor = last
                grabY = contactY
            }
            settling = false
            releaseOpen = open
            trackStrain(gesture, density)
            val dx = gesture.touchX - gesture.initialTouchX
            val dy = gesture.touchY - gesture.initialTouchY
            val horizontal = if (dx.isFinite()) dx else when (gesture.swipeEdge) {
                NavSwipeEdge.Left -> width * gesture.progress
                NavSwipeEdge.Right -> -width * gesture.progress
                NavSwipeEdge.None -> 0f
            }
            // 重新抓住回弹中的页面时，随新拖距将弧心移交给新触点。松手阶段保留最后的触点。
            val previous = grabY
            val y = gesture.touchY
            contactY = when {
                !y.isFinite() || gesture.swipeEdge == NavSwipeEdge.None -> null
                previous == null -> y
                else -> {
                    val travel = maxOf(abs(horizontal), if (dy.isFinite()) abs(dy) else 0f)
                    val mix = chatSpacePhase(0f, 48f * density, travel)
                    if (mix >= 1f) grabY = null
                    previous + (y - previous) * mix
                }
            }
            val drag = Offset(
                chatSpaceDragDistance(anchor.x, horizontal, maxX),
                chatSpaceDragDistance(anchor.y, if (dy.isFinite()) dy * 0.55f else 0f, maxY),
            )
            last = drag * chatSpacePhase(0.28f, 0.60f, open)
        } else {
            // 手指离开到导航接管之间仍保持最后的姿态，不能短暂切为按钮返回。
            if (phase == null && releaseOpen < 1f && open == releaseOpen) return last
            reset()
            if (!buttonReturn) return Offset.Zero
            val drift = chatSpacePhase(0.30f, 0.73f, open) * (1f - chatSpacePhase(0.73f, 1f, open))
            last = Offset(maxX * (if (rtl) -0.42f else 0.42f), maxY * 0.30f) * drift
        }
        return last
    }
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

internal fun chatSpaceShell(avatar: Rect, host: IntSize, rtl: Boolean, open: Float, glass: Boolean = false): Rect {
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
    if (glass) {
        // 顶边留在顶栏附近，底边先向内容区展开。宽度略领先高度，接近全屏时一起减速。
        val down = chatSpacePhase(0f, 1f, p)
        val across = down + 0.22f * 4f * p * (1f - p) * (1f - p)
        val top = chatSpacePhase(0.16f, 0.94f, p)
        return Rect(
            start.left * (1f - across),
            start.top * (1f - top),
            start.right + (width - start.right) * across,
            start.bottom + (height - start.bottom) * down,
        )
    }
    val horizontal = chatSpaceShellHorizontalProgress(p)
    val vertical = chatSpaceShellVerticalProgress(p)
    val wide = lerp(start, full, horizontal)
    return Rect(wide.left, wide.top, wide.right, start.bottom + (full.bottom - start.bottom) * vertical)
}

internal fun isChatSpaceIdentityTargetVisible(
    measuredTarget: Rect?,
    hostSize: IntSize,
    minVisibleTopPx: Float = 0f,
): Boolean = measuredTarget != null &&
    measuredTarget.width > 0f &&
    measuredTarget.height > 0f &&
    measuredTarget.left >= 0f && measuredTarget.right <= hostSize.width.toFloat() &&
    measuredTarget.top >= minVisibleTopPx &&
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
    minVisibleTopPx: Float = 0f,
): Rect? {
    if (isChatSpaceIdentityTargetVisible(measuredTarget, hostSize, minVisibleTopPx)) return measuredTarget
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

internal fun chatSpaceContentAlpha(open: Float, glass: Boolean = false): Float =
    if (glass) chatSpacePhase(0.40f, 0.80f, open) else chatSpacePhase(0.14f, 0.76f, open)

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
 * 玻璃头像的水平位置、下沉和放大分别插值，纵向约束在 [chatSpaceShell] 内，
 * 避免胶囊已收拢至顶栏高度时头像与标题仍悬垂在胶囊下方遮挡聊天内容。
 */
internal fun chatSpaceIdentityFrame(
    start: Rect,
    end: Rect,
    shell: Rect,
    open: Float,
    avatar: Boolean,
    glass: Boolean = false,
    landing: Boolean = false,
): Rect {
    val p = open.coerceIn(0f, 1f)
    // 交叉淡入开始时两份头像和文字必须已经重合，收回时沿同一路径反向移动。
    val travel = (p / CHAT_SPACE_HANDOFF_START).coerceIn(0f, 1f)
    // 小窗内壳边可能比目标先碰到头像。交接前逐渐解除位置约束，越界部分仍由外层裁切。
    val release = if (glass) chatSpacePhase(0.60f, CHAT_SPACE_HANDOFF_START, p) else 0f
    val vertical = if (glass) {
        chatSpacePhase(if (avatar) 0.04f else 0.09f, 1f, travel)
    } else chatSpaceShellVerticalProgress(travel)
    val scale = if (glass && avatar) chatSpacePhase(0f, 1f, travel) else vertical
    val width = start.width + (end.width - start.width) * scale
    val height = start.height + (end.height - start.height) * scale
    val left = if (glass && avatar) {
        // 按圆心移动，避免放大时把头像推离轨迹。归位只在来源边距内轻微越过起点。
        val dx = end.center.x - start.center.x
        val across = chatSpacePhase(if (landing) 0.12f else 0f, 0.86f, travel)
        val rebound = if (landing) {
            chatSpacePhase(0.045f, 0.12f, p) * (1f - chatSpacePhase(0.12f, 0.26f, p))
        } else 0f
        val limit = start.width * 0.18f
        val center = start.center.x + dx * across - (dx * 0.14f).coerceIn(-limit, limit) * rebound
        val rawLeft = center - width / 2f
        val bounded = rawLeft.coerceIn(shell.left, (shell.right - width).coerceAtLeast(shell.left))
        bounded + (rawLeft - bounded) * release
    } else {
        val horizontal = if (avatar) travel else travel * (0.86f + 0.14f * travel)
        start.left + (end.left - start.left) * horizontal
    }
    val rawTop = start.top + (end.top - start.top) * vertical
    val minTop = shell.top
    val maxTop = (shell.bottom - height).coerceAtLeast(minTop)
    val boundedTop = rawTop.coerceIn(minTop, maxTop)
    val top = boundedTop + (rawTop - boundedTop) * release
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
    glass: Boolean = false,
    returning: Boolean = false,
): Float {
    val startHeight = source.height * (1f + CHAT_SPACE_CAPSULE_PAD_RATIO * 2f)
    val startRadius = startHeight * 0.5f
    if (glass) {
        val swollen = startRadius * (1f + 1.2f * chatSpacePhase(0f, 0.42f, open))
        val flatten = chatSpacePhase(if (returning) 0.72f else 0.48f, 1f, open)
        return swollen + (targetCornerRadiusPx - swollen) * flatten
    }
    val settle = chatSpacePhase(0.55f, 1f, open)
    return startRadius + (targetCornerRadiusPx - startRadius) * settle
}

internal const val CHAT_SPACE_GLASS_OPAQUE = 0.56f

internal fun chatSpaceBlurFraction(open: Float): Float =
    (0.32f + 0.68f * chatSpacePhase(0f, 0.38f, open)) * (1f - chatSpacePhase(0.40f, CHAT_SPACE_GLASS_OPAQUE, open))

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
    val settle = chatSpacePhase(0.40f, CHAT_SPACE_GLASS_OPAQUE, open)
    return enter * (base + (1f - base) * settle)
}

internal fun chatSpaceScrimFraction(open: Float): Float {
    return 0.18f * chatSpacePhase(0f, 0.85f, open)
}

/** 私信顶栏沿当前导航进度变形，拖回、取消和落位共用同一只按钮，与录屏液态水滴曲线完全一致。 */
internal fun chatSpaceBackMorph(
    open: Float,
    returning: Boolean,
    glass: Boolean,
    lowBlurBudget: Boolean,
    iconsMatch: Boolean,
    hasLabel: Boolean,
): NavBackButtonMorphFrame = resolveNavBackButtonMorphFrame(
    open = open.coerceIn(0f, 1f),
    returning = returning,
    glass = glass,
    lowBlurBudget = lowBlurBudget,
    reducedMotion = false,
    hasSourceBack = true,
    hasDestinationBack = true,
    iconsMatch = iconsMatch,
    hasSourceLabel = hasLabel,
)

internal data class ChatSpaceGlassOutline(
    val bounds: Rect,
    val radius: Float,
    val rim: Float,
    val tension: Float,
    val innerBounds: Rect,
    val pull: LiquidLensEdgePull? = null,
) {
    val innerRadius: Float get() = (radius - rim).coerceAtLeast(0f)
}

/** 位移已经由外层画布执行。这里只改变轮廓，拖动反方向的边缘滞后，垂直于拖动的两边略微收紧。 */
internal fun chatSpaceGlassOutline(
    shell: Rect,
    radius: Float,
    shift: Offset,
    host: IntSize,
    density: Float,
    open: Float,
    contactY: Float? = null,
    edgeStrain: Float = 0f,
): ChatSpaceGlassOutline {
    val weight = chatSpacePhase(0.30f, 0.62f, open) * (1f - chatSpacePhase(0.92f, 1f, open))
    val stretch = 1f + edgeStrain
    val dx = shift.x * weight * stretch
    val dy = shift.y * weight * stretch
    val stretchX = minOf(abs(dx) * 0.30f, shell.width * 0.06f, 20f * density)
    val stretchY = minOf(abs(dy) * 0.32f, shell.height * 0.05f, 16f * density)
    val squeezeX = minOf(stretchY * 0.35f, shell.width * 0.025f)
    val squeezeY = minOf(stretchX * 0.32f, shell.height * 0.025f)
    val bounds = Rect(
        left = (shell.left + squeezeX - if (dx > 0f) stretchX else 0f).coerceAtLeast(0f),
        top = (shell.top + squeezeY - if (dy > 0f) stretchY else 0f).coerceAtLeast(0f),
        right = (shell.right - squeezeX + if (dx < 0f) stretchX else 0f).coerceAtMost(host.width.toFloat()),
        bottom = (shell.bottom - squeezeY + if (dy < 0f) stretchY else 0f).coerceAtMost(host.height.toFloat()),
    )
    val tension = ((stretchX + stretchY) / (18f * density)).coerceIn(0f, 1f)
    val rim = minOf(4.5f * density * tension, bounds.minDimension * 0.04f)
    val rounded = (radius + tension * 9f * density).coerceAtMost(bounds.minDimension * 0.5f)
    // 内轮廓略向手指移动，后沿的透光带变宽，前沿仍保留至少一半厚度。
    val bias = Offset(
        (dx * 0.045f).coerceIn(-rim * 0.5f, rim * 0.5f),
        (dy * 0.055f).coerceIn(-rim * 0.5f, rim * 0.5f),
    )
    val inner = if (rim > 0f) bounds.deflate(rim).translate(bias) else bounds
    val pull = if (contactY == null) null else chatSpaceEdgePull(
        bounds, inner, rounded, rim, contactY, dx, density, stretch,
    )
    return ChatSpaceGlassOutline(bounds, rounded, rim, tension, inner, pull)
}

/** 内外弧使用同一段直边，接近圆角时缩短弧长并减弱牵引，避免弧线折入圆角。 */
private fun chatSpaceEdgePull(
    bounds: Rect,
    inner: Rect,
    radius: Float,
    rim: Float,
    y: Float,
    dx: Float,
    density: Float,
    stretch: Float,
): LiquidLensEdgePull? {
    val outerSpan = glassVerticalCornerSpan(bounds, radius)
    val innerSpan = glassVerticalCornerSpan(inner, radius - rim)
    val top = maxOf(bounds.top + outerSpan, inner.top + innerSpan)
    val bottom = minOf(bounds.bottom - outerSpan, inner.bottom - innerSpan)
    val room = minOf(y - top, bottom - y)
    if (room <= 0f || dx == 0f) return null
    val reach = minOf(abs(dx) / (64f * density), 1f)
    val span = minOf(room, (68f + 40f * reach * stretch) * density)
    val depth = minOf(12f * density * reach * stretch, span * 0.17f, inner.width * 0.04f) *
        chatSpacePhase(0f, 48f * density, room)
    if (depth < 0.1f) return null
    return LiquidLensEdgePull(y, span, if (dx > 0f) depth else -depth)
}

internal fun chatSpaceReturnScale(open: Float): Float {
    val lift = chatSpacePhase(0.30f, 0.65f, open) * (1f - chatSpacePhase(0.65f, 1f, open))
    val compression = chatSpacePhase(0.045f, 0.11f, open) * (1f - chatSpacePhase(0.11f, 0.22f, open))
    return 1f - 0.055f * lift - 0.028f * compression
}
