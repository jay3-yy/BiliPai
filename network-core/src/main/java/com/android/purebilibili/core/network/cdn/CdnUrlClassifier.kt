package com.android.purebilibili.core.network.cdn

import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder

enum class InferredNetworkGeo {
    UNKNOWN,
    MAINLAND,
    OVERSEAS,
}

private const val TF_PROXY_HOST = "proxy-tf-all-ws.bilivideo.com"

private val mcdnResourcePattern = Regex(
    """^https?://(?:(?:\d{1,3}\.){3}\d{1,3}|[^/:]+\.mcdn\.bilivideo\.(?:com|cn|net))(?::\d{1,5})?/v\d/resource(?:/|\?|$)""",
    RegexOption.IGNORE_CASE,
)

private val ipv4HostRegex = Regex("^\\d{1,3}(?:\\.\\d{1,3}){3}$")

private val hostnameLabelRegex =
    Regex("^[a-z0-9](?:[a-z0-9-]*[a-z0-9])?(?:\\.[a-z0-9](?:[a-z0-9-]*[a-z0-9])?)+$")

private val pcdnHostSuffixes = listOf(
    "szbdyd.com",
    "mountaintoys.cn",
    "qrstuvwxyzab.com",
    "zhenidc.cn",
)

private val trustedBiliMediaHostSuffixes = listOf(
    "bilivideo.com",
    "bilivideo.cn",
    "bilivideo.net",
    "akamaized.net",
)

private val overseasHostHints = listOf(
    "mirroraliov.",
    "mirrorcosov.",
    "mirrorhwov.",
    "mirrorcf1ov.",
    "ov.bilivideo.",
    "cn-hk-",
    "ov-gotcha",
)

/**
 * Single source of truth for classifying, normalizing, and rewriting Bilibili media CDN URLs.
 */
object CdnUrlClassifier {
    fun hostOf(url: String): String =
        runCatching { URI(url).host.orEmpty().lowercase().trimEnd('.') }.getOrDefault("")

    fun isAkamaiHost(host: String): Boolean {
        val normalized = host.trim().lowercase().trimEnd('.')
        return normalized == "akamaized.net" || normalized.endsWith(".akamaized.net")
    }

    fun isAkamaiUrl(url: String): Boolean = isAkamaiHost(hostOf(url))

    fun isTrustedMediaHost(host: String): Boolean {
        val normalized = host.trim().lowercase().trimEnd('.')
        if (normalized.isEmpty() || normalized.length > 253) return false
        if (!hostnameLabelRegex.matches(normalized)) return false
        return trustedBiliMediaHostSuffixes.any { suffix ->
            normalized == suffix || normalized.endsWith(".$suffix")
        }
    }

    fun normalizeTrustedMediaHost(raw: String): String? {
        val trimmed = raw.trim().lowercase()
        if (trimmed.isEmpty() || trimmed.length > 253) return null
        val candidate = if ("://" in trimmed) trimmed else "https://$trimmed"
        val host = runCatching { URI(candidate).host.orEmpty().lowercase().trimEnd('.') }.getOrDefault("")
        return host.takeIf(::isTrustedMediaHost)
    }

    fun isRiskyHost(host: String): Boolean {
        val normalized = host.trim().lowercase().trimEnd('.')
        return normalized.contains("mcdn") ||
            normalized.contains("pcdn") ||
            normalized.contains("gotcha") ||
            pcdnHostSuffixes.any { normalized == it || normalized.endsWith(".$it") } ||
            ipv4HostRegex.matches(normalized)
    }

    fun isRiskyUrl(url: String): Boolean {
        val uri = runCatching { URI(url) }.getOrNull() ?: return true
        val host = (uri.host ?: url.substringAfter("://", "").substringBefore("/").substringBefore(":")).lowercase()
        if (isRiskyHost(host)) return true
        if (uri.rawQuery.orEmpty().split('&').any { it == "os=mcdn" }) return true
        return uri.port != -1 && uri.port != 80 && uri.port != 443
    }

    fun isMcdnTfResource(url: String): Boolean = mcdnResourcePattern.containsMatchIn(url)

    fun toMcdnTfProxyUrl(url: String): String? {
        if (!isMcdnTfResource(url)) return null
        val encoded = URLEncoder.encode(url, "UTF-8").replace("+", "%20")
        return "https://$TF_PROXY_HOST?url=$encoded"
    }

    fun extractMediaResourcePath(url: String): String? {
        val uri = runCatching { URI(url) }.getOrNull() ?: return null
        val host = uri.host.orEmpty()
        val isProxy = host.equals(TF_PROXY_HOST, ignoreCase = true) &&
            (uri.rawPath.isNullOrEmpty() || uri.rawPath == "/")
        if (!isProxy) return uri.rawPath
        val rawQuery = uri.rawQuery.orEmpty()
        val encodedSource = rawQuery.split('&')
            .firstOrNull { it.startsWith("url=") }
            ?.substringAfter("url=")
            ?: return uri.rawPath
        val source = runCatching { URLDecoder.decode(encodedSource, "UTF-8") }.getOrNull() ?: return uri.rawPath
        return runCatching { URI(source).rawPath }.getOrNull()
    }

    /** Standard /upgcxcode/ streams that allow swapping to another Bilibili UPOS host. */
    fun isHostPortableUrl(url: String): Boolean {
        val uri = runCatching { URI(url) }.getOrNull() ?: return false
        return uri.rawPath.orEmpty().startsWith("/upgcxcode/") && !isAkamaiHost(uri.host.orEmpty())
    }

    /** Extract upstream UPOS host embedded in legacy szbdyd.com PCDN query parameters. */
    fun extractSzbdydUpstreamHost(url: String): String? {
        val uri = runCatching { URI(url) }.getOrNull() ?: return null
        val host = uri.host?.lowercase().orEmpty()
        if (!host.endsWith("szbdyd.com")) return null
        val rawUpstream = uri.rawQuery.orEmpty()
            .split('&')
            .firstOrNull { it.startsWith("xy_usource=") }
            ?.substringAfter("xy_usource=")
            ?.let { runCatching { URLDecoder.decode(it, "UTF-8") }.getOrNull() }
            ?.substringBefore(':')
            ?: return null
        return rawUpstream.takeUnless(::isAkamaiHost)?.let(::normalizeTrustedMediaHost)
    }

    fun rewriteHost(url: String, newHost: String, forceHttps: Boolean = false): String? {
        if (isMcdnTfResource(url)) return null
        val uri = runCatching { URI(url) }.getOrNull() ?: return null
        val originalHost = uri.host ?: return null
        val targetHost = newHost.trim()
        if (targetHost.isBlank() || isAkamaiHost(originalHost) || isAkamaiHost(targetHost.substringBefore(':'))) {
            return null
        }
        val path = uri.rawPath.orEmpty()
        if (!path.contains("/upgcxcode/") && !path.contains("/v1/resource")) return null

        val hostChanged = !originalHost.equals(targetHost, ignoreCase = true)
        val standardPort = uri.port == -1 || uri.port == 80 || uri.port == 443
        val scheme = if (forceHttps) "https" else (uri.scheme ?: return null)
        val schemeChanged = !scheme.equals(uri.scheme, ignoreCase = true)
        if (!hostChanged && standardPort && !schemeChanged) return null

        val userInfo = uri.rawUserInfo?.let { "$it@" }.orEmpty()
        val query = uri.rawQuery?.let { "?$it" }.orEmpty()
        val fragment = uri.rawFragment?.let { "#$it" }.orEmpty()
        // Strip non-standard PCDN ports (e.g. :8082/:4483) when moving to standard UPOS hosts.
        return "$scheme://$userInfo$targetHost$path$query$fragment"
    }

    fun isOverseasHost(host: String): Boolean {
        val normalized = host.trim().lowercase().trimEnd('.')
        if (normalized.isEmpty()) return false
        if (isAkamaiHost(normalized)) return true
        val descriptor = CdnNodeCatalog.findByHost(normalized)
        if (descriptor != null) {
            return descriptor.region == CdnNodeRegion.OVERSEAS || descriptor.region == CdnNodeRegion.HONG_KONG
        }
        return overseasHostHints.any { normalized.contains(it) }
    }

    /**
     * Zero-cost passive region inference from Bilibili's own playurl candidate list.
     * Avoids extra IP geolocation calls when deciding regional fallback & pool defaults.
     */
    fun inferGeoFromUrls(urls: List<String>): InferredNetworkGeo {
        val hosts = urls.asSequence()
            .filter { it.isNotBlank() }
            .map(::hostOf)
            .filter { it.isNotBlank() }
            .toList()
        if (hosts.isEmpty()) return InferredNetworkGeo.UNKNOWN
        if (hosts.any(::isOverseasHost)) return InferredNetworkGeo.OVERSEAS
        val hasRecognizedMainland = hosts.any { host ->
            val descriptor = CdnNodeCatalog.findByHost(host)
            descriptor?.region == CdnNodeRegion.MAINLAND ||
                host.startsWith("cn-") ||
                host.startsWith("upos-sz-") ||
                host.startsWith("upos-hz-") ||
                host.startsWith("upos-tf-")
        }
        return if (hasRecognizedMainland) InferredNetworkGeo.MAINLAND else InferredNetworkGeo.UNKNOWN
    }

    /**
     * Picks the best initial URL from a track's baseUrl + backupUrls:
     * 1. First non-risky candidate in original server order.
     * 2. If all candidates are risky (PCDN/MCDN), rewrites portable /upgcxcode/ to a
     *    region-aware fallback UPOS host (or uses szbdyd xy_usource / TF proxy for /v1/resource).
     */
    fun selectPreferredMediaUrl(
        baseUrl: String,
        backupUrls: List<String>?,
        geoHint: InferredNetworkGeo = InferredNetworkGeo.UNKNOWN,
    ): String {
        val candidates = (listOf(baseUrl) + backupUrls.orEmpty()).filter { it.isNotBlank() }
        if (candidates.isEmpty()) return ""
        candidates.firstOrNull { !isRiskyUrl(it) }?.let { return it }

        val effectiveGeo = if (geoHint != InferredNetworkGeo.UNKNOWN) geoHint else inferGeoFromUrls(candidates)
        val fallbackHost = CdnNodeCatalog.resolveFallbackHost(effectiveGeo)

        val tfProxyUrl = candidates.asReversed().firstNotNullOfOrNull(::toMcdnTfProxyUrl)
        val pcdnUrl = if (tfProxyUrl != null) {
            candidates.lastOrNull(::isHostPortableUrl) ?: return tfProxyUrl
        } else {
            candidates.first()
        }
        if (isAkamaiUrl(pcdnUrl)) return pcdnUrl
        val szbdydUpstream = extractSzbdydUpstreamHost(pcdnUrl)
        if (szbdydUpstream != null) {
            rewriteHost(pcdnUrl, szbdydUpstream, forceHttps = true)?.let { return it }
        }
        val path = pcdnUrl.substringAfter("://", "").substringAfter("/", "")
        if (path.isEmpty() || path.startsWith("v1/resource")) return pcdnUrl
        return rewriteHost(pcdnUrl, fallbackHost, forceHttps = true) ?: "https://$fallbackHost/$path"
    }

    /**
     * Returns ordered, deduplicated URLs suitable for DASH multi-<BaseURL> native failover.
     * Places the preferred primary URL first, followed by up to [maxUrls - 1] clean distinct-host backups.
     */
    fun collectOrderedDashBaseUrls(
        primaryUrl: String,
        baseUrl: String,
        backupUrls: List<String>?,
        maxUrls: Int = 3,
    ): List<String> {
        val raw = (listOf(primaryUrl, baseUrl) + backupUrls.orEmpty())
            .map { it.trim() }
            .filter { it.startsWith("https://", ignoreCase = true) || it.startsWith("http://", ignoreCase = true) }
            .distinct()
        if (raw.isEmpty()) return emptyList()
        val first = raw.first()
        val remainingClean = raw.drop(1).filterNot(::isRiskyUrl)
        val ordered = buildList {
            add(first)
            val seenHosts = linkedSetOf(hostOf(first))
            for (candidate in remainingClean) {
                if (size >= maxUrls) break
                val host = hostOf(candidate)
                if (host.isNotBlank() && seenHosts.add(host)) {
                    add(candidate)
                }
            }
        }
        return ordered
    }
}
