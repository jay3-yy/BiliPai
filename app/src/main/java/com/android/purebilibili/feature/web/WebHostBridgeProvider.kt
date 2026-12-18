package com.android.purebilibili.feature.web

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.Binder
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.RemoteException
import com.android.purebilibili.app.PureApplication
import com.android.purebilibili.core.coroutines.AppScope
import com.android.purebilibili.core.network.AccountCookieSession
import com.android.purebilibili.core.network.AccountCookieStore
import com.android.purebilibili.core.util.Logger
import com.android.purebilibili.core.store.TokenManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Same-app requests from :web. Account state stays owned by the main process. */
class WebHostBridgeProvider : ContentProvider() {
    override fun onCreate() = true

    // 仅在首次打开报告后订阅。只通知会话失效，通知 URI 不包含身份或凭据。
    private val sessionChanges by lazy {
        val app = requireNotNull(context).applicationContext
        val initial = TokenManager.accountIdentity.value
        AppScope.ioScope.launch {
            var previous = initial
            TokenManager.accountIdentity.collect { current ->
                if (current != previous) {
                    previous = current
                    app.contentResolver.notifyChange(uri(app), null, false)
                }
            }
        }
    }

    private fun reportSession(expected: Bundle?, includeCookies: Boolean): Bundle? {
        if (expected == null) return null
        TokenManager.awaitRestore()
        sessionChanges
        val identity = TokenManager.accountIdentity.value
        val mid = expected.getLong(REPORT_MID)
        if (!reportSessionMatches(mid, expected.getLong(REPORT_GENERATION, -1), identity.mid, identity.generation)) return null
        if (!includeCookies) return Bundle.EMPTY
        val cookies = AccountCookieStore.read(requireNotNull(context), AccountCookieSession.main())
        if (identity != TokenManager.accountIdentity.value ||
            cookies["DedeUserID"]?.toLongOrNull() != mid || cookies["SESSDATA"].isNullOrBlank()
        ) return null
        return Bundle().apply {
            for (name in listOf("SESSDATA", "bili_jct", "DedeUserID", "DedeUserID__ckMd5", "buvid3", "buvid4")) {
                cookies[name]?.takeIf { it.isNotBlank() }?.let { putString(name, it) }
            }
        }
    }

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle? = when (method) {
        READ_REPORT -> reportSession(extras, includeCookies = true)
        CHECK_REPORT -> reportSession(extras, includeCookies = false)
        READ_COOKIES -> Bundle().apply {
            AccountCookieStore.read(requireNotNull(context), AccountCookieSession.main())
                .forEach { (name, value) -> putString(name, value) }
        }
        SET_VISIBLE -> {
            val data = requireNotNull(extras)
            HostVisibility.setVisible(requireNotNull(data.getBinder(TOKEN)), data.getBoolean(VISIBLE))
            null
        }
        else -> super.call(method, arg, extras)
    }

    override fun query(uri: Uri, projection: Array<out String>?, selection: String?,
        selectionArgs: Array<out String>?, sortOrder: String?): Cursor? = null
    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = 0

    internal companion object {
        const val READ_REPORT = "read_report"
        const val CHECK_REPORT = "check_report"
        const val REPORT_MID = "report_mid"
        const val REPORT_GENERATION = "report_generation"
        const val READ_COOKIES = "read_cookies"
        const val SET_VISIBLE = "set_visible"
        const val TOKEN = "window_token"
        const val VISIBLE = "visible"

        fun uri(context: Context): Uri = Uri.Builder()
            .scheme("content")
            .authority(context.packageName + ".web-host")
            .build()

        val hasVisibleWebWindow: Boolean get() = HostVisibility.hasVisibleWindow
    }
}

private object HostVisibility {
    private val main = Handler(Looper.getMainLooper())
    private val windows = mutableMapOf<IBinder, IBinder.DeathRecipient>()
    val hasVisibleWindow: Boolean get() = windows.isNotEmpty()

    fun setVisible(token: IBinder, visible: Boolean) {
        main.post {
            val wasVisible = hasVisibleWindow
            if (visible && token !in windows) {
                val death = IBinder.DeathRecipient { setVisible(token, false) }
                try {
                    token.linkToDeath(death, 0)
                    windows[token] = death
                } catch (_: RemoteException) {
                    return@post
                }
            } else if (!visible) {
                windows.remove(token)?.let { recipient ->
                    if (token.isBinderAlive) {
                        runCatching { token.unlinkToDeath(recipient, 0) }
                    }
                }
            }
            if (wasVisible != hasVisibleWindow) {
                PureApplication.instance.onWebHostVisibilityChanged(hasVisibleWindow)
            }
        }
    }
}

/** Reports started windows in order without doing Binder work on their UI threads. */
internal class WebHostWindowVisibility(context: Context) {
    private val app = context.applicationContext
    private val token = Binder()

    fun update(visible: Boolean) {
        AppScope.ioScope.launch(dispatcher) {
            try {
                app.contentResolver.call(
                    WebHostBridgeProvider.uri(app),
                    WebHostBridgeProvider.SET_VISIBLE,
                    null,
                    Bundle().apply {
                        putBinder(WebHostBridgeProvider.TOKEN, token)
                        putBoolean(WebHostBridgeProvider.VISIBLE, visible)
                    },
                )
            } catch (error: RuntimeException) {
                Logger.w("WebHostVisibility", "Unable to update web window visibility", error)
            }
        }
    }

    private companion object {
        val dispatcher = Dispatchers.IO.limitedParallelism(1)
    }
}
