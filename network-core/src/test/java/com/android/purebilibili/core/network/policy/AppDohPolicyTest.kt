package com.android.purebilibili.core.network.policy

import java.io.ByteArrayOutputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AppDohPolicyTest {
    @Test
    fun `validateDohEndpoint requires https and rejects loopback or credentials`() {
        assertTrue(validateDohEndpoint("https://cloudflare-dns.com/dns-query").isSuccess)
        assertTrue(validateDohEndpoint("http://cloudflare-dns.com/dns-query").isFailure)
        assertTrue(validateDohEndpoint("https://localhost/dns-query").isFailure)
        assertTrue(validateDohEndpoint("https://127.0.0.2/dns-query").isFailure)
        assertTrue(validateDohEndpoint("https://[::1]/dns-query").isFailure)
        assertTrue(validateDohEndpoint("https://user:pass@dns.google/dns-query").isFailure)
        assertTrue(validateDohEndpoint("   ").isFailure)
    }

    @Test
    fun `shouldBypassDohForHost bypasses ip literals, doh host itself, and proxied domains`() {
        val doh = AppDohSettings(provider = AppDohProvider.CLOUDFLARE)
        val splitProxy = AppHttpProxySettings(
            enabled = true,
            host = "proxy.corp.example",
            portText = "7890",
            routeMode = ProxyRouteMode.SPLIT,
            proxiedDomains = listOf("api.bilibili.com"),
        )
        val globalDirectMediaProxy = AppHttpProxySettings(
            enabled = true,
            host = "127.0.0.1",
            portText = "7890",
            routeMode = ProxyRouteMode.GLOBAL,
            proxyMediaEnabled = false,
        )

        assertTrue(shouldBypassDohForHost("1.1.1.1", doh, AppHttpProxySettings()))
        assertTrue(shouldBypassDohForHost("cloudflare-dns.com", doh, AppHttpProxySettings()))
        assertTrue(shouldBypassDohForHost("printer.local", doh, AppHttpProxySettings()))
        assertTrue(shouldBypassDohForHost("proxy.corp.example", doh, splitProxy))
        assertTrue(shouldBypassDohForHost("api.bilibili.com", doh, splitProxy, isPlaybackMedia = false))
        assertFalse(shouldBypassDohForHost("upos-sz-mirroraliov.bilivideo.com", doh, splitProxy, isPlaybackMedia = true))
        // GLOBAL 代理下默认媒体直连：API 绕过 DoH 走代理，直连媒体仍享受 DoH
        assertTrue(shouldBypassDohForHost("api.bilibili.com", doh, globalDirectMediaProxy, isPlaybackMedia = false))
        assertFalse(shouldBypassDohForHost("upos-sz-mirroraliov.bilivideo.com", doh, globalDirectMediaProxy, isPlaybackMedia = true))
    }

    @Test
    fun `encodeDnsWireQuery and decodeDnsWireResponse round-trip compressed A and AAAA answers`() {
        val query = encodeDnsWireQuery("api.bilibili.com", DNS_RECORD_TYPE_A)
        assertTrue(query.size > 16)
        assertEquals(0x01, query[2].toInt() and 0xFF) // RD=1
        assertEquals(0x01, query[5].toInt() and 0xFF) // QDCOUNT=1

        // 构造带压缩指针 (0xC0 0x0C) 的标准 RFC 1035 响应，含 1 条 A 记录 (TTL=120) 与 1 条 AAAA 记录 (TTL=60)
        val out = ByteArrayOutputStream()
        // Header: ID=0, Flags=0x8180 (NOERROR), QD=1, AN=2, NS=0, AR=0
        out.write(byteArrayOf(0x00, 0x00, 0x81.toByte(), 0x80.toByte(), 0x00, 0x01, 0x00, 0x02, 0x00, 0x00, 0x00, 0x00))
        // Question copied from query after 12-byte header
        out.write(query, 12, query.size - 12)
        // Answer 1: pointer 0xC00C, TYPE=A (1), CLASS=IN (1), TTL=120, RDLENGTH=4, 1.2.3.4
        out.write(byteArrayOf(0xC0.toByte(), 0x0C, 0x00, 0x01, 0x00, 0x01, 0x00, 0x00, 0x00, 120, 0x00, 0x04, 1, 2, 3, 4))
        // Answer 2: pointer 0xC00C, TYPE=AAAA (28), CLASS=IN (1), TTL=60, RDLENGTH=16, 2001:db8::1
        out.write(byteArrayOf(0xC0.toByte(), 0x0C, 0x00, 28, 0x00, 0x01, 0x00, 0x00, 0x00, 60, 0x00, 16))
        out.write(byteArrayOf(0x20, 0x01, 0x0d, 0xb8.toByte(), 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1))

        val decoded = decodeDnsWireResponse(out.toByteArray())
        assertNotNull(decoded)
        assertEquals(2, decoded.addresses.size)
        assertEquals(listOf<Byte>(1, 2, 3, 4), decoded.addresses[0].toList())
        assertEquals(16, decoded.addresses[1].size)
        assertEquals(60, decoded.minTtlSeconds)

        // NXDOMAIN (rcode = 3) 返回 null
        val nxdomain = out.toByteArray().also { it[3] = 0x83.toByte() }
        assertNull(decodeDnsWireResponse(nxdomain))
    }
}
