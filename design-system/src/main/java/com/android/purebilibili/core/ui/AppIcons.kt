package com.android.purebilibili.core.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Comment
import androidx.compose.material.icons.automirrored.outlined.ExitToApp
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.DynamicFeed
import androidx.compose.material.icons.outlined.FolderCopy
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.PersonAddAlt1
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.ThumbUpOffAlt
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.WatchLater
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Folder as MaterialFolder
import androidx.compose.material.icons.outlined.Photo as MaterialPhoto
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Add as MiuixAdd
import top.yukonga.miuix.kmp.icon.extended.AddCircle as MiuixAddCircle
import top.yukonga.miuix.kmp.icon.extended.Back as MiuixBack
import top.yukonga.miuix.kmp.icon.extended.Backup as MiuixBackup
import top.yukonga.miuix.kmp.icon.extended.ChevronBackward as MiuixChevronBackward
import top.yukonga.miuix.kmp.icon.extended.ChevronForward as MiuixChevronForward
import top.yukonga.miuix.kmp.icon.extended.Close as MiuixClose
import top.yukonga.miuix.kmp.icon.extended.Community as MiuixCommunity
import top.yukonga.miuix.kmp.icon.extended.Contacts as MiuixContacts
import top.yukonga.miuix.kmp.icon.extended.ContactsCircle as MiuixContactsCircle
import top.yukonga.miuix.kmp.icon.extended.Copy as MiuixCopy
import top.yukonga.miuix.kmp.icon.extended.Cut as MiuixCut
import top.yukonga.miuix.kmp.icon.extended.Delete as MiuixDelete
import top.yukonga.miuix.kmp.icon.extended.Download as MiuixDownload
import top.yukonga.miuix.kmp.icon.extended.Edit as MiuixEdit
import top.yukonga.miuix.kmp.icon.extended.Email as MiuixEmail
import top.yukonga.miuix.kmp.icon.extended.ExpandLess as MiuixExpandLess
import top.yukonga.miuix.kmp.icon.extended.ExpandMore as MiuixExpandMore
import top.yukonga.miuix.kmp.icon.extended.Favorites as MiuixFavorites
import top.yukonga.miuix.kmp.icon.extended.FavoritesFill as MiuixFavoritesFill
import top.yukonga.miuix.kmp.icon.extended.Filter as MiuixFilter
import top.yukonga.miuix.kmp.icon.extended.Folder as MiuixFolder
import top.yukonga.miuix.kmp.icon.extended.FolderFill as MiuixFolderFill
import top.yukonga.miuix.kmp.icon.extended.Forward as MiuixForward
import top.yukonga.miuix.kmp.icon.extended.GridView as MiuixGridView
import top.yukonga.miuix.kmp.icon.extended.Help as MiuixHelp
import top.yukonga.miuix.kmp.icon.extended.Hide as MiuixHide
import top.yukonga.miuix.kmp.icon.extended.Home as MiuixHome
import top.yukonga.miuix.kmp.icon.extended.Image as MiuixImage
import top.yukonga.miuix.kmp.icon.extended.Import as MiuixImport
import top.yukonga.miuix.kmp.icon.extended.Info as MiuixInfo
import top.yukonga.miuix.kmp.icon.extended.Link as MiuixLink
import top.yukonga.miuix.kmp.icon.extended.ListView as MiuixListView
import top.yukonga.miuix.kmp.icon.extended.Location as MiuixLocation
import top.yukonga.miuix.kmp.icon.extended.Lock as MiuixLock
import top.yukonga.miuix.kmp.icon.extended.Mic as MiuixMic
import top.yukonga.miuix.kmp.icon.extended.MicSlash as MiuixMicSlash
import top.yukonga.miuix.kmp.icon.extended.More as MiuixMore
import top.yukonga.miuix.kmp.icon.extended.Music as MiuixMusic
import top.yukonga.miuix.kmp.icon.extended.Notes as MiuixNotes
import top.yukonga.miuix.kmp.icon.extended.Ok as MiuixOk
import top.yukonga.miuix.kmp.icon.extended.Pause as MiuixPause
import top.yukonga.miuix.kmp.icon.extended.Phone as MiuixPhone
import top.yukonga.miuix.kmp.icon.extended.Pin as MiuixPin
import top.yukonga.miuix.kmp.icon.extended.Play as MiuixPlay
import top.yukonga.miuix.kmp.icon.extended.Playlist as MiuixPlaylist
import top.yukonga.miuix.kmp.icon.extended.Recent as MiuixRecent
import top.yukonga.miuix.kmp.icon.extended.Redo as MiuixRedo
import top.yukonga.miuix.kmp.icon.extended.Refresh as MiuixRefresh
import top.yukonga.miuix.kmp.icon.extended.Remove as MiuixRemove
import top.yukonga.miuix.kmp.icon.extended.Report as MiuixReport
import top.yukonga.miuix.kmp.icon.extended.Reset as MiuixReset
import top.yukonga.miuix.kmp.icon.extended.RotateLeft as MiuixRotateLeft
import top.yukonga.miuix.kmp.icon.extended.Scan as MiuixScan
import top.yukonga.miuix.kmp.icon.extended.ScreenCapture as MiuixScreenCapture
import top.yukonga.miuix.kmp.icon.extended.ScreenMirroring as MiuixScreenMirroring
import top.yukonga.miuix.kmp.icon.extended.Search as MiuixSearch
import top.yukonga.miuix.kmp.icon.extended.SelectAll as MiuixSelectAll
import top.yukonga.miuix.kmp.icon.extended.Send as MiuixSend
import top.yukonga.miuix.kmp.icon.extended.Settings as MiuixSettings
import top.yukonga.miuix.kmp.icon.extended.Share as MiuixShare
import top.yukonga.miuix.kmp.icon.extended.Show as MiuixShow
import top.yukonga.miuix.kmp.icon.extended.Sidebar as MiuixSidebar
import top.yukonga.miuix.kmp.icon.extended.Sort as MiuixSort
import top.yukonga.miuix.kmp.icon.extended.Stopwatch as MiuixStopwatch
import top.yukonga.miuix.kmp.icon.extended.Theme as MiuixThemeIcon
import top.yukonga.miuix.kmp.icon.extended.Timer as MiuixTimer
import top.yukonga.miuix.kmp.icon.extended.Translate as MiuixTranslate
import top.yukonga.miuix.kmp.icon.extended.Tune as MiuixTune
import top.yukonga.miuix.kmp.icon.extended.Undo as MiuixUndo
import top.yukonga.miuix.kmp.icon.extended.Unlock as MiuixUnlock
import top.yukonga.miuix.kmp.icon.extended.UploadCloud as MiuixUploadCloud
import top.yukonga.miuix.kmp.icon.extended.VolumeOff as MiuixVolumeOff
import top.yukonga.miuix.kmp.icon.extended.VolumeUp as MiuixVolumeUp

object AppIcons {
    val Telegram: ImageVector
        get() {
            if (_telegram != null) return _telegram!!
            _telegram = ImageVector.Builder(
                name = "Telegram",
                defaultWidth = 24.0.dp,
                defaultHeight = 24.0.dp,
                viewportWidth = 24.0f,
                viewportHeight = 24.0f
            ).apply {
                // Background Circle
                path(
                    fill = SolidColor(Color(0xFF2FA6D9)), // Official Telegram Blue
                    fillAlpha = 1f,
                    stroke = null,
                    strokeAlpha = 1f,
                    strokeLineWidth = 1.0f,
                    strokeLineCap = StrokeCap.Butt,
                    strokeLineJoin = StrokeJoin.Miter,
                    strokeLineMiter = 1.0f,
                    pathFillType = PathFillType.NonZero
                ) {
                    moveTo(12.0f, 12.0f)
                    moveTo(12.0f, 0.0f)
                    curveTo(5.373f, 0.0f, 0.0f, 5.373f, 0.0f, 12.0f)
                    curveTo(0.0f, 18.627f, 5.373f, 24.0f, 12.0f, 24.0f)
                    curveTo(18.627f, 24.0f, 24.0f, 18.627f, 24.0f, 12.0f)
                    curveTo(24.0f, 5.373f, 18.627f, 0.0f, 12.0f, 0.0f)
                    close()
                }
                // Paper Plane
                path(
                    fill = SolidColor(Color.White),
                    fillAlpha = 1f,
                    stroke = null,
                    strokeAlpha = 1f,
                    strokeLineWidth = 1.0f,
                    strokeLineCap = StrokeCap.Butt,
                    strokeLineJoin = StrokeJoin.Miter,
                    strokeLineMiter = 1.0f,
                    pathFillType = PathFillType.NonZero
                ) {
                    moveTo(5.346f, 11.536f)
                    lineTo(17.965f, 6.703f)
                    curveTo(18.572f, 6.471f, 18.827f, 7.214f, 18.36f, 7.625f)
                    lineTo(8.514f, 16.294f)
                    lineTo(8.406f, 16.388f)
                    lineTo(8.396f, 16.398f)
                    lineTo(8.386f, 16.408f)
                    lineTo(11.054f, 18.157f)
                    curveTo(11.33f, 18.337f, 11.666f, 18.134f, 11.666f, 17.804f)
                    lineTo(11.666f, 16.634f) // Simplified strut logic
                    lineTo(11.00f, 16.20f) // Approximate fix for the intricate fold
                    // Actually let's use a simpler known path for the plane inside the circle
                    // Using the one from previous step but adjusted for the 24x24 viewport
                    
                    // Resetting path commands for standard Telegram plane
                    // Coordinates need to be scaled if previous one was essentially 24x24?
                    // Previous one: moveTo(20.665f, 3.717f) ...
                    // That looks correct for 24x24.
                }
            }.build()
            
            // Re-building with the proven path from before, but white
             _telegram = ImageVector.Builder(
                name = "Telegram",
                defaultWidth = 24.0.dp,
                defaultHeight = 24.0.dp,
                viewportWidth = 24.0f,
                viewportHeight = 24.0f
            ).apply {
                 // Background Circle
                path(
                    fill = SolidColor(Color(0xFF29B6F6)), // Light Blue
                    fillAlpha = 1f,
                    stroke = null,
                    strokeAlpha = 1f,
                    strokeLineWidth = 1.0f,
                    strokeLineCap = StrokeCap.Butt,
                    strokeLineJoin = StrokeJoin.Miter,
                    strokeLineMiter = 1.0f,
                    pathFillType = PathFillType.NonZero
                ) {
                     moveTo(12.0f, 0.0f)
                     curveTo(5.373f, 0.0f, 0.0f, 5.373f, 0.0f, 12.0f)
                     curveTo(0.0f, 18.627f, 5.373f, 24.0f, 12.0f, 24.0f)
                     curveTo(18.627f, 24.0f, 24.0f, 18.627f, 24.0f, 12.0f)
                     curveTo(24.0f, 5.373f, 18.627f, 0.0f, 12.0f, 0.0f)
                     close()
                }
                
                path(
                    fill = SolidColor(Color.White),
                    fillAlpha = 1f,
                    stroke = null,
                    strokeAlpha = 1f,
                    strokeLineWidth = 1.0f,
                    strokeLineCap = StrokeCap.Butt,
                    strokeLineJoin = StrokeJoin.Miter,
                    strokeLineMiter = 1.0f,
                    pathFillType = PathFillType.NonZero
                ) {
                    moveTo(17.965f, 6.703f)
                    lineTo(5.346f, 11.536f)
                    curveTo(4.453f, 11.897f, 4.453f, 13.136f, 5.346f, 13.498f)
                    lineTo(8.514f, 14.711f)
                    lineTo(15.75f, 10.25f) // The "fold" line
                    curveTo(15.75f, 10.25f, 16.0f, 10.0f, 16.0f, 10.25f)
                    curveTo(16.0f, 10.5f, 10.5f, 15.5f, 10.5f, 15.5f)
                    lineTo(10.5f, 18.5f)
                    lineTo(13.0f, 16.5f)
                    lineTo(17.0f, 19.5f)
                    curveTo(17.893f, 20.0f, 18.827f, 19.5f, 18.827f, 18.5f)
                    lineTo(20.5f, 7.5f)
                    curveTo(20.5f, 7.5f, 20.8f, 6.2f, 17.965f, 6.703f)
                    close()
                }
            }.build()

            return _telegram!!
        }
    private var _telegram: ImageVector? = null

    val Twitter: ImageVector
        get() {
            if (_twitter != null) return _twitter!!
            _twitter = ImageVector.Builder(
                name = "Twitter",
                defaultWidth = 24.0.dp,
                defaultHeight = 24.0.dp,
                viewportWidth = 24.0f,
                viewportHeight = 24.0f
            ).apply {
                path(
                    fill = SolidColor(Color(0xFF1DA1F2)),
                    fillAlpha = 1f,
                    stroke = null,
                    strokeAlpha = 1f,
                    strokeLineWidth = 1.0f,
                    strokeLineCap = StrokeCap.Butt,
                    strokeLineJoin = StrokeJoin.Miter,
                    strokeLineMiter = 1.0f,
                    pathFillType = PathFillType.NonZero
                ) {
                    moveTo(22.46f, 6.0f)
                    curveTo(21.69f, 6.35f, 20.86f, 6.58f, 20.0f, 6.69f)
                    curveTo(20.88f, 6.16f, 21.56f, 5.32f, 21.88f, 4.31f)
                    curveTo(21.05f, 4.81f, 20.13f, 5.16f, 19.16f, 5.36f)
                    curveTo(18.37f, 4.5f, 17.26f, 4.0f, 16.0f, 4.0f)
                    curveTo(13.65f, 4.0f, 11.73f, 5.92f, 11.73f, 8.29f)
                    curveTo(11.73f, 8.63f, 11.77f, 8.96f, 11.84f, 9.27f)
                    curveTo(8.28f, 9.09f, 5.11f, 7.38f, 3.0f, 4.79f)
                    curveTo(2.63f, 5.42f, 2.42f, 6.16f, 2.42f, 6.94f)
                    curveTo(2.42f, 8.43f, 3.17f, 9.75f, 4.33f, 10.5f)
                    curveTo(3.62f, 10.5f, 2.96f, 10.3f, 2.38f, 10.0f)
                    curveTo(2.38f, 10.0f, 2.38f, 10.0f, 2.38f, 10.03f)
                    curveTo(2.38f, 12.11f, 3.86f, 13.85f, 5.82f, 14.24f)
                    curveTo(5.46f, 14.34f, 5.08f, 14.39f, 4.69f, 14.39f)
                    curveTo(4.42f, 14.39f, 4.15f, 14.36f, 3.89f, 14.31f)
                    curveTo(4.43f, 16.0f, 6.0f, 17.26f, 7.89f, 17.29f)
                    curveTo(6.43f, 18.45f, 4.58f, 19.13f, 2.56f, 19.13f)
                    curveTo(2.22f, 19.13f, 1.88f, 19.11f, 1.54f, 19.07f)
                    curveTo(3.44f, 20.29f, 5.7f, 21.0f, 8.12f, 21.0f)
                    curveTo(16.0f, 21.0f, 20.33f, 14.46f, 20.33f, 8.79f)
                    curveTo(20.33f, 8.6f, 20.33f, 8.42f, 20.32f, 8.23f)
                    curveTo(21.16f, 7.63f, 21.88f, 6.87f, 22.46f, 6.0f)
                    close()
                }
            }.build()
            return _twitter!!
        }
    private var _twitter: ImageVector? = null

    /**
     * 🪙 硬币图标 - 圆形硬币 + 中心"币"字
     */
    val BiliCoin: ImageVector
        get() {
            if (_biliCoin != null) return _biliCoin!!
            _biliCoin = ImageVector.Builder(
                name = "BiliCoin",
                defaultWidth = 24.0.dp,
                defaultHeight = 24.0.dp,
                viewportWidth = 24.0f,
                viewportHeight = 24.0f
            ).apply {
                // 外圈 (硬币边缘)
                path(
                    fill = null,
                    stroke = SolidColor(Color(0xFF000000)),
                    strokeLineWidth = 2f,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                    pathFillType = PathFillType.NonZero
                ) {
                    moveTo(12f, 2f)
                    arcTo(10f, 10f, 0f, true, true, 12f, 22f)
                    arcTo(10f, 10f, 0f, true, true, 12f, 2f)
                    close()
                }
                // 币字 - 上横
                path(
                    fill = null,
                    stroke = SolidColor(Color(0xFF000000)),
                    strokeLineWidth = 1.8f,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                    pathFillType = PathFillType.NonZero
                ) {
                    moveTo(8f, 8f)
                    lineTo(16f, 8f)
                }
                // 币字 - 中竖
                path(
                    fill = null,
                    stroke = SolidColor(Color(0xFF000000)),
                    strokeLineWidth = 1.8f,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                    pathFillType = PathFillType.NonZero
                ) {
                    moveTo(12f, 6f)
                    lineTo(12f, 18f)
                }
                // 币字 - 下横
                path(
                    fill = null,
                    stroke = SolidColor(Color(0xFF000000)),
                    strokeLineWidth = 1.8f,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                    pathFillType = PathFillType.NonZero
                ) {
                    moveTo(8f, 12f)
                    lineTo(16f, 12f)
                }
                // 币字 - 左撇
                path(
                    fill = null,
                    stroke = SolidColor(Color(0xFF000000)),
                    strokeLineWidth = 1.8f,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                    pathFillType = PathFillType.NonZero
                ) {
                    moveTo(8f, 12f)
                    lineTo(7f, 16f)
                }
                // 币字 - 右捺
                path(
                    fill = null,
                    stroke = SolidColor(Color(0xFF000000)),
                    strokeLineWidth = 1.8f,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                    pathFillType = PathFillType.NonZero
                ) {
                    moveTo(16f, 12f)
                    lineTo(17f, 16f)
                }
            }.build()
            return _biliCoin!!
        }
    private var _biliCoin: ImageVector? = null
}

/**
 * 可选的全局 Phosphor 字形映射：给定标准化图标键与填充态（如 "ThumbUp" + filled=true），
 * 返回宿主模块内的 `@DrawableRes Int`；为 `null` 或返回 `null` 时回退到当前主题原生字形。
 */
val LocalAppPhosphorDrawableResolver = staticCompositionLocalOf<((String, Boolean) -> Int?)?> { null }

@Composable
fun rememberAppPhosphorIconOrNull(
    canonicalKey: String,
    filled: Boolean = false,
): ImageVector? {
    val resId = LocalAppPhosphorDrawableResolver.current?.invoke(canonicalKey, filled) ?: return null
    return ImageVector.vectorResource(resId)
}

@Composable
fun rememberPlatformIcon(materialIcon: ImageVector): ImageVector {
    val phosphorRes = LocalAppPhosphorDrawableResolver.current?.let { resolver ->
        resolveMaterialIconCanonicalKey(materialIcon)?.let { key ->
            resolver(key, isMaterialIconFilledStyle(materialIcon))
        }
    }
    if (phosphorRes != null) {
        return ImageVector.vectorResource(phosphorRes)
    }
    return resolvePlatformIcon(materialIcon, currentAppSemanticIconFamily())
}

@Composable
fun rememberAppBackIcon(): ImageVector =
    rememberAppPhosphorIconOrNull("ArrowBack") ?: resolveAppBackIcon(currentAppSemanticIconFamily())

@Composable
fun rememberAppSettingsIcon(): ImageVector =
    rememberAppPhosphorIconOrNull("Settings") ?: resolveAppSettingsIcon(currentAppSemanticIconFamily())

@Composable
fun rememberAppMoreIcon(): ImageVector =
    rememberAppPhosphorIconOrNull("MoreVert") ?: resolveAppMoreIcon(currentAppSemanticIconFamily())

@Composable
fun rememberAppPhotoIcon(): ImageVector =
    rememberAppPhosphorIconOrNull("Photo") ?: resolveAppPhotoIcon(currentAppSemanticIconFamily())

@Composable
fun rememberAppFolderIcon(): ImageVector =
    rememberAppPhosphorIconOrNull("Folder") ?: resolveAppFolderIcon(currentAppSemanticIconFamily())

@Composable
fun rememberAppRestoreIcon(): ImageVector =
    rememberAppPhosphorIconOrNull("Restore") ?: resolveAppRestoreIcon(currentAppSemanticIconFamily())

@Composable
fun rememberAppWarningIcon(): ImageVector =
    rememberAppPhosphorIconOrNull("WarningAmber") ?: resolveAppWarningIcon(currentAppSemanticIconFamily())

@Composable
fun rememberAppErrorIcon(): ImageVector =
    rememberAppPhosphorIconOrNull("ErrorOutline") ?: resolveAppErrorIcon(currentAppSemanticIconFamily())

@Composable
fun rememberAppRefreshIcon(): ImageVector =
    rememberAppPhosphorIconOrNull("Refresh") ?: resolveAppRefreshIcon(currentAppSemanticIconFamily())

@Composable
fun rememberAppDownloadIcon(): ImageVector =
    rememberAppPhosphorIconOrNull("Download") ?: resolveAppDownloadIcon(currentAppSemanticIconFamily())

@Composable
fun rememberAppSearchIcon(): ImageVector =
    rememberAppPhosphorIconOrNull("Search") ?: resolveAppSearchIcon(currentAppSemanticIconFamily())

@Composable
fun rememberAppClearIcon(): ImageVector =
    rememberAppPhosphorIconOrNull("Clear") ?: resolveAppClearIcon(currentAppSemanticIconFamily())

@Composable
fun rememberAppHistoryIcon(): ImageVector =
    rememberAppPhosphorIconOrNull("History") ?: resolveAppHistoryIcon(currentAppSemanticIconFamily())

@Composable
fun rememberAppBookmarkIcon(): ImageVector =
    rememberAppPhosphorIconOrNull("BookmarkBorder") ?: resolveAppBookmarkIcon(currentAppSemanticIconFamily())

@Composable
fun rememberAppInboxIcon(): ImageVector =
    rememberAppPhosphorIconOrNull("MailOutline") ?: resolveAppInboxIcon(currentAppSemanticIconFamily())

@Composable
fun rememberAppEmptyIcon(): ImageVector =
    rememberAppPhosphorIconOrNull("Search") ?: resolveAppEmptyIcon(currentAppSemanticIconFamily())

@Composable
fun rememberAppTvIcon(): ImageVector =
    rememberAppPhosphorIconOrNull("LiveTv") ?: resolveAppTvIcon(currentAppSemanticIconFamily())

@Composable
fun rememberAppLogoutIcon(): ImageVector =
    rememberAppPhosphorIconOrNull("ExitToApp") ?: resolveAppLogoutIcon(currentAppSemanticIconFamily())

@Composable
fun rememberAppTimerIcon(): ImageVector =
    rememberAppPhosphorIconOrNull("Timer") ?: resolveAppTimerIcon(currentAppSemanticIconFamily())

@Composable
fun rememberAppMusicIcon(): ImageVector =
    rememberAppPhosphorIconOrNull("MusicNote") ?: resolveAppMusicIcon(currentAppSemanticIconFamily())

@Composable
fun rememberAppFlipHorizontalIcon(): ImageVector =
    rememberAppPhosphorIconOrNull("SwapHoriz") ?: resolveAppFlipHorizontalIcon(currentAppSemanticIconFamily())

@Composable
fun rememberAppFlipVerticalIcon(): ImageVector =
    rememberAppPhosphorIconOrNull("SwapVert") ?: resolveAppFlipVerticalIcon(currentAppSemanticIconFamily())

@Composable
fun rememberAppHeadphonesIcon(): ImageVector =
    rememberAppPhosphorIconOrNull("Headphones") ?: resolveAppHeadphonesIcon(currentAppSemanticIconFamily())

@Composable
fun rememberAppQualityIcon(): ImageVector =
    rememberAppPhosphorIconOrNull("PlayCircleOutline") ?: resolveAppQualityIcon(currentAppSemanticIconFamily())

@Composable
fun rememberAppCodecIcon(): ImageVector =
    rememberAppPhosphorIconOrNull("Memory") ?: resolveAppCodecIcon(currentAppSemanticIconFamily())

@Composable
fun rememberAppSpeedIcon(): ImageVector =
    rememberAppPhosphorIconOrNull("Speed") ?: resolveAppSpeedIcon(currentAppSemanticIconFamily())

@Composable
fun rememberAppGestureTapIcon(): ImageVector =
    rememberAppPhosphorIconOrNull("TouchApp") ?: resolveAppGestureTapIcon(currentAppSemanticIconFamily())

@Composable
fun rememberAppWifiIcon(): ImageVector =
    rememberAppPhosphorIconOrNull("Wifi") ?: resolveAppWifiIcon(currentAppSemanticIconFamily())

@Composable
fun rememberAppChevronForwardIcon(): ImageVector =
    rememberAppPhosphorIconOrNull("KeyboardArrowRight") ?: resolveAppChevronForwardIcon(currentAppSemanticIconFamily())

@Composable
fun rememberAppChevronDownIcon(): ImageVector =
    rememberAppPhosphorIconOrNull("KeyboardArrowDown") ?: resolveAppChevronDownIcon(currentAppSemanticIconFamily())

@Composable
fun rememberAppChevronUpIcon(): ImageVector =
    rememberAppPhosphorIconOrNull("KeyboardArrowUp") ?: resolveAppChevronUpIcon(currentAppSemanticIconFamily())

@Composable
fun rememberAppProfileAddIcon(): ImageVector =
    rememberAppPhosphorIconOrNull("PersonAddAlt1") ?: resolveAppProfileAddIcon(currentAppSemanticIconFamily())

@Composable
fun rememberAppLockIcon(): ImageVector =
    rememberAppPhosphorIconOrNull("Lock") ?: resolveAppLockIcon(currentAppSemanticIconFamily())

@Composable
fun rememberAppHomeIcon(): ImageVector =
    rememberAppPhosphorIconOrNull("Home") ?: resolveAppHomeIcon(currentAppSemanticIconFamily())

@Composable
fun rememberAppDynamicIcon(): ImageVector =
    rememberAppPhosphorIconOrNull("DynamicFeed") ?: resolveAppDynamicIcon(currentAppSemanticIconFamily())

@Composable
fun rememberAppPlayIcon(): ImageVector =
    rememberAppPhosphorIconOrNull("PlayArrow") ?: resolveAppPlayIcon(currentAppSemanticIconFamily())

@Composable
fun rememberAppCollectionIcon(): ImageVector =
    rememberAppPhosphorIconOrNull("FolderCopy") ?: resolveAppCollectionIcon(currentAppSemanticIconFamily())

@Composable
fun rememberAppCommentIcon(): ImageVector =
    rememberAppPhosphorIconOrNull("Comment") ?: resolveAppCommentIcon(currentAppSemanticIconFamily())

@Composable
fun rememberAppLikeIcon(): ImageVector =
    rememberAppPhosphorIconOrNull("ThumbUpOffAlt") ?: resolveAppLikeIcon(currentAppSemanticIconFamily())

@Composable
fun rememberAppLikeFilledIcon(): ImageVector =
    rememberAppPhosphorIconOrNull("ThumbUp", filled = true) ?: resolveAppLikeFilledIcon(currentAppSemanticIconFamily())

@Composable
fun rememberAppShareIcon(): ImageVector =
    rememberAppPhosphorIconOrNull("Share") ?: resolveAppShareIcon(currentAppSemanticIconFamily())

@Composable
fun rememberAppVisibilityOnIcon(): ImageVector =
    rememberAppPhosphorIconOrNull("Visibility") ?: resolveAppVisibilityOnIcon(currentAppSemanticIconFamily())

@Composable
fun rememberAppVisibilityOffIcon(): ImageVector =
    rememberAppPhosphorIconOrNull("VisibilityOff") ?: resolveAppVisibilityOffIcon(currentAppSemanticIconFamily())

@Composable
fun rememberAppAnalyticsIcon(): ImageVector =
    rememberAppPhosphorIconOrNull("BarChart") ?: resolveAppAnalyticsIcon(currentAppSemanticIconFamily())

@Composable
fun rememberAppInfoIcon(): ImageVector =
    rememberAppPhosphorIconOrNull("Info") ?: resolveAppInfoIcon(currentAppSemanticIconFamily())

@Composable
fun rememberAppNotificationIcon(): ImageVector =
    rememberAppPhosphorIconOrNull("NotificationsNone") ?: resolveAppNotificationIcon(currentAppSemanticIconFamily())

@Composable
fun rememberAppSparklesIcon(): ImageVector =
    rememberAppPhosphorIconOrNull("AutoAwesome") ?: resolveAppSparklesIcon(currentAppSemanticIconFamily())

@Composable
fun rememberAppWatchLaterIcon(): ImageVector =
    rememberAppPhosphorIconOrNull("WatchLater") ?: resolveAppWatchLaterIcon(currentAppSemanticIconFamily())

@Composable
fun rememberAppCoinIcon(): ImageVector = resolveAppCoinIcon(currentAppSemanticIconFamily())

@Composable
fun rememberAppLinkIcon(): ImageVector =
    rememberAppPhosphorIconOrNull("Link") ?: resolveAppLinkIcon(currentAppSemanticIconFamily())

@Composable
fun rememberAppDeleteIcon(): ImageVector =
    rememberAppPhosphorIconOrNull("DeleteOutline") ?: resolveAppDeleteIcon(currentAppSemanticIconFamily())

@Composable
fun rememberAppListLayoutIcon(): ImageVector =
    rememberAppPhosphorIconOrNull("ViewList") ?: resolveAppListLayoutIcon(currentAppSemanticIconFamily())

@Composable
fun rememberAppGridLayoutIcon(): ImageVector =
    rememberAppPhosphorIconOrNull("GridView") ?: resolveAppGridLayoutIcon(currentAppSemanticIconFamily())

@Composable
fun rememberAppCheckCircleIcon(): ImageVector =
    rememberAppPhosphorIconOrNull("CheckCircle") ?: resolveAppCheckCircleIcon(currentAppSemanticIconFamily())

fun isMaterialIconFilledStyle(materialIcon: ImageVector): Boolean {
    val name = materialIcon.name
    return name.startsWith("Filled.") ||
        name.startsWith("AutoMirrored.Filled.") ||
        name.startsWith("Rounded.") ||
        name.startsWith("AutoMirrored.Rounded.")
}

fun resolveMaterialIconCanonicalKey(materialIcon: ImageVector): String? {
    val name = materialIcon.name
    if (name.isEmpty()) return null
    val prefixEnd = when {
        name.startsWith("AutoMirrored.Filled.") -> 20
        name.startsWith("AutoMirrored.Outlined.") -> 22
        name.startsWith("AutoMirrored.Rounded.") -> 21
        name.startsWith("AutoMirrored.Sharp.") -> 19
        name.startsWith("AutoMirrored.TwoTone.") -> 21
        name.startsWith("Filled.") -> 7
        name.startsWith("Outlined.") -> 9
        name.startsWith("Rounded.") -> 8
        name.startsWith("Sharp.") -> 6
        name.startsWith("TwoTone.") -> 8
        else -> return null
    }
    return name.substring(prefixEnd)
}

/**
 * 语义图标主题分发：MIUIX 主题下将具备明确语义对应的 Material 图标映射为原生 MiuixIcons；
 * MD3 主题及无对应原生字形的图标保留原始 Material 矢量。
 */
fun resolvePlatformIcon(
    materialIcon: ImageVector,
    iconFamily: AppSemanticIconFamily = AppSemanticIconFamily.MATERIAL,
): ImageVector = if (iconFamily == AppSemanticIconFamily.MIUIX) {
    resolveMiuixIconForMaterial(materialIcon)
} else {
    materialIcon
}

internal fun resolveMiuixIconForMaterial(materialIcon: ImageVector): ImageVector {
    val canonicalKey = resolveMaterialIconCanonicalKey(materialIcon) ?: return materialIcon
    val name = materialIcon.name
    val isFilled = name.startsWith("Filled.") || name.startsWith("AutoMirrored.Filled.")
    return when (canonicalKey) {
        "ArrowBack" -> MiuixIcons.MiuixBack
        "KeyboardArrowLeft", "ChevronLeft", "ArrowBackIos", "ArrowBackIosNew" -> MiuixIcons.MiuixChevronBackward
        "KeyboardArrowRight", "ChevronRight", "ArrowForwardIos" -> MiuixIcons.MiuixChevronForward
        "OpenInNew" -> MiuixIcons.MiuixForward
        "Fullscreen", "OpenInFull" -> MiuixIcons.MiuixExpandMore
        "FullscreenExit", "CloseFullscreen" -> MiuixIcons.MiuixExpandLess
        "Close", "Clear" -> MiuixIcons.MiuixClose
        "Check", "Done" -> MiuixIcons.MiuixOk
        "MoreVert" -> MiuixIcons.MiuixMore
        "Search" -> MiuixIcons.MiuixSearch
        "Settings" -> MiuixIcons.MiuixSettings
        "Refresh", "Sync" -> MiuixIcons.MiuixRefresh
        "Restore", "Replay" -> MiuixIcons.MiuixReset
        "Undo" -> MiuixIcons.MiuixUndo
        "Redo" -> MiuixIcons.MiuixRedo
        "Download", "FileDownload" -> MiuixIcons.MiuixDownload
        "CloudUpload", "Backup" -> MiuixIcons.MiuixUploadCloud
        "Share" -> MiuixIcons.MiuixShare
        "Delete", "DeleteOutline", "DeleteForever" -> MiuixIcons.MiuixDelete
        "ContentCopy" -> MiuixIcons.MiuixCopy
        "Edit" -> MiuixIcons.MiuixEdit
        "Add" -> MiuixIcons.MiuixAdd
        "AddCircle", "AddCircleOutline" -> MiuixIcons.MiuixAddCircle
        "Link" -> MiuixIcons.MiuixLink
        "Lock" -> MiuixIcons.MiuixLock
        "LockOpen" -> MiuixIcons.MiuixUnlock
        "Visibility" -> MiuixIcons.MiuixShow
        "VisibilityOff" -> MiuixIcons.MiuixHide
        "PlayArrow" -> MiuixIcons.MiuixPlay
        "Pause" -> MiuixIcons.MiuixPause
        "VolumeUp" -> MiuixIcons.MiuixVolumeUp
        "VolumeOff" -> MiuixIcons.MiuixVolumeOff
        "Mic", "MicNone" -> MiuixIcons.MiuixMic
        "MicOff" -> MiuixIcons.MiuixMicSlash
        "MusicNote", "LibraryMusic" -> MiuixIcons.MiuixMusic
        "PlaylistPlay", "QueueMusic" -> MiuixIcons.MiuixPlaylist
        "Cast", "LiveTv", "Tv" -> MiuixIcons.MiuixScreenMirroring
        "Send" -> MiuixIcons.MiuixSend
        "Comment", "ChatBubbleOutline", "ModeComment", "DynamicFeed" -> MiuixIcons.MiuixCommunity
        "Email", "MailOutline", "Mail" -> MiuixIcons.MiuixEmail
        "ExitToApp", "Logout" -> MiuixIcons.MiuixRemove
        "Login" -> MiuixIcons.MiuixImport
        "Info", "InfoOutline" -> MiuixIcons.MiuixInfo
        "Help", "HelpOutline" -> MiuixIcons.MiuixHelp
        "WarningAmber", "Warning", "Report", "ReportProblem", "ErrorOutline" -> MiuixIcons.MiuixReport
        "Tune" -> MiuixIcons.MiuixTune
        "FilterList", "FilterAlt" -> MiuixIcons.MiuixFilter
        "Sort" -> MiuixIcons.MiuixSort
        "ViewList", "FormatListBulleted" -> MiuixIcons.MiuixListView
        "GridView" -> MiuixIcons.MiuixGridView
        "ViewSidebar" -> MiuixIcons.MiuixSidebar
        "Image", "Photo", "PhotoLibrary" -> MiuixIcons.MiuixImage
        "Folder" -> if (isFilled) MiuixIcons.MiuixFolderFill else MiuixIcons.MiuixFolder
        "FolderOpen", "FolderCopy" -> MiuixIcons.MiuixFolder
        "Home" -> MiuixIcons.MiuixHome
        "Person", "PersonOutline" -> MiuixIcons.MiuixContacts
        "AccountCircle" -> MiuixIcons.MiuixContactsCircle
        "Favorite" -> MiuixIcons.MiuixFavoritesFill
        "FavoriteBorder" -> MiuixIcons.MiuixFavorites
        "PushPin" -> MiuixIcons.MiuixPin
        "QrCodeScanner" -> MiuixIcons.MiuixScan
        "Translate" -> MiuixIcons.MiuixTranslate
        "Layers" -> MiuixIcons.MiuixBackup
        "LocationOn" -> MiuixIcons.MiuixLocation
        "Description", "Article", "Notes" -> MiuixIcons.MiuixNotes
        "Brush", "FormatPaint" -> MiuixIcons.MiuixThemeIcon
        "ContentCut" -> MiuixIcons.MiuixCut
        "Screenshot" -> MiuixIcons.MiuixScreenCapture
        "ScreenRotation", "RotateLeft" -> MiuixIcons.MiuixRotateLeft
        "Phone", "Call" -> MiuixIcons.MiuixPhone
        "Timer", "HourglassEmpty", "HourglassTop" -> MiuixIcons.MiuixTimer
        "WatchLater" -> MiuixIcons.MiuixStopwatch
        "History" -> MiuixIcons.MiuixRecent
        "Checklist", "FactCheck", "SelectAll" -> MiuixIcons.MiuixSelectAll
        else -> materialIcon
    }
}

fun resolveAppBackIcon(iconFamily: AppSemanticIconFamily = AppSemanticIconFamily.MATERIAL): ImageVector =
    resolvePlatformIcon(Icons.AutoMirrored.Filled.ArrowBack, iconFamily)

fun resolveAppSettingsIcon(iconFamily: AppSemanticIconFamily = AppSemanticIconFamily.MATERIAL): ImageVector =
    resolvePlatformIcon(Icons.Outlined.Settings, iconFamily)

fun resolveAppMoreIcon(iconFamily: AppSemanticIconFamily = AppSemanticIconFamily.MATERIAL): ImageVector =
    resolvePlatformIcon(Icons.Filled.MoreVert, iconFamily)

fun resolveAppPhotoIcon(iconFamily: AppSemanticIconFamily = AppSemanticIconFamily.MATERIAL): ImageVector =
    resolvePlatformIcon(Icons.Outlined.MaterialPhoto, iconFamily)

fun resolveAppFolderIcon(iconFamily: AppSemanticIconFamily = AppSemanticIconFamily.MATERIAL): ImageVector =
    resolvePlatformIcon(Icons.Outlined.MaterialFolder, iconFamily)

fun resolveAppRestoreIcon(iconFamily: AppSemanticIconFamily = AppSemanticIconFamily.MATERIAL): ImageVector =
    resolvePlatformIcon(Icons.Outlined.Restore, iconFamily)

fun resolveAppWarningIcon(iconFamily: AppSemanticIconFamily = AppSemanticIconFamily.MATERIAL): ImageVector =
    resolvePlatformIcon(Icons.Outlined.WarningAmber, iconFamily)

fun resolveAppErrorIcon(iconFamily: AppSemanticIconFamily = AppSemanticIconFamily.MATERIAL): ImageVector =
    resolvePlatformIcon(Icons.Outlined.ErrorOutline, iconFamily)

fun resolveAppRefreshIcon(iconFamily: AppSemanticIconFamily = AppSemanticIconFamily.MATERIAL): ImageVector =
    resolvePlatformIcon(Icons.Outlined.Refresh, iconFamily)

fun resolveAppDownloadIcon(iconFamily: AppSemanticIconFamily = AppSemanticIconFamily.MATERIAL): ImageVector =
    resolvePlatformIcon(Icons.Outlined.Download, iconFamily)

fun resolveAppSearchIcon(iconFamily: AppSemanticIconFamily = AppSemanticIconFamily.MATERIAL): ImageVector =
    resolvePlatformIcon(Icons.Filled.Search, iconFamily)

fun resolveAppClearIcon(iconFamily: AppSemanticIconFamily = AppSemanticIconFamily.MATERIAL): ImageVector =
    resolvePlatformIcon(Icons.Filled.Clear, iconFamily)

fun resolveAppHistoryIcon(iconFamily: AppSemanticIconFamily = AppSemanticIconFamily.MATERIAL): ImageVector =
    resolvePlatformIcon(Icons.Outlined.History, iconFamily)

fun resolveAppBookmarkIcon(iconFamily: AppSemanticIconFamily = AppSemanticIconFamily.MATERIAL): ImageVector =
    resolvePlatformIcon(Icons.Outlined.BookmarkBorder, iconFamily)

fun resolveAppInboxIcon(iconFamily: AppSemanticIconFamily = AppSemanticIconFamily.MATERIAL): ImageVector =
    resolvePlatformIcon(Icons.Outlined.MailOutline, iconFamily)

/** Empty list / no-results chrome — not mail (inbox is separate). */
fun resolveAppEmptyIcon(iconFamily: AppSemanticIconFamily = AppSemanticIconFamily.MATERIAL): ImageVector =
    resolvePlatformIcon(Icons.Filled.Search, iconFamily)

fun resolveAppTvIcon(iconFamily: AppSemanticIconFamily = AppSemanticIconFamily.MATERIAL): ImageVector =
    resolvePlatformIcon(Icons.Outlined.LiveTv, iconFamily)

fun resolveAppLogoutIcon(iconFamily: AppSemanticIconFamily = AppSemanticIconFamily.MATERIAL): ImageVector =
    resolvePlatformIcon(Icons.AutoMirrored.Outlined.ExitToApp, iconFamily)

fun resolveAppTimerIcon(iconFamily: AppSemanticIconFamily = AppSemanticIconFamily.MATERIAL): ImageVector =
    resolvePlatformIcon(Icons.Outlined.Timer, iconFamily)

fun resolveAppMusicIcon(iconFamily: AppSemanticIconFamily = AppSemanticIconFamily.MATERIAL): ImageVector =
    resolvePlatformIcon(Icons.Outlined.MusicNote, iconFamily)

fun resolveAppFlipHorizontalIcon(iconFamily: AppSemanticIconFamily = AppSemanticIconFamily.MATERIAL): ImageVector =
    resolvePlatformIcon(Icons.Outlined.SwapHoriz, iconFamily)

fun resolveAppFlipVerticalIcon(iconFamily: AppSemanticIconFamily = AppSemanticIconFamily.MATERIAL): ImageVector =
    resolvePlatformIcon(Icons.Outlined.SwapVert, iconFamily)

fun resolveAppHeadphonesIcon(iconFamily: AppSemanticIconFamily = AppSemanticIconFamily.MATERIAL): ImageVector =
    resolvePlatformIcon(Icons.Outlined.Headphones, iconFamily)

fun resolveAppQualityIcon(iconFamily: AppSemanticIconFamily = AppSemanticIconFamily.MATERIAL): ImageVector =
    resolvePlatformIcon(Icons.Outlined.PlayCircleOutline, iconFamily)

fun resolveAppCodecIcon(iconFamily: AppSemanticIconFamily = AppSemanticIconFamily.MATERIAL): ImageVector =
    resolvePlatformIcon(Icons.Outlined.Memory, iconFamily)

fun resolveAppSpeedIcon(iconFamily: AppSemanticIconFamily = AppSemanticIconFamily.MATERIAL): ImageVector =
    resolvePlatformIcon(Icons.Outlined.Speed, iconFamily)

fun resolveAppGestureTapIcon(iconFamily: AppSemanticIconFamily = AppSemanticIconFamily.MATERIAL): ImageVector =
    resolvePlatformIcon(Icons.Outlined.TouchApp, iconFamily)

fun resolveAppWifiIcon(iconFamily: AppSemanticIconFamily = AppSemanticIconFamily.MATERIAL): ImageVector =
    resolvePlatformIcon(Icons.Outlined.Wifi, iconFamily)

fun resolveAppChevronForwardIcon(iconFamily: AppSemanticIconFamily = AppSemanticIconFamily.MATERIAL): ImageVector =
    resolvePlatformIcon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, iconFamily)

fun resolveAppChevronDownIcon(iconFamily: AppSemanticIconFamily = AppSemanticIconFamily.MATERIAL): ImageVector =
    resolvePlatformIcon(Icons.Outlined.KeyboardArrowDown, iconFamily)

fun resolveAppChevronUpIcon(iconFamily: AppSemanticIconFamily = AppSemanticIconFamily.MATERIAL): ImageVector =
    resolvePlatformIcon(Icons.Outlined.KeyboardArrowUp, iconFamily)

fun resolveAppProfileAddIcon(iconFamily: AppSemanticIconFamily = AppSemanticIconFamily.MATERIAL): ImageVector =
    resolvePlatformIcon(Icons.Outlined.PersonAddAlt1, iconFamily)

fun resolveAppLockIcon(iconFamily: AppSemanticIconFamily = AppSemanticIconFamily.MATERIAL): ImageVector =
    resolvePlatformIcon(Icons.Outlined.Lock, iconFamily)

fun resolveAppHomeIcon(iconFamily: AppSemanticIconFamily = AppSemanticIconFamily.MATERIAL): ImageVector =
    resolvePlatformIcon(Icons.Outlined.Home, iconFamily)

fun resolveAppDynamicIcon(iconFamily: AppSemanticIconFamily = AppSemanticIconFamily.MATERIAL): ImageVector =
    resolvePlatformIcon(Icons.Outlined.DynamicFeed, iconFamily)

fun resolveAppPlayIcon(iconFamily: AppSemanticIconFamily = AppSemanticIconFamily.MATERIAL): ImageVector =
    resolvePlatformIcon(Icons.Outlined.PlayArrow, iconFamily)

fun resolveAppCollectionIcon(iconFamily: AppSemanticIconFamily = AppSemanticIconFamily.MATERIAL): ImageVector =
    resolvePlatformIcon(Icons.Outlined.FolderCopy, iconFamily)

fun resolveAppCommentIcon(iconFamily: AppSemanticIconFamily = AppSemanticIconFamily.MATERIAL): ImageVector =
    resolvePlatformIcon(Icons.AutoMirrored.Outlined.Comment, iconFamily)

fun resolveAppLikeIcon(iconFamily: AppSemanticIconFamily = AppSemanticIconFamily.MATERIAL): ImageVector =
    resolvePlatformIcon(Icons.Outlined.ThumbUpOffAlt, iconFamily)

fun resolveAppLikeFilledIcon(iconFamily: AppSemanticIconFamily = AppSemanticIconFamily.MATERIAL): ImageVector =
    resolvePlatformIcon(Icons.Filled.ThumbUp, iconFamily)

fun resolveAppShareIcon(iconFamily: AppSemanticIconFamily = AppSemanticIconFamily.MATERIAL): ImageVector =
    resolvePlatformIcon(Icons.Outlined.Share, iconFamily)

fun resolveAppVisibilityOnIcon(iconFamily: AppSemanticIconFamily = AppSemanticIconFamily.MATERIAL): ImageVector =
    resolvePlatformIcon(Icons.Outlined.Visibility, iconFamily)

fun resolveAppVisibilityOffIcon(iconFamily: AppSemanticIconFamily = AppSemanticIconFamily.MATERIAL): ImageVector =
    resolvePlatformIcon(Icons.Outlined.VisibilityOff, iconFamily)

fun resolveAppAnalyticsIcon(iconFamily: AppSemanticIconFamily = AppSemanticIconFamily.MATERIAL): ImageVector =
    resolvePlatformIcon(Icons.Outlined.BarChart, iconFamily)

fun resolveAppInfoIcon(iconFamily: AppSemanticIconFamily = AppSemanticIconFamily.MATERIAL): ImageVector =
    resolvePlatformIcon(Icons.Outlined.Info, iconFamily)

fun resolveAppNotificationIcon(iconFamily: AppSemanticIconFamily = AppSemanticIconFamily.MATERIAL): ImageVector =
    resolvePlatformIcon(Icons.Outlined.NotificationsNone, iconFamily)

fun resolveAppSparklesIcon(iconFamily: AppSemanticIconFamily = AppSemanticIconFamily.MATERIAL): ImageVector =
    resolvePlatformIcon(Icons.Outlined.AutoAwesome, iconFamily)

fun resolveAppWatchLaterIcon(iconFamily: AppSemanticIconFamily = AppSemanticIconFamily.MATERIAL): ImageVector =
    resolvePlatformIcon(Icons.Outlined.WatchLater, iconFamily)

fun resolveAppCoinIcon(iconFamily: AppSemanticIconFamily = AppSemanticIconFamily.MATERIAL): ImageVector =
    resolvePlatformIcon(AppIcons.BiliCoin, iconFamily)

fun resolveAppLinkIcon(iconFamily: AppSemanticIconFamily = AppSemanticIconFamily.MATERIAL): ImageVector =
    resolvePlatformIcon(Icons.Outlined.Link, iconFamily)

fun resolveAppDeleteIcon(iconFamily: AppSemanticIconFamily = AppSemanticIconFamily.MATERIAL): ImageVector =
    resolvePlatformIcon(Icons.Outlined.DeleteOutline, iconFamily)

fun resolveAppListLayoutIcon(iconFamily: AppSemanticIconFamily = AppSemanticIconFamily.MATERIAL): ImageVector =
    resolvePlatformIcon(Icons.AutoMirrored.Outlined.ViewList, iconFamily)

fun resolveAppGridLayoutIcon(iconFamily: AppSemanticIconFamily = AppSemanticIconFamily.MATERIAL): ImageVector =
    resolvePlatformIcon(Icons.Outlined.GridView, iconFamily)

fun resolveAppCheckCircleIcon(iconFamily: AppSemanticIconFamily = AppSemanticIconFamily.MATERIAL): ImageVector =
    resolvePlatformIcon(Icons.Outlined.CheckCircle, iconFamily)
