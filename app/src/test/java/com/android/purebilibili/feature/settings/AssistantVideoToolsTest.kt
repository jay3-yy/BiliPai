package com.android.purebilibili.feature.settings

import com.android.purebilibili.core.ai.AiSceneId
import com.android.purebilibili.core.ai.AiTaskLease
import com.android.purebilibili.core.ai.AiTaskSessionSnapshot
import com.android.purebilibili.core.ai.AiToolCallRequest
import com.android.purebilibili.core.ai.AiToolEntrySurface
import com.android.purebilibili.core.ai.AiToolGateRequest
import com.android.purebilibili.core.ai.AiToolStreamResponse
import com.android.purebilibili.core.store.AccountSessionIdentity
import com.android.purebilibili.data.model.response.ArchiveMajor
import com.android.purebilibili.data.model.response.DynamicAuthorModule
import com.android.purebilibili.data.model.response.DynamicContentModule
import com.android.purebilibili.data.model.response.DynamicDesc
import com.android.purebilibili.data.model.response.DynamicItem
import com.android.purebilibili.data.model.response.DynamicMajor
import com.android.purebilibili.data.model.response.DynamicModules
import com.android.purebilibili.data.model.response.HistoryData
import com.android.purebilibili.data.model.response.HistoryPage
import com.android.purebilibili.data.model.response.VideoItem
import com.android.purebilibili.data.repository.SearchDuration
import com.android.purebilibili.data.repository.SearchOrder
import java.time.Instant
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking

class AssistantVideoToolsTest {
    private val now = Instant.parse("2026-12-29T16:05:00Z").epochSecond
    private val snapshot = AiTaskSessionSnapshot(
        true, AccountSessionIdentity(mid = 10L, generation = 1L), "settings_local", 1L,
        "https://example.org", true, 1L, true, 1L, 0L,
    )

    private suspend fun call(
        session: AssistantVideoSession,
        name: String,
        args: String,
        locked: Boolean = false,
    ): SettingsToolExecutionOutcome = executeNativeSettingsAssistantToolCalls(
        response = AiToolStreamResponse("", listOf(AiToolCallRequest("id", name, args)), false, "tool_calls"),
        previouslySeenCallIds = emptySet(),
        baseGateRequest = { tool, step ->
            AiToolGateRequest(
                tool, AiToolEntrySurface.IN_APP_SETTINGS_ASSISTANT, true, locked, step,
                lease = AiTaskLease(1L, AiSceneId.SETTINGS_ASSISTANT, snapshot),
                currentSession = snapshot,
            )
        },
        handlers = NativeSettingsToolHandlers(
            querySettings = { _, _, _ -> emptyList() },
            inspectSettings = { _, _ -> emptyList() },
            listWritableSettings = { emptyList() },
            proposeChange = { _, _, _ -> error("Unexpected settings change") },
            videoSession = session,
        ),
    ).single()

    @Test
    fun searchAndQueueRespectRealCandidatesDurationOrderAndDuplicates() = runBlocking {
        val base = VideoItem(bvid = "BV1000000001", title = "摄影", duration = 600, pubdate = now)
        val session = AssistantVideoSession(null, emptyList()) { request ->
            assertEquals(SearchOrder.STOW, request.order)
            selectAssistantVideos(
                listOf(
                    base, base,
                    base.copy(bvid = "BV1000000002", duration = 301),
                    base.copy(bvid = "BV1000000003", duration = 601),
                    base.copy(bvid = "BV1000000004", pubdate = now - 7 * 86400 - 1),
                    base.copy(bvid = "BV1000000005", duration = 299),
                    base.copy(bvid = "BV1000000006", duration = 0),
                ),
                request, now,
            )
        }
        val result = call(session, "search_video", """{"query":"摄影","order":"stow","days":7,"max_minutes":10}""")
        assertTrue(result.executed)
        assertEquals(3, session.card?.videos?.size)
        val unknown = call(session, "playlist_create", """{"bvids":"BV1000000001,BV1000000003"}""")
        assertFalse(unknown.executed)
        assertFalse(assertNotNull(session.card).playlist)
        val preview = call(session, "playlist_create",
            """{"bvids":"BV1000000002,BV1000000002,BV1000000001,BV1000000005","max_minutes":10}""")
        assertTrue(preview.executed)
        val card = assertNotNull(session.card)
        assertTrue(card.playlist)
        assertEquals(listOf(301, 299), card.videos.map { it.duration })
        assertFalse(card.personal)
    }

    @Test
    fun failedOrCancelledSearchDoesNotDiscardEarlierCandidates() = runBlocking {
        val previous = AssistantVideo("BV1000000001", "候选", "作者", 120)
        val session = AssistantVideoSession(null, listOf(previous)) { request ->
            if (request.query == "取消") throw CancellationException("Cancelled")
            error("Network unavailable")
        }
        assertFalse(call(session, "search_video", """{"query":"重试"}""").executed)
        assertFailsWith<CancellationException> {
            call(session, "search_video", """{"query":"取消"}""")
        }
        assertTrue(call(session, "playlist_create", """{"bvids":"BV1000000001"}""").executed)
        assertEquals(listOf(previous), session.card?.videos)
    }

    @Test
    fun pendingAuthorizationNeverSuppliesCandidatesAndLockDeniesAccess() = runBlocking {
        val session = AssistantVideoSession(null, emptyList()) { error("No search") }
        val args = """{"source":"watch_history","history_query":"苹果 芯片","window":"7d"}"""
        val request = assertNotNull(call(session, "personal_request_context", args).personalContextRequest)
        assertEquals("苹果 芯片", request.historyQuery)
        assertEquals(PersonalContextHistoryWindow.LAST_7_DAYS, request.historyWindow)
        val digest = """{"source":"dynamic_digest"}"""
        assertNull(call(session, "personal_request_context", digest, locked = true).personalContextRequest)
        assertEquals(PersonalContextSource.DYNAMIC_DIGEST,
            call(session, "personal_request_context", digest).personalContextRequest?.source)
        assertNull(session.card)
    }

    @Test
    fun historyFiltersBeforeSamplingAndKeepsOnlyReviewedEpisodes() = runBlocking {
        val match = HistoryData(
            title = "苹果芯片", author_name = "小明", view_at = now,
            history = HistoryPage(bvid = "BV1000000001", cid = 23L, business = "archive"),
        )
        val recent = buildWatchHistoryPersonalContext(
            List(35) { match.copy(title = "其他") } + match + match.copy(view_at = now - 8 * 86400),
            PersonalContextHistoryWindow.LAST_7_DAYS, PersonalContextGranularity.SCOPED_SAMPLE,
            "测试", "主账号", "test", 1L, now * 1000L, ZoneOffset.UTC, "苹果 小明",
        )
        assertEquals(1, recent.totalObservedCount)
        assertEquals(23L, recent.videoCandidates().single().cid)
        val excluded = recent.toggleSampleItem(recent.sampleItems.single().id)
        var searched = false
        val session = AssistantVideoSession(excluded, emptyList(), "找回视频") {
            searched = true
            emptyList()
        }
        assertFalse(call(session, "search_video", """{"query":"苹果芯片"}""").executed)
        assertFalse(searched)
        assertFalse(call(session, "playlist_create", """{"bvids":"BV1000000001"}""").executed)
        assertNull(session.card)
        assertFalse(renderPersonalContextForModel(excluded).contains("BV1000000001"))
    }

    @Test
    fun digestUsesLocalMidnightAndExcludesHiddenDuplicatesAndUnsharedTitles() {
        fun post(id: String, seconds: Long, video: Boolean) = DynamicItem(
            id_str = id,
            modules = DynamicModules(
                module_author = DynamicAuthorModule(name = "创作者", pub_ts = seconds),
                module_dynamic = DynamicContentModule(
                    desc = DynamicDesc(text = "图文摘要"),
                    major = if (!video) null else DynamicMajor(
                        archive = ArchiveMajor(bvid = "BV1000000001", title = "新投稿", duration_text = "12:34"),
                    ),
                ),
            ),
        )
        val video = post("1", now - 300L, true)
        val digest = buildAssistantDynamicDigest(
            listOf(video, video, post("2", now - 301L, true), post("3", now, false),
                post("4", now, true).copy(visible = false)),
            PersonalContextGranularity.SUMMARY_ONLY, "账号", 1L, now * 1000L, ZoneOffset.ofHours(8),
        )
        assertEquals(2, digest.totalObservedCount)
        assertTrue(digest.videoCandidates().isEmpty())
        assertFalse(renderPersonalContextForModel(digest).contains("图文摘要"))
        val reviewed = digest.withGranularity(PersonalContextGranularity.SCOPED_SAMPLE)
        assertTrue(renderPersonalContextForModel(reviewed).contains("图文摘要"))
        assertEquals(754, reviewed.videoCandidates().single().duration)
        assertTrue(assertNotNull(AssistantVideoSession(reviewed, emptyList()) { emptyList() }.card).personal)
    }

    @Test
    fun searchDurationMapsBoundsAndClockSkewKeepsFreshItems() {
        assertEquals(SearchDuration.UNDER_10MIN, resolveAssistantSearchDuration(0, 10))
        assertEquals(SearchDuration.TEN_TO_30MIN, resolveAssistantSearchDuration(12, 25))
        assertEquals(SearchDuration.THIRTY_TO_60MIN, resolveAssistantSearchDuration(30, 60))
        assertEquals(SearchDuration.OVER_60MIN, resolveAssistantSearchDuration(60, null))
        assertEquals(SearchDuration.ALL, resolveAssistantSearchDuration(5, 25))

        val fresh = VideoItem(bvid = "BV1000000099", title = "刚发布", duration = 180, pubdate = now + 60L)
        val query = AssistantVideoQuery("刚发布", days = 1, minMinutes = 0, maxMinutes = 10, order = SearchOrder.PUBDATE, limit = 5)
        assertEquals(listOf("BV1000000099"), selectAssistantVideos(listOf(fresh), query, now).map { it.bvid })

        val freshDynamic = DynamicItem(
            id_str = "d1",
            modules = DynamicModules(
                module_author = DynamicAuthorModule(name = "UP", pub_ts = now + 45L),
                module_dynamic = DynamicContentModule(desc = DynamicDesc(text = "新动态")),
            ),
        )
        val digest = buildAssistantDynamicDigest(
            listOf(freshDynamic), PersonalContextGranularity.SCOPED_SAMPLE, "账号", 1L, now * 1000L, ZoneOffset.ofHours(8),
        )
        assertEquals(1, digest.totalObservedCount)
    }

    @Test
    fun playlistAllowsTrailingCommaAndTokenizedSearchQueryUnderPrivateContext() = runBlocking {
        val candidate = AssistantVideo("BV1000000010", "摄影教程", "UP", 300)
        val attachment = buildWatchHistoryPersonalContext(
            listOf(
                HistoryData(
                    title = "隐私视频", author_name = "私密UP", view_at = now,
                    history = HistoryPage(bvid = "BV1000000011", cid = 1L, business = "archive"),
                ),
            ),
            PersonalContextHistoryWindow.LAST_7_DAYS, PersonalContextGranularity.SCOPED_SAMPLE,
            "账号", "主账号", "scope", 1L, now * 1000L, ZoneOffset.UTC,
        )
        val session = AssistantVideoSession(attachment, emptyList(), "帮我搜摄影教程") { listOf(candidate) }
        // Tokenized split of user's own query words is allowed; private attachment title is still blocked.
        assertTrue(call(session, "search_video", """{"query":"摄影 教程"}""").executed)
        assertFalse(call(session, "search_video", """{"query":"隐私视频"}""").executed)
        // Trailing comma or blank entry in bvids does not fail the playlist tool.
        assertTrue(call(session, "playlist_create", """{"bvids":"BV1000000010, "}""").executed)
        assertEquals(listOf("BV1000000010"), session.card?.videos?.map { it.bvid })
        assertFalse(call(session, "playlist_create", """{"bvids":" , "}""").executed)
    }

    @Test
    fun persistedTurnKeepsPublicVideoCardAndStripsPersonalVideoCard() {
        val publicCard = AssistantVideoCard(
            heading = "搜索「摄影」",
            videos = listOf(AssistantVideo("BV1000000020", "构图技巧", "UP", 420, "https://img/1.jpg", 99L, "2026-12-29")),
            personal = false,
            playlist = true,
        )
        val restoredPublic = AssistantTurn(id = 1L, question = "搜摄影", answer = "请查看视频卡片。", videoCard = publicCard)
            .toPersistedTurn()
            .toLiveTurn()
        assertEquals(publicCard, restoredPublic.videoCard)
        assertFalse(restoredPublic.personalVideoCardOmitted)

        val personalCard = publicCard.copy(heading = "今日动态中的视频", personal = true)
        val restoredPersonal = AssistantTurn(id = 2L, question = "动态日报", answer = "已汇总", videoCard = personalCard)
            .toPersistedTurn()
            .toLiveTurn()
        assertNull(restoredPersonal.videoCard)
        assertTrue(restoredPersonal.personalVideoCardOmitted)
    }
}
