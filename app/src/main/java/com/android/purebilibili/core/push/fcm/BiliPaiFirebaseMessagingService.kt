package com.android.purebilibili.core.push.fcm

import android.util.Log
import com.android.purebilibili.core.push.PushConfigStore
import com.android.purebilibili.core.push.PushCrypto
import com.android.purebilibili.core.push.PushIngressRouter
import com.android.purebilibili.core.push.PushIngressSource
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject

class BiliPaiFirebaseMessagingService : FirebaseMessagingService() {

    override fun onCreate() {
        com.android.purebilibili.core.util.FirebaseRuntime.ensureInitialized(this)
        super.onCreate()
    }

    override fun onNewToken(token: String) {
        val trimmed = token.trim()
        if (trimmed.isEmpty()) return
        val appContext = applicationContext
        val saved = runBlocking(Dispatchers.IO) {
            withTimeoutOrNull(SERVICE_TIMEOUT_MS) {
                PushConfigStore.setFcmToken(appContext, trimmed)
            }
        }
        if (saved == null) Log.w(TAG, "Timed out saving the FCM token")
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val rawBytes = extractRawPayloadBytes(message.data) ?: return
        val appContext = applicationContext
        val outcome = runBlocking(Dispatchers.IO) {
            withTimeoutOrNull(SERVICE_TIMEOUT_MS) {
                PushIngressRouter.handleIncoming(
                    context = appContext,
                    source = PushIngressSource.FCM,
                    rawBytes = rawBytes,
                )
            }
        }
        if (outcome == null) Log.w(TAG, "Timed out processing an FCM message")
    }

    companion object {
        private const val TAG = "BiliPaiFcmService"
        private const val SERVICE_TIMEOUT_MS = 15_000L

        internal fun extractRawPayloadBytes(data: Map<String, String>): ByteArray? {
            if (data.isEmpty()) return null
            val directPayload = data["payload"]?.trim()
            if (!directPayload.isNullOrEmpty()) {
                return directPayload.toByteArray(Charsets.UTF_8)
            }
            val json = JSONObject().apply {
                for ((key, value) in data) {
                    when (key) {
                        "v" -> put(key, value.toIntOrNull() ?: PushCrypto.PUSH_PROTOCOL_VERSION)
                        "ts" -> put(key, value.toLongOrNull() ?: 0L)
                        else -> put(key, value)
                    }
                }
            }
            return json.toString().toByteArray(Charsets.UTF_8)
        }
    }
}
