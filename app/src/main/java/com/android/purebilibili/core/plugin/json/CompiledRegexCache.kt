package com.android.purebilibili.core.plugin.json

import androidx.collection.LruCache

/**
 * 规则引擎正则安全与性能边界：
 * - 限制单条正则长度，避免超长恶意模式；
 * - 限制单次匹配的输入窗口长度，防止异常长文本放大回溯开销；
 * - 通过步数预算包装 `CharSequence`，阻断灾难性回溯（ReDoS）导致的高 CPU / 卡顿。
 */
internal object RuleRegexBudget {
    const val MAX_PATTERN_LENGTH = 512
    const val MAX_INPUT_LENGTH = 2_048
    const val MAX_MATCH_STEPS = 20_000
    const val MAX_CONDITION_DEPTH = 16
    const val MAX_RULES_PER_PLUGIN = 256

    private class BudgetExceededException : RuntimeException(null, null, false, false)

    private class StepBudget(private val limit: Int) {
        private var remaining = limit

        fun consume() {
            if (--remaining < 0) throw BudgetExceededException()
        }
    }

    private class BudgetedCharSequence(
        private val delegate: CharSequence,
        private val budget: StepBudget,
    ) : CharSequence {
        override val length: Int
            get() = delegate.length

        override fun get(index: Int): Char {
            budget.consume()
            return delegate[index]
        }

        override fun subSequence(startIndex: Int, endIndex: Int): CharSequence =
            BudgetedCharSequence(delegate.subSequence(startIndex, endIndex), budget)

        override fun toString(): String = delegate.toString()
    }

    fun containsMatch(
        regex: Regex,
        input: String,
        maxInputLength: Int = MAX_INPUT_LENGTH,
        maxSteps: Int = MAX_MATCH_STEPS,
    ): Boolean {
        if (maxSteps <= 0) return false
        val bounded = if (input.length > maxInputLength) input.substring(0, maxInputLength) else input
        val sequence = BudgetedCharSequence(bounded, StepBudget(maxSteps))
        return try {
            regex.containsMatchIn(sequence)
        } catch (_: BudgetExceededException) {
            false
        } catch (_: IllegalArgumentException) {
            false
        } catch (_: IndexOutOfBoundsException) {
            false
        }
    }

    fun replace(
        regex: Regex,
        input: String,
        replacement: String,
        maxInputLength: Int = MAX_INPUT_LENGTH,
        maxSteps: Int = MAX_MATCH_STEPS,
    ): String {
        if (maxSteps <= 0 || input.length > maxInputLength) return input
        val sequence = BudgetedCharSequence(input, StepBudget(maxSteps))
        return try {
            regex.replace(sequence, replacement)
        } catch (_: BudgetExceededException) {
            input
        } catch (_: IllegalArgumentException) {
            input
        } catch (_: IndexOutOfBoundsException) {
            input
        }
    }
}

/** Patterns are content keys: editing/deleting a rule cannot reuse another rule's matcher.
 * Invalid or oversized patterns are cached too; malformed rules must not throw once per video/danmaku.
 */
internal class CompiledRegexCache(
    private val capacity: Int = 128,
    private val maxPatternLength: Int = RuleRegexBudget.MAX_PATTERN_LENGTH,
    private val compile: (String) -> Regex = { Regex(it) },
) {
    private data class Entry(val regex: Regex?)
    private val entries = LruCache<String, Entry>(capacity.coerceAtLeast(1))

    @Synchronized
    fun get(pattern: String): Regex? {
        if (pattern.length > maxPatternLength) return null
        entries.get(pattern)?.let { return it.regex }
        val compiled = try { compile(pattern) } catch (_: IllegalArgumentException) { null }
        entries.put(pattern, Entry(compiled))
        return compiled
    }
}
