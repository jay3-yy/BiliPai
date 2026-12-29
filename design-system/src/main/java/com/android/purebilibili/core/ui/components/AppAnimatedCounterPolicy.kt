package com.android.purebilibili.core.ui.components

import androidx.compose.runtime.Immutable

/**
 * 通用计数文案的最小差异切片：静态前后缀保持原地不动，仅对中间变化段做单节点纵向翻滚。
 *
 * 例：`"1.2万"` → `"1.3万"` 拆为 `prefix = "1."`、`old = "2"`、`new = "3"`、`suffix = "万"`。
 */
@Immutable
data class AppAnimatedCounterDiff(
    val commonPrefix: String,
    val oldChanging: String,
    val newChanging: String,
    val commonSuffix: String,
    /** `+1` 向上滚入（数值增加），`-1` 向下滚入（数值减少），`0` 无动画。 */
    val direction: Int,
) {
    val hasChange: Boolean
        get() = oldChanging != newChanging && direction != 0
}

fun resolveAnimatedCounterDiff(
    previous: String,
    current: String,
    countDelta: Int? = null,
    animate: Boolean = true,
    reducedMotion: Boolean = false,
): AppAnimatedCounterDiff {
    if (!animate || reducedMotion || previous == current || previous.isEmpty() || current.isEmpty()) {
        return AppAnimatedCounterDiff(
            commonPrefix = current,
            oldChanging = "",
            newChanging = "",
            commonSuffix = "",
            direction = 0,
        )
    }

    val minLen = minOf(previous.length, current.length)
    var prefixLen = 0
    while (prefixLen < minLen && previous[prefixLen] == current[prefixLen]) {
        prefixLen += 1
    }

    var suffixLen = 0
    val maxSuffix = minLen - prefixLen
    while (
        suffixLen < maxSuffix &&
        previous[previous.length - 1 - suffixLen] == current[current.length - 1 - suffixLen]
    ) {
        suffixLen += 1
    }

    val commonPrefix = current.substring(0, prefixLen)
    val commonSuffix = if (suffixLen > 0) current.substring(current.length - suffixLen) else ""
    val oldChanging = previous.substring(prefixLen, previous.length - suffixLen)
    val newChanging = current.substring(prefixLen, current.length - suffixLen)
    val direction = resolveAnimatedCounterDirection(
        previous = previous,
        current = current,
        oldChanging = oldChanging,
        newChanging = newChanging,
        countDelta = countDelta,
    )

    return AppAnimatedCounterDiff(
        commonPrefix = commonPrefix,
        oldChanging = oldChanging,
        newChanging = newChanging,
        commonSuffix = commonSuffix,
        direction = direction,
    )
}

/**
 * 仅在“同结构文案的纯数字/时间段发生变化”时返回差异切片（如 `全部(5) → 全部(4)`、`03:12 → 03:13`、`· 2 台 → · 1 台`）；
 * 避免普通文本切换或“无数字 → 首次出现数字”（如 `全部 → 全部(4)`）误触发数字模糊滚动。
 */
fun resolveNumericOnlyBlurredDiff(
    previous: String,
    current: String,
    animate: Boolean = true,
    reducedMotion: Boolean = false,
): AppAnimatedCounterDiff {
    val diff = resolveAnimatedCounterDiff(
        previous = previous,
        current = current,
        animate = animate,
        reducedMotion = reducedMotion,
    )
    if (!diff.hasChange || diff.oldChanging.isEmpty() || diff.newChanging.isEmpty()) {
        return AppAnimatedCounterDiff(
            commonPrefix = current,
            oldChanging = "",
            newChanging = "",
            commonSuffix = "",
            direction = 0,
        )
    }
    if (!isNumericOrTimeSegment(diff.oldChanging) || !isNumericOrTimeSegment(diff.newChanging)) {
        return AppAnimatedCounterDiff(
            commonPrefix = current,
            oldChanging = "",
            newChanging = "",
            commonSuffix = "",
            direction = 0,
        )
    }
    val oldDigits = diff.oldChanging.filter(Char::isDigit).toLongOrNull()
    val newDigits = diff.newChanging.filter(Char::isDigit).toLongOrNull()
    val direction = when {
        oldDigits != null && newDigits != null && oldDigits != newDigits -> if (newDigits > oldDigits) 1 else -1
        else -> diff.direction
    }
    return diff.copy(direction = direction)
}

private fun isNumericOrTimeSegment(segment: String): Boolean {
    var hasDigit = false
    for (ch in segment) {
        when {
            ch in '0'..'9' -> hasDigit = true
            ch == ':' || ch == '.' -> Unit
            else -> return false
        }
    }
    return hasDigit
}

internal fun resolveAnimatedCounterDirection(
    previous: String,
    current: String,
    oldChanging: String,
    newChanging: String,
    countDelta: Int?,
): Int {
    if (countDelta != null && countDelta != 0) {
        return if (countDelta > 0) 1 else -1
    }
    val prevHasDigit = previous.any(Char::isDigit)
    val currHasDigit = current.any(Char::isDigit)
    if (!prevHasDigit && currHasDigit) return 1
    if (prevHasDigit && !currHasDigit) return -1
    if (oldChanging.length != newChanging.length && oldChanging.all(Char::isDigit) && newChanging.all(Char::isDigit)) {
        return if (newChanging.length > oldChanging.length) 1 else -1
    }
    val cmp = newChanging.compareTo(oldChanging)
    return if (cmp >= 0) 1 else -1
}
