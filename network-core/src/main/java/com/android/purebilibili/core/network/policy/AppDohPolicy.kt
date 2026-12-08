package com.android.purebilibili.core.network.policy

import java.io.ByteArrayOutputStream
import java.net.URI

/**
 * 应用内 DNS-over-HTTPS (RFC 8484) 服务商预设。
 * 默认 [SYSTEM] 跟随系统 DNS（含系统 Private DNS），开启自定义 DoH 时对直连域名提供加密解析并自动避让代理域名。
 */
enum class AppDohProvider(
    val storageValue: String,
    val displayName: String,
    val description: String,
    val endpointUrl: String,
    val bootstrapIps: List<String>,
) {
    SYSTEM(
        storageValue = "system",
        displayName = "跟随系统（推荐）",
        description = "使用系统 DNS 与系统私人 DNS（Private DNS）",
        endpointUrl = "",
        bootstrapIps = emptyList(),
    ),
    CLOUDFLARE(
        storageValue = "cloudflare",
        displayName = "Cloudflare (1.1.1.1)",
        description = "海外与跨网访问延迟低，支持全局任播",
        endpointUrl = "https://cloudflare-dns.com/dns-query",
        bootstrapIps = listOf("1.1.1.1", "1.0.0.1"),
    ),
    GOOGLE(
        storageValue = "google",
        displayName = "Google (8.8.8.8)",
        description = "海外稳定性高，适合境外网络环境",
        endpointUrl = "https://dns.google/dns-query",
        bootstrapIps = listOf("8.8.8.8", "8.8.4.4"),
    ),
    ALIDNS(
        storageValue = "alidns",
        displayName = "阿里 DNS (223.5.5.5)",
        description = "国内解析快，适合校园网或运营商劫持排查",
        endpointUrl = "https://dns.alidns.com/dns-query",
        bootstrapIps = listOf("223.5.5.5", "223.6.6.6"),
    ),
    CUSTOM(
        storageValue = "custom",
        displayName = "自定义 DoH",
        description = "填写兼容 RFC 8484 的 HTTPS DNS 地址",
        endpointUrl = "",
        bootstrapIps = emptyList(),
    );

    companion object {
        fun fromStorageValue(raw: String?): AppDohProvider =
            entries.firstOrNull { it.storageValue.equals(raw?.trim(), ignoreCase = true) } ?: SYSTEM
    }
}

data class AppDohSettings(
    val provider: AppDohProvider = AppDohProvider.SYSTEM,
    val customEndpoint: String = "",
) {
    val activeEndpointUrl: String?
        get() = when (provider) {
            AppDohProvider.SYSTEM -> null
            AppDohProvider.CUSTOM -> validateDohEndpoint(customEndpoint).getOrNull()
            else -> provider.endpointUrl
        }

    val isActive: Boolean
        get() = activeEndpointUrl != null

    val activeEndpointHost: String?
        get() = activeEndpointUrl?.let { runCatching { URI(it).host?.lowercase() }.getOrNull() }
}

fun validateDohEndpoint(raw: String): Result<String> {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) {
        return Result.failure(IllegalArgumentException("请输入 DoH 服务地址"))
    }
    val uri = runCatching { URI(trimmed) }.getOrElse {
        return Result.failure(IllegalArgumentException("DoH 地址格式无效"))
    }
    if (!uri.scheme.equals("https", ignoreCase = true)) {
        return Result.failure(IllegalArgumentException("DoH 地址必须使用 https://"))
    }
    if (uri.userInfo != null) {
        return Result.failure(IllegalArgumentException("DoH 地址不支持内嵌凭据"))
    }
    val host = uri.host?.trim()?.lowercase()?.removePrefix("[")?.removeSuffix("]").orEmpty()
    if (host.isEmpty() ||
        host == "localhost" ||
        host == "0.0.0.0" ||
        host == "::1" ||
        host.startsWith("127.")
    ) {
        return Result.failure(IllegalArgumentException("DoH 主机名无效"))
    }
    return Result.success(trimmed)
}

/**
 * 判断该主机是否应绕过应用内 DoH、回退到系统 DNS：
 * - IP 字面量、局域网/单标签主机名；
 * - DoH 服务商自身域名（防止递归死循环）；
 * - 当前 HTTP 代理服务器自身主机名或命中代理转发的域名（交由代理侧解析，避免本地 DNS 泄露与规则冲突）。
 */
fun shouldBypassDohForHost(
    hostname: String,
    dohSettings: AppDohSettings,
    proxySettings: AppHttpProxySettings,
    isPlaybackMedia: Boolean = false,
): Boolean {
    if (!dohSettings.isActive) return true
    val host = hostname.trim().lowercase().trimEnd('.')
    if (host.isEmpty() || '.' !in host) return true
    if (host == "localhost" || host.endsWith(".local") || host.endsWith(".lan") || host.endsWith(".internal")) {
        return true
    }
    if (isIpLiteralHost(host)) return true

    val dohHost = dohSettings.activeEndpointHost
    if (!dohHost.isNullOrBlank() && host == dohHost) return true

    if (proxySettings.enabled) {
        val proxyHost = proxySettings.host.trim().lowercase()
        if (proxyHost.isNotEmpty() && host == proxyHost) return true
        val routedByProxy = if (isPlaybackMedia) {
            shouldUsePlaybackProxy(proxySettings, host)
        } else {
            shouldUseAppHttpProxy(proxySettings, host)
        }
        if (routedByProxy) return true
    }
    return false
}

private fun isIpLiteralHost(host: String): Boolean {
    if (':' in host) return true
    val parts = host.split('.')
    return parts.size == 4 && parts.all { part ->
        part.isNotEmpty() && part.length <= 3 && part.all(Char::isDigit) && (part.toIntOrNull() ?: 256) in 0..255
    }
}

const val DNS_RECORD_TYPE_A = 1
const val DNS_RECORD_TYPE_AAAA = 28

data class DecodedDnsAnswer(
    val addresses: List<ByteArray>,
    val minTtlSeconds: Int,
)

/**
 * 编码 RFC 1035 / RFC 8484 标准二进制 DNS 查询报文（ID=0，RD=1，单问题段）。
 */
fun encodeDnsWireQuery(hostname: String, recordType: Int): ByteArray {
    val trimmed = hostname.trim().trimEnd('.')
    require(trimmed.length in 1..253) { "Invalid DNS hostname length: $hostname" }
    val labels = trimmed.split('.').filter { it.isNotEmpty() }
    require(labels.isNotEmpty()) { "Invalid DNS hostname: $hostname" }
    val out = ByteArrayOutputStream(64)
    // Header: ID=0x0000 (RFC 8484 推荐), Flags=0x0100 (RD=1), QDCOUNT=1, AN/NS/AR=0
    out.write(0x00); out.write(0x00)
    out.write(0x01); out.write(0x00)
    out.write(0x00); out.write(0x01)
    out.write(0x00); out.write(0x00)
    out.write(0x00); out.write(0x00)
    out.write(0x00); out.write(0x00)
    for (label in labels) {
        require(label.all { it.code in 0x21..0x7E }) { "Non-ASCII DNS label: $label" }
        val bytes = label.toByteArray(Charsets.US_ASCII)
        require(bytes.size in 1..63) { "DNS label too long: $label" }
        out.write(bytes.size)
        out.write(bytes)
    }
    out.write(0x00) // Root terminator
    // QTYPE
    out.write((recordType ushr 8) and 0xFF)
    out.write(recordType and 0xFF)
    // QCLASS = IN (1)
    out.write(0x00); out.write(0x01)
    return out.toByteArray()
}

/**
 * 解码 RFC 1035 / RFC 8484 二进制 DNS 响应报文中的 A (4B) / AAAA (16B) 地址记录与最小 TTL。
 */
fun decodeDnsWireResponse(packet: ByteArray): DecodedDnsAnswer? {
    if (packet.size < 12) return null
    val flags = readUInt16(packet, 2)
    val rcode = flags and 0x0F
    if (rcode != 0) return null
    val qdCount = readUInt16(packet, 4)
    val anCount = readUInt16(packet, 6)
    var offset = 12

    // 跳过 Question 区
    repeat(qdCount) {
        offset = skipDnsName(packet, offset) ?: return null
        if (offset + 4 > packet.size) return null
        offset += 4
    }

    val addresses = mutableListOf<ByteArray>()
    var minTtl = Int.MAX_VALUE
    repeat(anCount) {
        offset = skipDnsName(packet, offset) ?: return null
        if (offset + 10 > packet.size) return null
        val type = readUInt16(packet, offset)
        val dnsClass = readUInt16(packet, offset + 2)
        val ttl = readUInt32(packet, offset + 4).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        val rdLength = readUInt16(packet, offset + 8)
        offset += 10
        if (offset + rdLength > packet.size) return null
        if (dnsClass == 1 && ((type == DNS_RECORD_TYPE_A && rdLength == 4) || (type == DNS_RECORD_TYPE_AAAA && rdLength == 16))) {
            addresses += packet.copyOfRange(offset, offset + rdLength)
            if (ttl > 0) minTtl = minOf(minTtl, ttl)
        }
        offset += rdLength
    }
    if (addresses.isEmpty()) return null
    return DecodedDnsAnswer(
        addresses = addresses,
        minTtlSeconds = if (minTtl == Int.MAX_VALUE) 60 else minTtl.coerceIn(15, 600),
    )
}

private fun skipDnsName(packet: ByteArray, start: Int): Int? {
    var pos = start
    var steps = 0
    while (pos < packet.size && steps++ < 128) {
        val len = packet[pos].toInt() and 0xFF
        if (len == 0) return pos + 1
        if ((len and 0xC0) == 0xC0) {
            return if (pos + 2 <= packet.size) pos + 2 else null
        }
        pos += 1 + len
    }
    return null
}

private fun readUInt16(bytes: ByteArray, offset: Int): Int =
    ((bytes[offset].toInt() and 0xFF) shl 8) or (bytes[offset + 1].toInt() and 0xFF)

private fun readUInt32(bytes: ByteArray, offset: Int): Long =
    ((bytes[offset].toLong() and 0xFF) shl 24) or
        ((bytes[offset + 1].toLong() and 0xFF) shl 16) or
        ((bytes[offset + 2].toLong() and 0xFF) shl 8) or
        (bytes[offset + 3].toLong() and 0xFF)
