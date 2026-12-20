package com.android.purebilibili.feature.settings

import com.android.purebilibili.navigation3.BiliPaiNavKey
import com.android.purebilibili.navigation3.BiliPaiNavRouteTransition

internal const val SETTINGS_ROUTE_BASE = "settings"
internal const val SETTINGS_CATEGORY_ROUTE_BASE = "settings_category"
internal const val SETTINGS_SEARCH_ROUTE_BASE = "settings_search"

internal val SETTINGS_SUBTREE_ROUTE_BASES: Set<String> = setOf(
    SETTINGS_ROUTE_BASE,
    SETTINGS_CATEGORY_ROUTE_BASE,
    "settings_assistant",
    SETTINGS_SEARCH_ROUTE_BASE,
    "settings_section",
    "appearance_settings",
    "home_settings",
    "icon_settings",
    "animation_settings",
    "playback_settings",
    "permission_settings",
    "space_privacy_settings",
    "login_activity_settings",
    "message_notification_settings",
    "custom_push_settings",
    "plugins_settings",
    "builtin_plugin_settings",
    "json_plugin_editor",
    "plugin_skin_catalog",
    "content_filter_history",
    "js_plugin",
    "external_media",
    "bottom_bar_settings",
    "settings_share",
    "webdav_backup",
    "tips_settings",
    "keyboard_shortcuts_settings",
    "gamepad_control_settings",
    "blocked_list_settings",
    "comment_fraud_history_settings",
    "open_source_licenses",
    "process_memory",
    "performance_history",
)

private val SETTINGS_DEPTH2_ROUTE_BASES: Set<String> = setOf(
    "appearance_settings",
    "home_settings",
    "animation_settings",
    "playback_settings",
    "permission_settings",
    "space_privacy_settings",
    "login_activity_settings",
    "message_notification_settings",
    "blocked_list_settings",
    "comment_fraud_history_settings",
    "plugins_settings",
    "bottom_bar_settings",
    "settings_share",
    "webdav_backup",
    "tips_settings",
    "keyboard_shortcuts_settings",
    "gamepad_control_settings",
    "open_source_licenses",
    "process_memory",
    "performance_history",
)

private val SETTINGS_DEPTH3_ROUTE_BASES: Set<String> = setOf(
    "settings_section",
    "icon_settings",
    "custom_push_settings",
    "builtin_plugin_settings",
    "json_plugin_editor",
    "plugin_skin_catalog",
    "content_filter_history",
    "js_plugin",
)

private val SETTINGS_DEPTH4_ROUTE_BASES: Set<String> = setOf(
    "external_media",
)

/** settings / search / category 可直达的二级页。 */
private val SETTINGS_DIRECT_REACH_FROM_ROOT_CHILDREN: Set<String> = SETTINGS_DEPTH2_ROUTE_BASES

private val SETTINGS_DIRECT_REACH_PARENTS: Set<String> = setOf(
    SETTINGS_ROUTE_BASE,
    "settings_assistant",
    SETTINGS_SEARCH_ROUTE_BASE,
    SETTINGS_CATEGORY_ROUTE_BASE,
)

/**
 * 分类级直跳:分类内容页只有一个跳转入口且无内联设置项时,点击分类直接
 * 进入目标设置页,省去中间层的一次点击。
 */
internal fun resolveSettingsCategoryDirectTargetKey(
    category: SettingsRootCategory,
): BiliPaiNavKey? = when (canonicalSettingsRootCategory(category)) {
    SettingsRootCategory.APPEARANCE_THEME -> BiliPaiNavKey.AppearanceSettings
    SettingsRootCategory.ANIMATION_HAPTICS -> BiliPaiNavKey.AnimationSettings
    SettingsRootCategory.PLUGINS_EXTENSIONS -> BiliPaiNavKey.PluginsSettings()
    SettingsRootCategory.NAVIGATION_INTERACTION -> BiliPaiNavKey.BottomBarSettings
    SettingsRootCategory.HOME_RECOMMENDATION -> BiliPaiNavKey.HomeSettings
    // 播放设置页同时承载画质与互动评论分组，分类页不再提供二选一入口。
    SettingsRootCategory.PLAYBACK_QUALITY -> BiliPaiNavKey.PlaybackSettings
    else -> null
}

internal fun resolveSettingsCategoryNavKey(
    category: SettingsRootCategory,
): BiliPaiNavKey = resolveSettingsCategoryDirectTargetKey(category)
    ?: BiliPaiNavKey.SettingsCategory(canonicalSettingsRootCategory(category))

private val ROUTE_TO_CATEGORY: Map<String, SettingsRootCategory> = mapOf(
    "appearance_settings" to SettingsRootCategory.APPEARANCE_THEME,
    "home_settings" to SettingsRootCategory.HOME_RECOMMENDATION,
    "animation_settings" to SettingsRootCategory.ANIMATION_HAPTICS,
    "icon_settings" to SettingsRootCategory.APPEARANCE_THEME,
    "bottom_bar_settings" to SettingsRootCategory.NAVIGATION_INTERACTION,
    "playback_settings" to SettingsRootCategory.PLAYBACK_QUALITY,
    "permission_settings" to SettingsRootCategory.PRIVACY_PERMISSION,
    "space_privacy_settings" to SettingsRootCategory.PRIVACY_PERMISSION,
    "login_activity_settings" to SettingsRootCategory.PRIVACY_PERMISSION,
    "message_notification_settings" to SettingsRootCategory.PRIVACY_PERMISSION,
    "custom_push_settings" to SettingsRootCategory.PRIVACY_PERMISSION,
    "blocked_list_settings" to SettingsRootCategory.PRIVACY_PERMISSION,
    "comment_fraud_history_settings" to SettingsRootCategory.PRIVACY_PERMISSION,
    "settings_share" to SettingsRootCategory.STORAGE_BACKUP,
    "webdav_backup" to SettingsRootCategory.STORAGE_BACKUP,
    "plugins_settings" to SettingsRootCategory.PLUGINS_EXTENSIONS,
    "builtin_plugin_settings" to SettingsRootCategory.PLUGINS_EXTENSIONS,
    "json_plugin_editor" to SettingsRootCategory.PLUGINS_EXTENSIONS,
    "plugin_skin_catalog" to SettingsRootCategory.PLUGINS_EXTENSIONS,
    "content_filter_history" to SettingsRootCategory.PLUGINS_EXTENSIONS,
    "js_plugin" to SettingsRootCategory.PLUGINS_EXTENSIONS,
    "external_media" to SettingsRootCategory.PLUGINS_EXTENSIONS,
    "gamepad_control_settings" to SettingsRootCategory.PLUGINS_EXTENSIONS,
    "tips_settings" to SettingsRootCategory.SYSTEM_ABOUT,
    "keyboard_shortcuts_settings" to SettingsRootCategory.SYSTEM_ABOUT,
    "open_source_licenses" to SettingsRootCategory.SYSTEM_ABOUT,
    "process_memory" to SettingsRootCategory.SYSTEM_ABOUT,
    "performance_history" to SettingsRootCategory.SYSTEM_ABOUT,
)

internal fun isSettingsSubtreeRoute(routeBase: String?): Boolean {
    val normalized = routeBase?.substringBefore("?")?.takeIf { it.isNotBlank() } ?: return false
    return normalized in SETTINGS_SUBTREE_ROUTE_BASES
}

internal fun resolveSettingsNavDepth(routeBase: String?): Int {
    val normalized = routeBase?.substringBefore("?")?.takeIf { it.isNotBlank() } ?: return -1
    return when (normalized) {
        SETTINGS_ROUTE_BASE -> 0
        SETTINGS_CATEGORY_ROUTE_BASE,
        "settings_assistant",
        SETTINGS_SEARCH_ROUTE_BASE -> 1
        in SETTINGS_DEPTH2_ROUTE_BASES -> 2
        in SETTINGS_DEPTH3_ROUTE_BASES -> 3
        in SETTINGS_DEPTH4_ROUTE_BASES -> 4
        else -> -1
    }
}

internal fun resolveSettingsNavParentRoute(childRoute: String?): String? {
    val normalized = childRoute?.substringBefore("?")?.takeIf { it.isNotBlank() } ?: return null
    return when (normalized) {
        SETTINGS_ROUTE_BASE -> null
        SETTINGS_CATEGORY_ROUTE_BASE,
        "settings_assistant",
        SETTINGS_SEARCH_ROUTE_BASE -> SETTINGS_ROUTE_BASE
        "animation_settings" -> SETTINGS_ROUTE_BASE
        in SETTINGS_DEPTH2_ROUTE_BASES -> SETTINGS_CATEGORY_ROUTE_BASE
        "icon_settings" -> "appearance_settings"
        "custom_push_settings" -> "message_notification_settings"
        "builtin_plugin_settings", "json_plugin_editor", "plugin_skin_catalog",
        "content_filter_history", "js_plugin" -> "plugins_settings"
        "external_media" -> "js_plugin"
        else -> null
    }
}

internal fun resolveSettingsRootCategoryForRoute(routeBase: String?): SettingsRootCategory? {
    val normalized = routeBase?.substringBefore("?")?.takeIf { it.isNotBlank() } ?: return null
    return when (normalized) {
        SETTINGS_CATEGORY_ROUTE_BASE -> null
        in ROUTE_TO_CATEGORY -> ROUTE_TO_CATEGORY.getValue(normalized)
        else -> null
    }
}

internal fun resolveSettingsRootCategoryForNavKey(key: BiliPaiNavKey): SettingsRootCategory? {
    return when (key) {
        is BiliPaiNavKey.SettingsSection -> resolveSettingsRootCategoryForRoute(key.detail.parent.routeBase)
        is BiliPaiNavKey.SettingsCategory -> when (key.category) {
            SettingsRootCategory.VIDEO_DECODER -> SettingsRootCategory.PLAYBACK_QUALITY
            SettingsRootCategory.PLAYER_DIAGNOSTICS -> SettingsRootCategory.SYSTEM_ABOUT
            else -> canonicalSettingsRootCategory(key.category)
        }
        else -> resolveSettingsRootCategoryForRoute(key.routeBase)
    }
}

internal fun isSettingsNavHierarchyTransition(
    parentRoute: String?,
    childRoute: String?,
): Boolean {
    if (parentRoute == null || childRoute == null) return false
    if (!isSettingsSubtreeRoute(childRoute)) return false
    val normalizedParent = parentRoute.substringBefore("?")
    val normalizedChild = childRoute.substringBefore("?")
    // 任意宿主页面（底栏 tab：首页/动态/我的等）直接打开设置根页，都属于设置树的根入口
    // （“我的”页设置按钮与首页顶栏设置按钮都走这条路径，且 pop 回 MainHost 时经
    // resolveSettingsNavPopTransition 重映射回真实 tab，同样命中这里）。
    if (normalizedChild == SETTINGS_ROUTE_BASE && !isSettingsSubtreeRoute(normalizedParent)) {
        return true
    }
    if (normalizedParent == "settings_assistant" && normalizedChild == "builtin_plugin_settings") return true
    if (normalizedChild == "settings_section") {
        return normalizedParent in SETTINGS_DIRECT_REACH_PARENTS || normalizedParent in SETTINGS_DEPTH2_ROUTE_BASES
    }
    if (normalizedParent == "settings_section" && normalizedChild == "icon_settings") return true
    if (resolveSettingsNavParentRoute(normalizedChild) == normalizedParent) {
        return true
    }
    // 设置根页 / 搜索 / 分类可直达二级子页（分栏、快捷入口、Nav3 push），需与 category 中转同等动画。
    if (normalizedChild in SETTINGS_DIRECT_REACH_FROM_ROOT_CHILDREN &&
        normalizedParent in SETTINGS_DIRECT_REACH_PARENTS
    ) {
        return true
    }
    return false
}

/**
 * 设置树 pop 的单一决策入口。Display / Entry / 预测返回 handler 都应读这里，
 * 避免 MainHost ↔ 底栏 Settings remap 不一致导致预览与提交动画分裂。
 */
internal fun resolveSettingsNavPopTransition(
    fromRoute: String?,
    toRoute: String?,
    activeMainHostRoute: String? = null,
): BiliPaiNavRouteTransition? {
    if (!isSettingsSubtreeRoute(fromRoute)) return null
    val normalizedTo = toRoute?.substringBefore("?")?.takeIf { it.isNotBlank() } ?: return null
    val normalizedActive = activeMainHostRoute?.substringBefore("?")?.takeIf { it.isNotBlank() }
    // 只要底栏有活跃 tab，pop 回 MainHost 时就以该 tab 作为设置树的“父级”，
    // 使首页/动态/我的等任意入口打开设置根页后都能命中设置树 iOS pop 动画。
    val effectiveParentRoute = if (
        normalizedTo == BiliPaiNavKey.MainHost.routeBase &&
        normalizedActive != null
    ) {
        normalizedActive
    } else {
        normalizedTo
    }
    if (isSettingsNavHierarchyTransition(
            parentRoute = effectiveParentRoute,
            childRoute = fromRoute,
        )
    ) {
        return BiliPaiNavRouteTransition.SETTINGS_IOS_PUSH_POP
    }
    // 设置子树任意页直接回到 MainHost，且底栏仍在 Settings：统一走设置 iOS pop，
    // 覆盖非严格父子边（如搜索直达 animation 后一键返回）。
    if (normalizedTo == BiliPaiNavKey.MainHost.routeBase && isSettingsSubtreeRoute(normalizedActive)) {
        return BiliPaiNavRouteTransition.SETTINGS_IOS_PUSH_POP
    }
    return null
}

internal fun resolveSettingsNavPopTransition(
    fromKey: BiliPaiNavKey?,
    toKey: BiliPaiNavKey?,
    activeMainHostRoute: String? = null,
): BiliPaiNavRouteTransition? {
    if (fromKey == null || toKey == null) return null
    return resolveSettingsNavPopTransition(
        fromRoute = fromKey.routeBase,
        toRoute = toKey.routeBase,
        activeMainHostRoute = activeMainHostRoute,
    )
}
