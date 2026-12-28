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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LibraryMusic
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.R
import com.android.purebilibili.core.store.LocalAudioTrack
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppModalBottomSheet
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.components.AppButton
import com.android.purebilibili.core.ui.components.AppCheckbox
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppLazyColumn
import com.android.purebilibili.core.ui.components.AppOutlinedButton
import com.android.purebilibili.core.ui.components.AppOutlinedTextField
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import com.android.purebilibili.feature.audio.screen.MusicPlayerIcons

internal enum class LocalAudioPickerMode {
    QUEUE,
    PLAYLIST,
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LocalAudioPickerSheet(
    mode: LocalAudioPickerMode,
    onDismiss: () -> Unit,
    onConfirm: (List<LocalAudioTrack>) -> Unit,
    onConfirmPlayNext: ((List<LocalAudioTrack>) -> Unit)? = null,
) {
    val context = LocalContext.current
    val allTracks by remember(context) {
        LocalAudioRepository.observeTracks(context)
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    var query by remember { mutableStateOf("") }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    val filteredTracks = remember(allTracks, query) {
        filterLocalAudioTracks(allTracks, query)
    }
    val selectedTracks = remember(allTracks, selectedIds) {
        if (selectedIds.isEmpty()) emptyList()
        else allTracks.filter { it.id in selectedIds }
    }
    val unknownArtist = stringResource(R.string.local_audio_unknown_artist)
    val sheetMaxHeight = LocalConfiguration.current.screenHeightDp.dp * 0.85f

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
                AppText(
                    text = stringResource(R.string.local_audio_picker_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                if (filteredTracks.isNotEmpty()) {
                    val allVisibleSelected = filteredTracks.all { it.id in selectedIds }
                    AppTextButton(
                        onClick = {
                            selectedIds = if (allVisibleSelected) {
                                selectedIds - filteredTracks.mapTo(hashSetOf()) { it.id }
                            } else {
                                selectedIds + filteredTracks.map { it.id }
                            }
                        },
                    ) {
                        AppText(
                            stringResource(
                                if (allVisibleSelected) R.string.local_audio_picker_clear_selection
                                else R.string.local_audio_picker_select_all
                            )
                        )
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

            if (allTracks.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 28.dp, vertical = 36.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    AppIcon(
                        imageVector = Icons.Filled.LibraryMusic,
                        contentDescription = null,
                        tint = AppContentColors.accent(),
                        modifier = Modifier.size(40.dp),
                    )
                    AppText(
                        text = stringResource(R.string.local_audio_picker_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = AppContentColors.secondaryText(),
                    )
                }
                return@Column
            }

            AppOutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp),
                placeholderText = stringResource(R.string.local_audio_picker_search_hint),
                singleLine = true,
                leadingIcon = {
                    AppIcon(MusicPlayerIcons.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                },
                trailingIcon = if (query.isNotEmpty()) {
                    {
                        AppIconButton(onClick = { query = "" }) {
                            AppIcon(
                                MusicPlayerIcons.Close,
                                contentDescription = stringResource(R.string.w13_clear_filter),
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                } else null,
            )

            AppLazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
                contentPadding = PaddingValues(vertical = 6.dp),
            ) {
                items(
                    items = filteredTracks,
                    key = LocalAudioTrack::id,
                    contentType = { "local_picker_row" },
                ) { track ->
                    val checked = track.id in selectedIds
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                selectedIds = if (checked) selectedIds - track.id else selectedIds + track.id
                            }
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AppCheckbox(
                            checked = checked,
                            onCheckedChange = { isChecked ->
                                selectedIds = if (isChecked) selectedIds + track.id else selectedIds - track.id
                            },
                        )
                        Spacer(Modifier.width(6.dp))
                        LocalAudioCoverThumbnail(
                            coverModel = track.displayCoverModel,
                            sizeDp = 44,
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            AppText(
                                text = track.title,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontWeight = FontWeight.Medium,
                            )
                            AppText(
                                text = formatLocalAudioSubtitle(
                                    artist = track.artist,
                                    album = track.album,
                                    formatLabel = track.formatLabel,
                                    durationMs = track.durationMs,
                                    unknownArtistLabel = unknownArtist,
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodySmall,
                                color = AppContentColors.secondaryText(),
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (mode == LocalAudioPickerMode.QUEUE && onConfirmPlayNext != null) {
                    AppOutlinedButton(
                        onClick = {
                            if (selectedTracks.isNotEmpty()) {
                                onConfirmPlayNext(selectedTracks)
                                onDismiss()
                            }
                        },
                        enabled = selectedTracks.isNotEmpty(),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                    ) {
                        AppText(
                            stringResource(R.string.local_audio_picker_confirm_next_fmt, selectedTracks.size),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                AppButton(
                    onClick = {
                        if (selectedTracks.isNotEmpty()) {
                            onConfirm(selectedTracks)
                            onDismiss()
                        }
                    },
                    enabled = selectedTracks.isNotEmpty(),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                ) {
                    val labelRes = if (mode == LocalAudioPickerMode.QUEUE) {
                        R.string.local_audio_picker_confirm_queue_fmt
                    } else {
                        R.string.local_audio_picker_confirm_playlist_fmt
                    }
                    AppText(
                        stringResource(labelRes, selectedTracks.size),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
internal fun LocalAudioCoverThumbnail(
    coverModel: String,
    sizeDp: Int,
    modifier: Modifier = Modifier,
) {
    var failed by remember(coverModel) { mutableStateOf(false) }
    Box(
        modifier = modifier
            .size(sizeDp.dp)
            .clip(AppShapes.container(ContainerLevel.Field))
            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)),
        contentAlignment = Alignment.Center,
    ) {
        if (coverModel.isNotBlank() && !failed) {
            PageAwareAsyncImage(
                model = coverModel,
                contentDescription = null,
                onError = { failed = true },
                modifier = Modifier.size(sizeDp.dp),
                contentScale = ContentScale.Crop,
            )
        } else {
            AppIcon(
                imageVector = MusicPlayerIcons.LyricsNote,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size((sizeDp * 0.45f).dp),
            )
        }
    }
}
