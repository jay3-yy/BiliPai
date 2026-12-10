// 文件路径: feature/video/ui/components/DanmakuSendDialog.kt
package com.android.purebilibili.feature.video.ui.components

import androidx.compose.foundation.text.handwriting.handwritingHandler
import com.android.purebilibili.core.ui.AppContentColors

import com.android.purebilibili.core.ui.components.AppColorPicker
import androidx.compose.ui.graphics.toArgb
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppText

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import com.android.purebilibili.core.ui.components.appVerticalScroll as verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.ui.components.AppCheckbox
import com.android.purebilibili.core.ui.components.AppCircularProgressIndicator
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppTextButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.material.icons.outlined.TextFormat
import androidx.compose.material.icons.outlined.Send
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R
import androidx.compose.ui.platform.LocalContext

internal data class DanmakuSendSelectionState(
    val color: Int,
    val mode: Int,
    val fontSize: Int
)

internal fun resolveDanmakuSendSelectionState(
    initialColor: Int,
    initialMode: Int,
    initialFontSize: Int,
    colorOptions: List<Int>,
    modeOptions: List<Int>,
    fontSizeOptions: List<Int>
): DanmakuSendSelectionState {
    val fallbackColor = 16777215.takeIf { it in colorOptions } ?: colorOptions.firstOrNull() ?: 16777215
    val fallbackMode = 1.takeIf { it in modeOptions } ?: modeOptions.firstOrNull() ?: 1
    val fallbackFontSize = 25.takeIf { it in fontSizeOptions } ?: fontSizeOptions.firstOrNull() ?: 25
    return DanmakuSendSelectionState(
        color = initialColor.takeIf {
            it in colorOptions || it in 0..0xFFFFFF || it == DANMAKU_SEND_VIP_GRADUAL_COLOR
        } ?: fallbackColor,
        mode = initialMode.takeIf { it in modeOptions } ?: fallbackMode,
        fontSize = initialFontSize.takeIf { it in fontSizeOptions } ?: fallbackFontSize
    )
}

/**
 * 弹幕发送对话框
 *
 * 提供弹幕输入、颜色选择、位置/大小设置功能
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun DanmakuSendDialog(
    visible: Boolean,
    onDismiss: () -> Unit,
    onSend: (message: String, color: Int, mode: Int, fontSize: Int, attentionCommand: Boolean) -> Unit,
    isSending: Boolean = false,
    initialColor: Int = 16777215,
    initialMode: Int = 1,
    initialFontSize: Int = 25,
    initialText: String = "",
    initialAttentionCommand: Boolean = false,
    attentionCommandAvailable: Boolean = true,
    vipColorAvailable: Boolean = false,
    onDraftChange: (String, Boolean) -> Unit = { _, _ -> },
    onSelectionChange: (color: Int, mode: Int, fontSize: Int) -> Unit = { _, _, _ -> },
    topReservedSpace: Dp = 0.dp,
    modifier: Modifier = Modifier
) {
    var nativeClosing by remember { mutableStateOf(false) }
    val latestVisible by rememberUpdatedState(visible)
    val latestDismiss by rememberUpdatedState(onDismiss)
    LaunchedEffect(visible) {
        nativeClosing = false
    }
    val inputActive = visible
    com.android.purebilibili.core.ui.AppModalBottomSheet(
        visible = inputActive,
        onDismissStarted = { nativeClosing = true },
        onDismissRequest = { if (latestVisible) latestDismiss() },
        modifier = modifier,
        presentationOverride = com.android.purebilibili.core.ui.AppModalPresentation.BottomSheet,
        dragHandle = null,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp),
        fullWidth = true,
    ) {
        DanmakuSendDialogContent(
            visible = inputActive && !nativeClosing,
            onSend = { message, color, mode, size, attention ->
                if (inputActive && !nativeClosing) onSend(message, color, mode, size, attention)
            },
            isSending = isSending,
            initialColor = initialColor,
            initialMode = initialMode,
            initialFontSize = initialFontSize,
            initialText = initialText,
            initialAttentionCommand = initialAttentionCommand,
            attentionCommandAvailable = attentionCommandAvailable,
            vipColorAvailable = vipColorAvailable,
            onDraftChange = onDraftChange,
            onSelectionChange = onSelectionChange,
            topReservedSpace = topReservedSpace,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
internal fun DanmakuSendDialogContent(
    visible: Boolean,
    onSend: (message: String, color: Int, mode: Int, fontSize: Int, attentionCommand: Boolean) -> Unit,
    isSending: Boolean = false,
    initialColor: Int = 16777215,
    initialMode: Int = 1,
    initialFontSize: Int = 25,
    initialText: String = "",
    initialAttentionCommand: Boolean = false,
    attentionCommandAvailable: Boolean = true,
    vipColorAvailable: Boolean = false,
    onDraftChange: (String, Boolean) -> Unit = { _, _ -> },
    onSelectionChange: (color: Int, mode: Int, fontSize: Int) -> Unit = { _, _, _ -> },
    topReservedSpace: Dp = 0.dp,
    modifier: Modifier = Modifier
) {
    val lfmtSendCtx = LocalContext.current
    val colorOptions = remember(lfmtSendCtx) { danmakuSendColorOptions(lfmtSendCtx) }
    val modeOptions = remember(lfmtSendCtx) { danmakuSendModeOptions(lfmtSendCtx) }
    val fontSizeOptions = remember(lfmtSendCtx) { danmakuSendFontSizeOptions(lfmtSendCtx) }
    val inputState = androidx.compose.foundation.text.input.rememberTextFieldState(initialText)
    val text = inputState.text.toString()
    val latestDraftChange by rememberUpdatedState(onDraftChange)
    var selectedColor by rememberSaveable { mutableIntStateOf(initialColor) }
    var selectedMode by rememberSaveable { mutableIntStateOf(initialMode) }
    var selectedFontSize by rememberSaveable { mutableIntStateOf(initialFontSize) }
    var attentionCommandChecked by rememberSaveable { mutableStateOf(initialAttentionCommand) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showAdvancedOptions by rememberSaveable { mutableStateOf(false) }
    var showCustomColorPicker by remember { mutableStateOf(false) }
    var lastKeyboardHeight by remember { mutableIntStateOf(0) }
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    val windowFocused = androidx.compose.ui.platform.LocalWindowInfo.current.isWindowFocused
    val density = androidx.compose.ui.platform.LocalDensity.current
    val keyboardHeight = (WindowInsets.ime.getBottom(density) - WindowInsets.navigationBars.getBottom(density))
        .coerceAtLeast(0)
    LaunchedEffect(keyboardHeight) {
        if (keyboardHeight > 0) lastKeyboardHeight = keyboardHeight
    }
    DisposableEffect(keyboardController, focusManager) {
        onDispose {
            focusManager.clearFocus(force = true)
            keyboardController?.hide()
        }
    }

    var inputWasVisible by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(visible) {
        if (!visible) {
            inputWasVisible = false
        } else if (!inputWasVisible) {
            inputWasVisible = true
            val selection = resolveDanmakuSendSelectionState(
                if (initialColor == DANMAKU_SEND_VIP_GRADUAL_COLOR && !vipColorAvailable) 0xFFFFFF else initialColor,
                initialMode, initialFontSize,
                colorOptions.map { it.value }, modeOptions.map { it.value }, fontSizeOptions.map { it.value },
            )
            inputState.edit { replace(0, length, initialText) }
            selectedColor = selection.color
            selectedMode = selection.mode
            selectedFontSize = selection.fontSize
            attentionCommandChecked = initialAttentionCommand
            showSettings = false
            showAdvancedOptions = false
        }
    }
    LaunchedEffect(visible, showSettings, showCustomColorPicker, windowFocused, isSending) {
        if (!visible || showSettings || showCustomColorPicker || isSending) {
            focusManager.clearFocus(force = true)
            keyboardController?.hide()
        } else if (windowFocused) {
            withFrameNanos { }
            focusRequester.requestFocus()
            keyboardController?.show()
        }
    }
    val latestSelectionChange by rememberUpdatedState(onSelectionChange)
    LaunchedEffect(selectedColor, selectedMode, selectedFontSize, visible) {
        if (visible) latestSelectionChange(selectedColor, selectedMode, selectedFontSize)
    }
    LaunchedEffect(inputState, visible) {
        if (visible) androidx.compose.runtime.snapshotFlow { inputState.text.toString() }
            .collect { latestDraftChange(it, attentionCommandChecked) }
    }
    val sendMessage = {
        if (visible && text.isNotBlank() && !isSending) {
            onSend(text.trim(), selectedColor, selectedMode, selectedFontSize,
                attentionCommandChecked && attentionCommandAvailable)
        }
    }
    val availableHeight = (LocalConfiguration.current.screenHeightDp.dp - topReservedSpace)
        .coerceAtLeast(1.dp)
    val panelHeight = maxOf(
        if (com.android.purebilibili.core.util.LocalWindowSizeClass.current.isTablet) 300.dp else 170.dp,
        with(density) { lastKeyboardHeight.toDp() },
    )
    // 输入栏和样式面板共用布局；材质、文字和选中态由当前玻璃 / 原生主题提供。
    Column(
        modifier = modifier
            .heightIn(max = availableHeight)
            .then(if (showSettings) Modifier else Modifier.imePadding())
            .navigationBarsPadding(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppIconButton(
                onClick = { showSettings = !showSettings },
                enabled = visible && !isSending,
                modifier = Modifier.size(48.dp).testTag("danmaku_compact_style_toggle"),
            ) {
                AppIcon(
                    Icons.Outlined.TextFormat,
                    contentDescription = stringResource(R.string.w9v_danmaku_style),
                    tint = if (showSettings) AppContentColors.accent() else AppContentColors.secondaryText(),
                )
            }
            com.android.purebilibili.core.ui.ProvideAppHapticScene(com.android.purebilibili.core.ui.AppHapticScene.TEXT) {
                androidx.compose.foundation.text.BasicTextField(
                    state = inputState,
                    inputTransformation = androidx.compose.foundation.text.input.InputTransformation {
                        if (length > 100) revertAllChanges()
                    },
                    modifier = Modifier.weight(1f)
                        .padding(start = 12.dp)
                        .heightIn(min = 48.dp)
                        .testTag("danmaku_compact_input")
                        .focusRequester(focusRequester)
                        .handwritingHandler()
                        .pointerInput(isSending) {
                            if (!isSending) {
                                awaitEachGesture {
                                    awaitFirstDown(requireUnconsumed = false)
                                    showSettings = false
                                }
                            }
                        },
                    enabled = visible && !isSending,
                    readOnly = showSettings || showCustomColorPicker,
                    lineLimits = androidx.compose.foundation.text.input.TextFieldLineLimits.SingleLine,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = AppContentColors.primaryText()),
                    cursorBrush = androidx.compose.ui.graphics.SolidColor(AppContentColors.accent()),
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                        imeAction = androidx.compose.ui.text.input.ImeAction.Send,
                    ),
                    onKeyboardAction = { sendMessage() },
                    decorator = { field ->
                        Box(contentAlignment = Alignment.CenterStart) {
                            if (text.isEmpty()) AppText(
                                stringResource(R.string.w9v_enter_danmaku_content),
                                color = AppContentColors.secondaryText(),
                                style = MaterialTheme.typography.bodyLarge,
                                maxLines = 1,
                            )
                            field()
                        }
                    },
                )
            }
            if (text.isNotEmpty() && !isSending) AppIconButton(
                onClick = { inputState.edit { replace(0, length, "") } },
                modifier = Modifier.size(36.dp),
            ) { AppIcon(Icons.Outlined.Close, contentDescription = stringResource(R.string.w9v_clear)) }
            AppIconButton(
                onClick = sendMessage,
                enabled = visible && text.isNotBlank() && !isSending,
                modifier = Modifier.size(48.dp).testTag("danmaku_compact_send"),
            ) {
                if (isSending) AppCircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                else AppIcon(
                    Icons.Outlined.Send,
                    contentDescription = stringResource(R.string.w9v_send_danmaku),
                    tint = if (text.isNotBlank()) AppContentColors.accent() else AppContentColors.secondaryText(),
                )
            }
        }
        if (showSettings) {
            com.android.purebilibili.core.ui.components.AppHorizontalDivider()
            Column(
                modifier = Modifier.weight(1f, fill = false)
                    .height(panelHeight)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .testTag("danmaku_compact_style_panel"),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                DanmakuCompactOptionRow(stringResource(R.string.w9v_danmaku_font_size)) {
                    fontSizeOptions.forEach { option ->
                        DanmakuCompactOption(option.label, selectedFontSize == option.value,
                            onClick = { selectedFontSize = option.value })
                    }
                }
                DanmakuCompactOptionRow(stringResource(R.string.w9v_danmaku_style)) {
                    modeOptions.forEach { option ->
                        DanmakuCompactOption(option.label, selectedMode == option.value,
                            onClick = { selectedMode = option.value })
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    AppText(stringResource(R.string.w9v_danmaku_color), style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(top = 10.dp))
                    DanmakuCompactColorGrid(
                        selectedColor = selectedColor,
                        onColorSelected = { selectedColor = it },
                        onCustomColor = { showCustomColorPicker = true },
                        vipColorAvailable = vipColorAvailable,
                        modifier = Modifier.weight(1f),
                    )
                }
                if (attentionCommandAvailable) {
                    AppTextButton(onClick = { showAdvancedOptions = !showAdvancedOptions }) {
                        AppText(stringResource(if (showAdvancedOptions) R.string.w9v_collapse_send_options else R.string.w9v_more_send_options))
                    }
                    if (showAdvancedOptions) Row(verticalAlignment = Alignment.CenterVertically) {
                        AppCheckbox(
                            checked = attentionCommandChecked,
                            onCheckedChange = {
                                attentionCommandChecked = it
                                onDraftChange(text, it)
                            },
                        )
                        AppText(stringResource(R.string.w9v_danmaku_follow_button))
                    }
                }
            }
        }
    }
    if (visible && showCustomColorPicker) {
        DanmakuCustomColorPickerDialog(
            initialColor = if (selectedColor >= 0) selectedColor else 0x66CCFF,
            onConfirm = { selectedColor = it; showCustomColorPicker = false },
            onDismiss = { showCustomColorPicker = false },
        )
    }
}

@Composable
private fun DanmakuCompactOptionRow(label: String, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppText(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(end = 11.dp))
        content()
    }
}

@Composable
private fun RowScope.DanmakuCompactOption(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier.weight(1f)
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(8.dp))
            .background(if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh)
            .selectable(selected, role = androidx.compose.ui.semantics.Role.RadioButton, onClick = onClick)
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        AppText(label, color = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else AppContentColors.secondaryText(),
            style = MaterialTheme.typography.bodyMedium, maxLines = 1)
    }
}

/**
 * 自定义弹幕颜色：Miuix HSV 取色器 / Material 原生滑杆 + #RRGGBB 输入，确认时保存 RGB。
 */
@Composable
internal fun DanmakuCustomColorPickerDialog(
    initialColor: Int,
    onConfirm: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val initialOpaque = initialColor or 0xFF000000.toInt()
    var pendingColor by remember(initialOpaque) { mutableStateOf(Color(initialOpaque)) }
    var hexInput by remember(initialOpaque) { mutableStateOf("#%06X".format(initialOpaque and 0xFFFFFF)) }
    val parsedColorArgb = com.android.purebilibili.core.store.AudioLyricsSettingsStore.parseHexColorArgb(hexInput)
    val pickerRgb = pendingColor.toArgb() and 0xFFFFFF

    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { AppText(stringResource(R.string.w9v_custom_danmaku_color_title)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                AppColorPicker(
                    color = pendingColor,
                    onColorChanged = { picked ->
                        pendingColor = picked
                        hexInput = "#%06X".format(picked.toArgb() and 0xFFFFFF)
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                com.android.purebilibili.core.ui.components.AppTextField(
                    value = hexInput,
                    onValueChange = { raw ->
                        hexInput = raw
                        com.android.purebilibili.core.store.AudioLyricsSettingsStore
                            .parseHexColorArgb(raw)
                            ?.let { pendingColor = Color(it.toInt()) }
                    },
                    label = stringResource(R.string.w9v_hex_color_label),
                    placeholder = "#FFFFFF",
                    singleLine = true,
                    isError = parsedColorArgb == null,
                    supportingText = if (parsedColorArgb == null) {
                        { AppText(stringResource(R.string.w9v_hex_color_error), color = MaterialTheme.colorScheme.error) }
                    } else null,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            AppTextButton(
                enabled = parsedColorArgb != null,
                onClick = {
                    val confirmedRgb = (parsedColorArgb?.toInt() ?: pickerRgb) and 0xFFFFFF
                    onConfirm(confirmedRgb)
                }
            ) {
                AppText(stringResource(R.string.w9v_confirm))
            }
        },
        dismissButton = {
            AppTextButton(onClick = onDismiss) {
                AppText(stringResource(R.string.w9v_cancel))
            }
        }
    )
}
