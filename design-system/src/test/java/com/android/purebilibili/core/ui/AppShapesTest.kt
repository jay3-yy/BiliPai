package com.android.purebilibili.core.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.theme.AppUiStyle
import com.android.purebilibili.core.ui.liquidglass.primitives.withGlassCorners
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class AppShapesTest {

    @Test
    fun nonGlassMiuix_fillAndBorderShareUpstreamSquircleGeometry() {
        val fill = AppShapes.resolveContainerShape(ContainerLevel.Card, AppUiStyle.MIUIX, false)
        val border = AppShapes.resolveBorderedContainerShape(ContainerLevel.Card, AppUiStyle.MIUIX, false)
        assertEquals(MiuixContainerShape(16.dp), fill)
        assertEquals(fill, border)
        assertIs<RoundedCornerShape>(
            AppShapes.resolveContainerShape(ContainerLevel.Card, AppUiStyle.MATERIAL3, false)
        )
        assertIs<RoundedCornerShape>(
            AppShapes.resolveContainerShape(ContainerLevel.Card, AppUiStyle.MIUIX, true)
        )
    }

    @Test
    fun nonGlassMiuix_usesRoleCornersWithoutChangingOtherModes() {
        val expected = mapOf(
            ContainerLevel.Card to 16.dp,
            ContainerLevel.MediaCover to 12.dp,
            ContainerLevel.ProminentCard to 20.dp,
            ContainerLevel.Chip to 10.dp,
        )
        expected.forEach { (role, radius) ->
            assertEquals(radius, AppShapes.resolveContainerCornerDp(role, AppUiStyle.MIUIX, false))
            assertEquals(AppShapes.resolveContainerCornerDp(role, AppUiStyle.MATERIAL3),
                AppShapes.resolveContainerCornerDp(role, AppUiStyle.MATERIAL3, false))
        }
        assertEquals(12.dp,
            AppShapes.resolveContainerCornerDp(ContainerLevel.MediaCover, AppUiStyle.MIUIX, true))
    }

    @Test
    fun pillRadius_material3_is28Dp() {
        val dp = AppShapes.resolveContainerCornerDp(
            level = ContainerLevel.Pill,
            uiStyle = AppUiStyle.MATERIAL3
        )
        assertEquals(28.dp, dp)
    }

    @Test
    fun pillRadius_miuix_is22Dp() {
        val dp = AppShapes.resolveContainerCornerDp(
            level = ContainerLevel.Pill,
            uiStyle = AppUiStyle.MIUIX
        )
        assertEquals(22.dp, dp)
    }

    @Test
    fun cardRadius_scalesByStyle() {
        val material3 = AppShapes.resolveContainerCornerDp(
            level = ContainerLevel.Card,
            uiStyle = AppUiStyle.MATERIAL3
        )
        val miuix = AppShapes.resolveContainerCornerDp(
            level = ContainerLevel.Card,
            uiStyle = AppUiStyle.MIUIX
        )
        // MATERIAL3 = base * 0.90, Miuix = base * 1.15
        assertTrue(miuix.value > material3.value, "Miuix card radius should be larger than MATERIAL3")
    }

    @Test
    fun prominentCard_isFullyRoundedWhileSheetIsTopRounded() {
        val prominentCard = AppShapes.resolveContainerShape(
            level = ContainerLevel.ProminentCard,
            uiStyle = AppUiStyle.MATERIAL3
        )
        val sheet = AppShapes.resolveContainerShape(
            level = ContainerLevel.Sheet,
            uiStyle = AppUiStyle.MATERIAL3
        )

        assertEquals(RoundedCornerShape(18.dp), prominentCard)
        assertEquals(RoundedCornerShape(18.dp, 18.dp, 0.dp, 0.dp), sheet)
    }

    @Test
    fun dialogRadius_scalesByStyle() {
        val material3 = AppShapes.resolveContainerCornerDp(
            level = ContainerLevel.Dialog,
            uiStyle = AppUiStyle.MATERIAL3
        )
        val miuix = AppShapes.resolveContainerCornerDp(
            level = ContainerLevel.Dialog,
            uiStyle = AppUiStyle.MIUIX
        )
        assertTrue(miuix.value > material3.value)
    }

    @Test
    fun fieldRadius_scalesByStyle() {
        val material3 = AppShapes.resolveContainerCornerDp(
            level = ContainerLevel.Field,
            uiStyle = AppUiStyle.MATERIAL3
        )
        val miuix = AppShapes.resolveContainerCornerDp(
            level = ContainerLevel.Field,
            uiStyle = AppUiStyle.MIUIX
        )
        assertTrue(miuix.value > material3.value)
    }

    @Test
    fun tagRadius_scalesByStyle() {
        val material3 = AppShapes.resolveContainerCornerDp(
            level = ContainerLevel.Tag,
            uiStyle = AppUiStyle.MATERIAL3
        )
        val miuix = AppShapes.resolveContainerCornerDp(
            level = ContainerLevel.Tag,
            uiStyle = AppUiStyle.MIUIX
        )
        assertTrue(miuix.value > material3.value)
    }

    @Test
    fun chipRadius_scalesByStyle() {
        val material3 = AppShapes.resolveContainerCornerDp(
            level = ContainerLevel.Chip,
            uiStyle = AppUiStyle.MATERIAL3
        )
        val miuix = AppShapes.resolveContainerCornerDp(
            level = ContainerLevel.Chip,
            uiStyle = AppUiStyle.MIUIX
        )
        assertTrue(miuix.value > material3.value)
    }

    @Test
    fun floatingRadius_scalesByStyle() {
        val material3 = AppShapes.resolveContainerCornerDp(
            level = ContainerLevel.Floating,
            uiStyle = AppUiStyle.MATERIAL3
        )
        val miuix = AppShapes.resolveContainerCornerDp(
            level = ContainerLevel.Floating,
            uiStyle = AppUiStyle.MIUIX
        )
        assertTrue(miuix.value > material3.value, "Miuix floating radius should be larger")
    }

    @Test
    fun containerShape_usesRoundedCornerShapeForBothStyles() {
        listOf(AppUiStyle.MATERIAL3, AppUiStyle.MIUIX).forEach { style ->
            val shape = AppShapes.resolveContainerShape(
                level = ContainerLevel.Card,
                uiStyle = style
            )
            assertIs<RoundedCornerShape>(shape)
        }
    }

    @Test
    fun sheetContainerShape_isTopRounded() {
        val shape = AppShapes.resolveContainerShape(
            level = ContainerLevel.Sheet,
            uiStyle = AppUiStyle.MATERIAL3
        ) as RoundedCornerShape
        // MATERIAL3 Sheet = 20 * 0.90 = 18，仅顶部圆角。
        assertEquals(RoundedCornerShape(18.dp, 18.dp, 0.dp, 0.dp), shape)
    }

    @Test
    fun borderedContainerShape_usesRoundedCornerShape() {
        val shape = AppShapes.resolveBorderedContainerShape(
            level = ContainerLevel.Dialog,
            uiStyle = AppUiStyle.MIUIX
        )
        assertIs<RoundedCornerShape>(shape)
    }

    @Test
    fun concentricCornerDerivation_subtractsInsetAndRespectsFloorAndFallback() {
        assertEquals(16.dp, AppShapes.resolveConcentricCornerDp(outerCornerDp = 28.dp, insetDp = 12.dp, fallbackDp = 10.dp))
        assertEquals(4.dp, AppShapes.resolveConcentricCornerDp(outerCornerDp = 12.dp, insetDp = 20.dp, fallbackDp = 10.dp))
        assertEquals(10.dp, AppShapes.resolveConcentricCornerDp(outerCornerDp = null, insetDp = 8.dp, fallbackDp = 10.dp))
    }

    @Test
    fun directionalHairlineRim_illuminatesTopEdgeMoreThanBottomAcrossMaterials() {
        val glassDark = resolveDirectionalHairlineAlphas(darkTheme = true, liquidGlassEnabled = true, uiStyle = AppUiStyle.MATERIAL3)
        val nativeDark = resolveDirectionalHairlineAlphas(darkTheme = true, liquidGlassEnabled = false, uiStyle = AppUiStyle.MATERIAL3)
        val nativeLight = resolveDirectionalHairlineAlphas(darkTheme = false, liquidGlassEnabled = false, uiStyle = AppUiStyle.MIUIX)

        assertTrue(glassDark.topAlpha > glassDark.bottomAlpha)
        assertTrue(glassDark.topAlpha > nativeDark.topAlpha)
        assertTrue(nativeDark.topAlpha > nativeDark.bottomAlpha)
        assertTrue(nativeLight.topAlpha > nativeLight.bottomAlpha)
    }

    @Test
    fun scrollDrivenTopHairline_staysInvisibleAtTopAndRampsLinearlyWhileProgressiveBlurSuppressesIt() {
        assertEquals(0f, resolveScrollHairlineAlpha(scrollOffsetPx = 0f, fadeRangePx = 48f, maxAlpha = 0.10f))
        assertEquals(0.05f, resolveScrollHairlineAlpha(scrollOffsetPx = 24f, fadeRangePx = 48f, maxAlpha = 0.10f), 0.0001f)
        assertEquals(0.10f, resolveScrollHairlineAlpha(scrollOffsetPx = 120f, fadeRangePx = 48f, maxAlpha = 0.10f), 0.0001f)

        assertEquals(
            0f,
            resolveTopChromeHairlineMaxAlpha(
                darkTheme = true,
                liquidGlassEnabled = true,
                progressiveBlurActive = true,
            ),
        )
        assertTrue(
            resolveTopChromeHairlineMaxAlpha(
                darkTheme = true,
                liquidGlassEnabled = true,
                progressiveBlurActive = false,
            ) > 0f,
        )
    }

    @Test
    fun oversizedGlassAndMiuixContainerShapes_fallBackToAnalyticRoundedOutline() {
        val density = Density(3f)
        val tallCardSize = Size(1080f, 5200f)
        val wideSize = Size(3000f, 120f)
        val glassShape = RoundedCornerShape(20.dp).withGlassCorners()
        val miuixShape = MiuixContainerShape(16.dp)

        val glassTall = assertIs<Outline.Rounded>(
            glassShape.createOutline(tallCardSize, LayoutDirection.Ltr, density)
        )
        assertEquals(60f, glassTall.roundRect.topLeftCornerRadius.x, 0.001f)
        assertEquals(5200f, glassTall.roundRect.height, 0.001f)

        val glassWide = assertIs<Outline.Rounded>(
            glassShape.createOutline(wideSize, LayoutDirection.Ltr, density)
        )
        assertEquals(60f, glassWide.roundRect.topLeftCornerRadius.x, 0.001f)

        val miuixTall = assertIs<Outline.Rounded>(
            miuixShape.createOutline(tallCardSize, LayoutDirection.Ltr, density)
        )
        assertEquals(48f, miuixTall.roundRect.topLeftCornerRadius.x, 0.001f)
        assertEquals(5200f, miuixTall.roundRect.height, 0.001f)
    }
}
