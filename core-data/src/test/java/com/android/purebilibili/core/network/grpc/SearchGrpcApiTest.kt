package com.android.purebilibili.core.network.grpc

import com.android.purebilibili.core.util.IdUtils
import com.android.purebilibili.data.model.response.SearchSuggestItemType
import com.android.purebilibili.data.model.response.SearchSuggestPreIcon
import com.android.purebilibili.data.model.response.SearchType
import com.android.purebilibili.data.repository.SearchDuration
import com.android.purebilibili.data.repository.SearchOrder
import com.android.purebilibili.data.repository.SearchOrderSort
import com.android.purebilibili.data.repository.SearchUpOrder
import com.android.purebilibili.data.repository.SearchUserType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class SearchGrpcApiTest {

    @Test
    fun buildSuggest3Request_encodesKeywordHighlightAndTeenagersMode() {
        val bytes = buildSuggest3Request("黑神话")
        val fields = ProtoWire.parseFields(bytes)
        assertEquals("黑神话", fields.first { it.number == 1 }.let(ProtoWire::stringValue))
        assertEquals(1L, fields.first { it.number == 2 }.varint)
        assertEquals(0L, fields.firstOrNull { it.number == 3 }?.varint ?: 0L)
    }

    @Test
    fun parseSuggest3Reply_parsesKeywordHistoryUpDirectAndPgcDirect() {
        val keywordItem = ProtoWire.message(
            ProtoWire.string(2, "<suggest_high_light>黑神话</suggest_high_light>悟空"),
            ProtoWire.string(3, "黑神话悟空"),
            ProtoWire.int32(37, 1), // CLOCK
            ProtoWire.int32(38, 1), // ARROW
            ProtoWire.string(39, "历史搜索"),
            ProtoWire.bytes(
                24,
                ProtoWire.message(
                    ProtoWire.string(1, "热"),
                    ProtoWire.string(2, "#FFFFFF"),
                    ProtoWire.string(4, "#FB7299"),
                )
            ),
        )
        val upItem = ProtoWire.message(
            ProtoWire.string(2, "影视飓风"),
            ProtoWire.string(3, "影视飓风"),
            ProtoWire.string(5, "https://i0.hdslb.com/up.jpg"),
            ProtoWire.string(7, "upuser"),
            ProtoWire.int32(8, 7),
            ProtoWire.string(9, "author"),
            ProtoWire.bytes(11, ProtoWire.message(ProtoWire.int32(1, 0), ProtoWire.string(2, "官方认证"))),
            ProtoWire.int64(13, 946974L),
            ProtoWire.int32(14, 12000000),
            ProtoWire.int32(15, 6),
            ProtoWire.int32(16, 520),
            ProtoWire.string(27, "https://live.bilibili.com/777"),
            ProtoWire.int32(30, 1),
            ProtoWire.bool(32, true),
        )
        val pgcItem = ProtoWire.message(
            ProtoWire.string(2, "凡人修仙传"),
            ProtoWire.string(3, "凡人修仙传"),
            ProtoWire.string(5, "//i0.hdslb.com/pgc.jpg"),
            ProtoWire.int32(8, 8),
            ProtoWire.string(9, "bangumi"),
            ProtoWire.string(12, "28747"),
            ProtoWire.string(18, "番剧"),
            ProtoWire.string(19, "中国大陆"),
            ProtoWire.double(22, 9.7),
            ProtoWire.int32(23, 12345),
            ProtoWire.string(25, "玄幻 / 动作"),
        )
        val reply = ProtoWire.message(
            ProtoWire.string(1, "track_1"),
            ProtoWire.bytes(2, keywordItem),
            ProtoWire.bytes(2, upItem),
            ProtoWire.bytes(2, pgcItem),
        )

        val items = parseSuggest3Reply(reply)
        assertEquals(3, items.size)

        val kw = items[0]
        assertEquals(SearchSuggestItemType.KEYWORD, kw.type)
        assertEquals("黑神话悟空", kw.keyword)
        assertEquals(SearchSuggestPreIcon.CLOCK, kw.preIcon)
        assertTrue(kw.showFillBackArrow)
        assertEquals("热", kw.badges.single().text)

        val up = items[1]
        assertEquals(SearchSuggestItemType.UP, up.type)
        assertEquals(946974L, up.mid)
        assertEquals(777L, up.roomId)
        assertTrue(up.showLiveIcon)
        assertTrue(up.isSeniorMember)
        assertEquals(0, up.officialVerifyType)

        val pgc = items[2]
        assertEquals(SearchSuggestItemType.PGC, pgc.type)
        assertEquals(28747L, pgc.seasonId)
        assertEquals(9.7, pgc.rating, 0.01)
        assertEquals("https://i0.hdslb.com/pgc.jpg", pgc.cover)
    }

    @Test
    fun buildSearchAllRequest_encodesSortDurationsTidPubTimeCursorAndOrgQuery() {
        val bytes = buildSearchAllRequest(
            keyword = "test",
            order = SearchOrder.PUBDATE,
            durations = setOf(SearchDuration.UNDER_10MIN, SearchDuration.TEN_TO_30MIN),
            tids = 36,
            pubBegin = 1700000000L,
            pubEnd = 1700086400L,
            cursor = "next_cursor_1",
            isOrgQuery = true,
            pageSize = 20,
        )
        val fields = ProtoWire.parseFields(bytes)
        assertEquals("test", fields.first { it.number == 1 }.let(ProtoWire::stringValue))
        assertEquals(2L, fields.first { it.number == 2 }.varint)
        assertEquals("36", fields.first { it.number == 3 }.let(ProtoWire::stringValue))
        assertEquals("1,2", fields.first { it.number == 4 }.let(ProtoWire::stringValue))
        assertEquals(1L, fields.first { it.number == 7 }.varint)
        val pagination = ProtoWire.parseFields(fields.first { it.number == 10 }.bytes)
        assertEquals(20L, pagination.first { it.number == 1 }.varint)
        assertEquals("next_cursor_1", pagination.first { it.number == 2 }.let(ProtoWire::stringValue))
        assertEquals(1700000000L, fields.first { it.number == 17 }.varint)
        assertEquals(1700086400L, fields.first { it.number == 18 }.varint)
    }

    @Test
    fun parseSearchAllReply_filtersAdsAndParsesAvUpBangumiCorrectionAndRelated() {
        val sampleAid = 170001L
        val expectedBvid = IdUtils.av2bv(sampleAid)

        val avItem = ProtoWire.message(
            ProtoWire.string(1, "bilibili://video/$sampleAid"),
            ProtoWire.string(2, "$sampleAid"),
            ProtoWire.string(3, "av"),
            ProtoWire.bytes(
                37,
                ProtoWire.message(
                    ProtoWire.string(1, "<em class=\"keyword\">测试</em>视频"),
                    ProtoWire.string(2, "//i0.hdslb.com/v.jpg"),
                    ProtoWire.bytes(3, ProtoWire.message(ProtoWire.string(1, "高赞推荐"))),
                    ProtoWire.int32(8, 8888),
                    ProtoWire.int32(9, 123),
                    ProtoWire.string(10, "作者A"),
                    ProtoWire.string(12, "共3集 135:32"),
                    ProtoWire.int64(14, 1001L),
                    ProtoWire.int64(23, 1700000000L),
                ),
            ),
        )
        val adCmItem = ProtoWire.message(
            ProtoWire.string(2, "999"),
            ProtoWire.bytes(25, ProtoWire.message(ProtoWire.string(1, "广告卡片"))),
        )
        val gameItem = ProtoWire.message(
            ProtoWire.bytes(11, ProtoWire.message(ProtoWire.string(1, "游戏推广"))),
        )
        val aiItem = ProtoWire.message(
            ProtoWire.bytes(73, ProtoWire.message(ProtoWire.string(1, "AI问答"))),
        )
        val upItem = ProtoWire.message(
            ProtoWire.string(2, "2002"),
            ProtoWire.bytes(
                23,
                ProtoWire.message(
                    ProtoWire.string(1, "UP主B"),
                    ProtoWire.string(2, "//i0.hdslb.com/face.jpg"),
                    ProtoWire.int32(6, 5000),
                    ProtoWire.int32(7, 5),
                    ProtoWire.int32(10, 42),
                    ProtoWire.int64(11, 2002L),
                ),
            ),
        )
        val bangumiItem = ProtoWire.message(
            ProtoWire.string(2, "4004"),
            ProtoWire.bytes(
                38,
                ProtoWire.message(
                    ProtoWire.string(1, "测试番剧"),
                    ProtoWire.string(2, "//i0.hdslb.com/b.jpg"),
                    ProtoWire.double(9, 9.5),
                    ProtoWire.int64(20, 4004L),
                ),
            ),
        )
        val correctionItem = ProtoWire.message(
            ProtoWire.bytes(
                15,
                ProtoWire.message(
                    ProtoWire.int32(3, 1),
                    ProtoWire.string(5, "已为您展示"),
                    ProtoWire.string(6, "「正确词」"),
                    ProtoWire.string(7, "的搜索结果"),
                ),
            ),
        )
        val relatedItem = ProtoWire.message(
            ProtoWire.bytes(
                52,
                ProtoWire.message(
                    ProtoWire.string(1, "相关搜索"),
                    ProtoWire.bytes(2, ProtoWire.message(ProtoWire.string(1, "相关词1"), ProtoWire.string(3, "热门"))),
                ),
            ),
        )

        val response = ProtoWire.message(
            ProtoWire.string(1, "原词"),
            ProtoWire.bytes(3, ProtoWire.message(ProtoWire.string(1, "番剧"), ProtoWire.int32(2, 12), ProtoWire.int32(4, 7))),
            ProtoWire.bytes(3, ProtoWire.message(ProtoWire.string(1, "用户"), ProtoWire.int32(2, 34), ProtoWire.int32(4, 2))),
            ProtoWire.bytes(4, avItem),
            ProtoWire.bytes(4, adCmItem),
            ProtoWire.bytes(4, gameItem),
            ProtoWire.bytes(4, aiItem),
            ProtoWire.bytes(4, upItem),
            ProtoWire.bytes(4, bangumiItem),
            ProtoWire.bytes(4, correctionItem),
            ProtoWire.bytes(4, relatedItem),
            ProtoWire.bytes(7, ProtoWire.message(ProtoWire.string(1, "扩展词A"), ProtoWire.string(2, "扩展二级词"))),
            ProtoWire.bytes(11, ProtoWire.message(ProtoWire.string(1, "cursor_page_2"))),
            ProtoWire.int64(14, 1L),
        )

        val parsed = parseSearchAllReply(response, requestedKeyword = "错词")
        assertEquals(1, parsed.videos.size)
        assertEquals(expectedBvid, parsed.videos.single().bvid)
        assertEquals(8_132, parsed.videos.single().duration)
        assertEquals("高赞推荐", parsed.videos.single().badges.first().text)
        assertEquals(1, parsed.ups.size)
        assertEquals(2002L, parsed.ups.single().mid)
        assertEquals(1, parsed.bangumi.size)
        assertEquals(4004L, parsed.bangumi.single().seasonId)
        assertEquals(12, parsed.navCounts[SearchType.BANGUMI])
        assertEquals(34, parsed.navCounts[SearchType.UP])
        assertNotNull(parsed.correctionTip)
        assertEquals("错词", parsed.correctionTip.originalQuery)
        assertEquals("相关词1", parsed.relatedQueries.single().query)
        assertEquals(listOf("扩展词A", "扩展二级词"), parsed.extraWords)
        assertEquals("cursor_page_2", parsed.nextCursor)
        assertTrue(parsed.hasMore)
    }

    @Test
    fun buildAndParseSearchByType_handlesUpAndPagination() {
        val req = buildSearchByTypeRequest(
            typeCode = 2,
            keyword = "科技",
            cursor = "c2",
            upOrder = SearchUpOrder.FANS,
            upOrderSort = SearchOrderSort.DESC,
            upUserType = SearchUserType.VERIFIED,
        )
        val reqFields = ProtoWire.parseFields(req)
        assertEquals(2L, reqFields.first { it.number == 1 }.varint)
        assertEquals("科技", reqFields.first { it.number == 2 }.let(ProtoWire::stringValue))
        assertEquals(3L, reqFields.first { it.number == 5 }.varint)
        assertEquals(1L, reqFields.first { it.number == 6 }.varint)

        val reply = ProtoWire.message(
            ProtoWire.int32(2, 5),
            ProtoWire.bytes(
                6,
                ProtoWire.message(
                    ProtoWire.string(2, "99"),
                    ProtoWire.bytes(23, ProtoWire.message(ProtoWire.string(1, "UP99"), ProtoWire.int64(11, 99L))),
                ),
            ),
            ProtoWire.bytes(7, ProtoWire.message(ProtoWire.string(1, ""))),
            ProtoWire.int64(10, 5L),
        )
        val parsed = parseSearchByTypeReply(reply)
        assertEquals(1, parsed.ups.size)
        assertEquals(99L, parsed.ups.single().mid)
        assertFalse(parsed.hasMore)
    }
}
