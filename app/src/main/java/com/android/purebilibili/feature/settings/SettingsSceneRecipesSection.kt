package com.android.purebilibili.feature.settings

import com.android.purebilibili.core.ui.components.appHorizontalScroll as horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import com.android.purebilibili.core.ui.components.appVerticalScroll as verticalScroll
import com.android.purebilibili.core.store.PlaybackCompletionBehavior
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.theme.AppUiStyle
import com.android.purebilibili.core.theme.LocalAppUiStyle
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppHapticScene
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.LocalAppThemeConfig
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppPreferenceDivider
import com.android.purebilibili.core.ui.components.AppPreferenceSectionTitle
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.rememberAppHapticFeedback
import com.android.purebilibili.feature.audio.player.SLEEP_TIMER_FADE_DURATION_DEFAULT_SEC
import androidx.compose.runtime.mutableStateOf
import kotlinx.coroutines.launch
import com.android.purebilibili.core.util.localizedString
import com.android.purebilibili.core.ui.AppStatusPillBus
import com.android.purebilibili.core.ui.AppDialogAction

private fun AppearanceSceneRecipe.semanticIcon(): ImageVector = when (this) {
    AppearanceSceneRecipe.NATIVE_MD3 -> Icons.Outlined.Palette
    AppearanceSceneRecipe.FLUID_MIUIX -> Icons.Outlined.Tune
    AppearanceSceneRecipe.LIQUID_GLASS -> Icons.Outlined.AutoAwesome
    AppearanceSceneRecipe.MIDNIGHT_AMOLED -> Icons.Outlined.DarkMode
}

private fun PlaybackSceneRecipe.semanticIcon(): ImageVector = when (this) {
    PlaybackSceneRecipe.BINGE_IMMERSIVE -> Icons.Outlined.Movie
    PlaybackSceneRecipe.LATE_NIGHT_PODCAST -> Icons.Outlined.Headphones
    PlaybackSceneRecipe.SPEED_RUNNER -> Icons.Outlined.Bolt
}

/**
 * 外观设置顶部场景化一键配方栏（受「配方与玩法引导」开关控制，默认开启）。
 */
@Composable
internal fun AppearanceSceneRecipesSection(
    viewModel: SettingsViewModel,
    palettes: ThemeOptionPreviewPalettes,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val guidesEnabled by remember(context) {
        SettingsManager.getSettingsRecipeGuidesEnabled(context)
    }.collectAsStateWithLifecycle(initialValue = true)
    val undo by viewModel.appearanceUndo.collectAsStateWithLifecycle()
    if (!guidesEnabled) {
        undo?.let { AppearanceUndoButton(viewModel, it) }
        return
    }

    val scope = rememberCoroutineScope()
    val haptics = rememberAppHapticFeedback(AppHapticScene.CONTROLS)
    val recipes = remember { filterAppearanceRecipesForApi() }
    val uiStyle = LocalAppUiStyle.current
    val themeConfig = LocalAppThemeConfig.current
    val themeMode by remember(context) { SettingsManager.getThemeMode(context) }
        .collectAsStateWithLifecycle(initialValue = AppThemeMode.FOLLOW_SYSTEM)
    val darkThemeStyle by remember(context) { SettingsManager.getDarkThemeStyle(context) }
        .collectAsStateWithLifecycle(initialValue = DarkThemeStyle.DEFAULT)
    val colorSource by remember(context) { SettingsManager.getMd3ColorSource(context) }
        .collectAsStateWithLifecycle(initialValue = Md3ColorSource.FOLLOW_WALLPAPER)
    val schedule by remember(context) { SettingsManager.getDarkThemeSchedule(context) }
        .collectAsStateWithLifecycle(initialValue = DarkThemeSchedule())
    val customizedItems = remember(schedule.enabled, uiStyle, themeMode, darkThemeStyle, themeConfig.liquidGlassEnabled, colorSource, themeConfig.focusViewingHideStatsEnabled) {
        collectCustomizedAppearanceSettings(
            uiStyleLabel = if (uiStyle == AppUiStyle.MIUIX) "Miuix" else "Material 3",
            isDefaultUiStyle = uiStyle == AppUiStyle.MATERIAL3,
            themeModeLabel = themeMode.label,
            isFollowSystemTheme = themeMode == AppThemeMode.FOLLOW_SYSTEM,
            amoledDarkEnabled = darkThemeStyle == DarkThemeStyle.AMOLED,
            liquidGlassEnabled = themeConfig.liquidGlassEnabled,
            colorSource = colorSource,
            focusViewingHideStatsEnabled = themeConfig.focusViewingHideStatsEnabled,
            scheduleEnabled = schedule.enabled,
        )
    }
    var showCustomizedDialog by remember { mutableStateOf(false) }
    var confirmReset by remember { mutableStateOf(false) }
    var pendingRecipe by rememberSaveable { mutableStateOf<AppearanceSceneRecipe?>(null) }

    Column(modifier = modifier.fillMaxWidth()) {
        RecipeSectionHeader(
            title = stringResource(R.string.w16b_recipe_app_title),
            customizedCount = customizedItems.size,
            onShowCustomized = { showCustomizedDialog = true },
            onHide = {
                scope.launch {
                    SettingsManager.setSettingsRecipeGuidesEnabled(context, false)
                    AppStatusPillBus.showOrToast(context, localizedString(R.string.w16b_recipe_hidden_msg, "已隐藏配方引导，可在使用技巧中重新开启"))
                }
            },
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            recipes.forEach { recipe ->
                SceneRecipeCard(
                    icon = recipe.semanticIcon(),
                    title = recipe.title,
                    subtitle = recipe.subtitle,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        pendingRecipe = recipe
                    },
                    preview = { RecipeThumbnail(recipe, palettes) },
                )
            }
            SceneRecipeCard(
                icon = Icons.Outlined.Restore,
                title = stringResource(R.string.w16b_recipe_reset_app),
                subtitle = stringResource(R.string.w16b_recipe_m3_sys),
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    confirmReset = true
                },
            )
        }
        undo?.let { AppearanceUndoButton(viewModel, it) }
    }

    pendingRecipe?.let { recipe ->
        AppearanceRecipeDialog(
            recipe = recipe,
            onDismiss = { pendingRecipe = null },
            onApply = {
                pendingRecipe = null
                viewModel.applyAppearanceRecipe(recipe)
            },
        )
    }

    if (confirmReset) {
        CustomizedSettingsSummaryDialog(
            title = stringResource(R.string.w16b_recipe_reset_app),
            items = customizedItems,
            onDismiss = { confirmReset = false },
            onReset = {
                viewModel.applySceneRecipe { context ->
                    SettingsManager.setThemePresentation(
                        context,
                        AppUiStyle.MATERIAL3,
                        liquidGlassEnabled = false,
                    )
                    SettingsManager.setThemeMode(context, AppThemeMode.FOLLOW_SYSTEM, disableSchedule = true)
                    SettingsManager.setDarkThemeStyle(context, DarkThemeStyle.DEFAULT)
                    SettingsManager.setDynamicColor(context, true)
                    SettingsManager.setFocusViewingHideStatsEnabled(context, false)
                    viewModel.clearAppearanceUndo()
                    AppStatusPillBus.showOrToast(context, localizedString(R.string.w16b_recipe_reset_app_msg, "已恢复默认外观风格"))
                }
            },
        )
    }

    if (showCustomizedDialog) {
        CustomizedSettingsSummaryDialog(
            title = stringResource(R.string.w16b_recipe_custom_app),
            items = customizedItems,
            onDismiss = { showCustomizedDialog = false },
        )
    }
}

@Composable
private fun RecipeThumbnail(recipe: AppearanceSceneRecipe, palettes: ThemeOptionPreviewPalettes) {
    when (recipe) {
        AppearanceSceneRecipe.NATIVE_MD3 -> SettingsOptionPreviewThumb(SettingsOptionPreview.ThemeStyle(false))
        AppearanceSceneRecipe.FLUID_MIUIX -> SettingsOptionPreviewThumb(SettingsOptionPreview.ThemeStyle(true))
        AppearanceSceneRecipe.MIDNIGHT_AMOLED -> ThemeOptionPreviewThumb(ThemeOptionPreviewKind.AMOLED, palettes)
        AppearanceSceneRecipe.LIQUID_GLASS -> AppIcon(
            imageVector = recipe.semanticIcon(), contentDescription = null,
            tint = AppContentColors.accent(), modifier = Modifier.size(30.dp),
        )
    }
}

@Composable
private fun AppearanceUndoButton(viewModel: SettingsViewModel, change: AppearanceUndo) {
    AppTextButton(
        onClick = { viewModel.undoAppearanceRecipe(change) },
        modifier = Modifier.fillMaxWidth(),
    ) {
        AppText(stringResource(R.string.recipe_undo, change.recipe.title))
    }
}

/**
 * 播放设置顶部高频场景配方栏（受「配方与玩法引导」开关控制，默认开启）。
 */
@Composable
internal fun PlaybackSceneRecipesSection(
    viewModel: SettingsViewModel,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val guidesEnabled by remember(context) {
        SettingsManager.getSettingsRecipeGuidesEnabled(context)
    }.collectAsStateWithLifecycle(initialValue = true)
    if (!guidesEnabled) return

    val scope = rememberCoroutineScope()
    val haptics = rememberAppHapticFeedback(AppHapticScene.CONTROLS)
    val autoPlayEnabled by remember(context) { SettingsManager.getAutoPlay(context) }
        .collectAsStateWithLifecycle(initialValue = remember(context) { SettingsManager.getAutoPlaySync(context) })
    val completion by remember(context) { SettingsManager.getPlaybackCompletionBehavior(context) }
        .collectAsStateWithLifecycle(initialValue = PlaybackCompletionBehavior.STOP_AFTER_CURRENT)
    val bgPlayEnabled by remember(context) { SettingsManager.getBackgroundPlaybackEnabled(context) }
        .collectAsStateWithLifecycle(initialValue = remember(context) { SettingsManager.getBackgroundPlaybackEnabledSync(context) })
    val loudnessEnabled by remember(context) { SettingsManager.getLoudnessNormalizationEnabled(context) }
        .collectAsStateWithLifecycle(initialValue = remember(context) { SettingsManager.getLoudnessNormalizationEnabledSync(context) })
    val sleepFadeEnabled by remember(context) { SettingsManager.getSleepTimerFadeOutEnabled(context) }
        .collectAsStateWithLifecycle(initialValue = remember(context) { SettingsManager.getSleepTimerFadeOutEnabledSync(context) })
    val sleepFadeDurationSec by remember(context) { SettingsManager.getSleepTimerFadeDurationSec(context) }
        .collectAsStateWithLifecycle(initialValue = remember(context) { SettingsManager.getSleepTimerFadeDurationSecSync(context) })
    val longPressSpeedLockEnabled by remember(context) { SettingsManager.getLongPressSpeedLockEnabled(context) }
        .collectAsStateWithLifecycle(initialValue = remember(context) { SettingsManager.getLongPressSpeedLockEnabledSync(context) })
    val twoFingerVerticalSpeedEnabled by remember(context) { SettingsManager.getTwoFingerVerticalSpeedEnabled(context) }
        .collectAsStateWithLifecycle(initialValue = false)
    val twoFingerHorizontalSpeedEnabled by remember(context) { SettingsManager.getTwoFingerHorizontalSpeedEnabled(context) }
        .collectAsStateWithLifecycle(initialValue = false)
    val stopOnExit by remember(context) { SettingsManager.getStopPlaybackOnExit(context) }
        .collectAsStateWithLifecycle(initialValue = true)
    val ambient by remember(context) { SettingsManager.getVideoAmbientSettings(context) }
        .collectAsStateWithLifecycle(initialValue = com.android.purebilibili.feature.video.ambient.AmbientSettings())
    val customizedItems = remember(
        completion,
        stopOnExit,
        ambient.enabled,
        autoPlayEnabled,
        bgPlayEnabled,
        loudnessEnabled,
        sleepFadeEnabled,
        sleepFadeDurationSec,
        longPressSpeedLockEnabled,
        twoFingerVerticalSpeedEnabled,
        twoFingerHorizontalSpeedEnabled,
    ) {
        collectCustomizedPlaybackSettings(
            autoPlayEnabled = autoPlayEnabled,
            bgPlayEnabled = bgPlayEnabled,
            completion = completion,
            stopOnExit = stopOnExit,
            ambientEnabled = ambient.enabled,
            loudnessEnabled = loudnessEnabled,
            sleepFadeEnabled = sleepFadeEnabled,
            sleepFadeDurationSec = sleepFadeDurationSec,
            longPressSpeedLockEnabled = longPressSpeedLockEnabled,
            twoFingerVerticalSpeedEnabled = twoFingerVerticalSpeedEnabled,
            twoFingerHorizontalSpeedEnabled = twoFingerHorizontalSpeedEnabled,
        )
    }
    var showCustomizedDialog by remember { mutableStateOf(false) }
    var confirmReset by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxWidth()) {
        RecipeSectionHeader(
            title = stringResource(R.string.w16b_recipe_pb_title),
            customizedCount = customizedItems.size,
            onShowCustomized = { showCustomizedDialog = true },
            onHide = {
                scope.launch {
                    SettingsManager.setSettingsRecipeGuidesEnabled(context, false)
                    AppStatusPillBus.showOrToast(context, localizedString(R.string.w16b_recipe_hidden_msg, "已隐藏配方引导，可在使用技巧中重新开启"))
                }
            },
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            PlaybackSceneRecipe.entries.forEach { recipe ->
                SceneRecipeCard(
                    icon = recipe.semanticIcon(),
                    title = recipe.title,
                    subtitle = recipe.subtitle,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        viewModel.applySceneRecipe { context ->
                            when (recipe) {
                                PlaybackSceneRecipe.BINGE_IMMERSIVE -> {
                                    SettingsManager.setPlaybackCompletionBehavior(context, PlaybackCompletionBehavior.CONTINUE_CURRENT_LOGIC)
                                    SettingsManager.setAutoPlay(context, true)
                                    SettingsManager.setVideoAmbientEnabled(context, true)
                                }
                                PlaybackSceneRecipe.LATE_NIGHT_PODCAST -> {
                                    SettingsManager.setStopPlaybackOnExit(context, false)
                                    SettingsManager.setBackgroundPlaybackEnabled(context, true)
                                    SettingsManager.setLoudnessNormalizationEnabled(context, true)
                                    SettingsManager.setSleepTimerFadeOutEnabled(context, true)
                                    SettingsManager.setSleepTimerFadeDurationSec(context, 20)
                                }
                                PlaybackSceneRecipe.SPEED_RUNNER -> {
                                    SettingsManager.setPlaybackCompletionBehavior(context, PlaybackCompletionBehavior.CONTINUE_CURRENT_LOGIC)
                                    SettingsManager.setAutoPlay(context, true)
                                    SettingsManager.setLongPressSpeedLockEnabled(context, true)
                                    SettingsManager.setTwoFingerVerticalSpeedEnabled(context, true)
                                }
                            }
                            com.android.purebilibili.core.util.AnalyticsHelper.logRecipeApplied(
                                category = "playback",
                                recipeId = recipe.name.lowercase(),
                            )
                            AppStatusPillBus.showOrToast(context, recipe.summaryToast)
                        }
                    },
                )
            }
            SceneRecipeCard(
                icon = Icons.Outlined.Restore,
                title = stringResource(R.string.w16b_recipe_reset_pb),
                subtitle = stringResource(R.string.w16b_recipe_reset_pb_sub),
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    confirmReset = true
                },
            )
        }
    }

    if (confirmReset) {
        CustomizedSettingsSummaryDialog(
            title = stringResource(R.string.w16b_recipe_reset_pb),
            items = customizedItems,
            onDismiss = { confirmReset = false },
            onReset = {
                viewModel.applySceneRecipe { context ->
                    SettingsManager.setPlaybackCompletionBehavior(context, PlaybackCompletionBehavior.STOP_AFTER_CURRENT)
                    SettingsManager.setAutoPlay(context, false)
                    SettingsManager.setBackgroundPlaybackEnabled(context, false)
                    SettingsManager.setStopPlaybackOnExit(context, true)
                    SettingsManager.setVideoAmbientEnabled(context, false)
                    SettingsManager.setLoudnessNormalizationEnabled(context, false)
                    SettingsManager.setLongPressSpeedLockEnabled(context, false)
                    SettingsManager.setTwoFingerVerticalSpeedEnabled(context, false)
                    SettingsManager.setSleepTimerFadeOutEnabled(context, true)
                    SettingsManager.setSleepTimerFadeDurationSec(context, SLEEP_TIMER_FADE_DURATION_DEFAULT_SEC)
                    AppStatusPillBus.showOrToast(context, localizedString(R.string.w16b_recipe_reset_pb_msg, "已恢复默认播放配方项"))
                }
            },
        )
    }

    if (showCustomizedDialog) {
        CustomizedSettingsSummaryDialog(
            title = stringResource(R.string.w16b_recipe_custom_pb),
            items = customizedItems,
            onDismiss = { showCustomizedDialog = false },
        )
    }
}

@Composable
private fun RecipeSectionHeader(
    title: String,
    customizedCount: Int,
    onShowCustomized: () -> Unit,
    onHide: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        AppPreferenceSectionTitle(title)
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (customizedCount > 0) {
                AppTextButton(onClick = onShowCustomized) {
                    AppText(
                        text = stringResource(R.string.w16b_modified_cnt_fmt, customizedCount),
                        style = MaterialTheme.typography.labelMedium,
                        color = AppContentColors.accent(),
                    )
                }
            }
            AppTextButton(onClick = onHide) {
                AppText(
                    text = localizedString(R.string.w11_hide, "隐藏"),
                    style = MaterialTheme.typography.labelMedium,
                    color = AppContentColors.secondaryText(),
                )
            }
        }
    }
}

@Composable
private fun CustomizedSettingsSummaryDialog(
    title: String,
    items: List<CustomizedSettingSummary>,
    onDismiss: () -> Unit,
    onReset: (() -> Unit)? = null,
) {
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { AppText(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (items.isEmpty()) {
                    AppText(
                        text = localizedString(R.string.w16b_all_common_default, "当前常用设置均为默认值。"),
                        style = MaterialTheme.typography.bodyMedium,
                        color = AppContentColors.secondaryText(),
                    )
                } else {
                    items.forEachIndexed { index, entry ->
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            AppText(
                                text = entry.title,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = AppContentColors.primaryText(),
                            )
                            AppText(
                                text = stringResource(R.string.w16b_cur_vs_def_fmt, entry.currentValue, entry.defaultValue),
                                style = MaterialTheme.typography.bodySmall,
                                color = AppContentColors.secondaryText(),
                            )
                        }
                        if (index < items.lastIndex) AppPreferenceDivider(startIndent = 0.dp)
                    }
                }
            }
        },
        confirmButton = {
            if (onReset != null && items.isNotEmpty()) {
                AppDialogAction(onClick = {
                    onDismiss()
                    onReset()
                }) { AppText(title) }
            } else {
                AppDialogAction(onClick = onDismiss) { AppText(stringResource(R.string.w11_got_it)) }
            }
        },
        dismissButton = {
            if (onReset != null && items.isNotEmpty()) {
                AppDialogAction(onClick = onDismiss) { AppText(stringResource(R.string.common_cancel)) }
            }
        },
    )
}

@Composable
private fun SceneRecipeCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    preview: (@Composable () -> Unit)? = null,
) {
    AppSurface(
        onClick = onClick,
        shape = AppShapes.container(ContainerLevel.Card),
        color = com.android.purebilibili.core.ui.components.adaptivePreferenceGroupContainerColor(),
        modifier = Modifier
            .width(172.dp)
            .heightIn(min = 82.dp),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            preview?.invoke()
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (preview == null) AppIcon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = AppContentColors.accent(),
                    modifier = Modifier.size(16.dp),
                )
                AppText(
                    text = title,
                    style = com.android.purebilibili.core.ui.appSectionLabelTextStyle(),
                    fontWeight = FontWeight.SemiBold,
                    color = AppContentColors.primaryText(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            AppText(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = AppContentColors.secondaryText(),
                minLines = 2,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * 设置搜索空态的「隐藏手感精选」轮换卡片（同样受「配方与玩法引导」开关控制）。
 */
@Composable
internal fun SettingsHiddenGemsSpotlightCard(
    onExploreGem: (SettingsHiddenGem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val guidesEnabled by remember(context) {
        SettingsManager.getSettingsRecipeGuidesEnabled(context)
    }.collectAsStateWithLifecycle(initialValue = true)
    if (!guidesEnabled) return

    val gems = SETTINGS_HIDDEN_GEMS
    if (gems.isEmpty()) return
    var index by rememberSaveable { mutableIntStateOf(0) }
    val current = gems[index.coerceIn(0, gems.lastIndex)]
    val haptics = rememberAppHapticFeedback(AppHapticScene.CONTROLS)

    AppSurface(
        shape = AppShapes.container(ContainerLevel.Card),
        color = com.android.purebilibili.core.ui.components.adaptivePreferenceGroupContainerColor(),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    AppIcon(
                        imageVector = Icons.Outlined.Lightbulb,
                        contentDescription = null,
                        tint = AppContentColors.accent(),
                        modifier = Modifier.size(16.dp),
                    )
                    AppText(
                        text = stringResource(R.string.settings_search_hidden_gems_title),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = AppContentColors.accent(),
                    )
                }
                AppIconButton(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        index = resolveNextHiddenGemIndex(index, gems.size)
                    },
                    modifier = Modifier.size(32.dp),
                ) {
                    AppIcon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = stringResource(R.string.settings_search_hidden_gems_next),
                        tint = AppContentColors.secondaryText(),
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
            AppText(
                text = current.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = AppContentColors.primaryText(),
            )
            AppText(
                text = current.description,
                style = MaterialTheme.typography.bodySmall,
                color = AppContentColors.secondaryText(),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                AppTextButton(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onExploreGem(current)
                    },
                ) {
                    AppText(stringResource(R.string.settings_search_hidden_gems_explore))
                }
            }
        }
    }
}
