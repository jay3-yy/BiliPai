package com.android.purebilibili.feature.video.screen

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.LookaheadScope
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class VideoCommentLayoutSwitchUiTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun commentsKeepTheirPositionAndScrollAfterLeavingTheTabletPane() {
        val tablet = mutableStateOf(false)
        val video = mutableStateOf("first")
        lateinit var list: LazyListState
        rule.setContent {
            val state = rememberDetailCommentListState(video.value, tablet.value)
            list = state
            if (tablet.value) {
                LookaheadScope { Comments(state) }
            } else {
                Comments(state)
            }
        }

        val comments = rule.onNodeWithTag("comments")
        comments.performScrollToIndex(12)
        rule.runOnIdle { tablet.value = true }
        rule.runOnIdle { assertEquals(12, list.firstVisibleItemIndex) }
        comments.performScrollToIndex(24)
        rule.runOnIdle { tablet.value = false }
        rule.runOnIdle { assertEquals(24, list.firstVisibleItemIndex) }
        comments.performTouchInput { swipeUp() }
        rule.runOnIdle {
            assertTrue(list.firstVisibleItemIndex > 24)
            video.value = "second"
        }
        rule.runOnIdle { assertEquals(0, list.firstVisibleItemIndex) }
    }

    @Composable
    private fun Comments(state: LazyListState) {
        LazyColumn(Modifier.size(200.dp).testTag("comments"), state = state) {
            items(count = 200, key = { it }, contentType = { "comment" }) {
                Box(Modifier.size(160.dp, 40.dp))
            }
        }
    }
}
