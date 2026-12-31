package com.android.purebilibili.feature.audio.screen

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ListenVideoLayoutPolicyTest {

    @Test
    fun `compact widths use single column library list`() {
        assertEquals(ListenVideoLayout.COMPACT_LIST, resolveListenVideoLayout(393))
        assertEquals(ListenVideoLayout.COMPACT_LIST, resolveListenVideoLayout(599))
    }

    @Test
    fun `wide widths use adaptive music grid`() {
        assertEquals(ListenVideoLayout.WIDE_GRID, resolveListenVideoLayout(600))
        assertEquals(ListenVideoLayout.WIDE_GRID, resolveListenVideoLayout(1_024))
    }

    @Test
    fun `compact height and large screen metrics adapt to landscape and tablets`() {
        assertEquals(true, isCompactHeightListenVideo(360))
        assertEquals(true, isCompactHeightListenVideo(479))
        assertEquals(false, isCompactHeightListenVideo(480))
        assertEquals(false, isCompactHeightListenVideo(0))

        assertEquals(null, resolveListenVideoMaxContentWidthDp(600))
        assertEquals(LISTEN_VIDEO_LARGE_SCREEN_MAX_CONTENT_WIDTH_DP, resolveListenVideoMaxContentWidthDp(840))
        assertEquals(LISTEN_VIDEO_LARGE_SCREEN_MAX_CONTENT_WIDTH_DP, resolveListenVideoMaxContentWidthDp(1_280))

        assertEquals(24f, resolveListenVideoBottomPaddingDp(bottomDockClearanceDp = 0f, isCompactHeight = true))
        assertEquals(88f, resolveListenVideoBottomPaddingDp(bottomDockClearanceDp = 88f, isCompactHeight = true))
        assertEquals(120f, resolveListenVideoBottomPaddingDp(bottomDockClearanceDp = 0f, isCompactHeight = false))
        assertEquals(144f, resolveListenVideoBottomPaddingDp(bottomDockClearanceDp = 144f, isCompactHeight = false))
    }

    @Test
    fun `detail side pane requires both expanded width and comfortable height`() {
        assertEquals(true, shouldShowListenVideoDetailSidePane(widthDp = 840, heightDp = 480))
        assertEquals(true, shouldShowListenVideoDetailSidePane(widthDp = 1_200, heightDp = 800))
        assertEquals(false, shouldShowListenVideoDetailSidePane(widthDp = 839, heightDp = 800))
        assertEquals(false, shouldShowListenVideoDetailSidePane(widthDp = 900, heightDp = 380))
    }

    @Test
    fun `narrow phone widths collapse secondary header actions into overflow menu`() {
        assertEquals(true, shouldCollapseListenVideoHeaderActions(360))
        assertEquals(true, shouldCollapseListenVideoHeaderActions(412))
        assertEquals(false, shouldCollapseListenVideoHeaderActions(520))
        assertEquals(false, shouldCollapseListenVideoHeaderActions(840))
        assertEquals(40, resolveListenVideoHeaderActionButtonSizeDp(isCompactHeight = true))
        assertEquals(44, resolveListenVideoHeaderActionButtonSizeDp(isCompactHeight = false))
    }

    @Test
    fun `section tabs reuse the home liquid indicator without local chrome`() {
        val source = File(
            "src/main/java/com/android/purebilibili/feature/audio/screen/ListenVideoScreen.kt"
        ).readText()

        assertTrue(source.contains("BottomBarLiquidSegmentedControl("))
        assertTrue(!source.contains("forceLiquidChrome"))
        assertTrue(source.contains("liquidGlassEffectsEnabled = true"))
        assertTrue(source.contains("AppChromeSizeTokens.BottomBarMatchedSegmentedControlHeightDp"))
        assertTrue(source.contains("rememberChromeBackdropSource()"))
        assertTrue(source.contains("miuixBackdrop = listenBackdrop"))
        assertTrue(source.contains(".then(listenBackdropSource.modifier)"))
        assertTrue(!source.contains("height = 52.dp"))
        assertTrue(!source.contains("indicatorHeight = 46.dp"))
        assertTrue(!source.contains("indicatorIdleSurfaceColorOverride"))
    }
}
