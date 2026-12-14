package com.android.purebilibili.navigation3

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.zIndex
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.structuralEqualityPolicy
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.core.store.AccountSessionIdentity
import com.android.purebilibili.core.store.TokenManager
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.blur.ChromeBackdropSource
import com.android.purebilibili.core.ui.blur.LocalAppLowBlurBudgetForced
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import com.android.purebilibili.core.ui.LocalSystemReduceMotion
import com.android.purebilibili.core.ui.isAppInDarkTheme
import com.android.purebilibili.core.ui.rememberAppBackIcon
import com.android.purebilibili.feature.home.components.LocalLiquidGlassRenderConfig
import com.android.purebilibili.feature.home.components.resolveBiliPaiBottomBarContainerColor
import com.android.purebilibili.core.ui.liquidglass.policy.GlassQualityTier
import com.android.purebilibili.core.ui.liquidglass.policy.LocalGlassQualityTier
import com.android.purebilibili.core.ui.transition.CardMotionTiming
import com.android.purebilibili.core.ui.transition.NavBackButtonLabelSpec
import com.android.purebilibili.core.ui.transition.cardMotionInnerScale
import com.android.purebilibili.feature.settings.LocalSettingsContainerOwner
import com.android.purebilibili.feature.settings.SettingsSharedContainerOrigin
import com.android.purebilibili.feature.settings.SettingsSharedContainerSources
import com.android.purebilibili.feature.space.resolveSpaceBannerMetrics
import top.yukonga.miuix.kmp.blur.blur
import top.yukonga.miuix.kmp.blur.drawBackdrop
import top.yukonga.miuix.kmp.nav.core.LocalNavEntryTransition
import top.yukonga.miuix.kmp.nav.core.LocalNavTransitionScope
import top.yukonga.miuix.kmp.nav.transition.NavRole
import top.yukonga.miuix.kmp.nav.transition.NavTransition
import top.yukonga.miuix.kmp.nav.transition.NavTransitionScope

/** 仅在私信与当前空间页之间的展开/返回/手势阶段激活飞行壳与叠层；被更深子页覆盖时不重新挂载。 */
internal fun isChatSpaceTransitionActive(
    relativeDepth: Float,
    isRunning: Boolean,
    isRemoving: Boolean,
    gestureActive: Boolean,
    isCovered: Boolean = false,
): Boolean {
    if ((relativeDepth > 0f || isCovered) && !isRemoving) return false
    // 手势松手和导航接管之间即使暂时没有时钟，仍需保留尚未落位的图层。
    return isRunning || isRemoving || gestureActive || (relativeDepth > -1f && relativeDepth < 0f)
}

private fun NavTransitionScope.isChatSpaceActive(): Boolean = isChatSpaceTransitionActive(
    relativeDepth = relativeDepth,
    isRunning = isRunning,
    isRemoving = isRemoving,
    gestureActive = gesture != null,
    isCovered = role == NavRole.Covered,
)

@Composable
private fun rememberChatSpaceTransitionActive(scope: NavTransitionScope): State<Boolean> =
    remember(scope) {
        derivedStateOf(structuralEqualityPolicy()) { scope.isChatSpaceActive() }
    }

internal class ChatSpaceBackBoundsRef {
    var rectInRoot: Rect? by mutableStateOf(null)
    var avatarPainter: Painter? by mutableStateOf(null)
    var hidePredicate: (() -> Boolean)? by mutableStateOf(null)
    var hideAvatarPredicate: (() -> Boolean)? by mutableStateOf(null)
}

internal class ChatSpaceSource(
    val mid: Long,
    val account: AccountSessionIdentity,
    name: String,
    face: String,
    glass: Boolean,
    backdrop: ChromeBackdropSource?,
    contentSource: ChromeBackdropSource?,
    combinedBackdrop: top.yukonga.miuix.kmp.blur.Backdrop?,
    backBoundsRef: ChatSpaceBackBoundsRef? = null,
    chatBackIsClose: Boolean = false,
    chatBackLabel: NavBackButtonLabelSpec? = null,
) {
    var name by mutableStateOf(name)
    var face by mutableStateOf(face)
    var glass by mutableStateOf(glass)
    var backdrop by mutableStateOf(backdrop)
    var contentSource by mutableStateOf(contentSource)
    var combinedBackdrop by mutableStateOf(combinedBackdrop)
    var backBoundsRef by mutableStateOf(backBoundsRef)
    var chatBackIsClose by mutableStateOf(chatBackIsClose)
    var chatBackLabel by mutableStateOf(chatBackLabel)

    // 复用私信页可回收的绘制资源，不再为转场单独持有解码位图。
    val avatarPainter: Painter?
        get() = backBoundsRef?.avatarPainter?.takeUnless {
            it is com.android.purebilibili.core.ui.components.ReleasablePageImage && it.image == null
        }

    internal fun update(
        name: String,
        face: String,
        glass: Boolean,
        backdrop: ChromeBackdropSource?,
        contentSource: ChromeBackdropSource?,
        combinedBackdrop: top.yukonga.miuix.kmp.blur.Backdrop?,
        backBoundsRef: ChatSpaceBackBoundsRef?,
        chatBackIsClose: Boolean,
        chatBackLabel: NavBackButtonLabelSpec?,
    ) {
        this.name = name
        this.face = face
        this.glass = glass
        this.backdrop = backdrop
        this.contentSource = contentSource
        this.combinedBackdrop = combinedBackdrop
        this.backBoundsRef = backBoundsRef
        this.chatBackIsClose = chatBackIsClose
        this.chatBackLabel = chatBackLabel
    }
}

internal fun Modifier.chatSpaceBackButtonSource(ref: ChatSpaceBackBoundsRef): Modifier =
    onGloballyPositioned { coords ->
        ref.rectInRoot = if (coords.isAttached && coords.size.width > 0 && coords.size.height > 0) {
            val pos = coords.positionInRoot()
            Rect(pos.x, pos.y, pos.x + coords.size.width, pos.y + coords.size.height)
        } else {
            null
        }
    }.graphicsLayer {
        alpha = if (ref.hidePredicate?.invoke() == true) 0f else 1f
    }

internal fun Modifier.chatSpaceAvatarSourceVisibility(ref: ChatSpaceBackBoundsRef): Modifier =
    graphicsLayer {
        alpha = if (ref.hideAvatarPredicate?.invoke() == true) 0f else 1f
    }

internal val LocalChatSpaceSources =
    staticCompositionLocalOf<SettingsSharedContainerSources?> { null }

@Composable
internal fun rememberChatSpaceSource(
    mid: Long,
    account: AccountSessionIdentity,
    name: String,
    face: String,
    glass: Boolean,
    backdrop: ChromeBackdropSource?,
    contentSource: ChromeBackdropSource?,
    combinedBackdrop: top.yukonga.miuix.kmp.blur.Backdrop?,
    backBoundsRef: ChatSpaceBackBoundsRef? = null,
    chatBackIsClose: Boolean = false,
    chatBackLabel: NavBackButtonLabelSpec? = null,
): NavigationSharedContainerSource? {
    val sources = LocalChatSpaceSources.current ?: return null
    val owner = LocalSettingsContainerOwner.current ?: return null
    val color = AppSurfaceTokens.groupedListContainer()
    // 仅以会话主体 (mid, account) 稳定锚点身份，未读数/资料刷新走原地同步而不触发 dispose 注销在途转场。
    val peer = remember(sources, owner, mid, account) {
        ChatSpaceSource(
            mid = mid,
            account = account,
            name = name,
            face = face,
            glass = glass,
            backdrop = backdrop,
            contentSource = contentSource,
            combinedBackdrop = combinedBackdrop,
            backBoundsRef = backBoundsRef,
            chatBackIsClose = chatBackIsClose,
            chatBackLabel = chatBackLabel,
        )
    }
    val source = remember(sources, owner, peer) {
        NavigationSharedContainerSource(
            sources,
            SettingsSharedContainerOrigin(owner, color, sourceIdentity = peer),
        )
    }
    SideEffect {
        source.origin.color = color
        peer.update(
            name = name,
            face = face,
            glass = glass,
            backdrop = backdrop,
            contentSource = contentSource,
            combinedBackdrop = combinedBackdrop,
            backBoundsRef = backBoundsRef,
            chatBackIsClose = chatBackIsClose,
            chatBackLabel = chatBackLabel,
        )
    }
    DisposableEffect(source) {
        onDispose {
            if (source.origin.coordinates === source.ownedCoordinates) {
                source.origin.coordinates = null
                source.origin.available = false
            }
            source.ownedCoordinates = null
            sources.sources.entries
                .filter { it.value === source.origin }
                .map { it.key }
                .forEach(sources.sources::remove)
        }
    }
    return source
}

internal class ChatSpaceTransition(
    val peer: ChatSpaceSource,
    val origin: SettingsSharedContainerOrigin,
    val sources: SettingsSharedContainerSources,
    val cardTiming: CardMotionTiming? = null,
    private val returning: () -> Boolean,
) : NavTransition {
    private val entering = chatSpaceMotion(closing = false, cardTiming = cardTiming)
    private val leaving = chatSpaceMotion(closing = true, cardTiming = cardTiming)
    override val motion get() = if (returning()) leaving else entering
    override val handlesOwnClipping = true
    override val preparesEnterFrame = true
    override fun Modifier.transformEntry(scope: NavTransitionScope) = this
    override fun scrimFraction(scope: NavTransitionScope): Float {
        if (source() == null) return 0f
        // scrimFraction 接收被覆盖层（Chat）的 scope，relativeDepth ∈ [0, 1]（0 露出、1 完全覆盖）。
        return chatSpaceScrimFraction(scope.relativeDepth.coerceIn(0f, 1f))
    }

    val avatarAnchor = ChatSpaceIdentityAnchor()
    val titleAnchor = ChatSpaceIdentityAnchor()
    val avatar get() = avatarAnchor.visibleBounds()
    val title get() = titleAnchor.visibleBounds()
    var backButton by mutableStateOf<Rect?>(null)
    val isReturning: Boolean get() = returning()
    var hasOpened: Boolean = false
        private set

    /** 返回顶栏下沿像素，避免头像滚入顶栏遮挡区后返回仍凭空飞出。 */
    fun minVisibleIdentityTopPx(): Float =
        backButton?.bottom?.let { (it - 4f).coerceAtLeast(0f) } ?: 0f

    fun currentContentInnerScale(scope: NavTransitionScope): Float =
        cardTiming?.let { cardMotionInnerScale(it.config, scope.chatSpaceOpen()) } ?: 1f

    fun source(): Rect? = origin.capturedRectInHost?.takeIf {
        origin.capturedHostSize == sources.hostSize && peer.account == TokenManager.accountIdentity.value
    }

    fun chatBackRect(): Rect? {
        val raw = peer.backBoundsRef?.rectInRoot ?: return null
        val hostOrigin = sources.hostOrigin
        val translated = Rect(
            left = raw.left - hostOrigin.x,
            top = raw.top - hostOrigin.y,
            right = raw.right - hostOrigin.x,
            bottom = raw.bottom - hostOrigin.y,
        )
        return translated.takeIf { it.width > 0f && it.height > 0f }
    }

    // 唯一的动态裁切边界。底板、空间正文和飞行身份都在它内部，返回按钮在外部。
    fun container(scope: NavTransitionScope): Modifier = Modifier.drawWithCache {
        val path = Path()
        val handoffPaint = Paint()
        onDrawWithContent {
            val p = scope.chatSpaceOpen()
            if (p >= 1f && !scope.isRemoving) hasOpened = true
            val shellOpacity = chatSpaceShellOpacity(p)
            if (shellOpacity <= 0f) return@onDrawWithContent
            val source = source()
            if (p >= 1f || source == null) {
                drawContent()
                return@onDrawWithContent
            }
            val bounds = chatSpaceShell(source, sources.hostSize, layoutDirection == LayoutDirection.Rtl, p)
            val radius = CornerRadius(chatSpaceCornerRadius(source, p))
            path.reset()
            path.addRoundRect(RoundRect(bounds, radius))
            clipPath(path) {
                if (shellOpacity < 1f) {
                    // 只在顶栏交接的几帧合成小胶囊。即使底层玻璃采样完全不透明，也随头像一起退场。
                    handoffPaint.alpha = shellOpacity
                    val canvas = drawContext.canvas
                    canvas.saveLayer(bounds, handoffPaint)
                    try {
                        this@onDrawWithContent.drawContent()
                    } finally {
                        canvas.restore()
                    }
                } else {
                    this@onDrawWithContent.drawContent()
                }
            }
        }
    }

    @Composable
    fun Background(scope: NavTransitionScope, surface: Color) {
        val active by rememberChatSpaceTransitionActive(scope)
        if (!active || source() == null) return
        val glassSource = peer.backdrop
        val qualityTier = LocalGlassQualityTier.current
        val backdrop = if (peer.glass && glassSource?.isReady == true &&
            !LocalAppLowBlurBudgetForced.current.value && qualityTier.value.allowsRealtimeBackdrop
        ) {
            val account by TokenManager.accountIdentity.collectAsStateWithLifecycle()
            when {
                account != peer.account || source() == null -> null
                peer.contentSource?.isReady == true -> peer.combinedBackdrop ?: glassSource.backdrop
                else -> glassSource.backdrop
            }
        } else null
        // 玻璃只采样私信背景。固定矩形不缓存任何一帧的胶囊轮廓，也不录制空间正文。
        val material = if (backdrop == null) Modifier else {
            Modifier.drawBackdrop(
                backdrop = backdrop,
                shape = { RectangleShape },
                effects = {
                    val tier = qualityTier.value
                    val p = scope.chatSpaceOpen()
                    if (tier.allowsRealtimeBackdrop && p > 0f && p < 1f) {
                        val baseRadius = when (tier) {
                            GlassQualityTier.T3_FULL -> 18.dp.toPx()
                            GlassQualityTier.T2_FAST -> 16.dp.toPx()
                            GlassQualityTier.T1_LIGHT -> 12.dp.toPx()
                            GlassQualityTier.T0_SAFE -> 0f
                        }
                        val radius = baseRadius * chatSpaceBlurFraction(p)
                        if (radius > 0.5f) blur(radius)
                    }
                },
            )
        }
        // 头部已滚走时没有飞行头像接管，让私信顶栏在收口前自然露出。
        // 在 graphicsLayer 内延迟读取 avatar，避免锚点微调触发整块背景与 drawBackdrop 重组。
        val revealSource = Modifier.graphicsLayer {
            alpha = if (avatar == null && (isReturning || scope.isRemoving || scope.gesture != null)) {
                chatSpacePhase(0f, 0.35f, scope.chatSpaceOpen())
            } else 1f
        }
        Box(
            Modifier.fillMaxSize().then(revealSource).then(material).drawBehind {
                val p = scope.chatSpaceOpen()
                val opacity = chatSpaceSurfaceAlpha(peer.glass, p, realtimeBackdropActive = backdrop != null)
                if (opacity > 0f) drawRect(surface, alpha = opacity)
            },
        )
    }

    fun content(scope: NavTransitionScope): Modifier = Modifier.graphicsLayer {
        val p = scope.chatSpaceOpen()
        alpha = chatSpaceContentAlpha(p)
        val innerScale = cardTiming?.let { cardMotionInnerScale(it.config, p) } ?: 1f
        scaleX = innerScale
        scaleY = innerScale
    }
}

private fun NavTransitionScope.chatSpaceOpen() = (1f + relativeDepth).coerceIn(0f, 1f)

/** 骨架与正文可能占用相同矩形，旧节点卸载只能清除自己登记的落点。 */
internal class ChatSpaceIdentityAnchor {
    private var owner: Any? = null
    private var visibilityCheck: () -> Boolean = { true }
    var bounds by mutableStateOf<Rect?>(null)
        private set

    fun visibleBounds(): Rect? = bounds?.takeIf { visibilityCheck() }

    fun place(token: Any, rect: Rect, isVisible: () -> Boolean = { true }) {
        owner = token
        visibilityCheck = isVisible
        bounds = rect
    }

    fun remove(token: Any) {
        if (owner !== token) return
        owner = null
        visibilityCheck = { true }
        bounds = null
    }
}

internal fun unscalePointInHost(
    point: androidx.compose.ui.geometry.Offset,
    sizeWidth: Float,
    sizeHeight: Float,
    hostSize: androidx.compose.ui.unit.IntSize,
    innerScale: Float,
): Rect {
    if (!innerScale.isFinite() || innerScale <= 1.001f || hostSize.width <= 1 || hostSize.height <= 1) {
        return Rect(point.x, point.y, point.x + sizeWidth, point.y + sizeHeight)
    }
    val hostCenterX = hostSize.width * 0.5f
    val hostCenterY = hostSize.height * 0.5f
    val scaledCenterX = point.x + sizeWidth * innerScale * 0.5f
    val scaledCenterY = point.y + sizeHeight * innerScale * 0.5f
    val restingCenterX = (scaledCenterX - hostCenterX) / innerScale + hostCenterX
    val restingCenterY = (scaledCenterY - hostCenterY) / innerScale + hostCenterY
    return Rect(
        left = restingCenterX - sizeWidth * 0.5f,
        top = restingCenterY - sizeHeight * 0.5f,
        right = restingCenterX + sizeWidth * 0.5f,
        bottom = restingCenterY + sizeHeight * 0.5f,
    )
}

@Composable
internal fun Modifier.spaceIdentityAnchor(
    mid: Long,
    avatar: Boolean,
    visibleProvider: () -> Boolean = { true },
): Modifier {
    val motion = LocalNavEntryTransition.current as? ChatSpaceTransition ?: return this
    if (motion.peer.mid != mid) return this
    val scope = LocalNavTransitionScope.current
    val anchor = if (avatar) motion.avatarAnchor else motion.titleAnchor
    val token = remember(anchor) { Any() }
    DisposableEffect(anchor, token) {
        onDispose { anchor.remove(token) }
    }
    return this
        .onGloballyPositioned {
            if (!it.isAttached || it.size.width <= 0 || it.size.height <= 0) {
                anchor.remove(token)
                return@onGloballyPositioned
            }
            val point = it.positionInRoot() - motion.sources.hostOrigin
            val bounds = unscalePointInHost(
                point = point,
                sizeWidth = it.size.width.toFloat(),
                sizeHeight = it.size.height.toFloat(),
                hostSize = motion.sources.hostSize,
                innerScale = motion.currentContentInnerScale(scope),
            )
            if (isChatSpaceIdentityTargetVisible(bounds, motion.sources.hostSize, motion.minVisibleIdentityTopPx())) {
                anchor.place(token, bounds, visibleProvider)
            } else {
                anchor.remove(token)
            }
        }
        .graphicsLayer {
            val transitionActive = scope.isChatSpaceActive()
            val p = scope.chatSpaceOpen()
            if (!transitionActive || p <= 0f || p >= 1f || motion.source() == null) {
                alpha = 1f
                return@graphicsLayer
            }
            val returning = motion.isReturning || scope.isRemoving || scope.gesture != null
            val measured = if (avatar) motion.avatar else motion.title
            if (returning && !isChatSpaceIdentityTargetVisible(measured, motion.sources.hostSize, motion.minVisibleIdentityTopPx())) {
                alpha = 1f
                return@graphicsLayer
            }
            alpha = chatSpaceDestinationIdentityAlpha(p)
        }
}

@Composable
internal fun Modifier.spaceBackButtonAnchor(mid: Long): Modifier {
    val motion = LocalNavEntryTransition.current as? ChatSpaceTransition ?: return this
    if (motion.peer.mid != mid) return this
    val scope = LocalNavTransitionScope.current
    val reducedMotion = LocalSystemReduceMotion.current
    return this
        .onGloballyPositioned {
            if (!it.isAttached || it.size.width <= 0 || it.size.height <= 0) return@onGloballyPositioned
            val point = it.positionInRoot() - motion.sources.hostOrigin
            motion.backButton = Rect(point.x, point.y, point.x + it.size.width, point.y + it.size.height)
        }
        .graphicsLayer {
            val transitionActive = scope.isChatSpaceActive()
            val p = scope.chatSpaceOpen()
            // 与 ChatSpaceBackMorphOverlay 共享同一原子互斥区间，彻底避免双层重叠或空帧闪烁。
            alpha = if (!reducedMotion && transitionActive && motion.source() != null && p > BACK_MORPH_HANDOFF_MIN && p < BACK_MORPH_HANDOFF_MAX && motion.chatBackRect() != null) 0f else 1f
        }
}

@Composable
internal fun ChatSpaceIdentity(motion: ChatSpaceTransition, scope: NavTransitionScope) {
    val transitionActive by rememberChatSpaceTransitionActive(scope)
    if (!transitionActive) return
    val account by TokenManager.accountIdentity.collectAsStateWithLifecycle()
    if (account != motion.peer.account || motion.source() == null) return
    val ref = motion.peer.backBoundsRef
    var flightPlaced by remember(motion, scope, ref) { mutableStateOf(false) }
    DisposableEffect(motion, scope, ref) {
        ref?.hideAvatarPredicate = {
            val p = scope.chatSpaceOpen()
            val active = flightPlaced && scope.isChatSpaceActive() && chatSpaceShellOpacity(p) >= 1f &&
                p < BACK_MORPH_HANDOFF_MAX && motion.source() != null
            if (!active) {
                false
            } else {
                val returning = motion.isReturning || scope.isRemoving || scope.gesture != null
                !returning || isChatSpaceIdentityTargetVisible(
                    motion.avatar,
                    motion.sources.hostSize,
                    motion.minVisibleIdentityTopPx(),
                )
            }
        }
        onDispose { ref?.hideAvatarPredicate = null }
    }
    val density = LocalDensity.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val sourceHeight = motion.source()?.height ?: with(density) { 32.dp.toPx() }
    val statusBarTop = WindowInsets.statusBars.getTop(density).toFloat()
    val hostWidthDp = with(density) { motion.sources.hostSize.width.toDp().value }
    val hostHeightDp = with(density) { motion.sources.hostSize.height.toDp().value }
    val statusBarTopDp = with(density) { statusBarTop.toDp().value }
    val bannerMetrics = resolveSpaceBannerMetrics(
        renderedBannerWidthDp = hostWidthDp,
        windowWidthDp = hostWidthDp,
        windowHeightDp = hostHeightDp,
        topInsetDp = statusBarTopDp,
    )
    val maxTitleWidth = with(density) { (motion.sources.hostSize.width * 0.52f).toDp() }
    val fallbackTargets = resolveChatSpaceFallbackIdentityTargets(
        hostSize = motion.sources.hostSize,
        // SpaceScreen 列表顶部内边距包含状态栏与 56dp 顶栏高度，估算落点需同步计入顶栏。
        statusBarTopPx = statusBarTop + with(density) { 56.dp.toPx() },
        heroHeightPx = with(density) { bannerMetrics.heroHeightDp.dp.toPx() },
        avatarOverlapPx = with(density) { 20.dp.toPx() },
        avatarSizePx = with(density) { 80.dp.toPx() },
        startInsetPx = with(density) { 20.dp.toPx() },
        titleGapCompactTopPx = with(density) { 10.dp.toPx() },
        titleGapExpandedStartPx = with(density) { 16.dp.toPx() },
        titleGapExpandedTopPx = with(density) { 20.dp.toPx() },
        maxTitleWidthPx = with(density) { maxTitleWidth.toPx() },
        titleHeightPx = sourceHeight * 0.85f,
        compactHeader = !bannerMetrics.cropToFill,
        rtl = rtl,
    )
    val titleGap = if (motion.peer.glass) sourceHeight * 0.65f else sourceHeight * 0.50f
    Box(Modifier.fillMaxSize().zIndex(1f).clearAndSetSemantics {}) {
        ChatSpaceAvatar(
            peer = motion.peer,
            modifier = Modifier.size(80.dp).onPlaced {
                flightPlaced = it.size.width > 0 && it.size.height > 0
            }.identityFlight(
                motion = motion,
                scope = scope,
                avatar = true,
                rtl = rtl,
                fallbackTarget = fallbackTargets.avatar,
            ),
        )
        AppText(
            text = motion.peer.name,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = maxTitleWidth).clearAndSetSemantics {}
                .identityFlight(
                    motion = motion,
                    scope = scope,
                    avatar = false,
                    rtl = rtl,
                    fallbackTarget = fallbackTargets.title,
                    fallbackAvatar = fallbackTargets.avatar,
                    fallbackGap = titleGap,
                ),
        )
    }
}

@Composable
internal fun ChatSpaceAvatar(peer: ChatSpaceSource, modifier: Modifier) {
    val painter = peer.avatarPainter
    val clipped = modifier.clip(CircleShape)
    if (painter != null) {
        Image(painter, contentDescription = null, modifier = clipped, contentScale = ContentScale.Crop)
    } else {
        val fallback = rememberVectorPainter(Icons.Default.Person)
        PageAwareAsyncImage(
            model = peer.face.takeIf { it.isNotBlank() },
            contentDescription = null,
            modifier = clipped.background(MaterialTheme.colorScheme.surfaceVariant),
            placeholder = fallback,
            error = fallback,
            contentScale = ContentScale.Crop,
        )
    }
}

@Composable
internal fun currentChatSpacePeer(): ChatSpaceSource? {
    val motion = LocalNavEntryTransition.current as? ChatSpaceTransition ?: return null
    val account by TokenManager.accountIdentity.collectAsStateWithLifecycle()
    val owner = LocalSettingsContainerOwner.current as? BiliPaiNavKey.Space ?: return null
    return motion.peer.takeIf { it.account == account && it.mid == owner.mid }
}

@Composable
internal fun ChatSpaceBackMorphOverlay(
    motion: ChatSpaceTransition,
    scope: NavTransitionScope,
) {
    val active by rememberChatSpaceTransitionActive(scope)
    if (!active || motion.source() == null) return
    val account by TokenManager.accountIdentity.collectAsStateWithLifecycle()
    if (account != motion.peer.account) return
    motion.chatBackRect() ?: return
    val reducedMotion = LocalSystemReduceMotion.current
    if (reducedMotion) return
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val isDarkTheme = isAppInDarkTheme()
    val renderConfig = LocalLiquidGlassRenderConfig.current
    val pillSurface = resolveBiliPaiBottomBarContainerColor(
        darkTheme = isDarkTheme,
        liquidGlassTuning = renderConfig.tuning,
        surfaceColor = AppSurfaceTokens.surfaceContainer(),
    )
    val iconTint = MaterialTheme.colorScheme.onSurface
    val spaceBackIcon = rememberAppBackIcon()
    val chatBackIcon = if (motion.peer.chatBackIsClose) Icons.Filled.Close else spaceBackIcon
    val chatBackLabel = motion.peer.chatBackLabel
    val lowBlurBudgetState = LocalAppLowBlurBudgetForced.current
    val blurCache = remember(motion) { NavBackButtonBlurEffectCache() }
    val labelBlurCache = remember(motion) { NavBackButtonBlurEffectCache() }
    val glass = motion.peer.glass
    val iconsMatch = !motion.peer.chatBackIsClose
    val buttonFrame = remember(motion, scope, glass, iconsMatch, chatBackLabel, lowBlurBudgetState) {
        derivedStateOf {
            chatSpaceBackMorph(
                open = scope.chatSpaceOpen(),
                returning = motion.hasOpened,
                glass = glass,
                lowBlurBudget = lowBlurBudgetState.value,
                iconsMatch = iconsMatch,
                hasLabel = chatBackLabel != null,
            )
        }
    }
    val ref = motion.peer.backBoundsRef
    DisposableEffect(motion, scope, ref) {
        val predicate: () -> Boolean = {
            motion.source() != null &&
                motion.chatBackRect() != null &&
                scope.isChatSpaceActive() &&
                scope.chatSpaceOpen().let { it > BACK_MORPH_HANDOFF_MIN && it < BACK_MORPH_HANDOFF_MAX }
        }
        ref?.hidePredicate = predicate
        onDispose {
            if (ref?.hidePredicate === predicate) {
                ref.hidePredicate = null
            }
        }
    }
    val capsuleClipShape = remember(motion, scope, rtl, buttonFrame) {
        DynamicCapsuleClipShape {
            val start = motion.chatBackRect() ?: return@DynamicCapsuleClipShape null
            val p = scope.chatSpaceOpen()
            if (p <= BACK_MORPH_HANDOFF_MIN || p >= BACK_MORPH_HANDOFF_MAX) return@DynamicCapsuleClipShape null
            val target = resolveChatSpaceBackTargetRect(start, motion.backButton, rtl)
            val frame = buttonFrame.value
            if (!frame.showOverlay) return@DynamicCapsuleClipShape null
            resolveNavBackButtonCapsuleGeometry(start, target, p, frame, rtl = rtl).capsuleRect
        }
    }
    Box(
        contentAlignment = AbsoluteAlignment.TopLeft,
        modifier = Modifier
            .fillMaxSize()
            .zIndex(2f)
            .clearAndSetSemantics {}
            .drawBehind {
                val start = motion.chatBackRect() ?: return@drawBehind
                val p = scope.chatSpaceOpen()
                if (p <= BACK_MORPH_HANDOFF_MIN || p >= BACK_MORPH_HANDOFF_MAX) return@drawBehind
                val target = resolveChatSpaceBackTargetRect(start, motion.backButton, rtl)
                val frame = buttonFrame.value
                if (!frame.showOverlay || frame.pillAlpha <= 0.005f) return@drawBehind
                val geom = resolveNavBackButtonCapsuleGeometry(start, target, p, frame, rtl = rtl)
                val rect = geom.capsuleRect
                val radius = minOf(rect.width, rect.height) * 0.5f
                val corner = CornerRadius(radius, radius)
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
            modifier = Modifier
                .size(48.dp)
                .graphicsLayer {
                    val start = motion.chatBackRect()
                    val p = scope.chatSpaceOpen()
                    if (start == null || size.width <= 0f || size.height <= 0f || p <= BACK_MORPH_HANDOFF_MIN || p >= BACK_MORPH_HANDOFF_MAX) {
                        alpha = 0f
                        renderEffect = null
                        return@graphicsLayer
                    }
                    val target = resolveChatSpaceBackTargetRect(start, motion.backButton, rtl)
                    val frame = buttonFrame.value
                    if (!frame.showOverlay) {
                        alpha = 0f
                        renderEffect = null
                        return@graphicsLayer
                    }
                    val geom = resolveNavBackButtonCapsuleGeometry(start, target, p, frame, rtl = rtl)
                    transformOrigin = TransformOrigin.Center
                    translationX = geom.iconCenter.x - size.width * 0.5f
                    translationY = geom.iconCenter.y - size.height * 0.5f
                    scaleX = frame.iconScale
                    scaleY = frame.iconScale
                    alpha = 1f
                    renderEffect = blurCache.resolve(frame.iconBlurRadiusDp * this.density)
                },
        ) {
            AppIcon(
                imageVector = chatBackIcon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.graphicsLayer {
                    alpha = buttonFrame.value.sourceIconAlpha
                },
            )
            if (motion.peer.chatBackIsClose) {
                AppIcon(
                    imageVector = spaceBackIcon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.graphicsLayer {
                        alpha = buttonFrame.value.destinationIconAlpha
                    },
                )
            }
        }
        if (chatBackLabel != null) {
            Box(
                contentAlignment = AbsoluteAlignment.TopLeft,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val p = scope.chatSpaceOpen()
                        val active = p > BACK_MORPH_HANDOFF_MIN && p < BACK_MORPH_HANDOFF_MAX && motion.chatBackRect() != null
                        clip = active
                        shape = capsuleClipShape
                        alpha = if (active) 1f else 0f
                    },
            ) {
                Box(
                    contentAlignment = if (rtl) Alignment.CenterEnd else Alignment.CenterStart,
                    modifier = Modifier
                        .graphicsLayer {
                            val start = motion.chatBackRect()
                            val p = scope.chatSpaceOpen()
                            if (start == null || size.width <= 0f || size.height <= 0f ||
                                p <= BACK_MORPH_HANDOFF_MIN || p >= BACK_MORPH_HANDOFF_MAX
                            ) {
                                alpha = 0f
                                renderEffect = null
                                return@graphicsLayer
                            }
                            val target = resolveChatSpaceBackTargetRect(start, motion.backButton, rtl)
                            val frame = buttonFrame.value
                            val geom = resolveNavBackButtonCapsuleGeometry(start, target, p, frame, rtl = rtl)
                            val slidePx = (if (rtl) 10.dp.toPx() else -10.dp.toPx()) *
                                frame.sourceLabelSlideFraction
                            translationX = if (rtl) {
                                geom.labelAnchor.x - size.width + 12.dp.toPx() + slidePx
                            } else {
                                geom.labelAnchor.x - 12.dp.toPx() + slidePx
                            }
                            translationY = geom.labelAnchor.y - size.height * 0.5f
                            transformOrigin = TransformOrigin(if (rtl) 1f else 0f, 0.5f)
                            scaleX = frame.sourceLabelScale
                            scaleY = frame.sourceLabelScale
                            alpha = frame.sourceLabelAlpha
                            renderEffect = labelBlurCache.resolve(frame.labelBlurRadiusDp * this.density)
                        }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    NavBackMorphLabelContent(label = chatBackLabel, iconTint = iconTint)
                }
            }
        }
    }
}

private fun Modifier.identityFlight(
    motion: ChatSpaceTransition,
    scope: NavTransitionScope,
    avatar: Boolean,
    rtl: Boolean,
    fallbackTarget: Rect,
    fallbackAvatar: Rect? = null,
    fallbackGap: Float = 0f,
) = graphicsLayer {
    val source = motion.source()
    val p = scope.chatSpaceOpen()
    if (source == null || size.width <= 0f || size.height <= 0f || p <= 0f || p >= 1f) {
        alpha = 0f
        return@graphicsLayer
    }
    val start = if (avatar) {
        source
    } else {
        val x = if (rtl) source.left - fallbackGap - size.width else source.right + fallbackGap
        Rect(x, source.center.y - size.height / 2f, x + size.width, source.center.y + size.height / 2f)
    }
    val target = if (avatar) motion.avatar else motion.title
    val returning = motion.isReturning || scope.isRemoving || scope.gesture != null
    val minVisibleTopPx = motion.minVisibleIdentityTopPx()
    val end = resolveChatSpaceIdentityTarget(
        measuredTarget = target,
        hostSize = motion.sources.hostSize,
        fallbackTarget = fallbackTarget,
        returning = returning,
        minVisibleTopPx = minVisibleTopPx,
    )
    if (end == null) {
        alpha = 0f
        return@graphicsLayer
    }
    val shell = chatSpaceShell(source, motion.sources.hostSize, rtl, p)
    val frame = chatSpaceIdentityFrame(
        start = start,
        end = end,
        shell = shell,
        open = p,
        avatar = avatar,
    )
    val scale = frame.height / size.height
    transformOrigin = TransformOrigin(0f, 0f)
    scaleX = scale
    scaleY = scale
    val avatarEnd = fallbackAvatar?.let {
        resolveChatSpaceIdentityTarget(motion.avatar, motion.sources.hostSize, it, returning, minVisibleTopPx)
    }
    val left = if (avatarEnd != null) {
        val avatarFrame = chatSpaceIdentityFrame(source, avatarEnd, shell, p, avatar = true)
        chatSpaceTitleLeft(frame, size.width * scale, avatarFrame, rtl)
    } else if (rtl && !avatar) {
        frame.right - size.width * scale
    } else frame.left
    translationX = if (rtl) left - (motion.sources.hostSize.width - size.width) else left
    translationY = frame.top
    // 无论目标锚点是否完成测量（含错误态或回退估算落点），展开末段统一平滑淡出，避免末帧硬闪。
    alpha = chatSpaceFlightIdentityAlpha(p)
}
