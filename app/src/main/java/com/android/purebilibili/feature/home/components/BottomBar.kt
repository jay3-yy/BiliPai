// 文件路径: feature/home/components/BottomBar.kt
package com.android.purebilibili.feature.home.components

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.core.ui.liquidglass.primitives.withGlassCorners
import com.android.purebilibili.core.ui.liquidglass.primitives.drawGlassFrontRim

import com.android.purebilibili.core.ui.animation.rememberLiquidIndicatorWobble
import com.android.purebilibili.core.ui.animation.liquidWobbleScaleX
import com.android.purebilibili.core.ui.animation.liquidWobbleScaleY


import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppInteractionColors

import com.android.purebilibili.core.ui.resolveMatchedLiquidIndicatorHeightDp
import com.android.purebilibili.core.ui.AppIconStyle
import com.android.purebilibili.core.ui.AppSemanticIconFamily
import com.android.purebilibili.core.ui.resolveAppSearchGlyphOpticalScale
import com.android.purebilibili.core.ui.rememberResolvedAppIconStyle
import com.android.purebilibili.core.ui.AppChromeSizeTokens
import com.android.purebilibili.core.ui.AppBottomNavigationHost
import com.android.purebilibili.core.ui.AppSpacingTokens
import com.android.purebilibili.core.ui.components.AppNavigationBar
import com.android.purebilibili.core.ui.components.AppNavigationBarItem
import com.android.purebilibili.core.ui.components.AppPlatformNavigationBar
import com.android.purebilibili.core.ui.components.AppPlatformNavigationBarDisplayMode
import com.android.purebilibili.core.ui.components.AppPlatformNavigationBarItem
import com.android.purebilibili.core.ui.components.AppSurface

import com.android.purebilibili.core.ui.OpticalContrastPalette

import android.os.Build
import android.os.SystemClock
import androidx.annotation.StringRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.combinedClickable  // [新增] 组合点击支持
import androidx.compose.foundation.ExperimentalFoundationApi // [新增]
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuOpen
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CollectionsBookmark
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.WatchLater
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.WatchLater
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.appSearchElasticPress
import com.android.purebilibili.core.ui.components.appElasticPress
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import com.android.purebilibili.core.ui.components.AppMaterial3Toolbar
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.TextButton
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.appTabularNumberTextStyle
import com.android.purebilibili.core.ui.appTextStyleWithLineHeightStyle
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.composed
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer  //  晃动动画
import androidx.compose.ui.graphics.shadow.Shadow as ComposeShadow
import androidx.compose.ui.graphics.lerp as lerpColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.zIndex
import com.android.purebilibili.R
import com.android.purebilibili.navigation.ScreenRoutes
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.collectLatest
import com.android.purebilibili.core.ui.rememberDecorativeAnimationGate
import com.android.purebilibili.core.ui.ProvideAppGlassPopupContentColors
import com.android.purebilibili.core.ui.components.AppGlassMenu
import com.android.purebilibili.core.ui.components.AppGlassMenuPlacement
import com.android.purebilibili.core.ui.components.appGlassMenuAvailable
import com.android.purebilibili.core.ui.performance.isLowBlurBudgetForced
import com.android.purebilibili.core.ui.popup.PopupAnchorOverlap
import com.android.purebilibili.core.ui.popup.resolveAppGlassSurfaceColor
import com.android.purebilibili.core.util.Logger
import com.android.purebilibili.feature.search.BOTTOM_SUGGEST_DIAG_TAG
import com.android.purebilibili.feature.search.BottomBarSearchPanelViewModel
import com.android.purebilibili.feature.search.SearchSuggestionList
import com.android.purebilibili.feature.search.SearchSuggestionUiModel
import com.android.purebilibili.feature.search.SearchSuggestionSurfaceMode
import com.android.purebilibili.feature.search.resolveSearchSuggestionMenuPolicy
import com.android.purebilibili.feature.search.resolveSearchSuggestionSurfaceMode
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import androidx.compose.ui.unit.sp
import androidx.compose.ui.draw.alpha
import com.android.purebilibili.core.ui.blur.shouldAllowDirectHazeLiquidGlassFallback
import com.android.purebilibili.core.ui.blur.shouldAllowHomeChromeLiquidGlass
import com.android.purebilibili.core.ui.blur.shouldAllowRenderEffectBackedHazeEffect
import com.android.purebilibili.core.ui.blur.unifiedBlur
import com.android.purebilibili.core.ui.blur.currentUnifiedBlurIntensity
import com.android.purebilibili.core.ui.blur.BlurStyles
import com.android.purebilibili.core.ui.blur.BlurSurfaceType
import com.android.purebilibili.core.ui.adaptive.MotionTier
import com.android.purebilibili.core.ui.LocalGlobalWallpaperBackdropVisible
import com.android.purebilibili.core.ui.resolveGlobalWallpaperProtectiveColor
import dev.chrisbanes.haze.HazeState
import com.android.purebilibili.core.util.HapticType
import com.android.purebilibili.core.util.rememberHapticFeedback
import com.android.purebilibili.core.theme.iOSSystemGray
import com.android.purebilibili.core.theme.iOSSystemGray3
import com.android.purebilibili.core.theme.iOSSystemGray6
import com.android.purebilibili.core.theme.iOSRed
import com.android.purebilibili.core.theme.BottomBarColors  // 统一底栏颜色配置
import com.android.purebilibili.core.theme.BottomBarColorPalette  // 调色板
import com.android.purebilibili.core.theme.LocalCornerRadiusScale
import com.android.purebilibili.core.theme.AppUiStyle
import com.android.purebilibili.core.theme.LocalAppUiStyle

import kotlinx.coroutines.launch  //  延迟导航
import com.android.purebilibili.feature.home.LocalHomeScrollOffset
import com.android.purebilibili.feature.home.HomeVisualPalette
import com.android.purebilibili.core.ui.motion.BottomBarMotionProfile
import com.android.purebilibili.core.ui.motion.AppMotionEasing
import com.android.purebilibili.core.ui.motion.resolveBottomBarMotionSpec
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.ContainerLevel
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import com.android.purebilibili.feature.home.components.liquid.InnerShadow as MiuixInnerShadow
import com.android.purebilibili.feature.home.components.liquid.innerShadow as miuixInnerShadow
import com.android.purebilibili.feature.home.components.liquid.lens as miuixLens
import com.android.purebilibili.feature.home.components.liquid.rememberCombinedBackdrop as rememberMiuixCombinedBackdrop
import com.android.purebilibili.feature.home.components.liquid.vibrancy as miuixVibrancy
import androidx.compose.foundation.shape.RoundedCornerShape as RoundedCornerShapeAlias
import androidx.compose.ui.Modifier.Companion.then
import dev.chrisbanes.haze.hazeSource
import com.android.purebilibili.core.store.BottomBarLiquidGlassPreset
import com.android.purebilibili.core.store.BottomBarSearchAutoExpandMode
import com.android.purebilibili.core.store.BottomBarSearchLayoutMode
import com.android.purebilibili.core.store.LiquidGlassStyle // [New] Top-level enum
import com.android.purebilibili.core.store.LiquidGlassMode
import androidx.compose.animation.core.EaseOut
import kotlin.math.sign
import top.yukonga.miuix.kmp.blur.Backdrop as MiuixBackdrop
import top.yukonga.miuix.kmp.blur.blur as miuixBlur
import top.yukonga.miuix.kmp.blur.drawBackdrop as miuixDrawBackdrop
import top.yukonga.miuix.kmp.material.EdgeLightSource
import top.yukonga.miuix.kmp.material.EdgePeak
import top.yukonga.miuix.kmp.material.EdgeStroke
import com.android.purebilibili.core.ui.liquidglass.optical.drawGlassEdgeStroke
import top.yukonga.miuix.kmp.blur.layerBackdrop as miuixLayerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop as rememberMiuixLayerBackdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import com.android.purebilibili.core.ui.toCachedImageVector
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.basic.NavigationBarDefaults as MiuixNavigationBarDefaults
private val iosIndicatorSpecular = EdgeStroke(
    width = AppSpacingTokens.Micro / 2,
    bevel = AppSpacingTokens.Micro,
    color = OpticalContrastPalette.Highlight.copy(alpha = 0.12f),
    primary = EdgeLightSource(0.5f, -0.3f, -0.05f, OpticalContrastPalette.Highlight),
    secondary = EdgeLightSource(0.5f, 0.8f, -0.5f, OpticalContrastPalette.Highlight, intensity = 0.4f),
    peak = EdgePeak.Dual,
)

/**
 * 底部导航项枚举。图标由当前主题的导航图标策略统一解析。
 */
enum class BottomNavItem(
    val label: String,
    @StringRes val labelRes: Int,
    @StringRes val contentDescriptionRes: Int,
    val legacyAliases: List<String> = emptyList(),
    val route: String // [新增] 路由地址
) {
    HOME(
        "推荐",
        R.string.bottom_nav_home,
        R.string.bottom_nav_home,
        emptyList(),
        ScreenRoutes.Home.route
    ),
    DYNAMIC(
        "动态",
        R.string.bottom_nav_dynamic,
        R.string.bottom_nav_dynamic,
        emptyList(),
        ScreenRoutes.Dynamic.route
    ),
    STORY(
        "刷视频",
        R.string.bottom_nav_story,
        R.string.bottom_nav_story,
        emptyList(),
        ScreenRoutes.Story.baseRoute
    ),
    HISTORY(
        "历史",
        R.string.bottom_nav_history,
        R.string.bottom_nav_history_desc,
        listOf("历史记录"),
        ScreenRoutes.History.route
    ),
    LISTEN_VIDEO(
        "听视频",
        R.string.bottom_nav_listen_video,
        R.string.bottom_nav_listen_video_desc,
        listOf("音乐"),
        ScreenRoutes.ListenVideo.route
    ),
    PROFILE(
        "我的",
        R.string.bottom_nav_profile,
        R.string.bottom_nav_profile_desc,
        listOf("个人中心"),
        ScreenRoutes.Profile.route
    ),
    FAVORITE(
        "收藏",
        R.string.bottom_nav_favorite,
        R.string.bottom_nav_favorite_desc,
        listOf("收藏夹"),
        ScreenRoutes.Favorite.route
    ),
    FAVORITE_SUBSCRIBED(
        "合集订阅",
        R.string.bottom_nav_favorite_subscribed,
        R.string.bottom_nav_favorite_subscribed_desc,
        listOf("订阅合集", "订阅收藏夹"),
        ScreenRoutes.FavoriteSubscribed.route
    ),
    SUBSCRIPTIONS(
        "订阅",
        R.string.bottom_nav_subscriptions,
        R.string.bottom_nav_subscriptions_desc,
        listOf("订阅源", "RSS"),
        ScreenRoutes.Subscriptions.route
    ),
    LIVE(
        "直播",
        R.string.bottom_nav_live,
        R.string.bottom_nav_live,
        emptyList(),
        ScreenRoutes.LiveList.route
    ),
    WATCHLATER(
        "稍后看",
        R.string.bottom_nav_watch_later,
        R.string.bottom_nav_watch_later_desc,
        listOf("稍后再看"),
        ScreenRoutes.WatchLater.route
    ),
    SETTINGS(
        "设置",
        R.string.bottom_nav_settings,
        R.string.bottom_nav_settings,
        emptyList(),
        ScreenRoutes.Settings.route
    ),
    PLUGINS(
        "插件",
        R.string.plugins_center_title,
        R.string.plugins_center_title,
        listOf("插件中心"),
        ScreenRoutes.PluginsSettings.createRoute()
    )
}

@Composable
internal fun resolveBottomNavItemLabel(
    item: BottomNavItem,
    customLabels: Map<String, String> = emptyMap(),
): String = customLabels[item.name]?.takeIf(String::isNotBlank) ?: stringResource(item.labelRes)

@Composable
internal fun resolveBottomNavItemContentDescription(item: BottomNavItem): String =
    stringResource(item.contentDescriptionRes)

internal fun resolveBottomNavItemLookupKeys(item: BottomNavItem): Set<String> {
    return linkedSetOf(
        item.name,
        item.name.lowercase(),
        item.name.uppercase(),
        item.route,
        item.route.lowercase(),
        item.route.uppercase(),
        item.label,
        item.label.lowercase(),
        *item.legacyAliases.toTypedArray()
    )
}

internal data class BottomBarLayoutPolicy(
    val horizontalPadding: Dp,
    val rowPadding: Dp,
    val maxBarWidth: Dp
)

internal enum class Md3BottomBarDisplayMode {
    IconAndText,
    IconOnly,
    TextOnly
}

internal data class Md3BottomBarFloatingChromeSpec(
    val cornerRadiusDp: Float,
    val horizontalOutsidePaddingDp: Float,
    val innerHorizontalPaddingDp: Float,
    val itemSpacingDp: Float,
    val shadowElevationDp: Float,
    val showDivider: Boolean
)

internal data class MaterialDockedBottomBarItemColors(
    val selectedIconColor: Color,
    val selectedTextColor: Color,
    val indicatorColor: Color,
    val unselectedIconColor: Color,
    val unselectedTextColor: Color
)

internal fun resolveMaterialDockedBottomBarItemColors(
    themePrimary: Color,
    onSurfaceVariant: Color,
    secondaryContainer: Color
): MaterialDockedBottomBarItemColors {
    return MaterialDockedBottomBarItemColors(
        selectedIconColor = themePrimary,
        selectedTextColor = themePrimary,
        indicatorColor = secondaryContainer,
        unselectedIconColor = onSurfaceVariant,
        unselectedTextColor = onSurfaceVariant
    )
}

internal fun resolveDockedBottomBarIndicatorColor(
    defaultColor: Color,
    hasUiSkinDecoration: Boolean,
): Color = if (hasUiSkinDecoration) Color.Transparent else defaultColor

internal fun resolveFloatingBottomBarContainerColor(
    defaultColor: Color,
    mode: FloatingBottomBarMode,
    hasUiSkinDecoration: Boolean,
): Color = if (mode == FloatingBottomBarMode.None && hasUiSkinDecoration) {
    Color.Transparent
} else {
    defaultColor
}

internal fun resolveBiliPaiFloatingContainerColor(
    defaultColor: Color,
    usePlainMiuixFloatingBar: Boolean,
    mode: FloatingBottomBarMode,
    hasUiSkinDecoration: Boolean,
): Color = if (usePlainMiuixFloatingBar && !hasUiSkinDecoration) {
    defaultColor.copy(alpha = 1f)
} else {
    resolveFloatingBottomBarContainerColor(
        defaultColor = defaultColor,
        mode = mode,
        hasUiSkinDecoration = hasUiSkinDecoration,
    )
}

internal fun resolveMd3BottomBarFloatingChromeSpec(
    isFloating: Boolean
): Md3BottomBarFloatingChromeSpec {
    return if (isFloating) {
        Md3BottomBarFloatingChromeSpec(
            cornerRadiusDp = 50f,
            horizontalOutsidePaddingDp = 36f,
            innerHorizontalPaddingDp = 12f,
            itemSpacingDp = 12f,
            shadowElevationDp = 1f,
            showDivider = false
        )
    } else {
        Md3BottomBarFloatingChromeSpec(
            cornerRadiusDp = 0f,
            horizontalOutsidePaddingDp = 0f,
            innerHorizontalPaddingDp = 0f,
            itemSpacingDp = 0f,
            shadowElevationDp = 0f,
            showDivider = true
        )
    }
}

internal fun resolveMd3BottomBarDisplayMode(labelMode: Int): Md3BottomBarDisplayMode {
    return when (normalizeBottomBarLabelMode(labelMode)) {
        1 -> Md3BottomBarDisplayMode.IconOnly
        2 -> Md3BottomBarDisplayMode.TextOnly
        else -> Md3BottomBarDisplayMode.IconAndText
    }
}

internal fun shouldUseOfficialMd3FloatingToolbar(
    isFloating: Boolean,
    liquidGlassEnabled: Boolean,
): Boolean = isFloating && !liquidGlassEnabled

internal data class AndroidNativeBottomBarTuning(
    val cornerRadiusDp: Float,
    val shellShadowElevationDp: Float,
    val shellBlurRadiusDp: Float,
    val shellSurfaceAlpha: Float,
    val outerHorizontalPaddingDp: Float,
    val innerHorizontalPaddingDp: Float,
    val indicatorHeightDp: Float,
    val indicatorLensRadiusDp: Float
)

internal enum class SharedFloatingBottomBarIconStyle {
    MATERIAL,
    MIUIX
}

internal data class AndroidNativeIndicatorSpec(
    val usesLens: Boolean,
    val captureTintedContentLayer: Boolean
)

internal fun resolveSharedBottomBarCapsuleShape(): androidx.compose.ui.graphics.Shape =
    AppShapes.SelectionIndicator

/** 浮动 dock 内容水平内边距：对齐系统桌面浮动底栏的 12dp 基准，玻璃与原生路径共用。 */
internal fun resolveBiliPaiFloatingBottomBarContentPadding(): Dp = AppSpacingTokens.Medium

/** 浮动 dock 最小总宽下限，防止极少项数时胶囊缩得过短。 */
internal fun resolveBiliPaiFloatingBottomBarMinWidth(): Dp = 150.dp

internal fun resolveBiliPaiFloatingBottomBarWidth(
    containerWidth: Dp,
    itemCount: Int,
    minEdgePadding: Dp,
    labelMode: Int = 0,
    cornerRadius: Dp = AppSpacingTokens.DoubleExtraLarge
): Dp {
    val safeItemCount = itemCount.coerceAtLeast(1)
    val contentPadding = resolveBiliPaiFloatingBottomBarContentPadding()
    val minimumItemWidth = cornerRadius.coerceAtLeast(AppSpacingTokens.None) * 2
    val contentPreferredItemWidth = when (normalizeBottomBarLabelMode(labelMode)) {
        1 -> minimumItemWidth
        2 -> AppSpacingTokens.TripleExtraLarge + AppSpacingTokens.Large + AppSpacingTokens.ExtraSmall
        else -> AppSpacingTokens.TripleExtraLarge + AppSpacingTokens.ExtraLarge + AppSpacingTokens.ExtraSmall
    }
    val preferredItemWidth = maxOf(contentPreferredItemWidth, minimumItemWidth)
    val preferredWidth = (preferredItemWidth * safeItemCount) + (contentPadding * 2)
    val minimumWidth = (minimumItemWidth * safeItemCount) + (contentPadding * 2)
    val widthCap = (containerWidth - (minEdgePadding * 2)).coerceAtLeast(minimumWidth)
    return minOf(preferredWidth, widthCap)
        .coerceAtLeast(resolveBiliPaiFloatingBottomBarMinWidth())
        .coerceAtMost(containerWidth)
}

internal fun resolveBiliPaiBottomBarItemSlotWidth(
    dockWidth: Dp,
    horizontalPadding: Dp,
    itemCount: Int
): Dp {
    val safeItemCount = itemCount.coerceAtLeast(1)
    return ((dockWidth - (horizontalPadding * 2)) / safeItemCount)
        .coerceAtLeast(AppSpacingTokens.None)
}

internal fun resolveBiliPaiBottomBarItemCenterX(
    itemIndex: Int,
    itemWidth: Dp,
    horizontalPadding: Dp
): Dp {
    val safeIndex = itemIndex.coerceAtLeast(0)
    return horizontalPadding + (itemWidth * safeIndex) + (itemWidth / 2f)
}

internal data class BiliPaiBottomBarSearchLayout(
    val dockWidth: Dp,
    val searchWidth: Dp,
    val gap: Dp,
    val minimumIndicatorWidth: Dp,
    val indicatorReferenceWidth: Dp,
)

internal fun resolveBiliPaiBottomBarSearchCircleSize(): Dp =
    AppSpacingTokens.TripleExtraLarge + AppSpacingTokens.Small

internal fun resolveBiliPaiExpandedHomeIconSize(): Dp = AppSpacingTokens.ExtraLarge + AppSpacingTokens.ExtraSmall

internal fun resolveBiliPaiExpandedHomeIconScale(): Float = 0.92f

internal fun resolveBiliPaiBottomBarSearchFieldExpanded(
    searchExpanded: Boolean,
    searchLayoutMode: BottomBarSearchLayoutMode
): Boolean {
    return searchExpanded && searchLayoutMode == BottomBarSearchLayoutMode.HOME_AND_SEARCH
}

/**
 * 「底栏搜索联想」开启后，点底栏搜索必须在原位展开胶囊输入框，而不是跳搜索页。
 *
 * 真机日志佐证：旧逻辑在默认 FULL_DOCK 模式下让点击走 `onSearchClick()` 进入
 * SearchScreen，输入发生在搜索页顶层输入框，底栏胶囊从未进入输入态，
 * 因此 BottomSuggestDiag 的 input/gate/path 链路一条都不会出现。
 */
internal fun resolveBottomBarSearchExpansionOverrideOnSuggestionClick(
    suggestionEnabled: Boolean,
    currentItem: BottomNavItem,
    searchEnabled: Boolean,
): BottomBarSearchExpansionOverride? = if (
    suggestionEnabled && searchEnabled && currentItem == BottomNavItem.HOME
) {
    BottomBarSearchExpansionOverride.EXPANDED
} else {
    null
}

/**
 * 视觉展开态：布局模式原有判据之外，联想开关开启时真实输入展开态也要展开输入框。
 * FULL_DOCK 默认不会把胶囊变成输入框，单靠 [resolveBottomBarSuggestionGateExpanded]
 * 只放开数据门控，用户仍然看不到可输入的胶囊。
 */
internal fun resolveBottomBarInlineSearchFieldExpanded(
    layoutAwareExpanded: Boolean,
    inlineSuggestionActive: Boolean,
    effectiveExpanded: Boolean,
): Boolean = layoutAwareExpanded || (inlineSuggestionActive && effectiveExpanded)

internal fun resolveBiliPaiBottomBarSearchLayout(
    containerWidth: Dp,
    itemCount: Int,
    minEdgePadding: Dp,
    searchEnabled: Boolean,
    searchExpanded: Boolean,
    labelMode: Int = 0,
    cornerRadius: Dp = AppSpacingTokens.DoubleExtraLarge,
    searchLayoutMode: BottomBarSearchLayoutMode = BottomBarSearchLayoutMode.FULL_DOCK,
    /** 联想开关开启时，FULL_DOCK 也需要给原位展开的输入框分配展开宽度。 */
    forceExpandedSearchWidth: Boolean = false
): BiliPaiBottomBarSearchLayout {
    val baseDockWidth = resolveBiliPaiFloatingBottomBarWidth(
        containerWidth = containerWidth,
        itemCount = itemCount,
        minEdgePadding = minEdgePadding,
        labelMode = labelMode,
        cornerRadius = cornerRadius
    )
    if (!searchEnabled) {
        return BiliPaiBottomBarSearchLayout(
            dockWidth = baseDockWidth,
            searchWidth = AppSpacingTokens.None,
            gap = AppSpacingTokens.None,
            minimumIndicatorWidth = AppSpacingTokens.None,
            indicatorReferenceWidth = resolveBiliPaiBottomBarItemSlotWidth(
                dockWidth = baseDockWidth,
                horizontalPadding = resolveBiliPaiFloatingBottomBarContentPadding(),
                itemCount = itemCount,
            ),
        )
    }

    val gap = AppSpacingTokens.Small
    val paddedAvailable = (containerWidth - (minEdgePadding * 2)).coerceAtLeast(AppSpacingTokens.None)
    val fullAvailable = containerWidth.coerceAtLeast(AppSpacingTokens.None)
    val searchCircleSize = resolveBiliPaiBottomBarSearchCircleSize()
    val collapsedSearchWidth = searchCircleSize
    val compactHomeDockSize = searchCircleSize
    val expandedSearchWidth = minOf(
        AppSpacingTokens.TripleExtraLarge * 6 - AppSpacingTokens.Small,
        (paddedAvailable - compactHomeDockSize - gap).coerceAtLeast(
            AppSpacingTokens.TripleExtraLarge * 3 + AppSpacingTokens.DoubleExtraLarge
        )
    )
    val useCompactLayout = searchLayoutMode == BottomBarSearchLayoutMode.HOME_AND_SEARCH
    val useExpandedSearchWidth = searchExpanded && (useCompactLayout || forceExpandedSearchWidth)
    val targetSearchWidth = if (useExpandedSearchWidth) {
        expandedSearchWidth
    } else {
        collapsedSearchWidth
    }
    val targetDockWidth = if (useCompactLayout && searchExpanded) {
        minOf(
            compactHomeDockSize,
            (paddedAvailable - targetSearchWidth - gap).coerceAtLeast(AppSpacingTokens.None)
        )
    } else {
        // Spend outer padding before shrinking navigation slots so icon+label
        // geometry stays close to the search-off dock.
        minOf(
            baseDockWidth,
            (fullAvailable - targetSearchWidth - gap).coerceAtLeast(AppSpacingTokens.None)
        )
    }
    return BiliPaiBottomBarSearchLayout(
        dockWidth = targetDockWidth,
        searchWidth = targetSearchWidth,
        gap = gap,
        // The indicator must match the navigation slot. Keeping the pre-search
        // width makes it overlap neighbouring destinations and shifts it at the dock edges.
        minimumIndicatorWidth = AppSpacingTokens.None,
        // Preserve the uncompressed selected-background proportions when the
        // adjacent search control takes width away from the navigation dock.
        indicatorReferenceWidth = resolveBiliPaiBottomBarItemSlotWidth(
            dockWidth = baseDockWidth,
            horizontalPadding = resolveBiliPaiFloatingBottomBarContentPadding(),
            itemCount = itemCount,
        ),
    )
}

internal fun resolveBiliPaiBottomBarDockHeight(
    searchExpanded: Boolean,
    hasUiSkinDecoration: Boolean = false,
    nativeMiuixNavigation: Boolean = false,
): Dp {
    // 联动宿主与内层原生导航共用此行高，避免父级仍按旧胶囊高度约束图文。
    return if (nativeMiuixNavigation && !hasUiSkinDecoration) {
        52.dp
    } else if (hasUiSkinDecoration) {
        // Search width changes must not compress the skin's icon/label stack.
        resolveBottomBarSkinDockHeight()
    } else if (searchExpanded) {
        resolveBiliPaiBottomBarSearchCircleSize()
    } else {
        // Keep the resting dock level with the adjacent search circle. Indicator
        // inset and press bloom are derived proportionally from this compact height.
        resolveBiliPaiBottomBarSearchCircleSize()
    }
}

internal fun resolveBiliPaiBottomBarIndicatorHeight(dockHeight: Dp): Dp {
    // 照搬 HyperIsland 的静止几何：64dp 壳配 56dp 指示器，也就是指示器 = 壳高 × 56/64，
    // 静止时上下各留出 4dp（以 64dp 壳计）比例的垂直边距。
    // 原先的 minOf(dockHeight, 56dp) 会让 56dp 壳的指示器与壳同高，静止 inset 变成 0。
    // 按下 bloom 的绝对高度不受影响：resolveMatchedLiquidIndicatorPressedScale 以新基准换算。
    val scaledHeight = resolveMatchedLiquidIndicatorHeightDp(dockHeight.value)
    return minOf(dockHeight, scaledHeight.coerceAtLeast(1f).dp)
}

internal fun resolveBiliPaiBottomBarSearchHeight(searchExpanded: Boolean): Dp {
    return if (searchExpanded) {
        AppChromeSizeTokens.MinimumTouchTarget
    } else {
        resolveBiliPaiBottomBarSearchCircleSize()
    }
}

internal fun resolveBottomBarRefractionCaptureWidth(
    dockWidth: Dp,
    launchAdjustedSearchGap: Dp,
    searchWidth: Dp,
    searchEnabled: Boolean
): Dp {
    return if (searchEnabled) {
        dockWidth + launchAdjustedSearchGap + searchWidth
    } else {
        dockWidth
    }
}

private const val BottomBarSearchTopThresholdPx = 32f
private const val BottomBarTransientAlphaThreshold = 0.001f

internal fun shouldAutoExpandBottomBarSearchAtThreshold(
    currentItem: BottomNavItem,
    bottomBarSearchEnabled: Boolean,
    autoExpandMode: BottomBarSearchAutoExpandMode,
    isPastTopThreshold: Boolean
): Boolean {
    if (!bottomBarSearchEnabled || currentItem != BottomNavItem.HOME) return false
    return when (autoExpandMode) {
        BottomBarSearchAutoExpandMode.EXPAND_AT_HOME_TOP -> !isPastTopThreshold
        BottomBarSearchAutoExpandMode.EXPAND_WHEN_SCROLLING_DOWN -> isPastTopThreshold
        BottomBarSearchAutoExpandMode.DISABLED -> false
    }
}

internal fun shouldAutoExpandBottomBarSearch(
    currentItem: BottomNavItem,
    bottomBarSearchEnabled: Boolean,
    autoExpandMode: BottomBarSearchAutoExpandMode,
    homeScrollOffsetPx: Float,
    topThresholdPx: Float = 32f
): Boolean {
    return shouldAutoExpandBottomBarSearchAtThreshold(
        currentItem = currentItem,
        bottomBarSearchEnabled = bottomBarSearchEnabled,
        autoExpandMode = autoExpandMode,
        isPastTopThreshold = homeScrollOffsetPx > topThresholdPx
    )
}

internal fun resolveBottomBarSearchEnabledForItem(
    currentItem: BottomNavItem,
    bottomBarSearchEnabled: Boolean
): Boolean {
    return bottomBarSearchEnabled && currentItem == BottomNavItem.HOME
}

internal fun shouldReserveBottomBarSearchLayout(
    bottomBarSearchEnabled: Boolean
): Boolean = bottomBarSearchEnabled

internal fun resolveBottomBarVisibleItemsForSearchMode(
    visibleItems: List<BottomNavItem>,
    bottomBarSearchEnabled: Boolean,
    searchLayoutMode: BottomBarSearchLayoutMode = BottomBarSearchLayoutMode.FULL_DOCK
): List<BottomNavItem> {
    return visibleItems
}

internal enum class BottomBarSearchExpansionOverride {
    FOLLOW_AUTO,
    EXPANDED,
    COLLAPSED
}

internal fun resolveEffectiveBottomBarSearchExpanded(
    currentItem: BottomNavItem,
    bottomBarSearchEnabled: Boolean,
    shouldAutoExpand: Boolean,
    expansionOverride: BottomBarSearchExpansionOverride
): Boolean {
    if (!bottomBarSearchEnabled || currentItem != BottomNavItem.HOME) return false
    return when (expansionOverride) {
        BottomBarSearchExpansionOverride.FOLLOW_AUTO -> shouldAutoExpand
        BottomBarSearchExpansionOverride.EXPANDED -> true
        BottomBarSearchExpansionOverride.COLLAPSED -> false
    }
}

internal fun resolveBottomBarSearchExpansionOverrideOnNavItemClick(
    currentItem: BottomNavItem,
    clickedItem: BottomNavItem,
    bottomBarSearchEnabled: Boolean,
    effectiveSearchExpanded: Boolean
): BottomBarSearchExpansionOverride? {
    // 首页标签只负责重选刷新；搜索展开/收起交给独立搜索槽位，避免两个意图共用一次点击。
    return null
}

internal fun resolveBottomBarSearchExpansionOverrideOnSearchClick(
    currentItem: BottomNavItem,
    bottomBarSearchEnabled: Boolean,
    effectiveSearchExpanded: Boolean,
    searchLayoutMode: BottomBarSearchLayoutMode = BottomBarSearchLayoutMode.FULL_DOCK
): BottomBarSearchExpansionOverride? {
    if (
        !bottomBarSearchEnabled ||
        currentItem != BottomNavItem.HOME ||
        searchLayoutMode != BottomBarSearchLayoutMode.HOME_AND_SEARCH
    ) {
        return null
    }
    return if (effectiveSearchExpanded) {
        BottomBarSearchExpansionOverride.COLLAPSED
    } else {
        BottomBarSearchExpansionOverride.EXPANDED
    }
}

internal fun shouldResetBottomBarSearchExpansionOverride(
    currentItem: BottomNavItem,
    bottomBarSearchEnabled: Boolean,
    shouldAutoExpand: Boolean,
    isPastTopThreshold: Boolean,
    inlineSuggestionActive: Boolean = false
): Boolean {
    // 联想开关开启且用户主动点开内联胶囊时，不能被滚动阈值重置回 FOLLOW_AUTO，
    // 否则下滑后点按会瞬间收起，输入框和联想框都来不及出现。
    if (inlineSuggestionActive) return false
    return !bottomBarSearchEnabled ||
        currentItem != BottomNavItem.HOME ||
        (currentItem == BottomNavItem.HOME && !shouldAutoExpand && isPastTopThreshold)
}

/**
 * 提交搜索后胶囊应收起：列表精简搜索与全局搜索共用该语义。
 * 空关键词走打开搜索页，不在此处收起。
 */
internal fun resolveBottomBarSearchExpansionOverrideAfterSubmit(
    hasKeyword: Boolean
): BottomBarSearchExpansionOverride? {
    return if (hasKeyword) BottomBarSearchExpansionOverride.COLLAPSED else null
}

/**
 * 输入法只服务用户点按意图。滚动联动的自动展开只改几何形态，
 * 不得拉起键盘，否则下滑列表会反复弹出 IME。
 */
internal fun shouldRequestBottomBarSearchIme(
    pendingUserImeRequest: Boolean
): Boolean = pendingUserImeRequest

/**
 * 列表滚动期间若搜索框仍持有焦点，系统可能再次拉起 IME；
 * 滚动开始即清焦点，保证「只有点按才弹输入法」。
 */
internal fun shouldDismissBottomBarSearchImeOnScroll(
    isScrolling: Boolean,
    isSearchExpanded: Boolean
): Boolean = isScrolling && isSearchExpanded

/** 胶囊上沿到联想框下沿的间距。 */
internal val BottomBarSuggestionGap = 12.dp

/**
 * 联想框显示条件：开关开启 + 胶囊展开 + 有输入 + 未被用户关闭。
 * 与联想数据加载解耦，便于开关关闭时完全不弹。
 */
internal fun shouldShowBottomBarSuggestions(
    suggestionEnabled: Boolean,
    expanded: Boolean,
    query: String,
    dismissed: Boolean,
): Boolean = suggestionEnabled && expanded && query.isNotBlank() && !dismissed

/**
 * 联想显示用的“展开”判据只能认胶囊真实输入展开态（effectiveExpanded）。
 *
 * 历史 bug：调用点把 visualSearchExpanded 传给联想门控，而 visualSearchExpanded
 * 还额外要求 searchLayoutMode == HOME_AND_SEARCH；FULL_DOCK（默认模式）下即使
 * 胶囊已展开、正在输入，联想显示判据也恒为 false，真机表现为“能输入但上方
 * 永远不弹联想”。[searchLayoutMode] 保留为显式策略契约，便于单测逐模式覆盖。
 */
@Suppress("UNUSED_PARAMETER")
internal fun resolveBottomBarSuggestionGateExpanded(
    effectiveExpanded: Boolean,
    searchLayoutMode: BottomBarSearchLayoutMode,
): Boolean = effectiveExpanded

/**
 * 同窗菜单按 ANCHOR_END 定位：x = anchor.right - width，y = anchor.top - overlap。
 * 注意 y 是弹窗「上沿」，要让弹窗下沿悬于胶囊上方，必须减去弹窗高度：
 *   anchor.top - overlap + popupHeight = capsule.top - gap
 * 实际内容高度由宿主按 maxHeight 收紧，取 maxHeight 作为上界可保证任何内容量
 * 都不会向下盖住胶囊；内容不足时弹窗下沿离胶囊更远一点。
 */
internal fun resolveBottomBarSuggestionAnchor(
    capsuleLeft: Float,
    capsuleTop: Float,
    capsuleRight: Float,
    gapPx: Float,
    overlapPx: Float,
    popupHeightPx: Float,
): Rect {
    val anchorTop = capsuleTop - gapPx + overlapPx - popupHeightPx
    return Rect(
        left = capsuleLeft,
        top = anchorTop,
        right = capsuleRight,
        bottom = anchorTop,
    )
}

internal fun shouldRenderBottomBarRefractionCapture(
    glassEnabled: Boolean,
    hasBackdrop: Boolean,
    captureProgress: Float,
    isTransitionRunning: Boolean = false,
    isFeedScrollInProgress: Boolean = false,
    isBottomBarInteractionActive: Boolean = false
): Boolean {
    if (!glassEnabled || !hasBackdrop || captureProgress <= BottomBarTransientAlphaThreshold) return false
    if (isTransitionRunning) return isBottomBarInteractionActive
    return shouldRenderBottomBarHeavyInteractiveEffects(
        isTransitionRunning = isTransitionRunning,
        isBottomBarInteractionActive = isBottomBarInteractionActive,
        progress = captureProgress
    )
}

internal fun shouldRenderBottomBarIndicatorBackdrop(
    glassEnabled: Boolean,
    hasContentBackdrop: Boolean,
    indicatorProgress: Float,
    isTransitionRunning: Boolean = false,
    isBottomBarInteractionActive: Boolean = false,
    allowIdleGlassEffect: Boolean = false,
    allowTransitionIndicatorPulse: Boolean = false
): Boolean {
    if (!glassEnabled || !hasContentBackdrop) return false
    if (isTransitionRunning && !allowTransitionIndicatorPulse) return false
    if (allowIdleGlassEffect && indicatorProgress > BottomBarTransientAlphaThreshold) return true
    if (allowTransitionIndicatorPulse && indicatorProgress > BottomBarTransientAlphaThreshold) return true
    return shouldRenderBottomBarHeavyInteractiveEffects(
        isTransitionRunning = isTransitionRunning,
        isBottomBarInteractionActive = isBottomBarInteractionActive,
        progress = indicatorProgress
    )
}

internal fun shouldRenderBottomBarHeavyInteractiveEffects(
    isTransitionRunning: Boolean,
    isBottomBarInteractionActive: Boolean,
    progress: Float
): Boolean {
    if (isTransitionRunning) return false
    return isBottomBarInteractionActive && progress > BottomBarTransientAlphaThreshold
}

internal fun shouldUseBottomBarCombinedIndicatorBackdrop(
    preset: BottomBarLiquidGlassPreset
): Boolean {
    // IOS26_REFINED 在指示器路径上完全等价 BILIPAI_TUNED，仅在壳层材质链上有差异
    return when (preset) {
        BottomBarLiquidGlassPreset.BILIPAI_TUNED,
        BottomBarLiquidGlassPreset.IOS26_REFINED -> true
    }
}

internal fun shouldUseBottomBarIndicatorLens(
    preset: BottomBarLiquidGlassPreset
): Boolean {
    return when (preset) {
        BottomBarLiquidGlassPreset.BILIPAI_TUNED,
        BottomBarLiquidGlassPreset.IOS26_REFINED -> true
    }
}

internal fun shouldComposeBottomBarDockContent(
    dockContentAlpha: Float,
    effectiveSearchExpanded: Boolean
): Boolean {
    return !effectiveSearchExpanded || dockContentAlpha > BottomBarTransientAlphaThreshold
}

internal fun resolveAndroidNativeBottomBarTuning(
    blurEnabled: Boolean,
    darkTheme: Boolean,
): AndroidNativeBottomBarTuning {
    return AndroidNativeBottomBarTuning(
        cornerRadiusDp = 32f,
        shellShadowElevationDp = if (darkTheme) 0.6f else 0.8f,
        shellBlurRadiusDp = if (blurEnabled) 12f else 0f,
        shellSurfaceAlpha = if (blurEnabled) 0.4f else 1f,
        outerHorizontalPaddingDp = 20f,
        innerHorizontalPaddingDp = 4f,
        indicatorHeightDp = 56f,
        indicatorLensRadiusDp = 24f
    )
}

internal fun resolveAndroidNativeBottomBarContainerColor(
    surfaceColor: Color,
    tuning: AndroidNativeBottomBarTuning,
    glassEnabled: Boolean,
    liquidGlassPreset: BottomBarLiquidGlassPreset = BottomBarLiquidGlassPreset.BILIPAI_TUNED,
    liquidGlassTuning: LiquidGlassTuning = resolveLiquidGlassTuning(progress = 0.5f)
): Color {
    return resolveBottomBarGlassMaterialContainerColor(
        surfaceColor = surfaceColor,
        preset = liquidGlassPreset,
        glassEnabled = glassEnabled,
        fallbackAlpha = tuning.shellSurfaceAlpha,
        liquidGlassTuning = liquidGlassTuning
    )
}

internal fun resolveAndroidNativeFloatingBottomBarContainerColor(
    surfaceColor: Color,
    tuning: AndroidNativeBottomBarTuning,
    glassEnabled: Boolean,
    blurEnabled: Boolean,
    blurIntensity: com.android.purebilibili.core.ui.blur.BlurIntensity,
    liquidGlassPreset: BottomBarLiquidGlassPreset = BottomBarLiquidGlassPreset.BILIPAI_TUNED,
    liquidGlassTuning: LiquidGlassTuning = resolveLiquidGlassTuning(progress = 0.5f),
    globalWallpaperVisible: Boolean = false
): Color {
    val resolvedColor = if (glassEnabled) {
        resolveAndroidNativeBottomBarContainerColor(
            surfaceColor = surfaceColor,
            tuning = tuning,
            glassEnabled = true,
            liquidGlassPreset = liquidGlassPreset,
            liquidGlassTuning = liquidGlassTuning
        )
    } else {
        resolveBottomBarSurfaceColor(
            surfaceColor = surfaceColor,
            blurEnabled = blurEnabled,
            blurIntensity = blurIntensity
        )
    }
    if (!globalWallpaperVisible || resolvedColor.alpha == 0f) return resolvedColor
    val protectiveColor = resolveGlobalWallpaperProtectiveColor(
        baseColor = surfaceColor,
        lightAlpha = 0.68f,
        darkAlpha = 0.74f
    )
    return resolvedColor.copy(alpha = maxOf(resolvedColor.alpha, protectiveColor.alpha))
}

internal fun resolveAndroidNativeBottomBarGlassEnabled(
    liquidGlassEnabled: Boolean,
    blurEnabled: Boolean,
    sdkInt: Int = Build.VERSION.SDK_INT
): Boolean = liquidGlassEnabled && shouldAllowHomeChromeLiquidGlass(sdkInt)

internal fun resolveBottomBarIndicatorEffectsEnabled(
    liquidGlassEnabled: Boolean,
    blurEnabled: Boolean
): Boolean = liquidGlassEnabled || blurEnabled

internal fun shouldUseBottomBarCaptureLens(
    liquidGlassEnabled: Boolean
): Boolean = liquidGlassEnabled

internal fun resolveBiliPaiBottomBarShellColor(
    containerColor: Color,
    liquidGlassEnabled: Boolean,
    darkTheme: Boolean,
    liquidGlassTuning: LiquidGlassTuning = resolveLiquidGlassTuning(progress = 0.5f)
): Color {
    return if (liquidGlassEnabled) {
        resolveBiliPaiBottomBarContainerColor(
            darkTheme = darkTheme,
            liquidGlassTuning = liquidGlassTuning,
            surfaceColor = containerColor,
        )
    } else {
        containerColor
    }
}

internal fun shouldBlurBiliPaiBottomBarShell(
    blurEnabled: Boolean
): Boolean = blurEnabled

internal fun shouldUseAndroidNativeFloatingHazeBlur(
    blurEnabled: Boolean,
    glassEnabled: Boolean,
    hasHazeState: Boolean,
    sdkInt: Int = Build.VERSION.SDK_INT
): Boolean = blurEnabled &&
    !glassEnabled &&
    hasHazeState &&
    shouldAllowRenderEffectBackedHazeEffect(sdkInt)

internal fun shouldRenderBottomBarLiquidGlassEffects(
    glassEnabled: Boolean,
    forceLowBlurBudget: Boolean,
): Boolean = glassEnabled && !forceLowBlurBudget

internal fun shouldUsePlainMiuixFloatingBar(
    glassEnabled: Boolean,
    blurEnabled: Boolean,
): Boolean = !glassEnabled && !blurEnabled

internal fun Modifier.biliPaiMiuixFloatingDockSurface(
    shape: androidx.compose.ui.graphics.Shape,
    backdrop: MiuixBackdrop?,
    containerColor: Color,
    blurEnabled: Boolean,
    glassEnabled: Boolean,
    drawShellLens: Boolean = true,
    /** Scales shell lens refraction for short docks; 1f = full strength. */
    shellLensIntensity: Float = 1f,
    blurRadius: Dp,
    hazeState: HazeState?,
    motionTier: MotionTier,
    isTransitionRunning: Boolean,
    forceLowBlurBudget: Boolean,
    liquidGlassPreset: BottomBarLiquidGlassPreset = BottomBarLiquidGlassPreset.BILIPAI_TUNED,
    isScrolling: Boolean = false,
    materialScrollProgress: Float = 0f,
    materialScrollProgressProvider: (() -> Float)? = null,
    materialMotionProgress: Float = 0f,
    interactionState: com.android.purebilibili.core.ui.components.AppElasticPressState? = null,
    materialPressProgress: Float = 0f,
    liquidGlassTuning: LiquidGlassTuning = resolveLiquidGlassTuning(progress = 0.5f)
): Modifier = composed {
    // The global liquid-glass switch owns primary navigation chrome. Runtime jank
    // downgrades may trim secondary effects, but must not silently turn this surface solid.
    val effectiveForceLowBlurBudget = forceLowBlurBudget
    val materialBlur = rememberMaterialBackdropBlur(liquidGlassTuning)
    val isDarkTheme = resolveBottomBarDarkTheme(AppSurfaceTokens.background())
    val renderGlassEffects = shouldRenderBottomBarLiquidGlassEffects(
        glassEnabled = glassEnabled,
        forceLowBlurBudget = effectiveForceLowBlurBudget,
    )
    // 玻璃专属嵌套边界：复用父壳的材质，不改变关闭玻璃后的原生磨砂与几何。
    val parentGlass = com.android.purebilibili.core.ui.blur.LocalAppGlassContainer.current
        .takeIf { renderGlassEffects }
    val samplingBackdrop = if (parentGlass != null) parentGlass.backdrop else backdrop
    val inheritShellOptics = parentGlass != null
    val inheritDeformation = parentGlass?.ownsDeformation == true
    val useHazeBlur = shouldUseAndroidNativeFloatingHazeBlur(
        glassEnabled = renderGlassEffects,
        blurEnabled = blurEnabled,
        hasHazeState = hazeState != null
    )
    val materialSpec = resolveBottomBarGlassMaterialSpec(
        preset = liquidGlassPreset,
        isDarkTheme = isDarkTheme,
        isScrolling = isScrolling,
        scrollProgress = materialScrollProgress,
        glassEnabled = renderGlassEffects,
        motionProgress = materialMotionProgress,
        pressProgress = materialPressProgress,
        liquidGlassTuning = liquidGlassTuning
    )
    val gravityGate = if (renderGlassEffects) {
        com.android.purebilibili.core.ui.rememberDecorativeAnimationGate()
    } else null
    val effectiveShellLensIntensity = if (inheritShellOptics) 0f else shellLensIntensity.coerceIn(0f, 1f)
    val baseHighlight = if (renderGlassEffects) {
        rememberBiliPaiGravityHighlight(
            iosIndicatorSpecular,
            extraDegrees = -45f,
            active = samplingBackdrop != null && effectiveShellLensIntensity > 0f && gravityGate?.active == true,
        )
    } else {
        null
    }
    val hasBackdrop = samplingBackdrop != null && (renderGlassEffects || blurEnabled)
    val hasHazeBlur = !hasBackdrop && useHazeBlur && hazeState != null

    // Keep optical callbacks stable when navigation or unrelated rim animation
    // recomposes chrome. Each callback is keyed only by the inputs it draws.
    val qualityTierState = com.android.purebilibili.core.ui.liquidglass.policy.LocalGlassQualityTier.current
    val shellShape = remember(shape, renderGlassEffects) {
        if (renderGlassEffects) shape.withGlassCorners() else shape
    }
    val backdropShape = remember(shellShape) { { shellShape } }
    val backdropEffects = remember(
        materialBlur, renderGlassEffects, blurEnabled, blurRadius, drawShellLens, inheritShellOptics,
        effectiveShellLensIntensity, materialSpec.vibrancy, materialSpec.blurRadiusDp,
        materialSpec.shellRefractionHeightDp, materialSpec.shellRefractionAmountDp,
        materialSpec.shellChromaticAberration, liquidGlassTuning.saturation, qualityTierState,
    ) {
        val block: top.yukonga.miuix.kmp.blur.BackdropEffectScope.() -> Unit = {
            if (renderGlassEffects) {
                val tier = qualityTierState.value
                if (tier.allowsRealtimeBackdrop) {
                    val allowLens = drawShellLens && tier.allowsRefraction
                    val resolvedShellRefractionAmountDp = if (allowLens) {
                        materialSpec.shellRefractionAmountDp *
                            effectiveShellLensIntensity
                    } else {
                        0f
                    }
                    padding = maxOf(
                        padding,
                        resolveFloatingDockEffectPaddingDp(
                            refractionAmountDp = resolvedShellRefractionAmountDp,
                            pressBloomDp = AppSpacingTokens.Large.value,
                        ).dp.toPx(),
                    )
                    if (materialSpec.vibrancy && !inheritShellOptics) {
                        miuixVibrancy(liquidGlassTuning.saturation)
                    }
                    if (!inheritShellOptics) {
                        val blurScale = when (tier) {
                            com.android.purebilibili.core.ui.liquidglass.policy.GlassQualityTier.T3_FULL -> 1f
                            com.android.purebilibili.core.ui.liquidglass.policy.GlassQualityTier.T2_FAST -> 0.9f
                            com.android.purebilibili.core.ui.liquidglass.policy.GlassQualityTier.T1_LIGHT -> 0.65f
                            com.android.purebilibili.core.ui.liquidglass.policy.GlassQualityTier.T0_SAFE -> 0f
                        }
                        val resolvedBlurRadius =
                            materialSpec.blurRadiusDp?.dp ?: AppSpacingTokens.ExtraSmall
                        materialBlur(resolvedBlurRadius.toPx() * blurScale)
                    }
                    if (
                        allowLens &&
                        effectiveShellLensIntensity > 0f &&
                        materialSpec.shellRefractionHeightDp > 0f &&
                        materialSpec.shellRefractionAmountDp > 0f
                    ) {
                        miuixLens(
                            refractionHeight = (
                                materialSpec.shellRefractionHeightDp *
                                    effectiveShellLensIntensity
                                ).dp.toPx(),
                            refractionAmount = (
                                materialSpec.shellRefractionAmountDp *
                                    effectiveShellLensIntensity
                                ).dp.toPx(),
                            chromaticAberration = if (tier.allowsDispersion) {
                                materialSpec.shellChromaticAberration
                            } else 0f,
                        )
                    }
                }
            } else if (blurEnabled) {
                val resolvedBlurRadius = maxOf(blurRadius, 25.dp)
                val radiusPx = resolvedBlurRadius.toPx()
                miuixBlur(radiusPx, radiusPx)
            }
        }
        block
    }
    val drawBackdropRim = remember(
        baseHighlight, renderGlassEffects, materialSpec.highlightWidthScale, effectiveShellLensIntensity, backdropShape,
    ) {
        val block: DrawScope.() -> Unit = {
            if (renderGlassEffects && baseHighlight != null) {
                drawGlassEdgeStroke(
                    backdropShape(),
                    baseHighlight.value,
                    0.75f * materialSpec.highlightWidthScale * effectiveShellLensIntensity,
                )
            }
        }
        block
    }
    val backdropLayer = remember(interactionState, renderGlassEffects, materialPressProgress, inheritDeformation) {
        val block: (androidx.compose.ui.graphics.GraphicsLayerScope.() -> Unit)? = if (inheritDeformation) null else interactionState?.layerBlock ?: if (renderGlassEffects) {
            {
                val width = size.width.coerceAtLeast(1f)
                val s = lerp(1f, 1f + AppSpacingTokens.Large.toPx() / width, materialPressProgress)
                scaleX = s
                scaleY = s
            }
        } else null
        block
    }
    val backdropSurface = remember(
        renderGlassEffects, containerColor, liquidGlassTuning.contentReadabilityScrimAlpha,
        isDarkTheme, materialSpec.foregroundTint, interactionState,
    ) {
        val block: androidx.compose.ui.graphics.drawscope.DrawScope.() -> Unit = {
            if (renderGlassEffects) {
                drawRect(containerColor)
                if (liquidGlassTuning.contentReadabilityScrimAlpha > 0f) {
                    drawRect(
                        (if (isDarkTheme) Color.Black else Color.White).copy(
                            alpha = liquidGlassTuning.contentReadabilityScrimAlpha
                        )
                    )
                }
                if (materialSpec.foregroundTint.alpha > 0f) {
                    drawRect(materialSpec.foregroundTint)
                }
            } else {
                drawRect(containerColor.copy(alpha = 0.65f))
            }
            interactionState?.drawHighlight(this)
        }
        block
    }

    this
        .then(gravityGate?.modifier ?: Modifier)
        .then(
            if (hasHazeBlur) {
                Modifier.unifiedBlur(
                    hazeState = hazeState,
                    shape = shellShape,
                    surfaceType = BlurSurfaceType.BOTTOM_BAR,
                    motionTier = motionTier,
                    isScrolling = false,
                    isTransitionRunning = isTransitionRunning,
                    forceLowBudget = effectiveForceLowBlurBudget
                )
            } else {
                Modifier
            }
        )
        .run {
            if (hasBackdrop) {
                this
                    .dropShadow(
                        shape = shellShape,
                        shadow = ComposeShadow(
                            radius = AppSpacingTokens.Small + AppSpacingTokens.Micro,
                            color = OpticalContrastPalette.Shadow,
                            alpha = (if (isDarkTheme) 0.2f else 0.1f) *
                                materialSpec.shadowAlphaScale
                        )
                    )
                    .miuixDrawBackdrop(
                        backdrop = samplingBackdrop,
                        shape = backdropShape,
                        effects = backdropEffects,
                        layerBlock = backdropLayer,
                        onDrawSurface = backdropSurface
                    )
                    .drawGlassFrontRim(drawBackdropRim)
                    .run {
                        val innerRimGlow = materialSpec.innerRimGlow
                        if (renderGlassEffects && innerRimGlow != null) {
                            miuixInnerShadow(shape = shellShape) {
                                val resolvedAlpha = if (
                                    materialScrollProgressProvider != null &&
                                    liquidGlassPreset == BottomBarLiquidGlassPreset.IOS26_REFINED
                                ) {
                                    lerp(0.09f, 0.16f, materialScrollProgressProvider().coerceIn(0f, 1f))
                                } else {
                                    innerRimGlow.alpha
                                }
                                MiuixInnerShadow(
                                    radius = innerRimGlow.radiusDp.dp,
                                    color = if (isDarkTheme) {
                                        OpticalContrastPalette.Highlight
                                    } else {
                                        OpticalContrastPalette.Shadow
                                    },
                                    alpha = resolvedAlpha
                                )
                            }
                        } else {
                            this
                        }
                    }
            } else if (hasHazeBlur) {
                this
                    .dropShadow(
                        shape = shellShape,
                        shadow = ComposeShadow(
                            radius = AppSpacingTokens.Small + AppSpacingTokens.Micro,
                            color = OpticalContrastPalette.Shadow,
                            alpha = (if (isDarkTheme) 0.2f else 0.1f) *
                                materialSpec.shadowAlphaScale
                        )
                    )
                    .background(containerColor.copy(alpha = 0.65f), shellShape)
            } else {
                this
                    .dropShadow(
                        shape = shellShape,
                        shadow = ComposeShadow(
                            radius = AppSpacingTokens.Small + AppSpacingTokens.Micro,
                            color = OpticalContrastPalette.Shadow,
                            alpha = if (isDarkTheme) 0.2f else 0.12f
                        )
                    )
                    .background(containerColor.copy(alpha = 1f), shellShape)
            }
        }
        .clip(shellShape)
}

internal fun resolveAndroidNativeIndicatorSpec(
    isMoving: Boolean
): AndroidNativeIndicatorSpec {
    return AndroidNativeIndicatorSpec(
        usesLens = isMoving,
        captureTintedContentLayer = isMoving
    )
}

internal fun resolveAndroidNativeIndicatorColor(
    themeColor: Color,
    darkTheme: Boolean
): Color {
    val softened = androidx.compose.ui.graphics.lerp(
        start = themeColor,
        stop = OpticalContrastPalette.Highlight,
        fraction = if (darkTheme) 0.58f else 0.82f
    )
    return softened.copy(alpha = if (darkTheme) 0.42f else 0.82f)
}

internal fun resolveAndroidNativeExportTintColor(
    themeColor: Color,
    darkTheme: Boolean,
    containerColor: Color = Color.Unspecified,
    glassEnabled: Boolean = false
): Color {
    return themeColor
}

internal data class BottomBarSkinContentColors(
    val selectedColor: Color,
    val unselectedColor: Color,
    val labelScrimColor: Color = Color.Transparent,
    val labelScrimAlpha: Float = 0f
)

internal fun resolveFloatingBottomBarLabelColor(
    contentColor: Color,
    @Suppress("UNUSED_PARAMETER") hasSkinArtwork: Boolean,
): Color = contentColor

internal fun resolveEffectiveSkinBackdropReferenceColor(
    skinTrimTint: Color?,
    sampledTailLuminance: Float?,
): Color? {
    if (sampledTailLuminance != null) {
        val neutralSample = Color(sampledTailLuminance, sampledTailLuminance, sampledTailLuminance, 1f)
        return if (skinTrimTint != null && skinTrimTint != Color.Unspecified) {
            lerpColor(neutralSample, skinTrimTint.copy(alpha = 1f), 0.22f)
        } else {
            neutralSample
        }
    }
    return skinTrimTint?.takeUnless { it == Color.Unspecified }
}

internal fun resolveBottomBarSkinContentColors(
    selectedColor: Color,
    unselectedColor: Color,
    skinTrimTint: Color?
): BottomBarSkinContentColors {
    if (skinTrimTint == null) {
        return BottomBarSkinContentColors(
            selectedColor = selectedColor,
            unselectedColor = unselectedColor,
        )
    }
    val readableSelectedColor = resolveReadableBottomBarSkinForeground(
        preferredColor = selectedColor,
        backgroundColor = skinTrimTint,
    )
    val readableUnselectedColor = resolveReadableBottomBarSkinForeground(
        preferredColor = unselectedColor,
        backgroundColor = skinTrimTint,
    )
    val labelScrimColor = if (readableUnselectedColor.luminance() >= 0.5f) {
        OpticalContrastPalette.Shadow
    } else {
        OpticalContrastPalette.Highlight
    }
    return BottomBarSkinContentColors(
        selectedColor = readableSelectedColor,
        unselectedColor = readableUnselectedColor,
        labelScrimColor = labelScrimColor,
        labelScrimAlpha = 0f,
    )
}

internal fun resolveReadableBottomBarSkinForeground(
    preferredColor: Color,
    backgroundColor: Color,
): Color {
    val opaquePreferred = preferredColor.copy(alpha = 1f)
    if (bottomBarColorContrastRatio(opaquePreferred, backgroundColor) >= 3f) {
        return preferredColor
    }
    return listOf(OpticalContrastPalette.Shadow, OpticalContrastPalette.Highlight)
        .maxBy { candidate -> bottomBarColorContrastRatio(candidate, backgroundColor) }
}

private fun bottomBarColorContrastRatio(foreground: Color, background: Color): Float {
    val lighter = maxOf(foreground.luminance(), background.luminance())
    val darker = minOf(foreground.luminance(), background.luminance())
    return (lighter + 0.05f) / (darker + 0.05f)
}

@Composable
private fun Modifier.bottomBarSkinLabelScrim(
    color: Color,
    alpha: Float
): Modifier {
    if (alpha <= 0f) return this
    return this
        .clip(AppShapes.container(ContainerLevel.Chip))
        .background(color.copy(alpha = alpha.coerceIn(0f, 1f)))
        .padding(horizontal = AppSpacingTokens.ExtraSmall, vertical = AppSpacingTokens.Micro / 2)
}

internal fun resolveAndroidNativeIdleIndicatorSurfaceColor(
    darkTheme: Boolean
): Color {
    return if (darkTheme) {
        OpticalContrastPalette.Highlight.copy(alpha = 0.1f)
    } else {
        OpticalContrastPalette.Shadow.copy(alpha = 0.1f)
    }
}

internal fun resolveBiliPaiBottomBarContainerColor(
    darkTheme: Boolean,
    liquidGlassTuning: LiquidGlassTuning = resolveLiquidGlassTuning(progress = 0.5f),
    surfaceColor: Color? = null,
): Color {
    val surfaceContainer = surfaceColor ?: if (darkTheme) {
        HomeVisualPalette.BiliPaiDarkSurface
    } else {
        OpticalContrastPalette.Highlight
    }
    return surfaceContainer.copy(alpha = liquidGlassTuning.surfaceAlpha)
}

internal fun resolveBottomBarDarkTheme(backgroundColor: Color): Boolean {
    return backgroundColor.luminance() < 0.5f
}

internal fun resolveBottomBarIdleIndicatorSurfaceColor(
    preset: BottomBarLiquidGlassPreset,
    darkTheme: Boolean
): Color {
    return resolveAndroidNativeIdleIndicatorSurfaceColor(darkTheme)
}

internal fun resolveAndroidNativePanelOffsetFraction(
    position: Float,
    velocity: Float
): Float {
    val fractionalOffset = position - position.roundToInt().toFloat()
    if (abs(fractionalOffset) > 0.001f) {
        return fractionalOffset.coerceIn(-1f, 1f)
    }
    return (velocity / 2200f).coerceIn(-0.18f, 0.18f)
}

internal fun Md3BottomBarDisplayMode.toAppPlatformNavigationDisplayMode(): AppPlatformNavigationBarDisplayMode {
    return when (this) {
        Md3BottomBarDisplayMode.IconAndText -> AppPlatformNavigationBarDisplayMode.ICON_AND_TEXT
        Md3BottomBarDisplayMode.IconOnly -> AppPlatformNavigationBarDisplayMode.ICON_ONLY
        Md3BottomBarDisplayMode.TextOnly -> AppPlatformNavigationBarDisplayMode.ICON_WITH_SELECTED_LABEL
    }
}

/** Official [MiuixNavigationBarItem] cannot host skin bitmaps or label scrims. */
internal fun shouldUseMiuixOfficialNavigationBarItem(
    skinIconPath: String?,
    labelScrimAlpha: Float
): Boolean = skinIconPath == null && labelScrimAlpha <= 0f

internal fun resolveMiuixDockedBottomBarItemColor(
    selected: Boolean,
    selectedColor: Color,
    unselectedColor: Color
): Color = if (selected) selectedColor else unselectedColor

internal fun resolveBottomBarFloatingHeightDp(
    labelMode: Int,
    isTablet: Boolean
): Float {
    return when (labelMode) {
        0 -> if (isTablet) 72f else 66f
        2 -> if (isTablet) 54f else 52f
        else -> if (isTablet) 64f else 58f
    }
}

internal fun normalizeBottomBarLabelMode(requestedLabelMode: Int): Int = when (requestedLabelMode) {
    0, 1, 2 -> requestedLabelMode
    else -> 0
}

internal fun shouldShowBottomBarIcon(labelMode: Int): Boolean {
    return when (normalizeBottomBarLabelMode(labelMode)) {
        2 -> false
        else -> true
    }
}

/** 红点模式的哨兵值：调用方把真实计数映射成它，格式化层提供实心圆点标记。 */
internal const val BOTTOM_BAR_DYNAMIC_BADGE_DOT = -1

internal fun shouldShowBottomBarDynamicReminderBadge(
    item: BottomNavItem?,
    unreadCount: Int
): Boolean = item == BottomNavItem.DYNAMIC && unreadCount != 0

internal fun formatBottomBarDynamicReminderBadge(unreadCount: Int): String? {
    return when {
        unreadCount == BOTTOM_BAR_DYNAMIC_BADGE_DOT -> "•"
        unreadCount <= 0 -> null
        unreadCount > 99 -> "99+"
        else -> unreadCount.toString()
    }
}

internal fun shouldShowBottomBarText(labelMode: Int): Boolean {
    return when (normalizeBottomBarLabelMode(labelMode)) {
        1 -> false
        else -> true
    }
}

internal fun resolveBottomBarBottomPaddingDp(
    isFloating: Boolean,
    isTablet: Boolean
): Float {
    if (!isFloating) return 0f
    return if (isTablet) 18f else 12f
}

internal data class BottomBarIndicatorPolicy(
    val widthMultiplier: Float,
    val minWidthDp: Float,
    val maxWidthDp: Float,
    val maxWidthToItemRatio: Float,
    val clampToBounds: Boolean,
    val edgeInsetDp: Float
)

internal data class BottomBarIndicatorVisualPolicy(
    val isInMotion: Boolean,
    val shouldRefract: Boolean,
    val useNeutralTint: Boolean
)

internal const val BOTTOM_BAR_REFRACTION_IDLE_HOLD_MS = 96L
internal const val BOTTOM_BAR_INDICATOR_DRAG_SCALE_TARGET =
    com.android.purebilibili.core.ui.BottomBarReferencePressedScale

internal fun resolveBottomBarCaptureSafeInsetDp(
    indicatorWidthDp: Float,
    refractionHeightDp: Float,
    refractionAmountDp: Float,
    panelOffsetDp: Float,
    dragScaleTarget: Float = BOTTOM_BAR_INDICATOR_DRAG_SCALE_TARGET
): Float {
    val scaleOverflowDp = (
        indicatorWidthDp.coerceAtLeast(0f) *
            (dragScaleTarget.coerceAtLeast(1f) - 1f) /
            2f
        )
    return scaleOverflowDp +
        maxOf(refractionHeightDp, refractionAmountDp).coerceAtLeast(0f) +
        kotlin.math.abs(panelOffsetDp)
}
internal fun resolveBottomBarIndicatorVisualPolicyWithHold(
    basePolicy: BottomBarIndicatorVisualPolicy,
    keepRefractionLayerAlive: Boolean
): BottomBarIndicatorVisualPolicy {
    return if (basePolicy.shouldRefract || !keepRefractionLayerAlive) {
        basePolicy
    } else {
        basePolicy.copy(shouldRefract = true)
    }
}

internal data class BottomBarRefractionLayerPolicy(
    val captureTintedContentLayer: Boolean,
    val useCombinedBackdrop: Boolean
)

internal data class BottomBarRefractionMotionProfile(
    val progress: Float,
    val exportPanelOffsetFraction: Float,
    val indicatorPanelOffsetFraction: Float,
    val visiblePanelOffsetFraction: Float,
    val visibleSelectionEmphasis: Float,
    val exportSelectionEmphasis: Float,
    val exportCaptureWidthScale: Float
)

internal data class BottomBarPresetPanelOffsets(
    val visiblePanelOffsetPx: Float,
    val exportPanelOffsetPx: Float,
    val indicatorPanelOffsetPx: Float
)

internal data class BottomBarBackdropPresetLensSpec(
    val refractionHeightDp: Float,
    val refractionAmountDp: Float
)

internal data class BottomBarBackdropPresetProgress(
    val shellProgress: Float,
    val captureProgress: Float,
    val indicatorProgress: Float
)

internal data class BottomBarSearchLaunchMorphSpec(
    val expandDurationMillis: Int,
    val postHandoffResetDelayMillis: Long
)

internal fun resolveBottomBarSearchLaunchMorphSpec(): BottomBarSearchLaunchMorphSpec {
    return BottomBarSearchLaunchMorphSpec(
        expandDurationMillis = 190,
        postHandoffResetDelayMillis = 40L
    )
}

internal data class BottomBarItemMotionVisual(
    val coverage: Float,
    val scale: Float,
) {
    val themeWeight: Float get() = coverage
    val useSelectedIcon: Boolean get() = coverage >= 0.5f
    val selectedIconAlpha: Float get() = coverage
}

internal data class BottomBarClickPulseMotion(
    val scaleX: androidx.compose.runtime.State<Float>,
    val visibilityModifier: Modifier,
)

internal data class BottomBarIndicatorLayerTransform(
    val scaleX: Float,
    val scaleY: Float
)

internal fun resolveBottomBarLiquidGlassLensProgress(
    motionProgress: Float,
    idleProgress: Float = 0f
): Float {
    return lerp(
        idleProgress.coerceIn(0f, 1f),
        1f,
        motionProgress.coerceIn(0f, 1f)
    )
}

internal fun resolveBottomBarLiquidGlassHighlightAlpha(
    motionProgress: Float
): Float {
    return resolveBottomBarLiquidGlassLensProgress(
        motionProgress = motionProgress,
        idleProgress = 0.22f
    )
}

internal fun resolveBottomBarIndicatorGlowAlpha(
    glassEnabled: Boolean,
    pressProgress: Float,
    motionProgress: Float = 0f
): Float {
    if (!glassEnabled) return 0f
    return maxOf(pressProgress, motionProgress).coerceIn(0f, 1f)
}

internal fun resolveBottomBarBackdropPresetCaptureLens(
    progress: Float
): BottomBarBackdropPresetLensSpec {
    val clamped = progress.coerceIn(0f, 1f)
    return BottomBarBackdropPresetLensSpec(
        refractionHeightDp = 24f * clamped,
        refractionAmountDp = 24f * clamped
    )
}

internal fun resolveBottomBarBackdropPresetIndicatorLens(
    progress: Float
): BottomBarBackdropPresetLensSpec {
    val clamped = progress.coerceIn(0f, 1f)
    return BottomBarBackdropPresetLensSpec(
        refractionHeightDp = 10f * clamped,
        refractionAmountDp = 14f * clamped
    )
}

internal fun resolveBottomBarBackdropPresetProgress(
    motionProgress: Float,
    verticalProgress: Float,
    pressProgress: Float
): BottomBarBackdropPresetProgress {
    val clampedMotion = motionProgress.coerceIn(0f, 1f)
    val clampedPress = pressProgress.coerceIn(0f, 1f)
    return BottomBarBackdropPresetProgress(
        shellProgress = clampedPress,
        captureProgress = maxOf(clampedMotion, clampedPress * 0.72f),
        indicatorProgress = maxOf(clampedMotion, clampedPress)
    )
}

internal fun resolveBottomBarEffectiveBackdropPresetProgress(
    preset: BottomBarLiquidGlassPreset,
    motionProgress: Float,
    pressProgress: Float
): BottomBarBackdropPresetProgress {
    val base = resolveBottomBarBackdropPresetProgress(
        motionProgress = motionProgress,
        verticalProgress = 0f,
        pressProgress = pressProgress
    )
    return when (preset) {
        BottomBarLiquidGlassPreset.BILIPAI_TUNED,
        BottomBarLiquidGlassPreset.IOS26_REFINED -> base
    }
}

@Suppress("UNUSED_PARAMETER")
internal fun resolveBottomBarIndicatorLayerTransform(
    motionProgress: Float,
    velocityItemsPerSecond: Float,
    isDragging: Boolean = true,
    dragScaleProgress: Float = if (isDragging) 1f else 0f,
    dragScaleTransform: BottomBarIndicatorLayerTransform? = null,
    dragScaleTarget: Float = BOTTOM_BAR_INDICATOR_DRAG_SCALE_TARGET,
    motionSpec: com.android.purebilibili.core.ui.motion.BottomBarMotionSpec = resolveBottomBarMotionSpec()
): BottomBarIndicatorLayerTransform {
    val clampedProgress = motionProgress.coerceIn(0f, 1f)
    val clampedDragScaleProgress = dragScaleProgress.coerceIn(0f, 1f)
    val baseScale = lerp(
        start = 1f,
        stop = dragScaleTarget.coerceAtLeast(1f),
        fraction = clampedDragScaleProgress
    )
    val baseScaleX = dragScaleTransform?.scaleX ?: baseScale
    val baseScaleY = dragScaleTransform?.scaleY ?: baseScale
    val velocity = if (isDragging || clampedDragScaleProgress > 0f) velocityItemsPerSecond else 0f
    return BottomBarIndicatorLayerTransform(
        scaleX = com.android.purebilibili.core.ui.animation.LiquidIndicatorMotion.scaleX(baseScaleX, velocity),
        scaleY = com.android.purebilibili.core.ui.animation.LiquidIndicatorMotion.scaleY(baseScaleY, velocity),
    )
}

/**
 * 指示器按下放大的进度。
 *
 * 照搬 HyperIsland LiquidGlassNavigationBar 的
 * `scaleXAnimation.animateTo(78f / 56f, spring(0.6f, 250f, 0.001f))`：
 * 进入与退出共用同一条 spring(0.6f, 250f)，不再使用 BiliPai 早先的
 * tween(90ms 进入 / 220ms 退出)。
 */
@Composable
internal fun rememberBottomBarIndicatorDragScaleProgress(
    isDragging: Boolean
): androidx.compose.runtime.State<Float> {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(isDragging) {
        progress.animateTo(
            targetValue = if (isDragging) 1f else 0f,
            animationSpec = spring(
                dampingRatio = 0.6f,
                stiffness = 250f,
                visibilityThreshold = 0.001f
            )
        )
    }
    return progress.asState()
}

/**
 * 指示器按下/拖拽放大的 X/Y 形变。
 *
 * 照搬 HyperIsland LiquidGlassNavigationBar 的两条独立 Animatable：
 * `scaleXAnimation.animateTo(78f / 56f, spring(0.6f, 250f, 0.001f))` 与
 * `scaleYAnimation.animateTo(78f / 56f, spring(0.7f, 250f, 0.001f))` ——
 * BiliPai 不再把两条弹簧压成单条 progress。
 */
@Composable
internal fun rememberBottomBarIndicatorLayerScaleTransform(
    active: Boolean,
    target: Float = BOTTOM_BAR_INDICATOR_DRAG_SCALE_TARGET
): androidx.compose.runtime.State<BottomBarIndicatorLayerTransform> {
    val scaleX = remember { Animatable(1f) }
    val scaleY = remember { Animatable(1f) }
    LaunchedEffect(active, target) {
        val resolvedTarget = if (active) target.coerceAtLeast(1f) else 1f
        launch { scaleX.animateTo(resolvedTarget, com.android.purebilibili.core.ui.animation.LiquidIndicatorMotion.scaleXSpec()) }
        launch { scaleY.animateTo(resolvedTarget, com.android.purebilibili.core.ui.animation.LiquidIndicatorMotion.scaleYSpec()) }
    }
    return remember(scaleX, scaleY) {
        derivedStateOf { BottomBarIndicatorLayerTransform(scaleX = scaleX.value, scaleY = scaleY.value) }
    }
}

internal fun resolveBottomBarVisualIndicatorPosition(
    rawPosition: Float,
    itemCount: Int
): Float {
    if (itemCount <= 1) return 0f
    return rawPosition.coerceIn(0f, (itemCount - 1).toFloat())
}

internal fun resolveBottomBarEdgeStrain(
    rawPosition: Float,
    itemCount: Int
): Float {
    if (itemCount <= 1) return 0f
    val visualPosition = resolveBottomBarVisualIndicatorPosition(
        rawPosition = rawPosition,
        itemCount = itemCount
    )
    return (rawPosition - visualPosition).coerceIn(-1f, 1f)
}

internal fun resolveBottomBarEdgeCompressionScaleX(
    edgeStrain: Float,
    maxCompression: Float = 0.035f
): Float {
    val progress = abs(edgeStrain).coerceIn(0f, 1f)
    return 1f - maxCompression * EaseOut.transform(progress)
}

/** 点击只注入初始速度；压缩、回弹与停止全部交给官方弹簧。 */
@Composable
internal fun rememberBottomBarClickPulseTransform(
    pulseKey: Int,
    enabled: Boolean = true,
): BottomBarClickPulseMotion {
    val scaleX = remember { Animatable(1f, visibilityThreshold = 0.0001f) }
    val gate = rememberDecorativeAnimationGate()
    val currentPulseKey by rememberUpdatedState(pulseKey)
    val currentEnabled by rememberUpdatedState(enabled)
    LaunchedEffect(scaleX, gate) {
        var consumedKey = currentPulseKey
        snapshotFlow { Triple(currentPulseKey, gate.active, currentEnabled) }.collectLatest { (key, active, allowed) ->
            val newPulse = key != consumedKey
            consumedKey = key
            if (!active || !allowed || key <= 0) {
                scaleX.snapTo(1f)
            } else if (newPulse) {
                // 快速再次点击从当前尺寸接续，不先跳回起点。
                scaleX.animateTo(
                    targetValue = 1f,
                    animationSpec = bottomBarClickPulseMotionSpec(),
                    initialVelocity = -2.8f,
                )
            }
        }
    }
    return BottomBarClickPulseMotion(scaleX.asState(), gate.modifier)
}

@Composable
private fun rememberBottomBarTapSwitchPressProgress(
    pulseKey: Int
): Float {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(pulseKey) {
        if (pulseKey <= 0) return@LaunchedEffect
        progress.snapTo(1f)
        progress.animateTo(
            targetValue = 0f,
            animationSpec = bottomBarTapReleaseMotionSpec()
        )
    }
    return progress.value
}

@Suppress("UNUSED_PARAMETER")
internal fun resolveBottomBarItemCoverage(
    itemIndex: Int,
    indicatorPosition: Float,
    currentSelectedIndex: Int,
    motionProgress: Float
): Float {
    return (1f - abs(itemIndex.toFloat() - indicatorPosition)).coerceIn(0f, 1f)
}

internal fun resolveBottomBarItemMotionScale(
    coverage: Float,
    motionProgress: Float,
    maxScale: Float = 1.2f
): Float {
    val progress = motionProgress.coerceIn(0f, 1f)
    if (progress <= 0f) return 1f
    return lerp(1f, maxScale, coverage.coerceIn(0f, 1f) * progress)
}

internal fun resolveBottomBarSampledItemMotionScale(
    coverage: Float,
    motionProgress: Float,
    pressProgress: Float,
    maxScale: Float = 1.2f
): Float {
    val coverageScale = resolveBottomBarItemMotionScale(
        coverage = coverage,
        motionProgress = motionProgress,
        maxScale = maxScale
    )
    val pressScale = resolveBottomBarItemMotionScale(
        coverage = 1f,
        motionProgress = pressProgress,
        maxScale = maxScale
    )
    return maxOf(coverageScale, pressScale)
}

internal fun resolveBottomBarItemMotionVisual(
    itemIndex: Int,
    indicatorPosition: Float,
    currentSelectedIndex: Int,
    motionProgress: Float,
    selectionEmphasis: Float,
    maxScale: Float = 1.2f
): BottomBarItemMotionVisual {
    val coverage = resolveBottomBarItemCoverage(
        itemIndex = itemIndex,
        indicatorPosition = indicatorPosition,
        currentSelectedIndex = currentSelectedIndex,
        motionProgress = motionProgress
    )
    return BottomBarItemMotionVisual(
        coverage = coverage,
        scale = resolveBottomBarItemMotionScale(
            coverage = coverage,
            motionProgress = motionProgress,
            maxScale = maxScale
        )
    )
}

internal fun resolveBottomBarIndicatorVisualPolicy(
    position: Float,
    isDragging: Boolean,
    velocity: Float,
    useNeutralIndicatorTint: Boolean,
    motionSpec: com.android.purebilibili.core.ui.motion.BottomBarMotionSpec = resolveBottomBarMotionSpec()
): BottomBarIndicatorVisualPolicy {
    val isFractional = abs(position - position.roundToInt().toFloat()) > 0.001f
    val isInMotion = isDragging ||
        isFractional ||
        abs(velocity) > motionSpec.refraction.movingVelocityThresholdPxPerSecond
    return BottomBarIndicatorVisualPolicy(
        isInMotion = isInMotion,
        shouldRefract = isInMotion,
        useNeutralTint = isInMotion && useNeutralIndicatorTint
    )
}

internal fun resolveBottomBarRefractionLayerPolicy(
    isFloating: Boolean,
    isLiquidGlassEnabled: Boolean,
    indicatorVisualPolicy: BottomBarIndicatorVisualPolicy
): BottomBarRefractionLayerPolicy {
    val captureTintedContentLayer =
        isFloating && isLiquidGlassEnabled && indicatorVisualPolicy.shouldRefract
    return BottomBarRefractionLayerPolicy(
        captureTintedContentLayer = captureTintedContentLayer,
        useCombinedBackdrop = captureTintedContentLayer
    )
}

internal fun resolveBottomBarRefractionMotionProfile(
    position: Float,
    velocity: Float,
    isDragging: Boolean,
    motionSpec: com.android.purebilibili.core.ui.motion.BottomBarMotionSpec = resolveBottomBarMotionSpec()
): BottomBarRefractionMotionProfile {
    val signedFractionalOffset = position - position.roundToInt().toFloat()
    val fractionalProgress = (abs(signedFractionalOffset) * 2f).coerceIn(0f, 1f)
    val speedProgress = (abs(velocity) / motionSpec.refraction.speedProgressDivisorPxPerSecond)
        .coerceIn(0f, 1f)
    val baseProgress = fractionalProgress.coerceAtLeast(speedProgress)
    val rawProgress = when {
        isDragging -> baseProgress.coerceAtLeast(motionSpec.refraction.dragProgressFloor)
        baseProgress > motionSpec.refraction.motionDeadzone -> baseProgress
        else -> 0f
    }
    if (rawProgress <= 0f) {
        return BottomBarRefractionMotionProfile(
            progress = 0f,
            exportPanelOffsetFraction = 0f,
            indicatorPanelOffsetFraction = 0f,
            visiblePanelOffsetFraction = 0f,
            visibleSelectionEmphasis = 1f,
            exportSelectionEmphasis = 1f,
            exportCaptureWidthScale = 1f
        )
    }

    val progress = (rawProgress * rawProgress * (3f - 2f * rawProgress)).coerceIn(0f, 1f)
    val direction = when {
        abs(velocity) > 24f -> sign(velocity)
        abs(signedFractionalOffset) > 0.001f -> sign(signedFractionalOffset)
        else -> 0f
    }
    val panelOffsetFraction = direction * EaseOut.transform(progress)

    return BottomBarRefractionMotionProfile(
        progress = progress,
        exportPanelOffsetFraction = panelOffsetFraction * 0.5f,
        indicatorPanelOffsetFraction = panelOffsetFraction,
        visiblePanelOffsetFraction = panelOffsetFraction * 0.25f,
        visibleSelectionEmphasis = lerp(1f, 0.28f, progress),
        exportSelectionEmphasis = lerp(1f, 0.52f, progress),
        exportCaptureWidthScale = lerp(1f, 1.16f, progress)
    )
}

internal fun resolveBottomBarEffectiveRefractionMotionProfile(
    preset: BottomBarLiquidGlassPreset,
    profile: BottomBarRefractionMotionProfile
): BottomBarRefractionMotionProfile {
    return when (preset) {
        BottomBarLiquidGlassPreset.BILIPAI_TUNED,
        BottomBarLiquidGlassPreset.IOS26_REFINED -> profile
    }
}

internal fun resolveBottomBarPresetPanelOffsets(
    preset: BottomBarLiquidGlassPreset,
    rawPanelOffsetPx: Float
): BottomBarPresetPanelOffsets {
    return when (preset) {
        BottomBarLiquidGlassPreset.BILIPAI_TUNED,
        BottomBarLiquidGlassPreset.IOS26_REFINED -> BottomBarPresetPanelOffsets(
            visiblePanelOffsetPx = rawPanelOffsetPx,
            exportPanelOffsetPx = rawPanelOffsetPx,
            indicatorPanelOffsetPx = rawPanelOffsetPx
        )
    }
}

internal fun resolveBottomBarMovingIndicatorSurfaceColor(isDarkTheme: Boolean): Color {
    return if (isDarkTheme) {
        iOSSystemGray6
    } else {
        OpticalContrastPalette.Highlight
    }
}

internal fun resolveIosFloatingBottomIndicatorColor(
    themeColor: Color = Color.Unspecified,
    isDarkTheme: Boolean,
    visualPolicy: BottomBarIndicatorVisualPolicy,
    liquidGlassTuning: LiquidGlassTuning
): Color {
    val baseColor = resolveBottomBarMovingIndicatorSurfaceColor(isDarkTheme = isDarkTheme)
    return baseColor.copy(alpha = liquidGlassTuning.indicatorTintAlpha)
}

internal fun resolveIosFloatingBottomIndicatorTintAlpha(
    visualPolicy: BottomBarIndicatorVisualPolicy,
    isDarkTheme: Boolean,
    liquidGlassProgress: Float,
    configuredAlpha: Float
): Float {
    val baseAlpha = resolveBottomBarIndicatorTintAlpha(
        shouldRefract = visualPolicy.shouldRefract,
        liquidGlassProgress = liquidGlassProgress,
        configuredAlpha = configuredAlpha
    )
    if (!visualPolicy.shouldRefract) return baseAlpha
    val movingAlphaFloor = if (isDarkTheme) 0.38f else 0.40f
    return baseAlpha.coerceAtLeast(movingAlphaFloor)
}

internal fun resolveBottomBarIndicatorTintAlpha(
    shouldRefract: Boolean,
    liquidGlassProgress: Float,
    configuredAlpha: Float
): Float {
    if (shouldRefract) return configuredAlpha
    val minAlpha = lerp(
        start = 0.38f,
        stop = 0.56f,
        fraction = liquidGlassProgress.coerceIn(0f, 1f)
    )
    return configuredAlpha.coerceAtLeast(minAlpha)
}

internal fun resolveBottomBarIndicatorTintAlpha(
    shouldRefract: Boolean,
    liquidGlassMode: LiquidGlassMode,
    configuredAlpha: Float
): Float {
    return resolveBottomBarIndicatorTintAlpha(
        shouldRefract = shouldRefract,
        liquidGlassProgress = when (liquidGlassMode) {
            LiquidGlassMode.CLEAR -> 0f
            LiquidGlassMode.BALANCED -> 0.5f
            LiquidGlassMode.FROSTED -> 1f
        },
        configuredAlpha = configuredAlpha
    )
}

internal fun resolveBottomBarIndicatorPolicy(itemCount: Int): BottomBarIndicatorPolicy {
    val topTuning = resolveTopTabVisualTuning()
    return if (itemCount >= 5) {
        BottomBarIndicatorPolicy(
            widthMultiplier = topTuning.floatingIndicatorWidthMultiplier + 0.02f,
            minWidthDp = topTuning.floatingIndicatorMinWidthDp + 2f,
            maxWidthDp = topTuning.floatingIndicatorMaxWidthDp + 2f,
            maxWidthToItemRatio = topTuning.floatingIndicatorMaxWidthToItemRatio + 0.02f,
            clampToBounds = true,
            edgeInsetDp = 2f
        )
    } else {
        BottomBarIndicatorPolicy(
            widthMultiplier = topTuning.floatingIndicatorWidthMultiplier + 0.04f,
            minWidthDp = topTuning.floatingIndicatorMinWidthDp + 4f,
            maxWidthDp = topTuning.floatingIndicatorMaxWidthDp + 4f,
            maxWidthToItemRatio = topTuning.floatingIndicatorMaxWidthToItemRatio + 0.04f,
            clampToBounds = true,
            edgeInsetDp = 2f
        )
    }
}

internal fun resolveBottomIndicatorHeightDp(
    labelMode: Int,
    isTablet: Boolean,
    itemCount: Int
): Float {
    return when {
        labelMode == 0 && isTablet && itemCount >= 5 -> 56f
        labelMode == 0 && isTablet -> 60f
        labelMode == 0 && itemCount >= 5 -> 50f
        labelMode == 0 -> 58f
        else -> 54f
    }
}

internal fun resolveBottomBarLayoutPolicy(
    containerWidth: Dp,
    itemCount: Int,
    isTablet: Boolean,
    labelMode: Int,
    isFloating: Boolean
): BottomBarLayoutPolicy {
    if (!isFloating) {
        return BottomBarLayoutPolicy(
            horizontalPadding = AppSpacingTokens.None,
            rowPadding = AppSpacingTokens.Large + AppSpacingTokens.ExtraSmall,
            maxBarWidth = containerWidth
        )
    }

    val safeItemCount = itemCount.coerceAtLeast(1)
    val rowPadding = when {
        isTablet && safeItemCount >= 6 -> AppSpacingTokens.Large
        isTablet -> AppSpacingTokens.Large + AppSpacingTokens.Micro
        safeItemCount >= 5 -> AppSpacingTokens.Medium
        else -> AppSpacingTokens.Large
    }
    val normalizedLabelMode = when (labelMode) {
        0, 1, 2 -> labelMode
        else -> 0
    }
    val minItemWidth = when (normalizedLabelMode) {
        0 -> if (isTablet) AppSpacingTokens.TripleExtraLarge + AppSpacingTokens.Medium + AppSpacingTokens.Micro else AppSpacingTokens.TripleExtraLarge + AppSpacingTokens.ExtraSmall
        2 -> if (isTablet) AppSpacingTokens.TripleExtraLarge + AppSpacingTokens.Medium else AppSpacingTokens.TripleExtraLarge + AppSpacingTokens.ExtraSmall
        else -> if (isTablet) AppSpacingTokens.TripleExtraLarge + AppSpacingTokens.Small + AppSpacingTokens.Micro else AppSpacingTokens.TripleExtraLarge + AppSpacingTokens.Micro
    }
    val preferredItemWidth = when (normalizedLabelMode) {
        0 -> if (isTablet) AppSpacingTokens.TripleExtraLarge + AppSpacingTokens.DoubleExtraLarge + AppSpacingTokens.ExtraSmall else AppSpacingTokens.TripleExtraLarge + AppSpacingTokens.DoubleExtraLarge
        2 -> if (isTablet) AppSpacingTokens.TripleExtraLarge + AppSpacingTokens.DoubleExtraLarge else AppSpacingTokens.TripleExtraLarge + AppSpacingTokens.ExtraLarge + AppSpacingTokens.Micro
        else -> if (isTablet) AppSpacingTokens.TripleExtraLarge + AppSpacingTokens.ExtraLarge + AppSpacingTokens.ExtraSmall else AppSpacingTokens.TripleExtraLarge + AppSpacingTokens.ExtraLarge
    }
    val minBarWidth = (rowPadding * 2) + (minItemWidth * safeItemCount)
    val preferredBarWidth = (rowPadding * 2) + (preferredItemWidth * safeItemCount)

    val phoneRatio = when {
        safeItemCount >= 6 -> 0.84f
        safeItemCount == 5 -> 0.88f
        safeItemCount == 4 -> 0.92f
        else -> 0.93f
    }
    val widthRatio = if (isTablet) 0.86f else phoneRatio
    val visualCap = containerWidth * widthRatio
    val hardCap = if (isTablet) AppSpacingTokens.TripleExtraLarge * 13 + AppSpacingTokens.Large else AppSpacingTokens.TripleExtraLarge * 9
    val minEdgePadding = if (isTablet) AppSpacingTokens.Large else AppSpacingTokens.Small + AppSpacingTokens.Micro
    val containerCap = (containerWidth - (minEdgePadding * 2)).coerceAtLeast(AppSpacingTokens.None)
    val maxAllowed = minOf(hardCap, visualCap, containerCap)

    val resolvedBarWidth = maxOf(
        minBarWidth,
        minOf(preferredBarWidth, maxAllowed)
    ).coerceAtMost(containerWidth)

    val horizontalPadding = ((containerWidth - resolvedBarWidth) / 2).coerceAtLeast(AppSpacingTokens.None)
    return BottomBarLayoutPolicy(
        horizontalPadding = horizontalPadding,
        rowPadding = rowPadding,
        maxBarWidth = resolvedBarWidth
    )
}

/**
 *  iOS 风格磨砂玻璃底部导航栏
 *
 * 特性：
 * - 实时磨砂玻璃效果 (使用 Haze 库)
 * - 悬浮圆角设计
 * - 自动适配深色/浅色模式
 * -  点击触觉反馈
 */
@Composable
fun FrostedBottomBar(
    currentItem: BottomNavItem = BottomNavItem.HOME,
    onItemClick: (BottomNavItem) -> Unit,
    modifier: Modifier = Modifier,
    nowPlayingContent: LinkedDockNowPlayingSlot? = null,
    hazeState: HazeState? = null,
    isFloating: Boolean = true,
    labelMode: Int = 1,
    homeSettings: com.android.purebilibili.core.store.HomeSettings = com.android.purebilibili.core.store.HomeSettings(),
    onHomeDoubleTap: () -> Unit = {},
    onDynamicDoubleTap: () -> Unit = {},
    onSearchClick: () -> Unit = {},
    onSearchKeywordSubmit: (String) -> Unit = {},
    bottomBarSearchSuggestionEnabled: Boolean = false,
    searchLaunchKey: Int = 0,
    onSearchLaunchTransitionFinished: (Int) -> Unit = {},
    visibleItems: List<BottomNavItem> = listOf(
        BottomNavItem.HOME,
        BottomNavItem.DYNAMIC,
        BottomNavItem.HISTORY,
        BottomNavItem.LISTEN_VIDEO,
        BottomNavItem.PROFILE
    ),
    itemColorIndices: Map<String, Int> = emptyMap(),
    itemLabels: Map<String, String> = emptyMap(),
    dynamicUnreadCount: Int = 0,
    onToggleSidebar: (() -> Unit)? = null,
    miuixBackdrop: MiuixBackdrop? = null,
    motionTier: MotionTier = MotionTier.Normal,
    isTransitionRunning: Boolean = false,
    forceLowBlurBudget: Boolean = false,
    isFeedScrollInProgress: Boolean = false,
    collapseLinkedDock: Boolean = false,
    indicatorPositionProvider: (() -> Float)? = null,
    isPagerScrollInProgressProvider: () -> Boolean = { false },
    isPagerDraggingProvider: (() -> Boolean)? = null,
    pagerTargetPositionProvider: (() -> Float)? = null,
    isPagerNavigatingProvider: (() -> Boolean)? = null,
    uiSkinDecoration: BottomBarUiSkinDecoration? = null,
    linkedDockPhase: LinkedDockPhase? = null,
    onLinkedDockPhaseChange: ((LinkedDockPhase) -> Unit)? = null,
    isTopLevelDestination: Boolean = true,
    isSearchSelected: Boolean = false,
    animateNowPlayingPresence: Boolean = true,
    phoneDockPlacement: com.android.purebilibili.core.store.navigation.PhoneDockPlacement =
        com.android.purebilibili.core.store.navigation.PhoneDockPlacement.Horizontal,
    dockInteractive: Boolean = true,
    hasIndependentSideDockPlayback: Boolean = false,
) {
    val foldPosture = com.android.purebilibili.core.util.LocalAppWindowAdaptiveInfo.current.posture
    val forceBottomNavigation = foldPosture == com.android.purebilibili.core.util.AppFoldPosture.Tabletop
    // Fold posture decides whether navigation stays at the bottom; window size still owns the
    // dock geometry so a large foldable does not shrink to phone-sized icons and indicators.
    val isTablet = com.android.purebilibili.core.util.LocalWindowSizeClass.current.isTablet
    val effectiveToggleSidebar = onToggleSidebar.takeUnless { forceBottomNavigation }
    var lastHomeClickMs by remember { mutableLongStateOf(0L) }
    var lastDynamicClickMs by remember { mutableLongStateOf(0L) }
    val resolvedItemClick: (BottomNavItem) -> Unit = { item ->
        val nowMs = SystemClock.elapsedRealtime()
        val isDynamicDoubleTap = resolveDynamicSideBarClickAction(
            item = item,
            nowMs = nowMs,
            lastDynamicClickMs = lastDynamicClickMs
        )
        if (isDynamicDoubleTap) {
            lastDynamicClickMs = 0L
            onDynamicDoubleTap()
        } else {
            when (
                resolveHomeSideBarClickAction(
                    item = item,
                    nowMs = nowMs,
                    lastHomeClickMs = lastHomeClickMs,
                )
            ) {
                HomeSideBarClickAction.HOME_DOUBLE_TAP -> {
                    lastHomeClickMs = 0L
                    onHomeDoubleTap()
                }
                HomeSideBarClickAction.NAVIGATE -> {
                    lastHomeClickMs = if (item == BottomNavItem.HOME) nowMs else 0L
                    onItemClick(item)
                }
            }
            if (item == BottomNavItem.DYNAMIC) {
                lastDynamicClickMs = nowMs
            }
        }
    }
    ProvideBottomBarSkinMotion(uiSkinDecoration) {
        val renderVerticalDock: @Composable (SharedFloatingBottomBarIconStyle, Boolean) -> Unit =
            { iconStyle, sharedLiquidGlassEnabled ->
                VerticalPhoneDock(
                    placement = phoneDockPlacement,
                    currentItem = currentItem,
                    onItemClick = resolvedItemClick,
                    onSearchClick = onSearchClick,
                    onSearchKeywordSubmit = onSearchKeywordSubmit,
                    visibleItems = visibleItems,
                    itemLabels = itemLabels,
                    itemColorIndices = itemColorIndices,
                    dynamicUnreadCount = dynamicUnreadCount,
                    homeSettings = homeSettings,
                    labelMode = labelMode,
                    iconStyle = iconStyle,
                    sharedLiquidGlassEnabled = sharedLiquidGlassEnabled,
                    uiSkinDecoration = uiSkinDecoration,
                    isSearchSelected = isSearchSelected,
                    interactive = dockInteractive,
                    isTopLevelDestination = isTopLevelDestination,
                    nowPlayingContent = nowPlayingContent,
                    hasIndependentPlayback = hasIndependentSideDockPlayback,
                    animateNowPlayingPresence = animateNowPlayingPresence,
                    collapseLinkedDock = collapseLinkedDock,
                    linkedDockPhase = linkedDockPhase,
                    onLinkedDockPhaseChange = onLinkedDockPhaseChange,
                    indicatorPositionProvider = indicatorPositionProvider,
                    isPagerScrollInProgressProvider = isPagerScrollInProgressProvider ?: { false },
                    isPagerDraggingProvider = isPagerDraggingProvider,
                    pagerTargetPositionProvider = pagerTargetPositionProvider,
                    isPagerNavigatingProvider = isPagerNavigatingProvider,
                    motionTier = motionTier,
                    forceLowBlurBudget = forceLowBlurBudget,
                    backdrop = miuixBackdrop,
                    hazeState = hazeState,
                    modifier = modifier,
                )
            }
        AppBottomNavigationHost(
            androidNativeLiquidGlassEnabled = homeSettings.bottomDockGlassEnabled,
            materialContent = { policy ->
                if (phoneDockPlacement != com.android.purebilibili.core.store.navigation.PhoneDockPlacement.Horizontal) {
                    renderVerticalDock(
                        SharedFloatingBottomBarIconStyle.MATERIAL,
                        policy.liquidGlassEnabled,
                    )
                    return@AppBottomNavigationHost
                }
                MaterialBottomBar(
                    currentItem = currentItem,
                    nowPlayingContent = nowPlayingContent,
                    onItemClick = resolvedItemClick,
                    modifier = modifier,
                    visibleItems = visibleItems,
                    itemLabels = itemLabels,
                    onToggleSidebar = effectiveToggleSidebar,
                    dynamicUnreadCount = dynamicUnreadCount,
                    isFloating = isFloating,
                    isTablet = isTablet,
                    labelMode = labelMode,
                    blurEnabled = hazeState != null,
                    hazeState = hazeState,
                    miuixBackdrop = miuixBackdrop,
                    homeSettings = homeSettings,
                    onSearchClick = onSearchClick,
                    onSearchKeywordSubmit = onSearchKeywordSubmit,
                    bottomBarSearchSuggestionEnabled = bottomBarSearchSuggestionEnabled,
                    motionTier = motionTier,
                    isTransitionRunning = isTransitionRunning,
                    forceLowBlurBudget = forceLowBlurBudget,
                    isFeedScrollInProgress = isFeedScrollInProgress,
                    collapseLinkedDock = collapseLinkedDock,
                    indicatorPositionProvider = indicatorPositionProvider,
                    isPagerScrollInProgressProvider = isPagerScrollInProgressProvider,
                    isPagerDraggingProvider = isPagerDraggingProvider,
                    pagerTargetPositionProvider = pagerTargetPositionProvider,
                    isPagerNavigatingProvider = isPagerNavigatingProvider,
                    uiSkinDecoration = uiSkinDecoration,
                    sharedLiquidGlassEnabled = policy.liquidGlassEnabled,
                    linkedDockPhase = linkedDockPhase,
                    onLinkedDockPhaseChange = onLinkedDockPhaseChange,
                    isTopLevelDestination = isTopLevelDestination,
                    isSearchSelected = isSearchSelected,
                    animateNowPlayingPresence = animateNowPlayingPresence,
                )
            },
            platformContent = { policy ->
                if (phoneDockPlacement != com.android.purebilibili.core.store.navigation.PhoneDockPlacement.Horizontal) {
                    renderVerticalDock(
                        SharedFloatingBottomBarIconStyle.MIUIX,
                        policy.liquidGlassEnabled,
                    )
                    return@AppBottomNavigationHost
                }
                MiuixBottomBar(
                    currentItem = currentItem,
                    nowPlayingContent = nowPlayingContent,
                    onItemClick = resolvedItemClick,
                    modifier = modifier,
                    visibleItems = visibleItems,
                    itemLabels = itemLabels,
                    onToggleSidebar = effectiveToggleSidebar,
                    dynamicUnreadCount = dynamicUnreadCount,
                    isFloating = isFloating,
                    isTablet = isTablet,
                    labelMode = labelMode,
                    blurEnabled = hazeState != null,
                    hazeState = hazeState,
                    miuixBackdrop = miuixBackdrop,
                    homeSettings = homeSettings,
                    onSearchClick = onSearchClick,
                    onSearchKeywordSubmit = onSearchKeywordSubmit,
                    bottomBarSearchSuggestionEnabled = bottomBarSearchSuggestionEnabled,
                    searchLaunchKey = searchLaunchKey,
                    onSearchLaunchTransitionFinished = onSearchLaunchTransitionFinished,
                    motionTier = motionTier,
                    isTransitionRunning = isTransitionRunning,
                    forceLowBlurBudget = forceLowBlurBudget,
                    isFeedScrollInProgress = isFeedScrollInProgress,
                    collapseLinkedDock = collapseLinkedDock,
                    indicatorPositionProvider = indicatorPositionProvider,
                    isPagerScrollInProgressProvider = isPagerScrollInProgressProvider,
                    isPagerDraggingProvider = isPagerDraggingProvider,
                    pagerTargetPositionProvider = pagerTargetPositionProvider,
                    isPagerNavigatingProvider = isPagerNavigatingProvider,
                    uiSkinDecoration = uiSkinDecoration,
                    sharedLiquidGlassEnabled = policy.liquidGlassEnabled,
                    linkedDockPhase = linkedDockPhase,
                    onLinkedDockPhaseChange = onLinkedDockPhaseChange,
                    isTopLevelDestination = isTopLevelDestination,
                    isSearchSelected = isSearchSelected,
                    animateNowPlayingPresence = animateNowPlayingPresence,
                )
            },
        )
    }
}

@Composable
private fun MaterialBottomBar(
    currentItem: BottomNavItem,
    onItemClick: (BottomNavItem) -> Unit,
    modifier: Modifier = Modifier,
    nowPlayingContent: LinkedDockNowPlayingSlot? = null,
    visibleItems: List<BottomNavItem>,
    itemLabels: Map<String, String>,
    onToggleSidebar: (() -> Unit)?,
    dynamicUnreadCount: Int,
    isFloating: Boolean,
    isTablet: Boolean,
    labelMode: Int,
    blurEnabled: Boolean,
    hazeState: HazeState?,
    miuixBackdrop: MiuixBackdrop?,
    homeSettings: com.android.purebilibili.core.store.HomeSettings,
    onSearchClick: () -> Unit,
    onSearchKeywordSubmit: (String) -> Unit,
    bottomBarSearchSuggestionEnabled: Boolean = false,
    searchLaunchKey: Int = 0,
    onSearchLaunchTransitionFinished: (Int) -> Unit = {},
    motionTier: MotionTier,
    isTransitionRunning: Boolean,
    forceLowBlurBudget: Boolean,
    isFeedScrollInProgress: Boolean = false,
    collapseLinkedDock: Boolean = false,
    indicatorPositionProvider: (() -> Float)? = null,
    isPagerScrollInProgressProvider: () -> Boolean = { false },
    isPagerDraggingProvider: (() -> Boolean)? = null,
    pagerTargetPositionProvider: (() -> Float)? = null,
    isPagerNavigatingProvider: (() -> Boolean)? = null,
    uiSkinDecoration: BottomBarUiSkinDecoration? = null,
    sharedLiquidGlassEnabled: Boolean,
    linkedDockPhase: LinkedDockPhase? = null,
    onLinkedDockPhaseChange: ((LinkedDockPhase) -> Unit)? = null,
    isTopLevelDestination: Boolean = true,
    isSearchSelected: Boolean = false,
    animateNowPlayingPresence: Boolean = true,
) {
    val haptic = rememberHapticFeedback(com.android.purebilibili.core.ui.AppHapticScene.NAVIGATION)
    val normalizedLabelMode = normalizeBottomBarLabelMode(labelMode)
    val showIcon = shouldShowBottomBarIcon(normalizedLabelMode)
    val showText = shouldShowBottomBarText(normalizedLabelMode)
    val bottomBarVisibleItems = remember(
        visibleItems,
        homeSettings.isBottomBarSearchEnabled,
        homeSettings.bottomBarSearchLayoutMode
    ) {
        resolveBottomBarVisibleItemsForSearchMode(
            visibleItems = visibleItems,
            bottomBarSearchEnabled = homeSettings.isBottomBarSearchEnabled,
            searchLayoutMode = homeSettings.bottomBarSearchLayoutMode
        )
    }
    val glassEnabled = resolveAndroidNativeBottomBarGlassEnabled(
        liquidGlassEnabled = sharedLiquidGlassEnabled,
        blurEnabled = blurEnabled
    )
    val liquidGlassTuning = remember(
        homeSettings.liquidGlassProgress,
        homeSettings.liquidGlassAdvancedSettings,
        homeSettings.liquidGlassReadabilityMode,
    ) {
        resolveLiquidGlassTuning(
            homeSettings.liquidGlassProgress,
            homeSettings.liquidGlassAdvancedSettings,
            homeSettings.liquidGlassReadabilityMode,
        )
    }
    val androidNativeTuning = resolveAndroidNativeBottomBarTuning(
        blurEnabled = glassEnabled || blurEnabled,
        darkTheme = resolveBottomBarDarkTheme(AppSurfaceTokens.chromeBackground()),
    )
    val blurIntensity = currentUnifiedBlurIntensity()
    val baseSurfaceColor = if (isFloating) {
        MaterialTheme.colorScheme.surfaceContainer
    } else {
        AppSurfaceTokens.cardContainer()
    }
    val globalWallpaperVisible = LocalGlobalWallpaperBackdropVisible.current
    val containerColor = if (isFloating) {
        resolveAndroidNativeFloatingBottomBarContainerColor(
            surfaceColor = baseSurfaceColor,
            tuning = androidNativeTuning,
            glassEnabled = glassEnabled,
            blurEnabled = blurEnabled,
            blurIntensity = blurIntensity,
            liquidGlassPreset = homeSettings.bottomBarLiquidGlassPreset,
            liquidGlassTuning = liquidGlassTuning,
            globalWallpaperVisible = globalWallpaperVisible
        )
    } else {
        resolveBottomBarSurfaceColor(
            surfaceColor = baseSurfaceColor,
            blurEnabled = blurEnabled,
            blurIntensity = blurIntensity
        )
    }
    val nativeSelectionColors = AppInteractionColors.rememberMaterialNavigationSelection()
    val dockedItemColors = resolveMaterialDockedBottomBarItemColors(
        themePrimary = if (glassEnabled) AppContentColors.accent() else nativeSelectionColors.contentColor,
        onSurfaceVariant = AppContentColors.secondaryText(),
        secondaryContainer = if (glassEnabled) MaterialTheme.colorScheme.secondaryContainer else nativeSelectionColors.backgroundColor,
    )
    val sampledDockedTailLum by com.android.purebilibili.core.plugin.skin.rememberSkinRegionLuminance(
        filePath = uiSkinDecoration?.bottomTrimImagePath,
        topFraction = 0.35f,
        bottomFraction = 1f,
    )
    val skinDockedItemColors = resolveBottomBarSkinContentColors(
        selectedColor = uiSkinDecoration?.bottomSelectedTint
            ?.takeUnless { it == Color.Unspecified }
            ?: dockedItemColors.selectedIconColor,
        unselectedColor = uiSkinDecoration?.bottomUnselectedTint
            ?.takeUnless { it == Color.Unspecified }
            ?: dockedItemColors.unselectedIconColor,
        skinTrimTint = resolveEffectiveSkinBackdropReferenceColor(
            skinTrimTint = uiSkinDecoration?.bottomTrimTint,
            sampledTailLuminance = sampledDockedTailLum,
        )
    )
    val dockedIndicatorColor = resolveDockedBottomBarIndicatorColor(
        defaultColor = dockedItemColors.indicatorColor,
        hasUiSkinDecoration = uiSkinDecoration != null,
    )

    if (
        uiSkinDecoration == null && shouldUseOfficialMd3FloatingToolbar(
            isFloating = isFloating,
            liquidGlassEnabled = glassEnabled,
        )
    ) {
        val searchEnabled = shouldReserveBottomBarSearchLayout(
            bottomBarSearchEnabled = homeSettings.isBottomBarSearchEnabled,
        )
        val searchInsideDock = searchEnabled && homeSettings.bottomBarSearchInsideDock
        val mergeOnScrollDownEnabled = homeSettings.linkedDockMergeOnScrollEnabled
        // 播放条关闭后继续保留同一个 Dock，避免切换组件使展开动画丢失。
        var hasHostedNowPlaying by remember { mutableStateOf(nowPlayingContent != null) }
        SideEffect {
            if (nowPlayingContent != null) hasHostedNowPlaying = true
        }
        if (searchEnabled || nowPlayingContent != null || hasHostedNowPlaying || homeSettings.bottomBarScrollCompactEnabled) {
            LinkedBottomDock(
                currentItem = currentItem,
                searchEnabled = searchEnabled,
                bottomBarSearchSuggestionEnabled = bottomBarSearchSuggestionEnabled,
                searchInsideDock = searchInsideDock,
                collapseRequested = collapseLinkedDock,
                onSearchClick = onSearchClick,
                onSearchKeywordSubmit = onSearchKeywordSubmit,
                containerColor = containerColor,
                backdrop = miuixBackdrop,
                blurEnabled = blurEnabled,
                hazeState = hazeState,
                glassEnabled = false,
                liquidGlassTuning = liquidGlassTuning,
                iconStyle = SharedFloatingBottomBarIconStyle.MATERIAL,
                navigationItemCount = bottomBarVisibleItems.size +
                    (if (isTablet && onToggleSidebar != null) 1 else 0) +
                    (if (searchInsideDock) 1 else 0),
                navigationLabelMode = normalizedLabelMode,
                navigationMinEdgePadding = androidNativeTuning.outerHorizontalPaddingDp.dp,
                nowPlayingContent = nowPlayingContent,
                dockPhase = linkedDockPhase,
                onDockPhaseChange = onLinkedDockPhaseChange,
                isTopLevelDestination = isTopLevelDestination,
                isSearchSelected = isSearchSelected,
                mergeOnScrollDownEnabled = mergeOnScrollDownEnabled,
                compactOnScrollEnabled = homeSettings.bottomBarScrollCompactEnabled,
                currentLabel = resolveBottomNavItemLabel(currentItem, itemLabels),
                animateNowPlayingPresence = animateNowPlayingPresence,
                modifier = modifier,
                navigationContent = { _, onInlineSearchClick ->
                    OfficialMd3FloatingToolbarContent(
                        currentItem = currentItem,
                        onItemClick = onItemClick,
                        visibleItems = bottomBarVisibleItems,
                        itemLabels = itemLabels,
                        onToggleSidebar = onToggleSidebar,
                        onInlineSearchClick = onInlineSearchClick,
                        isSearchSelected = isSearchSelected,
                        dynamicUnreadCount = dynamicUnreadCount,
                        isTablet = isTablet,
                        showIcon = showIcon,
                        showText = showText,
                        haptic = haptic,
                        // Native MD3 wraps its content inside LinkedBottomDock's wider slot.
                        // Align the capsule to the search edge so unused slot width does not
                        // add to the 8dp gap. Glass and Miuix use their own layout paths.
                        modifier = Modifier
                            .fillMaxSize()
                            .then(
                                if (searchEnabled && !searchInsideDock) Modifier.wrapContentWidth(Alignment.End)
                                else Modifier
                            ),
                        blurEnabled = blurEnabled,
                        hazeState = hazeState,
                        backdrop = miuixBackdrop,
                        containerColor = containerColor,
                        motionTier = motionTier,
                        isTransitionRunning = isTransitionRunning,
                        forceLowBlurBudget = forceLowBlurBudget,
                    )
                }
            )
            return
        }

        OfficialMd3FloatingBottomBar(
            currentItem = currentItem,
            onItemClick = onItemClick,
            modifier = modifier,
            visibleItems = bottomBarVisibleItems,
            itemLabels = itemLabels,
            onToggleSidebar = onToggleSidebar,
            dynamicUnreadCount = dynamicUnreadCount,
            isTablet = isTablet,
            showIcon = showIcon,
            showText = showText,
            haptic = haptic,
            blurEnabled = blurEnabled,
            hazeState = hazeState,
            backdrop = miuixBackdrop,
            containerColor = containerColor,
            motionTier = motionTier,
            isTransitionRunning = isTransitionRunning,
            forceLowBlurBudget = forceLowBlurBudget,
        )
        return
    }

    if (isFloating) {
        BiliPaiFloatingBottomBar(
            currentItem = currentItem,
            nowPlayingContent = nowPlayingContent,
            onItemClick = onItemClick,
            modifier = modifier,
            visibleItems = bottomBarVisibleItems,
            itemLabels = itemLabels,
            onToggleSidebar = onToggleSidebar,
            dynamicUnreadCount = dynamicUnreadCount,
            isTablet = isTablet,
            showIcon = showIcon,
            showText = showText,
            labelMode = normalizedLabelMode,
            blurEnabled = blurEnabled,
            miuixBackdrop = miuixBackdrop,
            containerColor = containerColor,
            tuning = androidNativeTuning,
            glassEnabled = glassEnabled,
            liquidGlassPreset = homeSettings.bottomBarLiquidGlassPreset,
            liquidGlassTuning = liquidGlassTuning,
            navigationIconCrossScaleEnabled = homeSettings.navigationIconCrossScaleEnabled,
            haptic = haptic,
            bottomBarSearchEnabled = homeSettings.isBottomBarSearchEnabled,
            bottomBarSearchInsideDock = homeSettings.bottomBarSearchInsideDock,
            mergeOnScrollDownEnabled = homeSettings.linkedDockMergeOnScrollEnabled,
            compactOnScrollEnabled = homeSettings.bottomBarScrollCompactEnabled,
            bottomBarSearchAutoExpandMode = homeSettings.bottomBarSearchAutoExpandMode,
            bottomBarSearchLayoutMode = homeSettings.bottomBarSearchLayoutMode,
            onSearchClick = onSearchClick,
            onSearchKeywordSubmit = onSearchKeywordSubmit,
            bottomBarSearchSuggestionEnabled = bottomBarSearchSuggestionEnabled,
            searchLaunchKey = searchLaunchKey,
            onSearchLaunchTransitionFinished = onSearchLaunchTransitionFinished,
            isFeedScrollInProgress = isFeedScrollInProgress,
            collapseLinkedDock = collapseLinkedDock,
            indicatorPositionProvider = indicatorPositionProvider,
            isPagerScrollInProgressProvider = isPagerScrollInProgressProvider,
            isPagerDraggingProvider = isPagerDraggingProvider,
            pagerTargetPositionProvider = pagerTargetPositionProvider,
            isPagerNavigatingProvider = isPagerNavigatingProvider,
            uiSkinDecoration = uiSkinDecoration,
            linkedDockPhase = linkedDockPhase,
            onLinkedDockPhaseChange = onLinkedDockPhaseChange,
            isTopLevelDestination = isTopLevelDestination,
            isSearchSelected = isSearchSelected,
            animateNowPlayingPresence = animateNowPlayingPresence,
        )
        return
    }

    AppSurface(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (blurEnabled && hazeState != null) {
                    Modifier.unifiedBlur(
                        hazeState = hazeState,
                        surfaceType = BlurSurfaceType.BOTTOM_BAR,
                        motionTier = motionTier,
                        isScrolling = false,
                        isTransitionRunning = isTransitionRunning,
                        forceLowBudget = forceLowBlurBudget
                    )
                } else {
                    Modifier
                }
            ),
        tonalElevation = if (blurEnabled) AppSpacingTokens.None else AppSpacingTokens.ExtraSmall - AppSpacingTokens.Micro / 2,
        shadowElevation = AppSpacingTokens.None,
        color = if (uiSkinDecoration != null && (glassEnabled || blurEnabled)) {
            Color.Transparent
        } else {
            containerColor
        }
    ) {
        DockedBottomBarSkinContainer(
            decoration = uiSkinDecoration,
            liquidGlassEnabled = glassEnabled,
            blurEnabled = blurEnabled,
        ) {
            AppNavigationBar(
                containerColor = Color.Transparent,
                tonalElevation = AppSpacingTokens.None,
                // 贴底原生栏只由组件消费当前可见的系统导航区；关闭系统小横条时自然下沉贴底。
                windowInsets = WindowInsets.navigationBars,
                modifier = if (uiSkinDecoration == null) {
                    val rowHeight = (64f + 16f * (LocalDensity.current.fontScale - 1f).coerceIn(0f, 1f)).dp
                    Modifier.height(rowHeight + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding())
                } else Modifier,
            ) {
                bottomBarVisibleItems.forEach { item ->
                    val itemLabel = resolveBottomNavItemLabel(item, itemLabels)
                    val itemContentDescription = resolveBottomNavItemContentDescription(item)
                    val skinIconPath = uiSkinDecoration?.iconPathFor(
                        item,
                        selected = currentItem == item,
                        visibleItems = bottomBarVisibleItems,
                    )
                    AppNavigationBarItem(
                        selected = currentItem == item,
                        onClick = {
                            performMaterialBottomBarTap(
                                haptic = haptic,
                                onClick = { onItemClick(item) }
                            )
                        },
                        icon = {
                            if (showIcon) {
                                BottomBarReminderBadgeAnchor(
                                    item = item,
                                    unreadCount = dynamicUnreadCount,
                                    badgeLift = 2.dp
                                ) {
                                    if (skinIconPath != null) {
                                        BottomBarSkinIcon(
                                            iconPath = skinIconPath,
                                            contentDescription = itemContentDescription,
                                            selected = currentItem == item,
                                        )
                                    } else {
                                        MaterialBottomBarAnimatedIcon(
                                            item = item,
                                            selected = currentItem == item,
                                            contentDescription = itemContentDescription
                                        )
                                    }
                                }
                            } else {
                                Spacer(modifier = Modifier.size(AppSpacingTokens.None))
                            }
                        },
                        label = if (showText) {
                            {
                                AppText(
                                    text = itemLabel,
                                    modifier = Modifier.bottomBarSkinLabelScrim(
                                        color = skinDockedItemColors.labelScrimColor,
                                        alpha = skinDockedItemColors.labelScrimAlpha
                                    )
                                )
                            }
                        } else {
                            null
                        },
                        alwaysShowLabel = showText,
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = skinDockedItemColors.selectedColor,
                            selectedTextColor = skinDockedItemColors.selectedColor,
                            indicatorColor = dockedIndicatorColor,
                            unselectedIconColor = skinDockedItemColors.unselectedColor,
                            unselectedTextColor = skinDockedItemColors.unselectedColor
                        )
                    )
                }

            if (isTablet && onToggleSidebar != null) {
                    val sidebarLabel = stringResource(R.string.sidebar_toggle)
                    AppNavigationBarItem(
                        selected = false,
                        onClick = {
                            performMaterialBottomBarTap(
                                haptic = haptic,
                                onClick = onToggleSidebar
                            )
                        },
                        icon = {
                            if (showIcon) {
                                AppIcon(
                                    imageVector = Icons.AutoMirrored.Outlined.MenuOpen,
                                    contentDescription = sidebarLabel
                                )
                            } else {
                                Spacer(modifier = Modifier.size(AppSpacingTokens.None))
                            }
                        },
                        label = if (showText) {
                            {
                                AppText(
                                    text = sidebarLabel,
                                    modifier = Modifier.bottomBarSkinLabelScrim(
                                        color = skinDockedItemColors.labelScrimColor,
                                        alpha = skinDockedItemColors.labelScrimAlpha
                                    )
                                )
                            }
                        } else {
                            null
                        },
                        alwaysShowLabel = showText,
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = dockedItemColors.selectedIconColor,
                            selectedTextColor = dockedItemColors.selectedTextColor,
                            indicatorColor = dockedItemColors.indicatorColor,
                            unselectedIconColor = dockedItemColors.unselectedIconColor,
                            unselectedTextColor = dockedItemColors.unselectedTextColor
                        )
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OfficialMd3FloatingToolbarContent(
    currentItem: BottomNavItem,
    onItemClick: (BottomNavItem) -> Unit,
    visibleItems: List<BottomNavItem>,
    itemLabels: Map<String, String>,
    onToggleSidebar: (() -> Unit)?,
    onInlineSearchClick: (() -> Unit)? = null,
    isSearchSelected: Boolean = false,
    dynamicUnreadCount: Int,
    isTablet: Boolean,
    showIcon: Boolean,
    showText: Boolean,
    haptic: (HapticType) -> Unit,
    modifier: Modifier = Modifier,
    blurEnabled: Boolean = false,
    hazeState: HazeState? = null,
    backdrop: MiuixBackdrop? = null,
    containerColor: Color = Color.Unspecified,
    motionTier: MotionTier = MotionTier.Normal,
    isTransitionRunning: Boolean = false,
    forceLowBlurBudget: Boolean = false,
) {
    val selectionColors = AppInteractionColors.rememberMaterialNavigationSelection()
    val buttonColors = ButtonDefaults.filledTonalButtonColors(
        containerColor = selectionColors.backgroundColor,
        contentColor = selectionColors.contentColor,
    )
    val useBlur = blurEnabled && (hazeState != null || backdrop != null)
    val toolbarShape = MaterialTheme.shapes.extraLarge
    val toolbarModifier = if (useBlur) {
        Modifier.biliPaiFloatingDockShell(
            backdrop = backdrop,
            containerColor = if (containerColor != Color.Unspecified) containerColor else MaterialTheme.colorScheme.surfaceContainer,
            pressProgress = 0f,
            shape = toolbarShape,
            enabled = false,
            blurEnabled = true,
            hazeState = hazeState,
            motionTier = motionTier,
            isTransitionRunning = isTransitionRunning,
            forceLowBlurBudget = forceLowBlurBudget,
        )
    } else {
        Modifier
    }

    BoxWithConstraints(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        val density = LocalDensity.current
        val labelMeasurer = androidx.compose.ui.text.rememberTextMeasurer()
        val searchLabel = stringResource(R.string.common_search)
        val selectedLabel = when {
            isSearchSelected && onInlineSearchClick != null -> searchLabel
            currentItem in visibleItems -> resolveBottomNavItemLabel(currentItem, itemLabels)
            else -> null
        }
        val selectedLabelWidth = if (showIcon && showText && selectedLabel != null) {
            with(density) {
                labelMeasurer.measure(
                    text = selectedLabel,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    softWrap = false,
                ).size.width.toDp().value
            }
        } else null
        val fit = resolveMd3BottomBarFit(
            availableWidthDp = maxWidth.value,
            itemCount = visibleItems.size +
                (if (isTablet && onToggleSidebar != null) 1 else 0) +
                (if (onInlineSearchClick != null) 1 else 0),
            selectedLabelWidthDp = selectedLabelWidth,
        )
        val toolbarContent: @Composable RowScope.() -> Unit = {
            visibleItems.forEach { item ->
                val selected = !isSearchSelected && currentItem == item
                val label = resolveBottomNavItemLabel(item, itemLabels)
                val onClick = {
                    performMaterialBottomBarTap(
                        haptic = haptic,
                        onClick = { onItemClick(item) },
                    )
                }
                val icon: @Composable () -> Unit = {
                    BottomBarReminderBadgeAnchor(
                        item = item,
                        unreadCount = dynamicUnreadCount,
                        floatingCompact = true,
                        badgeLift = 2.dp,
                    ) {
                        AppIcon(
                            imageVector = resolveMaterialBottomBarIcon(item, selected),
                            contentDescription = if (selected && showText && fit.showSelectedLabel) null else label,
                        )
                    }
                }

                when {
                    showIcon && showText && fit.showSelectedLabel && selected -> FilledTonalButton(
                        onClick = onClick,
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        colors = buttonColors,
                    ) {
                        icon()
                        Spacer(Modifier.width(8.dp))
                        AppText(text = label, maxLines = 1)
                    }
                    // 官方 M3 点按动画：指示底色在选中槽位原地 40%→100% 生长（fastSpatial 弹簧），
                    // 透明度与内容色交叉淡化（defaultEffects），不做跨槽位滑动。
                    showIcon -> {
                        val indicatorProgressState = animateFloatAsState(
                            targetValue = if (selected) 1f else 0f,
                            animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                            label = "md3FloatingSelectionIndicatorProgress",
                        )
                        val indicatorAlphaState = animateFloatAsState(
                            targetValue = if (selected) 1f else 0f,
                            animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
                            label = "md3FloatingSelectionIndicatorAlpha",
                        )
                        val showIndicator by remember(indicatorProgressState) {
                            derivedStateOf { indicatorProgressState.value > 0f }
                        }
                        val selectionContentColor by animateColorAsState(
                            targetValue = if (selected) {
                                selectionColors.contentColor
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
                            label = "md3FloatingSelectionContentColor",
                        )
                        Box(contentAlignment = Alignment.Center) {
                            IconButton(
                                onClick = onClick,
                                colors = IconButtonDefaults.iconButtonColors(contentColor = selectionContentColor),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    if (showIndicator) {
                                        Box(
                                            modifier = Modifier
                                                .size(40.dp)
                                                .graphicsLayer {
                                                    val scale = 0.4f + 0.6f * indicatorProgressState.value
                                                    scaleX = scale
                                                    scaleY = scale
                                                    alpha = indicatorAlphaState.value
                                                }
                                                .clip(CircleShape)
                                                .background(selectionColors.backgroundColor),
                                        )
                                    }
                                    AppIcon(
                                        imageVector = resolveMaterialBottomBarIcon(item, selected),
                                        contentDescription = label,
                                    )
                                }
                            }
                            // 角标独立于圆形按钮绘制，避免右上角被按钮自身的轮廓裁剪。
                            formatBottomBarDynamicReminderBadge(
                                if (shouldShowBottomBarDynamicReminderBadge(item, dynamicUnreadCount)) {
                                    dynamicUnreadCount
                                } else 0
                            )?.let { badgeText ->
                                BottomBarReminderBadge(
                                    badgeText = badgeText,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(top = 8.dp, end = 4.dp),
                                )
                            }
                        }
                    }
                    selected -> FilledTonalButton(onClick = onClick, colors = buttonColors) {
                        AppText(text = label, maxLines = 1)
                    }
                    else -> TextButton(onClick = onClick) {
                        AppText(text = label, maxLines = 1)
                    }
                }
            }

            if (isTablet && onToggleSidebar != null) {
                IconButton(
                    onClick = {
                        performMaterialBottomBarTap(haptic = haptic, onClick = onToggleSidebar)
                    },
                ) {
                    AppIcon(
                        imageVector = Icons.AutoMirrored.Outlined.MenuOpen,
                        contentDescription = stringResource(R.string.sidebar_toggle),
                    )
                }
            }
            if (onInlineSearchClick != null) {
                val searchLabel = stringResource(R.string.common_search)
                when {
                    showIcon && showText && fit.showSelectedLabel && isSearchSelected -> FilledTonalButton(
                        onClick = onInlineSearchClick,
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        colors = buttonColors,
                    ) {
                        AppIcon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = null,
                        )
                        Spacer(Modifier.width(8.dp))
                        AppText(text = searchLabel, maxLines = 1)
                    }
                    showIcon -> {
                        val indicatorProgressState = animateFloatAsState(
                            targetValue = if (isSearchSelected) 1f else 0f,
                            animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                            label = "md3FloatingSearchIndicatorProgress",
                        )
                        val indicatorAlphaState = animateFloatAsState(
                            targetValue = if (isSearchSelected) 1f else 0f,
                            animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
                            label = "md3FloatingSearchIndicatorAlpha",
                        )
                        val showIndicator by remember(indicatorProgressState) {
                            derivedStateOf { indicatorProgressState.value > 0f }
                        }
                        val selectionContentColor by animateColorAsState(
                            targetValue = if (isSearchSelected) {
                                selectionColors.contentColor
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
                            label = "md3FloatingSearchContentColor",
                        )
                        IconButton(
                            onClick = onInlineSearchClick,
                            colors = IconButtonDefaults.iconButtonColors(contentColor = selectionContentColor),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (showIndicator) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .graphicsLayer {
                                                val scale = 0.4f + 0.6f * indicatorProgressState.value
                                                scaleX = scale
                                                scaleY = scale
                                                alpha = indicatorAlphaState.value
                                            }
                                            .clip(CircleShape)
                                            .background(selectionColors.backgroundColor),
                                    )
                                }
                                AppIcon(
                                    imageVector = Icons.Outlined.Search,
                                    contentDescription = searchLabel,
                                )
                            }
                        }
                    }
                    isSearchSelected -> FilledTonalButton(onClick = onInlineSearchClick, colors = buttonColors) {
                        AppText(text = searchLabel, maxLines = 1)
                    }
                    else -> TextButton(onClick = onInlineSearchClick) {
                        AppText(text = searchLabel, maxLines = 1)
                    }
                }
            }
        }
        // 内层按工具栏内容测量，避免背景铺满联动 dock 预留的较宽槽位。
        Box(contentAlignment = Alignment.Center) {
            if (useBlur) {
                // 普通磨砂独立绘制背景与外阴影，透明工具栏只承载清晰的按钮。
                // 避免 Surface 自身的阴影透入半透明背景；关闭磨砂时保留原生 elevation。
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .then(toolbarModifier),
                )
                AppMaterial3Toolbar(
                    containerColor = Color.Transparent,
                    shape = toolbarShape,
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp,
                    contentPadding = PaddingValues(horizontal = fit.horizontalPaddingDp.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(fit.spacingDp.dp),
                    content = toolbarContent,
                )
            } else {
                // 官方 M3E FloatingToolbar：容器形状、颜色 token 与高度走官方实现；
                // 按钮间距由 fit 逻辑通过内层 Row 保留。
                HorizontalFloatingToolbar(
                    expanded = true,
                    colors = FloatingToolbarDefaults.standardFloatingToolbarColors(
                        toolbarContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                        toolbarContentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                    contentPadding = PaddingValues(horizontal = fit.horizontalPaddingDp.dp, vertical = 8.dp),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(fit.spacingDp.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        content = toolbarContent,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OfficialMd3FloatingBottomBar(
    currentItem: BottomNavItem,
    onItemClick: (BottomNavItem) -> Unit,
    modifier: Modifier = Modifier,
    visibleItems: List<BottomNavItem>,
    itemLabels: Map<String, String>,
    onToggleSidebar: (() -> Unit)?,
    dynamicUnreadCount: Int,
    isTablet: Boolean,
    showIcon: Boolean,
    showText: Boolean,
    haptic: (HapticType) -> Unit,
    blurEnabled: Boolean = false,
    hazeState: HazeState? = null,
    backdrop: MiuixBackdrop? = null,
    containerColor: Color = Color.Unspecified,
    motionTier: MotionTier = MotionTier.Normal,
    isTransitionRunning: Boolean = false,
    forceLowBlurBudget: Boolean = false,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                start = AppSpacingTokens.Large,
                end = AppSpacingTokens.Large,
                bottom = AppSpacingTokens.Large +
                    WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
            ),
        contentAlignment = Alignment.BottomCenter,
    ) {
        OfficialMd3FloatingToolbarContent(
            currentItem = currentItem,
            onItemClick = onItemClick,
            visibleItems = visibleItems,
            itemLabels = itemLabels,
            onToggleSidebar = onToggleSidebar,
            dynamicUnreadCount = dynamicUnreadCount,
            isTablet = isTablet,
            showIcon = showIcon,
            showText = showText,
            haptic = haptic,
            blurEnabled = blurEnabled,
            hazeState = hazeState,
            backdrop = backdrop,
            containerColor = containerColor,
            motionTier = motionTier,
            isTransitionRunning = isTransitionRunning,
            forceLowBlurBudget = forceLowBlurBudget,
        )
    }
}

@Composable
private fun MaterialBottomBarAnimatedIcon(
    item: BottomNavItem,
    selected: Boolean,
    contentDescription: String?,
) {
    val transform = rememberNavigationSelectionTransform(
        selected = selected,
        label = "${item.name}_md3_bottom_bar",
    )

    AppIcon(
        imageVector = resolveMaterialBottomBarIcon(item = item, selected = selected),
        contentDescription = contentDescription,
        modifier = Modifier.graphicsLayer {
            scaleX = transform.scale()
            scaleY = transform.scale()
            rotationZ = transform.rotationDegrees()
        },
    )
}

@Composable
private fun MiuixBottomBar(
    currentItem: BottomNavItem,
    onItemClick: (BottomNavItem) -> Unit,
    modifier: Modifier = Modifier,
    nowPlayingContent: LinkedDockNowPlayingSlot? = null,
    visibleItems: List<BottomNavItem>,
    itemLabels: Map<String, String>,
    onToggleSidebar: (() -> Unit)?,
    dynamicUnreadCount: Int,
    isFloating: Boolean,
    isTablet: Boolean,
    labelMode: Int,
    blurEnabled: Boolean,
    hazeState: HazeState?,
    miuixBackdrop: MiuixBackdrop?,
    homeSettings: com.android.purebilibili.core.store.HomeSettings,
    onSearchClick: () -> Unit,
    onSearchKeywordSubmit: (String) -> Unit,
    bottomBarSearchSuggestionEnabled: Boolean = false,
    searchLaunchKey: Int = 0,
    onSearchLaunchTransitionFinished: (Int) -> Unit = {},
    motionTier: MotionTier,
    isTransitionRunning: Boolean,
    forceLowBlurBudget: Boolean,
    isFeedScrollInProgress: Boolean = false,
    collapseLinkedDock: Boolean = false,
    indicatorPositionProvider: (() -> Float)? = null,
    isPagerScrollInProgressProvider: () -> Boolean = { false },
    isPagerDraggingProvider: (() -> Boolean)? = null,
    pagerTargetPositionProvider: (() -> Float)? = null,
    isPagerNavigatingProvider: (() -> Boolean)? = null,
    uiSkinDecoration: BottomBarUiSkinDecoration? = null,
    sharedLiquidGlassEnabled: Boolean,
    linkedDockPhase: LinkedDockPhase? = null,
    onLinkedDockPhaseChange: ((LinkedDockPhase) -> Unit)? = null,
    isTopLevelDestination: Boolean = true,
    isSearchSelected: Boolean = false,
    animateNowPlayingPresence: Boolean = true,
) {
    val haptic = rememberHapticFeedback(com.android.purebilibili.core.ui.AppHapticScene.NAVIGATION)
    val normalizedLabelMode = normalizeBottomBarLabelMode(labelMode)
    val showIcon = shouldShowBottomBarIcon(normalizedLabelMode)
    val showText = shouldShowBottomBarText(normalizedLabelMode)
    // Miuix 主题底栏固定跟随 Miuix 官方图标，不因全局单色线性（MD3）图标选项回退到 Material 字形。
    val sharedBarIconStyle = SharedFloatingBottomBarIconStyle.MIUIX
    val bottomBarVisibleItems = remember(
        visibleItems,
        homeSettings.isBottomBarSearchEnabled,
        homeSettings.bottomBarSearchLayoutMode
    ) {
        resolveBottomBarVisibleItemsForSearchMode(
            visibleItems = visibleItems,
            bottomBarSearchEnabled = homeSettings.isBottomBarSearchEnabled,
            searchLayoutMode = homeSettings.bottomBarSearchLayoutMode
        )
    }
    val displayMode = resolveMd3BottomBarDisplayMode(labelMode).toAppPlatformNavigationDisplayMode()
    val glassEnabled = resolveAndroidNativeBottomBarGlassEnabled(
        liquidGlassEnabled = sharedLiquidGlassEnabled,
        blurEnabled = blurEnabled
    )
    val liquidGlassTuning = remember(
        homeSettings.liquidGlassProgress,
        homeSettings.liquidGlassAdvancedSettings,
        homeSettings.liquidGlassReadabilityMode,
    ) {
        resolveLiquidGlassTuning(
            homeSettings.liquidGlassProgress,
            homeSettings.liquidGlassAdvancedSettings,
            homeSettings.liquidGlassReadabilityMode,
        )
    }
    val tuning = resolveAndroidNativeBottomBarTuning(
        blurEnabled = glassEnabled || blurEnabled,
        darkTheme = resolveBottomBarDarkTheme(AppSurfaceTokens.background()),
    )
    val blurIntensity = currentUnifiedBlurIntensity()
    val baseSurfaceColor = if (isFloating) {
        AppSurfaceTokens.surfaceContainer()
    } else {
        AppSurfaceTokens.surface()
    }
    val globalWallpaperVisible = LocalGlobalWallpaperBackdropVisible.current
    val containerColor = if (isFloating) {
        resolveAndroidNativeFloatingBottomBarContainerColor(
            surfaceColor = baseSurfaceColor,
            tuning = tuning,
            glassEnabled = glassEnabled,
            blurEnabled = blurEnabled,
            blurIntensity = blurIntensity,
            liquidGlassPreset = homeSettings.bottomBarLiquidGlassPreset,
            liquidGlassTuning = liquidGlassTuning,
            globalWallpaperVisible = globalWallpaperVisible
        )
    } else {
        resolveBottomBarSurfaceColor(
            surfaceColor = baseSurfaceColor,
            blurEnabled = blurEnabled,
            blurIntensity = blurIntensity
        )
    }
    if (isFloating) {
        BiliPaiFloatingBottomBar(
            currentItem = currentItem,
            nowPlayingContent = nowPlayingContent,
            onItemClick = onItemClick,
            modifier = modifier,
            visibleItems = bottomBarVisibleItems,
            itemLabels = itemLabels,
            onToggleSidebar = onToggleSidebar,
            dynamicUnreadCount = dynamicUnreadCount,
            isTablet = isTablet,
            showIcon = showIcon,
            showText = showText,
            labelMode = normalizedLabelMode,
            blurEnabled = blurEnabled,
            miuixBackdrop = miuixBackdrop,
            containerColor = containerColor,
            tuning = tuning,
            glassEnabled = glassEnabled,
            liquidGlassPreset = homeSettings.bottomBarLiquidGlassPreset,
            liquidGlassTuning = liquidGlassTuning,
            iconStyle = sharedBarIconStyle,
            navigationIconCrossScaleEnabled = homeSettings.navigationIconCrossScaleEnabled,
            haptic = haptic,
            hazeState = hazeState,
            motionTier = motionTier,
            isTransitionRunning = isTransitionRunning,
            forceLowBlurBudget = forceLowBlurBudget,
            compactOnScrollEnabled = homeSettings.bottomBarScrollCompactEnabled,
            bottomBarSearchEnabled = homeSettings.isBottomBarSearchEnabled,
            bottomBarSearchInsideDock = homeSettings.bottomBarSearchInsideDock,
            bottomBarSearchAutoExpandMode = homeSettings.bottomBarSearchAutoExpandMode,
            bottomBarSearchLayoutMode = homeSettings.bottomBarSearchLayoutMode,
            onSearchClick = onSearchClick,
            onSearchKeywordSubmit = onSearchKeywordSubmit,
            bottomBarSearchSuggestionEnabled = bottomBarSearchSuggestionEnabled,
            searchLaunchKey = searchLaunchKey,
            onSearchLaunchTransitionFinished = onSearchLaunchTransitionFinished,
            isFeedScrollInProgress = isFeedScrollInProgress,
            collapseLinkedDock = collapseLinkedDock,
            indicatorPositionProvider = indicatorPositionProvider,
            isPagerScrollInProgressProvider = isPagerScrollInProgressProvider,
            isPagerDraggingProvider = isPagerDraggingProvider,
            pagerTargetPositionProvider = pagerTargetPositionProvider,
            isPagerNavigatingProvider = isPagerNavigatingProvider,
            uiSkinDecoration = uiSkinDecoration,
            linkedDockPhase = linkedDockPhase,
            onLinkedDockPhaseChange = onLinkedDockPhaseChange,
            isTopLevelDestination = isTopLevelDestination,
            isSearchSelected = isSearchSelected,
            animateNowPlayingPresence = animateNowPlayingPresence,
        )
        return
    }

    val barModifier = modifier
        .fillMaxWidth()
        .then(
            if (blurEnabled && hazeState != null) {
                Modifier.unifiedBlur(
                    hazeState = hazeState,
                    surfaceType = BlurSurfaceType.BOTTOM_BAR,
                    motionTier = motionTier,
                    isScrolling = false,
                    isTransitionRunning = isTransitionRunning,
                    forceLowBudget = forceLowBlurBudget
                )
            } else {
                Modifier
            }
        )

    DockedBottomBarSkinContainer(
        decoration = uiSkinDecoration,
        liquidGlassEnabled = sharedLiquidGlassEnabled,
        blurEnabled = blurEnabled,
        modifier = barModifier.background(
            if (uiSkinDecoration != null && (sharedLiquidGlassEnabled || blurEnabled)) {
                Color.Transparent
            } else {
                containerColor
            }
        )
    ) {
        AppPlatformNavigationBar(
            modifier = Modifier
                .fillMaxWidth()
                // 原生组件按可见导航区（defaultWindowInsetsPadding = true）自动避让，
                // 关闭系统小横条时自然下沉贴底，不再补齐隐藏导航栏高度。
                .then(
                    if (uiSkinDecoration != null) {
                        Modifier.heightIn(min = resolveBottomBarSkinDockHeight())
                    } else {
                        Modifier
                    }
                ),
            color = Color.Transparent,
            showDivider = !sharedLiquidGlassEnabled,
            defaultWindowInsetsPadding = true,
            mode = displayMode
        ) {
            val useNativeSelection = !sharedLiquidGlassEnabled && uiSkinDecoration == null
            val dockedInlineSearch = homeSettings.isBottomBarSearchEnabled && homeSettings.bottomBarSearchInsideDock
            val selectedIndex = if (isSearchSelected && dockedInlineSearch) {
                bottomBarVisibleItems.size
            } else {
                bottomBarVisibleItems.indexOf(currentItem)
            }
            val indicator = if (useNativeSelection && selectedIndex >= 0) {
                rememberMiuixBottomBarSelection(
                    selectedIndex = selectedIndex,
                    itemCount = bottomBarVisibleItems.size + (if (dockedInlineSearch) 1 else 0),
                    onSelected = { index ->
                        performMaterialBottomBarTap(haptic = haptic) {
                            if (dockedInlineSearch && index == bottomBarVisibleItems.size) {
                                onSearchClick()
                            } else {
                                onItemClick(bottomBarVisibleItems[index])
                            }
                        }
                    },
                )
            } else null
            val selectedItemColor = AppContentColors.selectionAccent(sharedLiquidGlassEnabled)
            val unselectedItemColor = AppContentColors.secondaryText()
            val dockedIndicatorColor = resolveDockedBottomBarIndicatorColor(
                defaultColor = when {
                    useNativeSelection -> AppInteractionColors.miuixNavigationBarIndicatorColor()
                    !sharedLiquidGlassEnabled -> AppSurfaceTokens.selectionContainer()
                    else -> MaterialTheme.colorScheme.secondaryContainer
                },
                hasUiSkinDecoration = uiSkinDecoration != null,
            )
            val sampledMiuixTailLum by com.android.purebilibili.core.plugin.skin.rememberSkinRegionLuminance(
                filePath = uiSkinDecoration?.bottomTrimImagePath,
                topFraction = 0.35f,
                bottomFraction = 1f,
            )
            val skinItemColors = resolveBottomBarSkinContentColors(
                selectedColor = uiSkinDecoration?.bottomSelectedTint
                    ?.takeUnless { it == Color.Unspecified }
                    ?: selectedItemColor,
                unselectedColor = uiSkinDecoration?.bottomUnselectedTint
                    ?.takeUnless { it == Color.Unspecified }
                    ?: unselectedItemColor,
                skinTrimTint = resolveEffectiveSkinBackdropReferenceColor(
                    skinTrimTint = uiSkinDecoration?.bottomTrimTint,
                    sampledTailLuminance = sampledMiuixTailLum,
                )
            )

            bottomBarVisibleItems.forEachIndexed { index, item ->
                val itemLabel = resolveBottomNavItemLabel(item, itemLabels)
                val itemSelected = !isSearchSelected && currentItem == item
                val skinIconPath = uiSkinDecoration?.iconPathFor(
                    item,
                    selected = itemSelected,
                    visibleItems = bottomBarVisibleItems,
                )
                val reminderBadgeText = formatBottomBarDynamicReminderBadge(
                    if (shouldShowBottomBarDynamicReminderBadge(item, dynamicUnreadCount)) {
                        dynamicUnreadCount
                    } else {
                        0
                    }
                )
                val onItemTap = {
                    performMaterialBottomBarTap(
                        haptic = haptic,
                        onClick = { onItemClick(item) }
                    )
                }
                if (
                    shouldUseMiuixOfficialNavigationBarItem(
                        skinIconPath = skinIconPath,
                        labelScrimAlpha = skinItemColors.labelScrimAlpha
                    )
                ) {
                    AppPlatformNavigationBarItem(
                        selected = itemSelected,
                        onClick = onItemTap,
                        icon = resolveSharedBottomBarIcon(
                            item = item,
                            selected = itemSelected,
                            iconStyle = sharedBarIconStyle
                        ),
                        label = itemLabel,
                        modifier = indicator?.itemModifier(index, dockedIndicatorColor) ?: Modifier,
                        colors = if (useNativeSelection) {
                            MiuixNavigationBarDefaults.navigationBarItemColors()
                        } else MiuixNavigationBarDefaults.navigationBarItemColors(
                            unselectedContentColor = skinItemColors.unselectedColor,
                            selectedContentColor = skinItemColors.selectedColor,
                        ),
                        badge = reminderBadgeText?.let { badgeText ->
                            {
                                BottomBarReminderBadge(badgeText = badgeText)
                            }
                        }
                    )
                } else {
                    MiuixDockedBottomBarItem(
                        selected = itemSelected,
                        onClick = onItemTap,
                        icon = resolveSharedBottomBarIcon(
                            item = item,
                            selected = itemSelected,
                            iconStyle = sharedBarIconStyle
                        ),
                        label = itemLabel,
                        showIcon = showIcon,
                        showText = showText,
                        selectedColor = skinItemColors.selectedColor,
                        unselectedColor = skinItemColors.unselectedColor,
                        labelScrimColor = skinItemColors.labelScrimColor,
                        labelScrimAlpha = skinItemColors.labelScrimAlpha,
                        indicatorColor = dockedIndicatorColor,
                        skinIconPath = skinIconPath,
                        reminderBadgeText = reminderBadgeText
                    )
                }
            }

            if (dockedInlineSearch) {
                val searchIcon = com.android.purebilibili.core.ui.rememberAppPhosphorIconOrNull("Search")
                    ?: if (sharedBarIconStyle == SharedFloatingBottomBarIconStyle.MIUIX) {
                        MiuixIcons.Symbol.Search.toCachedImageVector()
                    } else {
                        Icons.Outlined.Search
                    }
                val onSearchTap = {
                    performMaterialBottomBarTap(
                        haptic = haptic,
                        onClick = onSearchClick,
                    )
                }
                if (shouldUseMiuixOfficialNavigationBarItem(skinIconPath = null, labelScrimAlpha = skinItemColors.labelScrimAlpha)) {
                    AppPlatformNavigationBarItem(
                        selected = isSearchSelected,
                        onClick = onSearchTap,
                        icon = searchIcon,
                        label = stringResource(R.string.common_search),
                        modifier = indicator?.itemModifier(bottomBarVisibleItems.size, dockedIndicatorColor) ?: Modifier,
                        colors = if (useNativeSelection) {
                            MiuixNavigationBarDefaults.navigationBarItemColors()
                        } else MiuixNavigationBarDefaults.navigationBarItemColors(
                            unselectedContentColor = skinItemColors.unselectedColor,
                            selectedContentColor = skinItemColors.selectedColor,
                        ),
                    )
                } else {
                    MiuixDockedBottomBarItem(
                        selected = isSearchSelected,
                        onClick = onSearchTap,
                        icon = searchIcon,
                        label = stringResource(R.string.common_search),
                        showIcon = showIcon,
                        showText = showText,
                        selectedColor = skinItemColors.selectedColor,
                        unselectedColor = skinItemColors.unselectedColor,
                        labelScrimColor = skinItemColors.labelScrimColor,
                        labelScrimAlpha = skinItemColors.labelScrimAlpha,
                        indicatorColor = dockedIndicatorColor,
                        skinIconPath = null,
                        reminderBadgeText = null,
                    )
                }
            }

            if (isTablet && onToggleSidebar != null) {
                val sidebarLabel = stringResource(R.string.sidebar_toggle)
                MiuixDockedBottomBarItem(
                    selected = false,
                    onClick = {
                        performMaterialBottomBarTap(
                            haptic = haptic,
                            onClick = onToggleSidebar
                        )
                    },
                    icon = resolveSharedBottomBarSidebarIcon(sharedBarIconStyle),
                    label = sidebarLabel,
                    showIcon = showIcon,
                    showText = showText,
                    selectedColor = skinItemColors.selectedColor,
                    unselectedColor = skinItemColors.unselectedColor,
                    labelScrimColor = skinItemColors.labelScrimColor,
                    labelScrimAlpha = skinItemColors.labelScrimAlpha
                )
            }
        }
    }
}

/** Resource-only skin presentation; navigation and playback remain owned by the host. */
@Composable
internal fun IllustratedSkinBottomBar(
    decoration: BottomBarUiSkinDecoration,
    currentItem: BottomNavItem,
    visibleItems: List<BottomNavItem>,
    onItemClick: (BottomNavItem) -> Unit,
    modifier: Modifier = Modifier,
    itemLabels: Map<String, String> = emptyMap(),
    dynamicUnreadCount: Int = 0,
    showIcon: Boolean = true,
    showText: Boolean = true,
    includeNavigationInset: Boolean = true,
) {
    val sampledIllustratedTailLum by com.android.purebilibili.core.plugin.skin.rememberSkinRegionLuminance(
        filePath = decoration.bottomTrimImagePath,
        topFraction = 0.35f,
        bottomFraction = 1f,
    )
    val colors = resolveBottomBarSkinContentColors(
        selectedColor = decoration.bottomSelectedTint.takeUnless { it == Color.Unspecified }
            ?: AppContentColors.accent(),
        unselectedColor = decoration.bottomUnselectedTint.takeUnless { it == Color.Unspecified }
            ?: AppContentColors.primaryText(),
        skinTrimTint = resolveEffectiveSkinBackdropReferenceColor(
            skinTrimTint = decoration.bottomTrimTint,
            sampledTailLuminance = sampledIllustratedTailLum,
        ),
    )
    BoxWithConstraints(modifier = modifier) {
        val preferredIconSize = resolveIllustratedSkinIconSize(maxWidth / visibleItems.size.coerceAtLeast(1))
        // Keep illustrated icons within the same safe icon/label stack as floating skins.
        val iconSize = if (showText) minOf(preferredIconSize, resolveBottomBarSkinDockIconSize())
            else preferredIconSize
        DockedBottomBarSkinContainer(
            decoration = decoration,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (includeNavigationInset) Modifier.windowInsetsPadding(WindowInsets.navigationBars) else Modifier)
                    .height(resolveBottomBarSkinDockHeight())
                    .selectableGroup(),
            ) {
                visibleItems.forEach { item ->
                    val selected = item == currentItem
                    val label = resolveBottomNavItemLabel(item, itemLabels)
                    val contentColor = if (selected) colors.selectedColor else colors.unselectedColor
                    val iconPath = decoration.illustratedIconPathFor(item, selected, visibleItems)
                    val badge = formatBottomBarDynamicReminderBadge(
                        if (shouldShowBottomBarDynamicReminderBadge(item, dynamicUnreadCount)) {
                            dynamicUnreadCount
                        } else 0
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .selectable(selected = selected, role = Role.Tab, onClick = { onItemClick(item) }),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (showIcon) {
                            val iconTopPadding = if (!showText) {
                                0.dp
                            } else if (iconPath != null) {
                                resolveBottomBarSkinDockIconTopPadding()
                            } else {
                                8.dp
                            }
                            BottomBarReminderBadgeAnchor(
                                badgeText = badge,
                                modifier = Modifier
                                    .align(if (showText) Alignment.TopCenter else Alignment.Center)
                                    .padding(top = iconTopPadding),
                            ) {
                                if (iconPath != null) {
                                    BottomBarSkinIcon(
                                        iconPath = iconPath,
                                        contentDescription = if (showText) null else label,
                                        selected = selected,
                                        size = iconSize,
                                    )
                                } else {
                                    AppIcon(
                                        imageVector = resolveSharedBottomBarIcon(
                                            item, selected, SharedFloatingBottomBarIconStyle.MIUIX
                                        ),
                                        contentDescription = if (showText) null else label,
                                        tint = contentColor,
                                        modifier = Modifier.size(24.dp),
                                    )
                                }
                            }
                        }
                        if (showText) {
                            AppText(
                                text = label,
                                color = contentColor,
                                style = appTextStyleWithLineHeightStyle(DockLabelLineHeightStyle),
                                fontSize = resolveBottomBarSkinDockLabelFontSize(
                                    fontScale = LocalDensity.current.fontScale,
                                    typography = MaterialTheme.typography,
                                ),
                                lineHeight = resolveBottomBarSkinDockLabelLineHeight(LocalDensity.current.fontScale),
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .align(if (showIcon) Alignment.BottomCenter else Alignment.Center)
                                    .padding(bottom = 4.dp)
                                    .bottomBarSkinLabelScrim(colors.labelScrimColor, colors.labelScrimAlpha),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DockedBottomBarSkinContainer(
    decoration: BottomBarUiSkinDecoration?,
    modifier: Modifier = Modifier,
    liquidGlassEnabled: Boolean = false,
    blurEnabled: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    Box(modifier = modifier) {
        BottomBarSkinDecorativeTrim(
            decoration = decoration,
            liquidGlassEnabled = liquidGlassEnabled,
            blurEnabled = blurEnabled,
            modifier = Modifier.matchParentSize()
        )
        content()
    }
}

@Composable
private fun RowScope.MiuixDockedBottomBarItem(
    selected: Boolean,
    onClick: () -> Unit,
    icon: ImageVector,
    label: String,
    showIcon: Boolean,
    showText: Boolean,
    selectedColor: Color,
    unselectedColor: Color,
    labelScrimColor: Color = Color.Transparent,
    labelScrimAlpha: Float = 0f,
    indicatorColor: Color = Color.Transparent,
    skinIconPath: String? = null,
    reminderBadgeText: String? = null
) {
    var isPressed by remember { mutableStateOf(false) }
    val currentOnClick by rememberUpdatedState(onClick)
    val baseContentColor = resolveMiuixDockedBottomBarItemColor(
        selected = selected,
        selectedColor = selectedColor,
        unselectedColor = unselectedColor
    )
    // 原生 Miuix 指示器使用主色浅底，图标与文字共用主色，不借用次级容器前景。
    val showIndicator = selected && indicatorColor != Color.Transparent && skinIconPath == null
    val iconTint = baseContentColor
    val contentColor by animateColorAsState(
        targetValue = if (isPressed) {
            baseContentColor.copy(alpha = if (selected) 0.62f else 0.54f)
        } else {
            baseContentColor
        },
        label = "${label}_miuix_docked_bottom_bar_color"
    )
    val iconAndText = showIcon && showText
    val textOnly = !showIcon && showText

    Column(
        modifier = Modifier
            .height(resolveMiuixDockedBottomBarItemHeight(skinIconPath != null))
            .weight(1f)
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        isPressed = true
                        try {
                            tryAwaitRelease()
                        } finally {
                            isPressed = false
                        }
                    },
                    onTap = { currentOnClick() }
                )
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = if (iconAndText) Arrangement.Top else Arrangement.Center
    ) {
        if (showIcon) {
            BottomBarReminderBadgeAnchor(
                badgeText = reminderBadgeText,
                modifier = Modifier.then(if (iconAndText) Modifier.padding(top = AppSpacingTokens.Small) else Modifier)
            ) {
                if (skinIconPath != null) {
                    BottomBarSkinIcon(
                        iconPath = skinIconPath,
                        contentDescription = label,
                        selected = selected,
                        size = resolveBottomBarMiuixSkinDockIconSize()
                    )
                } else {
                    val iconGlyph: @Composable () -> Unit = {
                        AppIcon(
                            imageVector = icon,
                            contentDescription = label,
                            tint = iconTint,
                            modifier = Modifier.size(AppSpacingTokens.ExtraLarge + AppSpacingTokens.Micro)
                        )
                    }
                    if (showIndicator) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(indicatorColor)
                                .padding(
                                    horizontal = AppSpacingTokens.Large,
                                    vertical = AppSpacingTokens.ExtraSmall
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            iconGlyph()
                        }
                    } else {
                        iconGlyph()
                    }
                }
            }
        }
        if (showText) {
            AppText(
                text = label,
                color = contentColor,
                textAlign = TextAlign.Center,
                fontSize = if (textOnly) {
                    MaterialTheme.typography.labelMedium.fontSize
                } else {
                    MaterialTheme.typography.labelSmall.fontSize
                },
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                maxLines = 1,
                modifier = Modifier.then(
                    if (iconAndText) {
                        Modifier.padding(bottom = AppSpacingTokens.Small)
                    } else {
                        Modifier.padding(vertical = AppSpacingTokens.Small)
                    }
                ).bottomBarSkinLabelScrim(
                    color = labelScrimColor,
                    alpha = labelScrimAlpha
                )
            )
        }
    }
}

internal data class FloatingBottomBarSelectionColors(
    val selectedContent: Color,
    val unselectedContent: Color,
    val indicatorSurface: Color?,
    val nativeMiuixNavigation: Boolean,
    val themedMiuixSelection: Boolean,
)

@Composable
internal fun rememberFloatingBottomBarSelectionColors(
    glassEnabled: Boolean,
    iconStyle: SharedFloatingBottomBarIconStyle,
    hasSkinDecoration: Boolean = false,
): FloatingBottomBarSelectionColors {
    val nativeNavigationColors = com.android.purebilibili.core.ui.AppInteractionColors.nativeNavigation(
        com.android.purebilibili.core.ui.AppNavigationColorRole.BAR,
    )
    val useNativeMiuixNavigation = com.android.purebilibili.core.ui.isMiuixNonGlassEnabled() && !hasSkinDecoration
    val themedMiuixSelection = LocalAppUiStyle.current == AppUiStyle.MIUIX &&
        !glassEnabled && !hasSkinDecoration
    val themedMd3Selection = LocalAppUiStyle.current == AppUiStyle.MATERIAL3 &&
        !glassEnabled && !hasSkinDecoration
    val nativeSelectionColors = AppInteractionColors.rememberMaterialNavigationSelection()
    val baseSelectedColor = when {
        useNativeMiuixNavigation -> nativeNavigationColors?.selectedContent
            ?: AppSurfaceTokens.onSurface()
        themedMd3Selection -> nativeSelectionColors.contentColor
        else -> AppContentColors.selectionAccent(glassEnabled)
    }
    val baseUnselectedColor = if (!glassEnabled && !themedMiuixSelection && iconStyle == SharedFloatingBottomBarIconStyle.MATERIAL) {
        AppContentColors.secondaryText()
    } else {
        AppContentColors.primaryText()
    }
    val indicatorSurface = when {
        themedMiuixSelection -> AppInteractionColors.miuixNavigationBarIndicatorColor()
        themedMd3Selection -> nativeSelectionColors.backgroundColor
        else -> null
    }
    return FloatingBottomBarSelectionColors(
        selectedContent = baseSelectedColor,
        unselectedContent = baseUnselectedColor,
        indicatorSurface = indicatorSurface,
        nativeMiuixNavigation = useNativeMiuixNavigation,
        themedMiuixSelection = themedMiuixSelection,
    )
}

@Composable
private fun BiliPaiFloatingBottomBar(
    currentItem: BottomNavItem,
    onItemClick: (BottomNavItem) -> Unit,
    modifier: Modifier = Modifier,
    nowPlayingContent: LinkedDockNowPlayingSlot? = null,
    visibleItems: List<BottomNavItem>,
    itemLabels: Map<String, String> = emptyMap(),
    itemColorIndices: Map<String, Int> = emptyMap(),
    dynamicUnreadCount: Int = 0,
    onToggleSidebar: (() -> Unit)?,
    isTablet: Boolean,
    showIcon: Boolean,
    showText: Boolean,
    labelMode: Int,
    blurEnabled: Boolean,
    miuixBackdrop: MiuixBackdrop?,
    containerColor: Color,
    tuning: AndroidNativeBottomBarTuning,
    glassEnabled: Boolean,
    liquidGlassPreset: BottomBarLiquidGlassPreset,
    liquidGlassTuning: LiquidGlassTuning,
    iconStyle: SharedFloatingBottomBarIconStyle = SharedFloatingBottomBarIconStyle.MATERIAL,
    navigationIconCrossScaleEnabled: Boolean = false,
    haptic: (HapticType) -> Unit,
    hazeState: HazeState? = null,
    motionTier: MotionTier = MotionTier.Normal,
    isTransitionRunning: Boolean = false,
    forceLowBlurBudget: Boolean = false,
    bottomBarSearchEnabled: Boolean = false,
    bottomBarSearchInsideDock: Boolean = false,
    bottomBarSearchAutoExpandMode: BottomBarSearchAutoExpandMode =
        BottomBarSearchAutoExpandMode.EXPAND_AT_HOME_TOP,
    bottomBarSearchLayoutMode: BottomBarSearchLayoutMode =
        BottomBarSearchLayoutMode.FULL_DOCK,
    onSearchClick: () -> Unit = {},
    onSearchKeywordSubmit: (String) -> Unit = {},
    bottomBarSearchSuggestionEnabled: Boolean = false,
    searchLaunchKey: Int = 0,
    onSearchLaunchTransitionFinished: (Int) -> Unit = {},
    isFeedScrollInProgress: Boolean = false,
    collapseLinkedDock: Boolean = false,
    indicatorPositionProvider: (() -> Float)? = null,
    isPagerScrollInProgressProvider: () -> Boolean = { false },
    isPagerDraggingProvider: (() -> Boolean)? = null,
    pagerTargetPositionProvider: (() -> Float)? = null,
    isPagerNavigatingProvider: (() -> Boolean)? = null,
    uiSkinDecoration: BottomBarUiSkinDecoration? = null,
    linkedDockPhase: LinkedDockPhase? = null,
    onLinkedDockPhaseChange: ((LinkedDockPhase) -> Unit)? = null,
    isTopLevelDestination: Boolean = true,
    isSearchSelected: Boolean = false,
    mergeOnScrollDownEnabled: Boolean = true,
    compactOnScrollEnabled: Boolean = false,
    animateNowPlayingPresence: Boolean = true,
) {
    var hasHostedNowPlaying by remember { mutableStateOf(nowPlayingContent != null) }
    SideEffect {
        if (nowPlayingContent != null) hasHostedNowPlaying = true
    }
    if (bottomBarSearchEnabled || nowPlayingContent != null || hasHostedNowPlaying || compactOnScrollEnabled) {
        val searchInsideDock = bottomBarSearchEnabled && bottomBarSearchInsideDock
        LinkedBottomDock(
            currentItem = currentItem,
            dockPhase = linkedDockPhase,
            onDockPhaseChange = onLinkedDockPhaseChange,
            isTopLevelDestination = isTopLevelDestination,
            isSearchSelected = isSearchSelected,
            mergeOnScrollDownEnabled = mergeOnScrollDownEnabled,
            compactOnScrollEnabled = compactOnScrollEnabled,
            currentLabel = resolveBottomNavItemLabel(currentItem, itemLabels),
            animateNowPlayingPresence = animateNowPlayingPresence,
            searchEnabled = bottomBarSearchEnabled,
            bottomBarSearchSuggestionEnabled = bottomBarSearchSuggestionEnabled,
            searchInsideDock = searchInsideDock,
            collapseRequested = collapseLinkedDock,
            onSearchClick = onSearchClick,
            onSearchKeywordSubmit = onSearchKeywordSubmit,
            containerColor = containerColor,
            backdrop = miuixBackdrop,
            blurEnabled = blurEnabled,
            hazeState = hazeState,
            glassEnabled = glassEnabled && !forceLowBlurBudget,
            liquidGlassTuning = liquidGlassTuning,
            iconStyle = iconStyle,
            navigationItemCount = visibleItems.size +
                (if (isTablet && onToggleSidebar != null) 1 else 0) +
                (if (searchInsideDock) 1 else 0),
            navigationLabelMode = labelMode,
            navigationMinEdgePadding = tuning.outerHorizontalPaddingDp.dp,
            hasUiSkinDecoration = uiSkinDecoration != null,
            uiSkinDecoration = uiSkinDecoration,
            visibleItems = visibleItems,
            nowPlayingContent = nowPlayingContent,
            modifier = modifier,
            navigationContent = { allocatedWidth, onInlineSearchClick ->
                BiliPaiFloatingBottomBarChrome(
                    currentItem = currentItem,
                    onItemClick = onItemClick,
                    modifier = Modifier,
                    visibleItems = visibleItems,
                    itemLabels = itemLabels,
                    itemColorIndices = itemColorIndices,
                    dynamicUnreadCount = dynamicUnreadCount,
                    onToggleSidebar = onToggleSidebar,
                    onInlineSearchClick = onInlineSearchClick,
                    isSearchSelected = isSearchSelected,
                    isTablet = isTablet,
                    showIcon = showIcon,
                    showText = showText,
                    labelMode = labelMode,
                    blurEnabled = blurEnabled,
                    miuixBackdrop = miuixBackdrop,
                    containerColor = containerColor,
                    tuning = tuning,
                    glassEnabled = glassEnabled,
                    liquidGlassPreset = liquidGlassPreset,
                    liquidGlassTuning = liquidGlassTuning,
                    iconStyle = iconStyle,
                    navigationIconCrossScaleEnabled = navigationIconCrossScaleEnabled,
                    haptic = haptic,
                    hazeState = hazeState,
                    motionTier = motionTier,
                    isTransitionRunning = isTransitionRunning,
                    forceLowBlurBudget = forceLowBlurBudget,
                    bottomBarSearchEnabled = false,
                    bottomBarSearchAutoExpandMode = bottomBarSearchAutoExpandMode,
                    bottomBarSearchLayoutMode = bottomBarSearchLayoutMode,
                    onSearchClick = onSearchClick,
                    onSearchKeywordSubmit = onSearchKeywordSubmit,
                    bottomBarSearchSuggestionEnabled = bottomBarSearchSuggestionEnabled,
                    searchLaunchKey = searchLaunchKey,
                    onSearchLaunchTransitionFinished = onSearchLaunchTransitionFinished,
                    isFeedScrollInProgress = isFeedScrollInProgress,
                    indicatorPositionProvider = indicatorPositionProvider,
                    isPagerScrollInProgressProvider = isPagerScrollInProgressProvider,
                    isPagerDraggingProvider = isPagerDraggingProvider,
                    pagerTargetPositionProvider = pagerTargetPositionProvider,
                    isPagerNavigatingProvider = isPagerNavigatingProvider,
                    uiSkinDecoration = uiSkinDecoration,
                    embeddedDockWidth = allocatedWidth,
                )
            },
        )
    } else {
        BiliPaiFloatingBottomBarChrome(
            currentItem = currentItem,
            onItemClick = onItemClick,
            modifier = modifier,
            visibleItems = visibleItems,
            itemLabels = itemLabels,
            itemColorIndices = itemColorIndices,
            dynamicUnreadCount = dynamicUnreadCount,
            onToggleSidebar = onToggleSidebar,
            isTablet = isTablet,
            showIcon = showIcon,
            showText = showText,
            labelMode = labelMode,
            blurEnabled = blurEnabled,
            miuixBackdrop = miuixBackdrop,
            containerColor = containerColor,
            tuning = tuning,
            glassEnabled = glassEnabled,
            liquidGlassPreset = liquidGlassPreset,
            liquidGlassTuning = liquidGlassTuning,
            iconStyle = iconStyle,
            navigationIconCrossScaleEnabled = navigationIconCrossScaleEnabled,
            haptic = haptic,
            hazeState = hazeState,
            motionTier = motionTier,
            isTransitionRunning = isTransitionRunning,
            forceLowBlurBudget = forceLowBlurBudget,
            bottomBarSearchEnabled = bottomBarSearchEnabled,
            bottomBarSearchAutoExpandMode = bottomBarSearchAutoExpandMode,
            bottomBarSearchLayoutMode = bottomBarSearchLayoutMode,
            onSearchClick = onSearchClick,
            onSearchKeywordSubmit = onSearchKeywordSubmit,
            searchLaunchKey = searchLaunchKey,
            onSearchLaunchTransitionFinished = onSearchLaunchTransitionFinished,
            isFeedScrollInProgress = isFeedScrollInProgress,
            indicatorPositionProvider = indicatorPositionProvider,
            isPagerScrollInProgressProvider = isPagerScrollInProgressProvider,
            isPagerDraggingProvider = isPagerDraggingProvider,
            pagerTargetPositionProvider = pagerTargetPositionProvider,
            isPagerNavigatingProvider = isPagerNavigatingProvider,
            uiSkinDecoration = uiSkinDecoration,
        )
    }
}

@Composable
private fun BiliPaiFloatingBottomBarChrome(
    currentItem: BottomNavItem,
    onItemClick: (BottomNavItem) -> Unit,
    modifier: Modifier = Modifier,
    embeddedDockWidth: Dp? = null,
    visibleItems: List<BottomNavItem>,
    itemLabels: Map<String, String> = emptyMap(),
    itemColorIndices: Map<String, Int> = emptyMap(),
    dynamicUnreadCount: Int = 0,
    onToggleSidebar: (() -> Unit)?,
    onInlineSearchClick: (() -> Unit)? = null,
    isSearchSelected: Boolean = false,
    isTablet: Boolean,
    showIcon: Boolean,
    showText: Boolean,
    labelMode: Int,
    blurEnabled: Boolean,
    miuixBackdrop: MiuixBackdrop?,
    containerColor: Color,
    tuning: AndroidNativeBottomBarTuning,
    glassEnabled: Boolean,
    liquidGlassPreset: BottomBarLiquidGlassPreset,
    liquidGlassTuning: LiquidGlassTuning,
    iconStyle: SharedFloatingBottomBarIconStyle = SharedFloatingBottomBarIconStyle.MATERIAL,
    navigationIconCrossScaleEnabled: Boolean = false,
    haptic: (HapticType) -> Unit,
    hazeState: HazeState? = null,
    motionTier: MotionTier = MotionTier.Normal,
    isTransitionRunning: Boolean = false,
    forceLowBlurBudget: Boolean = false,
    bottomBarSearchEnabled: Boolean = false,
    bottomBarSearchAutoExpandMode: BottomBarSearchAutoExpandMode =
        BottomBarSearchAutoExpandMode.EXPAND_AT_HOME_TOP,
    bottomBarSearchLayoutMode: BottomBarSearchLayoutMode =
        BottomBarSearchLayoutMode.FULL_DOCK,
    onSearchClick: () -> Unit = {},
    onSearchKeywordSubmit: (String) -> Unit = {},
    bottomBarSearchSuggestionEnabled: Boolean = false,
    searchLaunchKey: Int = 0,
    onSearchLaunchTransitionFinished: (Int) -> Unit = {},
    isFeedScrollInProgress: Boolean = false,
    indicatorPositionProvider: (() -> Float)? = null,
    isPagerScrollInProgressProvider: () -> Boolean = { false },
    isPagerDraggingProvider: (() -> Boolean)? = null,
    pagerTargetPositionProvider: (() -> Float)? = null,
    isPagerNavigatingProvider: (() -> Boolean)? = null,
    uiSkinDecoration: BottomBarUiSkinDecoration? = null
) {
    // BiliPai 对齐：材质/动效由 FloatingBottomBar 三层结构承担；
    // 本函数仅编排 BiliPai 特性（search / skin / badge / tablet sidebar）。
    val suggestionConfig = LocalBottomBarSuggestionConfig.current
    val isDarkTheme = resolveBottomBarDarkTheme(AppSurfaceTokens.background())
    val effectiveGlassEnabled = shouldRenderBottomBarLiquidGlassEffects(
        glassEnabled = glassEnabled,
        forceLowBlurBudget = forceLowBlurBudget,
    )
    val biliPaiContainerColor = resolveBiliPaiBottomBarShellColor(
        containerColor = containerColor,
        liquidGlassEnabled = effectiveGlassEnabled,
        darkTheme = isDarkTheme,
        liquidGlassTuning = liquidGlassTuning
    )
    val hasSidebarToggle = isTablet && onToggleSidebar != null
    val hasInlineSearch = onInlineSearchClick != null
    val sidebarToggleIndex = if (hasSidebarToggle) visibleItems.size else -1
    val inlineSearchIndex = if (hasInlineSearch) visibleItems.size + (if (hasSidebarToggle) 1 else 0) else -1
    val allItems = remember(visibleItems, hasSidebarToggle, hasInlineSearch) {
        buildList {
            addAll(visibleItems)
            if (hasSidebarToggle) add(null)
            if (hasInlineSearch) add(null)
        }
    }
    val selectedIndex = when {
        isSearchSelected && hasInlineSearch -> inlineSearchIndex
        else -> visibleItems.indexOf(currentItem).coerceAtLeast(0)
    }
    val isValidSelection = (isSearchSelected && hasInlineSearch) || (currentItem in visibleItems)
    val selection = rememberFloatingBottomBarSelectionColors(
        glassEnabled = effectiveGlassEnabled,
        iconStyle = iconStyle,
        hasSkinDecoration = uiSkinDecoration != null,
    )
    val useNativeMiuixNavigation = selection.nativeMiuixNavigation
    val themedMiuixSelection = selection.themedMiuixSelection
    val baseSelectedColor = selection.selectedContent
    val baseUnselectedColor = selection.unselectedContent
    val sampledFloatingTailLum by com.android.purebilibili.core.plugin.skin.rememberSkinRegionLuminance(
        filePath = uiSkinDecoration?.bottomTrimImagePath,
        topFraction = 0.35f,
        bottomFraction = 1f,
    )
    val skinContentColors = resolveBottomBarSkinContentColors(
        selectedColor = uiSkinDecoration?.bottomSelectedTint
            ?.takeUnless { it == Color.Unspecified }
            ?: baseSelectedColor,
        unselectedColor = uiSkinDecoration?.bottomUnselectedTint
            ?.takeUnless { it == Color.Unspecified }
            ?: baseUnselectedColor,
        skinTrimTint = resolveEffectiveSkinBackdropReferenceColor(
            skinTrimTint = uiSkinDecoration?.bottomTrimTint,
            sampledTailLuminance = sampledFloatingTailLum,
        )
    )
    val readableContentColor = AppContentColors.primaryText()
    // Keep the moving capsule's captured glyphs in the selected theme/skin color.
    val selectedColor = skinContentColors.selectedColor
    val unselectedColor = if (uiSkinDecoration != null) {
        skinContentColors.unselectedColor
    } else {
        lerpColor(
            skinContentColors.unselectedColor,
            readableContentColor,
            if (themedMiuixSelection) 0f else liquidGlassTuning.contentReadabilityBoost,
        ).copy(alpha = 1f)
    }
    val totalItems = allItems.size.coerceAtLeast(1)

    var searchExpansionOverride by remember {
        mutableStateOf(BottomBarSearchExpansionOverride.FOLLOW_AUTO)
    }
    var searchQuery by remember { mutableStateOf("") }
    val searchLaunchMorphSpec = remember { resolveBottomBarSearchLaunchMorphSpec() }
    val searchEnabled = resolveBottomBarSearchEnabledForItem(
        currentItem = currentItem,
        bottomBarSearchEnabled = bottomBarSearchEnabled
    )
    val searchLayoutReserved = shouldReserveBottomBarSearchLayout(
        bottomBarSearchEnabled = bottomBarSearchEnabled
    )
    val inlineSuggestionSearch =
        bottomBarSearchSuggestionEnabled && searchEnabled && currentItem == BottomNavItem.HOME
    val homeScrollOffset = LocalHomeScrollOffset.current
    val isPastSearchAutoExpandTopThreshold by remember(homeScrollOffset) {
        derivedStateOf {
            homeScrollOffset.floatValue > BottomBarSearchTopThresholdPx
        }
    }
    val shouldAutoExpandSearch by remember(
        searchEnabled,
        currentItem,
        bottomBarSearchAutoExpandMode,
        isPastSearchAutoExpandTopThreshold
    ) {
        derivedStateOf {
            shouldAutoExpandBottomBarSearchAtThreshold(
                currentItem = currentItem,
                bottomBarSearchEnabled = searchEnabled,
                autoExpandMode = bottomBarSearchAutoExpandMode,
                isPastTopThreshold = isPastSearchAutoExpandTopThreshold
            )
        }
    }
    val effectiveSearchExpanded = resolveEffectiveBottomBarSearchExpanded(
        currentItem = currentItem,
        bottomBarSearchEnabled = searchEnabled,
        shouldAutoExpand = shouldAutoExpandSearch,
        expansionOverride = searchExpansionOverride
    )
    LaunchedEffect(effectiveSearchExpanded) {
        if (!effectiveSearchExpanded) {
            searchQuery = ""
        }
    }
    LaunchedEffect(
        currentItem,
        searchEnabled,
        shouldAutoExpandSearch,
        isPastSearchAutoExpandTopThreshold
    ) {
        val shouldResetSearchOverride = shouldResetBottomBarSearchExpansionOverride(
            currentItem = currentItem,
            bottomBarSearchEnabled = searchEnabled,
            shouldAutoExpand = shouldAutoExpandSearch,
            isPastTopThreshold = isPastSearchAutoExpandTopThreshold,
            inlineSuggestionActive = inlineSuggestionSearch
        )
        if (shouldResetSearchOverride) {
            searchExpansionOverride = BottomBarSearchExpansionOverride.FOLLOW_AUTO
        }
    }
    LaunchedEffect(searchLaunchKey) {
        if (searchLaunchKey <= 0 || !searchEnabled) return@LaunchedEffect
        delay(searchLaunchMorphSpec.expandDurationMillis.toLong())
        onSearchLaunchTransitionFinished(searchLaunchKey)
        delay(searchLaunchMorphSpec.postHandoffResetDelayMillis)
    }

    val floatingMode = when {
        effectiveGlassEnabled && miuixBackdrop != null -> FloatingBottomBarMode.LiquidGlass
        blurEnabled && miuixBackdrop != null -> FloatingBottomBarMode.Blur
        else -> FloatingBottomBarMode.None
    }
    val usePlainMiuixFloatingBar = shouldUsePlainMiuixFloatingBar(
        glassEnabled = effectiveGlassEnabled,
        blurEnabled = blurEnabled,
    )
    val floatingContainerColor = resolveBiliPaiFloatingContainerColor(
        defaultColor = biliPaiContainerColor,
        usePlainMiuixFloatingBar = usePlainMiuixFloatingBar,
        mode = floatingMode,
        hasUiSkinDecoration = uiSkinDecoration != null,
    )
    val hasIllustratedSkinIcons = uiSkinDecoration?.bottomBarIconPaths?.isNotEmpty() == true
    val themedIndicatorContainerColor = when {
        hasIllustratedSkinIcons -> if (isDarkTheme) {
            OpticalContrastPalette.Highlight.copy(alpha = 0.08f)
        } else {
            OpticalContrastPalette.Highlight.copy(alpha = 0.34f)
        }
        else -> selection.indicatorSurface
    }
    val floatingColors = FloatingBottomBarColors(
        containerColor = floatingContainerColor,
        indicatorColor = selectedColor,
        contentColor = unselectedColor,
        activeContentColor = selectedColor
    )

    fun handleBottomBarItemClick(index: Int, item: BottomNavItem) {
        val searchOverride = resolveBottomBarSearchExpansionOverrideOnNavItemClick(
            currentItem = currentItem,
            clickedItem = item,
            bottomBarSearchEnabled = searchEnabled,
            effectiveSearchExpanded = effectiveSearchExpanded
        )
        if (searchOverride != null) {
            haptic(HapticType.LIGHT)
            searchExpansionOverride = searchOverride
        } else {
            performMaterialBottomBarTap(
                haptic = haptic,
                onClick = { onItemClick(item) }
            )
        }
    }

    fun handleBottomBarSidebarClick() {
        if (onToggleSidebar != null) {
            performMaterialBottomBarTap(
                haptic = haptic,
                onClick = onToggleSidebar
            )
        }
    }

    fun handleSelected(index: Int) {
        when {
            index in visibleItems.indices -> {
                val item = visibleItems[index]
                val searchOverride = resolveBottomBarSearchExpansionOverrideOnNavItemClick(
                    currentItem = currentItem,
                    clickedItem = item,
                    bottomBarSearchEnabled = searchEnabled,
                    effectiveSearchExpanded = effectiveSearchExpanded
                )
                if (searchOverride != null) {
                    searchExpansionOverride = searchOverride
                } else {
                    onItemClick(item)
                }
            }
            hasSidebarToggle && index == sidebarToggleIndex -> onToggleSidebar?.invoke()
            hasInlineSearch && index == inlineSearchIndex -> onInlineSearchClick?.invoke()
        }
    }

    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.BottomCenter,
    ) {
        val chromeContent: @Composable BoxScope.(Dp) -> Unit = { containerWidth ->
            val searchLayoutState = rememberBiliPaiBottomBarSearchLayoutState(
                containerWidth = containerWidth,
                itemCount = totalItems,
                minEdgePadding = tuning.outerHorizontalPaddingDp.dp,
                searchEnabled = searchLayoutReserved,
                searchExpanded = effectiveSearchExpanded,
                labelMode = labelMode,
                searchLayoutMode = bottomBarSearchLayoutMode,
                forceExpandedSearchWidth = inlineSuggestionSearch,
                hasUiSkinDecoration = uiSkinDecoration != null,
                fillAllocatedDockWidth = embeddedDockWidth != null,
                nativeMiuixNavigation = useNativeMiuixNavigation,
                glassMotionEnabled = effectiveGlassEnabled,
            )
            val compactSearchLayout =
                bottomBarSearchLayoutMode == BottomBarSearchLayoutMode.HOME_AND_SEARCH
            val visualSearchExpanded = resolveBottomBarInlineSearchFieldExpanded(
                layoutAwareExpanded = resolveBiliPaiBottomBarSearchFieldExpanded(
                    searchExpanded = effectiveSearchExpanded,
                    searchLayoutMode = bottomBarSearchLayoutMode
                ),
                inlineSuggestionActive = inlineSuggestionSearch,
                effectiveExpanded = effectiveSearchExpanded,
            )
            // 联想门控用真实输入展开态；胶囊视觉仍用 visualSearchExpanded，保持 FULL_DOCK 外形不变。
            val suggestionExpanded = resolveBottomBarSuggestionGateExpanded(
                effectiveExpanded = effectiveSearchExpanded,
                searchLayoutMode = bottomBarSearchLayoutMode,
            )
            val animatedDockContentAlpha = animateFloatAsState(
                targetValue = if (compactSearchLayout && effectiveSearchExpanded) 0f else 1f,
                animationSpec = bottomBarContentVisibilityMotionSpec(),
                label = "bottomBarDockContentAlpha"
            )
            val animatedCompactHomeAlpha = animateFloatAsState(
                targetValue = if (compactSearchLayout && effectiveSearchExpanded) 1f else 0f,
                animationSpec = bottomBarContentVisibilityMotionSpec(),
                label = "bottomBarCompactHomeAlpha"
            )
            // 非玻璃路径没有独立的采样/导出层遮蔽交叉淡化；两套推荐内容同时存在时，
            // 大号首页图标会直接压到原 Dock 的“推荐”文字上。关闭玻璃时改为原子切换。
            val useImmediatePlainHomeSwap = !effectiveGlassEnabled &&
                compactSearchLayout && effectiveSearchExpanded
            val dockContentAlpha = remember(useImmediatePlainHomeSwap, animatedDockContentAlpha) {
                derivedStateOf { if (useImmediatePlainHomeSwap) 0f else animatedDockContentAlpha.value }
            }
            val compactHomeAlpha = remember(useImmediatePlainHomeSwap, animatedCompactHomeAlpha) {
                derivedStateOf { if (useImmediatePlainHomeSwap) 1f else animatedCompactHomeAlpha.value }
            }
            // Composition observes only membership changes; layers consume every alpha frame.
            val shouldComposeDockContent by remember(dockContentAlpha, effectiveSearchExpanded) {
                derivedStateOf {
                    shouldComposeBottomBarDockContent(dockContentAlpha.value, effectiveSearchExpanded)
                }
            }
            val shouldComposeCompactHome by remember(compactHomeAlpha) {
                derivedStateOf { compactHomeAlpha.value > BottomBarTransientAlphaThreshold }
            }
            val compactHomeIconSize = resolveBiliPaiExpandedHomeIconSize()
            val compactHomeIconScale = resolveBiliPaiExpandedHomeIconScale()
            val selectedIndexForBar = if (isValidSelection) selectedIndex else selectedIndex
            // Keep the selection provider stable. BiliPai derives a plain Int from currentItem,
            // so passing `{ selectedIndexForBar }` would replace the
            // lambda/state identity on every tab change while FloatingBottomBar's long-lived
            // snapshotFlow still observes the previous state. Keep stable providers at this
            // integration boundary and let their State values follow recomposition instead.
            val selectedIndexForBarState = rememberUpdatedState(selectedIndexForBar)
            val handleSelectedState = rememberUpdatedState<(Int) -> Unit>(
                newValue = { index -> handleSelected(index) }
            )
            val floatingSelectedIndex = remember(selectedIndexForBarState) {
                { selectedIndexForBarState.value }
            }
            val floatingOnSelected = remember(selectedIndexForBarState, handleSelectedState) {
                { index: Int ->
                    // External page/tap synchronization only animates the indicator. User drag
                    // is the path that needs to submit a new selection.
                    if (index != selectedIndexForBarState.value) {
                        handleSelectedState.value(index)
                    }
                }
            }
            val floatingOnReselected = remember(selectedIndexForBarState, handleSelectedState) {
                { handleSelectedState.value(selectedIndexForBarState.value) }
            }

            Row(
                modifier = Modifier
                    .bottomBarAnimatedSize(height = searchLayoutState.shellHeight)
                    .align(Alignment.Center),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .bottomBarAnimatedSize(
                            width = searchLayoutState.dockWidth,
                            height = searchLayoutState.dockHeight,
                        )
                        // Allow reminder badges to paint slightly outside the dock band.
                        .graphicsLayer { clip = false }
                ) {
                    // 装扮饰面注入到胶囊外壳内部（位于玻璃 backdrop 模糊层之上、图标与文字之下），
                    // 避免外层 drawBackdrop 实心覆盖底部导致开启液态玻璃时 tail_bg 完全消失。
                    val skinShellOverlay: (@Composable BoxScope.() -> Unit)? = if (uiSkinDecoration != null) {
                        {
                            BottomBarSkinDecorativeTrim(
                                decoration = uiSkinDecoration,
                                modifier = Modifier.matchParentSize(),
                                clipShape = null,
                                isFloating = true,
                                liquidGlassEnabled = floatingMode == FloatingBottomBarMode.LiquidGlass,
                                blurEnabled = floatingMode == FloatingBottomBarMode.Blur,
                            )
                        }
                    } else null
                    if (shouldComposeDockContent) {
                        val dockModifier = Modifier
                            .bottomBarAnimatedSize(
                                width = searchLayoutState.dockWidth,
                                height = searchLayoutState.dockHeight,
                            )
                            .graphicsLayer {
                                alpha = dockContentAlpha.value
                                clip = false
                            }
                        val dockContent: @Composable RowScope.() -> Unit = {
                            visibleItems.forEachIndexed { index, item ->
                                val label = resolveBottomNavItemLabel(item, itemLabels)
                                val routeSelected = !isSearchSelected && index == selectedIndexForBar
                                // 矢量图标允许在液态玻璃隐藏捕获层提前渲染选中态以配合透镜滑入染色；
                                // 装扮插画 PNG 前后造型迥异（如角色头与皇冠），必须严格绑定真实选中项，防止滑动/折射时串图跳变。
                                val vectorSelected = routeSelected ||
                                    LocalFloatingBottomBarActiveContent.current
                                val skinIconPath = uiSkinDecoration?.iconPathFor(
                                    item,
                                    selected = routeSelected,
                                    visibleItems = visibleItems,
                                )
                                val effectiveSelected = if (skinIconPath != null) routeSelected else vectorSelected
                                val reminderBadgeText = formatBottomBarDynamicReminderBadge(
                                    if (shouldShowBottomBarDynamicReminderBadge(item, dynamicUnreadCount)) {
                                        dynamicUnreadCount
                                    } else {
                                        0
                                    }
                                )
                                FloatingBottomBarItem(
                                    onClick = { handleBottomBarItemClick(index, item) },
                                    selected = routeSelected,
                                    itemIndex = index,
                                    iconCrossScaleEnabled = navigationIconCrossScaleEnabled && skinIconPath == null,
                                ) {
                                    FloatingBottomBarTabVisual(
                                        item = item,
                                        label = label,
                                        selected = effectiveSelected,
                                        showIcon = showIcon,
                                        showText = showText,
                                        iconStyle = iconStyle,
                                        skinIconPath = skinIconPath,
                                        dynamicUnreadCount = dynamicUnreadCount,
                                        labelScrimColor = skinContentColors.labelScrimColor,
                                        labelScrimAlpha = skinContentColors.labelScrimAlpha,
                                        hasSkinArtwork = !uiSkinDecoration?.bottomTrimImagePath.isNullOrBlank(),
                                        reminderBadgeText = reminderBadgeText
                                    )
                                }
                            }

                            if (hasSidebarToggle) {
                                val sidebarLabel = stringResource(R.string.sidebar_toggle)
                                FloatingBottomBarItem(
                                    onClick = ::handleBottomBarSidebarClick,
                                    selected = false,
                                    itemIndex = sidebarToggleIndex,
                                    iconCrossScaleEnabled = navigationIconCrossScaleEnabled,
                                ) {
                                    FloatingBottomBarTabVisual(
                                        item = null,
                                        label = sidebarLabel,
                                        selected = LocalFloatingBottomBarActiveContent.current,
                                        showIcon = showIcon,
                                        showText = showText,
                                        iconStyle = iconStyle,
                                        skinIconPath = null,
                                        dynamicUnreadCount = 0,
                                        labelScrimColor = skinContentColors.labelScrimColor,
                                        labelScrimAlpha = skinContentColors.labelScrimAlpha,
                                        hasSkinArtwork = !uiSkinDecoration?.bottomTrimImagePath.isNullOrBlank(),
                                        reminderBadgeText = null
                                    )
                                }
                            }

                            if (hasInlineSearch && onInlineSearchClick != null) {
                                val inlineSearchIcon = com.android.purebilibili.core.ui.rememberAppPhosphorIconOrNull("Search")
                                    ?: if (iconStyle == SharedFloatingBottomBarIconStyle.MIUIX) {
                                        MiuixIcons.Symbol.Search.toCachedImageVector()
                                    } else {
                                        Icons.Outlined.Search
                                    }
                                FloatingBottomBarItem(
                                    onClick = onInlineSearchClick,
                                    selected = isSearchSelected,
                                    itemIndex = inlineSearchIndex,
                                    iconCrossScaleEnabled = navigationIconCrossScaleEnabled,
                                ) {
                                    FloatingBottomBarTabVisual(
                                        item = null,
                                        label = stringResource(R.string.common_search),
                                        selected = isSearchSelected || LocalFloatingBottomBarActiveContent.current,
                                        showIcon = showIcon,
                                        showText = showText,
                                        iconStyle = iconStyle,
                                        skinIconPath = null,
                                        dynamicUnreadCount = 0,
                                        labelScrimColor = skinContentColors.labelScrimColor,
                                        labelScrimAlpha = skinContentColors.labelScrimAlpha,
                                        hasSkinArtwork = !uiSkinDecoration?.bottomTrimImagePath.isNullOrBlank(),
                                        reminderBadgeText = null,
                                        customIcon = inlineSearchIcon,
                                    )
                                }
                            }
                        }
                        if (usePlainMiuixFloatingBar) {
                            PlainMiuixFloatingBottomBar(
                                selectedIndex = selectedIndexForBar,
                                onSelected = floatingOnSelected,
                                onReselected = floatingOnReselected,
                                tabsCount = totalItems,
                                modifier = dockModifier,
                                colors = floatingColors,
                                indicatorContainerColor = themedIndicatorContainerColor
                                    ?: floatingColors.indicatorColor.copy(alpha = 0.14f),
                                shellOverlay = skinShellOverlay,
                                content = dockContent,
                            )
                        } else {
                            BottomBarDockHeightContent(searchLayoutState.dockHeight) { dockHeight ->
                                val contentHorizontalPadding = when {
                                    floatingMode == FloatingBottomBarMode.LiquidGlass ->
                                        com.android.purebilibili.core.ui.resolveLiquidGlassIndicatorHorizontalInsetDp(
                                            requestedInsetDp = 12f,
                                            liquidGlassEnabled = true,
                                        ).dp
                                    iconStyle == SharedFloatingBottomBarIconStyle.MIUIX ->
                                        resolveFloatingDockRestIndicatorVerticalInsetDp(dockHeight.value).dp
                                    else -> 12.dp
                                }
                                FloatingBottomBar(
                                    selectedIndex = floatingSelectedIndex,
                                    onSelected = floatingOnSelected,
                                    onReselected = floatingOnReselected,
                                    backdrop = miuixBackdrop,
                                    tabsCount = totalItems,
                                    modifier = dockModifier,
                                    mode = floatingMode,
                                    contentHorizontalPadding = contentHorizontalPadding,
                                    colors = floatingColors,
                                    indicatorIdleSurfaceColorOverride = themedIndicatorContainerColor,
                                    shellHeight = dockHeight,
                                    indicatorHeight = resolveBiliPaiBottomBarIndicatorHeight(dockHeight),
                                    minimumIndicatorWidth = searchLayoutState.minimumIndicatorWidth,
                                    // Derive the inset capsule from the current dock height;
                                    // reserving search width must not independently flatten it.
                                    proportionalIndicatorReferenceWidth = null,
                                    indicatorPositionProvider = if (isSearchSelected) null else indicatorPositionProvider,
                                    externalPagerMotionEffectsEnabled = !isSearchSelected && indicatorPositionProvider != null,
                                    isScrollInProgressProvider = isPagerScrollInProgressProvider,
                                    isPagerDraggingProvider = isPagerDraggingProvider,
                                    pagerTargetPositionProvider = pagerTargetPositionProvider,
                                    isPagerNavigatingProvider = isPagerNavigatingProvider,
                                    liquidGlassTuning = liquidGlassTuning,
                                    shellOverlay = skinShellOverlay,
                                ) {
                                    dockContent()
                                }
                            }
                        }
                    }

                    if (searchEnabled && compactSearchLayout &&
                        shouldComposeCompactHome
                    ) {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .graphicsLayer { alpha = compactHomeAlpha.value }
                                .then(
                                    if (effectiveSearchExpanded) {
                                        Modifier.clickable(
                                            interactionSource = remember {
                                                MutableInteractionSource()
                                            },
                                            indication = null
                                        ) {
                                            val searchOverride =
                                                resolveBottomBarSearchExpansionOverrideOnNavItemClick(
                                                    currentItem = currentItem,
                                                    clickedItem = BottomNavItem.HOME,
                                                    bottomBarSearchEnabled = searchEnabled,
                                                    effectiveSearchExpanded = effectiveSearchExpanded
                                                )
                                            if (searchOverride != null) {
                                                haptic(HapticType.LIGHT)
                                                searchExpansionOverride = searchOverride
                                            } else {
                                                performMaterialBottomBarTap(
                                                    haptic = haptic,
                                                    onClick = { onItemClick(BottomNavItem.HOME) }
                                                )
                                            }
                                        }
                                    } else {
                                        Modifier
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            val homeSkinIconPath = uiSkinDecoration?.iconPathFor(
                                BottomNavItem.HOME,
                                selected = currentItem == BottomNavItem.HOME,
                                visibleItems = visibleItems,
                            )
                            if (homeSkinIconPath != null) {
                                BottomBarSkinIcon(
                                    iconPath = homeSkinIconPath,
                                    contentDescription = null,
                                    selected = currentItem == BottomNavItem.HOME,
                                    size = resolveBottomBarCompactSkinHomeIconSize(),
                                    modifier = Modifier.graphicsLayer {
                                        scaleX = compactHomeIconScale
                                        scaleY = compactHomeIconScale
                                    }
                                )
                            } else {
                                AppIcon(
                                    imageVector = if (iconStyle == SharedFloatingBottomBarIconStyle.MIUIX) {
                                        resolveHomeNavigationBarIcon(
                                            item = BottomNavItem.HOME,
                                            selected = currentItem == BottomNavItem.HOME
                                        )
                                    } else {
                                        resolveMaterialBottomBarIcon(
                                            item = BottomNavItem.HOME,
                                            selected = currentItem == BottomNavItem.HOME
                                        )
                                    },
                                    contentDescription = null,
                                    tint = if (currentItem == BottomNavItem.HOME) {
                                        selectedColor
                                    } else {
                                        unselectedColor
                                    },
                                    modifier = Modifier
                                        .size(compactHomeIconSize)
                                        .graphicsLayer {
                                            scaleX = compactHomeIconScale
                                            scaleY = compactHomeIconScale
                                        }
                                )
                            }
                        }
                    }
                }

                BiliPaiBottomBarSearchSlot(
                    visible = searchLayoutReserved,
                    layoutState = searchLayoutState,
                    expanded = visualSearchExpanded,
                    suggestionExpanded = suggestionExpanded,
                    searchLayoutMode = bottomBarSearchLayoutMode,
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    onCompactClick = {
                        Logger.w(BOTTOM_SUGGEST_DIAG_TAG) {
                            "stage=click, enabled=$bottomBarSearchSuggestionEnabled, " +
                                "inline=$inlineSuggestionSearch, " +
                                "effExpanded=$effectiveSearchExpanded, " +
                                "mode=$bottomBarSearchLayoutMode"
                        }
                        val suggestionOverride =
                            resolveBottomBarSearchExpansionOverrideOnSuggestionClick(
                                suggestionEnabled = bottomBarSearchSuggestionEnabled,
                                currentItem = currentItem,
                                searchEnabled = searchEnabled,
                            )
                        val searchOverride = suggestionOverride
                            ?: resolveBottomBarSearchExpansionOverrideOnSearchClick(
                                currentItem = currentItem,
                                bottomBarSearchEnabled = searchEnabled,
                                effectiveSearchExpanded = effectiveSearchExpanded,
                                searchLayoutMode = bottomBarSearchLayoutMode
                            )
                        if (searchOverride != null) {
                            searchExpansionOverride = searchOverride
                        } else {
                            onSearchClick()
                        }
                    },
                    onSubmit = {
                        val keyword = searchQuery.trim()
                        searchQuery = ""
                        if (keyword.isEmpty()) {
                            // 联想模式下空词提交只收起内联胶囊，不再跳搜索页。
                            if (inlineSuggestionSearch) {
                                searchExpansionOverride =
                                    BottomBarSearchExpansionOverride.COLLAPSED
                            } else {
                                onSearchClick()
                            }
                        } else {
                            onSearchKeywordSubmit(keyword)
                            resolveBottomBarSearchExpansionOverrideAfterSubmit(
                                hasKeyword = true
                            )?.let { searchExpansionOverride = it }
                        }
                    },
                    suggestionEnabled = bottomBarSearchSuggestionEnabled,
                    onSuggestionSubmit = { suggestion ->
                        searchQuery = ""
                        suggestionConfig.onSuggestionClick(suggestion)
                        resolveBottomBarSearchExpansionOverrideAfterSubmit(
                            hasKeyword = true
                        )?.let { searchExpansionOverride = it }
                    },
                    shape = resolveSharedBottomBarCapsuleShape(),
                    miuixBackdrop = miuixBackdrop,
                    containerColor = if (usePlainMiuixFloatingBar) {
                        biliPaiContainerColor.copy(alpha = 1f)
                    } else {
                        biliPaiContainerColor
                    },
                    blurEnabled = blurEnabled,
                    glassEnabled = effectiveGlassEnabled,
                    blurRadius = tuning.shellBlurRadiusDp.dp,
                    hazeState = hazeState,
                    motionTier = motionTier,
                    isTransitionRunning = isTransitionRunning,
                    forceLowBlurBudget = forceLowBlurBudget,
                    contentColor = unselectedColor,
                    accentColor = selectedColor,
                    haptic = haptic,
                    liquidGlassPreset = liquidGlassPreset,
                    isScrolling = isFeedScrollInProgress,
                    materialScrollProgress = 0f,
                    materialMotionProgress = 0f,
                    materialPressProgress = 0f,
                    liquidGlassTuning = liquidGlassTuning,
                    iconStyle = iconStyle
                )
            }
        }
        if (embeddedDockWidth != null) {
            // 合并底栏已分配导航行宽度；只在独立底栏中通过约束取得窗口宽度。
            Box(Modifier.fillMaxWidth()) { chromeContent(embeddedDockWidth) }
        } else {
            BoxWithConstraints(
                Modifier.fillMaxWidth().padding(
                    bottom = AppSpacingTokens.ExtraLarge +
                        WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
                ),
            ) {
                chromeContent(maxWidth)
            }
        }
    }
}

/**
 * FloatingBottomBar 槽内的 Tab 视觉内容：图标 + 文案 + 角标。
 * 内容色优先读 [LocalFloatingBottomBarContentColor]（BiliPai 契约）。
 */
@Composable
private fun ColumnScope.FloatingBottomBarTabVisual(
    item: BottomNavItem?,
    label: String,
    selected: Boolean,
    showIcon: Boolean,
    showText: Boolean,
    iconStyle: SharedFloatingBottomBarIconStyle,
    skinIconPath: String?,
    dynamicUnreadCount: Int,
    labelScrimColor: Color,
    labelScrimAlpha: Float,
    hasSkinArtwork: Boolean,
    reminderBadgeText: String?,
    customIcon: ImageVector? = null,
) {
    val localColor = LocalFloatingBottomBarContentColor.current
    val selectedContentColor = LocalFloatingBottomBarSelectedContentColor.current
    val contentColor = when {
        selected && selectedContentColor != Color.Unspecified -> selectedContentColor
        localColor != Color.Unspecified -> localColor
        selected -> AppContentColors.accent()
        else -> AppContentColors.secondaryText()
    }
    val selectedAlpha = if (selected) 1f else 0f
    val selectionScale = LocalFloatingBottomBarItemSelectionScale.current
    val density = LocalDensity.current

    if (showIcon) {
        Box(
            modifier = Modifier.graphicsLayer {
                val scale = selectionScale()
                scaleX = scale
                scaleY = scale
                translationY = with(density) {
                    -resolveNavigationIconSelectionLiftDp(scale).dp.toPx()
                }
                clip = false
            },
            contentAlignment = Alignment.Center,
        ) {
            if (skinIconPath != null) {
                BottomBarReminderBadgeAnchor(
                    badgeText = reminderBadgeText,
                    floatingCompact = true
                ) {
                    BottomBarSkinIcon(
                        iconPath = skinIconPath,
                        contentDescription = label,
                        selected = selected,
                    )
                }
            } else if (customIcon != null) {
                AppIcon(
                    imageVector = customIcon,
                    contentDescription = label,
                    tint = contentColor
                )
            } else if (item == null) {
                AppIcon(
                    imageVector = if (iconStyle == SharedFloatingBottomBarIconStyle.MIUIX) {
                        resolveMiuixPreferredHomeNavigationIcon(tabId = "PARTITION")
                    } else {
                        Icons.AutoMirrored.Outlined.MenuOpen
                    },
                    contentDescription = label,
                    tint = contentColor
                )
            } else if (iconStyle == SharedFloatingBottomBarIconStyle.MIUIX) {
                BottomBarBlendedMiuixIcon(
                    item = item,
                    unreadCount = dynamicUnreadCount,
                    selectedAlpha = selectedAlpha,
                    contentDescription = label,
                    contentColor = contentColor,
                    floatingCompactBadge = true
                )
            } else {
                BottomBarBlendedMaterialIcon(
                    item = item,
                    unreadCount = dynamicUnreadCount,
                    selectedAlpha = selectedAlpha,
                    contentDescription = label,
                    contentColor = contentColor,
                    floatingCompactBadge = true
                )
            }
        }
    }
    if (showText) {
        AppText(
            text = label,
            // The trim bitmap can be much darker than its manifest tint.
            color = resolveFloatingBottomBarLabelColor(contentColor, hasSkinArtwork),
            fontSize = resolveFloatingDockLabelFontSize(
                showIcon = showIcon,
                showText = showText,
                fontScale = LocalDensity.current.fontScale,
                typography = MaterialTheme.typography,
            ),
            lineHeight = resolveFloatingDockLabelLineHeight(
                showIcon = showIcon,
                fontScale = LocalDensity.current.fontScale,
                typography = MaterialTheme.typography,
            ),
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            style = appTextStyleWithLineHeightStyle(DockLabelLineHeightStyle).let { baseStyle ->
                val resolvedLabelColor = resolveFloatingBottomBarLabelColor(contentColor, hasSkinArtwork)
                if (hasSkinArtwork) {
                    val haloColor = if (resolvedLabelColor.luminance() > 0.52f) {
                        OpticalContrastPalette.Shadow.copy(alpha = 0.62f)
                    } else {
                        OpticalContrastPalette.Highlight.copy(alpha = 0.78f)
                    }
                    baseStyle.copy(
                        shadow = androidx.compose.ui.graphics.Shadow(
                            color = haloColor,
                            offset = Offset(0f, 0.6f),
                            blurRadius = 2.2f,
                        )
                    )
                } else baseStyle
            },
            modifier = Modifier.bottomBarSkinLabelScrim(
                color = labelScrimColor,
                alpha = if (skinIconPath != null) labelScrimAlpha else 0f
            )
        )
    }
}

@Composable
internal fun ColumnScope.SharedBottomBarTabVisual(
    item: BottomNavItem?,
    label: String,
    selected: Boolean,
    showIcon: Boolean,
    showText: Boolean,
    iconStyle: SharedFloatingBottomBarIconStyle,
    skinIconPath: String?,
    dynamicUnreadCount: Int,
    labelScrimColor: Color,
    labelScrimAlpha: Float,
    hasSkinArtwork: Boolean,
    reminderBadgeText: String?,
    customIcon: ImageVector? = null,
) = FloatingBottomBarTabVisual(
    item = item,
    label = label,
    selected = selected,
    showIcon = showIcon,
    showText = showText,
    iconStyle = iconStyle,
    skinIconPath = skinIconPath,
    dynamicUnreadCount = dynamicUnreadCount,
    labelScrimColor = labelScrimColor,
    labelScrimAlpha = labelScrimAlpha,
    hasSkinArtwork = hasSkinArtwork,
    reminderBadgeText = reminderBadgeText,
    customIcon = customIcon,
)

@Composable
internal fun BoxScope.BiliPaiMiuixBottomBarIndicatorLayer(
    visible: Boolean,
    dockContentAlpha: Float,
    indicatorTranslationXPx: Float,
    indicatorTranslationYPx: Float = 0f,
    indicatorPanelOffsetPx: Float,
    indicatorPanelOffsetYPx: Float = 0f,
    indicatorWidth: Dp,
    indicatorHeight: Dp = AppSpacingTokens.TripleExtraLarge + AppSpacingTokens.Small,
    shellShape: androidx.compose.ui.graphics.Shape,
    liquidGlassPreset: BottomBarLiquidGlassPreset,
    contentBackdrop: MiuixBackdrop?,
    backdrop: MiuixBackdrop?,
    indicatorLensSpec: BottomBarBackdropPresetLensSpec,
    liquidGlassTuning: LiquidGlassTuning = resolveLiquidGlassTuning(progress = 0.5f),
    effectivePressProgress: Float,
    indicatorIdleSurfaceColor: Color,
    glassEnabled: Boolean,
    indicatorEffectsEnabled: Boolean = glassEnabled,
    motionProgress: Float,
    velocityItemsPerSecond: Float,
    isDragging: Boolean,
    indicatorLayerScaleProgress: Float,
    indicatorLayerScaleTransform: BottomBarIndicatorLayerTransform? = null,
    dragScaleTarget: Float = BOTTOM_BAR_INDICATOR_DRAG_SCALE_TARGET,
    bottomBarMotionSpec: com.android.purebilibili.core.ui.motion.BottomBarMotionSpec,
    isDarkTheme: Boolean,
    swapMotionAxes: Boolean = false,
    opticalShellExtentDp: Float? = null,
    indicatorScaleTransformProvider: (() -> BottomBarIndicatorLayerTransform)? = null,
    indicatorAlignment: Alignment = Alignment.CenterStart,
    interactionModifier: Modifier = Modifier,
    wobblePosition: (() -> Float)? = null,
    wobbleSelection: (() -> Any?)? = null,
    wobbleReady: (() -> Boolean)? = null,
    wobbleLastIndex: Int = -1,
) {
    if (!visible) return
    val opticalProgress = resolveSharedLiquidIndicatorLensProgress(
        pressProgress = effectivePressProgress,
        motionProgress = motionProgress,
        isDragging = isDragging,
    )
    val effectiveIndicatorEffectsEnabled = indicatorEffectsEnabled
    // 额外形变仅属于玻璃材质，关闭独立开关时沿用原有光学与缩放进度。
    val wobbleEnabled = glassEnabled && effectiveIndicatorEffectsEnabled &&
        com.android.purebilibili.core.ui.animation.LocalLiquidIndicatorWobbleEnabled.current
    val motionExtentPx = with(LocalDensity.current) {
        (if (swapMotionAxes) indicatorHeight else indicatorWidth).toPx().coerceAtLeast(1f)
    }
    // Only the glass tail uses this gate; native transforms and timings remain unchanged.
    val canRecoil: () -> Boolean = {
        !isDragging && (wobbleReady?.invoke() ?: (
            effectivePressProgress <= 0.001f && abs(velocityItemsPerSecond) <= 0.01f &&
                indicatorLayerScaleProgress <= 0.001f &&
                abs((indicatorLayerScaleTransform?.scaleX ?: 1f) - 1f) <= 0.001f &&
                abs((indicatorLayerScaleTransform?.scaleY ?: 1f) - 1f) <= 0.001f
            ))
    }
    val wobble = rememberLiquidIndicatorWobble(
        enabled = wobbleEnabled,
        geometryKey = swapMotionAxes to wobbleLastIndex,
        canSettle = canRecoil,
        selectionKey = { wobbleSelection?.invoke() },
        interactionActive = { isDragging },
    ) {
        wobblePosition?.invoke() ?:
            ((if (swapMotionAxes) indicatorTranslationYPx else indicatorTranslationXPx) / motionExtentPx)
    }
    val rawIndicatorLayerTransform: () -> BottomBarIndicatorLayerTransform = {
        if (effectiveIndicatorEffectsEnabled) {
            resolveBottomBarIndicatorLayerTransform(
                motionProgress = motionProgress,
                velocityItemsPerSecond = velocityItemsPerSecond *
                    if (glassEnabled && !isDragging) wobble.velocityWeight else 1f,
                isDragging = isDragging,
                dragScaleProgress = indicatorLayerScaleProgress,
                dragScaleTransform = indicatorScaleTransformProvider?.invoke() ?: indicatorLayerScaleTransform,
                dragScaleTarget = dragScaleTarget,
                motionSpec = bottomBarMotionSpec,
            )
        } else {
            BottomBarIndicatorLayerTransform(scaleX = 1f, scaleY = 1f)
        }
    }
    val indicatorLayerTransform: () -> BottomBarIndicatorLayerTransform = {
        val rawTransform = rawIndicatorLayerTransform()
        if (swapMotionAxes) {
            BottomBarIndicatorLayerTransform(
                scaleX = rawTransform.scaleY,
                scaleY = rawTransform.scaleX,
            )
        } else {
            rawTransform
        }
    }
    val recoilStretch: () -> Float = {
        com.android.purebilibili.core.ui.animation.resolveLiquidIndicatorRecoilStretch(
            wobble.value, canRecoil(),
        )
    }
    val layerScaleX: () -> Float = {
        if (!glassEnabled) indicatorLayerTransform().scaleX
        else if (swapMotionAxes) liquidWobbleScaleY(indicatorLayerTransform().scaleX, recoilStretch())
        else liquidWobbleScaleX(indicatorLayerTransform().scaleX, recoilStretch())
    }
    val layerScaleY: () -> Float = {
        if (!glassEnabled) indicatorLayerTransform().scaleY
        else if (swapMotionAxes) liquidWobbleScaleX(indicatorLayerTransform().scaleY, recoilStretch())
        else liquidWobbleScaleY(indicatorLayerTransform().scaleY, recoilStretch())
    }
    val opticalProgressProvider: () -> Float = {
        if (glassEnabled) maxOf(
            opticalProgress,
            com.android.purebilibili.core.ui.animation.liquidIndicatorShapeProgress(
                layerScaleX(), layerScaleY(), dragScaleTarget,
            ),
        ) else opticalProgress
    }
    val indicatorBackdrop = if (!glassEnabled) {
        null
    } else if (shouldUseBottomBarCombinedIndicatorBackdrop(liquidGlassPreset)) {
        contentBackdrop
    } else {
        backdrop
    }
    val gravityGate = if (glassEnabled) {
        com.android.purebilibili.core.ui.rememberDecorativeAnimationGate()
    } else null
    val latestOpticalProgress = rememberUpdatedState(opticalProgressProvider)
    val highlightActive = if (glassEnabled) {
        if (swapMotionAxes) {
            effectivePressProgress > 0.001f
        } else {
            remember {
                derivedStateOf { latestOpticalProgress.value() > 0.001f }
            }.value
        }
    } else false
    val pillHighlight = if (glassEnabled) {
        rememberBiliPaiGravityHighlight(
            iosIndicatorSpecular,
            extraDegrees = 90f,
            width = resolveDockPillHighlightWidthDp(
                indicatorWidthDp = if (swapMotionAxes) indicatorHeight.value else indicatorWidth.value,
                indicatorHeightDp = if (swapMotionAxes) indicatorWidth.value else indicatorHeight.value,
            ).dp,
            active = indicatorBackdrop != null && dockContentAlpha > 0f &&
                highlightActive && gravityGate?.active == true,
        )
    } else {
        null
    }
    Box(
        modifier = Modifier
            .alpha(dockContentAlpha)
            .graphicsLayer {
                translationX = indicatorTranslationXPx + indicatorPanelOffsetPx
                translationY = indicatorTranslationYPx + indicatorPanelOffsetYPx
                if (glassEnabled && wobbleLastIndex >= 0) {
                    val shift = com.android.purebilibili.core.ui.animation.liquidWobbleEdgeTranslationPx(
                        recoilStretch(), wobblePosition?.invoke() ?: 0f, wobbleLastIndex,
                        if (swapMotionAxes) size.height else size.width, 4.dp.toPx(),
                        baseScale = if (swapMotionAxes) indicatorLayerTransform().scaleY else indicatorLayerTransform().scaleX,
                    )
                    if (swapMotionAxes) translationY += shift else translationX += shift
                }
                if (indicatorBackdrop == null && effectiveIndicatorEffectsEnabled) {
                    scaleX = layerScaleX()
                    scaleY = layerScaleY()
                }
            }
            .width(indicatorWidth)
            .height(indicatorHeight)
            .align(indicatorAlignment)
            .zIndex(2f)
            .then(gravityGate?.modifier ?: Modifier)
            .then(interactionModifier)
            .run {
                if (indicatorBackdrop != null) {
                    floatingDockIndicatorOptics(
                        backdrop = indicatorBackdrop,
                        shape = shellShape.withGlassCorners(glassEnabled),
                        thickness = if (swapMotionAxes) indicatorWidth else indicatorHeight,
                        shellExtent = if (swapMotionAxes) {
                            (opticalShellExtentDp ?: (indicatorWidth.value * 64f / 56f)).dp
                        } else (indicatorHeight.value * 64f / 56f).dp,
                        tuning = liquidGlassTuning,
                        darkTheme = isDarkTheme,
                        progressProvider = opticalProgressProvider,
                        scaleXProvider = layerScaleX,
                        scaleYProvider = layerScaleY,
                        vertical = swapMotionAxes,
                        // 仅玻璃材质取消缝隙遮罩，原生路径保留共享默认行为。
                        gapOnlyDispersion = !glassEnabled,
                        highlightProvider = { pillHighlight?.value },
                        highlightAlphaProvider = {
                            when {
                                swapMotionAxes -> effectivePressProgress.coerceIn(0f, 1f)
                                glassEnabled -> opticalProgressProvider()
                                isDragging -> opticalProgress
                                else -> 0f
                            }
                        },
                        idleColor = indicatorIdleSurfaceColor,
                    )
                } else {
                    this
                }
            }
    )
}

@Composable
private fun BiliPaiBottomBarSearchSlot(
    visible: Boolean,
    layoutState: BiliPaiBottomBarSearchLayoutState,
    /** 胶囊视觉展开态（受布局模式约束），只驱动输入框/图标外观。 */
    expanded: Boolean,
    /** 联想门控展开态（胶囊真实输入展开态），与布局模式无关。 */
    suggestionExpanded: Boolean,
    searchLayoutMode: BottomBarSearchLayoutMode,
    query: String,
    onQueryChange: (String) -> Unit,
    onCompactClick: () -> Unit,
    onSubmit: () -> Unit,
    shape: androidx.compose.ui.graphics.Shape,
    miuixBackdrop: MiuixBackdrop?,
    containerColor: Color,
    blurEnabled: Boolean,
    glassEnabled: Boolean,
    blurRadius: Dp,
    hazeState: HazeState?,
    motionTier: MotionTier,
    isTransitionRunning: Boolean,
    forceLowBlurBudget: Boolean,
    contentColor: Color,
    accentColor: Color,
    haptic: (HapticType) -> Unit,
    liquidGlassPreset: BottomBarLiquidGlassPreset,
    isScrolling: Boolean,
    materialScrollProgress: Float,
    materialMotionProgress: Float,
    materialPressProgress: Float,
    liquidGlassTuning: LiquidGlassTuning,
    iconStyle: SharedFloatingBottomBarIconStyle,
    suggestionEnabled: Boolean = false,
    onSuggestionSubmit: (SearchSuggestionUiModel) -> Unit = {}
) {
    if (!visible) return
    val viewModel = rememberBottomBarSuggestionViewModel()
    val suggestionConfig = LocalBottomBarSuggestionConfig.current
    val suggestions by viewModel.suggestions.collectAsStateWithLifecycle()
    var capsuleBounds by remember { mutableStateOf<Rect?>(null) }
    var suggestionDismissed by remember { mutableStateOf(false) }
    val lowBlurBudgetForced = isLowBlurBudgetForced()
    val surfaceMode = resolveSearchSuggestionSurfaceMode(
        glassEnabled = glassEnabled,
        hasBackdrop = miuixBackdrop != null,
        sdkInt = Build.VERSION.SDK_INT,
        lowBlurBudgetForced = lowBlurBudgetForced,
    )
    val glassActive = surfaceMode == SearchSuggestionSurfaceMode.LIQUID_GLASS
    val glassMenuAvailable = appGlassMenuAvailable()
    val shouldShow = shouldShowBottomBarSuggestions(
        suggestionEnabled = suggestionEnabled,
        expanded = suggestionExpanded,
        query = query,
        dismissed = suggestionDismissed,
    )
    val hasSuggestions = suggestions.isNotEmpty()
    val showSuggestions = shouldShow && hasSuggestions

    // 临时真机诊断：门控四个入参 + 数据态 + 最终判据。不要在日志里写 query 原文。
    LaunchedEffect(
        suggestionEnabled,
        suggestionExpanded,
        expanded,
        query,
        suggestionDismissed,
        hasSuggestions,
        suggestions.size,
        surfaceMode,
        glassActive,
        glassMenuAvailable,
        searchLayoutMode,
    ) {
        Logger.w(BOTTOM_SUGGEST_DIAG_TAG) {
            "stage=gate, enabled=$suggestionEnabled, effExpanded=$suggestionExpanded, " +
                "visExpanded=$expanded, mode=$searchLayoutMode, " +
                "qLen=${query.length}, qBlank=${query.isBlank()}, dismissed=$suggestionDismissed, " +
                "hasSuggestions=$hasSuggestions, size=${suggestions.size}, show=$showSuggestions, " +
                "surface=$surfaceMode, glassActive=$glassActive, menuAvail=$glassMenuAvailable"
        }
    }

    LaunchedEffect(suggestionExpanded, suggestionEnabled) {
        if (!suggestionExpanded || !suggestionEnabled) {
            suggestionDismissed = false
            viewModel.clear()
        }
    }
    LaunchedEffect(query) {
        suggestionDismissed = false
    }

    Spacer(modifier = Modifier.bottomBarAnimatedSize(width = layoutState.launchAdjustedSearchGap))
    Box(
        modifier = Modifier
            .bottomBarAnimatedSize(width = layoutState.searchWidth, height = layoutState.searchHeight)
    ) {
        BiliPaiBottomBarSearchCapsule(
            expanded = expanded,
            query = query,
            onQueryChange = { next ->
                // 临时真机诊断：输入到达 + 此刻各门控量的快照。
                Logger.w(BOTTOM_SUGGEST_DIAG_TAG) {
                    "stage=input, enabled=$suggestionEnabled, qLen=${next.length}, " +
                        "qBlank=${next.isBlank()}, effExpanded=$suggestionExpanded, " +
                        "visExpanded=$expanded, mode=$searchLayoutMode, surface=$surfaceMode"
                }
                onQueryChange(next)
                suggestionDismissed = false
                if (suggestionEnabled) viewModel.updateQuery(next) else viewModel.clear()
            },
            onCompactClick = onCompactClick,
            onSubmit = {
                viewModel.clear()
                suggestionDismissed = true
                onSubmit()
            },
            onBoundsChanged = { capsuleBounds = it },
            shape = shape,
            miuixBackdrop = miuixBackdrop,
            containerColor = containerColor,
            blurEnabled = blurEnabled,
            glassEnabled = glassEnabled,
            blurRadius = blurRadius,
            hazeState = hazeState,
            motionTier = motionTier,
            isTransitionRunning = isTransitionRunning,
            forceLowBlurBudget = forceLowBlurBudget,
            contentColor = contentColor,
            accentColor = accentColor,
            haptic = haptic,
            liquidGlassPreset = liquidGlassPreset,
            isScrolling = isScrolling,
            materialScrollProgress = materialScrollProgress,
            materialMotionProgress = materialMotionProgress,
            materialPressProgress = materialPressProgress,
            liquidGlassTuning = liquidGlassTuning,
            iconStyle = iconStyle
        )
        BottomBarSuggestionOverlay(
            suggestions = suggestions,
            capsuleBounds = capsuleBounds,
            show = showSuggestions,
            containerColor = containerColor,
            liquidGlassTuning = liquidGlassTuning,
            surfaceMode = surfaceMode,
            lowBlurBudgetForced = lowBlurBudgetForced,
            onDismiss = { suggestionDismissed = true },
            onSuggestionSubmit = { suggestion ->
                viewModel.clear()
                suggestionDismissed = true
                onSuggestionSubmit(suggestion)
            },
        )
    }
}

/**
 * 底栏胶囊联想浮层：玻璃场景交给 AppGlassMenu 同窗宿主，其余走独立窗口 Popup，
 * 两种路径都把内容锚在胶囊上方。
 *
 * Chrome 内嵌胶囊与 LinkedBottomDock 胶囊共用本组件：首页搜索开启时胶囊实际由
 * LinkedBottomDock 渲染，Chrome 里的 [BiliPaiBottomBarSearchSlot] 不会组合，
 * 两条实现必须都接同一套弹层，避免“能输入但上方永远不弹联想”。
 */
@Composable
internal fun BottomBarSuggestionOverlay(
    suggestions: List<SearchSuggestionUiModel>,
    capsuleBounds: Rect?,
    show: Boolean,
    containerColor: Color,
    liquidGlassTuning: LiquidGlassTuning,
    surfaceMode: SearchSuggestionSurfaceMode,
    lowBlurBudgetForced: Boolean,
    onDismiss: () -> Unit,
    onSuggestionSubmit: (SearchSuggestionUiModel) -> Unit,
) {
    val density = LocalDensity.current
    val bounds = capsuleBounds
    if (show && (bounds == null || bounds.width <= 0f || bounds.height <= 0f)) {
        Logger.w(BOTTOM_SUGGEST_DIAG_TAG) {
            "stage=anchorBlocked, boundsNull=${bounds == null}, " +
                "boundsW=${bounds?.width ?: 0f}, boundsH=${bounds?.height ?: 0f}, " +
                "size=${suggestions.size}"
        }
    }
    if (!show || bounds == null || bounds.width <= 0f || bounds.height <= 0f) return
    val fieldWidth = with(density) { bounds.width.toDp() }
    val gapPx = with(density) { BottomBarSuggestionGap.toPx() }
    val overlapPx = with(density) { PopupAnchorOverlap.toPx() }
    val suggestionMaxHeight = 320.dp
    val popupHeightPx = with(density) { suggestionMaxHeight.toPx() }
    val anchor = resolveBottomBarSuggestionAnchor(
        capsuleLeft = bounds.left,
        capsuleTop = bounds.top,
        capsuleRight = bounds.right,
        gapPx = gapPx,
        overlapPx = overlapPx,
        popupHeightPx = popupHeightPx,
    )
    val scrollState = rememberScrollState()
    val menuPolicy = resolveSearchSuggestionMenuPolicy()
    val glassActive = surfaceMode == SearchSuggestionSurfaceMode.LIQUID_GLASS
    val glassMenuAvailable = appGlassMenuAvailable()
    val hostAvailable = glassActive && glassMenuAvailable
    val takenOver = if (hostAvailable) {
        val surfaceColor = resolveAppGlassSurfaceColor(
            darkTheme = resolveBottomBarDarkTheme(containerColor),
            lowBlurBudget = lowBlurBudgetForced,
            interactivePanel = false,
            mediaBackdrop = false,
            tuning = liquidGlassTuning,
        )
        AppGlassMenu(
            expanded = true,
            onDismissRequest = onDismiss,
            anchorBounds = anchor,
            placement = AppGlassMenuPlacement.ANCHOR_END,
            minWidth = fieldWidth,
            maxWidth = fieldWidth,
            maxHeight = suggestionMaxHeight,
            scrollState = scrollState,
            fillContentWidth = menuPolicy.fillContentWidth,
            showScrollbar = menuPolicy.showScrollbar,
            showScrollHint = menuPolicy.showScrollHint,
            fitWholeItems = menuPolicy.fitWholeItems,
            content = {
                ProvideAppGlassPopupContentColors(surfaceColor) {
                    SearchSuggestionList(
                        suggestions = suggestions,
                        onSuggestionClick = onSuggestionSubmit,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                }
            },
        )
    } else {
        false
    }
    Logger.w(BOTTOM_SUGGEST_DIAG_TAG) {
        "stage=path, glassActive=$glassActive, menuAvail=$glassMenuAvailable, " +
            "hostAvailable=$hostAvailable, surface=$surfaceMode, " +
            "bounds=${bounds.width.roundToInt()}x${bounds.height.roundToInt()}" +
            "@${bounds.left.roundToInt()},${bounds.top.roundToInt()}, " +
            "takenOver=$takenOver, path=${if (takenOver) "AppGlassMenu" else "Inline"}, " +
            "size=${suggestions.size}"
    }
    if (!takenOver) {
        // 兜底必须离开底栏壳体的组合：FloatingBottomBar 的玻璃外壳会裁剪子内容，
        // 负 y 的联想框挂在壳内时会被整块裁掉，真机表现就是“能输入但上方什么都看不到”。
        Popup(
            onDismissRequest = onDismiss,
            properties = PopupProperties(clippingEnabled = false, focusable = false),
            popupPositionProvider = object : PopupPositionProvider {
                override fun calculatePosition(
                    anchorBounds: IntRect,
                    windowSize: IntSize,
                    layoutDirection: LayoutDirection,
                    popupContentSize: IntSize
                ): IntOffset = IntOffset(
                    x = (bounds.right.roundToInt() - popupContentSize.width).coerceIn(
                        0,
                        (windowSize.width - popupContentSize.width).coerceAtLeast(0),
                    ),
                    y = (bounds.top.roundToInt() - gapPx.roundToInt() - popupContentSize.height)
                        .coerceIn(0, (windowSize.height - popupContentSize.height).coerceAtLeast(0)),
                )
            },
        ) {
            AppSurface(
                modifier = Modifier.width(fieldWidth),
                shape = RoundedCornerShape(20.dp),
                color = AppSurfaceTokens.surface(),
                tonalElevation = 8.dp,
                shadowElevation = 10.dp,
            ) {
                Box(
                    modifier = Modifier
                        .heightIn(max = 320.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    SearchSuggestionList(
                        suggestions = suggestions,
                        onSuggestionClick = onSuggestionSubmit,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                }
            }
        }
    }
}

/** 玻璃关闭或宿主不可用时的兜底联想框：贴在胶囊上沿之外，不裁进胶囊的玻璃壳。 */
@Composable
private fun BottomBarSuggestionInline(
    suggestions: List<SearchSuggestionUiModel>,
    onSuggestionClick: (SearchSuggestionUiModel) -> Unit,
    width: Dp,
    gapPx: Int,
    maxHeightPx: Int,
) {
    // 真机 bug 修复：负 y 偏移必须落在一个「不裁切的普通 Box」上，不能直接挂在 AppSurface 上。
    // AppSurface 在 shadowElevation > 0 时会用 graphicsLayer(clip = true) 裁到自身形状；
    // 旧实现把 layout(width, 0) 直接挂在 Surface 上，Surface 自身高度是 0，
    // 子节点又被放到 -height-gap 的负坐标，等于整个内容都落在自己的 clip 区域之外，
    // 真机表现就是「胶囊能输入但上方完全看不到联想框」。
    // 现在由外层 Box 承载零高度 + 负偏移（Box 自身不裁剪），Surface 用自己完整的
    // 内容高度测量和绘制，从而绕过自身 clip；同时把高度上限从胶囊高度放宽到 320.dp。
    Box(
        modifier = Modifier.layout { measurable, constraints ->
            val widthPx = width.roundToPx()
            val placeable = measurable.measure(
                constraints.copy(
                    minWidth = widthPx,
                    maxWidth = widthPx,
                    minHeight = 0,
                    maxHeight = maxHeightPx,
                )
            )
            layout(placeable.width, 0) {
                placeable.placeRelative(0, -placeable.height - gapPx)
            }
        },
    ) {
        AppSurface(
            shape = RoundedCornerShape(20.dp),
            color = AppSurfaceTokens.surface(),
            tonalElevation = 8.dp,
            shadowElevation = 10.dp,
        ) {
            Box(
                modifier = Modifier
                    .heightIn(max = 320.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                SearchSuggestionList(
                    suggestions = suggestions,
                    onSuggestionClick = onSuggestionClick,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun BiliPaiBottomBarSearchCapsule(
    expanded: Boolean,
    query: String,
    onQueryChange: (String) -> Unit,
    onCompactClick: () -> Unit,
    onSubmit: () -> Unit,
    onBoundsChanged: (Rect) -> Unit = {},
    shape: androidx.compose.ui.graphics.Shape,
    miuixBackdrop: MiuixBackdrop?,
    containerColor: Color,
    blurEnabled: Boolean,
    glassEnabled: Boolean,
    blurRadius: Dp,
    hazeState: HazeState?,
    motionTier: MotionTier,
    isTransitionRunning: Boolean,
    forceLowBlurBudget: Boolean,
    contentColor: Color,
    accentColor: Color,
    haptic: (HapticType) -> Unit,
    liquidGlassPreset: BottomBarLiquidGlassPreset,
    isScrolling: Boolean,
    materialScrollProgress: Float,
    materialMotionProgress: Float,
    materialPressProgress: Float,
    liquidGlassTuning: LiquidGlassTuning,
    iconStyle: SharedFloatingBottomBarIconStyle
) {
    val currentOnCompactClick by rememberUpdatedState(onCompactClick)
    val currentOnSubmit by rememberUpdatedState(onSubmit)
    val currentHaptic by rememberUpdatedState(haptic)
    var pendingUserImeRequest by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    LaunchedEffect(expanded) {
        if (!expanded) {
            // 收起后丢弃未消费的点按 IME 意图，避免下次自动展开误弹键盘。
            pendingUserImeRequest = false
        }
    }
    LaunchedEffect(isScrolling, expanded) {
        if (shouldDismissBottomBarSearchImeOnScroll(
                isScrolling = isScrolling,
                isSearchExpanded = expanded
            )
        ) {
            focusManager.clearFocus()
            keyboardController?.hide()
        }
    }
    val fieldAlpha = animateFloatAsState(
        targetValue = if (expanded) 1f else 0f,
        animationSpec = bottomBarContentVisibilityMotionSpec(),
        label = "bottomBarSearchFieldAlpha"
    )
    val iconScale = animateFloatAsState(
        targetValue = if (expanded) 0.92f else 1f,
        animationSpec = bottomBarContentVisibilityMotionSpec(),
        label = "bottomBarSearchIconScale"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { onBoundsChanged(it.boundsInWindow()) }
            .appElasticPress(enabled = !expanded)
            .biliPaiMiuixFloatingDockSurface(
                shape = shape,
                backdrop = miuixBackdrop,
                containerColor = containerColor,
                blurEnabled = blurEnabled,
                glassEnabled = glassEnabled,
                blurRadius = blurRadius,
                hazeState = hazeState,
                motionTier = motionTier,
                isTransitionRunning = isTransitionRunning,
                forceLowBlurBudget = forceLowBlurBudget,
                liquidGlassPreset = liquidGlassPreset,
                isScrolling = isScrolling,
                materialScrollProgress = materialScrollProgress,
                materialMotionProgress = materialMotionProgress,
                materialPressProgress = materialPressProgress,
                liquidGlassTuning = liquidGlassTuning
            )
            .then(
                if (!expanded) {
                    Modifier.clickable(
                        role = Role.Button,
                        onClick = {
                            currentHaptic(HapticType.LIGHT)
                            pendingUserImeRequest = true
                            currentOnCompactClick()
                        },
                    )
                } else {
                    val searchInputDesc = stringResource(R.string.home_search_input_desc)
                    Modifier
                        .semantics {
                            contentDescription = searchInputDesc
                        }
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { pendingUserImeRequest = true },
                        )
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        BiliPaiBottomBarSearchVisualContent(
            expanded = expanded,
            query = query,
            onQueryChange = onQueryChange,
            onSubmit = {
                currentOnSubmit()
            },
            contentColor = contentColor,
            accentColor = accentColor,
            iconScale = { iconScale.value },
            fieldAlpha = { fieldAlpha.value },
            interactive = true,
            iconStyle = iconStyle,
            glassSearchVisuals = glassEnabled,
            pendingUserImeRequest = pendingUserImeRequest,
            onUserImeRequestConsumed = { pendingUserImeRequest = false }
        )
    }
}

@Composable
internal fun BiliPaiBottomBarSearchVisualContent(
    expanded: Boolean,
    query: String,
    onQueryChange: (String) -> Unit,
    onSubmit: () -> Unit,
    contentColor: Color,
    accentColor: Color,
    iconScale: () -> Float,
    fieldAlpha: () -> Float,
    interactive: Boolean,
    iconStyle: SharedFloatingBottomBarIconStyle,
    // 仅玻璃搜索收紧框内留白；图标字形、尺寸和关闭玻璃后的原生间距不变。
    glassSearchVisuals: Boolean = false,
    pendingUserImeRequest: Boolean = false,
    onUserImeRequestConsumed: () -> Unit = {}
) {
    val searchHaptic = rememberHapticFeedback(com.android.purebilibili.core.ui.AppHapticScene.NAVIGATION)
    val submitWithFeedback: () -> Unit = {
        searchHaptic(HapticType.LIGHT)
        onSubmit()
    }
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val currentOnUserImeRequestConsumed by rememberUpdatedState(onUserImeRequestConsumed)
    // 仅用户点按请求 IME；滚动/自动展开只展开几何，不拉起键盘。
    LaunchedEffect(pendingUserImeRequest, expanded, interactive) {
        if (!shouldRequestBottomBarSearchIme(pendingUserImeRequest)) return@LaunchedEffect
        if (expanded && interactive) {
            runCatching { focusRequester.requestFocus() }
            currentOnUserImeRequestConsumed()
        }
    }
    LaunchedEffect(expanded) {
        if (!expanded) {
            focusManager.clearFocus()
            keyboardController?.hide()
        }
    }
    // 目标状态只控制输入和焦点；可见内容随当前进度退出，反向时不提前卸载。
    val latestFieldAlpha by rememberUpdatedState(fieldAlpha)
    val showFieldContent by remember(expanded) {
        derivedStateOf { expanded || latestFieldAlpha() > 0f }
    }
    Row(
        modifier = Modifier
            .fillMaxSize()
            .bottomBarSearchContentInsets(
                progress = fieldAlpha,
                expandedInset = if (glassSearchVisuals) 16.dp else AppSpacingTokens.Large,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Start,
    ) {
        Box(
            modifier = Modifier
                .size(AppChromeSizeTokens.MinimumTouchTarget)
                .appSearchElasticPress(enabled = expanded && interactive)
                .then(
                    if (expanded && interactive) {
                        Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = submitWithFeedback
                        )
                    } else {
                        Modifier
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            val phosphorSearch = com.android.purebilibili.core.ui.rememberAppPhosphorIconOrNull("Search")
            AppIcon(
                imageVector = phosphorSearch ?: if (iconStyle == SharedFloatingBottomBarIconStyle.MIUIX) {
                    MiuixIcons.Symbol.Search.toCachedImageVector()
                } else {
                    Icons.Outlined.Search
                },
                contentDescription = stringResource(R.string.common_search),
                tint = contentColor,
                modifier = Modifier
                    .size(AppSpacingTokens.ExtraLarge)
                    .graphicsLayer {
                        // Miuix 的 Search 字形占满视口，与 Material 字形同框偏大，统一光学补偿。
                        val glyphScale = if (phosphorSearch != null) {
                            1f
                        } else {
                            resolveAppSearchGlyphOpticalScale(
                                if (iconStyle == SharedFloatingBottomBarIconStyle.MIUIX) {
                                    AppSemanticIconFamily.MIUIX
                                } else {
                                    AppSemanticIconFamily.MATERIAL
                                }
                            )
                        }
                        val scale = iconScale() * glyphScale
                        scaleX = scale
                        scaleY = scale
                    }
            )
        }
        if (showFieldContent) {
            Spacer(modifier = Modifier.width(if (glassSearchVisuals) 4.dp else AppSpacingTokens.Small + AppSpacingTokens.Micro))
            if (interactive) {
                com.android.purebilibili.core.ui.ProvideAppHapticScene(com.android.purebilibili.core.ui.AppHapticScene.TEXT) {
                    BasicTextField(
                        value = query,
                        onValueChange = onQueryChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = contentColor),
                        cursorBrush = SolidColor(accentColor),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { submitWithFeedback() }),
                        modifier = Modifier
                            .focusRequester(focusRequester)
                            .weight(1f)
                            .graphicsLayer { alpha = fieldAlpha() },
                        decorationBox = { innerTextField ->
                            Box(contentAlignment = Alignment.CenterStart) {
                                if (query.isBlank()) {
                                    AppText(
                                        text = stringResource(R.string.common_search),
                                        color = contentColor.copy(alpha = 0.45f),
                                        maxLines = 1,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                                innerTextField()
                            }
                        }
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .graphicsLayer { alpha = fieldAlpha() },
                    contentAlignment = Alignment.CenterStart
                ) {
                    AppText(
                        text = query.ifBlank { stringResource(R.string.common_search) },
                        color = if (query.isBlank()) {
                            contentColor.copy(alpha = 0.45f)
                        } else {
                            contentColor
                        },
                        maxLines = 1,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
    }
}

@Composable
private fun RowScope.BottomBarInputTarget(
    itemWidth: Dp,
    onClick: () -> Unit,
    onPressChanged: (Boolean) -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val currentOnPressChanged by rememberUpdatedState(onPressChanged)

    LaunchedEffect(isPressed) {
        onPressChanged(isPressed)
    }
    DisposableEffect(Unit) {
        onDispose {
            currentOnPressChanged(false)
        }
    }

    Box(
        modifier = Modifier
            .width(itemWidth)
            .fillMaxHeight()
            .clip(resolveSharedBottomBarCapsuleShape())
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
    )
}

@Composable
private fun RowScope.AndroidNativeBottomBarItem(
    item: BottomNavItem?,
    itemWidth: Dp,
    label: String,
    dynamicUnreadCount: Int = 0,
    selected: Boolean,
    showIcon: Boolean,
    showText: Boolean,
    selectedColor: Color,
    unselectedColor: Color,
    contentColorOverride: Color? = null,
    iconStyle: SharedFloatingBottomBarIconStyle,
    skinIconPath: String? = null,
    labelScrimColor: Color = Color.Transparent,
    labelScrimAlpha: Float = 0f,
    onClick: () -> Unit,
    interactive: Boolean,
    onPressChanged: (Boolean) -> Unit = {},
    selectedIconAlpha: Float = if (selected) 1f else 0f,
    scale: Float = 1f,
    clickPulseKey: Int = 0
) {
    val animatedContentColor by animateColorAsState(
        targetValue = if (selected) selectedColor else unselectedColor,
        label = "${label}_android_native_bottom_bar_color"
    )
    val contentColor = resolveAndroidNativeBottomBarItemContentColor(
        contentColorOverride = contentColorOverride,
        animatedContentColor = animatedContentColor
    )
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val clickPulseMotion = rememberBottomBarClickPulseTransform(clickPulseKey, enabled = interactive)
    val currentOnPressChanged by rememberUpdatedState(onPressChanged)
    val shouldUseSkinItemLayout = skinIconPath != null && showIcon && showText
    val skinIconPathForLayout = if (shouldUseSkinItemLayout) skinIconPath else null
    val iconLabelGap = if (shouldUseSkinItemLayout) {
        resolveBottomBarSkinIconLabelGap()
    } else {
        AppSpacingTokens.None
    }

    LaunchedEffect(isPressed, interactive) {
        if (interactive) {
            onPressChanged(isPressed)
        }
    }
    DisposableEffect(interactive) {
        onDispose {
            if (interactive) {
                currentOnPressChanged(false)
            }
        }
    }

    Box(
        modifier = Modifier
            .width(itemWidth)
            .fillMaxHeight()
            .then(clickPulseMotion.visibilityModifier)
            .graphicsLayer {
                scaleX = scale * clickPulseMotion.scaleX.value
                scaleY = scale
            }
            .then(
                if (interactive) {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = onClick
                    )
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        if (skinIconPathForLayout != null) {
            Box(modifier = Modifier.fillMaxSize()) {
                BottomBarSkinIcon(
                    iconPath = skinIconPathForLayout,
                    contentDescription = label,
                    selected = selected,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = resolveBottomBarSkinDockIconTopPadding())
                )
                AppText(
                    text = label,
                    color = contentColor,
                    style = appTextStyleWithLineHeightStyle(DockLabelLineHeightStyle),
                    fontSize = resolveBottomBarSkinDockLabelFontSize(
                        fontScale = LocalDensity.current.fontScale,
                        typography = MaterialTheme.typography,
                    ),
                    lineHeight = resolveBottomBarSkinDockLabelLineHeight(
                        fontScale = LocalDensity.current.fontScale,
                        typography = MaterialTheme.typography,
                    ),
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .bottomBarSkinLabelScrim(
                            color = labelScrimColor,
                            alpha = labelScrimAlpha
                        )
                        .padding(
                            start = AppSpacingTokens.Micro,
                            end = AppSpacingTokens.Micro,
                            bottom = resolveBottomBarSkinDockLabelBottomPadding()
                        )
                )
            }
        } else {
            Column(
                modifier = Modifier,
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
            if (showIcon) {
                Box(
                    modifier = Modifier,
                    contentAlignment = Alignment.Center
                ) {
                    CompositionLocalProvider(LocalContentColor provides contentColor) {
                        when {
                            skinIconPath != null -> {
                                BottomBarSkinIcon(
                                    iconPath = skinIconPath,
                                    contentDescription = label,
                                    selected = selected,
                                )
                            }
                            item == null && iconStyle == SharedFloatingBottomBarIconStyle.MIUIX -> {
                                AppIcon(
                                    imageVector = resolveMiuixPreferredHomeNavigationIcon(tabId = "PARTITION"),
                                    contentDescription = label
                                )
                            }
                            item == null -> {
                                AppIcon(
                                    imageVector = Icons.AutoMirrored.Outlined.MenuOpen,
                                    contentDescription = label
                                )
                            }
                            iconStyle == SharedFloatingBottomBarIconStyle.MIUIX -> {
                                BottomBarBlendedMiuixIcon(
                                    item = item,
                                    unreadCount = dynamicUnreadCount,
                                    selectedAlpha = selectedIconAlpha,
                                    contentDescription = label,
                                    contentColor = contentColor
                                )
                            }
                            else -> {
                                BottomBarBlendedMaterialIcon(
                                    item = item,
                                    unreadCount = dynamicUnreadCount,
                                    selectedAlpha = selectedIconAlpha,
                                    contentDescription = label,
                                    contentColor = contentColor
                                )
                            }
                        }
                    }
                }
            }
            if (showIcon && showText && iconLabelGap > AppSpacingTokens.None) {
                Spacer(modifier = Modifier.height(iconLabelGap))
            }
            if (showText) {
                AppText(
                    text = label,
                    color = contentColor,
                    style = appTextStyleWithLineHeightStyle(DockLabelLineHeightStyle),
                    fontSize = if (shouldUseSkinItemLayout) {
                        resolveBottomBarSkinDockLabelFontSize(
                            fontScale = LocalDensity.current.fontScale
                        )
                    } else {
                        MaterialTheme.typography.labelSmall.fontSize
                    },
                    lineHeight = if (shouldUseSkinItemLayout) {
                        resolveBottomBarSkinDockLabelLineHeight(
                            fontScale = LocalDensity.current.fontScale
                        )
                    } else {
                        MaterialTheme.typography.labelMedium.lineHeight
                    },
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.bottomBarSkinLabelScrim(
                        color = labelScrimColor,
                        alpha = if (skinIconPath != null) labelScrimAlpha else 0f
                    )
                )
            }
            }
        }
    }
}

@Composable
internal fun resolveMaterialBottomBarIcon(
    item: BottomNavItem,
    selected: Boolean
): ImageVector = when (item) {
    BottomNavItem.HOME -> if (selected) Icons.Filled.Home else Icons.Outlined.Home
    BottomNavItem.DYNAMIC -> if (selected) Icons.Filled.Notifications else Icons.Outlined.NotificationsNone
    BottomNavItem.STORY -> if (selected) Icons.Filled.PlayCircle else Icons.Outlined.PlayCircleOutline
    BottomNavItem.HISTORY -> if (selected) Icons.Filled.History else Icons.Outlined.History
    BottomNavItem.LISTEN_VIDEO -> if (selected) Icons.Filled.LibraryMusic else Icons.Outlined.LibraryMusic
    BottomNavItem.PROFILE -> if (selected) Icons.Filled.Person else Icons.Outlined.Person
    BottomNavItem.FAVORITE -> if (selected) Icons.Filled.CollectionsBookmark else Icons.Outlined.CollectionsBookmark
    BottomNavItem.FAVORITE_SUBSCRIBED -> if (selected) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder
    BottomNavItem.SUBSCRIPTIONS -> ImageVector.vectorResource(R.drawable.ms_rss_feed_24)
    BottomNavItem.LIVE -> if (selected) BottomBarLiveIconFilled else BottomBarLiveIconOutlined
    BottomNavItem.WATCHLATER -> if (selected) Icons.Filled.WatchLater else Icons.Outlined.WatchLater
    BottomNavItem.SETTINGS -> if (selected) Icons.Filled.Settings else Icons.Outlined.Settings
    BottomNavItem.PLUGINS -> if (selected) Icons.Filled.Extension else Icons.Outlined.Extension
}

@Composable
internal fun resolveHomeNavigationBarIcon(
    item: BottomNavItem,
    selected: Boolean
): ImageVector = resolveMiuixBottomNavigationIcon(item, selected)

@Composable
internal fun resolveSharedBottomBarIcon(
    item: BottomNavItem,
    selected: Boolean,
    iconStyle: SharedFloatingBottomBarIconStyle
): ImageVector {
    if (com.android.purebilibili.core.ui.LocalAppPhosphorDrawableResolver.current != null) {
        return ImageVector.vectorResource(resolvePhosphorBottomNavigationResource(item, selected))
    }
    return when (iconStyle) {
        SharedFloatingBottomBarIconStyle.MATERIAL -> resolveMaterialBottomBarIcon(item, selected)
        SharedFloatingBottomBarIconStyle.MIUIX -> resolveHomeNavigationBarIcon(item, selected)
    }
}

@Composable
private fun resolveSharedBottomBarSidebarIcon(
    iconStyle: SharedFloatingBottomBarIconStyle
): ImageVector = when (iconStyle) {
    SharedFloatingBottomBarIconStyle.MATERIAL -> Icons.AutoMirrored.Outlined.MenuOpen
    SharedFloatingBottomBarIconStyle.MIUIX ->
        resolveMiuixPreferredHomeNavigationIcon(tabId = "PARTITION")
}

@Composable
private fun BottomBarBlendedMiuixIcon(
    item: BottomNavItem,
    unreadCount: Int = 0,
    selectedAlpha: Float,
    contentDescription: String?,
    contentColor: Color,
    floatingCompactBadge: Boolean = false
) {
    val clampedSelectedAlpha = selectedAlpha.coerceIn(0f, 1f)
    CompositionLocalProvider(LocalContentColor provides contentColor) {
        BottomBarReminderBadgeAnchor(
            item = item,
            unreadCount = unreadCount,
            floatingCompact = floatingCompactBadge
        ) {
            val idleIcon = resolveHomeNavigationBarIcon(item, selected = false)
            val activeIcon = resolveHomeNavigationBarIcon(item, selected = true)
            if (idleIcon == activeIcon) {
                AppIcon(
                    imageVector = idleIcon,
                    contentDescription = contentDescription,
                    tint = contentColor,
                )
            } else {
                AppIcon(
                    imageVector = idleIcon,
                    contentDescription = contentDescription,
                    tint = contentColor,
                    modifier = Modifier.alpha(1f - clampedSelectedAlpha)
                )
                AppIcon(
                    imageVector = activeIcon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.alpha(clampedSelectedAlpha)
                )
            }
        }
    }
}

@Composable
private fun BottomBarBlendedMaterialIcon(
    item: BottomNavItem,
    unreadCount: Int = 0,
    selectedAlpha: Float,
    contentDescription: String?,
    contentColor: Color,
    floatingCompactBadge: Boolean = false
) {
    val clampedSelectedAlpha = selectedAlpha.coerceIn(0f, 1f)
    CompositionLocalProvider(LocalContentColor provides contentColor) {
        BottomBarReminderBadgeAnchor(
            item = item,
            unreadCount = unreadCount,
            floatingCompact = floatingCompactBadge
        ) {
            AppIcon(
                imageVector = resolveMaterialBottomBarIcon(item, selected = false),
                contentDescription = contentDescription,
                tint = contentColor,
                modifier = Modifier.alpha(1f - clampedSelectedAlpha)
            )
            AppIcon(
                imageVector = resolveMaterialBottomBarIcon(item, selected = true),
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.alpha(clampedSelectedAlpha)
            )
        }
    }
}

@Composable
internal fun BottomBarReminderBadgeAnchor(
    item: BottomNavItem?,
    unreadCount: Int = 0,
    modifier: Modifier = Modifier,
    floatingCompact: Boolean = false,
    badgeLift: Dp = 0.dp,
    content: @Composable BoxScope.() -> Unit
) {
    BottomBarReminderBadgeAnchor(
        badgeText = formatBottomBarDynamicReminderBadge(
            if (shouldShowBottomBarDynamicReminderBadge(item, unreadCount)) {
                unreadCount
            } else {
                0
            }
        ),
        modifier = modifier,
        floatingCompact = floatingCompact,
        badgeLift = badgeLift,
        content = content
    )
}

@Composable
private fun BottomBarReminderBadgeAnchor(
    badgeText: String?,
    modifier: Modifier = Modifier,
    // 紧凑玻璃栏保留上沿空间；徽标完整避开图标轮廓。
    floatingCompact: Boolean = false,
    badgeLift: Dp = 0.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val badgeSize = if (badgeText == "•") 7.dp else 18.dp
    val badgeTopOverhang = badgeSize / 2f + if (floatingCompact) 0.dp else 1.dp
    val badgeEndOverhang = badgeSize - 1.dp
    // 角标不撑大锚点测量边界，避免在 NavigationBarItem / 顶对齐 Column 中把图标和文字顶下去；
    // 仍以相对图标右上角偏移的方式绘制，保持与相邻标签像素级对齐。
    Layout(
        modifier = modifier,
        content = {
            Box(contentAlignment = Alignment.Center, content = content)
            if (badgeText != null) {
                BottomBarReminderBadge(badgeText = badgeText)
            }
        },
    ) { measurables, constraints ->
        val contentPlaceable = measurables[0].measure(constraints)
        val badgePlaceable = measurables.getOrNull(1)?.measure(
            constraints.copy(minWidth = 0, minHeight = 0),
        )
        layout(contentPlaceable.width, contentPlaceable.height) {
            contentPlaceable.placeRelative(0, 0)
            if (badgePlaceable != null) {
                val liftPx = badgeLift.coerceAtLeast(0.dp).roundToPx()
                val padX = badgeEndOverhang.roundToPx() / 2
                val padY = badgeTopOverhang.roundToPx() / 2 + liftPx
                badgePlaceable.placeRelative(
                    x = contentPlaceable.width + padX - badgePlaceable.width,
                    y = -padY,
                )
            }
        }
    }
}

@Composable
private fun BottomBarReminderBadge(
    badgeText: String,
    modifier: Modifier = Modifier,
) {
    val isDot = badgeText == "•"
    Box(
        modifier = modifier
            .then(
                if (isDot) {
                    Modifier.size(7.dp)
                } else {
                    Modifier.defaultMinSize(minWidth = 18.dp, minHeight = 18.dp)
                },
            )
            .background(iOSRed, CircleShape)
            .border(1.dp, AppSurfaceTokens.cardContainer(), CircleShape)
            .then(if (isDot) Modifier else Modifier.padding(horizontal = 4.dp, vertical = 1.dp)),
        contentAlignment = Alignment.Center,
    ) {
        // 红点模式画实心圆；数字模式保持最小 18dp 胶囊并在大字号下随内容延展避免裁切。
        if (!isDot) {
            AppText(
                text = badgeText,
                tapToCopyEnabled = false,
                color = OpticalContrastPalette.Highlight,
                style = appTabularNumberTextStyle(),
                fontSize = 9.sp,
                lineHeight = 11.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

internal fun resolveBottomBarSurfaceColor(
    surfaceColor: Color,
    blurEnabled: Boolean,
    blurIntensity: com.android.purebilibili.core.ui.blur.BlurIntensity
): Color {
    val alpha = if (blurEnabled) {
        BlurStyles.getBackgroundAlpha(blurIntensity)
    } else {
        return surfaceColor
    }
    return surfaceColor.copy(alpha = alpha)
}

internal fun shouldUseHomeCombinedClickable(
    item: BottomNavItem,
    isSelected: Boolean
): Boolean {
    return item == BottomNavItem.HOME && isSelected
}

internal enum class BottomBarPrimaryTapAction {
    Navigate,
    HomeReselect
}

internal fun resolveBottomBarPrimaryTapAction(
    item: BottomNavItem,
    isSelected: Boolean
): BottomBarPrimaryTapAction {
    return if (item == BottomNavItem.HOME && isSelected) {
        BottomBarPrimaryTapAction.HomeReselect
    } else {
        BottomBarPrimaryTapAction.Navigate
    }
}

internal fun performBottomBarPrimaryTap(
    item: BottomNavItem,
    isSelected: Boolean,
    haptic: (HapticType) -> Unit,
    onNavigate: () -> Unit,
    onHomeReselect: () -> Unit
) {
    haptic(HapticType.LIGHT)
    when (resolveBottomBarPrimaryTapAction(item, isSelected)) {
        BottomBarPrimaryTapAction.Navigate -> onNavigate()
        BottomBarPrimaryTapAction.HomeReselect -> onHomeReselect()
    }
}

internal fun performMaterialBottomBarTap(
    haptic: (HapticType) -> Unit,
    onClick: () -> Unit
) {
    haptic(HapticType.LIGHT)
    onClick()
}

internal fun shouldAcceptBottomBarTap(
    tappedItem: BottomNavItem,
    lastTappedItem: BottomNavItem?,
    currentTimeMillis: Long,
    lastTapTimeMillis: Long,
    debounceWindowMillis: Long
): Boolean {
    if (lastTappedItem == null) return true
    if (tappedItem != lastTappedItem) return true
    return currentTimeMillis - lastTapTimeMillis > debounceWindowMillis
}

internal fun shouldUseBottomReselectCombinedClickable(
    item: BottomNavItem,
    isSelected: Boolean
): Boolean {
    return isSelected && item == BottomNavItem.DYNAMIC
}

internal data class BottomBarItemColorBinding(
    val colorIndex: Int,
    val hasCustomAccent: Boolean
)

internal fun resolveBottomBarItemColorBinding(
    item: BottomNavItem,
    itemColorIndices: Map<String, Int>
): BottomBarItemColorBinding {
    if (itemColorIndices.isEmpty()) {
        return BottomBarItemColorBinding(colorIndex = 0, hasCustomAccent = false)
    }

    val match = resolveBottomNavItemLookupKeys(item).firstNotNullOfOrNull { key ->
        itemColorIndices[key]
    }
    return if (match != null) {
        BottomBarItemColorBinding(colorIndex = match, hasCustomAccent = true)
    } else {
        BottomBarItemColorBinding(colorIndex = 0, hasCustomAccent = false)
    }
}

internal fun resolveBottomBarSelectedContentColor(
    item: BottomNavItem,
    binding: BottomBarItemColorBinding,
    themeColor: Color
): Color {
    return if (binding.hasCustomAccent) {
        BottomBarColors.getColorByIndex(binding.colorIndex)
    } else {
        themeColor
    }
}

internal fun resolveAndroidNativeBottomBarItemContentColor(
    contentColorOverride: Color?,
    animatedContentColor: Color
): Color {
    return contentColorOverride ?: animatedContentColor
}

internal fun resolveBottomBarSlidingContentColor(
    unselectedColor: Color,
    selectedColor: Color,
    selectionFraction: Float,
    isPending: Boolean
): Color {
    val fraction = selectionFraction.coerceIn(0f, 1f)
    if (isPending) return selectedColor
    return lerpColor(
        start = unselectedColor,
        stop = selectedColor,
        fraction = fraction
    )
}

internal fun resolveBottomBarReadableContentColor(
    isLightMode: Boolean,
    liquidGlassProgress: Float,
    contentLuminance: Float
): Color {
    if (isLightMode) {
        return OpticalContrastPalette.Shadow
    }
    val shouldUseDarkForeground = liquidGlassProgress >= 0.62f && contentLuminance > 0.6f
    return if (shouldUseDarkForeground) {
        OpticalContrastPalette.Shadow.copy(alpha = 0.82f)
    } else {
        OpticalContrastPalette.Highlight.copy(
            alpha = if (liquidGlassProgress < 0.35f) 0.97f else 0.95f
        )
    }
}

internal fun resolveIos26BottomIndicatorGrayColor(isDarkTheme: Boolean): Color {
    return if (isDarkTheme) {
        // Dark mode: brighter neutral gray to float above dark glass.
        iOSSystemGray3
    } else {
        // Light mode: deeper neutral gray to stay visible on bright background.
        iOSSystemGray
    }
}
