package com.android.purebilibili.feature.settings

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SettingsDescriptionSearchTest {
    @Test
    fun findsConcreteSettingByItsVisibleDescription() {
        val result = resolveSettingsSearchResults("绿屏").first()
        assertEquals("playback.hw_decode", result.settingId)
        assertTrue(result.subtitle.contains("绿屏"))
        assertEquals(SettingsSearchFocusIds.PLAYBACK_DECODER, result.focusId)
    }

    @Test
    fun searchesAlternateStateDescriptionsAndPrefersExactTitle() {
        assertTrue(resolveSettingsSearchResults("关闭后仅手动检查").any { it.settingId == "help.auto_check_update_enabled" })
        assertEquals("playback.hw_decode", resolveSettingsSearchResults("启用硬件解码").first().settingId)
    }

    @Test
    fun githubMirrorToggleIsSearchableByTitleAliasAndDescription() {
        listOf("使用镜像源", "下载镜像源", "加速更新、装扮与壁纸归档").forEach { query ->
            val result = resolveSettingsSearchResults(query, Int.MAX_VALUE)
                .first { it.settingId == "help.github_mirror_enabled" }
            assertEquals("设置 / 帮助与关于 / 更新", result.path)
            assertEquals(SettingsRootCategory.SYSTEM_ABOUT, result.page)
        }
    }

    @Test
    fun snippetShowsMatchingStateInsteadOfTheFirstState() {
        assertEquals("关闭后仅手动检查", resolveSettingsSearchDescriptionSnippet("进入应用时自动检查新版本；关闭后仅手动检查", "手动检查"))
    }

    @Test
    fun playbackExitSearchMatchesCurrentTwoScenarioOptionsWithoutLegacyDuplicate() {
        listOf("离开播放页（应用内）", "离开播放页后停止", "离开播放页后的方式", "应用内小窗").forEach { query ->
            val results = resolveSettingsSearchResults(query, Int.MAX_VALUE)
            assertTrue(results.none { it.settingId == "playback.mini_player_mode" }, "unexpected legacy item for $query")
            val exitItem = results.first { it.settingId == "playback.stop_playback_on_exit" }
            assertEquals("离开播放页（应用内）", exitItem.title)
            assertTrue(exitItem.subtitle.contains("返回应用内其他页面时收起为悬浮小窗继续播放"))
        }
        listOf("切到后台或锁屏", "后台播放", "系统画中画").forEach { query ->
            val results = resolveSettingsSearchResults(query, Int.MAX_VALUE)
            assertTrue(results.none { it.settingId == "playback.mini_player_mode" }, "unexpected legacy item for $query")
            val bgItem = results.first { it.settingId == "playback.background_playback_enabled" }
            assertEquals("切到后台或锁屏", bgItem.title)
            assertTrue(bgItem.subtitle.contains("自动进入系统画中画"))
        }
    }

    @Test
    fun navigationRequestKeepsSearchQueryAndSettingIdentity() {
        SettingsSearchFocusController.submit(SettingsSearchTarget.PLAYBACK, SettingsSearchFocusIds.PLAYBACK_DECODER, "playback.hw_decode", query = " 绿屏 ")
        try {
            assertEquals("绿屏", SettingsSearchFocusController.request.value?.query)
            assertEquals("playback.hw_decode", SettingsSearchFocusController.request.value?.settingId)
        } finally {
            SettingsSearchFocusController.clear()
        }
    }
}
