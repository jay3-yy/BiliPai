package com.android.purebilibili.feature.settings

import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import com.android.purebilibili.core.theme.LocalAppUiStyle
import com.android.purebilibili.core.theme.AppUiStyle
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppSpacingTokens

import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppText

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.rememberScrollState
import com.android.purebilibili.core.ui.components.appVerticalScroll as verticalScroll
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import com.android.purebilibili.core.ui.rememberAppShareIcon
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.purebilibili.R
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.adaptiveSquircleBackground
import com.android.purebilibili.core.ui.AppSemanticAccentRole
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.theme.*
import com.android.purebilibili.core.util.EasterEggs
import com.android.purebilibili.core.ui.components.AppAdaptiveSwitch
import com.android.purebilibili.core.ui.components.AppCard
import com.android.purebilibili.core.ui.components.AppCardDefaults
import com.android.purebilibili.core.ui.components.AppCardShape
import com.android.purebilibili.core.ui.components.AppOutlinedButton
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.components.rememberAdaptivePreferenceIconContentColor
import com.android.purebilibili.core.ui.components.rememberAdaptivePreferenceIconContainerColor
import com.android.purebilibili.core.ui.components.rememberAdaptivePreferenceIconTint
import com.android.purebilibili.core.ui.components.rememberAdaptiveListVisualCapabilities
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppDialogAction
import com.android.purebilibili.core.ui.components.AppTextField
import com.android.purebilibili.core.store.NetworkProxyStore
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.network.policy.AppHttpProxySettings
import com.android.purebilibili.core.network.policy.ProxyRouteMode
import com.android.purebilibili.core.network.policy.formatAppHttpProxyEndpoint
import com.android.purebilibili.core.network.policy.formatAppHttpProxySummary
import com.android.purebilibili.core.network.policy.isAppHttpProxyConfigured
import com.android.purebilibili.core.network.policy.parseProxyDomainRules
import com.android.purebilibili.core.network.policy.sanitizeProxyHostInput
import com.android.purebilibili.core.network.policy.sanitizeProxyPortInput
import androidx.compose.ui.draw.alpha
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.feature.dynamic.allDynamicTabSpecs
import com.android.purebilibili.feature.dynamic.shouldAllowDynamicTabVisibilityToggleOff
import kotlin.math.roundToInt

// ═══════════════════════════════════════════════════
//  UI 组件 (Stateless Components)
// ═══════════════════════════════════════════════════

// Delegated to core/ui/components/iOSListComponents.kt
import com.android.purebilibili.core.ui.animation.entrance
import com.android.purebilibili.core.ui.components.AppPreferenceSectionTitle as SettingsSectionTitle
import com.android.purebilibili.core.ui.components.AppPreferenceGroup as SettingsGroup
import com.android.purebilibili.core.ui.components.AppSwitchPreference as SettingSwitchItem
import com.android.purebilibili.core.ui.components.AppPreference as SettingClickableItem
import com.android.purebilibili.core.ui.common.rememberClipboardCopyHandler
import com.android.purebilibili.core.ui.components.AppPreferenceDivider as SettingsDivider
import com.android.purebilibili.core.ui.components.AppSliderDialogPreference as SettingSliderItem
import com.android.purebilibili.core.ui.components.AppPreferenceGroupPresentation
import com.android.purebilibili.core.ui.components.LocalAppPreferenceGroupPresentation
import com.android.purebilibili.core.util.localizedString



// ═══════════════════════════════════════════════════
//  业务板块 (Business Sections)
// ═══════════════════════════════════════════════════

@Composable
private fun SettingsAdaptiveDivider() {
    val visualSpec = rememberAdaptiveListVisualCapabilities().componentSpec
    SettingsDivider(startIndent = visualSpec.dividerStartIndentDp.dp)
}

@Composable
internal fun SettingsCardGroup(
    content: @Composable ColumnScope.() -> Unit
) {
    SettingsGroup(
        presentation = LocalAppPreferenceGroupPresentation.current,
    ) {
        content()
    }
}

internal data class SettingsDetailEntry(
    val target: SettingsSearchTarget,
    val title: String,
    val value: String,
    val openFocus: SettingsSceneDetailFocus? = null,
    val onClick: () -> Unit
)

internal data class SettingsRootCategoryActions(
    val onAppearanceClick: () -> Unit,
    val onHomeClick: () -> Unit,
    val onPlaybackClick: () -> Unit,
    val onBottomBarClick: () -> Unit,
    val onPermissionClick: () -> Unit,
    val onSpacePrivacyClick: () -> Unit,
    val onLoginActivityClick: () -> Unit,
    val onMessageNotificationClick: () -> Unit,
    val onBlockedListClick: () -> Unit,
    val onCommentFraudHistoryClick: () -> Unit,
    val onPluginsClick: () -> Unit,
    val onExportLogsClick: () -> Unit,
    val onSettingsShareClick: () -> Unit,
    val onWebDavBackupClick: () -> Unit,
    val onDownloadPathClick: () -> Unit,
    val onImageSavePathClick: () -> Unit,
    val onClearCacheClick: () -> Unit,
    val onAutoCacheClearIntervalChange: (SettingsManager.AutoCacheClearInterval) -> Unit,
    val onAutoCacheClearThresholdChange: (Int) -> Unit,
    val onGithubClick: () -> Unit,
    val onTelegramClick: () -> Unit,
    val onTelegramGroupClick: () -> Unit = {},
    val onTwitterClick: () -> Unit,
    val onDonateClick: () -> Unit,
    val onDisclaimerClick: () -> Unit,
    val onLicenseClick: () -> Unit,
    val onVerificationClick: () -> Unit,
    val onBuildSourceClick: () -> Unit,
    val onBuildFingerprintClick: () -> Unit,
    val onCheckUpdateClick: () -> Unit,
    val onViewReleaseNotesClick: () -> Unit,
    val onVersionClick: () -> Unit,
    val onReplayOnboardingClick: () -> Unit,
    val onTipsClick: () -> Unit,
    val onKeyboardShortcutsClick: () -> Unit,
    val onProcessMemoryClick: () -> Unit,
    val onPerformanceHistoryClick: () -> Unit,
    val onOpenLinksClick: () -> Unit,
    val onPrivacyModeChange: (Boolean) -> Unit,
    val onSearchSuggestionsChange: (Boolean) -> Unit,
    val onPrivacyContentAuthenticationChange: (Boolean) -> Unit,
    val onCrashTrackingChange: (Boolean) -> Unit,
    val onAnalyticsChange: (Boolean) -> Unit,
    val onEnhancedDiagnosticLoggingChange: (Boolean) -> Unit,
    val onEasterEggChange: (Boolean) -> Unit,
    val onAutoCheckUpdateChange: (Boolean) -> Unit,
    val onAppUpdateChannelChange: (com.android.purebilibili.core.store.SettingsManager.AppUpdateChannel) -> Unit,
    val onFeedSourcesChange: (List<com.android.purebilibili.core.store.SettingsManager.FeedSource>) -> Unit,
    val onIncrementalTimelineRefreshChange: (Boolean) -> Unit,
    val onDynamicImagePreviewTextVisibleChange: (Boolean) -> Unit,
    val onDynamicCommentPreviewVisibleChange: (Boolean) -> Unit,
    val onDynamicDetailImageLayoutChange: (com.android.purebilibili.core.store.SettingsManager.DynamicDetailImageLayout) -> Unit,
    val onDynamicTopBarCollapseOnScrollChange: (Boolean) -> Unit,
    val onDynamicFeedLayoutModeChange: (com.android.purebilibili.core.store.SettingsManager.DynamicFeedLayoutMode) -> Unit,
    val onDynamicTabVisibilityChange: (String) -> Unit,
    val onDynamicTabOrderChange: (List<String>) -> Unit,
)

internal data class SettingsRootCategoryState(
    val privacyModeEnabled: Boolean,
    val searchSuggestionsEnabled: Boolean,
    val privacyContentAuthenticationEnabled: Boolean,
    val crashTrackingEnabled: Boolean,
    val analyticsEnabled: Boolean,
    val enhancedDiagnosticLoggingEnabled: Boolean,
    val pluginCount: Int,
    val customDownloadPath: String?,
    val customImageSavePath: String?,
    val cacheSize: String,
    val autoCacheClearInterval: SettingsManager.AutoCacheClearInterval,
    val autoCacheClearThresholdGb: Int,
    val versionName: String,
    val appIcon: String,
    val easterEggEnabled: Boolean,
    val updateStatusText: String,
    val isCheckingUpdate: Boolean,
    val autoCheckUpdateEnabled: Boolean,
    val appUpdateChannel: com.android.purebilibili.core.store.SettingsManager.AppUpdateChannel,
    val verificationLabel: String,
    val verificationSubtitle: String,
    val buildSourceValue: String,
    val buildSourceSubtitle: String,
    val buildFingerprintValue: String,
    val buildFingerprintCopyValue: String,
    val buildFingerprintSubtitle: String,
    val versionClickCount: Int,
    val versionClickThreshold: Int,
    val feedSources: List<com.android.purebilibili.core.store.SettingsManager.FeedSource>,
    val incrementalTimelineRefreshEnabled: Boolean,
    val dynamicImagePreviewTextVisible: Boolean,
    val dynamicCommentPreviewVisible: Boolean,
    val dynamicDetailImageLayout: com.android.purebilibili.core.store.SettingsManager.DynamicDetailImageLayout,
    val dynamicTopBarCollapseOnScroll: Boolean,
    val dynamicFeedLayoutMode: com.android.purebilibili.core.store.SettingsManager.DynamicFeedLayoutMode,
    val dynamicVisibleTabIds: Set<String>,
    val dynamicTabOrder: List<String>,
)

@Composable
internal fun SettingsRootCategoryListSection(
    categories: List<SettingsRootCategory>,
    onCategoryClick: (SettingsRootCategory) -> Unit,
    onDonateClick: () -> Unit,
) {
    val context = LocalContext.current
    val themeConfig = com.android.purebilibili.core.ui.LocalAppThemeConfig.current
    val uiStyle = com.android.purebilibili.core.theme.LocalAppUiStyle.current
    val sleepFadeEnabled by remember(context) {
        com.android.purebilibili.core.store.SettingsManager.getSleepTimerFadeOutEnabled(context)
    }.collectAsStateWithLifecycle(
        initialValue = remember(context) {
            com.android.purebilibili.core.store.SettingsManager.getSleepTimerFadeOutEnabledSync(context)
        }
    )
    val sleepFadeDurationSec by remember(context) {
        com.android.purebilibili.core.store.SettingsManager.getSleepTimerFadeDurationSec(context)
    }.collectAsStateWithLifecycle(
        initialValue = remember(context) {
            com.android.purebilibili.core.store.SettingsManager.getSleepTimerFadeDurationSecSync(context)
        }
    )
    val loudnessEnabled by remember(context) {
        com.android.purebilibili.core.store.SettingsManager.getLoudnessNormalizationEnabled(context)
    }.collectAsStateWithLifecycle(
        initialValue = remember(context) {
            com.android.purebilibili.core.store.SettingsManager.getLoudnessNormalizationEnabledSync(context)
        }
    )
    val autoPlayEnabled by remember(context) {
        com.android.purebilibili.core.store.SettingsManager.getAutoPlay(context)
    }.collectAsStateWithLifecycle(
        initialValue = remember(context) {
            com.android.purebilibili.core.store.SettingsManager.getAutoPlaySync(context)
        }
    )
    val completion by remember(context) {
        com.android.purebilibili.core.store.SettingsManager.getPlaybackCompletionBehavior(context)
    }.collectAsStateWithLifecycle(initialValue = com.android.purebilibili.core.store.PlaybackCompletionBehavior.CONTINUE_CURRENT_LOGIC)
    val dynamicColorEnabled by remember(context) {
        com.android.purebilibili.core.store.SettingsManager.getDynamicColor(context)
    }.collectAsStateWithLifecycle(initialValue = true)
    val darkThemeStyle by remember(context) {
        com.android.purebilibili.core.store.SettingsManager.getDarkThemeStyle(context)
    }.collectAsStateWithLifecycle(initialValue = com.android.purebilibili.feature.settings.DarkThemeStyle.DEFAULT)
    val recipeGuidesEnabled by remember(context) {
        com.android.purebilibili.core.store.SettingsManager.getSettingsRecipeGuidesEnabled(context)
    }.collectAsStateWithLifecycle(initialValue = true)
    val siblingTints = rememberSettingsSiblingIconTints(categories.size + 1)
    val donateVisual = rememberSettingsEntryVisual(SettingsSearchTarget.DONATE)
    SettingsCardGroup {
        categories.forEachIndexed { index, category ->
            val visual = rememberSettingsEntryVisual(category.searchTarget)
            val defaultSubtitle = stringResource(category.subtitleResource())
            val dynamicSubtitle = if (!recipeGuidesEnabled) {
                defaultSubtitle
            } else {
                when (category) {
                    SettingsRootCategory.APPEARANCE_THEME -> resolveAppearanceCategoryHighlightSubtitle(
                        uiStyleLabel = if (uiStyle == com.android.purebilibili.core.theme.AppUiStyle.MIUIX) "Miuix" else "Material 3",
                        liquidGlassEnabled = themeConfig.liquidGlassEnabled,
                        dynamicColorEnabled = dynamicColorEnabled,
                        amoledDarkEnabled = darkThemeStyle == com.android.purebilibili.feature.settings.DarkThemeStyle.AMOLED,
                    )
                    SettingsRootCategory.ANIMATION_HAPTICS -> resolveAnimationCategoryHighlightSubtitle(
                        hapticEnabled = themeConfig.hapticFeedbackEnabled,
                        enabledSceneCount = com.android.purebilibili.core.ui.AppHapticScene.entries.count(themeConfig.hapticSettings::isEnabled),
                        totalSceneCount = com.android.purebilibili.core.ui.AppHapticScene.entries.size,
                        fallbackSubtitle = defaultSubtitle,
                        hapticTextureLabel = themeConfig.hapticTexture.label,
                    )
                    SettingsRootCategory.PLAYBACK_QUALITY -> resolvePlaybackCategoryHighlightSubtitle(
                        sleepFadeEnabled = sleepFadeEnabled,
                        sleepFadeDurationSec = sleepFadeDurationSec,
                        loudnessEnabled = loudnessEnabled,
                        autoPlayEnabled = autoPlayEnabled && completion ==
                            com.android.purebilibili.core.store.PlaybackCompletionBehavior.CONTINUE_CURRENT_LOGIC,
                        fallbackSubtitle = defaultSubtitle,
                    )
                    else -> defaultSubtitle
                }
            }
            SettingsCategoryContainerOrigin(
                category = category,
                first = index == 0,
                onClick = { onCategoryClick(category) },
            ) { contentModifier, open ->
                SettingsRootCategoryRow(
                    title = stringResource(category.titleResource()),
                    subtitle = dynamicSubtitle,
                    iconColorKey = category.title,
                    icon = visual.icon,
                    iconPainter = visual.iconResId?.let { painterResource(id = it) },
                    iconTint = siblingTints[index],
                    iconSizeDp = visual.iconSizeDp,
                    onClick = open,
                    contentModifier = contentModifier,
                )
            }
            SettingsAdaptiveDivider()
        }
        DonationDialogOrigin {
            SettingsRootCategoryRow(
                title = settingsDestinationCopy(SettingsSearchTarget.DONATE).title,
                subtitle = settingsDestinationCopy(SettingsSearchTarget.DONATE).summary,
                icon = donateVisual.icon,
                iconPainter = donateVisual.iconResId?.let { painterResource(id = it) },
                iconTint = siblingTints.last(),
                iconSizeDp = donateVisual.iconSizeDp,
                onClick = onDonateClick,
            )
        }
    }
}

/** 登记条目到详情页的共享边界。 */
@Composable
private fun SettingsCategoryContainerOrigin(
    category: SettingsRootCategory,
    first: Boolean,
    onClick: () -> Unit,
    content: @Composable (Modifier, () -> Unit) -> Unit,
) {
    SettingsNavigationContainerOrigin(
        target = resolveSettingsCategoryNavKey(category),
        onClick = onClick,
        first = first,
        last = false,
        flatGroup = LocalAppPreferenceGroupPresentation.current == AppPreferenceGroupPresentation.FLAT,
        content = content,
    )
}

@Composable
private fun SettingsRootCategoryRow(
    title: String,
    subtitle: String,
    iconColorKey: String = title,
    icon: ImageVector?,
    iconPainter: androidx.compose.ui.graphics.painter.Painter?,
    iconTint: Color,
    iconSizeDp: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentModifier: Modifier = Modifier,
) {
    val visualSpec = resolveSettingsVisualSpec()
    val effectiveIconTint = rememberAdaptivePreferenceIconContainerColor(iconTint)
    val iconContentColor = rememberAdaptivePreferenceIconContentColor(effectiveIconTint)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            // 按压反馈留在原列表，只有行内容进入共享叠层。
            .then(contentModifier)
            .padding(
                horizontal = 16.dp,
                vertical = visualSpec.categoryRowVerticalPadding,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (LocalAppUiStyle.current == AppUiStyle.MIUIX || com.android.purebilibili.core.ui.components.useColorfulPreferenceIcons()) {
            SettingsFunctionIcon(title = iconColorKey, imageVector = icon, painter = iconPainter)
        } else Box(
            modifier = Modifier
                .size(visualSpec.categoryIconBubbleSize)
                .clip(AppShapes.container(ContainerLevel.Field))
                .background(effectiveIconTint),
            contentAlignment = Alignment.Center,
        ) {
            when {
                iconPainter != null -> AppIcon(
                    painter = iconPainter,
                    contentDescription = null,
                    tint = iconContentColor,
                    modifier = Modifier.size(iconSizeDp.dp),
                )
                icon != null -> AppIcon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconContentColor,
                    modifier = Modifier.size(iconSizeDp.dp),
                )
            }
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            AppText(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = AppContentColors.primaryText(),
            )
            AppText(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = AppContentColors.secondaryText(),
            )
        }
        AppIcon(
            imageVector = rememberSettingsVector(R.drawable.ph_caret_right_24, R.drawable.ms_keyboard_arrow_right_24),
            contentDescription = null,
            tint = AppContentColors.secondaryText().copy(alpha = 0.55f),
            modifier = Modifier.size(14.dp),
        )
    }
}

@Composable
internal fun SettingsDetailGroup(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Column {
        SettingsSectionTitle(title = title)
        content()
    }
}

@Composable
internal fun SettingsDetailEntrySection(
    entries: List<SettingsDetailEntry>
) {
    val siblingTints = rememberSettingsSiblingIconTints(entries.size)
    SettingsCardGroup {
        entries.forEachIndexed { index, entry ->
            val visual = rememberSettingsEntryVisual(entry.target)
            val target = entry.openFocus?.target?.let(::resolveSettingsContainerTarget)
                ?: resolveSettingsContainerTarget(entry.target)
            SettingsNavigationContainerOrigin(
                target = target,
                first = index == 0,
                last = index == entries.lastIndex,
                onClick = {
                    entry.openFocus?.let { detailFocus ->
                        SettingsSearchFocusController.submit(detailFocus.target, detailFocus.focusId)
                    } ?: SettingsSearchFocusController.clear()
                    entry.onClick()
                },
            ) { contentModifier, open ->
                SettingClickableItem(
                    icon = visual.icon,
                    iconPainter = visual.iconResId?.let { painterResource(id = it) },
                    title = entry.title,
                    subtitle = entry.value,
                    contentModifier = contentModifier,
                    onClick = open,
                    iconTint = siblingTints[index]
                )
            }
            if (index != entries.lastIndex) {
                SettingsAdaptiveDivider()
            }
        }
    }
}

@Composable
internal fun SettingsRootCategoryEntranceSection(
    content: @Composable () -> Unit
) {
    Box(modifier = Modifier.entrance()) {
        content()
    }
}

@Composable
internal fun SettingsRootCategoryContent(
    category: SettingsRootCategory,
    actions: SettingsRootCategoryActions,
    state: SettingsRootCategoryState,
    onAboutHeaderAppearanceClick: () -> Unit = {},
    onAboutHeroHeightChanged: (Int) -> Unit = {},
) {
    val resolvedCategory = canonicalSettingsRootCategory(category)
    Column {
        when (resolvedCategory) {
            SettingsRootCategory.FULLSCREEN_GESTURE,
            SettingsRootCategory.COMMENTS_CONTENT,
            SettingsRootCategory.MESSAGE_NOTIFICATION,
            SettingsRootCategory.VIDEO_DECODER,
            SettingsRootCategory.GLASS_ADVANCED,
            SettingsRootCategory.ANIMATION_HAPTICS -> Unit
            SettingsRootCategory.PLAYER_DIAGNOSTICS -> {
                SettingsDetailGroup(title = stringResource(R.string.settings_group_app_logs)) {
                    DiagnosticsSection(
                        crashTrackingEnabled = state.crashTrackingEnabled,
                        analyticsEnabled = state.analyticsEnabled,
                        enhancedDiagnosticLoggingEnabled = state.enhancedDiagnosticLoggingEnabled,
                        onCrashTrackingChange = actions.onCrashTrackingChange,
                        onAnalyticsChange = actions.onAnalyticsChange,
                        onEnhancedDiagnosticLoggingChange = actions.onEnhancedDiagnosticLoggingChange,
                        onExportLogsClick = actions.onExportLogsClick,
                    )
                }
                SettingsDetailGroup(title = stringResource(R.string.settings_group_player)) { PlaybackDiagnosticsSection() }
            }
            SettingsRootCategory.APPEARANCE_THEME -> {
                SettingsRootCategoryEntranceSection {
                    SettingsDetailGroup(title = stringResource(R.string.settings_group_display_style)) {
                        SettingsDetailEntrySection(
                            entries = listOf(
                                SettingsDetailEntry(
                                    target = SettingsSearchTarget.INTERFACE_THEME,
                                    title = settingsDestinationCopy(SettingsSearchTarget.APPEARANCE).title,
                                    value = settingsDestinationCopy(SettingsSearchTarget.APPEARANCE).summary,
                                    openFocus = SettingsSceneDetailFocus(
                                        SettingsSearchTarget.APPEARANCE,
                                        SettingsSearchFocusIds.APPEARANCE_THEME,
                                    ),
                                    onClick = actions.onAppearanceClick,
                                ),
                            ),
                        )
                    }
                }
            }
            SettingsRootCategory.PLAYBACK_QUALITY -> {
                // 分类入口直跳播放器与画质页，跨设备播放（设备接力）唯一入口位于 PlaybackSettingsScreen。
            }
            SettingsRootCategory.HOME_RECOMMENDATION -> {
                // 推荐流与动态条目统一在「首页与推荐」页的「推荐与动态」分组渲染,
                // 分类页不再内联第二份 FeedApiSection;分类直跳首页设置页。
                SettingsRootCategoryEntranceSection {
                    SettingsDetailGroup(title = stringResource(R.string.settings_group_home_display)) {
                        SettingsDetailEntrySection(
                            entries = listOf(
                                SettingsDetailEntry(
                                    target = SettingsSearchTarget.HOME_FEED,
                                    title = settingsDestinationCopy(SettingsSearchTarget.HOME_FEED).title,
                                    value = settingsDestinationCopy(SettingsSearchTarget.HOME_FEED).summary,
                                    openFocus = SettingsSceneDetailFocus(
                                        SettingsSearchTarget.HOME_FEED,
                                        SettingsSearchFocusIds.HOME_OVERVIEW,
                                    ),
                                    onClick = actions.onHomeClick,
                                ),
                            ),
                        )
                    }
                }
            }
            SettingsRootCategory.NAVIGATION_INTERACTION -> {
                SettingsRootCategoryEntranceSection {
                    SettingsDetailGroup(title = stringResource(R.string.settings_group_navigation)) {
                        SettingsDetailEntrySection(
                            entries = listOf(
                                SettingsDetailEntry(
                                    target = SettingsSearchTarget.NAVIGATION,
                                    title = settingsDestinationCopy(SettingsSearchTarget.BOTTOM_BAR).title,
                                    value = settingsDestinationCopy(SettingsSearchTarget.BOTTOM_BAR).summary,
                                    openFocus = SettingsSceneDetailFocus(
                                        SettingsSearchTarget.BOTTOM_BAR,
                                        SettingsSearchFocusIds.BOTTOM_BAR_START,
                                    ),
                                    onClick = actions.onBottomBarClick,
                                ),
                            ),
                        )
                    }
                }
            }
            SettingsRootCategory.PRIVACY_PERMISSION -> {
                SettingsRootCategoryEntranceSection {
                    PrivacySection(
                        privacyModeEnabled = state.privacyModeEnabled,
                        searchSuggestionsEnabled = state.searchSuggestionsEnabled,
                        privacyContentAuthenticationEnabled = state.privacyContentAuthenticationEnabled,
                        crashTrackingEnabled = state.crashTrackingEnabled,
                        analyticsEnabled = state.analyticsEnabled,
                        onPrivacyModeChange = actions.onPrivacyModeChange,
                        onSearchSuggestionsChange = actions.onSearchSuggestionsChange,
                        onPrivacyContentAuthenticationChange = actions.onPrivacyContentAuthenticationChange,
                        onCrashTrackingChange = actions.onCrashTrackingChange,
                        onAnalyticsChange = actions.onAnalyticsChange,
                        onPermissionClick = actions.onPermissionClick,
                        onSpacePrivacyClick = actions.onSpacePrivacyClick,
                        onLoginActivityClick = actions.onLoginActivityClick,
                        onMessageNotificationClick = actions.onMessageNotificationClick,
                        onBlockedListClick = actions.onBlockedListClick,
                        onCommentFraudHistoryClick = actions.onCommentFraudHistoryClick
                    )
                }
            }
            SettingsRootCategory.STORAGE_BACKUP -> {
                SettingsRootCategoryEntranceSection {
                    SettingsDetailGroup(title = stringResource(R.string.settings_group_backup_cache)) {
                        DataStorageSection(
                            customDownloadPath = state.customDownloadPath,
                            customImageSavePath = state.customImageSavePath,
                            cacheSize = state.cacheSize,
                            onSettingsShareClick = actions.onSettingsShareClick,
                            onWebDavBackupClick = actions.onWebDavBackupClick,
                            onDownloadPathClick = actions.onDownloadPathClick,
                            onImageSavePathClick = actions.onImageSavePathClick,
                            onClearCacheClick = actions.onClearCacheClick,
                            autoCacheClearInterval = state.autoCacheClearInterval,
                            autoCacheClearThresholdGb = state.autoCacheClearThresholdGb,
                            onAutoCacheClearIntervalChange = actions.onAutoCacheClearIntervalChange,
                            onAutoCacheClearThresholdChange = actions.onAutoCacheClearThresholdChange,
                        )
                    }
                }
            }
            SettingsRootCategory.PLUGINS_EXTENSIONS -> {
                SettingsRootCategoryEntranceSection {
                    SettingsDetailGroup(title = stringResource(R.string.settings_group_plugins_extensions)) {
                        PluginCenterSection(
                            pluginCount = state.pluginCount,
                            onPluginsClick = actions.onPluginsClick,
                        )
                    }
                }
            }
            SettingsRootCategory.APPEARANCE_INTERACTION -> {
                SettingsRootCategoryEntranceSection {
                    SettingsDetailGroup(title = stringResource(R.string.settings_group_display_interaction)) {
                        SettingsDetailEntrySection(
                            entries = listOf(
                                SettingsDetailEntry(
                                    target = SettingsSearchTarget.INTERFACE_THEME,
                                    title = settingsDestinationCopy(SettingsSearchTarget.APPEARANCE).title,
                                    value = settingsDestinationCopy(SettingsSearchTarget.APPEARANCE).summary,
                                    openFocus = SettingsSceneDetailFocus(
                                        SettingsSearchTarget.APPEARANCE,
                                        SettingsSearchFocusIds.APPEARANCE_THEME,
                                    ),
                                    onClick = actions.onAppearanceClick
                                )
                            )
                        )
                    }
                }
                SettingsRootCategoryEntranceSection {
                    SettingsDetailGroup(title = stringResource(R.string.settings_group_navigation)) {
                        SettingsDetailEntrySection(
                            entries = listOf(
                                SettingsDetailEntry(
                                    target = SettingsSearchTarget.NAVIGATION,
                                    title = settingsDestinationCopy(SettingsSearchTarget.BOTTOM_BAR).title,
                                    value = settingsDestinationCopy(SettingsSearchTarget.BOTTOM_BAR).summary,
                                    openFocus = SettingsSceneDetailFocus(
                                        SettingsSearchTarget.BOTTOM_BAR,
                                        SettingsSearchFocusIds.BOTTOM_BAR_START,
                                    ),
                                    onClick = actions.onBottomBarClick
                                )
                            )
                        )
                    }
                }
                SettingsRootCategoryEntranceSection {
                    SettingsDetailGroup(title = stringResource(R.string.settings_group_fullscreen_gestures)) {
                        SettingsDetailEntrySection(
                            entries = listOf(
                                SettingsDetailEntry(
                                    target = SettingsSearchTarget.FULLSCREEN_GESTURE,
                                    title = settingsDestinationCopy(SettingsSearchTarget.FULLSCREEN_GESTURE).title,
                                    value = settingsDestinationCopy(SettingsSearchTarget.FULLSCREEN_GESTURE).summary,
                                    openFocus = SettingsSceneDetailFocus(
                                        SettingsSearchTarget.PLAYBACK,
                                        SettingsSearchFocusIds.PLAYBACK_FULLSCREEN,
                                    ),
                                    onClick = actions.onPlaybackClick
                                )
                            )
                        )
                    }
                }
            }
            SettingsRootCategory.CONTENT_PLAYBACK -> {
                SettingsRootCategoryEntranceSection {
                    SettingsDetailGroup(title = stringResource(R.string.settings_group_home_display)) {
                        SettingsDetailEntrySection(
                            entries = listOf(
                                SettingsDetailEntry(
                                    target = SettingsSearchTarget.HOME_FEED,
                                    title = settingsDestinationCopy(SettingsSearchTarget.HOME_FEED).title,
                                    value = settingsDestinationCopy(SettingsSearchTarget.HOME_FEED).summary,
                                    openFocus = SettingsSceneDetailFocus(
                                        SettingsSearchTarget.HOME_FEED,
                                        SettingsSearchFocusIds.HOME_OVERVIEW,
                                    ),
                                    onClick = actions.onHomeClick
                                )
                            )
                        )
                    }
                }
                SettingsRootCategoryEntranceSection {
                    SettingsDetailGroup(title = stringResource(R.string.settings_group_feed_dynamic)) {
                        FeedApiSection(
                            feedSources = state.feedSources,
                            onFeedSourcesChange = actions.onFeedSourcesChange,
                            incrementalTimelineRefreshEnabled = state.incrementalTimelineRefreshEnabled,
                            onIncrementalTimelineRefreshChange = actions.onIncrementalTimelineRefreshChange,
                            dynamicImagePreviewTextVisible = state.dynamicImagePreviewTextVisible,
                            onDynamicImagePreviewTextVisibleChange = actions.onDynamicImagePreviewTextVisibleChange,
                            dynamicCommentPreviewVisible = state.dynamicCommentPreviewVisible,
                            onDynamicCommentPreviewVisibleChange = actions.onDynamicCommentPreviewVisibleChange,
                            dynamicDetailImageLayout = state.dynamicDetailImageLayout,
                            onDynamicDetailImageLayoutChange = actions.onDynamicDetailImageLayoutChange,
                            dynamicTopBarCollapseOnScroll = state.dynamicTopBarCollapseOnScroll,
                            onDynamicTopBarCollapseOnScrollChange =
                                actions.onDynamicTopBarCollapseOnScrollChange,
                            dynamicFeedLayoutMode = state.dynamicFeedLayoutMode,
                            onDynamicFeedLayoutModeChange = actions.onDynamicFeedLayoutModeChange,
                            dynamicVisibleTabIds = state.dynamicVisibleTabIds,
                            onDynamicTabVisibilityChange = actions.onDynamicTabVisibilityChange,
                            dynamicTabOrder = state.dynamicTabOrder,
                            onDynamicTabOrderChange = actions.onDynamicTabOrderChange,
                        )
                    }
                }
                SettingsRootCategoryEntranceSection {
                    SettingsDetailGroup(title = stringResource(R.string.settings_group_quality_playback)) {
                        SettingsDetailEntrySection(
                            entries = listOf(
                                SettingsDetailEntry(
                                    target = SettingsSearchTarget.PLAYBACK_QUALITY,
                                    title = settingsDestinationCopy(SettingsSearchTarget.PLAYBACK).title,
                                    value = settingsDestinationCopy(SettingsSearchTarget.PLAYBACK).summary,
                                    openFocus = SettingsSceneDetailFocus(
                                        SettingsSearchTarget.PLAYBACK,
                                        SettingsSearchFocusIds.PLAYBACK_NETWORK,
                                    ),
                                    onClick = actions.onPlaybackClick
                                )
                            )
                        )
                    }
                }
                SettingsRootCategoryEntranceSection {
                    SettingsDetailGroup(title = stringResource(R.string.settings_group_interaction)) {
                        SettingsDetailEntrySection(
                            entries = listOf(
                                SettingsDetailEntry(
                                    target = SettingsSearchTarget.INTERACTION_COMMENT,
                                    title = settingsDestinationCopy(SettingsSearchTarget.INTERACTION_COMMENT).title,
                                    value = settingsDestinationCopy(SettingsSearchTarget.INTERACTION_COMMENT).summary,
                                    openFocus = SettingsSceneDetailFocus(
                                        SettingsSearchTarget.PLAYBACK,
                                        SettingsSearchFocusIds.PLAYBACK_COMMENTS,
                                    ),
                                    onClick = actions.onPlaybackClick
                                )
                            )
                        )
                    }
                }
            }
            SettingsRootCategory.PRIVACY_STORAGE -> {
                SettingsRootCategoryEntranceSection {
                    SettingsDetailGroup(title = stringResource(R.string.settings_group_sync_storage)) {
                        DataStorageSection(
                            customDownloadPath = state.customDownloadPath,
                            customImageSavePath = state.customImageSavePath,
                            cacheSize = state.cacheSize,
                            onSettingsShareClick = actions.onSettingsShareClick,
                            onWebDavBackupClick = actions.onWebDavBackupClick,
                            onDownloadPathClick = actions.onDownloadPathClick,
                            onImageSavePathClick = actions.onImageSavePathClick,
                            onClearCacheClick = actions.onClearCacheClick,
                            autoCacheClearInterval = state.autoCacheClearInterval,
                            autoCacheClearThresholdGb = state.autoCacheClearThresholdGb,
                            onAutoCacheClearIntervalChange = actions.onAutoCacheClearIntervalChange,
                            onAutoCacheClearThresholdChange = actions.onAutoCacheClearThresholdChange,
                        )
                    }
                }
                SettingsRootCategoryEntranceSection {
                    PrivacySection(
                        privacyModeEnabled = state.privacyModeEnabled,
                        searchSuggestionsEnabled = state.searchSuggestionsEnabled,
                        privacyContentAuthenticationEnabled = state.privacyContentAuthenticationEnabled,
                        crashTrackingEnabled = state.crashTrackingEnabled,
                        analyticsEnabled = state.analyticsEnabled,
                        onPrivacyModeChange = actions.onPrivacyModeChange,
                        onSearchSuggestionsChange = actions.onSearchSuggestionsChange,
                        onPrivacyContentAuthenticationChange = actions.onPrivacyContentAuthenticationChange,
                        onCrashTrackingChange = actions.onCrashTrackingChange,
                        onAnalyticsChange = actions.onAnalyticsChange,
                        onPermissionClick = actions.onPermissionClick,
                        onSpacePrivacyClick = actions.onSpacePrivacyClick,
                        onLoginActivityClick = actions.onLoginActivityClick,
                        onMessageNotificationClick = actions.onMessageNotificationClick,
                        onBlockedListClick = actions.onBlockedListClick,
                        onCommentFraudHistoryClick = actions.onCommentFraudHistoryClick
                    )
                }
            }
            SettingsRootCategory.SYSTEM_ABOUT -> {
                SettingsAboutCategoryContent(
                    actions = actions,
                    state = state,
                    onHeaderAppearanceClick = onAboutHeaderAppearanceClick,
                    onHeroHeightChanged = onAboutHeroHeightChanged,
                )
            }
            SettingsRootCategory.GAMEPAD_CONTROL -> {
                SettingsRootCategoryEntranceSection {
                    com.android.purebilibili.feature.settings.GamepadControlSettingsBody(
                        showMasterSwitch = true,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsAboutCategoryContent(
    actions: SettingsRootCategoryActions,
    state: SettingsRootCategoryState,
    onHeaderAppearanceClick: () -> Unit,
    onHeroHeightChanged: (Int) -> Unit,
) {
    val performance: @Composable () -> Unit = {
        SettingsRootCategoryEntranceSection {
            SettingsDetailGroup(title = com.android.purebilibili.core.performance.PERFORMANCE_CAPTURE_SECTION_TITLE) {
                PerformanceCaptureSection(
                    onOpenMemory = actions.onProcessMemoryClick,
                    onOpenHistory = actions.onPerformanceHistoryClick,
                )
            }
        }
    }
    val diagnostics: @Composable () -> Unit = {
        var showFoldableDiagnosticsSheet by remember { mutableStateOf(false) }
        SettingsRootCategoryEntranceSection {
            SettingsDetailGroup(title = stringResource(R.string.settings_group_troubleshooting)) {
                DiagnosticsSection(
                    crashTrackingEnabled = state.crashTrackingEnabled,
                    analyticsEnabled = state.analyticsEnabled,
                    enhancedDiagnosticLoggingEnabled = state.enhancedDiagnosticLoggingEnabled,
                    onCrashTrackingChange = actions.onCrashTrackingChange,
                    onAnalyticsChange = actions.onAnalyticsChange,
                    onEnhancedDiagnosticLoggingChange = actions.onEnhancedDiagnosticLoggingChange,
                    onExportLogsClick = actions.onExportLogsClick,
                )
                if (LocalAppUiStyle.current == AppUiStyle.MIUIX) {
                    Spacer(modifier = Modifier.height(12.dp))
                } else {
                    SettingsAdaptiveDivider()
                }
                SettingsDetailEntrySection(
                    entries = listOf(
                        SettingsDetailEntry(
                            target = SettingsSearchTarget.DIAGNOSTICS,
                            title = stringResource(R.string.settings_player_diagnostics_title),
                            value = stringResource(R.string.settings_player_diagnostics_summary),
                            openFocus = SettingsSceneDetailFocus(
                                SettingsSearchTarget.PLAYBACK,
                                SettingsSearchFocusIds.PLAYBACK_DEBUG,
                            ),
                            onClick = actions.onPlaybackClick,
                        ),
                    ),
                )
                if (LocalAppUiStyle.current == AppUiStyle.MIUIX) {
                    Spacer(modifier = Modifier.height(12.dp))
                } else {
                    SettingsAdaptiveDivider()
                }
                SettingsCardGroup {
                    SettingsItemAnchor("diagnostics.foldable_unfold_diagnostics") {
                        SettingClickableItem(
                            icon = rememberSettingsSemanticIcon(SettingsIconRole.FOLDABLE_UNFOLD_DIAGNOSTICS),
                            title = stringResource(R.string.animation_title_foldable_unfold_diagnostics),
                            subtitle = com.android.purebilibili.feature.settings.screen.rememberFoldableDiagnosticsEntrySubtitle(),
                            onClick = { showFoldableDiagnosticsSheet = true },
                            iconTint = rememberSettingsSiblingIconTints(1, paletteOffset = 6)[0],
                        )
                    }
                }
            }
        }
        if (showFoldableDiagnosticsSheet) {
            com.android.purebilibili.feature.settings.screen.FoldableUnfoldDiagnosticsSheet(
                onDismiss = { showFoldableDiagnosticsSheet = false },
            )
        }
    }
    val help: @Composable () -> Unit = {
        SettingsRootCategoryEntranceSection {
            SettingsDetailGroup(title = stringResource(R.string.settings_group_help_tools)) {
                SupportToolsSection(
                    onTipsClick = actions.onTipsClick,
                    onKeyboardShortcutsClick = actions.onKeyboardShortcutsClick,
                    onOpenLinksClick = actions.onOpenLinksClick,
                )
            }
        }
    }
    val about: @Composable () -> Unit = {
        AboutSection(
            versionName = state.versionName,
            appIconKey = state.appIcon,
            easterEggEnabled = state.easterEggEnabled,
            onLicenseClick = actions.onLicenseClick,
            onGithubClick = actions.onGithubClick,
            onVerificationClick = actions.onVerificationClick,
            onBuildSourceClick = actions.onBuildSourceClick,
            onBuildFingerprintClick = actions.onBuildFingerprintClick,
            onCheckUpdateClick = actions.onCheckUpdateClick,
            onViewReleaseNotesClick = actions.onViewReleaseNotesClick,
            autoCheckUpdateEnabled = state.autoCheckUpdateEnabled,
            onAutoCheckUpdateChange = actions.onAutoCheckUpdateChange,
            appUpdateChannel = state.appUpdateChannel,
            onAppUpdateChannelChange = actions.onAppUpdateChannelChange,
            onVersionClick = actions.onVersionClick,
            onReplayOnboardingClick = actions.onReplayOnboardingClick,
            onEasterEggChange = actions.onEasterEggChange,
            updateStatusText = state.updateStatusText,
            isCheckingUpdate = state.isCheckingUpdate,
            verificationLabel = state.verificationLabel,
            verificationSubtitle = state.verificationSubtitle,
            buildSourceValue = state.buildSourceValue,
            buildSourceSubtitle = state.buildSourceSubtitle,
            buildFingerprintValue = state.buildFingerprintValue,
            buildFingerprintCopyValue = state.buildFingerprintCopyValue,
            buildFingerprintSubtitle = state.buildFingerprintSubtitle,
            versionClickCount = state.versionClickCount,
            versionClickThreshold = state.versionClickThreshold,
            onMiuixHeroHeightChanged = onHeroHeightChanged,
            afterOverview = {
                AboutCommunitySection(
                    onTelegramClick = actions.onTelegramClick,
                    onTelegramGroupClick = actions.onTelegramGroupClick,
                    onDisclaimerClick = actions.onDisclaimerClick,
                    onTwitterClick = actions.onTwitterClick,
                    onDonateClick = actions.onDonateClick,
                )
            },
        )
    }
    val agreement: @Composable () -> Unit = {
        var showUserAgreement by remember { mutableStateOf(false) }
        SettingClickableItem(
            icon = rememberSettingsVector(R.drawable.ph_scales_24, R.drawable.ms_gavel_24),
            title = stringResource(R.string.onboarding_view_user_agreement),
            value = stringResource(R.string.settings_view_full_text),
            onClick = { showUserAgreement = true },
        )
        if (showUserAgreement) {
            com.android.purebilibili.feature.agreement.UserAgreementReviewDialog(
                onDismiss = { showUserAgreement = false },
            )
        }
    }
    val pageContent: @Composable () -> Unit = {
        about()
        help()
        SettingsDetailGroup(title = stringResource(R.string.onboarding_section_agreement)) {
            SettingsCardGroup { agreement() }
        }
        diagnostics()
        performance()
        Spacer(Modifier.height(24.dp))
    }
    pageContent()
}

@Composable
fun SupportToolsSection(
    onTipsClick: () -> Unit,
    onKeyboardShortcutsClick: () -> Unit,
    onOpenLinksClick: () -> Unit,
) {
    val tipsVisual = rememberSettingsEntryVisual(SettingsSearchTarget.TIPS)
    val keyboardShortcutsVisual = rememberSettingsEntryVisual(SettingsSearchTarget.KEYBOARD_SHORTCUTS)
    val openLinksVisual = rememberSettingsEntryVisual(SettingsSearchTarget.OPEN_LINKS)
    val siblingTints = rememberSettingsSiblingIconTints(3, paletteOffset = 1)

    SettingsCardGroup {
        SettingsNavigationContainerOrigin(
            target = com.android.purebilibili.navigation3.BiliPaiNavKey.TipsSettings,
            first = true,
            last = false,
            onClick = onTipsClick,
        ) { contentModifier, open ->
            SettingClickableItem(
                icon = tipsVisual.icon,
                iconPainter = tipsVisual.iconResId?.let { painterResource(id = it) },
                title = settingsDestinationCopy(SettingsSearchTarget.TIPS).title,
                subtitle = settingsDestinationCopy(SettingsSearchTarget.TIPS).summary,
                contentModifier = contentModifier,
                onClick = open,
                iconTint = siblingTints[0]
            )
        }
        SettingsAdaptiveDivider()
        SettingsNavigationContainerOrigin(
            target = com.android.purebilibili.navigation3.BiliPaiNavKey.KeyboardShortcutsSettings,
            first = false,
            last = false,
            onClick = onKeyboardShortcutsClick,
        ) { contentModifier, open ->
            SettingClickableItem(
                icon = keyboardShortcutsVisual.icon,
                iconPainter = keyboardShortcutsVisual.iconResId?.let { painterResource(id = it) },
                title = settingsDestinationCopy(SettingsSearchTarget.KEYBOARD_SHORTCUTS).title,
                subtitle = settingsDestinationCopy(SettingsSearchTarget.KEYBOARD_SHORTCUTS).summary,
                contentModifier = contentModifier,
                onClick = open,
                iconTint = siblingTints[1]
            )
        }
        SettingsAdaptiveDivider()
        SettingClickableItem(
            icon = openLinksVisual.icon,
            iconPainter = openLinksVisual.iconResId?.let { painterResource(id = it) },
            title = settingsDestinationCopy(SettingsSearchTarget.OPEN_LINKS).title,
            subtitle = settingsDestinationCopy(SettingsSearchTarget.OPEN_LINKS).summary,
            onClick = onOpenLinksClick,
            iconTint = siblingTints[2]
        )
    }
}

@Composable
fun ReleaseChannelPinnedCard(
    onGithubClick: () -> Unit,
    onTelegramClick: () -> Unit,
    onTelegramGroupClick: () -> Unit = {},
    onDisclaimerClick: () -> Unit
) {
    val disclaimerTint = rememberAdaptivePreferenceIconTint(AppContentColors.accent())
    val releaseChannelIcon = rememberSettingsVector(R.drawable.ph_share_network_24) { rememberAppShareIcon() }
    AppCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = AppCardShape.Semantic(ContainerLevel.Dialog),
        colors = AppCardDefaults.colors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
        )
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SettingsFunctionIcon(
                    title = stringResource(R.string.onboarding_official_channels),
                    imageVector = releaseChannelIcon,
                    contentDescription = null,
                    tint = disclaimerTint,
                    nativeSize = 20.dp,
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    AppText(
                        text = stringResource(R.string.settings_official_channels_header),
                        style = MaterialTheme.typography.titleSmall,
                        color = AppContentColors.primaryText()
                    )
                    AppText(
                        text = stringResource(R.string.settings_official_channels_warning),
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.secondaryText()
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AppOutlinedButton(
                    onClick = onGithubClick,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 8.dp)
                ) {
                    AppText(
                        text = "GitHub",
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Clip
                    )
                }
                AppOutlinedButton(
                    onClick = onTelegramClick,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 8.dp)
                ) {
                    AppText(
                        text = stringResource(R.string.settings_channel_label),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Clip
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AppOutlinedButton(
                    onClick = onTelegramGroupClick,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 8.dp)
                ) {
                    AppText(
                        text = stringResource(R.string.settings_group_label),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Clip
                    )
                }
                AppOutlinedButton(
                    onClick = onDisclaimerClick,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 8.dp)
                ) {
                    AppText(
                        text = stringResource(R.string.settings_full_disclaimer),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Clip
                    )
                }
            }
        }
    }
}

@Composable
fun FeedApiSection(
    feedSources: List<com.android.purebilibili.core.store.SettingsManager.FeedSource>,
    onFeedSourcesChange: (List<com.android.purebilibili.core.store.SettingsManager.FeedSource>) -> Unit,
    incrementalTimelineRefreshEnabled: Boolean,
    onIncrementalTimelineRefreshChange: (Boolean) -> Unit,
    dynamicImagePreviewTextVisible: Boolean,
    onDynamicImagePreviewTextVisibleChange: (Boolean) -> Unit,
    dynamicCommentPreviewVisible: Boolean,
    onDynamicCommentPreviewVisibleChange: (Boolean) -> Unit,
    dynamicDetailImageLayout: com.android.purebilibili.core.store.SettingsManager.DynamicDetailImageLayout,
    onDynamicDetailImageLayoutChange: (com.android.purebilibili.core.store.SettingsManager.DynamicDetailImageLayout) -> Unit,
    dynamicTopBarCollapseOnScroll: Boolean,
    onDynamicTopBarCollapseOnScrollChange: (Boolean) -> Unit,
    dynamicFeedLayoutMode: com.android.purebilibili.core.store.SettingsManager.DynamicFeedLayoutMode,
    onDynamicFeedLayoutModeChange: (com.android.purebilibili.core.store.SettingsManager.DynamicFeedLayoutMode) -> Unit,
    dynamicVisibleTabIds: Set<String>,
    onDynamicTabVisibilityChange: (String) -> Unit,
    dynamicTabOrder: List<String>,
    onDynamicTabOrderChange: (List<String>) -> Unit,
) {
    ContentDisplayPreferences()
    if (LocalAppUiStyle.current == AppUiStyle.MIUIX) {
        Spacer(modifier = Modifier.height(AppSpacingTokens.Medium))
    }
    val siblingTints = rememberSettingsSiblingIconTints(10, paletteOffset = 1)
    val feedIcon = rememberSettingsSemanticIcon(SettingsIconRole.FEED_API)
    val refreshIcon = rememberSettingsSemanticIcon(SettingsIconRole.REFRESH_COUNT)
    val visibilityIcon = rememberSettingsSemanticIcon(SettingsIconRole.DYNAMIC_TAB_VISIBILITY)
    val previewTextIcon = rememberSettingsSemanticIcon(SettingsIconRole.DYNAMIC_PREVIEW_TEXT)
    val imageLayoutIcon = rememberSettingsSemanticIcon(SettingsIconRole.GRID_COLUMNS)
    val topBarCollapseIcon = rememberSettingsSemanticIcon(SettingsIconRole.HEADER_COLLAPSE)
    val commentPreviewIcon = rememberSettingsSemanticIcon(SettingsIconRole.INTERACTION_COMMENT)
    SettingsCardGroup {
        com.android.purebilibili.feature.settings.FeedSourcePreference(
            feedSources = feedSources,
            onFeedSourcesChange = onFeedSourcesChange,
            icon = feedIcon,
            iconTint = siblingTints[0],
        )
        SettingsAdaptiveDivider()
        SettingsItemAnchor("home.incremental_timeline_refresh_enabled") {
            SettingSwitchItem(
                icon = refreshIcon,
                title = settingItemTitle("home.incremental_timeline_refresh_enabled"),
                subtitle = stringResource(R.string.feed_incremental_timeline_summary),
                checked = incrementalTimelineRefreshEnabled,
                onCheckedChange = onIncrementalTimelineRefreshChange,
                iconTint = siblingTints[1]
            )
        }
        SettingsAdaptiveDivider()
        com.android.purebilibili.feature.settings.DynamicReturnAutoRefreshPreference()
        SettingsAdaptiveDivider()
        com.android.purebilibili.feature.settings.DynamicUpListVisibilityPreference()
        SettingsAdaptiveDivider()
        com.android.purebilibili.feature.settings.DynamicUpListShowSelfPreference()
        SettingsAdaptiveDivider()
        com.android.purebilibili.feature.settings.LiveTabUnifiedSearchPreference()
        SettingsAdaptiveDivider()
        com.android.purebilibili.feature.settings.SearchHistoryVisibleLimitPreference()
        SettingsAdaptiveDivider()
        com.android.purebilibili.feature.settings.RecommendDedupeMaxImpressionsPreference()
        SettingsAdaptiveDivider()
        com.android.purebilibili.feature.settings.RecommendDedupeCooldownDaysPreference()
        SettingsAdaptiveDivider()
        com.android.purebilibili.feature.settings.RecommendDedupeShowCountBadgePreference()
        SettingsAdaptiveDivider()
        com.android.purebilibili.feature.settings.DynamicUpUpdateRedDotPreference()
        SettingsAdaptiveDivider()
        com.android.purebilibili.feature.settings.DynamicUpListSortModePreference()
        SettingsAdaptiveDivider()
        SettingsItemAnchor("home.dynamic_comment_preview_visible") {
            SettingSwitchItem(
                icon = commentPreviewIcon,
                title = settingItemTitle("home.dynamic_comment_preview_visible"),
                subtitle = stringResource(R.string.feed_dynamic_comment_preview_summary),
                checked = dynamicCommentPreviewVisible,
                onCheckedChange = onDynamicCommentPreviewVisibleChange,
                iconTint = siblingTints[9]
            )
        }
        SettingsAdaptiveDivider()
        com.android.purebilibili.feature.settings.DynamicVisibilityCheckPreference()
        SettingsAdaptiveDivider()
        SettingsItemAnchor("home.dynamic_image_preview_text_visible") {
            SettingSwitchItem(
                icon = previewTextIcon,
                title = settingItemTitle("home.dynamic_image_preview_text_visible"),
                subtitle = stringResource(R.string.feed_dynamic_image_preview_text_summary),
                checked = dynamicImagePreviewTextVisible,
                onCheckedChange = onDynamicImagePreviewTextVisibleChange,
                iconTint = siblingTints[2]
            )
        }
        SettingsAdaptiveDivider()
        SettingsSingleChoicePreference(
            title = stringResource(R.string.feed_dynamic_detail_image_title),
            subtitle = stringResource(R.string.feed_dynamic_detail_image_summary),
            options = com.android.purebilibili.core.store.SettingsManager.DynamicDetailImageLayout.entries.map { layout ->
                com.android.purebilibili.core.ui.components.AppSegmentOption(
                    value = layout,
                    label = layout.label
                )
            },
            selectedValue = dynamicDetailImageLayout,
            icon = imageLayoutIcon,
            iconTint = siblingTints[3],
            onSelectionChange = onDynamicDetailImageLayoutChange,
        )
        SettingsAdaptiveDivider()
        SettingsItemAnchor("home.dynamic_top_bar_collapse_on_scroll") {
            SettingSwitchItem(
                icon = topBarCollapseIcon,
                title = settingItemTitle("home.dynamic_top_bar_collapse_on_scroll"),
                subtitle = stringResource(
                    if (dynamicTopBarCollapseOnScroll) {
                        R.string.feed_dynamic_top_bar_collapse_on
                    } else {
                        R.string.feed_dynamic_top_bar_collapse_off
                    }
                ),
                checked = dynamicTopBarCollapseOnScroll,
                onCheckedChange = onDynamicTopBarCollapseOnScrollChange,
                iconTint = siblingTints[5]
            )
        }
        SettingsAdaptiveDivider()
        SettingsSingleChoicePreference(
            title = stringResource(R.string.feed_dynamic_layout_title),
            subtitle = stringResource(R.string.feed_dynamic_layout_summary),
            options = com.android.purebilibili.core.store.SettingsManager.DynamicFeedLayoutMode.entries.map { mode ->
                com.android.purebilibili.core.ui.components.AppSegmentOption(
                    value = mode,
                    label = mode.label
                )
            },
            selectedValue = dynamicFeedLayoutMode,
            icon = feedIcon,
            iconTint = siblingTints[6],
            onSelectionChange = onDynamicFeedLayoutModeChange,
        )
        SettingsAdaptiveDivider()
        SettingsItemAnchor("home.dynamic_tab_visibility") {
            FeedDynamicTabVisibilityItem(
                icon = visibilityIcon,
                visibleTabIds = dynamicVisibleTabIds,
                onTabVisibilityChange = onDynamicTabVisibilityChange,
                tabOrder = dynamicTabOrder,
                onTabOrderChange = onDynamicTabOrderChange,
                iconTint = siblingTints[7]
            )
        }
    }
}

@Composable
private fun FeedDynamicTabVisibilityItem(
    icon: ImageVector,
    visibleTabIds: Set<String>,
    onTabVisibilityChange: (String) -> Unit,
    tabOrder: List<String>,
    onTabOrderChange: (List<String>) -> Unit,
    iconTint: Color
) {
    val listCapabilities = rememberAdaptiveListVisualCapabilities()
    val visualSpec = listCapabilities.componentSpec
    val rowSpec = listCapabilities.rowSpec
    val effectiveIconTint = rememberAdaptivePreferenceIconContainerColor(iconTint)
    val iconContentColor = rememberAdaptivePreferenceIconContentColor(effectiveIconTint)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                horizontal = rowSpec.insideHorizontalPaddingDp.dp,
                vertical = rowSpec.insideVerticalPaddingDp.dp
            )
    ) {
        Row(verticalAlignment = Alignment.Top) {
            if (LocalAppUiStyle.current == AppUiStyle.MIUIX || com.android.purebilibili.core.ui.components.useColorfulPreferenceIcons()) {
                SettingsFunctionIcon(
                    title = stringResource(R.string.feed_dynamic_categories_title),
                    imageVector = icon,
                )
            } else Box(
                modifier = Modifier
                    .size(visualSpec.iconContainerSizeDp.dp)
                    .adaptiveSquircleBackground(
                        color = effectiveIconTint,
                        cornerRadius = visualSpec.iconCornerRadiusDp.dp,
                    ),
                contentAlignment = Alignment.Center
            ) {
                AppIcon(
                    icon,
                    contentDescription = null,
                    tint = iconContentColor,
                    modifier = Modifier.size(visualSpec.iconGlyphSizeDp.dp)
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                AppText(
                    text = stringResource(R.string.feed_dynamic_categories_title),
                    style = MaterialTheme.typography.bodyLarge,
                    color = AppContentColors.primaryText()
                )
                Spacer(modifier = Modifier.height(2.dp))
                AppText(
                    text = stringResource(R.string.feed_dynamic_categories_summary),
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText()
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        val orderedTabs = remember(tabOrder) {
            allDynamicTabSpecs.sortedWith(
                compareBy(
                    { spec -> tabOrder.indexOf(spec.id).takeIf { it >= 0 } ?: tabOrder.size },
                    { it.logicalIndex }
                )
            )
        }
        orderedTabs.forEachIndexed { index, tab ->
            val checked = tab.id in visibleTabIds
            val enabled = shouldAllowDynamicTabVisibilityToggleOff(
                currentVisibleTabIds = visibleTabIds,
                targetTabId = tab.id
            )
            val tabLabel = tab.localizedTitle()
            SettingSwitchItem(
                title = tabLabel,
                checked = checked,
                onCheckedChange = { onTabVisibilityChange(tab.id) },
                enabled = enabled
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                AppIconButton(
                    enabled = index > 0,
                    onClick = {
                        val newOrder = orderedTabs.map { it.id }.toMutableList()
                        val target = newOrder[index - 1]
                        newOrder[index - 1] = newOrder[index]
                        newOrder[index] = target
                        onTabOrderChange(newOrder)
                    }
                ) {
                    AppIcon(
                        androidx.compose.material.icons.Icons.Default.KeyboardArrowUp,
                        contentDescription = stringResource(R.string.common_move_up_item, tabLabel)
                    )
                }
                AppIconButton(
                    enabled = index < orderedTabs.lastIndex,
                    onClick = {
                        val newOrder = orderedTabs.map { it.id }.toMutableList()
                        val target = newOrder[index + 1]
                        newOrder[index + 1] = newOrder[index]
                        newOrder[index] = target
                        onTabOrderChange(newOrder)
                    }
                ) {
                    AppIcon(
                        androidx.compose.material.icons.Icons.Default.KeyboardArrowDown,
                        contentDescription = stringResource(R.string.common_move_down_item, tabLabel)
                    )
                }
            }
            if (index != orderedTabs.lastIndex) {
                SettingsAdaptiveDivider()
            }
        }
    }
}




@Composable
internal fun SearchLandingPreferencesSection() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val searchHintEnabled by remember(context) {
        com.android.purebilibili.core.store.SearchHintSettingsStore.isEnabled(context)
    }.collectAsStateWithLifecycle(initialValue = true)
    val searchSuggestionsEnabled by remember(context) {
        SettingsManager.getSearchSuggestionsEnabled(context)
    }.collectAsStateWithLifecycle(initialValue = true)
    val searchAutocompleteEnabled by remember(context) {
        SettingsManager.getSearchAutocompleteEnabled(context)
    }.collectAsStateWithLifecycle(initialValue = true)
    val searchSuggestionCompactStyleEnabled by remember(context) {
        com.android.purebilibili.core.store.SearchSuggestionCompactStyleStore.isEnabled(context)
    }.collectAsStateWithLifecycle(initialValue = false)
    val showHotControl by SettingsManager.getSearchLandingSectionVisible(context, 0).collectAsStateWithLifecycle(initialValue = true)
    val showHistoryControl by SettingsManager.getSearchLandingSectionVisible(context, 1).collectAsStateWithLifecycle(initialValue = true)
    val showDiscoverControl by SettingsManager.getSearchLandingSectionVisible(context, 2).collectAsStateWithLifecycle(initialValue = true)
    val searchRecommendationIcon = rememberSettingsSemanticIcon(SettingsIconRole.PRIVACY_SEARCH_RECOMMENDATION)

    SettingsCardGroup {
        listOf(
            Triple("privacy.search_hot_control", showHotControl, SettingsIconRole.SEARCH_HOT_SECTION),
            Triple("privacy.search_history_control", showHistoryControl, SettingsIconRole.SEARCH_HISTORY_SECTION),
            Triple("privacy.search_discover_control", showDiscoverControl, SettingsIconRole.SEARCH_DISCOVER_SECTION),
        ).forEachIndexed { index, (id, visible, iconRole) ->
            SettingsItemAnchor(id) {
                SettingSwitchItem(
                    icon = rememberSettingsSemanticIcon(iconRole),
                    title = settingItemTitle(id),
                    subtitle = stringResource(
                        when (index) {
                            0 -> R.string.search_landing_hide_hot_summary
                            1 -> R.string.search_landing_hide_history_summary
                            else -> R.string.search_landing_hide_discover_summary
                        }
                    ),
                    checked = visible,
                    onCheckedChange = { enabled ->
                        scope.launch { SettingsManager.setSearchLandingSectionVisible(context, index, enabled) }
                    },
                )
            }
            SettingsAdaptiveDivider()
        }
        SettingSwitchItem(
            icon = rememberSettingsSemanticIcon(SettingsIconRole.HOME_SEARCH_GLASS),
            title = stringResource(R.string.search_landing_hint_title),
            subtitle = stringResource(R.string.search_landing_hint_summary),
            checked = searchHintEnabled,
            onCheckedChange = { enabled ->
                scope.launch {
                    com.android.purebilibili.core.store.SearchHintSettingsStore.setEnabled(context, enabled)
                }
            },
            iconTint = AppContentColors.secondaryText(),
        )
        SettingsAdaptiveDivider()
        SettingsItemAnchor("navigation.search_suggestion_compact_style_enabled") {
            SettingSwitchItem(
                icon = rememberSettingsSemanticIcon(SettingsIconRole.LIST_ITEM_STYLE),
                title = stringResource(R.string.settings_search_suggestion_compact_style_title),
                subtitle = stringResource(R.string.settings_search_suggestion_compact_style_summary),
                checked = searchSuggestionCompactStyleEnabled,
                onCheckedChange = { enabled ->
                    scope.launch {
                        com.android.purebilibili.core.store.SearchSuggestionCompactStyleStore.setEnabled(
                            context = context,
                            enabled = enabled,
                        )
                    }
                },
                iconTint = AppContentColors.secondaryText(),
            )
        }
        SettingsAdaptiveDivider()
        SettingsItemAnchor("privacy.search_suggestions_enabled") {
            SettingSwitchItem(
                icon = searchRecommendationIcon,
                title = settingItemTitle("privacy.search_suggestions_enabled"),
                subtitle = stringResource(R.string.search_landing_suggestions_summary),
                checked = searchSuggestionsEnabled,
                onCheckedChange = { enabled ->
                    scope.launch { SettingsManager.setSearchSuggestionsEnabled(context, enabled) }
                },
                iconTint = AppContentColors.secondaryText(),
            )
        }
        SettingsAdaptiveDivider()
        SettingsItemAnchor("privacy.search_autocomplete_enabled") {
            SettingSwitchItem(
                icon = rememberSettingsSemanticIcon(SettingsIconRole.SEARCH_AUTOCOMPLETE),
                title = settingItemTitle("privacy.search_autocomplete_enabled"),
                subtitle = settingSearchDescription("privacy.search_autocomplete_enabled"),
                checked = searchAutocompleteEnabled,
                onCheckedChange = { enabled ->
                    scope.launch { SettingsManager.setSearchAutocompleteEnabled(context, enabled) }
                },
                iconTint = AppContentColors.secondaryText(),
            )
        }
    }
}

@Composable
internal fun NetworkProxySection() {
    val context = LocalContext.current
    val siblingTints = rememberSettingsSiblingIconTints(2, paletteOffset = 2)
    val proxySettings by NetworkProxyStore.settings.collectAsStateWithLifecycle()
    var showProxyDialog by remember { mutableStateOf(false) }

    SettingsCardGroup {
        SettingSwitchItem(
            icon = rememberSettingsVector(R.drawable.ph_tree_structure_24, R.drawable.ms_lan_24),
            title = stringResource(R.string.network_proxy_title),
            subtitle = if (proxySettings.enabled &&
                (proxySettings.routeMode == ProxyRouteMode.SPLIT || proxySettings.proxyMediaEnabled)
            ) {
                formatAppHttpProxySummary(proxySettings)
            } else {
                formatAppHttpProxySummary(proxySettings) +
                    stringResource(R.string.network_proxy_direct_video_note)
            },
            checked = proxySettings.enabled,
            onCheckedChange = { enabled ->
                if (enabled && !isAppHttpProxyConfigured(proxySettings)) {
                    showProxyDialog = true
                } else {
                    NetworkProxyStore.save(context, proxySettings.copy(enabled = enabled))
                }
            },
            iconTint = siblingTints[0],
        )
        SettingsAdaptiveDivider()
        SettingClickableItem(
            icon = rememberSettingsVector(R.drawable.ph_graph_24, R.drawable.ms_hub_24),
            title = stringResource(R.string.network_proxy_address_title),
            value = formatAppHttpProxyEndpoint(proxySettings),
            subtitle = stringResource(R.string.network_proxy_address_summary),
            onClick = { showProxyDialog = true },
            iconTint = siblingTints[1],
        )
    }

    if (showProxyDialog) {
        NetworkProxyEditDialog(
            initial = proxySettings,
            onDismiss = { showProxyDialog = false },
            onConfirm = { next ->
                NetworkProxyStore.save(context, next)
                showProxyDialog = false
            },
        )
    }
}

@Composable
internal fun TelemetryConsentSection(
    crashTrackingEnabled: Boolean,
    analyticsEnabled: Boolean,
    onCrashTrackingChange: (Boolean) -> Unit,
    onAnalyticsChange: (Boolean) -> Unit,
) {
    val siblingTints = rememberSettingsSiblingIconTints(4, paletteOffset = 5)
    val globalTelemetryEnabled = resolveGlobalTelemetryEnabled(
        crashTrackingEnabled = crashTrackingEnabled,
        analyticsEnabled = analyticsEnabled,
    )
    var showDisclosureDialog by remember { mutableStateOf(false) }

    SettingsCardGroup {
        SettingsItemAnchor(TELEMETRY_GLOBAL_SETTING_ID) {
            SettingSwitchItem(
                icon = rememberSettingsSemanticIcon(SettingsIconRole.TELEMETRY_PRIVACY),
                title = stringResource(R.string.telemetry_section_title),
                subtitle = resolveGlobalTelemetrySubtitle(
                    crashTrackingEnabled = crashTrackingEnabled,
                    analyticsEnabled = analyticsEnabled,
                ),
                checked = globalTelemetryEnabled,
                onCheckedChange = { enabled ->
                    onCrashTrackingChange(enabled)
                    onAnalyticsChange(enabled)
                },
                iconTint = siblingTints[0],
            )
        }
        SettingsAdaptiveDivider()
        SettingsItemAnchor("diagnostics.crash_tracking_enabled") {
            SettingSwitchItem(
                icon = rememberSettingsSemanticIcon(SettingsIconRole.CRASH_TRACKING),
                title = settingItemTitle("diagnostics.crash_tracking_enabled"),
                subtitle = stringResource(R.string.telemetry_crash_summary),
                checked = crashTrackingEnabled,
                onCheckedChange = onCrashTrackingChange,
                iconTint = siblingTints[1],
            )
        }
        SettingsAdaptiveDivider()
        SettingsItemAnchor("diagnostics.analytics_enabled") {
            SettingSwitchItem(
                icon = rememberSettingsSemanticIcon(SettingsIconRole.ANALYTICS),
                title = settingItemTitle("diagnostics.analytics_enabled"),
                subtitle = stringResource(R.string.telemetry_analytics_summary),
                checked = analyticsEnabled,
                onCheckedChange = onAnalyticsChange,
                iconTint = siblingTints[2],
            )
        }
        SettingsAdaptiveDivider()
        SettingClickableItem(
            icon = rememberSettingsVector(R.drawable.ph_info_24, R.drawable.ms_info_24),
            title = stringResource(R.string.telemetry_disclosure_title),
            subtitle = stringResource(R.string.telemetry_disclosure_summary),
            onClick = { showDisclosureDialog = true },
            iconTint = siblingTints[3],
        )
    }

    if (showDisclosureDialog) {
        val scrollState = rememberScrollState()
        AppAlertDialog(
            onDismissRequest = { showDisclosureDialog = false },
            title = { AppText(stringResource(R.string.telemetry_disclosure_dialog_title), fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .verticalScroll(scrollState),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    TELEMETRY_DISCLOSURE_SECTIONS.forEach { section ->
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            AppText(
                                text = section.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = AppContentColors.primaryText(),
                            )
                            section.items.forEach { line ->
                                AppText(
                                    text = "• $line",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AppContentColors.secondaryText(),
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                AppDialogAction(onClick = { showDisclosureDialog = false }) {
                    AppText(stringResource(R.string.common_got_it))
                }
            },
            dismissButton = if (globalTelemetryEnabled) {
                {
                    AppDialogAction(
                        onClick = {
                            onCrashTrackingChange(false)
                            onAnalyticsChange(false)
                            showDisclosureDialog = false
                        },
                    ) {
                        AppText(stringResource(R.string.telemetry_disable_all))
                    }
                }
            } else {
                null
            },
        )
    }
}

@Composable
fun PrivacySection(
    privacyModeEnabled: Boolean,
    searchSuggestionsEnabled: Boolean,
    privacyContentAuthenticationEnabled: Boolean,
    crashTrackingEnabled: Boolean = false,
    analyticsEnabled: Boolean = false,
    onPrivacyModeChange: (Boolean) -> Unit,
    onSearchSuggestionsChange: (Boolean) -> Unit,
    onPrivacyContentAuthenticationChange: (Boolean) -> Unit,
    onCrashTrackingChange: (Boolean) -> Unit = {},
    onAnalyticsChange: (Boolean) -> Unit = {},
    onPermissionClick: () -> Unit,
    onSpacePrivacyClick: () -> Unit,
    onLoginActivityClick: () -> Unit,
    onMessageNotificationClick: () -> Unit,
    onBlockedListClick: () -> Unit,
    onCommentFraudHistoryClick: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val linkPreviewEnabled by remember(context) {
        SettingsManager.getLinkPreviewEnabled(context)
    }.collectAsStateWithLifecycle(initialValue = true)
    val linkPreviewScope by remember(context) {
        SettingsManager.getLinkPreviewScope(context)
    }.collectAsStateWithLifecycle(initialValue = SettingsManager.LinkPreviewScope.ALL_PUBLIC)
    val linkPreviewLoadMode by remember(context) {
        SettingsManager.getLinkPreviewLoadMode(context)
    }.collectAsStateWithLifecycle(initialValue = SettingsManager.LinkPreviewLoadMode.AUTO)
    val personalRecapEnabled by remember(context) {
        SettingsManager.getSubscriptionRecapEnabled(context)
    }.collectAsStateWithLifecycle(initialValue = false)
    val siblingTints = rememberSettingsSiblingIconTints(4, paletteOffset = 4)
    val permissionVisual = rememberSettingsEntryVisual(SettingsSearchTarget.PERMISSION)
    val spacePrivacyVisual = rememberSettingsEntryVisual(SettingsSearchTarget.SPACE_PRIVACY)
    val loginActivityVisual = rememberSettingsEntryVisual(SettingsSearchTarget.LOGIN_ACTIVITY)
    val messageNotificationVisual =
        rememberSettingsEntryVisual(SettingsSearchTarget.MESSAGE_NOTIFICATION)
    val blockedListVisual = rememberSettingsEntryVisual(SettingsSearchTarget.BLOCKED_LIST)
    val historyIcon = rememberSettingsSemanticIcon(SettingsIconRole.PRIVACY_HISTORY)
    val personalRecapIcon = rememberSettingsSemanticIcon(SettingsIconRole.PERSONAL_RECAP)
    val contentAuthenticationIcon = rememberSettingsSemanticIcon(
        SettingsIconRole.PRIVACY_CONTENT_AUTHENTICATION,
    )

    Column(modifier = Modifier.fillMaxWidth()) {
        SettingsDetailGroup(title = stringResource(R.string.privacy_group_history)) {
        SettingsCardGroup {
            SettingsItemAnchor("privacy.privacy_mode_enabled") {
                SettingSwitchItem(
                    icon = historyIcon,
                    title = settingItemTitle("privacy.privacy_mode_enabled"),
                    subtitle = stringResource(R.string.privacy_mode_summary),
                    checked = privacyModeEnabled,
                    onCheckedChange = onPrivacyModeChange,
                    iconTint = siblingTints[0]
                )
            }
            SettingsAdaptiveDivider()
            SettingsItemAnchor("privacy.privacy_content_authentication_enabled") {
                SettingSwitchItem(
                    icon = contentAuthenticationIcon,
                    title = settingItemTitle("privacy.privacy_content_authentication_enabled"),
                    subtitle = stringResource(R.string.privacy_content_auth_summary),
                    checked = privacyContentAuthenticationEnabled,
                    onCheckedChange = onPrivacyContentAuthenticationChange,
                    iconTint = siblingTints[1]
                )
            }
            SettingsAdaptiveDivider()
            SettingSwitchItem(
                icon = personalRecapIcon,
                title = stringResource(R.string.history_activity_stats),
                subtitle = stringResource(R.string.privacy_personal_recap_summary),
                checked = personalRecapEnabled,
                onCheckedChange = { enabled ->
                    scope.launch { SettingsManager.setSubscriptionRecapEnabled(context, enabled) }
                },
                iconTint = siblingTints[0],
            )
            SettingsAdaptiveDivider()
            SettingsItemAnchor("privacy.link_preview_enabled") {
                SettingSwitchItem(
                    icon = rememberSettingsSemanticIcon(SettingsIconRole.OPEN_LINKS),
                    title = settingItemTitle("privacy.link_preview_enabled"),
                    subtitle = settingSearchDescription("privacy.link_preview_enabled"),
                    checked = linkPreviewEnabled,
                    onCheckedChange = { enabled ->
                        scope.launch { SettingsManager.setLinkPreviewEnabled(context, enabled) }
                    },
                    iconTint = siblingTints[0],
                )
            }
            SettingsAdaptiveDivider()
            SettingsItemAnchor("privacy.link_preview_scope") {
                com.android.purebilibili.feature.settings.SettingsSingleChoicePreference(
                    title = settingItemTitle("privacy.link_preview_scope"),
                    subtitle = if (linkPreviewEnabled) {
                        settingSearchDescription("privacy.link_preview_scope")
                    } else {
                        stringResource(R.string.link_preview_sub_requires_enabled)
                    },
                    enabled = linkPreviewEnabled,
                    icon = com.android.purebilibili.core.ui.rememberAppVisibilityOnIcon(),
                    iconTint = siblingTints[1],
                    selectedValue = linkPreviewScope,
                    options = listOf(
                        com.android.purebilibili.core.ui.components.AppSegmentOption(
                            value = SettingsManager.LinkPreviewScope.ALL_PUBLIC,
                            label = stringResource(R.string.link_preview_scope_all),
                            description = stringResource(R.string.link_preview_scope_all_desc),
                        ),
                        com.android.purebilibili.core.ui.components.AppSegmentOption(
                            value = SettingsManager.LinkPreviewScope.BILIBILI_ONLY,
                            label = stringResource(R.string.link_preview_scope_bilibili),
                            description = stringResource(R.string.link_preview_scope_bilibili_desc),
                        ),
                    ),
                    onSelectionChange = { selected ->
                        scope.launch { SettingsManager.setLinkPreviewScope(context, selected) }
                    },
                )
            }
            SettingsAdaptiveDivider()
            SettingsItemAnchor("privacy.link_preview_load_mode") {
                com.android.purebilibili.feature.settings.SettingsSingleChoicePreference(
                    title = settingItemTitle("privacy.link_preview_load_mode"),
                    subtitle = if (linkPreviewEnabled) {
                        settingSearchDescription("privacy.link_preview_load_mode")
                    } else {
                        stringResource(R.string.link_preview_sub_requires_enabled)
                    },
                    enabled = linkPreviewEnabled,
                    icon = com.android.purebilibili.core.ui.rememberAppWifiIcon(),
                    iconTint = siblingTints[2],
                    selectedValue = linkPreviewLoadMode,
                    options = listOf(
                        com.android.purebilibili.core.ui.components.AppSegmentOption(
                            value = SettingsManager.LinkPreviewLoadMode.AUTO,
                            label = stringResource(R.string.link_preview_load_auto),
                            description = stringResource(R.string.link_preview_load_auto_desc),
                        ),
                        com.android.purebilibili.core.ui.components.AppSegmentOption(
                            value = SettingsManager.LinkPreviewLoadMode.WIFI_ONLY,
                            label = stringResource(R.string.link_preview_load_wifi),
                            description = stringResource(R.string.link_preview_load_wifi_desc),
                        ),
                        com.android.purebilibili.core.ui.components.AppSegmentOption(
                            value = SettingsManager.LinkPreviewLoadMode.MANUAL,
                            label = stringResource(R.string.link_preview_load_manual),
                            description = stringResource(R.string.link_preview_load_manual_desc),
                        ),
                    ),
                    onSelectionChange = { selected ->
                        scope.launch { SettingsManager.setLinkPreviewLoadMode(context, selected) }
                    },
                )
            }
        }
    }

    SettingsDetailGroup(title = stringResource(R.string.privacy_group_account_notifications)) {
        SettingsCardGroup {
            SettingsNavigationContainerOrigin(
                target = com.android.purebilibili.navigation3.BiliPaiNavKey.MessageNotificationSettings,
                first = true,
                last = false,
                onClick = onMessageNotificationClick,
            ) { contentModifier, open ->
                SettingClickableItem(
                    icon = messageNotificationVisual.icon,
                    iconPainter = messageNotificationVisual.iconResId?.let { painterResource(id = it) },
                    title = settingsDestinationCopy(SettingsSearchTarget.MESSAGE_NOTIFICATION).title,
                    subtitle = settingsDestinationCopy(SettingsSearchTarget.MESSAGE_NOTIFICATION).summary,
                    contentModifier = contentModifier,
                    onClick = open,
                    iconTint = messageNotificationVisual.iconTint,
                )
            }
            SettingsAdaptiveDivider()
            SettingsNavigationContainerOrigin(
                target = com.android.purebilibili.navigation3.BiliPaiNavKey.SpacePrivacySettings,
                first = false,
                last = false,
                onClick = onSpacePrivacyClick,
            ) { contentModifier, open ->
                SettingClickableItem(
                    icon = spacePrivacyVisual.icon,
                    iconPainter = spacePrivacyVisual.iconResId?.let { painterResource(id = it) },
                    title = settingsDestinationCopy(SettingsSearchTarget.SPACE_PRIVACY).title,
                    subtitle = settingsDestinationCopy(SettingsSearchTarget.SPACE_PRIVACY).summary,
                    contentModifier = contentModifier,
                    onClick = open,
                    iconTint = spacePrivacyVisual.iconTint,
                )
            }
            SettingsAdaptiveDivider()
            SettingsNavigationContainerOrigin(
                target = com.android.purebilibili.navigation3.BiliPaiNavKey.LoginActivitySettings,
                first = false,
                last = true,
                onClick = onLoginActivityClick,
            ) { contentModifier, open ->
                SettingClickableItem(
                    icon = loginActivityVisual.icon,
                    iconPainter = loginActivityVisual.iconResId?.let { painterResource(id = it) },
                    title = settingsDestinationCopy(SettingsSearchTarget.LOGIN_ACTIVITY).title,
                    subtitle = settingsDestinationCopy(SettingsSearchTarget.LOGIN_ACTIVITY).summary,
                    contentModifier = contentModifier,
                    onClick = open,
                    iconTint = loginActivityVisual.iconTint,
                )
            }
        }
    }

    SettingsDetailGroup(title = stringResource(R.string.privacy_group_permissions_blocking)) {
        SettingsCardGroup {
            SettingsNavigationContainerOrigin(
                target = com.android.purebilibili.navigation3.BiliPaiNavKey.PermissionSettings,
                first = true,
                last = false,
                onClick = onPermissionClick,
            ) { contentModifier, open ->
                SettingClickableItem(
                    icon = permissionVisual.icon,
                    iconPainter = permissionVisual.iconResId?.let { painterResource(id = it) },
                    title = settingsDestinationCopy(SettingsSearchTarget.PERMISSION).title,
                    contentModifier = contentModifier,
                    onClick = open,
                    iconTint = siblingTints[2]
                )
            }
            SettingsAdaptiveDivider()
            SettingsNavigationContainerOrigin(
                target = com.android.purebilibili.navigation3.BiliPaiNavKey.BlockedListSettings,
                first = false,
                last = false,
                onClick = onBlockedListClick,
            ) { contentModifier, open ->
                SettingClickableItem(
                    icon = blockedListVisual.icon,
                    iconPainter = blockedListVisual.iconResId?.let { painterResource(id = it) },
                    title = settingsDestinationCopy(SettingsSearchTarget.BLOCKED_LIST).title,
                    subtitle = settingsDestinationCopy(SettingsSearchTarget.BLOCKED_LIST).summary,
                    contentModifier = contentModifier,
                    onClick = open,
                    iconTint = siblingTints[3]
                )
            }
            SettingsAdaptiveDivider()
            SettingsNavigationContainerOrigin(
                target = com.android.purebilibili.navigation3.BiliPaiNavKey.CommentFraudHistorySettings,
                first = false,
                last = true,
                onClick = onCommentFraudHistoryClick,
            ) { contentModifier, open ->
                SettingClickableItem(
                    icon = rememberSettingsSemanticIcon(SettingsIconRole.COMMENT_CHECK_HISTORY),
                    title = stringResource(R.string.privacy_comment_check_history_title),
                    subtitle = stringResource(R.string.privacy_comment_check_history_summary),
                    contentModifier = contentModifier,
                    onClick = open,
                    iconTint = AppContentColors.secondaryText()
                )
            }
        }
    }

    SettingsDetailGroup(title = stringResource(R.string.telemetry_section_title)) {
        TelemetryConsentSection(
            crashTrackingEnabled = crashTrackingEnabled,
            analyticsEnabled = analyticsEnabled,
            onCrashTrackingChange = onCrashTrackingChange,
            onAnalyticsChange = onAnalyticsChange,
        )
    }
    }
}

@Composable
fun DataStorageSection(
    customDownloadPath: String?,
    customImageSavePath: String?,
    cacheSize: String,
    autoCacheClearInterval: SettingsManager.AutoCacheClearInterval,
    autoCacheClearThresholdGb: Int,
    onSettingsShareClick: () -> Unit,
    onWebDavBackupClick: () -> Unit,
    onDownloadPathClick: () -> Unit,
    onImageSavePathClick: () -> Unit,
    onClearCacheClick: () -> Unit,
    onAutoCacheClearIntervalChange: (SettingsManager.AutoCacheClearInterval) -> Unit,
    onAutoCacheClearThresholdChange: (Int) -> Unit
) {
    val settingsShareVisual = rememberSettingsEntryVisual(SettingsSearchTarget.SETTINGS_SHARE)
    val webDavVisual = rememberSettingsEntryVisual(SettingsSearchTarget.WEBDAV_BACKUP)
    val downloadPathVisual = rememberSettingsEntryVisual(SettingsSearchTarget.DOWNLOAD_PATH)
    val imageSavePathVisual = rememberSettingsEntryVisual(SettingsSearchTarget.IMAGE_SAVE_PATH)
    val clearCacheVisual = rememberSettingsEntryVisual(SettingsSearchTarget.CLEAR_CACHE)
    val autoClearCacheIcon = rememberSettingsSemanticIcon(SettingsIconRole.AUTO_CLEAR_CACHE)
    val cacheCapacityIcon = rememberSettingsSemanticIcon(SettingsIconRole.CACHE_CAPACITY_LIMIT)
    val siblingTints = rememberSettingsSiblingIconTints(7, paletteOffset = 2)
    val showExplicitActionChevron =
        rememberAdaptiveListVisualCapabilities().showExplicitActionChevron

    SettingsCardGroup {
        SettingsNavigationContainerOrigin(
            target = com.android.purebilibili.navigation3.BiliPaiNavKey.SettingsShare,
            first = true,
            last = false,
            onClick = onSettingsShareClick,
        ) { contentModifier, open ->
            SettingClickableItem(
                icon = settingsShareVisual.icon,
                iconPainter = settingsShareVisual.iconResId?.let { painterResource(id = it) },
                title = settingsDestinationCopy(SettingsSearchTarget.SETTINGS_SHARE).title,
                subtitle = settingsDestinationCopy(SettingsSearchTarget.SETTINGS_SHARE).summary,
                contentModifier = contentModifier,
                onClick = open,
                iconTint = siblingTints[0]
            )
        }
        SettingsAdaptiveDivider()
        // WebDAV 是“备份副本”场景，使用双文档图标比链路图标更贴合语义。
        SettingsNavigationContainerOrigin(
            target = com.android.purebilibili.navigation3.BiliPaiNavKey.WebDavBackup,
            first = false,
            last = false,
            onClick = onWebDavBackupClick,
        ) { contentModifier, open ->
            SettingClickableItem(
                icon = webDavVisual.icon,
                iconPainter = webDavVisual.iconResId?.let { painterResource(id = it) },
                title = settingsDestinationCopy(SettingsSearchTarget.WEBDAV_BACKUP).title,
                subtitle = settingsDestinationCopy(SettingsSearchTarget.WEBDAV_BACKUP).summary,
                contentModifier = contentModifier,
                onClick = open,
                iconTint = siblingTints[1]
            )
        }
        SettingsAdaptiveDivider()
        SettingClickableItem(
            icon = downloadPathVisual.icon,
            iconPainter = downloadPathVisual.iconResId?.let { painterResource(id = it) },
            title = settingsDestinationCopy(SettingsSearchTarget.DOWNLOAD_PATH).title,
            value = stringResource(if (customDownloadPath != null) R.string.common_custom else R.string.common_default),
            onClick = onDownloadPathClick,
            iconTint = siblingTints[2],
            showChevron = showExplicitActionChevron
        )
        SettingsAdaptiveDivider()
        SettingClickableItem(
            icon = imageSavePathVisual.icon,
            iconPainter = imageSavePathVisual.iconResId?.let { painterResource(id = it) },
            title = settingsDestinationCopy(SettingsSearchTarget.IMAGE_SAVE_PATH).title,
            value = stringResource(if (customImageSavePath != null) R.string.common_custom else R.string.common_default),
            onClick = onImageSavePathClick,
            iconTint = siblingTints[3],
            showChevron = showExplicitActionChevron
        )
        SettingsAdaptiveDivider()
        SettingClickableItem(
            icon = clearCacheVisual.icon,
            iconPainter = clearCacheVisual.iconResId?.let { painterResource(id = it) },
            title = settingsDestinationCopy(SettingsSearchTarget.CLEAR_CACHE).title,
            value = cacheSize,
            onClick = onClearCacheClick,
            iconTint = siblingTints[4],
            showChevron = showExplicitActionChevron
        )
        SettingsAdaptiveDivider()
        SettingsSingleChoicePreference(
            title = stringResource(R.string.storage_auto_clear_title),
            subtitle = stringResource(R.string.storage_auto_clear_summary),
            options = SettingsManager.AutoCacheClearInterval.entries.map { interval ->
                com.android.purebilibili.core.ui.components.AppSegmentOption(
                    value = interval,
                    label = interval.label
                )
            },
            selectedValue = autoCacheClearInterval,
            icon = autoClearCacheIcon,
            iconTint = siblingTints[5],
            onSelectionChange = onAutoCacheClearIntervalChange
        )
        SettingsAdaptiveDivider()
        SettingSliderItem(
            icon = cacheCapacityIcon,
            title = stringResource(R.string.storage_cache_limit_title),
            subtitle = stringResource(R.string.storage_cache_limit_summary),
            value = autoCacheClearThresholdGb.toFloat(),
            onValueChange = { value -> onAutoCacheClearThresholdChange(value.roundToInt()) },
            valueRange = 1f..20f,
            steps = 18,
            valueFormatter = { value -> "${value.roundToInt()} GB" },
            iconTint = siblingTints[6]
        )
    }
}

@Composable
private fun PluginCenterSection(
    pluginCount: Int,
    onPluginsClick: () -> Unit,
) {
    val pluginsVisual = rememberSettingsEntryVisual(SettingsSearchTarget.PLUGINS)
    SettingsCardGroup {
        SettingsNavigationContainerOrigin(
            target = com.android.purebilibili.navigation3.BiliPaiNavKey.PluginsSettings(),
            first = true,
            last = true,
            onClick = onPluginsClick,
        ) { contentModifier, open ->
            SettingClickableItem(
                icon = pluginsVisual.icon,
                iconPainter = pluginsVisual.iconResId?.let { painterResource(id = it) },
                title = settingsDestinationCopy(SettingsSearchTarget.PLUGINS).title,
                value = stringResource(R.string.plugins_enabled_count, pluginCount),
                contentModifier = contentModifier,
                onClick = open,
                iconTint = pluginsVisual.iconTint,
            )
        }
    }
}

@Composable
private fun DiagnosticsSection(
    crashTrackingEnabled: Boolean,
    analyticsEnabled: Boolean,
    enhancedDiagnosticLoggingEnabled: Boolean,
    onCrashTrackingChange: (Boolean) -> Unit,
    onAnalyticsChange: (Boolean) -> Unit,
    onEnhancedDiagnosticLoggingChange: (Boolean) -> Unit,
    onExportLogsClick: () -> Unit,
) {
    val siblingTints = rememberSettingsSiblingIconTints(2, paletteOffset = 5)
    val exportLogsVisual = rememberSettingsEntryVisual(SettingsSearchTarget.EXPORT_LOGS)
    val useMd3ExportLogsDescription = LocalAppUiStyle.current == AppUiStyle.MATERIAL3
    val exportLogsDescription = stringResource(R.string.diagnostics_export_summary)
    var showEnhancedDiagnosticConsent by remember { mutableStateOf(false) }

    SettingsCardGroup {
        SettingsItemAnchor("diagnostics.enhanced_diagnostic_logging_enabled") {
            SettingSwitchItem(
                icon = rememberSettingsVector(R.drawable.ph_bug_beetle_24, R.drawable.ms_pest_control_24),
                title = settingItemTitle("diagnostics.enhanced_diagnostic_logging_enabled"),
                subtitle = stringResource(
                    if (enhancedDiagnosticLoggingEnabled) {
                        R.string.diagnostics_detailed_log_on
                    } else {
                        R.string.diagnostics_detailed_log_off
                    }
                ),
                checked = enhancedDiagnosticLoggingEnabled,
                onCheckedChange = { enabled ->
                    if (enabled) showEnhancedDiagnosticConsent = true
                    else onEnhancedDiagnosticLoggingChange(false)
                },
                iconTint = siblingTints[0],
            )
        }
        SettingsAdaptiveDivider()
        SettingClickableItem(
            icon = exportLogsVisual.icon,
            iconPainter = exportLogsVisual.iconResId?.let { painterResource(id = it) },
            title = settingsDestinationCopy(SettingsSearchTarget.EXPORT_LOGS).title,
            subtitle = exportLogsDescription,
            onClick = onExportLogsClick,
            iconTint = siblingTints[1],
        )
    }

    if (showEnhancedDiagnosticConsent) {
        AppAlertDialog(
            onDismissRequest = { showEnhancedDiagnosticConsent = false },
            title = { AppText(stringResource(R.string.diagnostics_consent_title), fontWeight = FontWeight.Bold) },
            text = {
                AppText(
                    text = stringResource(R.string.diagnostics_consent_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = AppContentColors.secondaryText(),
                )
            },
            confirmButton = {
                AppDialogAction(
                    onClick = {
                        showEnhancedDiagnosticConsent = false
                        onEnhancedDiagnosticLoggingChange(true)
                    }
                ) { AppText(stringResource(R.string.diagnostics_consent_confirm)) }
            },
            dismissButton = {
                AppDialogAction(onClick = { showEnhancedDiagnosticConsent = false }) {
                    AppText(stringResource(R.string.common_cancel))
                }
            },
        )
    }
}

/**
 * Adaptive dialog for app HTTP proxy host/port (API traffic only).
 * Uses design-system adaptive entry points so Material 3 style renders MD3
 * primitives and Miuix style renders Miuix native components.
 */
@Composable
private fun NetworkProxyEditDialog(
    initial: AppHttpProxySettings,
    onDismiss: () -> Unit,
    onConfirm: (AppHttpProxySettings) -> Unit,
) {
    var host by remember(initial) { mutableStateOf(initial.host) }
    var portText by remember(initial) { mutableStateOf(initial.portText) }
    var enabled by remember(initial) { mutableStateOf(initial.enabled) }
    var splitByDomain by remember(initial) { mutableStateOf(initial.routeMode == ProxyRouteMode.SPLIT) }
    var proxyMediaEnabled by remember(initial) { mutableStateOf(initial.proxyMediaEnabled) }
    var domainsText by remember(initial) {
        mutableStateOf(initial.proxiedDomains.joinToString(separator = "\n"))
    }
    val draft = AppHttpProxySettings(
        enabled = enabled,
        host = sanitizeProxyHostInput(host),
        portText = sanitizeProxyPortInput(portText),
        routeMode = if (splitByDomain) ProxyRouteMode.SPLIT else ProxyRouteMode.GLOBAL,
        proxiedDomains = parseProxyDomainRules(domainsText),
        proxyMediaEnabled = proxyMediaEnabled,
    )
    val canSave = !enabled || isAppHttpProxyConfigured(draft)

    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = {
            AppText(
                text = stringResource(R.string.network_proxy_dialog_title),
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                AppText(
                    text = stringResource(
                        if (enabled && splitByDomain) {
                            R.string.network_proxy_split_hint
                        } else {
                            R.string.network_proxy_global_hint
                        }
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText(),
                )
                AppTextField(
                    value = host,
                    onValueChange = { host = it },
                    label = stringResource(R.string.network_proxy_host_label),
                    placeholder = "127.0.0.1",
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                AppTextField(
                    value = portText,
                    onValueChange = { portText = sanitizeProxyPortInput(it) },
                    label = stringResource(R.string.network_proxy_port_label),
                    placeholder = "7890",
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    AppText(
                        text = stringResource(R.string.network_proxy_enable_switch),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    AppAdaptiveSwitch(
                        checked = enabled,
                        onCheckedChange = { enabled = it },
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .alpha(if (enabled) 1f else 0.38f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        AppText(
                            text = stringResource(R.string.network_proxy_split_title),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        AppText(
                            text = stringResource(R.string.network_proxy_split_summary),
                            style = MaterialTheme.typography.bodySmall,
                            color = AppContentColors.secondaryText(),
                        )
                    }
                    AppAdaptiveSwitch(
                        checked = splitByDomain,
                        onCheckedChange = { splitByDomain = it },
                        enabled = enabled,
                    )
                }
                if (enabled && !splitByDomain) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            AppText(
                                text = stringResource(R.string.network_proxy_media_title),
                                style = MaterialTheme.typography.bodyLarge,
                            )
                            AppText(
                                text = stringResource(R.string.network_proxy_media_summary),
                                style = MaterialTheme.typography.bodySmall,
                                color = AppContentColors.secondaryText(),
                            )
                        }
                        AppAdaptiveSwitch(
                            checked = proxyMediaEnabled,
                            onCheckedChange = { proxyMediaEnabled = it },
                        )
                    }
                }
                if (enabled && splitByDomain) {
                    AppTextField(
                        value = domainsText,
                        onValueChange = { domainsText = it },
                        label = stringResource(R.string.network_proxy_domains_label),
                        placeholder = "aicu.cc",
                        singleLine = false,
                        minLines = 3,
                        maxLines = 6,
                        modifier = Modifier.fillMaxWidth(),
                        supportingText = {
                            AppText(
                                text = stringResource(R.string.network_proxy_domains_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = AppContentColors.secondaryText(),
                            )
                        },
                    )
                }
                if (enabled && !isAppHttpProxyConfigured(draft)) {
                    AppText(
                        text = stringResource(R.string.network_proxy_invalid_input),
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.error(),
                    )
                }
            }
        },
        confirmButton = {
            AppDialogAction(
                enabled = canSave,
                onClick = { onConfirm(draft) },
            ) {
                AppText(stringResource(R.string.common_save))
            }
        },
        dismissButton = {
            AppDialogAction(onClick = onDismiss) {
                AppText(stringResource(R.string.common_cancel))
            }
        },
    )
}

@Composable
fun AboutSection(
    versionName: String,
    appIconKey: String,
    easterEggEnabled: Boolean,
    onLicenseClick: () -> Unit,
    onGithubClick: () -> Unit,
    onVerificationClick: () -> Unit,
    onBuildSourceClick: () -> Unit,
    onBuildFingerprintClick: () -> Unit,
    onCheckUpdateClick: () -> Unit,
    onViewReleaseNotesClick: () -> Unit,
    autoCheckUpdateEnabled: Boolean,
    onAutoCheckUpdateChange: (Boolean) -> Unit,
    appUpdateChannel: SettingsManager.AppUpdateChannel,
    onAppUpdateChannelChange: (SettingsManager.AppUpdateChannel) -> Unit,
    onVersionClick: () -> Unit,
    onReplayOnboardingClick: () -> Unit,
    onEasterEggChange: (Boolean) -> Unit,
    updateStatusText: String = stringResource(R.string.settings_update_tap_to_check),
    isCheckingUpdate: Boolean = false,
    verificationLabel: String = stringResource(R.string.about_verification_unverified),
    verificationSubtitle: String = stringResource(R.string.about_verification_no_official_info),
    buildSourceValue: String = stringResource(R.string.settings_build_source_local),
    buildSourceSubtitle: String = stringResource(R.string.about_build_source_unlinked),
    buildFingerprintValue: String = stringResource(R.string.settings_build_fingerprint_unavailable),
    buildFingerprintCopyValue: String = stringResource(R.string.settings_build_fingerprint_unavailable),
    buildFingerprintSubtitle: String = stringResource(R.string.about_build_fingerprint_unscanned),
    versionClickCount: Int = 0,
    versionClickThreshold: Int = EasterEggs.VERSION_EASTER_EGG_THRESHOLD,
    onMiuixHeroHeightChanged: (Int) -> Unit = {},
    afterOverview: (@Composable () -> Unit)? = null,
) {
    val context = LocalContext.current
    val initialIconAppearance = remember(context) { SettingsManager.getAppIconAppearanceSync(context) }
    val appIconAppearance by remember(context) { SettingsManager.getAppIconAppearance(context) }
        .collectAsStateWithLifecycle(
            initialValue = initialIconAppearance
        )
    val appIconRes = remember(appIconKey, appIconAppearance) {
        resolveIconOptionPreviewRes(appIconKey, appIconAppearance)
    }
    var showUpdateHighlights by rememberSaveable { mutableStateOf(false) }
    if (showUpdateHighlights) {
        com.android.purebilibili.feature.settings.highlights.UpdateHighlightsHost(
            manualOpen = true,
            onManualDismiss = { showUpdateHighlights = false },
        )
    }
    var detailDialogContent by remember { mutableStateOf<AppBuildInfoDialogContent?>(null) }
    val easterEggTint = rememberSettingsEntryTint(AppSemanticAccentRole.TERTIARY, AppContentColors.warning())
    val updateSiblingTints = rememberSettingsSiblingIconTints(8, paletteOffset = 3)
    val licensesVisual = rememberSettingsEntryVisual(SettingsSearchTarget.OPEN_SOURCE_LICENSES)
    val openSourceHomeVisual = rememberSettingsEntryVisual(SettingsSearchTarget.OPEN_SOURCE_HOME)
    val checkUpdateVisual = rememberSettingsEntryVisual(SettingsSearchTarget.CHECK_UPDATE)
    val releaseNotesVisual = rememberSettingsEntryVisual(SettingsSearchTarget.VIEW_RELEASE_NOTES)
    val replayOnboardingVisual = rememberSettingsEntryVisual(SettingsSearchTarget.REPLAY_ONBOARDING)
    val notificationIcon = rememberSettingsSemanticIcon(SettingsIconRole.AUTO_CHECK_UPDATE)
    val sparklesIcon = rememberSettingsSemanticIcon(SettingsIconRole.EASTER_EGG)
    val verificationIcon = rememberSettingsSemanticIcon(SettingsIconRole.BUILD_VERIFICATION)
    val buildSourceIcon = rememberSettingsSemanticIcon(SettingsIconRole.BUILD_SOURCE)
    val buildFingerprintIcon = rememberSettingsSemanticIcon(SettingsIconRole.BUILD_FINGERPRINT)

    val safeThreshold = versionClickThreshold.coerceAtLeast(1)
    val normalizedClickCount = versionClickCount.coerceAtLeast(0)
    val versionHint = when {
        normalizedClickCount <= 0 -> null
        normalizedClickCount >= safeThreshold -> stringResource(R.string.about_easter_egg_unlocked)
        else -> stringResource(R.string.about_easter_egg_remaining, safeThreshold - normalizedClickCount)
    }

    detailDialogContent?.let { dialogContent ->
        val dialogScrollState = rememberScrollState()
        AppAlertDialog(
            onDismissRequest = { detailDialogContent = null },
            title = { AppText(dialogContent.title) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp)
                        .verticalScroll(dialogScrollState)
                ) {
                    AppText(
                        text = dialogContent.value,
                        style = MaterialTheme.typography.titleMedium,
                        color = AppContentColors.primaryText()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    AppText(
                        text = dialogContent.body,
                        style = MaterialTheme.typography.bodyMedium,
                        color = AppContentColors.secondaryText()
                    )
                }
            },
            confirmButton = {
                AppDialogAction(
                    onClick = {
                        when (dialogContent.action) {
                            AppBuildInfoDialogAction.VIEW_VERIFICATION -> onVerificationClick()
                            AppBuildInfoDialogAction.VIEW_BUILD_SOURCE -> onBuildSourceClick()
                            AppBuildInfoDialogAction.VIEW_BUILD_FINGERPRINT -> onBuildFingerprintClick()
                        }
                        detailDialogContent = null
                    }
                ) {
                    AppText(dialogContent.actionLabel)
                }
            },
            dismissButton = {
                AppDialogAction(onClick = { detailDialogContent = null }) {
                    AppText(stringResource(R.string.common_close))
                }
            }
        )
    }

    if (LocalAppUiStyle.current == AppUiStyle.MIUIX) {
        MiuixAboutOverview(
            versionName = versionName,
            appIconRes = appIconRes,
            versionHint = versionHint,
            onVersionClick = onVersionClick,
            modifier = Modifier.fillMaxWidth(),
            onHeroHeightChanged = onMiuixHeroHeightChanged,
        )
    } else {
        MaterialAboutOverview(
            versionName = versionName,
            appIconRes = appIconRes,
            versionHint = versionHint,
            onVersionClick = onVersionClick,
            modifier = Modifier.fillMaxWidth(),
        )
    }
    Spacer(modifier = Modifier.height(12.dp))

    afterOverview?.invoke()

    SettingsSectionTitle(title = stringResource(R.string.about_group_source_verification))
    SettingsCardGroup {
        SettingClickableItem(
            icon = openSourceHomeVisual.icon,
            iconPainter = openSourceHomeVisual.iconResId?.let { painterResource(id = it) },
            title = settingsDestinationCopy(SettingsSearchTarget.OPEN_SOURCE_HOME).title,
            value = settingsDestinationCopy(SettingsSearchTarget.OPEN_SOURCE_HOME).summary,
            onClick = onGithubClick,
            iconTint = openSourceHomeVisual.iconTint,
            enableCopy = true,
            onCopyRequest = rememberClipboardCopyHandler(),
        )
        SettingsAdaptiveDivider()
        SettingsNavigationContainerOrigin(
            target = com.android.purebilibili.navigation3.BiliPaiNavKey.OpenSourceLicenses,
            first = false,
            last = false,
            onClick = onLicenseClick,
        ) { contentModifier, open ->
            SettingClickableItem(
                icon = licensesVisual.icon,
                iconPainter = licensesVisual.iconResId?.let { painterResource(id = it) },
                title = settingsDestinationCopy(SettingsSearchTarget.OPEN_SOURCE_LICENSES).title,
                contentModifier = contentModifier,
                onClick = open,
                iconTint = licensesVisual.iconTint
            )
        }
        SettingsAdaptiveDivider()
        SettingClickableItem(
            icon = verificationIcon,
            title = stringResource(R.string.about_apk_verification_title),
            subtitle = verificationSubtitle,
            value = verificationLabel,
            onClick = {
                detailDialogContent = resolveVerificationDialogContent(
                    label = verificationLabel,
                    summary = verificationSubtitle
                )
            },
            iconTint = when (verificationLabel) {
                localizedString(R.string.w16a_verified, "已验证") -> AppContentColors.success()
                localizedString(R.string.w16a_likely_verified, "基本可验证") -> AppContentColors.accent()
                else -> AppContentColors.warning()
            }
        )
        SettingsAdaptiveDivider()
        SettingClickableItem(
            icon = buildSourceIcon,
            title = stringResource(R.string.about_build_source_title),
            subtitle = buildSourceSubtitle,
            value = buildSourceValue,
            onClick = {
                detailDialogContent = resolveBuildSourceDialogContent(
                    value = buildSourceValue,
                    subtitle = buildSourceSubtitle
                )
            },
            iconTint = AppContentColors.secondaryText(),
            enableCopy = true,
            onCopyRequest = rememberClipboardCopyHandler(),
        )
        SettingsAdaptiveDivider()
        SettingClickableItem(
            icon = buildFingerprintIcon,
            title = "SHA-256",
            subtitle = buildFingerprintSubtitle,
            value = buildFingerprintValue,
            copyValue = buildFingerprintCopyValue,
            onClick = {
                detailDialogContent = resolveBuildFingerprintDialogContent(
                    value = buildFingerprintValue,
                    fullValue = buildFingerprintCopyValue,
                    subtitle = buildFingerprintSubtitle
                )
            },
            iconTint = AppContentColors.secondaryText(),
            enableCopy = true,
            onCopyRequest = rememberClipboardCopyHandler(),
        )
    }
    Spacer(modifier = Modifier.height(12.dp))

    SettingsSectionTitle(title = stringResource(R.string.about_group_updates))
    SettingsCardGroup {
        SettingClickableItem(
            icon = rememberSettingsSemanticIcon(SettingsIconRole.CURRENT_RELEASE_NOTES),
            title = stringResource(R.string.about_current_release_title),
            subtitle = stringResource(R.string.about_current_release_summary),
            value = "v$versionName",
            onClick = { showUpdateHighlights = true },
            iconTint = AppContentColors.accent(),
        )
        SettingsAdaptiveDivider()
        SettingClickableItem(
            icon = checkUpdateVisual.icon,
            iconPainter = checkUpdateVisual.iconResId?.let { painterResource(id = it) },
            title = settingsDestinationCopy(SettingsSearchTarget.CHECK_UPDATE).title,
            value = if (isCheckingUpdate) {
                stringResource(R.string.settings_update_checking)
            } else {
                updateStatusText
            },
            onClick = onCheckUpdateClick,
            iconTint = updateSiblingTints[1]
        )
        SettingsAdaptiveDivider()
        SettingClickableItem(
            icon = releaseNotesVisual.icon,
            iconPainter = releaseNotesVisual.iconResId?.let { painterResource(id = it) },
            title = settingsDestinationCopy(SettingsSearchTarget.VIEW_RELEASE_NOTES).title,
            onClick = onViewReleaseNotesClick,
            iconTint = updateSiblingTints[2]
        )
        SettingsAdaptiveDivider()
        SettingsItemAnchor("help.auto_check_update_enabled") {
            SettingSwitchItem(
                icon = notificationIcon,
                title = settingItemTitle("help.auto_check_update_enabled"),
                subtitle = resolveAutoCheckUpdateSubtitle(autoCheckEnabled = autoCheckUpdateEnabled),
                checked = autoCheckUpdateEnabled,
                onCheckedChange = onAutoCheckUpdateChange,
                iconTint = updateSiblingTints[3]
            )
        }
        SettingsAdaptiveDivider()
        SettingsSingleChoicePreference(
            title = stringResource(R.string.about_update_channel_title),
            subtitle = appUpdateChannel.description,
            options = SettingsManager.AppUpdateChannel.entries.map { channel ->
                com.android.purebilibili.core.ui.components.AppSegmentOption(
                    value = channel,
                    label = channel.label
                )
            },
            selectedValue = appUpdateChannel,
            icon = rememberSettingsSemanticIcon(SettingsIconRole.UPDATE_CHANNEL),
            iconTint = updateSiblingTints[4],
            onSelectionChange = onAppUpdateChannelChange
        )
        SettingsAdaptiveDivider()
        AppUpdateMirrorPreferences(
            switchIconTint = updateSiblingTints[5],
            sourceIconTint = updateSiblingTints[6],
            addressIconTint = updateSiblingTints[7],
        )
    }
    Spacer(modifier = Modifier.height(12.dp))

    SettingsSectionTitle(title = stringResource(R.string.about_group_usage_feedback))
    SettingsCardGroup {
        SettingClickableItem(
            icon = replayOnboardingVisual.icon,
            iconPainter = replayOnboardingVisual.iconResId?.let { painterResource(id = it) },
            title = settingsDestinationCopy(SettingsSearchTarget.REPLAY_ONBOARDING).title,
            value = settingsDestinationCopy(SettingsSearchTarget.REPLAY_ONBOARDING).summary,
            onClick = onReplayOnboardingClick,
            iconTint = replayOnboardingVisual.iconTint
        )
        SettingsAdaptiveDivider()
        SettingsItemAnchor("help.easter_egg_enabled") {
            SettingSwitchItem(
                icon = sparklesIcon,
                title = settingItemTitle("help.easter_egg_enabled"),
                subtitle = stringResource(R.string.about_easter_egg_summary),
                checked = easterEggEnabled,
                onCheckedChange = onEasterEggChange,
                iconTint = easterEggTint
            )
        }
    }
}

@Composable
private fun AppUpdateMirrorPreferences(
    switchIconTint: Color,
    sourceIconTint: Color,
    addressIconTint: Color,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val preference = rememberAppUpdateMirrorPreference()
    var editCustomMirror by rememberSaveable { mutableStateOf(false) }
    SettingsItemAnchor("help.github_mirror_enabled") {
        SettingSwitchItem(
            icon = rememberSettingsSemanticIcon(SettingsIconRole.UPDATE_MIRROR_ENABLED),
            title = settingItemTitle("help.github_mirror_enabled"),
            subtitle = resolveGithubMirrorEnabledSubtitle(preference.enabled),
            checked = preference.enabled,
            onCheckedChange = { enabled ->
                scope.launch { SettingsManager.setAppUpdateMirrorEnabled(context, enabled) }
            },
            iconTint = switchIconTint,
        )
    }
    if (preference.enabled) {
        SettingsAdaptiveDivider()
        SettingsSingleChoicePreference(
            title = stringResource(R.string.about_mirror_source_title),
            options = AppUpdateMirror.entries.map { mirror ->
                com.android.purebilibili.core.ui.components.AppSegmentOption(value = mirror, label = mirror.label)
            },
            selectedValue = preference.source,
            icon = rememberSettingsSemanticIcon(SettingsIconRole.UPDATE_MIRROR),
            iconTint = sourceIconTint,
            onSelectionChange = { mirror ->
                if (mirror == AppUpdateMirror.CUSTOM && preference.customPrefix.isEmpty()) {
                    editCustomMirror = true
                } else {
                    scope.launch { SettingsManager.setAppUpdateMirror(context, mirror) }
                }
            },
        )
        if (preference.source == AppUpdateMirror.CUSTOM) {
            SettingsAdaptiveDivider()
            SettingClickableItem(
                icon = rememberSettingsSemanticIcon(SettingsIconRole.UPDATE_MIRROR_ADDRESS),
                title = stringResource(R.string.about_mirror_custom_url_title),
                subtitle = preference.customPrefix.takeIf(String::isNotEmpty)
                    ?: stringResource(R.string.about_mirror_custom_url_hint),
                iconTint = addressIconTint,
                onClick = { editCustomMirror = true },
            )
        }
    }
    if (editCustomMirror) {
        AppUpdateCustomMirrorDialog(
            initialPrefix = preference.customPrefix,
            onConfirm = { prefix ->
                editCustomMirror = false
                scope.launch { SettingsManager.setAppUpdateCustomMirror(context, prefix, useAsDefault = true) }
            },
            onDismiss = { editCustomMirror = false },
        )
    }
}

internal data class AboutDeveloper(
    val name: String,
    val githubLogin: String,
    val avatarResId: Int? = null,
    val avatarUrl: String? = null
) {
    val profileUrl: String get() = "https://github.com/$githubLogin"
}

// 名单依据仓库的 GitHub 贡献记录维护，合并同一开发者的别名，不收录自动化账号。
// 已有本地头像继续复用；新增开发者使用公开头像链接，不在关于页请求贡献者 API。
internal val AboutDevelopers = listOf(
    AboutDeveloper("jay3-yy", "jay3-yy", R.drawable.avatar_jay3_yy),
    AboutDeveloper(
        name = "Piracola",
        githubLogin = "Piracola",
        avatarUrl = "https://avatars.githubusercontent.com/u/116626041?v=4"
    ),
    AboutDeveloper(
        name = "CoderTCY",
        githubLogin = "CoderTCY",
        avatarUrl = "https://avatars.githubusercontent.com/u/73740771?v=4"
    ),
    AboutDeveloper(
        name = "1290000",
        githubLogin = "1290000",
        avatarUrl = "https://avatars.githubusercontent.com/u/223883074?v=4"
    ),
    AboutDeveloper("Chenx Dust", "chenx-dust", R.drawable.avatar_chenx_dust),
    AboutDeveloper("usontong", "UsonTong", R.drawable.avatar_usontong),
    AboutDeveloper("Leko", "lekoOwO", R.drawable.avatar_lekoowo),
    AboutDeveloper("TanakaLun", "TanakaLun", R.drawable.avatar_tanakalun),
    AboutDeveloper("Matt Van Horn", "mvanhorn", R.drawable.avatar_mvanhorn),
    AboutDeveloper("qyo123oyq", "qyo123oyq", R.drawable.avatar_qyo123oyq),
    AboutDeveloper(
        name = "maxzrb",
        githubLogin = "maxzrb",
        avatarUrl = "https://avatars.githubusercontent.com/u/114979598?v=4"
    ),
    AboutDeveloper(
        name = "xiaoniao427",
        githubLogin = "xiaoniao427",
        avatarUrl = "https://avatars.githubusercontent.com/u/115906803?v=4"
    ),
    AboutDeveloper(
        name = "zensu357",
        githubLogin = "zensu357",
        avatarUrl = "https://avatars.githubusercontent.com/u/109052061?v=4"
    ),
    AboutDeveloper(
        name = "Kurarion",
        githubLogin = "Kurarion",
        avatarUrl = "https://avatars.githubusercontent.com/u/29721634?v=4"
    ),
    AboutDeveloper(
        name = "MuonChaser",
        githubLogin = "MuonChaser",
        avatarUrl = "https://avatars.githubusercontent.com/u/140365375?v=4"
    ),
    AboutDeveloper(
        name = "tom613951",
        githubLogin = "tom613951",
        avatarUrl = "https://avatars.githubusercontent.com/u/111942871?v=4"
    ),
    AboutDeveloper(
        name = "Cornfy",
        githubLogin = "Cornfy",
        avatarUrl = "https://avatars.githubusercontent.com/u/97228122?v=4"
    ),
    AboutDeveloper(
        name = "cunminF",
        githubLogin = "cunminF",
        avatarUrl = "https://avatars.githubusercontent.com/u/326400924?v=4"
    ),
    AboutDeveloper(
        name = "converk",
        githubLogin = "converk",
        avatarUrl = "https://avatars.githubusercontent.com/u/34793421?v=4"
    ),
    AboutDeveloper(
        name = "Hikari0618",
        githubLogin = "Hikari0618",
        avatarUrl = "https://avatars.githubusercontent.com/u/90288898?v=4"
    ),
    AboutDeveloper(
        name = "ajax-prog",
        githubLogin = "ajax-prog",
        avatarUrl = "https://avatars.githubusercontent.com/u/175576147?v=4"
    ),
    AboutDeveloper(
        name = "bugrsix",
        githubLogin = "bugrsix",
        avatarUrl = "https://avatars.githubusercontent.com/u/104134191?v=4"
    ),
    AboutDeveloper(
        name = "longdaydream40",
        githubLogin = "longdaydream40",
        avatarUrl = "https://avatars.githubusercontent.com/u/216629344?v=4"
    ),
    AboutDeveloper(
        name = "Aralc7",
        githubLogin = "Aralc7",
        avatarUrl = "https://avatars.githubusercontent.com/u/212843035?v=4"
    ),
    AboutDeveloper(
        name = "Des1d3rium",
        githubLogin = "Des1d3rium",
        avatarUrl = "https://avatars.githubusercontent.com/u/43518696?v=4"
    ),
    AboutDeveloper(
        name = "DSQsqblxhq",
        githubLogin = "DSQsqblxhq",
        avatarUrl = "https://avatars.githubusercontent.com/u/104306833?v=4"
    ),
    AboutDeveloper(
        name = "Roroca-1",
        githubLogin = "Roroca-1",
        avatarUrl = "https://avatars.githubusercontent.com/u/81666000?v=4"
    ),
)

@Composable
internal fun AboutDeveloperItem(
    developer: AboutDeveloper,
    modifier: Modifier = Modifier,
) {
    val uriHandler = LocalUriHandler.current
    Column(
        modifier = modifier
            .width(76.dp)
            .clip(AppShapes.container(ContainerLevel.Chip))
            .clickable { uriHandler.openUri(developer.profileUrl) }
            .padding(horizontal = AppSpacingTokens.ExtraSmall, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            developer.avatarUrl?.let { avatarUrl ->
                PageAwareAsyncImage(
                    model = avatarUrl,
                    contentDescription = stringResource(R.string.about_developer_avatar_desc, developer.name),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize()
                )
            } ?: developer.avatarResId?.let { avatarResId ->
                Image(
                    painter = painterResource(id = avatarResId),
                    contentDescription = stringResource(R.string.about_developer_avatar_desc, developer.name),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize()
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        AppText(
            text = developer.name,
            style = MaterialTheme.typography.bodySmall,
            color = AppContentColors.primaryText(),
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
