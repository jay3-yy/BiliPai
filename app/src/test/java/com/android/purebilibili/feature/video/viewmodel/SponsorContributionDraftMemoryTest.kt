package com.android.purebilibili.feature.video.viewmodel

import com.android.purebilibili.core.store.AccountSessionIdentity
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SponsorContributionDraftMemoryTest {

    private var now = 1_000L
    private val memory = SponsorContributionDraftMemory(
        ttlMillis = 5 * 60 * 1_000L,
        elapsedRealtime = { now },
    )

    private fun draft(start: String, end: String, id: Int = 0) =
        SponsorContributionDraftFields(id = id, start = start, end = end)

    private fun entry(start: String?, end: String?, id: Int = 0) =
        SponsorContributionDraftMemoryEntry(id, start, end, "sponsor", "skip")

    @Test
    fun accountChangeAndReloginDiscardDraftsEvenOnTheSamePart() {
        val owner = AccountSessionIdentity(1L, 7L)
        val entries = listOf(entry("01:20.000", "02:10.000"))
        for (next in listOf(AccountSessionIdentity(2L, 8L), owner.copy(generation = 9L))) {
            memory.bindAccount(owner)
            memory.remember("BV1", 100L, entries)
            memory.bindAccount(owner)
            assertEquals(entries, memory.restore("BV1", 100L))
            memory.bindAccount(next)
            assertNull(memory.restore("BV1", 100L))
        }
    }

    @Test
    fun sameVideoWithinFiveMinutesRestoresEditedDraft() {
        val entries = listOf(entry("01:20.000", "02:10.000"))
        memory.remember("BV1xx411c7mD", 100L, entries)

        now += 4 * 60 * 1_000L
        assertEquals(entries, memory.restore("BV1xx411c7mD", 100L))
    }

    @Test
    fun expiredDraftIsDropped() {
        memory.remember("BV1xx411c7mD", 100L, listOf(entry("01:20.000", "02:10.000")))

        now += 5 * 60 * 1_000L + 1L
        assertNull(memory.restore("BV1xx411c7mD", 100L))
        now -= 10 * 60 * 1_000L
        assertNull(memory.restore("BV1xx411c7mD", 100L))
    }

    @Test
    fun differentVideoOrPartDoesNotRestore() {
        memory.remember("BV1xx411c7mD", 100L, listOf(entry("01:20.000", "02:10.000")))

        assertNull(memory.restore("BV1xx411c7mE", 100L))
        assertNull(memory.restore("BV1xx411c7mD", 200L))
    }

    @Test
    fun closingPanelExtendsExistingDraft() {
        val entries = listOf(entry("01:20.000", "02:10.000"))
        memory.remember("BV1xx411c7mD", 100L, entries)

        now += 4 * 60 * 1_000L
        memory.touch("BV1xx411c7mD", 100L)
        now += 4 * 60 * 1_000L

        assertEquals(entries, memory.restore("BV1xx411c7mD", 100L))
    }

    @Test
    fun closingPanelWithoutEditedDraftKeepsMemoryEmpty() {
        memory.touch("BV1xx411c7mD", 100L)

        assertNull(memory.restore("BV1xx411c7mD", 100L))
    }

    @Test
    fun clearDropsDraftAfterSubmit() {
        memory.remember("BV1xx411c7mD", 100L, listOf(entry("01:20.000", "02:10.000")))
        memory.clear()

        assertNull(memory.restore("BV1xx411c7mD", 100L))
    }

    @Test
    fun blankVideoPartOrEmptyDraftIsIgnored() {
        memory.remember("", 100L, listOf(entry("01:20.000", "02:10.000")))
        memory.remember("BV1xx411c7mD", 0L, listOf(entry("01:20.000", "02:10.000")))
        memory.remember("BV1xx411c7mD", 100L, emptyList())

        assertNull(memory.restore("BV1xx411c7mD", 100L))
    }

    @Test
    fun onlyStartSet_keepsStartAndRecomputesEnd() {
        val entries = buildSponsorContributionMemoryEntries(
            drafts = listOf(draft("01:20.000", "01:20.000")),
            explicit = SponsorContributionExplicitBoundaries(starts = setOf(0)),
        )

        assertEquals(listOf(entry("01:20.000", null)), entries)
        assertEquals(
            listOf(draft("01:20.000", "03:30.000")),
            resolveRestoredSponsorContributionDrafts(entries, "00:00.000", "03:30.000"),
        )
    }

    @Test
    fun onlyEndSet_keepsEndAndResetsStart() {
        val entries = buildSponsorContributionMemoryEntries(
            drafts = listOf(draft("00:00.000", "02:10.000")),
            explicit = SponsorContributionExplicitBoundaries(ends = setOf(0)),
        )

        assertEquals(listOf(entry(null, "02:10.000")), entries)
        assertEquals(
            listOf(draft("00:00.000", "02:10.000")),
            resolveRestoredSponsorContributionDrafts(entries, "00:00.000", "05:00.000"),
        )
    }

    @Test
    fun nothingEdited_restoresNothingFromMemory() {
        val entries = buildSponsorContributionMemoryEntries(
            drafts = listOf(draft("00:00.000", "01:20.000")),
            explicit = SponsorContributionExplicitBoundaries(),
        )

        assertEquals(listOf(entry(null, null)), entries)
        assertEquals(
            listOf(draft("00:00.000", "04:00.000")),
            resolveRestoredSponsorContributionDrafts(entries, "00:00.000", "04:00.000"),
        )
    }

    @Test
    fun multipleDraftsKeepTheirOwnBoundaries() {
        val entries = buildSponsorContributionMemoryEntries(
            drafts = listOf(
                draft("01:00.000", "02:00.000", id = 0),
                draft("05:00.000", "06:00.000", id = 1),
            ),
            explicit = SponsorContributionExplicitBoundaries(starts = setOf(0, 1), ends = setOf(1)),
        )

        assertEquals(
            listOf(entry("01:00.000", null, id = 0), entry("05:00.000", "06:00.000", id = 1)),
            entries,
        )
        assertEquals(
            listOf(
                draft("01:00.000", "09:00.000", id = 0),
                draft("05:00.000", "06:00.000", id = 1),
            ),
            resolveRestoredSponsorContributionDrafts(entries, "00:00.000", "09:00.000"),
        )
    }
}
