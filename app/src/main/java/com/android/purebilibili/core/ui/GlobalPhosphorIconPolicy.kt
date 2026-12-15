package com.android.purebilibili.core.ui

import androidx.annotation.DrawableRes
import com.android.purebilibili.R
import com.android.purebilibili.core.store.SettingsIconGlyphs

internal fun resolveGlobalPhosphorDrawableResolver(
    glyphs: SettingsIconGlyphs,
): ((String, Boolean) -> Int?)? = if (glyphs.usesGlobalPhosphor) {
    ::resolveGlobalPhosphorDrawableRes
} else {
    null
}

/**
 * 全局 Phosphor 字形映射（支持 Regular 与 Fill 双态）。
 * 品牌与业务专属图形（硬币、认证闪电标等）不在此表内，保留原矢量。
 */
@DrawableRes
internal fun resolveGlobalPhosphorDrawableRes(
    canonicalKey: String,
    filled: Boolean = false,
): Int? = when (canonicalKey) {
    "ArrowBack" -> R.drawable.ph_arrow_left_24
    "ArrowUpward" -> R.drawable.ph_arrow_up_24
    "KeyboardArrowLeft", "ChevronLeft", "ArrowBackIos", "ArrowBackIosNew" -> R.drawable.ph_caret_left_24
    "KeyboardArrowRight", "ChevronRight", "ArrowForwardIos" -> R.drawable.ph_caret_right_24
    "KeyboardArrowDown", "ExpandMore" -> R.drawable.ph_caret_down_24
    "KeyboardArrowUp", "ExpandLess" -> R.drawable.ph_caret_up_24
    "KeyboardDoubleArrowUp" -> R.drawable.ph_caret_double_up_24
    "UnfoldMore" -> R.drawable.ph_caret_up_down_24
    "OpenInNew" -> R.drawable.ph_arrow_square_out_24
    "Fullscreen", "OpenInFull" -> R.drawable.ph_corners_out_24
    "FullscreenExit", "CloseFullscreen" -> R.drawable.ph_corners_in_24
    "Close", "Clear" -> R.drawable.ph_x_24
    "Check", "Done" -> R.drawable.ph_check_24
    "CheckCircle" -> if (filled) R.drawable.ph_check_circle_fill_24 else R.drawable.ph_check_circle_24
    "MoreVert" -> R.drawable.ph_dots_three_vertical_24
    "MoreHoriz" -> R.drawable.ph_dots_three_24
    "Search" -> R.drawable.ph_magnifying_glass_24
    "Settings" -> if (filled) R.drawable.ph_gear_fill_24 else R.drawable.ph_gear_24
    "Refresh", "Sync" -> R.drawable.ph_arrows_clockwise_24
    "Restore", "Replay" -> R.drawable.ph_arrow_u_down_left_24
    "Undo" -> R.drawable.ph_arrow_u_up_left_24
    "Redo" -> R.drawable.ph_arrow_u_up_right_24
    "Download", "FileDownload" -> R.drawable.ph_download_24
    "CloudUpload", "Backup" -> R.drawable.ph_cloud_arrow_up_24
    "CloudDownload" -> R.drawable.ph_cloud_arrow_down_24
    "CloudDone" -> R.drawable.ph_cloud_check_24
    "Share" -> R.drawable.ph_share_network_24
    "Delete", "DeleteOutline", "DeleteForever" -> R.drawable.ph_trash_24
    "ContentCopy" -> R.drawable.ph_copy_24
    "Edit" -> R.drawable.ph_pencil_line_24
    "EditNote" -> R.drawable.ph_note_pencil_24
    "Add" -> R.drawable.ph_plus_24
    "AddCircle", "AddCircleOutline" -> R.drawable.ph_plus_circle_24
    "Link" -> R.drawable.ph_link_24
    "Lock" -> R.drawable.ph_lock_24
    "LockOpen" -> R.drawable.ph_lock_open_24
    "Visibility" -> R.drawable.ph_eye_24
    "VisibilityOff" -> R.drawable.ph_eye_slash_24
    "PlayArrow" -> if (filled) R.drawable.ph_play_fill_24 else R.drawable.ph_play_24
    "PlayCircle" -> if (filled) R.drawable.ph_play_circle_fill_24 else R.drawable.ph_play_circle_24
    "PlayCircleOutline" -> R.drawable.ph_play_circle_24
    "Pause" -> if (filled) R.drawable.ph_pause_fill_24 else R.drawable.ph_pause_24
    "StopCircle" -> R.drawable.ph_stop_circle_24
    "SkipPrevious" -> R.drawable.ph_skip_back_24
    "SkipNext" -> R.drawable.ph_skip_forward_24
    "Shuffle" -> R.drawable.ph_shuffle_24
    "VolumeUp" -> R.drawable.ph_speaker_high_24
    "VolumeOff" -> R.drawable.ph_speaker_slash_24
    "Mic", "MicNone" -> R.drawable.ph_microphone_24
    "MicOff" -> R.drawable.ph_microphone_slash_24
    "MusicNote" -> R.drawable.ph_music_note_24
    "LibraryMusic" -> if (filled) R.drawable.ph_music_notes_fill_24 else R.drawable.ph_music_notes_24
    "QueueMusic" -> R.drawable.ph_playlist_24
    "Cast" -> R.drawable.ph_screencast_24
    "LiveTv", "Tv" -> if (filled) R.drawable.ph_broadcast_fill_24 else R.drawable.ph_broadcast_24
    "PictureInPicture", "PictureInPictureAlt" -> R.drawable.ph_picture_in_picture_24
    "Subtitles" -> R.drawable.ph_subtitles_24
    "ClosedCaption" -> R.drawable.ph_closed_captioning_24
    "Send" -> R.drawable.ph_paper_plane_right_24
    "Comment", "ChatBubbleOutline", "ModeComment", "DynamicFeed" ->
        if (filled) R.drawable.ph_chat_circle_fill_24 else R.drawable.ph_chat_circle_24
    "Reply" -> R.drawable.ph_arrow_bend_up_left_24
    "Email", "MailOutline", "Mail" -> R.drawable.ph_envelope_simple_24
    "ExitToApp", "Logout" -> R.drawable.ph_sign_out_24
    "Login" -> R.drawable.ph_sign_in_24
    "Info", "InfoOutline" -> R.drawable.ph_info_24
    "Help", "HelpOutline" -> R.drawable.ph_question_24
    "WarningAmber", "Warning" -> R.drawable.ph_warning_24
    "ErrorOutline", "ReportProblem" -> R.drawable.ph_warning_circle_24
    "Report", "Flag" -> R.drawable.ph_flag_24
    "Block" -> R.drawable.ph_prohibit_24
    "Tune" -> R.drawable.ph_sliders_24
    "FilterList", "FilterAlt" -> R.drawable.ph_funnel_simple_24
    "Sort" -> R.drawable.ph_sort_ascending_24
    "ViewList", "FormatListBulleted" -> R.drawable.ph_list_bullets_24
    "GridView" -> if (filled) R.drawable.ph_grid_four_fill_24 else R.drawable.ph_grid_four_24
    "Apps" -> R.drawable.ph_squares_four_24
    "ViewSidebar", "MenuOpen" -> R.drawable.ph_sidebar_simple_24
    "Image", "Photo" -> R.drawable.ph_image_24
    "PhotoLibrary" -> R.drawable.ph_images_24
    "Folder" -> if (filled) R.drawable.ph_folder_fill_24 else R.drawable.ph_folder_24
    "FolderOpen" -> R.drawable.ph_folder_open_24
    "FolderCopy" -> R.drawable.ph_folders_24
    "Home" -> if (filled) R.drawable.ph_house_fill_24 else R.drawable.ph_house_24
    "Person" -> if (filled) R.drawable.ph_user_fill_24 else R.drawable.ph_user_24
    "PersonOutline" -> R.drawable.ph_user_24
    "PersonAdd", "PersonAddAlt1" -> R.drawable.ph_user_plus_24
    "AccountCircle" -> if (filled) R.drawable.ph_user_circle_fill_24 else R.drawable.ph_user_circle_24
    "Groups" -> R.drawable.ph_users_24
    "ThumbUp" -> if (filled) R.drawable.ph_thumbs_up_fill_24 else R.drawable.ph_thumbs_up_24
    "ThumbUpOffAlt" -> R.drawable.ph_thumbs_up_24
    "ThumbDown" -> if (filled) R.drawable.ph_thumbs_down_fill_24 else R.drawable.ph_thumbs_down_24
    "ThumbDownOffAlt" -> R.drawable.ph_thumbs_down_24
    "Favorite" -> R.drawable.ph_heart_fill_24
    "FavoriteBorder" -> R.drawable.ph_heart_24
    "Star" -> if (filled) R.drawable.ph_star_fill_24 else R.drawable.ph_star_24
    "StarBorder" -> R.drawable.ph_star_24
    "Bookmark" -> if (filled) R.drawable.ph_bookmark_simple_fill_24 else R.drawable.ph_bookmark_simple_24
    "BookmarkBorder" -> R.drawable.ph_bookmark_simple_24
    "CollectionsBookmark" -> if (filled) R.drawable.ph_bookmarks_fill_24 else R.drawable.ph_bookmarks_24
    "PushPin" -> if (filled) R.drawable.ph_push_pin_fill_24 else R.drawable.ph_push_pin_24
    "Headphones" -> R.drawable.ph_headphones_24
    "Memory" -> if (filled) R.drawable.ph_cpu_fill_24 else R.drawable.ph_cpu_24
    "Speed" -> R.drawable.ph_gauge_24
    "TouchApp" -> R.drawable.ph_hand_tap_24
    "Wifi" -> R.drawable.ph_wifi_high_24
    "SwapHoriz" -> R.drawable.ph_arrows_horizontal_24
    "SwapVert" -> R.drawable.ph_arrows_vertical_24
    "BarChart" -> R.drawable.ph_chart_bar_24
    "Notifications" -> if (filled) R.drawable.ph_bell_fill_24 else R.drawable.ph_bell_24
    "NotificationsNone" -> R.drawable.ph_bell_24
    "AutoAwesome" -> R.drawable.ph_sparkle_24
    "Timer" -> R.drawable.ph_timer_24
    "WatchLater", "Schedule", "AccessTime" -> if (filled) R.drawable.ph_clock_fill_24 else R.drawable.ph_clock_24
    "History" -> if (filled) R.drawable.ph_clock_counter_clockwise_fill_24 else R.drawable.ph_clock_counter_clockwise_24
    "Translate" -> R.drawable.ph_translate_24
    "Layers" -> R.drawable.ph_stack_24
    "LocationOn" -> R.drawable.ph_map_pin_24
    "QrCodeScanner" -> R.drawable.ph_qr_code_24
    "ContentCut" -> R.drawable.ph_scissors_24
    "Phone", "Call" -> R.drawable.ph_phone_24
    "Brush" -> R.drawable.ph_paint_brush_24
    "Palette" -> R.drawable.ph_palette_24
    "Description", "Article", "Notes" -> R.drawable.ph_file_text_24
    "ScreenRotation" -> R.drawable.ph_device_rotate_24
    "Checklist", "FactCheck" -> R.drawable.ph_list_checks_24
    "Lightbulb" -> R.drawable.ph_lightbulb_24
    "DarkMode" -> R.drawable.ph_moon_24
    "LightMode" -> R.drawable.ph_sun_24
    "Extension" -> if (filled) R.drawable.ph_puzzle_piece_fill_24 else R.drawable.ph_puzzle_piece_24
    "SportsEsports" -> if (filled) R.drawable.ph_game_controller_fill_24 else R.drawable.ph_game_controller_24
    "CardGiftcard" -> R.drawable.ph_gift_24
    "SmartDisplay" -> R.drawable.ph_monitor_play_24
    "Movie" -> R.drawable.ph_film_slate_24
    "BugReport" -> R.drawable.ph_bug_24
    "Shield" -> R.drawable.ph_shield_24
    "Security" -> R.drawable.ph_shield_check_24
    "RssFeed" -> if (filled) R.drawable.ph_rss_bold_24 else R.drawable.ph_rss_24
    "CalendarMonth" -> R.drawable.ph_calendar_24
    "Keyboard" -> R.drawable.ph_keyboard_24
    "LocalFireDepartment" -> if (filled) R.drawable.ph_fire_fill_24 else R.drawable.ph_fire_24
    "TrendingUp" -> R.drawable.ph_trend_up_24
    "SmartToy" -> R.drawable.ph_robot_24
    "Verified" -> R.drawable.ph_seal_check_24
    "WorkspacePremium" -> R.drawable.ph_medal_24
    "GraphicEq" -> R.drawable.ph_waveform_24
    else -> null
}
