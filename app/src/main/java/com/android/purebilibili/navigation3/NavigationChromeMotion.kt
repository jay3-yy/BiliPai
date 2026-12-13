package com.android.purebilibili.navigation3

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import com.android.purebilibili.core.ui.adaptive.MotionTier
import com.android.purebilibili.core.ui.blur.LocalAppLowBlurBudgetForced
import top.yukonga.miuix.kmp.nav.transition.NavRole
import top.yukonga.miuix.kmp.nav.transition.NavSettlePhase
import top.yukonga.miuix.kmp.nav.transition.NavTransitionScope

// 只给无手势的返回落位弹簧补入中等速度（进度/秒），不改变导航时钟和慢拖松手速度。
internal fun navigationLandingVelocity(phase: NavSettlePhase?, velocity: Float): Float =
    if (phase == NavSettlePhase.Programmatic && velocity == 0f) 2f else velocity

internal fun NavTransitionScope.landingVelocity(): Float =
    navigationLandingVelocity(settle?.phase, settle?.releaseVelocity ?: 0f)

internal fun topBarActionClarity(open: Float): Float = backMorphSmoothstep(0.48f, 0.95f, open)

@Composable
internal fun navigationActionModifier(
    scope: NavTransitionScope,
    enabled: Boolean,
    motionTier: () -> MotionTier,
): Modifier {
    if (!enabled) return Modifier
    val lowBudget = LocalAppLowBlurBudgetForced.current
    return remember(scope, lowBudget, motionTier) {
        val cache = NavBackButtonBlurEffectCache()
        Modifier.graphicsLayer {
            val active = scope.relativeDepth < 0f && scope.role != NavRole.Covered &&
                (scope.isRunning || scope.isRemoving || scope.gesture != null) &&
                motionTier() != MotionTier.Reduced
            val clarity = if (active) topBarActionClarity(1f + scope.relativeDepth) else 1f
            alpha = 0.48f + 0.52f * clarity
            scaleX = 0.91f + 0.09f * clarity
            scaleY = scaleX
            renderEffect = cache.resolve(if (lowBudget.value) 0f else (1f - clarity) * 4f * density)
        }
    }
}
