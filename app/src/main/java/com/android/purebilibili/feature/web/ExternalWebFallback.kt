package com.android.purebilibili.feature.web

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import com.android.purebilibili.core.plugin.feed.ArticleContentUnavailable
import com.android.purebilibili.core.plugin.feed.ArticleHttpFailure
import com.android.purebilibili.core.plugin.feed.InteractiveWebPageUnavailable
import com.android.purebilibili.core.util.isBilibiliWebHost
import java.net.URI

private const val CUSTOM_TABS_SERVICE_ACTION = "android.support.customtabs.action.CustomTabsService"
private const val EXTRA_CUSTOM_TABS_SESSION = "android.support.customtabs.extra.SESSION"
private const val EXTRA_CUSTOM_TABS_TOOLBAR_COLOR = "android.support.customtabs.extra.TOOLBAR_COLOR"
private const val EXTRA_CUSTOM_TABS_COLOR_SCHEME = "androidx.browser.customtabs.extra.COLOR_SCHEME"
private const val EXTRA_CUSTOM_TABS_SHARE_STATE = "androidx.browser.customtabs.extra.SHARE_STATE"
private const val CUSTOM_TABS_COLOR_SCHEME_LIGHT = 1
private const val CUSTOM_TABS_COLOR_SCHEME_DARK = 2
private const val CUSTOM_TABS_SHARE_STATE_ON = 1
private const val GENERIC_BROWSER_PROBE_URL = "https://example.invalid/"

internal enum class ExternalWebLaunchTarget {
    CUSTOM_TAB,
    ANONYMOUS_WEBVIEW,
    REJECTED,
}

internal fun isAllowedPublicExternalWebUrl(rawUrl: String): Boolean {
    val uri = runCatching { URI(rawUrl.trim()) }.getOrNull() ?: return false
    if (!uri.scheme.equals("https", true) && !uri.scheme.equals("http", true)) return false
    val host = uri.host?.lowercase()?.trimEnd('.').orEmpty()
    if (host.isEmpty() || uri.userInfo != null) return false
    return !isBilibiliWebHost(host)
}

internal fun resolveExternalWebLaunchTarget(
    rawUrl: String,
    customTabPackage: String?,
): ExternalWebLaunchTarget {
    if (!isAllowedPublicExternalWebUrl(rawUrl)) return ExternalWebLaunchTarget.REJECTED
    return if (!customTabPackage.isNullOrBlank()) {
        ExternalWebLaunchTarget.CUSTOM_TAB
    } else {
        ExternalWebLaunchTarget.ANONYMOUS_WEBVIEW
    }
}

/**
 * Apps that can handle [rawUrl] but are not general-purpose browsers (e.g. YouTube or a
 * patched YouTube client for youtube.com links). Browsers are the apps that also handle an
 * arbitrary https URL; this app itself is never a target.
 */
internal fun resolveNativeAppHandlerPackages(
    urlHandlerPackages: List<String>,
    browserPackages: Set<String>,
    selfPackage: String,
): List<String> = urlHandlerPackages
    .distinct()
    .filter { it != selfPackage && it !in browserPackages }

internal fun shouldAttemptNativeAppLaunch(
    rawUrl: String,
    preferNativeApp: Boolean,
): Boolean = preferNativeApp && isAllowedPublicExternalWebUrl(rawUrl)

/**
 * Classifies Instant Reader failures that are better served by automatic browser fallback
 * (SPA shells, non-article layouts, WAF/403 challenges) vs transient offline/timeout errors.
 */
internal fun shouldAutoFallbackInstantArticleError(error: Throwable): Boolean = when (error) {
    is InteractiveWebPageUnavailable -> true
    is ArticleContentUnavailable -> true
    is ArticleHttpFailure -> error.statusCode in setOf(401, 403, 406, 429, 451)
    else -> false
}

/**
 * A+B privacy-preserving external web launcher:
 * 0. If a native (non-browser) app handles the link, hand it to that app so the user's
 *    "open supported links" choice is honored instead of being forced into a browser tab
 *    (Android 11+: FLAG_ACTIVITY_REQUIRE_NON_BROWSER; older: filtered handler query).
 * 1. Prefer a verified external browser supporting Custom Tabs (no referrer leaked).
 * 2. When no Custom Tabs browser is available (or launch fails), fall back to the
 *    ephemeral, zero-cookie-sync `:web_public` [PublicWebFallbackActivity].
 */
internal fun openExternalWebWithPrivacyFallback(
    context: Context,
    url: String,
    title: String = "",
    darkTheme: Boolean = false,
    surfaceColor: Int = if (darkTheme) 0xFF101010.toInt() else Color.WHITE,
    textColor: Int = if (darkTheme) Color.WHITE else Color.BLACK,
    accentColor: Int = textColor,
    miuix: Boolean = false,
    preferNativeApp: Boolean = false,
): Boolean {
    val trimmedUrl = url.trim()
    if (!isAllowedPublicExternalWebUrl(trimmedUrl)) return false
    if (shouldAttemptNativeAppLaunch(trimmedUrl, preferNativeApp) && launchNativeAppHandler(context, trimmedUrl)) {
        return true
    }
    val customTabPkg = resolveCustomTabsBrowserPackage(context, trimmedUrl)
    return when (resolveExternalWebLaunchTarget(trimmedUrl, customTabPkg)) {
        ExternalWebLaunchTarget.REJECTED -> false
        ExternalWebLaunchTarget.CUSTOM_TAB -> {
            val launched = launchCustomTab(
                context = context,
                url = trimmedUrl,
                packageName = requireNotNull(customTabPkg),
                darkTheme = darkTheme,
                toolbarColor = surfaceColor,
            )
            if (launched) true else launchAnonymousFallbackWebView(
                context, trimmedUrl, title, darkTheme, surfaceColor, textColor, accentColor, miuix,
            )
        }
        ExternalWebLaunchTarget.ANONYMOUS_WEBVIEW -> launchAnonymousFallbackWebView(
            context, trimmedUrl, title, darkTheme, surfaceColor, textColor, accentColor, miuix,
        )
    }
}

private fun launchNativeAppHandler(context: Context, url: String): Boolean {
    val pm = context.packageManager
    val uri = Uri.parse(url)
    // Never bounce a link back into this app (its own filters are always visible to it).
    if (hasSelfViewHandler(pm, uri, context.packageName)) return false

    val intent = Intent(Intent.ACTION_VIEW, uri).addCategory(Intent.CATEGORY_BROWSABLE)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        // Package visibility hides apps whose filters name specific hosts (e.g. youtube.com)
        // from queryIntentActivities, so let the system resolve: it honors the user's
        // link-handling choice, shows a chooser limited to apps, or throws when only
        // browsers match.
        intent.addFlags(Intent.FLAG_ACTIVITY_REQUIRE_NON_BROWSER)
        if (context !is Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return startExternalActivity(context, intent)
    }

    val urlHandlers = queryViewHandlerPackages(pm, uri)
    val nativeHandlers = resolveNativeAppHandlerPackages(
        urlHandlerPackages = urlHandlers,
        browserPackages = queryViewHandlerPackages(pm, Uri.parse(GENERIC_BROWSER_PROBE_URL)).toSet(),
        selfPackage = context.packageName,
    )
    if (nativeHandlers.isEmpty()) return false

    val defaultNativePackage = pm.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
        ?.activityInfo?.packageName
        ?.takeIf { it in nativeHandlers }
    val targetPackage = defaultNativePackage ?: nativeHandlers.singleOrNull()
    if (targetPackage != null) {
        intent.setPackage(targetPackage)
        if (context !is Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return startExternalActivity(context, intent)
    }

    val primaryIntent = Intent(intent).setPackage(nativeHandlers.first())
    val extraIntents = nativeHandlers.drop(1)
        .map { pkg -> Intent(intent).setPackage(pkg) }
        .toTypedArray()
    val chooser = Intent.createChooser(primaryIntent, null).apply {
        putExtra(Intent.EXTRA_INITIAL_INTENTS, extraIntents)
        if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    return startExternalActivity(context, chooser)
}

private fun hasSelfViewHandler(pm: PackageManager, uri: Uri, selfPackage: String): Boolean {
    val selfIntent = Intent(Intent.ACTION_VIEW, uri)
        .addCategory(Intent.CATEGORY_BROWSABLE)
        .setPackage(selfPackage)
    return pm.resolveActivity(selfIntent, 0) != null
}

private fun startExternalActivity(context: Context, intent: Intent): Boolean = try {
    context.startActivity(intent)
    true
} catch (_: ActivityNotFoundException) {
    false
} catch (_: SecurityException) {
    false
}

private fun queryViewHandlerPackages(pm: PackageManager, uri: Uri): List<String> {
    val intent = Intent(Intent.ACTION_VIEW, uri).addCategory(Intent.CATEGORY_BROWSABLE)
    return pm.queryIntentActivities(intent, PackageManager.MATCH_ALL)
        .mapNotNull { it.activityInfo?.packageName }
        .distinct()
}

private fun resolveCustomTabsBrowserPackage(context: Context, url: String): String? {
    val pm = context.packageManager
    val viewIntent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE)
    val defaultPkg = pm.resolveActivity(viewIntent, PackageManager.MATCH_DEFAULT_ONLY)
        ?.activityInfo?.packageName
        ?.takeIf { it != context.packageName && supportsCustomTabsService(pm, it) }
    if (defaultPkg != null) return defaultPkg

    val candidates = pm.queryIntentActivities(viewIntent, PackageManager.MATCH_ALL)
        .mapNotNull { it.activityInfo?.packageName }
        .distinct()
        .filter { it != context.packageName }
    return candidates.firstOrNull { supportsCustomTabsService(pm, it) }
}

private fun supportsCustomTabsService(pm: PackageManager, packageName: String): Boolean {
    val serviceIntent = Intent(CUSTOM_TABS_SERVICE_ACTION).setPackage(packageName)
    return pm.resolveService(serviceIntent, 0) != null
}

private fun launchCustomTab(
    context: Context,
    url: String,
    packageName: String,
    darkTheme: Boolean,
    toolbarColor: Int,
): Boolean {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
        setPackage(packageName)
        putExtras(Bundle().apply { putBinder(EXTRA_CUSTOM_TABS_SESSION, null) })
        putExtra(EXTRA_CUSTOM_TABS_TOOLBAR_COLOR, toolbarColor)
        putExtra(
            EXTRA_CUSTOM_TABS_COLOR_SCHEME,
            if (darkTheme) CUSTOM_TABS_COLOR_SCHEME_DARK else CUSTOM_TABS_COLOR_SCHEME_LIGHT,
        )
        putExtra(EXTRA_CUSTOM_TABS_SHARE_STATE, CUSTOM_TABS_SHARE_STATE_ON)
        if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    return runCatching {
        context.startActivity(intent)
        true
    }.getOrDefault(false)
}

private fun launchAnonymousFallbackWebView(
    context: Context,
    url: String,
    title: String,
    darkTheme: Boolean,
    surfaceColor: Int,
    textColor: Int,
    accentColor: Int,
    miuix: Boolean,
): Boolean {
    val intent = PublicWebFallbackActivity.createIntent(
        context = context,
        url = url,
        title = title,
        darkTheme = darkTheme,
        surfaceColor = surfaceColor,
        textColor = textColor,
        accentColor = accentColor,
        miuix = miuix,
    ).apply {
        if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    return runCatching {
        context.startActivity(intent)
        true
    }.getOrDefault(false)
}
