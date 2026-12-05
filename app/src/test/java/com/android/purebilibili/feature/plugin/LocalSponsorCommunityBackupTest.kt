package com.android.purebilibili.feature.plugin

import android.app.Application
import android.database.sqlite.SQLiteDatabase
import com.android.purebilibili.data.model.response.SponsorActionType
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], manifest = Config.NONE, application = Application::class)
class LocalSponsorCommunityBackupTest {
    private val context get() = RuntimeEnvironment.getApplication()
    private val bvid = "BV1Z4k6zNEY1"

    @Test
    fun zippedCsvKeepsTheFullCorpusAndRespectsPartIdentity() = runTest {
        val csv = buildString {
            appendLine("videoID,cid,UUID,startTime,endTime,category,actionType,votes,hidden,shadowHidden,description")
            appendLine("$bvid,101,mute,205,231,sponsor,mute,4,0,0,\"含,逗号")
            appendLine("和换行\"")
            appendLine("$bvid,,legacy,14,37,sponsor,skip,4,0,0,")
            appendLine("$bvid,101,hidden,90,100,sponsor,skip,10,1,0,")
            appendLine("$bvid,101,downvoted,91,101,sponsor,skip,-2,0,0,")
            appendLine("$bvid,101,shadowed,92,102,sponsor,skip,10,0,1,")
            for (i in 1..2_001) {
                appendLine("BV1234567890,901,bulk-$i,30,40,sponsor,skip,1,0,0,")
            }
        }
        val zip = ByteArrayOutputStream().apply {
            ZipOutputStream(this).use { output ->
                output.putNextEntry(ZipEntry("database/privateDB.dump"))
                output.write("other table".toByteArray())
                output.closeEntry()
                output.putNextEntry(ZipEntry("database/sponsorTimes.csv"))
                output.write(csv.toByteArray())
                output.closeEntry()
            }
        }
        try {
            assertEquals(2_003L, LocalSponsorCommunityBackup.importDatabase(context, zip.toByteArray().inputStream()))
            assertEquals(2_003L, LocalSponsorCommunityBackup.count(context))
            val firstPart = LocalSponsorCommunityBackup.query(context, bvid, 101L, includeUnscoped = true)
            assertEquals(listOf("legacy", "mute"), firstPart.map { it.UUID })
            assertEquals(SponsorActionType.MUTE, firstPart.last().actionType)
            assertTrue(LocalSponsorCommunityBackup.query(context, bvid, 202L, includeUnscoped = false).isEmpty())
        } finally {
            LocalSponsorCommunityBackup.remove(context)
        }
    }

    @Test
    fun sqliteAndPostgresUsePlaybackRowsAndAnInvalidImportKeepsThePriorBackup() = runTest {
        val sqlite = File.createTempFile("sponsor-original-", ".db", context.cacheDir)
        try {
            SQLiteDatabase.openOrCreateDatabase(sqlite, null).use { db ->
                db.execSQL("CREATE TABLE sponsorTimes (videoID TEXT, UUID TEXT, startTime REAL, endTime REAL, category TEXT)")
                db.execSQL("INSERT INTO sponsorTimes VALUES (?, ?, ?, ?, ?)", arrayOf<Any>(bvid, "legacy", 15.5, 20.0, "sponsor"))
            }
            assertEquals(1L, sqlite.inputStream().use { LocalSponsorCommunityBackup.importDatabase(context, it) })
            val legacy = LocalSponsorCommunityBackup.query(context, bvid, 101L, includeUnscoped = true).single()
            assertEquals(15_500L, legacy.startTimeMs)
            assertEquals(SponsorActionType.SKIP, legacy.actionType)

            val dump = listOf(
                "-- PostgreSQL database dump",
                "COPY public.\"sponsorTimes\" (\"videoID\", \"cid\", \"UUID\", \"startTime\", \"endTime\", category) FROM stdin;",
                "$bvid\t101\tpg\t35\t40\tsponsor",
                "\\.",
            ).joinToString("\n")
            assertEquals(1L, LocalSponsorCommunityBackup.importDatabase(context, dump.byteInputStream()))
            assertFailsWith<IllegalArgumentException> {
                LocalSponsorCommunityBackup.importDatabase(context, "invalid,header".byteInputStream())
            }
            val kept = LocalSponsorCommunityBackup.query(context, bvid, 101L, includeUnscoped = false).single()
            assertEquals("pg", kept.UUID)
            assertEquals(35_000L, kept.startTimeMs)
        } finally {
            LocalSponsorCommunityBackup.remove(context)
            SQLiteDatabase.deleteDatabase(sqlite)
        }
    }
}
