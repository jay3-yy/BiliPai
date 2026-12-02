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
                uiEntranceAnimationEnabled = true,
            )
        )
        assertFalse(
            shouldMountFoldableUnfoldShaderLayer(
                sdkInt = Build.VERSION_CODES.TIRAMISU,
                enabledByUser = true,
                supported = true,
                reduceMotion = true,
                uiEntranceAnimationEnabled = true,
            )
        )
        assertFalse(
            shouldEnableFoldableUnfoldEffect(
                enabledByUser = true,
                supported = true,
                reduceMotion = false,
                uiEntranceAnimationEnabled = true,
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
                uiEntranceAnimationEnabled = true,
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
            hingeAngleDegrees = 19f,
            displayRole = AppFoldableDisplayRole.Cover,
            isHingeMoving = true,
        )
        assertTrue(midCoverTilt in 8f..12f)
        assertEquals(
            0f,
            resolveFoldableUnfoldTargetTiltDegrees(
                hingeAngleDegrees = 5f,
                displayRole = AppFoldableDisplayRole.Cover,
                isHingeMoving = true,
            )
        )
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
    fun `coarse sensor detection catches declared resolution and runtime 0-90-180 stops and blocks swap learning`() {
        assertTrue(isCoarseHingeAngleSensor(resolutionDegrees = 90f))
        assertFalse(isCoarseHingeAngleSensor(resolutionDegrees = 1f, observedEventCount = 2, distinctRoundedAngles = setOf(0, 90)))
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
            gyroMovingSideHint = 1,
        )
        assertEquals(1f, innerAutoGyro.paneSide)
    }

    @Test
    fun `gyroscope hint distinguishes stationary vs moving half and falls back to symmetric when balanced`() {
        assertEquals(-1, resolveGyroMovingPaneSideHint(gyroAxisRadPerSec = 0.05f, hingeVelocityDps = 120f))
        assertEquals(1, resolveGyroMovingPaneSideHint(gyroAxisRadPerSec = 1.9f, hingeVelocityDps = 120f))
        assertEquals(0, resolveGyroMovingPaneSideHint(gyroAxisRadPerSec = 0.9f, hingeVelocityDps = 120f))
        assertEquals(0, resolveGyroMovingPaneSideHint(gyroAxisRadPerSec = 1.5f, hingeVelocityDps = 8f))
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
        val standardIndex = selectPreferredHingeCandidateIndex(
            listOf(
                FoldableHingeCandidateDescriptor(
                    isStandard = true,
                    looksCoarse = false,
                    resolutionDegrees = 1f,
                    eventCount = 3,
                ),
                FoldableHingeCandidateDescriptor(
                    isStandard = false,
                    looksCoarse = false,
                    resolutionDegrees = 0.01f,
                    eventCount = 2,
                ),
            )
        )
        assertEquals(0, standardIndex)

        val nonCoarseVendorIndex = selectPreferredHingeCandidateIndex(
            listOf(
                FoldableHingeCandidateDescriptor(
                    isStandard = true,
                    looksCoarse = true,
                    resolutionDegrees = 1f,
                    eventCount = 8,
                ),
                FoldableHingeCandidateDescriptor(
                    isStandard = false,
                    looksCoarse = false,
                    resolutionDegrees = 1f,
                    eventCount = 8,
                ),
            )
        )
        assertEquals(1, nonCoarseVendorIndex)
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
}
