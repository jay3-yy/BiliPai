package com.android.purebilibili.core.store

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CollectionDetailPreferencePolicyTest {
    @Test
    fun collectionPagesKeepTheirOwnColumnsWhenHomeCountDiffers() {
        assertTrue(usesIndependentCollectionGrid("season"))
        assertTrue(usesIndependentCollectionGrid("favorite_season"))
        assertFalse(usesIndependentCollectionGrid("favorite"))
        val homeIsTwoColumns = 2
        val collectionSavedAsOne = 1
        assertEquals(
            1,
            resolveCollectionDetailGridColumns(
                customizationEnabled = true,
                automaticColumns = homeIsTwoColumns,
                selectedColumns = collectionSavedAsOne,
                bounds = 1..4,
            ),
        )
        assertEquals(
            2,
            resolveCollectionDetailGridColumns(
                customizationEnabled = true,
                automaticColumns = homeIsTwoColumns,
                selectedColumns = null,
                bounds = 1..4,
            ),
        )
    }

    @Test
    fun turningOffCustomizationRestoresAutomaticColumnsWithoutErasingTheSavedCount() {
        val saved = CollectionDetailGridColumnMemory(compact = 1)
        assertEquals(
            2,
            resolveCollectionDetailGridColumns(
                customizationEnabled = false,
                automaticColumns = 2,
                selectedColumns = saved.compact,
                bounds = 1..4,
            ),
        )
        assertEquals(1, saved.compact)
    }

    @Test
    fun narrowWindowLimitsTheVisibleCountWithoutRewritingTheSavedCount() {
        val saved = CollectionDetailGridColumnMemory(compact = 4)
        assertEquals(
            1,
            resolveCollectionDetailGridColumns(
                customizationEnabled = true,
                automaticColumns = 2,
                selectedColumns = saved.column(CollectionDetailColumnSlot.COMPACT),
                bounds = 1..1,
            ),
        )
        assertEquals(4, saved.compact)
    }

    @Test
    fun eachCollectionRemembersItsOwnOrderAndDefaultIsNotStored() {
        val first = upsertCollectionArchiveOrder(emptyMap(), "season", 11L, CollectionArchiveOrder.DESCENDING)
        val both = upsertCollectionArchiveOrder(first, "series", 22L, CollectionArchiveOrder.ASCENDING)
        val encoded = encodeCollectionArchiveOrders(both)
        assertEquals("season:11=desc,series:22=asc", encoded)
        assertEquals(
            CollectionArchiveOrder.DESCENDING,
            resolveStoredCollectionArchiveOrder(encoded, "season", 11L),
        )
        assertEquals(
            CollectionArchiveOrder.DESCENDING,
            resolveStoredCollectionArchiveOrder(encoded, "series", 99L),
        )
        assertEquals(
            CollectionArchiveOrder.ASCENDING,
            resolveStoredCollectionArchiveOrder(null, "favorite_season", 11L),
        )
        val cleared = upsertCollectionArchiveOrder(both, "season", 11L, CollectionArchiveOrder.ASCENDING)
        assertNull(cleared["season:11"])
        assertEquals("series:22=asc", encodeCollectionArchiveOrders(cleared))
    }

    @Test
    fun sortRequestsMatchTheSelectedDirection() {
        assertFalse(collectionSeasonSortReverse(CollectionArchiveOrder.ASCENDING))
        assertTrue(collectionSeasonSortReverse(CollectionArchiveOrder.DESCENDING))
        assertEquals("asc", collectionSeriesSortQuery(CollectionArchiveOrder.ASCENDING))
        assertEquals("desc", collectionSeriesSortQuery(CollectionArchiveOrder.DESCENDING))
        assertEquals(CollectionArchiveOrder.DESCENDING, defaultCollectionArchiveOrder("series"))
        assertEquals(CollectionArchiveOrder.ASCENDING, defaultCollectionArchiveOrder("season"))
    }
}
