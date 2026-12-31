package com.android.purebilibili.core.plugin.bpx

import com.android.purebilibili.core.network.NetworkModule
import com.android.purebilibili.core.network.buildAppDns
import java.io.IOException
import java.net.InetAddress
import java.net.Proxy
import java.net.URI
import java.net.UnknownHostException
import okhttp3.Dns
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient

/**
 * BPX 外部扩展网络访问安全边界：
 * 1. 脚本 HTTP 请求仅允许 HTTPS 协议；
 * 2. 校验 `permissions.networkDomains` 白名单（支持精确域名与受控公网通配子域 `*.example.com`）；
 * 3. 拦截回环、内网（RFC1918）、链路本地及本地域名，阻断 SSRF 探测；
 * 4. 媒体播放流地址经 `validateMediaUrl` 独立校验，阻断本地/内网/凭据注入。
 */
internal object BpxNetworkGuard {
    private val blockedHostSuffixes = listOf(
        ".local",
        ".localhost",
        ".internal",
        ".home.arpa",
        ".lan",
    )

    private val disallowedWildcardTwoLabelBases = setOf(
        "com.cn", "net.cn", "org.cn", "gov.cn", "edu.cn", "ac.cn",
        "co.uk", "org.uk", "co.jp", "ne.jp", "or.jp", "com.hk",
        "com.tw", "com.au", "co.kr", "com.sg", "com.br",
    )

    // Enforce address restrictions at connect time, including each fresh DNS lookup on direct connections.
    fun restrict(builder: OkHttpClient.Builder): OkHttpClient.Builder {
        val delegate = buildAppDns()
        val proxySelector = NetworkModule.buildAppProxySelector()
        return builder.followRedirects(false).followSslRedirects(false)
            .proxySelector(proxySelector)
            .addInterceptor { chain ->
                val url = chain.request().url
                if (isBlockedHostName(url.host) || url.username.isNotEmpty() || url.password.isNotEmpty()) {
                    throw IOException("不支持的扩展请求地址")
                }
                chain.proceed(chain.request())
            }
            .dns(object : Dns {
                override fun lookup(hostname: String): List<InetAddress> {
                    val addresses = delegate.lookup(hostname)
                    if (addresses.isEmpty() || addresses.any { isBlockedAddress(it) }) {
                        throw UnknownHostException("扩展不能访问本机或内网")
                    }
                    return addresses
                }
            })
    }

    /**
     * 校验 `permissions.networkDomains` 规则条目：
     * - 支持精确公网域名（如 `api.example.com`）；
     * - 支持受控公网多级通配子域（如 `*.googlevideo.com`、`*.ytimg.com`）；
     * - 禁止 `*`、顶级/公共二级后缀通配、IP 字面量与本机/内网域名。
     */
    fun isValidNetworkDomainPattern(rawPattern: String): Boolean {
        val pattern = rawPattern.lowercase().trim().trimEnd('.')
        if (pattern.isEmpty() || pattern.length > 253) return false
        val isWildcard = pattern.startsWith("*.")
        val hostPart = if (isWildcard) pattern.removePrefix("*.") else pattern
        if (hostPart.isEmpty() || '*' in hostPart) return false
        if (!hostPart.matches(Regex("[a-z0-9.-]+"))) return false
        if (hostPart.startsWith('.') || hostPart.endsWith('.') || ".." in hostPart) return false
        val isIpLiteral = hostPart.all { it.isDigit() || it == '.' } || hostPart.contains(':')
        if (isIpLiteral) return false
        if (isBlockedHostName(hostPart)) return false
        val labels = hostPart.split('.')
        if (labels.size < 2 || labels.any { it.isEmpty() || it.startsWith('-') || it.endsWith('-') }) return false
        if (isWildcard && labels.size == 2 && hostPart in disallowedWildcardTwoLabelBases) return false
        return true
    }

    fun isDomainAllowed(host: String, allowedDomains: Set<String>): Boolean {
        val normalizedHost = host.lowercase().trim().trimEnd('.')
        if (normalizedHost.isEmpty()) return false
        for (raw in allowedDomains) {
            val pattern = raw.lowercase().trim().trimEnd('.')
            if (pattern.isEmpty()) continue
            if (pattern.startsWith("*.")) {
                if (isValidNetworkDomainPattern(pattern)) {
                    val base = pattern.removePrefix("*.")
                    if (normalizedHost.endsWith(".$base")) return true
                }
            } else if (normalizedHost == pattern) {
                return true
            }
        }
        return false
    }

    /**
     * 校验外部媒体流 / 字幕地址（仅允许公网 HTTP/HTTPS，阻断本地文件、凭据与内网 SSRF）。
     */
    fun validateMediaUrl(rawUrl: String): URI {
        val trimmed = rawUrl.trim()
        require(trimmed.isNotEmpty()) { "媒体流 URL 不能为空" }
        val uri = runCatching { URI(trimmed) }.getOrElse {
            throw IllegalArgumentException("无效的媒体流 URL: $trimmed")
        }
        val scheme = uri.scheme?.lowercase()
        require(scheme == "https" || scheme == "http") {
            "媒体流仅支持 HTTP/HTTPS 协议: $trimmed"
        }
        val httpUrl = trimmed.toHttpUrlOrNull()
            ?: throw IllegalArgumentException("无效的媒体流 URL: $trimmed")
        require(httpUrl.username.isEmpty() && httpUrl.password.isEmpty()) {
            "媒体流地址不允许包含账号凭据"
        }
        val host = uri.host?.lowercase()?.trim()?.trimEnd('.')
            ?: throw SecurityException("媒体流 URL 缺少有效主机名")
        require(httpUrl.host.lowercase().trimEnd('.') == host) { "媒体流域名格式不一致" }
        if (isBlockedHostName(host)) {
            throw SecurityException("已拦截指向本机或内网的媒体流地址: $host")
        }
        return uri
    }

    /**
     * 校验用户手动填写的自定义公网 HTTPS 端点，返回规范化后的主机名（用于动态域名授权）：
     * - 必须为合法 HTTPS URL 且不含账号密码；
     * - 必须是公网域名（禁止 IP 字面量、回环、内网、链路本地及本地域名后缀）。
     */
    fun extractValidatedPublicHttpsHost(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        require(trimmed.isNotEmpty()) { "自定义端点地址不能为空" }
        val uri = runCatching { URI(trimmed) }.getOrElse {
            throw IllegalArgumentException("无效的 HTTPS 地址: $trimmed")
        }
        require(uri.scheme?.lowercase() == "https") {
            "仅允许使用 HTTPS 协议的自定义端点"
        }
        val httpUrl = trimmed.toHttpUrlOrNull()
            ?: throw IllegalArgumentException("无效的 HTTPS 地址: $trimmed")
        require(httpUrl.isHttps && httpUrl.username.isEmpty() && httpUrl.password.isEmpty()) {
            "自定义端点必须为不含账号凭据的 HTTPS 地址"
        }
        val host = uri.host?.lowercase()?.trim()?.trimEnd('.')
            ?: throw IllegalArgumentException("自定义端点缺少有效域名")
        require(httpUrl.host.lowercase().trimEnd('.') == host) {
            "自定义端点域名格式不一致"
        }
        val rawHost = host.removePrefix("[").removeSuffix("]")
        val isIpLiteral = rawHost.all { it.isDigit() || it == '.' } || rawHost.contains(':')
        require(!isIpLiteral && host.length <= 253 && host.matches(Regex("[a-z0-9.-]+")) && '.' in host) {
            "自定义端点请填写公网域名（不支持 IP 地址）"
        }
        if (isBlockedHostName(host)) {
            throw SecurityException("自定义端点不允许指向本机或内网地址: $host")
        }
        return host
    }

    fun validateUrl(
        rawUrl: String,
        allowedDomains: Set<String>,
        resolveAddresses: ((String) -> Array<InetAddress>)? = null,
    ): URI {
        val trimmed = rawUrl.trim()
        require(trimmed.isNotEmpty()) { "请求 URL 不能为空" }
        val uri = runCatching { URI(trimmed) }.getOrElse {
            throw IllegalArgumentException("无效的请求 URL: $trimmed")
        }
        val scheme = uri.scheme?.lowercase()
        require(scheme == "https") {
            "仅支持 HTTPS 请求: $trimmed"
        }
        val host = uri.host?.lowercase()?.trim()?.trimEnd('.')
            ?: throw SecurityException("URL 缺少有效域名")
        if (isBlockedHostName(host)) {
            throw SecurityException("已拦截受限内网/本地主机请求: $host")
        }
        if (!isDomainAllowed(host, allowedDomains)) {
            throw SecurityException("拦截未授权域名请求: $host（未在 permissions.networkDomains 中声明）")
        }
        require(trimmed.toHttpUrlOrNull()?.host?.trimEnd('.') == host) { "请求域名不一致" }
        val resolved = resolveAddresses?.invoke(host) ?: return uri
        if (resolved.isEmpty()) throw SecurityException("域名没有可用地址")
        for (addr in resolved) {
            if (isBlockedAddress(addr)) {
                throw SecurityException("拦截指向内网或回环地址的域名解析: $host")
            }
        }
        return uri
    }

    internal fun isBlockedHostName(host: String): Boolean {
        val h = host.lowercase().trim().trimEnd('.')
        if (h.isEmpty()) return true
        if (h == "localhost" || h == "0.0.0.0" || h == "::1" || h == "[::1]") return true
        if (blockedHostSuffixes.any { h.endsWith(it) }) return true
        val rawIp = h.removePrefix("[").removeSuffix("]")
        val isIpLiteral = rawIp.all { it.isDigit() || it == '.' } || rawIp.contains(':')
        if (isIpLiteral) {
            val addr = runCatching { InetAddress.getByName(rawIp) }.getOrNull() ?: return true
            return isBlockedAddress(addr)
        }
        return false
    }

    internal fun isBlockedAddress(addr: InetAddress): Boolean {
        if (
            addr.isAnyLocalAddress ||
            addr.isLoopbackAddress ||
            addr.isLinkLocalAddress ||
            addr.isSiteLocalAddress ||
            addr.isMulticastAddress
        ) {
            return true
        }
        val bytes = addr.address
        // IPv4 CGNAT 100.64.0.0/10 & 0.0.0.0/8
        if (bytes.size == 4) {
            val b0 = bytes[0].toInt() and 0xFF
            val b1 = bytes[1].toInt() and 0xFF
            if (b0 == 0) return true
            if (b0 == 100 && b1 in 64..127) return true
            if (b0 == 169 && b1 == 254) return true
        }
        // IPv6 unique local fc00::/7
        if (bytes.size == 16) {
            val first = bytes[0].toInt() and 0xFE
            if (first == 0xFC) return true
        }
        return false
    }
}
