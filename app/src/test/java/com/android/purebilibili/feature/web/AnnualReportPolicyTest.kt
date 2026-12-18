package com.android.purebilibili.feature.web

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AnnualReportPolicyTest {
    @Test fun onlyOfficialActivityCanOpenTheAccountReport() {
        assertTrue(isAnnualReportUrl(ANNUAL_REPORT_URL))
        assertTrue(isAnnualReportUrl("https://www.bilibili.com/blackboard/era/tm2026.html?from=share#start"))
        for (origin in listOf("http://www.bilibili.com", "https://www.bilibili.com.example.org",
            "https://example.org@www.bilibili.com", "https://www.bilibili.com:8443")) {
            assertFalse(isAnnualReportUrl("$origin/blackboard/era/tm2026.html"))
        }
        assertFalse(isAnnualReportUrl("https://www.bilibili.com/blackboard/era/tm2025.html"))
        assertFalse(isAnnualReportUrl("https://www.bilibili.com/blackboard/era/tm2026.html/other"))
    }

    @Test fun replayRejectsLogoutSwitchAndReturnToSameAccount() {
        assertTrue(reportSessionMatches(42L, 7L, 42L, 7L))
        assertFalse(reportSessionMatches(42L, 7L, null, 8L))
        assertFalse(reportSessionMatches(42L, 7L, 43L, 7L))
        assertFalse(reportSessionMatches(42L, 7L, 42L, 9L))
        assertFalse(reportSessionMatches(0L, 0L, 0L, 0L))
    }
}
