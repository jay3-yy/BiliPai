package com.android.purebilibili.feature.home.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import com.android.purebilibili.R
import com.android.purebilibili.core.ui.LocalAppPhosphorDrawableResolver
import com.android.purebilibili.core.ui.toCachedImageVector
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Community
import top.yukonga.miuix.kmp.icon.symbol.Contacts
import top.yukonga.miuix.kmp.icon.symbol.ContactsCircle
import top.yukonga.miuix.kmp.icon.symbol.Favorites
import top.yukonga.miuix.kmp.icon.symbol.Folder
import top.yukonga.miuix.kmp.icon.symbol.GridView
import top.yukonga.miuix.kmp.icon.symbol.HomeScreen
import top.yukonga.miuix.kmp.icon.symbol.Music1
import top.yukonga.miuix.kmp.icon.symbol.Notes
import top.yukonga.miuix.kmp.icon.symbol.Play
import top.yukonga.miuix.kmp.icon.symbol.Recording
import top.yukonga.miuix.kmp.icon.symbol.Settings
import top.yukonga.miuix.kmp.icon.symbol.Stopwatch
import top.yukonga.miuix.kmp.icon.symbol.Store
import top.yukonga.miuix.kmp.icon.symbol.Tasks
import top.yukonga.miuix.kmp.icon.symbol.Theme
import top.yukonga.miuix.kmp.icon.symbol.TopDownloads
import top.yukonga.miuix.kmp.symbol.SymbolWeights

private enum class HomeNavigationIconRole {
    HOME,
    DYNAMIC,
    STORY,
    HISTORY,
    LISTEN_VIDEO,
    PROFILE,
    FAVORITE,
    FAVORITE_SUBSCRIBED,
    LIVE,
    WATCH_LATER,
    SETTINGS,
    PLUGINS,
    FOLLOW,
    POPULAR,
    ANIME,
    GAME,
    PARTITION,
    KNOWLEDGE,
    TECH,
    SUBSCRIPTIONS,
}

internal enum class HomeNavigationIconSource {
    MIUIX,
}

private fun resolveHomeNavigationIconRole(tabId: String): HomeNavigationIconRole = when (tabId.trim().uppercase()) {
    "HOME", "RECOMMEND" -> HomeNavigationIconRole.HOME
    "DYNAMIC" -> HomeNavigationIconRole.DYNAMIC
    "STORY" -> HomeNavigationIconRole.STORY
    "HISTORY" -> HomeNavigationIconRole.HISTORY
    "LISTEN_VIDEO" -> HomeNavigationIconRole.LISTEN_VIDEO
    "PROFILE" -> HomeNavigationIconRole.PROFILE
    "FAVORITE" -> HomeNavigationIconRole.FAVORITE
    "FAVORITE_SUBSCRIBED" -> HomeNavigationIconRole.FAVORITE_SUBSCRIBED
    "LIVE" -> HomeNavigationIconRole.LIVE
    "WATCHLATER", "WATCH_LATER" -> HomeNavigationIconRole.WATCH_LATER
    "SETTINGS" -> HomeNavigationIconRole.SETTINGS
    "PLUGINS" -> HomeNavigationIconRole.PLUGINS
    "FOLLOW" -> HomeNavigationIconRole.FOLLOW
    "POPULAR" -> HomeNavigationIconRole.POPULAR
    "ANIME" -> HomeNavigationIconRole.ANIME
    "GAME" -> HomeNavigationIconRole.GAME
    "PARTITION" -> HomeNavigationIconRole.PARTITION
    "KNOWLEDGE" -> HomeNavigationIconRole.KNOWLEDGE
    "TECH" -> HomeNavigationIconRole.TECH
    "SUBSCRIPTIONS" -> HomeNavigationIconRole.SUBSCRIPTIONS
    else -> HomeNavigationIconRole.HOME
}

internal fun resolveMiuixPreferredHomeNavigationIconSource(
    tabId: String,
): HomeNavigationIconSource {
    resolveHomeNavigationIconRole(tabId)
    return HomeNavigationIconSource.MIUIX
}

/**
 * 首页底栏、侧栏和顶部分区的唯一图标入口。
 */
@Composable
internal fun resolveMiuixPreferredHomeNavigationIcon(
    tabId: String,
    selected: Boolean = false,
): ImageVector {
    val role = resolveHomeNavigationIconRole(tabId)
    if (LocalAppPhosphorDrawableResolver.current != null) {
        return ImageVector.vectorResource(resolvePhosphorHomeNavigationResource(role, selected))
    }
    return resolveMiuixHomeNavigationIcon(role, selected)
}

internal fun resolvePhosphorBottomNavigationResource(
    item: BottomNavItem,
    selected: Boolean,
): Int = resolvePhosphorHomeNavigationResource(
    role = when (item) {
        BottomNavItem.HOME -> HomeNavigationIconRole.HOME
        BottomNavItem.DYNAMIC -> HomeNavigationIconRole.DYNAMIC
        BottomNavItem.STORY -> HomeNavigationIconRole.STORY
        BottomNavItem.HISTORY -> HomeNavigationIconRole.HISTORY
        BottomNavItem.LISTEN_VIDEO -> HomeNavigationIconRole.LISTEN_VIDEO
        BottomNavItem.PROFILE -> HomeNavigationIconRole.PROFILE
        BottomNavItem.FAVORITE -> HomeNavigationIconRole.FAVORITE
        BottomNavItem.FAVORITE_SUBSCRIBED -> HomeNavigationIconRole.FAVORITE_SUBSCRIBED
        BottomNavItem.SUBSCRIPTIONS -> HomeNavigationIconRole.SUBSCRIPTIONS
        BottomNavItem.LIVE -> HomeNavigationIconRole.LIVE
        BottomNavItem.WATCHLATER -> HomeNavigationIconRole.WATCH_LATER
        BottomNavItem.SETTINGS -> HomeNavigationIconRole.SETTINGS
        BottomNavItem.PLUGINS -> HomeNavigationIconRole.PLUGINS
    },
    selected = selected,
)

private fun resolvePhosphorHomeNavigationResource(
    role: HomeNavigationIconRole,
    selected: Boolean,
): Int = when (role) {
    HomeNavigationIconRole.HOME -> if (selected) R.drawable.ph_house_fill_24 else R.drawable.ph_house_24
    HomeNavigationIconRole.DYNAMIC -> if (selected) R.drawable.ph_chat_circle_fill_24 else R.drawable.ph_chat_circle_24
    HomeNavigationIconRole.STORY, HomeNavigationIconRole.ANIME ->
        if (selected) R.drawable.ph_play_circle_fill_24 else R.drawable.ph_play_circle_24
    HomeNavigationIconRole.HISTORY ->
        if (selected) R.drawable.ph_clock_counter_clockwise_fill_24 else R.drawable.ph_clock_counter_clockwise_24
    HomeNavigationIconRole.LISTEN_VIDEO ->
        if (selected) R.drawable.ph_music_notes_fill_24 else R.drawable.ph_music_notes_24
    HomeNavigationIconRole.PROFILE ->
        if (selected) R.drawable.ph_user_circle_fill_24 else R.drawable.ph_user_circle_24
    HomeNavigationIconRole.FAVORITE -> if (selected) R.drawable.ph_star_fill_24 else R.drawable.ph_star_24
    HomeNavigationIconRole.FAVORITE_SUBSCRIBED ->
        if (selected) R.drawable.ph_bookmarks_fill_24 else R.drawable.ph_bookmarks_24
    HomeNavigationIconRole.LIVE -> if (selected) R.drawable.ph_broadcast_fill_24 else R.drawable.ph_broadcast_24
    HomeNavigationIconRole.WATCH_LATER -> if (selected) R.drawable.ph_clock_fill_24 else R.drawable.ph_clock_24
    HomeNavigationIconRole.SETTINGS -> if (selected) R.drawable.ph_gear_fill_24 else R.drawable.ph_gear_24
    HomeNavigationIconRole.PLUGINS ->
        if (selected) R.drawable.ph_puzzle_piece_fill_24 else R.drawable.ph_puzzle_piece_24
    HomeNavigationIconRole.FOLLOW -> if (selected) R.drawable.ph_user_fill_24 else R.drawable.ph_user_24
    HomeNavigationIconRole.POPULAR -> if (selected) R.drawable.ph_fire_fill_24 else R.drawable.ph_fire_24
    HomeNavigationIconRole.GAME ->
        if (selected) R.drawable.ph_game_controller_fill_24 else R.drawable.ph_game_controller_24
    HomeNavigationIconRole.PARTITION -> if (selected) R.drawable.ph_grid_four_fill_24 else R.drawable.ph_grid_four_24
    HomeNavigationIconRole.KNOWLEDGE -> if (selected) R.drawable.ph_book_open_fill_24 else R.drawable.ph_book_open_24
    HomeNavigationIconRole.TECH -> if (selected) R.drawable.ph_cpu_fill_24 else R.drawable.ph_cpu_24
    HomeNavigationIconRole.SUBSCRIPTIONS -> if (selected) R.drawable.ph_rss_bold_24 else R.drawable.ph_rss_24
}

/** Top tabs share the same selected glyph for the same role. */
private fun resolveMiuixNavigationFilledResource(role: HomeNavigationIconRole): Int? = when (role) {
    HomeNavigationIconRole.HOME -> R.drawable.ms_home_fill_24
    HomeNavigationIconRole.DYNAMIC -> R.drawable.bp_nav_community_filled_24
    HomeNavigationIconRole.STORY, HomeNavigationIconRole.ANIME -> R.drawable.ic_home_nav_story_filled
    HomeNavigationIconRole.HISTORY -> R.drawable.ms_history_fill_24
    HomeNavigationIconRole.LISTEN_VIDEO -> R.drawable.bp_nav_music_filled_24
    HomeNavigationIconRole.PROFILE -> R.drawable.ic_home_nav_profile_filled
    HomeNavigationIconRole.FAVORITE -> R.drawable.bp_nav_favorite_filled_24
    HomeNavigationIconRole.FAVORITE_SUBSCRIBED -> R.drawable.ph_bookmarks_24
    HomeNavigationIconRole.LIVE -> R.drawable.ic_home_nav_live_filled
    HomeNavigationIconRole.WATCH_LATER -> R.drawable.ms_watch_later_fill_24
    HomeNavigationIconRole.SETTINGS -> null
    HomeNavigationIconRole.PLUGINS -> R.drawable.bp_nav_folder_filled_24
    HomeNavigationIconRole.FOLLOW -> R.drawable.ms_person_fill_24
    HomeNavigationIconRole.POPULAR -> R.drawable.ms_trending_up_fill_24
    HomeNavigationIconRole.GAME -> R.drawable.bp_nav_store_filled_24
    HomeNavigationIconRole.PARTITION -> R.drawable.ms_grid_view_fill_24
    HomeNavigationIconRole.KNOWLEDGE -> R.drawable.bp_nav_notes_filled_24
    HomeNavigationIconRole.TECH -> R.drawable.bp_nav_palette_filled_24
    HomeNavigationIconRole.SUBSCRIPTIONS -> R.drawable.ms_rss_feed_24
}

/**
 * 底栏与侧栏的选中态和未选中态共用字形，由颜色、胶囊和标签字重表达选中状态。
 * 顶部分区仍沿用 [resolveMiuixPreferredHomeNavigationIcon] 的共享映射。
 */
@Suppress("UNUSED_PARAMETER")
@Composable
internal fun resolveMiuixBottomNavigationIcon(
    item: BottomNavItem,
    selected: Boolean,
): ImageVector {
    if (LocalAppPhosphorDrawableResolver.current != null) {
        return ImageVector.vectorResource(resolvePhosphorBottomNavigationResource(item, selected))
    }
    return when (item) {
    BottomNavItem.HOME -> MiuixIcons.Symbol.HomeScreen.toCachedImageVector(SymbolWeights.Regular)
    BottomNavItem.DYNAMIC -> MiuixIcons.Symbol.Community.toCachedImageVector(SymbolWeights.Regular)
    BottomNavItem.STORY -> MiuixIcons.Symbol.Play.toCachedImageVector(SymbolWeights.Regular)
    BottomNavItem.HISTORY -> ImageVector.vectorResource(R.drawable.bp_nav_history_outline_24)
    BottomNavItem.LISTEN_VIDEO -> MiuixIcons.Symbol.Music1.toCachedImageVector(SymbolWeights.Regular)
    BottomNavItem.PROFILE -> MiuixIcons.Symbol.ContactsCircle.toCachedImageVector(SymbolWeights.Regular)
    BottomNavItem.FAVORITE -> MiuixIcons.Symbol.Favorites.toCachedImageVector(SymbolWeights.Regular)
    BottomNavItem.FAVORITE_SUBSCRIBED -> MiuixIcons.Symbol.Tasks.toCachedImageVector(SymbolWeights.Regular)
    BottomNavItem.SUBSCRIPTIONS -> MiuixIcons.Symbol.Notes.toCachedImageVector(SymbolWeights.Regular)
    BottomNavItem.LIVE -> MiuixIcons.Symbol.Recording.toCachedImageVector(SymbolWeights.Regular)
    BottomNavItem.WATCHLATER -> MiuixIcons.Symbol.Stopwatch.toCachedImageVector(SymbolWeights.Regular)
    BottomNavItem.SETTINGS -> MiuixIcons.Symbol.Settings.toCachedImageVector(SymbolWeights.Regular)
    BottomNavItem.PLUGINS -> MiuixIcons.Symbol.Folder.toCachedImageVector(SymbolWeights.Regular)
    }
}

@Composable
private fun resolveMiuixHomeNavigationIcon(
    role: HomeNavigationIconRole,
    selected: Boolean,
): ImageVector {
    if (selected) {
        val filledResource = resolveMiuixNavigationFilledResource(role)
        if (filledResource != null) return ImageVector.vectorResource(filledResource)
    }
    return when (role) {
        HomeNavigationIconRole.HOME -> ImageVector.vectorResource(R.drawable.bp_nav_home_outline_24)
        HomeNavigationIconRole.DYNAMIC -> MiuixIcons.Symbol.Community.toCachedImageVector(SymbolWeights.Light)
        HomeNavigationIconRole.STORY -> MiuixIcons.Symbol.Play.toCachedImageVector(SymbolWeights.Light)
        HomeNavigationIconRole.HISTORY -> ImageVector.vectorResource(R.drawable.bp_nav_history_outline_24)
        HomeNavigationIconRole.LISTEN_VIDEO -> MiuixIcons.Symbol.Music1.toCachedImageVector(SymbolWeights.Light)
        HomeNavigationIconRole.PROFILE -> MiuixIcons.Symbol.ContactsCircle.toCachedImageVector(SymbolWeights.Light)
        HomeNavigationIconRole.FAVORITE -> MiuixIcons.Symbol.Favorites.toCachedImageVector(SymbolWeights.Light)
        HomeNavigationIconRole.FAVORITE_SUBSCRIBED -> MiuixIcons.Symbol.Tasks.toCachedImageVector(SymbolWeights.Light)
        HomeNavigationIconRole.LIVE -> MiuixIcons.Symbol.Recording.toCachedImageVector(SymbolWeights.Light)
        HomeNavigationIconRole.WATCH_LATER -> MiuixIcons.Symbol.Stopwatch.toCachedImageVector(SymbolWeights.Light)
        HomeNavigationIconRole.SETTINGS -> MiuixIcons.Symbol.Settings.toCachedImageVector(
            if (selected) SymbolWeights.Demibold else SymbolWeights.Light
        )
        HomeNavigationIconRole.PLUGINS -> MiuixIcons.Symbol.Folder.toCachedImageVector(SymbolWeights.Light)
        HomeNavigationIconRole.FOLLOW -> MiuixIcons.Symbol.Contacts.toCachedImageVector(SymbolWeights.Light)
        HomeNavigationIconRole.POPULAR -> MiuixIcons.Symbol.TopDownloads.toCachedImageVector(SymbolWeights.Light)
        HomeNavigationIconRole.ANIME -> MiuixIcons.Symbol.Play.toCachedImageVector(SymbolWeights.Light)
        HomeNavigationIconRole.GAME -> MiuixIcons.Symbol.Store.toCachedImageVector(SymbolWeights.Light)
        HomeNavigationIconRole.PARTITION -> MiuixIcons.Symbol.GridView.toCachedImageVector(SymbolWeights.Light)
        HomeNavigationIconRole.KNOWLEDGE -> MiuixIcons.Symbol.Notes.toCachedImageVector(SymbolWeights.Light)
        HomeNavigationIconRole.TECH -> MiuixIcons.Symbol.Theme.toCachedImageVector(SymbolWeights.Light)
        HomeNavigationIconRole.SUBSCRIPTIONS -> ImageVector.vectorResource(R.drawable.ms_rss_feed_24)
    }
}
