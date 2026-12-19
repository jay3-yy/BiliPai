package com.android.purebilibili.feature.web

import android.graphics.Bitmap
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient

/** 回信馆、同好和彩蛋通过 window.open 打开。新窗口的地址在导航阶段才可用。 */
internal fun configureAnnualReportChild(
    page: BrowserWebView,
    onReady: () -> Unit,
    onClose: (failed: Boolean, rendererGone: Boolean) -> Unit,
) {
    page.settings.apply {
        javaScriptEnabled = true
        domStorageEnabled = true
        allowFileAccess = false
        allowContentAccess = false
        userAgentString = MOBILE_USER_AGENT
    }
    page.webChromeClient = object : WebChromeClient() {
        override fun onCloseWindow(window: WebView) = onClose(false, false)
    }
    page.webViewClient = object : WebViewClient() {
        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
            if (!request.isForMainFrame) return request.url.scheme != "https"
            if (isAnnualReportChildUrl(request.url.toString())) return false
            onClose(true, false)
            return true
        }

        override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
            if (url != "about:blank" && !isAnnualReportChildUrl(url.orEmpty())) {
                view.stopLoading()
                onClose(true, false)
            }
        }

        override fun onPageFinished(view: WebView, url: String?) {
            if (isAnnualReportChildUrl(url.orEmpty())) onReady()
        }

        override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
            if (request.isForMainFrame) onClose(true, false)
        }

        override fun onReceivedHttpError(view: WebView, request: WebResourceRequest, response: WebResourceResponse) {
            if (request.isForMainFrame) onClose(true, false)
        }

        override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
            onClose(true, true)
            return true
        }
    }
}
