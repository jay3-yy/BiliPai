package com.android.purebilibili.core.player

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertTrue

@OptIn(UnstableApi::class)
class LoudnessNormalizationAudioProcessorTest {

    private fun pcm16Buffer(sampleValue: Short, count: Int = 512): ByteBuffer {
        val buf = ByteBuffer.allocateDirect(count * 2).order(ByteOrder.nativeOrder())
        repeat(count) { buf.putShort(sampleValue) }
        buf.flip()
        return buf
    }

    private fun firstSampleAbs(output: ByteBuffer): Int {
        return abs(output.getShort(output.position()).toInt())
    }

    @Test
    fun resetWhileEnabledPreservesConvergedAttenuationAcrossTrackReconfigure() {
        var enabled = true
        val processor = LoudnessNormalizationAudioProcessor(enabled = { enabled })
        val format = AudioFormat(48_000, 2, C.ENCODING_PCM_16BIT)
        processor.configure(format)

        // Feed loud constant signal (~0.8 full scale) so AGC attenuates gain below 1.0.
        val loudSample: Short = 26_000
        var lastAttenuated = Int.MAX_VALUE
        repeat(30) {
            processor.queueInput(pcm16Buffer(loudSample))
            lastAttenuated = firstSampleAbs(processor.output)
        }
        assertTrue(lastAttenuated < 18_000, "Expected AGC attenuation before reset, got $lastAttenuated")

        // Track reconfiguration (e.g. AudioMode -> landscape video re-enabling video track) resets the sink.
        processor.reset()
        processor.configure(format)
        processor.queueInput(pcm16Buffer(loudSample))
        val afterReset = firstSampleAbs(processor.output)
        assertTrue(
            afterReset < 18_000,
            "Expected converged attenuation to survive reset while enabled, got $afterReset",
        )

        // Disabling loudness normalization resets gain back to unity.
        enabled = false
        processor.reset()
        processor.configure(format)
        processor.queueInput(pcm16Buffer(loudSample))
        val afterDisable = firstSampleAbs(processor.output)
        assertTrue(
            afterDisable >= 25_000,
            "Expected unity passthrough after disabling, got $afterDisable",
        )
    }
}
