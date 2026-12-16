package com.android.purebilibili.feature.live

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.IntSize
import com.android.purebilibili.core.store.DanmakuSettings
import kotlinx.coroutines.sync.Mutex
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LiveRoomStateTest {
    @Test
    fun `zoom clamps panning to the viewport and clears old translation at normal size`() {
        val controls = LiveRoomControlState(mutableStateOf(1f), mutableStateOf(false))
        controls.zoom(2f)
        controls.pan(Offset(800f, -450f), IntSize(800, 450))
        assertEquals(Offset(400f, -225f), controls.translation)
        controls.zoom(0.51f)
        assertEquals(1f, controls.scale)
        assertEquals(Offset.Zero, controls.translation)
        controls.zoom(2f)
        assertEquals(Offset.Zero, controls.translation)
    }

    @Test
    fun `older send acknowledgement preserves a newer draft and its input sheet`() {
        val panels = LiveRoomPanels(mutableStateOf(true), mutableStateOf(true), mutableStateOf(TextFieldValue("新消息")))
        panels.acknowledgeMessage("上一条")
        assertEquals("新消息", panels.danmakuDraft.text)
        assertTrue(panels.showSendDanmakuSheet)
        assertTrue(panels.showEmoticonSheet)
        panels.acknowledgeMessage("新消息")
        assertEquals("", panels.danmakuDraft.text)
        assertFalse(panels.blocksPlayerInput)
    }

    @Test
    fun `closing one overlay does not restore player input behind a second overlay`() {
        val panels = LiveRoomPanels(mutableStateOf(false), mutableStateOf(false), mutableStateOf(TextFieldValue("")))
        panels.controlMenuOpen = true
        panels.showDanmakuSettingsDialog = true
        panels.controlMenuOpen = false
        assertTrue(panels.blocksPlayerInput)
        panels.showBlockDialog = true
        panels.showDanmakuSettingsDialog = false
        assertTrue(panels.blocksPlayerInput)
        panels.showBlockDialog = false
        assertFalse(panels.blocksPlayerInput)
    }

    @Test
    fun `discarded display area and SC previews restore the latest saved settings`() {
        val normal = mutableStateOf(DanmakuSettings(displayArea = 0.5f))
        val prefs = LiveRoomPreferences(
            isLandscape = false, isFullscreen = true, writeMutex = Mutex(),
            normalState = normal, fullscreenState = mutableStateOf(DanmakuSettings(fontScale = 1.8f)),
            superChatEnabledState = mutableStateOf(true), panelEnabledState = mutableStateOf(true),
            flashEnabledState = mutableStateOf(true), persistentState = mutableStateOf(false),
            savedWidthState = mutableStateOf(360), savedOpacityState = mutableStateOf(1f),
            savedScaleState = mutableStateOf(1f), keyboardEnabledState = mutableStateOf(true),
            enabledState = mutableStateOf(true), blockImagesState = mutableStateOf(false),
            hideInPipState = mutableStateOf(false),
        )
        prefs.previewStyle(LiveDanmakuStyleOption.SuperChatScale, 1.2f)
        assertEquals(0.5f, prefs.danmaku.displayArea)
        prefs.previewStyle(LiveDanmakuStyleOption.DisplayArea, 0.25f)
        normal.value = normal.value.copy(displayArea = 0.75f)
        assertEquals(0.25f, prefs.danmaku.displayArea)
        assertEquals(1.8f, prefs.danmaku.fontScale)
        assertEquals(1.2f, prefs.flashStyle.value.scale)
        prefs.discardPreview()
        assertEquals(0.75f, prefs.danmaku.displayArea)
        assertEquals(1f, prefs.flashStyle.value.scale)
    }
}
