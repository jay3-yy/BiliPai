// 文件路径: feature/settings/AnimationSettingsScreen.kt
package com.android.purebilibili.feature.settings

import com.android.purebilibili.core.ui.localizedDescription
import com.android.purebilibili.core.ui.localizedLabel
import com.android.purebilibili.app.StatusBarScrollableContent

import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.feature.settings.screen.FoldableUnfoldDiagnosticsSheet
import com.android.purebilibili.feature.settings.screen.FoldableUnfoldLivePreviewCard
import com.android.purebilibili.feature.settings.screen.rememberFoldableDiagnosticsEntrySubtitle
import android.content.Intent
import androidx.compose.ui.platform.LocalConfiguration
import com.android.purebilibili.core.ui.findHostActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import com.android.purebilibili.core.util.PickGalleryVisualMedia
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppText

import com.android.purebilibili.core.ui.components.AppSegmentOption
import com.android.purebilibili.feature.settings.ui.LocalSettingsTopContentPadding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.background
import com.android.purebilibili.core.ui.components.AppLazyColumn as LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.android.purebilibili.feature.settings.settingItemTitle
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import com.android.purebilibili.R
import com.android.purebilibili.core.theme.*
import com.android.purebilibili.core.ui.blur.BlurIntensity
import com.android.purebilibili.core.ui.blur.shouldAllowHomeChromeLiquidGlass
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.store.CardRemovalDissolveMode
import com.android.purebilibili.core.store.CardTransitionMethod
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppDialogAction
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.adaptive.MotionTier
import com.android.purebilibili.core.ui.adaptive.resolveDeviceUiProfile
import com.android.purebilibili.feature.settings.ui.SettingsPageScaffold
import com.android.purebilibili.feature.settings.share.SettingsShareService
import com.android.purebilibili.feature.settings.share.SettingsShareImportSession
import com.android.purebilibili.feature.settings.share.flattenSettingsShareSections
import com.android.purebilibili.core.ui.adaptive.toAdaptiveFoldPosture
import com.android.purebilibili.core.util.LocalAppWindowAdaptiveInfo
import com.android.purebilibili.core.util.LocalWindowSizeClass
import com.android.purebilibili.navigation3.predictiveback.BiliPaiPredictiveBackAnimationStyle
import com.android.purebilibili.navigation3.predictiveback.BiliPaiPredictiveBackExitDirection
import com.android.purebilibili.navigation.resolveVisibleBottomBarItems
import com.android.purebilibili.feature.home.components.resolveBottomBarVisibleItemsForSearchMode
import com.android.purebilibili.core.ui.components.*
import com.android.purebilibili.core.ui.animation.EntranceGroup
import com.android.purebilibili.core.ui.animation.entrance
import com.android.purebilibili.core.ui.animation.rememberEffectiveEntranceMotionSpec
import com.android.purebilibili.core.ui.motion.rememberSystemReduceMotion
import com.android.purebilibili.feature.video.SystemVideoCardTransition
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import android.os.Build
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlin.math.roundToInt
import com.android.purebilibili.core.ui.AppStatusPillBus

@Composable
private fun localizedAnimationSettingTitle(settingId: String): String {
    val titleResId = when (settingId) {
            "animation.ui_entrance_animation_enabled" -> R.string.animation_title_ui_entrance
            "animation.foldable_unfold_effect_enabled" -> R.string.animation_title_foldable_unfold
            "animation.foldable_unfold_effect_intensity" -> R.string.animation_title_foldable_unfold_intensity
            "animation.foldable_unfold_effect_mode" -> R.string.animation_title_foldable_unfold_mode
            "animation.foldable_unfold_diagnostics" -> R.string.animation_title_foldable_unfold_diagnostics
            "animation.global_drag_feedback_enabled" -> R.string.animation_title_drag_feedback
            "animation.haptic_feedback_enabled" -> R.string.animation_title_haptic
            HAPTIC_TEXTURE_SETTING_ID -> R.string.animation_title_haptic_texture
            "animation.global_text_tap_copy_enabled" -> R.string.animation_title_tap_copy
            "animation.card_animation_enabled" -> R.string.animation_title_card_entrance
            "animation.card_transition_enabled" -> R.string.animation_title_card_transition
            "animation.app_navigation_settings.miuix_transition_blur_enabled" -> R.string.animation_title_back_blur
            "animation.full_screen_swipe_back_enabled" -> R.string.animation_title_fullscreen_swipe_back
            "animation.video_free_drag_return_enabled" -> R.string.animation_title_video_free_drag_return
            "animation.skeleton_breathing_enabled" -> R.string.animation_title_skeleton
            "animation.header_blur_enabled" -> R.string.animation_title_header_blur
            "animation.progressive_top_blur_enabled" -> R.string.animation_title_progressive_blur
            "animation.progressive_top_fade_enabled" -> R.string.animation_title_progressive_fade
            "animation.bottom_bar_blur_enabled" -> R.string.animation_title_bottom_blur
        else -> return settingItemTitle(settingId)
    }
    return stringResource(titleResId)
}

/**
 *  动画与效果设置二级页面
 * 管理卡片动画、过渡效果、磨砂效果等
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnimationSettingsScreen(
    viewModel: SettingsViewModel = viewModel(),
    onBack: () -> Unit,
    advancedOnly: Boolean = false,
) {
    val context = LocalContext.current
    val state by viewModel.state.collectAsStateWithLifecycle()
    val screenTitle = if (advancedOnly) stringResource(R.string.animation_glass_advanced_title) else stringResource(R.string.animation_effects_title)
    val backLabel = stringResource(R.string.common_back)
    val bottomContentPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    SettingsPageScaffold(
        title = screenTitle,
        onBack = onBack,
        backContentDescription = backLabel,
        bottomContentPadding = bottomContentPadding,
        scrollHost = SettingsPageScrollHost.External,
        externalContentHandlesTopPadding = true,
        topBarBlurEnabled = state.headerBlurEnabled,
    ) {
        CompositionLocalProvider(LocalSettingsLiquidGlassEnabled provides com.android.purebilibili.core.ui.LocalAppThemeConfig.current.liquidGlassEnabled) {
            AnimationSettingsContent(
                state = state,
                viewModel = viewModel,
                advancedOnly = advancedOnly,
            )
        }
    }
}

@Composable
fun AnimationSettingsContent(
    modifier: Modifier = Modifier,
    state: SettingsUiState,
    viewModel: SettingsViewModel,
    advancedOnly: Boolean = false,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val liquidGlassShareService = remember(context.applicationContext) {
        SettingsShareService(context.applicationContext)
    }
    var pendingLiquidGlassImport by remember {
        mutableStateOf<SettingsShareImportSession?>(null)
    }
    var isLiquidGlassImporting by remember { mutableStateOf(false) }
    val pickPreviewImage = rememberGlassPreviewImagePicker(viewModel)
    val liquidGlassImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isLiquidGlassImporting = true
            try {
                liquidGlassShareService.readLiquidGlassImportSession(uri)
                    .onSuccess { pendingLiquidGlassImport = it }
                    .onFailure { error ->
                        AppStatusPillBus.showOrToast(
                            context,
                            error.message ?: context.getString(R.string.animation_glass_import_read_failed),
                        )
                    }
            } finally {
                isLiquidGlassImporting = false
            }
        }
    }
    val listState = rememberLazyListState()
    StatusBarScrollableContent(listState)
    val focusRequest by SettingsSearchFocusController.request.collectAsStateWithLifecycle()
    LaunchedEffect(focusRequest?.token, state.hapticFeedbackEnabled) {
        val request = focusRequest ?: return@LaunchedEffect
        if (!state.hapticFeedbackEnabled && (request.settingId == HAPTIC_SCENES_SETTING_ID ||
                request.settingId == HAPTIC_TEXTURE_SETTING_ID ||
                request.settingId?.startsWith("animation.haptic_scene.") == true)) {
            SettingsSearchFocusController.submit(
                target = SettingsSearchTarget.ANIMATION,
                focusId = "animation_page",
                settingId = "animation.haptic_feedback_enabled",
                query = request.query,
            )
        }
    }
    val windowSizeClass = LocalWindowSizeClass.current
    val warningTint = AppContentColors.warning()
    val deviceUiProfile = remember(windowSizeClass.widthSizeClass) {
        resolveDeviceUiProfile(
            widthSizeClass = windowSizeClass.widthSizeClass
        )
    }
    val cardMotionTier = resolveAnimationSettingsCardMotionTier(
        baseTier = deviceUiProfile.motionTier,
        cardAnimationEnabled = state.cardAnimationEnabled
    )
    val motionTierLabel = when (cardMotionTier) {
            MotionTier.Reduced -> stringResource(R.string.animation_motion_tier_reduced)
            MotionTier.Normal -> stringResource(R.string.animation_motion_tier_standard)
            MotionTier.Enhanced -> stringResource(R.string.animation_motion_tier_enhanced)
    }
    val motionTierHint = when (cardMotionTier) {
            MotionTier.Reduced -> stringResource(R.string.animation_motion_tier_reduced_hint)
            MotionTier.Normal -> stringResource(R.string.animation_motion_tier_standard_hint)
            MotionTier.Enhanced -> stringResource(R.string.animation_motion_tier_enhanced_hint)
    }
    val homeConfiguration = rememberSettingsHomeConfiguration()
    val themeConfiguration = com.android.purebilibili.core.ui.LocalAppThemeConfig.current
    val previewView = androidx.compose.ui.platform.LocalView.current
    val hapticTexture by remember(context) { SettingsManager.getHapticTexture(context) }
        .collectAsStateWithLifecycle(initialValue = themeConfiguration.hapticTexture)
    val isLiquidGlassAvailable = shouldAllowHomeChromeLiquidGlass(Build.VERSION.SDK_INT)
    val liquidGlassPreviewImageUri by remember(context) { SettingsManager.getLiquidGlassPreviewImageUri(context) }
        .collectAsStateWithLifecycle(initialValue = null)
    val liquidGlassAdvancedSettings = homeConfiguration.liquidGlassAdvancedSettings
    val uiEntranceAnimationEnabled by remember(context) { SettingsManager.getUiEntranceAnimationEnabled(context) }
        .collectAsStateWithLifecycle(initialValue = themeConfiguration.uiEntranceAnimationEnabled)
    val foldableUnfoldAdaptiveInfo = LocalAppWindowAdaptiveInfo.current
    val foldableUnfoldEffectSupported = com.android.purebilibili.core.ui.foldable.rememberFoldableUnfoldEffectSupported(
        adaptiveInfo = foldableUnfoldAdaptiveInfo,
    )
    val foldableUnfoldEffectEnabled by remember(context) { SettingsManager.getFoldableUnfoldEffectEnabled(context) }
        .collectAsStateWithLifecycle(initialValue = true)
    val foldableUnfoldEffectIntensity by remember(context) { SettingsManager.getFoldableUnfoldEffectIntensity(context) }
        .collectAsStateWithLifecycle(
            initialValue = com.android.purebilibili.core.ui.foldable.FoldableUnfoldFrostIntensity.STANDARD
        )
    val foldableUnfoldEffectMode by remember(context) { SettingsManager.getFoldableUnfoldEffectMode(context) }
        .collectAsStateWithLifecycle(
            initialValue = com.android.purebilibili.core.ui.foldable.FoldableUnfoldFoldMode.AUTO
        )
    var showFoldableDiagnosticsSheet by remember { mutableStateOf(false) }
    var showCardTransitionMotionDialog by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    val globalDragFeedbackEnabled by remember(context) { SettingsManager.getGlobalDragFeedbackEnabled(context) }
        .collectAsStateWithLifecycle(initialValue = themeConfiguration.globalDragFeedbackEnabled)
    val externalDragShareEnabled by remember(context) { SettingsManager.getExternalDragShareEnabled(context) }
        .collectAsStateWithLifecycle(initialValue = true)
    val statusPillEnabled by remember(context) { SettingsManager.getStatusPillEnabled(context) }
        .collectAsStateWithLifecycle(initialValue = true)
    val modalSheetDepthEnabled by remember(context) { SettingsManager.getModalSheetDepthEnabled(context) }
        .collectAsStateWithLifecycle(initialValue = true)
    val interactiveImeScrollEnabled by remember(context) { SettingsManager.getInteractiveImeScrollEnabled(context) }
        .collectAsStateWithLifecycle(initialValue = true)
    val seekPreviewPendulumEnabled by remember(context) { SettingsManager.getSeekPreviewPendulumEnabled(context) }
        .collectAsStateWithLifecycle(initialValue = true)
    val skeletonBreathingEnabled = com.android.purebilibili.core.ui.skeleton.rememberSkeletonBreathingEnabled()
    val appNavigationSettings = rememberSettingsNavigationConfiguration()
    val transitionWindowConfiguration = LocalConfiguration.current
    val transitionMethod = homeConfiguration.cardTransitionMethod
    val cardTransitionMotionConfig = homeConfiguration.cardTransitionMotionConfig
    val cardTransitionCustomDraft by remember(context) {
        SettingsManager.getCardTransitionCustomDraft(context)
    }.collectAsStateWithLifecycle(initialValue = null)
    val videoTransitionCapability = remember(context, transitionWindowConfiguration, transitionMethod, state.cardTransitionEnabled) {
        SystemVideoCardTransition.deviceCapability(context.findHostActivity(), transitionMethod)
    }
    val systemReduceMotion = rememberSystemReduceMotion()
    val lastTransitionMethod by SystemVideoCardTransition.lastOpenedMethod.collectAsStateWithLifecycle()
    val transitionMethodStatus = when {
        systemReduceMotion -> stringResource(R.string.animation_card_transition_source_reduced_motion)
        !state.cardTransitionEnabled -> stringResource(R.string.animation_card_transition_method_disabled)
        !videoTransitionCapability.available &&
            transitionMethod != CardTransitionMethod.AUTO &&
            transitionMethod != CardTransitionMethod.STANDARD ->
            stringResource(R.string.animation_card_transition_source_fallback)
        else -> stringResource(
            R.string.animation_card_transition_method_current,
            stringResource(cardTransitionMethodLabel(videoTransitionCapability.method)),
        )
    }
    val transitionMethodSummary = lastTransitionMethod?.let { last ->
        stringResource(
            R.string.animation_card_transition_method_status,
            transitionMethodStatus,
            stringResource(cardTransitionMethodLabel(last)),
        )
    } ?: transitionMethodStatus
    val cardTransitionMotionSubtitle = when {
        systemReduceMotion -> stringResource(R.string.animation_card_transition_source_reduced_motion)
        !state.cardTransitionEnabled -> stringResource(R.string.animation_card_transition_method_disabled)
        else -> formatCardTransitionMotionSummary(context, cardTransitionMotionConfig)
    }
    val transitionBlurDescription = stringResource(
        when {
            !videoTransitionCapability.available -> R.string.animation_transition_blur_summary
            videoTransitionCapability.method == CardTransitionMethod.ANDROID_SHARED ->
                R.string.animation_transition_blur_shared_supported
            videoTransitionCapability.configurableBlur -> R.string.animation_transition_blur_official_supported
            else -> R.string.animation_transition_blur_official_system
        },
    )
    val settingsContainerMorphEnabled = appNavigationSettings.settingsContainerMorphEnabled
    val fullScreenSwipeBackEnabled by remember(context) { SettingsManager.getFullScreenSwipeBackEnabled(context) }
        .collectAsStateWithLifecycle(initialValue = false)
    val videoFreeDragReturnEnabled by remember(context) { SettingsManager.getVideoFreeDragReturnEnabled(context) }
        .collectAsStateWithLifecycle(initialValue = false)
    val effectiveEntranceSpec = rememberEffectiveEntranceMotionSpec()
    // 开关开着、但有效参数被降级为不动画 → 系统减弱动效在生效。
    val entranceDowngradedBySystem = uiEntranceAnimationEnabled && !effectiveEntranceSpec.animate
    val predictiveBackStyle = remember(appNavigationSettings) {
        BiliPaiPredictiveBackAnimationStyle.fromStorageValue(
            appNavigationSettings.predictiveBackAnimationStyle
        )
    }
    // 设置容器动画两档:容器形变(条目展开为页面)与默认导航转场。
    val settingsContainerMorphOptions = listOf(
        AppSegmentOption(true, stringResource(R.string.animation_settings_container_morph)),
        AppSegmentOption(false, stringResource(R.string.animation_settings_container_default)),
    )
    val predictiveBackStyleOptions = listOf(
            AppSegmentOption(
                value = BiliPaiPredictiveBackAnimationStyle.NONE,
                label = stringResource(R.string.animation_back_style_none),
                description = stringResource(R.string.animation_back_style_none_summary),
            ),
            AppSegmentOption(BiliPaiPredictiveBackAnimationStyle.AOSP, "AOSP"),
            AppSegmentOption(BiliPaiPredictiveBackAnimationStyle.MIUIX, "Miuix"),
            AppSegmentOption(BiliPaiPredictiveBackAnimationStyle.SCALE, stringResource(R.string.animation_back_style_scale)),
            AppSegmentOption(BiliPaiPredictiveBackAnimationStyle.CLASSIC, stringResource(R.string.animation_back_style_classic)),
            AppSegmentOption(BiliPaiPredictiveBackAnimationStyle.FADE, stringResource(R.string.animation_page_fade)),
            AppSegmentOption(BiliPaiPredictiveBackAnimationStyle.FADE_IN, stringResource(R.string.animation_page_fade_in)),
            AppSegmentOption(BiliPaiPredictiveBackAnimationStyle.RIGHT_TO_LEFT, stringResource(R.string.animation_page_right_to_left)),
            AppSegmentOption(BiliPaiPredictiveBackAnimationStyle.LEFT_TO_RIGHT, stringResource(R.string.animation_page_left_to_right)),
            AppSegmentOption(BiliPaiPredictiveBackAnimationStyle.UP_TO_DOWN, stringResource(R.string.animation_page_up_to_down)),
            AppSegmentOption(BiliPaiPredictiveBackAnimationStyle.DOWN_TO_UP, stringResource(R.string.animation_page_down_to_up)),
            AppSegmentOption(BiliPaiPredictiveBackAnimationStyle.RIGHT_TO_LEFT_FADE, stringResource(R.string.animation_page_right_to_left_fade)),
            AppSegmentOption(BiliPaiPredictiveBackAnimationStyle.LEFT_TO_RIGHT_FADE, stringResource(R.string.animation_page_left_to_right_fade)),
            AppSegmentOption(BiliPaiPredictiveBackAnimationStyle.ZOOM, stringResource(R.string.animation_page_zoom)),
            AppSegmentOption(BiliPaiPredictiveBackAnimationStyle.CIRCULAR_REVEAL, stringResource(R.string.animation_page_circular_reveal)),
            AppSegmentOption(BiliPaiPredictiveBackAnimationStyle.IOS, stringResource(R.string.animation_page_ios)),
            AppSegmentOption(BiliPaiPredictiveBackAnimationStyle.SIZE, stringResource(R.string.animation_page_size)),
            AppSegmentOption(BiliPaiPredictiveBackAnimationStyle.SHARED_AXIS, stringResource(R.string.animation_page_shared_axis)),
            AppSegmentOption(
                value = BiliPaiPredictiveBackAnimationStyle.NO_TRANSITION,
                label = stringResource(R.string.animation_page_instant),
                description = stringResource(R.string.animation_page_instant_summary),
            ),
    )
    val predictiveBackExitDirection = remember(appNavigationSettings.predictiveBackExitDirection) {
        BiliPaiPredictiveBackExitDirection.fromStorageValue(
            appNavigationSettings.predictiveBackExitDirection
        )
    }
    val predictiveBackExitDirectionOptions = listOf(
            AppSegmentOption(BiliPaiPredictiveBackExitDirection.FOLLOW_GESTURE, stringResource(R.string.animation_exit_follow_gesture)),
            AppSegmentOption(BiliPaiPredictiveBackExitDirection.ALWAYS_RIGHT, stringResource(R.string.animation_exit_always_right)),
            AppSegmentOption(BiliPaiPredictiveBackExitDirection.ALWAYS_LEFT, stringResource(R.string.animation_exit_always_left)),
    )
    SettingsSectionFocusEffect(
        listState = listState,
        target = SettingsSearchTarget.ANIMATION,
        sectionKeys = animationSettingsScrollItemKeys(advancedOnly),
        legacyKeys = mapOf(
            SettingsSearchFocusIds.ANIMATION_START to "animation_page_title",
            SettingsSearchFocusIds.ANIMATION_VISUAL_EFFECTS to "animation_glass_title",
        ),
    )

    EntranceGroup {
    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = LocalSettingsTopContentPadding.current,
            bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
        )
    ) {

            item(key = "animation_glass_title") {
                Box(modifier = Modifier.entrance()) {
                    AppPreferenceSectionTitle(if (advancedOnly) stringResource(R.string.animation_glass_advanced_title) else stringResource(R.string.animation_glass_section_title))
                }
            }
            // 标题负责页面入场，预览和模糊分段随滚动直接显示。
            item(key = "animation_glass", contentType = "settings_preference_group") {
                val liquidControlsUseThemeColor by remember(context) { SettingsManager.getLiquidControlsUseThemeColor(context) }
                    .collectAsStateWithLifecycle(initialValue = themeConfiguration.liquidControlsUseThemeColor)
                val themeSwitchTransitionController = com.android.purebilibili.core.theme.LocalThemeSwitchTransitionController.current
                var liquidGlassSwitchAnchorCenter by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Unspecified) }
                AppPreferenceGroup(segment = AppPreferenceGroupSegment.FIRST) {
                    // 液态玻璃总开关唯一入口：独立于 Material 3 / Miuix 底层风格。
                    SettingsItemAnchor("appearance.effective_liquid_glass_enabled") {
                        Box(
                            modifier = Modifier.onGloballyPositioned { coordinates ->
                                liquidGlassSwitchAnchorCenter = coordinates.boundsInWindow().center
                            }
                        ) {
                            AppSwitchPreference(
                                icon = rememberSettingsSemanticIcon(SettingsIconRole.ANDROID_LIQUID_GLASS),
                                title = settingItemTitle("appearance.effective_liquid_glass_enabled"),
                                subtitle = if (isLiquidGlassAvailable) {
                                    context.getString(R.string.appearance_liquid_glass_summary)
                                } else {
                                    context.getString(R.string.appearance_liquid_glass_unsupported)
                                },
                                checked = state.androidNativeLiquidGlassEnabled,
                                onCheckedChange = { enabled ->
                                    if (enabled == state.androidNativeLiquidGlassEnabled) return@AppSwitchPreference
                                    val controller = themeSwitchTransitionController
                                    if (controller != null) {
                                        controller.runTransition(anchorInWindow = liquidGlassSwitchAnchorCenter) {
                                            viewModel.toggleAndroidNativeLiquidGlass(enabled)
                                        }
                                    } else {
                                        viewModel.toggleAndroidNativeLiquidGlass(enabled)
                                    }
                                },
                                enabled = isLiquidGlassAvailable,
                                iconTint = AppContentColors.secondaryText()
                            )
                        }
                    }
                    AppPreferenceDivider()
                    com.android.purebilibili.feature.settings.LiquidGlassScenePreference(
                        enabled = state.androidNativeLiquidGlassEnabled && isLiquidGlassAvailable,
                        supported = isLiquidGlassAvailable,
                    )
                    AppPreferenceDivider()
                    SettingsItemAnchor("appearance.liquid_controls_use_theme_color") {
                        AppSwitchPreference(
                            icon = rememberSettingsSemanticIcon(SettingsIconRole.LIQUID_CONTROLS_THEME_COLOR),
                            title = context.getString(R.string.appearance_liquid_controls_theme_title),
                            subtitle = context.getString(R.string.appearance_liquid_controls_theme_summary),
                            checked = liquidControlsUseThemeColor,
                            enabled = state.androidNativeLiquidGlassEnabled && isLiquidGlassAvailable,
                            onCheckedChange = { enabled ->
                                scope.launch { SettingsManager.setLiquidControlsUseThemeColor(context, enabled) }
                            },
                        )
                    }
                    AppPreferenceDivider()
                    SettingsItemAnchor("appearance.switch_thumb_mode") {
                        val settingsSwitchesUseGlass = isLiquidGlassAvailable && themeConfiguration.liquidGlassEnabled
                        val switchThumbModeAvailable = isLiquidGlassAvailable && (
                            themeConfiguration.liquidGlassEnabled ||
                                themeConfiguration.playerGlassEnabled ||
                                themeConfiguration.popupGlassEnabled
                            )
                        SettingsSingleChoicePreference(
                            icon = rememberSettingsSemanticIcon(SettingsIconRole.SWITCH_THUMB_MODE),
                            title = settingItemTitle("appearance.switch_thumb_mode"),
                            subtitle = stringResource(
                                when {
                                    !isLiquidGlassAvailable -> R.string.appearance_liquid_glass_unsupported
                                    settingsSwitchesUseGlass -> R.string.appearance_switch_thumb_mode_summary
                                    else -> R.string.appearance_switch_thumb_mode_settings_scene_summary
                                }
                            ),
                            options = com.android.purebilibili.core.ui.LiquidSwitchThumbMode.entries.map {
                                AppSegmentOption(it, it.localizedLabel())
                            },
                            selectedValue = themeConfiguration.liquidSwitchThumbMode,
                            enabled = switchThumbModeAvailable,
                            onSelectionChange = { mode ->
                                scope.launch { SettingsManager.setLiquidSwitchThumbMode(context, mode) }
                            },
                        )
                    }
                    AppPreferenceDivider()
                    SettingsItemAnchor("animation.app_navigation_settings.liquid_indicator_wobble_enabled") {
                        AppSwitchPreference(
                            icon = rememberSettingsSemanticIcon(SettingsIconRole.LIQUID_INDICATOR_WOBBLE),
                            title = stringResource(R.string.animation_indicator_wobble_title),
                            subtitle = stringResource(R.string.animation_indicator_wobble_summary),
                            checked = appNavigationSettings.liquidIndicatorWobbleEnabled,
                            enabled = state.androidNativeLiquidGlassEnabled && isLiquidGlassAvailable,
                            onCheckedChange = { enabled ->
                                scope.launch { SettingsManager.setLiquidIndicatorWobbleEnabled(context, enabled) }
                            },
                            iconTint = AppContentColors.secondaryText(),
                        )
                    }
                }
            }
            if (isLiquidGlassAvailable) {
                item(key = ANIMATION_GLASS_PREVIEW, contentType = "settings_preference_group") {
                val previewBottomBarItems = remember(
                    appNavigationSettings.orderedVisibleTabIds,
                    homeConfiguration.isBottomBarSearchEnabled,
                    homeConfiguration.bottomBarSearchLayoutMode,
                ) {
                    resolveBottomBarVisibleItemsForSearchMode(
                        visibleItems = resolveVisibleBottomBarItems(
                            appNavigationSettings.orderedVisibleTabIds
                        ),
                        bottomBarSearchEnabled = homeConfiguration.isBottomBarSearchEnabled,
                        searchLayoutMode = homeConfiguration.bottomBarSearchLayoutMode,
                    )
                }
                val segment = if (advancedOnly) AppPreferenceGroupSegment.LAST else AppPreferenceGroupSegment.MIDDLE
                AppPreferenceGroup(segment = segment) {
                    LiquidGlassAdjustmentPanel(
                        alwaysShowAdvanced = false,
                        persistedProgress = state.liquidGlassProgress,
                        previewImageUri = liquidGlassPreviewImageUri,
                        persistedAdvancedSettings = liquidGlassAdvancedSettings,
                        persistedReadabilityMode = homeConfiguration.liquidGlassReadabilityMode,
                        bottomBarItems = previewBottomBarItems,
                        bottomBarSearchEnabled = state.bottomBarSearchEnabled,
                        onProgressCommitted = viewModel::setLiquidGlassProgress,
                        onPresetCommitted = viewModel::applyLiquidGlassPreset,
                        onPickPreviewImage = pickPreviewImage,
                        onPreviewImageChanged = viewModel::setLiquidGlassPreviewImageUri,
                        advancedSettingSearchToken = focusRequest?.takeIf {
                            it.target == SettingsSearchTarget.ANIMATION && isLiquidGlassAdvancedSetting(it.settingId)
                        }?.token,
                        onAdvancedSettingsCommitted =
                            viewModel::setLiquidGlassAdvancedSettings,
                        onReadabilityModeChanged =
                            viewModel::setLiquidGlassReadabilityMode,
                        onImportSettings = {
                            liquidGlassImportLauncher.launch(
                                arrayOf(
                                    "application/json",
                                    "text/json",
                                    "text/plain",
                                )
                            )
                        },
                        isImportingSettings = isLiquidGlassImporting,
                        onShareSettings = {
                            scope.launch {
                                liquidGlassShareService
                                    .createLiquidGlassShareUri()
                                    .onSuccess { shareUri ->
                                        runCatching {
                                            val shareIntent = Intent(
                                                Intent.ACTION_SEND
                                            ).apply {
                                                type = "application/json"
                                                putExtra(
                                                    Intent.EXTRA_STREAM,
                                                    shareUri,
                                                )
                                                putExtra(
                                                    Intent.EXTRA_TEXT,
                                                    context.getString(
                                                        R.string.animation_glass_share_text,
                                                        context.getString(R.string.animation_effects_title),
                                                        context.getString(R.string.animation_glass_section_title),
                                                    ),
                                                )
                                                addFlags(
                                                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                                                )
                                            }
                                            context.startActivity(
                                                Intent.createChooser(
                                                    shareIntent,
                                                    context.getString(R.string.animation_glass_share_title),
                                                )
                                            )
                                        }.onFailure { error ->
                                            AppStatusPillBus.showOrToast(
                                                context,
                                                error.message ?: context.getString(R.string.animation_glass_share_failed),
                                            )
                                        }
                                    }
                                    .onFailure { error ->
                                        AppStatusPillBus.showOrToast(
                                            context,
                                            error.message ?: context.getString(R.string.animation_glass_export_failed),
                                        )
                                    }
                            }
                        },
                    )
                }
            }
            }
            if (!advancedOnly) {
                item(key = ANIMATION_GLASS_HEADER, contentType = "settings_preference_group") {
                    val progressiveBlurRenderer = if (com.android.purebilibili.feature.home.components.isOfficialProgressiveBlurSupported()) {
                        com.android.purebilibili.core.ui.blur.LocalProgressiveBlurRenderer.current
                    } else {
                        val savedRenderer by remember(context) {
                            com.android.purebilibili.core.store.home.LiquidGlassSettingsStore.observeProgressiveBlurRenderer(context)
                        }.collectAsStateWithLifecycle(
                            initialValue = com.android.purebilibili.core.store.home.ProgressiveBlurRenderer.MIUIX,
                        )
                        savedRenderer
                    }
                    AppPreferenceGroup(segment = AppPreferenceGroupSegment.MIDDLE) {
                        // 磨砂效果 (始终显示)
                        SettingsItemAnchor("animation.header_blur_enabled") {
                            AppSwitchPreference(
                                icon = rememberSettingsSemanticIcon(SettingsIconRole.TOP_BAR_BLUR),
                                title = localizedAnimationSettingTitle("animation.header_blur_enabled"),
                                subtitle = stringResource(R.string.animation_header_blur_summary),
                                checked = state.headerBlurEnabled,
                                onCheckedChange = { viewModel.toggleHeaderBlur(it) },
                                iconTint = AppContentColors.secondaryText()
                            )
                        }
                        AppPreferenceDivider()
                        SettingsItemAnchor("animation.progressive_top_blur_enabled") {
                            AppSwitchPreference(
                                icon = rememberSettingsSemanticIcon(SettingsIconRole.PROGRESSIVE_TOP_BLUR),
                                title = localizedAnimationSettingTitle("animation.progressive_top_blur_enabled"),
                                subtitle = stringResource(R.string.animation_progressive_blur_summary),
                                checked = state.progressiveTopBlurEnabled,
                                onCheckedChange = { viewModel.toggleProgressiveTopBlur(it) },
                                titleTrailingContent = {
                                    ProgressiveBlurComparisonPreviewEntry(liquidGlassAdvancedSettings)
                                },
                                iconTint = AppContentColors.secondaryText()
                            )
                        }
                        AppPreferenceDivider()
                        SettingsItemAnchor(PROGRESSIVE_BLUR_RENDERER_SETTING_ID) {
                            SettingsSingleChoicePreference(
                                icon = rememberSettingsSemanticIcon(SettingsIconRole.PROGRESSIVE_BLUR_RENDERER),
                                title = settingItemTitle(PROGRESSIVE_BLUR_RENDERER_SETTING_ID, context),
                                subtitle = if (!state.progressiveTopBlurEnabled) {
                                    stringResource(R.string.animation_progressive_renderer_enable_first)
                                } else {
                                    stringResource(
                                        if (com.android.purebilibili.feature.home.components.isOfficialProgressiveBlurSupported())
                                            R.string.animation_progressive_renderer_summary
                                        else R.string.animation_progressive_renderer_fallback_summary,
                                    )
                                },
                                options = listOf(
                                    AppSegmentOption(
                                        com.android.purebilibili.core.store.home.ProgressiveBlurRenderer.MIUIX,
                                        "Miuix",
                                        description = stringResource(R.string.animation_progressive_renderer_miuix_description),
                                    ),
                                    AppSegmentOption(
                                        com.android.purebilibili.core.store.home.ProgressiveBlurRenderer.ANDROID,
                                        stringResource(R.string.animation_progressive_renderer_android),
                                        description = stringResource(R.string.animation_progressive_renderer_android_description),
                                    ),
                                ),
                                selectedValue = progressiveBlurRenderer,
                                enabled = state.progressiveTopBlurEnabled,
                                onSelectionChange = { renderer ->
                                    scope.launch {
                                        com.android.purebilibili.core.store.home.LiquidGlassSettingsStore
                                            .setProgressiveBlurRenderer(context, renderer)
                                    }
                                },
                                iconTint = AppContentColors.secondaryText(),
                            )
                        }
                        AppPreferenceDivider()
                        SettingsItemAnchor("animation.progressive_top_fade_enabled") {
                            AppSwitchPreference(
                                icon = rememberSettingsSemanticIcon(SettingsIconRole.PROGRESSIVE_TOP_FADE),
                                title = localizedAnimationSettingTitle("animation.progressive_top_fade_enabled"),
                                subtitle = if (state.headerBlurEnabled) {
                                    stringResource(R.string.w9u_require_header_blur_off)
                                } else {
                                    stringResource(R.string.animation_progressive_fade_summary)
                                },
                                checked = state.progressiveTopFadeEnabled,
                                enabled = !state.headerBlurEnabled,
                                onCheckedChange = { viewModel.toggleProgressiveTopFade(it) },
                                iconTint = AppContentColors.secondaryText()
                            )
                        }
                    }
                }
                item(key = ANIMATION_GLASS_SURFACES, contentType = "settings_preference_group") {
                    val videoTransitionRealtimeBlurEnabled by remember(context) { SettingsManager.getVideoTransitionRealtimeBlurEnabled(context) }
                        .collectAsStateWithLifecycle(initialValue = false)
                    val homeCardFrostedGlassEnabled = homeConfiguration.homeCardFrostedGlassEnabled
                    AppPreferenceGroup(segment = AppPreferenceGroupSegment.LAST) {
                        SettingsItemAnchor("animation.bottom_bar_blur_enabled") {
                            AppSwitchPreference(
                                icon = rememberSettingsSemanticIcon(SettingsIconRole.BOTTOM_BAR_BLUR),
                                title = localizedAnimationSettingTitle("animation.bottom_bar_blur_enabled"),
                                subtitle = stringResource(R.string.animation_bottom_blur_summary),
                                checked = state.bottomBarBlurEnabled,
                                onCheckedChange = { viewModel.toggleBottomBarBlur(it) },
                                iconTint = AppContentColors.secondaryText()
                            )
                        }
                        // 页面与卡片材质模糊共用此分组。
                        AppPreferenceDivider()
                        SettingsItemAnchor("appearance.home_card_frosted_glass_enabled") {
                            AppSwitchPreference(
                                icon = rememberSettingsSemanticIcon(SettingsIconRole.HOME_INFO_GLASS),
                                title = settingItemTitle("appearance.home_card_frosted_glass_enabled"),
                                subtitle = if (homeCardFrostedGlassEnabled) {
                                    context.getString(R.string.appearance_wallpaper_card_blur_on)
                                } else {
                                    context.getString(R.string.appearance_wallpaper_card_blur_off)
                                },
                                checked = homeCardFrostedGlassEnabled,
                                onCheckedChange = {
                                    scope.launch {
                                        SettingsManager.setHomeCardFrostedGlassEnabled(context, it)
                                    }
                                },
                                iconTint = AppContentColors.secondaryText()
                            )
                        }

                        AppPreferenceDivider()
                        SettingsItemAnchor("animation.video_transition_realtime_blur_enabled") {
                            AppSwitchPreference(
                                icon = rememberSettingsSemanticIcon(SettingsIconRole.WALLPAPER_EFFECT),
                                title = localizedAnimationSettingTitle("animation.video_transition_realtime_blur_enabled"),
                                subtitle = transitionBlurDescription,
                                checked = videoTransitionRealtimeBlurEnabled,
                                onCheckedChange = { viewModel.toggleVideoTransitionRealtimeBlur(it) },
                                iconTint = AppContentColors.secondaryText()
                            )
                        }

                        // 模糊强度（仅在任意模糊开启时显示）
                        if (state.headerBlurEnabled || state.progressiveTopBlurEnabled || state.bottomBarBlurEnabled) {
                            AppPreferenceDivider()
                            SettingsItemAnchor("animation.blur_intensity") {
                                BlurIntensitySelector(
                                    selectedIntensity = state.blurIntensity,
                                    onIntensityChange = { viewModel.setBlurIntensity(it) }
                                )
                            }
                        }
                    }
                }
            //  过渡动画
            item(key = "animation_card_title") {
                Box(modifier = Modifier.entrance()) {
                    SettingsCardPreviewGroupHeader(
                        enabledStates = mapOf(
                            SettingsFeaturePreview.CARD_ENTRANCE to state.cardAnimationEnabled,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            item(key = "animation_card") {
                Box(modifier = Modifier.entrance()) {
                    AppPreferenceGroup {
                            SettingsItemAnchor("animation.card_animation_enabled") {
                                AppSwitchPreference(
                                    icon = rememberSettingsSemanticIcon(SettingsIconRole.CARD_ENTRANCE_ANIMATION),
                                title = localizedAnimationSettingTitle("animation.card_animation_enabled"),
                                subtitle = stringResource(R.string.animation_card_entrance_summary),
                                checked = state.cardAnimationEnabled,
                                onCheckedChange = { viewModel.toggleCardAnimation(it) },
                                iconTint = AppContentColors.secondaryText()
                            )
                            }
                        AppPreferenceDivider()
                        SettingsItemAnchor("animation.card_transition_enabled") {
                            AppSwitchPreference(
                                icon = rememberSettingsSemanticIcon(SettingsIconRole.CARD_TRANSITION_ANIMATION),
                                title = localizedAnimationSettingTitle("animation.card_transition_enabled"),
                                subtitle = stringResource(R.string.animation_card_transition_summary),
                                checked = state.cardTransitionEnabled,
                                onCheckedChange = { enabled -> viewModel.toggleCardTransition(enabled) },
                                iconTint = AppContentColors.secondaryText()
                            )
                        }
                        AppPreferenceDivider()

                        SettingsItemAnchor(CARD_TRANSITION_METHOD_SETTING_ID) {
                            SettingsSingleChoicePreference(
                                icon = rememberSettingsSemanticIcon(SettingsIconRole.CARD_TRANSITION_METHOD),
                                title = stringResource(R.string.animation_card_transition_method_title),
                                subtitle = transitionMethodSummary,
                                options = CardTransitionMethod.entries.map { method ->
                                    AppSegmentOption(
                                        value = method,
                                        label = stringResource(cardTransitionMethodLabel(method)),
                                        description = when (method) {
                                            CardTransitionMethod.AUTO -> stringResource(R.string.animation_card_transition_method_auto_summary)
                                            CardTransitionMethod.XIAOMI_ROUNDED -> stringResource(R.string.animation_card_transition_method_xiaomi_summary)
                                            CardTransitionMethod.ANDROID_SHARED -> stringResource(R.string.animation_card_transition_method_android_shared_summary)
                                            else -> null
                                        },
                                    )
                                },
                                selectedValue = transitionMethod,
                                enabled = state.cardTransitionEnabled,
                                onSelectionChange = { method ->
                                    scope.launch { SettingsManager.setCardTransitionMethod(context, method) }
                                },
                                iconTint = AppContentColors.secondaryText(),
                            )
                        }
                        AppPreferenceDivider()

                        SettingsItemAnchor(CARD_TRANSITION_MOTION_SETTING_ID) {
                            AppPreference(
                                icon = rememberSettingsSemanticIcon(SettingsIconRole.CARD_TRANSITION_MOTION),
                                title = stringResource(R.string.animation_card_transition_motion_title),
                                subtitle = cardTransitionMotionSubtitle,
                                onClick = if (state.cardTransitionEnabled) {
                                    { showCardTransitionMotionDialog = true }
                                } else {
                                    null
                                },
                                showChevron = state.cardTransitionEnabled,
                                iconTint = AppContentColors.secondaryText(),
                            )
                        }
                        AppPreferenceDivider()

                        SettingsItemAnchor(CARD_REMOVAL_DISSOLVE_SETTING_ID) {
                            SettingsSingleChoicePreference(
                                icon = rememberSettingsSemanticIcon(SettingsIconRole.CARD_REMOVAL_DISSOLVE),
                                title = stringResource(R.string.animation_card_removal_dissolve_title),
                                subtitle = stringResource(R.string.animation_card_removal_dissolve_summary),
                                options = CardRemovalDissolveMode.entries.map { mode ->
                                    AppSegmentOption(mode, stringResource(cardRemovalDissolveModeLabel(mode)))
                                },
                                selectedValue = homeConfiguration.cardRemovalDissolveMode,
                                onSelectionChange = { mode ->
                                    scope.launch {
                                        SettingsManager.setCardRemovalDissolveMode(context, mode)
                                    }
                                },
                                iconTint = AppContentColors.secondaryText()
                            )
                        }
                        AppPreferenceDivider()

                        SettingsItemAnchor("animation.app_navigation_settings.settings_container_morph_enabled") {
                            SettingsSingleChoicePreference(
                                icon = rememberSettingsSemanticIcon(SettingsIconRole.SETTINGS_CONTAINER_MORPH),
                                title = stringResource(R.string.animation_settings_container_title),
                                subtitle = stringResource(R.string.animation_settings_container_summary),
                                options = settingsContainerMorphOptions,
                                selectedValue = settingsContainerMorphEnabled,
                                onSelectionChange = { enabled ->
                                    scope.launch {
                                        SettingsManager.setSettingsContainerMorphEnabled(context, enabled)
                                    }
                                },
                                iconTint = AppContentColors.secondaryText()
                            )
                        }
                        AppPreferenceDivider()
                        SettingsItemAnchor("animation.predictive_back_enabled") {
                            AppSwitchPreference(
                                icon = rememberSettingsSemanticIcon(SettingsIconRole.PREDICTIVE_BACK_GESTURE),
                                title = settingItemTitle("animation.predictive_back_enabled"),
                                subtitle = stringResource(R.string.animation_predictive_back_summary),
                                checked = appNavigationSettings.predictiveBackEnabled,
                                onCheckedChange = { enabled ->
                                    scope.launch { SettingsManager.setPredictiveBackEnabled(context, enabled) }
                                },
                                iconTint = AppContentColors.secondaryText(),
                            )
                        }
                        AppPreferenceDivider()
                        SettingsItemAnchor("animation.page_transition_style") {
                            SettingsSingleChoicePreference(
                                icon = rememberSettingsSemanticIcon(SettingsIconRole.PREDICTIVE_BACK),
                                title = stringResource(R.string.animation_back_title),
                                subtitle = stringResource(R.string.animation_back_summary),
                                options = predictiveBackStyleOptions,
                                selectedValue = predictiveBackStyle,
                                onSelectionChange = { style ->
                                    scope.launch {
                                        SettingsManager.setPredictiveBackAnimationStyle(
                                            context,
                                            style.storageValue,
                                        )
                                    }
                                },
                                iconTint = AppContentColors.secondaryText()
                            )
                        }
                        if (predictiveBackStyle == BiliPaiPredictiveBackAnimationStyle.MIUIX) {
                            AppPreferenceDivider()
                            SettingsItemAnchor("animation.back_preview_progress") {
                                AppSliderDialogPreference(
                                    title = stringResource(R.string.animation_back_preview_title),
                                    subtitle = stringResource(R.string.animation_back_preview_summary),
                                    value = appNavigationSettings
                                        .miuixPredictiveBackMaxProgressPercent
                                        .toFloat(),
                                    onValueChange = { value ->
                                        scope.launch {
                                            SettingsManager.setMiuixPredictiveBackMaxProgressPercent(
                                                context,
                                                value.roundToInt(),
                                            )
                                        }
                                    },
                                    valueRange = 0f..100f,
                                    steps = 99,
                                    valueFormatter = { value -> "${value.roundToInt()}%" },
                                )
                            }
                        }
                        if (predictiveBackStyle != BiliPaiPredictiveBackAnimationStyle.NONE &&
                            predictiveBackStyle != BiliPaiPredictiveBackAnimationStyle.NO_TRANSITION
                        ) {
                            AppPreferenceDivider()
                            SettingsItemAnchor("animation.app_navigation_settings.miuix_transition_blur_enabled") {
                                AppSwitchPreference(
                                    icon = rememberSettingsSemanticIcon(
                                        SettingsIconRole.MIUIX_TRANSITION_BLUR
                                    ),
                                    title = localizedAnimationSettingTitle("animation.app_navigation_settings.miuix_transition_blur_enabled"),
                                    subtitle = if (appNavigationSettings.miuixTransitionBlurEnabled) {
                                        stringResource(R.string.animation_back_blur_on)
                                    } else {
                                        stringResource(R.string.animation_back_blur_off)
                                    },
                                    checked = appNavigationSettings.miuixTransitionBlurEnabled,
                                    onCheckedChange = { enabled ->
                                        scope.launch {
                                            SettingsManager.setMiuixTransitionBlurEnabled(
                                                context,
                                                enabled,
                                            )
                                        }
                                    },
                                    iconTint = AppContentColors.secondaryText(),
                                )
                            }
                        }
                        if (predictiveBackStyle == BiliPaiPredictiveBackAnimationStyle.SCALE) {
                            AppPreferenceDivider()
                            SettingsItemAnchor("animation.back_exit_direction") {
                                SettingsSingleChoicePreference(
                                    icon = rememberSettingsSemanticIcon(SettingsIconRole.EXIT_DIRECTION),
                                    title = stringResource(R.string.animation_exit_direction_title),
                                    subtitle = stringResource(R.string.animation_exit_direction_summary),
                                    options = predictiveBackExitDirectionOptions,
                                    selectedValue = predictiveBackExitDirection,
                                    onSelectionChange = { direction ->
                                        scope.launch {
                                            SettingsManager.setPredictiveBackExitDirection(
                                                context,
                                                direction.storageValue,
                                            )
                                        }
                                    },
                                )
                            }
                        }
                        AppPreferenceDivider()
                        SettingsItemAnchor("animation.full_screen_swipe_back_enabled") {
                            AppSwitchPreference(
                                icon = rememberSettingsSemanticIcon(SettingsIconRole.FULLSCREEN_SWIPE_BACK),
                                title = localizedAnimationSettingTitle("animation.full_screen_swipe_back_enabled"),
                                subtitle = if (fullScreenSwipeBackEnabled) {
                                    stringResource(R.string.animation_fullscreen_swipe_back_on)
                                } else {
                                    stringResource(R.string.animation_fullscreen_swipe_back_off)
                                },
                                checked = fullScreenSwipeBackEnabled,
                                enabled = appNavigationSettings.predictiveBackEnabled,
                                onCheckedChange = { enabled ->
                                    scope.launch {
                                        SettingsManager.setFullScreenSwipeBackEnabled(context, enabled)
                                    }
                                },
                                iconTint = AppContentColors.secondaryText()
                            )
                        }
                        AppPreferenceDivider()
                        SettingsItemAnchor("animation.video_free_drag_return_enabled") {
                            AppSwitchPreference(
                                icon = rememberSettingsSemanticIcon(SettingsIconRole.VIDEO_FREE_DRAG_RETURN),
                                title = localizedAnimationSettingTitle("animation.video_free_drag_return_enabled"),
                                subtitle = when {
                                    systemReduceMotion -> stringResource(R.string.animation_card_transition_source_reduced_motion)
                                    !state.cardTransitionEnabled -> stringResource(R.string.animation_card_transition_method_disabled)
                                    videoFreeDragReturnEnabled -> stringResource(R.string.animation_video_free_drag_return_on)
                                    else -> stringResource(R.string.animation_video_free_drag_return_off)
                                },
                                checked = videoFreeDragReturnEnabled,
                                enabled = state.cardTransitionEnabled && !systemReduceMotion,
                                onCheckedChange = { enabled ->
                                    scope.launch {
                                        SettingsManager.setVideoFreeDragReturnEnabled(context, enabled)
                                    }
                                },
                                iconTint = AppContentColors.secondaryText()
                            )
                        }
                        AppPreferenceDivider()
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                        ) {
                            AppText(
                                text = stringResource(R.string.animation_home_motion_title),
                                style = MaterialTheme.typography.labelSmall,
                                color = AppContentColors.secondaryText()
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            AppText(
                                text = motionTierLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = AppContentColors.primaryText()
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            AppText(
                                text = motionTierHint,
                                style = MaterialTheme.typography.bodySmall,
                                color = AppContentColors.secondaryText()
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            AppText(
                                text = stringResource(R.string.animation_home_motion_summary),
                                style = MaterialTheme.typography.bodySmall,
                                color = AppContentColors.secondaryText()
                            )
                        }
                    }
                }
            }

            //  界面动效（全 App 入场）
            item(key = "animation_page_title") {
                Box(modifier = Modifier.entrance()) {
                    AppPreferenceSectionTitle(stringResource(R.string.animation_section_page))
                }
            }
            item(key = "animation_page") {
                Box(modifier = Modifier.entrance()) {
                    AppPreferenceGroup {
                        com.android.purebilibili.feature.settings.ScrollFeedbackPreference()
                        AppPreferenceDivider()
                        SettingsItemAnchor("animation.ui_entrance_animation_enabled") {
                            AppSwitchPreference(
                                icon = rememberSettingsSemanticIcon(SettingsIconRole.UI_ENTRANCE_ANIMATION),
                                title = localizedAnimationSettingTitle("animation.ui_entrance_animation_enabled"),
                                subtitle = stringResource(R.string.animation_ui_entrance_summary),
                                checked = uiEntranceAnimationEnabled,
                                onCheckedChange = { value ->
                                    scope.launch {
                                        SettingsManager.setUiEntranceAnimationEnabled(context, value)
                                    }
                                },
                                iconTint = AppContentColors.secondaryText()
                            )
                        }
                        if (foldableUnfoldEffectSupported) {
                            AppPreferenceDivider()
                            SettingsItemAnchor("animation.foldable_unfold_effect_enabled") {
                                AppSwitchPreference(
                                    icon = rememberSettingsSemanticIcon(SettingsIconRole.FOLDABLE_UNFOLD_EFFECT),
                                    title = localizedAnimationSettingTitle("animation.foldable_unfold_effect_enabled"),
                                    subtitle = stringResource(R.string.animation_foldable_unfold_summary),
                                    checked = foldableUnfoldEffectEnabled,
                                    onCheckedChange = { value ->
                                        scope.launch {
                                            SettingsManager.setFoldableUnfoldEffectEnabled(context, value)
                                        }
                                    },
                                    iconTint = AppContentColors.secondaryText()
                                )
                            }
                            if (foldableUnfoldEffectEnabled) {
                                AppPreferenceDivider()
                                SettingsItemAnchor("animation.foldable_unfold_effect_intensity") {
                                    SettingsSingleChoicePreference(
                                        icon = rememberSettingsSemanticIcon(SettingsIconRole.FOLDABLE_UNFOLD_INTENSITY),
                                        title = localizedAnimationSettingTitle("animation.foldable_unfold_effect_intensity"),
                                        subtitle = when (foldableUnfoldEffectIntensity) {
                                            com.android.purebilibili.core.ui.foldable.FoldableUnfoldFrostIntensity.GENTLE ->
                                                stringResource(R.string.animation_foldable_unfold_intensity_gentle_summary)
                                            com.android.purebilibili.core.ui.foldable.FoldableUnfoldFrostIntensity.STANDARD ->
                                                stringResource(R.string.animation_foldable_unfold_intensity_standard_summary)
                                            com.android.purebilibili.core.ui.foldable.FoldableUnfoldFrostIntensity.RICH ->
                                                stringResource(R.string.animation_foldable_unfold_intensity_rich_summary)
                                        },
                                        options = listOf(
                                            AppSegmentOption(
                                                value = com.android.purebilibili.core.ui.foldable.FoldableUnfoldFrostIntensity.GENTLE,
                                                label = stringResource(R.string.animation_foldable_unfold_intensity_gentle),
                                                description = stringResource(R.string.animation_foldable_unfold_intensity_gentle_summary),
                                            ),
                                            AppSegmentOption(
                                                value = com.android.purebilibili.core.ui.foldable.FoldableUnfoldFrostIntensity.STANDARD,
                                                label = stringResource(R.string.animation_foldable_unfold_intensity_standard),
                                                description = stringResource(R.string.animation_foldable_unfold_intensity_standard_summary),
                                            ),
                                            AppSegmentOption(
                                                value = com.android.purebilibili.core.ui.foldable.FoldableUnfoldFrostIntensity.RICH,
                                                label = stringResource(R.string.animation_foldable_unfold_intensity_rich),
                                                description = stringResource(R.string.animation_foldable_unfold_intensity_rich_summary),
                                            ),
                                        ),
                                        selectedValue = foldableUnfoldEffectIntensity,
                                        onSelectionChange = { intensity ->
                                            scope.launch {
                                                SettingsManager.setFoldableUnfoldEffectIntensity(context, intensity)
                                            }
                                        },
                                        iconTint = AppContentColors.secondaryText(),
                                    )
                                }
                                AppPreferenceDivider()
                                SettingsItemAnchor("animation.foldable_unfold_effect_mode") {
                                    SettingsSingleChoicePreference(
                                        icon = rememberSettingsSemanticIcon(SettingsIconRole.FOLDABLE_UNFOLD_MODE),
                                        title = localizedAnimationSettingTitle("animation.foldable_unfold_effect_mode"),
                                        subtitle = when (foldableUnfoldEffectMode) {
                                            com.android.purebilibili.core.ui.foldable.FoldableUnfoldFoldMode.AUTO ->
                                                stringResource(R.string.animation_foldable_unfold_mode_auto_summary)
                                            com.android.purebilibili.core.ui.foldable.FoldableUnfoldFoldMode.SYMMETRIC ->
                                                stringResource(R.string.animation_foldable_unfold_mode_symmetric_summary)
                                            com.android.purebilibili.core.ui.foldable.FoldableUnfoldFoldMode.SINGLE_LEFT ->
                                                stringResource(R.string.animation_foldable_unfold_mode_single_left_summary)
                                            com.android.purebilibili.core.ui.foldable.FoldableUnfoldFoldMode.SINGLE_RIGHT ->
                                                stringResource(R.string.animation_foldable_unfold_mode_single_right_summary)
                                        },
                                        options = listOf(
                                            AppSegmentOption(
                                                value = com.android.purebilibili.core.ui.foldable.FoldableUnfoldFoldMode.AUTO,
                                                label = stringResource(R.string.animation_foldable_unfold_mode_auto),
                                                description = stringResource(R.string.animation_foldable_unfold_mode_auto_summary),
                                            ),
                                            AppSegmentOption(
                                                value = com.android.purebilibili.core.ui.foldable.FoldableUnfoldFoldMode.SYMMETRIC,
                                                label = stringResource(R.string.animation_foldable_unfold_mode_symmetric),
                                                description = stringResource(R.string.animation_foldable_unfold_mode_symmetric_summary),
                                            ),
                                            AppSegmentOption(
                                                value = com.android.purebilibili.core.ui.foldable.FoldableUnfoldFoldMode.SINGLE_LEFT,
                                                label = stringResource(R.string.animation_foldable_unfold_mode_single_left),
                                                description = stringResource(R.string.animation_foldable_unfold_mode_single_left_summary),
                                            ),
                                            AppSegmentOption(
                                                value = com.android.purebilibili.core.ui.foldable.FoldableUnfoldFoldMode.SINGLE_RIGHT,
                                                label = stringResource(R.string.animation_foldable_unfold_mode_single_right),
                                                description = stringResource(R.string.animation_foldable_unfold_mode_single_right_summary),
                                            ),
                                        ),
                                        selectedValue = foldableUnfoldEffectMode,
                                        onSelectionChange = { mode ->
                                            scope.launch {
                                                SettingsManager.setFoldableUnfoldEffectMode(context, mode)
                                            }
                                        },
                                        iconTint = AppContentColors.secondaryText(),
                                    )
                                }
                                AppPreferenceDivider()
                                FoldableUnfoldLivePreviewCard(
                                    intensity = foldableUnfoldEffectIntensity,
                                    foldMode = foldableUnfoldEffectMode,
                                    onOpenDiagnostics = { showFoldableDiagnosticsSheet = true },
                                )
                            }
                            AppPreferenceDivider()
                            SettingsItemAnchor("animation.foldable_unfold_diagnostics") {
                                AppPreference(
                                    icon = rememberSettingsSemanticIcon(SettingsIconRole.FOLDABLE_UNFOLD_DIAGNOSTICS),
                                    title = localizedAnimationSettingTitle("animation.foldable_unfold_diagnostics"),
                                    subtitle = rememberFoldableDiagnosticsEntrySubtitle(),
                                    onClick = { showFoldableDiagnosticsSheet = true },
                                    iconTint = AppContentColors.secondaryText(),
                                )
                            }
                        }
                        AppPreferenceDivider()
                        SettingsItemAnchor("animation.global_drag_feedback_enabled") {
                            AppSwitchPreference(
                                icon = rememberSettingsSemanticIcon(SettingsIconRole.DRAG_FEEDBACK),
                                title = localizedAnimationSettingTitle("animation.global_drag_feedback_enabled"),
                                subtitle = stringResource(R.string.animation_drag_feedback_summary),
                                checked = globalDragFeedbackEnabled,
                                onCheckedChange = { value ->
                                    scope.launch { SettingsManager.setGlobalDragFeedbackEnabled(context, value) }
                                },
                                iconTint = AppContentColors.secondaryText(),
                            )
                        }
                        AppPreferenceDivider()
                        SettingsItemAnchor("animation.external_drag_share_enabled") {
                            AppSwitchPreference(
                                icon = rememberSettingsSemanticIcon(SettingsIconRole.SETTINGS_SHARE),
                                title = settingItemTitle("animation.external_drag_share_enabled"),
                                subtitle = if (externalDragShareEnabled) {
                                    stringResource(R.string.animation_external_drag_share_on)
                                } else {
                                    stringResource(R.string.animation_external_drag_share_off)
                                },
                                checked = externalDragShareEnabled,
                                onCheckedChange = { value ->
                                    scope.launch { SettingsManager.setExternalDragShareEnabled(context, value) }
                                },
                                iconTint = AppContentColors.secondaryText(),
                            )
                        }
                        AppPreferenceDivider()
                        SettingsItemAnchor("animation.status_pill_enabled") {
                            AppSwitchPreference(
                                icon = rememberSettingsSemanticIcon(SettingsIconRole.STATUS_PILL),
                                title = settingItemTitle("animation.status_pill_enabled"),
                                subtitle = if (statusPillEnabled) {
                                    "应用内短提示以顶部胶囊呈现并支持上滑关闭"
                                } else {
                                    "已关闭，应用内短提示恢复使用系统原生 Toast"
                                },
                                checked = statusPillEnabled,
                                onCheckedChange = { value ->
                                    scope.launch { SettingsManager.setStatusPillEnabled(context, value) }
                                },
                                iconTint = AppContentColors.secondaryText(),
                            )
                        }
                        AppPreferenceDivider()
                        SettingsItemAnchor("animation.modal_sheet_depth_enabled") {
                            AppSwitchPreference(
                                icon = rememberSettingsSemanticIcon(SettingsIconRole.MODAL_SHEET_DEPTH),
                                title = settingItemTitle("animation.modal_sheet_depth_enabled"),
                                subtitle = if (modalSheetDepthEnabled) {
                                    "Miuix 与液态玻璃下打开大屏底部弹窗时，底层页面随拖动微缩退让"
                                } else {
                                    "关闭后底层页面保持静态，不随底部弹窗缩放"
                                },
                                checked = modalSheetDepthEnabled,
                                onCheckedChange = { value ->
                                    scope.launch { SettingsManager.setModalSheetDepthEnabled(context, value) }
                                },
                                iconTint = AppContentColors.secondaryText(),
                            )
                        }
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            AppPreferenceDivider()
                            SettingsItemAnchor("animation.interactive_ime_scroll_enabled") {
                                AppSwitchPreference(
                                    icon = rememberSettingsSemanticIcon(SettingsIconRole.INTERACTIVE_IME_SCROLL),
                                    title = settingItemTitle("animation.interactive_ime_scroll_enabled"),
                                    subtitle = if (interactiveImeScrollEnabled) {
                                        "私信等对话列表支持手指沿边缘推拉收放软键盘"
                                    } else {
                                        "关闭后仅按系统默认方式弹出与收起软键盘"
                                    },
                                    checked = interactiveImeScrollEnabled,
                                    onCheckedChange = { value ->
                                        scope.launch { SettingsManager.setInteractiveImeScrollEnabled(context, value) }
                                    },
                                    iconTint = AppContentColors.secondaryText(),
                                )
                            }
                        }
                        AppPreferenceDivider()
                        SettingsItemAnchor("animation.seek_preview_pendulum_enabled") {
                            AppSwitchPreference(
                                icon = rememberSettingsSemanticIcon(SettingsIconRole.SEEK_PREVIEW_PENDULUM),
                                title = settingItemTitle("animation.seek_preview_pendulum_enabled"),
                                subtitle = if (seekPreviewPendulumEnabled) {
                                    "拖动视频进度条时，预览气泡按拖动速度轻度惯性倾斜"
                                } else {
                                    "关闭后进度条预览气泡保持水平稳定"
                                },
                                checked = seekPreviewPendulumEnabled,
                                onCheckedChange = { value ->
                                    scope.launch { SettingsManager.setSeekPreviewPendulumEnabled(context, value) }
                                },
                                iconTint = AppContentColors.secondaryText(),
                            )
                        }
                        AppPreferenceDivider()
                        SettingsItemAnchor("animation.haptic_feedback_enabled") {
                            AppSwitchPreference(
                                icon = rememberSettingsSemanticIcon(SettingsIconRole.HAPTIC_FEEDBACK),
                                title = localizedAnimationSettingTitle("animation.haptic_feedback_enabled"),
                                subtitle = stringResource(R.string.animation_haptic_summary),
                                checked = state.hapticFeedbackEnabled,
                                onCheckedChange = viewModel::toggleHapticFeedback,
                                iconTint = AppContentColors.secondaryText(),
                            )
                        }
                        if (state.hapticFeedbackEnabled) {
                            AppPreferenceDivider()
                            SettingsItemAnchor(HAPTIC_TEXTURE_SETTING_ID) {
                                SettingsSingleChoicePreference(
                                    icon = rememberSettingsSemanticIcon(SettingsIconRole.HAPTIC_TEXTURE),
                                    title = localizedAnimationSettingTitle(HAPTIC_TEXTURE_SETTING_ID),
                                    subtitle = hapticTexture.localizedDescription(),
                                    options = com.android.purebilibili.core.ui.AppHapticTexture.entries.map { texture ->
                                        AppSegmentOption(
                                            value = texture,
                                            label = texture.localizedLabel(),
                                            description = texture.localizedDescription(),
                                        )
                                    },
                                    selectedValue = hapticTexture,
                                    onSelectionChange = { selected ->
                                        com.android.purebilibili.core.ui.AppActionHaptics.dispatch {
                                            com.android.purebilibili.core.ui.performRichHapticFeedback(
                                                view = previewView,
                                                pattern = com.android.purebilibili.core.ui.AppRichHapticPattern.ACTION_CONFIRM,
                                                texture = selected,
                                            )
                                        }
                                        scope.launch { SettingsManager.setHapticTexture(context, selected) }
                                    },
                                    iconTint = AppContentColors.secondaryText(),
                                )
                            }
                            AppPreferenceDivider()
                            HapticScenePreference(enabled = true)
                        }
                        // 「点按文字复制」唯一入口位于「界面外观 -> 文字与显示大小」。
                        // 加载占位动画不是玻璃/模糊效果,归入页面动效分组。
                        AppPreferenceDivider()
                        SettingsItemAnchor("animation.skeleton_breathing_enabled") {
                            AppSwitchPreference(
                                icon = rememberSettingsSemanticIcon(SettingsIconRole.SKELETON_BREATHING),
                                title = localizedAnimationSettingTitle("animation.skeleton_breathing_enabled"),
                                subtitle = stringResource(R.string.animation_skeleton_summary),
                                checked = skeletonBreathingEnabled,
                                onCheckedChange = { enabled ->
                                    scope.launch {
                                        com.android.purebilibili.core.store.SkeletonSettingsStore
                                            .setBreathingEnabled(context, enabled)
                                    }
                                },
                                iconTint = AppContentColors.secondaryText(),
                            )
                        }
                        if (entranceDowngradedBySystem) {
                            AppPreferenceDivider()
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp)
                            ) {
                                AppText(
                                    text = stringResource(R.string.animation_reduced_motion_notice),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AppContentColors.secondaryText()
                                )
                            }
                        }
                    }
                }
            }

            }

            //  提示
            if (!advancedOnly) {
            item {
                Box(modifier = Modifier.entrance()) {
                    AppSurface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        shape = AppShapes.container(ContainerLevel.Card),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AppIcon(
                                rememberSettingsVector(R.drawable.ph_lightbulb_24, R.drawable.ms_lightbulb_24),
                                contentDescription = null,
                                tint = warningTint,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            AppText(
                                text = stringResource(R.string.animation_performance_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = AppContentColors.secondaryText()
                            )
                        }
                    }
                }
            }

            }
            item { Spacer(modifier = Modifier.height(32.dp)) }
        }
    }

    val importSession = pendingLiquidGlassImport
    if (importSession != null) {
        val importCount = remember(importSession) {
            flattenSettingsShareSections(importSession.profile.sections).size
        }
        AppAlertDialog(
            onDismissRequest = {
                if (!isLiquidGlassImporting) pendingLiquidGlassImport = null
            },
            title = {
                AppText(
                    text = stringResource(R.string.animation_import_title),
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppText(
                        text = stringResource(R.string.animation_import_profile, importSession.profile.profileName),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    AppText(
                        text = stringResource(R.string.animation_import_details, importCount),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    AppText(
                        text = stringResource(R.string.animation_import_unchanged),
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.link(),
                    )
                }
            },
            confirmButton = {
                AppDialogAction(
                    onClick = {
                        if (isLiquidGlassImporting) return@AppDialogAction
                        scope.launch {
                            isLiquidGlassImporting = true
                            try {
                                liquidGlassShareService.applyLiquidGlassImport(importSession)
                                    .onSuccess { result ->
                                        pendingLiquidGlassImport = null
                                        AppStatusPillBus.showOrToast(
                                            context,
                                            context.getString(R.string.animation_import_success, result.appliedKeys.size),
                                        )
                                    }
                                    .onFailure { error ->
                                        AppStatusPillBus.showOrToast(
                                            context,
                                            error.message ?: context.getString(R.string.animation_glass_import_failed),
                                        )
                                    }
                            } finally {
                                isLiquidGlassImporting = false
                            }
                        }
                    },
                ) {
                    AppText(if (isLiquidGlassImporting) stringResource(R.string.animation_import_applying) else stringResource(R.string.animation_import_confirm))
                }
            },
            dismissButton = {
                AppDialogAction(
                    onClick = {
                        if (!isLiquidGlassImporting) pendingLiquidGlassImport = null
                    },
                ) {
                    AppText(stringResource(R.string.common_cancel))
                }
            },
        )
    }

    if (showFoldableDiagnosticsSheet) {
        FoldableUnfoldDiagnosticsSheet(
            onDismiss = { showFoldableDiagnosticsSheet = false },
        )
    }

    if (showCardTransitionMotionDialog) {
        CardTransitionMotionDialog(
            initialConfig = cardTransitionMotionConfig,
            initialCustomConfig = cardTransitionCustomDraft,
            usesSystemWindow = videoTransitionCapability.usesSystemWindow,
            onDismiss = { showCardTransitionMotionDialog = false },
            onConfirm = { updated ->
                SettingsManager.setCardTransitionMotionConfig(context, updated)
                showCardTransitionMotionDialog = false
            },
        )
    }
}

@Composable
private fun rememberGlassPreviewImagePicker(viewModel: SettingsViewModel): () -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val picker = rememberLauncherForActivityResult(PickGalleryVisualMedia()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                try {
                    context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                } catch (_: SecurityException) {
                    // 部分相册仅提供本次预览的临时读取授权。
                }
            }
            viewModel.setLiquidGlassPreviewImageUri(uri.toString())
        }
    }
    return { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
}
