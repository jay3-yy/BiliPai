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
import com.android.purebilibili.core.ui.adaptive.MotionTier
import com.android.purebilibili.core.ui.transition.VideoCardSharedIdentity
import com.android.purebilibili.core.ui.transition.VideoCardSourceLayout
import com.android.purebilibili.feature.settings.SettingsSharedContainerOrigin
import com.android.purebilibili.feature.settings.SettingsSharedContainerSources
import com.android.purebilibili.feature.settings.isSettingsSharedContainerAvailableInHost
import com.android.purebilibili.feature.settings.resolveNormalizedCoverFractionInCard
import com.android.purebilibili.feature.settings.resolveSourceBiasedDepthPivot
import com.android.purebilibili.feature.settings.resolveValidatedSharedSourceRectInHost
import com.android.purebilibili.feature.settings.restingSharedSourceRect
import com.android.purebilibili.feature.settings.pressedSharedSourceRect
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
    @Test
    fun glassBackingThinsOnlyNearSourceAndRecoversBeforeHandoff() {
        fun opacity(p: Float) = sharedContainerBackingOpacity(p, true, false, MotionTier.Normal)
        assertEquals(1f, opacity(SHARED_CONTAINER_LANDING_TRIGGER_OPEN))
        assertTrue(opacity(0.14f) < opacity(0.07f))
        assertEquals(1f, opacity(0.5f))
        assertEquals(1f, sharedContainerBackingOpacity(0.14f, false, false, MotionTier.Normal))
        assertEquals(1f, sharedContainerBackingOpacity(0.14f, true, true, MotionTier.Normal))
        assertEquals(1f, sharedContainerBackingOpacity(0.14f, true, false, MotionTier.Reduced))
    }

    @Test
    fun programmaticLandingGetsMomentumWithoutChangingGestureVelocity() {
        assertTrue(navigationLandingVelocity(NavSettlePhase.Programmatic, 0f) > 0f)
        assertEquals(0f, navigationLandingVelocity(NavSettlePhase.Commit, 0f))
        assertEquals(-2.5f, navigationLandingVelocity(NavSettlePhase.Commit, -2.5f))
        assertEquals(0f, navigationLandingVelocity(NavSettlePhase.Cancel, 0f))
    }

    @Test
    fun actionsSharpenContinuouslyAsDestinationOpens() {
        assertEquals(0f, topBarActionClarity(0.4f))
        assertTrue(topBarActionClarity(0.6f) < topBarActionClarity(0.8f))
        assertEquals(1f, topBarActionClarity(1f))
    }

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
        // 顶部有 12dp 起始圆角走线性插值；底部 0dp 起始在离组浮起后迅速圆化到悬浮圆角（受目标角上限约束）。
        assertEquals(listOf(36f, 40f, 36f, 32f), halfway)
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
        assertFalse(afterCapture.useSourceSnapshot)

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
    fun layeredCoverDoesNotReappearAfterMissingItsEarlierHandoff() {
        val origin = SettingsSharedContainerOrigin(BiliPaiNavKey.MainHost, Color.Black)
        origin.coverFractionInSource = Rect(0f, 0f, 1f, 0.7f)
        val bounds = openedBounds(origin)
        val size = IntSize(400, 900)
        val preview = containerScope(size, -0.5f, null)
        assertFalse(bounds.resolveAlphas(preview, 0.5f, false).useSourceSnapshot)
        assertFalse(bounds.resolveAlphas(preview, 0.45f, true).useSourceSnapshot)
        assertFalse(bounds.resolveAlphas(containerScope(size, -0.5f, NavSettlePhase.Cancel), 0.5f, true).useSourceSnapshot)
        bounds.resolveAlphas(containerScope(size, 0f, null, gestureActive = false), 1f, true)
        assertTrue(bounds.resolveAlphas(preview, 0.5f, true).useSourceSnapshot)
    }

    @Test
    fun shortCancelAndRegrabKeepTheLastVisibleOffset() {
        val state = SharedContainerDragState()
        fun sample(progress: Float, open: Float, phase: NavSettlePhase?, y: Float = 600f) =
            state.sample(NavGesture(progress, NavSwipeEdge.Left, y, 400f), phase, open, 400f, 900f, 1f, false)

        val held = sample(0.02f, 0.98f, null)
        assertTrue(held.translationY > 0f)
        assertEquals(held, sample(0.02f, 0.98f, NavSettlePhase.Cancel))
        val restoring = sample(0.02f, 0.99f, NavSettlePhase.Cancel)
        assertTrue(restoring.translationY in 0f..held.translationY)
        assertEquals(restoring, sample(0f, 0.99f, null, 400f))
        val secondRelease = sample(0.04f, 0.95f, null)
        assertEquals(secondRelease, sample(0.04f, 0.95f, NavSettlePhase.Commit))
        assertEquals(SharedContainerGestureDragOffset(), sample(0.04f, 0f, NavSettlePhase.Commit))
    }

    @Test
    fun committingDuringEntryUsesActualDepthRatherThanFingerTravel() {
        val state = SharedContainerDragState()
        val gesture = NavGesture(0.1f, NavSwipeEdge.Left, 550f, 450f)
        fun sample(phase: NavSettlePhase?, open: Float) = state.sample(
            gesture, phase, open, 400f, 900f, 1f, false,
        )
        assertEquals(sample(null, 0.35f), sample(NavSettlePhase.Commit, 0.35f))
        assertEquals(SharedContainerGestureDragOffset(), sample(NavSettlePhase.Commit, 0f))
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
        // 展开 0.22..0.50 平滑切入（中点 open=0.36 即 depth=-0.64）；
        // 返回 0.45..0.75 平滑切出（中点 open=0.60 即 depth=-0.40）。
        assertEquals(0f, resolveSettingsContainerFrame(source, page, -0.78f, false).contentAlpha, 0.0001f)
        assertEquals(0.5f, resolveSettingsContainerFrame(source, page, -0.64f, false).contentAlpha, 0.0001f)
        assertEquals(1f, resolveSettingsContainerFrame(source, page, -0.50f, false).contentAlpha, 0.0001f)
        assertEquals(0f, resolveSettingsContainerFrame(source, page, -0.55f, true).contentAlpha, 0.0001f)
        assertEquals(0.5f, resolveSettingsContainerFrame(source, page, -0.40f, true).contentAlpha, 0.0001f)
        assertEquals(1f, resolveSettingsContainerFrame(source, page, -0.25f, true).contentAlpha, 0.0001f)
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
                relativeDepth = 0.25f, isRunning = true, isRemoving = true, gestureActive = true,
            ),
        )
        assertTrue(
            isDeterministicSharedContainerMorphing(
                relativeDepth = -0.25f, isRunning = true, isRemoving = true, gestureActive = true,
            ),
        )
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

    @Test
    fun landingImpulseDispatchesOnceOnCommittedReturnNearSlotAndNeverOnCancelOrUnavailableSource() {
        assertTrue(
            shouldDispatchSharedContainerLandingImpulse(
                openFraction = 0.02f,
                hasOpened = true,
                isRemoving = true,
                settlePhase = NavSettlePhase.Commit,
                gestureActive = true,
                sourceAvailable = true,
                alreadyDispatched = false,
            ),
        )
        assertTrue(
            shouldDispatchSharedContainerLandingImpulse(
                openFraction = 0.02f,
                hasOpened = true,
                isRemoving = true,
                settlePhase = NavSettlePhase.Programmatic,
                gestureActive = false,
                sourceAvailable = true,
                alreadyDispatched = false,
            ),
        )
        // 仍在飞行减速段（open=0.06 > 0.025）不提前在飞行壳下空转落位弹簧。
        assertFalse(
            shouldDispatchSharedContainerLandingImpulse(
                openFraction = 0.06f,
                hasOpened = true,
                isRemoving = true,
                settlePhase = NavSettlePhase.Commit,
                gestureActive = true,
                sourceAvailable = true,
                alreadyDispatched = false,
            ),
        )
        // 仍在高位收缩途中不提前触发。
        assertFalse(
            shouldDispatchSharedContainerLandingImpulse(
                openFraction = 0.30f,
                hasOpened = true,
                isRemoving = true,
                settlePhase = NavSettlePhase.Commit,
                gestureActive = true,
                sourceAvailable = true,
                alreadyDispatched = false,
            ),
        )
        // 临界阻尼单调落位：飞行壳与真实卡片在 t = 0.001f 唯一交接，不存在 0.001..0 死区反复切换闪烁。
        val nearZeroReturn = resolveDeterministicSharedContainerAlpha(
            open = 0.02f,
            returning = true,
            hasSourceOverlay = true,
            committedReturn = true,
        )
        assertEquals(1f, nearZeroReturn.containerAlpha, 0.001f)
        assertTrue(nearZeroReturn.sourceCardHidden)
        val almostLanded = resolveDeterministicSharedContainerAlpha(
            open = 0.002f,
            returning = true,
            hasSourceOverlay = true,
            committedReturn = true,
        )
        assertEquals(1f, almostLanded.containerAlpha, 0.001f)
        assertTrue(almostLanded.sourceCardHidden)
        val handoffBoundary = resolveDeterministicSharedContainerAlpha(
            open = 0.0008f,
            returning = true,
            hasSourceOverlay = true,
            committedReturn = true,
        )
        assertEquals(0f, handoffBoundary.containerAlpha, 0.001f)
        assertFalse(handoffBoundary.sourceCardHidden)
        val settledAtRest = resolveDeterministicSharedContainerAlpha(
            open = 0f,
            returning = true,
            hasSourceOverlay = true,
            committedReturn = true,
        )
        assertEquals(0f, settledAtRest.containerAlpha, 0.001f)
        assertFalse(settledAtRest.sourceCardHidden)

        // 确定性共享容器不保留越界弹簧过冲，避免 NavDisplay 重建父页转场修饰符与卸载帧空洞。
        val sharedTransition = SettingsSharedContainerTransition(
            origin = SettingsSharedContainerOrigin(BiliPaiNavKey.Home, Color.Black),
            pageColor = { Color.Black },
            realtimeBlurEnabled = false,
            blurMotionTier = { MotionTier.Normal },
            navigationControlFallback = true,
        )
        assertFalse(sharedTransition.retainsSpringOvershoot)

        // 常见上下卡与左右卡的信息区直接用正向矩形裁切，不依赖 ClipOp.Difference。
        val stackedInfo = resolveSimpleVideoCardInfoRect(
            coverFraction = Rect(0f, 0f, 1f, 0.62f),
            layerWidth = 500f,
            layerHeight = 400f,
        )
        assertEquals(Rect(0f, 248f, 500f, 400f), stackedInfo)
        val sideBySideInfo = resolveSimpleVideoCardInfoRect(
            coverFraction = Rect(0f, 0f, 0.42f, 1f),
            layerWidth = 1000f,
            layerHeight = 300f,
        )
        assertEquals(Rect(420f, 0f, 1000f, 300f), sideBySideInfo)
        assertNull(
            resolveSimpleVideoCardInfoRect(
                coverFraction = Rect(0.1f, 0.1f, 0.9f, 0.7f),
                layerWidth = 500f,
                layerHeight = 400f,
            ),
        )
        // 预测返回取消或仍在手指拖动中不触发。
        assertFalse(
            shouldDispatchSharedContainerLandingImpulse(
                openFraction = 0.04f,
                hasOpened = true,
                isRemoving = false,
                settlePhase = NavSettlePhase.Cancel,
                gestureActive = true,
                sourceAvailable = true,
                alreadyDispatched = false,
            ),
        )
        assertFalse(
            shouldDispatchSharedContainerLandingImpulse(
                openFraction = 0.04f,
                hasOpened = true,
                isRemoving = false,
                settlePhase = null,
                gestureActive = true,
                sourceAvailable = true,
                alreadyDispatched = false,
            ),
        )
        // 来源失效或已派发过不重复触发。
        assertFalse(
            shouldDispatchSharedContainerLandingImpulse(
                openFraction = 0.02f,
                hasOpened = true,
                isRemoving = true,
                settlePhase = NavSettlePhase.Commit,
                gestureActive = false,
                sourceAvailable = false,
                alreadyDispatched = false,
            ),
        )
        assertFalse(
            shouldDispatchSharedContainerLandingImpulse(
                openFraction = 0.02f,
                hasOpened = true,
                isRemoving = true,
                settlePhase = NavSettlePhase.Commit,
                gestureActive = false,
                sourceAvailable = true,
                alreadyDispatched = true,
            ),
        )
    }

    @Test
    fun predictiveBackGestureDragOffsetClampsFollowAndDecaysToExactZeroOnCommitAndCancel() {
        val leftDragDown = NavGesture(
            progress = 0.35f,
            swipeEdge = NavSwipeEdge.Left,
            touchY = 1400f,
            initialTouchY = 900f,
        )
        val rightDragDown = NavGesture(
            progress = 0.35f,
            swipeEdge = NavSwipeEdge.Right,
            touchY = 1400f,
            initialTouchY = 900f,
        )
        val heldLeft = resolveSharedContainerGestureOffset(
            gesture = leftDragDown,
            settlePhase = null,
            openFraction = 0.65f,
            hostWidthPx = 1080f,
            hostHeightPx = 2400f,
            density = 3f,
        )
        val heldRight = resolveSharedContainerGestureOffset(
            gesture = rightDragDown,
            settlePhase = null,
            openFraction = 0.65f,
            hostWidthPx = 1080f,
            hostHeightPx = 2400f,
            density = 3f,
        )
        assertTrue(heldLeft.translationY > 0f && heldLeft.translationY <= 66f)
        assertTrue(heldLeft.translationX > 0f && heldLeft.translationX <= 30f)
        assertTrue(heldLeft.rotationZ > 0f && heldLeft.rotationZ <= 1.2f)
        assertEquals(-heldLeft.translationX, heldRight.translationX, 0.001f)
        assertEquals(-heldLeft.rotationZ, heldRight.rotationZ, 0.001f)

        // 松手瞬间与拖动末帧 C¹ 连续无跳变。
        val commitStart = resolveSharedContainerGestureOffset(
            gesture = leftDragDown,
            settlePhase = NavSettlePhase.Commit,
            openFraction = 0.65f,
            hostWidthPx = 1080f,
            hostHeightPx = 2400f,
            density = 3f,
        )
        val cancelStart = resolveSharedContainerGestureOffset(
            gesture = leftDragDown,
            settlePhase = NavSettlePhase.Cancel,
            openFraction = 0.65f,
            hostWidthPx = 1080f,
            hostHeightPx = 2400f,
            density = 3f,
        )
        assertEquals(heldLeft, commitStart)
        assertEquals(heldLeft, cancelStart)

        // 提交落槽与取消回正终点严格归零，避免落位偏移或残留倾角。
        val landedCommit = resolveSharedContainerGestureOffset(
            gesture = leftDragDown,
            settlePhase = NavSettlePhase.Commit,
            openFraction = 0f,
            hostWidthPx = 1080f,
            hostHeightPx = 2400f,
            density = 3f,
        )
        val restoredCancel = resolveSharedContainerGestureOffset(
            gesture = leftDragDown,
            settlePhase = NavSettlePhase.Cancel,
            openFraction = 1f,
            hostWidthPx = 1080f,
            hostHeightPx = 2400f,
            density = 3f,
        )
        assertEquals(SharedContainerGestureDragOffset(), landedCommit)
        assertEquals(SharedContainerGestureDragOffset(), restoredCancel)

        // 减少动态效果下严格归零。
        assertEquals(
            SharedContainerGestureDragOffset(),
            resolveSharedContainerGestureOffset(
                gesture = leftDragDown,
                settlePhase = null,
                openFraction = 0.65f,
                hostWidthPx = 1080f,
                hostHeightPx = 2400f,
                density = 3f,
                reducedMotion = true,
            ),
        )
    }

    @Test
    fun dualAxisStaggerAppliesOnlyToFlatNonVideoCapsulesAndHitsExactEndpoints() {
        val searchCapsule = Rect(48f, 120f, 1032f, 240f) // 984 x 120, aspect 8.2
        val singleColumnVideoCard = Rect(40f, 300f, 1040f, 640f) // 1000 x 340, aspect 2.94
        val gridVideoCard = Rect(520f, 1600f, 1040f, 2240f)

        assertTrue(shouldStaggerSharedContainerAxes(searchCapsule, isVideoMediaCard = false))
        assertFalse(shouldStaggerSharedContainerAxes(singleColumnVideoCard, isVideoMediaCard = true))
        assertFalse(shouldStaggerSharedContainerAxes(gridVideoCard, isVideoMediaCard = false))

        val midOpen = resolveSharedContainerAxisProgress(open = 0.5f, returning = false, staggerAxes = true)
        assertTrue(midOpen.x > midOpen.y, "Opening capsule should expand horizontally ahead of vertical")
        val midReturn = resolveSharedContainerAxisProgress(open = 0.5f, returning = true, staggerAxes = true)
        assertTrue(midReturn.y < midReturn.x, "Returning capsule should pull vertical closer to slot ahead of horizontal")

        val closed = resolveDeterministicSharedContainerGeometry(
            source = searchCapsule,
            destinationWidth = 1080f,
            destinationHeight = 2400f,
            open = 0f,
            scaleDestinationToWidth = true,
            returning = false,
            staggerAxes = true,
        )
        val opened = resolveDeterministicSharedContainerGeometry(
            source = searchCapsule,
            destinationWidth = 1080f,
            destinationHeight = 2400f,
            open = 1f,
            scaleDestinationToWidth = true,
            returning = true,
            staggerAxes = true,
        )
        assertEquals(searchCapsule.left, closed.translationX, 0.001f)
        assertEquals(searchCapsule.top, closed.translationY, 0.001f)
        assertEquals(0f, opened.translationX, 0.001f)
        assertEquals(0f, opened.translationY, 0.001f)
        assertEquals(1f, opened.outerScaleX, 0.001f)
        assertEquals(1f, opened.outerScaleY, 0.001f)
    }

    @Test
    fun sourceBiasedDepthPivotAndUnscaledRectRoundTripAccurately() {
        val hostSize = IntSize(1080, 2400)
        val hostOrigin = Offset(24f, 60f)
        val bottomRightCard = Rect(600f, 1800f, 1040f, 2280f)
        val pivot = resolveSourceBiasedDepthPivot(bottomRightCard, hostSize)
        assertTrue(pivot.x > 0.5f && pivot.x <= 0.75f)
        assertTrue(pivot.y > 0.5f && pivot.y <= 0.75f)

        // 模拟父页围绕偏置锚点放大 1.10x 后的根坐标系角点，反算应精确还原静止矩形。
        val zoom = 1.10f
        val pivotRootX = hostOrigin.x + hostSize.width * pivot.x
        val pivotRootY = hostOrigin.y + hostSize.height * pivot.y
        val restingCenterRootX = hostOrigin.x + bottomRightCard.center.x
        val restingCenterRootY = hostOrigin.y + bottomRightCard.center.y
        val zoomedCenterX = pivotRootX + (restingCenterRootX - pivotRootX) * zoom
        val zoomedCenterY = pivotRootY + (restingCenterRootY - pivotRootY) * zoom
        val halfW = bottomRightCard.width * zoom * 0.5f
        val halfH = bottomRightCard.height * zoom * 0.5f
        val recovered = restingSharedSourceRect(
            p0 = Offset(zoomedCenterX - halfW, zoomedCenterY - halfH),
            p1 = Offset(zoomedCenterX + halfW, zoomedCenterY + halfH),
            width = bottomRightCard.width,
            height = bottomRightCard.height,
            hostOrigin = hostOrigin,
            hostSize = hostSize,
            pivotFraction = pivot,
        )
        assertEquals(bottomRightCard.left, recovered.left, 0.01f)
        assertEquals(bottomRightCard.top, recovered.top, 0.01f)
        assertEquals(bottomRightCard.right, recovered.right, 0.01f)
        assertEquals(bottomRightCard.bottom, recovered.bottom, 0.01f)
    }

    @Test
    fun sharedContainerGlassRimAlphaStrictlyRespectsGlassSwitchAndVisualGuard() {
        assertEquals(
            0f,
            resolveSharedContainerGlassRimAlpha(
                open = 0.5f,
                liquidGlassEnabled = false,
                lowBlurBudget = false,
                motionTier = MotionTier.Normal,
            ),
        )
        assertEquals(
            0f,
            resolveSharedContainerGlassRimAlpha(
                open = 0.5f,
                liquidGlassEnabled = true,
                lowBlurBudget = true,
                motionTier = MotionTier.Normal,
            ),
        )
        assertEquals(
            0f,
            resolveSharedContainerGlassRimAlpha(
                open = 0.5f,
                liquidGlassEnabled = true,
                lowBlurBudget = false,
                motionTier = MotionTier.Reduced,
            ),
        )
        assertEquals(
            0f,
            resolveSharedContainerGlassRimAlpha(
                open = 0.03f,
                liquidGlassEnabled = true,
                lowBlurBudget = false,
                motionTier = MotionTier.Normal,
            ),
        )
        assertEquals(
            0f,
            resolveSharedContainerGlassRimAlpha(
                open = 0.97f,
                liquidGlassEnabled = true,
                lowBlurBudget = false,
                motionTier = MotionTier.Normal,
            ),
        )
        val peak = resolveSharedContainerGlassRimAlpha(
            open = 0.5f,
            liquidGlassEnabled = true,
            lowBlurBudget = false,
            motionTier = MotionTier.Normal,
        )
        assertEquals(0.26f, peak, 0.001f)
    }

    @Test
    fun normalizedCoverFractionExtractsStackedAndSideBySideCoverAndRejectsCoverOnly() {
        val stackedCard = Rect(40f, 200f, 520f, 680f) // 480 x 480
        val stackedCover = Rect(40f, 200f, 520f, 500f) // top 300/480 = 0.625
        val stackedFraction = resolveNormalizedCoverFractionInCard(
            cardBounds = stackedCard,
            coverBounds = stackedCover,
            sourceLayout = VideoCardSourceLayout.STACKED,
        )
        assertEquals(Rect(0f, 0f, 1f, 0.625f), stackedFraction)

        val horizontalCard = Rect(20f, 400f, 1020f, 660f) // 1000 x 260
        val horizontalCover = Rect(40f, 420f, 470f, 640f) // left 0.02..0.45
        val sideBySideFraction = resolveNormalizedCoverFractionInCard(
            cardBounds = horizontalCard,
            coverBounds = horizontalCover,
            sourceLayout = VideoCardSourceLayout.SIDE_BY_SIDE,
        )
        assertEquals(0.02f, sideBySideFraction!!.left, 0.001f)
        assertEquals(0.45f, sideBySideFraction.right, 0.001f)

        assertNull(
            resolveNormalizedCoverFractionInCard(
                cardBounds = stackedCard,
                coverBounds = stackedCard,
                sourceLayout = VideoCardSourceLayout.COVER_ONLY,
            ),
        )
        assertNull(
            resolveNormalizedCoverFractionInCard(
                cardBounds = stackedCard,
                coverBounds = stackedCard,
                sourceLayout = VideoCardSourceLayout.STACKED,
            ),
        )
    }

    @Test
    fun pressedCardOpensFromItsVisibleSizeButAlwaysReturnsToRest() {
        val rest = Rect(20f, 100f, 420f, 300f)
        val pressed = Rect(30f, 105f, 410f, 295f)
        assertEquals(pressed, pressedSharedSourceRect(rest, Offset(380f, 190f)))
        assertNull(pressedSharedSourceRect(rest, Offset(420f, 210f)))
        assertNull(pressedSharedSourceRect(rest, Offset(380f, 170f)))
        val origin = SettingsSharedContainerOrigin(BiliPaiNavKey.MainHost, Color.Black).apply {
            available = true
            capturedRectInHost = rest
            pressedRectInHost = pressed
            resolveSourceRectInHost = { rest }
        }
        val bounds = openedBounds(origin).apply { hasOpened = false }
        assertEquals(pressed, bounds.sourceRect(0f))
        val mid = bounds.sourceRect(0.1f)!!
        assertTrue(mid.width > pressed.width && mid.width < rest.width)
        assertEquals(mid, bounds.sourceRect(0.1f))
        val moved = rest.translate(Offset(0f, 32f))
        origin.resolveSourceRectInHost = { moved }
        assertEquals(moved.center, bounds.sourceRect(0.05f)!!.center)
        assertEquals(moved, bounds.sourceRect(0f))
        assertEquals(moved, bounds.sourceRect(1f))
        assertEquals(moved, bounds.sourceRect(0f))
        origin.available = false
        assertNull(bounds.sourceRect(0f))
    }

    @Test
    fun splitCoverNeverSweepsAcrossReadableMetadataOrDropsInsetPixels() {
        for (returning in listOf(false, true)) {
            for (step in 0..200) {
                val frame = resolveVideoCardLayeredOverlayFrame(step / 200f, returning, true, true)
                assertTrue(frame.infoAlpha == 0f || frame.coverHeroExpandProgress == 0f)
            }
        }
        assertNull(resolveSimpleVideoCardInfoRect(Rect(0.01f, 0f, 1f, 0.6f), 1000f, 400f))
        assertNull(resolveSimpleVideoCardInfoRect(Rect(0f, 0f, 0.4f, 0.99f), 1000f, 400f))
    }

    @Test
    fun videoCardLayeredOverlayFadesInfoEarlyOnOpenAndDelaysInfoReturnUntilNearSlot() {
        // 展开阶段：信息区在 0.22 前彻底退隐，封面保持 1.0 锁定至 0.28 再平滑交接给详情播放器。
        val earlyOpen = resolveVideoCardLayeredOverlayFrame(
            open = 0.22f,
            returning = false,
            hasCoverSplit = true,
            isSideBySide = false,
        )
        assertEquals(0f, earlyOpen.infoAlpha, 0.001f)
        assertEquals(1f, earlyOpen.coverAlpha, 0.001f)
        assertEquals(0f, earlyOpen.coverHeroExpandProgress, 0.001f)

        val midOpen = resolveVideoCardLayeredOverlayFrame(
            open = 0.41f,
            returning = false,
            hasCoverSplit = true,
            isSideBySide = true,
        )
        assertEquals(0f, midOpen.infoAlpha, 0.001f)
        assertEquals(0.5f, midOpen.coverAlpha, 0.001f)
        assertTrue(midOpen.coverHeroExpandProgress > 0.8f)

        // 横排卡片等封面收回左边后再显示文字。
        val highReturn = resolveVideoCardLayeredOverlayFrame(
            open = 0.35f,
            returning = true,
            hasCoverSplit = true,
            isSideBySide = true,
        )
        assertEquals(0f, highReturn.infoAlpha, 0.001f)
        assertTrue(highReturn.coverAlpha > 0.5f)
        assertTrue(highReturn.coverHeroExpandProgress > 0.6f)

        val nearSlotReturn = resolveVideoCardLayeredOverlayFrame(
            open = 0.11f,
            returning = true,
            hasCoverSplit = true,
            isSideBySide = true,
        )
        assertEquals(0.5f, nearSlotReturn.infoAlpha, 0.001f)
        assertEquals(1f, nearSlotReturn.coverAlpha, 0.001f)

        // 落地端点精确还原完整卡片状态。
        val landed = resolveVideoCardLayeredOverlayFrame(
            open = 0f,
            returning = true,
            hasCoverSplit = true,
            isSideBySide = true,
        )
        assertEquals(1f, landed.infoAlpha, 0.001f)
        assertEquals(1f, landed.coverAlpha, 0.001f)
        assertEquals(0f, landed.coverHeroExpandProgress, 0.001f)
    }

    @Test
    fun sideBySideVideoCardCoverExpandsAspectLockedToFullTopPlayerWidth() {
        val coverSrc = Rect(20f, 16f, 450f, 285f) // 430 x 269 (~16:10)
        val expectedAspect = coverSrc.width / coverSrc.height
        val containerWidth = 1080f
        val layerWidth = 1000f
        val outerScaleX = 0.94f
        val outerScaleY = 0.42f
        val uniformScaleX = containerWidth / layerWidth
        val uniformScaleY = (outerScaleX / outerScaleY) * uniformScaleX

        val start = resolveVideoCardCoverRectInContainer(
            coverSrc = coverSrc,
            containerWidth = containerWidth,
            outerScaleX = outerScaleX,
            outerScaleY = outerScaleY,
            uniformScaleX = uniformScaleX,
            uniformScaleY = uniformScaleY,
            heroExpandProgress = 0f,
        )
        assertEquals(coverSrc.left * uniformScaleX, start.left, 0.01f)
        assertEquals(coverSrc.top * uniformScaleY, start.top, 0.01f)

        val mid = resolveVideoCardCoverRectInContainer(
            coverSrc = coverSrc,
            containerWidth = containerWidth,
            outerScaleX = outerScaleX,
            outerScaleY = outerScaleY,
            uniformScaleX = uniformScaleX,
            uniformScaleY = uniformScaleY,
            heroExpandProgress = 0.5f,
        )
        val end = resolveVideoCardCoverRectInContainer(
            coverSrc = coverSrc,
            containerWidth = containerWidth,
            outerScaleX = outerScaleX,
            outerScaleY = outerScaleY,
            uniformScaleX = uniformScaleX,
            uniformScaleY = uniformScaleY,
            heroExpandProgress = 1f,
        )
        assertEquals(0f, end.left, 0.01f)
        assertEquals(0f, end.top, 0.01f)
        assertEquals(containerWidth, end.right, 0.01f)

        for (rect in listOf(start, mid, end)) {
            val screenAspect = (rect.width * outerScaleX) / (rect.height * outerScaleY)
            assertEquals(expectedAspect, screenAspect, 0.001f)
        }

        // 横屏/平板分栏窗口不触发横向卡满宽封面展开，避免封面竖向溢出窗口。
        assertTrue(isSideBySideHeroCoverExpandEligible(1080f, 2400f))
        assertFalse(isSideBySideHeroCoverExpandEligible(2400f, 1080f))
        assertFalse(isSideBySideHeroCoverExpandEligible(1200f, 1200f))
    }

    @Test
    fun wallpaperMorphFadesOriginBackingEarlyAndRoundsDetachedFlatCorners() {
        val originCard = Color.White.copy(alpha = 0.72f)
        // 壁纸目标页（Transparent）：起飞初段保留来源色，进入半屏展开前已平滑退清，避免出现大块空白乳白矩形。
        val atStart = resolveSettingsContainerBackingColor(originCard, Color.Transparent, open = 0f, returning = false)
        val midEnter = resolveSettingsContainerBackingColor(originCard, Color.Transparent, open = 0.25f, returning = false)
        val midReturn = resolveSettingsContainerBackingColor(originCard, Color.Transparent, open = 0.35f, returning = true)
        assertEquals(originCard.alpha, atStart.alpha, 0.001f)
        assertEquals(0f, midEnter.alpha, 0.001f)
        assertEquals(0f, midReturn.alpha, 0.001f)

        // 普通纯色页保持原有起点色 → 目标页色插值。
        val solidMid = resolveSettingsContainerBackingColor(
            originColor = Color.White,
            pageColor = Color(0xFF141416),
            open = 0.5f,
            returning = true,
        )
        assertEquals(1f, solidMid.alpha, 0.001f)

        // 组内中间条目（0px 起步）：静止时仍为 0px 贴合邻项，离组浮起后迅速圆化到悬浮卡片圆角，贴边分屏 0px 终点仍为 0px。
        assertEquals(0f, resolveDetachedContainerCornerRadiusPx(0f, 96f, open = 0f, floatingFloorPx = 54f), 0.01f)
        val lifted = resolveDetachedContainerCornerRadiusPx(0f, 96f, open = 0.14f, floatingFloorPx = 54f)
        assertEquals(54f, lifted, 0.01f)
        assertEquals(96f, resolveDetachedContainerCornerRadiusPx(0f, 96f, open = 1f, floatingFloorPx = 54f), 0.01f)
        assertEquals(0f, resolveDetachedContainerCornerRadiusPx(0f, 0f, open = 0.5f, floatingFloorPx = 54f), 0.01f)
        // 已有起点圆角的卡片保持线性插值。
        assertEquals(58f, resolveDetachedContainerCornerRadiusPx(20f, 96f, open = 0.5f, floatingFloorPx = 54f), 0.01f)
    }

    @Test
    fun centerPivotTranslationPreservesExactCardBoundsAndCentersRotation() {
        val card = Rect(520f, 1600f, 1040f, 2240f)
        val w = 1080f
        val h = 2400f
        val geometry = resolveDeterministicSharedContainerGeometry(
            source = card,
            destinationWidth = w,
            destinationHeight = h,
            open = 0.35f,
            scaleDestinationToWidth = true,
        )
        val drag = SharedContainerGestureDragOffset(translationX = 14f, translationY = -18f, rotationZ = 0.9f)
        val centerT = resolveSharedContainerCenterPivotTranslation(
            geometry = geometry,
            containerWidth = w,
            containerHeight = h,
            dragOffset = drag,
        )
        // 验证：绕 TransformOrigin.Center 缩放后叠加 centerT，在 rotationZ=0 时四角与左上角锚点完全重合。
        val scaledLeft = centerT.x + w * 0.5f * (1f - geometry.outerScaleX)
        val scaledTop = centerT.y + h * 0.5f * (1f - geometry.outerScaleY)
        val scaledRight = centerT.x + w * 0.5f * (1f + geometry.outerScaleX)
        val scaledBottom = centerT.y + h * 0.5f * (1f + geometry.outerScaleY)
        assertEquals(geometry.translationX + drag.translationX, scaledLeft, 0.01f)
        assertEquals(geometry.translationY + drag.translationY, scaledTop, 0.01f)
        assertEquals(geometry.translationX + drag.translationX + w * geometry.outerScaleX, scaledRight, 0.01f)
        assertEquals(geometry.translationY + drag.translationY + h * geometry.outerScaleY, scaledBottom, 0.01f)
    }

    @Test
    fun sharedContainerShadowAndFlatScreenCornersStaySmoothMidFlightAndZeroAtRest() {
        assertEquals(0f, resolveSharedContainerShadowElevationPx(0f, 3f, isVideoMediaCard = true), 0.001f)
        assertEquals(0f, resolveSharedContainerShadowElevationPx(1f, 3f, isVideoMediaCard = true), 0.001f)
        assertEquals(0f, resolveSharedContainerShadowElevationPx(0.5f, 3f, isVideoMediaCard = true, reducedMotion = true), 0.001f)
        val videoPeak = resolveSharedContainerShadowElevationPx(0.5f, 3f, isVideoMediaCard = true)
        val controlPeak = resolveSharedContainerShadowElevationPx(0.5f, 3f, isVideoMediaCard = false)
        assertEquals(36f, videoPeak, 0.01f)
        assertEquals(30f, controlPeak, 0.01f)

        // 直角屏（windowHasNoCorners=true）：两端严格回落至来源圆角与 0，中段保留柔和悬浮圆角。
        assertEquals(24f, resolveSharedContainerCornerRadiusPx(24f, 0f, open = 0f, floatingFloorPx = 54f, windowHasNoCorners = true), 0.01f)
        assertEquals(0f, resolveSharedContainerCornerRadiusPx(24f, 0f, open = 1f, floatingFloorPx = 54f, windowHasNoCorners = true), 0.01f)
        val flatMid = resolveSharedContainerCornerRadiusPx(0f, 0f, open = 0.5f, floatingFloorPx = 54f, windowHasNoCorners = true)
        assertTrue(flatMid > 30f)
        // 有物理圆角的分屏贴边角（windowHasNoCorners=false）：贴边 0px 仍保持 0px 不脱离分割线。
        assertEquals(0f, resolveSharedContainerCornerRadiusPx(0f, 0f, open = 0.5f, floatingFloorPx = 54f, windowHasNoCorners = false), 0.01f)
        // 自由跟手拖拽悬浮态：即使来源行是 0px 直角或拖远（open=0f），也始终保持至少悬浮圆角下限。
        assertEquals(54f, resolveSharedContainerCornerRadiusPx(0f, 80f, open = 0f, floatingFloorPx = 54f, windowHasNoCorners = false, freeDragActive = true), 0.01f)
        assertEquals(80f, resolveSharedContainerCornerRadiusPx(0f, 80f, open = 1f, floatingFloorPx = 54f, windowHasNoCorners = false, freeDragActive = true), 0.01f)
        assertEquals(67f, resolveSharedContainerCornerRadiusPx(0f, 80f, open = 0.5f, floatingFloorPx = 54f, windowHasNoCorners = false, freeDragActive = true), 0.01f)
        assertEquals(72f, resolveSharedContainerCornerRadiusPx(72f, 80f, open = 0f, floatingFloorPx = 54f, windowHasNoCorners = false, freeDragActive = true), 0.01f)
        assertEquals(54f, resolveSharedContainerCornerRadiusPx(0f, 0f, open = 0f, floatingFloorPx = 54f, windowHasNoCorners = true, freeDragActive = true), 0.01f)
    }

    @Test
    fun deterministicFrameCacheReusesSingleFrameLookupAndInvalidatesOnDepthChange() {
        val rest = Rect(40f, 200f, 520f, 680f)
        var resolveCalls = 0
        val origin = SettingsSharedContainerOrigin(BiliPaiNavKey.MainHost, Color.Black).apply {
            available = true
            capturedRectInHost = rest
            resolveSourceRectInHost = {
                resolveCalls += 1
                rest
            }
        }
        val scopeA = containerScope(IntSize(1080, 2400), depth = -0.5f, phase = null)
        val bounds = SettingsSharedContainerBounds(
            origin = origin,
            destinationZIndex = 1f,
            sourceVisibility = null,
            pageVisibility = null,
            open = mutableFloatStateOf(0.5f),
            navigationScope = mutableStateOf(scopeA),
            transition = null,
            scaleDestinationToWidth = true,
            deterministicGeometry = true,
        )
        val first = bounds.resolveDeterministicFrame(scopeA, 1080f, 2400f, isVideoMediaCard = true)
        val second = bounds.resolveDeterministicFrame(scopeA, 1080f, 2400f, isVideoMediaCard = true)
        val third = bounds.resolveDeterministicFrame(scopeA, 1080f, 2400f, isVideoMediaCard = true)
        assertEquals(1, resolveCalls)
        assertTrue(first === second && second === third)

        val scopeB = containerScope(IntSize(1080, 2400), depth = -0.4f, phase = null)
        val fourth = bounds.resolveDeterministicFrame(scopeB, 1080f, 2400f, isVideoMediaCard = true)
        assertEquals(2, resolveCalls)
        assertTrue(fourth.openFraction > first.openFraction)
    }

    @Test
    fun backgroundZoomConvergesOnLargeScreensAndBlurCoversSharpText() {
        assertEquals(0.10f, resolveSharedContainerBackgroundZoom(1080, 3f), 0.001f) // 360dp phone
        assertEquals(0.065f, resolveSharedContainerBackgroundZoom(1800, 2.5f), 0.001f) // 720dp foldable
        assertEquals(0.045f, resolveSharedContainerBackgroundZoom(2560, 2f), 0.001f) // 1280dp tablet

        val low = com.android.purebilibili.core.ui.transition.resolveQuantizedNavigationBlurBlendFrame(
            progress = 0.25f,
            density = 3f,
            sdkInt = 34,
            isLightBackground = false,
        )
        val high = com.android.purebilibili.core.ui.transition.resolveQuantizedNavigationBlurBlendFrame(
            progress = 0.85f,
            density = 3f,
            sdkInt = 34,
            isLightBackground = false,
        )
        // 两个进度都已越过最小模糊档，此后只改变半径，不能让清晰底图透回。
        assertEquals(12f, low.radiusPx, 0.001f)
        assertEquals(48f, high.radiusPx, 0.001f)
        assertEquals(1f, low.alpha, 0.001f)
        assertEquals(1f, high.alpha, 0.001f)
    }

    @Test
    fun freeDragPreviewScalesBackgroundWithCardAndRespectsReducedMotion() {
        val zoom = 0.10f
        assertEquals(
            1.10f,
            resolveSharedContainerBackgroundContentScale(
                covered = 1f,
                zoom = zoom,
                freeDragPreview = false,
                reducedMotion = false,
            ),
            0.001f,
        )
        assertEquals(
            1f,
            resolveSharedContainerBackgroundContentScale(
                covered = 0f,
                zoom = zoom,
                freeDragPreview = false,
                reducedMotion = false,
            ),
            0.001f,
        )
        val midScale = resolveSharedContainerBackgroundContentScale(
            covered = 0.75f,
            zoom = zoom,
            freeDragPreview = true,
            reducedMotion = false,
        )
        assertTrue(midScale > 1f && midScale < 1.10f)
        assertEquals(
            1f,
            resolveSharedContainerBackgroundContentScale(
                covered = 0.50f,
                zoom = zoom,
                freeDragPreview = true,
                reducedMotion = false,
            ),
            0.001f,
        )
        assertEquals(
            1.10f,
            resolveSharedContainerBackgroundContentScale(
                covered = 1f,
                zoom = zoom,
                freeDragPreview = true,
                reducedMotion = false,
            ),
            0.001f,
        )
        assertEquals(
            1f,
            resolveSharedContainerBackgroundContentScale(
                covered = 1f,
                zoom = zoom,
                freeDragPreview = true,
                reducedMotion = true,
            ),
            0.001f,
        )
    }

    @Test
    fun multiChannelPositionAndSizeProgressSeparateCenterFlightFromBoxResize() {
        val card = Rect(520f, 1600f, 1040f, 2240f)
        val w = 1080f
        val h = 2400f
        // 展开时位置略领先尺寸（pos=0.65 > size=0.50）：中心更接近屏幕中央，但尺寸仍在 50% 展开态。
        val opening = resolveDeterministicSharedContainerGeometry(
            source = card,
            destinationWidth = w,
            destinationHeight = h,
            open = 0.50f,
            scaleDestinationToWidth = true,
            positionProgress = 0.65f,
            sizeProgress = 0.50f,
        )
        val synced = resolveDeterministicSharedContainerGeometry(
            source = card,
            destinationWidth = w,
            destinationHeight = h,
            open = 0.50f,
            scaleDestinationToWidth = true,
        )
        assertEquals(synced.outerScaleX, opening.outerScaleX, 0.001f)
        assertEquals(synced.outerScaleY, opening.outerScaleY, 0.001f)
        val openingCenterX = opening.translationX + w * opening.outerScaleX * 0.5f
        val syncedCenterX = synced.translationX + w * synced.outerScaleX * 0.5f
        assertTrue(openingCenterX < syncedCenterX, "Center should travel closer to screen center when position leads size")

        // 端点精确重合。
        val atZero = resolveDeterministicSharedContainerGeometry(
            source = card, destinationWidth = w, destinationHeight = h, open = 0f,
            scaleDestinationToWidth = true, positionProgress = 0f, sizeProgress = 0f,
        )
        val atOne = resolveDeterministicSharedContainerGeometry(
            source = card, destinationWidth = w, destinationHeight = h, open = 1f,
            scaleDestinationToWidth = true, positionProgress = 1f, sizeProgress = 1f,
        )
        assertEquals(card.left, atZero.translationX, 0.001f)
        assertEquals(card.top, atZero.translationY, 0.001f)
        assertEquals(0f, atOne.translationX, 0.001f)
        assertEquals(0f, atOne.translationY, 0.001f)
        assertEquals(1f, atOne.outerScaleX, 0.001f)
        assertEquals(1f, atOne.outerScaleY, 0.001f)
    }

    @Test
    fun liveTextureReturnDelaysStaticCoverHandoffOnStackedCardAndPreservesSideBySideFallback() {
        // 上下卡 + 实况 TextureView：在返回中段 open=0.40 仍完全保留实时播放画面，不提前盖静帧封面。
        val midLiveOverlay = resolveVideoCardLayeredOverlayFrame(
            open = 0.40f,
            returning = true,
            hasCoverSplit = true,
            isSideBySide = false,
            liveVideoTextureActive = true,
        )
        assertEquals(0f, midLiveOverlay.coverAlpha, 0.001f)
        assertEquals(0f, midLiveOverlay.infoAlpha, 0.001f)
        val midLiveAlpha = resolveDeterministicSharedContainerAlpha(
            open = 0.40f,
            returning = true,
            hasSourceOverlay = true,
            liveVideoTextureActive = true,
        )
        assertEquals(1f, midLiveAlpha.contentAlpha, 0.001f)

        // 末段 open=0.17 时封面与信息区同步平滑交接。
        val lateLiveOverlay = resolveVideoCardLayeredOverlayFrame(
            open = 0.17f,
            returning = true,
            hasCoverSplit = true,
            isSideBySide = false,
            liveVideoTextureActive = true,
        )
        assertEquals(0.5f, lateLiveOverlay.coverAlpha, 0.01f)
        assertEquals(0.5f, lateLiveOverlay.infoAlpha, 0.01f)

        // 落槽 open=0.05 时已完整交接给源卡快照。
        val landedLiveOverlay = resolveVideoCardLayeredOverlayFrame(
            open = 0.05f,
            returning = true,
            hasCoverSplit = true,
            isSideBySide = false,
            liveVideoTextureActive = true,
        )
        assertEquals(1f, landedLiveOverlay.coverAlpha, 0.001f)
        assertEquals(1f, landedLiveOverlay.infoAlpha, 0.001f)

        // 横向分栏卡即使有 TextureView 也保持原有封面收左再显字节奏，避免移动边缘切过文字。
        val midSideBySide = resolveVideoCardLayeredOverlayFrame(
            open = 0.35f,
            returning = true,
            hasCoverSplit = true,
            isSideBySide = true,
            liveVideoTextureActive = true,
        )
        assertTrue(midSideBySide.coverAlpha > 0.5f)
        assertEquals(0f, midSideBySide.infoAlpha, 0.001f)
    }

    @Test
    fun deterministicBoundsUsesMultiChannelMorphSpringsWhenProvided() {
        val rest = Rect(520f, 1600f, 1040f, 2240f)
        val origin = SettingsSharedContainerOrigin(BiliPaiNavKey.MainHost, Color.Black).apply {
            available = true
            capturedRectInHost = rest
            resolveSourceRectInHost = { rest }
        }
        val settleStart = object : NavSettle {
            override val phase = NavSettlePhase.Programmatic
            override val releaseVelocity = 0f
            override val elapsedMillis = 90f
        }
        val scope = object : NavTransitionScope {
            override val relativeDepth = -0.5f
            override val role = NavRole.Incoming
            override val change = NavChange.Push
            override val isRemoving = false
            override val gesture: NavGesture? = null
            override val settle: NavSettle = settleStart
            override val layoutSize = IntSize(1080, 2400)
            override val layoutDirection = LayoutDirection.Ltr
            override val density = Density(3f)
        }
        val bounds = SettingsSharedContainerBounds(
            origin = origin,
            destinationZIndex = 1f,
            sourceVisibility = null,
            pageVisibility = null,
            open = mutableFloatStateOf(0.5f),
            navigationScope = mutableStateOf(scope),
            transition = null,
            scaleDestinationToWidth = true,
            deterministicGeometry = true,
        )
        val frame = bounds.resolveDeterministicFrame(
            scope = scope,
            destinationWidth = 1080f,
            destinationHeight = 2400f,
            isVideoMediaCard = true,
            morphSprings = com.android.purebilibili.core.ui.transition.VideoCardMorphSprings.default,
            durationScale = 1f,
            reducedMotion = false,
            frameNanos = 1_000_000_000L,
        )
        assertTrue(frame.geometry != null)
        // openCorner(0.175s) 快于 openSize(0.250s)，因此 90ms 时 cornerProgress 明显领先于 openSize。
        assertTrue(frame.cornerProgress > 0.1f)
        // 配置了 heroMotionSpec 时，ANDROID_SHARED 与设置容器转场统一启用物理弹簧通道与等宽缩放。
        val heroSpec = com.android.purebilibili.core.ui.transition.resolveVideoHeroMotionSpec(360)
        val transition = SettingsSharedContainerTransition(
            origin = origin,
            pageColor = { Color.Black },
            realtimeBlurEnabled = false,
            blurMotionTier = { MotionTier.Normal },
            navigationControlFallback = true,
            videoHeroMotionSpec = heroSpec,
        )
        assertTrue(transition.morphSprings != null)
        assertTrue(transition.scaleDestinationToWidth)

        val settingsTransition = SettingsSharedContainerTransition(
            origin = SettingsSharedContainerOrigin(BiliPaiNavKey.Settings, Color.Black),
            pageColor = { Color.Black },
            realtimeBlurEnabled = false,
            blurMotionTier = { MotionTier.Normal },
            videoHeroMotionSpec = heroSpec,
        )
        assertTrue(settingsTransition.morphSprings != null)
        assertTrue(settingsTransition.scaleDestinationToWidth)
    }

    @Test
    fun returningPositionOvershootClampsToDensityBudgetAndLocksExactCardSizeWithIntegerTranslation() {
        val source = Rect(40f, 180f, 520f, 520f)
        val destW = 1080f
        val destH = 2400f
        val density = 3f
        val maxOvershootDp = 2.5f
        val maxOvershootPx = maxOvershootDp * density

        val bounced = resolveDeterministicSharedContainerGeometry(
            source = source,
            destinationWidth = destW,
            destinationHeight = destH,
            open = 0.02f,
            scaleDestinationToWidth = true,
            returning = true,
            staggerAxes = true,
            positionProgress = -0.10f,
            sizeProgress = 0.001f,
            density = density,
            maxLandingOvershootDp = maxOvershootDp,
        )
        // 尺寸已收敛到 1:1 源卡尺寸，避免落位回弹尾段继续缩放发糊。
        assertEquals(source.width / destW, bounced.outerScaleX, 0.0001f)
        assertEquals(source.height / destH, bounced.outerScaleY, 0.0001f)
        // 尾段平移对齐整像素。
        assertEquals(kotlin.math.round(bounced.translationX), bounced.translationX, 0.0001f)
        assertEquals(kotlin.math.round(bounced.translationY), bounced.translationY, 0.0001f)
        // 越过源卡中心的位移严格沿归槽方向（左上偏离屏幕中心），且受密度预算（<= 2.5dp）约束。
        val dx = bounced.translationX - source.left
        val dy = bounced.translationY - source.top
        val dist = kotlin.math.hypot(dx.toDouble(), dy.toDouble()).toFloat()
        assertTrue(dx < 0f && dy < 0f, "card should overshoot past source along arrival direction")
        assertTrue(dist <= maxOvershootPx + 0.75f, "overshoot should stay within 2.5dp (+0.75px rounding)")

        // MD3（maxLandingOvershootDp = 0）严禁中心越过源卡槽位。
        val md3Clamped = resolveDeterministicSharedContainerGeometry(
            source = source,
            destinationWidth = destW,
            destinationHeight = destH,
            open = 0.02f,
            scaleDestinationToWidth = true,
            returning = true,
            positionProgress = -0.10f,
            sizeProgress = 0.001f,
            density = density,
            maxLandingOvershootDp = 0f,
        )
        val md3CenterX = md3Clamped.translationX + md3Clamped.outerScaleX * destW * 0.5f
        val md3CenterY = md3Clamped.translationY + md3Clamped.outerScaleY * destH * 0.5f
        assertEquals(source.center.x, md3CenterX, 0.01f)
        assertEquals(source.center.y, md3CenterY, 0.01f)
    }

}
