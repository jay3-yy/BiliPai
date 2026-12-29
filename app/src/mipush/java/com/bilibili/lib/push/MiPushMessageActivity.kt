package com.bilibili.lib.push

import android.app.Activity
import android.os.Bundle
import com.android.purebilibili.core.push.official.OfficialPushClickRouter
import com.android.purebilibili.core.util.Logger
import com.xiaomi.mipush.sdk.MiPushMessage

/**
 * B 站官方推送的点击目标：payload 里 notify_effect=2、class_name=com.bilibili.lib.push.MiPushMessageActivity，
 * SDK 解析不到这个 Activity 会把点击丢掉，所以按同名类接住，再转给 OfficialPushClickRouter。
 */
class MiPushMessageActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val intent = intent
        val message = runCatching {
            @Suppress("DEPRECATION")
            intent?.getSerializableExtra("key_message") as? MiPushMessage
        }.getOrNull()
        val extra = LinkedHashMap<String, String?>()
        intent?.extras?.let { bundle ->
            for (key in bundle.keySet()) {
                (bundle.get(key) as? String)?.let { extra[key] = it }
            }
        }
        message?.extra?.let { extra.putAll(it) }
        Logger.i(TAG, "MiPushMessageActivity action=${intent?.action} keys=${intent?.extras?.keySet()?.joinToString()}")
        OfficialPushClickRouter.open(this, extra)
        finish()
    }

    override fun finish() {
        super.finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
    }

    private companion object {
        const val TAG = "OfficialPushClick"
    }
}
