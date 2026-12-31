package com.android.purebilibili.feature.video.ui.components

import com.android.purebilibili.core.ui.liquidglass.primitives.withGlassCorners
import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import com.android.purebilibili.app.StatusBarScrollableContent
import com.android.purebilibili.core.ui.AppContentColors
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import com.android.purebilibili.core.ui.components.AppLazyColumn as LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.android.purebilibili.core.ui.LocalComponentMotionEnabled
import com.android.purebilibili.core.ui.LocalAppThemeConfig
import com.android.purebilibili.core.theme.AppUiStyle
import com.android.purebilibili.core.theme.LocalAppUiStyle
import com.android.purebilibili.core.ui.animation.EntranceGroup
import com.android.purebilibili.core.ui.animation.entrance
import com.android.purebilibili.core.ui.UserAvatarCornerMarkBadge
import com.android.purebilibili.core.ui.resolveUserAvatarCornerMark
import com.android.purebilibili.core.ui.AppModalBottomSheet
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppSearchField
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.blur.LocalFloatingChromeBackdrop
import com.android.purebilibili.core.ui.blur.rememberChromeBackdropSource
import com.android.purebilibili.core.util.FormatUtils
import com.android.purebilibili.core.ui.LocalDetailedCommentTimeEnabled
import com.android.purebilibili.data.model.response.ReplyItem
import com.android.purebilibili.feature.video.viewmodel.FullCommentSearchUiState
import com.android.purebilibili.feature.home.components.bottomBarMatchedCaptureOverflow
import com.android.purebilibili.feature.home.components.biliPaiFloatingDockShell
import com.android.purebilibili.feature.home.components.BottomBarLiquidSegmentedControl
import top.yukonga.miuix.kmp.blur.Backdrop
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R
import com.android.purebilibili.core.ui.AppStatusPillBus

/**
 * 评论区搜索排序模式
 */
enum class CommentSearchSortMode(val label: String, @androidx.annotation.StringRes val labelRes: Int) {
    HOT("最热", com.android.purebilibili.R.string.w10v_sort_hottest),
    TIME("最新", com.android.purebilibili.R.string.w10v_sort_newest),
}

@Composable
internal fun CommentSearchSortMode.localizedLabel(): String = stringResource(labelRes)

/**
 * 评论搜索项包装
 */
data class CommentSearchEntry(
    val reply: ReplyItem,
    val rootReply: ReplyItem?,
    val isSubReply: Boolean,
)

/**
 * 评论搜索范围：全部评论 / 只看UP主 / 充电评论
 */
enum class CommentSearchScope(val label: String, @androidx.annotation.StringRes val labelRes: Int) {
    ALL("全部评论", com.android.purebilibili.R.string.w10v_filter_all_comments),
    UP_ONLY("只看UP主", com.android.purebilibili.R.string.w10v_filter_up_only),
    CHARGED("充电评论", com.android.purebilibili.R.string.w10v_filter_charged),
}

@Composable
internal fun CommentSearchScope.localizedLabel(): String = stringResource(labelRes)

/**
 * 本视频评论区搜索抽屉
 * 支持在当前已加载的评论（包括主评论与楼中楼子评论）中快速模糊搜索关键字，
 * 打开抽屉会后台分页补拉根评论和楼中楼，并区分完整与部分结果；
 * 高亮显示匹配内容、UP主专属标记、发布时间、楼层与点赞数，点击可定位或跳转回复。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommentSearchSheet(
    replies: List<ReplyItem>,
    fullReplies: List<ReplyItem> = emptyList(),
    fullSearchState: FullCommentSearchUiState = FullCommentSearchUiState(),
    onLoadAllComments: () -> Unit = {},
    onSearchConsumerChanged: (Any, Boolean) -> Unit = { _, _ -> },
    upMid: Long = 0L,
    onCommentClick: (ReplyItem) -> Unit,
    onSubReplyClick: (ReplyItem, Long) -> Unit = { _, _ -> },
    onDismiss: () -> Unit,
    miuixBackdrop: Backdrop? = null,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    var searchQuery by remember { mutableStateOf("") }
    var searchScope by remember { mutableStateOf(CommentSearchScope.ALL) }
    var sortMode by remember { mutableStateOf(CommentSearchSortMode.HOT) }

    // 加载中和失败时也使用已补拉的部分结果；不丢弃已取得的楼中楼。
    val searchPool = if (fullSearchState.isReady || fullReplies.isNotEmpty()) fullReplies else replies

    // 扁平化收集所有评论（主评论 + 二级子评论）
    val allEntries = remember(searchPool) {
        val list = mutableListOf<CommentSearchEntry>()
        for (root in searchPool) {
            if (root.aiBotFolded || root.repeatedReplyFolded) continue
            list.add(CommentSearchEntry(reply = root, rootReply = null, isSubReply = false))
            root.replies?.forEach { sub ->
                if (sub.aiBotFolded || sub.repeatedReplyFolded) return@forEach
                list.add(CommentSearchEntry(reply = sub, rootReply = root, isSubReply = true))
            }
        }
        list
    }

    val filteredResults by remember(allEntries, searchQuery, searchScope, sortMode, upMid) {
        derivedStateOf {
            val query = searchQuery.trim()
            if (query.isEmpty()) {
                emptyList()
            } else {
                val matched = allEntries.filter { entry ->
                    val messageMatches = entry.reply.content.message.contains(query, ignoreCase = true)
                    val authorMatches = entry.reply.member.uname.contains(query, ignoreCase = true)
                    val passesUpFilter = searchScope != CommentSearchScope.UP_ONLY ||
                        entry.reply.member.mid == upMid.toString()
                    val passesChargedFilter = searchScope != CommentSearchScope.CHARGED ||
                        resolveChargedReplyLabel(entry.reply) != null
                    (messageMatches || authorMatches) && passesUpFilter && passesChargedFilter
                }
                when (sortMode) {
                    CommentSearchSortMode.HOT -> matched.sortedByDescending { it.reply.like }
                    CommentSearchSortMode.TIME -> matched.sortedByDescending { it.reply.ctime }
                }
            }
        }
    }

    val listState = rememberLazyListState()
    val avatarPushEnabled = rememberCommentAvatarPushEnabled()
    val glassActive = LocalAppThemeConfig.current.liquidGlassEnabled
    // 玻璃筛选栏在弹层窗口内独立采样，结果行使用实色卡片；不为它们保留导航树录制。
    // 原生路径保留页面背景来源；玻璃筛选控件在弹层窗口内单独采样。
    val sheetBackdrop = miuixBackdrop ?: LocalFloatingChromeBackdrop.current
    CompositionLocalProvider(LocalFloatingChromeBackdrop provides sheetBackdrop) {
        AppModalBottomSheet(
            onDismissRequest = onDismiss,
            useWindowPredictiveBack = true,
            containerColor = MaterialTheme.colorScheme.surface,
            modifier = modifier,
        ) {
            StatusBarScrollableContent(listState, overlay = true)
            // 在弹层窗口内部判断焦点，宿主失焦不应暂停当前可见的搜索窗口。
            val searchWorkActive = com.android.purebilibili.core.ui.rememberVisualWorkActive()
            val searchWorkOwner = remember { Any() }
            DisposableEffect(onSearchConsumerChanged, searchWorkOwner, searchWorkActive) {
                onSearchConsumerChanged(searchWorkOwner, searchWorkActive)
                onDispose { onSearchConsumerChanged(searchWorkOwner, false) }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp)
            ) {
                // 顶栏：标题 + 关闭按钮
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AppText(
                            text = stringResource(R.string.w10v_search_comments),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = AppContentColors.primaryText(),
                        )
                        if (searchQuery.isNotBlank()) {
                            Spacer(modifier = Modifier.width(8.dp))
                            AppText(
                                text = stringResource(if (fullSearchState.isComplete) R.string.w10v_search_found_fmt else R.string.w10v_search_partial_fmt, filteredResults.size),
                                style = MaterialTheme.typography.bodySmall,
                                color = AppContentColors.secondaryText(),
                                modifier = Modifier.weight(1f, fill = false),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        } else if (fullSearchState.isLoading) {
                            Spacer(modifier = Modifier.width(8.dp))
                            AppText(
                                text = stringResource(R.string.w10v_search_loading_fmt, fullSearchState.loadedCount),
                                style = MaterialTheme.typography.bodySmall,
                                color = AppContentColors.secondaryText(),
                                modifier = Modifier.weight(1f, fill = false),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        } else if (fullSearchState.isReady) {
                            Spacer(modifier = Modifier.width(8.dp))
                            AppText(
                                text = stringResource(if (fullSearchState.isComplete) R.string.w10v_search_loaded_fmt else R.string.w10v_search_partial_fmt, fullSearchState.loadedCount),
                                style = MaterialTheme.typography.bodySmall,
                                color = AppContentColors.secondaryText(),
                                modifier = Modifier.weight(1f, fill = false),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (fullSearchState.error != null) {
                            Spacer(modifier = Modifier.width(8.dp))
                            AppText(
                                text = stringResource(R.string.w10v_load_failed_tap_retry),
                                style = MaterialTheme.typography.bodySmall,
                                color = AppContentColors.error(),
                                modifier = Modifier
                                    .weight(1f, fill = false)
                                    .clickable { onLoadAllComments() },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    AppIconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(36.dp),
                    ) {
                        AppIcon(
                            imageVector = Icons.Default.Close,
                            contentDescription = stringResource(R.string.w10v_close),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                // 搜索输入框
                AppSearchField(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    placeholder = stringResource(R.string.w10v_search_comments_hint),
                    onClear = { searchQuery = "" },
                    leadingIconHorizontalOffset = 8.dp,
                )

                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                ) {
                    val filterBackdropSource = if (glassActive) {
                        rememberChromeBackdropSource(drawContentToScreen = false)
                    } else null
                    val filterBackdrop = filterBackdropSource?.backdrop
                    if (filterBackdropSource != null) {
                        // 独立采样层不录入前景 dock 和指示器自身；lens 折射会读取层边界外
                        // 像素，必须按 Dock 同款公式预留越界采样区，采样层保持不可见。
                        val liquidGlassTuning =
                            com.android.purebilibili.feature.home.components.LocalLiquidGlassRenderConfig.current.tuning
                        val captureSafeInset =
                            com.android.purebilibili.feature.home.components.resolveBottomBarCaptureSafeInsetDp(
                                indicatorWidthDp = 0f,
                                refractionHeightDp = liquidGlassTuning.refractionHeight,
                                refractionAmountDp = liquidGlassTuning.refractionAmount,
                                panelOffsetDp = 0f,
                            ).dp
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .bottomBarMatchedCaptureOverflow(captureSafeInset)
                                .then(filterBackdropSource.modifier)
                                .background(
                                    if (LocalAppUiStyle.current == AppUiStyle.MIUIX) {
                                        MaterialTheme.colorScheme.surfaceContainer
                                    } else MaterialTheme.colorScheme.surfaceContainerLow
                                ),
                        )
                    }
                    val stackControls = maxWidth < 420.dp
                    if (stackControls) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            CommentSearchSegmentedDock(
                                items = CommentSearchScope.entries.map { it.localizedLabel() },
                                selectedIndex = searchScope.ordinal,
                                onSelected = { index ->
                                    CommentSearchScope.entries.getOrNull(index)?.let { searchScope = it }
                                },
                                miuixBackdrop = filterBackdrop ?: sheetBackdrop,
                                liquidGlassEnabled = glassActive,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            CommentSearchSegmentedDock(
                                items = CommentSearchSortMode.entries.map { it.localizedLabel() },
                                selectedIndex = sortMode.ordinal,
                                onSelected = { index ->
                                    CommentSearchSortMode.entries.getOrNull(index)?.let { sortMode = it }
                                },
                                miuixBackdrop = filterBackdrop ?: sheetBackdrop,
                                liquidGlassEnabled = glassActive,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    } else {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CommentSearchSegmentedDock(
                                items = CommentSearchScope.entries.map { it.localizedLabel() },
                                selectedIndex = searchScope.ordinal,
                                onSelected = { index ->
                                    CommentSearchScope.entries.getOrNull(index)?.let { searchScope = it }
                                },
                                miuixBackdrop = filterBackdrop ?: sheetBackdrop,
                                liquidGlassEnabled = glassActive,
                                modifier = Modifier.weight(1.3f),
                            )
                            CommentSearchSegmentedDock(
                                items = CommentSearchSortMode.entries.map { it.localizedLabel() },
                                selectedIndex = sortMode.ordinal,
                                onSelected = { index ->
                                    CommentSearchSortMode.entries.getOrNull(index)?.let { sortMode = it }
                                },
                                miuixBackdrop = filterBackdrop ?: sheetBackdrop,
                                liquidGlassEnabled = glassActive,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // 列表或提示
                if (searchQuery.isBlank()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            AppIcon(
                                imageVector = Icons.Outlined.Search,
                                contentDescription = null,
                                modifier = Modifier.size(42.dp),
                                tint = AppContentColors.secondaryText().copy(alpha = 0.35f),
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            AppText(
                                text = stringResource(R.string.w10v_search_loaded_prompt),
                                style = MaterialTheme.typography.bodySmall,
                                color = AppContentColors.secondaryText(),
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            AppText(
                                text = stringResource(R.string.w10v_search_loaded_sub),
                                style = MaterialTheme.typography.labelSmall,
                                color = AppContentColors.secondaryText().copy(alpha = 0.78f),
                            )
                        }
                    }
                } else if (filteredResults.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(200.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            AppText(
                                text = stringResource(R.string.w10v_search_empty_fmt, searchQuery),
                                style = MaterialTheme.typography.bodyMedium,
                                color = AppContentColors.secondaryText(),
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            AppText(
                                text = stringResource(R.string.w10v_search_scroll_more_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = AppContentColors.secondaryText().copy(alpha = 0.78f),
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(420.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(
                            items = filteredResults,
                            key = { "${it.reply.rpid}_${it.isSubReply}" },
                            contentType = { it.isSubReply },
                        ) { entry ->
                            // Keep full item geometry during entry so LazyColumn does not
                            // compose an entire result set as zero-height animation items.
                            EntranceGroup {
                                CommentSearchResultRow(
                                    modifier = if (LocalComponentMotionEnabled.current) Modifier.entrance() else Modifier,
                                    avatarListState = listState.takeIf { avatarPushEnabled },
                                    entry = entry,
                                    searchQuery = searchQuery,
                                    isUp = entry.reply.member.mid == upMid.toString(),
                                    miuixBackdrop = sheetBackdrop,
                                    onClick = {
                                        onDismiss()
                                        if (entry.isSubReply && entry.rootReply != null) {
                                            onSubReplyClick(entry.rootReply, entry.reply.rpid)
                                        } else {
                                            onCommentClick(entry.reply)
                                        }
                                    },
                                    onCopy = {
                                        clipboardManager.setText(AnnotatedString(entry.reply.content.message))
                                        AppStatusPillBus.showOrToast(context, context.getString(R.string.w10v_comment_copied))
                                    }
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
private fun CommentSearchSegmentedDock(
    items: List<String>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    miuixBackdrop: Backdrop? = null,
    liquidGlassEnabled: Boolean = false,
    modifier: Modifier = Modifier,
) {
    BottomBarLiquidSegmentedControl(
        // Glass indicator fills the measured slot; native geometry keeps its defaults.
        liquidGlassAdaptIndicatorToLabel = !liquidGlassEnabled,
        items = items,
        selectedIndex = selectedIndex,
        onSelected = onSelected,
        modifier = modifier,
        height = 48.dp,
        indicatorHeight = 42.dp,
        labelFontSize = MaterialTheme.typography.bodySmall.fontSize,
        forceEqualWidth = true,
        allowNativeLabelOverflow = true,
        liquidGlassEffectsEnabled = liquidGlassEnabled,
        miuixBackdrop = miuixBackdrop,
    )
}

@Composable
private fun CommentSearchResultRow(
    entry: CommentSearchEntry,
    searchQuery: String,
    isUp: Boolean,
    modifier: Modifier = Modifier,
    miuixBackdrop: Backdrop? = null,
    liquidGlassEnabled: Boolean = false,
    avatarListState: LazyListState? = null,
    onClick: () -> Unit,
    onCopy: () -> Unit,
) {
    val lfmtContext = androidx.compose.ui.platform.LocalContext.current
    val detailedCommentTimeEnabled = LocalDetailedCommentTimeEnabled.current
    val item = entry.reply
    val primaryColor = AppContentColors.accent()

    val cardShape = AppShapes.container(ContainerLevel.Card).withGlassCorners(liquidGlassEnabled)
    AppSurface(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (liquidGlassEnabled) {
                    Modifier.biliPaiFloatingDockShell(
                        backdrop = miuixBackdrop,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                        pressProgress = 0f,
                        shape = cardShape,
                        enabled = miuixBackdrop != null,
                        blurEnabled = miuixBackdrop == null,
                    )
                } else {
                    Modifier
                }
            )
            .clickable(onClick = onClick),
        shape = cardShape,
        color = if (liquidGlassEnabled) Color.Transparent else MaterialTheme.colorScheme.surfaceContainerLowest,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
        ) {
            // This opt-in is independent of material style; disabled keeps the
            // original search-card spacing and avatar size in both native themes.
            val pushAvatar = avatarListState != null
            Column(modifier = Modifier.fillMaxWidth()) {
                // 头部：头像 + 用户名 + UP主标签 + 楼中楼标记 + 时间
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f, fill = false)
                    ) {
                        if (pushAvatar) {
                            Spacer(modifier = Modifier.size(NAGRAM_CHAT_AVATAR_SIZE_DP.dp))
                        } else {
                            CommentSearchAvatar(item, Modifier.size(24.dp))
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        AppText(
                            text = highlightQuery(item.member.uname, searchQuery, primaryColor),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = com.android.purebilibili.core.ui.components.resolveUpNameColor(
                                vipStatus = item.member.vip?.vipStatus ?: 0,
                                vipType = item.member.vip?.vipType ?: 0,
                                onSurface = AppContentColors.primaryText(),
                                secondary = com.android.purebilibili.core.ui.components.userVipPink(),
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (isUp) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(AppContentColors.accent().copy(alpha = 0.15f))
                                    .padding(horizontal = 4.dp, vertical = 1.dp)
                            ) {
                                AppText(
                                    text = stringResource(R.string.w10v_up_short),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = AppContentColors.accent(),
                                )
                            }
                        }
                        if (entry.isSubReply) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f))
                                    .padding(horizontal = 4.dp, vertical = 1.dp)
                            ) {
                                AppText(
                                    text = stringResource(R.string.w10v_subreply_badge),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                            }
                        }
                    }

                    // 发布时间
                    val timeStr = com.android.purebilibili.core.util.LocalizedFormatUtils.formatCommentTime(lfmtContext, 
                        timestampSeconds = item.ctime,
                        detailedTimeEnabled = detailedCommentTimeEnabled
                    )
                    if (timeStr.isNotBlank()) {
                        AppText(
                            text = timeStr,
                            style = MaterialTheme.typography.labelSmall,
                            color = AppContentColors.secondaryText(),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // 评论内容（关键字高亮）
                AppText(
                    modifier = Modifier.padding(start = if (pushAvatar) NAGRAM_CHAT_AVATAR_SIZE_DP.dp + 8.dp else 0.dp),
                    text = highlightQuery(item.content.message, searchQuery, primaryColor),
                    style = MaterialTheme.typography.bodyMedium,
                    color = AppContentColors.secondaryText(),
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                )

                Spacer(modifier = Modifier.height(6.dp))

                // 底部：点赞数 + 回复数 + IP属地
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = if (pushAvatar) NAGRAM_CHAT_AVATAR_SIZE_DP.dp + 8.dp else 0.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (item.like > 0) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                AppIcon(
                                    imageVector = Icons.Outlined.ThumbUp,
                                    contentDescription = stringResource(R.string.w10v_like),
                                    modifier = Modifier.size(13.dp),
                                    tint = AppContentColors.secondaryText().copy(alpha = 0.6f),
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                AppText(
                                    text = com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(lfmtContext, item.like.toLong()),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AppContentColors.secondaryText(),
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                        }

                        if (item.rcount > 0) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                AppIcon(
                                    imageVector = Icons.Outlined.ChatBubbleOutline,
                                    contentDescription = stringResource(R.string.w10v_reply),
                                    modifier = Modifier.size(13.dp),
                                    tint = AppContentColors.secondaryText().copy(alpha = 0.6f),
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                AppText(
                                    text = stringResource(R.string.w10v_replies_count_fmt, item.rcount),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AppContentColors.secondaryText(),
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                        }

                        val location = item.replyControl?.location
                        val metadata = resolveReplyMetadataText(
                            location = location,
                            sex = item.member.sex,
                            showLocation = com.android.purebilibili.core.ui.LocalCommentIpLocationEnabled.current,
                            showSex = com.android.purebilibili.core.ui.LocalCommentSexEnabled.current
                        )
                        if (!metadata.isNullOrBlank()) {
                            AppText(
                                text = metadata,
                                style = MaterialTheme.typography.labelSmall,
                                color = AppContentColors.secondaryText().copy(alpha = 0.45f),
                            )
                        }
                    }

                    // 复制按钮
                    AppText(
                        text = stringResource(R.string.w10v_copy),
                        style = MaterialTheme.typography.labelSmall,
                        color = AppContentColors.accent(),
                        modifier = Modifier
                            .clickable(onClick = onCopy)
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                    )
                }
            }
            if (pushAvatar && avatarListState != null) {
                CommentSearchAvatar(
                    item = item,
                    modifier = Modifier
                        .size(NAGRAM_CHAT_AVATAR_SIZE_DP.dp)
                        .commentAvatarPushOffset(
                            listState = avatarListState,
                            itemKey = "${item.rpid}_${entry.isSubReply}",
                            topInset = 12.dp,
                            bottomInset = 12.dp,
                            // Search results are individually clipped cards. Their avatars
                            // must stay inside their own card rather than meet across cards.
                            allowNeighborContact = false,
                        ),
                )
            }
        }
    }
}

@Composable
private fun CommentSearchAvatar(item: ReplyItem, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val face = item.member.avatar
    val avatarRequest = remember(context, face) {
        ImageRequest.Builder(context)
            .data(FormatUtils.fixImageUrl(face))
            .size(144, 144)
            .crossfade(false)
            .build()
    }
    Box(modifier = modifier) {
        PageAwareAsyncImage(
            model = avatarRequest,
            contentDescription = item.member.uname,
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape),
        )
        UserAvatarCornerMarkBadge(
            mark = resolveUserAvatarCornerMark(
                officialType = item.member.officialVerify.type,
                vipStatus = item.member.vip?.vipStatus,
            ),
            modifier = Modifier.align(Alignment.BottomEnd),
            badgeSize = 10.dp,
        )
    }
}

/**
 * 将匹配查询文本高亮
 */
private fun highlightQuery(
    text: String,
    query: String,
    primaryColor: Color
): AnnotatedString {
    val trimmedQuery = query.trim()
    if (trimmedQuery.isEmpty() || !text.contains(trimmedQuery, ignoreCase = true)) {
        return AnnotatedString(text)
    }
    return buildAnnotatedString {
        var startIndex = 0
        val lowerText = text.lowercase()
        val lowerQuery = trimmedQuery.lowercase()
        while (startIndex < text.length) {
            val index = lowerText.indexOf(lowerQuery, startIndex)
            if (index == -1) {
                append(text.substring(startIndex))
                break
            }
            if (index > startIndex) {
                append(text.substring(startIndex, index))
            }
            withStyle(
                SpanStyle(
                    color = primaryColor,
                    fontWeight = FontWeight.Bold
                )
            ) {
                append(text.substring(index, index + trimmedQuery.length))
            }
            startIndex = index + trimmedQuery.length
        }
    }
}
