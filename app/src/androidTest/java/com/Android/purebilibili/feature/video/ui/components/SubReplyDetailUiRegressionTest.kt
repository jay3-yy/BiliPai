package com.Android.purebilibili.feature.video.ui.components

import android.content.ClipDescription
import android.content.ClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.android.purebilibili.R
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.data.model.response.ReplyContent
import com.android.purebilibili.data.model.response.ReplyItem
import com.android.purebilibili.data.model.response.ReplyMember
import com.android.purebilibili.feature.dynamic.components.dynamicInlineCommentItems
import com.android.purebilibili.data.model.response.ReplyPicture
import com.android.purebilibili.feature.video.ui.components.COMMENT_SUB_REPLY_PREVIEW_TAG_PREFIX
import com.android.purebilibili.feature.video.ui.components.COMMENT_VIEW_ALL_REPLIES_TAG_PREFIX
import com.android.purebilibili.feature.video.ui.components.COMMENT_PICTURE_TAG_PREFIX
import com.android.purebilibili.feature.video.ui.components.SUB_REPLY_DETAIL_ITEM_TAG_PREFIX
import com.android.purebilibili.feature.video.ui.components.SUB_REPLY_DETAIL_PARTIAL_TAG
import com.android.purebilibili.feature.video.ui.components.SUB_REPLY_DETAIL_HEADER_TAG
import com.android.purebilibili.feature.video.ui.components.SUB_REPLY_DETAIL_CLOSE_TAG
import com.android.purebilibili.feature.video.ui.components.ReplyItemView
import com.android.purebilibili.feature.video.ui.components.SubReplySheet
import com.android.purebilibili.feature.video.viewmodel.SubReplySortMode
import com.android.purebilibili.feature.video.viewmodel.SubReplyUiState
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val SUB_REPLY_DETAIL_LIST_TAG = "subreply_detail_reply_list"
private const val SUB_REPLY_DETAIL_CONVERSATION_TAG_PREFIX = "subreply_detail_conversation_"

@RunWith(AndroidJUnit4::class)
class SubReplyDetailUiRegressionTest {

    @get:Rule
    val composeTestRule = createComposeRule()


    @Test
    fun recoveredTargetWithoutRoot_remainsReadableWithoutFullThreadClaims() {
        val target = buildSubReplyState().items.last().copy(
            content = ReplyContent(message = "readable target without a directed prefix"),
        )
        var replyId: Long? = null
        var loadMoreCount = 0
        composeTestRule.setContent {
            MaterialTheme {
                SubReplySheet(
                    state = SubReplyUiState(
                        visible = true, isEnd = true,
                        items = listOf(target).toImmutableList(),
                        baseItems = listOf(target).toImmutableList(),
                        targetReplyId = target.rpid,
                    ),
                    emoteMap = emptyMap(),
                    onDismiss = {}, onSortModeChange = {}, onRefresh = {},
                    onLoadMore = { loadMoreCount++ },
                    onReplyClick = { replyId = it.rpid },
                )
            }
        }
        composeTestRule.onNodeWithText("readable target without a directed prefix").assertIsDisplayed()
        assertPartialIndicatorBesideTitle("评论详情")
        composeTestRule.onNodeWithTag("subreply_detail_root").assertDoesNotExist()
        composeTestRule.onNodeWithTag("subreply_detail_sort").assertDoesNotExist()
        composeTestRule.onNodeWithText("没有更多了").assertDoesNotExist()
        composeTestRule.onNodeWithText("返回全部回复").assertDoesNotExist()
        composeTestRule.onNodeWithText("相关回复共", substring = true).assertDoesNotExist()
        composeTestRule.onNodeWithText("回复").performClick()
        composeTestRule.runOnIdle {
            assertEquals(target.rpid, replyId)
            assertEquals(0, loadMoreCount)
        }
        composeTestRule.onNodeWithTag("$SUB_REPLY_DETAIL_CONVERSATION_TAG_PREFIX${target.rpid}").performClick()
        composeTestRule.onNodeWithText("对话详情").assertIsDisplayed()
        assertPartialIndicatorBesideTitle("对话详情")
    }

    private fun assertPartialIndicatorBesideTitle(title: String) {
        val indicator = composeTestRule.onNodeWithTag(SUB_REPLY_DETAIL_PARTIAL_TAG)
        indicator.assertIsDisplayed()
        val indicatorBounds = indicator.fetchSemanticsNode().boundsInRoot
        val titleBounds = composeTestRule.onNodeWithText(title).fetchSemanticsNode().boundsInRoot
        val headerBounds = composeTestRule.onNodeWithTag(SUB_REPLY_DETAIL_HEADER_TAG)
            .fetchSemanticsNode().boundsInRoot
        val closeBounds = composeTestRule.onNodeWithTag(SUB_REPLY_DETAIL_CLOSE_TAG)
            .fetchSemanticsNode().boundsInRoot
        assertTrue(indicatorBounds.left >= titleBounds.right)
        assertTrue(indicatorBounds.right <= closeBounds.left)
        assertTrue(indicatorBounds.top >= headerBounds.top)
        assertTrue(indicatorBounds.bottom <= headerBounds.bottom)
        assertTrue(kotlin.math.abs(indicatorBounds.center.y - titleBounds.center.y) <= 1f)
    }

    @Test
    fun replyPrefixWithoutDialog_doesNotOfferConversation() {
        val target = buildSubReplyState().items.last().copy(dialog = 0L)
        composeTestRule.setContent {
            MaterialTheme {
                SubReplySheet(
                    state = SubReplyUiState(
                        visible = true, isEnd = true,
                        items = listOf(target).toImmutableList(),
                    ),
                    emoteMap = emptyMap(), onDismiss = {}, onSortModeChange = {},
                    onRefresh = {}, onLoadMore = {},
                )
            }
        }
        composeTestRule.onNodeWithText(target.content.message).assertIsDisplayed()
        composeTestRule.onNodeWithTag("$SUB_REPLY_DETAIL_CONVERSATION_TAG_PREFIX${target.rpid}").assertDoesNotExist()
    }

    @Test
    fun dynamicCommentDelete_isOwnerOnlyBeforeVotesAndAbsentFromMoreMenu() {
        val currentMid = mutableStateOf<Long?>(42L)
        var deleteCount = 0
        val reply = ReplyItem(
            rpid = 801L,
            mid = 42L,
            member = ReplyMember(mid = "42", uname = "comment author"),
            content = ReplyContent(message = "ownership regression comment"),
        )
        composeTestRule.setContent {
            MaterialTheme {
                LazyColumn {
                    dynamicInlineCommentItems(
                        comments = listOf(reply),
                        isLoading = false,
                        isLoadingMore = false,
                        dynamicAuthorMid = 99L,
                        currentUserMid = currentMid.value,
                        onViewReplies = { _, _ -> },
                        onDelete = { deleteCount++ },
                        onUserClick = {},
                        onImagePreview = { _, _, _, _ -> },
                    )
                }
            }
        }

        val resources = InstrumentationRegistry.getInstrumentation().targetContext.resources
        val delete = composeTestRule.onNodeWithContentDescription(resources.getString(R.string.common_delete))
        delete.assertIsDisplayed()
        val deleteBounds = delete.fetchSemanticsNode().boundsInRoot
        val likeBounds = composeTestRule.onNodeWithContentDescription(resources.getString(R.string.w9v_like))
            .fetchSemanticsNode().boundsInRoot
        val hateBounds = composeTestRule.onNodeWithContentDescription(resources.getString(R.string.vp_cmt_dislike))
            .fetchSemanticsNode().boundsInRoot
        assertEquals(likeBounds.center.y, deleteBounds.center.y, 1f)
        assertEquals(likeBounds.center.y, hateBounds.center.y, 1f)
        assertTrue(deleteBounds.right <= likeBounds.left)
        assertTrue(likeBounds.right <= hateBounds.left)
        delete.performClick()
        composeTestRule.runOnIdle { assertEquals(1, deleteCount) }

        composeTestRule.onNodeWithContentDescription(resources.getString(R.string.vp_cmt_actions_desc)).performClick()
        composeTestRule.onNodeWithText(resources.getString(R.string.vp_cmt_act_copy_all)).assertIsDisplayed()
        composeTestRule.onNodeWithText(resources.getString(R.string.common_delete)).assertDoesNotExist()
        composeTestRule.onNodeWithText(resources.getString(R.string.w10v_delete_comment)).assertDoesNotExist()
        composeTestRule.onNodeWithText(resources.getString(R.string.vp_cmt_act_copy_username)).performClick()

        // A dynamic's owner is still not allowed to delete somebody else's comment.
        composeTestRule.runOnIdle { currentMid.value = 99L }
        delete.assertDoesNotExist()
        composeTestRule.runOnIdle { currentMid.value = 77L }
        delete.assertDoesNotExist()
        composeTestRule.runOnIdle { currentMid.value = 0L }
        delete.assertDoesNotExist()
        composeTestRule.runOnIdle { currentMid.value = null }
        delete.assertDoesNotExist()
    }

    @Test
    fun threadDeletion_usesRealHandlerForRootAndChildWithoutDissolve() {
        val currentMid = mutableStateOf(30L)
        val deletionAvailable = mutableStateOf(true)
        val deletedIds = mutableListOf<Long>()
        val root = buildReplyWithPreview()
        composeTestRule.setContent {
            MaterialTheme {
                SubReplySheet(
                    state = SubReplyUiState(
                        visible = true,
                        rootReply = root.copy(replies = null),
                        items = root.replies.orEmpty().toImmutableList(),
                        isEnd = true,
                    ),
                    emoteMap = emptyMap(),
                    currentMid = currentMid.value,
                    onDeleteComment = if (deletionAvailable.value) ({ deletedIds += it }) else null,
                    onDismiss = {},
                    onSortModeChange = {},
                    onRefresh = {},
                    onLoadMore = {},
                )
            }
        }
        composeTestRule.onNodeWithContentDescription("删除").assertIsDisplayed().performClick()
        composeTestRule.runOnIdle {
            assertEquals(listOf(301L), deletedIds)
            currentMid.value = 10L
        }
        composeTestRule.onNodeWithContentDescription("删除").assertIsDisplayed().performClick()
        composeTestRule.runOnIdle {
            assertEquals(listOf(301L, 100L), deletedIds)
            deletionAvailable.value = false
        }
        composeTestRule.onNodeWithContentDescription("删除").assertDoesNotExist()
    }

    @Test
    fun sortingDispatchesToOwnerAndReflectsItsState() {
        val state = mutableStateOf(buildSubReplyState().copy(isEnd = true))
        val requestedModes = mutableListOf<SubReplySortMode>()
        composeTestRule.setContent {
            MaterialTheme {
                SubReplySheet(
                    state = state.value,
                    emoteMap = emptyMap(),
                    onDismiss = {},
                    onLoadMore = {},
                    onRefresh = {},
                    onSortModeChange = { mode ->
                        requestedModes += mode
                        state.value = state.value.copy(sortMode = mode)
                    },
                )
            }
        }

        composeTestRule.onNodeWithText("按时间").performClick()
        composeTestRule.onNodeWithText("按热度").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithText("按时间").assertIsDisplayed()
        composeTestRule.runOnIdle {
            assertEquals(listOf(SubReplySortMode.HOT, SubReplySortMode.TIME), requestedModes)
            state.value = state.value.copy(isLoading = true)
        }
        composeTestRule.onNodeWithTag("subreply_detail_sort").assertIsNotEnabled()
    }

    @Test
    fun directedChildReply_opensConversationAndReturnsToAllReplies() {
        composeTestRule.setContent {
            MaterialTheme {
                Box(
                    modifier = Modifier.size(width = 390.dp, height = 844.dp)
                ) {
                    SubReplySheet(
                        state = buildSubReplyState(),
                        emoteMap = emptyMap(),
                        onDismiss = {},
                        onSortModeChange = {},
                        onRefresh = {},
                        onLoadMore = {}
                    )
                }
            }
        }

        composeTestRule
            .onNode(
                hasScrollToIndexAction() and
                    hasAnyAncestor(hasTestTag(SUB_REPLY_DETAIL_LIST_TAG))
            )
            .performScrollToNode(hasTestTag("${SUB_REPLY_DETAIL_CONVERSATION_TAG_PREFIX}203"))

        composeTestRule
            .onNodeWithTag("${SUB_REPLY_DETAIL_CONVERSATION_TAG_PREFIX}203")
            .assertIsDisplayed()
            .performClick()
        composeTestRule.onNodeWithText("对话详情").assertIsDisplayed()
        composeTestRule.onNodeWithText("返回全部回复").performClick()
        composeTestRule.onNodeWithTag("${SUB_REPLY_DETAIL_CONVERSATION_TAG_PREFIX}203").assertIsDisplayed()
    }

    @Test
    fun clickingChildReplyPicture_opensThatReplyImage() {
        var previewedImage: String? = null

        composeTestRule.setContent {
            MaterialTheme {
                Box(
                    modifier = Modifier.size(width = 390.dp, height = 844.dp)
                ) {
                    SubReplySheet(
                        state = buildSubReplyState(),
                        emoteMap = emptyMap(),
                        onDismiss = {},
                        onSortModeChange = {},
                        onLoadMore = {},
                        onRefresh = {},
                        onImagePreview = { images, index, _, _ ->
                            previewedImage = images[index]
                        }
                    )
                }
            }
        }

        composeTestRule
            .onNode(
                hasTestTag("${COMMENT_PICTURE_TAG_PREFIX}0") and
                    hasAnyAncestor(hasTestTag("${SUB_REPLY_DETAIL_ITEM_TAG_PREFIX}201"))
            )
            .performClick()

        composeTestRule.runOnIdle {
            assertEquals("https://example.com/reply-image.jpg", previewedImage)
        }
    }

    @Test
    fun clickingSubReplyPreview_opensRootReplyDetail() {
        var openedReplyId: Long? = null

        composeTestRule.setContent {
            MaterialTheme {
                ReplyItemView(
                    item = buildReplyWithPreview(),
                    emoteMap = emptyMap(),
                    onClick = {},
                    onSubClick = { reply, _ -> openedReplyId = reply.rpid },
                    onAvatarClick = {}
                )
            }
        }

        composeTestRule
            .onNodeWithTag("${COMMENT_SUB_REPLY_PREVIEW_TAG_PREFIX}301")
            .performClick()

        composeTestRule.runOnIdle {
            assertEquals(100L, openedReplyId)
        }
    }

    @Test
    fun clickingRootCommentWithSubReplies_opensRootReplyDetail() {
        var openedReplyId: Long? = null

        composeTestRule.setContent {
            MaterialTheme {
                ReplyItemView(
                    item = buildReplyWithPreview(),
                    emoteMap = emptyMap(),
                    onClick = {},
                    onSubClick = { reply, _ -> openedReplyId = reply.rpid },
                    onAvatarClick = {}
                )
            }
        }

        composeTestRule
            .onRoot()
            .performClick()

        composeTestRule.runOnIdle {
            assertEquals(100L, openedReplyId)
        }
    }

    @Test
    fun clickingRootCommentTextWithSubReplies_opensRootReplyDetail() {
        var openedReplyId: Long? = null

        composeTestRule.setContent {
            MaterialTheme {
                ReplyItemView(
                    item = buildReplyWithPreview(),
                    emoteMap = emptyMap(),
                    onClick = {},
                    onSubClick = { reply, _ -> openedReplyId = reply.rpid },
                    onAvatarClick = {}
                )
            }
        }

        composeTestRule
            .onNodeWithText("root")
            .performTouchInput {
                click(center)
            }

        composeTestRule.runOnIdle {
            assertEquals(100L, openedReplyId)
        }
    }

    @Test
    fun clickingSubReplyPreviewText_opensRootReplyDetail() {
        var openedReplyId: Long? = null

        composeTestRule.setContent {
            MaterialTheme {
                ReplyItemView(
                    item = buildReplyWithPreview(),
                    emoteMap = emptyMap(),
                    onClick = {},
                    onSubClick = { reply, _ -> openedReplyId = reply.rpid },
                    onAvatarClick = {}
                )
            }
        }

        composeTestRule
            .onNodeWithText("PreviewReply: preview child reply")
            .performTouchInput {
                click(center)
            }

        composeTestRule.runOnIdle {
            assertEquals(100L, openedReplyId)
        }
    }

    @Test
    fun clickingViewAllRepliesEntry_opensRootReplyDetail() {
        var openedReplyId: Long? = null

        composeTestRule.setContent {
            MaterialTheme {
                ReplyItemView(
                    item = buildReplyWithPreview(),
                    emoteMap = emptyMap(),
                    onClick = {},
                    onSubClick = { reply, _ -> openedReplyId = reply.rpid },
                    onAvatarClick = {}
                )
            }
        }

        composeTestRule
            .onNodeWithTag("${COMMENT_VIEW_ALL_REPLIES_TAG_PREFIX}100")
            .assertIsDisplayed()
            .performClick()

        composeTestRule.runOnIdle {
            assertEquals(100L, openedReplyId)
        }
    }

    @Test
    fun longPressingSubReplyPreview_copiesPreviewText() {
        lateinit var clipboardManager: ClipboardManager
        lateinit var appContext: android.content.Context

        composeTestRule.setContent {
            val context = LocalContext.current
            appContext = context
            clipboardManager = context.getSystemService(ClipboardManager::class.java)
            MaterialTheme {
                ReplyItemView(
                    item = buildReplyWithPreview(),
                    emoteMap = emptyMap(),
                    onClick = {},
                    onSubClick = { _, _ -> },
                    onAvatarClick = {}
                )
            }
        }

        composeTestRule
            .onNodeWithTag("${COMMENT_SUB_REPLY_PREVIEW_TAG_PREFIX}301")
            .performTouchInput {
                longClick(center)
            }

        composeTestRule.runOnIdle {
            val clip = clipboardManager.primaryClip
            val firstItem = clip?.takeIf { it.description.hasMimeType(ClipDescription.MIMETYPE_TEXT_PLAIN) }
                ?.getItemAt(0)
                ?.coerceToText(appContext)
                ?.toString()
            assertEquals("preview child reply", firstItem)
        }
    }

    @Test
    fun detailRootWithPreview_doesNotNestRepliesOrOpenComposerOnBodyTap() {
        var replyTarget: Long? = null
        composeTestRule.setContent {
            MaterialTheme {
                SubReplySheet(
                    state = SubReplyUiState(
                        visible = true,
                        rootReply = buildReplyWithPreview(),
                        isEnd = true,
                    ),
                    emoteMap = emptyMap(),
                    onDismiss = {},
                    onSortModeChange = {},
                    onRefresh = {},
                    onLoadMore = {},
                    onReplyClick = { replyTarget = it.rpid },
                )
            }
        }

        composeTestRule.onNodeWithTag("${COMMENT_SUB_REPLY_PREVIEW_TAG_PREFIX}301").assertDoesNotExist()
        composeTestRule.onNodeWithTag("${COMMENT_VIEW_ALL_REPLIES_TAG_PREFIX}100").assertDoesNotExist()
        composeTestRule.onNodeWithText("root").performTouchInput { click(center) }
        composeTestRule.runOnIdle { assertEquals(null, replyTarget) }
        composeTestRule.onNodeWithText("回复").performClick()
        composeTestRule.runOnIdle { assertEquals(100L, replyTarget) }
    }

    @Test
    fun missingNavigationTarget_isReportedOnlyAfterSuccessfulFinalPage() {
        val state = mutableStateOf(
            buildSubReplyState().copy(targetReplyId = 999L, error = "网络连接失败")
        )
        var loadMoreCount = 0
        composeTestRule.setContent {
            MaterialTheme {
                SubReplySheet(
                    state = state.value,
                    emoteMap = emptyMap(),
                    onDismiss = {},
                    onSortModeChange = {},
                    onRefresh = {},
                    onLoadMore = { loadMoreCount++ },
                )
            }
        }
        composeTestRule.onNodeWithText("未找到目标回复，可能已删除或不可见").assertDoesNotExist()
        composeTestRule.runOnIdle {
            assertEquals(0, loadMoreCount)
            state.value = state.value.copy(error = null, isEnd = true)
        }
        composeTestRule.onNodeWithText("未找到目标回复，可能已删除或不可见").assertIsDisplayed()
    }

    @Test
    fun appendedParent_keepsTheReadingPositionWhenItsReplyMovesFarDown() = withThreadedReplies {
        val initial = buildSubReplyState()
        val rootId = requireNotNull(initial.rootReply).rpid
        val parent = ReplyItem(rpid = 401L, root = rootId, parent = rootId)
        val child = ReplyItem(rpid = 402L, root = rootId, parent = parent.rpid,
            content = ReplyContent(message = "正在读的回复"))
        val otherReplies = (1L..120L).map { index ->
            ReplyItem(rpid = 1_000L + index, root = rootId, parent = rootId)
        }
        val nextPage = listOf(parent) + (1L..15L).map { index ->
            ReplyItem(rpid = 2_000L + index, root = rootId, parent = parent.rpid)
        }
        val state = mutableStateOf(initial.copy(items = (listOf(child) + otherReplies).toImmutableList(), isEnd = true))
        composeTestRule.setContent {
            MaterialTheme {
                SubReplySheet(
                    state = state.value, emoteMap = emptyMap(),
                    onDismiss = {}, onSortModeChange = {}, onRefresh = {}, onLoadMore = {},
                )
            }
        }

        val list = composeTestRule.onNode(hasScrollToIndexAction() and hasAnyAncestor(hasTestTag(SUB_REPLY_DETAIL_LIST_TAG)))
        list.performScrollToIndex(1)
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule.onAllNodes(androidx.compose.ui.test.hasText("上一级回复暂不可见"))
                .fetchSemanticsNodes().isNotEmpty()
        }
        val replyRow = composeTestRule.onNodeWithTag("$SUB_REPLY_DETAIL_ITEM_TAG_PREFIX${child.rpid}")
        val before = replyRow.assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        composeTestRule.runOnIdle {
            state.value = state.value.copy(items = (state.value.items + nextPage).toImmutableList(), page = 2)
        }

        val after = replyRow.assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        assertEquals(before.top, after.top, 1f)
        assertTrue(after.left > before.left)
        composeTestRule.onNodeWithText("上一级回复暂不可见").assertDoesNotExist()
    }

    @Test
    fun collapsedBranch_loadsAtTheBottomAndStopsWhenThePageAddsOnlyHiddenReplies() = withThreadedReplies {
        val initial = buildSubReplyState()
        val rootId = requireNotNull(initial.rootReply).rpid
        val branch = ReplyItem(rpid = 401L, root = rootId, parent = rootId)
        val child = ReplyItem(rpid = 402L, root = rootId, parent = branch.rpid,
            content = ReplyContent(message = "折叠中的回复"))
        val otherReplies = (1L..14L).map { index ->
            ReplyItem(rpid = 1_000L + index, root = rootId, parent = rootId)
        }
        val state = mutableStateOf(initial.copy(
            items = (listOf(branch, child) + otherReplies).toImmutableList(), isEnd = true,
        ))
        var requests = 0
        composeTestRule.setContent {
            MaterialTheme {
                SubReplySheet(
                    state = state.value, emoteMap = emptyMap(),
                    onDismiss = {}, onSortModeChange = {}, onRefresh = {},
                    onLoadMore = {
                        requests++
                        val newChild = child.copy(rpid = 3_000L + requests)
                        state.value = state.value.copy(
                            items = (state.value.items + newChild).toImmutableList(),
                            page = state.value.page + 1,
                            isEnd = requests >= 2,
                        )
                    },
                )
            }
        }

        val list = composeTestRule.onNode(hasScrollToIndexAction() and hasAnyAncestor(hasTestTag(SUB_REPLY_DETAIL_LIST_TAG)))
        val collapse = androidx.compose.ui.test.hasText("收起回复")
        list.performScrollToIndex(1)
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule.onAllNodes(collapse).fetchSemanticsNodes().isNotEmpty()
        }
        list.performScrollToNode(collapse)
        composeTestRule.onNode(collapse).performClick()
        composeTestRule.runOnIdle { state.value = state.value.copy(isEnd = false) }

        list.performScrollToIndex(otherReplies.size + 2)
        composeTestRule.waitUntil(timeoutMillis = 5_000) { state.value.page >= 2 }
        composeTestRule.runOnIdle { assertEquals(1, requests) }
        composeTestRule.onNodeWithText("加载更多回复").assertIsDisplayed()
        composeTestRule.onNodeWithText("折叠中的回复").assertDoesNotExist()
        composeTestRule.runOnIdle { state.value = state.value.copy(isEnd = true) }
    }

    @Test
    fun deepThread_collapsingAncestorPreservesNestedCollapseAndSiblingBranches() = withThreadedReplies {
        val initial = buildSubReplyState()
        val root = requireNotNull(initial.rootReply).copy(content = ReplyContent(message = "主评论"))
        fun reply(id: Long, parent: Long, name: String, body: String) = ReplyItem(
            rpid = id, root = root.rpid, parent = parent, mid = id,
            member = ReplyMember(mid = id.toString(), uname = name),
            content = ReplyContent(message = body),
        )
        val state = initial.copy(
            rootReply = root, isEnd = true,
            items = listOf(
                reply(201, root.rpid, "小雨", "第一条讨论"),
                reply(202, 201, "山茶", "分支一"),
                reply(203, 202, "青松", "第三层：这里有两个并列回复"),
                reply(204, 203, "白露", "第四层：较长的正文应当自然换行，不应被树状连线或右边的按钮遮挡。"),
                reply(205, 204, "秋水", "第五层"),
                reply(206, 205, "远山", "第六层"),
                reply(207, 203, "星河", "第四层的另一条回复"),
                reply(208, 202, "竹影", "第三层的另一条回复"),
                reply(209, 201, "落日", "分支二"),
                reply(210, root.rpid, "海风", "独立讨论"),
                reply(211, 210, "云朵", "独立讨论的回复"),
            ).toImmutableList(),
        )
        composeTestRule.setContent {
            MaterialTheme {
                SubReplySheet(
                    state = state, emoteMap = emptyMap(), onDismiss = {},
                    onSortModeChange = {}, onRefresh = {}, onLoadMore = {},
                )
            }
        }
        val list = composeTestRule.onNode(hasScrollToIndexAction() and hasAnyAncestor(hasTestTag(SUB_REPLY_DETAIL_LIST_TAG)))
        fun item(id: Int) = composeTestRule.onNodeWithTag("$SUB_REPLY_DETAIL_ITEM_TAG_PREFIX$id", useUnmergedTree = true)
        fun action(id: Int, label: String) = composeTestRule.onNode(
            hasText(label) and hasAnyAncestor(hasTestTag("$SUB_REPLY_DETAIL_ITEM_TAG_PREFIX$id")),
        )
        fun left(index: Int, id: Int): Float {
            list.performScrollToIndex(index)
            return item(id).assertIsDisplayed().fetchSemanticsNode().boundsInRoot.left
        }
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule.onAllNodes(hasText("收起回复")).fetchSemanticsNodes().isNotEmpty()
        }
        val first = left(1, 201)
        val second = left(2, 202)
        val third = left(3, 203)
        assertTrue(first < second && second < third)
        val railX = third + with(composeTestRule.density) { 30.dp.toPx() }
        assertTrue(action(203, "收起回复").fetchSemanticsNode().boundsInRoot.left > railX)
        assertTrue(
            composeTestRule.onNodeWithText("第三层：这里有两个并列回复", useUnmergedTree = true)
                .fetchSemanticsNode().boundsInRoot.left > railX
        )
        val fourth = left(4, 204)
        val fifth = left(5, 205)
        val sixth = left(6, 206)
        assertTrue(third <= fourth && fourth <= fifth && fifth <= sixth)
        assertEquals(fourth, left(7, 207), 1f)
        assertEquals(third, left(8, 208), 1f)
        assertEquals(second, left(9, 209), 1f)
        assertEquals(first, left(10, 210), 1f)

        list.performScrollToIndex(3)
        action(203, "收起回复").performClick()
        action(203, "展开 4 条回复").assertIsDisplayed()
        item(204).assertDoesNotExist()
        list.performScrollToIndex(1)
        action(201, "收起回复").performClick()
        action(201, "展开 8 条回复").assertIsDisplayed()
        item(202).assertDoesNotExist()
        item(211).assertIsDisplayed()
        action(201, "展开 8 条回复").performClick()
        list.performScrollToIndex(3)
        action(203, "展开 4 条回复").performClick()
        assertEquals(sixth, left(6, 206), 1f)
        assertEquals(first, left(10, 210), 1f)
    }

    private fun withThreadedReplies(test: () -> Unit) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val previous = runBlocking {
            SettingsManager.getSubReplyThreadedEnabled(context).first().also {
                SettingsManager.setSubReplyThreadedEnabled(context, true)
            }
        }
        try {
            test()
        } finally {
            runBlocking { SettingsManager.setSubReplyThreadedEnabled(context, previous) }
        }
    }

    @Test
    fun laterPageTarget_isLocatedOnceAndDoesNotOverrideSubsequentReading() {
        val initial = buildSubReplyState()
        val firstPage = (1L..20L).map { id ->
            initial.items.first().copy(
                rpid = id + 1000L,
                content = ReplyContent(message = "分页回复 $id"),
            )
        }
        val target = firstPage.last().copy(
            rpid = 2000L,
            content = ReplyContent(message = "需要定位的回复"),
        )
        val state = mutableStateOf(initial.copy(items = firstPage.toImmutableList(), targetReplyId = target.rpid))
        composeTestRule.setContent {
            MaterialTheme {
                SubReplySheet(
                    state = state.value,
                    emoteMap = emptyMap(),
                    onDismiss = {},
                    onSortModeChange = {},
                    onRefresh = {},
                    onLoadMore = {
                        state.value = state.value.copy(
                            items = (firstPage + target).toImmutableList(),
                            page = 2,
                            isEnd = true,
                        )
                    },
                )
            }
        }
        composeTestRule.onNodeWithText("需要定位的回复").assertIsDisplayed()
        composeTestRule.onNode(
            hasScrollToIndexAction() and hasAnyAncestor(hasTestTag(SUB_REPLY_DETAIL_LIST_TAG))
        ).performScrollToIndex(0)
        composeTestRule.onNodeWithText("root comment with picture").assertIsDisplayed()
        composeTestRule.runOnIdle {
            state.value = state.value.copy(isRefreshing = true, isLoading = true)
        }
        composeTestRule.runOnIdle {
            state.value = state.value.copy(isRefreshing = false, isLoading = false)
        }
        composeTestRule.onNodeWithText("root comment with picture").assertIsDisplayed()
        composeTestRule.onNodeWithText("需要定位的回复").assertIsNotDisplayed()
    }

    @Test
    fun fallbackConversation_waitsForContextThenLocatesTargetWithoutReplayingTheJump() {
        val target = buildSubReplyState().items.last().copy(
            content = ReplyContent(message = "对话组中的目标回复"),
        )
        val earlier = (1L..20L).map { id ->
            target.copy(rpid = 1000L + id, content = ReplyContent(message = "对话上文 $id"))
        }
        val state = mutableStateOf(SubReplyUiState(
            visible = true, isLoading = true,
            items = listOf(target).toImmutableList(),
            baseItems = listOf(target).toImmutableList(),
            targetReplyId = target.rpid, conversationAnchor = target,
        ))
        composeTestRule.setContent {
            MaterialTheme {
                SubReplySheet(
                    state = state.value, emoteMap = emptyMap(),
                    onDismiss = {}, onSortModeChange = {}, onRefresh = {}, onLoadMore = {},
                )
            }
        }
        composeTestRule.runOnIdle {
            state.value = state.value.copy(
                items = (earlier + target).toImmutableList(), isLoading = false, isEnd = true,
            )
        }
        composeTestRule.onNodeWithText("对话组中的目标回复").assertIsDisplayed()
        composeTestRule.onNode(
            hasScrollToIndexAction() and hasAnyAncestor(hasTestTag(SUB_REPLY_DETAIL_LIST_TAG))
        ).performScrollToIndex(0)
        composeTestRule.onNodeWithText("对话上文 1").assertIsDisplayed()
        composeTestRule.runOnIdle {
            state.value = state.value.copy(isLoading = true, isRefreshing = true)
        }
        composeTestRule.runOnIdle {
            state.value = state.value.copy(isLoading = false, isRefreshing = false)
        }
        composeTestRule.onNodeWithText("对话上文 1").assertIsDisplayed()
        composeTestRule.onNodeWithText("对话组中的目标回复").assertIsNotDisplayed()
    }

    @Test
    fun failedTargetPage_retryLocatesReplyWithoutResettingTheNavigationRequest() {
        val initial = buildSubReplyState()
        val replies = (1L..20L).map { id ->
            initial.items.first().copy(rpid = 1000L + id, content = ReplyContent(message = "已加载回复 $id"))
        }
        val target = replies.last().copy(rpid = 2000L, content = ReplyContent(message = "重试后定位的回复"))
        val state = mutableStateOf(
            initial.copy(items = replies.toImmutableList(), targetReplyId = target.rpid, error = "目标页读取失败")
        )
        composeTestRule.setContent {
            MaterialTheme {
                SubReplySheet(
                    state = state.value,
                    emoteMap = emptyMap(),
                    onDismiss = {},
                    onSortModeChange = {},
                    onRefresh = { state.value = state.value.copy(targetReplyId = 0L, error = null, isEnd = true) },
                    onLoadMore = {
                        state.value = state.value.copy(items = (replies + target).toImmutableList(), error = null, isEnd = true, page = 2)
                    },
                )
            }
        }
        composeTestRule.onNode(
            hasScrollToIndexAction() and hasAnyAncestor(hasTestTag(SUB_REPLY_DETAIL_LIST_TAG))
        ).performScrollToNode(androidx.compose.ui.test.hasText("目标页读取失败，点击重试"))
        composeTestRule.onNodeWithText("目标页读取失败，点击重试").performClick()
        composeTestRule.onNodeWithText("重试后定位的回复").assertIsDisplayed()
    }

    private fun buildSubReplyState(): SubReplyUiState {
        return SubReplyUiState(
            visible = true,
            rootReply = ReplyItem(
                rpid = 101L,
                mid = 11L,
                ctime = 1_700_000_000L,
                member = ReplyMember(
                    mid = "11",
                    uname = "RootAuthor"
                ),
                content = ReplyContent(
                    message = "root comment with picture",
                    pictures = listOf(
                        ReplyPicture(
                            imgSrc = "https://example.com/root-image.jpg",
                            imgWidth = 720,
                            imgHeight = 720
                        )
                    )
                )
            ),
            items = listOf(
                ReplyItem(
                    rpid = 201L,
                    mid = 12L,
                    root = 101L,
                    ctime = 1_700_000_060L,
                    member = ReplyMember(
                        mid = "12",
                        uname = "ReplyWithPicture"
                    ),
                    content = ReplyContent(
                        message = "reply image",
                        pictures = listOf(
                            ReplyPicture(
                                imgSrc = "https://example.com/reply-image.jpg",
                                imgWidth = 640,
                                imgHeight = 640
                            )
                        )
                    )
                ),
                ReplyItem(
                    rpid = 202L,
                    mid = 13L,
                    root = 101L,
                    ctime = 1_700_000_090L,
                    member = ReplyMember(
                        mid = "13",
                        uname = "ReplyTextOnly"
                    ),
                    content = ReplyContent(message = "plain reply")
                ),
                ReplyItem(
                    rpid = 203L,
                    mid = 14L,
                    root = 101L,
                    parent = 202L,
                    dialog = 202L,
                    ctime = 1_700_000_120L,
                    member = ReplyMember(
                        mid = "14",
                        uname = "ReplyDirected",
                        garbCardNumber = "13992"
                    ),
                    content = ReplyContent(message = "回复 @ReplyTextOnly：没错")
                )
            ).toImmutableList()
        )
    }

    private fun buildReplyWithPreview(): ReplyItem {
        return ReplyItem(
            rpid = 100L,
            mid = 10L,
            rcount = 5,
            ctime = 1_700_000_000L,
            member = ReplyMember(
                mid = "10",
                uname = "RootAuthor"
            ),
            content = ReplyContent(message = "root"),
            replies = listOf(
                ReplyItem(
                    rpid = 301L,
                    mid = 30L,
                    root = 100L,
                    ctime = 1_700_000_030L,
                    member = ReplyMember(
                        mid = "30",
                        uname = "PreviewReply"
                    ),
                    content = ReplyContent(message = "preview child reply")
                )
            )
        )
    }
}
