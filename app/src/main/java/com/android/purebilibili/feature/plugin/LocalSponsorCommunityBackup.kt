package com.android.purebilibili.feature.plugin

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import android.system.Os
import com.android.purebilibili.data.model.response.SponsorActionType
import com.android.purebilibili.data.model.response.SponsorCategory
import com.android.purebilibili.data.model.response.SponsorSegment
import com.android.purebilibili.data.model.response.SponsorSegmentSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedReader
import java.io.File
import java.io.InputStream
import java.io.PushbackReader
import java.util.zip.ZipInputStream
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

private val BILIBILI_VIDEO_ID = Regex("BV[0-9A-Za-z]{10}")
private val COPY_SPONSOR_TIMES = Regex(
    """^COPY (?:public\.)?"?sponsorTimes"? \((.+)\) FROM stdin;$""",
    RegexOption.IGNORE_CASE,
)
private const val TABLE = "sponsorTimes"

internal object LocalSponsorCommunityBackup {
    private val imports = Mutex()
    private val databaseAccess = Mutex()

    private fun databaseFile(context: Context) = File(context.filesDir, "sponsor_block_community.db")

    suspend fun count(context: Context): Long = withContext(Dispatchers.IO) {
        readDatabase(context) { db ->
            db.rawQuery("SELECT COUNT(*) FROM segments", null).use { cursor ->
                cursor.moveToFirst()
                cursor.getLong(0)
            }
        } ?: 0L
    }

    suspend fun remove(context: Context) = imports.withLock {
        withContext(Dispatchers.IO) {
            databaseAccess.withLock {
                val file = databaseFile(context)
                if (file.exists()) {
                    check(file.delete()) { localizedString(R.string.w15_sb_backup_del_err, localizedString(R.string.w15_sb_backup_del_err, "无法移除空降助手备份")) }
                    LocalSponsorStore.notifyLibraryChanged()
                }
            }
        }
    }

    suspend fun query(context: Context, bvid: String, cid: Long, includeUnscoped: Boolean): List<SponsorSegment> =
        withContext(Dispatchers.IO) {
            readDatabase(context) { db ->
                val cidCondition = if (includeUnscoped) "cid IN (?, 0)" else "cid = ? AND cid > 0"
                db.rawQuery(
                    "SELECT uuid, start, end, category, action, votes, locked FROM segments " +
                        "WHERE bvid = ? AND $cidCondition ORDER BY start",
                    arrayOf(bvid, cid.toString()),
                ).use { cursor ->
                    buildList {
                        while (cursor.moveToNext()) {
                            add(SponsorSegment(
                                UUID = cursor.getString(0),
                                segment = listOf(cursor.getFloat(1), cursor.getFloat(2)),
                                category = cursor.getString(3),
                                actionType = cursor.getString(4),
                                votes = cursor.getInt(5),
                                locked = cursor.getInt(6),
                                source = SponsorSegmentSource.LOCAL_COMMUNITY_BACKUP,
                            ))
                        }
                    }
                }
            }.orEmpty()
        }

    suspend fun hasSponsorBadge(
        context: Context,
        bvid: String,
        suppressed: List<SuppressedSponsorSegment>,
    ): Boolean = withContext(Dispatchers.IO) {
        readDatabase(context) { db ->
            db.rawQuery(
                "SELECT cid, uuid, start, end FROM segments WHERE bvid = ? AND category = ?",
                arrayOf(bvid, SponsorCategory.SPONSOR),
            ).use { cursor ->
                while (cursor.moveToNext()) {
                    val segment = SponsorSegment(
                        segment = listOf(cursor.getFloat(2), cursor.getFloat(3)),
                        UUID = cursor.getString(1),
                        category = SponsorCategory.SPONSOR,
                    )
                    if (!isSponsorSegmentSuppressed(suppressed, bvid, cursor.getLong(0), segment)) {
                        return@readDatabase true
                    }
                }
                false
            }
        } ?: false
    }

    private suspend fun <T> readDatabase(context: Context, block: (SQLiteDatabase) -> T): T? =
        databaseAccess.withLock {
            val file = databaseFile(context)
            if (!file.exists()) return@withLock null
            SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY or SQLiteDatabase.NO_LOCALIZED_COLLATORS)
                .use(block)
        }

    suspend fun importFromUri(context: Context, uri: Uri): Long = withContext(Dispatchers.IO) {
        val input = requireNotNull(context.contentResolver.openInputStream(uri)) { localizedString(R.string.w15_sb_backup_read_err, localizedString(R.string.w15_sb_backup_read_err, "无法读取备份文件")) }
        input.use { importDatabase(context, it) }
    }

    internal suspend fun importDatabase(context: Context, input: InputStream): Long = imports.withLock {
        withContext(Dispatchers.IO) { writeImportedDatabase(context, input) }
    }

    private suspend fun writeImportedDatabase(context: Context, input: InputStream): Long {
        val output = File.createTempFile("sponsor-import-", ".db", context.filesDir)
        try {
            val count = SQLiteDatabase.openDatabase(
                output.path, null, SQLiteDatabase.CREATE_IF_NECESSARY or SQLiteDatabase.NO_LOCALIZED_COLLATORS,
            ).use { db ->
                db.execSQL("CREATE TABLE segments (bvid TEXT, cid INTEGER, uuid TEXT PRIMARY KEY, start REAL, end REAL, " +
                    "category TEXT, action TEXT, votes INTEGER, locked INTEGER)")
                db.beginTransaction()
                try {
                    var imported = 0L
                    val jobContext = currentCoroutineContext()
                    db.compileStatement("INSERT OR IGNORE INTO segments VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)").use { insert ->
                        readBackup(context, input) { columns, value ->
                            jobContext.ensureActive()
                            val row = columns.parse(value) ?: return@readBackup
                            insert.bindString(1, row.bvid)
                            insert.bindLong(2, row.cid)
                            insert.bindString(3, row.uuid)
                            insert.bindDouble(4, row.start)
                            insert.bindDouble(5, row.end)
                            insert.bindString(6, row.category)
                            insert.bindString(7, row.action)
                            insert.bindLong(8, row.votes)
                            insert.bindLong(9, row.locked)
                            if (insert.executeInsert() != -1L) imported++
                        }
                    }
                    require(imported > 0L) { localizedString(R.string.w15_sb_backup_no_segs, localizedString(R.string.w15_sb_backup_no_segs, "备份中没有可用的 B 站空降片段")) }
                    db.execSQL("CREATE INDEX segments_video ON segments (bvid, cid, start)")
                    db.setTransactionSuccessful()
                    imported
                } finally {
                    db.endTransaction()
                }
            }
            databaseAccess.withLock {
                currentCoroutineContext().ensureActive()
                Os.rename(output.path, databaseFile(context).path)
                LocalSponsorStore.notifyLibraryChanged()
            }
            return count
        } finally {
            SQLiteDatabase.deleteDatabase(output)
        }
    }

    private suspend fun readBackup(
        context: Context,
        input: InputStream,
        consume: (BackupColumns, (Int) -> String?) -> Unit,
    ) {
        val buffered = input.buffered()
        val header = buffered.peekHeader()
        if (header.startsWith("PK\u0003\u0004")) {
            ZipInputStream(buffered).use { archive ->
                var found = false
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val entry = archive.nextEntry ?: break
                    val name = entry.name.substringAfterLast('/').lowercase()
                    val stem = name.substringBeforeLast('.')
                    val isSegmentTable = stem == "database" || stem == "sponsortimes" ||
                        (stem.startsWith("sponsortimes_") && stem.substringAfter('_').toLongOrNull() != null)
                    if (!entry.isDirectory && isSegmentTable &&
                        name.substringAfterLast('.') in setOf("db", "sqlite", "sqlite3", "csv", "sql", "dump")
                    ) {
                        readTable(context, BufferedInputStream(archive), consume)
                        found = true
                        break
                    }
                }
                require(found) { localizedString(R.string.w15_sb_zip_no_table, localizedString(R.string.w15_sb_zip_no_table, "ZIP 中没有找到 sponsorTimes 片段表")) }
            }
        } else {
            readTable(context, buffered, consume)
        }
    }

    private suspend fun readTable(
        context: Context,
        stream: BufferedInputStream,
        consume: (BackupColumns, (Int) -> String?) -> Unit,
    ) {
        val header = stream.peekHeader().trimStart('\uFEFF', ' ', '\r', '\n', '\t')
        when {
            header.startsWith("SQLite format 3\u0000") -> readSqlite(context, stream, consume)
            header.startsWith("PGDMP") -> error(localizedString(R.string.w15_sb_pgdmp_err, localizedString(R.string.w15_sb_pgdmp_err, "请使用 PostgreSQL 文本备份或 sponsorTimes CSV")))
            header.startsWith("--") || header.startsWith("COPY ", ignoreCase = true) ->
                readPostgres(stream.bufferedReader(), consume)
            else -> readCsv(PushbackReader(stream.bufferedReader()), consume)
        }
    }

    private fun BufferedInputStream.peekHeader(): String {
        mark(64)
        val bytes = ByteArray(64)
        var count = 0
        while (count < bytes.size) {
            val next = read(bytes, count, bytes.size - count)
            if (next < 0) break
            count += next
        }
        reset()
        return bytes.decodeToString(endIndex = count)
    }

    private suspend fun readSqlite(
        context: Context,
        input: InputStream,
        consume: (BackupColumns, (Int) -> String?) -> Unit,
    ) {
        val file = File.createTempFile("sponsor-source-", ".db", context.cacheDir)
        try {
            val jobContext = currentCoroutineContext()
            file.outputStream().buffered().use { output ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    jobContext.ensureActive()
                    val count = input.read(buffer)
                    if (count < 0) break
                    output.write(buffer, 0, count)
                }
            }
            SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY or SQLiteDatabase.NO_LOCALIZED_COLLATORS)
                .use { source ->
                    source.rawQuery(
                        "SELECT 1 FROM sqlite_master WHERE type = 'table' AND name = ? COLLATE NOCASE",
                        arrayOf(TABLE),
                    ).use { cursor ->
                        require(cursor.moveToFirst()) { localizedString(R.string.w15_sb_sqlite_no_table, localizedString(R.string.w15_sb_sqlite_no_table, "SQLite 备份中没有 sponsorTimes 片段表")) }
                    }
                    source.rawQuery("SELECT * FROM $TABLE", null).use { cursor ->
                        val columns = BackupColumns(cursor.columnNames.toList())
                        while (cursor.moveToNext()) consume(columns, cursor::getString)
                    }
                }
        } finally {
            SQLiteDatabase.deleteDatabase(file)
        }
    }

    private fun readPostgres(reader: BufferedReader, consume: (BackupColumns, (Int) -> String?) -> Unit) {
        val header = reader.lineSequence().firstNotNullOfOrNull { COPY_SPONSOR_TIMES.matchEntire(it) }
        requireNotNull(header) { localizedString(R.string.w15_sb_sql_no_copy, localizedString(R.string.w15_sb_sql_no_copy, "SQL 备份中没有 sponsorTimes 的 COPY 数据")) }
        val columns = BackupColumns(header.groupValues[1].split(',').map { it.trim().trim('"') })
        while (true) {
            val line = reader.readLine()
            require(line != null) { localizedString(R.string.w15_sb_sql_incomplete, localizedString(R.string.w15_sb_sql_incomplete, "SQL 备份中的 sponsorTimes 数据不完整")) }
            if (line == "\\.") return
            val row = line.split('\t')
            consume(columns) { row.getOrNull(it)?.takeUnless { value -> value == "\\N" } }
        }
    }

    private fun readCsv(reader: PushbackReader, consume: (BackupColumns, (Int) -> String?) -> Unit) {
        val names = requireNotNull(reader.readCsvRow()) { localizedString(R.string.w15_sb_backup_empty, localizedString(R.string.w15_sb_backup_empty, "备份文件为空")) }
        val columns = BackupColumns(names)
        while (true) {
            val row = reader.readCsvRow() ?: return
            require(row.size == names.size) { localizedString(R.string.w15_sb_csv_cols_mismatch, localizedString(R.string.w15_sb_csv_cols_mismatch, "CSV 备份中的片段字段数量不一致")) }
            consume(columns, row::getOrNull)
        }
    }

    private fun PushbackReader.readCsvRow(): List<String>? {
        val fields = ArrayList<String>()
        val field = StringBuilder()
        var quoted = false
        while (true) {
            val char = read()
            when {
                char == -1 -> {
                    require(!quoted) { localizedString(R.string.w15_sb_csv_unclosed_quote, localizedString(R.string.w15_sb_csv_unclosed_quote, "CSV 备份中的引号未闭合")) }
                    return if (fields.isEmpty() && field.isEmpty()) null else fields + field.toString()
                }
                char == '"'.code -> {
                    if (quoted) {
                        val next = read()
                        if (next == '"'.code) field.append('"') else {
                            quoted = false
                            if (next != -1) unread(next)
                        }
                    } else quoted = true
                }
                quoted -> field.append(char.toChar())
                char == ','.code -> {
                    fields.add(field.toString())
                    field.clear()
                }
                char == '\n'.code -> return fields + field.toString()
                char != '\r'.code && char != 0xFEFF -> field.append(char.toChar())
            }
        }
    }

    private class BackupColumns(names: List<String>) {
        private val bvid = names.indexOfField("videoID")
        private val uuid = names.indexOfField("UUID")
        private val start = names.indexOfField("startTime")
        private val end = names.indexOfField("endTime")
        private val category = names.indexOfField("category")
        private val cid = names.indexOfField("cid")
        private val action = names.indexOfField("actionType")
        private val votes = names.indexOfField("votes")
        private val locked = names.indexOfField("locked")
        private val hidden = names.indexOfField("hidden")
        private val shadowHidden = names.indexOfField("shadowHidden")

        init {
            require(listOf(bvid, uuid, start, end, category).all { it >= 0 }) { localizedString(R.string.w15_sb_missing_cols, localizedString(R.string.w15_sb_missing_cols, "文件缺少 sponsorTimes 片段字段")) }
        }

        fun parse(value: (Int) -> String?): BackupSegment? {
            fun get(index: Int): String? = if (index >= 0) value(index)?.trim()?.takeIf { it.isNotEmpty() } else null
            val video = get(bvid)?.takeIf(BILIBILI_VIDEO_ID::matches) ?: return null
            val id = get(uuid) ?: return null
            val part = get(cid)?.let { it.toLongOrNull()?.takeIf { number -> number >= 0L } ?: return null } ?: 0L
            val from = get(start)?.toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0.0 } ?: return null
            val to = get(end)?.toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0.0 } ?: return null
            val type = get(category)?.takeIf { it in SponsorCategory.ALL_CATEGORIES } ?: return null
            val operation = get(action) ?: when (type) {
                SponsorCategory.EXCLUSIVE_ACCESS -> SponsorActionType.FULL
                SponsorCategory.POI_HIGHLIGHT -> SponsorActionType.POI
                else -> SponsorActionType.SKIP
            }
            val score = get(votes)?.toLongOrNull() ?: 0L
            if (score < -1L || get(hidden).isHidden() || get(shadowHidden).isHidden()) return null
            if (operation !in sponsorBlockAllowedActionTypes(type)) return null
            val resolvedEnd = when (operation) {
                SponsorActionType.FULL -> if (from == 0.0 && to == 0.0) 0.0 else return null
                SponsorActionType.POI -> if (to == from) from + 1.0 else to
                else -> to
            }
            if (operation != SponsorActionType.FULL && resolvedEnd <= from) return null
            return BackupSegment(video, part, id, from, resolvedEnd, type, operation, score, get(locked)?.toLongOrNull() ?: 0L)
        }

        private fun List<String>.indexOfField(name: String): Int = indexOfFirst { it.trim().equals(name, ignoreCase = true) }

        private fun String?.isHidden(): Boolean = when (this) {
            null, "0", "f", "false" -> false
            else -> true
        }
    }

    private data class BackupSegment(
        val bvid: String, val cid: Long, val uuid: String, val start: Double, val end: Double,
        val category: String, val action: String, val votes: Long, val locked: Long,
    )
}
