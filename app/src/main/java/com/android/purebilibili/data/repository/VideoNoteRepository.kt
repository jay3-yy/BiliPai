package com.android.purebilibili.data.repository

import com.android.purebilibili.core.network.NetworkModule
import com.android.purebilibili.core.store.TokenManager
import com.android.purebilibili.data.model.response.PublicVideoNoteInfoData
import com.android.purebilibili.data.model.response.PublicVideoNoteItem
import com.android.purebilibili.data.model.response.VideoNoteInfoData
import com.android.purebilibili.core.store.AccountSessionIdentity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

data class VideoNotePublicNotePage(
    val notes: List<PublicVideoNoteItem>,
    val total: Int
)

data class VideoNoteSnapshot(
    val forbidNoteEntrance: Boolean,
    val privateNote: VideoNoteInfoData?,
    val privateNoteId: String?,
    val publicNotes: List<PublicVideoNoteItem>,
    val publicNoteTotal: Int
)

data class VideoNoteSavePayload(
    val aid: Long,
    val noteId: String?,
    val title: String,
    val summary: String,
    val content: String,
    val tags: String,
    val contentLength: Int,
    val publish: Boolean = false
)

sealed class VideoNoteRepositoryError(message: String) : Exception(message) {
    data object NotLoggedIn : VideoNoteRepositoryError(localizedString(R.string.w11_please_login, "请先登录"))
    data object MissingCsrf : VideoNoteRepositoryError(localizedString(R.string.w17_csrf_relogin, "登录态缺少 CSRF，请重新登录后再试"))
    data object Forbidden : VideoNoteRepositoryError(localizedString(R.string.w17_note_unsupported, "该视频暂不支持笔记"))
    data class ApiError(val code: Int, val apiMessage: String) :
        VideoNoteRepositoryError(apiMessage.ifBlank { localizedString(R.string.w17_note_api_err_fmt, "笔记接口返回异常：$code", code) })
}

object VideoNoteRepository {
    private val api = NetworkModule.api

    suspend fun getVideoNoteSnapshot(
        aid: Long,
        verifyPrivateNote: Boolean = false,
    ): Result<VideoNoteSnapshot> = withContext(Dispatchers.IO) {
        runCatching {
            val forbid = api.getVideoNoteForbidState(aid)
                .takeIf { it.code == 0 }
                ?.data
                ?.forbidNoteEntrance ?: false

            val privateNoteResult = if (hasSession()) {
                loadPrivateNote(aid, verifyPrivateNote)
            } else {
                if (verifyPrivateNote) throw VideoNoteRepositoryError.NotLoggedIn
                null to null
            }
            val publicList = api.getPublicVideoNoteList(oid = aid)
            val publicData = publicList.data

            VideoNoteSnapshot(
                forbidNoteEntrance = forbid,
                privateNote = privateNoteResult.first,
                privateNoteId = privateNoteResult.second,
                publicNotes = publicData?.list.orEmpty(),
                publicNoteTotal = publicData?.page?.total ?: publicData?.list.orEmpty().size
            )
        }.onFailure { if (it is CancellationException) throw it }
    }

    suspend fun savePrivateNote(
        payload: VideoNoteSavePayload,
        owner: AccountSessionIdentity = TokenManager.accountIdentity.value,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            if (!hasSession()) throw VideoNoteRepositoryError.NotLoggedIn
            val csrf = TokenManager.csrfCache?.takeIf { it.isNotBlank() }
                ?: throw VideoNoteRepositoryError.MissingCsrf
            val fields = linkedMapOf(
                "oid" to payload.aid.toString(),
                "oid_type" to "0",
                "title" to payload.title,
                "summary" to payload.summary,
                "content" to payload.content,
                "tags" to payload.tags,
                "cls" to "1",
                "from" to "save",
                "cont_len" to payload.contentLength.toString(),
                "platform" to "web",
                "publish" to if (payload.publish) "1" else "0",
                "csrf" to csrf
            )
            payload.noteId?.takeIf { it.isNotBlank() }?.let { fields["note_id"] = it }

            if (TokenManager.accountIdentity.value != owner) throw CancellationException()
            val response = api.saveVideoNote(fields)
            if (response.code != 0) {
                throw classifyApiError(response.code, response.message)
            }
            response.data?.noteId?.takeIf { it > 0L }?.toString()
                ?: payload.noteId.orEmpty().ifBlank { throw VideoNoteRepositoryError.ApiError(response.code, localizedString(R.string.w17_note_no_id, "保存成功但缺少笔记 ID")) }
        }.onFailure { if (it is CancellationException) throw it }
    }

    suspend fun deletePrivateNote(
        aid: Long,
        noteId: String,
        owner: AccountSessionIdentity = TokenManager.accountIdentity.value,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            if (!hasSession()) throw VideoNoteRepositoryError.NotLoggedIn
            val csrf = TokenManager.csrfCache?.takeIf { it.isNotBlank() }
                ?: throw VideoNoteRepositoryError.MissingCsrf
            if (TokenManager.accountIdentity.value != owner) throw CancellationException()
            val response = api.deleteVideoNote(oid = aid, noteId = noteId, csrf = csrf)
            if (response.code != 0) {
                throw classifyApiError(response.code, response.message)
            }
        }.onFailure { if (it is CancellationException) throw it }
    }

    suspend fun getPublicVideoNotePage(aid: Long, page: Int): Result<VideoNotePublicNotePage> =
        withContext(Dispatchers.IO) {
            runCatching {
                val data = api.getPublicVideoNoteList(oid = aid, pageNumber = page).data
                VideoNotePublicNotePage(
                    notes = data?.list.orEmpty(),
                    total = data?.page?.total ?: data?.list.orEmpty().size
                )
            }
        }

    suspend fun getPublicNoteInfo(cvid: Long): Result<PublicVideoNoteInfoData> = withContext(Dispatchers.IO) {
        runCatching {
            val response = api.getPublicVideoNoteInfo(cvid)
            if (response.code != 0) throw classifyApiError(response.code, response.message)
            response.data ?: throw VideoNoteRepositoryError.ApiError(response.code, localizedString(R.string.w17_note_det_empty, "公开笔记详情为空"))
        }
    }

    private suspend fun loadPrivateNote(aid: Long, verify: Boolean): Pair<VideoNoteInfoData?, String?> {
        val listResponse = api.getPrivateVideoNoteIds(
            oid = aid,
            csrf = TokenManager.csrfCache?.takeIf { it.isNotBlank() }
        )
        if (verify && (listResponse.code != 0 || listResponse.data == null)) {
            throw classifyApiError(listResponse.code, listResponse.message)
        }
        if (listResponse.code != 0) return null to null
        val noteId = listResponse.data?.noteIds?.firstOrNull()?.takeIf { it.isNotBlank() }
            ?: return null to null
        val infoResponse = api.getPrivateVideoNoteInfo(oid = aid, noteId = noteId)
        if (verify && (infoResponse.code != 0 || infoResponse.data == null)) {
            throw classifyApiError(infoResponse.code, infoResponse.message)
        }
        if (infoResponse.code != 0) return null to noteId
        return infoResponse.data to noteId
    }

    private fun hasSession(): Boolean {
        return !TokenManager.sessDataCache.isNullOrBlank()
    }

    private fun classifyApiError(code: Int, message: String): VideoNoteRepositoryError {
        return when (code) {
            -101 -> VideoNoteRepositoryError.NotLoggedIn
            -111 -> VideoNoteRepositoryError.MissingCsrf
            79513 -> VideoNoteRepositoryError.Forbidden
            else -> VideoNoteRepositoryError.ApiError(code, message)
        }
    }
}
