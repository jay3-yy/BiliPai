package com.android.purebilibili.core.network

import okhttp3.Call
import okhttp3.Connection
import okhttp3.EventListener
import okhttp3.Handshake
import okhttp3.Protocol
import okhttp3.Response
import java.io.IOException
import java.net.InetAddress
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetSocketAddress
import java.net.Proxy

/** 仅在请求失败时输出连接过程；正常路径不拼接字符串，不记录路径、查询参数、请求头或正文。 */
internal class NetworkFailureEventListener : EventListener() {
    private val startedAt = System.nanoTime()
    private val kinds = ByteArray(MAX_EVENTS)
    private val elapsedMs = LongArray(MAX_EVENTS)
    private val arg1 = arrayOfNulls<Any>(MAX_EVENTS)
    private val arg2 = IntArray(MAX_EVENTS)
    private val arg3 = arrayOfNulls<Any>(MAX_EVENTS)
    private var count = 0

    // 快速连接回退可能同时尝试多个地址，各线程共用同一请求的监听器；
    // 仅存储原始引用与基本类型，避免成功请求分配大量中间字符串。
    @Synchronized
    private fun record(
        kind: Byte,
        first: Any? = null,
        second: Int = 0,
        third: Any? = null,
    ) {
        val index = count
        if (index >= MAX_EVENTS) return
        kinds[index] = kind
        elapsedMs[index] = (System.nanoTime() - startedAt) / 1_000_000L
        arg1[index] = first
        arg2[index] = second
        arg3[index] = third
        count = index + 1
    }

    override fun dnsStart(call: Call, domainName: String) =
        record(KIND_DNS_START, first = domainName)

    override fun dnsEnd(call: Call, domainName: String, inetAddressList: List<InetAddress>) =
        record(KIND_DNS_END, first = domainName, second = inetAddressList.size)

    override fun connectStart(call: Call, inetSocketAddress: InetSocketAddress, proxy: Proxy) {
        call.request().tag(PlaybackTransportTrace::class.java)?.onRoute(
            proxy.type().name, null, inetSocketAddress.address.playbackAddressFamily(),
        )
        record(KIND_CONNECT_START, first = inetSocketAddress, third = proxy.type())
    }

    override fun secureConnectStart(call: Call) = record(KIND_TLS_START)

    override fun secureConnectEnd(call: Call, handshake: Handshake?) = record(KIND_TLS_END)

    override fun connectFailed(
        call: Call,
        inetSocketAddress: InetSocketAddress,
        proxy: Proxy,
        protocol: Protocol?,
        ioe: IOException,
    ) = record(KIND_CONNECT_FAILED, first = inetSocketAddress, third = ioe.javaClass.simpleName)

    override fun connectionAcquired(call: Call, connection: Connection) {
        call.request().tag(PlaybackTransportTrace::class.java)?.onRoute(
            connection.route().proxy.type().name, connection.protocol().toString(),
            connection.route().socketAddress.address.playbackAddressFamily(),
        )
        record(KIND_CONNECTION_ACQUIRED, first = connection.protocol())
    }

    override fun requestHeadersEnd(call: Call, request: okhttp3.Request) =
        record(KIND_REQUEST_HEADERS_END)

    override fun responseHeadersEnd(call: Call, response: Response) {
        call.request().tag(PlaybackTransportTrace::class.java)?.onResponse(
            response.request.url.host, response.protocol.toString(), response.code,
        )
        record(KIND_RESPONSE_HEADERS_END, second = response.code)
    }

    override fun responseBodyStart(call: Call) = record(KIND_RESPONSE_BODY_START)

    override fun callFailed(call: Call, ioe: IOException) {
        if (!shouldReportNetworkFailure(call.isCanceled(), ioe)) return
        record(KIND_CALL_FAILED, first = ioe.javaClass.simpleName)
        val trace = synchronized(this) { formatTraceLocked() }
        CoreDataLog.w("NetworkFailure", "host=${call.request().url.host}; $trace")
    }

    private fun formatTraceLocked(): String {
        if (count == 0) return ""
        val sb = StringBuilder(count * 24)
        for (i in 0 until count) {
            if (i > 0) sb.append("; ")
            sb.append(elapsedMs[i]).append("ms ")
            when (kinds[i]) {
                KIND_DNS_START -> sb.append("dnsStart ").append(arg1[i])
                KIND_DNS_END -> sb.append("dnsEnd ").append(arg1[i]).append(" addresses=").append(arg2[i])
                KIND_CONNECT_START -> {
                    val addr = arg1[i] as? InetSocketAddress
                    sb.append("connectStart ")
                        .append(addr?.address?.hostAddress)
                        .append(':')
                        .append(addr?.port ?: 0)
                        .append(" proxy=")
                        .append(arg3[i])
                }
                KIND_TLS_START -> sb.append("tlsStart")
                KIND_TLS_END -> sb.append("tlsEnd")
                KIND_CONNECT_FAILED -> {
                    val addr = arg1[i] as? InetSocketAddress
                    sb.append("connectFailed ")
                        .append(addr?.address?.hostAddress)
                        .append(' ')
                        .append(arg3[i])
                }
                KIND_CONNECTION_ACQUIRED -> sb.append("connectionAcquired ").append(arg1[i])
                KIND_REQUEST_HEADERS_END -> sb.append("requestHeadersEnd")
                KIND_RESPONSE_HEADERS_END -> sb.append("responseHeadersEnd status=").append(arg2[i])
                KIND_RESPONSE_BODY_START -> sb.append("responseBodyStart")
                KIND_CALL_FAILED -> sb.append("callFailed ").append(arg1[i])
            }
        }
        return sb.toString()
    }

    private companion object {
        const val MAX_EVENTS = 32
        const val KIND_DNS_START: Byte = 1
        const val KIND_DNS_END: Byte = 2
        const val KIND_CONNECT_START: Byte = 3
        const val KIND_TLS_START: Byte = 4
        const val KIND_TLS_END: Byte = 5
        const val KIND_CONNECT_FAILED: Byte = 6
        const val KIND_CONNECTION_ACQUIRED: Byte = 7
        const val KIND_REQUEST_HEADERS_END: Byte = 8
        const val KIND_RESPONSE_HEADERS_END: Byte = 9
        const val KIND_RESPONSE_BODY_START: Byte = 10
        const val KIND_CALL_FAILED: Byte = 11
    }
}

private fun InetAddress?.playbackAddressFamily(): String? = when (this) {
    is Inet4Address -> "IPv4"
    is Inet6Address -> "IPv6"
    else -> null
}
