package com.android.purebilibili.core.store

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

enum class FullscreenTopBarItemGroup(private val defaultTitle: String) {
    PRIMARY("顶部功能按钮"),
    ENGAGEMENT("互动与侧栏按钮"),;
    val title: String
        get() = when (this) {
            PRIMARY -> R.string.w17_top_bar_fn_btns
            ENGAGEMENT -> R.string.w17_top_bar_act_drawer
            else -> null
        }?.let { localizedString(it, defaultTitle) } ?: defaultTitle
}

enum class FullscreenTopBarItem(
    private val defaultTitle: String,
    val group: FullscreenTopBarItemGroup,
    internal val preferenceName: String,
) {
    HOME("返回首页", FullscreenTopBarItemGroup.PRIMARY, "show_fs_top_home"),
    STATUS("电量与时间", FullscreenTopBarItemGroup.PRIMARY, "show_fs_top_status"),
    AUDIO("听音频", FullscreenTopBarItemGroup.PRIMARY, "show_fs_top_audio"),
    CAST("投屏", FullscreenTopBarItemGroup.PRIMARY, "show_fs_top_cast"),
    NEARBY_HANDOFF("设备接力", FullscreenTopBarItemGroup.PRIMARY, "show_fs_top_nearby_handoff"),
    SPONSOR("空降助手", FullscreenTopBarItemGroup.PRIMARY, "show_fs_top_sponsor"),
    SEND_DANMAKU("发弹幕", FullscreenTopBarItemGroup.PRIMARY, "show_fs_top_send_danmaku"),
    DANMAKU_TOGGLE("弹幕开关", FullscreenTopBarItemGroup.PRIMARY, "show_fs_top_danmaku_toggle"),
    DANMAKU_SETTINGS("弹幕设置", FullscreenTopBarItemGroup.PRIMARY, "show_fs_top_danmaku_settings"),
    PIP("画中画", FullscreenTopBarItemGroup.PRIMARY, "show_fs_top_pip"),
    COMMENT("评论", FullscreenTopBarItemGroup.ENGAGEMENT, "show_fs_top_comment"),
    RELATED("相关推荐", FullscreenTopBarItemGroup.ENGAGEMENT, "show_fs_top_related"),
    AI_SUMMARY("AI 总结", FullscreenTopBarItemGroup.ENGAGEMENT, "show_fs_top_ai_summary"),
    LIKE("点赞", FullscreenTopBarItemGroup.ENGAGEMENT, "show_fs_top_like"),
    DISLIKE("点踩", FullscreenTopBarItemGroup.ENGAGEMENT, "show_fs_top_dislike"),
    COIN("投币", FullscreenTopBarItemGroup.ENGAGEMENT, "show_fs_top_coin"),
    FAVORITE("收藏", FullscreenTopBarItemGroup.ENGAGEMENT, "show_fs_top_favorite"),
    SHARE("分享", FullscreenTopBarItemGroup.ENGAGEMENT, "show_fs_top_share"),;
    val title: String
        get() = when (this) {
            HOME -> R.string.w9v_home
            STATUS -> R.string.w17_top_bar_bat_time
            AUDIO -> R.string.w9v_entry_audio_only
            CAST -> R.string.vp_ov_cast
            NEARBY_HANDOFF -> R.string.w15_nb_title
            SPONSOR -> R.string.w15_ch_sb_name
            SEND_DANMAKU -> R.string.w10v_send_danmaku
            DANMAKU_TOGGLE -> R.string.w9v_entry_danmaku_toggle
            DANMAKU_SETTINGS -> R.string.vp_dm_title_basic
            PIP -> R.string.w9v_entry_pip
            COMMENT -> R.string.w9v_comment
            RELATED -> R.string.w9v_entry_related
            AI_SUMMARY -> R.string.w15_sb_sig_ai
            LIKE -> R.string.w11_like
            DISLIKE -> R.string.w12_dislike
            COIN -> R.string.w12_coin
            FAVORITE -> R.string.w8h_sub_fav
            SHARE -> R.string.w11_share
            else -> null
        }?.let { localizedString(it, defaultTitle) } ?: defaultTitle
}

object FullscreenTopBarSettings {
    val TITLE: String get() = localizedString(R.string.w17_ls_top_bar_btns, "横屏顶部按钮")

    val defaultVisibleItems: Set<FullscreenTopBarItem> = FullscreenTopBarItem.entries.toSet()

    fun getVisibleItems(context: Context): Flow<Set<FullscreenTopBarItem>> =
        context.settingsDataStore.data.map { preferences ->
            FullscreenTopBarItem.entries.filterTo(mutableSetOf()) {
                preferences[booleanPreferencesKey(it.preferenceName)] ?: true
            }
        }.distinctUntilChanged()

    suspend fun setVisible(context: Context, item: FullscreenTopBarItem, visible: Boolean) {
        context.settingsDataStore.edit { it[booleanPreferencesKey(item.preferenceName)] = visible }
    }

    suspend fun resetDefaults(context: Context) {
        context.settingsDataStore.edit { preferences ->
            FullscreenTopBarItem.entries.forEach {
                preferences.remove(booleanPreferencesKey(it.preferenceName))
            }
        }
    }
}
