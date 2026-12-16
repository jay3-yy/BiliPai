package com.android.purebilibili.core.store

import androidx.datastore.preferences.core.mutablePreferencesOf
import com.android.purebilibili.core.ui.components.AppTagChipSize
import kotlin.test.Test
import kotlin.test.assertEquals

class VideoDetailHeaderSettingsTest {
    @Test
    fun customLayoutIsAvailableInTheSameSnapshotAsTheTabs() {
        val settings = SettingsManager.mapVideoDetailHeaderSettings(
            mutablePreferencesOf(
                SettingsManager.KEY_VIDEO_INFO_DEFAULT_EXPANDED to true,
                SettingsManager.KEY_VIDEO_ARGUE_MSG_SHOWN to false,
                SettingsManager.KEY_VIDEO_TAG_SIZE_PRESET to AppTagChipSize.SMALL.value,
                SettingsManager.KEY_VIDEO_DETAIL_CHROME_SCROLL_HIDE_ENABLED to false,
                SettingsManager.KEY_TABLET_SECONDARY_DEFAULT_TAB to TabletSecondaryDefaultTab.COMMENTS.value,
                SettingsManager.KEY_TABLET_SECONDARY_DANMAKU_ACTIONS_ENABLED to false,
            ),
        )
        assertEquals(true, settings.defaultExpanded)
        assertEquals(false, settings.showDeclaration)
        assertEquals(AppTagChipSize.SMALL, settings.tagSize)
        assertEquals(false, settings.hideChromeOnScroll)
        assertEquals(TabletSecondaryDefaultTab.COMMENTS, settings.secondaryDefaultTab)
        assertEquals(false, settings.secondaryDanmakuActions)
    }

    @Test
    fun reentryUsesSavedCountsAndOnlyTheEnabledActionTogether() {
        val preferences = mutablePreferencesOf(
            SettingsManager.KEY_SHOW_ONLINE_COUNT to true,
            SettingsManager.KEY_VIDEO_NOTE_ENABLED to false,
        )
        assertEquals(
            SettingsManager.VideoDetailHeaderSettings(
                showCommentCount = true,
                showOnlineCount = true,
                showAiSummary = true,
                showNote = false,
            ),
            SettingsManager.mapVideoDetailHeaderSettings(preferences),
        )

        preferences[SettingsManager.KEY_SHOW_VIDEO_DETAIL_COMMENT_COUNT] = false
        preferences[SettingsManager.KEY_VIDEO_AI_SUMMARY_ENTRY_ENABLED] = false
        preferences[SettingsManager.KEY_VIDEO_NOTE_ENABLED] = true
        assertEquals(
            SettingsManager.VideoDetailHeaderSettings(
                showCommentCount = false,
                showOnlineCount = true,
                showAiSummary = false,
                showNote = true,
            ),
            SettingsManager.mapVideoDetailHeaderSettings(preferences),
        )
    }
}
