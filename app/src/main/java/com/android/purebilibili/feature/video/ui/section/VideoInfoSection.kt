// File: feature/video/ui/section/VideoInfoSection.kt
package com.android.purebilibili.feature.video.ui.section

import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R
import com.android.purebilibili.core.ui.components.rememberContentImageDimFilter
import com.android.purebilibili.core.ui.components.rememberFollowActionWithConfirmation
import com.android.purebilibili.core.ui.AppContentColors

import coil3.request.crossfade
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.motion.folmeExpandEnterTransition
import com.android.purebilibili.core.ui.motion.folmeExpandExitTransition
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.VideoOnlineCountLabel

import androidx.compose.animation.Crossfade
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import com.android.purebilibili.core.ui.components.appHorizontalScroll as horizontalScroll
import androidx.compose.foundation.layout.*
import com.android.purebilibili.core.ui.components.AppLazyColumn as LazyColumn
import com.android.purebilibili.core.ui.components.AppLazyRow as LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.selection.DisableSelection
import com.android.purebilibili.navigation3.BiliPaiNavKey
import com.android.purebilibili.navigation3.rememberSystemWindowNavigationControl
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ParagraphStyle
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.offset
import androidx.compose.ui.unit.sp
import coil3.request.ImageRequest
//  已改用 AppContentColors.accent()
import com.android.purebilibili.core.util.FormatUtils
import com.android.purebilibili.data.repository.VideoRepository
import com.android.purebilibili.data.model.response.UgcSeason
import com.android.purebilibili.data.model.response.VideoStaff
import com.android.purebilibili.data.model.response.ViewInfo
import com.android.purebilibili.data.model.response.VideoTag
import com.android.purebilibili.core.ui.common.TextSelectionPolicy
import com.android.purebilibili.core.ui.common.copyOnLongPress
import com.android.purebilibili.feature.video.ui.components.VideoCardSkeleton
import com.android.purebilibili.core.ui.common.AppSelectionContainer as SelectionContainer
import androidx.compose.ui.draw.rotate
import com.android.purebilibili.core.ui.common.copyOnClick
import com.android.purebilibili.core.ui.UserAvatarCornerMarkBadge
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.resolveUserAvatarCornerMark
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.resolveUpNameColor
import com.android.purebilibili.core.ui.components.UserUpBadge
import com.android.purebilibili.core.theme.AppUiStyle
import com.android.purebilibili.core.theme.LocalAppUiStyle
import com.android.purebilibili.core.ui.transition.LocalVideoSharedTransitionSpeedSettings
import com.android.purebilibili.core.ui.transition.resolveVideoMetadataSharedTransitionMotionSpec
import com.android.purebilibili.core.ui.transition.shouldEnableVideoCoverSharedTransition
import com.android.purebilibili.core.ui.transition.shouldEnableVideoMetadataSharedTransition
import com.android.purebilibili.core.ui.transition.shouldUseVideoCardShellSharedBounds
import com.android.purebilibili.core.ui.transition.videoMetadataSharedElementBoundsTransformSpec
import com.android.purebilibili.data.model.response.BgmInfo
import com.android.purebilibili.data.model.response.AiSummaryData
import com.android.purebilibili.data.model.response.Owner
import com.android.purebilibili.data.model.response.Stat
import com.android.purebilibili.data.model.response.VideoItem
import com.android.purebilibili.feature.video.screen.buildVideoNavigationOptions
import com.android.purebilibili.feature.video.ui.FollowButtonTone
import com.android.purebilibili.feature.video.ui.FollowTextTone
import com.android.purebilibili.feature.video.ui.feedback.followActionAnchor
import com.android.purebilibili.feature.video.ui.resolveVideoFollowVisualPolicy
import com.android.purebilibili.feature.home.components.cards.ElegantVideoCard
import com.android.purebilibili.feature.home.resolveHomeFeedCardLayout
import com.android.purebilibili.core.store.HomeFeedCardStyle
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.feature.video.ui.components.SkeletonBox
import com.android.purebilibili.feature.video.ui.VideoDetailShapes
import com.android.purebilibili.core.ui.LocalComponentMotionEnabled
import com.android.purebilibili.core.ui.motion.continuityTween
import com.android.purebilibili.core.ui.motion.rememberSystemReduceMotion
import com.android.purebilibili.feature.video.screen.VIDEO_DETAIL_ENTRY_REVEAL_DURATION_MS
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.feature.web.PublicWebLinkText

private val useMiuixSpring: Boolean
    @Composable get() = com.android.purebilibili.core.theme.LocalAppUiStyle.current ==
        com.android.purebilibili.core.theme.AppUiStyle.MIUIX

internal const val VIDEO_DESCRIPTION_URL_TAG = "VIDEO_DESCRIPTION_URL"
private val VIDEO_DESCRIPTION_URL_PATTERN =
    """((https?|ftp|file)://[-a-zA-Z0-9+&@#/%?=~_|!:,.;]*[-a-zA-Z0-9+&@#/%=~_|])""".toRegex()
private val VIDEO_DESCRIPTION_INLINE_BVID_PATTERN =
    Regex("""(?<![A-Za-z0-9])BV[a-zA-Z0-9]{10}(?![A-Za-z0-9])""", RegexOption.IGNORE_CASE)
private val VIDEO_DESCRIPTION_TOPIC_PATTERN =
    Regex("""#[^#\s，。,.!?！？；;:：、]+#?""")
private val VIDEO_DESCRIPTION_MENTION_PATTERN =
    Regex("""@[^\s@,，。:：;；!！?？/\\]{1,32}""")

internal fun buildVideoDescriptionAnnotatedString(
    desc: String,
    urlColor: Color,
    linkListener: androidx.compose.ui.text.LinkInteractionListener? = null
): AnnotatedString = buildVideoDescriptionAnnotatedString(
    desc = desc,
    descV2 = emptyList(),
    urlColor = urlColor,
    linkListener = linkListener
)

/**
 * 构建简介富文本。descV2 非空时按分段渲染:type=2 的 @提及带 biz_id,
 * 点击直达 space.bilibili.com/{mid};纯文本回退时 @xxx 高亮并跳用户搜索。
 */
internal fun buildVideoDescriptionAnnotatedString(
    desc: String,
    descV2: List<com.android.purebilibili.data.model.response.VideoDescSegment>,
    urlColor: Color,
    linkListener: androidx.compose.ui.text.LinkInteractionListener? = null
): AnnotatedString {
    if (descV2.isEmpty()) {
        return buildRawDescriptionAnnotatedString(desc, urlColor, linkListener)
    }
    return buildAnnotatedString {
        descV2.forEach { segment ->
            if (segment.type == 2 && segment.bizId > 0 && segment.rawText.isNotBlank()) {
                withLink(
                    androidx.compose.ui.text.LinkAnnotation.Clickable(
                        tag = "https://space.bilibili.com/${segment.bizId}",
                        styles = null,
                        linkInteractionListener = linkListener,
                    )
                ) {
                    withStyle(SpanStyle(color = urlColor, textDecoration = TextDecoration.Underline)) {
                        append("@${segment.rawText}")
                    }
                }
            } else {
                append(buildRawDescriptionAnnotatedString(segment.rawText, urlColor, linkListener))
            }
        }
    }
}

private fun buildRawDescriptionAnnotatedString(
    desc: String,
    urlColor: Color,
    linkListener: androidx.compose.ui.text.LinkInteractionListener?
): AnnotatedString {
    data class LinkMatch(
        val range: IntRange,
        val annotation: String,
        val displayText: String,
        val priority: Int,
        val underline: Boolean = true
    )

    val matches = mutableListOf<LinkMatch>()
    VIDEO_DESCRIPTION_URL_PATTERN.findAll(desc).forEach { match ->
        matches += LinkMatch(
            range = match.range,
            annotation = match.value,
            displayText = match.value,
            priority = 0
        )
    }
    VIDEO_DESCRIPTION_INLINE_BVID_PATTERN.findAll(desc).forEach { match ->
        val overlapsUrl = matches.any { existing ->
            match.range.first <= existing.range.last && match.range.last >= existing.range.first
        }
        if (!overlapsUrl) {
            matches += LinkMatch(
                range = match.range,
                annotation = "https://www.bilibili.com/video/${match.value}",
                displayText = match.value,
                priority = 1
            )
        }
    }
    VIDEO_DESCRIPTION_TOPIC_PATTERN.findAll(desc).forEach { match ->
        val overlapsUrl = matches.any { existing ->
            match.range.first <= existing.range.last && match.range.last >= existing.range.first
        }
        if (!overlapsUrl) {
            val topic = match.value.removePrefix("#").removeSuffix("#").trim()
            if (topic.isNotEmpty()) {
                val encoded = java.net.URLEncoder.encode(topic, java.nio.charset.StandardCharsets.UTF_8.name())
                matches += LinkMatch(
                    range = match.range,
                    annotation = "bilibili://search?keyword=$encoded",
                    displayText = match.value,
                    priority = 2,
                    underline = false
                )
            }
        }
    }
    VIDEO_DESCRIPTION_MENTION_PATTERN.findAll(desc).forEach { match ->
        val overlapsUrl = matches.any { existing ->
            match.range.first <= existing.range.last && match.range.last >= existing.range.first
        }
        if (!overlapsUrl) {
            val mention = match.value.removePrefix("@").trim()
            if (mention.isNotEmpty()) {
                val encoded = java.net.URLEncoder.encode(mention, java.nio.charset.StandardCharsets.UTF_8.name())
                matches += LinkMatch(
                    range = match.range,
                    // desc_v2 缺失时拿不到 mid,回退到站内用户搜索页。
                    annotation = "https://search.bilibili.com/upuser?keyword=$encoded",
                    displayText = match.value,
                    priority = 2
                )
            }
        }
    }
    matches.sortWith(compareBy<LinkMatch> { it.range.first }.thenBy { it.priority })

    return buildAnnotatedString {
        var lastIndex = 0
        matches.forEach { match ->
            if (lastIndex < match.range.first) {
                append(desc.substring(lastIndex, match.range.first))
            }
            withLink(
                androidx.compose.ui.text.LinkAnnotation.Clickable(
                    tag = match.annotation,
                    styles = null,
                    linkInteractionListener = linkListener,
                )
            ) {
                withStyle(
                    SpanStyle(
                        color = urlColor,
                        textDecoration = if (match.underline) TextDecoration.Underline else TextDecoration.None
                    )
                ) {
                    append(match.displayText)
                }
            }
            lastIndex = match.range.last + 1
        }
        if (lastIndex < desc.length) {
            append(desc.substring(lastIndex))
        }
    }
}

/**
 * Video Info Section Components
 *
 * Contains components for displaying video information:
 * - VideoTitleSection: Video title with expand/collapse
 * - VideoTitleWithDesc: Title + stats + description
 * - UpInfoSection: UP owner info with follow button
 * - DescriptionSection: Video description
 *
 * Requirement Reference: AC3.1 - Video info components in dedicated file
 */

internal fun resolveVideoInfoInitialExpandedState(
    hasDescription: Boolean,
    hasTags: Boolean,
    defaultExpanded: Boolean = false
): Boolean = defaultExpanded && (hasDescription || hasTags)

/**
 * Video Title Section (Bilibili official style: compact layout)
 */
@Composable
fun VideoTitleSection(
    info: ViewInfo,
    animateLayout: Boolean = true,
    onUpClick: (Long) -> Unit = {}
) {
    val lfmtContext = androidx.compose.ui.platform.LocalContext.current
    var expanded by remember { mutableStateOf(false) }
    val lfmtSecCtx1 = androidx.compose.ui.platform.LocalContext.current
    val publishTimeRowText = remember(lfmtSecCtx1, info.pubdate, info.tname, info.title) {
        resolvePublishTimeRowText(
            pubdate = info.pubdate,
            partitionName = info.tname,
            title = info.title,
            context = lfmtSecCtx1,
        ) { ts, now -> com.android.purebilibili.core.util.LocalizedFormatUtils.formatPublishTime(lfmtSecCtx1, ts, now) }
    }
    val emphasizePublishTime = remember(info.tname, info.title) {
        shouldEmphasizePrecisePublishTime(
            partitionName = info.tname,
            title = info.title
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 16.dp, vertical = 4.dp)
    ) {
        // Title row (expandable)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            SelectionContainer(
                modifier = Modifier
                    .weight(1f)
                    .then(if (animateLayout) Modifier.animateContentSize() else Modifier)
            ) {
                AppText(
                    text = info.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = if (expanded) Int.MAX_VALUE else 1,
                    overflow = TextOverflow.Ellipsis,
                    color = AppContentColors.primaryText(),
                    modifier = Modifier,
                    tapToCopyEnabled = false,
                )
            }
            Spacer(Modifier.width(4.dp))
            com.android.purebilibili.core.ui.components.AppIconButton(
                onClick = { expanded = !expanded },
                modifier = Modifier.size(40.dp),
            ) {
                AppIcon(
                    imageVector = if (expanded) Icons.Outlined.KeyboardArrowUp else Icons.Outlined.KeyboardArrowDown,
                    contentDescription = stringResource(if (expanded) R.string.vp_info_collapse_title else R.string.vp_info_expand_title),
                    tint = AppContentColors.secondaryText(),
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        Spacer(Modifier.height(2.dp))

        // Stats row (views, danmaku)
        AppText(
            text = "${com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(lfmtContext, info.stat.view.toLong())}  \u2022  ${com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(lfmtContext, info.stat.danmaku.toLong())}\u5f39\u5e55",
            style = MaterialTheme.typography.bodySmall,
            color = AppContentColors.secondaryText(),
            maxLines = 1
        )

        if (publishTimeRowText.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            if (emphasizePublishTime) {
                AppSurface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.78f),
                    shape = com.android.purebilibili.core.ui.AppShapes.container(
                        com.android.purebilibili.core.ui.ContainerLevel.Field
                    )
                ) {
                    AppText(
                        text = publishTimeRowText,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                        color = AppContentColors.secondaryText(),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            } else {
                AppText(
                    text = publishTimeRowText,
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText(),
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * Video Title with Description (Official layout: title + stats + description)
 *  Description and tags hidden by default, shown on expand
 */


/**
 * PiliPlus 风格的标题前缀徽标：盾牌+播放角标图标 + 类别文案（如“赞助/恰饭”）。
 */
@Composable
fun VideoDetailSponsorLabelChip(
    label: String,
    modifier: Modifier = Modifier,
    maxLines: Int = 1,
) {
    AppSurface(
        modifier = modifier,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(4.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                AppIcon(
                    imageVector = Icons.Outlined.Shield,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp)
                )
                AppIcon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(9.dp)
                )
            }
            AppText(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                lineHeight = MaterialTheme.typography.labelSmall.fontSize,
                maxLines = maxLines
            )
        }
    }
}

@Composable
private fun VideoTitleWithInlineSponsor(
    title: String,
    label: String,
    maxLines: Int,
    modifier: Modifier = Modifier,
) {
    val titleStyle = MaterialTheme.typography.titleMedium
    val titleColor = AppContentColors.primaryText()
    SubcomposeLayout(modifier) { constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val badge = subcompose("badge") {
            DisableSelection {
                VideoDetailSponsorLabelChip(label, modifier = Modifier.padding(top = 2.dp))
            }
        }.single().measure(loose)
        val inlineIndent = badge.width + 6.dp.roundToPx()
        // 预留至少约三个全宽字的空间，窄窗口和大字号下将徽标放到标题上方。
        val inline = title.isNotEmpty() && constraints.maxWidth - inlineIndent >= titleStyle.fontSize.toPx() * 3
        val titleTop = if (inline) 0 else badge.height
        val titleText = buildAnnotatedString {
            append(title)
            if (inline) {
                val firstParagraphEnd = title.indexOf('\n').let { if (it < 0) title.length else it + 1 }
                addStyle(
                    ParagraphStyle(
                        textIndent = TextIndent(firstLine = inlineIndent.toDp().toSp()),
                        textDirection = if (layoutDirection == LayoutDirection.Rtl) TextDirection.Rtl else TextDirection.Ltr,
                    ),
                    start = 0,
                    end = firstParagraphEnd,
                )
            }
        }
        val heading = subcompose("title") {
            AppText(
                text = titleText,
                style = titleStyle,
                fontWeight = FontWeight.SemiBold,
                maxLines = maxLines,
                overflow = TextOverflow.Ellipsis,
                color = titleColor,
                tapToCopyEnabled = false,
            )
        }.single().measure(loose.offset(vertical = -titleTop))
        layout(
            width = constraints.constrainWidth(maxOf(badge.width, heading.width)),
            height = constraints.constrainHeight(maxOf(badge.height, titleTop + heading.height)),
        ) {
            heading.placeRelative(0, titleTop)
            badge.placeRelative(0, 0)
        }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.animation.ExperimentalSharedTransitionApi::class)
@Composable
fun VideoTitleWithDesc(
    info: ViewInfo,
    videoTags: List<VideoTag> = emptyList(),  //  视频标签
    bgmList: List<BgmInfo> = emptyList(),
    onlineCount: String = "",
    showOnlineCount: Boolean = false,
    transitionEnabled: Boolean = false,  // 🔗 共享元素过渡开关
    isQuickReturnLimitedForSharedElements: Boolean = false,
    sourceRouteForSharedElement: String? = null,
    animateLayout: Boolean = true,
    onDescriptionUrlClick: ((String) -> Unit)? = null,
    onBgmClick: (BgmInfo) -> Unit = {},
    onTagClick: (String) -> Unit = {},
    // PiliPlus 式标题前缀徽标（赞助/恰饭等），空串不展示
    sponsorLabel: String = "",
    showDescriptionAndTags: Boolean = true,
    expandedOverride: Boolean? = null,
    onExpandedChange: ((Boolean) -> Unit)? = null,
    // 信息行末尾的紧凑入口插槽（AI 总结 / 视频笔记图标）
    trailingStatsContent: (@Composable () -> Unit)? = null,
) {
    val lfmtContext = androidx.compose.ui.platform.LocalContext.current
    val context = LocalContext.current
    val isMaterial3 = LocalAppUiStyle.current == AppUiStyle.MATERIAL3
    val horizontalPadding = if (isMaterial3) 16.dp else 12.dp
    val defaultExpanded by remember(context) {
        com.android.purebilibili.core.store.SettingsManager.getVideoInfoDefaultExpanded(context)
    }.collectAsStateWithLifecycle(initialValue = false)
    val argueMsgShown by com.android.purebilibili.core.store.SettingsManager
        .getVideoArgueMsgShown(context)
        .collectAsStateWithLifecycle(initialValue = true)
    val showDetailBgm by remember(context) {
        com.android.purebilibili.core.store.SettingsManager.getVideoDetailBgmVisible(context)
    }.collectAsStateWithLifecycle(initialValue = false)
    // 简介滚出列表视口再回来时，仍使用当前视频的手动选择。
    val localExpansion = key(info.bvid) { rememberSaveable { mutableStateOf<Boolean?>(null) } }
    val expanded = expandedOverride
        ?: localExpansion.value
        ?: resolveVideoInfoInitialExpandedState(
            hasDescription = info.desc.isNotBlank(),
            hasTags = videoTags.isNotEmpty(),
            defaultExpanded = defaultExpanded
        )
    // 展开目标改变时才读取滚动动画预算，避免滚动中途替换尺寸动画。
    val animateExpansion = remember(info.bvid, expanded) { animateLayout }
    val toggleExpanded: () -> Unit = {
        val next = !expanded
        if (expandedOverride == null) localExpansion.value = next
        onExpandedChange?.invoke(next)
    }
    val lfmtSecCtx2 = androidx.compose.ui.platform.LocalContext.current
    val publishTimeRowText = remember(lfmtSecCtx2, info.pubdate, info.tname, info.title) {
        resolvePublishTimeRowText(
            pubdate = info.pubdate,
            partitionName = info.tname,
            title = info.title,
            context = lfmtSecCtx2,
        ) { ts, now -> com.android.purebilibili.core.util.LocalizedFormatUtils.formatPublishTime(lfmtSecCtx2, ts, now) }
    }
    val emphasizePublishTime = remember(info.tname, info.title) {
        shouldEmphasizePrecisePublishTime(
            partitionName = info.tname,
            title = info.title
        )
    }
    // PiliPlus 同款：信息行直接展示完整 yyyy-MM-dd HH:mm
    val fullPublishTimeText = remember(info.pubdate) {
        FormatUtils.formatPrecisePublishTime(timestampSeconds = info.pubdate)
    }
    val onlineCountText = remember(showOnlineCount, onlineCount) {
        resolveVideoDetailOnlineCountText(
            showOnlineCount = showOnlineCount,
            onlineCount = onlineCount
        )
    }
    val videoBadges = remember(lfmtSecCtx2, info.isUpowerExclusive, info.isUpowerPreview, info.isCooperation) {
        resolveVideoDetailBadges(info, context = lfmtSecCtx2)
    }

    //  尝试获取共享元素作用域
    val sharedTransitionScope = com.android.purebilibili.core.ui.LocalSharedTransitionScope.current
    val animatedVisibilityScope = com.android.purebilibili.core.ui.LocalAnimatedVisibilityScope.current
    val coverSharedEnabled = shouldEnableVideoCoverSharedTransition(
        transitionEnabled = transitionEnabled,
        hasSharedTransitionScope = sharedTransitionScope != null,
        hasAnimatedVisibilityScope = animatedVisibilityScope != null
    )
    val useCardContainerSharedBounds = shouldUseVideoCardShellSharedBounds(
        sourceRoute = sourceRouteForSharedElement,
        transitionEnabled = coverSharedEnabled
    )
    val metadataSharedEnabled = shouldEnableVideoMetadataSharedTransition(
        coverSharedEnabled = coverSharedEnabled,
        isQuickReturnLimited = isQuickReturnLimitedForSharedElements,
        useCardContainerSharedBounds = useCardContainerSharedBounds
    )
    val sharedTransitionSpeedSettings = LocalVideoSharedTransitionSpeedSettings.current
    val metadataSharedTransitionMotionSpec = remember(
        metadataSharedEnabled,
        sharedTransitionSpeedSettings
    ) {
        resolveVideoMetadataSharedTransitionMotionSpec(
            transitionEnabled = metadataSharedEnabled,
            speedSettings = sharedTransitionSpeedSettings
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = horizontalPadding, vertical = if (isMaterial3) 4.dp else 3.dp)
    ) {
        val stackSponsorLabel = sponsorLabel.isNotBlank() && shouldStackSponsorLabelAboveTitle(sponsorLabel)
        if (stackSponsorLabel) {
            // 长徽标独立成行，背景随内容收缩；窄窗口仍受父级宽度约束并允许换行。
            VideoDetailSponsorLabelChip(
                label = sponsorLabel,
                maxLines = 2,
            )
        }
        // Tap the full title row, including its spacing; long-press selection stays available.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    onClickLabel = stringResource(if (expanded) R.string.vp_info_collapse_desc else R.string.vp_info_expand_desc),
                    onClick = toggleExpanded,
                )
                .padding(bottom = if (isMaterial3) 4.dp else 3.dp),
            verticalAlignment = Alignment.Top
        ) {
            //  共享元素过渡 - 标题
            var titleModifier = if (animateExpansion) Modifier.animateContentSize() else Modifier

            //  注意：使用 ExperimentalSharedTransitionApi 注解需要上下文
            if (metadataSharedEnabled) {
                with(requireNotNull(sharedTransitionScope)) {
                     titleModifier = titleModifier.sharedBounds(
                        sharedContentState = rememberSharedContentState(
                            key = com.android.purebilibili.core.ui.transition.videoTitleSharedElementKey(
                                info.bvid,
                                sourceRoute = sourceRouteForSharedElement
                            )
                        ),
                        animatedVisibilityScope = requireNotNull(animatedVisibilityScope),
                        boundsTransform = { initialBounds, targetBounds ->
                            videoMetadataSharedElementBoundsTransformSpec(
                                motion = metadataSharedTransitionMotionSpec,
                                initialBounds = initialBounds,
                                targetBounds = targetBounds
                            )
                        }
                    )
                }
            }

            SelectionContainer(modifier = Modifier.weight(1f)) {
                val titleMaxLines = if (expanded) Int.MAX_VALUE else 2
                if (sponsorLabel.isNotBlank() && !stackSponsorLabel) {
                    VideoTitleWithInlineSponsor(
                        title = info.title,
                        label = sponsorLabel,
                        maxLines = titleMaxLines,
                        modifier = titleModifier,
                    )
                } else {
                    AppText(
                        text = info.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = titleMaxLines,
                        overflow = TextOverflow.Ellipsis,
                        color = AppContentColors.primaryText(),
                        modifier = titleModifier,
                        tapToCopyEnabled = false,
                    )
                }
            }
        }

        // 视频荣誉徽标(全站排行榜/每周必看/入站必刷/热门):可点击跳转对应榜单页
        val honorChips = info.honorReply?.honor.orEmpty().mapNotNull { honor ->
            resolveVideoHonorChipText(
                type = honor.type,
                honorName = honor.honorName,
                descContent = honor.desc?.content,
                weeklyRecommendNum = honor.weeklyRecommendNum,
                context = lfmtSecCtx2,
            )?.let { text ->
                val jumpUrl = resolveVideoHonorJumpUrl(
                    type = honor.type,
                    honorUrl = honor.honorUrl,
                    weeklyRecommendNum = honor.weeklyRecommendNum,
                    honorText = "${honor.honorName} ${honor.desc?.content.orEmpty()}"
                ) ?: return@mapNotNull null
                Triple(honor, text, jumpUrl)
            }
        }

        val argueMsg = info.argueInfo?.argueMsg.orEmpty()
        val noReprint = info.rights.noReprint == 1
        // 各材质及展开状态共用：无标签时声明紧跟统计文字，不被右侧工具按钮撑开。
        val inlineDeclarations = argueMsgShown && (argueMsg.isNotBlank() || noReprint) &&
            videoBadges.isEmpty() && honorChips.isEmpty()

        // 各材质共用：在线人数紧跟发布时间，作为同一组参与流式测量；紧凑字号与间距让常规手机宽度下尽量单行完整展示。
        // AI/笔记独立占据统计区右侧，不能覆盖文字；极窄窗口或大字号下仍可将时间与人数整组换行。
        val statsTextStyle = MaterialTheme.typography.labelSmall
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable(
                        onClickLabel = stringResource(if (expanded) R.string.vp_info_collapse_desc else R.string.vp_info_expand_desc),
                        onClick = toggleExpanded,
                    ),
            ) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    // Stats Row split for shared element transitions
                    Row(
                        modifier = Modifier.align(Alignment.CenterVertically),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // Views
                        var viewsModifier = Modifier.wrapContentSize()
                        if (metadataSharedEnabled) {
                            with(requireNotNull(sharedTransitionScope)) {
                                viewsModifier = viewsModifier.sharedBounds(
                                    sharedContentState = rememberSharedContentState(
                                        key = com.android.purebilibili.core.ui.transition.videoViewsSharedElementKey(
                                            info.bvid,
                                            sourceRoute = sourceRouteForSharedElement
                                        )
                                    ),
                                    animatedVisibilityScope = requireNotNull(animatedVisibilityScope),
                                    boundsTransform = { initialBounds, targetBounds ->
                                        videoMetadataSharedElementBoundsTransformSpec(
                                            motion = metadataSharedTransitionMotionSpec,
                                            initialBounds = initialBounds,
                                            targetBounds = targetBounds
                                        )
                                    }
                                )
                            }
                        }
                        if (!com.android.purebilibili.core.ui.LocalAppThemeConfig.current.focusViewingHideStatsEnabled) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = viewsModifier) {
                            AppIcon(
                                imageVector = Icons.Outlined.PlayCircleOutline,
                                contentDescription = null,
                                tint = AppContentColors.secondaryText(),
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(Modifier.width(2.dp))
                            AppText(
                                text = com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(lfmtContext, info.stat.view.toLong()),
                                style = statsTextStyle,
                                color = AppContentColors.secondaryText()
                            )
                        }

                        Spacer(Modifier.width(6.dp))

                        // Danmaku
                        var danmakuModifier = Modifier.wrapContentSize()
                        if (metadataSharedEnabled) {
                            with(requireNotNull(sharedTransitionScope)) {
                                danmakuModifier = danmakuModifier.sharedBounds(
                                    sharedContentState = rememberSharedContentState(
                                        key = com.android.purebilibili.core.ui.transition.videoDanmakuSharedElementKey(
                                            info.bvid,
                                            sourceRoute = sourceRouteForSharedElement
                                        )
                                    ),
                                    animatedVisibilityScope = requireNotNull(animatedVisibilityScope),
                                    boundsTransform = { initialBounds, targetBounds ->
                                        videoMetadataSharedElementBoundsTransformSpec(
                                            motion = metadataSharedTransitionMotionSpec,
                                            initialBounds = initialBounds,
                                            targetBounds = targetBounds
                                        )
                                    }
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = danmakuModifier) {
                            AppIcon(
                                imageVector = Icons.Outlined.Subtitles,
                                contentDescription = null,
                                tint = AppContentColors.secondaryText(),
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(Modifier.width(2.dp))
                            AppText(
                                text = com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(lfmtContext, info.stat.danmaku.toLong()),
                                style = statsTextStyle,
                                color = AppContentColors.secondaryText()
                            )
                        }
                        }

                    }
                    if (publishTimeRowText.isNotBlank() || showOnlineCount) {
                        Row(
                            modifier = Modifier.width(IntrinsicSize.Max),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (publishTimeRowText.isNotBlank()) {
                                Box(Modifier.weight(1f, fill = false)) {
                                    if (emphasizePublishTime) {
                                        AppSurface(
                                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.78f),
                                            shape = com.android.purebilibili.core.ui.AppShapes.container(
                                                com.android.purebilibili.core.ui.ContainerLevel.Field
                                            )
                                        ) {
                                            AppText(
                                                text = publishTimeRowText,
                                                style = statsTextStyle,
                                                fontWeight = FontWeight.Medium,
                                                color = AppContentColors.secondaryText(),
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    } else {
                                        AppText(
                                            text = fullPublishTimeText.ifBlank { publishTimeRowText },
                                            style = statsTextStyle,
                                            color = AppContentColors.secondaryText(),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                            if (showOnlineCount) {
                                VideoDetailOnlineCountSlot(onlineCountText, statsTextStyle)
                            }
                        }
                    }
                }
                if (inlineDeclarations) {
                    // 声明紧跟统计信息，各材质共用与独立声明区一致的行间距。
                    Spacer(Modifier.height(3.dp))
                    if (argueMsg.isNotBlank()) VideoArgueMsgRow(argueMsg = argueMsg)
                    if (argueMsg.isNotBlank() && noReprint) Spacer(Modifier.height(2.dp))
                    if (noReprint) VideoArgueMsgRow(argueMsg = stringResource(R.string.vp_info_no_reprint))
                }
            }
            if (trailingStatsContent != null) {
                Box { trailingStatsContent() }
            }
        }

        // 语义分层：1) 荣誉与属性徽标独立成流式行，避免被声明文字挤断换行；2) 声明区沉底弱化左对齐展示。
        if (honorChips.isNotEmpty() || videoBadges.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            androidx.compose.foundation.layout.FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                honorChips.forEach { (_, text, jumpUrl) ->
                    VideoHonorChip(
                        text = text,
                        onClick = { onDescriptionUrlClick?.invoke(jumpUrl) },
                    )
                }
                videoBadges.forEach { badge ->
                    VideoDetailBadgeChip(
                        text = badge,
                    )
                }
            }
        }
        val showDeclarationRows = !inlineDeclarations && argueMsgShown && (argueMsg.isNotBlank() || noReprint)
        if (showDeclarationRows) {
            Spacer(Modifier.height(5.dp))
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                if (argueMsg.isNotBlank()) {
                    VideoArgueMsgRow(argueMsg = argueMsg)
                }
                if (noReprint) {
                    VideoArgueMsgRow(argueMsg = stringResource(R.string.vp_info_no_reprint))
                }
            }
        }

        VideoDetailBgmSlot(
            bvid = info.bvid,
            cid = info.cid,
            songs = bgmList,
            enabled = showDetailBgm,
            layoutIdle = animateLayout,
            onBgmClick = onBgmClick,
        )

        if (showDescriptionAndTags) {
            VideoDescriptionAndTags(
                info = info,
                videoTags = videoTags,
                expanded = expanded,
                animateLayout = animateLayout,
                onDescriptionUrlClick = onDescriptionUrlClick,
                onBgmClick = onBgmClick,
                onTagClick = onTagClick,
            )
        }
    }
}

/** Shared rich description and tags; large-screen info panes also show a compact preview. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun VideoDescriptionAndTags(
    info: ViewInfo,
    videoTags: List<VideoTag>,
    expanded: Boolean,
    modifier: Modifier = Modifier,
    showCollapsedPreview: Boolean = false,
    animateLayout: Boolean = true,
    onDescriptionUrlClick: ((String) -> Unit)? = null,
    onBgmClick: (BgmInfo) -> Unit = {},
    onTagClick: (String) -> Unit = {},
) {
    val context = LocalContext.current
    val descriptionUrlHandler = key(info.bvid, info.cid) {
        rememberSponsorVideoLinkHandler(info, onDescriptionUrlClick)
    }
    val showDetailBgm by remember(context) {
        com.android.purebilibili.core.store.SettingsManager.getVideoDetailBgmVisible(context)
    }.collectAsStateWithLifecycle(initialValue = true)
    val visibleVideoTags = remember(videoTags, showDetailBgm) {
        filterVideoDetailTags(videoTags = videoTags, showBgm = showDetailBgm)
    }
    val showBvid = expanded && info.bvid.isNotBlank()
    val showDescription = (expanded || showCollapsedPreview) && info.desc.isNotBlank()
    val showTags = (expanded || showCollapsedPreview) && visibleVideoTags.isNotEmpty()
    // 只在内容目标改变时选动画，滚动预算变化不会打断已经开始的展开或收起。
    val animateBvid = remember(info.bvid, showBvid) { animateLayout }
    val animateDescription = remember(info.bvid, showDescription, expanded) { animateLayout }
    val animateTags = remember(info.bvid, showTags) { animateLayout }
    Column(modifier = modifier) {
        //  BV 号 - PiliPlus 同款：展开后独占一行，位于简介之前，点击复制
        androidx.compose.animation.AnimatedVisibility(
            visible = showBvid,
            enter = if (animateBvid) {
                folmeExpandEnterTransition(useMiuixSpring)
            } else {
                androidx.compose.animation.EnterTransition.None
            },
            exit = if (animateBvid) {
                folmeExpandExitTransition(useMiuixSpring)
            } else {
                androidx.compose.animation.ExitTransition.None
            }
        ) {
            AppText(
                text = info.bvid,
                style = MaterialTheme.typography.bodySmall,
                color = AppContentColors.secondaryText(),
                modifier = Modifier
                    .padding(top = 4.dp)
                    .copyOnClick(info.bvid, stringResource(R.string.vp_info_bvid_label))
            )
        }

        //  Description - 默认隐藏，展开后显示
        androidx.compose.animation.AnimatedVisibility(
            visible = showDescription,
            enter = if (animateDescription) {
                folmeExpandEnterTransition(useMiuixSpring)
            } else {
                androidx.compose.animation.EnterTransition.None
            },
            exit = if (animateDescription) {
                folmeExpandExitTransition(useMiuixSpring)
            } else {
                androidx.compose.animation.ExitTransition.None
            }
        ) {
            Column {
                Spacer(Modifier.height(4.dp))
                val descriptionUrlColor = AppContentColors.accent()
                val descriptionLinkListener = remember(descriptionUrlHandler) {
                    descriptionUrlHandler?.let { handler ->
                        androidx.compose.ui.text.LinkInteractionListener { link ->
                            handler((link as androidx.compose.ui.text.LinkAnnotation.Clickable).tag)
                        }
                    }
                }
                val descriptionText = remember(
                    info.desc,
                    info.descV2,
                    descriptionUrlColor,
                    descriptionLinkListener
                ) {
                    buildVideoDescriptionAnnotatedString(
                        desc = info.desc,
                        descV2 = info.descV2,
                        urlColor = descriptionUrlColor,
                        linkListener = descriptionLinkListener
                    )
                }
                val descriptionModifier = if (animateDescription) {
                    Modifier.animateContentSize()
                } else {
                    Modifier
                }
                // 原生链接分发：链接点击在 Text 内部处理，与划选（SelectionContainer）
                // 和外层手势不再竞争，恢复无条件划选容器。
                SelectionContainer {
                    PublicWebLinkText(
                        text = descriptionText,
                        enabled = expanded || !showCollapsedPreview,
                        resolveUrl = { it.tag },
                    ) { previewModifier, onPreviewTextLayout ->
                        AppText(
                            text = descriptionText,
                            maxLines = if (expanded || !showCollapsedPreview) Int.MAX_VALUE else 3,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodySmall,
                            color = AppContentColors.secondaryText(),
                            onTextLayout = onPreviewTextLayout,
                            modifier = descriptionModifier.then(previewModifier)
                        )
                    }
                }
            }
        }

        //  Tags - 默认隐藏，展开后显示
        androidx.compose.animation.AnimatedVisibility(
            visible = showTags,
            enter = if (animateTags) {
                folmeExpandEnterTransition(useMiuixSpring)
            } else {
                androidx.compose.animation.EnterTransition.None
            },
            exit = if (animateTags) {
                folmeExpandExitTransition(useMiuixSpring)
            } else {
                androidx.compose.animation.ExitTransition.None
            }
        ) {
            val videoTagSize by com.android.purebilibili.core.store.SettingsManager
                .getVideoTagSizePreset(context)
                .collectAsStateWithLifecycle(
                    initialValue = com.android.purebilibili.core.ui.components.AppTagChipSize.STANDARD
                )
            val tagMetrics = com.android.purebilibili.core.ui.components
                .resolveAppTagChipMetrics(videoTagSize)
            Column {
                Spacer(Modifier.height(4.dp))
                // Keep native touch expansion without reserving a 48dp layout box per tag.
                CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 0.dp) {
                    androidx.compose.foundation.layout.FlowRow(
                        maxLines = if (expanded || !showCollapsedPreview) Int.MAX_VALUE else 2,
                        horizontalArrangement = Arrangement.spacedBy(tagMetrics.itemSpacingHorizontal),
                        verticalArrangement = Arrangement.spacedBy(tagMetrics.itemSpacingVertical)
                    ) {
                        visibleVideoTags.forEach { tag ->
                            val bgm = remember(tag) { resolveBgmTagInfo(tag) }
                            val tagControl = com.android.purebilibili.navigation3.rememberSystemWindowNavigationControl(
                                target = if (bgm != null) {
                                    com.android.purebilibili.navigation3.BiliPaiNavKey.BgmDetail(bgm.musicId)
                                } else {
                                    com.android.purebilibili.navigation3.BiliPaiNavKey.Search(tag.tag_name)
                                },
                                shape = RoundedCornerShape(50),
                                onClick = {
                                    if (bgm != null) onBgmClick(bgm) else onTagClick(tag.tag_name)
                                },
                            )
                            com.android.purebilibili.core.ui.components.AppTagChip(
                                label = if (tag.tag_type == "bgm") tag.tag_name.replaceFirst("发现", stringResource(R.string.vp_info_bgm_tag_prefix)) else tag.tag_name,
                                onClick = tagControl.onClick,
                                modifier = tagControl.modifier.copyOnLongPress(tag.tag_name, stringResource(R.string.vp_info_tag_label)),
                                size = videoTagSize,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VideoDetailBadgeChip(
    text: String,
) {
    VideoInfoChip(
        text = text,
        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        contentColor = AppContentColors.secondaryText(),
        fontWeight = FontWeight.Normal,
        horizontalPadding = 6.dp,
        verticalPadding = 2.5.dp,
    )
}

/**
 * UP 主视频声明行：
 * 12dp 线性图标 + 弱化次要色文本，独立沉底，不与荣誉/属性胶囊混排。
 */
@Composable
private fun VideoArgueMsgRow(argueMsg: String, modifier: Modifier = Modifier) {
    val mutedColor = AppContentColors.secondaryText().copy(alpha = 0.78f)
    Row(
        modifier = modifier,
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(4.dp)
    ) {
        AppIcon(
            imageVector = Icons.Outlined.ErrorOutline,
            contentDescription = null,
            tint = mutedColor,
            modifier = Modifier.size(12.dp)
        )
        AppText(
            text = argueMsg,
            style = MaterialTheme.typography.labelSmall,
            color = mutedColor
        )
    }
}

/**
 * 视频荣誉徽标(全站排行榜最高第N名/每周必看等):
 * 低饱和主题色胶囊 + 尾部轻量箭头暗示可点击跳转对应原生榜单页。
 */
@Composable
private fun VideoHonorChip(
    text: String,
    onClick: (() -> Unit)? = null
) {
    val accent = AppContentColors.accent()
    VideoInfoChip(
        text = text,
        containerColor = accent.copy(alpha = 0.12f),
        contentColor = accent,
        fontWeight = FontWeight.Medium,
        horizontalPadding = 7.dp,
        verticalPadding = 2.5.dp,
        showChevron = onClick != null,
        onClick = onClick,
    )
}

/** 标签共享字形、内边距与圆角；三材质各自遵循原生圆角，不借改共享尺寸补偿液态玻璃。 */
@Composable
private fun VideoInfoChip(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    fontWeight: FontWeight = FontWeight.Medium,
    horizontalPadding: androidx.compose.ui.unit.Dp = 7.dp,
    verticalPadding: androidx.compose.ui.unit.Dp = 2.5.dp,
    showChevron: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val shape = when (LocalAppUiStyle.current) {
        AppUiStyle.MATERIAL3 -> MaterialTheme.shapes.extraSmall
        AppUiStyle.MIUIX -> AppShapes.container(ContainerLevel.Tag)
    }
    Box(
        modifier = modifier
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        AppSurface(shape = shape, color = containerColor, contentColor = contentColor) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.padding(
                    start = horizontalPadding,
                    end = if (showChevron) (horizontalPadding - 2.dp).coerceAtLeast(4.dp) else horizontalPadding,
                    top = verticalPadding,
                    bottom = verticalPadding,
                ),
            ) {
                AppText(
                    text = text,
                    color = contentColor,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = fontWeight,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (showChevron) {
                    AppIcon(
                        imageVector = Icons.Outlined.ChevronRight,
                        contentDescription = null,
                        tint = contentColor.copy(alpha = 0.85f),
                        modifier = Modifier.size(11.dp),
                    )
                }
            }
        }
    }
}

/**
 * UP Owner Info Section (Bilibili official style: blue UP tag)
 */
@OptIn(androidx.compose.animation.ExperimentalSharedTransitionApi::class)
@Composable
fun UpInfoSection(
    info: ViewInfo,
    isFollowing: Boolean = false,
    followStatusKnown: Boolean = false,
    onFollowClick: () -> Unit = {},
    onUpClick: (Long) -> Unit = {},
    showOwnerAvatar: Boolean = true,
    followerCount: Int? = null,
    videoCount: Int? = null,
    transitionEnabled: Boolean = false,  // 🔗 共享元素过渡开关
    isQuickReturnLimitedForSharedElements: Boolean = false,
    sourceRouteForSharedElement: String? = null,
    horizontalPadding: androidx.compose.ui.unit.Dp = 12.dp,
    modifier: Modifier = Modifier,
    trailingContent: (@Composable RowScope.() -> Unit)? = null,
    onOpenLiveRoom: ((String) -> Unit)? = null,
) {
    val playerControlVisibility by com.android.purebilibili.core.store.SettingsManager
        .getPlayerControlVisibilitySettings(LocalContext.current)
        .collectAsStateWithLifecycle(
            initialValue = com.android.purebilibili.core.store.PlayerControlVisibilitySettings()
        )
    if (shouldShowCreatorTeamSection(info)) {
        CreatorTeamSection(
            staff = remember(info.owner, info.staff) { resolveCreatorTeamMembers(info) },
            ownerMid = info.owner.mid,
            ownerFollowing = isFollowing,
            ownerFollowStatusKnown = followStatusKnown,
            showOwnerFollow = playerControlVisibility.showFollowButton,
            onOwnerFollowClick = onFollowClick,
            onMemberClick = onUpClick,
            horizontalPadding = horizontalPadding,
            modifier = modifier,
            trailingContent = trailingContent,
        )
        return
    }
    //  尝试获取共享元素作用域
    val sharedTransitionScope = com.android.purebilibili.core.ui.LocalSharedTransitionScope.current
    val animatedVisibilityScope = com.android.purebilibili.core.ui.LocalAnimatedVisibilityScope.current
    val coverSharedEnabled = shouldEnableVideoCoverSharedTransition(
        transitionEnabled = transitionEnabled,
        hasSharedTransitionScope = sharedTransitionScope != null,
        hasAnimatedVisibilityScope = animatedVisibilityScope != null
    )
    val useCardContainerSharedBounds = shouldUseVideoCardShellSharedBounds(
        sourceRoute = sourceRouteForSharedElement,
        transitionEnabled = coverSharedEnabled
    )
    val metadataSharedEnabled = shouldEnableVideoMetadataSharedTransition(
        coverSharedEnabled = coverSharedEnabled,
        isQuickReturnLimited = isQuickReturnLimitedForSharedElements,
        useCardContainerSharedBounds = useCardContainerSharedBounds
    )
    val sharedTransitionSpeedSettings = LocalVideoSharedTransitionSpeedSettings.current
    val metadataSharedTransitionMotionSpec = remember(
        metadataSharedEnabled,
        sharedTransitionSpeedSettings
    ) {
        resolveVideoMetadataSharedTransitionMotionSpec(
            transitionEnabled = metadataSharedEnabled,
            speedSettings = sharedTransitionSpeedSettings
        )
    }
    // 统计是所有材质共有的详情信息，不调整 MD3、Miuix 或玻璃的原生控件参数。
    val cachedOwner = VideoRepository.getCachedCreatorCardStats(info.owner.mid)
    val lfmtUpStatsCtx = androidx.compose.ui.platform.LocalContext.current
    val followerMeasurementLabel = remember(lfmtUpStatsCtx) {
        resolveVideoDetailOwnerStatsLabels(8_888_888, null, context = lfmtUpStatsCtx) {
            com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(lfmtUpStatsCtx, it)
        }.single()
    }
    val resolvedFollowerLabel = resolveVideoDetailOwnerStatsLabels(
        followerCount ?: cachedOwner?.followerCount, null, context = lfmtUpStatsCtx,
    ) { com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(lfmtUpStatsCtx, it) }
        .firstOrNull()
    val followerLabel = resolvedFollowerLabel ?: stringResource(R.string.vp_info_fans_placeholder)
    // 真实粉丝数到来后改用真实宽度测量，避免千万/亿级粉丝被固定 "888.9万" 占位宽度截断。
    val followerSlotMeasurementLabel = resolvedFollowerLabel ?: followerMeasurementLabel
    val videoCountLabel = resolveVideoDetailOwnerStatsLabels(
        null, videoCount ?: cachedOwner?.videoCount, context = lfmtUpStatsCtx,
    ) { com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(lfmtUpStatsCtx, it) }
        .firstOrNull() ?: stringResource(R.string.vp_info_videos_placeholder)
    val showInlineOwnerIdentity = shouldShowInlineOwnerIdentity(showOwnerAvatar = showOwnerAvatar)

    BoxWithConstraints(modifier = modifier) {
        val isCompact = maxWidth.isSpecified && shouldUseCompactUpInfoLayout(maxWidth.value.toInt())

        val ownerControl = rememberSystemWindowNavigationControl(
            BiliPaiNavKey.Space(info.owner.mid),
            AppShapes.container(ContainerLevel.Card),
            onClick = { onUpClick(info.owner.mid) },
        )
        val avatarSize = if (isCompact) 32.dp else 35.dp
        val avatarGap = 10.dp
        val avatarContent: @Composable () -> Unit = {
            if (showOwnerAvatar) {
                var sharedFaceModifier: Modifier = Modifier
                if (metadataSharedEnabled) {
                    with(requireNotNull(sharedTransitionScope)) {
                        sharedFaceModifier = Modifier.sharedBounds(
                            sharedContentState = rememberSharedContentState(
                                key = com.android.purebilibili.core.ui.transition.videoAvatarSharedElementKey(
                                    info.bvid,
                                    sourceRoute = sourceRouteForSharedElement
                                )
                            ),
                            animatedVisibilityScope = requireNotNull(animatedVisibilityScope),
                            boundsTransform = { initialBounds, targetBounds ->
                                videoMetadataSharedElementBoundsTransformSpec(
                                    motion = metadataSharedTransitionMotionSpec,
                                    initialBounds = initialBounds,
                                    targetBounds = targetBounds
                                )
                            },
                            clipInOverlayDuringTransition = OverlayClip(CircleShape)
                        )
                    }
                }
                val ownerStaff = info.staff.firstOrNull { it.mid == info.owner.mid }

                if (info.owner.face.isNotBlank()) {
                    OwnerDecoratedAvatar(
                        faceUrl = info.owner.face,
                        ownerMid = info.owner.mid,
                        modifier = Modifier.size(avatarSize),
                        badgeSize = if (isCompact) 11.dp else 12.dp,
                        fallbackOfficialType = ownerStaff?.official?.type,
                        fallbackVipStatus = ownerStaff?.vip?.status,
                        faceModifier = sharedFaceModifier,
                        contentDescription = stringResource(R.string.vp_info_up_avatar),
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(avatarSize)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .then(sharedFaceModifier),
                        contentAlignment = Alignment.Center
                    ) {
                        AppIcon(
                            imageVector = Icons.Outlined.AccountCircle,
                            contentDescription = stringResource(R.string.vp_info_up_badge),
                            tint = AppContentColors.accent(),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            } else {
                UserUpBadge()
            }
        }

        val upNameContent: @Composable (Modifier) -> Unit = { rowModifier ->
            Row(
                modifier = rowModifier,
                verticalAlignment = Alignment.CenterVertically
            ) {
                var upNameModifier: Modifier = Modifier

                if (metadataSharedEnabled) {
                    with(requireNotNull(sharedTransitionScope)) {
                        upNameModifier = upNameModifier.sharedBounds(
                            sharedContentState = rememberSharedContentState(
                                key = com.android.purebilibili.core.ui.transition.videoUpNameSharedElementKey(
                                    info.bvid,
                                    sourceRoute = sourceRouteForSharedElement
                                )
                            ),
                            animatedVisibilityScope = requireNotNull(animatedVisibilityScope),
                            boundsTransform = { initialBounds, targetBounds ->
                                videoMetadataSharedElementBoundsTransformSpec(
                                    motion = metadataSharedTransitionMotionSpec,
                                    initialBounds = initialBounds,
                                    targetBounds = targetBounds
                                )
                            }
                        )
                    }
                }

                upNameModifier = upNameModifier.copyOnLongPress(info.owner.name, stringResource(R.string.vp_info_up_name))

                if (showInlineOwnerIdentity) {
                    if (info.owner.face.isNotBlank()) {
                        val ownerFaceContext = LocalContext.current
                        val ownerFaceRequest = remember(ownerFaceContext, info.owner.face) {
                            ImageRequest.Builder(ownerFaceContext)
                                .data(FormatUtils.fixImageUrl(info.owner.face))
                                .crossfade(false)
                                .build()
                        }
                        PageAwareAsyncImage(
                            model = ownerFaceRequest,
                            contentDescription = stringResource(R.string.vp_info_up_avatar),
                            modifier = Modifier
                                .padding(horizontal = 2.dp)
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                            contentScale = androidx.compose.ui.layout.ContentScale.Crop
                        )
                    } else {
                        UserUpBadge(modifier = Modifier.padding(horizontal = 2.dp))
                    }
                    Spacer(Modifier.width(4.dp))
                }
                val ownerStaff = info.staff.firstOrNull { it.mid == info.owner.mid }
                val fallbackVipStatus = ownerStaff?.vip?.status ?: 0
                val fallbackVipType = ownerStaff?.vip?.type ?: 0
                val onSurfaceColor = AppContentColors.primaryText()
                val secondaryColor = com.android.purebilibili.core.ui.components.userVipPink()
                val ownerNameColor by produceState<Color>(
                    initialValue = resolveUpNameColor(
                        vipStatus = cachedOwner?.vipStatus ?: fallbackVipStatus,
                        vipType = cachedOwner?.vipType ?: fallbackVipType,
                        onSurface = onSurfaceColor,
                        secondary = secondaryColor,
                    ),
                    key1 = info.owner.mid,
                    key2 = onSurfaceColor,
                    key3 = secondaryColor,
                ) {
                    val card = if (info.owner.mid > 0L) {
                        VideoRepository.getCreatorCardStats(info.owner.mid).getOrNull()
                    } else {
                        null
                    }
                    value = resolveUpNameColor(
                        vipStatus = card?.vipStatus ?: fallbackVipStatus,
                        vipType = card?.vipType ?: fallbackVipType,
                        onSurface = onSurfaceColor,
                        secondary = secondaryColor,
                    )
                }
                SelectionContainer(modifier = Modifier.weight(1f, fill = false)) {
                    AppText(
                        text = info.owner.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = ownerNameColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = upNameModifier
                    )
                }
                VideoOwnerLiveBadge(
                    ownerMid = info.owner.mid,
                    modifier = Modifier.padding(start = 6.dp),
                    onOpenLiveRoom = onOpenLiveRoom,
                )
            }
        }

        val followButtonContent: @Composable () -> Unit = {
            var followActionModifier = Modifier
                .heightIn(min = if (isCompact) 26.dp else 28.dp)
                .widthIn(min = if (isCompact) 56.dp else 68.dp)
            if (metadataSharedEnabled) {
                with(requireNotNull(sharedTransitionScope)) {
                    followActionModifier = followActionModifier.sharedBounds(
                        sharedContentState = rememberSharedContentState(
                            key = com.android.purebilibili.core.ui.transition.videoUpActionSharedElementKey(
                                info.bvid,
                                sourceRoute = sourceRouteForSharedElement
                            )
                        ),
                        animatedVisibilityScope = requireNotNull(animatedVisibilityScope),
                        boundsTransform = { initialBounds, targetBounds ->
                            videoMetadataSharedElementBoundsTransformSpec(
                                motion = metadataSharedTransitionMotionSpec,
                                initialBounds = initialBounds,
                                targetBounds = targetBounds
                            )
                        },
                        clipInOverlayDuringTransition = OverlayClip(VideoDetailShapes.action())
                    )
                }
            }

            val nativeFollowColors = com.android.purebilibili.core.ui.AppInteractionColors.nativeFollow(
                isFollowing = isFollowing,
                enabled = followStatusKnown,
            )
            val followAccent = AppContentColors.selectionAccent(
                com.android.purebilibili.core.ui.LocalAppThemeConfig.current.liquidGlassEnabled
            )
            val followDarkTheme = MaterialTheme.colorScheme.surface.luminance() < 0.5f
            val followVisualPolicy = remember(isFollowing, followDarkTheme) {
                resolveVideoFollowVisualPolicy(
                    isFollowing = isFollowing,
                    darkTheme = followDarkTheme,
                )
            }
            val followLabel = stringResource(R.string.vp_info_follow)
            val followedLabel = stringResource(R.string.w10v_followed)
            val followLabelStyle = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium)
            val animateFollowLabel = LocalComponentMotionEnabled.current && !rememberSystemReduceMotion()
            // 状态未确认仍显示完整文案；非玻璃 Miuix 使用原生禁用配色，其余材质保留既有占位策略。
            // 关系状态回填继续沿用原有文案过渡。
            AppSurface(
                onClick = rememberFollowActionWithConfirmation(
                    targetKey = info.owner.mid,
                    userName = info.owner.name,
                    isFollowing = isFollowing,
                    onFollowClick = onFollowClick,
                ),
                enabled = followStatusKnown,
                color = nativeFollowColors?.container ?: if (isFollowing) followAccent.copy(alpha = 0.14f) else when (followVisualPolicy.detailButtonTone) {
                    FollowButtonTone.PRIMARY -> AppContentColors.accent()
                    FollowButtonTone.PRIMARY_CONTAINER -> MaterialTheme.colorScheme.primaryContainer
                },
                shape = VideoDetailShapes.action(),
                modifier = followActionModifier.followActionAnchor()
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = if (isCompact) 8.dp else 12.dp),
                ) {
                    // Measure both localized labels before the account request updates the button.
                    listOf(followLabel, followedLabel).forEach { label ->
                        AppText(
                            text = label,
                            maxLines = 1,
                            softWrap = false,
                            style = followLabelStyle,
                            modifier = Modifier.alpha(0f).clearAndSetSemantics { },
                        )
                    }
                    Crossfade(
                        targetState = if (isFollowing) followedLabel else followLabel,
                        animationSpec = if (animateFollowLabel) continuityTween(180) else snap(),
                        label = "videoDetailFollowLabel"
                    ) { followLabel ->
                        AppText(
                            text = followLabel,
                            maxLines = 1,
                            softWrap = false,
                            style = followLabelStyle,
                            color = nativeFollowColors?.content ?: if (isFollowing) followAccent else when (followVisualPolicy.detailTextTone) {
                                FollowTextTone.ON_PRIMARY -> AppContentColors.onAccent()
                                FollowTextTone.ON_PRIMARY_CONTAINER -> MaterialTheme.colorScheme.onPrimaryContainer
                            },
                        )
                    }
                }
            }
        }

        val ownerIdentity: @Composable (Modifier) -> Unit = { identityModifier ->
            // 空间入口取整组作者信息，右侧或下方的独立操作仍各自响应点击。
            Row(
                modifier = identityModifier.then(ownerControl.modifier),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                avatarContent()
                Spacer(Modifier.width(avatarGap))
                Column(modifier = Modifier.weight(1f)) {
                    upNameContent(if (isCompact) Modifier.fillMaxWidth() else Modifier)
                    Spacer(modifier = Modifier.height(2.dp))
                    OwnerStatsRow(followerLabel, videoCountLabel, followerSlotMeasurementLabel)
                }
            }
        }

        val ownerRowModifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = ownerControl.onClick)
            .padding(horizontal = horizontalPadding, vertical = 4.dp)
        if (isCompact) {
            Column(modifier = ownerRowModifier) {
                ownerIdentity(Modifier.fillMaxWidth())
                if (playerControlVisibility.showFollowButton || trailingContent != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.padding(start = avatarGap + (if (showOwnerAvatar) avatarSize else 0.dp)),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (playerControlVisibility.showFollowButton) followButtonContent()
                        trailingContent?.invoke(this)
                    }
                }
            }
        } else {
            Row(
                modifier = ownerRowModifier,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ownerIdentity(Modifier.weight(1f))
                if (playerControlVisibility.showFollowButton) followButtonContent()
                if (trailingContent != null) {
                    if (playerControlVisibility.showFollowButton) {
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    trailingContent()
                }
            }
        }
    }
}

@Composable
private fun CreatorTeamSection(
    staff: List<VideoStaff>,
    ownerMid: Long,
    ownerFollowing: Boolean,
    ownerFollowStatusKnown: Boolean,
    showOwnerFollow: Boolean,
    onOwnerFollowClick: () -> Unit,
    onMemberClick: (Long) -> Unit,
    horizontalPadding: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
    trailingContent: (@Composable RowScope.() -> Unit)? = null,
) {
    if (staff.isEmpty()) return
    // 每个成员的关注状态:null=查询中;经 followStateChanges 与全局动作同步。
    val followStates = remember(staff) { mutableStateMapOf<Long, Boolean>() }
    LaunchedEffect(staff) {
        staff.filter { it.mid > 0L && it.mid != ownerMid }.forEach { member ->
            followStates[member.mid] =
                com.android.purebilibili.data.repository.ActionRepository
                    .checkFollowStatus(member.mid)
        }
    }
    LaunchedEffect(Unit) {
        com.android.purebilibili.data.repository.ActionRepository.followStateChanges.collect { change ->
            if (followStates.containsKey(change.mid)) {
                followStates[change.mid] = change.isFollowing
            }
        }
    }
    val scope = rememberCoroutineScope()
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = horizontalPadding, end = horizontalPadding, bottom = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppText(
                text = stringResource(R.string.vp_info_staff_team),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = AppContentColors.primaryText()
            )
            Spacer(modifier = Modifier.weight(1f))
            AppText(
                text = stringResource(R.string.vp_info_staff_total, staff.size),
                style = MaterialTheme.typography.labelSmall,
                color = AppContentColors.secondaryText()
            )
            if (trailingContent != null) {
                Spacer(Modifier.width(8.dp))
                trailingContent()
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            staff.forEach { member ->
                CreatorTeamMemberChip(
                    member = member,
                    showFollow = member.mid > 0L && (member.mid != ownerMid || showOwnerFollow),
                    followEnabled = member.mid != ownerMid || ownerFollowStatusKnown,
                    isFollowing = if (member.mid == ownerMid) ownerFollowing else followStates[member.mid] ?: false,
                    onFollowToggle = {
                        if (member.mid == ownerMid) onOwnerFollowClick() else scope.launch {
                            val target = !(followStates[member.mid] ?: false)
                            val ok = com.android.purebilibili.data.repository.ActionRepository
                                .followUser(member.mid, target)
                                .getOrDefault(false)
                            if (ok) followStates[member.mid] = target
                        }
                    },
                    onClick = { onMemberClick(member.mid) }
                )
            }
        }
    }
}

@Composable
private fun CreatorTeamMemberChip(
    member: VideoStaff,
    showFollow: Boolean,
    followEnabled: Boolean,
    isFollowing: Boolean,
    onFollowToggle: () -> Unit,
    onClick: () -> Unit
) {
    val nativeFollowColors = com.android.purebilibili.core.ui.AppInteractionColors.nativeFollow(isFollowing)
    val followAccent = AppContentColors.selectionAccent(
        com.android.purebilibili.core.ui.LocalAppThemeConfig.current.liquidGlassEnabled
    )
    val followDarkTheme = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val followVisualPolicy = remember(isFollowing, followDarkTheme) {
        resolveVideoFollowVisualPolicy(
            isFollowing = isFollowing,
            darkTheme = followDarkTheme,
        )
    }
    val chipShape = AppShapes.container(ContainerLevel.Chip)
    val memberControl = rememberSystemWindowNavigationControl(BiliPaiNavKey.Space(member.mid), chipShape, onClick)
    Row(
        modifier = Modifier
            .clip(chipShape)
            .clickable(enabled = member.mid > 0L, onClick = memberControl.onClick)
            .padding(end = 4.dp)
            .heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = memberControl.modifier,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val staffFaceContext = LocalContext.current
            val staffFaceRequest = remember(staffFaceContext, member.face) {
                ImageRequest.Builder(staffFaceContext)
                    .data(FormatUtils.fixImageUrl(member.face))
                    .crossfade(false)
                    .build()
            }
            Box(modifier = Modifier.size(36.dp)) {
                PageAwareAsyncImage(
                    model = staffFaceRequest,
                    contentDescription = stringResource(R.string.vp_info_member_avatar, member.name),
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop
                )
                UserAvatarCornerMarkBadge(
                    mark = resolveUserAvatarCornerMark(
                        officialType = member.official.type,
                        vipStatus = member.vip.status,
                    ),
                    modifier = Modifier.align(Alignment.BottomEnd),
                    badgeSize = 14.dp,
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column(
                modifier = Modifier.widthIn(min = 64.dp, max = 112.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    AppText(
                        text = member.name,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = AppContentColors.primaryText(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }
                if (member.title.isNotBlank()) {
                    AppText(
                        text = member.title,
                        style = MaterialTheme.typography.labelSmall,
                        color = AppContentColors.secondaryText(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        if (showFollow) {
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clickable(
                        enabled = followEnabled,
                        role = Role.Button,
                        onClick = rememberFollowActionWithConfirmation(
                            targetKey = member.mid,
                            userName = member.name,
                            isFollowing = isFollowing,
                            onFollowClick = onFollowToggle,
                        ),
                    ),
                contentAlignment = Alignment.Center
            ) {
                AppSurface(
                    color = nativeFollowColors?.container ?: if (isFollowing) followAccent.copy(alpha = 0.14f) else when (followVisualPolicy.detailButtonTone) {
                        FollowButtonTone.PRIMARY -> AppContentColors.accent()
                        FollowButtonTone.PRIMARY_CONTAINER -> MaterialTheme.colorScheme.primaryContainer
                    },
                    shape = VideoDetailShapes.action(),
                    modifier = Modifier.heightIn(min = 28.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp)
                    ) {
                        AppText(
                            text = stringResource(if (isFollowing) R.string.vp_ov_followed else R.string.vp_info_follow),
                            maxLines = 1,
                            softWrap = false,
                            style = MaterialTheme.typography.labelMedium,
                            color = nativeFollowColors?.content ?: if (isFollowing) followAccent else when (followVisualPolicy.detailTextTone) {
                                FollowTextTone.ON_PRIMARY -> AppContentColors.onAccent()
                                FollowTextTone.ON_PRIMARY_CONTAINER -> MaterialTheme.colorScheme.onPrimaryContainer
                            },
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}

/**
 * Description Section (optimized style)
 */
@Composable
fun DescriptionSection(desc: String) {
    var expanded by remember { mutableStateOf(false) }

    if (desc.isBlank()) return

    AppSurface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .animateContentSize()
        ) {
            SelectionContainer {
                AppText(
                    text = desc,
                    style = MaterialTheme.typography.bodyMedium,
                    color = AppContentColors.secondaryText(),
                    maxLines = if (expanded) Int.MAX_VALUE else 3,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (desc.length > 100 || desc.lines().size > 3) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { expanded = !expanded }
                        .padding(top = 8.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AppText(
                        text = if (expanded) "\u6536\u8d77" else "\u5c55\u5f00\u66f4\u591a",
                        color = AppContentColors.accent(),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    AppIcon(
                        imageVector = if (expanded) Icons.Outlined.KeyboardArrowUp else Icons.Outlined.KeyboardArrowDown,
                        contentDescription = null,
                        tint = AppContentColors.accent(),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

internal fun resolveDisplayBgmList(
    bgmInfo: BgmInfo?,
    bgmInfoList: List<BgmInfo>,
    videoTags: List<com.android.purebilibili.data.model.response.VideoTag> = emptyList(),
): List<BgmInfo> {
    val apiBgmList = bgmInfoList
        .ifEmpty { listOfNotNull(bgmInfo) }
        .filter { it.musicTitle.isNotBlank() || it.musicId.isNotBlank() }
    if (apiBgmList.isNotEmpty()) return apiBgmList
    return videoTags.mapNotNull(::resolveBgmTagInfo)
}

@Composable
private fun VideoDetailBgmSlot(
    bvid: String,
    cid: Long,
    songs: List<BgmInfo>,
    enabled: Boolean,
    layoutIdle: Boolean,
    onBgmClick: (BgmInfo) -> Unit,
) {
    var displayedSongs by remember(bvid, cid) {
        mutableStateOf(if (enabled) songs else emptyList())
    }
    LaunchedEffect(bvid, cid, songs, enabled, layoutIdle) {
        if (layoutIdle) {
            if (!enabled) displayedSongs = emptyList()
            else if (songs.isNotEmpty()) displayedSongs = songs
        }
    }
    val animate = LocalComponentMotionEnabled.current && !rememberSystemReduceMotion()
    AnimatedContent(
        targetState = displayedSongs,
        contentKey = { it.isNotEmpty() },
        transitionSpec = {
            if (animate) {
                (fadeIn(continuityTween(VIDEO_DETAIL_ENTRY_REVEAL_DURATION_MS)) togetherWith
                    fadeOut(continuityTween(VIDEO_DETAIL_ENTRY_REVEAL_DURATION_MS)))
                    .using(SizeTransform { _, _ -> continuityTween(VIDEO_DETAIL_ENTRY_REVEAL_DURATION_MS) })
            } else {
                (EnterTransition.None togetherWith ExitTransition.None).using(SizeTransform { _, _ -> snap() })
            }
        },
        label = "detailBgmSlot",
    ) { visibleSongs ->
        if (visibleSongs.isNotEmpty()) {
            Column {
                Spacer(Modifier.height(6.dp))
                InlineBgmSection(bgmList = visibleSongs, onBgmClick = onBgmClick)
            }
        }
    }
}

@Composable
private fun VideoDetailOnlineCountSlot(text: String, style: androidx.compose.ui.text.TextStyle) {
    val color = AppContentColors.accent().copy(alpha = 0.82f)
    val placeholder = stringResource(R.string.w10b_watching_now_fmt, "8888")
    // 占位宽度跟随真实人数，避免固定 "8888" 宽度把 "5000+" 一类更长的人数截断。
    val measurementText = text.ifBlank { placeholder }
    Box {
        VideoOnlineCountLabel(
            color = color,
            modifier = Modifier.alpha(0f).clearAndSetSemantics { },
        ) {
            AppText(
                text = measurementText,
                style = style,
                maxLines = 1,
            )
        }
        if (text.isNotBlank()) {
            VideoOnlineCountLabel(color = color, modifier = Modifier.matchParentSize()) {
                AppText(
                    text = text,
                    style = style,
                    color = color,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun InlineBgmSection(
    bgmList: List<BgmInfo>,
    onBgmClick: (BgmInfo) -> Unit = {},
) {
    if (bgmList.isEmpty()) return

    var showPickerSheet by remember(bgmList.map(BgmInfo::musicId)) { mutableStateOf(false) }
    val leadSong = bgmList.first()
    val unknownMusicLabel = stringResource(R.string.vp_info_bgm_unknown)
    val musicTitle = leadSong.musicTitle.removePrefix("发现").trim().ifBlank { unknownMusicLabel }
    val baseMusicText = if (bgmList.size > 1) {
        stringResource(R.string.vp_info_bgm_multi, musicTitle, bgmList.size)
    } else {
        stringResource(R.string.vp_info_bgm_single, musicTitle)
    }
    val headerText = remember(bgmList, leadSong, baseMusicText) {
        val actor = leadSong.actor.takeIf { it.isNotBlank() && bgmList.size == 1 }
        if (actor != null) "$baseMusicText · $actor" else baseMusicText
    }

    BgmInfoRow(
        title = headerText,
        coverUrl = leadSong.resolvedCoverUrl,
        coverSize = 22.dp,
        showChevron = bgmList.size > 1,
        onClick = {
            if (bgmList.size == 1) onBgmClick(leadSong) else showPickerSheet = true
        },
    )

    if (showPickerSheet) {
        BgmListPickerSheet(
            bgmList = bgmList,
            onDismiss = { showPickerSheet = false },
            onBgmClick = { bgm ->
                showPickerSheet = false
                onBgmClick(bgm)
            },
        )
    }
}

@Composable
fun BgmInfoRow(
    title: String,
    subtitle: String? = null,
    coverUrl: String = "",
    coverSize: androidx.compose.ui.unit.Dp = 22.dp,
    showChevron: Boolean = false,
    onClick: () -> Unit = {},
) {
    val context = LocalContext.current
    val resolvedCover = remember(coverUrl) {
        coverUrl.trim().takeIf { it.isNotBlank() }?.let { FormatUtils.fixImageUrl(it) }.orEmpty()
    }
    val coverShape = RoundedCornerShape(if (coverSize >= 32.dp) 8.dp else 5.dp)
    AppSurface(
        color = AppContentColors.accent().copy(alpha = 0.08f),
        shape = com.android.purebilibili.core.ui.AppShapes.container(
            com.android.purebilibili.core.ui.ContainerLevel.Chip
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(coverSize)
                    .clip(coverShape)
                    .background(AppContentColors.accent().copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                AppIcon(
                    imageVector = Icons.Outlined.MusicNote,
                    contentDescription = "BGM",
                    tint = AppContentColors.accent().copy(alpha = 0.85f),
                    modifier = Modifier.size(if (coverSize >= 32.dp) 18.dp else 13.dp),
                )
                if (resolvedCover.isNotBlank()) {
                    val bgmCoverRequest = remember(context, resolvedCover) {
                        coil3.request.ImageRequest.Builder(context)
                            .data(resolvedCover)
                            .crossfade(true)
                            .build()
                    }
                    PageAwareAsyncImage(
                        colorFilter = rememberContentImageDimFilter(),
                        model = bgmCoverRequest,
                        contentDescription = title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                AppText(
                    text = title,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Medium,
                    ),
                    color = AppContentColors.accent().copy(alpha = 0.92f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                subtitle?.takeIf { it.isNotBlank() }?.let {
                    Spacer(modifier = Modifier.height(2.dp))
                    AppText(
                        text = it,
                        style = MaterialTheme.typography.labelSmall,
                        color = AppContentColors.secondaryText(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (showChevron) {
                AppIcon(
                    imageVector = Icons.Outlined.ChevronRight,
                    contentDescription = null,
                    tint = AppContentColors.accent().copy(alpha = 0.72f),
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BgmListPickerSheet(
    bgmList: List<BgmInfo>,
    onDismiss: () -> Unit,
    onBgmClick: (BgmInfo) -> Unit,
) {
    var resolvedCovers by remember(bgmList.map(BgmInfo::musicId)) {
        mutableStateOf<Map<String, String>>(emptyMap())
    }
    LaunchedEffect(bgmList) {
        val missingIds = bgmList
            .filter { it.resolvedCoverUrl.isBlank() && it.musicId.isNotBlank() }
            .map { it.musicId }
            .distinct()
        for (musicId in missingIds) {
            val cover = com.android.purebilibili.data.repository.ViewGrpcRepository
                .getBgmDetail(musicId = musicId)
                .getOrNull()
                ?.mvCover
                ?.trim()
                .orEmpty()
            if (cover.isNotBlank()) {
                resolvedCovers = resolvedCovers + (musicId to cover)
            }
        }
    }
    com.android.purebilibili.core.ui.AppModalBottomSheet(
        onDismissRequest = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AppText(
                text = stringResource(R.string.vp_info_bgm_sheet_title, bgmList.size),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = AppContentColors.primaryText(),
            )
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                itemsIndexed(
                    items = bgmList,
                    key = { index, bgm -> "${index}:${bgm.musicId.ifBlank { bgm.musicTitle }}" },
                ) { _, bgm ->
                    val displayTitle = bgm.musicTitle.removePrefix("发现").trim().ifBlank { stringResource(R.string.vp_info_bgm_unknown) }
                    val itemCoverUrl = bgm.resolvedCoverUrl.ifBlank { resolvedCovers[bgm.musicId].orEmpty() }
                    BgmInfoRow(
                        title = displayTitle,
                        subtitle = bgm.actor.takeIf { it.isNotBlank() },
                        coverUrl = itemCoverUrl,
                        coverSize = 38.dp,
                        showChevron = true,
                        onClick = { onBgmClick(bgm) },
                    )
                }
            }
        }
    }
}

internal fun filterVideoDetailTags(
    videoTags: List<com.android.purebilibili.data.model.response.VideoTag>,
    showBgm: Boolean,
): List<com.android.purebilibili.data.model.response.VideoTag> {
    if (showBgm) return videoTags
    return videoTags.filterNot { it.tag_type == "bgm" }
}

internal fun resolveBgmTagInfo(tag: com.android.purebilibili.data.model.response.VideoTag): BgmInfo? =
    if (tag.tag_type == "bgm" && (tag.music_id.isNotBlank() || tag.jump_url.isNotBlank())) {
        BgmInfo(musicId = tag.music_id, musicTitle = tag.tag_name, jumpUrl = tag.jump_url, coverUrl = tag.cover)
    } else null

/** 数量与标签跟随主题字体，项间距使用布局单位，不依赖空格宽度。 */
@Composable
private fun OwnerStatsRow(followerLabel: String, videoCountLabel: String, followerMeasurementLabel: String) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val style = MaterialTheme.typography.bodySmall
        val color = AppContentColors.secondaryText()
        Box(contentAlignment = Alignment.CenterStart) {
            AppText(
                text = followerMeasurementLabel,
                style = style,
                maxLines = 1,
                modifier = Modifier.alpha(0f).clearAndSetSemantics { },
            )
            AppText(
                text = followerLabel,
                style = style,
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.matchParentSize(),
            )
        }
        Box(modifier = Modifier.weight(1f, fill = false)) {
            AppText(
                text = videoCountLabel,
                style = style,
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
