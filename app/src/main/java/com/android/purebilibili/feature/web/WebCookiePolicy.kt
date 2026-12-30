package com.android.purebilibili.feature.web

import com.android.purebilibili.core.util.isBilibiliWebHost
import java.net.URI

internal const val BILIBILI_WEB_COOKIE_TARGET = "https://www.bilibili.com"
internal val BILIBILI_WEB_COOKIE_DOMAINS = listOf("bilibili.com", "biligame.com")

internal data class BilibiliWebCookieEntry(
    val targetUrl: String,
    val header: String,
)

internal fun resolveBilibiliWebCookieTarget(domain: String): String? {
    if (domain.isBlank() || domain.any { it <= ' ' || it == ';' || it == ',' || it == '=' || it == '/' }) {
        return null
    }
    return "https://www.$domain"
}

internal fun buildBilibiliWebCookie(
    name: String,
    value: String,
    domain: String = BILIBILI_WEB_COOKIE_DOMAINS.first(),
): String? {
    if (name.isBlank() || value.isBlank()) return null
    if (name.any { it <= ' ' || it == ';' || it == ',' || it == '=' }) return null
    if (value.any { it < ' ' || it == ';' }) return null
    if (resolveBilibiliWebCookieTarget(domain) == null) return null
    return "$name=$value; Domain=.$domain; Path=/; Secure; SameSite=None"
}

internal fun buildExpiredBilibiliWebCookie(
    name: String,
    domain: String = BILIBILI_WEB_COOKIE_DOMAINS.first(),
): String? {
    if (name.isBlank()) return null
    if (name.any { it <= ' ' || it == ';' || it == ',' || it == '=' }) return null
    if (resolveBilibiliWebCookieTarget(domain) == null) return null
    return "$name=; Domain=.$domain; Path=/; Secure; SameSite=None; Max-Age=0"
}

internal fun buildBilibiliWebCookieEntries(
    cookies: Map<String, String?>,
    loginCookieNames: Set<String>,
    domains: List<String> = BILIBILI_WEB_COOKIE_DOMAINS,
): List<BilibiliWebCookieEntry> = buildList {
    for (domain in domains) {
        val targetUrl = resolveBilibiliWebCookieTarget(domain) ?: continue
        for ((name, value) in cookies) {
            if (value == null) continue
            buildBilibiliWebCookie(name, value, domain)?.let { header ->
                add(BilibiliWebCookieEntry(targetUrl = targetUrl, header = header))
            }
        }
        for (name in loginCookieNames) {
            if (cookies[name].isNullOrBlank()) {
                buildExpiredBilibiliWebCookie(name, domain)?.let { header ->
                    add(BilibiliWebCookieEntry(targetUrl = targetUrl, header = header))
                }
            }
        }
    }
}

internal fun shouldEnableThirdPartyCookiesForBilibiliPage(url: String): Boolean {
    val uri = runCatching { URI(url.trim()) }.getOrNull() ?: return false
    val scheme = uri.scheme?.lowercase() ?: return false
    if (scheme != "http" && scheme != "https") return false
    return isBilibiliWebHost(uri.host)
}
