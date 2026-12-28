package com.android.purebilibili.feature.web

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import com.android.purebilibili.R
import com.android.purebilibili.core.util.Logger
import com.android.purebilibili.core.util.isBilibiliWebHost

/**
 * Ephemeral, zero-account fallback browser running in `:web_public` with its own
 * WebView data directory (`app_webview_web_public`). Never syncs Bilibili cookies
 * or touches main-process account state, and wipes ephemeral storage on exit.
 */
class PublicWebFallbackActivity : ComponentActivity() {
    companion object {
        private const val TAG = "PublicWebFallback"

        internal const val EXTRA_URL = "url"
        internal const val EXTRA_TITLE = "title"
        internal const val EXTRA_DARK_THEME = "dark_theme"
        internal const val EXTRA_SURFACE_COLOR = "surface_color"
        internal const val EXTRA_TEXT_COLOR = "text_color"
        internal const val EXTRA_ACCENT_COLOR = "accent_color"
        internal const val EXTRA_MIUIX = "miuix"

        fun createIntent(
            context: Context,
            url: String,
            title: String = "",
            darkTheme: Boolean = false,
            surfaceColor: Int = if (darkTheme) 0xFF101010.toInt() else Color.WHITE,
            textColor: Int = if (darkTheme) Color.WHITE else Color.BLACK,
            accentColor: Int = textColor,
            miuix: Boolean = false,
        ): Intent = Intent(context, PublicWebFallbackActivity::class.java).apply {
            putExtra(EXTRA_URL, url)
            putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_DARK_THEME, darkTheme)
            putExtra(EXTRA_SURFACE_COLOR, surfaceColor)
            putExtra(EXTRA_TEXT_COLOR, textColor)
            putExtra(EXTRA_ACCENT_COLOR, accentColor)
            putExtra(EXTRA_MIUIX, miuix)
        }
    }

    private var webView: BrowserWebView? = null
    private var currentPageUrl: String = ""
    private val externalOpenGate = LinkOpenGate()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val initialUrl = intent.getStringExtra(EXTRA_URL).orEmpty().trim()
        if (!isAllowedPublicExternalWebUrl(initialUrl)) {
            finish()
            return
        }
        currentPageUrl = savedInstanceState?.getString(EXTRA_URL)
            ?.takeIf(::isAllowedPublicExternalWebUrl)
            ?: initialUrl

        val darkTheme = intent.getBooleanExtra(EXTRA_DARK_THEME, false)
        val miuix = intent.getBooleanExtra(EXTRA_MIUIX, false)
        val surfaceColor = intent.getIntExtra(EXTRA_SURFACE_COLOR, if (darkTheme) 0xFF101010.toInt() else Color.WHITE)
        val textColor = intent.getIntExtra(EXTRA_TEXT_COLOR, if (darkTheme) Color.WHITE else Color.BLACK)
        val accentColor = intent.getIntExtra(EXTRA_ACCENT_COLOR, textColor)
        val secondaryColor = (textColor and 0x00FFFFFF) or 0x99000000.toInt()
        val dividerColor = if (darkTheme) 0x22FFFFFF else 0x1A000000

        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = !darkTheme
            isAppearanceLightNavigationBars = !darkTheme
        }

        fun Int.dp(): Int = (this * resources.displayMetrics.density).toInt()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(surfaceColor)
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
        }

        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(surfaceColor)
            setPadding(4.dp(), 0, 8.dp(), 0)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                (if (miuix) 56 else 64).dp(),
            )
        }

        val backButton = ImageButton(this).apply {
            setImageResource(R.drawable.ms_arrow_back_24)
            setColorFilter(textColor)
            applySelectableBackground(borderless = true)
            contentDescription = getString(R.string.common_back)
            layoutParams = LinearLayout.LayoutParams(48.dp(), 48.dp())
            setOnClickListener { navigateBack() }
        }
        topBar.addView(backButton)

        val titleColumn = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(6.dp(), 0, 6.dp(), 0)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val initialTitle = intent.getStringExtra(EXTRA_TITLE)?.takeIf(String::isNotBlank)
            ?: Uri.parse(currentPageUrl).host.orEmpty()
            .ifBlank { getString(R.string.w15_web_browser) }
        val titleView = TextView(this).apply {
            text = initialTitle
            setTextColor(textColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, if (miuix) 16f else 17f)
            typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        val subtitleView = TextView(this).apply {
            text = Uri.parse(currentPageUrl).host.orEmpty()
            setTextColor(secondaryColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        titleColumn.addView(titleView)
        titleColumn.addView(subtitleView)
        titleColumn.setOnClickListener { webView?.scrollPageToTop() }
        topBar.addView(titleColumn)

        val copyBtn = TextView(this).apply {
            text = getString(R.string.link_preview_action_copy_link)
            setTextColor(accentColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setPadding(8.dp(), 8.dp(), 8.dp(), 8.dp())
            minHeight = 48.dp()
            gravity = Gravity.CENTER
            applySelectableBackground()
            maxLines = 1
            setOnClickListener { copyCurrentLink() }
        }
        topBar.addView(copyBtn)

        val openExtBtn = ImageButton(this).apply {
            setImageResource(R.drawable.ms_open_in_new_24)
            setColorFilter(accentColor)
            applySelectableBackground(borderless = true)
            contentDescription = getString(R.string.w15_web_open_ext)
            layoutParams = LinearLayout.LayoutParams(44.dp(), 44.dp())
            setOnClickListener { openExternal(currentPageUrl) }
        }
        topBar.addView(openExtBtn)

        val progressBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progress = 0
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 2.dp())
        }

        val divider = View(this).apply {
            setBackgroundColor(dividerColor)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1)
        }

        root.addView(topBar)
        root.addView(progressBar)
        root.addView(divider)

        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout() or WindowInsetsCompat.Type.ime(),
            )
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
        setContentView(root)

        clearEphemeralStorage()
        attachAnonymousWebView(
            root = root,
            darkTheme = darkTheme,
            surfaceColor = surfaceColor,
            titleView = titleView,
            subtitleView = subtitleView,
            progressBar = progressBar,
        )

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = navigateBack()
        })
    }

    @Suppress("DEPRECATION")
    private fun attachAnonymousWebView(
        root: LinearLayout,
        darkTheme: Boolean,
        surfaceColor: Int,
        titleView: TextView,
        subtitleView: TextView,
        progressBar: ProgressBar,
    ) {
        val browser = BrowserWebView(browserThemeContext(this, darkTheme)).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
            setBackgroundColor(surfaceColor)
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                allowFileAccess = false
                allowContentAccess = false
                allowFileAccessFromFileURLs = false
                allowUniversalAccessFromFileURLs = false
                setGeolocationEnabled(false)
                saveFormData = false
                mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                useWideViewPort = true
                loadWithOverviewMode = true
                builtInZoomControls = true
                displayZoomControls = false
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    safeBrowsingEnabled = true
                }
            }
            if (androidx.webkit.WebViewFeature.isFeatureSupported(androidx.webkit.WebViewFeature.ALGORITHMIC_DARKENING)) {
                androidx.webkit.WebSettingsCompat.setAlgorithmicDarkeningAllowed(settings, darkTheme)
            }
            val currentWebView = this
            CookieManager.getInstance().apply {
                setAcceptCookie(true)
                setAcceptThirdPartyCookies(currentWebView, false)
            }
            webChromeClient = object : WebChromeClient() {
                override fun onReceivedTitle(view: WebView?, title: String?) {
                    if (!title.isNullOrBlank()) {
                        titleView.text = title
                    }
                }

                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                    if (newProgress in 1..99) {
                        progressBar.visibility = View.VISIBLE
                        progressBar.progress = newProgress
                    } else {
                        progressBar.visibility = View.GONE
                    }
                }
            }
            webViewClient = object : WebViewClient() {
                override fun doUpdateVisitedHistory(view: WebView, loadedUrl: String?, isReload: Boolean) {
                    super.doUpdateVisitedHistory(view, loadedUrl, isReload)
                    if (!loadedUrl.isNullOrBlank() && isAllowedPublicExternalWebUrl(loadedUrl)) {
                        currentPageUrl = loadedUrl
                        subtitleView.text = Uri.parse(loadedUrl).host.orEmpty()
                    }
                }

                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                    if (request?.isForMainFrame != true) return false
                    val url = request.url?.toString().orEmpty()
                    return handleNavigation(url, request.hasGesture())
                }

                @Deprecated("Deprecated in Java")
                override fun shouldOverrideUrlLoading(view: WebView?, url: String?): Boolean {
                    return url?.let { handleNavigation(it, hasGesture = false) } ?: false
                }

                override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
                    Logger.e(TAG, "Public fallback renderer exited (crashed=${detail.didCrash()})")
                    WebViewProcessTimerBudget.discard(this@PublicWebFallbackActivity)
                    webView = null
                    (view as BrowserWebView).release(rendererGone = true)
                    Toast.makeText(this@PublicWebFallbackActivity, R.string.w15_web_render_err, Toast.LENGTH_SHORT).show()
                    finish()
                    return true
                }
            }
        }
        webView = browser
        root.addView(browser)
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            WebViewProcessTimerBudget.activate(this, browser)
        }
        browser.loadUrl(currentPageUrl, emptyMap())
        if (!lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) browser.onPause()
    }

    private fun handleNavigation(url: String, hasGesture: Boolean): Boolean {
        val uri = runCatching { Uri.parse(url.trim()) }.getOrNull() ?: return true
        val scheme = uri.scheme?.lowercase().orEmpty()
        val host = uri.host?.lowercase().orEmpty()
        if (scheme == "https" || scheme == "http") {
            if (isBilibiliWebHost(host)) {
                val intent = Intent(Intent.ACTION_VIEW, uri).setPackage(packageName)
                runCatching { startActivity(intent) }
                finish()
                return true
            }
            return !isAllowedPublicExternalWebUrl(url)
        }
        if (hasGesture && scheme in setOf("mailto", "tel")) {
            openExternal(url)
        }
        return true
    }

    private fun navigateBack() {
        val browser = webView
        if (browser != null && browser.canGoBack()) browser.goBack() else finish()
    }

    private fun copyCurrentLink() {
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        clipboard.setPrimaryClip(ClipData.newPlainText(getString(R.string.link_preview_card_label), currentPageUrl))
        Toast.makeText(this, R.string.link_preview_copied_toast, Toast.LENGTH_SHORT).show()
    }

    private fun openExternal(targetUrl: String) {
        if (!externalOpenGate.tryAcquire(android.os.SystemClock.elapsedRealtime())) return
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)))
        } catch (_: android.content.ActivityNotFoundException) {
            externalOpenGate.release()
            Toast.makeText(this, R.string.w15_web_no_app, Toast.LENGTH_SHORT).show()
        }
    }

    private fun clearEphemeralStorage() {
        runCatching {
            CookieManager.getInstance().removeAllCookies(null)
            CookieManager.getInstance().flush()
            WebStorage.getInstance().deleteAllData()
        }
    }

    private fun View.applySelectableBackground(borderless: Boolean = false) {
        val attr = if (borderless) android.R.attr.selectableItemBackgroundBorderless
        else android.R.attr.selectableItemBackground
        val value = TypedValue()
        if (theme.resolveAttribute(attr, value, true)) setBackgroundResource(value.resourceId)
    }

    override fun onStart() {
        super.onStart()
        webView?.let { WebViewProcessTimerBudget.activate(this, it) }
    }

    override fun onResume() {
        super.onResume()
        webView?.onResume()
    }

    override fun onPause() {
        webView?.onPause()
        super.onPause()
    }

    override fun onStop() {
        WebViewProcessTimerBudget.deactivate(this)
        super.onStop()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(EXTRA_URL, currentPageUrl)
    }

    override fun onDestroy() {
        WebViewProcessTimerBudget.deactivate(this)
        webView?.apply {
            clearHistory()
            clearFormData()
            clearCache(true)
            release()
        }
        webView = null
        clearEphemeralStorage()
        super.onDestroy()
    }
}
