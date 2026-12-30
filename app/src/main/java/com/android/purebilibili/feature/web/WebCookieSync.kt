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

/** Resolve the current main account at page creation, including after an Activity is restored. */
internal suspend fun syncBilibiliLoginCookies(context: Context, browser: WebView? = null) {
    cookieSyncLock.withLock {
        val cookies = withContext(Dispatchers.IO) {
            requireNotNull(context.contentResolver.call(
                WebHostBridgeProvider.uri(context),
                WebHostBridgeProvider.READ_COOKIES,
                null,
                null,
            ))
        }
        withContext(Dispatchers.Main) {
            val manager = if (browser != null &&
                WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)
            ) {
                WebViewCompat.getProfile(browser).cookieManager
            } else {
                CookieManager.getInstance()
            }
            manager.setAcceptCookie(true)
            val headers = buildList {
                for (domain in BILIBILI_WEB_COOKIE_DOMAINS) {
                    for (name in cookies.keySet()) {
                        val value = cookies.getString(name) ?: continue
                        buildBilibiliWebCookie(name, value, domain)?.let { add(it) }
                    }
                    for (name in WEB_LOGIN_COOKIE_NAMES) {
                        if (cookies.getString(name).isNullOrBlank()) {
                            buildExpiredBilibiliWebCookie(name, domain)?.let { add(it) }
                        }
                    }
                }
            }
            for (header in headers) {
                manager.setCookie(BILIBILI_WEB_COOKIE_TARGET, header)
            }
            manager.flush()
        }
    }
}

internal suspend fun writeCookiesAndAwait(manager: CookieManager, headers: List<String>): Boolean {
    if (headers.isEmpty()) return false
    return withTimeoutOrNull(2_000L) {
        coroutineScope {
            headers.map { header ->
                async {
                    suspendCancellableCoroutine<Boolean> { continuation ->
                        manager.setCookie(BILIBILI_WEB_COOKIE_TARGET, header) { accepted ->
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
