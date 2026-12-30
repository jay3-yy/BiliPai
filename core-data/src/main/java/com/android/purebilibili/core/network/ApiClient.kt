// 文件路径: core/network/ApiClient.kt
package com.android.purebilibili.core.network

import android.content.Context
import com.android.purebilibili.core.network.policy.isHdSignedHomeFeedRequest
import com.android.purebilibili.core.network.policy.shouldEnableTrustAllCertificates
import com.android.purebilibili.core.store.TokenManager
import com.android.purebilibili.core.store.AccountSessionStore
import com.android.purebilibili.core.store.StoredAccountSession
import com.android.purebilibili.data.model.response.*
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.http.FieldMap
import retrofit2.http.FormUrlEncoded
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Headers
import retrofit2.http.POST
import retrofit2.http.Query
import retrofit2.http.QueryMap
import java.net.Proxy
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.UUID
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

const val BANGUMI_PLAY_URL_PATH = "pgc/player/web/v2/playurl"
const val BANGUMI_PLAY_URL_LEGACY_PATH = "pgc/player/web/playurl"
const val FORCE_COOKIE_HEADER = "X-BiliPai-Force-Cookie"

private const val HOME_FEED_FP =
    "1111111111111111111111111111111111111111111111111111111111111111"
private const val HOME_FEED_SESSION_ID = "11111111"

fun applyForcedCookieHeader(request: okhttp3.Request): okhttp3.Request {
    val forcedCookie = request.header(FORCE_COOKIE_HEADER) ?: return request
    return request.newBuilder()
        .header("Cookie", forcedCookie)
        .removeHeader(FORCE_COOKIE_HEADER)
        .build()
}

private class AppSessionCookieJar : okhttp3.CookieJar {
    private val cookieStore = mutableMapOf<String, List<okhttp3.Cookie>>()

    @Synchronized
    override fun saveFromResponse(url: okhttp3.HttpUrl, cookies: List<okhttp3.Cookie>) {
        if (url.host == "bilibili.com" || url.host.endsWith(".bilibili.com")) return
        val incoming = cookies.map { it.name }.toSet()
        cookieStore[url.host] = cookieStore[url.host].orEmpty().filterNot { it.name in incoming } + cookies
    }

    @Synchronized
    override fun loadForRequest(url: okhttp3.HttpUrl): List<okhttp3.Cookie> {
        if (url.host == "bilibili.com" || url.host.endsWith(".bilibili.com")) return emptyList()
        return cookieStore[url.host].orEmpty().filter { it.matches(url) && it.expiresAt > System.currentTimeMillis() }
    }

    @Synchronized
    fun clear() = cookieStore.clear()
}

/**
 * Bilibili 主 API 接口
 * 
 * 功能模块分区:
 * - 用户信息 (L30-45): getNavInfo, getNavStat, getHistoryList, getFavFolders, getFavoriteList
 * - 推荐/热门 (L50-70): getRecommendParams, getPopularVideos, getRegionVideos
 * - 直播 (L75-140): getLiveList, getFollowedLive, getLivePlayUrl 等
 * - 视频播放 (L145-185): getVideoInfo, getPlayUrl, getDanmakuXml 等
 * - 评论 (L195-225): getReplyList, getEmotes, getReplyReply
 * - 用户交互 (L230-295): 点赞/投币/收藏/关注 等
 * - 稍后再看 (L300-320): getWatchLaterList, addToWatchLater, deleteFromWatchLater
 */
interface BilibiliApi {
    @GET("x/member/web/coin/log")
    suspend fun getAccountCoinLedger(
        @Header(FORCE_COOKIE_HEADER) cookie: String,
        @Query("jsonp") jsonp: String = "jsonp",
        @Query("web_location") webLocation: String = "333.33",
    ): AccountLedgerResponse

    @GET("x/member/web/exp/log")
    suspend fun getAccountExperienceLedger(
        @Header(FORCE_COOKIE_HEADER) cookie: String,
        @Query("jsonp") jsonp: String = "jsonp",
        @Query("web_location") webLocation: String = "333.33",
    ): AccountLedgerResponse

    @GET("x/relation/tags")
    suspend fun getSortableFollowGroups(
        @Header(FORCE_COOKIE_HEADER) cookie: String,
    ): FollowGroupOrderResponse

    @FormUrlEncoded
    @POST("x/relation/tags/update_sort")
    suspend fun updateFollowGroupOrder(
        @FieldMap fields: Map<String, String>,
        @Header(FORCE_COOKIE_HEADER) cookie: String,
        @Query("x-bili-device-req-json") device: String = "{\"platform\":\"web\",\"device\":\"pc\",\"spmid\":\"333.1387\"}",
    ): FollowGroupOrderSaveResponse

    @GET("x/space/acc/relation")
    suspend fun getFanRelationship(
        @Query("mid") mid: Long,
        @Header(FORCE_COOKIE_HEADER) cookie: String,
    ): FanRelationshipResponse

    @FormUrlEncoded
    @POST("x/relation/modify")
    suspend fun removeAccountFan(
        @FieldMap fields: Map<String, String>,
        @Header(FORCE_COOKIE_HEADER) cookie: String,
    ): FanRemovalResponse

    @GET("https://passport.bilibili.com/x/safecenter/user_login_devices")
    suspend fun getAccountLoginDevices(
        @QueryMap params: Map<String, String>,
        @Header(FORCE_COOKIE_HEADER) cookie: String,
    ): AccountLoginDevicesResponse

    @GET("x/member/web/login/log")
    suspend fun getAccountLoginRecords(
        @Header(FORCE_COOKIE_HEADER) cookie: String,
        @Query("jsonp") jsonp: String = "jsonp",
        @Query("web_location") webLocation: String = "333.33",
    ): AccountLoginRecordsResponse

    @GET("x/space/setting/app")
    suspend fun getSpacePrivacy(
        @Query("mid") mid: Long,
        @Header(FORCE_COOKIE_HEADER) cookie: String,
    ): SpacePrivacyResponse

    @FormUrlEncoded
    @POST("x/space/privacy/batch/modify")
    suspend fun updateSpacePrivacy(
        @FieldMap fields: Map<String, String>,
        @Header(FORCE_COOKIE_HEADER) cookie: String,
    ): SpacePrivacySaveResponse

    @FormUrlEncoded
    @POST("x/esports/grade/player")
    suspend fun submitLiveMatchGrade(
        @FieldMap fields: Map<String, String>,
        @Header(FORCE_COOKIE_HEADER) cookie: String,
    ): BaseResponse

    @FormUrlEncoded
    @POST("x/v2/reply/add")
    suspend fun addLiveMatchGradeComment(
        @FieldMap fields: Map<String, String>,
        @Header(FORCE_COOKIE_HEADER) cookie: String,
    ): AddReplyResponse

    @GET("x/esports/grade/info")
    suspend fun getLiveMatchGrades(
        @Query("cid") contestId: Long,
        @Query("bo") game: Int,
        @Header(FORCE_COOKIE_HEADER) cookie: String? = null,
    ): LiveMatchGradesResponse

    @GET("x/esports/match/search/filter")
    suspend fun getLiveMatchSeasons(@Query("gid") gameId: Int): LiveMatchSeasonsResponse

    @GET("x/esports/season/series/match/list")
    suspend fun getLiveMatchSeason(@Query("sid") seasonId: Long): LiveMatchSeasonResponse

    @GET("x/esports/match/search/list")
    suspend fun getLiveMatchSeasonSchedule(
        @Query("sids") seasonId: Long,
        @Query("pn") page: Int,
        @Query("ps") pageSize: Int = 30,
    ): LiveMatchScheduleResponse

    @GET("x/esports/match/info")
    suspend fun getMatchInfo(
        @Query("cid") contestId: Long,
        @Query("platform") platform: Int = 2,
    ): MatchInfoResponse

    @GET("x/esports/match/search/game/list")
    suspend fun getLiveMatchGames(): LiveMatchGamesResponse

    @GET("x/esports/match/search/list")
    suspend fun getLiveMatchSchedule(
        @Query("gid") gameId: Int,
        @Query("stime") startTime: Long,
        @Query("etime") endTime: Long,
        @Query("pn") page: Int,
        @Query("ps") pageSize: Int = 30,
    ): LiveMatchScheduleResponse

    @POST("x/internal/gaia-gateway/ExClimbWuzhi")
    suspend fun activateSessionBuvid(@retrofit2.http.Body payload: Map<String, String>): SimpleApiResponse

    // ==================== 用户信息模块 ====================
    @GET("x/web-interface/zone")
    suspend fun getIpZone(): IpLocationResponse

    @GET("x/web-interface/nav")
    suspend fun getNavInfo(): NavResponse

    @POST("https://api.bilibili.com/bapis/bilibili.api.ticket.v1.Ticket/GenWebTicket")
    suspend fun getWebTicket(
        @Query("key_id") keyId: String,
        @Query("hexsign") hexsign: String,
        @Query("context[ts]") timestamp: Long,
        @Query("csrf") csrf: String,
    ): WebTicketResponse

    @GET("x/web-interface/nav/stat")
    suspend fun getNavStat(): NavStatResponse

    @GET("x/member/web/account")
    suspend fun getMemberAccount(): MemberAccountResponse

    @GET("x/member/app/up/realname")
    suspend fun getUpRealName(@QueryMap params: Map<String, String>): UpRealNameResponse

    @retrofit2.http.FormUrlEncoded
    @POST("x/member/web/sign/update")
    suspend fun updateMemberSign(
        @retrofit2.http.Field("user_sign") userSign: String,
        @retrofit2.http.Field("csrf") csrf: String,
        @retrofit2.http.Header(FORCE_COOKIE_HEADER) cookie: String
    ): ProfileUpdateResponse

    @retrofit2.http.FormUrlEncoded
    @POST("x/member/app/{field}/update")
    suspend fun updateMemberAppProfile(
        @retrofit2.http.Path("field") field: String,
        @retrofit2.http.FieldMap fields: Map<String, String>,
        @retrofit2.http.Header(FORCE_COOKIE_HEADER) cookie: String,
        @retrofit2.http.Header("User-Agent") userAgent: String
    ): ProfileUpdateResponse

    @retrofit2.http.Multipart
    @POST("x/member/web/face/update")
    suspend fun updateMemberAvatar(
        @Query("csrf") csrf: String,
        @retrofit2.http.Part("dopost") action: okhttp3.RequestBody,
        @retrofit2.http.Part("DisplayRank") displayRank: okhttp3.RequestBody,
        @retrofit2.http.Part face: okhttp3.MultipartBody.Part,
        @retrofit2.http.Header(FORCE_COOKIE_HEADER) cookie: String
    ): ProfileUpdateResponse

    //  [New] 获取用户卡片信息 (轻量级用户信息)
    @GET("x/web-interface/card")
    suspend fun getUserCard(
        @Query("mid") mid: Long,
        @Query("photo") photo: Boolean = true
    ): UserCardResponse

    @GET("x/web-interface/card")
    suspend fun getUserCardRaw(
        @Query("mid") mid: Long,
        @Query("photo") photo: Boolean = true
    ): okhttp3.ResponseBody

    @GET("x/note/list/archive")
    suspend fun getPrivateVideoNoteIds(
        @Query("oid") oid: Long,
        @Query("oid_type") oidType: Int = 0,
        @Query("csrf") csrf: String? = null
    ): VideoNoteArchiveListResponse

    @GET("x/note/info")
    suspend fun getPrivateVideoNoteInfo(
        @Query("oid") oid: Long,
        @Query("oid_type") oidType: Int = 0,
        @Query("note_id") noteId: String
    ): VideoNoteInfoResponse

    @GET("x/note/is_forbid")
    suspend fun getVideoNoteForbidState(
        @Query("aid") aid: Long
    ): VideoNoteForbidResponse

    @retrofit2.http.FormUrlEncoded
    @POST("x/note/add")
    suspend fun saveVideoNote(
        @retrofit2.http.FieldMap fields: Map<String, String>
    ): VideoNoteSaveResponse

    @retrofit2.http.FormUrlEncoded
    @POST("x/note/del")
    suspend fun deleteVideoNote(
        @retrofit2.http.Field("oid") oid: Long,
        @retrofit2.http.Field("note_id") noteId: String,
        @retrofit2.http.Field("csrf") csrf: String
    ): SimpleApiResponse

    @GET("x/note/publish/list/archive")
    suspend fun getPublicVideoNoteList(
        @Query("oid") oid: Long,
        @Query("oid_type") oidType: Int = 0,
        @Query("ps") pageSize: Int = 10,
        @Query("pn") pageNumber: Int = 1
    ): PublicVideoNoteListResponse

    @GET("x/note/publish/info")
    suspend fun getPublicVideoNoteInfo(
        @Query("cvid") cvid: Long
    ): PublicVideoNoteInfoResponse

    @GET("x/web-interface/history/cursor")
    suspend fun getHistoryList(
        @Query("ps") ps: Int = 30,
        @Query("max") max: Long? = null,            //  游标: 上一页最后一条的 oid
        @Query("view_at") viewAt: Long? = null,     //  游标: 上一页最后一条的 view_at
        @Query("business") business: String? = null, //  null=省略该参数
        @Query("type") type: String? = null,        //  all/archive/live/article；null=省略
        @retrofit2.http.Tag session: AccountCookieSession? = null,
        @retrofit2.http.Header("Cache-Control") cacheControl: String? = null,
    ): HistoryResponse

    @GET("x/web-interface/history/search")
    suspend fun searchHistory(
        @Query("pn") page: Int = 1,
        @Query("keyword") keyword: String,
        @Query("business") business: String = "all",
    ): HistoryResponse

    @retrofit2.http.FormUrlEncoded
    @POST("x/v2/history/report")
    suspend fun reportHistory(
        @retrofit2.http.FieldMap fields: Map<String, String>,
        @retrofit2.http.Tag session: AccountCookieSession? = null,
    ): SimpleApiResponse

    @retrofit2.http.FormUrlEncoded
    @POST("x/v2/history/delete")
    suspend fun deleteHistoryItem(
        @retrofit2.http.Field("kid") kid: String,
        @retrofit2.http.Field("csrf") csrf: String
    ): SimpleApiResponse

    @retrofit2.http.FormUrlEncoded
    @POST("x/v2/history/clear")
    suspend fun clearHistory(
        @retrofit2.http.Field("csrf") csrf: String
    ): SimpleApiResponse

    @retrofit2.http.FormUrlEncoded
    @POST("x/v2/history/shadow/set")
    suspend fun setHistoryShadow(
        @retrofit2.http.Field("switch") shadowSwitch: Boolean,
        @retrofit2.http.Field("csrf") csrf: String
    ): SimpleApiResponse

    @GET("x/v2/history/shadow")
    suspend fun getHistoryShadow(): HistoryShadowResponse

    @GET("x/v3/fav/folder/created/list-all")
    suspend fun getFavFolders(
        @Query("up_mid") mid: Long,
        @Query("type") type: Int? = null,
        @Query("rid") rid: Long? = null,
        @Query("web_location") webLocation: String = "333.1387"
    ): FavFolderResponse

    @GET("x/v3/fav/folder/info")
    suspend fun getFavFolderInfo(
        @Query("media_id") mediaId: Long,
    ): FavoriteInfoResponse

    @GET("x/v3/fav/folder/collected/list")
    suspend fun getCollectedFavFolders(
        @Query("up_mid") mid: Long,
        @Query("pn") pn: Int = 1,
        @Query("ps") ps: Int = 20,
        @Query("platform") platform: String = "web"
    ): FavFolderResponse

    // 普通收藏夹使用完整 media_id；UGC 合集订阅使用 favoriteSeason 的 season_id。
    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("x/v3/fav/folder/fav")
    suspend fun favoriteFolder(
        @retrofit2.http.Field("media_id") mediaId: Long,
        @retrofit2.http.Field("csrf") csrf: String,
    ): SimpleApiResponse

    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("x/v3/fav/folder/unfav")
    suspend fun unfavoriteFolder(
        @retrofit2.http.Field("media_id") mediaId: Long,
        @retrofit2.http.Field("csrf") csrf: String,
    ): SimpleApiResponse

    // [新增] 创建收藏夹
    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("x/v3/fav/folder/add")
    suspend fun createFavFolder(
        @retrofit2.http.Field("title") title: String,
        @retrofit2.http.Field("intro") intro: String = "",
        @retrofit2.http.Field("privacy") privacy: Int = 0, // 0:公开, 1:私密
        @retrofit2.http.Field("cover") cover: String = "",
        @retrofit2.http.Field("csrf") csrf: String,
        @retrofit2.http.Tag accountSession: AccountCookieSession? = null,
    ): SimpleApiResponse

    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("x/v3/fav/folder/edit")
    suspend fun editFavFolder(
        @retrofit2.http.Field("media_id") mediaId: Long,
        @retrofit2.http.Field("title") title: String,
        @retrofit2.http.Field("intro") intro: String = "",
        @retrofit2.http.Field("privacy") privacy: Int = 0,
        @retrofit2.http.Field("cover") cover: String = "",
        @retrofit2.http.Field("csrf") csrf: String,
    ): SimpleApiResponse

    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("x/v3/fav/folder/del")
    suspend fun deleteFavFolders(
        @retrofit2.http.Field("media_ids") mediaIds: String,
        @retrofit2.http.Field("platform") platform: String = "web",
        @retrofit2.http.Field("csrf") csrf: String,
    ): SimpleApiResponse

    @GET("x/v3/fav/resource/list")
    suspend fun getFavoriteList(
        @Query("media_id") mediaId: Long,
        @Query("pn") pn: Int = 1,
        @Query("ps") ps: Int = 20,
        @Query("keyword") keyword: String = "",
        @Query("order") order: String = "mtime",
        // 文档：type 0=当前收藏夹，1=全部；tid 0=全部分区；ps 定义域 1-20
        @Query("type") type: Int = 0,
        @Query("tid") tid: Int = 0,
        @Query("platform") platform: String = "web"
    ): FavoriteResourceResponse

    @GET("x/space/like/video")
    suspend fun getLikedVideos(
        @Query("vmid") mid: Long,
        @Query("pn") page: Int = 1,
        @Query("ps") pageSize: Int = 20,
    ): LikedVideosResponse

    @GET("x/space/fav/season/list")
    suspend fun getFavoriteSeasonList(
        @Query("season_id") seasonId: Long,
        @Query("pn") pn: Int = 1,
        @Query("ps") ps: Int = 20
    ): FavoriteResourceResponse

    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("x/v3/fav/resource/sort")
    suspend fun sortFavResources(
        @retrofit2.http.Field("media_id") mediaId: Long,
        @retrofit2.http.Field("sort") sort: String,
        @retrofit2.http.Field("csrf") csrf: String,
        @retrofit2.http.Tag accountSession: AccountCookieSession,
    ): SimpleApiResponse

    // [新增] 批量删除收藏资源 (取消收藏)
    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("x/v3/fav/resource/batch-del")
    suspend fun batchDelFavResource(
        @retrofit2.http.Field("media_id") mediaId: Long,
        @retrofit2.http.Field("resources") resources: String, // 格式: oid:type (e.g. "123456:2")
        @retrofit2.http.Field("csrf") csrf: String
    ): SimpleApiResponse

    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("x/v3/fav/resource/copy")
    suspend fun copyFavResources(
        @retrofit2.http.Field("src_media_id") sourceMediaId: Long,
        @retrofit2.http.Field("tar_media_id") targetMediaId: Long,
        @retrofit2.http.Field("mid") mid: Long,
        @retrofit2.http.Field("resources") resources: String,
        @retrofit2.http.Field("platform") platform: String = "web",
        @retrofit2.http.Field("csrf") csrf: String,
    ): SimpleApiResponse

    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("x/v3/fav/resource/move")
    suspend fun moveFavResources(
        @retrofit2.http.Field("src_media_id") sourceMediaId: Long,
        @retrofit2.http.Field("tar_media_id") targetMediaId: Long,
        @retrofit2.http.Field("mid") mid: Long,
        @retrofit2.http.Field("resources") resources: String,
        @retrofit2.http.Field("platform") platform: String = "web",
        @retrofit2.http.Field("csrf") csrf: String,
    ): SimpleApiResponse

    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("x/v3/fav/resource/clean")
    suspend fun cleanInvalidFavResource(
        @retrofit2.http.Field("media_id") mediaId: Long,
        @retrofit2.http.Field("csrf") csrf: String
    ): SimpleApiResponse

    @GET("x/polymer/web-dynamic/v1/opus/feed/fav")
    suspend fun getFavoriteArticles(
        @Query("page_size") pageSize: Int = 20,
        @Query("page") page: Int = 1,
    ): com.android.purebilibili.data.model.response.FavoriteArticleResponse

    @GET("x/note/list")
    suspend fun getFavoriteNotes(
        @Query("pn") page: Int = 1,
        @Query("ps") pageSize: Int = 10,
        @Query("csrf") csrf: String,
    ): com.android.purebilibili.data.model.response.FavoriteNoteResponse

    @GET("x/note/publish/list/user")
    suspend fun getPublishedFavoriteNotes(
        @Query("pn") page: Int = 1,
        @Query("ps") pageSize: Int = 10,
        @Query("csrf") csrf: String,
    ): com.android.purebilibili.data.model.response.FavoriteNoteResponse

    @GET("x/topic/web/fav/list")
    suspend fun getFavoriteTopics(
        @Query("page_size") pageSize: Int = 24,
        @Query("page_num") page: Int = 1,
        @Query("web_location") webLocation: String = "333.1387",
    ): com.android.purebilibili.data.model.response.FavoriteTopicResponse

    @GET("pugv/app/web/favorite/page")
    suspend fun getFavoriteCourses(
        @Query("mid") mid: Long,
        @Query("ps") pageSize: Int = 20,
        @Query("pn") page: Int = 1,
        @Query("web_location") webLocation: String = "333.1387",
    ): com.android.purebilibili.data.model.response.FavoriteCourseResponse

    @retrofit2.http.POST("x/community/cosmo/interface/simple_action")
    suspend fun favoriteOpusAction(
        @Query("csrf") csrf: String,
        @retrofit2.http.Body body: kotlinx.serialization.json.JsonObject,
        @retrofit2.http.Tag accountSession: AccountCookieSession? = null,
    ): SimpleApiResponse

    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("x/article/favorites/del")
    suspend fun deleteFavoriteArticle(
        @retrofit2.http.Field("id") id: Long,
        @retrofit2.http.Field("csrf") csrf: String,
    ): SimpleApiResponse

    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("x/note/del")
    suspend fun deleteFavoriteNote(
        @retrofit2.http.Field("note_ids") noteIds: String,
        @retrofit2.http.Field("csrf") csrf: String,
    ): SimpleApiResponse

    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("x/note/publish/del")
    suspend fun deletePublishedFavoriteNote(
        @retrofit2.http.Field("note_ids") noteIds: String,
        @retrofit2.http.Field("csrf") csrf: String,
    ): SimpleApiResponse

    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("x/topic/fav/sub/cancel")
    suspend fun deleteFavoriteTopic(
        @retrofit2.http.Field("topic_id") topicId: Long,
        @retrofit2.http.Field("csrf") csrf: String,
    ): SimpleApiResponse

    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("pugv/app/web/favorite/del")
    suspend fun deleteFavoriteCourse(
        @retrofit2.http.Field("season_id") seasonId: Long,
        @retrofit2.http.Field("csrf") csrf: String,
    ): SimpleApiResponse

    // ==================== 推荐/热门模块 ====================
    @GET("x/web-interface/wbi/index/top/feed/rcmd")
    suspend fun getRecommendParams(@QueryMap params: Map<String, String>): RecommendResponse
    
    //  移动端推荐流 API (需要 access_token + appkey 签名)
    @GET("https://app.bilibili.com/x/v2/feed/index")
    suspend fun getMobileFeed(@QueryMap params: Map<String, String>, @retrofit2.http.Tag accountSession: AccountCookieSession? = null): MobileFeedResponse

    // 保留签名使用的百分号编码，避免 Retrofit 二次编码。
    @GET("https://app.bilibili.com/x/v2/feed/index")
    suspend fun getMobileFeedEncoded(
        @QueryMap(encoded = true) params: @JvmSuppressWildcards Map<String, String>,
        @retrofit2.http.Tag accountSession: AccountCookieSession? = null
    ): MobileFeedResponse

    // 官方 App 详情接口，响应带 cover43（4:3 封面素材）。
    @GET("https://app.bilibili.com/x/v2/view")
    suspend fun getAppVideoDetail(@QueryMap params: Map<String, String>): AppVideoDetailResponse

    @retrofit2.http.Headers("Cache-Control: no-cache, no-store")
    @GET("https://app.bilibili.com/x/feed/dislike")
    suspend fun submitMobileFeedDislike(
        @QueryMap params: Map<String, String>,
        @retrofit2.http.Tag accountSession: AccountCookieSession? = null
    ): SimpleApiResponse
    
    @GET("x/web-interface/popular")
    suspend fun getPopularVideos(
        @Query("pn") pn: Int = 1,
        @Query("ps") ps: Int = 20
    ): PopularResponse  //  使用专用响应类型

    @GET("pgc/web/rank/list")
    suspend fun getPgcRanking(@QueryMap params: Map<String, String>): kotlinx.serialization.json.JsonObject

    @GET("pgc/season/rank/web/list")
    suspend fun getPgcSeasonRanking(@QueryMap params: Map<String, String>): kotlinx.serialization.json.JsonObject

    @GET("x/web-interface/ranking/v2")
    suspend fun getRankingVideos(
        @QueryMap params: Map<String, String>
    ): RankingResponse

    @GET("x/web-interface/popular/precious")
    suspend fun getPopularPreciousVideos(): PopularPreciousResponse

    @GET("x/web-interface/popular/series/list")
    suspend fun getWeeklySeriesList(): PopularSeriesListResponse

    @GET("x/web-interface/popular/series/one")
    suspend fun getWeeklySeriesVideos(
        @Query("number") number: Int
    ): PopularSeriesOneResponse
    
    //  [修复] 分区视频 - 使用 dynamic/region API 返回完整 stat（包含播放量）
    // 原 newlist API 不返回 stat 数据
    @GET("x/web-interface/dynamic/region")
    suspend fun getRegionVideos(
        @Query("rid") rid: Int,    // 分区 ID (如 4=游戏, 36=知识, 188=科技)
        @Query("pn") pn: Int = 1,
        @Query("ps") ps: Int = 30
    ): DynamicRegionResponse

    /** Legacy region feed used by the 资讯 main region, which is not exposed
     * consistently by dynamic/region on current Bilibili responses. */
    @GET("x/web-interface/newlist")
    suspend fun getLegacyRegionVideos(
        @Query("rid") rid: Int,
        @Query("pn") pn: Int = 1,
        @Query("ps") ps: Int = 30
    ): RegionVideosResponse
    
    // ==================== 直播模块 ====================
    // 直播列表 - 使用 v3 API (经测试确认可用)
    @GET("https://api.live.bilibili.com/room/v3/area/getRoomList")
    suspend fun getLiveList(
        @Query("parent_area_id") parentAreaId: Int = 0,  // 0=全站
        @Query("area_id") areaId: Int = 0,
        @Query("page") page: Int = 1,
        @Query("page_size") pageSize: Int = 30,
        @Query("sort_type") sortType: String = "online"  // 按人气排序
    ): LiveResponse

    @GET("https://api.live.bilibili.com/xlive/web-interface/v1/webMain/getMoreRecList")
    suspend fun getLiveRecommendList(
        @Query("platform") platform: String = "web",
        @Query("web_location") webLocation: String = "333.1007"
    ): LiveRecommendResponse
    
    //  [新增] 获取关注的直播 - 需要登录
    @GET("https://api.live.bilibili.com/xlive/web-ucenter/user/following")
    suspend fun getFollowedLive(
        @Query("page") page: Int = 1,
        @Query("page_size") pageSize: Int = 9,
        @Query("ignoreRecord") ignoreRecord: Int = 1,
        @Query("hit_ab") hitAb: Boolean = true
    ): FollowedLiveResponse
    
    //  [新增] 获取直播分区列表
    @GET("https://api.live.bilibili.com/room/v1/Area/getList")
    suspend fun getLiveAreaList(): LiveAreaListResponse

    @GET("https://api.live.bilibili.com/room/v1/Area/getList")
    suspend fun getLiveAreaNavigation(@QueryMap params: Map<String, String>): LiveAreaNavigationResponse

    @GET("https://api.live.bilibili.com/xlive/app-interface/v2/second/get_fav_tag")
    suspend fun getLiveFavoriteTagsRaw(@QueryMap params: Map<String, String>): okhttp3.ResponseBody

    @FormUrlEncoded
    @POST("https://api.live.bilibili.com/xlive/app-interface/v2/second/set_fav_tag")
    suspend fun setLiveFavoriteTagsRaw(@FieldMap params: Map<String, String>): okhttp3.ResponseBody
    
    //  [新增] 分区推荐直播列表 (xlive API)
    @GET("https://api.live.bilibili.com/xlive/web-interface/v1/second/getList")
    suspend fun getLiveSecondAreaList(
        @Query("platform") platform: String = "web",
        @Query("parent_area_id") parentAreaId: Int,
        @Query("area_id") areaId: Int = 0,
        @Query("page") page: Int = 1,
        @Query("sort_type") sortType: String = "online"
    ): LiveSecondAreaResponse

    // BiliPai-aligned app live home feed
    @GET("https://api.live.bilibili.com/xlive/app-interface/v2/index/feed")
    suspend fun getLiveFeedIndex(
        @QueryMap params: Map<String, String>
    ): com.android.purebilibili.data.model.response.LiveFeedIndexResponse

    @GET("https://api.live.bilibili.com/xlive/app-interface/v2/index/feedback")
    suspend fun submitLiveFeedFeedback(@QueryMap params: Map<String, String>): SimpleApiResponse

    @GET("https://api.live.bilibili.com/xlive/app-interface/v2/search_live")
    suspend fun searchLiveApp(
        @QueryMap params: Map<String, String>,
    ): com.android.purebilibili.data.model.response.LiveAppSearchResponse

    // BiliPai-aligned app second-area list (supports new_tags sort chips)
    @GET("https://api.live.bilibili.com/xlive/app-interface/v2/second/getList")
    suspend fun getLiveAppSecondList(
        @QueryMap params: Map<String, String>
    ): com.android.purebilibili.data.model.response.LiveAppSecondListResponse
    
    //  [新增] 获取直播间初始化信息 (真实房间号)
    @GET("https://api.live.bilibili.com/room/v1/Room/room_init")
    suspend fun getLiveRoomInit(
        @Query("id") roomId: Long
    ): LiveRoomInitResponse
    
    //  [新增] 获取直播间详细信息 (含主播信息)
    @GET("https://api.live.bilibili.com/xlive/web-room/v1/index/getInfoByRoom")
    suspend fun getLiveRoomDetail(
        @Query("room_id") roomId: Long
    ): LiveRoomDetailResponse

    @GET("https://api.live.bilibili.com/xlive/web-room/v1/index/getH5InfoByRoom")
    suspend fun getLiveRoomH5Info(
        @Query("room_id") roomId: Long
    ): ResponseBody

    @GET("https://api.live.bilibili.com/xlive/web-room/v1/dM/gethistory")
    suspend fun getLiveDanmakuHistory(
        @Query("roomid") roomId: Long
    ): ResponseBody

    @GET("https://api.live.bilibili.com/xlive/web-room/v1/dM/GetDMConfigByGroup")
    suspend fun getLiveDanmakuConfig(
        @Query("room_id") roomId: Long,
        @Query("web_location") webLocation: String = "444.8"
    ): ResponseBody

    @GET("https://live-trace.bilibili.com/xlive/rdata-interface/v1/heartbeat/webHeartBeat")
    suspend fun reportLiveHeartbeat(
        @QueryMap params: Map<String, String>
    ): ResponseBody
    
    //  [新增] 获取直播弹幕 WebSocket 信息
    @GET("https://api.live.bilibili.com/xlive/web-room/v1/index/getDanmuInfo")
    suspend fun getDanmuInfo(
        @Query("id") roomId: Long,
        @Query("type") type: Int = 0
    ): LiveDanmuInfoResponse
    
    //  [新增] 获取直播弹幕 WebSocket 信息 (Wbi 签名版 - 解决 -352 风控)
    @GET("https://api.live.bilibili.com/xlive/web-room/v1/index/getDanmuInfo")
    suspend fun getDanmuInfoWbi(
        @QueryMap params: Map<String, String>
    ): LiveDanmuInfoResponse
    
    //  [新增] 获取直播间详情（包含在线人数）
    @GET("https://api.live.bilibili.com/room/v1/Room/get_info")
    suspend fun getRoomInfo(
        @Query("room_id") roomId: Long
    ): RoomInfoResponse
    
    //  [新增] 获取直播流 URL - 使用更可靠的 xlive API
    @GET("https://api.live.bilibili.com/xlive/web-room/v2/index/getRoomPlayInfo")
    suspend fun getLivePlayUrl(
        @QueryMap params: Map<String, String>
    ): LivePlayUrlResponse
    
    //  [新增] 旧版直播流 API - 可靠返回 quality_description 画质列表
    @GET("https://api.live.bilibili.com/room/v1/Room/playUrl")
    suspend fun getLivePlayUrlLegacy(
        @Query("cid") cid: Long,              // 房间号 (room_id)
        @Query("qn") qn: Int = 10000,         // 画质: 10000最高, 150高清, 80流畅
        @Query("platform") platform: String = "web"
    ): LivePlayUrlResponse

    //  [新增] 发送直播弹幕
    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("https://api.live.bilibili.com/msg/send")
    suspend fun sendLiveDanmaku(
        @retrofit2.http.QueryMap signedParams: Map<String, String> = emptyMap(),
        @retrofit2.http.Field("roomid") roomId: Long,
        @retrofit2.http.Field("msg") msg: String,
        @retrofit2.http.Field("color") color: Int = 16777215,
        @retrofit2.http.Field("fontsize") fontsize: Int = 25,
        @retrofit2.http.Field("mode") mode: Int = 1,
        @retrofit2.http.Field("bubble") bubble: Int = 0,
        @retrofit2.http.Field("room_type") roomType: Int? = null,
        @retrofit2.http.Field("jumpfrom") jumpFrom: Int? = null,
        @retrofit2.http.Field("reply_mid") replyMid: Long? = null,
        @retrofit2.http.Field("reply_attr") replyAttr: Int? = null,
        @retrofit2.http.Field("reply_uname") replyUname: String? = null,
        @retrofit2.http.Field("replay_dmid") replayDmid: String? = null,
        @retrofit2.http.Field("statistics") statistics: String? = null,
        @retrofit2.http.Field("reply_type") replyType: Int? = null,
        @retrofit2.http.Field("dm_type") dmType: Int? = null,
        @retrofit2.http.Field("emoticonOptions") emoticonOptions: String? = null,
        @retrofit2.http.Field("rnd") rnd: Long = System.currentTimeMillis() / 1000,
        @retrofit2.http.Field("csrf") csrf: String,
        @retrofit2.http.Field("csrf_token") csrfToken: String,
        @retrofit2.http.Tag accountSession: AccountCookieSession,
    ): SimpleApiResponse


    // 直播间点赞使用签名后的表单参数。
    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("https://api.live.bilibili.com/xlive/app-ucenter/v1/like_info_v3/like/likeReportV3")
    suspend fun clickLikeLiveRoom(
        @FieldMap signedParams: @JvmSuppressWildcards Map<String, String>,
        @retrofit2.http.Tag accountSession: AccountCookieSession,
    ): SimpleApiResponse

    //  进房上报（登录态，写入直播观看历史；对齐 PiliPlus roomEntryAction）
    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("https://api.live.bilibili.com/xlive/web-room/v1/index/roomEntryAction")
    suspend fun reportLiveRoomEntry(
        @retrofit2.http.Field("room_id") roomId: Long,
        @retrofit2.http.Field("platform") platform: String = "pc",
        @retrofit2.http.Field("csrf") csrf: String,
        @retrofit2.http.Field("csrf_token") csrfToken: String,
        @retrofit2.http.Tag accountSession: AccountCookieSession,
    ): SimpleApiResponse

    //  [新增] 获取直播弹幕表情
    @GET("https://api.live.bilibili.com/xlive/web-ucenter/v2/emoticon/GetEmoticons")
    suspend fun getLiveEmoticons(
        @Query("platform") platform: String = "pc",
        @Query("room_id") roomId: Long
    ): com.android.purebilibili.data.model.response.LiveEmoticonRootResponse

    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("https://api.live.bilibili.com/liveact/shield_user")
    suspend fun shieldLiveUser(
        @retrofit2.http.Field("uid") uid: Long,
        @retrofit2.http.Field("roomid") roomId: Long,
        @retrofit2.http.Field("type") type: Int,
        @retrofit2.http.Field("csrf") csrf: String,
        @retrofit2.http.Field("csrf_token") csrfToken: String,
        @retrofit2.http.Tag accountSession: AccountCookieSession,
    ): SimpleApiResponse

    @GET("https://api.live.bilibili.com/xlive/web-room/v1/index/getInfoByUser")
    suspend fun getLiveInfoByUser(
        @QueryMap params: Map<String, String>,
        @retrofit2.http.Tag accountSession: AccountCookieSession,
    ): ResponseBody

    @GET("https://api.live.bilibili.com/xlive/app-ucenter/v1/fansMedal/user_medal_info")
    suspend fun getLiveRoomMedal(
        @Query("uid") userId: Long,
        @Query("up_uid") anchorId: Long,
    ): ResponseBody

    @GET("https://api.live.bilibili.com/xlive/app-ucenter/v1/fansMedal/panel")
    suspend fun getLiveMedalPanel(
        @Query("page") page: Int,
        @Query("page_size") pageSize: Int = 20,
    ): ResponseBody

    @FormUrlEncoded
    @POST("https://api.live.bilibili.com/xlive/app-ucenter/v1/fansMedal/wear")
    suspend fun wearLiveMedal(
        @FieldMap fields: Map<String, String>,
        @retrofit2.http.Tag accountSession: AccountCookieSession,
    ): SimpleApiResponse

    @FormUrlEncoded
    @POST("https://api.live.bilibili.com/xlive/app-ucenter/v1/fansMedal/take_off")
    suspend fun takeOffLiveMedal(
        @FieldMap fields: Map<String, String>,
        @retrofit2.http.Tag accountSession: AccountCookieSession,
    ): SimpleApiResponse

    @GET("https://api.live.bilibili.com/xlive/web-ucenter/v1/labs/ConfigPlugs")
    suspend fun getLiveMedalVisibility(): ResponseBody

    @FormUrlEncoded
    @POST("https://api.live.bilibili.com/xlive/web-ucenter/v1/labs/EditPlugs")
    suspend fun updateLiveMedalVisibility(
        @FieldMap fields: Map<String, String>,
        @retrofit2.http.Tag accountSession: AccountCookieSession,
    ): SimpleApiResponse

    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("https://api.live.bilibili.com/liveact/user_silent")
    suspend fun setLiveSilentRule(
        @retrofit2.http.Field("type") type: String,
        @retrofit2.http.Field("level") level: Int,
        @retrofit2.http.Field("csrf") csrf: String,
        @retrofit2.http.Field("csrf_token") csrfToken: String,
        @retrofit2.http.Tag accountSession: AccountCookieSession,
    ): kotlinx.serialization.json.JsonObject

    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("https://api.live.bilibili.com/xlive/web-ucenter/v1/banned/AddShieldKeyword")
    suspend fun addLiveShieldKeyword(
        @retrofit2.http.Field("keyword") keyword: String,
        @retrofit2.http.Field("csrf") csrf: String,
        @retrofit2.http.Field("csrf_token") csrfToken: String,
        @retrofit2.http.Tag accountSession: AccountCookieSession,
    ): SimpleApiResponse

    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("https://api.live.bilibili.com/xlive/web-ucenter/v1/banned/DelShieldKeyword")
    suspend fun deleteLiveShieldKeyword(
        @retrofit2.http.Field("keyword") keyword: String,
        @retrofit2.http.Field("csrf") csrf: String,
        @retrofit2.http.Field("csrf_token") csrfToken: String,
        @retrofit2.http.Tag accountSession: AccountCookieSession,
    ): SimpleApiResponse

    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("https://api.live.bilibili.com/xlive/web-ucenter/v1/dMReport/Report")
    suspend fun reportLiveDanmaku(
        @retrofit2.http.Field("id") id: Long = 0,
        @retrofit2.http.Field("roomid") roomId: Long,
        @retrofit2.http.Field("tuid") targetUid: Long,
        @retrofit2.http.Field("msg") message: String,
        @retrofit2.http.Field("reason") reason: String,
        @retrofit2.http.Field("ts") ts: Long,
        @retrofit2.http.Field("sign") sign: String,
        @retrofit2.http.Field("reason_id") reasonId: Int,
        @retrofit2.http.Field("token") token: String = "",
        @retrofit2.http.Field("dm_type") dmType: Int = 0,
        @retrofit2.http.Field("id_str") idStr: String,
        @retrofit2.http.Field("csrf") csrf: String,
        @retrofit2.http.Field("csrf_token") csrfToken: String,
        @retrofit2.http.Field("visit_id") visitId: String = "",
        @retrofit2.http.Tag accountSession: AccountCookieSession,
    ): SimpleApiResponse

    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("https://api.live.bilibili.com/av/v1/SuperChat/report")
    suspend fun reportLiveSuperChat(
        @retrofit2.http.Field("id") id: Long,
        @retrofit2.http.Field("roomid") roomId: Long,
        @retrofit2.http.Field("uid") uid: Long,
        @retrofit2.http.Field("msg") message: String,
        @retrofit2.http.Field("reason") reason: String,
        @retrofit2.http.Field("ts") ts: Long,
        @retrofit2.http.Field("sign") sign: String = "",
        @retrofit2.http.Field("reason_id") reasonId: String,
        @retrofit2.http.Field("token") token: String = "",
        @retrofit2.http.Field("id_str") idStr: String,
        @retrofit2.http.Field("csrf") csrf: String,
        @retrofit2.http.Field("csrf_token") csrfToken: String,
        @retrofit2.http.Field("visit_id") visitId: String = "",
        @retrofit2.http.Tag accountSession: AccountCookieSession,
    ): SimpleApiResponse

    @GET("https://api.live.bilibili.com/av/v1/SuperChat/getMessageList")
    suspend fun getLiveSuperChatMessages(
        @Query("room_id") roomId: Long
    ): ResponseBody

    @GET("https://api.live.bilibili.com/xlive/lottery-interface/v1/lottery/getLotteryInfoWeb")
    suspend fun getLiveLotteryInfo(
        @Query("roomid") roomId: Long,
        @retrofit2.http.Tag accountSession: AccountCookieSession,
    ): ResponseBody

    @GET("https://api.live.bilibili.com/xlive/app-room/v1/dm/interaction/votePanel")
    suspend fun getLiveVotePanel(@Query("room_id") roomId: Long): ResponseBody

    @GET("https://api.live.bilibili.com/xlive/app-room/v1/dm/interaction/voteHistory")
    suspend fun getLiveVoteHistory(@Query("room_id") roomId: Long): ResponseBody

    @GET("https://api.live.bilibili.com/xlive/general-interface/v1/rank/queryContributionRank")
    suspend fun getLiveContributionRank(
        @QueryMap params: Map<String, String>
    ): LiveContributionRankResponse


    // ==================== 视频播放模块 ====================
    @GET("x/web-interface/view")
    suspend fun getVideoInfo(@Query("bvid") bvid: String): VideoDetailResponse
    
    // [修复] 通过 aid 获取视频信息 - 用于移动端推荐流（可能只返回 aid）
    @GET("x/web-interface/view")
    suspend fun getVideoInfoByAid(@Query("aid") aid: Long): VideoDetailResponse

    /**
     * 轻量接口：只返回分P列表（含 dimension），用于在播放信息加载前判断横竖屏。
     * 比 x/web-interface/view 少返回播放地址、字幕、相关推荐等大字段。
     */
    @GET("x/player/pagelist")
    suspend fun getPageList(@Query("bvid") bvid: String): PageListResponse
    
    @GET("x/web-interface/view/detail/tag")
    suspend fun getVideoTags(
        @Query("bvid") bvid: String,
        @Query("cid") cid: Long? = null,
    ): VideoTagResponse

    // [新增] 获取 AI 视频总结 (WBI 签名)
    @GET("x/web-interface/view/conclusion/get")
    suspend fun getAiConclusion(@QueryMap params: Map<String, String>): AiSummaryResponse


    @GET("x/player/wbi/playurl")
    suspend fun getPlayUrl(
        @QueryMap params: Map<String, String>,
        @retrofit2.http.Tag transportTrace: PlaybackTransportTrace? = null,
    ): PlayUrlResponse
    
    //  HTML5 降级方案 (无 Referer 鉴权，仅 MP4 格式)
    @GET("x/player/wbi/playurl")
    suspend fun getPlayUrlHtml5(@QueryMap params: Map<String, String>): PlayUrlResponse
    
    //  官方客户端心跳
    @retrofit2.http.FormUrlEncoded
    @POST("x/report/heartbeat/mobile")
    suspend fun reportHeartbeat(
        @retrofit2.http.FieldMap fields: Map<String, String>
    ): BaseResponse

    //  [新增] 无 WBI 签名的旧版 API (可能绕过 412)
    @GET("x/player/playurl")
    suspend fun getPlayUrlLegacy(
        @Query("bvid") bvid: String,
        @Query("cid") cid: Long,
        @Query("qn") qn: Int = 80,
        @Query("fnval") fnval: Int = 16,  // MP4 格式
        @Query("fnver") fnver: Int = 0,
        @Query("fourk") fourk: Int = 1,
        @Query("platform") platform: String = "html5",
        @Query("high_quality") highQuality: Int = 1
    ): PlayUrlResponse
    
    //  [新增] 通过 aid 获取播放地址 - 用于 Story 模式
    @GET("x/player/playurl")
    suspend fun getPlayUrlByAid(
        @Query("avid") aid: Long,
        @Query("cid") cid: Long,
        @Query("qn") qn: Int = 80,
        @Query("fnval") fnval: Int = 16,  // MP4 格式
        @Query("fnver") fnver: Int = 0,
        @Query("fourk") fourk: Int = 1,
        @Query("platform") platform: String = "html5",
        @Query("high_quality") highQuality: Int = 1
    ): PlayUrlResponse
    
    //  [新增] APP playurl API - 使用 access_token 获取高画质视频流 (4K/HDR/1080P60)
    @GET("https://api.bilibili.com/x/player/playurl")
    suspend fun getPlayUrlApp(@QueryMap params: Map<String, String>): PlayUrlResponse

    //  [新增] TV 投屏 playurl（投屏优先使用）
    @GET("x/tv/playurl")
    suspend fun getTvPlayUrl(@QueryMap params: Map<String, String>): PlayUrlResponse

    @GET("x/player/videoshot")
    suspend fun getVideoshot(
        @Query("bvid") bvid: String,
        @Query("cid") cid: Long,
        @Query("index") index: Int = 1  // 是否返回时间索引，1=是
    ): VideoshotResponse

    @GET("https://bvc.bilivideo.com/pbp/data")
    suspend fun getPbpData(
        @Query("cid") cid: Long,
        @Query("bvid") bvid: String? = null,
        @Query("aid") aid: Long? = null
    ): ResponseBody
    
    //  [修复] 获取播放器信息（包含章节/看点数据）— 使用 WBI 签名版本
    @GET("x/player/wbi/v2")
    suspend fun getPlayerInfo(
        @QueryMap params: Map<String, String>
    ): PlayerInfoResponse

    @retrofit2.http.Headers("Cache-Control: no-cache")
    @GET("x/player/wbi/v2")
    suspend fun getPlaybackHistory(
        @QueryMap params: Map<String, String>,
        @retrofit2.http.Tag session: AccountCookieSession,
    ): PlayerInfoResponse

    //  [新增] 获取视频的完整 BGM 列表
    @GET("x/copyright-music-publicity/bgm/multiple/music")
    suspend fun getBgmMultipleMusic(
        @Query("aid") aid: Long,
        @Query("cid") cid: Long
    ): com.android.purebilibili.data.model.response.BgmMultipleMusicResponse

    @GET("x/copyright-music-publicity/bgm/detail")
    suspend fun getBgmDetail(
        @QueryMap params: Map<String, String>
    ): com.android.purebilibili.data.model.response.BgmDetailResponse

    @retrofit2.http.FormUrlEncoded
    @POST("x/copyright-music-publicity/bgm/wish/update")
    suspend fun updateBgmWish(
        @retrofit2.http.Field("music_id") musicId: String,
        @retrofit2.http.Field("state") state: Int,
        @retrofit2.http.Field("csrf") csrf: String
    ): SimpleApiResponse

    @GET("x/copyright-music-publicity/bgm/recommend_list")
    suspend fun getBgmRecommendList(
        @Query("music_id") musicId: String,
        @Query("aid") aid: Long,
        @Query("cid") cid: Long,
        @Query("pn") pn: Int = 1,
        @Query("ps") ps: Int = 5
    ): com.android.purebilibili.data.model.response.BgmRecommendListResponse

    // 音乐详情页与 PiliPlus 一致，取完整列表而非视频内发现音乐的分页窗口。
    @GET("x/copyright-music-publicity/bgm/recommend_list")
    suspend fun getAllBgmRecommendList(
        @Query("music_id") musicId: String
    ): com.android.purebilibili.data.model.response.BgmRecommendListResponse

    @GET("x/stein/edgeinfo_v2")
    suspend fun getInteractEdgeInfo(
        @Query("bvid") bvid: String,
        @Query("graph_version") graphVersion: Long,
        @Query("edge_id") edgeId: Long? = null
    ): InteractEdgeInfoResponse

    @GET("x/web-interface/archive/related")
    suspend fun getRelatedVideos(@Query("bvid") bvid: String): RelatedResponse

    //  [修复] 使用 comment.bilibili.com 弹幕端点，避免 412 错误
    @GET("https://comment.bilibili.com/{cid}.xml")
    suspend fun getDanmakuXml(@retrofit2.http.Path("cid") cid: Long): ResponseBody
    
    //  [新增] Protobuf 弹幕 API - 分段加载 (每段 6 分钟)
    @GET("https://api.bilibili.com/x/v2/dm/web/seg.so")
    suspend fun getDanmakuSeg(
        @Query("type") type: Int = 1,              // 视频类型: 1=视频
        @Query("oid") oid: Long,                   // cid
        @Query("segment_index") segmentIndex: Int  // 分段索引 (从 1 开始)
    ): ResponseBody
    
    // [新增] 弹幕元数据 API (x/v2/dm/web/view)
    // 返回 DmWebViewReply Protobuf 数据，包含高级弹幕、代码弹幕 URL、互动指令等
    @GET("https://api.bilibili.com/x/v2/dm/web/view")
    suspend fun getDanmakuView(
        @Query("type") type: Int = 1,
        @Query("oid") oid: Long,
        @Query("pid") pid: Long
    ): ResponseBody
    
    // [新增] 发送弹幕
    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("x/v2/dm/post")
    suspend fun sendDanmaku(
        @retrofit2.http.Field("oid") oid: Long,               // 视频 cid
        @retrofit2.http.Field("aid") aid: Long,               // 视频 aid (必需)
        @retrofit2.http.Field("type") type: Int = 1,          // 弹幕类型: 1=视频
        @retrofit2.http.Field("msg") msg: String,             // 弹幕内容
        @retrofit2.http.Field("progress") progress: Long,      // 弹幕出现时间 (毫秒)
        @retrofit2.http.Field("color") color: Int = 16777215,  // 颜色 (十进制RGB，默认白色)
        @retrofit2.http.Field("fontsize") fontsize: Int = 25,  // 字号: 18小/25中/36大
        @retrofit2.http.Field("mode") mode: Int = 1,           // 模式: 1滚动/4底部/5顶部
        @retrofit2.http.Field("pool") pool: Int = 0,           // 弹幕池: 0普通/1字幕/2特殊
        @retrofit2.http.Field("colorful") colorful: Int? = null, // 60001=大会员渐变彩色
        @retrofit2.http.Field("checkbox_type") checkboxType: Int? = null, // 4=UP身份标识
        @retrofit2.http.Field("plat") plat: Int = 1,           // 平台: 1=web
        @retrofit2.http.Field("csrf") csrf: String
    ): SendDanmakuResponse

    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("x/v2/dm/command/post")
    suspend fun sendCommandDanmaku(
        @retrofit2.http.Field("type") type: Int,
        @retrofit2.http.Field("aid") aid: Long,
        @retrofit2.http.Field("cid") cid: Long,
        @retrofit2.http.Field("progress") progress: Long,
        @retrofit2.http.Field("plat") plat: Int = 1,
        @retrofit2.http.Field("data") data: String,
        @retrofit2.http.Field("csrf") csrf: String
    ): CommandDanmakuResponse

    @retrofit2.http.Streaming
    @GET
    suspend fun getDanmakuSpecialDm(@retrofit2.http.Url url: String): ResponseBody

    @retrofit2.http.Streaming
    @Headers("Accept-Encoding: identity")
    @GET
    suspend fun getDanmakuSpecialRange(
        @retrofit2.http.Url url: String,
        @Header("Range") range: String
    ): Response<ResponseBody>

    // [新增] 云端弹幕屏蔽规则列表
    @retrofit2.http.GET("x/dm/filter/user")
    suspend fun getDanmakuFilterRules(): DanmakuFilterRulesResponse

    // [新增] 添加云端弹幕屏蔽规则 (type: 0=关键词, 1=正则, 2=UID crc32 hex)
    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("x/dm/filter/user/add")
    suspend fun addDanmakuFilterRule(
        @retrofit2.http.Field("type") type: Int,
        @retrofit2.http.Field("filter") filter: String,
        @retrofit2.http.Field("csrf") csrf: String
    ): DanmakuFilterAddResponse

    // [新增] 删除云端弹幕屏蔽规则
    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("x/dm/filter/user/del")
    suspend fun deleteDanmakuFilterRule(
        @retrofit2.http.Field("ids") ids: Long,
        @retrofit2.http.Field("csrf") csrf: String
    ): DanmakuActionResponse

    // [新增] 打分弹幕提交 (x/v2/dm/command/grade/post)
    // 互动投票/打分弹幕的提交端点；grade_score 为偶数，最大 10
    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("x/v2/dm/command/grade/post")
    suspend fun gradeDanmaku(
        @retrofit2.http.Field("aid") aid: Long,               // 稿件 aid
        @retrofit2.http.Field("cid") cid: Long,               // 分P cid
        @retrofit2.http.Field("progress") progress: Long,      // 弹幕出现时间 (毫秒)
        @retrofit2.http.Field("grade_id") gradeId: Long,       // 打分/投票 ID
        @retrofit2.http.Field("grade_score") gradeScore: Int,  // 分数 (偶数，最大 10)
        @retrofit2.http.Field("csrf") csrf: String
    ): com.android.purebilibili.data.model.response.SimpleApiResponse

    // [新增] 撤回弹幕 (2分钟内可撤回，每天3次)
    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("x/dm/recall")
    suspend fun recallDanmaku(
        @retrofit2.http.Field("cid") cid: Long,               // 视频 cid
        @retrofit2.http.Field("dmid") dmid: Long,             // 弹幕 ID
        @retrofit2.http.Field("csrf") csrf: String
    ): DanmakuActionResponse

    // [新增] 点赞弹幕
    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("x/v2/dm/thumbup/add")
    suspend fun likeDanmaku(
        @retrofit2.http.Field("oid") oid: Long,               // 视频 cid
        @retrofit2.http.Field("dmid") dmid: Long,             // 弹幕 ID
        @retrofit2.http.Field("op") op: Int = 1,              // 操作: 1点赞/2取消
        @retrofit2.http.Field("platform") platform: String = "web_player",
        // 对齐 PiliPlus 的播放器来源参数，仅用于弹幕点赞请求。
        @retrofit2.http.Field("polaris_app_id") polarisAppId: Int = 100,
        @retrofit2.http.Field("polaris_platform") polarisPlatform: Int = 5,
        @retrofit2.http.Field("spmid") spmid: String = "333.788.0.0",
        @retrofit2.http.Field("from_spmid") fromSpmid: String = "333.788.0.0",
        @retrofit2.http.Field("statistics") statistics: String = "{\"appId\":100,\"platform\":5,\"abtest\":\"\",\"version\":\"\"}",
        @retrofit2.http.Field("csrf") csrf: String
    ): DanmakuActionResponse

    // [新增] 查询弹幕点赞状态与票数
    @GET("x/v2/dm/thumbup/stats")
    suspend fun getDanmakuThumbupStats(
        @Query("oid") oid: Long,                              // 视频 cid
        @Query("ids") ids: String                             // 逗号分隔 dmid 列表
    ): com.android.purebilibili.data.model.response.DanmakuThumbupStatsResponse

    // [新增] 举报弹幕
    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("x/dm/report/add")
    suspend fun reportDanmaku(
        @retrofit2.http.Field("cid") cid: Long,               // 视频 cid
        @retrofit2.http.Field("dmid") dmid: Long,             // 弹幕 ID
        @retrofit2.http.Field("reason") reason: Int,          // 举报原因
        @retrofit2.http.Field("content") content: String = "", // 举报内容描述
        @retrofit2.http.Field("csrf") csrf: String
    ): DanmakuActionResponse

    // ==================== 评论模块 ====================
    // 评论主列表 (需 WBI 签名)
    @GET("x/v2/reply/wbi/main")
    suspend fun getReplyList(
        @QueryMap params: Map<String, String>,
        @Header(FORCE_COOKIE_HEADER) cookie: String? = null,
    ): ReplyResponse

    // 评论主列表兼容链路
    @GET("x/v2/reply/main")
    suspend fun getReplyListMain(
        @QueryMap params: Map<String, String>,
        @Header("Cache-Control") cacheControl: String? = null,
    ): ReplyResponse
    
    //  [新增] 旧版评论 API - 用于时间排序 (sort=0)
    // 此 API 不需要 WBI 签名，分页更稳定
    @GET("x/v2/reply")
    suspend fun getReplyListLegacy(
        @Query("oid") oid: Long,
        @Query("type") type: Int = 1,
        @Query("pn") pn: Int = 1,
        @Query("ps") ps: Int = 20,
        @Query("sort") sort: Int = 0  // 0=按时间, 1=按点赞数, 2=按回复数
    ): ReplyResponse

    @GET("x/v2/reply/reply")
    suspend fun getReplyReply(
        @Query("oid") oid: Long,
        @Query("type") type: Int = 1,
        @Query("root") root: Long, // 根评论 ID (rpid)
        @Query("pn") pn: Int,     // 页码
        @Query("ps") ps: Int = 20, // 每页数量
        @Query("sort") sort: Int? = null,
        @Header("Cache-Control") cacheControl: String? = null,
    ): ReplyResponse

    // 单条评论；root 参数是待查询评论自身的 rpid，不一定是楼层根评论。
    @GET("x/v2/reply/detail")
    suspend fun getReplyDetail(
        @Query("oid") oid: Long,
        @Query("type") type: Int,
        @Query("root") replyId: Long,
        @Header("Cache-Control") cacheControl: String? = null,
    ): ReplyResponse

    @GET("x/v2/reply/count")
    suspend fun getReplyCount(
        @Query("oid") oid: Long,
        @Query("type") type: Int
    ): ReplyCountResponse

    @GET("x/polymer/web-dynamic/v1/mention/search")
    suspend fun searchMentionUsers(
        @Query("keyword") keyword: String? = null,
        @Query("web_location") location: String = "333.1365",
    ): MentionSearchResponse

    @GET("x/topic/pub/search")
    suspend fun searchDynamicPublishTopics(
        @Query("keywords") keywords: String? = null,
        @Query("page_size") pageSize: Int? = 20,
        @Query("page_num") pageNum: Int? = 1,
        @Query("offset") offset: Int? = null,
        @Query("web_location") location: String = "333.1365",
    ): com.android.purebilibili.data.model.response.DynamicTopicSearchResponse

    // [新增] 发送评论
    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("x/v2/reply/add")
    suspend fun addReply(
        @retrofit2.http.Field("oid") oid: Long,
        @retrofit2.http.Field("type") type: Int = 1,
        @retrofit2.http.Field("message") message: String,
        @retrofit2.http.Field("at_name_to_mid") atNameToMid: String? = null,
        @retrofit2.http.Field("root") root: Long? = null,
        @retrofit2.http.Field("parent") parent: Long? = null,
        @retrofit2.http.Field("pictures") pictures: String? = null,
        @retrofit2.http.Field("sync_to_dynamic") syncToDynamic: Int? = null,
        @retrofit2.http.Field("csrf") csrf: String,
        @retrofit2.http.Tag session: AccountCookieSession,
    ): AddReplyResponse

    // [新增] 评论图片上传（复用动态图片上传接口）
    @retrofit2.http.Multipart
    @retrofit2.http.POST("x/dynamic/feed/draw/upload_bfs")
    suspend fun uploadCommentImage(
        @retrofit2.http.Part fileUp: okhttp3.MultipartBody.Part,
        @retrofit2.http.Part("category") category: okhttp3.RequestBody,
        @retrofit2.http.Part("biz") biz: okhttp3.RequestBody,
        @retrofit2.http.Part("csrf") csrf: okhttp3.RequestBody
    ): UploadCommentImageResponse

    @retrofit2.http.Multipart
    @retrofit2.http.POST("x/dynamic/feed/draw/upload_bfs")
    suspend fun uploadPrivateMessageImage(
        @retrofit2.http.Part fileUp: okhttp3.MultipartBody.Part,
        @retrofit2.http.Part("biz") biz: okhttp3.RequestBody,
        @retrofit2.http.Part("csrf") csrf: okhttp3.RequestBody
    ): UploadCommentImageResponse

    /**
     * 获取表情包
     */
    @GET("x/emote/user/panel/web")
    suspend fun getEmotes(
        @QueryMap params: Map<String, String>
    ): com.android.purebilibili.data.model.response.EmoteResponse

    @GET("x/emote/package")
    suspend fun getEmotePackageDetails(
        @QueryMap params: Map<String, String>
    ): com.android.purebilibili.data.model.response.EmoteResponse
    
    // [新增] 点赞评论
    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("x/v2/reply/action")
    suspend fun likeReply(
        @retrofit2.http.Field("oid") oid: Long,
        @retrofit2.http.Field("type") type: Int = 1,
        @retrofit2.http.Field("rpid") rpid: Long,
        @retrofit2.http.Field("action") action: Int,
        @retrofit2.http.Field("csrf") csrf: String
    ): SimpleApiResponse
    
    // [新增] 点踩评论
    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("x/v2/reply/hate")
    suspend fun hateReply(
        @retrofit2.http.Field("oid") oid: Long,
        @retrofit2.http.Field("type") type: Int = 1,
        @retrofit2.http.Field("rpid") rpid: Long,
        @retrofit2.http.Field("action") action: Int,
        @retrofit2.http.Field("csrf") csrf: String
    ): SimpleApiResponse
    
    // [新增] 删除评论
    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("x/v2/reply/del")
    suspend fun deleteReply(
        @retrofit2.http.Field("oid") oid: Long,
        @retrofit2.http.Field("type") type: Int = 1,
        @retrofit2.http.Field("rpid") rpid: Long,
        @retrofit2.http.Field("csrf") csrf: String
    ): SimpleApiResponse

    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("x/v2/reply/top")
    suspend fun setReplyTop(
        @retrofit2.http.Field("oid") oid: Long,
        @retrofit2.http.Field("type") type: Int = 1,
        @retrofit2.http.Field("rpid") rpid: Long,
        @retrofit2.http.Field("action") action: Int,
        @retrofit2.http.Field("csrf") csrf: String
    ): SimpleApiResponse
    
    // [新增] 举报评论
    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("x/v2/reply/report")
    suspend fun reportReply(
        @retrofit2.http.Field("oid") oid: Long,
        @retrofit2.http.Field("type") type: Int = 1,
        @retrofit2.http.Field("rpid") rpid: Long,
        @retrofit2.http.Field("reason") reason: Int,
        @retrofit2.http.Field("content") content: String = "",
        @retrofit2.http.Field("csrf") csrf: String
    ): SimpleApiResponse
    
    // ==================== 用户交互模块 ====================
    // 查询与 UP 主的关注关系
    @GET("x/relation")
    suspend fun getRelation(
        @Query("fid") fid: Long  // UP 主 mid
    ): RelationResponse

    @GET("x/relation/followings/followed_upper")
    suspend fun getSpaceFollowedUsers(
        @Query("vmid") mid: Long, @Query("pn") page: Int,
        @Query("csrf") csrf: String, @Query("web_location") location: String = "333.789",
        @Query("x-bili-device-req-json") device: String = "{\"platform\":\"web\",\"device\":\"pc\",\"spmid\":\"333.789\"}",
    ): FollowingsResponse

    @retrofit2.http.FormUrlEncoded
    @POST("x/space/reserve")
    suspend fun reserveSpace(@retrofit2.http.Field("sid") sid: Long, @retrofit2.http.Field("csrf") csrf: String): SimpleApiResponse

    @retrofit2.http.FormUrlEncoded
    @POST("x/space/reserve/cancel")
    suspend fun cancelSpaceReserve(@retrofit2.http.Field("sid") sid: Long, @retrofit2.http.Field("csrf") csrf: String): SimpleApiResponse

    @POST("x/vip/experience/add")
    suspend fun claimVipExperience(@Query("mid") mid: Long, @Query("csrf") csrf: String): SimpleApiResponse

    @GET("https://api.live.bilibili.com/xlive/web-ucenter/user/MedalWall")
    suspend fun getSpaceMedalWall(@Query("target_id") mid: Long): SpaceMedalWallResponse

    @retrofit2.http.FormUrlEncoded
    @POST("x/relation/tag/special/add")
    suspend fun addSpaceSpecialFollow(@retrofit2.http.Field("fid") mid: Long, @retrofit2.http.Field("csrf") csrf: String): SimpleApiResponse

    @retrofit2.http.FormUrlEncoded
    @POST("x/relation/tag/special/del")
    suspend fun removeSpaceSpecialFollow(@retrofit2.http.Field("fid") mid: Long, @retrofit2.http.Field("csrf") csrf: String): SimpleApiResponse

    @GET("x/relation/tags")
    suspend fun getRelationTags(): RelationTagsResponse

    @retrofit2.http.Headers("Cache-Control: no-cache, no-store")
    @GET("x/relation/blacks")
    suspend fun getRelationBlacks(
        @Query("ps") pageSize: Int = 50,
        @Query("pn") page: Int = 1,
        @retrofit2.http.Tag accountSession: AccountCookieSession? = null,
    ): com.android.purebilibili.data.model.response.RelationBlacksResponse

    @GET("x/relation/tag/user")
    suspend fun getRelationTagUser(
        @Query("fid") fid: Long
    ): RelationTagUserResponse

    @GET("x/relation/tag")
    suspend fun getRelationTagMembers(
        @Query("tagid") tagId: Long,
        @Query("order_type") orderType: String = "",
        @Query("ps") pageSize: Int = 100,
        @Query("pn") page: Int = 1
    ): com.android.purebilibili.data.model.response.RelationTagMembersResponse

    @retrofit2.http.Headers("Cache-Control: no-cache, no-store")
    @GET("x/relation/tag")
    suspend fun getRelationTagFollowingUsers(
        @Query("tagid") tagId: Long,
        @Query("order_type") orderType: String = "",
        @Query("ps") pageSize: Int = 100,
        @Query("pn") page: Int = 1,
        @retrofit2.http.Tag accountSession: AccountCookieSession? = null,
    ): com.android.purebilibili.data.model.response.RelationTagFollowingsResponse
    
    //  [新增] 查询视频是否已收藏
    @GET("x/v2/fav/video/favoured")
    suspend fun checkFavoured(
        @Query("aid") aid: Long
    ): FavouredResponse

    @GET("x/web-interface/archive/relation")
    suspend fun getVideoRelation(
        @Query("aid") aid: Long? = null,
        @Query("bvid") bvid: String? = null
    ): VideoRelationResponse
    
    //  [新增] 关注/取关 UP 主
    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("x/relation/modify")
    suspend fun modifyRelation(
        @retrofit2.http.Field("fid") fid: Long,      // UP 主 mid
        @retrofit2.http.Field("act") act: Int,        // 1=关注, 2=取关, 5=拉黑, 6=解除拉黑
        @retrofit2.http.Field("csrf") csrf: String,
        @retrofit2.http.Field("re_src") reSrc: Int? = null,
        @retrofit2.http.Tag accountSession: AccountCookieSession? = null,
    ): SimpleApiResponse

    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("x/relation/tags/addUsers")
    suspend fun addUsersToRelationTags(
        @retrofit2.http.Field("fids") fids: String,
        @retrofit2.http.Field("tagids") tagIds: String,
        @retrofit2.http.Field("csrf") csrf: String
    ): SimpleApiResponse
    
    //  [新增] 收藏/取消收藏视频
    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("x/v3/fav/resource/deal")
    suspend fun dealFavorite(
        @retrofit2.http.Field("rid") rid: Long,                    // 视频 aid
        @retrofit2.http.Field("type") type: Int = 2,               // 资源类型 2=视频
        @retrofit2.http.Field("add_media_ids") addIds: String = "", // 添加到的收藏夹 ID
        @retrofit2.http.Field("del_media_ids") delIds: String = "", // 从收藏夹移除
        @retrofit2.http.Field("csrf") csrf: String
    ): SimpleApiResponse

    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("x/v3/fav/season/fav")
    suspend fun favoriteSeason(
        @retrofit2.http.Field("platform") platform: String = "web",
        @retrofit2.http.Field("season_id") seasonId: Long,
        @retrofit2.http.Field("csrf") csrf: String
    ): SimpleApiResponse

    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("x/v3/fav/season/unfav")
    suspend fun unfavoriteSeason(
        @retrofit2.http.Field("platform") platform: String = "web",
        @retrofit2.http.Field("season_id") seasonId: Long,
        @retrofit2.http.Field("csrf") csrf: String
    ): SimpleApiResponse
    
    //  [新增] 点赞/取消点赞视频
    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("x/web-interface/archive/like")
    suspend fun likeVideo(
        @retrofit2.http.Field("aid") aid: Long,
        @retrofit2.http.Field("like") like: Int,   // 1=点赞, 2=取消点赞
        @retrofit2.http.Field("csrf") csrf: String
    ): SimpleApiResponse
    
    //  [新增] 查询是否已点赞
    @GET("x/web-interface/archive/has/like")
    suspend fun hasLiked(
        @Query("aid") aid: Long
    ): HasLikedResponse

    //  点踩/取消点踩视频（App 端点：优先 APP access_key 鉴权，同时依赖 CookieJar 注入的登录态与 csrf）
    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("https://app.bilibili.com/x/v2/view/dislike")
    suspend fun dislikeVideo(
        @retrofit2.http.Field("aid") aid: Long,
        @retrofit2.http.Field("dislike") dislike: Int,   // 0=点踩, 1=取消点踩
        @retrofit2.http.Field("csrf") csrf: String,
        @retrofit2.http.Field("access_key") accessKey: String? = null
    ): SimpleApiResponse
    
    //  [新增] 投币（Web 端点；风控严格，第三方客户端常返回"非法访问"，仅作无 App token 时的回退）
    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("x/web-interface/coin/add")
    suspend fun coinVideo(
        @retrofit2.http.Field("aid") aid: Long,
        @retrofit2.http.Field("multiply") multiply: Int,       // 投币数量 1 或 2
        @retrofit2.http.Field("select_like") selectLike: Int,  // 1=同时点赞, 0=不点赞
        @retrofit2.http.Field("csrf") csrf: String
    ): SimpleApiResponse

    //  投币（App 端点；access_key + appkey/ts/sign 鉴权，第三方客户端可用路径）
    @retrofit2.http.Headers("Referer: https://www.bilibili.com")
    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("https://app.bilibili.com/x/v2/view/coin/add")
    suspend fun coinVideoApp(
        @retrofit2.http.Field("aid") aid: String,
        @retrofit2.http.Field("multiply") multiply: String,       // 投币数量 1 或 2
        @retrofit2.http.Field("select_like") selectLike: String,  // 1=同时点赞, 0=不点赞
        @retrofit2.http.Field("access_key") accessKey: String,
        @retrofit2.http.Field("appkey") appkey: String,
        @retrofit2.http.Field("ts") ts: String,
        @retrofit2.http.Field("sign") sign: String
    ): SimpleApiResponse
    
    //  [新增] 查询已投币数
    @GET("x/web-interface/archive/coins")
    suspend fun hasCoined(
        @Query("aid") aid: Long
    ): HasCoinedResponse
    
    //  [新增] 获取关注列表（用于首页显示"已关注"标签）
    @GET("x/relation/followings")
    suspend fun getFollowings(
        @Query("vmid") vmid: Long,        // 用户 mid
        @Query("pn") pn: Int = 1,         // 页码
        @Query("ps") ps: Int = 50,        // 每页数量（最大 50）
        @Query("order_type") orderType: String = "", // 按关注顺序
        @Header("Cache-Control") cacheControl: String? = null,
    ): FollowingsResponse
    
    // 对齐桌面 PiliPlus FanHttp.fans / Api.fans。
    @GET("x/relation/fans")
    suspend fun getFollowers(
        @Query("vmid") vmid: Long,
        @Query("pn") pn: Int = 1,
        @Query("ps") ps: Int = 20,
        @Query("order") order: String = "desc",
        @Query("order_type") orderType: String = "attention",
        @Header(FORCE_COOKIE_HEADER) cookie: String? = null,
    ): FollowingsResponse

    //  [官方适配] 获取视频在线观看人数
    @GET("x/player/online/total")
    suspend fun getOnlineCount(
        @Query("bvid") bvid: String,
        @Query("cid") cid: Long
    ): OnlineResponse
    
    // ==================== 稍后再看模块 ====================
    @GET("x/v2/history/toview")
    suspend fun getWatchLaterList(): WatchLaterResponse

    @GET("x/v2/history/toview/web")
    suspend fun getWatchLaterPage(
        @QueryMap params: Map<String, String>,
    ): WatchLaterResponse
    
    //  [新增] 添加到稍后再看
    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("x/v2/history/toview/add")
    suspend fun addToWatchLater(
        @retrofit2.http.Field("aid") aid: Long,
        @retrofit2.http.Field("csrf") csrf: String
    ): SimpleApiResponse
    
    //  [新增] 从稍后再看删除
    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("x/v2/history/toview/del")
    suspend fun deleteFromWatchLater(
        @retrofit2.http.Field("aid") aid: Long? = null,
        @retrofit2.http.Field("viewed") viewed: Boolean? = null,
        @retrofit2.http.Field("csrf") csrf: String
    ): SimpleApiResponse

    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("x/v2/history/toview/del")
    suspend fun deleteMultipleFromWatchLater(
        @retrofit2.http.Field("aid") aids: String,
        @retrofit2.http.Field("csrf") csrf: String,
    ): SimpleApiResponse

    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("x/v2/history/toview/clear")
    suspend fun clearWatchLater(
        @retrofit2.http.Field("clean_type") cleanType: Int? = null,
        @retrofit2.http.Field("csrf") csrf: String
    ): SimpleApiResponse

    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("x/v2/history/toview/copy")
    suspend fun copyWatchLaterToFavorite(
        @retrofit2.http.Field("tar_media_id") targetMediaId: Long,
        @retrofit2.http.Field("mid") mid: Long,
        @retrofit2.http.Field("resources") resources: String,
        @retrofit2.http.Field("platform") platform: String = "web",
        @retrofit2.http.Field("csrf") csrf: String,
    ): SimpleApiResponse

    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("x/v2/history/toview/move")
    suspend fun moveWatchLaterToFavorite(
        @retrofit2.http.Field("tar_media_id") targetMediaId: Long,
        @retrofit2.http.Field("resources") resources: String,
        @retrofit2.http.Field("platform") platform: String = "web",
        @retrofit2.http.Field("csrf") csrf: String,
    ): SimpleApiResponse
}

//  [新增] Buvid SPI 响应模型 (用于获取正确的设备指纹)
@kotlinx.serialization.Serializable
data class BuvidSpiData(
    val b_3: String = "",  // buvid3
    val b_4: String = ""   // buvid4
)

@kotlinx.serialization.Serializable
data class BuvidSpiResponse(
    val code: Int = 0,
    val data: BuvidSpiData? = null
)

//  [新增] Buvid API
interface BuvidApi {
    @GET("x/frontend/finger/spi")
    suspend fun getSpi(): BuvidSpiResponse
    
    //  Buvid 激活 (PiliPala 中关键的一步)
    @retrofit2.http.FormUrlEncoded
    @POST("x/internal/gaia-gateway/ExClimbWuzhi")
    suspend fun activateBuvid(
        @retrofit2.http.Field("payload") payload: String
    ): SimpleApiResponse
}

//  [新增] 开屏/壁纸 API
interface SplashApi {
    @GET("https://app.bilibili.com/x/v2/splash/list")
    suspend fun getSplashList(
        @QueryMap params: Map<String, String> // 包含 appkey, ts, sign 等
    ): com.android.purebilibili.data.model.response.SplashResponse
    
    // [新增] 品牌开屏壁纸列表 (无广告，高质量)
    @GET("https://app.bilibili.com/x/v2/splash/brand/list")
    suspend fun getSplashBrandList(
        @QueryMap params: Map<String, String>
    ): com.android.purebilibili.data.model.response.SplashBrandResponse
}

interface SearchApi {
    @GET("x/web-interface/wbi/search/default")
    suspend fun getDefaultSearch(@QueryMap params: Map<String, String>): com.android.purebilibili.data.model.response.SearchDefaultResponse

    @GET("x/web-interface/search/default")
    suspend fun getDefaultSearchLegacy(): com.android.purebilibili.data.model.response.SearchDefaultResponse

    @GET("x/web-interface/wbi/search/square")
    suspend fun getHotSearch(@QueryMap params: Map<String, String>): HotSearchResponse

    @GET("https://s.search.bilibili.com/main/hotword")
    suspend fun getTrendingList(
        @Query("limit") limit: Int = 30
    ): com.android.purebilibili.data.model.response.SearchTrendingResponse

    @GET("https://app.bilibili.com/x/v2/search/recommend")
    suspend fun getSearchRecommend(
        @QueryMap params: Map<String, String>
    ): com.android.purebilibili.data.model.response.SearchRecommendResponse

    //  综合搜索 (不支持排序)
    @Headers("Origin: https://search.bilibili.com")
    @GET("x/web-interface/wbi/search/all/v2")
    suspend fun searchAll(
        @QueryMap params: Map<String, String>,
        @retrofit2.http.Header("Referer") referer: String = "https://search.bilibili.com/",
    ): com.android.purebilibili.data.model.response.SearchAllResponse
    
    //  [修复] 分类搜索 - 支持排序和时长筛选
    @Headers("Origin: https://search.bilibili.com")
    @GET("x/web-interface/wbi/search/type")
    suspend fun search(
        @QueryMap params: Map<String, String>,
        @retrofit2.http.Header("Referer") referer: String = "https://search.bilibili.com/",
    ): SearchTypeResponse
    
    //  [新增] UP主搜索 - 专用解析
    @Headers("Origin: https://search.bilibili.com")
    @GET("x/web-interface/wbi/search/type")
    suspend fun searchUp(
        @QueryMap params: Map<String, String>,
        @retrofit2.http.Header("Referer") referer: String = "https://search.bilibili.com/",
    ): com.android.purebilibili.data.model.response.SearchUpResponse
    
    //  [新增] 番剧搜索 - search_type=media_bangumi
    @Headers("Origin: https://search.bilibili.com")
    @GET("x/web-interface/wbi/search/type")
    suspend fun searchBangumi(
        @QueryMap params: Map<String, String>,
        @retrofit2.http.Header("Referer") referer: String = "https://search.bilibili.com/",
    ): com.android.purebilibili.data.model.response.BangumiSearchResponse

    //  [新增] 影视搜索 - search_type=media_ft
    @Headers("Origin: https://search.bilibili.com")
    @GET("x/web-interface/wbi/search/type")
    suspend fun searchMediaFt(
        @QueryMap params: Map<String, String>,
        @retrofit2.http.Header("Referer") referer: String = "https://search.bilibili.com/",
    ): com.android.purebilibili.data.model.response.BangumiSearchResponse
    
    //  [新增] 直播搜索 - search_type=live_room
    @Headers("Origin: https://search.bilibili.com")
    @GET("x/web-interface/wbi/search/type")
    suspend fun searchLive(
        @QueryMap params: Map<String, String>,
        @retrofit2.http.Header("Referer") referer: String = "https://search.bilibili.com/",
    ): com.android.purebilibili.data.model.response.LiveRoomSearchResponse

    @Headers("Origin: https://search.bilibili.com")
    @GET("x/web-interface/wbi/search/type")
    suspend fun searchLiveUser(
        @QueryMap params: Map<String, String>,
        @retrofit2.http.Header("Referer") referer: String = "https://search.bilibili.com/",
    ): com.android.purebilibili.data.model.response.SearchLiveUserResponse

    //  [新增] 专栏搜索 - search_type=article
    @Headers("Origin: https://search.bilibili.com")
    @GET("x/web-interface/wbi/search/type")
    suspend fun searchArticle(
        @QueryMap params: Map<String, String>,
        @retrofit2.http.Header("Referer") referer: String = "https://search.bilibili.com/",
    ): com.android.purebilibili.data.model.response.SearchArticleResponse

    @Headers("Origin: https://search.bilibili.com")
    @GET("x/web-interface/wbi/search/type")
    suspend fun searchTopic(
        @QueryMap params: Map<String, String>,
        @retrofit2.http.Header("Referer") referer: String = "https://search.bilibili.com/",
    ): com.android.purebilibili.data.model.response.SearchTopicResponse

    @Headers("Origin: https://search.bilibili.com")
    @GET("x/web-interface/wbi/search/type")
    suspend fun searchPhoto(
        @QueryMap params: Map<String, String>,
        @retrofit2.http.Header("Referer") referer: String = "https://search.bilibili.com/",
    ): com.android.purebilibili.data.model.response.SearchPhotoResponse
    
    //  搜索建议/联想
    @GET("https://s.search.bilibili.com/main/suggest")
    suspend fun getSearchSuggest(
        @Query("term") term: String,
        @Query("main_ver") mainVer: String = "v1",
        @Query("highlight") highlight: String = term
    ): SearchSuggestResponse
}

interface ArticleApi {
    @GET("x/article/list/web/articles")
    suspend fun getCollection(
        @Query("id") id: Long,
        @Query("web_location") webLocation: String = "333.1400",
    ): com.android.purebilibili.data.model.response.ArticleCollectionResponse

    @GET("x/article/viewinfo")
    suspend fun getArticleInfo(
        @QueryMap params: Map<String, String>
    ): com.android.purebilibili.data.model.response.ArticleInfoResponse

    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("x/article/favorites/add")
    suspend fun addFavorite(
        @retrofit2.http.Field("id") id: Long,
        @retrofit2.http.Field("csrf") csrf: String,
    ): SimpleApiResponse

    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("x/article/favorites/del")
    suspend fun removeFavorite(
        @retrofit2.http.Field("id") id: Long,
        @retrofit2.http.Field("csrf") csrf: String,
    ): SimpleApiResponse

    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("x/article/like")
    suspend fun likeArticle(
        @retrofit2.http.Field("id") id: Long,
        @retrofit2.http.Field("type") type: Int,
        @retrofit2.http.Field("csrf") csrf: String,
    ): SimpleApiResponse

    @GET("x/article/view")
    suspend fun getArticleView(
        @QueryMap params: Map<String, String>
    ): com.android.purebilibili.data.model.response.ArticleDetailResponse
}

//  [新增] 故事模式 (竖屏短视频) API
interface StoryApi {
    // 获取故事流 (竖屏短视频列表)
    @GET("x/v2/feed/index/story")
    suspend fun getStoryFeed(
        @Query("display_id") displayId: Int = 1,
        @Query("fnval") fnval: Int = 4048,         // 视频格式参数
        @Query("fnver") fnver: Int = 0,
        @Query("force_host") forceHost: Int = 0,
        @Query("fourk") fourk: Int = 1,
        @Query("qn") qn: Int = 32,                  // 画质
        @Query("ps") ps: Int = 20,                  // 每页数量
        @Query("aid") aid: Long = 0,                // 可选，从此视频开始
        @Query("bvid") bvid: String = ""            // 可选，从此视频开始
    ): StoryResponse

    // 带移动端 access_key 与 APP 签名的个性化竖屏推荐流
    @GET("x/v2/feed/index/story")
    suspend fun getStoryFeedSigned(
        @QueryMap params: Map<String, String>,
        @retrofit2.http.Tag accountSession: AccountCookieSession? = null,
    ): StoryResponse
}

//  动态 API
@kotlinx.serialization.Serializable
data class DynamicThumbRequest(
    val dyn_id_str: String,
    val up: Int,
    val spmid: String = "333.1369.0.0",
    val from_spmid: String = "333.999.0.0"
)

@kotlinx.serialization.Serializable
data class DynamicRepostRequest(
    val dyn_req: DynamicRepostDynReq,
    val web_repost_src: DynamicWebRepostSource
)

@kotlinx.serialization.Serializable
data class DynamicRepostDynReq(
    val content: DynamicRepostContent,
    val scene: Int,
    val attach_card: kotlinx.serialization.json.JsonObject?,
    val topic: com.android.purebilibili.data.model.response.DynamicCreateTopic? = null,
)

@kotlinx.serialization.Serializable
data class DynamicRepostContent(
    val contents: List<DynamicRepostContentItem>
)

@kotlinx.serialization.Serializable
data class DynamicRepostContentItem(
    val raw_text: String,
    val type: Int,
    val biz_id: String
)

@kotlinx.serialization.Serializable
data class DynamicWebRepostSource(
    val dyn_id_str: String? = null,
    val revs_id: DynamicRepostResource? = null
)

@kotlinx.serialization.Serializable
data class DynamicRepostResource(
    val dyn_type: Int,
    val rid: Long
)

@kotlinx.serialization.Serializable
data class DynamicDeleteRequest(
    val dyn_id_str: String,
    val dyn_type: Int? = null,
    val rid_str: String? = null
)

@kotlinx.serialization.Serializable
data class DynamicTopRequest(
    val dyn_str: String
)

// 动态可见范围设置：object_id 为 JSON 字符串 {"dyn_id":"...","dyn_type":N}，
// action 取 "private_pub"（仅自己）/ "public_pub"（公开）。
@kotlinx.serialization.Serializable
data class DynamicVisibilityRequest(
    val object_id: String,
    val action: String
)

fun buildDynamicRepostRequest(
    dynamicId: String,
    content: String,
    richContents: List<DynamicRepostContentItem> = emptyList(),
    topic: com.android.purebilibili.data.model.response.DynamicCreateTopic? = null,
): DynamicRepostRequest {
    val contents = if (richContents.isNotEmpty()) richContents else if (content.isBlank()) {
        emptyList()
    } else {
        listOf(
            DynamicRepostContentItem(
                raw_text = content,
                type = 1,
                biz_id = ""
            )
        )
    }
    return DynamicRepostRequest(
        dyn_req = DynamicRepostDynReq(
            content = DynamicRepostContent(contents = contents),
            scene = 4,
            attach_card = null,
            topic = topic
        ),
        web_repost_src = DynamicWebRepostSource(dyn_id_str = dynamicId)
    )
}

fun buildFavoriteFolderDynamicRequest(
    mediaId: Long,
    content: String,
): DynamicRepostRequest {
    val contents = content.trim().takeIf { it.isNotEmpty() }?.let { text ->
        listOf(DynamicRepostContentItem(raw_text = text, type = 1, biz_id = ""))
    }.orEmpty()
    return DynamicRepostRequest(
        dyn_req = DynamicRepostDynReq(
            content = DynamicRepostContent(contents = contents),
            scene = 5,
            attach_card = null,
        ),
        web_repost_src = DynamicWebRepostSource(
            revs_id = DynamicRepostResource(dyn_type = 4300, rid = mediaId),
        ),
    )
}

const val DYNAMIC_FEED_FEATURES =
    "itemOpusStyle,listOnlyfans,opusBigCover,onlyfansVote,decorationCard,onlyfansAssetsV2,onlyfansQaCard,forwardListHidden,ugcDelete"

const val DYNAMIC_DETAIL_FEATURES =
    "itemOpusStyle,listOnlyfans,opusBigCover,onlyfansVote,endFooterHidden,decorationCard,onlyfansAssetsV2,ugcDelete,onlyfansQaCard,commentsNewVersion,forwardListHidden,htmlNewStyle"

/** PiliPlus opus/detail uses only htmlNewStyle so old columns return full paragraphs. */
const val OPUS_DETAIL_FEATURES = "htmlNewStyle"

const val SPACE_DYNAMIC_FEATURES =
    "itemOpusStyle,listOnlyfans,opusBigCover,commentsNewVersion,onlyfansVote,onlyfansAssetsV2,decorationCard,forwardListHidden,ugcDelete,onlyfansQaCard"

interface DynamicApi {
    //  添加 features 参数以获取 rich_text_nodes 表情数据
    @GET("x/polymer/web-dynamic/v1/feed/all")
    suspend fun getDynamicFeed(
        @Query("type") type: String = "all",
        @Query("offset") offset: String = "",
        @Query("update_baseline") updateBaseline: String = "",
        @Query("features") features: String = DYNAMIC_FEED_FEATURES,
        @Query("timezone_offset") timezoneOffset: Int = -480,
        @Query("platform") platform: String = "web",
        @Query("web_location") webLocation: String = "333.1365"
    ): DynamicFeedResponse

    // 通知 B 站服务端清除指定 UP 的动态侧栏红点（feed/space 不会清零 has_update，仅 feed/all?host_mid=... 会清零）
    @GET("x/polymer/web-dynamic/v1/feed/all")
    suspend fun ackDynamicAuthorUpdate(
        @Query("host_mid") hostMid: Long,
        @Query("type") type: String = "all",
        @Query("timezone_offset") timezoneOffset: Int = -480,
        @Query("platform") platform: String = "web",
        @Query("web_location") webLocation: String = "333.1365"
    ): DynamicFeedResponse
    
    // 用户空间动态。不要用 feed/all + host_mid 代替：本接口才保证返回该 UP 的
    // 完整视频、图文/Opus、专栏等内容与空间分页语义。
    @GET("x/polymer/web-dynamic/v1/feed/space")
    suspend fun getUserDynamicFeed(
        @QueryMap params: Map<String, String>
    ): DynamicFeedResponse

    //  [新增] 动态未读数（红点）轻量接口：只返回更新基线以上的新动态条数，
    //  供底部导航轮询使用，避免每次拉全量 feed。
    @GET("x/polymer/web-dynamic/v1/feed/all/update")
    suspend fun getDynamicUpdateCount(
        @Query("type") type: String = "all",
        @Query("update_baseline") updateBaseline: String,
        @Query("web_location") webLocation: String = "333.1365"
    ): DynamicUpdateCountResponse

    //  与 PiliPlus 对齐：主路径使用 web 详情接口，并补齐 rid/type 与页面参数。
    @GET("x/polymer/web-dynamic/v1/detail")
    suspend fun getDynamicDetail(
        @Query("id") id: String? = null,
        @Query("rid") rid: String? = null,
        @Query("type") type: Int? = null,
        @Query("features") features: String = DYNAMIC_DETAIL_FEATURES,
        @Query("timezone_offset") timezoneOffset: Int = -480,
        @Query("gaia_source") gaiaSource: String = "Athena",
        @Query("web_location") webLocation: String = "333.1330"
    ): DynamicDetailResponse

    //  桌面端详情仅作降级：部分卡片在 web 接口字段更完整，desktop 反而会空内容。
    @GET("x/polymer/web-dynamic/desktop/v1/detail")
    suspend fun getDynamicDetailFallback(
        @Query("id") id: String,
        @Query("features") features: String = DYNAMIC_DETAIL_FEATURES,
        @Query("timezone_offset") timezoneOffset: Int = -480
    ): DynamicDetailResponse

    // 长图文/专栏 opus 详情。PiliPlus：WBI + features=htmlNewStyle + timezone_offset。
    @GET("x/polymer/web-dynamic/v1/opus/detail")
    suspend fun getOpusDetail(
        @QueryMap params: Map<String, String>
    ): DynamicDetailResponse

    @GET("https://app.bilibili.com/x/topic/web/details/top")
    suspend fun getTopicDetail(
        @Query("topic_id") topicId: Long,
        @Query("source") source: String = "Web",
        @Query("web_location") webLocation: String = "333.1036"
    ): TopicDetailResponse

    @GET("x/polymer/web-dynamic/v1/feed/topic")
    suspend fun getTopicFeed(
        @Query("topic_id") topicId: Long,
        @Query("sort_by") sortBy: Int = 0,
        @Query("offset") offset: String = "",
        @Query("page_size") pageSize: Int = 20,
        @Query("source") source: String = "Web",
        @Query("features") features: String = DYNAMIC_FEED_FEATURES
    ): TopicFeedResponse
    
    //  [新增] 获取动态评论列表 (type=17 表示动态)
    @GET("x/v2/reply")
    suspend fun getDynamicReplies(
        @Query("oid") oid: Long,       // 动态 id_str (转为 Long)
        @Query("type") type: Int = 17, // 17 = 动态评论区
        @Query("pn") pn: Int = 1,
        @Query("ps") ps: Int = 20,
        @Query("sort") sort: Int = 0   // 0=按时间, 1=按点赞
    ): ReplyResponse
    
    //  [新增] 发表动态评论
    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("x/v2/reply/add")
    suspend fun addDynamicReply(
        @retrofit2.http.Field("oid") oid: Long,
        @retrofit2.http.Field("type") type: Int = 17,
        @retrofit2.http.Field("message") message: String,
        @retrofit2.http.Field("csrf") csrf: String
    ): SimpleApiResponse
    
    //  [修复] 点赞动态 - 使用新版 API
    @retrofit2.http.POST("x/dynamic/feed/dyn/thumb")
    suspend fun likeDynamic(
        @Query("csrf") csrf: String,
        @Query("csrf_token") csrfToken: String = csrf,
        @retrofit2.http.Body body: DynamicThumbRequest
    ): SimpleApiResponse
    
    //  转发动态。接口按 Web 端 JSON dyn_req 协议提交，表单字段会导致请求失败后弹窗卡住。
    @retrofit2.http.POST("x/dynamic/feed/create/dyn")
    suspend fun repostDynamic(
        @Query("csrf") csrf: String,
        @Query("platform") platform: String = "web",
        @Query("x-bili-device-req-json") deviceRequestJson: String = "{\"platform\":\"web\",\"device\":\"pc\"}",
        @Query("x-bili-web-req-json") webRequestJson: String = "{\"spm_id\":\"333.1330\"}",
        @retrofit2.http.Body body: DynamicRepostRequest
    ): DynamicCreateFeedResponse

    @retrofit2.http.POST("x/dynamic/feed/create/dyn")
    suspend fun createFeedDynamic(
        @Query("csrf") csrf: String,
        @Query("platform") platform: String = "web",
        @Query("x-bili-device-req-json") deviceRequestJson: String = "{\"platform\":\"web\",\"device\":\"pc\"}",
        @Query("x-bili-web-req-json") webRequestJson: String = "{\"spm_id\":\"333.999\"}",
        @retrofit2.http.Body body: DynamicCreateFeedRequest
    ): DynamicCreateFeedResponse

    @retrofit2.http.POST("x/dynamic/feed/edit/dyn")
    suspend fun editFeedDynamic(
        @retrofit2.http.QueryMap query: Map<String, String>,
        @retrofit2.http.Body body: com.android.purebilibili.data.model.response.DynamicEditFeedRequest,
    ): SimpleApiResponse

    @retrofit2.http.POST("x/vote/create")
    suspend fun createVote(
        @Query("csrf") csrf: String,
        @retrofit2.http.Body body: DynamicCreateVoteRequest
    ): DynamicCreateVoteResponse

    @retrofit2.http.POST("x/vote/update")
    suspend fun updateVote(
        @Query("csrf") csrf: String,
        @retrofit2.http.Body body: DynamicCreateVoteRequest
    ): DynamicCreateVoteResponse

    @retrofit2.http.GET("x/new-reserve/up/reserve/info")
    suspend fun getReserveInfo(
        @Query("id") id: Long,
        @Query("from") from: Int = 1,
        @Query("web_location") location: String = "333.1365",
    ): com.android.purebilibili.data.model.response.DynamicReserveInfoResponse

    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("x/new-reserve/up/reserve/update")
    suspend fun updateReserve(
        @retrofit2.http.Field("id") id: Long,
        @retrofit2.http.Field("type") type: Int = 2,
        @retrofit2.http.Field("sub_type") subType: Int,
        @retrofit2.http.Field("from") from: Int = 1,
        @retrofit2.http.Field("title") title: String,
        @retrofit2.http.Field("live_plan_start_time") livePlanStartTime: Long,
        @retrofit2.http.Field("csrf") csrf: String,
    ): DynamicCreateReserveResponse

    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("x/new-reserve/up/reserve/create")
    suspend fun createReserve(
        @retrofit2.http.Field("type") type: Int = 2,
        @retrofit2.http.Field("sub_type") subType: Int,
        @retrofit2.http.Field("from") from: Int = 1,
        @retrofit2.http.Field("title") title: String,
        @retrofit2.http.Field("live_plan_start_time") livePlanStartTime: Long,
        @retrofit2.http.Field("csrf") csrf: String
    ): DynamicCreateReserveResponse

    @retrofit2.http.POST("x/dynamic/feed/reserve/click")
    suspend fun clickDynamicReserve(
        @Query("csrf") csrf: String,
        @retrofit2.http.Body body: DynamicReserveClickRequest,
    ): com.android.purebilibili.data.model.response.DynamicReserveClickResponse

    //  发布纯文本动态（multipart form，type=4 表示纯文本）
    @retrofit2.http.Multipart
    @retrofit2.http.POST("https://api.vc.bilibili.com/dynamic_svr/v1/dynamic_svr/create")
    suspend fun createDynamic(
        @retrofit2.http.Part("dynamic_id") dynamicId: Int = 0,
        @retrofit2.http.Part("type") type: Int = 4,
        @retrofit2.http.Part("rid") rid: Int = 0,
        @retrofit2.http.Part("content") content: String,
        @retrofit2.http.Part("csrf") csrf: String
    ): DynamicCreateResponse

    //  关注 UP 列表（含未读标记 has_update，供 UP 列表红点使用）
    @GET("https://api.vc.bilibili.com/dynamic_svr/v1/dynamic_svr/w_dyn_uplist")
    suspend fun getDynamicUplist(): UplistResponse

    // Recent authors, not the complete followed-author list. Reading these flags is read-only.
    @GET("x/polymer/web-dynamic/v1/portal")
    suspend fun getDynamicAuthorUpdatesPortal(
        @Query("up_list_more") upListMore: Int = 1,
        @Query("web_location") webLocation: String = "333.1365"
    ): DynamicAuthorUpdatesPortalResponse

    @GET("x/polymer/web-dynamic/v1/uplist")
    suspend fun getDynamicAuthorUpdatesPage(
        @Query("offset") offset: String,
        @Query("platform") platform: String = "web",
        @Query("web_location") webLocation: String = "333.1365"
    ): DynamicAuthorUpdatesPageResponse

    @retrofit2.http.POST("x/dynamic/feed/operate/remove")
    suspend fun deleteDynamic(
        @Query("csrf") csrf: String,
        @Query("platform") platform: String = "web",
        @retrofit2.http.Body body: DynamicDeleteRequest
    ): SimpleApiResponse

    //  置顶 / 取消置顶动态（仅自己的动态，JSON body {"dyn_str": "..."}）
    @retrofit2.http.POST("x/dynamic/feed/space/set_top")
    suspend fun setDynamicTop(
        @Query("csrf") csrf: String,
        @retrofit2.http.Body body: DynamicTopRequest
    ): SimpleApiResponse

    @retrofit2.http.POST("x/dynamic/feed/space/rm_top")
    suspend fun removeDynamicTop(
        @Query("csrf") csrf: String,
        @retrofit2.http.Body body: DynamicTopRequest
    ): SimpleApiResponse

    @GET("x/vote/vote_info")
    suspend fun getVoteInfo(
        @Query("vote_id") voteId: Long
    ): DynamicVoteInfoResponse

    @retrofit2.http.POST("x/vote/do_vote")
    suspend fun doVote(
        @Query("csrf") csrf: String,
        @retrofit2.http.Body body: DynamicDoVoteRequest
    ): DynamicVoteInfoResponse

    //  动态可见范围（公开 / 仅自己）
    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("x/dynamic/feed/dynamic_report/add")
    suspend fun reportDynamic(
        @Query("csrf") csrf: String,
        @retrofit2.http.Field("accused_uid") accusedUid: Long,
        @retrofit2.http.Field("dynamic_id") dynamicId: String,
        @retrofit2.http.Field("reason_type") reasonType: Int,
        @retrofit2.http.Field("reason_desc") reasonDesc: String? = null
    ): SimpleApiResponse

    @retrofit2.http.POST("x/dynamic/feed/dyn/private_pub_setting")
    suspend fun setDynamicVisibility(
        @Query("csrf") csrf: String,
        @Query("platform") platform: String = "web",
        @retrofit2.http.Body body: DynamicVisibilityRequest
    ): SimpleApiResponse

    //  评论互动状态（评论精选 / 评论开关），oid 取 basic.comment_id_str
    @GET("x/v2/reply/subject/interaction-status")
    suspend fun getReplyInteractionStatus(
        @Query("oid") oid: Long,
        @Query("type") type: Int,
        @Query("web_location") webLocation: Double = 333.1369
    ): ReplyInteractionResponse

    //  修改评论互动：action 1=开启精选 2=停止精选 3=关闭评论 4=恢复评论
    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("x/v2/reply/subject/modify")
    suspend fun modifyReplySubject(
        @retrofit2.http.Field("oid") oid: Long,
        @retrofit2.http.Field("type") type: Int,
        @retrofit2.http.Field("action") action: Int,
        @retrofit2.http.Field("csrf") csrf: String
    ): SimpleApiResponse
}

//  [新增] UP主空间 API
interface SpaceApi {
    @retrofit2.http.Headers(
        "User-Agent: Mozilla/5.0 BiliDroid/8.43.0 (bbcallen@gmail.com) os/android model/android mobi_app/android build/8430300 channel/master innerVer/8430300 osVer/15 network/2",
        "bili-http-engine: cronet",
        "env: prod",
        "app-key: android64",
        "x-bili-aurora-zone: sh001"
    )
    @GET("https://app.bilibili.com/x/v2/space")
    suspend fun getSpaceAggregate(
        @QueryMap params: Map<String, String>
    ): com.android.purebilibili.data.model.response.SpaceAggregateResponse

    @retrofit2.http.Headers("User-Agent: Mozilla/5.0 BiliDroid/8.43.0 mobi_app/android build/8430300", "bili-http-engine: cronet")
    @GET("https://app.bilibili.com/x/v2/space/comic")
    suspend fun getSpaceComics(@QueryMap params: Map<String, String>): com.android.purebilibili.data.model.response.SpaceArchiveSectionResponse

    @retrofit2.http.Headers(
        "User-Agent: Mozilla/5.0 BiliDroid/8.43.0 (bbcallen@gmail.com) os/android model/android mobi_app/android build/8430300 channel/master innerVer/8430300 osVer/15 network/2",
        "bili-http-engine: cronet",
        "env: prod",
        "app-key: android64",
        "x-bili-aurora-zone: sh001"
    )
    @GET("https://app.bilibili.com/x/v2/space/likearc")
    suspend fun getSpaceLikedArchive(
        @QueryMap params: Map<String, String>
    ): com.android.purebilibili.data.model.response.LikedVideosResponse

    @retrofit2.http.Headers(
        "User-Agent: Mozilla/5.0 BiliDroid/8.43.0 (bbcallen@gmail.com) os/android model/android mobi_app/android build/8430300 channel/master innerVer/8430300 osVer/15 network/2",
        "bili-http-engine: cronet",
        "env: prod",
        "app-key: android64",
        "x-bili-aurora-zone: sh001"
    )
    @GET("https://app.bilibili.com/x/v2/space/coinarc")
    suspend fun getSpaceCoinArchive(
        @QueryMap params: Map<String, String>
    ): com.android.purebilibili.data.model.response.LikedVideosResponse

    // 获取用户详细信息 (需要 WBI 签名)
    @GET("x/space/wbi/acc/info")
    suspend fun getSpaceInfo(@QueryMap params: Map<String, String>): com.android.purebilibili.data.model.response.SpaceInfoResponse

    // App 端空间接口，仅用于头部充电（elec）/大航海（guard）摘要（需 appkey 签名）
    @GET("https://app.bilibili.com/x/v2/space")
    suspend fun getAppSpaceSupporters(@QueryMap params: Map<String, String>): com.android.purebilibili.data.model.response.SpaceSupportersResponse

    // 充电排行（网页端接口）
    @GET("x/upower/up/member/rank/v2")
    suspend fun getUpowerRank(@QueryMap params: Map<String, String>): com.android.purebilibili.data.model.response.SpaceUpowerRankResponse

    // 大航海/舰队列表（直播域名）
    @GET("https://api.live.bilibili.com/xlive/app-ucenter/v1/guard/MainGuardCardAll")
    suspend fun getMemberGuard(@QueryMap params: Map<String, String>): com.android.purebilibili.data.model.response.SpaceMemberGuardResponse

    @GET("x/space/wbi/acc/info")
    suspend fun getSpaceInfoRaw(@QueryMap params: Map<String, String>): okhttp3.ResponseBody
    
    // 获取用户投稿视频列表 (需要 WBI 签名)
    @GET("x/space/wbi/arc/search")
    suspend fun getSpaceVideos(@QueryMap params: Map<String, String>): com.android.purebilibili.data.model.response.SpaceVideoResponse
    
    @Headers("User-Agent: Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36", "Origin: https://space.bilibili.com")
    @GET("x/space/wbi/arc/search")
    suspend fun getSpaceWebVideos(
        @QueryMap params: Map<String, String>,
        @Header("Referer") referer: String,
    ): com.android.purebilibili.data.model.response.SpaceVideoResponse

    // 获取关注/粉丝数
    @GET("x/relation/stat")
    suspend fun getRelationStat(@Query("vmid") mid: Long): com.android.purebilibili.data.model.response.RelationStatResponse
    
    // 获取UP主播放量/获赞数
    @GET("x/space/upstat")
    suspend fun getUpStat(@Query("mid") mid: Long): com.android.purebilibili.data.model.response.UpStatResponse
    
    //  获取合集和系列列表
    @GET("x/polymer/web-space/seasons_series_list")
    suspend fun getSeasonsSeriesList(
        @Query("mid") mid: Long,
        @Query("page_num") pageNum: Int = 1,
        @Query("page_size") pageSize: Int = 20
    ): com.android.purebilibili.data.model.response.SeasonsSeriesListResponse
    
    //  获取合集内的视频列表
    @GET("x/polymer/web-space/seasons_archives_list")
    suspend fun getSeasonArchives(
        @Query("mid") mid: Long,
        @Query("season_id") seasonId: Long,
        @Query("page_num") pageNum: Int = 1,
        @Query("page_size") pageSize: Int = 30,
        @Query("sort_reverse") sortReverse: Boolean = false,
        @Query("web_location") webLocation: String? = null,
        @Header("Referer") referer: String? = null,
        @Header("Origin") origin: String? = null,
    ): com.android.purebilibili.data.model.response.SeasonArchivesResponse
    
    //  获取系列内的视频列表
    @GET("x/series/archives")
    suspend fun getSeriesArchives(
        @Query("mid") mid: Long,
        @Query("series_id") seriesId: Long,
        @Query("pn") pn: Int = 1,
        @Query("ps") ps: Int = 30,
        @Query("sort") sort: String = "desc",
        @Query("web_location") webLocation: String? = null,
        @Header("Referer") referer: String? = null,
        @Header("Origin") origin: String? = null,
    ): com.android.purebilibili.data.model.response.SeriesArchivesResponse
    
    //  置顶视频
    @GET("x/space/top/arc")
    suspend fun getTopArc(
        @Query("vmid") vmid: Long
    ): com.android.purebilibili.data.model.response.SpaceTopArcResponse
    
    //  个人公告
    @GET("x/space/notice")
    suspend fun getNotice(
        @Query("mid") mid: Long
    ): com.android.purebilibili.data.model.response.SpaceNoticeResponse
    
    @retrofit2.http.POST("https://mall.bilibili.com/community-hub/small_shop/feed/tab/item")
    suspend fun getSpaceShop(
        @retrofit2.http.QueryMap params: Map<String, String>,
        @retrofit2.http.Body body: kotlinx.serialization.json.JsonObject,
    ): kotlinx.serialization.json.JsonObject

    //  用户动态 (需要登录 Cookie)
    @GET("x/polymer/web-dynamic/v1/feed/space")
    suspend fun getSpaceDynamic(
        @Query("host_mid") hostMid: Long,
        @Query("offset") offset: String = "",
        @Query("timezone_offset") timezoneOffset: Int = -480,
        @Query("features") features: String = SPACE_DYNAMIC_FEATURES
    ): com.android.purebilibili.data.model.response.SpaceDynamicResponse
    
    //  [New] Get User Audio List
    @GET("https://api.bilibili.com/audio/music-service/web/song/upper")
    suspend fun getSpaceAudioList(
        @Query("uid") uid: Long,
        @Query("pn") pn: Int = 1,
        @Query("ps") ps: Int = 30,
        @Query("order") order: Int = 1,  // 1=latest, 2=hot, 3=duration
        @Query("jsonp") jsonp: String = "jsonp"
    ): com.android.purebilibili.data.model.response.SpaceAudioResponse

    // 空间专栏列表。相比 opus/feed/space，此接口会为其他用户的专栏返回 stats.view。
    @GET("x/space/wbi/article")
    suspend fun getSpaceArticleList(
        @QueryMap params: Map<String, String>
    ): com.android.purebilibili.data.model.response.SpaceArticleResponse

    // UP主空间课堂 (Cheese / PUGV 课程)
    @GET("pugv/app/web/season/page")
    suspend fun getSpaceCheese(
        @Query("mid") mid: Long,
        @Query("pn") page: Int = 1,
        @Query("ps") pageSize: Int = 30,
        @Query("web_location") webLocation: String = "333.1387"
    ): com.android.purebilibili.data.model.response.SpaceCheeseResponse
}

suspend fun SpaceApi.getSpaceAggregate(
    mid: Long
): com.android.purebilibili.data.model.response.SpaceAggregateResponse {
    return getSpaceAggregate(
        buildSpaceAggregateParams(
            mid = mid,
            accessToken = TokenManager.accessTokenCache,
            accessTokenPlatform = TokenManager.accessTokenPlatformCache
        )
    )
}

fun buildSpaceAggregateParams(
    mid: Long,
    accessToken: String?,
    accessTokenPlatform: String = TokenManager.ACCESS_TOKEN_PLATFORM_ANDROID
): Map<String, String> {
    val params = linkedMapOf(
        "build" to "8430300",
        "version" to "8.43.0",
        "c_locale" to "zh_CN",
        "channel" to "master",
        "mobi_app" to "android",
        "platform" to "android",
        "s_locale" to "zh_CN",
        "statistics" to "{\"appId\":1,\"platform\":3,\"version\":\"8.43.0\",\"abtest\":\"\"}",
        "ts" to AppSignUtils.getTimestamp().toString(),
        "vmid" to mid.toString()
    )
    accessToken?.takeIf { it.isNotBlank() }?.let { params["access_key"] = it }
    return if (
        !accessToken.isNullOrBlank() &&
        accessTokenPlatform == TokenManager.ACCESS_TOKEN_PLATFORM_TV
    ) {
        AppSignUtils.signForTvApi(params)
    } else {
        AppSignUtils.signForAndroidHdLogin(params)
    }
}

suspend fun SpaceApi.getSpaceLikedArchive(
    mid: Long,
    page: Int = 1,
    pageSize: Int = 20,
): com.android.purebilibili.data.model.response.LikedVideosResponse {
    return getSpaceLikedArchive(
        buildSpaceLikedArchiveParams(
            mid = mid,
            page = page,
            pageSize = pageSize,
            accessToken = TokenManager.accessTokenCache,
            accessTokenPlatform = TokenManager.accessTokenPlatformCache,
        )
    )
}

suspend fun SpaceApi.getSpaceCoinArchive(
    mid: Long,
    page: Int = 1,
    pageSize: Int = 20,
): com.android.purebilibili.data.model.response.LikedVideosResponse {
    return getSpaceCoinArchive(
        buildSpaceLikedArchiveParams(
            mid = mid,
            page = page,
            pageSize = pageSize,
            accessToken = TokenManager.accessTokenCache,
            accessTokenPlatform = TokenManager.accessTokenPlatformCache,
        )
    )
}

fun buildSpaceLikedArchiveParams(
    mid: Long,
    page: Int = 1,
    pageSize: Int = 20,
    accessToken: String?,
    accessTokenPlatform: String = TokenManager.ACCESS_TOKEN_PLATFORM_ANDROID,
): Map<String, String> {
    val params = linkedMapOf(
        "build" to "8430300",
        "version" to "8.43.0",
        "c_locale" to "zh_CN",
        "channel" to "master",
        "mobi_app" to "android",
        "platform" to "android",
        "s_locale" to "zh_CN",
        "pn" to page.toString(),
        "ps" to pageSize.toString(),
        "statistics" to "{\"appId\":1,\"platform\":3,\"version\":\"8.43.0\",\"abtest\":\"\"}",
        "ts" to AppSignUtils.getTimestamp().toString(),
        "vmid" to mid.toString(),
    )
    accessToken?.takeIf { it.isNotBlank() }?.let { params["access_key"] = it }
    return if (
        !accessToken.isNullOrBlank() &&
        accessTokenPlatform == TokenManager.ACCESS_TOKEN_PLATFORM_TV
    ) {
        AppSignUtils.signForTvApi(params)
    } else {
        AppSignUtils.signForAndroidHdLogin(params)
    }
}

//  [新增] 番剧/影视 API
interface BangumiApi {
    @GET("pgc/season/episode/community")
    suspend fun getBangumiEpisodeCommunity(
        @Query("ep_id") episodeId: Long,
    ): BangumiEpisodeCommunityResponse

    @FormUrlEncoded
    @POST("pgc/season/episode/like/triple")
    @Headers("Origin: https://www.bilibili.com")
    suspend fun tripleBangumiEpisode(
        @retrofit2.http.Field("ep_id") episodeId: Long,
        @retrofit2.http.Field("csrf") csrf: String,
        @Header("Referer") referer: String,
    ): BangumiTripleResponse
    // 番剧时间表
    @GET("pgc/web/timeline")
    suspend fun getTimeline(
        @Query("types") types: Int,      // 1=番剧 3=电影 4=国创
        @Query("before") before: Int = 3,
        @Query("after") after: Int = 7
    ): com.android.purebilibili.data.model.response.BangumiTimelineResponse
    
    // 番剧索引/筛选 -  需要 st 参数（与 season_type 相同值）
    @GET("pgc/season/index/result")
    suspend fun getBangumiIndex(
        @Query("season_type") seasonType: Int,   // 1=番剧 2=电影 3=纪录片 4=国创 5=电视剧 7=综艺
        @Query("st") st: Int,                    //  [修复] 必需参数，与 season_type 相同
        @Query("page") page: Int = 1,
        @Query("pagesize") pageSize: Int = 20,
        @Query("order") order: Int = 3,          // 3=综合排序，2=播放量
        @Query("season_version") seasonVersion: Int = -1,  // -1=全部
        @Query("spoken_language_type") spokenLanguageType: Int = -1,  // -1=全部
        @Query("area") area: Int = -1,           // -1=全部地区
        @Query("is_finish") isFinish: Int = -1,  // -1=全部
        @Query("copyright") copyright: String = "-1", // -1=全部
        @Query("season_status") seasonStatus: String = "-1",  // -1=全部，1=免费，4,6=大会员
        @Query("season_month") seasonMonth: Int = -1,    // -1=全部
        @Query("year") year: String = "-1",      // -1=全部
        @Query("release_date") releaseDate: String = "-1", // -1=全部
        @Query("style_id") styleId: Int = -1,    // -1=全部
        @Query("producer_id") producerId: Int = -1, // -1=全部
        @Query("sort") sort: Int = 0,
        @Query("type") type: Int = 1
    ): com.android.purebilibili.data.model.response.BangumiIndexResponse

    @GET("pgc/season/index/condition")
    suspend fun getBangumiIndexCondition(
        @Query("season_type") seasonType: Int? = null,
        @Query("type") type: Int = 0,
        @Query("index_type") indexType: Int? = null,
    ): com.android.purebilibili.data.model.response.BangumiIndexConditionResponse

    @GET("pgc/season/index/result")
    suspend fun getBangumiIndexResult(
        @QueryMap params: Map<String, String>,
    ): com.android.purebilibili.data.model.response.BangumiIndexResponse
    
    // 番剧详情 -  返回 ResponseBody 自行解析，防止 OOM
    @GET("pgc/view/web/season")
    suspend fun getSeasonDetail(
        @Query("season_id") seasonId: Long? = null,
        @Query("ep_id") epId: Long? = null
    ): ResponseBody

    @GET("pgc/review/user")
    suspend fun getBangumiMediaInfo(
        @Query("media_id") mediaId: Long
    ): com.android.purebilibili.data.model.response.BangumiMediaInfoResponse

    @GET("pgc/web/season/section")
    suspend fun getSeasonSections(
        @Query("season_id") seasonId: Long
    ): com.android.purebilibili.data.model.response.BangumiSectionResponse
    
    // 番剧播放地址 - BiliPai parity path
    @GET(BANGUMI_PLAY_URL_PATH)
    suspend fun getBangumiPlayUrl(
        @QueryMap params: Map<String, String>
    ): ResponseBody

    @GET(BANGUMI_PLAY_URL_LEGACY_PATH)
    suspend fun getBangumiPlayUrlLegacy(
        @QueryMap params: Map<String, String>
    ): ResponseBody

    // 课堂/课程详情
    @GET("pugv/view/web/season")
    suspend fun getPugvSeasonDetail(
        @Query("season_id") seasonId: Long? = null,
        @Query("ep_id") epId: Long? = null
    ): ResponseBody

    // 课堂/课程播放地址
    @GET("pugv/player/web/playurl")
    suspend fun getPugvPlayUrl(
        @QueryMap params: Map<String, String>
    ): ResponseBody

    // 课堂/课程收藏
    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("pugv/app/web/favorite/add")
    suspend fun addFavPugv(
        @retrofit2.http.Field("season_id") seasonId: Long,
        @retrofit2.http.Field("csrf") csrf: String
    ): com.android.purebilibili.data.model.response.SimpleApiResponse

    // 课堂/课程取消收藏
    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("pugv/app/web/favorite/del")
    suspend fun delFavPugv(
        @retrofit2.http.Field("season_id") seasonId: Long,
        @retrofit2.http.Field("csrf") csrf: String
    ): com.android.purebilibili.data.model.response.SimpleApiResponse
    
    // 追番/追剧
    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("pgc/web/follow/add")
    suspend fun followBangumi(
        @retrofit2.http.Field("season_id") seasonId: Long,
        @retrofit2.http.Field("csrf") csrf: String
    ): com.android.purebilibili.data.model.response.SimpleApiResponse
    
    // 取消追番/追剧
    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("pgc/web/follow/del")
    suspend fun unfollowBangumi(
        @retrofit2.http.Field("season_id") seasonId: Long,
        @retrofit2.http.Field("csrf") csrf: String
    ): com.android.purebilibili.data.model.response.SimpleApiResponse

    // 更新追番/追剧状态：1=想看, 2=在看, 3=看过
    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("pgc/web/follow/status/update")
    suspend fun updateBangumiFollowStatus(
        @retrofit2.http.Field("season_id") seasonId: Long,
        @retrofit2.http.Field("status") status: Int,
        @retrofit2.http.Field("csrf") csrf: String
    ): com.android.purebilibili.data.model.response.SimpleApiResponse

    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("pgc/web/follow/status/update")
    suspend fun updateBangumiFollowStatusBatch(
        @retrofit2.http.Field("season_id") seasonIds: String,
        @retrofit2.http.Field("status") status: Int,
        @retrofit2.http.Field("csrf") csrf: String,
    ): com.android.purebilibili.data.model.response.SimpleApiResponse
    
    //  [新增] 我的追番列表
    @GET("x/space/bangumi/follow/list")
    suspend fun getMyFollowBangumi(
        @Query("vmid") vmid: Long,          // 用户 mid (登录用户的 mid)
        @Query("type") type: Int = 1,        // 1=追番 2=追剧
        @Query("follow_status") followStatus: Int? = null,
        @Query("pn") pn: Int = 1,
        @Query("ps") ps: Int = 30
    ): com.android.purebilibili.data.model.response.MyFollowBangumiResponse

    @GET("pgc/review/short/list")
    suspend fun getBangumiShortReviews(
        @Query("media_id") mediaId: Long,
        @Query("ps") pageSize: Int = 20,
        @Query("sort") sort: Int = 0,
        @Query("cursor") cursor: String = "",
        @Query("web_location") webLocation: String = "666.19"
    ): BangumiReviewListResponse

    @GET("pgc/review/long/list")
    suspend fun getBangumiLongReviews(
        @Query("media_id") mediaId: Long,
        @Query("ps") pageSize: Int = 20,
        @Query("sort") sort: Int = 0,
        @Query("cursor") cursor: String = "",
        @Query("web_location") webLocation: String = "666.19"
    ): BangumiReviewListResponse

    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("pgc/review/action/like")
    suspend fun likeBangumiReview(
        @retrofit2.http.Field("media_id") mediaId: Long,
        @retrofit2.http.Field("review_type") reviewType: Int = 2,
        @retrofit2.http.Field("review_id") reviewId: Long,
        @retrofit2.http.Field("csrf") csrf: String
    ): SimpleApiResponse

    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("pgc/review/action/dislike")
    suspend fun dislikeBangumiReview(
        @retrofit2.http.Field("media_id") mediaId: Long,
        @retrofit2.http.Field("review_type") reviewType: Int = 2,
        @retrofit2.http.Field("review_id") reviewId: Long,
        @retrofit2.http.Field("csrf") csrf: String
    ): SimpleApiResponse

    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("pgc/review/short/modify")
    suspend fun modifyBangumiShortReview(
        @retrofit2.http.Field("media_id") mediaId: Long,
        @retrofit2.http.Field("review_id") reviewId: Long,
        @retrofit2.http.Field("score") score: Int,
        @retrofit2.http.Field("content") content: String,
        @retrofit2.http.Field("csrf") csrf: String
    ): SimpleApiResponse

    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("pgc/review/short/del")
    suspend fun deleteBangumiShortReview(
        @retrofit2.http.Field("media_id") mediaId: Long,
        @retrofit2.http.Field("review_id") reviewId: Long,
        @retrofit2.http.Field("csrf") csrf: String
    ): SimpleApiResponse

    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("pgc/review/short/post")
    suspend fun postBangumiShortReview(
        @retrofit2.http.Field("media_id") mediaId: Long,
        @retrofit2.http.Field("score") score: Int,
        @retrofit2.http.Field("content") content: String,
        @retrofit2.http.Field("share_feed") shareFeed: Int = 0,
        @retrofit2.http.Field("csrf") csrf: String
    ): SimpleApiResponse
}

interface PassportApi {
    @GET("https://api.bilibili.com/x/web-interface/nav")
    suspend fun validateCookieSession(
        @Header(FORCE_COOKIE_HEADER) cookieHeader: String
    ): NavResponse

    // 二维码登录
    @GET("x/passport-login/web/qrcode/generate")
    suspend fun generateQrCode(): QrCodeResponse

    @GET("x/passport-login/web/qrcode/poll")
    suspend fun pollQrCode(@Query("qrcode_key") key: String): Response<PollResponse>

    // Web scan-authorization authenticates via access_key + android64 sign (not cookies).
    // Contract verified by PiliPlus issue #2933 against the live API.
    @GET("x/passport-login/web/qrcode/check")
    @retrofit2.http.Headers(
        "User-Agent: Mozilla/5.0 BiliDroid/8.43.0 (bbcallen@gmail.com) os/android model/android mobi_app/android build/8430300 channel/master innerVer/8430300 osVer/15 network/2",
        "app-key: android64",
        "env: prod",
    )
    suspend fun checkWebQrCode(
        @retrofit2.http.QueryMap signedParams: Map<String, String>,
    ): QrAuthorizationResponse

    @GET("x/passport-login/web/qrcode/scene")
    @retrofit2.http.Headers(
        "User-Agent: Mozilla/5.0 BiliDroid/8.43.0 (bbcallen@gmail.com) os/android model/android mobi_app/android build/8430300 channel/master innerVer/8430300 osVer/15 network/2",
        "app-key: android64",
        "env: prod",
    )
    suspend fun getWebQrScene(
        @retrofit2.http.QueryMap signedParams: Map<String, String>,
    ): QrAuthorizationSceneResponse

    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("x/passport-login/web/qrcode/confirm")
    @retrofit2.http.Headers(
        "User-Agent: Mozilla/5.0 BiliDroid/8.43.0 (bbcallen@gmail.com) os/android model/android mobi_app/android build/8430300 channel/master innerVer/8430300 osVer/15 network/2",
        "app-key: android64",
        "env: prod",
    )
    suspend fun confirmWebQrCode(
        @retrofit2.http.FieldMap signedParams: Map<String, String>,
    ): QrAuthorizationResponse
    
    // ==========  极验验证 + 手机号/密码登录 ==========

    /**
     * 国际冠字码列表。
     * `id` → 短信接口 `cid`；`country_id` → 拨号区号（如 "86"）。
     * 文档：/docs/login/login_action/SMS.md
     */
    @GET("web/generic/country/list")
    suspend fun getCountryList(): PassportCountryListResponse
    
    // 获取极验验证参数 (gt, challenge, token)
    @GET("x/passport-login/captcha")
    suspend fun getCaptcha(
        @Query("source") source: String = "main_web"
    ): CaptchaResponse
    
    // 发送短信验证码
    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("x/passport-login/web/sms/send")
    suspend fun sendSmsCode(
        // cid = 国家列表 id（中国大陆 = 1），不是拨号区号 86
        @retrofit2.http.Field("cid") cid: Int = 1,
        @retrofit2.http.Field("tel") tel: String,              // 手机号
        @retrofit2.http.Field("source") source: String = "main_web",
        @retrofit2.http.Field("token") token: String,          // captcha token
        @retrofit2.http.Field("challenge") challenge: String,  // 极验 challenge
        @retrofit2.http.Field("validate") validate: String,    // 极验验证结果
        @retrofit2.http.Field("seccode") seccode: String       // 极验安全码
    ): SmsCodeResponse

    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("x/passport-login/sms/send")
    suspend fun sendSmsCodeByApp(
        @retrofit2.http.Header("X-BiliPai-Login-Buvid") loginBuvid: String,
        // Kotlin Map is Map<String, out String> without this; R8 can break FieldMap bodies in release.
        @retrofit2.http.FieldMap params: @JvmSuppressWildcards Map<String, String>
    ): SmsCodeResponse
    
    // 短信验证码登录
    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("x/passport-login/web/login/sms")
    suspend fun loginBySms(
        @retrofit2.http.Field("cid") cid: Int = 1,
        @retrofit2.http.Field("tel") tel: String,
        @retrofit2.http.Field("code") code: Int,                // 短信验证码
        @retrofit2.http.Field("source") source: String = "main_mini",
        @retrofit2.http.Field("captcha_key") captchaKey: String, // sendSmsCode 返回的 key
        @retrofit2.http.Field("keep") keep: Int = 0,
        @retrofit2.http.Field("go_url") goUrl: String = "https://www.bilibili.com"
    ): Response<LoginResponse>  // 使用 Response 以获取 Set-Cookie

    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("x/passport-login/login/sms")
    suspend fun loginBySmsApp(
        @retrofit2.http.Header("X-BiliPai-Login-Buvid") loginBuvid: String,
        @retrofit2.http.FieldMap params: @JvmSuppressWildcards Map<String, String>
    ): Response<LoginResponse>
    
    // 获取 RSA 公钥 (密码登录用)
    @GET("x/passport-login/web/key")
    suspend fun getWebKey(): WebKeyResponse
    
    // 密码登录
    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("x/passport-login/web/login")
    suspend fun loginByPassword(
        @retrofit2.http.Field("username") username: String,     // 手机号
        @retrofit2.http.Field("password") password: String,     // RSA 加密后的密码
        @retrofit2.http.Field("keep") keep: Int = 0,
        @retrofit2.http.Field("token") token: String,
        @retrofit2.http.Field("challenge") challenge: String,
        @retrofit2.http.Field("validate") validate: String,
        @retrofit2.http.Field("seccode") seccode: String,
        @retrofit2.http.Field("source") source: String = "main-fe-header",
        @retrofit2.http.Field("go_url") goUrl: String = "https://www.bilibili.com"
    ): Response<LoginResponse>

    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("x/passport-login/oauth2/login")
    suspend fun loginByPasswordApp(
        @retrofit2.http.Header("X-BiliPai-Login-Buvid") loginBuvid: String,
        @retrofit2.http.FieldMap params: @JvmSuppressWildcards Map<String, String>
    ): Response<LoginResponse>

    // ========== 密码登录风控（安全中心手机验证） ==========

    @GET("x/safecenter/user/info")
    suspend fun safeCenterGetInfo(
        @Query("tmp_code") tmpCode: String
    ): com.android.purebilibili.data.model.response.SafeCenterInfoResponse

    @retrofit2.http.POST("x/safecenter/captcha/pre")
    suspend fun safeCenterPreCapture(): com.android.purebilibili.data.model.response.SafeCenterPreCaptureResponse

    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("x/safecenter/common/sms/send")
    suspend fun safeCenterSendSms(
        @retrofit2.http.Header("Referer") referer: String,
        @retrofit2.http.FieldMap params: @JvmSuppressWildcards Map<String, String>
    ): com.android.purebilibili.data.model.response.SafeCenterSmsSendResponse

    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("x/safecenter/login/tel/verify")
    suspend fun safeCenterVerifySms(
        @retrofit2.http.Header("Referer") referer: String,
        @retrofit2.http.FieldMap params: @JvmSuppressWildcards Map<String, String>
    ): com.android.purebilibili.data.model.response.SafeCenterSmsVerifyResponse

    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("x/passport-login/oauth2/access_token")
    suspend fun oauth2AccessToken(
        @retrofit2.http.FieldMap params: @JvmSuppressWildcards Map<String, String>
    ): Response<LoginResponse>
    
    // ==========  TV 端登录 (获取 access_token 用于高画质视频) ==========
    
    // HD 扫码申请与轮询使用查询参数签名。
    @retrofit2.http.POST("https://passport.bilibili.com/x/passport-tv-login/qrcode/auth_code")
    suspend fun generateHdQrCode(@QueryMap params: Map<String, String>): TvQrCodeResponse

    @retrofit2.http.POST("https://passport.bilibili.com/x/passport-tv-login/qrcode/poll")
    suspend fun pollHdQrCode(@QueryMap params: Map<String, String>): TvPollResponse

    // TV 端申请二维码
    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("https://passport.bilibili.com/x/passport-tv-login/qrcode/auth_code")
    suspend fun generateTvQrCode(
        @retrofit2.http.FieldMap params: @JvmSuppressWildcards Map<String, String>
    ): TvQrCodeResponse
    
    // TV 端轮询登录状态
    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("https://passport.bilibili.com/x/passport-tv-login/qrcode/poll")
    suspend fun pollTvQrCode(
        @retrofit2.http.FieldMap params: @JvmSuppressWildcards Map<String, String>
    ): TvPollResponse

    /** Confirm a TV QR scanned by an already logged-in BiliPai client.
     *  Same signed contract as the web scan-authorization endpoints: the TV h5 confirm
     *  authenticates via access_key + appkey/appsec sign, not SESSDATA cookies. */
    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("https://passport.bilibili.com/x/passport-tv-login/h5/qrcode/confirm")
    @retrofit2.http.Headers(
        "Origin: https://passport.bilibili.com",
        "app-key: android64",
        "env: prod",
        "User-Agent: Mozilla/5.0 BiliDroid/8.43.0 (bbcallen@gmail.com) os/android model/android mobi_app/android build/8430300 channel/master innerVer/8430300 osVer/15 network/2",
    )
    suspend fun confirmTvQrCode(
        @retrofit2.http.FieldMap signedParams: Map<String, String>,
        @retrofit2.http.Header("Buvid") buvidHeader: String = "",
    ): QrAuthorizationResponse

    //  [新增] TV 端刷新 Token
    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("https://passport.bilibili.com/x/passport-tv-login/h5/refresh")
    suspend fun refreshToken(
        @retrofit2.http.FieldMap params: @JvmSuppressWildcards Map<String, String>
    ): com.android.purebilibili.data.model.response.TvTokenRefreshResponse
}

// ==================== 音频 API ====================
interface AudioApi {
    // 🎵 获取音频基本信息
    @GET("audio/music-service-c/web/song/info")
    suspend fun getSongInfo(
        @Query("sid") sid: Long
    ): com.android.purebilibili.data.model.response.SongInfoResponse

    // 🎵 获取音频流地址
    @GET("audio/music-service-c/web/url")
    suspend fun getSongStream(
        @Query("sid") sid: Long,
        @Query("privilege") privilege: Int = 2,
        @Query("quality") quality: Int = 2
    ): com.android.purebilibili.data.model.response.SongStreamResponse

    // 🎵 获取歌词
    @GET("audio/music-service-c/web/song/lyric")
    suspend fun getSongLyric(
        @Query("sid") sid: Long
    ): com.android.purebilibili.data.model.response.SongLyricResponse
}

// ==================== 私信 API (api.vc.bilibili.com) ====================
interface MessageApi {
    @GET("https://api.bilibili.com/x/relation/followings/search")
    suspend fun searchMessageContacts(
        @Query("vmid") mid: Long,
        @Query("name") name: String,
        @Query("pn") page: Int,
        @Query("ps") pageSize: Int = 50,
    ): FollowingsResponse

    @GET("https://api.bilibili.com/x/msgfeed/like_detail")
    suspend fun getLikeDetail(
        @Query("card_id") cardId: Long,
        @Query("pn") page: Int,
        @Query("last_mid") lastMid: Long = 0,
        @Query("platform") platform: String = "web",
        @Query("mobi_app") mobiApp: String = "web",
        @Query("build") build: Int = 0,
    ): MessageLikeDetailResponse

    @POST("https://message.bilibili.com/x/sys-msg/del_notify_list")
    suspend fun deleteSystemNotice(
        @Query("csrf") csrf: String,
        @Query("mobi_app") mobiApp: String = "android",
        @retrofit2.http.Body body: kotlinx.serialization.json.JsonObject,
    ): SimpleApiResponse

    @FormUrlEncoded
    @POST("https://api.vc.bilibili.com/x/bplus/im/report/add")
    suspend fun reportPrivateMessage(@FieldMap fields: Map<String, String>): SimpleApiResponse

    // 获取未读私信数
    @GET("session_svr/v1/session_svr/single_unread")
    suspend fun getUnreadCount(
        @Query("unread_type") unreadType: Int = 0,
        @Query("show_unfollow_list") showUnfollowList: Int = 1,
        @Query("show_dustbin") showDustbin: Int = 1,
        @Query("mobi_app") mobiApp: String = "web"
    ): com.android.purebilibili.data.model.response.MessageUnreadResponse

    @GET("https://api.bilibili.com/x/msgfeed/unread")
    suspend fun getFeedUnread(
        @Query("build") build: Int = 0,
        @Query("mobi_app") mobiApp: String = "web",
        @Query("web_location") webLocation: String = "333.1365"
    ): com.android.purebilibili.data.model.response.MessageFeedUnreadResponse

    @GET("https://api.bilibili.com/x/msgfeed/reply")
    suspend fun getReplyFeed(
        @Query("id") cursor: Long? = null,
        @Query("reply_time") cursorTime: Long? = null,
        @Query("platform") platform: String = "web",
        @Query("mobi_app") mobiApp: String = "web",
        @Query("build") build: Int = 0,
        @Query("web_location") webLocation: String = "333.40164"
    ): com.android.purebilibili.data.model.response.MessageFeedReplyResponse

    @GET("https://api.bilibili.com/x/msgfeed/at")
    suspend fun getAtFeed(
        @Query("id") cursor: Long? = null,
        @Query("at_time") cursorTime: Long? = null,
        @Query("platform") platform: String = "web",
        @Query("mobi_app") mobiApp: String = "web",
        @Query("build") build: Int = 0,
        @Query("web_location") webLocation: String = "333.40164"
    ): com.android.purebilibili.data.model.response.MessageFeedAtResponse

    @GET("https://api.bilibili.com/x/msgfeed/like")
    suspend fun getLikeFeed(
        @Query("id") cursor: Long? = null,
        @Query("like_time") cursorTime: Long? = null,
        @Query("platform") platform: String = "web",
        @Query("mobi_app") mobiApp: String = "web",
        @Query("build") build: Int = 0,
        @Query("web_location") webLocation: String = "333.40164"
    ): com.android.purebilibili.data.model.response.MessageFeedLikeResponse

    @GET("https://message.bilibili.com/x/sys-msg/query_notify_list")
    suspend fun getSystemNotices(
        @Query("cursor") cursor: Long? = null,
        @Query("page_size") pageSize: Int = 20,
        @Query("mobi_app") mobiApp: String = "web",
        @Query("build") build: Int = 0
    ): com.android.purebilibili.data.model.response.SystemNoticeResponse

    @GET("https://message.bilibili.com/x/sys-msg/update_cursor")
    suspend fun updateSystemNoticeCursor(
        @Query("csrf") csrf: String,
        @Query("cursor") cursor: Long,
        @Query("has_up") hasUp: Int = 0,
        @Query("build") build: Int = 0,
        @Query("mobi_app") mobiApp: String = "web"
    ): com.android.purebilibili.data.model.response.SimpleApiResponse

    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("https://api.bilibili.com/x/msgfeed/del")
    suspend fun deleteFeedItem(
        @retrofit2.http.Field("tp") type: Int,
        @retrofit2.http.Field("id") id: Long,
        @retrofit2.http.Field("build") build: Int = 0,
        @retrofit2.http.Field("mobi_app") mobiApp: String = "web",
        @retrofit2.http.Field("csrf") csrf: String,
        @retrofit2.http.Field("csrf_token") csrfToken: String
    ): com.android.purebilibili.data.model.response.SimpleApiResponse

    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("https://api.bilibili.com/x/msgfeed/notice")
    suspend fun setFeedNotice(
        @retrofit2.http.Field("id") id: Long,
        @retrofit2.http.Field("notice_state") noticeState: Int,
        @retrofit2.http.Field("tp") type: Int = 0,
        @retrofit2.http.Field("platform") platform: String = "web",
        @retrofit2.http.Field("build") build: Int = 0,
        @retrofit2.http.Field("mobi_app") mobiApp: String = "web",
        @retrofit2.http.Field("csrf") csrf: String,
        @retrofit2.http.Field("csrf_token") csrfToken: String
    ): com.android.purebilibili.data.model.response.SimpleApiResponse

    // 获取会话列表
    @GET("session_svr/v1/session_svr/get_sessions")
    suspend fun getSessions(
        @Query("session_type") sessionType: Int = 4,  // 4=所有
        @Query("group_fold") groupFold: Int = 1,
        @Query("unfollow_fold") unfollowFold: Int = 0,
        @Query("sort_rule") sortRule: Int = 2,
        @Query("size") size: Int = 20,
        @Query("build") build: Int = 0,  //  需要此参数才能获取account_info
        @Query("mobi_app") mobiApp: String = "web",
        @Query("web_location") webLocation: String = "333.999",  //  网页位置标识
        @Query("pn") pn: Int = 1,  //  页码 (第几页)
        @Query("end_ts") endTs: Long = 0  //  结束时间戳 (游标)
    ): com.android.purebilibili.data.model.response.SessionListResponse

    @GET("session_svr/v1/session_svr/session_detail")
    suspend fun getSessionDetail(
        @Query("talker_id") talkerId: Long,
        @Query("session_type") sessionType: Int,
        @Query("build") build: Int = 0,
        @Query("mobi_app") mobiApp: String = "web"
    ): com.android.purebilibili.data.model.response.SessionDetailResponse

    @GET("link_setting/v1/link_setting/is_limit")
    suspend fun getSessionLimit(
        @Query("uid") uid: Long,
        @Query("type") type: Int = 1
    ): com.android.purebilibili.data.model.response.MessageSessionLimitResponse

    @GET("link_setting/v1/link_setting/get_msg_dnd")
    suspend fun getMsgDnd(
        @Query("own_uid") ownUid: Long,
        @Query("uids") uid: Long? = null,
        @Query("group_ids") groupId: Long? = null,
        @Query("build") build: Int = 0,
        @Query("mobi_app") mobiApp: String = "web"
    ): com.android.purebilibili.data.model.response.MessageDndResponse

    @GET("link_setting/v1/link_setting/get_session_ss")
    suspend fun getSessionPushSetting(
        @Query("talker_uid") talkerUid: Long,
        @Query("build") build: Int = 0,
        @Query("mobi_app") mobiApp: String = "web"
    ): com.android.purebilibili.data.model.response.MessageSessionPushResponse
    
    // 获取私信消息记录
    @GET("svr_sync/v1/svr_sync/fetch_session_msgs")
    suspend fun fetchSessionMsgs(
        @Query("talker_id") talkerId: Long,
        @Query("session_type") sessionType: Int = 1,
        @Query("size") size: Int = 20,
        @Query("begin_seqno") beginSeqno: Long = 0,
        @Query("end_seqno") endSeqno: Long = 0,
        @Query("mobi_app") mobiApp: String = "web"
    ): com.android.purebilibili.data.model.response.MessageHistoryResponse
    
    // 发送私信
    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("web_im/v1/web_im/send_msg")
    suspend fun sendMsg(
        @retrofit2.http.Field("msg[sender_uid]") senderUid: Long,
        @retrofit2.http.Field("msg[receiver_id]") receiverId: Long,
        @retrofit2.http.Field("msg[receiver_type]") receiverType: Int = 1,
        @retrofit2.http.Field("msg[msg_type]") msgType: Int = 1,
        @retrofit2.http.Field("msg[content]") content: String,
        @retrofit2.http.Field("msg[timestamp]") timestamp: Long,
        @retrofit2.http.Field("msg[dev_id]") devId: String,
        @retrofit2.http.Field("msg[new_face_version]") newFaceVersion: Int = 1,
        @retrofit2.http.Field("csrf") csrf: String,
        @retrofit2.http.Field("csrf_token") csrfToken: String
    ): com.android.purebilibili.data.model.response.SendMessageResponse
    
    // 设置会话已读
    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("session_svr/v1/session_svr/update_ack")
    suspend fun updateAck(
        @retrofit2.http.Field("talker_id") talkerId: Long,
        @retrofit2.http.Field("session_type") sessionType: Int,
        @retrofit2.http.Field("ack_seqno") ackSeqno: Long,
        @retrofit2.http.Field("csrf") csrf: String,
        @retrofit2.http.Field("csrf_token") csrfToken: String
    ): com.android.purebilibili.data.model.response.SimpleApiResponse
    
    // 置顶/取消置顶会话
    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("session_svr/v1/session_svr/set_top")
    suspend fun setTop(
        @retrofit2.http.Field("talker_id") talkerId: Long,
        @retrofit2.http.Field("session_type") sessionType: Int,
        @retrofit2.http.Field("op_type") opType: Int,  // 0=置顶, 1=取消置顶
        @retrofit2.http.Field("csrf") csrf: String,
        @retrofit2.http.Field("csrf_token") csrfToken: String
    ): com.android.purebilibili.data.model.response.SimpleApiResponse
    
    // 移除会话
    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("session_svr/v1/session_svr/remove_session")
    suspend fun removeSession(
        @retrofit2.http.Field("talker_id") talkerId: Long,
        @retrofit2.http.Field("session_type") sessionType: Int,
        @retrofit2.http.Field("csrf") csrf: String,
        @retrofit2.http.Field("csrf_token") csrfToken: String
    ): com.android.purebilibili.data.model.response.SimpleApiResponse

    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("link_setting/v1/link_setting/set_msg_dnd")
    suspend fun setMsgDnd(
        @retrofit2.http.Field("uid") ownUid: Long?,
        @retrofit2.http.Field("setting") setting: Int,
        @retrofit2.http.Field("dnd_uid") dndUid: Long?,
        @retrofit2.http.Field("dnd_group_id") dndGroupId: Long?,
        @retrofit2.http.Field("csrf") csrf: String,
        @retrofit2.http.Field("csrf_token") csrfToken: String
    ): com.android.purebilibili.data.model.response.SimpleApiResponse

    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("link_setting/v1/link_setting/set_push_ss")
    suspend fun setPushSetting(
        @retrofit2.http.Field("talker_uid") talkerUid: Long,
        @retrofit2.http.Field("setting") setting: Int,
        @retrofit2.http.Field("csrf") csrf: String,
        @retrofit2.http.Field("csrf_token") csrfToken: String
    ): com.android.purebilibili.data.model.response.SimpleApiResponse

    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("session_svr/v1/session_svr/update_intercept")
    suspend fun updateIntercept(
        @retrofit2.http.Field("talker_id") talkerId: Long,
        @retrofit2.http.Field("status") status: Int,
        @retrofit2.http.Field("csrf") csrf: String,
        @retrofit2.http.Field("csrf_token") csrfToken: String
    ): com.android.purebilibili.data.model.response.SimpleApiResponse

    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("session_svr/v1/session_svr/batch_update_dustbin_ack")
    suspend fun batchUpdateDustbinAck(
        @retrofit2.http.Field("csrf") csrf: String,
        @retrofit2.http.Field("csrf_token") csrfToken: String
    ): com.android.purebilibili.data.model.response.SimpleApiResponse

    @retrofit2.http.FormUrlEncoded
    @retrofit2.http.POST("session_svr/v1/session_svr/batch_rm_dustbin")
    suspend fun batchRemoveDustbin(
        @retrofit2.http.Field("csrf") csrf: String,
        @retrofit2.http.Field("csrf_token") csrfToken: String
    ): com.android.purebilibili.data.model.response.SimpleApiResponse
}

object NetworkModule {
    @Volatile
    var appContext: Context? = null
        private set
    private val appSessionCookieJar = AppSessionCookieJar()
    private var playbackAccountKey: String? = null
    private var playbackAccountApi: BilibiliApi? = null
    private var playbackAccountBangumiApi: BangumiApi? = null

    private val dnsNetworkCallbackRegistered = java.util.concurrent.atomic.AtomicBoolean(false)
    private val firstDnsNetworkAvailable = CompletableDeferred<Boolean>()
    private val dnsNetworkMonitorScope = kotlinx.coroutines.CoroutineScope(
        kotlinx.coroutines.SupervisorJob() + Dispatchers.IO
    )

    private val homeWarmupHosts = listOf(
        "api.bilibili.com",
        "i0.hdslb.com",
        "i1.hdslb.com",
        "i2.hdslb.com",
        "app.bilibili.com",
        "api.live.bilibili.com",
    )

    fun init(context: Context, config: CoreNetworkConfig = CoreNetworkConfig()) {
        CoreNetworkRuntime.config = config
        appContext = context.applicationContext
        dnsNetworkMonitorScope.launch { prewarmNetworkSettings(context.applicationContext) }
        registerDnsInvalidationOnNetworkChange(context.applicationContext)
    }

    /** 在 IO 线程恢复实际使用的配置，避免在启动清单中重复维护偏好文件名。 */
    fun prewarmNetworkSettings(context: Context) {
        com.android.purebilibili.core.store.NetworkProxyStore.init(context)
        com.android.purebilibili.core.store.AppDohStore.init(context)
        com.android.purebilibili.core.store.GithubMirrorStore.init(context)
    }

    private fun registerDnsInvalidationOnNetworkChange(context: Context) {
        if (!dnsNetworkCallbackRegistered.compareAndSet(false, true)) return
        val appContext = context.applicationContext
        // 放到后台 IO 线程注册默认网络回调，避免冷启动主线程执行 ConnectivityManager Binder IPC，
        // 也不做额外 activeNetwork 同步查询。
        dnsNetworkMonitorScope.launch {
            val manager = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager
            if (manager == null) {
                firstDnsNetworkAvailable.complete(false)
                return@launch
            }
            val tracker = NetworkDnsInvalidationTracker()
            runCatching {
                manager.registerDefaultNetworkCallback(object : android.net.ConnectivityManager.NetworkCallback() {
                    override fun onAvailable(network: android.net.Network) {
                        if (tracker.onAvailable(network.toString())) {
                            clearAppDnsCache()
                        }
                        firstDnsNetworkAvailable.complete(true)
                    }

                    override fun onLost(network: android.net.Network) {
                        if (tracker.onLost(network.toString())) {
                            clearAppDnsCache()
                        }
                    }

                    override fun onLinkPropertiesChanged(
                        network: android.net.Network,
                        linkProperties: android.net.LinkProperties,
                    ) {
                        val privateDnsActive = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                            linkProperties.isPrivateDnsActive
                        } else {
                            false
                        }
                        val privateDnsServerName = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                            linkProperties.privateDnsServerName
                        } else {
                            null
                        }
                        val signature = buildNetworkDnsSignature(
                            dnsServerAddresses = linkProperties.dnsServers.map { it.hostAddress.orEmpty() },
                            isPrivateDnsActive = privateDnsActive,
                            privateDnsServerName = privateDnsServerName,
                        )
                        if (tracker.onLinkPropertiesChanged(network.toString(), signature)) {
                            clearAppDnsCache()
                        }
                    }
                })
            }.onFailure {
                firstDnsNetworkAvailable.complete(false)
                CoreDataLog.w("ApiClient", "Unable to register the default network callback", it)
            }
        }
    }

    /** 冷启动异步预解析高频 B 站域名，减少首屏接口与封面首次建连 DNS 阻塞。 */
    suspend fun prewarmHomeHosts() = coroutineScope {
        if (!firstDnsNetworkAvailable.await()) return@coroutineScope
        val dns = okHttpClient.dns
        homeWarmupHosts.forEach { host ->
            launch(Dispatchers.IO) {
                runCatching { dns.lookup(host) }
            }
        }
    }

    fun clearRuntimeCookies() {
        appSessionCookieJar.clear()
    }

    /**
     * 账号切换或退出登录时清空共享 HTTP 磁盘缓存，防止 URL 键缓存跨账号回放私有响应；
     * 若客户端尚未初始化则直接清理缓存目录，避免在单元测试或冷启动早期触发初始化。
     */
    fun evictHttpCache(context: Context? = appContext) {
        if (okHttpClientInitialized) {
            runCatching { okHttpClient.cache?.evictAll() }
            return
        }
        val dir = context?.applicationContext?.let { java.io.File(it.cacheDir, "okhttp_cache") } ?: return
        runCatching { if (dir.exists()) dir.deleteRecursively() }
    }

    private val extraConnectionPools =
        java.util.concurrent.CopyOnWriteArrayList<java.lang.ref.WeakReference<okhttp3.ConnectionPool>>()

    /** 注册独立 OkHttpClient 的连接池，统一跟随后台压力驱逐空闲连接而不提前触发懒初始化。 */
    fun registerIdleConnectionPool(pool: okhttp3.ConnectionPool) {
        if (pool === sharedConnectionPool) return
        extraConnectionPools.removeAll { it.get() == null || it.get() === pool }
        extraConnectionPools.add(java.lang.ref.WeakReference(pool))
    }

    /**
     * 后台或内存整理时主动释放空闲的 TCP / TLS 连接与底层 Socket 缓冲区。
     */
    fun evictIdleConnections() {
        clearAppDnsCache()
        runCatching {
            sharedConnectionPool.evictAll()
        }
        val stale = mutableListOf<java.lang.ref.WeakReference<okhttp3.ConnectionPool>>()
        for (ref in extraConnectionPools) {
            val pool = ref.get()
            if (pool == null) {
                stale += ref
            } else {
                runCatching { pool.evictAll() }
            }
        }
        if (stale.isNotEmpty()) {
            extraConnectionPools.removeAll(stale.toSet())
        }
    }

    /**
     * 代理配置变更后清 DNS 缓存、驱逐共享连接池空闲连接并轮换媒体客户端的 ProxySelector 实例，
     * 避免新媒体请求复用变更前已建立的同域名连接而绕过新的 ProxySelector 选路。
     */
    fun onProxySettingsChanged() {
        clearAppDnsCache()
        runCatching {
            sharedConnectionPool.evictAll()
        }
        for (ref in extraConnectionPools) {
            ref.get()?.let { pool -> runCatching { pool.evictAll() } }
        }
        synchronized(playbackClientLock) {
            cachedPlaybackOkHttpClient = null
        }
    }

    @Synchronized
    fun clearPlaybackAccountClient() {
        playbackAccountKey = null
        playbackAccountApi = null
        playbackAccountBangumiApi = null
    }

    fun playbackAccount(): StoredAccountSession? =
        appContext?.let(AccountSessionStore::getPlaybackAccount)

    /**
     * 解析播放账号 + 其客户端缓存键。
     *
     * 账号解析要走 SharedPreferences（含账号解析缓存命中时的字符串比较），属于 I/O；
     * 把它放在 `@Synchronized` 里会让所有取流调用在全局锁上排队。这里在锁**外**完成
     * 解析，锁内只做键比较与客户端缓存读写。
     *
     * 返回 null 表示「使用主账号」（无独立播放账号，或播放账号就是当前主账号）。
     */
    private fun resolvePlaybackAccountClientKey(): Pair<StoredAccountSession, String>? {
        val context = appContext ?: return null
        val account = AccountSessionStore.getPlaybackAccount(context) ?: return null
        if (account.mid == TokenManager.midCache) return null
        val key = "${account.mid}:${account.sessData.hashCode()}:${account.buvid3.hashCode()}"
        return account to key
    }

    /**
     * Returns a client scoped to the optional playback account. It never changes
     * the app's primary account or grants entitlements locally: Bilibili still
     * decides access from the selected account's own server-side session.
     */
    fun playbackApi(): BilibiliApi {
        val resolved = resolvePlaybackAccountClientKey() ?: return api
        return requireNotNull(ensurePlaybackAccountApi(resolved.first, resolved.second))
    }

    fun playbackBangumiApi(): BangumiApi {
        val resolved = resolvePlaybackAccountClientKey() ?: return bangumiApi
        return requireNotNull(ensurePlaybackAccountBangumiApi(resolved.first, resolved.second))
    }

    /** 锁内只做键比较与缓存读写；账号解析与 Retrofit 构建都在锁外完成。 */
    @Synchronized
    private fun ensurePlaybackAccountApi(
        account: StoredAccountSession,
        key: String,
    ): BilibiliApi? {
        if (playbackAccountKey == key && playbackAccountApi != null && playbackAccountBangumiApi != null) {
            return playbackAccountApi
        }
        buildPlaybackAccountClientsLocked(account, key)
        return playbackAccountApi
    }

    @Synchronized
    private fun ensurePlaybackAccountBangumiApi(
        account: StoredAccountSession,
        key: String,
    ): BangumiApi? {
        if (playbackAccountKey == key && playbackAccountApi != null && playbackAccountBangumiApi != null) {
            return playbackAccountBangumiApi
        }
        buildPlaybackAccountClientsLocked(account, key)
        return playbackAccountBangumiApi
    }

    /**
     * 调用方须持有本对象锁。Retrofit 构建本身无 I/O，但会分配若干对象；
     * 仅在缓存键变化（账号切换）时才执行。
     */
    private fun buildPlaybackAccountClientsLocked(account: StoredAccountSession, key: String) {
        val client = okHttpClient.newBuilder()
            .cache(null)
            .cookieJar(okhttp3.CookieJar.NO_COOKIES)
            .addInterceptor { chain ->
                chain.proceed(bindPlaybackAccountCookieSession(chain.request(), account))
            }
            .build()
        val retrofit = Retrofit.Builder()
            .baseUrl("https://api.bilibili.com/")
            .client(client)
            .addConverterFactory(json.asStreamingConverterFactory("application/json".toMediaType()))
            .build()
        playbackAccountApi = retrofit.create(BilibiliApi::class.java)
        playbackAccountBangumiApi = retrofit.create(BangumiApi::class.java)
        playbackAccountKey = key
    }

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    fun resolveSharedNetworkProtocols(): List<Protocol> {
        return listOf(Protocol.HTTP_2, Protocol.HTTP_1_1)
    }

    fun resolveApiHttpCacheBudgetBytes(): Long {
        return 32L * 1024 * 1024
    }

    fun resolveAndroidHdLoginAppKeyHeader(encodedPath: String): String? {
        return when (encodedPath) {
            "/x/passport-login/sms/send",
            "/x/passport-login/login/sms",
            "/x/passport-login/oauth2/login",
            "/x/passport-login/oauth2/access_token",
            "/x/safecenter/user/info",
            "/x/safecenter/captcha/pre",
            "/x/safecenter/common/sms/send",
            "/x/safecenter/login/tel/verify" -> "android_hd"
            else -> null
        }
    }

    /**
     * Dynamic proxy: app HTTP proxy when enabled, else system proxy / VPN.
     * Read live from [NetworkProxyStore] so toggle works without rebuilding clients.
     */
    fun buildAppProxySelector(): java.net.ProxySelector {
        return object : java.net.ProxySelector() {
            override fun select(uri: java.net.URI?): List<Proxy> {
                val settings = com.android.purebilibili.core.store.NetworkProxyStore.getSync()
                val systemProxies = runCatching {
                    getDefault()?.select(uri).orEmpty()
                }.getOrDefault(emptyList())
                return com.android.purebilibili.core.network.policy.selectAppHttpProxies(
                    settings = settings,
                    systemProxies = systemProxies,
                    host = uri?.host,
                )
            }

            override fun connectFailed(
                uri: java.net.URI?,
                sa: java.net.SocketAddress?,
                ioe: java.io.IOException?,
            ) {
                com.android.purebilibili.core.network.CoreDataLog.w(
                    "ApiClient",
                    "Proxy connect failed uri=$uri sa=$sa: ${ioe?.message}"
                )
            }
        }
    }

    fun buildPlaybackProxySelector(): java.net.ProxySelector {
        return object : java.net.ProxySelector() {
            override fun select(uri: java.net.URI?): List<Proxy> {
                val settings = com.android.purebilibili.core.store.NetworkProxyStore.getSync()
                return com.android.purebilibili.core.network.policy.selectPlaybackHttpProxies(
                    settings = settings,
                    host = uri?.host,
                )
            }

            override fun connectFailed(
                uri: java.net.URI?,
                sa: java.net.SocketAddress?,
                ioe: java.io.IOException?,
            ) {
                com.android.purebilibili.core.network.CoreDataLog.w(
                    "ApiClient",
                    "Playback proxy connect failed uri=$uri sa=$sa: ${ioe?.message}"
                )
            }
        }
    }

    fun buildPlaybackOkHttpClient(sharedClient: OkHttpClient): OkHttpClient {
        return sharedClient.newBuilder()
            // 默认不继承系统回环代理防 ECONNREFUSED，同时尊重用户显式配置的媒体分流/全局媒体代理与媒体 DoH 避让。
            .dns(buildAppDns(allowHardcodedIpFallback = false, isPlaybackMedia = true))
            .proxySelector(buildPlaybackProxySelector())
            .build()
    }

    // 插件只继承媒体选路，不继承业务拦截器、账号 Cookie 或 API 磁盘缓存。
    val externalMediaOkHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .cookieJar(okhttp3.CookieJar.NO_COOKIES)
            .dns(buildAppDns(allowHardcodedIpFallback = false, isPlaybackMedia = true))
            .proxySelector(buildPlaybackProxySelector())
            .protocols(resolveSharedNetworkProtocols())
            .connectTimeout(15, java.util.concurrent.TimeUnit.SECONDS)
            .readTimeout(20, java.util.concurrent.TimeUnit.SECONDS)
            .build()
            .also { registerIdleConnectionPool(it.connectionPool) }
    }

    // HTTP 缓存目录必须落在应用私有 cacheDir，且仅由主进程独占；
    // 轻量后台进程（:message / :playback / :web）跳过磁盘缓存，避免多进程并发写同一 OkHttp DiskLruCache 导致 journal 损坏。
    // context 未就绪时不挂磁盘缓存，不能回退到 /tmp（Android 上不可写）。
    private fun resolveHttpCacheDirectory(name: String): java.io.File? {
        val context = appContext ?: return null
        if (!isMainAppProcess(context)) return null
        return java.io.File(context.cacheDir, name)
    }

    private fun isMainAppProcess(context: Context): Boolean {
        val processName = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
            android.app.Application.getProcessName()
        } else {
            runCatching {
                java.io.File("/proc/self/cmdline").readText().trim('\u0000', ' ', '\n', '\r')
            }.getOrNull()
        }
        return processName.isNullOrBlank() || processName == context.packageName
    }

    private val sharedConnectionPool = okhttp3.ConnectionPool(
        maxIdleConnections = 10,
        keepAliveDuration = 5,
        timeUnit = java.util.concurrent.TimeUnit.MINUTES
    )
    private val sharedDispatcher = okhttp3.Dispatcher().apply {
        maxRequests = 64
        maxRequestsPerHost = 16
    }

    private val imageConnectionPool = okhttp3.ConnectionPool(
        maxIdleConnections = 12,
        keepAliveDuration = 3,
        timeUnit = java.util.concurrent.TimeUnit.MINUTES
    )
    private val imageDispatcher = okhttp3.Dispatcher().apply {
        maxRequests = 32
        maxRequestsPerHost = 16
    }

    /**
     * 专供 Coil 图片加载的轻量化网络客户端：
     * - 独立连接池与调度器，避免列表封面 CDN 连接挤占业务 API 长连接槽位；
     * - 禁用 OkHttp 磁盘缓存（由 Coil image_cache 唯一负责），消除双份磁盘写入与 32MB API 缓存污染；
     * - 仅附加防盗链 Referer/UA 与 GitHub 静态图镜像（非 GitHub 域名零开销短路），不经过账号锁、Cookie 与失败明细录制。
     */
    val imageOkHttpClient: OkHttpClient by lazy {
        buildImageOkHttpClient()
    }

    fun buildImageOkHttpClient(
        connectionPool: okhttp3.ConnectionPool = imageConnectionPool,
        dispatcher: okhttp3.Dispatcher = imageDispatcher,
    ): OkHttpClient {
        registerIdleConnectionPool(connectionPool)
        val builder = OkHttpClient.Builder()
            .protocols(resolveSharedNetworkProtocols())
            .fastFallback(true)
            .proxySelector(buildAppProxySelector())
            .dns(buildAppDns(allowHardcodedIpFallback = CoreNetworkRuntime.config.allowHardcodedDnsFallback))
            .connectionPool(connectionPool)
            .dispatcher(dispatcher)
            .cache(null)
            .connectTimeout(15, java.util.concurrent.TimeUnit.SECONDS)
            .readTimeout(20, java.util.concurrent.TimeUnit.SECONDS)
            .writeTimeout(15, java.util.concurrent.TimeUnit.SECONDS)
            .callTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .followRedirects(true)
            .followSslRedirects(true)
            .addInterceptor { chain ->
                val original = chain.request()
                val explicitUserAgent = original.header("User-Agent")
                val explicitReferer = original.header("Referer")
                val needsBiliReferer = usesDefaultBilibiliHeaders(original.url.host) && explicitReferer.isNullOrBlank()
                if (!explicitUserAgent.isNullOrBlank() && !needsBiliReferer) {
                    return@addInterceptor chain.proceed(original)
                }
                val requestBuilder = original.newBuilder()
                if (explicitUserAgent.isNullOrBlank()) {
                    requestBuilder.header(
                        "User-Agent",
                        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
                    )
                }
                if (needsBiliReferer) {
                    requestBuilder.header("Referer", "https://www.bilibili.com")
                }
                chain.proceed(requestBuilder.build())
            }
            .addInterceptor(GithubMirrorInterceptor())
        if (shouldEnableTrustAllCertificates(CoreNetworkRuntime.config.debug)) {
            val trustAllCerts = arrayOf<TrustManager>(object : X509TrustManager {
                override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) {}
                override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) {}
                override fun getAcceptedIssuers(): Array<X509Certificate> = arrayOf()
            })
            val sslContext = SSLContext.getInstance("SSL")
            sslContext.init(null, trustAllCerts, SecureRandom())
            builder.sslSocketFactory(sslContext.socketFactory, trustAllCerts[0] as X509TrustManager)
                .hostnameVerifier { _, _ -> true }
        }
        return builder.build()
    }

    @Volatile
    private var okHttpClientInitialized = false

    val okHttpClient: OkHttpClient by lazy {
        val builder = OkHttpClient.Builder()
            // 连接恢复由 OkHttp 处理，避免超时后再次完整重放请求。
            .eventListenerFactory { NetworkFailureEventListener() }
            .addInterceptor(ResponseCompressionInterceptor)
            .protocols(resolveSharedNetworkProtocols())
            .fastFallback(true)
            .proxySelector(buildAppProxySelector())
            //  [新增] 超时配置，提高网络稳定性
            .connectTimeout(15, java.util.concurrent.TimeUnit.SECONDS)
            .readTimeout(20, java.util.concurrent.TimeUnit.SECONDS)
            .writeTimeout(15, java.util.concurrent.TimeUnit.SECONDS)
            //  [性能优化] HTTP 磁盘缓存 - 32MB，减少重复请求；context 未就绪时跳过
            .apply {
                resolveHttpCacheDirectory("okhttp_cache")?.let { dir ->
                    cache(okhttp3.Cache(
                        directory = dir,
                        maxSize = resolveApiHttpCacheBudgetBytes()
                    ))
                }
            }
            //  [性能优化] 共享连接池与调度器，复用空闲连接并避免多客户端重复维护线程池
            .connectionPool(sharedConnectionPool)
            .dispatcher(sharedDispatcher)
            //  [新增] 自动重试和重定向
            .retryOnConnectionFailure(true)
            .followRedirects(true)
            .followSslRedirects(true)
        
        if (shouldEnableTrustAllCertificates(CoreNetworkRuntime.config.debug)) {
            val trustAllCerts = arrayOf<TrustManager>(object : X509TrustManager {
                override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) {}
                override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) {}
                override fun getAcceptedIssuers(): Array<X509Certificate> = arrayOf()
            })
            val sslContext = SSLContext.getInstance("SSL")
            sslContext.init(null, trustAllCerts, SecureRandom())
            builder.sslSocketFactory(sslContext.socketFactory, trustAllCerts[0] as X509TrustManager)
                .hostnameVerifier { _, _ -> true }
        }
        
        builder
            .dns(buildAppDns(
                allowHardcodedIpFallback = CoreNetworkRuntime.config.allowHardcodedDnsFallback
            ))
            // 普通第三方响应 Cookie 使用独立临时 jar；账号 Cookie 在网络入口绑定。
            .cookieJar(appSessionCookieJar)
            .addInterceptor { chain ->
                chain.proceed(bindBilibiliAccountSession(chain.request()))
            }
            .addInterceptor { chain ->
                val original = chain.request()
                val url = original.url
                var referer = "https://www.bilibili.com"
                
                //  如果请求中包含 bvid，构造更具体的 Referer (解决 412 问题)
                val bvid = url.queryParameter("bvid")
                if (!bvid.isNullOrEmpty()) {
                    referer = "https://www.bilibili.com/video/$bvid"
                }
                
                //  如果是 Space API 请求，使用 space.bilibili.com 作为 Referer
                val mid = url.queryParameter("mid") ?: url.queryParameter("vmid")
                if (url.encodedPath.contains("/x/space/") && !mid.isNullOrEmpty()) {
                    referer = "https://space.bilibili.com/$mid"
                }
                
                //  [新增] 直播 API Referer 处理
                if (url.host == "api.live.bilibili.com") {
                    val roomId = url.queryParameter("room_id") ?: url.queryParameter("id")
                    referer = if (!roomId.isNullOrEmpty()) {
                        "https://live.bilibili.com/$roomId"
                    } else {
                        "https://live.bilibili.com"
                    }
                }
                
                //  [修复] 弹幕 API 需要使用视频页面作为 Referer (解决 412 问题)
                if (url.encodedPath.contains("/dm/list.so") || url.encodedPath.contains("/x/v1/dm/")) {
                    referer = "https://www.bilibili.com/video/"
                }

                //  [修复] 动态接口使用动态页 Referer/Origin，降低 412 触发概率
                val isDynamicEndpoint = url.encodedPath.contains("/x/polymer/web-dynamic/") ||
                    url.encodedPath.contains("/x/dynamic/")
                if (isDynamicEndpoint) {
                    referer = "https://t.bilibili.com/"
                }

                val isFavoriteEndpoint = url.encodedPath.contains("/x/v3/fav/") ||
                    url.encodedPath.contains("/x/space/fav/")
                if (isFavoriteEndpoint) {
                    val mediaId = url.queryParameter("media_id")
                    val favoriteMid = url.queryParameter("up_mid")
                        ?: TokenManager.midCache?.takeIf { it > 0L }?.toString()
                    referer = when {
                        // 新版收藏夹内容页已迁移到 /list/ml...；Referer 与 Origin 必须同源。
                        !mediaId.isNullOrEmpty() ->
                            "https://www.bilibili.com/list/ml$mediaId"
                        !favoriteMid.isNullOrEmpty() ->
                            "https://space.bilibili.com/$favoriteMid/favlist"
                        else -> "https://space.bilibili.com/"
                    }
                }

                var origin = "https://www.bilibili.com"
                if (url.host == "api.live.bilibili.com") {
                    origin = "https://live.bilibili.com"
                }
                if (isDynamicEndpoint) {
                    origin = "https://t.bilibili.com"
                }
                if (isFavoriteEndpoint) {
                    origin = if (url.queryParameter("media_id").isNullOrEmpty()) {
                        "https://space.bilibili.com"
                    } else {
                        "https://www.bilibili.com"
                    }
                }

                val androidHdLoginAppKeyHeader = resolveAndroidHdLoginAppKeyHeader(url.encodedPath)
                val loginBuvid = original.header("X-BiliPai-Login-Buvid")
                val isHdFeedRequest = isHdSignedHomeFeedRequest(
                    url.host, url.encodedPath, url.queryParameter("mobi_app"),
                )
                val isFeedDislikeRequest = url.host == "app.bilibili.com" &&
                    (url.encodedPath == "/x/feed/dislike" || url.encodedPath == "/x/feed/dislike/cancel")
                val isStoryFeedRequest = url.host == "app.bilibili.com" &&
                    url.encodedPath == "/x/v2/feed/index/story"
                val usesHdUserAgent = androidHdLoginAppKeyHeader != null ||
                    isHdFeedRequest ||
                    (isFeedDislikeRequest && url.queryParameter("appkey") == AppSignUtils.ANDROID_HD_APP_KEY) ||
                    (isStoryFeedRequest && url.queryParameter("mobi_app") == "android_hd")
                val isSpaceAppRequest = url.host == "app.bilibili.com" &&
                    (url.encodedPath == "/x/v2/space" || url.encodedPath == "/x/v2/space/likearc")
                val isLiveAppRequest = url.host == "api.live.bilibili.com" &&
                    url.encodedPath.startsWith("/xlive/app-interface/")
                val isAppBiliEndpoint = url.host == "app.bilibili.com" || isLiveAppRequest || androidHdLoginAppKeyHeader != null
                val explicitReferer = original.header("Referer")
                val explicitUserAgent = original.header("User-Agent")
                val useBilibiliHeaders = usesDefaultBilibiliHeaders(url.host)
                val builder = original.newBuilder()
                    .header(
                        "User-Agent",
                        when {
                            !explicitUserAgent.isNullOrBlank() -> explicitUserAgent
                            usesHdUserAgent -> "Mozilla/5.0 BiliDroid/2.0.1 (bbcallen@gmail.com) os/android model/android_hd mobi_app/android_hd build/2001100 channel/master innerVer/2001100 osVer/15 network/2"
                            url.host == "app.bilibili.com" -> "Mozilla/5.0 BiliDroid/8.43.0 (bbcallen@gmail.com) os/android model/android mobi_app/android build/8430300 channel/master innerVer/8430300 osVer/15 network/2"
                            isLiveAppRequest -> {
                                val model = android.os.Build.MODEL.takeIf { !it.isNullOrBlank() } ?: "android"
                                val osVer = android.os.Build.VERSION.RELEASE.takeIf { !it.isNullOrBlank() } ?: "15"
                                "Mozilla/5.0 BiliDroid/8.43.0 (bbcallen@gmail.com) os/android model/$model mobi_app/android build/8430300 channel/master innerVer/8430300 osVer/$osVer network/2"
                            }
                            else -> "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
                        }
                    )
                if (useBilibiliHeaders && !isAppBiliEndpoint && explicitReferer.isNullOrBlank()) {
                    builder.header("Origin", origin) //  动态 Origin 头
                }
                if (androidHdLoginAppKeyHeader != null) {
                    builder
                        .header("app-key", androidHdLoginAppKeyHeader)
                        .header("buvid", loginBuvid ?: TokenManager.buvid3Cache.orEmpty())
                        .removeHeader("X-BiliPai-Login-Buvid")
                        .header("bili-http-engine", "cronet")
                        .header("env", "prod")
                        .header("x-bili-trace-id", "11111111111111111111111111111111:1111111111111111:0:0")
                } else if (isSpaceAppRequest) {
                    val appBuvid = loginBuvid ?: TokenManager.buvid3Cache.orEmpty()
                    if (appBuvid.isNotBlank()) {
                        builder.header("buvid", appBuvid)
                    }
                    builder
                        .removeHeader("X-BiliPai-Login-Buvid")
                        .header("bili-http-engine", "cronet")
                        .header("env", "prod")
                        .header("app-key", "android64")
                        .header("x-bili-aurora-zone", "sh001")
                } else if (isFeedDislikeRequest || isStoryFeedRequest) {
                    val account = original.tag(AccountCookieSession::class.java)?.seed
                    val mid = account?.get("DedeUserID") ?: TokenManager.midCache?.takeIf { it > 0L }?.toString()
                    val appBuvid = account?.get("buvid3") ?: TokenManager.buvid3Cache.orEmpty()
                    if (appBuvid.isNotBlank()) {
                        builder.header("buvid", appBuvid)
                    }
                    builder
                        .header("env", "prod")
                        .header("app-key", if (usesHdUserAgent) "android_hd" else "android64")
                        .header("x-bili-aurora-zone", "sh001")
                        .header("x-bili-aurora-eid", mid?.let(::encodeBiliAuroraEid).orEmpty())
                    if (mid != null) builder.header("x-bili-mid", mid)
                    if (explicitReferer.isNullOrBlank()) builder.header("Referer", "https://www.bilibili.com")
                } else if (isLiveAppRequest) {
                    val appBuvid = TokenManager.buvid3Cache.orEmpty()
                    if (appBuvid.isNotBlank()) {
                        builder.header("Buvid", appBuvid)
                    }
                    builder
                        .header("env", "prod")
                        .header("app-key", "android64")
                        .header("bili-http-engine", "cronet")
                }
                if (isHdFeedRequest) {
                    val account = original.tag(AccountCookieSession::class.java)?.seed
                    val mid = account?.get("DedeUserID")
                    builder
                        .header("app-key", "android64")
                        .header("buvid", account?.get("buvid3") ?: TokenManager.buvid3Cache.orEmpty())
                        .header("fp_local", HOME_FEED_FP)
                        .header("fp_remote", HOME_FEED_FP)
                        .header("session_id", HOME_FEED_SESSION_ID)
                        .header("env", "prod")
                        .header("bili-http-engine", "cronet")
                        .header("x-bili-trace-id", "11111111111111111111111111111111:1111111111111111:0:0")
                        .header("x-bili-aurora-eid", mid?.let(::encodeBiliAuroraEid).orEmpty())
                        .header("x-bili-aurora-zone", "sh001")
                    if (mid != null) builder.header("x-bili-mid", mid)
                    if (explicitReferer.isNullOrBlank()) builder.header("Referer", "https://www.bilibili.com")
                }
                if (androidHdLoginAppKeyHeader != null) {
                    // Match PiliPlus LoginHttp.headers exactly for Passport App requests.
                    builder
                        .header("x-bili-aurora-eid", "")
                        .header("x-bili-aurora-zone", "")
                        .header("Content-Type", "application/x-www-form-urlencoded; charset=utf-8")
                }
                
                // Web 签名请求同样保留来源页；显式来源由调用方控制。
                if (useBilibiliHeaders && explicitReferer.isNullOrBlank() && !isAppBiliEndpoint) {
                    builder.header("Referer", referer)
                }

                val request = builder.build()
                val shouldLogRoutineHttp = shouldLogRoutineApiRequest(request.url.host, request.url.encodedPath)
                val requestStartNs = if (shouldLogRoutineHttp) System.nanoTime() else 0L

                try {
                    val response = chain.proceed(request)
                    if (shouldLogRoutineHttp) {
                        val elapsedMs = (System.nanoTime() - requestStartNs) / 1_000_000L
                        val authLabel = if (useBilibiliHeaders) {
                            val hasSess = !TokenManager.sessDataCache.isNullOrEmpty()
                            val hasCsrf = !TokenManager.csrfCache.isNullOrEmpty()
                            "biliAuth=sess:$hasSess/csrf:$hasCsrf"
                        } else {
                            "biliAuth=omitted"
                        }
                        com.android.purebilibili.core.network.CoreDataLog.d(
                            "ApiClient",
                            "${request.method} ${request.url.host}${request.url.encodedPath} -> ${response.code} (${response.protocol}, ${elapsedMs}ms, $authLabel)"
                        )
                    }
                    if (response.code >= 500 || response.code == 429 || response.code == 412) {
                        CoreDataLog.reportApiError(
                            endpoint = "${request.method} ${request.url.encodedPath}",
                            httpCode = response.code,
                            errorMessage = "HTTP ${response.code}"
                        )
                    }
                    response
                } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                    if (shouldReportNetworkFailure(
                            callCanceled = chain.call().isCanceled(),
                            throwable = e
                        )
                    ) {
                        CoreDataLog.reportApiError(
                            endpoint = "${request.method} ${request.url.encodedPath}",
                            httpCode = -1,
                            errorMessage = e.message ?: e.javaClass.simpleName
                        )
                    }
                    throw e
                }
            }
            // 最终网络请求与响应固定使用同一账号的完整 Cookie 集合。
            .addInterceptor(GithubMirrorInterceptor())
            .addNetworkInterceptor(AccountCookieInterceptor())
            .build()
            .also { okHttpClientInitialized = true }
    }

    private val playbackClientLock = Any()

    @Volatile
    private var cachedPlaybackOkHttpClient: OkHttpClient? = null

    val playbackOkHttpClient: OkHttpClient
        get() = cachedPlaybackOkHttpClient ?: synchronized(playbackClientLock) {
            cachedPlaybackOkHttpClient ?: buildPlaybackOkHttpClient(okHttpClient).also {
                cachedPlaybackOkHttpClient = it
            }
        }
    
    //  [新增] Guest OkHttpClient - 不带登录凭证，用于风控时的降级
    // 当登录用户遭遇风控 (-351) 时，可以尝试以游客身份获取视频
    val guestOkHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .eventListenerFactory { NetworkFailureEventListener() }
            .addInterceptor(ResponseCompressionInterceptor)
            // Guest requests use the same platform ECH support without debug IP fallback.
            .dns(buildAppDns(allowHardcodedIpFallback = false))
            .protocols(resolveSharedNetworkProtocols())
            .fastFallback(true)
            .proxySelector(buildAppProxySelector())
            .connectionPool(sharedConnectionPool)
            .dispatcher(sharedDispatcher)
            .connectTimeout(15, java.util.concurrent.TimeUnit.SECONDS)
            .readTimeout(20, java.util.concurrent.TimeUnit.SECONDS)
            .writeTimeout(15, java.util.concurrent.TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .followRedirects(true)
            .followSslRedirects(true)
            //  风控降级流量与主客户端访问同一批 B 站 API，装一份独立 HTTP 缓存
            //  （目录独立，okhttp3.Cache 不能被两个客户端共享同一实例）
            .apply {
                resolveHttpCacheDirectory("okhttp_cache_guest")?.let { dir ->
                    cache(okhttp3.Cache(
                        directory = dir,
                        maxSize = resolveApiHttpCacheBudgetBytes() / 2
                    ))
                }
            }
            //  CookieJar 使用全新的 buvid3，不复用可能被污染的 buvid3Cache
            .cookieJar(object : okhttp3.CookieJar {
                // 为 guest 模式生成独立的 buvid3，避免复用被风控的 buvid3
                private val guestBuvid3: String by lazy { 
                    UUID.randomUUID().toString().replace("-", "") + "infoc"
                }
                
                override fun saveFromResponse(url: okhttp3.HttpUrl, cookies: List<okhttp3.Cookie>) {
                    // 不保存任何 cookie
                }
                
                override fun loadForRequest(url: okhttp3.HttpUrl): List<okhttp3.Cookie> {
                    val cookies = mutableListOf<okhttp3.Cookie>()
                    
                    //  使用全新生成的 guestBuvid3，不使用 TokenManager.buvid3Cache
                    cookies.add(okhttp3.Cookie.Builder()
                        .domain(url.host)
                        .name("buvid3")
                        .value(guestBuvid3)
                        .build())
                    
                    com.android.purebilibili.core.network.CoreDataLog.d(
                        "GuestCookieJar",
                        " ${url.encodedPath} request: guest mode with fresh buvid3=${guestBuvid3.take(15)}..."
                    )
                    
                    return cookies
                }
            })
            .addInterceptor { chain ->
                val original = chain.request()
                val url = original.url
                var referer = "https://www.bilibili.com"
                
                val bvid = url.queryParameter("bvid")
                if (!bvid.isNullOrEmpty()) {
                    referer = "https://www.bilibili.com/video/$bvid"
                }

                val isWbiEndpoint = url.encodedPath.contains("/wbi/")
                val builder = original.newBuilder()
                    .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36")
                    .header("Origin", "https://www.bilibili.com")

                if (!isWbiEndpoint) {
                    builder.header("Referer", referer)
                }
                
                val request = builder.build()
                try {
                    val response = chain.proceed(request)
                    com.android.purebilibili.core.network.CoreDataLog.d(
                        "ApiClient",
                        " Guest network protocol: ${response.protocol} ${request.url.host}${request.url.encodedPath}"
                    )
                    if (response.code >= 500 || response.code == 429 || response.code == 412) {
                        CoreDataLog.reportApiError(
                            endpoint = "guest ${request.method} ${request.url.encodedPath}",
                            httpCode = response.code,
                            errorMessage = "HTTP ${response.code}"
                        )
                    }
                    response
                } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                    if (shouldReportNetworkFailure(
                            callCanceled = chain.call().isCanceled(),
                            throwable = e
                        )
                    ) {
                        CoreDataLog.reportApiError(
                            endpoint = "guest ${request.method} ${request.url.encodedPath}",
                            httpCode = -1,
                            errorMessage = e.message ?: e.javaClass.simpleName
                        )
                    }
                    throw e
                }
            }
            .build()
    }
    
    //  [新增] Guest API - 使用 guestOkHttpClient，用于风控降级
    val guestApi: BilibiliApi by lazy {
        Retrofit.Builder().baseUrl("https://api.bilibili.com/").client(guestOkHttpClient)
            .addConverterFactory(json.asStreamingConverterFactory("application/json".toMediaType())).build()
            .create(BilibiliApi::class.java)
    }

    val api: BilibiliApi by lazy {
        Retrofit.Builder().baseUrl("https://api.bilibili.com/").client(okHttpClient)
            .addConverterFactory(json.asStreamingConverterFactory("application/json".toMediaType())).build()
            .create(BilibiliApi::class.java)
    }
    val passportApi: PassportApi by lazy {
        Retrofit.Builder().baseUrl("https://passport.bilibili.com/").client(okHttpClient)
            .addConverterFactory(json.asStreamingConverterFactory("application/json".toMediaType())).build()
            .create(PassportApi::class.java)
    }
    /** Strict TLS and fixed destinations even in Debug builds, with no credential redirects. */
    val qrAuthorizationApi: PassportApi by lazy {
        Retrofit.Builder().baseUrl("https://passport.bilibili.com/")
            .client(createQrAuthorizationClient(okHttpClient))
            .addConverterFactory(json.asStreamingConverterFactory("application/json".toMediaType())).build()
            .create(PassportApi::class.java)
    }
    val searchApi: SearchApi by lazy {
        Retrofit.Builder().baseUrl("https://api.bilibili.com/").client(okHttpClient)
            .addConverterFactory(json.asStreamingConverterFactory("application/json".toMediaType())).build()
            .create(SearchApi::class.java)
    }

    val articleApi: ArticleApi by lazy {
        Retrofit.Builder().baseUrl("https://api.bilibili.com/").client(okHttpClient)
            .addConverterFactory(json.asStreamingConverterFactory("application/json".toMediaType())).build()
            .create(ArticleApi::class.java)
    }
    
    //  动态 API
    val dynamicApi: DynamicApi by lazy {
        Retrofit.Builder().baseUrl("https://api.bilibili.com/").client(okHttpClient)
            .addConverterFactory(json.asStreamingConverterFactory("application/json".toMediaType())).build()
            .create(DynamicApi::class.java)
    }

    /** Dynamic visibility checks must not inherit the signed-in user's cookies. */
    val guestDynamicApi: DynamicApi by lazy {
        Retrofit.Builder().baseUrl("https://api.bilibili.com/").client(guestOkHttpClient)
            .addConverterFactory(json.asStreamingConverterFactory("application/json".toMediaType())).build()
            .create(DynamicApi::class.java)
    }
    
    //  Buvid API (用于获取设备指纹)
    val buvidApi: BuvidApi by lazy {
        Retrofit.Builder().baseUrl("https://api.bilibili.com/").client(okHttpClient)
            .addConverterFactory(json.asStreamingConverterFactory("application/json".toMediaType())).build()
            .create(BuvidApi::class.java)
    }
    
    //  [新增] UP主空间 API
    val spaceApi: SpaceApi by lazy {
        Retrofit.Builder().baseUrl("https://api.bilibili.com/").client(okHttpClient)
            .addConverterFactory(json.asStreamingConverterFactory("application/json".toMediaType())).build()
            .create(SpaceApi::class.java)
    }
    
    //  [新增] 番剧/影视 API
    val bangumiApi: BangumiApi by lazy {
        Retrofit.Builder().baseUrl("https://api.bilibili.com/").client(okHttpClient)
            .addConverterFactory(json.asStreamingConverterFactory("application/json".toMediaType())).build()
            .create(BangumiApi::class.java)
    }
    
    //  [新增] 故事模式 (竖屏短视频) API - 使用 app.bilibili.com
    val storyApi: StoryApi by lazy {
        Retrofit.Builder().baseUrl("https://app.bilibili.com/").client(okHttpClient)
            .addConverterFactory(json.asStreamingConverterFactory("application/json".toMediaType())).build()
            .create(StoryApi::class.java)
    }
    
    //  [新增] 开屏/壁纸 API
    val splashApi: SplashApi by lazy {
        Retrofit.Builder().baseUrl("https://app.bilibili.com/").client(okHttpClient)
            .addConverterFactory(json.asStreamingConverterFactory("application/json".toMediaType())).build()
            .create(SplashApi::class.java)
    }
    
    //  [新增] 私信 API - 使用 api.vc.bilibili.com
    val messageApi: MessageApi by lazy {
        Retrofit.Builder().baseUrl("https://api.vc.bilibili.com/").client(okHttpClient)
            .addConverterFactory(json.asStreamingConverterFactory("application/json".toMediaType())).build()
            .create(MessageApi::class.java)
    }
    
    //  [新增] 音频 API - 使用 www.bilibili.com
    val audioApi: AudioApi by lazy {
        Retrofit.Builder().baseUrl("https://www.bilibili.com/").client(okHttpClient)
            .addConverterFactory(json.asStreamingConverterFactory("application/json".toMediaType())).build()
            .create(AudioApi::class.java)
    }
}

internal fun shouldLogRoutineApiRequest(host: String, encodedPath: String): Boolean {
    val lowerHost = host.lowercase()
    if (lowerHost == "avatars.githubusercontent.com") return false
    if (lowerHost.endsWith(".hdslb.com") &&
        (encodedPath.startsWith("/bfs/archive/") ||
            encodedPath.startsWith("/bfs/face/") ||
            encodedPath.startsWith("/bfs/album/"))
    ) {
        return false
    }
    return true
}
