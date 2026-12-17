package com.android.purebilibili.feature.dynamic

import com.android.purebilibili.core.store.ContentFilterReason
import com.android.purebilibili.data.model.response.ArchiveMajor
import com.android.purebilibili.data.model.response.DynamicBasic
import com.android.purebilibili.data.model.response.DynamicContentModule
import com.android.purebilibili.data.model.response.DynamicItem
import com.android.purebilibili.data.model.response.DynamicMajor
import com.android.purebilibili.data.model.response.DynamicModules
import kotlin.test.Test
import kotlin.test.assertEquals

class DynamicFeedFilterPolicyTest {
    private fun archiveDynamic(archive: ArchiveMajor? = null): DynamicItem = DynamicItem(
        modules = DynamicModules(
            module_dynamic = DynamicContentModule(major = DynamicMajor(archive = archive)),
        ),
    )

    @Test
    fun chargingExclusiveArchiveIsHiddenOnlyWhenRequested() {
        val item = archiveDynamic(ArchiveMajor(isChargingArc = true))

        assertEquals(
            emptyList(),
            filterDynamicFeedItems(listOf(item), DynamicFeedFilterState(hideChargingExclusive = true), null),
        )
        assertEquals(
            ContentFilterReason.DYNAMIC_CHARGING_EXCLUSIVE,
            resolveDynamicTypeFilterReason(item, DynamicFeedFilterState(hideChargingExclusive = true)),
        )
    }

    @Test
    fun chargingExclusiveBasicDynamicIsHiddenWhenRequested() {
        val item = DynamicItem(basic = DynamicBasic(is_only_fans = true))

        assertEquals(
            ContentFilterReason.DYNAMIC_CHARGING_EXCLUSIVE,
            resolveDynamicTypeFilterReason(item, DynamicFeedFilterState(hideChargingExclusive = true)),
        )
        assertEquals(
            null,
            resolveDynamicTypeFilterReason(item, DynamicFeedFilterState(hideChargingExclusive = false)),
        )
    }

    @Test
    fun chargingExclusiveForwardOriginalIsHiddenWhenRequested() {
        val original = archiveDynamic(ArchiveMajor(isUpowerExclusive = true))
        val forward = archiveDynamic().copy(type = "DYNAMIC_TYPE_FORWARD", orig = original)

        assertEquals(
            ContentFilterReason.DYNAMIC_CHARGING_EXCLUSIVE,
            resolveDynamicTypeFilterReason(forward, DynamicFeedFilterState(hideChargingExclusive = true)),
        )
    }

    @Test
    fun filterStateRoundTripsPersistedPreferences() {
        val state = DynamicFeedFilterState(
            selectedFollowGroupTagId = 9L,
            hideForward = true,
            hideLottery = true,
            hideGoods = true,
            hideReserve = true,
            hideArticle = true,
            hideLiveRcmd = true,
            hideChargingExclusive = true,
        )

        assertEquals(state, state.toPreferences().toFilterState(state.selectedFollowGroupTagId))
    }
}
