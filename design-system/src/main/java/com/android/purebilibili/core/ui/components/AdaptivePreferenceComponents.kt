@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.android.purebilibili.core.ui.components

import com.android.purebilibili.core.ui.AppChromeSizeTokens
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.LocalAppEntryIconColorCursor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForwardIos
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import kotlin.math.roundToInt
import com.android.purebilibili.core.theme.AppUiStyle
import com.android.purebilibili.core.theme.LocalAppUiStyle
import com.android.purebilibili.core.theme.LocalDynamicColorActive
import com.android.purebilibili.core.theme.resolveAndroidNativeChromeTokens
import com.android.purebilibili.core.ui.LocalAppThemeConfig
import com.android.purebilibili.core.ui.isMiuixNonGlassEnabled
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.resolveCompactCapsuleChromeSpec
import com.android.purebilibili.core.ui.LocalAppIconStyle
import com.android.purebilibili.core.ui.LocalAppListItemStyle
import com.android.purebilibili.core.ui.LocalAppThemeConfig
import com.android.purebilibili.core.ui.LocalGlobalWallpaperBackdropVisible
import com.android.purebilibili.core.ui.AppIconStyle
import com.android.purebilibili.core.ui.AppListItemStyle
import com.android.purebilibili.core.ui.AppSemanticIconFamily
import com.android.purebilibili.core.ui.currentAppSemanticIconFamily
import com.android.purebilibili.core.ui.rememberAppPhosphorIconOrNull
import com.android.purebilibili.core.ui.rememberResolvedAppIconStyle
import com.android.purebilibili.core.ui.rememberResolvedAppListItemStyle
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import com.android.purebilibili.core.ui.AppSurfaceTokens
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.BasicComponentDefaults
import top.yukonga.miuix.kmp.basic.Card as MiuixCard
import top.yukonga.miuix.kmp.basic.CardDefaults as MiuixCardDefaults
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.preference.ArrowPreference as MiuixArrowPreference
import top.yukonga.miuix.kmp.basic.InputField
import top.yukonga.miuix.kmp.basic.SearchBarDefaults
import com.android.purebilibili.core.ui.toCachedImageVector
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Next as NativeArrowRight
import top.yukonga.miuix.kmp.icon.symbol.Search as NativeSearch
import top.yukonga.miuix.kmp.icon.symbol.SearchBoxClear as NativeSearchCleanup
import top.yukonga.miuix.kmp.symbol.SymbolWeights
import top.yukonga.miuix.kmp.basic.TextField as MiuixTextField
import top.yukonga.miuix.kmp.basic.TextFieldDefaults as MiuixTextFieldDefaults
import top.yukonga.miuix.kmp.squircle.squircleBorder
import top.yukonga.miuix.kmp.squircle.squircleSurface
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.theme.MiuixTheme


/**
 * Trailing preference value layout (version / channel / short detail on the right).
 *
 * Previously hard-capped at 120.dp + single-line ellipsis, which clipped common Chinese
 * labels like「开源约定与官方渠道」and version strings on phone-width settings rows.
 * Shared by every AdaptivePreferenceContent renderer (MD3 / Miuix / fallback).
 */
internal const val APP_PREFERENCE_VALUE_MAX_WIDTH_DP = 200
internal const val APP_PREFERENCE_VALUE_MAX_WIDTH_FRACTION = 0.42f
private val PreferenceShortValueWidth = 48.sp
internal const val APP_PREFERENCE_VALUE_MAX_LINES = 2

internal fun resolveAdaptivePreferenceValueMaxWidthPx(
    availableWidthPx: Int,
    defaultMaxWidthPx: Int,
    shortValueWidthPx: Int,
): Int {
    val proportionalMaxPx = (availableWidthPx * APP_PREFERENCE_VALUE_MAX_WIDTH_FRACTION).roundToInt()
    // 给百分比、数量等短值保留一行空间，长值按比例限制。
    return minOf(availableWidthPx, defaultMaxWidthPx, maxOf(shortValueWidthPx, proportionalMaxPx))
}

internal fun Modifier.appPreferenceValueTextModifier(): Modifier = layout { measurable, constraints ->
    val cappedMaxWidth = if (constraints.hasBoundedWidth) {
        resolveAdaptivePreferenceValueMaxWidthPx(
            availableWidthPx = constraints.maxWidth,
            defaultMaxWidthPx = APP_PREFERENCE_VALUE_MAX_WIDTH_DP.dp.roundToPx(),
            shortValueWidthPx = PreferenceShortValueWidth.roundToPx(),
        )
    } else {
        APP_PREFERENCE_VALUE_MAX_WIDTH_DP.dp.roundToPx()
    }
    val adjustedConstraints = constraints.copy(
        minWidth = constraints.minWidth.coerceAtMost(cappedMaxWidth),
        maxWidth = cappedMaxWidth,
    )
    val placeable = measurable.measure(adjustedConstraints)
    layout(placeable.width, placeable.height) {
        placeable.placeRelative(0, 0)
    }
}

// ═══════════════════════════════════════════════════
//  Common iOS List Components (Reused across Settings, Profile, etc.)
// ═══════════════════════════════════════════════════

data class AdaptiveListComponentVisualSpec(
    val sectionStartPaddingDp: Int,
    val groupCornerRadiusDp: Int,
    val groupTonalElevationDp: Int,
    val iconCornerRadiusDp: Int,
    val iconContainerSizeDp: Int,
    val iconGlyphSizeDp: Int,
    val iconBackgroundAlpha: Float,
    val gridCornerRadiusDp: Int,
    val searchBarCornerRadiusDp: Int,
    val searchBarHeightDp: Int,
    val dividerThicknessDp: Float,
    val dividerStartIndentDp: Int
)

enum class AppPreferenceIconTreatment {
    TONAL,
    FILLED,
}

val LocalAppPreferenceIconTreatment = staticCompositionLocalOf {
    AppPreferenceIconTreatment.TONAL
}

/** Miuix 设置分组在全局壁纸上仍保有独立的圆角衬底。 */
val LocalMiuixPreferenceWallpaperGroups = staticCompositionLocalOf { false }

val LocalAppPreferenceGroupPresentation = staticCompositionLocalOf {
    AppPreferenceGroupPresentation.CARD
}

data class AdaptiveListRowVisualSpec(
    val insideHorizontalPaddingDp: Int,
    val insideVerticalPaddingDp: Int,
    val trailingIconSizeDp: Int,
    val trailingSpacingDp: Int,
    val minTouchTargetHeightDp: Int
)

/**
 * Semantic list capabilities consumed by feature screens without exposing the active UI style.
 */
data class AdaptiveListVisualCapabilities(
    val componentSpec: AdaptiveListComponentVisualSpec,
    val rowSpec: AdaptiveListRowVisualSpec,
    val showExplicitActionChevron: Boolean,
)

internal fun resolveAdaptiveListComponentVisualSpec(
    uiStyle: AppUiStyle,
): AdaptiveListComponentVisualSpec {
    val chromeTokens = resolveAndroidNativeChromeTokens(uiStyle)
    val compactChrome = resolveCompactCapsuleChromeSpec(uiStyle)
    return if (uiStyle == AppUiStyle.MIUIX) {
        AdaptiveListComponentVisualSpec(
            sectionStartPaddingDp = chromeTokens.denseHorizontalSpacingDp,
            groupCornerRadiusDp = 16,
            groupTonalElevationDp = chromeTokens.tonalSurfaceElevationDp,
            iconCornerRadiusDp = 10,
            iconContainerSizeDp = 38,
            iconGlyphSizeDp = 20,
            iconBackgroundAlpha = chromeTokens.selectedContainerAlpha,
            gridCornerRadiusDp = 16,
            searchBarCornerRadiusDp = compactChrome.primaryCornerRadiusDp,
            searchBarHeightDp = compactChrome.primaryHeightDp,
            dividerThicknessDp = 0f,
            dividerStartIndentDp = chromeTokens.denseHorizontalSpacingDp
        )
    } else {
        AdaptiveListComponentVisualSpec(
            sectionStartPaddingDp = chromeTokens.denseHorizontalSpacingDp,
            groupCornerRadiusDp = chromeTokens.containerCornerRadiusDp,
            groupTonalElevationDp = chromeTokens.tonalSurfaceElevationDp,
            iconCornerRadiusDp = 12,
            iconContainerSizeDp = 40,
            iconGlyphSizeDp = 22,
            iconBackgroundAlpha = chromeTokens.selectedContainerAlpha,
            gridCornerRadiusDp = chromeTokens.containerCornerRadiusDp,
            searchBarCornerRadiusDp = compactChrome.primaryCornerRadiusDp,
            searchBarHeightDp = compactChrome.primaryHeightDp,
            dividerThicknessDp = 0f,
            dividerStartIndentDp = chromeTokens.denseHorizontalSpacingDp
        )
    }
}

@Composable
private fun rememberAdaptiveListComponentVisualSpec(): AdaptiveListComponentVisualSpec {
    val style = LocalAppUiStyle.current
    val colorful = useColorfulPreferenceIcons()
    return remember(style, colorful) {
        val native = resolveAdaptiveListComponentVisualSpec(style)
        if (colorful) native.copy(iconContainerSizeDp = 32, iconGlyphSizeDp = 22, iconCornerRadiusDp = 10)
        else native
    }
}

@Composable
private fun rememberAdaptiveListRowVisualSpec(): AdaptiveListRowVisualSpec {
    val style = LocalAppUiStyle.current
    return remember(style) { resolveAdaptiveListRowVisualSpec(style) }
}

internal fun resolveAdaptiveListRowVisualSpec(
    uiStyle: AppUiStyle,
): AdaptiveListRowVisualSpec {
    // Miuix rows use native internal spacing under either material; MD3 keeps its app spacing.
    // Native renderers retain their intrinsic content height; long text can grow the row.
    return if (uiStyle == AppUiStyle.MIUIX) {
        AdaptiveListRowVisualSpec(
            insideHorizontalPaddingDp = 16,
            insideVerticalPaddingDp = 16,
            trailingIconSizeDp = 14,
            trailingSpacingDp = AppChromeSizeTokens.MiuixPreferenceActionGapDp,
            minTouchTargetHeightDp = AppChromeSizeTokens.MiuixPreferenceRowMinHeightDp
        )
    } else {
        AdaptiveListRowVisualSpec(
            insideHorizontalPaddingDp = 16,
            insideVerticalPaddingDp = AppChromeSizeTokens.PreferenceVerticalPaddingDp,
            trailingIconSizeDp = 16,
            trailingSpacingDp = 8,
            minTouchTargetHeightDp = AppChromeSizeTokens.CompactRowMinHeightDp
        )
    }
}

internal fun resolveAdaptiveListVisualCapabilities(
    uiStyle: AppUiStyle,
): AdaptiveListVisualCapabilities = AdaptiveListVisualCapabilities(
    componentSpec = resolveAdaptiveListComponentVisualSpec(uiStyle),
    rowSpec = resolveAdaptiveListRowVisualSpec(uiStyle),
    showExplicitActionChevron = !shouldUseNativeMiuixSearchBar(uiStyle),
)

@Composable
fun rememberAdaptiveListVisualCapabilities(): AdaptiveListVisualCapabilities {
    val uiStyle = LocalAppUiStyle.current
    val componentSpec = rememberAdaptiveListComponentVisualSpec()
    return remember(uiStyle, componentSpec) {
        resolveAdaptiveListVisualCapabilities(uiStyle).copy(componentSpec = componentSpec)
    }
}

internal fun resolveAdaptiveGroupContainerColor(
    uiStyle: AppUiStyle,
    colorScheme: ColorScheme,
    globalWallpaperVisible: Boolean = false
): Color {
    val resolvedColor = when (uiStyle) {
        AppUiStyle.MIUIX -> colorScheme.surfaceContainer
        AppUiStyle.MATERIAL3 -> colorScheme.surfaceContainerLow
    }
    if (globalWallpaperVisible && uiStyle == AppUiStyle.MIUIX) {
        return com.android.purebilibili.core.ui.resolveGlobalWallpaperProtectiveColor(
            baseColor = resolvedColor,
            lightAlpha = 0.84f,
            darkAlpha = 0.88f,
        )
    }
    return resolveGlobalWallpaperListContainerColor(
        containerColor = resolvedColor,
        colorScheme = colorScheme,
        globalWallpaperVisible = globalWallpaperVisible,
        targetAlpha = 0.62f
    )
}

/** 与实际分组共用底色及壁纸透明度，供条目容器转场使用，不改变原生材质参数。 */
@Composable
fun adaptivePreferenceGroupContainerColor(): Color = resolveAdaptiveGroupContainerColor(
    uiStyle = LocalAppUiStyle.current,
    colorScheme = MaterialTheme.colorScheme,
    globalWallpaperVisible = LocalGlobalWallpaperBackdropVisible.current &&
        (LocalAppUiStyle.current != AppUiStyle.MIUIX || LocalMiuixPreferenceWallpaperGroups.current),
)

/** 与实际分组共用圆角（液态玻璃取 `AppGlassTokens.CardCornerRadius`，原生取风格分组圆角）。 */
@Composable
fun adaptivePreferenceGroupCornerRadius(): Dp =
    if (com.android.purebilibili.core.ui.rememberAppThemeRenderer() == com.android.purebilibili.core.ui.AppThemeRenderer.LIQUID_GLASS) {
        com.android.purebilibili.core.ui.renderer.glass.AppGlassTokens.CardCornerRadius
    } else {
        rememberAdaptiveListVisualCapabilities().componentSpec.groupCornerRadiusDp.dp
    }

internal fun resolveAdaptiveSearchBarContainerColor(
    uiStyle: AppUiStyle,
    colorScheme: ColorScheme,
    globalWallpaperVisible: Boolean = false
): Color {
    val resolvedColor = when (uiStyle) {
        AppUiStyle.MIUIX -> colorScheme.surfaceContainerHigh
        AppUiStyle.MATERIAL3 -> colorScheme.surfaceContainerHigh
    }
    return resolveGlobalWallpaperListContainerColor(
        containerColor = resolvedColor,
        colorScheme = colorScheme,
        globalWallpaperVisible = globalWallpaperVisible,
        targetAlpha = 0.48f
    )
}

internal fun resolveAdaptiveSearchBarContainerOverride(
    requestedColor: Color,
    defaultColor: Color,
): Color = if (requestedColor == Color.Unspecified) defaultColor else requestedColor

internal fun shouldUseNativeMiuixSearchBar(
    uiStyle: AppUiStyle
): Boolean = uiStyle == AppUiStyle.MIUIX

internal fun resolveGlobalWallpaperListContainerColor(
    containerColor: Color,
    colorScheme: ColorScheme,
    globalWallpaperVisible: Boolean,
    targetAlpha: Float
): Color {
    if (!globalWallpaperVisible || containerColor.alpha == 0f) return containerColor
    if (!isDefaultListContainerColor(containerColor, colorScheme)) return containerColor
    val adjustedAlpha = if (colorScheme.background.luminance() > 0.5f) {
        targetAlpha
    } else {
        (targetAlpha + 0.12f).coerceAtMost(0.78f)
    }
    return containerColor.copy(alpha = containerColor.alpha.coerceAtMost(adjustedAlpha))
}

private fun isDefaultListContainerColor(
    color: Color,
    colorScheme: ColorScheme
): Boolean {
    val opaqueColor = color.copy(alpha = 1f)
    return opaqueColor == colorScheme.background.copy(alpha = 1f) ||
        opaqueColor == colorScheme.surface.copy(alpha = 1f) ||
        opaqueColor == colorScheme.surfaceVariant.copy(alpha = 1f) ||
        opaqueColor == colorScheme.surfaceContainer.copy(alpha = 1f) ||
        opaqueColor == colorScheme.surfaceContainerLow.copy(alpha = 1f) ||
        opaqueColor == colorScheme.surfaceContainerHigh.copy(alpha = 1f)
}

@Suppress("UNUSED_PARAMETER")
internal fun resolveAdaptiveSemanticIconTint(
    iconTint: Color,
    uiStyle: AppUiStyle,
    colorScheme: ColorScheme,
    useSemanticAccentRoles: Boolean = true,
): Color {
    // Miuix 保留各入口自己的图标色；Material 3 的导航类入口统一使用中性内容色。
    if (uiStyle != AppUiStyle.MATERIAL3) return iconTint
    return colorScheme.onSurfaceVariant
}

@Suppress("UNUSED_PARAMETER")
internal fun resolveAdaptivePreferenceIconContainerColor(
    iconTint: Color,
    semanticTint: Color,
    treatment: AppPreferenceIconTreatment,
    iconStyle: AppIconStyle = AppIconStyle.AUTO,
    colorScheme: ColorScheme? = null,
): Color = when (iconStyle) {
    AppIconStyle.THEME_CONTAINER -> colorScheme?.primaryContainer ?: semanticTint
    AppIconStyle.MD3_STANDARD -> Color.Transparent
    // AUTO（Miuix 默认）沿用调用方传入的入口色作为图标底色；MD3 走上面的 MD3_STANDARD 分支
    AppIconStyle.AUTO, AppIconStyle.SOFT_COLORFUL, AppIconStyle.VIVID_COLORFUL -> semanticTint
}

internal fun resolveAdaptivePreferenceIconContentColor(
    containerColor: Color,
    colorScheme: ColorScheme,
    iconStyle: AppIconStyle = AppIconStyle.AUTO,
    lineIconColor: Color = Color.Unspecified,
): Color {
    if (containerColor == Color.Unspecified && iconStyle != AppIconStyle.MD3_STANDARD) return colorScheme.onSurfaceVariant
    return when (iconStyle) {
        AppIconStyle.THEME_CONTAINER -> colorScheme.onPrimaryContainer
        AppIconStyle.MD3_STANDARD -> if (lineIconColor == Color.Unspecified) colorScheme.onSurfaceVariant else lineIconColor
        AppIconStyle.AUTO, AppIconStyle.SOFT_COLORFUL, AppIconStyle.VIVID_COLORFUL -> {
            val opaqueContainer = containerColor.copy(alpha = 1f)
            when {
                containerColor.alpha == 0f -> colorScheme.onSurfaceVariant
                opaqueContainer == colorScheme.surfaceContainerHigh.copy(alpha = 1f) -> colorScheme.onSurface
                else -> when (opaqueContainer) {
                    colorScheme.primary.copy(alpha = 1f) -> if (opaqueContainer.luminance() >= 0.72f) Color.Black else Color.White
                    colorScheme.secondary.copy(alpha = 1f) -> if (opaqueContainer.luminance() >= 0.72f) Color.Black else Color.White
                    colorScheme.tertiary.copy(alpha = 1f) -> if (opaqueContainer.luminance() >= 0.72f) Color.Black else Color.White
                    colorScheme.error.copy(alpha = 1f) -> if (opaqueContainer.luminance() >= 0.72f) Color.Black else Color.White
                    colorScheme.primaryContainer.copy(alpha = 1f) -> colorScheme.onPrimaryContainer
                    colorScheme.secondaryContainer.copy(alpha = 1f) -> colorScheme.onSecondaryContainer
                    colorScheme.tertiaryContainer.copy(alpha = 1f) -> colorScheme.onTertiaryContainer
                    colorScheme.errorContainer.copy(alpha = 1f) -> colorScheme.onErrorContainer
                    else -> if (opaqueContainer.luminance() >= 0.72f) Color.Black else Color.White
                }
            }
        }
    }
}

internal fun resolveAdaptivePreferenceIconGlyphColor(
    treatment: AppPreferenceIconTreatment,
    iconStyle: AppIconStyle,
    containerContentColor: Color,
    semanticIconColor: Color,
): Color = if (
    treatment == AppPreferenceIconTreatment.FILLED ||
    iconStyle == AppIconStyle.THEME_CONTAINER ||
    iconStyle == AppIconStyle.MD3_STANDARD
) {
    // MD3_STANDARD 的容器色是 Color.Transparent，若走 semanticIconColor 会得到透明
    // glyph（图标消失只剩文字）；这里用 containerContentColor（onSurfaceVariant 单色）。
    containerContentColor
} else {
    semanticIconColor
}

internal fun resolveAdaptivePreferenceIconBackgroundAlpha(
    treatment: AppPreferenceIconTreatment,
    tonalAlpha: Float,
    iconStyle: AppIconStyle = AppIconStyle.AUTO,
): Float = when (iconStyle) {
    AppIconStyle.THEME_CONTAINER -> 1f
    AppIconStyle.MD3_STANDARD -> 0f
    AppIconStyle.AUTO, AppIconStyle.SOFT_COLORFUL, AppIconStyle.VIVID_COLORFUL -> if (treatment == AppPreferenceIconTreatment.FILLED) 1f else tonalAlpha
}

@Composable
fun rememberAdaptiveSemanticIconTint(
    iconTint: Color,
    uiStyle: AppUiStyle = LocalAppUiStyle.current,
    dynamicColorActive: Boolean = LocalDynamicColorActive.current
): Color {
    val colorScheme = MaterialTheme.colorScheme
    val cursor = LocalAppEntryIconColorCursor.current
    val neutralEntryColor = AppContentColors.secondaryText()
    val requestsNeutralEntryColor = iconTint == Color.Unspecified || iconTint == neutralEntryColor
    // Miuix 分组内的中性图标请求按声明顺序取多彩入口色；其余情况保持语义解析结果
    if (uiStyle == AppUiStyle.MIUIX && cursor != null && requestsNeutralEntryColor) {
        return remember(cursor) { cursor.nextColor() }
    }
    return remember(iconTint, uiStyle, dynamicColorActive, colorScheme) {
        resolveAdaptiveSemanticIconTint(
            iconTint = iconTint,
            uiStyle = uiStyle,
            colorScheme = colorScheme,
            useSemanticAccentRoles = dynamicColorActive,
        )
    }
}

/**
 * 与 [AdaptivePreferenceContent] 图标最终呈现一致的颜色：MD3 官方推荐预设
 * 下为 onSurfaceVariant 单色，Miuix 默认同样使用中性色；主题容器样式显式使用主题色。
 * 用于无容器图标（如 WindowSpinnerPreference 的 startAction、发布渠道卡片），
 * 避免仅经 [rememberAdaptiveSemanticIconTint] 落到主题主色、与其他条目不一致。
 */
@Composable
fun rememberAdaptivePreferenceIconTint(
    iconTint: Color,
): Color {
    val iconStyle = rememberResolvedAppIconStyle()
    val colorScheme = MaterialTheme.colorScheme
    val lineIconColor = com.android.purebilibili.core.ui.LocalAppLineIconColor.current
    return remember(iconTint, iconStyle, colorScheme, lineIconColor) {
        when (iconStyle) {
            AppIconStyle.THEME_CONTAINER -> colorScheme.primary
            AppIconStyle.MD3_STANDARD -> if (lineIconColor == Color.Unspecified) colorScheme.onSurfaceVariant else lineIconColor
            else -> colorScheme.onSurfaceVariant
        }
    }
}

@Composable
fun rememberAdaptivePreferenceIconContentColor(
    containerColor: Color,
): Color {
    if (useColorfulPreferenceIcons()) return rememberColorfulPreferenceGlyphColor(containerColor)
    val colorScheme = MaterialTheme.colorScheme
    val iconStyle = rememberResolvedAppIconStyle()
    val lineIconColor = com.android.purebilibili.core.ui.LocalAppLineIconColor.current
    return remember(containerColor, colorScheme, iconStyle, lineIconColor) {
        resolveAdaptivePreferenceIconContentColor(containerColor, colorScheme, iconStyle, lineIconColor)
    }
}

@Composable
fun rememberAdaptivePreferenceIconContainerColor(
    iconTint: Color,
    colorKey: String? = null,
): Color {
    val treatment = LocalAppPreferenceIconTreatment.current
    val semanticTint = rememberAdaptiveSemanticIconTint(iconTint)
    if (useColorfulPreferenceIcons()) {
        return colorfulPreferenceIconColor(colorKey, semanticTint)
    }
    val iconStyle = rememberResolvedAppIconStyle()
    val colorScheme = MaterialTheme.colorScheme
    return remember(iconTint, semanticTint, treatment, iconStyle, colorScheme) {
        resolveAdaptivePreferenceIconContainerColor(
            iconTint = iconTint,
            semanticTint = semanticTint,
            treatment = treatment,
            iconStyle = iconStyle,
            colorScheme = colorScheme,
        )
    }
}

@Composable
fun AppAdaptiveSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) = AppSwitch(
    checked = checked,
    onCheckedChange = onCheckedChange,
    enabled = enabled,
    modifier = modifier,
)

@Composable
fun AdaptivePreferenceSectionTitleRenderer(title: String) {
    val uiStyle = LocalAppUiStyle.current
    val visualSpec = rememberAdaptiveListComponentVisualSpec()
    if (uiStyle == AppUiStyle.MIUIX) {
        SmallTitle(
            text = title,
            textColor = AppSurfaceTokens.onSurfaceVariantSummary(),
            insideMargin = PaddingValues(
                start = visualSpec.sectionStartPaddingDp.dp,
                top = 24.dp,
                bottom = 8.dp
            )
        )
        return
    }
    Text(
        text = appSearchHighlightedText(title),
        style = MaterialTheme.typography.titleSmall,
        color = AppContentColors.secondaryText(),
        letterSpacing = 0.sp,
        modifier = Modifier.padding(
            start = visualSpec.sectionStartPaddingDp.dp,
            top = 28.dp,
            bottom = 10.dp
        )
    )
}

@Composable
fun AdaptivePreferenceGroupRenderer(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    shape: androidx.compose.ui.graphics.Shape? = null,
    border: androidx.compose.foundation.BorderStroke? = null,
    presentation: AppPreferenceGroupPresentation = AppPreferenceGroupPresentation.CARD,
    segment: AppPreferenceGroupSegment = AppPreferenceGroupSegment.WHOLE,
    content: @Composable ColumnScope.() -> Unit
) {
    val resolvedPresentation = if (
        LocalAppPreferenceGroupPresentation.current == AppPreferenceGroupPresentation.FLAT
    ) {
        AppPreferenceGroupPresentation.FLAT
    } else {
        presentation
    }
    if (resolvedPresentation == AppPreferenceGroupPresentation.FLAT) {
        Column(modifier = modifier, content = content)
        return
    }

    val uiStyle = LocalAppUiStyle.current
    val visualSpec = rememberAdaptiveListComponentVisualSpec()
    val colorScheme = MaterialTheme.colorScheme
    val defaultShape = RoundedCornerShape(visualSpec.groupCornerRadiusDp.dp)
    val appliedShape = shape ?: defaultShape
    val resolvedContainerColor = adaptivePreferenceGroupContainerColor()

    if (segment != AppPreferenceGroupSegment.WHOLE) {
        // 连续的懒列表分组只在首尾裁切圆角，中间段保留原有边距和容器色。
        val radius = visualSpec.groupCornerRadiusDp.dp
        val top = if (segment == AppPreferenceGroupSegment.FIRST) radius else 0.dp
        val bottom = if (segment == AppPreferenceGroupSegment.LAST) radius else 0.dp
        val segmentSurface = when {
            top == 0.dp && bottom == 0.dp -> Modifier.background(resolvedContainerColor)
            uiStyle == AppUiStyle.MIUIX -> Modifier.squircleSurface(
                color = resolvedContainerColor,
                topStart = top,
                topEnd = top,
                bottomEnd = bottom,
                bottomStart = bottom,
            )
            else -> Modifier
                .clip(RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom))
                .background(resolvedContainerColor)
        }
        com.android.purebilibili.core.ui.ProvideOuterCornerRadius(radius) {
            Column(
                modifier = modifier
                    .fillMaxWidth()
                    .padding(horizontal = if (uiStyle == AppUiStyle.MIUIX) 16.dp else 12.dp)
                    .then(segmentSurface),
                content = content,
            )
        }
        return
    }

    if (com.android.purebilibili.core.ui.rememberAppThemeRenderer() == com.android.purebilibili.core.ui.AppThemeRenderer.LIQUID_GLASS) {
        val glassCornerRadius = com.android.purebilibili.core.ui.renderer.glass.AppGlassTokens.CardCornerRadius
        val glassShape = shape ?: com.android.purebilibili.core.ui.renderer.glass.AppGlassTokens.continuousShape(
            glassCornerRadius
        )
        val glassBorder = border ?: androidx.compose.foundation.BorderStroke(
            com.android.purebilibili.core.ui.renderer.glass.AppGlassTokens.SpecularBorderWidth,
            com.android.purebilibili.core.ui.renderer.glass.AppGlassTokens.cardRimColor(),
        )
        Surface(
            modifier = modifier.padding(horizontal = 16.dp),
            shape = glassShape,
            color = resolvedContainerColor,
            shadowElevation = 0.dp,
            tonalElevation = 0.dp,
            border = glassBorder,
        ) {
            com.android.purebilibili.core.ui.ProvideOuterCornerRadius(glassCornerRadius) {
                Column(content = content)
            }
        }
        return
    }

    if (uiStyle == AppUiStyle.MIUIX) {
        val miuixCornerRadius = visualSpec.groupCornerRadiusDp.dp
        MiuixCard(
            modifier = modifier.padding(horizontal = 16.dp),
            cornerRadius = miuixCornerRadius,
            insideMargin = PaddingValues(0.dp),
            colors = MiuixCardDefaults.defaultColors(color = resolvedContainerColor)
        ) {
            com.android.purebilibili.core.ui.ProvideOuterCornerRadius(miuixCornerRadius) {
                content()
            }
        }
        return
    }

    Surface(
        modifier = modifier.padding(horizontal = 12.dp),
        shape = appliedShape,
        color = resolvedContainerColor,
        shadowElevation = 0.dp,
        tonalElevation = visualSpec.groupTonalElevationDp.dp,
        border = border ?: androidx.compose.foundation.BorderStroke(
            androidx.compose.ui.unit.Dp.Hairline,
            colorScheme.outlineVariant.copy(alpha = 0.6f)
        )
    ) {
        com.android.purebilibili.core.ui.ProvideOuterCornerRadius(visualSpec.groupCornerRadiusDp.dp) {
            Column(content = content)
        }
    }
}

@Composable
internal fun AdaptiveSwitchPreferenceContent(
    icon: ImageVector? = null,
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
    iconTint: Color = AppContentColors.secondaryText(),
    textColor: Color = AppContentColors.primaryText(),
    subtitleColor: Color = AppContentColors.secondaryText(),
    titleTrailingContent: (@Composable () -> Unit)? = null,
) {
    val uiStyle = LocalAppUiStyle.current
    val visualSpec = rememberAdaptiveListComponentVisualSpec()
    val rowSpec = rememberAdaptiveListRowVisualSpec()
    val iconTreatment = LocalAppPreferenceIconTreatment.current
    val iconStyle = rememberResolvedAppIconStyle()
    val effectiveIconTint = rememberAdaptivePreferenceIconContainerColor(iconTint, colorKey = title)
    val filledIconContentColor = rememberAdaptivePreferenceIconContentColor(effectiveIconTint)
    val iconContentColor = if (useColorfulPreferenceIcons()) filledIconContentColor else resolveAdaptivePreferenceIconGlyphColor(
        treatment = iconTreatment,
        iconStyle = iconStyle,
        containerContentColor = filledIconContentColor,
        semanticIconColor = effectiveIconTint,
    )
    val iconBackgroundAlpha = if (useColorfulPreferenceIcons()) 1f else resolveAdaptivePreferenceIconBackgroundAlpha(
        iconTreatment,
        visualSpec.iconBackgroundAlpha,
        iconStyle,
    )
    val listItemStyle = rememberResolvedAppListItemStyle()
    val liquidActivation = if (useAppLiquidValueControls()) {
        remember { LiquidSwitchActivation() }
    } else null
    val rowCheckedChange: (Boolean) -> Unit = if (liquidActivation == null) {
        appValueChangeWithFeedback(
            scene = com.android.purebilibili.core.ui.AppHapticScene.CONTROLS,
            feedbackType = { if (it) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff },
            onValueChange = onCheckedChange,
        )
    } else {
        { liquidActivation.activate?.invoke() }
    }
    val trailingSwitch: @Composable () -> Unit = {
        CompositionLocalProvider(LocalLiquidSwitchActivation provides liquidActivation) {
            AppAdaptiveSwitch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                enabled = enabled,
                // 整行提供名称与状态；开关仍处理自己的触摸和滑动。
                modifier = Modifier.clearAndSetSemantics { },
            )
        }
    }
    if (listItemStyle == AppListItemStyle.NATIVE && uiStyle == AppUiStyle.MATERIAL3) {
        // MD3 原生:ListItem + M3 Switch
        // 与 AppSingleChoicePreference 的禁用态保持一致：整行 alpha 0.6。
        // 只给文字降透明度会和开关的禁用态不同步。
        ListItem(
            headlineContent = {
                if (titleTrailingContent == null) {
                    Text(
                        text = appSearchHighlightedText(title),
                        style = MaterialTheme.typography.bodyLarge,
                        color = textColor,
                    )
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = appSearchHighlightedText(title),
                            style = MaterialTheme.typography.bodyLarge,
                            color = textColor,
                            modifier = Modifier.weight(1f),
                        )
                        titleTrailingContent()
                    }
                }
            },
            supportingContent = subtitle?.let { subtitleText ->
                {
                    Text(
                        text = appSearchHighlightedText(subtitleText),
                        style = MaterialTheme.typography.bodySmall,
                        color = subtitleColor,
                    )
                }
            },
            leadingContent = if (icon != null) {
                {
                    Box(
                        modifier = Modifier
                            .size(visualSpec.iconContainerSizeDp.dp)
                            .clip(if (useColorfulPreferenceIcons()) RoundedCornerShape(10.dp) else MaterialTheme.shapes.small)
                            .then(if (useColorfulPreferenceIcons()) Modifier.appPreferenceIconBackground(effectiveIconTint, 10.dp) else Modifier.background(effectiveIconTint.copy(alpha = iconBackgroundAlpha))),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = iconContentColor,
                            modifier = Modifier.size(visualSpec.iconGlyphSizeDp.dp),
                        )
                    }
                }
            } else {
                null
            },
            trailingContent = trailingSwitch,
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            modifier = Modifier
                .fillMaxWidth()
                .alpha(if (enabled) 1f else 0.6f)
                .heightIn(min = rowSpec.minTouchTargetHeightDp.dp)
                .toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = rowCheckedChange),
        )
        return
    }
    // The preference row is shared; only AppSwitch selects its native or glass material.
    val nativeTypography = if (isMiuixNonGlassEnabled()) MiuixTheme.textStyles else null
    val rowTitleStyle = nativeTypography?.main ?: MaterialTheme.typography.bodyLarge
    val rowSubtitleStyle = nativeTypography?.body2 ?: MaterialTheme.typography.bodySmall
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = rowSpec.minTouchTargetHeightDp.dp)
            .alpha(if (enabled) 1f else 0.6f)
            .toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = rowCheckedChange)
            .padding(
                horizontal = rowSpec.insideHorizontalPaddingDp.dp,
                vertical = rowSpec.insideVerticalPaddingDp.dp
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Box(
                modifier = Modifier
                    .size(visualSpec.iconContainerSizeDp.dp)
                    .appPreferenceIconBackground(
                        color = effectiveIconTint.copy(alpha = iconBackgroundAlpha),
                        cornerRadius = visualSpec.iconCornerRadiusDp.dp,
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconContentColor,
                    modifier = Modifier.size(visualSpec.iconGlyphSizeDp.dp)
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            if (titleTrailingContent == null) {
                Text(text = appSearchHighlightedText(title), style = rowTitleStyle, color = textColor)
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(text = appSearchHighlightedText(title), style = rowTitleStyle,
                        color = textColor, modifier = Modifier.weight(1f))
                    titleTrailingContent()
                }
            }
            if (subtitle != null) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(text = appSearchHighlightedText(subtitle), style = rowSubtitleStyle, color = subtitleColor)
            }
        }
        Spacer(modifier = Modifier.width(rowSpec.trailingSpacingDp.dp))
        trailingSwitch()
    }
}

@Composable
fun AdaptiveSliderPreferenceRenderer(
    icon: ImageVector? = null,
    title: String,
    subtitle: String? = null,
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int = 0,
    valueLabel: String? = null,
    iconTint: Color = AppContentColors.secondaryText(),
    textColor: Color = AppContentColors.primaryText(),
    subtitleColor: Color = AppContentColors.secondaryText(),
    valueColor: Color = AppContentColors.primaryText()
) {
    val visualSpec = rememberAdaptiveListComponentVisualSpec()
    val rowSpec = rememberAdaptiveListRowVisualSpec()
    val iconTreatment = LocalAppPreferenceIconTreatment.current
    val iconStyle = rememberResolvedAppIconStyle()
    val effectiveIconTint = rememberAdaptivePreferenceIconContainerColor(iconTint, colorKey = title)
    val filledIconContentColor = rememberAdaptivePreferenceIconContentColor(effectiveIconTint)
    val iconContentColor = if (useColorfulPreferenceIcons()) filledIconContentColor else resolveAdaptivePreferenceIconGlyphColor(
        treatment = iconTreatment,
        iconStyle = iconStyle,
        containerContentColor = filledIconContentColor,
        semanticIconColor = effectiveIconTint,
    )
    val iconBackgroundAlpha = if (useColorfulPreferenceIcons()) 1f else resolveAdaptivePreferenceIconBackgroundAlpha(
        iconTreatment,
        visualSpec.iconBackgroundAlpha,
        iconStyle,
    )
    val iconCornerRadius = visualSpec.iconCornerRadiusDp.dp
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                horizontal = rowSpec.insideHorizontalPaddingDp.dp,
                vertical = rowSpec.insideVerticalPaddingDp.dp
            )
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                Box(
                    modifier = Modifier
                        .size(visualSpec.iconContainerSizeDp.dp)
                        .appPreferenceIconBackground(
                            color = effectiveIconTint.copy(alpha = iconBackgroundAlpha),
                            cornerRadius = iconCornerRadius,
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconContentColor,
                        modifier = Modifier.size(visualSpec.iconGlyphSizeDp.dp)
                    )
                }
                Spacer(modifier = Modifier.width(14.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(text = appSearchHighlightedText(title), style = MaterialTheme.typography.bodyLarge, color = textColor)
                if (subtitle != null) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = appSearchHighlightedText(subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = subtitleColor
                    )
                }
            }
            if (valueLabel != null) {
                Spacer(modifier = Modifier.width(rowSpec.trailingSpacingDp.dp))
                Text(
                    text = valueLabel,
                    style = MaterialTheme.typography.titleMedium,
                    color = valueColor
                )
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        AppSlider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            steps = steps
        )
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun Md3NativeListItemContent(
    icon: ImageVector? = null,
    iconPainter: androidx.compose.ui.graphics.painter.Painter? = null,
    title: String,
    subtitle: String? = null,
    value: String? = null,
    onClick: (() -> Unit)?,
    textColor: Color,
    subtitleColor: Color,
    valueColor: Color,
    showChevron: Boolean,
    trailingContent: (@Composable (() -> Unit))? = null,
    minTouchHeight: Int,
    iconContainerColor: Color,
    iconContentColor: Color,
    iconBackgroundAlpha: Float,
    iconContainerSize: Dp,
    iconGlyphSize: Dp,
    iconCornerRadius: Dp,
    contentModifier: Modifier,
    leadingContent: (@Composable () -> Unit)? = null,
) {
    val feedbackClick = appActionWithFeedback { onClick?.invoke() }
    androidx.compose.material3.ListItem(
        headlineContent = {
            Text(
                text = appSearchHighlightedText(title),
                style = MaterialTheme.typography.bodyLarge,
                color = textColor,
            )
        },
        supportingContent = subtitle?.let { subtitleText ->
            {
                Text(
                    text = appSearchHighlightedText(subtitleText),
                    style = MaterialTheme.typography.bodySmall,
                    color = subtitleColor,
                )
            }
        },
        leadingContent = leadingContent ?: if (icon != null || iconPainter != null) {
            {
                Box(
                    modifier = Modifier
                        .size(iconContainerSize)
                        .clip(if (useColorfulPreferenceIcons()) RoundedCornerShape(10.dp) else MaterialTheme.shapes.small)
                        .then(if (useColorfulPreferenceIcons()) Modifier.appPreferenceIconBackground(iconContainerColor, 10.dp) else Modifier.background(iconContainerColor.copy(alpha = iconBackgroundAlpha))),
                    contentAlignment = Alignment.Center,
                ) {
                    when {
                        icon != null -> Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = iconContentColor,
                            modifier = Modifier.size(iconGlyphSize),
                        )

                        else -> Icon(
                            painter = iconPainter!!,
                            contentDescription = null,
                            tint = iconContentColor,
                            modifier = Modifier.size(iconGlyphSize),
                        )
                    }
                }
            }
        } else {
            null
        },
        trailingContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                trailingContent?.invoke()
                if (!value.isNullOrBlank()) {
                    Text(
                        text = value,
                        style = MaterialTheme.typography.bodySmall,
                        color = valueColor,
                        maxLines = APP_PREFERENCE_VALUE_MAX_LINES,
                        softWrap = true,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        textAlign = androidx.compose.ui.text.style.TextAlign.End,
                        modifier = Modifier
                            .padding(start = 12.dp)
                            .appPreferenceValueTextModifier(),
                    )
                }
                if (showChevron && onClick != null) {
                    val phosphorChevron = rememberAppPhosphorIconOrNull("KeyboardArrowRight")
                    val useMiuixChevron = phosphorChevron == null && currentAppSemanticIconFamily() == AppSemanticIconFamily.MIUIX
                    Icon(
                        imageVector = phosphorChevron
                            ?: if (useMiuixChevron) MiuixIcons.Symbol.NativeArrowRight.toCachedImageVector(SymbolWeights.Light) else Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = valueColor,
                        modifier = if (useMiuixChevron) Modifier.size(width = 10.dp, height = 16.dp) else Modifier.size(20.dp),
                    )
                }
            }
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = minTouchHeight.dp)
            .clickable(enabled = onClick != null, onClick = feedbackClick)
            .then(contentModifier),
    )
}

@Composable
internal fun AdaptivePreferenceContent(
    icon: ImageVector? = null,
    iconPainter: androidx.compose.ui.graphics.painter.Painter? = null,
    title: String,
    subtitle: String? = null,
    value: String? = null,
    copyValue: String? = null,
    onClick: (() -> Unit)? = null,
    iconTint: Color = AppContentColors.secondaryText(),
    textColor: Color = AppContentColors.primaryText(),
    subtitleColor: Color = AppContentColors.secondaryText(),
    valueColor: Color = AppContentColors.secondaryText(),
    chevronTint: Color = AppContentColors.secondaryText().copy(alpha = 0.72f),
    centered: Boolean = false,
    enableCopy: Boolean = false,
    onCopyRequest: ((text: String, label: String?) -> Unit)? = null,
    showChevron: Boolean = true,
    contentModifier: Modifier = Modifier,
    leadingContent: (@Composable () -> Unit)? = null,
    trailingContent: @Composable (() -> Unit)? = null,
) {
    val uiStyle = LocalAppUiStyle.current
    val visualSpec = rememberAdaptiveListComponentVisualSpec()
    val rowSpec = rememberAdaptiveListRowVisualSpec()
    val iconTreatment = LocalAppPreferenceIconTreatment.current
    val iconStyle = rememberResolvedAppIconStyle()
    val effectiveIconTint = rememberAdaptivePreferenceIconContainerColor(iconTint, colorKey = title)
    val filledIconContentColor = rememberAdaptivePreferenceIconContentColor(effectiveIconTint)
    val iconContentColor = if (useColorfulPreferenceIcons()) filledIconContentColor else resolveAdaptivePreferenceIconGlyphColor(
        treatment = iconTreatment,
        iconStyle = iconStyle,
        containerContentColor = filledIconContentColor,
        semanticIconColor = effectiveIconTint,
    )
    val iconBackgroundAlpha = if (useColorfulPreferenceIcons()) 1f else resolveAdaptivePreferenceIconBackgroundAlpha(
        iconTreatment,
        visualSpec.iconBackgroundAlpha,
        iconStyle,
    )
    val iconCornerRadius = visualSpec.iconCornerRadiusDp.dp
    val clickableRenderer = if (hasAppTextSearchMatch(title, subtitle)) AppClickableItemRenderer.MD3_BASIC else resolveAppClickableItemRenderer(
        uiStyle = uiStyle,
        onClick = onClick,
        showChevron = showChevron,
        centered = centered
    )
    val listItemStyle = rememberResolvedAppListItemStyle()
    val nativeListItem = listItemStyle == AppListItemStyle.NATIVE
    if (nativeListItem && uiStyle == AppUiStyle.MATERIAL3) {
        Md3NativeListItemContent(
            icon = icon,
            iconPainter = iconPainter,
            title = title,
            subtitle = subtitle,
            value = value,
            onClick = onClick,
            textColor = textColor,
            subtitleColor = subtitleColor,
            valueColor = valueColor,
            showChevron = showChevron,
            trailingContent = trailingContent,
            minTouchHeight = rowSpec.minTouchTargetHeightDp,
            iconContainerColor = effectiveIconTint,
            iconContentColor = iconContentColor,
            iconBackgroundAlpha = iconBackgroundAlpha,
            iconContainerSize = visualSpec.iconContainerSizeDp.dp,
            iconGlyphSize = visualSpec.iconGlyphSizeDp.dp,
            iconCornerRadius = iconCornerRadius,
            contentModifier = contentModifier,
            leadingContent = leadingContent,
        )
        return
    }
    // 原生组件在内部添加 clickable。共享入口把同一个点击操作放到内容修饰符之前。
    val miuixClick = if (contentModifier == Modifier) onClick else null
    val miuixContentModifier = if (contentModifier != Modifier && onClick != null) {
        Modifier.clickable(onClick = onClick).then(contentModifier)
    } else contentModifier
    if (nativeListItem && clickableRenderer == AppClickableItemRenderer.MIUIX_ARROW) {
        MiuixArrowPreference(
            modifier = miuixContentModifier,
            title = title,
            titleColor = BasicComponentDefaults.titleColor(color = textColor),
            summary = subtitle?.takeIf { it.isNotBlank() },
            summaryColor = BasicComponentDefaults.summaryColor(color = subtitleColor),
            onClick = miuixClick,
            insideMargin = PaddingValues(
                horizontal = rowSpec.insideHorizontalPaddingDp.dp,
                vertical = rowSpec.insideVerticalPaddingDp.dp
            ),
            startAction = {
                when {
                    leadingContent != null -> leadingContent()
                    icon != null -> {
                        Box(
                            modifier = Modifier
                                .size(visualSpec.iconContainerSizeDp.dp)
                                .appPreferenceIconBackground(
                                    color = effectiveIconTint.copy(alpha = iconBackgroundAlpha),
                                    cornerRadius = visualSpec.iconCornerRadiusDp.dp,
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = iconContentColor,
                                modifier = Modifier.size(visualSpec.iconGlyphSizeDp.dp)
                            )
                        }
                    }

                    iconPainter != null -> {
                        Box(
                            modifier = Modifier
                                .size(visualSpec.iconContainerSizeDp.dp)
                                .appPreferenceIconBackground(
                                    color = if (effectiveIconTint == Color.Unspecified) {
                                        Color.Transparent
                                    } else {
                                        effectiveIconTint.copy(alpha = iconBackgroundAlpha)
                                    },
                                    cornerRadius = visualSpec.iconCornerRadiusDp.dp,
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = iconPainter,
                                contentDescription = null,
                                tint = iconContentColor,
                                modifier = Modifier.size(visualSpec.iconGlyphSizeDp.dp)
                            )
                        }
                    }
                }
            },
            endActions = {
                trailingContent?.invoke()
                if (!value.isNullOrBlank()) {
                    if (trailingContent != null) Spacer(Modifier.width(8.dp))
                    Text(
                        text = value,
                        style = MaterialTheme.typography.bodySmall,
                        color = valueColor,
                        maxLines = APP_PREFERENCE_VALUE_MAX_LINES,
                        softWrap = true,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        textAlign = androidx.compose.ui.text.style.TextAlign.End,
                        modifier = Modifier
                            // Miuix 已在整行测量中给 endActions 分配宽度。
                            .widthIn(max = APP_PREFERENCE_VALUE_MAX_WIDTH_DP.dp)
                            .onLongPressAction(
                                enabled = enableCopy && onCopyRequest != null,
                                onLongPress = { onCopyRequest?.invoke(copyValue ?: value, title) },
                            )
                    )
                }
            },
        )
        return
    }
    if (clickableRenderer == AppClickableItemRenderer.MD3_BASIC) {
        val feedbackClick = appActionWithFeedback { onClick?.invoke() }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = rowSpec.minTouchTargetHeightDp.dp)
                .clickable(enabled = onClick != null, onClick = feedbackClick)
                .then(contentModifier)
                .padding(
                    horizontal = rowSpec.insideHorizontalPaddingDp.dp,
                    vertical = rowSpec.insideVerticalPaddingDp.dp
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (leadingContent != null) {
                leadingContent()
                Spacer(modifier = Modifier.width(12.dp))
            } else if (icon != null || iconPainter != null) {
                Box(
                    modifier = Modifier
                        .size(visualSpec.iconContainerSizeDp.dp)
                        .appPreferenceIconBackground(
                            color = if (effectiveIconTint == Color.Unspecified) {
                                Color.Transparent
                            } else {
                                effectiveIconTint.copy(alpha = iconBackgroundAlpha)
                            },
                            cornerRadius = visualSpec.iconCornerRadiusDp.dp,
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (icon != null) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = iconContentColor,
                            modifier = Modifier.size(visualSpec.iconGlyphSizeDp.dp)
                        )
                    } else if (iconPainter != null) {
                        Icon(
                            painter = iconPainter,
                            contentDescription = null,
                            tint = if (useColorfulPreferenceIcons()) Color.White else effectiveIconTint,
                            modifier = Modifier.size(visualSpec.iconGlyphSizeDp.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(14.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = appSearchHighlightedText(title),
                    style = MaterialTheme.typography.bodyLarge,
                    color = textColor,
                )
                if (subtitle != null) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = appSearchHighlightedText(subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = subtitleColor,
                    )
                }
            }
            if (trailingContent != null || !value.isNullOrBlank() || (onClick != null && showChevron)) {
                Spacer(modifier = Modifier.width(rowSpec.trailingSpacingDp.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    trailingContent?.invoke()
                    if (!value.isNullOrBlank()) {
                        Text(
                            text = value,
                            style = MaterialTheme.typography.bodyMedium,
                            color = valueColor,
                            textAlign = androidx.compose.ui.text.style.TextAlign.End,
                            maxLines = APP_PREFERENCE_VALUE_MAX_LINES,
                            softWrap = true,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            modifier = Modifier
                                .appPreferenceValueTextModifier()
                                .onLongPressAction(
                                    enabled = enableCopy && onCopyRequest != null,
                                    onLongPress = { onCopyRequest?.invoke(copyValue ?: value, title) },
                                )
                        )
                    }
                    if (onClick != null && showChevron) {
                        Spacer(modifier = Modifier.width(6.dp))
                        val phosphorChevron = rememberAppPhosphorIconOrNull("KeyboardArrowRight")
                        val useMiuixChevron = phosphorChevron == null && currentAppSemanticIconFamily() == AppSemanticIconFamily.MIUIX
                        Icon(
                            imageVector = phosphorChevron
                                ?: if (useMiuixChevron) MiuixIcons.Symbol.NativeArrowRight.toCachedImageVector(SymbolWeights.Light) else Icons.AutoMirrored.Filled.ArrowForwardIos,
                            contentDescription = null,
                            tint = chevronTint,
                            modifier = if (useMiuixChevron) Modifier.size(width = 10.dp, height = 16.dp) else Modifier.size(rowSpec.trailingIconSizeDp.dp)
                        )
                    }
                }
            }
        }
        return
    }
    if (clickableRenderer != AppClickableItemRenderer.MD3_BASIC) {
        BasicComponent(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = rowSpec.minTouchTargetHeightDp.dp)
                .then(miuixContentModifier),
            title = title,
            summary = subtitle,
            onClick = miuixClick,
            insideMargin = PaddingValues(
                horizontal = rowSpec.insideHorizontalPaddingDp.dp,
                vertical = rowSpec.insideVerticalPaddingDp.dp
            ),
            startAction = {
                when {
                    leadingContent != null -> leadingContent()
                    icon != null -> {
                        Box(
                            modifier = Modifier
                                .size(visualSpec.iconContainerSizeDp.dp)
                                .appPreferenceIconBackground(
                                    color = effectiveIconTint.copy(alpha = iconBackgroundAlpha),
                                    cornerRadius = visualSpec.iconCornerRadiusDp.dp,
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = iconContentColor,
                                modifier = Modifier.size(visualSpec.iconGlyphSizeDp.dp)
                            )
                        }
                    }

                    iconPainter != null -> {
                        Box(
                            modifier = Modifier
                                .size(visualSpec.iconContainerSizeDp.dp)
                                .appPreferenceIconBackground(
                                    color = if (effectiveIconTint == Color.Unspecified) {
                                        Color.Transparent
                                    } else {
                                        effectiveIconTint.copy(alpha = iconBackgroundAlpha)
                                    },
                                    cornerRadius = visualSpec.iconCornerRadiusDp.dp,
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = iconPainter,
                                contentDescription = null,
                                tint = iconContentColor,
                                modifier = Modifier.size(visualSpec.iconGlyphSizeDp.dp)
                            )
                        }
                    }
                }
            },
            endActions = {
                trailingContent?.invoke()
                if (!value.isNullOrBlank()) {
                    Text(
                        text = value,
                        style = MaterialTheme.typography.bodySmall,
                        color = AppSurfaceTokens.onSurfaceVariantSummary(),
                        maxLines = APP_PREFERENCE_VALUE_MAX_LINES,
                        softWrap = true,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        textAlign = androidx.compose.ui.text.style.TextAlign.End,
                        modifier = Modifier
                            .widthIn(max = APP_PREFERENCE_VALUE_MAX_WIDTH_DP.dp)
                            .onLongPressAction(
                                enabled = enableCopy && onCopyRequest != null,
                                onLongPress = { onCopyRequest?.invoke(copyValue ?: value, title) },
                            )
                    )
                    Spacer(modifier = Modifier.width(rowSpec.trailingSpacingDp.dp))
                }
                if (onClick != null && showChevron) {
                    val phosphorChevron = rememberAppPhosphorIconOrNull("KeyboardArrowRight")
                    val useMiuixChevron = phosphorChevron == null && currentAppSemanticIconFamily() == AppSemanticIconFamily.MIUIX
                    Icon(
                        imageVector = phosphorChevron
                            ?: if (useMiuixChevron) MiuixIcons.Symbol.NativeArrowRight.toCachedImageVector(SymbolWeights.Light) else Icons.AutoMirrored.Filled.ArrowForwardIos,
                        contentDescription = null,
                        tint = AppSurfaceTokens.onSurfaceVariantActions(),
                        modifier = if (useMiuixChevron) Modifier.size(width = 10.dp, height = 16.dp) else Modifier.size(rowSpec.trailingIconSizeDp.dp)
                    )
                }
            }
        )
        return
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = onClick != null) { onClick?.invoke() }
            .then(contentModifier)
            .padding(horizontal = rowSpec.insideHorizontalPaddingDp.dp, vertical = rowSpec.insideVerticalPaddingDp.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (centered) Arrangement.Center else Arrangement.Start
    ) {
        if (!centered) {
            if (leadingContent != null) {
                leadingContent()
                Spacer(modifier = Modifier.width(12.dp))
            } else if (icon != null || iconPainter != null) {
                if (effectiveIconTint != Color.Unspecified) {
                    Box(
                        modifier = Modifier
                            .size(visualSpec.iconContainerSizeDp.dp)
                            .appPreferenceIconBackground(
                                color = effectiveIconTint.copy(alpha = iconBackgroundAlpha),
                                cornerRadius = iconCornerRadius,
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (icon != null) {
                            Icon(
                                icon,
                                contentDescription = null,
                                tint = iconContentColor,
                                modifier = Modifier.size(visualSpec.iconGlyphSizeDp.dp)
                            )
                        } else if (iconPainter != null) {
                            Icon(
                                painter = iconPainter,
                                contentDescription = null,
                                tint = iconContentColor,
                                modifier = Modifier.size(visualSpec.iconGlyphSizeDp.dp)
                            )
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier.size(visualSpec.iconContainerSizeDp.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (icon != null) {
                            Icon(
                                icon,
                                contentDescription = null,
                                tint = Color.Unspecified,
                                modifier = Modifier.size(visualSpec.iconContainerSizeDp.dp)
                            )
                        } else if (iconPainter != null) {
                            Icon(
                                painter = iconPainter,
                                contentDescription = null,
                                tint = Color.Unspecified,
                                modifier = Modifier.size(visualSpec.iconContainerSizeDp.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.width(14.dp))
            }
        }

        if (centered) {
            Text(
                text = appSearchHighlightedText(title),
                style = MaterialTheme.typography.bodyLarge,
                color = textColor,
                modifier = Modifier,
                maxLines = 1,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        } else {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = appSearchHighlightedText(title),
                    style = MaterialTheme.typography.bodyLarge,
                    color = textColor,
                    softWrap = true,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Start
                )
                if (subtitle != null) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = appSearchHighlightedText(subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = subtitleColor,
                        softWrap = true,
                    )
                }
            }
        }

        if (!centered) {
            Spacer(modifier = Modifier.width(rowSpec.trailingSpacingDp.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                trailingContent?.invoke()
                if (!value.isNullOrBlank()) {
                    Text(
                        text = value,
                        style = MaterialTheme.typography.bodyMedium,
                        color = valueColor,
                        maxLines = APP_PREFERENCE_VALUE_MAX_LINES,
                        softWrap = true,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        textAlign = androidx.compose.ui.text.style.TextAlign.End,
                        modifier = Modifier
                            .appPreferenceValueTextModifier()
                            .onLongPressAction(
                                enabled = enableCopy && onCopyRequest != null,
                                onLongPress = { onCopyRequest?.invoke(copyValue ?: value, title) },
                            )
                    )
                }
                if (onClick != null && showChevron) {
                    Spacer(modifier = Modifier.width(6.dp))
                    val phosphorChevron = rememberAppPhosphorIconOrNull("KeyboardArrowRight")
                    val useMiuixChevron = phosphorChevron == null && currentAppSemanticIconFamily() == AppSemanticIconFamily.MIUIX
                    Icon(
                        imageVector = phosphorChevron
                            ?: if (useMiuixChevron) MiuixIcons.Symbol.NativeArrowRight.toCachedImageVector(SymbolWeights.Light) else Icons.AutoMirrored.Filled.ArrowForwardIos,
                        contentDescription = null,
                        tint = chevronTint,
                        modifier = if (useMiuixChevron) Modifier.size(width = 10.dp, height = 16.dp) else Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun AdaptivePreferenceDividerRenderer(
    modifier: Modifier = Modifier,
    startIndent: androidx.compose.ui.unit.Dp = 66.dp
) {
    // 迁移后所有样式统一使用 0.dp 分隔线，渲染器保持空操作。
    return
}


@Composable
fun AdaptivePreferenceGridItemRenderer(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit,
    iconTint: Color = AppContentColors.secondaryText(),
    containerColor: Color = MaterialTheme.colorScheme.surface,
    contentColor: Color = AppContentColors.primaryText(),
    modifier: Modifier = Modifier
) {
    val uiStyle = LocalAppUiStyle.current
    val visualSpec = rememberAdaptiveListComponentVisualSpec()
    val iconTreatment = LocalAppPreferenceIconTreatment.current
    val iconStyle = rememberResolvedAppIconStyle()
    val effectiveIconTint = rememberAdaptivePreferenceIconContainerColor(iconTint, colorKey = title)
    val filledIconContentColor = rememberAdaptivePreferenceIconContentColor(effectiveIconTint)
    val iconContentColor = if (useColorfulPreferenceIcons()) filledIconContentColor else resolveAdaptivePreferenceIconGlyphColor(
        treatment = iconTreatment,
        iconStyle = iconStyle,
        containerContentColor = filledIconContentColor,
        semanticIconColor = effectiveIconTint,
    )
    val iconBackgroundAlpha = if (useColorfulPreferenceIcons()) 1f else resolveAdaptivePreferenceIconBackgroundAlpha(
        iconTreatment,
        visualSpec.iconBackgroundAlpha,
        iconStyle,
    )
    val itemCornerRadius = visualSpec.gridCornerRadiusDp.dp
    val resolvedContainerColor = resolveGlobalWallpaperListContainerColor(
        containerColor = containerColor,
        colorScheme = MaterialTheme.colorScheme,
        globalWallpaperVisible = LocalGlobalWallpaperBackdropVisible.current,
        targetAlpha = 0.62f
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(itemCornerRadius))
            .background(resolvedContainerColor)
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(if (useColorfulPreferenceIcons()) 32.dp else 48.dp)
                .appPreferenceIconBackground(
                    color = effectiveIconTint.copy(alpha = iconBackgroundAlpha),
                    cornerRadius = AppShapes.containerCornerDp(ContainerLevel.Field),
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconContentColor,
                modifier = Modifier.size(if (useColorfulPreferenceIcons()) 22.dp else 26.dp)
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = appSearchHighlightedText(title),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = contentColor,
            maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
        )
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun AdaptiveSearchFieldRenderer(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = androidx.compose.ui.res.stringResource(com.android.purebilibili.designsystem.R.string.ds_search),
    containerColor: Color = Color.Unspecified,
    forceExpandedInput: Boolean = false,
    onSearch: () -> Unit = {},
    onClear: () -> Unit = { onQueryChange("") },
    showClearAction: Boolean = true,
    autoFocusEnabled: Boolean = forceExpandedInput,
    focusRequester: FocusRequester? = null,
    interactionSource: MutableInteractionSource? = null,
    leadingIconHorizontalOffset: Dp = 0.dp,
) {
    // Compact geometry is shared by MD3 and Miuix. Avoid constraining the stock
    // SearchBar input (56dp minimum), which crops its decoration instead of shrinking it.
    AppCompactInputField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier.fillMaxWidth().appSearchElasticPress(),
        placeholder = placeholder,
        containerColor = if (containerColor == Color.Unspecified) AppSurfaceTokens.searchContainer() else containerColor,
        autoFocusEnabled = autoFocusEnabled,
        focusRequester = focusRequester,
        interactionSource = interactionSource,
        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Search),
        keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSearch = { onSearch() }),
        leadingIcon = {
            val phosphorSearch = rememberAppPhosphorIconOrNull("Search")
            val useMiuixIcons = phosphorSearch == null && currentAppSemanticIconFamily() == AppSemanticIconFamily.MIUIX
            AppIcon(
                imageVector = phosphorSearch
                    ?: if (useMiuixIcons) MiuixIcons.Symbol.NativeSearch.toCachedImageVector() else Icons.Default.Search,
                contentDescription = null,
                modifier = Modifier.padding(start = leadingIconHorizontalOffset).size(if (useMiuixIcons || phosphorSearch != null) 20.dp else 22.dp),
            )
        },
        trailingIcon = if (showClearAction && query.isNotEmpty()) {
            {
                val phosphorClear = rememberAppPhosphorIconOrNull("Clear")
                val useMiuixIcons = phosphorClear == null && currentAppSemanticIconFamily() == AppSemanticIconFamily.MIUIX
                AppIconButton(onClick = onClear, modifier = Modifier.size(32.dp)) {
                    AppIcon(
                        imageVector = phosphorClear
                            ?: if (useMiuixIcons) MiuixIcons.Symbol.NativeSearchCleanup.toCachedImageVector() else Icons.Default.Clear,
                        contentDescription = androidx.compose.ui.res.stringResource(com.android.purebilibili.designsystem.R.string.ds_clear_search),
                        modifier = if (useMiuixIcons || phosphorClear != null) Modifier.size(18.dp) else Modifier,
                    )
                }
            }
        } else null,
    )
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun AppSearchEntry(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = androidx.compose.ui.res.stringResource(com.android.purebilibili.designsystem.R.string.ds_search),
    containerColor: Color = Color.Unspecified,
    centeredContent: Boolean = false,
    openOnFocus: Boolean = true,
    showPlaceholder: Boolean = true,
) {
    val uiStyle = LocalAppUiStyle.current
    val nativeMiuix = isMiuixNonGlassEnabled()
    val hintColor = if (nativeMiuix) MiuixTheme.colorScheme.onSurfaceContainerHigh else AppContentColors.secondaryText()
    val shape = if (nativeMiuix) androidx.compose.foundation.shape.CircleShape
        else if (uiStyle == AppUiStyle.MIUIX) androidx.compose.foundation.shape.RoundedCornerShape(12.dp)
        else androidx.compose.foundation.shape.CircleShape
    val defaultContainerColor = if (nativeMiuix) MiuixTheme.colorScheme.surfaceContainerHigh
        else AppSurfaceTokens.searchContainer()
    val labelStyle = if (nativeMiuix) MiuixTheme.textStyles.main.copy(
        fontSize = SearchBarDefaults.InputFieldFontSize,
        fontWeight = FontWeight.Medium,
    ) else MaterialTheme.typography.bodyMedium
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = if (nativeMiuix) SearchBarDefaults.InputFieldMinHeight else 40.dp)
            .then(if (nativeMiuix) Modifier else Modifier.appSearchElasticPress())
            .clip(shape)
            .background(if (containerColor == Color.Unspecified) defaultContainerColor else containerColor)
            .onFocusChanged { if (openOnFocus && it.isFocused) onClick() }
            .clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp),
        horizontalArrangement = if (centeredContent) Arrangement.Center else Arrangement.Start,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val phosphorSearch = rememberAppPhosphorIconOrNull("Search")
        if (phosphorSearch != null) {
            AppIcon(
                imageVector = phosphorSearch,
                contentDescription = if (showPlaceholder) null else "搜索",
                tint = hintColor,
                modifier = Modifier.size(20.dp),
            )
        } else if (currentAppSemanticIconFamily() == AppSemanticIconFamily.MIUIX) {
            top.yukonga.miuix.kmp.basic.Icon(
                imageVector = MiuixIcons.Symbol.NativeSearch.toCachedImageVector(),
                contentDescription = if (showPlaceholder) null else androidx.compose.ui.res.stringResource(com.android.purebilibili.designsystem.R.string.ds_search),
                tint = hintColor,
            )
        } else {
            AppIcon(Icons.Default.Search, contentDescription = if (showPlaceholder) null else androidx.compose.ui.res.stringResource(com.android.purebilibili.designsystem.R.string.ds_search),
                tint = hintColor, modifier = Modifier.size(22.dp))
        }
        if (showPlaceholder) {
            Spacer(Modifier.width(8.dp))
            AppText(placeholder, color = hintColor, style = labelStyle,
                maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun AdaptiveTextFieldRenderer(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String? = null,
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    isError: Boolean = false,
    keyboardOptions: androidx.compose.foundation.text.KeyboardOptions = androidx.compose.foundation.text.KeyboardOptions.Default,
    supportingText: @Composable (() -> Unit)? = null,
) {
    val uiStyle = LocalAppUiStyle.current
    if (shouldUseNativeMiuixSearchBar(uiStyle)) {
        val nativeError = isMiuixNonGlassEnabled() && isError
        val errorColor = AppContentColors.error()
        Column(modifier = modifier.fillMaxWidth()) {
            com.android.purebilibili.core.ui.ProvideAppHapticScene(com.android.purebilibili.core.ui.AppHapticScene.TEXT) {
                MiuixTextField(
                    value = value,
                    onValueChange = onValueChange,
                    // 原生输入框本身只在聚焦时绘制边框，错误态额外保留失焦后的轮廓。
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (nativeError) Modifier.squircleBorder(
                            width = 2.dp,
                            color = errorColor,
                            cornerRadius = MiuixTextFieldDefaults.CornerRadius,
                        ) else Modifier),
                    label = label ?: placeholder.orEmpty(),
                    useLabelAsPlaceholder = label == null,
                    keyboardOptions = keyboardOptions,
                    singleLine = singleLine,
                    minLines = minLines,
                    maxLines = maxLines,
                    colors = MiuixTextFieldDefaults.textFieldColors(
                        labelColor = if (nativeError) errorColor else MiuixTheme.colorScheme.onSecondaryContainer,
                        borderColor = if (isError) {
                            errorColor
                        } else {
                            MiuixTheme.colorScheme.primary
                        },
                    ),
                )
            }
            supportingText?.invoke()
        }
        return
    }
    com.android.purebilibili.core.ui.ProvideAppHapticScene(com.android.purebilibili.core.ui.AppHapticScene.TEXT) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = modifier.fillMaxWidth(),
            label = label?.let { { Text(it) } },
            placeholder = placeholder?.let { { Text(it) } },
            keyboardOptions = keyboardOptions,
            singleLine = singleLine,
            minLines = minLines,
            maxLines = maxLines,
            isError = isError,
            supportingText = supportingText
        )
    }
}

@Composable
private fun MiuixAdaptiveSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier,
    placeholder: String,
    containerColor: Color,
    height: androidx.compose.ui.unit.Dp,
    forceExpandedInput: Boolean = false,
    onSearch: () -> Unit = {},
    interactionSource: MutableInteractionSource? = null,
) {
    if (forceExpandedInput) {
        InputField(
            query = query,
            onQueryChange = onQueryChange,
            onSearch = { onSearch() },
            expanded = true,
            onExpandedChange = {},
            modifier = modifier
                .fillMaxWidth()
                .height(height),
            label = placeholder,
            color = containerColor,
            interactionSource = interactionSource,
        )
        return
    }
    var expanded by rememberSaveable {
        mutableStateOf(query.isNotBlank())
    }
    InputField(
        query = query,
        onQueryChange = onQueryChange,
        onSearch = { onSearch() },
        expanded = expanded || query.isNotBlank(),
        onExpandedChange = { expanded = it },
        modifier = modifier
            .fillMaxWidth()
            .height(height),
        label = placeholder,
        color = containerColor,
        interactionSource = interactionSource,
    )
}
