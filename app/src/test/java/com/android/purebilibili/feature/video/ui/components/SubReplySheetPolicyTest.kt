package com.android.purebilibili.feature.video.ui.components

import com.android.purebilibili.feature.dynamic.components.shouldShowDynamicCommentOverlayWindow
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SubReplySheetPolicyTest {

    @Test
    fun `sub reply dialog hides immediately when nav entry is covered`() {
        assertTrue(shouldShowSubReplySheetWindow(visible = true, navEntryContentVisible = true))
        assertFalse(shouldShowSubReplySheetWindow(visible = true, navEntryContentVisible = false))
        assertFalse(shouldShowSubReplySheetWindow(visible = false, navEntryContentVisible = true))
        assertFalse(shouldShowSubReplySheetWindow(visible = false, navEntryContentVisible = false))
    }

    @Test
    fun `dynamic comment overlay dialog hides immediately when nav entry is covered`() {
        assertTrue(shouldShowDynamicCommentOverlayWindow(selectedDynamicId = "123", navEntryContentVisible = true))
        assertFalse(shouldShowDynamicCommentOverlayWindow(selectedDynamicId = "123", navEntryContentVisible = false))
        assertFalse(shouldShowDynamicCommentOverlayWindow(selectedDynamicId = "", navEntryContentVisible = true))
        assertFalse(shouldShowDynamicCommentOverlayWindow(selectedDynamicId = null, navEntryContentVisible = true))
    }
}
