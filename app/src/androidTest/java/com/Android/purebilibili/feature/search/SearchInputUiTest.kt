package com.android.purebilibili.feature.search

import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.platform.PlatformTextInputInterceptor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.platform.LocalFocusManager
import kotlinx.coroutines.awaitCancellation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

class SearchInputUiTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun entryAutoFocusStartsOneImeSessionAndDoesNotReturnAfterDismissal() {
        val state = TextFieldState()
        val entryReady = mutableStateOf(false)
        val consumed = mutableStateOf(false)
        var sessionStarts = 0
        lateinit var focusManager: FocusManager
        val interceptor = PlatformTextInputInterceptor { _, _ ->
            sessionStarts++
            awaitCancellation()
        }
        rule.setContent {
            focusManager = LocalFocusManager.current
            MaterialTheme {
                InterceptPlatformTextInput(interceptor) {
                    SearchTopBar(
                        textFieldState = state,
                        onBack = {},
                        onSearch = {},
                        onClearQuery = {},
                        onFocusChanged = { if (it) consumed.value = true },
                        autoFocusEnabled = shouldAutoFocusSearchField(
                            startupSettled = entryReady.value,
                            query = state.text.toString(),
                            autoFocusConsumed = consumed.value,
                        ),
                    )
                }
            }
        }
        rule.runOnIdle { assertEquals(0, sessionStarts) }
        rule.runOnIdle { entryReady.value = true }
        rule.waitUntil { sessionStarts == 1 }
        rule.onNode(hasSetTextAction()).assertIsFocused()
        rule.runOnIdle {
            focusManager.clearFocus(force = true)
            entryReady.value = false
        }
        rule.runOnIdle { entryReady.value = true }
        rule.onNode(hasSetTextAction()).assertIsNotFocused()
        rule.runOnIdle { assertEquals(1, sessionStarts) }
    }

    @Test
    fun movingSelectionAndUpdatingSuggestionsKeepsTheSameImeSession() {
        val state = TextFieldState(initialText = "abcdef")
        val suggestion = mutableStateOf("推荐词")
        var connection: InputConnection? = null
        var sessionStarts = 0
        var submitted = ""
        val interceptor = PlatformTextInputInterceptor { request, _ ->
            sessionStarts++
            connection = request.createInputConnection(EditorInfo())
            awaitCancellation()
        }
        rule.setContent {
            MaterialTheme {
                InterceptPlatformTextInput(interceptor) {
                    SearchTopBar(
                        textFieldState = state,
                        onBack = {},
                        onSearch = { submitted = it },
                        onClearQuery = {},
                        suggestedKeyword = suggestion.value,
                        autoFocusEnabled = false,
                    )
                }
            }
        }
        rule.onNode(hasSetTextAction()).performTouchInput { click() }
        rule.onNode(hasSetTextAction()).assertIsFocused()
        rule.waitUntil { connection != null }
        rule.runOnIdle {
            checkNotNull(connection).setSelection(2, 2)
            suggestion.value = "更新后的推荐词"
        }
        rule.runOnIdle {
            assertEquals(TextRange(2), state.selection)
            assertEquals("abcdef", state.text.toString())
            assertEquals(1, sessionStarts)
            checkNotNull(connection).commitText("X", 1)
        }
        rule.onNode(hasSetTextAction()).performImeAction()
        rule.runOnIdle {
            assertEquals("abXcdef", state.text.toString())
            assertEquals("abXcdef", submitted)
            assertEquals(1, sessionStarts)
        }
    }

    @Test
    fun suggestionRecompositionDoesNotCommitOrReplaceImeComposition() {
        val state = TextFieldState(initialText = "搜索")
        val suggestion = mutableStateOf("推荐词")
        var connection: InputConnection? = null
        var sessionStarts = 0
        val interceptor = PlatformTextInputInterceptor { request, _ ->
            sessionStarts++
            connection = request.createInputConnection(EditorInfo())
            awaitCancellation()
        }
        rule.setContent {
            MaterialTheme {
                InterceptPlatformTextInput(interceptor) {
                    SearchTopBar(
                        textFieldState = state,
                        onBack = {},
                        onSearch = {},
                        onClearQuery = {},
                        suggestedKeyword = suggestion.value,
                        autoFocusEnabled = false,
                    )
                }
            }
        }
        rule.onNode(hasSetTextAction()).performClick()
        rule.waitUntil { connection != null }
        rule.runOnIdle {
            checkNotNull(connection).setComposingText("zhong", 1)
            suggestion.value = "新的推荐词"
        }
        rule.runOnIdle {
            assertEquals("搜索zhong", state.text.toString())
            assertEquals(TextRange(2, 7), state.composition)
            assertEquals(1, sessionStarts)
            checkNotNull(connection).setComposingText("中国", 1)
            checkNotNull(connection).finishComposingText()
        }
        rule.runOnIdle {
            assertEquals("搜索中国", state.text.toString())
            assertNull(state.composition)
            assertEquals(1, sessionStarts)
        }
    }

    @Test
    fun editRequestKeyFocusesOnceAfterInitialEntryAndKeepsExistingText() {
        val state = TextFieldState(initialText = "动画")
        val requestKey = mutableIntStateOf(1)
        val windowInteractive = mutableStateOf(true)
        val focusRequester = FocusRequester()
        var sessionStarts = 0
        lateinit var focusManager: FocusManager
        val interceptor = PlatformTextInputInterceptor { _, _ ->
            sessionStarts++
            awaitCancellation()
        }
        rule.setContent {
            focusManager = LocalFocusManager.current
            MaterialTheme {
                InterceptPlatformTextInput(interceptor) {
                    SearchTopBar(
                        textFieldState = state,
                        onBack = {},
                        onSearch = {},
                        onClearQuery = {},
                        focusRequester = focusRequester,
                        autoFocusEnabled = false,
                    )
                    SearchEditRequestFocusEffect(
                        editRequestKey = requestKey.intValue,
                        windowInteractive = { windowInteractive.value },
                        startupSettled = { true },
                        focusRequester = focusRequester,
                    )
                }
            }
        }
        rule.waitForIdle()
        rule.onNode(hasSetTextAction()).assertIsNotFocused()
        rule.runOnIdle { assertEquals(0, sessionStarts) }
        rule.runOnIdle { requestKey.intValue = 2 }
        rule.waitUntil { sessionStarts == 1 }
        rule.onNode(hasSetTextAction()).assertIsFocused()
        rule.runOnIdle {
            focusManager.clearFocus(force = true)
            windowInteractive.value = false
        }
        rule.runOnIdle { windowInteractive.value = true }
        rule.onNode(hasSetTextAction()).assertIsNotFocused()
        rule.runOnIdle {
            assertEquals(1, sessionStarts)
            assertEquals("动画", state.text.toString())
            requestKey.intValue = 3
        }
        rule.waitUntil { sessionStarts == 2 }
        rule.onNode(hasSetTextAction()).assertIsFocused()
        rule.runOnIdle { assertEquals("动画", state.text.toString()) }
    }

    @Test
    fun editRequestKeyWaitsForInteractiveWindowAndConsumesOnce() {
        val state = TextFieldState(initialText = "保留")
        val requestKey = mutableIntStateOf(1)
        val windowInteractive = mutableStateOf(false)
        val focusRequester = FocusRequester()
        var sessionStarts = 0
        lateinit var focusManager: FocusManager
        val interceptor = PlatformTextInputInterceptor { _, _ ->
            sessionStarts++
            awaitCancellation()
        }
        rule.setContent {
            focusManager = LocalFocusManager.current
            MaterialTheme {
                InterceptPlatformTextInput(interceptor) {
                    SearchTopBar(
                        textFieldState = state,
                        onBack = {},
                        onSearch = {},
                        onClearQuery = {},
                        focusRequester = focusRequester,
                        autoFocusEnabled = false,
                    )
                    SearchEditRequestFocusEffect(
                        editRequestKey = requestKey.intValue,
                        windowInteractive = { windowInteractive.value },
                        startupSettled = { true },
                        focusRequester = focusRequester,
                    )
                }
            }
        }
        rule.waitForIdle()
        rule.runOnIdle { requestKey.intValue = 2 }
        rule.waitForIdle()
        rule.onNode(hasSetTextAction()).assertIsNotFocused()
        rule.runOnIdle { assertEquals(0, sessionStarts) }
        rule.runOnIdle { windowInteractive.value = true }
        rule.waitUntil { sessionStarts == 1 }
        rule.onNode(hasSetTextAction()).assertIsFocused()
        rule.runOnIdle {
            focusManager.clearFocus(force = true)
            windowInteractive.value = false
        }
        rule.runOnIdle { windowInteractive.value = true }
        rule.onNode(hasSetTextAction()).assertIsNotFocused()
        rule.runOnIdle {
            assertEquals(1, sessionStarts)
            assertEquals("保留", state.text.toString())
        }
    }

    @Test
    fun pendingEditRequestSurvivesWindowLossDuringFocusFrame() {
        val state = TextFieldState(initialText = "动画")
        val requestKey = mutableIntStateOf(1)
        val windowInteractive = mutableStateOf(true)
        val focusRequester = FocusRequester()
        var sessionStarts = 0
        lateinit var focusManager: FocusManager
        val interceptor = PlatformTextInputInterceptor { _, _ ->
            sessionStarts++
            awaitCancellation()
        }
        rule.mainClock.autoAdvance = false
        rule.setContent {
            focusManager = LocalFocusManager.current
            MaterialTheme {
                InterceptPlatformTextInput(interceptor) {
                    SearchTopBar(
                        textFieldState = state,
                        onBack = {},
                        onSearch = {},
                        onClearQuery = {},
                        focusRequester = focusRequester,
                        autoFocusEnabled = false,
                    )
                    SearchEditRequestFocusEffect(
                        editRequestKey = requestKey.intValue,
                        windowInteractive = { windowInteractive.value },
                        startupSettled = { true },
                        focusRequester = focusRequester,
                    )
                }
            }
        }
        rule.mainClock.advanceTimeByFrame()
        rule.runOnIdle { requestKey.intValue = 2 }
        // 启动 effect 并让它停在等待帧上。
        rule.mainClock.advanceTimeByFrame()
        // 等待帧内窗口失焦：effect 被取消，但请求尚未消费。
        rule.runOnIdle { windowInteractive.value = false }
        rule.mainClock.advanceTimeByFrame()
        rule.onNode(hasSetTextAction()).assertIsNotFocused()
        rule.runOnIdle { assertEquals(0, sessionStarts) }
        // 恢复交互必须补上这次请求且只消费一次。
        rule.runOnIdle { windowInteractive.value = true }
        repeat(4) { rule.mainClock.advanceTimeByFrame() }
        rule.onNode(hasSetTextAction()).assertIsFocused()
        rule.runOnIdle {
            assertEquals(1, sessionStarts)
            assertEquals("动画", state.text.toString())
        }
        // 已消费的请求不会因之后普通生命周期恢复再次抢焦点。
        rule.runOnIdle {
            focusManager.clearFocus(force = true)
            windowInteractive.value = false
        }
        rule.mainClock.advanceTimeByFrame()
        rule.runOnIdle { windowInteractive.value = true }
        repeat(3) { rule.mainClock.advanceTimeByFrame() }
        rule.onNode(hasSetTextAction()).assertIsNotFocused()
        rule.runOnIdle { assertEquals(1, sessionStarts) }
    }
}
