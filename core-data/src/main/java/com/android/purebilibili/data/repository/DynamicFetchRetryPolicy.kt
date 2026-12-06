package com.android.purebilibili.data.repository

import retrofit2.HttpException
import com.android.purebilibili.data.core.R
import com.android.purebilibili.core.util.coreDataLocalizedString

const val DYNAMIC_FETCH_MAX_ATTEMPTS = 3

fun isDynamicRiskControlApiError(code: Int, message: String): Boolean {
    if (code == -352 || code == 22015) return true
    val text = message.lowercase()
    return text.contains(coreDataLocalizedString(R.string.cd_risk_control, "风控")) || text.contains("risk")
}

fun isDynamicRateLimitApiError(code: Int, message: String): Boolean {
    if (code in setOf(-412, -509, 34004)) return true
    val text = message.lowercase()
    return text.contains("412") ||
        text.contains("429") ||
        text.contains("precondition")
}

fun isRetryableDynamicApiError(code: Int, message: String): Boolean {
    return false
}

fun isRetryableDynamicException(error: Throwable): Boolean {
    return when (error) {
        is HttpException -> error.code() in setOf(500, 502, 503, 504)
        else -> {
            val text = error.message.orEmpty().lowercase()
            !isDynamicRateLimitApiError(code = -1, message = text) &&
                (text.contains("timeout") || text.contains("reset"))
        }
    }
}

fun resolveDynamicRetryDelayMs(attempt: Int): Long {
    return when (attempt) {
        1 -> 250L
        2 -> 700L
        else -> 1200L
    }
}

/** 全站通用的 Bilibili API 错误转义：未登录/风控/限频给可读文案，其余原样透出。 */
fun resolveBiliApiFriendlyErrorMessage(code: Int, message: String): String {
    return when {
        code == -101 -> coreDataLocalizedString(R.string.cd_not_logged_in, "未登录，请先登录")
        isDynamicRiskControlApiError(code = code, message = message) ->
            coreDataLocalizedString(R.string.cd_risk_retry, "触发风控，请稍后重试")
        code == 429 || isDynamicRateLimitApiError(code = code, message = message) ->
            "请求过于频繁，请稍后重试"
        message.isBlank() -> coreDataLocalizedString(R.string.cd_load_fail_later, "加载失败，请稍后重试")
        else -> message
    }
}
