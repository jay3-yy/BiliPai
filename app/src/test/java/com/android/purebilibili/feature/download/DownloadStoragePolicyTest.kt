package com.android.purebilibili.feature.download

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DownloadStoragePolicyTest {

    @Test
    fun legacyCustomPath_outsideAppScopedRoot_shouldBeRejected() {
        val sanitized = sanitizeLegacyCustomPath(
            customPath = "/storage/emulated/0/Download/BiliPai",
            appScopedRoot = "/storage/emulated/0/Android/data/com.android.purebilibili/files"
        )

        assertNull(sanitized)
    }

    @Test
    fun legacyCustomPath_insideAppScopedRoot_shouldBeKept() {
        val sanitized = sanitizeLegacyCustomPath(
            customPath = "/storage/emulated/0/Android/data/com.android.purebilibili/files/downloads",
            appScopedRoot = "/storage/emulated/0/Android/data/com.android.purebilibili/files"
        )

        assertEquals(
            "/storage/emulated/0/Android/data/com.android.purebilibili/files/downloads",
            sanitized
        )
    }

    @Test
    fun exportDisplayName_shouldSanitizeInvalidCharacters() {
        val displayName = buildSafeExportDisplayName(
            title = "A/B:C*D?E\"F<G>H|I",
            qualityDesc = "1080P",
            extension = "mp4"
        )

        assertEquals("A_B_C_D_E_F_G_H_I_1080P.mp4", displayName)
    }

    @Test
    fun resolveManagedDownloadDirectory_fallsBackToInternalFilesDirWhenExternalRootMissing() {
        val filesDir = File("/data/user/0/com.android.purebilibili.debug/files")

        val resolved = resolveManagedDownloadDirectory(
            filesDir = filesDir,
            externalFilesRoot = null,
            customPath = null
        )

        assertEquals(
            File(filesDir, "downloads").absolutePath,
            resolved.absolutePath
        )
    }

    @Test
    fun resolveManagedDownloadDirectory_rejectsLegacyCustomPathOutsideManagedRoot() {
        val filesDir = File("/data/user/0/com.android.purebilibili.debug/files")
        val externalRoot = File("/storage/emulated/0/Android/data/com.android.purebilibili.debug/files")

        val resolved = resolveManagedDownloadDirectory(
            filesDir = filesDir,
            externalFilesRoot = externalRoot,
            customPath = "/storage/emulated/0/Download"
        )

        assertEquals(
            File(externalRoot, "downloads").absolutePath,
            resolved.absolutePath
        )
    }

    @Test
    fun resolveDisplayedDownloadLocation_prefersUserSelectedExportDirectory() {
        val displayed = resolveDisplayedDownloadLocation(
            defaultManagedPath = "/storage/emulated/0/Android/data/com.android.purebilibili.debug/files/downloads",
            customManagedPath = null,
            exportTreeUri = "content://com.android.externalstorage.documents/tree/primary%3ADownload%2FBiliPai"
        )

        assertEquals("/storage/emulated/0/Download/BiliPai", displayed)
    }

    @Test
    fun resolveDisplayedDownloadLocation_fallsBackToManagedDirectoryWhenExportDirectoryIsMissing() {
        val displayed = resolveDisplayedDownloadLocation(
            defaultManagedPath = "/storage/emulated/0/Android/data/com.android.purebilibili.debug/files/downloads",
            customManagedPath = "/storage/emulated/0/Android/data/com.android.purebilibili.debug/files/custom-downloads",
            exportTreeUri = null
        )

        assertEquals(
            "/storage/emulated/0/Android/data/com.android.purebilibili.debug/files/custom-downloads",
            displayed
        )
    }

    @Test
    fun structuredExportPolicy_buildsGroupSubfolderEpisodeBaseAndSubtitleNames() {
        val task = DownloadTask(
            bvid = "BV1xx411c7mD",
            cid = 123L,
            title = "开篇导学",
            cover = "",
            ownerName = "Uploader/Name",
            ownerFace = "",
            duration = 0,
            quality = 80,
            qualityDesc = "1080P",
            videoUrl = "https://example.com/v.m4s",
            audioUrl = "https://example.com/a.m4s",
            groupKey = "season:99",
            groupTitle = "高数强化/合集",
            episodeLabel = "P1"
        )

        assertEquals("Uploader_Name", resolveExportAuthorFolderName(task))
        assertEquals("高数强化_合集", resolveExportSubfolderName(task))
        val baseName = buildStructuredExportBaseName(task)
        assertEquals("P1_开篇导学_Uploader_Name_1080P", baseName)
        assertEquals(
            "P1_开篇导学_Uploader_Name_1080P.srt",
            buildSafeSubtitleExportDisplayName(baseName, languageCode = "ai-zh", isOnlySubtitle = true)
        )
        assertEquals(
            "P1_开篇导学_Uploader_Name_1080P.en.srt",
            buildSafeSubtitleExportDisplayName(baseName, languageCode = "en", isOnlySubtitle = false)
        )
    }
}
