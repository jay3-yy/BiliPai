package com.android.purebilibili.feature.web

import android.content.Context
import android.net.Uri
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ViewGroup
import android.webkit.ValueCallback
import android.webkit.WebView
import android.webkit.WebViewClient

internal const val MOBILE_USER_AGENT =
    "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) " +
        "Version/4.0 Chrome/124.0.0.0 Mobile Safari/537.36"

/** WebView 从原生主题的 isLightTheme 读取 prefers-color-scheme，必须与应用选择保持一致。 */
internal fun browserThemeContext(context: Context, darkTheme: Boolean): Context =
    android.view.ContextThemeWrapper(context,
        if (darkTheme) com.android.purebilibili.R.style.Theme_BiliPai_Web_Dark
        else com.android.purebilibili.R.style.Theme_BiliPai_Web_Light)

internal fun isShortReviewReportUrl(url: String): Boolean = runCatching {
    val uri = android.net.Uri.parse(url)
    uri.scheme == "https" && uri.host.equals("www.bilibili.com", ignoreCase = true) &&
        uri.path?.trimEnd('/') == "/appeal" && uri.getQueryParameter("type") == "shortComment"
}.getOrDefault(false)

internal class BrowserWebView(context: Context) : WebView(context) {
    var onScrollBoundary: (() -> Unit)? = null
    private var horizontalTouchScroll: Boolean? = null
    private val scrollGesture = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
        override fun onDown(e: MotionEvent): Boolean = true

        override fun onScroll(
            e1: MotionEvent?,
            e2: MotionEvent,
            distanceX: Float,
            distanceY: Float,
        ): Boolean {
            if (horizontalTouchScroll == null) {
                horizontalTouchScroll = kotlin.math.abs(distanceX) > kotlin.math.abs(distanceY)
            }
            return true
        }
    }).apply { setIsLongpressEnabled(false) }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN) horizontalTouchScroll = null
        scrollGesture.onTouchEvent(event)
        val handled = super.dispatchTouchEvent(event)
        if (event.actionMasked == MotionEvent.ACTION_UP || event.actionMasked == MotionEvent.ACTION_CANCEL) {
            horizontalTouchScroll = null
        }
        return handled
    }

    override fun onScrollChanged(left: Int, top: Int, oldLeft: Int, oldTop: Int) {
        super.onScrollChanged(left, top, oldLeft, oldTop)
        val horizontal = horizontalTouchScroll ?: return
        val delta = if (horizontal) left - oldLeft else top - oldTop
        if (delta == 0) return
        val direction = if (delta > 0) 1 else -1
        val canContinue = if (horizontal) canScrollHorizontally(direction) else canScrollVertically(direction)
        if (!canContinue) onScrollBoundary?.invoke()
    }

    private var reportDarkTheme: Boolean? = null
    private var reportFileCallback: ValueCallback<Array<Uri>>? = null
    private var reportAllowsMultiple = false

    fun beginReportFileSelection(callback: ValueCallback<Array<Uri>>, allowsMultiple: Boolean) {
        reportFileCallback?.onReceiveValue(null)
        reportFileCallback = callback
        reportAllowsMultiple = allowsMultiple
    }

    fun finishReportFileSelection(uris: List<Uri>) {
        val callback = reportFileCallback
        reportFileCallback = null
        val selected = if (reportAllowsMultiple) uris else uris.take(1)
        reportAllowsMultiple = false
        callback?.onReceiveValue(selected.takeIf { it.isNotEmpty() }?.toTypedArray())
    }
    private var requestedUrl: String? = null
    private var released = false

    fun scrollPageToTop() {
        if (!released && canScrollVertically(-1)) scrollTo(scrollX, 0)
    }

    fun savePageState(): android.os.Bundle? =
        if (released) null else android.os.Bundle().takeIf { saveState(it) != null }

    fun restoreRequestedPage(state: android.os.Bundle, originalUrl: String): Boolean {
        if (restoreState(state) == null) return false
        requestedUrl = originalUrl
        return true
    }

    fun setShortReviewReportTheme(dark: Boolean?, background: Int) {
        if (released) return
        setBackgroundColor(background)
        if (reportDarkTheme != dark) {
            reportDarkTheme = dark
            applyShortReviewReportTheme(this.url)
        }
    }

    fun applyShortReviewReportTheme(loadedUrl: String?) {
        val dark = reportDarkTheme ?: return
        if (released || loadedUrl == null || !isShortReviewReportUrl(loadedUrl)) return
        val layoutCss = """
            #app .question { min-height: 56px !important; height: auto !important; padding: 12px 16px !important; font-size: 16px !important; line-height: 1.5 !important; overflow-wrap: anywhere; }
            #app .selector, #app .option, #app .option .child-option { font-size: 16px !important; line-height: 1.5 !important; }
            #app .option, #app .option .child-option { margin: 16px !important; }
            #app .selector .memo, #app .input .memo, #app .textarea .memo, #app .link .memo { height: auto !important; line-height: 1.5 !important; padding: 12px 16px !important; font-size: 14px !important; white-space: normal !important; overflow-wrap: anywhere; }
            #app .input .textarea-warp textarea, #app .textarea .textarea-warp textarea, #app .link input { box-sizing: border-box !important; width: calc(100% - 32px) !important; padding: 12px !important; font-size: 16px !important; line-height: 1.5 !important; }
            #app .upload-area { height: auto !important; min-height: 48px; line-height: 1.5 !important; font-size: 14px !important; padding: 8px 16px !important; overflow-wrap: anywhere; }
            #app .upload-area .add-img, #app .upload-area .img-file, #app .upload-area img:not(.close) { width: 64px !important; height: 64px !important; line-height: 64px !important; }
            #app .submit { padding: 12px 16px 24px !important; }
            #app .submit div { height: auto !important; min-height: 48px; line-height: 48px !important; font-size: 16px !important; }
        """.trimIndent()
        val darkCss = if (dark) """
            html, body, #app { background-color: #151a17 !important; color: #e1e6df !important; }
            body, #app, main, section, article, header, footer, ul, li, label { background-color: transparent !important; color: #e1e6df !important; border-color: #454c46 !important; }
            #app .question, #app .option, #app .selector, #app .memo, #app .upload-area { color: #e1e6df !important; border-color: #454c46 !important; }
            p, span, h1, h2, h3 { color: #e1e6df !important; }
            input, textarea, select { background-color: #242b26 !important; color: #e1e6df !important; border-color: #68736a !important; }
            input[type=radio], input[type=checkbox] { accent-color: #80c99a; }
        """.trimIndent() else ""
        val quotedCss = org.json.JSONObject.quote(layoutCss + "\n" + darkCss)
        evaluateJavascript("""(function(){
            var viewport = document.querySelector('meta[name=viewport]');
            if (!viewport) { viewport = document.createElement('meta'); viewport.name = 'viewport'; document.head.appendChild(viewport); }
            viewport.content = 'width=device-width, initial-scale=1';
            var style = document.getElementById('bilipai-review-report-theme');
            if (!style) { style = document.createElement('style'); style.id = 'bilipai-review-report-theme'; document.head.appendChild(style); }
            style.textContent = $quotedCss;
        })();""", null)
    }

    fun loadRequestedUrl(url: String) {
        if (released || requestedUrl == url) return
        requestedUrl = url
        loadUrl(url)
    }

    fun release(rendererGone: Boolean = false) {
        if (released) return
        released = true
        onScrollBoundary = null
        finishReportFileSelection(emptyList())
        (parent as? ViewGroup)?.removeView(this)
        if (!rendererGone) {
            stopLoading()
            onPause()
            webViewClient = WebViewClient()
            webChromeClient = null
        }
        destroy()
    }
}
