package com.android.purebilibili.core.util

import android.media.MediaCodecInfo.CodecProfileLevel
import android.view.Display
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MediaUtilsHdrCapabilityTest {

    @Test
    fun `hdr10 playback accepts hdr10 display`() {
        assertTrue(
            MediaUtils.supportsHdr10Types(
                intArrayOf(
                    Display.HdrCapabilities.HDR_TYPE_HDR10,
                    Display.HdrCapabilities.HDR_TYPE_HLG
                )
            )
        )
    }

    @Test
    fun `hdr10 playback rejects hlg only and unknown displays`() {
        assertFalse(MediaUtils.supportsHdr10Types(intArrayOf(Display.HdrCapabilities.HDR_TYPE_HLG)))
        assertFalse(MediaUtils.supportsHdr10Types(null))
        assertFalse(MediaUtils.supportsHdr10Types(intArrayOf()))
    }

    @Test
    fun `supportsDolbyVisionType returns true when dolby type exists`() {
        assertTrue(
            MediaUtils.supportsDolbyVisionType(
                intArrayOf(Display.HdrCapabilities.HDR_TYPE_DOLBY_VISION)
            )
        )
    }

    @Test
    fun `supportsDolbyVisionType returns false when dolby type missing`() {
        assertFalse(
            MediaUtils.supportsDolbyVisionType(
                intArrayOf(Display.HdrCapabilities.HDR_TYPE_HDR10)
            )
        )
    }

    @Test
    fun `resolveDisplayHdrTypes prefers context display even when it reports no hdr support`() {
        val hdr10 = intArrayOf(Display.HdrCapabilities.HDR_TYPE_HDR10)
        val dolby = intArrayOf(Display.HdrCapabilities.HDR_TYPE_DOLBY_VISION)
        val empty = intArrayOf()

        // 折叠屏或外接副屏明确返回空数组（SDR 屏）时，不能错误回退到默认屏的 HDR 能力
        assertFalse(
            MediaUtils.supportsHdr10Types(
                MediaUtils.resolveDisplayHdrTypes(contextDisplayTypes = empty, defaultDisplayTypes = hdr10)
            )
        )
        // 当前窗口屏支持杜比视界时优先使用当前屏结果
        assertTrue(
            MediaUtils.supportsDolbyVisionType(
                MediaUtils.resolveDisplayHdrTypes(contextDisplayTypes = dolby, defaultDisplayTypes = hdr10)
            )
        )
        // 无窗口 Display（如 ApplicationContext）但存在前台活跃窗口快照时，优先使用活跃窗口快照（含空数组 SDR 屏）
        assertFalse(
            MediaUtils.supportsHdr10Types(
                MediaUtils.resolveDisplayHdrTypes(
                    contextDisplayTypes = null,
                    defaultDisplayTypes = hdr10,
                    activeDisplayTypes = empty,
                )
            )
        )
        assertTrue(
            MediaUtils.supportsDolbyVisionType(
                MediaUtils.resolveDisplayHdrTypes(
                    contextDisplayTypes = null,
                    defaultDisplayTypes = hdr10,
                    activeDisplayTypes = dolby,
                )
            )
        )
        // 无窗口 Display 且无活跃快照时回退默认屏
        assertTrue(
            MediaUtils.supportsHdr10Types(
                MediaUtils.resolveDisplayHdrTypes(contextDisplayTypes = null, defaultDisplayTypes = hdr10)
            )
        )
    }

    @Test
    fun `parseDolbyVisionProfileNumber extracts profile from dvh1 and dvhe codecs`() {
        assertEquals(5, MediaUtils.parseDolbyVisionProfileNumber("dvh1.05.06"))
        assertEquals(8, MediaUtils.parseDolbyVisionProfileNumber("dvhe.08.06"))
        assertEquals(7, MediaUtils.parseDolbyVisionProfileNumber("DVHE.07.06"))
        assertNull(MediaUtils.parseDolbyVisionProfileNumber("hev1.2.4.L153.B0"))
        assertNull(MediaUtils.parseDolbyVisionProfileNumber("avc1.640032"))
        assertNull(MediaUtils.parseDolbyVisionProfileNumber(null))
    }

    @Test
    fun `supportsDolbyVisionCodecProfile validates profile 5 and profile 8 accurately`() {
        val profile8Only = setOf(CodecProfileLevel.DolbyVisionProfileDvheSt)
        val profile5Only = setOf(CodecProfileLevel.DolbyVisionProfileDvheStn)
        val legacyOnly = setOf(CodecProfileLevel.DolbyVisionProfileDvavPer)

        assertTrue(MediaUtils.supportsDolbyVisionCodecProfile(profile8Only, requiredProfileNumber = 8))
        assertFalse(MediaUtils.supportsDolbyVisionCodecProfile(profile8Only, requiredProfileNumber = 5))
        assertTrue(MediaUtils.supportsDolbyVisionCodecProfile(profile5Only, requiredProfileNumber = 5))
        assertFalse(MediaUtils.supportsDolbyVisionCodecProfile(profile5Only, requiredProfileNumber = 8))
        assertTrue(MediaUtils.supportsDolbyVisionCodecProfile(profile8Only, requiredProfileNumber = null))
        assertFalse(MediaUtils.supportsDolbyVisionCodecProfile(legacyOnly, requiredProfileNumber = null))
        // 空 profileLevels 保守放行，避免误杀未填充能力表的驱动
        assertTrue(MediaUtils.supportsDolbyVisionCodecProfile(emptySet(), requiredProfileNumber = 5))
    }

    @Test
    fun `isHardwareVideoDecoderInfo uses api29 flag when available and name heuristic on api28`() {
        assertTrue(isHardwareVideoDecoderInfo("c2.qti.av1.decoder", sdkInt = 29, isHardwareAcceleratedApi29 = true))
        assertFalse(isHardwareVideoDecoderInfo("c2.qti.av1.decoder", sdkInt = 29, isHardwareAcceleratedApi29 = false))
        assertFalse(isHardwareVideoDecoderInfo("c2.android.av1-dav1d.decoder", sdkInt = 28))
        assertFalse(isHardwareVideoDecoderInfo("OMX.google.hevc.decoder", sdkInt = 28))
        assertTrue(isHardwareVideoDecoderInfo("OMX.qcom.video.decoder.hevc", sdkInt = 28))
    }
}
