package com.android.purebilibili.core.network.cdn

enum class CdnNodeRegion {
    MAINLAND,
    HONG_KONG,
    OVERSEAS,
}

data class CdnNodeDescriptor(
    val id: String,
    val host: String,
    val defaultDisplayName: String,
    val region: CdnNodeRegion,
    val vendor: String,
    val supportsHostRewrite: Boolean = true,
    val supportsHttp3Hint: Boolean = false,
    val inDefaultMainlandPool: Boolean = false,
    val inDefaultOverseasPool: Boolean = false,
)

/**
 * Single source of truth for Bilibili playback CDN node descriptors, regional pools,
 * and Cronet HTTP/3 QUIC hints. Shared by :network-core, :core-data, :core-player, :app, and :app-tv.
 */
object CdnNodeCatalog {
    const val MAINLAND_FALLBACK_HOST = "upos-sz-mirrorali.bilivideo.com"
    const val OVERSEAS_FALLBACK_HOST = "upos-sz-mirroraliov.bilivideo.com"
    const val AKAMAI_HOST = "upos-hz-mirrorakam.akamaized.net"

    val namedNodes: List<CdnNodeDescriptor> = listOf(
        CdnNodeDescriptor(
            id = "ali",
            host = "upos-sz-mirrorali.bilivideo.com",
            defaultDisplayName = "ali（阿里云）",
            region = CdnNodeRegion.MAINLAND,
            vendor = "ali",
            supportsHttp3Hint = true,
            inDefaultMainlandPool = true,
        ),
        CdnNodeDescriptor(
            id = "alib",
            host = "upos-sz-mirroralib.bilivideo.com",
            defaultDisplayName = "alib（阿里云）",
            region = CdnNodeRegion.MAINLAND,
            vendor = "ali",
            supportsHttp3Hint = true,
        ),
        CdnNodeDescriptor(
            id = "alio1",
            host = "upos-sz-mirroralio1.bilivideo.com",
            defaultDisplayName = "alio1（阿里云）",
            region = CdnNodeRegion.MAINLAND,
            vendor = "ali",
        ),
        CdnNodeDescriptor(
            id = "cos",
            host = "upos-sz-mirrorcos.bilivideo.com",
            defaultDisplayName = "cos（腾讯云）",
            region = CdnNodeRegion.MAINLAND,
            vendor = "cos",
            supportsHttp3Hint = true,
            inDefaultMainlandPool = true,
        ),
        CdnNodeDescriptor(
            id = "cosb",
            host = "upos-sz-mirrorcosb.bilivideo.com",
            defaultDisplayName = "cosb（腾讯云，VOD加速类型）",
            region = CdnNodeRegion.MAINLAND,
            vendor = "cos",
        ),
        CdnNodeDescriptor(
            id = "coso1",
            host = "upos-sz-mirrorcoso1.bilivideo.com",
            defaultDisplayName = "coso1（腾讯云）",
            region = CdnNodeRegion.MAINLAND,
            vendor = "cos",
            inDefaultMainlandPool = true,
        ),
        CdnNodeDescriptor(
            id = "hw",
            host = "upos-sz-mirrorhw.bilivideo.com",
            defaultDisplayName = "hw（华为云，融合CDN）",
            region = CdnNodeRegion.MAINLAND,
            vendor = "hw",
            supportsHttp3Hint = true,
            inDefaultMainlandPool = true,
        ),
        CdnNodeDescriptor(
            id = "hwb",
            host = "upos-sz-mirrorhwb.bilivideo.com",
            defaultDisplayName = "hwb（华为云，融合CDN）",
            region = CdnNodeRegion.MAINLAND,
            vendor = "hw",
        ),
        CdnNodeDescriptor(
            id = "hwo1",
            host = "upos-sz-mirrorhwo1.bilivideo.com",
            defaultDisplayName = "hwo1（华为云，融合CDN）",
            region = CdnNodeRegion.MAINLAND,
            vendor = "hw",
        ),
        CdnNodeDescriptor(
            id = "08c",
            host = "upos-sz-mirror08c.bilivideo.com",
            defaultDisplayName = "08c（华为云，融合CDN）",
            region = CdnNodeRegion.MAINLAND,
            vendor = "hw",
            inDefaultMainlandPool = true,
        ),
        CdnNodeDescriptor(
            id = "08h",
            host = "upos-sz-mirror08h.bilivideo.com",
            defaultDisplayName = "08h（华为云，融合CDN）",
            region = CdnNodeRegion.MAINLAND,
            vendor = "hw",
        ),
        CdnNodeDescriptor(
            id = "08ct",
            host = "upos-sz-mirror08ct.bilivideo.com",
            defaultDisplayName = "08ct（华为云，融合CDN）",
            region = CdnNodeRegion.MAINLAND,
            vendor = "hw",
        ),
        CdnNodeDescriptor(
            id = "tf_hw",
            host = "upos-tf-all-hw.bilivideo.com",
            defaultDisplayName = "tf_hw（华为云）",
            region = CdnNodeRegion.MAINLAND,
            vendor = "hw",
        ),
        CdnNodeDescriptor(
            id = "tf_tx",
            host = "upos-tf-all-tx.bilivideo.com",
            defaultDisplayName = "tf_tx（腾讯云）",
            region = CdnNodeRegion.MAINLAND,
            vendor = "cos",
        ),
        CdnNodeDescriptor(
            id = "akamai",
            host = AKAMAI_HOST,
            defaultDisplayName = "Akamai 海外（原始地址）",
            region = CdnNodeRegion.OVERSEAS,
            vendor = "akamai",
            supportsHostRewrite = false,
            supportsHttp3Hint = true,
        ),
        CdnNodeDescriptor(
            id = "cf1ov",
            host = "upos-sz-mirrorcf1ov.bilivideo.com",
            defaultDisplayName = "cf1ov（Cloudflare海外）",
            region = CdnNodeRegion.OVERSEAS,
            vendor = "cf",
            supportsHttp3Hint = true,
            inDefaultOverseasPool = true,
        ),
        CdnNodeDescriptor(
            id = "aliov",
            host = "upos-sz-mirroraliov.bilivideo.com",
            defaultDisplayName = "aliov（阿里云海外）",
            region = CdnNodeRegion.OVERSEAS,
            vendor = "ali",
            supportsHttp3Hint = true,
            inDefaultOverseasPool = true,
        ),
        CdnNodeDescriptor(
            id = "cosov",
            host = "upos-sz-mirrorcosov.bilivideo.com",
            defaultDisplayName = "cosov（腾讯云海外）",
            region = CdnNodeRegion.OVERSEAS,
            vendor = "cos",
            supportsHttp3Hint = true,
            inDefaultOverseasPool = true,
        ),
        CdnNodeDescriptor(
            id = "hwov",
            host = "upos-sz-mirrorhwov.bilivideo.com",
            defaultDisplayName = "hwov（华为云海外）",
            region = CdnNodeRegion.OVERSEAS,
            vendor = "hw",
            supportsHttp3Hint = true,
            inDefaultOverseasPool = true,
        ),
        CdnNodeDescriptor(
            id = "hk_bcache",
            host = "cn-hk-eq-bcache-01.bilivideo.com",
            defaultDisplayName = "hk_bcache（Bilibili海外）",
            region = CdnNodeRegion.HONG_KONG,
            vendor = "bilibili",
            inDefaultOverseasPool = true,
        ),
    )

    private val extraMainlandPoolHosts: List<String> = listOf(
        "upos-sz-mirrorbos.bilivideo.com",
        "upos-sz-mirrorbd.bilivideo.com",
        "upos-sz-mirror14b.bilivideo.com",
        "upos-sz-estgoss.bilivideo.com",
    )

    private val extraOverseasPoolHosts: List<String> = listOf(
        "cn-hk-eq-01-01.bilivideo.com",
        "cn-hk-eq-01-03.bilivideo.com",
    )

    val mainlandPoolHosts: List<String> = (
        namedNodes.filter { it.inDefaultMainlandPool }.map { it.host } + extraMainlandPoolHosts
    ).distinct()

    val overseasPoolHosts: List<String> = (
        namedNodes.filter { it.inDefaultOverseasPool }.map { it.host } + extraOverseasPoolHosts
    ).distinct()

    val hybridOverseasPoolHosts: List<String> = (
        overseasPoolHosts + mainlandPoolHosts.take(4)
    ).distinct()

    val http3HintHosts: List<String> = namedNodes
        .filter { it.supportsHttp3Hint }
        .map { it.host }
        .distinct()

    private val nodeById: Map<String, CdnNodeDescriptor> = namedNodes.associateBy { it.id.lowercase() }
    private val nodeByHost: Map<String, CdnNodeDescriptor> = namedNodes.associateBy { it.host.lowercase() }

    fun findById(id: String?): CdnNodeDescriptor? =
        id?.trim()?.lowercase()?.let(nodeById::get)

    fun findByHost(host: String?): CdnNodeDescriptor? =
        host?.trim()?.lowercase()?.let(nodeByHost::get)

    fun resolveFallbackHost(geo: InferredNetworkGeo): String = when (geo) {
        InferredNetworkGeo.OVERSEAS -> OVERSEAS_FALLBACK_HOST
        InferredNetworkGeo.MAINLAND, InferredNetworkGeo.UNKNOWN -> MAINLAND_FALLBACK_HOST
    }
}
