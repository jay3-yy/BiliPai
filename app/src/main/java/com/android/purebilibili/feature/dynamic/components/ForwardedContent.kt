// 文件路径: feature/dynamic/components/ForwardedContent.kt
package com.android.purebilibili.feature.dynamic.components

import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.rememberAppWarningIcon
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.ContainerLevel
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow

import com.android.purebilibili.core.ui.AppSpacingTokens

import androidx.compose.foundation.background
import com.android.purebilibili.core.ui.components.appActionClickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil3.ImageLoader
import com.android.purebilibili.data.model.response.DynamicItem
import com.android.purebilibili.data.model.response.DrawMajor
import com.android.purebilibili.data.model.response.OpusMajor
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R

internal data class ForwardedImagePreviewState(
    val images: List<String>,
    val initialIndex: Int
)

internal fun resolveForwardedDrawPreviewState(
    draw: DrawMajor,
    clickedIndex: Int
): ForwardedImagePreviewState? {
    return resolveForwardedImagePreviewState(
        images = draw.items.map { it.src },
        clickedIndex = clickedIndex
    )
}

internal fun resolveForwardedOpusPreviewState(
    opus: OpusMajor,
    clickedIndex: Int
): ForwardedImagePreviewState? {
    return resolveForwardedImagePreviewState(
        images = opus.pics.map { it.url },
        clickedIndex = clickedIndex
    )
}

private fun resolveForwardedImagePreviewState(
    images: List<String>,
    clickedIndex: Int
): ForwardedImagePreviewState? {
    if (clickedIndex !in images.indices) return null
    if (images.isEmpty()) return null
    return ForwardedImagePreviewState(
        images = images,
        initialIndex = clickedIndex
    )
}

/**
 *  转发的原始内容
 */
@Composable
fun ForwardedContent(
    orig: DynamicItem,
    onVideoClick: (String) -> Unit,
    onBangumiClick: (Long, Long) -> Unit,
    onUserClick: (Long) -> Unit,
    onTopicClick: (Long) -> Unit = {},
    onTopicKeywordClick: ((String) -> Unit)? = null,
    onDynamicDetailClick: ((String) -> Unit)? = null,
    onArticleClick: ((Long, String) -> Unit)? = null,
    onLiveClick: ((Long, String, String) -> Unit)? = null,
    onMusicClick: ((Long) -> Unit)? = null,
    onWatchLaterClick: ((Long) -> Unit)? = null,
    onDownloadVideo: ((bvid: String, title: String) -> Unit)? = null,
    gifImageLoader: ImageLoader,
    defaultPreviewTextVisible: Boolean = true,
    collapseWebLinks: Boolean = false,
    showWebLinkPreviews: Boolean = false,
    isDetail: Boolean = false,
) {
    val context = LocalContext.current
    val author = orig.modules.module_author
    val content = orig.modules.module_dynamic
    var previewState by remember { mutableStateOf<ForwardedImagePreviewState?>(null) }
    var previewSourceAnchor by remember { mutableStateOf<ImagePreviewSourceAnchor?>(null) }
    val contentHasImages = content?.major?.draw?.items?.isNotEmpty() == true ||
        content?.major?.opus?.pics?.isNotEmpty() == true
    val visibleDynamicDesc = content?.desc?.let { desc ->
        resolveDynamicDescForImages(desc, hasImages = contentHasImages)
    }
    val visibleOpusSummaryDesc = remember(content?.major?.opus?.summary, content?.major?.opus?.pics) {
        val opus = content?.major?.opus ?: return@remember null
        opus.summary?.let { summary ->
            resolveDynamicOpusSummaryDescForImages(
                text = summary.text,
                richTextNodes = summary.rich_text_nodes,
                hasImages = opus.pics.isNotEmpty()
            )
        }
    }
    val previewTextContent = remember(author?.name, visibleDynamicDesc?.text, visibleOpusSummaryDesc?.text) {
        val bodyText = visibleDynamicDesc?.text.takeUnless { it.isNullOrBlank() }
            ?: visibleOpusSummaryDesc?.text.orEmpty()
        ImagePreviewTextContent(
            headline = author?.name.orEmpty(),
            body = bodyText
        )
    }
    val origDynamicId = remember(orig.id_str) { orig.id_str.trim() }
    val origLiveAction = remember(orig) {
        resolveDynamicCardPrimaryAction(orig) as? DynamicCardPrimaryAction.OpenLive
    }
    val openOrigDynamic = remember(origDynamicId, orig, origLiveAction, onDynamicDetailClick, onLiveClick) {
        {
            if (origLiveAction != null && onLiveClick != null) {
                onLiveClick(origLiveAction.roomId, origLiveAction.title, origLiveAction.uname)
            } else if (origDynamicId.isNotEmpty()) {
                com.android.purebilibili.data.repository.DynamicRepository.rememberDynamicDetailSeed(orig)
                onDynamicDetailClick?.invoke(origDynamicId)
            }
        }
    }
    val origContainerClickable = (origLiveAction != null && onLiveClick != null) ||
        (onDynamicDetailClick != null && origDynamicId.isNotEmpty())

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
            // Tap the forward card (not @ / video / images) → open live room or original dynamic.
            .appActionClickable(
                enabled = origContainerClickable,
                onClick = openOrigDynamic
            )
            .padding(horizontal = AppSpacingTokens.Large - AppSpacingTokens.Micro / 2, vertical = AppSpacingTokens.Small)
    ) {
        // 原作者
        if (author != null) {
            val lfmtFwdCtx = androidx.compose.ui.platform.LocalContext.current
            val authorTimeText = remember(lfmtFwdCtx, author.pub_time, author.pub_ts) {
                resolveDynamicAuthorTimeText(
                    pubTime = author.pub_time,
                    pubTs = author.pub_ts
                ) { ts, now -> com.android.purebilibili.core.util.LocalizedFormatUtils.formatPublishTime(lfmtFwdCtx, ts, now) }
            }
            val origAuthorClickMid = remember(orig) { resolveDynamicAuthorClickMid(orig) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppText(
                    "@${author.name}",
                    fontSize = MaterialTheme.typography.labelMedium.fontSize,
                    fontWeight = FontWeight.Medium,
                    color = AppContentColors.accent(), // 主题自适应颜色
                    modifier = Modifier.appActionClickable(enabled = origAuthorClickMid != null) {
                        origAuthorClickMid?.let(onUserClick)
                    }
                )
                Spacer(modifier = Modifier.width(AppSpacingTokens.Small))
                AppText(
                    authorTimeText,
                    fontSize = MaterialTheme.typography.labelSmall.fontSize,
                    color = AppContentColors.secondaryText().copy(0.5f)
                )
            }
            Spacer(modifier = Modifier.height(AppSpacingTokens.Small))
        }

        val preferredDesc = resolvePreferredDynamicDesc(
            primary = visibleDynamicDesc,
            fallback = visibleOpusSummaryDesc
        )
        val leadingTopicsResult = remember(content?.topic, preferredDesc) {
            extractDynamicLeadingTopics(
                officialTopic = content?.topic,
                desc = preferredDesc,
            )
        }
        val bodyDescForForwarded = leadingTopicsResult.remainingDesc
        if (leadingTopicsResult.topics.isNotEmpty()) {
            DynamicTopicLabelRow(
                topics = leadingTopicsResult.topics,
                onTopicClick = onTopicClick,
                onTopicKeywordClick = onTopicKeywordClick,
                modifier = Modifier.padding(bottom = AppSpacingTokens.Micro),
            )
        }

        // 原动态标题 (Opus / 专栏，位于正文上方，对齐 PiliPlus)
        val forwardedTitle = remember(content?.major?.opus?.title, content?.major?.article?.title) {
            resolveDynamicHeadlineTitle(
                opus = content?.major?.opus,
                article = content?.major?.article
            )
        }
        if (forwardedTitle != null) {
            AppText(
                text = forwardedTitle,
                fontSize = MaterialTheme.typography.bodyMedium.fontSize,
                fontWeight = FontWeight.Bold,
                color = AppContentColors.primaryText(),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(bottom = AppSpacingTokens.ExtraSmall)
            )
        }

        // 原动态失效/删除占位提示（对齐 PiliPlus）
        val isOrigNoneMajor = content?.major?.type == "MAJOR_TYPE_NONE" || orig.type == "DYNAMIC_TYPE_NONE"
        if (isOrigNoneMajor) {
            val tips = content?.major?.none?.tips?.trim()?.takeIf { it.isNotEmpty() } ?: stringResource(R.string.w11_origin_dynamic_deleted)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = AppSpacingTokens.ExtraSmall)
                    .clip(AppShapes.container(ContainerLevel.Chip))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                    .padding(horizontal = AppSpacingTokens.Medium, vertical = AppSpacingTokens.Small),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppIcon(
                    rememberAppWarningIcon(),
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = AppContentColors.secondaryText()
                )
                Spacer(modifier = Modifier.width(AppSpacingTokens.Small))
                AppText(
                    text = tips,
                    fontSize = MaterialTheme.typography.bodySmall.fontSize,
                    color = AppContentColors.secondaryText()
                )
            }
        }

        // 原文字内容 - 使用 RichTextContent 支持表情；点空白文字打开原动态
        val forwardedEmoteMap = remember(content?.desc, content?.major?.opus?.summary, preferredDesc) {
            buildMap {
                putAll(collectDynamicEmojiUrlMap(content?.desc?.rich_text_nodes.orEmpty()))
                putAll(collectDynamicEmojiUrlMap(content?.major?.opus?.summary?.rich_text_nodes.orEmpty()))
                putAll(collectDynamicEmojiUrlMap(preferredDesc?.rich_text_nodes.orEmpty()))
            }
        }
        bodyDescForForwarded?.let { desc ->
            if (shouldRenderDynamicRichText(desc)) {
                var bodyTextOverflow by remember(origDynamicId, desc, isDetail) { mutableStateOf(false) }
                RichTextContent(
                    collapseWebLinks = collapseWebLinks,
                    showWebLinkPreviews = showWebLinkPreviews && !resolveDynamicMenuCapabilities(orig, null).isPrivate,
                    desc = desc,
                    onUserClick = onUserClick,
                    onTopicClick = onTopicClick,
                    onTopicKeywordClick = onTopicKeywordClick,
                    onBlankTap = openOrigDynamic.takeIf {
                        onDynamicDetailClick != null && origDynamicId.isNotEmpty()
                    },
                    onVideoClick = onVideoClick,
                    onDynamicDetailClick = onDynamicDetailClick,
                    onBangumiClick = onBangumiClick,
                    onArticleClick = onArticleClick,
                    onLiveClick = onLiveClick,
                    onMusicClick = onMusicClick,
                    extraEmoteUrlMap = forwardedEmoteMap,
                    maxLines = if (isDetail) Int.MAX_VALUE else DYNAMIC_FEED_TEXT_MAX_LINES,
                    overflow = if (isDetail) TextOverflow.Clip else TextOverflow.Ellipsis,
                    onTextLayout = { bodyTextOverflow = it.hasVisualOverflow },
                )
                if (!isDetail && bodyTextOverflow && onDynamicDetailClick != null && origDynamicId.isNotEmpty()) {
                    AppText(
                        text = stringResource(R.string.w11_expand_more),
                        fontSize = MaterialTheme.typography.bodySmall.fontSize,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.appActionClickable(onClick = openOrigDynamic),
                    )
                }
                Spacer(modifier = Modifier.height(AppSpacingTokens.Small))
            }
        }

        // 原视频
        content?.major?.archive?.let { archive ->
            val playableBvid = resolveArchivePlayableBvid(archive)
            val fallbackTitle = stringResource(R.string.w11_dynamic_video_fallback)
            val videoMenuConfig = remember(
                archive,
                author,
                fallbackTitle,
                onWatchLaterClick,
                onDownloadVideo,
            ) {
                resolveDynamicArchiveVideoMenuConfig(
                    archive = archive,
                    author = author,
                    fallbackTitle = fallbackTitle,
                    onWatchLaterClick = onWatchLaterClick,
                    onDownloadVideo = onDownloadVideo,
                )
            }
            VideoCardLarge(
                archive = archive,
                sourceIdentity = playableBvid ?: archive.bvid,
                publishTs = author?.pub_ts ?: 0L,
                onClick = { playableBvid?.let(onVideoClick) },
                menuConfig = videoMenuConfig,
            )
            Spacer(modifier = Modifier.height(AppSpacingTokens.Small))
        }

        content?.major?.pgc?.let { pgc ->
            val bangumiTarget = resolveArchiveBangumiTarget(pgc)
            VideoCardLarge(
                archive = pgc,
                sourceIdentity = bangumiTarget?.let { "bangumi_${it.seasonId}" } ?: pgc.bvid,
                publishTs = author?.pub_ts ?: 0L,
                cornerBadgeText = stringResource(R.string.w11_bangumi),
                onClick = { bangumiTarget?.let { onBangumiClick(it.seasonId, it.epId) } }
            )
            Spacer(modifier = Modifier.height(AppSpacingTokens.Small))
        }

        // 原图片（与主卡一致：列表预览最多 9 张，避免拼大图被裁成 2×2）
        content?.major?.draw?.let { draw ->
            DrawGridV2(
                items = draw.items,
                gifImageLoader = gifImageLoader,
                maxDisplayImages = resolveDynamicOpusPreviewImageLimit(isDetail = false),
                onImagePreviewClick = { index, anchor ->
                    val state = resolveForwardedDrawPreviewState(draw, index) ?: return@DrawGridV2
                    previewState = state
                    previewSourceAnchor = anchor
                }
            )
            Spacer(modifier = Modifier.height(AppSpacingTokens.Small))
        }

        //  [新增] 原 Opus 图文动态（正文已在上方 preferredDesc 渲染，这里只补图）
        content?.major?.opus?.let { opus ->
            // 显示图片
            if (opus.pics.isNotEmpty()) {
                val drawItems = opus.pics.map { pic ->
                    com.android.purebilibili.data.model.response.DrawItem(
                        src = pic.url,
                        width = pic.width,
                        height = pic.height,
                        live_url = pic.live_url
                    )
                }
                DrawGridV2(
                    items = drawItems,
                    gifImageLoader = gifImageLoader,
                    maxDisplayImages = resolveDynamicOpusPreviewImageLimit(isDetail = false),
                    onImagePreviewClick = { index, anchor ->
                        val state = resolveForwardedOpusPreviewState(opus, index) ?: return@DrawGridV2
                        previewState = state
                        previewSourceAnchor = anchor
                    }
                )
                Spacer(modifier = Modifier.height(AppSpacingTokens.Small))
            }
        }

        content?.major?.ugc_season?.let { season ->
            val seasonArchive = resolveUgcSeasonArchiveFallback(season)
            val playableBvid = resolveUgcSeasonPlayableBvid(season)
            if (seasonArchive != null) {
                val fallbackTitle = stringResource(R.string.w11_dynamic_video_fallback)
                val seasonMenuConfig = remember(
                    season,
                    seasonArchive,
                    author,
                    fallbackTitle,
                    onWatchLaterClick,
                    onDownloadVideo,
                ) {
                    resolveDynamicUgcSeasonVideoMenuConfig(
                        season = season,
                        seasonArchive = seasonArchive,
                        author = author,
                        fallbackTitle = fallbackTitle,
                        onWatchLaterClick = onWatchLaterClick,
                        onDownloadVideo = onDownloadVideo,
                    )
                }
                VideoCardLarge(
                    archive = seasonArchive,
                    sourceIdentity = playableBvid ?: seasonArchive.bvid,
                    publishTs = author?.pub_ts ?: 0L,
                    isCollection = true,
                    collectionTitle = season.title,
                    onClick = { playableBvid?.let(onVideoClick) },
                    menuConfig = seasonMenuConfig,
                )
            }
        }

        content?.major?.live_rcmd?.let { liveRcmd ->
            LiveCard(
                liveRcmd = liveRcmd,
                modifier = Modifier.fillMaxWidth(),
                onLiveClick = { roomId, title, uname ->
                    onLiveClick?.invoke(roomId, title, uname)
                }
            )
            Spacer(modifier = Modifier.height(AppSpacingTokens.Small))
        }

        content?.major?.live?.let { live ->
            LiveMajorCard(
                live = live,
                modifier = Modifier.fillMaxWidth(),
                onLiveClick = { roomId, title, uname ->
                    onLiveClick?.invoke(roomId, title, uname)
                }
            )
            Spacer(modifier = Modifier.height(AppSpacingTokens.Small))
        }

        content?.major?.subscription_new?.live_rcmd?.let { liveRcmd ->
            LiveCard(
                liveRcmd = liveRcmd,
                modifier = Modifier.fillMaxWidth(),
                onLiveClick = { roomId, title, uname ->
                    onLiveClick?.invoke(roomId, title, uname)
                }
            )
            Spacer(modifier = Modifier.height(AppSpacingTokens.Small))
        }

        val hasForwardedVisibleContent = shouldRenderDynamicRichText(bodyDescForForwarded) ||
            forwardedTitle != null ||
            content?.major?.archive != null ||
            content?.major?.pgc != null ||
            content?.major?.draw?.items?.isNotEmpty() == true ||
            content?.major?.opus?.pics?.isNotEmpty() == true ||
            content?.major?.ugc_season != null ||
            content?.major?.live != null ||
            content?.major?.live_rcmd != null ||
            content?.major?.subscription_new?.live_rcmd != null

        resolveDynamicMajorCard(
            major = content?.major?.takeUnless { it.none != null },
            darkTheme = com.android.purebilibili.core.ui.isAppInDarkTheme(),
            isOnlyFans = orig.basic?.is_only_fans == true,
            hasVisibleBodyContent = hasForwardedVisibleContent,
        )?.let { majorCard ->
            val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current
            DynamicNativeLinkCard(
                title = majorCard.title,
                subtitle = majorCard.subtitle,
                cover = majorCard.cover,
                kindLabel = majorCard.kindLabel,
                actionLabel = majorCard.actionLabel,
                enabled = majorCard.enabled && majorCard.jumpUrl.isNotBlank(),
                onClick = {
                    val target = majorCard.jumpUrl.trim()
                    if (target.isNotEmpty()) {
                        val normalized = if (target.startsWith("//")) "https:$target" else target
                        runCatching { uriHandler.openUri(normalized) }
                    }
                },
            )
            Spacer(modifier = Modifier.height(AppSpacingTokens.Small))
        }
    }

    previewState?.let { state ->
        ImagePreviewDialog(
            livePhotoVideos = buildMap {
                content?.major?.opus?.pics.orEmpty().forEach { pic ->
                    normalizeLivePhotoVideoUrl(pic.live_url)?.let { liveUrl ->
                        put(pic.url, liveUrl)
                        put(normalizeImageUrl(pic.url), liveUrl)
                    }
                }
                content?.major?.draw?.items.orEmpty().forEach { pic ->
                    normalizeLivePhotoVideoUrl(pic.live_url)?.let { liveUrl ->
                        put(pic.src, liveUrl)
                        put(normalizeImageUrl(pic.src), liveUrl)
                    }
                }
            },
            images = state.images,
            initialIndex = state.initialIndex,
            sourceRect = previewSourceAnchor?.rect,
            sourceRects = previewSourceAnchor?.galleryRects.orEmpty(),
            sourceKey = previewSourceAnchor?.sourceKey,
            sourceCornerRadiusDp = previewSourceAnchor?.cornerRadiusDp
                ?: resolveDrawGridCornerRadiusDp().toFloat(),
            textContent = previewTextContent,
            defaultTextVisible = defaultPreviewTextVisible,
            onDismiss = {
                previewState = null
                previewSourceAnchor = null
            }
        )
    }
}
