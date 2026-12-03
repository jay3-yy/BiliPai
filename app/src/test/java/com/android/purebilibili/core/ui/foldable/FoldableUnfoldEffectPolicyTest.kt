package com.android.purebilibili.core.ui.foldable

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.Surface
import com.android.purebilibili.core.util.AppFoldPosture
import com.android.purebilibili.core.util.AppFoldableDisplayRole
import com.android.purebilibili.core.util.AppHingeOrientation
import com.android.purebilibili.feature.settings.resolveSettingsSearchResults
import com.android.purebilibili.navigation3.BiliPaiNavKey
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FoldableUnfoldEffectPolicyTest {

    @Test
    fun `requires Android 13 and foldable signal`() {
        assertFalse(
            isFoldableUnfoldEffectSupported(
                sdkInt = Build.VERSION_CODES.S_V2,
                hasHingeAngleSensor = true,
                isKnownFoldableDevice = true,
            )
        )
        assertFalse(
            isFoldableUnfoldEffectSupported(
                sdkInt = Build.VERSION_CODES.TIRAMISU,
                hasHingeAngleSensor = false,
                isKnownFoldableDevice = false,
            )
        )
        assertTrue(
            isFoldableUnfoldEffectSupported(
                sdkInt = Build.VERSION_CODES.TIRAMISU,
                hasHingeAngleSensor = true,
                isKnownFoldableDevice = false,
            )
        )
    }

    @Test
    fun `shader mount remains stable while runtime guards gate per-frame rendering`() {
        assertTrue(
            shouldMountFoldableUnfoldShaderLayer(
                sdkInt = Build.VERSION_CODES.TIRAMISU,
                enabledByUser = true,
                supported = true,
                reduceMotion = false,
            )
        )
        assertFalse(
            shouldMountFoldableUnfoldShaderLayer(
                sdkInt = Build.VERSION_CODES.TIRAMISU,
                enabledByUser = true,
                supported = true,
                reduceMotion = true,
            )
        )
        assertFalse(
            shouldEnableFoldableUnfoldEffect(
                enabledByUser = true,
                supported = true,
                reduceMotion = false,
                isInPipMode = false,
                isInMultiWindowMode = false,
                isSurfaceViewRouteActive = true,
                forceLowBlurBudget = false,
            )
        )
        assertFalse(
            shouldEnableFoldableUnfoldEffect(
                enabledByUser = true,
                supported = true,
                reduceMotion = false,
                isInPipMode = false,
                isInMultiWindowMode = false,
                isSurfaceViewRouteActive = false,
                forceLowBlurBudget = true,
            )
        )
    }

    @Test
    fun `inner display maps moving hinge angle and clears at calibrated 172 degree flat stop`() {
        val midFoldTilt = resolveFoldableUnfoldTargetTiltDegrees(
            hingeAngleDegrees = 105f,
            displayRole = AppFoldableDisplayRole.Inner,
            isHingeMoving = true,
        )
        val nearFlatTilt = resolveFoldableUnfoldTargetTiltDegrees(
            hingeAngleDegrees = 162f,
            displayRole = AppFoldableDisplayRole.Inner,
            isHingeMoving = true,
        )
        assertTrue(midFoldTilt > nearFlatTilt && nearFlatTilt > 0f)
        // 真实折叠屏展平后常停在 174°-177°，172° 即应彻底归零防残留微雾。
        assertEquals(
            0f,
            resolveFoldableUnfoldTargetTiltDegrees(
                hingeAngleDegrees = 174f,
                displayRole = AppFoldableDisplayRole.Inner,
                isHingeMoving = true,
            )
        )
        assertEquals(
            0f,
            resolveFoldableUnfoldTargetTiltDegrees(
                hingeAngleDegrees = 120f,
                displayRole = AppFoldableDisplayRole.Inner,
                isHingeMoving = false,
            )
        )
        assertEquals(FOLDABLE_UNFOLD_IDLE_CLEAR_DELAY_MS, resolveFoldableUnfoldIdleClearDelayMs(110f))
        assertEquals(FOLDABLE_UNFOLD_NEAR_FLAT_IDLE_CLEAR_DELAY_MS, resolveFoldableUnfoldIdleClearDelayMs(166f))
        assertEquals(
            FOLDABLE_UNFOLD_COARSE_IDLE_CLEAR_DELAY_MS,
            resolveFoldableUnfoldIdleClearDelayMs(90f, isCoarseSensor = true)
        )
    }

    @Test
    fun `cover display stays clear in closed deadzone and ramps frosted tilt while opening`() {
        val midCoverTilt = resolveFoldableUnfoldTargetTiltDegrees(
            hingeAngleDegrees = 21f,
            displayRole = AppFoldableDisplayRole.Cover,
            isHingeMoving = true,
        )
        assertTrue(midCoverTilt in 8f..12f)
        assertEquals(
            0f,
            resolveFoldableUnfoldTargetTiltDegrees(
                hingeAngleDegrees = 9f,
                displayRole = AppFoldableDisplayRole.Cover,
                isHingeMoving = true,
            )
        )
    }

    @Test
    fun `cover grip jitter stays at rest until opening clears the hysteresis band`() {
        var input = FoldableHingeSampleInput(
            previousRawAngle = null,
            lastSignificantAngle = null,
            nextAngle = 11f,
            stalled = false,
            stallAngle = null,
            wasAtRestPose = true,
            wasActivelyUnfolding = false,
            nowMs = 1_000L,
            lastDetentAtMs = 0L,
        )

        fun sample(angle: Float): FoldableHingeSampleDecision {
            val decision = evaluateFoldableHingeSample(input.copy(nextAngle = angle))
            input = input.copy(
                previousRawAngle = angle,
                lastSignificantAngle = decision.nextSignificantAngle,
                wasAtRestPose = decision.nextAtRestPose,
                wasActivelyUnfolding = decision.nextActivelyUnfolding,
                nowMs = input.nowMs + 16L,
            )
            return decision
        }

        for (angle in listOf(11f, 13.5f, 9f, 7.5f, 10f)) {
            val decision = sample(angle)
            assertFalse(decision.moved, "angle=$angle")
            assertTrue(decision.nextAtRestPose, "angle=$angle")
        }

        val opening = sample(14f)
        assertTrue(opening.moved)
        assertFalse(opening.nextAtRestPose)
        assertTrue(opening.nextActivelyUnfolding)

        assertTrue(sample(9.5f).nextAtRestPose)
        val gripAfterClosing = sample(12.5f)
        assertFalse(gripAfterClosing.moved)
        assertTrue(gripAfterClosing.nextAtRestPose)
    }

    @Test
    fun `hinge sample state machine prevents launch flash, enforces stall and rest hysteresis, and detects flat detent`() {
        // 1. 首帧建立基线不触发闪糊
        val baseline = evaluateFoldableHingeSample(
            FoldableHingeSampleInput(
                previousRawAngle = null,
                lastSignificantAngle = null,
                nextAngle = 115f,
                stalled = false,
                stallAngle = null,
                wasAtRestPose = true,
                wasActivelyUnfolding = false,
                nowMs = 1_000L,
                lastDetentAtMs = 0L,
            )
        )
        assertTrue(baseline.isBaselineEstablishment)
        assertFalse(baseline.moved)
        assertEquals(115f, baseline.nextSignificantAngle)

        // 2. 半折静止后（stalled=true）轻点屏幕微震 1.5° 不应重新唤醒模糊
        val microTremor = evaluateFoldableHingeSample(
            FoldableHingeSampleInput(
                previousRawAngle = 115f,
                lastSignificantAngle = 115f,
                nextAngle = 116.5f,
                stalled = true,
                stallAngle = 115f,
                wasAtRestPose = false,
                wasActivelyUnfolding = false,
                nowMs = 2_000L,
                lastDetentAtMs = 0L,
            )
        )
        assertFalse(microTremor.moved)
        assertTrue(microTremor.nextStalled)

        // 3. 主动继续转动超过 6° 滞回后恢复追踪
        val deliberateMove = evaluateFoldableHingeSample(
            FoldableHingeSampleInput(
                previousRawAngle = 116.5f,
                lastSignificantAngle = 115f,
                nextAngle = 123f,
                stalled = true,
                stallAngle = 115f,
                wasAtRestPose = false,
                wasActivelyUnfolding = false,
                nowMs = 2_100L,
                lastDetentAtMs = 0L,
            )
        )
        assertTrue(deliberateMove.moved)
        assertFalse(deliberateMove.nextStalled)
        assertTrue(deliberateMove.nextActivelyUnfolding)

        // 4. 展平休止态边缘微抖（170°）在 3.5° 滞回内不误触发
        val restJitter = evaluateFoldableHingeSample(
            FoldableHingeSampleInput(
                previousRawAngle = 174f,
                lastSignificantAngle = 174f,
                nextAngle = 170f,
                stalled = false,
                stallAngle = null,
                wasAtRestPose = true,
                wasActivelyUnfolding = false,
                nowMs = 3_000L,
                lastDetentAtMs = 0L,
            )
        )
        assertFalse(restJitter.moved)
        assertTrue(restJitter.nextAtRestPose)

        // 5. 极慢累计展开（每步 0.3° 但相对 lastSignificantAngle 超过 0.45°）能持续触发
        val slowCumulative = evaluateFoldableHingeSample(
            FoldableHingeSampleInput(
                previousRawAngle = 120.3f,
                lastSignificantAngle = 120.0f,
                nextAngle = 120.6f,
                stalled = false,
                stallAngle = null,
                wasAtRestPose = false,
                wasActivelyUnfolding = true,
                nowMs = 3_500L,
                lastDetentAtMs = 0L,
            )
        )
        assertTrue(slowCumulative.moved)

        // 6. 主动展平跨过 172° 触发一次锁扣微震，冷却期内不重复触发
        val flatCross = evaluateFoldableHingeSample(
            FoldableHingeSampleInput(
                previousRawAngle = 170f,
                lastSignificantAngle = 170f,
                nextAngle = 173f,
                stalled = false,
                stallAngle = null,
                wasAtRestPose = false,
                wasActivelyUnfolding = true,
                nowMs = 4_000L,
                lastDetentAtMs = 0L,
            )
        )
        assertTrue(flatCross.triggerFlatDetent)
        assertTrue(flatCross.nextAtRestPose)
    }

    @Test
    fun `coarse sensor detection catches declared resolution and runtime 0-90-180 stops without misclassifying stationary 178 degree streaming`() {
        assertTrue(isCoarseHingeAngleSensor(resolutionDegrees = 90f))
        assertFalse(isCoarseHingeAngleSensor(resolutionDegrees = 1f, observedEventCount = 2, distinctRoundedAngles = setOf(0, 90)))
        assertFalse(
            isCoarseHingeAngleSensor(
                resolutionDegrees = 0.1f,
                observedEventCount = 164,
                distinctRoundedAngles = setOf(178, 179),
            )
        )
        assertTrue(
            isCoarseHingeAngleSensor(
                resolutionDegrees = 1f,
                observedEventCount = 6,
                distinctRoundedAngles = setOf(0, 90, 180),
            )
        )
        assertFalse(
            isCoarseHingeAngleSensor(
                resolutionDegrees = 1f,
                observedEventCount = 6,
                distinctRoundedAngles = setOf(15, 42, 78, 120),
            )
        )

        val initial = FoldableLearnedHingeProfile()
        val blockedByCoarse = resolveLearnedSwapHingeProfile(
            current = initial,
            angleAtPanelSwapDegrees = 90f,
            allowLearning = false,
        )
        assertEquals(initial, blockedByCoarse)

        val firstFine = resolveLearnedSwapHingeProfile(
            current = initial,
            angleAtPanelSwapDegrees = 82f,
            allowLearning = true,
        )
        assertEquals(82f, firstFine.swapHingeDegrees)
        assertEquals(1, firstFine.swapSamples)

        val secondFine = resolveLearnedSwapHingeProfile(
            current = firstFine,
            angleAtPanelSwapDegrees = 86f,
            allowLearning = true,
        )
        assertEquals(84f, secondFine.swapHingeDegrees)
        assertEquals(2, secondFine.swapSamples)
    }

    @Test
    fun `posture transitions clear frost on flat and pulse coarse sensors on half opened`() {
        assertTrue(shouldClearTiltOnPostureChange(AppFoldPosture.Book, AppFoldPosture.Flat))
        assertTrue(shouldClearTiltOnPostureChange(AppFoldPosture.Tabletop, AppFoldPosture.Flat))
        assertFalse(shouldClearTiltOnPostureChange(AppFoldPosture.Flat, AppFoldPosture.Flat))

        assertTrue(shouldPulseTiltOnPostureHalfOpened(AppFoldPosture.Flat, AppFoldPosture.Book, isCoarseSensor = true))
        assertFalse(shouldPulseTiltOnPostureHalfOpened(AppFoldPosture.Flat, AppFoldPosture.Book, isCoarseSensor = false))
    }

    @Test
    fun `cover and inner transitions survive temporary unknown display roles`() {
        val history = FoldableUnfoldDisplayRoleHistory()
        assertFalse(history.update(AppFoldableDisplayRole.Standard))
        assertFalse(history.update(AppFoldableDisplayRole.Cover))
        assertFalse(history.update(AppFoldableDisplayRole.UnknownFoldable))
        assertFalse(history.update(AppFoldableDisplayRole.Cover))
        assertFalse(history.update(AppFoldableDisplayRole.Standard))
        assertTrue(history.update(AppFoldableDisplayRole.Inner))
        assertFalse(history.update(AppFoldableDisplayRole.Inner))
        assertFalse(history.update(AppFoldableDisplayRole.UnknownFoldable))
        assertTrue(history.update(AppFoldableDisplayRole.Cover))
    }

    @Test
    fun `starting on a wide inner display can close to a compact cover without a fold feature`() {
        val history = FoldableUnfoldDisplayRoleHistory()
        val standard = AppFoldableDisplayRole.Standard
        assertEquals(standard, history.resolveRole(standard, shortSideDp = 420, isInMultiWindowMode = false))
        assertFalse(history.update(AppFoldableDisplayRole.Inner, shortSideDp = 630))
        assertEquals(standard, history.resolveRole(standard, shortSideDp = 630, isInMultiWindowMode = false))
        assertEquals(standard, history.resolveRole(standard, shortSideDp = 420, isInMultiWindowMode = true))

        val coverRole = history.resolveRole(standard, shortSideDp = 420, isInMultiWindowMode = false)
        assertEquals(AppFoldableDisplayRole.Cover, coverRole)
        assertTrue(history.update(coverRole, shortSideDp = 420))
        assertFalse(history.update(coverRole, shortSideDp = 420))
        assertTrue(history.update(AppFoldableDisplayRole.Inner, shortSideDp = 630))
    }

    @Test
    fun `arrival at a hinge endpoint still needs a display transition pulse`() {
        assertFalse(canUseFineAngleForFoldableScreenSwitch(4f, hasRecentFineMovement = true))
        assertFalse(canUseFineAngleForFoldableScreenSwitch(180f, hasRecentFineMovement = true))
        assertFalse(canUseFineAngleForFoldableScreenSwitch(35f, hasRecentFineMovement = false))
        assertTrue(canUseFineAngleForFoldableScreenSwitch(35f, hasRecentFineMovement = true))
    }

    @Test
    fun `fast flick angular velocity accelerates clear-out damping`() {
        val normalClear = stepFoldableUnfoldTilt(
            currentTiltDegrees = 20f,
            targetTiltDegrees = 0f,
            dtSeconds = 1f / 60f,
            isSettlingToRest = false,
            angularSpeedDps = 60f,
        )
        val flickClear = stepFoldableUnfoldTilt(
            currentTiltDegrees = 20f,
            targetTiltDegrees = 0f,
            dtSeconds = 1f / 60f,
            isSettlingToRest = false,
            angularSpeedDps = 320f,
        )
        assertTrue(flickClear < normalClear)
    }

    @Test
    fun `shader geometry respects cover display rotation, learned fold axis, and single-side modes`() {
        val coverNormal = resolveFoldableShaderGeometry(
            widthPx = 1080f,
            heightPx = 2400f,
            displayRole = AppFoldableDisplayRole.Cover,
            hingeOrientation = AppHingeOrientation.None,
            hingeCenterAxisPx = null,
            displayRotation = Surface.ROTATION_0,
            learnedFoldSplitsLong = null,
            foldMode = FoldableUnfoldFoldMode.AUTO,
        )
        assertEquals(0f, coverNormal.hingePosPx)
        assertEquals(1f, coverNormal.paneSide)

        val coverUpsideDown = resolveFoldableShaderGeometry(
            widthPx = 1080f,
            heightPx = 2400f,
            displayRole = AppFoldableDisplayRole.Cover,
            hingeOrientation = AppHingeOrientation.None,
            hingeCenterAxisPx = null,
            displayRotation = Surface.ROTATION_180,
            learnedFoldSplitsLong = null,
            foldMode = FoldableUnfoldFoldMode.AUTO,
        )
        assertEquals(1080f, coverUpsideDown.hingePosPx)
        assertEquals(-1f, coverUpsideDown.paneSide)

        val innerSingleLeft = resolveFoldableShaderGeometry(
            widthPx = 2200f,
            heightPx = 2400f,
            displayRole = AppFoldableDisplayRole.Inner,
            hingeOrientation = AppHingeOrientation.Vertical,
            hingeCenterAxisPx = 1100f,
            displayRotation = Surface.ROTATION_0,
            learnedFoldSplitsLong = false,
            foldMode = FoldableUnfoldFoldMode.SINGLE_LEFT,
        )
        assertEquals(-1f, innerSingleLeft.paneSide)
        assertEquals(1100f, innerSingleLeft.hingePosPx)

        val innerAutoGyro = resolveFoldableShaderGeometry(
            widthPx = 2200f,
            heightPx = 2400f,
            displayRole = AppFoldableDisplayRole.Inner,
            hingeOrientation = AppHingeOrientation.Vertical,
            hingeCenterAxisPx = 1100f,
            displayRotation = Surface.ROTATION_0,
            learnedFoldSplitsLong = false,
            foldMode = FoldableUnfoldFoldMode.AUTO,
            autoMovingPhysicalSide = 1,
        )
        assertEquals(1f, innerAutoGyro.paneSide)
    }

    @Test
    fun `automatic side measures slow hinge steps over the same interval as gyro rotation`() {
        val samples = FoldableAutoSideSamples()
        var anchor = 120f
        var previousAngle = anchor
        val rate = Math.toRadians(3.75).toFloat()
        for (index in 0..12) {
            val timeMs = 100L + 20L * index
            val angle = 120f + 0.3f * index
            samples.recordGyro(timeMs * 1_000_000L, rate)
            val decision = evaluateFoldableHingeSample(
                FoldableHingeSampleInput(
                    previousRawAngle = previousAngle.takeIf { index != 0 },
                    lastSignificantAngle = anchor,
                    nextAngle = angle,
                    stalled = false,
                    stallAngle = null,
                    wasAtRestPose = false,
                    wasActivelyUnfolding = true,
                    nowMs = timeMs,
                    lastDetentAtMs = 0L,
                ),
            )
            samples.recordHinge(timeMs * 1_000_000L, angle, decision)
            samples.motionSample()
            previousAngle = angle
            anchor = decision.nextSignificantAngle
        }
        val motion = requireNotNull(samples.motionSample())
        assertEquals(3.3f, motion.hingeDeltaDegrees, 0.001f)
        assertEquals(Math.toRadians(0.825).toFloat(), motion.gyroIntegratedRad, 0.0001f)
        val estimate = resolveFoldableAutoMovingPaneSide(
            motion.hingeDeltaDegrees, motion.gyroIntegratedRad, 1, false, Surface.ROTATION_0,
        )
        assertTrue(estimate.isDecisionReady)
        assertEquals(-1, estimate.movingSide)
    }

    @Test
    fun `automatic side waits for synchronized gyro samples and accepts measured zero`() {
        val samples = FoldableAutoSideSamples()
        fun recordHinge(timeMs: Long, previousAngle: Float?, angle: Float) {
            val decision = evaluateFoldableHingeSample(
                FoldableHingeSampleInput(
                    previousRawAngle = previousAngle,
                    lastSignificantAngle = previousAngle,
                    nextAngle = angle,
                    stalled = false,
                    stallAngle = null,
                    wasAtRestPose = false,
                    wasActivelyUnfolding = true,
                    nowMs = timeMs,
                    lastDetentAtMs = 0L,
                ),
            )
            samples.recordHinge(timeMs * 1_000_000L, angle, decision)
        }
        recordHinge(100, null, 120f)
        recordHinge(120, 120f, 124f)
        assertNull(samples.motionSample())

        samples.recordGyro(120_000_000L, 0f)
        samples.recordGyro(140_000_000L, 0f)
        recordHinge(150, 124f, 128f)
        assertNull(samples.motionSample())
        samples.recordGyro(160_000_000L, 0f)
        assertEquals(FoldableAutoSideMotionSample(4f, 0f), samples.motionSample())
        samples.recordGyro(250_000_000L, 0f)
        assertNull(samples.motionSample())
    }

    @Test
    fun `automatic side does not guess the half from zero rotation until imu location is known`() {
        assertFalse(resolveFoldableAutoMovingPaneSide(6f, 0f, 0, false, Surface.ROTATION_0).isDecisionReady)
        assertFalse(resolveFoldableAutoMovingPaneSide(6f, null, 1, false, Surface.ROTATION_0).isDecisionReady)
        assertFalse(
            resolveFoldableAutoMovingPaneSide(
                6f, 0f, 1, false, Surface.ROTATION_0, hasReliableHingeAxis = false,
            ).isDecisionReady,
        )
        assertEquals(-1, resolveFoldableAutoMovingPaneSide(6f, 0f, 1, false, Surface.ROTATION_0).movingSide)
    }

    @Test
    fun `integrated auto side detection distinguishes stationary, recoil, moving, and balanced gestures regardless of IMU physical half`() {
        val sixDegClosingRad = Math.toRadians(-6.0).toFloat()

        // Right IMU (+1) held steady (0% & 25% recoil) while Left half (-1) closes -> -1, avoiding both-side blur
        assertEquals(
            -1,
            resolveFoldableAutoMovingPaneSide(
                hingeDeltaDeg = -6f,
                gyroIntegratedRad = sixDegClosingRad * 0.0f,
                imuPhysicalSide = 1,
                isHorizontalHinge = false,
                displayRotation = Surface.ROTATION_0,
            ).movingSide,
        )
        assertEquals(
            -1,
            resolveFoldableAutoMovingPaneSide(
                hingeDeltaDeg = -6f,
                gyroIntegratedRad = sixDegClosingRad * 0.25f,
                imuPhysicalSide = 1,
                isHorizontalHinge = false,
                displayRotation = Surface.ROTATION_0,
            ).movingSide,
        )

        // Right IMU (+1) closes while Left half held steady -> +1
        assertEquals(
            1,
            resolveFoldableAutoMovingPaneSide(
                hingeDeltaDeg = -6f,
                gyroIntegratedRad = sixDegClosingRad * 0.95f,
                imuPhysicalSide = 1,
                isHorizontalHinge = false,
                displayRotation = Surface.ROTATION_0,
            ).movingSide,
        )

        // Left IMU (-1) closes (uncalibrated start imuPhysicalSide = 0) -> detects -1 directly from negative Δφ*Δθ and calibrates IMU to -1
        val leftMoveOnLeftImuDevice = resolveFoldableAutoMovingPaneSide(
            hingeDeltaDeg = -6f,
            gyroIntegratedRad = -sixDegClosingRad * 0.96f,
            imuPhysicalSide = 0,
            isHorizontalHinge = false,
            displayRotation = Surface.ROTATION_0,
        )
        assertEquals(-1, leftMoveOnLeftImuDevice.movingSide)
        assertEquals(-1, leftMoveOnLeftImuDevice.observedImuPhysicalSide)

        // Once calibrated to Left IMU (-1), holding Left steady (18% recoil) while closing Right (+1) resolves +1 instead of -1
        val rightMoveOnLeftImuDevice = resolveFoldableAutoMovingPaneSide(
            hingeDeltaDeg = -6f,
            gyroIntegratedRad = -sixDegClosingRad * 0.18f,
            imuPhysicalSide = -1,
            isHorizontalHinge = false,
            displayRotation = Surface.ROTATION_0,
        )
        assertEquals(1, rightMoveOnLeftImuDevice.movingSide)
        assertNull(rightMoveOnLeftImuDevice.observedImuPhysicalSide)

        // Balanced 50/50 two-hand gesture over >= 4° falls back to symmetric 0
        val balanced = resolveFoldableAutoMovingPaneSide(
            hingeDeltaDeg = -6f,
            gyroIntegratedRad = sixDegClosingRad * 0.50f,
            imuPhysicalSide = 1,
            isHorizontalHinge = false,
            displayRotation = Surface.ROTATION_0,
        )
        assertTrue(balanced.isDecisionReady)
        assertEquals(0, balanced.movingSide)

        // First 1.0° quantized hinge step (< 2.5°) remains undecided instead of locking symmetric blur
        val firstStep = resolveFoldableAutoMovingPaneSide(
            hingeDeltaDeg = -1.0f,
            gyroIntegratedRad = 0f,
            imuPhysicalSide = -1,
            isHorizontalHinge = false,
            displayRotation = Surface.ROTATION_0,
        )
        assertFalse(firstStep.isDecisionReady)
    }

    @Test
    fun `automatic mode only renders inner blur after a decision and locks the physical half`() {
        val pending = resolveFoldableMovingPhysicalSide(
            currentPhysicalSide = null,
            estimate = FoldableAutoSideEstimate(),
            isHorizontalHinge = false,
            displayRotation = Surface.ROTATION_0,
        )
        assertNull(pending)
        assertFalse(canRenderFoldableUnfoldBlur(FoldableUnfoldFoldMode.AUTO, AppFoldableDisplayRole.Inner, pending))
        assertTrue(canRenderFoldableUnfoldBlur(FoldableUnfoldFoldMode.AUTO, AppFoldableDisplayRole.Cover, pending))
        assertTrue(canRenderFoldableUnfoldBlur(FoldableUnfoldFoldMode.SYMMETRIC, AppFoldableDisplayRole.Inner, pending))

        val locked = resolveFoldableMovingPhysicalSide(
            currentPhysicalSide = pending,
            estimate = FoldableAutoSideEstimate(movingSide = -1, isDecisionReady = true),
            isHorizontalHinge = false,
            displayRotation = Surface.ROTATION_0,
        )
        assertEquals(-1, locked)
        assertTrue(canRenderFoldableUnfoldBlur(FoldableUnfoldFoldMode.AUTO, AppFoldableDisplayRole.Inner, locked))
        val held = resolveFoldableMovingPhysicalSide(
            currentPhysicalSide = locked,
            estimate = FoldableAutoSideEstimate(movingSide = -1, isDecisionReady = true),
            isHorizontalHinge = false,
            displayRotation = Surface.ROTATION_180,
        )
        assertEquals(locked, held)
        assertEquals(
            1f,
            resolveFoldableShaderGeometry(
                widthPx = 1800f,
                heightPx = 2000f,
                displayRole = AppFoldableDisplayRole.Inner,
                hingeOrientation = AppHingeOrientation.Vertical,
                hingeCenterAxisPx = 900f,
                displayRotation = Surface.ROTATION_180,
                learnedFoldSplitsLong = null,
                foldMode = FoldableUnfoldFoldMode.AUTO,
                autoMovingPhysicalSide = held,
            ).paneSide,
        )
        val balanced = resolveFoldableMovingPhysicalSide(
            currentPhysicalSide = pending,
            estimate = FoldableAutoSideEstimate(movingSide = 0, isDecisionReady = true),
            isHorizontalHinge = false,
            displayRotation = Surface.ROTATION_0,
        )
        assertEquals(0, balanced)
        assertTrue(canRenderFoldableUnfoldBlur(FoldableUnfoldFoldMode.AUTO, AppFoldableDisplayRole.Inner, balanced))
    }

    @Test
    fun `automatic mode maps the physical IMU half across rotation and cover takeover`() {
        // Left IMU (-1 in ROTATION_0) flips to Bottom (+1) in ROTATION_90 horizontal Book, Right (+1) in ROTATION_180, Top (-1) in ROTATION_270
        assertEquals(-1, resolveImuScreenSide(-1, isHorizontalHinge = false, displayRotation = Surface.ROTATION_0))
        assertEquals(1, resolveImuScreenSide(-1, isHorizontalHinge = true, displayRotation = Surface.ROTATION_90))
        assertEquals(1, resolveImuScreenSide(-1, isHorizontalHinge = false, displayRotation = Surface.ROTATION_180))
        assertEquals(-1, resolveImuScreenSide(-1, isHorizontalHinge = true, displayRotation = Surface.ROTATION_270))

        // Stationary Left-IMU half rotated 180° onto Right screen side => moving pane is Left (-1)
        val rotated180StationaryImu = resolveFoldableAutoMovingPaneSide(
            hingeDeltaDeg = 6f,
            gyroIntegratedRad = 0f,
            imuPhysicalSide = -1,
            isHorizontalHinge = false,
            displayRotation = Surface.ROTATION_180,
        )
        assertEquals(-1, rotated180StationaryImu.movingSide)

        // Effective horizontal axis matches Book Cover & Book Inner landscape fallback consistently
        assertTrue(
            resolveEffectiveIsHorizontalHinge(
                widthPx = 2200f,
                heightPx = 1900f,
                displayRole = AppFoldableDisplayRole.Inner,
                hingeOrientation = AppHingeOrientation.None,
                displayRotation = Surface.ROTATION_90,
                learnedFoldSplitsLong = false,
                formFactor = FoldableFormFactor.BOOK,
            )
        )
        assertTrue(
            resolveEffectiveIsHorizontalHinge(
                widthPx = 1000f,
                heightPx = 420f,
                displayRole = AppFoldableDisplayRole.Cover,
                hingeOrientation = AppHingeOrientation.None,
                displayRotation = Surface.ROTATION_90,
                learnedFoldSplitsLong = false,
                formFactor = FoldableFormFactor.BOOK,
            )
        )
    }

    @Test
    fun `a small cover display keeps the learned book hinge geometry`() {
        assertEquals(
            FoldableFormFactor.BOOK,
            resolveFoldableFormFactor(
                currentWidthDp = 420,
                currentHeightDp = 550,
                maximumWidthDp = 420,
                maximumHeightDp = 550,
                hingeOrientation = AppHingeOrientation.None,
                hasHingeAngleSensor = true,
                learnedFormFactor = FoldableFormFactor.BOOK,
            ),
        )
    }

    @Test
    fun `pane parallax disables on single pane or horizontal hinge and avoids edge shrinking while root shader is active`() {
        assertFalse(
            shouldApplyFoldableHingePaneParallax(
                enabled = true,
                isDualPane = false,
                hingeOrientation = AppHingeOrientation.Vertical,
            )
        )
        assertFalse(
            shouldApplyFoldableHingePaneParallax(
                enabled = true,
                isDualPane = true,
                hingeOrientation = AppHingeOrientation.Horizontal,
            )
        )
        assertTrue(
            shouldApplyFoldableHingePaneParallax(
                enabled = true,
                isDualPane = true,
                hingeOrientation = AppHingeOrientation.Vertical,
            )
        )

        val underRootShader = resolveFoldableHingePaneTransform(
            progress = 1f,
            side = FoldableHingePaneSide.Start,
            rootFrostedEffectActive = true,
        )
        assertEquals(1f, underRootShader.scale)
        assertEquals(0f, underRootShader.translationXDp)
        assertTrue(underRootShader.rotationYDegrees > 0f && underRootShader.rotationYDegrees < 3f)

        val fallbackStandalone = resolveFoldableHingePaneTransform(
            progress = 1f,
            side = FoldableHingePaneSide.Start,
            rootFrostedEffectActive = false,
        )
        assertTrue(fallbackStandalone.scale < 1f && fallbackStandalone.translationXDp > 0f)
    }

    @Test
    fun `backdrop recording pauses only while root AGSL is actively frosting`() {
        assertFalse(shouldPauseChromeBackdropDuringFold(tiltDegrees = 0.2f, rootFrostedEffectActive = true))
        assertTrue(shouldPauseChromeBackdropDuringFold(tiltDegrees = 4.5f, rootFrostedEffectActive = true))
        assertFalse(shouldPauseChromeBackdropDuringFold(tiltDegrees = 12f, rootFrostedEffectActive = false))
    }

    @Test
    fun `settings search hides foldable unfold items on unsupported devices`() {
        val visibleOnFoldable = resolveSettingsSearchResults(
            query = "折叠屏",
            includeFoldableUnfoldSettings = true,
        )
        val hiddenOnStandardPhone = resolveSettingsSearchResults(
            query = "折叠屏",
            includeFoldableUnfoldSettings = false,
        )
        assertTrue(visibleOnFoldable.any { it.settingId == "animation.foldable_unfold_effect_enabled" })
        assertTrue(visibleOnFoldable.any { it.settingId == "animation.foldable_unfold_effect_mode" })
        assertFalse(hiddenOnStandardPhone.any { it.settingId.startsWith("animation.foldable_unfold_effect") })
    }

    @Test
    fun `intensity and fold mode presets scale monotonically and default safely on unknown storage values`() {
        val gentle = resolveFoldableUnfoldShaderProfile(FoldableUnfoldFrostIntensity.GENTLE)
        val standard = resolveFoldableUnfoldShaderProfile(FoldableUnfoldFrostIntensity.STANDARD)
        val rich = resolveFoldableUnfoldShaderProfile(FoldableUnfoldFrostIntensity.RICH)

        assertTrue(gentle.blurSpread < standard.blurSpread && standard.blurSpread < rich.blurSpread)
        assertTrue(gentle.maxBlurRadiusDp < standard.maxBlurRadiusDp && standard.maxBlurRadiusDp < rich.maxBlurRadiusDp)
        assertTrue(gentle.attenuationFactor < standard.attenuationFactor && standard.attenuationFactor < rich.attenuationFactor)
        assertTrue(gentle.maxInnerTiltDegrees < standard.maxInnerTiltDegrees && standard.maxInnerTiltDegrees < rich.maxInnerTiltDegrees)
        assertTrue(gentle.minLightKeep > standard.minLightKeep && standard.minLightKeep > rich.minLightKeep)
        assertTrue(gentle.creaseHighlightStrength < standard.creaseHighlightStrength && standard.creaseHighlightStrength < rich.creaseHighlightStrength)
        assertEquals(
            FoldableUnfoldFrostIntensity.STANDARD,
            FoldableUnfoldFrostIntensity.fromStorageValue("unknown")
        )
        assertEquals(
            FoldableUnfoldFoldMode.AUTO,
            FoldableUnfoldFoldMode.fromStorageValue("unknown")
        )
    }

    @Test
    fun `surface view playback route detection covers video, bangumi, live, offline, external and story while allowing audio mode`() {
        assertTrue(isSurfaceViewPlaybackNavKey(BiliPaiNavKey.VideoDetail(bvid = "BV1xx")))
        assertTrue(isSurfaceViewPlaybackNavKey(BiliPaiNavKey.BangumiPlayer(seasonId = 1L, epId = 2L)))
        assertTrue(isSurfaceViewPlaybackNavKey(BiliPaiNavKey.Live(roomId = "1", title = "", uname = "")))
        assertTrue(isSurfaceViewPlaybackNavKey(BiliPaiNavKey.OfflineVideoPlayer(taskId = "t1")))
        assertTrue(isSurfaceViewPlaybackNavKey(BiliPaiNavKey.ExternalMedia(launchId = "l1")))
        assertTrue(isSurfaceViewPlaybackNavKey(BiliPaiNavKey.Story(seedBvid = "BV1xx")))

        assertFalse(isSurfaceViewPlaybackNavKey(BiliPaiNavKey.AudioMode()))
        assertFalse(isSurfaceViewPlaybackNavKey(BiliPaiNavKey.MainHost))
        assertFalse(isSurfaceViewPlaybackNavKey(null))
    }

    @Test
    fun `velocity lead extrapolates smoothly between hinge samples and fades out when idle`() {
        val freshEstimate = estimateFoldableHingeAngle(
            lastAngleDegrees = 100f,
            velocityDegreesPerSecond = 120f,
            ageSeconds = 0.02f,
        )
        val staleEstimate = estimateFoldableHingeAngle(
            lastAngleDegrees = 100f,
            velocityDegreesPerSecond = 120f,
            ageSeconds = 0.20f,
        )
        assertEquals(103f, freshEstimate)
        assertEquals(100f, staleEstimate)
    }

    @Test
    fun `physical dpi attenuation normalization prevents high density screens from crushing dark`() {
        val denseScreen = resolveNormalizedAttenuationFactor(baseAttenuationFactor = 0.01f, pxPerMm = 15f)
        val referenceScreen = resolveNormalizedAttenuationFactor(baseAttenuationFactor = 0.01f, pxPerMm = 6f)
        assertTrue(denseScreen < referenceScreen)
    }

    @Test
    fun `dock parallax returns identity at rest and compacts while folding`() {
        assertEquals(
            FoldableHingeDockTransform(scale = 1f, translationYDp = 0f, alpha = 1f),
            resolveFoldableHingeDockTransform(progress = 0f)
        )
        val dock = resolveFoldableHingeDockTransform(progress = 1f)
        assertTrue(dock.scale < 1f && dock.translationYDp > 0f && dock.alpha < 1f)
    }

    @Test
    fun `flip form factor detection distinguishes clamshell inner and cover displays from book foldables`() {
        // Flip 展开内屏：21:9 细长比例 + 水平折痕切分长边
        assertEquals(
            FoldableFormFactor.FLIP,
            resolveFoldableFormFactor(
                currentWidthDp = 412,
                currentHeightDp = 915,
                maximumWidthDp = 412,
                maximumHeightDp = 915,
                hingeOrientation = AppHingeOrientation.Horizontal,
                hasHingeAngleSensor = true,
            )
        )
        // Flip 紧凑外屏：长边 < 580dp 的小方屏
        assertEquals(
            FoldableFormFactor.FLIP,
            resolveFoldableFormFactor(
                currentWidthDp = 360,
                currentHeightDp = 390,
                maximumWidthDp = 360,
                maximumHeightDp = 390,
                hingeOrientation = AppHingeOrientation.None,
                hasHingeAngleSensor = true,
            )
        )
        // Book 内屏：短边 >= 580dp
        assertEquals(
            FoldableFormFactor.BOOK,
            resolveFoldableFormFactor(
                currentWidthDp = 760,
                currentHeightDp = 820,
                maximumWidthDp = 760,
                maximumHeightDp = 820,
                hingeOrientation = AppHingeOrientation.Vertical,
                hasHingeAngleSensor = true,
            )
        )
        // Flip 展平内屏在无 FoldingFeature 瞬态下仍识别为 Inner，小方外屏识别为 Cover
        assertEquals(
            AppFoldableDisplayRole.Inner,
            resolveEffectiveFoldableDisplayRole(
                rawRole = AppFoldableDisplayRole.Cover,
                formFactor = FoldableFormFactor.FLIP,
                currentWidthDp = 412,
                currentHeightDp = 915,
                hasCurrentFoldingFeature = false,
            )
        )
        assertEquals(
            AppFoldableDisplayRole.Cover,
            resolveEffectiveFoldableDisplayRole(
                rawRole = AppFoldableDisplayRole.Cover,
                formFactor = FoldableFormFactor.FLIP,
                currentWidthDp = 360,
                currentHeightDp = 390,
                hasCurrentFoldingFeature = false,
            )
        )
    }

    @Test
    fun `flip cover anchor tracks top spine across all four display rotations`() {
        val rot0 = resolveFoldableShaderGeometry(
            widthPx = 720f,
            heightPx = 748f,
            displayRole = AppFoldableDisplayRole.Cover,
            hingeOrientation = AppHingeOrientation.None,
            hingeCenterAxisPx = null,
            displayRotation = Surface.ROTATION_0,
            learnedFoldSplitsLong = true,
            foldMode = FoldableUnfoldFoldMode.AUTO,
            formFactor = FoldableFormFactor.FLIP,
        )
        assertTrue(rot0.isHorizontalHinge)
        assertEquals(0f, rot0.hingePosPx)
        assertEquals(1f, rot0.paneSide)

        val rot90 = resolveFoldableShaderGeometry(
            widthPx = 748f,
            heightPx = 720f,
            displayRole = AppFoldableDisplayRole.Cover,
            hingeOrientation = AppHingeOrientation.None,
            hingeCenterAxisPx = null,
            displayRotation = Surface.ROTATION_90,
            learnedFoldSplitsLong = true,
            foldMode = FoldableUnfoldFoldMode.AUTO,
            formFactor = FoldableFormFactor.FLIP,
        )
        assertFalse(rot90.isHorizontalHinge)
        assertEquals(0f, rot90.hingePosPx)
        assertEquals(1f, rot90.paneSide)

        val rot180 = resolveFoldableShaderGeometry(
            widthPx = 720f,
            heightPx = 748f,
            displayRole = AppFoldableDisplayRole.Cover,
            hingeOrientation = AppHingeOrientation.None,
            hingeCenterAxisPx = null,
            displayRotation = Surface.ROTATION_180,
            learnedFoldSplitsLong = true,
            foldMode = FoldableUnfoldFoldMode.AUTO,
            formFactor = FoldableFormFactor.FLIP,
        )
        assertTrue(rot180.isHorizontalHinge)
        assertEquals(748f, rot180.hingePosPx)
        assertEquals(-1f, rot180.paneSide)

        val rot270 = resolveFoldableShaderGeometry(
            widthPx = 748f,
            heightPx = 720f,
            displayRole = AppFoldableDisplayRole.Cover,
            hingeOrientation = AppHingeOrientation.None,
            hingeCenterAxisPx = null,
            displayRotation = Surface.ROTATION_270,
            learnedFoldSplitsLong = true,
            foldMode = FoldableUnfoldFoldMode.AUTO,
            formFactor = FoldableFormFactor.FLIP,
        )
        assertFalse(rot270.isHorizontalHinge)
        assertEquals(748f, rot270.hingePosPx)
        assertEquals(-1f, rot270.paneSide)
    }

    @Test
    fun `flip flex hover zone attenuates slow hover tilt and clears faster than book mid-fold`() {
        assertEquals(
            FOLDABLE_UNFOLD_HOVER_IDLE_CLEAR_DELAY_MS,
            resolveFoldableUnfoldIdleClearDelayMs(
                hingeAngleDegrees = 102f,
                formFactor = FoldableFormFactor.FLIP,
            )
        )
        assertEquals(
            FOLDABLE_UNFOLD_HOVER_IDLE_CLEAR_DELAY_MS,
            resolveFoldableUnfoldIdleClearDelayMs(
                hingeAngleDegrees = 102f,
                formFactor = FoldableFormFactor.BOOK,
                foldPosture = AppFoldPosture.Tabletop,
            )
        )
        // 快速连续展开保留饱满磨砂；放缓进入 102° 桌面悬停时雾感柔和收敛便于阅读与播控
        val fastUnfoldTilt = resolveFoldableUnfoldTargetTiltDegrees(
            hingeAngleDegrees = 102f,
            displayRole = AppFoldableDisplayRole.Inner,
            isHingeMoving = true,
            swapHingeDegrees = FOLDABLE_UNFOLD_FLIP_DEFAULT_SWAP_DEGREES,
            formFactor = FoldableFormFactor.FLIP,
            angularSpeedDps = 120f,
        )
        val slowHoverTilt = resolveFoldableUnfoldTargetTiltDegrees(
            hingeAngleDegrees = 102f,
            displayRole = AppFoldableDisplayRole.Inner,
            isHingeMoving = true,
            swapHingeDegrees = FOLDABLE_UNFOLD_FLIP_DEFAULT_SWAP_DEGREES,
            formFactor = FoldableFormFactor.FLIP,
            angularSpeedDps = 6f,
        )
        assertTrue(slowHoverTilt < fastUnfoldTilt && slowHoverTilt > 0f)

        val normalSettle = stepFoldableUnfoldTilt(
            currentTiltDegrees = 16f,
            targetTiltDegrees = 0f,
            dtSeconds = 1f / 60f,
            isSettlingToRest = true,
            isSettlingInHoverZone = false,
        )
        val hoverSettle = stepFoldableUnfoldTilt(
            currentTiltDegrees = 16f,
            targetTiltDegrees = 0f,
            dtSeconds = 1f / 60f,
            isSettlingToRest = true,
            isSettlingInHoverZone = true,
        )
        assertTrue(hoverSettle < normalSettle)
    }

    @Test
    fun `vertical pane parallax activates on horizontal flip and tabletop hinges with mirrored rotationX`() {
        assertTrue(
            shouldApplyFoldableHingePaneParallax(
                enabled = true,
                isDualPane = true,
                hingeOrientation = AppHingeOrientation.Horizontal,
                side = FoldableHingePaneSide.Top,
            )
        )
        assertFalse(
            shouldApplyFoldableHingePaneParallax(
                enabled = true,
                isDualPane = true,
                hingeOrientation = AppHingeOrientation.Vertical,
                side = FoldableHingePaneSide.Top,
            )
        )
        val top = resolveFoldableHingePaneTransform(
            progress = 1f,
            side = FoldableHingePaneSide.Top,
            rootFrostedEffectActive = false,
        )
        val bottom = resolveFoldableHingePaneTransform(
            progress = 1f,
            side = FoldableHingePaneSide.Bottom,
            rootFrostedEffectActive = false,
        )
        assertEquals(-top.rotationXDegrees, bottom.rotationXDegrees)
        assertEquals(-top.translationYDp, bottom.translationYDp)
        assertEquals(0f, top.rotationYDegrees)
        assertTrue(top.scale < 1f && top.rotationXDegrees < 0f && bottom.rotationXDegrees > 0f)
    }

    @Test
    fun `hinge candidate selection prevents vendor private sensor from hijacking standard hinge angle`() {
        val nowMs = 2_000L
        val standardIndex = selectPreferredHingeCandidateIndex(
            listOf(
                FoldableHingeCandidateDescriptor(
                    isStandard = true,
                    looksCoarse = false,
                    resolutionDegrees = 1f,
                    lastSampleAtMs = 1_950L,
                ),
                FoldableHingeCandidateDescriptor(
                    isStandard = false,
                    looksCoarse = false,
                    resolutionDegrees = 0.01f,
                    lastSampleAtMs = nowMs,
                ),
            ),
            nowMs = nowMs,
        )
        assertEquals(0, standardIndex)

        val nonCoarseVendorIndex = selectPreferredHingeCandidateIndex(
            listOf(
                FoldableHingeCandidateDescriptor(
                    isStandard = true,
                    looksCoarse = true,
                    resolutionDegrees = 1f,
                    lastSampleAtMs = 1_950L,
                ),
                FoldableHingeCandidateDescriptor(
                    isStandard = false,
                    looksCoarse = false,
                    resolutionDegrees = 1f,
                    lastSampleAtMs = nowMs,
                ),
            ),
            nowMs = nowMs,
        )
        assertEquals(1, nonCoarseVendorIndex)
    }

    @Test
    fun `a silent preferred hinge sensor yields to a live sensor`() {
        val standard = FoldableHingeCandidateDescriptor(
            isStandard = true,
            looksCoarse = false,
            resolutionDegrees = 1f,
            lastSampleAtMs = 1_000L,
        )
        val vendor = FoldableHingeCandidateDescriptor(
            isStandard = false,
            looksCoarse = true,
            resolutionDegrees = 90f,
            lastSampleAtMs = 2_000L,
        )
        assertEquals(1, selectPreferredHingeCandidateIndex(listOf(standard, vendor), nowMs = 2_000L))
        assertEquals(null, selectPreferredHingeCandidateIndex(listOf(standard, vendor), nowMs = 3_000L))
    }

    @Test
    fun `half-opened posture pulses when no recent fine movement and backdrop pause ignores imperceptible tilt`() {
        assertTrue(
            shouldPulseTiltOnPostureHalfOpened(
                previousPosture = AppFoldPosture.Flat,
                nextPosture = AppFoldPosture.Book,
                isCoarseSensor = false,
                hasRecentFineMovement = false,
            )
        )
        assertFalse(
            shouldPulseTiltOnPostureHalfOpened(
                previousPosture = AppFoldPosture.Flat,
                nextPosture = AppFoldPosture.Book,
                isCoarseSensor = false,
                hasRecentFineMovement = true,
            )
        )
        assertFalse(shouldPauseChromeBackdropDuringFold(tiltDegrees = 1.2f, rootFrostedEffectActive = true))
        assertTrue(shouldPauseChromeBackdropDuringFold(tiltDegrees = 3.0f, rootFrostedEffectActive = true))
    }

    @Test
    fun `entering half-open from the cover can pulse while an initial half-open posture stays still`() {
        assertTrue(shouldPulseTiltOnPostureHalfOpened(AppFoldPosture.None, AppFoldPosture.Book, isCoarseSensor = true))
        assertFalse(shouldPulseTiltOnPostureHalfOpened(null, AppFoldPosture.Book, isCoarseSensor = true))
    }

    @Test
    fun `gyroscope hinge axis rate remaps across display rotations and detent haptic upgrades on API 34`() {
        assertEquals(2f, resolveGyroHingeAxisRate(gyroX = 1f, gyroY = 2f, isHorizontalHinge = false, displayRotation = Surface.ROTATION_0))
        assertEquals(1f, resolveGyroHingeAxisRate(gyroX = 1f, gyroY = 2f, isHorizontalHinge = false, displayRotation = Surface.ROTATION_90))
        assertEquals(-2f, resolveGyroHingeAxisRate(gyroX = 1f, gyroY = 2f, isHorizontalHinge = false, displayRotation = Surface.ROTATION_180))
        assertEquals(-1f, resolveGyroHingeAxisRate(gyroX = 1f, gyroY = 2f, isHorizontalHinge = false, displayRotation = Surface.ROTATION_270))
        assertEquals(-2f, resolveGyroHingeAxisRate(gyroX = 1f, gyroY = 2f, isHorizontalHinge = true, displayRotation = Surface.ROTATION_90))
        assertEquals(2f, resolveGyroHingeAxisRate(gyroX = 1f, gyroY = 2f, isHorizontalHinge = true, displayRotation = Surface.ROTATION_270))

        assertEquals(HapticFeedbackConstants.CLOCK_TICK, resolveFoldableDetentHapticConstant(Build.VERSION_CODES.TIRAMISU))
        assertEquals(HapticFeedbackConstants.SEGMENT_TICK, resolveFoldableDetentHapticConstant(Build.VERSION_CODES.UPSIDE_DOWN_CAKE))
    }

    @Test
    fun `diagnostics report formats device, sensor candidates, hinge bounds, and shader readiness`() {
        val report = formatFoldableHingeDiagnosticsReport(
            manufacturer = "Xiaomi",
            model = "26018FOLD",
            androidRelease = "17",
            sdkInt = 37,
            displayRole = AppFoldableDisplayRole.Inner,
            formFactor = FoldableFormFactor.BOOK,
            posture = AppFoldPosture.Book,
            displayRotation = Surface.ROTATION_0,
            windowWidthDp = 840,
            windowHeightDp = 920,
            hingeOrientation = AppHingeOrientation.Vertical,
            hingeBoundsText = "[1080,0-1080,2400]",
            activeSensorName = "Hinge Angle",
            isStandardSensor = true,
            isCoarseSensor = false,
            latestAngleDegrees = 112,
            shadersReady = true,
            isHardwareAccelerated = true,
            candidateSummaries = listOf("Hinge Angle(type=36,std=true,res=1.0,wake=false,reg=true,ev=12)"),
            gateSummary = "user=true,supported=true,reduceMotion=false,entrance=true",
            sensorRegistered = true,
            maxObservedTiltDegrees = 18.4f,
            appliedRenderFrames = 42L,
            maxAppliedTiltDegrees = 18.2f,
            lastAppliedGeometry = "hinge=1080px,side=0,horiz=false,maxR=72px",
            shaderError = null,
        )
        assertTrue(report.contains("Xiaomi 26018FOLD"))
        assertTrue(report.contains("role=Inner, form=BOOK, posture=Book"))
        assertTrue(report.contains("bounds=[1080,0-1080,2400]"))
        assertTrue(report.contains("Gates: user=true,supported=true,reduceMotion=false,entrance=true"))
        assertTrue(report.contains("active=Hinge Angle (reg=true, standard=true, coarse=false, angle=112°, maxTilt=18.4°)"))
        assertTrue(report.contains("Candidates (1): Hinge Angle(type=36,std=true,res=1.0,wake=false,reg=true,ev=12)"))
        assertTrue(report.contains("Render: appliedFrames=42, maxAppliedTilt=18.2°, lastGeo=hinge=1080px,side=0,horiz=false,maxR=72px"))
        assertTrue(report.contains("Shader: ready=true, hwAccel=true"))
    }

    @Test
    fun `video detail does not reattach shared element after leaving half-folded posture`() {
        assertTrue(
            com.android.purebilibili.feature.video.screen.shouldAttachVideoDetailSharedElementAfterPosture(
                foldPosture = com.android.purebilibili.core.ui.adaptive.AdaptiveFoldPosture.Flat,
                hasEnteredFoldedPosture = false,
            )
        )
        assertFalse(
            com.android.purebilibili.feature.video.screen.shouldAttachVideoDetailSharedElementAfterPosture(
                foldPosture = com.android.purebilibili.core.ui.adaptive.AdaptiveFoldPosture.Book,
                hasEnteredFoldedPosture = false,
            )
        )
        assertFalse(
            com.android.purebilibili.feature.video.screen.shouldAttachVideoDetailSharedElementAfterPosture(
                foldPosture = com.android.purebilibili.core.ui.adaptive.AdaptiveFoldPosture.Flat,
                hasEnteredFoldedPosture = true,
            )
        )
    }

    @Test
    fun `binary rest-to-rest jump, early coarse step, short-stop handoff, and compact standard-to-inner transitions are caught`() {
        val binaryUnfold = evaluateFoldableHingeSample(
            FoldableHingeSampleInput(
                previousRawAngle = 0f,
                lastSignificantAngle = 0f,
                nextAngle = 180f,
                stalled = false,
                stallAngle = null,
                wasAtRestPose = true,
                wasActivelyUnfolding = false,
                nowMs = 2_000L,
                lastDetentAtMs = 0L,
            )
        )
        assertTrue(binaryUnfold.moved)
        assertTrue(binaryUnfold.crossedOppositeRestPose)
        assertTrue(binaryUnfold.triggerFlatDetent)

        assertTrue(isCoarseHingeAngleSensor(resolutionDegrees = 0f, hasObservedFineAngle = false))
        assertFalse(isCoarseHingeAngleSensor(resolutionDegrees = 0f, hasObservedFineAngle = true))
        assertFalse(
            isLikelyFineHingeStep(
                isCoarseSensor = false,
                previousAngleDegrees = 0f,
                nextAngleDegrees = 90f,
                hasObservedFineAngle = false,
            )
        )
        assertTrue(
            isLikelyFineHingeStep(
                isCoarseSensor = false,
                previousAngleDegrees = 40f,
                nextAngleDegrees = 45f,
                hasObservedFineAngle = false,
            )
        )

        assertTrue(shouldTriggerShortStopResumePulse(stoppedDurationMs = 600L, angleBeforeStop = 0f, firstAngleAfterResume = 175f))
        assertFalse(shouldTriggerShortStopResumePulse(stoppedDurationMs = 5_000L, angleBeforeStop = 0f, firstAngleAfterResume = 175f))
        assertFalse(shouldTriggerShortStopResumePulse(stoppedDurationMs = 400L, angleBeforeStop = 176f, firstAngleAfterResume = 178f))

        val compactCoverHistory = FoldableUnfoldDisplayRoleHistory()
        assertFalse(compactCoverHistory.update(AppFoldableDisplayRole.Standard, shortSideDp = 412))
        assertTrue(compactCoverHistory.update(AppFoldableDisplayRole.Inner, shortSideDp = 760))

        val wideLaunchHistory = FoldableUnfoldDisplayRoleHistory()
        assertFalse(wideLaunchHistory.update(AppFoldableDisplayRole.Standard, shortSideDp = 760))
        assertFalse(wideLaunchHistory.update(AppFoldableDisplayRole.Inner, shortSideDp = 760))
    }

    @Test
    fun `diagnostic analyzer pinpoints silent HyperOS sensors, multi-window, ON_STOP, and low-blur blocks while avoiding unmounted shader and stationary stream false positives`() {
        val silentFindings = diagnoseFoldableUnfoldIssues(
            FoldableDiagnosticSnapshot(
                sdkInt = Build.VERSION_CODES.UPSIDE_DOWN_CAKE,
                supported = true,
                hasFeatureHingeAngle = true,
                userEnabled = true,
                reduceMotion = false,
                isInMultiWindowMode = false,
                isInPipMode = false,
                isHardwareAccelerated = true,
                shadersReady = true,
                shaderError = null,
                candidateCount = 1,
                sensorRegistered = true,
                isCoarseSensor = false,
                totalRawHingeEvents = 0L,
                gyroRegistered = true,
                gyroEventCount = 0L,
                lifecycleStopCount = 1,
                appliedRenderFrames = 0L,
            )
        )
        assertTrue(silentFindings.any { it.code == FoldableDiagnosticIssueCode.SENSOR_SILENT_PERMISSION_OR_HAL })
        assertTrue(silentFindings.any { it.code == FoldableDiagnosticIssueCode.LIFECYCLE_STOPPED_DURING_SWITCH })

        val reduceMotionUnmountedFindings = diagnoseFoldableUnfoldIssues(
            FoldableDiagnosticSnapshot(
                sdkInt = Build.VERSION_CODES.UPSIDE_DOWN_CAKE,
                supported = true,
                hasFeatureHingeAngle = true,
                userEnabled = true,
                reduceMotion = true,
                isInMultiWindowMode = false,
                isInPipMode = false,
                isHardwareAccelerated = true,
                shadersReady = false,
                shaderError = null,
                candidateCount = 2,
                sensorRegistered = true,
                isCoarseSensor = false,
                totalRawHingeEvents = 164L,
                movedHingeEvents = 0L,
                hasObservedHingeInteraction = false,
            )
        )
        assertTrue(reduceMotionUnmountedFindings.any { it.code == FoldableDiagnosticIssueCode.SYSTEM_REDUCE_MOTION })
        assertFalse(reduceMotionUnmountedFindings.any { it.code == FoldableDiagnosticIssueCode.SHADER_COMPILE_FAILED })
        assertFalse(reduceMotionUnmountedFindings.any { it.code == FoldableDiagnosticIssueCode.SENSOR_EVENTS_NOT_MOVING })

        val blockedFindings = diagnoseFoldableUnfoldIssues(
            FoldableDiagnosticSnapshot(
                sdkInt = Build.VERSION_CODES.UPSIDE_DOWN_CAKE,
                supported = true,
                hasFeatureHingeAngle = true,
                userEnabled = true,
                reduceMotion = false,
                isInMultiWindowMode = true,
                isInPipMode = false,
                isHardwareAccelerated = true,
                shadersReady = true,
                shaderError = null,
                candidateCount = 1,
                sensorRegistered = false,
                isCoarseSensor = false,
                maxObservedTiltDegrees = 14f,
                appliedRenderFrames = 0L,
                renderBlockedByLowBlurCount = 8L,
            )
        )
        assertTrue(blockedFindings.any { it.code == FoldableDiagnosticIssueCode.MULTI_WINDOW_BLOCKED })
        assertTrue(blockedFindings.any { it.code == FoldableDiagnosticIssueCode.RENDER_BLOCKED_BY_LOW_BLUR_BUDGET })

        val healthyFindings = diagnoseFoldableUnfoldIssues(
            FoldableDiagnosticSnapshot(
                sdkInt = Build.VERSION_CODES.UPSIDE_DOWN_CAKE,
                supported = true,
                hasFeatureHingeAngle = true,
                userEnabled = true,
                reduceMotion = false,
                isInMultiWindowMode = false,
                isInPipMode = false,
                isHardwareAccelerated = true,
                shadersReady = true,
                shaderError = null,
                candidateCount = 1,
                sensorRegistered = true,
                isCoarseSensor = false,
                totalRawHingeEvents = 164L,
                movedHingeEvents = 0L,
                hasObservedHingeInteraction = false,
            )
        )
        assertEquals(listOf(FoldableDiagnosticIssueCode.HEALTHY_ACTIVE), healthyFindings.map { it.code })

        val diagSearchWhenUnsupported = resolveSettingsSearchResults(
            query = "折叠屏诊断",
            includeFoldableUnfoldSettings = false,
        )
        assertTrue(diagSearchWhenUnsupported.any { it.settingId == "diagnostics.foldable_unfold_diagnostics" })
    }
}
