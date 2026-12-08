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
import com.android.purebilibili.core.ui.transition.resolveCardTransitionEnterEasing
import com.android.purebilibili.core.ui.transition.resolveCardTransitionReturnEasing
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
    CardTransitionMotionPreset.CUSTOM -> R.string.animation_card_transition_motion_preset_custom
}

@StringRes
internal fun cardTransitionMotionPresetDescription(preset: CardTransitionMotionPreset): Int = when (preset) {
    CardTransitionMotionPreset.STANDARD -> R.string.animation_card_transition_motion_preset_standard_desc
    CardTransitionMotionPreset.ELEGANT -> R.string.animation_card_transition_motion_preset_elegant_desc
    CardTransitionMotionPreset.SNAPPY -> R.string.animation_card_transition_motion_preset_snappy_desc
    CardTransitionMotionPreset.FLUID -> R.string.animation_card_transition_motion_preset_fluid_desc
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
        context.getString(cardTransitionCurveLabel(safe.curve)),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CardTransitionMotionDialog(
    initialConfig: CardTransitionMotionConfig,
    usesSystemWindow: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (CardTransitionMotionConfig) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val savedPresets by remember(context) { SettingsManager.getSavedCardTransitionPresets(context) }
        .collectAsStateWithLifecycle(initialValue = emptyList())

    var draft by remember(initialConfig) { mutableStateOf(initialConfig.normalized()) }
    var selectedSavedPresetId by remember { mutableStateOf<String?>(null) }
    var replayToken by remember { mutableIntStateOf(0) }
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
    )

    val returnMillis = (draft.durationMillis * draft.returnDurationRatio)
        .roundToInt()
        .coerceAtLeast(VideoHeroMotionTokens.RETURN_MIN_MS)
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
                    onClick = { replayToken++ },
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
                        replayToken = replayToken,
                        reduceMotion = reduceMotion,
                        onControlPointDrag = { handleIndex, nx, ny ->
                            val points = draft.effectiveControlPoints()
                            val nextX1 = if (handleIndex == 1) round2(nx) else points[0]
                            val nextY1 = if (handleIndex == 1) round2(ny) else points[1]
                            val nextX2 = if (handleIndex == 2) round2(nx) else points[2]
                            val nextY2 = if (handleIndex == 2) round2(ny) else points[3]
                            draft = draft.copy(
                                preset = CardTransitionMotionPreset.CUSTOM,
                                curve = CardTransitionCurve.CUSTOM_BEZIER,
                                bezierX1 = nextX1,
                                bezierY1 = nextY1,
                                bezierX2 = nextX2,
                                bezierY2 = nextY2,
                            ).normalized()
                        },
                        onControlPointDragEnd = { replayToken++ },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    AppText(
                        text = stringResource(R.string.animation_card_transition_motion_drag_hint),
                        style = MaterialTheme.typography.labelSmall,
                        color = AppContentColors.secondaryText(),
                    )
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
                                draft = CardTransitionMotionConfig.Standard
                                replayToken++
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
                                    draft = CardTransitionMotionConfig.forPreset(preset).copy(
                                        blurRhythm = draft.blurRhythm,
                                        largeScreenDurationScalingEnabled = draft.largeScreenDurationScalingEnabled,
                                    )
                                    replayToken++
                                },
                            )
                        }
                        if (selectedSavedPresetId == null && draft.preset == CardTransitionMotionPreset.CUSTOM) {
                            PresetPillChip(
                                label = stringResource(cardTransitionMotionPresetLabel(CardTransitionMotionPreset.CUSTOM)),
                                selected = true,
                                onClick = {},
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
                                    draft = saved.config.normalized()
                                    replayToken++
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
                                    scope.launch {
                                        SettingsManager.saveCardTransitionPreset(context, target)
                                    }
                                    AppStatusPillBus.showOrToast(
                                        context,
                                        context.getString(R.string.animation_card_transition_motion_updated_toast, target.name),
                                    )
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
                                    selectedSavedPresetId = null
                                    scope.launch {
                                        SettingsManager.deleteCardTransitionPreset(context, target.id)
                                    }
                                    AppStatusPillBus.showOrToast(
                                        context,
                                        context.getString(R.string.animation_card_transition_motion_deleted_toast, target.name),
                                    )
                                },
                            )
                        }
                    }
                }

                // Curve selector
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)),
                ) {
                    AppSingleChoicePreference(
                        title = stringResource(R.string.animation_card_transition_motion_curve_title),
                        selectedValue = draft.curve,
                        options = curveOptions,
                        presentation = AppSingleChoicePresentation.WINDOW_POPUP,
                        onValueChange = { nextCurve ->
                            val nextPoints = if (nextCurve == CardTransitionCurve.CUSTOM_BEZIER) {
                                draft.effectiveControlPoints()
                            } else {
                                null
                            }
                            draft = draft.copy(
                                preset = CardTransitionMotionPreset.CUSTOM,
                                curve = nextCurve,
                                bezierX1 = nextPoints?.get(0) ?: draft.bezierX1,
                                bezierY1 = nextPoints?.get(1) ?: draft.bezierY1,
                                bezierX2 = nextPoints?.get(2) ?: draft.bezierX2,
                                bezierY2 = nextPoints?.get(3) ?: draft.bezierY2,
                            ).normalized()
                            replayToken++
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                // Custom cubic-bezier control points
                if (draft.curve == CardTransitionCurve.CUSTOM_BEZIER) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        val bezierSummary = String.format(
                            Locale.US,
                            "(%.2f, %.2f, %.2f, %.2f)",
                            draft.bezierX1,
                            draft.bezierY1,
                            draft.bezierX2,
                            draft.bezierY2,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AppText(
                                text = stringResource(R.string.animation_card_transition_motion_bezier_title),
                                style = MaterialTheme.typography.labelMedium,
                                color = AppContentColors.primaryText(),
                            )
                            AppText(
                                text = bezierSummary,
                                style = MaterialTheme.typography.labelSmall,
                                color = AppContentColors.secondaryText(),
                            )
                        }
                        BezierPointSliderRow(
                            label = "X1",
                            value = draft.bezierX1,
                            onValueChange = { v ->
                                draft = draft.copy(preset = CardTransitionMotionPreset.CUSTOM, bezierX1 = round2(v))
                            },
                            onValueChangeFinished = { replayToken++ },
                        )
                        BezierPointSliderRow(
                            label = "Y1",
                            value = draft.bezierY1,
                            onValueChange = { v ->
                                draft = draft.copy(preset = CardTransitionMotionPreset.CUSTOM, bezierY1 = round2(v))
                            },
                            onValueChangeFinished = { replayToken++ },
                        )
                        BezierPointSliderRow(
                            label = "X2",
                            value = draft.bezierX2,
                            onValueChange = { v ->
                                draft = draft.copy(preset = CardTransitionMotionPreset.CUSTOM, bezierX2 = round2(v))
                            },
                            onValueChangeFinished = { replayToken++ },
                        )
                        BezierPointSliderRow(
                            label = "Y2",
                            value = draft.bezierY2,
                            onValueChange = { v ->
                                draft = draft.copy(preset = CardTransitionMotionPreset.CUSTOM, bezierY2 = round2(v))
                            },
                            onValueChangeFinished = { replayToken++ },
                        )
                    }
                }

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
                            draft = draft.copy(
                                preset = CardTransitionMotionPreset.CUSTOM,
                                durationMillis = snapped,
                            )
                        },
                        onValueChangeFinished = { replayToken++ },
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
                            val snapped = ((raw * 20f).roundToInt() / 20f)
                                .coerceIn(
                                    CardTransitionMotionConfig.MIN_RETURN_RATIO,
                                    CardTransitionMotionConfig.MAX_RETURN_RATIO,
                                )
                            draft = draft.copy(
                                preset = CardTransitionMotionPreset.CUSTOM,
                                returnDurationRatio = snapped,
                            )
                        },
                        onValueChangeFinished = { replayToken++ },
                        valueRange = CardTransitionMotionConfig.MIN_RETURN_RATIO..CardTransitionMotionConfig.MAX_RETURN_RATIO,
                        steps = 10,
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
                                draft = draft.copy(blurRhythm = nextRhythm)
                                replayToken++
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
                            draft = draft.copy(
                                largeScreenDurationScalingEnabled = !draft.largeScreenDurationScalingEnabled,
                            )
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
                            draft = draft.copy(largeScreenDurationScalingEnabled = enabled)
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
            AppDialogAction(onClick = { onConfirm(draft.normalized()) }) {
                AppText(stringResource(R.string.common_confirm))
            }
        },
    )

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
                    showSaveDialog = false
                    selectedSavedPresetId = item.id
                    scope.launch {
                        SettingsManager.saveCardTransitionPreset(context, item)
                    }
                    AppStatusPillBus.showOrToast(
                        context,
                        context.getString(R.string.animation_card_transition_motion_saved_toast, safeName),
                    )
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
                    renamingPreset = null
                    scope.launch {
                        SettingsManager.saveCardTransitionPreset(context, renamed)
                    }
                    AppStatusPillBus.showOrToast(
                        context,
                        context.getString(R.string.animation_card_transition_motion_renamed_toast, safeName),
                    )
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
                    showImportDialog = false
                    draft = parsed.config.normalized()
                    selectedSavedPresetId = parsed.id
                    replayToken++
                    scope.launch {
                        SettingsManager.saveCardTransitionPreset(context, parsed)
                    }
                    AppStatusPillBus.showOrToast(
                        context,
                        context.getString(R.string.animation_card_transition_motion_import_success, parsed.name),
                    )
                }
            },
        )
    }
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

@Composable
private fun CardTransitionMotionPreview(
    config: CardTransitionMotionConfig,
    replayToken: Int,
    reduceMotion: Boolean,
    onControlPointDrag: (handleIndex: Int, nx: Float, ny: Float) -> Unit,
    onControlPointDragEnd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val linearProgress = remember { Animatable(0f) }
    var returningPhase by remember { mutableStateOf(false) }

    LaunchedEffect(config, replayToken, reduceMotion) {
        if (reduceMotion || currentCoroutineContext()[MotionDurationScale]?.scaleFactor == 0f) {
            returningPhase = false
            linearProgress.snapTo(0.5f)
            return@LaunchedEffect
        }
        returningPhase = false
        linearProgress.snapTo(0f)
        delay(180)
        linearProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = config.durationMillis, easing = LinearEasing),
        )
        delay(420)
        returningPhase = true
        val returnMs = (config.durationMillis * config.returnDurationRatio)
            .roundToInt()
            .coerceAtLeast(VideoHeroMotionTokens.RETURN_MIN_MS)
        linearProgress.animateTo(
            targetValue = 0f,
            animationSpec = tween(durationMillis = returnMs, easing = LinearEasing),
        )
        returningPhase = false
    }

    val enterEasing = remember(config) { resolveCardTransitionEnterEasing(config) }
    val returnEasing = remember(config) { resolveCardTransitionReturnEasing(config) }
    val controlPoints = remember(config) { config.effectiveControlPoints() }

    val containerBg = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    val accent = AppContentColors.accent()
    val gridColor = AppContentColors.secondaryText().copy(alpha = 0.18f)
    val cardGhostColor = AppContentColors.secondaryText().copy(alpha = 0.14f)
    val surfaceColor = MaterialTheme.colorScheme.surface

    BoxWithConstraints(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(containerBg)
            .padding(10.dp),
    ) {
        val stacked = maxWidth < 260.dp
        if (stacked) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CurveCanvas(
                    enterEasing = enterEasing,
                    returnEasing = returnEasing,
                    controlPoints = controlPoints,
                    linearProgress = { linearProgress.value },
                    isReturning = { returningPhase },
                    accent = accent,
                    gridColor = gridColor,
                    onControlPointDrag = onControlPointDrag,
                    onControlPointDragEnd = onControlPointDragEnd,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp),
                )
                MorphMiniSceneCanvas(
                    enterEasing = enterEasing,
                    returnEasing = returnEasing,
                    blurRadiusScale = config.blurRhythm.blurRadiusScale,
                    linearProgress = { linearProgress.value },
                    isReturning = { returningPhase },
                    accent = accent,
                    cardGhostColor = cardGhostColor,
                    surfaceColor = surfaceColor,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(112.dp),
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(126.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                CurveCanvas(
                    enterEasing = enterEasing,
                    returnEasing = returnEasing,
                    controlPoints = controlPoints,
                    linearProgress = { linearProgress.value },
                    isReturning = { returningPhase },
                    accent = accent,
                    gridColor = gridColor,
                    onControlPointDrag = onControlPointDrag,
                    onControlPointDragEnd = onControlPointDragEnd,
                    modifier = Modifier
                        .weight(1.05f)
                        .fillMaxSize(),
                )
                MorphMiniSceneCanvas(
                    enterEasing = enterEasing,
                    returnEasing = returnEasing,
                    blurRadiusScale = config.blurRhythm.blurRadiusScale,
                    linearProgress = { linearProgress.value },
                    isReturning = { returningPhase },
                    accent = accent,
                    cardGhostColor = cardGhostColor,
                    surfaceColor = surfaceColor,
                    modifier = Modifier
                        .weight(1.1f)
                        .fillMaxSize(),
                )
            }
        }
    }
}

@Composable
private fun CurveCanvas(
    enterEasing: androidx.compose.animation.core.Easing,
    returnEasing: androidx.compose.animation.core.Easing,
    controlPoints: FloatArray,
    linearProgress: () -> Float,
    isReturning: () -> Boolean,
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
                .pointerInput(padPx, hitRadiusPx) {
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
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)),
            )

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

            // Curve path sampled directly from enterEasing
            val path = Path()
            val segments = 40
            for (i in 0..segments) {
                val t = i / segments.toFloat()
                val y = enterEasing.transform(t).coerceIn(0f, 1f)
                val pt = point(t, y)
                if (i == 0) path.moveTo(pt.x, pt.y) else path.lineTo(pt.x, pt.y)
            }
            drawPath(
                path = path,
                color = accent,
                style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round),
            )

            // Active tracer dot
            val t = linearProgress().coerceIn(0f, 1f)
            val easedY = if (isReturning()) {
                1f - returnEasing.transform(1f - t)
            } else {
                enterEasing.transform(t)
            }.coerceIn(0f, 1f)
            val dotCenter = point(t, easedY)
            drawCircle(color = accent.copy(alpha = 0.25f), radius = 7.dp.toPx(), center = dotCenter)
            drawCircle(color = accent, radius = 3.8.dp.toPx(), center = dotCenter)
        }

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
    enterEasing: androidx.compose.animation.core.Easing,
    returnEasing: androidx.compose.animation.core.Easing,
    blurRadiusScale: Float,
    linearProgress: () -> Float,
    isReturning: () -> Boolean,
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

        val rawT = linearProgress().coerceIn(0f, 1f)
        val morph = if (isReturning()) {
            1f - returnEasing.transform(1f - rawT)
        } else {
            enterEasing.transform(rawT)
        }.coerceIn(0f, 1f)

        // Background feed ghost cards (soften proportionally to blurRadiusScale)
        val innerPad = 6.dp.toPx()
        val gap = 5.dp.toPx()
        val colW = ((frameW - innerPad * 2f - gap) / 2f).coerceAtLeast(4f)
        val cardH = ((frameH - innerPad * 2f - gap) / 2f).coerceAtLeast(4f)
        val bgAlpha = lerp(1f, (1f - 0.72f * blurRadiusScale).coerceIn(0.18f, 0.75f), morph)
        val ghostCorner = CornerRadius(6.dp.toPx(), 6.dp.toPx())
        drawRoundRect(
            color = cardGhostColor.copy(alpha = cardGhostColor.alpha * bgAlpha),
            topLeft = Offset(pad + innerPad + colW + gap, pad + innerPad),
            size = Size(colW, cardH),
            cornerRadius = ghostCorner,
        )
        drawRoundRect(
            color = cardGhostColor.copy(alpha = cardGhostColor.alpha * bgAlpha),
            topLeft = Offset(pad + innerPad, pad + innerPad + cardH + gap),
            size = Size(colW, cardH),
            cornerRadius = ghostCorner,
        )
        drawRoundRect(
            color = cardGhostColor.copy(alpha = cardGhostColor.alpha * bgAlpha),
            topLeft = Offset(pad + innerPad + colW + gap, pad + innerPad + cardH + gap),
            size = Size(colW, cardH),
            cornerRadius = ghostCorner,
        )

        // Hero card morphing from top-left slot -> full mini screen
        val startLeft = pad + innerPad
        val startTop = pad + innerPad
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
            val barH = (curH * 0.42f).coerceAtLeast(2f)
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
