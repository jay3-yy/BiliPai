package com.android.purebilibili.feature.web

import com.android.purebilibili.core.util.isBilibiliWebHost
import java.net.URI

internal const val BILIBILI_WEB_COOKIE_TARGET = "https://www.bilibili.com"
internal val BILIBILI_WEB_COOKIE_DOMAINS = listOf("bilibili.com", "biligame.com")

internal fun buildBilibiliWebCookie(
    name: String,
    value: String,
    domain: String = BILIBILI_WEB_COOKIE_DOMAINS.first(),
): String? {
    if (name.isBlank() || value.isBlank()) return null
    if (name.any { it <= ' ' || it == ';' || it == ',' || it == '=' }) return null
    if (value.any { it < ' ' || it == ';' }) return null
    if (domain.isBlank() || domain.any { it <= ' ' || it == ';' || it == ',' || it == '=' }) return null
    return "$name=$value; Domain=.$domain; Path=/; Secure; SameSite=Lax"
}

internal fun buildExpiredBilibiliWebCookie(
    name: String,
    domain: String = BILIBILI_WEB_COOKIE_DOMAINS.first(),
): String? {
    if (name.isBlank()) return null
    if (name.any { it <= ' ' || it == ';' || it == ',' || it == '=' }) return null
    if (domain.isBlank() || domain.any { it <= ' ' || it == ';' || it == ',' || it == '=' }) return null
    return "$name=; Domain=.$domain; Path=/; Secure; SameSite=Lax; Max-Age=0"
}

internal fun shouldEnableThirdPartyCookiesForBilibiliPage(url: String): Boolean {
    val uri = runCatching { URI(url.trim()) }.getOrNull() ?: return false
    val scheme = uri.scheme?.lowercase() ?: return false
    if (scheme != "http" && scheme != "https") return false
    return isBilibiliWebHost(uri.host)
}
