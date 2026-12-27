package com.android.purebilibili.feature.settings

import java.util.Locale

internal val SETTINGS_ASSISTANT_OVERVIEW_CATEGORIES: List<SettingsRootCategory> =
    resolveSettingsRootCategoryOrder()

internal const val SETTINGS_CROSS_DOMAIN_GUIDE = """关键规则与联动说明：
- 后台播放与「离开播放页后停止」互斥；开启后台播放会自动关闭「离开播放页后停止」。
- 「双指上下调速」与「双指左右调速」互斥；开启其中一项会自动关闭另一项。
- 界面风格（Material 3 / Miuix）决定基础字阶、形状与反馈；Android 13+ 液态玻璃是叠加的光学材质，开启后会同步关闭顶部栏与底栏磨砂以避免双重模糊叠加。
- 内置插件与 BPX 外部扩展相互独立；外部扩展受能力白名单与网络域名限制，不能直接读写全部设置。
- 设置分享仅导出白名单非敏感项；API Key、Cookie、登录令牌和插件密钥不会出现在导出或模型上下文中。
- 播放页临时调整（倍速、比例等）与「记住播放器设置」开关关联，默认按设置页说明决定保存范围。"""

internal fun buildSettingsCategoryOverview(
    categories: List<SettingsRootCategory> = SETTINGS_ASSISTANT_OVERVIEW_CATEGORIES,
): String = buildString {
    append("BiliPai 设置分类总览：\n")
    for (category in categories) {
        append("- ").append(category.title).append("：").append(category.subtitle).append('\n')
    }
}.trimEnd()

internal data class SettingsCatalogGroup(
    val category: SettingsRootCategory,
    val items: List<SettingsSearchResult>,
)

internal fun groupSettingsCatalogByCategory(
    entries: List<SettingsSearchResult>,
    orderedCategories: List<SettingsRootCategory> = SETTINGS_ASSISTANT_OVERVIEW_CATEGORIES,
): List<SettingsCatalogGroup> {
    if (entries.isEmpty()) return emptyList()
    val grouped = linkedMapOf<SettingsRootCategory, MutableList<SettingsSearchResult>>()
    val seenIds = hashSetOf<String>()
    for (entry in entries) {
        if (entry.settingId == SETTINGS_ASSISTANT_SETTING_ID) continue
        if (!seenIds.add(entry.settingId)) continue
        val rawCategory = entry.page
            ?: resolveSettingsRootCategoryForSearchTarget(entry.target)
            ?: SettingsRootCategory.SYSTEM_ABOUT
        val category = canonicalSettingsRootCategory(rawCategory)
        grouped.getOrPut(category) { mutableListOf() }.add(entry)
    }
    val ordered = mutableListOf<SettingsCatalogGroup>()
    for (category in orderedCategories) {
        val list = grouped.remove(category)
        if (!list.isNullOrEmpty()) ordered += SettingsCatalogGroup(category, list)
    }
    for ((category, list) in grouped) {
        if (list.isNotEmpty()) ordered += SettingsCatalogGroup(category, list)
    }
    return ordered
}

internal fun filterSettingsCatalogGroups(
    groups: List<SettingsCatalogGroup>,
    selectedCategory: SettingsRootCategory?,
    query: String,
): List<SettingsCatalogGroup> {
    val categoryScoped = if (selectedCategory == null) {
        groups
    } else {
        groups.filter { it.category == selectedCategory }
    }
    val q = query.trim().lowercase(Locale.ROOT)
    if (q.isEmpty()) return categoryScoped
    return categoryScoped.mapNotNull { group ->
        val matches = group.items.filter { item ->
            item.title.lowercase(Locale.ROOT).contains(q) ||
                item.subtitle.lowercase(Locale.ROOT).contains(q) ||
                item.path.lowercase(Locale.ROOT).contains(q) ||
                group.category.title.lowercase(Locale.ROOT).contains(q)
        }
        if (matches.isEmpty()) null else group.copy(items = matches)
    }
}
