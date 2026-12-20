package com.android.purebilibili.core.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import com.android.purebilibili.core.theme.AppUiStyle
import com.android.purebilibili.core.theme.LocalAppUiStyle
import top.yukonga.miuix.kmp.theme.MiuixTheme

internal const val MIUIX_PREFERENCE_ICON_TEXT_GAP_DP = 8
internal const val MATERIAL_PREFERENCE_ICON_TEXT_GAP_DP = 14

internal enum class AdaptivePreferenceRowTextStyle {
    MIUIX_BASIC_COMPONENT,
    MATERIAL_ADAPTIVE,
}

/** 偏好行（开关、可点击、滑块及自定义设置行）共用的标题、说明、值和图标间距。 */
data class AppPreferenceRowTextStyles(
    val title: TextStyle,
    val subtitle: TextStyle,
    val value: TextStyle,
    val iconGapDp: Int,
)

@Composable
fun rememberAppPreferenceRowTextStyles(): AppPreferenceRowTextStyles {
    val uiStyle = LocalAppUiStyle.current
    val iconGapDp = resolveAdaptivePreferenceIconTextGapDp(uiStyle)
    return when (resolveAdaptivePreferenceRowTextStyle(uiStyle)) {
        AdaptivePreferenceRowTextStyle.MIUIX_BASIC_COMPONENT -> AppPreferenceRowTextStyles(
            title = MiuixTheme.textStyles.headline1.copy(fontWeight = FontWeight.Medium),
            subtitle = MiuixTheme.textStyles.body2,
            value = MaterialTheme.typography.bodySmall,
            iconGapDp = iconGapDp,
        )
        AdaptivePreferenceRowTextStyle.MATERIAL_ADAPTIVE -> AppPreferenceRowTextStyles(
            title = MaterialTheme.typography.bodyLarge,
            subtitle = MaterialTheme.typography.bodySmall,
            value = MaterialTheme.typography.bodyMedium,
            iconGapDp = iconGapDp,
        )
    }
}

internal fun resolveAdaptivePreferenceRowTextStyle(
    uiStyle: AppUiStyle,
): AdaptivePreferenceRowTextStyle =
    if (uiStyle == AppUiStyle.MIUIX) {
        AdaptivePreferenceRowTextStyle.MIUIX_BASIC_COMPONENT
    } else {
        AdaptivePreferenceRowTextStyle.MATERIAL_ADAPTIVE
    }

internal fun resolveAdaptivePreferenceIconTextGapDp(
    uiStyle: AppUiStyle,
): Int = when (resolveAdaptivePreferenceRowTextStyle(uiStyle)) {
    AdaptivePreferenceRowTextStyle.MIUIX_BASIC_COMPONENT -> MIUIX_PREFERENCE_ICON_TEXT_GAP_DP
    AdaptivePreferenceRowTextStyle.MATERIAL_ADAPTIVE -> MATERIAL_PREFERENCE_ICON_TEXT_GAP_DP
}
