package com.Android.purebilibili.feature.video.ui.components

import androidx.compose.material3.MaterialTheme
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
import com.android.purebilibili.feature.video.ui.components.ReplyItemView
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

    private fun showComment() {
        rule.setContent {
            MaterialTheme {
                CompositionLocalProvider(LocalAicuNavigation provides {}) {
                    ReplyItemView(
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
