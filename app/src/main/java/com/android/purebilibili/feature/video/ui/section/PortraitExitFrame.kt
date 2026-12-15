@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.android.purebilibili.feature.video.ui.section

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.media3.common.Player
import androidx.media3.ui.PlayerView
import com.android.purebilibili.feature.video.ui.pager.resolvePortraitMediaId
import com.android.purebilibili.feature.video.util.captureVideoAmbientFrame
import com.android.purebilibili.feature.video.viewmodel.VideoPlaybackUiState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.roundToInt

private const val PORTRAIT_CAPTURE_TIMEOUT_MS = 84L

internal val LocalPortraitExitFrame = staticCompositionLocalOf<PortraitExitFrame?> { null }

/** 只在同一详情会话内交接一张 SDR 帧。取帧失败不阻塞返回。 */
internal class PortraitExitFrame(private val scope: CoroutineScope) {
    class Source(val view: PlayerView, val bvid: String, val cid: Long)
    class Preview(val player: Player, val bvid: String, val cid: Long, val image: ImageBitmap)

    var source: Source? = null
    var preview by mutableStateOf<Preview?>(null)
        private set
    private var capturing = false

    fun exit(player: Player, stillInPortrait: () -> Boolean, leave: () -> Unit) {
        if (capturing || !stillInPortrait()) return
        val current = source
        val surface = current?.view?.videoSurfaceView
        if (current == null || current.view.player !== player || surface == null ||
            !surface.isShown || surface.width <= 0 || surface.height <= 0
        ) {
            leave()
            return
        }
        val media = player.currentMediaItem
        if (!matchesPortraitExitMedia(current.bvid, current.cid, media?.mediaId)) {
            leave()
            return
        }
        val scale = minOf(1f, 640f / maxOf(surface.width, surface.height))
        val width = (surface.width * scale).roundToInt().coerceAtLeast(1)
        val height = (surface.height * scale).roundToInt().coerceAtLeast(1)
        capturing = true
        scope.launch {
            try {
                val bitmap = withTimeoutOrNull(PORTRAIT_CAPTURE_TIMEOUT_MS) {
                    captureVideoAmbientFrame(current.view, width, height)
                }
                if (!stillInPortrait()) {
                    bitmap?.recycle()
                    return@launch
                }
                if (bitmap != null && source === current && current.view.player === player &&
                    current.view.isShown && player.currentMediaItem == media
                ) {
                    preview = Preview(player, current.bvid, current.cid, bitmap.asImageBitmap())
                } else {
                    bitmap?.recycle()
                }
                leave()
            } finally {
                capturing = false
            }
        }
    }

    fun clear(expected: Preview) {
        if (preview === expected) preview = null
    }
}

internal fun matchesPortraitExitMedia(bvid: String, cid: Long, mediaId: String?): Boolean =
    bvid.isNotBlank() && cid > 0L && (mediaId == bvid || mediaId == resolvePortraitMediaId(bvid, cid))

@Composable
internal fun PortraitExitSource(view: PlayerView?, bvid: String, cid: Long) {
    val handoff = LocalPortraitExitFrame.current ?: return
    DisposableEffect(handoff, view, bvid, cid) {
        val source = view?.takeIf { cid > 0L }?.let { PortraitExitFrame.Source(it, bvid, cid) }
        if (source != null) handoff.source = source
        onDispose { if (handoff.source === source) handoff.source = null }
    }
}

@Composable
internal fun portraitExitPreview(params: VideoPlayerOutputStageParams): ImageBitmap? {
    val handoff = LocalPortraitExitFrame.current ?: return null
    val preview = handoff.preview ?: return null
    val info = (params.uiState as? VideoPlaybackUiState.Success)?.info
    val visible = params.shouldBindDirectPlayerView && !params.isInPipMode && !params.isAudioOnly &&
        !params.isPortraitFullscreen && params.hostLifecycleStarted &&
        !params.requiresHdrSurface && !params.shouldUseAnime4kPipeline &&
        preview.player === params.playerState.player && preview.bvid == info?.bvid && preview.cid == info?.cid
    LaunchedEffect(preview, visible, params.playing) {
        if (visible && !params.playing) return@LaunchedEffect
        if (visible) {
            val view = params.playerViewState.value
            val start = preview.player.currentPosition
            delay(FOREGROUND_SURFACE_RECOVERY_TIMEOUT_MS)
            if (view != null && params.playerViewState.value === view && view.isShown &&
                view.player === preview.player && !params.hasCurrentOutputFrameState.value &&
                matchesPortraitExitMedia(preview.bvid, preview.cid, preview.player.currentMediaItem?.mediaId) &&
                preview.player.isPlaying && preview.player.currentPosition > start
            ) {
                rebindPlayerSurfaceIfNeeded(view, preview.player)
                delay(FOREGROUND_SURFACE_RECOVERY_TIMEOUT_MS)
            }
        }
        handoff.clear(preview)
    }
    LaunchedEffect(preview, params.hasCurrentOutputFrame) {
        if (params.hasCurrentOutputFrame) {
            withFrameNanos { }
            withFrameNanos { }
            handoff.clear(preview)
        }
    }
    return preview.image.takeIf { visible }
}
