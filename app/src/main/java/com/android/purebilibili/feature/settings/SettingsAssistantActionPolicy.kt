package com.android.purebilibili.feature.settings

import android.content.Context
import androidx.annotation.StringRes
import com.android.purebilibili.R
import com.android.purebilibili.core.plugin.PluginInfo
import com.android.purebilibili.core.plugin.bpx.BpxPermissions
import com.android.purebilibili.core.plugin.bpx.InstalledBpxRecord
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.plugin.sdk.PluginCapability
import java.util.Locale
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal enum class AssistantToggleActionId(
    val canonicalSettingId: String,
    @StringRes val titleRes: Int,
    @StringRes val enableEffectRes: Int,
    @StringRes val disableEffectRes: Int,
) {
    BACKGROUND_PLAYBACK(
        canonicalSettingId = "playback.background_playback_enabled",
        titleRes = R.string.settings_ai_action_bg_play_title,
        enableEffectRes = R.string.settings_ai_action_bg_play_on_effect,
        disableEffectRes = R.string.settings_ai_action_bg_play_off_effect,
    ),
    STOP_PLAYBACK_ON_EXIT(
        canonicalSettingId = "playback.stop_playback_on_exit",
        titleRes = R.string.settings_ai_action_stop_exit_title,
        enableEffectRes = R.string.settings_ai_action_stop_exit_on_effect,
        disableEffectRes = R.string.settings_ai_action_stop_exit_off_effect,
    ),
    AUTO_PLAY(
        canonicalSettingId = "playback.auto_play_enabled",
        titleRes = R.string.settings_ai_action_auto_play_title,
        enableEffectRes = R.string.settings_ai_action_auto_play_on_effect,
        disableEffectRes = R.string.settings_ai_action_auto_play_off_effect,
    ),
    AUTO_HIGHEST_QUALITY(
        canonicalSettingId = "playback.auto_highest_quality_enabled",
        titleRes = R.string.settings_ai_action_auto_quality_title,
        enableEffectRes = R.string.settings_ai_action_auto_quality_on_effect,
        disableEffectRes = R.string.settings_ai_action_auto_quality_off_effect,
    ),
    LOUDNESS_NORMALIZATION(
        canonicalSettingId = "playback.loudness_normalization_enabled",
        titleRes = R.string.settings_ai_action_loudness_title,
        enableEffectRes = R.string.settings_ai_action_loudness_on_effect,
        disableEffectRes = R.string.settings_ai_action_loudness_off_effect,
    ),
    SLEEP_TIMER_FADE_OUT(
        canonicalSettingId = "playback.sleep_timer_fade_out_enabled",
        titleRes = R.string.settings_ai_action_sleep_fade_title,
        enableEffectRes = R.string.settings_ai_action_sleep_fade_on_effect,
        disableEffectRes = R.string.settings_ai_action_sleep_fade_off_effect,
    ),
    REMEMBER_LAST_SPEED(
        canonicalSettingId = "playback.remember_last_playback_speed",
        titleRes = R.string.settings_ai_action_remember_speed_title,
        enableEffectRes = R.string.settings_ai_action_remember_speed_on_effect,
        disableEffectRes = R.string.settings_ai_action_remember_speed_off_effect,
    ),
}

internal data class AssistantSettingPlan(
    val actionId: AssistantToggleActionId,
    val expectedValue: Boolean,
    val targetValue: Boolean,
    val coupledStopExitValue: Boolean? = null,
    val expectedCoupledStopExitValue: Boolean? = null,
    val isUndo: Boolean = false,
)

internal sealed interface AssistantApplyResult {
    data class Applied(val plan: AssistantSettingPlan, val actualValue: Boolean) : AssistantApplyResult
    data class Stale(val currentValue: Boolean) : AssistantApplyResult
    data class ReadbackMismatch(val actualValue: Boolean) : AssistantApplyResult
    data object Cancelled : AssistantApplyResult
}

internal fun resolveAssistantToggleAction(settingId: String): AssistantToggleActionId? = when (settingId) {
    "playback.background_playback_enabled", "legacy.049" -> AssistantToggleActionId.BACKGROUND_PLAYBACK
    "playback.stop_playback_on_exit" -> AssistantToggleActionId.STOP_PLAYBACK_ON_EXIT
    "playback.auto_play_enabled" -> AssistantToggleActionId.AUTO_PLAY
    "playback.auto_highest_quality_enabled", "legacy.053" -> AssistantToggleActionId.AUTO_HIGHEST_QUALITY
    "playback.loudness_normalization_enabled" -> AssistantToggleActionId.LOUDNESS_NORMALIZATION
    "playback.sleep_timer_fade_out_enabled" -> AssistantToggleActionId.SLEEP_TIMER_FADE_OUT
    "playback.remember_last_playback_speed" -> AssistantToggleActionId.REMEMBER_LAST_SPEED
    else -> null
}

internal fun detectAssistantToggleIntent(question: String): Boolean? {
    val normalized = question.trim().lowercase(Locale.ROOT)
    val wantsDisable = listOf("关闭", "关掉", "禁用", "停用", "取消自动", "不要", "turn off", "disable")
        .any { normalized.contains(it) }
    val wantsEnable = listOf("开启", "打开", "启用", "打开自动", "turn on", "enable")
        .any { normalized.contains(it) }
    return when {
        wantsDisable && !wantsEnable -> false
        wantsEnable && !wantsDisable -> true
        else -> null
    }
}

internal fun rankAssistantSettingActions(
    candidates: List<SettingsSearchResult>,
    answer: String,
    maxActions: Int = 3,
): List<SettingsSearchResult> {
    if (maxActions <= 0 || candidates.isEmpty()) return emptyList()
    val filtered = candidates.filterNot { it.settingId == SETTINGS_ASSISTANT_SETTING_ID }
        .distinctBy { it.settingId }
    if (answer.isBlank()) return filtered.take(maxActions)
    val normalizedAnswer = answer.lowercase(Locale.ROOT)
    val mentioned = filtered.filter { result ->
        val title = result.title.trim().lowercase(Locale.ROOT)
        title.length >= 2 && normalizedAnswer.contains(title)
    }
    val remaining = filtered.filterNot { candidate -> mentioned.any { it.settingId == candidate.settingId } }
    return (mentioned + remaining).take(maxActions)
}

internal fun shouldAttachPluginSummary(question: String): Boolean {
    val normalized = question.trim().lowercase(Locale.ROOT)
    return listOf(
        "插件", "扩展", "装扮", "bpx", "plugin", "extension",
    ).any { normalized.contains(it) }
}

internal fun formatCapabilityLabel(capability: PluginCapability): String = when (capability) {
    PluginCapability.PLAYER_STATE -> "播放状态"
    PluginCapability.PLAYER_CONTROL -> "播放控制"
    PluginCapability.DANMAKU_STREAM -> "弹幕读取"
    PluginCapability.DANMAKU_MUTATION -> "弹幕修改"
    PluginCapability.PLAYBACK_CDN -> "播放线路"
    PluginCapability.RECOMMENDATION_CANDIDATES -> "推荐候选"
    PluginCapability.LOCAL_HISTORY_READ -> "本地历史读取"
    PluginCapability.LOCAL_FEEDBACK_READ -> "本地反馈读取"
    PluginCapability.NETWORK -> "网络"
    PluginCapability.PLUGIN_STORAGE -> "插件存储"
    PluginCapability.EXTERNAL_MEDIA_PLAYBACK -> "外部媒体播放"
    PluginCapability.FEED_SOURCE -> "信息流来源"
}

internal fun formatBpxPermissionTags(permissions: BpxPermissions): List<String> = buildList {
    if (permissions.networkDomains.isNotEmpty()) add("网络(${permissions.networkDomains.size}个域名)")
    if (permissions.videoContext.isNotEmpty()) add("视频上下文")
    if (permissions.storage) add("插件存储")
    if (permissions.externalPlayback) add("外部播放")
    if (permissions.clipboardWrite) add("剪贴板写入")
    if (permissions.openExternalLink) add("打开外链")
    if (permissions.draftRead) add("草稿读取")
    if (permissions.playerControl) add("播控")
    if (permissions.events.isNotEmpty()) add("事件订阅")
}

internal fun buildPluginPermissionSummary(
    builtinPlugins: List<PluginInfo>,
    bpxRecords: List<InstalledBpxRecord>,
    maxItems: Int = 24,
): String {
    if (builtinPlugins.isEmpty() && bpxRecords.isEmpty()) return ""
    val lines = mutableListOf<String>()
    val limit = maxItems.coerceAtLeast(0)
    val reservedExtensions = minOf(bpxRecords.size, limit / 3)
    for (info in builtinPlugins.take(limit - reservedExtensions)) {
        val status = if (info.enabled) "已启用" else "已停用"
        val caps = info.plugin.capabilityManifest.capabilities
            .map(::formatCapabilityLabel)
            .joinToString("、")
            .ifBlank { "无特殊能力" }
        lines += "- 内置 ${info.plugin.name} | $status | $caps"
    }
    val remaining = limit - lines.size
    for ((index, record) in bpxRecords.take(remaining).withIndex()) {
        val status = if (record.enabled) "已启用" else "已停用"
        val tags = formatBpxPermissionTags(record.manifest.permissions)
            .joinToString("、")
            .ifBlank { "无特殊权限" }
        lines += "- 扩展 #${index + 1} | $status | $tags"
    }
    val total = builtinPlugins.size + bpxRecords.size
    if (total > limit) {
        lines += "- 其余 ${total - limit} 项已省略"
    }
    return lines.joinToString("\n")
}

internal suspend fun readAssistantToggleValue(
    context: Context,
    actionId: AssistantToggleActionId,
): Boolean = when (actionId) {
    AssistantToggleActionId.BACKGROUND_PLAYBACK -> SettingsManager.getBackgroundPlaybackEnabled(context).first()
    AssistantToggleActionId.STOP_PLAYBACK_ON_EXIT -> SettingsManager.getStopPlaybackOnExit(context).first()
    AssistantToggleActionId.AUTO_PLAY -> SettingsManager.getAutoPlay(context).first()
    AssistantToggleActionId.AUTO_HIGHEST_QUALITY -> SettingsManager.getAutoHighestQuality(context).first()
    AssistantToggleActionId.LOUDNESS_NORMALIZATION -> SettingsManager.getLoudnessNormalizationEnabled(context).first()
    AssistantToggleActionId.SLEEP_TIMER_FADE_OUT -> SettingsManager.getSleepTimerFadeOutEnabled(context).first()
    AssistantToggleActionId.REMEMBER_LAST_SPEED -> SettingsManager.getRememberLastPlaybackSpeed(context).first()
}

private suspend fun writeAssistantToggleValue(
    context: Context,
    actionId: AssistantToggleActionId,
    value: Boolean,
) {
    when (actionId) {
        AssistantToggleActionId.BACKGROUND_PLAYBACK -> SettingsManager.setBackgroundPlaybackEnabled(context, value)
        AssistantToggleActionId.STOP_PLAYBACK_ON_EXIT -> SettingsManager.setStopPlaybackOnExit(context, value)
        AssistantToggleActionId.AUTO_PLAY -> SettingsManager.setAutoPlay(context, value)
        AssistantToggleActionId.AUTO_HIGHEST_QUALITY -> SettingsManager.setAutoHighestQuality(context, value)
        AssistantToggleActionId.LOUDNESS_NORMALIZATION -> SettingsManager.setLoudnessNormalizationEnabled(context, value)
        AssistantToggleActionId.SLEEP_TIMER_FADE_OUT -> SettingsManager.setSleepTimerFadeOutEnabled(context, value)
        AssistantToggleActionId.REMEMBER_LAST_SPEED -> SettingsManager.setRememberLastPlaybackSpeed(context, value)
    }
}

private val assistantSettingMutationMutex = Mutex()

internal suspend fun createAssistantSettingPlan(
    context: Context,
    actionId: AssistantToggleActionId,
    requestedTarget: Boolean? = null,
): AssistantSettingPlan {
    val current = readAssistantToggleValue(context, actionId)
    val target = requestedTarget ?: !current
    val currentStopExit = if (actionId == AssistantToggleActionId.BACKGROUND_PLAYBACK) {
        SettingsManager.getStopPlaybackOnExit(context).first()
    } else {
        null
    }
    val previousStopExit = if (actionId == AssistantToggleActionId.BACKGROUND_PLAYBACK && target) {
        currentStopExit
    } else {
        null
    }
    return AssistantSettingPlan(
        actionId = actionId,
        expectedValue = current,
        targetValue = target,
        coupledStopExitValue = previousStopExit,
        expectedCoupledStopExitValue = currentStopExit,
    )
}

internal fun AssistantSettingPlan.toUndoPlan(): AssistantSettingPlan {
    val postApplyCoupledStopExit = when {
        actionId != AssistantToggleActionId.BACKGROUND_PLAYBACK -> null
        targetValue -> false
        else -> expectedCoupledStopExitValue
    }
    return AssistantSettingPlan(
        actionId = actionId,
        expectedValue = targetValue,
        targetValue = expectedValue,
        coupledStopExitValue = coupledStopExitValue,
        expectedCoupledStopExitValue = postApplyCoupledStopExit,
        isUndo = true,
    )
}

internal suspend fun applyAssistantSettingPlan(
    context: Context,
    plan: AssistantSettingPlan,
    isCurrent: () -> Boolean,
): AssistantApplyResult = applyAssistantSettingPlanWithAccessors(
    plan = plan,
    isCurrent = isCurrent,
    readValue = { readAssistantToggleValue(context, it) },
    writeValue = { action, value -> writeAssistantToggleValue(context, action, value) },
)

/**
 * 写入层互斥比较与更新：确认和撤销都同时核对主值与联动关联值，防止手动修改后被旧快照覆盖。
 */
internal suspend fun applyAssistantSettingPlanWithAccessors(
    plan: AssistantSettingPlan,
    isCurrent: () -> Boolean,
    readValue: suspend (AssistantToggleActionId) -> Boolean,
    writeValue: suspend (AssistantToggleActionId, Boolean) -> Unit,
): AssistantApplyResult = assistantSettingMutationMutex.withLock {
    if (!isCurrent()) return@withLock AssistantApplyResult.Cancelled
    val latest = readValue(plan.actionId)
    if (latest != plan.expectedValue) {
        return@withLock AssistantApplyResult.Stale(latest)
    }
    if (plan.actionId == AssistantToggleActionId.BACKGROUND_PLAYBACK && plan.expectedCoupledStopExitValue != null) {
        val latestCoupled = readValue(AssistantToggleActionId.STOP_PLAYBACK_ON_EXIT)
        if (latestCoupled != plan.expectedCoupledStopExitValue) {
            return@withLock AssistantApplyResult.Stale(latest)
        }
    }
    if (!isCurrent()) return@withLock AssistantApplyResult.Cancelled
    writeValue(plan.actionId, plan.targetValue)
    if (plan.isUndo && plan.actionId == AssistantToggleActionId.BACKGROUND_PLAYBACK && plan.coupledStopExitValue == true) {
        if (!isCurrent()) return@withLock AssistantApplyResult.Cancelled
        writeValue(AssistantToggleActionId.STOP_PLAYBACK_ON_EXIT, true)
    }
    if (!isCurrent()) return@withLock AssistantApplyResult.Cancelled
    val actual = readValue(plan.actionId)
    if (actual != plan.targetValue) {
        return@withLock AssistantApplyResult.ReadbackMismatch(actual)
    }
    if (plan.actionId == AssistantToggleActionId.BACKGROUND_PLAYBACK) {
        val expectedStop = when {
            plan.isUndo && plan.coupledStopExitValue != null -> plan.coupledStopExitValue
            plan.targetValue -> false
            else -> plan.expectedCoupledStopExitValue
        }
        if (expectedStop != null && readValue(AssistantToggleActionId.STOP_PLAYBACK_ON_EXIT) != expectedStop) {
            return@withLock AssistantApplyResult.ReadbackMismatch(actual)
        }
    }
    AssistantApplyResult.Applied(plan, actual)
}
