package com.android.purebilibili.feature.live

import android.content.res.Configuration
import android.view.Surface
import com.android.purebilibili.core.util.AppDisplayContextInput
import com.android.purebilibili.core.util.resolveAppDisplayContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LiveRoomLayoutPolicyTest {
    @Test
    fun `landscape fullscreen keeps inline portrait layout until rotation arrives`() {
        val mode = resolveLiveRequestedOrientationMode(isTabletDevice = false, isFullscreen = true)
        val pending = shouldPresentLiveFullscreen(true, isLandscape = false, orientationMode = mode)
        assertFalse(pending)
        assertEquals(
            LiveRoomLayoutMode.PortraitPanel,
            resolveLiveRoomLayoutMode(false, false, pending, false),
        )
        val rotated = shouldPresentLiveFullscreen(true, isLandscape = true, orientationMode = mode)
        assertTrue(rotated)
        assertEquals(
            LiveRoomLayoutMode.LandscapeOverlay,
            resolveLiveRoomLayoutMode(true, false, rotated, false),
        )
    }

    @Test
    fun `portrait frames cannot redirect an established landscape fullscreen`() {
        val portraitWhileFullscreen = shouldPresentLiveAsPortrait(
            isPortraitStream = true,
            fullscreenRequested = true,
            retainLandscapeFullscreen = true,
        )
        assertEquals(
            LiveRequestedOrientationMode.SensorLandscape,
            resolveLiveRequestedOrientationMode(false, true, isPortraitLive = portraitWhileFullscreen),
        )
        assertEquals(
            LiveRoomLayoutMode.LandscapeOverlay,
            resolveLiveRoomLayoutMode(true, false, true, portraitWhileFullscreen),
        )
        assertTrue(
            shouldPresentLiveAsPortrait(
                isPortraitStream = true,
                fullscreenRequested = false,
                retainLandscapeFullscreen = false,
            )
        )
        assertTrue(
            shouldPresentLiveAsPortrait(
                isPortraitStream = true,
                fullscreenRequested = true,
                retainLandscapeFullscreen = false,
            )
        )
    }

    @Test
    fun `pending fullscreen ignores repeated enter swipe and back cancels late rotation`() {
        val requested = true
        assertFalse(shouldToggleLiveFullscreenForDrag(-20f, 2.5f, requested, reverse = false))
        assertTrue(shouldToggleLiveFullscreenForDrag(20f, 2.5f, requested, reverse = false))
        val cancelledMode = resolveLiveRequestedOrientationMode(isTabletDevice = false, isFullscreen = false)
        assertEquals(LiveRequestedOrientationMode.Portrait, cancelledMode)
        assertFalse(shouldPresentLiveFullscreen(false, isLandscape = true, orientationMode = cancelledMode))
    }

    @Test
    fun `portrait live and tablet fullscreen do not wait for landscape`() {
        val portraitMode = resolveLiveRequestedOrientationMode(false, true, isPortraitLive = true)
        assertTrue(shouldPresentLiveFullscreen(true, isLandscape = false, orientationMode = portraitMode))
        val tabletMode = resolveLiveRequestedOrientationMode(isTabletDevice = true, isFullscreen = true)
        assertEquals(LiveRequestedOrientationMode.SensorLandscape, tabletMode)
        assertTrue(
            shouldPresentLiveFullscreen(
                fullscreenRequested = true,
                isLandscape = false,
                orientationMode = tabletMode,
                waitForOrientationMatch = false,
            )
        )
    }

    @Test
    fun `phone system window requests fullscreen orientation and waits for matching bounds`() {
        val splitWindow = resolveAppDisplayContext(
            AppDisplayContextInput(
                currentWindowWidthDp = 390,
                currentWindowHeightDp = 440,
                maximumWindowWidthDp = 390,
                maximumWindowHeightDp = 844,
                configurationOrientation = Configuration.ORIENTATION_PORTRAIT,
                displayRotation = Surface.ROTATION_0,
                isInMultiWindowMode = true,
            ),
        )
        val mode = resolveLiveRequestedOrientationMode(splitWindow, isFullscreen = true)
        assertEquals(LiveRequestedOrientationMode.SensorLandscape, mode)
        assertFalse(shouldPresentLiveFullscreen(true, isLandscape = false, orientationMode = mode))
        assertTrue(shouldPresentLiveFullscreen(true, isLandscape = true, orientationMode = mode))
        assertEquals(
            LiveRequestedOrientationMode.SensorPortrait,
            resolveLiveRequestedOrientationMode(splitWindow, isFullscreen = true, isPortraitLive = true),
        )
        assertEquals(
            LiveRequestedOrientationMode.Portrait,
            resolveLiveRequestedOrientationMode(splitWindow, isFullscreen = false),
        )
    }

    @Test
    fun `actual video dimensions include pixel aspect ratio and ignore unknown sizes`() {
        assertEquals(true, resolveLiveVideoIsPortrait(1080, 1920))
        assertEquals(false, resolveLiveVideoIsPortrait(1920, 1080))
        assertEquals(false, resolveLiveVideoIsPortrait(1080, 1920, 2f))
        assertEquals(null, resolveLiveVideoIsPortrait(0, 1920))
        assertEquals(null, resolveLiveVideoIsPortrait(1080, 1920, Float.NaN))
    }

    @Test
    fun `phone fullscreen requests sensor landscape instead of following window tablet width`() {
        assertEquals(
            LiveRequestedOrientationMode.SensorLandscape,
            resolveLiveRequestedOrientationMode(
                isTabletDevice = false,
                isFullscreen = true,
            )
        )
        assertEquals(
            LiveRequestedOrientationMode.Portrait,
            resolveLiveRequestedOrientationMode(
                isTabletDevice = false,
                isFullscreen = false,
            )
        )
        assertEquals(
            LiveRequestedOrientationMode.SensorLandscape,
            resolveLiveRequestedOrientationMode(
                isTabletDevice = true,
                isFullscreen = true,
            )
        )
        assertEquals(
            LiveRequestedOrientationMode.Unspecified,
            resolveLiveRequestedOrientationMode(
                isTabletDevice = true,
                isFullscreen = true,
                isInMultiWindowMode = true,
            )
        )
        assertEquals(
            LiveRequestedOrientationMode.Unspecified,
            resolveLiveRequestedOrientationMode(
                isTabletDevice = true,
                isFullscreen = false,
            )
        )
    }

    @Test
    fun `landscape natural cover keeps live fullscreen inside the current window`() {
        assertEquals(
            LiveRequestedOrientationMode.Unspecified,
            resolveLiveRequestedOrientationMode(
                isTabletDevice = true,
                isFullscreen = true,
                isFoldableCoverWindow = true,
                usesInWindowFullscreen = true,
            )
        )
        assertEquals(
            LiveRequestedOrientationMode.Unspecified,
            resolveLiveRequestedOrientationMode(
                isTabletDevice = true,
                isFullscreen = false,
                isFoldableCoverWindow = true,
                usesInWindowFullscreen = true,
            )
        )
    }

    @Test
    fun `display context cover uses in-window live orientation`() {
        val cover = resolveAppDisplayContext(
            AppDisplayContextInput(
                currentWindowWidthDp = 616,
                currentWindowHeightDp = 421,
                maximumWindowWidthDp = 861,
                maximumWindowHeightDp = 609,
                configurationOrientation = Configuration.ORIENTATION_LANDSCAPE,
                displayRotation = Surface.ROTATION_0,
                displayModeWidthPx = 1848,
                displayModeHeightPx = 1264,
                hasHingeAngleSensor = true,
            )
        )
        assertEquals(
            LiveRequestedOrientationMode.Unspecified,
            resolveLiveRequestedOrientationMode(
                displayContext = cover,
                isFullscreen = true,
            )
        )
    }

    @Test
    fun `portrait natural cover retains phone-style live orientation requests`() {
        assertEquals(
            LiveRequestedOrientationMode.SensorLandscape,
            resolveLiveRequestedOrientationMode(
                isTabletDevice = true,
                isFullscreen = true,
                isFoldableCoverWindow = true,
                usesInWindowFullscreen = false,
            )
        )
    }


    @Test
    fun `window orientation determines nonfullscreen layout across device classes`() {
        listOf(false, true).forEach { tablet ->
            assertEquals(LiveRoomLayoutMode.PortraitPanel, resolveLiveRoomLayoutMode(false, tablet, false, false))
            assertEquals(LiveRoomLayoutMode.PortraitVerticalOverlay, resolveLiveRoomLayoutMode(false, tablet, false, true))
            assertEquals(LiveRoomLayoutMode.LandscapeSplit, resolveLiveRoomLayoutMode(true, tablet, false, false))
            assertEquals(LiveRoomLayoutMode.LandscapeSplit, resolveLiveRoomLayoutMode(true, tablet, false, true))
        }
    }

    @Test
    fun `fullscreen only keeps the video layout`() {
        assertEquals(LiveRoomLayoutMode.LandscapeOverlay, resolveLiveRoomLayoutMode(true, false, true, false))
        assertEquals(LiveRoomLayoutMode.PortraitVerticalOverlay, resolveLiveRoomLayoutMode(false, false, true, true))
        assertEquals(LiveRoomLayoutMode.LandscapeOverlay, resolveLiveRoomLayoutMode(false, true, true, false))
    }

    @Test
    fun `obstructing hinge keeps room interaction in its own pane`() {
        assertEquals(LiveRoomLayoutMode.LandscapeSplit, resolveLiveRoomLayoutMode(false, false, false, true, true))
        assertEquals(LiveRoomLayoutMode.LandscapeOverlay, resolveLiveRoomLayoutMode(false, false, true, true, true))
    }

    @Test
    fun `split width follows local aspect ratio and caps the interaction column`() {
        assertEquals(400, resolveLiveSplitChatPanelWidthDp(1200, screenHeightDp = 700))
        assertEquals(352, resolveLiveSplitChatPanelWidthDp(800, screenHeightDp = 350))
        assertEquals(240, resolveLiveSplitChatPanelWidthDp(800, screenHeightDp = 700))
        assertEquals(181, resolveLiveSplitChatPanelWidthDp(440, screenHeightDp = 240))
        assertTrue(resolveLiveSplitChatPanelWidthDp(1, screenHeightDp = 1) in 0..1)
    }

    @Test
    fun `player insets and chrome bar visibility match each room layout mode`() {
        assertFalse(shouldApplyLiveTopControlSystemInsets(LiveRoomLayoutMode.PortraitPanel, false))
        assertFalse(shouldApplyLiveTopControlSystemInsets(LiveRoomLayoutMode.LandscapeSplit, false))
        assertTrue(shouldApplyLiveTopControlSystemInsets(LiveRoomLayoutMode.PortraitVerticalOverlay, false))
        assertTrue(shouldApplyLiveTopControlSystemInsets(LiveRoomLayoutMode.LandscapeOverlay, true))

        assertFalse(shouldApplyLiveBottomControlSystemInsets(LiveRoomLayoutMode.PortraitPanel, false, false))
        assertFalse(shouldApplyLiveBottomControlSystemInsets(LiveRoomLayoutMode.LandscapeSplit, false, false))
        assertTrue(shouldApplyLiveBottomControlSystemInsets(LiveRoomLayoutMode.PortraitVerticalOverlay, false, true))
        assertTrue(shouldApplyLiveBottomControlSystemInsets(LiveRoomLayoutMode.LandscapeOverlay, true, false))

        assertTrue(shouldShowLivePlayerControlsTopBar(LiveRoomLayoutMode.PortraitPanel, false))
        assertTrue(shouldShowLivePlayerControlsTopBar(LiveRoomLayoutMode.LandscapeSplit, false))
        assertFalse(shouldShowLivePlayerControlsTopBar(LiveRoomLayoutMode.PortraitVerticalOverlay, false))
        assertTrue(shouldShowLivePlayerControlsTopBar(LiveRoomLayoutMode.PortraitVerticalOverlay, true))

        assertFalse(shouldShowLivePlayerBackInTopBar(LiveRoomLayoutMode.PortraitPanel, false))
        assertFalse(shouldShowLivePlayerBackInTopBar(LiveRoomLayoutMode.PortraitVerticalOverlay, false))
        assertTrue(shouldShowLivePlayerBackInTopBar(LiveRoomLayoutMode.LandscapeSplit, false))
        assertTrue(shouldShowLivePlayerBackInTopBar(LiveRoomLayoutMode.LandscapeOverlay, true))

        assertTrue(shouldPlaceLiveHeaderInSplitSidebar(LiveRoomLayoutMode.LandscapeSplit, false))
        assertFalse(shouldPlaceLiveHeaderInSplitSidebar(LiveRoomLayoutMode.LandscapeSplit, true))
        assertFalse(shouldPlaceLiveHeaderInSplitSidebar(LiveRoomLayoutMode.PortraitPanel, false))
        assertFalse(shouldPlaceLiveHeaderInSplitSidebar(LiveRoomLayoutMode.PortraitVerticalOverlay, false))

        assertEquals(LIVE_INPUT_HEIGHT_DP, resolveLiveControlsBottomPaddingDp(LiveRoomLayoutMode.PortraitVerticalOverlay, false))
        assertEquals(0, resolveLiveControlsBottomPaddingDp(LiveRoomLayoutMode.PortraitVerticalOverlay, true))
        assertEquals(0, resolveLiveControlsBottomPaddingDp(LiveRoomLayoutMode.PortraitPanel, false))
        assertEquals(0, resolveLiveControlsBottomPaddingDp(LiveRoomLayoutMode.LandscapeSplit, false))

        assertEquals(LIVE_VERTICAL_CHAT_IDLE_GAP_DP, resolveLiveVerticalChatBottomGapDp(controlsVisible = false))
        assertEquals(LIVE_VERTICAL_CHAT_CONTROLS_GAP_DP, resolveLiveVerticalChatBottomGapDp(controlsVisible = true))
    }

    @Test
    fun `portrait quality shortcut and landscape send bar scale with width and font size`() {
        assertTrue(shouldShowDirectLiveQualityAction(maxWidthDp = 360f, fontScale = 1f, isFullscreen = false))
        assertFalse(shouldShowDirectLiveQualityAction(maxWidthDp = 300f, fontScale = 1f, isFullscreen = false))
        assertFalse(shouldShowDirectLiveQualityAction(maxWidthDp = 360f, fontScale = 1.3f, isFullscreen = false))
        assertTrue(shouldShowDirectLiveQualityAction(maxWidthDp = 300f, fontScale = 1.3f, isFullscreen = true))

        assertTrue(shouldShowLandscapeSendDanmakuBar(maxWidthDp = 720f, fontScale = 1f, isFullscreen = true))
        assertFalse(shouldShowLandscapeSendDanmakuBar(maxWidthDp = 420f, fontScale = 1f, isFullscreen = true))
        assertFalse(shouldShowLandscapeSendDanmakuBar(maxWidthDp = 720f, fontScale = 1f, isFullscreen = false))
        assertFalse(shouldShowLandscapeSendDanmakuBar(maxWidthDp = 640f, fontScale = 1.3f, isFullscreen = true))
    }

    @Test
    fun `ambient rgb extraction ignores dark gray pixels and picks dominant chromatic bin`() {
        val neutralOnly = IntArray(16) { 0xFF202020.toInt() }
        assertEquals(null, extractLiveRoomAmbientRgb(neutralOnly))

        val pixels = IntArray(20) { idx ->
            when {
                idx < 8 -> 0xFF101010.toInt() // too dark
                idx < 12 -> 0xFFEEEEEE.toInt() // too bright/low chroma
                idx < 14 -> 0xFF33AA44.toInt() // minor green
                else -> 0xFFE85A88.toInt() // dominant pink
            }
        }
        val rgb = extractLiveRoomAmbientRgb(pixels)
        assertTrue(rgb != null)
        val r = (rgb ushr 16) and 0xFF
        val g = (rgb ushr 8) and 0xFF
        val b = rgb and 0xFF
        assertTrue(r > b && b > g)
    }

    @Test
    fun `room duration and count labels remain compact`() {
        val startedAt = 1_700_000_000L
        assertEquals("开播1小时30分钟", formatLiveDuration(startedAt, startedAt * 1000 + 90 * 60_000))
        assertEquals("1.2万", formatLiveViewerCount(12_300))
        assertEquals("-", formatLiveViewerCount(0))
    }

    @Test
    fun `header audience avatar count and quick chips adapt to layout and font scale`() {
        assertEquals(0, resolveLiveHeaderAudienceAvatarCount(widthDp = 420f, fontScale = 1f, inSplitSidebar = true))
        assertEquals(0, resolveLiveHeaderAudienceAvatarCount(widthDp = 320f, fontScale = 1f, inSplitSidebar = false))
        assertEquals(2, resolveLiveHeaderAudienceAvatarCount(widthDp = 360f, fontScale = 1f, inSplitSidebar = false))
        assertEquals(3, resolveLiveHeaderAudienceAvatarCount(widthDp = 412f, fontScale = 1f, inSplitSidebar = false))
        assertEquals(0, resolveLiveHeaderAudienceAvatarCount(widthDp = 412f, fontScale = 1.3f, inSplitSidebar = false))

        assertTrue(shouldShowLiveQuickChipsRow(LiveRoomLayoutMode.PortraitPanel, isFullscreen = false))
        assertTrue(shouldShowLiveQuickChipsRow(LiveRoomLayoutMode.PortraitVerticalOverlay, isFullscreen = false))
        assertFalse(shouldShowLiveQuickChipsRow(LiveRoomLayoutMode.PortraitVerticalOverlay, isFullscreen = true))
        assertFalse(shouldShowLiveQuickChipsRow(LiveRoomLayoutMode.LandscapeSplit, isFullscreen = false))
        assertFalse(shouldShowLiveQuickChipsRow(LiveRoomLayoutMode.LandscapeOverlay, isFullscreen = true))
    }

    @Test
    fun `floating interaction window alpha cycles cleanly and clamps bounds`() {
        assertEquals(0.76f, nextLiveInteractionWindowAlpha(0.95f))
        assertEquals(0.56f, nextLiveInteractionWindowAlpha(0.76f))
        assertEquals(0.38f, nextLiveInteractionWindowAlpha(0.56f))
        assertEquals(0.95f, nextLiveInteractionWindowAlpha(0.38f))
        assertEquals(0.95f, normalizeLiveInteractionWindowAlpha(Float.NaN))
        assertEquals(0.35f, normalizeLiveInteractionWindowAlpha(0.1f))
        assertEquals(1f, normalizeLiveInteractionWindowAlpha(2f))

        val (compactW, compactH) = resolveLiveInteractionWindowSizeDp(840f, 390f, collapsed = false, expandedSize = false)
        val (expandedW, expandedH) = resolveLiveInteractionWindowSizeDp(840f, 390f, collapsed = false, expandedSize = true)
        val (_, collapsedH) = resolveLiveInteractionWindowSizeDp(840f, 390f, collapsed = true, expandedSize = true)
        assertTrue(expandedW > compactW)
        assertTrue(expandedH > compactH)
        assertEquals(48f, collapsedH)
    }

    @Test
    fun `related live rooms filter excludes current room, invalid ids, and duplicates`() {
        val rooms = listOf(
            com.android.purebilibili.data.model.response.LiveRoom(roomid = 0L, title = "invalid"),
            com.android.purebilibili.data.model.response.LiveRoom(roomid = 100L, title = "current"),
            com.android.purebilibili.data.model.response.LiveRoom(roomid = 200L, title = "first"),
            com.android.purebilibili.data.model.response.LiveRoom(roomid = 200L, title = "dup"),
            com.android.purebilibili.data.model.response.LiveRoom(roomid = 300L, title = "second"),
        )
        val filtered = filterRelatedLiveRooms(rooms, currentRoomId = 100L, limit = 10)
        assertEquals(listOf(200L, 300L), filtered.map { it.roomid })
        assertEquals(listOf(200L), filterRelatedLiveRooms(rooms, currentRoomId = 100L, limit = 1).map { it.roomid })
    }
}
