package com.android.purebilibili.feature.home

import com.android.purebilibili.data.model.response.VideoItem

/**
 * 「首页推荐流多源混排」策略。
 *
 * 按调用方传入的来源顺序交错合并推荐流，并按内容身份去重与元数据互补。
 *
 * 纯函数、无副作用，便于单元测试。
 */
internal object HomeFeedMergePolicy {

    /**
     * 按指定顺序交错合并两条推荐流（app 在前，web 在后）。
     */
    fun mergeFeeds(web: List<VideoItem>, app: List<VideoItem>): List<VideoItem> =
        mergeOrderedFeeds(listOf(app, web))

    /**
     * 按 [orderedFeeds] 的先后顺序轮询交错合并多条推荐流，返回去重后的列表。
     *
     * - 每轮按 [orderedFeeds] 顺序各取第 `i` 项。
     * - 按 [keyOf] 去重，保留首个卡片的位置，后续副本可补全同一 UP 主的缺失头像和服务器反馈信息。
     * - 部分列表提前耗尽后，其余列表按原顺序继续追加到末尾。
     */
    fun mergeOrderedFeeds(orderedFeeds: List<List<VideoItem>>): List<VideoItem> {
        val nonEmptyFeeds = orderedFeeds.filter { it.isNotEmpty() }
        if (nonEmptyFeeds.isEmpty()) return emptyList()
        if (nonEmptyFeeds.size == 1) return nonEmptyFeeds.single()

        val totalCapacity = nonEmptyFeeds.sumOf { it.size }
        val indices = HashMap<String, Int>(totalCapacity)
        val merged = ArrayList<VideoItem>(totalCapacity)

        fun appendOrEnrich(item: VideoItem) {
            val key = keyOf(item)
            val index = indices[key]
            if (index == null) {
                indices[key] = merged.size
                merged.add(item)
            } else {
                val retained = merged[index]
                val fillOwnerFace = retained.owner.mid > 0L &&
                    retained.owner.mid == item.owner.mid &&
                    retained.owner.face.isBlank() &&
                    item.owner.face.isNotBlank()
                val fillFeedback = !retained.hasServerFeedback() && item.hasServerFeedback()
                if (fillOwnerFace || fillFeedback) {
                    merged[index] = retained.copy(
                        owner = if (fillOwnerFace) retained.owner.copy(face = item.owner.face) else retained.owner,
                        recommendationFeedback = if (fillFeedback) item.recommendationFeedback else retained.recommendationFeedback,
                    )
                }
            }
        }

        val maxLen = nonEmptyFeeds.maxOf { it.size }
        for (i in 0 until maxLen) {
            for (feed in nonEmptyFeeds) {
                if (i < feed.size) {
                    appendOrEnrich(feed[i])
                }
            }
        }
        return merged
    }

    private fun VideoItem.hasServerFeedback(): Boolean {
        val feedback = recommendationFeedback ?: return false
        return feedback.supportsServerSync &&
            feedback.goto.isNotBlank() &&
            feedback.param.isNotBlank() &&
            feedback.reasons.any { (it.id ?: 0L) > 0L && it.name.isNotBlank() }
    }

    /**
     * 首页视频列表共用的唯一标识：
     * 优先生态：dynamicId > bvid > aid > id。
     */
    fun keyOf(item: VideoItem): String {
        if (item.dynamicId.isNotBlank()) return "dyn:${item.dynamicId}"
        if (item.bvid.isNotBlank()) return "bvid:${item.bvid}"
        if (item.aid > 0) return "aid:${item.aid}"
        if (item.id > 0) return "id:${item.id}"
        return "${item.owner.mid}:${item.title}:${item.pubdate}"
    }
}
