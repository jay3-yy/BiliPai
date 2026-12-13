package com.android.purebilibili.feature.message

import com.android.purebilibili.core.network.NetworkModule
import com.android.purebilibili.core.store.AccountSessionIdentity
import com.android.purebilibili.core.store.TokenManager
import com.android.purebilibili.core.network.WbiKeyManager
import com.android.purebilibili.core.network.WbiUtils
import com.android.purebilibili.data.repository.OnDemandRequestCache
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Shared user-profile completion for inbox and message-share session pickers. */
internal object MessageUserInfoLoader {
    private const val MAX_CACHED_USERS = 256
    private var accountIdentity = TokenManager.accountIdentity.value
    private val inFlightRequests = OnDemandRequestCache<Pair<AccountSessionIdentity, Long>, UserBasicInfo?>(
        maxEntries = MAX_CACHED_USERS,
        maxAgeMs = 0L,
    )
    private val users = object : LinkedHashMap<Long, UserBasicInfo>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Long, UserBasicInfo>?): Boolean =
            size > MAX_CACHED_USERS
    }

    @Synchronized
    fun clear() {
        users.clear()
        inFlightRequests.clearCompleted()
    }

    @Synchronized
    fun cached(mid: Long): UserBasicInfo? {
        if (accountIdentity != TokenManager.accountIdentity.value) {
            users.clear()
            accountIdentity = TokenManager.accountIdentity.value
        }
        return users[mid]
    }

    @Synchronized
    fun remember(
        info: UserBasicInfo,
        identity: AccountSessionIdentity = TokenManager.accountIdentity.value,
    ): UserBasicInfo? {
        if (identity != TokenManager.accountIdentity.value) return null
        val merged = InboxUserInfoResolver.mergeFetchedUserInfo(cached(info.mid), info)
        if (merged != null) users[info.mid] = merged
        return merged
    }

    private fun isProfileSatisfied(info: UserBasicInfo?, verifySpaceProfile: Boolean): Boolean {
        if (!InboxUserInfoResolver.hasCompleteUserInfo(info)) return false
        return !verifySpaceProfile || info?.hasSpaceProfile != null
    }

    private fun isMissingUserResponseCode(code: Int): Boolean = code == -404 || code == -400

    suspend fun fetch(mid: Long, verifySpaceProfile: Boolean = false): UserBasicInfo? = withContext(Dispatchers.IO) {
        if (mid <= 0L) return@withContext null
        val identity = TokenManager.accountIdentity.value
        val existing = cached(mid)
        if (isProfileSatisfied(existing, verifySpaceProfile)) return@withContext existing
        inFlightRequests.getOrLoad(identity to mid) {
            val latestExisting = cached(mid)
            if (isProfileSatisfied(latestExisting, verifySpaceProfile)) {
                latestExisting
            } else {
                val cardInfo = InboxUserInfoResolver.mergeFetchedUserInfo(latestExisting, fetchUserCardInfo(mid))
                val user = when {
                    cardInfo?.hasSpaceProfile == false -> cardInfo
                    isProfileSatisfied(cardInfo, verifySpaceProfile) -> cardInfo
                    else -> InboxUserInfoResolver.mergeFetchedUserInfo(cardInfo, fetchSpaceUserInfo(mid))
                }
                user?.let { remember(it, identity) }
            }
        }
    }

    private suspend fun fetchUserCardInfo(mid: Long): UserBasicInfo? {
        return try {
            val response = NetworkModule.api.getUserCard(mid = mid, photo = true)
            val card = response.data?.card
            if (response.code != 0 || card == null) {
                return if (isMissingUserResponseCode(response.code) || (response.code == 0 && card == null)) {
                    UserBasicInfo(mid = mid, name = "", face = "", hasSpaceProfile = false)
                } else {
                    null
                }
            }
            InboxUserInfoResolver.mergeFetchedUserInfo(
                existing = null,
                fetched = UserBasicInfo(
                    mid = card.mid.toLongOrNull() ?: mid,
                    name = card.name,
                    face = card.face,
                    hasSpaceProfile = true,
                ),
            )
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            android.util.Log.w("MessageUserInfo", "User card unavailable for $mid", error)
            null
        }
    }

    private suspend fun fetchSpaceUserInfo(mid: Long): UserBasicInfo? {
        return try {
            val keys = WbiKeyManager.getWbiKeys().getOrNull()
                ?: WbiKeyManager.refreshKeys().getOrNull()
                ?: return null
            val params = WbiUtils.sign(mapOf("mid" to mid.toString()), keys.first, keys.second)
            val response = NetworkModule.spaceApi.getSpaceInfo(params)
            val user = response.data
            if (response.code != 0 || user == null) {
                return if (isMissingUserResponseCode(response.code) || (response.code == 0 && user == null)) {
                    UserBasicInfo(mid = mid, name = "", face = "", hasSpaceProfile = false)
                } else {
                    null
                }
            }
            InboxUserInfoResolver.mergeFetchedUserInfo(
                existing = null,
                fetched = UserBasicInfo(
                    mid = user.mid.takeIf { it > 0L } ?: mid,
                    name = user.name,
                    face = user.face,
                    hasSpaceProfile = true,
                ),
            )
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            android.util.Log.w("MessageUserInfo", "Space profile unavailable for $mid", error)
            null
        }
    }
}
