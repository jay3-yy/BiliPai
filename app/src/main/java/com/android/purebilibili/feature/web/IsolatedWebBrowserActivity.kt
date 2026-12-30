package com.android.purebilibili.feature.web

import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Message
import android.os.Parcel
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.android.purebilibili.R
import com.android.purebilibili.core.util.BilibiliNavigationTarget
import com.android.purebilibili.core.util.Logger
import com.android.purebilibili.core.util.isBilibiliWebHost
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** Native browser window in :web. In-app routes are returned to the source Activity. */
open class IsolatedWebBrowserActivity : ComponentActivity() {
    protected open val isSheet = false
    companion object {
        private const val TAG = "IsolatedWebBrowser"

        internal const val EXTRA_URL = "url"
        internal const val EXTRA_TITLE = "title"
        internal const val EXTRA_MOBILE_UA = "mobile_ua"
        internal const val EXTRA_DARK_THEME = "dark_theme"
        internal const val EXTRA_EXTRA_ACTION_LABEL = "extra_action_label"
        internal const val EXTRA_HANDLER_FLAGS = "handler_flags"
        internal const val EXTRA_SURFACE_COLOR = "surface_color"
        internal const val EXTRA_TEXT_COLOR = "text_color"
        internal const val EXTRA_ACCENT_COLOR = "accent_color"
        internal const val EXTRA_MIUIX = "miuix"
        internal const val EXTRA_BACK_ICON = "back_icon"
        internal const val EXTRA_GLASS = "glass"
        internal const val EXTRA_SCROLL_HAPTIC = "scroll_haptic"
        internal const val EXTRA_SHEET_HEIGHT = "sheet_height"
        internal const val EXTRA_KEEP_HISTORY = "keep_history"
        internal const val EXTRA_HISTORY = "history"
        internal const val EXTRA_RESUME_URL = "resume_url"

        internal const val FLAG_VIDEO = 1 shl 0
        internal const val FLAG_SPACE = 1 shl 1
        internal const val FLAG_LIVE = 1 shl 2
        internal const val FLAG_DYNAMIC = 1 shl 3
        internal const val FLAG_BANGUMI = 1 shl 4
        internal const val FLAG_MUSIC = 1 shl 5
        internal const val FLAG_MATCH = 1 shl 6
        internal const val FLAG_ARTICLE_COLLECTION = 1 shl 7
        internal const val FLAG_NATIVE_LINK = 1 shl 8
        internal const val FLAG_EXTRA_ACTION = 1 shl 9

        internal const val KEY_ACTION = "action"
        private const val MAX_HISTORY_BYTES = 96 * 1024
        internal const val ACTION_EXTRA = 2
        internal const val ACTION_VIDEO = 3
        internal const val ACTION_SPACE = 4
        internal const val ACTION_LIVE = 5
        internal const val ACTION_DYNAMIC = 6
        internal const val ACTION_BANGUMI = 7
        internal const val ACTION_MUSIC = 8
        internal const val ACTION_MATCH = 9
        internal const val ACTION_ARTICLE_COLLECTION = 10
        internal const val ACTION_NATIVE_LINK = 11

        internal const val KEY_STRING_1 = "s1"
        internal const val KEY_LONG_1 = "l1"
        internal const val KEY_LONG_2 = "l2"
        internal const val KEY_LONG_3 = "l3"
        internal fun handlerFlags(
            video: Boolean,
            space: Boolean,
            live: Boolean,
            dynamicVideo: Boolean,
            bangumi: Boolean,
            music: Boolean,
            match: Boolean,
            collection: Boolean,
            nativeLink: Boolean,
            extra: Boolean,
        ): Int {
            var flags = 0
            if (video) {
                flags = flags or FLAG_VIDEO
            }
            if (space) {
                flags = flags or FLAG_SPACE
            }
            if (live) {
                flags = flags or FLAG_LIVE
            }
            if (dynamicVideo) {
                flags = flags or FLAG_DYNAMIC
            }
            if (bangumi) {
                flags = flags or FLAG_BANGUMI
            }
            if (music) {
                flags = flags or FLAG_MUSIC
            }
            if (match) {
                flags = flags or FLAG_MATCH
            }
            if (collection) {
                flags = flags or FLAG_ARTICLE_COLLECTION
            }
            if (nativeLink) {
                flags = flags or FLAG_NATIVE_LINK
            }
            if (extra) {
                flags = flags or FLAG_EXTRA_ACTION
            }
            return flags
        }
    }

    private var webView: BrowserWebView? = null
    private val pendingPopupWebViews = linkedSetOf<BrowserWebView>()
    private var handlerFlags: Int = 0
    private var currentPageUrl: String = ""
    private val visibility by lazy { WebHostWindowVisibility(this) }
    private val externalOpenGate = LinkOpenGate()

    private val reportImagePicker =
        registerForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
            webView?.finishReportFileSelection(uris)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val initialUrl = intent.getStringExtra(EXTRA_URL).orEmpty()
        if (initialUrl.isBlank()) {
            finish()
            return
        }
        currentPageUrl = savedInstanceState?.getString(EXTRA_RESUME_URL)
            ?: intent.getStringExtra(EXTRA_RESUME_URL)
            ?: initialUrl
        val restoreHistory = savedInstanceState?.getBundle(EXTRA_HISTORY) ?: intent.getBundleExtra(EXTRA_HISTORY)
        val report = isAnnualReportUrl(initialUrl)
        val pageTitle = if (report) getString(R.string.annual_report_title) else
            intent.getStringExtra(EXTRA_TITLE)?.takeIf { it.isNotBlank() } ?: getString(R.string.w15_web_browser)
        val mobileUserAgent = intent.getBooleanExtra(EXTRA_MOBILE_UA, false)
        val darkTheme = intent.getBooleanExtra(EXTRA_DARK_THEME, false)
        val miuix = intent.getBooleanExtra(EXTRA_MIUIX, false)
        val extraActionLabel = intent.getStringExtra(EXTRA_EXTRA_ACTION_LABEL)
        handlerFlags = intent.getIntExtra(EXTRA_HANDLER_FLAGS, 0)

        val surfaceColor = intent.getIntExtra(EXTRA_SURFACE_COLOR, if (darkTheme) 0xFF101010.toInt() else Color.WHITE)
        val textColor = intent.getIntExtra(EXTRA_TEXT_COLOR, if (darkTheme) Color.WHITE else Color.BLACK)
        val accentColor = intent.getIntExtra(EXTRA_ACCENT_COLOR, textColor)
        val dividerColor = if (darkTheme) 0x22FFFFFF else 0x1A000000
        val glass = intent.getBooleanExtra(EXTRA_GLASS, false) &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = !darkTheme
            isAppearanceLightNavigationBars = !darkTheme
        }

        fun Int.dp(): Int = (this * resources.displayMetrics.density).toInt()
        if (isSheet) {
            window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            window.setDimAmount(0.32f)
            if (glass) {
                window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                window.attributes = window.attributes.apply { setBlurBehindRadius(24.dp()) }
            }
        }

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
            setPadding(8.dp(), 0, 8.dp(), 0)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                (if (miuix) 56 else 64).dp(),
            )
        }

        val backButton = ImageButton(this).apply {
            setImageResource(intent.getIntExtra(EXTRA_BACK_ICON, R.drawable.ms_arrow_back_24))
            setColorFilter(textColor)
            if (glass) {
                applyGlassButtonBackground(darkTheme, 24.dp())
            } else {
                applySelectableBackground(borderless = true)
            }
            contentDescription = getString(R.string.common_back)
            layoutParams = LinearLayout.LayoutParams(48.dp(), 48.dp())
            setOnClickListener { if (report) onBackPressedDispatcher.onBackPressed() else navigateBack() }
        }
        topBar.addView(backButton)

        val titleView = TextView(this).apply {
            text = pageTitle
            setTextColor(textColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, if (miuix) 18f else 22f)
            if (miuix) typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            setPadding(8.dp(), 0, 8.dp(), 0)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener { webView?.scrollPageToTop() }
        }
        topBar.addView(titleView)

        if (!extraActionLabel.isNullOrBlank() && (handlerFlags and FLAG_EXTRA_ACTION) != 0) {
            val extraBtn = TextView(this).apply {
                text = extraActionLabel
                setTextColor(accentColor)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                setPadding(10.dp(), 8.dp(), 10.dp(), 8.dp())
                minHeight = 48.dp()
                gravity = Gravity.CENTER
                if (glass) applyGlassButtonBackground(darkTheme, 24.dp()) else applySelectableBackground()
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                maxWidth = 144.dp()
                setOnClickListener { deliverAction(ACTION_EXTRA) }
            }
            topBar.addView(extraBtn)
        }

        val replay = if (report) TextView(this).apply {
            setText(R.string.annual_report_replay)
            setTextColor(accentColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setPadding(10.dp(), 0, 10.dp(), 0)
            minHeight = 48.dp()
            maxWidth = 132.dp()
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            gravity = Gravity.CENTER
            isEnabled = false
            if (glass) applyGlassButtonBackground(darkTheme, 24.dp()) else applySelectableBackground()
            topBar.addView(this)
        } else null
        val openExtBtn = if (report) ImageButton(this).apply {
            setImageResource(R.drawable.ms_open_in_new_24)
            setColorFilter(accentColor)
            contentDescription = getString(R.string.w15_web_open_ext)
            layoutParams = LinearLayout.LayoutParams(48.dp(), 48.dp())
            if (glass) applyGlassButtonBackground(darkTheme, 24.dp()) else applySelectableBackground(borderless = true)
        } else TextView(this).apply {
            text = getString(R.string.w15_web_open_ext)
            setTextColor(accentColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setPadding(10.dp(), 8.dp(), 10.dp(), 8.dp())
            minHeight = 48.dp()
            gravity = Gravity.CENTER
            if (glass) applyGlassButtonBackground(darkTheme, 24.dp()) else applySelectableBackground()
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            maxWidth = 144.dp()
            setOnClickListener { openExternal(currentPageUrl) }
        }
        topBar.addView(openExtBtn)

        val divider = android.view.View(this).apply {
            setBackgroundColor(dividerColor)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1)
        }

        root.addView(topBar)
        root.addView(divider)
        val sheetHeight = intent.getFloatExtra(EXTRA_SHEET_HEIGHT, 1f)
        val content = if (isSheet) FrameLayout(this).apply {
            root.isClickable = true
            root.background = GradientDrawable().apply {
                setColor(surfaceColor)
                cornerRadius = (if (miuix) 28 else 24).dp().toFloat()
            }
            root.clipToOutline = true
            addView(root, FrameLayout.LayoutParams(0, 0, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL))
            setOnClickListener { finish() }
            addOnLayoutChangeListener { frame, _, _, _, _, _, _, _, _ ->
                val width = (frame.width - frame.paddingLeft - frame.paddingRight).coerceIn(0, 600.dp())
                val availableHeight = (frame.height - frame.paddingTop - frame.paddingBottom).coerceAtLeast(0)
                val height = (availableHeight * sheetHeight).toInt()
                val params = root.layoutParams
                if (params.width != width || params.height != height) {
                    params.width = width
                    params.height = height
                    root.layoutParams = params
                }
            }
        } else root

        ViewCompat.setOnApplyWindowInsetsListener(content) { view, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout() or WindowInsetsCompat.Type.ime(),
            )
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
        setContentView(content)
        if (replay != null) {
            val window = AnnualReportWindow(this, root, darkTheme, replay, textColor)
            openExtBtn.setOnClickListener { openExternal(window.currentUrl()) }
            return
        }
        lifecycleScope.launch {
            try {
                attachWebView(root, initialUrl, restoreHistory, darkTheme, surfaceColor, mobileUserAgent)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Logger.w(TAG, "Could not attach the browser", error)
                Toast.makeText(this@IsolatedWebBrowserActivity, R.string.w15_web_render_err, Toast.LENGTH_SHORT).show()
                finish()
            }
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = navigateBack()
        })
    }

    @Suppress("DEPRECATION")
    override fun finish() {
        super.finish()
        if (isAnnualReportUrl(intent.getStringExtra(EXTRA_URL).orEmpty())) {
            overridePendingTransition(0, 0)
        }
    }

    private fun navigateBack() {
        val browser = webView
        if (browser != null && browser.canGoBack()) browser.goBack() else finish()
    }

    private suspend fun attachWebView(
        root: LinearLayout,
        initialUrl: String,
        restoreHistory: Bundle?,
        darkTheme: Boolean,
        surfaceColor: Int,
        mobileUserAgent: Boolean,
    ) {
        val shortReviewReport = isShortReviewReportUrl(initialUrl)
        val creatorWeeklyReport = isCreatorWeeklyReportUrl(initialUrl)
        val bilibiliWebPage = shouldEnableThirdPartyCookiesForBilibiliPage(currentPageUrl)
        var toyDocumentStartScriptRegistered = false
        val browser = BrowserWebView(browserThemeContext(this, darkTheme)).apply {
            if (intent.getBooleanExtra(EXTRA_SCROLL_HAPTIC, false)) {
                onScrollBoundary = {
                    val feedback = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                        HapticFeedbackConstants.GESTURE_THRESHOLD_ACTIVATE
                    } else HapticFeedbackConstants.CLOCK_TICK
                    performHapticFeedback(feedback)
                }
            }
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f,
            )
            setBackgroundColor(surfaceColor)
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            if (androidx.webkit.WebViewFeature.isFeatureSupported(androidx.webkit.WebViewFeature.ALGORITHMIC_DARKENING)) {
                androidx.webkit.WebSettingsCompat.setAlgorithmicDarkeningAllowed(settings, darkTheme && !shortReviewReport)
            }
            if (mobileUserAgent || shortReviewReport || creatorWeeklyReport || bilibiliWebPage) {
                settings.userAgentString = when {
                    shortReviewReport || creatorWeeklyReport -> MOBILE_USER_AGENT
                    else -> resolveBilibiliWebUserAgent(currentPageUrl, MOBILE_USER_AGENT)
                }
            }
            if (shortReviewReport || creatorWeeklyReport) {
                settings.useWideViewPort = true
            }
            if (shortReviewReport) {
                settings.loadWithOverviewMode = true
                setShortReviewReportTheme(darkTheme, surfaceColor)
            }
            settings.setSupportMultipleWindows(bilibiliWebPage)
            webChromeClient = object : WebChromeClient() {
                override fun onShowFileChooser(
                    webView: WebView,
                    filePathCallback: ValueCallback<Array<Uri>>,
                    fileChooserParams: FileChooserParams,
                ): Boolean {
                    if (!shortReviewReport || !isShortReviewReportUrl(webView.url.orEmpty())) return false
                    val bw = webView as BrowserWebView
                    bw.beginReportFileSelection(
                        filePathCallback,
                        fileChooserParams.mode == FileChooserParams.MODE_OPEN_MULTIPLE,
                    )
                    try {
                        reportImagePicker.launch("image/*")
                    } catch (_: Exception) {
                        bw.finishReportFileSelection(emptyList())
                        Toast.makeText(this@IsolatedWebBrowserActivity, R.string.w15_web_picker_err, Toast.LENGTH_SHORT).show()
                    }
                    return true
                }

                // B 站 H5 的 toy.navigate 等走 window.open，WebView 默认会直接吞掉
                override fun onCreateWindow(
                    view: WebView,
                    isDialog: Boolean,
                    isUserGesture: Boolean,
                    resultMsg: Message,
                ): Boolean {
                    if (!shouldEnableThirdPartyCookiesForBilibiliPage(view.url.orEmpty())) {
                        return false
                    }
                    return openCapturedPopup(view, resultMsg, darkTheme, creatorWeeklyReport)
                }
            }
            webViewClient = object : WebViewClient() {
                override fun doUpdateVisitedHistory(view: WebView, loadedUrl: String?, isReload: Boolean) {
                    super.doUpdateVisitedHistory(view, loadedUrl, isReload)
                    if (!loadedUrl.isNullOrBlank()) {
                        currentPageUrl = loadedUrl
                        if (shouldEnableThirdPartyCookiesForBilibiliPage(loadedUrl)) {
                            view.settings.userAgentString = resolveBilibiliWebUserAgent(loadedUrl, MOBILE_USER_AGENT)
                            resolveWebCookieManager(view).setAcceptThirdPartyCookies(view, true)
                        }
                    }
                }

                override fun onPageFinished(view: WebView, loadedUrl: String?) {
                    super.onPageFinished(view, loadedUrl)
                    (view as? BrowserWebView)?.applyShortReviewReportTheme(loadedUrl)
                }

                override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
                    super.onPageStarted(view, url, favicon)
                    // 不支持 document start script 的 WebView 兜底
                    if (!toyDocumentStartScriptRegistered && url != null && isBilibiliToyPageUrl(url)) {
                        view.evaluateJavascript(BILIBILI_TOY_WEB_SHIM, null)
                    }
                }

                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                    if (request == null) return false
                    val requestUrl = request.url?.toString() ?: return false
                    if (!request.isForMainFrame) {
                        return interceptSubframeUrl(view, request, requestUrl, creatorWeeklyReport)
                    }
                    return interceptUrl(view, requestUrl, request.hasGesture(), creatorWeeklyReport)
                }

                @Deprecated("Deprecated in Java")
                override fun shouldOverrideUrlLoading(view: WebView?, url: String?): Boolean {
                    return url?.let { interceptUrl(view, it, false, creatorWeeklyReport) } ?: false
                }

                override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
                    val crashed = detail.didCrash()
                    Logger.e(TAG, "Isolated renderer exited (crashed=$crashed)")
                    WebViewProcessTimerBudget.discard(this@IsolatedWebBrowserActivity)
                    webView = null
                    (view as BrowserWebView).release(rendererGone = true)
                    Toast.makeText(this@IsolatedWebBrowserActivity, R.string.w15_web_render_err, Toast.LENGTH_SHORT).show()
                    finish()
                    return true
                }
            }
        }
        if (bilibiliWebPage) {
            resolveWebCookieManager(browser).setAcceptThirdPartyCookies(browser, true)
        }
        webView = browser
        if (bilibiliWebPage &&
            WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)
        ) {
            toyDocumentStartScriptRegistered = runCatching {
                // 需早于 toy-host 初始化执行，否则它会认为 biliInjectV2 不可用
                WebViewCompat.addDocumentStartJavaScript(
                    browser,
                    BILIBILI_TOY_WEB_SHIM,
                    setOf(
                        "https://www.bilibili.com",
                        "https://www.bilibilitoy.com",
                        "https://www.bebox.net",
                    ),
                )
            }.isSuccess
        }
        root.addView(browser)
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            WebViewProcessTimerBudget.activate(this, browser)
        }
        try {
            syncBilibiliLoginCookies(this@IsolatedWebBrowserActivity, browser)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Logger.w(TAG, "Could not obtain the current browser session", error)
            Toast.makeText(this@IsolatedWebBrowserActivity, R.string.w15_web_render_err, Toast.LENGTH_SHORT).show()
            finish()
            return
        }
        if (isFinishing || isDestroyed || webView !== browser) return
        if (restoreHistory == null || !browser.restoreRequestedPage(restoreHistory, initialUrl)) {
            browser.loadRequestedUrl(currentPageUrl)
        } else {
            currentPageUrl = browser.url ?: currentPageUrl
        }
        if (!lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) browser.onPause()
    }

    override fun onStart() {
        super.onStart()
        visibility.update(true)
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
        visibility.update(false)
        WebViewProcessTimerBudget.deactivate(this)
        super.onStop()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(EXTRA_RESUME_URL, currentPageUrl)
        outState.putBundle(EXTRA_HISTORY, boundedHistory())
    }

    override fun onDestroy() {
        WebViewProcessTimerBudget.deactivate(this)
        val popups = pendingPopupWebViews.toList()
        pendingPopupWebViews.clear()
        popups.forEach { it.release() }
        webView?.release()
        webView = null
        super.onDestroy()
    }

    private fun android.view.View.applyGlassButtonBackground(dark: Boolean, radius: Int) {
        val top = if (dark) 0x38FFFFFF else 0xD9FFFFFF.toInt()
        val bottom = if (dark) 0x10FFFFFF else 0x14000000
        val shape = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(top, bottom)).apply {
            cornerRadius = radius.toFloat()
            setStroke(1, if (dark) 0x40FFFFFF else 0x24FFFFFF)
        }
        background = RippleDrawable(ColorStateList.valueOf(if (dark) 0x26FFFFFF else 0x18000000), shape, null)
    }

    private fun android.view.View.applySelectableBackground(borderless: Boolean = false) {
        val attr = if (borderless) android.R.attr.selectableItemBackgroundBorderless
            else android.R.attr.selectableItemBackground
        val value = TypedValue()
        if (theme.resolveAttribute(attr, value, true)) setBackgroundResource(value.resourceId)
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

    // window.open 不新建窗口，截获首个 URL 交回统一导航策略
    private fun openCapturedPopup(
        owner: WebView,
        resultMsg: Message,
        darkTheme: Boolean,
        creatorWeeklyReport: Boolean,
    ): Boolean {
        val transport = resultMsg.obj as? WebView.WebViewTransport ?: return false
        val popup = BrowserWebView(browserThemeContext(this, darkTheme)).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
        }
        pendingPopupWebViews.add(popup)
        var routed = false
        var disposed = false
        fun disposePopup(rendererGone: Boolean = false) {
            if (disposed) return
            disposed = true
            pendingPopupWebViews.remove(popup)
            popup.release(rendererGone = rendererGone)
        }
        fun route(rawUrl: String?) {
            val url = rawUrl?.trim().orEmpty()
            if (routed || url.isEmpty() || url.startsWith("about:", true) || url.startsWith("javascript:", true)) return
            routed = true
            popup.stopLoading()
            disposePopup()
            owner.post {
                if (isFinishing || isDestroyed || webView !== owner) return@post
                if (!interceptUrl(owner, url, hasUserGesture = true, creatorWeeklyReport = creatorWeeklyReport)) {
                    owner.loadUrl(url)
                }
            }
        }
        popup.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                val url = request?.url?.toString()
                if (url.isNullOrBlank() || url.startsWith("about:", true) || url.startsWith("javascript:", true)) return false
                route(url)
                return true
            }

            @Deprecated("Deprecated in Java")
            override fun shouldOverrideUrlLoading(view: WebView?, url: String?): Boolean {
                if (url.isNullOrBlank() || url.startsWith("about:", true) || url.startsWith("javascript:", true)) return false
                route(url)
                return true
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                super.onPageStarted(view, url, favicon)
                route(url)
            }

            override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
                disposePopup(rendererGone = true)
                return true
            }
        }
        transport.webView = popup
        resultMsg.sendToTarget()
        return true
    }

    // Toy iframe 内的作者/关注链接是子 frame 导航，需同样拦截
    private fun interceptSubframeUrl(
        view: WebView?,
        request: WebResourceRequest,
        requestUrl: String,
        creatorWeeklyReport: Boolean,
    ): Boolean {
        val uri = request.url ?: return false
        val scheme = uri.scheme?.lowercase().orEmpty()
        val isBilibiliScheme = scheme == "bilibili" || scheme == "bili"
        if (!isBilibiliScheme && !isBilibiliWebHost(uri.host)) return false
        val action = resolveWebViewNavigationAction(
            urlString = requestUrl,
            hasUserGesture = request.hasGesture(),
            fromCreatorWeeklyReport = creatorWeeklyReport || isCreatorWeeklyReportUrl(view?.url.orEmpty()),
        )
        return when (action) {
            is WebViewNavigationAction.DispatchTarget,
            is WebViewNavigationAction.OpenExternal,
            is WebViewNavigationAction.Block,
            -> interceptUrl(view, requestUrl, request.hasGesture(), creatorWeeklyReport)
            is WebViewNavigationAction.LoadInWebView -> isBilibiliScheme &&
                interceptUrl(view, requestUrl, request.hasGesture(), creatorWeeklyReport)
            WebViewNavigationAction.AllowWebLoad -> false
        }
    }

    private fun interceptUrl(
        view: WebView?,
        urlString: String,
        hasUserGesture: Boolean,
        creatorWeeklyReport: Boolean,
    ): Boolean {
        val scheme = runCatching { Uri.parse(urlString).scheme.orEmpty() }.getOrDefault("")
        when (val action = resolveWebViewNavigationAction(
            urlString = urlString,
            hasUserGesture = hasUserGesture,
            fromCreatorWeeklyReport = creatorWeeklyReport || isCreatorWeeklyReportUrl(view?.url.orEmpty()),
        )) {
            is WebViewNavigationAction.OpenExternal -> {
                openExternal(action.url)
                return true
            }
            is WebViewNavigationAction.Block -> return true
            is WebViewNavigationAction.LoadInWebView -> {
                view?.loadUrl(action.url)
                return true
            }
            is WebViewNavigationAction.DispatchTarget -> {
                if (dispatchTargetToMainProcess(action.target, urlString)) {
                    return true
                }
            }
            WebViewNavigationAction.AllowWebLoad -> Unit
        }
        return scheme == "bilibili" || scheme == "bili"
    }

    private fun dispatchTargetToMainProcess(target: BilibiliNavigationTarget, rawUrl: String): Boolean {
        if (target.requiresNativeLinkHandler) {
            if ((handlerFlags and FLAG_NATIVE_LINK) != 0) {
                deliverAction(ACTION_NATIVE_LINK) { putString(KEY_STRING_1, rawUrl) }
                return true
            }
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(rawUrl)).setPackage(packageName)
            try {
                startActivity(intent)
                finish()
            } catch (_: android.content.ActivityNotFoundException) {
                Toast.makeText(this, R.string.w15_web_cmt_link_err, Toast.LENGTH_SHORT).show()
            }
            return true
        }
        return when (target) {
            is BilibiliNavigationTarget.Video -> ((handlerFlags and FLAG_VIDEO) != 0).also {
                if (it) deliverAction(ACTION_VIDEO) { putString(KEY_STRING_1, target.videoId) }
            }
            is BilibiliNavigationTarget.Space -> ((handlerFlags and FLAG_SPACE) != 0).also {
                if (it) deliverAction(ACTION_SPACE) { putLong(KEY_LONG_1, target.mid) }
            }
            is BilibiliNavigationTarget.Live -> ((handlerFlags and FLAG_LIVE) != 0).also {
                if (it) deliverAction(ACTION_LIVE) { putLong(KEY_LONG_1, target.roomId) }
            }
            is BilibiliNavigationTarget.Dynamic -> ((handlerFlags and FLAG_DYNAMIC) != 0).also {
                if (it) deliverAction(ACTION_DYNAMIC) { putString(KEY_STRING_1, target.dynamicId) }
            }
            is BilibiliNavigationTarget.BangumiSeason -> ((handlerFlags and FLAG_BANGUMI) != 0).also {
                if (it) deliverAction(ACTION_BANGUMI) {
                    putLong(KEY_LONG_1, target.seasonId)
                    putLong(KEY_LONG_2, 0L)
                    putLong(KEY_LONG_3, target.mediaId)
                }
            }
            is BilibiliNavigationTarget.BangumiEpisode -> ((handlerFlags and FLAG_BANGUMI) != 0).also {
                if (it) deliverAction(ACTION_BANGUMI) {
                    putLong(KEY_LONG_1, 0L)
                    putLong(KEY_LONG_2, target.epId)
                    putLong(KEY_LONG_3, 0L)
                }
            }
            is BilibiliNavigationTarget.Music -> ((handlerFlags and FLAG_MUSIC) != 0).also {
                if (it) deliverAction(ACTION_MUSIC) { putString(KEY_STRING_1, target.musicId) }
            }
            is BilibiliNavigationTarget.Match -> ((handlerFlags and FLAG_MATCH) != 0).also {
                if (it) deliverAction(ACTION_MATCH) { putLong(KEY_LONG_1, target.contestId) }
            }
            is BilibiliNavigationTarget.ArticleCollection -> ((handlerFlags and FLAG_ARTICLE_COLLECTION) != 0).also {
                if (it) deliverAction(ACTION_ARTICLE_COLLECTION) { putLong(KEY_LONG_1, target.collectionId) }
            }
            else -> false
        }
    }

    private fun deliverAction(action: Int, fill: Bundle.() -> Unit = {}) {
        if (isFinishing) return
        val extras = Bundle().apply {
            putInt(KEY_ACTION, action)
            if (intent.getBooleanExtra(EXTRA_KEEP_HISTORY, false)) {
                putString(EXTRA_RESUME_URL, currentPageUrl)
                putBundle(EXTRA_HISTORY, boundedHistory())
            }
            fill()
        }
        setResult(RESULT_OK, Intent().putExtras(extras))
        finish()
    }

    private fun boundedHistory(): Bundle? {
        val state = webView?.savePageState() ?: return null
        val parcel = Parcel.obtain()
        return try {
            parcel.writeBundle(state)
            state.takeIf { parcel.dataSize() <= MAX_HISTORY_BYTES }
        } finally {
            parcel.recycle()
        }
    }
}

class IsolatedWebSheetActivity : IsolatedWebBrowserActivity() {
    override val isSheet = true
}
