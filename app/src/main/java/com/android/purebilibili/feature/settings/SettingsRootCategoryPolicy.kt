package com.android.purebilibili.feature.settings

import kotlinx.serialization.Serializable
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

@Serializable
enum class SettingsRootCategory(
    private val defaultTitle: String,
    private val defaultSubtitle: String,
    val titleRes: Int,
    val subtitleRes: Int,
    val searchTarget: SettingsSearchTarget,
) {
    APPEARANCE_THEME(
        defaultTitle = "界面外观",
        defaultSubtitle = "界面风格、主题、文字大小和图标",
        titleRes = R.string.settings_category_appearance_title,
        subtitleRes = R.string.settings_category_appearance_summary,
        searchTarget = SettingsSearchTarget.INTERFACE_THEME,
    ),
    ANIMATION_HAPTICS(
        defaultTitle = "动效与反馈",
        defaultSubtitle = "页面动效、振动反馈和液态玻璃",
        titleRes = R.string.animation_effects_title,
        subtitleRes = R.string.settings_category_animation_summary,
        searchTarget = SettingsSearchTarget.ANIMATION,
    ),
    PLAYBACK_QUALITY(
        defaultTitle = "播放设置",
        defaultSubtitle = "画质、倍速、字幕、连播、小窗和后台播放",
        titleRes = R.string.w10v_playback_settings,
        subtitleRes = R.string.settings_category_playback_summary,
        searchTarget = SettingsSearchTarget.PLAYBACK_QUALITY,
    ),
    HOME_RECOMMENDATION(
        defaultTitle = "首页与动态",
        defaultSubtitle = "视频卡片、推荐内容和动态页面",
        titleRes = R.string.settings_category_home_title,
        subtitleRes = R.string.settings_category_home_summary,
        searchTarget = SettingsSearchTarget.HOME_FEED,
    ),
    NAVIGATION_INTERACTION(
        defaultTitle = "导航布局",
        defaultSubtitle = "底栏、首页分类栏、搜索分类和平板侧边栏",
        titleRes = R.string.settings_search_legacy_003_title,
        subtitleRes = R.string.settings_search_legacy_003_summary,
        searchTarget = SettingsSearchTarget.NAVIGATION,
    ),
    PRIVACY_PERMISSION(
        defaultTitle = "隐私与权限",
        defaultSubtitle = "历史记录、身份验证、系统权限和屏蔽名单",
        titleRes = R.string.settings_category_privacy_title,
        subtitleRes = R.string.settings_category_privacy_summary,
        searchTarget = SettingsSearchTarget.PRIVACY_PERMISSION,
    ),
    STORAGE_BACKUP(
        defaultTitle = "下载与备份",
        defaultSubtitle = "保存位置、缓存、设置分享和 WebDAV 备份",
        titleRes = R.string.settings_category_storage_title,
        subtitleRes = R.string.settings_category_storage_summary,
        searchTarget = SettingsSearchTarget.DATA_BACKUP,
    ),
    PLUGINS_EXTENSIONS(
        defaultTitle = "插件中心",
        defaultSubtitle = "插件、装扮和已安装扩展",
        titleRes = R.string.settings_category_plugins_title,
        subtitleRes = R.string.settings_category_plugins_summary,
        searchTarget = SettingsSearchTarget.PLUGINS,
    ),
    GAMEPAD_CONTROL(
        defaultTitle = "手柄控制",
        defaultSubtitle = "Xbox / PlayStation / Switch 手柄适配、提示栏与自定义键位",
        titleRes = R.string.w15_gp_plugin_name,
        subtitleRes = R.string.settings_category_gamepad_summary,
        searchTarget = SettingsSearchTarget.GAMEPAD_CONTROL,
    ),
    SYSTEM_ABOUT(
        defaultTitle = "帮助与关于",
        defaultSubtitle = "使用帮助、问题排查、更新和应用信息",
        titleRes = R.string.settings_category_support_title,
        subtitleRes = R.string.settings_category_support_summary,
        searchTarget = SettingsSearchTarget.ABOUT_SUPPORT,
    ),

    FULLSCREEN_GESTURE(
        defaultTitle = "全屏与手势",
        defaultSubtitle = "方向、滑动、播放按钮和截图",
        titleRes = R.string.pb_page_fullscreen,
        subtitleRes = R.string.w16a_cat_fs_sub,
        searchTarget = SettingsSearchTarget.FULLSCREEN_GESTURE,
    ),
    COMMENTS_CONTENT(
        defaultTitle = "评论与内容",
        defaultSubtitle = "评论、点赞收藏、简介、笔记和图片浏览",
        titleRes = R.string.pb_page_comments,
        subtitleRes = R.string.w16a_cat_cmt_sub,
        searchTarget = SettingsSearchTarget.INTERACTION_COMMENT,
    ),
    MESSAGE_NOTIFICATION(
        defaultTitle = "消息通知",
        defaultSubtitle = "私信、互动、关注更新和开播提醒",
        titleRes = R.string.w15_ch_msg_name,
        subtitleRes = R.string.w16a_cat_msg_sub,
        searchTarget = SettingsSearchTarget.MESSAGE_NOTIFICATION,
    ),
    VIDEO_DECODER(
        defaultTitle = "视频解码",
        defaultSubtitle = "硬件解码与编码格式",
        titleRes = R.string.pb_page_decoder,
        subtitleRes = R.string.w16a_cat_dec_sub,
        searchTarget = SettingsSearchTarget.PLAYBACK,
    ),
    PLAYER_DIAGNOSTICS(
        defaultTitle = "问题排查",
        defaultSubtitle = "应用日志、播放信息与兼容选项",
        titleRes = R.string.settings_section_developer,
        subtitleRes = R.string.w16a_cat_diag_sub,
        searchTarget = SettingsSearchTarget.DIAGNOSTICS,
    ),
    GLASS_ADVANCED(
        defaultTitle = "玻璃高级调节",
        defaultSubtitle = "模糊、对比度、彩光与形变",
        titleRes = R.string.animation_glass_advanced_title,
        subtitleRes = R.string.w16a_cat_lg_sub,
        searchTarget = SettingsSearchTarget.ANIMATION,
    ),

    @Deprecated("仅用于恢复旧版本保存的设置导航状态")
    APPEARANCE_INTERACTION(
        defaultTitle = "界面外观",
        defaultSubtitle = "界面风格、主题、字体与图标",
        titleRes = R.string.settings_category_appearance_title,
        subtitleRes = R.string.w16a_cat_app_sub,
        searchTarget = SettingsSearchTarget.INTERFACE_THEME,
    ),

    @Deprecated("仅用于恢复旧版本保存的设置导航状态")
    CONTENT_PLAYBACK(
        defaultTitle = "播放与画质",
        defaultSubtitle = "解码、清晰度、字幕与播放行为",
        titleRes = R.string.w16a_cache_cat_playback,
        subtitleRes = R.string.w16a_cat_pb_sub,
        searchTarget = SettingsSearchTarget.PLAYBACK_QUALITY,
    ),

    @Deprecated("仅用于恢复旧版本保存的设置导航状态")
    PRIVACY_STORAGE(
        defaultTitle = "隐私与权限",
        defaultSubtitle = "隐私模式、系统权限与黑名单",
        titleRes = R.string.settings_category_privacy_title,
        subtitleRes = R.string.w16a_cat_priv_sub,
        searchTarget = SettingsSearchTarget.PRIVACY_PERMISSION,
    );

    val title: String get() = localizedString(titleRes, defaultTitle)
    val subtitle: String get() = localizedString(subtitleRes, defaultSubtitle)
}

internal fun canonicalSettingsRootCategory(category: SettingsRootCategory): SettingsRootCategory =
    when (category) {
        SettingsRootCategory.APPEARANCE_INTERACTION -> SettingsRootCategory.APPEARANCE_THEME
        SettingsRootCategory.CONTENT_PLAYBACK -> SettingsRootCategory.PLAYBACK_QUALITY
        SettingsRootCategory.PRIVACY_STORAGE -> SettingsRootCategory.PRIVACY_PERMISSION
        SettingsRootCategory.FULLSCREEN_GESTURE,
        SettingsRootCategory.COMMENTS_CONTENT,
        SettingsRootCategory.VIDEO_DECODER -> SettingsRootCategory.PLAYBACK_QUALITY
        SettingsRootCategory.MESSAGE_NOTIFICATION -> SettingsRootCategory.PRIVACY_PERMISSION
        SettingsRootCategory.GAMEPAD_CONTROL -> SettingsRootCategory.PLUGINS_EXTENSIONS
        SettingsRootCategory.PLAYER_DIAGNOSTICS -> SettingsRootCategory.SYSTEM_ABOUT
        SettingsRootCategory.GLASS_ADVANCED -> SettingsRootCategory.ANIMATION_HAPTICS
        else -> category
    }

internal fun resolveSettingsRootCategoryOrder(): List<SettingsRootCategory> = listOf(
    SettingsRootCategory.APPEARANCE_THEME,
    SettingsRootCategory.ANIMATION_HAPTICS,
    SettingsRootCategory.PLAYBACK_QUALITY,
    SettingsRootCategory.HOME_RECOMMENDATION,
    SettingsRootCategory.NAVIGATION_INTERACTION,
    SettingsRootCategory.PRIVACY_PERMISSION,
    SettingsRootCategory.STORAGE_BACKUP,
    SettingsRootCategory.PLUGINS_EXTENSIONS,
    SettingsRootCategory.SYSTEM_ABOUT,
)

internal fun resolveTabletSettingsRootCategoryOrder(): List<SettingsRootCategory> =
    resolveSettingsRootCategoryOrder()

internal fun resolveSettingsRootCategoryForSearchTarget(
    target: SettingsSearchTarget,
): SettingsRootCategory? = when (target) {
    SettingsSearchTarget.INTERFACE_THEME,
    SettingsSearchTarget.APPEARANCE -> SettingsRootCategory.APPEARANCE_THEME

    SettingsSearchTarget.PLAYBACK_QUALITY,
    SettingsSearchTarget.PLAYBACK,
    SettingsSearchTarget.FULLSCREEN_GESTURE,
    SettingsSearchTarget.INTERACTION_COMMENT -> SettingsRootCategory.PLAYBACK_QUALITY

    SettingsSearchTarget.HOME_FEED -> SettingsRootCategory.HOME_RECOMMENDATION

    SettingsSearchTarget.NAVIGATION,
    SettingsSearchTarget.BOTTOM_BAR -> SettingsRootCategory.NAVIGATION_INTERACTION

    SettingsSearchTarget.PRIVACY_PERMISSION,
    SettingsSearchTarget.PERMISSION,
    SettingsSearchTarget.SPACE_PRIVACY,
    SettingsSearchTarget.LOGIN_ACTIVITY,
    SettingsSearchTarget.BLOCKED_LIST,
    SettingsSearchTarget.MESSAGE_NOTIFICATION,
    SettingsSearchTarget.CUSTOM_PUSH -> SettingsRootCategory.PRIVACY_PERMISSION

    SettingsSearchTarget.ANIMATION -> SettingsRootCategory.ANIMATION_HAPTICS

    SettingsSearchTarget.DATA_BACKUP,
    SettingsSearchTarget.SETTINGS_SHARE,
    SettingsSearchTarget.WEBDAV_BACKUP,
    SettingsSearchTarget.DOWNLOAD_PATH,
    SettingsSearchTarget.IMAGE_SAVE_PATH,
    SettingsSearchTarget.CLEAR_CACHE -> SettingsRootCategory.STORAGE_BACKUP

    SettingsSearchTarget.PLUGINS,
    SettingsSearchTarget.GAMEPAD_CONTROL -> SettingsRootCategory.PLUGINS_EXTENSIONS
    SettingsSearchTarget.NEARBY_HANDOFF -> SettingsRootCategory.PLAYBACK_QUALITY

    SettingsSearchTarget.DIAGNOSTICS,
    SettingsSearchTarget.EXPORT_LOGS,
    SettingsSearchTarget.ABOUT_SUPPORT,
    SettingsSearchTarget.OPEN_SOURCE_LICENSES,
    SettingsSearchTarget.OPEN_SOURCE_HOME,
    SettingsSearchTarget.CHECK_UPDATE,
    SettingsSearchTarget.VIEW_RELEASE_NOTES,
    SettingsSearchTarget.REPLAY_ONBOARDING,
    SettingsSearchTarget.DISCLAIMER,
    SettingsSearchTarget.TELEGRAM,
    SettingsSearchTarget.TWITTER,
    SettingsSearchTarget.DONATE,
    SettingsSearchTarget.TIPS,
    SettingsSearchTarget.OPEN_LINKS,
    SettingsSearchTarget.KEYBOARD_SHORTCUTS -> SettingsRootCategory.SYSTEM_ABOUT
}

internal fun isSceneSettingsSearchTarget(target: SettingsSearchTarget): Boolean = target in setOf(
    SettingsSearchTarget.INTERFACE_THEME,
    SettingsSearchTarget.PLAYBACK_QUALITY,
    SettingsSearchTarget.HOME_FEED,
    SettingsSearchTarget.NAVIGATION,
    SettingsSearchTarget.PRIVACY_PERMISSION,
    SettingsSearchTarget.DATA_BACKUP,
    SettingsSearchTarget.DIAGNOSTICS,
)
