package com.android.purebilibili.feature.video.assist

import android.view.WindowManager
import com.android.purebilibili.feature.video.handoff.PlaybackHandoffPayload
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PlaybackAssistContentTest {

    @Test
    fun videoSnapshot_buildsPublicUrlAndEscapedVideoObjectJsonLd() {
        val snapshot = buildPlaybackAssistSnapshot(
            payload = PlaybackHandoffPayload.V1.Video(
                bvid = "BV1xx411c7mD",
                cid = 12345L,
                resumePositionMs = 10_000L,
            ),
            title = "测试 \"标题\" \\ 换行\n第二行",
            ownerName = "蓝雪UP",
            coverUrl = "//i0.hdslb.com/bfs/archive/cover.jpg",
            description = "简介   多空格\n内容",
            durationMs = 125_000L,
            privacyBlocked = false,
        )!!

        assertEquals("https://www.bilibili.com/video/BV1xx411c7mD", snapshot.webUrl)
        assertTrue(snapshot.structuredJsonLd.contains("\"@context\":\"https://schema.org\""))
        assertTrue(snapshot.structuredJsonLd.contains("\"@type\":\"VideoObject\""))
        assertTrue(snapshot.structuredJsonLd.contains("\"name\":\"测试 \\\"标题\\\" \\\\ 换行 第二行\""))
        assertTrue(snapshot.structuredJsonLd.contains("\"thumbnailUrl\":\"https://i0.hdslb.com/bfs/archive/cover.jpg\""))
        assertTrue(snapshot.structuredJsonLd.contains("\"duration\":\"PT2M5S\""))
        assertTrue(snapshot.structuredJsonLd.contains("\"author\":{\"@type\":\"Person\",\"name\":\"蓝雪UP\"}"))
        assertTrue(snapshot.structuredJsonLd.contains("\"description\":\"简介 多空格 内容\""))
    }

    @Test
    fun bangumiSnapshot_usesEpisodeUrlWithoutLeakingVideoMetadata() {
        val snapshot = buildPlaybackAssistSnapshot(
            payload = PlaybackHandoffPayload.V1.Bangumi(
                seasonId = 100L,
                epId = 200L,
                resumePositionMs = 0L,
            ),
        )!!

        assertEquals("https://www.bilibili.com/bangumi/play/ep200", snapshot.webUrl)
        assertTrue(snapshot.structuredJsonLd.contains("\"@id\":\"https://www.bilibili.com/bangumi/play/ep200\""))
        assertFalse(snapshot.structuredJsonLd.contains("\"name\":"))
    }

    @Test
    fun privacyBlockedOrLocalVideoId_returnsNull() {
        assertNull(
            buildPlaybackAssistSnapshot(
                payload = PlaybackHandoffPayload.V1.Video("BV1xx411c7mD", 1L, 0L),
                privacyBlocked = true,
            ),
        )
        assertNull(
            buildPlaybackAssistSnapshot(
                payload = PlaybackHandoffPayload.V1.Video("local_audio_42", 1L, 0L),
                privacyBlocked = false,
            ),
        )
        assertNull(
            buildPlaybackAssistSnapshot(
                payload = PlaybackHandoffPayload.V1.Bangumi(0L, 0L, 0L),
                privacyBlocked = false,
            ),
        )
    }

    @Test
    fun urlDurationAndSecureFlagHelpers_behaveSafely() {
        assertEquals("https://i0.hdslb.com/a.jpg", normalizePublicHttpsUrl("http://i0.hdslb.com/a.jpg"))
        assertEquals("https://i0.hdslb.com/a.jpg", normalizePublicHttpsUrl("//i0.hdslb.com/a.jpg"))
        assertNull(normalizePublicHttpsUrl("file:///data/local/cover.jpg"))
        assertNull(normalizePublicHttpsUrl("content://media/123"))

        assertNull(formatIso8601Duration(0L))
        assertNull(formatIso8601Duration(-5_000L))
        assertEquals("PT45S", formatIso8601Duration(45_000L))
        assertEquals("PT2M5S", formatIso8601Duration(125_000L))
        assertEquals("PT1H", formatIso8601Duration(3_600_000L))
        assertEquals("PT1H1M1S", formatIso8601Duration(3_661_000L))

        assertTrue(isWindowFlagSecure(WindowManager.LayoutParams.FLAG_SECURE))
        assertFalse(isWindowFlagSecure(0))
    }

    @Test
    fun pageContexts_buildLiveArticleAndDynamicAndRejectExternalLive() {
        val live = buildPageAssistSnapshot(
            AssistPageContext.Live(
                roomId = 777L,
                siteId = "bilibili",
                title = "直播标题",
                hostName = "主播A",
                coverUrl = "//i0.hdslb.com/live.jpg",
            ),
        )!!
        assertEquals("https://live.bilibili.com/777", live.webUrl)
        assertTrue(live.structuredJsonLd.contains("\"isLiveBroadcast\":true"))
        assertTrue(live.structuredJsonLd.contains("\"name\":\"直播标题\""))
        assertTrue(live.structuredJsonLd.contains("\"author\":{\"@type\":\"Person\",\"name\":\"主播A\"}"))

        // 外部插件直播禁止伪造 B 站直播链接
        assertNull(
            buildPageAssistSnapshot(
                AssistPageContext.Live(roomId = 777L, siteId = "external_plugin", title = "外部"),
            ),
        )

        val article = buildPageAssistSnapshot(
            AssistPageContext.Article(
                articleId = 123456L,
                title = "专栏标题",
                authorName = "作者B",
                coverUrl = "http://i0.hdslb.com/art.jpg",
            ),
        )!!
        assertEquals("https://www.bilibili.com/read/cv123456", article.webUrl)
        assertTrue(article.structuredJsonLd.contains("\"@type\":\"Article\""))
        assertTrue(article.structuredJsonLd.contains("\"headline\":\"专栏标题\""))
        assertTrue(article.structuredJsonLd.contains("\"image\":\"https://i0.hdslb.com/art.jpg\""))

        val dynamic = buildPageAssistSnapshot(
            AssistPageContext.Dynamic(
                dynamicId = "987654321012345678",
                authorName = "UP主C",
                description = "动态正文\n第二行",
            ),
        )!!
        assertEquals("https://www.bilibili.com/opus/987654321012345678", dynamic.webUrl)
        assertTrue(dynamic.structuredJsonLd.contains("\"@type\":\"SocialMediaPosting\""))
        assertTrue(dynamic.structuredJsonLd.contains("\"articleBody\":\"动态正文 第二行\""))

        assertNull(buildPageAssistSnapshot(AssistPageContext.Dynamic(dynamicId = "invalid_id")))
        assertNull(buildPageAssistSnapshot(AssistPageContext.Article(articleId = 0L)))
    }

    @Test
    fun registry_preservesStackOrderOnUpdateAndBlocksExternalLiveFallback() {
        AssistContentContextRegistry.clearAllForTest()
        try {
            val ownerA = Any()
            val ownerB = Any()
            AssistContentContextRegistry.publishPage(ownerA, AssistPageContext.Article(1L, title = "A"))
            AssistContentContextRegistry.publishPage(ownerB, AssistPageContext.Article(2L, title = "B"))
            // 更新底层页面 A 不得抢占顶层 B
            AssistContentContextRegistry.publishPage(ownerA, AssistPageContext.Article(1L, title = "A-loaded"))
            assertEquals(
                2L,
                (AssistContentContextRegistry.currentPageContext() as AssistPageContext.Article).articleId,
            )
            // 退出 B 后恢复 A 的最新元数据
            AssistContentContextRegistry.clearPage(ownerB)
            val restored = AssistContentContextRegistry.currentPageContext() as AssistPageContext.Article
            assertEquals(1L, restored.articleId)
            assertEquals("A-loaded", restored.title)

            // 外部直播页在前台时，不得回落泄漏后台普通视频 payload
            val ownerExt = Any()
            AssistContentContextRegistry.publishPage(
                ownerExt,
                AssistPageContext.Live(roomId = 99L, siteId = "other"),
            )
            assertNull(
                resolvePlaybackAssistSnapshotFromMemory(
                    payload = PlaybackHandoffPayload.V1.Video("BV1xx411c7mD", 1L, 0L),
                    miniPlayerManager = null,
                    privacyModeEnabled = false,
                    windowFlags = 0,
                    includePageRegistry = true,
                ),
            )
            // 独立 VideoActivity 不读 MainActivity 页面栈
            val videoActivitySnap = resolvePlaybackAssistSnapshotFromMemory(
                payload = PlaybackHandoffPayload.V1.Video("BV1xx411c7mD", 1L, 0L),
                miniPlayerManager = null,
                privacyModeEnabled = false,
                windowFlags = 0,
                includePageRegistry = false,
            )!!
            assertEquals("https://www.bilibili.com/video/BV1xx411c7mD", videoActivitySnap.webUrl)

            // 番剧元数据按 (seasonId, epId) 严格匹配
            AssistContentContextRegistry.publishBangumiMeta(
                BangumiAssistMeta(seasonId = 10L, epId = 20L, title = "第1集", durationProvider = { 120_000L }),
            )
            assertEquals("第1集", AssistContentContextRegistry.bangumiMetaFor(10L, 20L)?.title)
            assertNull(AssistContentContextRegistry.bangumiMetaFor(10L, 21L))
            AssistContentContextRegistry.clearBangumiMeta(10L, 20L)
            assertNull(AssistContentContextRegistry.bangumiMetaFor(10L, 20L))
        } finally {
            AssistContentContextRegistry.clearAllForTest()
        }
    }
}
