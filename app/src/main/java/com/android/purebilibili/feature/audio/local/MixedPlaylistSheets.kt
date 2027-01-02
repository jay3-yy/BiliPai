package com.android.purebilibili.feature.audio.local

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.PlaylistAdd
import androidx.compose.material.icons.automirrored.outlined.PlaylistPlay
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.QueueMusic
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.purebilibili.R
import com.android.purebilibili.core.store.LocalPlaylist
import com.android.purebilibili.core.store.LocalPlaylistItem
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppDialogAction
import com.android.purebilibili.core.ui.AppModalBottomSheet
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppLazyColumn
import com.android.purebilibili.core.ui.components.AppOutlinedTextField
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import com.android.purebilibili.core.util.FormatUtils
import com.android.purebilibili.feature.audio.screen.MusicPlayerIcons

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TrackMixActionSheet(
    title: String,
    subtitle: String,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onRemoveFromPlaylist: (() -> Unit)? = null,
    onRemoveFromLocalLibrary: (() -> Unit)? = null,
    onDeleteLocalFile: (() -> Unit)? = null,
    onAddToListenBlacklist: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    AppModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = AppSurfaceTokens.surface().copy(alpha = 0.98f),
        useWindowPredictiveBack = true,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 16.dp),
        ) {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                AppText(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle.isNotBlank()) {
                    AppText(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.secondaryText(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            MixActionRow(
                icon = Icons.AutoMirrored.Outlined.PlaylistPlay,
                label = stringResource(R.string.local_audio_play_next),
                onClick = {
                    onPlayNext()
                    onDismiss()
                },
            )
            MixActionRow(
                icon = Icons.Outlined.QueueMusic,
                label = stringResource(R.string.local_audio_add_to_queue),
                onClick = {
                    onAddToQueue()
                    onDismiss()
                },
            )
            MixActionRow(
                icon = Icons.AutoMirrored.Outlined.PlaylistAdd,
                label = stringResource(R.string.local_audio_add_to_playlist),
                onClick = {
                    onDismiss()
                    onAddToPlaylist()
                },
            )
            if (onRemoveFromPlaylist != null) {
                MixActionRow(
                    icon = Icons.Outlined.DeleteOutline,
                    label = stringResource(R.string.local_audio_remove_from_playlist),
                    isDestructive = true,
                    onClick = {
                        onRemoveFromPlaylist()
                        onDismiss()
                    },
                )
            }
            if (onRemoveFromLocalLibrary != null) {
                MixActionRow(
                    icon = Icons.Outlined.DeleteOutline,
                    label = stringResource(R.string.w20_local_remove_from_lib),
                    onClick = {
                        onDismiss()
                        onRemoveFromLocalLibrary()
                    },
                )
            }
            if (onDeleteLocalFile != null) {
                MixActionRow(
                    icon = Icons.Outlined.DeleteOutline,
                    label = stringResource(R.string.w20_local_delete_file),
                    isDestructive = true,
                    onClick = {
                        onDismiss()
                        onDeleteLocalFile()
                    },
                )
            }
            if (onAddToListenBlacklist != null) {
                MixActionRow(
                    icon = Icons.Outlined.Block,
                    label = stringResource(R.string.listen_blacklist_add_action),
                    isDestructive = true,
                    onClick = {
                        onAddToListenBlacklist()
                        onDismiss()
                    },
                )
            }
        }
    }
}

@Composable
private fun MixActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    isDestructive: Boolean = false,
    onClick: () -> Unit,
) {
    val tint = if (isDestructive) AppContentColors.error() else AppContentColors.primaryText()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        AppIcon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
        AppText(text = label, style = MaterialTheme.typography.bodyLarge, color = tint)
    }
}

@Composable
internal fun CreateMixedPlaylistDialog(
    onDismiss: () -> Unit,
    onCreate: (String) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { AppText(stringResource(R.string.local_audio_create_playlist_title)) },
        text = {
            AppOutlinedTextField(
                value = name,
                onValueChange = { name = it.take(40) },
                modifier = Modifier.fillMaxWidth(),
                placeholderText = stringResource(R.string.local_audio_playlist_name_hint),
                singleLine = true,
            )
        },
        confirmButton = {
            AppDialogAction(
                onClick = {
                    val trimmed = name.trim()
                    if (trimmed.isNotEmpty()) {
                        onCreate(trimmed)
                        onDismiss()
                    }
                },
                enabled = name.trim().isNotEmpty(),
            ) {
                AppText(stringResource(R.string.w10v_apply))
            }
        },
        dismissButton = {
            AppDialogAction(onClick = onDismiss) {
                AppText(stringResource(R.string.w10v_cancel))
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AddToMixedPlaylistSheet(
    playlists: List<LocalPlaylist>,
    onSelectPlaylist: (LocalPlaylist) -> Unit,
    onCreateNewPlaylist: () -> Unit,
    onDismiss: () -> Unit,
) {
    AppModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = AppSurfaceTokens.surface().copy(alpha = 0.98f),
        useWindowPredictiveBack = true,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 16.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppText(
                    text = stringResource(R.string.local_audio_pick_playlist_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                AppIconButton(onClick = onDismiss) {
                    AppIcon(
                        imageVector = MusicPlayerIcons.Close,
                        contentDescription = stringResource(R.string.w13_close),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            MixActionRow(
                icon = Icons.Outlined.AddCircleOutline,
                label = stringResource(R.string.local_audio_create_playlist),
                onClick = {
                    onDismiss()
                    onCreateNewPlaylist()
                },
            )
            AppLazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp),
            ) {
                items(playlists, key = LocalPlaylist::id, contentType = { "pick_playlist_row" }) { playlist ->
                    val localCount = remember(playlist.items) { playlist.items.count { it.isLocalAudio } }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onSelectPlaylist(playlist)
                                onDismiss()
                            }
                            .padding(horizontal = 20.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(AppShapes.container(ContainerLevel.Field))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (playlist.coverUrl.isNotBlank()) {
                                PageAwareAsyncImage(
                                    model = FormatUtils.buildSizedImageUrl(playlist.coverUrl, 160, 160),
                                    contentDescription = null,
                                    modifier = Modifier.size(44.dp),
                                    contentScale = ContentScale.Crop,
                                )
                            } else {
                                AppIcon(
                                    imageVector = Icons.Filled.LibraryMusic,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            AppText(
                                text = playlist.name,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontWeight = FontWeight.SemiBold,
                            )
                            AppText(
                                text = if (localCount > 0) {
                                    stringResource(R.string.local_audio_playlist_mixed_count_fmt, playlist.items.size, localCount)
                                } else {
                                    stringResource(R.string.w13_aud_playlist_count_fmt, playlist.items.size)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = AppContentColors.secondaryText(),
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MixedPlaylistDetailSheet(
    playlist: LocalPlaylist,
    onPlayAt: (Int) -> Unit,
    onAddAllToQueue: () -> Unit,
    onAddLocalSongs: () -> Unit,
    onItemActions: (LocalPlaylistItem) -> Unit,
    onDeletePlaylist: () -> Unit,
    onDismiss: () -> Unit,
) {
    var showDeleteConfirm by remember { mutableStateOf(false) }
    val sheetMaxHeight = LocalConfiguration.current.screenHeightDp.dp * 0.85f
    val localCount = remember(playlist.items) { playlist.items.count { it.isLocalAudio } }

    AppModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = AppSurfaceTokens.surface().copy(alpha = 0.98f),
        useWindowPredictiveBack = true,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = sheetMaxHeight)
                .navigationBarsPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    AppText(
                        text = playlist.name,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    AppText(
                        text = if (localCount > 0) {
                            stringResource(R.string.local_audio_playlist_mixed_count_fmt, playlist.items.size, localCount)
                        } else {
                            stringResource(R.string.w13_aud_track_count_fmt, playlist.items.size)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.secondaryText(),
                    )
                }
                if (playlist.items.isNotEmpty()) {
                    AppTextButton(onClick = { onPlayAt(0) }) {
                        AppText(stringResource(R.string.w13_play_all))
                    }
                }
                AppIconButton(onClick = onDismiss) {
                    AppIcon(
                        imageVector = MusicPlayerIcons.Close,
                        contentDescription = stringResource(R.string.w13_close),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AppTextButton(onClick = onAddLocalSongs) {
                    AppText(stringResource(R.string.local_audio_add_local_songs))
                }
                if (playlist.items.isNotEmpty()) {
                    AppTextButton(onClick = onAddAllToQueue) {
                        AppText(stringResource(R.string.local_audio_add_all_to_queue))
                    }
                }
                Spacer(Modifier.weight(1f))
                AppIconButton(onClick = { showDeleteConfirm = true }) {
                    AppIcon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = stringResource(R.string.local_audio_delete_playlist),
                        tint = AppContentColors.error(),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            if (playlist.items.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    AppText(
                        text = stringResource(R.string.w13_aud_no_playable_in_list),
                        color = AppContentColors.secondaryText(),
                    )
                }
            } else {
                AppLazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false),
                    contentPadding = PaddingValues(bottom = 20.dp),
                ) {
                    items(
                        items = playlist.items,
                        key = LocalPlaylistItem::bvid,
                        contentType = { "mixed_playlist_item" },
                    ) { item ->
                        val index = playlist.items.indexOf(item)
                        val coverModel = remember(item.cover) {
                            if (item.isLocalAudio) item.cover else FormatUtils.buildSizedImageUrl(item.cover, 200, 200)
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { if (index >= 0) onPlayAt(index) }
                                .padding(horizontal = 20.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            LocalAudioCoverThumbnail(coverModel = coverModel, sizeDp = 48)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    if (item.isLocalAudio) {
                                        AppSurface(
                                            shape = RoundedCornerShape(4.dp),
                                            color = AppContentColors.accent().copy(alpha = 0.16f),
                                        ) {
                                            AppText(
                                                text = stringResource(R.string.local_audio_badge),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = AppContentColors.accent(),
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                            )
                                        }
                                    }
                                    AppText(
                                        text = item.title.ifBlank { item.bvid },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                AppText(
                                    text = item.owner,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AppContentColors.secondaryText(),
                                )
                            }
                            AppIconButton(
                                onClick = { onItemActions(item) },
                                modifier = Modifier.size(40.dp),
                            ) {
                                AppIcon(
                                    imageVector = MusicPlayerIcons.More,
                                    contentDescription = stringResource(R.string.local_audio_track_actions_cd),
                                    tint = AppContentColors.secondaryText(),
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDeleteConfirm) {
        AppAlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { AppText(stringResource(R.string.local_audio_delete_playlist)) },
            text = { AppText(stringResource(R.string.local_audio_delete_playlist_confirm_fmt, playlist.name)) },
            confirmButton = {
                AppDialogAction(
                    tone = com.android.purebilibili.core.ui.AppDialogActionTone.DESTRUCTIVE,
                    onClick = {
                        showDeleteConfirm = false
                        onDeletePlaylist()
                        onDismiss()
                    },
                ) {
                    AppText(stringResource(R.string.local_audio_delete_playlist))
                }
            },
            dismissButton = {
                AppDialogAction(onClick = { showDeleteConfirm = false }) {
                    AppText(stringResource(R.string.w10v_cancel))
                }
            },
        )
    }
}

@Composable
internal fun LocalAudioTrackDeleteDialogs(
    pendingRemoveTrack: com.android.purebilibili.core.store.LocalAudioTrack?,
    pendingDeleteFileTrack: com.android.purebilibili.core.store.LocalAudioTrack?,
    referencedPlaylistCount: Int = 0,
    onDismissRemove: () -> Unit,
    onConfirmRemove: (com.android.purebilibili.core.store.LocalAudioTrack) -> Unit,
    onDismissDeleteFile: () -> Unit,
    onConfirmDeleteFile: (com.android.purebilibili.core.store.LocalAudioTrack) -> Unit,
) {
    pendingRemoveTrack?.let { track ->
        AppAlertDialog(
            onDismissRequest = onDismissRemove,
            title = { AppText(stringResource(R.string.w20_local_remove_dlg_title)) },
            text = {
                AppText(stringResource(R.string.w20_local_remove_dlg_msg_fmt, track.title))
            },
            confirmButton = {
                AppDialogAction(onClick = { onConfirmRemove(track) }) {
                    AppText(stringResource(R.string.w20_local_remove_confirm))
                }
            },
            dismissButton = {
                AppDialogAction(onClick = onDismissRemove) {
                    AppText(stringResource(R.string.w10v_cancel))
                }
            },
        )
    }

    pendingDeleteFileTrack?.let { track ->
        val sourceLabel = stringResource(
            if (track.sourceType == com.android.purebilibili.core.store.LocalAudioSourceType.SAF_FOLDER) {
                R.string.w20_local_source_saf
            } else {
                R.string.w20_local_source_device
            }
        )
        val fileDetail = track.fileName.ifBlank { track.title }
        val baseMessage = stringResource(R.string.w20_local_delete_dlg_msg_fmt, sourceLabel, fileDetail, track.title)
        val playlistNote = if (referencedPlaylistCount > 0) {
            stringResource(R.string.w20_local_delete_dlg_playlist_note_fmt, referencedPlaylistCount)
        } else {
            ""
        }
        AppAlertDialog(
            onDismissRequest = onDismissDeleteFile,
            title = { AppText(stringResource(R.string.w20_local_delete_dlg_title)) },
            text = {
                AppText(baseMessage + playlistNote)
            },
            confirmButton = {
                AppDialogAction(
                    tone = com.android.purebilibili.core.ui.AppDialogActionTone.DESTRUCTIVE,
                    onClick = { onConfirmDeleteFile(track) },
                ) {
                    AppText(stringResource(R.string.w20_local_delete_confirm))
                }
            },
            dismissButton = {
                AppDialogAction(onClick = onDismissDeleteFile) {
                    AppText(stringResource(R.string.w10v_cancel))
                }
            },
        )
    }
}
