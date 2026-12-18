@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.android.purebilibili.feature.video

import android.graphics.Rect
import android.view.SurfaceView
import android.view.View
import android.view.ViewGroup
import android.view.LayoutInflater
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.IntSize
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.android.purebilibili.core.store.FullscreenAspectRatio
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.ui.AppThemeConfig
import com.android.purebilibili.core.ui.LocalAppThemeConfig
import com.android.purebilibili.data.model.response.ViewInfo
import com.android.purebilibili.feature.video.state.VideoPlayerState
import com.android.purebilibili.feature.video.ui.section.VideoPlayerSection
import com.android.purebilibili.feature.video.ui.section.VideoPlayerSectionActions
import com.android.purebilibili.feature.video.ui.section.VideoPlayerSectionState
import com.android.purebilibili.feature.video.viewmodel.VideoPlaybackUiState
import java.util.concurrent.atomic.AtomicLong
import com.android.purebilibili.R
import com.android.purebilibili.feature.video.ui.components.PortraitVideoEnhancementSession
import com.android.purebilibili.feature.video.ui.components.PortraitVideoEnhancementSurface
import com.android.purebilibili.feature.video.ui.components.VideoAspectRatio
import com.android.purebilibili.feature.video.ui.components.applyPlayerViewResizeMode
import com.android.purebilibili.feature.video.ui.pager.PortraitVideoViewportContainer
import com.android.purebilibili.feature.video.ui.section.rebindPlayerSurfaceIfNeeded
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.nav.core.NavDisplay
import top.yukonga.miuix.kmp.nav.core.NavKey
import top.yukonga.miuix.kmp.nav.core.navBackStackOf

@RunWith(AndroidJUnit4::class)
class PlayerViewportResizeUiRegressionTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private object LocalVideo : NavKey

    @Test
    fun fullscreenRecoveryRelayoutsCachedChildrenEvenWhenOuterSizeIsAlreadyCorrect() {
        rule.runOnUiThread {
            for (texture in listOf(false, true)) {
                val view = if (texture) {
                    LayoutInflater.from(rule.activity)
                        .inflate(R.layout.view_player_texture, null, false) as PlayerView
                } else PlayerView(rule.activity)
                view.useController = false
                val frame = view.findViewById<AspectRatioFrameLayout>(androidx.media3.ui.R.id.exo_content_frame)
                frame.setAspectRatio(16f / 9f)
                view.measure(
                    View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(1200, View.MeasureSpec.EXACTLY),
                )
                view.layout(0, 0, 1920, 1200)
                val surface = requireNotNull(view.videoSurfaceView)
                // 模拟重新挂载后外框正确、内部布局仍残留分栏位置；测量规格未变。
                repeat(2) {
                    frame.layout(0, 0, 1280, 720)
                    surface.layout(0, 0, 1280, 720)
                    applyPlayerViewResizeMode(view, AspectRatioFrameLayout.RESIZE_MODE_FIT, forceRelayout = true)
                    assertEquals(1920, view.width)
                    assertEquals(1200, view.height)
                    assertEquals(1920, surface.width)
                    assertEquals(1080, surface.height)
                    assertEquals(0, frame.left)
                    assertEquals(60, frame.top)
                }
            }
        }
    }

    @Test
    fun nativeSurfaceRecoveryUsesCurrentViewportEvenWhenOnlyOuterBoundsWereUpdated() {
        rule.runOnUiThread {
            for (texture in listOf(false, true)) {
                val layoutRes = if (texture) R.layout.view_detail_player_texture else R.layout.view_detail_player_surface
                val view = LayoutInflater.from(rule.activity).inflate(layoutRes, null, false) as PlayerView
                view.findViewById<AspectRatioFrameLayout>(androidx.media3.ui.R.id.exo_content_frame)
                    .setAspectRatio(16f / 9f)
                view.measure(
                    View.MeasureSpec.makeMeasureSpec(1280, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(720, View.MeasureSpec.EXACTLY),
                )
                view.layout(0, 0, 1280, 720)
                // AndroidView can publish the new outer bounds before Media3's child measure.
                view.layout(0, 0, 1920, 1200)
                applyPlayerViewResizeMode(view, AspectRatioFrameLayout.RESIZE_MODE_FIT, forceRelayout = true)
                val surface = requireNotNull(view.videoSurfaceView)
                assertEquals("The video must not retain the split-pane width", 1920, surface.width)
                assertEquals("FIT must preserve the source ratio", 1080, surface.height)
                val frame = surface.parent as View
                assertEquals("FIT must center the letterbox vertically", 60, frame.top)
                assertEquals(0, frame.left)
                assertEquals(AspectRatioFrameLayout.RESIZE_MODE_FIT, view.resizeMode)
            }
        }
    }

    @Test
    fun verticalVideoExpandsFromInlineHeightAndReturnsInTheSamePortraitWindow() {
        rule.runOnUiThread {
            for (layout in listOf(R.layout.view_detail_player_surface, R.layout.view_detail_player_texture)) {
                val view = LayoutInflater.from(rule.activity).inflate(layout, null, false) as PlayerView
                val frame = view.findViewById<AspectRatioFrameLayout>(androidx.media3.ui.R.id.exo_content_frame)
                frame.setAspectRatio(9f / 16f)
                val surface = requireNotNull(view.videoSurfaceView)
                fun resize(height: Int) {
                    applyPlayerViewResizeMode(
                        view, AspectRatioFrameLayout.RESIZE_MODE_FIT, forceRelayout = true,
                        expectedWidth = 922, expectedHeight = height,
                    )
                }
                resize(1331)
                assertEquals(749f, surface.width.toFloat(), 1f)
                resize(2048)
                assertEquals(922, surface.width)
                assertEquals(1639f, surface.height.toFloat(), 1f)
                assertEquals(0, frame.left + surface.left)
                assertEquals((2048 - surface.height) / 2f, (frame.top + surface.top).toFloat(), 1f)
                resize(1331)
                assertEquals(1331, surface.height)
                assertEquals((922 - surface.width) / 2f, (frame.left + surface.left).toFloat(), 1f)
            }
        }
    }

    @Test
    fun splitPlayerExpandsAndReturnsWithoutRotatingOrReplacingPlayback() {
        checkSplitPlayerFullscreenResize(useTexture = true, resizeWindowAfterEntering = false)
    }

    @Test
    fun nativeSurfaceUsesLandscapeViewportWhenTheWindowRotatesAfterFullscreenEntry() {
        checkSplitPlayerFullscreenResize(useTexture = false, resizeWindowAfterEntering = true)
    }

    @Test
    fun verticalDetailExpandsAndReturnsRepeatedlyWhilePausedAndPlaying() {
        checkSplitPlayerFullscreenResize(useTexture = false, resizeWindowAfterEntering = false, portrait = true)
    }

    private fun checkSplitPlayerFullscreenResize(
        useTexture: Boolean,
        resizeWindowAfterEntering: Boolean,
        portrait: Boolean = false,
    ) {
        val uri = if (portrait) "asset:///player_portrait.mp4" else "asset:///player_parity.mp4"
        val fullscreen = mutableStateOf(false)
        val pager = mutableStateOf(false)
        var pagerViewport = IntSize.Zero
        val landscapeWindow = mutableStateOf(false)
        val frames = AtomicLong()
        lateinit var player: ExoPlayer
        lateinit var state: VideoPlayerState
        var viewport = IntSize.Zero
        val originalRatio = runBlocking {
            SettingsManager.getFullscreenAspectRatio(rule.activity).first().also {
                SettingsManager.setFullscreenAspectRatio(rule.activity, FullscreenAspectRatio.FIT)
            }
        }
        rule.runOnUiThread {
            player = ExoPlayer.Builder(rule.activity).build().apply {
                repeatMode = Player.REPEAT_MODE_ONE
                setVideoFrameMetadataListener { _, _, _, _ -> frames.incrementAndGet() }
            }
            state = VideoPlayerState(rule.activity, player, rule.activity.lifecycleScope)
            state.attachPlayerListeners()
            player.setMediaItem(MediaItem.fromUri(uri))
            player.prepare()
            player.play()
        }
        try {
            rule.setContent {
                CompositionLocalProvider(LocalAppThemeConfig provides AppThemeConfig(liquidGlassEnabled = false)) {
                    MaterialTheme {
                        MiuixTheme {
                            NavDisplay(remember { navBackStackOf(LocalVideo) }) {
                                entry<LocalVideo> {
                                    val content = remember {
                                        movableContentOf<Boolean> { expanded ->
                                            VideoPlayerSection(
                                                state = VideoPlayerSectionState(
                                                    playerState = state,
                                                    uiState = VideoPlaybackUiState.Success(
                                                        ViewInfo(bvid = "local-fixture", cid = 1, title = "Local viewport resize"),
                                                        playUrl = uri,
                                                    ),
                                                    bvid = "local-fixture",
                                                    isFullscreen = expanded,
                                                    isVerticalVideo = portrait,
                                                    isPortraitFullscreen = pager.value,
                                                    followStatusKnown = false,
                                                    isFollowSubmitting = false,
                                                    likeStatusKnown = false,
                                                    isTripleSubmitting = false,
                                                    useTextureSurfaceForNavigation = useTexture,
                                                    allowLivePlayerSharedElement = false,
                                                    danmakuHostActive = false,
                                                ),
                                                actions = VideoPlayerSectionActions(
                                                    playbackEnds = remember { MutableSharedFlow() },
                                                    onToggleFullscreen = { fullscreen.value = !fullscreen.value },
                                                    onQualityChange = {}, onBack = {}, onFollow = {},
                                                ),
                                                modifier = Modifier.fillMaxSize().onSizeChanged { viewport = it },
                                            )
                                        }
                                    }
                                    BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black)) {
                                        val windowModifier = if (portrait) {
                                            val width = minOf(maxWidth, maxHeight * 0.45f)
                                            Modifier.size(width, width / 0.45f)
                                        } else if (resizeWindowAfterEntering) {
                                            val unit = minOf(maxWidth, maxHeight) / 5
                                            if (landscapeWindow.value) Modifier.size(unit * 5, unit * 3)
                                            else Modifier.size(unit * 3, unit * 5)
                                        } else Modifier.fillMaxSize()
                                        Box(windowModifier) {
                                            if (fullscreen.value) content(true)
                                            else if (portrait) {
                                                Box(Modifier.fillMaxWidth().fillMaxHeight(0.65f)) { content(false) }
                                                if (pager.value) {
                                                    PortraitOutput(player, Modifier.fillMaxSize().onSizeChanged { pagerViewport = it })
                                                }
                                            } else Row(Modifier.fillMaxSize()) {
                                                Box(Modifier.weight(0.7f).aspectRatio(16f / 9f)) { content(false) }
                                                Box(Modifier.weight(0.3f).fillMaxHeight())
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            rule.waitUntil(20_000) { frames.get() > 2 }
            var inline = IntSize.Zero
            var original: PlayerView? = null
            var pausedPosition = 0L
            rule.runOnIdle {
                inline = viewport
                original = playerView()
                if (portrait) {
                    player.pause()
                    pausedPosition = player.currentPosition
                    assertTrue(original?.videoSurfaceView is SurfaceView)
                }
            }
            repeat(if (portrait) 7 else 2) { pass ->
                val paused = portrait && pass < 2
                val openPager = portrait && (pass == 3 || pass == 5)
                val before = frames.get()
                rule.runOnIdle {
                    if (openPager) pager.value = true else fullscreen.value = true
                }
                if (resizeWindowAfterEntering) {
                    rule.runOnIdle {
                        assertTrue("Fullscreen first lays out in the portrait window", viewport.width < viewport.height)
                        landscapeWindow.value = true
                    }
                }
                rule.waitForIdle()
                if (!paused) rule.waitUntil(10_000) { frames.get() > before + 2 }
                if (portrait) assertPortraitFrameCoverage()
                rule.runOnIdle {
                    val view = playerView()
                    val expandedSize = if (openPager) pagerViewport else viewport
                    if (openPager) assertNotSame(original, view)
                    else assertSame("Fullscreen must retain the native playback view", original, view)
                    assertSame(player, view.player)
                    if (portrait) {
                        assertEquals(!paused, player.playWhenReady)
                        if (paused) assertEquals(pausedPosition, player.currentPosition)
                        assertTrue(expandedSize.height > inline.height)
                    } else {
                        assertTrue("Fullscreen must expand horizontally", expandedSize.width > inline.width)
                    }
                    assertEquals(expandedSize.width, view.width)
                    assertEquals(expandedSize.height, view.height)
                    val surface = requireNotNull(view.videoSurfaceView)
                    if (resizeWindowAfterEntering) {
                        assertTrue("The landscape case must exercise the native SurfaceView", surface is SurfaceView)
                        assertTrue("Fullscreen must relayout after rotation", expandedSize.width > expandedSize.height)
                    }
                    val ratio = if (portrait) 9f / 16f else 16f / 9f
                    val expectedWidth = minOf(expandedSize.width, (expandedSize.height * ratio).toInt())
                    val expectedHeight = minOf(expandedSize.height, (expandedSize.width / ratio).toInt())
                    assertEquals("Video must fill the available FIT width", expectedWidth.toFloat(), surface.width.toFloat(), 2f)
                    assertEquals("Video must retain its aspect ratio", expectedHeight.toFloat(), surface.height.toFloat(), 2f)
                    val location = IntArray(2)
                    val parentLocation = IntArray(2)
                    surface.getLocationInWindow(location)
                    view.getLocationInWindow(parentLocation)
                    assertEquals("Video must be centered, not stuck at the inline origin",
                        (expandedSize.height - surface.height) / 2f,
                        (location[1] - parentLocation[1]).toFloat(), 2f)
                }
                if (portrait && pass == 1) {
                    val pausedFrames = frames.get()
                    rule.runOnIdle { player.play() }
                    rule.waitUntil(10_000) { frames.get() > pausedFrames + 2 }
                    rule.runOnIdle {
                        val surface = playerView().videoSurfaceView as SurfaceView
                        assertEquals(surface.width, surface.holder.surfaceFrame.width())
                        assertEquals(surface.height, surface.holder.surfaceFrame.height())
                    }
                }
                val beforeReturn = frames.get()
                rule.runOnIdle {
                    pager.value = false
                    fullscreen.value = false
                    landscapeWindow.value = false
                }
                rule.waitForIdle()
                if (portrait && pass >= 1) rule.waitUntil(10_000) { frames.get() > beforeReturn + 2 }
                rule.runOnIdle {
                    assertEquals(inline, viewport)
                    assertSame(original, playerView())
                    assertSame(player, playerView().player)
                    val surface = requireNotNull(playerView().videoSurfaceView)
                    if (portrait) {
                        assertEquals(inline.height, surface.height)
                        assertEquals(inline.height * 9f / 16f, surface.width.toFloat(), 2f)
                        assertEquals(pass >= 1, player.playWhenReady)
                    } else assertEquals(inline.width, surface.width)
                }
            }
        } finally {
            rule.activityRule.scenario.close()
            rule.runOnUiThread { state.release(); player.release() }
            runBlocking {
                SettingsManager.setFullscreenAspectRatio(
                    androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext,
                    originalRatio,
                )
            }
        }
    }

    @Composable
    private fun PortraitOutput(player: ExoPlayer, modifier: Modifier) {
        val session = remember(player) {
            PortraitVideoEnhancementSession(player, emptySet()).also { it.videoSize = player.videoSize }
        }
        PortraitVideoViewportContainer(
            currentVideoAspect = 9f / 16f,
            modifier = modifier.background(Color.Black),
            aspectRatio = VideoAspectRatio.FIT,
            videoWidth = session.videoSize.width,
            videoHeight = session.videoSize.height,
        ) {
            PortraitVideoEnhancementSurface(
                session = session,
                preferTexture = false,
                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT,
                keepScreenOn = false,
                flippedHorizontal = false,
                flippedVertical = false,
                onPlayerViewChanged = {},
                contentAspectRatio = 9f / 16f,
                modifier = Modifier.fillMaxSize(),
            )
        }
        LaunchedEffect(session.nativeView) {
            session.nativeView?.let { rebindPlayerSurfaceIfNeeded(it, player) }
        }
    }

    // Window PixelCopy omits the video Surface. Check the composed display beyond both old edges.
    private fun assertPortraitFrameCoverage() {
        val bounds = rule.runOnIdle {
            val surface = playerView().videoSurfaceView as SurfaceView
            val xy = IntArray(2)
            surface.getLocationOnScreen(xy)
            Rect(xy[0], xy[1], xy[0] + surface.width, xy[1] + surface.height)
        }
        val image = requireNotNull(InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot())
        try {
            // The fixture is a solid color. Avoid the center controls and the right-hand action rail.
            for ((x, y) in listOf(30 to 35, 90 to 35, 30 to 84)) {
                val pixel = image.getPixel(
                    bounds.left + bounds.width() * x / 100,
                    bounds.top + bounds.height() * y / 100,
                )
                assertTrue("Missing video at $x,$y", android.graphics.Color.red(pixel) +
                    android.graphics.Color.green(pixel) + android.graphics.Color.blue(pixel) > 60)
            }
        } finally {
            image.recycle()
        }
    }

    private fun playerView(): PlayerView = requireNotNull(findPlayerView(rule.activity.window.decorView))

    private fun findPlayerView(view: View): PlayerView? {
        if (view is PlayerView && view.player != null) return view
        if (view is ViewGroup) for (index in 0 until view.childCount) {
            findPlayerView(view.getChildAt(index))?.let { return it }
        }
        return null
    }
}
