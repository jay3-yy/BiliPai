package com.android.purebilibili.core.ui.motion

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.IntOffset
import com.android.purebilibili.core.theme.AppUiStyle
import com.android.purebilibili.core.theme.LocalAppUiStyle
import com.android.purebilibili.core.theme.resolveAndroidNativeChromeTokens
import top.yukonga.miuix.kmp.anim.folmeSpring
import kotlin.math.PI

const val ELASTIC_PULL_DRAG_MULTIPLIER = RUBBER_BAND_COEFFICIENT

fun resolveElasticPullOffset(currentOffset: Float, dragDelta: Float, maxOffset: Float): Float =
    resolveElasticPullStep(currentOffset, dragDelta, maxOffset).offsetPx

fun <T> emphasizedEnterTween(durationMillis: Int): TweenSpec<T> =
    tween(durationMillis = durationMillis, easing = AppMotionEasing.EmphasizedEnter)

fun <T> emphasizedExitTween(durationMillis: Int): TweenSpec<T> =
    tween(durationMillis = durationMillis, easing = AppMotionEasing.EmphasizedExit)

fun <T> continuityTween(durationMillis: Int): TweenSpec<T> =
    tween(durationMillis = durationMillis, easing = AppMotionEasing.Continuity)

fun <T> iosMorphTween(durationMillis: Int): TweenSpec<T> =
    tween(durationMillis = durationMillis, easing = AppMotionEasing.IosEaseInOut)

internal fun <T> gentleEnterTween(durationMillis: Int): TweenSpec<T> =
    tween(durationMillis = durationMillis, easing = AppMotionEasing.GentleEnter)

fun <T> softLandingSpring(): SpringSpec<T> =
    spring(
        dampingRatio = 0.86f,
        stiffness = 340f
    )

fun interactiveSnapSpring(): SpringSpec<Float> =
    spring(
        dampingRatio = 0.84f,
        stiffness = 420f
    )

/** Navigation expands and settles on one continuous trajectory with iOS-like restrained damping. */
fun scrollCompactExpansionSpring(): SpringSpec<Float> =
    spring(dampingRatio = 0.84f, stiffness = 380f)

fun pullRefreshReleaseSpring(): SpringSpec<Float> =
    spring(
        dampingRatio = 0.96f,
        stiffness = 520f
    )

internal fun expressiveSnapSpring(): SpringSpec<Float> =
    spring(
        dampingRatio = 0.82f,
        stiffness = 460f
    )

internal fun pressFeedbackSpring(): SpringSpec<Float> =
    spring(
        dampingRatio = 1f,
        stiffness = 1000f,
        visibilityThreshold = 0.001f
    )

internal fun selectionSpring(): SpringSpec<Float> =
    spring(
        dampingRatio = 0.82f,
        stiffness = 500f
    )

fun indicatorSpring(): SpringSpec<Float> =
    spring(
        dampingRatio = 0.7f,
        stiffness = Spring.StiffnessMedium
    )

/**
 * 两值主题的运动 tokens。Screens should call the @Composable accessors
 * (e.g. [AppMotionTokens.standardSpec]) instead of writing literal `tween(...)`
 * or `spring(...)` calls. MIUIX resolves to denser tween durations; MATERIAL3
 * resolves to the standard Material tween durations. Durations are single-sourced
 * from [resolveAndroidNativeChromeTokens] so both token layers stay in sync.
 */
object AppMotionTokens {

    fun <T> resolveStandardSpec(
        uiStyle: AppUiStyle
    ): FiniteAnimationSpec<T> {
        val tokens = resolveAndroidNativeChromeTokens(uiStyle)
        return when (uiStyle) {
            AppUiStyle.MIUIX -> continuityTween(tokens.motionStandardMillis)
            AppUiStyle.MATERIAL3 -> tween(
                durationMillis = tokens.motionStandardMillis,
                easing = AppMotionEasing.Md3Standard
            )
        }
    }

    fun <T> resolveEmphasizedSpec(
        uiStyle: AppUiStyle
    ): FiniteAnimationSpec<T> {
        val tokens = resolveAndroidNativeChromeTokens(uiStyle)
        return when (uiStyle) {
            AppUiStyle.MIUIX -> emphasizedEnterTween(tokens.motionEmphasizedMillis)
            AppUiStyle.MATERIAL3 -> tween(
                durationMillis = tokens.motionEmphasizedMillis,
                easing = AppMotionEasing.Md3EmphasizedDecelerate
            )
        }
    }

    fun <T> resolveExpressiveSpec(
        uiStyle: AppUiStyle
    ): FiniteAnimationSpec<T> {
        val tokens = resolveAndroidNativeChromeTokens(uiStyle)
        return when (uiStyle) {
            AppUiStyle.MIUIX -> tween(
                durationMillis = tokens.expressiveMotionDurationMillis,
                easing = AppMotionEasing.EmphasizedExit
            )
            AppUiStyle.MATERIAL3 -> tween(
                durationMillis = tokens.expressiveMotionDurationMillis,
                easing = AppMotionEasing.Md3EmphasizedAccelerate
            )
        }
    }

    fun <T> resolveSpatialSpec(): FiniteAnimationSpec<T> = spring(
        dampingRatio = 0.82f,
        stiffness = 380f
    )

    // ═══ 空间弹簧通道（Spatial）与视觉属性通道（Effects）分离 ═══

    private fun folmeStiffness(response: Float): Float {
        val omega = 2.0 * PI / response.toDouble()
        return (omega * omega).toFloat()
    }

    /** 空间位移标准弹簧：支持中途打断与速度接管，按主题区分 Miuix Folme 与 MD3 Expressive 手感。 */
    fun <T> resolveSpatialStandardSpec(
        uiStyle: AppUiStyle,
        visibilityThreshold: T? = null,
    ): SpringSpec<T> = when (uiStyle) {
        AppUiStyle.MIUIX -> spring(
            dampingRatio = 0.92f,
            stiffness = folmeStiffness(0.32f),
            visibilityThreshold = visibilityThreshold,
        )
        AppUiStyle.MATERIAL3 -> spring(
            dampingRatio = 0.88f,
            stiffness = 440f,
            visibilityThreshold = visibilityThreshold,
        )
    }

    /** 大行程面板、容器展开与焦点切换的强调空间弹簧。 */
    fun <T> resolveSpatialEmphasizedSpec(
        uiStyle: AppUiStyle,
        visibilityThreshold: T? = null,
    ): SpringSpec<T> = when (uiStyle) {
        AppUiStyle.MIUIX -> spring(
            dampingRatio = 0.88f,
            stiffness = folmeStiffness(0.38f),
            visibilityThreshold = visibilityThreshold,
        )
        AppUiStyle.MATERIAL3 -> spring(
            dampingRatio = 0.84f,
            stiffness = 340f,
            visibilityThreshold = visibilityThreshold,
        )
    }

    /**
     * 透明度、颜色与模糊半径等非空间视觉属性通道：
     * 采用临界阻尼（`dampingRatio = 1f`）弹簧，严格无过冲越界且在快速打断切换时保留 C1 连续性；
     * MD3 对齐官方 `MotionScheme` `DefaultEffects`（1.0f / 1600f），Miuix 保持略紧凑刚度。
     */
    fun <T> resolveEffectsSpec(
        uiStyle: AppUiStyle,
    ): SpringSpec<T> = when (uiStyle) {
        AppUiStyle.MIUIX -> spring(
            dampingRatio = 1f,
            stiffness = 1_800f,
        )
        AppUiStyle.MATERIAL3 -> spring(
            dampingRatio = 1f,
            stiffness = 1_600f,
        )
    }

    /** 可手势打断的输入/设置面板滑入与归位弹簧（高阻尼防底边弹跳，保留速度接管）。 */
    fun resolveInteractivePanelSpring(
        uiStyle: AppUiStyle,
    ): SpringSpec<Float> = when (uiStyle) {
        AppUiStyle.MIUIX -> spring(
            dampingRatio = 0.92f,
            stiffness = folmeStiffness(0.32f),
            visibilityThreshold = 0.001f,
        )
        AppUiStyle.MATERIAL3 -> spring(
            dampingRatio = 0.90f,
            stiffness = 460f,
            visibilityThreshold = 0.001f,
        )
    }

    // ═══ Miuix / Xiaomi HyperOS 官方 Folme 物理弹簧阻尼体系 ═══

    /** Miuix 默认交互弹簧 (damping=0.95, response=0.35s) */
    fun <T> folmeDefaultSpring(): SpringSpec<T> = folmeSpring(damping = 0.95f, response = 0.35f)

    /** Miuix 弹窗窗口弹簧 (damping=0.90, response=0.30s) */
    fun <T> folmeDialogSpring(): SpringSpec<T> = folmeSpring(damping = 0.90f, response = 0.30f)

    /** Miuix 底部抽屉回弹弹簧 (damping=0.85, response=0.40s) */
    fun <T> folmeBottomSheetSpring(): SpringSpec<T> = folmeSpring(damping = 0.85f, response = 0.40f)

    /** Miuix 按压下沉回弹弹簧 (dampingRatio=0.80, stiffness=600) */
    fun <T> folmePressSpring(): SpringSpec<T> = spring(dampingRatio = 0.80f, stiffness = 600f)

    /** 自定义参数的 Folme 弹簧规范 */
    fun <T> folmeSpringSpec(
        damping: Float = 0.95f,
        response: Float = 0.35f,
    ): SpringSpec<T> = folmeSpring(damping = damping, response = response)

    @Composable
    fun <T> standardSpec(): FiniteAnimationSpec<T> = resolveStandardSpec(
        uiStyle = LocalAppUiStyle.current
    )

    @Composable
    fun <T> emphasizedSpec(): FiniteAnimationSpec<T> = resolveEmphasizedSpec(
        uiStyle = LocalAppUiStyle.current
    )

    @Composable
    fun <T> expressiveSpec(): FiniteAnimationSpec<T> = resolveExpressiveSpec(
        uiStyle = LocalAppUiStyle.current
    )

    fun <T> spatialSpec(): FiniteAnimationSpec<T> = resolveSpatialSpec()

    @Composable
    fun <T> spatialStandardSpec(
        visibilityThreshold: T? = null,
    ): SpringSpec<T> = resolveSpatialStandardSpec(
        uiStyle = LocalAppUiStyle.current,
        visibilityThreshold = visibilityThreshold,
    )

    @Composable
    fun <T> spatialEmphasizedSpec(
        visibilityThreshold: T? = null,
    ): SpringSpec<T> = resolveSpatialEmphasizedSpec(
        uiStyle = LocalAppUiStyle.current,
        visibilityThreshold = visibilityThreshold,
    )

    @Composable
    fun <T> effectsSpec(): FiniteAnimationSpec<T> = resolveEffectsSpec(
        uiStyle = LocalAppUiStyle.current,
    )

    @Composable
    fun interactivePanelSpring(): SpringSpec<Float> = resolveInteractivePanelSpring(
        uiStyle = LocalAppUiStyle.current,
    )

    fun <T> resolveBottomSheetSlideSpec(
        uiStyle: AppUiStyle
    ): FiniteAnimationSpec<T> {
        val tokens = resolveAndroidNativeChromeTokens(uiStyle)
        return continuityTween(tokens.motionStandardMillis)
    }

    fun <T> resolveBottomSheetFadeEnterSpec(
        uiStyle: AppUiStyle
    ): FiniteAnimationSpec<T> = resolveEmphasizedSpec(uiStyle)

    fun <T> resolveBottomSheetFadeExitSpec(
        uiStyle: AppUiStyle
    ): FiniteAnimationSpec<T> = resolveExpressiveSpec(uiStyle)

    fun resolveBottomSheetSlideExitSpec(
        uiStyle: AppUiStyle
    ): FiniteAnimationSpec<IntOffset> {
        val tokens = resolveAndroidNativeChromeTokens(uiStyle)
        return emphasizedExitTween(tokens.expressiveMotionDurationMillis)
    }
}
