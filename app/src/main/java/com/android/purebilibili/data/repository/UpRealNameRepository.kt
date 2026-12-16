package com.android.purebilibili.data.repository

import com.android.purebilibili.R
import com.android.purebilibili.core.network.AppSignUtils
import com.android.purebilibili.core.network.NetworkModule
import com.android.purebilibili.core.store.TokenManager
import com.android.purebilibili.core.util.localizedString
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal data class UpRealNameInfo(
    val name: String,
    val rejectTitle: String,
    val rejectText: String,
)

internal sealed interface UpRealNameResult {
    data class Success(val info: UpRealNameInfo) : UpRealNameResult
    data class Failure(val message: String) : UpRealNameResult
    data class Restricted(val message: String) : UpRealNameResult
}

internal fun buildUpRealNameRequestParams(
    mid: Long,
    accessToken: String,
    accessTokenPlatform: String,
    timestampSec: Long,
): Map<String, String> {
    val params = mapOf(
        "access_key" to accessToken,
        "up_mid" to mid.toString(),
        "ts" to timestampSec.toString(),
    )
    return when (accessTokenPlatform) {
        TokenManager.ACCESS_TOKEN_PLATFORM_TV -> AppSignUtils.signForTvApi(params)
        TokenManager.ACCESS_TOKEN_PLATFORM_ANDROID -> AppSignUtils.signForAndroidEncodedApi(params)
        else -> AppSignUtils.signForAndroidHdLogin(params)
    }
}

internal object UpRealNameRepository {
    suspend fun getUpRealName(mid: Long): UpRealNameResult {
        if (mid <= 0L) {
            return UpRealNameResult.Failure(
                localizedString(R.string.w14_space_real_name_request_failed, "查询失败，请稍后重试")
            )
        }
        withContext(Dispatchers.IO) { TokenManager.awaitRestore() }
        val accessToken = TokenManager.accessTokenCache?.takeIf(String::isNotBlank)
            ?: return UpRealNameResult.Restricted(
                localizedString(
                    R.string.w14_space_real_name_no_token,
                    "当前登录未包含 App 登录凭证，请使用 App 登录方式重新登录后再试",
                )
            )
        val params = buildUpRealNameRequestParams(
            mid = mid,
            accessToken = accessToken,
            accessTokenPlatform = TokenManager.accessTokenPlatformCache,
            timestampSec = AppSignUtils.getTimestamp(),
        )
        return try {
            val response = NetworkModule.api.getUpRealName(params)
            if (response.code != 0) {
                return UpRealNameResult.Failure(
                    response.message.ifBlank {
                        localizedString(R.string.w14_space_real_name_request_failed, "查询失败，请稍后重试")
                    }
                )
            }
            val data = response.data ?: return UpRealNameResult.Failure(
                localizedString(R.string.w14_space_real_name_request_failed, "查询失败，请稍后重试")
            )
            val name = data.name.trim()
            val rejectTitle = data.rejectPage?.title.orEmpty().trim()
            val rejectText = data.rejectPage?.text.orEmpty().trim()
            if (name.isBlank() && rejectTitle.isBlank() && rejectText.isBlank()) {
                UpRealNameResult.Failure(
                    localizedString(R.string.w14_space_real_name_request_failed, "查询失败，请稍后重试")
                )
            } else {
                UpRealNameResult.Success(
                    UpRealNameInfo(
                        name = name,
                        rejectTitle = rejectTitle,
                        rejectText = rejectText,
                    )
                )
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            UpRealNameResult.Failure(
                localizedString(R.string.w14_space_real_name_request_failed, "查询失败，请稍后重试")
            )
        }
    }
}
