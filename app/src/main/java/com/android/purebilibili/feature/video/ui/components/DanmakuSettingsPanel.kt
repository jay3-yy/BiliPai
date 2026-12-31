// File: feature/video/ui/components/DanmakuSettingsPanel.kt
package com.android.purebilibili.feature.video.ui.components

import com.android.purebilibili.core.ui.liquidglass.primitives.withGlassCorners
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R
import com.android.purebilibili.core.ui.LocalAppThemeConfig
import com.android.purebilibili.core.ui.liquidControlThemeColor
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppHorizontalDivider
import com.android.purebilibili.core.theme.resolveAccessibleContainerColors

import com.android.purebilibili.core.store.DanmakuPanelWidthMode
import com.android.purebilibili.core.store.DanmakuSettingsScope
import com.android.purebilibili.core.store.PortraitDanmakuDisplayAreaMode
import com.android.purebilibili.feature.video.danmaku.DanmakuBlockRuleSections
import com.android.purebilibili.feature.video.danmaku.DanmakuBlockRuleImportResult
import com.android.purebilibili.feature.video.danmaku.parseDanmakuBlockRuleImport
import com.android.purebilibili.feature.video.danmaku.mergeDanmakuBlockRuleSections
import com.android.purebilibili.feature.video.danmaku.normalizeDanmakuRegexManagerInput
import com.android.purebilibili.feature.video.danmaku.normalizeDanmakuUserHashManagerInput
import com.android.purebilibili.feature.video.danmaku.parseDanmakuBlockRules
import com.android.purebilibili.feature.video.danmaku.partitionDanmakuBlockRules
import com.android.purebilibili.feature.video.danmaku.DanmakuCloudRuleSyncPolicy
import com.android.purebilibili.data.repository.DanmakuRepository
import com.android.purebilibili.core.ui.components.AppButton
import com.android.purebilibili.core.ui.components.AppSegmentOption
import com.android.purebilibili.core.ui.components.AppThemeAdaptiveTabRow
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppOutlinedButton
import com.android.purebilibili.core.ui.components.AppOutlinedTextField
import com.android.purebilibili.core.ui.components.AppSlider
import com.android.purebilibili.core.ui.components.AppSliderDefaults
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppSwitch
import com.android.purebilibili.core.ui.components.AppTextButton
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import com.android.purebilibili.core.ui.components.appHorizontalScroll as horizontalScroll
import com.android.purebilibili.core.ui.components.appVerticalScroll as verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalConfiguration
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.core.store.SettingsManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.purebilibili.core.ui.AppPredictiveDialog as Dialog
import androidx.compose.ui.window.DialogProperties
import kotlin.math.roundToInt
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.AppStatusPillBus
import com.android.purebilibili.core.ui.AppDialogAction


enum class DanmakuSettingsPanelAnchor {
    Center,
    End,
    Bottom
}

data class DanmakuSettingsPanelSurfaceColors(
    val panelColor: Color,
    val itemColor: Color,
    val titleColor: Color,
    val supportingColor: Color,
    val dividerColor: Color,
    val badgeBackgroundColor: Color,
    val badgeBorderColor: Color,
    val badgeContentColor: Color,
    val sliderActiveTrackColor: Color,
    val sliderInactiveTrackColor: Color,
    val sliderActiveTickColor: Color,
    val sliderInactiveTickColor: Color,
    val sliderThumbColor: Color,
    val resetButtonColor: Color,
    val resetButtonBackgroundColor: Color,
    val fieldBorderColor: Color,
    val fieldBackgroundColor: Color
)

internal fun resolveDanmakuSettingsPanelSurfaceColors(
    colorScheme: ColorScheme
): DanmakuSettingsPanelSurfaceColors {
    val isDark = colorScheme.surface.luminance() < 0.5f
    val titleColor = colorScheme.onSurface
    val supportingColor = colorScheme.onSurfaceVariant.copy(
        alpha = if (isDark) 0.78f else 0.72f
    )
    val panelColor = colorScheme.surface
    val itemColor = if (isDark) {
        colorScheme.surfaceContainer
    } else {
        colorScheme.surfaceContainerLowest
    }
    val badgeColors = resolveAccessibleContainerColors(
        containerColor = colorScheme.primaryContainer.copy(alpha = if (isDark) 0.55f else 0.85f),
        contentColor = if (isDark) colorScheme.primary else colorScheme.onPrimaryContainer,
        backgroundColor = itemColor,
        fallbackContentColors = listOf(colorScheme.onSurface, colorScheme.onBackground),
    )

    // 深色：高对比容器；浅色：纯 surface + 低阴影，避免发灰糊成一团
    return DanmakuSettingsPanelSurfaceColors(
        panelColor = panelColor,
        itemColor = itemColor,
        titleColor = titleColor,
        supportingColor = supportingColor,
        dividerColor = colorScheme.outlineVariant.copy(alpha = if (isDark) 0.55f else 0.7f),
        badgeBackgroundColor = badgeColors.containerColor,
        badgeBorderColor = colorScheme.primary.copy(alpha = if (isDark) 0.45f else 0.28f),
        badgeContentColor = badgeColors.contentColor,
        sliderActiveTrackColor = colorScheme.primary,
        sliderInactiveTrackColor = colorScheme.surfaceVariant.copy(alpha = if (isDark) 0.85f else 1f),
        sliderActiveTickColor = colorScheme.primary.copy(alpha = 0.4f),
        sliderInactiveTickColor = colorScheme.onSurface.copy(alpha = if (isDark) 0.18f else 0.12f),
        sliderThumbColor = colorScheme.primary,
        resetButtonColor = colorScheme.onSurfaceVariant,
        resetButtonBackgroundColor = colorScheme.surfaceVariant.copy(alpha = if (isDark) 0.55f else 0.7f),
        fieldBorderColor = colorScheme.outline.copy(alpha = if (isDark) 0.45f else 0.35f),
        fieldBackgroundColor = if (isDark) {
            colorScheme.surfaceContainerHighest.copy(alpha = 0.45f)
        } else {
            colorScheme.surfaceContainerLow
        }
    )
}

internal fun resolveDanmakuBlockManagerSections(blockRulesRaw: String): DanmakuBlockRuleSections {
    return partitionDanmakuBlockRules(parseDanmakuBlockRules(blockRulesRaw))
}

internal fun persistDanmakuBlockManagerSections(sections: DanmakuBlockRuleSections): String {
    return mergeDanmakuBlockRuleSections(
        keywordRules = sections.keywordRules,
        regexRules = sections.regexRules,
        userHashRules = sections.userHashRules
    ).joinToString(separator = "\n")
}

internal fun resolveDanmakuBlockRuleCount(sections: DanmakuBlockRuleSections): Int {
    return sections.keywordRules.size + sections.regexRules.size + sections.userHashRules.size
}

internal fun resolveDanmakuBlockRuleBadgeText(count: Int): String {
    if (count <= 0) return "0"
    return if (count > 99) "99+" else count.toString()
}

internal fun resolveDanmakuBlockManagerTabLabel(label: String, count: Int): String {
    return if (count > 0) "$label $count" else label
}

enum class DanmakuSettingsPanelPresentation {
    CenteredDialog,
    BottomSheet
}

data class DanmakuSettingsPanelLayoutPolicy(
    val presentation: DanmakuSettingsPanelPresentation,
    val anchor: DanmakuSettingsPanelAnchor,
    val horizontalPaddingDp: Int,
    val bottomPaddingDp: Int,
    val minWidthDp: Int,
    val maxWidthDp: Int,
    val maxHeightDp: Int
)

fun resolveDanmakuSettingsPanelLayoutPolicy(
    isFullscreen: Boolean,
    screenWidthDp: Int,
    screenHeightDp: Int,
    fullscreenWidthMode: DanmakuPanelWidthMode = DanmakuPanelWidthMode.THIRD
): DanmakuSettingsPanelLayoutPolicy {
    val landscape = screenWidthDp > screenHeightDp
    val width = if (landscape) minOf(380, screenWidthDp / 2) else minOf(400, screenWidthDp)
    return DanmakuSettingsPanelLayoutPolicy(
        presentation = if (landscape) DanmakuSettingsPanelPresentation.CenteredDialog else DanmakuSettingsPanelPresentation.BottomSheet,
        anchor = if (landscape) DanmakuSettingsPanelAnchor.End else DanmakuSettingsPanelAnchor.Bottom,
        horizontalPaddingDp = 12,
        bottomPaddingDp = 12,
        minWidthDp = 0,
        maxWidthDp = width.coerceAtLeast(1),
        maxHeightDp = (if (landscape) screenHeightDp - 24 else (screenHeightDp * 0.7f).roundToInt()).coerceAtLeast(1),
    )
}

internal fun shouldDismissDanmakuSettingsPanelFromBackdropGesture(
    maxDragDistancePx: Float,
    touchSlopPx: Float
): Boolean {
    return maxDragDistancePx <= touchSlopPx
}

/**
 * Danmaku Settings Panel
 *
 * A modern, visually appealing panel for configuring danmaku settings:
 * - Opacity
 * - Font scale
 * - Speed
 * - Display area
 *
 * Requirement Reference: AC2.4 - Reusable DanmakuSettingsPanel
 */
enum class DanmakuSliderParameter {
    OPACITY, FONT_SCALE, FONT_WEIGHT, SPEED, DISPLAY_AREA, STROKE_WIDTH, LINE_HEIGHT,
    SCROLL_DURATION, STATIC_DURATION,
}

fun applyDanmakuSliderPreview(
    manager: com.android.purebilibili.feature.video.danmaku.DanmakuManager,
    parameter: DanmakuSliderParameter,
    value: Float,
) {
    when (parameter) {
        DanmakuSliderParameter.OPACITY -> manager.opacity = value
        DanmakuSliderParameter.FONT_SCALE -> manager.fontScale = value
        DanmakuSliderParameter.FONT_WEIGHT -> manager.fontWeight = value.roundToInt()
        DanmakuSliderParameter.SPEED -> manager.speedFactor = value
        DanmakuSliderParameter.DISPLAY_AREA -> manager.displayArea = value
        DanmakuSliderParameter.STROKE_WIDTH -> manager.strokeWidth = value
        DanmakuSliderParameter.LINE_HEIGHT -> manager.lineHeight = value
        DanmakuSliderParameter.SCROLL_DURATION -> manager.scrollDurationSeconds = value
        DanmakuSliderParameter.STATIC_DURATION -> manager.staticDurationSeconds = value
    }
}

@Composable
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
fun DanmakuSettingsPanel(
    isFullscreen: Boolean = true,
    settingsScope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT,
    opacity: Float,
    fontScale: Float,
    showAdvancedSection: Boolean = false,
    fontWeight: Int = 5,
    speed: Float,
    timeOffsetMs: Long = 0L,
    onTimeOffsetMsChange: (Long) -> Unit = {},
    onExportDanmaku: ((com.android.purebilibili.feature.video.danmaku.DanmakuExportFormat) -> Unit)? = null,
    displayArea: Float = 0.5f,
    strokeWidth: Float = 1.5f,
    textColor: Int = 0,
    lineHeight: Float = 1.6f,
    scrollDurationSeconds: Float = 7.0f,
    staticDurationSeconds: Float = 4.0f,
    scrollFixedVelocity: Boolean = false,
    staticDanmakuToScroll: Boolean = false,
    massiveMode: Boolean = false,
    mergeDuplicates: Boolean = true,
    duplicateMergeWindowMs: Int = 15_000,
    duplicateMergeCountThreshold: Int = 2,
    allowScroll: Boolean = true,
    allowTop: Boolean = true,
    allowBottom: Boolean = true,
    allowColorful: Boolean = true,
    allowSpecial: Boolean = true,
    weightFilterLevel: Int = 0,
    hideInteractiveCommands: Boolean = false,
    showBlockRuleEditor: Boolean = false,
    showSmartOcclusionSection: Boolean = false,
    blockRulesRaw: String = "",
    smartOcclusion: Boolean = true,
    fullscreenWidthMode: DanmakuPanelWidthMode = DanmakuPanelWidthMode.THIRD,
    portraitDisplayAreaMode: PortraitDanmakuDisplayAreaMode =
        PortraitDanmakuDisplayAreaMode.SCREEN_TOP,
    onSliderPreview: ((DanmakuSliderParameter, Float) -> Unit)? = null,
    onOpacityChange: (Float) -> Unit,
    onFontScaleChange: (Float) -> Unit,
    onFontWeightChange: (Int) -> Unit = {},
    onSpeedChange: (Float) -> Unit,
    onDisplayAreaChange: (Float) -> Unit = {},
    onStrokeWidthChange: (Float) -> Unit = {},
    onTextColorChange: (Int) -> Unit = {},
    onLineHeightChange: (Float) -> Unit = {},
    onScrollDurationSecondsChange: (Float) -> Unit = {},
    onStaticDurationSecondsChange: (Float) -> Unit = {},
    onScrollFixedVelocityChange: (Boolean) -> Unit = {},
    onStaticDanmakuToScrollChange: (Boolean) -> Unit = {},
    onMassiveModeChange: (Boolean) -> Unit = {},
    onMergeDuplicatesChange: (Boolean) -> Unit = {},
    onDuplicateMergeWindowMsChange: (Int) -> Unit = {},
    onDuplicateMergeCountThresholdChange: (Int) -> Unit = {},
    onAllowScrollChange: (Boolean) -> Unit = {},
    onAllowTopChange: (Boolean) -> Unit = {},
    onAllowBottomChange: (Boolean) -> Unit = {},
    onAllowColorfulChange: (Boolean) -> Unit = {},
    onAllowSpecialChange: (Boolean) -> Unit = {},
    onWeightFilterLevelChange: (Int) -> Unit = {},
    onHideInteractiveCommandsChange: (Boolean) -> Unit = {},
    onBlockRulesRawChange: (String) -> Unit = {},
    onSmartOcclusionChange: (Boolean) -> Unit = {},
    onFullscreenWidthModeChange: (DanmakuPanelWidthMode) -> Unit = {},
    onPortraitDisplayAreaModeChange: (PortraitDanmakuDisplayAreaMode) -> Unit = {},
    onShowDanmakuPool: (() -> Unit)? = null,
    inlineFontScale: Float = fontScale,
    fullscreenFontScale: Float = fontScale,
    onInlineFontScaleChange: ((Float) -> Unit)? = null,
    onFullscreenFontScaleChange: ((Float) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    PlayerNativeMenuTheme {
    var showExtraSettings by remember { mutableStateOf(false) }
    val settingsContext = LocalContext.current
    val settingsScopeCoroutine = rememberCoroutineScope()
    val hotDanmakuEnabled by remember(settingsContext) {
        SettingsManager.getDanmakuHotBarEnabled(settingsContext)
    }.collectAsStateWithLifecycle(initialValue = true)
    var showBlockManager by remember { mutableStateOf(false) }
    val blockManagerSections = remember(blockRulesRaw) {
        resolveDanmakuBlockManagerSections(blockRulesRaw)
    }
    val totalBlockRuleCount = remember(blockManagerSections) {
        resolveDanmakuBlockRuleCount(blockManagerSections)
    }
    val configuration = LocalConfiguration.current
    val colorScheme = MaterialTheme.colorScheme
    val panelColors = rememberDanmakuPanelColors(colorScheme)
    val isFullscreenStyle = false
    val showSectionBasic = true
    val showSectionAdvanced = true
    val showSectionBlocking = true
    val layoutPolicy = remember(
        isFullscreen,
        configuration.screenWidthDp,
        configuration.screenHeightDp,
        fullscreenWidthMode
    ) {
        resolveDanmakuSettingsPanelLayoutPolicy(
            isFullscreen = isFullscreen,
            screenWidthDp = configuration.screenWidthDp,
            screenHeightDp = configuration.screenHeightDp,
            fullscreenWidthMode = fullscreenWidthMode
        )
    }
    DanmakuSettingsPanelHost(
        isFullscreen = isFullscreen,
        layoutPolicy = layoutPolicy,
        onDismiss = onDismiss,
    ) { requestPanelDismiss ->
            DanmakuSettingsPanelFrame(
                layoutPolicy = layoutPolicy,
                containerColor = panelColors.panelColor,
            ) {
                // 仅实际启用同窗玻璃时使用扁平高级页；原生材质保留原有布局与参数。
                val glass = LocalPlayerGlassSettingsSurface.current
                val mainScroll = rememberScrollState()
                val extraScroll = rememberScrollState()
                DanmakuSettingsPanelBody(
                    onDismiss = requestPanelDismiss,
                    title = stringResource(if (showExtraSettings) R.string.vp_dm_title_advanced else R.string.vp_dm_title_basic),
                    scrollState = if (showExtraSettings) extraScroll else mainScroll,
                    onBack = if (glass && showExtraSettings) ({ showExtraSettings = false }) else null,
                ) {
                    if (!showExtraSettings) {
                        if (com.android.purebilibili.feature.video.ui.section.LocalUseTabletDanmakuStyle.current) {
                            AppText(
                                stringResource(R.string.vp_dm_tablet_shared_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = panelColors.supportingColor,
                            )
                        }
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            AppText(stringResource(R.string.vp_dm_block_rules), modifier = Modifier.weight(1f), style = com.android.purebilibili.core.ui.appSectionLabelTextStyle())
                            if (showBlockRuleEditor) AppTextButton(onClick = { showBlockManager = true }) { AppText(stringResource(R.string.vp_dm_block_manage_count, totalBlockRuleCount)) }
                        }
                        DanmakuCloudFilterSlider(weightFilterLevel, onWeightFilterLevelChange)
                        AppText(stringResource(R.string.vp_dm_filter_by_type))
                        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            com.android.purebilibili.core.ui.components.AppFilterChip(!allowScroll, { onAllowScrollChange(!allowScroll) }, label = { AppText(stringResource(R.string.vp_dm_type_scroll)) })
                            com.android.purebilibili.core.ui.components.AppFilterChip(!allowTop, { onAllowTopChange(!allowTop) }, label = { AppText(stringResource(R.string.vp_dm_type_top)) })
                            com.android.purebilibili.core.ui.components.AppFilterChip(!allowBottom, { onAllowBottomChange(!allowBottom) }, label = { AppText(stringResource(R.string.vp_dm_type_bottom)) })
                            com.android.purebilibili.core.ui.components.AppFilterChip(!allowColorful, { onAllowColorfulChange(!allowColorful) }, label = { AppText(stringResource(R.string.vp_dm_type_color)) })
                            com.android.purebilibili.core.ui.components.AppFilterChip(!allowSpecial, { onAllowSpecialChange(!allowSpecial) }, label = { AppText(stringResource(R.string.vp_dm_type_special)) })
                        }
                        AppText(stringResource(R.string.vp_dm_other))
                        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            com.android.purebilibili.core.ui.components.AppFilterChip(massiveMode, { onMassiveModeChange(!massiveMode) }, label = { AppText(stringResource(R.string.vp_dm_massive_mode)) })
                            com.android.purebilibili.core.ui.components.AppFilterChip(staticDanmakuToScroll, { onStaticDanmakuToScrollChange(!staticDanmakuToScroll) }, label = { AppText(stringResource(R.string.vp_dm_static_to_scroll)) })
                            com.android.purebilibili.core.ui.components.AppFilterChip(scrollFixedVelocity, { onScrollFixedVelocityChange(!scrollFixedVelocity) }, label = { AppText(stringResource(R.string.vp_dm_scroll_fixed_velocity)) })
                        }
                        DanmakuSliderItem(stringResource(R.string.vp_dm_display_area), displayArea, 0.1f..1f, displayValue = { "${(it * 100).roundToInt()}%" }, onValueChange = onDisplayAreaChange, colors = panelColors, resetValue = com.android.purebilibili.feature.video.danmaku.DANMAKU_DEFAULT_DISPLAY_AREA, steps = 8, onValuePreview = onSliderPreview?.let { preview -> { next -> preview(DanmakuSliderParameter.DISPLAY_AREA, next) } })
                        DanmakuSliderItem(stringResource(R.string.vp_dm_opacity), opacity, 0f..1f, displayValue = { "${(it * 100).roundToInt()}%" }, onValueChange = onOpacityChange, colors = panelColors, resetValue = com.android.purebilibili.feature.video.danmaku.DANMAKU_DEFAULT_OPACITY, onValuePreview = onSliderPreview?.let { preview -> { next -> preview(DanmakuSliderParameter.OPACITY, next) } })
                        DanmakuSliderItem(
                            stringResource(R.string.vp_dm_scroll_speed), speed, 0.5f..3f,
                            displayValue = { "${(it * 100).roundToInt()}%" },
                            onValueChange = onSpeedChange, colors = panelColors, resetValue = com.android.purebilibili.feature.video.danmaku.DANMAKU_DEFAULT_SPEED,
                            onValuePreview = onSliderPreview?.let { preview -> { next -> preview(DanmakuSliderParameter.SPEED, next) } },
                        )
                        DanmakuSliderItem(stringResource(R.string.vp_dm_font_weight), fontWeight.toFloat(), 1f..9f, displayValue = { "${it.roundToInt()}" }, onValueChange = { onFontWeightChange(it.roundToInt()) }, colors = panelColors, resetValue = com.android.purebilibili.feature.video.danmaku.DANMAKU_DEFAULT_FONT_WEIGHT.toFloat(), steps = 7, onValuePreview = onSliderPreview?.let { preview -> { next -> preview(DanmakuSliderParameter.FONT_WEIGHT, next) } })
                        DanmakuSliderItem(stringResource(R.string.vp_dm_stroke_width), strokeWidth, 0f..5f, displayValue = { "$it" }, onValueChange = onStrokeWidthChange, colors = panelColors, resetValue = com.android.purebilibili.feature.video.danmaku.DANMAKU_DEFAULT_STROKE_WIDTH, steps = 9, onValuePreview = onSliderPreview?.let { preview -> { next -> preview(DanmakuSliderParameter.STROKE_WIDTH, next) } })
                        DanmakuTextColorSelector(
                            selectedColor = textColor,
                            onColorSelected = onTextColorChange,
                            titleColor = panelColors.titleColor,
                            supportingColor = panelColors.supportingColor,
                        )
                        DanmakuDarkBgAdaptiveStrokeSwitch(
                            colors = panelColors,
                            fullscreenStyle = false,
                        )
                        DanmakuSliderItem(stringResource(R.string.vp_dm_font_size), inlineFontScale, 0.5f..2.5f, displayValue = { "${(it * 100).roundToInt()}%" }, onValueChange = onInlineFontScaleChange ?: onFontScaleChange, colors = panelColors, resetValue = com.android.purebilibili.feature.video.danmaku.DANMAKU_DEFAULT_FONT_SCALE,
                            onValuePreview = if (onInlineFontScaleChange == null) onSliderPreview?.let { preview -> { next -> preview(DanmakuSliderParameter.FONT_SCALE, next) } } else null)
                        onFullscreenFontScaleChange?.let { change ->
                            DanmakuSliderItem(stringResource(R.string.vp_dm_fullscreen_font_size), fullscreenFontScale, 0.5f..2.5f, displayValue = { "${(it * 100).roundToInt()}%" }, onValueChange = change, colors = panelColors, resetValue = com.android.purebilibili.feature.video.danmaku.DANMAKU_DEFAULT_FONT_SCALE)
                        }
                        DanmakuSliderItem(stringResource(R.string.vp_dm_scroll_duration), scrollDurationSeconds, 1f..50f, displayValue = { settingsContext.getString(R.string.vp_dm_duration_sec, it.toString()) }, onValueChange = onScrollDurationSecondsChange, colors = panelColors, resetValue = com.android.purebilibili.feature.video.danmaku.DANMAKU_DEFAULT_SCROLL_DURATION_SECONDS, steps = 48, onValuePreview = onSliderPreview?.let { preview -> { next -> preview(DanmakuSliderParameter.SCROLL_DURATION, next) } })
                        DanmakuSliderItem(stringResource(R.string.vp_dm_static_duration), staticDurationSeconds, 1f..50f, displayValue = { settingsContext.getString(R.string.vp_dm_duration_sec, it.toString()) }, onValueChange = onStaticDurationSecondsChange, colors = panelColors, resetValue = com.android.purebilibili.feature.video.danmaku.DANMAKU_DEFAULT_STATIC_DURATION_SECONDS, steps = 48, onValuePreview = onSliderPreview?.let { preview -> { next -> preview(DanmakuSliderParameter.STATIC_DURATION, next) } })
                        DanmakuSliderItem(stringResource(R.string.vp_dm_line_height), lineHeight, 1f..3f, displayValue = { "$it" }, onValueChange = onLineHeightChange, colors = panelColors, resetValue = com.android.purebilibili.feature.video.danmaku.DANMAKU_DEFAULT_LINE_HEIGHT, onValuePreview = onSliderPreview?.let { preview -> { next -> preview(DanmakuSliderParameter.LINE_HEIGHT, next) } })
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            AppText(stringResource(R.string.vp_dm_time_offset), style = MaterialTheme.typography.bodyMedium, color = panelColors.titleColor)
                            AppText(
                                com.android.purebilibili.feature.video.danmaku.formatDanmakuTimeOffsetLabel(timeOffsetMs),
                                style = com.android.purebilibili.core.ui.appCompactChipBaseTextStyle(),
                                color = if (timeOffsetMs != 0L) MaterialTheme.colorScheme.primary else panelColors.supportingColor,
                            )
                        }
                        FlowRow(
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            listOf(-5000L to "-5s", -1000L to "-1s", -500L to "-0.5s", 500L to "+0.5s", 1000L to "+1s", 5000L to "+5s").forEach { (delta, label) ->
                                com.android.purebilibili.core.ui.components.AppFilterChip(
                                    selected = false,
                                    onClick = { onTimeOffsetMsChange(timeOffsetMs + delta) },
                                    label = { AppText(label) },
                                )
                            }
                            if (timeOffsetMs != 0L) {
                                com.android.purebilibili.core.ui.components.AppFilterChip(
                                    selected = true,
                                    onClick = { onTimeOffsetMsChange(0L) },
                                    label = { AppText(stringResource(R.string.vp_dm_reset_zero)) },
                                )
                            }
                        }
                        if (onExportDanmaku != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                AppText(stringResource(R.string.vp_dm_export), modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = panelColors.titleColor)
                                com.android.purebilibili.core.ui.components.AppFilterChip(
                                    selected = false,
                                    onClick = { onExportDanmaku(com.android.purebilibili.feature.video.danmaku.DanmakuExportFormat.XML) },
                                    label = { AppText("XML") },
                                )
                                com.android.purebilibili.core.ui.components.AppFilterChip(
                                    selected = false,
                                    onClick = { onExportDanmaku(com.android.purebilibili.feature.video.danmaku.DanmakuExportFormat.ASS) },
                                    label = { AppText("ASS") },
                                )
                            }
                        }
                        DanmakuSettingsAction(stringResource(R.string.vp_dm_advanced_btn), onClick = { showExtraSettings = true })
                    } else if (glass) {
                        if (onShowDanmakuPool != null) {
                            DanmakuSettingsAction(stringResource(R.string.vp_dm_view_list), onClick = {
                                onDismiss()
                                onShowDanmakuPool()
                            })
                        }
                        DanmakuSettingsSectionTitle(stringResource(R.string.vp_dm_merge_duplicates))
                        DanmakuSettingsToggle(stringResource(R.string.vp_dm_merge_duplicates), mergeDuplicates, onMergeDuplicatesChange)
                        AppText(stringResource(R.string.vp_dm_merge_duplicates_desc), style = MaterialTheme.typography.bodySmall, color = panelColors.supportingColor)
                        if (mergeDuplicates) {
                            DanmakuSliderItem(stringResource(R.string.vp_dm_merge_window), duplicateMergeWindowMs.toFloat(), 1000f..15000f,
                                steps = 139, displayValue = { "${it.roundToInt()}ms" },
                                onValueChange = { onDuplicateMergeWindowMsChange(it.roundToInt()) }, colors = panelColors, resetValue = 15000f)
                            DanmakuSliderItem(stringResource(R.string.vp_dm_merge_threshold), duplicateMergeCountThreshold.toFloat(), 2f..10f,
                                steps = 7, displayValue = { settingsContext.getString(R.string.vp_dm_count_items, it.roundToInt()) },
                                onValueChange = { onDuplicateMergeCountThresholdChange(it.roundToInt()) }, colors = panelColors, resetValue = 2f)
                        }
                        val duplicateSuppressThreshold by remember(settingsContext) {
                            SettingsManager.getDanmakuDuplicateSuppressThreshold(settingsContext)
                        }.collectAsStateWithLifecycle(initialValue = 0)
                        DanmakuSliderItem(
                            stringResource(R.string.vp_dm_block_excess_repeat),
                            duplicateSuppressThreshold.toFloat(),
                            0f..20f,
                            steps = 19,
                            displayValue = { v ->
                                val n = v.roundToInt()
                                if (n < 2) settingsContext.getString(R.string.vp_dm_off) else settingsContext.getString(R.string.vp_dm_block_excess_threshold, n)
                            },
                            onValueChange = { v ->
                                val target = v.roundToInt().let { if (it == 1) 2 else it }
                                settingsScopeCoroutine.launch {
                                    SettingsManager.setDanmakuDuplicateSuppressThreshold(settingsContext, target)
                                }
                            },
                            colors = panelColors,
                            resetValue = 0f,
                        )
                        if (showAdvancedSection || showSmartOcclusionSection) {
                            DanmakuSettingsSectionTitle(stringResource(R.string.vp_dm_section_display_avoid))
                            if (showAdvancedSection) {
                                DanmakuSettingsToggle(stringResource(R.string.vp_dm_hot_bar_toggle), hotDanmakuEnabled, { enabled ->
                                    settingsScopeCoroutine.launch { SettingsManager.setDanmakuHotBarEnabled(settingsContext, enabled) }
                                })
                            }
                            if (showSmartOcclusionSection) {
                                DanmakuSettingsToggle(stringResource(R.string.vp_dm_smart_occlusion), smartOcclusion, onSmartOcclusionChange)
                            }
                        }
                        if (configuration.orientation == android.content.res.Configuration.ORIENTATION_PORTRAIT) {
                            DanmakuSettingsSectionTitle(stringResource(R.string.vp_dm_portrait_area_title))
                            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                PortraitDanmakuDisplayAreaMode.entries.forEach { mode ->
                                    com.android.purebilibili.core.ui.components.AppFilterChip(
                                        selected = portraitDisplayAreaMode == mode,
                                        onClick = { onPortraitDisplayAreaModeChange(mode) },
                                        label = { AppText(mode.label) },
                                    )
                                }
                            }
                            AppText(
                                text = portraitDisplayAreaMode.description,
                                color = panelColors.supportingColor,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        DanmakuSettingsSectionTitle(stringResource(R.string.vp_dm_section_interaction_block))
                        DanmakuSettingsToggle(stringResource(R.string.vp_dm_interactive_prompts), !hideInteractiveCommands, { onHideInteractiveCommandsChange(!it) })
                        if (showBlockRuleEditor) {
                            DanmakuSettingsAction(stringResource(R.string.vp_dm_block_manage_count, totalBlockRuleCount), onClick = { showBlockManager = true })
                        }
                    } else {
                        DanmakuSettingsAction(stringResource(R.string.vp_dm_back_basic), onClick = { showExtraSettings = false })

                    if (showSectionBasic && onShowDanmakuPool != null) {
                        AppSurface(
                            modifier = Modifier
                                .landscapeControlCenterGroup(index = 2)
                                .fillMaxWidth()
                                .clickable {
                                    onDismiss()
                                    onShowDanmakuPool()
                                },
                            color = panelColors.itemColor,
                            shape = AppShapes.container(ContainerLevel.Card)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    AppIcon(
                                        imageVector = Icons.Outlined.FormatListBulleted,
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp),
                                        tint = AppContentColors.accent()
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                     AppText(
                                        text = stringResource(R.string.vp_dm_view_list),
                                        color = panelColors.titleColor,
                                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium)
                                    )
                                }
                                AppText(
                                    text = stringResource(R.string.vp_dm_view_list_sub),
                                    color = panelColors.supportingColor,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                    }

                    // Settings Card（基础分区：字体/透明度/速度）
                    if (showSectionBasic) {
                        AppSurface(
                            modifier = Modifier.fillMaxWidth().landscapeControlCenterGroup(index = 4),
                            color = panelColors.itemColor,
                            shape = AppShapes.container(ContainerLevel.Card)
                        ) {
                            Column(
                                modifier = Modifier.padding(
                                    if (isFullscreenStyle) 12.dp else 16.dp
                                ),
                            verticalArrangement = Arrangement.spacedBy(
                                if (isFullscreenStyle) 14.dp else 20.dp
                            )
                        ) {
                            DanmakuSliderItem(
                                label = stringResource(if (isFullscreenStyle) R.string.vp_dm_font_size_short else R.string.vp_dm_font_size),
                                value = fontScale,
                                valueRange = 0.3f..2f,
                                displayValue = { "${(it * 100).toInt()}%" },
                                onValueChange = onFontScaleChange,
                                    onValuePreview = { next ->
                                        onSliderPreview?.invoke(DanmakuSliderParameter.FONT_SCALE, next) ?: onFontScaleChange(next)
                                    },
                                colors = panelColors,
                                fullscreenStyle = isFullscreenStyle,
                                resetValue = 1f,
                                tickCount = if (isFullscreenStyle) 10 else 20,
                                valueText = { String.format("%.0f%%", it * 100f) }
                            )
                            if (isFullscreenStyle && showAdvancedSection) {
                                DanmakuSliderItem(
                                    label = stringResource(R.string.vp_dm_scroll_duration),
                                    value = scrollDurationSeconds,
                                    valueRange = 2f..15f,
                                    displayValue = { "${it.roundToInt()}s" },
                                    onValueChange = onScrollDurationSecondsChange,
                                    onValuePreview = { next ->
                                        onSliderPreview?.invoke(DanmakuSliderParameter.SCROLL_DURATION, next) ?: onScrollDurationSecondsChange(next)
                                    },
                                    colors = panelColors,
                                    fullscreenStyle = true,
                                    resetValue = com.android.purebilibili.feature.video.danmaku.DANMAKU_DEFAULT_SCROLL_DURATION_SECONDS,
                                    tickCount = 20,
                                    valueText = { settingsContext.getString(R.string.vp_dm_duration_sec_fmt, it) }
                                )
                                DanmakuSliderItem(
                                    label = stringResource(R.string.vp_dm_static_duration),
                                    value = staticDurationSeconds,
                                    valueRange = 2f..15f,
                                    displayValue = { "${it.roundToInt()}s" },
                                    onValueChange = onStaticDurationSecondsChange,
                                    onValuePreview = { next ->
                                        onSliderPreview?.invoke(DanmakuSliderParameter.STATIC_DURATION, next) ?: onStaticDurationSecondsChange(next)
                                    },
                                    colors = panelColors,
                                    fullscreenStyle = true,
                                    resetValue = com.android.purebilibili.feature.video.danmaku.DANMAKU_DEFAULT_STATIC_DURATION_SECONDS,
                                    tickCount = 20,
                                    valueText = { settingsContext.getString(R.string.vp_dm_duration_sec_fmt, it) }
                                )
                                DanmakuSliderItem(
                                    label = stringResource(R.string.vp_dm_line_height),
                                    value = lineHeight,
                                    valueRange = 0.8f..2.2f,
                                    displayValue = { String.format("%.1f", it) },
                                    onValueChange = onLineHeightChange,
                                    onValuePreview = { next ->
                                        onSliderPreview?.invoke(DanmakuSliderParameter.LINE_HEIGHT, next) ?: onLineHeightChange(next)
                                    },
                                    colors = panelColors,
                                    fullscreenStyle = true,
                                    resetValue = com.android.purebilibili.feature.video.danmaku.DANMAKU_DEFAULT_LINE_HEIGHT,
                                    tickCount = 14
                                )
                            }
                            DanmakuSliderItem(
                                label = stringResource(R.string.vp_dm_alpha_label),
                                value = opacity,
                                valueRange = 0.3f..1f,
                                displayValue = { "${(it * 100).toInt()}%" },
                                onValueChange = onOpacityChange,
                                    onValuePreview = { next ->
                                        onSliderPreview?.invoke(DanmakuSliderParameter.OPACITY, next) ?: onOpacityChange(next)
                                    },
                                colors = panelColors,
                                fullscreenStyle = isFullscreenStyle,
                                resetValue = com.android.purebilibili.feature.video.danmaku.DANMAKU_DEFAULT_OPACITY,
                                tickCount = 16
                            )
                            DanmakuSliderItem(
                                label = stringResource(R.string.vp_dm_speed_label),
                                value = speed,
                                valueRange = 0.5f..3f,
                                displayValue = { v ->
                                    when {
                                        v <= 0.7f -> settingsContext.getString(R.string.vp_dm_speed_slow)
                                        v >= 1.5f -> settingsContext.getString(R.string.vp_dm_speed_fast)
                                        else -> settingsContext.getString(R.string.vp_dm_speed_medium)
                                    }
                                },
                                onValueChange = onSpeedChange,
                                    onValuePreview = { next ->
                                        onSliderPreview?.invoke(DanmakuSliderParameter.SPEED, next) ?: onSpeedChange(next)
                                    },
                                colors = panelColors,
                                fullscreenStyle = isFullscreenStyle,
                                resetValue = 1f,
                                tickCount = 18
                            )
                        }
                    }
                    } // showSectionBasic

                    if (showSectionAdvanced && showAdvancedSection) {
                        Spacer(modifier = Modifier.height(16.dp))

                        AppSurface(
                            modifier = Modifier.fillMaxWidth().landscapeControlCenterGroup(index = 5),
                            color = panelColors.itemColor,
                            shape = AppShapes.container(ContainerLevel.Card)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(20.dp)
                            ) {
                                AppText(
                                    text = stringResource(R.string.vp_dm_adv_render),
                                    color = panelColors.titleColor,
                                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium)
                                )
                                AppText(
                                    text = stringResource(R.string.vp_dm_adv_render_sub),
                                    color = panelColors.supportingColor,
                                    style = MaterialTheme.typography.bodySmall
                                )
                                DanmakuSliderItem(
                                    label = stringResource(R.string.vp_dm_font_weight),
                                    value = fontWeight.toFloat(),
                                    valueRange = 1f..9f,
                                    steps = 7,
                                    displayValue = { "${it.roundToInt()}" },
                                    onValueChange = { onFontWeightChange(it.roundToInt()) },
                                    onValuePreview = { next ->
                                        onSliderPreview?.invoke(DanmakuSliderParameter.FONT_WEIGHT, next)
                                            ?: onFontWeightChange(next.roundToInt())
                                    },
                                    colors = panelColors,
                                    fullscreenStyle = isFullscreenStyle,
                                    resetValue = com.android.purebilibili.feature.video.danmaku.DANMAKU_DEFAULT_FONT_WEIGHT.toFloat(),
                                    tickCount = 9
                                )
                                DanmakuSliderItem(
                                    label = stringResource(R.string.vp_dm_stroke_width),
                                    value = strokeWidth,
                                    valueRange = 0f..4f,
                                    displayValue = { String.format("%.1f dp", it) },
                                    onValueChange = onStrokeWidthChange,
                                    onValuePreview = { next ->
                                        onSliderPreview?.invoke(DanmakuSliderParameter.STROKE_WIDTH, next) ?: onStrokeWidthChange(next)
                                    },
                                    colors = panelColors,
                                    fullscreenStyle = isFullscreenStyle,
                                    resetValue = com.android.purebilibili.feature.video.danmaku.DANMAKU_DEFAULT_STROKE_WIDTH,
                                    tickCount = 12
                                )
                                DanmakuTextColorSelector(
                                    selectedColor = textColor,
                                    onColorSelected = onTextColorChange,
                                    titleColor = panelColors.titleColor,
                                    supportingColor = panelColors.supportingColor,
                                )
                                DanmakuDarkBgAdaptiveStrokeSwitch(
                                    colors = panelColors,
                                    fullscreenStyle = isFullscreenStyle,
                                )
                                if (!isFullscreenStyle) {
                                    DanmakuSliderItem(
                                        label = stringResource(R.string.vp_dm_line_height),
                                        value = lineHeight,
                                        valueRange = 0.8f..2.2f,
                                        displayValue = { String.format("%.1f", it) },
                                        onValueChange = onLineHeightChange,
                                    onValuePreview = { next ->
                                        onSliderPreview?.invoke(DanmakuSliderParameter.LINE_HEIGHT, next) ?: onLineHeightChange(next)
                                    },
                                        colors = panelColors,
                                        fullscreenStyle = false,
                                        resetValue = com.android.purebilibili.feature.video.danmaku.DANMAKU_DEFAULT_LINE_HEIGHT,
                                        tickCount = 14
                                    )
                                    DanmakuSliderItem(
                                        label = stringResource(R.string.vp_dm_scroll_duration),
                                        value = scrollDurationSeconds,
                                        valueRange = 2f..15f,
                                        displayValue = { "${it.roundToInt()}s" },
                                        onValueChange = onScrollDurationSecondsChange,
                                    onValuePreview = { next ->
                                        onSliderPreview?.invoke(DanmakuSliderParameter.SCROLL_DURATION, next) ?: onScrollDurationSecondsChange(next)
                                    },
                                        colors = panelColors,
                                        fullscreenStyle = false,
                                        resetValue = com.android.purebilibili.feature.video.danmaku.DANMAKU_DEFAULT_SCROLL_DURATION_SECONDS,
                                        tickCount = 20,
                                        valueText = { settingsContext.getString(R.string.vp_dm_duration_sec_fmt, it) }
                                    )
                                    DanmakuSliderItem(
                                        label = stringResource(R.string.vp_dm_static_duration),
                                        value = staticDurationSeconds,
                                        valueRange = 2f..15f,
                                        displayValue = { "${it.roundToInt()}s" },
                                        onValueChange = onStaticDurationSecondsChange,
                                    onValuePreview = { next ->
                                        onSliderPreview?.invoke(DanmakuSliderParameter.STATIC_DURATION, next) ?: onStaticDurationSecondsChange(next)
                                    },
                                        colors = panelColors,
                                        fullscreenStyle = false,
                                        resetValue = com.android.purebilibili.feature.video.danmaku.DANMAKU_DEFAULT_STATIC_DURATION_SECONDS,
                                        tickCount = 20,
                                        valueText = { settingsContext.getString(R.string.vp_dm_duration_sec_fmt, it) }
                                    )
                                }
                                DanmakuFilterSwitchRow(
                                    label = stringResource(R.string.vp_dm_fixed_scroll_speed),
                                    checked = scrollFixedVelocity,
                                    onCheckedChange = onScrollFixedVelocityChange,
                                    colors = panelColors,
                                    fullscreenStyle = isFullscreenStyle
                                )
                                DanmakuFilterSwitchRow(
                                    label = stringResource(R.string.vp_dm_static_to_scroll),
                                    checked = staticDanmakuToScroll,
                                    onCheckedChange = onStaticDanmakuToScrollChange,
                                    colors = panelColors,
                                    fullscreenStyle = isFullscreenStyle
                                )
                                DanmakuFilterSwitchRow(
                                    label = stringResource(R.string.vp_dm_hot_bar_toggle),
                                    checked = hotDanmakuEnabled,
                                    onCheckedChange = { enabled ->
                                        settingsScopeCoroutine.launch {
                                            SettingsManager.setDanmakuHotBarEnabled(settingsContext, enabled)
                                        }
                                    },
                                    colors = panelColors,
                                    fullscreenStyle = isFullscreenStyle,
                                )
                                AppText(
                                    text = stringResource(R.string.vp_dm_hot_bar_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = panelColors.supportingColor,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                )
                                DanmakuFilterSwitchRow(
                                    label = stringResource(R.string.vp_dm_massive_toggle),
                                    checked = massiveMode,
                                    onCheckedChange = onMassiveModeChange,
                                    showDivider = false,
                                    colors = panelColors,
                                    fullscreenStyle = isFullscreenStyle
                                )
                            }
                        }
                    }

                    if (showSectionBasic) {
                        Spacer(modifier = Modifier.height(16.dp))

                        DanmakuAreaSelector(
                            currentArea = displayArea,
                            onAreaChange = onDisplayAreaChange,
                            colors = panelColors,
                            fullscreenStyle = isFullscreenStyle
                        )

                        if (androidx.compose.ui.platform.LocalConfiguration.current.orientation ==
                            android.content.res.Configuration.ORIENTATION_PORTRAIT) {
                            Spacer(modifier = Modifier.height(12.dp))
                            PortraitDanmakuDisplayAreaModeSelector(
                                currentMode = portraitDisplayAreaMode,
                                onModeChange = onPortraitDisplayAreaModeChange,
                                colors = panelColors
                            )
                        }
                    }

                    if (showSectionAdvanced) {
                        Spacer(modifier = Modifier.height(16.dp))

                        AppSurface(
                            modifier = Modifier.fillMaxWidth().landscapeControlCenterGroup(index = 6),
                            color = panelColors.itemColor,
                            shape = AppShapes.container(ContainerLevel.Card),
                            onClick = { onMergeDuplicatesChange(!mergeDuplicates) }
                        ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                AppText(
                                    text = stringResource(R.string.vp_dm_merge_duplicates),
                                    color = panelColors.titleColor,
                                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium)
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                AppText(
                                    text = stringResource(R.string.vp_dm_merge_duplicates_desc),
                                    color = panelColors.supportingColor,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }

                            AppSwitch(
                                checked = mergeDuplicates,
                                onCheckedChange = onMergeDuplicatesChange,
                            )
                        }
                    }

                    if (mergeDuplicates) {
                        Spacer(modifier = Modifier.height(12.dp))
                        AppSurface(
                            modifier = Modifier.fillMaxWidth().landscapeControlCenterGroup(index = 7),
                            color = panelColors.itemColor,
                            shape = AppShapes.container(ContainerLevel.Card)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                DanmakuSliderItem(
                                    label = stringResource(R.string.vp_dm_merge_window),
                                    value = duplicateMergeWindowMs.toFloat(),
                                    valueRange = 1000f..15000f,
                                    steps = 139,
                                    displayValue = { "${it.roundToInt()}ms" },
                                    onValueChange = { onDuplicateMergeWindowMsChange(it.roundToInt()) },
                                    colors = panelColors,
                                    fullscreenStyle = isFullscreenStyle,
                                    resetValue = 15000f,
                                    tickCount = 6
                                )

                                Spacer(modifier = Modifier.height(14.dp))

                                DanmakuSliderItem(
                                    label = stringResource(R.string.vp_dm_merge_threshold),
                                    value = duplicateMergeCountThreshold.toFloat(),
                                    valueRange = 2f..10f,
                                    steps = 7,
                                    displayValue = { settingsContext.getString(R.string.vp_dm_count_items, it.roundToInt()) },
                                    onValueChange = {
                                        onDuplicateMergeCountThresholdChange(it.roundToInt())
                                    },
                                    colors = panelColors,
                                    fullscreenStyle = isFullscreenStyle,
                                    resetValue = 2f,
                                    tickCount = 5
                                )

                                Spacer(modifier = Modifier.height(14.dp))

                                val landscapeDuplicateSuppressThreshold by remember(settingsContext) {
                                    SettingsManager.getDanmakuDuplicateSuppressThreshold(settingsContext)
                                }.collectAsStateWithLifecycle(initialValue = 0)
                                DanmakuSliderItem(
                                    label = stringResource(R.string.vp_dm_block_excess_repeat),
                                    value = landscapeDuplicateSuppressThreshold.toFloat(),
                                    valueRange = 0f..20f,
                                    steps = 19,
                                    displayValue = { v ->
                                        val n = v.roundToInt()
                                        if (n < 2) settingsContext.getString(R.string.vp_dm_off) else settingsContext.getString(R.string.vp_dm_block_excess_threshold, n)
                                    },
                                    onValueChange = { v ->
                                        val target = v.roundToInt().let { if (it == 1) 2 else it }
                                        settingsScopeCoroutine.launch {
                                            SettingsManager.setDanmakuDuplicateSuppressThreshold(settingsContext, target)
                                        }
                                    },
                                    colors = panelColors,
                                    fullscreenStyle = isFullscreenStyle,
                                    resetValue = 0f,
                                    tickCount = 5
                                )
                            }
                        }
                    }
                    } // showSectionAdvanced

                    if (showSectionAdvanced && showSmartOcclusionSection) {
                        Spacer(modifier = Modifier.height(16.dp))

                        AppSurface(
                            modifier = Modifier.fillMaxWidth().landscapeControlCenterGroup(index = 8),
                            color = panelColors.itemColor,
                            shape = AppShapes.container(ContainerLevel.Card),
                            onClick = { onSmartOcclusionChange(!smartOcclusion) }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f).padding(end = 16.dp)) {
                                    AppText(
                                        text = stringResource(R.string.vp_dm_smart_occlusion),
                                        color = panelColors.titleColor,
                                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium)
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    AppText(
                                        text = stringResource(R.string.vp_dm_smart_occlusion_desc),
                                        color = panelColors.supportingColor,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }

                                AppSwitch(
                                    checked = smartOcclusion,
                                    onCheckedChange = onSmartOcclusionChange,
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))
                    }

                    if (showSectionBlocking) {
                        Spacer(modifier = Modifier.height(16.dp))

                        AppSurface(
                            modifier = Modifier.fillMaxWidth().landscapeControlCenterGroup(index = 9),
                            color = panelColors.itemColor,
                            shape = AppShapes.container(ContainerLevel.Card)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                AppText(
                                    text = stringResource(R.string.vp_dm_block_types),
                                    color = panelColors.titleColor,
                                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium)
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                AppText(
                                    text = stringResource(R.string.vp_dm_block_types_sub),
                                    color = panelColors.supportingColor,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            Spacer(modifier = Modifier.height(12.dp))

                            DanmakuFilterSwitchRow(
                                label = stringResource(R.string.vp_dm_block_type_scroll),
                                checked = allowScroll,
                                onCheckedChange = onAllowScrollChange,
                                colors = panelColors,
                                fullscreenStyle = isFullscreenStyle
                            )
                            DanmakuFilterSwitchRow(
                                label = stringResource(R.string.vp_dm_block_type_top),
                                checked = allowTop,
                                onCheckedChange = onAllowTopChange,
                                colors = panelColors,
                                fullscreenStyle = isFullscreenStyle
                            )
                            DanmakuFilterSwitchRow(
                                label = stringResource(R.string.vp_dm_block_type_bottom),
                                checked = allowBottom,
                                onCheckedChange = onAllowBottomChange,
                                colors = panelColors,
                                fullscreenStyle = isFullscreenStyle
                            )
                            DanmakuFilterSwitchRow(
                                label = stringResource(R.string.vp_dm_block_type_color),
                                checked = allowColorful,
                                onCheckedChange = onAllowColorfulChange,
                                colors = panelColors,
                                fullscreenStyle = isFullscreenStyle
                            )
                            DanmakuFilterSwitchRow(
                                label = stringResource(R.string.vp_dm_block_type_special),
                                checked = allowSpecial,
                                onCheckedChange = onAllowSpecialChange,
                                colors = panelColors,
                                fullscreenStyle = isFullscreenStyle
                            )
                            DanmakuFilterSwitchRow(
                                label = stringResource(R.string.vp_dm_interactive_prompts),
                                checked = !hideInteractiveCommands,
                                onCheckedChange = { onHideInteractiveCommandsChange(!it) },
                                showDivider = true,
                                colors = panelColors,
                                fullscreenStyle = isFullscreenStyle
                            )
                            DanmakuCloudFilterSlider(weightFilterLevel, onWeightFilterLevelChange)
                        }
                    }
                    } // showSectionBlocking

                    if (showSectionBlocking && showBlockRuleEditor) {
                        Spacer(modifier = Modifier.height(16.dp))

                        AppSurface(
                            modifier = Modifier.fillMaxWidth().landscapeControlCenterGroup(index = 10),
                            color = panelColors.itemColor,
                            shape = AppShapes.container(ContainerLevel.Card)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                AppText(
                                    text = stringResource(R.string.vp_dm_custom_keywords),
                                    color = panelColors.titleColor,
                                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                AppOutlinedButton(
                                    onClick = { showBlockManager = true },
                                    shape = AppShapes.container(ContainerLevel.Field),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                         AppText(
                                            text = stringResource(R.string.vp_dm_block_manager),
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium)
                                        )
                                        if (totalBlockRuleCount > 0) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(AppShapes.container(ContainerLevel.Pill))
                                                    .background(panelColors.badgeBackgroundColor)
                                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                                            ) {
                                                AppText(
                                                    text = resolveDanmakuBlockRuleBadgeText(totalBlockRuleCount),
                                                    color = panelColors.badgeContentColor,
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold)
                                                )
                                            }
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                AppText(
                                    text = if (totalBlockRuleCount > 0) {
                                        stringResource(R.string.vp_dm_block_rules_count_hint, totalBlockRuleCount)
                                    } else {
                                        stringResource(R.string.vp_dm_block_rules_paste_hint)
                                    },
                                    color = panelColors.supportingColor,
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                AppOutlinedTextField(
                                    value = blockRulesRaw,
                                    onValueChange = onBlockRulesRawChange,
                                    placeholder = {
                                        AppText(
                                            text = stringResource(R.string.vp_dm_block_rules_example),
                                            color = panelColors.supportingColor.copy(alpha = 0.6f),
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    minLines = 3,
                                    maxLines = 6,
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedTextColor = panelColors.titleColor,
                                        unfocusedTextColor = panelColors.titleColor,
                                        focusedBorderColor = AppContentColors.accent(),
                                        unfocusedBorderColor = panelColors.fieldBorderColor,
                                        focusedContainerColor = panelColors.fieldBackgroundColor,
                                        unfocusedContainerColor = panelColors.fieldBackgroundColor
                                    ),
                                    shape = AppShapes.container(ContainerLevel.Card)
                                )
                            }
                        }
                    }
                    }
                }
            }
    }

    if (showBlockManager) {
        DanmakuBlockManagerDialog(
            rawRules = blockRulesRaw,
            onRulesSave = { onBlockRulesRawChange(it) },
            onDismiss = { showBlockManager = false }
        )
    }
    }
}

@Composable
private fun DanmakuBlockManagerDialog(
    rawRules: String,
    onRulesSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colorScheme = MaterialTheme.colorScheme
    val panelColors = rememberDanmakuPanelColors(colorScheme)
    val initialSections = remember(rawRules) {
        resolveDanmakuBlockManagerSections(rawRules)
    }
    var selectedTabIndex by remember { mutableIntStateOf(0) }
    var keywordRules by remember(rawRules) { mutableStateOf(initialSections.keywordRules) }
    var regexRules by remember(rawRules) { mutableStateOf(initialSections.regexRules) }
    var userHashRules by remember(rawRules) { mutableStateOf(initialSections.userHashRules) }
    var inputValue by remember(selectedTabIndex) { mutableStateOf("") }
    var pendingImportResult by remember { mutableStateOf<DanmakuBlockRuleImportResult?>(null) }
    var showCommunityPacksDialog by remember { mutableStateOf(false) }
    var useUidHashInput by remember { mutableStateOf(false) }
    var pendingDeleteIndex by remember { mutableStateOf<Int?>(null) }
    var pendingEditIndex by remember { mutableStateOf<Int?>(null) }
    var editRuleValue by remember { mutableStateOf("") }
    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            pendingImportResult = try {
                val raw = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { reader ->
                        reader.readText()
                    } ?: throw IOException(context.getString(R.string.vp_dm_err_read_file))
                }
                parseDanmakuBlockRuleImport(raw)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                DanmakuBlockRuleImportResult(
                    errorMessage = error.message?.takeIf(String::isNotBlank) ?: context.getString(R.string.vp_dm_err_read_file_failed)
                )
            }
        }
    }

    var cloudSyncInProgress by remember { mutableStateOf(false) }
    var cloudRules by remember {
        mutableStateOf<List<com.android.purebilibili.data.repository.DanmakuCloudFilterRule>>(emptyList())
    }
    var cloudBaseline by remember { mutableStateOf(initialSections) }

    fun syncCloudRules(manual: Boolean) {
        if (cloudSyncInProgress) return
        scope.launch {
            cloudSyncInProgress = true
            DanmakuRepository.getDanmakuCloudFilterRules()
                .onSuccess { result ->
                    cloudRules = result.rules
                    val mapped = result.rules.mapNotNull { rule ->
                        DanmakuCloudRuleSyncPolicy.cloudRuleToLocalRule(rule.type, rule.filter)
                            ?.let { rule.type to it }
                    }
                    val newKeyword = (keywordRules + mapped.filter { it.first == 0 }.map { it.second }).distinct()
                    val newRegex = (regexRules + mapped.filter { it.first == 1 }.map { it.second }).distinct()
                    val newUid = (userHashRules + mapped.filter { it.first == 2 }.map { it.second }).distinct()
                    keywordRules = newKeyword
                    regexRules = newRegex
                    userHashRules = newUid
                    val baseline = DanmakuBlockRuleSections(newKeyword, newRegex, newUid)
                    cloudBaseline = baseline
                    onRulesSave(persistDanmakuBlockManagerSections(baseline))
                    if (manual) {
                        AppStatusPillBus.showOrToast(
                            context,
                            context.getString(R.string.vp_dm_cloud_sync_ok, mapped.size))
                    }
                    result.toast?.takeIf { it.isNotBlank() }?.let {
                        AppStatusPillBus.showOrToast(context, it)
                    }
                }
                .onFailure { error ->
                    if (manual) {
                        AppStatusPillBus.showOrToast(
                            context,
                            error.message?.takeIf(String::isNotBlank) ?: context.getString(R.string.vp_dm_cloud_sync_failed))
                    }
                }
            cloudSyncInProgress = false
        }
    }

    LaunchedEffect(Unit) { syncCloudRules(manual = false) }

    fun updateCurrentRules(transform: (List<String>) -> List<String>) {
        when (selectedTabIndex) {
            0 -> keywordRules = transform(keywordRules)
            1 -> regexRules = transform(regexRules)
            else -> userHashRules = transform(userHashRules)
        }
    }

    val currentRules = when (selectedTabIndex) {
        0 -> keywordRules
        1 -> regexRules
        else -> userHashRules
    }
    val tabCounts = remember(keywordRules, regexRules, userHashRules) {
        listOf(keywordRules.size, regexRules.size, userHashRules.size)
    }
    val currentHint = when (selectedTabIndex) {
        0 -> stringResource(R.string.vp_dm_ex_keyword)
        1 -> stringResource(R.string.vp_dm_ex_regex)
        else -> stringResource(if (useUidHashInput) R.string.vp_dm_uid_hash_hint else R.string.vp_dm_uid_hint)
    }

    pendingDeleteIndex?.let { index ->
        AppAlertDialog(
            onDismissRequest = { pendingDeleteIndex = null },
            title = { AppText(stringResource(R.string.vp_dm_delete_rule_title)) },
            text = { AppText(stringResource(R.string.vp_dm_delete_rule_confirm, currentRules.getOrNull(index).orEmpty())) },
            confirmButton = {
                AppDialogAction(onClick = {
                    updateCurrentRules { rules -> rules.filterIndexed { ruleIndex, _ -> ruleIndex != index } }
                    pendingDeleteIndex = null
                }) { AppText(stringResource(R.string.common_confirm)) }
            },
            dismissButton = { AppDialogAction(onClick = { pendingDeleteIndex = null }) { AppText(stringResource(R.string.common_cancel)) } },
        )
    }
    pendingEditIndex?.let { index ->
        AppAlertDialog(
            onDismissRequest = { pendingEditIndex = null },
            title = { AppText(stringResource(if (selectedTabIndex == 0) R.string.vp_dm_edit_keyword_title else R.string.vp_dm_edit_regex_title)) },
            text = { AppOutlinedTextField(value = editRuleValue, onValueChange = { editRuleValue = it }, singleLine = true) },
            confirmButton = {
                AppDialogAction(onClick = {
                    val candidate = editRuleValue.trim()
                    val normalized = if (selectedTabIndex == 1) normalizeDanmakuRegexManagerInput(candidate) ?: candidate else candidate
                    if (candidate.isBlank() || normalized == currentRules.getOrNull(index)) {
                        AppStatusPillBus.showOrToast(context, context.getString(R.string.vp_dm_rule_empty_unchanged))
                    } else {
                        updateCurrentRules { rules -> rules.mapIndexed { ruleIndex, rule -> if (ruleIndex == index) normalized else rule }.distinct() }
                        pendingEditIndex = null
                    }
                }) { AppText(stringResource(R.string.common_confirm)) }
            },
            dismissButton = { AppDialogAction(onClick = { pendingEditIndex = null }) { AppText(stringResource(R.string.common_cancel)) } },
        )
    }

    if (showCommunityPacksDialog) {
        CommunityDanmakuPackDialog(
            onImportPack = { result -> pendingImportResult = result },
            onDismiss = { showCommunityPacksDialog = false },
        )
    }

    pendingImportResult?.let { result ->
        val sections = result.sections
        AppAlertDialog(
            onDismissRequest = { pendingImportResult = null },
            title = { AppText(stringResource(R.string.vp_dm_import_rules_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    result.errorMessage?.let { AppText(it, color = AppContentColors.error()) }
                    if (result.errorMessage == null) {
                        AppText(
                            stringResource(R.string.vp_dm_import_rules_summary, sections.keywordRules.size, sections.regexRules.size, sections.userHashRules.size)
                        )
                        if (result.invalidEntries.isNotEmpty()) {
                            AppText(
                                stringResource(R.string.vp_dm_import_invalid_skip, result.invalidEntries.size),
                                color = AppContentColors.error()
                            )
                        }
                        if (result.skippedDisabledCount > 0) {
                            AppText(stringResource(R.string.vp_dm_import_disabled_skip, result.skippedDisabledCount))
                        }
                    }
                }
            },
            confirmButton = {
                AppDialogAction(
                    onClick = {
                        keywordRules = (keywordRules + sections.keywordRules).distinct()
                        regexRules = (regexRules + sections.regexRules).distinct()
                        userHashRules = (userHashRules + sections.userHashRules).distinct()
                        pendingImportResult = null
                    },
                    enabled = result.canImport
                ) {
                    AppText(stringResource(R.string.vp_dm_merge_import))
                }
            },
            dismissButton = {
                AppDialogAction(onClick = { pendingImportResult = null }) {
                    AppText(stringResource(R.string.common_cancel))
                }
            }
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        )
    ) {
        com.android.purebilibili.core.ui.ModalWindowBlurBehindEffect()
        com.android.purebilibili.core.ui.AppPopupStatusPillHost()
        AppSurface(
            modifier = Modifier
                .safeDrawingPadding()
                .imePadding()
                .padding(horizontal = 20.dp)
                .widthIn(max = 560.dp)
                .fillMaxWidth(),
            color = panelColors.panelColor,
            shape = AppShapes.container(ContainerLevel.Floating),
            tonalElevation = 16.dp,
            shadowElevation = 24.dp
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        AppText(
                            text = stringResource(R.string.vp_dm_block_manager),
                            color = panelColors.titleColor,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        AppText(
                            text = stringResource(R.string.vp_dm_block_mgr_subtitle),
                            color = panelColors.supportingColor,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    AppIconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(32.dp)
                            .background(panelColors.resetButtonBackgroundColor, CircleShape)
                    ) {
                        AppIcon(
                            Icons.Outlined.Close,
                            contentDescription = stringResource(R.string.common_close),
                            tint = panelColors.resetButtonColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                AppThemeAdaptiveTabRow(
                    // Glass indicator fills the measured slot; native geometry keeps its defaults.
                    liquidGlassAdaptIndicatorToLabel = !com.android.purebilibili.core.ui.LocalAppThemeConfig.current.liquidGlassEnabled,
                    role = com.android.purebilibili.core.ui.components.AppTabRowRole.SECONDARY,
                    options = listOf(stringResource(R.string.vp_dm_tab_keyword), stringResource(R.string.vp_dm_tab_regex), stringResource(R.string.vp_dm_tab_uid)).mapIndexed { index, label ->
                        AppSegmentOption(
                            index,
                            resolveDanmakuBlockManagerTabLabel(label, tabCounts[index]),
                        )
                    },
                    selectedValue = selectedTabIndex,
                    onSelectionChange = { selectedTabIndex = it },
                    scrollable = true,
                    minTabWidth = 88.dp,
                    dragSelectionEnabled = true,
                    tapPressRefractionEnabled = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                AppOutlinedTextField(
                    value = inputValue,
                    onValueChange = { inputValue = if (selectedTabIndex == 2 && !useUidHashInput) it.filter(Char::isDigit) else it },
                    placeholder = {
                        AppText(
                            text = currentHint,
                            color = panelColors.supportingColor.copy(alpha = 0.6f),
                            style = MaterialTheme.typography.bodySmall
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                        keyboardType = if (selectedTabIndex == 2 && !useUidHashInput) androidx.compose.ui.text.input.KeyboardType.Number else androidx.compose.ui.text.input.KeyboardType.Text,
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = panelColors.titleColor,
                        unfocusedTextColor = panelColors.titleColor,
                        focusedBorderColor = AppContentColors.accent(),
                        unfocusedBorderColor = panelColors.fieldBorderColor,
                        focusedContainerColor = panelColors.fieldBackgroundColor,
                        unfocusedContainerColor = panelColors.fieldBackgroundColor
                    ),
                    shape = AppShapes.container(ContainerLevel.Card)
                )
                if (selectedTabIndex == 2) AppTextButton(onClick = { useUidHashInput = !useUidHashInput; inputValue = "" }) {
                    AppText(stringResource(if (useUidHashInput) R.string.vp_dm_switch_to_uid else R.string.vp_dm_switch_to_uid_hash))
                }

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AppOutlinedButton(
                        onClick = {
                            importLauncher.launch(
                                arrayOf("text/plain", "application/json", "text/xml", "application/xml")
                            )
                        }
                    ) {
                        AppText(stringResource(R.string.vp_dm_import_file))
                    }
                    AppOutlinedButton(
                        onClick = { showCommunityPacksDialog = true }
                    ) {
                        AppText(stringResource(R.string.vp_dm_community_packs))
                    }
                    AppOutlinedButton(
                        onClick = { syncCloudRules(manual = true) },
                        enabled = !cloudSyncInProgress
                    ) {
                        AppText(stringResource(if (cloudSyncInProgress) R.string.vp_dm_syncing else R.string.vp_dm_sync_cloud))
                    }
                    AppButton(
                        onClick = {
                            val candidate = inputValue.trim()
                            if (candidate.isEmpty()) return@AppButton
                            val normalizedCandidate = when (selectedTabIndex) {
                                1 -> normalizeDanmakuRegexManagerInput(candidate) ?: candidate
                                2 -> normalizeDanmakuUserHashManagerInput(if (useUidHashInput) "hash:$candidate" else "uid:$candidate") ?: candidate
                                else -> candidate
                            }
                            updateCurrentRules { (it + normalizedCandidate).distinct() }
                            inputValue = ""
                        },
                        enabled = inputValue.isNotBlank()
                    ) {
                        AppText(stringResource(R.string.vp_dm_add))
                    }
                }

                AppSurface(
                    modifier = Modifier.fillMaxWidth(),
                    color = panelColors.itemColor,
                    shape = AppShapes.container(ContainerLevel.Card)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        if (currentRules.isEmpty()) {
                            AppText(
                                text = stringResource(R.string.vp_dm_no_rules_category),
                                color = panelColors.supportingColor,
                                style = MaterialTheme.typography.bodySmall
                            )
                        } else {
                            currentRules.forEachIndexed { index, rule ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AppText(
                                        text = rule,
                                        color = panelColors.titleColor,
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (selectedTabIndex != 2) AppTextButton(onClick = {
                                        pendingEditIndex = index
                                        editRuleValue = rule
                                    }) { AppText(stringResource(R.string.vp_dm_edit)) }
                                    AppTextButton(
                                        onClick = { pendingDeleteIndex = index }
                                    ) {
                                        AppText(stringResource(R.string.common_delete))
                                    }
                                }
                                if (index != currentRules.lastIndex) {
                                    AppHorizontalDivider(color = panelColors.dividerColor)
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    AppTextButton(onClick = onDismiss) {
                        AppText(stringResource(R.string.common_cancel))
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    AppButton(
                        onClick = {
                            val finalSections = DanmakuBlockRuleSections(
                                keywordRules = keywordRules,
                                regexRules = regexRules,
                                userHashRules = userHashRules
                            )
                            val cloudAdds = DanmakuCloudRuleSyncPolicy.resolveCloudRuleAdds(
                                baseline = cloudBaseline,
                                current = finalSections
                            )
                            val cloudDeletes = DanmakuCloudRuleSyncPolicy.resolveCloudRuleDeletes(
                                cloudRules = cloudRules,
                                current = finalSections
                            )
                            if (cloudAdds.isNotEmpty() || cloudDeletes.isNotEmpty()) {
                                scope.launch {
                                    cloudAdds.forEach { add ->
                                        DanmakuRepository.addDanmakuCloudFilterRule(add.type, add.filter)
                                            .onSuccess { cloudRules = cloudRules + it }
                                    }
                                    cloudDeletes.forEach { id ->
                                        DanmakuRepository.deleteDanmakuCloudFilterRule(id)
                                            .onSuccess {
                                                cloudRules = cloudRules.filterNot { rule -> rule.id == id }
                                            }
                                    }
                                }
                            }
                            onRulesSave(persistDanmakuBlockManagerSections(finalSections))
                            onDismiss()
                        }
                    ) {
                        AppText(stringResource(R.string.common_save))
                    }
                }
            }
        }
    }
}

@Composable
private fun DanmakuFilterSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    colors: DanmakuSettingsPanelSurfaceColors,
    fullscreenStyle: Boolean,
    showDivider: Boolean = true
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onCheckedChange(!checked) }
                .padding(vertical = if (fullscreenStyle) 10.dp else 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppText(
                text = label,
                color = colors.titleColor,
                style = if (fullscreenStyle) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.bodyMedium
            )
            AppSwitch(
                checked = checked,
                onCheckedChange = onCheckedChange,
            )
        }
        if (showDivider) {
            AppHorizontalDivider(color = colors.dividerColor)
        }
    }
}

/**
 * 竖屏弹幕显示区域选择器
 */
@Composable
private fun PortraitDanmakuDisplayAreaModeSelector(
    currentMode: PortraitDanmakuDisplayAreaMode,
    onModeChange: (PortraitDanmakuDisplayAreaMode) -> Unit,
    colors: DanmakuSettingsPanelSurfaceColors
) {
    AppSurface(
        modifier = Modifier.fillMaxWidth(),
        color = colors.itemColor,
        shape = AppShapes.container(ContainerLevel.Card)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            AppText(
                text = stringResource(R.string.vp_dm_portrait_area_title),
                color = colors.titleColor,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium)
            )
            Spacer(modifier = Modifier.height(4.dp))
            AppText(
                text = currentMode.description,
                color = colors.supportingColor,
                style = MaterialTheme.typography.bodySmall
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PortraitDanmakuDisplayAreaMode.entries.forEach { mode ->
                    val isSelected = currentMode == mode
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(AppShapes.container(ContainerLevel.Card))
                            .then(
                                if (isSelected) {
                                    Modifier.background(AppContentColors.accent())
                                } else {
                                    Modifier
                                        .background(colors.fieldBackgroundColor)
                                        .border(
                                            1.dp,
                                            colors.fieldBorderColor,
                                            AppShapes.container(ContainerLevel.Card)
                                        )
                                }
                            )
                            .clickable { onModeChange(mode) }
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        AppText(
                            text = mode.label,
                            color = if (isSelected) {
                                AppContentColors.onAccent()
                            } else {
                                colors.titleColor
                            },
                            style = com.android.purebilibili.core.ui.appCompactChipBaseTextStyle().copy(
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            ),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

/**
 * 弹幕显示区域选择器
 */
@Composable
private fun DanmakuAreaSelector(
    currentArea: Float,
    onAreaChange: (Float) -> Unit,
    colors: DanmakuSettingsPanelSurfaceColors,
    fullscreenStyle: Boolean
) {
    val glass = LocalAppThemeConfig.current.liquidGlassEnabled
    val optionShape = AppShapes.container(if (glass) ContainerLevel.Chip else ContainerLevel.Card).withGlassCorners(glass)
    val accent = if (glass) liquidControlThemeColor() else AppContentColors.accent()
    val onAccent = if (glass) resolveAccessibleContainerColors(
        containerColor = accent,
        contentColor = AppContentColors.onAccent(),
        backgroundColor = colors.itemColor,
        fallbackContentColors = listOf(Color.White, Color.Black),
    ).contentColor else AppContentColors.onAccent()
    //  本地状态确保即时 UI 响应
    var localArea by remember(currentArea) { mutableFloatStateOf(currentArea) }

    data class AreaOption(val value: Float, val label: String, val subLabel: String)

    val areaOptions = listOf(
        AreaOption(0.125f, "1/8", stringResource(R.string.vp_dm_area_narrow)),
        AreaOption(0.25f, "1/4", stringResource(R.string.vp_dm_area_top)),
        AreaOption(0.375f, "3/8", stringResource(R.string.vp_dm_area_three_eighths)),
        AreaOption(0.5f, "1/2", stringResource(R.string.vp_dm_area_half)),
        AreaOption(0.625f, "5/8", stringResource(R.string.vp_dm_area_five_eighths)),
        AreaOption(0.75f, "3/4", stringResource(R.string.vp_dm_area_three_quarters)),
        AreaOption(0.875f, "7/8", stringResource(R.string.vp_dm_area_seven_eighths)),
        AreaOption(1.0f, stringResource(R.string.vp_dm_area_fullscreen), stringResource(R.string.vp_dm_area_fill))
    )

    AppSurface(
        modifier = Modifier.fillMaxWidth(),
        color = colors.itemColor,
        shape = AppShapes.container(ContainerLevel.Card)
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            AppText(
                text = stringResource(R.string.vp_dm_display_area),
                color = colors.titleColor,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium)
            )

            Spacer(modifier = Modifier.height(12.dp))

            areaOptions.chunked(4).forEachIndexed { rowIndex, rowOptions ->
                if (rowIndex > 0) Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    rowOptions.forEach { option ->
                        //  使用本地状态判断选中状态
                        val isSelected = kotlin.math.abs(localArea - option.value) < 0.001f

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .then(if (glass) Modifier.height(80.dp) else Modifier)
                                .clip(optionShape)
                                .then(
                                    if (isSelected) {
                                        Modifier.background(
                                            brush = Brush.verticalGradient(
                                                colors = listOf(
                                                    accent,
                                                    if (glass) accent else accent.copy(alpha = 0.8f)
                                                )
                                            )
                                        )
                                    } else {
                                        Modifier
                                            .background(colors.fieldBackgroundColor)
                                            .border(1.dp, colors.fieldBorderColor, optionShape)
                                    }
                                )
                                .clickable {
                                    localArea = option.value  //  即时更新 UI
                                    onAreaChange(option.value)
                                }
                                .padding(vertical = 14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                AppText(
                                    text = option.label,
                                    color = if (isSelected) {
                                        onAccent
                                    } else {
                                        colors.titleColor
                                    },
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                AppText(
                                    text = option.subLabel,
                                    color = if (isSelected) {
                                        onAccent.copy(alpha = 0.8f)
                                    } else {
                                        colors.supportingColor
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    textAlign = TextAlign.Center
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
private fun DanmakuCloudFilterSlider(level: Int, onLevelCommit: (Int) -> Unit) {
    val context = LocalContext.current
    DanmakuSettingsSlider(
        label = stringResource(R.string.vp_dm_cloud_filter),
        value = level.toFloat(),
        valueRange = 0f..11f,
        steps = 10,
        defaultValue = 0f,
        valueText = { value ->
            val draftLevel = value.roundToInt()
            if (draftLevel == 0) context.getString(R.string.vp_dm_off)
            else context.getString(R.string.vp_dm_filter_level, draftLevel)
        },
        onValuePreview = {},
        onValueChangeFinished = { value ->
            val committedLevel = value.roundToInt()
            if (committedLevel != level) onLevelCommit(committedLevel)
        },
    )
}

@Composable
private fun DanmakuSliderItem(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int = 0,
    displayValue: (Float) -> String,
    onValueChange: (Float) -> Unit,
    onValuePreview: ((Float) -> Unit)? = null,
    colors: DanmakuSettingsPanelSurfaceColors,
    fullscreenStyle: Boolean = false,
    resetValue: Float? = null,
    tickCount: Int = 0,
    valueText: (Float) -> String = displayValue,
) {
    DanmakuSettingsSlider(
        label = label,
        value = value,
        valueRange = valueRange,
        steps = steps,
        defaultValue = resetValue,
        valueText = valueText,
        onValuePreview = onValuePreview ?: onValueChange,
        onValueChangeFinished = onValueChange,
        commitOnDispose = true,
    )
}

@Composable
private fun DanmakuDarkBgAdaptiveStrokeSwitch(
    colors: DanmakuSettingsPanelSurfaceColors,
    fullscreenStyle: Boolean,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val darkBgAdaptiveStroke by remember(context) {
        com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore
            .observeDarkBgAdaptiveStroke(context)
    }.collectAsStateWithLifecycle(initialValue = false)
    DanmakuFilterSwitchRow(
        label = "深色弹幕自动白描边",
        checked = darkBgAdaptiveStroke,
        onCheckedChange = { enabled ->
            scope.launch {
                com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore
                    .setDarkBgAdaptiveStroke(context, enabled)
            }
        },
        colors = colors,
        fullscreenStyle = fullscreenStyle,
        showDivider = false,
    )
}

@Composable
internal fun DanmakuTextColorSelector(
    selectedColor: Int,
    onColorSelected: (Int) -> Unit,
    titleColor: Color = AppContentColors.primaryText(),
    supportingColor: Color = AppContentColors.secondaryText(),
) {
    val presetOptions = remember { danmakuSendColorOptions() }
    var showCustomColorPicker by remember { mutableStateOf(false) }
    val isOriginal = selectedColor == 0
    val isAutoContrast = selectedColor == com.android.purebilibili.core.store.danmaku.DANMAKU_TEXT_COLOR_AUTO_CONTRAST
    val selectedRgb = if (isOriginal || isAutoContrast) -1 else (selectedColor and 0xFFFFFF)
    val isCustomColor = !isOriginal && !isAutoContrast && presetOptions.none { it.value == selectedRgb }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            AppText(
                text = stringResource(R.string.vp_dm_text_color),
                color = titleColor,
                style = MaterialTheme.typography.bodyMedium,
            )
            if (isOriginal) {
                AppText(
                    text = stringResource(R.string.vp_dm_color_original_full),
                    color = supportingColor,
                    style = MaterialTheme.typography.labelSmall,
                )
            } else if (isAutoContrast) {
                AppText(
                    text = stringResource(R.string.vp_dm_color_auto_contrast_full),
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.labelSmall,
                )
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(Color(selectedColor))
                            .border(1.dp, supportingColor.copy(alpha = 0.45f), CircleShape)
                    )
                    AppText(
                        text = stringResource(R.string.vp_dm_color_unified_hex, "%06X".format(selectedRgb)),
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
        }
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            com.android.purebilibili.core.ui.components.AppFilterChip(
                selected = isOriginal,
                onClick = { onColorSelected(0) },
                label = { AppText(stringResource(R.string.vp_dm_color_original_short)) },
            )
            com.android.purebilibili.core.ui.components.AppFilterChip(
                selected = isAutoContrast,
                onClick = {
                    onColorSelected(com.android.purebilibili.core.store.danmaku.DANMAKU_TEXT_COLOR_AUTO_CONTRAST)
                },
                leadingIcon = {
                    Row(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .border(1.dp, supportingColor.copy(alpha = 0.55f), CircleShape),
                    ) {
                        Box(Modifier.weight(1f).fillMaxHeight().background(Color.White))
                        Box(Modifier.weight(1f).fillMaxHeight().background(Color(0xFF141414)))
                    }
                },
                label = { AppText(stringResource(R.string.vp_dm_color_auto_contrast_short)) },
            )
            com.android.purebilibili.core.ui.components.AppFilterChip(
                selected = isCustomColor,
                onClick = { showCustomColorPicker = true },
                leadingIcon = if (isCustomColor) {
                    {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(Color(selectedColor))
                                .border(1.dp, supportingColor.copy(alpha = 0.45f), CircleShape)
                        )
                    }
                } else {
                    {
                        AppIcon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                },
                label = {
                    AppText(
                        if (isCustomColor) stringResource(R.string.vp_dm_color_custom_hex, "%06X".format(selectedRgb)) else stringResource(R.string.vp_dm_color_custom_picker)
                    )
                },
            )
        }
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            presetOptions.forEach { option ->
                DanmakuColorSwatchItem(
                    colorInt = option.value,
                    label = option.label,
                    selected = !isOriginal && !isAutoContrast && selectedRgb == option.value,
                    onClick = { onColorSelected(option.value or 0xFF000000.toInt()) },
                    swatchSize = 36.dp,
                    unselectedBorderColor = supportingColor.copy(alpha = 0.28f),
                )
            }
        }
        AppText(
            text = stringResource(
                if (isAutoContrast) R.string.vp_dm_color_auto_contrast_hint
                else R.string.vp_dm_color_override_hint
            ),
            color = supportingColor,
            style = MaterialTheme.typography.bodySmall,
        )
    }

    if (showCustomColorPicker) {
        DanmakuCustomColorPickerDialog(
            initialColor = if (!isOriginal && !isAutoContrast) selectedRgb else 0xFFFFFF,
            onConfirm = { rgb ->
                onColorSelected(rgb or 0xFF000000.toInt())
                showCustomColorPicker = false
            },
            onDismiss = { showCustomColorPicker = false },
        )
    }
}
