package com.android.purebilibili.feature.video.ui.components

import com.android.purebilibili.core.plugin.bpx.BpxActionTarget
import com.android.purebilibili.feature.plugin.bpx.rememberBpxMenu
import com.android.purebilibili.core.plugin.bpx.commentActionContext
import com.android.purebilibili.feature.comment.rememberCommentLikeFeedback
import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import com.android.purebilibili.core.plugin.skin.assetPath

import com.android.purebilibili.R
import com.android.purebilibili.navigation3.BiliPaiNavKey
import com.android.purebilibili.navigation3.rememberSystemWindowNavigationControl
import com.android.purebilibili.core.plugin.feed.BilibiliPreviewLookup
import com.android.purebilibili.core.plugin.feed.fetchBilibiliLinkPreview
import com.android.purebilibili.core.plugin.feed.publicLinkPreviewUrl
import com.android.purebilibili.core.ui.LocalAppThemeConfig
import com.android.purebilibili.core.ui.LocalComponentMotionEnabled
import com.android.purebilibili.core.ui.LocalSystemReduceMotion
import com.android.purebilibili.core.ui.components.appActionClickable
import com.android.purebilibili.core.ui.components.appActionWithFeedback

import com.android.purebilibili.core.ui.AppChromeSizeTokens
import com.android.purebilibili.core.ui.AppContentColors

import coil3.network.NetworkHeaders
import coil3.network.httpHeaders

import coil3.request.crossfade
import coil3.request.transformations
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.components.AppHorizontalDivider
import com.android.purebilibili.core.ui.components.appTabularNumberTextStyle

import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.ui.draw.alpha
import com.android.purebilibili.core.ui.components.appGlassMenuSource
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.android.purebilibili.core.ui.components.appCombinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material.icons.outlined.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Reply
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.ThumbDown
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.*
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.LinkInteractionListener
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import coil3.compose.asPainter
import coil3.ImageLoader
import coil3.request.ImageRequest
import coil3.size.Size
import coil3.transform.Transformation
import coil3.imageLoader
//  已改用 AppContentColors.accent()
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.store.DataSaverState
import com.android.purebilibili.core.ui.components.LocalContentImageSettings
import com.android.purebilibili.core.ui.components.rememberContentImageDimFilter
import com.android.purebilibili.core.util.withBiliImageQuality
import com.android.purebilibili.core.store.ContentFilterRules
import com.android.purebilibili.core.store.CommentBlockRuleType
import com.android.purebilibili.feature.settings.CommentBlockRuleEditor
import com.android.purebilibili.feature.settings.addCommentBlockRuleWithUndo
import com.android.purebilibili.core.store.TokenManager
import com.android.purebilibili.core.ui.LocalDetailedCommentTimeEnabled
import com.android.purebilibili.core.theme.calculateContrastRatio
import com.android.purebilibili.core.util.FormatUtils
import com.android.purebilibili.core.util.Logger
import com.android.purebilibili.core.util.BilibiliUrlParser
import com.android.purebilibili.core.util.BilibiliNavigationTarget
import com.android.purebilibili.core.util.BilibiliNavigationTargetParser
import com.android.purebilibili.core.util.isBilibiliShortHost
import com.android.purebilibili.data.model.response.ReplyFansDetail
import com.android.purebilibili.data.model.response.ReplyCardLabel
import com.android.purebilibili.data.model.response.ReplyContent
import com.android.purebilibili.data.model.response.ReplyContentUrl
import com.android.purebilibili.data.model.response.ReplyItem
import com.android.purebilibili.data.model.response.ReplyMember
import com.android.purebilibili.data.model.response.ReplyPicture
import com.android.purebilibili.data.model.response.ReplySailingCardBg
import com.android.purebilibili.data.model.response.ReplySailingFan
import com.android.purebilibili.data.model.response.ReplyUpAction
import com.android.purebilibili.data.repository.BlockedUpRelationSource
import com.android.purebilibili.data.repository.BlockedUpRepository
import com.android.purebilibili.data.repository.COMMENT_EMOTE_INLINE_EM
import com.android.purebilibili.data.repository.COMMENT_EMOTE_TOKEN_PATTERN
import com.android.purebilibili.data.repository.CommentEmoteSegment
import com.android.purebilibili.data.repository.resolveCommentEmoteSegments
import com.android.purebilibili.data.repository.resolveCommentPictureUrls
import com.android.purebilibili.data.repository.resolveCommentPictureGridColumns
import com.android.purebilibili.data.repository.resolveCommentRenderableEmoteKeys
import com.android.purebilibili.data.repository.resolveCommentSinglePictureAspectRatio
import com.android.purebilibili.feature.dynamic.components.ImagePreviewTextContent
import com.android.purebilibili.feature.dynamic.components.isImagePreviewSourceHidden
import com.android.purebilibili.feature.dynamic.components.ImagePreviewSourceAnchor
import com.android.purebilibili.feature.dynamic.components.prepareImagePreviewSourceTransition
import com.android.purebilibili.feature.dynamic.components.rememberImagePreviewSourceImage
import com.android.purebilibili.feature.dynamic.components.isImagePreviewOpen
import com.android.purebilibili.feature.dynamic.components.ImagePreviewTextPlacement
import com.android.purebilibili.feature.dynamic.components.ImagePreviewCommentContext
import com.android.purebilibili.feature.dynamic.components.ImageDecodeTarget
import com.android.purebilibili.feature.dynamic.components.ImageDecodeSize
import com.android.purebilibili.feature.dynamic.components.resolveCommentImageOriginalSizeLabel
import com.android.purebilibili.feature.dynamic.components.resolveImageDecodeSize
import com.android.purebilibili.navigation.isBilibiliShortWebLink
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.layout
import androidx.compose.ui.graphics.graphicsLayer
import com.android.purebilibili.core.ui.common.TextSelectionBottomSheet
import com.android.purebilibili.core.ui.common.TextSelectionPolicy
import com.android.purebilibili.core.ui.common.detectTapWithSelectionFriendly
import com.android.purebilibili.core.ui.common.rememberClipboardCopyHandler
import com.android.purebilibili.core.ui.OfficialVerifyBadge
import com.android.purebilibili.core.ui.OfficialVerifyBadgeSpec
import com.android.purebilibili.core.ui.OfficialVerifyBadgeTone
import com.android.purebilibili.core.ui.AppModalBottomSheet
import com.android.purebilibili.core.ui.rememberAppLikeFilledIcon
import com.android.purebilibili.core.ui.rememberAppLikeIcon
import com.android.purebilibili.core.ui.UserAvatarCornerMarkBadge
import com.android.purebilibili.core.ui.resolveOfficialVerifyBadge
import com.android.purebilibili.core.ui.resolveUserAvatarCornerMark
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.resolveUpNameColor
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.common.AppSelectionContainer as SelectionContainer
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.*
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt
import com.android.purebilibili.core.ui.components.UserLevelBadge
import com.android.purebilibili.core.ui.components.UserUpBadge
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.feature.web.LocalLinkPreviewEnabled
import com.android.purebilibili.feature.web.PublicWebLinkText
import com.android.purebilibili.core.ui.AppStatusPillAction
import com.android.purebilibili.core.ui.AppStatusPillBus

// 表情 token 规则下沉 core-data（CommentMediaPolicy），手机原入口保留并委托。
internal val EMOTE_TOKEN_PATTERN = COMMENT_EMOTE_TOKEN_PATTERN
private const val COMMENT_INLINE_UP_BADGE_ID = "comment_inline_up_badge"
private const val COMMENT_INLINE_VERIFY_PERSONAL_BADGE_ID = "comment_inline_verify_personal_badge"
private const val COMMENT_INLINE_VERIFY_ORGANIZATION_BADGE_ID = "comment_inline_verify_organization_badge"
internal const val COMMENT_INLINE_TOP_BADGE_ID = "comment_inline_top_badge"
private const val COMMENT_INLINE_CHARGED_BADGE_ID = "comment_inline_charged_badge"
internal const val COMMENT_URL_TAG = "URL"
internal const val COMMENT_TIMESTAMP_TAG = "TIMESTAMP"
internal const val COMMENT_USER_TAG = "USER"
internal const val COMMENT_TOPIC_TAG = "TOPIC"
internal const val COMMENT_VOTE_TAG = "VOTE"

/** 富评论原生链接 payload 前缀：LinkAnnotation.Clickable 用单一 tag 承载「类型:载荷」。 */
internal const val RICH_COMMENT_LINK_URL_PREFIX = "URL:"
internal const val RICH_COMMENT_LINK_USER_PREFIX = "USER:"
internal const val RICH_COMMENT_LINK_TOPIC_PREFIX = "TOPIC:"
internal const val RICH_COMMENT_LINK_VOTE_PREFIX = "VOTE:"
internal const val RICH_COMMENT_LINK_TS_PREFIX = "TS:"

/** 构建原生 [LinkAnnotation.Clickable]；框架在 Text 内部处理点击，天然优先于划选/条目长按。 */
internal fun commentLinkAnnotation(
    payload: String,
    listener: LinkInteractionListener?,
): LinkAnnotation = LinkAnnotation.Clickable(
    tag = payload,
    styles = null,
    linkInteractionListener = listener,
)

/** 评论富文本链接动作（纯数据，供分发与测试）。 */
internal sealed interface RichCommentLinkAction {
    data class Url(val url: String) : RichCommentLinkAction
    data class User(val mid: Long) : RichCommentLinkAction
    data class Topic(val topic: String) : RichCommentLinkAction
    data class Vote(val voteId: Long) : RichCommentLinkAction
    data class Timestamp(val seconds: Long) : RichCommentLinkAction
}

internal fun resolveRichCommentLinkAction(tag: String): RichCommentLinkAction? {
    return when {
        tag.startsWith(RICH_COMMENT_LINK_URL_PREFIX) ->
            RichCommentLinkAction.Url(tag.removePrefix(RICH_COMMENT_LINK_URL_PREFIX))
        tag.startsWith(RICH_COMMENT_LINK_USER_PREFIX) ->
            tag.removePrefix(RICH_COMMENT_LINK_USER_PREFIX).toLongOrNull()
                ?.takeIf { it > 0L }
                ?.let(RichCommentLinkAction::User)
        tag.startsWith(RICH_COMMENT_LINK_TOPIC_PREFIX) ->
            tag.removePrefix(RICH_COMMENT_LINK_TOPIC_PREFIX)
                .takeIf { it.isNotBlank() }
                ?.let(RichCommentLinkAction::Topic)
        tag.startsWith(RICH_COMMENT_LINK_VOTE_PREFIX) ->
            tag.removePrefix(RICH_COMMENT_LINK_VOTE_PREFIX).toLongOrNull()
                ?.takeIf { it > 0L }
                ?.let(RichCommentLinkAction::Vote)
        tag.startsWith(RICH_COMMENT_LINK_TS_PREFIX) ->
            tag.removePrefix(RICH_COMMENT_LINK_TS_PREFIX).toLongOrNull()
                ?.let(RichCommentLinkAction::Timestamp)
        else -> null
    }
}
internal val COMMENT_TIMESTAMP_PATTERN =
    """(?<!\d)(\d{1,2})\s*[:：]\s*(\d{2})(?:\s*[:：]\s*(\d{2}))?(?!\d)""".toRegex()
internal val COMMENT_URL_PATTERN =
    """((https?|bilibili|bili|ftp|file)://[-a-zA-Z0-9+&@#/%?=~_|!:,.;]*[-a-zA-Z0-9+&@#/%=~_|])"""
        .toRegex(RegexOption.IGNORE_CASE)
internal val COMMENT_INLINE_BVID_PATTERN =
    Regex("""(?<![A-Za-z0-9])BV[a-zA-Z0-9]{10}(?![A-Za-z0-9])""", RegexOption.IGNORE_CASE)
internal val COMMENT_INLINE_ARTICLE_ID_PATTERN =
    Regex("""(?<![A-Za-z0-9])(cv|rl)(\d+)(?![A-Za-z0-9])""", RegexOption.IGNORE_CASE)
internal val COMMENT_VOTE_PATTERN = Regex("""\{vote:(\d+)\}""")
internal const val COLLAPSED_SUB_REPLY_PREVIEW_LIMIT = 3
const val COMMENT_PICTURE_TAG_PREFIX = "comment_picture_"
const val COMMENT_ACTION_BUTTON_TAG_PREFIX = "comment_action_button_"
const val COMMENT_SUB_REPLY_PREVIEW_TAG_PREFIX = "comment_sub_reply_preview_"
const val COMMENT_VIEW_ALL_REPLIES_TAG_PREFIX = "comment_view_all_replies_"
internal const val COMMENT_DECORATION_DECODE_MAX_PX = 512

// 标题缓存有界化：长会话里评论区引用的 BV 号会持续累积且永不重复使用，
// 超过上限整体清空即可（标题可重新拉取），条目本身很小但不可见地无限增长。
private const val REPLY_VIDEO_TITLE_CACHE_MAX_ENTRIES = 512

private val replyVideoTitleCache = object : ConcurrentHashMap<String, String>() {
    override fun put(key: String, value: String): String? {
        if (size >= REPLY_VIDEO_TITLE_CACHE_MAX_ENTRIES) clear()
        return super.put(key, value)
    }
}

internal fun clearReplyVideoTitleCache() {
    replyVideoTitleCache.clear()
}

/**
 * 官方 cardbg 经常是 972×162 的透明画布，实际角色图案只占其中一小部分。
 * 在解码线程裁掉全透明边缘，才能以官方预期的视觉尺寸显示内容而不裁掉图案。
 */
internal object TransparentBoundsCropTransformation : Transformation() {
    override val cacheKey: String = "comment_transparent_bounds_crop_v1"

    override suspend fun transform(input: Bitmap, size: Size): Bitmap {
        if (!input.hasAlpha()) return input

        var left = input.width
        var top = input.height
        var right = -1
        var bottom = -1
        // Keep the official artwork scale without a JNI call for each pixel.
        val row = IntArray(input.width)
        for (y in 0 until input.height) {
            input.getPixels(row, 0, row.size, 0, y, row.size, 1)
            val start = row.indexOfFirst { (it ushr 24) > 4 }
            if (start < 0) continue
            left = minOf(left, start)
            top = minOf(top, y)
            right = maxOf(right, row.indexOfLast { (it ushr 24) > 4 })
            bottom = y
        }
        if (right < left || bottom < top) return input

        val cropWidth = right - left + 1
        val cropHeight = bottom - top + 1
        return if (cropWidth == input.width && cropHeight == input.height) {
            input
        } else {
            Bitmap.createBitmap(input, left, top, cropWidth, cropHeight)
        }
    }
}

internal val ReplyItemTopPadding = 10.dp
internal val ReplyFooterMinHeight = 36.dp
// 每个图标独占一列，按钮本身保持原生宽度，点击范围由 Compose 扩展。
private val ReplyFooterIconSlot = Modifier.wrapContentWidth().height(ReplyFooterMinHeight)

internal data class ReplyItemLayoutPolicy(
    val horizontalPaddingDp: Int,
    val avatarSizeDp: Int,
    val avatarContentSpacingDp: Int,
    val actionButtonSizeDp: Int,
    val decorationWidthReserveDp: Int,
    val decorationImageWidthDp: Int,
    val decorationImageHeightDp: Int,
    val decorationMinWidthDp: Int
) {
    val dividerStartPaddingDp: Int
        get() = horizontalPaddingDp + avatarSizeDp + avatarContentSpacingDp
    val contentSpacingDp: Int
        get() = avatarSizeDp + avatarContentSpacingDp
}

internal fun resolveReplyItemLayoutPolicy(): ReplyItemLayoutPolicy {
    return ReplyItemLayoutPolicy(
        horizontalPaddingDp = 12,
        avatarSizeDp = 36,
        avatarContentSpacingDp = 8,
        actionButtonSizeDp = 48,
        decorationWidthReserveDp = 64,
        decorationImageWidthDp = 44,
        decorationImageHeightDp = 36,
        decorationMinWidthDp = 64
    )
}

/**
 * B站头像框素材按「外框画布 > 脸部圆形」绘制：框铺满外层，脸居中缩小，
 * 否则框与脸同尺寸会挤在边缘、前后层看起来错位。
 */
internal const val REPLY_AVATAR_FACE_FRACTION_WITH_PENDANT = 0.72f

internal fun resolveReplyAvatarFaceFraction(hasPendant: Boolean): Float {
    return if (hasPendant) REPLY_AVATAR_FACE_FRACTION_WITH_PENDANT else 1f
}

internal fun resolveReplyItemHeaderEndPaddingDp(
    hasBiliPaiDecoration: Boolean,
    policy: ReplyItemLayoutPolicy = resolveReplyItemLayoutPolicy()
): Int {
    return policy.actionButtonSizeDp + if (hasBiliPaiDecoration) policy.decorationWidthReserveDp else 0
}

internal fun resolveReplyItemContentStartPaddingDp(
    containerWidth: Dp,
    policy: ReplyItemLayoutPolicy = resolveReplyItemLayoutPolicy()
): Int {
    return if (containerWidth >= 280.dp) policy.contentSpacingDp else policy.horizontalPaddingDp
}

internal fun resolveReplyItemTextColumnWidthDp(
    containerWidthDp: Int,
    policy: ReplyItemLayoutPolicy = resolveReplyItemLayoutPolicy()
): Int {
    return (
        containerWidthDp -
            policy.horizontalPaddingDp * 2 -
            policy.avatarSizeDp -
            policy.avatarContentSpacingDp
        ).coerceAtLeast(0)
}

internal enum class ReplyLevelBadgeAsset {
    LEVEL_0,
    LEVEL_1,
    LEVEL_2,
    LEVEL_3,
    LEVEL_4,
    LEVEL_5,
    LEVEL_6,
    LEVEL_6_SENIOR
}

internal fun resolveReplyLevelBadgeAsset(
    level: Int,
    isSeniorMember: Boolean
): ReplyLevelBadgeAsset? {
    return when {
        isSeniorMember && level == 6 -> ReplyLevelBadgeAsset.LEVEL_6_SENIOR
        level == 0 -> ReplyLevelBadgeAsset.LEVEL_0
        level == 1 -> ReplyLevelBadgeAsset.LEVEL_1
        level == 2 -> ReplyLevelBadgeAsset.LEVEL_2
        level == 3 -> ReplyLevelBadgeAsset.LEVEL_3
        level == 4 -> ReplyLevelBadgeAsset.LEVEL_4
        level == 5 -> ReplyLevelBadgeAsset.LEVEL_5
        level == 6 -> ReplyLevelBadgeAsset.LEVEL_6
        else -> null
    }
}

internal fun parseCommentTimestampSeconds(match: MatchResult): Long? {
    val first = match.groupValues.getOrNull(1)?.toIntOrNull() ?: return null
    val second = match.groupValues.getOrNull(2)?.toIntOrNull() ?: return null
    val third = match.groupValues.getOrNull(3)?.toIntOrNull()
    return if (third != null) {
        first * 3600L + second * 60L + third
    } else {
        first * 60L + second
    }
}

internal fun collectRenderableEmoteKeys(
    text: String,
    emoteMap: Map<String, String>
): Set<String> = resolveCommentRenderableEmoteKeys(text, emoteMap)

@Composable
private fun rememberReplyEmoteUrls(content: ReplyContent, emoteMap: Map<String, String>): Map<String, String> {
    val inlineEmotes = content.emote.orEmpty()
    return remember(inlineEmotes, emoteMap) {
        if (inlineEmotes.isEmpty()) emoteMap else buildMap(emoteMap.size + inlineEmotes.size) {
            putAll(emoteMap)
            inlineEmotes.forEach { (key, value) -> put(key, value.url) }
        }
    }
}

private fun replyEmoteInlineContent(
    context: android.content.Context,
    url: String,
    respectPageVisibility: Boolean = true,
): InlineTextContent {
    val request = ImageRequest.Builder(context)
        .data(url)
        .size(128, 128)
        .precision(coil3.size.Precision.INEXACT)
        .crossfade(false)
        .build()
    return InlineTextContent(
        Placeholder(
            width = COMMENT_EMOTE_INLINE_EM.em,
            height = COMMENT_EMOTE_INLINE_EM.em,
            placeholderVerticalAlign = PlaceholderVerticalAlign.Center,
        )
    ) {
        PageAwareAsyncImage(
            model = request,
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            loadingAllowed = if (respectPageVisibility) {
                com.android.purebilibili.core.ui.components.LocalPageImageLoadingAllowed.current
            } else true,
        )
    }
}

@Composable
internal fun CommentEmotePreviewText(
    content: ReplyContent,
    emoteMap: Map<String, String>,
    style: TextStyle,
    color: Color,
    maxLines: Int,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val emoteUrls = rememberReplyEmoteUrls(content, emoteMap)
    val (text, inlineContent) = remember(content.message, emoteUrls, context) {
        val emotes = mutableMapOf<String, InlineTextContent>()
        val text = buildAnnotatedString {
            resolveCommentEmoteSegments(content.message.trim(), emoteUrls).forEach { segment ->
                when (segment) {
                    is CommentEmoteSegment.Text -> append(segment.value)
                    is CommentEmoteSegment.Emote -> {
                        appendInlineContent(id = segment.token, alternateText = segment.token)
                        emotes.getOrPut(segment.token) {
                            replyEmoteInlineContent(context, segment.url, respectPageVisibility = true)
                        }
                    }
                }
            }
        }
        text to emotes
    }
    AppText(
        text = text,
        modifier = modifier,
        inlineContent = inlineContent,
        style = style,
        color = color,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
    )
}

/**
 * 是否挂载 SelectionContainer。
 *
 * 有可交互注解（@/链接/话题/投票/时间戳）时必须关闭划选：SelectionContainer
 * 在存在选区（长按复制后）会消费后续点击来清除选区，把注解点击静默吞掉；
 * 长按复制走条目级操作面板，不依赖划选容器。
 */
internal fun shouldEnableRichCommentSelection(
    hasRenderableEmotes: Boolean = false,
    hasInteractiveAnnotations: Boolean = false
): Boolean = !hasInteractiveAnnotations

// 纯 Text 标签渲染成本低；滚动/播放期间保持稳定显示，对齐底栏 dragFloor 不因 motion 切换可见性。
@Suppress("UNUSED_PARAMETER")
internal fun shouldShowReplySpecialLabel(
    lightweightMode: Boolean
): Boolean = true

internal fun shouldShowReplyIdentityDecorations(enabled: Boolean): Boolean = enabled

internal fun shouldShowReplySubPreview(
    hideSubPreview: Boolean,
    lightweightMode: Boolean
): Boolean = !hideSubPreview

internal fun normalizeCollapsedSubReplyPreviewLimit(value: Int): Int = value.coerceIn(1, 10)

private const val SERVER_UP_LIKED_LABEL = "UP主觉得很赞"

internal fun resolveReplySpecialLabelText(
    cardLabels: List<ReplyCardLabel>?,
    showUpFlag: Boolean,
    upAction: ReplyUpAction?,
    upLikedLabel: String = SERVER_UP_LIKED_LABEL,
): String? {
    val serverLabel = cardLabels.orEmpty()
        .asSequence()
        .map { it.textContent.trim() }
        .firstOrNull { it.isNotEmpty() }
    if (!serverLabel.isNullOrEmpty()) return serverLabel
    return if (showUpFlag && upAction?.like == true) upLikedLabel else null
}

internal fun resolveReplyDisplayLikeCount(
    baseLikeCount: Int,
    initialAction: Int,
    isLiked: Boolean
): Int {
    return when {
        isLiked && initialAction != 1 -> baseLikeCount + 1
        !isLiked && initialAction == 1 -> baseLikeCount - 1
        else -> baseLikeCount
    }
}

/**
 * 评论点赞数槽位。
 *
 * [shownText] 为当前显示的数字（0 赞时为 null，不显示数字）；
 * [reservedTexts] 为点赞前、点赞后两种状态下会出现的非空数字，槽位宽度取其中最宽者，
 * 因此点赞/取消点赞（包括 0↔1、9↔10、999↔1000 等进位）不会改变操作栏宽度。
 */
internal data class ReplyLikeCountSlot(
    val shownText: String?,
    val reservedTexts: List<String>,
)

internal fun resolveReplyLikeCountSlot(
    displayLikeCount: Int,
    isLiked: Boolean,
): ReplyLikeCountSlot {
    val display = displayLikeCount.toLong().coerceAtLeast(0L)
    val unliked = if (isLiked) (display - 1).coerceAtLeast(0L) else display
    val liked = unliked + 1
    fun format(count: Long): String? =
        count.takeIf { it > 0L }?.let(FormatUtils::formatStat)
    return ReplyLikeCountSlot(
        shownText = format(display),
        reservedTexts = listOfNotNull(format(unliked), format(liked)).distinct(),
    )
}

internal fun resolveReplyLocationBadgeLabel(location: String?): String? {
    if (location.isNullOrBlank()) return null
    val cleanLocation = location
        .trim()
        .removePrefix("IP归属地：")
        .removePrefix("IP归属地:")
        .removePrefix("IP归属地")
        .removePrefix("IP属地：")
        .removePrefix("IP属地:")
        .removePrefix("IP属地")
        .removePrefix("IP屬地：")
        .removePrefix("IP屬地:")
        .removePrefix("IP屬地")
        .removePrefix("IP Location:")
        .removePrefix("IP:")
        .trim()
    return cleanLocation.takeIf { it.isNotEmpty() }
}

internal fun resolveReplyLocationText(
    location: String?,
    locationPrefix: String? = null,
): String? {
    val cleanLocation = resolveReplyLocationBadgeLabel(location) ?: return null
    return if (locationPrefix != null) locationPrefix.format(cleanLocation) else "IP归属地：$cleanLocation"
}

/** 评论时间后的附加信息：IP 归属地与性别，按开关组合，性别放 IP 后面。 */
internal fun resolveReplyMetadataText(
    location: String?,
    sex: String?,
    showLocation: Boolean,
    showSex: Boolean,
    locationPrefix: String? = null,
): String? {
    val locationText = if (showLocation) resolveReplyLocationText(location, locationPrefix) else null
    val sexText = if (showSex) com.android.purebilibili.core.util.resolveUserSexLabel(sex) else null
    return listOfNotNull(locationText, sexText)
        .joinToString(" ")
        .takeIf { it.isNotEmpty() }
}

internal fun buildSubReplyPreviewPrefix(
    userName: String,
    isUpComment: Boolean,
    officialVerifyTone: OfficialVerifyBadgeTone? = null
): List<String> {
    return buildList {
        add(userName)
        when (officialVerifyTone) {
            OfficialVerifyBadgeTone.PERSONAL -> {
                add(" ")
                add("[VERIFY_PERSONAL]")
            }
            OfficialVerifyBadgeTone.ORGANIZATION -> {
                add(" ")
                add("[VERIFY_ORGANIZATION]")
            }
            null -> Unit
        }
        if (isUpComment) {
            add(" ")
            add("[UP]")
        }
        add(": ")
    }
}

internal fun buildSubReplyPreviewPrefixAnnotatedString(
    prefixTokens: List<String>,
    prefixTextColor: Color,
    prefixSeparatorColor: Color,
    upTagColor: Color,
    verifyPersonalShort: String,
    verifyOrgShort: String,
    authorMid: Long = 0L,
    authorLinkListener: LinkInteractionListener? = null,
): AnnotatedString = buildAnnotatedString {
    prefixTokens.forEachIndexed { index, token ->
        when (token) {
            "[VERIFY_PERSONAL]" -> appendInlineContent(
                COMMENT_INLINE_VERIFY_PERSONAL_BADGE_ID,
                verifyPersonalShort
            )
            "[VERIFY_ORGANIZATION]" -> appendInlineContent(
                COMMENT_INLINE_VERIFY_ORGANIZATION_BADGE_ID,
                verifyOrgShort
            )
            "[UP]" -> withStyle(
                SpanStyle(color = upTagColor)
            ) {
                appendInlineContent(COMMENT_INLINE_UP_BADGE_ID, "UP")
            }
            ": " -> withStyle(
                SpanStyle(color = prefixSeparatorColor)
            ) {
                append(token)
            }
            else -> {
                val style = SpanStyle(
                    fontWeight = FontWeight.SemiBold,
                    color = prefixTextColor
                )
                if (index == 0 && authorMid > 0L && authorLinkListener != null) {
                    withLink(
                        commentLinkAnnotation(
                            payload = RICH_COMMENT_LINK_USER_PREFIX + authorMid,
                            listener = authorLinkListener,
                        )
                    ) {
                        withStyle(style) { append(token) }
                    }
                } else {
                    withStyle(style) { append(token) }
                }
            }
        }
    }
}

internal fun resolveReplyItemContentType(item: ReplyItem): String {
    return when {
        !item.cardLabels.isNullOrEmpty() -> "reply_labeled"
        !item.content.pictures.isNullOrEmpty() -> "reply_media"
        !item.replies.isNullOrEmpty() || item.rcount > 0 -> "reply_thread"
        else -> "reply_plain"
    }
}

internal fun shouldShowReplyTopBadge(
    item: ReplyItem,
    isPinned: Boolean
): Boolean = isPinned || item.replyControl?.isUpTop == true

internal fun shouldShowReplyTopAction(
    currentMid: Long,
    upMid: Long,
    item: ReplyItem
): Boolean {
    return currentMid > 0L && currentMid == upMid && item.root == 0L
}

internal fun resolveReplyTopActionLabel(
    isCurrentlyTop: Boolean,
    unpinLabel: String = "取消置顶",
    pinLabel: String = "置顶",
): String {
    return if (isCurrentlyTop) unpinLabel else pinLabel
}

internal fun resolveReplyThreadCount(item: ReplyItem): Int {
    return maxOf(
        item.count,
        item.rcount,
        item.replies.orEmpty().size
    ).coerceAtLeast(0)
}

internal fun shouldOpenReplyThreadFromRootClick(item: ReplyItem): Boolean {
    return resolveReplyThreadCount(item) > 0
}

internal enum class ReplyPrimaryTapTarget {
    Reply,
    Thread,
    Default,
}

internal fun resolveReplyPrimaryTapTarget(
    hasReplyAction: Boolean,
    hasThread: Boolean,
): ReplyPrimaryTapTarget = when {
    hasReplyAction -> ReplyPrimaryTapTarget.Reply
    hasThread -> ReplyPrimaryTapTarget.Thread
    else -> ReplyPrimaryTapTarget.Default
}

internal fun resolveSubReplyPreviewSummaryLabel(
    replyCount: Int,
    hasUpReply: Boolean,
    context: android.content.Context? = null,
): String {
    val count = replyCount.coerceAtLeast(0)
    return if (context != null) {
        context.getString(
            if (hasUpReply) R.string.vp_cmt_sub_summary_with_up else R.string.vp_cmt_sub_summary,
            count,
        )
    } else if (hasUpReply) {
        "UP主等人 共${count}条回复"
    } else {
        "共${count}条回复"
    }
}

/**
 * 已缓存全部回复时只使用本地展开/收起；折叠隐藏的预览不代表还有回复需要加载。
 */
internal fun shouldShowSubReplyPreviewSummary(
    replyCount: Int,
    previewReplyCount: Int
): Boolean = replyCount > 0 && previewReplyCount < replyCount

internal fun resolveSubReplyOpenTargetId(rootReplyId: Long, clickedReplyId: Long): Long {
    return clickedReplyId.takeIf { it > 0L && it != rootReplyId } ?: 0L
}

private val REPLY_BANGUMI_EP_REGEX = Regex("/bangumi/play/ep(\\d+)")
private val REPLY_PAGE_PARAM_REGEX = Regex("[?&]p=\\d+")
private val REPLY_PREFIX_PATTERN = Regex("^回复 (@.+?)(\\s*[:：])")

internal fun resolveReplyCommentShareUrl(
    item: ReplyItem,
    context: com.android.purebilibili.feature.share.ReplyShareContext? = null,
): String {
    val rootId = if (item.root > 0L) item.root else item.rpid
    val episodeId = context?.url?.let { REPLY_BANGUMI_EP_REGEX.find(it)?.groupValues?.get(1) }
    if (item.replyType != 1 || episodeId != null) {
        val enterUri = if (episodeId != null) "bilibili://pgc/season/ep/$episodeId" else
            context?.url?.takeIf { it.isNotBlank() } ?: when (item.replyType) {
                11, 17 -> "bilibili://following/detail/${item.oid}"
                12 -> "https://www.bilibili.com/read/cv${item.oid}"
                14 -> "https://www.bilibili.com/audio/au${item.oid}"
                27 -> "https://www.bilibili.com/h5/match/data/detail/${item.oid}"
                else -> ""
            }
        return buildString {
            append("bilibili://comment/detail/${item.replyType}/${item.oid}/$rootId/?")
            if (item.root > 0L && item.rpid > 0L) append("anchor=${item.rpid}&")
            append("enterUri=")
            append(java.net.URLEncoder.encode(enterUri, "UTF-8"))
        }
    }
    val base = context?.url?.takeIf { it.contains("/video/") }
        ?: "https://www.bilibili.com/video/av${item.oid}"
    return buildString {
        append(base)
        append(if ('?' in base) '&' else '?')
        append("comment_on=1&comment_root_id=$rootId")
        if (item.root > 0L && item.rpid > 0L) append("&comment_secondary_id=${item.rpid}")
        if (context != null && context.page > 1 && !REPLY_PAGE_PARAM_REGEX.containsMatchIn(base)) append("&p=${context.page}")
    }
}

internal fun buildReplyCommentShareText(
    item: ReplyItem,
    context: com.android.purebilibili.feature.share.ReplyShareContext? = null,
    unknownUserLabel: String = "未知用户",
): String {
    return buildString {
        append(item.member.uname.ifBlank { unknownUserLabel })
        append(": ")
        append(item.content.message.trim())
        val url = resolveReplyCommentShareUrl(item, context)
        if (url.isNotBlank()) {
            append('\n')
            append(url)
        }
    }
}

internal fun resolveReplyMemberMid(item: ReplyItem): Long {
    return item.member.mid.toLongOrNull()?.takeIf { it > 0L }
        ?: item.mid.takeIf { it > 0L }
        ?: 0L
}

internal fun shouldShowReplyBlockUserAction(authorMid: Long, currentMid: Long?): Boolean {
    return authorMid > 0L && authorMid != currentMid
}

internal fun shouldSupportReplyShare(item: ReplyItem): Boolean {
    return item.replyControl?.supportShare ?: true
}

internal enum class ReplyActionSheetAction {
    COPY_ALL,
    FREE_COPY,
    COPY_USERNAME,
    QUERY_AUTHOR_HISTORY,
    TIME_STYLE,
    TOGGLE_REPLY_PREVIEW,
    SAVE,
    SHARE,
    REPLY,
    AI_FEEDBACK,
    BLOCK_USER,
    BLOCK_COMMENT_KEYWORD,
    BLOCK_COMMENT_NICKNAME,
    REPORT,
    CHECK_FRAUD,
    TOGGLE_TOP
}

/**
 * 长按评论正文只保留与评论内容本身直接相关的操作。
 * 查询作者历史 / 时间样式 / 隐藏回复按钮 / 分享仅从右上角三点入口提供。
 */
internal val LONG_PRESS_MENU_ACTIONS: Set<ReplyActionSheetAction> = setOf(
    ReplyActionSheetAction.COPY_ALL,
    ReplyActionSheetAction.FREE_COPY,
    ReplyActionSheetAction.COPY_USERNAME,
    ReplyActionSheetAction.SAVE,
    ReplyActionSheetAction.REPLY,
    ReplyActionSheetAction.AI_FEEDBACK,
    ReplyActionSheetAction.BLOCK_USER,
    ReplyActionSheetAction.BLOCK_COMMENT_KEYWORD,
    ReplyActionSheetAction.BLOCK_COMMENT_NICKNAME,
    ReplyActionSheetAction.REPORT,
    ReplyActionSheetAction.CHECK_FRAUD,
    ReplyActionSheetAction.TOGGLE_TOP,
)

internal fun buildReplyActionSheetActions(
    canCheckFraud: Boolean,
    canReport: Boolean,
    canShare: Boolean,
    canBlockUser: Boolean,
    topActionLabel: String? = null,
    canCopyUsername: Boolean = true,
    canQueryAuthorHistory: Boolean = false,
    canToggleReplyPreview: Boolean = false,
    canMarkAi: Boolean = false,
    canBlockCommentKeyword: Boolean = false,
    canBlockCommentNickname: Boolean = false,
): List<ReplyActionSheetAction> {
    return buildList {
        add(ReplyActionSheetAction.COPY_ALL)
        add(ReplyActionSheetAction.FREE_COPY)
        if (canCopyUsername) {
            add(ReplyActionSheetAction.COPY_USERNAME)
        }
        if (canQueryAuthorHistory) add(ReplyActionSheetAction.QUERY_AUTHOR_HISTORY)
        add(ReplyActionSheetAction.TIME_STYLE)
        if (canToggleReplyPreview) {
            add(ReplyActionSheetAction.TOGGLE_REPLY_PREVIEW)
        }
        add(ReplyActionSheetAction.SAVE)
        if (canShare) {
            add(ReplyActionSheetAction.SHARE)
        }
        add(ReplyActionSheetAction.REPLY)
        if (canMarkAi) add(ReplyActionSheetAction.AI_FEEDBACK)
        if (canBlockCommentKeyword) add(ReplyActionSheetAction.BLOCK_COMMENT_KEYWORD)
        if (canBlockCommentNickname) add(ReplyActionSheetAction.BLOCK_COMMENT_NICKNAME)
        if (canBlockUser) {
            add(ReplyActionSheetAction.BLOCK_USER)
        }
        if (canReport) {
            add(ReplyActionSheetAction.REPORT)
        }
        if (canCheckFraud) {
            add(ReplyActionSheetAction.CHECK_FRAUD)
        }
        if (!topActionLabel.isNullOrBlank()) {
            add(ReplyActionSheetAction.TOGGLE_TOP)
        }
    }
}

@Composable
private fun resolveReplyActionSheetLabel(
    action: ReplyActionSheetAction,
    topActionLabel: String?,
    aiConfirmed: Boolean,
): String {
    return when (action) {
        ReplyActionSheetAction.COPY_ALL -> stringResource(R.string.vp_cmt_act_copy_all)
        ReplyActionSheetAction.FREE_COPY -> stringResource(R.string.vp_cmt_act_free_copy)
        ReplyActionSheetAction.COPY_USERNAME -> stringResource(R.string.vp_cmt_act_copy_username)
        ReplyActionSheetAction.QUERY_AUTHOR_HISTORY -> stringResource(R.string.vp_cmt_act_query_author)
        ReplyActionSheetAction.TIME_STYLE -> stringResource(R.string.vp_cmt_act_time_style)
        ReplyActionSheetAction.TOGGLE_REPLY_PREVIEW -> stringResource(R.string.vp_cmt_act_toggle_reply)
        ReplyActionSheetAction.SAVE -> stringResource(R.string.vp_cmt_act_save)
        ReplyActionSheetAction.SHARE -> stringResource(R.string.vp_cmt_act_share)
        ReplyActionSheetAction.REPLY -> stringResource(R.string.vp_cmt_act_reply)
        ReplyActionSheetAction.AI_FEEDBACK -> stringResource(
            if (aiConfirmed) R.string.ai_reply_feedback_remove else R.string.ai_reply_feedback_mark,
        )
        ReplyActionSheetAction.BLOCK_USER -> stringResource(R.string.vp_cmt_act_block_user)
        ReplyActionSheetAction.BLOCK_COMMENT_KEYWORD -> stringResource(R.string.comment_block_add_keyword)
        ReplyActionSheetAction.BLOCK_COMMENT_NICKNAME -> stringResource(R.string.comment_block_add_nickname)
        ReplyActionSheetAction.REPORT -> stringResource(R.string.vp_cmt_act_report)
        ReplyActionSheetAction.CHECK_FRAUD -> stringResource(R.string.vp_cmt_act_check_fraud)
        ReplyActionSheetAction.TOGGLE_TOP -> topActionLabel.orEmpty()
    }
}

private fun isReplyActionDestructive(action: ReplyActionSheetAction): Boolean {
    return action == ReplyActionSheetAction.REPORT ||
        action == ReplyActionSheetAction.BLOCK_USER
}

internal fun resolveReplyCommentImageSaveToast(
    success: Boolean,
    context: android.content.Context? = null,
): String {
    return if (context != null) {
        context.getString(if (success) R.string.vp_cmt_img_saved else R.string.vp_cmt_img_save_failed)
    } else if (success) {
        "评论图片已保存到相册"
    } else {
        "保存评论图片失败"
    }
}

internal data class ReplyVideoReference(
    val bvid: String,
    val navigationUrl: String
)

internal fun resolveReplyVideoReference(text: String): ReplyVideoReference? {
    val trimmed = text.trim()
    if (trimmed.isEmpty()) return null

    val parsed = BilibiliUrlParser.parse(trimmed)
    val bvid = parsed.bvid?.takeIf { it.isNotBlank() } ?: return null
    val standaloneReference = trimmed.equals(bvid, ignoreCase = true) ||
        trimmed.startsWith("http://", ignoreCase = true) ||
        trimmed.startsWith("https://", ignoreCase = true) ||
        trimmed.startsWith("bilibili://", ignoreCase = true) ||
        trimmed.startsWith("b23.tv", ignoreCase = true) ||
        trimmed.startsWith("www.bilibili.com", ignoreCase = true) ||
        trimmed.startsWith("m.bilibili.com", ignoreCase = true)
    if (!standaloneReference) return null

    return ReplyVideoReference(
        bvid = bvid,
        navigationUrl = if (trimmed.equals(bvid, ignoreCase = true)) {
            resolveReplyVideoNavigationUrl(bvid)
        } else {
            normalizeReplyLink(trimmed)
        }
    )
}

internal fun resolveReplyVideoDisplayText(
    resolvedTitle: String?,
    fallbackText: String
): String = resolvedTitle?.trim().takeUnless { it.isNullOrEmpty() } ?: fallbackText.trim()

internal fun resolveReplyVideoNavigationUrl(bvid: String): String =
    "https://www.bilibili.com/video/$bvid"

internal fun resolveReplyTopicNavigationUrl(topic: String): String {
    val encoded = URLEncoder.encode(topic, StandardCharsets.UTF_8.name())
    return "bilibili://search?keyword=$encoded"
}

internal fun resolveReplyContentUrlNavigationUrl(
    rawToken: String,
    url: ReplyContentUrl
): String {
    val webUrl = normalizeReplyLink(url.url)
    val token = normalizeReplyLink(rawToken)
    // 动态/图文链接的 app_url_schema 偶尔会被服务端下发成 bilibili://video/{动态ID}。
    // 先保留可解析为动态的 Web URL，避免把动态 ID 当视频 aid 打开。
    listOf(webUrl, token).firstOrNull(::isReplyDynamicNavigationUrl)?.let { return it }
    // 服务端给商业链接附带的视频 schema 可能指向来源视频；有明确网页目标时优先保留。
    val webUri = runCatching { java.net.URI(webUrl) }.getOrNull()
    if (webUri?.scheme?.lowercase() in listOf("http", "https") &&
        !isBilibiliShortHost(webUri?.host)
    ) return webUrl
    // 路径已带视频 ID 的短链可以直接站内跳转，保留其原始目标和评论定位参数。
    listOf(webUrl, token).firstOrNull {
        isBilibiliShortWebLink(it) &&
            BilibiliNavigationTargetParser.parse(it) is BilibiliNavigationTarget.Video
    }?.let { return it }
    // 商业富链接可能提供宿主不支持的 app schema；不能让它覆盖可用的网页地址。
    val appSchema = url.appUrlSchema.trim()
    if (appSchema.isNotEmpty() &&
        BilibiliNavigationTargetParser.parse(appSchema) != null
    ) return appSchema
    listOf(webUrl, token, appSchema).firstOrNull { candidate ->
        val scheme = runCatching { java.net.URI(candidate).scheme }.getOrNull()
        scheme.equals("https", ignoreCase = true) || scheme.equals("http", ignoreCase = true)
    }?.let { return it }
    return listOf(webUrl, token).firstOrNull {
        BilibiliNavigationTargetParser.parse(it) != null
    } ?: listOf(appSchema, webUrl, token).firstOrNull { it.isNotEmpty() }.orEmpty()
}

private fun normalizeReplyLink(value: String): String =
    value.trim().let { if (it.startsWith("//")) "https:$it" else it }

private fun isReplyDynamicNavigationUrl(value: String): Boolean {
    val target = value.trim().takeIf { it.isNotEmpty() } ?: return false
    val parsed = BilibiliUrlParser.parse(target)
    return parsed.getVideoId() == null && parsed.getDynamicTargetId() != null
}

internal fun resolveReplyContentUrlDisplayText(
    rawToken: String,
    url: ReplyContentUrl
): String {
    return url.title.trim().takeIf { it.isNotEmpty() } ?: rawToken
}

internal fun resolveReplyContentUrlPrefixInlineId(rawToken: String): String {
    return "comment_url_prefix_${rawToken.hashCode()}"
}

internal fun isReplySearchKeywordUrl(
    rawToken: String,
    url: ReplyContentUrl
): Boolean {
    val candidates = sequenceOf(
        url.appUrlSchema,
        url.url,
        rawToken,
    ).map { it.trim() }.filter { it.isNotEmpty() }
    return candidates.any(::isBilibiliSearchTargetUrl)
}

private fun isBilibiliSearchTargetUrl(candidate: String): Boolean {
    val normalized = if (candidate.startsWith("//")) "https:$candidate" else candidate
    if (normalized.startsWith("bilibili://search", ignoreCase = true)) return true
    val uri = runCatching { java.net.URI(normalized) }.getOrNull() ?: return false
    val host = uri.host?.lowercase() ?: return false
    return host == "search.bilibili.com" ||
        ((host == "www.bilibili.com" || host == "m.bilibili.com") &&
            uri.path?.startsWith("/search", ignoreCase = true) == true)
}

internal data class ReplyLeadingRichTextReference(
    val label: String,
    val navigationUrl: String
)

internal fun resolveReplyNoteNavigationUrl(noteCvidStr: String): String {
    val cvid = noteCvidStr.trim().removePrefix("cv").toLongOrNull()?.takeIf { it > 0L }
    return if (cvid != null) "https://www.bilibili.com/read/cv$cvid" else ""
}

internal fun resolveReplyOpusNavigationUrl(opusId: Long): String {
    return if (opusId > 0L) "https://www.bilibili.com/opus/$opusId" else ""
}

internal fun resolveReplyLeadingRichTextReferences(
    content: ReplyContent?,
    noteCvidStr: String = "",
    noteLabel: String = "笔记 ",
): List<ReplyLeadingRichTextReference> {
    content ?: return emptyList()
    val noteUrl = content.richText.note?.clickUrl?.takeIf { it.isNotBlank() }
        ?: resolveReplyNoteNavigationUrl(noteCvidStr).takeIf { it.isNotBlank() }
    if (!noteUrl.isNullOrBlank()) {
        return listOf(ReplyLeadingRichTextReference(label = noteLabel, navigationUrl = noteUrl))
    }

    val opusUrl = resolveReplyOpusNavigationUrl(content.richText.opus?.opusId ?: 0L)
    return if (opusUrl.isNotBlank()) {
        listOf(ReplyLeadingRichTextReference(label = noteLabel, navigationUrl = opusUrl))
    } else {
        emptyList()
    }
}

internal fun resolveReplyVoteDisplayText(
    voteId: Long,
    title: String?,
    votePrefix: String = "投票: ",
): String {
    val cleanTitle = title?.trim().orEmpty()
    return if (cleanTitle.isNotEmpty()) "$votePrefix$cleanTitle" else "$votePrefix$voteId"
}

internal suspend fun resolveReplyVideoTitle(
    reference: ReplyVideoReference?,
    cache: MutableMap<String, String>,
    titleProvider: suspend (String) -> String?
): String? {
    reference ?: return null
    val cached = cache[reference.bvid]?.trim().takeUnless { it.isNullOrEmpty() }
    if (cached != null) return cached

    val resolved = titleProvider(reference.bvid)?.trim().takeUnless { it.isNullOrEmpty() }
    if (resolved != null) {
        cache[reference.bvid] = resolved
    }
    return resolved
}

internal fun buildRichCommentAnnotatedString(
    text: String,
    prefix: AnnotatedString? = null,
    renderableEmoteKeys: Set<String> = emptySet(),
    richUrls: Map<String, ReplyContentUrl> = emptyMap(),
    hideSearchKeywords: Boolean = true,
    atNameToMid: Map<String, Long> = emptyMap(),
    topics: Set<String> = emptySet(),
    voteTitle: String? = null,
    leadingReferences: List<ReplyLeadingRichTextReference> = emptyList(),
    maxTimestampSeconds: Long? = null,
    timestampsClickable: Boolean = true,
    color: Color = Color.Unspecified,
    timestampColor: Color = Color.Unspecified,
    urlColor: Color = Color.Unspecified,
    linkListener: LinkInteractionListener? = null,
    replyPrefixLabel: String = "回复 ",
    votePrefixLabel: String = "投票: ",
): AnnotatedString {
    return buildAnnotatedString {
        if (prefix != null) {
            append(prefix)
        }
        leadingReferences.forEach { reference ->
            if (reference.navigationUrl.isNotBlank()) {
                withLink(
                    commentLinkAnnotation(
                        payload = RICH_COMMENT_LINK_URL_PREFIX + reference.navigationUrl,
                        listener = linkListener,
                    )
                ) {
                    withStyle(SpanStyle(color = urlColor, fontWeight = FontWeight.Medium)) {
                        append(reference.label)
                    }
                }
            }
        }

        val replyMatch = REPLY_PREFIX_PATTERN.find(text)
        var startIndex = 0
        if (replyMatch != null) {
            val mention = replyMatch.groupValues[1]
            val mid = atNameToMid[mention.removePrefix("@")]
            withStyle(SpanStyle(color = color)) { append(replyPrefixLabel) }
            // 回复前缀中的 @ 与正文提及共用强调色；只有有效用户 ID 才附加跳转。
            withStyle(SpanStyle(color = urlColor, fontWeight = FontWeight.Medium)) {
                if (mid != null && mid > 0L) {
                    withLink(commentLinkAnnotation(
                        payload = RICH_COMMENT_LINK_USER_PREFIX + mid,
                        listener = linkListener,
                    )) { append(mention) }
                } else {
                    append(mention)
                }
            }
            withStyle(SpanStyle(color = color)) { append(replyMatch.groupValues[2]) }
            startIndex = replyMatch.range.last + 1
        }

        val remainingText = text.substring(startIndex)

        data class MatchInfo(
            val range: IntRange,
            val type: String,
            val value: String,
            val seconds: Long = 0L,
            val annotation: String = value,
            val displayText: String = value,
            val inlineContentId: String? = null,
            val priority: Int = 5
        )

        val allMatches = mutableListOf<MatchInfo>()

        fun addExactTokenMatch(
            token: String,
            type: String,
            annotation: String = token,
            displayText: String = token,
            inlineContentId: String? = null,
            priority: Int = 0
        ) {
            if (token.isBlank()) return
            var searchStart = 0
            while (searchStart < remainingText.length) {
                val index = remainingText.indexOf(token, startIndex = searchStart)
                if (index < 0) break
                allMatches.add(
                    MatchInfo(
                        range = index until index + token.length,
                        type = type,
                        value = token,
                        annotation = annotation,
                        displayText = displayText,
                        inlineContentId = inlineContentId,
                        priority = priority
                    )
                )
                searchStart = index + token.length
            }
        }

        richUrls.forEach { (token, url) ->
            if (hideSearchKeywords && isReplySearchKeywordUrl(token, url)) return@forEach
            val navigationUrl = resolveReplyContentUrlNavigationUrl(token, url)
            val displayText = resolveReplyContentUrlDisplayText(token, url)
            val inlineContentId = url.prefixIcon.takeIf { it.isNotBlank() }?.let {
                resolveReplyContentUrlPrefixInlineId(token)
            }
            // 正文已换成标题、原文 token 不在时，仍把标题区间标成同一个跳转。
            val tokenInMessage = token.isNotEmpty() && remainingText.contains(token)
            val title = url.title.trim()
            val linkToken = if (tokenInMessage) token else title
            if (linkToken.isNotEmpty() && (tokenInMessage || linkToken != token)) {
                addExactTokenMatch(
                    token = linkToken,
                    type = "rich_url",
                    annotation = navigationUrl,
                    displayText = displayText,
                    inlineContentId = inlineContentId,
                    priority = 0
                )
            }
        }

        atNameToMid.forEach { (name, mid) ->
            if (mid > 0L) {
                addExactTokenMatch(
                    token = "@$name",
                    type = "user",
                    annotation = mid.toString(),
                    priority = 0
                )
            }
        }

        topics.forEach { topic ->
            addExactTokenMatch(
                token = "#$topic#",
                type = "topic",
                annotation = topic,
                priority = 0
            )
        }

        EMOTE_TOKEN_PATTERN.findAll(remainingText).forEach { match ->
            allMatches.add(MatchInfo(match.range, "emote", match.value, priority = 1))
        }

        COMMENT_TIMESTAMP_PATTERN.findAll(remainingText).forEach { match ->
            if (!timestampsClickable) return@forEach
            val totalSeconds = parseCommentTimestampSeconds(match) ?: return@forEach
            if (maxTimestampSeconds != null && totalSeconds > maxTimestampSeconds) return@forEach
            allMatches.add(MatchInfo(match.range, "timestamp", match.value, totalSeconds, priority = 2))
        }

        COMMENT_VOTE_PATTERN.findAll(remainingText).forEach { match ->
            val voteId = match.groupValues.getOrNull(1)?.toLongOrNull() ?: return@forEach
            allMatches.add(
                MatchInfo(
                    range = match.range,
                    type = "vote",
                    value = match.value,
                    annotation = voteId.toString(),
                    displayText = resolveReplyVoteDisplayText(voteId, voteTitle, votePrefixLabel),
                    priority = 2
                )
            )
        }

        COMMENT_URL_PATTERN.findAll(remainingText).forEach { match ->
            allMatches.add(MatchInfo(match.range, "url", match.value, priority = 3))
        }

        COMMENT_INLINE_BVID_PATTERN.findAll(remainingText).forEach { match ->
            val bvid = BilibiliUrlParser.parse(match.value).bvid?.takeIf { it.isNotBlank() } ?: return@forEach
            allMatches.add(
                MatchInfo(
                    range = match.range,
                    type = "video",
                    value = match.value,
                    annotation = resolveReplyVideoNavigationUrl(bvid),
                    priority = 4
                )
            )
        }

        COMMENT_INLINE_ARTICLE_ID_PATTERN.findAll(remainingText).forEach { match ->
            val prefix = match.groupValues[1].lowercase()
            val id = match.groupValues[2].toLongOrNull()?.takeIf { it > 0L } ?: return@forEach
            val targetUrl = if (prefix == "rl") {
                "https://www.bilibili.com/read/readlist/rl$id"
            } else {
                "https://www.bilibili.com/read/cv$id"
            }
            allMatches.add(
                MatchInfo(
                    range = match.range,
                    type = "url",
                    value = match.value,
                    annotation = targetUrl,
                    priority = 4
                )
            )
        }

        allMatches.sortWith(compareBy<MatchInfo> { it.range.first }.thenBy { it.priority })

        var lastIndex = 0
        allMatches.forEach { matchInfo ->
            if (lastIndex < matchInfo.range.first) {
                append(remainingText.substring(lastIndex, matchInfo.range.first))
            }
            if (matchInfo.range.first >= lastIndex) {
                when (matchInfo.type) {
                    "emote" -> {
                        if (matchInfo.value in renderableEmoteKeys) {
                            appendInlineContent(id = matchInfo.value, alternateText = matchInfo.value)
                        } else {
                            append(matchInfo.value)
                        }
                    }

                    "timestamp" -> {
                        withLink(
                            commentLinkAnnotation(
                                payload = RICH_COMMENT_LINK_TS_PREFIX + matchInfo.seconds,
                                listener = linkListener,
                            )
                        ) {
                            withStyle(SpanStyle(color = timestampColor, fontWeight = FontWeight.Medium)) {
                                append(matchInfo.value)
                            }
                        }
                    }

                    "user" -> {
                        withLink(
                            commentLinkAnnotation(
                                payload = RICH_COMMENT_LINK_USER_PREFIX + matchInfo.annotation,
                                listener = linkListener,
                            )
                        ) {
                            withStyle(SpanStyle(color = urlColor, fontWeight = FontWeight.Medium)) {
                                append(matchInfo.value)
                            }
                        }
                    }

                    "topic" -> {
                        withLink(
                            commentLinkAnnotation(
                                payload = RICH_COMMENT_LINK_TOPIC_PREFIX + matchInfo.annotation,
                                listener = linkListener,
                            )
                        ) {
                            withStyle(SpanStyle(color = urlColor, fontWeight = FontWeight.Medium)) {
                                append(matchInfo.value)
                            }
                        }
                    }

                    "vote" -> {
                        withLink(
                            commentLinkAnnotation(
                                payload = RICH_COMMENT_LINK_VOTE_PREFIX + matchInfo.annotation,
                                listener = linkListener,
                            )
                        ) {
                            withStyle(SpanStyle(color = urlColor, fontWeight = FontWeight.Medium)) {
                                append(matchInfo.displayText)
                            }
                        }
                    }

                    "url",
                    "rich_url",
                    "video" -> {
                        withLink(
                            commentLinkAnnotation(
                                payload = RICH_COMMENT_LINK_URL_PREFIX + matchInfo.annotation,
                                listener = linkListener,
                            )
                        ) {
                            withStyle(SpanStyle(color = urlColor, textDecoration = TextDecoration.Underline)) {
                                if (matchInfo.inlineContentId != null) {
                                    appendInlineContent(id = matchInfo.inlineContentId, alternateText = " ")
                                }
                                append(matchInfo.displayText)
                            }
                        }
                    }
                }
                lastIndex = matchInfo.range.last + 1
            }
        }

        if (lastIndex < remainingText.length) {
            append(remainingText.substring(lastIndex))
        }
    }
}

internal fun resolveVisibleSubReplies(
    replies: List<ReplyItem>?,
    expanded: Boolean,
    collapsedLimit: Int = COLLAPSED_SUB_REPLY_PREVIEW_LIMIT
): List<ReplyItem> {
    val previewReplies = replies.orEmpty()
    val limit = normalizeCollapsedSubReplyPreviewLimit(collapsedLimit)
    return if (expanded) previewReplies else previewReplies.take(limit)
}

internal fun resolveInitialSubReplyPreviewExpanded(
    @Suppress("UNUSED_PARAMETER") previewReplyCount: Int
): Boolean = false

internal fun shouldShowInlineSubReplyToggle(
    previewReplyCount: Int,
    collapsedLimit: Int = COLLAPSED_SUB_REPLY_PREVIEW_LIMIT
): Boolean = previewReplyCount > normalizeCollapsedSubReplyPreviewLimit(collapsedLimit)

internal fun resolveInlineSubReplyToggleLabel(
    expanded: Boolean,
    collapseLabel: String = "收起回复",
    expandLabel: String = "展开回复",
): String {
    return if (expanded) collapseLabel else expandLabel
}

internal data class FanGroupTagVisual(
    val fanNumber: String,
    val cardBgImageUrl: String?,
    val fanColorHex: String = ""
)

internal fun resolveSailingFan(cardBgs: List<ReplySailingCardBg>): ReplySailingFan? {
    return cardBgs.asSequence()
        .mapNotNull { it.fan }
        .firstOrNull { it.numDesc.isNotBlank() || it.number > 0 }
}

internal fun resolveSailingDecorationImage(cardBgs: List<ReplySailingCardBg>): String? {
    return cardBgs.asSequence()
        .map { it.image }
        .firstOrNull { it.isNotBlank() }
}

internal fun resolveFanGroupDecorationCardBgs(member: ReplyMember): List<ReplySailingCardBg> {
    return listOfNotNull(
        member.userSailingV2?.cardBgWithFocus,
        member.userSailing?.cardBgWithFocus,
        member.userSailingV2?.cardBg,
        member.userSailing?.cardBg
    )
}

/**
 * 评论接口会同时携带传统 [ReplyMember.pendant] 与 user_sailing 的新挂件。
 * 优先使用 v2 的增强帧，能保留官方透明挂件的完整轮廓；旧字段作为兼容回退。
 */
internal fun resolveReplyMemberPendantImage(member: ReplyMember): String? {
    return sequenceOf(
        member.userSailingV2?.pendant,
        member.userSailing?.pendant,
        member.pendant
    )
        .flatMap { pendant ->
            sequenceOf(
                pendant?.imageEnhanceFrame,
                pendant?.imageEnhance,
                pendant?.image
            )
        }
        .map(::normalizeHttpImageUrl)
        .firstOrNull { it.isNotBlank() }
}

internal fun resolveFanGroupTagVisual(
    fan: ReplySailingFan?,
    cardBgImage: String?,
    fanColorHex: String? = null
): FanGroupTagVisual? {
    fan ?: return null
    val fanNumber = fan.numDesc.ifBlank {
        if (fan.number > 0) fan.number.toString().padStart(6, '0') else ""
    }
    if (fanNumber.isBlank()) return null
    return FanGroupTagVisual(
        fanNumber = fanNumber,
        cardBgImageUrl = cardBgImage?.takeIf { it.isNotBlank() },
        fanColorHex = fanColorHex?.takeIf { it.isNotBlank() } ?: fan.color
    )
}

internal fun resolveFanGroupLabelText(fanNumber: String): String {
    val digits = fanNumber.filter(Char::isDigit)
    if (digits.isBlank()) return ""
    return "CO.${digits.padStart(6, '0')}"
}

internal fun resolveFanGroupNumberText(fanNumber: String): String {
    val digits = fanNumber.filter(Char::isDigit)
    return digits.takeIf { it.isNotBlank() }?.padStart(6, '0').orEmpty()
}

internal fun resolveFanGroupLabelTextColor(
    fanColorHex: String?,
    backgroundColor: Color,
    fallbackColor: Color,
    minimumContrast: Float = 4.5f
): Color {
    val candidate = parseHexColorOrNull(fanColorHex) ?: return fallbackColor
    return if (calculateContrastRatio(candidate, backgroundColor) >= minimumContrast) {
        candidate
    } else {
        fallbackColor
    }
}

internal fun resolveFanGroupVisualFromMemberAndSailing(
    member: ReplyMember,
    cardBgs: List<ReplySailingCardBg>
): FanGroupTagVisual? {
    val sailingFan = resolveSailingFan(cardBgs)
    val legacyNumber = member.garbCardNumber.trim()
    val sailingNumber = sailingFan?.numDesc?.ifBlank {
        if (sailingFan.number > 0) sailingFan.number.toString().padStart(6, '0') else ""
    }.orEmpty()
    val fanNumber = when {
        sailingNumber.isNotBlank() -> sailingNumber
        legacyNumber.isNotBlank() -> legacyNumber
        else -> ""
    }
    if (fanNumber.isBlank()) return null

    val image = when {
        member.garbCardImageWithFocus.isNotBlank() -> member.garbCardImageWithFocus
        member.garbCardImage.isNotBlank() -> member.garbCardImage
        else -> resolveSailingDecorationImage(cardBgs).orEmpty()
    }
    val fanColorHex = member.garbCardFanColor
        .takeIf { it.isNotBlank() }
        ?: sailingFan?.color
        ?: ""

    return FanGroupTagVisual(
        fanNumber = fanNumber,
        cardBgImageUrl = image.takeIf { it.isNotBlank() },
        fanColorHex = fanColorHex
    )
}

internal fun resolveReplyPreviewTextContent(
    item: ReplyItem,
    isLiked: Boolean = item.action == 1,
    onLikeClick: (() -> Unit)? = null,
    onReplyClick: (() -> Unit)? = null,
    detailedTimeEnabled: Boolean = false,
    commentTimeFormatter: (Long, Boolean) -> String = { ts, detailed -> FormatUtils.formatCommentTime(timestampSeconds = ts, detailedTimeEnabled = detailed) },
): ImagePreviewTextContent {
    val originalSizeLabels = item.content.pictures.orEmpty().map { picture ->
        resolveCommentImageOriginalSizeLabel(picture.imgSize.takeIf { it > 0f })
    }
    return ImagePreviewTextContent(
        headline = item.member.uname,
        body = item.content.message,
        placement = ImagePreviewTextPlacement.TOP_BAR,
        commentContext = ImagePreviewCommentContext(
            replyId = item.rpid,
            authorName = item.member.uname,
            avatarUrl = item.member.avatar,
            timeText = commentTimeFormatter(item.ctime, detailedTimeEnabled),
            body = item.content.message,
            originalSizeLabels = originalSizeLabels,
            likeCount = item.like,
            liked = isLiked,
            onLikeClick = onLikeClick,
            onReplyClick = onReplyClick
        )
    )
}

//  优化后的颜色常量 (使用 MaterialTheme 替代硬编码)
// private val SubReplyBgColor = Color(0xFFF7F8FA)  // OLD
// private val TextSecondaryColor = Color(0xFF9499A0)  // OLD
// private val TextTertiaryColor = Color(0xFFB2B7BF)   // OLD

@Composable
fun ReplyHeader(count: Int) {
    val lfmtContext = androidx.compose.ui.platform.LocalContext.current
    Row(
        modifier = Modifier
        .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppText(
            text = stringResource(R.string.vp_cmt_tab_comments),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = AppContentColors.primaryText()
        )
        Spacer(modifier = Modifier.width(8.dp))
        AppText(
            text = com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(lfmtContext, count.toLong()),
            style = MaterialTheme.typography.bodyMedium,
            color = AppContentColors.secondaryText()
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReplyItemView(
    modifier: Modifier = Modifier,
    item: ReplyItem,
    upMid: Long = 0,
    showUpFlag: Boolean = false,
    isPinned: Boolean = false,
    emoteMap: Map<String, String> = emptyMap(),
    lightweightMode: Boolean = false,
    showIdentityDecorations: Boolean = true,
    onClick: () -> Unit,
    onSubClick: (ReplyItem, Long) -> Unit,
    onTimestampClick: ((Long) -> Unit)? = null,
    onImagePreview: ((List<String>, Int, ImagePreviewSourceAnchor?, ImagePreviewTextContent?) -> Unit)? = null,
    isLiked: Boolean = item.action == 1,
    onLikeClick: (() -> Unit)? = null,
    isHated: Boolean = item.action == 2,
    onHateClick: (() -> Unit)? = null,
    onReplyClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    onDeleteClick: (() -> Unit)? = null,
    onCheckFraudClick: (() -> Unit)? = null,
    onReportClick: ((Int) -> Unit)? = null,
    canToggleTop: Boolean = false,
    onToggleTopClick: (() -> Unit)? = null,
    location: String? = item.replyControl?.location,
    onUrlClick: ((String) -> Unit)? = null,
    maxTimestampMs: Long? = null,
    hideSubPreview: Boolean = false,
    animateSupplementedSubReplies: Boolean = false,
    // Thread detail reuses this row in every material; defaults keep native main-list behavior.
    containerColor: Color = Color.Unspecified,
    onConversationClick: (() -> Unit)? = null,
    // A thread root shares its lazy item with the section header; its avatar must stop above it.
    boundAvatarToItem: Boolean = false,
    // Independent opt-in for comment lists, in every material style.
    // Null preserves the native MD3/Miuix layout and all other comment callers.
    avatarListState: LazyListState? = null,
    avatarItemKey: Any = item.rpid,
    enableAiFeedback: Boolean = false,
    threadReplyToName: String? = null,
    threadParentUnavailable: Boolean = false,
    isThreadRow: Boolean = false,
    threadBranchAction: (@Composable () -> Unit)? = null,
    onAvatarClick: (String) -> Unit
) {
    if (item.localCommentBlocked) {
        val start = if (isThreadRow) resolveReplyItemLayoutPolicy().dividerStartPaddingDp.dp else 16.dp
        Column(modifier.fillMaxWidth().padding(start = start, end = 16.dp)) {
            AppText(
                text = stringResource(R.string.comment_block_hidden),
                modifier = Modifier.padding(vertical = 12.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = AppContentColors.secondaryText(),
            )
            threadBranchAction?.invoke()
        }
        return
    }
    val lfmtContext = androidx.compose.ui.platform.LocalContext.current
    val replyShareContext = com.android.purebilibili.feature.share.LocalReplyShareContext.current
    var showImagePreview by remember(item.oid, item.rpid) { mutableStateOf(false) }
    if (showImagePreview) {
        com.android.purebilibili.feature.share.ShareImagePreviewSheet(
            document = com.android.purebilibili.feature.share.replyShareDocument(item, replyShareContext, emoteMap),
            onDismiss = { showImagePreview = false },
        )
    }
    val appearance = rememberVideoCommentAppearance()
    val context = LocalContext.current
    val detailedCommentTimeEnabled = LocalDetailedCommentTimeEnabled.current
    val isUpComment = upMid > 0 && item.mid == upMid
    val showResolvedIdentityDecorations = shouldShowReplyIdentityDecorations(showIdentityDecorations)
    // 右上角菜单的全局开关只控制"回复"快捷按钮本身，楼中楼预览不受影响。
    val replyButtonVisible = com.android.purebilibili.core.ui.LocalCommentReplyPreviewVisible.current
    val hasFilteredBody = item.aiBotFolded || item.repeatedReplyFolded
    var filteredBodyExpanded by remember(item.rpid, hasFilteredBody) { mutableStateOf(false) }
    val collapseFilteredBody = hasFilteredBody && !filteredBodyExpanded
    val showSubPreview = !collapseFilteredBody && shouldShowReplySubPreview(
        hideSubPreview = hideSubPreview,
        lightweightMode = lightweightMode
    )
    val previewLikesEnabled = com.android.purebilibili.core.ui.LocalSubReplyPreviewLikesEnabled.current
    val preview = rememberReplyPreviewState(item = item, enabled = showSubPreview, upMid = upMid)
    val previewReactions = com.android.purebilibili.feature.video.viewmodel.LocalReplyPreviewReactions.current
    val reaction = previewReactions?.reaction(item, preview.account)
    val effectiveIsLiked = reaction?.let { it.action == 1 } ?: isLiked
    val effectiveIsHated = reaction?.let { it.action == 2 } ?: isHated
    val onLikeConfirmed = rememberCommentLikeFeedback()
    val reactionError: (String) -> Unit = { message ->
        AppStatusPillBus.showOrToast(context.applicationContext, message)
    }
    val effectiveOnLikeClick = if (reaction != null && previewReactions != null) {
        { previewReactions.react(item, preview.account, true, reactionError, onLikeConfirmed) }
    } else onLikeClick
    val effectiveOnHateClick = if (reaction != null && previewReactions != null) {
        { previewReactions.react(item, preview.account, false, reactionError) }
    } else onHateClick
    val collapsedSubReplyPreviewLimit = preview.collapsedLimit
    val previewReplies = preview.replies
    val previewRoot = remember(item, previewReplies) {
        if (item.replies.orEmpty() == previewReplies) item else item.copy(replies = previewReplies)
    }
    val localEmoteMap = rememberReplyEmoteUrls(item.content, emoteMap)
    val commentIpLocationEnabled = com.android.purebilibili.core.ui.LocalCommentIpLocationEnabled.current
    val commentSexEnabled = com.android.purebilibili.core.ui.LocalCommentSexEnabled.current
    val ipLocationFormat = stringResource(R.string.vp_cmt_ip_location)
    val locationBadgeLabel = remember(location, commentIpLocationEnabled) {
        if (commentIpLocationEnabled) resolveReplyLocationBadgeLabel(location) else null
    }
    val sexBadgeLabel = remember(item.member.sex, commentSexEnabled) {
        if (commentSexEnabled) com.android.purebilibili.core.util.resolveUserSexLabel(item.member.sex) else null
    }
    val commentTimeText = remember(item.ctime, detailedCommentTimeEnabled) {
        com.android.purebilibili.core.util.LocalizedFormatUtils.formatCommentTime(
            lfmtContext,
            timestampSeconds = item.ctime,
            detailedTimeEnabled = detailedCommentTimeEnabled,
        )
    }
    val showTopBadge = shouldShowReplyTopBadge(item = item, isPinned = isPinned)
    val layoutPolicy = remember { resolveReplyItemLayoutPolicy() }
    // 充电专属评论：优先取服务端 charged_desc，兜底识别 cardLabels 中的“充电”标签
    val chargedLabel = remember(item.replyControl, item.cardLabels) {
        resolveChargedReplyLabel(item)
    }
    val contentPrefix = remember(showTopBadge, chargedLabel) {
        if (!showTopBadge && chargedLabel == null) {
            null
        } else {
            buildAnnotatedString {
                if (showTopBadge) {
                    appendInlineContent(COMMENT_INLINE_TOP_BADGE_ID, "TOP")
                    append(" ")
                }
                if (chargedLabel != null) {
                    appendInlineContent(COMMENT_INLINE_CHARGED_BADGE_ID, chargedLabel)
                    append(" ")
                }
            }
        }
    }
    val upLikedLabel = stringResource(R.string.vp_cmt_up_liked)
    val specialLabelText = remember(item.cardLabels, showUpFlag, item.upAction, upLikedLabel, lightweightMode) {
        if (!shouldShowReplySpecialLabel(lightweightMode)) return@remember null
        resolveReplySpecialLabelText(
            cardLabels = item.cardLabels,
            showUpFlag = showUpFlag,
            upAction = item.upAction,
            upLikedLabel = upLikedLabel,
        )
    }
    val showCreatorLike = specialLabelText == upLikedLabel || specialLabelText == SERVER_UP_LIKED_LABEL
    val displayLikeCount = reaction?.likeCount ?: resolveReplyDisplayLikeCount(
        baseLikeCount = item.like,
        initialAction = item.action,
        isLiked = effectiveIsLiked,
    )
    val fansDetail = if (showResolvedIdentityDecorations) {
        item.member.fansDetail?.takeIf { it.medalName.isNotBlank() && it.level > 0 }
    } else {
        null
    }
    val nameplateImage = if (showResolvedIdentityDecorations) {
        item.member.nameplate?.imageSmall?.takeIf { it.isNotBlank() }
    } else {
        null
    }
    val fanGroupVisual = remember(item.member, showResolvedIdentityDecorations) {
        if (showResolvedIdentityDecorations) {
            val sailingCardBgs = resolveFanGroupDecorationCardBgs(item.member)
            resolveFanGroupVisualFromMemberAndSailing(
                member = item.member,
                cardBgs = sailingCardBgs
            )
        } else {
            null
        }
    }
    val biliPaiDecoration = fanGroupVisual
    val replyOfficialBadge = remember(item.member.officialVerify) {
        resolveOfficialVerifyBadge(
            type = item.member.officialVerify.type,
            desc = item.member.officialVerify.desc,
            compact = true
        )
    }
    var isSubPreviewExpanded by remember(item.rpid, previewReplies) {
        mutableStateOf(
            resolveInitialSubReplyPreviewExpanded(
                previewReplyCount = previewReplies.size
            )
        )
    }
    val visibleSubReplies = remember(previewReplies, isSubPreviewExpanded, collapsedSubReplyPreviewLimit) {
        resolveVisibleSubReplies(
            replies = previewReplies,
            expanded = isSubPreviewExpanded,
            collapsedLimit = collapsedSubReplyPreviewLimit
        )
    }
    val threadReplyCount = remember(item.count, item.rcount, item.replies, previewReplies) {
        maxOf(resolveReplyThreadCount(item), previewReplies.size)
    }
    val showSubReplySummary = shouldShowSubReplyPreviewSummary(
        replyCount = threadReplyCount,
        previewReplyCount = previewReplies.size,
    )
    val showInlineSubReplyToggle = !showSubReplySummary && shouldShowInlineSubReplyToggle(
        previewReplyCount = previewReplies.size,
        collapsedLimit = collapsedSubReplyPreviewLimit,
    )
    val hasUpSubReply = remember(item.replyControl?.upReply, previewReplies, upMid) {
        item.replyControl?.upReply == true || (upMid > 0 && previewReplies.any { it.mid == upMid })
    }
    val subReplySummaryLabel = stringResource(
        if (hasUpSubReply) R.string.vp_cmt_sub_summary_with_up else R.string.vp_cmt_sub_summary,
        threadReplyCount.coerceAtLeast(0),
    )
    val openThreadFromRootClick = remember(hideSubPreview, previewRoot) {
        !hideSubPreview && shouldOpenReplyThreadFromRootClick(previewRoot)
    }
    val primaryTapTarget = resolveReplyPrimaryTapTarget(
        hasReplyAction = onReplyClick != null,
        hasThread = openThreadFromRootClick,
    )
    val primaryTap = appActionWithFeedback {
        when (primaryTapTarget) {
            ReplyPrimaryTapTarget.Reply -> onReplyClick?.invoke()
            ReplyPrimaryTapTarget.Thread -> onSubClick(previewRoot, 0L)
            ReplyPrimaryTapTarget.Default -> onClick()
        }
    }
    val copyToClipboard = rememberClipboardCopyHandler()
    val blockedUpRepository = remember { BlockedUpRepository.getInstance(context) }
    var showActionSheet by remember(item.rpid) { mutableStateOf(false) }
    var actionSheetFromLongPress by remember(item.rpid) { mutableStateOf(false) }
    val glassActionsAvailable = com.android.purebilibili.core.ui.components.appGlassMenuAvailable()
    val actionButtonSource = if (glassActionsAvailable) {
        com.android.purebilibili.core.ui.components.rememberAppGlassMenuSource(
            recording = showActionSheet && !actionSheetFromLongPress,
        )
    } else {
        null
    }
    var actionSource by remember(item.rpid) { mutableStateOf<com.android.purebilibili.core.ui.components.AppGlassMenuSource?>(null) }
    var actionAnchor by remember(item.rpid) { mutableStateOf<Rect?>(null) }
    val actionCoordinates = remember(item.rpid) { arrayOfNulls<androidx.compose.ui.layout.LayoutCoordinates>(1) }
    val actionPressPosition = remember(item.rpid) { arrayOfNulls<androidx.compose.ui.geometry.Offset>(1) }
    val actionPressRelay = remember(item.rpid) { arrayOfNulls<com.android.purebilibili.core.ui.components.AppSingleChoicePopupPress>(1) }
    var actionCarriedPress by remember(item.rpid) { mutableStateOf<com.android.purebilibili.core.ui.components.AppSingleChoicePopupPress?>(null) }

    val openButtonActions = {
        actionSheetFromLongPress = false
        actionCarriedPress = null
        actionSource = actionButtonSource
        actionAnchor = null
        showActionSheet = true
    }
    val openLongPressActions = com.android.purebilibili.core.ui.components.appLongClickWithFeedback(onLongClick = {
        onLongClick?.invoke()
        actionSheetFromLongPress = true
        actionSource = null
        actionCarriedPress = actionPressRelay[0]
        val point = actionPressPosition[0] ?: actionCoordinates[0]?.boundsInWindow()?.center
        actionAnchor = point?.let { Rect(it, androidx.compose.ui.geometry.Size(1f, 1f)) }
        showActionSheet = true
    })
    var showFreeCopyDialog by remember(item.rpid) { mutableStateOf(false) }
    var showReportDialog by remember(item.rpid) { mutableStateOf(false) }
    // [新增] 评论翻译状态：结果由会话级 ReplyTranslationViewModel 缓存，开关只切换显示不重复请求。
    val replyTranslation = com.android.purebilibili.feature.video.viewmodel.LocalReplyTranslation.current
    val canTranslate = remember(item.replyControl?.translationSwitch, item.content.message, item.oid, item.rpid) {
        shouldOfferCommentTranslation(item.replyControl?.translationSwitch, item.content.message, item.oid, item.rpid)
    }
    val translationState = replyTranslation?.state(item)
    val translatedMessage = translationState?.takeIf { it.visible }?.text
    val isTranslating = replyTranslation?.isTranslating(item) == true
    // [新增] 点踩折叠：已点踩的评论正文收起为一行，点击展开；取消点踩自动恢复
    var hatedBodyExpanded by remember(item.rpid, effectiveIsHated) { mutableStateOf(false) }
    val collapseHatedBody = effectiveIsHated && !hatedBodyExpanded
    var hatePromptHandled by remember(item.rpid) { mutableStateOf(false) }
    // 点踩和挂机识别共用正文的高度变化。
    val bodyCollapseMotionEnabled = !hasFilteredBody || (
        LocalAppThemeConfig.current.uiEntranceAnimationEnabled &&
            LocalComponentMotionEnabled.current && !LocalSystemReduceMotion.current
        )
    val bodyCollapseSpring: SpringSpec<androidx.compose.ui.unit.IntSize> =
        com.android.purebilibili.core.ui.motion.softLandingSpring()
    val displayMessage = remember(translatedMessage, item.content.message) {
        translatedMessage ?: item.content.message
    }
    val copyText = remember(item.content.message) { item.content.message.trim() }
    var activeVoteId by remember(item.rpid) { mutableStateOf<Long?>(null) }
    val openVote: (Long) -> Unit = { voteId -> if (voteId > 0L) activeVoteId = voteId }
    activeVoteId?.let { voteId ->
        com.android.purebilibili.feature.dynamic.components.DynamicVoteDialog(
            voteId = voteId,
            dynamicId = "",
            onDismiss = { activeVoteId = null },
        )
    }
    val replyMemberMid = remember(item.member.mid, item.mid) { resolveReplyMemberMid(item) }
    val openAuthor = { if (replyMemberMid > 0L) onAvatarClick(replyMemberMid.toString()) }
    val authorHeader = rememberSystemWindowNavigationControl(
        BiliPaiNavKey.Space(replyMemberMid),
        AppShapes.container(ContainerLevel.Card),
        openAuthor,
    )
    fun requestSaveReplyCommentImage() { showImagePreview = true }

    fun shareReplyComment() {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, context.getString(R.string.vp_cmt_act_share))
            putExtra(Intent.EXTRA_TEXT, buildReplyCommentShareText(item, replyShareContext, context.getString(R.string.vp_cmt_unknown_user)))
        }
        context.startActivity(Intent.createChooser(sendIntent, context.getString(R.string.vp_cmt_act_share)))
    }
    fun blockReplyUser() {
        val appContext = context.applicationContext
        val uname = item.member.uname
        val avatar = item.member.avatar
        com.android.purebilibili.core.coroutines.AppScope.mainScope.launch {
            val result = blockedUpRepository.blockUpWithBilibiliSync(
                mid = replyMemberMid,
                name = uname,
                face = avatar,
                relationSource = BlockedUpRelationSource.COMMENT
            )
            AppStatusPillBus.showOrToast(
                context = appContext,
                message = result.message,
                action = if (result.localChanged) {
                    AppStatusPillAction("撤销") {
                        com.android.purebilibili.core.coroutines.AppScope.mainScope.launch {
                            val undoResult = blockedUpRepository.unblockUpWithBilibiliSync(replyMemberMid)
                            AppStatusPillBus.showOrToast(
                                context = appContext,
                                message = undoResult.message,
                                replaceKey = "block_up_$replyMemberMid",
                            )
                        }
                    }
                } else null,
                replaceKey = "block_up_$replyMemberMid",
            )
        }
    }

    var confirmBlockUser by remember(item.rpid) { mutableStateOf(false) }
    var editingBlockKeyword by remember(item.rpid) { mutableStateOf(false) }
    var editingBlockNickname by remember(item.rpid) { mutableStateOf(false) }

    if (showActionSheet) {
        val accountIdentity by TokenManager.accountIdentity.collectAsStateWithLifecycle()
        val canMarkAi = enableAiFeedback && replyMemberMid > 0L &&
            replyMemberMid != upMid && replyMemberMid != accountIdentity.mid
        ReplyActionSheet(
            actionReply = item,
            source = actionSource,
            carriedPress = actionCarriedPress,
            anchorBounds = actionAnchor,
            queryAuthorUid = replyMemberMid,
            canCheckFraud = onCheckFraudClick != null,
            // 楼中楼详情页的行也复用同一开关：控制其下方"回复"快捷按钮的显示。
            canToggleReplyPreview = true,
            canReport = onReportClick != null,
            canShare = shouldSupportReplyShare(item),
            canBlockUser = shouldShowReplyBlockUserAction(replyMemberMid, accountIdentity.mid),
            canCopyUsername = item.member.uname.isNotBlank(),
            topActionLabel = if (canToggleTop) resolveReplyTopActionLabel(showTopBadge, stringResource(R.string.vp_cmt_unpin), stringResource(R.string.vp_cmt_pin)) else null,
            allowedActions = if (actionSheetFromLongPress) LONG_PRESS_MENU_ACTIONS else null,
            onDismiss = { showActionSheet = false },
            onCopyAll = {
                copyToClipboard(copyText, context.getString(R.string.vp_cmt_label_content))
            },
            onFreeCopy = {
                showFreeCopyDialog = true
            },
            onCopyUsername = {
                copyToClipboard(item.member.uname, context.getString(R.string.vp_cmt_label_username))
            },
            onSave = {
                requestSaveReplyCommentImage()
            },
            onShare = {
                shareReplyComment()
            },
            onReply = {
                onReplyClick?.invoke() ?: onSubClick(previewRoot, 0L)
            },
            onBlockUser = {
                confirmBlockUser = true
            },
            onBlockCommentKeyword = if (item.content.message.isNotBlank()) {{ editingBlockKeyword = true }} else null,
            onBlockCommentNickname = if (item.member.uname.isNotBlank()) {{ editingBlockNickname = true }} else null,
            onAiFeedback = if (canMarkAi) { confirmed ->
                val appContext = context.applicationContext
                com.android.purebilibili.core.coroutines.AppScope.mainScope.launch {
                    ContentFilterRules.setAiReplyAuthorConfirmed(appContext, replyMemberMid, confirmed)
                    val message = if (confirmed) R.string.ai_reply_feedback_saved else R.string.ai_reply_feedback_removed
                    AppStatusPillBus.showOrToast(appContext, message)
                }
            } else null,
            onReport = {
                showReportDialog = true
            },
            onToggleTop = {
                onToggleTopClick?.invoke()
            },
            onCheckFraud = {
                onCheckFraudClick?.invoke()
            }
        )
    }

    if (editingBlockKeyword) {
        CommentBlockRuleEditor(
            type = CommentBlockRuleType.KEYWORD,
            initialValue = item.content.message.lineSequence().firstOrNull { it.isNotBlank() }.orEmpty(),
            singleKeyword = true,
            onDismiss = { editingBlockKeyword = false },
            onSave = { entries ->
                addCommentBlockRuleWithUndo(context, CommentBlockRuleType.KEYWORD, entries.single())
                editingBlockKeyword = false
            },
        )
    }

    if (editingBlockNickname) {
        CommentBlockRuleEditor(
            type = CommentBlockRuleType.NICKNAME,
            initialValue = item.member.uname.replace('\n', ' ').replace('\r', ' ').trim(),
            singleKeyword = true,
            quickEditorTitleRes = R.string.comment_block_add_nickname,
            quickEditorHintRes = R.string.comment_block_quick_nickname_hint,
            onDismiss = { editingBlockNickname = false },
            onSave = { entries ->
                addCommentBlockRuleWithUndo(context, CommentBlockRuleType.NICKNAME, entries.single())
                editingBlockNickname = false
            },
        )
    }

    if (showFreeCopyDialog) {
        TextSelectionBottomSheet(
            text = copyText,
            title = stringResource(R.string.vp_cmt_select_content),
            onDismiss = { showFreeCopyDialog = false }
        )
    }

    ReportReasonDialog(
        visible = showReportDialog,
        onDismiss = { showReportDialog = false },
        onReport = { reason ->
            onReportClick?.invoke(reason)
            showReportDialog = false
        }
    )

    if (confirmBlockUser) {
        com.android.purebilibili.core.ui.AppAlertDialog(
            onDismissRequest = { confirmBlockUser = false },
            title = { AppText(stringResource(R.string.vp_cmt_block_dialog_title)) },
            text = { AppText(stringResource(R.string.vp_cmt_block_dialog_msg, item.member.uname)) },
            confirmButton = {
                com.android.purebilibili.core.ui.AppDialogAction(
                    onClick = {
                        confirmBlockUser = false
                        hatePromptHandled = true
                        blockReplyUser()
                    },
                    tone = com.android.purebilibili.core.ui.AppDialogActionTone.DESTRUCTIVE,
                ) { AppText(stringResource(R.string.vp_cmt_confirm_block)) }
            },
            dismissButton = {
                com.android.purebilibili.core.ui.AppDialogAction(onClick = { confirmBlockUser = false }) { AppText(stringResource(R.string.common_cancel)) }
            },
        )
    }

    val avatarContentHeightPx = if (boundAvatarToItem && avatarListState != null) {
        remember(item.rpid) { mutableIntStateOf(0) }
    } else null

    Box(
        modifier = modifier
            .then(preview.visibilityModifier)
            .fillMaxWidth()
            .then(
                if (avatarContentHeightPx != null) {
                    Modifier.onSizeChanged { avatarContentHeightPx.intValue = it.height }
                } else Modifier
            )
            .commentAvatarRowBackground(
                color = if (containerColor == Color.Unspecified) appearance.panelColor else containerColor,
                pushEnabled = avatarListState != null,
                gutterWidth = layoutPolicy.horizontalPaddingDp.dp + NAGRAM_CHAT_AVATAR_SIZE_DP.dp,
            )
            .then(
                if (glassActionsAvailable) Modifier
                    .onGloballyPositioned { actionCoordinates[0] = it }
                    .pointerInput(item.rpid) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false,
                                pass = androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                            actionPressPosition[0] = actionCoordinates[0]?.localToWindow(down.position)
                            val press = com.android.purebilibili.core.ui.components.AppSingleChoicePopupPress()
                            actionPressRelay[0] = press
                            var moved = false
                            var cancelled = false
                            try {
                                while (true) {
                                    val event = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    val carrying = actionCarriedPress === press
                                    if (event.changes.any { it.id != down.id && it.pressed }) {
                                        cancelled = true
                                        press.cancel()
                                    }
                                    if (carrying) {
                                        event.changes.forEach { it.consume() }
                                        val point = actionCoordinates[0]?.localToWindow(change.position)
                                        moved = moved || (change.position - down.position).getDistance() > viewConfiguration.touchSlop
                                        if (!cancelled && point != null) {
                                            if (!change.pressed) {
                                                if (moved) press.move(point)
                                                press.release(point)
                                            }
                                            else if (moved) press.move(point)
                                        }
                                    }
                                    if (!change.pressed) break
                                }
                            } finally {
                                press.cancel()
                                if (actionPressRelay[0] === press) actionPressRelay[0] = null
                            }
                        }
                    }
                else Modifier
            )
            .appCombinedClickable(
                onClick = primaryTap,
                onLongClick = openLongPressActions
            )
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    top = ReplyItemTopPadding,
                    bottom = 2.dp,
                    start = layoutPolicy.horizontalPaddingDp.dp,
                    end = layoutPolicy.horizontalPaddingDp.dp
                )
        ) {
            // Avatar push owns avatar placement only. Keep author metadata, badges and
            // the trailing decoration in the same header slots as the native comment row.
            val headerEndPadding = resolveReplyItemHeaderEndPaddingDp(
                hasBiliPaiDecoration = biliPaiDecoration != null,
                policy = layoutPolicy,
            ).dp
            // Avatar push geometry is explicitly opt-in in every material style.
            // Disabled retains native avatar dimensions and narrow-window defaults.
            val compactReactionIcons = onConversationClick != null && onDeleteClick != null && maxWidth < 312.dp
            val pushAvatar = avatarListState != null
            val avatarSize = if (pushAvatar) NAGRAM_CHAT_AVATAR_SIZE_DP.dp else layoutPolicy.avatarSizeDp.dp
            val pushedContentHeightPx = if (avatarContentHeightPx == null) null else {
                { avatarContentHeightPx.intValue }
            }
            // Tree rails continue below the avatar, including between deep siblings.
            val startPadding = if (pushAvatar || isThreadRow) {
                avatarSize + layoutPolicy.avatarContentSpacingDp.dp
            } else {
                resolveReplyItemContentStartPaddingDp(maxWidth, layoutPolicy).dp
            }
            Column(modifier = Modifier.fillMaxWidth()) {
                // The face drawn here belongs to the author-row transition anchor.
                // Once push carries it away, the aligned overlay below takes over.
                Row(
                    modifier = Modifier.fillMaxWidth()
                        .padding(end = headerEndPadding)
                        .then(authorHeader.modifier),
                ) {
                    if (pushAvatar && avatarListState != null) {
                        val pushedListState = avatarListState
                        ReplyMemberAvatar(
                            member = item.member,
                            placeholderColor = appearance.placeholderColor,
                            lightweightMode = lightweightMode,
                            interactive = false,
                            modifier = Modifier
                                .size(avatarSize)
                                .drawWithContent {
                                    val atHeader = commentAvatarPushPlacement(
                                        pushedListState,
                                        avatarItemKey,
                                        10.dp,
                                        1.dp,
                                        pushedContentHeightPx,
                                        !boundAvatarToItem,
                                    ).y == 0
                                    if (atHeader) drawContent()
                                },
                            onClick = {},
                        )
                    } else {
                        ReplyMemberAvatar(
                            member = item.member,
                            placeholderColor = appearance.placeholderColor,
                            lightweightMode = lightweightMode,
                            modifier = Modifier.size(layoutPolicy.avatarSizeDp.dp),
                            onClick = authorHeader.onClick,
                        )
                    }

                    Spacer(modifier = Modifier.width(layoutPolicy.avatarContentSpacingDp.dp))

                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            // 用户名不挂长按复制：列表滑动时易误触连复制多个用户名。
                            // 需要时用评论长按菜单「复制用户名」。
                            AppText(
                                text = item.member.uname,
                                fontSize = VideoCommentTypographyTokens.author,
                                fontWeight = FontWeight.SemiBold,
                                color = resolveUpNameColor(
                                    vipStatus = item.member.vip?.vipStatus ?: 0,
                                    vipType = item.member.vip?.vipType ?: 0,
                                    // 用户名用主题强调色与正文区分层次，大会员保留专属粉色。
                                    onSurface = appearance.accentColor,
                                    secondary = com.android.purebilibili.core.ui.components.userVipPink(),
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                tapToCopyEnabled = false,
                                modifier = Modifier
                                    .weight(1f, fill = false)
                                    .appCombinedClickable(
                                        enabled = replyMemberMid > 0L,
                                        role = androidx.compose.ui.semantics.Role.Button,
                                        onClick = appActionWithFeedback(authorHeader.onClick),
                                        onLongClick = openLongPressActions,
                                    )
                            )

                            if (replyOfficialBadge != null) {
                                OfficialVerifyBadge(
                                    badge = replyOfficialBadge,
                                    compact = true
                                )
                            }

                            if (item.member.levelInfo.currentLevel > 0) {
                                UserLevelBadge(
                                    level = item.member.levelInfo.currentLevel,
                                    isSeniorMember = item.member.isSeniorMember == 1
                                )
                            }

                            if (isUpComment) {
                                UpTag()
                            }

                            if (fansDetail != null) {
                                FansMedalTag(detail = fansDetail)
                            }

                            if (!nameplateImage.isNullOrBlank()) {
                                NameplateTag(imageUrl = nameplateImage)
                            }
                        }

                        ReplyMetadataRow(
                            timeText = commentTimeText,
                            locationBadgeLabel = locationBadgeLabel,
                            locationAccessibilityText = locationBadgeLabel?.let { ipLocationFormat.format(it) },
                            sexBadgeLabel = sexBadgeLabel,
                            creatorLikeLabel = if (showCreatorLike) upLikedLabel else null,
                            secondaryTextColor = appearance.secondaryTextColor,
                        )
                    }
                }

                // Content
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (bodyCollapseMotionEnabled) Modifier.animateContentSize(animationSpec = bodyCollapseSpring)
                            else Modifier
                        )
                ) {
                    // 操作栏图标自带留白，正文上方多留一些间距。
                    Column(Modifier.padding(start = startPadding, top = 12.dp, bottom = 4.dp)) {
                    val threadParentLabel = when {
                        threadParentUnavailable -> stringResource(R.string.sub_reply_thread_parent_unavailable)
                        threadReplyToName != null && (collapseFilteredBody || collapseHatedBody ||
                            !hasThreadReplyPrefix(displayMessage, threadReplyToName)) ->
                            stringResource(R.string.sub_reply_thread_reply_to, threadReplyToName)
                        else -> null
                    }
                    if (threadParentLabel != null) {
                        AppText(
                            text = threadParentLabel,
                            fontSize = VideoCommentTypographyTokens.metadata,
                            color = appearance.secondaryTextColor,
                            modifier = Modifier.padding(bottom = 4.dp),
                        )
                    }
                    if (collapseFilteredBody || collapseHatedBody) {
                        AppText(
                            text = when {
                                !collapseFilteredBody -> stringResource(R.string.vp_cmt_disliked_expand)
                                item.aiBotFolded -> stringResource(R.string.ai_reply_filter_expand)
                                else -> stringResource(R.string.repeated_reply_expand)
                            },
                            fontSize = VideoCommentTypographyTokens.body,
                            color = appearance.secondaryTextColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .fillMaxWidth()
                                .appActionClickable {
                                    if (collapseFilteredBody) filteredBodyExpanded = true else hatedBodyExpanded = true
                                }
                                .padding(vertical = 2.dp)
                        )
                        if (!collapseFilteredBody && !hatePromptHandled) {
                            Row(
                                modifier = Modifier.padding(top = 2.dp),
                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                ReplyTextAction(
                                    label = stringResource(R.string.vp_cmt_block_this_user),
                                    appearance = appearance,
                                    onClick = { confirmBlockUser = true },
                                    icon = Icons.Outlined.Block
                                )
                                ReplyTextAction(
                                    label = stringResource(R.string.vp_cmt_act_report),
                                    appearance = appearance,
                                    onClick = {
                                        hatePromptHandled = true
                                        showReportDialog = true
                                    },
                                    icon = Icons.Outlined.Flag
                                )
                            }
                        }
                    } else {
                    ReplyMessageText(
                        text = displayMessage,
                        showWebLinkPreviews = onUrlClick != null,
                        fontSize = VideoCommentTypographyTokens.body,
                        color = appearance.primaryTextColor,
                        emoteMap = localEmoteMap,
                        content = item.content,
                        onTimestampClick = onTimestampClick,
                        maxTimestampMs = maxTimestampMs,
                        onUrlClick = onUrlClick,
                        onUserClick = { mid -> onAvatarClick(mid.toString()) },
                        onTopicClick = { topic -> onUrlClick?.invoke(resolveReplyTopicNavigationUrl(topic)) },
                        onVoteClick = openVote,
                        noteCvidStr = item.noteCvidStr,
                        prefix = contentPrefix,
                        onLongPress = openLongPressActions
                    )

                    // Images
                    if (!item.content.pictures.isNullOrEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        CommentPictures(
                            pictures = item.content.pictures.orEmpty(),
                            onImageClick = { images, index, rect ->
                                onImagePreview?.invoke(
                                    images,
                                    index,
                                    rect,
                                    resolveReplyPreviewTextContent(
                                        item = item.copy(like = displayLikeCount, action = if (effectiveIsLiked) 1 else 0),
                                        isLiked = effectiveIsLiked,
                                        onLikeClick = effectiveOnLikeClick,
                                        onReplyClick = onReplyClick,
                                        detailedTimeEnabled = detailedCommentTimeEnabled,
                                        commentTimeFormatter = { ts, detailed -> com.android.purebilibili.core.util.LocalizedFormatUtils.formatCommentTime(lfmtContext, ts, detailed) },
                                    )
                                )
                            }
                        )
                    }
                    }

                    if (item.aiBotFolded && filteredBodyExpanded && replyMemberMid > 0L) {
                        AppTextButton(onClick = {
                            val appContext = context.applicationContext
                            com.android.purebilibili.core.coroutines.AppScope.mainScope.launch {
                                ContentFilterRules.updateAiReplyAllowlist(appContext, addedMids = setOf(replyMemberMid))
                            }
                        }) {
                            AppText(stringResource(R.string.ai_reply_filter_allow_user))
                        }
                    }

                    }

                    // Only borrow space below a stationary avatar if it avoids a second row.
                    val footerModifier = if (!pushAvatar && !isThreadRow && onConversationClick != null) {
                        Modifier.layout { measurable, constraints ->
                            val spare = constraints.maxWidth - measurable.maxIntrinsicWidth(constraints.maxHeight)
                            val indent = startPadding.roundToPx().coerceAtMost(constraints.maxWidth)
                            val inset = if (spare in 0 until indent) spare else indent
                            val width = constraints.maxWidth - inset
                            val footer = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
                            layout(constraints.maxWidth, footer.height) {
                                footer.placeRelative(inset, 0)
                            }
                        }
                    } else Modifier.padding(start = startPadding)
                    Column(Modifier.fillMaxWidth().then(footerModifier)) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.Center,
                        itemVerticalAlignment = Alignment.CenterVertically,
                    ) {
                    if (hasFilteredBody && filteredBodyExpanded) {
                        ReplyTextAction(
                            label = stringResource(R.string.ai_reply_filter_collapse),
                            appearance = appearance,
                            onClick = { filteredBodyExpanded = false },
                            minHeight = ReplyFooterMinHeight,
                        )
                    }
                    if (replyButtonVisible && !collapseFilteredBody) {
                        ReplyTextAction(
                            label = stringResource(R.string.vp_cmt_act_reply),
                            appearance = appearance,
                            onClick = { onReplyClick?.invoke() ?: onSubClick(previewRoot, 0L) },
                            minHeight = ReplyFooterMinHeight,
                        )
                    }

                    // [新增] 翻译按钮 (胶囊样式)
                    if (!collapseFilteredBody && canTranslate && replyTranslation != null) {
                        val isTranslated = translatedMessage != null
                        val translateLabel = stringResource(if (isTranslating) R.string.vp_cmt_translating else if (isTranslated) R.string.vp_cmt_original else R.string.vp_cmt_translate)
                        AppSurface(
                            shape = AppShapes.container(ContainerLevel.Pill),
                            color = if (isTranslated) appearance.accentColor.copy(alpha = 0.14f) else appearance.actionTint.copy(alpha = 0.10f),
                            modifier = Modifier
                                .appActionClickable(enabled = !isTranslating) {
                                    if (translationState != null) {
                                        replyTranslation.toggleVisible(item)
                                    } else {
                                        replyTranslation.translate(item) { message ->
                                            AppStatusPillBus.showOrToast(context.applicationContext, message)
                                        }
                                    }
                                }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.heightIn(min = ReplyFooterMinHeight).padding(horizontal = 6.dp, vertical = 4.dp)
                            ) {
                                AppIcon(
                                    imageVector = Icons.Outlined.Translate,
                                    contentDescription = null,
                                    tint = if (isTranslated) appearance.accentColor else appearance.actionTint,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                AppText(
                                    text = translateLabel,
                                    fontSize = VideoCommentTypographyTokens.action,
                                    color = if (isTranslated) appearance.accentColor else appearance.actionTint
                                )
                            }
                        }
                    }

                    if (!showCreatorLike && !specialLabelText.isNullOrEmpty()) {
                        Spacer(modifier = Modifier.width(6.dp))
                        ReplySpecialLabelChip(text = specialLabelText)
                    }

                    if (onConversationClick != null) {
                        Spacer(modifier = Modifier.width(4.dp))
                        AppText(
                            text = stringResource(R.string.vp_cmt_view_thread),
                            fontSize = VideoCommentTypographyTokens.action,
                            color = appearance.actionTint,
                            modifier = Modifier
                                .testTag("$SUB_REPLY_DETAIL_CONVERSATION_TAG_PREFIX${item.rpid}")
                                .appActionClickable(onClick = onConversationClick)
                                .heightIn(min = ReplyFooterMinHeight)
                                .wrapContentHeight(),
                        )
                    }

                    ReplyReactionActions(
                        modifier = Modifier.weight(1f),
                        onDelete = onDeleteClick,
                        compactIcons = compactReactionIcons,
                        replyId = item.rpid,
                        liked = effectiveIsLiked,
                        hated = effectiveIsHated,
                        likeCount = displayLikeCount,
                        appearance = appearance,
                        onLike = effectiveOnLikeClick,
                        onHate = effectiveOnHateClick,
                    )
                    }
                    threadBranchAction?.invoke()
                }

                // Sub-comments (Threaded view)
                if (showSubPreview && (previewReplies.isNotEmpty() || threadReplyCount > 0)) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = startPadding)
                            .clip(AppShapes.container(ContainerLevel.Chip))
                            .background(appearance.subReplyPreviewBackgroundColor)
                            .padding(start = 8.dp, top = 6.dp, end = 8.dp),
                    ) {
                        previewReplies.forEachIndexed { index, subReply ->
                            key(subReply.rpid) {
                                CommentContentReveal(
                                    visible = index < visibleSubReplies.size,
                                    animateInitialAppearance = animateSupplementedSubReplies &&
                                        item.replies.orEmpty().none { it.rpid == subReply.rpid },
                                ) {
                                    // 间距跟随回复一起展开，避免零高度的动画行先撑开列表。
                                    if (subReply.aiBotFolded || subReply.repeatedReplyFolded) {
                                        AppText(
                                            text = stringResource(
                                                if (subReply.aiBotFolded) R.string.ai_reply_filter_open_thread
                                                else R.string.repeated_reply_open_thread
                                            ),
                                            fontSize = VideoCommentTypographyTokens.subReply,
                                            color = appearance.secondaryTextColor,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(bottom = 8.dp)
                                                .appActionClickable {
                                                    onSubClick(previewRoot, resolveSubReplyOpenTargetId(item.rpid, subReply.rpid))
                                                },
                                        )
                                        return@CommentContentReveal
                                    }
                                    val subEmoteMap = rememberReplyEmoteUrls(subReply.content, emoteMap)

                                    val subReplyOfficialBadge = remember(subReply.member.officialVerify) {
                                        resolveOfficialVerifyBadge(
                                            type = subReply.member.officialVerify.type,
                                            desc = subReply.member.officialVerify.desc,
                                            compact = true
                                        )
                                    }
                                    val prefixTokens = remember(
                                        subReply.member.uname,
                                        upMid,
                                        subReply.mid,
                                        subReplyOfficialBadge?.tone
                                    ) {
                                        buildSubReplyPreviewPrefix(
                                            userName = subReply.member.uname,
                                            isUpComment = upMid > 0 && subReply.mid == upMid,
                                            officialVerifyTone = subReplyOfficialBadge?.tone
                                        )
                                    }
                                    val prefixTextColor = resolveUpNameColor(
                                        vipStatus = subReply.member.vip?.vipStatus ?: 0,
                                        vipType = subReply.member.vip?.vipType ?: 0,
                                        // 楼中楼用户名同样用主题强调色区分正文，大会员保留专属粉色。
                                        onSurface = appearance.accentColor,
                                        secondary = com.android.purebilibili.core.ui.components.userVipPink(),
                                    )
                                    val prefixSeparatorColor = appearance.secondaryTextColor
                                    val upTagColor = appearance.accentColor
                                    val verifyPersonalShort = stringResource(R.string.vp_cmt_verify_personal_short)
                                    val verifyOrgShort = stringResource(R.string.vp_cmt_verify_org_short)
                                    val subReplyMemberMid = remember(subReply.member.mid, subReply.mid) {
                                        resolveReplyMemberMid(subReply)
                                    }
                                    val subAuthorLinkListener = remember(subReplyMemberMid, onAvatarClick) {
                                        if (subReplyMemberMid > 0L) {
                                            LinkInteractionListener {
                                                onAvatarClick(subReplyMemberMid.toString())
                                            }
                                        } else {
                                            null
                                        }
                                    }
                                    val prefix = remember(
                                        prefixTokens,
                                        prefixTextColor,
                                        prefixSeparatorColor,
                                        upTagColor,
                                        verifyPersonalShort,
                                        verifyOrgShort,
                                        subReplyMemberMid,
                                        subAuthorLinkListener,
                                    ) {
                                        buildSubReplyPreviewPrefixAnnotatedString(
                                            prefixTokens = prefixTokens,
                                            prefixTextColor = prefixTextColor,
                                            prefixSeparatorColor = prefixSeparatorColor,
                                            upTagColor = upTagColor,
                                            verifyPersonalShort = verifyPersonalShort,
                                            verifyOrgShort = verifyOrgShort,
                                            authorMid = subReplyMemberMid,
                                            authorLinkListener = subAuthorLinkListener,
                                        )
                                    }
                                    val openPreviewReply = {
                                        onSubClick(
                                            previewRoot,
                                            resolveSubReplyOpenTargetId(item.rpid, subReply.rpid)
                                        )
                                    }
                                    val subReaction = previewReactions?.reaction(subReply, preview.account)
                                    val subLiked = (subReaction?.action ?: subReply.action) == 1
                                    val subLikeCount = subReaction?.likeCount ?: subReply.like
                                    val previewLikeColor = if (subLiked) appearance.accentColor else appearance.secondaryTextColor
                                    val likeListener = remember(previewReactions, subReply, preview.account, onLikeConfirmed) {
                                        LinkInteractionListener {
                                            previewReactions?.react(subReply, preview.account, true, reactionError, onLikeConfirmed)
                                        }
                                    }
                                    val likeA11yText = stringResource(
                                        if (subLiked) R.string.vp_cmt_unlike_a11y else R.string.vp_cmt_like_a11y,
                                        subLikeCount
                                    )
                                    val likeSuffix = remember(previewLikesEnabled, subLiked, subLikeCount, likeListener, likeA11yText) {
                                        if (!previewLikesEnabled) null else buildAnnotatedString {
                                            append("\u00a0")
                                            withLink(LinkAnnotation.Clickable(
                                                tag = "preview_like_${subReply.rpid}",
                                                linkInteractionListener = likeListener,
                                            )) {
                                                appendInlineContent(
                                                    COMMENT_INLINE_PREVIEW_LIKE_ID,
                                                    likeA11yText,
                                                )
                                            }
                                        }
                                    }
                                    val likeInlineContent = if (previewLikesEnabled) {
                                        mapOf(COMMENT_INLINE_PREVIEW_LIKE_ID to rememberInlinePreviewLikeContent(
                                            liked = subLiked,
                                            count = subLikeCount,
                                            tint = previewLikeColor,
                                            dividerColor = appearance.dividerColor,
                                            fontSize = VideoCommentTypographyTokens.subReply,
                                        ))
                                    } else emptyMap()

                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(bottom = 8.dp)
                                            .testTag("$COMMENT_SUB_REPLY_PREVIEW_TAG_PREFIX${subReply.rpid}")
                                            .appCombinedClickable(
                                                longPressScene = com.android.purebilibili.core.ui.AppHapticScene.TEXT,
                                                onClick = appActionWithFeedback(openPreviewReply),
                                                onLongClick = {
                                                    copyToClipboard(
                                                        subReply.content.message,
                                                        context.getString(R.string.vp_cmt_reply_content_label)
                                                    )
                                                }
                                            )
                                    ) {
                                        ReplyMessageText(
                                            text = subReply.content.message,
                                            fontSize = VideoCommentTypographyTokens.subReply,
                                            // 预览单独放宽行高，主评论与楼中楼详情保留原有排版。
                                            lineHeight = VideoCommentTypographyTokens.subReply * 1.6f,
                                            color = appearance.primaryTextColor.copy(alpha = 0.8f),
                                            emoteMap = subEmoteMap,
                                            content = subReply.content,
                                            maxLines = 2,
                                            onTimestampClick = onTimestampClick,
                                            maxTimestampMs = maxTimestampMs,
                                            onUrlClick = onUrlClick,
                                            onUserClick = { mid -> onAvatarClick(mid.toString()) },
                                            onTopicClick = onUrlClick?.let { openUrl ->
                                                { topic -> openUrl(resolveReplyTopicNavigationUrl(topic)) }
                                            },
                                            onVoteClick = openVote,
                                            noteCvidStr = subReply.noteCvidStr,
                                            prefix = prefix,
                                            suffix = likeSuffix,
                                            suffixInlineContent = likeInlineContent,
                                            onPlainTextClick = openPreviewReply
                                        )
                                    }
                                }
                            }
                        }

                        if (showInlineSubReplyToggle) {
                            AppText(
                                text = resolveInlineSubReplyToggleLabel(expanded = isSubPreviewExpanded, collapseLabel = stringResource(R.string.vp_cmt_collapse_replies), expandLabel = stringResource(R.string.vp_cmt_expand_replies)),
                                fontSize = VideoCommentTypographyTokens.subReply,
                                color = appearance.accentColor,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier
                                    .padding(bottom = 8.dp)
                                    .appActionClickable { isSubPreviewExpanded = !isSubPreviewExpanded }
                                    .padding(vertical = 4.dp)
                            )
                        } else if (showSubReplySummary || animateSupplementedSubReplies) {
                            CommentContentReveal(visible = showSubReplySummary) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 8.dp)
                                        .testTag("$COMMENT_VIEW_ALL_REPLIES_TAG_PREFIX${item.rpid}")
                                        .appActionClickable { onSubClick(previewRoot, 0L) },
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    AppText(
                                        text = subReplySummaryLabel,
                                        fontSize = VideoCommentTypographyTokens.subReply,
                                        color = appearance.accentColor,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                    }
                }
            }
            if (pushAvatar && avatarListState != null) {
                // Outside the author-row layer so a pushed face can leave the row.
                // At rest this copy is invisible and the row's own face flies with the transition.
                PushingReplyMemberAvatar(
                    member = item.member,
                    placeholderColor = appearance.placeholderColor,
                    lightweightMode = lightweightMode,
                    listState = avatarListState,
                    itemKey = avatarItemKey,
                    contentHeightPxProvider = pushedContentHeightPx,
                    allowNeighborContact = !boundAvatarToItem,
                    hideWhenAtHeader = true,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .size(avatarSize),
                    onClickAtHeader = authorHeader.onClick,
                    onClick = openAuthor,
                )
            }
        }

        if (biliPaiDecoration != null) {
            FanGroupDecorationBadge(
                visual = biliPaiDecoration,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(
                        top = 2.dp,
                        end = layoutPolicy.actionButtonSizeDp.dp
                    )
            )
        }

        AppIconButton(
            onClick = openButtonActions,
            modifier = Modifier
                .then(
                    if (actionButtonSource != null) {
                        Modifier.appGlassMenuSource(actionButtonSource, onOpen = openButtonActions)
                    } else {
                        Modifier
                    }
                )
                .align(Alignment.TopEnd)
                .size(layoutPolicy.actionButtonSizeDp.dp)
                .testTag("$COMMENT_ACTION_BUTTON_TAG_PREFIX${item.rpid}")
        ) {
            AppIcon(
                imageVector = Icons.Filled.MoreVert,
                contentDescription = stringResource(R.string.vp_cmt_actions_desc),
                tint = appearance.actionTint,
                modifier = Modifier.size(18.dp)
            )
        }

        AppHorizontalDivider(
            modifier = Modifier.padding(
                start = if (avatarListState != null) {
                    layoutPolicy.horizontalPaddingDp.dp + NAGRAM_CHAT_AVATAR_SIZE_DP.dp +
                        layoutPolicy.avatarContentSpacingDp.dp
                } else layoutPolicy.dividerStartPaddingDp.dp
            ),
            thickness = 0.5.dp,
            color = appearance.dividerColor.copy(alpha = 0.25f)
        )
    }
}

private const val COMMENT_INLINE_PREVIEW_LIKE_ID = "comment_preview_like"

@Composable
private fun rememberInlinePreviewLikeContent(
    liked: Boolean,
    count: Int,
    tint: Color,
    dividerColor: Color,
    fontSize: TextUnit,
): InlineTextContent {
    val lfmtContext = androidx.compose.ui.platform.LocalContext.current
    val outline = com.android.purebilibili.core.ui.rememberAppLikeIcon()
    val filled = rememberAppLikeFilledIcon()
    val icon = if (liked) filled else outline
    val countText = com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(lfmtContext, count.toLong())
    val density = androidx.compose.ui.platform.LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val countStyle = TextStyle(
        fontSize = fontSize * 0.9f,
        lineHeight = fontSize,
        platformStyle = PlatformTextStyle(includeFontPadding = false),
    )
    val textWidth = remember(textMeasurer, countText, countStyle) {
        textMeasurer.measure(countText, countStyle, maxLines = 1).size.width
    }
    val iconSize = with(density) { countStyle.fontSize.toDp() }
    val dividerHeight = with(density) { (fontSize * 0.6f).toDp() }
    val dividerWidth = 1.dp
    val dividerGap = 5.dp
    val countGap = 4.dp
    val placeholderWidth = with(density) {
        val widthPx = dividerWidth.roundToPx() + dividerGap.roundToPx() +
            iconSize.roundToPx() + countGap.roundToPx() + textWidth
        widthPx.toDp().toSp()
    }
    return remember(icon, countText, tint, dividerColor, countStyle, placeholderWidth, iconSize, dividerHeight) {
        InlineTextContent(
            Placeholder(width = placeholderWidth, height = fontSize, placeholderVerticalAlign = PlaceholderVerticalAlign.Center)
        ) {
            // 分隔线、图标轮廓和数字字形共用槽位的中心线。
            Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                Spacer(Modifier.size(dividerWidth, dividerHeight).background(dividerColor))
                Spacer(Modifier.width(dividerGap))
                AppIcon(
                    icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier
                        .size(iconSize)
                        // 两个拇指图标的轮廓跨 24 单位视口的第 1 到 21 单位。
                        .graphicsLayer { translationY = size.height / 24f },
                )
                Spacer(Modifier.width(countGap))
                AppText(
                    countText,
                    color = tint,
                    style = countStyle,
                    maxLines = 1,
                    tapToCopyEnabled = false,
                    modifier = Modifier.layout { measurable, constraints ->
                        val countLabel = measurable.measure(constraints)
                        // 数字字形约占 0.7 em，从实际基线定位可避开字体上下留白。
                        val digitCenter = countLabel[FirstBaseline] - countStyle.fontSize.toPx() * 0.35f
                        val offset = (countLabel.height / 2f - digitCenter).roundToInt()
                        layout(countLabel.width, countLabel.height) {
                            countLabel.placeRelative(0, offset)
                        }
                    },
                )
            }
        }
    }
}

/**
 * 评论文本：普通文本继续走 RichCommentText；
 * 紧凑回复中的视频引用以主题色标题显示。完整评论使用链接预览卡片。
 */
@Composable
internal fun ReplyMessageText(
    text: String,
    fontSize: TextUnit,
    color: Color = AppContentColors.primaryText(),
    emoteMap: Map<String, String>,
    content: ReplyContent? = null,
    maxLines: Int = Int.MAX_VALUE,
    onTimestampClick: ((Long) -> Unit)? = null,
    maxTimestampMs: Long? = null,
    onUrlClick: ((String) -> Unit)? = null,
    onUserClick: ((Long) -> Unit)? = null,
    onTopicClick: ((String) -> Unit)? = null,
    onVoteClick: ((Long) -> Unit)? = null,
    noteCvidStr: String = "",
    prefix: AnnotatedString? = null,
    lineHeight: TextUnit = fontSize * (1.5f * com.android.purebilibili.core.theme.LocalAppLineHeightMultiplier.current),
    onPlainTextClick: (() -> Unit)? = null,
    onLongPress: (() -> Unit)? = null,
    suffix: AnnotatedString? = null,
    suffixInlineContent: Map<String, InlineTextContent> = emptyMap(),
    showWebLinkPreviews: Boolean = false,
) {
    val showInlineVideoTitle = !showWebLinkPreviews && LocalLinkPreviewEnabled.current
    val videoReference = remember(text, showInlineVideoTitle, content?.urls) {
        if (showInlineVideoTitle && content?.urls.isNullOrEmpty()) resolveReplyVideoReference(text) else null
    }
    var resolvedTitle by remember(videoReference?.bvid) {
        mutableStateOf(videoReference?.bvid?.let(replyVideoTitleCache::get))
    }

    LaunchedEffect(videoReference?.bvid) {
        val reference = videoReference ?: return@LaunchedEffect
        if (!resolvedTitle.isNullOrBlank()) return@LaunchedEffect
        resolvedTitle = resolveReplyVideoTitle(
            reference = reference,
            cache = replyVideoTitleCache,
            titleProvider = {
                publicLinkPreviewUrl(resolveReplyVideoNavigationUrl(reference.bvid))
                    ?.let(BilibiliPreviewLookup.Companion::forPage)
                    ?.let { fetchBilibiliLinkPreview(it)?.title }
            }
        )
    }

    if (videoReference != null && !resolvedTitle.isNullOrBlank()) {
        ReplyVideoReferenceText(
            text = resolveReplyVideoDisplayText(
                resolvedTitle = resolvedTitle,
                fallbackText = text
            ),
            fontSize = fontSize,
            lineHeight = lineHeight,
            maxLines = maxLines,
            url = videoReference.navigationUrl,
            onUrlClick = onUrlClick,
            prefix = prefix,
            copyText = text.trim(),
            onLongPress = onLongPress,
            suffix = suffix,
            suffixInlineContent = suffixInlineContent,
        )
    } else {
        RichCommentText(
            text = text,
            showWebLinkPreviews = showWebLinkPreviews,
            fontSize = fontSize,
            lineHeight = lineHeight,
            color = color,
            emoteMap = emoteMap,
            content = content,
            maxLines = maxLines,
            onTimestampClick = onTimestampClick,
            maxTimestampMs = maxTimestampMs,
            onUrlClick = onUrlClick,
            onUserClick = onUserClick,
            onTopicClick = onTopicClick,
            onVoteClick = onVoteClick,
            noteCvidStr = noteCvidStr,
            prefix = prefix,
            onPlainTextClick = onPlainTextClick,
            onLongPress = onLongPress,
            suffix = suffix,
            suffixInlineContent = suffixInlineContent,
        )
    }
}

@Composable
internal fun ReplyVideoReferenceText(
    text: String,
    fontSize: TextUnit,
    maxLines: Int,
    url: String,
    onUrlClick: ((String) -> Unit)?,
    prefix: AnnotatedString? = null,
    copyText: String = text,
    lineHeight: TextUnit = fontSize * 1.5f,
    onLongPress: (() -> Unit)? = null,
    suffix: AnnotatedString? = null,
    suffixInlineContent: Map<String, InlineTextContent> = emptyMap(),
) {
    val primaryColor = AppContentColors.accent()
    val latestOnUrlClick by rememberUpdatedState(onUrlClick)
    val latestOnLongPress by rememberUpdatedState(onLongPress?.let {
        com.android.purebilibili.core.ui.components.appLongClickWithFeedback(onLongClick = it)
    })
    val selectionHaptic = com.android.purebilibili.core.ui.rememberAppHapticFeedback(com.android.purebilibili.core.ui.AppHapticScene.TEXT)
    val linkListener = remember(url) {
        LinkInteractionListener { latestOnUrlClick?.invoke(url) }
    }
    val annotatedString = remember(text, url, prefix, suffix, primaryColor, linkListener) {
        buildAnnotatedString {
            if (prefix != null) {
                append(prefix)
            }
            withLink(commentLinkAnnotation(RICH_COMMENT_LINK_URL_PREFIX + url, linkListener)) {
                withStyle(SpanStyle(color = primaryColor, fontWeight = FontWeight.Medium)) {
                    append(text)
                }
            }
            if (suffix != null) append(suffix)
        }
    }
    val upBadgeInlineContent = rememberInlineUpBadgeContent()
    val topBadgeInlineContent = rememberInlineTopBadgeContent()
    val chargedBadgeInlineContent = rememberInlineChargedBadgeContent()
    val personalVerifyInlineContent = rememberInlineOfficialVerifyBadgeContent(OfficialVerifyBadgeTone.PERSONAL)
    val organizationVerifyInlineContent = rememberInlineOfficialVerifyBadgeContent(OfficialVerifyBadgeTone.ORGANIZATION)
    val inlineContent = remember(
        upBadgeInlineContent,
        topBadgeInlineContent,
        chargedBadgeInlineContent,
        personalVerifyInlineContent,
        organizationVerifyInlineContent,
        suffixInlineContent,
    ) {
        mapOf(
            COMMENT_INLINE_UP_BADGE_ID to upBadgeInlineContent,
            COMMENT_INLINE_TOP_BADGE_ID to topBadgeInlineContent,
            COMMENT_INLINE_CHARGED_BADGE_ID to chargedBadgeInlineContent,
            COMMENT_INLINE_VERIFY_PERSONAL_BADGE_ID to personalVerifyInlineContent,
            COMMENT_INLINE_VERIFY_ORGANIZATION_BADGE_ID to organizationVerifyInlineContent
        ) + suffixInlineContent
    }
    val renderAnnotatedString = remember(annotatedString) { annotatedString.stripLinkAnnotations() }
    val textLayoutResultRef = remember { object { var value: TextLayoutResult? = null } }
    var showTextSelectionSheet by remember(copyText) { mutableStateOf(false) }
    val modifier = Modifier
        .replyRichTextSemantics(
            source = annotatedString,
            layoutResultProvider = { textLayoutResultRef.value?.withSourceText(annotatedString) },
        )
        .then(
            if (
                onUrlClick != null ||
                suffix != null ||
                (prefix != null && prefix.getLinkAnnotations(0, prefix.length).isNotEmpty())
            ) {
                Modifier.pointerInput(annotatedString) {
                    detectReplyLinkGestures(
                        linkAt = { position -> textLayoutResultRef.value?.replyLinkAt(position, annotatedString) },
                        onLinkClick = { link -> link.linkInteractionListener?.onClick(link) },
                        onLongPress = {
                            val action = latestOnLongPress
                            if (action != null) action()
                            else if (copyText.isNotEmpty()) {
                                selectionHaptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                                showTextSelectionSheet = true
                            }
                        },
                    )
                }
            } else {
                Modifier
            }
        )

    AppText(
        text = renderAnnotatedString,
        inlineContent = inlineContent,
        fontSize = fontSize,
        color = primaryColor,
        lineHeight = lineHeight,
        maxLines = maxLines,
        onTextLayout = { textLayoutResultRef.value = it },
        modifier = modifier
    )

    if (showTextSelectionSheet) {
        TextSelectionBottomSheet(
            text = copyText,
            title = stringResource(R.string.vp_cmt_select_content),
            onDismiss = { showTextSelectionSheet = false }
        )
    }
}

/**
 *  [新增] 富文本评论组件
 * 支持：表情渲染、时间戳点击跳转
 */
@Composable
fun RichCommentText(
    text: String,
    fontSize: TextUnit,
    color: Color = AppContentColors.primaryText(),
    emoteMap: Map<String, String>,
    content: ReplyContent? = null,
    maxLines: Int = Int.MAX_VALUE,
    onTimestampClick: ((Long) -> Unit)? = null,
    maxTimestampMs: Long? = null,
    onUrlClick: ((String) -> Unit)? = null,
    onUserClick: ((Long) -> Unit)? = null,
    onTopicClick: ((String) -> Unit)? = null,
    onVoteClick: ((Long) -> Unit)? = null,
    noteCvidStr: String = "",
    prefix: AnnotatedString? = null,
    lineHeight: TextUnit = fontSize * (1.5f * com.android.purebilibili.core.theme.LocalAppLineHeightMultiplier.current),
    onPlainTextClick: (() -> Unit)? = null,
    onLongPress: (() -> Unit)? = null,
    suffix: AnnotatedString? = null,
    suffixInlineContent: Map<String, InlineTextContent> = emptyMap(),
    showWebLinkPreviews: Boolean = false,
) {
    val context = LocalContext.current
    val hideSearchKeywords = com.android.purebilibili.core.ui.LocalCommentHideSearchKeywords.current
    val timestampColor = AppContentColors.accent()
    val urlColor = AppContentColors.accent()

    val renderableEmoteKeys = remember(text, emoteMap) {
        collectRenderableEmoteKeys(text, emoteMap)
    }
    val latestOnUrlClick by rememberUpdatedState(onUrlClick)
    val latestOnUserClick by rememberUpdatedState(onUserClick)
    val latestOnTopicClick by rememberUpdatedState(onTopicClick)
    val latestOnVoteClick by rememberUpdatedState(onVoteClick)
    val latestOnTimestampClick by rememberUpdatedState(onTimestampClick)
    val timestampsClickable = onTimestampClick != null
    val latestOnLongPress by rememberUpdatedState(onLongPress?.let {
        com.android.purebilibili.core.ui.components.appLongClickWithFeedback(onLongClick = it)
    })
    val selectionHaptic = com.android.purebilibili.core.ui.rememberAppHapticFeedback(com.android.purebilibili.core.ui.AppHapticScene.TEXT)
    val latestOnPlainTextClick by rememberUpdatedState(onPlainTextClick)
    // 播放进度等重组仅更新回调，不能重建链接注解、取消正在进行的按压。
    val linkListener = remember {
        LinkInteractionListener { link ->
            when (val action = resolveRichCommentLinkAction((link as LinkAnnotation.Clickable).tag)) {
                is RichCommentLinkAction.Url -> latestOnUrlClick?.invoke(action.url)
                is RichCommentLinkAction.User -> latestOnUserClick?.invoke(action.mid)
                is RichCommentLinkAction.Topic -> latestOnTopicClick?.invoke(action.topic)
                is RichCommentLinkAction.Vote -> latestOnVoteClick?.invoke(action.voteId)
                is RichCommentLinkAction.Timestamp ->
                    latestOnTimestampClick?.invoke(action.seconds * 1000)
                null -> Unit
            }
        }
    }


    val notePrefixLabel = stringResource(R.string.vp_cmt_note_prefix)
    val replyPrefixLabel = stringResource(R.string.vp_cmt_reply_prefix)
    val votePrefixLabel = stringResource(R.string.vp_cmt_vote_prefix)
    val annotatedString = remember(
        text,
        prefix,
        notePrefixLabel,
        replyPrefixLabel,
        votePrefixLabel,
        suffix,
        renderableEmoteKeys,
        content?.urls,
        hideSearchKeywords,
        content?.atNameToMid,
        content?.topics,
        content?.vote,
        content?.richText,
        noteCvidStr,
        maxTimestampMs,
        timestampsClickable,
        timestampColor,
        color,
        urlColor,
        linkListener
    ) {
        buildRichCommentAnnotatedString(
            text = text,
            prefix = prefix,
            renderableEmoteKeys = renderableEmoteKeys,
            richUrls = content?.urls.orEmpty(),
            hideSearchKeywords = hideSearchKeywords,
            atNameToMid = content?.atNameToMid.orEmpty(),
            topics = content?.topics.orEmpty().keys,
            voteTitle = content?.vote?.title,
            leadingReferences = resolveReplyLeadingRichTextReferences(content, noteCvidStr, notePrefixLabel),
            maxTimestampSeconds = maxTimestampMs?.let { it / 1000L },
            timestampsClickable = timestampsClickable,
            color = color,
            timestampColor = timestampColor,
            urlColor = urlColor,
            linkListener = linkListener,
            replyPrefixLabel = replyPrefixLabel,
            votePrefixLabel = votePrefixLabel,
        ).let { body ->
            if (suffix == null) body else buildAnnotatedString {
                append(body)
                append(suffix)
            }
        }
    }

    val upBadgeInlineContent = rememberInlineUpBadgeContent()
    val topBadgeInlineContent = rememberInlineTopBadgeContent()
    val chargedBadgeInlineContent = rememberInlineChargedBadgeContent()
    val personalVerifyInlineContent = rememberInlineOfficialVerifyBadgeContent(OfficialVerifyBadgeTone.PERSONAL)
    val organizationVerifyInlineContent = rememberInlineOfficialVerifyBadgeContent(OfficialVerifyBadgeTone.ORGANIZATION)
    val inlineContent = remember(
        renderableEmoteKeys,
        emoteMap,
        content?.urls,
        hideSearchKeywords,
        context,
        urlColor,
        upBadgeInlineContent,
        topBadgeInlineContent,
        chargedBadgeInlineContent,
        personalVerifyInlineContent,
        organizationVerifyInlineContent,
        suffixInlineContent,
    ) {
        buildMap {
            renderableEmoteKeys.forEach { key ->
                put(key, replyEmoteInlineContent(context, emoteMap[key].orEmpty()))
            }
            content?.urls.orEmpty().forEach { (token, richUrl) ->
                if (hideSearchKeywords && isReplySearchKeywordUrl(token, richUrl)) return@forEach
                val prefixIcon = richUrl.prefixIcon.takeIf { it.isNotBlank() } ?: return@forEach
                val prefixIconRequest = ImageRequest.Builder(context)
                    .data(FormatUtils.fixImageUrl(prefixIcon))
                    .size(96, 96)
                    .crossfade(false)
                    .build()
                put(
                    resolveReplyContentUrlPrefixInlineId(token),
                    InlineTextContent(
                        Placeholder(
                            width = 1.15.em,
                            height = 1.15.em,
                            placeholderVerticalAlign = PlaceholderVerticalAlign.Center
                        )
                    ) {
                        PageAwareAsyncImage(
                            model = prefixIconRequest,
                            contentDescription = null,
                            colorFilter = ColorFilter.tint(urlColor),
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                )
            }
            put(COMMENT_INLINE_UP_BADGE_ID, upBadgeInlineContent)
            put(COMMENT_INLINE_TOP_BADGE_ID, topBadgeInlineContent)
            put(COMMENT_INLINE_CHARGED_BADGE_ID, chargedBadgeInlineContent)
            put(COMMENT_INLINE_VERIFY_PERSONAL_BADGE_ID, personalVerifyInlineContent)
            put(COMMENT_INLINE_VERIFY_ORGANIZATION_BADGE_ID, organizationVerifyInlineContent)
            putAll(suffixInlineContent)
        }
    }

    val hasInteractiveAnnotations =
        onTimestampClick != null ||
            onUrlClick != null ||
            onUserClick != null ||
            onTopicClick != null ||
            onVoteClick != null
    val hasTapHandler = hasInteractiveAnnotations || onPlainTextClick != null
    val selectionEnabled = remember(renderableEmoteKeys, hasTapHandler) {
        shouldEnableRichCommentSelection(
            hasRenderableEmotes = renderableEmoteKeys.isNotEmpty(),
            hasInteractiveAnnotations = hasTapHandler
        )
    }
    val copyText = remember(text) { text.trim() }
    val renderAnnotatedString = remember(annotatedString) { annotatedString.stripLinkAnnotations() }
    var showTextSelectionSheet by remember(copyText) { mutableStateOf(false) }
    val textLayoutResultRef = remember { object { var value: TextLayoutResult? = null } }

    val content: @Composable () -> Unit = {
        // 以实际字符位置命中链接，跨行标题与内联图标共用同一跳转；
        // 只接管链接手势，普通文字仍交给条目点击、长按或原生划选。
        val textModifier = Modifier
            .replyRichTextSemantics(
                source = annotatedString,
                layoutResultProvider = { textLayoutResultRef.value?.withSourceText(annotatedString) },
            )
            .pointerInput(annotatedString) {
                detectReplyLinkGestures(
                    linkAt = { position -> textLayoutResultRef.value?.replyLinkAt(position, annotatedString) },
                    onLinkClick = { link -> link.linkInteractionListener?.onClick(link) },
                    onLongPress = {
                        val action = latestOnLongPress
                        if (action != null) action()
                        else if (copyText.isNotEmpty()) {
                            selectionHaptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                            showTextSelectionSheet = true
                        }
                    },
                )
            }
            .then(
                if (onPlainTextClick != null) {
                    Modifier.pointerInput(annotatedString) {
                        detectTapWithSelectionFriendly { _ -> latestOnPlainTextClick?.invoke() }
                    }
                } else Modifier
            )

        PublicWebLinkText(
            text = annotatedString,
            enabled = showWebLinkPreviews,
            density = com.android.purebilibili.feature.web.LinkPreviewDensity.COMPACT,
            resolveUrl = { (resolveRichCommentLinkAction(it.tag) as? RichCommentLinkAction.Url)?.url },
        ) { previewModifier, onPreviewTextLayout ->
            AppText(
                text = renderAnnotatedString,
                inlineContent = inlineContent,
                fontSize = fontSize,
                color = color,
                lineHeight = lineHeight,
                style = com.android.purebilibili.core.ui.appParagraphTextStyle(),
                maxLines = maxLines,
                onTextLayout = {
                    textLayoutResultRef.value = it
                    onPreviewTextLayout(it.withSourceText(annotatedString))
                },
                modifier = textModifier.then(previewModifier)
            )
        }
    }

    if (selectionEnabled) {
        SelectionContainer {
            content()
        }
    } else {
        content()
    }

    if (showTextSelectionSheet) {
        TextSelectionBottomSheet(
            text = copyText,
            title = stringResource(R.string.vp_cmt_select_content),
            onDismiss = { showTextSelectionSheet = false }
        )
    }
}

// 行内占位按标签自身字号与固定内边距测量，避免正文缩放后裁切标签。
@Composable
private fun measuredInlineBadgePlaceholder(
    text: String,
    horizontalPadding: Dp,
    bold: Boolean = true,
): Placeholder {
    val density = androidx.compose.ui.platform.LocalDensity.current
    val labelStyle = MaterialTheme.typography.labelSmall
    val style = labelStyle.copy(
        fontWeight = if (bold) FontWeight.Bold else labelStyle.fontWeight,
        lineHeight = labelStyle.fontSize,
        platformStyle = PlatformTextStyle(includeFontPadding = false),
        lineHeightStyle = androidx.compose.ui.text.style.LineHeightStyle(
            alignment = androidx.compose.ui.text.style.LineHeightStyle.Alignment.Center,
            trim = androidx.compose.ui.text.style.LineHeightStyle.Trim.Both,
        ),
    )
    val measured = rememberTextMeasurer().measure(text, style, softWrap = false, maxLines = 1)
    return with(density) {
        Placeholder(
            width = (measured.size.width + horizontalPadding.roundToPx() * 2).toSp(),
            height = (measured.size.height + 2.dp.roundToPx() * 2).toSp(),
            placeholderVerticalAlign = PlaceholderVerticalAlign.Center,
        )
    }
}

@Composable
private fun rememberInlineTopBadgeContent(): InlineTextContent {
    val placeholder = measuredInlineBadgePlaceholder("TOP", 3.dp)
    return remember(placeholder) {
        InlineTextContent(placeholder) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                TopTag()
            }
        }
    }
}

@Composable
private fun rememberInlineUpBadgeContent(): InlineTextContent {
    val placeholder = measuredInlineBadgePlaceholder("UP", 3.dp)
    return remember(placeholder) {
        InlineTextContent(placeholder) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                UserUpBadge()
            }
        }
    }
}

@Composable
private fun rememberInlineOfficialVerifyBadgeContent(
    tone: OfficialVerifyBadgeTone
): InlineTextContent {
    return remember(tone) {
        InlineTextContent(
            Placeholder(
                width = 2.2.em,
                height = 1.15.em,
                placeholderVerticalAlign = PlaceholderVerticalAlign.Center
            )
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                OfficialVerifyBadge(
                    badge = OfficialVerifyBadgeSpec(
                        text = stringResource(when (tone) {
                            OfficialVerifyBadgeTone.PERSONAL -> R.string.vp_cmt_verify_personal_short
                            OfficialVerifyBadgeTone.ORGANIZATION -> R.string.vp_cmt_verify_org_short
                        }),
                        contentDescription = stringResource(when (tone) {
                            OfficialVerifyBadgeTone.PERSONAL -> R.string.vp_cmt_verify_personal
                            OfficialVerifyBadgeTone.ORGANIZATION -> R.string.vp_cmt_verify_org
                        }),
                        tone = tone
                    ),
                    compact = true
                )
            }
        }
    }
}

/**
 *  [兼容] 旧版 EmojiText (保持向后兼容)
 */
@Composable
fun EmojiText(
    text: String,
    fontSize: TextUnit,
    color: Color = AppContentColors.primaryText(),
    emoteMap: Map<String, String>
) {
    RichCommentText(
        text = text,
        fontSize = fontSize,
        color = color,
        emoteMap = emoteMap,
        onTimestampClick = null
    )
}

@Composable
private fun FansMedalTag(detail: ReplyFansDetail) {
    val accentColor = detail.medalColor.takeIf { it > 0 }?.let {
        Color((it and 0xFFFFFFL).toInt() or 0xFF000000.toInt())
    } ?: resolveFansMedalColor(detail.level)
    val nameColor = detail.medalColorName.takeIf { detail.medalColor > 0 }?.let {
        Color((it and 0xFFFFFFL).toInt() or 0xFF000000.toInt())
    } ?: accentColor.copy(alpha = 0.95f)
    if (detail.medalColor > 0) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .clip(AppShapes.container(ContainerLevel.Tag))
                .background(accentColor)
                .padding(horizontal = 6.dp, vertical = 2.dp),
        ) {
            AppText(
                text = detail.medalName,
                style = MaterialTheme.typography.labelSmall,
                color = nameColor,
                maxLines = 1,
            )
            AppText(
                text = " ${detail.level}",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = nameColor,
                maxLines = 1,
            )
        }
        return
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(AppShapes.container(ContainerLevel.Tag))
            .border(
                width = 0.8.dp,
                color = accentColor.copy(alpha = 0.75f),
                shape = AppShapes.container(ContainerLevel.Tag)
            )
            .background(accentColor.copy(alpha = 0.14f))
    ) {
        AppText(
            text = detail.medalName,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            color = nameColor,
            maxLines = 1,
            modifier = Modifier.padding(start = 4.dp, end = 3.dp, top = 1.dp, bottom = 1.dp)
        )
        Box(
            modifier = Modifier
                .background(accentColor)
                .padding(horizontal = 3.dp, vertical = 1.dp),
            contentAlignment = Alignment.Center
        ) {
            AppText(
                text = detail.level.toString(),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
        }
    }
}

@Composable
private fun NameplateTag(imageUrl: String) {
    val context = LocalContext.current
    val request = remember(context, imageUrl) {
        ImageRequest.Builder(context)
            .data(FormatUtils.fixImageUrl(imageUrl))
            .size(64, 40)
            .crossfade(false)
            .build()
    }
    PageAwareAsyncImage(
        model = request,
        contentDescription = "Nameplate",
        modifier = Modifier
            .size(width = 20.dp, height = 12.dp)
            .clip(AppShapes.container(ContainerLevel.Tag))
    )
}

@Composable
internal fun ReplyMemberAvatar(
    member: ReplyMember,
    placeholderColor: Color,
    lightweightMode: Boolean,
    modifier: Modifier = Modifier,
    interactive: Boolean = true,
    onClick: () -> Unit,
) {
    val context = LocalContext.current
    val pendantImageUrl = remember(member) { resolveReplyMemberPendantImage(member) }
    val displayFace = member.avatar
    val hasPendant = !pendantImageUrl.isNullOrBlank()
    val faceFraction = resolveReplyAvatarFaceFraction(hasPendant)
    val faceRequest = remember(context, displayFace) {
        ImageRequest.Builder(context)
            .data(FormatUtils.fixImageUrl(displayFace))
            .size(160, 160)
            //  [防闪烁] crossfade 不能随 lightweightMode 翻转：改请求构造会让
            //  Coil 视为新请求重新执行，切回评论页瞬间全部头像重载闪一下。
            //  内存缓存命中本身不播淡入，恒定开启不损失滚动性能。
            .crossfade(false)
            .build()
    }
    val pendantRequest = remember(context, pendantImageUrl) {
        pendantImageUrl?.takeIf { it.isNotBlank() }?.let { url ->
            ImageRequest.Builder(context)
                .data(url)
                .size(192, 192)
                .crossfade(false)
                .build()
        }
    }
    Box(
        modifier = if (interactive) modifier.appActionClickable(onClick = onClick) else modifier,
        contentAlignment = Alignment.Center
    ) {
        // Face first (under), slightly smaller when a frame is present.
        PageAwareAsyncImage(
            model = faceRequest,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize(faceFraction)
                .clip(CircleShape)
                .background(placeholderColor)
        )
        // Frame/pendant on top so the ring sits around the face.
        if (pendantRequest != null) {
            PageAwareAsyncImage(
                model = pendantRequest,
                contentDescription = "Avatar pendant",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
        }
        UserAvatarCornerMarkBadge(
            mark = resolveUserAvatarCornerMark(
                officialType = member.officialVerify.type,
                vipStatus = member.vip?.vipStatus,
            ),
            modifier = Modifier.align(Alignment.BottomEnd),
            badgeSize = 14.dp,
        )
    }
}

@Composable
internal fun FanGroupDecorationBadge(
    visual: FanGroupTagVisual,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val layoutPolicy = remember { resolveReplyItemLayoutPolicy() }
    val primaryImageUrl = resolveDecorationImageUrl(visual.cardBgImageUrl)

    val fanNumberText = remember(visual.fanNumber) { resolveFanGroupNumberText(visual.fanNumber) }
    if (fanNumberText.isBlank() && primaryImageUrl.isBlank()) return
    val decorationRequest = remember(context, primaryImageUrl) {
        if (primaryImageUrl.isBlank()) null
        else ImageRequest.Builder(context)
            .data(primaryImageUrl)
            // 身份装扮只在小尺寸区域显示；限制解码大小，避免异常原图在 Canvas 绘制时崩溃。
            .size(COMMENT_DECORATION_DECODE_MAX_PX, COMMENT_DECORATION_DECODE_MAX_PX)
            .transformations(TransparentBoundsCropTransformation)
            .crossfade(false)
            .build()
    }
    Row(
        modifier = modifier.widthIn(min = layoutPolicy.decorationMinWidthDp.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp, Alignment.End),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (decorationRequest != null) {
            PageAwareAsyncImage(
                model = decorationRequest,
                contentDescription = null,
                // cardbg 是包含编号与角色图案的透明整图，裁剪会截掉官方素材边缘。
                contentScale = ContentScale.Fit,
                alignment = Alignment.Center,
                modifier = Modifier
                    .size(
                        width = layoutPolicy.decorationImageWidthDp.dp,
                        height = layoutPolicy.decorationImageHeightDp.dp
                    )
            )
        }
        if (fanNumberText.isNotBlank()) {
            val textColor = resolveFanGroupLabelTextColor(
                fanColorHex = visual.fanColorHex,
                backgroundColor = MaterialTheme.colorScheme.surface,
                fallbackColor = AppContentColors.primaryText()
            )
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(0.dp)
            ) {
                AppText(
                    text = "NO.",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 7.sp,
                        lineHeight = 8.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = textColor,
                    maxLines = 1
                )
                AppText(
                    text = fanNumberText,
                    fontFamily = com.android.purebilibili.core.ui.ClientDigitalIdFont,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 8.sp,
                        lineHeight = 9.sp,
                        fontWeight = FontWeight.Normal
                    ),
                    color = textColor,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun BiliPaiGarbCardDecoration(
    visual: FanGroupTagVisual,
    modifier: Modifier = Modifier
) {
    FanGroupDecorationBadge(
        visual = visual,
        modifier = modifier
    )
}

internal fun normalizeHttpImageUrl(url: String?): String {
    if (url.isNullOrBlank()) return ""
    val text = url.trim()
    val lower = text.lowercase(Locale.ROOT)
    val looksLikeHostPath = !text.startsWith("/") &&
        text.substringBefore('/').contains('.')
    return when {
        text.startsWith("//") -> "https:$text"
        lower.startsWith("http://") -> "https://${text.substringAfter("://")}"
        lower.startsWith("https://") -> text
        looksLikeHostPath -> "https://$text"
        else -> text
    }
}

internal fun resolveDecorationImageUrl(url: String?): String {
    val trimmed = url?.trim().orEmpty()
    if (trimmed.startsWith("file://") || trimmed.startsWith("/")) return trimmed
    return normalizeHttpImageUrl(trimmed)
}

private fun resolveFansMedalColor(level: Int): Color {
    return when {
        level >= 30 -> Color(0xFFE67A2B)
        level >= 20 -> Color(0xFFD9963B)
        level >= 10 -> Color(0xFFCFA657)
        else -> Color(0xFFB6B6B6)
    }
}

private fun parseHexColorOrNull(hex: String?): Color? {
    if (hex.isNullOrBlank()) return null
    val text = hex.trim().removePrefix("#")
    val argb = when (text.length) {
        6 -> "FF$text"
        8 -> text
        else -> return null
    }
    return runCatching { Color(argb.toLong(16).toInt()) }.getOrNull()
}

@Composable
internal fun ReplySpecialLabelChip(text: String) {
    AppText(
        text = text,
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
        color = AppContentColors.accent()
    )
}

@Composable
internal fun ReplyTextAction(
    label: String,
    appearance: VideoCommentAppearance,
    onClick: () -> Unit,
    icon: ImageVector = Icons.AutoMirrored.Outlined.Reply,
    minHeight: Dp = AppChromeSizeTokens.MinimumTouchTarget,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .appActionClickable { onClick() }
            .sizeIn(minWidth = AppChromeSizeTokens.MinimumTouchTarget, minHeight = minHeight)
            .padding(end = 4.dp)
    ) {
        AppIcon(
            imageVector = icon,
            contentDescription = null,
            tint = appearance.actionTint,
            modifier = Modifier.size(17.dp)
        )
        Spacer(modifier = Modifier.width(3.dp))
        AppText(
            text = label,
            fontSize = VideoCommentTypographyTokens.action,
            color = appearance.actionTint
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ReplyActionSheet(
    actionReply: ReplyItem? = null,
    queryAuthorUid: Long = 0L,
    canCheckFraud: Boolean,
    canReport: Boolean,
    canShare: Boolean = true,
    canBlockUser: Boolean = false,
    canCopyUsername: Boolean = true,
    canToggleReplyPreview: Boolean = false,
    topActionLabel: String? = null,
    allowedActions: Set<ReplyActionSheetAction>? = null,
    onDismiss: () -> Unit,
    onCopyAll: () -> Unit,
    onFreeCopy: () -> Unit,
    onCopyUsername: () -> Unit = {},
    onSave: () -> Unit,
    onShare: () -> Unit = {},
    onReply: () -> Unit,
    onBlockUser: () -> Unit = {},
    onBlockCommentKeyword: (() -> Unit)? = null,
    onBlockCommentNickname: (() -> Unit)? = null,
    onAiFeedback: ((Boolean) -> Unit)? = null,
    onReport: () -> Unit,
    onCheckFraud: () -> Unit = {},
    source: com.android.purebilibili.core.ui.components.AppGlassMenuSource? = null,
    carriedPress: com.android.purebilibili.core.ui.components.AppSingleChoicePopupPress? = null,
    anchorBounds: Rect? = null,
    onToggleTop: () -> Unit
) {
    val queryAicu = com.android.purebilibili.feature.aicu.LocalAicuNavigation.current
    val canQueryAuthorHistory = queryAicu != null && queryAuthorUid > 0
    val sheetContext = LocalContext.current
    val sheetScope = rememberCoroutineScope()
    //  [评论时间样式] 操作菜单直达开关：相对时间（默认，PiliPlus 规则）⇄ 绝对时间
    //  （yyyy-MM-dd HH:mm:ss）。设置项全局持久化，评论区经 CompositionLocal 即时刷新。
    val detailedTimeEnabled by SettingsManager
        .getDetailedCommentTimeEnabled(sheetContext)
        .collectAsStateWithLifecycle(initialValue = false)
    val replyPreviewVisible by SettingsManager
        .getCommentReplyPreviewVisible(sheetContext)
        .collectAsStateWithLifecycle(initialValue = true)
    val aiConfirmed = if (onAiFeedback != null) {
        val rules by ContentFilterRules.current.collectAsStateWithLifecycle()
        rules?.let { queryAuthorUid in it.aiReplyConfirmedMids }
    } else null
    val canMarkAi = aiConfirmed != null
    val actions = remember(
        canMarkAi,
        canQueryAuthorHistory,
        canCheckFraud,
        canReport,
        canShare,
        canBlockUser,
        canCopyUsername,
        canToggleReplyPreview,
        onBlockCommentKeyword != null,
        onBlockCommentNickname != null,
        topActionLabel,
        allowedActions,
    ) {
        buildReplyActionSheetActions(
            canCheckFraud = canCheckFraud,
            canReport = canReport,
            canShare = canShare,
            canBlockUser = canBlockUser,
            topActionLabel = topActionLabel,
            canCopyUsername = canCopyUsername,
            canQueryAuthorHistory = canQueryAuthorHistory,
            canToggleReplyPreview = canToggleReplyPreview,
            canMarkAi = canMarkAi,
            canBlockCommentKeyword = onBlockCommentKeyword != null,
            canBlockCommentNickname = onBlockCommentNickname != null,
        ).filter { action -> allowedActions == null || action in allowedActions }
    }
    val extensions = if (actionReply != null && actionReply.rpid > 0 && actionReply.content.message.isNotBlank()) {
        rememberBpxMenu(BpxActionTarget.COMMENT, actionReply.oid to actionReply.rpid, onDismiss) {
            actionReply.commentActionContext()
        }
    } else null
    if (extensions?.showing == true) return
    val actionItems: @Composable () -> Unit = {
        actions.forEach { action ->
            ReplyActionSheetItem(
                label = if (action == ReplyActionSheetAction.TIME_STYLE) {
                    stringResource(if (detailedTimeEnabled) R.string.vp_cmt_time_style_abs else R.string.vp_cmt_time_style_rel)
                } else if (action == ReplyActionSheetAction.TOGGLE_REPLY_PREVIEW) {
                    stringResource(if (replyPreviewVisible) R.string.vp_cmt_hide_reply_btn else R.string.vp_cmt_show_reply_btn)
                } else {
                    resolveReplyActionSheetLabel(action, topActionLabel, aiConfirmed == true)
                },
                isDestructive = isReplyActionDestructive(action),
                onClick = {
                    when (action) {
                        ReplyActionSheetAction.COPY_ALL -> onCopyAll()
                        ReplyActionSheetAction.FREE_COPY -> onFreeCopy()
                        ReplyActionSheetAction.COPY_USERNAME -> onCopyUsername()
                        ReplyActionSheetAction.QUERY_AUTHOR_HISTORY -> queryAicu?.invoke(queryAuthorUid)
                        ReplyActionSheetAction.TIME_STYLE -> {
                            // 与回复按钮开关同因：写盘不挂弹层作用域，避免关闭竞态落空。
                            val next = !detailedTimeEnabled
                            SettingsManager.setDetailedCommentTimeEnabledDetached(sheetContext, next)
                            AppStatusPillBus.showOrToast(
                                sheetContext,
                                sheetContext.getString(
                                    if (next) R.string.vp_cmt_switched_abs else R.string.vp_cmt_switched_rel
                                ))
                        }
                        ReplyActionSheetAction.TOGGLE_REPLY_PREVIEW -> {
                            // 写盘走独立作用域：弹层随即关闭并取消 sheetScope，
                            // 挂起写入若挂在它下面会与关闭竞态导致开关落空。
                            val next = !replyPreviewVisible
                            SettingsManager.setCommentReplyPreviewVisibleDetached(sheetContext, next)
                            AppStatusPillBus.showOrToast(
                                sheetContext,
                                sheetContext.getString(if (next) R.string.vp_cmt_shown_reply_btn else R.string.vp_cmt_hidden_reply_btn))
                        }
                        ReplyActionSheetAction.SAVE -> onSave()
                        ReplyActionSheetAction.SHARE -> onShare()
                        ReplyActionSheetAction.REPLY -> onReply()
                        ReplyActionSheetAction.AI_FEEDBACK -> onAiFeedback?.invoke(aiConfirmed != true)
                        ReplyActionSheetAction.BLOCK_USER -> onBlockUser()
                        ReplyActionSheetAction.BLOCK_COMMENT_KEYWORD -> onBlockCommentKeyword?.invoke()
                        ReplyActionSheetAction.BLOCK_COMMENT_NICKNAME -> onBlockCommentNickname?.invoke()
                        ReplyActionSheetAction.REPORT -> onReport()
                        ReplyActionSheetAction.CHECK_FRAUD -> onCheckFraud()
                        ReplyActionSheetAction.TOGGLE_TOP -> onToggleTop()
                    }
                    onDismiss()
                }
            )
            if (action == ReplyActionSheetAction.COPY_ALL && extensions != null) {
                ReplyActionSheetItem(label = stringResource(R.string.bpx_actions), dismissOnClick = false, onClick = extensions.showPicker)
            }
        }
    }
    if (com.android.purebilibili.core.ui.components.AppGlassMenu(
            expanded = true, onDismissRequest = onDismiss, title = stringResource(R.string.vp_cmt_actions_desc),
            source = source, carriedPress = carriedPress, anchorBounds = anchorBounds, minWidth = 220.dp, maxWidth = 320.dp,
        ) { Column { actionItems() } }) return
    AppModalBottomSheet(onDismissRequest = onDismiss, useWindowPredictiveBack = true) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                // 保留原生面板和平板居中路径的导航栏避让。
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 12.dp)
        ) { actionItems() }
    }
}

@Composable
private fun ReplyActionSheetItem(
    label: String,
    dismissOnClick: Boolean = true,
    isDestructive: Boolean = false,
    onClick: () -> Unit
) {
    if (com.android.purebilibili.core.ui.components.LocalAppGlassMenuScope.current != null) {
        com.android.purebilibili.core.ui.components.AppDropdownMenuItem(
            dismissOnClick = dismissOnClick,
            text = { AppText(label, color = if (isDestructive) AppContentColors.error() else AppContentColors.primaryText()) },
            onClick = onClick,
        )
        return
    }
    AppText(
        text = label,
        style = MaterialTheme.typography.bodyLarge,
        color = if (isDestructive) AppContentColors.error() else AppContentColors.primaryText(),
        modifier = Modifier
            .fillMaxWidth()
            .appActionClickable { onClick() }
            .padding(horizontal = 24.dp, vertical = 16.dp)
    )
}

//  UP 标签 - BiliPai small badge style
@Composable
fun UpTag() {
    UserUpBadge()
}

@Composable
fun TopTag(modifier: Modifier = Modifier) {
    val labelStyle = MaterialTheme.typography.labelSmall
    Box(
        modifier = modifier
            .clip(AppShapes.container(ContainerLevel.Tag))
            .border(
                width = 1.dp,
                color = AppContentColors.accent(),
                shape = AppShapes.container(ContainerLevel.Tag)
            )
            .padding(horizontal = 3.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        AppText(
            text = "TOP",
            style = labelStyle.copy(
                lineHeight = labelStyle.fontSize,
                platformStyle = androidx.compose.ui.text.PlatformTextStyle(includeFontPadding = false),
                lineHeightStyle = androidx.compose.ui.text.style.LineHeightStyle(
                    alignment = androidx.compose.ui.text.style.LineHeightStyle.Alignment.Center,
                    trim = androidx.compose.ui.text.style.LineHeightStyle.Trim.Both,
                ),
            ),
            fontWeight = FontWeight.Bold,
            color = AppContentColors.accent(),
            maxLines = 1,
            tapToCopyEnabled = false,
        )
    }
}

// 充电评论使用主题 tertiaryContainer / onTertiaryContainer，并保留闪电身份标识。
@Composable
fun ChargedReplyTag(text: String, modifier: Modifier = Modifier) {
    val labelStyle = MaterialTheme.typography.labelSmall
    val chargedContainer = MaterialTheme.colorScheme.tertiaryContainer
    val chargedContent = MaterialTheme.colorScheme.onTertiaryContainer
    val opticalOffset = with(androidx.compose.ui.platform.LocalDensity.current) {
        (labelStyle.fontSize * -0.08f).toDp()
    }
    Box(
        modifier = modifier
            .clip(AppShapes.container(ContainerLevel.Tag))
            .background(chargedContainer)
            .padding(horizontal = 4.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        AppText(
            text = "⚡$text",
            modifier = Modifier.offset(y = opticalOffset),
            style = labelStyle.copy(
                lineHeight = labelStyle.fontSize,
                platformStyle = androidx.compose.ui.text.PlatformTextStyle(includeFontPadding = false),
                lineHeightStyle = androidx.compose.ui.text.style.LineHeightStyle(
                    alignment = androidx.compose.ui.text.style.LineHeightStyle.Alignment.Center,
                    trim = androidx.compose.ui.text.style.LineHeightStyle.Trim.Both,
                ),
            ),
            color = chargedContent,
            maxLines = 1,
            tapToCopyEnabled = false,
        )
    }
}

@Composable
private fun rememberInlineChargedBadgeContent(): InlineTextContent {
    val placeholder = measuredInlineBadgePlaceholder(stringResource(R.string.vp_cmt_charged_badge), 4.dp, bold = false)
    return remember(placeholder) {
        InlineTextContent(placeholder) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                ChargedReplyTag(text = stringResource(R.string.vp_cmt_charged_tag))
            }
        }
    }
}

// 充电评论识别：reply_control.charged_desc 非空，或 cardLabels 中出现“充电”标签
internal fun resolveChargedReplyLabel(item: ReplyItem): String? {
    val desc = item.replyControl?.chargedDesc?.takeIf { it.isNotBlank() }
    if (desc != null) return desc
    val label = item.cardLabels
        ?.firstOrNull { it.textContent.contains("充电") }
        ?.textContent
        ?.takeIf { it.isNotBlank() }
    return label
}

private const val COMMENT_PICTURE_MAX_RETRIES = 3
private val COMMENT_BILIBILI_REFERER_HEADERS: NetworkHeaders =
    NetworkHeaders.Builder().set("Referer", "https://www.bilibili.com/").build()

@Composable
private fun CommentPictureThumbnail(
    imageUrl: String,
    imageLoader: ImageLoader,
    decodeSize: ImageDecodeSize,
) {
    val context = LocalContext.current
    val dataSaver by remember(context) { DataSaverState.get(context).active }
    val listQuality = LocalContentImageSettings.current.listQuality
    val colorFilter = rememberContentImageDimFilter()
    val request = remember(context, imageUrl, decodeSize, dataSaver, listQuality) {
        ImageRequest.Builder(context)
            .data(imageUrl)
            // Preserve the source cache key used by the preview's first-frame placeholder.
            .memoryCacheKey(imageUrl)
            .size(decodeSize.widthPx, decodeSize.heightPx)
            .httpHeaders(COMMENT_BILIBILI_REFERER_HEADERS)
            .crossfade(false)
            .build()
            .withBiliImageQuality(dataSaver, listQuality, targetWidthPx = decodeSize.widthPx)
    }
    val requestData = request.data
    var retryAttempt by remember(requestData) { mutableIntStateOf(0) }
    var loadError by remember(requestData) { mutableStateOf<Throwable?>(null) }
    var hasLoadedImage by remember(requestData) { mutableStateOf(false) }
    val previewImage = if (!hasLoadedImage) rememberImagePreviewSourceImage(imageUrl) else null
    if (previewImage != null) {
        // Wait until the overlay releases its painter, especially for animated drawables.
        if (!isImagePreviewOpen()) {
            val painter = remember(previewImage, context) { previewImage.asPainter(context) }
            androidx.compose.foundation.Image(
                painter = painter,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                colorFilter = colorFilter,
                modifier = Modifier.fillMaxSize(),
            )
        }
        return
    }
    val error = loadError
    if (error != null && retryAttempt < COMMENT_PICTURE_MAX_RETRIES) {
        LaunchedEffect(requestData, retryAttempt, error) {
            if (retryAttempt == 0) {
                Logger.w("CommentPictures", "缩略图加载失败，最多重试3次: $imageUrl", error)
            }
            delay(350L * (retryAttempt + 1))
            loadError = null
            retryAttempt++
        }
    }

    // A failed painter does not reload an unchanged model. Replace only the image subtree;
    // disposing the thumbnail also cancels any pending retry through LaunchedEffect.
    key(requestData, retryAttempt) {
        PageAwareAsyncImage(
            model = request,
            contentDescription = null,
            imageLoader = imageLoader,
            onError = { loadError = it.result.throwable },
            onSuccess = {
                hasLoadedImage = true
                loadError = null
            },
            contentScale = ContentScale.Crop,
            colorFilter = colorFilter,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

//  评论图片网格组件 - 支持 GIF 动画
//  [优化] 更新为匹配动态页面的视觉风格
@Composable
fun CommentPictures(
    pictures: List<ReplyPicture>,
    onImageClick: (List<String>, Int, ImagePreviewSourceAnchor?) -> Unit,
    testTagPrefix: String = COMMENT_PICTURE_TAG_PREFIX
) {
    //  获取高质量图片URL（移除分辨率限制参数）；URL 归一化规则下沉 core-data 后委托共享实现
    val imageUrls = remember(pictures) {
        resolveCommentPictureUrls(pictures)
    }
    val galleryCoords = remember(imageUrls) { mutableMapOf<Int, LayoutCoordinates>() }
    val context = LocalContext.current
    val totalCount = pictures.size  //  [优化] 保存总图片数用于角标显示
    // 单图 Card / 九宫格 Field 的真实圆角不同，捕获时构造锚点供回位 morph 使用
    val singleImageCornerDp = AppShapes.containerCornerDp(ContainerLevel.Card).value
    val gridImageCornerDp = AppShapes.containerCornerDp(ContainerLevel.Field).value
    val thumbnailDecodeSize = remember {
        resolveImageDecodeSize(ImageDecodeTarget.COMMENT_THUMBNAIL)
    }

    //  GIF 图片加载器
    val gifImageLoader = context.imageLoader
    val showPictureBadge = com.android.purebilibili.core.ui.LocalCommentPictureBadgeEnabled.current


    // 根据图片数量选择不同的布局
    when (pictures.size) {
        1 -> {
            // 单张图片：保持原始比例，限制最大尺寸
            val pic = pictures[0]
            //  [优化] 更好的比例计算；比例规则下沉 core-data 后委托共享实现
            val aspectRatio = resolveCommentSinglePictureAspectRatio(pic)
            val imageCoordsRef = remember(imageUrls.firstOrNull()) { arrayOfNulls<LayoutCoordinates>(1) }
            val sourceHidden = isImagePreviewSourceHidden(sourceKey = imageUrls.firstOrNull()) {
                imageCoordsRef[0]?.takeIf { it.isAttached }?.boundsInWindow()
            }

            Box(
                modifier = Modifier
                    .widthIn(max = 220.dp)  //  [优化] 增大最大宽度
                    .heightIn(max = 220.dp)
                    .testTag("${testTagPrefix}0")
                    .aspectRatio(aspectRatio)
                    .alpha(if (sourceHidden) 0f else 1f)
                    .clip(AppShapes.container(ContainerLevel.Card))  //  [优化] 更大圆角 8dp → 12dp
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .onPlaced { coordinates ->
                        imageCoordsRef[0] = coordinates
                        galleryCoords[0] = coordinates
                    }
                    .appActionClickable(
                        interactionSource = null,
                        indication = null,
                        enabled = !sourceHidden,
                    ) {
                        val rect = imageCoordsRef[0]?.takeIf { it.isAttached }?.boundsInWindow()
                        val resolvedGallery = buildMap(galleryCoords.size) {
                            galleryCoords.forEach { (idx, coords) ->
                                if (coords.isAttached) put(idx, coords.boundsInWindow())
                            }
                        }
                        val anchor = rect?.let {
                            ImagePreviewSourceAnchor(
                                it,
                                singleImageCornerDp,
                                galleryRects = resolvedGallery,
                                sourceKey = imageUrls.firstOrNull(),
                            )
                        }
                        prepareImagePreviewSourceTransition(anchor?.rect, anchor?.sourceKey)
                        onImageClick(
                            imageUrls,
                            0,
                            anchor
                        )
                    }
            ) {
                CommentPictureThumbnail(
                    imageUrl = imageUrls[0],
                    imageLoader = gifImageLoader,
                    decodeSize = thumbnailDecodeSize,
                )
                CommentPictureTopRightBadge(
                    picture = pic,
                    showBadge = showPictureBadge,
                    imageLoader = gifImageLoader,
                    isGridCell = false,
                )
            }
        }
        else -> {
            // 多张图片：网格布局
            val displayItems = remember(pictures) { pictures.take(9) }  //  [优化] 最多显示9张
            // 列数规则下沉 core-data 后委托共享实现
            val columns = resolveCommentPictureGridColumns(displayItems.size)
            val rows = remember(displayItems, columns) { displayItems.chunked(columns) }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {  //  [优化] 增加间距 4dp → 6dp
                rows.forEachIndexed { rowIndex, row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        row.forEachIndexed { colIndex, pic ->
                            val globalIndex = rowIndex * columns + colIndex
                            val cellImageUrl = imageUrls.getOrNull(globalIndex)
                            val imageCoordsRef = remember(cellImageUrl) { arrayOfNulls<LayoutCoordinates>(1) }
                            val sourceHidden = isImagePreviewSourceHidden(sourceKey = cellImageUrl) {
                                imageCoordsRef[0]?.takeIf { it.isAttached }?.boundsInWindow()
                            }

                            Box(
                                modifier = Modifier
                                    .size(85.dp)  //  [优化] 增大尺寸 80dp → 85dp
                                    .testTag("${testTagPrefix}$globalIndex")
                                    .alpha(if (sourceHidden) 0f else 1f)
                                    .clip(AppShapes.container(ContainerLevel.Field))  //  [优化] 更大圆角 6dp → 10dp
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .onPlaced { coordinates ->
                                        imageCoordsRef[0] = coordinates
                                        galleryCoords[globalIndex] = coordinates
                                    }
                                    .appActionClickable(
                                        interactionSource = null,
                                        indication = null,
                                        enabled = !sourceHidden,
                                    ) {
                                        val rect = imageCoordsRef[0]?.takeIf { it.isAttached }?.boundsInWindow()
                                        val resolvedGallery = buildMap(galleryCoords.size) {
                                            galleryCoords.forEach { (idx, coords) ->
                                                if (coords.isAttached) put(idx, coords.boundsInWindow())
                                            }
                                        }
                                        val anchor = rect?.let {
                                            ImagePreviewSourceAnchor(
                                                it,
                                                gridImageCornerDp,
                                                galleryRects = resolvedGallery,
                                                sourceKey = cellImageUrl,
                                            )
                                        }
                                        prepareImagePreviewSourceTransition(anchor?.rect, anchor?.sourceKey)
                                        onImageClick(
                                            imageUrls,
                                            globalIndex,
                                            anchor
                                        )
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                CommentPictureThumbnail(
                                    imageUrl = imageUrls[globalIndex],
                                    imageLoader = gifImageLoader,
                                    decodeSize = thumbnailDecodeSize,
                                )
                                CommentPictureTopRightBadge(
                                    picture = pic,
                                    showBadge = showPictureBadge,
                                    imageLoader = gifImageLoader,
                                    isGridCell = true,
                                )

                                //  [新增] 最后一张图片显示多图角标（如 +3）
                                if (globalIndex == displayItems.size - 1 && totalCount > 9) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(Color.Black.copy(alpha = 0.5f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        AppText(
                                            "+${totalCount - 9}",
                                            color = Color.White,
                                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BoxScope.CommentPictureTopRightBadge(
    picture: ReplyPicture,
    showBadge: Boolean,
    imageLoader: ImageLoader,
    isGridCell: Boolean,
) {
    val badgeUrl = remember(picture.topRightIcon, showBadge) {
        com.android.purebilibili.data.repository.resolveCommentPictureTopRightIconUrl(
            picture = picture,
            showBadge = showBadge,
        )
    } ?: return
    val context = LocalContext.current
    val request = remember(badgeUrl, context) {
        ImageRequest.Builder(context)
            .data(badgeUrl)
            .crossfade(false)
            .build()
    }
    PageAwareAsyncImage(
        model = request,
        contentDescription = null,
        imageLoader = imageLoader,
        contentScale = ContentScale.Fit,
        modifier = Modifier
            .align(Alignment.TopEnd)
            .padding(if (isGridCell) 4.dp else 6.dp)
            .height(if (isGridCell) 16.dp else 20.dp),
    )
}

/** 评论时间行：去掉「IP归属地：」前缀并以紧凑圆角标签展示 IP 与性别，避免窄屏或大字下拆字折行。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReplyMetadataRow(
    timeText: String,
    locationBadgeLabel: String?,
    locationAccessibilityText: String?,
    sexBadgeLabel: String?,
    creatorLikeLabel: String?,
    secondaryTextColor: Color,
    modifier: Modifier = Modifier,
) {
    if (locationBadgeLabel == null && sexBadgeLabel == null && creatorLikeLabel == null) {
        AppText(
            text = timeText,
            fontSize = VideoCommentTypographyTokens.metadata,
            lineHeight = VideoCommentTypographyTokens.metadataLineHeight,
            color = secondaryTextColor,
            modifier = modifier,
        )
        return
    }
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        AppText(
            text = timeText,
            fontSize = VideoCommentTypographyTokens.metadata,
            lineHeight = VideoCommentTypographyTokens.metadataLineHeight,
            color = secondaryTextColor,
            maxLines = 1,
            softWrap = false,
        )
        if (locationBadgeLabel != null) {
            ReplyMetaPillBadge(
                text = locationBadgeLabel,
                contentDescription = locationAccessibilityText,
                textColor = secondaryTextColor,
            )
        }
        if (sexBadgeLabel != null) {
            ReplyMetaPillBadge(
                text = sexBadgeLabel,
                contentDescription = null,
                textColor = secondaryTextColor,
            )
        }
        if (creatorLikeLabel != null) {
            ReplySpecialLabelChip(text = creatorLikeLabel)
        }
    }
}

@Composable
private fun ReplyMetaPillBadge(
    text: String,
    contentDescription: String?,
    textColor: Color,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(textColor.copy(alpha = 0.10f))
            .then(
                if (!contentDescription.isNullOrBlank()) {
                    Modifier.semantics(mergeDescendants = true) {
                        this.contentDescription = contentDescription
                    }
                } else {
                    Modifier
                }
            )
            .padding(horizontal = 5.dp, vertical = 1.dp),
        contentAlignment = Alignment.Center,
    ) {
        AppText(
            text = text,
            fontSize = 10.sp,
            lineHeight = 13.sp,
            color = textColor,
            maxLines = 1,
            softWrap = false,
            tapToCopyEnabled = false,
        )
    }
}

/** 删除和赞踩一起靠右，换行后也不拆开。 */
@Composable
private fun ReplyReactionActions(
    modifier: Modifier,
    onDelete: (() -> Unit)?,
    compactIcons: Boolean,
    replyId: Long,
    liked: Boolean,
    hated: Boolean,
    likeCount: Int,
    appearance: VideoCommentAppearance,
    onLike: (() -> Unit)?,
    onHate: (() -> Unit)?,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val iconSlot = Modifier
            .width(if (compactIcons) 40.dp else AppChromeSizeTokens.MinimumTouchTarget)
            .then(ReplyFooterIconSlot)
        if (onDelete != null) {
            AppIconButton(modifier = iconSlot, onClick = onDelete) {
                AppIcon(
                    imageVector = Icons.Outlined.Delete,
                    contentDescription = stringResource(R.string.common_delete),
                    tint = appearance.actionTint,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
        ReplyLikeAction(
            replyId = replyId,
            effectiveIsLiked = liked,
            displayLikeCount = likeCount,
            likeTint = if (liked) appearance.accentColor else appearance.actionTint,
            effectiveOnLikeClick = onLike,
        )
        AppIconButton(
            modifier = iconSlot,
            onClick = { onHate?.invoke() },
            enabled = onHate != null,
        ) {
            AppIcon(
                imageVector = if (hated) Icons.Filled.ThumbDown else Icons.Outlined.ThumbDown,
                contentDescription = stringResource(if (hated) R.string.vp_cmt_cancel_dislike else R.string.vp_cmt_dislike),
                tint = if (hated) AppContentColors.error() else appearance.actionTint,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun ReplyLikeAction(
    replyId: Long,
    effectiveIsLiked: Boolean,
    displayLikeCount: Int,
    likeTint: Color,
    effectiveOnLikeClick: (() -> Unit)?,
) {
    val likeIcon = rememberAppLikeIcon()
    val likeFilledIcon = rememberAppLikeFilledIcon()
    val likeCountSlot = remember(displayLikeCount, effectiveIsLiked) {
        resolveReplyLikeCountSlot(displayLikeCount, effectiveIsLiked)
    }
    val likeCountStyle = appTabularNumberTextStyle().copy(
        fontSize = VideoCommentTypographyTokens.actionCount,
    )
    val countMeasurer = rememberTextMeasurer()
    val likeCountSize = remember(countMeasurer, likeCountStyle, likeCountSlot.reservedTexts) {
        likeCountSlot.reservedTexts.fold(IntSize.Zero) { size, text ->
            val measured = countMeasurer.measure(
                text = text,
                style = likeCountStyle,
                maxLines = 1,
                softWrap = false,
            ).size
            IntSize(maxOf(size.width, measured.width), maxOf(size.height, measured.height))
        }
    }
    val countSlotModifier = with(androidx.compose.ui.platform.LocalDensity.current) {
        Modifier.size(likeCountSize.width.toDp(), likeCountSize.height.toDp())
    }
    val previous = remember(replyId) { intArrayOf(displayLikeCount) }
    val lastReplyLikeDelta = remember(replyId, displayLikeCount) { displayLikeCount - previous[0] }
    androidx.compose.runtime.SideEffect { previous[0] = displayLikeCount }

    // 点赞前后的数字共用同一槽位，0 赞时只保留尺寸。
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .appActionClickable(enabled = effectiveOnLikeClick != null) { effectiveOnLikeClick?.invoke() }
            .semantics(mergeDescendants = true) { selected = effectiveIsLiked }
            .sizeIn(minWidth = AppChromeSizeTokens.MinimumTouchTarget, minHeight = ReplyFooterMinHeight)
            .padding(4.dp)
    ) {
        AppIcon(
            imageVector = if (effectiveIsLiked) likeFilledIcon else likeIcon,
            contentDescription = stringResource(if (effectiveIsLiked) R.string.w9v_unlike else R.string.w9v_like),
            tint = likeTint,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Box(modifier = countSlotModifier, contentAlignment = Alignment.CenterStart) {
            likeCountSlot.shownText?.let { text ->
                com.android.purebilibili.core.ui.components.AppAnimatedCounterText(
                    text = text,
                    style = likeCountStyle,
                    color = likeTint,
                    countDelta = lastReplyLikeDelta.takeIf { it != 0 },
                    identity = replyId,
                    tabularFigures = true,
                )
            }
        }
    }
}
