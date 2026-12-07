package com.android.purebilibili.core.ui.components

import android.os.Build
import android.os.SystemClock
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imeNestedScroll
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import com.android.purebilibili.core.ui.LocalAppThemeConfig
import com.android.purebilibili.core.ui.LocalComponentMotionEnabled
import com.android.purebilibili.core.ui.LocalSystemReduceMotion
import kotlinx.coroutines.delay
import kotlin.math.abs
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
        // 宿主已通过 imePadding 帧级同步避让且无面板/交接锁定时直接短路，避免在组合期订阅逐帧 IME 高度变化。
        if (imeSpaceReservedByHost && !showPanel && handoffHoldHeightDp <= 0) return 0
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

private const val DISMISS_IME_ON_SCROLL_COOLDOWN_MS = 300L

/** Android 11+ 原生 WindowInsetsAnimation 交互式跟手推拉软键盘门控策略。 */
fun shouldEnableInteractiveImeScroll(
    enabled: Boolean,
    sdkInt: Int = Build.VERSION.SDK_INT,
    reduceMotion: Boolean = false,
): Boolean = enabled && !reduceMotion && sdkInt >= Build.VERSION_CODES.R

/**
 * 为底部常驻输入的对话列表启用原生跟手推拉软键盘（Android 11+）：
 * 注意 `imeNestedScroll` 为双向手势（下滑推收、触底上滑拉起），仅适用于强输入对话页，
 * 须配合宿主 `imePadding()` 保证帧级同步；在打开自定义面板或交接锁定期传入 `enabled = false`。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Modifier.appInteractiveImeScroll(
    enabled: Boolean = true,
): Modifier {
    val active = shouldEnableInteractiveImeScroll(
        enabled = enabled && LocalAppThemeConfig.current.interactiveImeScrollEnabled,
        reduceMotion = LocalSystemReduceMotion.current || !LocalComponentMotionEnabled.current,
    )
    return if (active) this.imeNestedScroll() else this
}

/**
 * 搜索结果、热搜落地页等浏览型列表的滚动收起软键盘修饰符：
 * - 仅在用户主动滑动且 IME 可见时单向收起键盘并清除焦点，绝不消费滚动量，也不在列表触底时误拉起键盘；
 * - 仅在滚动回调内读取 `WindowInsets.ime`，不触发组合期重组，且全版本与减少动态效果下均可用。
 */
@Composable
fun Modifier.appDismissImeOnScroll(
    enabled: Boolean = true,
): Modifier {
    if (!enabled) return this
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val density = LocalDensity.current
    val imeInsets = WindowInsets.ime
    val connection = remember(keyboardController, focusManager, density, imeInsets) {
        var lastDismissMs = 0L
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && abs(available.y) > 0.5f) {
                    if (imeInsets.getBottom(density) > 0) {
                        val now = SystemClock.uptimeMillis()
                        if (now - lastDismissMs >= DISMISS_IME_ON_SCROLL_COOLDOWN_MS) {
                            lastDismissMs = now
                            keyboardController?.hide()
                            focusManager.clearFocus(force = true)
                        }
                    }
                }
                return Offset.Zero
            }
        }
    }
    return this.nestedScroll(connection)
}
