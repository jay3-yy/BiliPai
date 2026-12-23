package com.android.purebilibili.core.ui.renderer.glass

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import com.android.purebilibili.core.ui.liquidglass.primitives.GlassCapsuleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.theme.AppUiStyle
import com.android.purebilibili.core.theme.LocalAppUiStyle
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppDialogActionTone
import com.android.purebilibili.core.ui.ProvideAppButtonSlotPalette
import com.android.purebilibili.core.ui.ProvideAppTextStyle
import com.android.purebilibili.core.ui.components.ProvideAppActionContentColor
import com.android.purebilibili.core.ui.isAppInDarkTheme
import com.android.purebilibili.core.ui.liquidControlThemeColor

internal val LocalGlassDialogActionRow = staticCompositionLocalOf { false }
internal val LocalGlassDialogConfirmAction = staticCompositionLocalOf { false }

/**
 * iOS 26 Liquid Glass 居中对话框内容体：
 * 居中标题与说明文案，底部采用并排胶囊操作按钮（次要操作为轻磨砂中性胶囊，主操作为玻璃强调胶囊）。
 */
@Composable
internal fun AppGlassAlertDialogBody(
    icon: @Composable (() -> Unit)?,
    title: @Composable (() -> Unit)?,
    text: @Composable (() -> Unit)?,
    confirmButton: @Composable (() -> Unit)?,
    dismissButton: @Composable (() -> Unit)?,
    confirmContentColor: Color,
    dismissContentColor: Color,
    constrainText: Boolean = true,
) {
    val primaryText = AppContentColors.primaryText()
    val secondaryText = AppContentColors.secondaryText()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(AppGlassTokens.DialogPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (icon != null) {
            Box(
                modifier = Modifier.padding(bottom = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                ProvideAppActionContentColor(primaryText, icon)
            }
        }
        val isMiuix = LocalAppUiStyle.current == AppUiStyle.MIUIX
        if (title != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = if (text != null) 8.dp else 18.dp),
                contentAlignment = Alignment.Center,
            ) {
                val titleBaseStyle = if (isMiuix) {
                    MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Medium)
                } else {
                    MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                }
                ProvideAppTextStyle(
                    titleBaseStyle.copy(
                        textAlign = TextAlign.Center,
                        color = primaryText,
                    )
                ) {
                    ProvideAppActionContentColor(primaryText, title)
                }
            }
        }
        if (text != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (constrainText) Modifier.weight(1f, fill = false) else Modifier)
                    .padding(bottom = 20.dp),
                contentAlignment = Alignment.Center,
            ) {
                ProvideAppTextStyle(
                    MaterialTheme.typography.bodyMedium.copy(
                        textAlign = TextAlign.Center,
                        color = secondaryText,
                    )
                ) {
                    ProvideAppActionContentColor(secondaryText, text)
                }
            }
        }
        if (dismissButton != null || confirmButton != null) {
            CompositionLocalProvider(LocalGlassDialogActionRow provides true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(AppGlassTokens.DialogActionSpacing),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    dismissButton?.let { dismiss ->
                        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            ProvideAppActionContentColor(dismissContentColor, dismiss)
                        }
                    }
                    confirmButton?.let { confirm ->
                        CompositionLocalProvider(LocalGlassDialogConfirmAction provides true) {
                            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                ProvideAppActionContentColor(confirmContentColor, confirm)
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * 液态玻璃对话框内的胶囊操作按钮。
 */
@Composable
internal fun AppGlassDialogPillAction(
    onClick: () -> Unit,
    isConfirm: Boolean,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tone: AppDialogActionTone = AppDialogActionTone.DEFAULT,
    content: @Composable () -> Unit,
) {
    val dark = isAppInDarkTheme()
    val accent = liquidControlThemeColor()
    val isDestructive = tone == AppDialogActionTone.DESTRUCTIVE
    val baseContainerColor = when {
        isDestructive -> MaterialTheme.colorScheme.error.copy(alpha = if (dark) 0.88f else 0.92f)
        isConfirm -> accent.copy(alpha = if (dark) 0.88f else 0.92f)
        else -> AppGlassTokens.neutralPillFill(dark)
    }
    val containerColor = if (enabled) {
        baseContainerColor
    } else {
        baseContainerColor.copy(alpha = baseContainerColor.alpha * 0.45f)
    }
    val contentColor = if (isConfirm || isDestructive) {
        resolveGlassDialogActionContentColor(
            containerColor = containerColor,
            preferred = if (isDestructive) MaterialTheme.colorScheme.onError else Color.White,
            enabled = enabled,
            scheme = MaterialTheme.colorScheme,
        )
    } else {
        val neutral = AppContentColors.primaryText()
        if (enabled) neutral else neutral.copy(alpha = 0.45f)
    }
    val borderColor = when {
        !enabled -> Color.White.copy(alpha = if (dark) 0.08f else 0.24f)
        isDestructive || isConfirm -> Color.White.copy(alpha = if (dark) 0.28f else 0.42f)
        else -> Color.White.copy(alpha = if (dark) 0.14f else 0.55f)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = AppGlassTokens.DialogActionHeight)
            .clip(GlassCapsuleShape)
            .background(containerColor)
            .border(AppGlassTokens.SpecularBorderWidth, borderColor, GlassCapsuleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        ProvideAppTextStyle(
            MaterialTheme.typography.labelLarge.copy(
                fontWeight = if (isConfirm || isDestructive) FontWeight.SemiBold else FontWeight.Medium,
                color = contentColor,
            )
        ) {
            ProvideAppActionContentColor(contentColor) {
                if (isConfirm || isDestructive) {
                    ProvideAppButtonSlotPalette(containerColor, enabled, content)
                } else {
                    content()
                }
            }
        }
    }
}

/** 禁用时底色也会变淡，先在实际底色上选字色，再降低强调程度。 */
internal fun resolveGlassDialogActionContentColor(
    containerColor: Color,
    preferred: Color,
    enabled: Boolean,
    scheme: androidx.compose.material3.ColorScheme,
): Color {
    val foreground = com.android.purebilibili.core.ui.resolveButtonContentColor(containerColor, preferred, scheme)
    return if (enabled) foreground else foreground.copy(alpha = 0.62f)
}
