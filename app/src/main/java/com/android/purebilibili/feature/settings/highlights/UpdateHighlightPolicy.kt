package com.android.purebilibili.feature.settings.highlights

import com.android.purebilibili.core.store.AppThemeSettings
import com.android.purebilibili.core.theme.AppUiStyle
import com.android.purebilibili.feature.settings.Md3ColorSource
import com.materialkolor.PaletteStyle

internal const val MAX_RELEASE_HIGHLIGHTS = 9

internal enum class UpdateHighlightAction {
    PREVIEW_CMF,
    OPEN_DONATE,
    OPEN_PLUGINS_SETTINGS,
    OPEN_DOWNLOAD_LIST,
    OPEN_ICON_SETTINGS,
    OPEN_LISTEN_VIDEO,
    OPEN_PERSONAL_RECAP,
    OPEN_WATCH_LATER,
    OPEN_CUSTOM_PUSH_SETTINGS,
    OPEN_PLAYBACK_SETTINGS,
    OPEN_DECODER_SETTINGS,
    OPEN_APPEARANCE_SETTINGS,
    OPEN_IMAGE_DISPLAY_SETTINGS,
    OPEN_HOME_SETTINGS,
    OPEN_BOTTOM_BAR_SETTINGS,
    OPEN_STORAGE_SETTINGS,
    OPEN_SETTINGS,
}

internal enum class UpdateHighlightIcon {
    SPEED,
    CONTENT_CUT,
    CAST,
    WIDGETS,
    AUTO_FIX_HIGH,
    CLEANING_SERVICES,
    PALETTE,
    FAVORITE,
    DOWNLOAD,
    HEADPHONES,
    HISTORY,
    WATCH_LATER,
    NOTIFICATIONS,
    PLAY_CIRCLE,
    HOME,
    TUNE,
    AUTO_AWESOME,
}

internal data class UpdateHighlight(
    val id: String,
    val introducedVersionCode: Int,
    val title: String,
    val description: String,
    val action: UpdateHighlightAction? = null,
    val badge: String? = null,
    val actionLabel: String? = null,
    val icon: UpdateHighlightIcon? = null,
)

/**
 * Release highlights catalog.
 *
 * Each release adds entries tagged with its `introducedVersionCode` (matching `app/build.gradle.kts`).
 * `latestReleaseHighlights(versionCode)` always resolves only the highest `introducedVersionCode <= versionCode`,
 * so every new version automatically replaces the previous release's preview cards.
 */
internal val updateHighlightCatalog = listOf(
    UpdateHighlight(
        id = "cmf_spec_2026",
        introducedVersionCode = 487,
        title = "试试新的 CMF 配色",
        description = "新增 SPEC_2026，让主题色、容器和背景有新的搭配。先看看深浅色效果，再决定是否使用。",
        action = UpdateHighlightAction.PREVIEW_CMF,
        badge = "主题配色",
        actionLabel = "预览配色",
    ),
    UpdateHighlight(
        id = "donate_qr_refresh_617",
        introducedVersionCode = 617,
        title = "支持与赞赏体验升级",
        description = "感谢您的支持！",
        action = UpdateHighlightAction.OPEN_DONATE,
        badge = "赞赏支持",
        actionLabel = "打开赞赏",
    ),
    UpdateHighlight(
        id = "cdn_parallel_chunk_617",
        introducedVersionCode = 617,
        title = "海外播放多节点并行分块加速",
        description = "新增多 CDN 镜像池并行分块下载与自适应并发调度，弱网与跨区高码率播放更稳。",
        action = UpdateHighlightAction.OPEN_PLUGINS_SETTINGS,
        badge = "播放加速",
        actionLabel = "插件中心",
    ),
    UpdateHighlight(
        id = "offline_cache_refresh_617",
        introducedVersionCode = 617,
        title = "离线缓存弹幕更新与分 P 合一",
        description = "支持刷新已缓存视频弹幕、合并展示多分 P 视频，卡片右下角可一键回到原视频。",
        action = UpdateHighlightAction.OPEN_DOWNLOAD_LIST,
        badge = "离线缓存",
        actionLabel = "离线缓存",
    ),
    UpdateHighlight(
        id = "custom_icon_zero_diff_617",
        introducedVersionCode = 617,
        title = "自定义图标配色与桌面零色差",
        description = "升级感知色差匹配，支持零色差色板吸附、双色互换以及桌面零色差快捷方式。",
        action = UpdateHighlightAction.OPEN_ICON_SETTINGS,
        badge = "图标定制",
        actionLabel = "图标设置",
    ),
    UpdateHighlight(
        id = "listen_ambient_winddown_617",
        introducedVersionCode = 617,
        title = "听视频白噪音与睡眠定时渐弱",
        description = "新增环境声伴听、唱片转盘动效与睡眠定时音量渐弱，夜间助眠收听更柔和。",
        action = UpdateHighlightAction.OPEN_LISTEN_VIDEO,
        badge = "听视频",
        actionLabel = "听视频",
    ),
    UpdateHighlight(
        id = "personal_recap_keepsake_617",
        introducedVersionCode = 617,
        title = "个人回顾、完结纪念与历史记忆卡",
        description = "新增观影回顾与分享卡片、番剧/合集完结纪念收藏，以及历史页记忆卡与情绪微件。",
        action = UpdateHighlightAction.OPEN_PERSONAL_RECAP,
        badge = "回忆纪念",
        actionLabel = "个人回顾",
    ),
    UpdateHighlight(
        id = "mealtime_gacha_watchlater_617",
        introducedVersionCode = 617,
        title = "饭点扭蛋与今日推荐口味偏好",
        description = "不知道看什么时可一键抽取下饭视频，并支持自定义今日推荐的口味偏好。",
        action = UpdateHighlightAction.OPEN_WATCH_LATER,
        badge = "稍后再看",
        actionLabel = "稍后再看",
    ),
    UpdateHighlight(
        id = "custom_push_nearby_617",
        introducedVersionCode = 617,
        title = "自定义推送与跨设备附近接力",
        description = "支持扫码配置自定义推送、跨设备附近接力续播与设置备份同步。",
        action = UpdateHighlightAction.OPEN_CUSTOM_PUSH_SETTINGS,
        badge = "推送接力",
        actionLabel = "推送设置",
    ),
    UpdateHighlight(
        id = "appearance_scene_recipes_617",
        introducedVersionCode = 617,
        title = "外观场景配方与全局交互打磨",
        description = "新增外观场景配方一键切换，优化分 P / 合集平滑排序、直播全屏手势与开屏首帧衔接。",
        action = UpdateHighlightAction.OPEN_APPEARANCE_SETTINGS,
        badge = "外观体验",
        actionLabel = "外观设置",
    ),
    UpdateHighlight(
        id = "donate_qr_refresh_619",
        introducedVersionCode = 619,
        title = "支持与赞赏体验升级",
        description = "感谢您的支持！",
        action = UpdateHighlightAction.OPEN_DONATE,
        badge = "赞赏支持",
        actionLabel = "打开赞赏",
    ),
    UpdateHighlight(
        id = "mini_player_polish_619",
        introducedVersionCode = 619,
        title = "全局小窗交互升级与全屏切换修复",
        description = "小窗控件平滑淡入淡出、居中高对比播放键、时间/直播角标与贴边横向拉出；修复首次切小窗不播、展开全屏尺寸异常及退出全屏不恢复小窗。",
        action = UpdateHighlightAction.OPEN_PLAYBACK_SETTINGS,
        badge = "小窗播放",
        actionLabel = "播放设置",
    ),
    UpdateHighlight(
        id = "home_refresh_count_619",
        introducedVersionCode = 619,
        title = "回归首页刷新条数与双指捏合优化",
        description = "首页设置回归单次推荐刷新条数调节（10–30 条），同步优化首页列表、播放器与图片双指捏合缩放阻尼回弹手感。",
        action = UpdateHighlightAction.OPEN_HOME_SETTINGS,
        badge = "首页体验",
        actionLabel = "首页设置",
    ),
    UpdateHighlight(
        id = "danmaku_comment_reply_619",
        introducedVersionCode = 619,
        title = "横屏弹幕点击对齐与评论隐藏搜索词",
        description = "修复横屏全屏弹幕点击位置向下偏移问题；评论区新增隐藏搜索词跳转链接开关，并同步优化动态评论气泡图标。",
        action = UpdateHighlightAction.OPEN_PLAYBACK_SETTINGS,
        badge = "弹幕评论",
        actionLabel = "播放设置",
    ),
    UpdateHighlight(
        id = "profile_partition_glass_619",
        introducedVersionCode = 619,
        title = "个人主页与分区侧栏液态玻璃打磨",
        description = "个人主页顶部返回与更多按钮接入 Miuix Backdrop 液态玻璃圆钮，收藏夹卡片跟随主题强调色；优化分区侧边栏纵向胶囊采样对齐。",
        action = UpdateHighlightAction.OPEN_APPEARANCE_SETTINGS,
        badge = "液态玻璃",
        actionLabel = "外观设置",
    ),
    UpdateHighlight(
        id = "nearby_glass_surface_619",
        introducedVersionCode = 619,
        title = "附近接力液态玻璃视觉升级",
        description = "附近设备面板与收发阶段浮层全面接入液态玻璃卡片与胶囊表面，兼顾 MD3 与 Miuix 原生一致性。",
        action = UpdateHighlightAction.OPEN_CUSTOM_PUSH_SETTINGS,
        badge = "附近接力",
        actionLabel = "推送设置",
    ),
    UpdateHighlight(
        id = "story_widget_fixes_619",
        introducedVersionCode = 619,
        title = "竖屏流与桌面播放微件稳定性修复",
        description = "完善竖屏流画中画及退出跳详情衔接，修复桌面播放微件在 BroadcastReceiver 环境下绑定媒体服务异常的问题。",
        action = UpdateHighlightAction.OPEN_PLAYBACK_SETTINGS,
        badge = "稳定性",
        actionLabel = "播放设置",
    ),
    UpdateHighlight(
        id = "decoder_weak_network_622",
        introducedVersionCode = 622,
        title = "软硬解提速与弱网一键降级",
        description = "优化硬解识别与软解择优排序；视频、番剧、直播与竖屏卡顿或软解过载时，支持一键切硬解、降画质或切线路。",
        action = UpdateHighlightAction.OPEN_DECODER_SETTINGS,
        badge = "流畅播放",
        actionLabel = "解码设置",
        icon = UpdateHighlightIcon.SPEED,
    ),
    UpdateHighlight(
        id = "video_tools_ocr_clip_622",
        introducedVersionCode = 622,
        title = "画面识字、批注与片段剪辑",
        description = "暂停看片时在播放器「更多」菜单即可识别画面文字、涂鸦批注或截取精彩片段保存到本地。",
        action = null,
        badge = "创作工具",
        icon = UpdateHighlightIcon.CONTENT_CUT,
    ),
    UpdateHighlight(
        id = "cast_output_switcher_622",
        introducedVersionCode = 622,
        title = "投屏与输出设备切换升级",
        description = "接入系统媒体输出切换器并升级投屏控制，在手机、音箱与电视之间流转播放更顺手。",
        action = UpdateHighlightAction.OPEN_PLUGINS_SETTINGS,
        badge = "投屏流转",
        actionLabel = "插件中心",
        icon = UpdateHighlightIcon.CAST,
    ),
    UpdateHighlight(
        id = "widgets_tiles_wear_622",
        introducedVersionCode = 622,
        title = "追番微件、快捷磁贴与手表协同",
        description = "可在系统桌面微件、下拉快捷磁贴或 Wear OS 手表端添加稍后再看、追番提醒与远程播放控制。",
        action = null,
        badge = "桌面穿戴",
        icon = UpdateHighlightIcon.WIDGETS,
    ),
    UpdateHighlight(
        id = "hdr_multitask_haptics_622",
        introducedVersionCode = 622,
        title = "Ultra HDR 预览、多窗口拖放与触感升级",
        description = "支持动态图 Ultra HDR 呈现、大屏多窗口与跨应用拖放，以及更细腻的交互触感反馈。",
        action = UpdateHighlightAction.OPEN_IMAGE_DISPLAY_SETTINGS,
        badge = "视觉交互",
        actionLabel = "图片显示",
        icon = UpdateHighlightIcon.AUTO_FIX_HIGH,
    ),
    UpdateHighlight(
        id = "cache_clean_polish_622",
        introducedVersionCode = 622,
        title = "全新缓存清理动效与细节打磨",
        description = "重绘缓存清理环形进度与动效，发现音乐新增封面显示，并优化图片清晰度策略与更新弹窗体验。",
        action = UpdateHighlightAction.OPEN_STORAGE_SETTINGS,
        badge = "存储体验",
        actionLabel = "清理缓存",
        icon = UpdateHighlightIcon.CLEANING_SERVICES,
    ),
    UpdateHighlight(
        id = "space_banner_stretch_623",
        introducedVersionCode = 623,
        title = "UP 主主页头图放大模糊与推挤联动",
        description = "在 UP 主主页顶部下拉或上滑时，头图会等比放大并叠加平滑高斯模糊，推挤下方头像与内容同步下移，并附带分段轻触振动。",
        action = null,
        badge = "主页动效",
        icon = UpdateHighlightIcon.AUTO_FIX_HIGH,
    ),
    UpdateHighlight(
        id = "home_first_tab_swipe_drawer_623",
        introducedVersionCode = 623,
        title = "首页首标签右滑展开个人侧边栏",
        description = "在首页首个顶部标签页向右滑动即可自然展开个人侧边栏（默认开启，可在导航设置中开关），并修复侧边栏关闭时顶栏控件抖动。",
        action = UpdateHighlightAction.OPEN_HOME_SETTINGS,
        badge = "导航手势",
        actionLabel = "导航设置",
        icon = UpdateHighlightIcon.HOME,
    ),
    UpdateHighlight(
        id = "tab_motion_and_comment_header_623",
        introducedVersionCode = 623,
        title = "非玻璃标签动效与详情评论显示优化",
        description = "原生下划线与详情页标签改用 300ms 标准缓动与临界阻尼回弹并支持文字颜色渐变；关闭液态玻璃时「最热评论」标题保持常显。",
        action = UpdateHighlightAction.OPEN_APPEARANCE_SETTINGS,
        badge = "动效细节",
        actionLabel = "外观设置",
        icon = UpdateHighlightIcon.PALETTE,
    ),
    UpdateHighlight(
        id = "fullscreen_drawer_haptics_and_web_list_623",
        introducedVersionCode = 623,
        title = "横屏上滑抽屉触感与列表加载优化",
        description = "全屏上滑推荐与待播抽屉切页、队列清理与选集点击接入轻触反馈，并修复 Web 视频页空列表加载重复转圈。",
        action = UpdateHighlightAction.OPEN_PLAYBACK_SETTINGS,
        badge = "交互反馈",
        actionLabel = "播放设置",
        icon = UpdateHighlightIcon.PLAY_CIRCLE,
    ),
    UpdateHighlight(
        id = "theme_color_fidelity_624",
        introducedVersionCode = 624,
        title = "自定义主题色真实还原",
        description = "无论使用 Material 3、Miuix 还是开启液态玻璃，自定义配色和高级色彩调优都能更准确地呈现原本的控件高亮色彩。",
        action = UpdateHighlightAction.OPEN_APPEARANCE_SETTINGS,
        badge = "主题色彩",
        actionLabel = "外观设置",
        icon = UpdateHighlightIcon.PALETTE,
    ),
    UpdateHighlight(
        id = "bangumi_episode_selection_624",
        introducedVersionCode = 624,
        title = "番剧选集浏览与跳转更顺手",
        description = "播放页新增「全部集数」按钮并支持防误滑与观看进度条；选集弹窗切换正倒序会留在当前集分段，还支持一键定位当前和键盘直跳。",
        action = null,
        badge = "番剧体验",
        icon = UpdateHighlightIcon.PLAY_CIRCLE,
    ),
    UpdateHighlight(
        id = "danmaku_surface_thermal_624",
        introducedVersionCode = 624,
        title = "弹幕与超分智能控温更省电",
        description = "弹幕可按画面帧率匹配刷新节奏，高刷屏看番与直播更稳；设备温热或省电时自动调节画质超分与特效负载，减少发热掉帧。",
        action = UpdateHighlightAction.OPEN_PLAYBACK_SETTINGS,
        badge = "流畅省电",
        actionLabel = "播放设置",
        icon = UpdateHighlightIcon.SPEED,
    ),
    UpdateHighlight(
        id = "network_audio_offload_624",
        introducedVersionCode = 624,
        title = "加载通道加速与后台听音更省电",
        description = "新系统下优先使用更快的系统网络通道播放音视频，同时优化后台熄屏听视频时的硬件省电调度，减少缓冲与耗电。",
        action = UpdateHighlightAction.OPEN_LISTEN_VIDEO,
        badge = "播放优化",
        actionLabel = "听视频",
        icon = UpdateHighlightIcon.HEADPHONES,
    ),
    UpdateHighlight(
        id = "glass_feed_memory_cache_624",
        introducedVersionCode = 624,
        title = "液态玻璃与图文列表滑动更轻快",
        description = "减少液态玻璃透镜与首页封面取色的重复计算，动态九宫格大图按展示大小智能加载，日常刷首页与动态更顺滑省内存。",
        action = UpdateHighlightAction.OPEN_HOME_SETTINGS,
        badge = "顺滑体验",
        actionLabel = "首页设置",
        icon = UpdateHighlightIcon.AUTO_FIX_HIGH,
    ),
    UpdateHighlight(
        id = "comment_keyboard_and_icons_624",
        introducedVersionCode = 624,
        title = "评论输入与设置细节打磨",
        description = "评论区切换系统键盘与表情面板时更自然不闪跳，并为「评论检查记录」换上专属图标以区分隐私统计入口。",
        action = UpdateHighlightAction.OPEN_SETTINGS,
        badge = "细节打磨",
        actionLabel = "打开设置",
        icon = UpdateHighlightIcon.TUNE,
    ),
    UpdateHighlight(
        id = "bottom_bar_subscriptions_and_top_tab_627",
        introducedVersionCode = 629,
        title = "底栏可固定订阅与合集订阅",
        description = "可在底栏管理中添加「订阅」和「合集订阅」；首页多标签滑动时顶栏会自动居中跟随。",
        action = UpdateHighlightAction.OPEN_BOTTOM_BAR_SETTINGS,
        actionLabel = "底栏管理",
        icon = UpdateHighlightIcon.HOME,
    ),
    UpdateHighlight(
        id = "listen_video_performance_627",
        introducedVersionCode = 629,
        title = "听视频流畅度与内存优化",
        description = "减少歌词页与动态背景的无效重绘，新增封面与歌词内存缓存，资料库收藏夹与合集并行加载。",
        action = UpdateHighlightAction.OPEN_LISTEN_VIDEO,
        actionLabel = "听视频",
        icon = UpdateHighlightIcon.HEADPHONES,
    ),
    UpdateHighlight(
        id = "portrait_resume_and_av1_background_627",
        introducedVersionCode = 629,
        title = "竖屏切后台与 AV1 后台播放修复",
        description = "修复竖屏全屏切软件返回后画面拉伸；AV1 退后台听音时立即释放视频轨，避免解码失败闪退。",
        action = UpdateHighlightAction.OPEN_PLAYBACK_SETTINGS,
        actionLabel = "播放设置",
        icon = UpdateHighlightIcon.PLAY_CIRCLE,
    ),
    UpdateHighlight(
        id = "notification_and_prompt_control_627",
        introducedVersionCode = 629,
        title = "消息弹窗可控与 AI 评论标记",
        description = "新增前台新消息弹窗开关，首页过滤提示遵循插件开关；楼中楼支持手动标记或撤销 AI 挂机账号。",
        action = UpdateHighlightAction.OPEN_PLUGINS_SETTINGS,
        actionLabel = "插件中心",
        icon = UpdateHighlightIcon.NOTIFICATIONS,
    ),
    UpdateHighlight(
        id = "cold_start_and_visual_polish_627",
        introducedVersionCode = 629,
        title = "冷启动直达首页与界面细节",
        description = "开屏直接交接首页并先展示上次推荐首屏；动态页拉取全部开播 UP 主，微调竖屏互动栏与详情标签。",
        action = UpdateHighlightAction.OPEN_APPEARANCE_SETTINGS,
        actionLabel = "外观设置",
        icon = UpdateHighlightIcon.PALETTE,
    ),
    UpdateHighlight(
        id = "batch_cache_and_queue_630",
        introducedVersionCode = 630,
        title = "批量缓存与队列管理",
        description = "分 P、合集、番剧和课程可按条目批量缓存。缓存页支持置顶、失败批量重试，并可设置并发、限速和导出目录。",
        action = UpdateHighlightAction.OPEN_DOWNLOAD_LIST,
        actionLabel = "打开离线缓存",
        icon = UpdateHighlightIcon.DOWNLOAD,
    ),
    UpdateHighlight(
        id = "offline_playback_and_subtitles_630",
        introducedVersionCode = 630,
        title = "离线切集与字幕",
        description = "继续上次观看或在播放器里切集。可导入本地字幕，也可为已缓存的视频单独更新字幕和弹幕。",
        action = UpdateHighlightAction.OPEN_DOWNLOAD_LIST,
        actionLabel = "查看已缓存内容",
        icon = UpdateHighlightIcon.PLAY_CIRCLE,
    ),
    UpdateHighlight(
        id = "live_danmaku_and_space_pinch_630",
        introducedVersionCode = 630,
        title = "直播弹幕与空间缩放修复",
        description = "打开醒目留言时普通弹幕继续滚动；UP 主空间的单列视频列表可向内捏合切回多列。",
        icon = UpdateHighlightIcon.AUTO_FIX_HIGH,
    ),
    UpdateHighlight(
        id = "playback_feedback_630",
        introducedVersionCode = 630,
        title = "倍速气泡可关闭",
        description = "长按倍速锁定与解锁的底部气泡可以单独关闭。播放器实际通过 HTTP/3 连接时会显示提示。",
        action = UpdateHighlightAction.OPEN_PLAYBACK_SETTINGS,
        actionLabel = "播放设置",
        icon = UpdateHighlightIcon.SPEED,
    ),
    UpdateHighlight(
        id = "developer_honeycomb_and_feedback_630",
        introducedVersionCode = 630,
        title = "开发者蜂窝视图与状态反馈",
        description = "关于页可切换蜂窝或列表查看开发者与贡献者。启动、缺省页、清理缓存和视频互动采用轻量反馈。",
        icon = UpdateHighlightIcon.WIDGETS,
    ),
    UpdateHighlight(
        id = "rss_reading_631",
        introducedVersionCode = 631,
        title = "订阅阅读与文章收藏",
        description = "RSS 订阅支持搜索、分组筛选和批量标为已读。文章可收藏、稍后读、记笔记，也可从上次的阅读位置继续。",
        icon = UpdateHighlightIcon.CONTENT_CUT,
    ),
    UpdateHighlight(
        id = "cross_app_drag_631",
        introducedVersionCode = 631,
        title = "跨应用拖拽分享",
        description = "视频、直播与文章可拖出链接，分享图卡可直接拖出图片。小米 HyperOS 3+ 设备可从超级岛拖出正在播放内容的链接。",
        action = UpdateHighlightAction.OPEN_PLAYBACK_SETTINGS,
        actionLabel = "播放设置",
        icon = UpdateHighlightIcon.CAST,
    ),
    UpdateHighlight(
        id = "recommendation_covers_631",
        introducedVersionCode = 631,
        title = "首页推荐封面修复",
        description = "移动端推荐改用横版封面。16:9 档等比完整显示，16:10 和 4:3 档居中铺满。",
        action = UpdateHighlightAction.OPEN_HOME_SETTINGS,
        actionLabel = "首页设置",
        icon = UpdateHighlightIcon.HOME,
    ),
    UpdateHighlight(
        id = "detail_playback_cover_631",
        introducedVersionCode = 631,
        title = "详情封面与起播提示",
        description = "手动播放前可直接查看封面并点播放。小电视随实际起播与缓冲状态显示。",
        icon = UpdateHighlightIcon.PLAY_CIRCLE,
    ),
    UpdateHighlight(
        id = "comment_dock_631",
        introducedVersionCode = 631,
        title = "详情评论底栏随滚动收展",
        description = "启用液态玻璃和滚动合并后，视频、动态和专栏详情的底栏可收成评论入口，向上返回时展开。",
        action = UpdateHighlightAction.OPEN_BOTTOM_BAR_SETTINGS,
        actionLabel = "底栏设置",
        icon = UpdateHighlightIcon.TUNE,
    ),
    UpdateHighlight(
        id = "backup_restore_631",
        introducedVersionCode = 631,
        title = "BPX 与 JS 插件备份恢复",
        description = "备份涵盖 BPX 扩展与原生 JS 插件。恢复时检查归档文件是否完整，应用恢复后的设置。",
        icon = UpdateHighlightIcon.DOWNLOAD,
    ),
    UpdateHighlight(
        id = "image_display_631",
        introducedVersionCode = 631,
        title = "深色图片与省流设置",
        description = "深色主题减暗可应用到详情正文图片和封面。省流量模式生效时，图片设置会提示当前使用的质量策略。",
        action = UpdateHighlightAction.OPEN_IMAGE_DISPLAY_SETTINGS,
        actionLabel = "图片显示",
        icon = UpdateHighlightIcon.PALETTE,
    ),
    UpdateHighlight(
        id = "bluetooth_audio_632",
        introducedVersionCode = 632,
        title = "蓝牙音频与单耳模式",
        description = "按输出设备记忆音效预设，支持单耳合单声道、安全增益、断连回退淡入续播、音画延迟校准、耳机优先高音质与耳机上下曲按键配置。",
        action = UpdateHighlightAction.OPEN_PLAYBACK_SETTINGS,
        actionLabel = "播放设置",
        icon = UpdateHighlightIcon.HEADPHONES,
    ),
    UpdateHighlight(
        id = "vertical_dock_632",
        introducedVersionCode = 632,
        title = "导航栏支持左右侧悬浮竖栏",
        description = "手机和平板均可在导航设置将导航栏移至左侧或右侧并展开收起。同步支持大屏侧边栏位置切换与宽窄窗口顶部标签自适应。",
        action = UpdateHighlightAction.OPEN_BOTTOM_BAR_SETTINGS,
        actionLabel = "导航设置",
        icon = UpdateHighlightIcon.TUNE,
    ),
    UpdateHighlight(
        id = "favorite_random_632",
        introducedVersionCode = 632,
        title = "收藏夹随机漫游",
        description = "普通收藏夹排序新增「随机漫游」并记忆选择，再次点击可重新洗牌；收藏夹菜单新增「全部收藏随机漫游」跨收藏夹随机浏览。",
        icon = UpdateHighlightIcon.FAVORITE,
    ),
    UpdateHighlight(
        id = "listen_video_refresh_632",
        introducedVersionCode = 632,
        title = "听视频界面与音频体验优化",
        description = "听视频换用定制圆角图标并优化进度条交互，同步改进白噪音混音、播放历史、后台音频服务与跨进程音效设置。",
        action = UpdateHighlightAction.OPEN_LISTEN_VIDEO,
        actionLabel = "打开听视频",
        icon = UpdateHighlightIcon.PLAY_CIRCLE,
    ),
    UpdateHighlight(
        id = "player_fullscreen_menu_632",
        introducedVersionCode = 632,
        title = "全屏播放与菜单自定义改进",
        description = "新增「全屏键进入刷视频」开关并优化自动旋转与竖屏刷视频交互；菜单编辑器增加未保存退出提醒与底栏控件说明。",
        action = UpdateHighlightAction.OPEN_PLAYBACK_SETTINGS,
        actionLabel = "播放设置",
        icon = UpdateHighlightIcon.WIDGETS,
    ),
    UpdateHighlight(
        id = "offline_muxer_chapters_632",
        introducedVersionCode = 632,
        title = "离线缓存合成与离线播放改进",
        description = "音视频轨道合成独立封装并支持回退合流，缓存任务保留视频章节信息，并优化离线播放器控制与交互。",
        action = UpdateHighlightAction.OPEN_DOWNLOAD_LIST,
        actionLabel = "离线缓存",
        icon = UpdateHighlightIcon.DOWNLOAD,
    ),
)

internal data class UpdateHighlightHistory(
    val lastVersionCode: Int = 0,
    val pendingIds: Set<String> = emptySet(),
    val handledIds: Set<String> = emptySet(),
)

/** A first install establishes a baseline. Legacy upgraded installs can receive this first release.
 * A downgrade never lowers the high-water mark or erases previous decisions. */
internal fun prepareUpdateHighlights(
    history: UpdateHighlightHistory,
    currentVersionCode: Int,
    isExistingInstall: Boolean,
    catalog: List<UpdateHighlight> = updateHighlightCatalog,
): UpdateHighlightHistory {
    if (currentVersionCode <= history.lastVersionCode) return history
    val previous = history.lastVersionCode
    val candidates = catalog.filter { it.introducedVersionCode <= currentVersionCode &&
        (previous == 0 || it.introducedVersionCode > previous) }.map { it.id }.toSet()
    if (previous == 0 && !isExistingInstall) return UpdateHighlightHistory(
        lastVersionCode = currentVersionCode, handledIds = history.handledIds + candidates,
    )
    return history.copy(
        lastVersionCode = currentVersionCode,
        pendingIds = (history.pendingIds + candidates) - history.handledIds,
    )
}

internal fun latestReleaseHighlights(versionCode: Int, catalog: List<UpdateHighlight> = updateHighlightCatalog): List<UpdateHighlight> {
    val available = catalog.filter { it.introducedVersionCode <= versionCode }
    val latest = available.maxOfOrNull { it.introducedVersionCode } ?: return emptyList()
    return available.filter { it.introducedVersionCode == latest }.take(MAX_RELEASE_HIGHLIGHTS)
}

/** Resolves only the latest release's pending highlights so each version update cleanly replaces older previews. */
internal fun resolveAutomaticReleaseHighlights(
    versionCode: Int,
    pendingIds: Set<String>,
    settings: AppThemeSettings,
    catalog: List<UpdateHighlight> = updateHighlightCatalog,
): List<UpdateHighlight> = latestReleaseHighlights(versionCode, catalog).filter {
    it.id in pendingIds &&
        canPreviewUpdateHighlight(it, settings) &&
        !isUpdateHighlightAlreadyEnabled(it, settings)
}

/** 去掉 `-debug` / `-dev` / `-smooth` 等构建变体后缀，返回面向用户的纯净展示版本号。 */
internal fun formatDisplayVersionName(versionName: String): String {
    val trimmed = versionName.trim()
    return trimmed.substringBefore('-').ifBlank { trimmed }
}

internal fun resolveReleaseEditionLabel(displayVersionName: String): String? = when (displayVersionName) {
    "0.10.7" -> "一周年特别纪念版"
    else -> null
}

internal fun isHomeRouteForAutomaticHighlights(
    isMainHostTop: Boolean,
    isHomeBottomTab: Boolean,
    currentRoute: String?,
    homeRoute: String,
): Boolean = (isMainHostTop && isHomeBottomTab) || currentRoute == homeRoute

internal fun canPreviewUpdateHighlight(highlight: UpdateHighlight, settings: AppThemeSettings): Boolean = when (highlight.action) {
    UpdateHighlightAction.PREVIEW_CMF -> settings.uiStyle == AppUiStyle.MATERIAL3 && settings.md3ColorSource == Md3ColorSource.CUSTOM
    UpdateHighlightAction.OPEN_DONATE,
    UpdateHighlightAction.OPEN_PLUGINS_SETTINGS,
    UpdateHighlightAction.OPEN_DOWNLOAD_LIST,
    UpdateHighlightAction.OPEN_ICON_SETTINGS,
    UpdateHighlightAction.OPEN_LISTEN_VIDEO,
    UpdateHighlightAction.OPEN_PERSONAL_RECAP,
    UpdateHighlightAction.OPEN_WATCH_LATER,
    UpdateHighlightAction.OPEN_CUSTOM_PUSH_SETTINGS,
    UpdateHighlightAction.OPEN_PLAYBACK_SETTINGS,
    UpdateHighlightAction.OPEN_DECODER_SETTINGS,
    UpdateHighlightAction.OPEN_APPEARANCE_SETTINGS,
    UpdateHighlightAction.OPEN_IMAGE_DISPLAY_SETTINGS,
    UpdateHighlightAction.OPEN_HOME_SETTINGS,
    UpdateHighlightAction.OPEN_BOTTOM_BAR_SETTINGS,
    UpdateHighlightAction.OPEN_STORAGE_SETTINGS,
    UpdateHighlightAction.OPEN_SETTINGS,
    null -> true
}

internal fun isUpdateHighlightAlreadyEnabled(highlight: UpdateHighlight, settings: AppThemeSettings): Boolean = when (highlight.action) {
    UpdateHighlightAction.PREVIEW_CMF -> canPreviewUpdateHighlight(highlight, settings) &&
        !settings.seedPaletteStyle.enabled && settings.colorStyle is PaletteStyle.Cmf
    UpdateHighlightAction.OPEN_DONATE,
    UpdateHighlightAction.OPEN_PLUGINS_SETTINGS,
    UpdateHighlightAction.OPEN_DOWNLOAD_LIST,
    UpdateHighlightAction.OPEN_ICON_SETTINGS,
    UpdateHighlightAction.OPEN_LISTEN_VIDEO,
    UpdateHighlightAction.OPEN_PERSONAL_RECAP,
    UpdateHighlightAction.OPEN_WATCH_LATER,
    UpdateHighlightAction.OPEN_CUSTOM_PUSH_SETTINGS,
    UpdateHighlightAction.OPEN_PLAYBACK_SETTINGS,
    UpdateHighlightAction.OPEN_DECODER_SETTINGS,
    UpdateHighlightAction.OPEN_APPEARANCE_SETTINGS,
    UpdateHighlightAction.OPEN_IMAGE_DISPLAY_SETTINGS,
    UpdateHighlightAction.OPEN_HOME_SETTINGS,
    UpdateHighlightAction.OPEN_BOTTOM_BAR_SETTINGS,
    UpdateHighlightAction.OPEN_STORAGE_SETTINGS,
    UpdateHighlightAction.OPEN_SETTINGS,
    null -> false
}
