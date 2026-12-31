@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.android.purebilibili.feature.video.ui.section

import android.view.SurfaceView
import android.view.TextureView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.media3.common.Player
import androidx.media3.ui.PlayerView
import kotlin.math.roundToInt

/**
 * 详情页内联与竖屏全屏之间的双向交接帧持有者。
 *
 * PortraitVideoPager 位于 VerticalPager（SubcomposeLayout）内，在布局阶段才组合子项，
 * 跨宿主切换时 TextureView 会经历 detach/reattach。本持有者在切换前同步捕获当前 TextureView
 * 画面帧（无需异步 PixelCopy），在新宿主真实出首帧前垫底，既避免闪黑/闪封面，又不伪造
 * 首帧状态或跳过 PlayerView 正常重绑。
 */
@Stable
internal class PortraitTransitionHandoffState {
    class Frame(
        val player: Player,
        val mediaId: String?,
        val image: ImageBitmap,
        val capturedInFullscreen: Boolean? = null,
    )

    var activePlayerView: PlayerView? = null
    var handoffFrame by mutableStateOf<Frame?>(null)
        private set

    fun captureFromActiveTexture(
        player: Player,
        capturedInFullscreen: Boolean? = null,
    ): Boolean {
        val view = activePlayerView ?: return false
        if (!view.isAttachedToWindow) return false
        if (view.player !== player) return false
        if (player.videoSize.width <= 0 || player.videoSize.height <= 0) return false
        val texture = view.videoSurfaceView as? TextureView ?: return false
        if (!texture.isAvailable || texture.width <= 0 || texture.height <= 0) return false
        val ratio = minOf(1f, 1080f / maxOf(texture.width, texture.height))
        val width = (texture.width * ratio).roundToInt().coerceAtLeast(1)
        val height = (texture.height * ratio).roundToInt().coerceAtLeast(1)
        val bitmap = try {
            texture.getBitmap(width, height)
        } catch (_: IllegalStateException) {
            null
        } ?: return false
        handoffFrame = Frame(
            player = player,
            mediaId = player.currentMediaItem?.mediaId,
            image = bitmap.asImageBitmap(),
            capturedInFullscreen = capturedInFullscreen,
        )
        return true
    }

    fun matchingFrameEntry(player: Player): Frame? {
        val frame = handoffFrame ?: return null
        if (frame.player !== player) return null
        val currentMediaId = player.currentMediaItem?.mediaId
        if (frame.mediaId != null && currentMediaId != null && frame.mediaId != currentMediaId) {
            return null
        }
        return frame
    }

    fun matchingFrame(player: Player): ImageBitmap? = matchingFrameEntry(player)?.image

    fun clear() {
        handoffFrame = null
    }
}

internal enum class HandoffFrameClearDecision {
    /** 仍在触发切换时的旧宿主（如等待系统旋屏），必须保留垫底帧，不得提前清除。 */
    KEEP_AWAITING_TARGET_HOST,
    /** 已落入目标宿主但新 Surface 尚未出画，继续垫底。 */
    KEEP_AWAITING_FIRST_FRAME,
    /** 目标宿主已真实出画（或暂停态新表面已稳定），可跨绘制边界后清除。 */
    CLEAR_AFTER_DRAW,
}

internal fun resolveHandoffFrameClearDecision(
    capturedInFullscreen: Boolean?,
    currentFullscreen: Boolean,
    hasCurrentOutputFrame: Boolean,
    isPlaying: Boolean,
    hasValidSurface: Boolean,
): HandoffFrameClearDecision {
    if (capturedInFullscreen != null && capturedInFullscreen == currentFullscreen) {
        return HandoffFrameClearDecision.KEEP_AWAITING_TARGET_HOST
    }
    if (hasCurrentOutputFrame) {
        return HandoffFrameClearDecision.CLEAR_AFTER_DRAW
    }
    if (!isPlaying && hasValidSurface) {
        return HandoffFrameClearDecision.CLEAR_AFTER_DRAW
    }
    return HandoffFrameClearDecision.KEEP_AWAITING_FIRST_FRAME
}

internal fun shouldCaptureHandoffOnFullscreenHostChange(
    previousFullscreenHostActive: Boolean,
    currentFullscreenHostActive: Boolean,
    isPortraitFullscreen: Boolean,
    isInPipMode: Boolean,
    usesSameParentFullscreenHost: Boolean = false,
): Boolean = previousFullscreenHostActive != currentFullscreenHostActive &&
    !usesSameParentFullscreenHost &&
    !isPortraitFullscreen &&
    !isInPipMode

internal fun shouldInvalidateOutputFrameOnViewDetach(
    isAnime4kPipelineRequested: Boolean,
): Boolean = !isAnime4kPipelineRequested

internal val LocalPortraitTransitionHandoff =
    staticCompositionLocalOf<PortraitTransitionHandoffState?> { null }

/** 检查 PlayerView 底层渲染表面是否真实有效，避免对未就绪的新建视图误判为已出画。 */
internal fun hasValidVideoSurface(view: PlayerView?): Boolean {
    return when (val surface = view?.videoSurfaceView) {
        is TextureView -> surface.isAvailable
        is SurfaceView -> surface.holder.surface?.isValid == true
        else -> false
    }
}

/**
 * 复用已有 PlayerView 跨宿主迁移时，必须同时满足：
 * 1. 非本次新建（reusedExistingView = true）；
 * 2. 仍绑定着同一播放器且媒体身份一致；
 * 3. 底层渲染表面真实有效（hasValidSurface = true）。
 */
internal fun shouldReuseExistingPortraitSurfaceFrame(
    viewPlayer: Player?,
    targetPlayer: Player,
    matchesCurrentMedia: Boolean,
    hasValidSurface: Boolean = true,
): Boolean = viewPlayer === targetPlayer && matchesCurrentMedia && hasValidSurface

@Composable
internal fun rememberPortraitTransitionHandoffState(): PortraitTransitionHandoffState {
    return remember { PortraitTransitionHandoffState() }
}
