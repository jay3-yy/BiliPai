package com.android.purebilibili.feature.video.screen

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.LookaheadScope
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import com.android.purebilibili.data.model.response.RelatedVideo
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class RelatedReadingPositionUiTest {
    @get:Rule val rule = createComposeRule()

    private val videos = (1..40).map { RelatedVideo(bvid = "BV$it", cid = it.toLong()) }
    private val rows = mutableStateOf(videos)
    private val tablet = mutableStateOf(false)
    private val intro = LazyListState()
    private val pane = LazyListState()

    private fun showLists() {
        rule.setContent {
            CompositionLocalProvider(LocalRelatedReadingPosition provides remember { RelatedReadingPosition() }) {
                val host = if (tablet.value) RelatedListHost.Tablet else RelatedListHost.Intro
                val list = if (tablet.value) pane else intro
                val data = rows.value
                key(host) {
                    RelatedReadingPositionEffect(host, list, data)
                    val content: @Composable () -> Unit = {
                        LazyColumn(Modifier.size(180.dp), state = list) {
                            if (host == RelatedListHost.Intro) {
                                item(key = "intro") { Box(Modifier.size(160.dp, 90.dp)) }
                            }
                            itemsIndexed(data, key = { index, video -> host.rowKey(index, video) }) { _, _ ->
                                Box(Modifier.size(160.dp, 50.dp))
                            }
                        }
                    }
                    if (tablet.value) LookaheadScope { content() } else content()
                }
            }
        }
    }

    @Test
    fun followsVideoAcrossReorderAndDelayedRowsInBothDirections() {
        showLists()
        rule.runOnIdle { intro.requestScrollToItem(9, 12) }
        rule.runOnIdle {
            tablet.value = true
            rows.value = emptyList()
        }
        rule.runOnIdle { rows.value = listOf(RelatedVideo(bvid = "new")) + videos }
        rule.runOnIdle {
            assertEquals(9, pane.firstVisibleItemIndex)
            assertEquals(12, pane.firstVisibleItemScrollOffset)
            pane.requestScrollToItem(18, 7)
        }
        rule.runOnIdle { tablet.value = false }
        rule.runOnIdle {
            assertEquals(19, intro.firstVisibleItemIndex)
            assertEquals(7, intro.firstVisibleItemScrollOffset)
        }
    }

    @Test
    fun untouchedTabletListDoesNotSkipTheDescription() {
        showLists()
        rule.runOnIdle { intro.requestScrollToItem(0, 15) }
        rule.runOnIdle { tablet.value = true }
        rule.runOnIdle { tablet.value = false }
        rule.runOnIdle {
            assertEquals(0, intro.firstVisibleItemIndex)
            assertEquals(15, intro.firstVisibleItemScrollOffset)
        }
    }
}
