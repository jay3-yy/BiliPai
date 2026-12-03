package com.android.purebilibili.core.ui

import androidx.compose.material3.LocalContentColor as MaterialLocalContentColor
import androidx.compose.material3.LocalTextStyle as MaterialLocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.isSpecified
import com.android.purebilibili.core.theme.AppUiStyle
import com.android.purebilibili.core.theme.LocalAppUiStyle
import top.yukonga.miuix.kmp.theme.LocalContentColor as MiuixLocalContentColor
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 原生组件槽位可局部提供字阶，未提供时沿用各材质自己的默认字阶。 */
internal val LocalAppTextStyleOverride = androidx.compose.runtime.staticCompositionLocalOf<TextStyle?> { null }

/** Theme-value bridge only; visible components remain isolated in renderer packages. */
@Composable
@ReadOnlyComposable
internal fun currentAppTextStyle(): TextStyle = LocalAppTextStyleOverride.current ?: when (LocalAppUiStyle.current) {
    AppUiStyle.MATERIAL3 -> MaterialLocalTextStyle.current
    AppUiStyle.MIUIX -> MiuixTheme.textStyles.main
}

/**
 * 为容器内未显式传 `style` 的 [AppText] 与原生 `Text` 同步提供槽位字阶，
 * 避免 Miuix 下回落到 17sp `main`。
 */
@Composable
fun ProvideAppTextStyle(
    style: TextStyle,
    content: @Composable () -> Unit,
) {
    val resolvedStyle = if (style.fontSize.isSpecified) {
        style
    } else {
        currentAppTextStyle().merge(style)
    }
    CompositionLocalProvider(
        LocalAppTextStyleOverride provides resolvedStyle,
        MaterialLocalTextStyle provides resolvedStyle,
        content = content,
    )
}

internal fun resolveCompactChipBaseTextStyle(
    uiStyle: AppUiStyle,
    typography: androidx.compose.material3.Typography,
): TextStyle = when (uiStyle) {
    AppUiStyle.MIUIX -> typography.bodySmall
    AppUiStyle.MATERIAL3 -> typography.labelLarge
}

/**
 * 紧凑标签/筛选芯片的基准字阶：
 * Miuix 的 `labelLarge` 对应 17sp `button`，而紧凑芯片与轮廓标签应走 `body2`（14sp）；
 * Material 3 保留标准 `labelLarge`（14sp）。
 */
@Composable
@ReadOnlyComposable
fun appCompactChipBaseTextStyle(): TextStyle = resolveCompactChipBaseTextStyle(
    uiStyle = LocalAppUiStyle.current,
    typography = MaterialTheme.typography,
)

/**
 * 面板/设置分组小标题及紧凑胶囊的基准字阶：
 * 与 [appCompactChipBaseTextStyle] 共用同一套材质语义映射（Miuix 14sp `body2`/`subtitle`、
 * Material 3 14sp `labelLarge`），避免在 Miuix 下落入 17sp `button`。
 */
@Composable
@ReadOnlyComposable
fun appSectionLabelTextStyle(): TextStyle = resolveCompactChipBaseTextStyle(
    uiStyle = LocalAppUiStyle.current,
    typography = MaterialTheme.typography,
)

/**
 * Shared text style with Android font padding turned off, for text that draws an icon glyph:
 * a font glyph and a hand-drawn Canvas glyph then share one vertical centre inside the same slot.
 */
@Composable
@ReadOnlyComposable
fun appIconGlyphTextStyle(): TextStyle = currentAppTextStyle().copy(
    platformStyle = PlatformTextStyle(includeFontPadding = false),
)

/**
 * Shared text style with the given line height style applied on top of the current
 * UI path's base style, for label texts whose line boxes must hug the glyphs
 * (for example single-line dock labels in fixed, equally divided slots).
 */
@Composable
@ReadOnlyComposable
fun appTextStyleWithLineHeightStyle(lineHeightStyle: LineHeightStyle): TextStyle =
    currentAppTextStyle().copy(lineHeightStyle = lineHeightStyle)

/** 长正文沿用当前材质的字体与字阶，仅调整段落换行。 */
@Composable
@ReadOnlyComposable
fun appParagraphTextStyle(): TextStyle =
    currentAppTextStyle().copy(lineBreak = LineBreak.Paragraph)

/** Resolves the content color from the active native component tree. */
@Composable
@ReadOnlyComposable
internal fun currentAppContentColor(): Color = when (LocalAppUiStyle.current) {
    AppUiStyle.MATERIAL3 -> MaterialLocalContentColor.current
    AppUiStyle.MIUIX -> MiuixLocalContentColor.current
}
