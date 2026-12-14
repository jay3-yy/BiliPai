package com.android.purebilibili.danmaku.engine

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.View
import kotlin.math.abs

data class DisplayRefreshMode(
    val modeId: Int,
    val refreshRateHz: Float,
    val width: Int,
    val height: Int,
)

/**
 * 弹幕播放期间应维持的刷新率。
 * 手动锁定的显示模式保持该模式；自动模式取当前分辨率下的最高档，
 * 避免把另一套分辨率的高刷模式一起投进去。
 */
fun resolvePinnedDisplayRefreshRateHz(
    activeMode: DisplayRefreshMode?,
    supportedModes: List<DisplayRefreshMode>,
    preferredDisplayModeId: Int,
): Float {
    if (preferredDisplayModeId != 0) {
        val locked = supportedModes.firstOrNull { it.modeId == preferredDisplayModeId }
        if (locked != null && locked.refreshRateHz.isFinite() && locked.refreshRateHz > 1f) {
            return locked.refreshRateHz
        }
    }
    val active = activeMode ?: return 0f
    val peak = supportedModes
        .asSequence()
        .filter { mode ->
            samePanelSize(mode, active) &&
                mode.refreshRateHz.isFinite() &&
                mode.refreshRateHz > 1f
        }
        .maxOfOrNull { it.refreshRateHz }
    return peak ?: active.refreshRateHz.takeIf { it.isFinite() && it > 1f } ?: 0f
}

/**
 * 播放期间要锁定的显示模式。用户已经指定模式时不覆盖。
 * 返回 0 表示保持现状。同一块屏幕的横竖两种登记都算同一组。
 */
fun resolvePlaybackDisplayModeId(
    targetRefreshRateHz: Float,
    activeMode: DisplayRefreshMode?,
    supportedModes: List<DisplayRefreshMode>,
    userLockedModeId: Int,
): Int {
    if (userLockedModeId != 0 || activeMode == null || !targetRefreshRateHz.isFinite() || targetRefreshRateHz <= 1f) {
        return 0
    }
    return supportedModes
        .asSequence()
        .filter { mode ->
            samePanelSize(mode, activeMode) &&
                mode.refreshRateHz.isFinite() &&
                mode.refreshRateHz > 1f &&
                abs(mode.refreshRateHz - targetRefreshRateHz) <= 1.5f
        }
        .minByOrNull { abs(it.refreshRateHz - targetRefreshRateHz) }
        ?.modeId
        ?: 0
}

private fun samePanelSize(mode: DisplayRefreshMode, active: DisplayRefreshMode): Boolean =
    (mode.width == active.width && mode.height == active.height) ||
        (mode.width == active.height && mode.height == active.width)

/**
 * 同一档位的微小抖动（如 23.976 与 24）保持原值，短暂读到 0 也保持上一次有效值。
 * 24 与 25 要分开，避免 25fps 一直按 24fps 升到最高档。
 */
fun stabilizeVideoFrameRateHz(previousHz: Float, nextHz: Float): Float {
    val next = nextHz.takeIf { it.isFinite() && it > 1f } ?: 0f
    val previous = previousHz.takeIf { it.isFinite() && it > 1f } ?: 0f
    if (next <= 1f) return previous
    if (previous <= 1f) return next
    return if (abs(previous - next) <= 0.5f) previous else next
}

/** 普通播放的刷新率下限。再低就会让滚动弹幕发糊。 */
const val DANMAKU_REFRESH_FLOOR_HZ = 60f

/** IDLE releases the display request without stopping the renderer or its next wake-up. */
enum class DanmakuRenderLoad { IDLE, ACTIVE, SPARSE }

/** 播放时刷新率。自动依据负载和弹幕密度调整，流畅优先最高档，省电限制在 60fps。 */
enum class DanmakuRefreshPreference {
    AUTO,
    POWER_SAVING,
    SMOOTH,
}

/** 只在当前分辨率有匹配档位时选 90Hz，避免要求面板合成不存在的模式。 */
fun resolveDanmakuPlaybackRefreshRateHz(
    pinnedDisplayRefreshRateHz: Float,
    preference: DanmakuRefreshPreference = DanmakuRefreshPreference.AUTO,
    sustainedJank: Boolean = false,
    sparseDanmaku: Boolean = false,
    supports90Hz: Boolean = false,
): Float {
    val peak = pinnedDisplayRefreshRateHz
    if (!peak.isFinite() || peak <= 1f) return 0f
    val saving = minOf(peak, DANMAKU_REFRESH_FLOOR_HZ)
    return when (preference) {
        DanmakuRefreshPreference.POWER_SAVING -> saving
        DanmakuRefreshPreference.SMOOTH -> peak
        DanmakuRefreshPreference.AUTO -> when {
            sustainedJank -> saving
            sparseDanmaku && supports90Hz -> minOf(peak, 90f)
            else -> peak
        }
    }
}

/** 高于 60Hz 的目标需要允许非无缝切换，否则从 60Hz 升到 120Hz 会被系统直接丢掉。 */
fun shouldForceDanmakuRefreshSwitch(targetFrameRateHz: Float): Boolean =
    targetFrameRateHz.isFinite() && targetFrameRateHz > DANMAKU_REFRESH_FLOOR_HZ + 1f

/**
 * 锁定的目标一律用「至少」，不再用精确约数把 60Hz 从 120Hz 拉下来。
 * 具体停在哪一档由显示模式决定；这里只阻止面板掉到目标以下。热档 30Hz 不锁定。
 * 没有「至少」的系统才退回精确约数。
 */
enum class DanmakuFrameRateVote {
    DEFAULT,
    EXACT,
    AT_LEAST,
}

fun resolveDanmakuFrameRateVote(
    targetFrameRateHz: Float,
    pinnedDisplayRefreshRateHz: Float,
    atLeastSupported: Boolean,
): DanmakuFrameRateVote {
    val aboveFloor = shouldForceDanmakuRefreshSwitch(targetFrameRateHz)
    if (!aboveFloor && !shouldLockDanmakuRefreshRate(targetFrameRateHz, pinnedDisplayRefreshRateHz)) {
        return DanmakuFrameRateVote.DEFAULT
    }
    // 精确 60Hz 会把 120Hz 面板无缝拉下来，之后再升回 120Hz 常常失败。
    val belowPeak = pinnedDisplayRefreshRateHz > targetFrameRateHz + 1.5f
    if (belowPeak && !atLeastSupported) return DanmakuFrameRateVote.DEFAULT
    return if (atLeastSupported) DanmakuFrameRateVote.AT_LEAST else DanmakuFrameRateVote.EXACT
}

/** 高于热档 30Hz 的目标需要锁定，不能再被系统取约数降到 24Hz。 */
fun shouldLockDanmakuRefreshRate(
    targetFrameRateHz: Float,
    pinnedDisplayRefreshRateHz: Float,
): Boolean = targetFrameRateHz.isFinite() &&
    targetFrameRateHz > 31f &&
    (pinnedDisplayRefreshRateHz <= 1f ||
        targetFrameRateHz <= pinnedDisplayRefreshRateHz + 1.5f)

/**
 * 设置还没读到时，窗口上已有、且不是本次播放写上的模式先当作锁定。
 * 设置读到之后以设置为准：自动（0）不再把窗口残留的播放模式当成用户锁定。
 */
fun resolveEffectiveUserDisplayModeId(
    settingsLoaded: Boolean,
    settingsModeId: Int,
    windowModeId: Int,
    windowModeIsPlaybackOverride: Boolean,
): Int {
    if (settingsLoaded) return settingsModeId
    if (windowModeId != 0 && !windowModeIsPlaybackOverride) return windowModeId
    return 0
}

fun View.pinnedDisplayRefreshRateHz(preferredDisplayModeId: Int? = null): Float {
    val currentDisplay = display ?: return 0f
    val preferredId = if (preferredDisplayModeId != null) {
        preferredDisplayModeId
    } else {
        val activity = context.findHostActivity()
        val windowModeId = activity?.window?.attributes?.preferredDisplayModeId ?: 0
        if (activity != null && PlaybackDisplayModeOverride.isPlaybackOverride(activity, windowModeId)) {
            0
        } else {
            windowModeId
        }
    }
    val active = currentDisplay.mode
    return resolvePinnedDisplayRefreshRateHz(
        activeMode = DisplayRefreshMode(
            modeId = active.modeId,
            refreshRateHz = active.refreshRate,
            width = active.physicalWidth,
            height = active.physicalHeight,
        ),
        supportedModes = currentDisplay.supportedModes.map { mode ->
            DisplayRefreshMode(
                modeId = mode.modeId,
                refreshRateHz = mode.refreshRate,
                width = mode.physicalWidth,
                height = mode.physicalHeight,
            )
        },
        preferredDisplayModeId = preferredId,
    )
}

fun View.playbackDisplayModeIdFor(targetRefreshRateHz: Float, userLockedModeId: Int): Int {
    val currentDisplay = display ?: return 0
    val active = currentDisplay.mode
    return resolvePlaybackDisplayModeId(
        targetRefreshRateHz = targetRefreshRateHz,
        activeMode = DisplayRefreshMode(
            modeId = active.modeId,
            refreshRateHz = active.refreshRate,
            width = active.physicalWidth,
            height = active.physicalHeight,
        ),
        supportedModes = currentDisplay.supportedModes.map { mode ->
            DisplayRefreshMode(
                modeId = mode.modeId,
                refreshRateHz = mode.refreshRate,
                width = mode.physicalWidth,
                height = mode.physicalHeight,
            )
        },
        userLockedModeId = userLockedModeId,
    )
}

/**
 * 弹幕播放期间把窗口留在目标刷新率对应的那一档，避免表面投票和系统高刷提升来回抢。
 * 多个宿主同时要求时取更高的一档。只在用户处于自动模式时建立覆盖，全部退出后回到自动（0）。
 */
object PlaybackDisplayModeOverride {
    private class Hold(
        val previousModeId: Int,
        val requests: MutableMap<Any, ModeRequest> = mutableMapOf(),
    )

    private class ModeRequest(val modeId: Int, val refreshHz: Float)

    private val holds = HashMap<Activity, Hold>()
    private val lastAppliedModeId = HashMap<Activity, Int>()

    fun isPlaybackOverride(activity: Activity, modeId: Int): Boolean {
        val hold = holds[activity] ?: return false
        return modeId != 0 && hold.requests.values.any { it.modeId == modeId }
    }

    fun isActive(activity: Activity): Boolean = holds.containsKey(activity)

    /** 用户改成固定显示模式时丢掉播放覆盖，不再把窗口恢复成进入播放前的自动模式。 */
    fun abandon(activity: Activity) {
        holds.remove(activity)
        lastAppliedModeId.remove(activity)
    }

    fun update(activity: Activity, owner: Any, modeId: Int, refreshHz: Float) {
        if (activity.isDestroyed) {
            drop(activity)
            return
        }
        if (modeId == 0) {
            clear(activity, owner)
            return
        }
        val existing = holds[activity]
        val current = existing?.requests?.get(owner)
        if (current != null && current.modeId == modeId && current.refreshHz == refreshHz) {
            val attrs = activity.window.attributes
            if (attrs.preferredDisplayModeId == modeId && attrs.preferredRefreshRate == 0f) return
        }
        // 能进到这里说明用户是自动模式。退出时回到 0，不把窗口上残留的播放模式记成原选择。
        val hold = existing ?: Hold(previousModeId = 0).also { holds[activity] = it }
        hold.requests[owner] = ModeRequest(modeId, refreshHz)
        applyChosen(activity, hold)
    }

    fun clear(activity: Activity, owner: Any) {
        if (activity.isDestroyed) {
            drop(activity)
            return
        }
        val hold = holds[activity] ?: return
        hold.requests.remove(owner)
        applyChosen(activity, hold)
    }

    private fun drop(activity: Activity) {
        holds.remove(activity)
        lastAppliedModeId.remove(activity)
    }

    private fun applyChosen(activity: Activity, hold: Hold) {
        val chosen = hold.requests.values.maxByOrNull { it.refreshHz }
        if (chosen == null) {
            val currentModeId = activity.window.attributes.preferredDisplayModeId
            if (lastAppliedModeId[activity] == currentModeId) {
                applyMode(activity, hold.previousModeId)
            }
            holds.remove(activity)
            lastAppliedModeId.remove(activity)
        } else {
            applyMode(activity, chosen.modeId)
            lastAppliedModeId[activity] = chosen.modeId
        }
    }

    private fun applyMode(activity: Activity, modeId: Int) {
        val attrs = activity.window.attributes
        if (attrs.preferredDisplayModeId == modeId && attrs.preferredRefreshRate == 0f) return
        activity.window.attributes = attrs.apply {
            preferredDisplayModeId = modeId
            preferredRefreshRate = 0f
        }
    }
}

tailrec fun Context.findHostActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findHostActivity()
    else -> null
}
