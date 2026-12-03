package com.android.purebilibili.feature.home

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.ui.LocalNavigationBackHandler
import com.android.purebilibili.core.ui.components.AppFloatingToolbar
import com.android.purebilibili.core.ui.components.AppSnackbarHost
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.data.model.response.VideoItem
import com.android.purebilibili.feature.download.BatchDownloadReportDialog
import com.android.purebilibili.feature.download.FeedBatchDownloadModalHost
import com.android.purebilibili.feature.download.FeedBatchDownloadReport
import com.android.purebilibili.feature.download.FeedDownloadVideo
import com.android.purebilibili.feature.download.summarizeBatchDownloadQueueResult
import com.android.purebilibili.feature.download.supportsBatchVideoDownload
import kotlinx.coroutines.launch

internal fun VideoItem.supportsFeedDownload(): Boolean = supportsBatchVideoDownload()

internal class HomeDownloadSelection {
    private val selected = mutableStateMapOf<String, FeedDownloadVideo>()
    var active by mutableStateOf(false)
        private set
    val count: Int get() = selected.size
    var request by mutableStateOf<List<FeedDownloadVideo>?>(null)
        private set

    fun contains(bvid: String): Boolean = selected.containsKey(bvid)

    fun start(item: VideoItem) {
        active = true
        selected[item.bvid] = FeedDownloadVideo(item.bvid, item.title)
    }

    fun toggle(item: VideoItem) {
        if (!item.supportsFeedDownload()) return
        if (selected.remove(item.bvid) == null) selected[item.bvid] = FeedDownloadVideo(item.bvid, item.title)
    }

    fun openSingle(item: VideoItem) {
        request = listOf(FeedDownloadVideo(item.bvid, item.title))
    }

    fun openSelected() {
        if (selected.isNotEmpty()) request = selected.values.toList()
    }

    fun dismissRequest() {
        request = null
    }

    fun clearSelection() {
        active = false
        selected.clear()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HomeBatchDownloadHost(
    selection: HomeDownloadSelection,
    pageActive: Boolean,
    onOpenDownloads: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val bulletinController = com.android.purebilibili.core.ui.components.LocalAppBulletinController.current
    var report by remember { mutableStateOf<FeedBatchDownloadReport?>(null) }
    val request = selection.request
    LocalNavigationBackHandler(enabled = pageActive && selection.active && request == null) {
        selection.clearSelection()
    }
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        if (bulletinController == null) {
            AppSnackbarHost(hostState = snackbar, modifier = Modifier.fillMaxWidth())
        }
        if (pageActive && selection.active) {
            AppFloatingToolbar {
                AppText("已选 ${selection.count} 个", modifier = Modifier.padding(horizontal = 12.dp))
                AppTextButton(onClick = selection::clearSelection) { AppText("取消") }
                AppTextButton(enabled = selection.count > 0, onClick = selection::openSelected) { AppText("下载") }
            }
        }
    }
    FeedBatchDownloadModalHost(
        request = request,
        onDismissRequest = selection::dismissRequest,
        onCompleted = { completed ->
            selection.clearSelection()
            if (completed.failures.isNotEmpty()) {
                report = completed
            } else if (bulletinController != null) {
                bulletinController.show(
                    message = summarizeBatchDownloadQueueResult(completed.result),
                    tone = com.android.purebilibili.core.ui.components.AppBulletinTone.Success,
                    actionLabel = "查看下载",
                    onAction = onOpenDownloads,
                )
            } else {
                scope.launch {
                    if (snackbar.showSnackbar(
                            summarizeBatchDownloadQueueResult(completed.result),
                            actionLabel = "查看下载",
                        ) == SnackbarResult.ActionPerformed
                    ) {
                        onOpenDownloads()
                    }
                }
            }
        },
    )
    report?.let { completed ->
        BatchDownloadReportDialog(
            report = completed,
            onDismiss = { report = null },
            confirmLabel = "查看下载",
            onConfirm = {
                report = null
                onOpenDownloads()
            },
        )
    }
}
