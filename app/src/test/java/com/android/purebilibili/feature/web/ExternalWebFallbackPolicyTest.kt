package com.android.purebilibili.feature.web

import com.android.purebilibili.core.plugin.feed.ArticleContentUnavailable
import com.android.purebilibili.core.plugin.feed.ArticleHttpFailure
import com.android.purebilibili.core.plugin.feed.InteractiveWebPageUnavailable
import java.io.InterruptedIOException
import java.net.UnknownHostException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ExternalWebFallbackPolicyTest {
    @Test
    fun `public external web validator rejects bilibili hosts userinfo and non-http schemes`() {
        assertTrue(isAllowedPublicExternalWebUrl("https://sv.socpk.com/s/ai-os-experience-2026"))
        assertTrue(isAllowedPublicExternalWebUrl("http://example.com/form?id=1"))

        listOf(
            "https://www.bilibili.com/video/BV1xx411c7mD",
            "https://live.bilibili.com/6",
            "https://user:pass@example.com/private",
            "file:///etc/hosts",
            "javascript:alert(1)",
            "content://com.android.provider/item",
            "mailto:test@example.com",
            "",
        ).forEach { assertFalse(isAllowedPublicExternalWebUrl(it), it) }
    }

    @Test
    fun `fallback target prefers custom tab when available and degrades to anonymous webview`() {
        assertEquals(
            ExternalWebLaunchTarget.CUSTOM_TAB,
            resolveExternalWebLaunchTarget("https://sv.socpk.com/s/ai-os-experience-2026", "com.android.chrome"),
        )
        assertEquals(
            ExternalWebLaunchTarget.ANONYMOUS_WEBVIEW,
            resolveExternalWebLaunchTarget("https://sv.socpk.com/s/ai-os-experience-2026", null),
        )
        assertEquals(
            ExternalWebLaunchTarget.REJECTED,
            resolveExternalWebLaunchTarget("https://www.bilibili.com/video/BV1xx411c7mD", "com.android.chrome"),
        )
    }

    @Test
    fun `native app handlers exclude browsers and self so youtube links reach youtube clients`() {
        val browsers = setOf("com.android.chrome", "mark.via.gp")
        assertEquals(
            listOf("com.google.android.youtube", "app.morphe.android.youtube"),
            resolveNativeAppHandlerPackages(
                urlHandlerPackages = listOf(
                    "com.google.android.youtube",
                    "app.morphe.android.youtube",
                    "com.android.chrome",
                    "mark.via.gp",
                    "app.morphe.android.youtube",
                ),
                browserPackages = browsers,
                selfPackage = "com.android.purebilibili",
            ),
        )
        assertEquals(
            emptyList<String>(),
            resolveNativeAppHandlerPackages(
                urlHandlerPackages = listOf("com.android.chrome", "mark.via.gp", "com.android.purebilibili"),
                browserPackages = browsers,
                selfPackage = "com.android.purebilibili",
            ),
        )
    }

    @Test
    fun `native app launch is only attempted when preferred and url is public external web`() {
        assertTrue(shouldAttemptNativeAppLaunch("https://www.youtube.com/watch?v=dQw4w9WgXcQ", preferNativeApp = true))
        assertFalse(shouldAttemptNativeAppLaunch("https://www.youtube.com/watch?v=dQw4w9WgXcQ", preferNativeApp = false))
        assertFalse(shouldAttemptNativeAppLaunch("https://www.bilibili.com/video/BV1xx411c7mD", preferNativeApp = true))
    }

    @Test
    fun `auto fallback triggers on spa extraction and waf errors but not on offline timeouts`() {
        assertTrue(shouldAutoFallbackInstantArticleError(InteractiveWebPageUnavailable("https://sv.socpk.com/s/1", "调查")))
        assertTrue(shouldAutoFallbackInstantArticleError(ArticleContentUnavailable("暂时无法提取原文正文")))
        assertTrue(shouldAutoFallbackInstantArticleError(ArticleHttpFailure(403)))
        assertTrue(shouldAutoFallbackInstantArticleError(ArticleHttpFailure(451)))

        assertFalse(shouldAutoFallbackInstantArticleError(ArticleHttpFailure(500)))
        assertFalse(shouldAutoFallbackInstantArticleError(InterruptedIOException("timeout")))
        assertFalse(shouldAutoFallbackInstantArticleError(UnknownHostException("offline")))
    }
}
