package com.android.purebilibili.feature.plugin

import kotlin.test.Test
import kotlin.test.assertEquals

class CdnHeadProbePolicyTest {
    @Test
    fun slowLinkGetsMoreTimeButOnlyAnActiveTransferCanUseTheFullWindow() {
        assertEquals(0L, remainingCdnHeadProbeMs(2_000, 0, false))
        assertEquals(1_000L, remainingCdnHeadProbeMs(2_000, 700, false))
        assertEquals(4_000L, remainingCdnHeadProbeMs(2_000, 0, true))
        assertEquals(0L, remainingCdnHeadProbeMs(6_001, 700, true))
    }
}
