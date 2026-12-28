package com.android.purebilibili.feature.web

import com.android.purebilibili.core.plugin.feed.PublicLinkPreview
import com.android.purebilibili.core.plugin.feed.PublicLinkPreviewKind
import com.android.purebilibili.core.plugin.feed.publicLinkPreviewCache
import com.android.purebilibili.core.store.SettingsManager
import okhttp3.HttpUrl.Companion.toHttpUrl
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LinkPreviewPresentationPolicyTest {
    @Test
    fun `local jump hint extracts part and timestamp without touching network`() {
        assertEquals(
            "P2 · 02:05",
            extractLocalLinkJumpHint("https://www.bilibili.com/video/BV1xx411c7mD?p=2&t=125&share_session_id=secret"),
        )
        assertEquals(
            "01:05",
            extractLocalLinkJumpHint("https://www.bilibili.com/video/BV1xx411c7mD?start_progress=65000"),
        )
        assertEquals(
            "P3",
            extractLocalLinkJumpHint("https://www.bilibili.com/video/BV1xx411c7mD?p=3"),
        )
        assertNull(extractLocalLinkJumpHint("https://www.bilibili.com/video/BV1xx411c7mD?p=1&t=0"))
        assertNull(extractLocalLinkJumpHint("https://example.com/article?t=120"))
    }

    @Test
    fun `overflow count reveals up to expanded cap and reports hidden links`() {
        assertEquals(2, resolveVisibleLinkPreviewCount(totalCount = 5, expanded = false))
        assertEquals(3, resolveHiddenLinkPreviewCount(totalCount = 5, expanded = false))
        assertEquals(5, resolveVisibleLinkPreviewCount(totalCount = 5, expanded = true))
        assertEquals(0, resolveHiddenLinkPreviewCount(totalCount = 5, expanded = true))

        assertEquals(2, resolveVisibleLinkPreviewCount(totalCount = 10, expanded = false))
        assertEquals(4, resolveHiddenLinkPreviewCount(totalCount = 10, expanded = false))
        assertEquals(6, resolveVisibleLinkPreviewCount(totalCount = 10, expanded = true))
    }

    @Test
    fun `compact layout activates for compact density avatars and text only cards`() {
        val wideVideo = PublicLinkPreview(
            title = "Video",
            description = "Desc",
            imageUrl = "https://i0.hdslb.com/v.jpg".toHttpUrl(),
            kind = PublicLinkPreviewKind.VIDEO,
        )
        assertFalse(shouldUseCompactPreviewLayout(LinkPreviewDensity.STANDARD, wideVideo))
        assertTrue(shouldUseCompactPreviewLayout(LinkPreviewDensity.COMPACT, wideVideo))

        val avatarSpace = wideVideo.copy(kind = PublicLinkPreviewKind.SPACE, isAvatarImage = true)
        assertTrue(shouldUseCompactPreviewLayout(LinkPreviewDensity.STANDARD, avatarSpace))

        val textOnly = wideVideo.copy(imageUrl = null)
        assertTrue(shouldUseCompactPreviewLayout(LinkPreviewDensity.STANDARD, textOnly))
    }

    @Test
    fun `peekCachedPreviewTitle resolves cached external article title`() = kotlinx.coroutines.runBlocking {
        val rawUrl = "https://example.com/posts/cached-preview-title?utm_source=test"
        val key = "https://example.com/posts/cached-preview-title".toHttpUrl()
        publicLinkPreviewCache.invalidate(key)
        assertNull(peekCachedPreviewTitle(rawUrl))

        publicLinkPreviewCache.getOrLoad(key) {
            PublicLinkPreview("Cached Reader Title", "Summary", null)
        }
        assertEquals("Cached Reader Title", peekCachedPreviewTitle(rawUrl))
        publicLinkPreviewCache.invalidate(key)
    }

    @Test
    fun `scope and load mode policies enforce bilibili-only wifi and manual constraints`() {
        assertTrue(isPreviewTargetAllowedByScope(SettingsManager.LinkPreviewScope.ALL_PUBLIC, isBilibiliTarget = false))
        assertTrue(isPreviewTargetAllowedByScope(SettingsManager.LinkPreviewScope.BILIBILI_ONLY, isBilibiliTarget = true))
        assertFalse(isPreviewTargetAllowedByScope(SettingsManager.LinkPreviewScope.BILIBILI_ONLY, isBilibiliTarget = false))

        assertTrue(shouldAutoLoadLinkPreview(SettingsManager.LinkPreviewLoadMode.AUTO, isOnWifi = false, forceManualLoad = false))
        assertTrue(shouldAutoLoadLinkPreview(SettingsManager.LinkPreviewLoadMode.WIFI_ONLY, isOnWifi = true, forceManualLoad = false))
        assertFalse(shouldAutoLoadLinkPreview(SettingsManager.LinkPreviewLoadMode.WIFI_ONLY, isOnWifi = false, forceManualLoad = false))
        assertFalse(shouldAutoLoadLinkPreview(SettingsManager.LinkPreviewLoadMode.MANUAL, isOnWifi = true, forceManualLoad = false))
        assertFalse(shouldAutoLoadLinkPreview(SettingsManager.LinkPreviewLoadMode.AUTO, isOnWifi = true, forceManualLoad = true))
    }

    @Test
    fun `plain text url extractor strips trailing punctuation without dropping query parameters`() {
        val matches = extractPlainTextWebUrls(
            "欢迎看主页：https://example.com/posts/1?ref=bio，还有视频 https://b23.tv/abc123！",
        )
        assertEquals(2, matches.size)
        assertEquals("https://example.com/posts/1?ref=bio", matches[0].second)
        assertEquals("https://b23.tv/abc123", matches[1].second)
        assertTrue(extractPlainTextWebUrls("没有链接的纯文本签名").isEmpty())
    }
}
