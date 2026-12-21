package com.android.purebilibili.feature.dynamic.components

import com.android.purebilibili.data.model.response.OpusContentBlock
import com.android.purebilibili.data.model.response.OpusLinkCard
import com.android.purebilibili.data.model.response.OpusPic
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DynamicDetailImageLayoutTransitionTest {

    private fun pic(url: String, width: Int = 1000, height: Int = 1200): OpusPic =
        OpusPic(url = url, width = width, height = height)

    @Test
    fun extractContiguousOpusImageRun_splitsTextThenImagesThenLinkCard() {
        val text = OpusContentBlock.Text(text = "正文")
        val img1 = OpusContentBlock.Image(pic = pic("https://example.com/1.jpg"))
        val img2 = OpusContentBlock.Image(pic = pic("https://example.com/2.jpg"))
        val link = OpusContentBlock.LinkCard(card = OpusLinkCard(title = "链接", jumpUrl = "https://example.com"))

        val run = extractContiguousOpusImageRun(listOf(text, img1, img2, link))

        assertNotNull(run)
        assertEquals(listOf(text), run.prefixBlocks)
        assertEquals(listOf(img1.pic, img2.pic), run.images)
        assertEquals(listOf(link), run.suffixBlocks)
    }

    @Test
    fun extractContiguousOpusImageRun_returnsNullWhenInterleavedOrHasImageDivider() {
        val text = OpusContentBlock.Text(text = "正文")
        val img1 = OpusContentBlock.Image(pic = pic("https://example.com/1.jpg"))
        val img2 = OpusContentBlock.Image(pic = pic("https://example.com/2.jpg"))
        val divider = OpusContentBlock.Divider(pic = pic("https://example.com/divider.png"))

        assertNull(extractContiguousOpusImageRun(listOf(img1, text, img2)))
        assertNull(extractContiguousOpusImageRun(listOf(text, img1, divider)))
        assertNull(extractContiguousOpusImageRun(listOf(text)))
    }

    @Test
    fun computeDynamicImageMorphFrame_fiveImagesMatchesGridExpandedAndMidpoint() {
        val images = (1..5).map { pic("https://example.com/$it.jpg", width = 1000, height = 1000) }
        val width = 920
        val gridSpacing = 10
        val expandedSpacing = 24
        val expectedCell = (width - gridSpacing * 2) / 3

        val grid = computeDynamicImageMorphFrame(width, images, gridSpacing, expandedSpacing, 0f)
        assertEquals(5, grid.itemBounds.size)
        assertEquals(0, grid.itemBounds[0].left)
        assertEquals(0, grid.itemBounds[0].top)
        assertEquals(expectedCell, grid.itemBounds[0].width)
        assertEquals(expectedCell, grid.itemBounds[0].height)
        assertEquals(expectedCell + gridSpacing, grid.itemBounds[1].left)
        assertEquals(expectedCell + gridSpacing, grid.itemBounds[3].top)
        assertEquals(expectedCell * 2 + gridSpacing, grid.totalHeightPx)

        val expanded = computeDynamicImageMorphFrame(width, images, gridSpacing, expandedSpacing, 1f)
        assertEquals(5, expanded.itemBounds.size)
        expanded.itemBounds.forEachIndexed { index, rect ->
            assertEquals(0, rect.left)
            assertEquals(width, rect.width)
            assertEquals(width, rect.height)
            assertEquals(index * (width + expandedSpacing), rect.top)
        }
        assertEquals(5 * width + 4 * expandedSpacing, expanded.totalHeightPx)

        val mid = computeDynamicImageMorphFrame(width, images, gridSpacing, expandedSpacing, 0.5f)
        assertTrue(mid.totalHeightPx in (grid.totalHeightPx + 1) until expanded.totalHeightPx)
        mid.itemBounds.forEachIndexed { index, rect ->
            assertTrue(rect.width > grid.itemBounds[index].width && rect.width < expanded.itemBounds[index].width)
            assertTrue(rect.height > grid.itemBounds[index].height && rect.height < expanded.itemBounds[index].height)
        }
    }

    @Test
    fun computeDynamicImageMorphFrame_singleImagePreservesAspectAndWidthExpansion() {
        val images = listOf(pic("https://example.com/single.jpg", width = 1000, height = 1000))
        val grid = computeDynamicImageMorphFrame(900, images, 10, 20, 0f)
        val expanded = computeDynamicImageMorphFrame(900, images, 10, 20, 1f)

        assertEquals(600, grid.itemBounds.single().width)
        assertEquals(600, grid.itemBounds.single().height)
        assertEquals(900, expanded.itemBounds.single().width)
        assertEquals(900, expanded.itemBounds.single().height)
    }
}
