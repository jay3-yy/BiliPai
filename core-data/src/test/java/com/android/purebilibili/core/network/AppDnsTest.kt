package com.android.purebilibili.core.network

import okhttp3.Dns
import okio.ByteString.Companion.encodeUtf8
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

    @Test
    fun `optional metadata timeout completes with received ip ignores late failure and trips current generation`() {
        val generation = AtomicLong(20L)
        val primaryCalls = AtomicInteger(0)
        val fallbackCalls = AtomicInteger(0)
        val primaryCanceled = AtomicInteger(0)
        val scheduledTasks = mutableListOf<Pair<Long, Runnable>>()
        val primaryIp = InetAddress.getByAddress("upos-sz-mirrorali.bilivideo.com", byteArrayOf(10, 0, 3, 1))
        val fallbackIp = InetAddress.getByAddress("upos-sz-mirrorcos.bilivideo.com", byteArrayOf(10, 0, 3, 2))
        var capturedPrimaryCallback: Dns.Callback? = null
        var capturedPrimaryCall: Dns.Call? = null

        val slowMetadataDns = object : Dns {
            override fun lookup(hostname: String): List<InetAddress> = listOf(primaryIp)
            override fun newCall(request: Dns.Request): Dns.Call = object : Dns.Call {
                override val request: Dns.Request = request
                private var canceled = false
                override fun enqueue(callback: Dns.Callback) {
                    primaryCalls.incrementAndGet()
                    capturedPrimaryCallback = callback
                    capturedPrimaryCall = this
                    // IP 立即到达（last=false），HTTPS 元数据子查询一直挂起。
                    callback.onRecords(this, false, listOf(Dns.Record.IpAddress(request.hostname, primaryIp)))
                }
                override fun cancel() {
                    if (!canceled) {
                        canceled = true
                        primaryCanceled.incrementAndGet()
                    }
                }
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
            systemMetadataDns = slowMetadataDns,
            cachedAppDns = cachedAppDns,
            currentGeneration = { generation.get() },
            optionalMetadataTimeoutMs = 600L,
            scheduleMetadataTimeout = { delayMs, task ->
                val canceledFlag = AtomicInteger(0)
                scheduledTasks += delayMs to Runnable {
                    if (canceledFlag.get() == 0) task.run()
                }
                val cancel: () -> Unit = { canceledFlag.set(1) }
                cancel
            },
        )

        val resolved = mutableListOf<Dns.Record>()
        val terminalEvents = AtomicInteger(0)
        val failureEvents = AtomicInteger(0)
        dns.newCall(Dns.Request("upos-sz-mirrorali.bilivideo.com")).enqueue(object : Dns.Callback {
            override fun onRecords(call: Dns.Call, last: Boolean, records: List<Dns.Record>) {
                resolved.addAll(records)
                if (last) terminalEvents.incrementAndGet()
            }
            override fun onFailure(call: Dns.Call, e: IOException) {
                failureEvents.incrementAndGet()
            }
        })

        // 刚收到 IP 时尚未结束，并已挂上 600ms 元数据超时任务。
        assertEquals(listOf<Dns.Record>(Dns.Record.IpAddress("upos-sz-mirrorali.bilivideo.com", primaryIp)), resolved)
        assertEquals(0, terminalEvents.get())
        assertEquals(1, scheduledTasks.size)
        assertEquals(600L, scheduledTasks.single().first)

        // 触发可选元数据超时：应立即以 last=true 结束、取消 primary，且不调用 fallback。
        scheduledTasks.single().second.run()
        assertEquals(1, terminalEvents.get())
        assertEquals(0, failureEvents.get())
        assertEquals(1, primaryCanceled.get())
        assertEquals(0, fallbackCalls.get())

        // 模拟 5 秒后 TYPE_HTTPS 迟到失败或迟到记录：不得重复完成或触发 onFailure。
        capturedPrimaryCallback!!.onFailure(capturedPrimaryCall!!, UnknownHostException("resNetworkResult failed: ETIMEDOUT"))
        capturedPrimaryCallback.onRecords(capturedPrimaryCall, true, emptyList())
        assertEquals(1, terminalEvents.get())
        assertEquals(0, failureEvents.get())
        assertEquals(0, fallbackCalls.get())

        // 同网络代次下后续请求应直接走 cachedAppDns。
        resolved.clear()
        dns.newCall(Dns.Request("upos-sz-mirrorcos.bilivideo.com")).enqueue(object : Dns.Callback {
            override fun onRecords(call: Dns.Call, last: Boolean, records: List<Dns.Record>) {
                resolved.addAll(records)
            }
            override fun onFailure(call: Dns.Call, e: IOException) {
                failureEvents.incrementAndGet()
            }
        })
        assertEquals(1, primaryCalls.get())
        assertEquals(1, fallbackCalls.get())
        assertEquals(listOf<Dns.Record>(Dns.Record.IpAddress("upos-sz-mirrorcos.bilivideo.com", fallbackIp)), resolved)

        // 切网推进代次后恢复尝试 systemMetadataDns。
        generation.incrementAndGet()
        dns.newCall(Dns.Request("upos-sz-mirrorali.bilivideo.com")).enqueue(object : Dns.Callback {
            override fun onRecords(call: Dns.Call, last: Boolean, records: List<Dns.Record>) = Unit
            override fun onFailure(call: Dns.Call, e: IOException) = Unit
        })
        assertEquals(2, primaryCalls.get())
    }

    @Test
    fun `timely service metadata is preserved cancels timeout and does not trip generation`() {
        val generation = AtomicLong(30L)
        val primaryCalls = AtomicInteger(0)
        val fallbackCalls = AtomicInteger(0)
        val timeoutCanceled = AtomicInteger(0)
        val scheduledTasks = mutableListOf<Runnable>()
        val ip = InetAddress.getByAddress("api.bilibili.com", byteArrayOf(10, 0, 4, 1))
        val metadata = Dns.Record.ServiceMetadata(
            hostname = "api.bilibili.com",
            echConfigList = "ech-config".encodeUtf8(),
        )
        var capturedCallback: Dns.Callback? = null
        var capturedCall: Dns.Call? = null

        val healthyMetadataDns = object : Dns {
            override fun lookup(hostname: String): List<InetAddress> = listOf(ip)
            override fun newCall(request: Dns.Request): Dns.Call = object : Dns.Call {
                override val request: Dns.Request = request
                override fun enqueue(callback: Dns.Callback) {
                    primaryCalls.incrementAndGet()
                    capturedCallback = callback
                    capturedCall = this
                    callback.onRecords(this, false, listOf(Dns.Record.IpAddress(request.hostname, ip)))
                }
                override fun cancel() = Unit
                override fun isCanceled(): Boolean = false
            }
        }
        val cachedAppDns = Dns {
            fallbackCalls.incrementAndGet()
            listOf(ip)
        }

        val dns = buildSwitchingAppDns(
            useSystemMetadataDns = { true },
            systemMetadataDns = healthyMetadataDns,
            cachedAppDns = cachedAppDns,
            currentGeneration = { generation.get() },
            optionalMetadataTimeoutMs = 600L,
            scheduleMetadataTimeout = { _, task ->
                scheduledTasks += task
                val cancel: () -> Unit = { timeoutCanceled.incrementAndGet() }
                cancel
            },
        )

        val resolved = mutableListOf<Dns.Record>()
        val terminalEvents = AtomicInteger(0)
        dns.newCall(Dns.Request("api.bilibili.com")).enqueue(object : Dns.Callback {
            override fun onRecords(call: Dns.Call, last: Boolean, records: List<Dns.Record>) {
                resolved.addAll(records)
                if (last) terminalEvents.incrementAndGet()
            }
            override fun onFailure(call: Dns.Call, e: IOException) = Unit
        })

        // 元数据在超时前正常到达。
        capturedCallback!!.onRecords(capturedCall!!, true, listOf(metadata))
        assertEquals(listOf<Dns.Record>(Dns.Record.IpAddress("api.bilibili.com", ip), metadata), resolved)
        assertEquals(1, terminalEvents.get())
        assertEquals(1, timeoutCanceled.get())

        // 即使旧定时回调在竞态下运行，也不得重复完成或熔断当前网络代次。
        scheduledTasks.single().run()
        assertEquals(1, terminalEvents.get())

        dns.newCall(Dns.Request("api.bilibili.com")).enqueue(object : Dns.Callback {
            override fun onRecords(call: Dns.Call, last: Boolean, records: List<Dns.Record>) = Unit
            override fun onFailure(call: Dns.Call, e: IOException) = Unit
        })
        assertEquals(2, primaryCalls.get())
        assertEquals(0, fallbackCalls.get())
    }

    @Test
    fun `caller cancel before metadata timeout does not retry fallback or trip generation`() {
        val generation = AtomicLong(40L)
        val primaryCalls = AtomicInteger(0)
        val fallbackCalls = AtomicInteger(0)
        val timeoutCanceled = AtomicInteger(0)
        val scheduledTasks = mutableListOf<Runnable>()
        val ip = InetAddress.getByAddress("api.bilibili.com", byteArrayOf(10, 0, 5, 1))
        var capturedCallback: Dns.Callback? = null
        var capturedCall: Dns.Call? = null

        val slowMetadataDns = object : Dns {
            override fun lookup(hostname: String): List<InetAddress> = listOf(ip)
            override fun newCall(request: Dns.Request): Dns.Call = object : Dns.Call {
                override val request: Dns.Request = request
                private var canceled = false
                override fun enqueue(callback: Dns.Callback) {
                    primaryCalls.incrementAndGet()
                    capturedCallback = callback
                    capturedCall = this
                    callback.onRecords(this, false, listOf(Dns.Record.IpAddress(request.hostname, ip)))
                }
                override fun cancel() { canceled = true }
                override fun isCanceled(): Boolean = canceled
            }
        }
        val cachedAppDns = Dns {
            fallbackCalls.incrementAndGet()
            listOf(ip)
        }

        val dns = buildSwitchingAppDns(
            useSystemMetadataDns = { true },
            systemMetadataDns = slowMetadataDns,
            cachedAppDns = cachedAppDns,
            currentGeneration = { generation.get() },
            optionalMetadataTimeoutMs = 600L,
            scheduleMetadataTimeout = { _, task ->
                scheduledTasks += task
                val cancel: () -> Unit = { timeoutCanceled.incrementAndGet() }
                cancel
            },
        )

        val terminalRecords = AtomicInteger(0)
        val failureEvents = AtomicInteger(0)
        val call = dns.newCall(Dns.Request("api.bilibili.com"))
        call.enqueue(object : Dns.Callback {
            override fun onRecords(call: Dns.Call, last: Boolean, records: List<Dns.Record>) {
                if (last) terminalRecords.incrementAndGet()
            }
            override fun onFailure(call: Dns.Call, e: IOException) {
                failureEvents.incrementAndGet()
            }
        })

        call.cancel()
        assertEquals(1, timeoutCanceled.get())
        assertTrue(capturedCall!!.isCanceled())

        // 超时任务和迟到 onFailure 都不得触发 fallback 或熔断。
        scheduledTasks.single().run()
        capturedCallback!!.onFailure(capturedCall, IOException("Canceled"))
        assertEquals(0, terminalRecords.get())
        assertEquals(1, failureEvents.get())
        assertEquals(0, fallbackCalls.get())

        dns.newCall(Dns.Request("api.bilibili.com")).enqueue(object : Dns.Callback {
            override fun onRecords(call: Dns.Call, last: Boolean, records: List<Dns.Record>) = Unit
            override fun onFailure(call: Dns.Call, e: IOException) = Unit
        })
        assertEquals(2, primaryCalls.get())
        assertEquals(0, fallbackCalls.get())
    }

    @Test
    fun `required ech domain is not degraded by optional metadata timeout or tripped generation`() {
        val generation = AtomicLong(50L)
        val primaryHosts = mutableListOf<String>()
        val fallbackHosts = mutableListOf<String>()
        val scheduledTasks = mutableListOf<Runnable>()
        val normalIp = InetAddress.getByAddress("normal.example.com", byteArrayOf(10, 0, 6, 1))
        val strictIp = InetAddress.getByAddress("strict.example.com", byteArrayOf(10, 0, 6, 2))
        val strictMetadata = Dns.Record.ServiceMetadata(
            hostname = "strict.example.com",
            echConfigList = "strict-ech".encodeUtf8(),
        )
        var strictCallback: Dns.Callback? = null
        var strictCall: Dns.Call? = null

        val metadataDns = object : Dns {
            override fun lookup(hostname: String): List<InetAddress> = listOf(normalIp)
            override fun newCall(request: Dns.Request): Dns.Call = object : Dns.Call {
                override val request: Dns.Request = request
                override fun enqueue(callback: Dns.Callback) {
                    primaryHosts += request.hostname
                    val ip = if (request.hostname == "strict.example.com") strictIp else normalIp
                    if (request.hostname == "strict.example.com") {
                        strictCallback = callback
                        strictCall = this
                    }
                    callback.onRecords(this, false, listOf(Dns.Record.IpAddress(request.hostname, ip)))
                }
                override fun cancel() = Unit
                override fun isCanceled(): Boolean = false
            }
        }
        val cachedAppDns = object : Dns {
            override fun lookup(hostname: String): List<InetAddress> = listOf(normalIp)
            override fun newCall(request: Dns.Request): Dns.Call = object : Dns.Call {
                override val request: Dns.Request = request
                override fun enqueue(callback: Dns.Callback) {
                    fallbackHosts += request.hostname
                    callback.onRecords(this, true, listOf(Dns.Record.IpAddress(request.hostname, normalIp)))
                }
                override fun cancel() = Unit
                override fun isCanceled(): Boolean = false
            }
        }

        val dns = buildSwitchingAppDns(
            useSystemMetadataDns = { true },
            systemMetadataDns = metadataDns,
            cachedAppDns = cachedAppDns,
            currentGeneration = { generation.get() },
            isMetadataRequired = { it == "strict.example.com" },
            optionalMetadataTimeoutMs = 600L,
            scheduleMetadataTimeout = { _, task ->
                scheduledTasks += task
                val cancel: () -> Unit = {}
                cancel
            },
        )

        // 先让普通域名触发可选元数据超时，熔断当前网络代次。
        dns.newCall(Dns.Request("normal.example.com")).enqueue(object : Dns.Callback {
            override fun onRecords(call: Dns.Call, last: Boolean, records: List<Dns.Record>) = Unit
            override fun onFailure(call: Dns.Call, e: IOException) = Unit
        })
        assertEquals(1, scheduledTasks.size)
        scheduledTasks.single().run()

        // 即使当前网络代次已熔断，强制 ECH 域名仍必须走 systemMetadataDns，且不挂可选超时任务。
        val strictRecords = mutableListOf<Dns.Record>()
        val strictCompleted = AtomicInteger(0)
        dns.newCall(Dns.Request("strict.example.com")).enqueue(object : Dns.Callback {
            override fun onRecords(call: Dns.Call, last: Boolean, records: List<Dns.Record>) {
                strictRecords.addAll(records)
                if (last) strictCompleted.incrementAndGet()
            }
            override fun onFailure(call: Dns.Call, e: IOException) = Unit
        })
        assertEquals(listOf("normal.example.com", "strict.example.com"), primaryHosts)
        assertTrue(fallbackHosts.isEmpty())
        assertEquals(1, scheduledTasks.size)
        assertEquals(0, strictCompleted.get())

        // 等待强制 ECH 域名的 HTTPS 记录到达后才正常结束。
        strictCallback!!.onRecords(strictCall!!, true, listOf(strictMetadata))
        assertEquals(1, strictCompleted.get())
        assertEquals(
            listOf<Dns.Record>(Dns.Record.IpAddress("strict.example.com", strictIp), strictMetadata),
            strictRecords,
        )
    }
}
