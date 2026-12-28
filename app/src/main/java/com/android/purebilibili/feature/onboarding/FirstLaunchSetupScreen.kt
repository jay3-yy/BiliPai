package com.android.purebilibili.feature.onboarding

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import com.android.purebilibili.R
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.theme.AppUiStyle
import com.android.purebilibili.core.theme.LocalAppUiStyle
import com.android.purebilibili.core.theme.PureBiliBiliTheme
import com.android.purebilibili.core.theme.ThemeColors
import com.android.purebilibili.core.theme.formatMd3CustomColorHex
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.LocalAppThemeConfig
import com.android.purebilibili.core.ui.LocalSystemReduceMotion
import com.android.purebilibili.core.ui.LocalVisualWorkAllowed
import com.android.purebilibili.core.ui.ProvideAppThemeConfig
import com.android.purebilibili.core.ui.blur.BlurSurfaceType
import com.android.purebilibili.core.ui.blur.rememberRecoverableHazeState
import com.android.purebilibili.core.ui.blur.shouldAllowHomeChromeLiquidGlass
import com.android.purebilibili.core.ui.blur.shouldAllowRenderEffectBackedHazeEffect
import com.android.purebilibili.core.ui.blur.unifiedBlur
import com.android.purebilibili.core.ui.components.AppButton
import com.android.purebilibili.core.ui.components.AppHorizontalPager
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.motion.AppMotionTokens
import com.android.purebilibili.feature.settings.AppThemeMode
import com.android.purebilibili.feature.settings.miuixAmbientGradientBackground
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * 首次启动与重放引导：
 * - 支持左右滑动翻页（AppHorizontalPager）、系统返回键回退、点击指示器跳转与跳过；
 * - 实时预览外观风格、深浅模式与主题配色、液态玻璃折射（Android 13+）以及首页与底栏布局；
 * - 优先复用 BottomBarLiquidSegmentedControl、AppPreferenceGroup、AppSwitchPreference、FloatingBottomBar。
 */
@Composable
fun FirstLaunchSetupScreen(
    onFinished: () -> Unit,
    onFinishedAndLogin: (() -> Unit)? = null,
    isReplay: Boolean = false,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sdkInt = Build.VERSION.SDK_INT
    val steps = remember(sdkInt) { resolveFirstLaunchSetupSteps(sdkInt) }
    val currentUiStyle = LocalAppUiStyle.current
    val currentThemeConfig = LocalAppThemeConfig.current
    val systemInDarkTheme = isSystemInDarkTheme()
    val reduceMotion = LocalSystemReduceMotion.current

    var draft by remember {
        mutableStateOf(
            resolveInitialFirstLaunchSetupDraft(
                currentUiStyle = currentUiStyle,
                currentLiquidGlassEnabled = currentThemeConfig.liquidGlassEnabled,
                sdkInt = sdkInt,
            )
        )
    }
    var userEditedDraft by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }

    LaunchedEffect(context, sdkInt) {
        val initialThemeMode = SettingsManager.getThemeMode(context).first()
        val initialDynamicColor = SettingsManager.getDynamicColor(context).first()
        val initialColorIndex = SettingsManager.getThemeColorIndex(context).first()
        val initialDisplayMode = SettingsManager.getDisplayMode(context).first()
        val initialBottomBarFloating = SettingsManager.getBottomBarFloating(context).first()
        val initialBottomBarLabelMode = SettingsManager.getBottomBarLabelMode(context).first()
        if (!userEditedDraft) {
            draft = resolveInitialFirstLaunchSetupDraft(
                currentUiStyle = currentUiStyle,
                currentLiquidGlassEnabled = currentThemeConfig.liquidGlassEnabled,
                sdkInt = sdkInt,
                currentThemeMode = initialThemeMode,
                currentDynamicColor = initialDynamicColor,
                currentThemeColorIndex = initialColorIndex,
                currentDisplayMode = initialDisplayMode,
                currentBottomBarFloating = initialBottomBarFloating,
                currentBottomBarLabelMode = initialBottomBarLabelMode,
            )
        }
    }

    val pagerState = rememberPagerState(initialPage = 0, pageCount = { steps.size })
    val currentStep = steps[pagerState.currentPage.coerceIn(0, steps.lastIndex)]
    val resolvedDarkTheme = resolveFirstLaunchSetupDarkTheme(
        themeMode = draft.themeMode,
        systemInDarkTheme = systemInDarkTheme,
    )

    val previewLiquidGlass = shouldAllowHomeChromeLiquidGlass(sdkInt) &&
        draft.liquidGlassEnabled &&
        currentStep != FirstLaunchSetupStep.THEME_STYLE
    val previewConfig = remember(currentThemeConfig, previewLiquidGlass) {
        currentThemeConfig.copy(
            liquidGlassEnabled = previewLiquidGlass,
            playerGlassEnabled = previewLiquidGlass,
            popupGlassEnabled = previewLiquidGlass,
            nowPlayingGlassEnabled = previewLiquidGlass,
        )
    }

    fun updateDraft(transform: (FirstLaunchSetupDraft) -> FirstLaunchSetupDraft) {
        userEditedDraft = true
        draft = transform(draft)
    }

    fun animateToPage(targetPage: Int) {
        val clamped = targetPage.coerceIn(0, steps.lastIndex)
        scope.launch {
            if (reduceMotion) {
                pagerState.scrollToPage(clamped)
            } else {
                pagerState.animateScrollToPage(clamped)
            }
        }
    }

    fun persistAndFinish(openLogin: Boolean = false) {
        if (isSaving) return
        isSaving = true
        scope.launch {
            try {
                if (shouldPersistLiquidGlassChoice(sdkInt)) {
                    SettingsManager.setThemePresentation(
                        context = context,
                        uiStyle = draft.uiStyle,
                        liquidGlassEnabled = draft.liquidGlassEnabled,
                    )
                } else {
                    SettingsManager.setUiStyle(context, draft.uiStyle)
                }
                SettingsManager.setThemeMode(context, draft.themeMode)
                if (shouldOfferDynamicColorOption(sdkInt) && draft.dynamicColor) {
                    SettingsManager.setDynamicColor(context, true)
                } else {
                    SettingsManager.setThemeColorIndex(context, draft.themeColorIndex)
                }
                context.getSharedPreferences("app_prefs", android.content.Context.MODE_PRIVATE)
                    .edit()
                    .putInt("display_mode", draft.displayMode)
                    .apply()
                SettingsManager.setDisplayMode(context, draft.displayMode)
                SettingsManager.setBottomBarFloating(context, draft.bottomBarFloating)
                SettingsManager.setBottomBarLabelMode(context, draft.bottomBarLabelMode)
                if (!isReplay) {
                    FirstLaunchSetupStore.markCompleted(context)
                }
                if (openLogin && onFinishedAndLogin != null) {
                    onFinishedAndLogin()
                } else {
                    onFinished()
                }
            } finally {
                isSaving = false
            }
        }
    }

    fun skipOnboarding() {
        if (isSaving) return
        isSaving = true
        scope.launch {
            try {
                if (!isReplay) {
                    FirstLaunchSetupStore.markCompleted(context)
                }
                onFinished()
            } finally {
                isSaving = false
            }
        }
    }

    BackHandler(enabled = pagerState.currentPage > 0 || isReplay) {
        if (pagerState.currentPage > 0) {
            animateToPage(pagerState.currentPage - 1)
        } else if (isReplay) {
            onFinished()
        }
    }

    val previewCustomColorHex = remember(draft.themeColorIndex) {
        formatMd3CustomColorHex(ThemeColors.getOrElse(draft.themeColorIndex) { ThemeColors.first() })
    }

    PureBiliBiliTheme(
        uiStyle = draft.uiStyle,
        themeMode = draft.themeMode,
        darkTheme = resolvedDarkTheme,
        dynamicColor = draft.dynamicColor,
        themeColorIndex = draft.themeColorIndex,
        md3CustomColorHex = previewCustomColorHex,
        liquidGlassEnabled = previewLiquidGlass,
        themeTransitionEnabled = !reduceMotion,
        syncLauncherIcon = false,
    ) {
        ProvideAppThemeConfig(config = previewConfig) {
            FirstLaunchSetupContent(
                steps = steps,
                pagerState = pagerState,
                currentStep = currentStep,
                draft = draft,
                darkTheme = resolvedDarkTheme,
                sdkInt = sdkInt,
                reduceMotion = reduceMotion,
                isSaving = isSaving,
                isReplay = isReplay,
                onSelectUiStyle = { style -> updateDraft { it.copy(uiStyle = style) } },
                onSelectThemeMode = { mode -> updateDraft { it.copy(themeMode = mode) } },
                onToggleDynamicColor = { enabled -> updateDraft { it.copy(dynamicColor = enabled) } },
                onSelectThemeColorIndex = { idx -> updateDraft { it.copy(themeColorIndex = idx, dynamicColor = false) } },
                onSelectLiquidGlass = { enabled ->
                    updateDraft { applyFirstLaunchLiquidGlassSelection(it, enabled) }
                },
                onSelectDisplayMode = { mode -> updateDraft { it.copy(displayMode = mode) } },
                onToggleBottomBarFloating = { floating -> updateDraft { it.copy(bottomBarFloating = floating) } },
                onSelectBottomBarLabelMode = { mode -> updateDraft { it.copy(bottomBarLabelMode = mode) } },
                onPreviousStep = { animateToPage(pagerState.currentPage - 1) },
                onSelectStepIndex = ::animateToPage,
                onNextOrFinish = {
                    if (pagerState.currentPage < steps.lastIndex) {
                        animateToPage(pagerState.currentPage + 1)
                    } else {
                        persistAndFinish()
                    }
                },
                onFinishAndLogin = if (!isReplay && onFinishedAndLogin != null) {
                    { persistAndFinish(openLogin = true) }
                } else null,
                onSkip = if (!isReplay) ::skipOnboarding else null,
                onCloseReplay = if (isReplay) onFinished else null,
            )
        }
    }
}

@Composable
private fun FirstLaunchSetupContent(
    steps: List<FirstLaunchSetupStep>,
    pagerState: PagerState,
    currentStep: FirstLaunchSetupStep,
    draft: FirstLaunchSetupDraft,
    darkTheme: Boolean,
    sdkInt: Int,
    reduceMotion: Boolean,
    isSaving: Boolean,
    isReplay: Boolean,
    onSelectUiStyle: (AppUiStyle) -> Unit,
    onSelectThemeMode: (AppThemeMode) -> Unit,
    onToggleDynamicColor: (Boolean) -> Unit,
    onSelectThemeColorIndex: (Int) -> Unit,
    onSelectLiquidGlass: (Boolean) -> Unit,
    onSelectDisplayMode: (Int) -> Unit,
    onToggleBottomBarFloating: (Boolean) -> Unit,
    onSelectBottomBarLabelMode: (Int) -> Unit,
    onPreviousStep: () -> Unit,
    onSelectStepIndex: (Int) -> Unit,
    onNextOrFinish: () -> Unit,
    onFinishAndLogin: (() -> Unit)? = null,
    onSkip: (() -> Unit)?,
    onCloseReplay: (() -> Unit)?,
) {
    val haptic = LocalHapticFeedback.current
    val localHazeState = rememberRecoverableHazeState()
    val blurSupported = shouldAllowRenderEffectBackedHazeEffect(sdkInt)
    val useMiuixAmbient = resolveFirstLaunchBackgroundUsesMiuixAmbient(
        uiStyle = draft.uiStyle,
        currentStep = currentStep,
        liquidGlassEnabled = draft.liquidGlassEnabled,
    )
    val stepIndex = pagerState.currentPage.coerceIn(0, steps.lastIndex)
    val hasPrevious = stepIndex > 0
    val hasNext = stepIndex < steps.lastIndex
    val standardFloatSpec: FiniteAnimationSpec<Float> = if (reduceMotion) snap() else AppMotionTokens.standardSpec()
    val emphasizedFloatSpec: FiniteAnimationSpec<Float> = if (reduceMotion) snap() else AppMotionTokens.emphasizedSpec()
    val expressiveFloatSpec: FiniteAnimationSpec<Float> = if (reduceMotion) snap() else AppMotionTokens.expressiveSpec()

    val entranceState = remember(reduceMotion) {
        MutableTransitionState(reduceMotion).apply { targetState = true }
    }
    val entranceTransition = rememberTransition(entranceState, label = "setupEntrance")
    val entranceAlphaState = entranceTransition.animateFloat(
        transitionSpec = { emphasizedFloatSpec },
        label = "setupEntranceAlpha",
    ) { shown -> if (shown) 1f else 0f }
    val entranceOffsetPxState = entranceTransition.animateFloat(
        transitionSpec = {
            if (reduceMotion) snap()
            else if (draft.uiStyle == AppUiStyle.MIUIX) AppMotionTokens.folmeDefaultSpring()
            else AppMotionTokens.emphasizedSpec()
        },
        label = "setupEntranceOffset",
    ) { shown -> if (shown) 0f else 24f }

    val backdropRecordingAllowed = com.android.purebilibili.core.ui.blur.LocalChromeBackdropRecordingAllowed.current
    Box(modifier = Modifier.fillMaxSize()) {
        // 背景柔光层：位于 hazeSource 下保持静态柔光，避免每帧触发 Haze 模糊重算；流动感由选中态 Miuix 样机承担。
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (backdropRecordingAllowed) Modifier.hazeSource(state = localHazeState) else Modifier
                )
        ) {
            Crossfade(
                targetState = useMiuixAmbient,
                animationSpec = emphasizedFloatSpec,
                label = "onboardingAmbientBackground",
            ) { miuixMode ->
                if (miuixMode) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .then(
                                miuixAmbientGradientBackground(
                                    background = AppSurfaceTokens.background(),
                                    dark = darkTheme,
                                    motionAllowed = false,
                                )
                            )
                    )
                } else {
                    Md3AmbientBackground(
                        darkTheme = darkTheme,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 24.dp, vertical = 12.dp)
                .graphicsLayer {
                    alpha = entranceAlphaState.value
                    translationY = entranceOffsetPxState.value
                },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            SetupTopBar(
                stepIndex = stepIndex,
                totalSteps = steps.size,
                hasPrevious = hasPrevious,
                hasNext = hasNext,
                isSaving = isSaving,
                reduceMotion = reduceMotion,
                hazeState = localHazeState,
                blurSupported = blurSupported,
                standardFloatSpec = standardFloatSpec,
                expressiveFloatSpec = expressiveFloatSpec,
                onPreviousStep = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onPreviousStep()
                },
                onSkip = onSkip,
                onCloseReplay = onCloseReplay,
            )

            Spacer(modifier = Modifier.height(8.dp))

            SetupStepHeader(
                steps = steps,
                stepIndex = stepIndex,
                reduceMotion = reduceMotion,
                emphasizedFloatSpec = emphasizedFloatSpec,
                expressiveFloatSpec = expressiveFloatSpec,
            )

            // 中央可横向滑动的主舞台（连续深度动效 + 同步门控非活跃页装饰动画）
            AppHorizontalPager(
                state = pagerState,
                key = { page -> steps[page].name },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .widthIn(max = 520.dp),
            ) { page ->
                val pageVisualWorkActive = remember(pagerState, page) {
                    derivedStateOf {
                        pagerState.settledPage == page && !pagerState.isScrollInProgress
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val pageOffset = (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction
                            val visual = resolveFirstLaunchPageVisualState(
                                pageOffset = pageOffset,
                                reduceMotion = reduceMotion,
                            )
                            scaleX = visual.scale
                            scaleY = visual.scale
                            alpha = visual.alpha
                        },
                ) {
                    CompositionLocalProvider(
                        LocalVisualWorkAllowed provides (LocalVisualWorkAllowed.current && pageVisualWorkActive.value),
                    ) {
                        when (steps[page]) {
                            FirstLaunchSetupStep.THEME_STYLE -> MinimalThemePickerStage(
                                selectedStyle = draft.uiStyle,
                                onSelectStyle = { style ->
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelectUiStyle(style)
                                },
                                darkTheme = darkTheme,
                                reduceMotion = reduceMotion,
                            )

                            FirstLaunchSetupStep.APPEARANCE_COLOR -> AppearanceColorStage(
                                themeMode = draft.themeMode,
                                dynamicColor = draft.dynamicColor,
                                themeColorIndex = draft.themeColorIndex,
                                offerDynamicColor = shouldOfferDynamicColorOption(sdkInt),
                                reduceMotion = reduceMotion,
                                onSelectThemeMode = { mode ->
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelectThemeMode(mode)
                                },
                                onToggleDynamicColor = { enabled ->
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onToggleDynamicColor(enabled)
                                },
                                onSelectThemeColorIndex = { idx ->
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelectThemeColorIndex(idx)
                                },
                            )

                            FirstLaunchSetupStep.LIQUID_GLASS -> MinimalLiquidGlassStage(
                                liquidGlassEnabled = draft.liquidGlassEnabled,
                                onSelectLiquidGlass = { enabled ->
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelectLiquidGlass(enabled)
                                },
                                darkTheme = darkTheme,
                                reduceMotion = reduceMotion,
                            )

                            FirstLaunchSetupStep.HOME_LAYOUT -> HomeLayoutStage(
                                displayMode = draft.displayMode,
                                bottomBarFloating = draft.bottomBarFloating,
                                bottomBarLabelMode = draft.bottomBarLabelMode,
                                darkTheme = darkTheme,
                                reduceMotion = reduceMotion,
                                onSelectDisplayMode = { mode ->
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelectDisplayMode(mode)
                                },
                                onToggleBottomBarFloating = { floating ->
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onToggleBottomBarFloating(floating)
                                },
                                onSelectBottomBarLabelMode = { mode ->
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelectBottomBarLabelMode(mode)
                                },
                            )
                        }
                    }
                }
            }

            if (steps.size > 1) {
                SetupStepIndicatorRow(
                    stepCount = steps.size,
                    pagerState = pagerState,
                    reduceMotion = reduceMotion,
                    onSelectStepIndex = { index ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelectStepIndex(index)
                    },
                )
            }

            SetupBottomActions(
                hasNext = hasNext,
                isReplay = isReplay,
                isSaving = isSaving,
                reduceMotion = reduceMotion,
                standardFloatSpec = standardFloatSpec,
                expressiveFloatSpec = expressiveFloatSpec,
                onNextOrFinish = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onNextOrFinish()
                },
                onFinishAndLogin = onFinishAndLogin?.let { callback ->
                    {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        callback()
                    }
                },
            )
            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

@Composable
private fun SetupTopBar(
    stepIndex: Int,
    totalSteps: Int,
    hasPrevious: Boolean,
    hasNext: Boolean,
    isSaving: Boolean,
    reduceMotion: Boolean,
    hazeState: HazeState,
    blurSupported: Boolean,
    standardFloatSpec: FiniteAnimationSpec<Float>,
    expressiveFloatSpec: FiniteAnimationSpec<Float>,
    onPreviousStep: () -> Unit,
    onSkip: (() -> Unit)?,
    onCloseReplay: (() -> Unit)?,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 560.dp)
            .defaultMinSize(minHeight = 48.dp),
    ) {
        AnimatedVisibility(
            visible = hasPrevious,
            enter = if (reduceMotion) {
                EnterTransition.None
            } else {
                fadeIn(standardFloatSpec) + scaleIn(standardFloatSpec, initialScale = 0.88f)
            },
            exit = if (reduceMotion) {
                ExitTransition.None
            } else {
                fadeOut(expressiveFloatSpec) + scaleOut(expressiveFloatSpec, targetScale = 0.88f)
            },
            modifier = Modifier.align(Alignment.CenterStart),
        ) {
            MinimalCircleButton(
                hazeState = hazeState,
                blurSupported = blurSupported,
                onClick = onPreviousStep,
            ) {
                AppIcon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.w15_ob_prev_step),
                    tint = AppContentColors.primaryText(),
                    modifier = Modifier.size(19.dp),
                )
            }
        }

        if (totalSteps > 1) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .clip(CircleShape)
                    .background(AppSurfaceTokens.cardContainer().copy(alpha = 0.48f))
                    .padding(horizontal = 12.dp, vertical = 4.dp),
            ) {
                AppText(
                    text = "${stepIndex + 1} / $totalSteps",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
                    color = AppContentColors.secondaryText(),
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }

        if (onCloseReplay != null) {
            MinimalCircleButton(
                hazeState = hazeState,
                blurSupported = blurSupported,
                onClick = onCloseReplay,
                modifier = Modifier.align(Alignment.CenterEnd),
            ) {
                AppIcon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.w15_close),
                    tint = AppContentColors.primaryText(),
                    modifier = Modifier.size(18.dp),
                )
            }
        } else if (onSkip != null) {
            AnimatedVisibility(
                visible = hasNext,
                enter = if (reduceMotion) EnterTransition.None else fadeIn(standardFloatSpec),
                exit = if (reduceMotion) ExitTransition.None else fadeOut(expressiveFloatSpec),
                modifier = Modifier.align(Alignment.CenterEnd),
            ) {
                AppTextButton(
                    onClick = onSkip,
                    enabled = !isSaving,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    AppText(
                        text = stringResource(R.string.w15_skip),
                        style = MaterialTheme.typography.labelLarge,
                        color = AppContentColors.secondaryText(),
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}

@Composable
private fun SetupStepHeader(
    steps: List<FirstLaunchSetupStep>,
    stepIndex: Int,
    reduceMotion: Boolean,
    emphasizedFloatSpec: FiniteAnimationSpec<Float>,
    expressiveFloatSpec: FiniteAnimationSpec<Float>,
) {
    val slideSpec: FiniteAnimationSpec<IntOffset> =
        if (reduceMotion) snap() else AppMotionTokens.emphasizedSpec()
    AnimatedContent(
        targetState = stepIndex,
        transitionSpec = {
            if (reduceMotion) {
                EnterTransition.None togetherWith ExitTransition.None
            } else {
                val direction = if (targetState >= initialState) 1 else -1
                (fadeIn(emphasizedFloatSpec) + slideInHorizontally(slideSpec) { width -> direction * (width / 10) }) togetherWith
                    (fadeOut(expressiveFloatSpec) + slideOutHorizontally(slideSpec) { width -> -direction * (width / 12) })
            }
        },
        label = "setupTitle",
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 460.dp),
    ) { index ->
        val step = steps[index.coerceIn(0, steps.lastIndex)]
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            AppText(
                text = stringResource(
                    when (step) {
                        FirstLaunchSetupStep.THEME_STYLE -> R.string.w15_ob_step_style
                        FirstLaunchSetupStep.APPEARANCE_COLOR -> R.string.w15_ob_step_color
                        FirstLaunchSetupStep.LIQUID_GLASS -> R.string.w15_ob_step_glass
                        FirstLaunchSetupStep.HOME_LAYOUT -> R.string.w15_ob_step_home
                    }
                ),
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                color = AppContentColors.primaryText(),
                textAlign = TextAlign.Center,
            )
            AppText(
                text = stringResource(
                    when (step) {
                        FirstLaunchSetupStep.THEME_STYLE -> R.string.w15_ob_step_style_desc
                        FirstLaunchSetupStep.APPEARANCE_COLOR -> R.string.w15_ob_step_color_desc
                        FirstLaunchSetupStep.LIQUID_GLASS -> R.string.w15_ob_step_glass_desc
                        FirstLaunchSetupStep.HOME_LAYOUT -> R.string.w15_ob_step_home_desc
                    }
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = AppContentColors.secondaryText(),
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun SetupStepIndicatorRow(
    stepCount: Int,
    pagerState: PagerState,
    reduceMotion: Boolean,
    onSelectStepIndex: (Int) -> Unit,
) {
    val activeColor = AppContentColors.accent()
    val inactiveColor = AppContentColors.primaryText().copy(alpha = 0.22f)
    Row(
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(top = 4.dp, bottom = 10.dp),
    ) {
        repeat(stepCount) { index ->
            val fraction = resolveFirstLaunchStepIndicatorFraction(
                pageIndex = index,
                currentPage = pagerState.currentPage,
                currentPageOffsetFraction = pagerState.currentPageOffsetFraction,
                reduceMotion = reduceMotion,
            )
            val active = index == pagerState.currentPage
            val pillWidth = lerp(6.dp, 22.dp, fraction)
            val pillColor = lerp(inactiveColor, activeColor, fraction)
            Box(
                modifier = Modifier
                    .defaultMinSize(minWidth = 32.dp, minHeight = 32.dp)
                    .semantics { selected = active }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        role = Role.Tab,
                        onClick = {
                            if (!active) onSelectStepIndex(index)
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .height(6.dp)
                        .width(pillWidth)
                        .clip(CircleShape)
                        .drawBehind { drawRect(pillColor) },
                )
            }
        }
    }
}

@Composable
private fun SetupBottomActions(
    hasNext: Boolean,
    isReplay: Boolean,
    isSaving: Boolean,
    reduceMotion: Boolean,
    standardFloatSpec: FiniteAnimationSpec<Float>,
    expressiveFloatSpec: FiniteAnimationSpec<Float>,
    onNextOrFinish: () -> Unit,
    onFinishAndLogin: (() -> Unit)?,
) {
    val ctaLabel = stringResource(
        when {
            hasNext -> R.string.w15_continue
            isReplay -> R.string.w15_ob_apply_changes
            else -> R.string.w15_ob_get_started
        }
    )
    val sizeSpec: FiniteAnimationSpec<IntSize> =
        if (reduceMotion) snap() else AppMotionTokens.standardSpec()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 360.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AppButton(
            onClick = onNextOrFinish,
            enabled = !isSaving,
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 52.dp),
        ) {
            AnimatedContent(
                targetState = ctaLabel,
                transitionSpec = {
                    if (reduceMotion) {
                        EnterTransition.None togetherWith ExitTransition.None
                    } else {
                        fadeIn(standardFloatSpec) togetherWith fadeOut(expressiveFloatSpec)
                    }
                },
                label = "setupCtaLabel",
            ) { label ->
                AppText(
                    text = label,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }

        AnimatedVisibility(
            visible = !hasNext && !isReplay && onFinishAndLogin != null,
            enter = if (reduceMotion) {
                EnterTransition.None
            } else {
                fadeIn(standardFloatSpec) + expandVertically(sizeSpec, expandFrom = Alignment.Top)
            },
            exit = if (reduceMotion) {
                ExitTransition.None
            } else {
                fadeOut(expressiveFloatSpec) + shrinkVertically(sizeSpec, shrinkTowards = Alignment.Top)
            },
        ) {
            AppTextButton(
                onClick = { onFinishAndLogin?.invoke() },
                enabled = !isSaving,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
            ) {
                AppText(
                    text = stringResource(R.string.w15_ob_finish_and_login),
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText(),
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

@Composable
private fun MinimalCircleButton(
    hazeState: HazeState,
    blurSupported: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val bg = AppSurfaceTokens.cardContainer().copy(alpha = if (blurSupported) 0.36f else 0.78f)
    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .then(
                    if (blurSupported) {
                        Modifier.unifiedBlur(
                            hazeState = hazeState,
                            enabled = true,
                            shape = CircleShape,
                            surfaceType = BlurSurfaceType.GENERIC,
                        )
                    } else Modifier
                )
                .background(bg)
                .border(0.5.dp, Color.White.copy(alpha = 0.18f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            content()
        }
    }
}

@Composable
private fun Md3AmbientBackground(
    darkTheme: Boolean,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val background = scheme.background
    val primaryGlow = scheme.primaryContainer
    val tertiaryGlow = scheme.tertiaryContainer
    val secondaryGlow = scheme.secondaryContainer
    Box(
        modifier = modifier.drawWithCache {
            val wash = Brush.verticalGradient(
                0f to primaryGlow.copy(alpha = if (darkTheme) 0.36f else 0.48f),
                0.5f to secondaryGlow.copy(alpha = if (darkTheme) 0.18f else 0.28f),
                1f to background,
            )
            val cornerGlow = Brush.radialGradient(
                colors = listOf(
                    tertiaryGlow.copy(alpha = if (darkTheme) 0.42f else 0.56f),
                    Color.Transparent,
                ),
                center = Offset(size.width * 0.85f, size.height * 0.15f),
                radius = size.maxDimension * 0.70f,
            )
            onDrawBehind {
                drawRect(background)
                drawRect(wash)
                drawRect(cornerGlow)
            }
        }
    )
}
