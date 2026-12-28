package com.android.purebilibili.core.store

import android.content.Context
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.Json

@Entity(tableName = "playlists")
internal data class PlaylistRecord(
    @PrimaryKey val id: String,
    val name: String,
    val coverUrl: String,
    val source: String,
    val createdAtMs: Long,
    val position: Long,
)

@Entity(
    tableName = "playlist_tracks", primaryKeys = ["playlistId", "position"],
    foreignKeys = [ForeignKey(entity = PlaylistRecord::class, parentColumns = ["id"],
        childColumns = ["playlistId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("playlistId")],
)
internal data class PlaylistTrackRecord(
    val playlistId: String,
    val position: Int,
    @Embedded val item: LocalPlaylistItem,
)

internal data class PlaylistWithTracks(
    @Embedded val playlist: PlaylistRecord,
    @Relation(parentColumn = "id", entityColumn = "playlistId") val tracks: List<PlaylistTrackRecord>,
) {
    fun toPlaylist() = LocalPlaylist(playlist.id, playlist.name, playlist.coverUrl, playlist.source,
        playlist.createdAtMs, tracks.sortedBy { it.position }.map { it.item })
}

@Entity(tableName = "audio_history")
internal data class AudioHistoryRecord(
    @PrimaryKey val id: String,
    @Embedded val entry: PlayHistoryEntry,
    val position: Long,
)

@Entity(
    tableName = "local_audio_tracks",
    indices = [
        Index("artist"),
        Index("album"),
        Index("folderName"),
        Index("sourceType"),
        Index("sourceTreeUri"),
        Index("dateModifiedSec"),
    ],
)
internal data class LocalAudioTrackRecord(
    @PrimaryKey val id: String,
    val contentUri: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val coverUri: String,
    val lyricsUri: String,
    val folderCoverUri: String,
    val folderPath: String,
    val folderName: String,
    val fileName: String,
    val mimeType: String,
    val formatLabel: String,
    val sizeBytes: Long,
    val dateModifiedSec: Long,
    val sourceType: String,
    val sourceTreeUri: String,
    val filePath: String,
) {
    fun toModel(): LocalAudioTrack = LocalAudioTrack(
        id = id,
        contentUri = contentUri,
        title = title,
        artist = artist,
        album = album,
        durationMs = durationMs,
        coverUri = coverUri,
        lyricsUri = lyricsUri,
        folderCoverUri = folderCoverUri,
        folderPath = folderPath,
        folderName = folderName,
        fileName = fileName,
        mimeType = mimeType,
        formatLabel = formatLabel,
        sizeBytes = sizeBytes,
        dateModifiedSec = dateModifiedSec,
        sourceType = runCatching { LocalAudioSourceType.valueOf(sourceType) }
            .getOrDefault(LocalAudioSourceType.MEDIA_STORE),
        sourceTreeUri = sourceTreeUri,
        filePath = filePath,
    )

    companion object {
        fun fromModel(track: LocalAudioTrack): LocalAudioTrackRecord = LocalAudioTrackRecord(
            id = track.id,
            contentUri = track.contentUri,
            title = track.title,
            artist = track.artist,
            album = track.album,
            durationMs = track.durationMs,
            coverUri = track.coverUri,
            lyricsUri = track.lyricsUri,
            folderCoverUri = track.folderCoverUri,
            folderPath = track.folderPath,
            folderName = track.folderName,
            fileName = track.fileName,
            mimeType = track.mimeType,
            formatLabel = track.formatLabel,
            sizeBytes = track.sizeBytes,
            dateModifiedSec = track.dateModifiedSec,
            sourceType = track.sourceType.name,
            sourceTreeUri = track.sourceTreeUri,
            filePath = track.filePath,
        )
    }
}

@Entity(tableName = "local_audio_folders")
internal data class LocalAudioFolderRecord(
    @PrimaryKey val treeUri: String,
    val displayName: String,
    val trackCount: Int,
    val lastScannedAtMs: Long,
    val sourceType: String,
) {
    fun toModel(): LocalAudioFolder = LocalAudioFolder(
        treeUri = treeUri,
        displayName = displayName,
        trackCount = trackCount,
        lastScannedAtMs = lastScannedAtMs,
        sourceType = runCatching { LocalAudioSourceType.valueOf(sourceType) }
            .getOrDefault(LocalAudioSourceType.SAF_FOLDER),
    )

    companion object {
        fun fromModel(folder: LocalAudioFolder): LocalAudioFolderRecord = LocalAudioFolderRecord(
            treeUri = folder.treeUri,
            displayName = folder.displayName,
            trackCount = folder.trackCount,
            lastScannedAtMs = folder.lastScannedAtMs,
            sourceType = folder.sourceType.name,
        )
    }
}

@Entity(tableName = "library_migrations")
internal data class LibraryMigration(@PrimaryKey val name: String)

@Dao
internal abstract class AudioLibraryDao {
    @Transaction @Query("SELECT * FROM playlists ORDER BY position DESC")
    abstract fun playlists(): Flow<List<PlaylistWithTracks>>
    @Query("SELECT COALESCE(MAX(position), 0) + 1 FROM playlists")
    abstract suspend fun nextPlaylistPosition(): Long
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun putPlaylist(row: PlaylistRecord)
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun putTracks(rows: List<PlaylistTrackRecord>)
    @Query("DELETE FROM playlist_tracks WHERE playlistId = :id")
    abstract suspend fun clearTracks(id: String)
    @Query("DELETE FROM playlists WHERE id = :id")
    abstract suspend fun deletePlaylist(id: String)
    @Query("UPDATE playlists SET name = :name WHERE id = :id")
    abstract suspend fun renamePlaylist(id: String, name: String)
    @Query("UPDATE playlists SET coverUrl = :coverUrl WHERE id = :id AND (coverUrl = '' OR coverUrl IS NULL)")
    abstract suspend fun updatePlaylistCoverIfBlank(id: String, coverUrl: String)
    @Query("SELECT EXISTS(SELECT 1 FROM playlists WHERE id = :id)")
    abstract suspend fun hasPlaylist(id: String): Boolean
    @Query("SELECT * FROM playlist_tracks WHERE playlistId = :id ORDER BY position")
    abstract suspend fun tracks(id: String): List<PlaylistTrackRecord>
    @Query("SELECT * FROM audio_history ORDER BY position DESC LIMIT :limit")
    abstract fun recent(limit: Int): Flow<List<AudioHistoryRecord>>
    @Query("SELECT * FROM audio_history WHERE id LIKE :accountPrefix || '%' ORDER BY position DESC LIMIT :limit")
    abstract fun recentForAccount(accountPrefix: String, limit: Int): Flow<List<AudioHistoryRecord>>
    @Query("SELECT * FROM audio_history WHERE id = :id")
    abstract suspend fun history(id: String): AudioHistoryRecord?
    @Query("SELECT COALESCE(MAX(position), 0) + 1 FROM audio_history")
    abstract suspend fun nextHistoryPosition(): Long
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun putHistory(row: AudioHistoryRecord)
    @Query("DELETE FROM audio_history WHERE id NOT IN (SELECT id FROM audio_history ORDER BY position DESC LIMIT 300)")
    abstract suspend fun trimHistory()
    @Query("DELETE FROM audio_history WHERE id LIKE :accountPrefix || '%' AND id NOT IN (SELECT id FROM audio_history WHERE id LIKE :accountPrefix || '%' ORDER BY position DESC LIMIT 300)")
    abstract suspend fun trimAccountHistory(accountPrefix: String)
    @Query("SELECT EXISTS(SELECT 1 FROM library_migrations WHERE name = :name)")
    abstract suspend fun migrated(name: String): Boolean
    @Insert abstract suspend fun markMigrated(row: LibraryMigration)

    // ---- Local Audio Tracks & Folders ----
    @Query("SELECT * FROM local_audio_tracks ORDER BY title COLLATE NOCASE ASC")
    abstract fun observeLocalTracks(): Flow<List<LocalAudioTrackRecord>>

    @Query("SELECT * FROM local_audio_tracks ORDER BY title COLLATE NOCASE ASC")
    abstract suspend fun getAllLocalTracks(): List<LocalAudioTrackRecord>

    @Query("SELECT * FROM local_audio_tracks WHERE id = :id LIMIT 1")
    abstract suspend fun getLocalTrackById(id: String): LocalAudioTrackRecord?

    @Query("SELECT * FROM local_audio_tracks WHERE sourceType = :sourceType")
    abstract suspend fun getLocalTracksBySource(sourceType: String): List<LocalAudioTrackRecord>

    @Query("SELECT * FROM local_audio_tracks WHERE sourceTreeUri = :treeUri")
    abstract suspend fun getLocalTracksByTree(treeUri: String): List<LocalAudioTrackRecord>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun upsertLocalTracks(rows: List<LocalAudioTrackRecord>)

    @Query("DELETE FROM local_audio_tracks WHERE sourceType = :sourceType")
    abstract suspend fun deleteLocalTracksBySource(sourceType: String)

    @Query("DELETE FROM local_audio_tracks WHERE sourceTreeUri = :treeUri")
    abstract suspend fun deleteLocalTracksByTree(treeUri: String)

    @Query("DELETE FROM local_audio_tracks")
    abstract suspend fun clearLocalTracks()

    @Query("SELECT * FROM local_audio_folders ORDER BY lastScannedAtMs DESC")
    abstract fun observeLocalFolders(): Flow<List<LocalAudioFolderRecord>>

    @Query("SELECT * FROM local_audio_folders ORDER BY lastScannedAtMs DESC")
    abstract suspend fun getAllLocalFolders(): List<LocalAudioFolderRecord>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun upsertLocalFolder(row: LocalAudioFolderRecord)

    @Query("DELETE FROM local_audio_folders WHERE treeUri = :treeUri")
    abstract suspend fun deleteLocalFolder(treeUri: String)

    @Query("DELETE FROM local_audio_folders")
    abstract suspend fun clearLocalFolders()

    @Transaction
    open suspend fun replaceLocalTracksForSource(
        sourceType: String,
        rows: List<LocalAudioTrackRecord>,
    ) {
        deleteLocalTracksBySource(sourceType)
        if (rows.isNotEmpty()) {
            upsertLocalTracks(rows)
        }
    }

    @Transaction
    open suspend fun replaceLocalTracksForTree(
        folder: LocalAudioFolderRecord,
        rows: List<LocalAudioTrackRecord>,
    ) {
        deleteLocalTracksByTree(folder.treeUri)
        if (rows.isNotEmpty()) {
            upsertLocalTracks(rows)
        }
        upsertLocalFolder(folder)
    }

    @Transaction
    open suspend fun removeLocalFolderAndTracks(treeUri: String) {
        deleteLocalTracksByTree(treeUri)
        deleteLocalFolder(treeUri)
    }

    @Transaction
    open suspend fun savePlaylist(playlist: LocalPlaylist) {
        putPlaylist(PlaylistRecord(playlist.id, playlist.name, playlist.coverUrl, playlist.source,
            playlist.createdAtMs, nextPlaylistPosition()))
        clearTracks(playlist.id)
        putTracks(playlist.items.mapIndexed { index, item -> PlaylistTrackRecord(playlist.id, index, item) })
    }

    @Transaction
    open suspend fun addTracks(id: String, items: List<LocalPlaylistItem>) {
        if (!hasPlaylist(id)) return
        val previous = tracks(id)
        val known = previous.mapTo(hashSetOf()) { it.item.bvid }
        val added = items.filter { known.add(it.bvid) }
        if (added.isEmpty()) return
        val firstPosition = (previous.maxOfOrNull { it.position } ?: -1) + 1
        putTracks(added.mapIndexed { index, item -> PlaylistTrackRecord(id, firstPosition + index, item) })
        added.firstOrNull { it.cover.isNotBlank() }?.let { first ->
            updatePlaylistCoverIfBlank(id, first.cover)
        }
    }

    @Transaction
    open suspend fun removeTrack(id: String, bvid: String) {
        if (!hasPlaylist(id)) return
        val remaining = tracks(id).filterNot { it.item.bvid == bvid }
        clearTracks(id)
        if (remaining.isNotEmpty()) {
            putTracks(remaining.mapIndexed { index, record ->
                PlaylistTrackRecord(id, index, record.item)
            })
        }
    }

    @Transaction
    open suspend fun record(entry: PlayHistoryEntry, accountMid: Long = 0L) {
        val prefix = "$accountMid:"
        val rowId = "$prefix${entry.bvid}"
        val old = history(rowId)?.entry ?: if (accountMid == 0L) history(entry.bvid)?.entry else null
        val next = if (old == null) entry else entry.copy(
            title = entry.title.ifBlank { old.title }, cover = entry.cover.ifBlank { old.cover },
            owner = entry.owner.ifBlank { old.owner }, playCount = old.playCount + 1,
        )
        putHistory(AudioHistoryRecord(rowId, next, nextHistoryPosition()))
        trimAccountHistory(prefix)
    }
}

@Database(
    entities = [
        PlaylistRecord::class,
        PlaylistTrackRecord::class,
        AudioHistoryRecord::class,
        LocalAudioTrackRecord::class,
        LocalAudioFolderRecord::class,
        LibraryMigration::class,
    ],
    version = 2,
    exportSchema = false,
)
internal abstract class AudioLibraryDatabase : RoomDatabase() {
    abstract fun library(): AudioLibraryDao

    companion object {
        @Volatile private var instance: AudioLibraryDatabase? = null
        private val json = Json { ignoreUnknownKeys = true }

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE playlist_tracks ADD COLUMN localAudioUri TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    "ALTER TABLE playlist_tracks ADD COLUMN localAlbum TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS local_audio_tracks (
                        id TEXT NOT NULL PRIMARY KEY,
                        contentUri TEXT NOT NULL,
                        title TEXT NOT NULL,
                        artist TEXT NOT NULL,
                        album TEXT NOT NULL,
                        durationMs INTEGER NOT NULL,
                        coverUri TEXT NOT NULL,
                        lyricsUri TEXT NOT NULL,
                        folderCoverUri TEXT NOT NULL,
                        folderPath TEXT NOT NULL,
                        folderName TEXT NOT NULL,
                        fileName TEXT NOT NULL,
                        mimeType TEXT NOT NULL,
                        formatLabel TEXT NOT NULL,
                        sizeBytes INTEGER NOT NULL,
                        dateModifiedSec INTEGER NOT NULL,
                        sourceType TEXT NOT NULL,
                        sourceTreeUri TEXT NOT NULL,
                        filePath TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_local_audio_tracks_artist ON local_audio_tracks(artist)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_local_audio_tracks_album ON local_audio_tracks(album)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_local_audio_tracks_folderName ON local_audio_tracks(folderName)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_local_audio_tracks_sourceType ON local_audio_tracks(sourceType)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_local_audio_tracks_sourceTreeUri ON local_audio_tracks(sourceTreeUri)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_local_audio_tracks_dateModifiedSec ON local_audio_tracks(dateModifiedSec)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS local_audio_folders (
                        treeUri TEXT NOT NULL PRIMARY KEY,
                        displayName TEXT NOT NULL,
                        trackCount INTEGER NOT NULL,
                        lastScannedAtMs INTEGER NOT NULL,
                        sourceType TEXT NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        fun get(context: Context): AudioLibraryDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                AudioLibraryDatabase::class.java,
                "audio_library.db",
            )
                .addMigrations(MIGRATION_1_2)
                .build()
                .also { instance = it }
        }

        private inline fun <reified T> decodeLegacy(raw: String?): List<T> {
            if (raw.isNullOrBlank()) return emptyList()
            return try { json.decodeFromString<List<T>>(raw) }
            catch (failure: IllegalArgumentException) {
                com.android.purebilibili.core.util.Logger.w("AudioLibrary", "旧媒体列表无法解析，保留原始偏好数据", failure)
                emptyList()
            }
        }

        internal suspend fun importLegacy(
            db: AudioLibraryDatabase,
            playlists: List<LocalPlaylist>,
            history: List<PlayHistoryEntry>,
        ) {
            val dao = db.library()
            db.withTransaction {
                if (!dao.migrated("preferences_v1")) {
                    playlists.asReversed().forEach { dao.savePlaylist(it) }
                    history.take(300).asReversed().forEach {
                        dao.putHistory(AudioHistoryRecord(it.bvid, it, dao.nextHistoryPosition()))
                    }
                    dao.markMigrated(LibraryMigration("preferences_v1"))
                }
            }
        }

        /** Marker and imported rows commit together; interruption never imports a partial library. */
        suspend fun ready(context: Context): AudioLibraryDatabase {
            val db = get(context)
            val dao = db.library()
            if (dao.migrated("preferences_v1")) return db
            val prefs = context.settingsDataStore.data.first()
            val playlists = decodeLegacy<LocalPlaylist>(prefs[stringPreferencesKey("local_playlists_v1")])
            val history = decodeLegacy<PlayHistoryEntry>(prefs[stringPreferencesKey("audio_play_history_v1")])
            importLegacy(db, playlists, history)
            // Keep the old keys intact for recovery; Room is the source for all later operations.
            return db
        }
    }
}
