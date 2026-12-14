package com.android.purebilibili.feature.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.R
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppHapticScene
import com.android.purebilibili.core.ui.AppSemanticIconFamily
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.AppSpacingTokens
import com.android.purebilibili.core.ui.AppStatusPillBus
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.isAppInDarkTheme
import com.android.purebilibili.feature.settings.AppThemeMode
import com.android.purebilibili.core.ui.blur.BlurSurfaceType
import com.android.purebilibili.core.ui.blur.LocalAppGlassContainer
import com.android.purebilibili.core.ui.blur.unifiedBlur
import com.android.purebilibili.core.ui.components.AppFilterChip
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppSwitch
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.components.appActionClickable
import com.android.purebilibili.core.ui.currentAppSemanticIconFamily
import com.android.purebilibili.core.ui.rememberAppChevronForwardIcon
import com.android.purebilibili.core.ui.rememberAppClearIcon
import com.android.purebilibili.core.ui.rememberAppHapticFeedback
import com.android.purebilibili.core.ui.rememberAppPhosphorIconOrNull
import com.android.purebilibili.feature.home.components.LiquidGlassTuning
import com.android.purebilibili.feature.home.components.biliPaiFloatingDockShell
import com.android.purebilibili.feature.home.components.resolveFloatingDockGeometryScale
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.blur.Backdrop
import java.time.LocalDateTime
import com.android.purebilibili.core.ui.AppDialogAction

private const val SLEEP_REMINDER_AUTO_DISMISS_DELAY_MS = 8_000L

/** 首页深夜睡眠提醒浮条与设置弹窗宿主，状态变化局限在独立组合范围。 */
@Composable
internal fun HomeSleepReminderHost(
    visibleInChrome: Boolean,
    listTopPadding: Dp,
    isLiquidGlassEnabled: Boolean,
    isHeaderBlurEnabled: Boolean,
    isBottomBarBlurEnabled: Boolean,
    backdrop: Backdrop?,
    hazeState: HazeState?,
    liquidGlassTuning: LiquidGlassTuning,
    bannerVisibleState: MutableState<Boolean>,
    bannerHeightPxState: MutableIntState,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val config by remember(context) {
        SettingsManager.getSleepReminderConfig(context)
    }.collectAsStateWithLifecycle(initialValue = SleepReminderConfig())
    var clockMinuteTick by remember { mutableIntStateOf(0) }
    LaunchedEffect(visibleInChrome, config.enabled, config.bedtimeMinutesOfDay) {
        if (!visibleInChrome || !config.enabled) return@LaunchedEffect
        while (true) {
            delay(60_000L)
            clockMinuteTick++
        }
    }
    var showSettingsDialog by remember { mutableStateOf(false) }
    var autoDismissedInSession by rememberSaveable { mutableStateOf(false) }
    val isDarkTheme = isAppInDarkTheme()
    val shouldShowBanner = remember(visibleInChrome, autoDismissedInSession, config, clockMinuteTick) {
        visibleInChrome && !autoDismissedInSession &&
            shouldShowHomeSleepReminderBanner(config, LocalDateTime.now())
    }
    LaunchedEffect(shouldShowBanner, showSettingsDialog, config.bedtimeMinutesOfDay, config.dismissedNightKey) {
        if (!shouldShowBanner || showSettingsDialog) return@LaunchedEffect
        delay(SLEEP_REMINDER_AUTO_DISMISS_DELAY_MS)
        autoDismissedInSession = true
    }
    val bannerVisibility = remember { MutableTransitionState(false) }
    bannerVisibility.targetState = shouldShowBanner
    val bannerActive = bannerVisibility.currentState || bannerVisibility.targetState
    LaunchedEffect(bannerActive) {
        bannerVisibleState.value = bannerActive
        if (!bannerActive) {
            bannerHeightPxState.intValue = 0
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            bannerVisibleState.value = false
            bannerHeightPxState.intValue = 0
        }
    }
    val overlayMotionSpec = remember { resolveHomeOverlayMotionSpec() }
    val overlayChromeColors = rememberHomeGlassChromeColors(
        glassEnabled = isLiquidGlassEnabled,
        blurEnabled = isHeaderBlurEnabled || isBottomBarBlurEnabled,
    )
    val refreshTipAppearance = remember(isLiquidGlassEnabled, isHeaderBlurEnabled, isBottomBarBlurEnabled) {
        resolveHomeRefreshTipAppearance(
            liquidGlassEnabled = isLiquidGlassEnabled,
            blurEnabled = isHeaderBlurEnabled || isBottomBarBlurEnabled,
        )
    }

    val dismissForTonight: () -> Unit = {
        val nightKey = resolveSleepReminderNightKey(LocalDateTime.now())
        scope.launch {
            SettingsManager.dismissSleepReminderForNight(context, nightKey)
        }
    }
    val switchToDarkMode: () -> Unit = {
        scope.launch {
            SettingsManager.setThemeMode(context, AppThemeMode.DARK)
            AppStatusPillBus.showOrToast(
                context,
                context.getString(R.string.w8h_sleep_reminder_switched_dark_toast),
            )
        }
    }

    AnimatedVisibility(
        visibleState = bannerVisibility,
        enter = fadeIn(animationSpec = tween(overlayMotionSpec.refreshTipEnterFadeDurationMillis)) +
            slideInVertically(
                animationSpec = tween(overlayMotionSpec.refreshTipSlideDurationMillis),
                initialOffsetY = { -it },
            ),
        exit = fadeOut(animationSpec = tween(overlayMotionSpec.refreshTipExitFadeDurationMillis)) +
            slideOutVertically(
                animationSpec = tween(overlayMotionSpec.refreshTipSlideDurationMillis),
                targetOffsetY = { -it },
            ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                top = (listTopPadding - 4.dp).coerceAtLeast(0.dp),
                start = AppSpacingTokens.Medium,
                end = AppSpacingTokens.Medium,
            )
            .zIndex(95f),
    ) {
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.TopCenter,
        ) {
            HomeSleepReminderBanner(
                config = config,
                usePlainSurface = refreshTipAppearance.surfaceStyle == HomeRefreshTipSurfaceStyle.PLAIN,
                containerColor = if (refreshTipAppearance.surfaceStyle == HomeRefreshTipSurfaceStyle.PLAIN) {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                } else {
                    overlayChromeColors.containerColor
                },
                borderColor = overlayChromeColors.borderColor,
                borderWidthDp = refreshTipAppearance.borderWidthDp,
                tonalElevationDp = refreshTipAppearance.tonalElevationDp,
                shadowElevationDp = maxOf(refreshTipAppearance.shadowElevationDp, 4f),
                backdrop = backdrop,
                hazeState = hazeState,
                blurEnabled = isHeaderBlurEnabled || isBottomBarBlurEnabled,
                liquidGlassTuning = liquidGlassTuning,
                onHeightChanged = { bannerHeightPxState.intValue = it },
                onClick = { showSettingsDialog = true },
                onDismiss = dismissForTonight,
                onSwitchToDarkMode = if (!isDarkTheme) switchToDarkMode else null,
            )
        }
    }

    if (showSettingsDialog) {
        HomeSleepReminderDialog(
            config = config,
            onDismissRequest = { showSettingsDialog = false },
            onSave = { enabled, bedtimeMinutes ->
                scope.launch {
                    SettingsManager.setSleepReminderEnabled(context, enabled)
                    SettingsManager.setSleepReminderBedtimeMinutes(context, bedtimeMinutes)
                    if (enabled) {
                        SettingsManager.dismissSleepReminderForNight(context, "")
                    }
                    showSettingsDialog = false
                }
            },
            onDismissTonight = {
                dismissForTonight()
                showSettingsDialog = false
            },
            onSwitchToDarkMode = if (!isDarkTheme) switchToDarkMode else null,
        )
    }
}

@Composable
private fun HomeSleepReminderBanner(
    config: SleepReminderConfig,
    usePlainSurface: Boolean,
    containerColor: androidx.compose.ui.graphics.Color,
    borderColor: androidx.compose.ui.graphics.Color,
    borderWidthDp: Float,
    tonalElevationDp: Float,
    shadowElevationDp: Float,
    backdrop: Backdrop?,
    hazeState: HazeState?,
    blurEnabled: Boolean,
    liquidGlassTuning: LiquidGlassTuning,
    onHeightChanged: (Int) -> Unit,
    onClick: () -> Unit,
    onDismiss: () -> Unit,
    onSwitchToDarkMode: (() -> Unit)? = null,
) {
    val haptics = rememberAppHapticFeedback(AppHapticScene.CONTROLS)
    var dragOffsetX by remember { mutableFloatStateOf(0f) }
    val phosphorChevron = rememberAppPhosphorIconOrNull("KeyboardArrowRight")
    val useMiuixChevron = phosphorChevron == null && currentAppSemanticIconFamily() == AppSemanticIconFamily.MIUIX
    val shape = AppShapes.container(ContainerLevel.Pill)
    val compactHint = if (config.bedtimeMinutesOfDay >= 0) {
        formatSleepReminderTime(config.bedtimeMinutesOfDay)
    } else {
        stringResource(R.string.w8h_sleep_reminder_subtitle)
    }
    val bannerContent: @Composable () -> Unit = {
        Row(
            modifier = Modifier
                .wrapContentWidth()
                .widthIn(min = 210.dp, max = 356.dp)
                .padding(start = 14.dp, top = 6.dp, bottom = 6.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f, fill = false),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                AppText(
                    text = stringResource(R.string.w8h_sleep_reminder_title),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = AppContentColors.primaryText(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (onSwitchToDarkMode == null) {
                    AppText(
                        text = "· $compactHint",
                        style = MaterialTheme.typography.labelSmall,
                        color = AppContentColors.secondaryText(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(modifier = Modifier.width(6.dp))
            if (onSwitchToDarkMode != null) {
                AppSurface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                    modifier = Modifier
                        .clip(CircleShape)
                        .appActionClickable {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSwitchToDarkMode()
                        },
                ) {
                    AppText(
                        text = stringResource(R.string.w8h_sleep_reminder_switch_dark),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
                Spacer(modifier = Modifier.width(2.dp))
            } else {
                AppIcon(
                    imageVector = rememberAppChevronForwardIcon(),
                    contentDescription = null,
                    tint = AppContentColors.secondaryText(),
                    modifier = if (useMiuixChevron) Modifier.size(width = 8.dp, height = 13.dp) else Modifier.size(14.dp),
                )
            }
            AppIconButton(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onDismiss()
                },
                modifier = Modifier.size(24.dp),
            ) {
                AppIcon(
                    imageVector = rememberAppClearIcon(),
                    contentDescription = stringResource(R.string.w8h_sleep_reminder_close_cd),
                    tint = AppContentColors.secondaryText(),
                    modifier = Modifier.size(13.dp),
                )
            }
        }
    }

    Box(
        modifier = Modifier
            .wrapContentWidth()
            .widthIn(min = 210.dp, max = 356.dp)
            .onSizeChanged { onHeightChanged(it.height) }
            .graphicsLayer { translationX = dragOffsetX }
            .pointerInput(onDismiss) {
                detectHorizontalDragGestures(
                    onDragEnd = {
                        if (kotlin.math.abs(dragOffsetX) > 120f) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onDismiss()
                        } else {
                            dragOffsetX = 0f
                        }
                    },
                    onDragCancel = { dragOffsetX = 0f },
                ) { change, dragAmount ->
                    change.consume()
                    dragOffsetX += dragAmount
                }
            },
    ) {
        if (backdrop != null) {
            CompositionLocalProvider(LocalAppGlassContainer provides null) {
                Box(
                    modifier = Modifier
                        .wrapContentWidth()
                        .biliPaiFloatingDockShell(
                            backdrop = backdrop,
                            shape = shape,
                            containerColor = AppSurfaceTokens.cardContainer(),
                            pressProgress = 0f,
                            lensIntensity = resolveFloatingDockGeometryScale(56f),
                            liquidGlassTuning = liquidGlassTuning,
                        )
                        .appActionClickable {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onClick()
                        },
                ) {
                    bannerContent()
                }
            }
        } else {
            val hazeModifier = if (blurEnabled && hazeState != null) {
                Modifier
                    .clip(shape)
                    .unifiedBlur(
                        hazeState = hazeState,
                        shape = shape,
                        surfaceType = BlurSurfaceType.BOTTOM_BAR,
                    )
            } else Modifier
            AppSurface(
                shape = shape,
                color = containerColor,
                border = if (!usePlainSurface && borderWidthDp > 0f) {
                    BorderStroke(borderWidthDp.dp, borderColor)
                } else null,
                tonalElevation = tonalElevationDp.dp,
                shadowElevation = shadowElevationDp.dp,
                modifier = Modifier
                    .wrapContentWidth()
                    .then(hazeModifier)
                    .appActionClickable {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onClick()
                    },
                content = bannerContent,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HomeSleepReminderDialog(
    config: SleepReminderConfig,
    onDismissRequest: () -> Unit,
    onSave: (enabled: Boolean, bedtimeMinutes: Int) -> Unit,
    onDismissTonight: () -> Unit,
    showDismissTonightButton: Boolean = true,
    onPreviewBanner: (() -> Unit)? = null,
    onSwitchToDarkMode: (() -> Unit)? = null,
) {
    var enabled by remember(config.enabled) { mutableStateOf(config.enabled) }
    var selectedMinutes by remember(config.bedtimeMinutesOfDay) { mutableIntStateOf(config.bedtimeMinutesOfDay) }

    AppAlertDialog(
        onDismissRequest = onDismissRequest,
        title = {
            AppText(
                text = stringResource(R.string.w8h_sleep_reminder_dialog_title),
                color = AppContentColors.primaryText(),
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        AppText(
                            text = stringResource(R.string.w8h_sleep_reminder_enable_label),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = AppContentColors.primaryText(),
                            textAlign = TextAlign.Start,
                        )
                        AppText(
                            text = stringResource(R.string.w8h_sleep_reminder_enable_sub),
                            style = MaterialTheme.typography.bodySmall,
                            color = AppContentColors.secondaryText(),
                            textAlign = TextAlign.Start,
                        )
                    }
                    AppSwitch(
                        checked = enabled,
                        onCheckedChange = { enabled = it },
                    )
                }

                if (enabled) {
                    AppText(
                        text = stringResource(R.string.w8h_sleep_reminder_time_label),
                        style = MaterialTheme.typography.labelLarge,
                        color = AppContentColors.secondaryText(),
                        textAlign = TextAlign.Start,
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SLEEP_REMINDER_PRESET_MINUTES.forEach { preset ->
                            val label = if (preset < 0) {
                                stringResource(R.string.w8h_sleep_reminder_auto)
                            } else {
                                formatSleepReminderTime(preset)
                            }
                            AppFilterChip(
                                selected = selectedMinutes == preset,
                                onClick = { selectedMinutes = preset },
                                label = { AppText(label) },
                            )
                        }
                    }
                }
                if (onPreviewBanner != null || onSwitchToDarkMode != null) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (onSwitchToDarkMode != null) {
                            AppTextButton(onClick = onSwitchToDarkMode) {
                                AppText(stringResource(R.string.w8h_sleep_reminder_switch_dark))
                            }
                        }
                        if (onPreviewBanner != null) {
                            AppTextButton(onClick = onPreviewBanner) {
                                AppText(stringResource(R.string.w8h_sleep_reminder_preview_action))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            AppDialogAction(onClick = { onSave(enabled, selectedMinutes) }) {
                AppText(stringResource(R.string.w8h_confirm))
            }
        },
        dismissButton = {
            if (showDismissTonightButton) {
                AppDialogAction(onClick = onDismissTonight) {
                    AppText(stringResource(R.string.w8h_sleep_reminder_dismiss_tonight))
                }
            } else {
                AppDialogAction(onClick = onDismissRequest) {
                    AppText(stringResource(android.R.string.cancel))
                }
            }
        },
    )
}

/** 供设置页在白天实时预览首页深夜睡眠提醒浮条效果。 */
@Composable
internal fun HomeSleepReminderBannerPreviewDialog(
    config: SleepReminderConfig,
    onDismissRequest: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isDarkTheme = isAppInDarkTheme()
    val switchToDarkMode: (() -> Unit)? = if (!isDarkTheme) {
        {
            scope.launch {
                SettingsManager.setThemeMode(context, AppThemeMode.DARK)
                AppStatusPillBus.showOrToast(
                    context,
                    context.getString(R.string.w8h_sleep_reminder_switched_dark_toast),
                )
            }
        }
    } else null
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(androidx.compose.foundation.layout.WindowInsets.safeDrawing)
                .imePadding()
                .pointerInput(onDismissRequest) {
                    detectTapGestures { onDismissRequest() }
                }
                .padding(horizontal = AppSpacingTokens.Medium, vertical = AppSpacingTokens.Large),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(Unit) { detectTapGestures { } },
                verticalArrangement = Arrangement.spacedBy(AppSpacingTokens.Small),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                HomeSleepReminderBanner(
                    config = config,
                    usePlainSurface = true,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                    borderWidthDp = 0f,
                    tonalElevationDp = 1f,
                    shadowElevationDp = 4f,
                    backdrop = null,
                    hazeState = null,
                    blurEnabled = false,
                    liquidGlassTuning = com.android.purebilibili.feature.home.components.LocalLiquidGlassRenderConfig.current.tuning,
                    onHeightChanged = {},
                    onClick = onDismissRequest,
                    onDismiss = onDismissRequest,
                    onSwitchToDarkMode = switchToDarkMode,
                )
                AppText(
                    text = stringResource(R.string.w8h_sleep_reminder_preview_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.85f),
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}
