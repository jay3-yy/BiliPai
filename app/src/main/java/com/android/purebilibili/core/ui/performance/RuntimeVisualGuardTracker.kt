package com.android.purebilibili.core.ui.performance

import androidx.metrics.performance.FrameData
import com.android.purebilibili.core.ui.adaptive.DeviceThermalTier
import com.android.purebilibili.core.ui.adaptive.MotionTier
import com.android.purebilibili.core.ui.adaptive.RuntimeVisualGuardDecision
import com.android.purebilibili.core.ui.adaptive.applyThermalTierToVisualGuardDecision
import com.android.purebilibili.core.ui.adaptive.isRuntimeVisualGuardHighJankWindow
import com.android.purebilibili.core.ui.adaptive.isRuntimeVisualGuardTrackedStateKey
import com.android.purebilibili.core.ui.adaptive.mergeRuntimeVisualGuardDecisions
import com.android.purebilibili.core.ui.adaptive.resolveRuntimeVisualGuardDecision
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

internal const val VIDEO_CARD_TRANSITION_JANK_STATE = "VideoCardTransition"
internal const val RUNTIME_VISUAL_GUARD_MIN_FRAME_COUNT = 12

/**
 * 同时保留的信号窗口上限。`home:feed:<category>` 会随分类数增长，
 * 超过上限时淘汰最久未更新且已结算的窗口，避免 map 无限膨胀。
 */
internal const val RUNTIME_VISUAL_GUARD_MAX_TRACKED_SIGNALS = 24

internal class RuntimeVisualGuardTracker(
    baseTier: MotionTier = MotionTier.Normal,
    enabled: Boolean = true,
    private val minimumFrameCount: Int = RUNTIME_VISUAL_GUARD_MIN_FRAME_COUNT,
) {
    /** JankStats 回调固定在主线程，但 [setBaseTier] / [setEnabled] 来自组合，故加 volatile。 */
    @Volatile
    private var baseTier: MotionTier = baseTier

    @Volatile
    private var enabled: Boolean = enabled

    @Volatile
    private var thermalTier: DeviceThermalTier = DeviceThermalTier.NORMAL

    @Volatile
    private var lowEndDevice: Boolean = false

    private val _decision = MutableStateFlow(normalDecision())
    val decision: StateFlow<RuntimeVisualGuardDecision> = _decision.asStateFlow()

    /** 每个 jank 打点一个独立窗口：竖滑与横滑同帧共存时不会互相污染分母。 */
    private val signals = LinkedHashMap<String, SignalWindow>()
    private var openWindowCount = 0
    private var currentFrameSeq = 0L

    /**
     * JankStats 是 Activity 级别的，但守卫决策是进程级别的。Activity 切换时旧页面
     * 的 onStop 可能晚于新页面的 onStart，必须以会话所有权拒绝旧回调和旧清理。
     */
    private var activeSession: Any? = null

    private class SignalWindow {
        var activeValue: String? = null
        var frameCount = 0
        var jankyFrameCount = 0
        var consecutiveHighJankWindows = 0
        var lastDowngradeAtMs: Long? = null
        var downgraded = false
        var forceLowBlurBudget = false
        var lastTouchedAtMs = 0L
        var lastSeenFrameSeq = 0L

        val hasOpenWindow: Boolean get() = activeValue != null
    }

    /**
     * 设备基线档位。进程单例在 Activity 之前就已加载，因此不能在构造期读取
     * `WindowWidthSizeClass`；改由组合根在宽度变化时注入（折叠屏展开/分屏也会跟随）。
     */
    fun setBaseTier(tier: MotionTier) {
        if (baseTier == tier) return
        baseTier = tier
        publish()
    }

    fun setEnabled(value: Boolean) {
        if (enabled == value) return
        enabled = value
        if (!value) {
            signals.clear()
            openWindowCount = 0
            _decision.value = normalDecision()
        } else {
            publish()
        }
    }

    /** 主动同步设备散热/省电档位，在撞热墙掉帧前先行收敛模糊与高耗电特效预算。 */
    fun setThermalTier(tier: DeviceThermalTier) {
        if (thermalTier == tier) return
        thermalTier = tier
        publish()
    }

    /** 标记老旧 / 低端硬件基线：视觉守卫开启时直接以低模糊预算起步，无需等连续掉帧才降档。 */
    fun setLowEndDevice(value: Boolean) {
        if (lowEndDevice == value) return
        lowEndDevice = value
        publish()
    }

    /** 仅切换会话所有权并清空采样窗口，保留降级记账（给需要跨会话保持降级的调用方）。 */
    fun activateSession(session: Any) {
        if (activeSession === session) return
        discardActiveWindow()
        activeSession = session
    }

    /**
     * 会话级重置：进入一个新的用户交互会话（详情页读取会话、首页滚动会话等）时，
     * 一并清掉**跨会话累积的降级状态**。
     */
    fun beginSession(session: Any) {
        if (activeSession === session) return
        discardActiveWindow()
        resetDowngradeHistory()
        activeSession = session
    }

    /** 清空所有会话的降级记账（惩罚历史），保留采样窗口结构本身。 */
    fun resetDowngradeHistory() {
        for (window in signals.values) {
            window.activeValue = null
            window.frameCount = 0
            window.jankyFrameCount = 0
            window.consecutiveHighJankWindows = 0
            window.lastDowngradeAtMs = null
            window.downgraded = false
            window.forceLowBlurBudget = false
            window.lastSeenFrameSeq = 0L
        }
        openWindowCount = 0
        publish()
    }

    fun onFrame(session: Any, frameData: FrameData, nowMs: Long) {
        if (activeSession !== session) return
        onFrame(frameData = frameData, nowMs = nowMs)
    }

    fun onFrame(frameData: FrameData, nowMs: Long) {
        if (!enabled) return
        val states = frameData.states
        val stateCount = states.size
        if (stateCount == 0 && openWindowCount == 0) return

        currentFrameSeq += 1L
        val frameSeq = currentFrameSeq
        var hasTracked = false
        var decisionDirty = false

        for (index in 0 until stateCount) {
            val state = states[index]
            if (isRuntimeVisualGuardTrackedStateKey(state.key)) {
                hasTracked = true
                if (
                    accumulate(
                        key = state.key,
                        stateValue = state.value,
                        isJank = frameData.isJank,
                        nowMs = nowMs,
                        frameSeq = frameSeq,
                    )
                ) {
                    decisionDirty = true
                }
            }
        }
        if (!hasTracked && openWindowCount == 0) return

        if (openWindowCount > 0) {
            for ((key, window) in signals) {
                if (window.hasOpenWindow && window.lastSeenFrameSeq != frameSeq) {
                    if (finishWindow(key, nowMs)) {
                        decisionDirty = true
                    }
                }
            }
        }

        if (signals.size > RUNTIME_VISUAL_GUARD_MAX_TRACKED_SIGNALS) {
            evictStaleSignals()
        }
        if (decisionDirty) {
            publish()
        }
    }

    /** 测试入口：单信号简写，语义等价于卡片转场打点。 */
    internal fun onFrame(tracked: Boolean, isJank: Boolean, nowMs: Long) {
        onFrame(
            stateValue = if (tracked) "Tracked" else null,
            isJank = isJank,
            nowMs = nowMs,
        )
    }

    /** 测试入口：单信号简写，语义等价于卡片转场打点。 */
    internal fun onFrame(stateValue: String?, isJank: Boolean, nowMs: Long) {
        if (!enabled) return
        val key = VIDEO_CARD_TRANSITION_JANK_STATE
        var decisionDirty = false
        if (stateValue.isNullOrBlank()) {
            if (signals[key]?.hasOpenWindow == true) {
                decisionDirty = finishWindow(key, nowMs)
            }
        } else {
            currentFrameSeq += 1L
            decisionDirty = accumulate(
                key = key,
                stateValue = stateValue,
                isJank = isJank,
                nowMs = nowMs,
                frameSeq = currentFrameSeq,
            )
        }
        if (decisionDirty) {
            publish()
        }
    }

    fun discardActiveWindow() {
        if (openWindowCount == 0) return
        for (window in signals.values) {
            window.activeValue = null
            window.frameCount = 0
            window.jankyFrameCount = 0
        }
        openWindowCount = 0
    }

    fun discardActiveWindow(session: Any) {
        if (activeSession !== session) return
        discardActiveWindow()
        activeSession = null
    }

    private fun accumulate(
        key: String,
        stateValue: String,
        isJank: Boolean,
        nowMs: Long,
        frameSeq: Long,
    ): Boolean {
        val window = signals.getOrPut(key) { SignalWindow() }
        var decisionDirty = false
        // 同一信号内 state 值切换（Opening → Returning）也算一个窗口结束。
        if (window.activeValue != null && window.activeValue != stateValue) {
            decisionDirty = finishWindow(key, nowMs)
        }
        if (window.activeValue == null) {
            openWindowCount += 1
        }
        window.activeValue = stateValue
        window.frameCount += 1
        if (isJank) window.jankyFrameCount += 1
        window.lastTouchedAtMs = nowMs
        window.lastSeenFrameSeq = frameSeq
        return decisionDirty
    }

    private fun finishWindow(key: String, nowMs: Long): Boolean {
        val window = signals[key] ?: return false
        val frameCount = window.frameCount
        val jankyFrameCount = window.jankyFrameCount
        if (window.activeValue != null) {
            window.activeValue = null
            openWindowCount = (openWindowCount - 1).coerceAtLeast(0)
        }
        window.frameCount = 0
        window.jankyFrameCount = 0
        window.lastTouchedAtMs = nowMs
        if (frameCount < minimumFrameCount) return false

        val previousDowngraded = window.downgraded
        val previousLowBlur = window.forceLowBlurBudget
        val previousDowngradeAt = window.lastDowngradeAtMs

        val jankPercent = jankyFrameCount * 100f / frameCount
        if (window.downgraded) {
            val resolved = resolveRuntimeVisualGuardDecision(
                enabled = enabled,
                baseTier = baseTier,
                rollingJankPercent = jankPercent,
                consecutiveHighJankWindows = 0,
                lastDowngradeAtMs = window.lastDowngradeAtMs,
                nowMs = nowMs,
            )
            if (resolved.downgraded) {
                window.applyDowngraded(resolved)
            } else {
                window.clearDowngrade()
            }
        } else {
            window.consecutiveHighJankWindows = if (isRuntimeVisualGuardHighJankWindow(jankPercent)) {
                window.consecutiveHighJankWindows + 1
            } else {
                0
            }
            val resolved = resolveRuntimeVisualGuardDecision(
                enabled = enabled,
                baseTier = baseTier,
                rollingJankPercent = jankPercent,
                consecutiveHighJankWindows = window.consecutiveHighJankWindows,
                lastDowngradeAtMs = null,
                nowMs = nowMs,
            )
            window.lastDowngradeAtMs = resolved.nextLastDowngradeAtMs
            window.downgraded = resolved.downgraded
            window.forceLowBlurBudget = resolved.forceLowBlurBudget
        }

        val recoveredAny = recoverExpiredSignalsFromCompletedWindow(jankPercent = jankPercent, nowMs = nowMs)
        return recoveredAny ||
            window.downgraded != previousDowngraded ||
            window.forceLowBlurBudget != previousLowBlur ||
            window.lastDowngradeAtMs != previousDowngradeAt
    }

    private fun SignalWindow.applyDowngraded(resolved: RuntimeVisualGuardDecision) {
        downgraded = resolved.downgraded
        forceLowBlurBudget = resolved.forceLowBlurBudget
        lastDowngradeAtMs = resolved.nextLastDowngradeAtMs ?: lastDowngradeAtMs
    }

    private fun SignalWindow.clearDowngrade() {
        lastDowngradeAtMs = null
        consecutiveHighJankWindows = 0
        downgraded = false
        forceLowBlurBudget = false
    }

    /**
     * 触发按信号独立统计，但恢复证据可以来自任意同类交互。否则用户离开一次掉帧的
     * 首页分类后，那个不再出现的 key 会永久把全局档位锁在 Reduced。
     */
    private fun recoverExpiredSignalsFromCompletedWindow(jankPercent: Float, nowMs: Long): Boolean {
        var changed = false
        for (candidate in signals.values) {
            if (!candidate.downgraded) continue
            val resolved = resolveRuntimeVisualGuardDecision(
                enabled = enabled,
                baseTier = baseTier,
                rollingJankPercent = jankPercent,
                consecutiveHighJankWindows = 0,
                lastDowngradeAtMs = candidate.lastDowngradeAtMs,
                nowMs = nowMs,
            )
            if (!resolved.downgraded) {
                candidate.clearDowngrade()
                changed = true
            }
        }
        return changed
    }

    /** 只淘汰没有开着窗口、且最久未更新的信号，避免误删正在统计的交互。 */
    private fun evictStaleSignals() {
        if (signals.size <= RUNTIME_VISUAL_GUARD_MAX_TRACKED_SIGNALS) return
        val evictable = signals.entries
            .filter { !it.value.hasOpenWindow && !it.value.downgraded }
            .sortedBy { it.value.lastTouchedAtMs }
        var overflow = signals.size - RUNTIME_VISUAL_GUARD_MAX_TRACKED_SIGNALS
        for (entry in evictable) {
            if (overflow <= 0) break
            signals.remove(entry.key)
            overflow -= 1
        }
    }

    private fun publish() {
        if (!enabled) {
            val next = normalDecision()
            if (_decision.value != next) _decision.value = next
            return
        }
        var hasDowngraded = false
        for (window in signals.values) {
            if (window.downgraded) {
                hasDowngraded = true
                break
            }
        }
        val merged = if (!hasDowngraded) {
            normalDecision()
        } else {
            val downgradedDecisions = ArrayList<RuntimeVisualGuardDecision>()
            for (window in signals.values) {
                if (window.downgraded) {
                    downgradedDecisions.add(
                        RuntimeVisualGuardDecision(
                            effectiveMotionTier = MotionTier.Reduced,
                            forceLowBlurBudget = window.forceLowBlurBudget,
                            downgraded = true,
                            nextLastDowngradeAtMs = window.lastDowngradeAtMs,
                        )
                    )
                }
            }
            mergeRuntimeVisualGuardDecisions(downgradedDecisions, baseTier)
        }
        val thermalAdjusted = applyThermalTierToVisualGuardDecision(
            jankDecision = merged,
            thermalTier = thermalTier,
            enabled = enabled,
        )
        val next = if (lowEndDevice) {
            thermalAdjusted.copy(
                effectiveMotionTier = MotionTier.Reduced,
                forceLowBlurBudget = true,
            )
        } else {
            thermalAdjusted
        }
        if (_decision.value != next) {
            _decision.value = next
        }
    }

    private fun normalDecision() = RuntimeVisualGuardDecision(
        effectiveMotionTier = baseTier,
        forceLowBlurBudget = false,
        downgraded = false,
        nextLastDowngradeAtMs = null,
    )
}

internal val AppRuntimeVisualGuardTracker = RuntimeVisualGuardTracker()
