package com.android.purebilibili.core.ui.components

import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R
import com.android.purebilibili.core.ui.common.CompactIconButtonSlot
import com.android.purebilibili.core.ui.components.appHorizontalScroll as horizontalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.UnfoldMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.store.normalizeLongPressSpeed
import com.android.purebilibili.core.store.parseNewPlaybackSpeedOption
import com.android.purebilibili.core.store.parseLongPressSpeedInput
import com.android.purebilibili.core.ui.AppSemanticIconFamily
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.currentAppSemanticIconFamily
import com.android.purebilibili.core.ui.rememberAppPhosphorIconOrNull
import com.android.purebilibili.core.ui.toCachedImageVector
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.CallOutMenu
import top.yukonga.miuix.kmp.icon.symbol.Ok as NativeCheck
import top.yukonga.miuix.kmp.symbol.SymbolWeights
import kotlin.math.roundToInt
import com.android.purebilibili.core.ui.AppDialogAction

fun formatPlaybackSpeed(speed: Float): String {
    val hundredths = (speed * 100f).roundToInt()
    val value = hundredths / 100f
    return if (hundredths % 100 == 0) "${value.toInt()}x" else "${value}x"
}

private val LONG_PRESS_SPEED_PRESETS = listOf(1.5f, 2f, 3f, 4f, 6f, 8f)

// Shared interaction change for every material and player/settings caller: edit the value
// directly; presets live in the editor instead of duplicating a slider on the page.
@Composable
fun LongPressSpeedPreferenceControl(
    currentSpeed: Float,
    onSpeedChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    title: String? = stringResource(R.string.w8s_speed_long_press_title),
    subtitle: String? = null,
    titleTrailingContent: (@Composable () -> Unit)? = null,
) {
    val displayedSpeed = normalizeLongPressSpeed(currentSpeed)
    val rowTextStyles = rememberAppPreferenceRowTextStyles()
    var showSpeedEditor by rememberSaveable { mutableStateOf(false) }
    var speedInput by rememberSaveable { mutableStateOf("") }
    val useGlassAnchorMenu = appGlassMenuAvailable()
    var glassMenuExpanded by rememberSaveable { mutableStateOf(false) }
    val openCustomEditor = {
        speedInput = formatPlaybackSpeed(displayedSpeed).removeSuffix("x")
        showSpeedEditor = true
    }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (useGlassAnchorMenu) {
                        Modifier.clickable { glassMenuExpanded = true }
                    } else Modifier,
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                if (title != null) {
                    if (titleTrailingContent == null) {
                        AppText(
                            text = title,
                            style = rowTextStyles.title,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AppText(text = title, style = rowTextStyles.title,
                                color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                            titleTrailingContent()
                        }
                    }
                }
                if (subtitle != null) {
                    AppText(
                        text = subtitle,
                        style = rowTextStyles.subtitle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (useGlassAnchorMenu) {
                val valueTextStyle = if (
                    com.android.purebilibili.core.theme.LocalAppUiStyle.current == com.android.purebilibili.core.theme.AppUiStyle.MIUIX ||
                    com.android.purebilibili.core.ui.rememberResolvedAppListItemStyle() == com.android.purebilibili.core.ui.AppListItemStyle.NATIVE
                ) {
                    MaterialTheme.typography.bodySmall
                } else MaterialTheme.typography.bodyMedium
                val valueTint = com.android.purebilibili.core.ui.AppContentColors.secondaryText()
                val selectSpeedDesc = stringResource(R.string.w8s_speed_long_press_select_desc, formatPlaybackSpeed(displayedSpeed))
                AppGlassMenuAnchor(
                    onOpen = { glassMenuExpanded = true },
                    modifier = Modifier
                        .heightIn(min = 32.dp)
                        .semantics {
                            contentDescription = selectSpeedDesc
                        },
                ) {
                    Row(
                        modifier = Modifier
                            .heightIn(min = 32.dp)
                            .padding(start = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AppText(
                            text = formatPlaybackSpeed(displayedSpeed),
                            style = valueTextStyle,
                            color = valueTint,
                            maxLines = 1,
                        )
                        Spacer(Modifier.width(6.dp))
                        val phosphorUnfold = rememberAppPhosphorIconOrNull("UnfoldMore")
                        val useMiuixIcons = phosphorUnfold == null && currentAppSemanticIconFamily() == AppSemanticIconFamily.MIUIX
                        Icon(
                            imageVector = phosphorUnfold
                                ?: if (useMiuixIcons) MiuixIcons.Symbol.CallOutMenu.toCachedImageVector(SymbolWeights.Light) else Icons.Default.UnfoldMore,
                            contentDescription = null,
                            tint = valueTint,
                            modifier = if (useMiuixIcons) Modifier.size(width = 10.dp, height = 16.dp) else Modifier.size(16.dp),
                        )
                    }
                    AppGlassMenu(
                        expanded = glassMenuExpanded,
                        onDismissRequest = { glassMenuExpanded = false },
                        title = title ?: stringResource(R.string.w8s_speed_long_press_title),
                        useAvailableHeight = true,
                    ) {
                        Column {
                            val isCustom = displayedSpeed !in LONG_PRESS_SPEED_PRESETS
                            LONG_PRESS_SPEED_PRESETS.forEach { preset ->
                                val selected = displayedSpeed == preset
                                AppDropdownMenuItem(
                                    text = { AppText(formatPlaybackSpeed(preset)) },
                                    trailingIcon = if (selected) {
                                        {
                                            val phosphorCheck = rememberAppPhosphorIconOrNull("Check")
                                            val useMiuixIcons = phosphorCheck == null && currentAppSemanticIconFamily() == AppSemanticIconFamily.MIUIX
                                            Icon(
                                                imageVector = phosphorCheck
                                                    ?: if (useMiuixIcons) MiuixIcons.Symbol.NativeCheck.toCachedImageVector() else Icons.Default.Check,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    } else null,
                                    selected = selected,
                                    onClick = {
                                        onSpeedChange(preset)
                                        glassMenuExpanded = false
                                    },
                                )
                            }
                            AppDropdownMenuItem(
                                text = {
                                    AppText(
                                        if (isCustom) stringResource(R.string.w8s_speed_custom_value_format, formatPlaybackSpeed(displayedSpeed)) else stringResource(R.string.w8s_speed_custom_ellipsis),
                                    )
                                },
                                trailingIcon = if (isCustom) {
                                    {
                                        val phosphorCheck = rememberAppPhosphorIconOrNull("Check")
                                        val useMiuixIcons = phosphorCheck == null && currentAppSemanticIconFamily() == AppSemanticIconFamily.MIUIX
                                        Icon(
                                            imageVector = phosphorCheck
                                                ?: if (useMiuixIcons) MiuixIcons.Symbol.NativeCheck.toCachedImageVector() else Icons.Default.Check,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                } else null,
                                selected = isCustom,
                                onClick = {
                                    glassMenuExpanded = false
                                    openCustomEditor()
                                },
                            )
                        }
                    }
                }
            } else {
                val inputSpeedDesc = stringResource(R.string.w8s_speed_long_press_input_desc, formatPlaybackSpeed(displayedSpeed))
                AppTextButton(
                    onClick = openCustomEditor,
                    modifier = Modifier
                        .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                        .semantics {
                            contentDescription = inputSpeedDesc
                        },
                ) {
                    AppText(
                        text = formatPlaybackSpeed(displayedSpeed),
                        color = com.android.purebilibili.core.ui.AppContentColors.link(),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
    if (showSpeedEditor) {
        val candidate = parseLongPressSpeedInput(speedInput)
        AppAlertDialog(
            onDismissRequest = { showSpeedEditor = false },
            title = { AppText(stringResource(R.string.w8s_speed_long_press_input_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    AppTextField(
                        value = speedInput,
                        onValueChange = { speedInput = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = stringResource(R.string.w8s_speed_label),
                        placeholder = formatPlaybackSpeed(displayedSpeed),
                        isError = speedInput.isNotBlank() && candidate == null,
                        supportingText = { AppText(stringResource(R.string.w8s_speed_range_hint)) }
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LONG_PRESS_SPEED_PRESETS.forEach { preset ->
                            val selected = displayedSpeed == preset
                            AppSurface(
                                onClick = {
                                    onSpeedChange(preset)
                                    showSpeedEditor = false
                                },
                                shape = AppShapes.container(ContainerLevel.Card),
                                color = if (selected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                            ) {
                                Box(
                                    modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                        .padding(horizontal = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    AppText(
                                        text = formatPlaybackSpeed(preset),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimary
                                            else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                AppDialogAction(
                    onClick = {
                        candidate?.let { speed ->
                            onSpeedChange(speed)
                            showSpeedEditor = false
                        }
                    },
                    enabled = candidate != null
                ) {
                    AppText(stringResource(R.string.w8s_action_confirm))
                }
            },
            dismissButton = {
                AppDialogAction(onClick = { showSpeedEditor = false }) {
                    AppText(stringResource(R.string.w8s_action_cancel))
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlaybackSpeedPreferenceControl(
    currentSpeed: Float,
    options: List<Float>,
    onSpeedChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    title: String? = stringResource(R.string.w8s_speed_default_title),
    subtitle: String? = null,
    showCurrentValue: Boolean = true
) {
    val rowTextStyles = rememberAppPreferenceRowTextStyles()
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (title != null || subtitle != null || showCurrentValue) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    if (title != null) {
                        AppText(
                            text = title,
                            style = rowTextStyles.title,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    if (subtitle != null) {
                        AppText(
                            text = subtitle,
                            style = rowTextStyles.subtitle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (showCurrentValue) {
                    AppSurface(
                        shape = AppShapes.container(ContainerLevel.Pill),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        AppText(
                            text = formatPlaybackSpeed(currentSpeed),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            options.forEach { speed ->
                val selected = currentSpeed == speed
                AppSurface(
                    onClick = { onSpeedChange(speed) },
                    shape = AppShapes.container(ContainerLevel.Card),
                    color = if (selected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    AppText(
                        text = formatPlaybackSpeed(speed),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selected) MaterialTheme.colorScheme.onPrimary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlaybackSpeedOptionsPreferenceControl(
    options: List<Float>,
    defaultSpeed: Float,
    onAddSpeed: (Float) -> Unit,
    onRemoveSpeed: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var newSpeedInput by rememberSaveable { mutableStateOf("") }
    val candidate = parseNewPlaybackSpeedOption(newSpeedInput, options)
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        AppText(
            text = stringResource(R.string.w8s_speed_list_title),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
        AppText(
            text = stringResource(R.string.w8s_speed_list_desc),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            options.forEach { speed ->
                AppSurface(
                    shape = AppShapes.container(ContainerLevel.Card),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val roleSuffix = if (speed == defaultSpeed) stringResource(R.string.w8s_speed_default_suffix) else ""
                        AppText(
                            text = formatPlaybackSpeed(speed) + roleSuffix,
                            modifier = Modifier.padding(start = 12.dp),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        AppIconButton(
                            onClick = { onRemoveSpeed(speed) },
                            enabled = speed != 1f,
                            modifier = CompactIconButtonSlot
                        ) {
                            AppIcon(
                                imageVector = Icons.Default.Close,
                                contentDescription = stringResource(R.string.w8s_speed_remove_desc, formatPlaybackSpeed(speed))
                            )
                        }
                    }
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppTextField(
                value = newSpeedInput,
                onValueChange = { newSpeedInput = it },
                modifier = Modifier.weight(1f),
                label = stringResource(R.string.w8s_speed_add_label),
                isError = newSpeedInput.isNotBlank() && candidate == null,
                supportingText = if (newSpeedInput.isNotBlank() && candidate == null) {
                    { AppText(stringResource(R.string.w8s_speed_add_error)) }
                } else null
            )
            AppButton(
                onClick = {
                    candidate?.let { speed ->
                        onAddSpeed(speed)
                        newSpeedInput = ""
                    }
                },
                enabled = candidate != null,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                AppText(stringResource(R.string.w8s_action_add))
            }
        }
    }
}
