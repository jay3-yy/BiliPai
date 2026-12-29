package com.android.purebilibili.feature.video.companion

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.components.AppContentCard
import com.android.purebilibili.core.ui.components.AppOutlinedButton
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.feature.settings.resolvePersonalContextEndpointNotice
import com.android.purebilibili.feature.video.note.formatVideoNoteTimestamp

@Composable
internal fun CompanionInsightPreview(
    insight: CompanionInsight,
    endpoint: String?,
    onSelect: (CompanionInsightKind?) -> Unit,
    onSeek: (Long) -> Unit,
) {
    var expanded by remember(insight) { mutableStateOf(false) }
    val destination = remember(endpoint) { endpoint?.let { resolvePersonalContextEndpointNotice(it).summary } }
    AppContentCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = AppSurfaceTokens.surfaceContainer(),
        contentPadding = PaddingValues(12.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            AppText(
                text = when {
                    insight.loading -> "正在准备${insight.kind.title}…"
                    insight.notice != null -> insight.notice
                    else -> insight.summary
                },
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
            if (insight.ready) {
                val detail = if (insight.kind == CompanionInsightKind.MEMES) {
                    "会附带下列弹幕节选和样本内出现次数，不含发送者资料。"
                } else if (insight.comments.isNotEmpty()) {
                    "会附带以下评论节选，不附带作者资料。"
                } else {
                    "每个时间点统计其后 10 秒的普通弹幕。仅附带时间和条数，可直接点按跳转。"
                }
                AppText(
                    text = if (destination == null) "尚未配置模型。$detail" else "$detail 点击发送后，$destination。",
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText(),
                )
                insight.sayings.forEach { text -> AppText(text, style = MaterialTheme.typography.bodySmall) }
                if (insight.comments.isNotEmpty()) {
                    AppTextButton(onClick = { expanded = !expanded }, modifier = Modifier.heightIn(min = 48.dp)) {
                        AppText(if (expanded) "收起节选" else "查看全部 ${insight.comments.size} 条节选")
                    }
                    val comments = if (expanded) insight.comments else insight.comments.take(2)
                    comments.forEachIndexed { index, text ->
                        AppText("${index + 1}. $text", style = MaterialTheme.typography.bodySmall)
                    }
                }
                CompanionPeakButtons(insight.peaks, onSeek)
            }
            if (insight.notice != null) {
                AppTextButton(onClick = { onSelect(insight.kind) }, modifier = Modifier.heightIn(min = 48.dp)) {
                    AppText("重新读取")
                }
            }
            AppTextButton(onClick = { onSelect(null) }, modifier = Modifier.heightIn(min = 48.dp)) {
                AppText(if (insight.loading) "取消读取" else "返回对话，不附带样本")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CompanionPeakButtons(peaks: List<DanmakuPeak>, onSeek: (Long) -> Unit) {
    if (peaks.isEmpty()) return
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        for (peak in peaks) {
            AppOutlinedButton(
                onClick = { onSeek(peak.startSec) },
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier.heightIn(min = 40.dp),
            ) {
                AppText("${formatVideoNoteTimestamp(peak.startSec)} · ${peak.count} 条")
            }
        }
    }
}
