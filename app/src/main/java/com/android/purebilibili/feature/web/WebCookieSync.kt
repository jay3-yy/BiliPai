package com.android.purebilibili.feature.web

import android.content.Context
import android.webkit.CookieManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

private val cookieSyncLock = Mutex()

/** Resolve the current main account at page creation, including after an Activity is restored. */
internal suspend fun syncBilibiliLoginCookies(context: Context) = withContext(Dispatchers.IO) {
    cookieSyncLock.withLock {
        val cookies = requireNotNull(context.contentResolver.call(
            WebHostBridgeProvider.uri(context),
            WebHostBridgeProvider.READ_COOKIES,
            null,
            null,
        ))
        val manager = CookieManager.getInstance()
        manager.setAcceptCookie(true)
        val target = "https://www.bilibili.com"
        for (name in cookies.keySet()) {
            val value = cookies.getString(name) ?: continue
            manager.setCookie(target, "$name=$value; Domain=.bilibili.com; Path=/")
        }
        for (name in WEB_LOGIN_COOKIE_NAMES) {
            if (!cookies.containsKey(name)) {
                manager.setCookie(target, "$name=; Domain=.bilibili.com; Path=/; Max-Age=0")
            }
        }
        manager.flush()
    }
}

private val WEB_LOGIN_COOKIE_NAMES = setOf(
    "SESSDATA", "bili_jct", "DedeUserID", "DedeUserID__ckMd5", "sid",
    "ac_time_value", "buvid3", "buvid4",
)
