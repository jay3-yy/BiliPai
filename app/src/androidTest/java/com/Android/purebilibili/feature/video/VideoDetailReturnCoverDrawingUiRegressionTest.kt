package com.android.purebilibili.feature.video

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.IntRect
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import coil3.BitmapImage
import coil3.asImage
import coil3.decode.Decoder
import coil3.imageLoader
import coil3.memory.MemoryCache
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import com.android.purebilibili.core.ui.components.suppressGlobalImagePlaceholder
import com.android.purebilibili.core.ui.transition.VideoCardSourceLayout
import com.android.purebilibili.feature.video.screen.VideoDetailReturnCoverImage
import com.android.purebilibili.feature.video.screen.resolveVideoDetailReturnSourceCardLayout
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.awaitCancellation
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class VideoDetailReturnCoverDrawingUiRegressionTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun residentCoverKeepsTheOpeningPixelsUntilItsOwnImageDecodes() {
        val openingBitmap = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888).apply {
            eraseColor(android.graphics.Color.BLUE)
        }
        val seed = VideoDetailOpeningSeed("BV-entry", openingBitmap, IntRect(0, 0, 32, 32))
        val residentBitmap = mutableStateOf<Bitmap?>(null)
        val decoded = mutableIntStateOf(0)
        rule.setContent {
            val entryCover = rememberVideoDetailEntryCover("BV-entry")
            val context = LocalContext.current
            val bitmap = residentBitmap.value
            val request = remember(context, bitmap) {
                ImageRequest.Builder(context).data(bitmap).size(32, 32).crossfade(false).build()
            }
            CompositionLocalProvider(
                LocalVideoDetailEntryCover provides entryCover,
                LocalVideoDetailOpeningSeed provides seed,
            ) {
                VideoDetailReturnCoverImage(
                    request = request,
                    landingLayout = null,
                    handoffProgressProvider = { 0f },
                    inverseScaleXProvider = { 1f },
                    inverseScaleYProvider = { 1f },
                    alphaProvider = { 1f },
                    backingColor = Color.Black,
                    onDecoded = { decoded.intValue++ },
                    modifier = Modifier.size(100.dp).testTag("resident-cover"),
                )
            }
        }

        fun centerPixel(): Color {
            val pixels = rule.onNodeWithTag("resident-cover").captureToImage().toPixelMap()
            return pixels[pixels.width / 2, pixels.height / 2]
        }
        assertTrue(centerPixel().blue > 0.95f)
        rule.runOnIdle {
            residentBitmap.value = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888).apply {
                eraseColor(android.graphics.Color.GREEN)
            }
        }
        rule.waitUntil(timeoutMillis = 5_000) { decoded.intValue > 0 }
        assertTrue(centerPixel().green > 0.95f)
    }

    @Test
    fun residentCoverKeepsTheDecodedPreviewAfterItsImageSlotIsDisposed() {
        val opening = mutableStateOf(true)
        val previewDecoded = mutableStateOf(false)
        val previewBitmap = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888).apply {
            eraseColor(android.graphics.Color.BLUE)
        }
        rule.setContent {
            val entryCover = rememberVideoDetailEntryCover("BV-entry")
            val context = LocalContext.current
            val previewRequest = remember(context) {
                ImageRequest.Builder(context).data(previewBitmap).size(32, 32).crossfade(false).build()
            }
            val residentRequest = remember(context) {
                ImageRequest.Builder(context).data(null).suppressGlobalImagePlaceholder().build()
            }
            CompositionLocalProvider(LocalVideoDetailEntryCover provides entryCover) {
                if (opening.value) {
                    PageAwareAsyncImage(
                        model = previewRequest,
                        contentDescription = null,
                        modifier = Modifier.size(100.dp),
                        onSuccess = { success ->
                            entryCover.retainPreview(success.result.image as BitmapImage)
                            previewDecoded.value = true
                        },
                    )
                } else {
                    VideoDetailReturnCoverImage(
                        request = residentRequest,
                        landingLayout = null,
                        handoffProgressProvider = { 0f },
                        inverseScaleXProvider = { 1f },
                        inverseScaleYProvider = { 1f },
                        alphaProvider = { 1f },
                        backingColor = Color.Black,
                        modifier = Modifier.size(100.dp).testTag("resident-after-preview"),
                    )
                }
            }
        }

        rule.waitUntil(timeoutMillis = 5_000) { previewDecoded.value }
        rule.runOnIdle { opening.value = false }
        val pixels = rule.onNodeWithTag("resident-after-preview").captureToImage().toPixelMap()
        assertTrue(pixels[pixels.width / 2, pixels.height / 2].blue > 0.95f)
    }

    @Test
    fun cachedCoverSurvivesHandoffWhileBothRequestsAreLoading() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val cache = requireNotNull(context.imageLoader.memoryCache)
        val sourceKey = MemoryCache.Key("detail-cover-handoff-test")
        val cachedCover = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888).apply {
            eraseColor(android.graphics.Color.BLUE)
        }
        val opening = mutableStateOf(true)
        val startedDecodes = AtomicInteger()
        cache[sourceKey] = MemoryCache.Value(cachedCover.asImage())

        try {
            rule.setContent {
                val entryCover = rememberVideoDetailEntryCover("BV-entry")
                val openingLayer = opening.value
                val request = remember(openingLayer) {
                    ImageRequest.Builder(context)
                        .data(byteArrayOf(1))
                        .size(32, 32)
                        .placeholderMemoryCacheKey(sourceKey.takeIf { openingLayer })
                        .suppressGlobalImagePlaceholder()
                        .decoderFactory { _, _, _ ->
                            Decoder {
                                startedDecodes.incrementAndGet()
                                awaitCancellation()
                            }
                        }
                        .build()
                }
                CompositionLocalProvider(LocalVideoDetailEntryCover provides entryCover) {
                    key(openingLayer) {
                        VideoDetailReturnCoverImage(
                            request = request,
                            landingLayout = null,
                            handoffProgressProvider = { 0f },
                            inverseScaleXProvider = { 1f },
                            inverseScaleYProvider = { 1f },
                            alphaProvider = { 1f },
                            backingColor = Color.Black,
                            modifier = Modifier.size(100.dp).testTag("cached-handoff-cover"),
                        )
                    }
                }
            }

            fun assertCachedPixels() {
                val pixels = rule.onNodeWithTag("cached-handoff-cover").captureToImage().toPixelMap()
                assertTrue(pixels[pixels.width / 2, pixels.height / 2].blue > 0.95f)
            }
            rule.waitUntil(timeoutMillis = 5_000) { startedDecodes.get() == 1 }
            assertCachedPixels()
            rule.runOnIdle { opening.value = false }
            rule.waitUntil(timeoutMillis = 5_000) { startedDecodes.get() == 2 }
            assertCachedPixels()
        } finally {
            cache.remove(sourceKey)
        }
    }

    @Test
    fun tallerCoverPaintsBelowThePlayerViewportThroughReturnAndCancellation() {
        assertCoverHandoffPixels(opaque = false)
    }

    @Test
    fun opaqueCoverBlendsDirectlyWithoutDarkeningTheVideo() {
        assertCoverHandoffPixels(opaque = true)
    }

    private fun assertCoverHandoffPixels(opaque: Boolean) {
        val ratio = mutableFloatStateOf(4f / 3f)
        val progress = mutableFloatStateOf(0f)
        val decoded = mutableIntStateOf(0)
        // Deterministic local image; blue must fill the complete cover, including its lower edge.
        val bitmap = Bitmap.createBitmap(400, 300, Bitmap.Config.ARGB_8888).apply {
            eraseColor(android.graphics.Color.BLUE)
            setHasAlpha(!opaque)
        }
        rule.setContent {
            val context = LocalContext.current
            val widthPx = with(LocalDensity.current) { 240.dp.toPx() }
            val request = remember(context) {
                ImageRequest.Builder(context).data(bitmap).size(400, 300).crossfade(false).build()
            }
            val landing = remember(ratio.floatValue, widthPx) {
                resolveVideoDetailReturnSourceCardLayout(
                    viewportWidthPx = widthPx,
                    sourceBounds = Rect(0f, 0f, widthPx, widthPx / ratio.floatValue + widthPx / 6f),
                    sourceCoverBounds = Rect(0f, 0f, widthPx, widthPx / ratio.floatValue),
                    sourceLayout = VideoCardSourceLayout.STACKED,
                )
            }
            Box(Modifier.size(240.dp, 240.dp).background(Color.Red).testTag("cover-host")) {
                VideoDetailReturnCoverImage(
                    request = request,
                    landingLayout = landing,
                    handoffProgressProvider = { progress.floatValue },
                    inverseScaleXProvider = { 1f },
                    inverseScaleYProvider = { 1f },
                    alphaProvider = { 0.5f },
                    backingColor = Color.Black,
                    onDecoded = { decoded.intValue++ },
                    modifier = Modifier.width(240.dp).height(135.dp),
                )
            }
        }
        rule.waitUntil(timeoutMillis = 5_000) { decoded.intValue > 0 }
        for (coverRatio in listOf(4f / 3f, 16f / 10f, 16f / 9f)) {
            rule.runOnIdle { ratio.floatValue = coverRatio }
            // Reversing the same geometry models a cancelled and restarted return.
            for (handoff in listOf(1f, 0.5f, 0f, 0.5f, 1f)) {
                rule.runOnIdle { progress.floatValue = handoff }
                val pixels = rule.onNodeWithTag("cover-host").captureToImage().toPixelMap()
                val density = pixels.width / 240f
                val height = 135f + (240f / coverRatio - 135f) * handoff
                val lowerEdge = pixels[pixels.width / 2, ((height - 4f) * density).toInt()]
                assertTrue("Missing cover below player: ratio=$coverRatio progress=$handoff", lowerEdge.blue > 0.4f)
                assertTrue("Video should remain visible: ratio=$coverRatio progress=$handoff", lowerEdge.red in 0.4f..0.6f)
            }
        }
    }
}
