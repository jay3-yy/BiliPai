package com.android.purebilibili.core.ui.liquidglass.popup

import androidx.compose.runtime.Immutable

/**
 * 同窗玻璃弹窗的生命周期状态机：
 * 保证任何中断、重入（开到一半关闭、关到一半重开）或异常清理路径下，
 * 源锚点按钮的可见性都不会卡死在隐藏态。
 */
enum class AnchorMorphPhase {
    CLOSED,
    OPENING,
    OPEN,
    CLOSING,
}

@Immutable
data class AnchorMorphSnapshot(
    val phase: AnchorMorphPhase = AnchorMorphPhase.CLOSED,
    val progress: Float = 0f,
    val generation: Int = 0,
    val interrupted: Boolean = false,
) {
    /** 仅在弹窗实际接管源控件融合动画期间隐藏源控件，关闭或中断完结后立即恢复。 */
    val sourceControlVisible: Boolean
        get() = phase == AnchorMorphPhase.CLOSED

    val overlayMounted: Boolean
        get() = phase != AnchorMorphPhase.CLOSED
}

class AnchorMorphStateMachine(
    initial: AnchorMorphSnapshot = AnchorMorphSnapshot(),
) {
    var snapshot: AnchorMorphSnapshot = initial
        private set

    fun requestOpen(): AnchorMorphSnapshot {
        val current = snapshot
        if (current.phase == AnchorMorphPhase.OPEN || current.phase == AnchorMorphPhase.OPENING) {
            return current
        }
        val retargeting = current.phase == AnchorMorphPhase.CLOSING
        snapshot = AnchorMorphSnapshot(
            phase = AnchorMorphPhase.OPENING,
            progress = if (retargeting) current.progress.coerceIn(0f, 1f) else 0f,
            generation = current.generation + 1,
            interrupted = retargeting,
        )
        return snapshot
    }

    fun requestClose(): AnchorMorphSnapshot {
        val current = snapshot
        if (current.phase == AnchorMorphPhase.CLOSED || current.phase == AnchorMorphPhase.CLOSING) {
            return current
        }
        val retargeting = current.phase == AnchorMorphPhase.OPENING
        snapshot = AnchorMorphSnapshot(
            phase = AnchorMorphPhase.CLOSING,
            progress = if (retargeting) current.progress.coerceIn(0f, 1f) else 1f,
            generation = current.generation + 1,
            interrupted = retargeting,
        )
        return snapshot
    }

    fun onProgress(progress: Float): AnchorMorphSnapshot {
        val clamped = progress.coerceIn(0f, 1f)
        val current = snapshot
        snapshot = when (current.phase) {
            AnchorMorphPhase.OPENING -> if (clamped >= 0.999f) {
                current.copy(phase = AnchorMorphPhase.OPEN, progress = 1f, interrupted = false)
            } else {
                current.copy(progress = clamped)
            }
            AnchorMorphPhase.CLOSING -> if (clamped <= 0.001f) {
                current.copy(phase = AnchorMorphPhase.CLOSED, progress = 0f, interrupted = false)
            } else {
                current.copy(progress = clamped)
            }
            else -> current
        }
        return snapshot
    }

    /** 窗口销毁、屏幕旋转或宿主清理时的强制兜底：立即可见并卸载覆盖层。 */
    fun forceReset(): AnchorMorphSnapshot {
        snapshot = AnchorMorphSnapshot(
            phase = AnchorMorphPhase.CLOSED,
            progress = 0f,
            generation = snapshot.generation + 1,
            interrupted = false,
        )
        return snapshot
    }
}
