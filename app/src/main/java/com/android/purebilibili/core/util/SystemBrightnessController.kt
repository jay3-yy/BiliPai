package com.android.purebilibili.core.util

import android.content.Context
import android.content.res.Resources
import android.provider.Settings
import kotlin.math.roundToInt

private const val DEFAULT_MIN_SYSTEM_BRIGHTNESS = 1
private const val DEFAULT_MAX_SYSTEM_BRIGHTNESS = 255
private const val KEY_SCREEN_BRIGHTNESS_FLOAT = "screen_brightness_float"

internal data class SystemBrightnessRange(
    val min: Int,
    val max: Int,
)

internal fun resolveSystemBrightnessRange(
    configuredMin: Int?,
    configuredMax: Int?,
    observedValue: Int? = null,
): SystemBrightnessRange {
    val safeMin = (configuredMin ?: DEFAULT_MIN_SYSTEM_BRIGHTNESS).coerceAtLeast(1)
    val baseMax = (configuredMax ?: DEFAULT_MAX_SYSTEM_BRIGHTNESS)
        .takeIf { it > safeMin }
        ?: DEFAULT_MAX_SYSTEM_BRIGHTNESS.coerceAtLeast(safeMin + 1)
    val effectiveMax = if (observedValue != null && observedValue > baseMax) {
        observedValue
    } else {
        baseMax
    }
    return SystemBrightnessRange(min = safeMin, max = effectiveMax)
}

internal fun normalizeSystemBrightness(
    rawValue: Int,
    range: SystemBrightnessRange,
): Float {
    val span = (range.max - range.min).coerceAtLeast(1)
    return ((rawValue - range.min).toFloat() / span.toFloat()).coerceIn(0f, 1f)
}

internal fun denormalizeSystemBrightness(
    fraction: Float,
    range: SystemBrightnessRange,
): Int {
    val clamped = fraction.coerceIn(0f, 1f)
    val span = (range.max - range.min).coerceAtLeast(1)
    return (range.min + clamped * span).roundToInt().coerceIn(range.min, range.max)
}

enum class SystemBrightnessWriteStatus {
    SUCCESS,
    PERMISSION_DENIED,
    WRITE_FAILED,
}

object SystemBrightnessController {

    private const val TAG = "SystemBrightness"

    private val configuredRange: SystemBrightnessRange by lazy {
        val systemResources = Resources.getSystem()
        val minResId = systemResources.getIdentifier(
            "config_screenBrightnessSettingMinimum",
            "integer",
            "android",
        )
        val maxResId = systemResources.getIdentifier(
            "config_screenBrightnessSettingMaximum",
            "integer",
            "android",
        )
        val configuredMin = if (minResId != 0) {
            runCatching { systemResources.getInteger(minResId) }.getOrNull()
        } else {
            null
        }
        val configuredMax = if (maxResId != 0) {
            runCatching { systemResources.getInteger(maxResId) }.getOrNull()
        } else {
            null
        }
        resolveSystemBrightnessRange(
            configuredMin = configuredMin,
            configuredMax = configuredMax,
        )
    }

    fun readSystemBrightnessFraction(
        context: Context,
        fallback: Float = 0.5f,
    ): Float {
        val resolver = context.contentResolver
        val floatBrightness = runCatching {
            Settings.System.getFloat(resolver, KEY_SCREEN_BRIGHTNESS_FLOAT)
        }.getOrNull()
        if (floatBrightness != null && floatBrightness.isFinite() && floatBrightness in 0f..1f) {
            return floatBrightness
        }
        return runCatching {
            val rawValue = Settings.System.getInt(resolver, Settings.System.SCREEN_BRIGHTNESS)
            val range = resolveSystemBrightnessRange(
                configuredMin = configuredRange.min,
                configuredMax = configuredRange.max,
                observedValue = rawValue,
            )
            normalizeSystemBrightness(rawValue, range)
        }.getOrDefault(fallback)
    }

    fun writeSystemBrightnessFraction(
        context: Context,
        fraction: Float,
    ): Boolean = writeSystemBrightnessFractionWithStatus(context, fraction) == SystemBrightnessWriteStatus.SUCCESS

    fun writeSystemBrightnessFractionWithStatus(
        context: Context,
        fraction: Float,
    ): SystemBrightnessWriteStatus {
        if (!Settings.System.canWrite(context)) return SystemBrightnessWriteStatus.PERMISSION_DENIED
        val clamped = fraction.coerceIn(0.01f, 1f)
        val resolver = context.contentResolver
        return try {
            val currentMode = runCatching {
                Settings.System.getInt(resolver, Settings.System.SCREEN_BRIGHTNESS_MODE)
            }.getOrNull()
            if (currentMode == Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC) {
                Settings.System.putInt(
                    resolver,
                    Settings.System.SCREEN_BRIGHTNESS_MODE,
                    Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL,
                )
            }
            val currentRaw = runCatching {
                Settings.System.getInt(resolver, Settings.System.SCREEN_BRIGHTNESS)
            }.getOrNull()
            val range = resolveSystemBrightnessRange(
                configuredMin = configuredRange.min,
                configuredMax = configuredRange.max,
                observedValue = currentRaw,
            )
            val targetValue = denormalizeSystemBrightness(clamped, range)
            val intWritten = Settings.System.putInt(
                resolver,
                Settings.System.SCREEN_BRIGHTNESS,
                targetValue,
            )
            val floatWritten = runCatching {
                Settings.System.putFloat(resolver, KEY_SCREEN_BRIGHTNESS_FLOAT, clamped)
            }.getOrDefault(false)
            if (intWritten || floatWritten) {
                SystemBrightnessWriteStatus.SUCCESS
            } else {
                Logger.w(TAG, "writeSystemBrightnessFraction returned false (target=$targetValue, clamped=$clamped)")
                SystemBrightnessWriteStatus.WRITE_FAILED
            }
        } catch (error: SecurityException) {
            Logger.w(TAG, "writeSystemBrightnessFraction denied by system", error)
            SystemBrightnessWriteStatus.PERMISSION_DENIED
        } catch (error: Throwable) {
            Logger.w(TAG, "writeSystemBrightnessFraction failed", error)
            SystemBrightnessWriteStatus.WRITE_FAILED
        }
    }
}
