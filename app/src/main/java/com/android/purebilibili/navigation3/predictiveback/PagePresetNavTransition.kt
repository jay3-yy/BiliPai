// SPDX-License-Identifier: GPL-3.0-only
package com.android.purebilibili.navigation3.predictiveback

import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.ui.motion.AppMotionEasing
import com.android.purebilibili.feature.video.ui.section.PLAYER_MEDIA_SWITCH_HORIZONTAL_TRAVEL_FRACTION
import com.android.purebilibili.feature.video.ui.section.PLAYER_MEDIA_SWITCH_MAX_HORIZONTAL_TRAVEL_DP
import com.android.purebilibili.feature.video.ui.section.PLAYER_MEDIA_SWITCH_MAX_VERTICAL_TRAVEL_DP
import com.android.purebilibili.feature.video.ui.section.PLAYER_MEDIA_SWITCH_START_SCALE
import com.android.purebilibili.feature.video.ui.section.PLAYER_MEDIA_SWITCH_VERTICAL_TRAVEL_FRACTION
import com.android.purebilibili.feature.video.ui.section.PlayerMediaSwitchDirection
import com.android.purebilibili.feature.video.ui.section.resolvePlayerMediaSwitchAlpha
import com.android.purebilibili.feature.video.ui.section.resolvePlayerMediaSwitchDirectionFromWireValue
import com.android.purebilibili.feature.video.ui.section.resolvePlayerMediaSwitchTravelPx
import top.yukonga.miuix.kmp.nav.transition.NavMotion
import top.yukonga.miuix.kmp.nav.transition.NavSettleSpec
import top.yukonga.miuix.kmp.nav.transition.NavTransition
import top.yukonga.miuix.kmp.nav.transition.navGraphicsTransition

internal data class PageTransitionPreset(
    val originX: Float = 0f,
    val originY: Float = 0f,
    val fades: Boolean = false,
    val minimumScale: Float = 1f,
    val coveredPageMovement: Boolean = false,
    val offsetDp: Float = 0f,
)

internal fun resolvePageTransitionPreset(style: BiliPaiPredictiveBackAnimationStyle): PageTransitionPreset =
    requireNotNull(pageTransitionPresetOrNull(style)) { "Not a page transition preset: $style" }

internal fun pageTransitionPresetOrNull(style: BiliPaiPredictiveBackAnimationStyle): PageTransitionPreset? =
    when (style) {
        BiliPaiPredictiveBackAnimationStyle.FADE -> PageTransitionPreset(fades = true, offsetDp = 50f)
        BiliPaiPredictiveBackAnimationStyle.FADE_IN -> PageTransitionPreset(fades = true)
        BiliPaiPredictiveBackAnimationStyle.RIGHT_TO_LEFT -> PageTransitionPreset(originX = 1f)
        BiliPaiPredictiveBackAnimationStyle.LEFT_TO_RIGHT -> PageTransitionPreset(originX = -1f)
        BiliPaiPredictiveBackAnimationStyle.UP_TO_DOWN -> PageTransitionPreset(originY = -1f)
        BiliPaiPredictiveBackAnimationStyle.DOWN_TO_UP -> PageTransitionPreset(originY = 1f)
        BiliPaiPredictiveBackAnimationStyle.RIGHT_TO_LEFT_FADE ->
            PageTransitionPreset(originX = 1f, fades = true, coveredPageMovement = true)
        BiliPaiPredictiveBackAnimationStyle.LEFT_TO_RIGHT_FADE ->
            PageTransitionPreset(originX = -1f, fades = true, coveredPageMovement = true)
        BiliPaiPredictiveBackAnimationStyle.ZOOM -> PageTransitionPreset(fades = true, minimumScale = 0.92f)
        else -> null
    }

internal const val PAGE_PRESET_DURATION_MILLIS = 300
internal const val PAGE_PRESET_BACK_COMMIT_MILLIS = 220
internal const val FULLSCREEN_VIDEO_SWITCH_DURATION_MILLIS = 280

internal val PagePresetMotion = NavMotion(
    programmatic = NavSettleSpec.Tween(PAGE_PRESET_DURATION_MILLIS, AppMotionEasing.Md3Standard),
    commit = NavSettleSpec.Tween(PAGE_PRESET_BACK_COMMIT_MILLIS, AppMotionEasing.Md3Standard, matchReleaseVelocity = true),
    cancel = NavSettleSpec.Spring(stiffness = 1500f),
)

internal val FullscreenVideoSwitchMotion = NavMotion(
    programmatic = NavSettleSpec.Tween(FULLSCREEN_VIDEO_SWITCH_DURATION_MILLIS, AppMotionEasing.Md3EmphasizedDecelerate),
    commit = NavSettleSpec.Tween(PAGE_PRESET_BACK_COMMIT_MILLIS, AppMotionEasing.Md3Standard, matchReleaseVelocity = true),
    cancel = NavSettleSpec.Spring(stiffness = 1500f),
)

/** 全屏内无卡片形变源地切换视频时，使用柔和的全屏方向感知交叉淡入与视差过渡，避免硬切。 */
internal fun shouldUseFullscreenVideoSwitchTransition(
    targetKey: com.android.purebilibili.navigation3.BiliPaiNavKey?,
    cardMorphAvailable: Boolean,
): Boolean = !cardMorphAvailable &&
    targetKey is com.android.purebilibili.navigation3.BiliPaiNavKey.VideoDetail &&
    targetKey.fullscreen

private fun defaultFullscreenVideoSwitchDirection(
    targetKey: com.android.purebilibili.navigation3.BiliPaiNavKey.VideoDetail?,
): PlayerMediaSwitchDirection = if (targetKey?.initialVertical == true) {
    PlayerMediaSwitchDirection.FromBottom
} else {
    PlayerMediaSwitchDirection.FromRight
}

/**
 * 跨路由全屏切视频方向缓存（兼容无路由字段的旧入口，最多保留 8 条）：
 * 优先由 [BiliPaiNavKey.VideoDetail.switchDirection] 绑定到具体导航 entry，
 * 避免按 bvid 全局缓存串味或 pop 时读错方向。
 */
internal object FullscreenVideoSwitchDirectionStore {
    private const val MAX_ENTRIES = 8
    private val directionsByBvid = LinkedHashMap<String, PlayerMediaSwitchDirection>()

    fun record(bvid: String, rawDirection: String?) {
        val cleanBvid = bvid.trim()
        if (cleanBvid.isEmpty()) return
        val resolved = resolvePlayerMediaSwitchDirectionFromWireValue(
            raw = rawDirection,
            fallback = PlayerMediaSwitchDirection.FromRight,
        )
        synchronized(directionsByBvid) {
            directionsByBvid.remove(cleanBvid)
            directionsByBvid[cleanBvid] = resolved
            while (directionsByBvid.size > MAX_ENTRIES) {
                val eldestKey = directionsByBvid.entries.firstOrNull()?.key ?: break
                directionsByBvid.remove(eldestKey)
            }
        }
    }

    fun resolve(targetKey: com.android.purebilibili.navigation3.BiliPaiNavKey?): PlayerMediaSwitchDirection {
        val videoKey = targetKey as? com.android.purebilibili.navigation3.BiliPaiNavKey.VideoDetail
        val fallback = defaultFullscreenVideoSwitchDirection(videoKey)
        val bvid = videoKey?.bvid?.trim().orEmpty()
        if (bvid.isEmpty()) return fallback
        return synchronized(directionsByBvid) {
            directionsByBvid[bvid] ?: fallback
        }
    }

    fun clear() {
        synchronized(directionsByBvid) {
            directionsByBvid.clear()
        }
    }
}

/** 解析具体全屏视频路由 entry 的切换方向：优先读取 entry 自带方向，其次回落缓存与轴向默认值。 */
internal fun resolveFullscreenVideoSwitchDirection(
    targetKey: com.android.purebilibili.navigation3.BiliPaiNavKey?,
): PlayerMediaSwitchDirection {
    val videoKey = targetKey as? com.android.purebilibili.navigation3.BiliPaiNavKey.VideoDetail
        ?: return PlayerMediaSwitchDirection.FromRight
    val keyDirection = videoKey.switchDirection.trim()
    if (keyDirection.isNotEmpty()) {
        return resolvePlayerMediaSwitchDirectionFromWireValue(
            raw = keyDirection,
            fallback = defaultFullscreenVideoSwitchDirection(videoKey),
        )
    }
    return FullscreenVideoSwitchDirectionStore.resolve(videoKey)
}

internal fun fullscreenVideoSwitchNavTransition(
    reduceMotion: Boolean = false,
    direction: PlayerMediaSwitchDirection = PlayerMediaSwitchDirection.FromRight,
): NavTransition = if (reduceMotion || direction == PlayerMediaSwitchDirection.None) {
    InstantPageNavTransition
} else {
    val base = navGraphicsTransition(
        opaqueDepth = 1f,
        motion = FullscreenVideoSwitchMotion,
        scrim = { 0.22f },
    ) { scope ->
        val depth = scope.relativeDepth
        val width = scope.layoutSize.width.toFloat()
        val height = scope.layoutSize.height.toFloat()
        val maxTravelX = with(scope.density) { PLAYER_MEDIA_SWITCH_MAX_HORIZONTAL_TRAVEL_DP.dp.toPx() }
        val maxTravelY = with(scope.density) { PLAYER_MEDIA_SWITCH_MAX_VERTICAL_TRAVEL_DP.dp.toPx() }
        if (depth <= 0f) {
            val progress = topProgress(depth)
            val remaining = 1f - progress
            alpha = if (progress <= 0f) 0f else resolvePlayerMediaSwitchAlpha(progress = progress, startAlpha = 0.22f)
            val scale = PLAYER_MEDIA_SWITCH_START_SCALE + (1f - PLAYER_MEDIA_SWITCH_START_SCALE) * progress
            scaleX = scale
            scaleY = scale
            val travelX = resolvePlayerMediaSwitchTravelPx(
                dimensionPx = width,
                fraction = PLAYER_MEDIA_SWITCH_HORIZONTAL_TRAVEL_FRACTION,
                maxTravelPx = maxTravelX,
            )
            val travelY = resolvePlayerMediaSwitchTravelPx(
                dimensionPx = height,
                fraction = PLAYER_MEDIA_SWITCH_VERTICAL_TRAVEL_FRACTION,
                maxTravelPx = maxTravelY,
            )
            when (direction) {
                PlayerMediaSwitchDirection.FromRight,
                PlayerMediaSwitchDirection.None,
                -> translationX = snapTranslationToPixelEdge(travelX * remaining, scale, width)
                PlayerMediaSwitchDirection.FromLeft -> translationX = snapTranslationToPixelEdge(
                    -travelX * remaining,
                    scale,
                    width,
                )
                PlayerMediaSwitchDirection.FromBottom -> translationY = snapTranslationToPixelEdge(
                    travelY * remaining,
                    scale,
                    height,
                )
                PlayerMediaSwitchDirection.FromTop -> translationY = snapTranslationToPixelEdge(
                    -travelY * remaining,
                    scale,
                    height,
                )
            }
        } else {
            val cover = coverProgress(depth)
            alpha = (1f - 0.72f * cover).coerceIn(0f, 1f)
            val scale = 1f - 0.025f * cover
            scaleX = scale
            scaleY = scale
            val backTravelX = resolvePlayerMediaSwitchTravelPx(
                dimensionPx = width,
                fraction = 0.036f,
                maxTravelPx = maxTravelX * 0.65f,
            )
            val backTravelY = resolvePlayerMediaSwitchTravelPx(
                dimensionPx = height,
                fraction = 0.045f,
                maxTravelPx = maxTravelY * 0.65f,
            )
            when (direction) {
                PlayerMediaSwitchDirection.FromRight,
                PlayerMediaSwitchDirection.None,
                -> translationX = snapTranslationToPixelEdge(-backTravelX * cover, scale, width)
                PlayerMediaSwitchDirection.FromLeft ->
                    translationX = snapTranslationToPixelEdge(backTravelX * cover, scale, width)
                PlayerMediaSwitchDirection.FromBottom ->
                    translationY = snapTranslationToPixelEdge(-backTravelY * cover, scale, height)
                PlayerMediaSwitchDirection.FromTop ->
                    translationY = snapTranslationToPixelEdge(backTravelY * cover, scale, height)
            }
        }
    }
    // 全屏视频四方向切集自行保持矩形画面，避免纵向/左向进场触发宿主左侧单边圆角裁切。
    object : NavTransition by base {
        override val handlesOwnClipping: Boolean = true
    }
}

/** 仅右侧进场或四角缩放预设使用宿主圆角裁切，纵向/左向/纯淡入避免只裁左侧出现不对称圆角。 */
internal fun pagePresetUsesHostCornerClip(style: BiliPaiPredictiveBackAnimationStyle): Boolean =
    when (style) {
        BiliPaiPredictiveBackAnimationStyle.ZOOM,
        BiliPaiPredictiveBackAnimationStyle.RIGHT_TO_LEFT,
        BiliPaiPredictiveBackAnimationStyle.RIGHT_TO_LEFT_FADE -> true
        else -> false
    }

/** 普通页面共用；卡片、设置容器和分栏通过 entry 自身的转场覆盖此策略。 */
internal fun pagePresetNavTransition(style: BiliPaiPredictiveBackAnimationStyle): NavTransition {
    val preset = resolvePageTransitionPreset(style)
    val base = navGraphicsTransition(
        opaqueDepth = 1f,
        motion = PagePresetMotion,
        scrim = { 0f },
    ) { scope ->
        // 仅由导航的有限进度驱动，在图层读取；进入、返回、取消沿同一路径往返。
        val depth = scope.relativeDepth
        val width = scope.layoutSize.width.toFloat()
        val height = scope.layoutSize.height.toFloat()
        if (depth <= 0f) {
            val progress = topProgress(depth)
            val remaining = 1f - progress
            scaleX = preset.minimumScale + (1f - preset.minimumScale) * progress
            scaleY = scaleX
            translationX = snapTranslationToPixelEdge(preset.originX * remaining * width, scaleX, width)
            translationY = snapTranslationToPixelEdge(
                (preset.originY * height + with(scope.density) { preset.offsetDp.dp.toPx() }) * remaining,
                scaleY, height,
            )
            alpha = if (preset.fades) progress else 1f
        } else if (preset.coveredPageMovement) {
            translationX = -preset.originX * coverProgress(depth) * width
        }
    }
    return if (pagePresetUsesHostCornerClip(style)) {
        base
    } else {
        object : NavTransition by base {
            override val handlesOwnClipping: Boolean = true
        }
    }
}
