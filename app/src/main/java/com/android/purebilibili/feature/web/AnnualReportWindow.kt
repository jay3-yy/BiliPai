package com.android.purebilibili.feature.web

import android.database.ContentObserver
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.android.purebilibili.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// 移动网页会跳到客户端引导页。官方桌面版提供适配竖屏的嵌入式报告。
private const val REPORT_DESKTOP_USER_AGENT =
    "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"

/** 每轮重看重新建立网页，不恢复上一轮的历史记录，也不清理其他网页的登录态。 */
internal class AnnualReportWindow(
    private val host: ComponentActivity,
    root: LinearLayout,
    private val dark: Boolean,
    private val replay: TextView,
    textColor: Int,
) : DefaultLifecycleObserver {
    private val frame = FrameLayout(host)
    private val progress = ProgressBar(host)
    private val error = TextView(host).apply {
        setTextColor(textColor)
        gravity = Gravity.CENTER
        val inset = (16 * resources.displayMetrics.density).toInt()
        setPadding(inset, 0, inset, 0)
    }
    private val mid = host.intent.getLongExtra(WebHostBridgeProvider.REPORT_MID, 0L)
    private val expected = Bundle().apply {
        putLong(WebHostBridgeProvider.REPORT_MID, mid)
        putLong(WebHostBridgeProvider.REPORT_GENERATION,
            host.intent.getLongExtra(WebHostBridgeProvider.REPORT_GENERATION, -1L))
    }
    private var browser: BrowserWebView? = null
    private val profileName = "annual-report-2026-$mid"
    private var child: BrowserWebView? = null
    private val childBack = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() {
            val page = child ?: return
            if (page.canGoBack()) page.goBack() else closeChild()
        }
    }
    private var loading: Job? = null
    private var cookieManager: android.webkit.CookieManager? = null

    // 同账号可以在多个窗口观看。只在最后一个窗口退出时清理报告专用登录态。
    private companion object {
        val openProfiles = mutableMapOf<Long, Int>()
    }

    init {
        root.addView(frame, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
        frame.addView(error, MATCH_PARENT, MATCH_PARENT)
        frame.addView(progress, FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.CENTER))
        replay.setOnClickListener { loadReport() }
        host.onBackPressedDispatcher.addCallback(host, childBack)
        host.lifecycle.addObserver(this)
        host.lifecycleScope.launch {
            val resolver = host.contentResolver
            val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
                override fun onChange(selfChange: Boolean) = verifySession()
            }
            var registered = false
            try {
                withContext(Dispatchers.IO) {
                    resolver.registerContentObserver(WebHostBridgeProvider.uri(host), false, observer)
                    registered = true
                }
                loadReport()
                awaitCancellation()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: RuntimeException) {
                accountChanged(R.string.annual_report_error)
            } finally {
                if (registered) withContext(NonCancellable + Dispatchers.IO) {
                    resolver.unregisterContentObserver(observer)
                }
            }
        }
    }

    private suspend fun session(method: String): Bundle? = withContext(Dispatchers.IO) {
        host.contentResolver.call(WebHostBridgeProvider.uri(host), method, null, expected)
    }

    private fun verifySession() {
        host.lifecycleScope.launch {
            try {
                if (session(WebHostBridgeProvider.CHECK_REPORT) == null) accountChanged()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: RuntimeException) {
                accountChanged()
            }
        }
    }

    private fun accountChanged(message: Int = R.string.annual_report_changed) {
        if (host.isFinishing) return
        loading?.cancel()
        release()
        Toast.makeText(host, message, Toast.LENGTH_SHORT).show()
        host.finish()
    }

    private fun loadReport() {
        if (host.isFinishing || loading?.isActive == true) return
        release()
        error.visibility = View.GONE
        progress.visibility = View.VISIBLE
        replay.isEnabled = false
        loading = host.lifecycleScope.launch {
            try {
                if (!WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)) {
                    return@launch failed(R.string.annual_report_unsupported)
                }
                val cookies = session(WebHostBridgeProvider.READ_REPORT)
                    ?: return@launch accountChanged(R.string.w14_login_relogin_required)
                val view = BrowserWebView(browserThemeContext(host, dark))
                browser = view
                WebViewCompat.setProfile(view, profileName)
                val manager = WebViewCompat.getProfile(view).cookieManager
                if (cookieManager == null) {
                    cookieManager = manager
                    openProfiles[mid] = (openProfiles[mid] ?: 0) + 1
                }
                manager.setAcceptThirdPartyCookies(view, true)
                val headers = cookies.keySet().map { key ->
                    val value = requireNotNull(cookies.getString(key))
                    val header = requireNotNull(buildBilibiliWebCookie(key, value))
                    if (key == "SESSDATA") "$header; HttpOnly" else header
                }
                if (!writeCookiesAndAwait(manager, headers)) return@launch failed()
                if (session(WebHostBridgeProvider.CHECK_REPORT) == null) return@launch accountChanged()
                if (host.isFinishing || browser !== view) return@launch
                show(view)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: RuntimeException) {
                failed()
            }
        }
    }

    private fun show(view: BrowserWebView) {
        view.setBackgroundColor(android.graphics.Color.rgb(18, 18, 18))
        view.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = false
            allowContentAccess = false
            userAgentString = REPORT_DESKTOP_USER_AGENT
            setSupportMultipleWindows(true)
        }
        view.webChromeClient = object : WebChromeClient() {
            override fun onCreateWindow(
                view: WebView, isDialog: Boolean, isUserGesture: Boolean, resultMsg: Message,
            ): Boolean {
                if (view !== browser || child != null || !isUserGesture ||
                    !host.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
                ) return false
                val transport = resultMsg.obj as? WebView.WebViewTransport ?: return false
                return openChild(view, transport, resultMsg)
            }
        }
        view.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
                request.isForMainFrame || request.url.scheme != "https"

            override fun onPageFinished(view: WebView, url: String?) {
                if (view === browser && child == null) progress.visibility = View.GONE
            }

            override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                if (request.isForMainFrame || isAnnualReportUrl(request.url.toString())) failAfterCallback(view)
            }

            override fun onReceivedHttpError(view: WebView, request: WebResourceRequest, response: WebResourceResponse) {
                if (request.isForMainFrame || isAnnualReportUrl(request.url.toString())) failAfterCallback(view)
            }

            override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
                if (view === browser) {
                    release(rendererGone = true)
                    failed()
                }
                return true
            }
        }
        frame.addView(view, 0, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        if (host.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) WebViewProcessTimerBudget.activate(this, view)
        view.loadDataWithBaseURL("https://appassets.androidplatform.net/", annualReportDocument(), "text/html", "UTF-8", null)
        if (!host.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) view.onPause()
        replay.setText(R.string.annual_report_replay)
        replay.isEnabled = true
    }

    private fun openChild(parent: WebView, transport: WebView.WebViewTransport, result: Message): Boolean {
        val page = BrowserWebView(browserThemeContext(host, dark))
        try {
            WebViewCompat.setProfile(page, profileName)
        } catch (_: IllegalStateException) {
            page.release()
            Toast.makeText(host, R.string.profile_open_link_failed, Toast.LENGTH_SHORT).show()
            return false
        }
        configureAnnualReportChild(
            page,
            onReady = { if (child === page) progress.visibility = View.GONE },
            onClose = { failed, rendererGone ->
                if (rendererGone) {
                    if (child === page) {
                        closeChild(rendererGone = true)
                        Toast.makeText(host, R.string.w15_web_render_err, Toast.LENGTH_SHORT).show()
                    }
                } else {
                    frame.post {
                        if (child !== page) return@post
                        closeChild()
                        if (failed) Toast.makeText(host, R.string.profile_open_link_failed, Toast.LENGTH_SHORT).show()
                    }
                }
            },
        )
        child = page
        childBack.isEnabled = true
        replay.visibility = View.GONE
        parent.onPause()
        parent.visibility = View.INVISIBLE
        frame.addView(page, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        progress.bringToFront()
        progress.visibility = View.VISIBLE
        transport.webView = page
        result.sendToTarget()
        return true
    }

    fun currentUrl(): String = child?.url?.takeIf(::isAnnualReportChildUrl) ?: ANNUAL_REPORT_URL

    private fun closeChild(rendererGone: Boolean = false) {
        val page = child ?: return
        child = null
        childBack.isEnabled = false
        page.release(rendererGone)
        replay.visibility = View.VISIBLE
        progress.visibility = View.GONE
        browser?.let {
            it.visibility = View.VISIBLE
            if (host.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) it.onResume()
        }
    }

    private fun failAfterCallback(view: WebView) {
        frame.post { if (view === browser) failed() }
    }

    private fun failed(message: Int = R.string.annual_report_error) {
        release()
        progress.visibility = View.GONE
        error.setText(message)
        error.visibility = View.VISIBLE
        replay.setText(R.string.common_retry)
        replay.isEnabled = message != R.string.annual_report_unsupported
    }

    private fun release(rendererGone: Boolean = false) {
        val view = browser ?: return
        browser = null
        closeChild(rendererGone)
        if (rendererGone) WebViewProcessTimerBudget.discard(this) else WebViewProcessTimerBudget.deactivate(this)
        view.release(rendererGone)
    }

    override fun onStart(owner: LifecycleOwner) {
        browser?.let { WebViewProcessTimerBudget.activate(this, it) }
    }

    override fun onResume(owner: LifecycleOwner) {
        browser?.let {
            verifySession()
            (child ?: it).onResume()
        }
    }

    override fun onPause(owner: LifecycleOwner) { (child ?: browser)?.onPause() }
    override fun onStop(owner: LifecycleOwner) { WebViewProcessTimerBudget.deactivate(this) }
    override fun onDestroy(owner: LifecycleOwner) {
        release()
        val manager = cookieManager ?: return
        val remaining = openProfiles.getValue(mid) - 1
        if (remaining > 0) {
            openProfiles[mid] = remaining
        } else {
            openProfiles.remove(mid)
            manager.removeAllCookies(null)
        }
        cookieManager = null
    }
}
