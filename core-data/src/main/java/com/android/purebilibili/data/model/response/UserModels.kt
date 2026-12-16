package com.android.purebilibili.data.model.response

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * 用户相关 API 响应模型
 */

@Serializable
data class UserCardResponse(
    val code: Int = 0,
    val message: String = "",
    val data: UserCardData? = null
)

@Serializable
data class UserCardData(
    val card: UserCardBase? = null,
    val space: UserSpaceBase? = null,
    val following: Boolean = false,
    val archive_count: Int = 0,
    val article_count: Int = 0,
    val follower: Int = 0,
    val like_num: Int = 0,
    @SerialName("ip_location")
    val ipLocation: String? = null
)

@Serializable
data class UserCardBase(
    val mid: String = "",
    val name: String = "",
    val face: String = "",
    val sex: String = "",
    val rank: String = "",
    val sign: String = "",
    val level_info: LevelInfo? = null,
    val Official:  UserOfficial? = null,
    val vip: VipInfo? = null,
    val pendant: UserCardPendant? = null,
    @SerialName("ip_location")
    val ipLocation: String? = null
)

@Serializable
data class UserSpaceBase(
    val s_img: String = "",
    val l_img: String = ""
)

@Serializable
data class UserCardPendant(
    val name: String = "",
    val image: String = "",
)

@Serializable
data class UserOfficial(
    val role: Int = 0,
    val title: String = "",
    val desc: String = "",
    val type: Int = -1
)

@Serializable
data class MemberAccountResponse(
    val code: Int = 0,
    val message: String = "",
    val ttl: Int = 0,
    val data: MemberAccountData? = null
)

@Serializable
data class ProfileUpdateResponse(val code: Int, val message: String = "")

@Serializable
data class MemberAccountData(
    val mid: Long = 0,
    val uname: String = "",
    val userid: String = "",
    val sign: String = "",
    val birthday: String = "",
    val sex: String = "",
    @SerialName("nick_free")
    val nickFree: Boolean = false,
    val rank: String = ""
)

@Serializable
data class UpRealNameResponse(
    val code: Int = -1,
    val message: String = "",
    val data: UpRealNameData? = null,
)

@Serializable
data class UpRealNameData(
    val name: String = "",
    @SerialName("reject_page")
    val rejectPage: UpRealNameRejectPage? = null,
)

@Serializable
data class UpRealNameRejectPage(
    val title: String = "",
    val text: String = "",
)
