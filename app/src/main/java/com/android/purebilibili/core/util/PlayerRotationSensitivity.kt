package com.android.purebilibili.core.util
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

internal data class PlayerRotationThresholds(
    val portraitSnap: Int,
    val landscapeEnterMin: Int,
    val landscapeEnterMax: Int,
    val landscapeKeepMin: Int,
    val landscapeKeepMax: Int,
)

internal enum class PlayerRotationSensitivity(val value: Int, private val defaultLabel: String, val thresholds: PlayerRotationThresholds) {
    STANDARD(0, "标准", PlayerRotationThresholds(25, 60, 120, 40, 140)),
    STEADY(1, "稳重", PlayerRotationThresholds(15, 70, 110, 50, 130)),
    SENSITIVE(2, "灵敏", PlayerRotationThresholds(35, 50, 130, 35, 145));
    val label: String
        get() = when (this) {
            STANDARD -> R.string.w15_tw_curve_std
            STEADY -> R.string.w17_spring_steady
            SENSITIVE -> R.string.w17_rot_sensitive
            else -> null
        }?.let { localizedString(it, defaultLabel) } ?: defaultLabel

    companion object {
        fun fromValue(value: Int) = entries.firstOrNull { it.value == value } ?: STANDARD
    }
}
