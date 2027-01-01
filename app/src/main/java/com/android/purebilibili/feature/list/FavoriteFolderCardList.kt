package com.android.purebilibili.feature.list

import com.android.purebilibili.core.ui.components.appActionWithFeedback

import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.LocalComponentMotionEnabled
import com.android.purebilibili.core.ui.LocalSystemReduceMotion
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut

import androidx.compose.foundation.background
import com.android.purebilibili.core.ui.components.appActionClickable
import com.android.purebilibili.core.ui.components.appCombinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import com.android.purebilibili.core.ui.components.AppLazyColumn as LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import com.android.purebilibili.core.ui.AppChromeSizeTokens
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.AppSpacingTokens
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.components.AppAdaptiveSplitLayout
import com.android.purebilibili.core.ui.components.AppEmptyState
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.rememberAppBookmarkIcon
import com.android.purebilibili.core.ui.rememberAppChevronForwardIcon
import com.android.purebilibili.core.ui.rememberAppFolderIcon
import com.android.purebilibili.core.ui.rememberAppHeadphonesIcon
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.util.FormatUtils
import com.android.purebilibili.core.util.WindowHeightSizeClass
import com.android.purebilibili.core.util.responsiveContentWidth
import com.android.purebilibili.data.model.response.FavFolder
import com.android.purebilibili.navigation3.rememberSystemWindowNavigationControl
import com.android.purebilibili.R
import androidx.compose.ui.res.stringResource

internal fun resolveUseFavoriteSplitMasterDetail(
    widthDp: Int,
    heightSizeClass: WindowHeightSizeClass = WindowHeightSizeClass.Medium,
    isTabletop: Boolean = false,
    hasFolders: Boolean = true,
    isSelectionMode: Boolean = false,
    hasSearchQuery: Boolean = false,
): Boolean = widthDp >= 840 &&
    heightSizeClass != WindowHeightSizeClass.Compact &&
    !isTabletop &&
    hasFolders &&
    !hasSearchQuery

internal fun resolveFavoriteSplitDetailColumns(
    detailPaneWidthDp: Int,
): Int = when {
    detailPaneWidthDp >= 1120 -> 4
    detailPaneWidthDp >= 780 -> 3
    detailPaneWidthDp >= 460 -> 2
    else -> 1
}

@Composable
internal fun FavoriteFolderMasterDetailLayout(
    useSplitLayout: Boolean,
    activeFolder: FavFolder?,
    padding: PaddingValues,
    onOpenFullFolderDetail: (FavFolder) -> Unit,
    onListenAll: (() -> Unit)? = null,
    listContent: @Composable () -> Unit,
    detailContent: @Composable (detailColumns: Int, detailPaneWidthDp: Int, detailPadding: PaddingValues) -> Unit,
    modifier: Modifier = Modifier,
) {
    AppAdaptiveSplitLayout(
        useSplitLayout = useSplitLayout,
        primaryRatio = 0.36f,
        modifier = modifier.fillMaxSize(),
        primaryContent = listContent,
        secondaryContent = {
            Column(modifier = Modifier.fillMaxSize()) {
                if (activeFolder != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                start = AppSpacingTokens.Large,
                                end = AppSpacingTokens.Medium,
                                top = padding.calculateTopPadding() + AppSpacingTokens.Small,
                                bottom = AppSpacingTokens.ExtraSmall,
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(AppSpacingTokens.Small),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            AppText(
                                text = activeFolder.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            AppText(
                                text = "${activeFolder.media_count}${stringResource(R.string.w13_items_dot_prefix)}${stringResource(if (isFavoriteFolderPrivate(activeFolder.attr)) R.string.w13_folder_private else R.string.w13_folder_public)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = AppContentColors.secondaryText(),
                                maxLines = 1,
                            )
                        }
                        if (onListenAll != null) {
                            AppIconButton(onClick = onListenAll) {
                                AppIcon(
                                    imageVector = rememberAppHeadphonesIcon(),
                                    contentDescription = stringResource(R.string.pm_lst_listen_all),
                                )
                            }
                        }
                        AppTextButton(onClick = { onOpenFullFolderDetail(activeFolder) }) {
                            AppText(text = stringResource(R.string.w13_view_all))
                        }
                    }
                }
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                ) {
                    val detailPaneWidthDp = maxWidth.value.toInt()
                    val detailColumns = resolveFavoriteSplitDetailColumns(detailPaneWidthDp)
                    val detailPadding = PaddingValues(
                        top = if (activeFolder != null) AppSpacingTokens.Small else padding.calculateTopPadding(),
                        bottom = padding.calculateBottomPadding(),
                    )
                    detailContent(detailColumns, detailPaneWidthDp, detailPadding)
                }
            }
        },
    )
}

/**
 * PiliPlus 式收藏夹卡片列表：视频 Tab 下收藏夹以横卡形式罗列，
 * 每张卡展示封面（16:10）、标题、简介、内容数与公开/私密信息，
 * 点击进入收藏夹详情；列表末尾保留订阅收藏夹入口。
 *
 * 收藏夹列表接口对部分收藏夹不返回封面，需要逐个额外请求补齐。这里随滚动到可见前沿
 * 分批回调 [onCoverPrefetch]，交由上层按需补全，避免一次性请求全部收藏夹。
 */
@Composable
internal fun FavoriteFolderCardList(
    folders: List<FavFolder>,
    subscribedFoldersCount: Int,
    searchQuery: String,
    padding: PaddingValues,
    transitionEnabled: Boolean,
    onFolderClick: (FavFolder) -> Unit,
    onSubscribedClick: () -> Unit,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
    onCoverPrefetch: (List<FavFolder>) -> Unit = {},
    selectionMode: Boolean = false,
    selectedMediaIds: Set<Long> = emptySet(),
    selectionEnabled: Boolean = true,
    onToggleSelection: (FavFolder) -> Unit = {},
    onStartSelection: (FavFolder) -> Unit = {},
    activeFolderMediaId: Long? = null,
    compactPane: Boolean = false,
) {
    // 只在列表真正可见时跟踪滚动前沿，避免未挂载时反复回调。
    val coverPrefetchFrontier by remember(listState) {
        derivedStateOf {
            listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
        }
    }
    val latestFolders by rememberUpdatedState(folders)
    LaunchedEffect(coverPrefetchFrontier, folders.size) {
        val current = latestFolders
        if (current.isEmpty()) return@LaunchedEffect
        val end = resolveFavoriteFolderCoverPrefetchEnd(
            folderCount = current.size,
            lastVisibleIndex = coverPrefetchFrontier,
        )
        if (end < 0) return@LaunchedEffect
        onCoverPrefetch(current.take(end + 1))
    }

    if (folders.isEmpty() && subscribedFoldersCount == 0) {
        val message = stringResource(if (searchQuery.isNotBlank()) R.string.w13_no_matching_folders else R.string.w13_no_folders_yet)
        AppEmptyState(
            title = message,
            modifier = modifier
                .fillMaxSize()
                .padding(top = padding.calculateTopPadding()),
        )
        return
    }

    LazyColumn(
        state = listState,
        modifier = modifier
            .then(
                if (compactPane) Modifier
                else Modifier.responsiveContentWidth(resolveCommonListSingleColumnMaxWidth())
            )
            .fillMaxSize(),
        contentPadding = PaddingValues(
            start = AppSpacingTokens.Medium,
            end = AppSpacingTokens.Medium,
            top = padding.calculateTopPadding() + AppSpacingTokens.Small,
            bottom = padding.calculateBottomPadding() + AppSpacingTokens.ExtraLarge,
        ),
        verticalArrangement = Arrangement.spacedBy(AppSpacingTokens.Small + AppSpacingTokens.Micro),
    ) {
        items(items = folders, key = { "favorite_folder_${it.id}_${it.fid}" }, contentType = { "favorite_folder" }) { folder ->
            val mediaId = resolveFavoriteFolderMediaId(folder)
            FavoriteFolderCard(
                folder = folder,
                transitionEnabled = transitionEnabled && !compactPane,
                onClick = {
                    if (selectionMode) {
                        if (selectionEnabled) onToggleSelection(folder)
                    } else onFolderClick(folder)
                },
                selectionMode = selectionMode,
                selected = mediaId in selectedMediaIds,
                activeInSplitPane = compactPane && activeFolderMediaId != null && mediaId == activeFolderMediaId,
                compactPane = compactPane,
                onLongClick = { if (selectionEnabled) onStartSelection(folder) },
            )
        }
        if (!selectionMode && subscribedFoldersCount > 0 && searchQuery.isBlank()) {
            item(key = "favorite_folder_subscribed_entry", contentType = "favorite_subscription_entry") {
                FavoriteSubscribedEntryRow(onClick = onSubscribedClick)
            }
        }
    }
}

/** 单张收藏夹卡片，布局对齐 PiliPlus fav/video/item.dart。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FavoriteFolderCard(
    folder: FavFolder,
    transitionEnabled: Boolean,
    onClick: () -> Unit,
    selectionMode: Boolean,
    selected: Boolean,
    activeInSplitPane: Boolean,
    compactPane: Boolean,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val coverUrl = remember(folder.cover) {
        resolveFavoriteFolderPreviewCover(folder, emptyList())
    }
    val privacyLabel = stringResource(if (isFavoriteFolderPrivate(folder.attr)) R.string.w13_folder_private else R.string.w13_folder_public)
    val metaLine = buildString {
        append(folder.media_count)
        append(stringResource(R.string.w13_items_dot_prefix))
        append(privacyLabel)
    }
    val motionEnabled = LocalComponentMotionEnabled.current && !LocalSystemReduceMotion.current
    val duration = if (motionEnabled) 160 else 0
    val selectionColor by animateColorAsState(
        targetValue = if (selected) AppContentColors.accent() else AppContentColors.secondaryText(),
        animationSpec = tween(duration),
        label = "favoriteFolderSelectionColor",
    )
    val checkProgress = animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = tween(duration),
        label = "favoriteFolderSelectionCheck",
    )

    val shape = AppShapes.container(ContainerLevel.Card)
    val activeContainerColor = if (activeInSplitPane) {
        AppContentColors.accent().copy(alpha = 0.12f)
    } else {
        androidx.compose.ui.graphics.Color.Transparent
    }
    val control = rememberSystemWindowNavigationControl(
        target = if (transitionEnabled && !selectionMode) favoriteFolderDetailKey(folder) else null,
        shape = shape,
        onClick = onClick,
    )
    androidx.compose.foundation.layout.Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = if (compactPane) 76.dp else 96.dp)
            .then(control.modifier)
            .clip(shape)
            .background(activeContainerColor)
            .semantics {
                if (selectionMode) this.selected = selected
                else if (compactPane) this.selected = activeInSplitPane
            }
            .appCombinedClickable(onClick = appActionWithFeedback(control.onClick), onLongClick = onLongClick)
            .padding(
                horizontal = if (compactPane) AppSpacingTokens.Small else AppSpacingTokens.None,
                vertical = AppSpacingTokens.ExtraSmall,
            ),
        horizontalArrangement = Arrangement.Start,
    ) {
        if (compactPane && !selectionMode) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterVertically)
                    .padding(end = AppSpacingTokens.Small)
                    .width(3.dp)
                    .height(28.dp)
                    .clip(AppShapes.container(ContainerLevel.Pill))
                    .background(
                        if (activeInSplitPane) AppContentColors.accent()
                        else androidx.compose.ui.graphics.Color.Transparent
                    ),
            )
        }
        AnimatedVisibility(
            visible = selectionMode,
            modifier = Modifier.align(Alignment.CenterVertically),
            enter = expandHorizontally(tween(duration), expandFrom = Alignment.Start) + fadeIn(tween(duration)),
            exit = shrinkHorizontally(tween(duration), shrinkTowards = Alignment.Start) + fadeOut(tween(duration)),
        ) {
            Box(
                Modifier
                    .padding(end = AppSpacingTokens.Small + AppSpacingTokens.Micro)
                    .size(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                AppIcon(
                    imageVector = Icons.Rounded.RadioButtonUnchecked,
                    contentDescription = stringResource(if (selected) R.string.w13_selected else R.string.w13_unselected),
                    tint = selectionColor,
                )
                AppIcon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = selectionColor,
                    modifier = Modifier.graphicsLayer {
                        alpha = checkProgress.value
                        scaleX = if (motionEnabled) 0.85f + 0.15f * checkProgress.value else 1f
                        scaleY = scaleX
                    },
                )
            }
        }
        val coverAspectRatio = com.android.purebilibili.core.ui.nonGridVideoCardCoverAspectRatio()
        Box(
            modifier = Modifier
                .width(if (compactPane) 96.dp else 150.dp)
                .aspectRatio(coverAspectRatio)
                .clip(AppShapes.mediaCover())
                .background(AppSurfaceTokens.cardContainer()),
            contentAlignment = Alignment.Center,
        ) {
            if (coverUrl != null) {
                PageAwareAsyncImage(
                    dimInDarkTheme = true,
                    model = FormatUtils.fixImageUrl(coverUrl),
                    contentDescription = folder.title,
                    contentScale = com.android.purebilibili.feature.home.resolveHomeFeedCoverContentScale(coverAspectRatio),
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                AppIcon(
                    imageVector = rememberAppFolderIcon(),
                    contentDescription = null,
                    tint = AppContentColors.accent(),
                )
            }
        }
        Spacer(Modifier.width(AppSpacingTokens.Medium))
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(vertical = AppSpacingTokens.ExtraSmall),
            verticalArrangement = Arrangement.spacedBy(AppSpacingTokens.ExtraSmall),
        ) {
            AppText(
                text = folder.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (folder.intro.isNotBlank()) {
                AppText(
                    text = folder.intro,
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText(),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.weight(1f))
            AppText(
                text = metaLine,
                style = MaterialTheme.typography.labelSmall,
                color = AppContentColors.secondaryText(),
                maxLines = 1,
            )
        }
    }
}

/** 订阅收藏夹入口行，保留 BiliPai 追更能力。 */
@Composable
private fun FavoriteSubscribedEntryRow(
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = AppChromeSizeTokens.MinimumTouchTarget)
            .clip(AppShapes.container(ContainerLevel.Card))
            .appActionClickable(onClick = onClick)
            .padding(horizontal = AppSpacingTokens.Medium, vertical = AppSpacingTokens.Small),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(AppSpacingTokens.Small),
    ) {
        AppIcon(
            imageVector = rememberAppBookmarkIcon(),
            contentDescription = null,
            tint = AppContentColors.accent(),
        )
        AppText(
            text = stringResource(R.string.w13_subscribe_folder),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
        )
        AppIcon(
            imageVector = rememberAppChevronForwardIcon(),
            contentDescription = null,
            tint = AppContentColors.secondaryText(),
        )
    }
}
