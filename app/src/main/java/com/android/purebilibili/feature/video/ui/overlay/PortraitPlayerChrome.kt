package com.android.purebilibili.feature.video.ui.overlay

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import com.android.purebilibili.core.ui.components.appHorizontalScroll as horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.outlined.ClosedCaptionOff
import androidx.compose.material.icons.outlined.FullscreenExit
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.constrainHeight
import com.android.purebilibili.R
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.feature.video.ui.components.NativeDanmakuToggleButton
import com.android.purebilibili.feature.video.ui.components.PiliPlusDanmakuSendIcon
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.appActionWithFeedback

private val PortraitOverlayTextShadow = Shadow(
    color = Color.Black.copy(alpha = 0.65f),
    offset = Offset(0f, 1.5f),
    blurRadius = 6f,
)

/** 竖屏全屏的信息区独立于顶部导航；展开状态只属于当前稿件与标题。 */
@Composable
internal fun PortraitPlayerMetadata(
    bvid: String,
    title: String,
    authorName: String,
    authorFace: String,
    authorMid: Long = 0L,
    isFollowing: Boolean,
    followStatusKnown: Boolean,
    onFollowClick: () -> Unit,
    episodeLabel: String?,
    onEpisodeClick: () -> Unit,
    collectionLabel: String?,
    onCollectionClick: () -> Unit,
    modifier: Modifier = Modifier,
    onAuthorClick: (() -> Unit)? = null,
    onOpenLiveRoom: ((String) -> Unit)? = null,
    onOpenDetails: (() -> Unit)? = null,
) {
    var expanded by remember(bvid, title) { mutableStateOf(false) }
    var titleOverflows by remember(bvid, title) { mutableStateOf(false) }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (authorName.isNotBlank()) {
            PortraitPlayerAuthorRow(
                authorKey = bvid,
                authorName = authorName,
                authorFace = authorFace,
                authorMid = authorMid,
                isFollowing = isFollowing,
                followStatusKnown = followStatusKnown,
                onFollowClick = onFollowClick,
                modifier = Modifier.fillMaxWidth(),
                onAuthorClick = onAuthorClick,
                onOpenLiveRoom = onOpenLiveRoom,
            )
        }
        if (title.isNotBlank()) {
            val titleStateDesc = stringResource(if (expanded) R.string.w9v_portrait_title_expanded else R.string.w9v_portrait_title_collapsed)
            val titleClickLabel = stringResource(if (expanded) R.string.w9v_portrait_collapse_title else R.string.w9v_portrait_expand_title)
            AppText(
                text = title,
                color = Color.White,
                fontSize = 14.5.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.Medium,
                style = TextStyle(shadow = PortraitOverlayTextShadow),
                maxLines = if (expanded) 6 else 2,
                overflow = TextOverflow.Ellipsis,
                tapToCopyEnabled = false,
                onTextLayout = { if (!expanded) titleOverflows = it.hasVisualOverflow },
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { stateDescription = titleStateDesc }
                    .clickable(
                        enabled = expanded || titleOverflows,
                        role = Role.Button,
                        onClickLabel = titleClickLabel,
                        onClick = { expanded = !expanded },
                    )
                    .padding(vertical = 2.dp),
            )
        }
        val glassEnabled = LocalPlayerControlGlassEnabled.current
        listOfNotNull(
            episodeLabel?.let { it to onEpisodeClick },
            collectionLabel?.let { it to onCollectionClick },
        ).forEach { (label, onClick) ->
            // 玻璃模式保留分组按压反馈；原生路径使用柔和半透明底板与左侧信息对齐。
            PlayerControlGlassGroup(enabled = glassEnabled) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 44.dp)
                        .clickable(role = Role.Button, onClickLabel = stringResource(R.string.w9v_open_episodes), onClick = appActionWithFeedback(onClick)),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (!glassEnabled) {
                                    Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color.Black.copy(alpha = 0.34f))
                                        .border(0.6.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(8.dp))
                                } else Modifier,
                            )
                            .padding(horizontal = 8.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        AppIcon(Icons.Outlined.VideoLibrary, null, tint = Color.White.copy(alpha = 0.92f), modifier = Modifier.size(16.dp))
                        AppText(
                            text = label,
                            color = Color.White.copy(alpha = 0.94f),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            tapToCopyEnabled = false,
                            modifier = Modifier.weight(1f),
                        )
                        AppIcon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, stringResource(R.string.w9v_episodes), tint = Color.White.copy(alpha = 0.8f), modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
        if (expanded || titleOverflows || onOpenDetails != null) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (expanded || titleOverflows) {
                    Box(
                        modifier = Modifier
                            .heightIn(min = 36.dp)
                            .clickable(role = Role.Button, onClick = { expanded = !expanded }),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        AppText(
                            text = stringResource(if (expanded) R.string.w9v_portrait_collapse else R.string.w9v_portrait_expand_title),
                            color = Color.White.copy(alpha = 0.88f),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            style = TextStyle(shadow = PortraitOverlayTextShadow),
                            tapToCopyEnabled = false,
                        )
                    }
                }
                if (onOpenDetails != null) {
                    Row(
                        modifier = Modifier
                            .heightIn(min = 36.dp)
                            .clickable(role = Role.Button, onClick = onOpenDetails),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        AppText(
                            text = stringResource(R.string.w9v_entry_details),
                            color = Color.White.copy(alpha = 0.9f),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            style = TextStyle(shadow = PortraitOverlayTextShadow),
                            tapToCopyEnabled = false,
                        )
                        AppIcon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.78f),
                            modifier = Modifier.size(15.dp),
                        )
                    }
                }
            }
        }
    }
}

/** 两条材质路径共用操作与触摸尺寸；只有玻璃开启时为左右两组提供独立外壳。 */
@Composable
internal fun PortraitPlaybackControls(
    isPlaying: Boolean,
    onPlayPause: () -> Unit,
    positionProvider: () -> Long,
    durationProvider: () -> Long,
    speed: Float,
    quality: String,
    onSpeedClick: () -> Unit,
    onQualityClick: () -> Unit,
    speedModifier: Modifier,
    qualityModifier: Modifier,
    danmakuEnabled: Boolean,
    onDanmakuToggle: () -> Unit,
    onSendDanmakuClick: () -> Unit,
    subtitleControlState: SubtitleControlUiState,
    onSubtitleClick: () -> Unit,
    subtitleModifier: Modifier,
    onExitFullscreen: () -> Unit,
    modifier: Modifier = Modifier,
    isMuted: Boolean = false,
    onMuteToggle: (() -> Unit)? = null,
) {
    val glass = LocalPlayerControlGlassEnabled.current
    val subtitleActive = subtitleControlState.trackAvailable && subtitleControlState.enabled
    val toolsScrollState = rememberScrollState()
    val hasOverflow by remember { derivedStateOf { toolsScrollState.maxValue > 0 } }
    val playback: @Composable () -> Unit = {
        PlayerControlGlassGroup(enabled = glass) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .width(36.dp)
                        .height(48.dp)
                        .testTag("player_play_pause")
                        .clickable(
                            role = Role.Button,
                            onClickLabel = stringResource(if (isPlaying) R.string.w9v_play_pause else R.string.w9v_play_start),
                            onClick = appActionWithFeedback(onPlayPause),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    AppIcon(
                        imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = stringResource(if (isPlaying) R.string.w9v_play_pause else R.string.w9v_play_start),
                        tint = Color.White,
                        modifier = Modifier.size(24.dp),
                    )
                }
                ProgressTimeText(
                    positionProvider = positionProvider,
                    durationProvider = durationProvider,
                    singleLine = true,
                    modifier = Modifier.padding(end = 4.dp).testTag("player_time_viewport"),
                )
            }
        }
    }
    val tools: @Composable () -> Unit = {
        PlayerControlGlassGroup(enabled = glass) {
            Row(
                modifier = Modifier
                    .then(
                        if (hasOverflow) {
                            Modifier
                                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                                .drawWithContent {
                                    drawContent()
                                    val fadeWidthPx = 16.dp.toPx().coerceAtMost(size.width * 0.25f)
                                    if (toolsScrollState.canScrollBackward && fadeWidthPx > 0f) {
                                        drawRect(
                                            brush = Brush.horizontalGradient(
                                                colors = listOf(Color.Transparent, Color.Black),
                                                startX = 0f,
                                                endX = fadeWidthPx,
                                            ),
                                            topLeft = Offset.Zero,
                                            size = Size(fadeWidthPx, size.height),
                                            blendMode = BlendMode.DstIn,
                                        )
                                    }
                                    if (toolsScrollState.canScrollForward && fadeWidthPx > 0f) {
                                        drawRect(
                                            brush = Brush.horizontalGradient(
                                                colors = listOf(Color.Black, Color.Transparent),
                                                startX = size.width - fadeWidthPx,
                                                endX = size.width,
                                            ),
                                            topLeft = Offset(size.width - fadeWidthPx, 0f),
                                            size = Size(fadeWidthPx, size.height),
                                            blendMode = BlendMode.DstIn,
                                        )
                                    }
                                }
                        } else Modifier,
                    )
                    .horizontalScroll(toolsScrollState),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (onMuteToggle != null) {
                    val muteStateDesc = stringResource(if (isMuted) R.string.w9v_mute_state_on else R.string.w9v_mute_state_off)
                    val muteActionDesc = stringResource(if (isMuted) R.string.w9v_entry_unmute else R.string.w9v_entry_mute)
                    AppIconButton(
                        onClick = onMuteToggle,
                        modifier = Modifier
                            .width(34.dp)
                            .height(48.dp)
                            .testTag("player_mute_toggle")
                            .semantics {
                                stateDescription = muteStateDesc
                            },
                    ) {
                        com.android.purebilibili.core.ui.components.AppMorphingMuteIcon(
                            isMuted = isMuted,
                            contentDescription = muteActionDesc,
                            tint = if (isMuted) com.android.purebilibili.core.ui.AppContentColors.accent()
                                else Color.White,
                            modifier = Modifier.size(21.dp),
                        )
                    }
                }
                NativeDanmakuToggleButton(
                    enabled = danmakuEnabled,
                    onToggle = onDanmakuToggle,
                    activeTint = com.android.purebilibili.core.ui.AppContentColors.accent(),
                    inactiveTint = Color.White.copy(alpha = 0.6f),
                    iconSize = 21.dp,
                    modifier = Modifier
                        .width(34.dp)
                        .height(48.dp)
                        .testTag("player_danmaku_toggle"),
                )
                AppIconButton(
                    onClick = onSendDanmakuClick,
                    modifier = Modifier
                        .width(34.dp)
                        .height(48.dp)
                        .testTag("player_send_danmaku"),
                ) {
                    PiliPlusDanmakuSendIcon(size = 21.dp, tint = Color.White)
                }
                // 字幕入口常驻；轨道未就绪或不存在时由菜单说明，避免底栏入口忽隐忽现。
                val subtitleStateDesc = stringResource(if (subtitleActive) R.string.w9v_subtitle_state_on else R.string.w9v_subtitle_state_off)
                AppIconButton(
                    onClick = onSubtitleClick,
                    modifier = Modifier.width(34.dp).height(48.dp).then(subtitleModifier).semantics {
                        stateDescription = subtitleStateDesc
                    },
                ) {
                    AppIcon(
                        imageVector = if (subtitleActive) Icons.Filled.ClosedCaption
                            else Icons.Outlined.ClosedCaptionOff,
                        contentDescription = stringResource(R.string.w9v_entry_subtitles),
                        tint = if (subtitleActive) com.android.purebilibili.core.ui.AppContentColors.accent()
                            else Color.White.copy(alpha = 0.6f),
                        modifier = Modifier.size(21.dp),
                    )
                }
                PortraitPlaybackTextAction(
                    text = "${speed}×", description = stringResource(R.string.w9v_speed_short), onClick = onSpeedClick,
                    modifier = speedModifier,
                )
                if (quality.isNotBlank()) {
                    PortraitPlaybackTextAction(
                        text = quality, description = stringResource(R.string.w9v_quality_short), onClick = onQualityClick,
                        modifier = qualityModifier,
                    )
                }
            }
        }
    }
    Layout(
        modifier = modifier,
        content = {
            Box { playback() }
            Box { tools() }
            AppIconButton(
                onClick = onExitFullscreen,
                modifier = Modifier
                    .size(width = 36.dp, height = 48.dp)
                    .testTag("player_fullscreen_toggle"),
            ) {
                AppIcon(
                    imageVector = Icons.Outlined.FullscreenExit,
                    contentDescription = stringResource(R.string.player_exit_fullscreen),
                    tint = Color.White,
                    modifier = Modifier.size(24.dp),
                )
            }
        },
    ) { measurables, constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val exitAction = measurables[2].measure(loose)
        val toolsEnd = constraints.maxWidth - exitAction.width
        val playbackGroup = measurables[0].measure(loose.copy(maxWidth = toolsEnd))
        val gap = 2.dp.roundToPx()
        // 退出按钮固定在末端，窄窗口只滚动中间的工具区。
        val toolsGroup = measurables[1].measure(loose.copy(
            maxWidth = (toolsEnd - playbackGroup.width - gap).coerceAtLeast(0),
        ))
        val height = constraints.constrainHeight(maxOf(playbackGroup.height, toolsGroup.height, exitAction.height))
        layout(constraints.maxWidth, height) {
            playbackGroup.placeRelative(0, (height - playbackGroup.height) / 2)
            toolsGroup.placeRelative(
                toolsEnd - toolsGroup.width,
                (height - toolsGroup.height) / 2,
            )
            exitAction.placeRelative(toolsEnd, (height - exitAction.height) / 2)
        }
    }
}

@Composable
private fun PortraitPlaybackTextAction(
    text: String,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .widthIn(min = 36.dp)
            .clickable(role = Role.Button, onClickLabel = description, onClick = appActionWithFeedback(onClick))
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        AppText(
            text = text,
            color = Color.White,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Medium,
            style = TextStyle(fontFeatureSettings = "tnum"),
            maxLines = 1,
            softWrap = false,
            tapToCopyEnabled = false,
        )
    }
}
