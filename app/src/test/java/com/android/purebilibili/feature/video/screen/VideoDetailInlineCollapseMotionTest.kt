package com.android.purebilibili.feature.video.screen

import androidx.compose.runtime.AbstractApplier
import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.runtime.Composition
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Recomposer
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.android.purebilibili.feature.video.policy.reduceVideoDetailPostScroll
import com.android.purebilibili.feature.video.policy.reduceVideoDetailPreScroll
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class VideoDetailInlineCollapseMotionTest {
    @Test
    fun reversalAndDetachedTabCannotPauseOrMoveTheNewPlayer() = runTest {
        val state = InlinePortraitPlayerCollapseState()
        val commands = mutableListOf<Boolean>()
        state.onSettled = { commands.add(it) }
        val scroll = object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset =
                Offset(0f, state.consumeScroll(reduceVideoDetailPreScroll(state.offsetPx, available.y, -240f, true, false)))

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset =
                Offset(0f, state.consumeScroll(reduceVideoDetailPostScroll(state.offsetPx, available.y, -240f, true, false)))
        }
        val connection = PlayerCollapseFlingConnection(scroll, state, 240f, 400f, null)
        val up = Offset(0f, -240f)
        val drag = NestedScrollSource.UserInput
        connection.onPreScroll(up, drag)
        connection.onPostScroll(Offset.Zero, Offset(0f, 210f), drag)
        connection.onPreFling(Velocity.Zero)
        connection.onPostFling(Velocity.Zero, Velocity.Zero)
        assertEquals(0f, state.offsetPx, 0f)
        assertTrue(commands.isEmpty())

        connection.onPreScroll(up, drag)
        connection.onPreFling(Velocity.Zero)
        connection.onPostFling(Velocity.Zero, Velocity.Zero)
        assertEquals(listOf(true), commands)
        connection.onPostScroll(Offset.Zero, Offset(0f, 160f), drag)
        connection.onPreFling(Velocity.Zero)
        connection.detach()
        connection.onPostFling(Velocity.Zero, Velocity.Zero)
        assertEquals(Offset.Zero, connection.onPreScroll(up, NestedScrollSource.SideEffect))
        assertEquals(-80f, state.offsetPx, 0f)
        assertEquals(listOf(true), commands)
    }

    @Test
    fun reducedMotionSettlesOnlyPlayerDragsAndLeavesListVelocityAvailable() = runTest {
        val state = InlinePortraitPlayerCollapseState()
        val scroll = object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                val change = reduceVideoDetailPreScroll(state.offsetPx, available.y, -240f, true, false)
                return Offset(0f, state.consumeScroll(change))
            }
        }
        val connection = PlayerCollapseFlingConnection(scroll, state, 240f, 400f, null)
        val fling = Velocity(0f, -800f)
        val commands = mutableListOf<Boolean>()
        state.onSettled = { commands.add(it) }
        assertEquals(Offset(0f, -40f), connection.onPreScroll(Offset(0f, -40f), NestedScrollSource.UserInput))
        assertEquals(Velocity.Zero, connection.onPreFling(fling))
        assertEquals(Velocity.Zero, connection.onPostFling(Velocity.Zero, fling))
        assertEquals(-240f, state.offsetPx, 0f)
        assertEquals(listOf(true), commands)
        state.updateOffset(-60f)
        connection.onPreScroll(Offset(0f, -30f), NestedScrollSource.UserInput)
        connection.onPreFling(fling)
        state.holdForRelatedNavigation()
        connection.onPostFling(Velocity.Zero, fling)
        assertEquals(-90f, state.offsetPx, 0f)
        assertEquals(listOf(true), commands)
        state.updateOffset(-60f)
        connection.onPreFling(fling)
        connection.onPostFling(fling, Velocity.Zero)
        assertEquals(-60f, state.offsetPx, 0f)
        connection.onPreScroll(Offset(0f, -10f), NestedScrollSource.UserInput)
        connection.onPreFling(fling)
        state.restore()
        connection.onPostFling(Velocity.Zero, fling)
        assertEquals(0f, state.offsetPx, 0f)
        state.reconcileLayout(true, 240f, 360f, 800f)
        connection.onPreScroll(Offset(0f, -120f), NestedScrollSource.UserInput)
        connection.onPreFling(fling)
        state.reconcileLayout(true, 400f, 800f, 900f)
        connection.onPostFling(Velocity.Zero, fling)
        assertEquals(-200f, state.offsetPx, 0f)
        assertEquals(listOf(true), commands)
    }

    @Test
    fun dragUpdatesViewportImmediatelyWithoutWaitingForAnimationFrame() = runTest {
        withMotion { state, motion, _ ->
            state.updateOffset(-120f)
            assertEquals(180.dp, motion.viewportHeight.value)
            assertEquals(0.5f, motion.progress.value, 0.001f)
            state.updateOffset(-240f)
            assertEquals(60.dp, motion.viewportHeight.value)
            assertEquals(1f, motion.progress.value, 0.001f)
        }
    }

    @Test
    fun restoreAnimatesFromCollapsedViewportAndNewDragImmediatelyTakesOver() = runTest {
        withMotion { state, motion, clock ->
            state.updateOffset(-240f)
            Snapshot.sendApplyNotifications()
            runCurrent()
            state.restore()
            Snapshot.sendApplyNotifications()
            runCurrent()
            assertEquals(60.dp, motion.viewportHeight.value)
            clock.sendFrame(0L)
            runCurrent()
            clock.sendFrame(150_000_000L)
            runCurrent()
            assertTrue(motion.viewportHeight.value > 60.dp)
            assertTrue(motion.viewportHeight.value < 300.dp)

            val before = motion.viewportHeight.value.value
            val update = reduceVideoDetailPreScroll(state.dragStartOffset(), -8f, -240f, true, false)
            assertEquals(-8f, state.consumeScroll(update), 0.001f)
            assertEquals(before - 8f, motion.viewportHeight.value.value, 0.001f)
            Snapshot.sendApplyNotifications()
            runCurrent()
            clock.sendFrame(400_000_000L)
            runCurrent()
            assertEquals(before - 8f, motion.viewportHeight.value.value, 0.001f)
        }
    }

    private suspend fun TestScope.withMotion(
        block: suspend (InlinePortraitPlayerCollapseState, InlinePlayerCollapseMotion, BroadcastFrameClock) -> Unit,
    ) {
        val clock = BroadcastFrameClock()
        val recomposer = Recomposer(coroutineContext + clock)
        val composition = Composition(UnitApplier(), recomposer)
        val state = InlinePortraitPlayerCollapseState()
        lateinit var motion: InlinePlayerCollapseMotion
        try {
            composition.setContent {
                CompositionLocalProvider(LocalDensity provides Density(1f)) {
                    motion = rememberInlinePlayerCollapseMotion(
                        collapseState = state,
                        expandedHeight = 300.dp,
                        collapseRangePx = 240f,
                        compactForCommentTab = false,
                        hidePausedPlayerForComments = false,
                        isPortraitFullscreen = false,
                        expandForSharedReturn = false,
                        durationMillis = 300,
                    )
                }
            }
            runCurrent()
            block(state, motion, clock)
        } finally {
            composition.dispose()
            recomposer.cancel()
        }
    }

    private class UnitApplier : AbstractApplier<Unit>(Unit) {
        override fun insertTopDown(index: Int, instance: Unit) = Unit
        override fun insertBottomUp(index: Int, instance: Unit) = Unit
        override fun remove(index: Int, count: Int) = Unit
        override fun move(from: Int, to: Int, count: Int) = Unit
        override fun onClear() = Unit
    }
}
