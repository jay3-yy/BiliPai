package com.android.purebilibili.feature.message.notification

import android.app.ActivityManager
import android.app.Application
import android.content.Context
import android.os.Build
import android.os.Process
import com.android.purebilibili.BuildConfig
import com.android.purebilibili.core.network.CoreNetworkConfig
import com.android.purebilibili.core.network.NetworkModule

internal const val MESSAGE_PROCESS_SUFFIX = ":message"
internal const val WEB_PROCESS_SUFFIX = ":web"
internal const val PUBLIC_WEB_PROCESS_SUFFIX = ":web_public"

internal fun isMessageNotificationProcess(context: Context): Boolean =
    isPrivateAppProcess(context, MESSAGE_PROCESS_SUFFIX)

internal fun isPluginProcess(context: Context): Boolean = isPrivateAppProcess(context, ":plugins")

internal fun isWebProcess(context: Context): Boolean =
    isPrivateAppProcess(context, WEB_PROCESS_SUFFIX)

internal fun isPublicWebProcess(context: Context): Boolean =
    isPrivateAppProcess(context, PUBLIC_WEB_PROCESS_SUFFIX)

internal fun isLightweightServiceProcess(context: Context): Boolean =
    isMessageNotificationProcess(context) ||
        isPrivateAppProcess(context, ":playback") ||
        isPluginProcess(context) ||
        isWebProcess(context) ||
        isPublicWebProcess(context)

private fun isPrivateAppProcess(context: Context, suffix: String): Boolean {
    val name = if (Build.VERSION.SDK_INT >= 28) Application.getProcessName() else {
        (context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager)
            ?.runningAppProcesses?.firstOrNull { it.pid == Process.myPid() }?.processName
    }
    return name == context.packageName + suffix
}

/** Shared lightweight-process setup; main-process UI, players, startup and analytics stay unloaded. */
internal fun initializeMessageNotificationProcess(context: Context) {
    NetworkModule.init(context, CoreNetworkConfig(
        debug = BuildConfig.DEBUG,
        allowHardcodedDnsFallback = BuildConfig.ALLOW_HARDCODED_DNS_FALLBACK
    ))
}
