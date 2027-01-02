package com.android.purebilibili.feature.settings

import com.android.purebilibili.core.ui.liquidglass.primitives.GlassCapsuleShape
import com.android.purebilibili.core.ui.liquidglass.primitives.withGlassCorners
import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import com.android.purebilibili.core.ui.AppContentColors

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.width
import com.android.purebilibili.core.ui.components.AppLazyColumn as LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import com.android.purebilibili.core.ui.components.AppHorizontalPager as HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.rememberCoroutineScope
import com.android.purebilibili.core.store.home.GlassPopupPalette
import com.android.purebilibili.core.store.home.GlassMotionStyle
import com.android.purebilibili.core.store.home.LiquidGlassSettingsStore
import com.android.purebilibili.core.ui.components.AppFilterChip
import com.android.purebilibili.core.ui.components.AppPreferenceDivider
import com.android.purebilibili.core.ui.components.AppPreferenceGroup
import com.android.purebilibili.core.ui.components.AppPreferenceGroupSegment
import com.android.purebilibili.core.ui.components.AppPreferenceSectionTitle
import com.android.purebilibili.core.ui.components.AppSingleChoicePreference
import com.android.purebilibili.core.ui.components.AppChoiceOption
import kotlinx.coroutines.launch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onVisibilityChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.android.purebilibili.R
import com.android.purebilibili.core.store.LiquidGlassAdvancedPreset
import com.android.purebilibili.core.store.LiquidGlassAdvancedSettings
import com.android.purebilibili.core.store.LiquidGlassMode
import com.android.purebilibili.core.store.LiquidGlassReadabilityMode
import com.android.purebilibili.core.store.resolveLiquidGlassAdvancedPreset
import com.android.purebilibili.core.ui.blur.LocalProgressiveBackdropExposed
import com.android.purebilibili.core.ui.components.AppSlider
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.feature.home.components.biliPaiFloatingDockShell
import com.android.purebilibili.feature.home.components.biliPaiProgressiveTopBlur
import com.android.purebilibili.feature.home.components.BottomNavItem
import com.android.purebilibili.feature.home.components.FloatingBottomBar
import com.android.purebilibili.feature.home.components.FloatingBottomBarColors
import com.android.purebilibili.feature.home.components.FloatingBottomBarItem
import com.android.purebilibili.feature.home.components.FloatingBottomBarMode
import com.android.purebilibili.feature.home.components.resolveFloatingDockGeometryScale
import com.android.purebilibili.feature.home.components.resolveLiquidGlassTuning
import com.android.purebilibili.feature.home.components.resolveMaterialBottomBarIcon
import com.android.purebilibili.core.ui.blur.rememberChromeBackdropSource
import com.android.purebilibili.feature.home.components.rememberLiquidGlassAdaptiveContentColor
import com.android.purebilibili.feature.home.components.rememberLiquidGlassAdaptiveReadabilityState
import com.android.purebilibili.feature.home.components.trackLiquidGlassAdaptiveReadability
import kotlin.math.abs
import kotlin.math.roundToInt
import top.yukonga.miuix.kmp.blur.ProgressiveBlur
import com.android.purebilibili.core.util.localizedString
import androidx.compose.ui.res.stringResource

@Composable
internal fun LiquidGlassAdjustmentPanel(
    persistedProgress: Float,
    previewImageUri: String?,
    persistedAdvancedSettings: LiquidGlassAdvancedSettings,
    persistedReadabilityMode: LiquidGlassReadabilityMode,
    bottomBarItems: List<BottomNavItem>,
    bottomBarSearchEnabled: Boolean,
    onProgressCommitted: (Float) -> Unit,
    onPickPreviewImage: () -> Unit,
    onPreviewImageChanged: (String?) -> Unit,
    onAdvancedSettingsCommitted: (LiquidGlassAdvancedSettings) -> Unit,
    onPresetCommitted: (LiquidGlassAdvancedPreset) -> Unit,
    onReadabilityModeChanged: (LiquidGlassReadabilityMode) -> Unit,
    onImportSettings: () -> Unit,
    onShareSettings: () -> Unit,
    isImportingSettings: Boolean,
    advancedSettingSearchToken: Long?,
    modifier: Modifier = Modifier,
    alwaysShowAdvanced: Boolean = false,
    listState: LazyListState = rememberLazyListState(),
    topContentPadding: Dp = 0.dp,
    bottomContentPadding: Dp = 0.dp,
    behaviorPreferencesContent: (@Composable () -> Unit)? = null,
) {
    val context = LocalContext.current
    val paletteFlow = remember(context) { LiquidGlassSettingsStore.observePopupPalette(context) }
    val popupPalette by paletteFlow.collectAsStateWithLifecycle(initialValue = GlassPopupPalette.DOCK)
    val motionStyleFlow = remember(context) { LiquidGlassSettingsStore.observePopupMotionStyle(context) }
    val popupMotionStyle by motionStyleFlow.collectAsStateWithLifecycle(initialValue = GlassMotionStyle.ELASTIC)
    val dockMotionFlow = remember(context) { LiquidGlassSettingsStore.observeDockMotionStyle(context) }
    val dockMotionStyle by dockMotionFlow.collectAsStateWithLifecycle(initialValue = GlassMotionStyle.STANDARD)
    val paletteScope = rememberCoroutineScope()
    var previewProgress by remember(persistedProgress) {
        mutableFloatStateOf(persistedProgress.coerceIn(0f, 1f))
    }
    var advancedSettings by remember(persistedAdvancedSettings) {
        mutableStateOf(persistedAdvancedSettings)
    }
    var presetSliderValue by remember(persistedAdvancedSettings) {
        mutableFloatStateOf(liquidGlassPresetSliderValue(persistedAdvancedSettings))
    }
    var readabilityMode by remember(persistedReadabilityMode) {
        mutableStateOf(persistedReadabilityMode)
    }
    val previewArtworkPagerState = rememberPagerState(
        pageCount = { LiquidGlassPreviewArtwork.entries.size },
    )
    var advancedSettingsExpanded by rememberSaveable { mutableStateOf(advancedSettingSearchToken != null) }
    LaunchedEffect(advancedSettingSearchToken) {
        if (advancedSettingSearchToken != null) advancedSettingsExpanded = true
    }
    val tuning = remember(previewProgress, advancedSettings, readabilityMode) {
        resolveLiquidGlassTuning(previewProgress, advancedSettings, readabilityMode)
    }
    val modeLabel = when (tuning.mode) {
        LiquidGlassMode.CLEAR -> localizedString(R.string.w16a_glass_clear, "通透")
        LiquidGlassMode.BALANCED -> localizedString(R.string.w15_eye_preset_balanced, "平衡")
        LiquidGlassMode.FROSTED -> localizedString(R.string.w16a_glass_frosted, "磨砂")
    }
    val percentage = (previewProgress * 100f).roundToInt()

    val controlsContent: androidx.compose.foundation.lazy.LazyListScope.() -> Unit = {
        item(key = ANIMATION_GLASS_PREVIEW, contentType = "glass_core_tuning") {
            AppPreferenceSectionTitle(localizedString(R.string.w16b_lg_live_tuning, "实时预览与调节"))
            AppPreferenceGroup(segment = AppPreferenceGroupSegment.FIRST) {
                LiquidGlassCoreTuningCard(
                    previewProgress = previewProgress,
                    modeLabel = modeLabel,
                    percentage = percentage,
                    advancedSettings = advancedSettings,
                    presetSliderValue = presetSliderValue,
                    alwaysShowAdvanced = alwaysShowAdvanced,
                    advancedSettingsExpanded = advancedSettingsExpanded,
                    onProgressChange = { previewProgress = it.coerceIn(0f, 1f) },
                    onProgressFinished = { onProgressCommitted(previewProgress) },
                    onPresetSelected = { preset ->
                        advancedSettings = resolveLiquidGlassAdvancedPreset(preset).copy(
                            fullEdgeDragDispersion = advancedSettings.fullEdgeDragDispersion,
                        )
                        presetSliderValue = liquidGlassPresetSliderValue(advancedSettings)
                        if (preset == LiquidGlassAdvancedPreset.CLASSIC_FROSTED) {
                            previewProgress = com.android.purebilibili.core.store.CLASSIC_FROSTED_GLASS_PROGRESS
                        }
                        onPresetCommitted(preset)
                    },
                    onPresetSliderChange = { value ->
                        presetSliderValue = value.coerceIn(0f, 1f)
                        advancedSettings = resolveLiquidGlassPresetSliderSettings(value).copy(
                            fullEdgeDragDispersion = advancedSettings.fullEdgeDragDispersion,
                        )
                    },
                    onPresetSliderFinished = { onAdvancedSettingsCommitted(advancedSettings) },
                    onToggleAdvancedExpanded = { advancedSettingsExpanded = !advancedSettingsExpanded },
                    onAdvancedSettingsChange = { updated ->
                        advancedSettings = updated
                        presetSliderValue = liquidGlassPresetSliderValue(updated)
                    },
                    onAdvancedSettingsFinished = { onAdvancedSettingsCommitted(advancedSettings) },
                )
            }
        }
        item(key = "animation_glass", contentType = "glass_appearance_motion") {
            AppPreferenceSectionTitle(localizedString(R.string.w16b_lg_icon_text_clr, "外观与动效"))
            AppPreferenceGroup {
                LiquidGlassAppearanceAndMotionCard(
                    readabilityMode = readabilityMode,
                    dockMotionStyle = dockMotionStyle,
                    popupMotionStyle = popupMotionStyle,
                    popupPalette = popupPalette,
                    onReadabilityModeChanged = { mode ->
                        readabilityMode = mode
                        onReadabilityModeChanged(mode)
                    },
                    onDockMotionStyleChanged = { style ->
                        paletteScope.launch { LiquidGlassSettingsStore.setDockMotionStyle(context, style) }
                    },
                    onPopupMotionStyleChanged = { style ->
                        paletteScope.launch { LiquidGlassSettingsStore.setPopupMotionStyle(context, style) }
                    },
                    onPopupPaletteChanged = { palette ->
                        paletteScope.launch { LiquidGlassSettingsStore.setPopupPalette(context, palette) }
                    },
                    behaviorPreferencesContent = behaviorPreferencesContent,
                )
            }
        }
        item(key = "animation_glass_presets", contentType = "glass_presets_share") {
            AppPreferenceSectionTitle(localizedString(R.string.w16b_lg_my_presets, "我的液态玻璃预设"))
            AppPreferenceGroup(segment = AppPreferenceGroupSegment.LAST) {
                LiquidGlassPresetsAndShareCard(
                    isImportingSettings = isImportingSettings,
                    onImportSettings = onImportSettings,
                    onShareSettings = onShareSettings,
                )
            }
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val useSideBySide = maxWidth >= 720.dp
        val useStickyTopStage = !useSideBySide && maxHeight >= 540.dp

        when {
            useSideBySide -> {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = topContentPadding),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(0.44f)
                            .fillMaxHeight()
                            .background(MaterialTheme.colorScheme.background)
                            .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = bottomContentPadding + 16.dp),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        LiquidGlassPreviewStage(
                            progress = previewProgress,
                            modeLabel = modeLabel,
                            percentage = percentage,
                            previewImageUri = previewImageUri,
                            previewArtworkPagerState = previewArtworkPagerState,
                            advancedSettings = advancedSettings,
                            readabilityMode = readabilityMode,
                            bottomBarItems = bottomBarItems,
                            bottomBarSearchEnabled = bottomBarSearchEnabled,
                            previewHeight = 300.dp,
                            onPickPreviewImage = onPickPreviewImage,
                            onResetPreviewImage = { onPreviewImageChanged(null) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .weight(0.56f)
                            .fillMaxHeight()
                            .clipToBounds(),
                        contentPadding = PaddingValues(top = 4.dp, bottom = bottomContentPadding + 16.dp),
                        content = controlsContent,
                    )
                }
            }
            useStickyTopStage -> {
                // 顶部固定预览舞台：拖动任何滑块或切换预设时实时预览始终可见，
                // 同时纯色背板 + 下方 clipToBounds 彻底杜绝滚动内容串进顶栏。
                Column(modifier = Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.background)
                            .padding(top = topContentPadding + 4.dp, start = 16.dp, end = 16.dp, bottom = 8.dp),
                    ) {
                        LiquidGlassPreviewStage(
                            progress = previewProgress,
                            modeLabel = modeLabel,
                            percentage = percentage,
                            previewImageUri = previewImageUri,
                            previewArtworkPagerState = previewArtworkPagerState,
                            advancedSettings = advancedSettings,
                            readabilityMode = readabilityMode,
                            bottomBarItems = bottomBarItems,
                            bottomBarSearchEnabled = bottomBarSearchEnabled,
                            previewHeight = 224.dp,
                            onPickPreviewImage = onPickPreviewImage,
                            onResetPreviewImage = { onPreviewImageChanged(null) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                    )
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .clipToBounds(),
                        contentPadding = PaddingValues(top = 4.dp, bottom = bottomContentPadding + 16.dp),
                        content = controlsContent,
                    )
                }
            }
            else -> {
                // 矮分屏或横屏手机：退回整体可滚动，但仍将预览舞台与核心质感滑块紧挨排在最上方。
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        top = topContentPadding + 4.dp,
                        bottom = bottomContentPadding + 16.dp,
                    ),
                ) {
                    item(key = "animation_glass_preview_stage", contentType = "glass_preview_stage") {
                        LiquidGlassPreviewStage(
                            progress = previewProgress,
                            modeLabel = modeLabel,
                            percentage = percentage,
                            previewImageUri = previewImageUri,
                            previewArtworkPagerState = previewArtworkPagerState,
                            advancedSettings = advancedSettings,
                            readabilityMode = readabilityMode,
                            bottomBarItems = bottomBarItems,
                            bottomBarSearchEnabled = bottomBarSearchEnabled,
                            previewHeight = 216.dp,
                            onPickPreviewImage = onPickPreviewImage,
                            onResetPreviewImage = { onPreviewImageChanged(null) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                        )
                    }
                    controlsContent()
                }
            }
        }
    }
}

@Composable
private fun LiquidGlassPreviewStage(
    progress: Float,
    modeLabel: String,
    percentage: Int,
    previewImageUri: String?,
    previewArtworkPagerState: PagerState,
    advancedSettings: LiquidGlassAdvancedSettings,
    readabilityMode: LiquidGlassReadabilityMode,
    bottomBarItems: List<BottomNavItem>,
    bottomBarSearchEnabled: Boolean,
    previewHeight: Dp,
    onPickPreviewImage: () -> Unit,
    onResetPreviewImage: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        LiquidGlassHomeSample(
            progress = progress,
            previewImageUri = previewImageUri,
            previewArtworkPagerState = previewArtworkPagerState,
            advancedSettings = advancedSettings,
            readabilityMode = readabilityMode,
            bottomBarItems = bottomBarItems,
            bottomBarSearchEnabled = bottomBarSearchEnabled,
            previewHeight = previewHeight,
            modifier = Modifier.fillMaxWidth(),
        )
        // 背景切换指示与相册选图直接贴合预览画布，不再被其他设置项隔开。
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (previewImageUri == null) {
                val selectedArtwork = LiquidGlassPreviewArtwork.entries[
                    previewArtworkPagerState.currentPage.coerceIn(
                        0,
                        LiquidGlassPreviewArtwork.entries.lastIndex,
                    )
                ]
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LiquidGlassPreviewArtwork.entries.forEachIndexed { index, _ ->
                        val selected = index == previewArtworkPagerState.currentPage
                        Box(
                            modifier = Modifier
                                .width(if (selected) 16.dp else 6.dp)
                                .height(6.dp)
                                .clip(CircleShape)
                                .background(
                                    if (selected) {
                                        AppContentColors.accent()
                                    } else {
                                        AppContentColors.secondaryText().copy(alpha = 0.32f)
                                    }
                                )
                        )
                        if (index != LiquidGlassPreviewArtwork.entries.lastIndex) {
                            Spacer(modifier = Modifier.width(5.dp))
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    AppText(
                        text = stringResource(R.string.w16b_lg_art_swipe_fmt, selectedArtwork.label),
                        style = MaterialTheme.typography.labelSmall,
                        color = AppContentColors.secondaryText(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            } else {
                AppText(
                    text = "$modeLabel · $percentage%",
                    style = MaterialTheme.typography.labelMedium,
                    color = AppContentColors.link(),
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.weight(1f),
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppTextButton(onClick = onPickPreviewImage) {
                    Icon(rememberSettingsVector(R.drawable.ph_images_24, R.drawable.ms_photo_library_24), contentDescription = null)
                    Spacer(modifier = Modifier.width(4.dp))
                    AppText(
                        text = if (previewImageUri == null) {
                            localizedString(R.string.w16b_lg_pick_photo, "选择相册图片")
                        } else {
                            localizedString(R.string.w11_change_image, "更换图片")
                        },
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                if (previewImageUri != null) {
                    AppTextButton(onClick = onResetPreviewImage) {
                        Icon(rememberSettingsVector(R.drawable.ph_arrow_u_down_left_24, R.drawable.ms_restore_24), contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        AppText(
                            text = stringResource(R.string.w9v_reset_default),
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LiquidGlassCoreTuningCard(
    previewProgress: Float,
    modeLabel: String,
    percentage: Int,
    advancedSettings: LiquidGlassAdvancedSettings,
    presetSliderValue: Float,
    alwaysShowAdvanced: Boolean,
    advancedSettingsExpanded: Boolean,
    onProgressChange: (Float) -> Unit,
    onProgressFinished: () -> Unit,
    onPresetSelected: (LiquidGlassAdvancedPreset) -> Unit,
    onPresetSliderChange: (Float) -> Unit,
    onPresetSliderFinished: () -> Unit,
    onToggleAdvancedExpanded: () -> Unit,
    onAdvancedSettingsChange: (LiquidGlassAdvancedSettings) -> Unit,
    onAdvancedSettingsFinished: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 1. 质感主滑块（通透 <-> 磨砂）：紧贴预览舞台下方，一伸手即可实时微调。
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppText(
                text = localizedString(R.string.w16b_lg_texture_title, "液态玻璃质感"),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
            )
            AppText(
                text = "$modeLabel · $percentage%",
                style = MaterialTheme.typography.labelMedium,
                color = AppContentColors.link(),
                maxLines = 1,
                softWrap = false,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppText(
                text = localizedString(R.string.w16a_glass_clear, "通透"),
                style = MaterialTheme.typography.labelSmall,
                color = AppContentColors.secondaryText(),
            )
            AppSlider(
                value = previewProgress,
                onValueChange = onProgressChange,
                onValueChangeFinished = onProgressFinished,
                valueRange = 0f..1f,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 8.dp)
                    .semantics {
                        contentDescription = localizedString(R.string.w16b_lg_texture_title, "液态玻璃质感")
                        stateDescription = "$modeLabel，$percentage%"
                    },
            )
            AppText(
                text = localizedString(R.string.w16a_glass_frosted, "磨砂"),
                style = MaterialTheme.typography.labelSmall,
                color = AppContentColors.secondaryText(),
            )
        }

        AppPreferenceDivider()

        // 2. 效果预设：直观一键芯片切换，非经典磨砂保留连续过渡滑块。
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppText(
                text = localizedString(R.string.w16b_lg_effect_presets, "效果预设"),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
            )
            if (advancedSettings.preset == LiquidGlassAdvancedPreset.CUSTOM) {
                AppText(
                    text = stringResource(R.string.w16b_lg_custom_pct_fmt, (presetSliderValue * 100f).roundToInt()),
                    style = MaterialTheme.typography.labelMedium,
                    color = AppContentColors.link(),
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            LiquidGlassAdvancedPreset.entries
                .filter { it != LiquidGlassAdvancedPreset.CUSTOM }
                .forEach { preset ->
                    AppFilterChip(
                        selected = advancedSettings.preset == preset,
                        onClick = { onPresetSelected(preset) },
                        label = {
                            AppText(
                                text = preset.label,
                                maxLines = 1,
                                softWrap = false,
                            )
                        },
                    )
                }
        }

        // 经典磨砂是独立配方，不伪装成清晰到棱镜插值轴上的某个百分比。
        if (advancedSettings.preset != LiquidGlassAdvancedPreset.CLASSIC_FROSTED) {
            val presetSliderDesc = stringResource(R.string.w16b_lg_effect_presets_dlg)
            val presetSliderState = if (advancedSettings.preset == LiquidGlassAdvancedPreset.CUSTOM) {
                stringResource(R.string.w16b_lg_custom_pct_fmt, (presetSliderValue * 100f).roundToInt())
            } else {
                advancedSettings.preset.label
            }
            AppSlider(
                value = presetSliderValue,
                onValueChange = onPresetSliderChange,
                onValueChangeFinished = onPresetSliderFinished,
                valueRange = 0f..1f,
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics {
                        contentDescription = presetSliderDesc
                        stateDescription = presetSliderState
                    },
            )
            Row(modifier = Modifier.fillMaxWidth()) {
                LIQUID_GLASS_PRESET_SLIDER_ANCHORS.forEach { preset ->
                    AppText(
                        text = preset.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (preset == advancedSettings.preset) {
                            FontWeight.SemiBold
                        } else {
                            FontWeight.Normal
                        },
                        color = if (preset == advancedSettings.preset) {
                            AppContentColors.accent()
                        } else {
                            AppContentColors.secondaryText()
                        },
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
        AppText(
            text = when (advancedSettings.preset) {
                LiquidGlassAdvancedPreset.READABLE -> localizedString(R.string.w16b_lg_pres_clear_desc, "清晰：通透玻璃质感并保留折射和彩光，选中时同时切换到通透端材质")
                LiquidGlassAdvancedPreset.BALANCED -> localizedString(R.string.w16b_lg_pres_bal_desc, "均衡：兼顾通透感、可读性和运行性能，选中时同时回到中点推荐材质")
                LiquidGlassAdvancedPreset.PRISM -> localizedString(R.string.w16b_lg_pres_prism_desc, "棱镜：加强边缘彩光和折射，效果更醒目")
                LiquidGlassAdvancedPreset.CLASSIC_FROSTED -> localizedString(R.string.w16b_lg_pres_frost_desc, "经典磨砂：均匀重模糊背景并加厚奶感底色，无折射和彩光；下方滑块调节模糊强度")
                LiquidGlassAdvancedPreset.CUSTOM -> localizedString(R.string.w16b_lg_pres_custom_desc, "自定：已使用下方的高级参数")
            },
            style = MaterialTheme.typography.bodySmall,
            color = AppContentColors.secondaryText(),
        )

        // 3. 高级参数折叠入口
        if (!alwaysShowAdvanced) {
            AppPreferenceDivider()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(role = Role.Button, onClick = onToggleAdvancedExpanded)
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        rememberSettingsVector(R.drawable.ph_sliders_24, R.drawable.ms_tune_24),
                        contentDescription = null,
                        tint = AppContentColors.accent(),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    AppText(
                        text = if (advancedSettingsExpanded) {
                            stringResource(R.string.w16b_lg_collapse_adv)
                        } else {
                            stringResource(R.string.w16b_lg_expand_adv)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = AppContentColors.accent(),
                    )
                }
            }
        }
        AnimatedVisibility(
            visible = alwaysShowAdvanced || advancedSettingsExpanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            LiquidGlassAdvancedSlidersSection(
                advancedSettings = advancedSettings,
                onAdvancedSettingsChange = onAdvancedSettingsChange,
                onAdvancedSettingsFinished = onAdvancedSettingsFinished,
            )
        }
    }
}

@Composable
private fun LiquidGlassAdvancedSlidersSection(
    advancedSettings: LiquidGlassAdvancedSettings,
    onAdvancedSettingsChange: (LiquidGlassAdvancedSettings) -> Unit,
    onAdvancedSettingsFinished: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        LiquidGlassAdvancedSlider(
            settingId = "glass.progressive_blur_radius",
            title = settingItemTitle("glass.progressive_blur_radius"),
            description = stringResource(R.string.w16b_lg_top_blur_hint),
            value = advancedSettings.progressiveBlurRadius,
            valueText = if (advancedSettings.progressiveBlurRadius <= 0.001f) {
                stringResource(R.string.w15_off)
            } else {
                "${(advancedSettings.progressiveBlurRadius * 100f).roundToInt()}%"
            },
            onValueChange = { value ->
                onAdvancedSettingsChange(
                    advancedSettings.copy(
                        preset = LiquidGlassAdvancedPreset.CUSTOM,
                        progressiveBlurRadius = value,
                    )
                )
            },
            onValueChangeFinished = onAdvancedSettingsFinished,
        )
        LiquidGlassAdvancedSlider(
            settingId = "glass.progressive_blur_extent",
            title = settingItemTitle("glass.progressive_blur_extent"),
            description = stringResource(R.string.w16b_lg_top_cov_hint),
            value = advancedSettings.progressiveBlurExtent,
            onValueChange = { value ->
                onAdvancedSettingsChange(
                    advancedSettings.copy(
                        preset = LiquidGlassAdvancedPreset.CUSTOM,
                        progressiveBlurExtent = value,
                    )
                )
            },
            onValueChangeFinished = onAdvancedSettingsFinished,
        )
        LiquidGlassAdvancedSlider(
            settingId = "glass.progressive_blur_curve",
            title = settingItemTitle("glass.progressive_blur_curve"),
            description = stringResource(R.string.w16b_lg_trans_hint),
            value = advancedSettings.progressiveBlurCurve,
            onValueChange = { value ->
                onAdvancedSettingsChange(
                    advancedSettings.copy(
                        preset = LiquidGlassAdvancedPreset.CUSTOM,
                        progressiveBlurCurve = value,
                    )
                )
            },
            onValueChangeFinished = onAdvancedSettingsFinished,
        )
        LiquidGlassAdvancedSlider(
            settingId = "glass.content_readability",
            title = settingItemTitle("glass.content_readability"),
            description = stringResource(R.string.w16b_lg_contrast_hint),
            value = advancedSettings.contentReadability,
            onValueChange = { value ->
                onAdvancedSettingsChange(
                    advancedSettings.copy(
                        preset = LiquidGlassAdvancedPreset.CUSTOM,
                        contentReadability = value,
                    )
                )
            },
            onValueChangeFinished = onAdvancedSettingsFinished,
        )
        LiquidGlassAdvancedSlider(
            settingId = "glass.chromatic_aberration",
            title = settingItemTitle("glass.chromatic_aberration"),
            description = stringResource(R.string.w16b_lg_edge_hint),
            value = advancedSettings.chromaticAberration,
            onValueChange = { value ->
                onAdvancedSettingsChange(
                    advancedSettings.copy(
                        preset = LiquidGlassAdvancedPreset.CUSTOM,
                        chromaticAberration = value,
                    )
                )
            },
            onValueChangeFinished = onAdvancedSettingsFinished,
        )
        LiquidGlassAdvancedToggle(
            settingId = "glass.full_edge_drag_dispersion",
            title = settingItemTitle("glass.full_edge_drag_dispersion"),
            description = stringResource(R.string.w16b_lg_full_edge_drag_dispersion_hint),
            checked = advancedSettings.fullEdgeDragDispersion,
            onCheckedChange = { enabled ->
                onAdvancedSettingsChange(
                    advancedSettings.copy(fullEdgeDragDispersion = enabled)
                )
                onAdvancedSettingsFinished()
            },
        )
        LiquidGlassAdvancedSlider(
            settingId = "glass.content_distortion",
            title = settingItemTitle("glass.content_distortion"),
            description = stringResource(R.string.w16b_lg_deform_hint),
            value = advancedSettings.contentDistortion,
            valueText = if (advancedSettings.contentDistortion <= 0.001f) {
                stringResource(R.string.w15_off)
            } else {
                "${(advancedSettings.contentDistortion * 100f).roundToInt()}%"
            },
            onValueChange = { value ->
                onAdvancedSettingsChange(
                    advancedSettings.copy(
                        preset = LiquidGlassAdvancedPreset.CUSTOM,
                        contentDistortion = value,
                    )
                )
            },
            onValueChangeFinished = onAdvancedSettingsFinished,
        )
        AppTextButton(
            onClick = {
                onAdvancedSettingsChange(
                    advancedSettings.copy(
                        preset = LiquidGlassAdvancedPreset.CUSTOM,
                        contentDistortion = 0f,
                    )
                )
                onAdvancedSettingsFinished()
            },
            enabled = advancedSettings.contentDistortion > 0.001f,
        ) {
            Icon(rememberSettingsVector(R.drawable.ph_arrow_u_down_left_24, R.drawable.ms_restore_24), contentDescription = null)
            Spacer(modifier = Modifier.width(6.dp))
            AppText(stringResource(R.string.w16b_lg_disable_deform))
        }
    }
}

@Composable
private fun LiquidGlassAppearanceAndMotionCard(
    readabilityMode: LiquidGlassReadabilityMode,
    dockMotionStyle: GlassMotionStyle,
    popupMotionStyle: GlassMotionStyle,
    popupPalette: GlassPopupPalette,
    onReadabilityModeChanged: (LiquidGlassReadabilityMode) -> Unit,
    onDockMotionStyleChanged: (GlassMotionStyle) -> Unit,
    onPopupMotionStyleChanged: (GlassMotionStyle) -> Unit,
    onPopupPaletteChanged: (GlassPopupPalette) -> Unit,
    behaviorPreferencesContent: (@Composable () -> Unit)?,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AppText(
                text = localizedString(R.string.w16b_lg_icon_text_clr, "图标与文字颜色"),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
            )
            AppSegmentedControl(
                options = remember {
                    listOf(
                        com.android.purebilibili.core.ui.components.AppSegmentOption(
                            LiquidGlassReadabilityMode.STABLE,
                            localizedString(R.string.w16b_lg_fixed_theme_clr, "固定主题色"),
                        ),
                        com.android.purebilibili.core.ui.components.AppSegmentOption(
                            LiquidGlassReadabilityMode.ADAPTIVE,
                            localizedString(R.string.w16b_lg_adapt_bg_clr, "随背景调整"),
                        ),
                    )
                },
                selectedValue = readabilityMode,
                onSelectionChange = onReadabilityModeChanged,
                modifier = Modifier.fillMaxWidth(),
            )
            AppText(
                text = if (readabilityMode == LiquidGlassReadabilityMode.STABLE) {
                    stringResource(R.string.w16b_lg_clr_theme_hint)
                } else {
                    stringResource(R.string.w16b_lg_clr_adapt_hint)
                },
                style = MaterialTheme.typography.bodySmall,
                color = AppContentColors.secondaryText(),
            )
        }
        if (behaviorPreferencesContent != null) {
            AppPreferenceDivider()
            behaviorPreferencesContent()
        }
        AppPreferenceDivider()
        SettingsItemAnchor("glass.dock_motion_style") {
            AppSingleChoicePreference(
                title = settingItemTitle("glass.dock_motion_style"),
                subtitle = stringResource(R.string.w16b_lg_dock_motion_sub),
                selectedValue = dockMotionStyle,
                options = remember { GlassMotionStyle.entries.map { AppChoiceOption(it, it.label) } },
                onValueChange = onDockMotionStyleChanged,
            )
        }
        AppPreferenceDivider()
        SettingsItemAnchor("glass.popup_motion_style") {
            AppSingleChoicePreference(
                title = settingItemTitle("glass.popup_motion_style"),
                subtitle = stringResource(R.string.w16b_lg_popup_motion_sub),
                selectedValue = popupMotionStyle,
                options = remember { GlassMotionStyle.entries.map { AppChoiceOption(it, it.label) } },
                onValueChange = onPopupMotionStyleChanged,
            )
        }
        AppPreferenceDivider()
        SettingsItemAnchor("glass.popup_palette") {
            AppSingleChoicePreference(
                title = settingItemTitle("glass.popup_palette"),
                subtitle = stringResource(R.string.w16b_lg_popup_palette_sub),
                selectedValue = popupPalette,
                options = remember { GlassPopupPalette.entries.map { AppChoiceOption(it, it.label) } },
                onValueChange = onPopupPaletteChanged,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LiquidGlassPresetsAndShareCard(
    isImportingSettings: Boolean,
    onImportSettings: () -> Unit,
    onShareSettings: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        LiquidGlassSavedPresets(modifier = Modifier.fillMaxWidth())
        AppPreferenceDivider()
        AppText(
            text = localizedString(R.string.w16b_lg_import_share, "导入与分享"),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
        )
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            AppTextButton(
                onClick = onImportSettings,
                enabled = !isImportingSettings,
            ) {
                Icon(rememberSettingsVector(R.drawable.ph_file_arrow_down_24, R.drawable.ms_file_download_24), contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                AppText(
                    text = if (isImportingSettings) stringResource(R.string.w16b_reading_status) else stringResource(R.string.w16b_lg_import_others),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            AppTextButton(
                onClick = onShareSettings,
                enabled = !isImportingSettings,
            ) {
                Icon(rememberSettingsVector(R.drawable.ph_share_network_24, R.drawable.ms_share_24), contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                AppText(
                    text = localizedString(R.string.w16b_lg_share_mine, "分享我的设置"),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        AppText(
            text = localizedString(R.string.w16b_lg_import_hint, "导入前会先确认，只替换液态玻璃参数；分享文件不包含预览图片和其他设置。"),
            style = MaterialTheme.typography.bodySmall,
            color = AppContentColors.secondaryText(),
        )
    }
}

private const val LIQUID_GLASS_PRESET_BALANCED_POSITION = 0.5f
private const val LIQUID_GLASS_PRESET_ANCHOR_EPSILON = 0.001f
private val LIQUID_GLASS_PRESET_SLIDER_ANCHORS = listOf(
    LiquidGlassAdvancedPreset.READABLE,
    LiquidGlassAdvancedPreset.BALANCED,
    LiquidGlassAdvancedPreset.PRISM,
)

internal fun resolveLiquidGlassPresetSliderSettings(
    value: Float,
): LiquidGlassAdvancedSettings {
    val position = value.coerceIn(0f, 1f)
    val readable = resolveLiquidGlassAdvancedPreset(LiquidGlassAdvancedPreset.READABLE)
    val balanced = resolveLiquidGlassAdvancedPreset(LiquidGlassAdvancedPreset.BALANCED)
    val prism = resolveLiquidGlassAdvancedPreset(LiquidGlassAdvancedPreset.PRISM)
    val (start, end, fraction) = if (position <= LIQUID_GLASS_PRESET_BALANCED_POSITION) {
        Triple(readable, balanced, position / LIQUID_GLASS_PRESET_BALANCED_POSITION)
    } else {
        Triple(
            balanced,
            prism,
            (position - LIQUID_GLASS_PRESET_BALANCED_POSITION) /
                LIQUID_GLASS_PRESET_BALANCED_POSITION,
        )
    }
    val preset = when {
        position <= LIQUID_GLASS_PRESET_ANCHOR_EPSILON ->
            LiquidGlassAdvancedPreset.READABLE
        abs(position - LIQUID_GLASS_PRESET_BALANCED_POSITION) <=
            LIQUID_GLASS_PRESET_ANCHOR_EPSILON -> LiquidGlassAdvancedPreset.BALANCED
        position >= 1f - LIQUID_GLASS_PRESET_ANCHOR_EPSILON ->
            LiquidGlassAdvancedPreset.PRISM
        else -> LiquidGlassAdvancedPreset.CUSTOM
    }
    return LiquidGlassAdvancedSettings(
        preset = preset,
        progressiveBlurRadius = lerpLiquidGlassPresetValue(
            start.progressiveBlurRadius,
            end.progressiveBlurRadius,
            fraction,
        ),
        progressiveBlurExtent = lerpLiquidGlassPresetValue(
            start.progressiveBlurExtent,
            end.progressiveBlurExtent,
            fraction,
        ),
        progressiveBlurCurve = lerpLiquidGlassPresetValue(
            start.progressiveBlurCurve,
            end.progressiveBlurCurve,
            fraction,
        ),
        contentReadability = lerpLiquidGlassPresetValue(
            start.contentReadability,
            end.contentReadability,
            fraction,
        ),
        chromaticAberration = lerpLiquidGlassPresetValue(
            start.chromaticAberration,
            end.chromaticAberration,
            fraction,
        ),
        contentDistortion = lerpLiquidGlassPresetValue(
            start.contentDistortion,
            end.contentDistortion,
            fraction,
        ),
    )
}

internal fun liquidGlassPresetSliderValue(settings: LiquidGlassAdvancedSettings): Float =
    when (settings.preset) {
        LiquidGlassAdvancedPreset.CLASSIC_FROSTED -> 0f
        LiquidGlassAdvancedPreset.READABLE -> 0f
        LiquidGlassAdvancedPreset.BALANCED -> LIQUID_GLASS_PRESET_BALANCED_POSITION
        LiquidGlassAdvancedPreset.PRISM -> 1f
        LiquidGlassAdvancedPreset.CUSTOM -> {
            val readable = resolveLiquidGlassAdvancedPreset(LiquidGlassAdvancedPreset.READABLE)
            val balanced = resolveLiquidGlassAdvancedPreset(LiquidGlassAdvancedPreset.BALANCED)
            val prism = resolveLiquidGlassAdvancedPreset(LiquidGlassAdvancedPreset.PRISM)
            val readableToBalanced = projectLiquidGlassSettingsOntoPresetSegment(
                settings = settings,
                start = readable,
                end = balanced,
            )
            val balancedToPrism = projectLiquidGlassSettingsOntoPresetSegment(
                settings = settings,
                start = balanced,
                end = prism,
            )
            if (readableToBalanced.second <= balancedToPrism.second) {
                readableToBalanced.first * LIQUID_GLASS_PRESET_BALANCED_POSITION
            } else {
                LIQUID_GLASS_PRESET_BALANCED_POSITION +
                    balancedToPrism.first * LIQUID_GLASS_PRESET_BALANCED_POSITION
            }
        }
    }

/** Returns the nearest fraction on a preset segment and its squared six-parameter distance. */
private fun projectLiquidGlassSettingsOntoPresetSegment(
    settings: LiquidGlassAdvancedSettings,
    start: LiquidGlassAdvancedSettings,
    end: LiquidGlassAdvancedSettings,
): Pair<Float, Float> {
    val value = settings.asLiquidGlassPresetVector()
    val startVector = start.asLiquidGlassPresetVector()
    val endVector = end.asLiquidGlassPresetVector()
    var dot = 0f
    var lengthSquared = 0f
    for (index in value.indices) {
        val direction = endVector[index] - startVector[index]
        dot += (value[index] - startVector[index]) * direction
        lengthSquared += direction * direction
    }
    val fraction = if (lengthSquared > 0f) (dot / lengthSquared).coerceIn(0f, 1f) else 0f
    var distanceSquared = 0f
    for (index in value.indices) {
        val projected = startVector[index] + (endVector[index] - startVector[index]) * fraction
        val delta = value[index] - projected
        distanceSquared += delta * delta
    }
    return fraction to distanceSquared
}

private fun LiquidGlassAdvancedSettings.asLiquidGlassPresetVector(): FloatArray = floatArrayOf(
    progressiveBlurRadius,
    progressiveBlurExtent,
    progressiveBlurCurve,
    contentReadability,
    chromaticAberration,
    contentDistortion,
)

private fun lerpLiquidGlassPresetValue(start: Float, end: Float, fraction: Float): Float =
    start + (end - start) * fraction.coerceIn(0f, 1f)

private enum class LiquidGlassPreviewArtwork(
    private val defaultLabel: String,
    val labelRes: Int,
    val drawableResId: Int,
) {
    SKY(
        defaultLabel = "蓝天白云",
        labelRes = R.string.w16b_lg_art_sky,
        drawableResId = R.drawable.liquid_glass_preview_sky,
    ),
    PRISMATIC_GLASS(
        defaultLabel = "彩色玻璃",
        labelRes = R.string.w16b_lg_art_prism,
        drawableResId = R.drawable.liquid_glass_preview_prismatic,
    );

    val label: String get() = localizedString(labelRes, defaultLabel)
}

@Composable
internal fun GlassSamplePreview(adjustable: Boolean) {
    val home = rememberSettingsHomeConfiguration()
    val navigation = rememberSettingsNavigationConfiguration()
    val items = remember(navigation.orderedVisibleTabIds, home.isBottomBarSearchEnabled, home.bottomBarSearchLayoutMode) {
        com.android.purebilibili.feature.home.components.resolveBottomBarVisibleItemsForSearchMode(
            visibleItems = com.android.purebilibili.navigation.resolveVisibleBottomBarItems(navigation.orderedVisibleTabIds),
            bottomBarSearchEnabled = home.isBottomBarSearchEnabled,
            searchLayoutMode = home.bottomBarSearchLayoutMode,
        )
    }
    val pager = rememberPagerState(pageCount = { LiquidGlassPreviewArtwork.entries.size })
    var progress by rememberSaveable(home.liquidGlassProgress) { mutableFloatStateOf(home.liquidGlassProgress) }
    if (adjustable) {
        val label = stringResource(R.string.glass_sample_strength)
        AppText("$label  ${(progress * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium)
        AppSlider(
            value = progress,
            onValueChange = { progress = it },
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = label },
        )
    }
    val allowed = LocalProgressiveBackdropExposed.current &&
        !com.android.purebilibili.core.ui.blur.LocalAppLowBlurBudgetForced.current.value
    if (allowed) {
        LiquidGlassHomeSample(
            progress = progress,
            previewImageUri = null,
            previewArtworkPagerState = pager,
            advancedSettings = home.liquidGlassAdvancedSettings,
            readabilityMode = home.liquidGlassReadabilityMode,
            bottomBarItems = items,
            bottomBarSearchEnabled = home.isBottomBarSearchEnabled,
            modifier = Modifier.fillMaxWidth().height(248.dp),
        )
    } else {
        AppText(stringResource(R.string.settings_preview_paused))
    }
}

@Composable
private fun LiquidGlassHomeSample(
    progress: Float,
    previewImageUri: String?,
    previewArtworkPagerState: PagerState,
    advancedSettings: LiquidGlassAdvancedSettings,
    readabilityMode: LiquidGlassReadabilityMode,
    bottomBarItems: List<BottomNavItem>,
    bottomBarSearchEnabled: Boolean,
    previewHeight: Dp = 224.dp,
    modifier: Modifier = Modifier,
) {
    // 调整控件仍在视口时，预览图可以已经滚出同一个列表项。
    var previewInViewport by remember { mutableStateOf(true) }
    val backdropSource = rememberChromeBackdropSource(
        progressiveTopBlur = true,
        recordingEnabled = previewInViewport && LocalProgressiveBackdropExposed.current &&
            !com.android.purebilibili.core.ui.blur.LocalAppLowBlurBudgetForced.current.value,
    )
    val backdrop = backdropSource.backdrop
    val tuning = remember(progress, advancedSettings, readabilityMode) {
        resolveLiquidGlassTuning(progress, advancedSettings, readabilityMode)
    }
    val sampleShape = RoundedCornerShape(24.dp).withGlassCorners()
    val glassColor = MaterialTheme.colorScheme.surfaceContainer
    val contentColor = AppContentColors.primaryText()
    val adaptiveReadabilityEnabled = readabilityMode == LiquidGlassReadabilityMode.ADAPTIVE
    val topReadabilityState = rememberLiquidGlassAdaptiveReadabilityState(
        enabled = adaptiveReadabilityEnabled,
        samplingAllowed = previewInViewport,
    )
    val bottomReadabilityState = rememberLiquidGlassAdaptiveReadabilityState(
        enabled = adaptiveReadabilityEnabled,
        samplingAllowed = previewInViewport,
    )
    val topContentColor = rememberLiquidGlassAdaptiveContentColor(
        stableColor = contentColor,
        state = topReadabilityState,
        enabled = adaptiveReadabilityEnabled,
    )
    val bottomContentColor = rememberLiquidGlassAdaptiveContentColor(
        stableColor = contentColor,
        state = bottomReadabilityState,
        enabled = adaptiveReadabilityEnabled,
    )
    val density = LocalDensity.current
    val previewPanLimitPx = remember(density) { with(density) { 280.dp.toPx() } }
    val sliderFollowRangePx = remember(density) { with(density) { 80.dp.toPx() } }
    val previewArtwork = LiquidGlassPreviewArtwork.entries[
        previewArtworkPagerState.currentPage.coerceIn(
            0,
            LiquidGlassPreviewArtwork.entries.lastIndex,
        )
    ]
    var customImageFailed by remember(previewImageUri) { mutableStateOf(false) }
    var previewPanOffsetPx by remember(previewImageUri, previewArtwork) {
        mutableFloatStateOf(0f)
    }
    val previewBottomBarItems = remember(bottomBarItems) {
        bottomBarItems.ifEmpty { listOf(BottomNavItem.HOME) }
    }
    var previewSelectedBottomBarIndex by remember(previewBottomBarItems) {
        mutableIntStateOf(
            previewBottomBarItems.indexOf(BottomNavItem.HOME).takeIf { it >= 0 } ?: 0
        )
    }
    val previewSearchHeight = 40.dp

    Box(
        modifier = modifier
            .height(previewHeight)
            .onVisibilityChanged(minFractionVisible = 0f) { previewInViewport = it }
            .clip(sampleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .pointerInput(previewImageUri, previewArtwork, previewPanLimitPx) {
                detectVerticalDragGestures { change, dragAmount ->
                    change.consume()
                    previewPanOffsetPx = (previewPanOffsetPx + dragAmount)
                        .coerceIn(-previewPanLimitPx, previewPanLimitPx)
                }
            }
            .semantics {
                val panPercentage =
                    (previewPanOffsetPx / previewPanLimitPx * 100f).roundToInt()
                if (previewImageUri == null || customImageFailed) {
                    contentDescription = localizedString(R.string.w16b_a11y_lg_prev_swipe, "首页效果预览，可左右切换、上下拖动图片")
                    stateDescription = localizedString(R.string.w16b_a11y_lg_art_pos_fmt, "${previewArtwork.label}，图片位置 $panPercentage%", previewArtwork.label, panPercentage)
                } else {
                    contentDescription = localizedString(R.string.w16b_a11y_lg_prev_drag, "首页效果预览，可上下拖动图片")
                    stateDescription = localizedString(R.string.w16b_a11y_lg_photo_pos_fmt, "相册图片，图片位置 $panPercentage%", panPercentage)
                }
            },
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(backdropSource.modifier)
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth()
                    .requiredHeight(920.dp)
                    .graphicsLayer {
                        val sliderFollowOffset = (progress - 0.5f) * sliderFollowRangePx
                        translationY = (previewPanOffsetPx + sliderFollowOffset)
                            .coerceIn(-previewPanLimitPx, previewPanLimitPx)
                    }
            ) {
                if (previewImageUri != null && !customImageFailed) {
                    PageAwareAsyncImage(
                        model = previewImageUri,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                        onError = { customImageFailed = true },
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.08f))
                    )
                } else {
                    HorizontalPager(
                        state = previewArtworkPagerState,
                        key = { page -> LiquidGlassPreviewArtwork.entries[page].name },
                        modifier = Modifier.fillMaxSize(),
                    ) { page ->
                        Box(modifier = Modifier.fillMaxSize()) {
                            PageAwareAsyncImage(
                                model = LiquidGlassPreviewArtwork.entries[page].drawableResId,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                            LiquidGlassOpenSourceAcknowledgements(
                                modifier = Modifier.align(Alignment.Center),
                            )
                        }
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(132.dp)
                .biliPaiProgressiveTopBlur(
                    backdrop = backdrop,
                    enabled = true,
                    shape = androidx.compose.ui.graphics.RectangleShape,
                    blurRadiusDp = tuning.progressiveBlurRadius,
                    gradient = ProgressiveBlur.Top.copy(
                        startFraction = tuning.progressiveBlurStartFraction,
                        endFraction = tuning.progressiveBlurEndFraction,
                        curve = tuning.progressiveBlurCurve,
                    ),
                )
        )

        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 10.dp, start = 12.dp, end = 12.dp)
                .fillMaxWidth()
                .height(previewSearchHeight)
                .trackLiquidGlassAdaptiveReadability(
                    state = topReadabilityState,
                    enabled = adaptiveReadabilityEnabled,
                )
                .biliPaiFloatingDockShell(
                    backdrop = backdrop,
                    containerColor = glassColor,
                    pressProgress = 0f,
                    shape = GlassCapsuleShape,
                    drawLens = true,
                    lensIntensity = resolveFloatingDockGeometryScale(
                        previewSearchHeight.value
                    ),
                    liquidGlassTuning = tuning,
                )
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(rememberSettingsVector(R.drawable.ph_magnifying_glass_24, R.drawable.ms_search_24), contentDescription = null, tint = topContentColor)
            Spacer(modifier = Modifier.width(8.dp))
            AppText(
                text = localizedString(R.string.w16b_lg_prev_srch_hint, "搜索感兴趣的视频"),
                style = MaterialTheme.typography.bodySmall,
                color = topContentColor.copy(alpha = 0.8f),
            )
        }

        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(start = 12.dp, end = 12.dp, bottom = 10.dp)
                .trackLiquidGlassAdaptiveReadability(
                    state = bottomReadabilityState,
                    enabled = adaptiveReadabilityEnabled,
                ),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FloatingBottomBar(
                selectedIndex = { previewSelectedBottomBarIndex },
                onSelected = { previewSelectedBottomBarIndex = it },
                onReselected = {},
                backdrop = backdrop,
                tabsCount = previewBottomBarItems.size,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
                mode = FloatingBottomBarMode.LiquidGlass,
                contentHorizontalPadding = com.android.purebilibili.core.ui.resolveLiquidGlassIndicatorHorizontalInsetDp(
                    requestedInsetDp = 4f,
                    liquidGlassEnabled = true,
                ).dp,
                colors = FloatingBottomBarColors(
                    containerColor = glassColor,
                    indicatorColor = AppContentColors.accent(),
                    contentColor = bottomContentColor,
                    activeContentColor = AppContentColors.accent(),
                ),
                shellHeight = 48.dp,
                indicatorHeight = 44.dp,
                liquidGlassTuning = tuning,
            ) {
                previewBottomBarItems.forEachIndexed { index, item ->
                    FloatingBottomBarItem(
                        onClick = { previewSelectedBottomBarIndex = index },
                        selected = index == previewSelectedBottomBarIndex,
                        itemIndex = index,
                    ) {
                        Icon(
                            imageVector = resolveMaterialBottomBarIcon(
                                item = item,
                                selected = index == previewSelectedBottomBarIndex,
                            ),
                            contentDescription = item.label,
                            tint = if (index == previewSelectedBottomBarIndex) {
                                AppContentColors.accent()
                            } else {
                                bottomContentColor
                            },
                        )
                    }
                }
            }
            if (bottomBarSearchEnabled) {
                Spacer(modifier = Modifier.width(8.dp))
                Row(
                    modifier = Modifier
                        .width(48.dp)
                        .height(48.dp)
                        .biliPaiFloatingDockShell(
                            backdrop = backdrop,
                            containerColor = glassColor,
                            pressProgress = 0f,
                            shape = GlassCapsuleShape,
                            liquidGlassTuning = tuning,
                        )
                        .padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = rememberSettingsVector(R.drawable.ph_magnifying_glass_24, R.drawable.ms_search_24),
                        contentDescription = localizedString(R.string.w16b_lg_prev_bar_search, "底栏搜索"),
                        tint = bottomContentColor,
                    )
                }
            }
        }
    }
}

@Composable
private fun LiquidGlassOpenSourceAcknowledgements(
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth(0.82f)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        AppText(
            text = localizedString(R.string.w16b_lg_prev_sample_title, "感谢开源社区"),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
            textAlign = TextAlign.Center,
        )
        AppText(
            text = "Kotlin · Jetpack Compose · Miuix\n" +
                "AndroidX Media3 · Coil · kotlinx.serialization",
            style = MaterialTheme.typography.labelMedium,
            color = Color.White.copy(alpha = 0.92f),
            textAlign = TextAlign.Center,
        )
        AppText(
            text = localizedString(R.string.w16b_lg_prev_sample_sub, "以及每一位开源贡献者"),
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.76f),
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun LiquidGlassAdvancedSlider(
    settingId: String,
    title: String,
    description: String,
    value: Float,
    valueText: String = "${(value * 100f).roundToInt()}%",
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
) {
    SettingsItemAnchor(settingId) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                AppText(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                )
                AppText(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText(),
                )
            }
            AppText(
                text = valueText,
                style = MaterialTheme.typography.labelMedium,
                color = AppContentColors.link(),
            )
        }
        AppSlider(
            value = value,
            onValueChange = { onValueChange(it.coerceIn(0f, 1f)) },
            onValueChangeFinished = onValueChangeFinished,
            valueRange = 0f..1f,
            modifier = Modifier
                .fillMaxWidth()
                .semantics {
                    contentDescription = title
                    stateDescription = valueText
                },
        )
    }
}
}

@Composable
private fun LiquidGlassAdvancedToggle(
    settingId: String,
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    SettingsItemAnchor(settingId) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                AppText(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                )
                AppText(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText(),
                )
            }
            com.android.purebilibili.core.ui.components.AppSwitch(
                checked = checked,
                onCheckedChange = onCheckedChange,
            )
        }
    }
}
