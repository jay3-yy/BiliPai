package com.android.purebilibili.feature.video.screen

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.LookaheadScope
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class IntroReadingPositionUiTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun descriptionKeepsTheVisiblePassageAcrossReflowAndFurtherReading() {
        val tablet = mutableStateOf(false)
        val inline = LazyListState()
        val pane = LazyListState()
        val article = (1..150).joinToString("\n") { "第${it}段 这是一段足够长的文字，用于检查窗口宽度变化后的换行。" }
        lateinit var result: TextLayoutResult
        rule.setContent {
            CompositionLocalProvider(LocalIntroReadingPosition provides rememberIntroReadingPosition("BV1")) {
                val wide = tablet.value
                val list = if (wide) pane else inline
                val host = if (wide) IntroHost.TabletPreview else IntroHost.Inline
                key(host) {
                    val layout = rememberIntroTextLayout(host, list, expanded = true)
                    val content: @androidx.compose.runtime.Composable () -> Unit = {
                        LazyColumn(
                            modifier = Modifier.size(if (wide) 150.dp else 260.dp, 180.dp).testTag("intro"),
                            state = list,
                        ) {
                            if (wide) items(3) { Box(Modifier.size(32.dp)) }
                            item {
                                Column(layout.itemModifier) {
                                    Spacer(Modifier.height(if (wide) 20.dp else 64.dp))
                                    BasicText(
                                        text = article,
                                        modifier = layout.textModifier,
                                        onTextLayout = {
                                            result = it
                                            layout.measured(it)
                                        },
                                    )
                                }
                            }
                        }
                    }
                    if (wide) LookaheadScope { content() } else content()
                }
            }
        }

        fun firstLine(list: LazyListState, headerDp: Int): Int {
            val top = with(rule.density) { headerDp.dp.roundToPx() }
            return result.getLineForVerticalPosition((list.firstVisibleItemScrollOffset - top).toFloat())
        }

        val paragraph = article.indexOf("第10段")
        rule.runOnIdle {
            val start = result.getLineTop(result.getLineForOffset(paragraph))
            inline.requestScrollToItem(0, with(rule.density) { 64.dp.roundToPx() } + start.toInt() + 2)
        }
        rule.runOnIdle { tablet.value = true }
        rule.runOnIdle {
            assertEquals(3, pane.firstVisibleItemIndex)
            assertEquals(paragraph, result.getLineStart(firstLine(pane, 20)))
        }
        rule.onNodeWithTag("intro").performTouchInput { swipeUp() }
        val next = rule.runOnIdle {
            val character = result.getLineStart(firstLine(pane, 20))
            assertTrue(character > paragraph)
            tablet.value = false
            character
        }
        rule.runOnIdle {
            assertEquals(0, inline.firstVisibleItemIndex)
            assertEquals(result.getLineForOffset(next), firstLine(inline, 64))
        }
    }

    @Test
    fun manualExpansionFollowsTheVideoAcrossLayouts() {
        val video = mutableStateOf("BV1")
        val tablet = mutableStateOf(false)
        lateinit var position: IntroReadingPosition
        rule.setContent {
            val reading = rememberIntroReadingPosition(video.value)
            key(tablet.value) { position = reading }
        }
        rule.runOnIdle {
            position.expansion.value = true
            tablet.value = true
        }
        rule.runOnIdle {
            assertEquals(true, position.expansion.value)
            position.expansion.value = false
            tablet.value = false
        }
        rule.runOnIdle {
            assertEquals(false, position.expansion.value)
            video.value = "BV2"
        }
        rule.runOnIdle { assertNull(position.expansion.value) }
    }
}
