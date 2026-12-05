package com.android.purebilibili.feature.download

import com.android.purebilibili.core.util.Logger
import com.android.purebilibili.data.model.response.SponsorCategory
import com.android.purebilibili.data.model.response.SponsorSegment
import com.android.purebilibili.data.repository.SponsorBlockRepository
import com.android.purebilibili.feature.plugin.SponsorBlockConfig
import com.android.purebilibili.feature.plugin.SponsorBlockDataSourceMode
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.Serializable

@Serializable
data class DownloadSponsorSnapshot(
    val serverBaseUrl: String,
    val segments: List<SponsorSegment>,
)

internal fun DownloadTask.canDownloadSponsorSnapshot(config: SponsorBlockConfig): Boolean =
    bvid.isNotBlank() && cid > 0L &&
        config.dataSourceMode != SponsorBlockDataSourceMode.LOCAL_ONLY &&
        sponsorSnapshot?.serverBaseUrl != config.serverBaseUrl

internal suspend fun fetchDownloadSponsorSnapshot(
    task: DownloadTask,
    config: SponsorBlockConfig,
): DownloadSponsorSnapshot? {
    if (!task.canDownloadSponsorSnapshot(config)) return null
    return try {
        DownloadSponsorSnapshot(
            serverBaseUrl = config.serverBaseUrl,
            segments = SponsorBlockRepository.loadSegments(
                bvid = task.bvid,
                cid = task.cid,
                categories = SponsorCategory.ALL_CATEGORIES,
                baseUrl = config.serverBaseUrl,
            ),
        )
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Logger.w("DownloadManager", "下载空降片段失败，保留已有缓存：${error.message}")
        null
    }
}
