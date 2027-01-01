package com.android.purebilibili.feature.video.ui.components

import android.content.res.Configuration
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTouchHeightIsEqualTo
import androidx.compose.ui.test.assertTouchWidthIsEqualTo
import androidx.compose.ui.test.assertWidthIsAtLeast
import com.android.purebilibili.core.ui.LocalCommentReplyPreviewVisible
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.platform.app.InstrumentationRegistry
import com.android.purebilibili.R
import com.android.purebilibili.data.model.response.ReplyCardLabel
import com.android.purebilibili.data.model.response.ReplyControl
import com.android.purebilibili.data.model.response.ReplyContent
import com.android.purebilibili.data.model.response.ReplyItem
import com.android.purebilibili.data.model.response.ReplyMember
import com.android.purebilibili.data.model.response.ReplyUpAction
import com.android.purebilibili.feature.aicu.LocalAicuNavigation
import com.android.purebilibili.feature.video.viewmodel.LocalReplyTranslation
import com.android.purebilibili.feature.video.viewmodel.ReplyTranslationViewModel
import java.util.Locale
import org.junit.Rule
import org.junit.Test

class ReplyMenuUiRegressionTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun threeDotMenuShowsAllAvailableActions() {
        showComment()
        rule.onNodeWithContentDescription(label(R.string.vp_cmt_actions_desc)).performClick()
        rule.onNodeWithText(label(R.string.vp_cmt_act_check_fraud)).assertExists()
        threeDotOnlyActions().forEach { it.assertExists() }
    }

    @Test
    fun longPressMenuKeepsCommentActionsButHidesThreeDotOnlyActions() {
        showComment()
        rule.onNodeWithText("测试评论正文").performTouchInput { longClick() }
        rule.onNodeWithText(label(R.string.vp_cmt_act_check_fraud)).assertExists()
        threeDotOnlyActions().forEach { it.assertDoesNotExist() }
    }

    @Test
    fun tappingNicknameOpensAuthorWithoutFiringCommentOrThreadClick() {
        val avatars = mutableListOf<String>()
        var commentClicks = 0
        var threadClicks = 0
        showComment(
            onAvatarClick = { avatars += it },
            onClick = { commentClicks++ },
            onSubClick = { _, _ -> threadClicks++ },
        )

        rule.onNodeWithText("测试作者", useUnmergedTree = true).performTouchInput { click() }

        rule.runOnIdle {
            assertEquals(listOf("123"), avatars)
            assertEquals(0, commentClicks)
            assertEquals(0, threadClicks)
        }
    }

    @Test
    fun tappingNicknameWithInvalidMidDoesNotNavigateOrOpenRow() {
        val avatars = mutableListOf<String>()
        var commentClicks = 0
        var threadClicks = 0
        showComment(
            item = ReplyItem(
                rpid = 43L,
                mid = 0L,
                member = ReplyMember(mid = "invalid", uname = "无效作者"),
                content = ReplyContent(message = "测试评论正文"),
            ),
            onAvatarClick = { avatars += it },
            onClick = { commentClicks++ },
            onSubClick = { _, _ -> threadClicks++ },
        )

        rule.onNodeWithText("无效作者", useUnmergedTree = true).performTouchInput { click() }

        rule.runOnIdle {
            assertTrue(avatars.isEmpty())
            assertEquals(0, commentClicks)
            assertEquals(0, threadClicks)
        }
    }

    @Test
    fun longPressOnNicknameKeepsCommentActionsMenu() {
        showComment()
        rule.onNodeWithText("测试作者", useUnmergedTree = true).performTouchInput { longClick() }
        rule.onNodeWithText(label(R.string.vp_cmt_act_check_fraud)).assertExists()
        threeDotOnlyActions().forEach { it.assertDoesNotExist() }
    }

    @Test
    fun tappingAvatarStillOpensAuthorWithoutFiringCommentOrThreadClick() {
        val avatars = mutableListOf<String>()
        var commentClicks = 0
        var threadClicks = 0
        showComment(
            onAvatarClick = { avatars += it },
            onClick = { commentClicks++ },
            onSubClick = { _, _ -> threadClicks++ },
        )
        val policy = resolveReplyItemLayoutPolicy()
        val avatarCenter = with(rule.density) {
            Offset(
                x = (policy.horizontalPaddingDp.dp + policy.avatarSizeDp.dp / 2).toPx(),
                y = (ReplyItemTopPadding + policy.avatarSizeDp.dp / 2).toPx(),
            )
        }

        rule.onRoot().performTouchInput { click(avatarCenter) }

        rule.runOnIdle {
            assertEquals(listOf("123"), avatars)
            assertEquals(0, commentClicks)
            assertEquals(0, threadClicks)
        }
    }

    @Test
    fun translatedActionAndCreatorLabelFitOneRowAt360Dp() =
        assertSingleLineFooter(360.dp, translated = true, ownerInConversation = false)

    @Test
    fun ownerConversationActionsFitOneRowAt360Dp() =
        assertSingleLineFooter(360.dp, translated = false, ownerInConversation = true)

    @Test
    fun ownerConversationActionsFitOneRowAtSecondLevelOn411Dp() =
        assertSingleLineFooter(411.dp - 48.dp, translated = false, ownerInConversation = true)

    @Test
    fun translatedOwnerActionsFitOneRowAtSecondLevelOn411Dp() =
        assertSingleLineFooter(411.dp - 48.dp, translated = true, ownerInConversation = true)

    @Test
    fun translatedOwnerActionsFitOneRowAtSecondLevelOn360Dp() =
        assertSingleLineFooter(360.dp - 48.dp, translated = true, ownerInConversation = true)

    private fun assertSingleLineFooter(width: Dp, translated: Boolean, ownerInConversation: Boolean) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val resources = context.createConfigurationContext(
            Configuration(context.resources.configuration).apply { setLocale(Locale.SIMPLIFIED_CHINESE) }
        ).resources
        val translation = if (translated) ReplyTranslationViewModel() else null
        val creatorLabel = "UP主觉得很赞"
        rule.setContent {
            MaterialTheme {
                CompositionLocalProvider(
                    LocalResources provides resources,
                    LocalDensity provides Density(LocalDensity.current.density, 1f),
                    LocalCommentReplyPreviewVisible provides true,
                    LocalReplyTranslation provides translation,
                ) {
                    ReplyItemView(
                        modifier = Modifier.width(width),
                        item = ReplyItem(
                            rpid = 42L,
                            oid = 123L,
                            member = ReplyMember(mid = "123", uname = "测试作者"),
                            content = ReplyContent(message = "A comment with translation"),
                            replyControl = ReplyControl(translationSwitch = if (translated) 2 else 0),
                            cardLabels = if (ownerInConversation) emptyList() else listOf(ReplyCardLabel(textContent = creatorLabel)),
                            upAction = if (ownerInConversation) ReplyUpAction(like = true, reply = false) else null,
                            like = 123,
                        ),
                        onClick = {},
                        onSubClick = { _, _ -> },
                        showUpFlag = true,
                        onDeleteClick = if (ownerInConversation) ({}) else null,
                        onConversationClick = if (ownerInConversation) ({}) else null,
                        onLikeClick = {},
                        onHateClick = {},
                        onAvatarClick = {},
                    )
                }
            }
        }
        val reply = rule.onNodeWithText(resources.getString(R.string.vp_cmt_act_reply))
        val translate = rule.onNodeWithText(resources.getString(R.string.vp_cmt_translate))
        val badge = rule.onNodeWithText(creatorLabel, useUnmergedTree = true)
        val like = rule.onNodeWithContentDescription(resources.getString(R.string.w9v_like))
        val hate = rule.onNodeWithContentDescription(resources.getString(R.string.vp_cmt_dislike))
        val actions = buildList {
            add(reply)
            if (translated) add(translate)
            if (ownerInConversation) {
                add(rule.onNodeWithText(resources.getString(R.string.vp_cmt_view_thread)))
                add(rule.onNodeWithContentDescription(resources.getString(R.string.common_delete)))
            }
            add(like)
            add(hate)
        }
        val bounds = actions.map { it.assertIsDisplayed().fetchSemanticsNode().boundsInRoot }
        val badgeBounds = badge.assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val body = rule.onNodeWithText("A comment with translation", useUnmergedTree = true)
        assertTrue("Creator like belongs above the body", badgeBounds.bottom <= body.fetchSemanticsNode().boundsInRoot.top)
        if (ownerInConversation) {
            rule.onNodeWithContentDescription(resources.getString(R.string.common_delete))
                .assertTouchWidthIsEqualTo(48.dp).assertTouchHeightIsEqualTo(48.dp)
        }
        for (item in bounds) {
            assertEquals("Footer wrapped at $width: $bounds", bounds.first().center.y, item.center.y, 1f)
            assertTrue(item.height < with(rule.density) { 48.dp.toPx() })
        }
        bounds.zipWithNext { left, right -> assertTrue("Footer overlaps: $bounds", left.right <= right.left) }
        assertFooterTouchTargets(reply, like, hate)
    }

    @Test
    fun deleteStaysImmediatelyBeforeVotesWhenFooterWraps() {
        var deletes = 0
        showComment(width = 220.dp, onDelete = { deletes++ }, onLike = {}, onHate = {})
        val delete = rule.onNodeWithContentDescription(label(R.string.common_delete))
        val like = rule.onNodeWithContentDescription(label(R.string.w9v_like))
        val hate = rule.onNodeWithContentDescription(label(R.string.vp_cmt_dislike))
        val deleteBounds = delete.assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val likeBounds = like.assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val hateBounds = hate.assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        assertEquals(likeBounds.center.y, deleteBounds.center.y, 1f)
        assertEquals(likeBounds.center.y, hateBounds.center.y, 1f)
        assertTrue(deleteBounds.right <= likeBounds.left && likeBounds.right <= hateBounds.left)
        val menuBounds = rule.onNodeWithContentDescription(label(R.string.vp_cmt_actions_desc))
            .fetchSemanticsNode().boundsInRoot
        val endPadding = with(rule.density) { resolveReplyItemLayoutPolicy().horizontalPaddingDp.dp.roundToPx() }
        assertEquals(menuBounds.center.x - endPadding, hateBounds.center.x, 1f)
        delete.assertTouchHeightIsEqualTo(48.dp).performClick()
        rule.runOnIdle { assertEquals(1, deletes) }
    }

    @Test
    fun narrowFooterKeepsReactionsTogetherAndBothButtonsClickable() {
        val clicks = mutableListOf<String>()
        showComment(width = 172.dp, fontScale = 1.4f, onLike = { clicks.add("like") }, onHate = { clicks.add("hate") })
        val reply = rule.onNodeWithText(label(R.string.vp_cmt_act_reply))
        val like = rule.onNodeWithContentDescription(label(R.string.w9v_like))
        val hate = rule.onNodeWithContentDescription(label(R.string.vp_cmt_dislike))
        reply.assertIsDisplayed()
        val likeBounds = like.assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val hateBounds = hate.assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        assertTrue(likeBounds.right <= hateBounds.left)
        assertEquals(likeBounds.center.y, hateBounds.center.y, 1f)
        assertFooterTouchTargets(reply, like, hate)
        like.performClick()
        hate.performClick()
        rule.runOnIdle { assertEquals(listOf("like", "hate"), clicks) }
    }

    private fun assertFooterTouchTargets(
        reply: SemanticsNodeInteraction,
        like: SemanticsNodeInteraction,
        hate: SemanticsNodeInteraction,
    ) {
        reply.assertWidthIsAtLeast(48.dp).assertTouchHeightIsEqualTo(48.dp)
        like.assertWidthIsAtLeast(48.dp).assertTouchHeightIsEqualTo(48.dp)
        hate.assertTouchWidthIsEqualTo(48.dp).assertTouchHeightIsEqualTo(48.dp)
    }

    private fun showComment(
        width: Dp? = null,
        fontScale: Float = 1f,
        onDelete: (() -> Unit)? = null,
        onLike: (() -> Unit)? = null,
        onHate: (() -> Unit)? = null,
        item: ReplyItem = ReplyItem(
            rpid = 42L,
            mid = 123L,
            member = ReplyMember(mid = "123", uname = "测试作者"),
            content = ReplyContent(message = "测试评论正文"),
        ),
        onClick: () -> Unit = {},
        onSubClick: (ReplyItem, Long) -> Unit = { _, _ -> },
        onAvatarClick: (String) -> Unit = {},
    ) {
        rule.setContent {
            MaterialTheme {
                val density = LocalDensity.current
                CompositionLocalProvider(
                    LocalAicuNavigation provides {},
                    LocalCommentReplyPreviewVisible provides true,
                    LocalDensity provides Density(density.density, fontScale),
                ) {
                    ReplyItemView(
                        modifier = if (width != null) Modifier.width(width) else Modifier,
                        onDeleteClick = onDelete,
                        onLikeClick = onLike,
                        onHateClick = onHate,
                        item = item,
                        onClick = onClick,
                        onSubClick = onSubClick,
                        onCheckFraudClick = {},
                        onAvatarClick = onAvatarClick,
                    )
                }
            }
        }
    }

    private fun threeDotOnlyActions() = listOf(
        rule.onNodeWithText(label(R.string.vp_cmt_act_query_author)),
        rule.onNodeWithText(label(R.string.vp_cmt_act_share)),
        rule.onNode(hasText(label(R.string.vp_cmt_time_style_abs)) or hasText(label(R.string.vp_cmt_time_style_rel))),
        rule.onNode(hasText(label(R.string.vp_cmt_hide_reply_btn)) or hasText(label(R.string.vp_cmt_show_reply_btn))),
    )

    private fun label(id: Int): String = InstrumentationRegistry.getInstrumentation().targetContext.getString(id)
}
