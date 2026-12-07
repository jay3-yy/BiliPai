package com.android.purebilibili.core.ui

import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.ui.unit.IntOffset

import com.android.purebilibili.core.theme.AppUiStyle
import com.android.purebilibili.core.theme.resolveAndroidNativeChromeTokens
import com.android.purebilibili.core.ui.motion.AppMotionTokens
import com.android.purebilibili.core.ui.motion.AppMotionEasing
import com.android.purebilibili.core.ui.motion.inverseRubberBandDistance
import com.android.purebilibili.core.ui.motion.iosMorphTween
import com.android.purebilibili.core.ui.motion.navigationSlideSpring
import com.android.purebilibili.core.ui.motion.pullRefreshReleaseSpring
import com.android.purebilibili.core.ui.motion.resolveElasticPullStep
import com.android.purebilibili.core.ui.motion.resolveLongPressAnticipationScale
import com.android.purebilibili.core.ui.motion.rubberBandDistance
import com.android.purebilibili.core.ui.motion.rubberBandSlopeAtOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AppMotionTokensTest {

    @Test
    fun iosMorphSpec_usesSharedAppleEaseInOutCurve() {
        val spec = iosMorphTween<Float>(260)

        assertEquals(260, spec.durationMillis)
        assertEquals(AppMotionEasing.IosEaseInOut, spec.easing)
    }

    @Test
    fun material3_standardSpec_isTween200ms() {
        val spec = AppMotionTokens.resolveStandardSpec<Float>(
            uiStyle = AppUiStyle.MATERIAL3
        )
        val tween = spec as? TweenSpec<Float>
            ?: error("expected TweenSpec, got ${spec::class.simpleName}")
        assertEquals(200, tween.durationMillis)
        assertEquals(com.android.purebilibili.core.ui.motion.AppMotionEasing.Md3Standard, tween.easing)
    }

    @Test
    fun miuix_standardSpec_isTween180ms() {
        val spec = AppMotionTokens.resolveStandardSpec<Float>(
            uiStyle = AppUiStyle.MIUIX
        )
        val tween = spec as? TweenSpec<Float>
            ?: error("expected TweenSpec, got ${spec::class.simpleName}")
        assertEquals(180, tween.durationMillis)
        assertEquals(com.android.purebilibili.core.ui.motion.AppMotionEasing.Continuity, tween.easing)
    }

    @Test
    fun material3_emphasizedSpec_isTween300ms() {
        val spec = AppMotionTokens.resolveEmphasizedSpec<Float>(
            uiStyle = AppUiStyle.MATERIAL3
        )
        val tween = spec as? TweenSpec<Float>
            ?: error("expected TweenSpec, got ${spec::class.simpleName}")
        assertEquals(300, tween.durationMillis)
        assertEquals(com.android.purebilibili.core.ui.motion.AppMotionEasing.Md3EmphasizedDecelerate, tween.easing)
    }

    @Test
    fun miuix_emphasizedSpec_isTween240ms() {
        val spec = AppMotionTokens.resolveEmphasizedSpec<Float>(
            uiStyle = AppUiStyle.MIUIX
        )
        val tween = spec as? TweenSpec<Float>
            ?: error("expected TweenSpec, got ${spec::class.simpleName}")
        assertEquals(240, tween.durationMillis)
    }

    @Test
    fun spatialSpec_keepsSharedElementSpringParameters() {
        val spec = AppMotionTokens.resolveSpatialSpec<androidx.compose.ui.geometry.Rect>()
        val spring = spec as? SpringSpec<androidx.compose.ui.geometry.Rect>
            ?: error("expected SpringSpec, got ${spec::class.simpleName}")

        assertEquals(0.82f, spring.dampingRatio, "spatial damping")
        assertEquals(380f, spring.stiffness, "spatial stiffness")
    }

    @Test
    fun chromeTokens_exposeMotionMillis() {
        val md3 = resolveAndroidNativeChromeTokens(AppUiStyle.MATERIAL3)
        val miuix = resolveAndroidNativeChromeTokens(AppUiStyle.MIUIX)

        assertEquals(200, md3.motionStandardMillis)
        assertEquals(300, md3.motionEmphasizedMillis)
        assertEquals(180, miuix.motionStandardMillis)
        assertEquals(240, miuix.motionEmphasizedMillis)
    }

    @Test
    fun material3_bottomSheetSlideSpec_usesStandardTween() {
        val spec = AppMotionTokens.resolveBottomSheetSlideSpec<Int>(
            uiStyle = AppUiStyle.MATERIAL3
        )
        val tween = spec as? TweenSpec<Int>
            ?: error("expected TweenSpec, got ${spec::class.simpleName}")
        assertEquals(200, tween.durationMillis)
    }

    @Test
    fun miuix_bottomSheetSlideSpec_usesDenserTween() {
        val spec = AppMotionTokens.resolveBottomSheetSlideSpec<Int>(
            uiStyle = AppUiStyle.MIUIX
        )
        val tween = spec as? TweenSpec<Int>
            ?: error("expected TweenSpec, got ${spec::class.simpleName}")
        assertEquals(180, tween.durationMillis)
    }

    @Test
    fun pullRefreshReleaseSpring_usesTightDampingForSmallRebound() {
        val spring = pullRefreshReleaseSpring()

        assertTrue(spring.dampingRatio >= 0.94f, "pull refresh release should not visibly bounce")
        assertTrue(spring.stiffness >= 480f, "pull refresh release should settle quickly")
    }

    @Test
    fun navigationSlideSpring_scalesStiffnessWithTargetDuration() {
        val fast = navigationSlideSpring(durationMillis = 220)
        val standard = navigationSlideSpring(durationMillis = 300)
        val slow = navigationSlideSpring(durationMillis = 350)

        assertEquals(1f, fast.dampingRatio)
        assertTrue(fast.stiffness > standard.stiffness)
        assertTrue(standard.stiffness > slow.stiffness)
        assertTrue(fast.stiffness >= 1_700f)
        assertTrue(standard.stiffness >= 900f)
        assertEquals(700f, slow.stiffness)
        assertEquals(IntOffset(1, 1), slow.visibilityThreshold)
    }

    @Test
    fun rubberBandCurve_approachesAsymptoteWithDiminishingResistanceAndExactInverse() {
        val maxOffset = 100f
        val d1 = rubberBandDistance(50f, maxOffset)
        val d2 = rubberBandDistance(100f, maxOffset)
        val dExtreme = rubberBandDistance(100_000f, maxOffset)

        assertTrue(d1 > 0f && d2 > d1, "rubber-band distance must increase monotonically")
        assertTrue(d2 - d1 < d1, "marginal displacement must shrink as pull deepens")
        assertTrue(dExtreme < maxOffset, "asymptotic curve must never hard-clamp onto maxOffset")
        assertEquals(100f, inverseRubberBandDistance(d2, maxOffset), 0.01f)

        val eps = 0.01f
        val numericalSlope = (rubberBandDistance(100f + eps, maxOffset) - d2) / eps
        assertEquals(numericalSlope, rubberBandSlopeAtOffset(d2, maxOffset), 0.002f)

        val pull = resolveElasticPullStep(currentOffset = 0f, dragDelta = 120f, maxOffset = maxOffset)
        val unwind = resolveElasticPullStep(currentOffset = pull.offsetPx, dragDelta = -200f, maxOffset = maxOffset)
        assertEquals(0f, unwind.offsetPx, 0.0001f)
        assertEquals(-120f, unwind.consumedDragPx, 0.01f)
    }

    @Test
    fun spatialAndEffectsChannels_preserveThemePhysicsBoundaries() {
        val miuixSpatial = AppMotionTokens.resolveSpatialStandardSpec<Float>(AppUiStyle.MIUIX)
        val md3Spatial = AppMotionTokens.resolveSpatialStandardSpec<Float>(AppUiStyle.MATERIAL3)
        val miuixPanel = AppMotionTokens.resolveInteractivePanelSpring(AppUiStyle.MIUIX)
        val md3Panel = AppMotionTokens.resolveInteractivePanelSpring(AppUiStyle.MATERIAL3)
        val md3Effects = AppMotionTokens.resolveEffectsSpec<Float>(AppUiStyle.MATERIAL3)
        val miuixEffects = AppMotionTokens.resolveEffectsSpec<Float>(AppUiStyle.MIUIX)

        assertTrue(miuixSpatial.dampingRatio > md3Spatial.dampingRatio)
        assertTrue(miuixPanel.dampingRatio >= 0.9f && md3Panel.dampingRatio >= 0.9f)
        assertEquals(0.001f, miuixPanel.visibilityThreshold)
        assertEquals(0.001f, md3Panel.visibilityThreshold)
        assertEquals(1f, md3Effects.dampingRatio, "effects channel must be critically damped without overshoot")
        assertEquals(1_600f, md3Effects.stiffness)
        assertEquals(1f, miuixEffects.dampingRatio, "Miuix effects channel must be critically damped without overshoot")
        assertTrue(miuixEffects.stiffness > md3Effects.stiffness)
    }

    @Test
    fun longPressAnticipationScale_appliesRestrainedSqueezeAndRespectsReduceMotion() {
        assertEquals(1f, resolveLongPressAnticipationScale(holding = false, reducedMotion = false))
        assertEquals(0.968f, resolveLongPressAnticipationScale(holding = true, reducedMotion = false), 0.0001f)
        assertEquals(1f, resolveLongPressAnticipationScale(holding = true, reducedMotion = true))
    }
}
