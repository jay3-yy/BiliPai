package com.android.purebilibili.feature.dynamic.components

import android.content.Context
import android.net.Uri
import com.android.purebilibili.data.model.response.DynamicPublishDraft
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID
import com.android.purebilibili.R

/** Draft images belong to the current account and are kept until the draft is replaced or cleared. */
internal object DynamicDraftStore {
    private val json = Json { ignoreUnknownKeys = true }
    private const val MAX_IMAGE_BYTES = 15L * 1024 * 1024

    fun load(context: Context, uid: Long, key: String = "main"): DynamicPublishDraft? {
        if (uid <= 0) return null
        val stored = context.getSharedPreferences("dynamic_publish_drafts", Context.MODE_PRIVATE)
            .getString("$uid:$key", null) ?: return null
        return runCatching { json.decodeFromString<DynamicPublishDraft>(stored) }.getOrNull()
    }

    suspend fun save(context: Context, uid: Long, draft: DynamicPublishDraft, key: String = "main"): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            require(uid > 0) { context.getString(R.string.w11_please_login) }
            val folder = File(context.filesDir, "dynamic_drafts/$uid/$key")
            check(folder.isDirectory || folder.mkdirs()) { context.getString(R.string.w11_draft_save_img_err) }
            val created = mutableListOf<File>()
            try {
                val images = draft.imageUris.map { value ->
                    val uri = Uri.parse(value)
                    if (uri.scheme == "https" || uri.scheme == "http") return@map value
                    val original = uri.path?.let(::File)
                    if (uri.scheme == "file" && original?.parentFile?.canonicalFile == folder.canonicalFile && original?.isFile == true) return@map value
                    val mime = runCatching { context.contentResolver.getType(uri) }.getOrNull()
                        ?: uri.path?.substringAfterLast('.', "")?.let { android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(it.lowercase()) }
                    val extension = when (mime) {
                        "image/png" -> "png"
                        "image/webp" -> "webp"
                        "image/gif" -> "gif"
                        "image/heic" -> "heic"
                        "image/heif" -> "heif"
                        else -> "jpg"
                    }
                    val destination = File(folder, "${UUID.randomUUID()}.$extension")
                    created += destination
                    val source = context.contentResolver.openInputStream(uri) ?: error(context.getString(R.string.w11_draft_read_img_err))
                    source.use { input -> destination.outputStream().use { output ->
                        val buffer = ByteArray(32 * 1024)
                        var total = 0L
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            total += count
                            check(total <= MAX_IMAGE_BYTES) { context.getString(R.string.w11_img_over_15mb) }
                            output.write(buffer, 0, count)
                        }
                        check(total > 0) { context.getString(R.string.w11_img_empty_err) }
                    } }
                    Uri.fromFile(destination).toString()
                }
                val saved = draft.copy(imageUris = images)
                val preferences = context.getSharedPreferences("dynamic_publish_drafts", Context.MODE_PRIVATE)
                check(preferences.edit().putString("$uid:$key", json.encodeToString(saved)).commit()) { context.getString(R.string.w11_draft_save_err) }
                val keep = images.mapNotNull { value -> Uri.parse(value).takeIf { it.scheme == "file" }?.path }.toSet()
                // The new draft is already committed; cleanup must not roll back its images.
                runCatching { folder.listFiles()?.forEach { if (it.absolutePath !in keep) it.delete() } }
                Unit
            } catch (e: Exception) {
                created.forEach(File::delete)
                throw e
            }
        }
    }

    suspend fun clear(context: Context, uid: Long, key: String = "main"): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            if (uid > 0) {
                val preferences = context.getSharedPreferences("dynamic_publish_drafts", Context.MODE_PRIVATE)
                check(preferences.edit().remove("$uid:$key").commit()) { context.getString(R.string.w11_draft_clear_err) }
                File(context.filesDir, "dynamic_drafts/$uid/$key").deleteRecursively()
            }
            Unit
        }
    }
}
