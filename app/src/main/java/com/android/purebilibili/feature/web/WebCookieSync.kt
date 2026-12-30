package com.android.purebilibili.feature.web

import android.content.Context
import android.webkit.CookieManager
import android.webkit.WebView
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

private val cookieSyncLock = Mutex()

internal fun resolveWebCookieManager(browser: WebView?): CookieManager =
    if (browser != null && WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)) {
        WebViewCompat.getProfile(browser).cookieManager
    } else {
        CookieManager.getInstance()
    }

/** Resolve the current main account at page creation, including after an Activity is restored. */
internal suspend fun syncBilibiliLoginCookies(context: Context, browser: WebView? = null) {
    cookieSyncLock.withLock {
        val cookiesBundle = withContext(Dispatchers.IO) {
            requireNotNull(context.contentResolver.call(
                WebHostBridgeProvider.uri(context),
                WebHostBridgeProvider.READ_COOKIES,
                null,
                null,
            ))
        }
        val cookieMap = buildMap<String, String?> {
            for (name in cookiesBundle.keySet()) {
                put(name, cookiesBundle.getString(name))
            }
        }
        val entries = buildBilibiliWebCookieEntries(
            cookies = cookieMap,
            loginCookieNames = WEB_LOGIN_COOKIE_NAMES,
        )
        val manager = withContext(Dispatchers.Main) {
            val resolvedManager = resolveWebCookieManager(browser)
            resolvedManager.setAcceptCookie(true)
            writeCookieEntriesAndAwait(resolvedManager, entries)
            resolvedManager
        }
        withContext(Dispatchers.IO) {
            manager.flush()
        }
    }
}

internal suspend fun writeCookiesAndAwait(manager: CookieManager, headers: List<String>): Boolean =
    writeCookieEntriesAndAwait(
        manager = manager,
        entries = headers.map { header ->
            BilibiliWebCookieEntry(targetUrl = BILIBILI_WEB_COOKIE_TARGET, header = header)
        },
    )

internal suspend fun writeCookieEntriesAndAwait(
    manager: CookieManager,
    entries: List<BilibiliWebCookieEntry>,
): Boolean {
    if (entries.isEmpty()) return false
    return withTimeoutOrNull(2_000L) {
        coroutineScope {
            entries.map { entry ->
                async {
                    suspendCancellableCoroutine<Boolean> { continuation ->
                        manager.setCookie(entry.targetUrl, entry.header) { accepted ->
                            if (continuation.isActive) continuation.resume(accepted)
                        }
                    }
                }
            }.awaitAll().all { it }
        }
    } ?: false
}

private val WEB_LOGIN_COOKIE_NAMES = setOf(
    "SESSDATA", "bili_jct", "DedeUserID", "DedeUserID__ckMd5", "sid",
    "ac_time_value", "buvid3", "buvid4",
)
