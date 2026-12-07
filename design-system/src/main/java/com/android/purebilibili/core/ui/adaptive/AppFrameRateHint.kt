package com.android.purebilibili.core.ui.adaptive

import android.os.Build
import androidx.compose.ui.FrameRateCategory
import androidx.compose.ui.Modifier
import androidx.compose.ui.preferredFrameRate

/** Android 15 (API 35+) ARR 高刷保帧门控：仅在活跃交互弹簧/手势期请求高刷，静止即交回系统降刷省电。 */
fun shouldRequestHighFrameRateHint(
    active: Boolean,
    sdkInt: Int = Build.VERSION.SDK_INT,
    reducedMotion: Boolean = false,
): Boolean = active && !reducedMotion && sdkInt >= Build.VERSION_CODES.VANILLA_ICE_CREAM

/**
 * 为手势拖动、弹簧尾段等高频交互节点声明 Compose 官方 ARR 帧率偏好
 * （`Modifier.preferredFrameRate(FrameRateCategory.High)`），由 `AndroidComposeView`
 * 统一汇总多节点投票并在节点停用/卸载时自动恢复，避免直接写 `View.setRequestedFrameRate` 互相覆盖。
 */
fun Modifier.appHighFrameRateHint(
    active: Boolean,
    reducedMotion: Boolean = false,
): Modifier = if (shouldRequestHighFrameRateHint(active = active, reducedMotion = reducedMotion)) {
    this.preferredFrameRate(FrameRateCategory.High)
} else {
    this
}
