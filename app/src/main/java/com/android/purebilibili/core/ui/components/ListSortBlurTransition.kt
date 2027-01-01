package com.android.purebilibili.core.ui.components

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.core.ui.LocalComponentMotionEnabled
import com.android.purebilibili.core.ui.LocalSystemReduceMotion
import com.android.purebilibili.core.ui.motion.AppMotionEasing
import com.android.purebilibili.core.ui.performance.isLowBlurBudgetForced
import com.android.purebilibili.core.ui.transition.BlurRenderEffectCache

private const val LIST_SORT_BLUR_OUT_MS = 140
private const val LIST_SORT_BLUR_CLEAR_MS = 380
private const val LIST_SORT_MAX_BLUR_DP = 18f
private const val LIST_SORT_EXIT_SHIFT_DP = 6f
private const val LIST_SORT_ENTER_SHIFT_DP = 14f
private const val LIST_SORT_MAX_ALPHA_DROP = 0.40f
private const val LIST_SORT_ALPHA_TAIL_START = 0.08f
private const val LIST_SORT_MAX_SCALE_DROP = 0.032f
private const val LIST_SORT_SETTLED_EPSILON = 0.001f

private val ListSortBlurOutSpec = tween<Float>(
    durationMillis = LIST_SORT_BLUR_OUT_MS,
    easing = AppMotionEasing.EmphasizedExit,
)

private val ListSortBlurFocusInSpec = tween<Float>(
    durationMillis = LIST_SORT_BLUR_CLEAR_MS,
    easing = AppMotionEasing.IosEaseInOut,
)

internal data class ListSortBlurVisualFrame(
    val alpha: Float,
    val translationYDp: Float,
    val scale: Float,
    val blurRadiusDp: Float,
)

internal fun resolveListSortDirection(descending: Boolean): Int =
    if (descending) -1 else 1

/**
 * 列表正倒序与排序切换的光学柔焦帧参数：
 * - [progress] = 0f 为完全清晰静止态，1f 为峰值虚化态；
 * - 模糊使用 [AppMotionEasing.StandardEaseOut]（上凸缓出）：在 progress 1→0 过程中
 *   前中段保留充足虚化景深，中后段再丝滑清焦，避免刚起跑就骤降到不可见；
 * - 透明度略早于尾段回满 1f，避免末帧卡片文字发灰；
 * - 低模糊预算或不支持 RenderEffect 时仅保留淡入、轻缩放与方向微位移。
 */
internal fun resolveListSortBlurVisualFrame(
    progress: Float,
    direction: Int,
    blurAllowed: Boolean,
    exiting: Boolean = false,
): ListSortBlurVisualFrame {
    if (!progress.isFinite() || progress <= LIST_SORT_SETTLED_EPSILON) {
        return ListSortBlurVisualFrame(
            alpha = 1f,
            translationYDp = 0f,
            scale = 1f,
            blurRadiusDp = 0f,
        )
    }
    val p = progress.coerceIn(0f, 1f)
    val clampedDirection = direction.coerceIn(-1, 1)
    val alphaProgress = (
        (p - LIST_SORT_ALPHA_TAIL_START) / (1f - LIST_SORT_ALPHA_TAIL_START)
    ).coerceIn(0f, 1f)
    val shiftDp = if (exiting) -LIST_SORT_EXIT_SHIFT_DP else LIST_SORT_ENTER_SHIFT_DP
    val blurDp = if (blurAllowed) {
        LIST_SORT_MAX_BLUR_DP * AppMotionEasing.StandardEaseOut.transform(p)
    } else {
        0f
    }
    return ListSortBlurVisualFrame(
        alpha = 1f - LIST_SORT_MAX_ALPHA_DROP * alphaProgress,
        translationYDp = shiftDp * clampedDirection * p,
        scale = 1f - LIST_SORT_MAX_SCALE_DROP * p,
        blurRadiusDp = blurDp,
    )
}

@Composable
internal fun isListSortBlurMotionEnabled(): Boolean =
    !LocalSystemReduceMotion.current && LocalComponentMotionEnabled.current

internal fun resolveCommentSortBlurTransitionEnabled(
    settingEnabled: Boolean,
    systemReduceMotion: Boolean = false,
    componentMotionEnabled: Boolean = true,
): Boolean = settingEnabled && !systemReduceMotion && componentMotionEnabled

@Composable
internal fun rememberCommentSortBlurTransitionEnabled(): Boolean {
    val context = androidx.compose.ui.platform.LocalContext.current
    val enabled by remember(context) {
        com.android.purebilibili.core.store.SettingsManager.getCommentSortBlurEnabled(context)
    }.collectAsStateWithLifecycle(initialValue = true)
    return enabled
}

/**
 * 统一的列表排序 / 正倒序切换虚化柔焦过渡：
 * - 仅在用户主动切换 [sortKey] 时触发，首次进入或切换 [scopeKey]（分区/收藏夹/页面）不播放；
 * - 本地同步重排直接进入峰值柔焦，并随 [IosEaseInOut] 与 [StandardEaseOut] 模糊保留曲线平滑清焦入位；
 * - 异步网络重载在 [loading] 期间柔和虚化掩护旧列表，新序就绪后确保触达完整柔焦再清晰落位；
 * - 全部逐帧值均延后在 `graphicsLayer` 读取，空闲时彻底清零 `renderEffect`，不常驻离屏层。
 */
@Composable
internal fun rememberListSortBlurTransitionModifier(
    sortKey: Any?,
    scopeKey: Any? = Unit,
    direction: Int = 1,
    loading: Boolean = false,
    enabled: Boolean = true,
): Modifier {
    val motionEnabled = enabled && isListSortBlurMotionEnabled()
    val blurAllowed = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !isLowBlurBudgetForced()
    val blurCache = remember { BlurRenderEffectCache() }
    val progress = remember(scopeKey) { Animatable(0f) }
    var previousSortKey by remember(scopeKey) { mutableStateOf(sortKey) }
    var activeDirection by remember(scopeKey) { mutableIntStateOf(direction) }
    var isExitingPhase by remember(scopeKey) { mutableStateOf(false) }
    var awaitingLoadSettlement by remember(scopeKey) { mutableStateOf(false) }

    LaunchedEffect(sortKey, scopeKey, loading, motionEnabled) {
        if (!motionEnabled) {
            previousSortKey = sortKey
            awaitingLoadSettlement = false
            isExitingPhase = false
            if (progress.value != 0f) {
                progress.snapTo(0f)
            }
            return@LaunchedEffect
        }
        val sortChanged = sortKey != previousSortKey
        if (sortChanged) {
            previousSortKey = sortKey
            activeDirection = direction
        }
        when {
            sortChanged && loading -> {
                awaitingLoadSettlement = true
                isExitingPhase = true
                progress.animateTo(
                    targetValue = 1f,
                    animationSpec = ListSortBlurOutSpec,
                )
            }
            loading && progress.value > LIST_SORT_SETTLED_EPSILON -> {
                // 清焦尚未完成时 loading 翻为 true（例如点击头像先切 key、下一帧才置 loading），
                // 保持等待态并在加载完成后清焦，防止协程取消导致 progress 永久停留在模糊态。
                awaitingLoadSettlement = true
                isExitingPhase = true
                if (progress.value < 0.99f) {
                    progress.animateTo(
                        targetValue = 1f,
                        animationSpec = ListSortBlurOutSpec,
                    )
                }
            }
            sortChanged -> {
                awaitingLoadSettlement = false
                isExitingPhase = false
                progress.snapTo(1f)
                // 等待重排后的首帧完成测量，避免第一帧吃掉虚化清焦起跑。
                withFrameNanos { }
                progress.animateTo(
                    targetValue = 0f,
                    animationSpec = ListSortBlurFocusInSpec,
                )
            }
            !loading && (awaitingLoadSettlement || progress.value > LIST_SORT_SETTLED_EPSILON) -> {
                // 非加载态下只要存在等待标记或残留模糊，一律完成清焦归零，杜绝永久模糊。
                awaitingLoadSettlement = false
                if (isExitingPhase && progress.value < 0.92f) {
                    progress.snapTo(1f)
                }
                isExitingPhase = false
                withFrameNanos { }
                progress.animateTo(
                    targetValue = 0f,
                    animationSpec = ListSortBlurFocusInSpec,
                )
            }
        }
    }

    if (!motionEnabled) return Modifier
    return Modifier.graphicsLayer {
        val raw = progress.value.coerceIn(0f, 1f)
        if (raw > LIST_SORT_SETTLED_EPSILON) {
            val frame = resolveListSortBlurVisualFrame(
                progress = raw,
                direction = activeDirection,
                blurAllowed = blurAllowed,
                exiting = isExitingPhase,
            )
            alpha = frame.alpha
            translationY = frame.translationYDp * density
            scaleX = frame.scale
            scaleY = frame.scale
            renderEffect = if (frame.blurRadiusDp > 0.05f) {
                blurCache.resolve(frame.blurRadiusDp * density)
            } else {
                null
            }
        } else {
            alpha = 1f
            translationY = 0f
            scaleX = 1f
            scaleY = 1f
            renderEffect = null
        }
    }
}
