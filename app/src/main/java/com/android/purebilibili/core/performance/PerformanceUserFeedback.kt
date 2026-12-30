package com.android.purebilibili.core.performance

import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString
import org.json.JSONArray
import org.json.JSONObject

internal enum class PerformanceSymptomTag(
    val key: String,
    private val resId: Int,
    private val fallbackLabel: String,
) {
    SCROLL_JANK("scroll_jank", R.string.perf_tag_scroll_jank, "列表滚动卡顿"),
    TRANSITION_JANK("transition_jank", R.string.perf_tag_transition_jank, "页面切换掉帧"),
    VIDEO_DETAIL_JANK("video_detail_jank", R.string.perf_tag_video_detail_jank, "进出视频页卡顿"),
    FREEZE_STALL("freeze_stall", R.string.perf_tag_freeze_stall, "偶发冻屏/卡顿"),
    THERMAL_THROTTLE("thermal_throttle", R.string.perf_tag_thermal_throttle, "发热/降频变卡"),
    VISUAL_EFFECT_JANK("visual_effect_jank", R.string.perf_tag_visual_effect_jank, "模糊/液态玻璃卡顿"),
    ;

    val label: String get() = localizedString(resId, fallbackLabel)

    companion object {
        fun labelForKey(key: String): String =
            entries.firstOrNull { it.key == key }?.label ?: key
    }
}

internal data class PerformanceUserFeedback(
    val tags: List<String> = emptyList(),
    val note: String = "",
) {
    val isEmpty: Boolean get() = tags.isEmpty() && note.isBlank()

    fun normalized(): PerformanceUserFeedback = PerformanceUserFeedback(
        tags = tags.map(String::trim).filter(String::isNotEmpty).distinct().take(12),
        note = note.trim().take(400),
    )

    fun toJson(): JSONObject = JSONObject()
        .put("tags", JSONArray(normalized().tags))
        .put("note", normalized().note)
}

internal fun parsePerformanceUserFeedback(report: JSONObject): PerformanceUserFeedback {
    val obj = report.optJSONObject("userFeedback") ?: return PerformanceUserFeedback()
    val tagsArray = obj.optJSONArray("tags")
    val tags = if (tagsArray == null) emptyList() else (0 until tagsArray.length())
        .mapNotNull { index -> tagsArray.optString(index).takeIf(String::isNotBlank) }
    val note = obj.optString("note", "").trim()
    return PerformanceUserFeedback(tags = tags, note = note).normalized()
}
