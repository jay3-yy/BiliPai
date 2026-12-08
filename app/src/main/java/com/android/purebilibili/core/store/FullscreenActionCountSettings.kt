package com.android.purebilibili.core.store

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

enum class FullscreenActionCount(private val defaultTitle: String, internal val preferenceName: String) {
    LIKE("点赞数", "show_fullscreen_like_count"),
    COIN("投币数", "show_fullscreen_coin_count"),
    FAVORITE("收藏数", "show_fullscreen_favorite_count"),
    SHARE("分享数", "show_fullscreen_share_count"),
    COMMENT("评论数", "show_fullscreen_comment_count"),;
    val title: String
        get() = when (this) {
            LIKE -> R.string.w17_cnt_likes
            COIN -> R.string.w17_cnt_coins
            FAVORITE -> R.string.w17_cnt_favs
            SHARE -> R.string.w17_cnt_shares
            COMMENT -> R.string.w17_cnt_replies
            else -> null
        }?.let { localizedString(it, defaultTitle) } ?: defaultTitle
}

object FullscreenActionCountSettings {
    val TITLE: String get() = localizedString(R.string.w17_fs_action_cnts, "全屏互动数量")

    fun getVisibleCounts(context: Context): Flow<Set<FullscreenActionCount>> =
        context.settingsDataStore.data
            .map { preferences ->
                FullscreenActionCount.entries.filterTo(mutableSetOf()) {
                    preferences[booleanPreferencesKey(it.preferenceName)] ?: true
                }
            }
            .distinctUntilChanged()

    suspend fun setVisible(context: Context, count: FullscreenActionCount, visible: Boolean) {
        context.settingsDataStore.edit { it[booleanPreferencesKey(count.preferenceName)] = visible }
    }
}
