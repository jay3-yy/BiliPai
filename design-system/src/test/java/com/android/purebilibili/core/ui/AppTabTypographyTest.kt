package com.android.purebilibili.core.ui

import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.android.purebilibili.core.theme.AppUiStyle
import com.android.purebilibili.core.theme.BiliMiuixTypography
import com.android.purebilibili.core.theme.Md3Typography
import com.android.purebilibili.core.ui.components.AppTagChipSize
import com.android.purebilibili.core.ui.components.resolveAppTagChipMetrics
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AppTabTypographyTest {
    @Test
    fun `both materials preserve theme and explicit sizes`() {
        for (glass in listOf(false, true)) {
            for (size in listOf(12.sp, 13.sp, 15.sp, 17.sp, 1.em)) {
                assertEquals(size, resolveAppTabLabelFontSize(TextUnit.Unspecified, size, glass))
                assertEquals(size, resolveAppTabLabelFontSize(size, 12.sp, glass))
            }
        }
    }

    @Test
    fun `miuix primary tabs align with body1 while compact chips align with body2`() {
        assertEquals(16.sp, BiliMiuixTypography.bodyMedium.fontSize)
        assertEquals(13.sp, BiliMiuixTypography.labelMedium.fontSize)

        val miuixChipBase = resolveCompactChipBaseTextStyle(AppUiStyle.MIUIX, BiliMiuixTypography)
        val md3ChipBase = resolveCompactChipBaseTextStyle(AppUiStyle.MATERIAL3, Md3Typography)
        assertEquals(14.sp, miuixChipBase.fontSize)
        assertEquals(14.sp, md3ChipBase.fontSize)

        val standardChipMetrics = resolveAppTagChipMetrics(AppTagChipSize.STANDARD)
        assertTrue(
            (miuixChipBase.fontSize * standardChipMetrics.fontScale).value < BiliMiuixTypography.bodySmall.fontSize.value,
            "Miuix 标签字号必须小于正文 body2（14sp），避免继承 button 17sp 造成反超",
        )
    }
}
