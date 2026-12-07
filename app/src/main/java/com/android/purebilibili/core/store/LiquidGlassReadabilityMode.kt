package com.android.purebilibili.core.store
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

enum class LiquidGlassReadabilityMode(val value: Int, private val defaultLabel: String) {
    STABLE(0, "稳定内容色"),
    ADAPTIVE(1, "自动适配");
    val label: String
        get() = when (this) {
            STABLE -> R.string.w17_lg_read_stable
            ADAPTIVE -> R.string.w17_lg_read_auto
            else -> null
        }?.let { localizedString(it, defaultLabel) } ?: defaultLabel

    companion object {
        fun fromValue(value: Int): LiquidGlassReadabilityMode =
            entries.find { it.value == value } ?: STABLE
    }
}
