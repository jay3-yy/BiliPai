package com.android.purebilibili.feature.live.components

import com.android.purebilibili.core.ui.AppModalPresentation
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class LiveRoomSheetHostTest {
    @Test
    fun compactPortraitUsesDefaultBottomSheet() {
        assertNull(resolveLiveRoomSheetPresentation(isLandscape = false, screenWidthDp = 412))
        assertNull(resolveLiveRoomSheetPresentation(isLandscape = false, screenWidthDp = 599))
    }

    @Test
    fun landscapeAndWideWindowsUseSideSheet() {
        assertEquals(
            AppModalPresentation.SideSheet,
            resolveLiveRoomSheetPresentation(isLandscape = true, screenWidthDp = 412),
        )
        assertEquals(
            AppModalPresentation.SideSheet,
            resolveLiveRoomSheetPresentation(isLandscape = true, screenWidthDp = 892),
        )
        assertEquals(
            AppModalPresentation.SideSheet,
            resolveLiveRoomSheetPresentation(isLandscape = false, screenWidthDp = 600),
        )
        assertEquals(
            AppModalPresentation.SideSheet,
            resolveLiveRoomSheetPresentation(isLandscape = false, screenWidthDp = 1280),
        )
    }
}
