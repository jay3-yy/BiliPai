package com.android.purebilibili.feature.video.ui.components

import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.util.BilibiliNavigationTarget
import com.android.purebilibili.data.model.response.ReplyMember
import com.android.purebilibili.data.model.response.ReplyCardLabel
import com.android.purebilibili.data.model.response.ReplyContent
import com.android.purebilibili.data.model.response.ReplyContentUrl
import com.android.purebilibili.data.model.response.ReplyControl
import com.android.purebilibili.data.model.response.ReplyItem
import com.android.purebilibili.data.model.response.ReplyRichText
import com.android.purebilibili.data.model.response.ReplyRichTextNote
import com.android.purebilibili.data.model.response.ReplyRichTextOpus
import com.android.purebilibili.data.model.response.ReplyVote
import com.android.purebilibili.data.model.response.ReplySailingCardBg
import com.android.purebilibili.data.model.response.ReplySailingFan
import com.android.purebilibili.data.model.response.ReplySailingPendant
import com.android.purebilibili.data.model.response.ReplyPicture
import com.android.purebilibili.data.model.response.ReplyUpAction
import com.android.purebilibili.data.model.response.ReplyUserSailing
import com.android.purebilibili.navigation.BilibiliLinkNavigationAction
import com.android.purebilibili.navigation.resolveBilibiliLinkNavigationAction
import java.io.File
import kotlinx.coroutines.runBlocking
import kotlin.test.assertContentEquals
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ReplyComponentsPolicyTest {

    private fun AnnotatedString.firstCommentLinkTag(prefix: String): String? =
        getLinkAnnotations(0, length)
            .mapNotNull { (it.item as? LinkAnnotation.Clickable)?.tag }
            .firstOrNull { it.startsWith(prefix) }
            ?.removePrefix(prefix)

    @Test
    fun `author history action is present only when the host can navigate to a valid author`() {
        val withoutEntry = buildReplyActionSheetActions(
            canCheckFraud = false, canReport = false, canShare = false, canBlockUser = false,
        )
        val withEntry = buildReplyActionSheetActions(
            canCheckFraud = false, canReport = false, canShare = false, canBlockUser = false,
            canQueryAuthorHistory = true,
        )
        assertFalse(withoutEntry.contains(ReplyActionSheetAction.QUERY_AUTHOR_HISTORY))
        assertTrue(withEntry.contains(ReplyActionSheetAction.QUERY_AUTHOR_HISTORY))
        assertEquals(withoutEntry, withEntry.filterNot { it == ReplyActionSheetAction.QUERY_AUTHOR_HISTORY })
    }


    @Test
    fun `sub reply preview opens its own floor while root opens thread top`() {
        assertEquals(22L, resolveSubReplyOpenTargetId(rootReplyId = 11L, clickedReplyId = 22L))
        assertEquals(0L, resolveSubReplyOpenTargetId(rootReplyId = 11L, clickedReplyId = 11L))
        assertEquals(0L, resolveSubReplyOpenTargetId(rootReplyId = 11L, clickedReplyId = 0L))
    }

    @Test
    fun `block user action excludes current account and invalid authors`() {
        assertFalse(shouldShowReplyBlockUserAction(authorMid = 42L, currentMid = 42L))
        assertTrue(shouldShowReplyBlockUserAction(authorMid = 43L, currentMid = 42L))
        assertTrue(shouldShowReplyBlockUserAction(authorMid = 42L, currentMid = null))
        assertFalse(shouldShowReplyBlockUserAction(authorMid = 0L, currentMid = 42L))
        assertFalse(shouldShowReplyBlockUserAction(authorMid = -1L, currentMid = null))
    }

    @Test
    fun `block user policy uses member identity before item fallback`() {
        val fallback = ReplyItem(mid = 42L, member = ReplyMember(mid = ""))
        assertEquals(42L, resolveReplyMemberMid(fallback))
        assertFalse(shouldShowReplyBlockUserAction(resolveReplyMemberMid(fallback), currentMid = 42L))
        val memberIdentity = fallback.copy(member = ReplyMember(mid = "43"))
        assertEquals(43L, resolveReplyMemberMid(memberIdentity))
        assertTrue(shouldShowReplyBlockUserAction(resolveReplyMemberMid(memberIdentity), currentMid = 42L))
        assertEquals(42L, resolveReplyMemberMid(fallback.copy(member = ReplyMember(mid = "invalid"))))
        assertEquals(42L, resolveReplyMemberMid(fallback.copy(member = ReplyMember(mid = "0"))))
        assertEquals(0L, resolveReplyMemberMid(ReplyItem(mid = -1L, member = ReplyMember(mid = "invalid"))))
    }

    @Test
    fun `resolveReplyLevelBadgeAsset keeps pili plus mapping for normal levels`() {
        assertEquals(
            ReplyLevelBadgeAsset.LEVEL_4,
            resolveReplyLevelBadgeAsset(level = 4, isSeniorMember = false)
        )
    }

    @Test
    fun `resolveReplyLevelBadgeAsset prefers senior level six badge when available`() {
        assertEquals(
            ReplyLevelBadgeAsset.LEVEL_6_SENIOR,
            resolveReplyLevelBadgeAsset(level = 6, isSeniorMember = true)
        )
    }

    @Test
    fun `resolveReplyLevelBadgeAsset rejects invalid levels`() {
        assertNull(resolveReplyLevelBadgeAsset(level = -1, isSeniorMember = false))
        assertNull(resolveReplyLevelBadgeAsset(level = 7, isSeniorMember = false))
    }

    @Test
    fun `resolveReplySpecialLabelText prefers server label over fallback`() {
        val text = resolveReplySpecialLabelText(
            cardLabels = listOf(
                ReplyCardLabel(
                    textContent = "UP主觉得很赞",
                    labelColor = "#FB7299",
                    jumpUrl = ""
                )
            ),
            showUpFlag = true,
            upAction = ReplyUpAction(like = true, reply = false)
        )

        assertEquals("UP主觉得很赞", text)
    }

    @Test
    fun `resolveReplySpecialLabelText falls back only when config allows it`() {
        assertEquals(
            "UP主觉得很赞",
            resolveReplySpecialLabelText(
                cardLabels = emptyList(),
                showUpFlag = true,
                upAction = ReplyUpAction(like = true, reply = false)
            )
        )
        assertNull(
            resolveReplySpecialLabelText(
                cardLabels = emptyList(),
                showUpFlag = false,
                upAction = ReplyUpAction(like = true, reply = false)
            )
        )
    }

    @Test
    fun `resolveReplySpecialLabelText ignores blank server labels`() {
        assertNull(
            resolveReplySpecialLabelText(
                cardLabels = listOf(
                    ReplyCardLabel(
                        textContent = "   ",
                        labelColor = "",
                        jumpUrl = ""
                    )
                ),
                showUpFlag = false,
                upAction = ReplyUpAction(like = false, reply = false)
            )
        )
    }

    @Test
    fun `resolveReplyDisplayLikeCount applies optimistic state only when needed`() {
        assertEquals(8, resolveReplyDisplayLikeCount(baseLikeCount = 7, initialAction = 0, isLiked = true))
        assertEquals(6, resolveReplyDisplayLikeCount(baseLikeCount = 7, initialAction = 1, isLiked = false))
        assertEquals(7, resolveReplyDisplayLikeCount(baseLikeCount = 7, initialAction = 1, isLiked = true))
    }

    @Test
    fun `resolveReplyLikeCountSlot reserves width for both like states`() {
        // 0 赞未点赞：不显示数字，但为点赞后的 "1" 预留宽度。
        assertEquals(
            ReplyLikeCountSlot(shownText = null, reservedTexts = listOf("1")),
            resolveReplyLikeCountSlot(displayLikeCount = 0, isLiked = false)
        )
        // 自己点赞后变成 1：槽位与点赞前一致。
        assertEquals(
            ReplyLikeCountSlot(shownText = "1", reservedTexts = listOf("1")),
            resolveReplyLikeCountSlot(displayLikeCount = 1, isLiked = true)
        )
        // 9↔10 进位：两种状态都预留，宽度取较宽者。
        assertEquals(
            ReplyLikeCountSlot(shownText = "9", reservedTexts = listOf("9", "10")),
            resolveReplyLikeCountSlot(displayLikeCount = 9, isLiked = false)
        )
        assertEquals(
            ReplyLikeCountSlot(shownText = "10", reservedTexts = listOf("9", "10")),
            resolveReplyLikeCountSlot(displayLikeCount = 10, isLiked = true)
        )
    }

    @Test
    fun `resolveReplyLikeCountSlot always contains the shown text`() {
        for (count in 0..120) {
            for (liked in listOf(false, true)) {
                if (liked && count == 0) continue
                val slot = resolveReplyLikeCountSlot(displayLikeCount = count, isLiked = liked)
                slot.shownText?.let { assertTrue(it in slot.reservedTexts) }
                assertTrue(slot.reservedTexts.isNotEmpty())
            }
        }
    }

    @Test
    fun `resolveReplyLocationBadgeLabel strips verbose ip prefixes`() {
        assertEquals("上海", resolveReplyLocationBadgeLabel("IP属地：上海"))
        assertEquals("内蒙古", resolveReplyLocationBadgeLabel("IP归属地：内蒙古"))
        assertEquals("北京", resolveReplyLocationBadgeLabel("北京"))
        assertEquals("Guangdong", resolveReplyLocationBadgeLabel("IP Location: Guangdong"))
        assertNull(resolveReplyLocationBadgeLabel("IP属地："))
        assertNull(resolveReplyLocationBadgeLabel(""))
    }

    @Test
    fun `resolveReplyLocationText normalizes non empty values`() {
        assertEquals("IP归属地：上海", resolveReplyLocationText("IP属地：上海"))
        assertEquals("IP归属地：北京", resolveReplyLocationText("北京"))
        assertNull(resolveReplyLocationText(""))
    }

    @Test
    fun `resolveReplyMetadataText keeps sex after ip and respects toggles`() {
        assertEquals(
            "IP归属地：上海 男",
            resolveReplyMetadataText("IP属地：上海", "男", showLocation = true, showSex = true)
        )
        assertEquals(
            "IP归属地：北京 保密",
            resolveReplyMetadataText("北京", "保密", showLocation = true, showSex = true)
        )
        assertEquals(
            "女",
            resolveReplyMetadataText(null, "女", showLocation = true, showSex = true)
        )
        assertEquals(
            "IP归属地：上海",
            resolveReplyMetadataText("IP属地：上海", "男", showLocation = true, showSex = false)
        )
        assertEquals(
            "男",
            resolveReplyMetadataText("IP属地：上海", "男", showLocation = false, showSex = true)
        )
        assertEquals(
            "IP归属地：上海",
            resolveReplyMetadataText("IP属地：上海", "", showLocation = true, showSex = true)
        )
        assertNull(
            resolveReplyMetadataText(null, "保密", showLocation = false, showSex = false)
        )
        assertNull(
            resolveReplyMetadataText(null, "未知", showLocation = true, showSex = true)
        )
        assertNull(
            resolveReplyMetadataText(null, null, showLocation = true, showSex = true)
        )
    }

    @Test
    fun `buildSubReplyPreviewPrefix includes separator and optional up tag`() {
        assertContentEquals(
            listOf("测试用户", " ", "[UP]", ": "),
            buildSubReplyPreviewPrefix(
                userName = "测试用户",
                isUpComment = true
            )
        )
        assertContentEquals(
            listOf("路人", ": "),
            buildSubReplyPreviewPrefix(
                userName = "路人",
                isUpComment = false
            )
        )
    }

    @Test
    fun `resolveReplyItemContentType distinguishes media label and thread variants`() {
        assertEquals(
            "reply_labeled",
            resolveReplyItemContentType(
                ReplyItem(
                    cardLabels = listOf(ReplyCardLabel(textContent = "UP主觉得很赞")),
                    content = ReplyContent(message = "special")
                )
            )
        )
        assertEquals(
            "reply_media",
            resolveReplyItemContentType(
                ReplyItem(
                    content = ReplyContent(
                        message = "media",
                        pictures = listOf(ReplyPicture(imgSrc = "https://example.com/1.jpg"))
                    )
                )
            )
        )
        assertEquals(
            "reply_thread",
            resolveReplyItemContentType(
                ReplyItem(
                    rcount = 2,
                    content = ReplyContent(message = "thread")
                )
            )
        )
        assertEquals(
            "reply_plain",
            resolveReplyItemContentType(
                ReplyItem(
                    content = ReplyContent(message = "plain")
                )
            )
        )
    }

    @Test
    fun `shouldShowReplyTopBadge uses explicit pinned and reply control flags`() {
        assertTrue(
            shouldShowReplyTopBadge(
                item = ReplyItem(),
                isPinned = true
            )
        )
        assertTrue(
            shouldShowReplyTopBadge(
                item = ReplyItem(replyControl = ReplyControl(isUpTop = true)),
                isPinned = false
            )
        )
        assertFalse(
            shouldShowReplyTopBadge(
                item = ReplyItem(replyControl = ReplyControl(isUpTop = false)),
                isPinned = false
            )
        )
    }

    @Test
    fun `shouldShowReplyTopAction only allows owner on root comments`() {
        assertTrue(
            shouldShowReplyTopAction(
                currentMid = 42L,
                upMid = 42L,
                item = ReplyItem(root = 0L)
            )
        )
        assertFalse(
            shouldShowReplyTopAction(
                currentMid = 7L,
                upMid = 42L,
                item = ReplyItem(root = 0L)
            )
        )
        assertFalse(
            shouldShowReplyTopAction(
                currentMid = 42L,
                upMid = 42L,
                item = ReplyItem(root = 100L)
            )
        )
    }

    @Test
    fun `resolveReplyTopActionLabel reflects current top state`() {
        assertEquals("置顶", resolveReplyTopActionLabel(isCurrentlyTop = false))
        assertEquals("取消置顶", resolveReplyTopActionLabel(isCurrentlyTop = true))
    }

    @Test
    fun `full thread entry only appears when cached previews are incomplete`() {
        assertFalse(shouldShowSubReplyPreviewSummary(replyCount = 6, previewReplyCount = 6))
        assertTrue(shouldShowSubReplyPreviewSummary(replyCount = 6, previewReplyCount = 4))
        assertTrue(shouldShowSubReplyPreviewSummary(replyCount = 6, previewReplyCount = 0))
        assertFalse(shouldShowSubReplyPreviewSummary(replyCount = 0, previewReplyCount = 0))
    }

    @Test
    fun `resolveReplyThreadCount uses the strongest available count`() {
        assertEquals(
            5,
            resolveReplyThreadCount(
                ReplyItem(
                    count = 2,
                    rcount = 5,
                    replies = listOf(
                        ReplyItem(rpid = 11),
                        ReplyItem(rpid = 12)
                    )
                )
            )
        )
    }

    @Test
    fun `root click opens thread only when reply has nested replies`() {
        assertTrue(
            shouldOpenReplyThreadFromRootClick(
                ReplyItem(
                    rcount = 1,
                    content = ReplyContent(message = "has remote thread")
                )
            )
        )
        assertTrue(
            shouldOpenReplyThreadFromRootClick(
                ReplyItem(
                    replies = listOf(ReplyItem(rpid = 11L)),
                    content = ReplyContent(message = "has preview thread")
                )
            )
        )
        assertFalse(
            shouldOpenReplyThreadFromRootClick(
                ReplyItem(content = ReplyContent(message = "plain comment"))
            )
        )
    }

    @Test
    fun `primary tap replies before opening a thread when reply action exists`() {
        assertEquals(
            ReplyPrimaryTapTarget.Reply,
            resolveReplyPrimaryTapTarget(
                hasReplyAction = true,
                hasThread = true,
            )
        )
        assertEquals(
            ReplyPrimaryTapTarget.Reply,
            resolveReplyPrimaryTapTarget(
                hasReplyAction = true,
                hasThread = false,
            )
        )
        assertEquals(
            ReplyPrimaryTapTarget.Thread,
            resolveReplyPrimaryTapTarget(
                hasReplyAction = false,
                hasThread = true,
            )
        )
        assertEquals(
            ReplyPrimaryTapTarget.Default,
            resolveReplyPrimaryTapTarget(
                hasReplyAction = false,
                hasThread = false,
            )
        )
    }

    @Test
    fun `buildReplyCommentShareText includes author message and comment url`() {
        val text = buildReplyCommentShareText(
            ReplyItem(
                oid = 100L,
                rpid = 777L,
                member = ReplyMember(uname = "评论者"),
                content = ReplyContent(message = "保存这条评论")
            )
        )

        assertEquals(
            "评论者: 保存这条评论\nhttps://www.bilibili.com/video/av100?comment_on=1&comment_root_id=777",
            text
        )
    }

    @Test
    fun `resolveReplyCommentShareUrl includes secondary id for sub replies`() {
        assertEquals(
            "https://www.bilibili.com/video/av100?comment_on=1&comment_root_id=777&comment_secondary_id=888",
            resolveReplyCommentShareUrl(
                ReplyItem(
                    oid = 100L,
                    root = 777L,
                    rpid = 888L
                )
            )
        )
    }

    @Test
    fun `reply action sheet policy includes share and block actions when supported`() {
        assertContentEquals(
            listOf(
                ReplyActionSheetAction.COPY_ALL,
                ReplyActionSheetAction.FREE_COPY,
                ReplyActionSheetAction.COPY_USERNAME,
                ReplyActionSheetAction.TIME_STYLE,
                ReplyActionSheetAction.SAVE,
                ReplyActionSheetAction.SHARE,
                ReplyActionSheetAction.REPLY,
                ReplyActionSheetAction.BLOCK_USER,
                ReplyActionSheetAction.REPORT,
                ReplyActionSheetAction.CHECK_FRAUD,
                ReplyActionSheetAction.TOGGLE_TOP
            ),
            buildReplyActionSheetActions(
                canCheckFraud = true,
                canReport = true,
                canShare = true,
                canBlockUser = true,
                topActionLabel = "置顶"
            )
        )
    }

    @Test
    fun `comment menu exposes body and nickname block actions without block user permission`() {
        val actions = buildReplyActionSheetActions(
            canCheckFraud = false,
            canReport = false,
            canShare = false,
            canBlockUser = false,
            canBlockCommentKeyword = true,
            canBlockCommentNickname = true,
        )
        assertTrue(ReplyActionSheetAction.BLOCK_COMMENT_KEYWORD in actions)
        assertTrue(ReplyActionSheetAction.BLOCK_COMMENT_NICKNAME in actions)
        assertFalse(ReplyActionSheetAction.BLOCK_USER in actions)
    }

    @Test
    fun `long press menu keeps reply available`() {
        assertTrue(ReplyActionSheetAction.REPLY in LONG_PRESS_MENU_ACTIONS)
    }

    @Test
    fun `comment menu never includes the author uid shortcut`() {
        val actions = buildReplyActionSheetActions(
            canCheckFraud = false,
            canReport = false,
            canShare = false,
            canBlockUser = true,
            canBlockCommentKeyword = true,
            canBlockCommentNickname = true,
        )
        val actionNames = actions.map { it.name }
        assertFalse(actionNames.any { it.startsWith("BLOCK_COMMENT_AUTHOR") })
        assertTrue(ReplyActionSheetAction.BLOCK_COMMENT_KEYWORD in actions)
        assertTrue(ReplyActionSheetAction.BLOCK_COMMENT_NICKNAME in actions)
        assertTrue(ReplyActionSheetAction.BLOCK_USER in actions)
    }

    @Test
    fun `reply action sheet can omit username copy when disabled`() {
        assertFalse(
            buildReplyActionSheetActions(
                canCheckFraud = false,
                canReport = false,
                canShare = false,
                canBlockUser = false,
                canCopyUsername = false,
            ).contains(ReplyActionSheetAction.COPY_USERNAME)
        )
    }

    @Test
    fun `reply action sheet policy hides share when api disables support share`() {
        assertFalse(
            buildReplyActionSheetActions(
                canCheckFraud = false,
                canReport = false,
                canShare = false,
                canBlockUser = false
            ).contains(ReplyActionSheetAction.SHARE)
        )
    }

    @Test
    fun `saved comment image metadata preserves publish seconds`() {
        val spec = buildReplyCommentImageSpec(
            ReplyItem(
                oid = 100L,
                rpid = 777L,
                member = ReplyMember(uname = "评论者"),
                content = ReplyContent(message = "保存这条评论"),
                like = 12,
                ctime = 1_700_000_000L
            ),
            generatedAtMillis = 1_700_000_100_000L
        )

        assertTrue(
            Regex("""\d{4}-\d{2}-\d{2} \d{2}:\d{2}:20 · 12赞""").matches(spec.metadataText),
            spec.metadataText
        )
    }

    @Test
    fun `collectRenderableEmoteKeys only keeps used and mapped tokens`() {
        val emoteMap = mapOf(
            "[doge]" to "url_doge",
            "[笑哭]" to "url_laugh",
            "[不存在]" to "url_none"
        )

        val keys = collectRenderableEmoteKeys(
            text = "测试 [doge] 还有 [笑哭] 以及 [未收录]",
            emoteMap = emoteMap
        )

        assertEquals(setOf("[doge]", "[笑哭]"), keys)
    }

    @Test
    fun `buildRichCommentAnnotatedString links mentions and topics from content metadata`() {
        val annotated = buildRichCommentAnnotatedString(
            text = "你好 @测试用户 来看 #动画#",
            atNameToMid = mapOf("测试用户" to 42L),
            topics = setOf("动画")
        )

        assertEquals("42", annotated.firstCommentLinkTag(RICH_COMMENT_LINK_USER_PREFIX))
        assertEquals("动画", annotated.firstCommentLinkTag(RICH_COMMENT_LINK_TOPIC_PREFIX))
    }

    @Test
    fun `rich comment short link prefers a valid video app schema`() {
        val annotated = buildRichCommentAnnotatedString(
            text = "看看 https://b23.tv/demo",
            richUrls = mapOf(
                "https://b23.tv/demo" to ReplyContentUrl(
                    title = "视频标题",
                    appUrlSchema = "bilibili://video/BV1xx411c7mD"
                )
            )
        )

        assertEquals(
            "bilibili://video/BV1xx411c7mD",
            annotated.firstCommentLinkTag(RICH_COMMENT_LINK_URL_PREFIX)
        )
    }

    @Test
    fun `video title short link with a BV path opens the native video`() {
        val link = "https://b23.tv/BV1QasF6mE3w?spm_id_from=333.1368.comment.all.click"
        val title = "【绘画】恋歌不止，爱意难却"
        val annotated = buildRichCommentAnnotatedString(
            text = link,
            richUrls = mapOf(
                link to ReplyContentUrl(
                    title = title,
                    appUrlSchema = "bilibili://video/117623836709363"
                )
            )
        )

        assertEquals(title, annotated.text)
        val destination = assertNotNull(annotated.firstCommentLinkTag(RICH_COMMENT_LINK_URL_PREFIX))
        assertEquals(
            BilibiliLinkNavigationAction.NativeTarget(BilibiliNavigationTarget.Video("BV1QasF6mE3w")),
            resolveBilibiliLinkNavigationAction(destination)
        )
    }

    @Test
    fun `resolved rich url title stays clickable when the token is already replaced`() {
        val columnTitle = "后续专栏标题"
        val columnUrl = "https://www.bilibili.com/read/cv8905947"
        val column = buildRichCommentAnnotatedString(
            text = columnTitle,
            richUrls = mapOf(columnUrl to ReplyContentUrl(title = columnTitle)),
        )
        assertEquals(columnTitle, column.text)
        val columnDestination = assertNotNull(column.firstCommentLinkTag(RICH_COMMENT_LINK_URL_PREFIX))
        assertEquals(columnUrl, columnDestination)
        assertEquals(
            BilibiliLinkNavigationAction.NativeTarget(BilibiliNavigationTarget.Article(8905947L)),
            resolveBilibiliLinkNavigationAction(columnDestination),
        )

        val videoTitle = "视频标题"
        val videoUrl = "https://www.bilibili.com/video/BV1xx411c7mD"
        val video = buildRichCommentAnnotatedString(
            text = videoTitle,
            richUrls = mapOf(videoUrl to ReplyContentUrl(title = videoTitle)),
        )
        assertEquals(videoTitle, video.text)
        val videoDestination = assertNotNull(video.firstCommentLinkTag(RICH_COMMENT_LINK_URL_PREFIX))
        assertEquals(videoUrl, videoDestination)
        assertEquals(
            BilibiliLinkNavigationAction.NativeTarget(BilibiliNavigationTarget.Video("BV1xx411c7mD")),
            resolveBilibiliLinkNavigationAction(videoDestination),
        )
    }

    @Test
    fun `shopping web destination wins over source video schema`() {
        val destination = "https://mall.bilibili.com/detail.html?itemsId=123&from=BV1xx411c7mD"
        assertEquals(
            destination,
            resolveReplyContentUrlNavigationUrl(
                rawToken = "https://b23.tv/shop",
                url = ReplyContentUrl(
                    url = destination,
                    appUrlSchema = "bilibili://video/BV1xx411c7mD"
                )
            )
        )
    }

    @Test
    fun `unsupported shopping schema falls back to web url`() {
        assertEquals(
            "https://item.taobao.com/item.htm?id=123",
            resolveReplyContentUrlNavigationUrl(
                rawToken = "https://b23.tv/shop",
                url = ReplyContentUrl(
                    url = "https://item.taobao.com/item.htm?id=123",
                    appUrlSchema = "taobao://item.taobao.com/item.htm?id=123"
                )
            )
        )
    }

    @Test
    fun `unsupported shopping schema falls back to original short link`() {
        assertEquals(
            "https://e.tb.cn/h.demo",
            resolveReplyContentUrlNavigationUrl(
                rawToken = "https://e.tb.cn/h.demo",
                url = ReplyContentUrl(appUrlSchema = "bilibili://unhandled-shopping")
            )
        )
    }

    @Test
    fun `resolveReplyContentUrlNavigationUrl prefers dynamic web url over misleading video schema`() {
        val url = ReplyContentUrl(
            title = "动态",
            url = "//www.bilibili.com/opus/1199344045210468386",
            appUrlSchema = "bilibili://video/1199344045210468386"
        )

        assertEquals(
            "https://www.bilibili.com/opus/1199344045210468386",
            resolveReplyContentUrlNavigationUrl(
                rawToken = "https://b23.tv/opus",
                url = url
            )
        )
    }

    @Test
    fun `resolveReplyTopicNavigationUrl builds search deep link`() {
        assertEquals(
            "bilibili://search?keyword=%E5%8A%A8%E7%94%BB",
            resolveReplyTopicNavigationUrl("动画")
        )
    }

    @Test
    fun `resolveReplyContentUrlPrefixInlineId is stable for token`() {
        val token = "https://b23.tv/demo"
        assertEquals(
            resolveReplyContentUrlPrefixInlineId(token),
            resolveReplyContentUrlPrefixInlineId(token)
        )
    }

    @Test
    fun `buildRichCommentAnnotatedString hides search keyword links when enabled and preserves normal links`() {
        val urls = mapOf(
            "光固化" to ReplyContentUrl(
                title = "光固化",
                url = "https://search.bilibili.com/all?keyword=%E5%85%89%E5%9B%BA%E5%8C%96",
                appUrlSchema = "bilibili://search?keyword=%E5%85%89%E5%9B%BA%E5%8C%96",
                prefixIcon = "https://i0.hdslb.com/bfs/activity-plat/static/search.png"
            ),
            "https://b23.tv/demo" to ReplyContentUrl(
                title = "参考视频",
                url = "https://www.bilibili.com/video/BV1xx411c7mD"
            )
        )
        val hiddenAnnotated = buildRichCommentAnnotatedString(
            text = "光固化比较毒 https://b23.tv/demo",
            richUrls = urls,
            hideSearchKeywords = true
        )
        val shownAnnotated = buildRichCommentAnnotatedString(
            text = "光固化比较毒 https://b23.tv/demo",
            richUrls = urls,
            hideSearchKeywords = false
        )

        val hiddenLinks = hiddenAnnotated.getLinkAnnotations(0, hiddenAnnotated.length)
        assertEquals(1, hiddenLinks.size)
        assertEquals(
            RichCommentLinkAction.Url("https://www.bilibili.com/video/BV1xx411c7mD"),
            resolveRichCommentLinkAction((hiddenLinks.single().item as LinkAnnotation.Clickable).tag)
        )
        assertTrue(hiddenAnnotated.text.startsWith("光固化比较毒 参考视频"))

        val shownLinks = shownAnnotated.getLinkAnnotations(0, shownAnnotated.length)
        assertEquals(2, shownLinks.size)
        assertEquals(
            RichCommentLinkAction.Url("https://search.bilibili.com/all?keyword=%E5%85%89%E5%9B%BA%E5%8C%96"),
            resolveRichCommentLinkAction((shownLinks.first().item as LinkAnnotation.Clickable).tag)
        )
    }

    @Test
    fun `buildRichCommentAnnotatedString renders vote token with title`() {
        val annotated = buildRichCommentAnnotatedString(
            text = "参加 {vote:987}",
            voteTitle = "投票标题"
        )

        assertEquals("参加 投票: 投票标题", annotated.text)
        assertEquals("987", annotated.firstCommentLinkTag(RICH_COMMENT_LINK_VOTE_PREFIX))
    }

    @Test
    fun `buildRichCommentAnnotatedString skips invalid timestamps above max duration`() {
        val annotated = buildRichCommentAnnotatedString(
            text = "看到 99:59 和 01:00",
            maxTimestampSeconds = 120
        )

        val timestampTags = annotated.getLinkAnnotations(0, annotated.length)
            .mapNotNull { (it.item as? LinkAnnotation.Clickable)?.tag }
            .filter { it.startsWith(RICH_COMMENT_LINK_TS_PREFIX) }
        assertTrue(
            timestampTags.none { it == RICH_COMMENT_LINK_TS_PREFIX + (99 * 60L + 59L).toString() }
        )
        assertTrue(timestampTags.any { it == RICH_COMMENT_LINK_TS_PREFIX + "60" })
    }

    @Test
    fun `resolveReplyLeadingRichTextReferences prefers note click url then opus url`() {
        assertEquals(
            listOf(
                ReplyLeadingRichTextReference(
                    label = "笔记 ",
                    navigationUrl = "https://example.com/note"
                )
            ),
            resolveReplyLeadingRichTextReferences(
                ReplyContent(
                    richText = ReplyRichText(
                        note = ReplyRichTextNote(clickUrl = "https://example.com/note"),
                        opus = ReplyRichTextOpus(opusId = 112233L)
                    )
                )
            )
        )
        assertEquals(
            listOf(
                ReplyLeadingRichTextReference(
                    label = "笔记 ",
                    navigationUrl = "https://www.bilibili.com/opus/112233"
                )
            ),
            resolveReplyLeadingRichTextReferences(
                ReplyContent(
                    richText = ReplyRichText(
                        opus = ReplyRichTextOpus(opusId = 112233L)
                    )
                )
            )
        )
    }

    @Test
    fun `resolveReplyVoteDisplayText falls back to id`() {
        assertEquals("投票: 标题", resolveReplyVoteDisplayText(1L, "标题"))
        assertEquals("投票: 987", resolveReplyVoteDisplayText(987L, " "))
    }

    @Test
    fun `resolveReplyLeadingRichTextReferences ignores placeholder note cvid`() {
        assertEquals(
            emptyList(),
            resolveReplyLeadingRichTextReferences(
                content = ReplyContent(),
                noteCvidStr = "0"
            )
        )
        assertEquals(
            emptyList(),
            resolveReplyLeadingRichTextReferences(
                content = ReplyContent(),
                noteCvidStr = ""
            )
        )
    }

    @Test
    fun `shouldEnableRichCommentSelection skips selection container when links need taps`() {
        // SelectionContainer 在存在选区时会消费点击清除选区，吞掉 @/链接点击；
        // 有交互注解时必须关闭划选容器，复制走长按操作面板。
        assertTrue(
            shouldEnableRichCommentSelection(
                hasRenderableEmotes = true,
                hasInteractiveAnnotations = false
            )
        )
        assertTrue(
            shouldEnableRichCommentSelection(
                hasRenderableEmotes = false,
                hasInteractiveAnnotations = false
            )
        )
        assertTrue(
            !shouldEnableRichCommentSelection(
                hasRenderableEmotes = true,
                hasInteractiveAnnotations = true
            )
        )
        assertTrue(
            !shouldEnableRichCommentSelection(
                hasRenderableEmotes = false,
                hasInteractiveAnnotations = true
            )
        )
    }

    @Test
    fun `lightweight reply mode keeps special labels visible while preserving identity and sub preview toggles`() {
        assertTrue(shouldShowReplySpecialLabel(lightweightMode = true))
        assertTrue(shouldShowReplySpecialLabel(lightweightMode = false))
        assertEquals(
            "UP主觉得很赞",
            resolveReplySpecialLabelText(
                cardLabels = emptyList(),
                showUpFlag = true,
                upAction = ReplyUpAction(like = true, reply = false)
            ).takeIf { shouldShowReplySpecialLabel(lightweightMode = true) }
        )
        assertFalse(shouldShowReplyIdentityDecorations(enabled = false))
        assertTrue(shouldShowReplyIdentityDecorations(enabled = true))
        assertTrue(
            shouldShowReplySubPreview(
                hideSubPreview = false,
                lightweightMode = true
            )
        )
        assertFalse(
            shouldShowReplySubPreview(
                hideSubPreview = true,
                lightweightMode = false
            )
        )
        assertTrue(
            shouldShowReplySubPreview(
                hideSubPreview = false,
                lightweightMode = false
            )
        )
    }

    @Test
    fun `reply item layout gives comment text a wider reading column`() {
        val policy = resolveReplyItemLayoutPolicy()

        assertEquals(12, policy.horizontalPaddingDp)
        assertEquals(36, policy.avatarSizeDp)
        assertEquals(8, policy.avatarContentSpacingDp)
        assertEquals(48, policy.actionButtonSizeDp)
        assertEquals(64, policy.decorationWidthReserveDp)
        assertEquals(56, policy.dividerStartPaddingDp)
        assertEquals(
            292,
            resolveReplyItemTextColumnWidthDp(containerWidthDp = 360, policy = policy)
        )
        assertEquals(
            48,
            resolveReplyItemHeaderEndPaddingDp(hasBiliPaiDecoration = false, policy = policy)
        )
        assertEquals(
            112,
            resolveReplyItemHeaderEndPaddingDp(hasBiliPaiDecoration = true, policy = policy)
        )
        assertEquals(
            12,
            resolveReplyItemContentStartPaddingDp(containerWidth = 279.dp, policy = policy)
        )
        assertEquals(
            44,
            resolveReplyItemContentStartPaddingDp(containerWidth = 280.dp, policy = policy)
        )
    }

    @Test
    fun `timestamp parser supports spaces and full-width colon`() {
        val text = "自用18: 07\n19：30"
        val matches = COMMENT_TIMESTAMP_PATTERN.findAll(text).toList()
        assertEquals(2, matches.size)

        val firstSeconds = parseCommentTimestampSeconds(matches[0])
        val secondSeconds = parseCommentTimestampSeconds(matches[1])
        assertEquals(18 * 60L + 7L, firstSeconds)
        assertEquals(19 * 60L + 30L, secondSeconds)
    }

    @Test
    fun `timestamp parser keeps hour format and rejects invalid second width`() {
        val match = COMMENT_TIMESTAMP_PATTERN.find("1:02:03")
        assertNotNull(match)
        assertEquals(3723L, parseCommentTimestampSeconds(match))

        val invalid = COMMENT_TIMESTAMP_PATTERN.find("3:5")
        assertNull(invalid)
    }

    @Test
    fun `resolveFanGroupTagVisual keeps num_desc and cardbg image`() {
        val fan = ReplySailingFan(
            isFan = 1,
            number = 11,
            color = "#f76a6b",
            name = "测试粉丝团",
            numDesc = "000011"
        )

        val visual = resolveFanGroupTagVisual(
            fan = fan,
            cardBgImage = "https://example.com/card3.png"
        )

        assertNotNull(visual)
        assertEquals("000011", visual.fanNumber)
        assertEquals("https://example.com/card3.png", visual.cardBgImageUrl)
    }

    @Test
    fun `fan group label uses uppercase co prefix and preserves visible number`() {
        assertEquals("CO.008502", resolveFanGroupLabelText("008502"))
        assertEquals("CO.008502", resolveFanGroupLabelText("8502"))
        assertEquals("", resolveFanGroupLabelText("abc"))
    }

    @Test
    fun `fan group number keeps the API visible number for official no label`() {
        assertEquals("008502", resolveFanGroupNumberText("8502"))
        assertEquals("008502", resolveFanGroupNumberText("008502"))
        assertEquals("", resolveFanGroupNumberText("abc"))
    }

    @Test
    fun `fan group label color falls back when server color lacks contrast`() {
        val resolved = resolveFanGroupLabelTextColor(
            fanColorHex = "#FFFFFF",
            backgroundColor = Color.White,
            fallbackColor = Color(0xFF1B1C1F)
        )

        assertEquals(Color(0xFF1B1C1F), resolved)
    }

    @Test
    fun `fan group label color keeps server color when contrast is readable`() {
        val resolved = resolveFanGroupLabelTextColor(
            fanColorHex = "#1B1C1F",
            backgroundColor = Color.White,
            fallbackColor = Color(0xFF666666)
        )

        assertEquals(Color(0xFF1B1C1F), resolved)
    }

    @Test
    fun `resolveFanGroupTagVisual pads number when num_desc is blank`() {
        val fan = ReplySailingFan(
            isFan = 1,
            number = 11,
            color = "#f76a6b",
            name = "测试粉丝团",
            numDesc = ""
        )

        val visual = resolveFanGroupTagVisual(
            fan = fan,
            cardBgImage = "   "
        )

        assertNotNull(visual)
        assertEquals("000011", visual.fanNumber)
        assertNull(visual.cardBgImageUrl)
    }

    @Test
    fun `resolveSailingDecorationImage picks first non blank card image`() {
        val cards = listOf(
            ReplySailingCardBg(image = "", fan = null),
            ReplySailingCardBg(image = "https://example.com/fan_card.png", fan = null),
            ReplySailingCardBg(image = "https://example.com/other.png", fan = null)
        )

        val image = resolveSailingDecorationImage(cards)
        assertEquals("https://example.com/fan_card.png", image)
    }

    @Test
    fun `resolveFanGroupDecorationCardBgs prefers focused images before plain card backgrounds`() {
        val member = ReplyMember(
            userSailing = ReplyUserSailing(
                cardBg = ReplySailingCardBg(image = "https://example.com/legacy_plain.png"),
                cardBgWithFocus = ReplySailingCardBg(image = "https://example.com/legacy_focus.png")
            ),
            userSailingV2 = ReplyUserSailing(
                cardBg = ReplySailingCardBg(image = "https://example.com/v2_plain.png"),
                cardBgWithFocus = ReplySailingCardBg(image = "https://example.com/v2_focus.png")
            )
        )

        val images = resolveFanGroupDecorationCardBgs(member).map { it.image }
        assertEquals(
            listOf(
                "https://example.com/v2_focus.png",
                "https://example.com/legacy_focus.png",
                "https://example.com/v2_plain.png",
                "https://example.com/legacy_plain.png"
            ),
            images
        )
    }

    @Test
    fun `resolveSailingFan finds first fan with visible number`() {
        val cards = listOf(
            ReplySailingCardBg(
                image = "",
                fan = ReplySailingFan(number = 0, numDesc = "", color = "", name = "", isFan = 0)
            ),
            ReplySailingCardBg(
                image = "",
                fan = ReplySailingFan(number = 11, numDesc = "", color = "", name = "", isFan = 1)
            )
        )

        val fan = resolveSailingFan(cards)
        assertNotNull(fan)
        assertEquals(11L, fan.number)
    }

    @Test
    fun `resolveFanGroupVisualFromMemberAndSailing prefers sailing fan number and focused garb image`() {
        val member = ReplyMember(
            garbCardImage = "https://example.com/garb_card.png",
            garbCardImageWithFocus = "https://example.com/garb_card_focus.png",
            garbCardNumber = "021288",
            garbCardFanColor = "#f76a6b"
        )
        val cards = listOf(
            ReplySailingCardBg(
                image = "https://example.com/sailing_card.png",
                fan = ReplySailingFan(number = 11, numDesc = "000011", color = "#112233", name = "", isFan = 1)
            )
        )

        val visual = resolveFanGroupVisualFromMemberAndSailing(member, cards)
        assertNotNull(visual)
        assertEquals("000011", visual.fanNumber)
        assertEquals("https://example.com/garb_card_focus.png", visual.cardBgImageUrl)
        assertEquals("#f76a6b", visual.fanColorHex)
    }

    @Test
    fun `resolveFanGroupVisualFromMemberAndSailing keeps sailing card image when legacy image is missing`() {
        val member = ReplyMember()
        val cards = listOf(
            ReplySailingCardBg(
                image = "https://example.com/sailing_card.png",
                fan = ReplySailingFan(number = 8502, numDesc = "008502", color = "#576690", name = "", isFan = 1)
            )
        )

        val visual = resolveFanGroupVisualFromMemberAndSailing(member, cards)
        assertNotNull(visual)
        assertEquals("008502", visual.fanNumber)
        assertEquals("https://example.com/sailing_card.png", visual.cardBgImageUrl)
    }

    @Test
    fun `reply pendant prefers v2 enhanced frame before older pendant fields`() {
        val image = resolveReplyMemberPendantImage(
            ReplyMember(
                pendant = ReplySailingPendant(image = "https://example.com/member.png"),
                userSailing = ReplyUserSailing(
                    pendant = ReplySailingPendant(imageEnhance = "https://example.com/legacy.webp")
                ),
                userSailingV2 = ReplyUserSailing(
                    pendant = ReplySailingPendant(imageEnhanceFrame = "https://example.com/v2-frame.png")
                )
            )
        )

        assertEquals("https://example.com/v2-frame.png", image)
    }

    @Test
    fun `reply avatar face shrinks under pendant so frame ring sits outside face`() {
        assertEquals(1f, resolveReplyAvatarFaceFraction(hasPendant = false))
        assertEquals(
            REPLY_AVATAR_FACE_FRACTION_WITH_PENDANT,
            resolveReplyAvatarFaceFraction(hasPendant = true)
        )
        assertTrue(REPLY_AVATAR_FACE_FRACTION_WITH_PENDANT < 1f)
        assertTrue(REPLY_AVATAR_FACE_FRACTION_WITH_PENDANT >= 0.65f)
    }

    @Test
    fun `reply member avatar draws face under pendant frame`() {
        val source = File(
            "src/main/java/com/android/purebilibili/feature/video/ui/components/ReplyComponents.kt"
        ).readText()
            .replace("\r\n", "\n")
        val avatarSource = source
            .substringAfter("@Composable\ninternal fun ReplyMemberAvatar(")
            .substringBefore("@Composable\ninternal fun FanGroupDecorationBadge(")
        assertTrue(avatarSource.contains("fillMaxSize(faceFraction)"))
        assertTrue(avatarSource.contains("resolveReplyAvatarFaceFraction(hasPendant)"))
        // Pendant is composed after face so it paints on top.
        assertTrue(
            avatarSource.indexOf("fillMaxSize(faceFraction)") <
                avatarSource.indexOf("contentDescription = \"Avatar pendant\"")
        )
        assertTrue(avatarSource.contains("UserAvatarCornerMarkBadge("))
        assertTrue(
            avatarSource.indexOf("contentDescription = \"Avatar pendant\"") <
                avatarSource.indexOf("UserAvatarCornerMarkBadge(")
        )
    }

    @Test
    fun `normalizeHttpImageUrl upgrades protocol relative and bare host urls`() {
        assertEquals(
            "https://i0.hdslb.com/bfs/garb/item.png",
            normalizeHttpImageUrl("//i0.hdslb.com/bfs/garb/item.png")
        )
        assertEquals(
            "https://i0.hdslb.com/bfs/garb/item.png",
            normalizeHttpImageUrl("i0.hdslb.com/bfs/garb/item.png")
        )
    }

    @Test
    fun `resolveDecorationImageUrl keeps normalized original image urls visible`() {
        assertEquals(
            "https://i0.hdslb.com/bfs/garb/item.png",
            resolveDecorationImageUrl("//i0.hdslb.com/bfs/garb/item.png")
        )
        assertEquals(
            "https://i0.hdslb.com/bfs/garb/item.png",
            resolveDecorationImageUrl("i0.hdslb.com/bfs/garb/item.png")
        )
    }

    @Test
    fun `resolveDecorationImageUrl keeps existing thumbnail suffix unchanged`() {
        assertEquals(
            "https://i0.hdslb.com/bfs/garb/item@240w.webp",
            resolveDecorationImageUrl("https://i0.hdslb.com/bfs/garb/item@240w.webp")
        )
    }

    @Test
    fun `fan group decoration image is bounded before fitting transparent asset`() {
        val source = File("src/main/java/com/android/purebilibili/feature/video/ui/components/ReplyComponents.kt")
            .readText()
            .replace("\r\n", "\n")
        val decorationSource = source
            .substringAfter("@Composable\ninternal fun FanGroupDecorationBadge(")
            .substringBefore("@Composable\nprivate fun BiliPaiGarbCardDecoration(")

        assertTrue(decorationSource.contains("contentScale = ContentScale.Fit"))
        assertFalse(decorationSource.contains("contentScale = ContentScale.Crop"))
        assertFalse(decorationSource.contains(".size(Size.ORIGINAL)"))
        assertTrue(
            decorationSource.contains(
                ".size(COMMENT_DECORATION_DECODE_MAX_PX, COMMENT_DECORATION_DECODE_MAX_PX)"
            )
        )
        assertTrue(COMMENT_DECORATION_DECODE_MAX_PX <= 512)
        assertTrue(decorationSource.contains(".transformations(TransparentBoundsCropTransformation)"))
        assertTrue(decorationSource.contains("text = \"NO.\""))
        assertTrue(decorationSource.contains("layoutPolicy.decorationImageWidthDp.dp"))
        assertTrue(decorationSource.contains("layoutPolicy.decorationImageHeightDp.dp"))
    }

    @Test
    fun `resolveReplyVideoReference extracts standalone bvid references`() {
        val reference = resolveReplyVideoReference(" BV1ecNuzGEPB ")

        assertNotNull(reference)
        assertEquals("BV1ecNuzGEPB", reference.bvid)
        assertEquals("https://www.bilibili.com/video/BV1ecNuzGEPB", reference.navigationUrl)
    }

    @Test
    fun `resolveReplyVideoReference ignores embedded video ids in regular sentences`() {
        val reference = resolveReplyVideoReference("我觉得 BV1ecNuzGEPB 这个也不错")

        assertNull(reference)
    }

    @Test
    fun `buildRichCommentAnnotatedString marks inline bvid as clickable video url`() {
        val text = "我觉得 BV1ecNuzGEPB 这个也不错"
        val annotated = buildRichCommentAnnotatedString(
            text = text,
            renderableEmoteKeys = emptySet(),
            color = Color.Black,
            timestampColor = Color.Blue,
            urlColor = Color.Red
        )

        val link = annotated.getLinkAnnotations(0, annotated.length).singleOrNull()
        assertEquals(
            "https://www.bilibili.com/video/BV1ecNuzGEPB",
            link?.let { (it.item as? LinkAnnotation.Clickable)?.tag }
                ?.removePrefix(RICH_COMMENT_LINK_URL_PREFIX)
        )
    }

    @Test
    fun `buildRichCommentAnnotatedString ignores bvid-like fragments inside longer tokens`() {
        val text = "前缀xBV1ecNuzGEPBy后缀"
        val annotated = buildRichCommentAnnotatedString(
            text = text,
            renderableEmoteKeys = emptySet(),
            color = Color.Black,
            timestampColor = Color.Blue,
            urlColor = Color.Red
        )

        assertTrue(annotated.getLinkAnnotations(0, annotated.length).isEmpty())
    }

    @Test
    fun `buildRichCommentAnnotatedString marks inline cv and rl ids as clickable article urls`() {
        val annotated = buildRichCommentAnnotatedString(
            text = "推荐看 cv15386865 和文集 RL123，完整链接 https://www.bilibili.com/read/cv8905947",
            renderableEmoteKeys = emptySet(),
            color = Color.Black,
            timestampColor = Color.Blue,
            urlColor = Color.Red,
        )
        val urls = annotated.getLinkAnnotations(0, annotated.length)
            .mapNotNull { (it.item as? LinkAnnotation.Clickable)?.tag?.removePrefix(RICH_COMMENT_LINK_URL_PREFIX) }
        assertEquals(
            listOf(
                "https://www.bilibili.com/read/cv15386865",
                "https://www.bilibili.com/read/readlist/rl123",
                "https://www.bilibili.com/read/cv8905947",
            ),
            urls,
        )
    }

    @Test
    fun `buildRichCommentAnnotatedString ignores invalid or embedded cv and rl tokens`() {
        val annotated = buildRichCommentAnnotatedString(
            text = "opencv123 url123 cv0 rl0 acv123x",
            renderableEmoteKeys = emptySet(),
            color = Color.Black,
            timestampColor = Color.Blue,
            urlColor = Color.Red,
        )
        assertTrue(annotated.getLinkAnnotations(0, annotated.length).isEmpty())
    }

    @Test
    fun `resolveReplyVideoDisplayText prefers resolved title over fallback id`() {
        assertEquals(
            "真实视频标题",
            resolveReplyVideoDisplayText(
                resolvedTitle = "真实视频标题",
                fallbackText = "BV1ecNuzGEPB"
            )
        )
        assertEquals(
            "BV1ecNuzGEPB",
            resolveReplyVideoDisplayText(
                resolvedTitle = "   ",
                fallbackText = "BV1ecNuzGEPB"
            )
        )
    }

    @Test
    fun `resolveVisibleSubReplies applies collapsed preview limit`() {
        val replies = listOf(
            ReplyItem(rpid = 1L),
            ReplyItem(rpid = 2L),
            ReplyItem(rpid = 3L),
            ReplyItem(rpid = 4L)
        )

        assertEquals(
            listOf(1L, 2L, 3L),
            resolveVisibleSubReplies(replies = replies, expanded = false).map { it.rpid }
        )
        assertEquals(
            listOf(1L, 2L),
            resolveVisibleSubReplies(
                replies = replies,
                expanded = false,
                collapsedLimit = 2
            ).map { it.rpid }
        )
        assertEquals(
            listOf(1L, 2L, 3L, 4L),
            resolveVisibleSubReplies(replies = replies, expanded = true).map { it.rpid }
        )
    }

    @Test
    fun `sub reply preview starts collapsed so the configured preview limit applies`() {
        assertFalse(resolveInitialSubReplyPreviewExpanded(previewReplyCount = 2))
        assertFalse(resolveInitialSubReplyPreviewExpanded(previewReplyCount = 0))
    }

    @Test
    fun `inline sub reply toggle only appears when preview count exceeds collapsed limit`() {
        assertFalse(shouldShowInlineSubReplyToggle(previewReplyCount = 3))
        assertTrue(shouldShowInlineSubReplyToggle(previewReplyCount = 4))
    }

    @Test
    fun `normalizeCollapsedSubReplyPreviewLimit clamps supported range`() {
        assertEquals(1, normalizeCollapsedSubReplyPreviewLimit(0))
        assertEquals(3, normalizeCollapsedSubReplyPreviewLimit(3))
        assertEquals(10, normalizeCollapsedSubReplyPreviewLimit(99))
    }

    @Test
    fun `sub reply prefix includes compact official verify token`() {
        assertContentEquals(
            listOf("测试用户", " ", "[VERIFY_PERSONAL]", " ", "[UP]", ": "),
            buildSubReplyPreviewPrefix(
                userName = "测试用户",
                isUpComment = true,
                officialVerifyTone = com.android.purebilibili.core.ui.OfficialVerifyBadgeTone.PERSONAL
            )
        )
        assertContentEquals(
            listOf("机构号", " ", "[VERIFY_ORGANIZATION]", ": "),
            buildSubReplyPreviewPrefix(
                userName = "机构号",
                isUpComment = false,
                officialVerifyTone = com.android.purebilibili.core.ui.OfficialVerifyBadgeTone.ORGANIZATION
            )
        )
    }

    @Test
    fun `resolveReplyVideoTitle caches lightweight provider result`() = runBlocking {
        val cache = mutableMapOf<String, String>()
        var providerCalls = 0

        val title = resolveReplyVideoTitle(
            reference = ReplyVideoReference(
                bvid = "BV1ecNuzGEPB",
                navigationUrl = "https://www.bilibili.com/video/BV1ecNuzGEPB"
            ),
            cache = cache,
            titleProvider = { bvid ->
                providerCalls += 1
                "标题:$bvid"
            }
        )

        assertEquals("标题:BV1ecNuzGEPB", title)
        assertEquals(1, providerCalls)
        assertEquals("标题:BV1ecNuzGEPB", cache["BV1ecNuzGEPB"])
    }

    @Test
    fun `resolveReplyVideoTitle reuses cache before provider`() = runBlocking {
        val title = resolveReplyVideoTitle(
            reference = ReplyVideoReference(
                bvid = "BV1ecNuzGEPB",
                navigationUrl = "https://www.bilibili.com/video/BV1ecNuzGEPB"
            ),
            cache = mutableMapOf("BV1ecNuzGEPB" to "缓存标题"),
            titleProvider = {
                error("provider should not be called when cache is warm")
            }
        )

        assertEquals("缓存标题", title)
    }

    @Test
    fun `sub reply preview prefix attaches user link only to author name`() {
        val tokens = buildSubReplyPreviewPrefix(
            userName = "测试昵称",
            isUpComment = true,
            officialVerifyTone = com.android.purebilibili.core.ui.OfficialVerifyBadgeTone.PERSONAL,
        )
        var clickedMid: String? = null
        val annotated = buildSubReplyPreviewPrefixAnnotatedString(
            prefixTokens = tokens,
            prefixTextColor = Color.Black,
            prefixSeparatorColor = Color.Gray,
            upTagColor = Color.Red,
            verifyPersonalShort = "V",
            verifyOrgShort = "企",
            authorMid = 123456L,
            authorLinkListener = { clickedMid = "123456" },
        )

        val links = annotated.getLinkAnnotations(0, annotated.length)
        assertEquals(1, links.size)
        val linkRange = links.single()
        assertEquals(0, linkRange.start)
        assertEquals("测试昵称".length, linkRange.end)
        val clickable = linkRange.item as LinkAnnotation.Clickable
        assertEquals("USER:123456", clickable.tag)
        clickable.linkInteractionListener?.onClick(clickable)
        assertEquals("123456", clickedMid)
    }

    @Test
    fun `sub reply preview prefix omits user link when author mid is invalid`() {
        val tokens = buildSubReplyPreviewPrefix(userName = "匿名用户", isUpComment = false)
        val annotated = buildSubReplyPreviewPrefixAnnotatedString(
            prefixTokens = tokens,
            prefixTextColor = Color.Black,
            prefixSeparatorColor = Color.Gray,
            upTagColor = Color.Red,
            verifyPersonalShort = "V",
            verifyOrgShort = "企",
            authorMid = 0L,
            authorLinkListener = null,
        )

        assertTrue(annotated.getLinkAnnotations(0, annotated.length).isEmpty())
    }
}
