@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.android.purebilibili.core.player

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.dash.DashMediaSource
import androidx.media3.exoplayer.source.ConcatenatingMediaSource
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import com.android.purebilibili.core.network.NetworkModule
import com.android.purebilibili.core.util.Logger
import com.android.purebilibili.data.model.response.SponsorSegment
import com.android.purebilibili.data.repository.DanmakuRepository
import com.android.purebilibili.feature.plugin.LocalSponsorStore
import com.android.purebilibili.feature.plugin.SponsorBlockPlaybackSession
import com.android.purebilibili.plugin.sdk.SkipAction
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.io.File
import java.security.MessageDigest
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

/**
 * 播放器基类 ViewModel
 * 
 * 提供 VideoPlaybackViewModel 和 BangumiPlayerViewModel 共用的功能：
 * 1. ExoPlayer 管理
 * 2. 空降助手 (SponsorBlock) 逻辑
 * 3. DASH 视频播放
 * 4. 弹幕数据加载
 */
abstract class BasePlayerViewModel : ViewModel() {
    
    // ========== 播放器引用 ==========
    protected var exoPlayer: ExoPlayer? = null
    
    /**
     * 绑定播放器实例
     */
    open fun attachPlayer(player: ExoPlayer) {
        if (exoPlayer !== player) restoreSponsorMutedVolume()
        this.exoPlayer = player
        PlayerVolumeController.applyPreferredVolume(player)
    }
    
    /**
     * 获取播放器当前位置
     */
    fun getPlayerCurrentPosition(): Long = exoPlayer?.currentPosition ?: 0L
    
    /**
     * 获取播放器总时长
     */
    fun getPlayerDuration(): Long {
        val duration = exoPlayer?.duration ?: 0L
        return if (duration < 0) 0L else duration
    }
    
    /**
     * 跳转到指定位置
     */
    fun seekTo(position: Long) {
        exoPlayer?.seekTo(position)
    }
    
    // ========== 空降助手 (SponsorBlock) ==========
    
    private val _currentSponsorSegment = MutableStateFlow<SponsorSegment?>(null)
    val currentSponsorSegment: StateFlow<SponsorSegment?> = _currentSponsorSegment.asStateFlow()

    private val _showSkipButton = MutableStateFlow(false)
    val showSkipButton: StateFlow<Boolean> = _showSkipButton.asStateFlow()

    private data class SponsorMute(val player: ExoPlayer, val originalVolume: Float, val untilMs: Long)

    private var sponsorSession: SponsorBlockPlaybackSession? = null
    private var sponsorMute: SponsorMute? = null

    protected suspend fun runSponsorPlayback(bvid: String, cid: Long) {
        resetSponsorState()
        if (bvid.isBlank() || cid <= 0L) return
        val session = SponsorBlockPlaybackSession()
        sponsorSession = session
        val loadedRevision = LocalSponsorStore.revision.value
        try {
            session.onVideoLoad(bvid, cid)
            LocalSponsorStore.revision.collectLatest { revision ->
                if (revision != loadedRevision && sponsorSession === session) session.refreshLocalSegments()
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Logger.w(TAG, "SponsorBlock: load failed for $bvid/$cid: ${error.message}")
        } finally {
            if (sponsorSession === session) resetSponsorState()
        }
    }

    suspend fun checkAndSkipSponsor() {
        val player = exoPlayer ?: return
        val session = sponsorSession ?: return
        val currentPosition = player.currentPosition
        val mute = sponsorMute
        if (mute != null && currentPosition >= mute.untilMs) restoreSponsorMutedVolume()

        val action = session.onPositionUpdate(currentPosition)
        if (sponsorSession !== session || exoPlayer !== player) return
        val segment = if (action is SkipAction.ShowButton) session.getActiveSegment() else null
        _currentSponsorSegment.value = segment
        _showSkipButton.value = segment != null

        when (action) {
            is SkipAction.SkipTo -> {
                player.seekTo(action.positionMs)
                if (action.showToast) onSponsorPlaybackFeedback(action.reason)
            }
            is SkipAction.Mute -> {
                val originalVolume = sponsorMute?.originalVolume ?: player.volume
                sponsorMute = SponsorMute(player, originalVolume, action.untilMs)
                player.volume = 0f
                if (action.showToast) onSponsorPlaybackFeedback(action.reason)
            }
            else -> Unit
        }
    }

    fun skipCurrentSponsorSegment() {
        val segment = _currentSponsorSegment.value ?: return
        val player = exoPlayer ?: return
        dismissSponsorSkipButton()
        player.seekTo(segment.endTimeMs)
        onSponsorPlaybackFeedback(localizedString(R.string.w17_sb_skipped_cat_fmt, "已跳过: ${segment.categoryName}", segment.categoryName))
    }

    fun dismissSponsorSkipButton() {
        _currentSponsorSegment.value?.let { sponsorSession?.markAsSkipped(it.UUID) }
        _currentSponsorSegment.value = null
        _showSkipButton.value = false
    }

    internal fun restoreSponsorMutedVolume() {
        val mute = sponsorMute ?: return
        sponsorMute = null
        mute.player.volume = mute.originalVolume
    }

    protected fun resetSponsorState() {
        sponsorSession?.onVideoEnd()
        sponsorSession = null
        _currentSponsorSegment.value = null
        _showSkipButton.value = false
        restoreSponsorMutedVolume()
    }

    protected open fun onSponsorPlaybackFeedback(message: String) = Unit

    // ========== DASH 视频播放 ==========
    
    /**
     * 播放 DASH 格式视频（视频+音频分离）
     * 
     * @param videoUrl 视频流 URL
     * @param audioUrl 音频流 URL（可选）
     * @param seekToMs 开始播放位置（毫秒）
     * @param resetPlayer 是否重置播放器状态（默认true，切换清晰度时可设为false以减少闪烁）
     */
    @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
    protected fun playDashVideo(
        videoUrl: String, 
        audioUrl: String?, 
        seekToMs: Long = 0L,
        resetPlayer: Boolean = true,
        referer: String = "https://www.bilibili.com",
        dashManifest: String? = null,
        playWhenReady: Boolean = true
    ) {
        val player = exoPlayer
        if (player == null) {
            Logger.e(TAG, "❌ playDashVideo: exoPlayer is NULL! Cannot play video.")
            return
        }
        Logger.d(TAG, "▶️ playDashVideo: referer=$referer, seekTo=${seekToMs}ms, reset=$resetPlayer, video=${videoUrl.take(50)}...")
        
        PlayerVolumeController.applyPreferredVolume(player)
        
        val mediaSourceFactory = buildProgressiveMediaSourceFactory(referer)

        val finalSource = createDashMediaSource(
            manifest = dashManifest,
            referer = referer
        ) ?: run {
            val videoSource = mediaSourceFactory.createMediaSource(MediaItem.fromUri(videoUrl))
            if (!audioUrl.isNullOrEmpty()) {
                val audioSource = mediaSourceFactory.createMediaSource(MediaItem.fromUri(audioUrl))
                MergingMediaSource(videoSource, audioSource)
            } else {
                videoSource
            }
        }
        
        //  [修复] 使用 resetPosition=false 减少切换时的闪烁
        player.setMediaSource(finalSource, /* resetPosition = */ resetPlayer)
        player.playWhenReady = playWhenReady
        player.prepare()
        if (seekToMs > 0) {
            player.seekTo(seekToMs)
        }
        Logger.d(TAG, "✅ playDashVideo: Player prepared, playWhenReady=$playWhenReady")
    }

    /**
     * Media3 cannot infer the initialization/index ranges of Bilibili's standalone m4s URLs
     * from a pair of progressive sources. When the API gives us a complete DASH description,
     * use a small local MPD so Media3 requests the fMP4 byte ranges correctly.
     */
    @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
    private fun createDashMediaSource(
        manifest: String?,
        referer: String
    ): MediaSource? {
        if (manifest.isNullOrBlank()) return null
        val context = NetworkModule.appContext ?: return null
        val manifestUri = writeDashManifest(context, manifest) ?: return null
        val headers = mapOf(
            "Referer" to referer,
            "User-Agent" to "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36"
        )
        val upstreamFactory = PlaybackHttpDataSourceFactory.create(
            headers = headers,
        )
        val cachedFactory = PlaybackMediaCache.buildCachedDataSourceFactory(context, upstreamFactory)
        val dataSourceFactory: DataSource.Factory = DefaultDataSource.Factory(context, cachedFactory)
        val mediaItem = MediaItem.Builder()
            .setUri(manifestUri)
            .setMimeType(MimeTypes.APPLICATION_MPD)
            .build()
        return DashMediaSource.Factory(dataSourceFactory).createMediaSource(mediaItem)
    }

    private fun writeDashManifest(context: Context, manifest: String): Uri? {
        return runCatching {
            val digest = MessageDigest.getInstance("SHA-256")
                .digest(manifest.toByteArray())
                .take(12)
                .joinToString(separator = "") { byte -> "%02x".format(byte) }
            val directory = File(context.cacheDir, "bangumi_dash_manifests").apply { mkdirs() }
            val file = File(directory, "dash_$digest.mpd")
            if (!file.exists()) file.writeText(manifest)
            Uri.fromFile(file)
        }.onFailure { error ->
            Logger.w(TAG, "⚠️ 无法写入课程 DASH manifest: ${error.message}")
        }.getOrNull()
    }

    /**
     * 播放分段 durl 视频（多段 MP4）
     */
    @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
    protected fun playSegmentedVideo(
        segmentUrls: List<String>,
        seekToMs: Long = 0L,
        resetPlayer: Boolean = true,
        referer: String = "https://www.bilibili.com",
        playWhenReady: Boolean = true
    ) {
        val player = exoPlayer ?: return
        val cleanUrls = segmentUrls.filter { it.isNotBlank() }
        if (cleanUrls.isEmpty()) return

        if (cleanUrls.size == 1) {
            playDashVideo(
                videoUrl = cleanUrls.first(),
                audioUrl = null,
                seekToMs = seekToMs,
                resetPlayer = resetPlayer,
                referer = referer,
                playWhenReady = playWhenReady
            )
            return
        }

        PlayerVolumeController.applyPreferredVolume(player)
        val mediaSourceFactory = buildProgressiveMediaSourceFactory(referer)
        val concatenated = ConcatenatingMediaSource().apply {
            cleanUrls.forEach { url ->
                addMediaSource(mediaSourceFactory.createMediaSource(MediaItem.fromUri(url)))
            }
        }

        player.setMediaSource(concatenated, resetPlayer)
        player.playWhenReady = playWhenReady
        player.prepare()
        if (seekToMs > 0) {
            player.seekTo(seekToMs)
        }
        Logger.d(TAG, "✅ playSegmentedVideo: segmentCount=${cleanUrls.size}, seekTo=${seekToMs}ms")
    }

    @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
    private fun buildProgressiveMediaSourceFactory(referer: String): ProgressiveMediaSource.Factory {
        val headers = mapOf(
            "Referer" to referer,
            "User-Agent" to "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36"
        )
        val upstreamFactory = PlaybackHttpDataSourceFactory.create(
            headers = headers,
        )
        val dataSourceFactory: DataSource.Factory = NetworkModule.appContext?.let { context ->
            PlaybackMediaCache.buildCachedDataSourceFactory(context, upstreamFactory)
        } ?: upstreamFactory

        // B站分段与 DASH 常用 fMP4/m4s，需要显式 extractor 配置保证可播
        val extractorsFactory = androidx.media3.extractor.DefaultExtractorsFactory()
            .setConstantBitrateSeekingEnabled(true)
        return ProgressiveMediaSource.Factory(dataSourceFactory, extractorsFactory)
    }
    
    /**
     * 播放普通视频（单一 URL）
     * 
     * @param url 视频 URL
     * @param seekToMs 开始播放位置（毫秒）
     */
    protected fun playVideo(url: String, seekToMs: Long = 0L) {
        val player = exoPlayer ?: return
        Logger.d(TAG, " playVideo: seekTo=${seekToMs}ms, url=${url.take(50)}...")
        
        PlayerVolumeController.applyPreferredVolume(player)
        
        val mediaSource = buildProgressiveMediaSourceFactory("https://www.bilibili.com")
            .createMediaSource(MediaItem.fromUri(url))
        player.setMediaSource(mediaSource)
        player.prepare()
        if (seekToMs > 0) {
            player.seekTo(seekToMs)
        }
        player.playWhenReady = true
    }
    
    // ========== 弹幕数据 ==========
    
    private val _danmakuData = MutableStateFlow<ByteArray?>(null)
    val danmakuData: StateFlow<ByteArray?> = _danmakuData.asStateFlow()
    
    /**
     * 加载弹幕数据
     */
    protected fun loadDanmaku(cid: Long) {
        viewModelScope.launch {
            val data = DanmakuRepository.getDanmakuRawData(cid)
            if (data != null) {
                _danmakuData.value = data
                Logger.d(TAG, "📝 Danmaku loaded: ${data.size} bytes for cid=$cid")
            }
        }
    }
    
    /**
     * 清除弹幕数据
     */
    protected fun clearDanmaku() {
        _danmakuData.value = null
    }
    
    // ========== 生命周期 ==========
    
    override fun onCleared() {
        resetSponsorState()
        super.onCleared()
        exoPlayer = null
    }
    
    companion object {
        private const val TAG = "BasePlayerVM"
    }
}
