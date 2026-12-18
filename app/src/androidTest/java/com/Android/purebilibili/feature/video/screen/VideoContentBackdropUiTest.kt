package com.android.purebilibili.feature.video.screen

import android.os.Build
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.ui.AppThemeConfig
import com.android.purebilibili.core.ui.LocalAppThemeConfig
import com.android.purebilibili.core.ui.blur.LocalChromeBackdropRecordingAllowed
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import top.yukonga.miuix.kmp.blur.drawBackdrop

class VideoContentBackdropUiTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun cancellingBackKeepsCommentMarkersAlignedAndBothBarsSampleTheUpdatedBody() {
        assumeTrue(Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
        val scale = mutableStateOf(1f)
        val recording = mutableStateOf(true)
        val tint = mutableStateOf(Color.Green)
        val bodyDraws = AtomicInteger()
        rule.setContent {
            CompositionLocalProvider(
                LocalAppThemeConfig provides AppThemeConfig(liquidGlassEnabled = true),
                LocalChromeBackdropRecordingAllowed provides recording.value,
            ) {
                val source = requireNotNull(
                    rememberVideoContentBackdrop(
                        dockVisibility = remember { MutableTransitionState(true) },
                        floatingDock = true,
                        showCommentEntry = true,
                        showQueue = false,
                    ),
                )
                Box(Modifier.size(160.dp).testTag("viewport")) {
                    Box(Modifier.matchParentSize().graphicsLayer {
                        scaleX = scale.value
                        scaleY = scale.value
                    }) {
                        Box(Modifier.matchParentSize().videoContentBackdrop(source).drawBehind {
                            bodyDraws.incrementAndGet()
                            drawRect(tint.value)
                            // 同一评论行左右两端的标记能区分整体缩放和单纯的滚动位移。
                            for (x in listOf(0.1f, 0.9f)) {
                                drawRect(
                                    Color.Red,
                                    Offset(size.width * (x - 0.02f), size.height * 0.73f),
                                    Size(size.width * 0.04f, size.height * 0.04f),
                                )
                            }
                        })
                        for (edge in listOf(Alignment.TopCenter, Alignment.BottomCenter)) {
                            Box(
                                Modifier.align(edge).fillMaxWidth().height(12.dp)
                                    .background(Color.Blue)
                                    .drawBackdrop(source.backdrop, shape = { RectangleShape }, effects = {}),
                            )
                        }
                    }
                }
            }
        }

        fun checkFrame(parentScale: Float, sampling: Boolean) {
            rule.runOnIdle {
                scale.value = parentScale
                recording.value = sampling
            }
            val pixels = rule.onNodeWithTag("viewport").captureToImage().toPixelMap()
            for (x in listOf(0.1f, 0.9f)) {
                val column = (pixels.width * (0.5f + (x - 0.5f) * parentScale)).toInt()
                val row = (pixels.height * (0.5f + 0.25f * parentScale)).toInt()
                assertEquals(Color.Red, pixels[column, row])
            }
            if (sampling) {
                assertEquals(tint.value, pixels[pixels.width / 2, pixels.height / 25])
                assertEquals(tint.value, pixels[pixels.width / 2, pixels.height * 24 / 25])
            }
        }
        checkFrame(1f, true)
        checkFrame(0.8f, false)
        rule.runOnIdle { tint.value = Color.Yellow }
        checkFrame(0.95f, false)
        checkFrame(1f, false)
        checkFrame(1f, true)
        rule.runOnIdle {
            bodyDraws.set(0)
            tint.value = Color.Cyan
        }
        rule.runOnIdle { assertEquals(1, bodyDraws.get()) }
        checkFrame(1f, true)
    }
}
