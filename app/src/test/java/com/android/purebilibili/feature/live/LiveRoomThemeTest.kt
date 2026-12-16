package com.android.purebilibili.feature.live

import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color
import com.android.purebilibili.core.ui.AppThemeConfig
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LiveRoomThemeTest {
    @Test
    fun `room menus follow glass preference while retaining playback configuration`() {
        val config = AppThemeConfig(hapticFeedbackEnabled = false, globalTextTapCopyEnabled = true)
        val native = liveRoomThemeConfig(config.copy(liquidGlassEnabled = false))
        val glass = liveRoomThemeConfig(config.copy(liquidGlassEnabled = true, liquidControlsUseThemeColor = true))
        assertEquals(native, glass.copy(liquidGlassEnabled = false))
        assertFalse(native.liquidGlassEnabled)
        assertTrue(glass.liquidGlassEnabled)
        assertFalse(glass.nativeMiuixPopupsEnabled)
        assertFalse(glass.hapticFeedbackEnabled)
        assertEquals(true, glass.globalTextTapCopyEnabled)
    }

    @Test
    fun `room dark scheme keeps host accent and dark surfaces`() {
        val host = darkColorScheme(
            primary = Color(0xFF123456),
            onPrimary = Color.White,
            primaryContainer = Color(0xFF654321),
            onPrimaryContainer = Color.Black,
            primaryFixed = Color(0xFFABCDEF),
            onPrimaryFixed = Color.Black,
        )
        val room = liveRoomColorScheme(host)

        assertEquals(host.primary, room.primary)
        assertEquals(host.onPrimary, room.onPrimary)
        assertEquals(host.primaryContainer, room.primaryContainer)
        assertEquals(host.primaryFixed, room.primaryFixed)
        assertEquals(darkColorScheme().background, room.background)
    }
}
