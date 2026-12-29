package com.android.purebilibili.core.push.official

import android.content.Context
import com.android.purebilibili.core.util.Logger
import com.xiaomi.mipush.sdk.ErrorCode
import com.xiaomi.mipush.sdk.MiPushClient
import com.xiaomi.mipush.sdk.MiPushCommandMessage
import com.xiaomi.mipush.sdk.MiPushMessage
import com.xiaomi.mipush.sdk.PushMessageReceiver

class BiliPaiMiPushReceiver : PushMessageReceiver() {
    private val tag = "BiliPaiMiPushReceiver"

    override fun onReceiveRegisterResult(context: Context, message: MiPushCommandMessage?) {
        if (message == null) return
        val command = message.command
        val regId = message.commandArguments?.firstOrNull().orEmpty()
        Logger.d(tag, "onReceiveRegisterResult command=$command code=${message.resultCode} regId=$regId")
        if (command == MiPushClient.COMMAND_REGISTER &&
            message.resultCode == ErrorCode.SUCCESS.toLong() &&
            regId.isNotBlank()
        ) {
            OfficialPushManager.onRegisterSuccess(context, regId)
        } else {
            OfficialPushManager.onRegisterFailed(context, message.resultCode, message.reason.orEmpty())
        }
    }

    override fun onReceivePassThroughMessage(context: Context, message: MiPushMessage?) {
        Logger.i(tag, "passThrough title=${message?.title} content=${message?.content}")
    }

    override fun onNotificationMessageArrived(context: Context, message: MiPushMessage?) {
        Logger.i(tag, "notificationArrived title=${message?.title} content=${message?.content}")
    }

    override fun onNotificationMessageClicked(context: Context, message: MiPushMessage?) {
        Logger.i(tag, "notificationClicked title=${message?.title} extra=${message?.extra}")
        OfficialPushClickRouter.open(context, message)
    }

    override fun onCommandResult(context: Context, message: MiPushCommandMessage?) {
        Logger.d(tag, "onCommandResult command=${message?.command} code=${message?.resultCode}")
    }
}
