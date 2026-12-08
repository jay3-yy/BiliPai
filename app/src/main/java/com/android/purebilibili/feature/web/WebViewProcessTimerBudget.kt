package com.android.purebilibili.feature.web

import android.os.Handler
import android.os.Looper
import android.webkit.WebView

/**
 * WebView timer control is process-wide. Pause only after every visible browser,
 * captcha and executing sandbox has released its lease.
 */
internal object WebViewProcessTimerBudget {
    private val main = Handler(Looper.getMainLooper())
    private val owners = mutableMapOf<Any, WebView>()
    private var paused = false

    fun activate(owner: Any, webView: WebView) {
        runOnMain {
            owners[owner] = webView
            if (paused) {
                webView.resumeTimers()
                paused = false
            }
        }
    }

    fun deactivate(owner: Any) {
        runOnMain {
            val webView = owners.remove(owner)
            if (webView != null && owners.isEmpty()) {
                webView.pauseTimers()
                paused = true
            }
        }
    }

    fun discard(owner: Any) {
        runOnMain {
            owners.remove(owner)
            if (owners.isEmpty()) paused = true
        }
    }

    private inline fun runOnMain(crossinline block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) block() else main.post { block() }
    }
}
