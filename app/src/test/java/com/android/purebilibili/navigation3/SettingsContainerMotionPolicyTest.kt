package com.android.purebilibili.navigation3

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.animation.core.TargetBasedAnimation
import androidx.compose.animation.core.VectorConverter
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.ui.transition.VideoCardSharedIdentity
import com.android.purebilibili.feature.settings.SettingsSharedContainerOrigin
import com.android.purebilibili.feature.settings.SettingsSharedContainerSources
import com.android.purebilibili.feature.settings.isSettingsSharedContainerAvailableInHost
import com.android.purebilibili.feature.settings.resolveValidatedSharedSourceRectInHost
import top.yukonga.miuix.kmp.nav.runtime.NavChange
import top.yukonga.miuix.kmp.nav.transition.NavGesture
import top.yukonga.miuix.kmp.nav.transition.NavRole
import top.yukonga.miuix.kmp.nav.transition.NavSettle
import top.yukonga.miuix.kmp.nav.transition.NavSettlePhase
import top.yukonga.miuix.kmp.nav.transition.NavSwipeEdge
import top.yukonga.miuix.kmp.nav.transition.NavTransitionScope
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SettingsContainerMotionPolicyTest {
    private val source = Rect(16f, 220f, 384f, 300f)
    private val page = Rect(0f, 0f, 400f, 900f)

    @Test
    fun sharedContainerInterpolatesPhysicalCornersForOpeningAndReturn() {
        val origin = SettingsSharedContainerOrigin(BiliPaiNavKey.Settings, Color.Black).apply {
            topRadius = 12.dp
            bottomRadius = 0.dp
        }
        val open = mutableFloatStateOf(0f)
        val window = WindowCornerRadii(
            topLeft = 48f, topRight = 56f, bottomRight = 40f, bottomLeft = 32f,
        )
        val shape = settingsSharedContainerShape(origin, open) { window }
        fun radii(direction: LayoutDirection): List<Float> {
            val outline = shape.createOutline(Size(400f, 500f), direction, Density(2f))
                as Outline.Rounded
            return with(outline.roundRect) {
                listOf(topLeftCornerRadius.x, topRightCornerRadius.x, bottomRightCornerRadius.x, bottomLeftCornerRadius.x)
            }
        }
        assertEquals(listOf(24f, 24f, 0f, 0f), radii(LayoutDirection.Ltr))
        open.floatValue = 0.5f
        val halfway = radii(LayoutDirection.Ltr)
        assertEquals(listOf(36f, 40f, 20f, 16f), halfway)
        open.floatValue = 1f
        assertEquals(listOf(48f, 56f, 40f, 32f), radii(LayoutDirection.Rtl))
        open.floatValue = 0.5f
        assertEquals(halfway, radii(LayoutDirection.Rtl))
    }

    @Test
    fun releasingOrRegrabbingContainerPreservesBoundsCornersAndContentAtTheSameDepth() {
        for (size in listOf(IntSize(400, 900), IntSize(1000, 800), IntSize(280, 700))) {
            val destination = Rect(0f, 0f, size.width.toFloat(), size.height.toFloat())
            val origin = Rect(16f, 220f, size.width - 16f, 300f)
            for (depth in listOf(-0.8f, -0.5f, -0.2f)) {
                val heldScope = containerScope(size, depth, null)
                val held = resolveSettingsContainerFrame(origin, destination, heldScope,
                    hasOpened = true, videoCardMotionEnabled = false)
                for (phase in listOf(NavSettlePhase.Cancel, NavSettlePhase.Commit)) {
                    val released = resolveSettingsContainerFrame(origin, destination, containerScope(size, depth, phase),
                        hasOpened = true, videoCardMotionEnabled = false)
                    assertEquals(held, released, "phase=$phase size=$size depth=$depth")
                }
                if (depth == -0.5f) assertEquals(0.5f, held.cornerFraction)
            }
        }
    }

    private fun containerScope(
        size: IntSize,
        depth: Float,
        phase: NavSettlePhase?,
        gestureActive: Boolean = true,
        removing: Boolean = phase == NavSettlePhase.Commit,
    ): NavTransitionScope =
        object : NavTransitionScope {
            override val relativeDepth = depth
            override val role = if (removing) NavRole.Outgoing else NavRole.Incoming
            // 取消不改变栈，保留最近一次 Push；手势元数据在松手收敛期间仍存在。
            override val change = if (removing) NavChange.Pop else NavChange.Push
            override val isRemoving = removing
            override val gesture = if (gestureActive) NavGesture(-depth, NavSwipeEdge.Left, size.height / 2f) else null
            override val settle: NavSettle? = phase?.let {
                object : NavSettle {
                    override val phase = it
                    override val releaseVelocity = 0f
                    override val elapsedMillis = 0f
                }
            }
            override val layoutSize = size
            override val layoutDirection = LayoutDirection.Ltr
            override val density = Density(1f)
        }

    @Test
    fun mediaAndUpCardsReturnOnlyToTheirActualNavigationOwner() {
        val owner = BiliPaiNavKey.Search()
        val targets = listOf(BiliPaiNavKey.Space(42L), BiliPaiNavKey.BangumiDetail(123L, epId = 456L))
        targets.forEach { target ->
            assertTrue(isSettingsContainerBoundary(true, listOf(owner, target), target, owner))
            assertFalse(isSettingsContainerBoundary(false, listOf(owner, target), target, owner))
            assertFalse(isSettingsContainerBoundary(true, listOf(BiliPaiNavKey.Space(99L), target), target, owner))
        }
        val episode = BiliPaiNavKey.BangumiDetail(123L, epId = 456L)
        assertFalse(isSettingsContainerBoundary(true, listOf(owner, episode.copy(epId = 789L)), episode, owner))
    }

    @Test
    fun interruptingSharedContainerEntryPreservesLayerAlphasAtTheSameDepth() {
        val size = IntSize(400, 900)
        val expanded = containerScope(size, depth = 0f, phase = null, gestureActive = false)
        val bounds = SettingsSharedContainerBounds(
            origin = SettingsSharedContainerOrigin(BiliPaiNavKey.Profile, Color.Black),
            destinationZIndex = 1f,
            sourceVisibility = null,
            pageVisibility = null,
            open = mutableFloatStateOf(0f),
            navigationScope = mutableStateOf(expanded),
            transition = null,
            deterministicGeometry = true,
        )
        fun alphaAt(scope: NavTransitionScope, hasSourceOverlay: Boolean): DeterministicSharedContainerAlpha {
            val fraction = 1f + scope.relativeDepth
            return resolveDeterministicSharedContainerAlpha(
                open = fraction,
                returning = bounds.usesReturnCurve(scope, fraction),
                hasSourceOverlay = hasSourceOverlay,
            )
        }

        for ((depth, hasSourceOverlay) in listOf(-0.5f to true, -0.9f to false)) {
            val opening = containerScope(size, depth, NavSettlePhase.Programmatic, gestureActive = false)
            val returnPressed = containerScope(size, depth, phase = null, gestureActive = false, removing = true)
            val preview = containerScope(size, depth, phase = null)
            val committed = containerScope(size, depth, NavSettlePhase.Commit)
            val cancelled = containerScope(size, depth, NavSettlePhase.Cancel)
            val openingAlpha = alphaAt(opening, hasSourceOverlay)
            for (interruption in listOf(returnPressed, preview, committed, cancelled)) {
                assertEquals(openingAlpha, alphaAt(interruption, hasSourceOverlay))
            }
        }

        val expandedAlpha = alphaAt(expanded, hasSourceOverlay = true)
        assertEquals(1f, expandedAlpha.contentAlpha)
        val preview = containerScope(size, depth = -0.5f, phase = null)
        val cancelled = containerScope(size, depth = -0.5f, phase = NavSettlePhase.Cancel)
        val returnAlpha = resolveDeterministicSharedContainerAlpha(open = 0.5f, returning = true)
        assertEquals(returnAlpha, alphaAt(preview, hasSourceOverlay = true))
        assertEquals(returnAlpha, alphaAt(cancelled, hasSourceOverlay = true))
    }

    @Test
    fun lateSourceCaptureCannotCoverTheAlreadyVisibleDestination() {
        val size = IntSize(400, 900)
        val opening = containerScope(size, depth = -0.8f, phase = NavSettlePhase.Programmatic, gestureActive = false)
        val expanded = containerScope(size, depth = 0f, phase = null, gestureActive = false)
        val returning = containerScope(size, depth = -0.67f, phase = null)
        val bounds = SettingsSharedContainerBounds(
            origin = SettingsSharedContainerOrigin(BiliPaiNavKey.Profile, Color.Black),
            destinationZIndex = 1f,
            sourceVisibility = null,
            pageVisibility = null,
            open = mutableFloatStateOf(0f),
            navigationScope = mutableStateOf(opening),
            transition = null,
            deterministicGeometry = true,
        )

        val beforeCapture = bounds.resolveAlphas(opening, 0.2f, sourceOverlayAvailable = false)
        val afterCapture = bounds.resolveAlphas(opening, 0.2f, sourceOverlayAvailable = true)
        assertEquals(1f, beforeCapture.contentAlpha)
        assertEquals(beforeCapture, afterCapture)

        bounds.resolveAlphas(expanded, 1f, sourceOverlayAvailable = true)
        val duringReturn = bounds.resolveAlphas(returning, 0.33f, sourceOverlayAvailable = true)
        assertEquals(0.5f, duringReturn.sourceOverlayAlpha, 0.001f)
    }

    private fun openedBounds(origin: SettingsSharedContainerOrigin): SettingsSharedContainerBounds {
        val expanded = containerScope(IntSize(400, 900), 0f, phase = null, gestureActive = false)
        return SettingsSharedContainerBounds(
            origin = origin,
            destinationZIndex = 1f,
            sourceVisibility = null,
            pageVisibility = null,
            open = mutableFloatStateOf(1f),
            navigationScope = mutableStateOf(expanded),
            transition = null,
            deterministicGeometry = true,
        ).also { it.resolveAlphas(expanded, 1f, sourceOverlayAvailable = true) }
    }

    @Test
    fun lateReturnSnapshotWaitsForTheNextGestureAfterCancellation() {
        val size = IntSize(400, 900)
        val bounds = openedBounds(SettingsSharedContainerOrigin(BiliPaiNavKey.MainHost, Color.Black))
        val preview = containerScope(size, -0.67f, phase = null)
        val cancelling = containerScope(size, -0.67f, NavSettlePhase.Cancel)
        val before = bounds.resolveAlphas(preview, 0.33f, sourceOverlayAvailable = false)
        assertEquals(0f, before.sourceOverlayAlpha)
        assertEquals(before, bounds.resolveAlphas(preview, 0.33f, sourceOverlayAvailable = true))
        assertEquals(before, bounds.resolveAlphas(cancelling, 0.33f, sourceOverlayAvailable = true))
        bounds.resolveAlphas(containerScope(size, 0f, null, gestureActive = false), 1f, true)
        assertEquals(0.5f, bounds.resolveAlphas(preview, 0.33f, true).sourceOverlayAlpha, 0.001f)
    }

    @Test
    fun disposingAnOlderDestinationCannotReleaseARecapturedCard() {
        val origin = SettingsSharedContainerOrigin(BiliPaiNavKey.MainHost, Color.Black)
        var releases = 0
        origin.captureGeneration = 1
        val previous = openedBounds(origin)
        origin.sharedBounds = previous
        origin.releaseCapturedLayer = { releases++ }
        origin.captureGeneration++
        origin.finishNavigationCapture(previous)
        assertEquals(0, releases)
        assertEquals(2, origin.captureGeneration)
        val current = openedBounds(origin)
        origin.sharedBounds = current
        origin.finishNavigationCapture(previous)
        assertTrue(origin.sharedBounds === current)
        origin.finishNavigationCapture(current)
        origin.finishNavigationCapture(current)
        assertEquals(1, releases)
        assertEquals(0, origin.captureGeneration)
        assertNull(origin.sharedBounds)
        assertNull(origin.releaseCapturedLayer)
    }

    @Test
    fun abandonedPreviewReleasesOnceButNeverDuringAnActiveGesture() {
        val origin = SettingsSharedContainerOrigin(BiliPaiNavKey.MainHost, Color.Black)
        var releases = 0
        origin.captureGeneration = 1
        origin.releaseCapturedLayer = { releases++ }
        origin.discardPendingCapture()
        origin.discardPendingCapture()
        assertEquals(1, releases)
        assertEquals(0, origin.captureGeneration)

        origin.captureGeneration = 1
        origin.releaseCapturedLayer = { releases++ }
        val bounds = openedBounds(origin)
        origin.sharedBounds = bounds
        origin.discardPendingCapture()
        assertEquals(1, releases)
        assertTrue(origin.sharedBounds === bounds)
        origin.finishNavigationCapture(bounds)
        assertEquals(2, releases)
    }

    @Test
    fun detachedGridCardAndAudioBarCannotClaimEachOthersReturn() {
        val sources = SettingsSharedContainerSources(allowPartial = true)
        val owner = BiliPaiNavKey.MainHost
        val target = BiliPaiNavKey.VideoDetail(bvid = "BV1", openId = 1L)
        val grid = SettingsSharedContainerOrigin(owner, Color.Black, VideoCardSharedIdentity("BV1", 11L))
        sources.sources[target] = grid
        assertTrue(sources.detachedOrigin(owner, VideoCardSharedIdentity("BV1", 11L)) === grid)
        assertNull(sources.detachedOrigin(owner, VideoCardSharedIdentity("BV1", 12L)))
        assertNull(sources.detachedOrigin(owner, NowPlayingSharedIdentity("BV1", 1L)))
        val bar = SettingsSharedContainerOrigin(owner, Color.Black, NowPlayingSharedIdentity("BV1", 1L))
        sources.sources[target] = bar
        assertNull(sources.detachedOrigin(owner, "BV1"))
        assertNull(sources.detachedOrigin(owner, NowPlayingSharedIdentity("BV1", 2L)))
        assertTrue(sources.detachedOrigin(owner, NowPlayingSharedIdentity("BV1", 1L)) === bar)
    }

    @Test
    fun partiallyVisibleCardKeepsItsLandingOnlyWhenZoomPushesItOut() {
        fun available(zoomed: Boolean, resting: Rect?) = isSettingsSharedContainerAvailableInHost(
            boundsInRoot = Rect.Zero,
            rowSize = IntSize(180, 120),
            hostOrigin = Offset(40f, 20f),
            hostSize = IntSize(400, 900),
            allowPartial = true,
            unscaledRestingRectInHost = resting,
            isParentZoomed = zoomed,
        )
        val edge = Rect(20f, 882f, 200f, 1002f)
        assertTrue(available(true, edge))
        assertFalse(available(false, edge))
        assertFalse(available(true, null))
        assertFalse(available(true, Rect(20f, 901f, 200f, 1021f)))
    }

    @Test
    fun shopWebContainerRequiresItsCapturedOwnerAndExactProduct() {
        val owner = BiliPaiNavKey.Space(123L)
        val target = BiliPaiNavKey.Web("https://mall.bilibili.com/item/1", "商品")
        assertTrue(isSettingsContainerBoundary(true, listOf(owner, target), target, owner))
        assertFalse(isSettingsContainerBoundary(false, listOf(owner, target), target, owner))
        assertFalse(isSettingsContainerBoundary(true, listOf(BiliPaiNavKey.Space(456L), target), target, owner))
        assertFalse(isSettingsContainerBoundary(true, listOf(owner, target.copy(url = "https://mall.bilibili.com/item/2")), target, owner))
        assertFalse(isSettingsContainerBoundary(true, listOf(target), target, null))
    }

    @Test
    fun liveAreaIconReturnsOnlyToItsCapturedCategorySession() {
        val owner = BiliPaiNavKey.LiveArea
        val target = BiliPaiNavKey.LiveAreaDetail(2, 86, "英雄联盟", openId = 10L)
        assertTrue(isSettingsContainerBoundary(true, listOf(owner, target), target, owner))
        assertFalse(isSettingsContainerBoundary(false, listOf(owner, target), target, owner))
        assertFalse(isSettingsContainerBoundary(true, listOf(owner, target.copy(openId = 11L)), target, owner))
        assertFalse(isSettingsContainerBoundary(true, listOf(BiliPaiNavKey.LiveList, target), target, owner))
    }

    @Test
    fun navigationSpringPassesThroughLandingAndSettlesWithoutASecondImpulse() {
        val animation = TargetBasedAnimation(
            animationSpec = containerReturnSpringSpec(),
            typeConverter = Float.VectorConverter,
            initialValue = 1f,
            targetValue = 0f,
            initialVelocity = -1f,
        )
        for (origin in listOf(source, Rect(140f, 170f, 200f, 230f))) {
            var crossedEndpoint = false
            var minimumWidth = origin.width
            for (ms in 0..(animation.durationNanos / 1_000_000L).toInt()) {
                val remaining = animation.getValueFromNanos(ms * 1_000_000L)
                val frame = resolveSettingsContainerFrame(origin, page, remaining - 1f,
                    returning = true, springDriven = true)
                crossedEndpoint = crossedEndpoint || remaining < 0f
                minimumWidth = minOf(minimumWidth, frame.bounds.width)
                assertTrue(frame.bounds.width >= origin.width * 0.97f - 0.001f)
                assertTrue(frame.contentAlpha in 0f..1f)
                assertTrue(frame.cornerFraction in 0f..1f)
            }
            assertTrue(crossedEndpoint)
            assertTrue(minimumWidth < origin.width)
            val landed = resolveSettingsContainerFrame(origin, page,
                animation.getValueFromNanos(animation.durationNanos) - 1f,
                returning = true, springDriven = true)
            assertEquals(origin, landed.bounds)
        }
    }

    @Test
    fun liveCardsAndAvatarsReturnOnlyToThePageThatCapturedThem() {
        val room = BiliPaiNavKey.Live(roomId = "123", title = "直播", uname = "主播")
        assertTrue(isSettingsContainerBoundary(true, listOf(BiliPaiNavKey.MainHost, room), room, BiliPaiNavKey.MainHost))
        val followingStack = listOf(BiliPaiNavKey.MainHost, BiliPaiNavKey.LiveFollowing, room)
        assertTrue(isSettingsContainerBoundary(true, followingStack, room, BiliPaiNavKey.LiveFollowing))
        assertFalse(isSettingsContainerBoundary(true, followingStack, room, BiliPaiNavKey.MainHost))
        assertFalse(isSettingsContainerBoundary(true, followingStack, room.copy(title = "旧标题"), BiliPaiNavKey.LiveFollowing))
        assertFalse(isSettingsContainerBoundary(false, followingStack, room, BiliPaiNavKey.LiveFollowing))
    }

    @Test
    fun realtimeBlurOnlyAffectsCoveredBackgroundAndReversesWithNavigationDepth() {
        for (depth in listOf(-1f, -0.5f, 0f, Float.NaN, Float.POSITIVE_INFINITY)) {
            assertEquals(0f, resolveSettingsContainerBlurProgress(depth))
        }
        assertEquals(1f, resolveSettingsContainerBlurProgress(1f))
        assertEquals(1f, resolveSettingsContainerBlurProgress(2f))
        val enter = (0..10).map { resolveSettingsContainerBlurProgress(it / 10f) }
        val leave = (10 downTo 0).map { resolveSettingsContainerBlurProgress(it / 10f) }
        assertEquals(enter.reversed(), leave)
        assertTrue(enter.zipWithNext().all { (previous, next) -> next >= previous })
    }

    @Test
    fun pushAndPopHaveExactRowAndPageEndpoints() {
        for (returning in listOf(false, true)) {
            val closed = resolveSettingsContainerFrame(source, page, -1f, returning)
            val open = resolveSettingsContainerFrame(source, page, 0f, returning)
            assertEquals(source, closed.bounds)
            assertEquals(0f, closed.contentAlpha)
            assertEquals(1f, closed.cornerFraction)
            assertEquals(page, open.bounds)
            assertEquals(1f, open.contentAlpha)
            assertEquals(0f, open.cornerFraction)
        }
    }

    @Test
    fun pushAndReturnUseDistinctContentFadeStages() {
        assertEquals(0f, resolveSettingsContainerFrame(source, page, -0.8f, false).contentAlpha, 0.0001f)
        assertEquals(0.5f, resolveSettingsContainerFrame(source, page, -0.7f, false).contentAlpha, 0.0001f)
        assertEquals(1f, resolveSettingsContainerFrame(source, page, -0.6f, false).contentAlpha, 0.0001f)
        assertEquals(0f, resolveSettingsContainerFrame(source, page, -0.4f, true).contentAlpha, 0.0001f)
        assertEquals(0.5f, resolveSettingsContainerFrame(source, page, -0.3f, true).contentAlpha, 0.0001f)
        assertEquals(1f, resolveSettingsContainerFrame(source, page, -0.2f, true).contentAlpha, 0.0001f)
    }

    @Test
    fun containerAlwaysGrowsAroundTheSourceWithoutOvershooting() {
        for (returning in listOf(false, true)) {
            var previous = source
            for (step in 0..100) {
                val frame = resolveSettingsContainerFrame(source, page, step / 100f - 1f, returning)
                assertTrue(frame.bounds.left <= previous.left + 0.001f)
                assertTrue(frame.bounds.top <= previous.top + 0.001f)
                assertTrue(frame.bounds.right >= previous.right - 0.001f)
                assertTrue(frame.bounds.bottom >= previous.bottom - 0.001f)
                assertTrue(frame.contentAlpha in 0f..1f)
                assertTrue(frame.cornerFraction in 0f..1f)
                previous = frame.bounds
            }
        }
    }

    @Test
    fun settleOvershootCannotEscapeTheRowOrPageBounds() {
        assertEquals(source, resolveSettingsContainerFrame(source, page, -1.2f, false).bounds)
        assertEquals(page, resolveSettingsContainerFrame(source, page, 0.2f, true).bounds)
    }

    @Test
    fun onlyTheCapturedParentBoundaryMayExpand() {
        val target = BiliPaiNavKey.AppearanceSettings
        val owner = BiliPaiNavKey.Settings
        val stack = listOf(BiliPaiNavKey.MainHost, owner, target)
        assertTrue(isSettingsContainerBoundary(true, stack, target, owner))
        assertFalse(isSettingsContainerBoundary(false, stack, target, owner))
        assertFalse(isSettingsContainerBoundary(true, stack, target, null))
        assertFalse(isSettingsContainerBoundary(true, listOf(owner, BiliPaiNavKey.SettingsSearch, target), target, owner))
        assertFalse(isSettingsContainerBoundary(true, listOf(target), target, owner))
        assertFalse(isSettingsContainerBoundary(true, listOf(owner), target, owner))
    }

    @Test
    fun relatedVideoDetailSupportsSharedContainerTransitionFromParentDetail() {
        val parent = BiliPaiNavKey.VideoDetail(bvid = "BV_PARENT", openId = 1L)
        val child = BiliPaiNavKey.VideoDetail(bvid = "BV_CHILD", openId = 2L)
        assertTrue(supportsNavigationSharedContainer(target = child, owner = parent))
        assertTrue(isSettingsContainerBoundary(true, listOf(BiliPaiNavKey.MainHost, parent, child), child, parent))
        assertFalse(isSettingsContainerBoundary(true, listOf(BiliPaiNavKey.MainHost, parent, child), child, BiliPaiNavKey.MainHost))
    }

    @Test
    fun deterministicSharedContainerInterpolatesBottomRightCardWithoutScaleOrPositionDrift() {
        val card = Rect(520f, 1600f, 1040f, 2240f)
        val w = 1080f
        val h = 2400f

        val closed = resolveDeterministicSharedContainerGeometry(
            source = card,
            destinationWidth = w,
            destinationHeight = h,
            open = 0f,
            scaleDestinationToWidth = true,
        )
        assertEquals(card.left, closed.translationX, 0.001f)
        assertEquals(card.top, closed.translationY, 0.001f)
        assertEquals(card.width / w, closed.outerScaleX, 0.001f)
        assertEquals(card.height / h, closed.outerScaleY, 0.001f)
        // Net content scale stays uniform width-fit (outerScaleX on both axes).
        assertEquals(closed.outerScaleX, closed.outerScaleX * closed.innerScaleX, 0.001f)
        assertEquals(closed.outerScaleX, closed.outerScaleY * closed.innerScaleY, 0.001f)

        val opened = resolveDeterministicSharedContainerGeometry(
            source = card,
            destinationWidth = w,
            destinationHeight = h,
            open = 1f,
            scaleDestinationToWidth = true,
        )
        assertEquals(0f, opened.translationX, 0.001f)
        assertEquals(0f, opened.translationY, 0.001f)
        assertEquals(1f, opened.outerScaleX, 0.001f)
        assertEquals(1f, opened.outerScaleY, 0.001f)

        // Early predictive back (open = 0.85) moves smoothly without jumping to card topLeft at 1.0x.
        val earlyBack = resolveDeterministicSharedContainerGeometry(
            source = card,
            destinationWidth = w,
            destinationHeight = h,
            open = 0.85f,
            scaleDestinationToWidth = true,
        )
        assertEquals(card.left * 0.15f, earlyBack.translationX, 0.001f)
        assertEquals(card.top * 0.15f, earlyBack.translationY, 0.001f)
        assertTrue(earlyBack.outerScaleX < 1f && earlyBack.outerScaleX > closed.outerScaleX)
        assertTrue(earlyBack.outerScaleY < 1f && earlyBack.outerScaleY > closed.outerScaleY)
    }

    @Test
    fun deterministicSharedContainerAlphaIsReversibleAndHandsOffCleanlyToSourceCard() {
        val frameZeroOpen = resolveDeterministicSharedContainerAlpha(open = 0f, returning = false)
        assertEquals(0f, frameZeroOpen.containerAlpha, 0.001f)
        assertEquals(0f, frameZeroOpen.contentAlpha, 0.001f)
        assertEquals(1f, frameZeroOpen.sourceOverlayAlpha, 0.001f)
        assertFalse(frameZeroOpen.sourceCardHidden)

        // 首帧源快照层尚未完成录制时，容器必须保持完全透明，避免把未加载的黑屏详情页直接盖在原卡片上。
        val frameZeroOpenWithoutOverlay = resolveDeterministicSharedContainerAlpha(
            open = 0f,
            returning = false,
            hasSourceOverlay = false,
        )
        assertEquals(0f, frameZeroOpenWithoutOverlay.containerAlpha, 0.001f)
        assertFalse(frameZeroOpenWithoutOverlay.sourceCardHidden)

        val earlyOpenWithoutOverlay = resolveDeterministicSharedContainerAlpha(
            open = 0.07f,
            returning = false,
            hasSourceOverlay = false,
        )
        assertTrue(earlyOpenWithoutOverlay.containerAlpha in 0.05f..0.95f)
        assertFalse(earlyOpenWithoutOverlay.sourceCardHidden)

        val settledOpenWithoutOverlay = resolveDeterministicSharedContainerAlpha(
            open = 0.2f,
            returning = false,
            hasSourceOverlay = false,
        )
        assertEquals(1f, settledOpenWithoutOverlay.containerAlpha, 0.001f)
        assertTrue(settledOpenWithoutOverlay.sourceCardHidden)

        val earlyOpen = resolveDeterministicSharedContainerAlpha(open = 0.15f, returning = false)
        assertEquals(1f, earlyOpen.containerAlpha, 0.001f)
        assertEquals(0f, earlyOpen.contentAlpha, 0.001f)
        assertEquals(1f, earlyOpen.sourceOverlayAlpha, 0.001f)
        assertTrue(earlyOpen.sourceCardHidden)

        val midOpen = resolveDeterministicSharedContainerAlpha(open = 0.36f, returning = false)
        assertEquals(0.5f, midOpen.contentAlpha, 0.001f)
        assertEquals(0.5f, midOpen.sourceOverlayAlpha, 0.001f)

        val earlyReturn = resolveDeterministicSharedContainerAlpha(open = 0.55f, returning = true)
        assertEquals(1f, earlyReturn.containerAlpha, 0.001f)
        assertEquals(1f, earlyReturn.contentAlpha, 0.001f)
        assertEquals(0f, earlyReturn.sourceOverlayAlpha, 0.001f)
        assertTrue(earlyReturn.sourceCardHidden)

        val midReturn = resolveDeterministicSharedContainerAlpha(open = 0.33f, returning = true)
        assertEquals(0.5f, midReturn.contentAlpha, 0.001f)
        assertEquals(0.5f, midReturn.sourceOverlayAlpha, 0.001f)

        val lateReturn = resolveDeterministicSharedContainerAlpha(open = 0.12f, returning = true)
        assertEquals(1f, lateReturn.containerAlpha, 0.001f)
        assertEquals(0f, lateReturn.contentAlpha, 0.001f)
        assertEquals(1f, lateReturn.sourceOverlayAlpha, 0.001f)
        assertTrue(lateReturn.sourceCardHidden)

        val landedReturn = resolveDeterministicSharedContainerAlpha(open = 0f, returning = true)
        assertEquals(0f, landedReturn.containerAlpha, 0.001f)
        assertEquals(1f, landedReturn.sourceOverlayAlpha, 0.001f)
        assertFalse(landedReturn.sourceCardHidden)

        val cancelledReturn = resolveDeterministicSharedContainerAlpha(open = 1f, returning = true)
        assertEquals(1f, cancelledReturn.containerAlpha, 0.001f)
        assertEquals(1f, cancelledReturn.contentAlpha, 0.001f)
        assertEquals(0f, cancelledReturn.sourceOverlayAlpha, 0.001f)
    }

    @Test
    fun coveredParentEntryDoesNotMorphWhileChildEntryTransitions() {
        assertFalse(
            isDeterministicSharedContainerMorphing(
                relativeDepth = 0.4f,
                isRunning = true,
                isRemoving = false,
                gestureActive = true,
            ),
        )
        assertTrue(
            isDeterministicSharedContainerMorphing(
                relativeDepth = -0.2f,
                isRunning = true,
                isRemoving = false,
                gestureActive = true,
            ),
        )
    }

    @Test
    fun validatedSharedSourceRectRejectsOffscreenAndCrossOrientationFallback() {
        val portraitHost = IntSize(1080, 2400)
        val landscapeHost = IntSize(2400, 1080)
        val portraitCard = Rect(520f, 1600f, 1040f, 2240f)
        val shiftedCard = Rect(520f, 1480f, 1040f, 2120f)

        assertEquals(
            shiftedCard,
            resolveValidatedSharedSourceRectInHost(
                liveRect = shiftedCard,
                capturedRect = portraitCard,
                capturedHostSize = portraitHost,
                currentHostSize = portraitHost,
            ),
        )
        assertNull(
            resolveValidatedSharedSourceRectInHost(
                liveRect = Rect(520f, 2500f, 1040f, 3140f),
                capturedRect = portraitCard,
                capturedHostSize = portraitHost,
                currentHostSize = portraitHost,
            ),
        )
        assertNull(
            resolveValidatedSharedSourceRectInHost(
                liveRect = null,
                capturedRect = portraitCard,
                capturedHostSize = portraitHost,
                currentHostSize = landscapeHost,
            ),
        )
        assertEquals(
            portraitCard,
            resolveValidatedSharedSourceRectInHost(
                liveRect = null,
                capturedRect = portraitCard,
                capturedHostSize = portraitHost,
                currentHostSize = portraitHost,
            ),
        )
    }

    @Test
    fun settingsRowPushedPastViewportEdgeByParentDepthZoomRemainsAvailable() {
        val hostSize = IntSize(1080, 2400)
        val rowSize = IntSize(1000, 140)
        // 静止时紧贴底部安全区内的设置行，在父页 1.10x 中心放大后会被推到 bottom > 2400。
        val restingRect = Rect(40f, 2240f, 1040f, 2380f)
        val zoomedClippedBoundsInRoot = Rect(0f, 2344f, 1080f, 2400f)

        assertTrue(
            isSettingsSharedContainerAvailableInHost(
                boundsInRoot = zoomedClippedBoundsInRoot,
                rowSize = rowSize,
                hostOrigin = Offset.Zero,
                hostSize = hostSize,
                allowPartial = false,
                unscaledRestingRectInHost = restingRect,
                isParentZoomed = true,
            ),
        )
        // 静止态下真正滚出边界被裁切的设置行仍不可用。
        assertFalse(
            isSettingsSharedContainerAvailableInHost(
                boundsInRoot = zoomedClippedBoundsInRoot,
                rowSize = rowSize,
                hostOrigin = Offset.Zero,
                hostSize = hostSize,
                allowPartial = false,
                unscaledRestingRectInHost = null,
                isParentZoomed = false,
            ),
        )
        // 即使在放大态，反算后的静止位置已经滚出屏幕外时仍不可用。
        assertFalse(
            isSettingsSharedContainerAvailableInHost(
                boundsInRoot = zoomedClippedBoundsInRoot,
                rowSize = rowSize,
                hostOrigin = Offset.Zero,
                hostSize = hostSize,
                allowPartial = false,
                unscaledRestingRectInHost = Rect(40f, 2450f, 1040f, 2590f),
                isParentZoomed = true,
            ),
        )
    }

    @Test
    fun cardContainerCornersInterpolateAsymmetricWindowEdgesAndScaleStiffnessForLargeScreens() {
        val railWindow = WindowCornerRadii(
            topLeft = 0f,
            topRight = 28f,
            bottomRight = 28f,
            bottomLeft = 0f,
        )
        val start = resolveSettingsContainerCornerRadii(
            sourceTopRadius = 16f,
            sourceBottomRadius = 12f,
            destinationCorners = railWindow,
            cornerFraction = 1f,
            boundsWidth = 400f,
            boundsHeight = 300f,
        )
        assertEquals(WindowCornerRadii(16f, 16f, 12f, 12f), start)

        val mid = resolveSettingsContainerCornerRadii(
            sourceTopRadius = 16f,
            sourceBottomRadius = 12f,
            destinationCorners = railWindow,
            cornerFraction = 0.5f,
            boundsWidth = 800f,
            boundsHeight = 600f,
        )
        assertEquals(WindowCornerRadii(8f, 22f, 20f, 6f), mid)

        val end = resolveSettingsContainerCornerRadii(
            sourceTopRadius = 16f,
            sourceBottomRadius = 12f,
            destinationCorners = railWindow,
            cornerFraction = 0f,
            boundsWidth = 1200f,
            boundsHeight = 800f,
        )
        assertEquals(railWindow, end)

        assertEquals(500f, resolveScaledContainerSpringStiffness(500f, 1f), 0.001f)
        val tabletStiffness = resolveScaledContainerSpringStiffness(500f, 1.15f)
        assertTrue(tabletStiffness < 500f)
        assertEquals(500f / (1.15f * 1.15f), tabletStiffness, 0.001f)
        assertEquals(500f, resolveScaledContainerSpringStiffness(500f, Float.NaN), 0.001f)
    }
}
