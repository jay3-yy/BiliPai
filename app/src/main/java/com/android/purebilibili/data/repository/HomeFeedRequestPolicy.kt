package com.android.purebilibili.data.repository

import com.android.purebilibili.core.network.AppSignUtils
import com.android.purebilibili.core.network.policy.HD_SIGNED_HOME_FEED_MOBI_APP
import com.android.purebilibili.core.store.HomeFeedCardStyle
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.store.TokenManager
import com.android.purebilibili.data.model.response.VideoItem
import com.android.purebilibili.feature.home.HomeFeedMergePolicy
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.Serializable
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

internal enum class HomeFeedSource(private val defaultLabel: String) {
    WEB("网页端"),
    MOBILE("手机端"),
    DESKTOP("PC 端"),;
    val label: String
        get() = when (this) {
            WEB -> R.string.settings_feed_api_web
            MOBILE -> R.string.w14_phone_short
            DESKTOP -> R.string.settings_feed_api_desktop
            else -> null
        }?.let { localizedString(it, defaultLabel) } ?: defaultLabel
}

internal fun SettingsManager.FeedSource.toHomeFeedSource(): HomeFeedSource = when (this) {
    SettingsManager.FeedSource.WEB -> HomeFeedSource.WEB
    SettingsManager.FeedSource.MOBILE -> HomeFeedSource.MOBILE
    SettingsManager.FeedSource.DESKTOP -> HomeFeedSource.DESKTOP
}

internal fun List<SettingsManager.FeedSource>.toHomeFeedSources(): List<HomeFeedSource> =
    map { it.toHomeFeedSource() }.distinct().ifEmpty { listOf(HomeFeedSource.WEB) }

internal const val HOME_DESKTOP_FEED_DEFAULT_PAGE_SIZE = 30

internal const val DEFAULT_HOME_FEED_COLUMNS = 4

/** 服务端只接受 column 1~4，≥5 返回 -400；界面列数不受限。 */
internal const val MAX_HOME_FEED_REQUEST_COLUMNS = 4

/** 官方 PegasusWindowProfile：Normal(1, 2列) / Medium(2, 3列) / Large(3, 4列)。 */
internal fun resolveFeedWindowSizeType(columns: Int): Int = when {
    columns <= 2 -> 1
    columns == 3 -> 2
    else -> 3
}

internal data class HomeFeedSourceCursors(
    val cursors: Map<HomeFeedSource, Int> = emptyMap(),
) {
    fun indexFor(source: HomeFeedSource): Int = (cursors[source] ?: 0).coerceAtLeast(0)

    fun advance(
        succeededSources: Set<HomeFeedSource>,
        nextCursors: Map<HomeFeedSource, Int> = emptyMap(),
    ): HomeFeedSourceCursors {
        if (succeededSources.isEmpty()) return this
        val updated = cursors.toMutableMap()
        succeededSources.forEach { source ->
            // 手机端用 idx 游标，其它来源仍按页码递增。
            updated[source] = nextCursors[source]?.takeIf { it > 0 } ?: (indexFor(source) + 1)
        }
        return HomeFeedSourceCursors(updated)
    }

    fun toStorageMap(): Map<String, Int> = cursors.mapKeys { it.key.name }

    companion object {
        fun fromStorageMap(raw: Map<String, Int>): HomeFeedSourceCursors {
            if (raw.isEmpty()) return HomeFeedSourceCursors()
            val mapped = buildMap {
                raw.forEach { (key, value) ->
                    HomeFeedSource.entries.firstOrNull { it.name == key }?.let { source ->
                        put(source, value.coerceAtLeast(0))
                    }
                }
            }
            return HomeFeedSourceCursors(mapped)
        }
    }
}

@Serializable
internal data class HomeStartupFeedKey(
    val mainAccountMid: Long?,
    val recommendationScope: String,
    val source: String,
    val anonymousWeb: Boolean,
    val mobileCoverColumn: Int? = null,
)

/** 来源随本次结果一起缓存、消费，不通过全局状态跨请求传递。 */
internal data class HomeFeedPage(
    val videos: List<VideoItem>,
    val sources: Set<HomeFeedSource>,
    val notice: String? = null,
    val startupFeedKey: HomeStartupFeedKey? = null,
    val succeededSources: Set<HomeFeedSource> = sources,
    val nextSourceCursors: Map<HomeFeedSource, Int> = emptyMap(),
)

/** 旧登录可能只拿到 tv/android token，缺少 android_hd 时 HD 推荐会退回手机端条数。 */
internal fun resolveHomeFeedMissingTokenNotice(
    loggedIn: Boolean,
    accessToken: String?,
    accessTokenPlatform: String,
): String? {
    if (!loggedIn) return null
    val hasToken = !accessToken.isNullOrBlank()
    if (hasToken && accessTokenPlatform == TokenManager.ACCESS_TOKEN_PLATFORM_ANDROID_HD) return null
    val hasMobileToken = hasToken && accessTokenPlatform == TokenManager.ACCESS_TOKEN_PLATFORM_ANDROID
    return if (hasMobileToken) {
        localizedString(R.string.w17_home_missing_hd_token, "当前账户缺少hd token，请重新登录")
    } else {
        localizedString(R.string.w17_home_missing_mobile_hd_token, "当前账户缺少手机token和hd token，请重新登录")
    }
}

internal fun mergeHomeFeedNotices(vararg notices: String?): String? =
    notices.mapNotNull { notice -> notice?.takeIf { it.isNotBlank() } }
        .distinct()
        .joinToString("；")
        .ifBlank { null }

/** 手机端推荐的 idx 是上一批最后一张卡的 idx（不是页码）；其它来源返回 null 走页码。 */
internal fun resolveNextHomeFeedCursor(source: HomeFeedSource, videos: List<VideoItem>): Int? {
    if (source != HomeFeedSource.MOBILE) return null
    val lastIdx = videos.lastOrNull()?.id ?: return null
    return lastIdx.takeIf { it > 0L && it <= Int.MAX_VALUE }?.toInt()
}

/** 首次进入 / 冷启动。 */
internal const val HOME_FEED_FLUSH_DEFAULT = 5
/** 下拉刷新。 */
internal const val HOME_FEED_FLUSH_PULL_DOWN = 6
/** 上滑加载更多。 */
internal const val HOME_FEED_FLUSH_PULL_UP = 8

internal fun usesWideMobileRecommendationCovers(style: HomeFeedCardStyle): Boolean =
    style != HomeFeedCardStyle.OFFICIAL

// The mobile feed selects the cover asset independently of the client's grid column count.
internal fun mobileFeedCoverColumn(wideMobileCovers: Boolean): Int =
    if (wideMobileCovers) 1 else 2

/** 官方 IndexParamInterceptor 在 feed/index 上补的页面状态参数（HD 2.5.1 / 6.5.0 一致）。 */
private fun MutableMap<String, String>.putHomeFeedOfficialParams(
    guidance: String,
    httpsUrlReq: String,
) {
    put("login_event", "0")
    put("open_event", "")
    put("banner_hash", "")
    put("interest_result", "")
    put("interest_id", "0")
    put("splash_ids", "")
    put("splash_creative_id", "0")
    put("interest_pos_ids", "")
    put("cny_info", "")
    put("clipboard_video_id", "")
    put("clipboard_unique_k", "")
    put("column_timestamp", "0")
    put("autoplay_timestamp", "0")
    put("inline_sound", "2")
    put("inline_sound_cold_state", "0")
    put("auto_refresh_state", "0")
    put("inline_danmu", "2")
    put("video_mode", "0")
    put("volume_balance", "0")
    put("network", "wifi")
    put("device_name", android.os.Build.MODEL?.takeIf { it.isNotBlank() } ?: "android")
    put("device_type", "0")
    put("guidance", guidance)
    put("https_url_req", httpsUrlReq)
}

internal fun buildSignedHomeHdCredentialFeedParams(
    pageIndex: Int,
    accessToken: String?,
    timestampSec: Long = AppSignUtils.getTimestamp(),
    columns: Int = DEFAULT_HOME_FEED_COLUMNS,
    /** 请求场景：5=首次进入，6=下拉刷新，8=上滑加载更多。 */
    flush: Int = HOME_FEED_FLUSH_DEFAULT,
): Map<String, String> {
    val params = buildMap {
        put("build", "2001100")
        put("c_locale", "zh_CN")
        put("channel", "master")
        put("column", columns.coerceIn(1, MAX_HOME_FEED_REQUEST_COLUMNS).toString())
        put("device", "pad")
        put("disable_rcmd", "0")
        put("flush", flush.toString())
        put("fnval", "976")
        put("fnver", "0")
        put("force_host", "2")
        put("fourk", "1")
        put("idx", pageIndex.toString())
        put("mobi_app", HD_SIGNED_HOME_FEED_MOBI_APP)
        put("platform", "android")
        put("player_net", "1")
        put("pull", if (flush == HOME_FEED_FLUSH_PULL_UP) "false" else "true")
        put("qn", "32")
        put("recsys_mode", "0")
        put("s_locale", "zh_CN")
        put("splash_id", "")
        put("statistics", """{"appId":5,"platform":3,"version":"2.0.1","abtest":""}""")
        put("ts", timestampSec.toString())
        put("voice_balance", "0")
        putHomeFeedOfficialParams(guidance = "0", httpsUrlReq = "0")
        if (accessToken != null) put("access_key", accessToken)
    }
    return AppSignUtils.signForAndroidHdLogin(params)
        .mapValues { (_, value) -> AppSignUtils.percentEncode(value) }
}

/** 手机端请求保留独立参数；签名必须使用颁发当前凭证的密钥。 */
internal fun buildSignedHomePhoneFeedParams(
    idx: Int,
    accessToken: String,
    platform: String,
    columns: Int = DEFAULT_HOME_FEED_COLUMNS,
    /** 请求场景：5=首次进入，6=下拉刷新，8=上滑加载更多。 */
    flush: Int = HOME_FEED_FLUSH_DEFAULT,
    timestampSec: Long = AppSignUtils.getTimestamp(),
    wideMobileCovers: Boolean = true,
): Map<String, String> {
    require(accessToken.isNotBlank()) { localizedString(R.string.w17_no_app_token, "缺少移动端登录凭证") }
    require(platform == TokenManager.ACCESS_TOKEN_PLATFORM_TV ||
        platform == TokenManager.ACCESS_TOKEN_PLATFORM_ANDROID) { localizedString(R.string.w17_home_mob_unauth, "当前授权不支持手机端推荐") }
    val android = platform == TokenManager.ACCESS_TOKEN_PLATFORM_ANDROID
    val windowSizeType = resolveFeedWindowSizeType(columns)
    // column=1 服务端只给单列 16:9 大封面，4:3 档要 column≥2 才是 small_cover_v2 的 4:3 封面。
    val minColumn = mobileFeedCoverColumn(wideMobileCovers)
    val params = buildMap {
        put("idx", idx.toString())
        put("pull", if (flush == HOME_FEED_FLUSH_PULL_UP) "false" else "true")
        put("flush", flush.toString())
        put("column", columns.coerceIn(minColumn, MAX_HOME_FEED_REQUEST_COLUMNS).toString())
        put("window_size_type", windowSizeType.toString())
        put("raw_window_size_type", windowSizeType.toString())
        put("autoplay_card", "11")
        put("access_key", accessToken)
        put("appkey", if (android) AppSignUtils.ANDROID_APP_KEY else AppSignUtils.TV_APP_KEY)
        put("ts", timestampSec.toString())
        put("mobi_app", "android")
        put("device", "android")
        put("build", "8130300")
        putHomeFeedOfficialParams(guidance = "1", httpsUrlReq = "1")
    }
    return if (android) AppSignUtils.signForAndroidApi(params) else AppSignUtils.signForTvLogin(params)
}

internal fun buildHomeDesktopFeedParams(
    idx: Int,
    refreshCount: Int = HOME_DESKTOP_FEED_DEFAULT_PAGE_SIZE,
): Map<String, String> = mapOf(
    "plat" to "1",
    "feed_version" to "V1",
    "ps" to refreshCount.coerceAtLeast(1).toString(),
    "fresh_idx" to idx.toString(),
    "fresh_type" to if (idx == 0) "0" else "4",
    "x_num" to "3",
    "y_num" to "4",
    "pc_wx_install" to "0",
    "pc_wx_gm_install" to "0",
)

internal fun mergeHomeFeedResults(
    web: Result<List<VideoItem>>,
    mobile: Result<List<VideoItem>>,
): Result<HomeFeedPage> = mergeOrderedHomeFeedResults(
    listOf(
        HomeFeedSource.MOBILE to mobile,
        HomeFeedSource.WEB to web,
    )
)

internal fun mergeOrderedHomeFeedResults(
    orderedResults: List<Pair<HomeFeedSource, Result<List<VideoItem>>>>,
): Result<HomeFeedPage> {
    orderedResults.forEach { (_, result) ->
        (result.exceptionOrNull() as? CancellationException)?.let { throw it }
    }
    if (orderedResults.isEmpty()) {
        return Result.failure(IllegalStateException(localizedString(R.string.w17_home_no_src, "未配置推荐来源")))
    }
    val succeededFeeds = mutableListOf<List<VideoItem>>()
    val succeededSources = linkedSetOf<HomeFeedSource>()
    val failedSources = linkedSetOf<HomeFeedSource>()
    var firstFailure: Throwable? = null

    orderedResults.forEach { (source, result) ->
        val videos = result.getOrNull().orEmpty()
        if (videos.isNotEmpty()) {
            succeededFeeds += videos
            succeededSources += source
        } else {
            failedSources += source
            if (firstFailure == null) {
                firstFailure = result.exceptionOrNull()
            }
        }
    }

    if (succeededFeeds.isEmpty()) {
        return Result.failure(firstFailure ?: IllegalStateException(localizedString(R.string.w17_home_feed_fail, "获取推荐流失败")))
    }

    val fallbackMessage = if (failedSources.isEmpty()) {
        null
    } else if (orderedResults.size == 2 &&
        failedSources.size == 1 &&
        succeededSources.size == 1
    ) {
        val failed = failedSources.single()
        val active = succeededSources.single()
        localizedString(R.string.w17_home_fb_one_fmt, "${failed.label}推荐不可用，当前仅使用${active.label}推荐", failed.label, active.label)
    } else {
        val failedLabels = failedSources.joinToString("、") { it.label }
        val activeLabels = succeededSources.joinToString("、") { it.label }
        localizedString(R.string.w17_home_fb_multi_fmt, "${failedLabels}推荐不可用，当前已使用${activeLabels}推荐", failedLabels, activeLabels)
    }

    return Result.success(
        HomeFeedPage(
            videos = HomeFeedMergePolicy.mergeOrderedFeeds(succeededFeeds),
            sources = succeededSources,
            notice = fallbackMessage,
            succeededSources = succeededSources,
            nextSourceCursors = orderedResults.mapNotNull { (source, result) ->
                result.getOrNull()?.let { videos -> resolveNextHomeFeedCursor(source, videos) }
                    ?.let { cursor -> source to cursor }
            }.toMap(),
        )
    )
}
