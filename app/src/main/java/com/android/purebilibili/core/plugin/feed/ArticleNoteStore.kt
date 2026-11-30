package com.android.purebilibili.core.plugin.feed

import android.content.Context
import android.util.AtomicFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

/**
 * 文章（RSS）本地笔记。B 站官方笔记 API 只接受视频 oid，文章笔记仅存本地；
 * 内容复用视频笔记的 delta 编码（VideoNoteContentCodec），保证两端样式模型一致。
 */
@Serializable
data class SavedArticleNote(
    val link: String,
    val articleTitle: String,
    val sourceTitle: String,
    val noteTitle: String,
    val content: String,
    val updatedAtEpochMs: Long
)

object ArticleNoteStore {
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }
    private val _revision = MutableStateFlow(0)
    val revision: StateFlow<Int> = _revision.asStateFlow()
    private val mutex = Mutex()

    suspend fun listAsync(context: Context): List<SavedArticleNote> = mutex.withLock {
        withContext(Dispatchers.IO) { read(context) }
    }

    suspend fun getAsync(context: Context, link: String): SavedArticleNote? = mutex.withLock {
        withContext(Dispatchers.IO) { read(context).firstOrNull { it.link == link } }
    }

    suspend fun saveAsync(context: Context, note: SavedArticleNote) = mutex.withLock {
        withContext(Dispatchers.IO) {
            val current = read(context).filterNot { it.link == note.link }
            write(context, listOf(note) + current)
        }
    }

    suspend fun removeAsync(context: Context, link: String): Boolean = mutex.withLock {
        withContext(Dispatchers.IO) {
            val current = read(context)
            val remaining = current.filterNot { it.link == link }
            val removed = remaining.size != current.size
            if (removed) write(context, remaining)
            removed
        }
    }

    fun list(context: Context): List<SavedArticleNote> = read(context)

    fun get(context: Context, link: String): SavedArticleNote? {
        return read(context).firstOrNull { it.link == link }
    }

    fun save(context: Context, note: SavedArticleNote) {
        val current = read(context).filterNot { it.link == note.link }
        write(context, listOf(note) + current)
    }

    fun remove(context: Context, link: String): Boolean {
        val current = read(context)
        val remaining = current.filterNot { it.link == link }
        val removed = remaining.size != current.size
        if (removed) write(context, remaining)
        return removed
    }

    private fun read(context: Context): List<SavedArticleNote> {
        val file = atomicFile(context)
        if (!file.baseFile.exists()) return emptyList()
        return runCatching {
            file.openRead().bufferedReader().use {
                json.decodeFromString<List<SavedArticleNote>>(it.readText())
            }
        }.getOrDefault(emptyList())
    }

    private fun write(context: Context, notes: List<SavedArticleNote>) {
        val file = atomicFile(context)
        file.baseFile.parentFile?.mkdirs()
        val stream = file.startWrite()
        try {
            stream.writer(Charsets.UTF_8).apply { write(json.encodeToString(notes)); flush() }
            file.finishWrite(stream)
            _revision.update { it + 1 }
        } catch (error: Exception) {
            file.failWrite(stream)
            throw error
        }
    }

    private fun atomicFile(context: Context): AtomicFile {
        return AtomicFile(File(context.filesDir, "plugin/article_notes.json"))
    }
}
