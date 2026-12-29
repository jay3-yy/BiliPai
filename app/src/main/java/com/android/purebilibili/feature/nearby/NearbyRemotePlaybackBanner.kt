package com.android.purebilibili.feature.nearby

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.SmartDisplay
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.purebilibili.R
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppPopupSurface
import com.android.purebilibili.core.ui.AppPopupSurfaceType
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.components.AppBlurredNumericText
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppLinearProgressIndicator
import com.android.purebilibili.core.ui.components.AppPrimaryButton
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import com.android.purebilibili.core.ui.motion.continuityTween
import com.android.purebilibili.core.ui.motion.rememberSystemReduceMotion
import com.android.purebilibili.core.ui.rememberVisualWorkActiveState
import com.android.purebilibili.core.util.localizedString
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal fun resolveNearbyLiveTickDelayMs(speed: Float): Long {
    val safeSpeed = speed.coerceIn(0.25f, 4f)
    return (1_000f / safeSpeed).toLong().coerceIn(400L, 1_000L)
}

/**
 * 遵守前台视觉预算的对端播放实时跳秒：
 * 仅在非直播、对端正在播放且当前页面活跃聚焦时推进；暂停、退后台或失焦立即停止定时循环。
 */
@Composable
internal fun rememberNearbyLivePlaybackPositionMs(media: NearbyVideo): Long {
    val visualActive by rememberVisualWorkActiveState()
    var nowMs by remember(media.contentKey, media.positionMs, media.updatedAtMs, media.playing) {
        androidx.compose.runtime.mutableLongStateOf(System.currentTimeMillis())
    }
    LaunchedEffect(
        media.contentKey,
        media.positionMs,
        media.updatedAtMs,
        media.speed,
        media.playing,
        media.isLive,
        visualActive,
    ) {
        nowMs = System.currentTimeMillis()
        if (media.isLive || !media.playing || !visualActive) return@LaunchedEffect
        val stepMs = resolveNearbyLiveTickDelayMs(media.speed)
        while (true) {
            delay(stepMs)
            nowMs = System.currentTimeMillis()
        }
    }
    return estimateNearbyPlaybackPositionMs(media, nowMs)
}

internal data class NearbyTransferPillState(
    val id: String,
    val peerName: String,
    val media: NearbyVideo,
    val stageLabel: String,
    val progress: Float,
    val outgoing: Boolean,
    val completed: Boolean = false,
    val seamlessFromStage: Boolean = false,
    val onCancel: () -> Unit,
)

internal data class NearbyFailureNoticeState(
    val id: String,
    val peerName: String,
    val reason: String,
    val onRetry: (() -> Unit)?,
    val onOpenDevices: () -> Unit,
    val onDismiss: () -> Unit,
)

internal sealed interface NearbyTopOverlayState {
    data object None : NearbyTopOverlayState
    data class Transfer(val state: NearbyTransferPillState) : NearbyTopOverlayState
    data class FailureNotice(val state: NearbyFailureNoticeState) : NearbyTopOverlayState
    data class PreferenceHint(val state: NearbyPreferenceHint) : NearbyTopOverlayState
    data class RemotePlayback(val playback: NearbyRemotePlayback, val busy: Boolean) : NearbyTopOverlayState
}

internal fun resolveNearbyTopOverlayKey(state: NearbyTopOverlayState): String = when (state) {
    NearbyTopOverlayState.None -> "none"
    is NearbyTopOverlayState.Transfer -> "transfer"
    is NearbyTopOverlayState.FailureNotice -> "failure:${state.state.id}"
    is NearbyTopOverlayState.PreferenceHint -> "pref:${state.state.id}"
    is NearbyTopOverlayState.RemotePlayback -> "remote:${state.playback.peer.pin}:${state.playback.video.contentKey}"
}

/**
 * 顶部统一非阻塞浮条槽位：
 * - 单一 [AnimatedContent] 管理传输进度、失败回落提示、偏好差异与远端播放浮条，彻底消除多条浮条切换重叠；
 * - 发送舞台抛飞完成后以 `seamlessFromStage = true` 原地承接为进度胶囊，无“消失→重新滑下”的闪跳；
 * - 仅使用一次性入场/退场动画，无无限循环动画。
 */
@Composable
internal fun NearbyTopOverlaySlot(
    overlay: NearbyTopOverlayState,
    onPullRemote: (NearbyPeer) -> Unit,
    onDismissRemote: (NearbyRemotePlayback) -> Unit,
    onSyncDanmaku: (NearbyPreferenceHint, Boolean) -> Unit,
    onSwitchQuality: (NearbyPreferenceHint, Int) -> Unit,
    onSwitchAudioQuality: (NearbyPreferenceHint, Int) -> Unit,
    onSwitchAudioLang: (NearbyPreferenceHint, String) -> Unit,
    onDismissPreferenceHint: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val reduceMotion = rememberSystemReduceMotion()
    AnimatedContent(
        targetState = overlay,
        contentKey = ::resolveNearbyTopOverlayKey,
        transitionSpec = {
            if (reduceMotion) {
                EnterTransition.None togetherWith ExitTransition.None
            } else {
                val seamlessTransfer = targetState is NearbyTopOverlayState.Transfer &&
                    (targetState as NearbyTopOverlayState.Transfer).state.seamlessFromStage &&
                    initialState is NearbyTopOverlayState.None
                val enter = when {
                    targetState is NearbyTopOverlayState.None -> EnterTransition.None
                    seamlessTransfer -> fadeIn(continuityTween(120))
                    initialState !is NearbyTopOverlayState.None -> fadeIn(continuityTween(180))
                    else -> fadeIn(continuityTween(200)) + slideInVertically(continuityTween(240)) { -it / 2 }
                }
                val exit = when {
                    initialState is NearbyTopOverlayState.None -> ExitTransition.None
                    targetState !is NearbyTopOverlayState.None -> fadeOut(continuityTween(140))
                    else -> fadeOut(continuityTween(160)) + slideOutVertically(continuityTween(180)) { -it / 2 }
                }
                enter togetherWith exit
            }
        },
        label = "nearbyTopOverlaySlot",
        modifier = modifier
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) { current ->
        when (current) {
            NearbyTopOverlayState.None -> Unit
            is NearbyTopOverlayState.Transfer -> NearbyTransferStatusCard(
                transfer = current.state,
                reduceMotion = reduceMotion,
            )
            is NearbyTopOverlayState.FailureNotice -> NearbyFailureNoticeCard(
                notice = current.state,
                reduceMotion = reduceMotion,
            )
            is NearbyTopOverlayState.PreferenceHint -> NearbyPreferenceHintCard(
                hint = current.state,
                reduceMotion = reduceMotion,
                onSyncDanmaku = onSyncDanmaku,
                onSwitchQuality = onSwitchQuality,
                onSwitchAudioQuality = onSwitchAudioQuality,
                onSwitchAudioLang = onSwitchAudioLang,
                onDismiss = onDismissPreferenceHint,
            )
            is NearbyTopOverlayState.RemotePlayback -> NearbyRemotePlaybackCard(
                playback = current.playback,
                busy = current.busy,
                reduceMotion = reduceMotion,
                onPull = onPullRemote,
                onDismiss = onDismissRemote,
            )
        }
    }
}

@Composable
private fun NearbyRemotePlaybackCard(
    playback: NearbyRemotePlayback,
    busy: Boolean,
    reduceMotion: Boolean,
    onPull: (NearbyPeer) -> Unit,
    onDismiss: (NearbyRemotePlayback) -> Unit,
) {
    val media = playback.video
    val density = LocalDensity.current
    val dismissThresholdPx = with(density) { 36.dp.toPx() }
    val dragOffsetY = remember(playback.peer.pin, media.contentKey) { Animatable(0f) }
    var dragging by remember(playback.peer.pin, media.contentKey) { mutableStateOf(false) }
    var activeDragY by remember(playback.peer.pin, media.contentKey) { mutableFloatStateOf(0f) }
    val scope = rememberCoroutineScope()
    val latestCurrent by rememberUpdatedState(playback)
    val latestOnDismiss by rememberUpdatedState(onDismiss)

    LaunchedEffect(playback.peer.pin, media.contentKey) {
        dragging = false
        activeDragY = 0f
        dragOffsetY.snapTo(0f)
    }

    val estimatedPosMs = rememberNearbyLivePlaybackPositionMs(media)
    val prefSummary = formatNearbyPreferenceSummary(media, includeSpeed = true)
    val statusSubtitle = buildString {
        append(localizedString(R.string.w15_nb_from_prefix, "来自 "))
        append(playback.peer.name)
        append(" · ")
        if (media.isLive) {
            if (media.uname.isNotBlank()) append("${media.uname} · ")
            append(localizedString(R.string.w15_nb_live_now, "直播中"))
        } else {
            append(if (media.playing) localizedString(R.string.w15_nb_playing_at, "播放至 ") else localizedString(R.string.w15_nb_paused_at, "暂停在 "))
            append(formatNearbyDuration(estimatedPosMs))
        }
        if (prefSummary.isNotBlank()) {
            append(" · ")
            append(prefSummary)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 460.dp)
            .pointerInput(playback.peer.pin, media.contentKey, reduceMotion) {
                detectVerticalDragGestures(
                    onDragStart = {
                        activeDragY = dragOffsetY.value
                        dragging = true
                    },
                    onDragCancel = {
                        val releaseY = activeDragY
                        dragging = false
                        scope.launch {
                            dragOffsetY.snapTo(releaseY)
                            if (reduceMotion) dragOffsetY.snapTo(0f)
                            else dragOffsetY.animateTo(
                                0f,
                                spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessMediumLow,
                                ),
                            )
                        }
                    },
                    onDragEnd = {
                        val releaseY = activeDragY
                        dragging = false
                        if (releaseY <= -dismissThresholdPx) {
                            latestOnDismiss(latestCurrent)
                        } else {
                            scope.launch {
                                dragOffsetY.snapTo(releaseY)
                                if (reduceMotion) dragOffsetY.snapTo(0f)
                                else dragOffsetY.animateTo(
                                    0f,
                                    spring(
                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                        stiffness = Spring.StiffnessMediumLow,
                                    ),
                                )
                            }
                        }
                    },
                ) { change, dragAmount ->
                    change.consume()
                    activeDragY = (activeDragY + dragAmount).coerceIn(-dismissThresholdPx * 2.5f, 0f)
                }
            },
    ) {
        AppPopupSurface(
            type = AppPopupSurfaceType.MENU,
            shape = AppShapes.container(ContainerLevel.Card),
            containerColor = AppSurfaceTokens.surfaceContainerHigh(),
            tonalElevation = 4.dp,
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    val y = if (dragging) activeDragY else dragOffsetY.value
                    translationY = y
                    val dismissFraction = (-y / (dismissThresholdPx * 2.5f)).coerceIn(0f, 1f)
                    alpha = 1f - dismissFraction * 0.45f
                },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 10.dp, top = 6.dp, bottom = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 28.dp, height = 3.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(AppContentColors.secondaryText().copy(alpha = 0.28f)),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    // 左侧封面与信息主体点击即可直接拉回续播，右侧关闭按钮独立不误触。
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(enabled = !busy) { onPull(playback.peer) }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 64.dp, height = 42.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(AppSurfaceTokens.surfaceContainerHighest()),
                            contentAlignment = Alignment.Center,
                        ) {
                            Crossfade(
                                targetState = media.cover,
                                animationSpec = continuityTween(if (reduceMotion) 0 else 200),
                                label = "nearbyBannerCover",
                            ) { coverUrl ->
                                if (coverUrl.isNotBlank()) {
                                    PageAwareAsyncImage(
                                        model = coverUrl,
                                        contentDescription = null,
                                        modifier = Modifier.size(width = 64.dp, height = 42.dp),
                                        contentScale = ContentScale.Crop,
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier.size(width = 64.dp, height = 42.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        AppIcon(
                                            imageVector = nearbyMediaIcon(media),
                                            contentDescription = null,
                                            tint = AppContentColors.secondaryText(),
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(3.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(Color.Black.copy(alpha = 0.65f))
                                    .padding(horizontal = 4.dp, vertical = 1.dp),
                            ) {
                                AppText(
                                    text = media.mediaTypeLabel,
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            }
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                AppIcon(
                                    imageVector = nearbyDeviceIcon(playback.peer.formFactor),
                                    contentDescription = null,
                                    tint = AppContentColors.accent(),
                                    modifier = Modifier.size(14.dp),
                                )
                                AppBlurredNumericText(
                                    text = statusSubtitle,
                                    color = AppContentColors.accent(),
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            AppText(
                                text = media.title.ifBlank { media.mediaTypeLabel },
                                color = AppContentColors.primaryText(),
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    AppPrimaryButton(
                        text = stringResource(R.string.w15_nb_handoff_short),
                        onClick = { onPull(playback.peer) },
                        enabled = !busy,
                        leadingIcon = Icons.Outlined.PlayArrow,
                    )

                    AppIconButton(
                        onClick = { onDismiss(playback) },
                        modifier = Modifier.size(36.dp),
                    ) {
                        AppIcon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = stringResource(R.string.w15_nb_defer_cd),
                            tint = AppContentColors.secondaryText(),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NearbyTransferStatusCard(
    transfer: NearbyTransferPillState,
    reduceMotion: Boolean,
) {
    val animatedProgress by animateFloatAsState(
        targetValue = transfer.progress.coerceIn(0f, 1f),
        animationSpec = continuityTween(if (reduceMotion) 0 else 280),
        label = "nearbyTransferProgress",
    )
    val header = when {
        transfer.completed && transfer.outgoing -> stringResource(R.string.w15_nb_handed_to_fmt, transfer.peerName)
        transfer.completed -> stringResource(R.string.w15_nb_resumed_banner)
        transfer.outgoing -> stringResource(R.string.w15_nb_sending_to_fmt, transfer.peerName, transfer.stageLabel)
        else -> stringResource(R.string.w15_nb_receiving_from_fmt, transfer.peerName, transfer.stageLabel)
    }

    AppPopupSurface(
        type = AppPopupSurfaceType.MENU,
        shape = AppShapes.container(ContainerLevel.Card),
        containerColor = AppSurfaceTokens.surfaceContainerHigh(),
        tonalElevation = 4.dp,
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 420.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 48.dp, height = 32.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(AppSurfaceTokens.surfaceContainerHighest()),
                    contentAlignment = Alignment.Center,
                ) {
                    if (transfer.media.cover.isNotBlank()) {
                        PageAwareAsyncImage(
                            model = transfer.media.cover,
                            contentDescription = null,
                            modifier = Modifier.matchParentSize(),
                            contentScale = ContentScale.Crop,
                        )
                    } else {
                        AppIcon(
                            imageVector = nearbyMediaIcon(transfer.media),
                            contentDescription = null,
                            tint = AppContentColors.secondaryText(),
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    AppText(
                        text = header,
                        color = AppContentColors.accent(),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    AppText(
                        text = transfer.media.title.ifBlank { transfer.media.mediaTypeLabel },
                        color = AppContentColors.primaryText(),
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (transfer.completed) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(AppContentColors.accent().copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        AppIcon(
                            imageVector = Icons.Outlined.Check,
                            contentDescription = stringResource(R.string.w15_nb_handoff_done),
                            tint = AppContentColors.accent(),
                            modifier = Modifier.size(16.dp),
                        )
                    }
                } else {
                    AppTextButton(onClick = transfer.onCancel) {
                        AppText(stringResource(R.string.w15_cancel))
                    }
                }
            }

            AppLinearProgressIndicator(
                progress = { animatedProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(RoundedCornerShape(999.dp)),
            )
        }
    }
}

/** 发送失败或对端拒收后的非阻塞顶部反馈卡：说明原因并提供重试/切设备出口，不打断原设备观影。 */
@Composable
private fun NearbyFailureNoticeCard(
    notice: NearbyFailureNoticeState,
    reduceMotion: Boolean,
) {
    val density = LocalDensity.current
    val dismissThresholdPx = with(density) { 32.dp.toPx() }
    val dragOffsetY = remember(notice.id) { Animatable(0f) }
    var dragging by remember(notice.id) { mutableStateOf(false) }
    var activeDragY by remember(notice.id) { mutableFloatStateOf(0f) }
    val scope = rememberCoroutineScope()
    val latestOnDismiss by rememberUpdatedState(notice.onDismiss)

    LaunchedEffect(notice.id) {
        dragging = false
        activeDragY = 0f
        dragOffsetY.snapTo(0f)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 460.dp)
            .pointerInput(notice.id, reduceMotion) {
                detectVerticalDragGestures(
                    onDragStart = {
                        activeDragY = dragOffsetY.value
                        dragging = true
                    },
                    onDragCancel = {
                        val releaseY = activeDragY
                        dragging = false
                        scope.launch {
                            dragOffsetY.snapTo(releaseY)
                            if (reduceMotion) dragOffsetY.snapTo(0f)
                            else dragOffsetY.animateTo(
                                0f,
                                spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessMediumLow,
                                ),
                            )
                        }
                    },
                    onDragEnd = {
                        val releaseY = activeDragY
                        dragging = false
                        if (releaseY <= -dismissThresholdPx) {
                            latestOnDismiss()
                        } else {
                            scope.launch {
                                dragOffsetY.snapTo(releaseY)
                                if (reduceMotion) dragOffsetY.snapTo(0f)
                                else dragOffsetY.animateTo(
                                    0f,
                                    spring(
                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                        stiffness = Spring.StiffnessMediumLow,
                                    ),
                                )
                            }
                        }
                    },
                ) { change, dragAmount ->
                    change.consume()
                    activeDragY = (activeDragY + dragAmount).coerceIn(-dismissThresholdPx * 2.5f, 0f)
                }
            },
    ) {
        AppPopupSurface(
            type = AppPopupSurfaceType.MENU,
            shape = AppShapes.container(ContainerLevel.Card),
            containerColor = AppSurfaceTokens.surfaceContainerHigh(),
            tonalElevation = 4.dp,
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    val y = if (dragging) activeDragY else dragOffsetY.value
                    translationY = y
                    val dismissFraction = (-y / (dismissThresholdPx * 2.5f)).coerceIn(0f, 1f)
                    alpha = 1f - dismissFraction * 0.45f
                },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(AppSurfaceTokens.error().copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        AppIcon(
                            imageVector = Icons.Outlined.ErrorOutline,
                            contentDescription = null,
                            tint = AppSurfaceTokens.error(),
                            modifier = Modifier.size(17.dp),
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        AppText(
                            text = stringResource(R.string.w15_nb_return_bounce_title_fmt, notice.peerName),
                            color = AppContentColors.primaryText(),
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        AppText(
                            text = notice.reason,
                            color = AppContentColors.secondaryText(),
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    AppIconButton(
                        onClick = notice.onDismiss,
                        modifier = Modifier.size(36.dp),
                    ) {
                        AppIcon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = stringResource(R.string.w15_nb_defer_cd),
                            tint = AppContentColors.secondaryText(),
                            modifier = Modifier.size(17.dp),
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppTextButton(onClick = notice.onOpenDevices) {
                        AppText(stringResource(R.string.w15_device))
                    }
                    notice.onRetry?.let { retryAction ->
                        AppTextButton(onClick = retryAction) {
                            AppText(stringResource(R.string.w15_retry))
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NearbyPreferenceHintCard(
    hint: NearbyPreferenceHint,
    reduceMotion: Boolean,
    onSyncDanmaku: (NearbyPreferenceHint, Boolean) -> Unit,
    onSwitchQuality: (NearbyPreferenceHint, Int) -> Unit,
    onSwitchAudioQuality: (NearbyPreferenceHint, Int) -> Unit,
    onSwitchAudioLang: (NearbyPreferenceHint, String) -> Unit,
    onDismiss: () -> Unit,
) {
    val density = LocalDensity.current
    val dismissThresholdPx = with(density) { 32.dp.toPx() }
    val dragOffsetY = remember(hint.id) { Animatable(0f) }
    var dragging by remember(hint.id) { mutableStateOf(false) }
    var activeDragY by remember(hint.id) { mutableFloatStateOf(0f) }
    val scope = rememberCoroutineScope()
    val latestOnDismiss by rememberUpdatedState(onDismiss)

    LaunchedEffect(hint.id) {
        dragging = false
        activeDragY = 0f
        dragOffsetY.snapTo(0f)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 460.dp)
            .pointerInput(hint.id, reduceMotion) {
                detectVerticalDragGestures(
                    onDragStart = {
                        activeDragY = dragOffsetY.value
                        dragging = true
                    },
                    onDragCancel = {
                        val releaseY = activeDragY
                        dragging = false
                        scope.launch {
                            dragOffsetY.snapTo(releaseY)
                            if (reduceMotion) dragOffsetY.snapTo(0f)
                            else dragOffsetY.animateTo(
                                0f,
                                spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessMediumLow,
                                ),
                            )
                        }
                    },
                    onDragEnd = {
                        val releaseY = activeDragY
                        dragging = false
                        if (releaseY <= -dismissThresholdPx) {
                            latestOnDismiss()
                        } else {
                            scope.launch {
                                dragOffsetY.snapTo(releaseY)
                                if (reduceMotion) dragOffsetY.snapTo(0f)
                                else dragOffsetY.animateTo(
                                    0f,
                                    spring(
                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                        stiffness = Spring.StiffnessMediumLow,
                                    ),
                                )
                            }
                        }
                    },
                ) { change, dragAmount ->
                    change.consume()
                    activeDragY = (activeDragY + dragAmount).coerceIn(-dismissThresholdPx * 2.5f, 0f)
                }
            },
    ) {
        AppPopupSurface(
            type = AppPopupSurfaceType.MENU,
            shape = AppShapes.container(ContainerLevel.Card),
            containerColor = AppSurfaceTokens.surfaceContainerHigh(),
            tonalElevation = 4.dp,
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    val y = if (dragging) activeDragY else dragOffsetY.value
                    translationY = y
                    val dismissFraction = (-y / (dismissThresholdPx * 2.5f)).coerceIn(0f, 1f)
                    alpha = 1f - dismissFraction * 0.45f
                },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(AppContentColors.accent().copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        AppIcon(
                            imageVector = Icons.Outlined.Tune,
                            contentDescription = null,
                            tint = AppContentColors.accent(),
                            modifier = Modifier.size(17.dp),
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        AppText(
                            text = hint.headline,
                            color = AppContentColors.primaryText(),
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        AppText(
                            text = hint.detail,
                            color = AppContentColors.secondaryText(),
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    AppIconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(36.dp),
                    ) {
                        AppIcon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = stringResource(R.string.w15_nb_close_pref_tip_cd),
                            tint = AppContentColors.secondaryText(),
                            modifier = Modifier.size(17.dp),
                        )
                    }
                }
                val hasActions = hint.targetQualityId != null ||
                    hint.targetAudioQualityId != null ||
                    hint.targetAudioLang != null ||
                    hint.targetDanmakuEnabled != null
                if (hasActions) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        hint.targetQualityId?.let { qn ->
                            val label = hint.targetQualityLabel.ifBlank { stringResource(R.string.w15_nb_peer_quality) }
                            AppTextButton(onClick = { onSwitchQuality(hint, qn) }) {
                                AppText(stringResource(R.string.w15_nb_switch_to_fmt, label))
                            }
                        }
                        hint.targetAudioQualityId?.let { audioId ->
                            val label = hint.targetAudioQualityLabel.ifBlank { stringResource(R.string.w15_nb_peer_audio_q) }
                            AppTextButton(onClick = { onSwitchAudioQuality(hint, audioId) }) {
                                AppText(stringResource(R.string.w15_nb_switch_to_fmt, label))
                            }
                        }
                        hint.targetAudioLang?.let { langCode ->
                            val label = hint.targetAudioLangLabel.ifBlank { stringResource(R.string.w15_nb_peer_audio_lang) }
                            AppTextButton(onClick = { onSwitchAudioLang(hint, langCode) }) {
                                AppText(stringResource(R.string.w15_nb_switch_to_fmt, label))
                            }
                        }
                        hint.targetDanmakuEnabled?.let { targetEnabled ->
                            AppTextButton(onClick = { onSyncDanmaku(hint, targetEnabled) }) {
                                AppText(stringResource(if (targetEnabled) R.string.w15_nb_sync_dm_on else R.string.w15_nb_sync_dm_off))
                            }
                        }
                    }
                }
            }
        }
    }
}

internal fun nearbyDeviceIcon(formFactor: NearbyDeviceFormFactor): ImageVector = when (formFactor) {
    NearbyDeviceFormFactor.TV -> Icons.Outlined.Tv
    NearbyDeviceFormFactor.TABLET, NearbyDeviceFormFactor.PHONE -> Icons.Outlined.Devices
}

internal fun nearbyMediaIcon(media: NearbyVideo): ImageVector = when {
    media.isBangumi -> Icons.Outlined.Movie
    media.isLive -> Icons.Outlined.LiveTv
    media.audioOnly -> Icons.Outlined.Headphones
    else -> Icons.Outlined.SmartDisplay
}
