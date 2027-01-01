// 文件路径: feature/home/components/HomeHeader.kt
package com.android.purebilibili.feature.home.components

import com.android.purebilibili.core.ui.liquidglass.primitives.withGlassCorners
import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.components.AppElasticElevationHost
import com.android.purebilibili.core.ui.components.AppElasticElevationScope
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.appElasticPress
import com.android.purebilibili.core.ui.components.rememberAppElasticElevationScope
import com.android.purebilibili.core.ui.components.rememberAppElasticPressState
import kotlin.math.roundToInt
import com.android.purebilibili.core.ui.components.AppSearchEntry

import com.android.purebilibili.core.ui.AppSpacingTokens
import com.android.purebilibili.core.ui.AppTopChromePolicy
import com.android.purebilibili.core.ui.resolveAppSearchGlyphOpticalScale
import com.android.purebilibili.core.ui.blur.ProgressiveFadeDefaults
import com.android.purebilibili.core.ui.AppTopTabPresentation
import com.android.purebilibili.core.theme.AppUiStyle
import com.android.purebilibili.core.theme.LocalAppUiStyle
import com.android.purebilibili.core.ui.AppSemanticIconFamily
import com.android.purebilibili.core.ui.resolveAppInboxIcon
import com.android.purebilibili.core.ui.resolveAppSearchIcon
import com.android.purebilibili.core.ui.resolveAppSettingsIcon
import com.android.purebilibili.core.ui.rememberAppSemanticVisualPolicy
import com.android.purebilibili.core.ui.rememberAppTopChromePolicy
import com.android.purebilibili.core.ui.rememberContentCardSurfaceSpec

import com.android.purebilibili.core.ui.OpticalContrastPalette
import com.android.purebilibili.feature.home.HomeVisualPalette
import com.android.purebilibili.feature.home.resolveHomeTopSearchRowMetrics

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import com.android.purebilibili.core.ui.components.appActionClickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.snap
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance  //  状态栏亮度计算
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.zIndex
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.purebilibili.core.ui.components.AppExactTouchTargets
import com.android.purebilibili.core.ui.LocalComponentMotionEnabled
import com.android.purebilibili.core.ui.LocalSystemReduceMotion
import com.android.purebilibili.core.ui.transition.navigationReturnLandingPressureSpec
import com.android.purebilibili.core.ui.rememberVisualWorkActive
import com.android.purebilibili.core.util.HapticType
import com.android.purebilibili.core.util.rememberHapticFeedback
import com.android.purebilibili.feature.home.UserState
import com.android.purebilibili.feature.home.HomeHeaderControl
import com.android.purebilibili.navigation3.neighborMotionModifier
import com.android.purebilibili.feature.home.HomeHeaderReturn
import com.android.purebilibili.core.store.LiquidGlassStyle
import com.android.purebilibili.navigation3.BiliPaiNavKey
import com.android.purebilibili.navigation3.SystemWindowCardSource
import com.android.purebilibili.navigation3.anchorModifier
import com.android.purebilibili.navigation3.rememberSystemWindowControlSource
import dev.chrisbanes.haze.HazeState
import com.android.purebilibili.core.ui.blur.shouldAllowDirectHazeLiquidGlassFallback
import com.android.purebilibili.core.ui.blur.shouldAllowHomeChromeLiquidGlass
import com.android.purebilibili.core.ui.blur.resolveUnifiedBlurredEdgeTreatment
import com.android.purebilibili.core.ui.blur.unifiedBlur
import com.android.purebilibili.core.ui.blur.BlurStyles
import com.android.purebilibili.core.ui.blur.BlurIntensity
import com.android.purebilibili.core.ui.blur.currentUnifiedBlurIntensity
import com.android.purebilibili.core.ui.blur.BlurSurfaceType
import com.android.purebilibili.core.ui.performance.isLowBlurBudgetForced
import com.android.purebilibili.core.ui.adaptive.MotionTier
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.motion.AppMotionTokens
import com.android.purebilibili.core.store.HomeHeaderBlurMode
import com.android.purebilibili.core.store.HomeSettings
import com.android.purebilibili.core.store.HomeTopLayoutOrder

import com.android.purebilibili.core.store.HomeTopRightAction
import com.android.purebilibili.core.store.BottomBarLiquidGlassPreset

import com.android.purebilibili.feature.home.resolveHomeTopCategories
import com.android.purebilibili.feature.home.resolveHomeTopCollapsedHandleHeight
import com.android.purebilibili.feature.home.resolveHomeTopTabPresentationHeight
import com.android.purebilibili.feature.home.HomeGlassResolvedColors
import com.android.purebilibili.feature.home.rememberHomeGlassChromeColors
import com.android.purebilibili.feature.home.resolveHomeGlassChromeStyle
import com.android.purebilibili.feature.home.resolveHomeGlassPillStyle
import com.android.purebilibili.feature.home.components.liquid.vibrancy
import com.android.purebilibili.core.store.resolveGlobalLiquidGlassReuseEnabled
import com.android.purebilibili.core.store.resolveHomeHeaderBlurEnabled
import com.android.purebilibili.navigation.resolveAppNavigationAppearance
import java.io.File
import top.yukonga.miuix.kmp.icon.MiuixIcons
import com.android.purebilibili.core.ui.toCachedImageVector
import top.yukonga.miuix.kmp.icon.symbol.Messages
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.icon.symbol.Settings
import top.yukonga.miuix.kmp.blur.drawBackdrop as miuixDrawBackdrop
import top.yukonga.miuix.kmp.blur.blur as miuixBlur
import top.yukonga.miuix.kmp.blur.ProgressiveBlur

private const val HOME_HEADER_LIQUID_GLASS_ALPHA = 0.10f

internal data class HomeTopActionIcons(
    val search: androidx.compose.ui.graphics.vector.ImageVector,
    val settings: androidx.compose.ui.graphics.vector.ImageVector,
    val inbox: androidx.compose.ui.graphics.vector.ImageVector,
)

internal fun resolveHomeTopActionIcons(iconFamily: AppSemanticIconFamily): HomeTopActionIcons =
    when (iconFamily) {
        AppSemanticIconFamily.MATERIAL -> HomeTopActionIcons(
            search = resolveAppSearchIcon(),
            settings = resolveAppSettingsIcon(),
            inbox = resolveAppInboxIcon(),
        )
        AppSemanticIconFamily.MIUIX -> HomeTopActionIcons(
            search = MiuixIcons.Symbol.Search.toCachedImageVector(),
            settings = MiuixIcons.Symbol.Settings.toCachedImageVector(),
            inbox = MiuixIcons.Symbol.Messages.toCachedImageVector(),
        )
    }

internal data class HomeTopChromeMotionPolicy(
    val isScrolling: Boolean,
    val isTransitionRunning: Boolean
)

private val SkinHeaderBottomFeatherBrush = Brush.verticalGradient(
    0.00f to Color.Black,
    0.56f to Color.Black,
    0.82f to Color.Black.copy(alpha = 0.44f),
    1.00f to Color.Transparent,
)

internal data class HomeTopLinkedBottomBarAppearance(
    val isFloating: Boolean,
    val blurEnabled: Boolean,
    val liquidGlassEnabled: Boolean
)

internal fun shouldExportHomeTopActionIconThroughLiquidGlass(
    usesMatchedTopControls: Boolean,
    renderMode: HomeTopChromeRenderMode,
    hasBackdrop: Boolean,
): Boolean = usesMatchedTopControls &&
    hasBackdrop &&
    (
        renderMode == HomeTopChromeRenderMode.LIQUID_GLASS_BACKDROP ||
            renderMode == HomeTopChromeRenderMode.LIQUID_GLASS_HAZE
    )

internal fun resolveHomeSkinSearchSurfaceColor(
    defaultSurfaceColor: Color,
    skinTint: Color?,
    useUnifiedTopPanel: Boolean
): Color {
    if (skinTint == null || useUnifiedTopPanel) return defaultSurfaceColor
    val targetAlpha = defaultSurfaceColor.alpha.coerceAtLeast(0.72f)
    return androidx.compose.ui.graphics.lerp(
        start = defaultSurfaceColor.copy(alpha = targetAlpha),
        stop = skinTint.copy(alpha = targetAlpha),
        fraction = 0.36f
    )
}

internal fun resolveHomeSkinTopTabContentColor(
    topAtmosphereTint: Color,
    explicitForegroundTint: Color = Color.Unspecified,
    colorMode: String? = null,
    hasTopAtmosphereImage: Boolean = false,
    darkTheme: Boolean = false
): Color {
    if (explicitForegroundTint != Color.Unspecified) {
        return explicitForegroundTint.copy(alpha = 0.96f)
    }
    when (colorMode?.trim()?.lowercase()) {
        "light" -> return HomeVisualPalette.IosDarkChrome.copy(alpha = 0.96f)
        "dark" -> return OpticalContrastPalette.Highlight.copy(alpha = 0.98f)
    }
    if (hasTopAtmosphereImage && darkTheme && topAtmosphereTint.luminance() < 0.55f) {
        return OpticalContrastPalette.Highlight.copy(alpha = 0.98f)
    }
    return if (topAtmosphereTint.luminance() < 0.68f) {
        OpticalContrastPalette.Highlight.copy(alpha = 0.98f)
    } else {
        HomeVisualPalette.IosDarkChrome.copy(alpha = 0.96f)
    }
}

internal fun resolveHomeSkinTopTabUnselectedContentColor(contentColor: Color): Color =
    contentColor.copy(alpha = if (contentColor.luminance() > 0.5f) 0.84f else 0.78f)

internal fun resolveHomeSkinTopTabIndicatorColor(contentColor: Color): Color =
    contentColor.copy(alpha = maxOf(contentColor.alpha, 0.92f))

internal fun resolveHomeSkinTopTabRowHeight(): Dp = AppSpacingTokens.TripleExtraLarge - AppSpacingTokens.Micro

internal enum class HomeTopChromeRenderMode {
    PLAIN,
    BLUR,
    LIQUID_GLASS_HAZE,
    LIQUID_GLASS_BACKDROP
}

internal enum class HomeTopChromeSurfaceTreatment {
    STRUCTURED_GLASS,
    FLAT_GLASS
}

internal fun resolveHomeTopLinkedBottomBarAppearance(
    homeSettings: HomeSettings?,
    presentation: AppTopTabPresentation,
): HomeTopLinkedBottomBarAppearance {
    val resolvedHomeSettings = homeSettings ?: HomeSettings()
    val navigationAppearance = resolveAppNavigationAppearance(
        homeSettings = resolvedHomeSettings,
    )
    return HomeTopLinkedBottomBarAppearance(
        isFloating = navigationAppearance.bottomBarFloating,
        blurEnabled = navigationAppearance.bottomBarBlurEnabled && !(
            presentation == AppTopTabPresentation.MATERIAL_UNDERLINE &&
                !resolvedHomeSettings.homeTopGlassEnabled
            ),
        liquidGlassEnabled = resolveHomeTopChromeLiquidGlassEnabled(
            homeSettings = resolvedHomeSettings,
        )
    )
}

internal fun shouldUseLegacyHomeTopTabs(
    liquidGlassEnabled: Boolean,
    bottomBarFloating: Boolean,
): Boolean = !liquidGlassEnabled && !bottomBarFloating

/** 与底栏红点共用哨兵值：-1 表示"有未读但不显示数字"。 */
internal const val HOME_TOP_RIGHT_BADGE_DOT = -1

internal fun formatHomeTopRightUnreadBadge(
    action: HomeTopRightAction,
    unreadCount: Int
): String? {
    if (action != HomeTopRightAction.INBOX || unreadCount == 0) return null
    if (unreadCount == HOME_TOP_RIGHT_BADGE_DOT) return "•"
    return if (unreadCount > 99) "99+" else unreadCount.toString()
}

internal data class HomeTopRightUnreadBadgeLayout(
    val offsetX: Dp,
    val offsetY: Dp,
    val reservedEndWidth: Dp,
    val minWidth: Dp,
    val minHeight: Dp,
    val horizontalPadding: Dp,
    val verticalPadding: Dp
)

internal fun resolveHomeTopRightUnreadBadgeLayout(): HomeTopRightUnreadBadgeLayout {
    return HomeTopRightUnreadBadgeLayout(
        offsetX = AppSpacingTokens.None,
        offsetY = AppSpacingTokens.None,
        reservedEndWidth = AppSpacingTokens.Small + AppSpacingTokens.Micro / 2,
        minWidth = AppSpacingTokens.Large + AppSpacingTokens.Micro,
        minHeight = AppSpacingTokens.Large + AppSpacingTokens.Micro,
        horizontalPadding = AppSpacingTokens.ExtraSmall + AppSpacingTokens.Micro / 2,
        verticalPadding = AppSpacingTokens.Micro / 2
    )
}

internal fun resolveHomeTopRightActionSlotWidth(
    buttonSize: Dp,
    badgeLayout: HomeTopRightUnreadBadgeLayout,
    hasUnreadBadge: Boolean
): Dp = if (hasUnreadBadge) buttonSize + badgeLayout.reservedEndWidth else buttonSize

internal fun resolveHomeTopRightActionContentDescription(
    action: HomeTopRightAction,
    unreadCount: Int
): String {
    if (action != HomeTopRightAction.INBOX || unreadCount == 0) return action.label
    if (unreadCount == HOME_TOP_RIGHT_BADGE_DOT) return com.android.purebilibili.feature.home.w11HomeStr(R.string.w11_header_unread_dot_fmt, "${action.label}，有未读消息", action.label)
    val badgeText = formatHomeTopRightUnreadBadge(action, unreadCount) ?: return action.label
    return com.android.purebilibili.feature.home.w11HomeStr(R.string.w11_header_unread_count_fmt, "${action.label}，$badgeText 条未读", action.label, badgeText)
}

internal fun resolveHomeTopChromeLiquidGlassEnabled(
    homeSettings: HomeSettings?,
): Boolean {
    val resolvedHomeSettings = homeSettings ?: HomeSettings()
    return resolveGlobalLiquidGlassReuseEnabled(
        androidNativeLiquidGlassEnabled = resolvedHomeSettings.homeTopGlassEnabled,
    )
}

internal fun resolveHomeTopTabIndicatorLiquidGlassEnabled(
    homeSettings: HomeSettings?,
): Boolean {
    return resolveHomeTopChromeLiquidGlassEnabled(homeSettings)
}

internal fun resolveHomeTopSearchLiquidGlassEnabled(
    homeSettings: HomeSettings?,
): Boolean {
    return homeSettings?.homeSearchGlassEnabled == true
}

internal fun resolveHomeTopChromeMaterialMode(
    isHeaderBlurEnabled: Boolean,
    isBottomBarBlurEnabled: Boolean,
    isLiquidGlassEnabled: Boolean,
    isProgressiveTopBlurEnabled: Boolean = false,
): TopTabMaterialMode {
    return when {
        isLiquidGlassEnabled -> TopTabMaterialMode.LIQUID_GLASS
        isProgressiveTopBlurEnabled || isHeaderBlurEnabled || isBottomBarBlurEnabled -> TopTabMaterialMode.BLUR
        else -> TopTabMaterialMode.PLAIN
    }
}

internal fun resolveHomeTopChromeRenderMode(
    materialMode: TopTabMaterialMode,
    isGlassSupported: Boolean,
    hasBackdrop: Boolean,
    hasHazeState: Boolean,
    allowHazeLiquidGlassFallback: Boolean = true
): HomeTopChromeRenderMode {
    return when (materialMode) {
        TopTabMaterialMode.PLAIN -> HomeTopChromeRenderMode.PLAIN
        TopTabMaterialMode.BLUR -> HomeTopChromeRenderMode.BLUR
        TopTabMaterialMode.LIQUID_GLASS -> when {
            isGlassSupported && hasBackdrop -> HomeTopChromeRenderMode.LIQUID_GLASS_BACKDROP
            isGlassSupported && hasHazeState && allowHazeLiquidGlassFallback ->
                HomeTopChromeRenderMode.LIQUID_GLASS_HAZE
            hasHazeState -> HomeTopChromeRenderMode.BLUR
            else -> HomeTopChromeRenderMode.PLAIN
        }
    }
}

@Suppress("UNUSED_PARAMETER")
internal fun shouldDrawHomeTopSearchLegacyHighlight(
    presentation: AppTopTabPresentation,
    useUnifiedTopPanel: Boolean,
    renderMode: HomeTopChromeRenderMode,
    refractionOverlayAlpha: Float
): Boolean = false

internal fun resolveHomeTopChromeSurfaceTreatment(
    renderMode: HomeTopChromeRenderMode,
    preferFlatGlass: Boolean
): HomeTopChromeSurfaceTreatment {
    if (!preferFlatGlass) return HomeTopChromeSurfaceTreatment.STRUCTURED_GLASS
    return when (renderMode) {
        HomeTopChromeRenderMode.LIQUID_GLASS_BACKDROP,
        HomeTopChromeRenderMode.LIQUID_GLASS_HAZE -> HomeTopChromeSurfaceTreatment.FLAT_GLASS
        HomeTopChromeRenderMode.BLUR,
        HomeTopChromeRenderMode.PLAIN -> HomeTopChromeSurfaceTreatment.STRUCTURED_GLASS
    }
}

internal fun resolveHomeHeaderSurfaceAlpha(
    isGlassEnabled: Boolean,
    blurEnabled: Boolean,
    blurIntensity: BlurIntensity
): Float {
    if (!blurEnabled) return 1f
    if (isGlassEnabled) return HOME_HEADER_LIQUID_GLASS_ALPHA
    return BlurStyles.getBackgroundAlpha(blurIntensity)
}

internal fun resolveHomeTopBlurContainerAlpha(
    blurIntensity: BlurIntensity
): Float = BlurStyles.getBackgroundAlpha(blurIntensity)

internal fun resolveHomeTopTabOverlayAlpha(
    materialMode: TopTabMaterialMode,
    isTabFloating: Boolean,
    containerAlpha: Float
): Float {
    return when (materialMode) {
        TopTabMaterialMode.PLAIN -> if (isTabFloating) containerAlpha else 1f
        TopTabMaterialMode.BLUR -> containerAlpha
        TopTabMaterialMode.LIQUID_GLASS -> containerAlpha
    }
}

internal fun resolveHomeTopTabVerticalPaddingDp(isTabFloating: Boolean): Float {
    // Keep a hairline inset so floating glass doesn't weld to the reserved track edge.
    return if (isTabFloating) 1f else 0f
}

internal fun resolveNonNegativeHomeTopPadding(padding: Dp): Dp = padding.coerceAtLeast(AppSpacingTokens.None)

internal fun resolveHomeTopTabYOffsetDp(isTabFloating: Boolean): Float {
    // Mild lift toward search; list padding subtracts the same amount so tabs↔cards stays even.
    return if (isTabFloating) (-2f) else 0f
}

internal fun resolveHomeTopSearchBarHeight(
    chromePolicy: AppTopChromePolicy,
    nativeMiuixSearch: Boolean = false,
): Dp {
    val presetHeight = resolveHomeTopPresetStyle(chromePolicy, labelMode = 2).searchBarHeight
    return if (nativeMiuixSearch) maxOf(presetHeight, top.yukonga.miuix.kmp.basic.SearchBarDefaults.InputFieldMinHeight)
        else presetHeight
}

internal data class HomeHeaderScrollLayout(
    val searchBarHeightPx: Float,
    val searchAlpha: Float,
    val tabRowHeightPx: Float,
    val tabAlpha: Float
)

internal data class HomeTopPinnedChromeLayout(
    val tabTop: Dp,
    val searchTop: Dp,
    val blurHeight: Dp
)

internal fun resolveHomeTopPinnedChromeLayout(
    statusBarHeight: Dp,
    visibleSearchHeight: Dp,
    tabRowHeight: Dp,
    searchToTabsSpacing: Dp,
    renderMode: HomeTopChromeRenderMode,
    includeTabInBlur: Boolean = true,
): HomeTopPinnedChromeLayout {
    val visibleSearchBlockHeight = if (visibleSearchHeight > AppSpacingTokens.None) {
        searchToTabsSpacing + visibleSearchHeight
    } else {
        AppSpacingTokens.None
    }
    val visibleChromeHeight = statusBarHeight + visibleSearchBlockHeight +
        if (includeTabInBlur) tabRowHeight else AppSpacingTokens.None
    return HomeTopPinnedChromeLayout(
        tabTop = statusBarHeight + visibleSearchBlockHeight,
        searchTop = statusBarHeight,
        blurHeight = if (renderMode == HomeTopChromeRenderMode.PLAIN) AppSpacingTokens.None else visibleChromeHeight
    )
}

internal fun resolveHomeTopSearchRevealDeadZone(
    chromePolicy: AppTopChromePolicy,
): Dp {
    return resolveHomeTopPresetStyle(chromePolicy, labelMode = 2).searchRevealDeadZone
}

internal fun resolveHomeTopSearchContentTranslationYPx(
    searchRevealFraction: Float,
    searchBarHeightPx: Float,
): Float = -searchBarHeightPx.coerceAtLeast(0f) * (1f - searchRevealFraction.coerceIn(0f, 1f))

internal fun resolveHomeHeaderScrollLayout(
    headerOffsetPx: Float,
    searchBarHeightPx: Float,
    searchCollapseDistancePx: Float,
    tabRowHeightPx: Float,
    isHeaderCollapseEnabled: Boolean,
): HomeHeaderScrollLayout {
    if (!isHeaderCollapseEnabled) {
        return HomeHeaderScrollLayout(
            searchBarHeightPx = searchBarHeightPx,
            searchAlpha = 1f,
            tabRowHeightPx = tabRowHeightPx,
            tabAlpha = 1f
        )
    }
    val effectiveCollapseDistancePx = searchCollapseDistancePx.coerceAtLeast(searchBarHeightPx)
    val revealFraction = if (effectiveCollapseDistancePx > 0f) {
        (1f + headerOffsetPx / effectiveCollapseDistancePx).coerceIn(0f, 1f)
    } else {
        0f
    }
    // 整段行高与间距共享进度，不设置恢复死区，也不把行内容压缩或淡出。
    return HomeHeaderScrollLayout(
        searchBarHeightPx = searchBarHeightPx.coerceAtLeast(0f) * revealFraction,
        searchAlpha = if (revealFraction > 0f && searchBarHeightPx > 0f) 1f else 0f,
        tabRowHeightPx = tabRowHeightPx,
        tabAlpha = 1f
    )
}

internal fun resolveHomeTopTabRowHeight(
    isTabFloating: Boolean,
    chromePolicy: AppTopChromePolicy,
    labelMode: Int = com.android.purebilibili.core.store.SettingsManager.TopTabLabelMode.TEXT_ONLY
): Dp {
    if (isTabFloating) return FloatingBottomBarDefaultShellHeight
    val style = resolveHomeTopPresetStyle(chromePolicy, labelMode)
    return style.tabRowHeightDocked
}

internal fun resolveHomeTopSearchRowHorizontalPadding(
    chromePolicy: AppTopChromePolicy,
): Dp {
    return resolveHomeTopPresetStyle(chromePolicy, labelMode = 2).searchRowHorizontalPadding
}

internal fun resolveHomeTopSearchPillHeight(
    chromePolicy: AppTopChromePolicy,
): Dp = chromePolicy.compactChromeSpec.primaryHeightDp.dp

internal fun resolveHomeTopSearchContentHorizontalPadding(
    chromePolicy: AppTopChromePolicy,
): Dp {
    return resolveHomeTopPresetStyle(chromePolicy, labelMode = 2).searchContentHorizontalPadding
}

internal fun resolveHomeTopSearchIconTextGap(
    chromePolicy: AppTopChromePolicy,
): Dp {
    return resolveHomeTopPresetStyle(chromePolicy, labelMode = 2).searchIconTextGap
}

internal fun resolveHomeTopSearchContainerShape(
    @Suppress("UNUSED_PARAMETER") chromePolicy: AppTopChromePolicy,
): Shape {
    return resolveSharedBottomBarCapsuleShape()
}

internal fun resolveHomeTopEdgeButtonShape(
    @Suppress("UNUSED_PARAMETER") chromePolicy: AppTopChromePolicy,
): Shape = CircleShape

/**
 * 顶部行统一控件高度：头像、搜索胶囊、设置按钮共用（36dp），两主题一致。
 * 与下方分栏 tab 行（32/36dp）保持同一视觉尺度。
 */
internal fun resolveHomeTopEdgeControlHeight(): Dp =
    AppSpacingTokens.DoubleExtraLarge + AppSpacingTokens.ExtraSmall

internal fun resolveHomeTopAvatarOuterSize(): Dp = resolveHomeTopEdgeControlHeight()

internal fun resolveHomeTopAvatarInnerSize(): Dp = resolveHomeTopEdgeControlHeight()

internal fun resolveHomeTopSettingsButtonSize(
    @Suppress("UNUSED_PARAMETER") chromePolicy: AppTopChromePolicy,
): Dp {
    // 与头像、搜索胶囊统一控件高度（36dp），两主题一致。
    return resolveHomeTopEdgeControlHeight()
}

internal fun resolveHomeTopSettingsIconSize(
    chromePolicy: AppTopChromePolicy,
): Dp {
    return if (chromePolicy.tabPresentation == AppTopTabPresentation.TONAL_CAPSULE) {
        resolveHomeTopPresetStyle(chromePolicy, labelMode = 2)
            .actionIconSizeDocked
            .coerceAtMost(18.dp)
    } else {
        AppSpacingTokens.Large + AppSpacingTokens.Micro
    }
}

internal fun resolveHomeTopEdgeControlGap(
    chromePolicy: AppTopChromePolicy,
    liquidGlassEnabled: Boolean = false,
): Dp {
    val baseGap = resolveHomeTopPresetStyle(chromePolicy, labelMode = 2).edgeControlGap
    return if (liquidGlassEnabled) maxOf(baseGap, AppSpacingTokens.Small) else baseGap
}

internal fun shouldUseUnifiedHomeTopPanel(chromePolicy: AppTopChromePolicy): Boolean {
    return resolveHomeTopPresetStyle(chromePolicy, labelMode = 2).useUnifiedPanel
}

internal fun shouldUseDetachedHomeTopTabDock(
    presentation: AppTopTabPresentation,
    liquidGlassEnabled: Boolean = true,
): Boolean {
    if (!liquidGlassEnabled) return false
    return presentation != AppTopTabPresentation.MATERIAL_UNDERLINE
}

internal fun resolveHomeTopUnifiedPanelHorizontalPadding(chromePolicy: AppTopChromePolicy): Dp {
    return resolveHomeTopPresetStyle(chromePolicy, labelMode = 2).unifiedPanelHorizontalPadding
}

internal fun resolveHomeTopUnifiedPanelInnerPadding(
    chromePolicy: AppTopChromePolicy,
    collapsedIntoStatusBar: Boolean = false
): Dp {
    if (collapsedIntoStatusBar) return AppSpacingTokens.Micro
    return resolveHomeTopPresetStyle(chromePolicy, labelMode = 2).unifiedPanelInnerPadding
}

internal fun shouldRenderHomeTopUnifiedPanelChrome(
    searchHeightDp: Float,
    tabHeightDp: Float,
    integratedCollapsedTopBar: Boolean,
    minVisibleHeightDp: Float = 0.5f
): Boolean {
    return integratedCollapsedTopBar ||
        searchHeightDp > minVisibleHeightDp ||
        tabHeightDp > minVisibleHeightDp
}

internal fun resolveHomeTopUnifiedPanelCornerRadius(
    chromePolicy: AppTopChromePolicy,
    collapsedIntoStatusBar: Boolean = false
): Dp {
    if (collapsedIntoStatusBar) return AppSpacingTokens.None
    return resolveHomeTopPresetStyle(chromePolicy, labelMode = 2).unifiedPanelCornerRadius
}

internal fun resolveHomeTopReservedContentBottomGap(
    chromePolicy: AppTopChromePolicy,
): Dp {
    return resolveHomeTopPresetStyle(chromePolicy, labelMode = 2).reservedContentBottomGap
}

internal fun resolveHomeTopEmbeddedTabHorizontalPadding(chromePolicy: AppTopChromePolicy): Dp {
    return resolveHomeTopPresetStyle(chromePolicy, labelMode = 2).embeddedTabHorizontalPadding
}

internal fun resolveHomeTopTabHorizontalPadding(
    @Suppress("UNUSED_PARAMETER") isTabFloating: Boolean,
    chromePolicy: AppTopChromePolicy,
): Dp {
    // 分栏轨道与搜索行共用同一水平内边距，保证 tab 与顶部三控件左右对齐。
    return resolveHomeTopSearchRowHorizontalPadding(chromePolicy)
}

/**
 * 顶部三控件（头像 + 搜索胶囊 + 设置按钮）在屏幕上的合计宽度。
 * 搜索胶囊 weight 撑满整行，合计宽度即整行内容宽度；复用于下方分栏 tab 的
 * 最大宽度（左右对齐约束）。
 */
internal fun resolveHomeTopControlsContentWidthDp(
    containerWidthDp: Dp,
    chromePolicy: AppTopChromePolicy,
): Dp {
    val rowPadding = resolveHomeTopSearchRowHorizontalPadding(chromePolicy)
    return (containerWidthDp - rowPadding * 2f).coerceAtLeast(AppSpacingTokens.None)
}

internal fun resolveHomeTopSearchToTabsSpacing(
    chromePolicy: AppTopChromePolicy,
): Dp {
    return resolveHomeTopPresetStyle(chromePolicy, labelMode = 2).searchToTabsSpacing
}

internal fun resolveHomeTopTabsToContentSpacing(
    chromePolicy: AppTopChromePolicy,
): Dp {
    return resolveHomeTopPresetStyle(chromePolicy, labelMode = 2).tabsToContentSpacing
}

internal fun resolveHomeTopSearchCollapseExtraSpacing(
    chromePolicy: AppTopChromePolicy,
): Dp {
    return resolveHomeTopPresetStyle(chromePolicy, labelMode = 2).searchCollapseExtraSpacing
}

internal fun resolveHomeTopSearchCollapseDistance(
    searchBarHeight: Dp,
    chromePolicy: AppTopChromePolicy,
): Dp {
    return searchBarHeight +
        resolveHomeTopSearchToTabsSpacing(chromePolicy) +
        resolveHomeTopSearchCollapseExtraSpacing(chromePolicy)
}

internal fun shouldUseIntegratedCollapsedHomeTopBar(
    searchRevealFraction: Float,
    presentation: AppTopTabPresentation,
): Boolean {
    return presentation == AppTopTabPresentation.MOVING_CAPSULE && searchRevealFraction <= 0.02f
}

internal fun resolveHomeTopContinuousSlabOverlap(
    chromePolicy: AppTopChromePolicy,
): Dp {
    return resolveHomeTopPresetStyle(chromePolicy, labelMode = 2).continuousSlabOverlap
}

internal fun resolveHomeTopContinuousSlabShape(): Shape {
    return RoundedCornerShape(bottomStart = AppSpacingTokens.Medium, bottomEnd = AppSpacingTokens.Medium)
}

internal fun resolveHomeTopReservedListPadding(
    statusBarHeight: Dp,
    searchBarHeight: Dp,
    tabRowHeight: Dp,
    chromePolicy: AppTopChromePolicy,
    isTabFloating: Boolean = false
): Dp {
    val useUnifiedPanel = shouldUseUnifiedHomeTopPanel(chromePolicy)
    val searchToTabs = resolveHomeTopSearchToTabsSpacing(chromePolicy)
    val tabsToContent = resolveHomeTopTabsToContentSpacing(chromePolicy)
    // Floating dock is shifted up via [resolveHomeTopTabYOffsetDp]; fold the same delta into
    // list padding so the visual gap under the dock matches [tabsToContent], not tabsToContent+|offset|.
    val floatingDockLift = resolveHomeTopTabYOffsetDp(isTabFloating).dp
    val chromeHeight = if (useUnifiedPanel) {
        searchBarHeight +
            tabRowHeight +
            (resolveHomeTopUnifiedPanelInnerPadding(chromePolicy) * 2) +
            searchToTabs
    } else {
        searchBarHeight + searchToTabs + tabRowHeight
    }
    return statusBarHeight + chromeHeight + tabsToContent + floatingDockLift
}

internal fun resolveHomeTopBlurContainerColors(
    colors: HomeGlassResolvedColors,
    surfaceColor: Color,
    blurIntensity: BlurIntensity
): HomeGlassResolvedColors {
    return colors.copy(
        containerColor = resolveBottomBarSurfaceColor(
            surfaceColor = surfaceColor,
            blurEnabled = true,
            blurIntensity = blurIntensity
        )
    )
}

internal fun resolveHomeTopBlurSurfaceType(
    renderMode: HomeTopChromeRenderMode
): BlurSurfaceType {
    return when (renderMode) {
        HomeTopChromeRenderMode.BLUR -> BlurSurfaceType.HEADER
        else -> BlurSurfaceType.HEADER
    }
}

internal fun resolveHomeTopContinuousSlabRenderMode(
    renderMode: HomeTopChromeRenderMode,
): HomeTopChromeRenderMode {
    return when (renderMode) {
        HomeTopChromeRenderMode.BLUR -> HomeTopChromeRenderMode.BLUR
        HomeTopChromeRenderMode.LIQUID_GLASS_BACKDROP -> HomeTopChromeRenderMode.LIQUID_GLASS_BACKDROP
        HomeTopChromeRenderMode.LIQUID_GLASS_HAZE -> HomeTopChromeRenderMode.LIQUID_GLASS_HAZE
        HomeTopChromeRenderMode.PLAIN -> HomeTopChromeRenderMode.PLAIN
    }
}

internal fun resolveEffectiveHomeTopContinuousSlabRenderMode(
    renderMode: HomeTopChromeRenderMode,
    liquidGlassEnabled: Boolean,
    integratedCollapsedTopBar: Boolean,
): HomeTopChromeRenderMode {
    // Compact controls replace their local chrome, but the status bar still needs blur.
    if (renderMode == HomeTopChromeRenderMode.BLUR) return renderMode
    return if (liquidGlassEnabled || integratedCollapsedTopBar) {
        HomeTopChromeRenderMode.PLAIN
    } else {
        renderMode
    }
}

internal fun resolveHomeTopContinuousSlabHeight(
    statusBarHeight: Dp,
    searchBarHeight: Dp,
    tabRowHeight: Dp,
    renderMode: HomeTopChromeRenderMode,
    hasVisibleTopContent: Boolean = true
): Dp {
    return resolveHomeTopPinnedChromeLayout(
        statusBarHeight = statusBarHeight,
        visibleSearchHeight = if (hasVisibleTopContent) searchBarHeight else AppSpacingTokens.None,
        tabRowHeight = if (hasVisibleTopContent) tabRowHeight else AppSpacingTokens.None,
        searchToTabsSpacing = AppSpacingTokens.None,
        renderMode = renderMode
    ).blurHeight
}

/** 原生分类保留保护底色；渐进特效使用透光遮罩，普通磨砂与无特效维持原有底色。 */
internal fun resolveHomeNativeTopProtectionAlpha(
    liquidGlassActive: Boolean,
    blurActive: Boolean,
    contentRevealFraction: Float = 1f,
    progressiveChromeActive: Boolean = false,
): Float = when {
    liquidGlassActive -> 0f
    // 非玻璃渐进模糊顶栏需要足够的可读性遮罩保护状态栏与分类文字，同时保留柔和透色层次。
    progressiveChromeActive -> 0.52f * contentRevealFraction.coerceIn(0f, 1f)
    blurActive -> 0.96f * contentRevealFraction.coerceIn(0f, 1f)
    else -> contentRevealFraction.coerceIn(0f, 1f)
}

internal fun resolveHomeTopContinuousSlabSurfaceColor(
    baseColor: Color,
    blurAlpha: Float,
    usesNativeContainerTreatment: Boolean,
    renderMode: HomeTopChromeRenderMode
): Color {
    if (renderMode == HomeTopChromeRenderMode.PLAIN) return Color.Transparent
    // Liquid controls already own their local glass surfaces. The continuous slab only samples
    // the backdrop; another tinted fill here becomes a visible rectangular panel behind them.
    if (renderMode != HomeTopChromeRenderMode.BLUR) return Color.Transparent
    return if (usesNativeContainerTreatment) {
        baseColor.copy(alpha = maxOf(baseColor.alpha, blurAlpha))
    } else {
        Color.Transparent
    }
}

internal fun resolveHomeTopPanelChromeRenderMode(
    renderMode: HomeTopChromeRenderMode,
    usesNativeContainerTreatment: Boolean,
    useUnifiedPanel: Boolean = false
): HomeTopChromeRenderMode {
    if (useUnifiedPanel) return HomeTopChromeRenderMode.PLAIN
    return resolveHomeTopLocalChromeRenderMode(
        renderMode = renderMode,
        usesNativeContainerTreatment = usesNativeContainerTreatment,
    )
}

internal fun resolveHomeTopSearchChromeRenderMode(
    renderMode: HomeTopChromeRenderMode,
    useUnifiedPanel: Boolean = false,
    usesNativeContainerTreatment: Boolean,
): HomeTopChromeRenderMode {
    if (useUnifiedPanel) {
        return when (renderMode) {
            HomeTopChromeRenderMode.LIQUID_GLASS_BACKDROP,
            HomeTopChromeRenderMode.LIQUID_GLASS_HAZE,
            HomeTopChromeRenderMode.BLUR -> renderMode
            HomeTopChromeRenderMode.PLAIN -> HomeTopChromeRenderMode.PLAIN
        }
    }
    return resolveHomeTopLocalChromeRenderMode(
        renderMode = renderMode,
        usesNativeContainerTreatment = usesNativeContainerTreatment,
    )
}

internal fun resolveHomeTopUnifiedTabChromeRenderMode(
    localTabChromeRenderMode: HomeTopChromeRenderMode,
    usesTonalContainerTreatment: Boolean,
    useUnifiedLiquidChrome: Boolean
): HomeTopChromeRenderMode {
    if (usesTonalContainerTreatment) {
        return localTabChromeRenderMode
    }
    return if (useUnifiedLiquidChrome) {
        localTabChromeRenderMode
    } else if (localTabChromeRenderMode == HomeTopChromeRenderMode.BLUR) {
        HomeTopChromeRenderMode.BLUR
    } else {
        HomeTopChromeRenderMode.PLAIN
    }
}

internal fun resolveHomeTopUnifiedLocalTabChromeRenderMode(
    renderMode: HomeTopChromeRenderMode,
    usesNativeContainerTreatment: Boolean,
    usesTonalContainerTreatment: Boolean,
): HomeTopChromeRenderMode {
    if (usesTonalContainerTreatment) {
        return resolveHomeTopLocalChromeRenderMode(
            renderMode = renderMode,
            usesNativeContainerTreatment = usesNativeContainerTreatment,
        )
    }
    // 统一面板关闭外层 slab 后，标签行需要保留自己的模糊承托区域。
    if (renderMode == HomeTopChromeRenderMode.BLUR) {
        return HomeTopChromeRenderMode.BLUR
    }
    return resolveHomeTopLocalChromeRenderMode(
        renderMode = renderMode,
        usesNativeContainerTreatment = usesNativeContainerTreatment,
    )
}

internal fun resolveHomeTopTabDockChromeRenderMode(
    detachedTopTabDock: Boolean,
    localTabChromeRenderMode: HomeTopChromeRenderMode,
    hasHazeState: Boolean,
): HomeTopChromeRenderMode {
    return if (
        detachedTopTabDock &&
        localTabChromeRenderMode == HomeTopChromeRenderMode.PLAIN &&
        hasHazeState
    ) {
        HomeTopChromeRenderMode.BLUR
    } else {
        localTabChromeRenderMode
    }
}

internal fun shouldApplyHomeTopTabDockHaze(
    embeddedInUnifiedPanel: Boolean,
    continuousSlabRenderMode: HomeTopChromeRenderMode,
): Boolean = !(
    embeddedInUnifiedPanel &&
        continuousSlabRenderMode == HomeTopChromeRenderMode.BLUR
    )

internal fun resolveHomeTopUnifiedTabSurfaceColor(
    tabContainerColor: Color,
    tabOverlayAlpha: Float,
    usesTonalContainerTreatment: Boolean,
    useUnifiedLiquidChrome: Boolean,
    tabChromeRenderMode: HomeTopChromeRenderMode = HomeTopChromeRenderMode.PLAIN
): Color {
    if (usesTonalContainerTreatment) {
        return tabContainerColor.copy(alpha = tabOverlayAlpha)
    }
    return if (useUnifiedLiquidChrome || tabChromeRenderMode == HomeTopChromeRenderMode.BLUR) {
        tabContainerColor.copy(alpha = tabOverlayAlpha)
    } else {
        Color.Transparent
    }
}

internal fun resolveHomeTopDetachedTabDockSurfaceColor(
    isLightMode: Boolean,
    renderMode: HomeTopChromeRenderMode
): Color {
    val alpha = when (renderMode) {
        HomeTopChromeRenderMode.PLAIN -> if (isLightMode) 0.58f else 0.64f
        HomeTopChromeRenderMode.BLUR -> if (isLightMode) 0.46f else 0.58f
        HomeTopChromeRenderMode.LIQUID_GLASS_BACKDROP,
        HomeTopChromeRenderMode.LIQUID_GLASS_HAZE -> if (isLightMode) 0.34f else 0.42f
    }
    return if (isLightMode) {
        OpticalContrastPalette.Highlight.copy(alpha = alpha)
    } else {
        OpticalContrastPalette.Shadow.copy(alpha = alpha)
    }
}

internal fun resolveHomeTopUnifiedSearchContainerColor(
    isLightMode: Boolean,
    renderMode: HomeTopChromeRenderMode = HomeTopChromeRenderMode.BLUR
): Color {
    val alpha = when (renderMode) {
        HomeTopChromeRenderMode.PLAIN -> if (isLightMode) 0.62f else 0.42f
        HomeTopChromeRenderMode.BLUR -> if (isLightMode) 0.38f else 0.32f
        HomeTopChromeRenderMode.LIQUID_GLASS_BACKDROP,
        HomeTopChromeRenderMode.LIQUID_GLASS_HAZE -> if (isLightMode) 0.34f else 0.18f
    }
    return if (isLightMode) {
        OpticalContrastPalette.Highlight.copy(alpha = alpha)
    } else {
        OpticalContrastPalette.Shadow.copy(alpha = alpha)
    }
}

internal fun resolveHomeTopSearchDarkWhiteOverlayMultiplier(
    isLightMode: Boolean
): Float {
    return if (isLightMode) 0.86f else 0.30f
}

internal fun resolveHomeTopUnifiedSearchBorderColor(
    isLightMode: Boolean,
    renderMode: HomeTopChromeRenderMode = HomeTopChromeRenderMode.BLUR
): Color {
    if (renderMode == HomeTopChromeRenderMode.PLAIN) {
        return if (isLightMode) {
            OpticalContrastPalette.Shadow.copy(alpha = 0.14f)
        } else {
            OpticalContrastPalette.Highlight.copy(alpha = 0.22f)
        }
    }
    if (renderMode == HomeTopChromeRenderMode.BLUR) {
        return if (isLightMode) {
            OpticalContrastPalette.Highlight.copy(alpha = 0.22f)
        } else {
            OpticalContrastPalette.Highlight.copy(alpha = 0.18f)
        }
    }
    return if (isLightMode) {
        OpticalContrastPalette.Highlight.copy(alpha = 0.20f)
    } else {
        OpticalContrastPalette.Highlight.copy(alpha = 0.12f)
    }
}

internal fun resolveHomeTopEdgeControlContainerColor(
    isLightMode: Boolean,
    renderMode: HomeTopChromeRenderMode
): Color {
    val alpha = when (renderMode) {
        HomeTopChromeRenderMode.PLAIN -> if (isLightMode) 0.58f else 0.40f
        HomeTopChromeRenderMode.BLUR -> if (isLightMode) 0.38f else 0.32f
        HomeTopChromeRenderMode.LIQUID_GLASS_BACKDROP,
        HomeTopChromeRenderMode.LIQUID_GLASS_HAZE -> if (isLightMode) 0.12f else 0.14f
    }
    return if (isLightMode) {
        OpticalContrastPalette.Highlight.copy(alpha = alpha)
    } else {
        OpticalContrastPalette.Shadow.copy(alpha = alpha)
    }
}

internal fun resolveHomeTopEdgeControlBorderColor(
    isLightMode: Boolean,
    renderMode: HomeTopChromeRenderMode
): Color {
    return when (renderMode) {
        HomeTopChromeRenderMode.PLAIN -> if (isLightMode) {
            OpticalContrastPalette.Shadow.copy(alpha = 0.12f)
        } else {
            OpticalContrastPalette.Highlight.copy(alpha = 0.20f)
        }
        HomeTopChromeRenderMode.BLUR -> if (isLightMode) {
            OpticalContrastPalette.Highlight.copy(alpha = 0.16f)
        } else {
            OpticalContrastPalette.Highlight.copy(alpha = 0.16f)
        }
        HomeTopChromeRenderMode.LIQUID_GLASS_BACKDROP,
        HomeTopChromeRenderMode.LIQUID_GLASS_HAZE -> Color.Transparent
    }
}

internal fun resolveHomeTopUnifiedPanelReadabilityColor(
    isLightMode: Boolean,
    renderMode: HomeTopChromeRenderMode
): Color {
    val alpha = when (renderMode) {
        HomeTopChromeRenderMode.LIQUID_GLASS_BACKDROP -> 0.18f
        HomeTopChromeRenderMode.LIQUID_GLASS_HAZE -> 0.20f
        HomeTopChromeRenderMode.BLUR -> 0.16f
        HomeTopChromeRenderMode.PLAIN -> 0f
    }
    return if (isLightMode) {
        OpticalContrastPalette.Highlight.copy(alpha = alpha)
    } else {
        OpticalContrastPalette.Shadow.copy(alpha = alpha)
    }
}

internal fun resolveHomeTopWideChromePreferFlatGlass(
    renderMode: HomeTopChromeRenderMode
): Boolean {
    return when (renderMode) {
        HomeTopChromeRenderMode.LIQUID_GLASS_BACKDROP,
        HomeTopChromeRenderMode.LIQUID_GLASS_HAZE -> false
        HomeTopChromeRenderMode.BLUR,
        HomeTopChromeRenderMode.PLAIN -> true
    }
}

internal fun resolveHomeTopLocalChromeRenderMode(
    renderMode: HomeTopChromeRenderMode,
    usesNativeContainerTreatment: Boolean,
): HomeTopChromeRenderMode {
    if (usesNativeContainerTreatment && renderMode == HomeTopChromeRenderMode.BLUR) {
        return HomeTopChromeRenderMode.BLUR
    }
    return when (renderMode) {
        HomeTopChromeRenderMode.BLUR -> HomeTopChromeRenderMode.PLAIN
        else -> renderMode
    }
}

internal fun resolveHomeTopChromeMotionPolicy(
    renderMode: HomeTopChromeRenderMode,
    isScrolling: Boolean,
    isTransitionRunning: Boolean
): HomeTopChromeMotionPolicy {
    return if (renderMode == HomeTopChromeRenderMode.BLUR) {
        HomeTopChromeMotionPolicy(
            isScrolling = false,
            isTransitionRunning = false
        )
    } else {
        HomeTopChromeMotionPolicy(
            isScrolling = isScrolling,
            isTransitionRunning = isTransitionRunning
        )
    }
}

internal fun resolveHomeTopTabChromeMotionPolicy(
    renderMode: HomeTopChromeRenderMode,
    isScrolling: Boolean,
    isTransitionRunning: Boolean
): HomeTopChromeMotionPolicy {
    return when (renderMode) {
        HomeTopChromeRenderMode.LIQUID_GLASS_BACKDROP,
        HomeTopChromeRenderMode.LIQUID_GLASS_HAZE,
        HomeTopChromeRenderMode.BLUR -> HomeTopChromeMotionPolicy(
            isScrolling = false,
            isTransitionRunning = false
        )
        HomeTopChromeRenderMode.PLAIN -> resolveHomeTopChromeMotionPolicy(
            renderMode = renderMode,
            isScrolling = isScrolling,
            isTransitionRunning = isTransitionRunning
        )
    }
}

internal fun shouldEnableTopTabSecondaryBlur(
    hasHeaderBlur: Boolean,
    topTabMaterialMode: TopTabMaterialMode,
    isScrolling: Boolean,
    isTransitionRunning: Boolean,
    isEmbeddedInUnifiedPanel: Boolean = false,
): Boolean {
    if (!hasHeaderBlur) return false
    if (topTabMaterialMode == TopTabMaterialMode.PLAIN) return false
    // The continuous header slab already samples everything behind an embedded tab row.
    // A second Haze pass here only thickens the material and records the same pixels twice.
    if (isEmbeddedInUnifiedPanel) return false
    if (topTabMaterialMode == TopTabMaterialMode.LIQUID_GLASS && (isScrolling || isTransitionRunning)) {
        return false
    }
    return true
}

internal fun resolveHomeHeaderTabBorderAlpha(
    isTabFloating: Boolean,
    isTabGlassEnabled: Boolean
): Float {
    return 0f
}

internal fun resolveHomeTopChromeReadabilityAlpha(
    renderMode: HomeTopChromeRenderMode
): Float {
    return when (renderMode) {
        HomeTopChromeRenderMode.LIQUID_GLASS_BACKDROP -> 0.26f
        HomeTopChromeRenderMode.LIQUID_GLASS_HAZE -> 0.28f
        HomeTopChromeRenderMode.BLUR -> 0.30f
        HomeTopChromeRenderMode.PLAIN -> 0.16f
    }
}

internal fun resolveHomeTopSearchContentAlpha(
    renderMode: HomeTopChromeRenderMode
): Float {
    return when (renderMode) {
        HomeTopChromeRenderMode.LIQUID_GLASS_BACKDROP -> 0.88f
        HomeTopChromeRenderMode.LIQUID_GLASS_HAZE -> 0.90f
        HomeTopChromeRenderMode.BLUR -> 0.92f
        HomeTopChromeRenderMode.PLAIN -> 0.78f
    }
}

internal fun resolveHomeTopForegroundColor(
    isLightMode: Boolean
): Color {
    return if (isLightMode) {
        OpticalContrastPalette.Shadow
    } else {
        OpticalContrastPalette.Highlight.copy(alpha = 0.92f)
    }
}

internal fun resolveHomeTopInnerUnderlayColor(
    isLightMode: Boolean,
    renderMode: HomeTopChromeRenderMode,
    softenWideChrome: Boolean = false
): Color {
    val alpha = resolveHomeTopTabContentUnderlayAlpha(
        renderMode = renderMode,
        softenWideChrome = softenWideChrome
    )
    return if (isLightMode) {
        OpticalContrastPalette.Highlight.copy(alpha = alpha)
    } else {
        OpticalContrastPalette.Shadow.copy(alpha = (alpha * 0.72f).coerceAtLeast(0.05f))
    }
}

internal fun resolveHomeTopChromeHighlightOverlayColor(
    baseColor: Color,
    renderMode: HomeTopChromeRenderMode,
    softenWideChrome: Boolean
): Color {
    if (!softenWideChrome) return baseColor
    val alphaMultiplier = when (renderMode) {
        HomeTopChromeRenderMode.BLUR -> 0.42f
        else -> 1f
    }
    return baseColor.copy(alpha = baseColor.alpha * alphaMultiplier)
}

internal fun tuneHomeTopGlassColors(
    colors: HomeGlassResolvedColors,
    isLightMode: Boolean,
    emphasized: Boolean
): HomeGlassResolvedColors {
    if (isLightMode) return colors
    return colors.copy(
        containerColor = colors.containerColor.copy(alpha = colors.containerColor.alpha * if (emphasized) 0.74f else 0.68f),
        borderColor = OpticalContrastPalette.Highlight.copy(alpha = colors.borderColor.alpha * 0.48f),
        highlightColor = OpticalContrastPalette.Highlight.copy(alpha = colors.highlightColor.alpha * 0.28f)
    )
}

internal fun resolveHomeTopContainerColors(
    usesNativeContainerTreatment: Boolean,
    usesTonalContainerTreatment: Boolean,
    emphasized: Boolean,
    blurEnabled: Boolean,
    fallbackColors: HomeGlassResolvedColors,
    surfaceContainerColor: Color,
    surfaceContainerHighColor: Color,
    outlineVariantColor: Color
): HomeGlassResolvedColors {
    if (!usesNativeContainerTreatment) return fallbackColors
    if (blurEnabled) {
        val baseColor = if (usesTonalContainerTreatment) {
            surfaceContainerColor
        } else if (emphasized) {
            surfaceContainerHighColor
        } else {
            surfaceContainerColor
        }
        return HomeGlassResolvedColors(
            containerColor = baseColor.copy(alpha = fallbackColors.containerColor.alpha),
            borderColor = outlineVariantColor.copy(
                alpha = fallbackColors.borderColor.alpha.coerceAtLeast(
                    if (usesTonalContainerTreatment) 0.16f else if (emphasized) 0.18f else 0.14f
                )
            ),
            highlightColor = Color.Transparent
        )
    }
    return HomeGlassResolvedColors(
        containerColor = if (usesTonalContainerTreatment) {
            surfaceContainerColor
        } else if (emphasized) {
            surfaceContainerHighColor
        } else {
            surfaceContainerColor
        },
        borderColor = outlineVariantColor.copy(
            alpha = if (usesTonalContainerTreatment) {
                if (emphasized) 0.44f else 0.34f
            } else if (emphasized) {
                0.55f
            } else {
                0.42f
            }
        ),
        highlightColor = Color.Transparent
    )
}

internal fun resolveHomeTopActionIconAlpha(
    renderMode: HomeTopChromeRenderMode
): Float {
    return when (renderMode) {
        HomeTopChromeRenderMode.LIQUID_GLASS_BACKDROP -> 0.86f
        HomeTopChromeRenderMode.LIQUID_GLASS_HAZE -> 0.88f
        HomeTopChromeRenderMode.BLUR -> 0.90f
        HomeTopChromeRenderMode.PLAIN -> 0.78f
    }
}

internal fun resolveHomeTopUnifiedPanelDividerAlpha(
    renderMode: HomeTopChromeRenderMode
): Float {
    return when (renderMode) {
        HomeTopChromeRenderMode.LIQUID_GLASS_BACKDROP,
        HomeTopChromeRenderMode.LIQUID_GLASS_HAZE -> 0f
        HomeTopChromeRenderMode.BLUR -> 0.18f
        HomeTopChromeRenderMode.PLAIN -> 0.12f
    }
}

internal fun shouldShowUnifiedHomeTopPanelDivider(
    chromePolicy: AppTopChromePolicy,
): Boolean {
    return resolveHomeTopPresetStyle(chromePolicy, labelMode = 2).showUnifiedPanelDivider
}

internal fun resolveHomeTopTabContentUnderlayAlpha(
    renderMode: HomeTopChromeRenderMode,
    softenWideChrome: Boolean = false
): Float {
    val base = when (renderMode) {
        HomeTopChromeRenderMode.LIQUID_GLASS_BACKDROP -> 0.10f
        HomeTopChromeRenderMode.LIQUID_GLASS_HAZE -> 0.12f
        HomeTopChromeRenderMode.BLUR -> 0.14f
        HomeTopChromeRenderMode.PLAIN -> 0.08f
    }
    return if (softenWideChrome && renderMode == HomeTopChromeRenderMode.BLUR) {
        (base * 0.42f).coerceAtLeast(0.04f)
    } else {
        base
    }
}

internal fun resolveHomeTopChromeLensShape(shape: Shape): Shape? {
    return when {
        shape is CornerBasedShape -> shape
        shape === CircleShape -> RoundedCornerShape(percent = 50)
        shape === androidx.compose.ui.graphics.RectangleShape -> RoundedCornerShape(size = AppSpacingTokens.None)
        else -> null
    }
}

private data class HomeTopChromeSurfaceStyle(
    val blurSurfaceType: BlurSurfaceType,
    val preferFlatGlass: Boolean,
    val depthEffect: Boolean,
    val refractionAmountScrollMultiplier: Float,
    val refractionAmountScrollCap: Float,
    val surfaceAlphaScrollMultiplier: Float,
    val surfaceAlphaScrollCap: Float,
    val darkThemeWhiteOverlayMultiplier: Float,
    val useTuningSurfaceAlpha: Boolean,
    val hazeBackgroundAlphaMultiplier: Float
)

private data class HomeTopChromeBackdropSpec(
    val refractionAmount: Float,
    val surfaceAlpha: Float,
    val whiteOverlayAlpha: Float
)

private fun resolveHomeTopChromeBackdropSpec(
    tuning: LiquidGlassTuning,
    scrollOffset: Float,
    isDarkTheme: Boolean,
    style: HomeTopChromeSurfaceStyle
): HomeTopChromeBackdropSpec {
    val refractionAmount = if (tuning.scrollCoupledRefractionAmount > 0f) {
        tuning.refractionAmount + (
            scrollOffset * style.refractionAmountScrollMultiplier * tuning.scrollCoupledRefractionAmount
        ).coerceIn(0f, style.refractionAmountScrollCap * tuning.scrollCoupledRefractionAmount)
    } else {
        tuning.refractionAmount
    }
    val surfaceAlpha = if (tuning.scrollCoupledRefractionAmount > 0f) {
        tuning.surfaceAlpha + (
            scrollOffset * style.surfaceAlphaScrollMultiplier * tuning.scrollCoupledRefractionAmount
        ).coerceIn(0f, style.surfaceAlphaScrollCap * tuning.scrollCoupledRefractionAmount)
    } else {
        tuning.surfaceAlpha
    }
    val whiteOverlayAlpha = if (isDarkTheme) {
        tuning.whiteOverlayAlpha * style.darkThemeWhiteOverlayMultiplier
    } else {
        tuning.whiteOverlayAlpha
    }
    return HomeTopChromeBackdropSpec(
        refractionAmount = refractionAmount,
        surfaceAlpha = surfaceAlpha,
        whiteOverlayAlpha = whiteOverlayAlpha
    )
}

private fun resolveHomeTopChromeSurfaceColor(
    surfaceColor: Color,
    backdropSpec: HomeTopChromeBackdropSpec,
    style: HomeTopChromeSurfaceStyle
): Color {
    return if (style.useTuningSurfaceAlpha) {
        surfaceColor.copy(alpha = backdropSpec.surfaceAlpha)
    } else {
        surfaceColor
    }
}

@Composable
internal fun Modifier.homeTopChromeSurface(
    renderMode: HomeTopChromeRenderMode,
    shape: Shape,
    surfaceColor: Color,
    hazeState: HazeState?,
    miuixBackdrop: top.yukonga.miuix.kmp.blur.Backdrop? = null,
    liquidStyle: LiquidGlassStyle,
    liquidGlassTuning: LiquidGlassTuning? = null,
    liquidGlassPreset: BottomBarLiquidGlassPreset = BottomBarLiquidGlassPreset.BILIPAI_TUNED,
    motionTier: MotionTier,
    isScrolling: Boolean,
    isTransitionRunning: Boolean,
    forceLowBlurBudget: Boolean,
    useProgressiveTopBlur: Boolean = false,
    useProgressiveTopFade: Boolean = false,
    preferFlatGlass: Boolean = false,
    darkThemeWhiteOverlayMultiplier: Float = 0.86f
): Modifier {
    val isLiquidGlassMode = renderMode == HomeTopChromeRenderMode.LIQUID_GLASS_BACKDROP ||
        renderMode == HomeTopChromeRenderMode.LIQUID_GLASS_HAZE
    // Compact controls reuse the bottom-bar material. The full-width top slab deliberately keeps
    // the progressive blur path so its lower edge fades into content instead of becoming a clipped
    // glass-shell boundary.
    if (isLiquidGlassMode && !useProgressiveTopBlur && !useProgressiveTopFade) {
        return this.homeTopBottomBarMatchedSurface(
            renderMode = renderMode,
            shape = shape,
            hazeState = hazeState,
            miuixBackdrop = miuixBackdrop,
            liquidGlassStyle = liquidStyle,
            liquidGlassTuning = liquidGlassTuning,
            liquidGlassPreset = liquidGlassPreset,
            motionTier = motionTier,
            isTransitionRunning = isTransitionRunning,
            forceLowBlurBudget = forceLowBlurBudget,
            // 顶栏/搜索小胶囊关闭 shell lens，避免 iOS 主题复用安卓原生液态玻璃时的边沿虾线。
            drawShellLens = false,
            isScrolling = isScrolling
        )
    }

    return when (renderMode) {
        HomeTopChromeRenderMode.LIQUID_GLASS_BACKDROP,
        HomeTopChromeRenderMode.LIQUID_GLASS_HAZE -> {
            this
                .biliPaiProgressiveTopBlur(
                    backdrop = miuixBackdrop,
                    enabled = useProgressiveTopBlur,
                    shape = shape,
                    blurRadiusDp = liquidGlassTuning?.progressiveBlurRadius
                        ?: BILIPAI_PROGRESSIVE_TOP_BLUR_RADIUS_DP,
                    gradient = ProgressiveBlur.Top.copy(
                        startFraction = liquidGlassTuning?.progressiveBlurStartFraction ?: 0f,
                        endFraction = liquidGlassTuning?.progressiveBlurEndFraction
                            ?: ProgressiveBlur.Top.endFraction,
                        curve = liquidGlassTuning?.progressiveBlurCurve
                            ?: BILIPAI_PROGRESSIVE_TOP_BLUR_FALLOFF_CURVE,
                    ),
                )
                .background(if (useProgressiveTopBlur || useProgressiveTopFade) Color.Transparent else surfaceColor, shape)
        }

        HomeTopChromeRenderMode.BLUR -> {
            val isProgressiveBlurActive = shouldUseBiliPaiProgressiveTopBlur(
                enabled = useProgressiveTopBlur,
                hasBackdrop = miuixBackdrop != null,
            )
            this
                .then(
                    if (isProgressiveBlurActive) {
                        Modifier.biliPaiProgressiveTopBlur(
                            backdrop = miuixBackdrop,
                            enabled = true,
                            shape = shape,
                            blurRadiusDp = liquidGlassTuning?.progressiveBlurRadius
                                ?: BILIPAI_PROGRESSIVE_TOP_BLUR_RADIUS_DP,
                            gradient = ProgressiveBlur.Top.copy(
                                startFraction = liquidGlassTuning?.progressiveBlurStartFraction ?: 0f,
                                endFraction = liquidGlassTuning?.progressiveBlurEndFraction
                                    ?: ProgressiveBlur.Top.endFraction,
                                curve = liquidGlassTuning?.progressiveBlurCurve
                                    ?: BILIPAI_PROGRESSIVE_TOP_BLUR_FALLOFF_CURVE,
                            ),
                        )
                    } else if (miuixBackdrop != null && !useProgressiveTopFade &&
                        !isLowBlurBudgetForced(forceLowBlurBudget)
                    ) {
                        // Miuix home captures only Backdrop; Haze is intentionally absent.
                        val density = LocalDensity.current
                        val blurRadiusPx = with(density) { 25.dp.toPx() }
                        val shapeBlock = remember(shape) { { shape } }
                        // 普通磨砂也保持效果回调身份，滚动引发的无关重组不重建效果缓存。
                        remember(miuixBackdrop, shapeBlock, blurRadiusPx) {
                            Modifier.miuixDrawBackdrop(
                                backdrop = miuixBackdrop,
                                shape = shapeBlock,
                                effects = { miuixBlur(blurRadiusPx, blurRadiusPx) },
                            )
                        }
                    } else if (hazeState != null && !useProgressiveTopFade) {
                        Modifier.unifiedBlur(
                            hazeState = hazeState,
                            shape = shape,
                            surfaceType = resolveHomeTopBlurSurfaceType(renderMode),
                            motionTier = motionTier,
                            isScrolling = isScrolling,
                            isTransitionRunning = isTransitionRunning,
                            forceLowBudget = forceLowBlurBudget
                        )
                    } else {
                        Modifier
                    }
                )
                .background(if (isProgressiveBlurActive || useProgressiveTopFade) Color.Transparent else surfaceColor, shape)
        }

        HomeTopChromeRenderMode.PLAIN -> {
            this.background(if (useProgressiveTopFade) Color.Transparent else surfaceColor, shape)
        }
    }
}

@Composable
private fun HomeTopRightActionButton(
    nativeMiuix: Boolean,
    onClick: () -> Unit,
    contentDescription: String,
    visualSize: Dp,
    elasticState: com.android.purebilibili.core.ui.components.AppElasticPressState,
    transformInBackdrop: Boolean,
    modifier: Modifier = Modifier,
    returnMotion: Modifier = Modifier,
    surfaceModifier: Modifier = Modifier,
    anchor: Modifier = Modifier,
    elevationScope: AppElasticElevationScope? = null,
    overlay: @Composable BoxScope.() -> Unit = {},
    content: @Composable () -> Unit,
) {
    val descriptionModifier = Modifier.semantics { this.contentDescription = contentDescription }
    // 顶栏场景关闭玻璃时由原生按钮处理按压；其余材质保留既有形变。
    AppElasticElevationHost(
        modifier = modifier,
        contentAlignment = Alignment.Center,
        scope = elevationScope,
    ) {
        val innerModifier = if (anchor != Modifier) {
            Modifier.size(visualSize).then(anchor)
        } else {
            Modifier.matchParentSize()
        }
        Box(modifier = innerModifier, contentAlignment = Alignment.Center) {
            if (nativeMiuix) {
                top.yukonga.miuix.kmp.basic.IconButton(
                    onClick = com.android.purebilibili.core.ui.components.appActionWithFeedback(onClick),
                    modifier = Modifier
                        .matchParentSize()
                        .then(returnMotion)
                        .then(descriptionModifier)
                        .then(surfaceModifier),
                    backgroundColor = Color.Transparent,
                    content = content,
                )
            } else {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .appElasticPress(
                            visualSize = visualSize,
                            state = elasticState,
                            transformInBackdrop = transformInBackdrop,
                        )
                        .then(returnMotion)
                        .then(surfaceModifier)
                        .appActionClickable(
                            interactionSource = null,
                            indication = null,
                            role = Role.Button,
                            onClick = onClick,
                        )
                        .then(descriptionModifier),
                    contentAlignment = Alignment.Center,
                ) {
                    content()
                }
            }
        }
        // 角标在按压变形的按钮之外。
        overlay()
    }
}

@Composable
internal fun HomeTopAvatarButton(
    touchSize: Dp,
    visualSize: Dp,
    anchor: Modifier,
    returnMotion: Modifier,
    onClick: () -> Unit,
    elevationScope: AppElasticElevationScope? = null,
    content: @Composable () -> Unit,
) {
    val profileContentDesc = stringResource(R.string.bottom_nav_profile_desc)
    AppElasticElevationHost(
        modifier = Modifier.size(touchSize).appActionClickable(onClick = onClick)
            .semantics { contentDescription = profileContentDesc },
        contentAlignment = Alignment.Center,
        scope = elevationScope,
    ) {
        // 共享元素锚点必须包裹可见头像内容（并留在按压缩放外层），
        // 否则安卓共享容器返回时只采样到空容器底色，会缩回一个纯黑圆。
        Box(
            modifier = Modifier.size(visualSize).then(returnMotion).then(anchor),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier.matchParentSize()
                    .appElasticPress(visualSize = visualSize),
                contentAlignment = Alignment.Center,
            ) { content() }
        }
    }
}

@Composable
private fun HomeHeaderControlBounds(
    modifier: Modifier,
    content: @Composable BoxWithConstraintsScope.() -> Unit,
) {
    AppExactTouchTargets {
        BoxWithConstraints(modifier = modifier, content = content)
    }
}

/**
 *  简洁版首页头部 (带滚动隐藏/显示动画)
 *
 *  [Refactor] 现在改为由外部通过 NestedScrollConnection 直接控制高度和透明度，
 *  实现了 1:1 的物理跟手效果，消除了漂浮感。
 */
@Composable
internal fun HomeHeader(
    headerOffsetProvider: () -> Float, // [Optimization] Defer state read to prevent parent recomposition
    isHeaderCollapseEnabled: Boolean = true,
    isTopTabsAutoCollapseEnabled: Boolean = false,
    isTopTabsManualCollapseEnabled: Boolean = true,
    user: UserState,
    avatarTarget: BiliPaiNavKey?,
    searchTarget: BiliPaiNavKey,
    onOpenDrawer: () -> Unit,
    onNavigate: (BiliPaiNavKey, HomeHeaderControl, () -> Boolean) -> Unit,
    headerReturn: HomeHeaderReturn?,
    headerActive: Boolean,
    topRightUnreadCount: Int = 0,
    topCategories: List<String> = resolveHomeTopCategories().map { it.label },
    topCategoryKeys: List<String> = resolveHomeTopCategories().map { it.name },
    categoryIndex: Int,
    onCategorySelected: (Int) -> Unit,
    onCategoryReselected: (() -> Unit)? = null,
    onPartitionClick: () -> Unit = {},  //  新增：分区按钮回调
    hazeState: HazeState? = null,  // 保留参数兼容性，但不用于模糊
    //  [新增] 下拉刷新状态
    isRefreshing: Boolean = false,
    pullProgress: Float = 0f,  // 0.0 ~ 1.0+ 下拉进度
    pagerState: androidx.compose.foundation.pager.PagerState? = null, // [New] PagerState for sync
    // Miuix is the single liquid-glass renderer for the home chrome.
    miuixBackdrop: top.yukonga.miuix.kmp.blur.Backdrop? = null,
    homeSettings: com.android.purebilibili.core.store.HomeSettings? = null,
    topTabsVisible: Boolean = true,
    topTabsCollapsed: Boolean = false,
    returnTabRevealFraction: Float? = null,
    onTopTabsCollapsedChange: (Boolean) -> Unit = {},
    motionTier: MotionTier = MotionTier.Normal,
    isScrolling: Boolean = false,
    isTransitionRunning: Boolean = false,
    forceLowBlurBudget: Boolean = false,
    interactionBudget: HomeInteractionMotionBudget = HomeInteractionMotionBudget.FULL,
    uiSkinDecoration: HomeUiSkinDecoration? = null,
    onContentHeightPxChanged: ((Float) -> Unit)? = null,
) {
    val topChromePolicy = rememberAppTopChromePolicy()
    val semanticVisualPolicy = rememberAppSemanticVisualPolicy()
    val contentCardSurfaceSpec = rememberContentCardSurfaceSpec()
    val usesNativeContainerTreatment = semanticVisualPolicy.prefersNativeChrome
    val usesTonalContainerTreatment = contentCardSurfaceSpec.usesTonalContainerTreatment
    val haptic = rememberHapticFeedback(com.android.purebilibili.core.ui.AppHapticScene.NAVIGATION)
    val density = LocalDensity.current
    val topChromeLiquidGlassEnabled = resolveHomeTopChromeLiquidGlassEnabled(
        homeSettings = homeSettings,
    )
    val resolvedHeaderBlurMode = homeSettings?.headerBlurMode ?: HomeHeaderBlurMode.FOLLOW_PRESET
    val isHeaderBlurEnabled = remember(resolvedHeaderBlurMode, topChromeLiquidGlassEnabled) {
        if (topChromeLiquidGlassEnabled) {
            false
        } else {
            resolveHomeHeaderBlurEnabled(
                mode = resolvedHeaderBlurMode,
            )
        }
    }
    val linkedBottomBarAppearance = remember(
        homeSettings,
        topChromePolicy.tabPresentation,
    ) {
        resolveHomeTopLinkedBottomBarAppearance(
            homeSettings = homeSettings,
            presentation = topChromePolicy.tabPresentation,
        )
    }
    val edgeButtonShape = resolveHomeTopEdgeButtonShape(topChromePolicy).withGlassCorners(topChromeLiquidGlassEnabled)
    val themeTopActionIcons = resolveHomeTopActionIcons(semanticVisualPolicy.effectiveIconFamily)
    val phosphorSearchIcon = com.android.purebilibili.core.ui.rememberAppPhosphorIconOrNull("Search")
    val phosphorSettingsIcon = com.android.purebilibili.core.ui.rememberAppPhosphorIconOrNull("Settings")
    val phosphorInboxIcon = com.android.purebilibili.core.ui.rememberAppPhosphorIconOrNull("MailOutline")
    val topActionIcons = if (phosphorSearchIcon != null && phosphorSettingsIcon != null && phosphorInboxIcon != null) {
        HomeTopActionIcons(
            search = phosphorSearchIcon,
            settings = phosphorSettingsIcon,
            inbox = phosphorInboxIcon,
        )
    } else {
        themeTopActionIcons
    }
    val searchIconOpticalScale = if (phosphorSearchIcon != null) {
        1f
    } else {
        resolveAppSearchGlyphOpticalScale(semanticVisualPolicy.effectiveIconFamily)
    }
    val topRightAction = homeSettings?.homeTopRightAction ?: HomeTopRightAction.SETTINGS
    val topRightActionIcon = if (topRightAction == HomeTopRightAction.INBOX) {
        topActionIcons.inbox
    } else {
        topActionIcons.settings
    }
    val topRightActionLabel = if (topRightAction == HomeTopRightAction.INBOX) {
        stringResource(R.string.home_top_action_inbox)
    } else {
        stringResource(R.string.bottom_nav_settings)
    }
    val topRightUnreadBadge = formatHomeTopRightUnreadBadge(
        action = topRightAction,
        unreadCount = topRightUnreadCount
    )
    val topRightActionContentDescription = when {
        topRightAction != HomeTopRightAction.INBOX || topRightUnreadCount == 0 -> topRightActionLabel
        topRightUnreadCount == HOME_TOP_RIGHT_BADGE_DOT ->
            stringResource(R.string.home_top_inbox_unread_dot, topRightActionLabel)
        topRightUnreadBadge != null ->
            stringResource(R.string.home_top_inbox_unread_count, topRightActionLabel, topRightUnreadBadge)
        else -> topRightActionLabel
    }
    val topRightUnreadBadgeLayout = resolveHomeTopRightUnreadBadgeLayout()
    val topRightActionSize = resolveHomeTopSettingsButtonSize(topChromePolicy)
    val endTarget = if (topRightAction == HomeTopRightAction.INBOX) BiliPaiNavKey.Inbox else BiliPaiNavKey.Settings
    val avatarSource = rememberSystemWindowControlSource(avatarTarget)
    val searchSource = rememberSystemWindowControlSource(searchTarget)
    val endSource = rememberSystemWindowControlSource(endTarget)
    val headerMotionGroup = remember { Any() }
    val avatarAnchor = avatarSource.anchorModifier(edgeButtonShape, animateNeighbors = false, neighborActive = headerActive, returnHandledByOwner = true, motionGroup = headerMotionGroup)
    val searchAnchor = searchSource.anchorModifier(resolveHomeTopSearchContainerShape(topChromePolicy), neighborActive = headerActive, returnHandledByOwner = true, motionGroup = headerMotionGroup)
    val topRightActionSourceModifier = endSource.anchorModifier(edgeButtonShape, animateNeighbors = false, neighborActive = headerActive, returnHandledByOwner = true, motionGroup = headerMotionGroup)
    fun navigate(target: BiliPaiNavKey, control: HomeHeaderControl, source: SystemWindowCardSource?) {
        onNavigate(target, control) { source?.record() == true }
    }
    val openAvatar = {
        performHomeTopBarTap(haptic = haptic, onClick = {
            if (avatarTarget == null) onOpenDrawer()
            else navigate(avatarTarget, HomeHeaderControl.AVATAR, avatarSource)
        })
    }
    val openSearch = {
        performHomeTopBarTap(haptic = haptic, onClick = {
            navigate(searchTarget, HomeHeaderControl.SEARCH, searchSource)
        })
    }
    val openTopRightAction = {
        performHomeTopBarTap(haptic = haptic, onClick = {
            navigate(endTarget, HomeHeaderControl.END_ACTION, endSource)
        })
    }
    val entryNavigationRunning =
        com.android.purebilibili.core.ui.LocalVideoDetailNavigationTransitionScope.current?.isRunning == true
    LaunchedEffect(headerReturn, entryNavigationRunning) {
        if (headerReturn != null && headerReturn.canLand(entryNavigationRunning)) {
            // 容器本身已完成单段连续落位，直接消费返回事件，不再在落位后追加二次按压回弹。
            headerReturn.consumeWhenLanded(navigationRunning = false)
        }
    }
    fun linkedControlMotion(control: HomeHeaderControl): Modifier = when (control) {
        HomeHeaderControl.AVATAR -> avatarSource.neighborMotionModifier()
        HomeHeaderControl.END_ACTION -> endSource.neighborMotionModifier()
        HomeHeaderControl.SEARCH -> Modifier
    }
    fun landingMotion(@Suppress("UNUSED_PARAMETER") control: HomeHeaderControl): Modifier = Modifier
    val avatarMotion = landingMotion(HomeHeaderControl.AVATAR).then(linkedControlMotion(HomeHeaderControl.AVATAR))
    val endActionLandingMotion = landingMotion(HomeHeaderControl.END_ACTION)
    val endActionLinkedMotion = linkedControlMotion(HomeHeaderControl.END_ACTION)
    val useLegacyHomeTopTabs = shouldUseLegacyHomeTopTabs(
        liquidGlassEnabled = topChromeLiquidGlassEnabled,
        bottomBarFloating = linkedBottomBarAppearance.isFloating,
    )

    // 状态栏高度
    // 首页在沉浸播放页下仍保留状态栏占位，返回时顶栏、列表和卡片落点不随可见性跳动；
    // 开启全局隐藏状态栏时仅避让顶部挖孔安全区，避免顶部残留空白。
    val hideGlobalStatusBar = com.android.purebilibili.core.ui.LocalHideGlobalStatusBar.current
    val statusBarHeight = if (hideGlobalStatusBar) {
        WindowInsets.statusBars.union(WindowInsets.displayCutout.only(WindowInsetsSides.Top))
            .asPaddingValues().calculateTopPadding()
    } else {
        WindowInsets.statusBarsIgnoringVisibility.asPaddingValues().calculateTopPadding()
    }

    val appThemeConfig = com.android.purebilibili.core.ui.LocalAppThemeConfig.current
    val progressiveTopBlurEnabled = appThemeConfig.progressiveTopBlurEnabled
    val progressiveTopFadeEnabled = appThemeConfig.progressiveTopFadeEnabled

    // [Feature] Liquid Glass Logic
    val topChromeMaterialMode = resolveHomeTopChromeMaterialMode(
        isHeaderBlurEnabled = isHeaderBlurEnabled,
        isBottomBarBlurEnabled = linkedBottomBarAppearance.blurEnabled,
        isLiquidGlassEnabled = topChromeLiquidGlassEnabled,
        isProgressiveTopBlurEnabled = progressiveTopBlurEnabled,
    )
    val isGlassEnabled = topChromeMaterialMode == TopTabMaterialMode.LIQUID_GLASS
    val isTopChromeBlurEnabled = topChromeMaterialMode != TopTabMaterialMode.PLAIN
    val searchLiquidGlassEnabled = resolveHomeTopSearchLiquidGlassEnabled(
        homeSettings = homeSettings,
    )
    val nativeMiuixSearch = LocalAppUiStyle.current == AppUiStyle.MIUIX && !searchLiquidGlassEnabled
    // 搜索入口的磨砂与液态玻璃独立于顶栏渐进模糊和底栏磨砂。
    val searchChromeMaterialMode = resolveHomeTopChromeMaterialMode(
        isHeaderBlurEnabled = isHeaderBlurEnabled,
        isBottomBarBlurEnabled = false,
        isLiquidGlassEnabled = searchLiquidGlassEnabled,
        isProgressiveTopBlurEnabled = false,
    )
    //  读取当前模糊强度以确定背景透明度
    val blurIntensity = currentUnifiedBlurIntensity()
    val backgroundAlpha = resolveHomeHeaderSurfaceAlpha(
        isGlassEnabled = isGlassEnabled,
        blurEnabled = isTopChromeBlurEnabled,
        blurIntensity = blurIntensity
    )

    val topTabStyle = resolveTopTabStyle(
        isBottomBarFloating = linkedBottomBarAppearance.isFloating,
        isBottomBarBlurEnabled = isHeaderBlurEnabled,
        isLiquidGlassEnabled = topChromeLiquidGlassEnabled
    )
    val isTabFloating = topTabStyle.floating
    val isTabGlassEnabled = topChromeMaterialMode == TopTabMaterialMode.LIQUID_GLASS
    val isTabBlurEnabled = topChromeMaterialMode == TopTabMaterialMode.BLUR
    val topTrimImagePath = uiSkinDecoration?.topAtmosphereImagePath
    val hasIllustratedHeader = !topTrimImagePath.isNullOrBlank() ||
        !uiSkinDecoration?.topTabBackgroundImagePath.isNullOrBlank()
    // 显式隔离液态玻璃与官方原画通栏：
    // 关闭液态玻璃时 100% 沿用官方全幅原画顶栏与纯文字指示分栏；
    // 开启液态玻璃时保留悬浮玻璃胶囊分栏的折射与透镜形变，顶栏原画退让为通透背景氛围层。
    val usePlainIllustratedTopTabs = hasIllustratedHeader && !topChromeLiquidGlassEnabled
    val useUnifiedTopPanel = !usePlainIllustratedTopTabs && shouldUseUnifiedHomeTopPanel(topChromePolicy)
    val useDetachedTopTabDock = shouldUseDetachedHomeTopTabDock(
        presentation = topChromePolicy.tabPresentation,
        liquidGlassEnabled = topChromeLiquidGlassEnabled,
    )
    val embedTopTabsInUnifiedPanel = useUnifiedTopPanel && !useDetachedTopTabDock
    val enableTopTabSecondaryBlur = shouldEnableTopTabSecondaryBlur(
        hasHeaderBlur = hazeState != null,
        topTabMaterialMode = topChromeMaterialMode,
        isScrolling = isScrolling,
        isTransitionRunning = isTransitionRunning,
        isEmbeddedInUnifiedPanel = embedTopTabsInUnifiedPanel,
    )
    val isGlassSupported = shouldAllowHomeChromeLiquidGlass(Build.VERSION.SDK_INT)
    val allowHazeLiquidGlassFallback = shouldAllowDirectHazeLiquidGlassFallback(Build.VERSION.SDK_INT)
    val liquidStyle = homeSettings?.liquidGlassStyle ?: LiquidGlassStyle.CLASSIC
    val bottomBarLiquidGlassPreset = homeSettings?.bottomBarLiquidGlassPreset
        ?: HomeSettings().bottomBarLiquidGlassPreset
    val liquidGlassProgress = homeSettings?.liquidGlassProgress ?: 0.5f
    val liquidGlassAdvancedSettings = homeSettings?.liquidGlassAdvancedSettings
        ?: HomeSettings().liquidGlassAdvancedSettings
    val liquidGlassReadabilityMode = homeSettings?.liquidGlassReadabilityMode
        ?: HomeSettings().liquidGlassReadabilityMode
    val liquidGlassTuning = remember(
        liquidGlassProgress,
        liquidGlassAdvancedSettings,
        liquidGlassReadabilityMode,
    ) {
        resolveLiquidGlassTuning(
            liquidGlassProgress,
            liquidGlassAdvancedSettings,
            liquidGlassReadabilityMode,
        )
    }
    val topChromeRenderMode = resolveHomeTopChromeRenderMode(
        materialMode = topChromeMaterialMode,
        isGlassSupported = isGlassSupported,
        hasBackdrop = miuixBackdrop != null,
        hasHazeState = hazeState != null,
        allowHazeLiquidGlassFallback = allowHazeLiquidGlassFallback
    )
    val surfaceColor = AppSurfaceTokens.cardContainer()
    val surfaceContainerColor = MaterialTheme.colorScheme.surfaceContainer
    val surfaceContainerHighColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val outlineVariantColor = MaterialTheme.colorScheme.outlineVariant
    val tabShape = RoundedCornerShape(if (isTabFloating) AppSpacingTokens.ExtraLarge - AppSpacingTokens.Micro else AppSpacingTokens.None).withGlassCorners(isTabGlassEnabled)
    val tabSurfaceColor = surfaceColor
    val isLightMode = surfaceColor.luminance() > 0.5f
    val effectiveTabMaterialMode = resolveEffectiveHomeHeaderTabMaterialMode(
        materialMode = topChromeMaterialMode,
        interactionBudget = interactionBudget
    )
    // 同时关闭液态玻璃与悬浮底栏时恢复旧式纯文字分栏：选中项仅显示短下划线。
    val drawTopTabOuterChromeSurface = shouldDrawHomeTopTabOuterChromeSurface(
        presentation = topChromePolicy.tabPresentation,
        materialMode = effectiveTabMaterialMode
    )
    val rawHeaderChromeColors = tuneHomeTopGlassColors(
        colors = rememberHomeGlassChromeColors(
            glassEnabled = isGlassEnabled,
            blurEnabled = isTopChromeBlurEnabled
        ),
        isLightMode = isLightMode,
        emphasized = false
    )
    val headerChromeColors = remember(
        rawHeaderChromeColors,
        isGlassEnabled,
        isTopChromeBlurEnabled,
        blurIntensity,
        usesNativeContainerTreatment,
        usesTonalContainerTreatment,
    ) {
        val resolved = if (!isGlassEnabled && isTopChromeBlurEnabled) {
            resolveHomeTopBlurContainerColors(
                colors = rawHeaderChromeColors,
                surfaceColor = surfaceColor,
                blurIntensity = blurIntensity
            )
        } else {
            rawHeaderChromeColors
        }
        resolveHomeTopContainerColors(
            usesNativeContainerTreatment = usesNativeContainerTreatment,
            usesTonalContainerTreatment = usesTonalContainerTreatment,
            emphasized = false,
            blurEnabled = !isGlassEnabled && isTopChromeBlurEnabled,
            fallbackColors = resolved,
            surfaceContainerColor = surfaceContainerColor,
            surfaceContainerHighColor = surfaceContainerHighColor,
            outlineVariantColor = outlineVariantColor
        )
    }
    val rawTabChromeColors = tuneHomeTopGlassColors(
        colors = rememberHomeGlassChromeColors(
            glassEnabled = effectiveTabMaterialMode == TopTabMaterialMode.LIQUID_GLASS,
            blurEnabled = enableTopTabSecondaryBlur || effectiveTabMaterialMode != TopTabMaterialMode.PLAIN
        ),
        isLightMode = isLightMode,
        emphasized = false
    )
    val tabChromeColors = remember(rawTabChromeColors, effectiveTabMaterialMode, blurIntensity) {
        if (effectiveTabMaterialMode == TopTabMaterialMode.BLUR) {
            resolveHomeTopBlurContainerColors(
                colors = rawTabChromeColors,
                surfaceColor = tabSurfaceColor,
                blurIntensity = blurIntensity
            )
        } else {
            rawTabChromeColors
        }
    }
    val tabChromeStyle = remember(effectiveTabMaterialMode, enableTopTabSecondaryBlur) {
        resolveHomeGlassChromeStyle(
            glassEnabled = effectiveTabMaterialMode == TopTabMaterialMode.LIQUID_GLASS,
            blurEnabled = enableTopTabSecondaryBlur || effectiveTabMaterialMode != TopTabMaterialMode.PLAIN
        )
    }
    val baseTopForegroundColor = resolveHomeTopForegroundColor(isLightMode = isLightMode)
    val resolvedSkinHeaderForeground = uiSkinDecoration?.takeIf { hasIllustratedHeader }?.let {
        resolveHomeSkinTopTabContentColor(
            topAtmosphereTint = it.topAtmosphereTint,
            explicitForegroundTint = it.topForegroundTint,
            colorMode = it.colorMode,
            hasTopAtmosphereImage = true,
            darkTheme = !isLightMode,
        )
    }
    val topForegroundColor = if (!topChromeLiquidGlassEnabled && resolvedSkinHeaderForeground != null) {
        resolvedSkinHeaderForeground
    } else {
        baseTopForegroundColor
    }
    val topSearchContentAlpha = resolveHomeTopSearchContentAlpha(topChromeRenderMode)
    val topActionIconAlpha = resolveHomeTopActionIconAlpha(topChromeRenderMode)
    val topChromeMotionPolicy = resolveHomeTopChromeMotionPolicy(
        renderMode = topChromeRenderMode,
        isScrolling = isScrolling,
        isTransitionRunning = isTransitionRunning
    )
    val tabChromeRenderMode = when (effectiveTabMaterialMode) {
        TopTabMaterialMode.LIQUID_GLASS -> resolveHomeTopChromeRenderMode(
            materialMode = effectiveTabMaterialMode,
            isGlassSupported = isGlassSupported,
            hasBackdrop = miuixBackdrop != null,
            hasHazeState = hazeState != null,
            allowHazeLiquidGlassFallback = allowHazeLiquidGlassFallback
        )
        TopTabMaterialMode.BLUR -> if (enableTopTabSecondaryBlur) {
            HomeTopChromeRenderMode.BLUR
        } else {
            HomeTopChromeRenderMode.PLAIN
        }
        TopTabMaterialMode.PLAIN -> HomeTopChromeRenderMode.PLAIN
    }
    val tabChromeMotionPolicy = resolveHomeTopTabChromeMotionPolicy(
        renderMode = tabChromeRenderMode,
        isScrolling = isScrolling,
        isTransitionRunning = isTransitionRunning
    )
    val topPanelChromeRenderMode = resolveHomeTopPanelChromeRenderMode(
        renderMode = topChromeRenderMode,
        usesNativeContainerTreatment = usesNativeContainerTreatment,
        useUnifiedPanel = useUnifiedTopPanel
    )
    val useTopControlBlur = searchChromeMaterialMode == TopTabMaterialMode.BLUR
    val hideTopTabs = homeSettings?.hideTopTabs == true
    val searchRowElevationScope = rememberAppElasticElevationScope()
    // 仅在顶部控件（设置/消息/头像/搜索）被按压或拖拽时按需录制下方频道栏，
    // 让 Miuix backdrop 实时折射频道栏像素，静止态零额外录制开销且无循环依赖。
    val topTabsBackdropSource = if (
        (topChromeLiquidGlassEnabled || searchLiquidGlassEnabled) &&
        miuixBackdrop != null &&
        !hideTopTabs
    ) {
        com.android.purebilibili.core.ui.blur.rememberChromeBackdropSource(
            recordingEnabled = com.android.purebilibili.core.ui.blur.LocalChromeBackdropRecordingAllowed.current &&
                searchRowElevationScope.isActive,
        )
    } else {
        null
    }
    val searchRowBackdrop = if (
        miuixBackdrop != null &&
        topTabsBackdropSource != null &&
        searchRowElevationScope.isActive
    ) {
        com.android.purebilibili.feature.home.components.liquid.rememberCombinedBackdrop(
            first = miuixBackdrop,
            second = topTabsBackdropSource.backdrop,
        )
    } else {
        miuixBackdrop
    }
    // Only sample the sibling feed source supplied by HomeScreen (plus on-demand tabs capture while dragging).
    // The navigation-wide backdrop captures this header too, so using it as a fallback creates a RenderNode cycle.
    val topActionBackdrop = searchRowBackdrop
    val topActionGlassActive = topChromeLiquidGlassEnabled && topActionBackdrop != null
    val useNativeTopAction = LocalAppUiStyle.current == AppUiStyle.MIUIX && !topChromeLiquidGlassEnabled
    val topActionElasticState = rememberAppElasticPressState(
        visualSize = resolveHomeTopSettingsButtonSize(topChromePolicy),
    )
    // 顶栏按钮跟随顶栏场景，搜索胶囊另行读取搜索场景。
    val useBottomBarMatchedTopControls = topChromeLiquidGlassEnabled
    val localTopChromeRenderMode = resolveHomeTopLocalChromeRenderMode(
        renderMode = topChromeRenderMode,
        usesNativeContainerTreatment = usesNativeContainerTreatment,
    )
    val localTabChromeRenderMode = resolveHomeTopLocalChromeRenderMode(
        renderMode = tabChromeRenderMode,
        usesNativeContainerTreatment = usesNativeContainerTreatment,
    )
    val continuousSlabRenderMode = resolveHomeTopContinuousSlabRenderMode(
        renderMode = topChromeRenderMode,
    )

    // 顶栏与嵌入页使用连续偏移，避免慢拖时按固定 dp 阶梯跳动。
    val currentHeaderOffsetProvider by rememberUpdatedState(headerOffsetProvider)

    val bottomBarSearchEnabled = homeSettings?.isBottomBarSearchEnabled == true &&
        homeSettings?.keepHomeTopSearchWithBottomSearch != true
    val topActionsBesideTabs = bottomBarSearchEnabled && !hideTopTabs
    val topSearchMetrics = resolveHomeTopSearchRowMetrics(
        configuredHeight = resolveHomeTopSearchBarHeight(topChromePolicy, nativeMiuixSearch),
        configuredTabsSpacing = resolveHomeTopSearchToTabsSpacing(topChromePolicy),
        bottomBarSearchEnabled = homeSettings?.isBottomBarSearchEnabled == true,
        hideTopTabs = hideTopTabs,
        keepTopSearch = homeSettings?.keepHomeTopSearchWithBottomSearch == true,
    )
    val searchBarHeightDp = topSearchMetrics.height
    val topTabLabelMode = homeSettings?.topTabLabelMode
        ?: com.android.purebilibili.core.store.SettingsManager.TopTabLabelMode.TEXT_ONLY
    val tabRowHeightDp = if (hideTopTabs) {
        AppSpacingTokens.None
    } else {
        resolveHomeTopTabRowHeight(
            isTabFloating = isTabFloating,
            chromePolicy = topChromePolicy,
            labelMode = topTabLabelMode
        )
    }
    val searchCollapseDistanceDp = com.android.purebilibili.feature.home.resolveHomeTopSearchScrollDistance(
        searchBarHeight = searchBarHeightDp,
        searchToTabsSpacing = topSearchMetrics.tabsSpacing,
        extraSpacing = resolveHomeTopSearchCollapseExtraSpacing(topChromePolicy),
        hideTopTabs = hideTopTabs,
    )
    val searchBarHeightPx = with(density) { searchBarHeightDp.toPx() }
    val searchCollapseDistancePx = with(density) { searchCollapseDistanceDp.toPx() }
    val tabRowHeightPx = with(density) { tabRowHeightDp.toPx() }

    // 订阅布局结果：收缩关闭或进度钳制后，原始偏移变化不再触发顶栏重组。
    val scrollLayout = remember(
        searchBarHeightPx,
        searchCollapseDistancePx,
        tabRowHeightPx,
        isHeaderCollapseEnabled
    ) {
        derivedStateOf(structuralEqualityPolicy()) {
            resolveHomeHeaderScrollLayout(
                headerOffsetPx = currentHeaderOffsetProvider(),
                searchBarHeightPx = searchBarHeightPx,
                searchCollapseDistancePx = searchCollapseDistancePx,
                tabRowHeightPx = tabRowHeightPx,
                isHeaderCollapseEnabled = isHeaderCollapseEnabled,
            )
        }
    }
    val expandedTabHeight by remember(scrollLayout, density) {
        derivedStateOf(structuralEqualityPolicy()) {
            with(density) { scrollLayout.value.tabRowHeightPx.toDp() }
        }
    }
    val collapsedHandleHeight = if (isHeaderCollapseEnabled || isTopTabsAutoCollapseEnabled) {
        AppSpacingTokens.None
    } else {
        resolveHomeTopCollapsedHandleHeight()
    }
    val currentTabHeightState = animateDpAsState(
        targetValue = if (hideTopTabs) {
            AppSpacingTokens.None
        } else if (topTabsVisible && returnTabRevealFraction != null) {
            collapsedHandleHeight + (expandedTabHeight - collapsedHandleHeight) * returnTabRevealFraction
        } else {
            resolveHomeTopTabPresentationHeight(
                expandedHeight = expandedTabHeight,
                isCollapsed = topTabsVisible && topTabsCollapsed,
                collapsedHandleHeight = collapsedHandleHeight,
            )
        },
        animationSpec = if (returnTabRevealFraction != null) snap() else AppMotionTokens.standardSpec(),
        label = "currentTabHeight"
    )
    val currentTabHeight by currentTabHeightState
    val tabRowMounted by remember(currentTabHeightState, density) {
        derivedStateOf { with(density) { currentTabHeight.roundToPx() > 0 } }
    }
    val tabRowSavedState = rememberSaveableStateHolder()
    val tabAlphaState = remember(scrollLayout) {
        derivedStateOf(structuralEqualityPolicy()) { scrollLayout.value.tabAlpha }
    }
    val tabAlpha by tabAlphaState
    // 布局/绘制直接读取实时进度；模糊层几何仍由上面的 scrollLayout 驱动。
    val revealFractionProvider: () -> Float = remember(
        searchBarHeightPx,
        searchCollapseDistancePx,
        isHeaderCollapseEnabled,
        headerOffsetProvider,
    ) {
        val effectiveCollapseDistancePx = searchCollapseDistancePx.coerceAtLeast(searchBarHeightPx)
        val provider: () -> Float = {
            if (!isHeaderCollapseEnabled) {
                1f
            } else if (effectiveCollapseDistancePx > 0f) {
                (1f + currentHeaderOffsetProvider() / effectiveCollapseDistancePx).coerceIn(0f, 1f)
            } else {
                0f
            }
        }
        provider
    }
    // 裁剪留在固定外层；平移直接在图层阶段读取，不经组合发布每帧的快照闭包。
    val searchContentTranslationProvider: () -> Float = remember(searchBarHeightPx, revealFractionProvider) {
        {
            resolveHomeTopSearchContentTranslationYPx(
                searchRevealFraction = revealFractionProvider(),
                searchBarHeightPx = searchBarHeightPx,
            )
        }
    }
    val integratedCollapsedTopBar by remember(
        searchBarHeightPx, revealFractionProvider, topChromePolicy.tabPresentation,
    ) {
        derivedStateOf(structuralEqualityPolicy()) {
            shouldUseIntegratedCollapsedHomeTopBar(
                searchRevealFraction = if (searchBarHeightPx > 0f) revealFractionProvider() else 0f,
                presentation = topChromePolicy.tabPresentation,
            )
        }
    }
    // 阈值布尔：仅在跨过边界的一帧重组，不再随连续进度逐帧重组。
    val searchRowRevealed by remember(revealFractionProvider) {
        derivedStateOf { revealFractionProvider() > 0f }
    }
    val searchRowMounted by remember(searchBarHeightPx, revealFractionProvider) {
        derivedStateOf { (searchBarHeightPx * revealFractionProvider()).roundToInt() > 0 }
    }
    val searchRowFullyRevealed by remember(revealFractionProvider) {
        derivedStateOf { revealFractionProvider() >= 1f }
    }
    val topActionSurfaceModifier = if (
        usePlainIllustratedTopTabs ||
        (!searchRowMounted && !(topActionsBesideTabs && tabRowMounted))
    ) {
        Modifier
    } else if (topActionGlassActive) {
        Modifier.biliPaiFloatingDockShell(
            backdrop = topActionBackdrop,
            interactionLayerBlock = topActionElasticState.layerBlock,
            interactionState = topActionElasticState,
            containerColor = AppSurfaceTokens.surfaceContainerHigh(),
            pressProgress = 0f,
            shape = edgeButtonShape,
            lensIntensity = resolveFloatingDockGeometryScale(
                resolveHomeTopSettingsButtonSize(topChromePolicy).value,
            ),
            liquidGlassTuning = liquidGlassTuning,
        )
    } else {
        // Miuix 原生按钮的磨砂由顶部栏磨砂控制，玻璃回退与 MD3 沿用各自的顶栏材质。
        val blurTopAction = if (useNativeTopAction) isHeaderBlurEnabled else isTopChromeBlurEnabled
        val topActionRenderMode = if (blurTopAction) {
            HomeTopChromeRenderMode.BLUR
        } else {
            HomeTopChromeRenderMode.PLAIN
        }
        Modifier.homeTopChromeSurface(
            renderMode = topActionRenderMode,
            shape = edgeButtonShape,
            surfaceColor = resolveHomeTopEdgeControlContainerColor(
                isLightMode = isLightMode,
                renderMode = topActionRenderMode,
            ),
            hazeState = hazeState,
            miuixBackdrop = topActionBackdrop,
            liquidStyle = liquidStyle,
            liquidGlassTuning = liquidGlassTuning,
            liquidGlassPreset = bottomBarLiquidGlassPreset,
            motionTier = motionTier,
            isScrolling = topChromeMotionPolicy.isScrolling,
            isTransitionRunning = topChromeMotionPolicy.isTransitionRunning,
            forceLowBlurBudget = forceLowBlurBudget,
        )
    }
    val unifiedPanelCornerRadius = resolveHomeTopUnifiedPanelCornerRadius(
        chromePolicy = topChromePolicy,
        collapsedIntoStatusBar = integratedCollapsedTopBar
    )
    val unifiedPanelShape = if (unifiedPanelCornerRadius == AppSpacingTokens.None) {
        androidx.compose.ui.graphics.RectangleShape
    } else {
        RoundedCornerShape(unifiedPanelCornerRadius).withGlassCorners(topChromeLiquidGlassEnabled)
    }
    val unifiedPanelHorizontalPadding = resolveHomeTopUnifiedPanelHorizontalPadding(topChromePolicy)
    val unifiedPanelInnerPadding = resolveHomeTopUnifiedPanelInnerPadding(
        chromePolicy = topChromePolicy,
        collapsedIntoStatusBar = integratedCollapsedTopBar
    )
    val searchToTabsSpacing = topSearchMetrics.tabsSpacing
    val tabHorizontalPaddingState = animateDpAsState(
        targetValue = resolveHomeTopTabHorizontalPadding(
            isTabFloating = isTabFloating,
            chromePolicy = topChromePolicy,
        ),
        animationSpec = AppMotionTokens.standardSpec(),
        label = "tabHorizontalPadding"
    )
    val tabVerticalPaddingState = animateDpAsState(
        targetValue = resolveHomeTopTabVerticalPaddingDp(isTabFloating).dp,
        animationSpec = AppMotionTokens.standardSpec(),
        label = "tabVerticalPadding"
    )
    val tabVerticalOffsetState = animateDpAsState(
        targetValue = resolveHomeTopTabYOffsetDp(isTabFloating).dp,
        animationSpec = AppMotionTokens.standardSpec(),
        label = "tabVerticalOffset"
    )
    val tabShadowElevationState = animateDpAsState(
        targetValue = if (useDetachedTopTabDock && usesNativeContainerTreatment) {
            // Native (MIUIX) detached capsule dock always lifts a hair so the long pill
            // reads as a floating segment over the feed below.
            AppSpacingTokens.Small
        } else if (usesNativeContainerTreatment) {
            AppSpacingTokens.None
        } else if (isTabFloating) {
            AppSpacingTokens.Small
        } else {
            AppSpacingTokens.None
        },
        animationSpec = AppMotionTokens.standardSpec(),
        label = "tabShadowElevation"
    )
    val tabOverlayAlpha = resolveHomeTopTabOverlayAlpha(
        materialMode = effectiveTabMaterialMode,
        isTabFloating = isTabFloating,
        containerAlpha = tabChromeColors.containerColor.alpha
    )
    val tabContentAlphaState = animateFloatAsState(
        targetValue = if (topTabsVisible) {
            returnTabRevealFraction ?: if (topTabsCollapsed) 0f else 1f
        } else {
            0f
        },
        animationSpec = if (returnTabRevealFraction != null) snap() else AppMotionTokens.standardSpec(),
        label = "tabContentAlpha"
    )
    val tabContentAlpha by tabContentAlphaState
    val isTopTabViewportSyncEnabled by remember(currentTabHeightState, tabAlphaState, tabContentAlphaState) {
        derivedStateOf(structuralEqualityPolicy()) {
            resolveHomeTopTabViewportSyncEnabled(
                currentTabHeightDp = currentTabHeight.value,
                tabAlpha = tabAlpha,
                tabContentAlpha = tabContentAlpha,
            )
        }
    }
    val effectiveContinuousSlabRenderMode = resolveEffectiveHomeTopContinuousSlabRenderMode(
        renderMode = continuousSlabRenderMode,
        liquidGlassEnabled = isGlassEnabled || topChromeLiquidGlassEnabled,
        integratedCollapsedTopBar = integratedCollapsedTopBar,
    )
    val effectiveTopPanelChromeRenderMode = if (integratedCollapsedTopBar) {
        HomeTopChromeRenderMode.PLAIN
    } else {
        topPanelChromeRenderMode
    }
    val useUnifiedLiquidChrome = embedTopTabsInUnifiedPanel &&
        (
            effectiveTopPanelChromeRenderMode == HomeTopChromeRenderMode.LIQUID_GLASS_BACKDROP ||
                effectiveTopPanelChromeRenderMode == HomeTopChromeRenderMode.LIQUID_GLASS_HAZE
        )
    val unifiedLocalTabChromeRenderMode = resolveHomeTopUnifiedLocalTabChromeRenderMode(
        renderMode = tabChromeRenderMode,
        usesNativeContainerTreatment = usesNativeContainerTreatment,
        usesTonalContainerTreatment = usesTonalContainerTreatment,
    )
    val effectiveTabChromeRenderMode = if (useUnifiedTopPanel) {
        resolveHomeTopUnifiedTabChromeRenderMode(
            localTabChromeRenderMode = unifiedLocalTabChromeRenderMode,
            usesTonalContainerTreatment = usesTonalContainerTreatment,
            useUnifiedLiquidChrome = useUnifiedLiquidChrome
        )
    } else {
        localTabChromeRenderMode
    }
    val topTabDockChromeRenderMode = resolveHomeTopTabDockChromeRenderMode(
        detachedTopTabDock = useDetachedTopTabDock,
        localTabChromeRenderMode = unifiedLocalTabChromeRenderMode,
        hasHazeState = hazeState != null,
    )
    val topTabDockHazeState = hazeState.takeIf {
        shouldApplyHomeTopTabDockHaze(
            embeddedInUnifiedPanel = embedTopTabsInUnifiedPanel,
            continuousSlabRenderMode = continuousSlabRenderMode,
        )
    }
    val effectiveTabSurfaceColor = if (useDetachedTopTabDock) {
        resolveHomeTopDetachedTabDockSurfaceColor(
            isLightMode = isLightMode,
            renderMode = topTabDockChromeRenderMode
        )
    } else if (useUnifiedTopPanel) {
        resolveHomeTopUnifiedTabSurfaceColor(
            tabContainerColor = tabChromeColors.containerColor,
            tabOverlayAlpha = tabOverlayAlpha,
            usesTonalContainerTreatment = usesTonalContainerTreatment,
            useUnifiedLiquidChrome = useUnifiedLiquidChrome,
            tabChromeRenderMode = effectiveTabChromeRenderMode
        )
    } else {
        tabSurfaceColor.copy(alpha = tabOverlayAlpha)
    }
    val renderUnifiedTopPanelChrome by remember(
        embedTopTabsInUnifiedPanel,
        revealFractionProvider,
        integratedCollapsedTopBar,
    ) {
        derivedStateOf {
            embedTopTabsInUnifiedPanel && shouldRenderHomeTopUnifiedPanelChrome(
                searchHeightDp = searchBarHeightPx * revealFractionProvider(),
                tabHeightDp = currentTabHeight.value,
                integratedCollapsedTopBar = integratedCollapsedTopBar
            )
        }
    }
    val drawUnifiedTopPanelChrome =
        renderUnifiedTopPanelChrome && effectiveTopPanelChromeRenderMode != HomeTopChromeRenderMode.PLAIN
    val drawTopSearchDivider =
        !hideTopTabs &&
            useUnifiedTopPanel &&
            shouldShowUnifiedHomeTopPanelDivider(topChromePolicy) &&
            drawUnifiedTopPanelChrome &&
            searchRowRevealed
    val topTabLiquidGlassEnabled = resolveHomeTopChromeLiquidGlassEnabled(homeSettings)
    // 移动胶囊只绘制选中项，标签轨道直接承接顶部连续模糊层，避免搜索框下方
    // 再出现一整块高对比的白色 dock。其余 presentation 仍保留独立轨道以保证可读性。
    val drawTopTabDockChrome = drawTopTabOuterChromeSurface
    val useTopTabBottomBarMatchedDock = drawTopTabDockChrome
    val topTabInnerOwnsFloatingDockShell =
        useTopTabBottomBarMatchedDock || topTabLiquidGlassEnabled
    // Floating dock shell + tabs share one wrap decision so glass length matches content.
    val wrapTopTabDockFloatingStyle = if (embedTopTabsInUnifiedPanel) false else isTabFloating
    val wrapTopTabDockHasOuterChrome = drawTopTabDockChrome && !embedTopTabsInUnifiedPanel
    val wrapTopTabDockWidth = shouldWrapTopTabDockWidth(
        isFloatingStyle = wrapTopTabDockFloatingStyle,
        hasOuterChromeSurface = wrapTopTabDockHasOuterChrome,
        edgeToEdge = integratedCollapsedTopBar
    )
    val isProgressiveBlurRequested = progressiveTopBlurEnabled
    val isProgressiveBlurEligible = shouldUseBiliPaiProgressiveTopBlur(
        enabled = isProgressiveBlurRequested && !isHeaderBlurEnabled,
        hasBackdrop = true,
        blurRadiusDp = liquidGlassTuning.progressiveBlurRadius,
    ) && !isLowBlurBudgetForced(forceLowBlurBudget)
    val isProgressiveBlurActive = isProgressiveBlurEligible && miuixBackdrop != null
    val isProgressiveFadeActive = progressiveTopFadeEnabled && !isHeaderBlurEnabled
    val topChromeWallpaperPalette = if (!hasIllustratedHeader) {
        currentTopChromeWallpaperPalette(MaterialTheme.colorScheme.background)
    } else null
    val wallpaperTopReadability = topChromeWallpaperPalette?.readability?.top
    val wallpaperProtectionActive = isProgressiveBlurActive && wallpaperTopReadability != null
    // 仅调整渐进模糊/纯色渐隐的保护层，关闭特效后的原生容器保持原有材质。
    val topFadeSurfaceColor = resolveTopChromeFadeColor(
        surfaceColor = MaterialTheme.colorScheme.background,
        foregroundColor = topForegroundColor,
        blurred = isProgressiveBlurActive,
        backgroundColor = topChromeWallpaperPalette?.topColor,
        readabilityBand = wallpaperTopReadability,
    )

    val progressiveBlurBottomExtension = resolveProgressiveTopBlurBottomExtension(
        // 背景首次录制就绪前也保留有效特效的几何范围，避免渐隐高度随后跳变。
        enabled = isProgressiveBlurEligible ||
            (!isGlassEnabled && !topChromeLiquidGlassEnabled && isProgressiveFadeActive),
        endFraction = if (isProgressiveBlurEligible) liquidGlassTuning.progressiveBlurEndFraction else 1f,
    )
    val tabBorderAlpha = if (isTabFloating) tabChromeStyle.borderAlpha else 0f
    val topLayoutOrder = homeSettings?.homeTopLayoutOrder ?: HomeTopLayoutOrder.SEARCH_THEN_TABS
    val nativeProgressiveLayout = !isGlassEnabled && !topChromeLiquidGlassEnabled &&
        (isProgressiveBlurEligible || isProgressiveFadeActive)
    val nativeProgressiveProtection = nativeProgressiveLayout &&
        (isProgressiveBlurActive || isProgressiveFadeActive)
    val panelVerticalInset = if (embedTopTabsInUnifiedPanel && renderUnifiedTopPanelChrome) {
        unifiedPanelInnerPadding
    } else 0.dp
    // 布局阶段实时复算的组合间距与 pinned 内容高度：与组合期 scrollLayout /
    // resolveHomeTopPinnedChromeLayout 同式同源，逐帧变化只触发重排，子树不再重组。
    val searchToTabsSpacingProvider: () -> Dp = remember(
        hideTopTabs, searchToTabsSpacing, drawTopSearchDivider, revealFractionProvider,
    ) {
        {
            if (hideTopTabs) {
                AppSpacingTokens.None
            } else {
                searchToTabsSpacing * revealFractionProvider() + if (drawTopSearchDivider) {
                    AppSpacingTokens.Micro / 2 + AppSpacingTokens.ExtraSmall * revealFractionProvider()
                } else {
                    AppSpacingTokens.None
                }
            }
        }
    }
    val dividerBottomSpacingProvider: () -> Dp = remember(revealFractionProvider) {
        { AppSpacingTokens.ExtraSmall * revealFractionProvider() }
    }
    val pinnedChromeContentHeightProvider: () -> Dp = remember(
        statusBarHeight,
        searchBarHeightPx,
        searchCollapseDistancePx,
        isHeaderCollapseEnabled,
        hideTopTabs,
        searchToTabsSpacing,
        drawTopSearchDivider,
        density,
        revealFractionProvider,
    ) {
        {
            val visibleSearchHeight = with(density) {
                (searchBarHeightPx * revealFractionProvider()).toDp()
            }
            resolveHomeTopPinnedChromeLayout(
                statusBarHeight = statusBarHeight,
                visibleSearchHeight = visibleSearchHeight,
                tabRowHeight = currentTabHeight,
                searchToTabsSpacing = searchToTabsSpacingProvider(),
                renderMode = effectiveContinuousSlabRenderMode,
            ).tabTop + currentTabHeight
        }
    }
    // 连续材质几何只使该组合范围失效；前景标签、搜索框不订阅搜索收缩高度。
    val materialLayers: @Composable () -> Unit = {
        HomeHeaderMaterialLayers(
            density = density,
            hideTopTabs = hideTopTabs,
            expandedTabHeight = expandedTabHeight,
            currentTabHeight = currentTabHeight,
            tabAlpha = tabAlpha,
            tabContentAlpha = tabContentAlpha,
            scrollLayout = scrollLayout,
            searchBarHeightPx = searchBarHeightPx,
            searchToTabsSpacing = searchToTabsSpacing,
            drawTopSearchDivider = drawTopSearchDivider,
            statusBarHeight = statusBarHeight,
            panelVerticalInset = panelVerticalInset,
            topLayoutOrder = topLayoutOrder,
            embedTopTabsInUnifiedPanel = embedTopTabsInUnifiedPanel,
            tabVerticalOffsetState = tabVerticalOffsetState,
            progressiveBlurBottomExtension = progressiveBlurBottomExtension,
            nativeProgressiveLayout = nativeProgressiveLayout,
            nativeProgressiveProtection = nativeProgressiveProtection,
            isGlassEnabled = isGlassEnabled,
            topChromeLiquidGlassEnabled = topChromeLiquidGlassEnabled,
            isHeaderBlurEnabled = isHeaderBlurEnabled,
            isProgressiveBlurRequested = isProgressiveBlurRequested,
            isProgressiveBlurActive = isProgressiveBlurActive,
            isProgressiveFadeActive = isProgressiveFadeActive,
            wallpaperProtectionActive = wallpaperProtectionActive,
            hasWallpaperTopReadability = wallpaperTopReadability != null,
            topFadeSurfaceColor = topFadeSurfaceColor,
            effectiveContinuousSlabRenderMode = effectiveContinuousSlabRenderMode,
            headerChromeColors = headerChromeColors,
            backgroundAlpha = backgroundAlpha,
            usesNativeContainerTreatment = usesNativeContainerTreatment,
            hazeState = hazeState,
            miuixBackdrop = miuixBackdrop,
            liquidStyle = liquidStyle,
            liquidGlassTuning = liquidGlassTuning,
            bottomBarLiquidGlassPreset = bottomBarLiquidGlassPreset,
            motionTier = motionTier,
            topChromeMotionPolicy = topChromeMotionPolicy,
            forceLowBlurBudget = forceLowBlurBudget,
            pinnedChromeContentHeightProvider = pinnedChromeContentHeightProvider,
        )
    }
    val topTabsContent: @Composable (Dp) -> Unit = tabs@{ maxDockWidth ->
        // 高度与布局使用同一像素边界，退场仍可见时保留频道栏。
        if (!tabRowMounted) return@tabs
        HomeHeaderTopTabsSlot(
            maxDockWidth = maxDockWidth,
            interactionBudget = interactionBudget,
            tabShadowElevationState = tabShadowElevationState,
            uiSkinDecoration = uiSkinDecoration,
            topChromeLiquidGlassEnabled = topChromeLiquidGlassEnabled,
            expandedTabHeight = expandedTabHeight,
            currentTabHeightState = currentTabHeightState,
            tabAlphaState = tabAlphaState,
            tabContentAlphaState = tabContentAlphaState,
            usePlainIllustratedTopTabs = usePlainIllustratedTopTabs,
            useUnifiedTopPanel = useUnifiedTopPanel,
            embedTopTabsInUnifiedPanel = embedTopTabsInUnifiedPanel,
            topChromePolicy = topChromePolicy,
            tabHorizontalPaddingState = tabHorizontalPaddingState,
            tabVerticalPaddingState = tabVerticalPaddingState,
            tabVerticalOffsetState = tabVerticalOffsetState,
            topTabInnerOwnsFloatingDockShell = topTabInnerOwnsFloatingDockShell,
            isTabFloating = isTabFloating,
            tabShape = tabShape,
            useTopTabBottomBarMatchedDock = useTopTabBottomBarMatchedDock,
            topTabDockChromeRenderMode = topTabDockChromeRenderMode,
            effectiveTabChromeRenderMode = effectiveTabChromeRenderMode,
            hasIllustratedHeader = hasIllustratedHeader,
            effectiveTabSurfaceColor = effectiveTabSurfaceColor,
            topTabDockHazeState = topTabDockHazeState,
            hazeState = hazeState,
            miuixBackdrop = miuixBackdrop,
            liquidStyle = liquidStyle,
            liquidGlassTuning = liquidGlassTuning,
            bottomBarLiquidGlassPreset = bottomBarLiquidGlassPreset,
            motionTier = motionTier,
            tabChromeMotionPolicy = tabChromeMotionPolicy,
            forceLowBlurBudget = forceLowBlurBudget,
            tabBorderAlpha = tabBorderAlpha,
            isLightMode = isLightMode,
            tabChromeRenderMode = tabChromeRenderMode,
            topTabsVisible = topTabsVisible,
            isTopTabsManualCollapseEnabled = isTopTabsManualCollapseEnabled,
            isHeaderCollapseEnabled = isHeaderCollapseEnabled,
            isTopTabsAutoCollapseEnabled = isTopTabsAutoCollapseEnabled,
            topTabsCollapsed = topTabsCollapsed,
            returnTabRevealFraction = returnTabRevealFraction,
            onTopTabsCollapsedChange = onTopTabsCollapsedChange,
            drawTopTabDockChrome = drawTopTabDockChrome,
            topTabLiquidGlassEnabled = topTabLiquidGlassEnabled,
            wrapTopTabDockWidth = wrapTopTabDockWidth,
            topCategories = topCategories,
            topCategoryKeys = topCategoryKeys,
            topTabLabelMode = topTabLabelMode,
            tabRowSavedState = tabRowSavedState,
            categoryIndex = categoryIndex,
            onCategorySelected = onCategorySelected,
            onCategoryReselected = onCategoryReselected,
            onPartitionClick = onPartitionClick,
            pagerState = pagerState,
            homeSettings = homeSettings,
            resolvedSkinHeaderForeground = resolvedSkinHeaderForeground,
            integratedCollapsedTopBar = integratedCollapsedTopBar,
            isTransitionRunning = isTransitionRunning,
            isTopTabViewportSyncEnabled = isTopTabViewportSyncEnabled,
            useLegacyHomeTopTabs = useLegacyHomeTopTabs,
            topActionsBesideTabs = topActionsBesideTabs,
            user = user,
            avatarAnchor = avatarAnchor,
            avatarMotion = avatarMotion,
            openAvatar = openAvatar,
            useNativeTopAction = useNativeTopAction,
            openTopRightAction = openTopRightAction,
            topRightActionContentDescription = topRightActionContentDescription,
            topRightActionSize = topRightActionSize,
            topActionElasticState = topActionElasticState,
            topActionGlassActive = topActionGlassActive,
            endActionLandingMotion = endActionLandingMotion,
            endActionLinkedMotion = endActionLinkedMotion,
            topRightActionSourceModifier = topRightActionSourceModifier,
            topRightUnreadBadge = topRightUnreadBadge,
            topRightUnreadBadgeLayout = topRightUnreadBadgeLayout,
            endActionBadgeMotion = linkedControlMotion(HomeHeaderControl.END_ACTION),
            topActionSurfaceModifier = topActionSurfaceModifier,
            topRightActionIcon = topRightActionIcon,
            topForegroundColor = topForegroundColor,
            tabsBackdropModifier = topTabsBackdropSource?.modifier ?: Modifier,
            sideActionElevationScope = searchRowElevationScope,
        )
    }

    androidx.compose.runtime.CompositionLocalProvider(
        com.android.purebilibili.core.ui.LocalProgressiveTopChromeActive provides
            (isProgressiveBlurActive || isProgressiveFadeActive),
    ) {
    HomeHeaderControlBounds(
        modifier = Modifier
            .fillMaxWidth()
            .zIndex(10f)
    ) {
        val fullTopDockWidth = maxWidth
        // Plain/native tabs align to the top controls. The bottom-bar-backed dock uses the
        // full parent width so its width resolver receives the same constraint as the bottom dock.
        val topControlsContentWidth = resolveHomeTopControlsContentWidthDp(
            containerWidthDp = maxWidth,
            chromePolicy = topChromePolicy
        )
        materialLayers()
        // The skin head artwork belongs to the complete pinned header, not only the
        // search/tabs panel. Drawing it here lets the same crop continue behind the
        // transparent status bar while the controls remain layered above it.
        if (!topTrimImagePath.isNullOrBlank()) {
            HomeHeaderSkinBackdrop(
                topTrimImagePath = topTrimImagePath,
                topChromeLiquidGlassEnabled = topChromeLiquidGlassEnabled,
                isProgressiveBlurEligible = isProgressiveBlurEligible,
                isProgressiveFadeActive = isProgressiveFadeActive,
                pinnedChromeContentHeightProvider = pinnedChromeContentHeightProvider,
                fallbackTint = uiSkinDecoration?.topAtmosphereTint ?: headerChromeColors.containerColor,
            )
        }
        CompositionLocalProvider(
            com.android.purebilibili.core.ui.LocalGlobalWallpaperBackdropVisible provides (
                com.android.purebilibili.core.ui.LocalGlobalWallpaperBackdropVisible.current ||
                    hasIllustratedHeader
                )
        ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .onGloballyPositioned { coordinates ->
                    onContentHeightPxChanged?.invoke(coordinates.size.height.toFloat())
                }
                .padding(bottom = AppSpacingTokens.None) // Reset padding, controlled by spacer
        ) {
            Spacer(Modifier.height(statusBarHeight))

            // 2. Search Bar + Avatar + right action
            // The panel material is a sibling behind the controls: clipping a material ancestor
            // also clips elastic avatars/actions even when the search row is fully expanded.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (embedTopTabsInUnifiedPanel) {
                            Modifier.padding(horizontal = unifiedPanelHorizontalPadding)
                        } else Modifier
                    )
            ) {
                if (embedTopTabsInUnifiedPanel && drawUnifiedTopPanelChrome) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .homeTopChromeSurface(
                                renderMode = effectiveTopPanelChromeRenderMode,
                                shape = unifiedPanelShape,
                                surfaceColor = headerChromeColors.containerColor,
                                hazeState = hazeState,

                                miuixBackdrop = miuixBackdrop,

                                liquidStyle = liquidStyle,
                                liquidGlassTuning = liquidGlassTuning,
                                liquidGlassPreset = bottomBarLiquidGlassPreset,
                                motionTier = motionTier,
                                isScrolling = topChromeMotionPolicy.isScrolling,
                                isTransitionRunning = topChromeMotionPolicy.isTransitionRunning,
                                forceLowBlurBudget = forceLowBlurBudget,
                                preferFlatGlass = resolveHomeTopWideChromePreferFlatGlass(
                                    effectiveTopPanelChromeRenderMode
                                )
                            )
                            .then(
                                if (
                                    drawUnifiedTopPanelChrome &&
                                    !integratedCollapsedTopBar &&
                                    !useUnifiedLiquidChrome
                                ) {
                                    Modifier.border(AppSpacingTokens.Micro * 0.4f, headerChromeColors.borderColor, unifiedPanelShape)
                                } else {
                                    Modifier
                                }
                            )
                    )
                }
                if (
                    drawUnifiedTopPanelChrome &&
                    useUnifiedTopPanel &&
                    !integratedCollapsedTopBar &&
                    !useUnifiedLiquidChrome
                ) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                resolveHomeTopUnifiedPanelReadabilityColor(
                                    isLightMode = isLightMode,
                                    renderMode = effectiveTopPanelChromeRenderMode
                                ),
                                shape = unifiedPanelShape
                            )
                    )
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (embedTopTabsInUnifiedPanel) {
                                Modifier.padding(
                                    horizontal = if (integratedCollapsedTopBar) AppSpacingTokens.None else unifiedPanelInnerPadding,
                                    vertical = if (renderUnifiedTopPanelChrome) {
                                        unifiedPanelInnerPadding
                                    } else {
                                        AppSpacingTokens.None
                                    }
                                )
                            } else {
                                Modifier
                            }
                        )
                ) {
                    if (!hideTopTabs && topLayoutOrder == HomeTopLayoutOrder.TABS_THEN_SEARCH) {
                        topTabsContent(
                            if (topTabInnerOwnsFloatingDockShell || useLegacyHomeTopTabs) {
                                fullTopDockWidth
                            } else {
                                topControlsContentWidth
                            }
                        )
                        if (drawTopSearchDivider) {
                            Spacer(modifier = Modifier.homeHeaderDeferredHeight(searchToTabsSpacingProvider))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(AppSpacingTokens.Micro / 2)
                                    .drawBehind {
                                        drawRect(
                                            headerChromeColors.borderColor.copy(
                                                alpha = resolveHomeTopUnifiedPanelDividerAlpha(topChromeRenderMode) *
                                                    revealFractionProvider()
                                            )
                                        )
                                    }
                            )
                            Spacer(modifier = Modifier.homeHeaderDeferredHeight(dividerBottomSpacingProvider))
                        } else {
                            Spacer(modifier = Modifier.homeHeaderDeferredHeight(searchToTabsSpacingProvider))
                        }
                    }

                    // 完全收起时卸载搜索行的局部材质和交互；频道栏与共享顶栏材质在外层。
                    if (searchRowMounted) {
                        HomeHeaderSearchControlRow(
                            searchBarHeightPx = searchBarHeightPx,
                            searchBarHeightDp = searchBarHeightDp,
                            revealFractionProvider = revealFractionProvider,
                            searchRowFullyRevealed = searchRowFullyRevealed,
                            searchContentTranslationProvider = searchContentTranslationProvider,
                            embedTopTabsInUnifiedPanel = embedTopTabsInUnifiedPanel,
                            topChromePolicy = topChromePolicy,
                            topChromeLiquidGlassEnabled = topChromeLiquidGlassEnabled,
                            user = user,
                            avatarAnchor = avatarAnchor,
                            avatarMotion = avatarMotion,
                            openAvatar = openAvatar,
                            edgeButtonShape = edgeButtonShape,
                            useBottomBarMatchedTopControls = useBottomBarMatchedTopControls,
                            useUnifiedTopPanel = useUnifiedTopPanel,
                            useUnifiedLiquidChrome = useUnifiedLiquidChrome,
                            topChromeRenderMode = topChromeRenderMode,
                            localTopChromeRenderMode = localTopChromeRenderMode,
                            headerChromeColors = headerChromeColors,
                            hazeState = hazeState,
                            miuixBackdrop = searchRowBackdrop,
                            elevationScope = searchRowElevationScope,
                            liquidStyle = liquidStyle,
                            liquidGlassTuning = liquidGlassTuning,
                            bottomBarLiquidGlassPreset = bottomBarLiquidGlassPreset,
                            motionTier = motionTier,
                            topChromeMotionPolicy = topChromeMotionPolicy,
                            forceLowBlurBudget = forceLowBlurBudget,
                            topForegroundColor = topForegroundColor,
                            bottomBarSearchEnabled = bottomBarSearchEnabled,
                            nativeMiuixSearch = nativeMiuixSearch,
                            searchLandingMotion = landingMotion(HomeHeaderControl.SEARCH),
                            searchAnchor = searchAnchor,
                            skinSearchImagePath = uiSkinDecoration?.searchCapsuleImagePath,
                            searchLiquidGlassEnabled = searchLiquidGlassEnabled,
                            searchChromeMaterialMode = searchChromeMaterialMode,
                            useTopControlBlur = useTopControlBlur,
                            openSearch = openSearch,
                            searchIcon = topActionIcons.search,
                            searchIconOpticalScale = searchIconOpticalScale,
                            isLightMode = isLightMode,
                            topRightActionSize = topRightActionSize,
                            topRightUnreadBadgeLayout = topRightUnreadBadgeLayout,
                            topRightUnreadBadge = topRightUnreadBadge,
                            endActionLandingMotion = endActionLandingMotion,
                            useNativeTopAction = useNativeTopAction,
                            openTopRightAction = openTopRightAction,
                            topRightActionContentDescription = topRightActionContentDescription,
                            topActionElasticState = topActionElasticState,
                            topActionGlassActive = topActionGlassActive,
                            topRightActionSourceModifier = topRightActionSourceModifier,
                            endActionLinkedMotion = endActionLinkedMotion,
                            topActionSurfaceModifier = topActionSurfaceModifier,
                            topRightActionIcon = topRightActionIcon,
                            resolvedSkinHeaderForeground = resolvedSkinHeaderForeground,
                            topActionIconAlpha = topActionIconAlpha,
                            endActionBadgeMotion = linkedControlMotion(HomeHeaderControl.END_ACTION),
                        )
                    }

                    if (!hideTopTabs && topLayoutOrder == HomeTopLayoutOrder.SEARCH_THEN_TABS) {
                        if (drawTopSearchDivider) {
                            Spacer(modifier = Modifier.homeHeaderDeferredHeight(searchToTabsSpacingProvider))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(AppSpacingTokens.Micro / 2)
                                    .drawBehind {
                                        drawRect(
                                            headerChromeColors.borderColor.copy(
                                                alpha = resolveHomeTopUnifiedPanelDividerAlpha(topChromeRenderMode) *
                                                    revealFractionProvider()
                                            )
                                        )
                                    }
                            )
                            Spacer(modifier = Modifier.homeHeaderDeferredHeight(dividerBottomSpacingProvider))
                        } else {
                            Spacer(modifier = Modifier.homeHeaderDeferredHeight(searchToTabsSpacingProvider))
                        }

                        topTabsContent(
                            if (topTabInnerOwnsFloatingDockShell || useLegacyHomeTopTabs) {
                                fullTopDockWidth
                            } else {
                                topControlsContentWidth
                            }
                        )
                    }
                }
            }
        }
        }
    }
    }
}

@Composable
private fun HomeHeaderMaterialLayers(
    density: androidx.compose.ui.unit.Density,
    hideTopTabs: Boolean,
    expandedTabHeight: Dp,
    currentTabHeight: Dp,
    tabAlpha: Float,
    tabContentAlpha: Float,
    scrollLayout: State<HomeHeaderScrollLayout>,
    searchBarHeightPx: Float,
    searchToTabsSpacing: Dp,
    drawTopSearchDivider: Boolean,
    statusBarHeight: Dp,
    panelVerticalInset: Dp,
    topLayoutOrder: HomeTopLayoutOrder,
    embedTopTabsInUnifiedPanel: Boolean,
    tabVerticalOffsetState: State<Dp>,
    progressiveBlurBottomExtension: Dp,
    nativeProgressiveLayout: Boolean,
    nativeProgressiveProtection: Boolean,
    isGlassEnabled: Boolean,
    topChromeLiquidGlassEnabled: Boolean,
    isHeaderBlurEnabled: Boolean,
    isProgressiveBlurRequested: Boolean,
    isProgressiveBlurActive: Boolean,
    isProgressiveFadeActive: Boolean,
    wallpaperProtectionActive: Boolean,
    hasWallpaperTopReadability: Boolean,
    topFadeSurfaceColor: Color,
    effectiveContinuousSlabRenderMode: HomeTopChromeRenderMode,
    headerChromeColors: HomeGlassResolvedColors,
    backgroundAlpha: Float,
    usesNativeContainerTreatment: Boolean,
    hazeState: HazeState?,
    miuixBackdrop: top.yukonga.miuix.kmp.blur.Backdrop?,
    liquidStyle: LiquidGlassStyle,
    liquidGlassTuning: LiquidGlassTuning,
    bottomBarLiquidGlassPreset: BottomBarLiquidGlassPreset,
    motionTier: MotionTier,
    topChromeMotionPolicy: HomeTopChromeMotionPolicy,
    forceLowBlurBudget: Boolean,
    pinnedChromeContentHeightProvider: () -> Dp,
) {
    val tabProtectionVisibility = if (!hideTopTabs && expandedTabHeight > 0.dp) {
        (tabAlpha * tabContentAlpha * (currentTabHeight / expandedTabHeight).coerceIn(0f, 1f)).coerceIn(0f, 1f)
    } else 0f
    val currentSearchHeight = with(density) { scrollLayout.value.searchBarHeightPx.toDp() }
    val searchRevealFraction = if (searchBarHeightPx > 0f) {
        (scrollLayout.value.searchBarHeightPx / searchBarHeightPx).coerceIn(0f, 1f)
    } else 0f
    val currentSearchToTabsSpacing = searchToTabsSpacing * searchRevealFraction
    val currentUnifiedDividerBottomSpacing = AppSpacingTokens.ExtraSmall * searchRevealFraction

    val currentTabToSearchSpacing = if (hideTopTabs) {
        AppSpacingTokens.None
    } else {
        currentSearchToTabsSpacing + if (drawTopSearchDivider) {
            AppSpacingTokens.Micro / 2 + currentUnifiedDividerBottomSpacing
        } else {
            AppSpacingTokens.None
        }
    }
    val pinnedChromeLayout = resolveHomeTopPinnedChromeLayout(
        statusBarHeight = statusBarHeight,
        visibleSearchHeight = currentSearchHeight,
        tabRowHeight = currentTabHeight,
        searchToTabsSpacing = currentTabToSearchSpacing,
        renderMode = if (isProgressiveBlurRequested || isProgressiveFadeActive) HomeTopChromeRenderMode.BLUR else effectiveContinuousSlabRenderMode,
        // 连续背景始终覆盖顶部 Dock；独立轨道只负责自身材质与前景可读性。
        includeTabInBlur = true,
    )
    val baseContinuousSlabHeight = pinnedChromeLayout.blurHeight + progressiveBlurBottomExtension
    val pinnedChromeContentHeight = pinnedChromeLayout.tabTop + currentTabHeight
    val protectionTabTop = statusBarHeight + panelVerticalInset +
        (if (topLayoutOrder == HomeTopLayoutOrder.SEARCH_THEN_TABS) {
            currentSearchHeight + currentTabToSearchSpacing
        } else 0.dp) + (if (embedTopTabsInUnifiedPanel) 0.dp else tabVerticalOffsetState.value)
    val protectionTabBottom = protectionTabTop + currentTabHeight
    val protectionContentBottom = maxOf(
        pinnedChromeContentHeight + panelVerticalInset * 2,
        protectionTabBottom,
    )
    val continuousSlabHeight = if (nativeProgressiveLayout) {
        maxOf(baseContinuousSlabHeight, protectionContentBottom + 32.dp)
    } else baseContinuousSlabHeight
    val protectionHeight = maxOf(continuousSlabHeight, protectionContentBottom + 32.dp)
    // 只有非玻璃渐进顶栏限制模糊清晰端，分类保护另由遮罩承担；玻璃继续使用原始参数。
    // 不依赖分类显隐插值，收起分类或交换搜索/分类顺序后仍在实际控件底部归零。
    val continuousSlabTuning = if (nativeProgressiveLayout) {
        val gradient = homeTopReadabilityBlurGradient(
            gradient = ProgressiveBlur.Top.copy(
                startFraction = liquidGlassTuning.progressiveBlurStartFraction,
                endFraction = liquidGlassTuning.progressiveBlurEndFraction,
                curve = liquidGlassTuning.progressiveBlurCurve,
            ),
            contentBottomFraction = (protectionContentBottom / continuousSlabHeight).coerceIn(0f, 1f),
        )
        liquidGlassTuning.copy(
            progressiveBlurStartFraction = gradient.startFraction,
            progressiveBlurEndFraction = gradient.endFraction,
        )
    } else liquidGlassTuning
    val shouldRenderContinuousSlab = effectiveContinuousSlabRenderMode != HomeTopChromeRenderMode.PLAIN ||
        isProgressiveBlurActive ||
        isProgressiveFadeActive
    if (shouldRenderContinuousSlab) {
        val protectedFraction = if (hasWallpaperTopReadability) 0.65f else 0f
        val fadeBrush = if ((isProgressiveFadeActive || wallpaperProtectionActive) &&
            topFadeSurfaceColor.alpha > 0.001f
        ) {
            remember(topFadeSurfaceColor, protectedFraction) {
                Brush.verticalGradient(
                    colorStops = ProgressiveFadeDefaults.createStops(
                        topFadeSurfaceColor, protectedFraction,
                    ).toTypedArray(),
                )
            }
        } else null
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(continuousSlabHeight)
                .homeTopChromeSurface(
                    renderMode = if (isProgressiveBlurActive || isProgressiveFadeActive) HomeTopChromeRenderMode.BLUR else effectiveContinuousSlabRenderMode,
                    shape = resolveHomeTopContinuousSlabShape(),
                    surfaceColor = resolveHomeTopContinuousSlabSurfaceColor(
                        baseColor = headerChromeColors.containerColor,
                        blurAlpha = backgroundAlpha,
                        usesNativeContainerTreatment = usesNativeContainerTreatment,
                        renderMode = effectiveContinuousSlabRenderMode
                    ),
                    hazeState = hazeState,
                    miuixBackdrop = miuixBackdrop,
                    liquidStyle = liquidStyle,
                    liquidGlassTuning = continuousSlabTuning,
                    liquidGlassPreset = bottomBarLiquidGlassPreset,
                    motionTier = motionTier,
                    isScrolling = topChromeMotionPolicy.isScrolling,
                    isTransitionRunning = topChromeMotionPolicy.isTransitionRunning,
                    forceLowBlurBudget = forceLowBlurBudget,
                    useProgressiveTopBlur = isProgressiveBlurRequested,
                    useProgressiveTopFade = isProgressiveFadeActive,
                )
                // 渐隐复用连续顶栏的实际绘制边界，不再单独测量一层遮罩。
                .then(if (fadeBrush != null) Modifier.background(fadeBrush) else Modifier),
        )
    }
    val nativeTopProtectionAlpha = resolveHomeNativeTopProtectionAlpha(
        liquidGlassActive = isGlassEnabled || topChromeLiquidGlassEnabled,
        blurActive = isHeaderBlurEnabled || isProgressiveBlurActive,
        progressiveChromeActive = isProgressiveBlurActive || isProgressiveFadeActive,
        contentRevealFraction = if (isProgressiveBlurActive || isProgressiveFadeActive) {
            maxOf(
                searchRevealFraction,
                if (expandedTabHeight > 0.dp) {
                    (currentTabHeight / expandedTabHeight).coerceIn(0f, 1f)
                } else 0f,
            )
        } else 1f,
    )
    // 非玻璃渐进顶栏按控件位置保护分类文字，尾部渐隐；普通磨砂与无特效仍用原来的实色遮罩。
    if (nativeTopProtectionAlpha > 0f) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (nativeProgressiveProtection) {
                        Modifier.height(protectionHeight)
                    } else {
                        Modifier.homeHeaderDeferredHeight(pinnedChromeContentHeightProvider)
                    }
                )
                .then(
                    if (nativeProgressiveProtection) {
                        Modifier.homeTopReadabilityProtection(
                            color = MaterialTheme.colorScheme.background,
                            contentBottom = protectionContentBottom,
                            tabTop = protectionTabTop,
                            tabBottom = protectionTabBottom,
                            baseAlpha = nativeTopProtectionAlpha,
                            tabVisibility = tabProtectionVisibility,
                        )
                    } else {
                        Modifier.background(MaterialTheme.colorScheme.background.copy(alpha = nativeTopProtectionAlpha))
                    }
                )
        )
    }
}

@Composable
private fun HomeHeaderTopTabsSlot(
    maxDockWidth: Dp,
    interactionBudget: HomeInteractionMotionBudget,
    tabShadowElevationState: State<Dp>,
    uiSkinDecoration: HomeUiSkinDecoration?,
    topChromeLiquidGlassEnabled: Boolean,
    expandedTabHeight: Dp,
    currentTabHeightState: State<Dp>,
    tabAlphaState: State<Float>,
    tabContentAlphaState: State<Float>,
    usePlainIllustratedTopTabs: Boolean,
    useUnifiedTopPanel: Boolean,
    embedTopTabsInUnifiedPanel: Boolean,
    topChromePolicy: AppTopChromePolicy,
    tabHorizontalPaddingState: State<Dp>,
    tabVerticalPaddingState: State<Dp>,
    tabVerticalOffsetState: State<Dp>,
    topTabInnerOwnsFloatingDockShell: Boolean,
    isTabFloating: Boolean,
    tabShape: androidx.compose.ui.graphics.Shape,
    useTopTabBottomBarMatchedDock: Boolean,
    topTabDockChromeRenderMode: HomeTopChromeRenderMode,
    effectiveTabChromeRenderMode: HomeTopChromeRenderMode,
    hasIllustratedHeader: Boolean,
    effectiveTabSurfaceColor: Color,
    topTabDockHazeState: HazeState?,
    hazeState: HazeState?,
    miuixBackdrop: top.yukonga.miuix.kmp.blur.Backdrop?,
    liquidStyle: LiquidGlassStyle,
    liquidGlassTuning: LiquidGlassTuning,
    bottomBarLiquidGlassPreset: BottomBarLiquidGlassPreset,
    motionTier: MotionTier,
    tabChromeMotionPolicy: HomeTopChromeMotionPolicy,
    forceLowBlurBudget: Boolean,
    tabBorderAlpha: Float,
    isLightMode: Boolean,
    tabChromeRenderMode: HomeTopChromeRenderMode,
    topTabsVisible: Boolean,
    isTopTabsManualCollapseEnabled: Boolean,
    isHeaderCollapseEnabled: Boolean,
    isTopTabsAutoCollapseEnabled: Boolean,
    topTabsCollapsed: Boolean,
    returnTabRevealFraction: Float?,
    onTopTabsCollapsedChange: (Boolean) -> Unit,
    drawTopTabDockChrome: Boolean,
    topTabLiquidGlassEnabled: Boolean,
    wrapTopTabDockWidth: Boolean,
    topCategories: List<String>,
    topCategoryKeys: List<String>,
    topTabLabelMode: Int,
    tabRowSavedState: androidx.compose.runtime.saveable.SaveableStateHolder,
    categoryIndex: Int,
    onCategorySelected: (Int) -> Unit,
    onCategoryReselected: (() -> Unit)?,
    onPartitionClick: () -> Unit,
    pagerState: androidx.compose.foundation.pager.PagerState?,
    homeSettings: com.android.purebilibili.core.store.HomeSettings?,
    resolvedSkinHeaderForeground: Color?,
    integratedCollapsedTopBar: Boolean,
    isTransitionRunning: Boolean,
    isTopTabViewportSyncEnabled: Boolean,
    useLegacyHomeTopTabs: Boolean,
    topActionsBesideTabs: Boolean,
    user: UserState,
    avatarAnchor: Modifier,
    avatarMotion: Modifier,
    openAvatar: () -> Unit,
    useNativeTopAction: Boolean,
    openTopRightAction: () -> Unit,
    topRightActionContentDescription: String,
    topRightActionSize: Dp,
    topActionElasticState: com.android.purebilibili.core.ui.components.AppElasticPressState,
    topActionGlassActive: Boolean,
    endActionLandingMotion: Modifier,
    endActionLinkedMotion: Modifier,
    topRightActionSourceModifier: Modifier,
    topRightUnreadBadge: String?,
    topRightUnreadBadgeLayout: HomeTopRightUnreadBadgeLayout,
    endActionBadgeMotion: Modifier,
    topActionSurfaceModifier: Modifier,
    topRightActionIcon: androidx.compose.ui.graphics.vector.ImageVector,
    topForegroundColor: Color,
    tabsBackdropModifier: Modifier = Modifier,
    sideActionElevationScope: AppElasticElevationScope? = null,
) {
    val effectiveTabShadowElevation = if (interactionBudget == HomeInteractionMotionBudget.REDUCED) {
        AppSpacingTokens.None
    } else tabShadowElevationState.value
    val renderTabs: @Composable () -> Unit = {
        AppElasticElevationHost(modifier = Modifier.fillMaxWidth().then(tabsBackdropModifier)) {
            if (!topActionsBesideTabs && uiSkinDecoration?.topAtmosphereImagePath.isNullOrBlank()) {
                uiSkinDecoration?.topTabBackgroundImagePath?.let { tabBackground ->
                    PageAwareAsyncImage(
                        model = File(tabBackground),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        alignment = Alignment.BottomCenter,
                        alpha = if (topChromeLiquidGlassEnabled) 0.42f else 1.0f,
                        modifier = Modifier.matchParentSize().clearAndSetSemantics {},
                    )
                }
            }
            HomeTopTabChrome(
                tabHeightState = currentTabHeightState,
                tabAlphaState = tabAlphaState,
                tabContentAlphaState = tabContentAlphaState,
                // The illustrated tab background is a sibling behind this chrome.
                containerZIndex = if (usePlainIllustratedTopTabs || useUnifiedTopPanel) 0f else -1f,
                // 分栏 dock 最大宽度 = 顶部三控件合计宽度，保证左右对齐。
                maxDockWidth = maxDockWidth,
                tabHorizontalPadding = if (embedTopTabsInUnifiedPanel) {
                    resolveNonNegativeHomeTopPadding(resolveHomeTopEmbeddedTabHorizontalPadding(topChromePolicy))
                } else {
                    resolveNonNegativeHomeTopPadding(tabHorizontalPaddingState.value)
                },
                tabVerticalPadding = if (embedTopTabsInUnifiedPanel || topTabInnerOwnsFloatingDockShell) {
                    AppSpacingTokens.None
                } else {
                    resolveNonNegativeHomeTopPadding(tabVerticalPaddingState.value)
                },
                tabVerticalOffset = if (embedTopTabsInUnifiedPanel) AppSpacingTokens.None else tabVerticalOffsetState.value,
                isTabFloating = if (usePlainIllustratedTopTabs || embedTopTabsInUnifiedPanel) false else isTabFloating,
                effectiveTabShadowElevation = if (embedTopTabsInUnifiedPanel) AppSpacingTokens.None else effectiveTabShadowElevation,
                tabShape = if (useUnifiedTopPanel) {
                    resolveSharedBottomBarCapsuleShape()
                } else {
                    tabShape
                },
                tabChromeRenderMode = if (usePlainIllustratedTopTabs) {
                    HomeTopChromeRenderMode.PLAIN
                } else if (useTopTabBottomBarMatchedDock) {
                    topTabDockChromeRenderMode
                } else {
                    effectiveTabChromeRenderMode
                },
                tabSurfaceColor = if (usePlainIllustratedTopTabs) {
                    Color.Transparent
                } else if (hasIllustratedHeader && topChromeLiquidGlassEnabled && uiSkinDecoration != null) {
                    (uiSkinDecoration.liquidGlassSurfaceTint ?: uiSkinDecoration.topAtmosphereTint)
                        .copy(alpha = uiSkinDecoration.liquidGlassTintOpacity.coerceIn(0.08f, 0.30f))
                } else {
                    effectiveTabSurfaceColor
                },
                hazeState = topTabDockHazeState,
                miuixBackdrop = miuixBackdrop,
                liquidStyle = liquidStyle,
                liquidGlassTuning = liquidGlassTuning,
                liquidGlassPreset = bottomBarLiquidGlassPreset,
                motionTier = motionTier,
                isScrolling = tabChromeMotionPolicy.isScrolling,
                isTransitionRunning = tabChromeMotionPolicy.isTransitionRunning,
                forceLowBlurBudget = forceLowBlurBudget,
                preferFlatGlass = !embedTopTabsInUnifiedPanel,
                tabBorderAlpha = if (embedTopTabsInUnifiedPanel) {
                    0f
                } else {
                    tabBorderAlpha
                },
                tabHighlightColor = Color.Transparent,
                tabContentUnderlayColor = if (usePlainIllustratedTopTabs || embedTopTabsInUnifiedPanel) {
                    Color.Transparent
                } else {
                    resolveHomeTopInnerUnderlayColor(
                        isLightMode = isLightMode,
                        renderMode = tabChromeRenderMode,
                        softenWideChrome = true
                    )
                },
                gestureEnabled = topTabsVisible &&
                    isTopTabsManualCollapseEnabled &&
                    !isHeaderCollapseEnabled &&
                    !isTopTabsAutoCollapseEnabled,
                isTabsCollapsed = topTabsCollapsed && returnTabRevealFraction == null,
                onTabsCollapsedChange = onTopTabsCollapsedChange,
                drawChromeSurface = !usePlainIllustratedTopTabs && shouldHomeTopTabChromeDrawOuterShell(
                    drawOuterChrome = drawTopTabDockChrome,
                    innerOwnsFloatingDock = topTabInnerOwnsFloatingDockShell,
                ),
                useBottomBarMatchedSurface = !usePlainIllustratedTopTabs && useTopTabBottomBarMatchedDock,
                drawMatchedShellLens = topTabLiquidGlassEnabled,
                matchedShellLensIntensity = resolveFloatingDockGeometryScale(
                    expandedTabHeight.value
                ),
                // Floating / matched dock: length follows icon+text × tab count (no full-bleed empty glass).
                wrapDockWidth = !usePlainIllustratedTopTabs && wrapTopTabDockWidth,
                dockCategoryCount = topCategories.size,
                dockLabelMode = topTabLabelMode,
            ) {
                // 重新展开时由频道栏恢复保存的滚动位置。
                tabRowSavedState.SaveableStateProvider("home_top_tabs") {
                    CategoryTabRow(
                        categories = topCategories,
                        categoryKeys = topCategoryKeys,
                        selectedIndex = categoryIndex,
                        onCategorySelected = { index ->
                            if (topTabsVisible) onCategorySelected(index)
                        },
                        onCategoryReselected = onCategoryReselected,
                        onPartitionClick = {
                            if (topTabsVisible) onPartitionClick()
                        },
                        pagerState = pagerState,
                        labelMode = if (usePlainIllustratedTopTabs) 2 else topTabLabelMode,
                        isLiquidGlassEnabled = resolveHomeTopTabIndicatorLiquidGlassEnabled(
                            homeSettings = homeSettings,
                        ),
                        liquidGlassStyle = liquidStyle,
                        liquidGlassTuning = liquidGlassTuning,
                        liquidGlassPreset = bottomBarLiquidGlassPreset,
                        hazeState = hazeState,
                        miuixBackdrop = miuixBackdrop,
                        skinPlainStyle = usePlainIllustratedTopTabs,
                        skinPlainContentColor = resolvedSkinHeaderForeground?.takeIf { usePlainIllustratedTopTabs },
                        isFloatingStyle = !usePlainIllustratedTopTabs && isTabFloating,
                        edgeToEdge = integratedCollapsedTopBar,
                        hasOuterChromeSurface = !usePlainIllustratedTopTabs && drawTopTabDockChrome,
                        // Same wrap decision as HomeTopTabChrome so shell length matches tab content.
                        wrapDockWidth = !usePlainIllustratedTopTabs && wrapTopTabDockWidth,
                        interactionBudget = interactionBudget,
                        motionTier = motionTier,
                        isTransitionRunning = isTransitionRunning,
                        forceLowBlurBudget = forceLowBlurBudget,
                        isViewportSyncEnabled = isTopTabViewportSyncEnabled,
                        maxDockWidthDp = maxDockWidth.value,
                        forceMaterialUnderline = useLegacyHomeTopTabs &&
                            LocalAppUiStyle.current == AppUiStyle.MATERIAL3
                    )
                }
            }
        }
    }

    if (topActionsBesideTabs) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .homeHeaderDeferredHeight { currentTabHeightState.value }
                .graphicsLayer {
                    val expandedPx = expandedTabHeight.toPx()
                    val currentPx = currentTabHeightState.value.toPx()
                    val progress = if (expandedPx > 0f) (currentPx / expandedPx).coerceIn(0f, 1f) else 0f
                    alpha = progress
                    clip = progress < 0.999f
                }
                .padding(horizontal = AppSpacingTokens.Small),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HomeTopAvatarButton(
                touchSize = 48.dp,
                visualSize = resolveHomeTopAvatarInnerSize(),
                anchor = avatarAnchor,
                returnMotion = avatarMotion,
                onClick = openAvatar,
                elevationScope = sideActionElevationScope,
            ) {
                Box(
                    modifier = Modifier.size(resolveHomeTopAvatarInnerSize())
                        .clip(CircleShape),
                ) {
                    HomeTopAvatarContent(
                        user = user,
                        shape = CircleShape,
                        fallbackBackgroundColor = MaterialTheme.colorScheme.surfaceVariant,
                    )
                }
            }
            Box(modifier = Modifier.weight(1f)) {
                renderTabs()
            }
            HomeTopRightActionButton(
                nativeMiuix = useNativeTopAction,
                onClick = openTopRightAction,
                contentDescription = topRightActionContentDescription,
                visualSize = topRightActionSize,
                elasticState = topActionElasticState,
                transformInBackdrop = topActionGlassActive,
                modifier = Modifier.size(48.dp).then(endActionLandingMotion),
                returnMotion = endActionLinkedMotion,
                anchor = topRightActionSourceModifier,
                elevationScope = sideActionElevationScope,
                overlay = {
                    if (topRightUnreadBadge != null) {
                        HomeTopUnreadBadge(
                            text = topRightUnreadBadge,
                            layout = topRightUnreadBadgeLayout,
                            borderColor = AppSurfaceTokens.cardContainer(),
                            modifier = Modifier.align(Alignment.TopEnd)
                                .then(endActionBadgeMotion),
                        )
                    }
                },
            ) {
                Box(
                    modifier = Modifier
                        .size(topRightActionSize)
                        .then(topActionSurfaceModifier),
                    contentAlignment = Alignment.Center,
                ) {
                    AppIcon(
                        imageVector = topRightActionIcon,
                        contentDescription = null,
                        tint = resolvedSkinHeaderForeground?.takeIf { usePlainIllustratedTopTabs }
                            ?: topForegroundColor,
                        modifier = Modifier.size(resolveHomeTopSettingsIconSize(topChromePolicy)),
                    )
                }
            }
        }
    } else {
        renderTabs()
    }
}

@Composable
private fun HomeHeaderSkinBackdrop(
    topTrimImagePath: String,
    topChromeLiquidGlassEnabled: Boolean,
    isProgressiveBlurEligible: Boolean,
    isProgressiveFadeActive: Boolean,
    pinnedChromeContentHeightProvider: () -> Dp,
    fallbackTint: Color,
) {
    val featherSkinHeaderBottom = topChromeLiquidGlassEnabled ||
        isProgressiveBlurEligible ||
        isProgressiveFadeActive
    val skinHeaderFeatherTail = if (featherSkinHeaderBottom) 24.dp else 0.dp
    PageAwareAsyncImage(
        model = File(topTrimImagePath),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        alignment = Alignment.TopCenter,
        alpha = if (topChromeLiquidGlassEnabled) 0.86f else if (featherSkinHeaderBottom) 0.92f else 1.0f,
        modifier = Modifier
            .fillMaxWidth()
            .homeHeaderDeferredHeight { pinnedChromeContentHeightProvider() + skinHeaderFeatherTail }
            .then(
                if (featherSkinHeaderBottom) {
                    Modifier
                        .graphicsLayer {
                            compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen
                        }
                        .drawWithContent {
                            drawContent()
                            drawRect(
                                brush = SkinHeaderBottomFeatherBrush,
                                blendMode = androidx.compose.ui.graphics.BlendMode.DstIn,
                            )
                        }
                } else {
                    Modifier
                }
            )
            .clearAndSetSemantics {}
    )
    if (!featherSkinHeaderBottom) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .homeHeaderDeferredHeight(pinnedChromeContentHeightProvider)
                .background(
                    Brush.verticalGradient(
                        0.00f to Color.Transparent,
                        0.76f to Color.Transparent,
                        1.00f to fallbackTint.copy(alpha = 0.28f),
                    )
                )
                .clearAndSetSemantics {}
        )
    }
}

@Composable
private fun HomeHeaderSearchControlRow(
    searchBarHeightPx: Float,
    searchBarHeightDp: Dp,
    revealFractionProvider: () -> Float,
    searchRowFullyRevealed: Boolean,
    searchContentTranslationProvider: () -> Float,
    embedTopTabsInUnifiedPanel: Boolean,
    topChromePolicy: AppTopChromePolicy,
    topChromeLiquidGlassEnabled: Boolean,
    user: UserState,
    avatarAnchor: Modifier,
    avatarMotion: Modifier,
    openAvatar: () -> Unit,
    edgeButtonShape: androidx.compose.ui.graphics.Shape,
    useBottomBarMatchedTopControls: Boolean,
    useUnifiedTopPanel: Boolean,
    useUnifiedLiquidChrome: Boolean,
    topChromeRenderMode: HomeTopChromeRenderMode,
    localTopChromeRenderMode: HomeTopChromeRenderMode,
    headerChromeColors: HomeGlassResolvedColors,
    hazeState: HazeState?,
    miuixBackdrop: top.yukonga.miuix.kmp.blur.Backdrop?,
    elevationScope: AppElasticElevationScope? = null,
    liquidStyle: LiquidGlassStyle,
    liquidGlassTuning: LiquidGlassTuning,
    bottomBarLiquidGlassPreset: BottomBarLiquidGlassPreset,
    motionTier: MotionTier,
    topChromeMotionPolicy: HomeTopChromeMotionPolicy,
    forceLowBlurBudget: Boolean,
    topForegroundColor: Color,
    bottomBarSearchEnabled: Boolean,
    nativeMiuixSearch: Boolean,
    searchLandingMotion: Modifier,
    searchAnchor: Modifier,
    skinSearchImagePath: String?,
    searchLiquidGlassEnabled: Boolean,
    searchChromeMaterialMode: TopTabMaterialMode,
    useTopControlBlur: Boolean,
    openSearch: () -> Unit,
    searchIcon: androidx.compose.ui.graphics.vector.ImageVector,
    searchIconOpticalScale: Float,
    isLightMode: Boolean,
    topRightActionSize: Dp,
    topRightUnreadBadgeLayout: HomeTopRightUnreadBadgeLayout,
    topRightUnreadBadge: String?,
    endActionLandingMotion: Modifier,
    useNativeTopAction: Boolean,
    openTopRightAction: () -> Unit,
    topRightActionContentDescription: String,
    topActionElasticState: com.android.purebilibili.core.ui.components.AppElasticPressState,
    topActionGlassActive: Boolean,
    topRightActionSourceModifier: Modifier,
    endActionLinkedMotion: Modifier,
    topActionSurfaceModifier: Modifier,
    topRightActionIcon: androidx.compose.ui.graphics.vector.ImageVector,
    resolvedSkinHeaderForeground: Color?,
    topActionIconAlpha: Float,
    endActionBadgeMotion: Modifier,
) {
    val appThemeConfig = com.android.purebilibili.core.ui.LocalAppThemeConfig.current
    AppElasticElevationHost(
        modifier = Modifier
            .fillMaxWidth()
            .homeHeaderScrollWindowHeight(
                fullHeightPx = searchBarHeightPx,
                revealFractionProvider = revealFractionProvider,
            )
            .then(
                // Only crop while collapsing the search row. At full height,
                // avatar/action deformation must be allowed outside its layout bounds.
                if (!searchRowFullyRevealed) {
                    Modifier.clip(androidx.compose.ui.graphics.RectangleShape)
                } else Modifier
            ),
        scope = elevationScope,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentHeight(align = Alignment.Top, unbounded = true)
                .height(searchBarHeightDp)
                .graphicsLayer {
                    translationY = searchContentTranslationProvider()
                }
                .padding(
                    horizontal = if (embedTopTabsInUnifiedPanel) {
                        AppSpacingTokens.None
                    } else {
                        resolveHomeTopSearchRowHorizontalPadding(topChromePolicy)
                    }
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HomeTopAvatarButton(
                touchSize = resolveHomeTopAvatarOuterSize(),
                visualSize = resolveHomeTopAvatarInnerSize(),
                anchor = avatarAnchor,
                returnMotion = avatarMotion,
                onClick = openAvatar,
            ) {
                Box(
                    modifier = Modifier
                        .size(resolveHomeTopAvatarInnerSize())
                        .then(
                            if (useBottomBarMatchedTopControls) {
                                Modifier
                            } else {
                                Modifier.clip(edgeButtonShape)
                            }
                        )
                        .then(
                            if (useBottomBarMatchedTopControls) {
                                Modifier.homeTopBottomBarMatchedSurface(
                                    renderMode = topChromeRenderMode,
                                    shape = edgeButtonShape,
                                    hazeState = hazeState,
                                    miuixBackdrop = miuixBackdrop,
                                    liquidGlassStyle = liquidStyle,
                                    liquidGlassTuning = liquidGlassTuning,
                                    liquidGlassPreset = bottomBarLiquidGlassPreset,
                                    motionTier = motionTier,
                                    isTransitionRunning = topChromeMotionPolicy.isTransitionRunning,
                                    forceLowBlurBudget = forceLowBlurBudget,
                                    drawShellLens = true,
                                    shellLensIntensity = resolveFloatingDockGeometryScale(
                                        resolveHomeTopAvatarInnerSize().value
                                    ),
                                    isScrolling = topChromeMotionPolicy.isScrolling
                                )
                            } else if (useUnifiedTopPanel) {
                                if (useUnifiedLiquidChrome) {
                                    Modifier
                                        .homeTopChromeSurface(
                                            renderMode = localTopChromeRenderMode,
                                            shape = edgeButtonShape,
                                            surfaceColor = headerChromeColors.containerColor,
                                            hazeState = hazeState,
                                            miuixBackdrop = miuixBackdrop,
                                            liquidStyle = liquidStyle,
                                            liquidGlassTuning = liquidGlassTuning,
                                            liquidGlassPreset = bottomBarLiquidGlassPreset,
                                            motionTier = motionTier,
                                            isScrolling = topChromeMotionPolicy.isScrolling,
                                            isTransitionRunning = topChromeMotionPolicy.isTransitionRunning,
                                            forceLowBlurBudget = forceLowBlurBudget
                                        )
                                } else {
                                    Modifier.border(
                                        width = AppSpacingTokens.Micro * 0.4f,
                                        color = headerChromeColors.borderColor.copy(alpha = 0.7f),
                                        shape = edgeButtonShape
                                    )
                                }
                            } else {
                                Modifier
                                    .homeTopChromeSurface(
                                        renderMode = localTopChromeRenderMode,
                                        shape = edgeButtonShape,
                                        surfaceColor = headerChromeColors.containerColor,
                                        hazeState = hazeState,
                                        miuixBackdrop = miuixBackdrop,
                                        liquidStyle = liquidStyle,
                                        liquidGlassTuning = liquidGlassTuning,
                                        liquidGlassPreset = bottomBarLiquidGlassPreset,
                                        motionTier = motionTier,
                                        isScrolling = topChromeMotionPolicy.isScrolling,
                                        isTransitionRunning = topChromeMotionPolicy.isTransitionRunning,
                                        forceLowBlurBudget = forceLowBlurBudget
                                    )
                                    .border(AppSpacingTokens.Micro / 2, headerChromeColors.borderColor, edgeButtonShape)
                            }
                        )
                ) {
                    HomeTopAvatarContent(
                        user = user,
                        shape = edgeButtonShape,
                        fallbackBackgroundColor = if (useUnifiedTopPanel) {
                            if (useUnifiedLiquidChrome) {
                                Color.Transparent
                            } else {
                                topForegroundColor.copy(alpha = 0.10f)
                            }
                        } else {
                            headerChromeColors.containerColor
                        },
                    )
                }
            }

            Spacer(modifier = Modifier.width(resolveHomeTopEdgeControlGap(topChromePolicy, topChromeLiquidGlassEnabled)))

            // Search placement only hides the middle pill. With tabs hidden,
            // this row still owns the avatar and settings in both materials.
            if (bottomBarSearchEnabled) {
                Spacer(modifier = Modifier.weight(1f))
            } else {
                AppElasticElevationHost(
                    modifier = Modifier
                        .weight(1f)
                        .widthIn(max = AppSpacingTokens.TripleExtraLarge * 13 + AppSpacingTokens.Large)
                        // 原生搜索入口使用自身高度；玻璃与 MD3 继续使用紧凑边缘控件尺寸。
                        .height(if (nativeMiuixSearch) top.yukonga.miuix.kmp.basic.SearchBarDefaults.InputFieldMinHeight
                            else resolveHomeTopEdgeControlHeight())
                        .then(searchLandingMotion)
                        .then(searchAnchor),
                ) {
                    val searchContainerShape = resolveHomeTopSearchContainerShape(topChromePolicy).withGlassCorners(searchLiquidGlassEnabled)
                    if (!skinSearchImagePath.isNullOrBlank()) {
                        PageAwareAsyncImage(
                            model = File(skinSearchImagePath),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            alpha = if (searchLiquidGlassEnabled) 0.42f else 0.90f,
                            modifier = Modifier
                                .matchParentSize()
                                .clip(searchContainerShape)
                                .clearAndSetSemantics {},
                        )
                    }
                    BottomBarMatchedReusableLiquidDock(
                        shape = searchContainerShape,
                        modifier = Modifier.matchParentSize()
                            .then(
                                if (useTopControlBlur && !useBottomBarMatchedTopControls) {
                                    Modifier.homeTopChromeSurface(
                                        renderMode = HomeTopChromeRenderMode.BLUR,
                                        shape = resolveHomeTopSearchContainerShape(topChromePolicy),
                                        surfaceColor = resolveHomeTopUnifiedSearchContainerColor(
                                            isLightMode = isLightMode,
                                            renderMode = HomeTopChromeRenderMode.BLUR,
                                        ),
                                        hazeState = hazeState,
                                        miuixBackdrop = miuixBackdrop,
                                        liquidStyle = liquidStyle,
                                        liquidGlassTuning = liquidGlassTuning,
                                        liquidGlassPreset = bottomBarLiquidGlassPreset,
                                        motionTier = motionTier,
                                        isScrolling = topChromeMotionPolicy.isScrolling,
                                        isTransitionRunning = topChromeMotionPolicy.isTransitionRunning,
                                        forceLowBlurBudget = forceLowBlurBudget,
                                    )
                                } else {
                                    Modifier
                                }
                            ),
                        backdrop = miuixBackdrop,
                        reuseEnabled = true,
                        materialEnabled = searchLiquidGlassEnabled,
                        elasticFeedbackEnabled = true,
                        elasticFeedbackStrength = com.android.purebilibili.core.ui.components.APP_SEARCH_ELASTIC_FEEDBACK_STRENGTH,
                        liquidGlassEffectsEnabled =
                            searchChromeMaterialMode == TopTabMaterialMode.LIQUID_GLASS,
                        useNeutralLiquidContainer = true,
                        drawShellLens = true,
                        shellLensIntensity = resolveFloatingDockGeometryScale(
                            resolveHomeTopEdgeControlHeight().value
                        ),
                        isScrollInProgressProvider = { topChromeMotionPolicy.isScrolling },
                        // 此入口只有文字和图标，不消费外壳背景；原生回退不受影响。
                        captureShellForContent = false,
                    ) { liquidChromeActive ->
                        if (liquidChromeActive) {
                            val searchPillInteractionSource = remember { MutableInteractionSource() }
                            val searchPillPressed by searchPillInteractionSource.collectIsPressedAsState()
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .appActionClickable(
                                        interactionSource = searchPillInteractionSource,
                                        role = Role.Button,
                                        onClick = openSearch,
                                    )
                                    .padding(horizontal = resolveHomeTopSearchContentHorizontalPadding(topChromePolicy)),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                HomeTopSearchPillContent(
                                    searchIcon = searchIcon,
                                    contentColor = topForegroundColor,
                                    modifier = Modifier.fillMaxWidth(),
                                    pressed = searchPillPressed,
                                    searchIconOpticalScale = searchIconOpticalScale,
                                )
                            }
                        } else {
                            CompositionLocalProvider(
                                // 搜索场景独立于全局及顶栏材质；入口按自己的场景选择原生样式。
                                com.android.purebilibili.core.ui.LocalAppThemeConfig provides
                                    appThemeConfig.copy(liquidGlassEnabled = searchLiquidGlassEnabled),
                            ) {
                                AppSearchEntry(
                                    onClick = openSearch,
                                    // 首页只显示图标，其他搜索入口保留默认提示。
                                    showPlaceholder = false,
                                    centeredContent = false,
                                    containerColor = if (useTopControlBlur) {
                                        Color.Transparent
                                    } else {
                                        Color.Unspecified
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.width(resolveHomeTopEdgeControlGap(topChromePolicy, topChromeLiquidGlassEnabled)))

            AppElasticElevationHost(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(
                        resolveHomeTopRightActionSlotWidth(
                            buttonSize = topRightActionSize,
                            badgeLayout = topRightUnreadBadgeLayout,
                            hasUnreadBadge = topRightUnreadBadge != null
                        )
                    )
                    .then(endActionLandingMotion)
            ) {
                HomeTopRightActionButton(
                    nativeMiuix = useNativeTopAction,
                    onClick = openTopRightAction,
                    contentDescription = topRightActionContentDescription,
                    visualSize = topRightActionSize,
                    elasticState = topActionElasticState,
                    transformInBackdrop = topActionGlassActive,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .size(topRightActionSize)
                        .then(topRightActionSourceModifier),
                    returnMotion = endActionLinkedMotion,
                    surfaceModifier = topActionSurfaceModifier,
                ) {
                    // Keep the glyph inside the moving shell. Sampling an unmoving
                    // exported glyph layer shifts/crops it as the consumer stretches.
                    AppIcon(
                        topRightActionIcon,
                        contentDescription = null,
                        tint = if (!topChromeLiquidGlassEnabled && resolvedSkinHeaderForeground != null) {
                            resolvedSkinHeaderForeground
                        } else if (isLightMode) {
                            topForegroundColor
                        } else {
                            topForegroundColor.copy(alpha = topActionIconAlpha)
                        },
                        modifier = Modifier.size(
                            resolveHomeTopSettingsIconSize(topChromePolicy)
                        ),
                    )
                }
                if (topRightUnreadBadge != null) {
                    HomeTopUnreadBadge(
                        text = topRightUnreadBadge,
                        layout = topRightUnreadBadgeLayout,
                        borderColor = AppSurfaceTokens.cardContainer(),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .then(endActionBadgeMotion)
                            .offset(
                                x = topRightUnreadBadgeLayout.offsetX,
                                y = topRightUnreadBadgeLayout.offsetY
                            )
                    )
                }
            }
        }
    }
}

/**
 * 布局阶段读取收缩进度的高度窗口：子内容按无界高度测量（与内层
 * wrapContentHeight(unbounded) 语义一致），节点报告随进度收缩的高度。
 * 进度逐帧变化只触发本节点重排，不再触发重组与子树 diff。
 */
private fun Modifier.homeHeaderScrollWindowHeight(
    fullHeightPx: Float,
    revealFractionProvider: () -> Float,
): Modifier = layout { measurable, constraints ->
    val fraction = revealFractionProvider().coerceIn(0f, 1f)
    val reportedHeight = (fullHeightPx * fraction).roundToInt()
        .coerceIn(constraints.minHeight, constraints.maxHeight)
    val placeable = measurable.measure(
        constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity)
    )
    layout(placeable.width, reportedHeight) {
        placeable.place(0, 0)
    }
}

/**
 * 布局阶段读取实时高度的高度带（顶栏保护层 / 皮肤头）。与 `.height()` 约束语义
 * 一致（固定高、受父约束钳制），但高度逐帧变化只重排不重组。
 */
internal fun Modifier.homeHeaderDeferredHeight(
    heightProvider: () -> Dp,
): Modifier = layout { measurable, constraints ->
    val target = heightProvider().roundToPx().coerceIn(constraints.minHeight, constraints.maxHeight)
    val placeable = measurable.measure(
        constraints.copy(minHeight = target, maxHeight = target)
    )
    layout(placeable.width, target) {
        placeable.place(0, 0)
    }
}
