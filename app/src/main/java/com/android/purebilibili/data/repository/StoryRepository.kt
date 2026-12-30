// 文件路径: data/repository/StoryRepository.kt
package com.android.purebilibili.data.repository

import com.android.purebilibili.core.network.AccountCookieSession
import com.android.purebilibili.core.network.AppSignUtils
import com.android.purebilibili.core.network.NetworkModule
import com.android.purebilibili.core.network.TokenRefreshHelper
import com.android.purebilibili.core.network.purposeAccount
import com.android.purebilibili.core.store.AccountPurpose
import com.android.purebilibili.core.store.TokenManager
import com.android.purebilibili.data.model.response.StoryItem
import com.android.purebilibili.data.model.response.getBestAudio
import com.android.purebilibili.core.util.Logger
import kotlinx.coroutines.CancellationException

/**
 * Story 模式播放 URL 数据类
 * @param videoUrl 视频流 URL
 * @param audioUrl 音频流 URL（DASH 格式需要，durl 格式为 null）
 */
data class StoryPlayUrls(
    val videoUrl: String,
    val audioUrl: String?
)

internal fun shouldFallbackStoryToPersonalizedHome(
    accessToken: String?,
    hasWebLogin: Boolean,
    aid: Long,
    bvid: String,
): Boolean {
    return accessToken.isNullOrBlank() && hasWebLogin && aid <= 0L && bvid.isBlank()
}

internal fun buildSignedStoryFeedParams(
    displayId: Int,
    pageSize: Int,
    aid: Long = 0L,
    bvid: String = "",
    accessToken: String? = null,
    accessTokenPlatform: String = TokenManager.ACCESS_TOKEN_PLATFORM_ANDROID,
    timestampSec: Long = AppSignUtils.getTimestamp(),
): Map<String, String> {
    val normalizedDisplayId = displayId.coerceAtLeast(1)
    val normalizedPageSize = pageSize.coerceAtLeast(1)
    val normalizedBvid = bvid.trim()
    val hasToken = !accessToken.isNullOrBlank()
    val useHd = hasToken && accessTokenPlatform == TokenManager.ACCESS_TOKEN_PLATFORM_ANDROID_HD
    val useTv = hasToken && accessTokenPlatform == TokenManager.ACCESS_TOKEN_PLATFORM_TV

    val params = linkedMapOf(
        "build" to if (useHd) "2001100" else "8430300",
        "c_locale" to "zh_CN",
        "channel" to "master",
        "disable_rcmd" to "0",
        "display_id" to normalizedDisplayId.toString(),
        "fnval" to "4048",
        "fnver" to "0",
        "force_host" to "0",
        "fourk" to "1",
        "mobi_app" to if (useHd) "android_hd" else "android",
        "platform" to "android",
        "ps" to normalizedPageSize.toString(),
        "pull" to if (normalizedDisplayId <= 1) "true" else "false",
        "qn" to "32",
        "s_locale" to "zh_CN",
        "ts" to timestampSec.toString(),
    )
    if (aid > 0L) params["aid"] = aid.toString()
    if (normalizedBvid.isNotEmpty()) params["bvid"] = normalizedBvid
    if (hasToken) {
        params["access_key"] = requireNotNull(accessToken)
    }

    return when {
        useHd -> AppSignUtils.signForAndroidHdLogin(params)
        useTv -> AppSignUtils.signForTvApi(params)
        else -> AppSignUtils.signForAndroidEncodedApi(params)
    }
}

/**
 * 故事模式 (竖屏短视频) 数据仓库
 */
object StoryRepository {
    
    private const val TAG = "StoryRepository"
    
    /**
     * 获取故事流视频列表
     * @param aid 可选，从指定视频开始加载
     * @param pageSize 每页数量
     * @param displayId Story 列表页码，从 1 开始
     */
    suspend fun getStoryFeed(
        aid: Long = 0,
        bvid: String = "",
        pageSize: Int = 20,
        displayId: Int = 1
    ): Result<List<StoryItem>> {
        return try {
            TokenManager.awaitRestore()
            val account = try {
                purposeAccount(AccountPurpose.RECOMMENDATION)
            } catch (e: java.io.IOException) {
                return Result.failure(e)
            }
            val token: String?
            val platform: String
            val hasWebLogin: Boolean
            val session: AccountCookieSession
            if (account != null) {
                token = account.accessToken.takeIf { it.isNotBlank() }
                platform = account.accessTokenPlatform
                hasWebLogin = account.sessData.isNotBlank()
                session = AccountCookieSession.from(account)
            } else {
                val mainState = synchronized(TokenManager) {
                    Triple(
                        TokenManager.accessTokenCache?.takeIf { it.isNotBlank() },
                        TokenManager.accessTokenPlatformCache,
                        !TokenManager.sessDataCache.isNullOrBlank(),
                    )
                }
                token = mainState.first
                platform = mainState.second
                hasWebLogin = mainState.third
                session = AccountCookieSession.main()
            }

            if (shouldFallbackStoryToPersonalizedHome(token, hasWebLogin, aid, bvid)) {
                Logger.d(TAG, "已登录但缺少移动端 access_key，回退个性化推荐流避免返回游客冷启动内容")
                return Result.failure(IllegalStateException("missing mobile access_key for personalized story feed"))
            }

            var response = NetworkModule.storyApi.getStoryFeedSigned(
                params = buildSignedStoryFeedParams(
                    displayId = displayId,
                    pageSize = pageSize,
                    aid = aid,
                    bvid = bvid,
                    accessToken = token,
                    accessTokenPlatform = platform,
                ),
                accountSession = session,
            )

            // 主账号 TV token 过期时续期一次并重试，与首页移动端推荐链路一致。
            if (response.code == -101 && account == null &&
                token != null && platform == TokenManager.ACCESS_TOKEN_PLATFORM_TV
            ) {
                val context = NetworkModule.appContext
                if (context != null && TokenRefreshHelper.refresh(context)) {
                    val refreshedToken = TokenManager.accessTokenCache.orEmpty()
                    if (refreshedToken.isNotBlank() && refreshedToken != token) {
                        response = NetworkModule.storyApi.getStoryFeedSigned(
                            params = buildSignedStoryFeedParams(
                                displayId = displayId,
                                pageSize = pageSize,
                                aid = aid,
                                bvid = bvid,
                                accessToken = refreshedToken,
                                accessTokenPlatform = platform,
                            ),
                            accountSession = session,
                        )
                    }
                }
            }

            if (response.code == 0 && response.data != null) {
                val checkedResponseData = requireNotNull(response.data)
                val items = checkedResponseData.items ?: emptyList()
                Logger.d(TAG, " 获取故事流成功: ${items.size} 条视频 (personalized=${token != null})")
                Result.success(items)
            } else {
                Logger.e(TAG, " 获取故事流失败: code=${response.code}, msg=${response.message}")
                Result.failure(Exception("获取失败: ${response.message}"))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Logger.e(TAG, " 获取故事流异常", e)
            Result.failure(e)
        }
    }
    
    /**
     * 获取视频播放 URL (通过 bvid)
     * @param bvid 视频 BV 号
     * @param cid 视频 CID
     */
    suspend fun getVideoPlayUrl(bvid: String, cid: Long): String? {
        if (bvid.isEmpty()) {
            Logger.e(TAG, " bvid 为空，无法获取播放 URL")
            return null
        }
        return try {
            // 复用 VideoRepository 的播放 URL 获取逻辑
            val playData = VideoRepository.getPlayUrlData(bvid, cid, 80)
            extractPlayUrls(playData)?.videoUrl
        } catch (e: Exception) {
            Logger.e(TAG, " 获取播放 URL 异常", e)
            null
        }
    }
    
    /**
     * 获取视频和音频播放 URL (通过 aid) - 用于 Story 模式
     * @param aid 视频 AV 号
     * @param cid 视频 CID
     * @return StoryPlayUrls 包含视频和音频 URL，如果失败返回 null
     */
    suspend fun getVideoPlayUrlByAid(aid: Long, cid: Long): StoryPlayUrls? {
        if (aid <= 0 || cid <= 0) {
            Logger.e(TAG, " aid=$aid 或 cid=$cid 无效")
            return null
        }
        return try {
            Logger.d(TAG, " 获取播放 URL: aid=$aid, cid=$cid")
            
            // 使用 Legacy API 通过 aid 获取播放地址（跟随播放账号，确保大会员权益生效）
            val response = NetworkModule.playbackApi().getPlayUrlByAid(aid = aid, cid = cid)
            
            if (response.code == 0 && response.data != null) {
                val checkedResponseData = requireNotNull(response.data)
                val urls = extractPlayUrls(checkedResponseData)
                if (urls != null) {
                    Logger.d(TAG, " 获取播放 URL 成功: video=${urls.videoUrl.take(50)}..., hasAudio=${urls.audioUrl != null}")
                    return urls
                }
            }
            
            Logger.e(TAG, " 获取播放 URL 失败: code=${response.code}")
            null
        } catch (e: Exception) {
            Logger.e(TAG, " 获取播放 URL 异常", e)
            null
        }
    }
    
    /**
     * 从 PlayUrlData 中提取视频和音频播放地址
     */
    private fun extractPlayUrls(playData: com.android.purebilibili.data.model.response.PlayUrlData?): StoryPlayUrls? {
        if (playData == null) return null
        
        // 优先取 durl (MP4) - 音视频合一，无需单独音频流
        val durlUrl = playData.durl?.firstOrNull()?.getValidUrl()
        if (!durlUrl.isNullOrEmpty()) {
            Logger.d(TAG, " durl URL (音视频合一): ${durlUrl.take(50)}...")
            return StoryPlayUrls(videoUrl = durlUrl, audioUrl = null)
        }
        
        // 降级到 DASH 格式 - 需要分别获取视频和音频流
        val dash = playData.dash
        if (dash != null) {
            val videoUrl = dash.video.firstOrNull()?.getValidUrl()
            val audioUrl = dash.getBestAudio()?.getValidUrl()
            
            if (!videoUrl.isNullOrEmpty()) {
                Logger.d(TAG, " DASH video URL: ${videoUrl.take(50)}...")
                if (!audioUrl.isNullOrEmpty()) {
                    Logger.d(TAG, " DASH audio URL: ${audioUrl.take(50)}...")
                } else {
                    Logger.w(TAG, "⚠️ DASH 格式但无音频流")
                }
                return StoryPlayUrls(videoUrl = videoUrl, audioUrl = audioUrl)
            }
        }
        
        Logger.e(TAG, " 无法获取播放 URL")
        return null
    }
}
