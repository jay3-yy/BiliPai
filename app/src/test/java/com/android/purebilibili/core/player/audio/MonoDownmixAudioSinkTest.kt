package com.android.purebilibili.core.player.audio

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.audio.AudioSink
import java.lang.reflect.Proxy
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

@OptIn(UnstableApi::class)
class MonoDownmixAudioSinkTest {
    @Test
    fun togglingMonoWaitsUntilDelegateConsumesCurrentBuffer() {
        var monoEnabled = false
        var pending: ByteBuffer? = null
        val delegate = Proxy.newProxyInstance(
            AudioSink::class.java.classLoader,
            arrayOf(AudioSink::class.java),
        ) { _, method, args ->
            when (method.name) {
                "configure" -> null
                "handleBuffer" -> {
                    val output = args[0] as ByteBuffer
                    val previouslySubmitted = pending
                    if (previouslySubmitted == null) {
                        pending = output
                        output.position(output.position() + 4)
                        false
                    } else {
                        assertSame(previouslySubmitted, output)
                        output.position(output.limit())
                        pending = null
                        true
                    }
                }
                else -> error("Unexpected call: ${method.name}")
            }
        } as AudioSink

        val sink = MonoDownmixAudioSink(delegate) { monoEnabled }
        sink.configure(AudioSink.AudioSinkConfig.Builder(Format.Builder()
            .setSampleMimeType(MimeTypes.AUDIO_RAW)
            .setSampleRate(48_000)
            .setChannelCount(2)
            .setPcmEncoding(C.ENCODING_PCM_16BIT)
            .build()).build())

        val stereo = stereoBuffer()
        assertFalse(sink.handleBuffer(stereo, 0L, 1))
        assertSame(stereo, pending)
        monoEnabled = true
        assertTrue(sink.handleBuffer(stereo, 0L, 1))

        val source = stereoBuffer()
        assertFalse(sink.handleBuffer(source, 100L, 1))
        assertEquals(4, source.position())
        assertEquals(1000.toShort(), checkNotNull(pending).getShort(0))
        assertEquals(1000.toShort(), checkNotNull(pending).getShort(2))
        monoEnabled = false
        assertTrue(sink.handleBuffer(source, 100L, 1))
        assertEquals(source.limit(), source.position())
    }

    @Test
    fun downmixesMultiChannelPcm16AndFloatToMono() {
        var captured: ByteBuffer? = null
        val delegate = Proxy.newProxyInstance(
            AudioSink::class.java.classLoader,
            arrayOf(AudioSink::class.java),
        ) { _, method, args ->
            when (method.name) {
                "configure" -> null
                "handleBuffer" -> {
                    val out = args[0] as ByteBuffer
                    val copy = ByteBuffer.allocate(out.remaining()).order(ByteOrder.nativeOrder())
                    copy.put(out.slice())
                    copy.flip()
                    captured = copy
                    out.position(out.limit())
                    true
                }
                else -> error("Unexpected call: ${method.name}")
            }
        } as AudioSink

        val sink = MonoDownmixAudioSink(delegate) { true }
        sink.configure(AudioSink.AudioSinkConfig.Builder(Format.Builder()
            .setSampleMimeType(MimeTypes.AUDIO_RAW)
            .setSampleRate(48_000)
            .setChannelCount(6)
            .setPcmEncoding(C.ENCODING_PCM_16BIT)
            .build()).build())

        val surround16 = ByteBuffer.allocateDirect(12).order(ByteOrder.nativeOrder()).apply {
            val samples = shortArrayOf(6000, 0, 0, 0, 0, 0)
            samples.forEachIndexed { idx, s -> putShort(idx * 2, s) }
        }
        assertTrue(sink.handleBuffer(surround16, 10L, 1))
        val out16 = checkNotNull(captured)
        for (ch in 0 until 6) {
            assertEquals(1000.toShort(), out16.getShort(ch * 2))
        }

        sink.configure(AudioSink.AudioSinkConfig.Builder(Format.Builder()
            .setSampleMimeType(MimeTypes.AUDIO_RAW)
            .setSampleRate(48_000)
            .setChannelCount(4)
            .setPcmEncoding(C.ENCODING_PCM_FLOAT)
            .build()).build())
        val quadFloat = ByteBuffer.allocateDirect(16).order(ByteOrder.nativeOrder()).apply {
            putFloat(0, 1.0f)
            putFloat(4, 0.0f)
            putFloat(8, 0.0f)
            putFloat(12, 0.0f)
        }
        assertTrue(sink.handleBuffer(quadFloat, 20L, 1))
        val outFloat = checkNotNull(captured)
        for (ch in 0 until 4) {
            assertEquals(0.25f, outFloat.getFloat(ch * 4), 0.0001f)
        }
    }

    private fun stereoBuffer(): ByteBuffer = ByteBuffer.allocateDirect(8).order(ByteOrder.nativeOrder()).apply {
        putShort(0, 3000)
        putShort(2, -1000)
        putShort(4, 500)
        putShort(6, 500)
    }
}
