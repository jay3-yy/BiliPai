package com.android.purebilibili.feature.settings

import com.android.purebilibili.core.store.SettingsManager
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FeedSettingsSelectionPolicyTest {

    @Test
    fun `resolveFeedApiSegmentOptions should preserve enum order and labels`() {
        val options = resolveFeedApiSegmentOptions()

        assertEquals(SettingsManager.FeedApiType.entries.size, options.size)
        assertEquals(SettingsManager.FeedApiType.WEB, options[0].value)
        assertEquals("网页端", options[0].label)
        assertEquals(SettingsManager.FeedApiType.MOBILE, options[1].value)
        assertEquals("手机端", options[1].label)
    }

    @Test
    fun `legacy feed api type migrates to ordered feed sources`() {
        assertEquals(
            listOf(SettingsManager.FeedSource.WEB),
            SettingsManager.decodeFeedSources(raw = null, legacyType = SettingsManager.FeedApiType.WEB),
        )
        assertEquals(
            listOf(SettingsManager.FeedSource.MOBILE),
            SettingsManager.decodeFeedSources(raw = null, legacyType = SettingsManager.FeedApiType.MOBILE),
        )
        assertEquals(
            listOf(SettingsManager.FeedSource.MOBILE, SettingsManager.FeedSource.WEB),
            SettingsManager.decodeFeedSources(raw = null, legacyType = SettingsManager.FeedApiType.MERGED),
        )
        assertEquals(
            listOf(SettingsManager.FeedSource.DESKTOP, SettingsManager.FeedSource.WEB),
            SettingsManager.decodeFeedSources(
                raw = "desktop,web,desktop,invalid",
                legacyType = SettingsManager.FeedApiType.MOBILE,
            ),
        )
    }

    @Test
    fun `feed source draft keeps at least one item and reorders within bounds`() {
        val single = listOf(SettingsManager.FeedSource.WEB)
        assertEquals(single, toggleFeedSourceInDraft(single, SettingsManager.FeedSource.WEB))

        val added = toggleFeedSourceInDraft(single, SettingsManager.FeedSource.DESKTOP)
        assertEquals(
            listOf(SettingsManager.FeedSource.WEB, SettingsManager.FeedSource.DESKTOP),
            added,
        )

        val moved = moveFeedSourceInDraft(added, index = 1, delta = -1)
        assertEquals(
            listOf(SettingsManager.FeedSource.DESKTOP, SettingsManager.FeedSource.WEB),
            moved,
        )
        assertEquals(moved, moveFeedSourceInDraft(moved, index = 0, delta = -1))

        val dialogItems = buildFeedSourceDialogItems(moved)
        assertEquals(listOf(1, 2, null), dialogItems.map { it.orderNumber })
        assertEquals(
            listOf(
                SettingsManager.FeedSource.DESKTOP,
                SettingsManager.FeedSource.WEB,
                SettingsManager.FeedSource.MOBILE,
            ),
            dialogItems.map { it.source },
        )
    }

    @Test
    fun `non glass Miuix settings use grouped cards while legacy paths remain flat`() {
        val source = locate("src/main/java/com/android/purebilibili/feature/settings/ui/SettingsPageScaffold.kt")
            .readText()

        assertTrue(source.contains("LocalAppPreferenceGroupPresentation provides if (nonGlassMiuix)"))
        assertTrue(source.contains("AppPreferenceGroupPresentation.CARD"))
        assertTrue(source.contains("AppPreferenceGroupPresentation.FLAT"))
    }

    private fun locate(path: String): File {
        return listOf(File(path), File("app/$path"))
            .firstOrNull { it.exists() }
            ?: error("Cannot locate $path from cwd")
    }
}
