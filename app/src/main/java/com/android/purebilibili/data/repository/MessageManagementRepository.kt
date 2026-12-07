package com.android.purebilibili.data.repository

import com.android.purebilibili.core.network.AccountCookieSession
import com.android.purebilibili.core.network.NetworkModule
import com.android.purebilibili.core.store.AccountSessionIdentity
import com.android.purebilibili.core.store.TokenManager
import com.android.purebilibili.data.model.response.EmotePackage
import com.android.purebilibili.data.model.response.MessageLikeDetailData
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.put
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

internal object MessageManagementRepository {
    private suspend fun <T> io(block: suspend () -> T): Result<T> = withContext(Dispatchers.IO) {
        runCatching { block() }.onFailure { if (it is CancellationException) throw it }
    }
    suspend fun contacts(
        kind: String,
        page: Int,
        query: String = "",
        account: AccountSessionIdentity = TokenManager.accountIdentity.value,
    ): Result<List<com.android.purebilibili.data.model.response.FollowingUser>> = io {
        if (kind == "blacklist") {
            val session = blacklistSession(account)
            val response = NetworkModule.api.getRelationBlacks(pageSize = 50, page = page, accountSession = session)
            check(response.code == 0) { response.message.ifBlank { localizedString(R.string.w17_msg_blk_fail, "加载黑名单失败") } }
            response.data.list
        } else {
            val mid = requireNotNull(TokenManager.midCache?.takeIf { it > 0 }) { localizedString(R.string.w14_please_login, "请先登录") }
            val response = when {
                query.isNotBlank() -> NetworkModule.messageApi.searchMessageContacts(mid, query, page)
                kind == "fans" -> NetworkModule.api.getFollowers(mid, pn = page, ps = 50)
                else -> NetworkModule.api.getFollowings(mid, pn = page, ps = 50)
            }
            check(response.code == 0) { response.message.ifBlank { localizedString(R.string.w17_msg_contacts_fail, "加载通讯录失败") } }
            response.data?.list.orEmpty()
        }
    }
    suspend fun likeDetail(id: Long, page: Int, lastMid: Long): Result<MessageLikeDetailData> = io {
        val response = NetworkModule.messageApi.getLikeDetail(id, page, lastMid)
        check(response.code == 0) { response.message.ifBlank { localizedString(R.string.w17_msg_likes_fail, "加载点赞详情失败") } }
        requireNotNull(response.data) { localizedString(R.string.w17_msg_likes_empty, "点赞详情为空") }
    }
    suspend fun deleteSystemNotice(id: Long): Result<Unit> = io {
        val csrf = requireNotNull(TokenManager.csrfCache?.takeIf { it.isNotBlank() }) { localizedString(R.string.w11_please_login, "请先登录") }
        val response = NetworkModule.messageApi.deleteSystemNotice(csrf = csrf, body = buildJsonObject {
            put("csrf", csrf)
            put("ids", buildJsonArray { add(id) })
            put("station_ids", buildJsonArray {})
            put("type", 4)
            put("mobi_app", "android")
        })
        check(response.code == 0) { response.message.ifBlank { localizedString(R.string.w14_msg_delete_sys_failed, "删除通知失败") } }
    }
    suspend fun emotes(): Result<List<EmotePackage>> = com.android.purebilibili.data.repository.CommentRepository.getEmotePackages()
    suspend fun block(
        mid: Long,
        blocked: Boolean,
        account: AccountSessionIdentity = TokenManager.accountIdentity.value,
    ): Result<Unit> = io {
        val session = blacklistSession(account)
        val csrf = requireNotNull(session.seed["bili_jct"]) { localizedString(R.string.w14_please_login, "请先登录") }
        val response = NetworkModule.api.modifyRelation(
            fid = mid, act = if (blocked) 5 else 6, csrf = csrf, accountSession = session,
        )
        check(response.code == 0) { response.message.ifBlank { localizedString(R.string.w17_msg_blk_upd_fail, "更新黑名单失败") } }
    }

    private fun blacklistSession(account: AccountSessionIdentity): AccountCookieSession {
        TokenManager.awaitRestore()
        return synchronized(TokenManager) {
            check(TokenManager.accountIdentity.value == account) { localizedString(R.string.release648_blacklist_reload_account_changed, "账号已切换，请重新加载") }
            AccountCookieSession.main().also { check(it.sessData.isNotBlank()) { localizedString(R.string.w14_please_login, "请先登录") } }
        }
    }
    suspend fun report(mid: Long, messageKey: Long?, reason: Int, description: String): Result<Unit> = io {
        val csrf = requireNotNull(TokenManager.csrfCache?.takeIf { it.isNotBlank() }) { localizedString(R.string.w11_please_login, "请先登录") }
        val response = NetworkModule.messageApi.reportPrivateMessage(mapOf(
            "biz_code" to "4", "accused_uid" to mid.toString(), "object_id" to mid.toString(),
            "reason_type" to reason.toString(), "reason_desc" to description, "module" to "604", "csrf" to csrf,
            "comment" to buildJsonObject {
                put("group_id", 0)
                if (messageKey != null) put("msg_key", messageKey.toString())
            }.toString(),
            "extra" to buildJsonObject { put("msg_keys", buildJsonArray {}) }.toString(),
        ))
        check(response.code == 0) { response.message.ifBlank { localizedString(R.string.w17_rpt_submit_fail, "举报提交失败") } }
    }
}
