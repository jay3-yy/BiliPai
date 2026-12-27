package com.android.purebilibili.feature.appfunctions

import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString
import com.android.purebilibili.data.model.response.TimelineDay
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException

internal const val APP_FUNCTION_SEARCH_CONTENT = "com.android.purebilibili.search_content"
internal const val APP_FUNCTION_OPEN_WATCH_LATER = "com.android.purebilibili.open_watch_later"
internal const val APP_FUNCTION_RESUME_AUDIO = "com.android.purebilibili.resume_background_audio"
internal const val APP_FUNCTION_QUERY_TODAY_BANGUMI = "com.android.purebilibili.query_today_bangumi"

internal sealed interface BiliPaiAppFunctionAction {
    data class SearchContent(val query: String) : BiliPaiAppFunctionAction
    data object OpenWatchLater : BiliPaiAppFunctionAction
    data object ResumeBackgroundAudio : BiliPaiAppFunctionAction
    data object QueryTodayBangumi : BiliPaiAppFunctionAction

    val requiresPrivacyCheck: Boolean
        get() = when (this) {
            OpenWatchLater, ResumeBackgroundAudio -> true
            is SearchContent, QueryTodayBangumi -> false
        }
}

internal sealed interface AppFunctionParseResult {
    data class Valid(val action: BiliPaiAppFunctionAction) : AppFunctionParseResult
    data class UnknownFunction(val functionId: String) : AppFunctionParseResult
    data class InvalidArgument(val reason: String) : AppFunctionParseResult
}

internal enum class AppFunctionFailureKind {
    CANCELLED_BY_CALLER,
    TIMED_OUT,
    PRIVACY_DENIED,
    UNKNOWN_ERROR,
}

internal enum class AppFunctionDeliveryGate {
    DELIVER,
    CANCELLED,
    PRIVACY_DENIED,
}

internal data class WatchLaterFunctionOutcome(
    val summary: String,
    val items: List<String>,
    val pageOpened: Boolean,
    val previewStatus: String, // "ok" | "empty" | "not_logged_in" | "failed"
)

internal data class ResumeAudioFunctionOutcome(
    val summary: String,
    val title: String,
    val playbackState: String, // "playing" | "play_dispatched"
)

internal fun validateAppFunctionCallerPackage(callingPackage: String?): Boolean =
    !callingPackage.isNullOrBlank()

internal fun parseBiliPaiAppFunctionRequest(
    functionId: String,
    queryParam: String?,
): AppFunctionParseResult = when (functionId.trim()) {
    APP_FUNCTION_SEARCH_CONTENT -> {
        val cleanQuery = queryParam?.trim().orEmpty()
        if (cleanQuery.isEmpty()) {
            AppFunctionParseResult.InvalidArgument(localizedString(R.string.w15_af_missing_query, "缺少搜索关键词参数 query"))
        } else {
            AppFunctionParseResult.Valid(BiliPaiAppFunctionAction.SearchContent(cleanQuery.take(100)))
        }
    }
    APP_FUNCTION_OPEN_WATCH_LATER -> AppFunctionParseResult.Valid(BiliPaiAppFunctionAction.OpenWatchLater)
    APP_FUNCTION_RESUME_AUDIO -> AppFunctionParseResult.Valid(BiliPaiAppFunctionAction.ResumeBackgroundAudio)
    APP_FUNCTION_QUERY_TODAY_BANGUMI -> AppFunctionParseResult.Valid(BiliPaiAppFunctionAction.QueryTodayBangumi)
    else -> AppFunctionParseResult.UnknownFunction(functionId)
}

/**
 * 明确区分调用方取消与执行超时：
 * `TimeoutCancellationException` 也是 `CancellationException` 子类，必须单独识别以免误报用户取消。
 */
internal fun classifyAppFunctionFailure(
    error: Throwable,
    callerCanceled: Boolean,
): AppFunctionFailureKind = when {
    callerCanceled -> AppFunctionFailureKind.CANCELLED_BY_CALLER
    error is TimeoutCancellationException -> AppFunctionFailureKind.TIMED_OUT
    error is CancellationException -> AppFunctionFailureKind.CANCELLED_BY_CALLER
    error is SecurityException -> AppFunctionFailureKind.PRIVACY_DENIED
    else -> AppFunctionFailureKind.UNKNOWN_ERROR
}

/**
 * 回传前复核取消信号与隐私锁：查询过程中隐私锁被开启或系统取消时拒绝回传过期结果。
 */
internal fun evaluateAppFunctionDeliveryGate(
    callerCanceled: Boolean,
    requiresPrivacyCheck: Boolean,
    privacyProtectedNow: Boolean,
    sameAccountSession: Boolean = true,
): AppFunctionDeliveryGate = when {
    callerCanceled -> AppFunctionDeliveryGate.CANCELLED
    requiresPrivacyCheck && (!sameAccountSession || privacyProtectedNow) -> AppFunctionDeliveryGate.PRIVACY_DENIED
    else -> AppFunctionDeliveryGate.DELIVER
}

/**
 * 保证每次系统调用只完成一次回调（成功或失败互斥），避免并发超时与取消竞态导致重复回传。
 */
internal class SingleShotAppFunctionDispatcher<R, E>(
    private val onResult: (R) -> Unit,
    private val onError: (E) -> Unit,
) {
    private val completed = AtomicBoolean(false)

    fun deliverResult(result: R): Boolean {
        if (!completed.compareAndSet(false, true)) return false
        onResult(result)
        return true
    }

    fun deliverError(error: E): Boolean {
        if (!completed.compareAndSet(false, true)) return false
        onError(error)
        return true
    }

    val isCompleted: Boolean get() = completed.get()
}

/**
 * 将“打开稍后再看页面”与“获取预览条目”分开报告：预览读取失败不解释为列表为空。
 */
internal fun buildWatchLaterFunctionOutcome(
    isLoggedIn: Boolean,
    previewResult: Result<List<String>>?,
): WatchLaterFunctionOutcome {
    if (!isLoggedIn) {
        return WatchLaterFunctionOutcome(
            summary = localizedString(R.string.w15_af_wl_opened, "已打开稍后再看"),
            items = emptyList(),
            pageOpened = true,
            previewStatus = "not_logged_in",
        )
    }
    if (previewResult == null || previewResult.isFailure) {
        return WatchLaterFunctionOutcome(
            summary = "${localizedString(R.string.w15_af_wl_opened, "已打开稍后再看")}（预览暂不可用）",
            items = emptyList(),
            pageOpened = true,
            previewStatus = "failed",
        )
    }
    val items = previewResult.getOrDefault(emptyList()).filter { it.isNotBlank() }.take(5)
    return if (items.isNotEmpty()) {
        WatchLaterFunctionOutcome(
            summary = localizedString(R.string.w15_af_wl_opened_fmt, "已打开稍后再看，包含 ${items.size} 条最新待看内容", items.size),
            items = items,
            pageOpened = true,
            previewStatus = "ok",
        )
    } else {
        WatchLaterFunctionOutcome(
            summary = localizedString(R.string.w15_af_wl_opened, "已打开稍后再看"),
            items = emptyList(),
            pageOpened = true,
            previewStatus = "empty",
        )
    }
}

/**
 * 明确区分“播放指令已发出”与“控制器已处于播放态”。
 */
internal fun buildResumeAudioFunctionOutcome(
    title: String,
    isPlayingNow: Boolean,
): ResumeAudioFunctionOutcome {
    val cleanTitle = title.trim()
    val state = if (isPlayingNow) "playing" else "play_dispatched"
    val summary = if (isPlayingNow) {
        localizedString(R.string.w15_af_audio_resumed_fmt, "已开始后台听视频续播：$cleanTitle", cleanTitle)
    } else {
        "已发送后台听视频续播指令：$cleanTitle"
    }
    return ResumeAudioFunctionOutcome(
        summary = summary,
        title = cleanTitle,
        playbackState = state,
    )
}

/**
 * 仅格式化公开番剧更新时间线，绝不附带个人追番状态。
 */
internal fun formatTodayBangumiSummaryItems(
    days: List<TimelineDay>,
    maxItems: Int = 8,
): List<String> {
    val today = days.firstOrNull { it.isToday == 1 } ?: days.firstOrNull() ?: return emptyList()
    return today.episodes.orEmpty()
        .filter { it.title.isNotBlank() }
        .take(maxItems.coerceAtLeast(1))
        .map { ep ->
            buildList {
                if (ep.pubTime.isNotBlank()) add(ep.pubTime)
                add(ep.title.trim())
                if (ep.pubIndex.isNotBlank()) add(ep.pubIndex.trim())
            }.joinToString(" · ")
        }
}
