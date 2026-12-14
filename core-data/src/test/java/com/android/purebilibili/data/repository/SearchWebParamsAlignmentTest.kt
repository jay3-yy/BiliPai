package com.android.purebilibili.data.repository

import com.android.purebilibili.data.model.response.SearchActivityItem
import com.android.purebilibili.data.model.response.SearchVideoItem
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SearchWebParamsAlignmentTest {

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    @Test
    fun `searchAll params align with PiliPlus web search`() {
        val params = buildSearchAllWebParams(keyword = "黑神话 悟空", page = 1)
        assertEquals("all", params["search_type"])
        assertEquals("黑神话 悟空", params["keyword"])
        assertEquals("1", params["page"])
        assertEquals("0", params["duration"])
        assertEquals("20", params["page_size"])
        assertEquals("pc", params["platform"])
        assertEquals("1430654", params["web_location"])
        assertNull(params["order"])
        assertNull(params["tids"])
    }

    @Test
    fun `searchVideo omits default totalrank order and zero tids`() {
        val defaultParams = buildSearchVideoWebParams(
            keyword = "test",
            order = SearchOrder.TOTALRANK,
            duration = SearchDuration.ALL,
            tids = 0,
            page = 2,
        )
        assertEquals("video", defaultParams["search_type"])
        assertEquals("20", defaultParams["page_size"])
        assertNull(defaultParams["order"])
        assertEquals("0", defaultParams["duration"])
        assertNull(defaultParams["tids"])
        assertNull(defaultParams["pubtime_begin_s"])
        assertNull(defaultParams["pubtime_end_s"])

        val filteredParams = buildSearchVideoWebParams(
            keyword = "test",
            order = SearchOrder.CLICK,
            duration = SearchDuration.TEN_TO_30MIN,
            tids = 36,
            page = 1,
            pubBegin = 1700000000L,
            pubEnd = 1700086400L,
        )
        assertEquals("click", filteredParams["order"])
        assertEquals("2", filteredParams["duration"])
        assertEquals("36", filteredParams["tids"])
        assertEquals("1700000000", filteredParams["pubtime_begin_s"])
        assertEquals("1700086400", filteredParams["pubtime_end_s"])
    }

    @Test
    fun `searchUp omits default order instead of sending zero`() {
        val defaultParams = buildSearchUpWebParams(keyword = "影视飓风", page = 1)
        assertEquals("bili_user", defaultParams["search_type"])
        assertEquals("20", defaultParams["page_size"])
        assertNull(defaultParams["order"])
        assertEquals("0", defaultParams["order_sort"])
        assertEquals("0", defaultParams["user_type"])

        val sortedParams = buildSearchUpWebParams(
            keyword = "影视飓风",
            page = 1,
            order = SearchUpOrder.FANS,
            orderSort = SearchOrderSort.ASC,
            userType = SearchUserType.UP,
        )
        assertEquals("fans", sortedParams["order"])
        assertEquals("1", sortedParams["order_sort"])
        assertEquals("1", sortedParams["user_type"])
    }

    @Test
    fun `searchLive and searchArticle omit default orders and use page size 20`() {
        val liveDefault = buildSearchLiveWebParams(keyword = "英雄联盟", page = 1)
        assertEquals("live_room", liveDefault["search_type"])
        assertEquals("20", liveDefault["page_size"])
        assertNull(liveDefault["order"])

        val liveNewest = buildSearchLiveWebParams(
            keyword = "英雄联盟",
            page = 1,
            order = SearchLiveOrder.LIVE_TIME,
        )
        assertEquals("live_time", liveNewest["order"])

        val articleDefault = buildSearchArticleWebParams(keyword = "评测", page = 1)
        assertEquals("article", articleDefault["search_type"])
        assertEquals("20", articleDefault["page_size"])
        assertNull(articleDefault["order"])
        assertEquals("0", articleDefault["category_id"])
    }

    @Test
    fun `search referer encodes keyword with percent20`() {
        assertEquals(
            "https://search.bilibili.com/all?keyword=%E9%BB%91%E7%A5%9E%E8%AF%9D%20%E6%82%9F%E7%A9%BA",
            buildSearchReferer("all", "黑神话 悟空"),
        )
    }

    @Test
    fun `searchVideoItem maps danmaku upic roomid and type badges`() {
        val liveItem = json.decodeFromString<SearchVideoItem>(
            """
            {
              "type": "live_room",
              "id": 0,
              "roomid": 778899,
              "title": "<em class=\"keyword\">直播</em>标题",
              "pic": "//i0.hdslb.com/cover.jpg",
              "author": "主播A",
              "upic": "//i0.hdslb.com/face.jpg",
              "play": 1200,
              "danmaku": 345
            }
            """.trimIndent()
        ).toVideoItem()

        assertEquals(778899L, liveItem.id)
        assertEquals("https://i0.hdslb.com/cover.jpg", liveItem.pic)
        assertEquals("https://i0.hdslb.com/face.jpg", liveItem.owner.face)
        assertEquals(345, liveItem.stat.danmaku)
        assertEquals("直播", liveItem.badges.single().text)

        val ketangItem = json.decodeFromString<SearchVideoItem>(
            """
            {
              "type": "ketang",
              "id": 12345,
              "title": "课程",
              "arcurl": "https://www.bilibili.com/cheese/play/ss12345"
            }
            """.trimIndent()
        ).toVideoItem()
        assertTrue(ketangItem.isLessonVideo)
        assertEquals("课堂", ketangItem.badges.single().text)

        val activity = json.decodeFromString<SearchActivityItem>(
            """
            {
              "id": 88,
              "title": "<em class=\"keyword\">活动</em>",
              "desc": "说明",
              "cover": "//i0.hdslb.com/act.jpg",
              "url": "https://live.bilibili.com/activity/88",
              "status": 1
            }
            """.trimIndent()
        ).cleanupFields()
        assertEquals("活动", activity.title)
        assertEquals("https://i0.hdslb.com/act.jpg", activity.cover)
        assertFalse(activity.url.isBlank())
    }
}
