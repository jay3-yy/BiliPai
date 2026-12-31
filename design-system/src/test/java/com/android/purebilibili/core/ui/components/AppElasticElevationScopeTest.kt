package com.android.purebilibili.core.ui.components

import androidx.compose.ui.geometry.Offset
import com.android.purebilibili.core.ui.liquidglass.physics.LiquidBodyState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AppElasticElevationScopeTest {

    @Test
    fun nestedScopesPropagateActivationAndDeactivation() {
        val headerRowScope = AppElasticElevationScope()
        val actionSlotScope = AppElasticElevationScope(parent = headerRowScope)

        assertFalse(headerRowScope.isActive)
        assertFalse(actionSlotScope.isActive)

        actionSlotScope.enter()
        assertTrue(actionSlotScope.isActive)
        assertTrue(headerRowScope.isActive)

        actionSlotScope.exit()
        assertFalse(actionSlotScope.isActive)
        assertFalse(headerRowScope.isActive)
    }

    @Test
    fun overlappingSiblingsKeepParentActiveUntilLastExits() {
        val headerRowScope = AppElasticElevationScope()
        val avatarScope = AppElasticElevationScope(parent = headerRowScope)
        val settingsScope = AppElasticElevationScope(parent = headerRowScope)

        avatarScope.enter()
        settingsScope.enter()
        assertTrue(headerRowScope.isActive)
        assertTrue(avatarScope.isActive)
        assertTrue(settingsScope.isActive)

        avatarScope.exit()
        assertFalse(avatarScope.isActive)
        assertTrue(settingsScope.isActive)
        assertTrue(headerRowScope.isActive)

        settingsScope.exit()
        assertFalse(settingsScope.isActive)
        assertFalse(headerRowScope.isActive)
    }

    @Test
    fun extraExitNeverUnderflowsScopeCount() {
        val parentScope = AppElasticElevationScope()
        val childScope = AppElasticElevationScope(parent = parentScope)

        childScope.exit()
        childScope.exit()
        assertFalse(childScope.isActive)
        assertFalse(parentScope.isActive)

        childScope.enter()
        assertTrue(childScope.isActive)
        assertTrue(parentScope.isActive)

        childScope.exit()
        assertFalse(childScope.isActive)
        assertFalse(parentScope.isActive)
    }

    @Test
    fun liquidBodyStateElevationRespectsMotionEnabledAndClearElevation() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val disabledState = LiquidBodyState(
                scope = scope,
                motionEnabled = false,
                maxExpansionPx = 12f,
            )
            disabledState.onPressStart(Offset(10f, 10f))
            assertFalse(disabledState.isElevated)

            val enabledState = LiquidBodyState(
                scope = scope,
                motionEnabled = true,
                maxExpansionPx = 12f,
            )
            assertFalse(enabledState.isElevated)
            enabledState.onPressStart(Offset(10f, 10f))
            assertTrue(enabledState.isElevated)
            enabledState.clearElevation()
            assertFalse(enabledState.isElevated)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun appElasticPressStateResetClearsStaleDeformationAndElevation() = runBlocking {
        val state = AppElasticPressState(
            motionEnabled = true,
            visibleSizePx = null,
            expansionPx = 12f,
            feedbackStrength = APP_SEARCH_ELASTIC_FEEDBACK_STRENGTH,
        )
        state.press.snapTo(0.85f)
        state.startPosition = Offset(12f, 20f)
        state.position.snapTo(Offset(48f, 32f))
        state.isElevated = true

        state.reset()

        assertEquals(0f, state.press.value)
        assertEquals(Offset.Zero, state.position.value)
        assertEquals(Offset.Zero, state.startPosition)
        assertFalse(state.isElevated)
    }
}
