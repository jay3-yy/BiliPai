package com.android.purebilibili.feature.video.screen

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class WindowKeepScreenOnCoordinatorTest {

    @Test
    fun singleOwner_acquiresAndReleasesFlagExactlyOnce() {
        val added = mutableListOf<String>()
        val cleared = mutableListOf<String>()
        val coordinator = WindowKeepScreenOnCoordinator<String>(
            addFlag = { added += it },
            clearFlag = { cleared += it },
        )
        val token = Any()

        coordinator.acquire("main", token)
        coordinator.acquire("main", token)
        assertTrue(coordinator.hasActiveLeases("main"))
        assertEquals(listOf("main"), added)
        assertTrue(cleared.isEmpty())

        coordinator.release("main", token)
        coordinator.release("main", token)
        assertFalse(coordinator.hasActiveLeases("main"))
        assertEquals(listOf("main"), cleared)
    }

    @Test
    fun overlappingTransition_oldScreenReleaseDoesNotClearNewScreenFlag() {
        val added = mutableListOf<String>()
        val cleared = mutableListOf<String>()
        val coordinator = WindowKeepScreenOnCoordinator<String>(
            addFlag = { added += it },
            clearFlag = { cleared += it },
        )
        val oldScreen = Any()
        val newScreen = Any()

        coordinator.acquire("main", oldScreen)
        coordinator.acquire("main", newScreen)
        coordinator.release("main", oldScreen)
        coordinator.clearIfIdle("main")

        assertTrue(coordinator.hasActiveLeases("main"))
        assertEquals(listOf("main"), added)
        assertTrue(cleared.isEmpty())

        coordinator.release("main", newScreen)
        assertFalse(coordinator.hasActiveLeases("main"))
        assertEquals(listOf("main"), cleared)
    }

    @Test
    fun clearIfIdle_clearsOnlyWhenNoLeasesRemain() {
        val cleared = mutableListOf<String>()
        val coordinator = WindowKeepScreenOnCoordinator<String>(
            addFlag = {},
            clearFlag = { cleared += it },
        )
        val token = Any()

        coordinator.clearIfIdle("main")
        assertEquals(listOf("main"), cleared)

        coordinator.acquire("main", token)
        coordinator.clearIfIdle("main")
        assertEquals(listOf("main"), cleared)

        coordinator.release("main", token)
        assertEquals(listOf("main", "main"), cleared)
    }

    @Test
    fun separateWindows_areTrackedIndependently() {
        val added = mutableListOf<String>()
        val cleared = mutableListOf<String>()
        val coordinator = WindowKeepScreenOnCoordinator<String>(
            addFlag = { added += it },
            clearFlag = { cleared += it },
        )
        val mainToken = Any()
        val videoToken = Any()

        coordinator.acquire("main", mainToken)
        coordinator.acquire("video", videoToken)
        coordinator.release("main", mainToken)

        assertFalse(coordinator.hasActiveLeases("main"))
        assertTrue(coordinator.hasActiveLeases("video"))
        assertEquals(listOf("main", "video"), added)
        assertEquals(listOf("main"), cleared)
    }
}
