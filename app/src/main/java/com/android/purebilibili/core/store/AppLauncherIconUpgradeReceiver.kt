package com.android.purebilibili.core.store

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.android.purebilibili.core.coroutines.AppScope
import com.android.purebilibili.core.util.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * 覆盖安装后若旧版已启用的图标入口被移除或收敛，系统不会自动重新启用默认入口。
 * 监听 MY_PACKAGE_REPLACED 在更新完成时立即同步当前合法的桌面入口，避免应用图标消失。
 */
class AppLauncherIconUpgradeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val appContext = context.applicationContext
        val pendingResult = goAsync()
        AppScope.ioScope.launch {
            try {
                syncAppLauncherIcon(appContext, applyImmediately = true)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                Logger.e("AppLauncherIconUpgrade", "Failed to restore launcher icon after update", e)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
