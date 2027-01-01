package com.android.purebilibili.feature.settings

import com.android.purebilibili.core.util.PinyinUtils
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

enum class SettingsSearchTarget {
    INTERFACE_THEME,
    HOME_FEED,
    NAVIGATION,
    PLAYBACK_QUALITY,
    FULLSCREEN_GESTURE,
    INTERACTION_COMMENT,
    DATA_BACKUP,
    PRIVACY_PERMISSION,
    DIAGNOSTICS,
    ABOUT_SUPPORT,
    APPEARANCE,
    ANIMATION,
    PLAYBACK,
    BOTTOM_BAR,
    PERMISSION,
    SPACE_PRIVACY,
    LOGIN_ACTIVITY,
    MESSAGE_NOTIFICATION,
    CUSTOM_PUSH,
    BLOCKED_LIST,
    SETTINGS_SHARE,
    WEBDAV_BACKUP,
    DOWNLOAD_PATH,
    IMAGE_SAVE_PATH,
    CLEAR_CACHE,
    PLUGINS,
    NEARBY_HANDOFF,
    EXPORT_LOGS,
    OPEN_SOURCE_LICENSES,
    OPEN_SOURCE_HOME,
    CHECK_UPDATE,
    VIEW_RELEASE_NOTES,
    REPLAY_ONBOARDING,
    TIPS,
    KEYBOARD_SHORTCUTS,
    GAMEPAD_CONTROL,
    OPEN_LINKS,
    DONATE,
    TELEGRAM,
    TWITTER,
    DISCLAIMER
}

data class SettingsSearchResult(
    val target: SettingsSearchTarget,
    val title: String,
    val subtitle: String,
    val section: String,
    val focusId: String? = null,
    val settingId: String = target.name.lowercase(),
    val path: String = section,
    val currentValue: String = "",
    val page: SettingsRootCategory? = null,
)

internal data class SettingsSearchEntry(
    val target: SettingsSearchTarget,
    val title: String,
    val subtitle: String,
    val section: String,
    val aliases: List<String>,
    val focusId: String? = null,
    val settingId: String = target.name.lowercase(),
    val page: SettingsRootCategory? = null,
    val path: String? = null,
)

private fun settingsSearchIndex(): List<SettingsSearchEntry> = listOf(
    SettingsSearchEntry(
        settingId = "legacy.001",
        target = SettingsSearchTarget.INTERFACE_THEME,
        title = settingsDestinationCopy(SettingsSearchTarget.INTERFACE_THEME).title,
        subtitle = settingsDestinationCopy(SettingsSearchTarget.INTERFACE_THEME).summary,
        section = localizedString(R.string.settings_title, "设置"),
        aliases = listOf(
            "界面与主题", "外观与主题", "外观与动画", "外观设置", "外观", "界面", "主题",
            "ui预设", "md3", "miuix", "字体", "dpi", "动态图标", "应用图标", "开屏", "开屏壁纸",
            "文字粗细", "参与随机的壁纸", "图标", "皮肤", "动态取色", "自定义颜色", "主题色",
            "动态颜色", "语言", "应用字体", "本地字体", "导入字体", "自定义字体", "ttf", "otf",
            "界面缩放", "自定义壁纸", "相册壁纸", "material", "android", "安卓", "原生",
            "透明底栏", "磨砂玻璃", "毛玻璃", "液态玻璃", "改图标颜色", "夜间纯黑", "护眼黑", "改字体", "风格配方", "主题皮肤", "装扮",
        ),
    ),
    SettingsSearchEntry(
        settingId = "appearance.theme_skins",
        target = SettingsSearchTarget.APPEARANCE,
        title = "主题皮肤",
        subtitle = "在线皮肤库、本地皮肤包与剪贴板 JSON 导入",
        section = settingsDestinationCopy(SettingsSearchTarget.INTERFACE_THEME).title,
        aliases = listOf("主题皮肤", "皮肤", "装扮", "在线皮肤库", "导入皮肤", "剪贴板导入", "Skins", "Theme Skins", "佈景"),
    ),
    SettingsSearchEntry(
        settingId = "legacy.002",
        target = SettingsSearchTarget.HOME_FEED,
        title = localizedString(R.string.settings_search_legacy_002_title, "首页与推荐"),
        subtitle = localizedString(R.string.settings_search_legacy_002_summary, "首页卡片、推荐内容、动态和更新时间表"),
        section = localizedString(R.string.settings_title, "设置"),
        aliases = listOf("番剧影视更新时间表", "列表顶栏显示", "首页与推荐", "列表页顶栏折叠", "搜索顶栏", "收藏顶栏", "历史记录顶部栏", "稍后再看顶部栏", "列表顶部栏", "仅回顶显示", "上滑时显示", "首页", "推荐", "推荐流", "首页展示", "首页壁纸", "壁纸效果", "刷新数量", "动态栏位", "动态稍后再看", "动态稍后看", "动态历史", "动态顶栏", "追番时间表", "影视时间表", "电影时间线", "展示番剧影视时间表", "首页顶栏收起", "动态图片", "动态详情图片", "缩略图", "展开大图", "展开图片", "图文动态", "图片展示", "专注观赏", "无数字焦虑", "隐藏播放量", "隐藏点赞数", "纯净观赏")
    ),
    SettingsSearchEntry(
        settingId = "legacy.003",
        target = SettingsSearchTarget.NAVIGATION,
        title = settingsDestinationCopy(SettingsSearchTarget.NAVIGATION).title,
        subtitle = settingsDestinationCopy(SettingsSearchTarget.NAVIGATION).summary,
        section = localizedString(R.string.settings_title, "设置"),
        aliases = listOf("导航与标签", "导航布局", "导航", "底栏", "底部栏", "顶部标签", "顶部标签页", "首页搜索框", "全局顶栏显示", "首页顶栏显示", "仅回顶显示", "仅收起标签", "全部收起", "始终显示", "首页顶栏收起", "顶栏收起", "标签排序", "平板侧边栏", "侧边导航栏", "底栏顺序", "底栏项目", "底栏搜索入口", "搜索入口", "悬浮搜索", "搜索分类", "搜索分类顺序", "搜索页展示", "大家都在搜", "搜索发现", "搜索框推荐词", "搜索框默认词", "个性化搜索推荐", "搜索推荐词", "搜索联想词", "搜索建议")
    ),
    SettingsSearchEntry(
        settingId = "legacy.004",
        target = SettingsSearchTarget.PLAYBACK_QUALITY,
        title = settingsDestinationCopy(SettingsSearchTarget.PLAYBACK_QUALITY).title,
        subtitle = settingsDestinationCopy(SettingsSearchTarget.PLAYBACK_QUALITY).summary,
        section = localizedString(R.string.settings_title, "设置"),
        aliases = listOf(
            "播放与画质", "播放设置", "播放", "解码", "画质", "音质", "默认画质", "默认音质",
            "Hi-Res", "杜比", "最高画质", "自动最高画质", "省流量", "定向流量", "字幕", "倍速",
            "自动连播", "动态环境光", "环境光", "光晕", "ambient", "ambilight",
            "声音忽大忽小", "音量均衡", "响度均衡", "定时淡出", "渐弱淡出", "助眠", "黑胶", "播放配方",
        )
    ),
    SettingsSearchEntry(
        settingId = "legacy.005",
        target = SettingsSearchTarget.FULLSCREEN_GESTURE,
        title = localizedString(R.string.pb_page_fullscreen, "全屏与手势"),
        subtitle = localizedString(R.string.settings_search_legacy_005_summary, "全屏方向、截图、锁定按钮、亮度、音量与进度手势"),
        section = localizedString(R.string.settings_title, "设置"),
        aliases = listOf(
            "全屏", "全屏方向", "自动横竖屏", "锁定按钮", "截图", "截图按钮", "应用内截图",
            "应用内干净截图", "手选区域", "区域截图", "三指截图", "亮度", "音量", "进度手势", "手势",
            "长按锁倍速", "双指倍速", "双指调速", "台词明信片",
        )
    ),
    SettingsSearchEntry(
        settingId = "legacy.006",
        target = SettingsSearchTarget.INTERACTION_COMMENT,
        title = localizedString(R.string.pb_jump_comments, "互动与评论"),
        subtitle = localizedString(R.string.settings_search_legacy_006_summary, "评论显示、点赞收藏、视频简介和笔记"),
        section = localizedString(R.string.settings_title, "设置"),
        aliases = listOf("互动与评论", "互动", "评论", "楼中楼", "评论楼中楼", "评论检测", "发评反诈", "评论发送检测", "评论装扮", "个性装扮", "视频详情评论数", "评论标签数量", "简介评论数量", "ai总结", "视频总结", "双击点赞", "收藏", "收藏夹", "快速收藏", "点按收藏", "收藏点按", "默认收藏夹", "视频简介", "简介默认展开", "视频笔记", "显示视频笔记", "默认折叠视频笔记", "笔记折叠", "视频标签", "视频标签大小", "标签大小", "标签紧凑", "标签更小", "tag")
    ),
    SettingsSearchEntry(
        settingId = "legacy.007",
        target = SettingsSearchTarget.INTERACTION_COMMENT,
        title = settingItemTitle("playback.comment_ip_location_enabled"),
        subtitle = localizedString(R.string.settings_search_legacy_007_summary, "在评论时间旁显示 IP 归属地，默认开启；部分评论没有属地数据"),
        section = localizedString(R.string.settings_title, "设置"),
        aliases = listOf("IP属地", "IP归属地", "显示IP", "评论地区", "评论定位"),
        focusId = SettingsSearchFocusIds.PLAYBACK_INTERACTION,
    ),
    SettingsSearchEntry(
        settingId = "legacy.013",
        target = SettingsSearchTarget.INTERACTION_COMMENT,
        title = settingItemTitle("playback.comment_sex_enabled"),
        subtitle = localizedString(R.string.w16a_sdesc_show_sex, "在评论和 UP 主页的 IP 归属地后显示性别；未公开性别的用户不显示"),
        section = localizedString(R.string.settings_title, "设置"),
        aliases = listOf("显示性别", "评论性别", "性别", "男女", "男女性别", "IP后面显示性别"),
        focusId = SettingsSearchFocusIds.PLAYBACK_INTERACTION,
    ),
    SettingsSearchEntry(
        settingId = "legacy.008",
        target = SettingsSearchTarget.INTERACTION_COMMENT,
        title = localizedString(R.string.settings_search_legacy_008_title, "完整评论时间"),
        subtitle = localizedString(R.string.pb_comment_time_subtitle, "显示年月日和时分秒；关闭后显示“多久前”"),
        section = localizedString(R.string.settings_title, "设置"),
        aliases = listOf("详细评论时间显示", "评论时间", "详细评论时间", "评论发布时间", "完整时间", "绝对时间"),
        focusId = SettingsSearchFocusIds.PLAYBACK_INTERACTION,
    ),
    SettingsSearchEntry(
        settingId = "legacy.009",
        target = SettingsSearchTarget.DATA_BACKUP,
        title = settingsDestinationCopy(SettingsSearchTarget.DATA_BACKUP).title,
        subtitle = settingsDestinationCopy(SettingsSearchTarget.DATA_BACKUP).summary,
        section = localizedString(R.string.settings_title, "设置"),
        aliases = listOf("存储与备份", "下载与备份", "数据与备份", "数据", "备份", "设置分享", "webdav", "云备份", "下载位置", "下载目录", "清除缓存", "清缓存", "缓存")
    ),
    SettingsSearchEntry(
        settingId = "legacy.010",
        target = SettingsSearchTarget.PRIVACY_PERMISSION,
        title = settingsDestinationCopy(SettingsSearchTarget.PRIVACY_PERMISSION).title,
        subtitle = settingsDestinationCopy(SettingsSearchTarget.PRIVACY_PERMISSION).summary,
        section = localizedString(R.string.settings_title, "设置"),
        aliases = listOf("隐私与权限", "阅读与观看统计", "阅读统计", "观看统计", "我的回顾", "回顾", "隐私", "无痕", "权限", "权限管理", "黑名单", "屏蔽", "拉黑", "遥测", "数据收集", "崩溃报告", "使用统计", "收集信息", "关闭遥测", "Firebase")
    ),
    SettingsSearchEntry(
        settingId = "legacy.011",
        target = SettingsSearchTarget.DIAGNOSTICS,
        title = settingsDestinationCopy(SettingsSearchTarget.DIAGNOSTICS).title,
        subtitle = settingsDestinationCopy(SettingsSearchTarget.DIAGNOSTICS).summary,
        section = localizedString(R.string.settings_title, "设置"),
        page = SettingsRootCategory.SYSTEM_ABOUT,
        aliases = listOf(
            "问题排查",
            "诊断与日志",
            "记录崩溃信息",
            "详细运行日志",
            "记录播放问题",
            "画质切换失败时提示",
            "诊断与开发",
            "诊断",
            "开发",
            "崩溃追踪",
            "崩溃日志",
            "闪退",
            "卡死",
            "无响应",
            "anr",
            "native崩溃",
            "native crash",
            "oom",
            "内存不足",
            "系统杀进程",
            "进程退出原因",
            "使用情况统计",
            "增强诊断日志",
            "详细日志",
            "性能诊断",
            "隐私脱敏",
            "播放器诊断日志",
            "画质降档诊断弹窗",
            "降档弹窗",
            "仅提示一次",
            "仅弹窗一次",
            "导出日志",
            "日志",
        )
    ),
    SettingsSearchEntry(
        settingId = "legacy.012",
        target = SettingsSearchTarget.ABOUT_SUPPORT,
        title = settingsDestinationCopy(SettingsSearchTarget.ABOUT_SUPPORT).title,
        subtitle = settingsDestinationCopy(SettingsSearchTarget.ABOUT_SUPPORT).summary,
        section = localizedString(R.string.settings_title, "设置"),
        aliases = listOf("SHA-256", "provenance", "安装包来源验证", "版本来源", "关于与支持", "帮助与关于", "关于", "支持", "版本", "更新", "开源", "发布渠道", "小贴士", "默认打开链接", "telegram", "twitter", "捐赠", "打赏")
    ),
    SettingsSearchEntry(
        settingId = "legacy.014",
        target = SettingsSearchTarget.PLAYBACK,
        title = settingsDestinationCopy(SettingsSearchTarget.PLAYBACK).title,
        subtitle = localizedString(R.string.w16a_srch_pb_sub, "解码、手势、后台播放"),
        section = settingsDestinationCopy(SettingsSearchTarget.PLAYBACK).title,
        aliases = listOf(
            "记录播放问题",
            "记住上次倍速",
            "画质切换失败时提示",
            "点竖屏视频直接全屏",
            "打开应用直接刷视频",
            "状态栏背景模糊",
            "浏览评论时缩小视频",
            "底部视频入口",
            "重新打开后继续播放",
            "倍速提示背景深浅",
            "播放",
            "解码",
            "硬件解码",
            "编码",
            "avc",
            "hevc",
            "播放速度",
            "倍速",
            "默认播放速度",
            "倍速列表",
            "长按倍速",
            "长按临时加速",
            "记忆上次播放速度",
            "续播",
            "续播弹窗",
            "刚刚看过",
            "看过视频定位",
            "UP主页定位",
            "自动连播",
            "自动播放下一个",
            "连续播放",
            "列表连续播放",
            "收藏夹连续播放",
            "播放顺序",
            "随机播放",
            "顺序播放",
            "后台播放",
            "后台播放模式",
            "离开播放页后停止",
            "停止播放",
            "音频焦点",
            "听视频",
            "画中画",
            "pip",
            "小窗",
            "自动进入画中画",
            "自动进入全屏",
            "自动退出全屏",
            "全屏",
            "全屏方向",
            "固定全屏比例",
            "横屏适配",
            "平板评论区宽度",
            "评论区宽度",
            "楼中楼",
            "评论楼中楼",
            "评论检测",
            "发评反诈",
            "评论发送检测",
            "评论装扮",
            "个性装扮",
            "评论区个性装扮",
            "图片长按保存",
            "长按保存图片",
            "查看图片保存",
            "图片3D翻页",
            "图片翻页动画",
            "图片平面横滑",
            "播放页隐藏状态栏",
            "隐藏状态栏",
            "状态栏",
            "自动横竖屏",
            "自动旋转",
            "全屏手势反向",
            "锁定按钮",
            "截图按钮",
            "应用内干净截图",
            "应用内截图",
            "三指下滑截图",
            "右上角双指长按",
            "截图触发方式",
            "截图范围",
            "手选区域",
            "区域截图",
            "全屏显示时间",
            "全屏显示电量",
            "互动按钮",
            "观看人数",
            "底部进度条",
            "播放器缩小策略",
            "上滑隐藏播放器",
            "暂停时缩小",
            "暂停评论缩小",
            "缩小后自动暂停",
            "自动暂停",
            "竖屏上滑进入全屏",
            "中部滑动切换全屏",
            "亮度",
            "音量",
            "系统亮度",
            "左右侧滑动",
            "双击点赞",
            "ai总结",
            "ai 总结",
            "视频总结",
            "总结",
            "字幕",
            "自动启用字幕",
            "最高画质",
            "默认画质",
            "无线网络默认画质",
            "流量默认画质",
            "默认音质",
            "Hi-Res",
            "杜比音质",
            "省流量模式",
            "定向流量",
            "b站定向流量",
            "详细统计信息",
            "播放器诊断日志",
            "画质降档诊断弹窗",
            "降档弹窗",
            "高画质不可用弹窗",
            "仅提示一次",
            "仅弹窗一次",
            "点击视频直接播放",
            "视频简介",
            "默认展开视频简介",
            "简介默认展开",
            "视频标签",
            "视频标签大小",
            "标签大小",
            "标签紧凑",
            "标签更小",
            "tag",
            "手势",
        )
    ),
    SettingsSearchEntry(
        settingId = "legacy.015",
        target = SettingsSearchTarget.BOTTOM_BAR,
        title = settingsDestinationCopy(SettingsSearchTarget.BOTTOM_BAR).title,
        subtitle = localizedString(R.string.w16a_srch_nav_sub, "底栏、顶部标签、平板侧边栏"),
        section = settingsDestinationCopy(SettingsSearchTarget.BOTTOM_BAR).title,
        aliases = listOf(
            "导航",
            "导航设置",
            "底栏",
            "标签栏",
            "导航栏",
            "tab",
            "顶部标签",
            "顶部标签页",
            "首页搜索框",
            "首页顶栏收起",
            "顶栏收起",
            "侧边导航栏",
            "侧边栏",
            "平板导航",
            "底部导航",
            "底部栏",
            "底栏顺序",
            "底栏图标",
            "底栏文字",
            "底栏项目",
            "底栏隐藏",
            "底栏显示",
            "悬浮底栏",
        )
    ),
    SettingsSearchEntry(
        settingId = "privacy.login_activity",
        target = SettingsSearchTarget.LOGIN_ACTIVITY,
        title = settingsDestinationCopy(SettingsSearchTarget.LOGIN_ACTIVITY).title,
        subtitle = settingsDestinationCopy(SettingsSearchTarget.LOGIN_ACTIVITY).summary,
        section = settingsDestinationCopy(SettingsSearchTarget.PRIVACY_PERMISSION).title,
        aliases = listOf("登录设备", "登录记录", "登录历史", "登录IP", "登录地区", "登录时间", "账号安全"),
    ),
    SettingsSearchEntry(
        settingId = "privacy.space_visibility",
        target = SettingsSearchTarget.SPACE_PRIVACY,
        title = settingsDestinationCopy(SettingsSearchTarget.SPACE_PRIVACY).title,
        subtitle = settingsDestinationCopy(SettingsSearchTarget.SPACE_PRIVACY).summary,
        section = settingsDestinationCopy(SettingsSearchTarget.PRIVACY_PERMISSION).title,
        aliases = listOf("空间隐私", "公开范围", "公开收藏", "公开追番", "公开点赞", "公开投币", "关注列表", "粉丝列表", "学校信息"),
    ),
    SettingsSearchEntry(
        settingId = "legacy.016",
        target = SettingsSearchTarget.PERMISSION,
        title = settingsDestinationCopy(SettingsSearchTarget.PERMISSION).title,
        subtitle = settingsDestinationCopy(SettingsSearchTarget.PERMISSION).summary,
        section = settingsDestinationCopy(SettingsSearchTarget.PRIVACY_PERMISSION).title,
        aliases = listOf("发送通知", "权限", "存储权限", "通知权限", "相册权限", "文件权限", "系统设置权限")
    ),
    SettingsSearchEntry(
        settingId = "legacy.017",
        target = SettingsSearchTarget.MESSAGE_NOTIFICATION,
        title = settingsDestinationCopy(SettingsSearchTarget.MESSAGE_NOTIFICATION).title,
        subtitle = localizedString(R.string.w16a_srch_msg_sub, "后台检查私信、互动消息、关注更新与开播提醒"),
        section = settingsDestinationCopy(SettingsSearchTarget.PRIVACY_PERMISSION).title,
        aliases = listOf("保持后台运行", "消息通知", "后台通知", "私信通知", "私信", "回复我的", "@我", "收到的赞", "系统通知", "开播提醒", "关注更新", "新消息提醒", "常驻后台", "后台消息", "通知")
    ),
    SettingsSearchEntry(
        settingId = "custom_push.settings",
        target = SettingsSearchTarget.CUSTOM_PUSH,
        title = settingsDestinationCopy(SettingsSearchTarget.CUSTOM_PUSH).title,
        subtitle = settingsDestinationCopy(SettingsSearchTarget.CUSTOM_PUSH).summary,
        section = settingsDestinationCopy(SettingsSearchTarget.MESSAGE_NOTIFICATION).title,
        aliases = listOf("自建推送", "远程推送", "服务器推送", "UnifiedPush", "ntfy", "Sunup", "FCM", "无状态中转", "推送加密", "AES", "推送密钥", "Endpoint", "Apple Push", "APNs", "Worker"),
    ),
    SettingsSearchEntry(
        settingId = "legacy.018",
        target = SettingsSearchTarget.BLOCKED_LIST,
        title = settingsDestinationCopy(SettingsSearchTarget.BLOCKED_LIST).title,
        subtitle = settingsDestinationCopy(SettingsSearchTarget.BLOCKED_LIST).summary,
        section = settingsDestinationCopy(SettingsSearchTarget.PRIVACY_PERMISSION).title,
        aliases = listOf("黑名单", "屏蔽", "up", "拉黑", "屏蔽up", "已屏蔽up", "屏蔽用户")
    ),
    SettingsSearchEntry(
        settingId = "privacy.comment_fraud_history",
        target = SettingsSearchTarget.PRIVACY_PERMISSION,
        title = localizedString(R.string.w8s_cf_title_checks, "评论检查记录"),
        subtitle = localizedString(R.string.privacy_comment_check_history_summary, "查看已发评论及其显示状态"),
        section = settingsDestinationCopy(SettingsSearchTarget.PRIVACY_PERMISSION).title,
        page = SettingsRootCategory.PRIVACY_PERMISSION,
        aliases = listOf("评论检查记录", "发评反诈记录", "评论历史检测", "阴影屏蔽记录")
    ),
    SettingsSearchEntry(
        settingId = "legacy.019",
        target = SettingsSearchTarget.SETTINGS_SHARE,
        title = settingsDestinationCopy(SettingsSearchTarget.SETTINGS_SHARE).title,
        subtitle = localizedString(R.string.w16a_srch_share_sub, "把可分享的设置导出给他人，或从文件一键导入"),
        section = localizedString(R.string.settings_group_backup_cache, "备份与缓存"),
        aliases = listOf("设置分享", "分享设置", "导入", "导出", "json", "配置分享", "设置包", "备份设置", "恢复设置")
    ),
    SettingsSearchEntry(
        settingId = "legacy.020",
        target = SettingsSearchTarget.WEBDAV_BACKUP,
        title = settingsDestinationCopy(SettingsSearchTarget.WEBDAV_BACKUP).title,
        subtitle = localizedString(R.string.w16a_srch_webdav_sub, "把设置和插件配置备份到自己的云盘并随时恢复"),
        section = localizedString(R.string.settings_group_backup_cache, "备份与缓存"),
        aliases = listOf("云端文件夹", "每天自动备份", "刷新备份列表", "webdav", "云备份", "备份", "恢复", "自动备份", "测试连接", "远端目录", "服务器", "用户名")
    ),
    SettingsSearchEntry(
        settingId = "legacy.021",
        target = SettingsSearchTarget.DOWNLOAD_PATH,
        title = settingsDestinationCopy(SettingsSearchTarget.DOWNLOAD_PATH).title,
        subtitle = settingsDestinationCopy(SettingsSearchTarget.DOWNLOAD_PATH).summary,
        section = localizedString(R.string.settings_group_backup_cache, "备份与缓存"),
        aliases = listOf("下载", "目录", "路径", "导出目录", "下载目录", "存储位置", "文件夹")
    ),
    SettingsSearchEntry(
        settingId = "legacy.022",
        target = SettingsSearchTarget.IMAGE_SAVE_PATH,
        title = settingsDestinationCopy(SettingsSearchTarget.IMAGE_SAVE_PATH).title,
        subtitle = localizedString(R.string.w16a_srch_img_path_sub, "选择动态图片、头像和评论图片保存目录"),
        section = localizedString(R.string.settings_group_backup_cache, "备份与缓存"),
        aliases = listOf("图片保存", "保存目录", "保存位置", "相册", "图片目录", "图片文件夹", "动态图片", "头像保存", "bili")
    ),
    SettingsSearchEntry(
        settingId = "legacy.023",
        target = SettingsSearchTarget.CLEAR_CACHE,
        title = settingsDestinationCopy(SettingsSearchTarget.CLEAR_CACHE).title,
        subtitle = settingsDestinationCopy(SettingsSearchTarget.CLEAR_CACHE).summary,
        section = localizedString(R.string.settings_group_backup_cache, "备份与缓存"),
        aliases = listOf(
            "缓存",
            "清理",
            "释放空间",
            "清缓存",
            "删除缓存",
            "空间清理",
            "自动清理",
            "每周清理",
            "每月清理",
            "缓存容量",
            "缓存上限",
            "容量上限",
            "5gb",
            "自动清理阈值",
        )
    ),
    SettingsSearchEntry(
        settingId = "legacy.024",
        target = SettingsSearchTarget.PLUGINS,
        title = settingsDestinationCopy(SettingsSearchTarget.PLUGINS).title,
        subtitle = settingsDestinationCopy(SettingsSearchTarget.PLUGINS).summary,
        section = localizedString(R.string.settings_category_plugins_title, "插件中心"),
        aliases = listOf("插件", "扩展", "json", "脚本", "规则", "屏蔽规则")
    ),
    SettingsSearchEntry(
        settingId = "plugins.${com.android.purebilibili.core.plugin.BuiltinPluginIds.FEED_FILTER}",
        target = SettingsSearchTarget.PLUGINS,
        focusId = "plugins.${com.android.purebilibili.core.plugin.BuiltinPluginIds.FEED_FILTER}",
        title = localizedString(R.string.w15_ff_plugin_name, "内容过滤"),
        subtitle = localizedString(R.string.w15_ff_plugin_desc, "统一过滤广告推广、标题党、跨页面屏蔽词、弹幕用户与同传高亮"),
        section = localizedString(R.string.settings_category_plugins_title, "插件中心"),
        aliases = listOf(
            "内容过滤",
            "去广告",
            "去广告增强",
            "广告过滤",
            "商业合作",
            "标题党",
            "UP主拉黑",
            "拉黑UP主",
            "弹幕增强",
            "弹幕屏蔽",
            "同传高亮",
            "同传弹幕",
            "弹幕用户屏蔽",
            "推荐过滤",
            "推荐流过滤",
            "信息流过滤",
            "屏蔽标签",
            "视频标签屏蔽",
            "标签屏蔽",
            "屏蔽分区",
            "分区屏蔽",
            "标题屏蔽",
            "标题关键词",
            "最小时长",
            "最小播放量",
            "点赞率",
            "最小点赞率",
            "白名单",
            "已关注豁免",
            "热门过滤",
            "排行榜过滤",
            "搜索过滤",
            "过滤历史",
        )
    ),
    SettingsSearchEntry(
        settingId = "legacy.025",
        target = SettingsSearchTarget.EXPORT_LOGS,
        title = settingsDestinationCopy(SettingsSearchTarget.EXPORT_LOGS).title,
        subtitle = localizedString(R.string.w16a_srch_logs_sub, "导出已脱敏的运行记录，用于反馈和排查问题"),
        section = localizedString(R.string.settings_section_developer, "问题排查"),
        aliases = listOf(
            "日志",
            "log",
            "logs",
            "反馈",
            "诊断",
            "导出log",
            "导出日志",
            "分享日志",
            "播放器日志",
            "崩溃日志",
            "闪退日志",
            "anr日志",
            "进程退出记录",
            "问题反馈",
        )
    ),
    SettingsSearchEntry(
        settingId = "legacy.026",
        target = SettingsSearchTarget.OPEN_SOURCE_LICENSES,
        title = settingsDestinationCopy(SettingsSearchTarget.OPEN_SOURCE_LICENSES).title,
        subtitle = settingsDestinationCopy(SettingsSearchTarget.OPEN_SOURCE_LICENSES).summary,
        section = localizedString(R.string.w16a_srch_app_info, "应用信息"),
        aliases = listOf("license", "许可证", "开源协议")
    ),
    SettingsSearchEntry(
        settingId = "legacy.027",
        target = SettingsSearchTarget.OPEN_SOURCE_HOME,
        title = settingsDestinationCopy(SettingsSearchTarget.OPEN_SOURCE_HOME).title,
        subtitle = settingsDestinationCopy(SettingsSearchTarget.OPEN_SOURCE_HOME).summary,
        section = localizedString(R.string.w16a_srch_app_info, "应用信息"),
        aliases = listOf("github", "git", "仓库", "源码")
    ),
    SettingsSearchEntry(
        settingId = "legacy.028",
        target = SettingsSearchTarget.CHECK_UPDATE,
        title = settingsDestinationCopy(SettingsSearchTarget.CHECK_UPDATE).title,
        subtitle = settingsDestinationCopy(SettingsSearchTarget.CHECK_UPDATE).summary,
        section = localizedString(R.string.w16a_srch_app_info, "应用信息"),
        aliases = listOf("更新渠道", "更新", "升级", "新版本", "检查", "自动检查更新", "版本更新", "检测渠道", "测试版", "正式版", "预发布", "beta", "稳定版")
    ),
    SettingsSearchEntry(
        settingId = "legacy.029",
        target = SettingsSearchTarget.VIEW_RELEASE_NOTES,
        title = settingsDestinationCopy(SettingsSearchTarget.VIEW_RELEASE_NOTES).title,
        subtitle = settingsDestinationCopy(SettingsSearchTarget.VIEW_RELEASE_NOTES).summary,
        section = localizedString(R.string.w16a_srch_app_info, "应用信息"),
        aliases = listOf("更新日志", "changelog", "版本说明", "本次更新", "更新预览", "更新要点")
    ),
    SettingsSearchEntry(
        settingId = "legacy.030",
        target = SettingsSearchTarget.REPLAY_ONBOARDING,
        title = settingsDestinationCopy(SettingsSearchTarget.REPLAY_ONBOARDING).title,
        subtitle = settingsDestinationCopy(SettingsSearchTarget.REPLAY_ONBOARDING).summary,
        section = localizedString(R.string.w16a_srch_app_info, "应用信息"),
        aliases = listOf("新手引导", "教程", "引导", "使用须知", "用户协议")
    ),
    SettingsSearchEntry(
        settingId = "legacy.031",
        target = SettingsSearchTarget.TIPS,
        title = settingsDestinationCopy(SettingsSearchTarget.TIPS).title,
        subtitle = settingsDestinationCopy(SettingsSearchTarget.TIPS).summary,
        section = localizedString(R.string.settings_group_help_tools, "帮助与工具"),
        aliases = listOf("贴士", "技巧", "帮助", "隐藏操作", "摸鱼模式", "空降助手", "自动连播", "自动横竖屏", "配方引导", "玩法引导", "快速配方", "隐藏手感", "关闭配方")
    ),
    SettingsSearchEntry(
        target = SettingsSearchTarget.KEYBOARD_SHORTCUTS,
        title = settingsDestinationCopy(SettingsSearchTarget.KEYBOARD_SHORTCUTS).title,
        subtitle = settingsDestinationCopy(SettingsSearchTarget.KEYBOARD_SHORTCUTS).summary,
        section = localizedString(R.string.settings_group_help_tools, "帮助与工具"),
        aliases = listOf("快捷键", "键盘", "键鼠", "鼠标右键", "外接键盘", "Ctrl", "touchpad", "keyboard")
    ),
    SettingsSearchEntry(
        target = SettingsSearchTarget.GAMEPAD_CONTROL,
        title = settingsDestinationCopy(SettingsSearchTarget.GAMEPAD_CONTROL).title,
        subtitle = settingsDestinationCopy(SettingsSearchTarget.GAMEPAD_CONTROL).summary,
        section = localizedString(R.string.settings_title, "设置"),
        aliases = listOf(
            "手柄", "手柄控制", "手柄操控", "游戏手柄", "外接手柄",
            "xbox", "playstation", "ps", "ps4", "ps5", "dualsense", "dualshock",
            "switch", "nintendo", "joycon", "joy-con", "gamepad", "controller",
            "自定义键位", "键位映射", "提示栏", "隐藏提示栏", "底部提示栏",
            "隐藏底部键位", "隐藏底部显示键位", "虚拟光标", "摇杆", "死区", "灵敏度", "互换确认返回",
        )
    ),
    SettingsSearchEntry(
        settingId = "gamepad.hide_bottom_key_hints",
        target = SettingsSearchTarget.GAMEPAD_CONTROL,
        title = localizedString(R.string.w8s_gp_hide_hud_title, "隐藏底部键位显示"),
        subtitle = localizedString(R.string.w16a_srch_gp_hints_sub, "开启后隐藏屏幕底部的手柄键位提示栏，使用中也可按快捷键随时切换"),
        section = settingsDestinationCopy(SettingsSearchTarget.GAMEPAD_CONTROL).title,
        aliases = listOf(
            "隐藏底部显示键位", "隐藏底部键位", "隐藏底部键位提示", "隐藏键位提示",
            "隐藏提示栏", "关闭底部提示栏", "底部键位", "手柄提示栏", "HUD",
        ),
    ),
    SettingsSearchEntry(
        settingId = "legacy.032",
        target = SettingsSearchTarget.OPEN_LINKS,
        title = settingsDestinationCopy(SettingsSearchTarget.OPEN_LINKS).title,
        subtitle = settingsDestinationCopy(SettingsSearchTarget.OPEN_LINKS).summary,
        section = localizedString(R.string.settings_group_help_tools, "帮助与工具"),
        aliases = listOf("链接", "默认打开", "deep link")
    ),
    SettingsSearchEntry(
        settingId = "legacy.033",
        target = SettingsSearchTarget.DONATE,
        title = settingsDestinationCopy(SettingsSearchTarget.DONATE).title,
        subtitle = settingsDestinationCopy(SettingsSearchTarget.DONATE).summary,
        section = localizedString(R.string.onboarding_official_channels, "官方渠道"),
        aliases = listOf("打赏", "赞助", "支持")
    ),
    SettingsSearchEntry(
        settingId = "legacy.034",
        target = SettingsSearchTarget.TELEGRAM,
        title = settingsDestinationCopy(SettingsSearchTarget.TELEGRAM).title,
        subtitle = settingsDestinationCopy(SettingsSearchTarget.TELEGRAM).summary,
        section = localizedString(R.string.onboarding_official_channels, "官方渠道"),
        aliases = listOf("telegram", "tg", "频道", "交流群", "bilipai666", "bilipai888")
    ),
    SettingsSearchEntry(
        settingId = "legacy.035",
        target = SettingsSearchTarget.TWITTER,
        title = settingsDestinationCopy(SettingsSearchTarget.TWITTER).title,
        subtitle = settingsDestinationCopy(SettingsSearchTarget.TWITTER).summary,
        section = localizedString(R.string.onboarding_official_channels, "官方渠道"),
        aliases = listOf("twitter", "x", "推特")
    ),
    SettingsSearchEntry(
        settingId = "legacy.036",
        target = SettingsSearchTarget.DISCLAIMER,
        title = settingsDestinationCopy(SettingsSearchTarget.DISCLAIMER).title,
        subtitle = settingsDestinationCopy(SettingsSearchTarget.DISCLAIMER).summary,
        section = localizedString(R.string.onboarding_official_channels, "官方渠道"),
        aliases = listOf("声明", "发布渠道", "安全")
    ),
    SettingsSearchEntry(
        settingId = "legacy.037",
        target = SettingsSearchTarget.APPEARANCE,
        title = localizedString(R.string.appearance_custom_theme_color_title, "自定义主题颜色"),
        subtitle = localizedString(R.string.w16a_srch_custom_clr_sub, "使用取色器、输入色值或选择预设颜色"),
        section = settingsDestinationCopy(SettingsSearchTarget.APPEARANCE).title,
        aliases = listOf("自定义md3颜色", "自定义颜色", "md3颜色", "主题色", "hex", "material you"),
        focusId = "appearance_theme_color",
    ),
    SettingsSearchEntry(
        settingId = "appearance.dark_theme_schedule",
        target = SettingsSearchTarget.APPEARANCE,
        title = localizedString(R.string.appearance_dark_schedule_title, "定时深色模式"),
        subtitle = localizedString(R.string.w16a_srch_dark_sched_sub, "自选开始和结束时间，支持跨午夜自动切换"),
        section = settingsDestinationCopy(SettingsSearchTarget.APPEARANCE).title,
        aliases = listOf("自动深色", "夜间模式", "深色时间", "定时夜间", "深色定时"),
        focusId = "appearance.dark_theme_schedule",
    ),
    SettingsSearchEntry(
        settingId = "legacy.038",
        target = SettingsSearchTarget.APPEARANCE,
        title = localizedString(R.string.w16a_srch_style_mode, "界面风格与明暗模式"),
        subtitle = localizedString(R.string.w16a_srch_style_mode_sub, "切换界面风格、明暗模式、颜色来源和应用语言"),
        section = settingsDestinationCopy(SettingsSearchTarget.APPEARANCE).title,
        // 只保留本项专属别名；MD3 颜色/取色类词归「自定义 MD3 颜色」，避免重叠稀释精准度
        aliases = listOf("界面风格", "界面预设 / 主题模式", "界面预设", "主题模式", "深色风格", "应用语言", "语言"),
        focusId = SettingsSearchFocusIds.APPEARANCE_THEME
    ),
    SettingsSearchEntry(
        settingId = "legacy.039",
        target = SettingsSearchTarget.ANIMATION,
        title = localizedString(R.string.w15_ob_step_glass, "液态玻璃"),
        subtitle = localizedString(R.string.w16a_srch_lg_master_sub, "液态玻璃总开关，可在液态玻璃场景中分别控制各处效果"),
        section = settingsDestinationCopy(SettingsSearchTarget.ANIMATION).title,
        aliases = listOf(
            "安卓液态玻璃",
            "安卓原生液态玻璃",
            "全局液态玻璃",
            "评论区液态玻璃",
            "Android Native 液态玻璃",
            "顶部标签栏液态玻璃",
            "顶部 Dock 液态玻璃",
            "顶部dock栏液态玻璃",
            "首页搜索框液态玻璃",
            "底部导航栏液态玻璃",
            "底栏液态玻璃",
        ),
        focusId = SettingsSearchFocusIds.ANIMATION_VISUAL_EFFECTS
    ),
    SettingsSearchEntry(
        settingId = "legacy.040",
        target = SettingsSearchTarget.ANIMATION,
        title = localizedString(R.string.w16a_dir_card_blur, "卡片背景模糊"),
        subtitle = localizedString(R.string.w16a_srch_card_blur_sub, "独立控制视频卡片信息区的壁纸模糊"),
        section = settingsDestinationCopy(SettingsSearchTarget.ANIMATION).title,
        aliases = listOf("卡片毛玻璃", "卡片模糊", "磨砂卡片", "视频卡片毛玻璃"),
        focusId = "animation_glass_surfaces",
    ),
    SettingsSearchEntry(
        settingId = "legacy.041",
        target = SettingsSearchTarget.HOME_FEED,
        title = localizedString(R.string.w16a_dir_card_bg, "视频卡片背景"),
        subtitle = localizedString(R.string.w16a_srch_card_tint_sub, "选择跟随取色或固定高斯模糊"),
        section = settingsDestinationCopy(SettingsSearchTarget.HOME_FEED).title,
        aliases = listOf("卡片跟随背景变色", "卡片动态取色", "壁纸取色", "封面取色", "固定高斯模糊"),
        focusId = "home_wallpaper",
    ),
    SettingsSearchEntry(
        settingId = "legacy.042",
        target = SettingsSearchTarget.APPEARANCE,
        title = localizedString(R.string.w16a_srch_refresh_rate, "屏幕刷新率"),
        subtitle = localizedString(R.string.w16a_srch_refresh_rate_sub, "跟随系统自动调节，或手动选择设备支持的显示模式"),
        section = settingsDestinationCopy(SettingsSearchTarget.APPEARANCE).title,
        aliases = listOf("屏幕帧率", "刷新率", "高刷新率", "高刷", "帧率", "显示模式", "自动帧率"),
        focusId = "appearance_screen",
    ),
    SettingsSearchEntry(
        settingId = "legacy.043",
        target = SettingsSearchTarget.APPEARANCE,
        title = localizedString(R.string.w16a_srch_font_scale, "字体与显示大小"),
        subtitle = localizedString(R.string.w16a_srch_font_scale_sub, "分别调整文字大小、界面缩放和精细显示比例"),
        section = settingsDestinationCopy(SettingsSearchTarget.APPEARANCE).title,
        aliases = listOf("字体大小", "界面缩放", "dpi", "显示与排版", "应用内dpi", "缩放"),
        focusId = SettingsSearchFocusIds.APPEARANCE_DISPLAY
    ),
    SettingsSearchEntry(
        settingId = "legacy.044",
        target = SettingsSearchTarget.APPEARANCE,
        title = localizedString(R.string.w16a_srch_splash_anim, "启动壁纸与动画"),
        subtitle = localizedString(R.string.w16a_srch_splash_anim_sub, "选择启动壁纸和动画"),
        section = settingsDestinationCopy(SettingsSearchTarget.APPEARANCE).title,
        aliases = listOf("启动动画", "开屏壁纸 / 启动画面", "开屏壁纸", "自定义壁纸", "相册壁纸", "启动画面", "随机壁纸", "开屏图标遮罩动画", "图标遮罩动画", "显示开屏图标", "隐藏开屏图标", "开屏图标动画", "启动壁纸"),
        focusId = SettingsSearchFocusIds.APPEARANCE_SPLASH
    ),
    SettingsSearchEntry(
        settingId = "legacy.045",
        target = SettingsSearchTarget.ANIMATION,
        title = settingsDestinationCopy(SettingsSearchTarget.ANIMATION).title,
        subtitle = settingsDestinationCopy(SettingsSearchTarget.ANIMATION).summary,
        section = localizedString(R.string.settings_title, "设置"),
        aliases = listOf(
            "动画、振动与玻璃效果",
            "动画与振动",
            "返回时模糊背景",
            "加载占位动画",
            "动画与触感",
            "动画与效果 / 触感反馈 / 文字复制",
            "界面入场动画",
            "打开页面时淡入",
            "进场动画",
            "首页卡片淡入",
            "返回内容跟随进度",
            "视频返回跟手姿态",
            "视频返回跟手位移",
            "预见式返回最大进度",
            "返回预览幅度",
            "全屏滑动返回",
            "页面内右滑返回",
            "用当前画面过渡",
            "玻璃形变",
            "文字对比度",
            "页面切换动画",
            "淡入淡出",
            "四向滑动",
            "滑动淡入",
            "缩放淡入",
            "圆形揭示",
            "中心展开",
            "iOS 风格",
            "侧滑与视差",
            "一镜到底动画",
            "卡片展开动画",
            "系统动画",
            "首页动画强度",
            "动效与触感",
            "骨架呼吸动画",
            "骨架屏",
            "加载动画",
            "呼吸脉冲",
            "动画与效果",
            "触感反馈",
            "点按文字复制",
            "全局复制",
            "剪贴板",
            "动画设置",
            "页面动画",
            "玻璃效果",
            "返回过渡模糊",
            "Miuix 过渡模糊",
            "miuix模糊",
            "返回动画模糊",
        ),
        focusId = SettingsSearchFocusIds.ANIMATION_VISUAL_EFFECTS
    ),
    SettingsSearchEntry(
        settingId = "legacy.046",
        target = SettingsSearchTarget.HOME_FEED,
        title = localizedString(R.string.home_settings_section_list, "首页与列表"),
        subtitle = localizedString(R.string.w16a_srch_home_ui_sub, "展示样式、视频卡片排版、首页壁纸效果、推荐流卡片宽度"),
        section = settingsDestinationCopy(SettingsSearchTarget.HOME_FEED).title,
        aliases = listOf("推荐卡片宽度", "双指调整列数", "番剧影视更新时间表", "首页展示", "首页与列表", "展示样式", "网格列数", "双指缩放", "双指缩放网格列数", "捏合缩放", "缩放列数", "一键回顶", "回到顶部", "搜索回顶", "评论区回顶", "展示番剧影视时间表", "追番时间表", "影视时间表", "电影时间线", "首页壁纸", "首页壁纸效果", "原图壁纸", "壁纸模糊", "强模糊", "推荐流卡片宽度", "首页卡片宽度", "卡片宽度", "完整卡片", "完整标题", "完整内容", "紧凑排版", "统计信息贴封面", "UP主标识", "UP标识", "up主标识", "up标识", "UP主头像", "UP头像", "up主头像", "up头像", "隐藏头像", "发布时间", "上传时间", "隐藏发布时间", "去掉发布时间", "编辑资料", "编辑资料按钮", "隐藏编辑资料", "修改资料"),
        focusId = SettingsSearchFocusIds.HOME_OVERVIEW
    ),
    SettingsSearchEntry(
        settingId = "legacy.047",
        target = SettingsSearchTarget.PLAYBACK,
        title = localizedString(R.string.pb_page_decoder, "视频解码"),
        subtitle = localizedString(R.string.w16a_srch_codec_sub, "选择优先的视频编码，并设置无法播放时的备用编码"),
        section = settingsDestinationCopy(SettingsSearchTarget.PLAYBACK).title,
        aliases = listOf("硬件解码 / 编码偏好", "硬件解码", "首选编码", "次选编码", "hevc", "avc", "av1", "解码"),
        focusId = SettingsSearchFocusIds.PLAYBACK_DECODER
    ),
    SettingsSearchEntry(
        settingId = "legacy.048",
        target = SettingsSearchTarget.PLAYBACK,
        title = localizedString(R.string.pb_section_speed, "播放速度"),
        subtitle = localizedString(R.string.w16a_srch_speed_sub, "编辑播放器倍速列表、默认速度和长按临时加速"),
        section = settingsDestinationCopy(SettingsSearchTarget.PLAYBACK).title,
        aliases = listOf("记住上次倍速", "播放速度", "倍速", "倍速列表", "默认播放速度", "长按倍速", "长按临时加速", "记忆上次播放速度"),
        focusId = SettingsSearchFocusIds.PLAYBACK_SPEED
    ),
    SettingsSearchEntry(
        settingId = "legacy.049",
        target = SettingsSearchTarget.PLAYBACK,
        title = localizedString(R.string.pb_section_mini_bg, "小窗与后台"),
        subtitle = localizedString(R.string.w16a_srch_mini_bg_sub, "设置离开播放页后停止、后台继续、进入小窗，以及听视频默认界面与歌词样式"),
        section = settingsDestinationCopy(SettingsSearchTarget.PLAYBACK).title,
        aliases = listOf("点底部视频入口听视频", "听视频时自动隐藏标题", "重新打开后继续播放", "底部视频入口", "后台播放 / 画中画 / 小窗 / 歌词界面", "后台播放", "画中画", "pip", "小窗", "小窗画中画", "音频焦点", "自动进入画中画", "离开播放页后停止", "视频小横条", "听视频小横条", "听视频横条", "当前视频条", "点击小横条", "小横条跳转详情", "小横条跳转听视频", "now playing", "听视频界面", "播客随听", "专辑封面", "纯歌词页", "无唱片歌词", "无唱片", "歌词界面", "听视频歌词", "沉浸歌词", "沉浸式歌词", "经典歌词", "逐字歌词", "逐字", "halcyon", "歌词样式"),
        focusId = SettingsSearchFocusIds.PLAYBACK_MINI_PLAYER
    ),
    SettingsSearchEntry(
        settingId = "legacy.050",
        target = SettingsSearchTarget.PLAYBACK,
        title = localizedString(R.string.pb_gesture_sens_title, "手势灵敏度"),
        subtitle = localizedString(R.string.w16a_srch_gesture_sens_sub, "调整进度、音量和亮度手势的响应速度"),
        section = settingsDestinationCopy(SettingsSearchTarget.PLAYBACK).title,
        aliases = listOf("手势灵敏度", "手势控制", "灵敏度"),
        focusId = SettingsSearchFocusIds.PLAYBACK_GESTURE
    ),
    SettingsSearchEntry(
        settingId = "legacy.051",
        target = SettingsSearchTarget.PLAYBACK,
        title = localizedString(R.string.w16a_srch_pb_content, "播放操作与内容显示"),
        subtitle = localizedString(R.string.w16a_srch_pb_content_sub, "自动播放、双击操作、字幕、弹幕和笔记"),
        section = settingsDestinationCopy(SettingsSearchTarget.PLAYBACK).title,
        aliases = listOf("双击快进或后退", "浏览评论时收起顶栏", "自动连播 / 跳过片头片尾 / 双击操作 / 弹幕 / 字幕 / 笔记", "自动连播", "自动播放下一个", "进入视频自动播放", "进入视频不要自动播放", "不要自动播放", "自动跳过片头片尾", "跳过片头", "跳过片尾", "跳过op", "跳过ed", "双击点赞", "双击跳转", "取消双击跳转", "关闭双击跳转", "双击快进", "双击后退", "快进秒数", "后退秒数", "关注点赞弹幕", "关注弹幕", "点赞弹幕", "三连弹幕", "弹幕屏蔽", "字幕", "自动启用字幕", "ai总结", "视频简介", "默认展开视频简介", "简介默认展开", "视频标签", "视频标签大小", "标签大小", "标签紧凑", "标签更小", "tag", "视频笔记", "显示视频笔记", "默认折叠视频笔记", "笔记折叠", "播放器缩小策略", "竖屏视频缩小", "竖屏评论区缩小", "评论上滑缩小播放器", "详情页控件随滚动隐藏", "详情页标签栏隐藏", "评论排序隐藏", "下滑隐藏详情控件", "回顶显示详情控件", "横屏视频缩小", "上滑隐藏播放器", "暂停时缩小", "暂停评论缩小", "缩小后自动暂停", "自动暂停", "相关推荐暂停", "点击视频直接播放"),
        focusId = SettingsSearchFocusIds.PLAYBACK_INTERACTION
    ),
    SettingsSearchEntry(
        settingId = "legacy.052",
        target = SettingsSearchTarget.PLAYBACK,
        title = localizedString(R.string.w16a_srch_fs_tablet, "全屏与大屏布局"),
        subtitle = localizedString(R.string.w16a_srch_fs_tablet_sub, "设置进入和退出全屏的方式，以及平板播放页布局"),
        section = settingsDestinationCopy(SettingsSearchTarget.PLAYBACK).title,
        aliases = listOf("浏览时缩小视频", "图片立体翻页", "状态栏背景模糊", "用模糊画面填充黑边", "精简播放按钮", "环境光省电模式", "显示已加载回复数", "进度条显示弹幕热度", "自动横竖屏 / 全屏方向 / 平板布局", "自动横竖屏", "自动旋转", "全屏方向", "固定全屏比例", "全屏手势反向", "自动进入全屏", "自动退出全屏", "横屏适配", "平板评论区宽度", "评论区宽度", "评论折叠数量", "评论回复预览", "评论预览数量", "楼中楼", "评论楼中楼", "楼中楼已加载数量", "已加载条数", "评论检测", "发评反诈", "评论发送检测", "评论装扮", "个性装扮", "评论区个性装扮", "图片长按保存", "长按保存图片", "查看图片保存", "播放页隐藏状态栏", "隐藏状态栏", "状态栏", "进度条峰值弹幕", "峰值弹幕", "弹幕热度曲线", "紧凑播放器控件", "紧凑布局", "紧凑控件", "隐藏分享", "隐藏顶栏分享", "顶栏分享", "播放器间距", "控件间距", "播放器控件布局"),
        focusId = SettingsSearchFocusIds.PLAYBACK_FULLSCREEN
    ),
    SettingsSearchEntry(
        settingId = "legacy.053",
        target = SettingsSearchTarget.PLAYBACK,
        title = localizedString(R.string.pb_section_network_quality, "网络与画质"),
        subtitle = localizedString(R.string.w16a_srch_net_q_sub, "自动最高画质、默认画质、默认音质、定向流量"),
        section = settingsDestinationCopy(SettingsSearchTarget.PLAYBACK).title,
        aliases = listOf("CDN", "播放线路", "网络与画质", "自动最高画质", "默认画质", "无线网络默认画质", "流量默认画质", "默认音质", "音质", "Hi-Res", "杜比音质", "跟随上次选择", "定向流量", "b站定向流量"),
        focusId = SettingsSearchFocusIds.PLAYBACK_NETWORK
    ),
    SettingsSearchEntry(
        settingId = "legacy.054",
        target = SettingsSearchTarget.PLAYBACK,
        title = localizedString(R.string.pb_title_data_saver_mode, "省流量模式"),
        subtitle = localizedString(R.string.w16a_srch_saver_sub, "限制视频画质；可另选降低封面清晰度"),
        section = settingsDestinationCopy(SettingsSearchTarget.PLAYBACK).title,
        aliases = listOf("省流量", "省流量模式", "节省流量"),
        focusId = SettingsSearchFocusIds.PLAYBACK_DATA_SAVER
    ),
    SettingsSearchEntry(
        settingId = "legacy.055",
        target = SettingsSearchTarget.PLAYBACK,
        title = localizedString(R.string.w16a_srch_debug_info, "播放信息与问题记录"),
        subtitle = localizedString(R.string.w16a_srch_debug_info_sub, "显示播放状态并记录黑屏、卡顿等问题的排查信息"),
        section = settingsDestinationCopy(SettingsSearchTarget.PLAYBACK).title,
        aliases = listOf("记录播放问题", "播放器诊断 / 统计信息", "播放器诊断日志", "详细统计信息", "调试", "日志"),
        focusId = SettingsSearchFocusIds.PLAYBACK_DEBUG
    ),
    SettingsSearchEntry(
        settingId = "legacy.056",
        target = SettingsSearchTarget.BOTTOM_BAR,
        title = localizedString(R.string.w16a_srch_dock_search, "底栏与搜索按钮"),
        subtitle = localizedString(R.string.w16a_srch_dock_search_sub, "底栏位置、图标动画和搜索按钮"),
        section = settingsDestinationCopy(SettingsSearchTarget.BOTTOM_BAR).title,
        aliases = listOf(
            "切换时放大图标",
            "底栏搜索按钮",
            "用底栏搜索当前列表",
            "悬浮底栏 / 搜索联动",
            "悬浮底栏",
            "底栏搜索",
            "底栏搜索联动",
            "搜索入口",
            "悬浮搜索",
            "导航图标交叉缩放",
            "图标放大缩小",
            "选中图标 1.10 倍",
            "视频小横条联动",
            "底栏收拢",
            "滚动时收成当前入口",
            "底栏圆形图标",
            "下滑收缩上滑展开",
            "列表精简搜索",
            "精简搜索",
            "隐藏列表搜索栏",
            "隐藏搜索栏",
            "收藏搜索",
            "历史搜索",
            "稍后看搜索",
            "稍后再看搜索",
            "页内搜索",
        ),
        focusId = SettingsSearchFocusIds.BOTTOM_BAR_BEHAVIOR
    ),
    SettingsSearchEntry(
        settingId = "legacy.057",
        target = SettingsSearchTarget.BOTTOM_BAR,
        title = localizedString(R.string.w16a_srch_dock_labels, "底栏显示与文字"),
        subtitle = localizedString(R.string.w16a_srch_dock_labels_sub, "底部导航、标签显示"),
        section = settingsDestinationCopy(SettingsSearchTarget.BOTTOM_BAR).title,
        aliases = listOf(
            "底栏显示模式 / 标签样式",
            "显示模式",
            "标签样式",
            "底栏显示模式",
            "底栏标签样式",
        ),
        focusId = SettingsSearchFocusIds.BOTTOM_BAR_DISPLAY
    ),
    SettingsSearchEntry(
        settingId = "legacy.058",
        target = SettingsSearchTarget.BOTTOM_BAR,
        title = localizedString(R.string.w16a_srch_top_tabs, "顶部标签管理"),
        subtitle = localizedString(R.string.w16a_srch_top_tabs_sub, "显示、隐藏和排序标签，并设置首页右上角按钮"),
        section = settingsDestinationCopy(SettingsSearchTarget.BOTTOM_BAR).title,
        aliases = listOf(
            "隐藏首页分类栏",
            "完全隐藏顶部标签",
            "隐藏顶部标签",
            "隐藏标签",
            "顶部标签",
            "顶部标签样式",
            "顶部标签管理",
            "标签排序",
            "标签显示",
            "推荐分类",
            "直播标签",
            "首页右上角",
            "首页右上角入口",
            "首页右上角消息",
            "消息入口",
            "设置图标",
            "右上角设置",
            "右上角消息",
        ),
        focusId = SettingsSearchFocusIds.BOTTOM_BAR_TOP_TABS
    ),
    SettingsSearchEntry(
        settingId = "legacy.059",
        target = SettingsSearchTarget.BOTTOM_BAR,
        title = localizedString(R.string.w16a_srch_cat_order, "搜索分类栏顺序"),
        subtitle = localizedString(R.string.w16a_srch_cat_order_sub, "调整搜索结果页顶部分类标签的显示顺序"),
        section = settingsDestinationCopy(SettingsSearchTarget.BOTTOM_BAR).title,
        aliases = listOf(
            "搜索分类",
            "搜索分类栏",
            "搜索分类顺序",
            "分类顺序",
            "搜索标签顺序",
            "搜索Tab",
            "搜索Tab顺序",
            "UP主分类",
            "搜索结果分类",
        ),
        focusId = SettingsSearchFocusIds.BOTTOM_BAR_SEARCH_TABS
    ),
    SettingsSearchEntry(
        settingId = "legacy.060",
        target = SettingsSearchTarget.BOTTOM_BAR,
        title = localizedString(R.string.w16a_srch_tab_rail, "平板侧边导航栏"),
        subtitle = localizedString(R.string.w16a_srch_tab_rail_sub, "设置平板上是否使用侧边栏以及是否显示账号切换"),
        section = settingsDestinationCopy(SettingsSearchTarget.BOTTOM_BAR).title,
        aliases = listOf("平板布局", "平板导航", "侧边导航栏", "侧边栏"),
        focusId = SettingsSearchFocusIds.BOTTOM_BAR_TABLET
    ),
    SettingsSearchEntry(
        settingId = "legacy.061",
        target = SettingsSearchTarget.BOTTOM_BAR,
        title = localizedString(R.string.w16a_srch_bar_prev, "当前底栏预览"),
        subtitle = localizedString(R.string.w16a_srch_bar_prev_sub, "查看当前显示项目和排列顺序"),
        section = settingsDestinationCopy(SettingsSearchTarget.BOTTOM_BAR).title,
        aliases = listOf("当前底栏", "底栏预览", "底栏顺序"),
        focusId = SettingsSearchFocusIds.BOTTOM_BAR_CURRENT
    ),
    SettingsSearchEntry(
        settingId = "legacy.062",
        target = SettingsSearchTarget.BOTTOM_BAR,
        title = localizedString(R.string.w16a_srch_bar_avail, "可用底栏项目"),
        subtitle = localizedString(R.string.w16a_srch_bar_avail_sub, "选择底栏显示哪些项目，并调整顺序"),
        section = settingsDestinationCopy(SettingsSearchTarget.BOTTOM_BAR).title,
        aliases = listOf("可用项目", "底栏项目", "显示隐藏项目", "底栏图标", "底栏文字"),
        focusId = SettingsSearchFocusIds.BOTTOM_BAR_AVAILABLE
    )
)

private val FOLDABLE_UNFOLD_SETTING_IDS = setOf(
    "animation.foldable_unfold_effect_enabled",
    "animation.foldable_unfold_effect_intensity",
    "animation.foldable_unfold_effect_mode",
)

internal val settingsSearchEntryIds: List<String>
    get() = (settingsItemDirectory.map { it.settingId } + settingsSearchIndex().map { it.settingId }).distinct()

private val MULTILINGUAL_SETTINGS_SEARCH_ALIASES: Map<String, List<String>> = mapOf(
    "legacy.001" to listOf("Language", "App Language", "Theme", "Appearance", "Interface", "語言", "介面與主題", "外觀與主題"),
    "legacy.002" to listOf("Home", "Feed", "Recommended", "Timeline", "首頁與推薦", "推薦流"),
    "legacy.003" to listOf("Navigation", "Tabs", "Bottom Bar", "Top Tabs", "導航與標籤", "底列"),
    "legacy.004" to listOf("Quality", "Playback", "Video Quality", "Audio Quality", "Codec", "播放與畫質", "畫質"),
    "legacy.005" to listOf("Fullscreen", "Gestures", "Screenshot", "Brightness", "Volume", "全螢幕與手勢"),
    "legacy.006" to listOf("Interaction", "Comments", "Like", "Favorite", "Notes", "互動與評論", "評論"),
    "legacy.007" to listOf("IP Location", "IP Region", "IP屬地", "IP歸屬地"),
    "legacy.008" to listOf("Full Comment Time", "Timestamp", "Absolute Time", "完整評論時間"),
    "legacy.009" to listOf("Data", "Backup", "Storage", "WebDAV", "Cache", "資料與備份"),
    "legacy.010" to listOf("Privacy", "Permissions", "Blocked", "Telemetry", "Proxy", "隱私與權限"),
    "legacy.013" to listOf("Gender", "Show Gender", "顯示性別"),
    "legacy.014" to listOf("Playback Settings", "Player Settings", "播放設定"),
    "legacy.015" to listOf("Bottom Bar", "Dock", "底欄", "底列", "底部導航列"),
    "legacy.023" to listOf("Clear Cache", "Cache", "Storage", "清除快取", "快取"),
    "legacy.024" to listOf("SponsorBlock", "Plugins", "Extensions", "空降助手", "外掛中心", "插件中心"),
    "plugins.${com.android.purebilibili.core.plugin.BuiltinPluginIds.FEED_FILTER}" to listOf("Content Filter", "Feed Filter", "Block Tag", "Block Zone", "Whitelist", "Export", "Import", "Backup", "导出", "导入", "备份", "內容過濾", "推薦過濾", "封鎖標籤", "封鎖分區", "白名單", "匯出", "匯入", "備份"),
    "legacy.037" to listOf("Theme Color", "Accent Color", "Custom Color", "Material You", "主題色", "自訂主題顏色"),
    "legacy.038" to listOf("Dark Mode", "Theme Style", "Material", "Miuix", "深色模式", "介面風格"),
    "legacy.039" to listOf("Liquid Glass", "Frosted Glass", "Blur", "液態玻璃", "毛玻璃"),
    "legacy.043" to listOf("Font Size", "Display Size", "UI Scale", "Text Size", "字體大小", "字型與顯示大小", "介面縮放"),
    "legacy.044" to listOf("App Icon", "Splash", "Launcher Icon", "應用圖示", "啟動桌布"),
    "legacy.045" to listOf("Animation", "Haptics", "Transition", "動畫與觸感"),
    "legacy.049" to listOf("Mini Player", "Picture in Picture", "PiP", "Background Play", "小窗", "子母畫面", "背景播放"),
    "legacy.053" to listOf("Quality", "Network", "Resolution", "4K", "1080P", "畫質", "網路與畫質"),
    "legacy.056" to listOf("Bottom Bar", "Search Bar", "底列", "底欄"),
    "legacy.057" to listOf("Bottom Bar", "Labels", "底列顯示與文字"),
    "appearance.app_font_size_preset" to listOf("Font Size", "Text Size", "字體大小", "字型大小"),
    "appearance.app_font_weight_preset" to listOf("Font Weight", "Bold", "文字粗細"),
    "appearance.app_line_height_preset" to listOf("Line Height", "Line Spacing", "正文行距", "內文行距", "行高", "行距"),
    "appearance.app_reading_font_size_preset" to listOf("Comment Font Size", "Description Font Size", "Reading Size", "評論字號", "簡介字號", "留言字號"),
    "playback.bandwidth_limit_preset" to listOf("Bandwidth Limit", "Playback Speed Limit", "Data Saver Throttle", "限制播放速率", "播放限速", "網路限速"),
    "playback.bandwidth_limit_scope" to listOf("Bandwidth Limit Trigger", "限速生效時機", "播放限速時機"),
    "playback.media_cache_limit_mb" to listOf("Playback Cache Limit", "Media Cache Size", "播放快取上限", "媒體快取容量"),
    "appearance.app_ui_scale_preset" to listOf("UI Scale", "DPI", "Density", "介面縮放", "螢幕縮放"),
    "appearance.md3_color_source" to listOf("Theme Color", "Color Source", "主題顏色來源", "主題色"),
    "appearance.app_icon_style" to listOf("App Icon", "Icon Style", "應用圖示", "圖示樣式"),
    "appearance.effective_liquid_glass_enabled" to listOf("Liquid Glass", "Frosted Glass", "Blur", "液態玻璃", "毛玻璃"),
    LIQUID_GLASS_SCENES_SETTING_ID to listOf("Liquid Glass", "Glass Scenes", "液態玻璃"),
    "appearance.dark_theme_schedule" to listOf("Dark Mode Schedule", "Night Mode", "定時深色模式"),
    "playback.hw_decode" to listOf("Hardware Decoding", "Codec", "硬體解碼", "優先硬體解碼"),
    "playback.long_press_speed_lock_enabled" to listOf("Speed Lock", "Long Press Speed", "長按鎖倍速", "長按鎖定倍速"),
    "playback.stop_playback_on_exit" to listOf("Mini Player", "In-App Mini Player", "Stop on Exit", "小窗", "小窗模式", "離開播放頁（應用內）"),
    "playback.background_playback_enabled" to listOf("Background Play", "Background Playback", "Picture in Picture", "PiP", "背景播放", "子母畫面"),
    "playback.loudness_normalization_enabled" to listOf("Loudness", "Volume Normalization", "響度均衡"),
    "playback.video_ambient_settings.enabled" to listOf("Ambient Light", "Ambilight", "動態環境光", "環境光"),
    "playback.wifi_quality" to listOf("Quality", "Wi-Fi Quality", "無線網路預設畫質", "畫質"),
    "playback.mobile_quality" to listOf("Quality", "Mobile Quality", "Cellular Quality", "行動網路預設畫質", "畫質"),
    "playback.auto_highest_quality_enabled" to listOf("Highest Quality", "Auto Quality", "自動最高畫質"),
    "playback.danmaku_tap_interaction_enabled" to listOf("Danmaku", "Tap Danmaku", "彈幕", "點擊彈幕操作"),
    "playback.hide_interactive_command_danmaku" to listOf("Danmaku", "Interactive Prompts", "彈幕", "隱藏影片內互動提示"),
    "playback.pip_no_danmaku_enabled" to listOf("Danmaku", "PiP Danmaku", "彈幕", "小窗中隱藏彈幕"),
    "playback.progress_peak_danmaku_enabled" to listOf("Danmaku Heatmap", "Danmaku", "彈幕", "進度條顯示彈幕熱度"),
)

internal fun warmSettingsSearchCatalog(
    includeFoldableUnfoldSettings: Boolean = true,
    localizedAliasesBySettingId: Map<String, List<String>> = emptyMap(),
) {
    settingsSearchCatalog(includeFoldableUnfoldSettings, localizedAliasesBySettingId)
}

internal fun resolveSettingsSearchResults(
    query: String,
    maxResults: Int = 20,
    includeFoldableUnfoldSettings: Boolean = true,
    localizedAliasesBySettingId: Map<String, List<String>> = emptyMap(),
): List<SettingsSearchResult> {
    val normalizedQuery = normalizeSettingsSearchText(query)
    if (normalizedQuery.isBlank() || maxResults <= 0) return emptyList()
    return settingsSearchCatalog(includeFoldableUnfoldSettings, localizedAliasesBySettingId)
        .mapNotNull { document -> scorePreparedSettingsSearch(document, normalizedQuery)?.let { it to document } }
        .sortedWith(compareByDescending<Pair<SettingsMatch, PreparedSettingsSearchDocument>> { it.first.tier }
            .thenByDescending { it.first.coverage }
            .thenBy { it.second.settingId })
        .distinctBy { it.second.settingId }
        .take(maxResults)
        .map { it.second.result }
}

private data class SettingsSearchCatalogKey(
    val localeTag: String,
    val includeFoldableUnfoldSettings: Boolean,
    val aliasesFingerprint: Int,
)

private val settingsSearchCatalogLock = Any()
private var settingsSearchCatalogKey: SettingsSearchCatalogKey? = null
private var settingsSearchCatalogDocuments: List<PreparedSettingsSearchDocument> = emptyList()

internal fun listSettingsSearchCatalog(
    includeFoldableUnfoldSettings: Boolean = true,
    localizedAliasesBySettingId: Map<String, List<String>> = emptyMap(),
): List<SettingsSearchResult> =
    settingsSearchCatalog(includeFoldableUnfoldSettings, localizedAliasesBySettingId).map { it.result }

private fun settingsSearchCatalog(
    includeFoldableUnfoldSettings: Boolean,
    localizedAliasesBySettingId: Map<String, List<String>>,
): List<PreparedSettingsSearchDocument> {
    val key = SettingsSearchCatalogKey(
        localeTag = settingsSearchLocaleTag(),
        includeFoldableUnfoldSettings = includeFoldableUnfoldSettings,
        aliasesFingerprint = settingsSearchAliasesFingerprint(localizedAliasesBySettingId),
    )
    synchronized(settingsSearchCatalogLock) {
        if (settingsSearchCatalogKey == key && settingsSearchCatalogDocuments.isNotEmpty()) {
            return settingsSearchCatalogDocuments
        }
        val built = buildSettingsSearchCatalog(includeFoldableUnfoldSettings, localizedAliasesBySettingId)
        settingsSearchCatalogKey = key
        settingsSearchCatalogDocuments = built
        return built
    }
}

internal class LocalizedSettingsCache<T : Any>(private val build: () -> T) {
    @Volatile private var cached: Pair<String, T>? = null

    operator fun invoke(): T {
        val locale = settingsSearchLocaleTag()
        return cached?.takeIf { it.first == locale }?.second
            ?: build().also { cached = locale to it }
    }
}

private fun settingsSearchLocaleTag(): String =
    com.android.purebilibili.core.network.NetworkModule.appContext
        ?.resources?.configuration?.locales?.toLanguageTags().orEmpty()

private fun settingsSearchAliasesFingerprint(aliases: Map<String, List<String>>): Int {
    var hash = aliases.size
    for ((id, terms) in aliases) {
        hash = 31 * hash + id.hashCode()
        hash = 31 * hash + terms.size
        for (term in terms) hash = 31 * hash + term.hashCode()
    }
    return hash
}

private fun buildSettingsSearchCatalog(
    includeFoldableUnfoldSettings: Boolean,
    localizedAliasesBySettingId: Map<String, List<String>>,
): List<PreparedSettingsSearchDocument> {
    val legacyIndex = settingsSearchIndex()
    val legacyByTitle = LinkedHashMap<String, SettingsSearchEntry>(legacyIndex.size)
    legacyIndex.forEach { entry -> legacyByTitle.putIfAbsent(entry.title, entry) }
    val concreteEntries = settingsItemDirectory
        .filter { item ->
            includeFoldableUnfoldSettings || item.settingId !in FOLDABLE_UNFOLD_SETTING_IDS
        }
        .map { item ->
        val legacy = legacyByTitle[item.title]
        SettingsSearchEntry(
            target = item.target,
            title = item.title,
            subtitle = settingSearchDescription(item.settingId).ifBlank { legacy?.subtitle.orEmpty() },
            section = item.page.title,
            aliases = legacy?.aliases.orEmpty() +
                item.aliases +
                localizedAliasesBySettingId[item.settingId].orEmpty() +
                legacy?.settingId?.let { localizedAliasesBySettingId[it].orEmpty() }.orEmpty() +
                MULTILINGUAL_SETTINGS_SEARCH_ALIASES[item.settingId].orEmpty() +
                legacy?.settingId?.let { MULTILINGUAL_SETTINGS_SEARCH_ALIASES[it].orEmpty() }.orEmpty() +
                when (item.settingId) {
                "playback.listen_video_auto_resume" -> listOf("听视频", "自动播放", "自动跳转", "上次曲目", "续播")
                "playback.click_to_play_enabled", "playback.auto_play_enabled",
                "playback.startup_auto_play_enabled", "playback.external_playlist_auto_continue_enabled" -> listOf("自动播放")
                "playback.next_watch_hint_enabled" -> listOf("下一集", "相关推荐", "倒计时", "接下来观看", "接下来观看卡片", "片尾提示", "片尾推荐", "即将播放浮卡", "连播倒计时", "片尾即将播放倒计时")
                "playback.image_preview3d_page_enabled" -> listOf("图片立体翻页3D", "3D翻页")
                "playback.comment_fraud_detection_enabled" -> listOf("发评反诈", "评论检测", "评论检查")
                "playback.comment_avatar_push_enabled" -> listOf("头像碰撞", "头像吸附", "头像推挤", "评论动效")
                "playback.sub_reply_preview_likes_enabled" -> listOf("评论点赞数", "回复点赞", "楼中楼点赞", "预览点赞图标")
                "playback.comment_member_decorations_enabled" -> listOf("评论装扮", "个性装扮")
                "playback.image_preview_long_press_save_enabled" -> listOf("图片长按保存", "长按保存图片")
                "playback.video_info_default_expanded" -> listOf("简介默认展开")
                "playback.sub_reply_loaded_count_enabled" -> listOf("楼中楼已加载数量", "已加载条数")
                "playback.hide_interactive_command_danmaku" -> listOf("关注点赞弹幕", "关注弹幕", "点赞弹幕", "三连弹幕", "三连", "隐藏三连", "三连互动提示", "屏蔽互动提示")
                else -> emptyList()
            },
            focusId = item.sectionKey,
            settingId = item.settingId,
            page = item.page.takeIf { item.openCategory || item.target == SettingsSearchTarget.PLAYBACK },
            path = settingItemPath(item),
        )
    }
    val concreteTitles = concreteEntries.map { it.title }.toSet()
    val assignedTerms = concreteEntries.flatMap { it.aliases + it.title }.map(::normalizeSettingsSearchText).toSet()
    val legacyEntries = legacyIndex.filterNot { it.title in concreteTitles }.map { entry ->
        val detail = entry.focusId?.let { settingsDetailFor(settingsFocusKey(null, it)) }
        entry.copy(
            path = detail?.let {
                listOf(localizedString(R.string.settings_title, "设置"), entry.section, localizedString(it.title, it.fallback))
                    .distinct().joinToString(" / ")
            } ?: entry.path,
            aliases = entry.aliases.filterNot { normalizeSettingsSearchText(it) in assignedTerms } +
                localizedAliasesBySettingId[entry.settingId].orEmpty() +
                MULTILINGUAL_SETTINGS_SEARCH_ALIASES[entry.settingId].orEmpty(),
        )
    }
    return (concreteEntries + legacyEntries).map { entry ->
            val category = entry.page ?: resolveSettingsRootCategoryForSearchTarget(entry.target)
            val result = SettingsSearchResult(
                target = entry.target,
                title = entry.title,
                subtitle = entry.subtitle,
                section = entry.section,
                focusId = entry.focusId ?: resolveSettingsSceneDetailFocus(entry.target)?.focusId,
                settingId = entry.settingId,
                path = entry.path ?: if (entry.page != null) {
                    val owner = when (entry.page) {
                        SettingsRootCategory.VIDEO_DECODER -> SettingsRootCategory.PLAYBACK_QUALITY.title
                        SettingsRootCategory.PLAYER_DIAGNOSTICS -> SettingsRootCategory.SYSTEM_ABOUT.title
                        else -> entry.page.title
                    }
                    val group = when (entry.focusId) {
                        SettingsSearchFocusIds.PLAYBACK_SPEED -> localizedString(R.string.pb_section_speed, "播放速度")
                        SettingsSearchFocusIds.PLAYBACK_MINI_PLAYER -> localizedString(R.string.pb_section_mini_bg, "小窗与后台")
                        SettingsSearchFocusIds.PLAYBACK_NETWORK -> localizedString(R.string.pb_section_network_quality, "网络与画质")
                        SettingsSearchFocusIds.PLAYBACK_DATA_SAVER -> localizedString(R.string.pb_jump_data_saver, "省流量")
                        SettingsSearchFocusIds.PLAYBACK_DECODER -> localizedString(R.string.pb_page_decoder, "视频解码")
                        SettingsSearchFocusIds.PLAYBACK_DEBUG -> localizedString(R.string.pb_page_diagnostics, "播放器诊断")
                        "animation_glass" -> localizedString(R.string.animation_glass_section_title, "液态玻璃与磨砂")
                        else -> null
                    }
                    listOfNotNull(localizedString(R.string.settings_title, "设置"), owner, group).joinToString(" / ")
                } else listOfNotNull(localizedString(R.string.settings_title, "设置"), category?.title, entry.section.takeIf { it != category?.title && it != localizedString(R.string.settings_title, "设置") }).joinToString(" / "),
                page = entry.page,
            )
            val indexedAliases = entry.aliases.map(::indexSettingsSearchTerm)
            PreparedSettingsSearchDocument(
                result = result,
                settingId = entry.settingId,
                title = indexSettingsSearchTerm(entry.title),
                aliases = indexedAliases,
                normalizedAliases = indexedAliases.map { it.normalized }.filter(String::isNotBlank),
                subtitleNormalized = normalizeSettingsSearchText(entry.subtitle),
                sectionNormalized = normalizeSettingsSearchText(entry.section),
            )
    }
}

private data class IndexedSearchTerm(
    val normalized: String,
    val spaceStrippedLower: String,
    val pinyinFull: String,
    val pinyinInitials: String,
)

private data class PreparedSettingsSearchDocument(
    val result: SettingsSearchResult,
    val settingId: String,
    val title: IndexedSearchTerm,
    val aliases: List<IndexedSearchTerm>,
    val normalizedAliases: List<String>,
    val subtitleNormalized: String,
    val sectionNormalized: String,
)

private fun indexSettingsSearchTerm(value: String): IndexedSearchTerm {
    val stripped = value.replace(" ", "")
    val (full, initials) = PinyinUtils.pinyinIndex(stripped)
    return IndexedSearchTerm(
        normalized = normalizeSettingsSearchText(value),
        spaceStrippedLower = stripped.lowercase(),
        pinyinFull = full.lowercase(),
        pinyinInitials = initials.lowercase(),
    )
}

private data class SettingsMatch(val tier: Int, val coverage: Int)

private fun scorePreparedSettingsSearch(
    document: PreparedSettingsSearchDocument,
    query: String,
): SettingsMatch? {
    val title = document.title.normalized
    val aliases = document.normalizedAliases
    if (title == query) return SettingsMatch(7, query.length)
    if (query in aliases) return SettingsMatch(6, query.length)
    var coveredLength = if (title.length >= 2 && query.contains(title)) title.length else 0
    for (alias in aliases) {
        if (alias.length >= 2 && alias.length > coveredLength && query.contains(alias)) coveredLength = alias.length
    }
    if (coveredLength > 0) return SettingsMatch(5, coveredLength)
    if (title.startsWith(query) || aliases.any { it.startsWith(query) }) return SettingsMatch(4, query.length)
    if (title.contains(query) || aliases.any { it.contains(query) }) return SettingsMatch(3, query.length)
    if (pinyinTermMatches(document.title, query) || document.aliases.any { pinyinTermMatches(it, query) }) {
        return SettingsMatch(2, query.length)
    }
    if (document.subtitleNormalized.contains(query) || document.sectionNormalized.contains(query)) {
        return SettingsMatch(1, query.length)
    }
    return null
}

private fun pinyinTermMatches(term: IndexedSearchTerm, query: String): Boolean =
    term.spaceStrippedLower.contains(query) ||
        term.pinyinFull.contains(query) ||
        term.pinyinInitials.contains(query)

private val settingsSearchNormalizeRegex = Regex("[\\s/&+\\-_:：·()（）]+")

private fun normalizeSettingsSearchText(value: String): String =
    value.trim().lowercase().replace(settingsSearchNormalizeRegex, "")

/** Show the matching state description instead of every alternate toggle state. */
internal fun resolveSettingsSearchDescriptionSnippet(description: String, query: String): String {
    val normalizedQuery = normalizeSettingsSearchText(query)
    val paragraphs = description.split('；', '\n').filter(String::isNotBlank)
    val matched = paragraphs.firstOrNull {
        normalizedQuery.isNotBlank() && normalizeSettingsSearchText(it).contains(normalizedQuery)
    } ?: paragraphs.firstOrNull().orEmpty()
    if (matched.length <= 140) return matched
    val queryIndex = matched.indexOf(query.trim(), ignoreCase = true).coerceAtLeast(0)
    val start = (queryIndex - 40).coerceAtLeast(0)
    val end = (start + 140).coerceAtMost(matched.length)
    return (if (start > 0) "…" else "") + matched.substring(start, end) + if (end < matched.length) "…" else ""
}
