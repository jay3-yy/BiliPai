package com.android.purebilibili.core.push
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

enum class PushChannelMode(val wireValue: String) {
    DISABLED("disabled"),
    UNIFIED_PUSH("unified_push"),
    FCM_RELAY("fcm_relay");

    companion object {
        fun fromWireValue(raw: String?): PushChannelMode =
            entries.firstOrNull { it.wireValue == raw } ?: DISABLED
    }
}

enum class PushIngressSource(private val defaultLabel: String) {
    UNIFIED_PUSH("UnifiedPush"),
    FCM("FCM"),
    LOCAL_TEST("本地测试"),;
    val label: String
        get() = when (this) {
            LOCAL_TEST -> R.string.w17_push_local_test
            else -> null
        }?.let { localizedString(it, defaultLabel) } ?: defaultLabel
}
