package com.android.purebilibili.feature.live.components

import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppHorizontalDivider

import com.android.purebilibili.feature.live.encodeLiveDanmakuInfo
import com.android.purebilibili.feature.live.resolveLiveMessageMedal
import com.android.purebilibili.core.ui.adaptive.onSecondaryClick
import androidx.compose.foundation.text.appendInlineContent
import com.android.purebilibili.data.model.response.splitLiveMessageEmotes
import com.android.purebilibili.data.model.response.LiveMessageEmote
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.WindowInfo
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import com.android.purebilibili.core.ui.components.AppLazyColumn as LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.EmojiEmotions
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.ThumbUpOffAlt
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import com.android.purebilibili.core.ui.blur.LocalAppLowBlurBudgetForced
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.em
import com.android.purebilibili.feature.live.LiveDanmakuItem
import com.android.purebilibili.feature.live.LiveChatMessage
import com.android.purebilibili.feature.live.rememberLiveChromePalette
import com.android.purebilibili.feature.live.resolveLiveBiliPaiChatBubbleTokens
import com.android.purebilibili.feature.live.resolveLiveBiliPaiRoomColorTokens
import com.android.purebilibili.feature.live.resolveLiveChatInputVisualSpec
import com.android.purebilibili.feature.live.shouldRenderLiveDanmakuImageEmoticon
import com.android.purebilibili.feature.live.LIVE_INPUT_HEIGHT_DP
import com.android.purebilibili.feature.live.LiveStatusPalette
import com.android.purebilibili.feature.live.resolveLiveLevelColor
import com.android.purebilibili.feature.live.resolveLiveSuperChatColor
import com.android.purebilibili.feature.live.shouldRenderLiveDanmaku
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Send
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.AppSpacingTokens
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.components.AppDropdownMenu
import com.android.purebilibili.core.ui.components.AppDropdownMenuItem
import com.android.purebilibili.core.ui.components.AppFilledIconButton
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppIconButtonDefaults
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.R
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.core.util.localizedString
import com.android.purebilibili.core.ui.AppStatusPillBus
/**
 * 直播聊天区域组件
 * 包含：
 * 1. 聊天列表 (LazyColumn)
 * 2. 底部输入栏
 */
@Composable
fun LiveChatSection(
    messages: List<LiveChatMessage>,
    canInteract: Boolean = true,
    anchorUid: Long = 0L,
    isOverlay: Boolean = false,
    onUserClick: (Long) -> Unit = {},
    onAtUser: (LiveDanmakuItem) -> Unit = {},
    onBlockUser: (LiveDanmakuItem) -> Unit = {},
    onReportDanmaku: (LiveDanmakuItem) -> Unit = {},
    listState: androidx.compose.foundation.lazy.LazyListState = rememberLazyListState(),
    compact: Boolean = false,
    followingLatest: Boolean = true,
    onFollowingLatestChange: (Boolean) -> Unit = {},
    active: Boolean = true,
    modifier: Modifier = Modifier,
    onMenuWindowChanged: ((WindowInfo, Boolean) -> Unit)? = null,
) {
    val palette = rememberLiveChromePalette()
    val darkOverlay = isOverlay && palette.isDark
    val latestMessages by rememberUpdatedState(messages)
    var openMenuSequence by remember { mutableStateOf<Long?>(null) }
    val isAnyMenuOpen = openMenuSequence != null
    val latestFollowing by rememberUpdatedState(followingLatest)
    val pausedAt = remember(listState, followingLatest) { messages.lastOrNull()?.sequence ?: 0L }
    val unread = if (followingLatest) 0L else ((messages.lastOrNull()?.sequence ?: 0L) - pausedAt).coerceAtLeast(0L)
    val isAwayFromBottom by remember {
        derivedStateOf { !latestFollowing && latestMessages.isNotEmpty() }
    }
    LiveChatAutoFollow(
        listState = listState,
        lastSequence = messages.lastOrNull()?.sequence,
        messageCount = messages.size,
        followingLatest = followingLatest,
        paused = isAnyMenuOpen,
        active = active,
        onFollowingLatestChange = onFollowingLatestChange,
    )
    LaunchedEffect(messages.lastOrNull()?.sequence) {
        if (openMenuSequence != null && messages.none { it.sequence == openMenuSequence }) openMenuSequence = null
    }
    val emoticonMap by DanmakuEmoticonMapper.emoticonMap.collectAsStateWithLifecycle()
    val medalMeasurer = androidx.compose.ui.text.rememberTextMeasurer(cacheSize = 64)
    val sharedEmoteResources = remember(emoticonMap) {
        if (emoticonMap.isEmpty()) {
            emptyMap()
        } else {
            buildMap(emoticonMap.size) {
                emoticonMap.forEach { (key, url) ->
                    put(if (key.startsWith("[")) key else "[$key]", LiveMessageEmote(url))
                }
            }
        }
    }

    val sharedPattern = remember(sharedEmoteResources) { com.android.purebilibili.data.model.response.compileLiveMessageEmotePattern(sharedEmoteResources.keys) }
    val renderContext = remember(sharedEmoteResources, sharedPattern, medalMeasurer) {
        LiveChatRenderContext(
            sharedEmoteResources = sharedEmoteResources,
            sharedPattern = sharedPattern,
            medalMeasurer = medalMeasurer,
        )
    }
    val onItemMenuVisibilityChange = remember {
        { sequence: Long, shown: Boolean ->
            if (shown) openMenuSequence = sequence
            else if (openMenuSequence == sequence) openMenuSequence = null
        }
    }
    Column(
        modifier = modifier
            .fillMaxSize()
    ) {
        // 1. 聊天列表
        val bottomAnchored = isOverlay && !compact
        val lowBlurBudget = LocalAppLowBlurBudgetForced.current.value
        val fadeModifier = if (!compact && !lowBlurBudget) {
            Modifier.liveChatEdgeFade(listState = listState, isOverlay = isOverlay)
        } else {
            Modifier
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .then(fadeModifier),
                contentPadding = PaddingValues(
                    start = if (compact) 4.dp else 12.dp,
                    end = if (compact) 4.dp else 12.dp,
                    top = if (bottomAnchored) 22.dp else 4.dp,
                    bottom = if (bottomAnchored) 10.dp else 4.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(
                    space = if (compact) 3.dp else if (bottomAnchored) 6.dp else 8.dp,
                    alignment = if (bottomAnchored) Alignment.Bottom else Alignment.Top,
                )
            ) {
                items(
                    messages,
                    key = { it.sequence },
                    contentType = { if (it.item.isSuperChat) "live_sc" else "live_chat" }
                ) { entry ->
                    ChatMessageItem(
                        sequence = entry.sequence,
                        item = entry.item,
                        renderContext = renderContext,
                        compact = compact,
                        canInteract = canInteract,
                        isAnchor = anchorUid > 0L && entry.item.uid == anchorUid,
                        isOverlay = isOverlay,
                        onUserClick = onUserClick,
                        onAtUser = onAtUser,
                        onBlockUser = onBlockUser,
                        onReportDanmaku = onReportDanmaku,
                        onMenuWindowChanged = onMenuWindowChanged,
                        onMenuVisibilityChange = onItemMenuVisibilityChange,
                    )
                }
            }
            androidx.compose.animation.AnimatedVisibility(
                visible = isAwayFromBottom,
                enter = fadeIn() + scaleIn(initialScale = 0.85f),
                exit = fadeOut() + scaleOut(targetScale = 0.85f),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(
                        end = AppSpacingTokens.Medium,
                        bottom = AppSpacingTokens.Small
                    )
            ) {
                AppSurface(
                    onClick = { onFollowingLatestChange(true) },
                    shape = AppShapes.container(ContainerLevel.Pill),
                    color = if (darkOverlay) palette.bubbleStrong else palette.surfaceMuted,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(
                            horizontal = AppSpacingTokens.Medium,
                            vertical = AppSpacingTokens.Small
                        )
                    ) {
                        AppIcon(
                            imageVector = Icons.Outlined.KeyboardArrowDown,
                            contentDescription = null,
                            tint = if (darkOverlay) LiveStatusPalette.MediaContent else palette.primaryText,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(AppSpacingTokens.ExtraSmall))
                        AppText(
                            text = if (unread > 0) stringResource(R.string.live_unread_count, unread) else stringResource(R.string.w12_live_scroll_to_bottom),
                            color = if (darkOverlay) LiveStatusPalette.MediaContent else palette.primaryText,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
        }

    }
}


@Stable
private class LiveChatRenderContext(
    val sharedEmoteResources: Map<String, LiveMessageEmote>,
    val sharedPattern: Regex?,
    val medalMeasurer: androidx.compose.ui.text.TextMeasurer,
)

@Composable
private fun ChatMessageItem(
    sequence: Long,
    item: LiveDanmakuItem,
    renderContext: LiveChatRenderContext,
    compact: Boolean = false,
    canInteract: Boolean,
    isAnchor: Boolean,
    isOverlay: Boolean,
    onUserClick: (Long) -> Unit,
    onAtUser: (LiveDanmakuItem) -> Unit,
    onBlockUser: (LiveDanmakuItem) -> Unit,
    onReportDanmaku: (LiveDanmakuItem) -> Unit,
    onMenuWindowChanged: ((WindowInfo, Boolean) -> Unit)?,
    onMenuVisibilityChange: (Long, Boolean) -> Unit = { _, _ -> }
) {
    val sharedEmoteResources = renderContext.sharedEmoteResources
    val sharedPattern = renderContext.sharedPattern
    val medalMeasurer = renderContext.medalMeasurer
    val context = LocalContext.current
    if (item.isSuperChat) {
        LiveSuperChatCard(
            item = item, persistent = true, onExpired = {},
            onMenuVisibilityChange = { shown -> onMenuVisibilityChange(sequence, shown) },
            onMenuWindowChanged = onMenuWindowChanged,
            onUserClick = { onUserClick(item.uid) },
            onReport = {
                if (canInteract) onReportDanmaku(item)
                else AppStatusPillBus.showOrToast(context, context.getString(R.string.w12_not_logged_in))
            },
        )
        return
    }
    if (!shouldRenderLiveDanmaku(item.text, item.emoticonUrl)) {
        return
    }
    val palette = rememberLiveChromePalette()
    var showMenu by remember { mutableStateOf(false) }
    if (showMenu) {
        DisposableEffect(sequence) {
            onMenuVisibilityChange(sequence, true)
            onDispose { onMenuVisibilityChange(sequence, false) }
        }
    }
    val tokens = resolveLiveBiliPaiChatBubbleTokens(isOverlay = isOverlay, isDark = palette.isDark)
    val bubbleShape = remember(tokens.cornerRadiusDp) { RoundedCornerShape(tokens.cornerRadiusDp.dp) }
    val colorScheme = MaterialTheme.colorScheme
    val bubbleBackground = when {
        isOverlay -> LiveStatusPalette.MediaScrim.copy(alpha = tokens.backgroundAlpha)
        else -> Color.White.copy(alpha = 0.08f)
    }

    // Match video/dynamic comments: semantic theme colors keep contrast consistent in both
    // light and dark themes instead of relying on a separate hardcoded live palette.
    val readableText = Color.White
    val readableSecondaryText = Color.White.copy(alpha = 0.6f)
    val usernameColor = if (item.isAdmin) {
        if (isOverlay) LiveStatusPalette.AdminName else colorScheme.tertiary
    } else if (item.isSelf) {
        if (isOverlay) colorScheme.primaryFixed else colorScheme.primary
    } else if (isOverlay) {
        LiveStatusPalette.MediaContent.copy(alpha = tokens.nameAlpha)
    } else {
        readableText.copy(alpha = tokens.nameAlpha)
    }
    val bodyColor = if (isOverlay) LiveStatusPalette.MediaContent else readableText
    val latestOnUserClick by rememberUpdatedState(onUserClick)
    val replyColor = if (isOverlay) LiveStatusPalette.Reply else readableSecondaryText

    Box(modifier = Modifier.fillMaxWidth(if (isOverlay && !compact) 0.86f else 1f)) {
        val bubbleModifier = Modifier
            .clip(bubbleShape)
            .onSecondaryClick(if (item.uid > 0L) { _: Offset -> showMenu = true } else null)
            .background(bubbleBackground)
            .padding(horizontal = if (compact) 6.dp else tokens.horizontalPaddingDp.dp, vertical = if (compact) 2.dp else tokens.verticalPaddingDp.dp)

        Box(modifier = bubbleModifier) {
            val density = LocalDensity.current
            val direct = item.emoticon ?: item.emoticonUrl?.takeIf { it.isNotBlank() && item.inlineEmotes[item.text] == null }?.let { LiveMessageEmote(it) }
            val segments = remember(item.text, sharedPattern, item.inlineEmotes) {
                splitLiveMessageEmotes(item.text, sharedPattern, item.inlineEmotes.keys)
            }
            val medal = remember(item.medal, item.medalName, item.medalLevel, item.medalColor) { resolveLiveMessageMedal(item) }
            val medalSize = medal?.let { rememberLiveMedalSize(it, medalMeasurer) }
            val anchorColor = MaterialTheme.colorScheme.primary
            val annotatedText = remember(item, segments, usernameColor, replyColor, direct, isAnchor, anchorColor, medal) {
                androidx.compose.ui.text.buildAnnotatedString {
                    if (isAnchor) {
                        pushStyle(androidx.compose.ui.text.SpanStyle(color = anchorColor, fontWeight = FontWeight.Medium))
                        append(localizedString(R.string.w12_live_host_badge_prefix, "主播 "))
                        pop()
                    }
                    if (medal != null) appendInlineContent("sender-medal", "${medal.name} ${medal.level} ")
                    with(androidx.compose.ui.text.SpanStyle(color = usernameColor, fontWeight = FontWeight.Medium)) {
                        pushStyle(this)
                        val start = length
                        append("${item.uname.ifBlank { localizedString(R.string.w12_live_viewer_fallback, "直播观众") }}: ")
                        pop()
                        addLink(androidx.compose.ui.text.LinkAnnotation.Clickable(
                            tag = "sender", linkInteractionListener = { showMenu = true },
                        ), start, length)
                    }
                    if (item.replyToName.isNotBlank()) {
                        val start = length
                        pushStyle(androidx.compose.ui.text.SpanStyle(color = replyColor))
                        append("@${item.replyToName} ")
                        pop()
                        if (item.replyToUid > 0L) addLink(androidx.compose.ui.text.LinkAnnotation.Clickable(
                            tag = "reply", linkInteractionListener = { latestOnUserClick(item.replyToUid) },
                        ), start, length)
                    }
                    if (direct != null) appendInlineContent("direct-emote", item.text)
                    else segments.forEach { (text, emote) ->
                        if (emote) appendInlineContent("emote:$text", text) else append(text)
                    }
                }
            }
            val inlineContentMap = remember(context, segments, sharedEmoteResources, item.inlineEmotes, direct, density.density, density.fontScale, medal, medalSize, compact) {
                val hasUsedEmotes = direct != null || segments.any { it.second }
                if (!hasUsedEmotes && (medal == null || medalSize == null)) {
                    emptyMap()
                } else {
                    buildMap<String, androidx.compose.foundation.text.InlineTextContent> {
                        fun addEmote(key: String, emote: LiveMessageEmote, standalone: Boolean) {
                            // 独立房间表情使用像素尺寸，混排表情使用消息提供的逻辑尺寸。
                            val width = if (standalone) (if (emote.official) emote.width else 162) / density.density else emote.width.toFloat()
                            val height = if (standalone) (if (emote.official) emote.height else 162) / density.density else emote.height.toFloat()
                            // 紧凑互动窗限制表情高度并保持比例，避免单个表情占满消息视口。
                            val scale = if (compact) minOf(1f, (if (standalone) 28f else 18f) / height.coerceAtLeast(1f)) else 1f
                            val widthPx = (width * scale * density.density).toInt().coerceIn(32, 256)
                            val heightPx = (height * scale * density.density).toInt().coerceIn(32, 256)
                            val emoteRequest = coil3.request.ImageRequest.Builder(context)
                                .data(emote.url)
                                .size(widthPx, heightPx)
                                .build()
                            put(key, androidx.compose.foundation.text.InlineTextContent(
                                androidx.compose.ui.text.Placeholder(
                                    width = (width * scale / density.fontScale).sp,
                                    height = (height * scale / density.fontScale).sp,
                                    placeholderVerticalAlign = androidx.compose.ui.text.PlaceholderVerticalAlign.Center,
                                )
                            ) { PageAwareAsyncImage(model = emoteRequest, contentDescription = null, modifier = Modifier.fillMaxSize()) })
                        }
                        if (direct != null) {
                            addEmote("direct-emote", direct, true)
                        } else {
                            segments.forEach { (text, isEmote) ->
                                if (isEmote) {
                                    val key = "emote:$text"
                                    if (!containsKey(key)) {
                                        (item.inlineEmotes[text] ?: sharedEmoteResources[text])?.let { addEmote(key, it, false) }
                                    }
                                }
                            }
                        }
                        if (medal != null && medalSize != null) {
                            val placeholder = with(density) {
                                androidx.compose.ui.text.Placeholder(
                                    width = (medalSize.width + 4.dp.roundToPx()).toDp().toSp(),
                                    height = medalSize.height.toDp().toSp(),
                                    placeholderVerticalAlign = androidx.compose.ui.text.PlaceholderVerticalAlign.Center,
                                )
                            }
                            put(
                                "sender-medal",
                                androidx.compose.foundation.text.InlineTextContent(placeholder) {
                                    Box(
                                        modifier = Modifier.fillMaxSize().padding(end = 4.dp),
                                        contentAlignment = Alignment.CenterStart,
                                    ) { LiveMedalBadge(medal) }
                                },
                            )
                        }
                    }
                }
            }
            androidx.compose.foundation.text.BasicText(
                text = annotatedText,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = if (compact) 12.sp else tokens.fontSizeSp.sp,
                    lineHeight = if (compact) 16.sp else MaterialTheme.typography.bodyMedium.lineHeight,
                    color = bodyColor, fontWeight = FontWeight.Normal,
                ),
                inlineContent = inlineContentMap,
            )
        }

        if (showMenu) LiveDanmakuUserMenu(
            expanded = showMenu,
            item = item,
            canInteract = canInteract,
            onMenuWindowChanged = onMenuWindowChanged,
            onDismiss = { showMenu = false },
            onCopyInfo = {
                copyLiveDanmakuInfo(context, item)
            },
            onCopyText = {
                copyLiveDanmakuText(context, item)
            },
            onUserClick = onUserClick,
            onAtUser = onAtUser,
            onBlockUser = onBlockUser,
            onReportDanmaku = onReportDanmaku
        )
    }
}

@Composable
private fun LiveDanmakuUserMenu(
    expanded: Boolean,
    canInteract: Boolean,
    item: LiveDanmakuItem,
    onMenuWindowChanged: ((WindowInfo, Boolean) -> Unit)?,
    onDismiss: () -> Unit,
    onCopyInfo: () -> Unit,
    onCopyText: () -> Unit,
    onUserClick: (Long) -> Unit,
    onAtUser: (LiveDanmakuItem) -> Unit,
    onBlockUser: (LiveDanmakuItem) -> Unit,
    onReportDanmaku: (LiveDanmakuItem) -> Unit
) {
    AppDropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss
    ) {
        LiveChatMenuWindowEffect(onMenuWindowChanged)
        AppDropdownMenuItem(
            text = {
                AppText(
                    text = item.uname.ifBlank { stringResource(R.string.w12_live_danmaku_noun) },
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            onClick = {}
        )
        AppHorizontalDivider()
        AppDropdownMenuItem(
            text = { AppText(stringResource(R.string.w9v_danmaku_copy)) },
            enabled = item.text.isNotBlank(),
            onClick = {
                onDismiss()
                onCopyText()
            }
        )
        AppDropdownMenuItem(
            text = { AppText(stringResource(R.string.w12_live_visit_space)) },
            enabled = item.uid > 0L,
            onClick = {
                onDismiss()
                onUserClick(item.uid)
            }
        )
        if (!canInteract) return@AppDropdownMenu
        AppDropdownMenuItem(
            text = { AppText("@TA") },
            enabled = item.uname.isNotBlank(),
            onClick = {
                onDismiss()
                onAtUser(item)
            }
        )
        AppDropdownMenuItem(
            text = { AppText(stringResource(R.string.w12_live_block_sender)) },
            enabled = item.uname.isNotBlank() || item.uid > 0L,
            onClick = {
                onDismiss()
                onBlockUser(item)
            }
        )
        AppDropdownMenuItem(
            text = { AppText(stringResource(R.string.w12_live_report_selected_dm)) },
            enabled = item.text.isNotBlank(),
            onClick = {
                onDismiss()
                onReportDanmaku(item)
            }
        )
        AppHorizontalDivider()
        AppDropdownMenuItem(
            text = { AppText(stringResource(R.string.w12_live_copy_danmaku_info)) },
            onClick = {
                onDismiss()
                onCopyInfo()
            }
        )
    }
}

@Composable
internal fun LiveChatMenuWindowEffect(onWindowChanged: ((WindowInfo, Boolean) -> Unit)?) {
    if (onWindowChanged == null) return
    val windowInfo = LocalWindowInfo.current
    DisposableEffect(windowInfo, onWindowChanged) {
        onWindowChanged(windowInfo, true)
        onDispose { onWindowChanged(windowInfo, false) }
    }
}

private fun copyLiveDanmakuText(
    context: Context,
    item: LiveDanmakuItem
) {
    val text = item.text.trim()
    if (text.isEmpty()) return
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(
        ClipData.newPlainText(
            context.getString(R.string.w9v_danmaku_copy),
            text
        )
    )
    AppStatusPillBus.showOrToast(context, context.getString(R.string.w9v_danmaku_copied_toast))
}

private fun copyLiveDanmakuInfo(
    context: Context,
    item: LiveDanmakuItem
) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(
        ClipData.newPlainText(
            context.getString(R.string.w12_live_dm_clip_label),
            encodeLiveDanmakuInfo(item)
        )
    )
    AppStatusPillBus.showOrToast(context, context.getString(R.string.w12_live_dm_copied))
}

@Composable
internal fun LiveChatInputBar(
    isOverlay: Boolean,
    isDanmakuEnabled: Boolean,
    onToggleDanmaku: () -> Unit,
    onLike: (Int) -> Unit,
    onOpenEmote: () -> Unit,
    onOpenSend: () -> Unit,
    compact: Boolean = false,
    selectedPage: Int = 0,
    showPageIndicator: Boolean = false,
    canLike: Boolean = true,
    onLikeUnavailable: () -> Unit = {},
    modifier: Modifier = Modifier,
    medalContent: (@Composable () -> Unit)? = null,
    onLikeCountChange: (Int) -> Unit = {},
) {
    val palette = rememberLiveChromePalette()
    val foreground = if (isOverlay) LiveStatusPalette.MediaContent else palette.primaryText
    val liquidGlassEnabled = !compact && com.android.purebilibili.core.ui.LocalAppThemeConfig.current.liquidGlassEnabled
    val containerShape = if (compact) RectangleShape else RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
    val containerColor = if (compact) Color.Transparent else if (isOverlay) foreground.copy(alpha = 0.10f) else palette.surfaceElevated
    val barContent: @Composable () -> Unit = {
        Box {
        if (!compact) Spacer(Modifier.fillMaxWidth().height(20.dp).drawWithCache {
            val radius = 20.dp.toPx()
            val outline = androidx.compose.ui.graphics.Path().apply {
                moveTo(0f, radius)
                quadraticBezierTo(0f, 0f, radius, 0f)
                lineTo(size.width - radius, 0f)
                quadraticBezierTo(size.width, 0f, size.width, radius)
            }
            val stroke = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx())
            val indicator = if (showPageIndicator) {
                androidx.compose.ui.graphics.Path().apply {
                    if (selectedPage == 0) {
                        moveTo(0f, radius)
                        quadraticBezierTo(0f, 0f, radius, 0f)
                        lineTo(size.width / 2, 0f)
                    } else {
                        moveTo(size.width / 2, 0f)
                        lineTo(size.width - radius, 0f)
                        quadraticBezierTo(size.width, 0f, size.width, radius)
                    }
                }
            } else null
            onDrawBehind {
                drawPath(outline, foreground.copy(alpha = 0.1f), style = stroke)
                if (indicator != null) drawPath(indicator, foreground.copy(alpha = 0.38f), style = stroke)
            }
        })
        Row(
            // 悬浮窗内部不再消费系统栏，也不重复铺设圆角底板。
            modifier = Modifier.fillMaxWidth()
                .then(if (compact) Modifier.height(48.dp) else Modifier.navigationBarsPadding().heightIn(min = LIVE_INPUT_HEIGHT_DP.dp))
                .padding(if (compact) PaddingValues(horizontal = 4.dp) else PaddingValues(horizontal = 10.dp, vertical = 10.dp)),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp),
        ) {
            AppIconButton(onClick = onToggleDanmaku, modifier = Modifier.size(if (compact) 40.dp else 48.dp)) {
                LiveDanmakuControlIcon(
                    enabled = isDanmakuEnabled,
                    tint = if (isDanmakuEnabled) AppContentColors.selectionAccent(
                        com.android.purebilibili.core.ui.LocalAppThemeConfig.current.liquidGlassEnabled
                    ) else foreground,
                    modifier = Modifier.size(if (compact) 20.dp else 22.dp),
                )
            }
            val capsuleShape = RoundedCornerShape(percent = 50)
            val capsuleFill = foreground.copy(alpha = if (isOverlay) 0.14f else 0.10f)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = if (compact) 38.dp else 48.dp)
                    .clickable(onClick = onOpenSend),
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (compact) 34.dp else 40.dp)
                        .clip(capsuleShape)
                        .background(capsuleFill)
                        .padding(horizontal = if (compact) 10.dp else 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (!compact) medalContent?.invoke()
                    AppText(
                        stringResource(R.string.w12_live_send_danmaku_hint),
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = foreground.copy(alpha = 0.82f),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            LiveLikeButton(
                tint = foreground,
                onLike = onLike,
                modifier = Modifier.size(if (compact) 40.dp else 48.dp),
                canLike = canLike,
                onUnavailable = onLikeUnavailable,
                onCountChange = onLikeCountChange,
            )
            AppIconButton(onClick = onOpenEmote, modifier = Modifier.size(if (compact) 40.dp else 48.dp)) {
                AppIcon(Icons.Outlined.EmojiEmotions, stringResource(R.string.w12_emote), tint = foreground)
            }
        }
        }
    }
    if (liquidGlassEnabled) {
        com.android.purebilibili.core.ui.AppPopupSurface(
            type = com.android.purebilibili.core.ui.AppPopupSurfaceType.SHEET,
            shape = containerShape,
            containerColor = containerColor,
            modifier = modifier,
            content = barContent,
        )
    } else {
        AppSurface(
            modifier = modifier,
            color = containerColor,
            shape = containerShape,
            border = null,
            content = barContent,
        )
    }
}



@Composable
internal fun LiveLikeButton(
    tint: Color,
    onLike: (Int) -> Unit,
    modifier: Modifier = Modifier,
    canLike: Boolean = true,
    onUnavailable: () -> Unit = {},
    onCountChange: (Int) -> Unit = {},
) {
    var likeCount by remember { mutableIntStateOf(0) }
    var flushJob by remember { mutableStateOf<Job?>(null) }
    val scope = rememberCoroutineScope()
    val latestOnLike by rememberUpdatedState(onLike)
    val latestCanLike by rememberUpdatedState(canLike)
    val latestOnCountChange by rememberUpdatedState(onCountChange)
    val pressSource = remember { MutableInteractionSource() }
    var handledPress by remember { mutableStateOf(false) }
    val palette = rememberLiveChromePalette()
    val visualSpec = remember { resolveLiveChatInputVisualSpec() }
    val autoRepeatJob = remember { mutableStateOf<Job?>(null) }

    fun stopAutoRepeat() {
        autoRepeatJob.value?.cancel()
        autoRepeatJob.value = null
    }

    DisposableEffect(Unit) {
        onDispose {
            autoRepeatJob.value?.cancel()
            flushJob?.cancel()
            val pending = likeCount
            likeCount = 0
            latestOnCountChange(0)
            if (latestCanLike && pending > 0) latestOnLike(pending)
        }
    }

    LaunchedEffect(likeCount) { latestOnCountChange(likeCount) }

    LaunchedEffect(pressSource) {
        pressSource.interactions.collect { interaction ->
            when (interaction) {
                is androidx.compose.foundation.interaction.PressInteraction.Press -> {
                    if (!latestCanLike) return@collect
                    handledPress = true
                    flushJob?.cancel()
                    likeCount += 1
                    stopAutoRepeat()
                    autoRepeatJob.value = scope.launch {
                        delay(500)
                        while (currentCoroutineContext().isActive) {
                            likeCount += 1
                            delay(56)
                        }
                    }
                }
                is androidx.compose.foundation.interaction.PressInteraction.Release,
                is androidx.compose.foundation.interaction.PressInteraction.Cancel -> {
                    stopAutoRepeat()
                    if (!latestCanLike) return@collect
                    flushJob = scope.launch {
                        delay(800)
                        val count = likeCount
                        likeCount = 0
                        handledPress = false
                        if (count > 0) latestOnLike(count)
                    }
                }
                else -> Unit
            }
        }
    }

    Box(modifier = modifier) {
        AppIconButton(
            onClick = likeClick@{
                if (!canLike) { onUnavailable(); return@likeClick }
                if (!handledPress) {
                    likeCount += 1
                    flushJob?.cancel()
                    flushJob = scope.launch {
                        delay(800)
                        val count = likeCount
                        likeCount = 0
                        if (count > 0) latestOnLike(count)
                    }
                }
                handledPress = false
            },
            interactionSource = pressSource,
            modifier = Modifier.size(48.dp),
        ) {
            AppIcon(
                imageVector = Icons.Outlined.ThumbUpOffAlt,
                contentDescription = stringResource(R.string.w12_like),
                tint = tint,
                modifier = Modifier.size(visualSpec.iconSizeDp.dp)
            )
        }
        AnimatedContent(
            targetState = likeCount,
            transitionSpec = {
                (scaleIn(initialScale = 0.72f) + fadeIn()) togetherWith
                    (scaleOut(targetScale = 1.18f) + fadeOut())
            },
            label = "live-like-burst",
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(
                    x = visualSpec.likeBadgeOffsetXDp.dp,
                    y = visualSpec.likeBadgeOffsetYDp.dp,
                ),
        ) { count ->
            if (count <= 0) {
                Spacer(Modifier)
            } else {
                AppSurface(
                    shape = AppShapes.container(ContainerLevel.Tag),
                    color = palette.accent.copy(alpha = 0.96f),
                ) {
                    AppText(
                        text = "x$count",
                        color = palette.onAccent,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(
                            horizontal = AppSpacingTokens.ExtraSmall,
                            vertical = AppSpacingTokens.Micro
                        )
                    )
                }
            }
        }
    }
}

/**
 * 仅在列表实际溢出可滚动时启用离屏合成与上下边缘渐隐，避免空闲期常驻离屏纹理。
 */
private fun Modifier.liveChatEdgeFade(
    listState: androidx.compose.foundation.lazy.LazyListState,
    isOverlay: Boolean,
): Modifier = graphicsLayer {
    val needsFade = listState.canScrollBackward || (isOverlay && listState.canScrollForward)
    compositingStrategy = if (needsFade) CompositingStrategy.Offscreen else CompositingStrategy.Auto
}.drawWithCache {
    val topEdgePx = (if (isOverlay) 24.dp else 16.dp).toPx().coerceAtMost(size.height * 0.35f)
    val bottomEdgePx = 14.dp.toPx().coerceAtMost(size.height * 0.25f)
    val topBrush = Brush.verticalGradient(listOf(Color.Transparent, Color.Black), startY = 0f, endY = topEdgePx)
    val bottomBrush = Brush.verticalGradient(
        listOf(Color.Black, Color.Transparent),
        startY = (size.height - bottomEdgePx).coerceAtLeast(0f),
        endY = size.height,
    )
    onDrawWithContent {
        drawContent()
        if (topEdgePx > 0f && listState.canScrollBackward) {
            drawRect(brush = topBrush, blendMode = BlendMode.DstIn)
        }
        if (isOverlay && bottomEdgePx > 0f && listState.canScrollForward) {
            drawRect(brush = bottomBrush, blendMode = BlendMode.DstIn)
        }
    }
}
