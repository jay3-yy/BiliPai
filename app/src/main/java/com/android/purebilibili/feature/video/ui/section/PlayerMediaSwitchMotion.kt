package com.android.purebilibili.feature.video.ui.section

import com.android.purebilibili.feature.video.playback.next.PlaybackSwitchKind
import com.android.purebilibili.feature.video.playback.next.PiliPlaybackOrder
import com.android.purebilibili.feature.video.playback.next.episodesInPublishOrder
import com.android.purebilibili.feature.video.playback.next.playbackStep
import com.android.purebilibili.feature.video.ui.components.resolveCollectionSubscriptionId

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.first
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import com.android.purebilibili.core.ui.motion.AppMotionEasing
import com.android.purebilibili.data.model.response.UgcSeason
import com.android.purebilibili.feature.video.player.PlaylistItem
import com.android.purebilibili.feature.video.viewmodel.VideoPlaybackUiState

internal const val PLAYER_MEDIA_SWITCH_DURATION_MS = 260
internal const val PLAYER_MEDIA_SWITCH_REDUCED_MOTION_DURATION_MS = 110
internal const val PLAYER_MEDIA_SWITCH_HORIZONTAL_TRAVEL_FRACTION = 0.06f
internal const val PLAYER_MEDIA_SWITCH_VERTICAL_TRAVEL_FRACTION = 0.08f
internal const val PLAYER_MEDIA_SWITCH_START_SCALE = 0.968f
internal const val PLAYER_MEDIA_SWITCH_START_ALPHA = 0.18f

internal enum class PlayerMediaSwitchAxis {
    Horizontal,
    Vertical,
}

internal enum class PlayerMediaSwitchDirection(val wireValue: String) {
    None(""),
    FromRight("from_right"),
    FromLeft("from_left"),
    FromBottom("from_bottom"),
    FromTop("from_top"),
}

internal fun resolvePlayerMediaSwitchDirectionFromWireValue(
    raw: String?,
    fallback: PlayerMediaSwitchDirection = PlayerMediaSwitchDirection.FromRight,
): PlayerMediaSwitchDirection = when (raw?.trim()) {
    PlayerMediaSwitchDirection.FromRight.wireValue -> PlayerMediaSwitchDirection.FromRight
    PlayerMediaSwitchDirection.FromLeft.wireValue -> PlayerMediaSwitchDirection.FromLeft
    PlayerMediaSwitchDirection.FromBottom.wireValue -> PlayerMediaSwitchDirection.FromBottom
    PlayerMediaSwitchDirection.FromTop.wireValue -> PlayerMediaSwitchDirection.FromTop
    else -> fallback
}

/**
 * 纵向抽屉列表（如全屏右侧「TA的投稿 / 推荐视频」）点击条目时的方向感知：
 * - 当前播放项位于列表内时：点上方条目从上滑入（FromTop），点下方条目从下滑入（FromBottom）；
 * - 当前播放项不在列表内时：回落为横屏默认前进方向（FromRight）。
 */
internal fun resolveVerticalDrawerItemSwitchDirection(
    targetIndex: Int,
    currentIndex: Int,
): PlayerMediaSwitchDirection = when {
    currentIndex >= 0 && targetIndex in 0 until currentIndex -> PlayerMediaSwitchDirection.FromTop
    currentIndex >= 0 && targetIndex > currentIndex -> PlayerMediaSwitchDirection.FromBottom
    else -> PlayerMediaSwitchDirection.FromRight
}

internal data class PlayerMediaOrderSnapshot(
    val mediaKey: String,
    val primaryId: String,
    val cid: Long,
    val pageIndex: Int? = null,
    val seasonKey: String? = null,
    val seasonIndex: Int? = null,
    val playlistIndex: Int? = null,
    val kind: PlaybackSwitchKind? = null,
    val reversePages: Boolean = false,
)

internal data class PlayerMediaSwitchLayerFrame(
    val translationXPx: Float,
    val translationYPx: Float,
    val scale: Float,
    val alpha: Float,
) {
    companion object {
        val Identity = PlayerMediaSwitchLayerFrame(
            translationXPx = 0f,
            translationYPx = 0f,
            scale = 1f,
            alpha = 1f,
        )
    }
}

/**
 * 统一解析视频/番剧切换的运动轴向：
 * - 竖屏全屏或竖屏内联播放：沿垂直轴（上 / 下）切换；
 * - 横屏全屏或横屏大屏分栏：沿水平轴（左 / 右）切换。
 */
internal fun resolvePlayerMediaSwitchAxis(
    isLandscapeWindow: Boolean,
    isFullscreen: Boolean,
    isPortraitFullscreen: Boolean,
): PlayerMediaSwitchAxis = when {
    isPortraitFullscreen || (isFullscreen && !isLandscapeWindow) -> PlayerMediaSwitchAxis.Vertical
    isLandscapeWindow -> PlayerMediaSwitchAxis.Horizontal
    else -> PlayerMediaSwitchAxis.Vertical
}

/**
 * 判断两次媒体快照是否属于真正的切集 / 切视频，排除首帧加载与同一视频初始 cid 补全。
 */
internal fun isPlayerMediaSwitchTransition(
    previous: PlayerMediaOrderSnapshot?,
    current: PlayerMediaOrderSnapshot?,
): Boolean {
    if (previous == null || current == null) return false
    if (previous.mediaKey.isBlank() || current.mediaKey.isBlank()) return false
    if (previous.mediaKey == current.mediaKey) return false
    if (previous.primaryId.isNotBlank() &&
        previous.primaryId == current.primaryId &&
        (previous.cid <= 0L || current.cid <= 0L)
    ) {
        return false
    }
    return true
}

internal fun shouldRetainPreviousSnapshotOnTransientCidReset(
    previous: PlayerMediaOrderSnapshot?,
    current: PlayerMediaOrderSnapshot,
): Boolean = previous != null &&
    previous.primaryId.isNotBlank() &&
    previous.primaryId == current.primaryId &&
    previous.cid > 0L &&
    current.cid <= 0L

/**
 * 根据同序列内的索引变化自动判断前进 (+1) 或后退 (-1)：
 * 优先级：同视频分 P -> 外部播放列表 -> 同合集 / 番剧季 -> 默认前进 (+1)。
 */
internal fun resolvePlayerMediaSwitchStepSign(
    previous: PlayerMediaOrderSnapshot,
    current: PlayerMediaOrderSnapshot,
): Int {
    if (previous.primaryId.isNotBlank() &&
        previous.primaryId == current.primaryId &&
        previous.pageIndex != null &&
        current.pageIndex != null &&
        previous.pageIndex != current.pageIndex
    ) {
        return if ((current.pageIndex < previous.pageIndex) != current.reversePages) -1 else 1
    }
    if (previous.playlistIndex != null &&
        current.playlistIndex != null &&
        previous.playlistIndex != current.playlistIndex
    ) {
        return if (current.playlistIndex < previous.playlistIndex) -1 else 1
    }
    if (!previous.seasonKey.isNullOrBlank() &&
        previous.seasonKey == current.seasonKey &&
        previous.seasonIndex != null &&
        current.seasonIndex != null &&
        previous.seasonIndex != current.seasonIndex
    ) {
        return if (current.seasonIndex < previous.seasonIndex) -1 else 1
    }
    return 1
}

/**
 * 综合布局方向与序列顺序，自动解析上下左右四个进入方向。
 */
internal fun resolvePlayerMediaSwitchDirection(
    previous: PlayerMediaOrderSnapshot?,
    current: PlayerMediaOrderSnapshot?,
    isLandscapeWindow: Boolean,
    isFullscreen: Boolean,
    isPortraitFullscreen: Boolean,
    isInPipMode: Boolean,
): PlayerMediaSwitchDirection {
    if (isInPipMode || previous == null || current == null || !isPlayerMediaSwitchTransition(previous, current)) {
        return PlayerMediaSwitchDirection.None
    }
    val kind = current.kind ?: playbackStep(resolvePlayerMediaSwitchStepSign(previous, current) > 0)
    return resolveSwitchDirection(kind, resolvePlayerMediaSwitchAxis(
        isLandscapeWindow, isFullscreen, isPortraitFullscreen,
    ))
}

internal fun resolveSwitchDirection(
    kind: PlaybackSwitchKind,
    axis: PlayerMediaSwitchAxis,
): PlayerMediaSwitchDirection = when (kind) {
    PlaybackSwitchKind.Gesture -> PlayerMediaSwitchDirection.None
    PlaybackSwitchKind.FromTop -> PlayerMediaSwitchDirection.FromTop
    PlaybackSwitchKind.FromBottom -> PlayerMediaSwitchDirection.FromBottom
    PlaybackSwitchKind.Forward -> if (axis == PlayerMediaSwitchAxis.Vertical) {
        PlayerMediaSwitchDirection.FromBottom
    } else PlayerMediaSwitchDirection.FromRight
    PlaybackSwitchKind.Backward -> if (axis == PlayerMediaSwitchAxis.Vertical) {
        PlayerMediaSwitchDirection.FromTop
    } else PlayerMediaSwitchDirection.FromLeft
}

internal fun switchKindFromDirection(raw: String?): PlaybackSwitchKind? = when (raw) {
    com.android.purebilibili.feature.video.screen.VIDEO_SWITCH_GESTURE -> PlaybackSwitchKind.Gesture
    PlayerMediaSwitchDirection.FromTop.wireValue -> PlaybackSwitchKind.FromTop
    PlayerMediaSwitchDirection.FromBottom.wireValue -> PlaybackSwitchKind.FromBottom
    PlayerMediaSwitchDirection.FromLeft.wireValue -> PlaybackSwitchKind.Backward
    PlayerMediaSwitchDirection.FromRight.wireValue -> PlaybackSwitchKind.Forward
    else -> null
}

/** 在离开旧详情前读取合集展示顺序，Loading 阶段不再依赖新片详情。 */
internal fun resolveCollectionSwitchKind(
    info: com.android.purebilibili.data.model.response.ViewInfo?,
    targetBvid: String,
    targetCid: Long,
): PlaybackSwitchKind? {
    val season = info?.ugc_season ?: return null
    val episodes = season.episodesInPublishOrder()
    fun index(bvid: String, cid: Long): Int {
        val exact = episodes.indexOfFirst { it.bvid == bvid && it.cid == cid }
        return if (exact >= 0) exact else episodes.indexOfFirst { it.bvid == bvid }
    }
    val source = index(info.bvid, info.cid)
    val target = index(targetBvid, targetCid)
    if (source < 0 || target < 0 || source == target) return null
    return playbackStep((target - source) * PiliPlaybackOrder.seasonStep(info) > 0)
}

/**
 * 计算纯 GPU 图层帧（轻量位移 + 淡入 + 轻微聚焦缩放）：
 * - 仅在绘制阶段由 graphicsLayer 消费，不触发任何测量或布局；
 * - SurfaceView / HDR / Anime4K 传入 surfaceTransformSupported=false 时保持 Identity，
 *   由上层 Compose 封面层承接方向动画，避免 SurfaceView 挖洞错位；
 * - 减少动态效果时关闭位移与缩放，仅保留短时柔化淡入。
 */
internal fun resolvePlayerMediaSwitchLayerFrame(
    direction: PlayerMediaSwitchDirection,
    progress: Float,
    widthPx: Float,
    heightPx: Float,
    reducedMotion: Boolean,
    surfaceTransformSupported: Boolean,
): PlayerMediaSwitchLayerFrame {
    val p = progress.coerceIn(0f, 1f)
    if (direction == PlayerMediaSwitchDirection.None ||
        !surfaceTransformSupported ||
        p >= 0.999f ||
        widthPx <= 1f ||
        heightPx <= 1f
    ) {
        return PlayerMediaSwitchLayerFrame.Identity
    }
    if (reducedMotion) {
        return PlayerMediaSwitchLayerFrame(
            translationXPx = 0f,
            translationYPx = 0f,
            scale = 1f,
            alpha = (0.82f + 0.18f * p).coerceIn(0f, 1f),
        )
    }
    val remaining = 1f - p
    val travelX = widthPx * PLAYER_MEDIA_SWITCH_HORIZONTAL_TRAVEL_FRACTION
    val travelY = heightPx * PLAYER_MEDIA_SWITCH_VERTICAL_TRAVEL_FRACTION
    val translationX = when (direction) {
        PlayerMediaSwitchDirection.FromRight -> travelX * remaining
        PlayerMediaSwitchDirection.FromLeft -> -travelX * remaining
        PlayerMediaSwitchDirection.FromBottom,
        PlayerMediaSwitchDirection.FromTop,
        PlayerMediaSwitchDirection.None,
        -> 0f
    }
    val translationY = when (direction) {
        PlayerMediaSwitchDirection.FromBottom -> travelY * remaining
        PlayerMediaSwitchDirection.FromTop -> -travelY * remaining
        PlayerMediaSwitchDirection.FromRight,
        PlayerMediaSwitchDirection.FromLeft,
        PlayerMediaSwitchDirection.None,
        -> 0f
    }
    val scale = PLAYER_MEDIA_SWITCH_START_SCALE + (1f - PLAYER_MEDIA_SWITCH_START_SCALE) * p
    val alpha = (PLAYER_MEDIA_SWITCH_START_ALPHA + (1f - PLAYER_MEDIA_SWITCH_START_ALPHA) * p)
        .coerceIn(0f, 1f)
    return PlayerMediaSwitchLayerFrame(
        translationXPx = translationX,
        translationYPx = translationY,
        scale = scale,
        alpha = alpha,
    )
}

internal fun buildVideoMediaOrderSnapshot(
    bvid: String,
    requestCid: Long,
    uiState: VideoPlaybackUiState,
    ugcSeason: UgcSeason?,
    hasExternalPlaylist: Boolean,
    playlist: List<PlaylistItem>,
    playlistCurrentIndex: Int,
    kind: PlaybackSwitchKind? = null,
    reversePages: Boolean = PiliPlaybackOrder.pageStep(bvid) < 0,
): PlayerMediaOrderSnapshot? {
    val cleanBvid = bvid.trim()
    if (cleanBvid.isEmpty()) return null
    val successInfo = (uiState as? VideoPlaybackUiState.Success)
        ?.info
        ?.takeIf { it.bvid == cleanBvid }
    val effectiveCid = successInfo?.cid?.takeIf { it > 0L } ?: requestCid.coerceAtLeast(0L)
    val pageIndex = successInfo?.pages?.takeIf { it.size > 1 }?.let { pages ->
        pages.indexOfFirst { it.cid == effectiveCid }.takeIf { it >= 0 }
    }
    val effectiveSeason = successInfo?.ugc_season ?: ugcSeason
    val seasonKey = effectiveSeason?.let(::resolveCollectionSubscriptionId)
        ?.takeIf { it > 0L }?.let { "ugc:$it" }
    val seasonIndex = effectiveSeason?.let { season ->
        val episodes = season.episodesInPublishOrder()
        episodes.indexOfFirst { ep ->
            ep.bvid == cleanBvid && (effectiveCid <= 0L || ep.cid == effectiveCid)
        }.takeIf { it >= 0 }
            ?: episodes.indexOfFirst { it.bvid == cleanBvid }.takeIf { it >= 0 }
    }
    val playlistIndex = if (hasExternalPlaylist && playlist.isNotEmpty()) {
        playlist.getOrNull(playlistCurrentIndex)
            ?.takeIf { it.bvid == cleanBvid && (effectiveCid <= 0L || it.cid == 0L || it.cid == effectiveCid) }
            ?.let { playlistCurrentIndex }
            ?: playlist.indexOfFirst {
                it.bvid == cleanBvid && (effectiveCid <= 0L || it.cid == 0L || it.cid == effectiveCid)
            }.takeIf { it >= 0 }
            ?: playlist.indexOfFirst { it.bvid == cleanBvid }.takeIf { it >= 0 }
    } else {
        null
    }
    return PlayerMediaOrderSnapshot(
        mediaKey = "$cleanBvid:$effectiveCid",
        primaryId = cleanBvid,
        cid = effectiveCid,
        pageIndex = pageIndex,
        seasonKey = seasonKey,
        seasonIndex = seasonIndex,
        playlistIndex = playlistIndex,
        kind = kind,
        reversePages = reversePages,
    )
}

internal fun buildBangumiMediaOrderSnapshot(
    seasonId: Long,
    epId: Long,
    cid: Long,
    currentPageIndex: Int,
    kind: PlaybackSwitchKind? = null,
): PlayerMediaOrderSnapshot? {
    if (epId <= 0L && cid <= 0L) return null
    val primaryId = if (epId > 0L) "ep:$epId" else "cid:$cid"
    val seasonKey = if (seasonId > 0L) "bangumi:$seasonId" else "bangumi"
    return PlayerMediaOrderSnapshot(
        mediaKey = "$seasonId:$epId:$cid",
        primaryId = primaryId,
        cid = cid,
        seasonKey = seasonKey,
        seasonIndex = currentPageIndex.takeIf { it >= 0 },
        kind = kind,
    )
}

/** 每次有效切换独占一个实例，旧图片回调只能唤醒旧实例。 */
@Stable
internal class PlayerMediaSwitchMotionState(
    val direction: PlayerMediaSwitchDirection,
) {
    val progress = Animatable(0f)
    var coverReady by mutableStateOf(false)
        private set

    fun canStart(frameReady: Boolean): Boolean = coverReady || frameReady

    fun onCoverReady() {
        coverReady = true
    }
}

internal data class PlayerMediaSwitchTimeline(
    val last: PlayerMediaOrderSnapshot? = null,
    val motion: PlayerMediaSwitchMotionState? = null,
) {
    fun observe(
        target: PlayerMediaOrderSnapshot?,
        landscape: Boolean,
        fullscreen: Boolean,
        portraitFullscreen: Boolean,
        enabled: Boolean,
    ): PlayerMediaSwitchTimeline {
        if (!enabled) return PlayerMediaSwitchTimeline(target ?: last)
        if (target == null || target == last || shouldRetainPreviousSnapshotOnTransientCidReset(last, target)) return this
        if (!isPlayerMediaSwitchTransition(last, target)) return copy(last = target)
        val direction = resolvePlayerMediaSwitchDirection(
            last, target, landscape, fullscreen, portraitFullscreen, isInPipMode = false,
        )
        return PlayerMediaSwitchTimeline(
            last = target,
            motion = if (direction == PlayerMediaSwitchDirection.None) null else PlayerMediaSwitchMotionState(direction),
        )
    }
}

@Composable
internal fun rememberPlayerMediaSwitchMotionState(
    snapshot: PlayerMediaOrderSnapshot?,
    isLandscapeWindow: Boolean,
    isFullscreen: Boolean,
    isPortraitFullscreen: Boolean,
    isInPipMode: Boolean,
    reducedMotion: Boolean,
    frameReady: Boolean,
    enabled: Boolean,
): PlayerMediaSwitchMotionState? {
    // 改变窗口、退出全屏时直接落位，旧坐标系下的等待与进度不带到新宿主。
    var timeline by remember(isLandscapeWindow, isFullscreen, isPortraitFullscreen) {
        mutableStateOf(PlayerMediaSwitchTimeline())
    }
    val next = timeline.observe(
        snapshot, isLandscapeWindow, isFullscreen, isPortraitFullscreen, enabled && !isInPipMode,
    )
    if (next != timeline) SideEffect { timeline = next }
    val motion = next.motion ?: return null
    val latestFrameReady by rememberUpdatedState(frameReady)
    val latestReducedMotion by rememberUpdatedState(reducedMotion)
    LaunchedEffect(motion) {
        // 不给加载或黑底计时。切换目标、画中画或宿主退出会取消等待和动画。
        snapshotFlow { motion.canStart(latestFrameReady) }.first { it }
        motion.progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = if (latestReducedMotion) {
                    PLAYER_MEDIA_SWITCH_REDUCED_MOTION_DURATION_MS
                } else PLAYER_MEDIA_SWITCH_DURATION_MS,
                easing = AppMotionEasing.Md3Standard,
            ),
        )
        if (timeline.motion === motion) timeline = timeline.copy(motion = null)
    }
    return motion
}

internal fun Modifier.playerMediaSwitchLayer(
    state: PlayerMediaSwitchMotionState?,
    surfaceTransformSupportedProvider: () -> Boolean,
    reducedMotionProvider: () -> Boolean,
): Modifier = if (state == null) this else graphicsLayer {
    if (!surfaceTransformSupportedProvider()) return@graphicsLayer
    val frame = resolvePlayerMediaSwitchLayerFrame(
        direction = state.direction,
        progress = state.progress.value,
        widthPx = size.width,
        heightPx = size.height,
        reducedMotion = reducedMotionProvider(),
        surfaceTransformSupported = true,
    )
    transformOrigin = TransformOrigin.Center
    translationX = frame.translationXPx
    translationY = frame.translationYPx
    scaleX = frame.scale
    scaleY = frame.scale
    alpha = frame.alpha
}
