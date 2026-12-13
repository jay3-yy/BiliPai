package com.android.purebilibili.navigation3

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.core.store.AccountSessionIdentity
import com.android.purebilibili.core.store.TokenManager
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.blur.ChromeBackdropSource
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import com.android.purebilibili.core.ui.rememberAppBackIcon
import com.android.purebilibili.core.ui.liquidglass.policy.GlassQualityTier
import com.android.purebilibili.core.ui.liquidglass.policy.LocalGlassQualityTier
import com.android.purebilibili.core.ui.transition.CardMotionTiming
import com.android.purebilibili.core.ui.transition.cardMotionInnerScale
import com.android.purebilibili.feature.settings.LocalSettingsContainerOwner
import com.android.purebilibili.feature.settings.SettingsSharedContainerOrigin
import com.android.purebilibili.feature.settings.SettingsSharedContainerSources
import com.android.purebilibili.feature.space.resolveSpaceBannerMetrics
import kotlin.math.roundToInt
import top.yukonga.miuix.kmp.blur.blur
import top.yukonga.miuix.kmp.blur.drawBackdrop
import top.yukonga.miuix.kmp.material.EdgeStrokes
import top.yukonga.miuix.kmp.material.drawEdgeStroke
import top.yukonga.miuix.kmp.nav.core.LocalNavEntryTransition
import top.yukonga.miuix.kmp.nav.core.LocalNavTransitionScope
import top.yukonga.miuix.kmp.nav.transition.NavTransition
import top.yukonga.miuix.kmp.nav.transition.NavTransitionScope

internal class ChatSpaceBackBoundsRef {
    var rectInRoot: Rect? = null
}

internal data class ChatSpaceSource(
    val mid: Long,
    val account: AccountSessionIdentity,
    val name: String,
    val face: String,
    val glass: Boolean,
    val backdrop: ChromeBackdropSource?,
    val backBoundsRef: ChatSpaceBackBoundsRef? = null,
    val chatBackIsClose: Boolean = false,
)

internal fun Modifier.chatSpaceBackButtonSource(ref: ChatSpaceBackBoundsRef): Modifier =
    onGloballyPositioned { coords ->
        ref.rectInRoot = if (coords.isAttached && coords.size.width > 0 && coords.size.height > 0) {
            val pos = coords.positionInRoot()
            Rect(pos.x, pos.y, pos.x + coords.size.width, pos.y + coords.size.height)
        } else {
            null
        }
    }

internal val LocalChatSpaceSources =
    staticCompositionLocalOf<SettingsSharedContainerSources?> { null }

@Composable
internal fun rememberChatSpaceSource(identity: ChatSpaceSource): NavigationSharedContainerSource? {
    val sources = LocalChatSpaceSources.current ?: return null
    val owner = LocalSettingsContainerOwner.current ?: return null
    val color = AppSurfaceTokens.groupedListContainer()
    val source = remember(sources, owner, identity) {
        NavigationSharedContainerSource(
            sources,
            SettingsSharedContainerOrigin(owner, color, sourceIdentity = identity),
        )
    }
    SideEffect { source.origin.color = color }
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
    private val origin: SettingsSharedContainerOrigin,
    val sources: SettingsSharedContainerSources,
    val cardTiming: CardMotionTiming? = null,
    private val returning: () -> Boolean,
) : NavTransition {
    private val useGlassBackdrop = peer.glass && peer.backdrop?.isReady == true
    private val entering = chatSpaceMotion(closing = false, cardTiming = cardTiming)
    private val leaving = chatSpaceMotion(closing = true, cardTiming = cardTiming)
    override val motion get() = if (returning()) leaving else entering
    override val handlesOwnClipping = true
    override val preparesEnterFrame = true
    override fun Modifier.transformEntry(scope: NavTransitionScope) = this
    override fun scrimFraction(scope: NavTransitionScope): Float {
        if (source() == null) return 0f
        return chatSpaceScrimFraction(scope.chatSpaceOpen())
    }

    var avatar by mutableStateOf<Rect?>(null)
    var title by mutableStateOf<Rect?>(null)
    var backButton by mutableStateOf<Rect?>(null)
    val isReturning: Boolean get() = returning()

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

    @Composable
    fun container(scope: NavTransitionScope, surface: Color): Modifier {
        val glassSource = peer.backdrop
        val backdrop = glassSource?.backdrop
        val qualityTier = LocalGlassQualityTier.current
        val shape = remember(this, scope) { ChatSpaceShape(this, scope) }
        val transitionActive = scope.isRunning || scope.isRemoving || scope.gesture != null
        if (useGlassBackdrop && backdrop != null && transitionActive) {
            return Modifier.drawBackdrop(
                backdrop = backdrop,
                shape = { shape },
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
                        val radius = baseRadius * (1f - chatSpacePhase(0.76f, 1f, p))
                        if (radius > 0.5f) blur(radius)
                    }
                },
                onDrawSurface = {
                    val p = scope.chatSpaceOpen()
                    val alpha = chatSpaceSurfaceAlpha(
                        glass = true,
                        open = p,
                        realtimeBackdropActive = qualityTier.value.allowsRealtimeBackdrop,
                    )
                    if (alpha > 0f) {
                        drawRect(surface.copy(alpha = alpha))
                    }
                },
                onDrawFront = {
                    val edgeAlpha = chatSpaceEdgeAlpha(glass = true, open = scope.chatSpaceOpen())
                    if (edgeAlpha > 0.005f) {
                        drawEdgeStroke(shape, EdgeStrokes.MiddleLight, edgeAlpha)
                    }
                },
            )
        }
        return Modifier.drawWithCache {
            val path = Path()
            onDrawWithContent {
                val p = scope.chatSpaceOpen()
                val source = source()
                if (p >= 1f || source == null || !transitionActive) {
                    drawContent()
                } else if (p > 0f) {
                    val bounds = chatSpaceShell(source, sources.hostSize, layoutDirection == LayoutDirection.Rtl, p)
                    val radius = chatSpaceCornerRadius(source, p)
                    path.reset()
                    path.addRoundRect(RoundRect(bounds, CornerRadius(radius)))
                    clipPath(path) {
                        val surfaceAlpha = chatSpaceSurfaceAlpha(
                            glass = peer.glass,
                            open = p,
                            realtimeBackdropActive = false,
                        )
                        if (surfaceAlpha > 0f) {
                            drawRect(surface, alpha = surfaceAlpha)
                        }
                        this@onDrawWithContent.drawContent()
                    }
                    val edgeAlpha = chatSpaceEdgeAlpha(glass = peer.glass, open = p)
                    if (edgeAlpha > 0.005f) {
                        drawRoundRect(
                            color = Color.White.copy(alpha = edgeAlpha),
                            topLeft = bounds.topLeft,
                            size = bounds.size,
                            cornerRadius = CornerRadius(radius),
                            style = Stroke(0.5.dp.toPx()),
                        )
                    }
                }
            }
        }
    }

    fun content(scope: NavTransitionScope): Modifier = Modifier.graphicsLayer {
        val p = scope.chatSpaceOpen()
        alpha = chatSpacePhase(0.38f, 0.88f, p)
        val innerScale = cardTiming?.let { cardMotionInnerScale(it.config, p) } ?: 1f
        if (innerScale != 1f) {
            scaleX = innerScale
            scaleY = innerScale
        }
    }
}

private class ChatSpaceShape(
    private val motion: ChatSpaceTransition,
    private val scope: NavTransitionScope,
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val source = motion.source()
        val progress = scope.chatSpaceOpen()
        if (source == null || progress >= 1f) {
            return Outline.Rectangle(Rect(Offset.Zero, size))
        }
        val host = IntSize(
            size.width.roundToInt().coerceAtLeast(0),
            size.height.roundToInt().coerceAtLeast(0),
        )
        val bounds = chatSpaceShell(source, host, layoutDirection == LayoutDirection.Rtl, progress)
        val radius = chatSpaceCornerRadius(source, progress)
        val path = Path().apply {
            addRoundRect(RoundRect(bounds, CornerRadius(radius)))
        }
        return Outline.Generic(path)
    }
}

private fun NavTransitionScope.chatSpaceOpen() = (1f + relativeDepth).coerceIn(0f, 1f)

@Composable
internal fun Modifier.spaceIdentityAnchor(mid: Long, avatar: Boolean): Modifier {
    val motion = LocalNavEntryTransition.current as? ChatSpaceTransition ?: return this
    if (motion.peer.mid != mid) return this
    return onGloballyPositioned {
        val point = it.positionInRoot() - motion.sources.hostOrigin
        val bounds = Rect(point.x, point.y, point.x + it.size.width, point.y + it.size.height)
        if (avatar) motion.avatar = bounds else motion.title = bounds
    }
}

@Composable
internal fun Modifier.spaceBackButtonAnchor(mid: Long): Modifier {
    val motion = LocalNavEntryTransition.current as? ChatSpaceTransition ?: return this
    if (motion.peer.mid != mid) return this
    val scope = LocalNavTransitionScope.current
    return this
        .onGloballyPositioned {
            if (!it.isAttached || it.size.width <= 0 || it.size.height <= 0) return@onGloballyPositioned
            val point = it.positionInRoot() - motion.sources.hostOrigin
            motion.backButton = Rect(point.x, point.y, point.x + it.size.width, point.y + it.size.height)
        }
        .graphicsLayer {
            val transitionActive = scope.isRunning || scope.isRemoving || scope.gesture != null
            val p = scope.chatSpaceOpen()
            alpha = if (transitionActive && p < 0.94f && motion.chatBackRect() != null) 0f else 1f
        }
}

@Composable
internal fun ChatSpaceIdentity(motion: ChatSpaceTransition, scope: NavTransitionScope) {
    val transitionActive = scope.isRunning || scope.isRemoving || scope.gesture != null
    if (!transitionActive) return
    val account by TokenManager.accountIdentity.collectAsStateWithLifecycle()
    if (account != motion.peer.account || motion.source() == null) return
    val density = LocalDensity.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val sourceHeight = motion.source()?.height ?: with(density) { 32.dp.toPx() }
    val fallbackAvatarSize = sourceHeight * 2.5f
    val fallbackAvatarLeft = sourceHeight * 0.125f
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
    val fallbackAvatarTop = statusBarTop +
        with(density) { (bannerMetrics.heroHeightDp - 20f).dp.toPx() }
    val fallbackAvatar = Rect(
        left = fallbackAvatarLeft,
        top = fallbackAvatarTop,
        right = fallbackAvatarLeft + fallbackAvatarSize,
        bottom = fallbackAvatarTop + fallbackAvatarSize,
    )
    val compactHeader = !bannerMetrics.cropToFill
    val titleGap = sourceHeight * 0.1875f
    val fallbackTitleTop = if (compactHeader) {
        fallbackAvatar.bottom + sourceHeight * 0.3125f
    } else {
        fallbackAvatar.top + sourceHeight * 0.625f
    }
    val fallbackTitleLeft = if (compactHeader) {
        fallbackAvatarLeft
    } else {
        fallbackAvatar.right + sourceHeight * 0.75f
    }
    val maxTitleWidth = with(density) { (motion.sources.hostSize.width * 0.52f).toDp() }
    if (motion.peer.face.isNotBlank()) {
        PageAwareAsyncImage(
            model = motion.peer.face,
            contentDescription = null,
            modifier = Modifier.size(32.dp).identityFlight(
                motion = motion,
                scope = scope,
                avatar = true,
                rtl = rtl,
                fallbackTarget = fallbackAvatar,
            ).clip(CircleShape),
            contentScale = ContentScale.Crop,
        )
    } else {
        AppIcon(
            imageVector = Icons.Default.Person,
            contentDescription = null,
            modifier = Modifier.size(32.dp).identityFlight(
                motion = motion,
                scope = scope,
                avatar = true,
                rtl = rtl,
                fallbackTarget = fallbackAvatar,
            )
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(7.dp),
        )
    }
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
                fallbackTarget = Rect(
                    left = fallbackTitleLeft,
                    top = fallbackTitleTop,
                    right = fallbackTitleLeft + with(density) { maxTitleWidth.toPx() },
                    bottom = fallbackTitleTop + sourceHeight * 0.85f,
                ),
                fallbackGap = titleGap,
            ),
    )
    ChatSpaceBackMorphOverlay(motion = motion, scope = scope)
}

@Composable
private fun ChatSpaceBackMorphOverlay(
    motion: ChatSpaceTransition,
    scope: NavTransitionScope,
) {
    val chatRect = motion.chatBackRect() ?: return
    val density = LocalDensity.current
    val baseWidthDp = with(density) { chatRect.width.toDp() }
    val baseHeightDp = with(density) { chatRect.height.toDp() }
    val pillSurface = AppSurfaceTokens.chromeBackground()
    val iconTint = MaterialTheme.colorScheme.onSurface
    val chatBackIcon = if (motion.peer.chatBackIsClose) Icons.Filled.Close else rememberAppBackIcon()
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(width = baseWidthDp, height = baseHeightDp)
            .clearAndSetSemantics {}
            .graphicsLayer {
                val start = motion.chatBackRect()
                val p = scope.chatSpaceOpen()
                if (start == null || size.width <= 0f || size.height <= 0f || p <= 0f || p >= 1f) {
                    alpha = 0f
                    return@graphicsLayer
                }
                val target = motion.backButton?.takeIf { it.width > 0f && it.height > 0f } ?: start
                val frame = lerp(start, target, p)
                val morph = chatSpaceBackMorph(
                    open = p,
                    returning = motion.isReturning || scope.isRemoving || scope.gesture != null,
                    glass = motion.peer.glass,
                )
                val baseScaleX = frame.width / size.width
                val baseScaleY = frame.height / size.height
                transformOrigin = TransformOrigin.Center
                scaleX = baseScaleX * morph.scaleX
                scaleY = baseScaleY * morph.scaleY
                translationX = frame.center.x - size.width * 0.5f
                translationY = frame.center.y - size.height * 0.5f
                alpha = if (motion.peer.glass) morph.pillAlpha else 1f
            }
            .drawBehind {
                val p = scope.chatSpaceOpen()
                if (p <= 0f || p >= 1f) return@drawBehind
                val morph = chatSpaceBackMorph(
                    open = p,
                    returning = motion.isReturning || scope.isRemoving || scope.gesture != null,
                    glass = motion.peer.glass,
                )
                if (morph.pillAlpha > 0.005f) {
                    val corner = CornerRadius(size.height * 0.5f)
                    drawRoundRect(
                        color = pillSurface.copy(alpha = 0.78f * morph.pillAlpha),
                        cornerRadius = corner,
                    )
                    if (morph.edgeAlpha > 0.005f) {
                        drawRoundRect(
                            color = Color.White.copy(alpha = morph.edgeAlpha),
                            cornerRadius = corner,
                            style = Stroke(0.75.dp.toPx()),
                        )
                    }
                }
            },
    ) {
        AppIcon(
            imageVector = chatBackIcon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.graphicsLayer {
                val morph = chatSpaceBackMorph(
                    open = scope.chatSpaceOpen(),
                    returning = motion.isReturning || scope.isRemoving || scope.gesture != null,
                    glass = motion.peer.glass,
                )
                alpha = morph.chatIconAlpha
            },
        )
        AppIcon(
            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.graphicsLayer {
                val morph = chatSpaceBackMorph(
                    open = scope.chatSpaceOpen(),
                    returning = motion.isReturning || scope.isRemoving || scope.gesture != null,
                    glass = motion.peer.glass,
                )
                alpha = morph.spaceIconAlpha
            },
        )
    }
}

private fun Modifier.identityFlight(
    motion: ChatSpaceTransition,
    scope: NavTransitionScope,
    avatar: Boolean,
    rtl: Boolean,
    fallbackTarget: Rect,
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
    val valid = target != null && target.width > 0f && target.height > 0f &&
        target.top >= 0f && target.bottom <= motion.sources.hostSize.height
    val end = if (valid) target else fallbackTarget
    val fraction = if (avatar) p else p * (0.82f + 0.18f * p)
    val frame = lerp(start, end, fraction)
    val scale = frame.height / size.height
    transformOrigin = TransformOrigin(0f, 0f)
    scaleX = scale
    scaleY = scale
    translationX = frame.left
    translationY = frame.top
    val fadeIn = chatSpacePhase(0f, 0.04f, p)
    val fadeOut = chatSpacePhase(0.70f, 0.96f, p)
    alpha = fadeIn * (1f - fadeOut)
}
