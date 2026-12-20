package com.android.purebilibili.core.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Comment
import androidx.compose.material.icons.automirrored.outlined.ExitToApp
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DynamicFeed
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.FolderCopy
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.FullscreenExit
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.PersonAddAlt1
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material.icons.outlined.ThumbUpOffAlt
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.WatchLater
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material.icons.rounded.Check
import com.android.purebilibili.core.theme.AppUiStyle
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Back as MiuixBack
import top.yukonga.miuix.kmp.icon.symbol.ChevronForward as MiuixChevronForward
import top.yukonga.miuix.kmp.icon.symbol.Close1 as MiuixClose
import top.yukonga.miuix.kmp.icon.symbol.Community as MiuixCommunity
import top.yukonga.miuix.kmp.icon.symbol.Copy as MiuixCopy
import top.yukonga.miuix.kmp.icon.symbol.Delete as MiuixDelete
import top.yukonga.miuix.kmp.icon.symbol.Download as MiuixDownload
import top.yukonga.miuix.kmp.icon.symbol.Email as MiuixEmail
import top.yukonga.miuix.kmp.icon.symbol.ExpandLess as MiuixExpandLess
import top.yukonga.miuix.kmp.icon.symbol.ExpandMore1 as MiuixExpandMore
import top.yukonga.miuix.kmp.icon.symbol.Favorites as MiuixFavorites
import top.yukonga.miuix.kmp.icon.symbol.FavoritesFill as MiuixFavoritesFill
import top.yukonga.miuix.kmp.icon.symbol.Forward as MiuixForward
import top.yukonga.miuix.kmp.icon.symbol.GridView as MiuixGridView
import top.yukonga.miuix.kmp.icon.symbol.Hide as MiuixHide
import top.yukonga.miuix.kmp.icon.symbol.HomeScreen as MiuixHome
import top.yukonga.miuix.kmp.icon.symbol.Info as MiuixInfo
import top.yukonga.miuix.kmp.icon.symbol.Link as MiuixLink
import top.yukonga.miuix.kmp.icon.symbol.ListView as MiuixListView
import top.yukonga.miuix.kmp.icon.symbol.Lock as MiuixLock
import top.yukonga.miuix.kmp.icon.symbol.More as MiuixMore
import top.yukonga.miuix.kmp.icon.symbol.Ok as MiuixOk
import top.yukonga.miuix.kmp.icon.symbol.Play as MiuixPlay
import top.yukonga.miuix.kmp.icon.symbol.Refresh as MiuixRefresh
import top.yukonga.miuix.kmp.icon.symbol.Remove1 as MiuixRemove
import top.yukonga.miuix.kmp.icon.symbol.Report as MiuixReport
import top.yukonga.miuix.kmp.icon.symbol.Search as MiuixSearch
import top.yukonga.miuix.kmp.icon.symbol.Settings as MiuixSettings
import top.yukonga.miuix.kmp.icon.symbol.Share as MiuixShare
import top.yukonga.miuix.kmp.icon.symbol.Show as MiuixShow
import top.yukonga.miuix.kmp.icon.symbol.Tune as MiuixTune
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * 语义图标映射测试：MD3 保留 Material 矢量，MIUIX 将具备明确语义对应的 Material 图标映射为原生 MiuixIcons。
 */
class AppIconsPresetPolicyTest {

    @Test
    fun `chrome icons map to unified vectors`() {
        assertEquals(Icons.AutoMirrored.Filled.ArrowBack, resolveAppBackIcon())
        assertEquals(Icons.Filled.Search, resolveAppSearchIcon())
        assertEquals(Icons.Filled.Clear, resolveAppClearIcon())
        assertEquals(Icons.AutoMirrored.Outlined.KeyboardArrowRight, resolveAppChevronForwardIcon())
        assertEquals(Icons.Outlined.KeyboardArrowDown, resolveAppChevronDownIcon())
        assertEquals(Icons.Outlined.KeyboardArrowUp, resolveAppChevronUpIcon())
    }

    @Test
    fun `service and panel icons map to unified vectors`() {
        assertEquals(Icons.Outlined.History, resolveAppHistoryIcon())
        assertEquals(Icons.Outlined.BookmarkBorder, resolveAppBookmarkIcon())
        assertEquals(Icons.Outlined.MailOutline, resolveAppInboxIcon())
        assertEquals(Icons.Filled.Search, resolveAppEmptyIcon())
        assertEquals(Icons.Outlined.LiveTv, resolveAppTvIcon())
        assertEquals(Icons.AutoMirrored.Outlined.ExitToApp, resolveAppLogoutIcon())
        assertEquals(Icons.Outlined.Timer, resolveAppTimerIcon())
        assertEquals(Icons.Outlined.MusicNote, resolveAppMusicIcon())
        assertEquals(Icons.Outlined.SwapHoriz, resolveAppFlipHorizontalIcon())
        assertEquals(Icons.Outlined.SwapVert, resolveAppFlipVerticalIcon())
        assertEquals(Icons.Outlined.Headphones, resolveAppHeadphonesIcon())
        assertEquals(Icons.Outlined.PlayCircleOutline, resolveAppQualityIcon())
        assertEquals(Icons.Outlined.Memory, resolveAppCodecIcon())
        assertEquals(Icons.Outlined.Speed, resolveAppSpeedIcon())
        assertEquals(Icons.Outlined.TouchApp, resolveAppGestureTapIcon())
        assertEquals(Icons.Outlined.Wifi, resolveAppWifiIcon())
        assertEquals(Icons.Outlined.PersonAddAlt1, resolveAppProfileAddIcon())
        assertEquals(Icons.Outlined.Lock, resolveAppLockIcon())
        assertEquals(Icons.Outlined.BarChart, resolveAppAnalyticsIcon())
        assertEquals(Icons.Outlined.Info, resolveAppInfoIcon())
        assertEquals(Icons.Outlined.NotificationsNone, resolveAppNotificationIcon())
        assertEquals(Icons.Outlined.AutoAwesome, resolveAppSparklesIcon())
        assertEquals(Icons.Outlined.WatchLater, resolveAppWatchLaterIcon())
        assertEquals(AppIcons.BiliCoin, resolveAppCoinIcon())
    }

    @Test
    fun `navigation and interaction icons map to unified vectors`() {
        assertEquals(Icons.Outlined.Home, resolveAppHomeIcon())
        assertEquals(Icons.Outlined.DynamicFeed, resolveAppDynamicIcon())
        assertEquals(Icons.Outlined.PlayArrow, resolveAppPlayIcon())
        assertEquals(Icons.Outlined.FolderCopy, resolveAppCollectionIcon())
        assertEquals(Icons.AutoMirrored.Outlined.Comment, resolveAppCommentIcon())
        assertEquals(Icons.Outlined.ThumbUpOffAlt, resolveAppLikeIcon())
        assertEquals(Icons.Outlined.Share, resolveAppShareIcon())
        assertEquals(Icons.Outlined.Visibility, resolveAppVisibilityOnIcon())
        assertEquals(Icons.Outlined.VisibilityOff, resolveAppVisibilityOffIcon())
    }

    @Test
    fun `platform icon helper keeps material vectors by default and maps to miuix when active`() {
        assertEquals(Icons.Outlined.Home, resolvePlatformIcon(Icons.Outlined.Home))
        assertEquals(MiuixIcons.Symbol.MiuixHome.toCachedImageVector(), resolvePlatformIcon(Icons.Outlined.Home, AppSemanticIconFamily.MIUIX))
        assertEquals(MiuixIcons.Symbol.MiuixClose.toCachedImageVector(), resolvePlatformIcon(Icons.Outlined.Close, AppSemanticIconFamily.MIUIX))
        assertEquals(MiuixIcons.Symbol.MiuixOk.toCachedImageVector(), resolvePlatformIcon(Icons.Rounded.Check, AppSemanticIconFamily.MIUIX))
        assertEquals(MiuixIcons.Symbol.MiuixCopy.toCachedImageVector(), resolvePlatformIcon(Icons.Outlined.ContentCopy, AppSemanticIconFamily.MIUIX))
        assertEquals(MiuixIcons.Symbol.MiuixTune.toCachedImageVector(), resolvePlatformIcon(Icons.Outlined.Tune, AppSemanticIconFamily.MIUIX))
        assertEquals(MiuixIcons.Symbol.MiuixForward.toCachedImageVector(), resolvePlatformIcon(Icons.Outlined.OpenInNew, AppSemanticIconFamily.MIUIX))
        assertEquals(MiuixIcons.Symbol.MiuixExpandMore.toCachedImageVector(), resolvePlatformIcon(Icons.Outlined.Fullscreen, AppSemanticIconFamily.MIUIX))
        assertEquals(MiuixIcons.Symbol.MiuixExpandLess.toCachedImageVector(), resolvePlatformIcon(Icons.Outlined.FullscreenExit, AppSemanticIconFamily.MIUIX))
        assertEquals(MiuixIcons.Symbol.MiuixFavorites.toCachedImageVector(), resolvePlatformIcon(Icons.Outlined.FavoriteBorder, AppSemanticIconFamily.MIUIX))
        assertEquals(MiuixIcons.Symbol.MiuixFavoritesFill.toCachedImageVector(), resolvePlatformIcon(Icons.Filled.Favorite, AppSemanticIconFamily.MIUIX))
        assertEquals(MiuixIcons.Symbol.MiuixReport.toCachedImageVector(), resolvePlatformIcon(Icons.Outlined.ErrorOutline, AppSemanticIconFamily.MIUIX))
    }

    @Test
    fun `miuix icon family resolves semantic helpers to native miuix glyphs`() {
        val miuix = AppSemanticIconFamily.MIUIX
        assertEquals(MiuixIcons.Symbol.MiuixBack.toCachedImageVector(), resolveAppBackIcon(miuix))
        assertEquals(MiuixIcons.Symbol.MiuixSettings.toCachedImageVector(), resolveAppSettingsIcon(miuix))
        assertEquals(MiuixIcons.Symbol.MiuixMore.toCachedImageVector(), resolveAppMoreIcon(miuix))
        assertEquals(MiuixIcons.Symbol.MiuixSearch.toCachedImageVector(), resolveAppSearchIcon(miuix))
        assertEquals(MiuixIcons.Symbol.MiuixClose.toCachedImageVector(), resolveAppClearIcon(miuix))
        assertEquals(MiuixIcons.Symbol.MiuixChevronForward.toCachedImageVector(), resolveAppChevronForwardIcon(miuix))
        assertEquals(MiuixIcons.Symbol.MiuixRefresh.toCachedImageVector(), resolveAppRefreshIcon(miuix))
        assertEquals(MiuixIcons.Symbol.MiuixDownload.toCachedImageVector(), resolveAppDownloadIcon(miuix))
        assertEquals(MiuixIcons.Symbol.MiuixShare.toCachedImageVector(), resolveAppShareIcon(miuix))
        assertEquals(MiuixIcons.Symbol.MiuixDelete.toCachedImageVector(), resolveAppDeleteIcon(miuix))
        assertEquals(MiuixIcons.Symbol.MiuixInfo.toCachedImageVector(), resolveAppInfoIcon(miuix))
        assertEquals(MiuixIcons.Symbol.MiuixReport.toCachedImageVector(), resolveAppWarningIcon(miuix))
        assertEquals(MiuixIcons.Symbol.MiuixReport.toCachedImageVector(), resolveAppErrorIcon(miuix))
        assertEquals(MiuixIcons.Symbol.MiuixRemove.toCachedImageVector(), resolveAppLogoutIcon(miuix))
        assertEquals(MiuixIcons.Symbol.MiuixShow.toCachedImageVector(), resolveAppVisibilityOnIcon(miuix))
        assertEquals(MiuixIcons.Symbol.MiuixHide.toCachedImageVector(), resolveAppVisibilityOffIcon(miuix))
        assertEquals(MiuixIcons.Symbol.MiuixLock.toCachedImageVector(), resolveAppLockIcon(miuix))
        assertEquals(MiuixIcons.Symbol.MiuixCommunity.toCachedImageVector(), resolveAppDynamicIcon(miuix))
        assertEquals(MiuixIcons.Symbol.MiuixEmail.toCachedImageVector(), resolveAppInboxIcon(miuix))
        assertEquals(MiuixIcons.Symbol.MiuixPlay.toCachedImageVector(), resolveAppPlayIcon(miuix))
        assertEquals(MiuixIcons.Symbol.MiuixLink.toCachedImageVector(), resolveAppLinkIcon(miuix))
        assertEquals(MiuixIcons.Symbol.MiuixListView.toCachedImageVector(), resolveAppListLayoutIcon(miuix))
        assertEquals(MiuixIcons.Symbol.MiuixGridView.toCachedImageVector(), resolveAppGridLayoutIcon(miuix))
    }

    @Test
    fun `miuix mapping preserves icons without faithful native equivalents`() {
        val miuix = AppSemanticIconFamily.MIUIX
        assertEquals(Icons.Outlined.KeyboardArrowDown, resolveAppChevronDownIcon(miuix))
        assertEquals(Icons.Outlined.KeyboardArrowUp, resolveAppChevronUpIcon(miuix))
        assertEquals(Icons.Outlined.BookmarkBorder, resolveAppBookmarkIcon(miuix))
        assertEquals(Icons.Outlined.ThumbUpOffAlt, resolveAppLikeIcon(miuix))
        assertEquals(AppIcons.BiliCoin, resolveAppCoinIcon(miuix))
        assertEquals(Icons.Outlined.Bolt, resolvePlatformIcon(Icons.Outlined.Bolt, miuix))
        val miuixSearch = MiuixIcons.Symbol.MiuixSearch.toCachedImageVector()
        assertEquals(miuixSearch, resolvePlatformIcon(miuixSearch, miuix))
    }

    @Test
    fun `semantic icon family follows miuix theme unless md3 monochrome line is explicitly selected`() {
        assertEquals(AppSemanticIconFamily.MATERIAL, resolveAppSemanticIconFamily(AppUiStyle.MATERIAL3, AppIconStyle.AUTO))
        assertEquals(AppSemanticIconFamily.MIUIX, resolveAppSemanticIconFamily(AppUiStyle.MIUIX, AppIconStyle.AUTO))
        assertEquals(AppSemanticIconFamily.MIUIX, resolveAppSemanticIconFamily(AppUiStyle.MIUIX, AppIconStyle.SOFT_COLORFUL))
        assertEquals(AppSemanticIconFamily.MIUIX, resolveAppSemanticIconFamily(AppUiStyle.MIUIX, AppIconStyle.VIVID_COLORFUL))
        assertEquals(AppSemanticIconFamily.MIUIX, resolveAppSemanticIconFamily(AppUiStyle.MIUIX, AppIconStyle.THEME_CONTAINER))
        assertEquals(AppSemanticIconFamily.MATERIAL, resolveAppSemanticIconFamily(AppUiStyle.MIUIX, AppIconStyle.MD3_STANDARD))
    }

    @Test
    fun `canonical material key extracts glyph name and detects filled style`() {
        assertEquals("ArrowBack", resolveMaterialIconCanonicalKey(Icons.AutoMirrored.Filled.ArrowBack))
        assertEquals("Close", resolveMaterialIconCanonicalKey(Icons.Outlined.Close))
        assertEquals("Check", resolveMaterialIconCanonicalKey(Icons.Rounded.Check))
        assertEquals("Comment", resolveMaterialIconCanonicalKey(Icons.AutoMirrored.Outlined.Comment))
        assertEquals(true, isMaterialIconFilledStyle(Icons.Filled.Favorite))
        assertEquals(true, isMaterialIconFilledStyle(Icons.Rounded.Check))
        assertEquals(false, isMaterialIconFilledStyle(Icons.Outlined.FavoriteBorder))
        assertEquals(false, isMaterialIconFilledStyle(Icons.AutoMirrored.Outlined.Comment))
        assertEquals(null, resolveMaterialIconCanonicalKey(MiuixIcons.Symbol.MiuixSearch.toCachedImageVector()))
        assertEquals(null, resolveMaterialIconCanonicalKey(AppIcons.BiliCoin))
    }
}
