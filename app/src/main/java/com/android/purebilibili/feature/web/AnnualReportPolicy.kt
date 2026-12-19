package com.android.purebilibili.feature.web

import com.android.purebilibili.core.util.isBilibiliHost
import java.net.URI

internal const val ANNUAL_REPORT_INVITE = "annual_report_2026"

internal fun annualReportAvailable(today: java.time.LocalDate = java.time.LocalDate.now()): Boolean =
    today in java.time.LocalDate.of(2026, 12, 18)..java.time.LocalDate.of(2027, 1, 31)

internal const val ANNUAL_REPORT_URL =
    "https://www.bilibili.com/blackboard/era/tm2026.html?navhide=1&disable_resize_refresh=1"

internal fun isAnnualReportUrl(url: String): Boolean {
    val uri = runCatching { URI(url) }.getOrNull() ?: return false
    return uri.scheme.equals("https", true) && uri.host.equals("www.bilibili.com", true) &&
        uri.rawUserInfo == null && (uri.port == -1 || uri.port == 443) &&
        uri.rawPath == "/blackboard/era/tm2026.html"
}

internal fun isAnnualReportChildUrl(url: String): Boolean {
    val uri = runCatching { URI(url) }.getOrNull() ?: return false
    return uri.scheme.equals("https", true) && isBilibiliHost(uri.host) &&
        uri.rawUserInfo == null && (uri.port == -1 || uri.port == 443)
}

internal fun reportSessionMatches(
    expectedMid: Long, expectedGeneration: Long, currentMid: Long?, currentGeneration: Long,
): Boolean = expectedMid > 0 && expectedMid == currentMid && expectedGeneration == currentGeneration

// 使用活动的嵌入式布局。外层无脚本、无账号数据，报告授权及播放由官方页面处理。
internal fun annualReportDocument(): String = """
    <!doctype html><html><head>
    <meta name="viewport" content="width=device-width,initial-scale=1">
    <meta http-equiv="Content-Security-Policy" content="default-src 'none'; style-src 'unsafe-inline'; frame-src https://www.bilibili.com">
    <style>
    html,body{margin:0;height:100%;overflow:hidden;background:#121212}
    iframe{display:block;margin:auto;width:min(100%,max(56.25vh,320px));height:100%;border:0}
    </style></head><body>
    <iframe title="Bilibili 2026" allow="autoplay; fullscreen" sandbox="allow-scripts allow-same-origin allow-forms allow-popups"
        src="${ANNUAL_REPORT_URL.replace("&", "&amp;")}"></iframe>
    </body></html>
""".trimIndent()
