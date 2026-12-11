package com.android.purebilibili.data.model

import com.android.purebilibili.core.util.FormatUtils
import com.android.purebilibili.data.model.response.VideoItem

/**
 * 视频卡片信息区统计文案（时长 / 主统计 / 次统计）。
 *
 * 组合规则唯一维护于此：手机首页等卡片（feature/home VideoCard）与 TV 卡片
 * （app-tv TvVideoCard）消费同一实现，禁止端侧另写一份组合逻辑。
 */
data class VideoCardStatsTexts(
    val durationText: String,
    val primaryStatText: String,
    val secondaryStatText: String?,
)

fun resolveVideoCardStatsTexts(
    video: VideoItem,
    formatCount: (Long) -> String = FormatUtils::formatStat,
    formatProgress: (Int, Int) -> String = FormatUtils::formatProgress,
): VideoCardStatsTexts {
    val (view, danmaku) = video.resolvePlaybackCounts()
    val primaryStatText = view?.let { formatCount(it.toLong()) }
        ?: if (video.playbackCounts == null) formatProgress(video.progress, video.duration) else ""
    return VideoCardStatsTexts(
        durationText = FormatUtils.formatDuration(video.duration),
        primaryStatText = primaryStatText,
        secondaryStatText = danmaku?.let { formatCount(it.toLong()) },
    )
}
