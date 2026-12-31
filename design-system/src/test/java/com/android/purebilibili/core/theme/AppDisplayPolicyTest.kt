package com.android.purebilibili.core.theme

import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.isUnspecified
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue
import top.yukonga.miuix.kmp.theme.defaultTextStyles

class AppDisplayPolicyTest {

    @Test
    fun `font preset resolves expected multiplier`() {
        assertEquals(0.85f, AppFontSizePreset.SMALLEST.multiplier)
        assertEquals(0.92f, AppFontSizePreset.SMALLER.multiplier)
        assertEquals(1.00f, AppFontSizePreset.DEFAULT.multiplier)
        assertEquals(1.08f, AppFontSizePreset.LARGER.multiplier)
        assertEquals(1.15f, AppFontSizePreset.EXTRA_LARGE.multiplier)
        assertEquals(1.25f, AppFontSizePreset.EXTRA_EXTRA_LARGE.multiplier)
        assertEquals(1.38f, AppFontSizePreset.HUGE.multiplier)
    }

    @Test
    fun `font preset values stay stable for persisted preferences`() {
        // 旧档 value 0-4 不能漂移,存量偏好按 value 匹配。
        assertEquals(0, AppFontSizePreset.SMALLER.value)
        assertEquals(1, AppFontSizePreset.SMALL.value)
        assertEquals(2, AppFontSizePreset.DEFAULT.value)
        assertEquals(3, AppFontSizePreset.LARGE.value)
        assertEquals(4, AppFontSizePreset.LARGER.value)
        assertEquals(5, AppFontSizePreset.SMALLEST.value)
        assertEquals(6, AppFontSizePreset.EXTRA_LARGE.value)
        assertEquals(7, AppFontSizePreset.EXTRA_EXTRA_LARGE.value)
        assertEquals(8, AppFontSizePreset.HUGE.value)
        // 枚举声明顺序决定设置页段控件顺序,必须按倍率单调排列。
        val multipliers = AppFontSizePreset.entries.map { it.multiplier }
        assertEquals(multipliers, multipliers.sorted())
    }

    @Test
    fun `global font weight override forces explicit text weights unless following theme`() {
        assertEquals(
            FontWeight.Normal,
            resolveEffectiveAppFontWeight(FontWeight.Normal, AppFontWeightPreset.FOLLOW_THEME)
        )
        assertEquals(
            FontWeight.SemiBold,
            resolveEffectiveAppFontWeight(FontWeight.SemiBold, AppFontWeightPreset.FOLLOW_THEME)
        )
        assertEquals(
            FontWeight.Bold,
            resolveEffectiveAppFontWeight(FontWeight.Normal, AppFontWeightPreset.BOLD)
        )
        assertEquals(
            FontWeight.Medium,
            resolveEffectiveAppFontWeight(FontWeight.SemiBold, AppFontWeightPreset.MEDIUM)
        )
    }

    @Test
    fun `line height preset scales body text without stretching labels`() {
        val relaxed = Md3Typography.withLineHeightMultiplier(AppLineHeightPreset.RELAXED.multiplier)

        assertEquals(Md3Typography.bodyLarge.lineHeight.value * 1.30f, relaxed.bodyLarge.lineHeight.value, 0.001f)
        assertEquals(Md3Typography.bodyMedium.lineHeight.value * 1.30f, relaxed.bodyMedium.lineHeight.value, 0.001f)
        assertEquals(Md3Typography.bodySmall.lineHeight.value * 1.30f, relaxed.bodySmall.lineHeight.value, 0.001f)
        assertEquals(Md3Typography.labelSmall.lineHeight, relaxed.labelSmall.lineHeight)
        assertEquals(AppLineHeightPreset.STANDARD, AppLineHeightPreset.fromValue(99))
        assertEquals(AppReadingFontSizePreset.FOLLOW_APP, AppReadingFontSizePreset.fromValue(99))
        assertEquals(1.40f, AppReadingFontSizePreset.EXTRA_LARGE.multiplier)
    }

    @Test
    fun `ui scale preset resolves expected density multiplier`() {
        assertEquals(0.92f, AppUiScalePreset.COMPACT.densityMultiplier)
        assertEquals(1.00f, AppUiScalePreset.STANDARD.densityMultiplier)
        assertEquals(1.04f, AppUiScalePreset.COMFORTABLE.densityMultiplier)
        assertEquals(1.08f, AppUiScalePreset.LARGE.densityMultiplier)
    }

    @Test
    fun `dpi override takes precedence over ui scale preset`() {
        assertEquals(
            1.12f,
            resolveEffectiveDensityMultiplier(
                uiScalePreset = AppUiScalePreset.COMFORTABLE,
                dpiOverridePercent = 112
            )
        )
    }

    @Test
    fun `effective width shrinks when density multiplier grows`() {
        val snapshot = buildDisplayMetricsSnapshot(
            systemDensityDpi = 560,
            smallestScreenWidthDp = 347,
            uiScalePreset = AppUiScalePreset.LARGE,
            fontSizePreset = AppFontSizePreset.DEFAULT,
            dpiOverridePercent = null
        )

        assertEquals(1.08f, snapshot.effectiveDensityMultiplier)
        assertEquals(605, snapshot.effectiveDensityDpi)
        assertEquals(321, snapshot.effectiveSmallestWidthDp)
        assertTrue(snapshot.isNarrowWidth)
    }

    @Test
    fun `system dpi is kept when override is disabled`() {
        val snapshot = buildDisplayMetricsSnapshot(
            systemDensityDpi = 560,
            smallestScreenWidthDp = 393,
            uiScalePreset = AppUiScalePreset.STANDARD,
            fontSizePreset = AppFontSizePreset.DEFAULT,
            dpiOverridePercent = null
        )

        assertEquals(393, snapshot.effectiveSmallestWidthDp)
        assertFalse(snapshot.isNarrowWidth)
    }

    @Test
    fun `miuix text styles keep unspecified units when scaled`() {
        val scaled = defaultTextStyles().scaled(AppFontSizePreset.LARGER.multiplier)

        assertEquals(17f * AppFontSizePreset.LARGER.multiplier, scaled.main.fontSize.value, 0.0001f)
        assertTrue(scaled.main.lineHeight.isUnspecified)
        assertTrue(scaled.main.letterSpacing.isUnspecified)
    }

    @Test
    fun `typography applies imported font family to all text levels`() {
        val fontFamily = FontFamily.Serif
        val typography = Md3Typography.withFontFamily(fontFamily)

        assertSame(fontFamily, typography.bodyLarge.fontFamily)
        assertSame(fontFamily, typography.titleMedium.fontFamily)
        assertSame(fontFamily, typography.labelSmall.fontFamily)
    }

    @Test
    fun `miuix text styles apply imported font family`() {
        val fontFamily = FontFamily.Serif
        val textStyles = defaultTextStyles().withFontFamily(fontFamily)

        assertSame(fontFamily, textStyles.main.fontFamily)
        assertSame(fontFamily, textStyles.body1.fontFamily)
        assertSame(fontFamily, textStyles.title4.fontFamily)
    }

    @Test
    fun `miuix body line height baseline makes line height presets effective with safe compact floor`() {
        val withBaseline = defaultTextStyles().withMiuixBodyLineHeightBaseline()
        val relaxed = withBaseline.withLineHeightMultiplier(AppLineHeightPreset.RELAXED.multiplier)
        val compact = withBaseline.withLineHeightMultiplier(AppLineHeightPreset.COMPACT.multiplier)

        assertTrue(relaxed.main.lineHeight.value > withBaseline.main.lineHeight.value)
        assertTrue(relaxed.body1.lineHeight.value > withBaseline.body1.lineHeight.value)
        assertTrue(relaxed.body2.lineHeight.value > withBaseline.body2.lineHeight.value)
        assertTrue(compact.main.lineHeight.value / compact.main.fontSize.value >= 1.25f - 0.001f)
        assertTrue(compact.body1.lineHeight.value / compact.body1.fontSize.value >= 1.25f - 0.001f)
        assertTrue(compact.paragraph.lineHeight.value >= 1.25f - 0.001f)
    }

    @Test
    fun `miuix bridged typography preserves distinct title body and button hierarchy`() {
        assertEquals(FontWeight.Medium, BiliMiuixTypography.titleLarge.fontWeight)
        assertEquals(FontWeight.Medium, BiliMiuixTypography.titleMedium.fontWeight)
        assertEquals(FontWeight.Medium, BiliMiuixTypography.titleSmall.fontWeight)
        assertEquals(FontWeight.Medium, BiliMiuixTypography.labelLarge.fontWeight)
        assertEquals(FontWeight.Medium, BiliMiuixTypography.labelMedium.fontWeight)
        assertEquals(FontWeight.Medium, BiliMiuixTypography.labelSmall.fontWeight)
        assertTrue(BiliMiuixTypography.labelLarge.fontSize.value < BiliMiuixTypography.bodyLarge.fontSize.value)
    }

    @Test
    fun `miuix native titles stay compact with md3 baseline`() {
        val textStyles = Md3Typography.toMiuixTextStyles()

        assertEquals(Md3Typography.bodyLarge, textStyles.main)
        assertEquals(Md3Typography.bodyMedium, textStyles.body1)
        assertEquals(Md3Typography.bodySmall, textStyles.body2)
        assertEquals(Md3Typography.labelLarge, textStyles.button)
        assertEquals(Md3Typography.titleMedium, textStyles.headline1)
        assertEquals(32.sp, textStyles.title1.fontSize)
        assertEquals(24.sp, textStyles.title2.fontSize)
        assertEquals(20.sp, textStyles.title3.fontSize)
        assertEquals(18.sp, textStyles.title4.fontSize)
        assertEquals(38.sp, textStyles.title1.lineHeight)
        assertEquals(40.sp, textStyles.scaled(1.25f).title1.fontSize)
    }
}
