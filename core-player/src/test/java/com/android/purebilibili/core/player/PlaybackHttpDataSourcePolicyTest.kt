@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.android.purebilibili.core.player

import androidx.media3.common.C
import androidx.media3.datasource.DataSpec
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.io.IOException
import java.io.InterruptedIOException
import java.net.ConnectException
import java.net.ProtocolException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLHandshakeException

class PlaybackHttpDataSourcePolicyTest {
    @Test
    fun `wrapped connection failures qualify but interruption and protocol errors do not`() {
        assertEquals("DNS", cronetOpenFallbackReason(IOException(UnknownHostException())))
        assertEquals("TLS", cronetOpenFallbackReason(IOException(SSLHandshakeException("handshake failed"))))
        assertEquals("timeout", cronetOpenFallbackReason(IOException(SocketTimeoutException())))
        assertEquals("connect", cronetOpenFallbackReason(IOException(ConnectException())))
        assertNull(cronetOpenFallbackReason(IOException(InterruptedIOException().apply {
            initCause(ConnectException())
        })))
        assertNull(cronetOpenFallbackReason(IOException(ProtocolException())))
    }

    @Test
    fun `only a negotiated HTTP3 protocol qualifies for the playback notice`() {
        assertTrue(isNegotiatedHttp3("h3"))
        assertTrue(isNegotiatedHttp3("h3-29"))
        assertFalse(isNegotiatedHttp3("h2"))
        assertFalse(isNegotiatedHttp3("http/1.1"))
        assertFalse(isNegotiatedHttp3("quic/1+spdy/3"))
        assertFalse(isNegotiatedHttp3(""))
        assertFalse(isNegotiatedHttp3(null))
    }

    @Test
    fun `only secure CDN media GETs use the bundled transport`() {
        assertTrue(
            canUsePlaybackHttp3(
                "https", "media.bilivideo.com", DataSpec.HTTP_METHOD_GET, setOf("Range", "Referer"),
            ),
        )
        assertTrue(canUsePlaybackHttp3("https", "media.bilivideo.cn", DataSpec.HTTP_METHOD_GET, emptySet()))
        assertTrue(canUsePlaybackHttp3("https", "media.bilivideo.net", DataSpec.HTTP_METHOD_GET, emptySet()))
        assertTrue(canUsePlaybackHttp3("https", "upos-hz-mirrorakam.akamaized.net", DataSpec.HTTP_METHOD_GET, emptySet()))
        assertFalse(canUsePlaybackHttp3("https", "bilivideo.com.example.org", DataSpec.HTTP_METHOD_GET, emptySet()))
        assertFalse(canUsePlaybackHttp3("https", "api.bilibili.com", DataSpec.HTTP_METHOD_GET, emptySet()))
        assertFalse(canUsePlaybackHttp3("http", "media.bilivideo.com", DataSpec.HTTP_METHOD_GET, emptySet()))
        assertFalse(canUsePlaybackHttp3("https", "media.bilivideo.com", DataSpec.HTTP_METHOD_POST, emptySet()))
    }

    @Test
    fun `credential headers keep requests on the existing OkHttp path`() {
        for (name in listOf("cookie", "Authorization", "Proxy-Authorization", "x-bilipai-force-cookie")) {
            assertFalse(
                canUsePlaybackHttp3("https", "media.bilivideo.com", DataSpec.HTTP_METHOD_GET, setOf(name)),
                name,
            )
        }
    }

    @Test
    fun `end of input before the declared length is a failure, not the end of the resource`() {
        assertThrows<IOException> { playbackEndOfInput(bytesRemaining = 6) }
        assertEquals(C.RESULT_END_OF_INPUT, playbackEndOfInput(bytesRemaining = 0))
        assertEquals(C.RESULT_END_OF_INPUT, playbackEndOfInput(bytesRemaining = C.LENGTH_UNSET.toLong()))
    }
}
