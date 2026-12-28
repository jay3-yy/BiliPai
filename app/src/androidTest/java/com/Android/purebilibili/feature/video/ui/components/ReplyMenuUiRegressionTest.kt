package com.android.purebilibili.feature.video.ui.components

import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.assertIsDisplayed
import com.android.purebilibili.core.ui.LocalCommentReplyPreviewVisible
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.platform.app.InstrumentationRegistry
import com.android.purebilibili.R
import com.android.purebilibili.data.model.response.ReplyContent
import com.android.purebilibili.data.model.response.ReplyItem
import com.android.purebilibili.data.model.response.ReplyMember
import com.android.purebilibili.feature.aicu.LocalAicuNavigation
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
    fun narrowFooterMovesReactionsTogetherAndBothButtonsRemainClickable() {
        val clicks = mutableListOf<String>()
        showComment(narrow = true, onLike = { clicks.add("like") }, onHate = { clicks.add("hate") })
        val reply = rule.onNodeWithText(label(R.string.vp_cmt_act_reply))
        val like = rule.onNodeWithContentDescription(label(R.string.w9v_like))
        val hate = rule.onNodeWithContentDescription(label(R.string.vp_cmt_dislike))
        val replyBounds = reply.assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val likeBounds = like.assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val hateBounds = hate.assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        assertTrue(replyBounds.bottom <= likeBounds.top + 1f)
        assertEquals(likeBounds.center.y, hateBounds.center.y, 1f)
        val minSize = with(rule.density) { 48.dp.roundToPx() }
        for (bounds in listOf(replyBounds, likeBounds, hateBounds)) {
            assertTrue(bounds.width >= minSize - 1 && bounds.height >= minSize - 1)
        }
        like.performClick()
        hate.performClick()
        rule.runOnIdle { assertEquals(listOf("like", "hate"), clicks) }
    }

    private fun showComment(
        narrow: Boolean = false,
        onLike: (() -> Unit)? = null,
        onHate: (() -> Unit)? = null,
    ) {
        rule.setContent {
            MaterialTheme {
                val density = LocalDensity.current
                CompositionLocalProvider(
                    LocalAicuNavigation provides {},
                    LocalCommentReplyPreviewVisible provides true,
                    LocalDensity provides if (narrow) Density(density.density, 1.4f) else density,
                ) {
                    ReplyItemView(
                        modifier = if (narrow) Modifier.width(172.dp) else Modifier,
                        onLikeClick = onLike,
                        onHateClick = onHate,
                        item = ReplyItem(
                            rpid = 42L,
                            mid = 123L,
                            member = ReplyMember(mid = "123", uname = "测试作者"),
                            content = ReplyContent(message = "测试评论正文"),
                        ),
                        onClick = {},
                        onSubClick = { _, _ -> },
                        onCheckFraudClick = {},
                        onAvatarClick = {},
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
