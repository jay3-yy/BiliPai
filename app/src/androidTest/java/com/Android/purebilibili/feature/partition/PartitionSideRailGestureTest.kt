package com.android.purebilibili.feature.partition

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.store.BottomBarLiquidGlassPreset
import com.android.purebilibili.core.ui.AppSemanticIconFamily
import com.android.purebilibili.core.ui.LocalComponentMotionEnabled
import com.android.purebilibili.feature.home.components.resolveLiquidGlassTuning
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class PartitionSideRailGestureTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun draggingGlassIndicatorSelectsAdjacentPartition() {
        val partitions = partitionTabs.take(3)
        val selected = mutableStateOf(partitions.first())

        rule.setContent {
            MaterialTheme {
                CompositionLocalProvider(LocalComponentMotionEnabled provides false) {
                    PartitionSideRail(
                        partitions = partitions,
                        selectedId = selected.value.id,
                        labelMode = 0,
                        iconFamily = AppSemanticIconFamily.MATERIAL,
                        modifier = Modifier.size(width = 72.dp, height = 216.dp).testTag("partitionRail"),
                        contentPadding = PaddingValues(4.dp),
                        liquidGlassIndicatorEnabled = true,
                        liquidGlassPreset = BottomBarLiquidGlassPreset.BILIPAI_TUNED,
                        liquidGlassTuning = resolveLiquidGlassTuning(progress = 0.5f),
                        videoListPush = remember { mutableStateOf<(() -> Float)?>(null) },
                        onPartitionSelected = { selected.value = it },
                    )
                }
            }
        }

        rule.onNodeWithTag("partitionRail").performTouchInput {
            swipe(
                start = Offset(width * 0.5f, height * 0.15f),
                end = Offset(width * 0.5f, height * 0.47f),
            )
        }

        rule.runOnIdle {
            assertEquals(partitions[1], selected.value)
        }
    }
}
