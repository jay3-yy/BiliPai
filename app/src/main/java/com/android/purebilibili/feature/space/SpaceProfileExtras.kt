package com.android.purebilibili.feature.space

import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.drawable.Icon
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import com.android.purebilibili.core.ui.components.AppLazyColumn as LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.components.AppCircularProgressIndicator
import com.android.purebilibili.core.ui.components.AppContentStatePresentation
import com.android.purebilibili.core.ui.components.AppEmptyState
import com.android.purebilibili.core.ui.components.AppListItem
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.util.BilibiliNavigationTarget
import com.android.purebilibili.core.util.BilibiliNavigationTargetParser
import com.android.purebilibili.core.util.FormatUtils
import com.android.purebilibili.R
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.core.ui.AppDialogAction

@androidx.compose.runtime.Immutable
data class SpaceProfileNotice(
    val title: String,
    val text: String,
    val id: Long = System.nanoTime(),
)

enum class SpaceAccountPage { EDIT_PROFILE, LOGIN_ACTIVITY, COINS, EXPERIENCE, PRIVACY }

internal fun pinSpaceShortcut(context: Context, mid: Long, name: String): Boolean {
    val manager = context.getSystemService(ShortcutManager::class.java)
    val intent = Intent(context, com.android.purebilibili.MainActivity::class.java)
        .setAction(Intent.ACTION_VIEW)
        .setData(Uri.parse("https://space.bilibili.com/$mid"))
    return manager.requestPinShortcut(
        ShortcutInfo.Builder(context, "space_$mid")
            .setShortLabel(name)
            .setIcon(Icon.createWithResource(context, context.applicationInfo.icon))
            .setIntent(intent)
            .build(),
        null,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SpaceProfileDialogs(
    state: SpaceUiState.Success,
    showReservations: Boolean,
    onDismissReservations: () -> Unit,
    onToggleReservation: (Long) -> Unit,
    onDismissNotice: (Long) -> Unit,
    onDismissMedals: () -> Unit,
    onDismissFollowedUsers: () -> Unit,
    onLoadMoreFollowedUsers: () -> Unit,
    onDynamicClick: (String) -> Unit,
    onUserClick: (Long) -> Unit,
    onLiveClick: (Long, String, String) -> Unit,
    onWebClick: (String, String) -> Unit,
) {
    val lfmtContext = androidx.compose.ui.platform.LocalContext.current
    val maxListHeight = (LocalConfiguration.current.screenHeightDp * 0.6f).dp
    if (state.showFollowedUsers) {
        AppAlertDialog(
            onDismissRequest = onDismissFollowedUsers,
            title = { AppText(stringResource(R.string.w14_spc_mutual_title)) },
            text = {
                val listState = rememberLazyListState()
                LazyColumn(
                    modifier = Modifier.heightIn(max = maxListHeight),
                    state = listState,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (state.hasLoadedFollowedUsers && state.followedUsers.isEmpty()) item {
                        AppEmptyState(
                            title = stringResource(R.string.w14_spc_no_mutual),
                            presentation = AppContentStatePresentation.INLINE,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    items(state.followedUsers, key = { it.mid }, contentType = { "followed_user" }) { user ->
                        AppListItem(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onDismissFollowedUsers(); onUserClick(user.mid) },
                            leadingContent = {
                                val avatarContext = androidx.compose.ui.platform.LocalContext.current
                                val avatarRequest = androidx.compose.runtime.remember(avatarContext, user.face) {
                                    coil3.request.ImageRequest.Builder(avatarContext)
                                        .data(FormatUtils.fixImageUrl(user.face))
                                        .size(120, 120)
                                        .build()
                                }
                                PageAwareAsyncImage(
                                    model = avatarRequest,
                                    contentDescription = stringResource(R.string.w14_avatar_cd),
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(40.dp).clip(CircleShape),
                                )
                            },
                            headlineContent = {
                                AppText(
                                    user.uname,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            supportingContent = user.sign.takeIf { it.isNotBlank() }?.let { sign ->
                                {
                                    AppText(
                                        sign,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = AppContentColors.secondaryText(),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            },
                        )
                    }
                    item {
                        Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                            if (state.isLoadingFollowedUsers) AppCircularProgressIndicator(modifier = Modifier.size(24.dp))
                            else if (state.hasMoreFollowedUsers) AppTextButton(onClick = onLoadMoreFollowedUsers) { AppText(stringResource(R.string.w14_load_more)) }
                        }
                    }
                }
            },
            confirmButton = { AppDialogAction(onClick = onDismissFollowedUsers) { AppText(stringResource(R.string.w14_close)) } },
        )
    }
    if (showReservations) {
        AppAlertDialog(
            onDismissRequest = onDismissReservations,
            title = { AppText(stringResource(R.string.w14_spc_reserves_title_fmt, state.reservations.size)) },
            text = {
                val listState = rememberLazyListState()
                LazyColumn(
                    modifier = Modifier.heightIn(max = maxListHeight),
                    state = listState,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    items(state.reservations, key = { it.sid }, contentType = { "reservation" }) { reservation ->
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            AppText(reservation.name, style = MaterialTheme.typography.titleSmall)
                            AppText(listOfNotNull(reservation.description?.text?.takeIf { it.isNotBlank() },
                                stringResource(R.string.w14_spc_reserve_count_fmt, com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(lfmtContext, reservation.total))).joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall, color = AppContentColors.secondaryText())
                            reservation.lottery?.let { lottery ->
                                AppTextButton(onClick = { onWebClick(lottery.jumpUrl, lottery.text) }, enabled = lottery.jumpUrl.isNotBlank()) {
                                    AppText(lottery.text)
                                }
                            }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (reservation.dynamicId.isNotBlank()) {
                                    AppTextButton(onClick = { onDismissReservations(); onDynamicClick(reservation.dynamicId) }) { AppText(stringResource(R.string.w14_spc_reserve_dyn)) }
                                }
                                AppTextButton(onClick = { onToggleReservation(reservation.sid) }, enabled = reservation.sid !in state.reservationBusyIds) {
                                    AppText(stringResource(if (reservation.sid in state.reservationBusyIds) R.string.w14_processing_ellipsis else if (reservation.isFollow == 1) R.string.w14_spc_reserved_cancel else R.string.w14_spc_reserve_btn))
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { AppDialogAction(onClick = onDismissReservations) { AppText(stringResource(R.string.w14_close)) } },
        )
    }
    state.medalWall?.let { wall ->
        AppAlertDialog(
            onDismissRequest = onDismissMedals,
            title = { AppText(stringResource(R.string.w14_spc_medal_wall_fmt, wall.count)) },
            text = {
                val listState = rememberLazyListState()
                LazyColumn(
                    modifier = Modifier.heightIn(max = maxListHeight),
                    state = listState,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (wall.name.isNotBlank()) {
                        item {
                            AppText(
                                wall.name,
                                style = MaterialTheme.typography.bodySmall,
                                color = AppContentColors.secondaryText(),
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                            )
                        }
                    }
                    if (wall.list.isEmpty()) item {
                        AppEmptyState(
                            title = stringResource(R.string.w14_spc_no_medals),
                            presentation = AppContentStatePresentation.INLINE,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    items(wall.list, key = { it.medal?.id ?: it.targetName }, contentType = { "medal" }) { item ->
                        AppListItem(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onDismissMedals()
                                    val live = BilibiliNavigationTargetParser.parse(item.link) as? BilibiliNavigationTarget.Live
                                    if (item.liveStatus == 1 && live != null) onLiveClick(live.roomId, "", item.targetName)
                                    else item.medal?.ruid?.takeIf { it > 0 }?.let(onUserClick)
                                },
                            headlineContent = {
                                AppText(
                                    item.targetName,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            supportingContent = item.medal?.let { medal ->
                                {
                                    val wearing = if (item.medalInfo?.wearingStatus == 1) stringResource(R.string.w14_spc_wearing_suffix) else ""
                                    AppText(
                                        "${medal.name} Lv.${medal.level}$wearing",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = AppContentColors.secondaryText(),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            },
                            trailingContent = if (item.liveStatus == 1) {
                                {
                                    AppText(
                                        stringResource(R.string.w14_spc_live_now),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AppContentColors.accent(),
                                    )
                                }
                            } else null,
                        )
                    }
                }
            },
            confirmButton = { AppDialogAction(onClick = onDismissMedals) { AppText(stringResource(R.string.w14_close)) } },
        )
    }
    state.profileNotice?.let { notice ->
        AppAlertDialog(onDismissRequest = { onDismissNotice(notice.id) }, title = { AppText(notice.title) },
            text = { AppText(notice.text) }, confirmButton = { AppDialogAction(onClick = { onDismissNotice(notice.id) }) { AppText(stringResource(R.string.w14_close)) } })
    }
}
