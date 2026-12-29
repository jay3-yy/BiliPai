package com.android.purebilibili.core.push.official

import android.content.Context
import android.os.Build
import androidx.core.app.NotificationManagerCompat
import com.android.purebilibili.core.store.TokenManager
import com.android.purebilibili.core.util.Logger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.TimeZone

data class OfficialPushReportResult(val code: Int, val message: String)

/**
 * 向 B 站推送服务上报设备 token（/x/push/token）。
 * 参数与签名规则复刻官方 BPushReportHelper：md5(按 key 排序并转义的查询串 + pushSecretKey)。
 */
object OfficialPushReporter {
    suspend fun reportToken(
        context: Context,
        type: Int,
        regId: String,
    ): OfficialPushReportResult = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        val accessKey = TokenManager.accessTokenCache.orEmpty()
        val mid = TokenManager.midCache?.takeIf { it > 0L } ?: 0L
        val params = linkedMapOf(
            "app" to OfficialPushConfig.PUSH_APP,
            "appkey" to OfficialPushConfig.PUSH_APP_KEY,
            "build" to OfficialPushConfig.APP_VERSION_CODE.toString(),
            "buvid" to TokenManager.buvid3Cache.orEmpty(),
            "device_token" to regId,
            "mid" to mid.toString(),
            "mobi_app" to OfficialPushConfig.MOBI_APP,
            "mobile_brand" to Build.BRAND,
            "mobile_model" to Build.MODEL,
            "mobile_version" to Build.VERSION.RELEASE,
            "notify_switch" to if (notifyEnabled(appContext)) "1" else "0",
            "push_sdk" to OfficialPushConfig.PUSH_SDK_TYPE_XIAOMI,
            "time_zone" to ((TimeZone.getDefault().rawOffset / 3_600_000)).toString(),
            "ts" to (System.currentTimeMillis() / 1000L).toString(),
            "type" to type.toString(),
        ).apply {
            // 登出事件（type=3）时官方只传 mid=0，不带 access_key。
            if (type != 3 && accessKey.isNotBlank()) put("access_key", accessKey)
        }
        val query = params.toSortedMap().entries.joinToString("&") { (k, v) ->
            "${encode(k)}=${encode(v)}"
        }
        val sign = md5Hex(query + OfficialPushConfig.PUSH_SECRET_KEY)
        postForm("$query&sign=$sign", type)
    }

    private fun notifyEnabled(context: Context): Boolean = runCatching {
        NotificationManagerCompat.from(context).areNotificationsEnabled()
    }.getOrDefault(true)

    private fun encode(value: String): String =
        URLEncoder.encode(value, Charsets.UTF_8.name()).replace("+", "%20")

    private fun md5Hex(text: String): String =
        MessageDigest.getInstance("MD5")
            .digest(text.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

    private fun postForm(body: String, type: Int): OfficialPushReportResult {
        var connection: HttpURLConnection? = null
        return try {
            connection = (URL(OfficialPushConfig.TOKEN_URL).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 10_000
                readTimeout = 10_000
                doOutput = true
                setRequestProperty("User-Agent", OfficialPushConfig.USER_AGENT)
                setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
            }
            connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val responseText = (if (connection.responseCode in 200..299) connection.inputStream else connection.errorStream)
                ?.bufferedReader()?.use { it.readText() }.orEmpty()
            val code = Regex("\"code\"\\s*:\\s*(-?\\d+)").find(responseText)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: -1
            val message = Regex("\"message\"\\s*:\\s*\"([^\"]*)\"").find(responseText)?.groupValues?.getOrNull(1).orEmpty()
            Logger.d("OfficialPush", "report token type=$type -> code=$code message=$message")
            OfficialPushReportResult(code, message)
        } catch (e: Exception) {
            Logger.w("OfficialPush", "report token type=$type failed", e)
            OfficialPushReportResult(-1, e.message.orEmpty())
        } finally {
            connection?.disconnect()
        }
    }
}
