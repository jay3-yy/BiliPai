package com.android.purebilibili.feature.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.purebilibili.R
import com.android.purebilibili.core.ai.containsSensitiveAiSecret
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.components.AppButton
import com.android.purebilibili.core.ui.components.AppCheckbox
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppOutlinedButton
import com.android.purebilibili.core.ui.components.AppText
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlin.math.max

internal enum class IntelligentUiTone {
    NEUTRAL,
    ACCENT,
    POSITIVE,
    WARNING,
    INFO,
}

internal sealed interface IntelligentUiAction {
    val label: String

    data class PreviewSetting(
        override val label: String,
        val settingId: String,
        val targetValue: String?,
    ) : IntelligentUiAction

    data class OpenSetting(
        override val label: String,
        val settingId: String,
    ) : IntelligentUiAction

    data class AskFollowup(
        override val label: String,
        val prompt: String,
    ) : IntelligentUiAction

    data class SeekVideo(
        override val label: String,
        val timeSec: Long,
    ) : IntelligentUiAction

    data class OpenVideo(
        override val label: String,
        val bvid: String,
    ) : IntelligentUiAction

    data class OpenSpace(
        override val label: String,
        val mid: Long,
    ) : IntelligentUiAction

    data class OpenPersonalPage(
        override val label: String,
        val page: String,
        val folderId: Long? = null,
    ) : IntelligentUiAction
}

internal data class IntelligentUiTimelineItem(
    val timeLabel: String,
    val timeSec: Long? = null,
    val title: String,
    val detail: String = "",
)

internal data class IntelligentUiMetricItem(
    val label: String,
    val value: String,
    val detail: String = "",
    val tone: IntelligentUiTone = IntelligentUiTone.NEUTRAL,
)

internal data class IntelligentUiComparisonOption(
    val title: String,
    val badge: String = "",
    val summary: String = "",
    val points: List<String> = emptyList(),
    val recommended: Boolean = false,
    val action: IntelligentUiAction? = null,
)

internal data class IntelligentUiChecklistItem(
    val title: String,
    val detail: String = "",
    val defaultChecked: Boolean = false,
)

internal data class IntelligentUiBarItem(
    val label: String,
    val value: Double,
    val displayValue: String = "",
    val highlight: Boolean = false,
)

internal sealed interface IntelligentUiSpec {
    data class Metrics(
        val title: String,
        val items: List<IntelligentUiMetricItem>,
    ) : IntelligentUiSpec

    data class Comparison(
        val title: String,
        val options: List<IntelligentUiComparisonOption>,
    ) : IntelligentUiSpec

    data class Checklist(
        val title: String,
        val subtitle: String = "",
        val items: List<IntelligentUiChecklistItem>,
    ) : IntelligentUiSpec

    data class BarChart(
        val title: String,
        val subtitle: String = "",
        val unit: String = "",
        val items: List<IntelligentUiBarItem>,
    ) : IntelligentUiSpec

    data class Callout(
        val tone: IntelligentUiTone,
        val title: String,
        val body: String,
        val action: IntelligentUiAction? = null,
    ) : IntelligentUiSpec

    data class ActionGroup(
        val title: String,
        val subtitle: String = "",
        val actions: List<IntelligentUiAction>,
    ) : IntelligentUiSpec

    data class Timeline(
        val title: String,
        val subtitle: String = "",
        val items: List<IntelligentUiTimelineItem>,
    ) : IntelligentUiSpec
}

private const val MAX_UI_ITEMS = 8

private fun JsonObject.str(vararg keys: String, maxLen: Int = 180): String =
    keys.firstNotNullOfOrNull { k ->
        (this[k] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
    }?.take(maxLen).orEmpty()

private fun JsonObject.bool(vararg keys: String): Boolean? =
    keys.firstNotNullOfOrNull { k -> (this[k] as? JsonPrimitive)?.booleanOrNull }

private fun JsonObject.dbl(vararg keys: String): Double? =
    keys.firstNotNullOfOrNull { k -> (this[k] as? JsonPrimitive)?.doubleOrNull }

private fun JsonObject.arr(vararg keys: String): List<JsonElement> =
    keys.firstNotNullOfOrNull { k -> this[k] as? JsonArray }?.toList().orEmpty()

private fun parseTone(raw: String): IntelligentUiTone = when (raw.lowercase()) {
    "accent", "primary" -> IntelligentUiTone.ACCENT
    "positive", "success", "good", "ok" -> IntelligentUiTone.POSITIVE
    "warning", "warn", "caution" -> IntelligentUiTone.WARNING
    "info", "tip" -> IntelligentUiTone.INFO
    else -> IntelligentUiTone.NEUTRAL
}

private fun parseTimeSecondsFlexible(raw: String): Long? {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return null
    trimmed.toLongOrNull()?.takeIf { it >= 0L }?.let { return it }
    val parts = trimmed.split(':').mapNotNull { it.toLongOrNull() }
    return when (parts.size) {
        2 -> if (parts[1] < 60L) parts[0] * 60L + parts[1] else null
        3 -> if (parts[1] < 60L && parts[2] < 60L) parts[0] * 3600L + parts[1] * 60L + parts[2] else null
        else -> null
    }
}

private val validBvidRegex = Regex("^BV[0-9A-Za-z]{6,16}$")
private val allowedPersonalPageTargets = setOf("history", "favorite", "following", "liked_videos", "favorite_folder")

private fun parseAction(element: JsonElement?): IntelligentUiAction? {
    val obj = element as? JsonObject ?: return null
    val kind = obj.str("kind", "type", "action", maxLen = 32).lowercase()
    val label = obj.str("label", "title", "text", maxLen = 40)
    if (label.isBlank()) return null
    return when (kind) {
        "preview_setting", "set_setting", "change_setting" -> {
            val settingId = obj.str("setting_id", "settingId", maxLen = 80)
            if (settingId.isBlank() || isSensitiveSettingId(settingId)) return null
            val targetValue = obj.str("value", "target", maxLen = 40).takeIf { it.isNotBlank() }
            IntelligentUiAction.PreviewSetting(label = label, settingId = settingId, targetValue = targetValue)
        }
        "open_setting", "navigate_setting" -> {
            val settingId = obj.str("setting_id", "settingId", maxLen = 80)
            if (settingId.isBlank() || isSensitiveSettingId(settingId)) return null
            IntelligentUiAction.OpenSetting(label = label, settingId = settingId)
        }
        "ask", "ask_followup", "followup", "prompt" -> {
            val prompt = obj.str("prompt", "question", maxLen = 180).ifBlank { label }
            IntelligentUiAction.AskFollowup(label = label, prompt = prompt)
        }
        "seek_video", "seek", "jump_time" -> {
            val sec = obj.dbl("time_sec", "seconds", "sec")?.toLong()?.takeIf { it >= 0L }
                ?: parseTimeSecondsFlexible(obj.str("time", "timestamp", maxLen = 16))
                ?: return null
            IntelligentUiAction.SeekVideo(label = label, timeSec = sec)
        }
        "open_video", "play_video", "watch_video" -> {
            val bvid = obj.str("bvid", "bv_id", maxLen = 20)
            if (!validBvidRegex.matches(bvid)) return null
            IntelligentUiAction.OpenVideo(label = label, bvid = bvid)
        }
        "open_space", "open_up", "open_user" -> {
            val mid = obj.dbl("mid", "uid", "vmid")?.toLong()?.takeIf { it > 0L }
                ?: obj.str("mid", "uid", "vmid", maxLen = 20).toLongOrNull()?.takeIf { it > 0L }
                ?: return null
            IntelligentUiAction.OpenSpace(label = label, mid = mid)
        }
        "open_personal_page", "open_page" -> {
            val page = obj.str("page", "target", maxLen = 24).lowercase()
            if (page !in allowedPersonalPageTargets) return null
            val folderId = obj.dbl("folder_id", "media_id")?.toLong()?.takeIf { it > 0L }
                ?: obj.str("folder_id", "media_id", maxLen = 20).toLongOrNull()?.takeIf { it > 0L }
            if (page == "favorite_folder" && folderId == null) return null
            IntelligentUiAction.OpenPersonalPage(label = label, page = page, folderId = folderId)
        }
        else -> null
    }
}

/**
 * 严格解析模型生成的 Intelligent UI JSON 规范；对敏感凭据、非法结构与超长字段做安全拦截。
 */
internal fun parseIntelligentUiSpec(rawJson: String): IntelligentUiSpec? {
    val trimmed = rawJson.trim()
    if (trimmed.isEmpty() || trimmed.length > 6_000) return null
    if (containsSensitiveAiSecret(trimmed)) return null
    val root = runCatching { Json.parseToJsonElement(trimmed) as? JsonObject }.getOrNull() ?: return null
    val type = root.str("type", "component", "kind", maxLen = 32).lowercase()
    val title = root.str("title", "heading", maxLen = 80)
    return when (type) {
        "metrics", "stats", "kpi" -> {
            val items = root.arr("items", "metrics").take(MAX_UI_ITEMS).mapNotNull { el ->
                val obj = el as? JsonObject ?: return@mapNotNull null
                val label = obj.str("label", "name", maxLen = 48)
                val value = obj.str("value", maxLen = 64)
                if (label.isBlank() || value.isBlank()) return@mapNotNull null
                IntelligentUiMetricItem(
                    label = label,
                    value = value,
                    detail = obj.str("detail", "subtitle", "note", maxLen = 80),
                    tone = parseTone(obj.str("tone", "status", maxLen = 20)),
                )
            }
            if (items.isEmpty()) null else IntelligentUiSpec.Metrics(title = title.ifBlank { "关键参数" }, items = items)
        }
        "comparison", "compare", "options" -> {
            val options = root.arr("options", "items").take(4).mapNotNull { el ->
                val obj = el as? JsonObject ?: return@mapNotNull null
                val optTitle = obj.str("title", "name", maxLen = 56)
                if (optTitle.isBlank()) return@mapNotNull null
                val points = obj.arr("points", "pros", "features").take(6).mapNotNull { p ->
                    (p as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }?.take(100)
                }
                IntelligentUiComparisonOption(
                    title = optTitle,
                    badge = obj.str("badge", "tag", maxLen = 24),
                    summary = obj.str("summary", "description", maxLen = 120),
                    points = points,
                    recommended = obj.bool("recommended", "highlight") == true,
                    action = parseAction(obj["action"]),
                )
            }
            if (options.isEmpty()) null else IntelligentUiSpec.Comparison(title = title.ifBlank { "方案对比" }, options = options)
        }
        "checklist", "steps", "todo" -> {
            val items = root.arr("items", "steps").take(MAX_UI_ITEMS).mapNotNull { el ->
                when (el) {
                    is JsonPrimitive -> el.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }?.take(100)
                        ?.let { IntelligentUiChecklistItem(title = it) }
                    is JsonObject -> {
                        val stepTitle = el.str("title", "label", "text", maxLen = 100)
                        if (stepTitle.isBlank()) null
                        else IntelligentUiChecklistItem(
                            title = stepTitle,
                            detail = el.str("detail", "description", maxLen = 140),
                            defaultChecked = el.bool("checked", "done") == true,
                        )
                    }
                    else -> null
                }
            }
            if (items.isEmpty()) null
            else IntelligentUiSpec.Checklist(
                title = title.ifBlank { "操作清单" },
                subtitle = root.str("subtitle", "description", maxLen = 120),
                items = items,
            )
        }
        "bar_chart", "chart", "bars" -> {
            val items = root.arr("items", "bars", "data").take(MAX_UI_ITEMS).mapNotNull { el ->
                val obj = el as? JsonObject ?: return@mapNotNull null
                val label = obj.str("label", "name", maxLen = 48)
                val value = obj.dbl("value", "score") ?: return@mapNotNull null
                if (label.isBlank() || !value.isFinite() || value < 0.0) return@mapNotNull null
                IntelligentUiBarItem(
                    label = label,
                    value = value,
                    displayValue = obj.str("display", "display_value", "text", maxLen = 32),
                    highlight = obj.bool("highlight", "recommended") == true,
                )
            }
            if (items.isEmpty()) null
            else IntelligentUiSpec.BarChart(
                title = title.ifBlank { "数据对比" },
                subtitle = root.str("subtitle", "description", maxLen = 120),
                unit = root.str("unit", maxLen = 16),
                items = items,
            )
        }
        "callout", "tip", "notice", "card" -> {
            val body = root.str("body", "content", "message", maxLen = 320)
            if (title.isBlank() && body.isBlank()) null
            else IntelligentUiSpec.Callout(
                tone = parseTone(root.str("tone", "level", "variant", maxLen = 20).ifBlank { type }),
                title = title.ifBlank { "提示" },
                body = body,
                action = parseAction(root["action"]),
            )
        }
        "action_group", "actions", "quick_actions" -> {
            val actions = root.arr("actions", "items").take(6).mapNotNull(::parseAction)
            if (actions.isEmpty()) null
            else IntelligentUiSpec.ActionGroup(
                title = title.ifBlank { "快捷操作" },
                subtitle = root.str("subtitle", "description", maxLen = 120),
                actions = actions,
            )
        }
        "timeline", "chapters", "moments" -> {
            val items = root.arr("items", "chapters", "nodes").take(MAX_UI_ITEMS).mapNotNull { el ->
                val obj = el as? JsonObject ?: return@mapNotNull null
                val itemTitle = obj.str("title", "label", maxLen = 80)
                if (itemTitle.isBlank()) return@mapNotNull null
                val rawTime = obj.str("time", "timestamp", "time_label", maxLen = 20)
                val sec = obj.dbl("time_sec", "seconds", "sec")?.toLong()?.takeIf { it >= 0L }
                    ?: parseTimeSecondsFlexible(rawTime)
                val timeLabel = rawTime.ifBlank {
                    sec?.let { s ->
                        val m = s / 60L
                        val r = s % 60L
                        String.format(java.util.Locale.ROOT, "%02d:%02d", m, r)
                    }.orEmpty()
                }
                IntelligentUiTimelineItem(
                    timeLabel = timeLabel,
                    timeSec = sec,
                    title = itemTitle,
                    detail = obj.str("detail", "summary", "description", maxLen = 140),
                )
            }
            if (items.isEmpty()) null
            else IntelligentUiSpec.Timeline(
                title = title.ifBlank { "时间轴要点" },
                subtitle = root.str("subtitle", "description", maxLen = 120),
                items = items,
            )
        }
        else -> null
    }
}

@Composable
internal fun AssistantIntelligentUiStreamingPlaceholder(
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = AppSurfaceTokens.surfaceContainer(),
        border = BorderStroke(0.75.dp, AppContentColors.accent().copy(alpha = 0.28f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AppIcon(
                    imageVector = settingsAssistantIcon(),
                    contentDescription = null,
                    tint = AppContentColors.accent(),
                    modifier = Modifier.size(16.dp),
                )
                AppText(
                    text = "正在实时生成交互组件…",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                    color = AppContentColors.accent(),
                )
            }
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(RoundedCornerShape(2.dp)),
                color = AppContentColors.accent(),
                trackColor = AppSurfaceTokens.surfaceContainerHigh(),
            )
        }
    }
}

@Composable
internal fun AssistantIntelligentUiCard(
    spec: IntelligentUiSpec,
    stateKey: String,
    planBusy: Boolean,
    onAction: (IntelligentUiAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    when (spec) {
        is IntelligentUiSpec.Metrics -> IntelligentUiMetricsCard(spec, modifier)
        is IntelligentUiSpec.Comparison -> IntelligentUiComparisonCard(spec, planBusy, onAction, modifier)
        is IntelligentUiSpec.Checklist -> IntelligentUiChecklistCard(spec, stateKey, modifier)
        is IntelligentUiSpec.BarChart -> IntelligentUiBarChartCard(spec, modifier)
        is IntelligentUiSpec.Callout -> IntelligentUiCalloutCard(spec, planBusy, onAction, modifier)
        is IntelligentUiSpec.ActionGroup -> IntelligentUiActionGroupCard(spec, planBusy, onAction, modifier)
        is IntelligentUiSpec.Timeline -> IntelligentUiTimelineCard(spec, onAction, modifier)
    }
}

@Composable
private fun IntelligentUiTimelineCard(
    spec: IntelligentUiSpec.Timeline,
    onAction: (IntelligentUiAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = AppSurfaceTokens.surfaceContainer(),
        border = BorderStroke(0.75.dp, AppSurfaceTokens.outline().copy(alpha = 0.2f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            IntelligentUiHeader(
                title = spec.title,
                subtitle = spec.subtitle,
                badge = "时间轴",
            )
            spec.items.forEachIndexed { idx, item ->
                val seekSec = item.timeSec
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .then(
                            if (seekSec != null) {
                                Modifier.clickable(role = Role.Button) {
                                    onAction(IntelligentUiAction.SeekVideo(item.timeLabel.ifBlank { item.title }, seekSec))
                                }
                            } else Modifier
                        )
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (item.timeLabel.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (seekSec != null) {
                                AppContentColors.accent().copy(alpha = 0.14f)
                            } else {
                                AppSurfaceTokens.surfaceContainerHigh()
                            },
                        ) {
                            AppText(
                                text = item.timeLabel,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = if (seekSec != null) AppContentColors.accent() else AppContentColors.secondaryText(),
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .padding(top = 6.dp)
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(AppContentColors.accent()),
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        AppText(
                            text = item.title,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = AppContentColors.primaryText(),
                        )
                        if (item.detail.isNotBlank()) {
                            AppText(
                                text = item.detail,
                                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                                color = AppContentColors.secondaryText(),
                            )
                        }
                    }
                }
                if (idx < spec.items.lastIndex) {
                    HorizontalDivider(color = AppSurfaceTokens.divider().copy(alpha = 0.35f), thickness = 0.5.dp)
                }
            }
        }
    }
}

@Composable
private fun IntelligentUiHeader(
    title: String,
    subtitle: String = "",
    badge: String = "实时组件",
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AppText(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = AppContentColors.primaryText(),
                modifier = Modifier.weight(1f),
            )
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = AppContentColors.accent().copy(alpha = 0.12f),
            ) {
                AppText(
                    text = badge,
                    style = MaterialTheme.typography.labelSmall,
                    color = AppContentColors.accent(),
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                )
            }
        }
        if (subtitle.isNotBlank()) {
            AppText(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = AppContentColors.secondaryText(),
            )
        }
    }
}

@Composable
private fun resolveToneColor(tone: IntelligentUiTone): Color = when (tone) {
    IntelligentUiTone.ACCENT -> AppContentColors.accent()
    IntelligentUiTone.POSITIVE -> AppContentColors.success()
    IntelligentUiTone.WARNING -> AppContentColors.warning()
    IntelligentUiTone.INFO -> AppContentColors.link()
    IntelligentUiTone.NEUTRAL -> AppContentColors.primaryText()
}

@Composable
private fun IntelligentUiMetricsCard(
    spec: IntelligentUiSpec.Metrics,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = AppSurfaceTokens.surfaceContainer(),
        border = BorderStroke(0.75.dp, AppSurfaceTokens.outline().copy(alpha = 0.2f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            IntelligentUiHeader(title = spec.title, badge = "状态看板")
            val pairs = spec.items.chunked(2)
            pairs.forEach { rowItems ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    rowItems.forEach { item ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = AppSurfaceTokens.surfaceContainerHigh(),
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                AppText(
                                    text = item.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AppContentColors.secondaryText(),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                AppText(
                                    text = item.value,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = resolveToneColor(item.tone),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (item.detail.isNotBlank()) {
                                    AppText(
                                        text = item.detail,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AppContentColors.secondaryText(),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                    if (rowItems.size == 1) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun IntelligentUiComparisonCard(
    spec: IntelligentUiSpec.Comparison,
    planBusy: Boolean,
    onAction: (IntelligentUiAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = AppSurfaceTokens.surfaceContainer(),
        border = BorderStroke(0.75.dp, AppSurfaceTokens.outline().copy(alpha = 0.2f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            IntelligentUiHeader(title = spec.title, badge = "方案对比")
            spec.options.forEach { option ->
                val highlightBorder = if (option.recommended) {
                    BorderStroke(1.dp, AppContentColors.accent().copy(alpha = 0.55f))
                } else {
                    BorderStroke(0.75.dp, AppSurfaceTokens.outline().copy(alpha = 0.16f))
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = AppSurfaceTokens.surfaceContainerHigh(),
                    border = highlightBorder,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            AppText(
                                text = option.title,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = if (option.recommended) AppContentColors.accent() else AppContentColors.primaryText(),
                                modifier = Modifier.weight(1f),
                            )
                            val badgeText = option.badge.ifBlank { if (option.recommended) "推荐" else "" }
                            if (badgeText.isNotBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (option.recommended) {
                                        AppContentColors.accent().copy(alpha = 0.16f)
                                    } else {
                                        AppSurfaceTokens.surfaceContainer()
                                    },
                                ) {
                                    AppText(
                                        text = badgeText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (option.recommended) AppContentColors.accent() else AppContentColors.secondaryText(),
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                    )
                                }
                            }
                        }
                        if (option.summary.isNotBlank()) {
                            AppText(
                                text = option.summary,
                                style = MaterialTheme.typography.bodySmall,
                                color = AppContentColors.secondaryText(),
                            )
                        }
                        option.points.forEach { pt ->
                            AppText(
                                text = "• $pt",
                                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                                color = AppContentColors.primaryText(),
                            )
                        }
                        option.action?.let { act ->
                            IntelligentUiActionButton(
                                action = act,
                                emphasized = option.recommended,
                                enabled = !planBusy,
                                onAction = onAction,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun IntelligentUiChecklistCard(
    spec: IntelligentUiSpec.Checklist,
    stateKey: String,
    modifier: Modifier = Modifier,
) {
    var checkedMask by rememberSaveable(stateKey, spec.items.size) {
        var mask = 0
        spec.items.forEachIndexed { idx, item ->
            if (item.defaultChecked && idx < 30) mask = mask or (1 shl idx)
        }
        mutableStateOf(mask)
    }
    val completedCount = (0 until spec.items.size).count { (checkedMask and (1 shl it)) != 0 }
    val progress = if (spec.items.isEmpty()) 0f else completedCount.toFloat() / spec.items.size.toFloat()

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = AppSurfaceTokens.surfaceContainer(),
        border = BorderStroke(0.75.dp, AppSurfaceTokens.outline().copy(alpha = 0.2f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            IntelligentUiHeader(
                title = spec.title,
                subtitle = spec.subtitle,
                badge = "$completedCount/${spec.items.size} 已完成",
            )
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp)),
                color = AppContentColors.accent(),
                trackColor = AppSurfaceTokens.surfaceContainerHigh(),
            )
            spec.items.forEachIndexed { idx, item ->
                val checked = (checkedMask and (1 shl idx)) != 0
                val toggle: () -> Unit = {
                    checkedMask = if (checked) checkedMask and (1 shl idx).inv() else checkedMask or (1 shl idx)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(role = Role.Checkbox, onClick = toggle)
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AppCheckbox(
                        checked = checked,
                        onCheckedChange = { toggle() },
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        AppText(
                            text = item.title,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                textDecoration = if (checked) TextDecoration.LineThrough else TextDecoration.None,
                            ),
                            color = if (checked) AppContentColors.secondaryText() else AppContentColors.primaryText(),
                        )
                        if (item.detail.isNotBlank()) {
                            AppText(
                                text = item.detail,
                                style = MaterialTheme.typography.bodySmall,
                                color = AppContentColors.secondaryText(),
                            )
                        }
                    }
                }
                if (idx < spec.items.lastIndex) {
                    HorizontalDivider(color = AppSurfaceTokens.divider().copy(alpha = 0.35f), thickness = 0.5.dp)
                }
            }
        }
    }
}

@Composable
private fun IntelligentUiBarChartCard(
    spec: IntelligentUiSpec.BarChart,
    modifier: Modifier = Modifier,
) {
    val maxVal = max(spec.items.maxOfOrNull { it.value } ?: 1.0, 0.0001)
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = AppSurfaceTokens.surfaceContainer(),
        border = BorderStroke(0.75.dp, AppSurfaceTokens.outline().copy(alpha = 0.2f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            IntelligentUiHeader(
                title = spec.title,
                subtitle = spec.subtitle,
                badge = if (spec.unit.isNotBlank()) "图表 · ${spec.unit}" else "对比图表",
            )
            spec.items.forEach { item ->
                val fraction = (item.value / maxVal).toFloat().coerceIn(0.04f, 1f)
                val valueText = item.displayValue.ifBlank {
                    val formattedNum = if (item.value % 1.0 == 0.0) item.value.toLong().toString()
                    else String.format(java.util.Locale.ROOT, "%.1f", item.value)
                    if (spec.unit.isNotBlank()) "$formattedNum ${spec.unit}" else formattedNum
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AppText(
                            text = item.label,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontWeight = if (item.highlight) FontWeight.SemiBold else FontWeight.Normal,
                            ),
                            color = if (item.highlight) AppContentColors.accent() else AppContentColors.primaryText(),
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.width(8.dp))
                        AppText(
                            text = valueText,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = if (item.highlight) AppContentColors.accent() else AppContentColors.secondaryText(),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(AppSurfaceTokens.surfaceContainerHigh()),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(fraction)
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(
                                    if (item.highlight) AppContentColors.accent()
                                    else AppContentColors.accent().copy(alpha = 0.55f),
                                ),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun IntelligentUiCalloutCard(
    spec: IntelligentUiSpec.Callout,
    planBusy: Boolean,
    onAction: (IntelligentUiAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val toneColor = resolveToneColor(spec.tone)
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = toneColor.copy(alpha = 0.1f),
        border = BorderStroke(0.75.dp, toneColor.copy(alpha = 0.3f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(toneColor),
                )
                AppText(
                    text = spec.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = toneColor,
                )
            }
            if (spec.body.isNotBlank()) {
                AppText(
                    text = spec.body,
                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 20.sp),
                    color = AppContentColors.primaryText(),
                )
            }
            spec.action?.let { act ->
                IntelligentUiActionButton(
                    action = act,
                    emphasized = true,
                    enabled = !planBusy,
                    onAction = onAction,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IntelligentUiActionGroupCard(
    spec: IntelligentUiSpec.ActionGroup,
    planBusy: Boolean,
    onAction: (IntelligentUiAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = AppSurfaceTokens.surfaceContainer(),
        border = BorderStroke(0.75.dp, AppSurfaceTokens.outline().copy(alpha = 0.2f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            IntelligentUiHeader(
                title = spec.title,
                subtitle = spec.subtitle,
                badge = "交互操作",
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                spec.actions.forEachIndexed { index, action ->
                    IntelligentUiActionButton(
                        action = action,
                        emphasized = index == 0 && action is IntelligentUiAction.PreviewSetting,
                        enabled = !planBusy,
                        onAction = onAction,
                    )
                }
            }
        }
    }
}

@Composable
private fun IntelligentUiActionButton(
    action: IntelligentUiAction,
    emphasized: Boolean,
    enabled: Boolean,
    onAction: (IntelligentUiAction) -> Unit,
) {
    if (emphasized) {
        AppButton(
            enabled = enabled,
            onClick = { onAction(action) },
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
            modifier = Modifier.heightIn(min = 42.dp),
        ) {
            AppText(action.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    } else {
        AppOutlinedButton(
            enabled = enabled,
            onClick = { onAction(action) },
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
            modifier = Modifier.heightIn(min = 42.dp),
        ) {
            AppText(action.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
