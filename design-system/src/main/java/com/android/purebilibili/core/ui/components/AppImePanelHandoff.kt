package com.android.purebilibili.core.ui.components

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private const val IME_PANEL_HANDOFF_TIMEOUT_MS = 350L
private const val IME_SETTLE_DEBOUNCE_MS = 160L

fun resolveImePanelHeightDp(
    fallbackHeightDp: Int,
    keyboardHeightDp: Int,
    availableHeightDp: Int,
): Int = maxOf(fallbackHeightDp, keyboardHeightDp)
    .coerceIn(0, availableHeightDp.coerceAtLeast(0))

/**
 * 底部键盘 / 表情等面板共享槽位高度：
 * - 面板开启时取 `max(面板高度, 当前 IME 高度)`，键盘收起动画期间输入栏不抖动；
 * - 面板切回键盘时在 `handoffHoldHeightDp > 0` 期间锁住原高度，待 IME 升起接管后再释放，
 *   避免面板卸载瞬间输入栏先坠底再被键盘二次顶起。
 */
fun resolveImePanelSlotHeightDp(
    showPanel: Boolean,
    panelHeightDp: Int,
    imeHeightDp: Int,
    handoffHoldHeightDp: Int,
): Int {
    val safeIme = imeHeightDp.coerceAtLeast(0)
    val safePanel = panelHeightDp.coerceAtLeast(0)
    val safeHold = handoffHoldHeightDp.coerceAtLeast(0)
    return when {
        showPanel -> maxOf(safePanel, safeIme)
        safeHold > 0 -> maxOf(safeHold, safeIme)
        else -> safeIme
    }
}

@Stable
class AppImePanelHandoffState {
    var currentKeyboardHeightDp by mutableIntStateOf(0)
        internal set
    var lastKeyboardHeightDp by mutableIntStateOf(0)
        internal set
    var handoffHoldHeightDp by mutableIntStateOf(0)
        internal set
    var imeSettling by mutableStateOf(false)
        internal set

    val isHandoffHolding: Boolean get() = handoffHoldHeightDp > 0
    val isImeAnimating: Boolean get() = isHandoffHolding || imeSettling

    fun resolvePanelHeightDp(fallbackHeightDp: Int, availableHeightDp: Int): Int =
        resolveImePanelHeightDp(
            fallbackHeightDp = fallbackHeightDp,
            keyboardHeightDp = lastKeyboardHeightDp,
            availableHeightDp = availableHeightDp,
        )

    fun resolveSlotHeightDp(
        showPanel: Boolean,
        panelHeightDp: Int,
        imeSpaceReservedByHost: Boolean = false,
    ): Int {
        val imeHeightDp = currentKeyboardHeightDp
        val slotHeightDp = resolveImePanelSlotHeightDp(
            showPanel = showPanel,
            panelHeightDp = panelHeightDp,
            imeHeightDp = imeHeightDp,
            handoffHoldHeightDp = handoffHoldHeightDp,
        )
        return if (imeSpaceReservedByHost) slotHeightDp - imeHeightDp else slotHeightDp
    }

    fun beginHandoffToKeyboard(panelHeightDp: Int) {
        handoffHoldHeightDp = panelHeightDp.coerceAtLeast(0)
    }

    fun clearHandoff() {
        handoffHoldHeightDp = 0
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BindImePanelHandoffObserver(
    state: AppImePanelHandoffState,
    active: Boolean,
    showPanel: Boolean,
) {
    val density = LocalDensity.current
    val navigationBarsBottomPx = WindowInsets.navigationBars.getBottom(density)
    val imeInsets = WindowInsets.ime

    LaunchedEffect(state, density, imeInsets, navigationBarsBottomPx, showPanel) {
        snapshotFlow {
            with(density) {
                (imeInsets.getBottom(density) - navigationBarsBottomPx)
                    .coerceAtLeast(0)
                    .toDp()
                    .value
                    .roundToInt()
            }
        }.collect { measuredHeightDp ->
            if (measuredHeightDp != state.currentKeyboardHeightDp) {
                state.imeSettling = true
            }
            state.currentKeyboardHeightDp = measuredHeightDp
            if (!showPanel && measuredHeightDp > state.lastKeyboardHeightDp) {
                state.lastKeyboardHeightDp = measuredHeightDp
            }
            if (state.handoffHoldHeightDp > 0 && measuredHeightDp >= state.handoffHoldHeightDp) {
                state.handoffHoldHeightDp = 0
            }
        }
    }

    LaunchedEffect(state, state.currentKeyboardHeightDp) {
        if (!state.imeSettling) return@LaunchedEffect
        delay(IME_SETTLE_DEBOUNCE_MS)
        state.imeSettling = false
    }

    LaunchedEffect(state, state.handoffHoldHeightDp, showPanel, active) {
        if (state.handoffHoldHeightDp <= 0) return@LaunchedEffect
        if (showPanel || !active) {
            state.handoffHoldHeightDp = 0
            return@LaunchedEffect
        }
        delay(IME_PANEL_HANDOFF_TIMEOUT_MS)
        state.handoffHoldHeightDp = 0
    }
}

@Composable
fun rememberImePanelHandoffState(
    active: Boolean,
    showPanel: Boolean,
    orientationKey: Any? = Unit,
    sessionKey: Any? = Unit,
): AppImePanelHandoffState {
    val state = remember(orientationKey, sessionKey) { AppImePanelHandoffState() }
    BindImePanelHandoffObserver(
        state = state,
        active = active,
        showPanel = showPanel,
    )
    return state
}
