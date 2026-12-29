package com.android.purebilibili.core.push.official

import android.content.Context
import com.android.purebilibili.core.coroutines.AppScope
import com.android.purebilibili.core.push.PushChannelMode
import com.android.purebilibili.core.push.PushConfigStore
import com.android.purebilibili.core.store.TokenManager
import com.android.purebilibili.core.util.Logger
import com.xiaomi.mipush.sdk.MiPushClient
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/**
 * B 站官方推送（小米推送通道）：复用官方客户端的小米推送 AppId/AppKey 注册本机，regId 上报到
 * /x/push/token，之后 B 站的私信/互动等推送经小米通道到达。
 *
 * mipush 版本默认开启、无设置开关；账号或自定义推送配置变化时自动同步：
 * 开了 BiliPai 自定义推送（自建通道）就避让（反注册并上报登出），关掉后恢复。
 */
internal object OfficialPushManager {
    private const val TAG = "OfficialPush"
    private const val REPORT_TYPE_STARTUP = 1
    private const val REPORT_TYPE_LOGOUT = 3
    private var started = false

    fun start(context: Context) {
        if (started) return
        started = true
        val appContext = context.applicationContext
        AppScope.ioScope.launch {
            combine(
                TokenManager.accountIdentity,
                PushConfigStore.observeConfig(appContext),
            ) { identity, config -> identity to config.mode }
                .distinctUntilChanged()
                .collect { (_, mode) -> sync(appContext, mode) }
        }
    }

    private fun sync(context: Context, mode: PushChannelMode) {
        val loggedIn = isLoggedIn()
        val enabled = loggedIn && mode == PushChannelMode.DISABLED
        val regId = OfficialPushStore.regId(context)
        if (!enabled) {
            if (regId.isNotBlank()) deactivate(context, loggedIn)
            return
        }
        if (regId.isBlank()) {
            Logger.i(TAG, "registerPush")
            MiPushClient.registerPush(context, OfficialPushConfig.XIAOMI_APP_ID, OfficialPushConfig.XIAOMI_APP_KEY)
        } else {
            reportToken(context, REPORT_TYPE_STARTUP, regId)
        }
    }

    fun onRegisterSuccess(context: Context, regId: String) {
        Logger.i(TAG, "MiPush registered: regId=$regId")
        OfficialPushStore.setRegId(context, regId)
        reportToken(context, REPORT_TYPE_STARTUP, regId)
    }

    fun onRegisterFailed(context: Context, code: Long, reason: String) {
        Logger.w(TAG, "MiPush register failed: code=$code reason=$reason")
    }

    private fun deactivate(context: Context, loggedIn: Boolean) {
        val regId = OfficialPushStore.regId(context)
        if (loggedIn) reportToken(context, REPORT_TYPE_LOGOUT, regId)
        MiPushClient.unregisterPush(context)
        OfficialPushStore.setRegId(context, "")
    }

    private fun isLoggedIn(): Boolean =
        TokenManager.midCache != null ||
            !TokenManager.sessDataCache.isNullOrBlank() ||
            !TokenManager.accessTokenCache.isNullOrBlank()

    private fun reportToken(context: Context, type: Int, regId: String) {
        AppScope.ioScope.launch {
            val result = OfficialPushReporter.reportToken(context, type, regId)
            if (result.code == 0) {
                Logger.i(TAG, "report token type=$type -> code=0")
            } else {
                Logger.w(TAG, "report token type=$type failed: ${result.code} ${result.message}")
            }
        }
    }
}
