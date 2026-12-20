package com.android.purebilibili.core.network

import okhttp3.Dns
import java.io.IOException
import java.net.InetAddress
import java.net.UnknownHostException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class AppDnsTest {

    @kotlin.test.BeforeTest
    fun setUp() {
        CoreNetworkRuntime.config = CoreNetworkConfig(log = { _, _, _, _ -> })
    }

    @Test
    fun `network switch isolates in-flight lookup and drops stale cache write-back`() {
        var now = 1_000L
        val cache = AppDnsCache(nowMs = { now })
        val oldStarted = CountDownLatch(1)
        val allowOldFinish = CountDownLatch(1)
        val lookupCount = AtomicInteger(0)
        val oldIp = InetAddress.getByAddress("api.bilibili.com", byteArrayOf(10, 0, 0, 1))
        val newIp = InetAddress.getByAddress("api.bilibili.com", byteArrayOf(10, 0, 0, 2))

        val dns = buildCachedAppDns(cache = cache) { _ ->
            when (lookupCount.incrementAndGet()) {
                1 -> {
                    oldStarted.countDown()
                    assertTrue(allowOldFinish.await(2, TimeUnit.SECONDS))
                    listOf(oldIp)
                }
                else -> listOf(newIp)
            }
        }

        val oldResult = AtomicReference<List<InetAddress>>()
        val oldThread = thread(isDaemon = true) {
            oldResult.set(dns.lookup("api.bilibili.com"))
        }

        assertTrue(oldStarted.await(2, TimeUnit.SECONDS))
        // 模拟切网（Wi-Fi / 蜂窝 / VPN）：推进网络代次并清空缓存。
        cache.clear()

        // 新代次请求必须发起独立解析，不能复用到旧在途解析。
        val freshAfterSwitch = dns.lookup("api.bilibili.com")
        assertEquals(listOf(newIp), freshAfterSwitch)
        assertEquals(2, lookupCount.get())

        // 放行旧网络在途解析完成：不得把 oldIp 写回新代次缓存。
        allowOldFinish.countDown()
        oldThread.join(2_000)
        assertEquals(listOf(oldIp), oldResult.get())

        // 再次查询必须仍命中新代次缓存 newIp，且不会再次触发系统解析。
        now += 1_000L
        assertEquals(listOf(newIp), dns.lookup("api.bilibili.com"))
        assertEquals(2, lookupCount.get())
    }

    @Test
    fun `network dns signature reflects dns servers private dns toggle and server name`() {
        val plain = buildNetworkDnsSignature(
            dnsServerAddresses = listOf("1.1.1.1", "8.8.8.8"),
            isPrivateDnsActive = false,
            privateDnsServerName = null,
        )
        val privateOpportunistic = buildNetworkDnsSignature(
            dnsServerAddresses = listOf("1.1.1.1", "8.8.8.8"),
            isPrivateDnsActive = true,
            privateDnsServerName = null,
        )
        val privateStrictGoogle = buildNetworkDnsSignature(
            dnsServerAddresses = listOf("1.1.1.1", "8.8.8.8"),
            isPrivateDnsActive = true,
            privateDnsServerName = "dns.google",
        )
        val privateStrictCloudflare = buildNetworkDnsSignature(
            dnsServerAddresses = listOf("1.1.1.1", "8.8.8.8"),
            isPrivateDnsActive = true,
            privateDnsServerName = "one.one.one.one",
        )

        assertNotEquals(plain, privateOpportunistic)
        assertNotEquals(privateOpportunistic, privateStrictGoogle)
        assertNotEquals(privateStrictGoogle, privateStrictCloudflare)
    }

    @Test
    fun `first available network and reconnect always invalidate dns`() {
        val tracker = NetworkDnsInvalidationTracker()
        assertTrue(tracker.onAvailable("net-wifi-1"))
        assertFalse(tracker.onAvailable("net-wifi-1"))
        assertTrue(tracker.onLost("net-wifi-1"))
        assertTrue(tracker.onAvailable("net-wifi-1"))
        assertTrue(tracker.onAvailable("net-cell-2"))
    }

    @Test
    fun `only the current default network can update the dns baseline`() {
        val tracker = NetworkDnsInvalidationTracker()
        val plain = buildNetworkDnsSignature(listOf("1.1.1.1"), isPrivateDnsActive = false, privateDnsServerName = null)
        val privateDns = buildNetworkDnsSignature(listOf("1.1.1.1"), isPrivateDnsActive = true, privateDnsServerName = "dns.google")

        assertTrue(tracker.onAvailable("net-wifi-1"))
        assertTrue(tracker.onAvailable("net-cell-2"))
        assertFalse(tracker.onLost("net-wifi-1"))
        assertFalse(tracker.onLinkPropertiesChanged("net-wifi-1", privateDns))
        assertFalse(tracker.onLinkPropertiesChanged("net-cell-2", plain))
        assertTrue(tracker.onLinkPropertiesChanged("net-cell-2", privateDns))
    }

    @Test
    fun `switching app dns falls back on metadata dns failure and resets after network generation changes`() {
        val generation = AtomicLong(1L)
        val primaryCalls = AtomicInteger(0)
        val fallbackCalls = AtomicInteger(0)
        val primaryIp = InetAddress.getByAddress("api.bilibili.com", byteArrayOf(10, 0, 1, 1))
        val fallbackIp = InetAddress.getByAddress("api.bilibili.com", byteArrayOf(10, 0, 1, 2))
        var primaryShouldFail = true

        val systemMetadataDns = Dns { hostname ->
            primaryCalls.incrementAndGet()
            if (primaryShouldFail) throw UnknownHostException("ETIMEDOUT for $hostname")
            listOf(primaryIp)
        }
        val cachedAppDns = Dns {
            fallbackCalls.incrementAndGet()
            listOf(fallbackIp)
        }
        val dns = buildSwitchingAppDns(
            useSystemMetadataDns = { true },
            systemMetadataDns = systemMetadataDns,
            cachedAppDns = cachedAppDns,
            currentGeneration = { generation.get() },
        )

        // 首次 AndroidDns 失败，自动回退到 cachedAppDns 并熔断当前网络代次。
        assertEquals(listOf(fallbackIp), dns.lookup("api.bilibili.com"))
        assertEquals(1, primaryCalls.get())
        assertEquals(1, fallbackCalls.get())

        // 同网络代次内再次解析应直接走 cachedAppDns，不再卡在 AndroidDns。
        assertEquals(listOf(fallbackIp), dns.lookup("upos-sz-mirrorcos.bilivideo.com"))
        assertEquals(1, primaryCalls.get())
        assertEquals(2, fallbackCalls.get())

        // 切网推进代次后，应自动解除熔断并恢复优先尝试 AndroidDns。
        primaryShouldFail = false
        generation.incrementAndGet()
        assertEquals(listOf(primaryIp), dns.lookup("api.bilibili.com"))
        assertEquals(2, primaryCalls.get())
        assertEquals(2, fallbackCalls.get())
    }

    @Test
    fun `switching app dns newCall falls back when AndroidDns fails with timeout`() {
        val generation = AtomicLong(10L)
        val primaryCalls = AtomicInteger(0)
        val fallbackCalls = AtomicInteger(0)
        val fallbackIp = InetAddress.getByAddress("api.bilibili.com", byteArrayOf(10, 0, 2, 2))

        val failingMetadataDns = object : Dns {
            override fun lookup(hostname: String): List<InetAddress> {
                throw UnknownHostException("ETIMEDOUT")
            }

            override fun newCall(request: Dns.Request): Dns.Call = object : Dns.Call {
                override val request: Dns.Request = request
                private var canceled = false
                override fun enqueue(callback: Dns.Callback) {
                    primaryCalls.incrementAndGet()
                    callback.onFailure(this, UnknownHostException("resNetworkResult failed: ETIMEDOUT"))
                }
                override fun cancel() { canceled = true }
                override fun isCanceled(): Boolean = canceled
            }
        }
        val cachedAppDns = object : Dns {
            override fun lookup(hostname: String): List<InetAddress> = listOf(fallbackIp)
            override fun newCall(request: Dns.Request): Dns.Call = object : Dns.Call {
                override val request: Dns.Request = request
                private var canceled = false
                override fun enqueue(callback: Dns.Callback) {
                    fallbackCalls.incrementAndGet()
                    callback.onRecords(this, true, listOf(Dns.Record.IpAddress(request.hostname, fallbackIp)))
                }
                override fun cancel() { canceled = true }
                override fun isCanceled(): Boolean = canceled
            }
        }

        val dns = buildSwitchingAppDns(
            useSystemMetadataDns = { true },
            systemMetadataDns = failingMetadataDns,
            cachedAppDns = cachedAppDns,
            currentGeneration = { generation.get() },
        )

        val resolved = mutableListOf<Dns.Record>()
        val failed = AtomicReference<IOException?>(null)
        dns.newCall(Dns.Request("api.bilibili.com")).enqueue(object : Dns.Callback {
            override fun onRecords(call: Dns.Call, last: Boolean, records: List<Dns.Record>) {
                resolved.addAll(records)
            }
            override fun onFailure(call: Dns.Call, e: IOException) {
                failed.set(e)
            }
        })

        assertEquals(null, failed.get())
        assertEquals(listOf<Dns.Record>(Dns.Record.IpAddress("api.bilibili.com", fallbackIp)), resolved)
        assertEquals(1, primaryCalls.get())
        assertEquals(1, fallbackCalls.get())

        // 同代次第二次 newCall 直接走 cachedAppDns。
        resolved.clear()
        dns.newCall(Dns.Request("upos-sz-mirrorcos.bilivideo.com")).enqueue(object : Dns.Callback {
            override fun onRecords(call: Dns.Call, last: Boolean, records: List<Dns.Record>) {
                resolved.addAll(records)
            }
            override fun onFailure(call: Dns.Call, e: IOException) {
                failed.set(e)
            }
        })
        assertEquals(1, primaryCalls.get())
        assertEquals(2, fallbackCalls.get())
        assertEquals(1, resolved.size)
    }
}
