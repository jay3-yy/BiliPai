package com.android.purebilibili.core.ui.blur

import android.os.Build
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.compositionLocalWithComputedDefaultOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember

/** 背景录制跟随实际曝光；不同于动画/后台工作门控，横滑中露出的两页仍需采样。 */
val LocalChromeBackdropRecordingAllowed = compositionLocalOf { true }

/** 仅在转场暂停普通材质时覆盖。窗口、导航条目、分栏和 Pager 的曝光限制仍然生效。 */
val LocalProgressiveBackdropExposed = compositionLocalWithComputedDefaultOf {
    LocalChromeBackdropRecordingAllowed.currentValue
}

@Composable
fun chromeBackdropAllowed(progressiveTopBlur: Boolean): Boolean =
    if (progressiveTopBlur && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !LocalAppLowBlurBudgetForced.current.value) {
        LocalProgressiveBackdropExposed.current
    } else {
        LocalChromeBackdropRecordingAllowed.current
    }

/**
 * 折叠瞬态暂停全屏背景采样：仅抑制全屏背景模糊重录（`drawContentToScreen = true` 与 Haze），
 * 不清空胶囊指示器等隐藏前景文字/图标捕获（`drawContentToScreen = false`），避免折叠期间选中项文字消失。
 */
val LocalFoldableChromeBackdropPaused = compositionLocalOf { false }

internal fun pagerBackdropIntersectsViewport(
    pageOffset: Int,
    pageSize: Int,
    viewportStart: Int,
    viewportEnd: Int,
): Boolean = pageSize > 0 && viewportEnd > viewportStart &&
    pageOffset < viewportEnd && pageOffset + pageSize > viewportStart

@Composable
fun rememberPagerChromeBackdropRecordingAllowed(state: PagerState, page: Int): Boolean =
    LocalChromeBackdropRecordingAllowed.current && rememberPagerBackdropExposed(state, page)

@Composable
fun rememberPagerBackdropExposed(state: PagerState, page: Int): Boolean {
    val visible by remember(state, page) {
        derivedStateOf {
            val layout = state.layoutInfo
            if (layout.visiblePagesInfo.isEmpty()) {
                // 首次测量前仅预热初始页，不能让预加载页一并开始录制。
                page == state.currentPage
            } else {
                layout.visiblePagesInfo.any {
                    it.index == page && pagerBackdropIntersectsViewport(
                        pageOffset = it.offset,
                        pageSize = layout.pageSize,
                        viewportStart = layout.viewportStartOffset,
                        viewportEnd = layout.viewportEndOffset,
                    )
                }
            }
        }
    }
    return visible
}
