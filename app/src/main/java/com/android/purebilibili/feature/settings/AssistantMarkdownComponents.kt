package com.android.purebilibili.feature.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.purebilibili.R
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.LocalSystemReduceMotion
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.rememberVisualWorkActive
import com.android.purebilibili.feature.plugin.bpx.formatBpxMarkdown
import kotlinx.coroutines.delay

internal enum class MarkdownTableAlignment {
    START,
    CENTER,
    END,
}

internal sealed interface AssistantMarkdownBlock {
    data class RichText(val markdown: String) : AssistantMarkdownBlock
    data class Blockquote(val markdown: String) : AssistantMarkdownBlock
    data class Table(
        val headers: List<String>,
        val rows: List<List<String>>,
        val alignments: List<MarkdownTableAlignment> = emptyList(),
    ) : AssistantMarkdownBlock
    data class CodeBlock(val language: String, val code: String) : AssistantMarkdownBlock
    data class IntelligentUi(val spec: IntelligentUiSpec) : AssistantMarkdownBlock
    data object IntelligentUiPending : AssistantMarkdownBlock
    data object Divider : AssistantMarkdownBlock
}

private val TABLE_SEPARATOR_CELL_REGEX = Regex("""^:?-{3,}:?$""")
private val TABLE_INLINE_MARKUP_REGEX = Regex("""(\*\*|__|~~|`)""")
private val HORIZONTAL_RULE_REGEX = Regex("""^\s*(?:---+|\*\*\*+|___+)\s*$""")
private val INTELLIGENT_UI_FENCE_TAGS = setOf("bili-ui", "intelligent-ui", "bilipai-ui")

private fun splitMarkdownTableRow(line: String): List<String>? {
    val trimmed = line.trim()
    if (!trimmed.contains('|')) return null
    val stripped = trimmed.removePrefix("|").removeSuffix("|")
    val cells = stripped.split('|').map { it.trim() }
    return cells.takeIf { it.size >= 2 }
}

private fun parseMarkdownTableAlignments(line: String, expectedColumns: Int): List<MarkdownTableAlignment>? {
    val cells = splitMarkdownTableRow(line) ?: return null
    if (cells.size != expectedColumns) return null
    if (!cells.all { TABLE_SEPARATOR_CELL_REGEX.matches(it) }) return null
    return cells.map { cell ->
        when {
            cell.startsWith(":") && cell.endsWith(":") -> MarkdownTableAlignment.CENTER
            cell.endsWith(":") -> MarkdownTableAlignment.END
            else -> MarkdownTableAlignment.START
        }
    }
}

private fun estimateVisualTextUnits(text: String): Float {
    val plain = TABLE_INLINE_MARKUP_REGEX.replace(text, "").trim()
    if (plain.isEmpty()) return 1f
    var units = 0f
    for (ch in plain) {
        units += if (ch.code <= 0x007F) 0.58f else 1.0f
    }
    return units
}

internal data class MarkdownTableLayoutMetrics(
    val columnWidthsDp: List<Float>,
    val totalTableWidthDp: Float,
    val horizontalScrollRequired: Boolean,
)

/**
 * 为 Markdown 表格计算整表共享的固定列宽：
 * - 表头与所有数据行共用同一组固定列宽，彻底避免长短行错位；
 * - 极短列（如序号 `#`）与短列（如时长 `8:00`）按实际内容紧凑给宽，把空间留给标题/说明列；
 * - 当整表最小宽度可放入容器时自适应填满不产生横向裁切；超宽多列表则启用横向滚动但依然逐列严丝合缝对齐。
 */
internal fun computeMarkdownTableLayoutMetrics(
    headers: List<String>,
    rows: List<List<String>>,
    availableWidthDp: Float,
    horizontalPaddingDp: Float = 24f,
    columnSpacingDp: Float = 10f,
): MarkdownTableLayoutMetrics {
    val colCount = headers.size
    if (colCount == 0) {
        return MarkdownTableLayoutMetrics(emptyList(), availableWidthDp.coerceAtLeast(0f), false)
    }
    val chromeWidth = horizontalPaddingDp + columnSpacingDp * (colCount - 1).coerceAtLeast(0)
    val contentBudget = (availableWidthDp - chromeWidth).coerceAtLeast(120f)

    val maxUnitsByCol = FloatArray(colCount) { col ->
        var maxUnits = estimateVisualTextUnits(headers[col])
        for (row in rows) {
            val cell = row.getOrNull(col).orEmpty()
            val u = estimateVisualTextUnits(cell)
            if (u > maxUnits) maxUnits = u
        }
        maxUnits
    }

    val minWidths = FloatArray(colCount)
    val prefWidths = FloatArray(colCount)
    val growWeights = FloatArray(colCount)

    for (col in 0 until colCount) {
        val units = maxUnitsByCol[col]
        when {
            units <= 2.2f -> {
                minWidths[col] = 26f
                prefWidths[col] = 34f
                growWeights[col] = 0.15f
            }
            units <= 5.5f -> {
                minWidths[col] = (units * 10.5f + 8f).coerceIn(44f, 68f)
                prefWidths[col] = (units * 12.5f + 12f).coerceIn(52f, 88f)
                growWeights[col] = 0.6f
            }
            units <= 10.5f -> {
                minWidths[col] = (units * 9.0f + 10f).coerceIn(64f, 96f)
                prefWidths[col] = (units * 12.0f + 14f).coerceIn(84f, 136f)
                growWeights[col] = 1.2f
            }
            else -> {
                minWidths[col] = 96f
                prefWidths[col] = (units * 11.5f + 14f).coerceIn(136f, 200f)
                growWeights[col] = 2.4f
            }
        }
    }

    val totalPref = prefWidths.sum()
    val totalMin = minWidths.sum()

    val finalWidths = when {
        totalPref <= contentBudget -> {
            val extra = contentBudget - totalPref
            val weightSum = growWeights.sum().coerceAtLeast(0.01f)
            List(colCount) { col -> prefWidths[col] + extra * (growWeights[col] / weightSum) }
        }
        totalMin <= contentBudget -> {
            val availableAboveMin = contentBudget - totalMin
            val flexSum = (totalPref - totalMin).coerceAtLeast(0.01f)
            List(colCount) { col ->
                val flex = (prefWidths[col] - minWidths[col]).coerceAtLeast(0f)
                minWidths[col] + availableAboveMin * (flex / flexSum)
            }
        }
        else -> {
            List(colCount) { col -> prefWidths[col].coerceAtLeast(minWidths[col]) }
        }
    }
    val needsScroll = totalMin > contentBudget
    val totalWidth = if (needsScroll) finalWidths.sum() + chromeWidth else availableWidthDp.coerceAtLeast(finalWidths.sum() + chromeWidth)
    return MarkdownTableLayoutMetrics(
        columnWidthsDp = finalWidths,
        totalTableWidthDp = totalWidth,
        horizontalScrollRequired = needsScroll,
    )
}

internal fun parseAssistantMarkdownBlocks(
    raw: String,
    isStreaming: Boolean = false,
): List<AssistantMarkdownBlock> {
    if (raw.isBlank()) return emptyList()
    val lines = raw.lines()
    val blocks = mutableListOf<AssistantMarkdownBlock>()
    val textBuffer = mutableListOf<String>()

    fun flushText() {
        val joined = textBuffer.joinToString("\n").trim()
        if (joined.isNotEmpty()) {
            blocks += AssistantMarkdownBlock.RichText(joined)
        }
        textBuffer.clear()
    }

    var i = 0
    while (i < lines.size) {
        val line = lines[i]
        val trimmed = line.trim()

        // Fenced code / Intelligent UI block: ```lang ... ```
        if (trimmed.startsWith("```")) {
            flushText()
            val language = trimmed.removePrefix("```").trim()
            val isUiBlock = language.lowercase() in INTELLIGENT_UI_FENCE_TAGS
            val codeLines = mutableListOf<String>()
            i++
            var closed = false
            while (i < lines.size) {
                if (lines[i].trim().startsWith("```")) {
                    closed = true
                    i++
                    break
                }
                codeLines += lines[i]
                i++
            }
            val body = codeLines.joinToString("\n")
            if (isUiBlock) {
                if (!closed && isStreaming) {
                    blocks += AssistantMarkdownBlock.IntelligentUiPending
                } else {
                    val spec = parseIntelligentUiSpec(body)
                    if (spec != null) {
                        blocks += AssistantMarkdownBlock.IntelligentUi(spec)
                    } else if (body.isNotBlank() && !isStreaming) {
                        blocks += AssistantMarkdownBlock.CodeBlock(language = "json", code = body)
                    }
                }
            } else {
                blocks += AssistantMarkdownBlock.CodeBlock(language = language, code = body)
            }
            continue
        }

        // Markdown table: header row + separator row + 0..N data rows
        val headerCells = splitMarkdownTableRow(line)
        val tableAlignments = if (headerCells != null && i + 1 < lines.size) {
            parseMarkdownTableAlignments(lines[i + 1], headerCells.size)
        } else {
            null
        }
        if (headerCells != null && tableAlignments != null) {
            flushText()
            i += 2
            val rows = mutableListOf<List<String>>()
            while (i < lines.size) {
                val rowCells = splitMarkdownTableRow(lines[i]) ?: break
                val normalized = if (rowCells.size == headerCells.size) {
                    rowCells
                } else if (rowCells.size < headerCells.size) {
                    rowCells + List(headerCells.size - rowCells.size) { "" }
                } else {
                    rowCells.take(headerCells.size)
                }
                rows += normalized
                i++
            }
            blocks += AssistantMarkdownBlock.Table(
                headers = headerCells,
                rows = rows,
                alignments = tableAlignments,
            )
            continue
        }

        // Blockquote: > ...
        if (trimmed.startsWith(">")) {
            flushText()
            val quoteLines = mutableListOf<String>()
            while (i < lines.size && lines[i].trimStart().startsWith(">")) {
                quoteLines += lines[i].trimStart().removePrefix(">").removePrefix(" ")
                i++
            }
            val body = quoteLines.joinToString("\n").trim()
            if (body.isNotEmpty()) {
                blocks += AssistantMarkdownBlock.Blockquote(body)
            }
            continue
        }

        // Horizontal rule
        if (HORIZONTAL_RULE_REGEX.matches(line)) {
            flushText()
            blocks += AssistantMarkdownBlock.Divider
            i++
            continue
        }

        textBuffer += line
        i++
    }
    flushText()
    return blocks
}

@Composable
internal fun AssistantMarkdownContent(
    markdown: String,
    accentColor: Color,
    codeBgColor: Color,
    modifier: Modifier = Modifier,
    isStreaming: Boolean = false,
    turnStateKey: String = "",
    planBusy: Boolean = false,
    onIntelligentUiAction: ((IntelligentUiAction) -> Unit)? = null,
) {
    val blocks = remember(markdown, isStreaming) { parseAssistantMarkdownBlocks(markdown, isStreaming = isStreaming) }
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        blocks.forEachIndexed { idx, block ->
            when (block) {
                is AssistantMarkdownBlock.RichText -> {
                    val annotated = remember(block.markdown, accentColor, codeBgColor) {
                        formatBpxMarkdown(block.markdown, accentColor, codeBgColor)
                    }
                    SelectionContainer {
                        AppText(
                            text = annotated,
                            style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
                            color = AppContentColors.primaryText(),
                        )
                    }
                }
                is AssistantMarkdownBlock.Blockquote -> {
                    AssistantMarkdownBlockquote(
                        markdown = block.markdown,
                        accentColor = accentColor,
                        codeBgColor = codeBgColor,
                    )
                }
                is AssistantMarkdownBlock.Table -> {
                    AssistantMarkdownTableCard(
                        headers = block.headers,
                        rows = block.rows,
                        alignments = block.alignments,
                        accentColor = accentColor,
                        codeBgColor = codeBgColor,
                    )
                }
                is AssistantMarkdownBlock.CodeBlock -> {
                    AssistantMarkdownCodeCard(
                        language = block.language,
                        code = block.code,
                    )
                }
                is AssistantMarkdownBlock.IntelligentUi -> {
                    AssistantIntelligentUiCard(
                        spec = block.spec,
                        stateKey = "${turnStateKey}_inline_$idx",
                        planBusy = planBusy,
                        onAction = { act -> onIntelligentUiAction?.invoke(act) },
                    )
                }
                AssistantMarkdownBlock.IntelligentUiPending -> {
                    AssistantIntelligentUiStreamingPlaceholder()
                }
                AssistantMarkdownBlock.Divider -> {
                    HorizontalDivider(
                        color = AppSurfaceTokens.divider().copy(alpha = 0.45f),
                        thickness = 0.75.dp,
                    )
                }
            }
        }
        if (isStreaming) {
            AssistantStreamingPulseLine(accentColor = accentColor)
        }
    }
}

@Composable
private fun AssistantStreamingPulseLine(accentColor: Color) {
    val gate = com.android.purebilibili.core.ui.rememberDecorativeAnimationGate()
    val animate = gate.active && !LocalSystemReduceMotion.current
    val pulseAlphaState = if (animate) {
        val transition = rememberInfiniteTransition(label = "assistant_stream_cursor")
        transition.animateFloat(
            initialValue = 0.25f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 650),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "cursor_alpha",
        )
    } else {
        null
    }
    Row(
        modifier = gate.modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .width(7.dp)
                .height(14.dp)
                .graphicsLayer { alpha = pulseAlphaState?.value ?: 0.75f }
                .background(accentColor, RoundedCornerShape(2.dp)),
        )
        AppText(
            text = "流式生成中…",
            style = MaterialTheme.typography.labelSmall,
            color = AppContentColors.secondaryText(),
        )
    }
}

@Composable
private fun AssistantMarkdownBlockquote(
    markdown: String,
    accentColor: Color,
    codeBgColor: Color,
) {
    val annotated = remember(markdown, accentColor, codeBgColor) {
        formatBpxMarkdown(markdown, accentColor, codeBgColor)
    }
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = AppSurfaceTokens.surfaceContainer(),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .fillMaxHeight()
                    .background(accentColor.copy(alpha = 0.72f)),
            )
            SelectionContainer(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp, vertical = 9.dp),
            ) {
                AppText(
                    text = annotated,
                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 20.sp),
                    color = AppContentColors.secondaryText(),
                )
            }
        }
    }
}

private fun MarkdownTableAlignment.toTextAlign(): TextAlign = when (this) {
    MarkdownTableAlignment.START -> TextAlign.Start
    MarkdownTableAlignment.CENTER -> TextAlign.Center
    MarkdownTableAlignment.END -> TextAlign.End
}

@Composable
private fun AssistantMarkdownTableCard(
    headers: List<String>,
    rows: List<List<String>>,
    alignments: List<MarkdownTableAlignment>,
    accentColor: Color,
    codeBgColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = AppSurfaceTokens.surfaceContainer(),
        border = BorderStroke(0.75.dp, AppSurfaceTokens.outline().copy(alpha = 0.2f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val availableWidthDp = maxWidth.value.takeIf { it.isFinite() && it > 0f } ?: 320f
            val metrics = remember(headers, rows, availableWidthDp) {
                computeMarkdownTableLayoutMetrics(
                    headers = headers,
                    rows = rows,
                    availableWidthDp = availableWidthDp,
                )
            }
            val tableModifier = if (metrics.horizontalScrollRequired) {
                Modifier.width(metrics.totalTableWidthDp.dp)
            } else {
                Modifier.fillMaxWidth()
            }
            val tableContent: @Composable () -> Unit = {
                Column(modifier = tableModifier) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(AppSurfaceTokens.surfaceContainerHigh())
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        headers.forEachIndexed { colIndex, headerText ->
                            val colWidth = (metrics.columnWidthsDp.getOrNull(colIndex) ?: 80f).dp
                            val textAlign = (alignments.getOrNull(colIndex) ?: MarkdownTableAlignment.START).toTextAlign()
                            val formatted = remember(headerText, accentColor, codeBgColor) {
                                formatBpxMarkdown(headerText, accentColor, codeBgColor)
                            }
                            AppText(
                                text = formatted,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = AppContentColors.primaryText(),
                                textAlign = textAlign,
                                modifier = Modifier.width(colWidth),
                            )
                        }
                    }
                    rows.forEachIndexed { rowIdx, row ->
                        HorizontalDivider(
                            color = AppSurfaceTokens.divider().copy(alpha = 0.4f),
                            thickness = 0.5.dp,
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            headers.indices.forEach { colIndex ->
                                val cellText = row.getOrNull(colIndex).orEmpty()
                                val colWidth = (metrics.columnWidthsDp.getOrNull(colIndex) ?: 80f).dp
                                val textAlign = (alignments.getOrNull(colIndex) ?: MarkdownTableAlignment.START).toTextAlign()
                                val formatted = remember(cellText, accentColor, codeBgColor) {
                                    formatBpxMarkdown(cellText, accentColor, codeBgColor)
                                }
                                SelectionContainer(modifier = Modifier.width(colWidth)) {
                                    AppText(
                                        text = formatted,
                                        style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                                        color = if (colIndex == 0) AppContentColors.primaryText() else AppContentColors.secondaryText(),
                                        textAlign = textAlign,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                        }
                        if (rowIdx == rows.lastIndex) {
                            Spacer(Modifier.height(1.dp))
                        }
                    }
                }
            }
            if (metrics.horizontalScrollRequired) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                ) {
                    tableContent()
                }
            } else {
                tableContent()
            }
        }
    }
}

@Composable
private fun AssistantMarkdownCodeCard(
    language: String,
    code: String,
) {
    val context = LocalContext.current
    var copied by remember(code) { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            delay(1800)
            copied = false
        }
    }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = AppSurfaceTokens.surfaceContainer(),
        border = BorderStroke(0.75.dp, AppSurfaceTokens.outline().copy(alpha = 0.2f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(AppSurfaceTokens.surfaceContainerHigh())
                    .padding(start = 12.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                AppText(
                    text = language.ifBlank { "代码" },
                    style = MaterialTheme.typography.labelSmall,
                    color = AppContentColors.secondaryText(),
                )
                AppTextButton(
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        if (cm != null) {
                            cm.setPrimaryClip(ClipData.newPlainText("BiliPai AI Code", code))
                            copied = true
                        }
                    },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    modifier = Modifier.heightIn(min = 32.dp),
                ) {
                    AppIcon(
                        imageVector = if (copied) {
                            rememberSettingsVector(R.drawable.ph_check_24, R.drawable.ms_check_24)
                        } else {
                            rememberSettingsVector(R.drawable.ph_copy_24, R.drawable.ms_content_copy_24)
                        },
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    AppText(
                        text = if (copied) "已复制" else "复制",
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
            SelectionContainer {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(12.dp),
                ) {
                    AppText(
                        text = code,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = FontFamily.Monospace,
                            lineHeight = 19.sp,
                        ),
                        color = AppContentColors.primaryText(),
                    )
                }
            }
        }
    }
}
