package com.android.purebilibili.data.model.response

import com.android.purebilibili.core.util.FormatUtils
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FavoriteModelsMappingTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `folder metadata keeps existing editor values`() {
        val response = json.decodeFromString<FavoriteInfoResponse>(
            """{"code":0,"data":{"id":123,"title":"现有收藏夹","intro":"原有简介","cover":"https://example.com/folder.jpg","attr":22}}"""
        )
        val info = requireNotNull(response.data)
        assertEquals(123L, info.id)
        assertEquals("现有收藏夹", info.title)
        assertEquals("原有简介", info.intro)
        assertEquals("https://example.com/folder.jpg", info.cover)
        assertEquals(22, info.attr)
    }

    @Test
    fun `toVideoItem maps cid from ugc first_cid`() {
        val response = json.decodeFromString<FavoriteResourceResponse>(
            """
            {
              "code": 0,
              "data": {
                "medias": [
                  {
                    "id": 371494037,
                    "bvid": "BV1CZ4y1T7gC",
                    "title": "test",
                    "cover": "https://example.com/cover.jpg",
                    "duration": 546,
                    "upper": {
                      "mid": 686127,
                      "name": "籽岷",
                      "face": "https://example.com/face.jpg"
                    },
                    "cnt_info": {
                      "play": 1638040,
                      "danmaku": 7697,
                      "collect": 11256
                    },
                    "ugc": {
                      "first_cid": 216576581
                    }
                  }
                ]
              }
            }
            """.trimIndent()
        )

        val item = requireNotNull(response.data?.medias).first().toVideoItem()
        assertEquals(216576581L, item.cid)
    }

    @Test
    fun `toVideoItem falls back to bv_id when bvid is blank`() {
        val response = json.decodeFromString<FavoriteResourceResponse>(
            """
            {
              "code": 0,
              "data": {
                "medias": [
                  {
                    "id": 371494037,
                    "bvid": "",
                    "bv_id": "BV1CZ4y1T7gC",
                    "title": "test",
                    "cover": "https://example.com/cover.jpg",
                    "duration": 546
                  }
                ]
              }
            }
            """.trimIndent()
        )

        val item = requireNotNull(response.data?.medias).first().toVideoItem()
        assertEquals("BV1CZ4y1T7gC", item.bvid)
    }

    @Test
    fun `toVideoItem keeps favorite playback progress metadata`() {
        val response = json.decodeFromString<FavoriteResourceResponse>(
            """
            {
              "code": 0,
              "data": {
                "medias": [
                  {
                    "id": 371494037,
                    "bvid": "BV1CZ4y1T7gC",
                    "title": "test",
                    "cover": "https://example.com/cover.jpg",
                    "duration": 546,
                    "progress": 123,
                    "view_at": 1712345678,
                    "ugc": {
                      "first_cid": 216576581
                    }
                  }
                ]
              }
            }
            """.trimIndent()
        )

        val item = requireNotNull(response.data?.medias).first().toVideoItem()

        assertEquals(123, item.progress)
        assertEquals(1712345678L, item.view_at)
    }

    @Test
    fun `favorite search time falls back to fav_time when view_at is absent`() {
        // 收藏夹接口真实响应只给 fav_time（秒），不给 view_at；历史卡时间行依赖 view_at。
        val response = json.decodeFromString<FavoriteResourceResponse>(
            """
            {
              "code": 0,
              "data": {
                "medias": [
                  {
                    "id": 371494037,
                    "bvid": "BV1CZ4y1T7gC",
                    "title": "test",
                    "cover": "https://example.com/cover.jpg",
                    "duration": 138,
                    "fav_time": 1712345678,
                    "upper": { "mid": 686127, "name": "籽岷" },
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
        assertEquals(1712345678L, media.resolveDisplayTimeSeconds())

        // 直接调用收藏搜索生产路径使用的映射入口，验证历史卡拿到非零 view_at。
        val searchItem = media.toSearchResultVideoItem()
        assertEquals(1712345678L, searchItem.view_at)
        assertEquals("籽岷", searchItem.owner.name)
        assertEquals(216576581L, searchItem.cid)
        assertTrue(FormatUtils.formatHistoryViewTime(searchItem.view_at).isNotBlank())
    }

    @Test
    fun `favorite search time prefers view_at when both fields are present`() {
        val media = FavoriteData(view_at = 1712345678L, fav_time = 1600000000L)
        assertEquals(1712345678L, media.resolveDisplayTimeSeconds())
    }

    @Test
    fun `favorite search time stays empty when no timestamp is available`() {
        val media = FavoriteData()
        assertEquals(0L, media.resolveDisplayTimeSeconds())
        assertEquals("", FormatUtils.formatHistoryViewTime(media.resolveDisplayTimeSeconds()))
    }

    @Test
    fun `ordinary favorite mapping keeps raw view_at untouched`() {
        // 普通收藏列表继续用原始 view_at（不注入 fav_time），行为不受本次修复影响。
        val media = FavoriteData(id = 1L, bvid = "BV1", title = "test", fav_time = 1712345678L)
        assertEquals(0L, media.toVideoItem().view_at)
    }

    @Test
    fun `toVideoItem uses owner fallback when favorite resource upper is missing`() {
        val item = FavoriteData(
            id = 371494037,
            bvid = "BV1CZ4y1T7gC",
            title = "test"
        ).toVideoItem(
            ownerFallbackMid = 39366561L,
            ownerFallbackName = "阿虎医考"
        )

        assertEquals(39366561L, item.owner.mid)
        assertEquals("阿虎医考", item.owner.name)
    }

    @Test
    fun `toVideoItem maps vertical metadata from ugc dimension`() {
        val item = FavoriteData(
            id = 371494037,
            bvid = "BV1vertical",
            title = "test",
            cover = "https://example.com/cover.jpg",
            ugc = FavoriteUgc(
                first_cid = 216576581,
                dimension = Dimension(width = 1080, height = 1920)
            )
        )

        assertTrue(item.toVideoItem().isVertical)
    }

    @Test
    fun `favorite folder response keeps subscribed folder upper owner`() {
        val response = json.decodeFromString<FavFolderResponse>(
            """
            {
              "code": 0,
              "data": {
                "count": 1,
                "list": [
                  {
                    "id": 496307088,
                    "fid": 4963070,
                    "mid": 412466388,
                    "title": "入站必刷",
                    "upper": {
                      "mid": 412466388,
                      "name": "热门菌",
                      "face": ""
                    }
                  }
                ]
              }
            }
            """.trimIndent()
        )

        val folder = requireNotNull(response.data?.list).single()
        assertEquals(412466388L, folder.upper?.mid)
        assertEquals("热门菌", folder.upper?.name)
    }
}
