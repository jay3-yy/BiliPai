// 文件路径: test/.../ViewPointSegmentBarPolicyTest.kt
package com.android.purebilibili.feature.video.ui.overlay

import com.android.purebilibili.data.model.response.ViewPoint
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ViewPointSegmentBarPolicyTest {

    private fun point(from: Int, to: Int, content: String = "章节") =
        ViewPoint(from = from, to = to, content = content)

    @Test
    fun fill_tracksProgressBoundariesAndBackwardSeek() {
        val segment = NormalizedViewPointSegment(10_000, 30_000, "当前章节")
        for ((position, expected) in listOf(
            0L to 0f,
            10_000L to 0f,
            15_000L to 0.25f,
            20_000L to 0.5f,
            30_000L to 1f,
            40_000L to 1f,
            15_000L to 0.25f,
        )) {
            assertEquals(expected, viewPointSegmentFillFraction(segment, position))
        }
    }

    @Test
    fun fill_keepsCompletedAndFutureChaptersDistinctAcrossGap() {
        val first = NormalizedViewPointSegment(0, 10_000, "第一章")
        val second = NormalizedViewPointSegment(20_000, 40_000, "第二章")
        assertEquals(1f, viewPointSegmentFillFraction(first, 15_000))
        assertEquals(0f, viewPointSegmentFillFraction(second, 15_000))
        assertEquals(1f, viewPointSegmentFillFraction(first, 30_000))
        assertEquals(0.5f, viewPointSegmentFillFraction(second, 30_000))
    }

    @Test
    fun normalize_clipsVisibleOverlapButKeepsTheOriginalChapterStarts() {
        val segments = normalizeViewPointSegments(
            viewPoints = listOf(
                point(from = 60, to = 30, content = "倒序"),   // 非法：to <= from
                point(from = 40, to = 120, content = "B"),
                point(from = 0, to = 50, content = "A"),
                point(from = 100, to = 200, content = "重叠段"),
                point(from = 300, to = 400, content = "  ")    // 非法：空标题
            ),
            durationMs = 250_000L
        )

        assertEquals(listOf("A", "B", "重叠段"), segments.map { it.content })
        assertEquals(listOf(0L, 50_000L, 120_000L), segments.map { it.fromMs })
        assertEquals(listOf(50_000L, 120_000L, 200_000L), segments.map { it.toMs })
        assertEquals(listOf(0L, 40_000L, 100_000L), segments.map { it.seekStartMs })
    }

    @Test
    fun normalize_clampsBeyondDuration() {
        val segments = normalizeViewPointSegments(
            viewPoints = listOf(point(from = 0, to = 9999, content = "超长段")),
            durationMs = 120_000L
        )

        assertEquals(1, segments.size)
        assertEquals(120_000L, segments[0].toMs)
    }

    @Test
    fun normalize_returnsEmptyWithoutDuration() {
        assertTrue(normalizeViewPointSegments(listOf(point(0, 10)), durationMs = 0L).isEmpty())
    }

    @Test
    fun find_locatesContainingSegment() {
        val segments = normalizeViewPointSegments(
            viewPoints = listOf(point(0, 60, "A"), point(60, 120, "B"), point(120, 180, "C")),
            durationMs = 180_000L
        )

        assertEquals("A", findViewPointSegmentAt(segments, 30_000L)?.content)
        assertEquals("B", findViewPointSegmentAt(segments, 90_000L)?.content)
    }

    @Test
    fun find_lastSegmentExtendsToVideoEnd() {
        val segments = normalizeViewPointSegments(
            viewPoints = listOf(point(0, 60, "A"), point(60, 120, "B")),
            durationMs = 180_000L
        )

        // 120s 之后视频还在继续：视为仍在最后一段，点击回跳段起点
        assertEquals("B", findViewPointSegmentAt(segments, 170_000L)?.content)
    }

    @Test
    fun find_emptySegmentsReturnsNull() {
        assertTrue(findViewPointSegmentAt(emptyList(), 0L) == null)
    }

    @Test
    fun floorShortChips_enabledWhenFewShortSegments() {
        // 600px 宽,只有一个 1s 短章节:保底 44px 远低于 60% 上限。
        val segments = listOf(
            NormalizedViewPointSegment(fromMs = 0, toMs = 1000, content = "开场"),
            NormalizedViewPointSegment(fromMs = 1000, toMs = 60_000, content = "长章节"),
        )
        assertTrue(
            shouldFloorShortViewPointChips(
                segments = segments,
                durationMs = 60_000L,
                barWidthPx = 600f,
                minChipWidthPx = 44f,
            )
        )
    }

    @Test
    fun floorShortChips_disabledWhenSegmentsTooFragmented() {
        // 20 个 1s 短章节:保底合计 880px 超过 600px 的 60%,放弃保底。
        val fragmented = (0 until 20).map {
            NormalizedViewPointSegment(fromMs = it * 1000L, toMs = (it + 1) * 1000L, content = "章节")
        } + NormalizedViewPointSegment(fromMs = 20_000L, toMs = 60_000L, content = "长章节")
        assertTrue(
            !shouldFloorShortViewPointChips(
                segments = fragmented,
                durationMs = 60_000L,
                barWidthPx = 600f,
                minChipWidthPx = 44f,
            )
        )
    }

    @Test
    fun floorShortChips_disabledOnInvalidGeometry() {
        assertTrue(
            !shouldFloorShortViewPointChips(
                segments = listOf(NormalizedViewPointSegment(0, 1000, "章节")),
                durationMs = 0L,
                barWidthPx = 600f,
                minChipWidthPx = 44f,
            )
        )
        assertTrue(
            !shouldFloorShortViewPointChips(
                segments = listOf(NormalizedViewPointSegment(0, 1000, "章节")),
                durationMs = 60_000L,
                barWidthPx = 0f,
                minChipWidthPx = 44f,
            )
        )
    }

    @Test
    fun layoutMode_usesProportionalWhenSegmentsFitComfortably() {
        val segments = listOf(
            NormalizedViewPointSegment(fromMs = 0, toMs = 20_000, content = "开场"),
            NormalizedViewPointSegment(fromMs = 20_000, toMs = 60_000, content = "正片"),
            NormalizedViewPointSegment(fromMs = 60_000, toMs = 90_000, content = "总结"),
        )
        assertEquals(
            ViewPointSegmentBarLayoutMode.PROPORTIONAL,
            resolveViewPointSegmentBarLayoutMode(
                segments = segments,
                durationMs = 90_000L,
                barWidthPx = 600f,
                minChipWidthPx = 44f,
                spacingPx = 3f,
            ),
        )
    }

    @Test
    fun layoutMode_switchesToScrollableWhenTooManyOrFragmentedSegments() {
        // 16 个均分章节在 600px 条宽下，每个不足 44px 最小可读宽 -> 切换为横向滚动胶囊条。
        val manyEven = (0 until 16).map { index ->
            NormalizedViewPointSegment(
                fromMs = index * 10_000L,
                toMs = (index + 1) * 10_000L,
                content = "第${index + 1}章",
            )
        }
        assertEquals(
            ViewPointSegmentBarLayoutMode.SCROLLABLE,
            resolveViewPointSegmentBarLayoutMode(
                segments = manyEven,
                durationMs = 160_000L,
                barWidthPx = 600f,
                minChipWidthPx = 44f,
                spacingPx = 3f,
            ),
        )

        // 大量短章节超出保底上限（60%）-> 切换为横向滚动胶囊条。
        val fragmented = (0 until 10).map { index ->
            NormalizedViewPointSegment(
                fromMs = index * 1_000L,
                toMs = (index + 1) * 1_000L,
                content = "短段$index",
            )
        } + NormalizedViewPointSegment(fromMs = 10_000L, toMs = 120_000L, content = "长段")
        assertEquals(
            ViewPointSegmentBarLayoutMode.SCROLLABLE,
            resolveViewPointSegmentBarLayoutMode(
                segments = fragmented,
                durationMs = 120_000L,
                barWidthPx = 600f,
                minChipWidthPx = 44f,
                spacingPx = 3f,
            ),
        )

        // 类似横屏 9 段评测视频（前半段 6 个短章节 + 后半段 3 个长章节）：
        // 以 64px 最小可读宽保底将超出 45% 占比上限，应切入横向滚动而非把标题截断成单字省略号。
        val nineChapterReview = listOf(
            NormalizedViewPointSegment(0, 60_000, "引言"),
            NormalizedViewPointSegment(60_000, 140_000, "外观设计"),
            NormalizedViewPointSegment(140_000, 260_000, "屏幕素质"),
            NormalizedViewPointSegment(260_000, 380_000, "外放与马达"),
            NormalizedViewPointSegment(380_000, 500_000, "充电续航"),
            NormalizedViewPointSegment(500_000, 650_000, "鸿蒙7能用吗"),
            NormalizedViewPointSegment(650_000, 1_100_000, "影像系统表现"),
            NormalizedViewPointSegment(1_100_000, 1_550_000, "睿影模块到底怎么样?"),
            NormalizedViewPointSegment(1_550_000, 2_031_000, "鞭打环节"),
        )
        assertEquals(
            ViewPointSegmentBarLayoutMode.SCROLLABLE,
            resolveViewPointSegmentBarLayoutMode(
                segments = nineChapterReview,
                durationMs = 2_031_000L,
                barWidthPx = 740f,
                minChipWidthPx = 64f,
                spacingPx = 3f,
            ),
        )

        // 宽横屏（如 820dp）下 9 段均分看似满足 64dp 下限，但长标题会成片截断，
        // 传入字号宽度后应切换为横向滚动胶囊条而非挤在比例模式。
        val longTitleChapters = listOf(
            NormalizedViewPointSegment(0, 200_000, "引言"),
            NormalizedViewPointSegment(200_000, 420_000, "外观设计与做工"),
            NormalizedViewPointSegment(420_000, 640_000, "屏幕素质测试"),
            NormalizedViewPointSegment(640_000, 860_000, "给我唱一首歌"),
            NormalizedViewPointSegment(860_000, 1_080_000, "充电续航实测"),
            NormalizedViewPointSegment(1_080_000, 1_300_000, "鸿蒙7 能不能用"),
            NormalizedViewPointSegment(1_300_000, 1_560_000, "影像系统表现"),
            NormalizedViewPointSegment(1_560_000, 1_820_000, "睿影模块到底怎么样"),
            NormalizedViewPointSegment(1_820_000, 2_031_000, "鞭打环节"),
        )
        assertEquals(
            ViewPointSegmentBarLayoutMode.SCROLLABLE,
            resolveViewPointSegmentBarLayoutMode(
                segments = longTitleChapters,
                durationMs = 2_031_000L,
                barWidthPx = 820f,
                minChipWidthPx = 64f,
                spacingPx = 3f,
                charWidthPx = 11f,
                horizontalPaddingPx = 12f,
                maxChipWidthPx = 176f,
            ),
        )
    }

    @Test
    fun findIndex_matchesActiveSegmentAndReturnsMinusOneBeforeFirst() {
        val segments = normalizeViewPointSegments(
            viewPoints = listOf(point(10, 30, "A"), point(30, 60, "B")),
            durationMs = 90_000L,
        )
        assertEquals(-1, findViewPointSegmentIndexAt(segments, 5_000L))
        assertEquals(0, findViewPointSegmentIndexAt(segments, 15_000L))
        assertEquals(1, findViewPointSegmentIndexAt(segments, 75_000L))
    }

    @Test
    fun fillFraction_advancesProgressivelyWithinSegment() {
        assertEquals(0f, resolveViewPointSegmentFillFraction(5_000L, 10_000L, 30_000L), 0.001f)
        assertEquals(0f, resolveViewPointSegmentFillFraction(10_000L, 10_000L, 30_000L), 0.001f)
        assertEquals(0.25f, resolveViewPointSegmentFillFraction(15_000L, 10_000L, 30_000L), 0.001f)
        assertEquals(0.5f, resolveViewPointSegmentFillFraction(20_000L, 10_000L, 30_000L), 0.001f)
        assertEquals(1f, resolveViewPointSegmentFillFraction(30_000L, 10_000L, 30_000L), 0.001f)
        assertEquals(1f, resolveViewPointSegmentFillFraction(45_000L, 10_000L, 30_000L), 0.001f)
        assertEquals(0f, resolveViewPointSegmentFillFraction(20_000L, 30_000L, 30_000L), 0.001f)
    }
}
