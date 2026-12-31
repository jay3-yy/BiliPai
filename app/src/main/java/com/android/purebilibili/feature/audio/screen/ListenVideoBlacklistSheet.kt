package com.android.purebilibili.feature.audio.screen

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.purebilibili.R
import com.android.purebilibili.core.store.ListenVideoBlacklistEntry
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppModalBottomSheet
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppLazyColumn
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import com.android.purebilibili.core.util.FormatUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ListenVideoBlacklistSheet(
    entries: List<ListenVideoBlacklistEntry>,
    onRemove: (ListenVideoBlacklistEntry) -> Unit,
    onClearAll: () -> Unit,
    onDismiss: () -> Unit,
) {
    val showClearConfirm = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    AppModalBottomSheet(
        onDismissRequest = onDismiss,
        useWindowPredictiveBack = true,
        containerColor = AppSurfaceTokens.surface().copy(alpha = 0.96f),
    ) {
        Column(modifier = Modifier.fillMaxWidth().navigationBarsPadding()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    AppText(
                        text = stringResource(R.string.listen_blacklist_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    AppText(
                        text = stringResource(R.string.listen_blacklist_count_fmt, entries.size),
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.secondaryText(),
                    )
                }
                if (entries.isNotEmpty()) {
                    AppTextButton(onClick = { showClearConfirm.value = true }) {
                        AppText(
                            text = stringResource(R.string.listen_blacklist_clear),
                            color = AppContentColors.error(),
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

            if (entries.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 32.dp, vertical = 48.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    AppIcon(
                        imageVector = Icons.Outlined.Block,
                        contentDescription = null,
                        modifier = Modifier.size(44.dp),
                        tint = AppContentColors.secondaryText(),
                    )
                    AppText(
                        text = stringResource(R.string.listen_blacklist_empty_title),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    AppText(
                        text = stringResource(R.string.listen_blacklist_empty_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.secondaryText(),
                    )
                }
            } else {
                AppLazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp),
                    contentPadding = PaddingValues(bottom = 20.dp),
                ) {
                    items(entries, key = ListenVideoBlacklistEntry::bvid, contentType = { "blacklist_row" }) { entry ->
                        val sizedCover = remember(entry.coverUrl) {
                            FormatUtils.buildSizedImageUrl(entry.coverUrl, width = 160, height = 160)
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (sizedCover.isNotBlank()) {
                                PageAwareAsyncImage(
                                    model = sizedCover,
                                    contentDescription = null,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(AppShapes.container(ContainerLevel.Field)),
                                    contentScale = ContentScale.Crop,
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                AppText(
                                    text = entry.title.ifBlank { entry.bvid },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                AppText(
                                    text = entry.owner.ifBlank { entry.bvid },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AppContentColors.secondaryText(),
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            AppTextButton(onClick = { onRemove(entry) }) {
                                AppText(stringResource(R.string.listen_blacklist_restore))
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
            }
        }
    }
    if (showClearConfirm.value) {
        com.android.purebilibili.core.ui.AppAlertDialog(
            onDismissRequest = { showClearConfirm.value = false },
            title = { AppText(stringResource(R.string.listen_blacklist_clear)) },
            text = {
                AppText(
                    text = stringResource(R.string.listen_blacklist_count_fmt, entries.size),
                    color = AppContentColors.secondaryText(),
                )
            },
            confirmButton = {
                com.android.purebilibili.core.ui.AppDialogAction(
                    tone = com.android.purebilibili.core.ui.AppDialogActionTone.DESTRUCTIVE,
                    onClick = {
                        showClearConfirm.value = false
                        onClearAll()
                    },
                ) {
                    AppText(stringResource(R.string.listen_blacklist_clear))
                }
            },
            dismissButton = {
                com.android.purebilibili.core.ui.AppDialogAction(
                    onClick = { showClearConfirm.value = false },
                ) {
                    AppText(stringResource(R.string.common_cancel))
                }
            },
        )
    }
}
