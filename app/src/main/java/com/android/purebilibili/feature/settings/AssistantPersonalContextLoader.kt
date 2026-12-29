package com.android.purebilibili.feature.settings

import android.app.Application
import com.android.purebilibili.core.network.AccountCookieSession
import com.android.purebilibili.core.network.NetworkModule
import com.android.purebilibili.core.store.AccountPurpose
import com.android.purebilibili.core.store.AccountSessionIdentity
import com.android.purebilibili.core.store.AccountSessionStore
import com.android.purebilibili.core.store.TokenManager
import com.android.purebilibili.data.repository.ActionRepository
import com.android.purebilibili.data.repository.FavoriteRepository
import com.android.purebilibili.data.repository.HistoryRepository
import com.android.purebilibili.data.repository.LikedVideosRepository
import com.android.purebilibili.feature.list.isFavoriteFolderPrivate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal object AssistantPersonalContextLoader {

    suspend fun loadPublicFavoriteFolders(
        app: Application,
        expectedIdentity: AccountSessionIdentity,
    ): Result<List<PersonalFavoriteFolderOption>> = withContext(Dispatchers.IO) {
        try {
            TokenManager.awaitRestore()
            val mid = requireStableMainMid(expectedIdentity)
            val folders = FavoriteRepository.getFavFolders(mid).getOrThrow()
            ensureIdentityUnchanged(expectedIdentity)
            val publicOptions = folders
                .filterNot { isFavoriteFolderPrivate(it.attr) }
                .map { folder ->
                    PersonalFavoriteFolderOption(
                        mediaId = folder.id,
                        title = folder.title.ifBlank { "默认收藏夹" },
                        mediaCount = folder.media_count,
                    )
                }
            Result.success(publicOptions)
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (error: Exception) {
            Result.failure(error)
        }
    }

    suspend fun loadContext(
        app: Application,
        expectedIdentity: AccountSessionIdentity,
        source: PersonalContextSource,
        granularity: PersonalContextGranularity = PersonalContextGranularity.SUMMARY_ONLY,
        historyWindow: PersonalContextHistoryWindow = PersonalContextHistoryWindow.LAST_30_DAYS,
        selectedFolderId: Long? = null,
        historyQuery: String = "",
    ): Result<PersonalContextAttachment> = withContext(Dispatchers.IO) {
        try {
            TokenManager.awaitRestore()
            val mainMid = requireStableMainMid(expectedIdentity)
            val storedAccounts = AccountSessionStore.getAccounts(app)
            val mainDisplayLabel = formatAccountDisplayLabel(
                mid = mainMid,
                name = storedAccounts.firstOrNull { it.mid == mainMid }?.name.orEmpty(),
            )

            val attachment = when (source) {
                PersonalContextSource.WATCH_HISTORY -> loadWatchHistory(
                    app = app,
                    expectedIdentity = expectedIdentity,
                    mainMid = mainMid,
                    mainDisplayLabel = mainDisplayLabel,
                    window = historyWindow,
                    historyQuery = historyQuery,
                    granularity = granularity,
                )
                PersonalContextSource.DYNAMIC_DIGEST -> loadAssistantDynamicDigest(
                    app, expectedIdentity, mainDisplayLabel, granularity,
                )
                PersonalContextSource.FAVORITE_FOLDERS -> loadFavorites(
                    expectedIdentity = expectedIdentity,
                    mainMid = mainMid,
                    mainDisplayLabel = mainDisplayLabel,
                    selectedFolderId = selectedFolderId,
                    granularity = granularity,
                )
                PersonalContextSource.FOLLOWINGS -> loadFollowings(
                    expectedIdentity = expectedIdentity,
                    mainMid = mainMid,
                    mainDisplayLabel = mainDisplayLabel,
                    granularity = granularity,
                )
                PersonalContextSource.LIKED_VIDEOS -> loadLikedVideos(
                    expectedIdentity = expectedIdentity,
                    mainMid = mainMid,
                    mainDisplayLabel = mainDisplayLabel,
                    granularity = granularity,
                )
            }
            ensureIdentityUnchanged(expectedIdentity)
            Result.success(attachment)
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (error: Exception) {
            Result.failure(error)
        }
    }

    private suspend fun loadWatchHistory(
        app: Application,
        expectedIdentity: AccountSessionIdentity,
        mainMid: Long,
        mainDisplayLabel: String,
        window: PersonalContextHistoryWindow,
        historyQuery: String,
        granularity: PersonalContextGranularity,
    ): PersonalContextAttachment {
        val purposeMid = AccountSessionStore.getPurposeAccountMid(app, AccountPurpose.WATCH_HISTORY)
        val purposeSessionAccount = if (purposeMid != null) {
            AccountSessionStore.getPurposeAccount(app, AccountPurpose.WATCH_HISTORY)
                ?: error("独立观看历史账号已失效，请重新登录或在账号设置中改为跟随主账号")
        } else {
            null
        }
        check(purposeSessionAccount?.mid == purposeMid) { "观看历史账号已变化，请重新授权" }
        val cookieSession = purposeSessionAccount?.let(AccountCookieSession::from)
        val effectiveMid = purposeSessionAccount?.mid ?: mainMid
        val accountLabel = if (purposeSessionAccount != null) {
            formatAccountDisplayLabel(purposeSessionAccount.mid, purposeSessionAccount.name)
        } else {
            mainDisplayLabel
        }
        val purposeLabel = if (purposeSessionAccount != null && purposeSessionAccount.mid != mainMid) {
            "观看历史用途账号（$accountLabel）"
        } else {
            "主账号（$accountLabel）"
        }
        val scope = "watch_history_mid_${effectiveMid}_gen_${expectedIdentity.generation}"

        val collected = mutableListOf<com.android.purebilibili.data.model.response.HistoryData>()
        var cursorMax = 0L
        var cursorViewAt = 0L
        var cursorBusiness: String? = null
        val cutoffSec = (System.currentTimeMillis() - window.days.toLong() * 86_400_000L) / 1000L

        // 最多拉取 3 页（约 90 条），兼顾分析代表性与接口节制
        for (page in 0 until 3) {
            ensureIdentityUnchanged(expectedIdentity)
            check(AccountSessionStore.getPurposeAccountMid(app, AccountPurpose.WATCH_HISTORY) == purposeMid) {
                "观看历史账号已变化，请重新授权"
            }
            val result = HistoryRepository.getHistoryList(
                ps = 30,
                max = cursorMax,
                viewAt = cursorViewAt,
                business = cursorBusiness,
                session = cookieSession,
            ).getOrThrow()
            if (result.list.isEmpty()) break
            collected += result.list
            val oldestViewAt = result.list.minOfOrNull { it.view_at } ?: 0L
            val nextCursor = result.cursor
            if (nextCursor == null || nextCursor.max <= 0L || (oldestViewAt in 1L until cutoffSec)) {
                break
            }
            if (nextCursor.max == cursorMax && nextCursor.view_at == cursorViewAt) break
            cursorMax = nextCursor.max
            cursorViewAt = nextCursor.view_at
            cursorBusiness = nextCursor.business
        }

        // 若读取期间用途账号绑定被修改，立即放弃结果避免跨账号串用
        val latestPurposeMid = AccountSessionStore.getPurposeAccountMid(app, AccountPurpose.WATCH_HISTORY)
        if (latestPurposeMid != purposeMid) {
            error("观看历史账号已变化，请重新授权")
        }

        return buildWatchHistoryPersonalContext(
            items = collected,
            historyQuery = historyQuery,
            window = window,
            granularity = granularity,
            accountDisplayLabel = accountLabel,
            accountPurposeLabel = purposeLabel,
            dataAccountScope = scope,
            accountGeneration = expectedIdentity.generation,
        ).copy(historyPurposeMid = purposeMid)
    }

    private suspend fun loadFavorites(
        expectedIdentity: AccountSessionIdentity,
        mainMid: Long,
        mainDisplayLabel: String,
        selectedFolderId: Long?,
        granularity: PersonalContextGranularity,
    ): PersonalContextAttachment {
        val allFolders = FavoriteRepository.getFavFolders(mainMid).getOrThrow()
        ensureIdentityUnchanged(expectedIdentity)
        val selectedFolder = selectedFolderId?.let { id ->
            allFolders.firstOrNull { it.id == id && !isFavoriteFolderPrivate(it.attr) }
        }
        val folderItems = if (selectedFolder != null) {
            FavoriteRepository.getFavoriteList(
                mediaId = selectedFolder.id,
                pn = 1,
                ps = 40,
            ).getOrThrow().medias.orEmpty()
        } else {
            emptyList()
        }
        ensureIdentityUnchanged(expectedIdentity)
        return buildFavoritePersonalContext(
            allFolders = allFolders,
            selectedFolder = selectedFolder,
            selectedFolderItems = folderItems,
            granularity = granularity,
            accountDisplayLabel = mainDisplayLabel,
            dataAccountScope = "favorites_mid_${mainMid}_gen_${expectedIdentity.generation}",
            accountGeneration = expectedIdentity.generation,
        )
    }

    private suspend fun loadFollowings(
        expectedIdentity: AccountSessionIdentity,
        mainMid: Long,
        mainDisplayLabel: String,
        granularity: PersonalContextGranularity,
    ): PersonalContextAttachment {
        val tags = ActionRepository.getFollowGroupTags().getOrDefault(emptyList())
        ensureIdentityUnchanged(expectedIdentity)
        val response = NetworkModule.api.getFollowings(vmid = mainMid, pn = 1, ps = 50)
        ensureIdentityUnchanged(expectedIdentity)
        check(response.code == 0) { response.message.ifBlank { "读取关注列表失败（${response.code}）" } }
        val users = response.data?.list.orEmpty()
        val total = response.data?.total ?: users.size
        return buildFollowingPersonalContext(
            tags = tags,
            recentFollowings = users,
            totalFollowingCount = total,
            granularity = granularity,
            accountDisplayLabel = mainDisplayLabel,
            dataAccountScope = "followings_mid_${mainMid}_gen_${expectedIdentity.generation}",
            accountGeneration = expectedIdentity.generation,
        )
    }

    private suspend fun loadLikedVideos(
        expectedIdentity: AccountSessionIdentity,
        mainMid: Long,
        mainDisplayLabel: String,
        granularity: PersonalContextGranularity,
    ): PersonalContextAttachment {
        val page = LikedVideosRepository.getLikedVideos(mid = mainMid, page = 1, pageSize = 40).getOrThrow()
        ensureIdentityUnchanged(expectedIdentity)
        return buildLikedVideosPersonalContext(
            items = page.items,
            totalLikedCount = page.total,
            granularity = granularity,
            accountDisplayLabel = mainDisplayLabel,
            dataAccountScope = "liked_mid_${mainMid}_gen_${expectedIdentity.generation}",
            accountGeneration = expectedIdentity.generation,
        )
    }

    private fun requireStableMainMid(expectedIdentity: AccountSessionIdentity): Long {
        ensureIdentityUnchanged(expectedIdentity)
        return expectedIdentity.mid?.takeIf { it > 0L }
            ?: error("请先登录 B 站账号后再读取个人数据")
    }

    private fun ensureIdentityUnchanged(expectedIdentity: AccountSessionIdentity) {
        if (TokenManager.accountIdentity.value != expectedIdentity) {
            throw CancellationException("Account session changed during personal context load")
        }
    }

    private fun formatAccountDisplayLabel(mid: Long, name: String): String {
        val cleanName = name.trim()
        return if (cleanName.isNotEmpty()) cleanName else "当前登录账号"
    }
}
