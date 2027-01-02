package com.android.purebilibili.feature.video.ui.section

import com.android.purebilibili.feature.video.playback.next.PlaybackSwitchKind
import com.android.purebilibili.feature.video.playback.next.PlaybackSwitch
import com.android.purebilibili.feature.video.screen.resolvePlayerOutputTarget
import com.android.purebilibili.feature.video.playback.next.PiliPlaybackOrder

import com.android.purebilibili.core.theme.AppUiStyle
import com.android.purebilibili.core.ui.motion.AppMotionEasing
import com.android.purebilibili.data.model.response.Page
import com.android.purebilibili.data.model.response.UgcEpisode
import com.android.purebilibili.data.model.response.UgcSeason
import com.android.purebilibili.data.model.response.UgcSection
import com.android.purebilibili.data.model.response.ViewInfo
import com.android.purebilibili.feature.video.player.PlaylistItem
import com.android.purebilibili.feature.video.viewmodel.VideoPlaybackUiState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class PlayerMediaSwitchMotionTest {

    private fun PlayerMediaSwitchTimeline.show(
        snapshot: PlayerMediaOrderSnapshot?,
        landscape: Boolean = true,
        enabled: Boolean = true,
    ) = observe(snapshot, landscape, fullscreen = true, portraitFullscreen = false, enabled = enabled)

    @Test
    fun `autoplay keeps new media through loading and cid resolution with a stale presentation`() {
        val a = PlayerMediaOrderSnapshot("A:11", "A", 11L)
        val advance = PlaybackSwitch("B", 0L, PlaybackSwitchKind.Forward, "cover-B")
        val target = resolvePlayerOutputTarget("A", 11L, advance, selection = null)
        assertEquals("cover-B", target.cover)
        val loading = buildVideoMediaOrderSnapshot(
            target.bvid, target.cid, VideoPlaybackUiState.Loading.Initial, null,
            false, emptyList(), -1, target.kind,
        )
        val loaded = buildVideoMediaOrderSnapshot(
            target.bvid, target.cid, VideoPlaybackUiState.Success(ViewInfo(bvid = "B", cid = 22L), "url"),
            null, false, emptyList(), -1, target.kind,
        )
        val pending = PlayerMediaSwitchTimeline().show(a).show(loading)
        val run = assertNotNull(pending.motion)
        assertEquals(PlayerMediaSwitchDirection.FromRight, run.direction)
        assertFalse(run.canStart(frameReady = false))
        val confirmed = pending.show(loaded)
        assertTrue(confirmed.motion === run)
        assertTrue(run.canStart(frameReady = true))
        assertEquals("B:22", confirmed.last?.mediaKey)
        assertEquals(null, confirmed.copy(motion = null).show(loaded).motion)
    }

    @Test
    fun `collection captures backward direction before loading drops the season`() {
        val season = UgcSeason(
            id = 54321L,
            sections = listOf(UgcSection(episodes = listOf(
                UgcEpisode(bvid = "A", cid = 11L), UgcEpisode(bvid = "B", cid = 22L),
            ))),
        )
        val info = ViewInfo(bvid = "B", cid = 22L, ugc_season = season)
        val click = PlaybackSwitch("A", 11L, resolveCollectionSwitchKind(info, "A", 11L))
        val target = resolvePlayerOutputTarget("A", 11L, null, click)
        val loading = buildVideoMediaOrderSnapshot(
            target.bvid, target.cid, VideoPlaybackUiState.Loading.Initial, null,
            false, emptyList(), -1, target.kind,
        )
        val source = PlayerMediaSwitchTimeline(PlayerMediaOrderSnapshot("B:22", "B", 22L))
        assertEquals(PlayerMediaSwitchDirection.FromLeft, source.show(loading).motion?.direction)
        assertEquals(PlayerMediaSwitchDirection.FromTop, source.show(loading, landscape = false).motion?.direction)
        assertEquals(null, resolvePlayerOutputTarget("A", 33L, null, click).kind)
        PiliPlaybackOrder.setReversed(season.id, "B", true)
        try {
            assertEquals(PlaybackSwitchKind.Forward, resolveCollectionSwitchKind(info, "A", 11L))
        } finally {
            PiliPlaybackOrder.setReversed(season.id, "B", false)
        }
    }

    @Test
    fun `gesture commits consume the transition and button direction wins at a loop boundary`() {
        val p1 = PlayerMediaOrderSnapshot("A:11", "A", 11L, pageIndex = 0)
        val p2 = PlayerMediaOrderSnapshot("A:22", "A", 22L, pageIndex = 1)
        val swiped = PlayerMediaSwitchTimeline().show(p1).show(p2.copy(kind = PlaybackSwitchKind.Gesture))
        assertEquals(null, swiped.motion)
        assertEquals(null, swiped.show(p2).motion)
        assertEquals(PlayerMediaSwitchDirection.FromRight,
            swiped.show(p1.copy(kind = PlaybackSwitchKind.Forward)).motion?.direction)
        assertEquals(PlayerMediaSwitchDirection.FromBottom,
            swiped.show(p1.copy(reversePages = true), landscape = false).motion?.direction)
        assertEquals(PlayerMediaSwitchDirection.FromTop,
            swiped.show(p1.copy(kind = PlaybackSwitchKind.FromTop)).motion?.direction)
    }

    @Test
    fun `external playlist takes precedence over a conflicting season order`() {
        val a = PlayerMediaOrderSnapshot("A:1", "A", 1L, seasonKey = "s", seasonIndex = 1, playlistIndex = 0)
        val b = PlayerMediaOrderSnapshot("B:2", "B", 2L, seasonKey = "s", seasonIndex = 0, playlistIndex = 1)
        assertEquals(PlayerMediaSwitchDirection.FromRight, PlayerMediaSwitchTimeline(a).show(b).motion?.direction)
        assertEquals(PlayerMediaSwitchDirection.FromLeft, PlayerMediaSwitchTimeline(b).show(a).motion?.direction)
    }

    @Test
    fun `rapid bangumi changes isolate late covers and pip cancels a pending transition`() {
        val ep1 = buildBangumiMediaOrderSnapshot(1L, 10L, 100L, 0)
        val ep2 = buildBangumiMediaOrderSnapshot(1L, 20L, 200L, 1)
        val pending = PlayerMediaSwitchTimeline().show(ep1).show(ep2)
        val reversed = pending.show(ep1)
        val latest = assertNotNull(reversed.motion)
        assertEquals(PlayerMediaSwitchDirection.FromLeft, latest.direction)
        assertNotNull(pending.motion).onCoverReady()
        assertFalse(latest.canStart(frameReady = false))
        latest.onCoverReady()
        assertTrue(latest.canStart(frameReady = false))
        val pip = reversed.show(ep2, enabled = false)
        assertEquals(null, pip.motion)
        assertEquals(null, pip.show(ep2).motion)
    }


    @Test
    fun `axis auto-detects vertical for portrait and portrait fullscreen and horizontal for landscape`() {
        assertEquals(
            PlayerMediaSwitchAxis.Vertical,
            resolvePlayerMediaSwitchAxis(
                isLandscapeWindow = false,
                isFullscreen = false,
                isPortraitFullscreen = false,
            ),
        )
        assertEquals(
            PlayerMediaSwitchAxis.Vertical,
            resolvePlayerMediaSwitchAxis(
                isLandscapeWindow = false,
                isFullscreen = true,
                isPortraitFullscreen = true,
            ),
        )
        assertEquals(
            PlayerMediaSwitchAxis.Horizontal,
            resolvePlayerMediaSwitchAxis(
                isLandscapeWindow = true,
                isFullscreen = true,
                isPortraitFullscreen = false,
            ),
        )
        assertEquals(
            PlayerMediaSwitchAxis.Horizontal,
            resolvePlayerMediaSwitchAxis(
                isLandscapeWindow = true,
                isFullscreen = false,
                isPortraitFullscreen = false,
            ),
        )
    }

    @Test
    fun `direction resolves all four directions from layout orientation and episode order`() {
        val ep1 = buildBangumiMediaOrderSnapshot(seasonId = 100L, epId = 1001L, cid = 5001L, currentPageIndex = 0)
        val ep2 = buildBangumiMediaOrderSnapshot(seasonId = 100L, epId = 1002L, cid = 5002L, currentPageIndex = 1)

        // 横屏：下一集从右进，上一集从左进
        assertEquals(
            PlayerMediaSwitchDirection.FromRight,
            resolvePlayerMediaSwitchDirection(
                previous = ep1,
                current = ep2,
                isLandscapeWindow = true,
                isFullscreen = true,
                isPortraitFullscreen = false,
                isInPipMode = false,
            ),
        )
        assertEquals(
            PlayerMediaSwitchDirection.FromLeft,
            resolvePlayerMediaSwitchDirection(
                previous = ep2,
                current = ep1,
                isLandscapeWindow = true,
                isFullscreen = true,
                isPortraitFullscreen = false,
                isInPipMode = false,
            ),
        )

        // 竖屏：下一集从下进，上一集从上进
        assertEquals(
            PlayerMediaSwitchDirection.FromBottom,
            resolvePlayerMediaSwitchDirection(
                previous = ep1,
                current = ep2,
                isLandscapeWindow = false,
                isFullscreen = false,
                isPortraitFullscreen = false,
                isInPipMode = false,
            ),
        )
        assertEquals(
            PlayerMediaSwitchDirection.FromTop,
            resolvePlayerMediaSwitchDirection(
                previous = ep2,
                current = ep1,
                isLandscapeWindow = false,
                isFullscreen = false,
                isPortraitFullscreen = false,
                isInPipMode = false,
            ),
        )
    }

    @Test
    fun `initial load same media initial cid resolution and pip do not trigger switch animation`() {
        val initialNoCid = PlayerMediaOrderSnapshot(mediaKey = "BV1xx:0", primaryId = "BV1xx", cid = 0L)
        val resolvedCid = PlayerMediaOrderSnapshot(mediaKey = "BV1xx:9001", primaryId = "BV1xx", cid = 9001L)
        val nextPage = PlayerMediaOrderSnapshot(mediaKey = "BV1xx:9002", primaryId = "BV1xx", cid = 9002L, pageIndex = 1)

        assertFalse(isPlayerMediaSwitchTransition(previous = null, current = resolvedCid))
        assertFalse(isPlayerMediaSwitchTransition(previous = resolvedCid, current = resolvedCid))
        assertFalse(isPlayerMediaSwitchTransition(previous = initialNoCid, current = resolvedCid))
        assertFalse(isPlayerMediaSwitchTransition(previous = resolvedCid, current = initialNoCid))
        assertTrue(shouldRetainPreviousSnapshotOnTransientCidReset(previous = resolvedCid, current = initialNoCid))
        assertFalse(shouldRetainPreviousSnapshotOnTransientCidReset(previous = resolvedCid, current = nextPage))
        assertTrue(isPlayerMediaSwitchTransition(previous = resolvedCid, current = nextPage))

        assertEquals(
            PlayerMediaSwitchDirection.None,
            resolvePlayerMediaSwitchDirection(
                previous = resolvedCid,
                current = nextPage,
                isLandscapeWindow = true,
                isFullscreen = true,
                isPortraitFullscreen = false,
                isInPipMode = true,
            ),
        )
    }

    @Test
    fun `video snapshot tracks pages ugc season and external playlist order`() {
        val season = UgcSeason(
            id = 42L,
            sections = listOf(
                UgcSection(
                    episodes = listOf(
                        UgcEpisode(bvid = "BV1A", cid = 11L),
                        UgcEpisode(bvid = "BV1B", cid = 22L),
                    ),
                ),
            ),
        )
        val viewInfo = ViewInfo(
            bvid = "BV1A",
            cid = 11L,
            pages = listOf(
                Page(cid = 11L, page = 1, part = "P1"),
                Page(cid = 12L, page = 2, part = "P2"),
            ),
            ugc_season = season,
        )
        val uiState = VideoPlaybackUiState.Success(info = viewInfo, playUrl = "https://example.com/v.mp4")
        val playlist = listOf(
            PlaylistItem(bvid = "BV1A", title = "A", cover = "", owner = "", cid = 11L),
            PlaylistItem(bvid = "BV1C", title = "C", cover = "", owner = "", cid = 33L),
        )

        val p1 = buildVideoMediaOrderSnapshot("BV1A", 11L, uiState, season, true, playlist, 0)
        val p2UiState = VideoPlaybackUiState.Success(
            info = viewInfo.copy(cid = 12L),
            playUrl = "https://example.com/v2.mp4",
        )
        // 即使路由传入的 requestCid 仍停留在初始 P1(11L)，切分 P 后应优先读取 successInfo.cid(12L)
        val p2 = buildVideoMediaOrderSnapshot("BV1A", 11L, p2UiState, season, true, playlist, 0)
        val seasonEp2 = buildVideoMediaOrderSnapshot("BV1B", 22L, VideoPlaybackUiState.Loading(), season, false, emptyList(), -1)
        val playlistEp2 = buildVideoMediaOrderSnapshot("BV1C", 33L, VideoPlaybackUiState.Loading(), null, true, playlist, 1)

        assertNotNull(p1)
        assertNotNull(p2)
        assertNotNull(seasonEp2)
        assertNotNull(playlistEp2)

        assertEquals(0, p1.pageIndex)
        assertEquals(1, p2.pageIndex)
        assertEquals(1, resolvePlayerMediaSwitchStepSign(p1, p2))
        assertEquals(-1, resolvePlayerMediaSwitchStepSign(p2, p1))

        assertEquals(0, p1.seasonIndex)
        assertEquals(1, seasonEp2.seasonIndex)
        assertEquals(1, resolvePlayerMediaSwitchStepSign(p1, seasonEp2))
        assertEquals(-1, resolvePlayerMediaSwitchStepSign(seasonEp2, p1))

        assertEquals(0, p1.playlistIndex)
        assertEquals(1, playlistEp2.playlistIndex)
        assertEquals(1, resolvePlayerMediaSwitchStepSign(p1, playlistEp2))
        assertEquals(-1, resolvePlayerMediaSwitchStepSign(playlistEp2, p1))
    }

    @Test
    fun `layer frame respects direction reduced motion and surface transform capability`() {
        val fromRight = resolvePlayerMediaSwitchLayerFrame(
            direction = PlayerMediaSwitchDirection.FromRight,
            progress = 0f,
            widthPx = 1000f,
            heightPx = 500f,
            reducedMotion = false,
            surfaceTransformSupported = true,
        )
        assertTrue(fromRight.translationXPx > 0f)
        assertEquals(0f, fromRight.translationYPx)
        assertEquals(PLAYER_MEDIA_SWITCH_START_SCALE, fromRight.scale)
        assertEquals(PLAYER_MEDIA_SWITCH_START_ALPHA, fromRight.alpha)

        val fromLeft = resolvePlayerMediaSwitchLayerFrame(
            direction = PlayerMediaSwitchDirection.FromLeft,
            progress = 0f,
            widthPx = 1000f,
            heightPx = 500f,
            reducedMotion = false,
            surfaceTransformSupported = true,
        )
        assertTrue(fromLeft.translationXPx < 0f)
        assertEquals(0f, fromLeft.translationYPx)

        val fromBottom = resolvePlayerMediaSwitchLayerFrame(
            direction = PlayerMediaSwitchDirection.FromBottom,
            progress = 0f,
            widthPx = 1000f,
            heightPx = 500f,
            reducedMotion = false,
            surfaceTransformSupported = true,
        )
        assertEquals(0f, fromBottom.translationXPx)
        assertTrue(fromBottom.translationYPx > 0f)

        val fromTop = resolvePlayerMediaSwitchLayerFrame(
            direction = PlayerMediaSwitchDirection.FromTop,
            progress = 0f,
            widthPx = 1000f,
            heightPx = 500f,
            reducedMotion = false,
            surfaceTransformSupported = true,
        )
        assertEquals(0f, fromTop.translationXPx)
        assertTrue(fromTop.translationYPx < 0f)

        val reduced = resolvePlayerMediaSwitchLayerFrame(
            direction = PlayerMediaSwitchDirection.FromRight,
            progress = 0f,
            widthPx = 1000f,
            heightPx = 500f,
            reducedMotion = true,
            surfaceTransformSupported = true,
        )
        assertEquals(0f, reduced.translationXPx)
        assertEquals(0f, reduced.translationYPx)
        assertEquals(1f, reduced.scale)
        assertTrue(reduced.alpha in 0.8f..0.85f)

        // HDR SurfaceView / Anime4K 不做 Surface 位移缩放，避免挖洞错位
        val unsupported = resolvePlayerMediaSwitchLayerFrame(
            direction = PlayerMediaSwitchDirection.FromRight,
            progress = 0f,
            widthPx = 1000f,
            heightPx = 500f,
            reducedMotion = false,
            surfaceTransformSupported = false,
        )
        assertEquals(PlayerMediaSwitchLayerFrame.Identity, unsupported)

        val settled = resolvePlayerMediaSwitchLayerFrame(
            direction = PlayerMediaSwitchDirection.FromRight,
            progress = 1f,
            widthPx = 1000f,
            heightPx = 500f,
            reducedMotion = false,
            surfaceTransformSupported = true,
        )
        assertEquals(PlayerMediaSwitchLayerFrame.Identity, settled)
    }

    @Test
    fun `vertical drawer item direction maps above to FromTop below to FromBottom and absent current to FromRight`() {
        assertEquals(
            PlayerMediaSwitchDirection.FromTop,
            resolveVerticalDrawerItemSwitchDirection(targetIndex = 0, currentIndex = 1),
        )
        assertEquals(
            PlayerMediaSwitchDirection.FromBottom,
            resolveVerticalDrawerItemSwitchDirection(targetIndex = 2, currentIndex = 1),
        )
        assertEquals(
            PlayerMediaSwitchDirection.FromRight,
            resolveVerticalDrawerItemSwitchDirection(targetIndex = 0, currentIndex = -1),
        )
        assertEquals(
            PlayerMediaSwitchDirection.FromTop,
            resolvePlayerMediaSwitchDirectionFromWireValue(PlayerMediaSwitchDirection.FromTop.wireValue),
        )
        assertEquals(
            PlayerMediaSwitchDirection.FromBottom,
            resolvePlayerMediaSwitchDirectionFromWireValue(PlayerMediaSwitchDirection.FromBottom.wireValue),
        )
        assertEquals(
            PlayerMediaSwitchDirection.FromLeft,
            resolvePlayerMediaSwitchDirectionFromWireValue(PlayerMediaSwitchDirection.FromLeft.wireValue),
        )
        assertEquals(
            PlayerMediaSwitchDirection.FromRight,
            resolvePlayerMediaSwitchDirectionFromWireValue("unknown"),
        )
        assertEquals(
            PlayerMediaSwitchDirection.None,
            resolvePlayerMediaSwitchDirectionFromWireValue(
                com.android.purebilibili.feature.video.screen.VIDEO_SWITCH_GESTURE,
            ),
        )
    }

    @Test
    fun `pending motion stays visually inactive until cover or frame is ready`() {
        val a = PlayerMediaOrderSnapshot("A:11", "A", 11L, coverUrl = "https://img/a.jpg")
        val b = PlayerMediaOrderSnapshot("B:22", "B", 22L, coverUrl = "https://img/b.jpg")
        val pending = PlayerMediaSwitchTimeline().show(a).show(b)
        val motion = assertNotNull(pending.motion)

        assertFalse(motion.isVisualActive(frameReady = false))
        assertTrue(motion.isVisualActive(frameReady = true))
        motion.onCoverReady()
        assertTrue(motion.isVisualActive(frameReady = false))
        motion.markStarted()
        assertTrue(motion.isVisualActive(frameReady = false))
    }

    @Test
    fun `unchanged cover waits for video frame on texture surface but allows cover fallback on SurfaceView`() {
        val ep1 = buildBangumiMediaOrderSnapshot(1L, 10L, 100L, 0, coverUrl = "https://img/season.jpg")
        val ep2 = buildBangumiMediaOrderSnapshot(1L, 20L, 200L, 1, coverUrl = "https://img/season.jpg")

        val textureTimeline = PlayerMediaSwitchTimeline()
            .observe(ep1, landscape = true, fullscreen = true, portraitFullscreen = false, enabled = true, preferVideoFrameWhenCoverUnchanged = true)
            .observe(ep2, landscape = true, fullscreen = true, portraitFullscreen = false, enabled = true, preferVideoFrameWhenCoverUnchanged = true)
        val textureMotion = assertNotNull(textureTimeline.motion)
        textureMotion.onCoverReady()
        assertFalse(textureMotion.canStart(frameReady = false))
        assertFalse(textureMotion.isVisualActive(frameReady = false))
        assertTrue(textureMotion.canStart(frameReady = true))
        assertTrue(textureMotion.isVisualActive(frameReady = true))

        val surfaceTimeline = PlayerMediaSwitchTimeline()
            .observe(ep1, landscape = true, fullscreen = true, portraitFullscreen = false, enabled = true, preferVideoFrameWhenCoverUnchanged = false)
            .observe(ep2, landscape = true, fullscreen = true, portraitFullscreen = false, enabled = true, preferVideoFrameWhenCoverUnchanged = false)
        val surfaceMotion = assertNotNull(surfaceTimeline.motion)
        surfaceMotion.onCoverReady()
        assertTrue(surfaceMotion.canStart(frameReady = false))
    }

    @Test
    fun `reversed season fallback flips step sign when explicit kind is absent`() {
        val ep1 = PlayerMediaOrderSnapshot("A:1", "A", 1L, seasonKey = "ugc:99", seasonIndex = 0, reverseSeason = true)
        val ep2 = PlayerMediaOrderSnapshot("B:2", "B", 2L, seasonKey = "ugc:99", seasonIndex = 1, reverseSeason = true)

        assertEquals(-1, resolvePlayerMediaSwitchStepSign(ep1, ep2))
        assertEquals(1, resolvePlayerMediaSwitchStepSign(ep2, ep1))
    }

    @Test
    fun `alpha channel settles early travel clamps on wide screens and motion spec follows ui style`() {
        val mid = resolvePlayerMediaSwitchLayerFrame(
            direction = PlayerMediaSwitchDirection.FromRight,
            progress = 0.55f,
            widthPx = 3000f,
            heightPx = 1800f,
            reducedMotion = false,
            surfaceTransformSupported = true,
            maxTravelXPx = 120f,
            maxTravelYPx = 140f,
        )
        assertEquals(1f, mid.alpha)
        assertTrue(mid.translationXPx <= 120f * 0.45f + 0.01f)

        val start = resolvePlayerMediaSwitchLayerFrame(
            direction = PlayerMediaSwitchDirection.FromRight,
            progress = 0f,
            widthPx = 3000f,
            heightPx = 1800f,
            reducedMotion = false,
            surfaceTransformSupported = true,
            maxTravelXPx = 120f,
            maxTravelYPx = 140f,
        )
        assertEquals(120f, start.translationXPx)
        assertEquals(PLAYER_MEDIA_SWITCH_START_ALPHA, start.alpha)

        assertEquals(AppMotionEasing.Continuity, resolvePlayerMediaSwitchEasing(AppUiStyle.MIUIX))
        assertEquals(AppMotionEasing.Md3EmphasizedDecelerate, resolvePlayerMediaSwitchEasing(AppUiStyle.MATERIAL3))
        assertEquals(PLAYER_MEDIA_SWITCH_MIUIX_DURATION_MS, resolvePlayerMediaSwitchDurationMillis(AppUiStyle.MIUIX, reducedMotion = false))
        assertEquals(PLAYER_MEDIA_SWITCH_MD3_DURATION_MS, resolvePlayerMediaSwitchDurationMillis(AppUiStyle.MATERIAL3, reducedMotion = false))
        assertEquals(PLAYER_MEDIA_SWITCH_REDUCED_MOTION_DURATION_MS, resolvePlayerMediaSwitchDurationMillis(AppUiStyle.MATERIAL3, reducedMotion = true))
    }
}
