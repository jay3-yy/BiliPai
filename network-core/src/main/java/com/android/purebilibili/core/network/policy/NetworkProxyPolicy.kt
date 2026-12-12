package com.android.purebilibili.core.network.policy

import java.net.InetSocketAddress
import java.net.Proxy

enum class ProxyRouteMode {
    /** 所有流量都走应用代理（历史行为）。 */
    GLOBAL,

    /** 仅命中 [AppHttpProxySettings.proxiedDomains] 的域名走代理，其余直连。 */
    SPLIT,
}

/**
 * App-level HTTP proxy settings for API traffic (login, feed, passport).
 * Distinct from cast [LocalProxyServer], which only rewrites media URLs for DLNA.
 */
data class AppHttpProxySettings(
    val enabled: Boolean = false,
    val host: String = "",
    val portText: String = "",
    val routeMode: ProxyRouteMode = ProxyRouteMode.GLOBAL,
    /** 分流模式的域名规则，每条形如 "aicu.cc"；后缀匹配其子域。 */
    val proxiedDomains: List<String> = emptyList(),
    /** 全局代理模式下是否同步代理视频/音频媒体流；默认直连以防消耗代理流量或触发限速。 */
    val proxyMediaEnabled: Boolean = false,
)

fun parseProxyPort(portText: String): Int? {
    val port = portText.trim().toIntOrNull() ?: return null
    return port.takeIf { it in 1..65535 }
}

fun isValidProxyHost(host: String): Boolean {
    val normalized = host.trim()
    if (normalized.isEmpty() || normalized.length > 253) return false
    if (normalized.any { it.isWhitespace() }) return false
    return true
}

fun isAppHttpProxyConfigured(settings: AppHttpProxySettings): Boolean {
    return isValidProxyHost(settings.host) && parseProxyPort(settings.portText) != null
}

fun resolveAppHttpProxyOrNull(settings: AppHttpProxySettings): Proxy? {
    if (!settings.enabled) return null
    val host = settings.host.trim()
    val port = parseProxyPort(settings.portText) ?: return null
    if (!isValidProxyHost(host)) return null
    return Proxy(Proxy.Type.HTTP, InetSocketAddress(host, port))
}

/**
 * 域名规则匹配：后缀匹配，规则 "aicu.cc" 命中 "aicu.cc" 与 "www.aicu.cc"。
 * 忽略大小写、协议前缀、路径与端口混入；host 为空或规则为空一律不命中。
 */
fun matchesProxyDomain(rules: List<String>, host: String?): Boolean {
    val target = host?.trim()?.lowercase()?.substringBefore(':')?.removeSuffix(".") ?: return false
    if (target.isEmpty()) return false
    return rules.any { raw ->
        val rule = raw.trim()
            .lowercase()
            .removePrefix("https://")
            .removePrefix("http://")
            .substringBefore('/')
            .substringBefore(':')
            .removePrefix("*.")
            .removeSuffix(".")
            .trim()
        rule.isNotEmpty() && (target == rule || target.endsWith(".$rule"))
    }
}

private fun resolveDirectProxies(systemProxies: List<Proxy>): List<Proxy> =
    systemProxies.ifEmpty { listOf(Proxy.NO_PROXY) }

/**
 * Prefer configured app proxy; otherwise fall back to system proxy list
 * (VPN / Android system proxy). Empty system list becomes [Proxy.NO_PROXY].
 *
 * - GLOBAL：所有请求走应用代理（保持历史行为）。
 * - SPLIT：仅 [host] 命中域名规则时走应用代理。代理之后追加 [Proxy.NO_PROXY]，
 *   OkHttp 按路由列表依次尝试，代理不可用时自动回落直连；未命中的请求直连。
 */
fun selectAppHttpProxies(
    settings: AppHttpProxySettings,
    systemProxies: List<Proxy>,
    host: String? = null,
): List<Proxy> {
    if (!shouldUseAppHttpProxy(settings, host)) return resolveDirectProxies(systemProxies)
    return configuredProxyRoutes(settings)
}

private fun configuredProxyRoutes(settings: AppHttpProxySettings): List<Proxy> {
    val custom = checkNotNull(resolveAppHttpProxyOrNull(settings))
    return if (settings.routeMode == ProxyRouteMode.SPLIT) listOf(custom, Proxy.NO_PROXY) else listOf(custom)
}

/**
 * 媒体流代理路由：
 * - 未开启应用代理时始终返回 [Proxy.NO_PROXY]，避免继承设备残留的不可用回环代理阻断播放。
 * - SPLIT 模式：若媒体域名显式命中 [AppHttpProxySettings.proxiedDomains]，走应用代理并保留直连兜底；否则直连。
 * - GLOBAL 模式：仅在开启 [AppHttpProxySettings.proxyMediaEnabled] 时走应用代理，默认直连。
 */
fun selectPlaybackHttpProxies(
    settings: AppHttpProxySettings,
    host: String?,
): List<Proxy> {
    return if (shouldUsePlaybackProxy(settings, host)) configuredProxyRoutes(settings) else listOf(Proxy.NO_PROXY)
}

// 路由判定也在 DNS 和播放器传输选择中使用，不能为判断布尔值提前解析代理主机。
fun shouldUseAppHttpProxy(settings: AppHttpProxySettings, host: String?): Boolean =
    settings.enabled && isAppHttpProxyConfigured(settings) &&
        (settings.routeMode == ProxyRouteMode.GLOBAL || matchesProxyDomain(settings.proxiedDomains, host))

fun shouldUsePlaybackProxy(settings: AppHttpProxySettings, host: String?): Boolean =
    (settings.routeMode != ProxyRouteMode.GLOBAL || settings.proxyMediaEnabled) &&
        shouldUseAppHttpProxy(settings, host)

fun formatAppHttpProxyEndpoint(settings: AppHttpProxySettings): String {
    val host = settings.host.trim()
    val port = parseProxyPort(settings.portText)
    return if (host.isNotEmpty() && port != null) {
        "$host:$port"
    } else {
        "未配置"
    }
}

fun formatAppHttpProxySummary(settings: AppHttpProxySettings): String {
    val endpoint = formatAppHttpProxyEndpoint(settings)
    return if (settings.enabled) {
        when (settings.routeMode) {
            ProxyRouteMode.GLOBAL -> {
                if (settings.proxyMediaEnabled) {
                    "已开启（含媒体流） · $endpoint"
                } else {
                    "已开启 · $endpoint"
                }
            }
            ProxyRouteMode.SPLIT -> "已开启（仅指定域名） · $endpoint"
        }
    } else {
        "已关闭 · $endpoint"
    }
}

/** 把多行输入解析成去重后的规则列表（空行跳过）。 */
fun parseProxyDomainRules(raw: String): List<String> = raw.lineSequence()
    .map { it.trim() }
    .filter { it.isNotEmpty() }
    .map { it.removePrefix("https://").removePrefix("http://").substringBefore('/').substringBefore(':') }
    .distinct()
    .toList()

fun sanitizeProxyHostInput(raw: String): String = raw.trim().removePrefix("http://").removePrefix("https://")
    .substringBefore('/')
    .substringBefore(':')
    .trim()

fun sanitizeProxyPortInput(raw: String): String = raw.filter { it.isDigit() }.take(5)
