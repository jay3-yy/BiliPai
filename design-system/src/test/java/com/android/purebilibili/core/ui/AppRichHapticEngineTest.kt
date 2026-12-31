package com.android.purebilibili.core.ui

import android.os.Build
import android.os.VibrationEffect
import android.view.HapticFeedbackConstants
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AppRichHapticEngineTest {

    private val allPrimitives = setOf(
        VibrationEffect.Composition.PRIMITIVE_CLICK,
        VibrationEffect.Composition.PRIMITIVE_TICK,
        VibrationEffect.Composition.PRIMITIVE_LOW_TICK,
    )

    private val allPredefinedEffects = setOf(
        VibrationEffect.EFFECT_TICK,
        VibrationEffect.EFFECT_CLICK,
        VibrationEffect.EFFECT_HEAVY_CLICK,
        VibrationEffect.EFFECT_DOUBLE_CLICK,
    )

    @Test
    fun emptySupportedPrimitivesAndEffectsFallBackCleanlyForEveryPattern() {
        AppRichHapticPattern.entries.forEach { pattern ->
            assertTrue(resolveRichHapticSteps(pattern, emptySet()).isEmpty())
            assertNull(resolveRichHapticPredefinedEffect(pattern, emptySet()))
        }
    }

    @Test
    fun seekAndSelectionTicksPreferCrispTickAndFallBackToLowTick() {
        val seekSteps = resolveRichHapticSteps(AppRichHapticPattern.SEEK_TICK, allPrimitives)
        assertEquals(1, seekSteps.size)
        assertEquals(VibrationEffect.Composition.PRIMITIVE_TICK, seekSteps[0].primitiveId)

        val lowTickOnly = resolveRichHapticSteps(
            AppRichHapticPattern.SEEK_TICK,
            setOf(VibrationEffect.Composition.PRIMITIVE_LOW_TICK),
        )
        assertEquals(1, lowTickOnly.size)
        assertEquals(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, lowTickOnly[0].primitiveId)
    }

    @Test
    fun toggleOnAndOffDifferentiateCrispLatchAndDryRelease() {
        val onStep = resolveRichHapticSteps(AppRichHapticPattern.TOGGLE_ON, allPrimitives).single()
        val offStep = resolveRichHapticSteps(AppRichHapticPattern.TOGGLE_OFF, allPrimitives).single()
        assertEquals(VibrationEffect.Composition.PRIMITIVE_CLICK, onStep.primitiveId)
        assertEquals(VibrationEffect.Composition.PRIMITIVE_TICK, offStep.primitiveId)
        assertTrue(offStep.scale < onStep.scale)
    }

    @Test
    fun tripleChargeScalesIncreaseMonotonicallyAcrossStages() {
        val low = resolveRichHapticSteps(AppRichHapticPattern.TRIPLE_CHARGE_LOW, allPrimitives).single()
        val mid = resolveRichHapticSteps(AppRichHapticPattern.TRIPLE_CHARGE_MID, allPrimitives).single()
        val high = resolveRichHapticSteps(AppRichHapticPattern.TRIPLE_CHARGE_HIGH, allPrimitives).single()
        assertTrue(low.scale < mid.scale)
        assertTrue(mid.scale < high.scale)
    }

    @Test
    fun compoundPatternsEmitCrispTickAndClickPairsWithCleanGap() {
        val tripleComplete = resolveRichHapticSteps(AppRichHapticPattern.TRIPLE_COMPLETE, allPrimitives)
        assertEquals(2, tripleComplete.size)
        assertEquals(VibrationEffect.Composition.PRIMITIVE_TICK, tripleComplete[0].primitiveId)
        assertEquals(VibrationEffect.Composition.PRIMITIVE_CLICK, tripleComplete[1].primitiveId)
        assertTrue(tripleComplete[1].delayMs >= 20)

        val glassSnap = resolveRichHapticSteps(AppRichHapticPattern.GLASS_SNAP, allPrimitives)
        assertEquals(2, glassSnap.size)
        assertEquals(VibrationEffect.Composition.PRIMITIVE_CLICK, glassSnap[0].primitiveId)
        assertEquals(VibrationEffect.Composition.PRIMITIVE_TICK, glassSnap[1].primitiveId)
        assertTrue(glassSnap[1].delayMs >= 20)

        val speedLock = resolveRichHapticSteps(AppRichHapticPattern.SPEED_LOCK, allPrimitives)
        assertEquals(2, speedLock.size)
        assertEquals(VibrationEffect.Composition.PRIMITIVE_TICK, speedLock[0].primitiveId)
        assertEquals(VibrationEffect.Composition.PRIMITIVE_CLICK, speedLock[1].primitiveId)
        assertTrue(speedLock[1].delayMs >= 20)
    }

    @Test
    fun predefinedEffectsSelectHardwareMatchedEffectWhenAvailable() {
        assertEquals(
            VibrationEffect.EFFECT_TICK,
            resolveRichHapticPredefinedEffect(AppRichHapticPattern.NAVIGATION_TAP, allPredefinedEffects),
        )
        assertEquals(
            VibrationEffect.EFFECT_CLICK,
            resolveRichHapticPredefinedEffect(AppRichHapticPattern.ACTION_CONFIRM, allPredefinedEffects),
        )
        assertEquals(
            VibrationEffect.EFFECT_HEAVY_CLICK,
            resolveRichHapticPredefinedEffect(AppRichHapticPattern.LONG_PRESS_SNAP, allPredefinedEffects),
        )
        assertEquals(
            VibrationEffect.EFFECT_DOUBLE_CLICK,
            resolveRichHapticPredefinedEffect(AppRichHapticPattern.SPEED_LOCK, allPredefinedEffects),
        )
        assertEquals(
            VibrationEffect.EFFECT_CLICK,
            resolveRichHapticPredefinedEffect(
                AppRichHapticPattern.SPEED_LOCK,
                setOf(VibrationEffect.EFFECT_CLICK),
            ),
        )
    }

    @Test
    fun fallbackConstantsStayCrispAcrossApiLevels() {
        assertEquals(
            HapticFeedbackConstants.CLOCK_TICK,
            resolveRichHapticFallbackConstant(AppRichHapticPattern.SEEK_TICK, Build.VERSION_CODES.UPSIDE_DOWN_CAKE),
        )
        assertEquals(
            HapticFeedbackConstants.KEYBOARD_TAP,
            resolveRichHapticFallbackConstant(AppRichHapticPattern.CONTROL_TAP, Build.VERSION_CODES.UPSIDE_DOWN_CAKE),
        )
        assertEquals(
            HapticFeedbackConstants.CONTEXT_CLICK,
            resolveRichHapticFallbackConstant(AppRichHapticPattern.ACTION_CONFIRM, Build.VERSION_CODES.R),
        )
        assertEquals(
            HapticFeedbackConstants.REJECT,
            resolveRichHapticFallbackConstant(AppRichHapticPattern.ERROR_REJECT, Build.VERSION_CODES.R),
        )
        assertEquals(
            HapticFeedbackConstants.LONG_PRESS,
            resolveRichHapticFallbackConstant(AppRichHapticPattern.ERROR_REJECT, Build.VERSION_CODES.Q),
        )
    }

    @Test
    fun sceneMappingAdaptsGenericComposeTokensToCrispScenePatterns() {
        assertEquals(
            AppRichHapticPattern.CONTROL_TAP,
            resolveSceneRichHapticPattern(AppHapticScene.CONTROLS, HapticFeedbackType.TextHandleMove),
        )
        assertEquals(
            AppRichHapticPattern.NAVIGATION_TAP,
            resolveSceneRichHapticPattern(AppHapticScene.NAVIGATION, HapticFeedbackType.TextHandleMove),
        )
        assertEquals(
            AppRichHapticPattern.BOUNDARY_SNAP,
            resolveSceneRichHapticPattern(AppHapticScene.REFRESH, HapticFeedbackType.TextHandleMove),
        )
        assertEquals(
            AppRichHapticPattern.SEEK_TICK,
            resolveSceneRichHapticPattern(AppHapticScene.PLAYER_SEEK, HapticFeedbackType.TextHandleMove),
        )
        assertEquals(
            AppRichHapticPattern.TOGGLE_ON,
            resolveSceneRichHapticPattern(AppHapticScene.CONTROLS, HapticFeedbackType.ToggleOn),
        )
        assertEquals(
            AppRichHapticPattern.TOGGLE_OFF,
            resolveSceneRichHapticPattern(AppHapticScene.CONTROLS, HapticFeedbackType.ToggleOff),
        )
        assertEquals(
            AppRichHapticPattern.ACTION_CONFIRM,
            resolveSceneRichHapticPattern(AppHapticScene.CONTROLS, HapticFeedbackType.Confirm),
        )
    }

    @Test
    fun softBalancedTextureScalesDownPrimitivesAndSoftensPredefinedAndFallback() {
        val crispConfirm = resolveRichHapticSteps(
            AppRichHapticPattern.ACTION_CONFIRM,
            allPrimitives,
            AppHapticTexture.CRISP_TIGHT,
        ).single()
        val softConfirm = resolveRichHapticSteps(
            AppRichHapticPattern.ACTION_CONFIRM,
            allPrimitives,
            AppHapticTexture.SOFT_BALANCED,
        ).single()
        assertTrue(softConfirm.scale < crispConfirm.scale)
        assertTrue(softConfirm.scale >= 0.18f)

        val softLow = resolveRichHapticSteps(
            AppRichHapticPattern.TRIPLE_CHARGE_LOW,
            allPrimitives,
            AppHapticTexture.SOFT_BALANCED,
        ).single()
        val softMid = resolveRichHapticSteps(
            AppRichHapticPattern.TRIPLE_CHARGE_MID,
            allPrimitives,
            AppHapticTexture.SOFT_BALANCED,
        ).single()
        val softHigh = resolveRichHapticSteps(
            AppRichHapticPattern.TRIPLE_CHARGE_HIGH,
            allPrimitives,
            AppHapticTexture.SOFT_BALANCED,
        ).single()
        assertTrue(softLow.scale < softMid.scale)
        assertTrue(softMid.scale < softHigh.scale)

        assertEquals(
            VibrationEffect.EFFECT_TICK,
            resolveRichHapticPredefinedEffect(
                AppRichHapticPattern.CONTROL_TAP,
                allPredefinedEffects,
                AppHapticTexture.SOFT_BALANCED,
            ),
        )
        assertEquals(
            VibrationEffect.EFFECT_TICK,
            resolveRichHapticPredefinedEffect(
                AppRichHapticPattern.ACTION_CONFIRM,
                allPredefinedEffects,
                AppHapticTexture.SOFT_BALANCED,
            ),
        )
        assertNull(
            resolveRichHapticPredefinedEffect(
                AppRichHapticPattern.ACTION_CONFIRM,
                setOf(VibrationEffect.EFFECT_CLICK),
                AppHapticTexture.SOFT_BALANCED,
            ),
        )
        assertEquals(
            HapticFeedbackConstants.CLOCK_TICK,
            resolveRichHapticFallbackConstant(
                AppRichHapticPattern.CONTROL_TAP,
                Build.VERSION_CODES.UPSIDE_DOWN_CAKE,
                AppHapticTexture.SOFT_BALANCED,
            ),
        )
        assertEquals(
            HapticFeedbackConstants.KEYBOARD_TAP,
            resolveRichHapticFallbackConstant(
                AppRichHapticPattern.ACTION_CONFIRM,
                Build.VERSION_CODES.UPSIDE_DOWN_CAKE,
                AppHapticTexture.SOFT_BALANCED,
            ),
        )
    }

    @Test
    fun velocityAdaptiveTickTracker_throttlesFastBurstAndAttenuatesAmplitude() {
        assertEquals(0f, resolveVelocityAdaptiveTickScale(intervalMs = 15L))
        val midScale = resolveVelocityAdaptiveTickScale(intervalMs = 50L)
        assertTrue(midScale in 0.36f..0.99f)
        assertEquals(1f, resolveVelocityAdaptiveTickScale(intervalMs = 180L))

        val tracker = AppVelocityAdaptiveTickTracker(minIntervalMs = 22L, crispIntervalMs = 140L)
        assertEquals(1f, tracker.nextScaleOrNull(1_000L))
        assertNull(tracker.nextScaleOrNull(1_012L))
        val fastScale = tracker.nextScaleOrNull(1_040L)
        assertTrue(fastScale != null && fastScale < 0.7f)
        assertEquals(1f, tracker.nextScaleOrNull(1_260L))
    }

    @Test
    fun api36EnvelopeSpecs_respectHardwareEnvelopeInfoAndFallBackForCrispSnaps() {
        assertNull(resolveRichHapticEnvelopeSpec(AppRichHapticPattern.CONTROL_TAP))
        assertNull(resolveRichHapticEnvelopeSpec(AppRichHapticPattern.MENU_TICK))
        assertNull(resolveRichHapticEnvelopeSpec(AppRichHapticPattern.GLASS_SNAP))
        assertNull(resolveRichHapticEnvelopeSpec(AppRichHapticPattern.BOUNDARY_SNAP))

        listOf(
            AppRichHapticPattern.TRIPLE_CHARGE_LOW,
            AppRichHapticPattern.TRIPLE_CHARGE_MID,
            AppRichHapticPattern.TRIPLE_CHARGE_HIGH,
            AppRichHapticPattern.TRIPLE_COMPLETE,
        ).forEach { pattern ->
            val spec = resolveRichHapticEnvelopeSpec(pattern)
                ?: error("expected API 36 envelope for $pattern")
            assertTrue(spec.points.isNotEmpty())
            assertEquals(0f, spec.points.last().intensity, "BasicEnvelopeBuilder requires ending at 0 intensity")
            assertTrue(spec.points.all { it.durationMs >= 20L }, "all control points must honor >=20ms hardware floor")
        }

        val low = resolveRichHapticEnvelopeSpec(AppRichHapticPattern.TRIPLE_CHARGE_LOW)!!
        val mid = resolveRichHapticEnvelopeSpec(AppRichHapticPattern.TRIPLE_CHARGE_MID)!!
        val high = resolveRichHapticEnvelopeSpec(AppRichHapticPattern.TRIPLE_CHARGE_HIGH)!!
        val complete = resolveRichHapticEnvelopeSpec(AppRichHapticPattern.TRIPLE_COMPLETE)!!
        assertTrue(low.points.sumOf { it.durationMs } <= 60L)
        assertTrue(mid.points.sumOf { it.durationMs } <= 60L)
        assertTrue(high.points.sumOf { it.durationMs } <= 60L)
        assertTrue(low.points.maxOf { it.intensity } < mid.points.maxOf { it.intensity })
        assertTrue(mid.points.maxOf { it.intensity } < high.points.maxOf { it.intensity })
        assertTrue(high.points.maxOf { it.intensity } < complete.points.maxOf { it.intensity })
        assertTrue(low.initialSharpness < mid.initialSharpness && mid.initialSharpness < high.initialSharpness)

        val scaledSoft = resolveRichHapticEnvelopeSpec(AppRichHapticPattern.TRIPLE_CHARGE_MID, intensityMultiplier = 0.7f)!!
        val scaledFull = resolveRichHapticEnvelopeSpec(AppRichHapticPattern.TRIPLE_CHARGE_MID, intensityMultiplier = 1.0f)!!
        assertTrue(scaledSoft.points.maxOf { it.intensity } < scaledFull.points.maxOf { it.intensity })
        assertEquals(0f, scaledSoft.points.last().intensity)

        val slowerHardware = RichHapticEnvelopeCapabilities(
            maxSize = 16,
            minControlPointDurationMillis = 30L,
            maxControlPointDurationMillis = 1_000L,
            maxDurationMillis = 16_000L,
        )
        val stretched = resolveRichHapticEnvelopeSpec(
            pattern = AppRichHapticPattern.TRIPLE_CHARGE_LOW,
            capabilities = slowerHardware,
        ) ?: error("expected stretched envelope for 30ms min duration")
        assertTrue(stretched.points.all { it.durationMs >= 30L })

        val tooSmallSize = slowerHardware.copy(maxSize = 2)
        assertNull(resolveRichHapticEnvelopeSpec(AppRichHapticPattern.TRIPLE_CHARGE_LOW, capabilities = tooSmallSize))

        val tooShortTotal = slowerHardware.copy(maxDurationMillis = 40L)
        assertNull(resolveRichHapticEnvelopeSpec(AppRichHapticPattern.TRIPLE_CHARGE_LOW, capabilities = tooShortTotal))

        val unsupportedHardware = RichHapticEnvelopeCapabilities(
            maxSize = 0,
            minControlPointDurationMillis = 0L,
            maxControlPointDurationMillis = 0L,
            maxDurationMillis = 0L,
        )
        assertNull(resolveRichHapticEnvelopeSpec(AppRichHapticPattern.TRIPLE_COMPLETE, capabilities = unsupportedHardware))
    }

    @Test
    fun android12ExtendedPrimitivesEnhanceBoundaryChargeAndSpeedLock() {
        val extendedPrimitives = allPrimitives + setOf(
            VibrationEffect.Composition.PRIMITIVE_THUD,
            VibrationEffect.Composition.PRIMITIVE_QUICK_RISE,
            VibrationEffect.Composition.PRIMITIVE_QUICK_FALL,
        )

        val boundary = resolveRichHapticSteps(AppRichHapticPattern.BOUNDARY_SNAP, extendedPrimitives).single()
        assertEquals(VibrationEffect.Composition.PRIMITIVE_THUD, boundary.primitiveId)

        val chargeHigh = resolveRichHapticSteps(AppRichHapticPattern.TRIPLE_CHARGE_HIGH, extendedPrimitives).single()
        assertEquals(VibrationEffect.Composition.PRIMITIVE_QUICK_RISE, chargeHigh.primitiveId)

        val speedLock = resolveRichHapticSteps(AppRichHapticPattern.SPEED_LOCK, extendedPrimitives)
        assertEquals(2, speedLock.size)
        assertEquals(VibrationEffect.Composition.PRIMITIVE_QUICK_RISE, speedLock[0].primitiveId)
        assertEquals(VibrationEffect.Composition.PRIMITIVE_CLICK, speedLock[1].primitiveId)
        assertTrue(speedLock[1].delayMs >= 20)

        val quickFallOnly = resolveRichHapticSteps(
            AppRichHapticPattern.TOGGLE_OFF,
            setOf(VibrationEffect.Composition.PRIMITIVE_QUICK_FALL),
        ).single()
        assertEquals(VibrationEffect.Composition.PRIMITIVE_QUICK_FALL, quickFallOnly.primitiveId)
    }

    @Test
    fun hardwareDiagnosticsClassifiesAllFourTiersAndUnavailableDevices() {
        val unavailable = resolveHapticHardwareDiagnostics(
            hasVibrator = false,
            hasAmplitudeControl = false,
            supportedPrimitives = emptySet(),
            supportedPredefinedEffects = emptySet(),
            envelopeCapabilities = null,
        )
        assertEquals(AppHapticHardwareTier.UNAVAILABLE, unavailable.tier)

        val viewFallback = resolveHapticHardwareDiagnostics(
            hasVibrator = true,
            hasAmplitudeControl = false,
            supportedPrimitives = emptySet(),
            supportedPredefinedEffects = emptySet(),
            envelopeCapabilities = null,
        )
        assertEquals(AppHapticHardwareTier.VIEW_FALLBACK, viewFallback.tier)

        val predefinedOnly = resolveHapticHardwareDiagnostics(
            hasVibrator = true,
            hasAmplitudeControl = true,
            supportedPrimitives = emptySet(),
            supportedPredefinedEffects = setOf(VibrationEffect.EFFECT_CLICK, VibrationEffect.EFFECT_TICK),
            envelopeCapabilities = null,
        )
        assertEquals(AppHapticHardwareTier.PREDEFINED_HAL, predefinedOnly.tier)
        assertEquals(listOf("TICK", "CLICK"), predefinedOnly.supportedPredefinedNames)

        val primitivesTier = resolveHapticHardwareDiagnostics(
            hasVibrator = true,
            hasAmplitudeControl = true,
            supportedPrimitives = setOf(
                VibrationEffect.Composition.PRIMITIVE_CLICK,
                VibrationEffect.Composition.PRIMITIVE_THUD,
                VibrationEffect.Composition.PRIMITIVE_QUICK_RISE,
            ),
            supportedPredefinedEffects = emptySet(),
            envelopeCapabilities = null,
        )
        assertEquals(AppHapticHardwareTier.COMPOSITION_PRIMITIVES, primitivesTier.tier)
        assertEquals(listOf("CLICK", "THUD", "QUICK_RISE"), primitivesTier.supportedPrimitiveNames)

        val envelopeTier = resolveHapticHardwareDiagnostics(
            hasVibrator = true,
            hasAmplitudeControl = true,
            supportedPrimitives = allPrimitives,
            supportedPredefinedEffects = allPredefinedEffects,
            envelopeCapabilities = RichHapticEnvelopeCapabilities(
                maxSize = 16,
                minControlPointDurationMillis = 20L,
                maxControlPointDurationMillis = 1_000L,
                maxDurationMillis = 16_000L,
            ),
        )
        assertEquals(AppHapticHardwareTier.ENVELOPE_API36, envelopeTier.tier)
        assertEquals(16, envelopeTier.envelopeMaxSize)
        assertEquals(20L, envelopeTier.envelopeMinSegmentMs)
    }
}
