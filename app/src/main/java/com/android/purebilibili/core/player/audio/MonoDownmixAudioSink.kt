package com.android.purebilibili.core.player.audio

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.ForwardingAudioSink
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * 单耳模式实时立体声合单声道 AudioSink 包装器。
 *
 * - 关闭时仅做单次布尔判断并原样转发，零分配、零拷贝、不改变既有输出格式或硬件卸载路径。
 * - 开启时在立体声 PCM（16-bit / Float）上将左右声道实时混合为 `(L + R) / 2` 并保持双声道输出，
 *   支持播放过程中即时切换而无需重建 ExoPlayer。
 */
@OptIn(UnstableApi::class)
internal class MonoDownmixAudioSink(
    delegate: AudioSink,
    private val enabled: () -> Boolean,
) : ForwardingAudioSink(delegate) {

    private var format: Format? = null
    private var scratchBuffer: ByteBuffer = ByteBuffer.allocateDirect(0).order(ByteOrder.nativeOrder())
    private var activeSourceBuffer: ByteBuffer? = null
    private var activePresentationTimeUs: Long = Long.MIN_VALUE
    private var activeSourceStartPosition: Int = 0
    private var mixingActiveBuffer = false

    override fun configure(audioSinkConfig: AudioSink.AudioSinkConfig) {
        super.configure(audioSinkConfig)
        format = audioSinkConfig.format
    }

    override fun handleBuffer(
        buffer: ByteBuffer,
        presentationTimeUs: Long,
        encodedAccessUnitCount: Int,
    ): Boolean {
        if (activeSourceBuffer !== buffer || activePresentationTimeUs != presentationTimeUs) {
            val currentFormat = format
            val remaining = buffer.remaining()
            if (!enabled() || remaining == 0 || currentFormat == null ||
                currentFormat.sampleMimeType != MimeTypes.AUDIO_RAW ||
                currentFormat.channelCount < 2 ||
                (currentFormat.pcmEncoding != C.ENCODING_PCM_16BIT &&
                    currentFormat.pcmEncoding != C.ENCODING_PCM_FLOAT)
            ) {
                activeSourceBuffer = buffer
                activePresentationTimeUs = presentationTimeUs
                mixingActiveBuffer = false
            } else {
                activeSourceBuffer = buffer
                activePresentationTimeUs = presentationTimeUs
                mixingActiveBuffer = true
                activeSourceStartPosition = buffer.position()
                ensureScratchCapacity(remaining)
                mixChannelsToMono(
                    source = buffer,
                    sourceStartPosition = activeSourceStartPosition,
                    sizeBytes = remaining,
                    channelCount = currentFormat.channelCount,
                    pcmEncoding = currentFormat.pcmEncoding,
                    target = scratchBuffer,
                )
                scratchBuffer.position(0)
                scratchBuffer.limit(remaining)
            }
        }

        val output = if (mixingActiveBuffer) scratchBuffer else buffer
        val consumed = super.handleBuffer(output, presentationTimeUs, encodedAccessUnitCount)
        if (mixingActiveBuffer) {
            buffer.position((activeSourceStartPosition + output.position()).coerceAtMost(buffer.limit()))
        }
        if (consumed) clearPendingBuffer()
        return consumed
    }

    override fun flush() {
        clearPendingBuffer()
        super.flush()
    }

    override fun reset() {
        clearPendingBuffer()
        format = null
        super.reset()
    }

    override fun release() {
        clearPendingBuffer()
        format = null
        super.release()
    }

    private fun clearPendingBuffer() {
        activeSourceBuffer = null
        activePresentationTimeUs = Long.MIN_VALUE
        activeSourceStartPosition = 0
        mixingActiveBuffer = false
    }

    private fun ensureScratchCapacity(sizeBytes: Int) {
        if (scratchBuffer.capacity() < sizeBytes) {
            scratchBuffer = ByteBuffer.allocateDirect(sizeBytes).order(ByteOrder.nativeOrder())
        } else {
            scratchBuffer.clear()
        }
    }

    private fun mixChannelsToMono(
        source: ByteBuffer,
        sourceStartPosition: Int,
        sizeBytes: Int,
        channelCount: Int,
        pcmEncoding: Int,
        target: ByteBuffer,
    ) {
        when (pcmEncoding) {
            C.ENCODING_PCM_16BIT -> {
                val frameBytes = channelCount * 2
                val alignedBytes = sizeBytes - (sizeBytes % frameBytes)
                var offset = 0
                if (channelCount == 2) {
                    while (offset < alignedBytes) {
                        val left = source.getShort(sourceStartPosition + offset).toInt()
                        val right = source.getShort(sourceStartPosition + offset + 2).toInt()
                        val mono = ((left + right) / 2).toShort()
                        target.putShort(offset, mono)
                        target.putShort(offset + 2, mono)
                        offset += 4
                    }
                } else {
                    while (offset < alignedBytes) {
                        var sum = 0
                        for (ch in 0 until channelCount) {
                            sum += source.getShort(sourceStartPosition + offset + ch * 2).toInt()
                        }
                        val mono = (sum / channelCount)
                            .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                            .toShort()
                        for (ch in 0 until channelCount) {
                            target.putShort(offset + ch * 2, mono)
                        }
                        offset += frameBytes
                    }
                }
                while (offset < sizeBytes) {
                    target.put(offset, source.get(sourceStartPosition + offset))
                    offset++
                }
            }
            C.ENCODING_PCM_FLOAT -> {
                val frameBytes = channelCount * 4
                val alignedBytes = sizeBytes - (sizeBytes % frameBytes)
                var offset = 0
                if (channelCount == 2) {
                    while (offset < alignedBytes) {
                        val left = source.getFloat(sourceStartPosition + offset)
                        val right = source.getFloat(sourceStartPosition + offset + 4)
                        val mono = (left + right) * 0.5f
                        target.putFloat(offset, mono)
                        target.putFloat(offset + 4, mono)
                        offset += 8
                    }
                } else {
                    val invChannels = 1f / channelCount.toFloat()
                    while (offset < alignedBytes) {
                        var sum = 0f
                        for (ch in 0 until channelCount) {
                            sum += source.getFloat(sourceStartPosition + offset + ch * 4)
                        }
                        val mono = sum * invChannels
                        for (ch in 0 until channelCount) {
                            target.putFloat(offset + ch * 4, mono)
                        }
                        offset += frameBytes
                    }
                }
                while (offset < sizeBytes) {
                    target.put(offset, source.get(sourceStartPosition + offset))
                    offset++
                }
            }
        }
    }
}
