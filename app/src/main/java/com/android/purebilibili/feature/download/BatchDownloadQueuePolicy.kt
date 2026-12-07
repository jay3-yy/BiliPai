package com.android.purebilibili.feature.download
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

internal data class BatchDownloadQueueResult(
    val addedCount: Int,
    val skippedExistingCount: Int,
    val failedCount: Int
)

internal fun summarizeBatchDownloadQueueResult(
    result: BatchDownloadQueueResult
): String {
    val segments = buildList {
        if (result.addedCount > 0) add(localizedString(R.string.w13_dl_batch_added_fmt, "已加入 ${result.addedCount} 个任务", result.addedCount))
        if (result.skippedExistingCount > 0) add(localizedString(R.string.w13_dl_batch_skipped_fmt, "${result.skippedExistingCount} 个已存在", result.skippedExistingCount))
        if (result.failedCount > 0) add(localizedString(R.string.w13_dl_batch_failed_fmt, "${result.failedCount} 个失败", result.failedCount))
    }
    return segments.joinToString("，").ifBlank { localizedString(R.string.w13_dl_batch_none_added, "未加入任何任务") }
}
