package com.android.purebilibili.feature.dynamic

import com.android.purebilibili.data.model.response.ArchiveMajor
import com.android.purebilibili.data.model.response.DynamicAuthorModule
import com.android.purebilibili.data.model.response.DynamicBasic
import com.android.purebilibili.data.model.response.DynamicContentModule
import com.android.purebilibili.data.model.response.DynamicItem
import com.android.purebilibili.data.model.response.DynamicMajor
import com.android.purebilibili.data.model.response.DynamicMoreModule
import com.android.purebilibili.data.model.response.DynamicModules
import com.android.purebilibili.data.model.response.DynamicThreePointItem
import com.android.purebilibili.data.model.response.DynamicThreePointModal
import com.android.purebilibili.data.model.response.DynamicThreePointParams
import com.android.purebilibili.data.model.response.LiveRcmdMajor
import com.android.purebilibili.data.model.response.OpusMajor
import com.android.purebilibili.data.model.response.UgcSeasonMajor
import com.android.purebilibili.feature.dynamic.components.DynamicCardMediaAction
import com.android.purebilibili.feature.dynamic.components.DynamicCardPrimaryAction
import com.android.purebilibili.feature.dynamic.components.resolveDynamicCardMediaAction
import com.android.purebilibili.feature.dynamic.components.resolveDynamicCardPrimaryAction
import com.android.purebilibili.feature.video.viewmodel.CommentSortMode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DynamicInteractionPolicyTest {

    @Test
    fun `comment page result is rejected after reopening the same target`() {
        val target = DynamicCommentTarget(oid = 42L, type = 17)

        assertTrue(
            shouldApplyDynamicCommentPageResult(
                activeRequestId = 2L,
                requestId = 2L,
                activeTarget = target,
                requestTarget = target,
                activeSortMode = CommentSortMode.HOT,
                requestSortMode = CommentSortMode.HOT,
            )
        )
        assertFalse(
            shouldApplyDynamicCommentPageResult(
                activeRequestId = 3L,
                requestId = 2L,
                activeTarget = target,
                requestTarget = target,
                activeSortMode = CommentSortMode.HOT,
                requestSortMode = CommentSortMode.HOT,
            )
        )
    }

    @Test
    fun `video tab includes ugc season dynamics`() {
        val item = DynamicItem(type = "DYNAMIC_TYPE_UGC_SEASON")

        assertTrue(shouldIncludeDynamicItemInVideoTab(item))
    }

    @Test
    fun `video tab excludes pgc dynamics after server side tab parity change`() {
        val item = DynamicItem(type = "DYNAMIC_TYPE_PGC")

        assertFalse(shouldIncludeDynamicItemInVideoTab(item))
        assertTrue(shouldIncludeDynamicItemInPgcTab(item))
    }

    @Test
    fun `pgc tab includes items identified by their major pgc payload`() {
        val item = DynamicItem(
            type = "DYNAMIC_TYPE_COMMON_SQUARE",
            modules = DynamicModules(
                module_dynamic = DynamicContentModule(
                    major = DynamicMajor(
                        type = "MAJOR_TYPE_PGC",
                        pgc = ArchiveMajor(aid = "123")
                    )
                )
            )
        )

        assertTrue(shouldIncludeDynamicItemInPgcTab(item))
    }

    @Test
    fun `video tab excludes word dynamics`() {
        val item = DynamicItem(type = "DYNAMIC_TYPE_WORD")

        assertFalse(shouldIncludeDynamicItemInVideoTab(item))
    }

    @Test
    fun `resolve dynamic comment target prefers basic fields for video dynamics`() {
        val item = DynamicItem(
            id_str = "966281785469042740",
            type = "DYNAMIC_TYPE_AV",
            basic = DynamicBasic(
                comment_id_str = "1129813966",
                comment_type = 1,
                rid_str = "0"
            )
        )

        val target = resolveDynamicCommentTarget(item)

        assertEquals(DynamicCommentTarget(oid = 1129813966L, type = 1), target)
    }

    @Test
    fun `repost sync uses the space card without requiring a timeline entry`() {
        val card = DynamicItem(
            id_str = "801",
            type = "DYNAMIC_TYPE_AV",
            basic = DynamicBasic(comment_id_str = "92", comment_type = 1, rid_str = "0"),
        )
        val expected = DynamicCommentTarget(oid = 92L, type = 1)
        assertEquals(expected, resolveRepostCommentTarget("801", card) { null })
        assertNull(resolveRepostCommentTarget("802", card) { null })
        assertEquals(expected, resolveRepostCommentTarget("801", null) { card })
    }

    @Test
    fun `resolve dynamic delete action uses three point params`() {
        val item = DynamicItem(
            id_str = "fallback-id",
            modules = DynamicModules(
                module_more = DynamicMoreModule(
                    three_point_items = listOf(
                        DynamicThreePointItem(
                            label = "删除",
                            type = "THREE_POINT_DELETE",
                            modal = DynamicThreePointModal(
                                cancel = "取消",
                                confirm = "确认删除",
                                content = "动态删除后将无法恢复，请谨慎操作",
                                title = "要删除动态吗？"
                            ),
                            params = DynamicThreePointParams(
                                dyn_id_str = "1063487284684259332",
                                dyn_type = 1,
                                rid_str = "1063487284684259332"
                            )
                        )
                    )
                )
            )
        )

        val action = resolveDynamicDeleteAction(item)

        assertEquals("1063487284684259332", action?.dynamicId)
        assertEquals(1, action?.dynType)
        assertEquals("1063487284684259332", action?.rid)
        assertEquals("确认删除", action?.confirmText)
    }

    @Test
    fun `resolve dynamic delete action hidden when server menu is absent`() {
        val item = DynamicItem(id_str = "1063487284684259332")

        assertEquals(null, resolveDynamicDeleteAction(item))
    }

    @Test
    fun `resolve dynamic comment target falls back to ugc season aid`() {
        val item = DynamicItem(
            id_str = "966281785469042740",
            type = "DYNAMIC_TYPE_UGC_SEASON",
            modules = DynamicModules(
                module_dynamic = DynamicContentModule(
                    major = DynamicMajor(
                        type = "MAJOR_TYPE_UGC_SEASON",
                        ugc_season = UgcSeasonMajor(aid = 1456253104L)
                    )
                )
            )
        )

        val target = resolveDynamicCommentTarget(item)

        assertEquals(DynamicCommentTarget(oid = 1456253104L, type = 1), target)
    }

    @Test
    fun `resolve dynamic comment target uses article type from basic`() {
        val item = DynamicItem(
            id_str = "718372214316990512",
            type = "DYNAMIC_TYPE_ARTICLE",
            basic = DynamicBasic(
                comment_id_str = "37231101",
                comment_type = 12,
                rid_str = "37231101"
            )
        )

        val target = resolveDynamicCommentTarget(item)

        assertEquals(DynamicCommentTarget(oid = 37231101L, type = 12), target)
    }

    @Test
    fun `resolve dynamic comment target falls back to archive aid for av`() {
        val item = DynamicItem(
            id_str = "123",
            type = "DYNAMIC_TYPE_AV",
            modules = DynamicModules(
                module_dynamic = DynamicContentModule(
                    major = DynamicMajor(
                        type = "MAJOR_TYPE_ARCHIVE",
                        archive = ArchiveMajor(aid = "1756441068")
                    )
                )
            )
        )

        val target = resolveDynamicCommentTarget(item)

        assertEquals(DynamicCommentTarget(oid = 1756441068L, type = 1), target)
    }

    @Test
    fun `resolve dynamic comment target prefers documented basic fields for opus detail`() {
        val item = DynamicItem(
            id_str = "967717348014293017",
            type = "DYNAMIC_TYPE_DRAW",
            basic = DynamicBasic(
                comment_id_str = "326122895",
                comment_type = 11,
                rid_str = "326122895"
            ),
            modules = DynamicModules(
                module_dynamic = DynamicContentModule(
                    major = DynamicMajor(
                        type = "MAJOR_TYPE_OPUS"
                    )
                )
            )
        )

        val target = resolveDynamicCommentTarget(item)

        assertEquals(DynamicCommentTarget(oid = 326122895L, type = 11), target)
    }

    @Test
    fun `resolve dynamic comment targets keeps documented basic target before desktop fallback`() {
        val item = DynamicItem(
            id_str = "967717348014293017",
            type = "DYNAMIC_TYPE_DRAW",
            basic = DynamicBasic(
                comment_id_str = "326122895",
                comment_type = 11,
                rid_str = "326122895"
            ),
            modules = DynamicModules(
                module_dynamic = DynamicContentModule(
                    major = DynamicMajor(type = "MAJOR_TYPE_OPUS")
                )
            )
        )

        val targets = resolveDynamicCommentTargets(item)

        assertEquals(
            listOf(
                DynamicCommentTarget(oid = 326122895L, type = 11),
                DynamicCommentTarget(oid = 967717348014293017L, type = 17)
            ),
            targets
        )
    }

    @Test
    fun `resolve forwarded dynamic comment target uses dynamic id target`() {
        val item = DynamicItem(
            id_str = "967717348014293017",
            type = "DYNAMIC_TYPE_FORWARD",
            basic = DynamicBasic(
                comment_id_str = "967717348014293018",
                comment_type = 17
            )
        )

        val target = resolveDynamicCommentTarget(item)

        assertEquals(DynamicCommentTarget(oid = 967717348014293017L, type = 17), target)
    }

    @Test
    fun `forwarded image dynamic includes both forward dynamic and image comment targets`() {
        val item = DynamicItem(
            id_str = "1224850859523833879",
            type = "DYNAMIC_TYPE_FORWARD",
            basic = DynamicBasic(
                comment_id_str = "401730991",
                comment_type = 11
            )
        )

        assertEquals(
            listOf(
                DynamicCommentTarget(oid = 1224850859523833879L, type = 17),
                DynamicCommentTarget(oid = 401730991L, type = 11)
            ),
            resolveDynamicCommentTargets(item)
        )
    }

    @Test
    fun `resolve primary action prefers video even when forwarded`() {
        val forwarded = DynamicItem(
            type = "DYNAMIC_TYPE_FORWARD",
            orig = DynamicItem(
                id_str = "orig",
                modules = DynamicModules(
                    module_dynamic = DynamicContentModule(
                        major = DynamicMajor(
                            archive = ArchiveMajor(bvid = "BV1xx411c7mD")
                        )
                    )
                )
            )
        )

        val action = resolveDynamicCardPrimaryAction(forwarded)

        val videoAction = assertIs<DynamicCardPrimaryAction.OpenVideo>(action)
        assertEquals("BV1xx411c7mD", videoAction.bvid)
    }

    @Test
    fun `resolve primary action supports pgc dynamic major`() {
        val item = DynamicItem(
            type = "DYNAMIC_TYPE_PGC",
            modules = DynamicModules(
                module_dynamic = DynamicContentModule(
                    major = DynamicMajor(
                        type = "MAJOR_TYPE_PGC",
                        pgc = ArchiveMajor(
                            bvid = "BV1pgc123456",
                            aid = "11223344",
                            epid = 987654L,
                            season_id = 123456L
                        )
                    )
                )
            )
        )

        val action = resolveDynamicCardPrimaryAction(item)

        val bangumiAction = assertIs<DynamicCardPrimaryAction.OpenBangumi>(action)
        assertEquals(123456L, bangumiAction.seasonId)
        assertEquals(987654L, bangumiAction.epId)
    }

    @Test
    fun `resolve primary action returns live when content present`() {
        val liveJson = """{"live_play_info":{"room_id":123,"title":"Live","uid":456}}"""
        val item = DynamicItem(
            modules = DynamicModules(
                module_dynamic = DynamicContentModule(
                    major = DynamicMajor(
                        live_rcmd = LiveRcmdMajor(content = liveJson)
                    )
                )
            )
        )

        val action = resolveDynamicCardPrimaryAction(item)

        val live = assertIs<DynamicCardPrimaryAction.OpenLive>(action)
        assertEquals(123L, live.roomId)
        assertEquals("Live", live.title)
        assertEquals("456", live.uname)
    }

    @Test
    fun `resolve primary action falls back to dynamic detail when no video`() {
        val action = resolveDynamicCardPrimaryAction(buildDynamicItem("123"))

        val detailAction = assertIs<DynamicCardPrimaryAction.OpenDynamicDetail>(action)
        assertEquals("123", detailAction.dynamicId)
    }

    @Test
    fun `resolve primary action opens author when nothing else`() {
        val action = resolveDynamicCardPrimaryAction(
            DynamicItem(
                modules = DynamicModules(
                    module_author = DynamicAuthorModule(mid = 987654321L)
                )
            )
        )

        val userAction = assertIs<DynamicCardPrimaryAction.OpenUser>(action)
        assertEquals(987654321L, userAction.mid)
    }

    @Test
    fun `resolve media action previews draw images`() {
        val item = DynamicItem(
            modules = DynamicModules(
                module_dynamic = DynamicContentModule(
                    major = DynamicMajor(
                        draw = com.android.purebilibili.data.model.response.DrawMajor(
                            items = listOf(
                                com.android.purebilibili.data.model.response.DrawItem(src = "a"),
                                com.android.purebilibili.data.model.response.DrawItem(src = "b")
                            )
                        )
                    )
                )
            )
        )

        val action = resolveDynamicCardMediaAction(item, clickedIndex = 1)

        assertTrue(action is DynamicCardMediaAction.PreviewImages)
        assertEquals(listOf("a", "b"), action.images)
        assertEquals(1, action.initialIndex)
    }

    @Test
    fun `resolve media action previews opus images from forwarded card`() {
        val item = DynamicItem(
            type = "DYNAMIC_TYPE_FORWARD",
            orig = DynamicItem(
                modules = DynamicModules(
                    module_dynamic = DynamicContentModule(
                        major = DynamicMajor(
                            opus = OpusMajor(
                                pics = listOf(
                                    com.android.purebilibili.data.model.response.OpusPic(url = "x"),
                                    com.android.purebilibili.data.model.response.OpusPic(url = "y")
                                )
                            )
                        )
                    )
                )
            )
        )

        val action = resolveDynamicCardMediaAction(item, clickedIndex = 0)

        assertTrue(action is DynamicCardMediaAction.PreviewImages)
        assertEquals(listOf("x", "y"), action.images)
        assertEquals(0, action.initialIndex)
    }

    @Test
    fun `like count policy returns copied items instead of mutating raw models`() {
        val original = buildDynamicItem("123").copy(
            modules = DynamicModules(
                module_stat = com.android.purebilibili.data.model.response.DynamicStatModule(
                    like = com.android.purebilibili.data.model.response.StatItem(count = 7)
                )
            )
        )

        val updated = applyDynamicLikeCountChange(
            items = listOf(original),
            dynamicId = "123",
            toLiked = true
        )

        assertNotSame(original, updated.first())
        assertEquals(7, original.modules.module_stat?.like?.count)
        assertEquals(8, updated.first().modules.module_stat?.like?.count)
    }

    @Test
    fun `live room dynamic without basic comment subject is treated as comment unsupported`() {
        val liveItem = DynamicItem(
            id_str = "297321896818230123",
            type = "DYNAMIC_TYPE_LIVE",
            modules = DynamicModules(
                module_dynamic = DynamicContentModule(
                    major = DynamicMajor(
                        type = "MAJOR_TYPE_LIVE",
                        live = com.android.purebilibili.data.model.response.LiveMajor(
                            id = "12345",
                            title = "再回塔科夫PVE",
                        ),
                    )
                )
            ),
        )

        assertFalse(isDynamicCommentSupported(liveItem))
        assertNull(resolveDynamicCommentTarget(liveItem))
        assertEquals(emptyList(), resolveDynamicCommentTargets(liveItem))
    }

    @Test
    fun `forward of live room dynamic does not append invalid orig comment candidate`() {
        val liveOrig = DynamicItem(
            id_str = "297321896818230123",
            type = "DYNAMIC_TYPE_LIVE",
            modules = DynamicModules(
                module_dynamic = DynamicContentModule(
                    major = DynamicMajor(
                        type = "MAJOR_TYPE_LIVE",
                        live = com.android.purebilibili.data.model.response.LiveMajor(id = "12345"),
                    )
                )
            ),
        )
        val forwardItem = DynamicItem(
            id_str = "999888777666",
            type = "DYNAMIC_TYPE_FORWARD",
            orig = liveOrig,
        )

        assertTrue(isDynamicCommentSupported(forwardItem))
        assertEquals(
            listOf(DynamicCommentTarget(oid = 999888777666L, type = 17)),
            resolveDynamicCommentTargets(forwardItem),
        )
    }

    @Test
    fun `live room dynamic with explicit basic comment subject still resolves comment target`() {
        val liveItem = DynamicItem(
            id_str = "297321896818230123",
            type = "DYNAMIC_TYPE_LIVE",
            basic = com.android.purebilibili.data.model.response.DynamicBasic(
                comment_id_str = "555666",
                comment_type = 17,
            ),
            modules = DynamicModules(
                module_dynamic = DynamicContentModule(
                    major = DynamicMajor(type = "MAJOR_TYPE_LIVE")
                )
            ),
        )

        assertTrue(isDynamicCommentSupported(liveItem))
        assertEquals(
            DynamicCommentTarget(oid = 555666L, type = 17),
            resolveDynamicCommentTarget(liveItem),
        )
    }
}

private fun buildDynamicItem(id: String) = DynamicItem(id_str = id)
