package com.android.purebilibili.feature.dynamic.components

import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import com.android.purebilibili.R
import com.android.purebilibili.core.theme.AppUiStyle
import com.android.purebilibili.core.theme.LocalAppUiStyle
import com.android.purebilibili.core.ui.AppThemeConfig
import com.android.purebilibili.core.ui.LocalAppThemeConfig
import com.android.purebilibili.data.model.response.DynamicPublishDraft
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import top.yukonga.miuix.kmp.theme.MiuixTheme

@RunWith(Parameterized::class)
class DynamicPublishComposerUiTest(private val style: AppUiStyle, private val glass: Boolean) {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun newPostSubmitsCurrentBodyAndAllowsCorrectionAfterFailure() {
        val submitted = mutableListOf<DynamicPublishDraft>()
        val sending = mutableStateOf(false)
        val failure = mutableStateOf<String?>(null)
        val initial = DynamicPublishDraft(text = "")
        val publish = rule.activity.getString(R.string.w11_publish)
        showComposer {
            DynamicPublishComposer(
                initialDraft = initial,
                isEditing = false,
                submitting = sending.value,
                errorMessage = failure.value,
                onDismiss = { error("Unexpected dismissal") },
                onSubmit = {
                    submitted.add(it)
                    sending.value = true
                },
            )
        }

        val fields = rule.onAllNodes(hasSetTextAction())
        fields[0].performTextReplacement("1")
        rule.onNodeWithText(publish).assertIsNotEnabled()
        fields[1].performTextReplacement("1")
        rule.onNodeWithText(publish).assertIsEnabled().performTouchInput { click() }
        rule.runOnIdle {
            assertEquals("1", submitted.single().title)
            assertEquals("1", submitted.single().text)
            sending.value = false
            failure.value = "发布失败"
        }
        fields[1].performTextReplacement("")
        rule.onNodeWithText(publish).assertIsNotEnabled()
        fields[1].performTextReplacement("修改后")
        rule.onNodeWithText(publish).assertIsEnabled().performTouchInput { click() }
        rule.runOnIdle { assertEquals(listOf("1", "修改后"), submitted.map { it.text }) }
    }

    @Test
    fun repostRetryUsesEditedTextAndLatestCommentSelection() {
        val submissions = mutableListOf<Triple<String, Boolean, String>>()
        val forward = rule.activity.getString(R.string.w11_forward)
        showComposer {
            RepostDialog(onDismiss = {}, contentKey = "801") { text, sync, rich, _, done ->
                submissions.add(Triple(text, sync, rich.joinToString("") { it.raw_text }))
                done(false)
            }
        }
        val editor = rule.onNode(hasSetTextAction())
        editor.performTextReplacement("第一次")
        rule.onNodeWithText(forward).performScrollTo().performTouchInput { click() }
        rule.runOnIdle { assertEquals(Triple("第一次", false, "第一次"), submissions.single()) }
        editor.performTextReplacement("改好后")
        rule.onNode(isToggleable()).performClick()
        rule.onNodeWithText(forward).performScrollTo().performTouchInput { click() }
        rule.runOnIdle {
            assertEquals(2, submissions.size)
            assertEquals(Triple("改好后", true, "改好后"), submissions.last())
        }
    }

    private fun showComposer(content: @Composable () -> Unit) {
        rule.setContent {
            MaterialTheme {
                MiuixTheme {
                    CompositionLocalProvider(
                        LocalAppUiStyle provides style,
                        LocalAppThemeConfig provides AppThemeConfig(liquidGlassEnabled = glass),
                    ) {
                        content()
                    }
                }
            }
        }
    }

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0} glass={1}")
        fun variants() = listOf(AppUiStyle.MATERIAL3, AppUiStyle.MIUIX).flatMap { style ->
            listOf(false, true).map { glass -> arrayOf<Any>(style, glass) }
        }
    }
}
