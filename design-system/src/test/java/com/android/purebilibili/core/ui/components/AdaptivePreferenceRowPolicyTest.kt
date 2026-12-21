package com.android.purebilibili.core.ui.components

import com.android.purebilibili.core.theme.AppUiStyle
import kotlin.test.Test
import kotlin.test.assertEquals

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
}
