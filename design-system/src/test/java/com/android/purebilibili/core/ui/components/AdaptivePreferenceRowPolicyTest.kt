package com.android.purebilibili.core.ui.components

import com.android.purebilibili.core.theme.AppUiStyle
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AdaptivePreferenceRowPolicyTest {
    @Test
    fun `miuix rows use the native basic component rhythm`() {
        assertEquals(
            AdaptivePreferenceRowTextStyle.MIUIX_BASIC_COMPONENT,
            resolveAdaptivePreferenceRowTextStyle(AppUiStyle.MIUIX),
        )
        assertEquals(
            MIUIX_PREFERENCE_ICON_TEXT_GAP_DP,
            resolveAdaptivePreferenceIconTextGapDp(AppUiStyle.MIUIX),
        )
    }

    @Test
    fun `material rows keep the material adaptive rhythm`() {
        assertEquals(
            AdaptivePreferenceRowTextStyle.MATERIAL_ADAPTIVE,
            resolveAdaptivePreferenceRowTextStyle(AppUiStyle.MATERIAL3),
        )
        assertEquals(
            MATERIAL_PREFERENCE_ICON_TEXT_GAP_DP,
            resolveAdaptivePreferenceIconTextGapDp(AppUiStyle.MATERIAL3),
        )
    }

    @Test
    fun `all adaptive row renderers share one text style and icon rhythm`() {
        val source = loadSource(
            "design-system/src/main/java/com/android/purebilibili/core/ui/components/AdaptivePreferenceComponents.kt"
        )
        val switchBlock = source.functionBlock(
            "internal fun AdaptiveSwitchPreferenceContent(",
            "fun AdaptiveSliderPreferenceRenderer(",
        )
        val preferenceBlock = source.functionBlock(
            "internal fun AdaptivePreferenceContent(",
            "fun AdaptivePreferenceDividerRenderer(",
        )
        val sliderBlock = source.functionBlock(
            "fun AdaptiveSliderPreferenceRenderer(",
            "private fun Md3NativeListItemContent(",
        )

        assertSharedRowBlock(switchBlock, expectedTextBlockCount = 1, expectedGapUseCount = 1)
        assertSharedRowBlock(preferenceBlock, expectedTextBlockCount = 1, expectedGapUseCount = 2)
        assertSharedRowBlock(sliderBlock, expectedTextBlockCount = 1, expectedGapUseCount = 1)

        val policySource = loadSource(
            "design-system/src/main/java/com/android/purebilibili/core/ui/components/AdaptivePreferenceRowPolicy.kt"
        )
        assertTrue(
            Regex("title = MiuixTheme\\.textStyles\\.headline1\\.copy\\(\\s*fontWeight\\s*=\\s*FontWeight\\.Medium\\s*\\)")
                .containsMatchIn(policySource),
        )
        assertTrue(Regex("subtitle = MiuixTheme\\.textStyles\\.body2").containsMatchIn(policySource))
        assertTrue(Regex("value = MaterialTheme\\.typography\\.bodySmall").containsMatchIn(policySource))
        assertTrue(policySource.contains("fun rememberAppPreferenceRowTextStyles("))
        assertTrue(policySource.contains("resolveAdaptivePreferenceRowTextStyle("))
        assertTrue(policySource.contains("resolveAdaptivePreferenceIconTextGapDp("))
        assertFalse(policySource.contains("liquidGlass"))
    }

    @Test
    fun `custom settings row controls use the shared preference text styles`() {
        val source = loadSource(
            "app/src/main/java/com/android/purebilibili/core/ui/components/PlaybackSpeedPreferenceControl.kt"
        )

        assertEquals(2, Regex("rememberAppPreferenceRowTextStyles\\(").findAll(source).count())
        assertEquals(3, Regex("style = rowTextStyles\\.title").findAll(source).count())
        assertEquals(2, Regex("style = rowTextStyles\\.subtitle").findAll(source).count())
    }

    private fun assertSharedRowBlock(
        block: String,
        expectedTextBlockCount: Int,
        expectedGapUseCount: Int,
    ) {
        assertEquals(
            expectedTextBlockCount,
            Regex("AdaptivePreferenceRowTextBlock\\(").findAll(block).count(),
        )
        assertEquals(
            expectedGapUseCount,
            Regex("rowStyles\\.iconGapDp\\.dp").findAll(block).count(),
        )
        assertFalse(block.contains("MiuixTheme.textStyles.main"))
        assertFalse(block.contains("width(14.dp)"))
        assertFalse(block.contains("width(12.dp)"))
    }

    private fun String.functionBlock(startMarker: String, endMarker: String): String {
        val start = indexOf(startMarker)
        assertTrue(start >= 0, "Missing $startMarker")
        val end = indexOf(endMarker, start)
        assertTrue(end > start, "Missing $endMarker after $startMarker")
        return substring(start, end)
    }

    private fun loadSource(path: String): String {
        val candidates = listOf(path, "../$path", "../../$path", path.removePrefix("design-system/"))
        return candidates.map(::File).firstOrNull(File::isFile)?.readText()?.replace("\r\n", "\n")
            ?: error("Cannot locate $path from ${File(".").absolutePath}")
    }
}
