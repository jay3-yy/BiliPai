package com.android.purebilibili.app

import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.window.Popup
import androidx.core.view.children
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class XiaomiStatusBarScrollUiRegressionTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun popupDoesNotStealStatusBarScrollFromActivity() {
        val activity = rule.activity
        var pageScrolls = 0
        var popupScrolls = 0

        rule.setContent {
            CompositionLocalProvider(LocalStatusBarScrollToTopEnabled provides true) {
                StatusBarScrollToTopHandler { pageScrolls++ }
                Box {
                    BasicText("Page")
                    Popup {
                        StatusBarScrollToTopHandler(overlay = true) { popupScrolls++ }
                        BasicText("Popup")
                    }
                }
            }
        }

        rule.onNodeWithText("Popup").assertIsDisplayed()
        rule.waitUntil { rule.runOnUiThread { activity.hasWindowFocus() } }
        rule.runOnIdle {
            val content = activity.findViewById<ViewGroup>(android.R.id.content)
            val receiver = content.children.single { it.canScrollVertically(-1) }
            receiver.scrollTo(0, 0)

            assertEquals(1, pageScrolls)
            assertEquals(0, popupScrolls)
        }
    }
}
