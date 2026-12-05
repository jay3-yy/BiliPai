package com.android.purebilibili.data.model.response

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.net.URI
import java.net.URLEncoder

private const val TF_PROXY_HOST = "proxy-tf-all-ws.bilivideo.com"
private val mcdnResourcePattern = Regex(
    """^https?://(?:(?:\d{1,3}\.){3}\d{1,3}|[^/:]+\.mcdn\.bilivideo\.(?:com|cn|net))(?::\d{1,5})?/v\d/resource(?:/|\?|$)""",
    RegexOption.IGNORE_CASE,
)

fun isBiliMcdnTfResource(url: String): Boolean = mcdnResourcePattern.containsMatchIn(url)

fun biliMcdnTfProxyUrl(url: String): String? {
    if (!isBiliMcdnTfResource(url)) return null
    val encoded = URLEncoder.encode(url, "UTF-8").replace("+", "%20")
    return "https://$TF_PROXY_HOST?url=$encoded"
}

fun biliMediaResourcePath(url: String): String? {
    val uri = runCatching { URI(url) }.getOrNull() ?: return null
    val isProxy = uri.host.equals(TF_PROXY_HOST, ignoreCase = true) && (uri.rawPath.isNullOrEmpty() || uri.rawPath == "/")
    if (!isProxy) return uri.rawPath
    val source = url.toHttpUrlOrNull()?.queryParameter("url") ?: return uri.rawPath
    return runCatching { URI(source).rawPath }.getOrNull()
}
