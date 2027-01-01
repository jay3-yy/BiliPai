@file:OptIn(androidx.compose.animation.ExperimentalAnimationApi::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.android.purebilibili.feature.settings

import com.android.purebilibili.core.ui.localizedDescription
import com.android.purebilibili.core.ui.localizedLabel
import com.android.purebilibili.app.StatusBarScrollableContent

import com.android.purebilibili.core.theme.SeedPaletteStyle
import com.android.purebilibili.core.theme.SeedPresetColors
import com.android.purebilibili.core.theme.SeedPresetColorNames
import com.android.purebilibili.core.theme.rememberSeedStyleSwatches

import com.android.purebilibili.feature.settings.screen.DarkThemeSchedulePreference

import com.android.purebilibili.core.ui.AppContentColors

import com.android.purebilibili.core.ui.components.AppColorPicker
import coil3.request.crossfade
import com.android.purebilibili.core.ui.AppIconStyle
import com.android.purebilibili.core.ui.AppListItemStyle
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppSliderDialogPreference
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.store.MAX_HOME_REFRESH_COUNT
import com.android.purebilibili.core.store.MIN_HOME_REFRESH_COUNT
import kotlin.math.roundToInt

import com.android.purebilibili.core.ui.components.AppSegmentOption

import android.os.Build
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.android.purebilibili.feature.settings.ui.LocalSettingsTopContentPadding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import com.android.purebilibili.core.ui.components.appVerticalScroll as verticalScroll
import androidx.compose.foundation.layout.*
import com.android.purebilibili.core.ui.components.AppLazyColumn as LazyColumn
import com.android.purebilibili.core.ui.components.AppLazyRow as LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.animation.*
import com.android.purebilibili.core.theme.AppUiStyle
import com.android.purebilibili.core.ui.AdaptivePlainTooltipBox
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.ContainerLevel
import androidx.compose.animation.core.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.android.purebilibili.R
import com.android.purebilibili.core.store.BackToTopSettingsStore
import com.android.purebilibili.core.store.DEFAULT_BACK_TO_TOP_BUTTON_ENABLED
import com.android.purebilibili.core.store.HomeDurationStyle
import com.android.purebilibili.core.store.HomeFeedCardWidthPreset
import com.android.purebilibili.core.store.HomeFeedCardStyle
import com.android.purebilibili.core.store.SingleColumnCardStyle
import com.android.purebilibili.core.store.HomeWallpaperEffectMode
import com.android.purebilibili.core.store.CommonListHeaderCollapseMode
import com.android.purebilibili.core.store.HomeWallpaperEffectScope
import com.android.purebilibili.core.store.HomeCardBackgroundMode
import com.android.purebilibili.feature.settings.homeCardBackgroundModeLabel
import com.android.purebilibili.feature.profile.ALPINE_PAGE_WALLPAPER_URI
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.store.SettingsIconGlyphs
import com.android.purebilibili.core.store.ThemeModeRoleOverrides
import com.android.purebilibili.core.store.ThemeRoleOverrides
import com.android.purebilibili.core.theme.deleteStoredAppFont
import com.android.purebilibili.core.theme.AppFontWeightPreset
import com.android.purebilibili.core.theme.AppLineHeightPreset
import com.android.purebilibili.core.theme.AppReadingFontSizePreset
import com.android.purebilibili.core.theme.importAppFontFromUri
import com.android.purebilibili.core.theme.resolveAppFontCoverageNotice
import com.android.purebilibili.core.theme.*
import com.android.purebilibili.core.ui.adaptive.resolveDeviceUiProfile
import com.android.purebilibili.core.ui.adaptive.resolveEffectiveMotionTier
import com.android.purebilibili.core.ui.blur.BlurIntensity
import com.android.purebilibili.core.ui.blur.resolveHomeChromeLiquidGlassEnabled
import com.android.purebilibili.core.ui.performance.SYSTEM_AUTO_DISPLAY_MODE_ID
import com.android.purebilibili.core.ui.performance.applyPreferredDisplayMode
import com.android.purebilibili.core.ui.performance.displayModePreferenceLabel
import com.android.purebilibili.core.ui.performance.normalizePreferredDisplayModeId
import com.android.purebilibili.core.ui.performance.supportedAppDisplayModes
import com.android.purebilibili.core.ui.getWindowNavigationBarColor
import com.android.purebilibili.core.ui.rememberAppSparklesIcon
import com.android.purebilibili.core.ui.setWindowNavigationBarColor
import com.android.purebilibili.feature.settings.ui.SettingsPageScaffold
import com.android.purebilibili.core.util.HapticType
import com.android.purebilibili.core.util.LocalWindowSizeClass
import com.android.purebilibili.feature.home.effectiveGridColumnCountForWindow
import com.android.purebilibili.core.util.rememberHapticFeedback
import kotlinx.coroutines.launch
import com.android.purebilibili.core.ui.components.*
import com.android.purebilibili.core.ui.animation.EntranceGroup
import com.android.purebilibili.core.ui.animation.entrance
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.core.ui.AppStatusPillBus
import com.android.purebilibili.core.ui.AppDialogAction

/**
 *  外观设置二级页面
 * iOS 风格设计
 */
enum class AppearanceSettingsContentMode {
    APPEARANCE,
    HOME,
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalAnimationApi::class)
@Composable
fun AppearanceSettingsScreen(
    viewModel: SettingsViewModel = viewModel(),
    onBack: () -> Unit,
    onNavigateToIconSettings: () -> Unit = {},
    onNavigateToThemeSkins: () -> Unit = {},
    contentMode: AppearanceSettingsContentMode = AppearanceSettingsContentMode.APPEARANCE,
) {
    val context = LocalContext.current
    val state by viewModel.state.collectAsStateWithLifecycle()
    val homeConfiguration = rememberSettingsHomeConfiguration()
    val effectiveLiquidGlassEnabled = resolveHomeChromeLiquidGlassEnabled(
        userEnabled = homeConfiguration.otherGlassEnabled,
        sdkInt = Build.VERSION.SDK_INT,
    )
    val coroutineScope = rememberCoroutineScope()
    var pendingLanguageRestart by remember { mutableStateOf<AppLanguage?>(null) }
    val backLabel = stringResource(R.string.common_back)
    val screenTitle = when (contentMode) {
        AppearanceSettingsContentMode.APPEARANCE -> stringResource(SettingsRootCategory.APPEARANCE_THEME.titleResource())
        AppearanceSettingsContentMode.HOME -> context.getString(R.string.appearance_home_and_dynamic_title)
    }
    val restartDialogTitle = stringResource(R.string.app_language_restart_dialog_title)
    val restartDialogMessage = stringResource(R.string.app_language_restart_dialog_message)
    val restartDialogConfirm = stringResource(R.string.app_language_restart_dialog_confirm)

    val bottomContentPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    //  [修复] 设置导航栏透明，确保底部手势栏沉浸式效果
    androidx.compose.runtime.DisposableEffect(Unit) {
        val window = (context as? android.app.Activity)?.window
        val originalNavBarColor = window?.let(::getWindowNavigationBarColor)
            ?: android.graphics.Color.TRANSPARENT

        if (window != null) {
            setWindowNavigationBarColor(window, android.graphics.Color.TRANSPARENT)
        }

        onDispose {
            if (window != null) {
                setWindowNavigationBarColor(window, originalNavBarColor)
            }
        }
    }

    val navigation = rememberDetailNavigation(
        if (contentMode == AppearanceSettingsContentMode.HOME) SettingsSearchTarget.HOME_FEED else SettingsSearchTarget.APPEARANCE,
        onBack,
        if (contentMode == AppearanceSettingsContentMode.HOME) homeDetails else appearanceDetails,
    )
    SettingsPageScaffold(
        title = navigation.page?.let { stringResource(it.title) } ?: screenTitle,
        onBack = navigation.back,
        backContentDescription = backLabel,
        bottomContentPadding = bottomContentPadding,
        scrollHost = SettingsPageScrollHost.External,
        externalContentHandlesTopPadding = true,
        topBarBlurEnabled = state.headerBlurEnabled,
    ) {
        CompositionLocalProvider(LocalSettingsLiquidGlassEnabled provides effectiveLiquidGlassEnabled) {
            AppearanceSettingsContent(
                navigation = navigation,
                state = state,
                onNavigateToIconSettings = onNavigateToIconSettings,
                onNavigateToThemeSkins = onNavigateToThemeSkins,
                contentMode = contentMode,
                viewModel = viewModel,
                context = context,
                onAppLanguageChange = { language ->
                    if (shouldPromptAppRestartForLanguageChange(state.appLanguage, language)) {
                        pendingLanguageRestart = language
                    }
                },
            )
        }
    }

    pendingLanguageRestart?.let { pendingLanguage ->
        AppAlertDialog(
            onDismissRequest = { pendingLanguageRestart = null },
            title = { AppText(restartDialogTitle) },
            text = { AppText(restartDialogMessage) },
            confirmButton = {
                AppDialogAction(
                    onClick = {
                        pendingLanguageRestart = null
                        coroutineScope.launch {
                            persistAndApplyAppLanguageBeforeRestart(
                                appLanguage = pendingLanguage,
                                persist = { SettingsManager.setAppLanguage(context, it) },
                                restart = { restartApp(context) }
                            )
                        }
                    }
                ) {
                    AppText(restartDialogConfirm)
                }
            },
            dismissButton = {
                AppDialogAction(onClick = { pendingLanguageRestart = null }) {
                    AppText(stringResource(R.string.common_cancel))
                }
            }
        )
    }
}

@Composable
fun HomeSettingsScreen(
    viewModel: SettingsViewModel = viewModel(),
    onBack: () -> Unit,
) {
    AppearanceSettingsScreen(
        viewModel = viewModel,
        onBack = onBack,
        contentMode = AppearanceSettingsContentMode.HOME,
    )
}

@Composable
private fun AppearanceSettingsContent(
    navigation: DetailNavigation,
    modifier: Modifier = Modifier,
    state: SettingsUiState,
    onNavigateToIconSettings: () -> Unit,
    onNavigateToThemeSkins: () -> Unit,
    contentMode: AppearanceSettingsContentMode,
    viewModel: SettingsViewModel,
    context: android.content.Context,
    onAppLanguageChange: (AppLanguage) -> Unit,
) {
    val homeConfiguration = rememberSettingsHomeConfiguration()
    val themeConfiguration = rememberSettingsThemeConfiguration()
    val activity = context as? android.app.Activity
    val supportedDisplayModes = remember(activity) {
        activity?.supportedAppDisplayModes().orEmpty()
    }
    val storedScreenDisplayModeId by remember(context) { SettingsManager.getScreenDisplayModeId(context) }
        .collectAsStateWithLifecycle(initialValue = SYSTEM_AUTO_DISPLAY_MODE_ID)
    val selectedScreenDisplayModeId = remember(storedScreenDisplayModeId, supportedDisplayModes) {
        normalizePreferredDisplayModeId(
            preferredModeId = storedScreenDisplayModeId,
            supportedModes = supportedDisplayModes,
        )
    }
    val screenDisplayModeOptions = remember(supportedDisplayModes) {
        listOf(AppSegmentOption(SYSTEM_AUTO_DISPLAY_MODE_ID, context.getString(R.string.appearance_display_follow_system))) +
            supportedDisplayModes.map { mode ->
                AppSegmentOption(mode.modeId, displayModePreferenceLabel(mode))
            }
    }
    val selectedScreenDisplayModeLabel = screenDisplayModeOptions
        .firstOrNull { option -> option.value == selectedScreenDisplayModeId }
        ?.label
        ?: context.getString(R.string.appearance_display_follow_system)
    val singleChoicePresentation = themeConfiguration.singleChoicePresentation
    val pinchToChangeGridColumnsEnabled = homeConfiguration.pinchToChangeGridColumnsEnabled
    val themeSwitchTransitionOptions = ThemeSwitchTransitionStyle.entries.map { style ->
        AppSegmentOption(style, style.localizedLabel(), style.localizedDescription())
    }
    val themeSwitchTransitionController = LocalThemeSwitchTransitionController.current
    val appListItemStyleOptions = remember(context) {
        resolveAppListItemStyleOptions().map { option ->
            option.copy(label = context.getString(when (option.value) {
                AppListItemStyle.AUTO -> R.string.appearance_option_follow_preset
                AppListItemStyle.CUSTOM -> R.string.appearance_option_custom_list_items
                AppListItemStyle.NATIVE -> R.string.appearance_option_native_components
            }))
        }
    }
    val appIconStyleOptions = remember(context) {
        resolveAppIconStyleOptions().map { option ->
            option.copy(label = context.getString(when (option.value) {
                AppIconStyle.AUTO -> R.string.appearance_option_follow_preset
                AppIconStyle.SOFT_COLORFUL -> R.string.appearance_option_soft_colorful
                AppIconStyle.VIVID_COLORFUL -> R.string.appearance_option_vivid_colorful
                AppIconStyle.THEME_CONTAINER -> R.string.appearance_option_theme_container
                AppIconStyle.MD3_STANDARD -> R.string.appearance_option_monochrome_line
            }))
        }
    }
    val singleChoicePresentationOptions = remember(context) {
        listOf(
            AppSegmentOption(AppSingleChoicePresentation.WINDOW_POPUP, context.getString(R.string.appearance_display_choice_popup)),
            AppSegmentOption(AppSingleChoicePresentation.CENTERED_DIALOG, context.getString(R.string.appearance_display_choice_dialog)),
        )
    }
    val settingsIconGlyphOptions = remember(context) {
        SettingsIconGlyphs.entries.map { glyphs ->
            AppSegmentOption(
                value = glyphs,
                label = context.getString(glyphs.labelResId),
                description = context.getString(glyphs.descriptionResId),
            )
        }
    }
    val page = navigation.page
    val listState = navigation.list
    StatusBarScrollableContent(listState)
    // Animation Trigger
    val displayModeTint = rememberAdaptiveSemanticIconTint(AppContentColors.accent())

    val displayMetricsSnapshot = LocalDisplayMetricsSnapshot.current
    val windowSizeClass = LocalWindowSizeClass.current
    val isTablet = windowSizeClass.isTablet
    val sectionKeys = page?.keys ?: when (contentMode) {
        AppearanceSettingsContentMode.APPEARANCE -> listOf(
            "appearance_scene_recipes", "appearance_display_mode_title", "appearance_display_mode", "appearance_links",
        )
        AppearanceSettingsContentMode.HOME -> listOf("home_list_title", "home_mode")
    }
    SettingsSectionFocusEffect(
        listState = listState,
        target = if (contentMode == AppearanceSettingsContentMode.HOME) SettingsSearchTarget.HOME_FEED else SettingsSearchTarget.APPEARANCE,
        sectionKeys = sectionKeys,
    )
    val deviceUiProfile = remember(windowSizeClass.widthSizeClass) {
        resolveDeviceUiProfile(
            widthSizeClass = windowSizeClass.widthSizeClass
        )
    }
    val scope = rememberCoroutineScope()
    val themeModeTitle = stringResource(R.string.appearance_theme_mode_title)
    val themeModeSubtitle = stringResource(R.string.appearance_theme_mode_subtitle)
    val themeModeFollowSystemLabel = stringResource(R.string.theme_mode_follow_system)
    val themeModeLightLabel = stringResource(R.string.theme_mode_light)
    val themeModeDarkLabel = stringResource(R.string.theme_mode_dark)
    val themeModeFollowSystemShortLabel = stringResource(R.string.theme_mode_follow_system_short)
    val themeModeLightShortLabel = stringResource(R.string.theme_mode_light_short)
    val themeModeDarkShortLabel = stringResource(R.string.theme_mode_dark_short)
    val themeModeOptions = remember(
        themeModeFollowSystemShortLabel,
        themeModeLightShortLabel,
        themeModeDarkShortLabel
    ) {
        resolveThemeModeSegmentOptions(
            followSystemLabel = themeModeFollowSystemShortLabel,
            lightLabel = themeModeLightShortLabel,
            darkLabel = themeModeDarkShortLabel
        )
    }
    val selectedThemeModeLabel = remember(
        state.themeMode,
        themeModeFollowSystemLabel,
        themeModeLightLabel,
        themeModeDarkLabel
    ) {
        when (state.themeMode) {
            AppThemeMode.FOLLOW_SYSTEM -> themeModeFollowSystemLabel
            AppThemeMode.LIGHT -> themeModeLightLabel
            AppThemeMode.DARK -> themeModeDarkLabel
        }
    }
    val darkThemeStyleTitle = stringResource(R.string.appearance_dark_theme_style_title)
    val darkThemeStyleSubtitle = stringResource(R.string.appearance_dark_theme_style_subtitle)
    val darkThemeStyleDefaultLabel = stringResource(R.string.dark_theme_style_default)
    val darkThemeStyleAmoledLabel = stringResource(R.string.dark_theme_style_amoled)
    val darkThemeStyleDefaultShortLabel = stringResource(R.string.dark_theme_style_default_short)
    val darkThemeStyleAmoledShortLabel = stringResource(R.string.dark_theme_style_amoled_short)
    val darkThemeStyleOptions = remember(
        darkThemeStyleDefaultShortLabel,
        darkThemeStyleAmoledShortLabel
    ) {
        resolveDarkThemeStyleSegmentOptions(
            defaultLabel = darkThemeStyleDefaultShortLabel,
            amoledLabel = darkThemeStyleAmoledShortLabel
        )
    }
    val selectedDarkThemeStyleLabel = remember(
        state.darkThemeStyle,
        darkThemeStyleDefaultLabel,
        darkThemeStyleAmoledLabel
    ) {
        when (state.darkThemeStyle) {
            DarkThemeStyle.DEFAULT -> darkThemeStyleDefaultLabel
            DarkThemeStyle.AMOLED -> darkThemeStyleAmoledLabel
        }
    }
    val appLanguageTitle = stringResource(R.string.appearance_app_language_title)
    val appLanguageSubtitle = stringResource(R.string.appearance_app_language_subtitle)
    val appLanguageFollowSystemLabel = stringResource(R.string.app_language_follow_system)
    val appLanguageSimplifiedLabel = stringResource(R.string.app_language_simplified_chinese)
    val appLanguageTraditionalLabel = stringResource(R.string.app_language_traditional_chinese)
    val appLanguageEnglishLabel = stringResource(R.string.app_language_english)
    val appLanguageFollowSystemShortLabel = stringResource(R.string.app_language_follow_system_short)
    val appLanguageSimplifiedShortLabel = stringResource(R.string.app_language_simplified_chinese_short)
    val appLanguageTraditionalShortLabel = stringResource(R.string.app_language_traditional_chinese_short)
    val appLanguageEnglishShortLabel = stringResource(R.string.app_language_english_short)
    val appLanguageOptions = remember(
        appLanguageFollowSystemShortLabel,
        appLanguageSimplifiedShortLabel,
        appLanguageTraditionalShortLabel,
        appLanguageEnglishShortLabel
    ) {
        resolveAppLanguageSegmentOptions(
            followSystemLabel = appLanguageFollowSystemShortLabel,
            simplifiedChineseLabel = appLanguageSimplifiedShortLabel,
            traditionalChineseLabel = appLanguageTraditionalShortLabel,
            englishLabel = appLanguageEnglishShortLabel
        )
    }
    val selectedAppLanguageLabel = remember(
        state.appLanguage,
        appLanguageFollowSystemLabel,
        appLanguageSimplifiedLabel,
        appLanguageTraditionalLabel,
        appLanguageEnglishLabel
    ) {
        when (state.appLanguage) {
            AppLanguage.FOLLOW_SYSTEM -> appLanguageFollowSystemLabel
            AppLanguage.SIMPLIFIED_CHINESE -> appLanguageSimplifiedLabel
            AppLanguage.TRADITIONAL_CHINESE_TAIWAN -> appLanguageTraditionalLabel
            AppLanguage.ENGLISH -> appLanguageEnglishLabel
        }
    }
    val navigationBarBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val contentBottomPadding = resolveAppearanceBottomPadding(
        navigationBarsBottom = navigationBarBottomPadding,
        expandableSectionEnabled = true
    )
    val compactVideoStatsOnCover = homeConfiguration.compactVideoStatsOnCover
    val backToTopButtonEnabled by remember(context) { BackToTopSettingsStore.isEnabled(context) }
        .collectAsStateWithLifecycle(initialValue = DEFAULT_BACK_TO_TOP_BUTTON_ENABLED)
    val backToTopCustomOffset by remember(context) {
        BackToTopSettingsStore.getCustomOffsetDp(context)
    }.collectAsStateWithLifecycle(initialValue = BackToTopSettingsStore.getCachedOffsetDp())
    val hasCustomBackToTopOffset = backToTopCustomOffset.first != 0f || backToTopCustomOffset.second != 0f
    val homeWallpaperSelection by remember(context) { SettingsManager.getHomeWallpaperSelection(context) }
        .collectAsStateWithLifecycle(initialValue = com.android.purebilibili.core.store.home.HomeWallpaperSelection())
    val dedicatedHomeWallpaperUri = homeWallpaperSelection.uri
    val wallpaperPreviewIsTablet = com.android.purebilibili.core.util.LocalWindowSizeClass.current.isTablet
    val splashWallpaperFallbackUri by remember(context) { SettingsManager.getSplashWallpaperUri(context) }
        .collectAsStateWithLifecycle(initialValue = "")
    val resolvedHomeWallpaperUri = remember(dedicatedHomeWallpaperUri, splashWallpaperFallbackUri) {
        com.android.purebilibili.feature.home.resolveHomeWallpaperUri(dedicatedHomeWallpaperUri, splashWallpaperFallbackUri)
    }
    val homeWallpaperFollowsSplash = dedicatedHomeWallpaperUri.isBlank() && splashWallpaperFallbackUri.isNotBlank()
    val homeWallpaperIsStatic = key(resolvedHomeWallpaperUri) {
        com.android.purebilibili.core.ui.wallpaper.rememberIsStaticWallpaper(resolvedHomeWallpaperUri)
    }
    val previewIsDarkTheme = com.android.purebilibili.core.ui.isAppInDarkTheme()
    val activePreviewWallpaperUri = remember(homeWallpaperSelection, splashWallpaperFallbackUri, previewIsDarkTheme) {
        com.android.purebilibili.feature.home.resolveHomeWallpaperUri(
            homeWallpaperSelection.activeUri(previewIsDarkTheme),
            splashWallpaperFallbackUri,
        )
    }
    val activePreviewWallpaperIsStatic = key(activePreviewWallpaperUri) {
        com.android.purebilibili.core.ui.wallpaper.rememberIsStaticWallpaper(activePreviewWallpaperUri)
    }
    val previewWallpaper = PreviewWallpaper(activePreviewWallpaperUri, homeWallpaperSelection, activePreviewWallpaperIsStatic)
    val homeWallpaperEffectMode = homeConfiguration.homeWallpaperEffectMode
    val homeWallpaperEffectScope = homeConfiguration.homeWallpaperEffectScope
    val wallpaperDataSaverActive by remember(context) {
        com.android.purebilibili.core.store.DataSaverState.get(context).active
    }
    var draftWallpaperBlurDp by remember { mutableStateOf<Float?>(null) }
    var draftWallpaperDimPercent by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(homeConfiguration.homeWallpaperCustomBlurDp) {
        if (draftWallpaperBlurDp == homeConfiguration.homeWallpaperCustomBlurDp) {
            draftWallpaperBlurDp = null
        }
    }
    LaunchedEffect(homeConfiguration.homeWallpaperDimPercent) {
        if (draftWallpaperDimPercent == homeConfiguration.homeWallpaperDimPercent) {
            draftWallpaperDimPercent = null
        }
    }
    val previewHomeConfiguration = remember(homeConfiguration, draftWallpaperBlurDp, draftWallpaperDimPercent) {
        if (draftWallpaperBlurDp == null && draftWallpaperDimPercent == null) {
            homeConfiguration
        } else {
            homeConfiguration.copy(
                homeWallpaperCustomBlurDp = draftWallpaperBlurDp ?: homeConfiguration.homeWallpaperCustomBlurDp,
                homeWallpaperDimPercent = draftWallpaperDimPercent ?: homeConfiguration.homeWallpaperDimPercent,
            )
        }
    }
    val currentDraftWallpaperBlurDp by rememberUpdatedState(draftWallpaperBlurDp)
    val currentDraftWallpaperDimPercent by rememberUpdatedState(draftWallpaperDimPercent)
    val homeWallpaperEffectOptions = remember {
        listOf(
            AppSegmentOption(HomeWallpaperEffectMode.OFF, context.getString(R.string.appearance_wallpaper_effect_off)),
            AppSegmentOption(HomeWallpaperEffectMode.SOFT_BLUR, context.getString(R.string.appearance_wallpaper_effect_soft)),
            AppSegmentOption(HomeWallpaperEffectMode.STRONG_BLUR, context.getString(R.string.appearance_wallpaper_effect_strong)),
            AppSegmentOption(HomeWallpaperEffectMode.ORIGINAL, context.getString(R.string.appearance_wallpaper_effect_original))
        )
    }
    val homeWallpaperEffectScopeOptions = remember {
        listOf(
            AppSegmentOption(HomeWallpaperEffectScope.HOME_ONLY, context.getString(R.string.appearance_wallpaper_scope_home)),
            AppSegmentOption(HomeWallpaperEffectScope.BROWSING, context.getString(R.string.appearance_wallpaper_scope_browsing)),
            AppSegmentOption(HomeWallpaperEffectScope.GLOBAL, context.getString(R.string.appearance_wallpaper_scope_global))
        )
    }
    val showPgcTimeline = homeConfiguration.showPgcTimeline
    val commonListHeaderCollapseMode = homeConfiguration.commonListHeaderCollapseMode
    val commonListHeaderCollapseOptions = remember {
        listOf(
            AppSegmentOption(CommonListHeaderCollapseMode.ALWAYS_VISIBLE, context.getString(R.string.appearance_header_always)),
            AppSegmentOption(CommonListHeaderCollapseMode.SHOW_ON_REVERSE_SCROLL, context.getString(R.string.appearance_header_reverse_scroll)),
            AppSegmentOption(CommonListHeaderCollapseMode.SHOW_AT_TOP_ONLY, context.getString(R.string.appearance_header_top_only))
        )
    }
    val homeUpBadgesVisible = homeConfiguration.showHomeUpBadges
    val homeUpAvatarsVisible = homeConfiguration.showHomeUpAvatars
    val homeRefreshTipVisible = homeConfiguration.homeRefreshTipVisible
    val homePublishTimeVisible = homeConfiguration.showHomePublishTime
    val homeRefreshUndoVisible = homeConfiguration.homeRefreshUndoVisible
    val fullVideoCardContentVisible = homeConfiguration.showFullVideoCardContent
    val videoCardLongPressActionEnabled = homeConfiguration.videoCardLongPressActionEnabled
    val homeCardBackgroundMode = HomeCardBackgroundMode.fromSettings(
        dynamicTint = homeConfiguration.homeCardDynamicTintEnabled,
        fixedBlur = homeConfiguration.homeCardFixedBlurEnabled,
    )
    val homeCardBackgroundOptions = HomeCardBackgroundMode.entries.map { mode ->
        AppSegmentOption(mode, stringResource(homeCardBackgroundModeLabel(mode)))
    }
    val homeDurationStyle = homeConfiguration.homeDurationStyle
    val homeFeedCardStyle = homeConfiguration.homeFeedCardStyle
    val homeHeroCarouselEnabled = homeConfiguration.homeHeroCarouselEnabled
    val homeHeroCarouselAutoplayEnabled = homeConfiguration.homeHeroCarouselAutoplayEnabled
    val storedThemeRoleOverrides = themeConfiguration.themeRoleOverrides
    val baseThemeRoleOverrides = LocalBaseThemeRoleOverrides.current
    val themeRoleOverrides = remember(storedThemeRoleOverrides, baseThemeRoleOverrides, state.md3CustomColorHex) {
        if (storedThemeRoleOverrides.enabled) {
            com.android.purebilibili.core.theme.enableThemeRoleOverrides(
                storedThemeRoleOverrides, baseThemeRoleOverrides, state.md3CustomColorHex,
            )
        } else storedThemeRoleOverrides
    }
    val showOnlineCount = if (contentMode == AppearanceSettingsContentMode.HOME) {
        remember(context) { SettingsManager.getShowCardOnlineCount(context) }
            .collectAsStateWithLifecycle(initialValue = false).value
    } else {
        false
    }
    val showProfileEditButton by remember(context) { SettingsManager.getShowProfileEditButton(context) }
        .collectAsStateWithLifecycle(initialValue = false)
    val hideGlobalStatusBar by remember(context) { SettingsManager.getHideGlobalStatusBar(context) }
        .collectAsStateWithLifecycle(initialValue = false)
    val appOrientationPolicy by remember(context) { SettingsManager.getAppOrientationPolicy(context) }
        .collectAsStateWithLifecycle(initialValue = SettingsManager.getAppOrientationPolicySync(context))
    val appOrientationPolicyOptions = remember {
        com.android.purebilibili.core.store.AppOrientationPolicy.entries.map { policy ->
            AppSegmentOption(policy, policy.label)
        }
    }
    val sleepReminderConfig = if (contentMode == AppearanceSettingsContentMode.HOME) {
        remember(context) { SettingsManager.getSleepReminderConfig(context) }
            .collectAsStateWithLifecycle(initialValue = com.android.purebilibili.feature.home.SleepReminderConfig()).value
    } else {
        com.android.purebilibili.feature.home.SleepReminderConfig()
    }
    var showSleepReminderDialog by remember { mutableStateOf(false) }
    var showSleepReminderPreview by remember { mutableStateOf(false) }
    val effectiveLiquidGlassEnabled = resolveHomeChromeLiquidGlassEnabled(
        userEnabled = homeConfiguration.otherGlassEnabled,
        sdkInt = Build.VERSION.SDK_INT,
    )
    val wallpaperPreviewOverrides = themeConfiguration.wallpaperPaletteOverrides
    val palettePreviewConfiguration = ThemePreviewConfiguration(
        uiStyle = LocalAppUiStyle.current,
        source = state.md3ColorSource,
        liquidGlassEnabled = effectiveLiquidGlassEnabled,
        amoledDarkTheme = state.darkThemeStyle == DarkThemeStyle.AMOLED,
        roleOverrides = themeRoleOverrides,
        wallpaperOverrides = wallpaperPreviewOverrides,
        wallpaperSchemes = com.android.purebilibili.core.theme.LocalThemeWallpaperPreviewSchemes.current,
    )
    val showThemeColorPicker = shouldShowMd3CustomColorControls(state.md3ColorSource)
    var showMd3ColorPickerDialog by rememberSaveable { mutableStateOf(false) }
    var roleColorTarget by remember { mutableStateOf<ThemeRoleColorTarget?>(null) }
    val md3ColorSourceOptions = remember { resolveMd3ColorSourceOptions() }
    val selectedMd3ColorSourceLabel = md3ColorSourceOptions
        .firstOrNull { it.value == state.md3ColorSource }
        ?.label ?: state.md3ColorSource.label
    val selectedCustomThemeColor = remember(state.md3CustomColorHex) {
        parseMd3CustomColorHex(state.md3CustomColorHex)
    }
    val displayedThemeColors = if (state.seedPaletteStyle.enabled) SeedPresetColors else ThemeColors
    val displayedThemeColorNames = if (state.seedPaletteStyle.enabled) SeedPresetColorNames else LocalizedThemeColorNames
    val selectedThemeColorName = remember(selectedCustomThemeColor, state.seedPaletteStyle) {
        val selectedIndex = displayedThemeColors.indexOf(selectedCustomThemeColor)
        displayedThemeColorNames.getOrNull(selectedIndex) ?: context.getString(R.string.appearance_custom_theme_color_title)
    }
    var themeColorPaletteExpanded by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(showThemeColorPicker) {
        if (!showThemeColorPicker) themeColorPaletteExpanded = false
    }
    val colorStyleOptions = remember { resolveColorStyleOptions() }
    val colorSpecOptions = remember(state.colorStyle, state.seedPaletteStyle) {
        resolveColorSpecOptions(state.colorStyle, state.seedPaletteStyle)
    }
    val effectiveColorSpec = resolveSelectedColorSpec(state.colorSpec, state.colorStyle, state.seedPaletteStyle)
    val colorContrastOptions = remember { resolveColorContrastOptions() }
    // 主题模式 / 深色主题风格选项示意图的种子与预览方案：与色板小样共用同一来源和
    // 配置推导，输入变化时一次性重算，后面嵌套的色板预览也复用这份种子。
    val themePreviewCompatibilitySeed = com.android.purebilibili.core.theme.LocalWallpaperColorCompatibility.current.seed
    val themePreviewSeed = remember(
        state.md3ColorSource, state.md3CustomColorHex, state.themeColorIndex,
        MaterialTheme.colorScheme.primary, themePreviewCompatibilitySeed,
    ) {
        resolveMd3ThemeSeedColor(
            state.md3ColorSource, state.md3CustomColorHex, state.themeColorIndex,
            wallpaperSeed = if (state.md3ColorSource == Md3ColorSource.WALLPAPER_RETONED) {
                themePreviewCompatibilitySeed ?: com.android.purebilibili.core.theme.readSystemWallpaperSeed(context)
            } else null,
        )
    }
    val themeOptionPreviewPalettes = rememberThemeOptionPreviewPalettes(
        seed = themePreviewSeed,
        paletteStyle = state.colorStyle,
        colorSpec = effectiveColorSpec,
        colorContrast = state.colorContrast,
        seedPaletteStyle = state.seedPaletteStyle,
        configuration = palettePreviewConfiguration,
    )
    val pickFont = rememberAppFontPicker(viewModel)

    var previewWindow by rememberSaveable(contentMode, windowSizeClass.widthDp, windowSizeClass.heightDp) {
        mutableStateOf(PreviewWindow.Current)
    }
    val previewDetail = page == SettingsDetail.Layout || page == SettingsDetail.Cards ||
        page == SettingsDetail.Wallpaper || page == SettingsDetail.Modules
    val pinPreview = previewDetail && windowSizeClass.heightDp >= 600.dp && windowSizeClass.widthDp >= 320.dp &&
        androidx.compose.ui.platform.LocalDensity.current.fontScale <= 1.3f
    val topInset = LocalSettingsTopContentPadding.current
    Column(modifier.fillMaxSize()) {
        if (pinPreview) {
            Spacer(Modifier.height(topInset))
            HomeCardSettingsPreview(previewHomeConfiguration, showOnlineCount, previewWindow, previewWallpaper) { previewWindow = it }
        }
    EntranceGroup {
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = if (pinPreview) 0.dp else topInset, bottom = contentBottomPadding),
    ) {
        if (page == null && contentMode == AppearanceSettingsContentMode.APPEARANCE) {
            item(key = "appearance_scene_recipes") {
                Box(modifier = Modifier.entrance()) {
                    AppearanceSceneRecipesSection(viewModel, themeOptionPreviewPalettes)
                }
            }
            //  显示模式
            item(key = "appearance_display_mode_title") {
                Box(modifier = Modifier.entrance()) {
                    AppPreferenceSectionTitle(context.getString(R.string.appearance_section_interface_effects))
                }
            }
            item(key = "appearance_display_mode") {
                Box(modifier = Modifier.entrance()) {
                    AppPreferenceGroup {
                        Column {
                            ThemePresentationPreference(
                                currentUiStyle = state.themeSelection,
                                liquidGlassEnabled = state.androidNativeLiquidGlassEnabled,
                                onSelect = { targetStyle, targetGlass, anchor ->
                                    val controller = themeSwitchTransitionController
                                    if (controller != null) {
                                        controller.runTransition(anchorInWindow = anchor) {
                                            viewModel.setThemePresentation(targetStyle, targetGlass)
                                        }
                                    } else {
                                        viewModel.setThemePresentation(targetStyle, targetGlass)
                                    }
                                },
                            )
                            AppPreferenceDivider()
                            var themeModeAnchor by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Unspecified) }
                            Box(
                                modifier = Modifier.onGloballyPositioned { coordinates ->
                                    themeModeAnchor = coordinates.boundsInWindow().center
                                },
                            ) {
                                SettingsSingleChoicePreference(
                                    icon = rememberSettingsSemanticIcon(SettingsIconRole.THEME_MODE),
                                    title = "${themeModeTitle}：$selectedThemeModeLabel",
                                    subtitle = themeModeSubtitle,
                                    options = themeModeOptions,
                                    // 每个选项配迷你屏幕示意图：跟随系统为浅深对角拼接，浅色/深色
                                    // 各自按当前种子推导的方案着色，选中前即可看到实际观感。
                                    optionLeading = { mode ->
                                        ThemeOptionPreviewThumb(
                                            kind = when (mode) {
                                                AppThemeMode.FOLLOW_SYSTEM -> ThemeOptionPreviewKind.FOLLOW_SYSTEM
                                                AppThemeMode.LIGHT -> ThemeOptionPreviewKind.LIGHT
                                                AppThemeMode.DARK -> ThemeOptionPreviewKind.DARK
                                            },
                                            palettes = themeOptionPreviewPalettes,
                                        )
                                    },
                                    selectedValue = state.themeMode,
                                    onSelectionChange = { mode ->
                                        if (mode == state.themeMode) return@SettingsSingleChoicePreference
                                        val controller = themeSwitchTransitionController
                                        if (controller != null) {
                                            controller.runTransition(anchorInWindow = themeModeAnchor) {
                                                viewModel.setThemeMode(mode)
                                            }
                                        } else {
                                            viewModel.setThemeMode(mode)
                                        }
                                    },
                                )
                            }
                            AppPreferenceDivider()

                            SettingsItemAnchor("appearance.md3_color_source") {
                                val uiSkinState = com.android.purebilibili.core.plugin.skin.LocalUiSkinState.current
                                val skinRestrictions = remember(uiSkinState) {
                                    com.android.purebilibili.core.plugin.skin.resolveUiSkinSettingRestrictions(uiSkinState)
                                }
                                var colorSourceAnchor by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Unspecified) }
                                Box(
                                    modifier = Modifier.onGloballyPositioned { coordinates ->
                                        colorSourceAnchor = coordinates.boundsInWindow().center
                                    },
                                ) {
                                    SettingsSingleChoicePreference(
                                        icon = rememberSettingsSemanticIcon(SettingsIconRole.MD3_COLOR_SOURCE),
                                        title = settingItemTitle("appearance.md3_color_source"),
                                        subtitle = when {
                                            skinRestrictions.restrictAccentColor ->
                                                "已由皮肤「${skinRestrictions.activeSkinName.orEmpty()}」接管全局强调色，停用皮肤后自动恢复"
                                            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
                                                context.getString(R.string.appearance_md3_color_source_wallpaper_summary)
                                            else ->
                                                context.getString(R.string.appearance_md3_color_source_fallback_summary)
                                        },
                                        options = md3ColorSourceOptions,
                                        selectedValue = state.md3ColorSource,
                                        onSelectionChange = { source ->
                                            if (source == state.md3ColorSource) return@SettingsSingleChoicePreference
                                            val controller = themeSwitchTransitionController
                                            if (controller != null) {
                                                controller.runTransition(anchorInWindow = colorSourceAnchor) {
                                                    viewModel.setMd3ColorSource(source)
                                                }
                                            } else {
                                                viewModel.setMd3ColorSource(source)
                                            }
                                        },
                                    )
                                }
                            }
                            AppPreferenceDivider()
                            SettingsItemAnchor("appearance.theme_skins") {
                                val uiSkinState = com.android.purebilibili.core.plugin.skin.LocalUiSkinState.current
                                val activeSkinName = uiSkinState.activeSkin?.takeIf { uiSkinState.enabled }?.displayName
                                SettingsNavigationContainerOrigin(
                                    target = com.android.purebilibili.navigation3.BiliPaiNavKey.ThemeSkins,
                                    onClick = onNavigateToThemeSkins,
                                    last = false,
                                ) { contentModifier, open ->
                                    AppPreference(
                                        icon = rememberSettingsVector(R.drawable.ph_paint_brush_24, R.drawable.ms_brush_fill_24),
                                        title = "主题皮肤",
                                        subtitle = if (activeSkinName != null) {
                                            "当前已启用：$activeSkinName（冲突外观项已临时接管）"
                                        } else {
                                            "在线皮肤库、本地导入与剪贴板 JSON 导入"
                                        },
                                        onClick = open,
                                        contentModifier = contentModifier,
                                    )
                                }
                            }
                            AppPreferenceDivider()
                            SettingsSingleChoicePreference(
                                icon = rememberSettingsSemanticIcon(SettingsIconRole.APP_LANGUAGE),
                                iconTint = AppContentColors.secondaryText(),
                                title = stringResource(
                                    R.string.appearance_app_language_current_title,
                                    appLanguageTitle,
                                    selectedAppLanguageLabel,
                                ),
                                subtitle = appLanguageSubtitle,
                                options = appLanguageOptions,
                                selectedValue = state.appLanguage,
                                onSelectionChange = { language ->
                                    onAppLanguageChange(language)
                                }
                            )
                        }
                    }
                }
            }
            item(key = "appearance_links", contentType = "settings_links") {
                SettingsDetailLinks(navigation.links, navigation.open) { detail ->
                    when (detail) {
                        SettingsDetail.Colors -> selectedMd3ColorSourceLabel
                        SettingsDetail.Text -> state.appFontSizePreset.label
                        SettingsDetail.Display -> selectedScreenDisplayModeLabel
                        else -> null
                    }
                }
            }
        }
        if (page == SettingsDetail.Controls) {
            item(key = "appearance_controls", contentType = "settings_preference_group") {
                AppPreferenceGroup {
                    val themeTransitionDisabledReason = com.android.purebilibili.core.theme.resolveThemeSwitchTransitionDisabledReason(
                        preferred = themeConfiguration.themeSwitchTransitionStyle,
                        animationsEnabled = com.android.purebilibili.core.ui.LocalAppThemeConfig.current.uiEntranceAnimationEnabled,
                        systemReduceMotion = com.android.purebilibili.core.ui.LocalSystemReduceMotion.current,
                    )
                    ThemeSwitchTransitionLivePreview(
                        style = themeConfiguration.themeSwitchTransitionStyle,
                    )
                    SettingsItemAnchor("appearance.theme_switch_transition_style") {
                        SettingsSingleChoicePreference(
                            icon = rememberSettingsSemanticIcon(SettingsIconRole.THEME_SWITCH_TRANSITION),
                            title = stringResource(R.string.appearance_theme_switch_transition_title),
                            subtitle = when (themeTransitionDisabledReason) {
                                com.android.purebilibili.core.theme.ThemeSwitchTransitionDisabledReason.SYSTEM_REDUCE_MOTION ->
                                    stringResource(R.string.appearance_theme_transition_paused_reduce_motion)
                                com.android.purebilibili.core.theme.ThemeSwitchTransitionDisabledReason.ANIMATIONS_DISABLED ->
                                    stringResource(R.string.appearance_theme_transition_paused_entrance_off)
                                null -> themeConfiguration.themeSwitchTransitionStyle.localizedDescription()
                            },
                            options = themeSwitchTransitionOptions,
                            selectedValue = themeConfiguration.themeSwitchTransitionStyle,
                            onSelectionChange = viewModel::setThemeSwitchTransitionStyle,
                        )
                    }
                    AppPreferenceDivider()

                    SettingsItemAnchor("appearance.app_icon_style") {
                        SettingsSingleChoicePreference(
                            icon = rememberSettingsSemanticIcon(SettingsIconRole.ICON_STYLE),
                            title = context.getString(R.string.appearance_icon_style_title),
                            subtitle = context.getString(R.string.appearance_icon_style_summary),
                            options = appIconStyleOptions,
                            selectedValue = state.appIconStyle,
                            optionLeading = { style ->
                                SettingsOptionPreviewThumb(SettingsOptionPreview.IconChip(mode = when (style) {
                                    AppIconStyle.AUTO -> 0
                                    AppIconStyle.THEME_CONTAINER -> 1
                                    AppIconStyle.MD3_STANDARD -> 2
                                    AppIconStyle.SOFT_COLORFUL -> 3
                                    AppIconStyle.VIVID_COLORFUL -> 4
                                }))
                            },
                            onSelectionChange = { style ->
                                viewModel.setAppIconStyle(style)
                            }
                        )
                    }

                    AppPreferenceDivider()

                    if (com.android.purebilibili.core.ui.rememberResolvedAppIconStyle() == AppIconStyle.MD3_STANDARD) {
                        LineIconColorPreference()
                        AppPreferenceDivider()
                    }

                    SettingsItemAnchor(SETTINGS_ICON_GLYPHS_SETTING_ID) {
                        SettingsSingleChoicePreference(
                            icon = rememberSettingsSemanticIcon(SettingsIconRole.SETTINGS_ICON_GLYPHS),
                            title = settingItemTitle(SETTINGS_ICON_GLYPHS_SETTING_ID, context),
                            subtitle = context.getString(R.string.appearance_settings_icon_glyphs_summary),
                            options = settingsIconGlyphOptions,
                            selectedValue = themeConfiguration.settingsIconGlyphs,
                            optionLeading = { glyphs ->
                                SettingsIconGlyphPreviewStrip(glyphs = glyphs)
                            },
                            onSelectionChange = { glyphs ->
                                scope.launch {
                                    SettingsManager.setSettingsIconGlyphs(context, glyphs)
                                }
                            },
                        )
                    }

                    AppPreferenceDivider()

                    var showAdvancedControlsStyle by rememberSaveable { mutableStateOf(false) }
                    AppPreference(
                        icon = rememberSettingsSemanticIcon(SettingsIconRole.CHOICE_MENU_STYLE),
                        title = "高级控件样式",
                        subtitle = if (showAdvancedControlsStyle) "收起列表条目与选项弹窗风格" else "展开列表条目与选项弹窗风格",
                        showChevron = false,
                        onClick = { showAdvancedControlsStyle = !showAdvancedControlsStyle },
                        iconTint = AppContentColors.secondaryText(),
                    )
                    if (showAdvancedControlsStyle) {
                        AppPreferenceDivider()
                        SettingsItemAnchor("appearance.app_list_item_style") {
                            SettingsSingleChoicePreference(
                                icon = rememberSettingsSemanticIcon(SettingsIconRole.LIST_ITEM_STYLE),
                                title = context.getString(R.string.appearance_list_item_style_title),
                                subtitle = context.getString(R.string.appearance_list_item_style_summary),
                                options = appListItemStyleOptions,
                                selectedValue = state.appListItemStyle,
                                optionLeading = { style ->
                                    SettingsOptionPreviewThumb(SettingsOptionPreview.ListItem(mode = when (style) {
                                        AppListItemStyle.AUTO -> 0
                                        AppListItemStyle.CUSTOM -> 1
                                        AppListItemStyle.NATIVE -> 2
                                    }))
                                },
                                onSelectionChange = { style ->
                                    viewModel.setAppListItemStyle(style)
                                }
                            )
                        }
                        AppPreferenceDivider()
                        SettingsItemAnchor("appearance.single_choice_presentation") {
                            SettingsSingleChoicePreference(
                                icon = rememberSettingsSemanticIcon(SettingsIconRole.CHOICE_MENU_STYLE),
                                title = context.getString(R.string.appearance_single_choice_title),
                                subtitle = context.getString(R.string.appearance_single_choice_summary),
                                options = singleChoicePresentationOptions,
                                selectedValue = singleChoicePresentation,
                                optionLeading = { value -> SettingsOptionPreviewThumb(SettingsOptionPreview.Choice(
                                    anchored = value == com.android.purebilibili.core.ui.components.AppSingleChoicePresentation.WINDOW_POPUP,
                                )) },
                                onSelectionChange = { presentation ->
                                    scope.launch {
                                        SettingsManager.setSingleChoicePresentation(
                                            context = context,
                                            presentation = presentation,
                                        )
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
        if (page == SettingsDetail.Display) {
            item(key = "appearance_screen", contentType = "settings_preference_group") {
                AppPreferenceGroup {
                    SettingsSingleChoicePreference(
                        icon = rememberSettingsSemanticIcon(SettingsIconRole.SCREEN_REFRESH_RATE),
                        title = context.getString(R.string.appearance_refresh_rate_title, selectedScreenDisplayModeLabel),
                        subtitle = context.getString(R.string.appearance_refresh_rate_summary),
                        options = screenDisplayModeOptions,
                        selectedValue = selectedScreenDisplayModeId,
                        enabled = activity != null && supportedDisplayModes.isNotEmpty(),
                        onSelectionChange = { modeId ->
                            scope.launch {
                                SettingsManager.setScreenDisplayModeId(context, modeId)
                                activity?.applyPreferredDisplayMode(modeId)
                            }
                        },
                    )
                    AppPreferenceDivider()

                    SettingsItemAnchor("appearance.app_orientation_policy") {
                        SettingsSingleChoicePreference(
                            icon = rememberSettingsSemanticIcon(SettingsIconRole.APP_ORIENTATION_POLICY),
                            title = stringResource(R.string.appearance_app_orientation_policy_title),
                            subtitle = appOrientationPolicy.description,
                            options = appOrientationPolicyOptions,
                            selectedValue = appOrientationPolicy,
                            onSelectionChange = { policy ->
                                scope.launch {
                                    SettingsManager.setAppOrientationPolicy(context, policy)
                                }
                            },
                        )
                    }

                    AppPreferenceDivider()

                    SettingsItemAnchor("appearance.hide_global_status_bar") {
                        AppSwitchPreference(
                            icon = rememberSettingsSemanticIcon(SettingsIconRole.HIDE_GLOBAL_STATUS_BAR),
                            title = stringResource(R.string.appearance_hide_global_status_bar_title),
                            subtitle = stringResource(R.string.appearance_hide_global_status_bar_summary),
                            checked = hideGlobalStatusBar,
                            onCheckedChange = { enabled ->
                                scope.launch {
                                    SettingsManager.setHideGlobalStatusBar(context, enabled)
                                }
                            },
                        )
                    }
                }
            }
            item(key = "content_image_display_title") {
                AppPreferenceSectionTitle(stringResource(R.string.appearance_image_display_section))
            }
            item(key = "content_image_display") {
                com.android.purebilibili.feature.settings.ContentImagePreferences()
            }
        }
        if (page == SettingsDetail.Colors) {
            item(key = "appearance_theme_color") {
                Box(modifier = Modifier.entrance()) {
                    AppPreferenceGroup {
                        Column {
                            SettingsItemAnchor("appearance.dark_theme_schedule") {
                                DarkThemeSchedulePreference(
                                    schedule = state.darkThemeSchedule,
                                    onChange = viewModel::setDarkThemeSchedule,
                                )
                            }

                            androidx.compose.animation.AnimatedVisibility(
                                visible = state.themeMode != AppThemeMode.LIGHT || state.darkThemeSchedule.enabled,
                                enter = androidx.compose.animation.expandVertically() + androidx.compose.animation.fadeIn(),
                                exit = androidx.compose.animation.shrinkVertically() + androidx.compose.animation.fadeOut()
                            ) {
                                Column {
                                    AppPreferenceDivider()
                                    SettingsSingleChoicePreference(
                                        icon = rememberSettingsSemanticIcon(SettingsIconRole.DARK_THEME_STYLE),
                                        title = "${darkThemeStyleTitle}：$selectedDarkThemeStyleLabel",
                                        subtitle = darkThemeStyleSubtitle,
                                        options = darkThemeStyleOptions,
                                        // 普通黑与 AMOLED 纯黑用底面明度区分的示意图，
                                        // 均按当前种子与色彩设置生成深色方案。
                                        optionLeading = { style ->
                                            ThemeOptionPreviewThumb(
                                                kind = when (style) {
                                                    DarkThemeStyle.DEFAULT -> ThemeOptionPreviewKind.DARK
                                                    DarkThemeStyle.AMOLED -> ThemeOptionPreviewKind.AMOLED
                                                },
                                                palettes = themeOptionPreviewPalettes,
                                            )
                                        },
                                        selectedValue = state.darkThemeStyle,
                                        onSelectionChange = { style ->
                                            if (style == state.darkThemeStyle) return@SettingsSingleChoicePreference
                                            val controller = themeSwitchTransitionController
                                            if (controller != null) {
                                                controller.runTransition {
                                                    viewModel.setDarkThemeStyle(style)
                                                }
                                            } else {
                                                viewModel.setDarkThemeStyle(style)
                                            }
                                        }
                                    )
                                }
                            }
                            AnimatedVisibility(
                                visible = state.md3ColorSource != Md3ColorSource.CUSTOM,
                                enter = expandVertically() + fadeIn(),
                                exit = shrinkVertically() + fadeOut()
                            ) {
                                Column(modifier = Modifier.padding(top = 12.dp)) {
                                    if (state.md3ColorSource == Md3ColorSource.WALLPAPER_RETONED) {
                                        WallpaperPaletteEditor(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp))
                                    } else {
                                        DynamicColorPreview()
                                    }
                                    com.android.purebilibili.feature.settings.WallpaperCompatibilitySettings()
                                }
                            }

                            AppPreferenceDivider()
                            AppPreference(
                                icon = rememberSettingsSemanticIcon(SettingsIconRole.CUSTOM_MD3_COLOR),
                                title = context.getString(R.string.appearance_custom_theme_color_title),
                                subtitle = if (state.md3ColorSource == Md3ColorSource.CUSTOM) {
                                    context.getString(R.string.appearance_custom_theme_color_summary)
                                } else {
                                    context.getString(R.string.appearance_custom_theme_color_following_summary)
                                },
                                value = state.md3CustomColorHex,
                                onClick = { showMd3ColorPickerDialog = true },
                                iconTint = AppContentColors.accent()
                            )

                            AnimatedVisibility(
                                visible = showThemeColorPicker && !state.seedPaletteStyle.enabled,
                                enter = expandVertically() + fadeIn(),
                                exit = shrinkVertically() + fadeOut()
                            ) {
                                Column {
                                    AppPreferenceDivider()
                                    SettingsItemAnchor("appearance.theme_role_overrides.enabled") {
                                        AppSwitchPreference(
                                            icon = rememberSettingsSemanticIcon(SettingsIconRole.ADVANCED_COLOR),
                                            title = settingItemTitle("appearance.theme_role_overrides.enabled"),
                                            subtitle = resolveAdvancedPaletteSubtitle(state.themeSelection),
                                            checked = themeRoleOverrides.enabled,
                                            onCheckedChange = { enabled ->
                                                scope.launch {
                                                    SettingsManager.setThemeRoleOverrides(
                                                        context,
                                                        if (enabled) {
                                                            com.android.purebilibili.core.theme.enableThemeRoleOverrides(
                                                                current = themeRoleOverrides,
                                                                base = baseThemeRoleOverrides,
                                                                customColorHex = state.md3CustomColorHex,
                                                            )
                                                        } else {
                                                            themeRoleOverrides.copy(enabled = false)
                                                        }
                                                    )
                                                }
                                            },
                                            iconTint = AppContentColors.accent()
                                        )
                                    }

                                    Column(
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        com.android.purebilibili.core.ui.components.AppTextButton(
                                            onClick = {
                                                roleColorTarget = null
                                                scope.launch {
                                                    // 清除两种明暗模式的手动覆盖，让当前主题重新提供完整默认色板。
                                                    SettingsManager.setThemeRoleOverrides(context, ThemeRoleOverrides())
                                                }
                                            },
                                            enabled = storedThemeRoleOverrides != ThemeRoleOverrides(),
                                        ) {
                                            AppText(stringResource(
                                                if (palettePreviewConfiguration.uiStyle == AppUiStyle.MIUIX) {
                                                    R.string.appearance_theme_restore_miuix_palette
                                                } else {
                                                    R.string.appearance_theme_restore_md3_palette
                                                }
                                            ))
                                        }
                                        AppText(
                                            text = stringResource(R.string.appearance_theme_restore_palette_summary),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = AppContentColors.secondaryText(),
                                        )
                                    }

                                    AnimatedVisibility(
                                        visible = themeRoleOverrides.enabled,
                                        enter = expandVertically() + fadeIn(),
                                        exit = shrinkVertically() + fadeOut()
                                    ) {
                                        ThemeRoleOverrideEditor(
                                            overrides = themeRoleOverrides,
                                            onColorClick = { roleColorTarget = it },
                                            configuration = palettePreviewConfiguration,
                                            seed = selectedCustomThemeColor,
                                            paletteStyle = state.colorStyle,
                                            colorSpec = effectiveColorSpec,
                                            colorContrast = state.colorContrast,
                                            onRepair = { dark ->
                                                scope.launch {
                                                    SettingsManager.setThemeRoleOverrides(context, if (dark) {
                                                        themeRoleOverrides.copy(dark = repairThemeRoleTextContrast(themeRoleOverrides.dark, true))
                                                    } else {
                                                        themeRoleOverrides.copy(light = repairThemeRoleTextContrast(themeRoleOverrides.light, false))
                                                    })
                                                }
                                            },
                                        )
                                    }
                                }
                            }

                            AnimatedVisibility(
                                visible = shouldShowMd3PaletteStyleControls(state.md3ColorSource),
                                enter = expandVertically() + fadeIn(),
                                exit = shrinkVertically() + fadeOut()
                            ) {
                                var advancedColorTuningExpanded by rememberSaveable { mutableStateOf(false) }
                                Column {
                                    AppPreferenceDivider()
                                    AppPreference(
                                        icon = rememberSettingsSemanticIcon(SettingsIconRole.COLOR_STYLE),
                                        title = stringResource(R.string.appearance_advanced_color_tuning_title),
                                        subtitle = if (advancedColorTuningExpanded) {
                                            stringResource(R.string.appearance_advanced_color_tuning_collapse)
                                        } else {
                                            stringResource(R.string.appearance_advanced_color_tuning_expand)
                                        },
                                        onClick = { advancedColorTuningExpanded = !advancedColorTuningExpanded },
                                        showChevron = true,
                                        iconTint = AppContentColors.secondaryText(),
                                    )
                                    AnimatedVisibility(
                                        visible = advancedColorTuningExpanded,
                                        enter = expandVertically() + fadeIn(),
                                        exit = shrinkVertically() + fadeOut(),
                                    ) {
                                        Column {
                                            AppText(
                                                text = stringResource(R.string.appearance_palette_standard_hint),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = AppContentColors.secondaryText(),
                                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                            )
                                    // 种子已提升到内容顶部计算（themePreviewSeed），此处直接复用。
                                    val seedPreviewColor = themePreviewSeed
                                    val seedPreviewSwatches = rememberSeedStyleSwatches(
                                        seedColor = seedPreviewColor,
                                        isDark = resolveColorSchemeIsDark(MaterialTheme.colorScheme),
                                        colorSpec = effectiveColorSpec,
                                        configuration = palettePreviewConfiguration,
                                        paletteStyle = state.colorStyle,
                                        colorContrast = state.colorContrast,
                                    )
                                    val seedOptions = remember { resolveSeedPaletteStyleOptions() }
                                    AppPreferenceDivider()
                                    ThemePresetChoiceSetting(
                                        icon = rememberSettingsSemanticIcon(SettingsIconRole.SEED_PALETTE),
                                        title = context.getString(R.string.appearance_theme_palette_title),
                                        subtitle = context.getString(R.string.appearance_seed_palette_current, state.seedPaletteStyle.label, resolveSeedPaletteStyleDescription(state.seedPaletteStyle)),
                                        selectedValue = state.seedPaletteStyle,
                                        options = seedOptions,
                                        optionLeading = { style ->
                                            seedPreviewSwatches[style]?.let { ThemeStyleSwatch(it) }
                                        },
                                        onSelectionChange = viewModel::setSeedPaletteStyle,
                                        iconTint = AppContentColors.secondaryText(),
                                    )

                                    if (!state.seedPaletteStyle.enabled) {
                                        // 风格小样：用当前生效的种子色与色彩标准，预演每种风格的实际配色。
                                        val stylePreviewSeed = seedPreviewColor
                                        val stylePreviewSwatches = rememberThemeStylePaletteSwatches(
                                            seedColor = stylePreviewSeed,
                                            isDark = resolveColorSchemeIsDark(MaterialTheme.colorScheme),
                                            paletteStyles = colorStyleOptions.map { it.value },
                                            colorSpec = effectiveColorSpec,
                                            colorContrast = state.colorContrast,
                                            seedPaletteStyle = state.seedPaletteStyle,
                                            configuration = palettePreviewConfiguration,
                                        )
                                        val styleSwatchByStyle = remember(stylePreviewSwatches) {
                                            colorStyleOptions.map { it.value }.zip(stylePreviewSwatches).toMap()
                                        }

                                        AppPreferenceDivider()
                                        ThemePresetChoiceSetting(
                                            icon = rememberSettingsSemanticIcon(SettingsIconRole.COLOR_STYLE),
                                            title = context.getString(R.string.appearance_color_style_title),
                                            subtitle = resolveColorStyleSubtitle(state.colorStyle),
                                            selectedValue = state.colorStyle,
                                            options = colorStyleOptions,
                                            optionLeading = { style ->
                                                val swatch = styleSwatchByStyle[style]
                                                if (swatch != null) {
                                                    ThemeStyleSwatch(swatch)
                                                }
                                            },
                                            onSelectionChange = viewModel::setThemeColorStyle,
                                            iconTint = AppContentColors.secondaryText()
                                        )

                                    }
                                    if (shouldShowColorSpecControl(state.seedPaletteStyle)) {
                                        AppPreferenceDivider()
                                        ThemePresetChoiceSetting(
                                            icon = rememberSettingsSemanticIcon(SettingsIconRole.COLOR_SPEC),
                                            title = context.getString(R.string.appearance_color_spec_title),
                                            subtitle = resolveSelectedColorSpecSubtitle(state.colorSpec, state.colorStyle, state.seedPaletteStyle),
                                            selectedValue = effectiveColorSpec,
                                            options = colorSpecOptions,
                                            onSelectionChange = viewModel::setThemeColorSpec,
                                            iconTint = AppContentColors.secondaryText()
                                        )

                                    }
                                    if (!state.seedPaletteStyle.enabled) {
                                        AppPreferenceDivider()
                                        ThemePresetChoiceSetting(
                                            icon = rememberSettingsVector(R.drawable.ph_sun_dim_24, R.drawable.ms_brightness_medium_24),
                                            title = context.getString(R.string.appearance_color_contrast_title),
                                            subtitle = resolveColorContrastSubtitle(state.colorContrast),
                                            selectedValue = state.colorContrast,
                                            options = colorContrastOptions,
                                            onSelectionChange = viewModel::setThemeColorContrast,
                                            iconTint = AppContentColors.secondaryText()
                                        )
                                    }
                                    ThemePaletteContrastSummary(
                                        seed = seedPreviewColor,
                                        style = state.colorStyle,
                                        spec = effectiveColorSpec,
                                        contrast = state.colorContrast,
                                        seedStyle = state.seedPaletteStyle,
                                        configuration = palettePreviewConfiguration,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                        }
                                    }
                                }
                            }

                            // 主题色选择 (仅当动态取色关闭时显示)
                            androidx.compose.animation.AnimatedVisibility(
                                visible = showThemeColorPicker,
                                enter =   androidx.compose.animation.expandVertically() +   androidx.compose.animation.fadeIn(),
                                exit =   androidx.compose.animation.shrinkVertically() +   androidx.compose.animation.fadeOut()
                            ) {
                                Column {
                                    AppPreferenceDivider()
                                    AppPreference(
                                        icon = rememberSettingsSemanticIcon(SettingsIconRole.THEME_COLOR_PICKER),
                                        title = context.getString(R.string.appearance_theme_color_title, selectedThemeColorName),
                                        subtitle = if (themeColorPaletteExpanded) {
                                            context.getString(R.string.appearance_theme_color_palette_collapse, state.md3CustomColorHex)
                                        } else {
                                            context.getString(R.string.appearance_theme_color_palette_expand, state.md3CustomColorHex)
                                        },
                                        value = context.getString(if (themeColorPaletteExpanded) R.string.appearance_collapse else R.string.appearance_expand),
                                        onClick = { themeColorPaletteExpanded = !themeColorPaletteExpanded },
                                        iconTint = AppContentColors.accent(),
                                    )

                                    AnimatedVisibility(
                                        visible = themeColorPaletteExpanded,
                                        enter = expandVertically() + fadeIn(),
                                        exit = shrinkVertically() + fadeOut(),
                                    ) {
                                        Column(modifier = Modifier.padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 16.dp)) {

                                    // 预设色板每格的三色预览：跟随当前色彩风格 / 色彩标准与明暗，
                                    // 展开时整组算一次，网格滚动不重复生成方案。
                                    val palettePreviewIsDark =
                                        resolveColorSchemeIsDark(MaterialTheme.colorScheme)
                                    val presetSwatches = rememberThemePresetPaletteSwatches(
                                        seedColors = displayedThemeColors,
                                        isDark = palettePreviewIsDark,
                                        paletteStyle = state.colorStyle,
                                        colorSpec = effectiveColorSpec,
                                        colorContrast = state.colorContrast,
                                        seedPaletteStyle = state.seedPaletteStyle,
                                        configuration = palettePreviewConfiguration.copy(
                                            source = Md3ColorSource.CUSTOM, syncControlAccentToSeed = true,
                                        ),
                                    )

                                    //  [Redesign] Theme Color Grid - Strict 2 Rows x 5 Columns
                                    val spacing = 12.dp

                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(16.dp) // 增加行间距以容纳文字
                                    ) {
                                        displayedThemeColors.chunked(5).forEach { rowColors ->
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(spacing)
                                            ) {
                                                rowColors.forEach { color ->
                                                    val index = displayedThemeColors.indexOf(color)
                                                    val isSelected = selectedCustomThemeColor == color

                                                    Column(
                                                        modifier = Modifier.weight(1f),
                                                        horizontalAlignment = Alignment.CenterHorizontally
                                                    ) {
                                                        // 选中状态动画
                                                        val scale by androidx.compose.animation.core.animateFloatAsState(
                                                            targetValue = if (isSelected) 1.1f else 1.0f,
                                                            label = "scale",
                                                            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy)
                                                        )

                                                        // 版式对齐 PiliPlus `common/widgets/color_palette.dart`：
                                                        // 圆角方形容器内放一个圆，圆内上半 primary、左下 tertiary、
                                                        // 右下 primaryContainer；选中时叠容器色圆盘 + primary 对勾。
                                                        val swatch = presetSwatches.getOrElse(index) {
                                                            // 预览数据缺失时退回种子色本身，避免色板出现空档。
                                                            ThemePresetPaletteSwatch(
                                                                primary = color,
                                                                tertiary = color,
                                                                primaryContainer = color
                                                            )
                                                        }

                                                        var swatchAnchor by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Unspecified) }
                                                        Box(
                                                            modifier = Modifier
                                                                .aspectRatio(1f) // Ensure square aspect ratio for perfect circles
                                                                .onGloballyPositioned { coordinates ->
                                                                    swatchAnchor = coordinates.boundsInWindow().center
                                                                }
                                                                .graphicsLayer {
                                                                    scaleX = scale
                                                                    scaleY = scale
                                                                }
                                                                .clip(AppShapes.container(ContainerLevel.Card))
                                                                .background(
                                                                    if (state.seedPaletteStyle.enabled) swatch.inverseOnSurface
                                                                    else AppSurfaceTokens.cardContainer()
                                                                )
                                                                .clickable {
                                                                    val commit = {
                                                                        if (state.seedPaletteStyle.enabled) {
                                                                            viewModel.applyMd3CustomColor(formatMd3CustomColorHex(color))
                                                                        } else {
                                                                            viewModel.setThemeColorIndex(index)
                                                                        }
                                                                    }
                                                                    val controller = themeSwitchTransitionController
                                                                    if (controller != null) {
                                                                        controller.runTransition(anchorInWindow = swatchAnchor, onCommit = commit)
                                                                    } else {
                                                                        commit()
                                                                    }
                                                                },
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            Box(
                                                                modifier = Modifier
                                                                    .fillMaxSize()
                                                                    .padding(6.dp) // 方形容器与圆饼之间的留白
                                                                    .clip(CircleShape)
                                                            ) {
                                                                Column(modifier = Modifier.fillMaxSize()) {
                                                                    Box(
                                                                        modifier = Modifier
                                                                            .fillMaxWidth()
                                                                            .weight(1f)
                                                                            .background(swatch.primary)
                                                                    )
                                                                    Row(
                                                                        modifier = Modifier
                                                                            .fillMaxWidth()
                                                                            .weight(1f)
                                                                    ) {
                                                                        Box(
                                                                            modifier = Modifier
                                                                                .fillMaxHeight()
                                                                                .weight(1f)
                                                                                .background(swatch.tertiary)
                                                                        )
                                                                        Box(
                                                                            modifier = Modifier
                                                                                .fillMaxHeight()
                                                                                .weight(1f)
                                                                                .background(swatch.primaryContainer)
                                                                        )
                                                                    }
                                                                }

                                                                androidx.compose.animation.AnimatedVisibility(
                                                                    visible = isSelected,
                                                                    modifier = Modifier.align(Alignment.Center),
                                                                    enter = androidx.compose.animation.fadeIn() + androidx.compose.animation.scaleIn(),
                                                                    exit = androidx.compose.animation.fadeOut() + androidx.compose.animation.scaleOut()
                                                                ) {
                                                                    Box(
                                                                        modifier = Modifier
                                                                            .size(23.dp)
                                                                            .background(
                                                                                if (state.seedPaletteStyle.enabled) swatch.surfaceContainer
                                                                                else AppSurfaceTokens.surfaceContainerHighest(),
                                                                                CircleShape
                                                                            ),
                                                                        contentAlignment = Alignment.Center
                                                                    ) {
                                                                        AppIcon(
                                                                            rememberSettingsVector(R.drawable.ph_check_24, R.drawable.ms_check_24),
                                                                            contentDescription = null,
                                                                            tint = swatch.primary,
                                                                            modifier = Modifier.size(12.dp)
                                                                        )
                                                                    }
                                                                }
                                                            }
                                                        }

                                                        // 颜色名称
                                                        Spacer(modifier = Modifier.height(8.dp))
                                                        AppText(
                                                            text = displayedThemeColorNames.getOrElse(index) { "" },
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = if (isSelected) AppContentColors.accent() else AppContentColors.secondaryText(),
                                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                                            maxLines = 1
                                                        )
                                                    }
                                                }

                                                // Fill empty spots if last row has fewer than 5 items
                                                if (rowColors.size < 5) {
                                                    repeat(5 - rowColors.size) {
                                                        Spacer(modifier = Modifier.weight(1f))
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                                }
                            }
                        }
                    }
                }
            }

            //  首页配色预览：不依赖颜色来源，始终展示当前主题的实际取色
            item(key = "appearance_theme_home_preview") {
                // 独立圆角分组之间保留外部间距，玻璃、MD3 与 Miuix 共用，避免两张卡片相贴。
                Box(modifier = Modifier.padding(top = 16.dp).entrance()) {
                    // 交给设置页分组承载：圆角、水平边距与容器色由 AppPreferenceGroup 统一决定。
                    AppPreferenceGroup {
                        ExpandableThemeHomePreview()
                    }
                }
            }
        }
        if (page == SettingsDetail.Text) {
            item(key = "appearance_text_size_title") {
                Box(modifier = Modifier.entrance()) {
                    AppPreferenceSectionTitle(context.getString(R.string.appearance_section_text_size))
                }
            }
            item(key = "appearance_text_size") {
                Box(modifier = Modifier.entrance()) {
                    AppPreferenceGroup {
                        Column {
                            SettingsItemAnchor("appearance.app_font_size_preset") {
                                SettingsSingleChoicePreference(
                                    icon = rememberSettingsSemanticIcon(SettingsIconRole.FONT_SIZE),
                                    title = context.getString(R.string.appearance_setting_font_size_title),
                                    subtitle = context.getString(R.string.appearance_font_size_summary),
                                    options = resolveAppFontSizeSegmentOptions().map { it.copy(label = context.getString(when (it.value) {
                                        AppFontSizePreset.SMALLEST -> R.string.appearance_font_size_smallest
                                        AppFontSizePreset.SMALLER -> R.string.appearance_font_size_smaller
                                        AppFontSizePreset.SMALL -> R.string.appearance_font_size_small
                                        AppFontSizePreset.DEFAULT -> R.string.appearance_font_size_default
                                        AppFontSizePreset.LARGE -> R.string.appearance_font_size_large
                                        AppFontSizePreset.LARGER -> R.string.appearance_font_size_larger
                                        AppFontSizePreset.EXTRA_LARGE -> R.string.appearance_font_size_extra_large
                                        AppFontSizePreset.EXTRA_EXTRA_LARGE -> R.string.appearance_font_size_extra_extra_large
                                        AppFontSizePreset.HUGE -> R.string.appearance_font_size_huge
                                    })) },
                                    selectedValue = state.appFontSizePreset,
                                    optionLeading = { value -> SettingsOptionPreviewThumb(SettingsOptionPreview.Typography(scale = value.multiplier)) },
                                    onSelectionChange = { preset ->
                                        viewModel.setAppFontSizePreset(preset)
                                    }
                                )
                            }

                            AppPreferenceDivider()

                            SettingsItemAnchor("appearance.app_font_weight_preset") {
                                SettingsSingleChoicePreference(
                                    icon = rememberSettingsSemanticIcon(SettingsIconRole.FONT_WEIGHT),
                                    title = context.getString(R.string.appearance_setting_font_weight_title),
                                    subtitle = context.getString(R.string.appearance_font_weight_summary),
                                    options = resolveAppFontWeightSegmentOptions().map { it.copy(label = context.getString(when (it.value) {
                                        AppFontWeightPreset.FOLLOW_THEME -> R.string.appearance_font_weight_follow
                                        AppFontWeightPreset.MEDIUM -> R.string.appearance_font_weight_medium
                                        AppFontWeightPreset.SEMI_BOLD -> R.string.appearance_font_weight_semibold
                                        AppFontWeightPreset.BOLD -> R.string.appearance_font_weight_bold
                                    })) },
                                    selectedValue = state.appFontWeightPreset,
                                    optionLeading = { value -> SettingsOptionPreviewThumb(SettingsOptionPreview.Typography(weight = value.fontWeight)) },
                                    onSelectionChange = { preset ->
                                        viewModel.setAppFontWeightPreset(preset)
                                    }
                                )
                            }

                            AppPreferenceDivider()

                            SettingsItemAnchor("appearance.app_line_height_preset") {
                                SettingsSingleChoicePreference(
                                    icon = rememberSettingsSemanticIcon(SettingsIconRole.DYNAMIC_PREVIEW_TEXT),
                                    title = context.getString(R.string.appearance_setting_line_height_title),
                                    subtitle = context.getString(R.string.appearance_line_height_summary),
                                    options = resolveAppLineHeightSegmentOptions().map { it.copy(label = context.getString(when (it.value) {
                                        AppLineHeightPreset.COMPACT -> R.string.appearance_line_height_compact
                                        AppLineHeightPreset.STANDARD -> R.string.appearance_line_height_standard
                                        AppLineHeightPreset.COMFORTABLE -> R.string.appearance_line_height_comfortable
                                        AppLineHeightPreset.RELAXED -> R.string.appearance_line_height_relaxed
                                    })) },
                                    selectedValue = state.appLineHeightPreset,
                                    onSelectionChange = { preset ->
                                        viewModel.setAppLineHeightPreset(preset)
                                    }
                                )
                            }

                            AppPreferenceDivider()

                            SettingsItemAnchor("appearance.app_reading_font_size_preset") {
                                SettingsSingleChoicePreference(
                                    icon = rememberSettingsSemanticIcon(SettingsIconRole.INTERACTION_COMMENT),
                                    title = context.getString(R.string.appearance_setting_reading_font_size_title),
                                    subtitle = context.getString(R.string.appearance_reading_font_size_summary),
                                    options = resolveAppReadingFontSizeSegmentOptions().map { it.copy(label = context.getString(when (it.value) {
                                        AppReadingFontSizePreset.FOLLOW_APP -> R.string.appearance_reading_font_size_follow
                                        AppReadingFontSizePreset.LARGE -> R.string.appearance_reading_font_size_large
                                        AppReadingFontSizePreset.LARGER -> R.string.appearance_reading_font_size_larger
                                        AppReadingFontSizePreset.EXTRA_LARGE -> R.string.appearance_reading_font_size_extra_large
                                    })) },
                                    selectedValue = state.appReadingFontSizePreset,
                                    optionLeading = { value -> SettingsOptionPreviewThumb(SettingsOptionPreview.Typography(scale = value.multiplier)) },
                                    onSelectionChange = { preset ->
                                        viewModel.setAppReadingFontSizePreset(preset)
                                    }
                                )
                            }

                            AppPreferenceDivider()
                                AppPreference(
                                    icon = rememberSettingsSemanticIcon(SettingsIconRole.FONT_FILE),
                                title = context.getString(R.string.appearance_font_file_title),
                                subtitle = if (state.appFontDisplayName.isBlank()) {
                                    context.getString(R.string.appearance_font_file_import_summary)
                                } else {
                                    context.getString(R.string.appearance_font_file_current_summary, state.appFontDisplayName)
                                },
                                value = context.getString(if (state.appFontDisplayName.isBlank()) R.string.appearance_font_default_value else R.string.appearance_font_change_value),
                                onClick = {
                                    pickFont()
                                },
                                iconTint = AppContentColors.secondaryText()
                            )

                            AnimatedVisibility(
                                visible = state.appFontFileName.isNotBlank(),
                                enter = expandVertically() + fadeIn(),
                                exit = shrinkVertically() + fadeOut()
                            ) {
                                Column {
                                    AppPreferenceDivider()
                                        AppPreference(
                                            icon = rememberSettingsSemanticIcon(SettingsIconRole.REPLAY_ONBOARDING),
                                        title = context.getString(R.string.appearance_font_reset_title),
                                        subtitle = context.getString(R.string.appearance_font_reset_summary),
                                        onClick = {
                                            val fileToDelete = state.appFontFileName
                                            viewModel.clearAppFontFile()
                                            scope.launch {
                                                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                                    deleteStoredAppFont(context, fileToDelete)
                                                }
                                            }
                                            AppStatusPillBus.showOrToast(context, context.getString(R.string.appearance_font_reset_toast))
                                        },
                                        iconTint = AppContentColors.secondaryText(),
                                        showChevron = false
                                    )
                                }
                            }

                            AppPreferenceDivider()

                            SettingsItemAnchor("appearance.app_ui_scale_preset") {
                                val currentScaleOption = resolveUnifiedDisplayScaleOption(
                                    uiScalePreset = state.appUiScalePreset,
                                    dpiOverridePercent = state.appDpiOverridePercent,
                                )
                                val scaleOptions = remember {
                                    UnifiedDisplayScaleOption.entries.map { option ->
                                        AppSegmentOption(option, option.label)
                                    }
                                }
                                SettingsSingleChoicePreference(
                                    icon = rememberSettingsSemanticIcon(SettingsIconRole.DISPLAY_SCALE),
                                    title = context.getString(R.string.appearance_setting_ui_scale_title),
                                    subtitle = resolveDisplayMetricsSummary(context, displayMetricsSnapshot),
                                    options = scaleOptions,
                                    selectedValue = currentScaleOption,
                                    optionLeading = { value ->
                                        SettingsOptionPreviewThumb(SettingsOptionPreview.Density(value.densityMultiplier))
                                    },
                                    onSelectionChange = { option ->
                                        viewModel.setAppUiScalePreset(option.uiScalePreset)
                                        viewModel.setAppDpiOverridePercent(option.dpiOverridePercent)
                                    },
                                )
                            }
                            AppPreferenceDivider()
                            SettingsTextCopyPreference()
                        }
                    }
                }
            }
        }
        if (page == SettingsDetail.Splash) {
            //  开屏与图标
            item(key = "appearance_splash_icon_title") {
                Box(modifier = Modifier.entrance()) {
                    AppPreferenceSectionTitle(context.getString(R.string.appearance_section_splash_icon))
                }
            }
            item(key = "appearance_splash_icon") {
                Box(modifier = Modifier.entrance()) {
                    AppPreferenceGroup {
                        val isSplashEnabled by remember(context) { com.android.purebilibili.core.store.SettingsManager.isSplashEnabled(context) }.collectAsStateWithLifecycle(initialValue = false)
                        val splashRandomEnabled by remember(context) { com.android.purebilibili.core.store.SettingsManager.getSplashRandomEnabled(context) }.collectAsStateWithLifecycle(initialValue = false)
                        val splashRandomPoolUris by remember(context) { com.android.purebilibili.core.store.SettingsManager.getSplashRandomPoolUris(context) }.collectAsStateWithLifecycle(initialValue = emptyList())
                        val splashIconAnimationEnabled by remember(context) { com.android.purebilibili.core.store.SettingsManager.getSplashIconAnimationEnabled(context) }.collectAsStateWithLifecycle(initialValue = true)
                        // 复用页面已订阅的开屏壁纸，列表项回收后不重新订阅和回退占位值。
                        val splashWallpaperUri = splashWallpaperFallbackUri
                        val hasSplashWallpaper = !splashWallpaperUri.isNullOrBlank()
                        val splashRandomPoolPreview = remember(splashRandomPoolUris) {
                            resolveSplashRandomPoolPreviewState(poolUris = splashRandomPoolUris)
                        }

                        // 图标设置
                        SettingsNavigationContainerOrigin(
                            target = com.android.purebilibili.navigation3.BiliPaiNavKey.IconSettings,
                            onClick = onNavigateToIconSettings,
                            last = false,
                        ) { source, navigate ->
                            AppPreference(
                                icon = rememberSettingsSemanticIcon(SettingsIconRole.APP_ICON),
                                title = context.getString(R.string.appearance_app_icon_title),
                                value = when(state.appIcon) {
                                    "Blue Snow Maid", stringResource(R.string.icon_blue_snow_maid), "icon_blue_snow_maid" -> context.getString(R.string.appearance_icon_blue_snow_maid)
                                    "icon_blue_snow_maid_announcement" -> context.getString(R.string.icon_blue_snow_maid_announcement)
                                    "Blue Snow Maid Front", stringResource(R.string.icon_blue_snow_maid_front), "icon_blue_snow_maid_front" -> context.getString(R.string.appearance_icon_blue_snow_maid_front)
                                    "BiliPai", "icon_bilipai" -> "BiliPai"
                                    "BiliPai Pink", "icon_bilipai_pink" -> context.getString(R.string.appearance_icon_bilipai_pink)
                                    "BiliPai White", "icon_bilipai_white" -> context.getString(R.string.appearance_icon_bilipai_white)
                                    "icon_bilipai_theme" -> context.getString(R.string.icon_bilipai_theme)
                                    "BiliPai Monet", "icon_bilipai_monet" -> "BiliPai Monet"
                                    "3D", "icon_3d" -> context.getString(R.string.appearance_icon_3d)
                                    else -> context.getString(R.string.appearance_icon_blue_snow_maid)
                                },
                                contentModifier = source,
                                onClick = navigate,
                                iconTint = AppContentColors.secondaryText()
                            )
                        }

                        AppPreferenceDivider()

                        // 开关项
                        SettingsItemAnchor("appearance.is_splash_enabled") {
                            AppSwitchPreference(
                                icon = rememberSettingsSemanticIcon(SettingsIconRole.SPLASH_WALLPAPER),
                                title = context.getString(R.string.appearance_splash_enabled_title),
                                subtitle = context.getString(R.string.appearance_splash_enabled_summary),
                                checked = isSplashEnabled,
                                onCheckedChange = { viewModel.toggleSplashEnabled(it) },
                                iconTint = AppContentColors.secondaryText()
                            )
                        }

                        AppPreferenceDivider()
                        SettingsItemAnchor("appearance.splash_random_enabled") {
                            AppSwitchPreference(
                                icon = rememberSettingsSemanticIcon(SettingsIconRole.RANDOM_WALLPAPER),
                                title = context.getString(R.string.appearance_splash_random_title),
                                subtitle = context.getString(R.string.appearance_splash_random_summary),
                                checked = splashRandomEnabled,
                                onCheckedChange = { viewModel.toggleSplashRandomEnabled(it) },
                                iconTint = AppContentColors.secondaryText()
                            )
                        }

                        androidx.compose.animation.AnimatedVisibility(
                            visible = isSplashEnabled && splashRandomEnabled,
                            enter = androidx.compose.animation.expandVertically() + androidx.compose.animation.fadeIn(),
                            exit = androidx.compose.animation.shrinkVertically() + androidx.compose.animation.fadeOut()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AppText(
                                        text = context.getString(R.string.appearance_splash_random_pool_label),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = AppContentColors.primaryText()
                                    )
                                    Spacer(modifier = Modifier.weight(1f))
                                    AppText(
                                        text = context.getString(R.string.appearance_splash_count, splashRandomPoolPreview.totalCount),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = AppContentColors.link()
                                    )
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                if (splashRandomPoolPreview.previewUris.isEmpty()) {
                                    AppText(
                                        text = context.getString(R.string.appearance_splash_no_visible),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = AppContentColors.secondaryText()
                                    )
                                } else {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        splashRandomPoolPreview.previewUris.forEach { previewUri ->
                                            PageAwareAsyncImage(
                                                model = coil3.request.ImageRequest.Builder(context)
                                                    .data(previewUri)
                                                    .crossfade(true)
                                                    .build(),
                                                contentDescription = null,
                                                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                                modifier = Modifier
                                                    .size(width = 42.dp, height = 72.dp)
                                                    .clip(AppShapes.container(ContainerLevel.Field))
                                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                            )
                                        }
                                    }
                                    if (splashRandomPoolPreview.totalCount > splashRandomPoolPreview.previewUris.size) {
                                        Spacer(modifier = Modifier.height(6.dp))
                                        AppText(
                                            text = context.getString(R.string.appearance_splash_remaining_count, splashRandomPoolPreview.totalCount - splashRandomPoolPreview.previewUris.size),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = AppContentColors.secondaryText()
                                        )
                                    }
                                }
                            }
                        }

                        AppPreferenceDivider()
                        SettingsItemAnchor("appearance.splash_icon_animation_enabled") {
                            AppSwitchPreference(
                                icon = rememberSettingsSemanticIcon(SettingsIconRole.SPLASH_ICON_ANIMATION),
                                title = context.getString(R.string.appearance_splash_animation_title),
                                subtitle = context.getString(R.string.appearance_splash_animation_summary),
                                checked = splashIconAnimationEnabled,
                                onCheckedChange = { viewModel.toggleSplashIconAnimationEnabled(it) },
                                iconTint = AppContentColors.secondaryText()
                            )
                        }

                        // 当开启时，显示选择壁纸入口
                        androidx.compose.animation.AnimatedVisibility(
                            visible = isSplashEnabled,
                            enter = androidx.compose.animation.expandVertically() + androidx.compose.animation.fadeIn(),
                            exit = androidx.compose.animation.shrinkVertically() + androidx.compose.animation.fadeOut()
                        ) {
                            Column {
                                AppPreferenceDivider()

                                var showWallpaperPicker by remember { mutableStateOf(false) }

                                // 选择壁纸按钮
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { showWallpaperPicker = true }
                                        .padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // 壁纸缩略图预览
                                    Box(
                                        modifier = Modifier
                                            .size(60.dp)
                                            .clip(AppShapes.container(ContainerLevel.Field))
                                            .background(MaterialTheme.colorScheme.surfaceVariant)
                                    ) {
                                        if (hasSplashWallpaper) {
                                            PageAwareAsyncImage(
                                                model = coil3.request.ImageRequest.Builder(context)
                                                    .data(splashWallpaperUri)
                                                    .crossfade(true)
                                                    .build(),
                                                contentDescription = null,
                                                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        } else {
                                            Box(
                                                modifier = Modifier.fillMaxSize(),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                AppIcon(
                                                    rememberSettingsVector(R.drawable.ph_image_24, R.drawable.ms_photo_24),
                                                    contentDescription = null,
                                                    tint = AppContentColors.secondaryText(),
                                                    modifier = Modifier.size(24.dp)
                                                )
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.width(16.dp))

                                    Column(modifier = Modifier.weight(1f)) {
                                        AppText(
                                            text = context.getString(R.string.appearance_splash_choose_wallpaper),
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = AppContentColors.primaryText()
                                        )
                                        AppText(
                                            text = context.getString(if (hasSplashWallpaper) R.string.appearance_splash_wallpaper_set_summary else R.string.appearance_splash_wallpaper_empty_summary),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = AppContentColors.secondaryText()
                                        )
                                    }

                                    AppIcon(
                                        rememberSettingsVector(R.drawable.ph_caret_right_24, R.drawable.ms_keyboard_arrow_right_24),
                                        contentDescription = null,
                                        tint = AppContentColors.secondaryText().copy(alpha = 0.5f),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }

                                // 壁纸选择 Sheet
                                if (showWallpaperPicker) {
                                    com.android.purebilibili.feature.profile.SplashWallpaperPickerSheet(
                                        onDismiss = { showWallpaperPicker = false }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        if (page == null && contentMode == AppearanceSettingsContentMode.HOME) {
            //  首页与列表
            item(key = "home_list_title") {
                Box(modifier = Modifier.entrance()) {
                    AppPreferenceSectionTitle(context.getString(R.string.home_settings_section_list))
                }
            }
            item(key = "home_mode", contentType = "settings_preference_group") {
                AppPreferenceGroup(modifier = Modifier.padding(bottom = 16.dp)) {
                    val displayMode = homeConfiguration.displayMode
                    val currentDisplayMode = DisplayMode.entries
                        .firstOrNull { it.value == displayMode }
                    SettingsSingleChoicePreference(
                        title = context.getString(R.string.home_settings_display_style_title),
                        subtitle = context.getString(when (currentDisplayMode) {
                            DisplayMode.DoubleGrid -> R.string.home_settings_display_mode_grid_desc
                            DisplayMode.SingleColumn -> R.string.home_settings_display_mode_single_desc
                            null -> R.string.home_settings_display_style_summary
                        }),
                        options = DisplayMode.entries.map { mode ->
                            AppSegmentOption(mode.value, context.getString(when (mode) {
                                DisplayMode.DoubleGrid -> R.string.home_settings_display_mode_grid
                                DisplayMode.SingleColumn -> R.string.home_settings_display_mode_single
                            }))
                        },
                        selectedValue = displayMode,
                        optionLeading = { value ->
                            val sample = resolveHomePreviewLayout(
                                homeConfiguration.copy(displayMode = value), previewWindow.resolve(windowSizeClass),
                                com.android.purebilibili.core.ui.isMiuixNonGlassEnabled(),
                            )
                            SettingsOptionPreviewThumb(SettingsOptionPreview.Feed(sample.columns, sample.horizontal))
                        },
                        icon = rememberSettingsSemanticIcon(SettingsIconRole.HOME_FEED),
                        iconTint = displayModeTint,
                        onSelectionChange = viewModel::setDisplayMode,
                    )
                    SettingsDetailRows(navigation.links, navigation.open, hasLeadingRow = true) { detail ->
                        when (detail) {
                            SettingsDetail.Layout -> context.getString(
                                R.string.home_settings_grid_columns_count,
                                resolveHomePreviewLayout(
                                    homeConfiguration, previewWindow.resolve(windowSizeClass), nativeMiuix = false,
                                ).columns,
                            )
                            SettingsDetail.Cards -> homeFeedCardStyle.label
                            else -> null
                        }
                    }
                }
            }
        }
        if (page == SettingsDetail.Layout) {
            item(key = "home_list", contentType = "settings_preference_group") {
                AppPreferenceGroup {
                    if (!pinPreview) {
                        HomeCardSettingsPreview(homeConfiguration, showOnlineCount, previewWindow, previewWallpaper) { previewWindow = it }
                        AppPreferenceDivider()
                    }
                    if (homeConfiguration.displayMode == DisplayMode.SingleColumn.value) {
                        AppText(
                            text = stringResource(R.string.home_sample_story_hint),
                            modifier = Modifier.padding(16.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = AppContentColors.secondaryText(),
                        )
                        AppPreferenceDivider()
                    }
                    SettingsItemAnchor("appearance.single_column_card_style") {
                        val singleColumnCardStyle = homeConfiguration.singleColumnCardStyle
                        SettingsSingleChoicePreference(
                            icon = rememberSettingsSemanticIcon(SettingsIconRole.SINGLE_COLUMN_CARD_STYLE),
                            title = context.getString(R.string.home_settings_single_column_style_title),
                            subtitle = if (homeConfiguration.displayMode == DisplayMode.SingleColumn.value) {
                                context.getString(R.string.home_sample_horizontal_hint)
                            } else context.getString(when (singleColumnCardStyle) {
                                SingleColumnCardStyle.HORIZONTAL -> R.string.home_settings_single_column_style_horizontal_desc
                                SingleColumnCardStyle.LARGE_COVER -> R.string.home_settings_single_column_style_large_cover_desc
                            }),
                            options = SingleColumnCardStyle.entries.map { style ->
                                AppSegmentOption(style, context.getString(when (style) {
                                    SingleColumnCardStyle.HORIZONTAL -> R.string.home_settings_single_column_style_horizontal
                                    SingleColumnCardStyle.LARGE_COVER -> R.string.home_settings_single_column_style_large_cover
                                }))
                            },
                            selectedValue = singleColumnCardStyle,
                            optionLeading = { value ->
                                SettingsOptionPreviewThumb(SettingsOptionPreview.Feed(
                                    columns = 1,
                                    horizontalCards = value == SingleColumnCardStyle.HORIZONTAL,
                                ))
                            },
                            onSelectionChange = { style ->
                                scope.launch { SettingsManager.setSingleColumnCardStyle(context, style) }
                            },
                        )
                    }
                    AppPreferenceDivider(modifier = Modifier.padding(start = 16.dp))
                    SettingsItemAnchor(com.android.purebilibili.feature.settings.GRID_CUSTOMIZATION_SETTING_ID) {
                        AppSwitchPreference(
                            icon = rememberSettingsSemanticIcon(SettingsIconRole.GRID_COLUMNS),
                            title = com.android.purebilibili.feature.settings.settingItemTitle(com.android.purebilibili.feature.settings.GRID_CUSTOMIZATION_SETTING_ID, context),
                            subtitle = context.getString(R.string.home_settings_grid_customization_summary),
                            checked = homeConfiguration.gridColumnCustomizationEnabled,
                            onCheckedChange = { scope.launch { SettingsManager.setGridColumnCustomizationEnabled(context, it) } },
                        )
                    }
                    AppPreferenceDivider(modifier = Modifier.padding(start = 16.dp))
                    SettingsItemAnchor("appearance.pinch_to_change_grid_columns_enabled") {
                        AppSwitchPreference(
                            icon = rememberSettingsSemanticIcon(SettingsIconRole.PINCH_GRID_COLUMNS),
                            title = com.android.purebilibili.feature.settings.settingItemTitle("appearance.pinch_to_change_grid_columns_enabled", context),
                            subtitle = context.getString(R.string.home_settings_pinch_columns_summary),
                            checked = pinchToChangeGridColumnsEnabled,
                            enabled = homeConfiguration.gridColumnCustomizationEnabled,
                            onCheckedChange = { scope.launch { SettingsManager.setPinchToChangeGridColumnsEnabled(context, it) } },
                        )
                    }
                    AppPreferenceDivider(modifier = Modifier.padding(start = 16.dp))
                    SettingsItemAnchor(com.android.purebilibili.feature.settings.GRID_SHARE_SETTING_ID) {
                        AppSwitchPreference(
                            icon = rememberSettingsSemanticIcon(SettingsIconRole.GRID_SHARE_COLUMNS),
                            title = com.android.purebilibili.feature.settings.settingItemTitle(com.android.purebilibili.feature.settings.GRID_SHARE_SETTING_ID, context),
                            subtitle = context.getString(R.string.home_settings_grid_share_summary),
                            checked = homeConfiguration.gridColumnsSharedAcrossPages,
                            enabled = homeConfiguration.gridColumnCustomizationEnabled,
                            onCheckedChange = { scope.launch { SettingsManager.setGridColumnsSharedAcrossPages(context, it) } },
                        )
                    }
                    AppPreferenceDivider(modifier = Modifier.padding(start = 16.dp))
                    SettingsItemAnchor(com.android.purebilibili.feature.settings.GRID_COMPACT_SETTING_ID) {
                        SettingsSingleChoicePreference(
                            icon = rememberSettingsSemanticIcon(SettingsIconRole.COMPACT_GRID_COLUMNS),
                            title = com.android.purebilibili.feature.settings.settingItemTitle(com.android.purebilibili.feature.settings.GRID_COMPACT_SETTING_ID, context),
                            subtitle = context.getString(R.string.home_settings_grid_default_summary),
                            enabled = homeConfiguration.gridColumnCustomizationEnabled,
                            options = (0..4).map { count ->
                                AppSegmentOption(
                                    value = count,
                                    label = if (count == 0) context.getString(R.string.home_settings_grid_columns_auto)
                                    else context.getString(R.string.home_settings_grid_columns_count, count),
                                )
                            },
                            selectedValue = homeConfiguration.gridColumnCountCompact,
                            optionLeading = { value -> SettingsOptionPreviewThumb(SettingsOptionPreview.Feed(columns = value)) },
                            onSelectionChange = { count ->
                                scope.launch { SettingsManager.setGridColumnCountCompact(context, count) }
                                previewWindow = PreviewWindow.Compact.forEditing(windowSizeClass)
                            },
                        )
                    }
                    AppPreferenceDivider(modifier = Modifier.padding(start = 16.dp))
                    SettingsItemAnchor(com.android.purebilibili.feature.settings.GRID_WIDE_PORTRAIT_SETTING_ID) {
                        SettingsSingleChoicePreference(
                            icon = rememberSettingsSemanticIcon(SettingsIconRole.WIDE_PORTRAIT_GRID_COLUMNS),
                            title = com.android.purebilibili.feature.settings.settingItemTitle(com.android.purebilibili.feature.settings.GRID_WIDE_PORTRAIT_SETTING_ID, context),
                            subtitle = context.getString(R.string.home_settings_grid_wide_portrait_summary),
                            enabled = homeConfiguration.gridColumnCustomizationEnabled,
                            options = (0..7).map { count ->
                                AppSegmentOption(
                                    value = count,
                                    label = if (count == 0) context.getString(R.string.home_settings_grid_columns_auto)
                                    else context.getString(R.string.home_settings_grid_columns_count, count),
                                )
                            },
                            selectedValue = homeConfiguration.gridColumnCountWidePortrait,
                            optionLeading = { value -> SettingsOptionPreviewThumb(SettingsOptionPreview.Feed(columns = value)) },
                            onSelectionChange = { count ->
                                scope.launch { SettingsManager.setGridColumnCountWidePortrait(context, count) }
                                previewWindow = PreviewWindow.Portrait.forEditing(windowSizeClass)
                            },
                        )
                    }
                    AppPreferenceDivider(modifier = Modifier.padding(start = 16.dp))
                    SettingsItemAnchor("appearance.grid_column_count") {
                        SettingsSingleChoicePreference(
                            icon = rememberSettingsSemanticIcon(SettingsIconRole.WIDE_GRID_COLUMNS),
                            title = com.android.purebilibili.feature.settings.settingItemTitle("appearance.grid_column_count", context),
                            subtitle = context.getString(R.string.home_settings_grid_wide_landscape_summary),
                            enabled = homeConfiguration.gridColumnCustomizationEnabled,
                            options = (0..7).map { count ->
                                AppSegmentOption(
                                    value = count,
                                    label = if (count == 0) context.getString(R.string.home_settings_grid_columns_auto)
                                    else context.getString(R.string.home_settings_grid_columns_count, count),
                                )
                            },
                            selectedValue = homeConfiguration.gridColumnCount,
                            optionLeading = { value -> SettingsOptionPreviewThumb(SettingsOptionPreview.Feed(columns = value)) },
                            onSelectionChange = { count ->
                                scope.launch { SettingsManager.setGridColumnCount(context, count) }
                                previewWindow = PreviewWindow.Landscape.forEditing(windowSizeClass)
                            },
                        )
                    }
                    if (isTablet && homeConfiguration.displayMode == 0) {
                        AppPreferenceDivider(modifier = Modifier.padding(start = 16.dp))
                        SettingsItemAnchor("appearance.home_feed_card_width_preset") {
                            SettingsSingleChoicePreference(
                                icon = rememberSettingsSemanticIcon(SettingsIconRole.HOME_CARD_WIDTH),
                                title = context.getString(R.string.home_settings_card_width_title),
                                subtitle = if (homeConfiguration.gridColumnCustomizationEnabled && homeConfiguration.effectiveGridColumnCountForWindow(windowSizeClass) > 0) {
                                    context.getString(R.string.home_settings_card_width_current, homeConfiguration.effectiveGridColumnCountForWindow(windowSizeClass))
                                } else {
                                    context.getString(R.string.home_settings_card_width_auto)
                                },
                                options = resolveHomeFeedCardWidthPresetSegmentOptions().map { option ->
                                    option.copy(label = context.getString(when (option.value) {
                                        HomeFeedCardWidthPreset.AUTO -> R.string.home_settings_card_width_auto_option
                                        HomeFeedCardWidthPreset.COMPACT -> R.string.home_settings_card_width_compact
                                        HomeFeedCardWidthPreset.BALANCED -> R.string.home_settings_card_width_balanced
                                        HomeFeedCardWidthPreset.WIDE -> R.string.home_settings_card_width_wide
                                        HomeFeedCardWidthPreset.ULTRA_WIDE -> R.string.home_settings_card_width_ultra_wide
                                    }))
                                },
                                selectedValue = homeConfiguration.homeFeedCardWidthPreset,
                                onSelectionChange = viewModel::setHomeFeedCardWidthPreset,
                            )
                        }
                    }
                }
            }
        }
        if (page == SettingsDetail.Cards) {
            item(key = HOME_LIST_CARD_ITEMS, contentType = "settings_preference_group") {
                AppPreferenceGroup {
                    if (!pinPreview) {
                        HomeCardSettingsPreview(homeConfiguration, showOnlineCount, previewWindow, previewWallpaper) { previewWindow = it }
                        AppPreferenceDivider()
                    }
                    SettingsItemAnchor("appearance.full_video_card_content_visible") {
                        AppSwitchPreference(
                            icon = rememberSettingsSemanticIcon(SettingsIconRole.FULL_VIDEO_CARD_CONTENT),
                            title = context.getString(R.string.home_settings_full_card_title),
                            subtitle = context.getString(
                                if (fullVideoCardContentVisible) R.string.home_settings_full_card_on
                                else R.string.home_settings_full_card_off,
                            ),
                            checked = fullVideoCardContentVisible,
                            onCheckedChange = {
                                scope.launch {
                                    SettingsManager.setFullVideoCardContentVisible(context, it)
                                }
                            },
                            iconTint = AppContentColors.secondaryText()
                        )
                    }

                    AppPreferenceDivider(modifier = Modifier.padding(start = 16.dp))
                    SettingsItemAnchor("appearance.home_feed_card_style") {
                        SettingsSingleChoicePreference(
                            icon = rememberSettingsSemanticIcon(SettingsIconRole.CARD_COVER_RATIO),
                            title = context.getString(R.string.home_settings_card_ratio_title),
                            subtitle = context.getString(when (homeFeedCardStyle) {
                                HomeFeedCardStyle.CURRENT -> R.string.home_settings_card_ratio_current
                                HomeFeedCardStyle.OFFICIAL -> R.string.home_settings_card_ratio_official
                                HomeFeedCardStyle.BILIPAI -> R.string.home_settings_card_ratio_bilipai
                            }) + context.getString(R.string.home_settings_card_ratio_global_scope),
                            options = HomeFeedCardStyle.displayOrder.map {
                                AppSegmentOption(it, context.getString(when (it) {
                                    HomeFeedCardStyle.CURRENT -> R.string.appearance_home_card_ratio_current_label
                                    HomeFeedCardStyle.OFFICIAL -> R.string.appearance_home_card_ratio_official_label
                                    HomeFeedCardStyle.BILIPAI -> R.string.appearance_home_card_ratio_bilipai_label
                                }))
                            },
                            selectedValue = homeFeedCardStyle,
                            onSelectionChange = {
                                scope.launch {
                                    SettingsManager.setHomeFeedCardStyle(context, it)
                                }
                            }
                        )
                    }

                    AppPreferenceDivider(modifier = Modifier.padding(start = 16.dp))
                    SettingsItemAnchor("appearance.compact_video_stats_on_cover") {
                        AppSwitchPreference(
                            icon = rememberSettingsSemanticIcon(SettingsIconRole.HOME_CARD_STATS_COMPACT),
                            title = settingItemTitle("appearance.compact_video_stats_on_cover"),
                            subtitle = if (compactVideoStatsOnCover) {
                                context.getString(R.string.appearance_home_compact_stats_on)
                            } else {
                                context.getString(R.string.appearance_home_compact_stats_off)
                            },
                            checked = compactVideoStatsOnCover,
                            onCheckedChange = {
                                scope.launch {
                                    SettingsManager.setCompactVideoStatsOnCover(context, it)
                                }
                            },
                            iconTint = AppContentColors.secondaryText()
                        )
                    }

                    AppPreferenceDivider(modifier = Modifier.padding(start = 16.dp))
                    SettingsItemAnchor("appearance.home_duration_style") {
                        SettingsSingleChoicePreference(
                            icon = rememberSettingsSemanticIcon(SettingsIconRole.VIDEO_DURATION_BADGES),
                            title = settingItemTitle("appearance.home_duration_style"),
                            subtitle = context.getString(R.string.appearance_home_duration_subtitle),
                            options = HomeDurationStyle.entries.map {
                                AppSegmentOption(it, context.getString(when (it) {
                                    HomeDurationStyle.OUTSIDE_COVER -> R.string.appearance_home_duration_outside
                                    HomeDurationStyle.OVERLAY_TEXT_ONLY -> R.string.appearance_home_duration_overlay
                                    HomeDurationStyle.HIDDEN -> R.string.appearance_home_duration_hidden
                                }))
                            },
                            selectedValue = homeDurationStyle,
                            onSelectionChange = {
                                scope.launch {
                                    SettingsManager.setHomeDurationStyle(context, it)
                                }
                            }
                        )
                    }

                    AppPreferenceDivider(modifier = Modifier.padding(start = 16.dp))
                    SettingsItemAnchor("appearance.home_publish_time_visible") {
                        AppSwitchPreference(
                            icon = rememberSettingsSemanticIcon(SettingsIconRole.TIME_STATUS),
                            title = settingItemTitle("appearance.home_publish_time_visible"),
                            subtitle = if (homePublishTimeVisible) {
                                context.getString(R.string.appearance_home_publish_on)
                            } else {
                                context.getString(R.string.appearance_home_publish_off)
                            },
                            checked = homePublishTimeVisible,
                            onCheckedChange = {
                                scope.launch {
                                    SettingsManager.setHomePublishTimeVisible(context, it)
                                }
                            },
                            iconTint = AppContentColors.secondaryText()
                        )
                    }

                    AppPreferenceDivider(modifier = Modifier.padding(start = 16.dp))
                    SettingsItemAnchor("appearance.home_up_avatars_visible") {
                        AppSwitchPreference(
                            icon = rememberSettingsSemanticIcon(SettingsIconRole.HOME_UP_AVATAR),
                            title = settingItemTitle("appearance.home_up_avatars_visible"),
                            subtitle = if (homeUpAvatarsVisible) {
                                context.getString(R.string.appearance_home_avatars_on)
                            } else {
                                context.getString(R.string.appearance_home_avatars_off)
                            },
                            checked = homeUpAvatarsVisible,
                            onCheckedChange = {
                                scope.launch {
                                    SettingsManager.setHomeUpAvatarsVisible(context, it)
                                }
                            },
                            iconTint = AppContentColors.secondaryText()
                        )
                    }

                    AppPreferenceDivider(modifier = Modifier.padding(start = 16.dp))
                    SettingsItemAnchor("appearance.home_up_badges_visible") {
                        AppSwitchPreference(
                            icon = rememberSettingsSemanticIcon(SettingsIconRole.HOME_UP_BADGES),
                            title = settingItemTitle("appearance.home_up_badges_visible"),
                            subtitle = if (homeUpBadgesVisible) {
                                context.getString(R.string.appearance_home_badges_on)
                            } else {
                                context.getString(R.string.appearance_home_badges_off)
                            },
                            checked = homeUpBadgesVisible,
                            onCheckedChange = {
                                scope.launch {
                                    SettingsManager.setHomeUpBadgesVisible(context, it)
                                }
                            },
                            iconTint = AppContentColors.secondaryText()
                        )
                    }

                    AppPreferenceDivider(modifier = Modifier.padding(start = 16.dp))
                    SettingsItemAnchor("appearance.show_online_count") {
                        AppSwitchPreference(
                            icon = rememberSettingsSemanticIcon(SettingsIconRole.HOME_ONLINE_COUNT),
                            title = settingItemTitle("appearance.show_online_count"),
                            subtitle = if (showOnlineCount) {
                                context.getString(R.string.appearance_home_online_on)
                            } else {
                                context.getString(R.string.appearance_home_online_off)
                            },
                            checked = showOnlineCount,
                            onCheckedChange = {
                                scope.launch {
                                    SettingsManager.setShowCardOnlineCount(context, it)
                                }
                            },
                            iconTint = AppContentColors.secondaryText()
                        )
                    }
                }
            }
        }
        if (page == SettingsDetail.Refresh) {
            item(key = HOME_LIST_REFRESH_ITEMS, contentType = "settings_preference_group") {
                AppPreferenceGroup {
                    com.android.purebilibili.feature.settings.RecommendRetentionPreference()
                    AppPreferenceDivider(modifier = Modifier.padding(start = 16.dp))
                    com.android.purebilibili.feature.settings.HomeBackgroundAutoRefreshPreference()
                    AppPreferenceDivider(modifier = Modifier.padding(start = 16.dp))
                    SettingsItemAnchor("appearance.home_refresh_count") {
                        AppSliderDialogPreference(
                            icon = rememberSettingsSemanticIcon(SettingsIconRole.REFRESH_COUNT),
                            title = settingItemTitle("appearance.home_refresh_count"),
                            subtitle = stringResource(
                                R.string.home_settings_refresh_count_summary,
                                homeConfiguration.homeRefreshCount,
                            ),
                            value = homeConfiguration.homeRefreshCount.toFloat(),
                            onValueChange = { value ->
                                scope.launch {
                                    SettingsManager.setHomeRefreshCount(context, value.roundToInt())
                                }
                            },
                            valueRange = MIN_HOME_REFRESH_COUNT.toFloat()..MAX_HOME_REFRESH_COUNT.toFloat(),
                            steps = (MAX_HOME_REFRESH_COUNT - MIN_HOME_REFRESH_COUNT - 1).coerceAtLeast(0),
                            valueFormatter = { value ->
                                context.getString(
                                    R.string.home_settings_refresh_count_value,
                                    value.roundToInt(),
                                )
                            },
                        )
                    }
                    AppPreferenceDivider(modifier = Modifier.padding(start = 16.dp))
                    SettingsItemAnchor("appearance.home_refresh_tip_visible") {
                        AppSwitchPreference(
                            icon = rememberSettingsSemanticIcon(SettingsIconRole.HOME_REFRESH_TIP),
                            title = settingItemTitle("appearance.home_refresh_tip_visible"),
                            subtitle = if (homeRefreshTipVisible) {
                                context.getString(R.string.appearance_home_refresh_tip_on)
                            } else {
                                context.getString(R.string.appearance_home_refresh_tip_off)
                            },
                            checked = homeRefreshTipVisible,
                            onCheckedChange = {
                                scope.launch {
                                    SettingsManager.setHomeRefreshTipVisible(context, it)
                                }
                            },
                            iconTint = AppContentColors.secondaryText()
                        )
                    }

                    AppPreferenceDivider(modifier = Modifier.padding(start = 16.dp))
                    SettingsItemAnchor("appearance.refresh_locator_button_visible") {
                        AppSwitchPreference(
                            icon = rememberSettingsSemanticIcon(SettingsIconRole.REFRESH_LOCATOR_BUTTON),
                            title = settingItemTitle("appearance.refresh_locator_button_visible", context),
                            subtitle = context.getString(R.string.appearance_refresh_locator_button_description),
                            checked = homeConfiguration.refreshLocatorButtonVisible,
                            onCheckedChange = { visible ->
                                scope.launch { SettingsManager.setRefreshLocatorButtonVisible(context, visible) }
                            },
                            iconTint = AppContentColors.secondaryText(),
                        )
                    }

                    AppPreferenceDivider(modifier = Modifier.padding(start = 16.dp))
                    SettingsItemAnchor("appearance.refresh_locator_duration") {
                        SettingsSingleChoicePreference(
                            icon = rememberSettingsSemanticIcon(SettingsIconRole.REFRESH_LOCATOR_DURATION),
                            title = settingItemTitle("appearance.refresh_locator_duration"),
                            subtitle = stringResource(R.string.home_settings_refresh_locator_duration_summary),
                            options = listOf(3, 5, 10, 30, 60, 0).map {
                                AppSegmentOption(
                                    it,
                                    if (it == 0) {
                                        stringResource(R.string.home_settings_refresh_locator_never)
                                    } else {
                                        stringResource(R.string.home_settings_refresh_locator_seconds, it)
                                    },
                                )
                            },
                            selectedValue = homeConfiguration.refreshLocatorDurationSeconds,
                            enabled = homeConfiguration.refreshLocatorButtonVisible,
                            onSelectionChange = { seconds ->
                                scope.launch {
                                    SettingsManager.setRefreshLocatorDurationSeconds(context, seconds)
                                }
                            },
                        )
                    }

                    AppPreferenceDivider(modifier = Modifier.padding(start = 16.dp))
                    SettingsItemAnchor("appearance.home_refresh_undo_visible") {
                        AppSwitchPreference(
                            icon = rememberSettingsSemanticIcon(SettingsIconRole.HOME_REFRESH_UNDO),
                            title = settingItemTitle("appearance.home_refresh_undo_visible"),
                            subtitle = context.getString(R.string.appearance_home_refresh_undo),
                            checked = homeRefreshUndoVisible,
                            onCheckedChange = { enabled ->
                                scope.launch {
                                    SettingsManager.setHomeRefreshUndoVisible(context, enabled)
                                }
                            },
                            iconTint = AppContentColors.secondaryText()
                        )
                    }


                }
            }
        }
        if (page == SettingsDetail.Wallpaper) {
            //  首页壁纸与氛围
            item(key = "home_wallpaper_title") {
                Box(modifier = Modifier.entrance()) {
                    AppPreferenceSectionTitle(context.getString(R.string.appearance_home_wallpaper_section))
                }
            }
            item(key = "home_wallpaper") {
                Box(modifier = Modifier.entrance()) {
                    AppPreferenceGroup {
                        if (!pinPreview) {
                            HomeCardSettingsPreview(previewHomeConfiguration, showOnlineCount, previewWindow, previewWallpaper) { previewWindow = it }
                            AppPreferenceDivider()
                        }
                        var showHomeWallpaperPicker by remember { mutableStateOf(false) }
                        var showHomeDarkWallpaperPicker by remember { mutableStateOf(false) }
                        var editingWallpaper by remember {
                            mutableStateOf<com.android.purebilibili.core.store.home.HomeWallpaperSelection?>(null)
                        }
                        var editingWallpaperIsDark by remember { mutableStateOf(false) }
                        var editingWallpaperPreviewUri by remember { mutableStateOf("") }
                        var savingWallpaperTransform by remember { mutableStateOf(false) }
                        var wallpaperTransformError by remember { mutableStateOf<String?>(null) }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showHomeWallpaperPicker = true }
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(60.dp)
                                    .clip(AppShapes.container(ContainerLevel.Field))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                            ) {
                                if (resolvedHomeWallpaperUri.isNotBlank() && homeWallpaperIsStatic) {
                                    com.android.purebilibili.core.ui.wallpaper.WallpaperMedia(
                                        uri = resolvedHomeWallpaperUri,
                                        playbackEnabled = false,
                                        transformProvider = {
                                            if (wallpaperPreviewIsTablet)
                                                homeWallpaperSelection.tabletTransform else homeWallpaperSelection.mobileTransform
                                        },
                                        imageModel = coil3.request.ImageRequest.Builder(context)
                                            .data(resolvedHomeWallpaperUri)
                                            .crossfade(true)
                                            .build(),
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier.fillMaxSize(),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        AppIcon(
                                            rememberSettingsSemanticIcon(SettingsIconRole.HOME_WALLPAPER),
                                            contentDescription = null,
                                            tint = AppContentColors.secondaryText(),
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.width(16.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                AppText(
                                    text = context.getString(R.string.appearance_home_wallpaper_choose),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = AppContentColors.primaryText()
                                )
                                AppText(
                                    text = when {
                                        dedicatedHomeWallpaperUri == ALPINE_PAGE_WALLPAPER_URI ->
                                            context.getString(R.string.appearance_wallpaper_alpine_daylight)
                                        dedicatedHomeWallpaperUri.isNotBlank() -> context.getString(R.string.appearance_home_wallpaper_dedicated)
                                        homeWallpaperFollowsSplash -> context.getString(R.string.appearance_home_wallpaper_follows_splash)
                                        else -> context.getString(R.string.appearance_home_wallpaper_source)
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AppContentColors.secondaryText()
                                )
                            }

                            AppIcon(
                                rememberSettingsVector(R.drawable.ph_caret_right_24, R.drawable.ms_keyboard_arrow_right_24),
                                contentDescription = null,
                                tint = AppContentColors.secondaryText().copy(alpha = 0.5f),
                                modifier = Modifier.size(16.dp)
                            )
                        }

                        if (resolvedHomeWallpaperUri.isNotBlank()) {
                            AppTextButton(
                                onClick = {
                                    wallpaperTransformError = null
                                    editingWallpaperIsDark = false
                                    editingWallpaperPreviewUri = resolvedHomeWallpaperUri
                                    editingWallpaper = homeWallpaperSelection
                                },
                                modifier = Modifier.padding(horizontal = 8.dp),
                            ) { AppText(context.getString(R.string.appearance_home_wallpaper_transform)) }
                        }
                        AppPreferenceDivider(modifier = Modifier.padding(start = 16.dp))
                        com.android.purebilibili.feature.settings.HomeDarkWallpaperRow(
                            darkUri = homeWallpaperSelection.darkUri,
                            previewTransform = if (wallpaperPreviewIsTablet) {
                                homeWallpaperSelection.darkTabletTransform
                            } else {
                                homeWallpaperSelection.darkMobileTransform
                            },
                            onPick = { showHomeDarkWallpaperPicker = true },
                            onAdjust = {
                                wallpaperTransformError = null
                                editingWallpaperIsDark = true
                                editingWallpaperPreviewUri = homeWallpaperSelection.darkUri
                                editingWallpaper = homeWallpaperSelection
                            },
                            onClear = {
                                scope.launch {
                                    SettingsManager.clearHomeWallpaperDarkSelection(context)
                                }
                            },
                        )
                        editingWallpaper?.let { draft ->
                            com.android.purebilibili.feature.profile.HomeWallpaperAdjustmentSheet(
                                uri = editingWallpaperPreviewUri,
                                initialMobileTransform = if (editingWallpaperIsDark) draft.darkMobileTransform else draft.mobileTransform,
                                initialTabletTransform = if (editingWallpaperIsDark) draft.darkTabletTransform else draft.tabletTransform,
                                effectMode = homeWallpaperEffectMode,
                                customBlurRadiusDp = previewHomeConfiguration.homeWallpaperCustomBlurDp,
                                customDimPercent = previewHomeConfiguration.homeWallpaperDimPercent,
                                saving = savingWallpaperTransform,
                                saveError = wallpaperTransformError,
                                onDismiss = { editingWallpaper = null },
                                onSave = { mobile, tablet ->
                                    if (!savingWallpaperTransform) {
                                        savingWallpaperTransform = true
                                        wallpaperTransformError = null
                                        scope.launch {
                                            try {
                                                if (editingWallpaperIsDark) {
                                                    SettingsManager.setHomeWallpaperDarkSelection(
                                                        context = context,
                                                        darkUri = editingWallpaperPreviewUri,
                                                        mobileTransform = mobile,
                                                        tabletTransform = tablet,
                                                    )
                                                } else {
                                                    SettingsManager.setHomeWallpaperSelection(context, draft.copy(
                                                        mobileTransform = mobile,
                                                        tabletTransform = tablet,
                                                    ))
                                                }
                                                editingWallpaper = null
                                            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                                                throw cancelled
                                            } catch (error: Exception) {
                                                wallpaperTransformError = error.message ?: context.getString(R.string.appearance_home_wallpaper_save_error)
                                            } finally {
                                                savingWallpaperTransform = false
                                            }
                                        }
                                    }
                                },
                            )
                        }

                        if (showHomeWallpaperPicker) {
                            com.android.purebilibili.feature.profile.SplashWallpaperPickerSheet(
                                target = com.android.purebilibili.feature.profile.WallpaperPickerTarget.HOME,
                                onDismiss = { showHomeWallpaperPicker = false }
                            )
                        }
                        if (showHomeDarkWallpaperPicker) {
                            com.android.purebilibili.feature.profile.SplashWallpaperPickerSheet(
                                target = com.android.purebilibili.feature.profile.WallpaperPickerTarget.HOME_DARK,
                                onDismiss = { showHomeDarkWallpaperPicker = false }
                            )
                        }

                        AppPreferenceDivider(modifier = Modifier.padding(start = 16.dp))
                        SettingsItemAnchor("appearance.home_wallpaper_effect_mode") {
                            SettingsSingleChoicePreference(
                                icon = rememberSettingsSemanticIcon(SettingsIconRole.WALLPAPER_EFFECT),
                                title = settingItemTitle("appearance.home_wallpaper_effect_mode"),
                                subtitle = when (homeWallpaperEffectMode) {
                                    HomeWallpaperEffectMode.OFF -> context.getString(R.string.appearance_wallpaper_effect_off_summary)
                                    HomeWallpaperEffectMode.SOFT_BLUR -> context.getString(R.string.appearance_wallpaper_effect_soft_summary)
                                    HomeWallpaperEffectMode.STRONG_BLUR -> context.getString(R.string.appearance_wallpaper_effect_strong_summary)
                                    HomeWallpaperEffectMode.ORIGINAL -> context.getString(R.string.appearance_wallpaper_effect_original_summary)
                                },
                                options = homeWallpaperEffectOptions,
                                selectedValue = homeWallpaperEffectMode,
                                onSelectionChange = { mode ->
                                    draftWallpaperBlurDp = null
                                    draftWallpaperDimPercent = null
                                    scope.launch {
                                        SettingsManager.setHomeWallpaperEffectMode(
                                            context = context,
                                            mode = mode,
                                            resetCustomSliders = true,
                                        )
                                    }
                                }
                            )
                        }

                        AnimatedVisibility(
                            visible = homeWallpaperEffectMode != HomeWallpaperEffectMode.OFF,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut()
                        ) {
                            Column {
                                AppPreferenceDivider(modifier = Modifier.padding(start = 16.dp))
                                com.android.purebilibili.feature.settings.WallpaperBlurAndDimControls(
                                    effectMode = homeWallpaperEffectMode,
                                    globalWallpaper = homeWallpaperEffectScope.usesRootWallpaper,
                                    isDarkTheme = com.android.purebilibili.core.ui.isAppInDarkTheme(),
                                    isDataSaverActive = wallpaperDataSaverActive,
                                    savedBlurDp = homeConfiguration.homeWallpaperCustomBlurDp,
                                    savedDimPercent = homeConfiguration.homeWallpaperDimPercent,
                                    draftBlurDp = draftWallpaperBlurDp,
                                    draftDimPercent = draftWallpaperDimPercent,
                                    onBlurPreviewChange = { draftWallpaperBlurDp = it },
                                    onBlurCommit = {
                                        val pending = currentDraftWallpaperBlurDp
                                        if (pending != null) {
                                            scope.launch {
                                                try {
                                                    SettingsManager.setHomeWallpaperCustomBlurDp(context, pending)
                                                } catch (cancelled: kotlinx.coroutines.CancellationException) {
                                                    throw cancelled
                                                } catch (_: Exception) {
                                                    draftWallpaperBlurDp = null
                                                }
                                            }
                                        }
                                    },
                                    onDimPreviewChange = { draftWallpaperDimPercent = it },
                                    onDimCommit = {
                                        val pending = currentDraftWallpaperDimPercent
                                        if (pending != null) {
                                            scope.launch {
                                                try {
                                                    SettingsManager.setHomeWallpaperDimPercent(context, pending)
                                                } catch (cancelled: kotlinx.coroutines.CancellationException) {
                                                    throw cancelled
                                                } catch (_: Exception) {
                                                    draftWallpaperDimPercent = null
                                                }
                                            }
                                        }
                                    },
                                    onResetToPreset = {
                                        draftWallpaperBlurDp = null
                                        draftWallpaperDimPercent = null
                                        scope.launch {
                                            SettingsManager.resetHomeWallpaperCustomAdjustments(context)
                                        }
                                    },
                                )
                                AppPreferenceDivider(modifier = Modifier.padding(start = 16.dp))
                                SettingsItemAnchor("appearance.home_wallpaper_effect_scope") {
                                    SettingsSingleChoicePreference(
                                        icon = rememberSettingsSemanticIcon(SettingsIconRole.WALLPAPER_SCOPE),
                                        title = settingItemTitle("appearance.home_wallpaper_effect_scope"),
                                        subtitle = when (homeWallpaperEffectScope) {
                                            HomeWallpaperEffectScope.HOME_ONLY -> context.getString(R.string.appearance_wallpaper_scope_home_summary)
                                            HomeWallpaperEffectScope.BROWSING -> if (homeWallpaperIsStatic) {
                                                context.getString(R.string.appearance_wallpaper_scope_browsing_summary)
                                            } else {
                                                context.getString(R.string.appearance_wallpaper_motion_summary)
                                            }
                                            HomeWallpaperEffectScope.GLOBAL -> if (
                                                homeWallpaperIsStatic
                                            ) {
                                                context.getString(R.string.appearance_wallpaper_scope_global_summary)
                                            } else {
                                                context.getString(R.string.appearance_wallpaper_motion_summary)
                                            }
                                        },
                                        options = homeWallpaperEffectScopeOptions,
                                        selectedValue = homeWallpaperEffectScope,
                                        onSelectionChange = { scopeValue ->
                                            scope.launch {
                                                SettingsManager.setHomeWallpaperEffectScope(context, scopeValue)
                                            }
                                        }
                                    )
                                }
                            }
                        }

                        AppPreferenceDivider(modifier = Modifier.padding(start = 16.dp))
                        SettingsItemAnchor("appearance.home_card_dynamic_tint_enabled") {
                            SettingsItemAnchor("appearance.home_card_frosted_glass_enabled") {
                                SettingsSingleChoicePreference(
                                    icon = rememberSettingsSemanticIcon(SettingsIconRole.HOME_CARD_DYNAMIC_TINT),
                                    title = settingItemTitle("appearance.home_card_dynamic_tint_enabled"),
                                    subtitle = stringResource(when (homeCardBackgroundMode) {
                                        HomeCardBackgroundMode.OFF -> R.string.appearance_wallpaper_card_tint_off
                                        HomeCardBackgroundMode.FOLLOW_IMAGE -> R.string.appearance_wallpaper_card_tint_on
                                        HomeCardBackgroundMode.FIXED_BLUR -> R.string.appearance_card_background_fixed_summary
                                    }),
                                    options = homeCardBackgroundOptions,
                                    selectedValue = homeCardBackgroundMode,
                                    onSelectionChange = { mode ->
                                        scope.launch { SettingsManager.setHomeCardBackgroundMode(context, mode) }
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
        if (page == SettingsDetail.Modules) {
            //  内容与推荐流
            item(key = "home_recommendation_title") {
                Box(modifier = Modifier.entrance()) {
                    AppPreferenceSectionTitle(context.getString(R.string.appearance_content_feed_section))
                }
            }
            item(key = "home_recommendation") {
                Box(modifier = Modifier.entrance()) {
                    AppPreferenceGroup {
                        if (!pinPreview) {
                            HomeCardSettingsPreview(previewHomeConfiguration, showOnlineCount, previewWindow, previewWallpaper) { previewWindow = it }
                            AppPreferenceDivider()
                        }
                        SettingsItemAnchor("appearance.home_hero_carousel_enabled") {
                            AppSwitchPreference(
                                icon = rememberSettingsSemanticIcon(SettingsIconRole.HOME_HERO_CAROUSEL),
                                title = settingItemTitle("appearance.home_hero_carousel_enabled"),
                                subtitle = if (homeHeroCarouselEnabled) {
                                    context.getString(R.string.appearance_feed_carousel_on)
                                } else {
                                    context.getString(R.string.appearance_feed_carousel_off)
                                },
                                checked = homeHeroCarouselEnabled,
                                onCheckedChange = {
                                    scope.launch {
                                        SettingsManager.setHomeHeroCarouselEnabled(context, it)
                                    }
                                },
                                iconTint = AppContentColors.secondaryText()
                            )
                        }

                        AnimatedVisibility(visible = homeHeroCarouselEnabled) {
                            Column {
                                AppPreferenceDivider(modifier = Modifier.padding(start = 16.dp))
                                SettingsItemAnchor("appearance.home_hero_carousel_autoplay_enabled") {
                                    AppSwitchPreference(
                                        icon = rememberSettingsSemanticIcon(SettingsIconRole.HOME_HERO_AUTOPLAY),
                                        title = settingItemTitle("appearance.home_hero_carousel_autoplay_enabled"),
                                        subtitle = if (homeHeroCarouselAutoplayEnabled) {
                                            context.getString(R.string.appearance_feed_autoplay_on)
                                        } else {
                                            context.getString(R.string.appearance_feed_autoplay_off)
                                        },
                                        checked = homeHeroCarouselAutoplayEnabled,
                                        onCheckedChange = {
                                            scope.launch {
                                                SettingsManager.setHomeHeroCarouselAutoplayEnabled(context, it)
                                            }
                                        },
                                        iconTint = AppContentColors.secondaryText()
                                    )
                                }
                            }
                        }

                        AppPreferenceDivider(modifier = Modifier.padding(start = 16.dp))
                        SettingsItemAnchor("appearance.show_pgc_timeline") {
                            AppSwitchPreference(
                                icon = rememberSettingsSemanticIcon(SettingsIconRole.PGC_TIMELINE),
                                title = settingItemTitle("appearance.show_pgc_timeline"),
                                subtitle = context.getString(R.string.appearance_pgc_timeline),
                                checked = showPgcTimeline,
                                onCheckedChange = { value ->
                                    scope.launch {
                                        SettingsManager.setShowPgcTimeline(context, value)
                                    }
                                },
                                iconTint = AppContentColors.secondaryText()
                            )
                        }
                    }
                }
            }
        }
        if (page == SettingsDetail.Browse) {
            //  浏览交互与手势
            item(key = "home_browsing_title") {
                Box(modifier = Modifier.entrance()) {
                    AppPreferenceSectionTitle(context.getString(R.string.appearance_browse_gestures_section))
                }
            }
            item(key = "home_browsing") {
                Box(modifier = Modifier.entrance()) {
                    AppPreferenceGroup {
                        HeaderCollapseLivePreview(
                            collapseSearch = commonListHeaderCollapseMode != CommonListHeaderCollapseMode.ALWAYS_VISIBLE,
                            collapseTabs = false,
                            restoreOnReverseScroll = commonListHeaderCollapseMode == CommonListHeaderCollapseMode.SHOW_ON_REVERSE_SCROLL,
                            showTabsRow = false,
                        )
                        SettingsItemAnchor("appearance.common_list_header_collapse_mode") {
                            SettingsSingleChoicePreference(
                                icon = rememberSettingsSemanticIcon(SettingsIconRole.HEADER_COLLAPSE),
                                title = settingItemTitle("appearance.common_list_header_collapse_mode"),
                                subtitle = when (commonListHeaderCollapseMode) {
                                    CommonListHeaderCollapseMode.ALWAYS_VISIBLE ->
                                        context.getString(R.string.appearance_common_header_always)
                                    CommonListHeaderCollapseMode.SHOW_ON_REVERSE_SCROLL ->
                                        context.getString(R.string.appearance_common_header_reverse)
                                    CommonListHeaderCollapseMode.SHOW_AT_TOP_ONLY ->
                                        context.getString(R.string.appearance_common_header_top)
                                },
                                options = commonListHeaderCollapseOptions,
                                selectedValue = commonListHeaderCollapseMode,
                                onSelectionChange = { mode ->
                                    scope.launch {
                                        SettingsManager.setCommonListHeaderCollapseMode(context, mode)
                                    }
                                }
                            )
                        }

                        AppPreferenceDivider(modifier = Modifier.padding(start = 16.dp))
                        SettingsItemAnchor("appearance.back_to_top_button_enabled") {
                            AppSwitchPreference(
                                icon = rememberSettingsSemanticIcon(SettingsIconRole.BACK_TO_TOP),
                                title = settingItemTitle("appearance.back_to_top_button_enabled"),
                                subtitle = if (hasCustomBackToTopOffset) {
                                    context.getString(R.string.appearance_back_to_top_saved)
                                } else {
                                    context.getString(R.string.appearance_back_to_top_enabled)
                                },
                                checked = backToTopButtonEnabled,
                                onCheckedChange = {
                                    scope.launch {
                                        BackToTopSettingsStore.setEnabled(context, it)
                                    }
                                },
                                iconTint = AppContentColors.secondaryText(),
                            )
                        }
                        if (backToTopButtonEnabled && hasCustomBackToTopOffset) {
                            AppPreferenceDivider(modifier = Modifier.padding(start = 16.dp))
                            AppPreference(
                                icon = rememberSettingsSemanticIcon(SettingsIconRole.BACK_TO_TOP),
                                title = context.getString(R.string.appearance_back_to_top_reset_title),
                                subtitle = context.getString(R.string.appearance_back_to_top_reset_subtitle),
                                onClick = {
                                    scope.launch {
                                        BackToTopSettingsStore.resetCustomOffset(context)
                                        AppStatusPillBus.showOrToast(context, context.getString(R.string.appearance_back_to_top_reset_toast))
                                    }
                                },
                                iconTint = AppContentColors.secondaryText(),
                            )
                        }

                        AppPreferenceDivider(modifier = Modifier.padding(start = 16.dp))
                        SettingsItemAnchor("appearance.video_card_long_press_action_enabled") {
                            AppSwitchPreference(
                                icon = rememberSettingsSemanticIcon(SettingsIconRole.FULLSCREEN_GESTURE),
                                title = settingItemTitle("appearance.video_card_long_press_action_enabled"),
                                subtitle = if (videoCardLongPressActionEnabled) {
                                    context.getString(R.string.appearance_card_long_press_on)
                                } else {
                                    context.getString(R.string.appearance_card_long_press_off)
                                },
                                checked = videoCardLongPressActionEnabled,
                                onCheckedChange = {
                                    scope.launch {
                                        SettingsManager.setVideoCardLongPressActionEnabled(context, it)
                                    }
                                },
                                iconTint = AppContentColors.secondaryText()
                            )
                        }

                        AppPreferenceDivider(modifier = Modifier.padding(start = 16.dp))
                        SettingsItemAnchor("appearance.video_card_open_up_space") {
                            AppSwitchPreference(
                                icon = rememberSettingsVector(R.drawable.ph_user_24, R.drawable.ms_person_24),
                                title = settingItemTitle("appearance.video_card_open_up_space", context),
                                subtitle = context.getString(R.string.appearance_card_open_up_space_summary),
                                checked = homeConfiguration.videoCardOpenUpSpace,
                                onCheckedChange = { enabled ->
                                    scope.launch { SettingsManager.setVideoCardOpenUpSpace(context, enabled) }
                                },
                            )
                        }

                        AppPreferenceDivider(modifier = Modifier.padding(start = 16.dp))
                        SettingsItemAnchor("appearance.show_profile_edit_button") {
                            AppSwitchPreference(
                                icon = rememberSettingsVector(R.drawable.ph_note_pencil_24, R.drawable.ms_edit_note_24),
                                title = settingItemTitle("appearance.show_profile_edit_button"),
                                subtitle = if (showProfileEditButton) {
                                    context.getString(R.string.appearance_profile_edit_on)
                                } else {
                                    context.getString(R.string.appearance_profile_edit_off)
                                },
                                checked = showProfileEditButton,
                                onCheckedChange = {
                                    scope.launch {
                                        SettingsManager.setShowProfileEditButton(context, it)
                                    }
                                },
                                iconTint = AppContentColors.secondaryText()
                            )
                        }

                        AppPreferenceDivider(modifier = Modifier.padding(start = 16.dp))
                        SettingsItemAnchor("appearance.profile_layout_customize") {
                            var showProfileLayoutDialog by remember { mutableStateOf(false) }
                            val profileLayout by remember(context) {
                                SettingsManager.getProfileLayoutCustomization(context)
                            }.collectAsStateWithLifecycle(
                                initialValue = com.android.purebilibili.feature.profile.ProfileLayoutCustomization()
                            )
                            com.android.purebilibili.core.ui.components.AppPreference(
                                icon = rememberSettingsVector(R.drawable.ph_list_24, R.drawable.ms_reorder_24),
                                iconTint = AppContentColors.secondaryText(),
                                title = stringResource(R.string.profile_layout_customize_title),
                                subtitle = if (profileLayout.hiddenCount > 0) {
                                    stringResource(R.string.profile_layout_hidden_count_fmt, profileLayout.hiddenCount)
                                } else {
                                    stringResource(R.string.profile_layout_customize_summary)
                                },
                                onClick = { showProfileLayoutDialog = true },
                            )
                            if (showProfileLayoutDialog) {
                                com.android.purebilibili.feature.profile.ProfileLayoutCustomizeDialog(
                                    current = profileLayout,
                                    onSave = { next ->
                                        scope.launch {
                                            SettingsManager.saveProfileLayoutCustomization(context, next)
                                        }
                                    },
                                    onDismiss = { showProfileLayoutDialog = false },
                                )
                            }
                        }

                        AppPreferenceDivider(modifier = Modifier.padding(start = 16.dp))
                        SettingsItemAnchor(com.android.purebilibili.feature.settings.ContentDisplaySetting.PROFILE_SPACE_PULL_EXPAND_FULL_IMAGE) {
                            val pullExpandMode by remember(context) {
                                com.android.purebilibili.core.store.ContentDisplayPreferences
                                    .profileSpacePullExpandMode(context)
                            }.collectAsStateWithLifecycle(
                                initialValue = com.android.purebilibili.core.store.ProfileSpacePullExpandMode.FULL_PREVIEW,
                            )
                            SettingsSingleChoicePreference(
                                title = stringResource(R.string.profile_pull_expand_mode_title),
                                icon = rememberSettingsSemanticIcon(SettingsIconRole.PROFILE_SPACE_PULL_EXPAND_FULL_IMAGE),
                                subtitle = stringResource(R.string.profile_pull_expand_mode_desc),
                                selectedValue = pullExpandMode,
                                options = com.android.purebilibili.core.store.ProfileSpacePullExpandMode.entries.map { mode ->
                                    AppSegmentOption(mode, mode.label)
                                },
                                onSelectionChange = { selected ->
                                    scope.launch {
                                        com.android.purebilibili.core.store.ContentDisplayPreferences
                                            .setProfileSpacePullExpandMode(context, selected)
                                    }
                                },
                            )
                        }

                        AppPreferenceDivider(modifier = Modifier.padding(start = 16.dp))
                        SettingsItemAnchor("appearance.sleep_reminder") {
                            val effectiveMinutes = if (sleepReminderConfig.bedtimeMinutesOfDay >= 0) {
                                sleepReminderConfig.bedtimeMinutesOfDay
                            } else {
                                22 * 60 + 30
                            }
                            val formattedTime = com.android.purebilibili.feature.home.formatSleepReminderTime(effectiveMinutes)
                            val todayNightKey = remember(sleepReminderConfig.dismissedNightKey) {
                                com.android.purebilibili.feature.home.resolveSleepReminderNightKey(java.time.LocalDateTime.now())
                            }
                            val isDismissedTonight = sleepReminderConfig.enabled &&
                                sleepReminderConfig.dismissedNightKey == todayNightKey
                            val subtitleText = if (!sleepReminderConfig.enabled) {
                                context.getString(R.string.w8h_sleep_reminder_settings_off)
                            } else {
                                val base = context.getString(R.string.w8h_sleep_reminder_settings_on_fmt, formattedTime)
                                if (isDismissedTonight) {
                                    base + context.getString(R.string.w8h_sleep_reminder_settings_dismissed_suffix)
                                } else {
                                    base
                                }
                            }
                            AppPreference(
                                icon = rememberSettingsVector(R.drawable.ph_moon_stars_24, R.drawable.ms_dark_mode_24),
                                title = settingItemTitle("appearance.sleep_reminder"),
                                subtitle = subtitleText,
                                value = if (sleepReminderConfig.enabled) {
                                    formattedTime
                                } else {
                                    context.getString(R.string.w15_off)
                                },
                                showChevron = true,
                                onClick = { showSleepReminderDialog = true },
                                iconTint = AppContentColors.secondaryText(),
                            )
                        }
                    }
                }
            }
        }
        if (page == SettingsDetail.Dynamic) {
            item(key = "home_options") {
                Column {
                    AppPreferenceSectionTitle(context.getString(R.string.appearance_recommend_dynamic_section))
                    HomeFeedSettingsSection()
                }
            }
        }

    }
    }
    }

    if (showSleepReminderDialog) {
        val isDarkTheme = com.android.purebilibili.core.ui.isAppInDarkTheme()
        com.android.purebilibili.feature.home.HomeSleepReminderDialog(
            config = sleepReminderConfig,
            onDismissRequest = { showSleepReminderDialog = false },
            onSave = { enabled, bedtimeMinutes ->
                scope.launch {
                    SettingsManager.setSleepReminderEnabled(context, enabled)
                    SettingsManager.setSleepReminderBedtimeMinutes(context, bedtimeMinutes)
                    if (enabled) {
                        SettingsManager.dismissSleepReminderForNight(context, "")
                    }
                    showSleepReminderDialog = false
                }
            },
            onDismissTonight = {},
            showDismissTonightButton = false,
            onPreviewBanner = {
                showSleepReminderDialog = false
                showSleepReminderPreview = true
            },
            onSwitchToDarkMode = if (!isDarkTheme) {
                {
                    scope.launch {
                        SettingsManager.setThemeMode(context, AppThemeMode.DARK)
                        AppStatusPillBus.showOrToast(
                            context,
                            context.getString(R.string.w8h_sleep_reminder_switched_dark_toast),
                        )
                    }
                }
            } else null,
        )
    }

    if (showSleepReminderPreview) {
        com.android.purebilibili.feature.home.HomeSleepReminderBannerPreviewDialog(
            config = sleepReminderConfig,
            onDismissRequest = { showSleepReminderPreview = false },
        )
    }

    if (showMd3ColorPickerDialog) {
        ThemeCustomColorPickerDialog(
            initialHex = state.md3CustomColorHex,
            paletteStyle = state.colorStyle,
            colorSpec = effectiveColorSpec,
            colorContrast = state.colorContrast,
            seedPaletteStyle = state.seedPaletteStyle,
            previewConfiguration = palettePreviewConfiguration,
            themeSeed = selectedCustomThemeColor,
            onDismiss = { showMd3ColorPickerDialog = false },
            onConfirm = { hex ->
                viewModel.applyMd3CustomColor(hex)
                showMd3ColorPickerDialog = false
            }
        )
    }

    roleColorTarget?.let { target ->
        ThemeCustomColorPickerDialog(
            initialHex = target.read(themeRoleOverrides),
            roleTarget = target,
            paletteStyle = state.colorStyle,
            colorSpec = effectiveColorSpec,
            colorContrast = state.colorContrast,
            seedPaletteStyle = state.seedPaletteStyle,
            previewConfiguration = palettePreviewConfiguration,
            themeSeed = selectedCustomThemeColor,
            onDismiss = { roleColorTarget = null },
            onConfirm = { hex ->
                scope.launch {
                    SettingsManager.setThemeRoleOverrides(
                        context,
                        target.write(themeRoleOverrides, hex)
                    )
                }
                roleColorTarget = null
            }
        )
    }
}

internal enum class ThemeRoleColorTarget(val labelRes: Int) {
    LIGHT_BACKGROUND(R.string.appearance_theme_light_background),
    LIGHT_PRIMARY_TEXT(R.string.appearance_theme_light_primary_text),
    LIGHT_SECONDARY_TEXT(R.string.appearance_theme_light_secondary_text),
    LIGHT_CONTROL(R.string.appearance_theme_light_control),
    DARK_BACKGROUND(R.string.appearance_theme_dark_background),
    DARK_PRIMARY_TEXT(R.string.appearance_theme_dark_primary_text),
    DARK_SECONDARY_TEXT(R.string.appearance_theme_dark_secondary_text),
    DARK_CONTROL(R.string.appearance_theme_dark_control);

    fun read(overrides: ThemeRoleOverrides): String = when (this) {
        LIGHT_BACKGROUND -> overrides.light.backgroundHex
        LIGHT_PRIMARY_TEXT -> overrides.light.primaryTextHex
        LIGHT_SECONDARY_TEXT -> overrides.light.secondaryTextHex
        LIGHT_CONTROL -> overrides.light.controlAccentHex
        DARK_BACKGROUND -> overrides.dark.backgroundHex
        DARK_PRIMARY_TEXT -> overrides.dark.primaryTextHex
        DARK_SECONDARY_TEXT -> overrides.dark.secondaryTextHex
        DARK_CONTROL -> overrides.dark.controlAccentHex
    }

    fun write(overrides: ThemeRoleOverrides, hex: String): ThemeRoleOverrides {
        return when (this) {
            LIGHT_BACKGROUND -> overrides.copy(light = overrides.light.copy(backgroundHex = hex))
            LIGHT_PRIMARY_TEXT -> overrides.copy(light = overrides.light.copy(primaryTextHex = hex))
            LIGHT_SECONDARY_TEXT -> overrides.copy(light = overrides.light.copy(secondaryTextHex = hex))
            LIGHT_CONTROL -> overrides.copy(light = overrides.light.copy(controlAccentHex = hex))
            DARK_BACKGROUND -> overrides.copy(dark = overrides.dark.copy(backgroundHex = hex))
            DARK_PRIMARY_TEXT -> overrides.copy(dark = overrides.dark.copy(primaryTextHex = hex))
            DARK_SECONDARY_TEXT -> overrides.copy(dark = overrides.dark.copy(secondaryTextHex = hex))
            DARK_CONTROL -> overrides.copy(dark = overrides.dark.copy(controlAccentHex = hex))
        }
    }
}

internal fun resolveThemeRoleColorIconRole(
    target: ThemeRoleColorTarget,
): SettingsIconRole = when (target) {
    ThemeRoleColorTarget.LIGHT_BACKGROUND -> SettingsIconRole.THEME_LIGHT_BACKGROUND
    ThemeRoleColorTarget.LIGHT_PRIMARY_TEXT -> SettingsIconRole.THEME_LIGHT_PRIMARY_TEXT
    ThemeRoleColorTarget.LIGHT_SECONDARY_TEXT -> SettingsIconRole.THEME_LIGHT_SECONDARY_TEXT
    ThemeRoleColorTarget.LIGHT_CONTROL -> SettingsIconRole.THEME_LIGHT_CONTROL
    ThemeRoleColorTarget.DARK_BACKGROUND -> SettingsIconRole.THEME_DARK_BACKGROUND
    ThemeRoleColorTarget.DARK_PRIMARY_TEXT -> SettingsIconRole.THEME_DARK_PRIMARY_TEXT
    ThemeRoleColorTarget.DARK_SECONDARY_TEXT -> SettingsIconRole.THEME_DARK_SECONDARY_TEXT
    ThemeRoleColorTarget.DARK_CONTROL -> SettingsIconRole.THEME_DARK_CONTROL
}

@Composable
private fun ThemePaletteContrastSummary(
    seed: Color,
    style: com.materialkolor.PaletteStyle,
    spec: com.materialkolor.dynamiccolor.ColorSpec.SpecVersion,
    contrast: com.materialkolor.Contrast,
    seedStyle: SeedPaletteStyle,
    configuration: ThemePreviewConfiguration,
    modifier: Modifier = Modifier,
) {
    val lightMode = stringResource(R.string.appearance_theme_light_mode)
    val darkMode = stringResource(R.string.appearance_theme_dark_mode)
    val clearSummary = stringResource(R.string.appearance_theme_contrast_clear)
    val issueSummary = stringResource(R.string.appearance_theme_contrast_issues_summary)
    val summaries = remember(seed, style, spec, contrast, seedStyle, configuration, lightMode, darkMode, clearSummary, issueSummary) {
        listOf(false, true).map { dark ->
            val checks = assessThemeContrast(resolveThemePreviewPalette(
                seed, dark, style, spec, contrast, seedStyle, configuration,
            ).material)
            val issues = checks.filterNot { it.passes }
            val mode = if (dark) darkMode else lightMode
            if (issues.isEmpty()) "$mode: $clearSummary"
            else "$mode: $issueSummary"
        }
    }
    Column(
        modifier = modifier.padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        AppText(stringResource(R.string.appearance_theme_contrast_readability), style = MaterialTheme.typography.titleSmall)
        summaries.forEach { AppText(it, style = MaterialTheme.typography.bodySmall,
            color = AppContentColors.secondaryText()) }
        AppText(stringResource(R.string.appearance_theme_contrast_summary),
            style = MaterialTheme.typography.bodySmall, color = AppContentColors.secondaryText())
    }
}

@Composable
private fun ThemeRoleOverrideEditor(
    overrides: ThemeRoleOverrides,
    onColorClick: (ThemeRoleColorTarget) -> Unit,
    configuration: ThemePreviewConfiguration,
    seed: Color,
    paletteStyle: com.materialkolor.PaletteStyle,
    colorSpec: com.materialkolor.dynamiccolor.ColorSpec.SpecVersion,
    colorContrast: com.materialkolor.Contrast,
    onRepair: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val lightScheme = remember(seed, paletteStyle, colorSpec, colorContrast, configuration) {
        resolveThemePreviewPalette(seed, false, paletteStyle, colorSpec, colorContrast,
            SeedPaletteStyle.Standard, configuration).material
    }
    val darkScheme = remember(seed, paletteStyle, colorSpec, colorContrast, configuration) {
        resolveThemePreviewPalette(seed, true, paletteStyle, colorSpec, colorContrast,
            SeedPaletteStyle.Standard, configuration).material
    }
    Column(modifier = modifier.padding(top = 8.dp)) {
        ThemeRoleModeEditor(
            title = stringResource(R.string.appearance_theme_light_mode),
            roles = overrides.light,
            targets = ThemeRoleColorTarget.entries.take(4),
            onColorClick = onColorClick,
            finalScheme = lightScheme,
            onRepair = { onRepair(false) },
            repairAvailable = repairThemeRoleTextContrast(overrides.light, false) != overrides.light
        )
        AppPreferenceDivider()
        ThemeRoleModeEditor(
            title = stringResource(R.string.appearance_theme_dark_mode),
            roles = overrides.dark,
            targets = ThemeRoleColorTarget.entries.takeLast(4),
            onColorClick = onColorClick,
            finalScheme = darkScheme,
            onRepair = { onRepair(true) },
            repairAvailable = repairThemeRoleTextContrast(overrides.dark, true) != overrides.dark
        )
    }
}

@Composable
internal fun ThemeRoleModeEditor(
    title: String,
    roles: ThemeModeRoleOverrides,
    targets: List<ThemeRoleColorTarget>,
    onColorClick: (ThemeRoleColorTarget) -> Unit,
    finalScheme: ColorScheme? = null,
    onRepair: (() -> Unit)? = null,
    repairAvailable: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val finalChecks = remember(finalScheme) { finalScheme?.let(::assessThemeContrast).orEmpty() }
    val finalIssues = finalChecks.filterNot { it.passes }
    val warning = remember(roles) { hasThemeRoleContrastWarning(roles) }
    val primaryContrast = remember(roles) {
        themeRoleContrastRatio(roles.primaryTextHex, roles.backgroundHex)
    }
    val secondaryContrast = remember(roles) {
        themeRoleContrastRatio(roles.secondaryTextHex, roles.backgroundHex)
    }
    val colors = listOf(
        roles.backgroundHex,
        roles.primaryTextHex,
        roles.secondaryTextHex,
        roles.controlAccentHex
    )
    Column(modifier = modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
        AppText(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            colors.forEach { hex ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(32.dp)
                        .clip(AppShapes.container(ContainerLevel.Field))
                        .background(parseMd3CustomColorHex(hex))
                        .border(
                            1.dp,
                            MaterialTheme.colorScheme.outlineVariant,
                            AppShapes.container(ContainerLevel.Field)
                        )
                )
            }
        }
        targets.forEachIndexed { index, target ->
            AppPreference(
                icon = rememberSettingsSemanticIcon(resolveThemeRoleColorIconRole(target)),
                title = stringResource(target.labelRes),
                subtitle = colors[index],
                value = colors[index],
                onClick = { onColorClick(target) },
                iconTint = AppContentColors.secondaryText()
            )
        }
        AppText(
            text = stringResource(R.string.appearance_theme_contrast_ratio,
                primaryContrast,
                secondaryContrast
            ),
            color = AppContentColors.secondaryText(),
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(top = 8.dp)
        )
        if (finalScheme != null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp)
                    .background(finalScheme.surface, AppShapes.container(ContainerLevel.Field))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AppText(stringResource(R.string.appearance_theme_preview_primary), color = finalScheme.onSurface)
                AppText(stringResource(R.string.appearance_theme_preview_secondary), color = finalScheme.onSurfaceVariant)
                AppText(stringResource(R.string.appearance_theme_preview_selected), color = finalScheme.onSecondaryContainer,
                    modifier = Modifier.background(finalScheme.secondaryContainer,
                        AppShapes.container(ContainerLevel.Field)).padding(8.dp))
            }
            AppText(
                if (finalIssues.isEmpty()) stringResource(R.string.appearance_theme_contrast_clear)
                else stringResource(
                    R.string.appearance_theme_contrast_issues,
                    finalIssues.size,
                    finalIssues.take(3).joinToString("; ") {
                        context.getString(R.string.appearance_theme_contrast_issue_item, it.label, it.ratio, it.required)
                    }
                ),
                style = MaterialTheme.typography.bodySmall,
                color = if (finalIssues.isEmpty()) AppContentColors.secondaryText() else AppContentColors.error(),
                modifier = Modifier.padding(top = 8.dp),
            )
            AppText(stringResource(R.string.appearance_theme_contrast_explain),
                style = MaterialTheme.typography.bodySmall, color = AppContentColors.secondaryText())
        }
        onRepair?.let { repair ->
            AppTextButton(onClick = repair, enabled = repairAvailable) { AppText(stringResource(R.string.appearance_theme_contrast_repair)) }
            AppText(stringResource(R.string.appearance_theme_contrast_repair_summary),
                style = MaterialTheme.typography.bodySmall, color = AppContentColors.secondaryText())
        }
        if (warning) {
            AppText(
                text = stringResource(R.string.appearance_theme_contrast_warning),
                color = AppContentColors.error(),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
    }
}

internal data class Md3ColorPickerSliderLayout(
    val trackHeight: Dp,
    val frameHeight: Dp,
    val thumbRadius: Dp,
    val horizontalPadding: Dp
)

internal fun resolveMd3ColorPickerSliderLayout(): Md3ColorPickerSliderLayout =
    Md3ColorPickerSliderLayout(
        trackHeight = 28.dp,
        frameHeight = 36.dp,
        thumbRadius = 14.dp,
        horizontalPadding = 14.dp
    )

private const val MD3_COLOR_PICKER_HAPTIC_MIN_INTERVAL_MS = 72L

internal fun shouldEmitMd3ColorPickerSelectionHaptic(
    lastFeedbackAtMs: Long,
    nowMs: Long,
    minIntervalMs: Long = MD3_COLOR_PICKER_HAPTIC_MIN_INTERVAL_MS
): Boolean {
    return lastFeedbackAtMs <= 0L || nowMs - lastFeedbackAtMs >= minIntervalMs
}


internal fun restartApp(context: android.content.Context) {
    val launchIntent = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return
    launchIntent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK)
    (context as? android.app.Activity)?.finishAffinity()
    context.startActivity(launchIntent)
}

/**
 *  动态取色预览组件
 * 显示从壁纸提取的 Material You 颜色
 */


@Composable
fun DynamicColorPreview(title: String? = null) {
    val colorScheme = MaterialTheme.colorScheme

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        AppText(
            text = title ?: stringResource(R.string.appearance_dynamic_color_preview),
            style = MaterialTheme.typography.labelMedium,
            color = AppContentColors.secondaryText(),
            modifier = Modifier.padding(bottom = 8.dp)
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Primary
            ColorPreviewItem(
                color = colorScheme.primary,
                label = stringResource(R.string.appearance_dynamic_color_primary),
                modifier = Modifier.weight(1f)
            )
            // Secondary
            ColorPreviewItem(
                color = colorScheme.secondary,
                label = stringResource(R.string.appearance_dynamic_color_secondary),
                modifier = Modifier.weight(1f)
            )
            // Tertiary
            ColorPreviewItem(
                color = colorScheme.tertiary,
                label = stringResource(R.string.appearance_dynamic_color_tertiary),
                modifier = Modifier.weight(1f)
            )
            // Primary Container
            ColorPreviewItem(
                color = colorScheme.primaryContainer,
                label = stringResource(R.string.appearance_dynamic_color_container),
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
fun ColorPreviewItem(
    color: Color,
    label: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(AppShapes.container(ContainerLevel.Field))
                .background(color)
        )
        Spacer(modifier = Modifier.height(4.dp))
        AppText(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = AppContentColors.secondaryText()
        )
    }
}

@Composable
private fun <T> ThemePresetChoiceSetting(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    selectedValue: T,
    options: List<AppSegmentOption<T>>,
    onSelectionChange: (T) -> Unit,
    iconTint: Color,
    subtitle: String? = null,
    optionLeading: (@Composable (T) -> Unit)? = null,
) {
    SettingsSingleChoicePreference(
        title = title,
        subtitle = subtitle,
        options = options,
        selectedValue = selectedValue,
        icon = icon,
        iconTint = iconTint,
        optionLeading = optionLeading,
        onSelectionChange = onSelectionChange,
    )
}

private const val DEFAULT_APP_DPI_OVERRIDE_PERCENT = 100

private fun resolveAppFontSizeSegmentOptions(): List<AppSegmentOption<AppFontSizePreset>> {
    return AppFontSizePreset.entries.map { preset ->
        AppSegmentOption(value = preset, label = preset.label)
    }
}

private fun resolveAppFontWeightSegmentOptions(): List<AppSegmentOption<AppFontWeightPreset>> {
    return AppFontWeightPreset.entries.map { preset ->
        AppSegmentOption(value = preset, label = preset.label)
    }
}

private fun resolveAppLineHeightSegmentOptions(): List<AppSegmentOption<AppLineHeightPreset>> {
    return AppLineHeightPreset.entries.map { preset ->
        AppSegmentOption(value = preset, label = preset.label)
    }
}

private fun resolveAppReadingFontSizeSegmentOptions(): List<AppSegmentOption<AppReadingFontSizePreset>> {
    return AppReadingFontSizePreset.entries.map { preset ->
        AppSegmentOption(value = preset, label = preset.label)
    }
}

private fun resolveAppUiScaleSegmentOptions(): List<AppSegmentOption<AppUiScalePreset>> {
    return AppUiScalePreset.entries.map { preset ->
        AppSegmentOption(value = preset, label = preset.label)
    }
}

private fun resolveAppDpiOverrideSegmentOptions(): List<AppSegmentOption<Int>> {
    return listOf(90, 95, 100, 105, 110, 115).map { percent ->
        AppSegmentOption(value = percent, label = "$percent%")
    }
}

private fun resolveDpiOverrideSubtitle(
    context: android.content.Context,
    systemDensityDpi: Int,
    systemSmallestWidthDp: Int,
    currentOverridePercent: Int,
): String {
    val modeLabel = if (currentOverridePercent > 0) {
        context.getString(R.string.appearance_display_scale_current, currentOverridePercent)
    } else {
        context.getString(R.string.appearance_display_scale_use_preset)
    }
    return context.getString(
        R.string.appearance_display_metrics_system,
        systemDensityDpi,
        systemSmallestWidthDp,
        modeLabel,
    )
}

private fun resolveDisplayMetricsSummary(
    context: android.content.Context,
    snapshot: DisplayMetricsSnapshot,
): String {
    val dpiSuffix = snapshot.dpiOverridePercent?.let {
        context.getString(R.string.appearance_display_metrics_override, it)
    }.orEmpty()
    val narrowSuffix = if (snapshot.isNarrowWidth) {
        context.getString(R.string.appearance_display_metrics_narrow)
    } else ""
    return context.getString(
        R.string.appearance_display_metrics_applied,
        snapshot.effectiveDensityDpi,
        snapshot.effectiveSmallestWidthDp,
        dpiSuffix,
        narrowSuffix,
    )
}

internal fun resolveDisplayedAppDpiPercent(
    currentOverridePercent: Int
): Int {
    return if (currentOverridePercent > 0) {
        currentOverridePercent
    } else {
        DEFAULT_APP_DPI_OVERRIDE_PERCENT
    }
}

@Composable
private fun rememberAppFontPicker(viewModel: SettingsViewModel): () -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val fontPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                importAppFontFromUri(context, uri)
            }
                .onSuccess { imported ->
                    viewModel.setAppFontFile(imported.fileName, imported.displayName)
                    val coverageNotice = resolveAppFontCoverageNotice(imported.coversCjk)
                    val message = if (coverageNotice == null) {
                        context.getString(R.string.appearance_font_imported, imported.displayName)
                    } else {
                        context.getString(R.string.appearance_font_imported_coverage, imported.displayName, coverageNotice)
                    }
                    AppStatusPillBus.showOrToast(context, message)
                }
                .onFailure { error ->
                    AppStatusPillBus.showOrToast(
                        context,
                        error.message ?: context.getString(R.string.appearance_font_import_failed),
                    )
                }
        }
    }
    return { fontPickerLauncher.launch(arrayOf("*/*")) }
}
