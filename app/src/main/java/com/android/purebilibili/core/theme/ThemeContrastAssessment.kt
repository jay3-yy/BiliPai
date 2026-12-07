package com.android.purebilibili.core.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.android.purebilibili.core.store.ThemeModeRoleOverrides
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

internal data class ThemeContrastCheck(
    val label: String,
    val ratio: Float,
    val required: Float,
) {
    val passes: Boolean get() = ratio >= required
}

/** Inspect opaque final roles, after custom edits, glass selection and native bridging.
 * Disabled controls and decorative outlineVariant are intentionally excluded. */
internal fun assessThemeContrast(scheme: ColorScheme): List<ThemeContrastCheck> {
    fun check(label: String, foreground: Color, background: Color, required: Float = 4.5f) =
        ThemeContrastCheck(label, calculateContrastRatio(opaqueCompositeOver(foreground, background), background), required)
    val surfaces = listOf(
        localizedString(R.string.w16b_background, "背景") to scheme.background, localizedString(R.string.w17_tc_surface, "页面") to scheme.surface,
        localizedString(R.string.appearance_dynamic_color_container, "容器") to scheme.surfaceContainer, localizedString(R.string.w17_tc_surf_high, "高层容器") to scheme.surfaceContainerHigh,
        localizedString(R.string.w17_tc_surf_highest, "最高层容器") to scheme.surfaceContainerHighest,
        localizedString(R.string.w17_tc_surf_lowest, "最低层容器") to scheme.surfaceContainerLowest, localizedString(R.string.w17_tc_surf_low, "低层容器") to scheme.surfaceContainerLow,
        localizedString(R.string.w17_tc_surf_bright, "明亮表面") to scheme.surfaceBright, localizedString(R.string.w17_tc_surf_dim, "暗淡表面") to scheme.surfaceDim,
        localizedString(R.string.w17_tc_surf_var, "变体表面") to scheme.surfaceVariant,
    )
    return buildList {
        add(check(localizedString(R.string.w17_tc_on_bg, "背景文字／背景"), scheme.onBackground, scheme.background))
        surfaces.forEach { (label, background) ->
            add(check(localizedString(R.string.w17_tc_on_surf_fmt, "主要文字／$label", label), scheme.onSurface, background))
            add(check(localizedString(R.string.w17_tc_on_var_fmt, "次要文字／$label", label), scheme.onSurfaceVariant, background))
        }
        listOf(
            Triple(localizedString(R.string.appearance_dynamic_color_primary, "主色"), scheme.onPrimary, scheme.primary),
            Triple(localizedString(R.string.w17_tc_pri_cont, "主色选中容器"), scheme.onPrimaryContainer, scheme.primaryContainer),
            Triple(localizedString(R.string.w16b_clr_role_secondary, "副色"), scheme.onSecondary, scheme.secondary),
            Triple(localizedString(R.string.w17_tc_sec_cont, "副色选中容器"), scheme.onSecondaryContainer, scheme.secondaryContainer),
            Triple(localizedString(R.string.appearance_dynamic_color_tertiary, "第三色"), scheme.onTertiary, scheme.tertiary),
            Triple(localizedString(R.string.w17_tc_tert_cont, "第三色容器"), scheme.onTertiaryContainer, scheme.tertiaryContainer),
            Triple(localizedString(R.string.w17_tc_error, "错误提示"), scheme.onError, scheme.error),
            Triple(localizedString(R.string.w17_tc_err_cont, "错误容器"), scheme.onErrorContainer, scheme.errorContainer),
            Triple(localizedString(R.string.w17_tc_inv_on, "反色文字"), scheme.inverseOnSurface, scheme.inverseSurface),
        ).forEach { (label, foreground, background) -> add(check(label, foreground, background)) }
        listOf(
            Triple(localizedString(R.string.w17_tc_pri_fix, "主色固定"), scheme.onPrimaryFixed, scheme.primaryFixed),
            Triple(localizedString(R.string.w17_tc_pri_fix_dim, "主色固定暗色"), scheme.onPrimaryFixed, scheme.primaryFixedDim),
            Triple(localizedString(R.string.w17_tc_on_pri_fix, "主色固定次要"), scheme.onPrimaryFixedVariant, scheme.primaryFixed),
            Triple(localizedString(R.string.w17_tc_on_pri_fix_v, "主色固定暗色次要"), scheme.onPrimaryFixedVariant, scheme.primaryFixedDim),
            Triple(localizedString(R.string.w17_tc_sec_fix, "副色固定"), scheme.onSecondaryFixed, scheme.secondaryFixed),
            Triple(localizedString(R.string.w17_tc_sec_fix_dim, "副色固定暗色"), scheme.onSecondaryFixed, scheme.secondaryFixedDim),
            Triple(localizedString(R.string.w17_tc_on_sec_fix, "副色固定次要"), scheme.onSecondaryFixedVariant, scheme.secondaryFixed),
            Triple(localizedString(R.string.w17_tc_on_sec_fix_v, "副色固定暗色次要"), scheme.onSecondaryFixedVariant, scheme.secondaryFixedDim),
            Triple(localizedString(R.string.w17_tc_tert_fix, "第三色固定"), scheme.onTertiaryFixed, scheme.tertiaryFixed),
            Triple(localizedString(R.string.w17_tc_tert_fix_dim, "第三色固定暗色"), scheme.onTertiaryFixed, scheme.tertiaryFixedDim),
            Triple(localizedString(R.string.w17_tc_on_tert_fix, "第三色固定次要"), scheme.onTertiaryFixedVariant, scheme.tertiaryFixed),
            Triple(localizedString(R.string.w17_tc_on_tert_fix_v, "第三色固定暗色次要"), scheme.onTertiaryFixedVariant, scheme.tertiaryFixedDim),
        ).forEach { (label, foreground, background) -> add(check(label, foreground, background)) }
        add(check(localizedString(R.string.w17_tc_outline_bg, "控件边界／页面"), scheme.outline, scheme.surface, 3f))
        add(check(localizedString(R.string.w17_tc_outline_cont, "控件边界／容器"), scheme.outline, scheme.surfaceContainer, 3f))
    }
}

/** An explicit user action: preserve backgrounds and accent seeds, adjust only saved text.
 * Surfaces depend on primary text, so recompute their geometry before repairing secondary text. */
internal fun repairThemeRoleTextContrast(roles: ThemeModeRoleOverrides, darkTheme: Boolean): ThemeModeRoleOverrides {
    val background = parseMd3CustomColorHex(roles.backgroundHex)
    fun surfaces(primary: Color) = listOf(background) + listOf(
        if (darkTheme) 0.08f else 0.035f,
        if (darkTheme) 0.12f else 0.055f,
        if (darkTheme) 0.18f else 0.09f,
        if (darkTheme) 0.24f else 0.13f,
    ).map { lerp(background, primary, it) }
    var primary = parseMd3CustomColorHex(roles.primaryTextHex)
    repeat(8) { primary = resolveSeedReadableForeground(primary, primary, surfaces(primary)) }
    val secondary = parseMd3CustomColorHex(roles.secondaryTextHex)
    return roles.copy(
        primaryTextHex = formatMd3CustomColorHex(primary),
        secondaryTextHex = formatMd3CustomColorHex(resolveSeedReadableForeground(secondary, secondary, surfaces(primary))),
    )
}
