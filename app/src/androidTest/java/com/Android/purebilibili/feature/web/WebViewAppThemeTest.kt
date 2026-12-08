package com.Android.purebilibili.feature.web

import android.app.UiAutomation
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import android.view.KeyEvent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.android.purebilibili.feature.web.IsolatedWebBrowserActivity
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WebViewAppThemeTest {
    @Test
    fun explicitAppThemeControlsTheIsolatedPageMediaQuery() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val automation = instrumentation.uiAutomation
        val html = """
            <html><head><meta name="color-scheme" content="light dark"></head>
            <body><h1 id="theme"></h1><script>
            document.getElementById('theme').textContent =
                matchMedia('(prefers-color-scheme: dark)').matches ? 'Dark test page' : 'Light test page';
            </script></body></html>
        """.trimIndent()
        for (dark in listOf(false, true, false)) {
            context.startActivity(Intent(context, IsolatedWebBrowserActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                putExtra(IsolatedWebBrowserActivity.EXTRA_DARK_THEME, dark)
                putExtra(IsolatedWebBrowserActivity.EXTRA_URL, "data:text/html,${Uri.encode(html)}")
            })
            try {
                val expected = if (dark) "Dark test page" else "Light test page"
                assertNotNull(awaitWebTestNode(automation, expected))
            } finally {
                sendWebTestBack(automation)
            }
        }
    }
}

internal fun awaitWebTestNode(automation: UiAutomation, text: String): AccessibilityNodeInfo? {
    val deadline = SystemClock.uptimeMillis() + 10_000
    while (SystemClock.uptimeMillis() < deadline) {
        val node = automation.rootInActiveWindow?.findAccessibilityNodeInfosByText(text)?.firstOrNull()
        if (node != null) return node
        SystemClock.sleep(50)
    }
    return null
}

internal fun sendWebTestBack(automation: UiAutomation) {
    automation.injectInputEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BACK), true)
    automation.injectInputEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_BACK), true)
}
