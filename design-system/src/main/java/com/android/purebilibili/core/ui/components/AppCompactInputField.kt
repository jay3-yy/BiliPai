package com.android.purebilibili.core.ui.components

import com.android.purebilibili.core.ui.liquidglass.primitives.GlassCapsuleShape
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.theme.AppUiStyle
import com.android.purebilibili.core.theme.LocalAppUiStyle
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppSurfaceTokens

/** Compact inline input without clipping a native field's 56dp decoration/minimum height. */
@Composable
fun AppCompactInputField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    height: Dp = 40.dp,
    containerColor: Color = AppSurfaceTokens.searchContainer(),
    shape: Shape = if (LocalAppUiStyle.current == AppUiStyle.MIUIX) RoundedCornerShape(12.dp) else CircleShape,
    readOnly: Boolean = false,
    singleLine: Boolean = true,
    maxLines: Int = if (singleLine) 1 else 4,
    focusRequester: FocusRequester? = null,
    autoFocusEnabled: Boolean = false,
    interactionSource: androidx.compose.foundation.interaction.MutableInteractionSource? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
) {
    val requester = focusRequester ?: remember { FocusRequester() }
    LaunchedEffect(requester, autoFocusEnabled) {
        if (autoFocusEnabled) requester.requestFocus()
    }
    if (com.android.purebilibili.core.ui.isMiuixNonGlassEnabled()) {
        // 原生输入框自行测量文字与边距，不把玻璃输入框的固定高度或胶囊形状带入此分支。
        com.android.purebilibili.core.ui.ProvideAppHapticScene(com.android.purebilibili.core.ui.AppHapticScene.TEXT) {
            top.yukonga.miuix.kmp.basic.TextField(
                value = value,
                onValueChange = onValueChange,
                modifier = modifier.heightIn(min = height).focusRequester(requester),
                label = placeholder,
                useLabelAsPlaceholder = true,
                readOnly = readOnly,
                singleLine = singleLine,
                maxLines = maxLines,
                interactionSource = interactionSource,
                keyboardOptions = keyboardOptions,
                keyboardActions = keyboardActions,
                leadingIcon = leadingIcon,
                trailingIcon = trailingIcon,
                colors = top.yukonga.miuix.kmp.basic.TextFieldDefaults.textFieldColors(
                    backgroundColor = if (containerColor == AppSurfaceTokens.searchContainer()) {
                        AppSurfaceTokens.searchContainer()
                    } else containerColor,
                ),
            )
        }
        return
    }
    val isGlass = com.android.purebilibili.core.ui.rememberAppThemeRenderer() ==
        com.android.purebilibili.core.ui.AppThemeRenderer.LIQUID_GLASS
    val effectiveShape = if (isGlass) GlassCapsuleShape else shape
    val effectiveContainerColor = if (isGlass && containerColor == AppSurfaceTokens.searchContainer()) {
        com.android.purebilibili.core.ui.renderer.glass.AppGlassTokens.neutralPillFill()
    } else containerColor
    val glassBorderModifier = if (isGlass) {
        Modifier.border(
            com.android.purebilibili.core.ui.renderer.glass.AppGlassTokens.SpecularBorderWidth,
            com.android.purebilibili.core.ui.renderer.glass.AppGlassTokens.cardRimColor(),
            effectiveShape,
        )
    } else Modifier
    val textColor = AppContentColors.primaryText()
    com.android.purebilibili.core.ui.ProvideAppHapticScene(com.android.purebilibili.core.ui.AppHapticScene.TEXT) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = modifier
                .heightIn(min = height)
                .clip(effectiveShape)
                .background(effectiveContainerColor)
                .then(glassBorderModifier)
                .focusRequester(requester),
            readOnly = readOnly,
            singleLine = singleLine,
            maxLines = maxLines,
            textStyle = MaterialTheme.typography.bodyMedium.copy(color = textColor),
            cursorBrush = SolidColor(AppContentColors.accent()),
            interactionSource = interactionSource,
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            decorationBox = { innerTextField ->
                AppCompactInputDecoration(
                    height, placeholder, value.isEmpty(), leadingIcon, trailingIcon, innerTextField,
                )
            },
        )
    }
}

@Composable
fun AppCompactSearchInputField(
    state: TextFieldState,
    onSearch: () -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    height: Dp = 40.dp,
    leadingIcon: (@Composable () -> Unit)? = null,
) {
    val keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search)
    com.android.purebilibili.core.ui.ProvideAppHapticScene(com.android.purebilibili.core.ui.AppHapticScene.TEXT) {
        if (com.android.purebilibili.core.ui.isMiuixNonGlassEnabled()) {
            top.yukonga.miuix.kmp.basic.TextField(
                state = state,
                modifier = modifier.heightIn(min = height),
                label = placeholder,
                useLabelAsPlaceholder = true,
                lineLimits = TextFieldLineLimits.SingleLine,
                keyboardOptions = keyboardOptions,
                onKeyboardAction = { onSearch() },
                leadingIcon = leadingIcon,
                colors = top.yukonga.miuix.kmp.basic.TextFieldDefaults.textFieldColors(
                    backgroundColor = AppSurfaceTokens.searchContainer(),
                ),
            )
        } else {
            val isGlass = com.android.purebilibili.core.ui.rememberAppThemeRenderer() ==
                com.android.purebilibili.core.ui.AppThemeRenderer.LIQUID_GLASS
            val bgColor = if (isGlass) {
                com.android.purebilibili.core.ui.renderer.glass.AppGlassTokens.neutralPillFill()
            } else AppSurfaceTokens.searchContainer()
            val glassBorder = if (isGlass) {
                Modifier.border(
                    com.android.purebilibili.core.ui.renderer.glass.AppGlassTokens.SpecularBorderWidth,
                    com.android.purebilibili.core.ui.renderer.glass.AppGlassTokens.cardRimColor(),
                    GlassCapsuleShape,
                )
            } else Modifier
            BasicTextField(
                state = state,
                modifier = modifier
                    .heightIn(min = height)
                    .clip(if (isGlass) GlassCapsuleShape else CircleShape)
                    .background(bgColor)
                    .then(glassBorder),
                lineLimits = TextFieldLineLimits.SingleLine,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = AppContentColors.primaryText()),
                cursorBrush = SolidColor(AppContentColors.accent()),
                keyboardOptions = keyboardOptions,
                onKeyboardAction = { onSearch() },
                decorator = { innerTextField ->
                    AppCompactInputDecoration(
                        height, placeholder, state.text.isEmpty(), leadingIcon, null, innerTextField,
                    )
                },
            )
        }
    }
}

@Composable
private fun AppCompactInputDecoration(
    height: Dp,
    placeholder: String,
    isEmpty: Boolean,
    leadingIcon: (@Composable () -> Unit)?,
    trailingIcon: (@Composable () -> Unit)?,
    innerTextField: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = height)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leadingIcon != null) {
            Box(Modifier.size(height), contentAlignment = Alignment.Center) { leadingIcon() }
        }
        Box(
            modifier = Modifier.weight(1f).padding(vertical = 8.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (isEmpty) {
                AppText(
                    placeholder,
                    style = MaterialTheme.typography.bodyMedium,
                    color = AppContentColors.secondaryText(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            innerTextField()
        }
        if (trailingIcon != null) {
            Box(Modifier.size(height), contentAlignment = Alignment.Center) { trailingIcon() }
        }
    }
}

/** 保留原生输入框的布局与配色，同时允许调用方持有光标和选区。 */
@Composable
fun AppCompactInputField(
    value: androidx.compose.ui.text.input.TextFieldValue,
    onValueChange: (androidx.compose.ui.text.input.TextFieldValue) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    height: Dp = 40.dp,
    containerColor: Color = AppSurfaceTokens.searchContainer(),
    shape: Shape = if (LocalAppUiStyle.current == AppUiStyle.MIUIX) RoundedCornerShape(12.dp) else CircleShape,
    readOnly: Boolean = false,
    singleLine: Boolean = true,
    maxLines: Int = if (singleLine) 1 else 4,
    focusRequester: FocusRequester? = null,
    autoFocusEnabled: Boolean = false,
    interactionSource: androidx.compose.foundation.interaction.MutableInteractionSource? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
) {
    val requester = focusRequester ?: remember { FocusRequester() }
    LaunchedEffect(requester, autoFocusEnabled) {
        if (autoFocusEnabled) requester.requestFocus()
    }
    if (com.android.purebilibili.core.ui.isMiuixNonGlassEnabled()) {
        // 原生输入框自行测量文字与边距，不把玻璃输入框的固定高度或胶囊形状带入此分支。
        com.android.purebilibili.core.ui.ProvideAppHapticScene(com.android.purebilibili.core.ui.AppHapticScene.TEXT) {
            top.yukonga.miuix.kmp.basic.TextField(
                value = value,
                onValueChange = onValueChange,
                modifier = modifier.heightIn(min = height).focusRequester(requester),
                label = placeholder,
                useLabelAsPlaceholder = true,
                readOnly = readOnly,
                singleLine = singleLine,
                maxLines = maxLines,
                interactionSource = interactionSource,
                keyboardOptions = keyboardOptions,
                keyboardActions = keyboardActions,
                leadingIcon = leadingIcon,
                trailingIcon = trailingIcon,
                colors = top.yukonga.miuix.kmp.basic.TextFieldDefaults.textFieldColors(
                    backgroundColor = if (containerColor == AppSurfaceTokens.searchContainer()) {
                        AppSurfaceTokens.searchContainer()
                    } else containerColor,
                ),
            )
        }
        return
    }
    val isGlass = com.android.purebilibili.core.ui.rememberAppThemeRenderer() ==
        com.android.purebilibili.core.ui.AppThemeRenderer.LIQUID_GLASS
    val effectiveShape = if (isGlass) GlassCapsuleShape else shape
    val effectiveContainerColor = if (isGlass && containerColor == AppSurfaceTokens.searchContainer()) {
        com.android.purebilibili.core.ui.renderer.glass.AppGlassTokens.neutralPillFill()
    } else containerColor
    val glassBorderModifier = if (isGlass) {
        Modifier.border(
            com.android.purebilibili.core.ui.renderer.glass.AppGlassTokens.SpecularBorderWidth,
            com.android.purebilibili.core.ui.renderer.glass.AppGlassTokens.cardRimColor(),
            effectiveShape,
        )
    } else Modifier
    val textColor = AppContentColors.primaryText()
    com.android.purebilibili.core.ui.ProvideAppHapticScene(com.android.purebilibili.core.ui.AppHapticScene.TEXT) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = modifier
                .heightIn(min = height)
                .clip(effectiveShape)
                .background(effectiveContainerColor)
                .then(glassBorderModifier)
                .focusRequester(requester),
            readOnly = readOnly,
            singleLine = singleLine,
            maxLines = maxLines,
            textStyle = MaterialTheme.typography.bodyMedium.copy(color = textColor),
            cursorBrush = SolidColor(AppContentColors.accent()),
            interactionSource = interactionSource,
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            decorationBox = { innerTextField ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = height)
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (leadingIcon != null) {
                        Box(Modifier.size(height), contentAlignment = Alignment.Center) { leadingIcon() }
                    }
                    Box(
                        modifier = Modifier.weight(1f).padding(vertical = 8.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (value.text.isEmpty()) {
                            AppText(
                                placeholder,
                                style = MaterialTheme.typography.bodyMedium,
                                color = AppContentColors.secondaryText(),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        innerTextField()
                    }
                    if (trailingIcon != null) {
                        Box(Modifier.size(height), contentAlignment = Alignment.Center) { trailingIcon() }
                    }
                }
            },
        )
    }
}
