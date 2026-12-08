package com.android.purebilibili.feature.video.danmaku

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CommunityDanmakuPackPolicyTest {

    @Test
    fun `extractCommunityDanmakuPackId supports hash route query param and raw id`() {
        assertEquals(
            "5cd5a42a2e5e063ef30f418d",
            extractCommunityDanmakuPackId("https://harrynull.tech/bilibili/#/list/5cd5a42a2e5e063ef30f418d"),
        )
        assertEquals(
            "5cd5a42a2e5e063ef30f418d",
            extractCommunityDanmakuPackId("https://harrynull.tech/bilibili/#/list/5cd5a42a2e5e063ef30f418d?sort=usage"),
        )
        assertEquals(
            "5cd5a42a2e5e063ef30f418d",
            extractCommunityDanmakuPackId("https://harrynull.tech/bilibili/list?id=5cd5a42a2e5e063ef30f418d"),
        )
        assertEquals(
            "5cd5a42a2e5e063ef30f418d",
            extractCommunityDanmakuPackId("  5cd5a42a2e5e063ef30f418d  "),
        )
        assertNull(extractCommunityDanmakuPackId("https://harrynull.tech/bilibili/#/"))
        assertNull(extractCommunityDanmakuPackId("https://www.bilibili.com/list/12345678"))
        assertNull(extractCommunityDanmakuPackId("https://example.com/list?id=5cd5a42a2e5e063ef30f418d"))
        assertNull(extractCommunityDanmakuPackId("../etc/passwd"))
        assertNull(extractCommunityDanmakuPackId(""))
    }

    @Test
    fun `parseCommunityDanmakuTagsJson filters blanks and duplicates`() {
        val tags = parseCommunityDanmakuTagsJson("""["", "ky", "刷屏", "ky", "剧透"]""")
        assertEquals(listOf("ky", "刷屏", "剧透"), tags)
    }

    @Test
    fun `parseCommunityDanmakuPackPageJson parses pagination and ignores empty filter packs`() {
        val raw = """
            {
              "total": 2,
              "current_page": 1,
              "last_page": 3,
              "data": [
                {
                  "_id": "5cd5a42a2e5e063ef30f418d",
                  "uid": "6974950",
                  "name": "防刷屏正则",
                  "description": "过滤刷屏",
                  "tags": ["刷屏", "通用"],
                  "usage": 120,
                  "safe-level": 0,
                  "filters": [
                    {"type": 0, "filter": "前方高能"},
                    {"type": 1, "filter": "^[ ]*(.)\\1{1,}[ ]*$"}
                  ]
                },
                {
                  "_id": "empty00000001",
                  "name": "空词包",
                  "filters": []
                }
              ]
            }
        """.trimIndent()

        val page = parseCommunityDanmakuPackPageJson(raw)
        assertEquals(1, page.currentPage)
        assertEquals(3, page.lastPage)
        assertTrue(page.hasMore)
        assertEquals(1, page.items.size)
        val pack = page.items.first()
        assertEquals("防刷屏正则", pack.name)
        assertEquals(0, pack.safeLevel)
        assertEquals(120, pack.usageCount)
        assertEquals(1, pack.keywordCount)
        assertEquals(1, pack.regexCount)
    }

    @Test
    fun `hasNestedQuantifierRisk flags catastrophic backtracking patterns and allows safe regex`() {
        assertTrue(hasNestedQuantifierRisk("(.*)*"))
        assertTrue(hasNestedQuantifierRisk("(a+)+b"))
        assertTrue(hasNestedQuantifierRisk("((a+)b)*"))
        assertTrue(hasNestedQuantifierRisk("((a*)|b)+"))
        assertTrue(hasNestedQuantifierRisk("([^\\s]+){1,50}+"))
        assertFalse(hasNestedQuantifierRisk("^(233|666)+$"))
        assertFalse(hasNestedQuantifierRisk("^[ ]*(.)\\1{1,}[ ]*$"))
        assertFalse(hasNestedQuantifierRisk("^\\d{2,5}$"))
    }

    @Test
    fun `convertCommunityDanmakuPackToImportResult maps types skips unsafe regex and respects maxRules`() {
        val pack = CommunityDanmakuPack(
            id = "pack00000001",
            name = "测试包",
            filters = listOf(
                CommunityDanmakuFilterEntry(0, "剧透"),
                CommunityDanmakuFilterEntry(1, "^刷屏+$"),
                CommunityDanmakuFilterEntry(1, "(.*)*"),
                CommunityDanmakuFilterEntry(1, "[unclosed"),
                CommunityDanmakuFilterEntry(2, "deadbeef"),
                CommunityDanmakuFilterEntry(0, "多余规则"),
            ),
        )

        val result = convertCommunityDanmakuPackToImportResult(pack, maxRules = 3)
        assertTrue(result.canImport)
        assertEquals(listOf("剧透", "regex:^刷屏+$", "uid:deadbeef"), result.rules)
        assertEquals(listOf("r=(.*)*", "r=[unclosed"), result.invalidEntries)
        assertEquals(1, result.skippedDisabledCount)
    }

    @Test
    fun `convertCommunityDanmakuPackToImportResult preserves slash regex and skips conflicting or multiline keywords`() {
        val pack = CommunityDanmakuPack(
            id = "pack00000002",
            name = "边界测试包",
            filters = listOf(
                CommunityDanmakuFilterEntry(1, "/foo/bar"),
                CommunityDanmakuFilterEntry(1, "/abc/"),
                CommunityDanmakuFilterEntry(0, "regex:fake"),
                CommunityDanmakuFilterEntry(0, "uid:12345"),
                CommunityDanmakuFilterEntry(0, "第一行\n第二行"),
                CommunityDanmakuFilterEntry(0, "正常词"),
            ),
        )

        val result = convertCommunityDanmakuPackToImportResult(pack)
        assertEquals(listOf("regex:/foo/bar", "regex:/abc/", "正常词"), result.rules)
        assertEquals(listOf("regex:fake", "uid:12345", "第一行\n第二行"), result.invalidEntries)
        assertEquals(listOf("正常词"), result.sections.keywordRules)
        assertEquals(listOf("regex:/foo/bar", "regex:/abc/"), result.sections.regexRules)
    }
}
