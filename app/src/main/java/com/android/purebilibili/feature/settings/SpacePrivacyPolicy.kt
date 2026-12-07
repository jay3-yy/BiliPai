package com.android.purebilibili.feature.settings
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

internal enum class SpacePrivacyGroup(private val defaultTitle: String, val titleRes: Int) {
    CONTENT("内容与列表", R.string.w16a_priv_grp_content),
    PROFILE("资料与勋章", R.string.w16a_priv_grp_profile),
    SUBMISSIONS("投稿列表展示", R.string.w16a_priv_grp_submit);

    val title: String get() = localizedString(titleRes, defaultTitle)
}

internal enum class SpacePrivacyOption(
    val field: String,
    private val defaultTitle: String,
    val group: SpacePrivacyGroup,
    val reversed: Boolean = false,
) {
    FAVORITES("fav_video", "公开我的收藏", SpacePrivacyGroup.CONTENT),
    BANGUMI("bangumi", "公开我的追番追剧", SpacePrivacyGroup.CONTENT),
    COMICS("comic", "公开我的追漫", SpacePrivacyGroup.CONTENT),
    COINS("coins_video", "公开最近投币的视频", SpacePrivacyGroup.CONTENT),
    LIKES("likes_video", "公开最近点赞的视频", SpacePrivacyGroup.CONTENT),
    GAMES("played_game", "公开最近玩过的游戏", SpacePrivacyGroup.CONTENT),
    DRESS("dress_up", "公开拥有的粉丝装扮", SpacePrivacyGroup.CONTENT),
    FOLLOWING("disable_following", "公开我的关注列表", SpacePrivacyGroup.CONTENT, true),
    FANS("disable_show_fans", "公开我的粉丝列表", SpacePrivacyGroup.CONTENT, true),
    MEDAL("close_space_medal", "公开佩戴的粉丝勋章", SpacePrivacyGroup.PROFILE, true),
    MEDAL_WALL("only_show_wearing", "勋章墙公开显示所有粉丝勋章", SpacePrivacyGroup.PROFILE, true),
    SCHOOL("disable_show_school", "公开学校信息", SpacePrivacyGroup.PROFILE, true),
    LIVE_REPLAY("live_playback", "展示直播回放", SpacePrivacyGroup.SUBMISSIONS),
    CHARGE("charge_video", "展示包月充电专属视频", SpacePrivacyGroup.SUBMISSIONS),
    LESSON("lesson_video", "展示课堂视频", SpacePrivacyGroup.SUBMISSIONS);

    fun checked(raw: Int?): Boolean? = when (raw) {
        0 -> reversed
        1 -> !reversed
        else -> null
    }

    fun raw(checked: Boolean): Int = if (checked != reversed) 1 else 0
    val titleRes: Int
        get() = when (this) {
            FAVORITES -> R.string.w16a_priv_show_fav
            BANGUMI -> R.string.w16a_priv_show_bangumi
            COMICS -> R.string.w16a_priv_show_comic
            COINS -> R.string.w16a_priv_show_coins
            LIKES -> R.string.w16a_priv_show_likes
            GAMES -> R.string.w16a_priv_show_games
            DRESS -> R.string.w16a_priv_show_dress
            FOLLOWING -> R.string.w16a_priv_show_following
            FANS -> R.string.w16a_priv_show_fans
            MEDAL -> R.string.w16a_priv_show_medal
            MEDAL_WALL -> R.string.w12_live_medal_show_wall_public
            SCHOOL -> R.string.w16a_priv_show_school
            LIVE_REPLAY -> R.string.w16a_priv_show_live_rep
            CHARGE -> R.string.w16a_priv_show_elec
            LESSON -> R.string.w16a_priv_show_ugc_cls
        }

    val title: String get() = localizedString(titleRes, defaultTitle)
}

/** 只提交服务端提供、且本次实际修改的已知开关。 */
internal fun spacePrivacyChanges(original: Map<String, Int>?, draft: Map<String, Int>): Map<String, Int> =
    SpacePrivacyOption.entries.mapNotNull { option ->
        val before = original?.get(option.field)
        val after = draft[option.field]
        if (before != null && before in 0..1 && after != null && after in 0..1 && before != after) option.field to after else null
    }.toMap()
