package com.android.purebilibili.core.ui.transition

import androidx.compose.animation.core.LinearEasing
import androidx.compose.ui.geometry.Rect
import androidx.datastore.preferences.core.preferencesOf
import com.android.purebilibili.core.store.CardBezier
import com.android.purebilibili.core.store.CardTransitionBlurRhythm
import com.android.purebilibili.feature.settings.CardMotionEditor
import com.android.purebilibili.feature.settings.editedBezier
import com.android.purebilibili.navigation3.sharedCardMotion
import com.android.purebilibili.core.store.CardTransitionCurve
import com.android.purebilibili.core.store.CardTransitionMotionConfig
import com.android.purebilibili.core.store.CardTransitionMotionPreset
import com.android.purebilibili.core.store.CardTransitionPresetCodec
import com.android.purebilibili.core.store.SavedCardTransitionPreset
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.navigation3.predictiveback.resolveVideoHeroNavMotion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import top.yukonga.miuix.kmp.nav.transition.NavSettleSpec

class CardTransitionMotionConfigTest {

    @Test
    fun changingOnlyBlurKeepsTheDefaultPageTimingButCustomReturnsOptIn() {
        val subtle = CardTransitionMotionConfig.Standard.copy(blurRhythm = CardTransitionBlurRhythm.SUBTLE)
        assertFalse(CardMotionTiming(subtle, 360).hasCustomTiming)
        assertTrue(CardMotionTiming(subtle.copy(returnDurationRatio = 0.95f), 360).hasCustomTiming)
        assertTrue(CardMotionTiming(subtle.copy(durationMillis = 450), 450).hasCustomTiming)
    }

    @Test
    fun androidSharedAndPreviewUseTheSameDirectionAndDuration() {
        val config = CardTransitionMotionConfig.Standard.copy(
            preset = CardTransitionMotionPreset.CUSTOM,
            curve = CardTransitionCurve.LINEAR,
            returnDurationRatio = 0.75f,
            returnBezier = CardBezier(0.1f, 0.9f, 0.2f, 1f),
        )
        val timing = CardMotionTiming(config, 480)
        val entry = sharedCardMotion(timing, false)
        val pop = sharedCardMotion(timing, true)
        val open = entry.programmatic as NavSettleSpec.Tween
        val close = pop.programmatic as NavSettleSpec.Tween
        assertEquals(480, open.durationMillis)
        assertEquals(360, close.durationMillis)
        assertEquals(0.5f, timing.openness(0.5f, false), 0.0001f)
        assertTrue(timing.openness(0.5f, true) < 0.15f)
        for (i in 0..100) {
            val t = i / 100f
            assertEquals(open.easing.transform(t), timing.openness(t, false), 0.0001f)
            assertEquals(1f - close.easing.transform(t), timing.openness(t, true), 0.0001f)
        }
        assertTrue(pop.commit is NavSettleSpec.Spring)
        assertEquals(entry.cancel, pop.cancel)
    }

    @Test
    fun livelyKeepsTheShellMonotoneAndMinimalRespectsTheLandingFloor() {
        val minimal = CardTransitionMotionConfig.forPreset(CardTransitionMotionPreset.MINIMAL)
        assertEquals(240, minimal.durationMillis)
        assertEquals(220, CardMotionTiming(minimal, 240).returnMs)
        val lively = CardTransitionMotionConfig.forPreset(CardTransitionMotionPreset.LIVELY)
        assertEquals(310, CardMotionTiming(lively, 380).returnMs)
        assertEquals(1f, cardMotionInnerScale(lively, 0f), 0f)
        assertEquals(1f, cardMotionInnerScale(lively, 1f), 0f)
        assertTrue(cardMotionInnerScale(lively, 0.5f) > 1f)
        for (damping in listOf(0.85f, 1f, 1.35f)) for (stiffness in listOf(180f, 720f)) {
            val timing = CardMotionTiming(lively.copy(springDamping = damping, springStiffness = stiffness), 380)
            val samples = (0..240).map { timing.openness(it / 240f, false) }
            assertEquals(0f, samples.first(), 0f)
            assertEquals(1f, samples.last(), 0f)
            assertTrue(samples.zipWithNext().all { (a, b) -> b >= a && b <= 1f })
            val commit = sharedCardMotion(timing, true).commit as NavSettleSpec.Spring
            assertEquals(damping.coerceAtLeast(1f), commit.dampingRatio, 0.0001f)
            assertTrue(commit.clampOvershoot)
        }
    }

    @Test
    fun oneDragIsOneUndoStepAndSwitchingPresetsKeepsCustomDraft() {
        val editor = CardMotionEditor(CardTransitionMotionConfig.Standard)
        val point = CardBezier(0.12f, 0.7f, 0.22f, 1f)
        editor.draft = editor.draft.editedBezier(point, false)
        editor.draft = editor.draft.editedBezier(point.copy(y1 = 0.85f), false)
        editor.commit()
        val custom = editor.draft
        editor.step(true)
        assertEquals(CardTransitionMotionConfig.Standard, editor.draft)
        assertFalse(editor.canUndo)
        editor.step(false)
        assertEquals(custom, editor.draft)
        editor.draft = CardTransitionMotionConfig.forPreset(CardTransitionMotionPreset.MINIMAL)
        editor.commit()
        assertEquals(custom, editor.custom)
        editor.step(true)
        editor.draft = editor.draft.editedBezier(point, true)
        editor.commit()
        assertFalse(editor.canRedo)
        assertEquals(0.85f, editor.draft.bezierY1, 0f)
        assertEquals(point, editor.draft.returnBezier)
    }

    @Test
    fun persistedCustomDraftIsRestoredWithoutOverwritingANewerEdit() {
        val persisted = CardTransitionMotionConfig.forPreset(CardTransitionMotionPreset.LIVELY)
            .copy(preset = CardTransitionMotionPreset.CUSTOM)
        val editor = CardMotionEditor(CardTransitionMotionConfig.Standard, persisted)
        assertEquals(persisted, editor.custom)

        val current = persisted.copy(springDamping = 0.95f)
        assertEquals(current, CardMotionEditor(current, persisted).custom)

        val newer = persisted.copy(springDamping = 0.93f)
        editor.draft = newer
        editor.commit()
        editor.seedCustom(persisted)
        assertEquals(newer, editor.custom)

        val empty = CardMotionEditor(CardTransitionMotionConfig.Standard)
        empty.seedCustom(persisted)
        assertEquals(persisted, empty.custom)
    }

    @Test
    fun advancedPresetSurvivesSharingAndOldPayloadsRemainLinked() {
        val point = CardBezier(0.12f, 0.4f, 0.38f, 1f)
        assertEquals(point, CardBezier.parse(point.css()))
        assertEquals(point, CardBezier.parse("0.12, .4, .38, 1"))
        assertNull(CardBezier.parse("0,NaN,0,1"))
        assertNull(CardBezier.parse("cubic-bezier(0,1,0,1.5)"))
        val config = CardTransitionMotionConfig.forPreset(CardTransitionMotionPreset.LIVELY)
            .copy(preset = CardTransitionMotionPreset.CUSTOM, returnBezier = point)
        val payload = CardTransitionPresetCodec.encodeSharePayload("spring", config)
        assertEquals(config, CardTransitionPresetCodec.decodeSharePayload(payload)?.config)
        val old = requireNotNull(CardTransitionPresetCodec.decodeSharePayload(
            """{"name":"old","curve":"custom_bezier","bezierX1":0.1,"durationMillis":360}""",
        )).config
        assertFalse(old.springEnabled)
        assertNull(old.returnBezier)
        assertEquals(old.bezierX1, old.returnPoints().x1, 0f)
    }

    @Test
    fun settingsReadMigratesOldCustomConfigAndRestoresAdvancedFields() {
        val old = SettingsManager.readCardTransitionMotionConfig(preferencesOf(
            SettingsManager.KEY_CARD_TRANSITION_MOTION_PRESET to CardTransitionMotionPreset.CUSTOM.storageValue,
            SettingsManager.KEY_CARD_TRANSITION_MOTION_CURVE to CardTransitionCurve.CUSTOM_BEZIER.storageValue,
            SettingsManager.KEY_CARD_TRANSITION_MOTION_DURATION_MS to 420,
            SettingsManager.KEY_CARD_TRANSITION_MOTION_BEZIER_X1 to 0.1f,
        ))
        assertFalse(old.springEnabled)
        assertNull(old.returnBezier)
        assertEquals(0.1f, old.bezierX1, 0f)
        assertEquals(CardTransitionMotionConfig.Standard.returnDurationRatio, old.returnDurationRatio, 0f)

        val point = CardBezier(0.08f, 0.82f, 0.18f, 1f)
        val advanced = SettingsManager.readCardTransitionMotionConfig(preferencesOf(
            SettingsManager.KEY_CARD_TRANSITION_MOTION_PRESET to CardTransitionMotionPreset.CUSTOM.storageValue,
            SettingsManager.KEY_CARD_TRANSITION_MOTION_CURVE to CardTransitionCurve.STANDARD.storageValue,
            SettingsManager.KEY_CARD_TRANSITION_MOTION_RETURN_BEZIER to point.css(),
            SettingsManager.KEY_CARD_TRANSITION_MOTION_SPRING_ENABLED to true,
            SettingsManager.KEY_CARD_TRANSITION_MOTION_SPRING_DAMPING to 0.91f,
            SettingsManager.KEY_CARD_TRANSITION_MOTION_SPRING_STIFFNESS to 510f,
        ))
        assertEquals(point, advanced.returnBezier)
        assertTrue(advanced.springEnabled)
        assertEquals(0.91f, advanced.springDamping, 0f)
        assertEquals(510f, advanced.springStiffness, 0f)

        val builtIn = SettingsManager.readCardTransitionMotionConfig(preferencesOf(
            SettingsManager.KEY_CARD_TRANSITION_MOTION_PRESET to CardTransitionMotionPreset.LIVELY.storageValue,
            SettingsManager.KEY_CARD_TRANSITION_MOTION_SPRING_ENABLED to false,
        ))
        assertTrue(builtIn.springEnabled)
        assertEquals(380, builtIn.durationMillis)

        val draft = point.let {
            CardTransitionMotionConfig.Standard.copy(
                preset = CardTransitionMotionPreset.CUSTOM,
                returnBezier = it,
            )
        }
        val storedDraft = SettingsManager.readCardTransitionCustomDraft(preferencesOf(
            SettingsManager.KEY_CARD_TRANSITION_MOTION_CUSTOM_DRAFT to
                CardTransitionPresetCodec.encodeSharePayload("draft", draft),
        ))
        assertEquals(draft, storedDraft)
    }

    @Test
    fun builtInPresets_resolveDistinctDurationsAndCurves_withStandardMatchingDefault() {
        val standard = CardTransitionMotionConfig.forPreset(CardTransitionMotionPreset.STANDARD)
        val elegant = CardTransitionMotionConfig.forPreset(CardTransitionMotionPreset.ELEGANT)
        val snappy = CardTransitionMotionConfig.forPreset(CardTransitionMotionPreset.SNAPPY)
        val fluid = CardTransitionMotionConfig.forPreset(CardTransitionMotionPreset.FLUID)

        assertTrue(standard.isDefaultStandard)
        assertEquals(360, standard.durationMillis)
        assertEquals(CardTransitionCurve.STANDARD, standard.curve)

        assertFalse(elegant.isDefaultStandard)
        assertTrue(elegant.durationMillis > standard.durationMillis)
        assertEquals(CardTransitionCurve.ELEGANT, elegant.curve)

        assertTrue(snappy.durationMillis < standard.durationMillis)
        assertEquals(CardTransitionCurve.SNAPPY, snappy.curve)

        assertTrue(fluid.durationMillis > standard.durationMillis)
        assertEquals(CardTransitionCurve.FLUID, fluid.curve)
    }

    @Test
    fun normalization_clampsOutOfRangeDurationReturnRatioAndBezierCoords() {
        val normalized = CardTransitionMotionConfig(
            preset = CardTransitionMotionPreset.CUSTOM,
            curve = CardTransitionCurve.CUSTOM_BEZIER,
            durationMillis = 50,
            returnDurationRatio = 3.5f,
            bezierX1 = -0.4f,
            bezierY1 = Float.NaN,
            bezierX2 = 1.8f,
            bezierY2 = Float.POSITIVE_INFINITY,
        ).normalized()

        assertEquals(CardTransitionMotionConfig.MIN_DURATION_MILLIS, normalized.durationMillis)
        assertEquals(CardTransitionMotionConfig.MAX_RETURN_RATIO, normalized.returnDurationRatio, 0.0001f)
        assertEquals(0f, normalized.bezierX1, 0.0001f)
        assertEquals(CardTransitionMotionConfig.DEFAULT_BEZIER_Y1, normalized.bezierY1, 0.0001f)
        assertEquals(1f, normalized.bezierX2, 0.0001f)
        assertEquals(CardTransitionMotionConfig.DEFAULT_BEZIER_Y2, normalized.bezierY2, 0.0001f)
    }

    @Test
    fun heroMotionSpec_respectsReturnDurationRatioAndCurveSelection() {
        val elegant = CardTransitionMotionConfig.forPreset(CardTransitionMotionPreset.ELEGANT)
        val speedSettings = VideoSharedTransitionSpeedSettings.fromMotionConfig(elegant)
        val duration = resolveVideoSharedTransitionDurationMillis(speedSettings)
        val hero = resolveVideoHeroMotionSpec(duration, motionConfig = elegant)

        assertEquals(460, hero.enterDurationMillis)
        assertEquals(396, hero.returnDurationMillis)
        assertFalse(hero.usesExplicitCurveTween)

        val enterMid = hero.enterSpatialSpec.transform(0.5f)
        val standardMid = resolveVideoHeroMotionSpec(360).enterSpatialSpec.transform(0.5f)
        assertTrue(enterMid != standardMid)
    }

    @Test
    fun morphSprings_preserveDefaultSingletonForStandardAndUseTweenForLinearAndBezier() {
        val defaultHero = resolveVideoHeroMotionSpec(360)
        assertSame(VideoCardMorphSprings.default, VideoCardMorphSprings.forHeroMotionSpec(defaultHero))

        val linearConfig = CardTransitionMotionConfig(
            preset = CardTransitionMotionPreset.CUSTOM,
            curve = CardTransitionCurve.LINEAR,
            durationMillis = 400,
            returnDurationRatio = 1.0f,
        )
        val linearHero = resolveVideoHeroMotionSpec(400, motionConfig = linearConfig)
        assertTrue(linearHero.usesExplicitCurveTween)
        assertSame(LinearEasing, linearHero.enterSpatialSpec)

        val linearSprings = VideoCardMorphSprings.forHeroMotionSpec(linearHero)
        assertNotNull(linearSprings.openCurveTween)
        assertNotNull(linearSprings.closeCurveTween)
        assertTrue(linearSprings.enterLifetime.dampingRatio >= 1f)
        assertTrue(linearSprings.returnLifetime.dampingRatio >= 1f)

        val navMotion = resolveVideoHeroNavMotion(linearHero, returning = false)
        assertTrue(navMotion.programmatic is NavSettleSpec.Tween)
        assertTrue(navMotion.commit is NavSettleSpec.Spring)

        // Programmatic open with linear curve advances linearly to 0.5 at 200ms of 400ms.
        val physics = VideoCardMorphPhysics()
        val opening = Any()
        val mid = physics.sample(
            driverDepth = 0.5f,
            settlement = opening,
            targetDepth = 1f,
            elapsedNanos = 200_000_000L,
            gestureActive = false,
            frameNanos = 200_000_000L,
            springs = linearSprings,
        )
        assertEquals(0.5f, mid.position, 0.01f)
        assertEquals(0.5f, mid.size, 0.01f)
    }

    @Test
    fun independentReturnCurveDoesNotRetimeTheOpeningSpring() {
        val config = CardTransitionMotionConfig.Standard.copy(
            preset = CardTransitionMotionPreset.CUSTOM,
            returnBezier = CardBezier(0.12f, 0.86f, 0.28f, 1f),
        )
        val hero = resolveVideoHeroMotionSpec(360, motionConfig = config)
        assertFalse(hero.usesExplicitEnterCurveTween)
        assertTrue(hero.usesExplicitReturnCurveTween)

        val springs = VideoCardMorphSprings.forHeroMotionSpec(hero)
        assertNull(springs.openCurveTween)
        assertNotNull(springs.closeCurveTween)
        assertTrue(resolveVideoHeroNavMotion(hero, returning = false).programmatic is NavSettleSpec.Spring)
        assertTrue(resolveVideoHeroNavMotion(hero, returning = true).programmatic is NavSettleSpec.Tween)
    }

    @Test
    fun customBezierConfig_drivesSharedBoundsSpecAndDistinctCurves() {
        val customConfig = CardTransitionMotionConfig(
            preset = CardTransitionMotionPreset.CUSTOM,
            curve = CardTransitionCurve.CUSTOM_BEZIER,
            durationMillis = 500,
            returnDurationRatio = 0.70f,
            bezierX1 = 0.10f,
            bezierY1 = 0.90f,
            bezierX2 = 0.20f,
            bezierY2 = 1.00f,
        )
        val speedSettings = VideoSharedTransitionSpeedSettings.fromMotionConfig(customConfig)
        val motion = resolveVideoCardSharedTransitionMotionSpec(
            sourceRoute = "home",
            transitionEnabled = true,
            speedSettings = speedSettings,
        )
        assertEquals(500, motion.durationMillis)
        val boundsSpec = videoSharedElementBoundsTransformSpec(
            motion = motion,
            initialBounds = Rect(0f, 0f, 100f, 100f),
            targetBounds = Rect(0f, 0f, 400f, 400f),
        )
        assertNotNull(boundsSpec)

        val elegantSprings = VideoCardMorphSprings.forHeroMotionSpec(
            resolveVideoHeroMotionSpec(460, motionConfig = CardTransitionMotionConfig.forPreset(CardTransitionMotionPreset.ELEGANT)),
        )
        assertNull(elegantSprings.openCurveTween)
        assertTrue(elegantSprings.openSize.dampingRatio > VideoCardMorphSprings.default.openSize.dampingRatio)
    }

    @Test
    fun explicitCurveMode_preservesMaskBeforeBlurOnOpenAndFastBlurClearOnReturn() {
        val linearConfig = CardTransitionMotionConfig(
            preset = CardTransitionMotionPreset.CUSTOM,
            curve = CardTransitionCurve.LINEAR,
            durationMillis = 400,
            returnDurationRatio = 0.85f,
        )
        val springs = VideoCardMorphSprings.forHeroMotionSpec(
            resolveVideoHeroMotionSpec(400, motionConfig = linearConfig),
        )
        val physics = VideoCardMorphPhysics()
        val opening = Any()
        val openMid = physics.sample(0.4f, opening, 1f, 160_000_000L, false, 160_000_000L, springs = springs)
        // 压暗（mask）先于模糊（effects）到位，保持光学层次。
        assertTrue(openMid.mask > openMid.effects)

        // 稳态后返回：背景模糊（effects）先于卡片位置清透，避免落位拖尾。
        physics.sample(1f, null, 1f, 0L, false, 500_000_000L, springs = springs)
        val closing = Any()
        val closeMid = physics.sample(0.5f, closing, 0f, 150_000_000L, false, 650_000_000L, springs = springs)
        assertTrue(closeMid.effects < closeMid.position)
    }

    @Test
    fun largeScreenAndFoldablePosture_scaleGracefullyWithoutExcessiveDuration() {
        val slowCustom = CardTransitionMotionConfig(
            preset = CardTransitionMotionPreset.CUSTOM,
            curve = CardTransitionCurve.ELEGANT,
            durationMillis = 900,
            returnDurationRatio = 0.90f,
        )
        val speedSettings = VideoSharedTransitionSpeedSettings.fromMotionConfig(slowCustom)
        val tabletInfo = VideoTransitionAdaptiveInfo(
            widthSizeClass = com.android.purebilibili.core.util.WindowWidthSizeClass.ExtraLarge,
        )
        val tabletDuration = resolveVideoSharedTransitionDurationMillis(speedSettings, tabletInfo)
        val tabletHero = resolveVideoHeroMotionSpec(
            baseDurationMillis = tabletDuration,
            sourceBounds = Rect(0f, 0f, 300f, 200f),
            targetBounds = Rect(0f, 0f, 1800f, 1100f),
            density = 2f,
            adaptiveInfo = tabletInfo,
            motionConfig = slowCustom,
        )
        assertTrue(tabletHero.enterDurationMillis <= 1050)
        assertTrue(tabletHero.springResponseScale > 1f)

        val foldableBookInfo = VideoTransitionAdaptiveInfo(
            widthSizeClass = com.android.purebilibili.core.util.WindowWidthSizeClass.Expanded,
            foldPosture = com.android.purebilibili.core.ui.adaptive.AdaptiveFoldPosture.Book,
        )
        val bookDuration = resolveVideoSharedTransitionDurationMillis(speedSettings, foldableBookInfo)
        assertTrue(bookDuration < tabletDuration)
    }

    @Test
    fun largeScreenScalingDisabled_keepsTabletDurationAndSpringEqualToPhone() {
        val fixedConfig = CardTransitionMotionConfig(
            preset = CardTransitionMotionPreset.ELEGANT,
            curve = CardTransitionCurve.ELEGANT,
            durationMillis = 460,
            returnDurationRatio = 0.86f,
            largeScreenDurationScalingEnabled = false,
        )
        val speedSettings = VideoSharedTransitionSpeedSettings.fromMotionConfig(fixedConfig)
        val phoneInfo = VideoTransitionAdaptiveInfo(
            widthSizeClass = com.android.purebilibili.core.util.WindowWidthSizeClass.Compact,
        )
        val tabletInfo = VideoTransitionAdaptiveInfo(
            widthSizeClass = com.android.purebilibili.core.util.WindowWidthSizeClass.ExtraLarge,
        )

        val phoneDuration = resolveVideoSharedTransitionDurationMillis(speedSettings, phoneInfo)
        val tabletDuration = resolveVideoSharedTransitionDurationMillis(speedSettings, tabletInfo)
        assertEquals(460, phoneDuration)
        assertEquals(phoneDuration, tabletDuration)

        val phoneScale = resolveVideoCardMorphResponseScale(phoneInfo, largeScreenScalingEnabled = false)
        val tabletScale = resolveVideoCardMorphResponseScale(tabletInfo, largeScreenScalingEnabled = false)
        assertEquals(1f, phoneScale, 0.0001f)
        assertEquals(phoneScale, tabletScale, 0.0001f)
    }

    @Test
    fun blurRhythm_modulatesEffectsSpringStiffnessAndBlurRadiusScale() {
        val follow = VideoCardMorphSprings.forHeroMotionSpec(
            resolveVideoHeroMotionSpec(360, motionConfig = CardTransitionMotionConfig.Standard),
        )
        val gentle = VideoCardMorphSprings.forHeroMotionSpec(
            resolveVideoHeroMotionSpec(
                360,
                motionConfig = CardTransitionMotionConfig.Standard.copy(blurRhythm = CardTransitionBlurRhythm.GENTLE),
            ),
        )
        val tight = VideoCardMorphSprings.forHeroMotionSpec(
            resolveVideoHeroMotionSpec(
                360,
                motionConfig = CardTransitionMotionConfig.Standard.copy(blurRhythm = CardTransitionBlurRhythm.TIGHT),
            ),
        )

        assertTrue(gentle.openEffects.stiffness < follow.openEffects.stiffness)
        assertTrue(tight.openEffects.stiffness > follow.openEffects.stiffness)
        assertTrue(CardTransitionBlurRhythm.SUBTLE.blurRadiusScale < CardTransitionBlurRhythm.FOLLOW_PRESET.blurRadiusScale)
    }

    @Test
    fun presetCodec_roundTripsSavedListAndSharePayloadAndRejectsInvalidInput() {
        val config = CardTransitionMotionConfig(
            preset = CardTransitionMotionPreset.CUSTOM,
            curve = CardTransitionCurve.CUSTOM_BEZIER,
            durationMillis = 480,
            returnDurationRatio = 0.90f,
            bezierX1 = 0.15f,
            bezierY1 = 0.72f,
            bezierX2 = 0.28f,
            bezierY2 = 0.98f,
            blurRhythm = CardTransitionBlurRhythm.GENTLE,
            largeScreenDurationScalingEnabled = false,
        )
        val saved = listOf(SavedCardTransitionPreset(id = "p1", name = "柔光慢放", config = config))
        val encodedList = CardTransitionPresetCodec.encodeSavedList(saved)
        val decodedList = CardTransitionPresetCodec.decodeSavedList(encodedList)
        assertEquals(1, decodedList.size)
        assertEquals("柔光慢放", decodedList.first().name)
        assertEquals(config, decodedList.first().config)

        val sharePayload = CardTransitionPresetCodec.encodeSharePayload("柔光慢放", config)
        val wrappedFromChat = "分享一个 BiliPai 预设：\n$sharePayload\n欢迎导入"
        val imported = CardTransitionPresetCodec.decodeSharePayload(wrappedFromChat)
        assertNotNull(imported)
        assertEquals("柔光慢放", imported!!.name)
        assertEquals(config, imported.config)

        assertNull(CardTransitionPresetCodec.decodeSharePayload("not a preset"))
        assertNull(CardTransitionPresetCodec.decodeSharePayload("""{"format":"unknown_v9"}"""))
    }
}
