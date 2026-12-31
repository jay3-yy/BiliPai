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
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

@Serializable
data class SavedSubscriptionFeed(
    val id: String,
    val title: String,
    val url: String,
    val enabled: Boolean = true,
    /** 分组名，空串表示未分组；OPML 导入时取父级文件夹名。 */
    val group: String = "",
)

data class RenameSubscriptionCategoryResult(
    val targetName: String,
    val merged: Boolean,
    val movedFeedCount: Int,
)

data class DeletedSubscriptionCategorySnapshot(
    val name: String,
    val previousIndex: Int,
    val affectedFeedIds: Set<String>,
)

object SubscriptionFeedStore {
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }
    private val _revision = MutableStateFlow(0)
    val revision: StateFlow<Int> = _revision.asStateFlow()
    private val mutex = Mutex()

    suspend fun list(context: Context): List<SavedSubscriptionFeed> = mutex.withLock {
        withContext(Dispatchers.IO) { read(context) }
    }

    suspend fun listCategories(context: Context): List<String> = mutex.withLock {
        withContext(Dispatchers.IO) { readCategories(context) }
    }

    /** 同步读取：仅供无法改为挂起调用的同步路径（如 FeedSourceCatalog）使用；写路径一律走 suspend。 */
    fun listBlocking(context: Context): List<SavedSubscriptionFeed> = read(context)

    suspend fun addAll(context: Context, imported: List<ImportedSubscription>): Int = mutex.withLock {
        withContext(Dispatchers.IO) {
            val current = read(context).toMutableList()
            val seen = current.map { it.url }.toMutableSet()
            val usedIds = current.map { it.id }.toMutableSet()
            var added = 0
            imported.forEach { item ->
                val url = item.url.trim()
                if (!isHttpFeedUrl(url) || !seen.add(url)) return@forEach
                val feed = SavedSubscriptionFeed(
                    id = uniqueFeedId(url, usedIds),
                    title = item.title.trim().ifBlank { url },
                    url = url,
                    group = item.group.trim(),
                )
                usedIds += feed.id
                current += feed
                added += 1
            }
            if (added > 0) write(context, current)
            added
        }
    }

    suspend fun add(
        context: Context,
        title: String,
        url: String,
        group: String = "",
    ): Result<SavedSubscriptionFeed> {
        val trimmedUrl = url.trim()
        if (!isHttpFeedUrl(trimmedUrl)) {
            return Result.failure(IllegalArgumentException(localizedString(R.string.w17_feed_http_only, "只接受 http 或 https 订阅地址")))
        }
        return mutex.withLock {
            withContext(Dispatchers.IO) {
                val current = read(context)
                val feed = SavedSubscriptionFeed(
                    id = uniqueFeedId(trimmedUrl, current.map { it.id }.toSet()),
                    title = title.trim().ifBlank { trimmedUrl },
                    url = trimmedUrl,
                    group = group.trim(),
                )
                write(context, current.filterNot { it.url == feed.url } + feed)
                Result.success(feed)
            }
        }
    }

    /** 编辑现有订阅的名称、地址或分组；地址变更时校验合法性与去重。 */
    suspend fun updateFeed(
        context: Context,
        id: String,
        title: String,
        url: String,
        group: String,
    ): Result<SavedSubscriptionFeed> {
        val trimmedUrl = url.trim()
        if (!isHttpFeedUrl(trimmedUrl)) {
            return Result.failure(IllegalArgumentException(localizedString(R.string.w17_feed_http_only, "只接受 http 或 https 订阅地址")))
        }
        return mutex.withLock {
            withContext(Dispatchers.IO) {
                val current = read(context)
                val existing = current.firstOrNull { it.id == id }
                    ?: return@withContext Result.failure(IllegalArgumentException(localizedString(R.string.w17_feed_not_found, "订阅不存在")))
                if (current.any { it.id != id && it.url == trimmedUrl }) {
                    return@withContext Result.failure(IllegalArgumentException(localizedString(R.string.w17_feed_dup_url, "该订阅地址已存在")))
                }
                val updated = existing.copy(
                    title = title.trim().ifBlank { trimmedUrl },
                    url = trimmedUrl,
                    group = group.trim(),
                )
                if (updated != existing) {
                    write(context, current.map { if (it.id == id) updated else it })
                }
                Result.success(updated)
            }
        }
    }

    suspend fun remove(context: Context, id: String) {
        removeAll(context, setOf(id))
    }

    suspend fun removeAll(context: Context, ids: Set<String>): Int {
        if (ids.isEmpty()) return 0
        return mutex.withLock {
            withContext(Dispatchers.IO) {
                val current = read(context)
                val remaining = current.filterNot { it.id in ids }
                val removed = current.size - remaining.size
                if (removed > 0) write(context, remaining)
                removed
            }
        }
    }

    suspend fun setEnabled(context: Context, id: String, enabled: Boolean) {
        mutex.withLock {
            withContext(Dispatchers.IO) {
                write(context, read(context).map { if (it.id == id) it.copy(enabled = enabled) else it })
            }
        }
    }

    /** 按分组批量启用或停用订阅；返回实际发生状态变化的条目数。 */
    suspend fun setGroupEnabled(context: Context, group: String, enabled: Boolean): Int {
        val normalized = group.trim()
        return mutex.withLock {
            withContext(Dispatchers.IO) {
                val current = read(context)
                val updated = applyGroupEnabled(current, normalized, enabled)
                val changed = current.zip(updated).count { it.first != it.second }
                if (changed > 0) write(context, updated)
                changed
            }
        }
    }

    /** 批量启用或停用所选订阅。 */
    suspend fun setEnabledForIds(context: Context, ids: Set<String>, enabled: Boolean): Int {
        if (ids.isEmpty()) return 0
        return mutex.withLock {
            withContext(Dispatchers.IO) {
                val current = read(context)
                val updated = applyBatchEnabled(current, ids, enabled)
                val changed = current.zip(updated).count { it.first != it.second }
                if (changed > 0) write(context, updated)
                changed
            }
        }
    }

    /** 批量修改所选订阅的分组。 */
    suspend fun setGroupForIds(context: Context, ids: Set<String>, group: String): Int {
        if (ids.isEmpty()) return 0
        val normalized = group.trim()
        return mutex.withLock {
            withContext(Dispatchers.IO) {
                val current = read(context)
                val updated = applyBatchGroup(current, ids, normalized)
                val changed = current.zip(updated).count { it.first != it.second }
                if (changed > 0) write(context, updated)
                changed
            }
        }
    }

    /** 后台标题补全用：仅在标题确实变化时写入，避免 revision 空转。 */
    suspend fun updateTitle(context: Context, id: String, title: String) {
        val trimmed = title.trim()
        if (trimmed.isEmpty()) return
        mutex.withLock {
            withContext(Dispatchers.IO) {
                val current = read(context)
                if (current.none { it.id == id && it.title != trimmed }) return@withContext
                write(context, current.map { if (it.id == id) it.copy(title = trimmed) else it })
            }
        }
    }

    /** 设置分组；空串表示移出分组。仅变化时写入。 */
    suspend fun setGroup(context: Context, id: String, group: String) {
        val normalized = group.trim()
        mutex.withLock {
            withContext(Dispatchers.IO) {
                val current = read(context)
                if (current.none { it.id == id && it.group != normalized }) return@withContext
                write(context, current.map { if (it.id == id) it.copy(group = normalized) else it })
            }
        }
    }

    /** 新建分类，并可选地将指定订阅源归入该分类。 */
    suspend fun createCategory(
        context: Context,
        name: String,
        feedIds: Set<String> = emptySet(),
    ): Result<String> {
        val normalized = name.trim()
        if (normalized.isEmpty()) {
            return Result.failure(IllegalArgumentException("分类名称不能为空"))
        }
        return mutex.withLock {
            withContext(Dispatchers.IO) {
                val currentFeeds = read(context)
                val currentCategories = resolveOrderedSubscriptionCategories(
                    feedGroups = currentFeeds.map { it.group },
                    savedCategories = readCategories(context),
                )
                if (normalized in currentCategories) {
                    return@withContext Result.failure(IllegalArgumentException("分类「$normalized」已存在"))
                }
                val updatedCategories = currentCategories + normalized
                val updatedFeeds = if (feedIds.isNotEmpty()) {
                    applyBatchGroup(currentFeeds, feedIds, normalized)
                } else {
                    currentFeeds
                }
                writeCategoriesOnly(context, updatedCategories)
                if (updatedFeeds != currentFeeds) {
                    writeFeedsOnly(context, updatedFeeds)
                }
                _revision.update { it + 1 }
                Result.success(normalized)
            }
        }
    }

    /** 重命名分类；若目标名称已存在则自动合并两个分类。 */
    suspend fun renameCategory(
        context: Context,
        oldName: String,
        newName: String,
    ): Result<RenameSubscriptionCategoryResult> {
        val normalizedOld = oldName.trim()
        val normalizedNew = newName.trim()
        if (normalizedOld.isEmpty()) {
            return Result.failure(IllegalArgumentException("无法重命名未分类"))
        }
        if (normalizedNew.isEmpty()) {
            return Result.failure(IllegalArgumentException("分类名称不能为空"))
        }
        if (normalizedOld == normalizedNew) {
            return Result.success(
                RenameSubscriptionCategoryResult(
                    targetName = normalizedNew,
                    merged = false,
                    movedFeedCount = 0,
                )
            )
        }
        return mutex.withLock {
            withContext(Dispatchers.IO) {
                val currentFeeds = read(context)
                val currentCategories = resolveOrderedSubscriptionCategories(
                    feedGroups = currentFeeds.map { it.group },
                    savedCategories = readCategories(context),
                )
                val (updatedFeeds, updatedCategories, result) = applyRenameSubscriptionCategory(
                    feeds = currentFeeds,
                    categories = currentCategories,
                    oldName = normalizedOld,
                    newName = normalizedNew,
                )
                writeCategoriesOnly(context, updatedCategories)
                if (updatedFeeds != currentFeeds) {
                    writeFeedsOnly(context, updatedFeeds)
                }
                _revision.update { it + 1 }
                Result.success(result)
            }
        }
    }

    /** 解散分类：不删除订阅源，仅将该分类下的订阅源移回未分类；返回快照以支持撤销。 */
    suspend fun deleteCategory(
        context: Context,
        name: String,
    ): DeletedSubscriptionCategorySnapshot {
        val normalized = name.trim()
        return mutex.withLock {
            withContext(Dispatchers.IO) {
                val currentFeeds = read(context)
                val currentCategories = resolveOrderedSubscriptionCategories(
                    feedGroups = currentFeeds.map { it.group },
                    savedCategories = readCategories(context),
                )
                val (updatedFeeds, updatedCategories, snapshot) = applyDeleteSubscriptionCategory(
                    feeds = currentFeeds,
                    categories = currentCategories,
                    name = normalized,
                )
                writeCategoriesOnly(context, updatedCategories)
                if (updatedFeeds != currentFeeds) {
                    writeFeedsOnly(context, updatedFeeds)
                }
                _revision.update { it + 1 }
                snapshot
            }
        }
    }

    /** 撤销解散分类：恢复分类顺序及原属订阅源。 */
    suspend fun restoreDeletedCategory(
        context: Context,
        snapshot: DeletedSubscriptionCategorySnapshot,
    ) {
        val normalized = snapshot.name.trim()
        if (normalized.isEmpty()) return
        mutex.withLock {
            withContext(Dispatchers.IO) {
                val currentFeeds = read(context)
                val currentCategories = resolveOrderedSubscriptionCategories(
                    feedGroups = currentFeeds.map { it.group },
                    savedCategories = readCategories(context),
                )
                val (updatedFeeds, updatedCategories) = applyRestoreDeletedCategory(
                    feeds = currentFeeds,
                    categories = currentCategories,
                    snapshot = snapshot,
                )
                writeCategoriesOnly(context, updatedCategories)
                if (updatedFeeds != currentFeeds) {
                    writeFeedsOnly(context, updatedFeeds)
                }
                _revision.update { it + 1 }
            }
        }
    }

    /** 调整分类显示顺序（direction < 0 上移，> 0 下移）。 */
    suspend fun moveCategory(
        context: Context,
        name: String,
        direction: Int,
    ): Boolean {
        val normalized = name.trim()
        if (normalized.isEmpty() || direction == 0) return false
        return mutex.withLock {
            withContext(Dispatchers.IO) {
                val currentFeeds = read(context)
                val currentCategories = resolveOrderedSubscriptionCategories(
                    feedGroups = currentFeeds.map { it.group },
                    savedCategories = readCategories(context),
                )
                val updated = applyMoveSubscriptionCategory(currentCategories, normalized, direction)
                if (updated == currentCategories) return@withContext false
                writeCategoriesOnly(context, updated)
                _revision.update { it + 1 }
                true
            }
        }
    }

    /** 将指定分类下的成员集合同步为 selectedFeedIds：新增勾选项移入该分类，取消勾选的原成员移回未分类。 */
    suspend fun setCategoryFeeds(
        context: Context,
        category: String,
        selectedFeedIds: Set<String>,
    ): Int {
        val normalized = category.trim()
        if (normalized.isEmpty()) return 0
        return mutex.withLock {
            withContext(Dispatchers.IO) {
                val currentFeeds = read(context)
                val updatedFeeds = applySetCategoryFeeds(currentFeeds, normalized, selectedFeedIds)
                val changed = currentFeeds.zip(updatedFeeds).count { it.first != it.second }
                val currentCategories = resolveOrderedSubscriptionCategories(
                    feedGroups = currentFeeds.map { it.group },
                    savedCategories = readCategories(context),
                )
                val needsCategoryEntry = normalized !in currentCategories
                if (needsCategoryEntry) {
                    writeCategoriesOnly(context, currentCategories + normalized)
                }
                if (changed > 0) {
                    writeFeedsOnly(context, updatedFeeds)
                }
                if (changed > 0 || needsCategoryEntry) {
                    _revision.update { it + 1 }
                }
                changed
            }
        }
    }

    /** url 的 32 位哈希；与现有条目冲突时追加序号，避免两个订阅共用 id 造成连删/筛选串台。 */
    private fun uniqueFeedId(url: String, usedIds: Set<String>): String {
        val base = url.hashCode().toUInt().toString(16)
        if (base !in usedIds) return base
        var suffix = 1
        while (true) {
            val candidate = "$base-$suffix"
            if (candidate !in usedIds) return candidate
            suffix += 1
        }
    }

    private fun write(context: Context, feeds: List<SavedSubscriptionFeed>) {
        writeFeedsOnly(context, feeds)
        _revision.update { it + 1 }
    }

    private fun writeFeedsOnly(context: Context, feeds: List<SavedSubscriptionFeed>) {
        val file = file(context)
        file.baseFile.parentFile?.mkdirs()
        val stream = file.startWrite()
        try {
            stream.writer(Charsets.UTF_8).apply { write(json.encodeToString(feeds)); flush() }
            file.finishWrite(stream)
        } catch (error: Exception) {
            file.failWrite(stream)
            throw error
        }
    }

    private fun writeCategoriesOnly(context: Context, categories: List<String>) {
        val sanitized = categories.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        val file = categoriesFile(context)
        file.baseFile.parentFile?.mkdirs()
        val stream = file.startWrite()
        try {
            stream.writer(Charsets.UTF_8).apply { write(json.encodeToString(sanitized)); flush() }
            file.finishWrite(stream)
        } catch (error: Exception) {
            file.failWrite(stream)
            throw error
        }
    }

    private fun readCategories(context: Context): List<String> {
        val file = categoriesFile(context)
        if (!file.baseFile.exists()) return emptyList()
        return runCatching {
            file.openRead().bufferedReader().use {
                json.decodeFromString<List<String>>(it.readText())
            }.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        }.getOrElse { error ->
            com.android.purebilibili.core.util.Logger.w(
                "SubscriptionFeedStore",
                "分类列表解析失败，暂按默认顺序处理: ${error.message.orEmpty()}"
            )
            emptyList()
        }
    }

    private fun read(context: Context): List<SavedSubscriptionFeed> {
        val file = file(context)
        if (!file.baseFile.exists()) return emptyList()
        return runCatching {
            file.openRead().bufferedReader().use {
                json.decodeFromString<List<SavedSubscriptionFeed>>(it.readText())
            }
        }.getOrElse { error ->
            // 损坏文件不能静默当作空列表处理：那会把下一次写入固化成“全部订阅消失”。
            // 保留坏文件以便排查，返回空并给出显式日志。
            com.android.purebilibili.core.util.Logger.w(
                "SubscriptionFeedStore",
                localizedString(R.string.w17_feed_parse_err_fmt, "订阅列表文件解析失败，暂按空列表处理: ${error.message}", error.message.orEmpty())
            )
            emptyList()
        }
    }

    private fun file(context: Context): AtomicFile =
        AtomicFile(File(context.filesDir, "plugin/subscription_feeds.json"))

    private fun categoriesFile(context: Context): AtomicFile =
        AtomicFile(File(context.filesDir, "plugin/subscription_categories.json"))
}

fun resolveOrderedSubscriptionCategories(
    feedGroups: Iterable<String>,
    savedCategories: List<String>,
): List<String> {
    val result = linkedSetOf<String>()
    savedCategories.forEach { raw ->
        val trimmed = raw.trim()
        if (trimmed.isNotEmpty()) result += trimmed
    }
    feedGroups.asSequence()
        .map { it.trim() }
        .filter { it.isNotEmpty() && it !in result }
        .distinct()
        .sorted()
        .forEach { result += it }
    return result.toList()
}

internal fun applyRenameSubscriptionCategory(
    feeds: List<SavedSubscriptionFeed>,
    categories: List<String>,
    oldName: String,
    newName: String,
): Triple<List<SavedSubscriptionFeed>, List<String>, RenameSubscriptionCategoryResult> {
    val normalizedOld = oldName.trim()
    val normalizedNew = newName.trim()
    val existedBefore = normalizedNew in categories || feeds.any { it.group.trim() == normalizedNew }
    var moved = 0
    val updatedFeeds = feeds.map { feed ->
        if (feed.group.trim() == normalizedOld) {
            moved += 1
            feed.copy(group = normalizedNew)
        } else {
            feed
        }
    }
    val updatedCategories = buildList {
        categories.forEach { category ->
            when (category) {
                normalizedOld -> if (!existedBefore && normalizedNew !in this) add(normalizedNew)
                else -> if (category !in this) add(category)
            }
        }
        if (normalizedNew !in this) add(normalizedNew)
    }
    return Triple(
        updatedFeeds,
        updatedCategories,
        RenameSubscriptionCategoryResult(
            targetName = normalizedNew,
            merged = existedBefore,
            movedFeedCount = moved,
        ),
    )
}

internal fun applyDeleteSubscriptionCategory(
    feeds: List<SavedSubscriptionFeed>,
    categories: List<String>,
    name: String,
): Triple<List<SavedSubscriptionFeed>, List<String>, DeletedSubscriptionCategorySnapshot> {
    val normalized = name.trim()
    val previousIndex = categories.indexOf(normalized).coerceAtLeast(0)
    val affectedIds = linkedSetOf<String>()
    val updatedFeeds = feeds.map { feed ->
        if (feed.group.trim() == normalized) {
            affectedIds += feed.id
            feed.copy(group = "")
        } else {
            feed
        }
    }
    val updatedCategories = categories.filterNot { it == normalized }
    return Triple(
        updatedFeeds,
        updatedCategories,
        DeletedSubscriptionCategorySnapshot(
            name = normalized,
            previousIndex = previousIndex,
            affectedFeedIds = affectedIds,
        ),
    )
}

internal fun applyRestoreDeletedCategory(
    feeds: List<SavedSubscriptionFeed>,
    categories: List<String>,
    snapshot: DeletedSubscriptionCategorySnapshot,
): Pair<List<SavedSubscriptionFeed>, List<String>> {
    val normalized = snapshot.name.trim()
    val updatedFeeds = feeds.map { feed ->
        if (feed.id in snapshot.affectedFeedIds) feed.copy(group = normalized) else feed
    }
    val mutableCategories = categories.filterNot { it == normalized }.toMutableList()
    val insertAt = snapshot.previousIndex.coerceIn(0, mutableCategories.size)
    mutableCategories.add(insertAt, normalized)
    return updatedFeeds to mutableCategories
}

internal fun applyMoveSubscriptionCategory(
    categories: List<String>,
    name: String,
    direction: Int,
): List<String> {
    val index = categories.indexOf(name)
    if (index < 0) return categories
    val targetIndex = (index + if (direction < 0) -1 else 1).coerceIn(0, categories.lastIndex)
    if (targetIndex == index) return categories
    val mutable = categories.toMutableList()
    val item = mutable.removeAt(index)
    mutable.add(targetIndex, item)
    return mutable
}

internal fun applySetCategoryFeeds(
    feeds: List<SavedSubscriptionFeed>,
    category: String,
    selectedFeedIds: Set<String>,
): List<SavedSubscriptionFeed> {
    val normalized = category.trim()
    return feeds.map { feed ->
        val shouldBelong = feed.id in selectedFeedIds
        val currentlyBelongs = feed.group.trim() == normalized
        when {
            shouldBelong && !currentlyBelongs -> feed.copy(group = normalized)
            !shouldBelong && currentlyBelongs -> feed.copy(group = "")
            else -> feed
        }
    }
}

internal fun applyGroupEnabled(
    feeds: List<SavedSubscriptionFeed>,
    group: String,
    enabled: Boolean,
): List<SavedSubscriptionFeed> {
    val normalized = group.trim()
    return feeds.map { feed ->
        if (feed.group.trim() == normalized && feed.enabled != enabled) feed.copy(enabled = enabled)
        else feed
    }
}

internal fun applyBatchEnabled(
    feeds: List<SavedSubscriptionFeed>,
    ids: Set<String>,
    enabled: Boolean,
): List<SavedSubscriptionFeed> {
    return feeds.map { feed ->
        if (feed.id in ids && feed.enabled != enabled) feed.copy(enabled = enabled)
        else feed
    }
}

internal fun applyBatchGroup(
    feeds: List<SavedSubscriptionFeed>,
    ids: Set<String>,
    group: String,
): List<SavedSubscriptionFeed> {
    val normalized = group.trim()
    return feeds.map { feed ->
        if (feed.id in ids && feed.group != normalized) feed.copy(group = normalized)
        else feed
    }
}
