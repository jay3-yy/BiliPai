package com.android.purebilibili.feature.video.player

import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import androidx.compose.runtime.MutableState
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import com.android.purebilibili.core.lifecycle.BackgroundManager
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.feature.audio.player.AudioNowPlayingSession
import com.android.purebilibili.feature.video.viewmodel.VideoPlaybackUiState
import com.android.purebilibili.feature.widget.PlaybackWidgetProvider
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkConstructor
import io.mockk.mockkObject
import io.mockk.mockkStatic
import io.mockk.unmockkAll
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class MiniPlayerManagerLeakCleanupTest {

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        mockkObject(PlaybackWidgetProvider.Companion)
        every { PlaybackWidgetProvider.requestUpdate(any()) } returns Unit
    }

    @AfterTest
    fun tearDown() {
        unmockkAll()
        Dispatchers.resetMain()
    }

    @Test
    fun bufferingAndPipKeepConnectionsUntilPlaybackIsIdle() {
        mockkStatic(ContextCompat::class)
        every { ContextCompat.registerReceiver(any(), any(), any(), any()) } returns null
        val manager = newMiniPlayerManager(mockContext())
        val player = mockk<ExoPlayer>(relaxed = true)
        externalPlayerState(manager).value = player
        try {
            every { player.isPlaying } returns false
            every { player.playWhenReady } returns true
            every { player.playbackState } returns Player.STATE_BUFFERING
            assertTrue(manager.needsPlaybackConnections())
            every { player.playWhenReady } returns false
            assertFalse(manager.needsPlaybackConnections())
            manager.updatePlaybackRoutePipRequest(true)
            assertTrue(manager.needsPlaybackConnections())
            manager.updateSystemPipActive(true)
            assertTrue(manager.needsPlaybackConnections())
            manager.clearPlaybackRoutePipState()
            assertFalse(manager.needsPlaybackConnections())
        } finally {
            externalPlayerState(manager).value = null
            manager.release()
        }
    }

    @Test
    fun pausedPipRetainsItsVideoSurfaceUnderMemoryPressure() {
        mockkStatic(ContextCompat::class)
        every { ContextCompat.registerReceiver(any(), any(), any(), any()) } returns null
        mockkObject(BackgroundManager)
        every { BackgroundManager.isInBackground } returns true
        val manager = newMiniPlayerManager(mockContext())
        val player = mockk<ExoPlayer>(relaxed = true)
        every { player.playbackState } returns Player.STATE_READY
        every { player.playWhenReady } returns false
        externalPlayerState(manager).value = player
        @Suppress("UNCHECKED_CAST")
        val active = MiniPlayerManager::class.java.getDeclaredField("isActive\$delegate")
            .apply { isAccessible = true }.get(manager) as MutableState<Boolean>
        active.value = true
        try {
            manager.updatePlaybackRoutePipRequest(true)
            manager.onEnterBackground()
            manager.updateSystemPipActive(true)
            manager.onMemoryPressureTrim(android.content.ComponentCallbacks2.TRIM_MEMORY_COMPLETE, true)
            verify(exactly = 0) { player.clearVideoSurface() }
            verify(exactly = 0) { player.stop() }
        } finally {
            manager.clearPlaybackRoutePipState()
            externalPlayerState(manager).value = null
            manager.release()
        }
    }

    @Test
    fun clearingExternalPlayerReleasesItsSessionWrapper() {
        mockkStatic(ContextCompat::class)
        every { ContextCompat.registerReceiver(any(), any(), any(), any()) } returns null
        val manager = newMiniPlayerManager(mockContext())
        val player = mockk<ExoPlayer>(relaxed = true)
        val session = mockk<MediaSession>(relaxed = true)
        every { session.player } returns player
        externalPlayerState(manager).value = player
        manager.mediaSession = session
        try {
            assertTrue(manager.clearExternalPlayerIfMatches(player))

            verify(exactly = 1) { session.release() }
            assertNull(manager.mediaSession)
        } finally {
            manager.release()
        }
    }

    @Test
    fun clearingOldPlayerDoesNotReleaseSessionAlreadyBoundToAnotherPlayer() {
        mockkStatic(ContextCompat::class)
        every { ContextCompat.registerReceiver(any(), any(), any(), any()) } returns null
        val manager = newMiniPlayerManager(mockContext())
        val oldPlayer = mockk<ExoPlayer>(relaxed = true)
        val newPlayer = mockk<ExoPlayer>(relaxed = true)
        val session = mockk<MediaSession>(relaxed = true)
        every { session.player } returns newPlayer
        externalPlayerState(manager).value = oldPlayer
        manager.mediaSession = session
        try {
            assertTrue(manager.clearExternalPlayerIfMatches(oldPlayer))

            verify(exactly = 0) { session.release() }
            assertSame(session, manager.mediaSession)
        } finally {
            manager.release()
        }
    }

    @Test
    fun navigationStopReleasesPlayerAfterItsLastDetailPageWasDisposed() {
        mockkStatic(ContextCompat::class)
        every { ContextCompat.registerReceiver(any(), any(), any(), any()) } returns null
        mockkObject(SettingsManager)
        every { SettingsManager.getMiniPlayerModeSync(any()) } returns SettingsManager.MiniPlayerMode.OFF
        every { SettingsManager.getStopPlaybackOnExitSync(any()) } returns true
        mockkStatic(Looper::class)
        every { Looper.getMainLooper() } returns mockk(relaxed = true)
        mockkConstructor(Handler::class)
        val mainQueue = mutableListOf<Runnable>()
        every { anyConstructed<Handler>().post(capture(mainQueue)) } returns true

        val manager = newMiniPlayerManager(mockContext())
        val player = mockk<ExoPlayer>(relaxed = true)
        externalPlayerState(manager).value = player
        try {
            manager.retainPlayerForPage(player)
            manager.releasePlayerFromPage(player)
            verify(exactly = 0) { player.release() }

            manager.markLeavingByNavigation(forceStop = true)
            mainQueue.toList().forEach(Runnable::run)

            assertNull(manager.player)
            verify(exactly = 1) { player.release() }
        } finally {
            manager.release()
        }
    }

    @Test
    fun closingVideoDetailKeepsTheVideoOutputAlreadyOwnedByTheMiniPlayer() {
        mockkStatic(ContextCompat::class)
        every { ContextCompat.registerReceiver(any(), any(), any(), any()) } returns null
        val manager = newMiniPlayerManager(mockContext())
        val player = mockk<ExoPlayer>(relaxed = true)
        every { player.playWhenReady } returns true
        externalPlayerState(manager).value = player
        try {
            manager.retainPlayerForPage(player)
            manager.isMiniMode = true
            manager.releasePlayerFromPage(player)

            assertSame(player, manager.player)
            verify(exactly = 0) { player.clearVideoSurface() }
        } finally {
            externalPlayerState(manager).value = null
            manager.release()
        }
    }

    @Test
    fun pausedListeningBarDropsBuffersAfterTheLastDetailPageAndCanResume() {
        mockkStatic(ContextCompat::class)
        every { ContextCompat.registerReceiver(any(), any(), any(), any()) } returns null
        mockkObject(BackgroundManager)
        every { BackgroundManager.isInBackground } returns false
        val manager = newMiniPlayerManager(mockContext())
        val player = mockk<ExoPlayer>(relaxed = true)
        var playbackState = Player.STATE_READY
        every { player.playbackState } answers { playbackState }
        every { player.stop() } answers { playbackState = Player.STATE_IDLE }
        every { player.mediaItemCount } returns 1
        externalPlayerState(manager).value = player
        setCachedUiState(manager, mockk<VideoPlaybackUiState.Success>(relaxed = true))
        @Suppress("UNCHECKED_CAST")
        val activeState = MiniPlayerManager::class.java.getDeclaredField("isActive\$delegate")
            .apply { isAccessible = true }.get(manager) as MutableState<Boolean>
        activeState.value = true
        AudioNowPlayingSession.markListening()

        try {
            manager.retainPlayerForPage(player)
            manager.retainPlayerForPage(player)
            manager.releasePlayerFromPage(player)
            verify(exactly = 0) { player.stop() }

            manager.releasePlayerFromPage(player)
            verify(exactly = 1) { player.stop() }
            verify(exactly = 1) { player.clearVideoSurface() }
            verify(exactly = 0) { player.release() }
            assertSame(player, manager.player)
            assertNull(manager.cachedUiState)

            assertTrue(manager.togglePlayPause())
            verify(exactly = 1) { player.prepare() }
            verify(exactly = 1) { player.play() }
        } finally {
            AudioNowPlayingSession.dismiss()
            externalPlayerState(manager).value = null
            manager.release()
        }
    }

    @Suppress("UNCHECKED_CAST")
    private fun externalPlayerState(manager: MiniPlayerManager): MutableState<ExoPlayer?> =
        MiniPlayerManager::class.java.getDeclaredField("_externalPlayer\$delegate")
            .apply { isAccessible = true }.get(manager) as MutableState<ExoPlayer?>

    private fun setCachedUiState(manager: MiniPlayerManager, state: VideoPlaybackUiState.Success) {
        MiniPlayerManager::class.java.getDeclaredField("cachedUiState")
            .apply { isAccessible = true }.set(manager, state)
    }

    @Test
    fun `dismiss releases media session when playback is closed`() {
        mockkStatic(ContextCompat::class)
        every { ContextCompat.registerReceiver(any(), any(), any(), any()) } returns null

        val context = mockContext()
        val manager = newMiniPlayerManager(context)
        val mediaSession = mockk<MediaSession>(relaxed = true)
        manager.mediaSession = mediaSession

        try {
            manager.dismiss()

            verify(exactly = 1) { mediaSession.release() }
        } finally {
            BackgroundManager.removeListener(manager)
        }
    }

    @Test
    fun `release unregisters receiver and background listener`() {
        mockkStatic(ContextCompat::class)
        every { ContextCompat.registerReceiver(any(), any(), any(), any()) } returns null

        val context = mockContext()
        val manager = newMiniPlayerManager(context)

        manager.release()

        verify(exactly = 1) { context.unregisterReceiver(any()) }
        assertFalse(backgroundListeners().contains(manager))
    }

    @Test
    fun `task removal stops local audio and leaves remote snapshot cleanup to its service`() {
        mockkStatic(ContextCompat::class)
        every { ContextCompat.registerReceiver(any(), any(), any(), any()) } returns null
        val context = mockContext()
        val manager = newMiniPlayerManager(context)
        val player = mockk<ExoPlayer>(relaxed = true)
        val mediaSession = mockk<MediaSession>(relaxed = true)
        @Suppress("UNCHECKED_CAST")
        val playerState = MiniPlayerManager::class.java.getDeclaredField("_player\$delegate")
            .apply { isAccessible = true }.get(manager) as MutableState<ExoPlayer?>
        playerState.value = player
        manager.mediaSession = mediaSession
        AudioNowPlayingSession.markListening()
        AudioNowPlayingSession.publishBarOverlayVisible(true)

        try {
            manager.dismissForTaskRemoval()

            verify(exactly = 1) { player.pause() }
            verify(exactly = 1) { player.stop() }
            verify(exactly = 1) { mediaSession.release() }
            // 只停止本地播放服务，独立音频服务自行完成快照清理。
            verify(exactly = 1) { context.stopService(any()) }
            verify(exactly = 0) { context.startService(any()) }
            assertFalse(AudioNowPlayingSession.active.value)
            assertFalse(AudioNowPlayingSession.barOverlayVisible.value)
        } finally {
            playerState.value = null
            manager.release()
            AudioNowPlayingSession.dismiss()
            AudioNowPlayingSession.publishBarOverlayVisible(false)
        }
    }

    @Test
    fun `navigation exit offloads widget update and notification stop IPC off caller thread`() {
        mockkStatic(ContextCompat::class)
        every { ContextCompat.registerReceiver(any(), any(), any(), any()) } returns null
        mockkObject(SettingsManager)
        every { SettingsManager.getMiniPlayerModeSync(any()) } returns SettingsManager.MiniPlayerMode.OFF
        every { SettingsManager.getStopPlaybackOnExitSync(any()) } returns true

        val callerThread = Thread.currentThread()
        val ipcThreads = java.util.Collections.synchronizedList(mutableListOf<Thread>())
        val latch = java.util.concurrent.CountDownLatch(3)

        val context = mockk<Context>(relaxed = true)
        val notificationManager = mockk<NotificationManager>(relaxed = true)
        every { context.getSystemService(Context.NOTIFICATION_SERVICE) } returns notificationManager
        every { notificationManager.cancel(any()) } answers {
            ipcThreads += Thread.currentThread()
            latch.countDown()
        }
        every { context.startService(any()) } answers {
            ipcThreads += Thread.currentThread()
            latch.countDown()
            ComponentName("com.android.purebilibili", "PlaybackService")
        }
        every { PlaybackWidgetProvider.requestUpdate(any()) } answers {
            ipcThreads += Thread.currentThread()
            latch.countDown()
        }

        val manager = newMiniPlayerManager(context)
        val mediaSession = mockk<MediaSession>(relaxed = true)
        manager.mediaSession = mediaSession
        @Suppress("UNCHECKED_CAST")
        val activeState = MiniPlayerManager::class.java.getDeclaredField("isActive\$delegate")
            .apply { isAccessible = true }.get(manager) as MutableState<Boolean>
        activeState.value = true

        try {
            manager.markLeavingByNavigation(forceStop = true)

            verify(exactly = 1) { mediaSession.release() }
            assertTrue(latch.await(3, java.util.concurrent.TimeUnit.SECONDS))
            assertTrue(ipcThreads.size == 3 && ipcThreads.none { it === callerThread })
        } finally {
            manager.release()
        }
    }

    private fun newMiniPlayerManager(context: Context): MiniPlayerManager {
        val constructor = MiniPlayerManager::class.java.getDeclaredConstructor(Context::class.java)
        constructor.isAccessible = true
        return constructor.newInstance(context)
    }

    private fun mockContext(): Context {
        val context = mockk<Context>(relaxed = true)
        val notificationManager = mockk<NotificationManager>(relaxed = true)
        every { context.getSystemService(Context.NOTIFICATION_SERVICE) } returns notificationManager
        every { context.startService(any()) } returns ComponentName("com.android.purebilibili", "PlaybackService")
        return context
    }

    @Suppress("UNCHECKED_CAST")
    private fun backgroundListeners(): MutableList<BackgroundManager.BackgroundStateListener> {
        val field = BackgroundManager::class.java.getDeclaredField("listeners")
        field.isAccessible = true
        return field.get(BackgroundManager) as MutableList<BackgroundManager.BackgroundStateListener>
    }
}
