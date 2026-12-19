@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.android.purebilibili.feature.plugin.bpx

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppModalBottomSheet
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.AppStatusPillBus
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.components.AppTextField

private val JS_KEYWORDS = setOf(
    "async", "await", "const", "let", "var", "function", "return", "if", "else",
    "for", "while", "try", "catch", "finally", "throw", "new", "typeof", "true", "false", "null",
)

private val TOKEN_REGEX = Regex(
    """(//.*$)|("(?:\\.|[^"\\])*"|'(?:\\.|[^'\\])*'|`(?:\\.|[^`\\])*`)|\b(BiliPai(?:\.[A-Za-z0-9_]+)*)\b|\b([A-Za-z_$][A-Za-z0-9_$]*)\b|\b(\d+(?:\.\d+)?)\b"""
)

internal data class SourceCodeLine(
    val lineNumber: Int,
    val raw: String,
)

/**
 * 安装前/安装后零执行源码审计面板（借鉴 NagramXF `PluginFileViewer`）：
 * 支持行号展示、关键字与 `BiliPai.*` 宿主调用语法高亮、搜索定位与一键复制。
 */
@Composable
fun BpxSourceAuditSheet(
    title: String,
    subtitle: String,
    sourceCode: String,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var query by remember(sourceCode) { mutableStateOf("") }
    val allLines = remember(sourceCode) {
        sourceCode.lines().mapIndexed { index, text -> SourceCodeLine(index + 1, text) }
    }
    val filteredLines = remember(allLines, query) {
        val q = query.trim()
        if (q.isEmpty()) allLines else allLines.filter { it.raw.contains(q, ignoreCase = true) }
    }
    val maxSheetHeight = LocalConfiguration.current.screenHeightDp.dp * 0.84f
    val colorScheme = MaterialTheme.colorScheme
    val palette = remember(colorScheme) {
        BpxSyntaxPalette(
            keyword = colorScheme.primary,
            string = colorScheme.tertiary,
            comment = colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
            number = colorScheme.secondary,
            hostApi = colorScheme.error,
            base = colorScheme.onSurface,
        )
    }

    AppModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = maxSheetHeight)
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    AppText(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = AppContentColors.primaryText(),
                    )
                    AppText(
                        text = "$subtitle · ${allLines.size} 行 · ${sourceCode.toByteArray(Charsets.UTF_8).size} B",
                        style = MaterialTheme.typography.labelSmall,
                        color = AppContentColors.secondaryText(),
                    )
                }
                AppTextButton(
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText(title, sourceCode))
                        AppStatusPillBus.showOrToast(context, "已复制扩展源码")
                    }
                ) {
                    AppText("复制源码")
                }
            }

            AppTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                placeholder = "搜索代码关键字或 BiliPai API（共命中 ${filteredLines.size} 行）",
                modifier = Modifier.fillMaxWidth(),
            )

            AppSurface(
                shape = AppShapes.container(ContainerLevel.Card),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .heightIn(min = 220.dp, max = maxSheetHeight * 0.68f),
            ) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(vertical = 8.dp),
                ) {
                    items(
                        items = filteredLines,
                        key = { it.lineNumber },
                        contentType = { "bpx_source_line" },
                    ) { line ->
                        val highlighted = remember(line.raw, palette) {
                            highlightBpxSourceLine(line.raw, palette)
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 1.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            AppText(
                                text = line.lineNumber.toString().padStart(4, ' '),
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                    lineHeight = 16.sp,
                                ),
                                color = AppContentColors.secondaryText().copy(alpha = 0.65f),
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            androidx.compose.material3.Text(
                                text = highlighted,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp,
                                ),
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp),
                horizontalArrangement = Arrangement.End,
            ) {
                AppTextButton(onClick = onDismiss) {
                    AppText("关闭")
                }
            }
        }
    }
}

internal data class BpxSyntaxPalette(
    val keyword: Color,
    val string: Color,
    val comment: Color,
    val number: Color,
    val hostApi: Color,
    val base: Color,
)

internal fun highlightBpxSourceLine(
    line: String,
    palette: BpxSyntaxPalette,
): AnnotatedString = buildAnnotatedString {
    var cursor = 0
    for (match in TOKEN_REGEX.findAll(line)) {
        if (match.range.first > cursor) {
            withStyle(SpanStyle(color = palette.base)) {
                append(line.substring(cursor, match.range.first))
            }
        }
        val text = match.value
        val style = when {
            match.groups[1] != null -> SpanStyle(color = palette.comment)
            match.groups[2] != null -> SpanStyle(color = palette.string)
            match.groups[3] != null -> SpanStyle(color = palette.hostApi, fontWeight = FontWeight.SemiBold)
            match.groups[4] != null && text in JS_KEYWORDS -> SpanStyle(color = palette.keyword, fontWeight = FontWeight.SemiBold)
            match.groups[5] != null -> SpanStyle(color = palette.number)
            else -> SpanStyle(color = palette.base)
        }
        withStyle(style) { append(text) }
        cursor = match.range.last + 1
    }
    if (cursor < line.length) {
        withStyle(SpanStyle(color = palette.base)) {
            append(line.substring(cursor))
        }
    }
}
