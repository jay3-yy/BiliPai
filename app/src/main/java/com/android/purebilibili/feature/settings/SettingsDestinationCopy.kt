package com.android.purebilibili.feature.settings
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

/**
 * Single source of truth for settings destination copy (title + summary).
 *
 * Category detail entries, group rows, and the settings search index all render
 * destination names from here so the same destination never drifts into
 * different titles across entry paths.
 */
data class SettingsDestinationCopy(
    val title: String,
    val summary: String,
)

internal fun settingsDestinationCopy(target: SettingsSearchTarget): SettingsDestinationCopy = when (target) {
    // 场景级分组（分类页聚合入口）:标题与根分类名保持一致,子页另用更具体的名称
    SettingsSearchTarget.INTERFACE_THEME -> SettingsDestinationCopy(
        title = SettingsRootCategory.APPEARANCE_THEME.title,
        summary = SettingsRootCategory.APPEARANCE_THEME.subtitle,
    )
    SettingsSearchTarget.NAVIGATION -> SettingsDestinationCopy(
        title = localizedString(R.string.settings_search_legacy_003_title, "导航布局"),
        summary = localizedString(R.string.settings_search_legacy_003_summary, "底栏、首页分类栏、搜索分类和平板侧边栏"),
    )
    SettingsSearchTarget.PLAYBACK_QUALITY -> SettingsDestinationCopy(
        title = localizedString(R.string.w10v_playback_settings, "播放设置"),
        summary = localizedString(R.string.settings_category_playback_summary, "画质、倍速、字幕、连播、小窗和后台播放"),
    )
    SettingsSearchTarget.DATA_BACKUP -> SettingsDestinationCopy(
        title = localizedString(R.string.settings_category_storage_title, "下载与备份"),
        summary = localizedString(R.string.settings_category_storage_summary, "保存位置、缓存、设置分享和 WebDAV 备份"),
    )
    SettingsSearchTarget.PRIVACY_PERMISSION -> SettingsDestinationCopy(
        title = localizedString(R.string.settings_category_privacy_title, "隐私与权限"),
        summary = localizedString(R.string.settings_search_legacy_010_summary, "历史记录、系统权限和屏蔽名单"),
    )
    SettingsSearchTarget.DIAGNOSTICS -> SettingsDestinationCopy(
        title = localizedString(R.string.settings_search_legacy_011_title, "诊断与日志"),
        summary = localizedString(R.string.settings_search_legacy_011_summary, "记录和导出信息，帮助排查问题"),
    )
    SettingsSearchTarget.ABOUT_SUPPORT -> SettingsDestinationCopy(
        title = localizedString(R.string.settings_category_support_title, "帮助与关于"),
        summary = localizedString(R.string.settings_category_support_summary, "使用帮助、问题排查、更新和应用信息"),
    )

    // 目的地页面与行入口
    SettingsSearchTarget.APPEARANCE -> SettingsDestinationCopy(
        title = SettingsRootCategory.APPEARANCE_THEME.title,
        summary = localizedString(R.string.w16a_dest_appearance_sub, "选择界面风格、颜色、字体、显示大小和启动画面"),
    )
    SettingsSearchTarget.PLAYBACK -> SettingsDestinationCopy(
        title = localizedString(R.string.w16a_dest_playback, "播放器与画质"),
        summary = localizedString(R.string.w16a_dest_playback_sub, "调整解码、清晰度、倍速、小窗和全屏操作"),
    )
    SettingsSearchTarget.BOTTOM_BAR -> SettingsDestinationCopy(
        title = localizedString(R.string.bottom_bar_management_title, "导航设置"),
        summary = localizedString(R.string.w16a_dest_bottom_bar_sub, "选择底栏和顶部入口，并调整图标、文字和顺序"),
    )
    SettingsSearchTarget.ANIMATION -> SettingsDestinationCopy(
        title = SettingsRootCategory.ANIMATION_HAPTICS.title,
        summary = SettingsRootCategory.ANIMATION_HAPTICS.subtitle,
    )
    SettingsSearchTarget.FULLSCREEN_GESTURE -> SettingsDestinationCopy(
        title = localizedString(R.string.pb_page_fullscreen, "全屏与手势"),
        summary = localizedString(R.string.w16a_dest_fs_sub, "设置自动横屏、亮度音量手势和全屏返回方式"),
    )
    SettingsSearchTarget.INTERACTION_COMMENT -> SettingsDestinationCopy(
        title = localizedString(R.string.pb_jump_comments, "互动与评论"),
        summary = localizedString(R.string.w16a_dest_interact_sub, "调整评论显示、点赞操作、视频简介和内容入口"),
    )
    SettingsSearchTarget.HOME_FEED -> SettingsDestinationCopy(
        title = localizedString(R.string.settings_search_legacy_002_title, "首页与推荐"),
        summary = localizedString(R.string.w16a_dest_home_sub, "卡片布局、首页壁纸、推荐内容和动态"),
    )
    SettingsSearchTarget.LOGIN_ACTIVITY -> SettingsDestinationCopy(
        title = localizedString(R.string.pm_spc_login_devices, "登录设备与记录"),
        summary = localizedString(R.string.w16a_dest_login_act_sub, "查看设备、时间、IP 与地区"),
    )
    SettingsSearchTarget.SPACE_PRIVACY -> SettingsDestinationCopy(
        title = localizedString(R.string.w16a_dest_space_priv, "空间公开范围"),
        summary = localizedString(R.string.w16a_dest_space_priv_sub, "管理空间内容的公开范围"),
    )
    SettingsSearchTarget.PERMISSION -> SettingsDestinationCopy(
        title = localizedString(R.string.permission_management_title, "权限管理"),
        summary = localizedString(R.string.w16a_dest_perm_sub, "查看每项系统权限的用途和当前授权状态"),
    )
    SettingsSearchTarget.MESSAGE_NOTIFICATION -> SettingsDestinationCopy(
        title = localizedString(R.string.w15_ch_msg_name, "消息通知"),
        summary = localizedString(R.string.w16a_dest_msg_sub, "后台消息、关注更新与开播提醒"),
    )
    SettingsSearchTarget.CUSTOM_PUSH -> SettingsDestinationCopy(
        title = localizedString(R.string.w16a_dest_push, "自建推送"),
        summary = localizedString(R.string.w16a_dest_push_sub, "通过 UnifiedPush 或 FCM 接收自建服务器的端到端加密通知"),
    )
    SettingsSearchTarget.BLOCKED_LIST -> SettingsDestinationCopy(
        title = localizedString(R.string.w8s_bl_title, "黑名单管理"),
        summary = localizedString(R.string.w16a_dest_blocked_sub, "管理已屏蔽的 UP 主"),
    )
    SettingsSearchTarget.SETTINGS_SHARE -> SettingsDestinationCopy(
        title = localizedString(R.string.settings_share_title, "设置分享"),
        summary = localizedString(R.string.w16a_dest_share_sub, "分享设置，或从文件导入"),
    )
    SettingsSearchTarget.WEBDAV_BACKUP -> SettingsDestinationCopy(
        title = localizedString(R.string.webdav_backup_title, "WebDAV 云备份"),
        summary = localizedString(R.string.w16a_dest_webdav_sub, "本地 ZIP、面对面扫码传输与 WebDAV 云端备份"),
    )
    SettingsSearchTarget.DOWNLOAD_PATH -> SettingsDestinationCopy(
        title = localizedString(R.string.settings_download_location_title, "下载位置"),
        summary = localizedString(R.string.w16a_dest_dl_path_sub, "选择视频等下载内容的保存目录"),
    )
    SettingsSearchTarget.IMAGE_SAVE_PATH -> SettingsDestinationCopy(
        title = localizedString(R.string.settings_image_location_title, "图片保存位置"),
        summary = localizedString(R.string.w16a_dest_img_path_sub, "选择动态图片、头像和评论图片的保存目录"),
    )
    SettingsSearchTarget.CLEAR_CACHE -> SettingsDestinationCopy(
        title = localizedString(R.string.w16a_dest_clear_cache, "清除缓存"),
        summary = localizedString(R.string.w16a_dest_clear_cache_sub, "清理应用缓存并设置自动清理周期与容量上限"),
    )
    SettingsSearchTarget.PLUGINS -> SettingsDestinationCopy(
        title = localizedString(R.string.plugins_center_title, "插件中心 (Beta)"),
        summary = localizedString(R.string.w16a_dest_plugins_sub, "Beta 测试 · 安装、启用和管理装扮与 .bpx 扩展功能"),
    )
    SettingsSearchTarget.EXPORT_LOGS -> SettingsDestinationCopy(
        title = localizedString(R.string.w15_export_logs, "导出日志"),
        summary = localizedString(R.string.w16a_dest_logs_sub, "导出排查信息，隐私信息会先隐藏"),
    )
    SettingsSearchTarget.OPEN_SOURCE_LICENSES -> SettingsDestinationCopy(
        title = localizedString(R.string.open_source_licenses_title, "开源许可证"),
        summary = localizedString(R.string.w16a_dest_oss_sub, "查看应用使用的开源项目及其许可协议"),
    )
    SettingsSearchTarget.OPEN_SOURCE_HOME -> SettingsDestinationCopy(
        title = localizedString(R.string.w16a_dest_oss_home, "开源主页"),
        summary = "GitHub",
    )
    SettingsSearchTarget.CHECK_UPDATE -> SettingsDestinationCopy(
        title = localizedString(R.string.w16a_dest_check_upd, "检查更新"),
        summary = localizedString(R.string.w16a_dest_check_upd_sub, "立即检查是否有可用的新版本"),
    )
    SettingsSearchTarget.VIEW_RELEASE_NOTES -> SettingsDestinationCopy(
        title = localizedString(R.string.w16a_dest_changelog, "查看更新日志"),
        summary = localizedString(R.string.w16a_dest_changelog_sub, "查看当前版本和最近版本的功能变化"),
    )
    SettingsSearchTarget.REPLAY_ONBOARDING -> SettingsDestinationCopy(
        title = localizedString(R.string.w16a_dest_onboarding, "重看使用须知"),
        summary = localizedString(R.string.w16a_dest_onboarding_sub, "开源约定与官方渠道"),
    )
    SettingsSearchTarget.TIPS -> SettingsDestinationCopy(
        title = localizedString(R.string.tips_title, "使用技巧"),
        summary = localizedString(R.string.w16a_dest_tips_sub, "了解不容易发现的快捷操作和进阶功能"),
    )
    SettingsSearchTarget.KEYBOARD_SHORTCUTS -> SettingsDestinationCopy(
        title = localizedString(R.string.keyboard_shortcuts_title, "键盘快捷键"),
        summary = localizedString(R.string.w16a_dest_kbd_sub, "外接键盘时快速打开搜索、切换底栏项"),
    )
    SettingsSearchTarget.GAMEPAD_CONTROL -> SettingsDestinationCopy(
        title = localizedString(R.string.w15_gp_plugin_name, "手柄控制"),
        summary = localizedString(R.string.settings_category_gamepad_summary, "Xbox / PlayStation / Switch 手柄适配、提示栏与自定义键位"),
    )
    SettingsSearchTarget.OPEN_LINKS -> SettingsDestinationCopy(
        title = localizedString(R.string.w16a_dest_open_links, "默认打开链接"),
        summary = localizedString(R.string.w16a_dest_open_links_sub, "用 BiliPai 打开 B 站链接"),
    )
    SettingsSearchTarget.DONATE -> SettingsDestinationCopy(
        title = localizedString(R.string.w16a_dest_donate, "打赏作者"),
        summary = localizedString(R.string.w16a_dest_donate_sub, "支持项目后续持续开发和维护"),
    )
    SettingsSearchTarget.TELEGRAM -> SettingsDestinationCopy(
        title = localizedString(R.string.w16a_dest_telegram, "Telegram 频道 / 交流群"),
        summary = "@bilipai666 · @bilipai888",
    )
    SettingsSearchTarget.TWITTER -> SettingsDestinationCopy(
        title = "Twitter / X",
        summary = "@YangY_0x00",
    )
    SettingsSearchTarget.DISCLAIMER -> SettingsDestinationCopy(
        title = localizedString(R.string.w16a_dest_disclaimer, "发布渠道声明"),
        summary = localizedString(R.string.w16a_dest_disclaimer_sub, "GitHub · Telegram 频道与群组"),
    )
    SettingsSearchTarget.NEARBY_HANDOFF -> SettingsDestinationCopy(
        title = com.android.purebilibili.feature.nearby.NEARBY_TITLE,
        summary = localizedString(R.string.w16a_dest_nearby_sub, "手机与平板局域网加密配对、双向接力续播"),
    )
}
