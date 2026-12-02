package com.android.purebilibili.navigation3

import androidx.compose.ui.geometry.Rect
import com.android.purebilibili.core.ui.transition.VideoCardSourceLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoCardReturnGeometryTest {
    private val session = VideoCardTransitionSession(
        bvid = "BV1source", sourceRoute = "home", sourceKey = "home:BV1source",
        cardBounds = Rect(0f, 0f, 100f, 200f), coverBounds = Rect(0f, 0f, 100f, 60f),
        infoBounds = Rect(0f, 60f, 100f, 200f), sourceCornerDp = 12,
        cardSourceDirection = BiliPaiNavCardSourceDirection.SOURCE_LEFT, coverIdentity = "cover",
        cardFullyVisible = true, isSingleColumnCard = false,
        sourceLayout = VideoCardSourceLayout.STACKED, sourceChromeSnapshot = null,
    )

    @Test
    fun movedAndResizedCardPreservesMeasuredMediaAndInfoRegions() {
        val refreshed = session.withReturnBounds(Rect(20f, 40f, 220f, 440f))
        assertEquals(Rect(20f, 40f, 220f, 160f), refreshed.coverBounds)
        assertEquals(Rect(20f, 160f, 220f, 440f), refreshed.infoBounds)
        assertEquals(session.sourceKey, refreshed.sourceKey)
    }

    @Test
    fun temporarilyMissingSourceDisablesMorphUntilTheSameCardReturns() {
        val refreshed = session.copy(hasCompleteSourcePixels = true).withReturnBounds(null)
        assertFalse(refreshed.hasUsableSourceGeometry)
        assertNull(refreshed.cardBounds)
        assertNull(refreshed.coverBounds)
        assertNull(refreshed.infoBounds)

        val returnedBounds = Rect(25f, 50f, 225f, 450f)
        val returned = refreshed.withReturnBounds(returnedBounds)
        assertTrue(returned.hasUsableSourceGeometry)
        assertEquals(returnedBounds, returned.cardBounds)
        assertEquals(Rect(25f, 50f, 225f, 170f), returned.coverBounds)
        assertEquals(Rect(25f, 170f, 225f, 450f), returned.infoBounds)
    }

    @Test
    fun partialReturnKeepsFullGeometryWithoutPretendingTheCardIsFullyVisible() {
        val refreshed = session.copy(hasCompleteSourcePixels = true)
            .withReturnBounds(Rect(20f, 840f, 120f, 1040f), fullyVisible = false)
        assertTrue(refreshed.hasUsableSourceGeometry)
        assertFalse(refreshed.cardFullyVisible)
        assertEquals(Rect(20f, 840f, 120f, 900f), refreshed.coverBounds)
        assertEquals(Rect(20f, 900f, 120f, 1040f), refreshed.infoBounds)
        assertFalse(refreshed.copy(hasCompleteSourcePixels = false).hasUsableSourceGeometry)
    }

    @Test
    fun largeAspectRatioReflowDisablesStaleReturnGeometryAndRejectsOffscreenBounds() {
        // 列数重排或横竖屏切换导致卡片比例剧变（原 100x200 变为 300x200）时安全退化。
        val reflowed = session.withReturnBounds(Rect(20f, 40f, 320f, 240f))
        assertFalse(reflowed.hasUsableSourceGeometry)
        assertNull(reflowed.cardBounds)
        assertNull(reflowed.coverBounds)
        assertNull(reflowed.infoBounds)

        val portraitHost = Rect(0f, 0f, 800f, 1280f)
        assertTrue(isVideoCardSourceBoundsUsableInHost(Rect(100f, 200f, 340f, 420f), portraitHost))
        assertFalse(isVideoCardSourceBoundsUsableInHost(Rect(900f, 100f, 1140f, 320f), portraitHost))
    }
}
