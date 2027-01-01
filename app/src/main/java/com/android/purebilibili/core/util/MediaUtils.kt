package com.android.purebilibili.core.util

import android.annotation.SuppressLint
import android.content.Context
import android.hardware.display.DisplayManager
import android.media.MediaCodecList
import android.media.MediaCodecInfo.CodecProfileLevel
import android.os.Build
import android.view.Display
import androidx.media3.common.MimeTypes
import androidx.media3.decoder.ffmpeg.FfmpegLibrary
import com.android.purebilibili.core.store.PlayerSettingsCache
import java.util.concurrent.ConcurrentHashMap

internal fun isHardwareVideoDecoderInfo(
    codecName: String,
    sdkInt: Int = Build.VERSION.SDK_INT,
    isHardwareAcceleratedApi29: Boolean = false,
): Boolean {
    if (sdkInt >= Build.VERSION_CODES.Q) return isHardwareAcceleratedApi29
    val lower = codecName.lowercase()
    return !lower.startsWith("omx.google.") &&
        !lower.startsWith("c2.android.") &&
        !lower.startsWith("omx.ffmpeg.")
}

object MediaUtils {
    // 解码器探测结果缓存：codecInfos 在进程生命周期内不变，避免每次切画质都重新枚举
    private val decoderSupportCache = ConcurrentHashMap<String, Boolean>()
    // 当前前台窗口 Display 的 HDR 能力快照（仅存不可变 IntArray，不持有任何 Activity/Display 引用）。
    // 让传入 ApplicationContext 的 ViewModel / 预热器也能感知折叠屏副屏或外接显示器的真实 HDR 能力。
    @Volatile
    private var activeDisplayHdrTypes: IntArray? = null

    fun updateActiveDisplayHdrTypes(context: Context?) {
        if (context == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        val types = runCatching { context.display?.hdrCapabilities?.supportedHdrTypes?.clone() }.getOrNull()
        if (types != null) {
            activeDisplayHdrTypes = types
        }
    }

    internal fun clearActiveDisplayHdrTypes() {
        activeDisplayHdrTypes = null
    }
    /**
     * Check if HEVC (H.265) decoder is supported
     */
    fun isHevcSupported(): Boolean {
        return hasDecoder("video/hevc")
    }

    /**
     * Check if hardware-accelerated HEVC (H.265) decoder is supported
     */
    fun isHardwareHevcSupported(): Boolean {
        return hasHardwareDecoder("video/hevc")
    }

    /**
     * Check if AV1 decoder is supported
     */
    fun isAv1Supported(): Boolean {
        // AV1 support is limited on older devices
        return hasDecoder("video/av01")
    }

    /**
     * Check if hardware-accelerated AV1 decoder is supported
     */
    fun isHardwareAv1Supported(): Boolean {
        return hasHardwareDecoder("video/av01")
    }

    /** 硬件优先模式下仅把具备硬解能力的编码视为推荐支持，软件优先模式允许软件解码。 */
    fun isHevcSupportedForPlayback(preferHardware: Boolean): Boolean =
        if (preferHardware) isHardwareHevcSupported() else isHevcSupported()

    fun isHevcSupportedForPlayback(context: Context?): Boolean =
        isHevcSupportedForPlayback(
            preferHardware = context?.let { PlayerSettingsCache.isHwDecodeEnabled(it) } ?: true,
        )

    fun isAv1SupportedForPlayback(preferHardware: Boolean): Boolean =
        if (preferHardware) isHardwareAv1Supported() else isAv1Supported()

    fun isAv1SupportedForPlayback(context: Context?): Boolean =
        isAv1SupportedForPlayback(
            preferHardware = context?.let { PlayerSettingsCache.isHwDecodeEnabled(it) } ?: true,
        )

    /** 检查平台或应用内置 FFmpeg 是否能够解码 E-AC-3/JOC 音轨。 */
    fun isDolbyAtmosAudioSupported(): Boolean {
        return isPlatformDolbyAudioDecoderSupported() || isDolbySoftwareAudioDecoderSupported()
    }

    /** 平台解码器可用时保留 Dolby JOC/Atmos 渲染链路。 */
    fun isPlatformDolbyAudioDecoderSupported(): Boolean {
        return hasDecoder(MimeTypes.AUDIO_E_AC3) || hasDecoder(MimeTypes.AUDIO_E_AC3_JOC)
    }

    /** 检查应用内置的窄版 FFmpeg 是否包含 E-AC-3 解码器。 */
    // FfmpegLibrary 属 media3 unstable API：应用在稳定能力查询封装后消费，opt-in 标记会级联污染全部调用方。
    @SuppressLint("UnsafeOptInUsageError")
    fun isDolbySoftwareAudioDecoderSupported(): Boolean {
        return runCatching {
            FfmpegLibrary.supportsFormat(MimeTypes.AUDIO_E_AC3)
        }.onFailure { error ->
            Logger.e("MediaUtils", "Failed to load bundled E-AC-3 decoder", error)
        }.getOrDefault(false)
    }

    /** 只有平台不支持而 FFmpeg 可用时，实际播放才属于兼容软解。 */
    fun isDolbySoftwareAudioDecoderRequired(): Boolean {
        return !isPlatformDolbyAudioDecoderSupported() && isDolbySoftwareAudioDecoderSupported()
    }

    /**
     * Check if the HDR10 quality is supported
     * HDR requires both decoder support and display capability
     */
    fun isHdrSupported(context: Context? = null): Boolean {
        // HDR10 需要 HEVC 10bit 解码能力，播放轨道仍会单独检查其具体 profile、尺寸和帧率。
        if (!hasHevcMain10Decoder() || Build.VERSION.SDK_INT < Build.VERSION_CODES.N) {
            return false
        }
        if (context == null) {
            return true
        }
        return hasHdrDisplaySupport(context)
    }

    /**
     * Check if HDR Vivid (qn=129) is supported.
     * B 站 HDR Vivid 轨基于 HEVC Main10 + CUVA 动态元数据，要求设备具备完整的 HDR10 10-bit 硬/软解与屏幕能力。
     */
    fun isHdrVividSupported(context: Context? = null): Boolean = isHdrSupported(context)

    /**
     * Check if Dolby Vision is supported
     * Dolby Vision requires specific hardware decoder (Profile 5/8) and display support
     */
    fun isDolbyVisionSupported(context: Context? = null): Boolean {
        if (!hasDolbyVisionDecoder(requiredProfileNumber = null) || Build.VERSION.SDK_INT < Build.VERSION_CODES.N) {
            return false
        }
        if (context == null) {
            return true
        }
        return hasDolbyVisionDisplaySupport(context)
    }

    /**
     * 按具体 DASH `codecs` 字符串（如 `dvh1.05.06`、`dvh1.08.06`）校验设备是否支持该杜比视界 Profile。
     */
    fun isDolbyVisionCodecSupported(codecs: String?, context: Context? = null): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return false
        val profileNumber = parseDolbyVisionProfileNumber(codecs)
        if (!hasDolbyVisionDecoder(requiredProfileNumber = profileNumber)) {
            return false
        }
        if (context == null) {
            return true
        }
        return hasDolbyVisionDisplaySupport(context)
    }

    /**
     * 在 Android 7+ 上返回逐轨杜比视界 Profile 校验谓词；在无系统 MediaCodecList 的 JVM 单测环境返回 null，
     * 让调用方按显式传入的 `isDolbyVisionSupported` 布尔值决策。
     */
    fun dolbyVisionCodecPredicate(context: Context? = null): ((String) -> Boolean)? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return null
        return { codecs -> isDolbyVisionCodecSupported(codecs, context) }
    }

    internal fun parseDolbyVisionProfileNumber(codecs: String?): Int? {
        val normalized = codecs?.trim()?.lowercase().orEmpty()
        if (normalized.isEmpty()) return null
        val parts = normalized.split('.')
        if (parts.size < 2) return null
        val prefix = parts[0]
        if (prefix != "dvh1" && prefix != "dvhe" && prefix != "dvav" && prefix != "dva1" && prefix != "dav1") {
            return null
        }
        return parts[1].toIntOrNull()
    }

    internal fun supportsDolbyVisionCodecProfile(
        declaredProfiles: Set<Int>,
        requiredProfileNumber: Int?,
    ): Boolean {
        // 部分厂商驱动未填充 profileLevels，保守放行避免误杀。
        if (declaredProfiles.isEmpty()) return true
        val streamingProfiles = setOf(
            CodecProfileLevel.DolbyVisionProfileDvheStn, // Profile 5 (IPTPQc2)
            CodecProfileLevel.DolbyVisionProfileDvheSt,  // Profile 8 (HDR10/SDR compatible)
        )
        return when (requiredProfileNumber) {
            null -> declaredProfiles.any { it in streamingProfiles }
            5 -> CodecProfileLevel.DolbyVisionProfileDvheStn in declaredProfiles
            8 -> CodecProfileLevel.DolbyVisionProfileDvheSt in declaredProfiles
            7 -> CodecProfileLevel.DolbyVisionProfileDvheDtb in declaredProfiles
            4 -> CodecProfileLevel.DolbyVisionProfileDvheDtr in declaredProfiles
            else -> declaredProfiles.any { it in streamingProfiles }
        }
    }

    private fun hasDolbyVisionDecoder(requiredProfileNumber: Int?): Boolean {
        val cacheKey = "dovi-profile:${requiredProfileNumber ?: "any"}"
        return decoderSupportCache.getOrPut(cacheKey) {
            try {
                val codecs = MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos
                codecs.any { codec ->
                    if (codec.isEncoder) return@any false
                    codec.supportedTypes.any { type ->
                        val isDolbyType = type.equals("video/dolby-vision", ignoreCase = true) ||
                            type.equals("video/dvhe", ignoreCase = true) ||
                            type.equals("video/dvav", ignoreCase = true)
                        if (!isDolbyType) return@any false
                        val declaredProfiles = runCatching {
                            codec.getCapabilitiesForType(type).profileLevels.mapTo(mutableSetOf()) { it.profile }
                        }.getOrDefault(emptySet())
                        supportsDolbyVisionCodecProfile(
                            declaredProfiles = declaredProfiles,
                            requiredProfileNumber = requiredProfileNumber,
                        )
                    }
                }
            } catch (e: Exception) {
                Logger.e("MediaUtils", "Failed to check Dolby Vision decoder profile=$requiredProfileNumber", e)
                false
            }
        }
    }

    private fun hasHdrDisplaySupport(context: Context): Boolean {
        // HDR 画质使用 PQ/HDR10，不能仅凭屏幕支持 HLG 就声明可用。
        return supportsHdr10Types(getSupportedHdrTypes(context))
    }

    private fun hasHevcMain10Decoder(): Boolean = decoderSupportCache.getOrPut("hevc-main10") {
        MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.any { codec ->
            !codec.isEncoder && codec.supportedTypes.any { type ->
                type.equals("video/hevc", ignoreCase = true) &&
                    codec.getCapabilitiesForType(type).profileLevels.any { profile ->
                        profile.profile == CodecProfileLevel.HEVCProfileMain10 ||
                            profile.profile == CodecProfileLevel.HEVCProfileMain10HDR10 ||
                            (Build.VERSION.SDK_INT >= 29 &&
                                profile.profile == CodecProfileLevel.HEVCProfileMain10HDR10Plus)
                    }
            }
        }
    }

    internal fun supportsHdr10Types(supportedHdrTypes: IntArray?): Boolean =
        supportedHdrTypes?.any { type ->
            type == Display.HdrCapabilities.HDR_TYPE_HDR10 ||
                (Build.VERSION.SDK_INT >= 29 && type == Display.HdrCapabilities.HDR_TYPE_HDR10_PLUS)
        } == true

    private fun hasDolbyVisionDisplaySupport(context: Context): Boolean {
        return supportsDolbyVisionType(getSupportedHdrTypes(context))
    }

    private fun getSupportedHdrTypes(context: Context): IntArray? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) {
            return null
        }

        return try {
            val contextDisplayTypes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                runCatching { context.display?.hdrCapabilities?.supportedHdrTypes }.getOrNull()
            } else {
                null
            }
            val snapshotDisplayTypes = if (contextDisplayTypes == null) activeDisplayHdrTypes else null
            val defaultDisplayTypes = if (contextDisplayTypes == null && snapshotDisplayTypes == null) {
                val displayManager = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
                displayManager?.getDisplay(Display.DEFAULT_DISPLAY)?.hdrCapabilities?.supportedHdrTypes
            } else {
                null
            }
            resolveDisplayHdrTypes(
                contextDisplayTypes = contextDisplayTypes,
                activeDisplayTypes = snapshotDisplayTypes,
                defaultDisplayTypes = defaultDisplayTypes,
            )
        } catch (e: Exception) {
            Logger.e("MediaUtils", "Failed to read display HDR capabilities", e)
            null
        }
    }

    /**
     * 折叠屏内外屏切换或外接显示器场景下，按优先级选取 HDR 能力：
     * 1. 当前窗口 Context 直接关联的 Display（含空数组，明确表示 SDR 屏）；
     * 2. 前台 Activity 同步的活跃窗口 Display 快照（解决 ViewModel 传 ApplicationContext 拿不到窗口 Display 的问题）；
     * 3. 系统 DEFAULT_DISPLAY 兜底。
     */
    internal fun resolveDisplayHdrTypes(
        contextDisplayTypes: IntArray?,
        defaultDisplayTypes: IntArray?,
        activeDisplayTypes: IntArray? = null,
    ): IntArray? = contextDisplayTypes ?: activeDisplayTypes ?: defaultDisplayTypes

    internal fun supportsDolbyVisionType(supportedHdrTypes: IntArray?): Boolean {
        val types = supportedHdrTypes ?: return false
        if (types.isEmpty()) {
            return false
        }
        return types.contains(Display.HdrCapabilities.HDR_TYPE_DOLBY_VISION)
    }

    private fun hasDecoder(mimeType: String): Boolean {
        decoderSupportCache[mimeType]?.let { return it }
        val supported = queryDecoderSupport(mimeType, requireHardware = false)
        decoderSupportCache[mimeType] = supported
        return supported
    }

    private fun hasHardwareDecoder(mimeType: String): Boolean {
        val cacheKey = "hw:$mimeType"
        decoderSupportCache[cacheKey]?.let { return it }
        val supported = queryDecoderSupport(mimeType, requireHardware = true)
        decoderSupportCache[cacheKey] = supported
        return supported
    }

    private fun queryDecoderSupport(mimeType: String, requireHardware: Boolean): Boolean {
        try {
            val list = MediaCodecList(MediaCodecList.REGULAR_CODECS)
            val codecs = list.codecInfos
            for (codec in codecs) {
                if (codec.isEncoder) continue
                if (requireHardware) {
                    val isHardware = isHardwareVideoDecoderInfo(
                        codecName = codec.name,
                        sdkInt = Build.VERSION.SDK_INT,
                        isHardwareAcceleratedApi29 = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && codec.isHardwareAccelerated,
                    )
                    if (!isHardware) continue
                }
                val types = codec.supportedTypes
                for (type in types) {
                    if (type.equals(mimeType, ignoreCase = true)) {
                        return true
                    }
                }
            }
        } catch (e: Exception) {
            Logger.e("MediaUtils", "Failed to check decoder support for $mimeType (requireHardware=$requireHardware)", e)
        }
        return false
    }
}
