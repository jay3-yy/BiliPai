package com.android.purebilibili.feature.settings

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SettingsAssistantCatalogPolicyTest {

    private fun entry(
        id: String,
        title: String,
        subtitle: String,
        target: SettingsSearchTarget,
        page: SettingsRootCategory? = null,
    ) = SettingsSearchResult(
        target = target,
        title = title,
        subtitle = subtitle,
        section = "设置",
        settingId = id,
        page = page,
    )

    @Test
    fun overviewIncludesCoreCategoriesAndStaysCompact() {
        val overview = buildSettingsCategoryOverview()
        assertTrue(overview.contains(SettingsRootCategory.APPEARANCE_THEME.title))
        assertTrue(overview.contains(SettingsRootCategory.PLAYBACK_QUALITY.title))
        assertTrue(overview.contains(SettingsRootCategory.PLUGINS_EXTENSIONS.title))
        assertTrue(overview.length < 1_000, "Overview should stay compact for token efficiency")
    }

    @Test
    fun groupsExcludeAssistantSelfDeduplicateAndPreserveOrder() {
        val grouped = groupSettingsCatalogByCategory(
            listOf(
                entry(SETTINGS_ASSISTANT_SETTING_ID, "AI 设置助手", "助手", SettingsSearchTarget.PLUGINS),
                entry("plugins.center", "插件中心", "管理插件", SettingsSearchTarget.PLUGINS, SettingsRootCategory.PLUGINS_EXTENSIONS),
                entry("playback.bg", "后台播放", "锁屏播放", SettingsSearchTarget.PLAYBACK, SettingsRootCategory.PLAYBACK_QUALITY),
                entry("playback.bg", "后台播放重复", "重复项", SettingsSearchTarget.PLAYBACK, SettingsRootCategory.PLAYBACK_QUALITY),
                entry("appearance.style", "界面风格", "Miuix", SettingsSearchTarget.APPEARANCE, SettingsRootCategory.APPEARANCE_THEME),
            ),
        )
        assertEquals(
            listOf(
                SettingsRootCategory.APPEARANCE_THEME,
                SettingsRootCategory.PLAYBACK_QUALITY,
                SettingsRootCategory.PLUGINS_EXTENSIONS,
            ),
            grouped.map { it.category },
        )
        assertEquals(1, grouped[1].items.size)
        assertEquals("后台播放", grouped[1].items[0].title)
    }

    @Test
    fun filtersByCategoryAndKeywordAcrossTitleAndSubtitle() {
        val groups = groupSettingsCatalogByCategory(
            listOf(
                entry("playback.bg", "后台播放", "锁屏继续听音频", SettingsSearchTarget.PLAYBACK, SettingsRootCategory.PLAYBACK_QUALITY),
                entry("playback.speed", "默认倍速", "新视频速率", SettingsSearchTarget.PLAYBACK, SettingsRootCategory.PLAYBACK_QUALITY),
                entry("appearance.glass", "液态玻璃", "材质叠加", SettingsSearchTarget.APPEARANCE, SettingsRootCategory.APPEARANCE_THEME),
            ),
        )
        val byCategory = filterSettingsCatalogGroups(groups, SettingsRootCategory.PLAYBACK_QUALITY, "")
        assertEquals(1, byCategory.size)
        assertEquals(2, byCategory[0].items.size)

        val byQuery = filterSettingsCatalogGroups(groups, null, "锁屏")
        assertEquals(1, byQuery.size)
        assertEquals(listOf("playback.bg"), byQuery[0].items.map { it.settingId })
    }

    @Test
    fun requestSystemPromptIncludesOverviewAndCrossDomainGuide() {
        val body = assistantRequestBody(
            model = "deepseek-flash",
            question = "液态玻璃和 Miuix 是互斥的吗",
            history = emptyList(),
            entries = emptyList(),
        )
        val serialized = body.toString()
        assertTrue(serialized.contains("BiliPai 设置分类总览"))
        assertTrue(serialized.contains("液态玻璃"))
        assertTrue(serialized.contains("退出时停止播放"))
    }
}
