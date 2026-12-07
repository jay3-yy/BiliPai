package com.android.purebilibili.feature.plugin

import com.android.purebilibili.core.store.CreatorSignalSnapshot
import com.android.purebilibili.core.store.TodayWatchDislikedVideoSnapshot
import com.android.purebilibili.core.store.TodayWatchFeedbackSnapshot
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

data class TodayWatchTasteSignalUiModel(
    val label: String,
    val value: String
)

data class TodayWatchRecentDislikedVideoUiModel(
    val title: String,
    val subtitle: String
)

data class TodayWatchTasteInsightState(
    val modeTitle: String,
    val modeSummary: String,
    val preferredCreators: List<TodayWatchTasteSignalUiModel>,
    val negativeSignals: List<TodayWatchTasteSignalUiModel>,
    val recentDislikedVideos: List<TodayWatchRecentDislikedVideoUiModel>
)

fun buildTodayWatchTasteInsightState(
    mode: TodayWatchPluginMode,
    feedbackSnapshot: TodayWatchFeedbackSnapshot,
    creatorSignals: List<CreatorSignalSnapshot>
): TodayWatchTasteInsightState {
    val preferredCreators = creatorSignals
        .sortedByDescending { it.score }
        .take(5)
        .map { signal ->
            TodayWatchTasteSignalUiModel(
                label = signal.name.ifBlank { localizedString(R.string.w15_up_mid_fmt, "UP主${signal.mid}", signal.mid) },
                value = localizedString(R.string.w15_tw_sig_count_fmt, "${signal.watchCount} 次", signal.watchCount)
            )
        }
    val negativeKeywords = feedbackSnapshot.dislikedKeywords
        .take(8)
        .map { keyword ->
            TodayWatchTasteSignalUiModel(label = keyword, value = localizedString(R.string.w15_tw_downweighted, "已降权"))
        }
    val negativeCreators = feedbackSnapshot.dislikedCreatorMids
        .take(4)
        .map { mid ->
            TodayWatchTasteSignalUiModel(label = localizedString(R.string.w15_up_mid_fmt, "UP主$mid", mid), value = localizedString(R.string.w15_tw_downweighted, "已降权"))
        }

    return TodayWatchTasteInsightState(
        modeTitle = when (mode) {
            TodayWatchPluginMode.RELAX -> localizedString(R.string.w15_tw_mode_relax, "今晚轻松看")
            TodayWatchPluginMode.LEARN -> localizedString(R.string.w15_tw_mode_learn, "深度学习看")
        },
        modeSummary = when (mode) {
            TodayWatchPluginMode.RELAX -> localizedString(R.string.w15_tw_relax_summary, "优先短时长、低刺激、近期更新和轻松主题；降低硬核学习与高刺激内容。")
            TodayWatchPluginMode.LEARN -> localizedString(R.string.w15_tw_learn_summary, "优先教程、科普、技术、复盘和中长时长内容；降低短平快娱乐内容。")
        },
        preferredCreators = preferredCreators,
        negativeSignals = negativeKeywords + negativeCreators,
        recentDislikedVideos = feedbackSnapshot.recentDislikedVideos
            .sortedByDescending { it.dislikedAtMillis }
            .take(6)
            .map { it.toUiModel() }
    )
}

private fun TodayWatchDislikedVideoSnapshot.toUiModel(): TodayWatchRecentDislikedVideoUiModel {
    return TodayWatchRecentDislikedVideoUiModel(
        title = title.ifBlank { bvid },
        subtitle = creatorName.ifBlank {
            if (creatorMid > 0L) localizedString(R.string.w15_up_mid_fmt, "UP主$creatorMid", creatorMid) else localizedString(R.string.w15_unknown_up, "未知 UP")
        }
    )
}
