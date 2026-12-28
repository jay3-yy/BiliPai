package com.android.purebilibili.feature.video.ui.components

import android.widget.EditText
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.matcher.RootMatchers.isDialog
import androidx.test.espresso.matcher.ViewMatchers.isAssignableFrom
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import com.android.purebilibili.core.ui.AppThemeConfig
import com.android.purebilibili.core.ui.LocalAppThemeConfig
import com.android.purebilibili.data.model.response.MentionSearchUser
import com.android.purebilibili.feature.video.viewmodel.CommentMention
import com.android.purebilibili.data.model.response.EmoteItem
import com.android.purebilibili.data.model.response.EmotePackage
import com.android.purebilibili.feature.video.viewmodel.CommentComposerDraft
import com.android.purebilibili.feature.video.viewmodel.CommentComposerDraftState
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CommentInputDialogUiRegressionTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun openingComposer_showsKeyboardWithoutTappingEditor() {
        val visible = mutableStateOf(false)
        composeRule.setContent {
            MaterialTheme {
                androidx.compose.material3.Button(onClick = { visible.value = true }) {
                    androidx.compose.material3.Text("写评论")
                }
                CommentInputDialog(
                    visible = visible.value,
                    draftKey = "auto-keyboard",
                    onDismiss = { visible.value = false },
                    onSend = { _, _, _ -> },
                )
            }
        }

        composeRule.onNodeWithText("写评论").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            var keyboardVisible = false
            onView(isAssignableFrom(EditText::class.java)).inRoot(isDialog()).check { view, error ->
                if (error != null) throw error
                keyboardVisible = view.hasFocus() &&
                    ViewCompat.getRootWindowInsets(view)?.isVisible(WindowInsetsCompat.Type.ime()) == true
            }
            keyboardVisible
        }
        composeRule.onNodeWithTag("comment_composer_input").assertIsFocused()
    }

    @Test
    fun sendUsesLatestTextAndCurrentTargetAfterSwitchingToReply() {
        val target = mutableStateOf("root")
        val sent = mutableListOf<Triple<String, String, Boolean>>()
        val publish = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation()
            .targetContext.getString(com.android.purebilibili.R.string.w10v_publish)
        composeRule.setContent {
            val key = target.value
            MaterialTheme {
                CommentInputDialog(
                    visible = true,
                    draftKey = key,
                    replyToName = if (key == "root") null else "甲",
                    initialSyncToDynamic = true,
                    showSyncToDynamic = key == "root",
                    onDismiss = {},
                    onSend = { text, _, sync -> sent.add(Triple(key, text, sync)) },
                )
            }
        }
        val editor = composeRule.onNodeWithTag("comment_composer_input")
        composeRule.onNodeWithText(publish).assertIsNotEnabled()
        editor.performTextReplacement("初稿")
        editor.performTextReplacement("  评论正文  ")
        composeRule.onNodeWithText(publish).performTouchInput { click() }
        composeRule.runOnIdle {
            assertEquals(Triple("root", "评论正文", true), sent.single())
            target.value = "reply"
        }
        editor.assertTextEquals("")
        editor.performTextReplacement("回复正文")
        composeRule.onNodeWithText(publish).performTouchInput { click() }
        composeRule.runOnIdle {
            assertEquals(2, sent.size)
            assertEquals(Triple("reply", "回复正文", false), sent.last())
        }
    }

    @Test
    fun selectingUser_keepsUidUntilMentionIsEdited() {
        var mentions = emptyList<CommentMention>()
        composeRule.setContent {
            MaterialTheme {
                CommentInputDialog(
                    visible = true,
                    draftKey = "mention",
                    onDismiss = {},
                    onSend = { _, _, _ -> },
                    mentionUsers = listOf(MentionSearchUser(uid = 42L, name = "小明")),
                    onDraftChange = { _, _, _, selected -> mentions = selected },
                )
            }
        }
        val input = composeRule.onNodeWithTag("comment_composer_input")
        input.performTextReplacement("@小")
        composeRule.onNodeWithText("小明").performClick()
        composeRule.onNodeWithText("插入 @（1）").performClick()
        input.assertTextEquals("@小明 ")
        composeRule.runOnIdle { assertEquals(listOf(CommentMention(0, "小明", 42L)), mentions) }
        input.performTextReplacement("@小明同学 ")
        composeRule.runOnIdle { assertTrue(mentions.isEmpty()) }
    }

    @Test
    fun replySessions_restoreTheirOwnDraftAndClearOnlyThePublishedReply() {
        val drafts = mutableStateOf(CommentComposerDraftState().open())
        val target = mutableStateOf(20L)
        composeRule.setContent {
            val session = drafts.value
            val replyRpid = target.value
            val draft = session.drafts[replyRpid] ?: CommentComposerDraft()
            MaterialTheme {
                CommentInputDialog(
                    visible = true,
                    draftKey = "$replyRpid:${session.sessionId}",
                    initialText = draft.text,
                    initialMentions = draft.mentions,
                    initialImageUris = draft.imageUris,
                    initialSyncToDynamic = draft.syncToDynamic,
                    onDraftChange = { text, images, sync, mentions ->
                        drafts.value = drafts.value.update(
                            session.sessionId, replyRpid, CommentComposerDraft(text, images, sync, mentions)
                        )
                    },
                    onDismiss = {},
                    onSend = { _, _, _ ->
                        drafts.value = drafts.value.complete(
                            session.sessionId, replyRpid, session.drafts[replyRpid]
                        ).open()
                    },
                )
            }
        }

        composeRule.onNodeWithTag("comment_composer_input").performTextReplacement("给甲的草稿")
        composeRule.onNodeWithTag("comment_composer_input").performTextInputSelection(TextRange(1, 3))
        composeRule.onNodeWithTag("comment_composer_input").assert(
            SemanticsMatcher.expectValue(SemanticsProperties.TextSelectionRange, TextRange(1, 3))
        )
        composeRule.runOnIdle {
            target.value = 30L
            drafts.value = drafts.value.open()
        }
        composeRule.onNodeWithTag("comment_composer_input").assertTextEquals("")
        composeRule.onNodeWithTag("comment_composer_input").performTextReplacement("给乙的草稿")
        composeRule.runOnIdle {
            target.value = 20L
            drafts.value = drafts.value.open()
        }
        composeRule.onNodeWithTag("comment_composer_input").assertTextEquals("给甲的草稿")
        composeRule.onNodeWithText("发布").performClick()
        composeRule.onNodeWithTag("comment_composer_input").assertTextEquals("")
        composeRule.runOnIdle {
            target.value = 30L
            drafts.value = drafts.value.open()
        }
        composeRule.onNodeWithTag("comment_composer_input").assertTextEquals("给乙的草稿")
    }

    @Test
    fun restrictedReplyComposer_hidesImagesSyncAndProgressActions() {
        composeRule.setContent {
            MaterialTheme {
                CommentInputDialog(
                    visible = true,
                    draftKey = "dynamic-reply",
                    replyToName = "小明",
                    allowImageAttachment = false,
                    showSyncToDynamic = false,
                    showProgressInsert = false,
                    onDismiss = {},
                    onSend = { _, _, _ -> },
                )
            }
        }

        composeRule.onNodeWithTag("comment_composer_input").assertExists()
        composeRule.onNodeWithContentDescription("图片").assertDoesNotExist()
        composeRule.onNodeWithText("转发到动态").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("插入当前播放进度").assertDoesNotExist()
    }

    @Test
    fun selectingEmotes_preservesChooserModeAndReturnsToEditingOnInputTap() {
        composeRule.setContent {
            MaterialTheme {
                CommentInputDialog(
                    visible = true,
                    draftKey = "emotes",
                    initialText = "@pending",
                    emotePackages = listOf(
                        emotePackage(1, "小黄脸", listOf("[doge]")),
                        emotePackage(53, "热词系列一", listOf("[热词系列_好耶]")),
                        emotePackage(2, "tv_小电视", listOf("[tv_doge]")),
                    ),
                    onDismiss = {},
                    onSend = { _, _, _ -> },
                )
            }
        }

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodes(hasTestTag("comment_composer_input") and isFocused())
                .fetchSemanticsNodes().size == 1
        }
        composeRule.onNodeWithTag("comment_composer_input").assertIsFocused()
        composeRule.onNodeWithContentDescription("表情").performTouchInput { click() }
        composeRule.onNodeWithContentDescription("[doge]").performTouchInput { click() }
        assertChooserMode()

        composeRule.onNodeWithText("热词系列").performClick()
        composeRule.onNodeWithContentDescription("[热词系列_好耶]").performTouchInput { click() }
        assertChooserMode()

        composeRule.onNodeWithText("小电视").performClick()
        composeRule.onNodeWithContentDescription("[tv_doge]").performTouchInput { click() }
        assertChooserMode()
        composeRule.onNodeWithTag("comment_composer_input")
            .assertTextEquals("@pending[doge][热词系列_好耶][tv_doge]")

        composeRule.onNodeWithTag("comment_composer_input").performTouchInput { click() }
        composeRule.onNodeWithTag("comment_composer_input").assertIsFocused()
        composeRule.onNodeWithTag("comment_emote_panel").assertDoesNotExist()
        composeRule.onNodeWithTag("comment_composer_input")
            .performTextInputSelection(TextRange("@pending[doge][热词系列_好耶][tv_doge]".length))
        composeRule.onNodeWithTag("comment_composer_input").performTextInput(" end")
        composeRule.onNodeWithTag("comment_composer_input")
            .assertTextEquals("@pending[doge][热词系列_好耶][tv_doge] end")
    }

    @Test
    fun kaomojis_scrollVerticallyAndInsertAtCursorWithoutLeavingChooser() {
        composeRule.setContent {
            MaterialTheme {
                CommentInputDialog(
                    visible = true,
                    draftKey = "kaomoji",
                    initialText = "AB",
                    emotePackages = listOf(emotePackage(1, "小黄脸", listOf("[doge]"))),
                    onDismiss = {},
                    onSend = { _, _, _ -> },
                )
            }
        }

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodes(hasTestTag("comment_composer_input") and isFocused())
                .fetchSemanticsNodes().size == 1
        }
        composeRule.onNodeWithTag("comment_composer_input")
            .performTextInputSelection(TextRange(1))
        composeRule.onNodeWithContentDescription("表情").performTouchInput { click() }
        composeRule.onNodeWithTag("comment_kaomoji_grid").assertDoesNotExist()
        composeRule.onNodeWithText("颜文字").performTouchInput { click() }
        composeRule.onNodeWithText("(⌒▽⌒)").performTouchInput { click() }
        assertChooserMode(expectKaomojiGrid = true)
        composeRule.onNodeWithTag("comment_composer_input").assertTextEquals("A(⌒▽⌒)B")

        composeRule.onNode(
            hasScrollToIndexAction() and hasAnyAncestor(hasTestTag("comment_kaomoji_grid"))
        )
            .performScrollToNode(hasText("⊙__⊙"))
        composeRule.onNodeWithText("⊙__⊙").assertIsDisplayed().performTouchInput { click() }
        assertChooserMode(expectKaomojiGrid = true)
        composeRule.onNodeWithTag("comment_composer_input")
            .assertTextEquals("A(⌒▽⌒)⊙__⊙B")

        composeRule.onNodeWithText("小黄脸").performTouchInput { click() }
        assertChooserMode()
        composeRule.onNodeWithContentDescription("[doge]").assertIsDisplayed()
    }

    @Test
    @SdkSuppress(minSdkVersion = 33)
    fun glassEmoteRail_dragsSelectedCapsuleAndScrollsFromAnUnselectedTab() {
        val packs = listOf(
            emotePackage(1L, "小黄脸", listOf("[doge]")),
            emotePackage(2L, "小电视", listOf("[tv_doge]")),
        ) + List(16) { index ->
            emotePackage(100L + index, "年度表情${index + 1}", listOf("[emote_$index]"))
        }
        composeRule.setContent {
            MaterialTheme {
                CompositionLocalProvider(
                    LocalAppThemeConfig provides AppThemeConfig(liquidGlassEnabled = true),
                ) {
                    CommentInputDialog(
                        visible = true,
                        draftKey = "glass-emote-scroll",
                        emotePackages = packs,
                        onDismiss = {},
                        onSend = { _, _, _ -> },
                    )
                }
            }
        }
        composeRule.onNodeWithContentDescription("表情").performTouchInput { click() }
        val rail = composeRule.onNode(
            SemanticsMatcher.keyIsDefined(SemanticsProperties.HorizontalScrollAxisRange) and
                hasAnyAncestor(hasTestTag("comment_emote_panel")),
            useUnmergedTree = true,
        )
        val railOrigin = rail.fetchSemanticsNode().boundsInRoot.topLeft
        val first = composeRule.onNodeWithText("小黄脸").fetchSemanticsNode().boundsInRoot.center - railOrigin
        val second = composeRule.onNodeWithText("小电视").fetchSemanticsNode().boundsInRoot.center - railOrigin
        rail.performTouchInput { swipe(first, second, durationMillis = 500) }
        composeRule.onNodeWithContentDescription("[tv_doge]").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("[doge]").assertDoesNotExist()

        val unselected = composeRule.onNodeWithText("小黄脸").fetchSemanticsNode().boundsInRoot.center -
            rail.fetchSemanticsNode().boundsInRoot.topLeft
        rail.performTouchInput { swipe(unselected, Offset(2f, unselected.y), durationMillis = 500) }
        val scrollAxis = rail.fetchSemanticsNode().config[SemanticsProperties.HorizontalScrollAxisRange]
        assertTrue(scrollAxis.value() > 0f)
        composeRule.onNodeWithContentDescription("[tv_doge]").assertIsDisplayed()
    }

    @Test
    fun compactPackages_placeEightEmotesInFirstRowAndNinthInSecondRow() {
        val faces = List(9) { "[face_$it]" }
        val televisions = List(9) { "[tv_$it]" }
        composeRule.setContent {
            MaterialTheme {
                CommentInputDialog(
                    visible = true,
                    draftKey = "compact",
                    emotePackages = listOf(
                        emotePackage(1, "小黄脸", faces),
                        emotePackage(2, "tv_小电视", televisions),
                    ),
                    onDismiss = {},
                    onSend = { _, _, _ -> },
                )
            }
        }

        composeRule.onNodeWithContentDescription("表情").performClick()
        assertEightColumnRows(faces)
        composeRule.onNodeWithText("小电视").performClick()
        assertEightColumnRows(televisions)
    }

    @Test
    fun loadedApiKaomojiPackage_replacesLocalCategoryWithoutChangingSelection() {
        val faces = emotePackage(1, "小黄脸", listOf("[doge]"))
        val packages = mutableStateOf(listOf(faces))
        composeRule.setContent {
            MaterialTheme {
                CommentInputDialog(
                    visible = true,
                    draftKey = "api-kaomoji",
                    emotePackages = packages.value,
                    onDismiss = {},
                    onSend = { _, _, _ -> },
                )
            }
        }

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodes(hasTestTag("comment_composer_input") and isFocused())
                .fetchSemanticsNodes().size == 1
        }
        composeRule.onNodeWithContentDescription("表情").performTouchInput { click() }
        composeRule.onNodeWithText("颜文字").performTouchInput { click() }
        assertChooserMode(expectKaomojiGrid = true)
        composeRule.onNodeWithText("(⌒▽⌒)").assertIsDisplayed()

        composeRule.runOnIdle {
            packages.value = listOf(
                faces,
                emotePackage(4, "颜文字", listOf("(^_^)", "(>_<)")),
            )
        }

        composeRule.onAllNodesWithText("颜文字").assertCountEquals(1)
        assertChooserMode(expectKaomojiGrid = true)
        composeRule.onNodeWithText("(^_^)").assertIsDisplayed()
        composeRule.onNodeWithText("(>_<)").assertIsDisplayed()
        composeRule.onNodeWithText("(⌒▽⌒)").assertDoesNotExist()

        composeRule.onNodeWithText("小黄脸").performTouchInput { click() }
        assertChooserMode()
        composeRule.onNodeWithContentDescription("[doge]").assertIsDisplayed()
    }

    @Test
    fun categories_keepRequestedOrderAndSelectionWhenApiOrderChanges() {
        val faces = emotePackage(1, "小黄脸", listOf("[doge]"))
        val televisions = emotePackage(2, "tv_小电视", listOf("[tv_doge]"))
        val hotWords = emotePackage(53, "热词系列一", listOf("[热词系列_好耶]"))
        val kaomojis = emotePackage(4, "颜文字", listOf("(^_^)"))
        val packages = mutableStateOf(listOf(kaomojis, hotWords, televisions, faces))
        composeRule.setContent {
            MaterialTheme {
                CommentInputDialog(
                    visible = true,
                    draftKey = "categories",
                    emotePackages = packages.value,
                    onDismiss = {},
                    onSend = { _, _, _ -> },
                )
            }
        }

        composeRule.onNodeWithContentDescription("表情").performTouchInput { click() }
        composeRule.onNodeWithContentDescription("[doge]").assertIsDisplayed()
        val tabs = listOf("小黄脸", "小电视", "热词系列", "颜文字").map { label ->
            composeRule.onNodeWithText(label).assertIsDisplayed()
                .fetchSemanticsNode().boundsInRoot
        }
        assertTrue(tabs.zipWithNext().all { (left, right) -> left.right <= right.left })
        assertTrue(tabs.all { abs(it.top - tabs.first().top) < 1f })

        composeRule.onNodeWithText("热词系列").performTouchInput { click() }
        composeRule.runOnIdle {
            packages.value = listOf(televisions, faces, kaomojis, hotWords)
        }
        composeRule.onNodeWithContentDescription("[热词系列_好耶]").performTouchInput { click() }
        composeRule.onNodeWithTag("comment_composer_input")
            .assertTextEquals("[热词系列_好耶]")
        assertChooserMode()
        composeRule.onNodeWithText("颜文字").performTouchInput { click() }
        composeRule.onNodeWithText("(^_^)").assertIsDisplayed()
        assertChooserMode(expectKaomojiGrid = true)
    }

    @Test
    fun longReplyAndDraft_keepFullWidthWithOverlayExpandButton() {
        composeRule.setContent {
            MaterialTheme {
                CommentInputDialog(
                    visible = true,
                    draftKey = "long-reply",
                    replyToName = "很长的回复对象昵称".repeat(8),
                    initialText = "这是一段需要自动换行的评论正文。".repeat(20),
                    onDismiss = {},
                    onSend = { _, _, _ -> },
                )
            }
        }

        val input = composeRule.onNodeWithTag("comment_composer_input")
            .assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val editorSurface = composeRule.onNodeWithTag("comment_composer_editor_surface")
            .assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val expand = composeRule.onNodeWithTag("comment_composer_expand_toggle")
            .assertHasClickAction().assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val expandCenter = expand.center
        val surfaceCenter = editorSurface.center
        assertTrue(
            "展开按钮应以浮层形式落在编辑区右上角，而不是独占上方一行",
            expandCenter.x > surfaceCenter.x &&
                expandCenter.y < surfaceCenter.y
        )
        assertTrue(
            "展开按钮应压住编辑区顶部留白，而不是把正文整体下推",
            expand.bottom > editorSurface.top
        )
        assertTrue(
            "浮层按钮应伸入编辑区右侧留白，而不是在正文内新增一列",
            expand.right > editorSurface.right
        )
        assertTrue(
            "正文两侧只保留对称内边距，不应为按钮另留右侧槽位",
            abs((input.left - editorSurface.left) - (editorSurface.right - input.right)) < 1f
        )
    }

    @Test
    fun expandAndCollapse_preserveEditedDraftAndSelection() {
        composeRule.setContent {
            MaterialTheme {
                CommentInputDialog(
                    visible = true,
                    draftKey = "expand-editor",
                    initialText = "原始草稿",
                    onDismiss = {},
                    onSend = { _, _, _ -> },
                )
            }
        }
        val input = composeRule.onNodeWithTag("comment_composer_input")
        input.performTouchInput { click() }
        input.performTextReplacement("编辑后的评论草稿")
        input.performTextInputSelection(TextRange(1, 4))
        val compact = input.fetchSemanticsNode().boundsInRoot

        composeRule.onNodeWithContentDescription("展开输入区").assertHasClickAction()
            .performTouchInput { click() }
        composeRule.onNodeWithContentDescription("收起输入区").assertIsDisplayed()
        input.assertTextEquals("编辑后的评论草稿")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.TextSelectionRange, TextRange(1, 4)))
        val expanded = input.fetchSemanticsNode().boundsInRoot
        assertTrue("展开应增加可编辑高度", expanded.height > compact.height)
        composeRule.onNodeWithText("发布").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("收起输入区").performTouchInput { click() }
        composeRule.onNodeWithContentDescription("展开输入区").assertIsDisplayed()
        input.assertTextEquals("编辑后的评论草稿")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.TextSelectionRange, TextRange(1, 4)))
        val collapsed = input.fetchSemanticsNode().boundsInRoot
        assertTrue("收起应恢复紧凑高度", abs(collapsed.height - compact.height) < 1f)
        composeRule.onNodeWithText("发布").assertIsDisplayed()
    }

    private fun assertChooserMode(expectKaomojiGrid: Boolean = false) {
        composeRule.onNodeWithTag("comment_emote_panel").assertIsDisplayed()
        composeRule.onNodeWithTag("comment_composer_input").assertIsNotFocused()
        composeRule.onAllNodes(
            SemanticsMatcher.keyIsDefined(SemanticsProperties.HorizontalScrollAxisRange) and
                hasAnyAncestor(hasTestTag("comment_emote_content")),
            useUnmergedTree = true,
        ).assertCountEquals(0)
        if (expectKaomojiGrid) {
            composeRule.onNodeWithTag("comment_kaomoji_grid").assertIsDisplayed()
        } else {
            composeRule.onNodeWithTag("comment_kaomoji_grid").assertDoesNotExist()
        }
    }

    private fun assertEightColumnRows(tokens: List<String>) {
        val bounds = tokens.map { token ->
            composeRule.onNodeWithContentDescription(token).assertIsDisplayed()
                .fetchSemanticsNode().boundsInRoot
        }
        val firstRow = bounds.take(8)
        assertTrue(firstRow.all { abs(it.top - firstRow.first().top) < 1f })
        assertTrue(firstRow.zipWithNext().all { (left, right) -> left.right <= right.left })
        assertTrue(bounds[8].top >= firstRow.first().bottom)
    }

    private fun emotePackage(id: Long, name: String, tokens: List<String>) = EmotePackage(
        id = id,
        text = name,
        emote = tokens.mapIndexed { index, token ->
            EmoteItem(id = index.toLong(), text = token, url = "")
        },
    )
}
