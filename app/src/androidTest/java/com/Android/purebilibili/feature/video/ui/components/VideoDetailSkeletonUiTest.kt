package com.android.purebilibili.feature.video.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class VideoDetailSkeletonUiTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun phoneAndTabletReserveSevenActionsWithoutDuplicatingTheTitle() {
        val tablet = mutableStateOf(false)
        val title = "窄窗口里的长标题应当保留两行空间，交接时只显示一份文字"
        rule.setContent {
            MaterialTheme(colorScheme = lightColorScheme(
                surface = Color.White, onSurface = Color.Black, background = Color.White,
            )) {
                CompositionLocalProvider(LocalVideoDetailLoadingTitle provides title) {
                    Box(Modifier.size(300.dp, 400.dp).background(Color.White).testTag("detail")) {
                        if (tablet.value) VideoDetailInfoPaneSkeleton()
                        else VideoDetailSkeleton(showRelatedSkeleton = false)
                    }
                }
            }
        }
        for (useTablet in listOf(false, true)) {
            rule.runOnIdle { tablet.value = useTablet }
            rule.onNodeWithText(title).assertDoesNotExist()
            val pixels = rule.onNodeWithTag("detail").captureToImage().toPixelMap()
            // 数横向独立色块，允许不同密度、行高和圆角。操作行是最密的一行。
            val maxBlocks = (0 until pixels.height).maxOf { y ->
                var inside = false
                var count = 0
                for (x in 0 until pixels.width) {
                    val filled = pixels[x, y].red < 0.96f
                    if (filled && !inside) count++
                    inside = filled
                }
                count
            }
            assertEquals(7, maxBlocks)
        }
    }
}
