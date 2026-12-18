package com.android.purebilibili.feature.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.R
import com.android.purebilibili.navigation3.BiliPaiNavKey
import com.android.purebilibili.core.ui.components.AppPreference
import com.android.purebilibili.core.ui.components.AppPreferenceDivider
import com.android.purebilibili.core.ui.components.AppPreferenceGroup

internal val LocalSettingsSectionPush = staticCompositionLocalOf<((BiliPaiNavKey) -> Unit)?> { null }

@kotlinx.serialization.Serializable
internal enum class SettingsDetail(val title: Int, val fallback: String, val icon: SettingsIconRole, val keys: List<String>) {
    Colors(R.string.settings_detail_colors, "主题与配色", SettingsIconRole.THEME_COLOR_PICKER, listOf("appearance_theme_color", "appearance_theme_home_preview")),
    Text(R.string.settings_detail_text, "字体与显示大小", SettingsIconRole.FONT_SIZE, listOf("appearance_text_size_title", "appearance_text_size")),
    Controls(R.string.settings_detail_controls, "图标与控件", SettingsIconRole.ICON_STYLE, listOf("appearance_controls")),
    Splash(R.string.settings_detail_splash, "应用图标与开屏", SettingsIconRole.SPLASH_WALLPAPER, listOf("appearance_splash_icon_title", "appearance_splash_icon")),
    Display(R.string.settings_detail_display, "屏幕与图片显示", SettingsIconRole.SCREEN_REFRESH_RATE, listOf("appearance_screen", "content_image_display_title", "content_image_display")),
    Layout(R.string.settings_detail_layout, "布局与列数", SettingsIconRole.GRID_COLUMNS, listOf("home_list")),
    Cards(R.string.settings_detail_cards, "视频卡片", SettingsIconRole.FULL_VIDEO_CARD_CONTENT, listOf(HOME_LIST_CARD_ITEMS)),
    Modules(R.string.settings_detail_modules, "首页模块", SettingsIconRole.HOME_HERO_CAROUSEL, listOf("home_recommendation_title", "home_recommendation")),
    Wallpaper(R.string.settings_detail_wallpaper, "壁纸与背景", SettingsIconRole.HOME_WALLPAPER, listOf("home_wallpaper_title", "home_wallpaper")),
    Refresh(R.string.settings_detail_refresh, "刷新与定位", SettingsIconRole.REFRESH_COUNT, listOf(HOME_LIST_REFRESH_ITEMS)),
    Browse(R.string.settings_detail_browse, "浏览与交互", SettingsIconRole.BACK_TO_TOP, listOf("home_browsing_title", "home_browsing")),
    Dynamic(R.string.settings_detail_dynamic, "推荐来源与动态", SettingsIconRole.DYNAMIC_UP_LIST, listOf("home_options")),
    Glass(R.string.settings_detail_glass, "玻璃效果调节", SettingsIconRole.LIQUID_GLASS_SCENES, listOf("animation_glass", ANIMATION_GLASS_PREVIEW)),
    Blur(R.string.settings_detail_blur, "模糊效果", SettingsIconRole.TOP_BAR_BLUR, listOf(ANIMATION_GLASS_HEADER, ANIMATION_GLASS_SURFACES)),
    Return(R.string.settings_detail_return, "页面与返回动画", SettingsIconRole.PREDICTIVE_BACK, listOf("animation_return")),
    Transition(R.string.settings_detail_transition, "卡片与视频转场", SettingsIconRole.CARD_TRANSITION_ANIMATION, listOf("animation_card_title", "animation_card")),
    Motion(R.string.settings_detail_motion, "控件与交互动效", SettingsIconRole.DRAG_FEEDBACK, listOf("animation_page_title", "animation_page")),
    Fold(R.string.settings_detail_fold, "折叠屏动效", SettingsIconRole.FOLDABLE_UNFOLD_EFFECT, listOf("animation_fold")),
    Touch(R.string.settings_detail_touch, "触感调节", SettingsIconRole.HAPTIC_TEXTURE, listOf("animation_touch")),

    Dock(R.string.nav_section_bottom, "底部导航", SettingsIconRole.BOTTOM_BAR, listOf(
        "navigation_display_title", "navigation_display", "navigation_current_title", "navigation_current",
        "navigation_available_title", "navigation_available", "navigation_restore",
    )),
    Behavior(R.string.nav_section_behavior, "导航行为", SettingsIconRole.NAVIGATION, listOf("navigation_behavior_title", "navigation_behavior")),
    Tabs(R.string.nav_section_top_tabs, "顶部标签", SettingsIconRole.HOME_FEED, listOf(
        "navigation_top_tabs_title", "navigation_top_tabs", "navigation_partition_title", "navigation_partition",
    )),
    Search(R.string.nav_section_search_tabs, "搜索分类栏", SettingsIconRole.LIST_SCOPED_SEARCH, listOf(
        "navigation_search_tabs_title", "navigation_search_tabs", "navigation_search_display_title", "navigation_search_display",
    )),
    Sidebar(R.string.nav_section_tablet, "平板导航", SettingsIconRole.TABLET_SECONDARY_TAB, listOf("navigation_tablet_title", "navigation_tablet")),

    Network(R.string.playback_network_hub_title, "网络与线路", SettingsIconRole.RESILIENT_VIDEO_BUFFER, listOf("playback_network_hub")),
    Saver(R.string.pb_section_data_saver, "省流量", SettingsIconRole.DATA_SAVER_MODE, listOf(SettingsSearchFocusIds.PLAYBACK_DATA_SAVER)),
    Speed(R.string.pb_section_speed, "播放速度", SettingsIconRole.PLAYBACK_SPEED, listOf(SettingsSearchFocusIds.PLAYBACK_SPEED)),
    Subtitles(R.string.pb_section_subtitles_autoplay, "字幕与连播", SettingsIconRole.SUBTITLE, listOf(SettingsSearchFocusIds.PLAYBACK_INTERACTION)),
    Background(R.string.pb_section_mini_bg, "小窗与后台", SettingsIconRole.BACKGROUND_PLAYBACK, listOf(SettingsSearchFocusIds.PLAYBACK_MINI_PLAYER)),
    Fullscreen(R.string.pb_page_fullscreen, "全屏与手势", SettingsIconRole.FULLSCREEN_GESTURE, listOf(SettingsSearchFocusIds.PLAYBACK_FULLSCREEN)),
    Comments(R.string.pb_section_interaction_comments, "互动与评论", SettingsIconRole.INTERACTION_COMMENT, listOf(SettingsSearchFocusIds.PLAYBACK_COMMENTS)),
    Decoder(R.string.pb_page_decoder, "视频解码", SettingsIconRole.HARDWARE_DECODER, listOf(SettingsSearchFocusIds.PLAYBACK_DECODER)),
    Diagnostics(R.string.pb_page_diagnostics, "播放器诊断", SettingsIconRole.DIAGNOSTICS, listOf(SettingsSearchFocusIds.PLAYBACK_DEBUG));

    val parent: BiliPaiNavKey
        get() = when (this) {
            in appearanceDetails -> BiliPaiNavKey.AppearanceSettings
            in homeDetails -> BiliPaiNavKey.HomeSettings
            in motionDetails -> BiliPaiNavKey.AnimationSettings
            in navigationDetails -> BiliPaiNavKey.BottomBarSettings
            else -> BiliPaiNavKey.PlaybackSettings
        }
}

internal val navigationDetails = listOf(
    SettingsDetail.Dock, SettingsDetail.Behavior, SettingsDetail.Tabs, SettingsDetail.Search, SettingsDetail.Sidebar,
)
internal val playbackDetails = listOf(
    SettingsDetail.Saver, SettingsDetail.Speed, SettingsDetail.Subtitles, SettingsDetail.Background,
    SettingsDetail.Fullscreen, SettingsDetail.Comments, SettingsDetail.Decoder, SettingsDetail.Diagnostics,
)

internal val appearanceDetails = listOf(
    SettingsDetail.Colors, SettingsDetail.Text, SettingsDetail.Controls, SettingsDetail.Splash, SettingsDetail.Display,
)
internal val homeDetails = listOf(
    SettingsDetail.Layout, SettingsDetail.Cards, SettingsDetail.Modules, SettingsDetail.Wallpaper,
    SettingsDetail.Refresh, SettingsDetail.Browse, SettingsDetail.Dynamic,
)
internal val motionDetails = listOf(
    SettingsDetail.Glass, SettingsDetail.Blur, SettingsDetail.Return, SettingsDetail.Transition,
    SettingsDetail.Motion, SettingsDetail.Fold, SettingsDetail.Touch,
)

internal fun settingsDetailFor(key: String): SettingsDetail? =
    SettingsDetail.entries.firstOrNull { key in it.keys }

internal class DetailNavigation(
    val page: SettingsDetail?,
    val list: LazyListState,
    val links: List<SettingsDetail>,
    val open: (SettingsDetail) -> Unit,
    val back: () -> Unit,
)

@Composable
internal fun rememberDetailNavigation(
    target: SettingsSearchTarget,
    onBack: () -> Unit,
    links: List<SettingsDetail>,
    fixed: SettingsDetail? = null,
): DetailNavigation {
    val owner = LocalSettingsContainerOwner.current
    val push = LocalSettingsSectionPush.current
    val routed = (owner as? BiliPaiNavKey.SettingsSection)?.detail
    val request by SettingsSearchFocusController.request.collectAsStateWithLifecycle()
    val focus = request?.takeIf { it.target == target && routed == null }
    // 使用技巧等旧入口仍会先提交定位，再打开分类。只在首次进入时接收该定位。
    var selected by rememberSaveable(target) {
        mutableStateOf(focus?.let { settingsDetailFor(settingsFocusKey(it.settingId, it.focusId)) })
    }
    val page = fixed ?: (routed ?: selected)?.takeIf { it in links }
    val rootList = rememberLazyListState()
    val list = if (page == null) rootList else key(page) { rememberLazyListState() }
    return DetailNavigation(page, list, links, { next ->
        focus?.let { SettingsSearchFocusController.clear(it.token) }
        if (push != null) push(BiliPaiNavKey.SettingsSection(next)) else selected = next
    }, if (push == null && selected != null) ({ selected = null }) else onBack)
}

@Composable
internal fun SettingsDetailLinks(
    links: List<SettingsDetail>,
    onOpen: (SettingsDetail) -> Unit,
    summary: @Composable (SettingsDetail) -> String? = { null },
) {
    Box(Modifier.padding(top = 8.dp, bottom = 16.dp)) {
        AppPreferenceGroup {
            SettingsDetailRows(links, onOpen, hasLeadingRow = false, summary = summary)
        }
    }
}

@Composable
internal fun SettingsDetailRows(
    links: List<SettingsDetail>,
    onOpen: (SettingsDetail) -> Unit,
    hasLeadingRow: Boolean,
    summary: @Composable (SettingsDetail) -> String?,
) {
    links.forEachIndexed { index, detail ->
        if (hasLeadingRow || index > 0) AppPreferenceDivider()
        SettingsNavigationContainerOrigin(
            target = BiliPaiNavKey.SettingsSection(detail),
            first = !hasLeadingRow && index == 0,
            last = index == links.lastIndex,
            onClick = { onOpen(detail) },
        ) { source, navigate ->
            AppPreference(
                icon = rememberSettingsSemanticIcon(detail.icon),
                title = stringResource(detail.title),
                value = summary(detail),
                contentModifier = source,
                onClick = navigate,
            )
        }
    }
}
