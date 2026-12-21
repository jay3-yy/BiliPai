package com.android.purebilibili.core.ui.adaptive

enum class AdaptiveWidthClass {
    Compact,
    Medium,
    Expanded,
    Large,
    ExtraLarge,
}

enum class AdaptiveFoldPosture {
    None,
    Flat,
    Book,
    Tabletop,
}

data class DeviceUiProfileSpec(
    val isTablet: Boolean,
    val motionTier: MotionTier,
    val foldPosture: AdaptiveFoldPosture = AdaptiveFoldPosture.None,
)

const val LOW_END_DEVICE_MAX_HEAP_BYTES: Long = 192L * 1024L * 1024L
const val LEGACY_LOW_END_MAX_SDK_INT: Int = 28
const val LEGACY_LOW_END_MAX_CPU_CORES: Int = 4

/**
 * 统一老旧 / 低端设备硬件画像：
 * - 系统上报 `isLowRamDevice`；
 * - 或应用堆上限低于 192MB（补齐部分 ROM 未标低内存但堆空间极小的机型）；
 * - 或 Android 8–9（缺少 `currentThermalStatus` 温控回调）且处理器核心数 <= 4。
 */
fun isLowEndDeviceHardware(
    isLowRamDevice: Boolean,
    maxHeapBytes: Long,
    sdkInt: Int,
    availableProcessors: Int,
): Boolean {
    if (isLowRamDevice) return true
    if (maxHeapBytes in 1L until LOW_END_DEVICE_MAX_HEAP_BYTES) return true
    if (sdkInt in 1..LEGACY_LOW_END_MAX_SDK_INT && availableProcessors in 1..LEGACY_LOW_END_MAX_CPU_CORES) {
        return true
    }
    return false
}

fun resolveDeviceUiProfileSpec(
    widthClass: AdaptiveWidthClass,
    foldPosture: AdaptiveFoldPosture = AdaptiveFoldPosture.None,
    isLowEndDevice: Boolean = false,
): DeviceUiProfileSpec {
    val baseTier = when {
        isLowEndDevice -> MotionTier.Reduced
        widthClass >= AdaptiveWidthClass.Large -> MotionTier.Enhanced
        else -> MotionTier.Normal
    }
    val motionTier = when (foldPosture) {
        AdaptiveFoldPosture.Book,
        AdaptiveFoldPosture.Tabletop -> MotionTier.Reduced
        AdaptiveFoldPosture.None,
        AdaptiveFoldPosture.Flat -> baseTier
    }

    return DeviceUiProfileSpec(
        isTablet = widthClass != AdaptiveWidthClass.Compact,
        motionTier = motionTier,
        foldPosture = foldPosture,
    )
}
