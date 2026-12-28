package com.android.purebilibili.core.plugin.feed

import com.android.purebilibili.feature.web.shouldAttemptInstantArticle
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import okhttp3.HttpUrl.Companion.toHttpUrl

class BilibiliLinkPreviewTest {
    @Test
    fun `bilibili metadata requests send only the public content ID`() {
        val links = mapOf(
            "https://www.bilibili.com/video/BV1xx411c7mD?p=2&SESSDATA=session" to
                "https://api.bilibili.com/x/web-interface/view?bvid=BV1xx411c7mD",
            "https://live.bilibili.com/6?from=feed" to
                "https://api.live.bilibili.com/room/v1/Room/get_info?room_id=6",
            "https://www.bilibili.com/bangumi/play/ss41410?access_key=token" to
                "https://api.bilibili.com/pgc/view/web/season?season_id=41410",
            "https://space.bilibili.com/123456?spm_id_from=333.999" to
                "https://api.bilibili.com/x/web-interface/card?mid=123456&photo=false",
            "https://www.bilibili.com/read/cv98765?from=search" to
                "https://api.bilibili.com/x/article/viewinfo?id=98765",
            "https://www.bilibili.com/read/readlist/rl5566?share_source=copy" to
                "https://api.bilibili.com/x/article/list/web/articles?id=5566",
            "https://www.bilibili.com/medialist/detail/ml443322?type=1" to
                "https://api.bilibili.com/x/v3/fav/folder/info?media_id=443322",
        )
        links.forEach { (link, endpoint) ->
            val page = assertNotNull(publicLinkPreviewUrl(link))
            assertEquals(endpoint.toHttpUrl(), BilibiliPreviewLookup.forPage(page)?.url)
        }

        val unrelated = "https://www.bilibili.com.evil.example/video/BV1xx411c7mD".toHttpUrl()
        assertNull(BilibiliPreviewLookup.forPage(unrelated))
    }

    @Test
    fun `toy game uses anonymous HTML metadata and keeps its web destination`() {
        val url = "https://www.bilibili.com/toy/pvz_hybrid_v319/index.html"
        val page = url.toHttpUrl()
        assertNull(BilibiliPreviewLookup.forPage(page))
        assertTrue(isPublicBilibiliToyPage(page))
        assertFalse(shouldAttemptInstantArticle(url))
        assertEquals(
            "植物大战僵尸 · 杂交版",
            parsePublicLinkPreview("<title>植物大战僵尸 · 杂交版</title>", page)?.title,
        )
    }

    @Test
    fun `bilibili short links resolve to a public content ID without forwarding share data`() {
        val short = assertNotNull(publicLinkPreviewUrl("https://b23.tv/1RLfKkP?share_session_id=sender"))
        assertTrue(isPublicBilibiliShortLink(short))
        assertEquals("https://b23.tv/1RLfKkP".toHttpUrl(), short)

        val page = assertNotNull(resolveBilibiliShortPreviewPage(
            short,
            "https://www.bilibili.com/video/BV1v1pa63Er1?buvid=device&mid=sender",
        ))
        assertEquals("https://www.bilibili.com/video/BV1v1pa63Er1".toHttpUrl(), page)
        assertEquals(
            "https://api.bilibili.com/x/web-interface/view?bvid=BV1v1pa63Er1".toHttpUrl(),
            BilibiliPreviewLookup.forPage(page)?.url,
        )
    }

    @Test
    fun `short link previews stop at off-site redirects and additional short links`() {
        val short = "https://b23.tv/1RLfKkP".toHttpUrl()
        listOf(
            "https://www.bilibili.com.example.org/video/BV1v1pa63Er1",
            "https://b23.tv/second",
            "http://www.bilibili.com/video/BV1v1pa63Er1",
            "https://user:password@www.bilibili.com/video/BV1v1pa63Er1",
        ).forEach { assertNull(resolveBilibiliShortPreviewPage(short, it), it) }
    }

    @Test
    fun `bangumi preview uses public title and upgrades the cover URL to HTTPS`() {
        val json = """
            {"code":0,"result":{"title":"间谍过家家","evaluate":"番剧简介",
              "cover":"http://i0.hdslb.com/bfs/bangumi/image/cover.png?viewer=42"}}
        """.trimIndent()
        assertEquals(
            PublicLinkPreview(
                "间谍过家家", "番剧简介", "https://i0.hdslb.com/bfs/bangumi/image/cover.png".toHttpUrl(),
            ),
            parseBilibiliLinkPreview(json),
        )
        assertNull(parseBilibiliLinkPreview("""{"code":-352,"message":"请求被拒绝"}"""))
    }

    @Test
    fun `structured bilibili previews extract kind metadata aid and avatar flags`() {
        val videoPage = "https://www.bilibili.com/video/BV1xx411c7mD".toHttpUrl()
        val videoJson = """
            {"code":0,"data":{"aid":170001,"title":"测试视频","desc":"视频简介","pic":"https://i0.hdslb.com/v.jpg",
              "duration":125,"owner":{"name":"测试UP"},"stat":{"view":23456}}}
        """.trimIndent()
        val videoPreview = assertNotNull(
            parseBilibiliLinkPreview(videoJson, PublicLinkPreviewKind.VIDEO, videoPage),
        )
        assertEquals(PublicLinkPreviewKind.VIDEO, videoPreview.kind)
        assertEquals(170001L, videoPreview.videoAid)
        assertEquals("www.bilibili.com", videoPreview.resolvedHost)
        assertEquals(videoPage, videoPreview.canonicalUrl)
        assertTrue(videoPreview.metaLine.orEmpty().contains("测试UP"))
        assertTrue(videoPreview.metaLine.orEmpty().contains("02:05"))

        val livePage = "https://live.bilibili.com/6".toHttpUrl()
        val liveJson = """
            {"code":0,"data":{"title":"直播间标题","description":"<p>简介</p>","live_status":1,
              "area_name":"单机游戏","online":12500,"user_cover":"https://i0.hdslb.com/live.jpg"}}
        """.trimIndent()
        val livePreview = assertNotNull(
            parseBilibiliLinkPreview(liveJson, PublicLinkPreviewKind.LIVE, livePage),
        )
        assertEquals(PublicLinkPreviewKind.LIVE, livePreview.kind)
        assertTrue(livePreview.isLiveActive)
        assertTrue(livePreview.metaLine.orEmpty().contains("单机游戏"))

        val spacePage = "https://space.bilibili.com/123456".toHttpUrl()
        val spaceJson = """
            {"code":0,"data":{"card":{"name":"蓝雪女仆","sign":"欢迎来到空间","face":"http://i0.hdslb.com/face.jpg"},
              "follower":52000,"archive_count":18}}
        """.trimIndent()
        val spacePreview = assertNotNull(
            parseBilibiliLinkPreview(spaceJson, PublicLinkPreviewKind.SPACE, spacePage),
        )
        assertEquals(PublicLinkPreviewKind.SPACE, spacePreview.kind)
        assertTrue(spacePreview.isAvatarImage)
        assertEquals("https://i0.hdslb.com/face.jpg".toHttpUrl(), spacePreview.imageUrl)
        assertTrue(spacePreview.metaLine.orEmpty().contains("5.2万"))

        val articlePage = "https://www.bilibili.com/read/cv98765".toHttpUrl()
        val articleJson = """
            {"code":0,"data":{"title":"专栏标题","summary":"专栏摘要","author_name":"作者A",
              "banner_url":"","image_urls":["https://i0.hdslb.com/a1.png"],"stats":{"view":12000}}}
        """.trimIndent()
        val articlePreview = assertNotNull(
            parseBilibiliLinkPreview(articleJson, PublicLinkPreviewKind.ARTICLE, articlePage),
        )
        assertEquals(PublicLinkPreviewKind.ARTICLE, articlePreview.kind)
        assertEquals("https://i0.hdslb.com/a1.png".toHttpUrl(), articlePreview.imageUrl)
        assertTrue(articlePreview.metaLine.orEmpty().contains("作者A"))

        val favPage = "https://www.bilibili.com/medialist/detail/ml443322".toHttpUrl()
        val favJson = """
            {"code":0,"data":{"title":"精选合集","intro":"收藏简介","cover":"https://i0.hdslb.com/fav.jpg",
              "media_count":28,"upper":{"name":"收藏家"}}}
        """.trimIndent()
        val favPreview = assertNotNull(
            parseBilibiliLinkPreview(favJson, PublicLinkPreviewKind.FAVORITE_FOLDER, favPage),
        )
        assertEquals(PublicLinkPreviewKind.FAVORITE_FOLDER, favPreview.kind)
        assertTrue(favPreview.metaLine.orEmpty().contains("收藏家"))
        assertTrue(favPreview.metaLine.orEmpty().contains("28"))
    }
}
