package com.android.purebilibili.core.network

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import okio.BufferedSource
import retrofit2.Retrofit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class StreamingKotlinxJsonConverterFactoryTest {
    @Serializable
    private data class Payload(val code: Int, val title: String, val tags: List<String> = emptyList())

    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }
    private val mediaType = "application/json".toMediaType()
    private val retrofit = Retrofit.Builder()
        .baseUrl("https://api.bilibili.com/")
        .addConverterFactory(json.asStreamingConverterFactory(mediaType))
        .build()

    @Test
    fun `decodes UTF-8 JSON directly from stream and closes response body`() {
        val raw = """{"code":0,"title":"蓝雪女仆测试🎬","tags":["4K","HDR"],"extra":true}"""
        var closed = false
        val body = object : ResponseBody() {
            private val delegate = raw.toResponseBody("application/json; charset=utf-8".toMediaType())
            override fun contentType() = delegate.contentType()
            override fun contentLength() = delegate.contentLength()
            override fun source(): BufferedSource = delegate.source()
            override fun close() {
                closed = true
                delegate.close()
            }
        }

        val converter = retrofit.responseBodyConverter<Payload>(Payload::class.java, emptyArray())
        val parsed = converter.convert(body)

        assertEquals(Payload(code = 0, title = "蓝雪女仆测试🎬", tags = listOf("4K", "HDR")), parsed)
        assertTrue(closed, "ResponseBody must always be closed after streaming decode")
    }

    @Test
    fun `closes response body when malformed JSON throws`() {
        var closed = false
        val body = object : ResponseBody() {
            private val delegate = "{broken".toResponseBody("application/json".toMediaType())
            override fun contentType() = delegate.contentType()
            override fun contentLength() = delegate.contentLength()
            override fun source(): BufferedSource = delegate.source()
            override fun close() {
                closed = true
                delegate.close()
            }
        }

        val converter = retrofit.responseBodyConverter<Payload>(Payload::class.java, emptyArray())
        assertFailsWith<Exception> { converter.convert(body) }
        assertTrue(closed, "ResponseBody must be closed even on decode failure")
    }

    @Test
    fun `falls back cleanly for non-UTF-8 charset responses`() {
        val raw = """{"code":0,"title":"caf\u00e9","tags":[]}"""
        val bytes = raw.toByteArray(Charsets.ISO_8859_1)
        val body = bytes.toResponseBody("application/json; charset=ISO-8859-1".toMediaType())
        val converter = retrofit.responseBodyConverter<Payload>(Payload::class.java, emptyArray())
        assertEquals(Payload(code = 0, title = "café", tags = emptyList()), converter.convert(body))
    }

    @Test
    fun `encodes request bodies with configured content type`() {
        val converter = retrofit.requestBodyConverter<Payload>(Payload::class.java, emptyArray(), emptyArray())
        val requestBody = converter.convert(Payload(code = 0, title = "ok", tags = listOf("a")))!!
        val buffer = Buffer()
        requestBody.writeTo(buffer)
        assertEquals("""{"code":0,"title":"ok","tags":["a"]}""", buffer.readUtf8())
        assertEquals("application", requestBody.contentType()?.type)
        assertEquals("json", requestBody.contentType()?.subtype)
    }
}
