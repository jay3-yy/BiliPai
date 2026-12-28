package com.android.purebilibili.feature.live.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.purebilibili.R
import com.android.purebilibili.core.ui.AdaptivePullToRefreshBox
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppModalBottomSheet
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.AppSpacingTokens
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.components.AppLazyColumn as LazyColumn
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import com.android.purebilibili.core.util.FormatUtils
import com.android.purebilibili.data.model.response.LiveRoom
import com.android.purebilibili.data.repository.LiveRepository
import com.android.purebilibili.feature.live.RoomInfo
import com.android.purebilibili.feature.live.filterRelatedLiveRooms
import com.android.purebilibili.feature.live.formatLiveViewerCount
import kotlinx.coroutines.CancellationException

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LiveMoreRoomsSheet(
    roomInfo: RoomInfo,
    currentRoomId: Long,
    onSelectRoom: (LiveRoom) -> Unit,
    onDismiss: () -> Unit,
) {
    val configuration = LocalConfiguration.current
    val panelHeight = (configuration.screenHeightDp * if (
        configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    ) 0.92f else 0.7f).dp
    var attempt by remember(currentRoomId, roomInfo.parentAreaId, roomInfo.areaId) { mutableIntStateOf(0) }
    var loading by remember(currentRoomId, roomInfo.parentAreaId, roomInfo.areaId) { mutableStateOf(true) }
    var rooms by remember(currentRoomId, roomInfo.parentAreaId, roomInfo.areaId) { mutableStateOf<List<LiveRoom>>(emptyList()) }
    var failed by remember(currentRoomId, roomInfo.parentAreaId, roomInfo.areaId) { mutableStateOf(false) }

    LaunchedEffect(currentRoomId, roomInfo.parentAreaId, roomInfo.areaId, attempt) {
        loading = true
        failed = false
        try {
            val loaded = if (roomInfo.parentAreaId > 0) {
                LiveRepository.getLiveSecondHome(
                    parentAreaId = roomInfo.parentAreaId,
                    areaId = roomInfo.areaId,
                    page = 1,
                ).map { it.rooms }.getOrElse { emptyList() }
            } else {
                emptyList()
            }
            val filteredArea = filterRelatedLiveRooms(loaded, currentRoomId)
            if (filteredArea.isNotEmpty()) {
                rooms = filteredArea
            } else {
                val fallback = LiveRepository.getRecommendedLiveRooms()
                fallback.onSuccess { list ->
                    rooms = filterRelatedLiveRooms(list, currentRoomId)
                }.onFailure {
                    failed = rooms.isEmpty()
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            failed = rooms.isEmpty()
        } finally {
            loading = false
        }
    }

    val title = remember(roomInfo.areaName) {
        roomInfo.areaName.takeIf { it.isNotBlank() }
    }
    val listState = rememberLazyListState()
    AppModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(panelHeight),
        ) {
            AppText(
                text = if (title != null) {
                    stringResource(R.string.w12_live_area_more_rooms_fmt, title)
                } else {
                    stringResource(R.string.w12_live_more_rooms)
                },
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            )
            AdaptivePullToRefreshBox(
                isRefreshing = loading,
                onRefresh = { attempt++ },
                modifier = Modifier.weight(1f).fillMaxWidth(),
            ) {
                when {
                    rooms.isEmpty() && loading -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            AppText(
                                text = stringResource(R.string.w12_loading),
                                color = AppContentColors.secondaryText(),
                            )
                        }
                    }
                    rooms.isEmpty() && failed -> {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            AppText(
                                text = stringResource(R.string.w12_live_more_rooms_load_failed),
                                color = AppContentColors.secondaryText(),
                            )
                            Spacer(Modifier.height(8.dp))
                            AppTextButton(onClick = { attempt++ }) {
                                AppText(stringResource(R.string.w12_reload))
                            }
                        }
                    }
                    rooms.isEmpty() -> {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            AppText(
                                text = stringResource(R.string.w12_live_no_more_rooms),
                                color = AppContentColors.secondaryText(),
                            )
                            Spacer(Modifier.height(8.dp))
                            AppTextButton(onClick = { attempt++ }) {
                                AppText(stringResource(R.string.w12_refresh))
                            }
                        }
                    }
                    else -> {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(rooms, key = { it.roomid }, contentType = { "live_more_room" }) { room ->
                                LiveMoreRoomRow(
                                    room = room,
                                    onClick = {
                                        onDismiss()
                                        onSelectRoom(room)
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveMoreRoomRow(
    room: LiveRoom,
    onClick: () -> Unit,
) {
    val coverUrl = remember(room) { FormatUtils.fixImageUrl(room.displayCover()) }
    val viewerText = remember(room) {
        room.watchedShow?.textSmall?.takeIf { it.isNotBlank() }
            ?: room.watchedShow?.textLarge?.takeIf { it.isNotBlank() }
            ?: formatLiveViewerCount(room.viewerCount()).takeUnless { it == "-" }.orEmpty()
    }
    val areaLabel = room.areaName.ifBlank { room.parentName }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(AppShapes.container(ContainerLevel.Card))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .width(136.dp)
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(10.dp))
                .background(Color.Black.copy(alpha = 0.2f)),
        ) {
            PageAwareAsyncImage(
                model = coverUrl,
                contentDescription = room.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            if (viewerText.isNotBlank()) {
                AppText(
                    text = viewerText,
                    color = Color.White,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                        .background(Color.Black.copy(alpha = 0.58f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 5.dp, vertical = 2.dp),
                )
            }
        }
        Spacer(Modifier.width(AppSpacingTokens.Medium))
        Column(
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 76.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            AppText(
                text = room.title.ifBlank { room.uname },
                color = AppContentColors.primaryText(),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (room.uname.isNotBlank()) {
                    AppText(
                        text = room.uname,
                        color = AppContentColors.secondaryText(),
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (areaLabel.isNotBlank()) {
                    AppText(
                        text = areaLabel,
                        color = AppContentColors.secondaryText().copy(alpha = 0.8f),
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
