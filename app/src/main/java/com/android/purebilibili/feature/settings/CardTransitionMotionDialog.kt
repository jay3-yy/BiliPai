package com.android.purebilibili.feature.settings

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.annotation.StringRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.runtime.mutableFloatStateOf
import com.android.purebilibili.core.ui.rememberDecorativeAnimationGate
import com.android.purebilibili.core.ui.transition.cardMotionInnerScale
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import com.android.purebilibili.core.store.CardBezier
import com.android.purebilibili.core.ui.transition.CardMotionTiming
import com.android.purebilibili.core.ui.transition.LocalVideoTransitionAdaptiveInfo
import com.android.purebilibili.core.ui.transition.VideoSharedTransitionSpeedSettings
import com.android.purebilibili.core.ui.transition.resolveVideoSharedTransitionDurationMillis
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.R
import com.android.purebilibili.core.store.CardTransitionBlurRhythm
import com.android.purebilibili.core.store.CardTransitionCurve
import com.android.purebilibili.core.store.CardTransitionMotionConfig
import com.android.purebilibili.core.store.CardTransitionMotionPreset
import com.android.purebilibili.core.store.CardTransitionPresetCodec
import com.android.purebilibili.core.store.SavedCardTransitionPreset
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppDialogAction
import com.android.purebilibili.core.ui.AppStatusPillBus
import com.android.purebilibili.core.ui.LocalComponentMotionEnabled
import com.android.purebilibili.core.ui.LocalSystemReduceMotion
import com.android.purebilibili.core.ui.components.AppChoiceOption
import com.android.purebilibili.core.ui.components.AppOutlinedTextField
import com.android.purebilibili.core.ui.components.AppSingleChoicePreference
import com.android.purebilibili.core.ui.components.AppSingleChoicePresentation
import com.android.purebilibili.core.ui.components.AppSlider
import com.android.purebilibili.core.ui.components.AppSwitch
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.components.appVerticalScroll
import com.android.purebilibili.core.ui.resolveAppContentDialogLayoutPolicy
import com.android.purebilibili.core.ui.transition.VideoHeroMotionTokens
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.UUID
import kotlin.math.hypot
import kotlin.math.roundToInt

internal const val CARD_TRANSITION_MOTION_SETTING_ID = "animation.card_transition_motion"

@StringRes
internal fun cardTransitionMotionPresetLabel(preset: CardTransitionMotionPreset): Int = when (preset) {
    CardTransitionMotionPreset.STANDARD -> R.string.animation_card_transition_motion_preset_standard
    CardTransitionMotionPreset.ELEGANT -> R.string.animation_card_transition_motion_preset_elegant
    CardTransitionMotionPreset.SNAPPY -> R.string.animation_card_transition_motion_preset_snappy
    CardTransitionMotionPreset.FLUID -> R.string.animation_card_transition_motion_preset_fluid
    CardTransitionMotionPreset.LIVELY -> R.string.motion_lively
    CardTransitionMotionPreset.MINIMAL -> R.string.motion_minimal
    CardTransitionMotionPreset.CUSTOM -> R.string.animation_card_transition_motion_preset_custom
}

@StringRes
internal fun cardTransitionMotionPresetDescription(preset: CardTransitionMotionPreset): Int = when (preset) {
    CardTransitionMotionPreset.STANDARD -> R.string.animation_card_transition_motion_preset_standard_desc
    CardTransitionMotionPreset.ELEGANT -> R.string.animation_card_transition_motion_preset_elegant_desc
    CardTransitionMotionPreset.SNAPPY -> R.string.animation_card_transition_motion_preset_snappy_desc
    CardTransitionMotionPreset.FLUID -> R.string.animation_card_transition_motion_preset_fluid_desc
    CardTransitionMotionPreset.LIVELY -> R.string.motion_lively_desc
    CardTransitionMotionPreset.MINIMAL -> R.string.motion_minimal_desc
    CardTransitionMotionPreset.CUSTOM -> R.string.animation_card_transition_motion_preset_custom_desc
}

@StringRes
internal fun cardTransitionCurveLabel(curve: CardTransitionCurve): Int = when (curve) {
    CardTransitionCurve.STANDARD -> R.string.animation_card_transition_motion_curve_standard
    CardTransitionCurve.ELEGANT -> R.string.animation_card_transition_motion_curve_elegant
    CardTransitionCurve.SNAPPY -> R.string.animation_card_transition_motion_curve_snappy
    CardTransitionCurve.FLUID -> R.string.animation_card_transition_motion_curve_fluid
    CardTransitionCurve.LINEAR -> R.string.animation_card_transition_motion_curve_linear
    CardTransitionCurve.CUSTOM_BEZIER -> R.string.animation_card_transition_motion_curve_bezier
}

@StringRes
internal fun cardTransitionBlurRhythmLabel(rhythm: CardTransitionBlurRhythm): Int = when (rhythm) {
    CardTransitionBlurRhythm.FOLLOW_PRESET -> R.string.animation_card_transition_motion_blur_follow
    CardTransitionBlurRhythm.GENTLE -> R.string.animation_card_transition_motion_blur_gentle
    CardTransitionBlurRhythm.TIGHT -> R.string.animation_card_transition_motion_blur_tight
    CardTransitionBlurRhythm.SUBTLE -> R.string.animation_card_transition_motion_blur_subtle
}

@StringRes
internal fun cardTransitionBlurRhythmDescription(rhythm: CardTransitionBlurRhythm): Int = when (rhythm) {
    CardTransitionBlurRhythm.FOLLOW_PRESET -> R.string.animation_card_transition_motion_blur_follow_desc
    CardTransitionBlurRhythm.GENTLE -> R.string.animation_card_transition_motion_blur_gentle_desc
    CardTransitionBlurRhythm.TIGHT -> R.string.animation_card_transition_motion_blur_tight_desc
    CardTransitionBlurRhythm.SUBTLE -> R.string.animation_card_transition_motion_blur_subtle_desc
}

internal fun formatCardTransitionMotionSummary(
    context: Context,
    config: CardTransitionMotionConfig,
): String {
    val safe = config.normalized()
    return context.getString(
        R.string.animation_card_transition_motion_summary_fmt,
        context.getString(cardTransitionMotionPresetLabel(safe.preset)),
        safe.durationMillis,
        context.getString(if (safe.springEnabled) R.string.motion_spring else cardTransitionCurveLabel(safe.curve)),
    )
}

@Composable
private fun rememberCardMotionEditor(
    initialConfig: CardTransitionMotionConfig,
    initialCustomConfig: CardTransitionMotionConfig?,
): CardMotionEditor {
    val context = LocalContext.current
    val editor = rememberSaveable(initialConfig, saver = CardMotionEditor.Saver) {
        CardMotionEditor(initialConfig, initialCustomConfig)
    }
    var persistedCustomDraft by remember { mutableStateOf(initialCustomConfig) }
    LaunchedEffect(initialCustomConfig) {
        editor.seedCustom(initialCustomConfig)
        if (persistedCustomDraft == null) persistedCustomDraft = initialCustomConfig
    }
    LaunchedEffect(editor.custom) {
        val custom = editor.custom
        if (custom == null || custom == persistedCustomDraft) return@LaunchedEffect
        try {
            SettingsManager.setCardTransitionCustomDraft(context, custom)
            persistedCustomDraft = custom
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            AppStatusPillBus.showOrToast(context, context.getString(R.string.motion_save_failed))
        }
    }
    return editor
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CardTransitionMotionDialog(
    initialConfig: CardTransitionMotionConfig,
    initialCustomConfig: CardTransitionMotionConfig?,
    usesSystemWindow: Boolean,
    onDismiss: () -> Unit,
    onConfirm: suspend (CardTransitionMotionConfig) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var writing by remember { mutableStateOf(false) }
    fun write(action: suspend () -> Unit) {
        if (writing) return
        writing = true
        scope.launch {
            try {
                action()
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                AppStatusPillBus.showOrToast(context, context.getString(R.string.motion_save_failed))
            } finally {
                writing = false
            }
        }
    }
    val savedPresets by remember(context) { SettingsManager.getSavedCardTransitionPresets(context) }
        .collectAsStateWithLifecycle(initialValue = emptyList())

    val editor = rememberCardMotionEditor(initialConfig, initialCustomConfig)
    var selectedSavedPresetId by rememberSaveable { mutableStateOf<String?>(null) }
    var replayToken by remember { mutableIntStateOf(0) }
    var editReturn by rememberSaveable { mutableStateOf(false) }
    var showExact by rememberSaveable { mutableStateOf(false) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var renamingPreset by remember { mutableStateOf<SavedCardTransitionPreset?>(null) }
    var showImportDialog by remember { mutableStateOf(false) }

    val reduceMotion = LocalSystemReduceMotion.current || !LocalComponentMotionEnabled.current
    val contentMaxHeight = (LocalConfiguration.current.screenHeightDp.dp * 0.64f).coerceAtLeast(220.dp)
    val contentScrollState = rememberScrollState()
    val scrollbarThumbColor = AppContentColors.secondaryText().copy(alpha = 0.36f)
    val scrollbarTrackColor = AppContentColors.secondaryText().copy(alpha = 0.10f)

    val curveOptions = listOf(
        AppChoiceOption(CardTransitionCurve.STANDARD, stringResource(cardTransitionCurveLabel(CardTransitionCurve.STANDARD))),
        AppChoiceOption(CardTransitionCurve.ELEGANT, stringResource(cardTransitionCurveLabel(CardTransitionCurve.ELEGANT))),
        AppChoiceOption(CardTransitionCurve.SNAPPY, stringResource(cardTransitionCurveLabel(CardTransitionCurve.SNAPPY))),
        AppChoiceOption(CardTransitionCurve.FLUID, stringResource(cardTransitionCurveLabel(CardTransitionCurve.FLUID))),
        AppChoiceOption(CardTransitionCurve.LINEAR, stringResource(cardTransitionCurveLabel(CardTransitionCurve.LINEAR))),
        AppChoiceOption(CardTransitionCurve.CUSTOM_BEZIER, stringResource(cardTransitionCurveLabel(CardTransitionCurve.CUSTOM_BEZIER))),
    )
    val blurRhythmOptions = listOf(
        AppChoiceOption(CardTransitionBlurRhythm.FOLLOW_PRESET, stringResource(cardTransitionBlurRhythmLabel(CardTransitionBlurRhythm.FOLLOW_PRESET))),
        AppChoiceOption(CardTransitionBlurRhythm.GENTLE, stringResource(cardTransitionBlurRhythmLabel(CardTransitionBlurRhythm.GENTLE))),
        AppChoiceOption(CardTransitionBlurRhythm.TIGHT, stringResource(cardTransitionBlurRhythmLabel(CardTransitionBlurRhythm.TIGHT))),
        AppChoiceOption(CardTransitionBlurRhythm.SUBTLE, stringResource(cardTransitionBlurRhythmLabel(CardTransitionBlurRhythm.SUBTLE))),
    )
    val builtInPresets = listOf(
        CardTransitionMotionPreset.STANDARD,
        CardTransitionMotionPreset.ELEGANT,
        CardTransitionMotionPreset.SNAPPY,
        CardTransitionMotionPreset.FLUID,
        CardTransitionMotionPreset.LIVELY,
        CardTransitionMotionPreset.MINIMAL,
    )

    val draft = editor.draft
    val editingReturn = editReturn && draft.returnBezier != null && !draft.springEnabled
    fun finishEdit() {
        editor.commit()
        replayToken++
    }
    fun restore(back: Boolean) {
        editor.step(back)
        selectedSavedPresetId = null
        replayToken++
    }
    val adaptiveInfo = LocalVideoTransitionAdaptiveInfo.current
    val effectiveEnterMillis = remember(draft, adaptiveInfo) {
        resolveVideoSharedTransitionDurationMillis(
            VideoSharedTransitionSpeedSettings.fromMotionConfig(draft),
            adaptiveInfo,
        )
    }
    val returnMillis = remember(draft, effectiveEnterMillis) {
        CardMotionTiming(draft, effectiveEnterMillis).returnMs
    }
    val selectedSavedPreset = savedPresets.firstOrNull { it.id == selectedSavedPresetId }
    val hasUnsavedChangesForSelected = selectedSavedPreset != null &&
        selectedSavedPreset.config.normalized() != draft.normalized()

    AppAlertDialog(
        onDismissRequest = onDismiss,
        contentLayout = resolveAppContentDialogLayoutPolicy(maxWidthDp = 560, minWidthDp = 0, horizontalPaddingDp = 16),
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                AppText(stringResource(R.string.animation_card_transition_motion_title))
                AppTextButton(
                    onClick = { scope.launch { contentScrollState.scrollTo(0) }; replayToken++ },
                    modifier = Modifier.heightIn(min = 36.dp),
                ) {
                    AppText(stringResource(R.string.preview_replay), style = MaterialTheme.typography.labelLarge)
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = contentMaxHeight)
                    .drawWithContent {
                        drawContent()
                        val maxScroll = contentScrollState.maxValue
                        if (maxScroll > 0 && size.height > 0f) {
                            val barWidth = 2.5.dp.toPx()
                            val endInset = 1.dp.toPx()
                            val vPad = 6.dp.toPx()
                            val trackHeight = (size.height - vPad * 2f).coerceAtLeast(1f)
                            val totalContentHeight = size.height + maxScroll.toFloat()
                            val thumbHeight = (trackHeight * (size.height / totalContentHeight))
                                .coerceIn(24.dp.toPx(), trackHeight)
                            val progress = (contentScrollState.value.toFloat() / maxScroll.toFloat())
                                .coerceIn(0f, 1f)
                            val thumbTop = vPad + (trackHeight - thumbHeight) * progress
                            val barLeft = size.width - barWidth - endInset
                            val corner = CornerRadius(barWidth / 2f, barWidth / 2f)
                            drawRoundRect(
                                color = scrollbarTrackColor,
                                topLeft = Offset(barLeft, vPad),
                                size = Size(barWidth, trackHeight),
                                cornerRadius = corner,
                            )
                            drawRoundRect(
                                color = scrollbarThumbColor,
                                topLeft = Offset(barLeft, thumbTop),
                                size = Size(barWidth, thumbHeight),
                                cornerRadius = corner,
                            )
                        }
                    }
                    .appVerticalScroll(contentScrollState)
                    .padding(end = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    CardTransitionMotionPreview(
                        config = draft,
                        original = initialConfig,
                        editReturn = editingReturn,
                        replayToken = replayToken,
                        reduceMotion = reduceMotion,
                        onControlPointDrag = { handleIndex, nx, ny ->
                            val current = editor.draft
                            val points = current.editPoints(editingReturn)
                            val changed = if (handleIndex == 1) points.copy(x1 = round2(nx), y1 = round2(ny))
                                else points.copy(x2 = round2(nx), y2 = round2(ny))
                            editor.draft = current.editedBezier(changed, editingReturn)
                        },
                        onControlPointDragEnd = { finishEdit() },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (!draft.springEnabled) AppText(
                        text = stringResource(R.string.animation_card_transition_motion_drag_hint),
                        style = MaterialTheme.typography.labelSmall,
                        color = AppContentColors.secondaryText(),
                    )
                }

                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    AppTextButton(onClick = { restore(true) }, enabled = editor.canUndo) {
                        AppText(stringResource(R.string.motion_undo))
                    }
                    AppTextButton(onClick = { restore(false) }, enabled = editor.canRedo) {
                        AppText(stringResource(R.string.motion_redo))
                    }
                    AppTextButton(onClick = { showExact = true }) {
                        AppText(stringResource(R.string.motion_exact))
                    }
                }

                // Built-in presets
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AppText(
                            text = stringResource(R.string.animation_card_transition_motion_preset_section),
                            style = MaterialTheme.typography.labelMedium,
                            color = AppContentColors.secondaryText(),
                        )
                        AppTextButton(
                            onClick = {
                                selectedSavedPresetId = null
                                editor.draft = CardTransitionMotionConfig.Standard
                                finishEdit()
                            },
                            modifier = Modifier.heightIn(min = 32.dp),
                        ) {
                            AppText(
                                stringResource(R.string.animation_card_transition_motion_reset),
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                    }
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        builtInPresets.forEach { preset ->
                            val isSelected = selectedSavedPresetId == null && draft.preset == preset
                            PresetPillChip(
                                label = stringResource(cardTransitionMotionPresetLabel(preset)),
                                selected = isSelected,
                                onClick = {
                                    selectedSavedPresetId = null
                                    editor.draft = CardTransitionMotionConfig.forPreset(preset).copy(
                                        blurRhythm = draft.blurRhythm,
                                        largeScreenDurationScalingEnabled = draft.largeScreenDurationScalingEnabled,
                                    )
                                    finishEdit()
                                },
                            )
                        }
                        editor.custom?.let { saved ->
                            PresetPillChip(
                                label = stringResource(cardTransitionMotionPresetLabel(CardTransitionMotionPreset.CUSTOM)),
                                selected = selectedSavedPresetId == null && draft.preset == CardTransitionMotionPreset.CUSTOM,
                                onClick = {
                                    selectedSavedPresetId = null
                                    editor.draft = saved
                                    finishEdit()
                                },
                            )
                        }
                    }
                    AppText(
                        text = stringResource(cardTransitionMotionPresetDescription(draft.preset)),
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.secondaryText(),
                    )
                }

                // Saved user presets + Save / Share / Import
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    AppText(
                        text = stringResource(R.string.animation_card_transition_motion_saved_section),
                        style = MaterialTheme.typography.labelMedium,
                        color = AppContentColors.secondaryText(),
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        savedPresets.forEach { saved ->
                            val isSelected = selectedSavedPresetId == saved.id
                            PresetPillChip(
                                label = saved.name,
                                selected = isSelected,
                                onClick = {
                                    selectedSavedPresetId = saved.id
                                    editor.draft = saved.config.normalized()
                                    finishEdit()
                                },
                            )
                        }
                        PresetActionChip(
                            label = stringResource(R.string.animation_card_transition_motion_save_preset),
                            onClick = { showSaveDialog = true },
                        )
                        if (hasUnsavedChangesForSelected && selectedSavedPreset != null) {
                            PresetActionChip(
                                label = stringResource(R.string.animation_card_transition_motion_overwrite_preset),
                                onClick = {
                                    val target = selectedSavedPreset.copy(config = draft.normalized())
                                    write { saveMotionPreset(context, target, R.string.animation_card_transition_motion_updated_toast) }
                                },
                            )
                        }
                        if (selectedSavedPreset != null) {
                            PresetActionChip(
                                label = stringResource(R.string.animation_card_transition_motion_rename_preset),
                                onClick = { renamingPreset = selectedSavedPreset },
                            )
                        }
                        PresetActionChip(
                            label = stringResource(R.string.animation_card_transition_motion_share_preset),
                            onClick = {
                                val shareName = selectedSavedPreset?.name
                                    ?: context.getString(cardTransitionMotionPresetLabel(draft.preset))
                                val payload = CardTransitionPresetCodec.encodeSharePayload(shareName, draft)
                                shareCardTransitionPreset(context, payload)
                            },
                        )
                        PresetActionChip(
                            label = stringResource(R.string.animation_card_transition_motion_import_preset),
                            onClick = { showImportDialog = true },
                        )
                        if (selectedSavedPreset != null) {
                            PresetActionChip(
                                label = stringResource(R.string.animation_card_transition_motion_delete_preset),
                                textColor = MaterialTheme.colorScheme.error,
                                onClick = {
                                    val target = selectedSavedPreset
                                    write {
                                        SettingsManager.deleteCardTransitionPreset(context, target.id)
                                        if (selectedSavedPresetId == target.id) selectedSavedPresetId = null
                                        AppStatusPillBus.showOrToast(context,
                                            context.getString(R.string.animation_card_transition_motion_deleted_toast, target.name))
                                    }
                                },
                            )
                        }
                    }
                }

                CardMotionCurveControls(
                    draft = draft,
                    editingReturn = editingReturn,
                    curveOptions = curveOptions,
                    onDirection = { editReturn = it },
                    onChange = { editor.draft = it },
                    onFinish = ::finishEdit,
                )

                // Expand duration slider
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AppText(
                            text = stringResource(R.string.animation_card_transition_motion_duration_title),
                            style = MaterialTheme.typography.bodyMedium,
                            color = AppContentColors.primaryText(),
                        )
                        AppText(
                            text = "${draft.durationMillis} ms",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                            color = AppContentColors.accent(),
                        )
                    }
                    AppSlider(
                        value = draft.durationMillis.toFloat(),
                        onValueChange = { raw ->
                            val snapped = ((raw / 10f).roundToInt() * 10)
                                .coerceIn(
                                    CardTransitionMotionConfig.MIN_DURATION_MILLIS,
                                    CardTransitionMotionConfig.MAX_DURATION_MILLIS,
                                )
                            editor.draft = draft.copy(
                                preset = CardTransitionMotionPreset.CUSTOM,
                                durationMillis = snapped,
                            )
                        },
                        onValueChangeFinished = { finishEdit() },
                        valueRange = CardTransitionMotionConfig.MIN_DURATION_MILLIS.toFloat()..
                            CardTransitionMotionConfig.MAX_DURATION_MILLIS.toFloat(),
                        steps = (CardTransitionMotionConfig.MAX_DURATION_MILLIS -
                            CardTransitionMotionConfig.MIN_DURATION_MILLIS) / 10 - 1,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                // Return duration ratio slider
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AppText(
                            text = stringResource(R.string.animation_card_transition_motion_return_ratio_title),
                            style = MaterialTheme.typography.bodyMedium,
                            color = AppContentColors.primaryText(),
                        )
                        AppText(
                            text = stringResource(
                                R.string.animation_card_transition_motion_return_ratio_value,
                                (draft.returnDurationRatio * 100f).roundToInt(),
                                returnMillis,
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                            color = AppContentColors.accent(),
                        )
                    }
                    AppSlider(
                        value = draft.returnDurationRatio,
                        onValueChange = { raw ->
                            val snapped = ((raw * 100f).roundToInt() / 100f)
                                .coerceIn(
                                    CardTransitionMotionConfig.MIN_RETURN_RATIO,
                                    CardTransitionMotionConfig.MAX_RETURN_RATIO,
                                )
                            editor.draft = draft.copy(
                                preset = CardTransitionMotionPreset.CUSTOM,
                                returnDurationRatio = snapped,
                            )
                        },
                        onValueChangeFinished = { finishEdit() },
                        valueRange = CardTransitionMotionConfig.MIN_RETURN_RATIO..CardTransitionMotionConfig.MAX_RETURN_RATIO,
                        steps = 54,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                // Background blur rhythm
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)),
                    ) {
                        AppSingleChoicePreference(
                            title = stringResource(R.string.animation_card_transition_motion_blur_rhythm_title),
                            selectedValue = draft.blurRhythm,
                            options = blurRhythmOptions,
                            presentation = AppSingleChoicePresentation.WINDOW_POPUP,
                            onValueChange = { nextRhythm ->
                                editor.draft = draft.copy(blurRhythm = nextRhythm)
                                finishEdit()
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    AppText(
                        text = stringResource(cardTransitionBlurRhythmDescription(draft.blurRhythm)),
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.secondaryText(),
                    )
                }

                // Large screen duration scaling switch
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                        .clickable {
                            editor.draft = draft.copy(
                                largeScreenDurationScalingEnabled = !draft.largeScreenDurationScalingEnabled,
                            )
                            finishEdit()
                        }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        AppText(
                            text = stringResource(R.string.animation_card_transition_motion_large_screen_title),
                            style = MaterialTheme.typography.bodyMedium,
                            color = AppContentColors.primaryText(),
                        )
                        AppText(
                            text = stringResource(
                                if (draft.largeScreenDurationScalingEnabled) {
                                    R.string.animation_card_transition_motion_large_screen_on
                                } else {
                                    R.string.animation_card_transition_motion_large_screen_off
                                }
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = AppContentColors.secondaryText(),
                        )
                    }
                    AppSwitch(
                        checked = draft.largeScreenDurationScalingEnabled,
                        onCheckedChange = { enabled ->
                            editor.draft = draft.copy(largeScreenDurationScalingEnabled = enabled)
                            finishEdit()
                        },
                    )
                }

                if (usesSystemWindow) {
                    AppText(
                        text = stringResource(R.string.animation_card_transition_motion_system_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.secondaryText(),
                    )
                }
            }
        },
        dismissButton = {
            AppDialogAction(onClick = onDismiss) {
                AppText(stringResource(R.string.common_cancel))
            }
        },
        confirmButton = {
            AppDialogAction(onClick = { write { onConfirm(draft.normalized()) } }) {
                AppText(stringResource(R.string.common_confirm))
            }
        },
    )

    if (showExact) {
        CardMotionExactDialog(draft, editingReturn, onDismiss = { showExact = false }) {
            editor.draft = it
            showExact = false
            finishEdit()
        }
    }
    if (showSaveDialog) {
        SaveCardTransitionPresetDialog(
            title = stringResource(R.string.animation_card_transition_motion_save_dialog_title),
            initialName = "",
            onDismiss = { showSaveDialog = false },
            onSave = { name ->
                val safeName = CardTransitionPresetCodec.sanitizeName(name)
                if (safeName.isNotEmpty()) {
                    val item = SavedCardTransitionPreset(
                        id = UUID.randomUUID().toString(),
                        name = safeName,
                        config = draft.normalized(),
                    )
                    write {
                        if (saveMotionPreset(context, item, R.string.animation_card_transition_motion_saved_toast)) {
                            showSaveDialog = false
                            selectedSavedPresetId = item.id
                        }
                    }
                }
            },
        )
    }

    val pendingRename = renamingPreset
    if (pendingRename != null) {
        SaveCardTransitionPresetDialog(
            title = stringResource(R.string.animation_card_transition_motion_rename_dialog_title),
            initialName = pendingRename.name,
            onDismiss = { renamingPreset = null },
            onSave = { newName ->
                val safeName = CardTransitionPresetCodec.sanitizeName(newName)
                if (safeName.isNotEmpty()) {
                    val renamed = pendingRename.copy(name = safeName)
                    write {
                        if (saveMotionPreset(context, renamed, R.string.animation_card_transition_motion_renamed_toast)) {
                            renamingPreset = null
                        }
                    }
                }
            },
        )
    }

    if (showImportDialog) {
        ImportCardTransitionPresetDialog(
            onDismiss = { showImportDialog = false },
            onImport = { raw ->
                val parsed = CardTransitionPresetCodec.decodeSharePayload(raw)
                if (parsed == null) {
                    AppStatusPillBus.showOrToast(
                        context,
                        context.getString(R.string.animation_card_transition_motion_import_invalid),
                    )
                } else {
                    // 分享文本不能指定本地预设的覆盖目标。
                    val imported = parsed.copy(id = UUID.randomUUID().toString())
                    write {
                        if (saveMotionPreset(context, imported, R.string.animation_card_transition_motion_import_success)) {
                            showImportDialog = false
                            editor.draft = imported.config.normalized()
                            selectedSavedPresetId = imported.id
                            finishEdit()
                        }
                    }
                }
            },
        )
    }
}

private suspend fun saveMotionPreset(
    context: Context,
    preset: SavedCardTransitionPreset,
    @StringRes success: Int,
): Boolean {
    val result = SettingsManager.saveCardTransitionPreset(context, preset)
    val message = when (result) {
        SettingsManager.CardPresetWrite.SAVED -> context.getString(success, preset.name)
        SettingsManager.CardPresetWrite.NAME_CONFLICT -> context.getString(R.string.motion_duplicate)
        SettingsManager.CardPresetWrite.FULL -> context.getString(R.string.motion_full, CardTransitionPresetCodec.MAX_SAVED_PRESETS)
    }
    AppStatusPillBus.showOrToast(context, message)
    return result == SettingsManager.CardPresetWrite.SAVED
}

@Composable
private fun SaveCardTransitionPresetDialog(
    title: String,
    initialName: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var name by remember(initialName) { mutableStateOf(initialName) }
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { AppText(title) },
        text = {
            AppOutlinedTextField(
                value = name,
                onValueChange = { name = it.take(CardTransitionPresetCodec.MAX_NAME_LENGTH) },
                placeholderText = stringResource(R.string.animation_card_transition_motion_save_name_hint),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        dismissButton = {
            AppDialogAction(onClick = onDismiss) { AppText(stringResource(R.string.common_cancel)) }
        },
        confirmButton = {
            AppDialogAction(
                onClick = {
                    if (name.trim().isNotEmpty()) {
                        onSave(name)
                    }
                },
            ) {
                AppText(stringResource(R.string.common_confirm))
            }
        },
    )
}

@Composable
private fun ImportCardTransitionPresetDialog(
    onDismiss: () -> Unit,
    onImport: (String) -> Unit,
) {
    val context = LocalContext.current
    var rawText by remember { mutableStateOf("") }
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { AppText(stringResource(R.string.animation_card_transition_motion_import_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AppOutlinedTextField(
                    value = rawText,
                    onValueChange = { rawText = it },
                    placeholderText = stringResource(R.string.animation_card_transition_motion_import_hint),
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth(),
                )
                AppTextButton(
                    onClick = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        val clip = clipboard?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()
                        if (!clip.isNullOrBlank()) {
                            rawText = clip
                        }
                    },
                    modifier = Modifier.heightIn(min = 36.dp),
                ) {
                    AppText(stringResource(R.string.animation_card_transition_motion_paste_clipboard))
                }
            }
        },
        dismissButton = {
            AppDialogAction(onClick = onDismiss) { AppText(stringResource(R.string.common_cancel)) }
        },
        confirmButton = {
            AppDialogAction(
                onClick = {
                    if (rawText.trim().isNotEmpty()) {
                        onImport(rawText)
                    }
                },
            ) {
                AppText(stringResource(R.string.animation_card_transition_motion_import_preset))
            }
        },
    )
}

private fun shareCardTransitionPreset(context: Context, payload: String) {
    val shareIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, payload)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    val chooser = Intent.createChooser(
        shareIntent,
        context.getString(R.string.animation_card_transition_motion_share_title),
    ).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(chooser) }
}

@Composable
private fun PresetActionChip(
    label: String,
    textColor: Color = AppContentColors.accent(),
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
            .border(BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)), shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        AppText(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = textColor,
        )
    }
}

@Composable
private fun PresetPillChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val accent = AppContentColors.accent()
    val shape = RoundedCornerShape(10.dp)
    val bgColor = if (selected) accent.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
    val borderColor = if (selected) accent.copy(alpha = 0.7f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    val textColor = if (selected) accent else AppContentColors.primaryText()
    Box(
        modifier = Modifier
            .clip(shape)
            .background(bgColor)
            .border(BorderStroke(1.dp, borderColor), shape)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .semantics { this.selected = selected }
            .padding(horizontal = 12.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        AppText(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = textColor,
        )
    }
}

@Composable
private fun BezierPointSliderRow(
    label: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AppText(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = AppContentColors.secondaryText(),
            modifier = Modifier.width(24.dp),
        )
        AppSlider(
            value = value,
            onValueChange = onValueChange,
            onValueChangeFinished = onValueChangeFinished,
            valueRange = 0f..1f,
            modifier = Modifier.weight(1f),
        )
        AppText(
            text = String.format(Locale.US, "%.2f", value),
            style = MaterialTheme.typography.labelSmall,
            color = AppContentColors.primaryText(),
            modifier = Modifier.width(34.dp),
        )
    }
}

private enum class MotionPreviewMode(@StringRes val label: Int) {
    BOTH(R.string.motion_both), ENTER(R.string.motion_enter), EXIT(R.string.motion_exit), GESTURE(R.string.motion_gesture),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CardTransitionMotionPreview(
    config: CardTransitionMotionConfig,
    original: CardTransitionMotionConfig,
    editReturn: Boolean,
    replayToken: Int,
    reduceMotion: Boolean,
    onControlPointDrag: (handleIndex: Int, nx: Float, ny: Float) -> Unit,
    onControlPointDragEnd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val adaptive = LocalVideoTransitionAdaptiveInfo.current
    val timing = remember(config, adaptive) {
        CardMotionTiming(config, resolveVideoSharedTransitionDurationMillis(
            VideoSharedTransitionSpeedSettings.fromMotionConfig(config), adaptive,
        ))
    }
    val baseline = remember(original) { CardMotionTiming(original, original.durationMillis) }
    val gate = rememberDecorativeAnimationGate()
    var mode by rememberSaveable { mutableStateOf(MotionPreviewMode.BOTH) }
    var slow by rememberSaveable { mutableStateOf(false) }
    var position by rememberSaveable { mutableIntStateOf(0) }
    val elapsed = remember { Animatable(0f) }
    var returningPhase by remember { mutableStateOf(false) }
    var playing by remember { mutableStateOf(false) }
    val gesture = mode == MotionPreviewMode.GESTURE
    val manual = remember { mutableFloatStateOf(1f) }
    var settle by remember { mutableStateOf<Boolean?>(null) }
    var sceneWidth by remember { mutableIntStateOf(1) }
    val drag = rememberDraggableState { delta ->
        manual.floatValue = (manual.floatValue - delta / sceneWidth).coerceIn(0f, 1f)
    }
    val sceneInput = if (gesture) Modifier
        .onSizeChanged { sceneWidth = it.width.coerceAtLeast(1) }
        .draggable(
            state = drag, orientation = Orientation.Horizontal,
            onDragStarted = { settle = null },
            onDragStopped = { settle = manual.floatValue <= 0.5f },
        ) else Modifier
    LaunchedEffect(gesture, settle, gate.active, replayToken) {
        if (!gesture) return@LaunchedEffect
        val commit = settle ?: return@LaunchedEffect
        val target = if (commit) 0f else 1f
        if (gate.active && !reduceMotion) {
            androidx.compose.animation.core.animate(
                initialValue = manual.floatValue, targetValue = target,
                animationSpec = androidx.compose.animation.core.spring(
                    dampingRatio = if (commit) timing.commitDamping else 1f,
                    stiffness = if (commit) timing.commitStiffness else 520f,
                    visibilityThreshold = 0.002f,
                ),
            ) { value, _ -> manual.floatValue = value.coerceIn(0f, 1f) }
        }
        manual.floatValue = target
        settle = null
    }
    // 调节期间曲线实时重绘，播放任务只在松手、切换模式或显式重播时启动。
    LaunchedEffect(replayToken, mode, slow, position, gate.active, reduceMotion, adaptive) {
        if (gesture) {
            settle = null
            manual.floatValue = 1f
            return@LaunchedEffect
        }
        if (reduceMotion || !gate.active || currentCoroutineContext()[MotionDurationScale]?.scaleFactor == 0f) {
            elapsed.snapTo(0.5f)
            return@LaunchedEffect
        }
        val factor = if (slow) 2 else 1
        try {
            playing = true
            returningPhase = mode == MotionPreviewMode.EXIT
            elapsed.snapTo(0f)
            if (mode != MotionPreviewMode.EXIT) {
                elapsed.animateTo(1f, tween(timing.enterMs * factor, easing = LinearEasing))
            }
            if (mode != MotionPreviewMode.ENTER) {
                if (mode == MotionPreviewMode.BOTH) delay(420)
                returningPhase = true
                elapsed.snapTo(0f)
                elapsed.animateTo(1f, tween(timing.returnMs * factor, easing = LinearEasing))
            }
        } finally {
            playing = false
        }
    }
    val showReturn = if (playing) returningPhase else editReturn
    val controlPoints = remember(config, editReturn) { config.editPoints(editReturn).points() }
    val open: () -> Float = {
        if (gesture) manual.floatValue else timing.openness(elapsed.value, returningPhase)
    }
    val curve = if (showReturn) timing.exit else timing.enter
    val reference = if (showReturn) baseline.exit else baseline.enter
    val graphEnabled = !config.springEnabled && showReturn == editReturn
    val containerBg = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    val accent = AppContentColors.accent()
    val gridColor = AppContentColors.secondaryText().copy(alpha = 0.18f)
    val cardGhostColor = AppContentColors.secondaryText().copy(alpha = 0.14f)
    val surfaceColor = MaterialTheme.colorScheme.surface

    BoxWithConstraints(
        modifier = modifier.then(gate.modifier)
            .clip(RoundedCornerShape(14.dp))
            .background(containerBg)
            .padding(10.dp),
    ) {
        val graph: @Composable (Modifier) -> Unit = { slot ->
            CurveCanvas(
                easing = curve, reference = reference, editable = graphEnabled,
                controlPoints = controlPoints,
                linearProgress = { elapsed.value }, trace = playing,
                accent = accent, gridColor = gridColor,
                onControlPointDrag = onControlPointDrag,
                onControlPointDragEnd = onControlPointDragEnd,
                modifier = slot,
            )
        }
        val scene: @Composable (Modifier) -> Unit = { slot ->
            MorphMiniSceneCanvas(
                config = config, open = open, position = position,
                accent = accent, cardGhostColor = cardGhostColor, surfaceColor = surfaceColor,
                modifier = slot.then(sceneInput),
            )
        }
        if (maxWidth < 260.dp) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                graph(Modifier.fillMaxWidth().height(120.dp))
                scene(Modifier.fillMaxWidth().height(112.dp))
            }
        } else {
            Row(Modifier.fillMaxWidth().height(126.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                graph(Modifier.weight(1.05f).fillMaxSize())
                scene(Modifier.weight(1.1f).fillMaxSize())
            }
        }
    }
    AppText(
        stringResource(R.string.motion_effective, timing.enterMs, timing.returnMs),
        style = MaterialTheme.typography.labelSmall, color = AppContentColors.secondaryText(),
    )
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        MotionPreviewMode.entries.forEach { option ->
            PresetPillChip(stringResource(option.label), mode == option) { mode = option }
        }
        if (!gesture && !reduceMotion) PresetPillChip("0.5×", slow) { slow = !slow }
        val label = when (position) {
            0 -> R.string.motion_top
            1 -> R.string.motion_middle
            else -> R.string.motion_bottom
        }
        PresetActionChip(stringResource(label)) { position = (position + 1) % 3 }
    }
    if (original != config) AppText(
        stringResource(R.string.motion_compare), style = MaterialTheme.typography.labelSmall,
    )
    if (gesture) {
        AppText(stringResource(R.string.motion_gesture_hint), style = MaterialTheme.typography.bodySmall)
        GesturePreviewSlider(manual, onSettle = { settle = it })
    }
}

@Composable
private fun GesturePreviewSlider(
    manual: androidx.compose.runtime.MutableFloatState,
    onSettle: (Boolean?) -> Unit,
) {
    AppSlider(
        value = 1f - manual.floatValue,
        onValueChange = { onSettle(null); manual.floatValue = 1f - it },
        onValueChangeFinished = { onSettle(manual.floatValue <= 0.5f) },
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun CurveCanvas(
    easing: androidx.compose.animation.core.Easing,
    reference: androidx.compose.animation.core.Easing,
    editable: Boolean,
    controlPoints: FloatArray,
    linearProgress: () -> Float,
    trace: Boolean,
    accent: Color,
    gridColor: Color,
    onControlPointDrag: (handleIndex: Int, nx: Float, ny: Float) -> Unit,
    onControlPointDragEnd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val padPx = with(density) { 12.dp.toPx() }
    val hitRadiusPx = with(density) { 32.dp.toPx() }
    val latestPoints by rememberUpdatedState(controlPoints)
    val latestOnDrag by rememberUpdatedState(onControlPointDrag)
    val latestOnDragEnd by rememberUpdatedState(onControlPointDragEnd)
    var activeHandle by remember { mutableIntStateOf(0) }
    var snapToGrid by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val w = (size.width - padPx * 2f).coerceAtLeast(1f)
                    val h = (size.height - padPx * 2f).coerceAtLeast(1f)
                    fun sample(curve: androidx.compose.animation.core.Easing) = Path().apply {
                        moveTo(padPx, padPx + h)
                        for (i in 1..80) {
                            val t = i / 80f
                            lineTo(padPx + t * w, padPx + h * (1f - curve.transform(t)))
                        }
                    }
                    val current = sample(easing)
                    val original = sample(reference)
                    val stroke = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
                    val dash = Stroke(width = 1.2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)))
                    onDrawBehind {
                        drawPath(original, accent.copy(alpha = 0.36f), style = dash)
                        drawPath(current, accent, style = stroke)
                    }
                }
                .pointerInput(padPx, hitRadiusPx, editable) {
                    if (!editable) return@pointerInput
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val w = (size.width - padPx * 2f).coerceAtLeast(1f)
                        val h = (size.height - padPx * 2f).coerceAtLeast(1f)
                        val pts = latestPoints
                        val p1 = Offset(padPx + pts[0] * w, padPx + (1f - pts[1]) * h)
                        val p2 = Offset(padPx + pts[2] * w, padPx + (1f - pts[3]) * h)
                        val d1 = hypot(down.position.x - p1.x, down.position.y - p1.y)
                        val d2 = hypot(down.position.x - p2.x, down.position.y - p2.y)
                        val picked = when {
                            d1 <= d2 && d1 <= hitRadiusPx -> 1
                            d2 < d1 && d2 <= hitRadiusPx -> 2
                            else -> 0
                        }
                        if (picked == 0) return@awaitEachGesture

                        activeHandle = picked
                        snapToGrid = false
                        var movedBeyondSlop = false
                        var hasDragged = false
                        val touchSlop = viewConfiguration.touchSlop
                        val longPressDeadline = down.uptimeMillis + viewConfiguration.longPressTimeoutMillis

                        try {
                            while (true) {
                                val remainingMs = (longPressDeadline - android.os.SystemClock.uptimeMillis()).coerceAtLeast(1L)
                                val event = if (!movedBeyondSlop && !snapToGrid) {
                                    withTimeoutOrNull(remainingMs) { awaitPointerEvent() }
                                } else {
                                    awaitPointerEvent()
                                }
                                if (event == null) {
                                    // 长按控制点触发 0.05 网格吸附。
                                    snapToGrid = true
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    val curX = if (picked == 1) latestPoints[0] else latestPoints[2]
                                    val curY = if (picked == 1) latestPoints[1] else latestPoints[3]
                                    latestOnDrag(picked, snap005(curX), snap005(curY))
                                    hasDragged = true
                                    continue
                                }
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) {
                                    change.consume()
                                    break
                                }
                                val dist = hypot(change.position.x - down.position.x, change.position.y - down.position.y)
                                if (dist > touchSlop) {
                                    movedBeyondSlop = true
                                }
                                if (movedBeyondSlop || snapToGrid) {
                                    change.consume()
                                    val rawNx = ((change.position.x - padPx) / w).coerceIn(0f, 1f)
                                    val rawNy = (1f - (change.position.y - padPx) / h).coerceIn(0f, 1f)
                                    val nx = if (snapToGrid) snap005(rawNx) else rawNx
                                    val ny = if (snapToGrid) snap005(rawNy) else rawNy
                                    latestOnDrag(picked, nx, ny)
                                    hasDragged = true
                                }
                            }
                        } finally {
                            activeHandle = 0
                            snapToGrid = false
                            if (hasDragged) {
                                latestOnDragEnd()
                            }
                        }
                    }
                },
        ) {
            val w = (size.width - padPx * 2f).coerceAtLeast(1f)
            val h = (size.height - padPx * 2f).coerceAtLeast(1f)
            fun point(nx: Float, ny: Float) = Offset(padPx + nx * w, padPx + (1f - ny) * h)

            // Subtle grid & diagonal linear guide
            drawRect(
                color = gridColor,
                topLeft = Offset(padPx, padPx),
                size = Size(w, h),
                style = Stroke(width = 1.dp.toPx()),
            )
            if (snapToGrid) {
                // 0.05 吸附网格提示线（0.20 主线更清晰，0.05 细线轻量辅助）
                for (step in 1 until 20) {
                    val f = step / 20f
                    val isMajor = step % 4 == 0
                    val lineColor = accent.copy(alpha = if (isMajor) 0.24f else 0.10f)
                    val strokeW = (if (isMajor) 0.9.dp else 0.5.dp).toPx()
                    drawLine(lineColor, point(f, 0f), point(f, 1f), strokeWidth = strokeW)
                    drawLine(lineColor, point(0f, f), point(1f, f), strokeWidth = strokeW)
                }
            }
            drawLine(
                color = gridColor,
                start = point(0f, 0f),
                end = point(1f, 1f),
                strokeWidth = 1.dp.toPx(),
            )

            if (editable) {
                // Draggable P1 / P2 control handles
                val p1 = point(controlPoints[0], controlPoints[1])
                val p2 = point(controlPoints[2], controlPoints[3])
                val handleColor = accent.copy(alpha = 0.42f)
                drawLine(handleColor, point(0f, 0f), p1, strokeWidth = 1.2.dp.toPx())
                drawLine(handleColor, point(1f, 1f), p2, strokeWidth = 1.2.dp.toPx())

                if (activeHandle == 1) {
                    drawCircle(accent.copy(alpha = 0.24f), radius = 10.dp.toPx(), center = p1)
                }
                drawCircle(accent.copy(alpha = if (activeHandle == 1) 1f else 0.85f), radius = 4.6.dp.toPx(), center = p1)

                if (activeHandle == 2) {
                    drawCircle(accent.copy(alpha = 0.24f), radius = 10.dp.toPx(), center = p2)
                }
                drawCircle(accent.copy(alpha = if (activeHandle == 2) 1f else 0.85f), radius = 4.6.dp.toPx(), center = p2)

            }
            if (trace) {
                val t = linearProgress().coerceIn(0f, 1f)
                val dotCenter = point(t, easing.transform(t))
                drawCircle(accent.copy(alpha = 0.25f), radius = 7.dp.toPx(), center = dotCenter)
                drawCircle(accent, radius = 3.8.dp.toPx(), center = dotCenter)
            }
        }
        if (!editable) return@Box
        // 画布角落 P1 / P2 实时浮标标签
        val snapBadgeText = stringResource(R.string.animation_card_transition_motion_grid_snap_badge)
        val badgeText = when (activeHandle) {
            1 -> buildString {
                append(String.format(Locale.US, "P1 (%.2f, %.2f)", controlPoints[0], controlPoints[1]))
                if (snapToGrid) append(" · ").append(snapBadgeText)
            }
            2 -> buildString {
                append(String.format(Locale.US, "P2 (%.2f, %.2f)", controlPoints[2], controlPoints[3]))
                if (snapToGrid) append(" · ").append(snapBadgeText)
            }
            else -> String.format(
                Locale.US,
                "P1(%.2f,%.2f) P2(%.2f,%.2f)",
                controlPoints[0],
                controlPoints[1],
                controlPoints[2],
                controlPoints[3],
            )
        }
        val badgeAlignment = if (activeHandle != 0 && (
                (activeHandle == 1 && controlPoints[0] > 0.45f && controlPoints[1] < 0.45f) ||
                    (activeHandle == 2 && controlPoints[2] > 0.45f && controlPoints[3] < 0.45f)
                )
        ) {
            Alignment.TopStart
        } else {
            Alignment.BottomEnd
        }
        Box(
            modifier = Modifier
                .align(badgeAlignment)
                .padding(6.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(MaterialTheme.colorScheme.surface.copy(alpha = if (activeHandle != 0) 0.90f else 0.72f))
                .padding(horizontal = 6.dp, vertical = 2.dp),
        ) {
            AppText(
                text = badgeText,
                fontSize = 9.sp,
                lineHeight = 11.sp,
                fontWeight = if (activeHandle != 0) FontWeight.SemiBold else FontWeight.Normal,
                color = if (activeHandle != 0) accent else AppContentColors.secondaryText(),
                maxLines = 1,
            )
        }
    }
}

private fun snap005(value: Float): Float = ((value * 20f).roundToInt() / 20f).coerceIn(0f, 1f)

@Composable
private fun MorphMiniSceneCanvas(
    config: CardTransitionMotionConfig,
    open: () -> Float,
    position: Int,
    accent: Color,
    cardGhostColor: Color,
    surfaceColor: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val pad = 6.dp.toPx()
        val frameW = (size.width - pad * 2f).coerceAtLeast(1f)
        val frameH = (size.height - pad * 2f).coerceAtLeast(1f)
        val frameCorner = 10.dp.toPx()

        // Mini phone screen frame
        drawRoundRect(
            color = surfaceColor,
            topLeft = Offset(pad, pad),
            size = Size(frameW, frameH),
            cornerRadius = CornerRadius(frameCorner, frameCorner),
        )

        val morph = open().coerceIn(0f, 1f)
        val blurRadiusScale = config.blurRhythm.blurRadiusScale
        // Background feed ghost cards (soften proportionally to blurRadiusScale)
        val innerPad = 6.dp.toPx()
        val gap = 5.dp.toPx()
        val colW = ((frameW - innerPad * 2f - gap) / 2f).coerceAtLeast(4f)
        val cardH = ((frameH - innerPad * 2f - gap * 2f) / 3f).coerceAtLeast(4f)
        val bgAlpha = lerp(1f, (1f - 0.72f * blurRadiusScale).coerceIn(0.18f, 0.75f), morph)
        val ghostCorner = CornerRadius(6.dp.toPx(), 6.dp.toPx())
        for (row in 0..2) for (column in 0..1) {
            if (column == 0 && row == position) continue
            drawRoundRect(
                color = cardGhostColor.copy(alpha = cardGhostColor.alpha * bgAlpha),
                topLeft = Offset(pad + innerPad + column * (colW + gap), pad + innerPad + row * (cardH + gap)),
                size = Size(colW, cardH),
                cornerRadius = ghostCorner,
            )
        }
        val startLeft = pad + innerPad
        val startTop = pad + innerPad + position * (cardH + gap)
        val curLeft = lerp(startLeft, pad, morph)
        val curTop = lerp(startTop, pad, morph)
        val curW = lerp(colW, frameW, morph)
        val curH = lerp(cardH, frameH, morph)
        val curCorner = lerp(6.dp.toPx(), frameCorner, morph)

        drawRoundRect(
            color = accent.copy(alpha = lerp(0.82f, 0.92f, morph)),
            topLeft = Offset(curLeft, curTop),
            size = Size(curW, curH),
            cornerRadius = CornerRadius(curCorner, curCorner),
        )
        if (morph > 0.25f) {
            val barAlpha = ((morph - 0.25f) / 0.75f).coerceIn(0f, 1f) * 0.35f
            val barH = (curH * 0.42f * cardMotionInnerScale(config, morph)).coerceAtLeast(2f)
            drawRoundRect(
                color = surfaceColor.copy(alpha = barAlpha),
                topLeft = Offset(curLeft, curTop + curH - barH),
                size = Size(curW, barH),
                cornerRadius = CornerRadius(curCorner, curCorner),
            )
        }
    }
}

private fun round2(value: Float): Float = (value * 100f).roundToInt() / 100f

@Composable
private fun CardMotionCurveControls(
    draft: CardTransitionMotionConfig,
    editingReturn: Boolean,
    curveOptions: List<AppChoiceOption<CardTransitionCurve>>,
    onDirection: (Boolean) -> Unit,
    onChange: (CardTransitionMotionConfig) -> Unit,
    onFinish: () -> Unit,
) {
    val custom = CardTransitionMotionPreset.CUSTOM
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PresetPillChip(stringResource(R.string.motion_easing), !draft.springEnabled) {
            if (draft.springEnabled) {
                onChange(draft.copy(preset = custom, springEnabled = false))
                onFinish()
            }
        }
        PresetPillChip(stringResource(R.string.motion_spring), draft.springEnabled) {
            if (!draft.springEnabled) {
                onDirection(false)
                onChange(draft.copy(preset = custom, springEnabled = true))
                onFinish()
            }
        }
    }
    if (draft.springEnabled) {
        AppText(stringResource(R.string.motion_spring_note), style = MaterialTheme.typography.bodySmall)
        AppText(stringResource(R.string.motion_damping, draft.springDamping))
        AppSlider(
            value = draft.springDamping, valueRange = 0.85f..1.35f, steps = 49,
            onValueChange = { onChange(draft.copy(preset = custom, springDamping = round2(it))) },
            onValueChangeFinished = onFinish, modifier = Modifier.fillMaxWidth(),
        )
        AppText(stringResource(R.string.motion_stiffness, draft.springStiffness.roundToInt()))
        AppSlider(
            value = draft.springStiffness, valueRange = 180f..720f, steps = 53,
            onValueChange = { onChange(draft.copy(preset = custom, springStiffness = it.roundToInt().toFloat())) },
            onValueChangeFinished = onFinish, modifier = Modifier.fillMaxWidth(),
        )
        return
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        AppText(stringResource(R.string.motion_independent), modifier = Modifier.weight(1f))
        AppSwitch(checked = draft.returnBezier != null, onCheckedChange = { enabled ->
            onChange(draft.copy(preset = custom, returnBezier = if (enabled) draft.returnPoints() else null))
            onDirection(enabled)
            onFinish()
        })
    }
    if (draft.returnBezier != null) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PresetPillChip(stringResource(R.string.motion_enter), !editingReturn) { onDirection(false) }
            PresetPillChip(stringResource(R.string.motion_exit), editingReturn) { onDirection(true) }
        }
    }
    if (!editingReturn) {
        AppSingleChoicePreference(
            title = stringResource(R.string.animation_card_transition_motion_curve_title),
            selectedValue = draft.curve,
            options = curveOptions,
            presentation = AppSingleChoicePresentation.WINDOW_POPUP,
            onValueChange = { curve ->
                val next = if (curve == CardTransitionCurve.CUSTOM_BEZIER) {
                    draft.editedBezier(draft.editPoints(false), false)
                } else draft.copy(preset = custom, curve = curve)
                onChange(next)
                onFinish()
            },
            modifier = Modifier.fillMaxWidth(),
        )
    }
    if (editingReturn || draft.curve == CardTransitionCurve.CUSTOM_BEZIER) {
        val points = draft.editPoints(editingReturn)
        AppText(points.css(), style = MaterialTheme.typography.labelMedium)
        val coords = points.points()
        repeat(4) { index ->
            BezierPointSliderRow(
                label = if (index % 2 == 0) "X${index / 2 + 1}" else "Y${index / 2 + 1}",
                value = coords[index],
                onValueChange = { value ->
                    val values = points.points()
                    values[index] = round2(value)
                    onChange(draft.editedBezier(CardBezier(values[0], values[1], values[2], values[3]), editingReturn))
                },
                onValueChangeFinished = onFinish,
            )
        }
    }
}

@Composable
private fun CardMotionExactDialog(
    draft: CardTransitionMotionConfig,
    returning: Boolean,
    onDismiss: () -> Unit,
    onApply: (CardTransitionMotionConfig) -> Unit,
) {
    val context = LocalContext.current
    val initial = draft.editPoints(returning).css()
    var css by rememberSaveable { mutableStateOf(initial) }
    var duration by rememberSaveable { mutableStateOf(draft.durationMillis.toString()) }
    var returnText by rememberSaveable { mutableStateOf("") }
    val points = CardBezier.parse(css)
    val ms = duration.toIntOrNull()?.takeIf {
        it in CardTransitionMotionConfig.MIN_DURATION_MILLIS..CardTransitionMotionConfig.MAX_DURATION_MILLIS
    }
    val base = ms ?: draft.durationMillis
    val minReturn = (base * CardTransitionMotionConfig.MIN_RETURN_RATIO).roundToInt()
        .coerceAtLeast(VideoHeroMotionTokens.RETURN_MIN_MS)
    val maxReturn = (base * CardTransitionMotionConfig.MAX_RETURN_RATIO).roundToInt()
    val requested = returnText.toIntOrNull()?.takeIf { it in minReturn..maxReturn }
    val valid = ms != null && points != null && (returnText.isEmpty() || requested != null)
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { AppText(stringResource(R.string.motion_exact)) },
        text = {
            Column(Modifier.appVerticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                AppOutlinedTextField(
                    value = duration, onValueChange = { duration = it.take(5) },
                    labelText = stringResource(R.string.animation_card_transition_motion_duration_title),
                    isError = ms == null, singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
                AppText(stringResource(R.string.motion_range), style = MaterialTheme.typography.bodySmall)
                AppOutlinedTextField(
                    value = returnText, onValueChange = { returnText = it.take(5) },
                    labelText = stringResource(R.string.motion_return_ms),
                    placeholderText = (base * draft.returnDurationRatio).roundToInt().coerceAtLeast(minReturn).toString(),
                    isError = returnText.isNotEmpty() && requested == null, singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                AppText(stringResource(R.string.motion_return_limit, minReturn, maxReturn), style = MaterialTheme.typography.bodySmall)
                if (!draft.springEnabled) {
                    AppOutlinedTextField(
                        value = css, onValueChange = { css = it.take(160) },
                        labelText = stringResource(if (returning) R.string.motion_exit else R.string.motion_enter),
                        isError = points == null, modifier = Modifier.fillMaxWidth(),
                    )
                    AppText(stringResource(R.string.motion_css_hint), style = MaterialTheme.typography.bodySmall)
                    AppTextButton(enabled = points != null, onClick = {
                        points?.let { valid ->
                            context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(
                                android.content.ClipData.newPlainText("cubic-bezier", valid.css()),
                            )
                        }
                    }) { AppText(stringResource(R.string.motion_copy)) }
                }
            }
        },
        dismissButton = { AppDialogAction(onClick = onDismiss) { AppText(stringResource(R.string.common_cancel)) } },
        confirmButton = {
            AppDialogAction(enabled = valid, onClick = {
                if (ms != null && points != null) {
                    val next = if (css == initial || draft.springEnabled) draft else draft.editedBezier(points, returning)
                    onApply(if (ms == draft.durationMillis && requested == null) next else next.copy(
                        preset = CardTransitionMotionPreset.CUSTOM, durationMillis = ms,
                        returnDurationRatio = requested?.let { it.toFloat() / ms } ?: draft.returnDurationRatio,
                    ))
                }
            }) { AppText(stringResource(R.string.common_confirm)) }
        },
    )
}
