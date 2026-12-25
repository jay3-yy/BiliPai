package com.android.purebilibili.core.player

import androidx.media3.exoplayer.mediacodec.MediaCodecInfo
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Test

class VideoDecoderPreferenceTest {
    private data class Decoder(val name: String, val hardware: Boolean = false, val software: Boolean = false)
    private val hardware1 = Decoder("vendor-1", hardware = true)
    private val hardware2 = Decoder("vendor-2", hardware = true)
    private val software1 = Decoder("system-1", software = true)
    private val software2 = Decoder("system-2", software = true)
    private val unknown = Decoder("unknown")

    private fun order(decoders: List<Decoder>, hardware: Boolean) =
        orderVideoDecoders("video/avc", decoders, hardware, { it.hardware }, { it.software })

    @Test fun `software preference retains all hardware fallback candidates and platform order within each type`() {
        assertEquals(
            listOf(software1, software2, unknown, hardware1, hardware2),
            order(listOf(hardware1, software1, unknown, hardware2, software2), hardware = false),
        )
    }

    @Test fun `hardware preference promotes hardware while retaining unknown and software candidates`() {
        assertEquals(
            listOf(hardware2, hardware1, unknown, software2, software1),
            order(listOf(software2, hardware2, unknown, software1, hardware1), hardware = true),
        )
    }

    @Test fun `missing preferred type does not remove available decoders`() {
        assertEquals(listOf(hardware1, hardware2), order(listOf(hardware1, hardware2), hardware = false))
        assertEquals(listOf(software1), order(listOf(software1), hardware = true))
        assertEquals(emptyList<Decoder>(), order(emptyList(), hardware = false))
    }

    @Test fun `audio selection returns the platform list without classifying or reordering`() {
        val audio = listOf(software1, hardware1)
        val result = orderVideoDecoders("audio/eac3", audio, true,
            { error("Video classification must not run for audio") },
            { error("Video classification must not run for audio") })
        assertSame(audio, result)
    }

    @Test fun `software decoders prioritize dav1d then c2 android over legacy omx google`() {
        val omx = Decoder("OMX.google.av1.decoder", software = true)
        val libgav1 = Decoder("c2.android.av1.decoder", software = true)
        val dav1d = Decoder("c2.android.av1-dav1d.decoder", software = true)
        val otherSw = Decoder("vendor.sw.av1.decoder", software = true)

        val swPreferred = orderVideoDecoders(
            mimeType = "video/av01",
            decoders = listOf(hardware1, omx, otherSw, libgav1, dav1d, hardware2),
            preferHardware = false,
            isHardware = { it.hardware },
            isSoftware = { it.software },
            decoderName = { it.name },
        )
        assertEquals(listOf(dav1d, libgav1, otherSw, omx, hardware1, hardware2), swPreferred)

        val hwPreferred = orderVideoDecoders(
            mimeType = "video/av01",
            decoders = listOf(omx, hardware2, libgav1, hardware1, dav1d),
            preferHardware = true,
            isHardware = { it.hardware },
            isSoftware = { it.software },
            decoderName = { it.name },
        )
        assertEquals(listOf(hardware2, hardware1, dav1d, libgav1, omx), hwPreferred)
    }

    @Test fun `selector reads the current preference on every query`() {
        fun codec(name: String, hardware: Boolean) = MediaCodecInfo.newInstance(
            name, "video/avc", "video/avc", null, hardware, !hardware, hardware, false, false,
        )
        val platform = listOf(codec("c2.android.avc.decoder", hardware = false), codec("c2.qti.avc.decoder", hardware = true))
        var preferHardware = false
        val selector = videoDecoderSelector({ preferHardware }, MediaCodecSelector { _, _, _ -> platform })
        fun first() = selector.getDecoderInfos("video/avc", false, false).first().name

        assertEquals("c2.android.avc.decoder", first())
        preferHardware = true
        assertEquals("c2.qti.avc.decoder", first())
    }
}
