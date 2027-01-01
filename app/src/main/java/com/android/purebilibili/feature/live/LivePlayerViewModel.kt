// 文件路径: feature/live/LivePlayerViewModel.kt
package com.android.purebilibili.feature.live

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.purebilibili.core.network.NetworkModule
import com.android.purebilibili.core.plugin.PluginManager
import com.android.purebilibili.core.store.AccountSessionIdentity
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.store.TokenManager
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.collectLatest
import com.android.purebilibili.core.util.CrashReporter
import com.android.purebilibili.data.model.response.LiveQuality
import com.android.purebilibili.data.repository.LiveDanmakuReportRequest
import com.android.purebilibili.data.repository.LiveDanmakuSendRequest
import com.android.purebilibili.data.repository.LiveDanmakuPermission
import com.android.purebilibili.data.repository.LiveEmoticonItem
import com.android.purebilibili.data.repository.LiveEmoticonPackage
import com.android.purebilibili.data.repository.LiveRedPocketInfo
import com.android.purebilibili.data.repository.LiveReportReason
import com.android.purebilibili.data.repository.LiveRepository
import com.android.purebilibili.data.repository.LiveShieldInfo
import com.android.purebilibili.data.repository.LiveSuperChatReportRequest
import com.android.purebilibili.data.repository.LiveVoteSnapshot
import com.android.purebilibili.data.repository.buildLiveEmoticonSendRequest
import com.android.purebilibili.plugin.sdk.PlaybackCdnPlugin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import com.android.purebilibili.core.network.socket.DanmakuProtocol
import com.android.purebilibili.data.repository.DanmakuRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import com.android.purebilibili.core.util.toUserFriendlyMessage
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.Job
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import com.android.purebilibili.core.util.FormatUtils
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

/**
 * 直播弹幕 UI 模型
 */
@androidx.compose.runtime.Immutable
@kotlinx.serialization.Serializable
data class LiveDanmakuItem(
    val text: String,
    val color: Int = 16777215, // Default White
    val mode: Int = 1,         // 1=Scroll, 4=Bottom, 5=Top
    val uid: Long = 0,
    val uname: String = "",
    val isSelf: Boolean = false, // 是否自己发送
    val emoticon: com.android.purebilibili.data.model.response.LiveMessageEmote? = null,
    val inlineEmotes: Map<String, com.android.purebilibili.data.model.response.LiveMessageEmote> = emptyMap(),
    val emoticonUrl: String? = null, // [NEW] B站自定义表情 URL
    // [新增] 视觉优化字段
    val medal: com.android.purebilibili.data.model.response.LiveMessageMedal? = null,
    val medalName: String = "",
    val medalLevel: Int = 0,
    val medalColor: Int = 0,
    val userLevel: Int = 0,
    val userLevelKnown: Boolean = false,
    val userRank: Int = 0,
    val userRankKnown: Boolean = false,
    val isAdmin: Boolean = false,
    val guardLevel: Int = 0, // 0=none, 1=总督, 2=提督, 3=舰长
    val replyToName: String = "",
    val replyToUid: Long = 0L,
    val isSuperChat: Boolean = false,
    val superChatId: Long = 0,
    val superChatPrice: String = "",
    val superChatBackgroundColor: Int = 0,
    val superChatHeaderColor: Int = 0,
    val superChatMessageColor: Int = 0,
    val superChatNameColor: Int = 0,
    val superChatFace: String = "",
    val superChatFaceFrame: String = "",
    val superChatHeaderImage: String = "",
    val superChatRawInfo: String = "",
    val dmType: Int = 0,
    val idStr: String = "",
    val reportTs: Long = 0,
    val reportSign: String = "",
    val superChatToken: String = "",
    val superChatReportTs: Long = 0,
    // SC 展示时长（秒），用于全屏大字浮层自动消失
    val superChatDuration: Int = 0,
    val superChatStartTime: Long = 0,
    val superChatEndTime: Long = 0,
    val isSystem: Boolean = false,
    val originRoomId: Long = 0L,
    /** 服务端事件身份（如舰长开通/续费同一笔订单）；非空时聊天历史按其去重。 */
    val eventKey: String = "",
)

@androidx.compose.runtime.Immutable
data class LiveChatMessage(
    val sequence: Long,
    val item: LiveDanmakuItem,
)

/**
 * 主播信息
 */
@androidx.compose.runtime.Immutable
data class AnchorInfo(
    val uid: Long = 0,
    val uname: String = "",
    val face: String = "",
    val followers: Long = 0,
    val officialTitle: String = ""
)

/**
 * 直播间信息
 */
@androidx.compose.runtime.Immutable
data class RoomInfo(
    val roomId: Long = 0,
    val title: String = "",
    val cover: String = "",
    val areaId: Int = 0,
    val areaName: String = "",
    val parentAreaId: Int = 0,
    val parentAreaName: String = "",
    val online: Int = 0,
    val liveStatus: Int = 0,
    val liveStartTime: Long = 0,
    val isPortrait: Boolean = false,
    val background: String = "",
    // 房间页面背景与封面来源独立，空值使用默认背景。
    val appBackground: String = "",
    val watchedText: String = "",
    val onlineRankText: String = "",
    val description: String = "",
    val tags: String = "",
    val isVideoOrientationConfirmed: Boolean = false,
)

/** 高频在线/看过人数统计，与顶层 LivePlayerState 解耦，避免 WebSocket 推送引发整个直播间和播放器重组。 */
@androidx.compose.runtime.Immutable
data class LiveRoomDynamicStats(
    val watchedText: String = "",
    val onlineRankText: String = "",
    val onlineRankCountText: String = "",
)

/**
 * 直播播放器 UI 状态
 */
sealed class LivePlayerState {
    object Loading : LivePlayerState()
    
    @androidx.compose.runtime.Immutable
    data class Success(
        val playUrl: String,
        val allPlayUrls: List<String> = emptyList(),  //  [新增] 所有可用的 CDN URL（用于故障转移）
        val currentUrlIndex: Int = 0,  //  [新增] 当前使用的 URL 索引
        val currentQuality: Int,
        val qualityList: List<LiveQuality>,
        val roomInfo: RoomInfo = RoomInfo(),
        val anchorInfo: AnchorInfo = AnchorInfo(),
        val isFollowing: Boolean = false,
        val isDanmakuEnabled: Boolean = true, // [新增] 弹幕开关状态
        val isAudioOnly: Boolean = false,
        val redPocketInfo: LiveRedPocketInfo? = null,
        val danmakuPermission: LiveDanmakuPermission = LiveDanmakuPermission(),
        val playbackRevision: Long = 0
    ) : LivePlayerState()
    
    data class Error(
        val message: String
    ) : LivePlayerState()
}

sealed interface LivePlayerEvent {
    data class Toast(val message: String) : LivePlayerEvent
    data class LikeFeedback(val message: String) : LivePlayerEvent
    data class DanmakuSent(val message: String) : LivePlayerEvent
    data object EmoticonSent : LivePlayerEvent
}

internal data class LiveShieldLocalFlags(
    val rank: Boolean?,
    val verify: Boolean?,
)

internal fun LiveShieldLocalFlags?.resolveRank(cloudRank: Int): Int = when {
    this == null -> cloudRank
    rank == false -> 0
    else -> maxOf(cloudRank, 1)
}

internal fun LiveShieldLocalFlags?.resolveVerify(cloudVerify: Int): Int = when {
    this == null -> cloudVerify
    verify == false -> 0
    else -> maxOf(cloudVerify, 1)
}

/**
 * 直播播放器 ViewModel - 增强版
 */
class LivePlayerViewModel : ViewModel() {
    companion object {
        private const val MAX_PLAYBACK_RELOAD_ATTEMPTS = 1
        private const val MAX_ACTIVE_SUPER_CHAT_ITEMS = 100
        private const val MAX_SEEN_SUPER_CHAT_IDS = 500
        private const val MAX_CHAT_HISTORY_ITEMS = 200
        private const val CHAT_HISTORY_PUBLISH_INTERVAL_MS = 50L
    }
    
    private val _uiState = MutableStateFlow<LivePlayerState>(LivePlayerState.Loading)
    val uiState = _uiState.asStateFlow()
    private val _liveRoomStats = MutableStateFlow(LiveRoomDynamicStats())
    val liveRoomStats = _liveRoomStats.asStateFlow()
    private val _topRankViewers = MutableStateFlow<List<com.android.purebilibili.data.model.response.LiveContributionRankItem>>(emptyList())
    val topRankViewers = _topRankViewers.asStateFlow()
    private var topRankPreviewJob: Job? = null
    private var topRankBackfillAttemptedRoomId: Long = 0L
    private val _switchingAudioOnly = MutableStateFlow(false)
    val switchingAudioOnly = _switchingAudioOnly.asStateFlow()
    private val _liveSourceProbes = MutableStateFlow<Map<String, LiveHostProbeResult>>(emptyMap())
    internal val liveSourceProbes = _liveSourceProbes.asStateFlow()
    private val _isProbingLiveSources = MutableStateFlow(false)
    val isProbingLiveSources = _isProbingLiveSources.asStateFlow()
    private var liveSourceProbeJob: Job? = null
    
    // 直播弹幕流 (UI 观察此流进行渲染)
    private val _danmakuFlow = MutableSharedFlow<LiveDanmakuItem>(
        replay = 0,
        extraBufferCapacity = 120
    )
    val danmakuFlow = _danmakuFlow.asSharedFlow()

    private val _chatHistory = MutableStateFlow<List<LiveChatMessage>>(emptyList())
    val chatHistory = _chatHistory.asStateFlow()
    // 实时消息、预加载和设置在主线程更新同一份历史，发布时才复制为 UI 快照。
    private val recentChatMessages = ArrayDeque<LiveChatMessage>(MAX_CHAT_HISTORY_ITEMS)
    private val seenSuperChatIds = LinkedHashSet<Long>()
    private var nextChatSequence = 0L
    private var applyingChatBatch = false

    private val _superChatItems = MutableStateFlow<List<LiveDanmakuItem>>(emptyList())
    val superChatItems = _superChatItems.asStateFlow()

    // [新增] 实时 SC 事件流（仅 WS 实时到达的新 SC，不含历史预加载），驱动全屏大字浮层
    private val _superChatFlashFlow = MutableSharedFlow<LiveDanmakuItem>(extraBufferCapacity = 4)
    val superChatFlashFlow: SharedFlow<LiveDanmakuItem> = _superChatFlashFlow

    private val _events = MutableSharedFlow<LivePlayerEvent>(extraBufferCapacity = 16)
    val events = _events.asSharedFlow()

    private val _isSending = MutableStateFlow(false)
    val isSending = _isSending.asStateFlow()
    private var sendJob: kotlinx.coroutines.Job? = null
    private val _replyTarget = MutableStateFlow<LiveDanmakuItem?>(null)
    val replyTarget = _replyTarget.asStateFlow()

    private val _emoticonPackages = MutableStateFlow<List<LiveEmoticonPackage>>(emptyList())
    val emoticonPackages = _emoticonPackages.asStateFlow()
    private val emptyMessageEmoteResolver = LiveMessageEmoteResolver(emptyList())
    private var messageEmoteResolver = emptyMessageEmoteResolver

    private val _shieldInfo = MutableStateFlow<LiveShieldInfo?>(null)
    val shieldInfo = _shieldInfo.asStateFlow()
    private var blockImageOnlyDanmaku = false
    private var danmakuFilter = LiveDanmakuFilterPolicy()
    private val shieldInfoMutex = Mutex()
    private var shieldRoomGeneration = 0L
    private var shieldAccount = TokenManager.accountIdentity.value
    private val _isUpdatingShieldRules = MutableStateFlow(false)
    val isUpdatingShieldRules = _isUpdatingShieldRules.asStateFlow()

    private val _voteSnapshot = MutableStateFlow(LiveVoteSnapshot())
    val voteSnapshot = _voteSnapshot.asStateFlow()
    
    private var danmakuClient: com.android.purebilibili.core.network.socket.LiveDanmakuClient? = null
    private var livePlaybackRequested = true
    private var liveStreamLoadJob: Job? = null
    private var liveRoomInfoJob: Job? = null
    private var redPocketJob: Job? = null
    private var redPocketRequestKey: Pair<Long, AccountSessionIdentity>? = null
    private var followingMutationVersion = 0L
    private var danmakuConnectJob: Job? = null
    private var danmakuCollectJob: Job? = null
    private var liveHeartbeatJob: Job? = null
    private var superChatEnabled = true
    private var superChatExpiryJob: Job? = null
    private val superChatMenuPauses = LiveSuperChatMenuPausePolicy()
    private var followJob: Job? = null
    
    private var enteredRoom: Pair<Long, AccountSessionIdentity>? = null
    private var currentRoomId: Long = 0
    private var currentUid: Long = 0
    private var currentRequestedQuality: Int = 10000
    private var currentAudioOnly: Boolean = false
    // 清晰度记忆：仅首次加载读取一次用户上次选择的清晰度
    private var initialPreferencesLoaded = false
    private var preferredStream: String? = null
    private var preferredCdnHost: String? = null
    private var persistSuperChats = false
    // 进房历史上报去重（每个房间只报一次）
    private var roomEntryReportedFor: Long = 0
    private var resolvedPlayback: ResolvedLivePlayback? = null
    private var activeCandidateIndex: Int = 0
    private var activeUrlIndex: Int = 0
    private var remainingReloadAttempts: Int = MAX_PLAYBACK_RELOAD_ATTEMPTS
    private var nextPlaybackRevision = 0L
    private var sourceAttemptStartedAtMs: Long = 0L

    init {
        viewModelScope.launch {
            TokenManager.accountIdentity.collectLatest { account ->
                if (account == shieldAccount) return@collectLatest
                shieldAccount = account
                _shieldInfo.value = null
                danmakuFilter = LiveDanmakuFilterPolicy(blockImageOnlyDanmaku = blockImageOnlyDanmaku)
                if (currentRoomId > 0L) refreshLiveShieldInfo(currentRoomId)
            }
        }
    }
    
    /**
     * 加载直播流和直播间详情
     */
    fun updateVideoOrientation(width: Int, height: Int, pixelRatio: Float) {
        val portrait = resolveLiveVideoIsPortrait(width, height, pixelRatio) ?: return
        _uiState.update { state ->
            if (state is LivePlayerState.Success &&
                (!state.roomInfo.isVideoOrientationConfirmed || state.roomInfo.isPortrait != portrait)
            ) {
                state.copy(
                    roomInfo = state.roomInfo.copy(isPortrait = portrait, isVideoOrientationConfirmed = true),
                )
            } else state
        }
    }

    fun loadLiveStream(roomId: Long, qn: Int = 10000) {
        val entry = roomId to TokenManager.accountIdentity.value
        // 从用户空间等子页面返回时，新的播放器可直接使用此房间已有的播放状态。
        // 重跑进房会重新预载弹幕历史，并断开仍可用的连接。
        if (enteredRoom == entry &&
            (liveStreamLoadJob?.isActive == true || _uiState.value is LivePlayerState.Success)
        ) {
            resumeLiveHeartbeatIfNeeded()
            if (_uiState.value is LivePlayerState.Success) resumeLiveDanmakuIfNeeded()
            return
        }
        enteredRoom = entry
        resetPlaybackReloadBudget()
        loadLiveStreamInternal(
            roomId = roomId,
            qn = qn,
            showLoading = true,
            reconnectDanmaku = true,
            refreshEmoticons = true
        )
    }

    private fun loadLiveStreamInternal(
        roomId: Long,
        qn: Int,
        showLoading: Boolean,
        reconnectDanmaku: Boolean,
        refreshEmoticons: Boolean,
        audioOnly: Boolean = currentAudioOnly,
    ): Job {
        val changingAudioMode = audioOnly != currentAudioOnly
        if (!changingAudioMode) pauseLiveHeartbeat()
        fun handleLoadFailure(message: String) {
            if (changingAudioMode) _events.tryEmit(LivePlayerEvent.Toast(message))
            else _uiState.value = LivePlayerState.Error(message)
        }
        if (currentRoomId != roomId) {
            shieldRoomGeneration++
            redPocketJob?.cancel()
            _voteSnapshot.value = LiveVoteSnapshot()
            clearChatHistory()
            superChatMenuPauses.clear()
            _superChatItems.value = emptyList()
            superChatExpiryJob?.cancel()
            followJob?.cancel()
            sendJob?.cancel()
            _isSending.value = false
            _replyTarget.value = null
            _shieldInfo.value = null
            danmakuFilter = LiveDanmakuFilterPolicy()
            messageEmoteResolver = emptyMessageEmoteResolver
            _emoticonPackages.value = emptyList()
            currentUid = 0
            resolvedPlayback = null
            liveSourceProbeJob?.cancel()
            _isProbingLiveSources.value = false
            _liveSourceProbes.value = emptyMap()
            danmakuConnectJob?.cancel()
            danmakuCollectJob?.cancel()
            danmakuClient?.disconnect()
            danmakuClient = null
        }
        currentRoomId = roomId
        currentRequestedQuality = qn
        CrashReporter.markLivePlaybackStage("load_stream_request")
        
        liveStreamLoadJob?.cancel()
        if (!changingAudioMode) liveRoomInfoJob?.cancel()
        val loadJob = viewModelScope.launch {
            val startedAtMs = android.os.SystemClock.elapsedRealtime()
            if (showLoading) {
                _uiState.value = LivePlayerState.Loading
                CrashReporter.markLivePlaybackStage("load_stream_loading")
            }

            // 清晰度由当前网络偏好或手动选择传入；初始化线路与 SC 偏好。
            val effectiveQn = qn
            NetworkModule.appContext?.let { preferredCdnHost = SettingsManager.getLiveCdnHost(it).first() }
            if (!initialPreferencesLoaded) {
                initialPreferencesLoaded = true
                val appContext = NetworkModule.appContext
                if (appContext != null) {
                    preferredStream = SettingsManager.getLivePreferredStream(appContext).first()
                    persistSuperChats = SettingsManager.getLiveSuperChatPersistent(appContext).first()
                    setSuperChatEnabled(SettingsManager.getLiveSuperChatEnabled(appContext).first())
                }
            }
            currentRequestedQuality = effectiveQn

            // 播放身份由取流响应确认；附属信息不参与首播成功或失败的判定。
            val playUrlResult = LiveRepository.getLivePlayUrlWithQuality(
                roomId = roomId,
                qn = effectiveQn,
                onlyAudio = audioOnly
            )
            currentCoroutineContext().ensureActive()
            val playData = playUrlResult.getOrElse { error ->
                handleLoadFailure(error.toUserFriendlyMessage(localizedString(R.string.w12_load_failed, "加载失败")))
                CrashReporter.markLivePlaybackStage("load_stream_failed")
                CrashReporter.reportLiveError(roomId, "load_stream_failed", error.message ?: "load failed", error)
                return@launch
            }
            val realRoomId = playData.roomId.takeIf { it > 0L } ?: roomId
            currentRoomId = realRoomId
            currentUid = playData.uid
            val initialRoomInfo = RoomInfo(
                roomId = realRoomId,
                liveStatus = playData.liveStatus ?: 1,
                liveStartTime = playData.liveTime,
                isPortrait = playData.isPortrait ?: false
            )
            val previous = _uiState.value as? LivePlayerState.Success
            val publishedRoomInfo = previous?.roomInfo?.takeIf { it.roomId == realRoomId } ?: initialRoomInfo
            if (!publishResolvedPlayback(
                    data = playData,
                    requestedQn = effectiveQn,
                    roomInfo = publishedRoomInfo,
                    anchorInfo = previous?.anchorInfo?.takeIf { it.uid == currentUid } ?: AnchorInfo(uid = currentUid),
                    isFollowing = previous?.isFollowing ?: false,
                    redPocketInfo = previous?.redPocketInfo,
                    danmakuPermission = previous?.danmakuPermission ?: LiveDanmakuPermission(),
                    audioOnly = audioOnly,
                )
            ) {
                handleLoadFailure(localizedString(R.string.w12_live_stream_url_unavailable, "无法获取直播流地址"))
                CrashReporter.markLivePlaybackStage("stream_url_empty")
                return@launch
            }
            CrashReporter.markLivePlaybackStage("stream_url_ready")
            com.android.purebilibili.core.util.Logger.d(
                "LiveStartup", "room=$realRoomId stage=stream_ready elapsedMs=${android.os.SystemClock.elapsedRealtime() - startedAtMs}"
            )
            if (reconnectDanmaku) startLiveDanmaku(realRoomId)
            val followingVersion = followingMutationVersion
            // 房间资料任务独立于切画质取流，避免首播后马上切画质永久丢失详情。
            if (changingAudioMode) liveRoomInfoJob?.cancel()
            liveRoomInfoJob = viewModelScope.launch {
                if (refreshEmoticons) {
                    launch(Dispatchers.IO) {
                        LiveRepository.getLiveEmoticonPackages(realRoomId).onSuccess { packages ->
                            val resolver = LiveMessageEmoteResolver(packages)
                            val urls = packages.flatMap { it.items }
                                .filter { it.emoji.isNotBlank() && it.url.isNotBlank() }
                                .associate { it.emoji to it.url }
                            val published = withContext(Dispatchers.Main.immediate) {
                                if (currentRoomId != realRoomId) return@withContext false
                                messageEmoteResolver = resolver
                                _emoticonPackages.value = packages
                                true
                            }
                            if (published) {
                                com.android.purebilibili.feature.live.components.DanmakuEmoticonMapper.update(urls)
                            }
                        }
                    }
                }

                val roomDetailDeferred = async {
                    try {
                        NetworkModule.api.getLiveRoomDetail(realRoomId)
                    } catch (e: Exception) {
                        if (e is CancellationException) throw e
                        e.printStackTrace()
                        null
                    }
                }
                val roomH5Deferred = async {
                    LiveRepository.getRoomH5Info(realRoomId, roomIdResolved = true).getOrNull()
                }
                refreshLiveRedPocketInfo(realRoomId)
                launch {
                    LiveRepository.getLiveDanmakuPermission(realRoomId, roomIdResolved = true).onSuccess { permission ->
                        currentCoroutineContext().ensureActive()
                        _uiState.update { current ->
                            if (current is LivePlayerState.Success && current.roomInfo.roomId == realRoomId) {
                                current.copy(danmakuPermission = permission)
                            } else current
                        }
                    }
                }
                launch {
                    LiveRepository.getLiveVoteSnapshot(realRoomId, roomIdResolved = true).onSuccess { vote ->
                        currentCoroutineContext().ensureActive()
                        _voteSnapshot.value = vote
                    }
                }
                val roomDetailResponse = roomDetailDeferred.await()
                val roomH5Snapshot = roomH5Deferred.await()
                currentCoroutineContext().ensureActive()
                // 进房上报（登录态，写入直播观看历史；每房间一次）
                if (roomEntryReportedFor != realRoomId && (TokenManager.midCache ?: 0L) > 0L) {
                    roomEntryReportedFor = realRoomId
                    launch { LiveRepository.reportRoomEntry(realRoomId) }
                }

                var roomInfo = RoomInfo(
                    roomId = realRoomId,
                    liveStatus = playData.liveStatus ?: 1,
                    liveStartTime = playData.liveTime,
                    isPortrait = playData.isPortrait ?: false
                )
                var anchorInfo = AnchorInfo(uid = currentUid)
                var isFollowing = false

                val roomData = roomDetailResponse?.data?.roomInfo
                val anchorData = roomDetailResponse?.data?.anchorInfo

                // 如果主要 API 失败或缺少主播信息，尝试 Fallback 方案
                if (roomDetailResponse?.code != 0 || anchorData == null) {
                    com.android.purebilibili.core.util.Logger.w("LivePlayerVM", "🔴 LiveRoomDetail failed or empty. Starting Fallback...")
                    try {
                        // 1. 获取基础房间信息 (为了拿到 UID 和 在线人数)
                        val roomInfoResp = NetworkModule.api.getRoomInfo(realRoomId)
                        if (roomInfoResp.code == 0 && roomInfoResp.data != null) {
                            val checkedRoomInfoRespData = requireNotNull(roomInfoResp.data)
                            val basicInfo = checkedRoomInfoRespData
                            currentUid = basicInfo.uid

                            // 临时构建 RoomInfo
                            roomInfo = RoomInfo(
                                roomId = basicInfo.room_id.takeIf { it > 0L } ?: realRoomId,
                                title = basicInfo.title,
                                cover = roomH5Snapshot?.cover.orEmpty(),
                                online = basicInfo.online,
                                liveStatus = playData.liveStatus ?: basicInfo.liveStatus,
                                liveStartTime = playData.liveTime,
                                isPortrait = playData.isPortrait ?: false,
                                areaName = basicInfo.areaName,
                                background = roomH5Snapshot?.appBackground.orEmpty()
                            )

                            // 2. 根据 UID 获取用户卡片 (为了拿到头像和名字)
                            if (currentUid > 0) {
                                val cardResp = NetworkModule.api.getUserCard(currentUid)
                                val cardData = cardResp.data
                                val card = cardData?.card
                                if (cardResp.code == 0 && cardData != null && card != null) {
                                    anchorInfo = AnchorInfo(
                                        uid = currentUid,
                                        uname = card.name,
                                        face = card.face,
                                        followers = cardData.follower.toLong(),
                                        officialTitle = card.Official?.title ?: ""
                                    )
                                    com.android.purebilibili.core.util.Logger.d("LivePlayerVM", "🔴 Fallback success: fetched anchor ${card.name}")
                                }
                            }
                        }
                    } catch (e: Exception) {
                        if (e is CancellationException) throw e
                        e.printStackTrace()
                    }
                }

                // 如果主要 API 成功，或者 Fallback 失败但至少有部分数据
                if (anchorData != null || anchorInfo.uid > 0 || roomData != null) {
                     // 优先使用 LiveRoomDetail 的数据（如果不为空）
                     if (roomDetailResponse?.code == 0 && roomDetailResponse.data != null) {
                         val checkedRoomDetailResponseData = requireNotNull(roomDetailResponse.data)
                         val data = checkedRoomDetailResponseData
                         currentUid = data.roomInfo?.uid?.takeIf { it > 0L } ?: currentUid

                         roomInfo = RoomInfo(
                            roomId = data.roomInfo?.roomId?.takeIf { it > 0L } ?: realRoomId,
                            title = data.roomInfo?.title ?: roomInfo.title,
                            cover = data.roomInfo?.let { detailRoom ->
                                detailRoom.cover
                                    .ifBlank { detailRoom.keyframe }
                                    .ifBlank { roomH5Snapshot?.cover.orEmpty() }
                            }
                                ?: roomH5Snapshot?.cover
                                ?: roomInfo.cover,
                            areaId = data.roomInfo?.areaId ?: roomInfo.areaId,
                            areaName = data.roomInfo?.areaName ?: roomInfo.areaName,
                            parentAreaId = data.roomInfo?.parentAreaId ?: roomInfo.parentAreaId,
                            parentAreaName = data.roomInfo?.parentAreaName ?: "",
                            online = data.watchedShow?.num ?: data.roomInfo?.online ?: roomH5Snapshot?.online ?: roomInfo.online,
                            liveStatus = playData.liveStatus ?: data.roomInfo?.liveStatus ?: roomInfo.liveStatus,
                            liveStartTime = playData.liveTime.takeIf { it > 0L } ?: data.roomInfo?.liveStartTime ?: roomH5Snapshot?.liveStartTime ?: 0,
                            isPortrait = playData.isPortrait ?: (data.roomInfo?.liveScreenType == 1),
                            background = data.roomInfo?.background
                                ?.ifBlank { roomH5Snapshot?.appBackground.orEmpty() }
                                ?: roomH5Snapshot?.appBackground.orEmpty(),
                            watchedText = data.watchedShow?.textLarge ?: data.watchedShow?.textSmall ?: roomH5Snapshot?.watchedText.orEmpty(),
                            description = data.roomInfo?.description ?: "",
                            tags = data.roomInfo?.tags ?: ""
                         )

                         anchorInfo = AnchorInfo(
                            uid = currentUid,
                            uname = data.anchorInfo?.baseInfo?.uname ?: localizedString(R.string.w12_live_host_fallback, "主播"),
                            face = data.anchorInfo?.baseInfo?.face ?: "",
                            followers = data.anchorInfo?.relationInfo?.attention ?: 0,
                            officialTitle = data.anchorInfo?.baseInfo?.officialInfo?.title ?: ""
                         )
                     }

                    if (roomH5Snapshot != null) {
                        roomInfo = roomInfo.copy(
                            roomId = roomInfo.roomId.takeIf { it > 0L } ?: roomH5Snapshot.roomId,
                            title = roomInfo.title.ifBlank { roomH5Snapshot.title },
                            cover = roomInfo.cover.ifBlank { roomH5Snapshot.cover },
                            online = roomInfo.online.takeIf { it > 0 } ?: roomH5Snapshot.online,
                            liveStartTime = roomInfo.liveStartTime.takeIf { it > 0L } ?: roomH5Snapshot.liveStartTime,
                            background = roomInfo.background.ifBlank { roomH5Snapshot.appBackground },
                            appBackground = roomH5Snapshot.appBackground,
                            watchedText = roomInfo.watchedText.ifBlank { roomH5Snapshot.watchedText }
                        )
                        anchorInfo = anchorInfo.copy(
                            uname = anchorInfo.uname.ifBlank { roomH5Snapshot.anchorName },
                            face = anchorInfo.face.ifBlank { roomH5Snapshot.anchorFace }
                        )
                    }

                    // 检查关注状态 (通用逻辑)
                    if (currentUid > 0) {
                        try {
                            val relationResp = NetworkModule.api.getRelation(currentUid)
                            if (relationResp.code == 0 && relationResp.data != null) {
                                val checkedRelationRespData = requireNotNull(relationResp.data)
                                isFollowing = checkedRelationRespData.isFollowing
                            }
                        } catch (e: Exception) {
                            if (e is CancellationException) throw e
                            e.printStackTrace()
                        }
                    }

                    com.android.purebilibili.core.util.Logger.d("LivePlayerVM", "🔴 Final State -> Room: ${roomInfo.title}, Anchor: ${anchorInfo.uname}")
                } else {
                    com.android.purebilibili.core.util.Logger.e("LivePlayerVM", "🔴 All attempts to load room info failed.")
                }

                currentCoroutineContext().ensureActive()
                com.android.purebilibili.core.util.Logger.d(
                    "LiveStartup", "room=$realRoomId stage=details_ready elapsedMs=${android.os.SystemClock.elapsedRealtime() - startedAtMs}"
                )
                if (roomInfo.watchedText.isNotBlank()) {
                    _liveRoomStats.update { stats ->
                        if (stats.watchedText.isBlank()) stats.copy(watchedText = roomInfo.watchedText) else stats
                    }
                }
                // 保留等待期间发生的线路、画质和播放意图变化；补齐详情不触发 prepare。
                _uiState.update { current ->
                    if (current is LivePlayerState.Success && current.roomInfo.roomId == realRoomId) {
                        current.copy(
                            roomInfo = mergeLiveRoomMetadata(current.roomInfo, publishedRoomInfo, roomInfo),
                            anchorInfo = if (followingVersion == followingMutationVersion) anchorInfo else anchorInfo.copy(
                                followers = (anchorInfo.followers + when {
                                    current.isFollowing == isFollowing -> 0
                                    current.isFollowing -> 1
                                    else -> -1
                                }).coerceAtLeast(0L)
                            ),
                            isFollowing = if (followingVersion == followingMutationVersion) isFollowing else current.isFollowing
                        )
                    } else current
                }
                if (realRoomId > 0L && currentUid > 0L) {
                    refreshTopRankViewers(realRoomId, currentUid)
                }
            }
        }
        liveStreamLoadJob = loadJob
        return loadJob
    }


    /**
     * 关注/取关主播
     */
    fun toggleFollow() {
        val currentState = _uiState.value as? LivePlayerState.Success ?: return
        if (currentUid <= 0 || followJob?.isActive == true) return
        val roomId = currentRoomId
        val uid = currentUid
        val account = TokenManager.accountIdentity.value
        fun followFailed() {
            if (currentRoomId == roomId && currentUid == uid && account == TokenManager.accountIdentity.value) {
                _events.tryEmit(LivePlayerEvent.Toast(localizedString(R.string.live_follow_failed, "关注状态更新失败，请重试")))
            }
        }
        followJob = viewModelScope.launch {
            try {
                val api = NetworkModule.api
                val session = withContext(Dispatchers.IO) { com.android.purebilibili.core.network.AccountCookieSession.main() }
                if (account != TokenManager.accountIdentity.value) return@launch
                val csrf = session.seed["bili_jct"]
                if (csrf.isNullOrBlank()) {
                    _events.tryEmit(LivePlayerEvent.Toast(localizedString(R.string.w11_please_login, "请先登录")))
                    return@launch
                }
                
                val act = if (currentState.isFollowing) 2 else 1  // 2=取关, 1=关注
                val response = api.modifyRelation(uid, act, csrf, accountSession = session)
                if (account != TokenManager.accountIdentity.value) return@launch
                
                if (currentRoomId != roomId || currentUid != uid) return@launch
                if (response.code == 0) {
                    followingMutationVersion++
                    _uiState.update { state ->
                        val latest = state as? LivePlayerState.Success ?: return@update state
                        val following = act == 1
                        if (latest.isFollowing == following) return@update latest
                        latest.copy(
                            isFollowing = following,
                            anchorInfo = latest.anchorInfo.copy(
                                followers = (latest.anchorInfo.followers + if (following) 1 else -1).coerceAtLeast(0)
                            )
                        )
                    }
                    com.android.purebilibili.core.events.BrandSuccessEvents.followChanged(!currentState.isFollowing)
                } else followFailed()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                followFailed()
            }
        }
    }

    fun changeQuality(qn: Int) {
        if (_uiState.value !is LivePlayerState.Success) return
        android.util.Log.d("LivePlayer", "🔴 changeQuality called: qn=$qn")
        currentRequestedQuality = qn
        resetPlaybackReloadBudget()
        // 持久化用户选择的直播清晰度（下次进入房间沿用）
        NetworkModule.appContext?.let { ctx ->
            viewModelScope.launch { SettingsManager.setLivePreferredQuality(ctx, qn, com.android.purebilibili.core.util.NetworkUtils.isWifi(ctx)) }
        }
        
        liveStreamLoadJob?.cancel()
        val roomId = currentRoomId
        val audioOnly = currentAudioOnly
        liveStreamLoadJob = viewModelScope.launch {
            val result = LiveRepository.getLivePlayUrlWithQuality(
                roomId = roomId,
                qn = qn,
                onlyAudio = audioOnly
            )
            
            result.onSuccess { data ->
                currentCoroutineContext().ensureActive()
                val currentState = _uiState.value as? LivePlayerState.Success ?: return@onSuccess
                if (publishResolvedPlayback(
                        data = data,
                        requestedQn = qn,
                        roomInfo = currentState.roomInfo,
                        anchorInfo = currentState.anchorInfo,
                        isFollowing = currentState.isFollowing,
                        redPocketInfo = currentState.redPocketInfo,
                        danmakuPermission = currentState.danmakuPermission
                    )) {
                    // publishResolvedPlayback keeps the latest room and interaction state.
                    CrashReporter.markLivePlaybackStage("quality_changed_$qn")
                } else {
                    _events.tryEmit(LivePlayerEvent.Toast(localizedString(R.string.live_quality_failed, "画质切换失败，请重试")))
                    android.util.Log.e("LivePlayer", " changeQuality: No URL found")
                    CrashReporter.reportLiveError(
                        roomId = currentRoomId,
                        errorType = "change_quality_no_url",
                        errorMessage = "qn=$qn has no playable url"
                    )
                }
            }.onFailure { e ->
                if (e is CancellationException) throw e
                _events.tryEmit(LivePlayerEvent.Toast(localizedString(R.string.live_quality_failed, "画质切换失败，请重试")))
                android.util.Log.e("LivePlayer", " changeQuality failed: ${e.message}")
                CrashReporter.reportLiveError(
                    roomId = currentRoomId,
                    errorType = "change_quality_failed",
                    errorMessage = e.message ?: "change quality failed",
                    exception = e
                )
            }
        }
    
    }
    
    /**
     * [新增] 切换弹幕开关
     */
    fun toggleDanmaku() {
        val currentState = _uiState.value as? LivePlayerState.Success ?: return
        setDanmakuEnabled(!currentState.isDanmakuEnabled)
    }

    fun setBlockImageOnlyDanmaku(enabled: Boolean) {
        blockImageOnlyDanmaku = enabled
        danmakuFilter = when (val info = _shieldInfo.value) {
            null -> LiveDanmakuFilterPolicy(blockImageOnlyDanmaku = enabled)
            else -> LiveDanmakuFilterPolicy(info, enabled)
        }
        val removed = recentChatMessages.removeAll { danmakuFilter.blocks(it.item) }
        if (removed) publishChatHistory()
    }

    fun setDanmakuEnabled(enabled: Boolean) {
        _uiState.update { state ->
            val currentState = state as? LivePlayerState.Success ?: return@update state
            if (currentState.isDanmakuEnabled != enabled) {
                currentState.copy(isDanmakuEnabled = enabled)
            } else {
                currentState
            }
        }
    }

    /**
     * BiliPai 直播控制栏同款“仅播放音频”：切换后保留当前画质并重新请求播放地址。
     */
    fun toggleAudioOnly() {
        val currentState = _uiState.value as? LivePlayerState.Success ?: return
        if (_switchingAudioOnly.value) return
        resetPlaybackReloadBudget()
        _switchingAudioOnly.value = true
        loadLiveStreamInternal(
            roomId = currentRoomId,
            qn = currentRequestedQuality,
            showLoading = false,
            reconnectDanmaku = false,
            refreshEmoticons = false,
            audioOnly = !currentState.isAudioOnly,
        ).invokeOnCompletion { _switchingAudioOnly.value = false }
    }
    
    fun hasAlternativeLiveSource(): Boolean {
        val currentState = _uiState.value as? LivePlayerState.Success ?: return false
        return hasAlternativeLivePlaybackSource(
            resolved = resolvedPlayback,
            candidateIndex = activeCandidateIndex,
            urlIndex = activeUrlIndex,
            fallbackUrlCount = currentState.allPlayUrls.size,
        )
    }

    fun onFirstFrameRendered() {
        val currentState = _uiState.value as? LivePlayerState.Success ?: return
        val started = sourceAttemptStartedAtMs
        if (started <= 0L) return
        sourceAttemptStartedAtMs = 0L
        val elapsedMs = (android.os.SystemClock.elapsedRealtime() - started).coerceAtLeast(1L)
        LiveCdnHealthStore.recordSuccess(NetworkModule.appContext, currentState.playUrl, elapsedMs)
    }

    /**
     *  [新增] 尝试下一个 CDN URL（播放失败时调用）
     */
    fun tryNextUrl() {
        val currentState = _uiState.value as? LivePlayerState.Success ?: return
        val appContext = NetworkModule.appContext
        LiveCdnHealthStore.recordFailure(appContext, currentState.playUrl)

        resolvedPlayback?.let { playback ->
            when (
                val next = advanceLivePlayback(
                    resolved = playback,
                    candidateIndex = activeCandidateIndex,
                    urlIndex = activeUrlIndex,
                    isHostCooling = { url -> LiveCdnHealthStore.isHostCooling(appContext, url) },
                )
            ) {
                is LiveAdvanceResult.NextSource -> {
                    activeCandidateIndex = next.candidateIndex
                    activeUrlIndex = next.urlIndex
                    sourceAttemptStartedAtMs = android.os.SystemClock.elapsedRealtime()
                    val nextCandidate = playback.candidates[next.candidateIndex]
                    android.util.Log.d("LivePlayer", " Trying next live source (candidate=${next.candidateIndex}, url=${next.urlIndex}): ${next.playUrl.take(80)}...")
                    CrashReporter.markLivePlaybackStage("switch_source_${next.candidateIndex}_${next.urlIndex}")
                    val revision = ++nextPlaybackRevision
                    _uiState.update { state ->
                        (state as? LivePlayerState.Success)?.copy(
                            playUrl = next.playUrl,
                            allPlayUrls = nextCandidate.urls,
                            currentUrlIndex = next.urlIndex,
                            currentQuality = nextCandidate.currentQuality,
                            qualityList = nextCandidate.qualityList,
                            playbackRevision = revision
                        ) ?: state
                    }
                }
                is LiveAdvanceResult.ReloadCurrentQuality -> {
                    if (remainingReloadAttempts > 0) {
                        remainingReloadAttempts -= 1
                        CrashReporter.markLivePlaybackStage("reload_live_playback_${next.qualityQn}")
                        loadLiveStreamInternal(
                            roomId = currentRoomId,
                            qn = next.qualityQn,
                            showLoading = false,
                            reconnectDanmaku = false,
                            refreshEmoticons = false
                        )
                    } else {
                        android.util.Log.e("LivePlayer", " No more live reload attempts remaining")
                        _uiState.value = LivePlayerState.Error(localizedString(R.string.w12_live_stream_recover_failed, "直播流恢复失败，请稍后重试"))
                        CrashReporter.reportLiveError(
                            roomId = currentRoomId,
                            errorType = "live_reload_exhausted",
                            errorMessage = "quality=$currentRequestedQuality reload attempts exhausted"
                        )
                    }
                }
            }
            return
        }

        val nextIndex = currentState.currentUrlIndex + 1
        if (nextIndex < currentState.allPlayUrls.size) {
            val nextUrl = currentState.allPlayUrls[nextIndex]
            android.util.Log.d("LivePlayer", " Trying next CDN URL (index=$nextIndex): ${nextUrl.take(80)}...")
            CrashReporter.markLivePlaybackStage("switch_cdn_$nextIndex")

            _uiState.update { state ->
                (state as? LivePlayerState.Success)?.copy(
                    playUrl = nextUrl,
                    currentUrlIndex = nextIndex
                ) ?: state
            }
        } else {
            android.util.Log.e("LivePlayer", " No more CDN URLs to try (tried all ${currentState.allPlayUrls.size})")
            _uiState.value = LivePlayerState.Error(localizedString(R.string.w12_live_all_cdn_failed, "所有 CDN 均无法连接，请稍后重试"))
            CrashReporter.reportLiveError(
                roomId = currentRoomId,
                errorType = "cdn_exhausted",
                errorMessage = "all ${currentState.allPlayUrls.size} urls failed"
            )
        }
    }

    /**
     * 当前播放候选快照（供手动线路选择 UI 使用）
     */
    internal fun playbackCandidatesSnapshot(): List<LivePlaybackCandidate> {
        return resolvedPlayback?.candidates.orEmpty()
    }

    fun currentPlaybackPosition(): Pair<Int, Int> {
        return activeCandidateIndex to activeUrlIndex
    }

    /**
     * 手动切换播放候选（协议/格式/编码/线路）
     * 更新 playUrl 后，LivePlayerScreen 的 LaunchedEffect(playUrl) 会自动重建播放源
     */
    fun switchPlaybackCandidate(candidateIndex: Int, urlIndex: Int) {
        val currentState = _uiState.value as? LivePlayerState.Success ?: return
        val playback = resolvedPlayback ?: return
        val candidate = playback.candidates.getOrNull(candidateIndex) ?: return
        val url = candidate.urls.getOrNull(urlIndex) ?: return
        activeCandidateIndex = candidateIndex
        activeUrlIndex = urlIndex
        sourceAttemptStartedAtMs = android.os.SystemClock.elapsedRealtime()
        preferredStream = listOf(candidate.protocolName, candidate.formatName, candidate.codecName).joinToString("|")
        val preference = preferredStream
        NetworkModule.appContext?.let { context ->
            viewModelScope.launch { SettingsManager.setLivePreferredStream(context, preference.orEmpty()) }
        }
        resetPlaybackReloadBudget()
        android.util.Log.d("LivePlayer", " Manual switch source (candidate=$candidateIndex, url=$urlIndex): ${url.take(80)}...")
        CrashReporter.markLivePlaybackStage("manual_switch_source_${candidateIndex}_${urlIndex}")
        val revision = ++nextPlaybackRevision
        _uiState.update { state ->
            (state as? LivePlayerState.Success)?.copy(
                playUrl = url,
                allPlayUrls = candidate.urls,
                currentUrlIndex = urlIndex,
                currentQuality = candidate.currentQuality,
                qualityList = candidate.qualityList,
                playbackRevision = revision
            ) ?: state
        }
    }

    /** 并发探测当前直播间各候选 CDN 线路延迟并更新健康度记忆。 */
    fun probeLiveSources() {
        val playback = resolvedPlayback ?: return
        val urls = playback.candidates.flatMap { it.urls }.distinct()
        if (urls.isEmpty()) return
        val roomId = currentRoomId
        liveSourceProbeJob?.cancel()
        liveSourceProbeJob = viewModelScope.launch {
            _isProbingLiveSources.value = true
            try {
                val headers = mapOf(
                    "Referer" to "https://live.bilibili.com/$roomId",
                    "User-Agent" to "Mozilla/5.0 (Linux; Android 11; Pixel 5) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36",
                )
                val results = LiveCdnHealthStore.probeCandidateUrls(NetworkModule.appContext, urls, headers)
                currentCoroutineContext().ensureActive()
                if (roomId == currentRoomId) {
                    _liveSourceProbes.value = results
                }
            } finally {
                _isProbingLiveSources.value = false
            }
        }
    }

    /** 切换至当前探测结果中延迟最低的可达线路（优先同协议/格式候选）。 */
    fun selectFastestProbedSource(): Boolean {
        val playback = resolvedPlayback ?: return false
        val target = resolveFastestProbedLiveTarget(
            candidates = playback.candidates,
            activeCandidateIndex = activeCandidateIndex,
            probes = _liveSourceProbes.value,
        ) ?: return false
        if (target.candidateIndex == activeCandidateIndex && target.urlIndex == activeUrlIndex) return false
        switchPlaybackCandidate(target.candidateIndex, target.urlIndex)
        return true
    }

    private fun publishResolvedPlayback(
        data: com.android.purebilibili.data.model.response.LivePlayUrlData,
        requestedQn: Int,
        roomInfo: RoomInfo,
        anchorInfo: AnchorInfo,
        isFollowing: Boolean,
        redPocketInfo: LiveRedPocketInfo?,
        danmakuPermission: LiveDanmakuPermission,
        audioOnly: Boolean = currentAudioOnly,
    ): Boolean {
        val resolved = resolveLivePlayback(data, requestedQn)?.let { playback ->
            val plugin = PluginManager.getEnabledPlugins(PlaybackCdnPlugin::class).firstOrNull()
                ?: return@let playback
            playback.copy(
                candidates = playback.candidates.map { candidate ->
                    candidate.copy(
                        urls = plugin.rewritePlaybackCandidates(candidate.urls, emptyList()).videoUrls
                    )
                }
            )
        }?.let { playback ->
            val appContext = NetworkModule.appContext
            playback.copy(candidates = playback.candidates.map { candidate ->
                val overridden = candidate.urls.map { overrideLiveCdnUrl(it, preferredCdnHost) }.distinct()
                val ranked = LiveCdnHealthStore.rankUrls(appContext, overridden, preferredCdnHost)
                candidate.copy(urls = ranked)
            })
        }
        val preferredIndex = resolveLivePreferredCandidateIndex(resolved?.candidates.orEmpty(), preferredStream)
        val selected = resolved?.candidates?.getOrNull(preferredIndex)
        val primaryUrl = selected?.urls?.firstOrNull()
        if (resolved != null && selected != null && primaryUrl != null) {
            currentAudioOnly = audioOnly
            resolvedPlayback = resolved
            activeCandidateIndex = preferredIndex
            activeUrlIndex = 0
            sourceAttemptStartedAtMs = android.os.SystemClock.elapsedRealtime()
            val revision = ++nextPlaybackRevision
            var resolvedRoom = roomInfo
            _uiState.update { state ->
                val latest = (state as? LivePlayerState.Success)?.takeIf { it.roomInfo.roomId == roomInfo.roomId }
                resolvedRoom = latest?.roomInfo ?: roomInfo
                LivePlayerState.Success(
                    playUrl = primaryUrl,
                    allPlayUrls = selected.urls,
                    currentUrlIndex = 0,
                    currentQuality = selected.currentQuality,
                    qualityList = selected.qualityList,
                    roomInfo = resolvedRoom,
                    anchorInfo = latest?.anchorInfo?.takeIf { it.uid > 0L } ?: anchorInfo,
                    isFollowing = latest?.isFollowing ?: isFollowing,
                    isDanmakuEnabled = latest?.isDanmakuEnabled ?: true,
                    isAudioOnly = currentAudioOnly,
                    redPocketInfo = latest?.redPocketInfo ?: redPocketInfo,
                    danmakuPermission = latest?.danmakuPermission ?: danmakuPermission,
                    playbackRevision = revision
                )
            }
            updateLiveHeartbeatForRoom(resolvedRoom)
            return true
        }

        return false
    }
    
    
    /**
     * 重试
     */
    fun retry() {
        resetPlaybackReloadBudget()
        loadLiveStreamInternal(
            roomId = currentRoomId,
            qn = currentRequestedQuality,
            showLoading = true,
            reconnectDanmaku = true,
            refreshEmoticons = true
        )
    }
    
    /**
     * 启动直播弹幕
     */
    private fun startLiveDanmaku(roomId: Long, preloadHistory: Boolean = true) {
        if (!livePlaybackRequested) return
        // 先断开旧连接
        danmakuConnectJob?.cancel()
        danmakuCollectJob?.cancel()
        danmakuClient?.disconnect()
        danmakuClient = null
        
        danmakuConnectJob = viewModelScope.launch {
            val account = TokenManager.accountIdentity.value
            val shield = async { refreshLiveShieldInfo(roomId) }
            val history = async {
                if (preloadHistory) preloadLiveRoomMessages(roomId, account, shield) else shield.await()
            }
            val result = DanmakuRepository.startLiveDanmaku(viewModelScope, roomId)
            result.onSuccess { client ->
                if (!isActive || currentRoomId != roomId || account != TokenManager.accountIdentity.value) {
                    client.disconnect()
                    return@onSuccess
                }
                danmakuClient = client
                CrashReporter.markLivePlaybackStage("danmaku_connected")
                
                danmakuCollectJob = viewModelScope.launch(Dispatchers.Default) {
                    val actions = kotlinx.coroutines.channels.Channel<Pair<AccountSessionIdentity, LiveRealtimeAction>>(256)
                    launch {
                        client.messageFlow.collect { packet ->
                            currentCoroutineContext().ensureActive()
                            val owner = TokenManager.accountIdentity.value
                            val action = parseDanmakuPacket(packet, owner)
                            if (action != LiveRealtimeAction.Ignore) actions.send(owner to action)
                        }
                    }
                    history.await()
                    while (isActive) {
                        val batch = mutableListOf(actions.receive())
                        kotlinx.coroutines.withTimeoutOrNull(CHAT_HISTORY_PUBLISH_INTERVAL_MS) {
                            while (batch.size < 128 && !batch.last().second.requiresImmediateDelivery()) {
                                batch.add(actions.receive())
                            }
                        }
                        val owner = TokenManager.accountIdentity.value
                        val updates = coalesceLiveActions(batch.filter { it.first == owner }.map { it.second })
                        if (updates.isEmpty()) continue
                        withContext(Dispatchers.Main.immediate) {
                            if (client === danmakuClient && roomId == currentRoomId && owner == TokenManager.accountIdentity.value) {
                                val before = nextChatSequence
                                applyingChatBatch = true
                                try {
                                    updates.forEach(::applyLiveRealtimeAction)
                                } finally {
                                    applyingChatBatch = false
                                    if (before != nextChatSequence) publishChatHistory()
                                }
                            }
                        }
                    }
                }
            }.onFailure { e ->
                if (e is CancellationException) throw e
                android.util.Log.e("LivePlayer", "🔥 Danmaku connection failed: ${e.message}")
                CrashReporter.reportLiveError(
                    roomId = roomId,
                    errorType = "danmaku_connect_failed",
                    errorMessage = e.message ?: "danmaku connect failed",
                    exception = e
                )
            }
        }
    }

    private suspend fun preloadLiveRoomMessages(
        roomId: Long,
        account: AccountSessionIdentity,
        shield: kotlinx.coroutines.Deferred<Unit>,
    ): Unit = kotlinx.coroutines.coroutineScope {
        val history = async { LiveRepository.getLiveDanmakuHistory(roomId) }
        val superChats = if (superChatEnabled) async { LiveRepository.getLiveSuperChatMessages(roomId) } else null
        shield.await()
        val messages = history.await()
        if (TokenManager.accountIdentity.value != account || roomId != currentRoomId) return@coroutineScope
        clearChatHistory()
        val prefetchedSuperChats = mutableListOf<LiveDanmakuItem>()
        val myMid = TokenManager.accountIdentity.value.mid
        messages.onSuccess { items ->
            items.filter { shouldRenderLiveDanmaku(it.text, it.emoticonUrl) }.forEach { seed ->
                currentCoroutineContext().ensureActive()
                val item = LiveDanmakuItem(
                    text = seed.text,
                    uid = seed.uid,
                    uname = seed.uname,
                    isSelf = seed.uid > 0 && seed.uid == myMid,
                    emoticonUrl = seed.emoticonUrl,
                    emoticon = seed.emoticon,
                    inlineEmotes = seed.inlineEmotes,
                    medal = seed.medal,
                    medalName = seed.medalName,
                    medalLevel = seed.medalLevel,
                    medalColor = seed.medalColor,
                    userLevel = seed.userLevel,
                    userLevelKnown = seed.userLevelKnown,
                    userRank = seed.userRank,
                    userRankKnown = seed.userRankKnown,
                    replyToName = seed.replyToName,
                    replyToUid = seed.replyToUid,
                    dmType = seed.dmType,
                    idStr = seed.idStr,
                    reportTs = seed.reportTs,
                    reportSign = seed.reportSign
                )
                if (danmakuFilter.blocks(item)) {
                    recordLiveDanmakuFilterHit(item, danmakuFilter.matchedRule(item), account)
                    return@forEach
                }
                recordChatHistory(item)
            }
            publishChatHistory()
        }
        if (!superChatEnabled) return@coroutineScope
        superChats?.await()?.onSuccess { items ->
            if (!superChatEnabled || TokenManager.accountIdentity.value != account || roomId != currentRoomId) return@coroutineScope
            items.forEach { seed ->
                currentCoroutineContext().ensureActive()
                val nowSeconds = System.currentTimeMillis() / 1000L
                val endTime = resolveLiveSuperChatEndTime(
                    seed.endTime,
                    seed.startTime,
                    seed.duration,
                    nowSeconds,
                    seed.price,
                )
                val item = LiveDanmakuItem(
                    text = seed.message,
                    uid = seed.uid,
                    uname = seed.uname,
                    isSuperChat = true,
                    superChatId = seed.id,
                    superChatPrice = seed.price,
                    superChatBackgroundColor = seed.backgroundColor,
                    superChatHeaderColor = seed.headerColor,
                    superChatMessageColor = seed.messageColor,
                    superChatNameColor = seed.nameColor,
                    superChatFace = seed.face,
                    superChatFaceFrame = seed.faceFrame,
                    superChatHeaderImage = seed.headerImage,
                    superChatRawInfo = seed.rawInfo,
                    medal = seed.medal,
                    medalName = seed.medalName,
                    medalLevel = seed.medalLevel,
                    medalColor = seed.medalColor,
                    superChatToken = seed.token,
                    superChatReportTs = seed.reportTs,
                    superChatDuration = seed.duration,
                    superChatStartTime = seed.startTime,
                    superChatEndTime = endTime
                )
                if (persistSuperChats || remainingLiveSuperChatSeconds(endTime, nowSeconds) > 0) prefetchedSuperChats += item
                if (isSeenOrDuplicateSuperChat(item)) return@forEach
                rememberSeenSuperChatId(item.superChatId)
                recordChatHistory(item)
            }
            publishChatHistory()
        }
        if (prefetchedSuperChats.isNotEmpty()) {
            _superChatItems.value = prefetchedSuperChats.take(MAX_ACTIVE_SUPER_CHAT_ITEMS)
            scheduleSuperChatExpiry()
        }
    }

    fun setSuperChatEnabled(enabled: Boolean) {
        superChatEnabled = enabled
        if (!enabled) {
            superChatMenuPauses.clear()
            seenSuperChatIds.clear()
            _superChatItems.value = emptyList()
            if (recentChatMessages.removeAll { it.item.isSuperChat }) publishChatHistory()
            scheduleSuperChatExpiry()
        }
    }

    fun reloadPlaybackPreferences() {
        val context = NetworkModule.appContext ?: return
        val roomId = currentRoomId
        viewModelScope.launch {
            val quality = SettingsManager.getLivePreferredQuality(
                context, com.android.purebilibili.core.util.NetworkUtils.isWifi(context),
            ).first()
            currentCoroutineContext().ensureActive()
            if (roomId == currentRoomId && roomId > 0L) {
                resetPlaybackReloadBudget()
                loadLiveStreamInternal(
                    roomId = roomId,
                    qn = quality,
                    showLoading = false,
                    reconnectDanmaku = false,
                    refreshEmoticons = false,
                )
            }
        }
    }

    fun setSuperChatPersistence(enabled: Boolean) {
        if (persistSuperChats == enabled) return
        persistSuperChats = enabled
        if (enabled) superChatExpiryJob?.cancel() else scheduleSuperChatExpiry()
    }

    fun setSuperChatMenuOpen(roomId: Long, id: Long, paused: Boolean) {
        if (roomId != currentRoomId || id <= 0L) return
        val now = android.os.SystemClock.elapsedRealtime()
        if (paused) {
            superChatMenuPauses.open(id, now, System.currentTimeMillis() / 1_000L)
        } else {
            val extraSeconds = superChatMenuPauses.close(id, now) ?: return
            fun LiveDanmakuItem.resume(): LiveDanmakuItem = if (superChatId == id) {
                copy(superChatEndTime = superChatEndTime + extraSeconds)
            } else this
            _superChatItems.update { items -> items.map { it.resume() } }
            var historyChanged = false
            for (index in recentChatMessages.indices) {
                val entry = recentChatMessages[index]
                if (entry.item.superChatId == id) {
                    recentChatMessages[index] = entry.copy(item = entry.item.resume())
                    historyChanged = true
                }
            }
            if (historyChanged) publishChatHistory()
        }
        scheduleSuperChatExpiry()
    }

    internal fun superChatRemainingSeconds(item: LiveDanmakuItem, nowEpochSeconds: Long): Int =
        remainingLiveSuperChatSeconds(
            item.superChatEndTime,
            superChatMenuPauses.countdownTime(item.superChatId, nowEpochSeconds),
        )

    private fun scheduleSuperChatExpiry() {
        superChatExpiryJob?.cancel()
        if (persistSuperChats) return
        superChatExpiryJob = viewModelScope.launch {
            while (isActive) {
                val nextEnd = _superChatItems.value.filterNot { superChatMenuPauses.isPaused(it.superChatId) }
                    .minOfOrNull { it.superChatEndTime } ?: break
                val nowMs = System.currentTimeMillis()
                if (nextEnd > nowMs / 1_000L) delay((nextEnd - nowMs / 1_000L) * 1_000L - nowMs % 1_000L)
                val cutoff = System.currentTimeMillis() / 1000L
                _superChatItems.update { items ->
                    items.filterNot { !superChatMenuPauses.isPaused(it.superChatId) && shouldExpireLiveSuperChat(it.superChatEndTime, cutoff) }
                }
            }
        }
    }
    
    // [新增] 记录最近发送的弹幕（用于去重WebSocket回传）
    private var recentSentDanmaku: String? = null
    private var recentSentTime: Long = 0L
    
    /**
     * 发送弹幕
     *
     * @param color 弹幕颜色（RGB，默认白色 16777215）
     * @param mode 弹幕模式（1=滚动，4=底部，5=顶部，默认滚动）
     */
    fun sendDanmaku(text: String, color: Int = 16777215, mode: Int = 1) {
        if (text.isBlank() || currentRoomId == 0L || _isSending.value) return
        val currentPermission = (_uiState.value as? LivePlayerState.Success)?.danmakuPermission
        if (currentPermission != null) {
            if (!currentPermission.canSend) {
                emitLiveChatItem(
                    LiveDanmakuItem(
                        text = currentPermission.statusText,
                        uname = localizedString(R.string.w12_system, "系统")
                    )
                )
                return
            }
            if (currentPermission.maxLength > 0 && text.length > currentPermission.maxLength) {
                emitLiveChatItem(
                    LiveDanmakuItem(
                        text = localizedString(R.string.w12_live_dm_max_len_err_fmt, "弹幕不能超过 ${currentPermission.maxLength} 个字", currentPermission.maxLength),
                        uname = localizedString(R.string.w12_system, "系统")
                    )
                )
                return
            }
        }

        val roomId = currentRoomId
        val reply = _replyTarget.value
        _isSending.value = true
        sendJob = viewModelScope.launch {
            try {
                val request = LiveDanmakuSendRequest(
                    roomId = roomId,
                    message = text,
                    color = color,
                    mode = mode,
                    replyMid = reply?.uid ?: 0L,
                    replyAttr = 0,
                    replyUname = "",
                    replayDmid = reply?.idStr.orEmpty()
                )
                val result = LiveRepository.sendDanmaku(request)
                result.onSuccess {
                    currentCoroutineContext().ensureActive()
                    if (currentRoomId != roomId) return@onSuccess
                    // 记录发送的弹幕（用于去重）
                    recentSentDanmaku = text
                    recentSentTime = System.currentTimeMillis()
                    _replyTarget.update { if (it === reply) null else it }
                    _events.tryEmit(LivePlayerEvent.DanmakuSent(text))

                    // 发送成功，模拟一条本地弹幕立即上屏（沿用所选颜色与模式）
                    val mid = com.android.purebilibili.core.store.TokenManager.midCache ?: 0L
                    val item = LiveDanmakuItem(
                        text = text,
                        color = color,
                        mode = mode,
                        uid = mid,
                        uname = localizedString(R.string.w12_me, "我"),
                        isSelf = true,
                        replyToName = reply?.uname.orEmpty(),
                        replyToUid = reply?.uid ?: 0L
                    )
                    emitOwnLiveChatItem(item)
                }.onFailure { e ->
                    if (e is CancellationException) throw e
                    if (currentRoomId != roomId) return@onFailure
                    android.util.Log.e("LivePlayer", "Send danmaku failed: ${e.message}")
                    _events.tryEmit(LivePlayerEvent.Toast(e.toUserFriendlyMessage(localizedString(R.string.w12_live_dm_send_failed, "弹幕发送失败"))))
                }
            } finally {
                if (currentRoomId == roomId) _isSending.value = false
            }
        }
    }

    fun sendEmoticon(item: LiveEmoticonItem) {
        if (currentRoomId == 0L || _isSending.value) return
        val roomId = currentRoomId
        val reply = _replyTarget.value
        val request = buildLiveEmoticonSendRequest(
            roomId, item, reply?.uid ?: 0L, reply?.idStr.orEmpty()
        ).getOrElse {
            _events.tryEmit(LivePlayerEvent.Toast(it.toUserFriendlyMessage(localizedString(R.string.w12_live_emote_cannot_send, "表情无法发送"))))
            return
        }
        _isSending.value = true
        sendJob = viewModelScope.launch {
            try {
                LiveRepository.sendDanmaku(request).onSuccess {
                    currentCoroutineContext().ensureActive()
                    if (currentRoomId != roomId) return@onSuccess
                    recentSentDanmaku = item.displayText
                    recentSentTime = System.currentTimeMillis()
                    if (item.dmType == 0) _replyTarget.update { if (it === reply) null else it }
                    _events.tryEmit(LivePlayerEvent.EmoticonSent)
                    val mid = com.android.purebilibili.core.store.TokenManager.midCache ?: 0L
                    emitOwnLiveChatItem(
                        LiveDanmakuItem(
                            text = item.displayText,
                            uid = mid,
                            uname = localizedString(R.string.w12_me, "我"),
                            isSelf = true,
                            replyToName = if (item.dmType == 0) reply?.uname.orEmpty() else "",
                            replyToUid = if (item.dmType == 0) reply?.uid ?: 0L else 0L,
                            emoticon = item.messageEmote().takeIf { item.dmType == 1 },
                            emoticonUrl = item.url.takeIf { item.dmType == 1 && it.isNotBlank() },
                            inlineEmotes = if (item.dmType == 0) {
                                item.messageEmote()?.let { mapOf(item.emoji to it) }.orEmpty()
                            } else emptyMap(),
                            dmType = item.dmType
                        )
                    )
                }.onFailure { e ->
                    if (e is CancellationException) throw e
                    if (currentRoomId != roomId) return@onFailure
                    _events.tryEmit(LivePlayerEvent.Toast(e.toUserFriendlyMessage(localizedString(R.string.w12_live_emote_send_failed, "表情发送失败"))))
                }
            } finally {
                if (currentRoomId == roomId) _isSending.value = false
            }
        }
    }

    fun setReplyTarget(item: LiveDanmakuItem) {
        if (item.uid <= 0L || item.isSelf) return
        _replyTarget.value = item
        val replyTarget = item.uname.ifBlank { item.uid.toString() }
        _events.tryEmit(LivePlayerEvent.Toast(localizedString(R.string.w12_live_replying_to_fmt, "正在回复 @$replyTarget", replyTarget)))
    }

    fun clearReplyTarget() {
        _replyTarget.value = null
    }
    
    /**
     * 点赞直播间（点亮）
     */
    fun clickLike(clickTime: Int = 1, onLikeCommitted: (() -> Unit)? = null) {
        val currentState = _uiState.value as? LivePlayerState.Success ?: return
        val roomId = currentRoomId
        val account = TokenManager.accountIdentity.value
        if ((account.mid ?: 0L) <= 0L) {
            _events.tryEmit(LivePlayerEvent.LikeFeedback(localizedString(R.string.w12_not_logged_in, "账号未登录")))
            return
        }
        if (roomId <= 0L || clickTime <= 0) return
        viewModelScope.launch {
            val result = LiveRepository.clickLike(roomId, account, currentState.anchorInfo.uid, clickTime)
            if (currentRoomId == roomId && TokenManager.accountIdentity.value == account) {
                result.onSuccess {
                    onLikeCommitted?.invoke()
                    // 直播点赞成功始终反馈；中央连击动画之外保留明确 toast。
                    _events.tryEmit(LivePlayerEvent.LikeFeedback(localizedString(R.string.w12_like_success, "点赞成功")))
                }.onFailure { error ->
                    _events.tryEmit(
                        LivePlayerEvent.LikeFeedback(
                            error.toUserFriendlyMessage(localizedString(R.string.w12_like_failed, "点赞失败")),
                        ),
                    )
                }
            }
        }
    }

    fun shieldUser(uid: Long) {
        if (uid <= 0L || currentRoomId == 0L) return
        viewModelScope.launch {
            LiveRepository.setLiveShieldUser(
                roomId = currentRoomId,
                uid = uid,
                type = 1
            ).onSuccess {
                _events.tryEmit(LivePlayerEvent.Toast(localizedString(R.string.w12_live_user_blocked, "已屏蔽该用户")))
                loadLiveShieldInfo()
            }.onFailure { e ->
                _events.tryEmit(LivePlayerEvent.Toast(e.toUserFriendlyMessage(localizedString(R.string.w12_live_block_failed, "屏蔽失败"))))
            }
        }
    }

    fun unshieldUser(uid: Long) {
        if (uid <= 0L || currentRoomId == 0L) return
        viewModelScope.launch {
            LiveRepository.setLiveShieldUser(
                roomId = currentRoomId,
                uid = uid,
                type = 0
            ).onSuccess {
                _events.tryEmit(LivePlayerEvent.Toast(localizedString(R.string.w12_live_user_unblocked, "已解除屏蔽")))
                loadLiveShieldInfo()
            }.onFailure { e ->
                _events.tryEmit(LivePlayerEvent.Toast(e.toUserFriendlyMessage(localizedString(R.string.w12_live_unblock_failed, "解除屏蔽失败"))))
            }
        }
    }

    fun loadLiveShieldInfo() {
        val roomId = currentRoomId.takeIf { it > 0L } ?: return
        viewModelScope.launch { refreshLiveShieldInfo(roomId) }
    }

    private suspend fun refreshLiveShieldInfo(roomId: Long) {
        val account = TokenManager.accountIdentity.value
        val generation = shieldRoomGeneration
        shieldInfoMutex.withLock {
            val localLevel = readLiveShieldLevel(account.mid)
            val localFlags = readLiveShieldLocalFlags(account.mid)
            if (!isCurrentShieldTarget(roomId, generation, account)) return@withLock
            if (localLevel != null || localFlags != null) {
                val previous = _shieldInfo.value.takeIf { shieldAccount == account } ?: LiveShieldInfo()
                applyLiveShieldInfo(
                    previous.copy(
                        level = localLevel ?: previous.level,
                        rank = localFlags.resolveRank(previous.rank),
                        verify = localFlags.resolveVerify(previous.verify),
                    ),
                    account,
                )
            }
            LiveRepository.getLiveShieldInfo(roomId, account).onSuccess { info ->
                currentCoroutineContext().ensureActive()
                if (isCurrentShieldTarget(roomId, generation, account)) {
                    applyLiveShieldInfo(
                        info.copy(
                            level = localLevel ?: info.level,
                            // user_silent 已不再可靠回读 rank/verify；本地开关优先。
                            rank = localFlags.resolveRank(info.rank),
                            verify = localFlags.resolveVerify(info.verify),
                        ),
                        account,
                    )
                }
            }
        }
    }

    private fun isCurrentShieldTarget(roomId: Long, generation: Long, account: AccountSessionIdentity): Boolean =
        currentRoomId == roomId && shieldRoomGeneration == generation && TokenManager.accountIdentity.value == account

    private suspend fun readLiveShieldLevel(mid: Long?): Int? {
        val context = NetworkModule.appContext ?: return null
        return mid?.takeIf { it > 0L }?.let { SettingsManager.getLiveDanmakuBlockLevel(context, it).first() }
    }

    private suspend fun readLiveShieldLocalFlags(mid: Long?): LiveShieldLocalFlags? {
        val context = NetworkModule.appContext ?: return null
        if (mid == null || mid <= 0L) return null
        // 云端已不再可靠保存 rank/verify；本地未设置时都默认开启。
        return LiveShieldLocalFlags(
            rank = SettingsManager.getLiveDanmakuBlockRank(context, mid).first(),
            verify = SettingsManager.getLiveDanmakuBlockVerify(context, mid).first(),
        )
    }

    private suspend fun writeLiveShieldLocalFlag(
        mid: Long?,
        rule: LiveShieldRule,
        value: Int,
    ): Result<Unit> {
        val context = NetworkModule.appContext
        if (context == null || mid == null || mid <= 0L) {
            return Result.failure(IllegalStateException(localizedString(R.string.w12_live_block_rules_failed, "屏蔽规则设置失败")))
        }
        val enabled = value > 0
        return try {
            // rank/verify 云端接口已经不可靠回读；两个开关改为本地持久化，避免重启被云端 0 覆盖。
            withContext(NonCancellable) {
                when (rule) {
                    LiveShieldRule.LEVEL -> {
                        // 等级阈值是用户主动提交的本地偏好；退出播放页可能触发 ViewModel 清理，
                        // DataStore 写入必须脱离取消链，否则“拖到 0/60 后立刻退出”会丢保存。
                        SettingsManager.setLiveDanmakuBlockLevel(context, mid, value.coerceIn(0, 60))
                    }
                    LiveShieldRule.RANK -> SettingsManager.setLiveDanmakuBlockRank(context, mid, enabled)
                    LiveShieldRule.VERIFY -> SettingsManager.setLiveDanmakuBlockVerify(context, mid, enabled)
                }
            }
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Result.failure(e)
        }
    }

    private fun applyLiveShieldInfo(info: LiveShieldInfo, account: AccountSessionIdentity) {
        shieldAccount = account
        _shieldInfo.value = info
        danmakuFilter = LiveDanmakuFilterPolicy(info, blockImageOnlyDanmaku)
        val removed = recentChatMessages.removeAll { message ->
            val item = message.item
            val blocked = danmakuFilter.blocks(item)
            if (blocked) recordLiveDanmakuFilterHit(item, danmakuFilter.matchedRule(item), account)
            blocked
        }
        if (removed) publishChatHistory()
    }

    /** 只把云端关键词/屏蔽用户命中写入过滤历史；同一条命中由历史按 id 去重。 */
    private fun recordLiveDanmakuFilterHit(
        item: LiveDanmakuItem,
        matched: LiveDanmakuMatchedRule?,
        account: AccountSessionIdentity,
    ) {
        val (reason, rule) = when (matched) {
            is LiveDanmakuMatchedRule.Keyword ->
                com.android.purebilibili.core.store.ContentFilterReason.LIVE_DANMAKU_KEYWORD to matched.word
            is LiveDanmakuMatchedRule.User ->
                com.android.purebilibili.core.store.ContentFilterReason.LIVE_DANMAKU_USER to matched.uid.toString()
            else -> return
        }
        com.android.purebilibili.core.store.ContentFilterHistory.record(
            com.android.purebilibili.core.store.FilteredContentKind.LIVE,
            com.android.purebilibili.core.store.ContentFilterHit(
                id = buildString {
                    append("danmaku:")
                    append(item.idStr.ifBlank { "${item.uid}:${item.text.hashCode()}" })
                },
                text = item.text,
                author = item.uname,
                reason = reason,
                authorMid = item.uid,
                matchedRule = rule,
            ),
            session = account,
        )
    }

    fun addShieldKeyword(keyword: String) {
        viewModelScope.launch {
            LiveRepository.addLiveShieldKeyword(keyword).onSuccess {
                _events.tryEmit(LivePlayerEvent.Toast(localizedString(R.string.w12_live_keyword_added, "已添加屏蔽词")))
                loadLiveShieldInfo()
            }.onFailure { e ->
                _events.tryEmit(LivePlayerEvent.Toast(e.toUserFriendlyMessage(localizedString(R.string.w12_live_keyword_add_failed, "添加屏蔽词失败"))))
            }
        }
    }

    fun deleteShieldKeyword(keyword: String) {
        viewModelScope.launch {
            LiveRepository.deleteLiveShieldKeyword(keyword).onSuccess {
                _events.tryEmit(LivePlayerEvent.Toast(localizedString(R.string.w12_live_keyword_deleted, "已删除屏蔽词")))
                loadLiveShieldInfo()
            }.onFailure { e ->
                _events.tryEmit(LivePlayerEvent.Toast(e.toUserFriendlyMessage(localizedString(R.string.w12_live_keyword_delete_failed, "删除屏蔽词失败"))))
            }
        }
    }

    internal fun setSilentRule(rule: LiveShieldRule, value: Int) {
        updateSilentRules(mapOf(rule to value))
    }

    fun setGlobalShieldEnabled(enabled: Boolean) {
        // 全局开关聚合“非正式会员/未绑定用户”两个本地规则；等级阈值保持独立。
        val changes = if (enabled) {
            mapOf(LiveShieldRule.RANK to 1, LiveShieldRule.VERIFY to 1)
        } else {
            mapOf(LiveShieldRule.RANK to 0, LiveShieldRule.VERIFY to 0)
        }
        updateSilentRules(changes)
    }

    private fun updateSilentRules(changes: Map<LiveShieldRule, Int>) {
        val roomId = currentRoomId.takeIf { it > 0L } ?: return
        if (!_isUpdatingShieldRules.compareAndSet(expect = false, update = true)) return
        val account = TokenManager.accountIdentity.value
        val generation = shieldRoomGeneration
        viewModelScope.launch {
            try {
                shieldInfoMutex.withLock {
                    val update = saveLiveShieldRules(
                        changes,
                        write = { rule, value ->
                            if (!isCurrentShieldTarget(roomId, generation, account)) throw CancellationException()
                            // rank/verify 不再交给不可靠云端；全部规则本地持久化。
                            writeLiveShieldLocalFlag(account.mid, rule, value)
                        },
                        read = {
                            if (!isCurrentShieldTarget(roomId, generation, account)) throw CancellationException()
                            val localLevel = readLiveShieldLevel(account.mid)
                            val localFlags = readLiveShieldLocalFlags(account.mid)
                            if (!isCurrentShieldTarget(roomId, generation, account)) throw CancellationException()
                            LiveRepository.getLiveShieldInfo(roomId, account).map { info ->
                                info.copy(
                                    level = localLevel ?: info.level,
                                    rank = localFlags.resolveRank(info.rank),
                                    verify = localFlags.resolveVerify(info.verify),
                                )
                            }
                        },
                    )
                    currentCoroutineContext().ensureActive()
                    if (!isCurrentShieldTarget(roomId, generation, account)) return@withLock
                    if (update.saved.isNotEmpty()) {
                        val previous = _shieldInfo.value.takeIf { shieldAccount == account }
                        applyLiveShieldInfo(update.mergeWith(previous), account)
                    }
                    val failure = update.firstFailure
                    val feedback = when {
                        update.saved.isEmpty() -> failure?.message
                            ?: localizedString(R.string.w12_live_block_rules_failed, "屏蔽规则设置失败")
                        failure != null -> localizedString(
                            R.string.w12_live_block_rules_partial,
                            "部分屏蔽规则已更新：%1\$s",
                            failure.toUserFriendlyMessage(localizedString(R.string.w12_live_block_rules_failed, "屏蔽规则设置失败")),
                        )
                        else -> localizedString(R.string.w12_live_block_rules_updated, "屏蔽规则已更新")
                    }
                    _events.tryEmit(LivePlayerEvent.Toast(feedback))
                }
            } finally {
                _isUpdatingShieldRules.value = false
            }
        }
    }

    fun reportDanmaku(item: LiveDanmakuItem, reason: LiveReportReason) {
        val reportRoomId = resolveLiveDanmakuReportRoomId(currentRoomId, item.originRoomId) ?: return
        viewModelScope.launch {
            val result = if (item.isSuperChat) {
                LiveRepository.reportSuperChat(
                    LiveSuperChatReportRequest(
                        roomId = reportRoomId,
                        uid = item.uid,
                        uname = item.uname,
                        message = item.text,
                        messageId = item.superChatId,
                        token = item.superChatToken,
                        reportTime = item.superChatReportTs,
                        reason = reason
                    )
                )
            } else {
                LiveRepository.reportLiveDanmaku(
                    LiveDanmakuReportRequest(
                        roomId = reportRoomId,
                        uid = item.uid,
                        uname = item.uname,
                        message = item.text,
                        dmid = item.idStr,
                        reportTime = item.reportTs,
                        sign = item.reportSign,
                        reason = reason,
                        dmType = item.dmType
                    )
                )
            }
            result.onSuccess {
                _events.tryEmit(LivePlayerEvent.Toast(localizedString(R.string.w12_report_submitted, "举报已提交")))
            }.onFailure { e ->
                _events.tryEmit(LivePlayerEvent.Toast(e.toUserFriendlyMessage(localizedString(R.string.w12_report_failed, "举报失败"))))
            }
        }
    }

    private fun parseDanmakuPacket(packet: DanmakuProtocol.Packet, account: AccountSessionIdentity): LiveRealtimeAction {
        if (packet.operation != DanmakuProtocol.OP_MESSAGE) return LiveRealtimeAction.Ignore
        return try {
            resolveLiveRealtimeAction(Json.parseToJsonElement(packet.body.decodeToString()).jsonObject, account.mid ?: 0L)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            android.util.Log.e("LivePlayer", "Danmaku parse error", error)
            LiveRealtimeAction.Ignore
        }
    }

    private fun applyLiveRealtimeAction(action: LiveRealtimeAction) {
        when (action) {
            LiveRealtimeAction.Ignore -> Unit
            is LiveRealtimeAction.RefreshPlayback -> {
                if (currentRoomId > 0L) {
                    CrashReporter.markLivePlaybackStage("live_realtime_refresh_playback")
                    val current = _uiState.value as? LivePlayerState.Success
                    if (action.playUrlData != null && current != null) {
                        publishResolvedPlayback(
                            data = action.playUrlData,
                            requestedQn = currentRequestedQuality,
                            roomInfo = current.roomInfo,
                            anchorInfo = current.anchorInfo,
                            isFollowing = current.isFollowing,
                            redPocketInfo = current.redPocketInfo,
                            danmakuPermission = current.danmakuPermission
                        )
                    } else {
                        loadLiveStreamInternal(
                            roomId = currentRoomId,
                            qn = currentRequestedQuality,
                            showLoading = false,
                            reconnectDanmaku = false,
                            refreshEmoticons = false
                        )
                    }
                }
            }
            is LiveRealtimeAction.RoomUnavailable -> {
                pauseLiveHeartbeat()
                liveStreamLoadJob?.cancel()
                liveRoomInfoJob?.cancel()
                _uiState.value = LivePlayerState.Error(action.message)
                CrashReporter.markLivePlaybackStage("live_room_unavailable")
            }
            is LiveRealtimeAction.RoomBlocked -> {
                pauseLiveHeartbeat()
                liveStreamLoadJob?.cancel()
                liveRoomInfoJob?.cancel()
                _uiState.value = LivePlayerState.Error(action.message)
                CrashReporter.reportLiveError(
                    roomId = currentRoomId,
                    errorType = "live_room_blocked",
                    errorMessage = action.message
                )
            }
            is LiveRealtimeAction.UpdateWatchedText -> updateRoomWatchedText(action.text)
            is LiveRealtimeAction.UpdateOnlineRankCount -> updateRoomOnlineRank(action.count)
            is LiveRealtimeAction.UpdateRoomTitle -> updateRoomTitle(action.title)
            is LiveRealtimeAction.EmitChat -> emitLiveChatItem(action.item)
            is LiveRealtimeAction.EmitSuperChat -> {
                if (!superChatEnabled) return
                if (!persistSuperChats && shouldExpireLiveSuperChat(action.item.superChatEndTime, System.currentTimeMillis() / 1000L)) return
                val roomBoundItem = action.item.copy(originRoomId = currentRoomId)
                _superChatItems.update { items ->
                    (listOf(roomBoundItem) + items.filterNot { it.superChatId > 0L && it.superChatId == action.id })
                        .take(MAX_ACTIVE_SUPER_CHAT_ITEMS)
                }
                scheduleSuperChatExpiry()
                if (isSeenOrDuplicateSuperChat(roomBoundItem)) return
                rememberSeenSuperChatId(roomBoundItem.superChatId)
                emitLiveChatItem(roomBoundItem)
                _superChatFlashFlow.tryEmit(roomBoundItem)
            }
            is LiveRealtimeAction.RemoveSuperChats -> {
                val ids = action.ids.toSet()
                _superChatItems.update { items ->
                    items.filterNot { it.superChatId > 0L && it.superChatId in ids }
                }
            }
            is LiveRealtimeAction.RecallDanmaku -> {
                emitLiveChatItem(
                    LiveDanmakuItem(
                        text = localizedString(R.string.w12_live_dm_recalled, "有弹幕被撤回"),
                        uname = localizedString(R.string.w12_system, "系统"),
                        idStr = action.id
                    )
                )
            }
            is LiveRealtimeAction.RefreshRedPocket -> refreshLiveRedPocket(action.message)
            is LiveRealtimeAction.UpdateVote -> {
                _voteSnapshot.update { previous ->
                    previous.copy(
                        current = action.vote,
                        history = if (action.vote.isActive) previous.history else {
                            listOf(action.vote) + previous.history.filterNot {
                                it.interactionId > 0L && it.interactionId == action.vote.interactionId
                            }
                        }.take(10)
                    )
                }
                emitLiveChatItem(action.announcement)
            }
        }
    }

    private fun refreshLiveRedPocket(message: String) {
        emitLiveChatItem(
            LiveDanmakuItem(
                text = message,
                uname = localizedString(R.string.w12_live_red_pocket, "红包"),
                color = 0xFFB54A
            )
        )
        refreshLiveRedPocketInfo(currentRoomId)
    }

    private fun refreshLiveRedPocketInfo(roomId: Long) {
        if (roomId <= 0L) return
        val account = TokenManager.accountIdentity.value
        val requestKey = roomId to account
        if (redPocketRequestKey == requestKey && redPocketJob?.isActive == true) return
        redPocketJob?.cancel()
        redPocketRequestKey = requestKey
        redPocketJob = viewModelScope.launch {
            LiveRepository.getLiveRedPocketInfo(roomId, account).onSuccess { info ->
                if (currentRoomId != roomId || TokenManager.accountIdentity.value != account) return@onSuccess
                _uiState.update { state ->
                    val current = state as? LivePlayerState.Success ?: return@update state
                    if (current.roomInfo.roomId != roomId) return@update current
                    current.copy(redPocketInfo = info)
                }
            }
        }
    }

    private fun emitLiveChatItem(item: LiveDanmakuItem) {
        // 先补齐房间表情资源，再执行过滤；否则房间全局表情尚未异步加载完成时，
        // 纯表情和带表情的弹幕会以不同状态进入过滤器，甚至被误判成普通文字。
        val resolved = messageEmoteResolver.resolve(item).copy(originRoomId = currentRoomId)
        val account = TokenManager.accountIdentity.value
        if (danmakuFilter.blocks(resolved)) {
            recordLiveDanmakuFilterHit(resolved, danmakuFilter.matchedRule(resolved), account)
            return
        }
        val myMid = com.android.purebilibili.core.store.TokenManager.midCache ?: 0L
        val isRecentlyMySent = resolved.uid == myMid
            && resolved.text == recentSentDanmaku
            && (System.currentTimeMillis() - recentSentTime) < 10_000L
        if (isRecentlyMySent) {
            recentSentDanmaku = null
            android.util.Log.d("LivePlayer", "🔄 Skipped duplicate self-sent danmaku: ${resolved.text}")
            return
        }
        if (resolved.eventKey.isNotBlank() && recentChatMessages.any { it.item.eventKey == resolved.eventKey }) {
            return
        }
        appendChatHistory(resolved)
        if (!resolved.isSuperChat) _danmakuFlow.tryEmit(resolved)
    }

    private fun appendChatHistory(item: LiveDanmakuItem) {
        recordChatHistory(item)
        if (!applyingChatBatch) publishChatHistory()
    }

    private fun recordChatHistory(item: LiveDanmakuItem) {
        if (recentChatMessages.size == MAX_CHAT_HISTORY_ITEMS) recentChatMessages.removeFirst()
        recentChatMessages.addLast(LiveChatMessage(++nextChatSequence, item))
    }

    private fun publishChatHistory() {
        _chatHistory.value = recentChatMessages.toList()
    }

    private fun isSeenOrDuplicateSuperChat(item: LiveDanmakuItem): Boolean =
        (item.isSuperChat && item.superChatId > 0L && item.superChatId in seenSuperChatIds) ||
            isDuplicateLiveSuperChat(item, recentChatMessages.asSequence().map { it.item }.asIterable())

    private fun rememberSeenSuperChatId(id: Long) {
        if (id <= 0L) return
        seenSuperChatIds.add(id)
        if (seenSuperChatIds.size > MAX_SEEN_SUPER_CHAT_IDS) {
            val iterator = seenSuperChatIds.iterator()
            if (iterator.hasNext()) {
                iterator.next()
                iterator.remove()
            }
        }
    }

    fun updateTopRankViewers(
        roomId: Long,
        anchorUid: Long,
        items: List<com.android.purebilibili.data.model.response.LiveContributionRankItem>,
    ) {
        if (items.isEmpty() || roomId <= 0L || anchorUid <= 0L) return
        val stateRoomId = (_uiState.value as? LivePlayerState.Success)?.roomInfo?.roomId
        val roomMatches = currentRoomId == roomId || stateRoomId == roomId
        if (roomMatches && currentUid == anchorUid) {
            _topRankViewers.value = items.take(3)
        }
    }

    private fun refreshTopRankViewers(
        targetRoomId: Long,
        targetUid: Long,
        retryDelaysMs: LongArray = longArrayOf(0L, 1500L, 3000L),
    ) {
        if (targetRoomId <= 0L || targetUid <= 0L) return
        topRankPreviewJob?.cancel()
        topRankPreviewJob = viewModelScope.launch {
            for (waitMs in retryDelaysMs) {
                if (waitMs > 0L) delay(waitMs)
                val result = try {
                    LiveRepository.getLiveContributionRank(
                        roomId = targetRoomId,
                        ruid = targetUid,
                        type = com.android.purebilibili.data.repository.LiveContributionRankType.ONLINE,
                        page = 1,
                    )
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Result.failure(e)
                }
                val items = result.getOrNull()
                if (!items.isNullOrEmpty()) {
                    updateTopRankViewers(targetRoomId, targetUid, items)
                    return@launch
                }
                if (result.isSuccess) {
                    return@launch
                }
                result.exceptionOrNull()?.let { error ->
                    com.android.purebilibili.core.util.Logger.w(
                        "LivePlayerVM",
                        "topRankViewers fetch failed (room=$targetRoomId): ${error.message}",
                    )
                }
            }
        }
    }

    private fun clearChatHistory() {
        recentChatMessages.clear()
        seenSuperChatIds.clear()
        nextChatSequence = 0L
        _liveRoomStats.value = LiveRoomDynamicStats()
        topRankPreviewJob?.cancel()
        topRankPreviewJob = null
        topRankBackfillAttemptedRoomId = 0L
        _topRankViewers.value = emptyList()
        publishChatHistory()
    }

    private fun emitOwnLiveChatItem(item: LiveDanmakuItem) {
        val resolved = messageEmoteResolver.resolve(item).copy(originRoomId = currentRoomId)
        appendChatHistory(resolved)
        _danmakuFlow.tryEmit(resolved)
    }

    private fun updateRoomWatchedText(text: String) {
        if (text.isBlank()) return
        _liveRoomStats.update { it.copy(watchedText = text) }
    }

    private fun updateRoomOnlineRank(count: Long) {
        if (count < 0L) return
        _liveRoomStats.update {
            val cntText = formatLiveCompactCount(count)
            it.copy(
                onlineRankText = localizedString(R.string.w12_live_online_rank_fmt, "高能观众($cntText)", cntText),
                onlineRankCountText = cntText,
            )
        }
        if (count > 0L &&
            _topRankViewers.value.isEmpty() &&
            topRankPreviewJob?.isActive != true &&
            currentRoomId > 0L &&
            currentUid > 0L &&
            topRankBackfillAttemptedRoomId != currentRoomId
        ) {
            topRankBackfillAttemptedRoomId = currentRoomId
            refreshTopRankViewers(
                targetRoomId = currentRoomId,
                targetUid = currentUid,
                retryDelaysMs = longArrayOf(0L, 2000L),
            )
        }
    }

    private fun updateRoomTitle(title: String) {
        if (title.isBlank()) return
        _uiState.update { state ->
            val current = state as? LivePlayerState.Success ?: return@update state
            current.copy(roomInfo = current.roomInfo.copy(title = title))
        }
    }

    private fun formatLiveCompactCount(value: Long): String =
        NetworkModule.appContext?.let { com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(it, value) } ?: FormatUtils.formatStat(value)

    private fun updateLiveHeartbeatForRoom(roomInfo: RoomInfo) {
        if (roomInfo.liveStatus == 1 && currentRoomId > 0L) {
            resumeLiveHeartbeatIfNeeded()
        } else {
            pauseLiveHeartbeat()
        }
    }

    fun pauseLiveHeartbeat() {
        liveHeartbeatJob?.cancel()
        liveHeartbeatJob = null
    }

    fun resumeLiveHeartbeatIfNeeded() {
        if (!livePlaybackRequested) return
        val state = _uiState.value as? LivePlayerState.Success ?: return
        if (currentRoomId <= 0L || state.roomInfo.liveStatus != 1) return
        if (liveHeartbeatJob?.isActive == true) return
        liveHeartbeatJob = viewModelScope.launch {
            var intervalSec = 60
            while (isActive && currentRoomId > 0L) {
                LiveRepository.reportLiveHeartbeat(
                    roomId = currentRoomId,
                    lastIntervalSec = intervalSec
                ).onSuccess { nextInterval ->
                    intervalSec = nextInterval
                }
                delay(intervalSec.coerceAtLeast(1) * 1000L)
            }
        }
    }

    fun setLivePlaybackRequested(playWhenReady: Boolean) {
        if (livePlaybackRequested == playWhenReady) return
        livePlaybackRequested = playWhenReady
        if (playWhenReady) {
            resumeLiveHeartbeatIfNeeded()
            resumeLiveDanmakuIfNeeded()
        } else {
            pauseLiveHeartbeat()
            danmakuConnectJob?.cancel()
            danmakuConnectJob = null
            danmakuCollectJob?.cancel()
            danmakuCollectJob = null
            danmakuClient?.disconnect()
            danmakuClient = null
        }
    }

    private fun resumeLiveDanmakuIfNeeded() {
        if (livePlaybackRequested && currentRoomId > 0L &&
            danmakuClient == null && danmakuConnectJob?.isActive != true
        ) {
            startLiveDanmaku(currentRoomId, preloadHistory = false)
        }
    }

    /**
     * 播放器真正开始输出后才恢复自动刷新额度，避免一批持续 403 的新地址
     * 在“刷新地址 -> 再次失败”之间无限重置恢复次数。
     */
    fun onPlaybackStarted() {
        resetPlaybackReloadBudget()
    }

    private fun resetPlaybackReloadBudget() {
        remainingReloadAttempts = MAX_PLAYBACK_RELOAD_ATTEMPTS
    }
    
    override fun onCleared() {
        super.onCleared()
        liveStreamLoadJob?.cancel()
        liveRoomInfoJob?.cancel()
        redPocketJob?.cancel()
        danmakuConnectJob?.cancel()
        danmakuCollectJob?.cancel()
        liveHeartbeatJob?.cancel()
        superChatExpiryJob?.cancel()
        followJob?.cancel()
        danmakuClient?.disconnect()
        _superChatItems.value = emptyList()
        CrashReporter.markLiveSessionEnd("view_model_cleared")
    }
}
