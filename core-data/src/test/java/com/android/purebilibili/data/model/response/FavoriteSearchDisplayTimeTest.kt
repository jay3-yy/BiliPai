package com.android.purebilibili.data.model.response

import com.android.purebilibili.core.util.FormatUtils
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 收藏搜索结果「历史卡时间行」的数据源回归测试。
 *
 * 收藏夹接口 `x/v3/fav/resource/list` 不返回 `view_at`，只返回 `fav_time`（Unix 秒）；
 * 历史卡依赖 `VideoItem.view_at`，因此搜索映射必须把可用时间归一到该字段。
 */
class FavoriteSearchDisplayTimeTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `fav_time is deserialized and used when view_at is absent`() {
        val response = json.decodeFromString<FavoriteResourceResponse>(
            """
            {
              "code": 0,
              "data": {
                "medias": [
                  {
                    "id": 371494037,
                    "type": 2,
                    "bvid": "BV1CZ4y1T7gC",
                    "title": "test",
                    "cover": "https://example.com/cover.jpg",
                    "duration": 138,
                    "fav_time": 1712345678,
                    "upper": { "mid": 686127, "name": "UP" },
                    "cnt_info": { "play": 10, "danmaku": 2 },
                    "ugc": { "first_cid": 216576581 }
                  }
                ]
              }
            }
            """.trimIndent()
        )
        val media = requireNotNull(response.data?.medias).single()

        assertEquals(0L, media.view_at)
        assertEquals(1712345678L, media.fav_time)
        assertEquals(1712345678L, media.resolveDisplayTimeSeconds())

        // 直接调用收藏搜索生产路径使用的映射入口。
        val searchItem = media.toSearchResultVideoItem()
        assertEquals(1712345678L, searchItem.view_at)
        assertEquals("UP", searchItem.owner.name)
        assertEquals(216576581L, searchItem.cid)
        assertEquals(10, searchItem.stat.view)
        assertEquals(2, searchItem.stat.danmaku)
        assertTrue(FormatUtils.formatHistoryViewTime(searchItem.view_at).isNotBlank())
    }

    @Test
    fun `view_at wins when both fields are present`() {
        assertEquals(
            1712345678L,
            resolveFavoriteDisplayTimeSeconds(
                viewAt = 1712345678L,
                favTime = 1600000000L,
            ),
        )
    }

    @Test
    fun `zero timestamps stay blank in the history formatter`() {
        assertEquals(0L, resolveFavoriteDisplayTimeSeconds(viewAt = 0L, favTime = 0L))
        assertEquals("", FormatUtils.formatHistoryViewTime(0L))
    }

    @Test
    fun `seconds are passed through without millisecond conversion`() {
        // 收藏时间 / 历史观看时间均为 Unix 秒，FormatUtils.formatHistoryViewTime 也按秒解析。
        val favTimeSeconds = 1_712_345_678L
        assertEquals(favTimeSeconds, resolveFavoriteDisplayTimeSeconds(0L, favTimeSeconds))
    }
}
