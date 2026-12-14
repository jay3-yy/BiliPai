package com.android.purebilibili.core.ui

import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import com.android.purebilibili.feature.home.components.HomeTopUnreadBadge
import com.android.purebilibili.feature.home.components.resolveHomeTopRightUnreadBadgeLayout
import com.android.purebilibili.feature.message.MessageUnreadBadge
import org.junit.Rule
import org.junit.Test

class UnreadBadgeTapCopyOptOutTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun badgeTapsDoNotAccessClipboardWithGlobalCopyEnabled() {
        rule.setContent {
            val context = LocalContext.current
            val guardedContext = remember(context) {
                object : ContextWrapper(context) {
                    override fun getSystemService(name: String): Any? {
                        check(name != Context.CLIPBOARD_SERVICE) { "Unread badge accessed clipboard" }
                        return super.getSystemService(name)
                    }
                }
            }
            CompositionLocalProvider(
                LocalContext provides guardedContext,
                LocalAppThemeConfig provides AppThemeConfig(globalTextTapCopyEnabled = true),
            ) {
                MaterialTheme {
                    Column {
                        HomeTopUnreadBadge("12", resolveHomeTopRightUnreadBadgeLayout(), Color.White, Modifier.testTag("home"))
                        MessageUnreadBadge("99+", Modifier.testTag("inbox"))
                    }
                }
            }
        }
        for (tag in listOf("home", "inbox")) {
            rule.onNodeWithTag(tag).performTouchInput { click() }
            rule.waitForIdle()
        }
    }
}
