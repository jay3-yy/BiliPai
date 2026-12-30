package com.android.purebilibili.feature.plugin

import android.app.Application
import com.android.purebilibili.core.plugin.SponsorSegmentDraft
import com.android.purebilibili.data.model.response.SponsorActionType
import com.android.purebilibili.data.model.response.SponsorCategory
import com.android.purebilibili.data.model.response.SponsorSegment
import com.android.purebilibili.data.model.response.SponsorSegmentSource
import com.android.purebilibili.data.repository.SponsorBlockRepository
import io.mockk.coEvery
import io.mockk.mockkObject
import io.mockk.unmockkObject
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], manifest = Config.NONE, application = Application::class)
class LocalSponsorStoreTest {
    private val context get() = RuntimeEnvironment.getApplication()
    private val mute = SponsorSegment(
        segment = listOf(12f, 28f),
        UUID = "chapter-mute",
        category = SponsorCategory.SPONSOR,
        actionType = SponsorActionType.MUTE,
        source = SponsorSegmentSource.LOCAL_CHAPTER,
    )

    @Test
    fun retryingTheSameBatchDoesNotDuplicateLocalDrafts() = runTest {
        LocalSponsorStore.clearAll(context)
        try {
            val drafts = listOf(
                SponsorSegmentDraft(2_000L, 5_000L, SponsorCategory.SPONSOR, SponsorActionType.SKIP),
                SponsorSegmentDraft(8_500L, 8_500L, SponsorCategory.POI_HIGHLIGHT, SponsorActionType.POI),
            )
            val first = LocalSponsorStore.saveManualSegments(context, "BV_batch", 1L, "", 0L, "", drafts)
            val retry = LocalSponsorStore.saveManualSegments(context, "BV_batch", 1L, "", 0L, "", drafts)
            assertEquals(first.map { it.id }, retry.map { it.id })
            val stored = LocalSponsorStore.queryLocalSegments(context, "BV_batch", 1L)
            assertEquals(setOf(2_000L to 5_000L, 8_500L to 8_500L), stored.map { it.startTimeMs to it.endTimeMs }.toSet())
            assertEquals(2, stored.size)
        } finally {
            LocalSponsorStore.clearAll(context)
        }
    }

    @Test
    fun repeatedConfirmationAndRecategorizationPreserveTheMuteAction() = runTest {
        LocalSponsorStore.clearAll(context)
        try {
            val first = LocalSponsorStore.confirmSegment(context, "BV_mute", 1L, segment = mute)
            val second = LocalSponsorStore.confirmSegment(context, "BV_mute", 1L, segment = mute)
            assertEquals(first.id, second.id)

            LocalSponsorStore.updateLocalSegmentCategory(
                context, "BV_mute", 1L, first.toSponsorSegment(), SponsorCategory.SELFPROMO,
            )
            val updated = LocalSponsorStore.queryLocalSegments(context, "BV_mute", 1L).single()
            assertEquals(SponsorCategory.SELFPROMO, updated.category)
            assertEquals(SponsorActionType.MUTE, updated.actionType)
        } finally {
            LocalSponsorStore.clearAll(context)
        }
    }

    @Test
    fun suppressionsSurviveExportAndImportOnAnEmptyLibrary() = runTest {
        LocalSponsorStore.clearAll(context)
        try {
            LocalSponsorStore.suppressOrDeleteSegment(context, "BV_backup", 10L, mute)
            val backup = LocalSponsorStore.exportJson(context)
            LocalSponsorStore.clearAll(context)
            assertEquals(listOf(mute), LocalSponsorStore.filterSuppressed(context, "BV_backup", 10L, listOf(mute)))

            assertEquals(1, LocalSponsorStore.importJson(context, backup).getOrThrow())
            assertTrue(LocalSponsorStore.filterSuppressed(context, "BV_backup", 10L, listOf(mute)).isEmpty())
            assertEquals(listOf(mute), LocalSponsorStore.filterSuppressed(context, "BV_backup", 20L, listOf(mute)))
        } finally {
            LocalSponsorStore.clearAll(context)
        }
    }

    @Test
    fun aRemoteCacheHitCannotOverrideLocalModeAndLocalBadgeFollowsEdits() = runTest {
        val bvid = "BV_badge_modes"
        val server = "https://badge.example/api"
        val remoteOnly = SponsorBlockFeedBadgeConfig(true, SponsorBlockDataSourceMode.REMOTE_ONLY, server)
        val localOnly = remoteOnly.copy(dataSourceMode = SponsorBlockDataSourceMode.LOCAL_ONLY)
        LocalSponsorStore.clearAll(context)
        mockkObject(SponsorBlockRepository)
        try {
            coEvery { SponsorBlockRepository.loadSegments(bvid, 0L, listOf(SponsorCategory.SPONSOR), server) } returns listOf(mute)
            assertEquals(SPONSOR_FEED_BADGE_LABEL, SponsorFeedBadgeStore.badgeLabel(context, bvid, remoteOnly))
            assertNull(SponsorFeedBadgeStore.badgeLabel(context, bvid, localOnly))

            val record = LocalSponsorStore.confirmSegment(context, bvid, 1L, segment = mute)
            assertEquals(SPONSOR_FEED_BADGE_LABEL, SponsorFeedBadgeStore.badgeLabel(context, bvid, localOnly))
            LocalSponsorStore.suppressOrDeleteSegment(context, bvid, 1L, record.toSponsorSegment())
            assertNull(SponsorFeedBadgeStore.badgeLabel(context, bvid, localOnly))
        } finally {
            unmockkObject(SponsorBlockRepository)
            LocalSponsorStore.clearAll(context)
        }
    }

    @Test
    fun upWhitelistTogglesAndSurvivesExportImport() = runTest {
        LocalSponsorStore.clearAll(context)
        try {
            assertEquals(false, LocalSponsorStore.isUpWhitelisted(context, 42L))
            assertTrue(LocalSponsorStore.toggleUpWhitelist(context, 42L, "测试UP"))
            assertTrue(LocalSponsorStore.isUpWhitelisted(context, 42L))

            val exported = LocalSponsorStore.exportJson(context)
            LocalSponsorStore.clearAll(context)
            assertEquals(false, LocalSponsorStore.isUpWhitelisted(context, 42L))

            assertEquals(1, LocalSponsorStore.importJson(context, exported).getOrThrow())
            assertTrue(LocalSponsorStore.isUpWhitelisted(context, 42L))

            assertEquals(false, LocalSponsorStore.toggleUpWhitelist(context, 42L, "测试UP"))
            assertEquals(false, LocalSponsorStore.isUpWhitelisted(context, 42L))
        } finally {
            LocalSponsorStore.clearAll(context)
        }
    }
}
