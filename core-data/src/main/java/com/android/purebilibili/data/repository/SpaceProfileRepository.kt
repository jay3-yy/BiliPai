package com.android.purebilibili.data.repository

import com.android.purebilibili.core.network.NetworkModule
import com.android.purebilibili.core.network.buildSpaceLikedArchiveParams
import com.android.purebilibili.core.store.TokenManager
import com.android.purebilibili.data.model.response.SpaceAggregateArchive
import com.android.purebilibili.data.core.R
import com.android.purebilibili.core.util.coreDataLocalizedString

object SpaceProfileRepository {
    suspend fun followedUsers(mid: Long, page: Int): Result<com.android.purebilibili.data.model.response.FollowingsData> = dataRequest {
        val response = NetworkModule.api.getSpaceFollowedUsers(mid, page, TokenManager.csrfCache.orEmpty())
        if (response.code != 0) throw ContentRequestException(response.code, response.message)
        response.data ?: error(coreDataLocalizedString(R.string.cd_following_empty, "关注列表为空"))
    }
    suspend fun specialFollow(mid: Long, add: Boolean): Result<Unit> = dataRequest {
        val csrf = TokenManager.csrfCache.orEmpty()
        val response = if (add) NetworkModule.api.addSpaceSpecialFollow(mid, csrf) else NetworkModule.api.removeSpaceSpecialFollow(mid, csrf)
        if (response.code != 0) throw ContentRequestException(response.code, response.message)
        UserActionRepository.invalidateRelation(mid)
    }
    suspend fun followTime(mid: Long): Result<Long> = dataRequest {
        val data = UserActionRepository.relation(mid).getOrThrow()
        data?.mtime?.takeIf { it > 0 } ?: error(coreDataLocalizedString(R.string.cd_no_follow_time, "暂无可查询的关注时间"))
    }

    suspend fun reserve(sid: Long, cancel: Boolean): Result<Unit> = dataRequest {
        val csrf = TokenManager.csrfCache.orEmpty()
        check(csrf.isNotBlank()) { coreDataLocalizedString(R.string.cd_reserve_login_req, "请先登录后预约") }
        val response = if (cancel) NetworkModule.api.cancelSpaceReserve(sid, csrf) else NetworkModule.api.reserveSpace(sid, csrf)
        if (response.code != 0) throw ContentRequestException(response.code, response.message)
    }

    suspend fun claimVipExperience(): Result<Unit> = dataRequest {
        val mid = TokenManager.midCache ?: error(coreDataLocalizedString(R.string.cd_login_req, "请先登录"))
        val response = NetworkModule.api.claimVipExperience(mid, TokenManager.csrfCache.orEmpty())
        if (response.code != 0) throw ContentRequestException(response.code, response.message)
    }

    suspend fun medalWall(mid: Long): Result<com.android.purebilibili.data.model.response.SpaceMedalWall> = dataRequest {
        val response = NetworkModule.api.getSpaceMedalWall(mid)
        if (response.code != 0) throw ContentRequestException(response.code, response.message)
        response.data ?: error(coreDataLocalizedString(R.string.cd_medal_wall_empty, "勋章墙信息为空"))
    }
    suspend fun opus(mid: Long, offset: String, type: String): Result<com.android.purebilibili.core.network.grpc.SpaceOpusPage> = dataRequest {
        com.android.purebilibili.core.network.grpc.SpaceOpusApi.load(mid, offset, type)
    }
    suspend fun comics(mid: Long): Result<SpaceAggregateArchive> = dataRequest {
        val params = buildSpaceLikedArchiveParams(mid = mid, accessToken = TokenManager.accessTokenCache,
            accessTokenPlatform = TokenManager.accessTokenPlatformCache)
        val response = NetworkModule.spaceApi.getSpaceComics(params)
        if (response.code != 0) throw ContentRequestException(response.code, response.message)
        response.data ?: error(coreDataLocalizedString(R.string.cd_comic_list_empty, "漫画列表为空"))
    }
}
