package com.android.purebilibili.core.store

import kotlin.math.cbrt
import kotlin.math.pow

const val BILIPAI_THEME_ICON_KEY = "icon_bilipai_theme"
const val DEFAULT_BILIPAI_THEME_ICON_INDEX = 0

fun normalizeBiliPaiThemeIconIndex(index: Int): Int =
    if (index in 0 until BILIPAI_THEME_ICON_PALETTE_SIZE) index else DEFAULT_BILIPAI_THEME_ICON_INDEX

/**
 * 从旧版 720 档色板迁移至 48 档时，按用户已选自定义色或主题主色重匹配最接近档位，
 * 避免越界索引直接回落到 0 号色。
 */
fun migrateBiliPaiThemeIconIndex(
    storedIndex: Int,
    customForeground: Int?,
    customBackground: Int?,
    fallbackPrimaryArgb: Int? = null,
): Int {
    if (storedIndex in 0 until BILIPAI_THEME_ICON_PALETTE_SIZE) return storedIndex
    val primary = customForeground ?: fallbackPrimaryArgb ?: return DEFAULT_BILIPAI_THEME_ICON_INDEX
    return resolveBiliPaiThemeIconIndex(primary, customBackground)
}

/** 使用前景、背景精选色板的感知色距（OKLab）匹配最接近的主题图标档位。 */
fun resolveBiliPaiThemeIconIndex(argb: Int, background: Int? = null): Int {
    val foregroundIndex = nearestIconColorIndex(argb, biliPaiIconForegroundChoices)
    val effectiveBackground = background ?: automaticBiliPaiIconBackground(biliPaiIconForegroundChoices[foregroundIndex])
    val backgroundIndex = nearestIconColorIndex(effectiveBackground, biliPaiIconBackgroundChoices)
    return backgroundIndex * biliPaiIconForegroundChoices.size + foregroundIndex
}

/** 当前所选前景/背景与主图标预置色板是否完全一致（零色差）。 */
fun isBiliPaiThemeIconExactMatch(
    requestedForeground: Int,
    requestedBackground: Int?,
    matchedIndex: Int,
): Boolean {
    val effectiveRequestedFg = requestedForeground or (0xFF shl 24)
    val effectiveRequestedBg = (requestedBackground ?: automaticBiliPaiIconBackground(effectiveRequestedFg)) or (0xFF shl 24)
    val matchedFg = biliPaiThemeIconColor(matchedIndex) or (0xFF shl 24)
    val matchedBg = biliPaiThemeIconBackground(matchedIndex) or (0xFF shl 24)
    return effectiveRequestedFg == matchedFg && effectiveRequestedBg == matchedBg
}

private data class OkLabColor(val l: Double, val a: Double, val b: Double)

private fun srgbChannelToLinear(channel: Int): Double {
    val v = channel / 255.0
    return if (v <= 0.04045) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
}

private fun argbToOkLab(argb: Int): OkLabColor {
    val r = srgbChannelToLinear(argb ushr 16 and 255)
    val g = srgbChannelToLinear(argb ushr 8 and 255)
    val b = srgbChannelToLinear(argb and 255)
    val l = cbrt(0.4122214708 * r + 0.5363325363 * g + 0.0514459929 * b)
    val m = cbrt(0.2119034982 * r + 0.6806995451 * g + 0.1073969566 * b)
    val s = cbrt(0.0883024619 * r + 0.2817188376 * g + 0.6299787005 * b)
    return OkLabColor(
        l = 0.2104542553 * l + 0.7936177850 * m - 0.0040720468 * s,
        a = 1.9779984951 * l - 2.4285922050 * m + 0.4505937099 * s,
        b = 0.0259040371 * l + 0.7827717662 * m - 0.8086757660 * s,
    )
}

private fun nearestIconColorIndex(color: Int, choices: List<Int>): Int {
    val normalized = color or (0xFF shl 24)
    val exactIndex = choices.indexOfFirst { (it or (0xFF shl 24)) == normalized }
    if (exactIndex >= 0) return exactIndex
    val target = argbToOkLab(normalized)
    return choices.indices.minBy { index ->
        val candidate = argbToOkLab(choices[index])
        val dl = target.l - candidate.l
        val da = target.a - candidate.a
        val db = target.b - candidate.b
        dl * dl + da * da + db * db
    }
}

fun biliPaiThemeIconColor(index: Int): Int {
    val normalized = normalizeBiliPaiThemeIconIndex(index)
    return biliPaiIconForegroundChoices[normalized % biliPaiIconForegroundChoices.size]
}

fun automaticBiliPaiIconBackground(color: Int): Int {
    fun linear(channel: Int): Double {
        val value = channel / 255.0
        return if (value <= .04045) value / 12.92 else ((value + .055) / 1.055).pow(2.4)
    }
    val luminance = .2126 * linear(color ushr 16 and 255) +
        .7152 * linear(color ushr 8 and 255) + .0722 * linear(color and 255)
    return if (luminance > .4) 0xFF242321.toInt() else 0xFFFFFFFF.toInt()
}

fun biliPaiThemeIconBackground(index: Int): Int {
    val normalized = normalizeBiliPaiThemeIconIndex(index)
    return biliPaiIconBackgroundChoices[normalized / biliPaiIconForegroundChoices.size]
}

internal fun biliPaiThemeAliasSuffix(index: Int, splashIconVisible: Boolean): String {
    val normalized = normalizeBiliPaiThemeIconIndex(index)
    return "MainActivityAliasBiliPaiTheme${normalized.toString().padStart(3, '0')}" +
        if (splashIconVisible) "" else "NoIcon"
}
