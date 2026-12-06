package com.android.purebilibili.core.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.testTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import com.android.purebilibili.core.theme.AppUiStyle
import com.android.purebilibili.core.theme.LocalAppUiStyle
import com.android.purebilibili.core.ui.AppListItemStyle
import com.android.purebilibili.core.ui.AppThemeConfig
import com.android.purebilibili.core.ui.LocalAppListItemStyle
import com.android.purebilibili.core.ui.LocalAppThemeConfig
import com.android.purebilibili.core.ui.LocalComponentMotionEnabled
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@SdkSuppress(minSdkVersion = 33)
class LiquidSwitchPreferenceUiRegressionTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun tappingEitherEndOfTheTrackAlternatesPendingChanges() {
        val changes = mutableListOf<Boolean>()
        rule.setContent {
            MaterialTheme {
                CompositionLocalProvider(
                    LocalAppUiStyle provides AppUiStyle.MATERIAL3,
                    LocalAppThemeConfig provides AppThemeConfig(liquidGlassEnabled = true),
                    LocalComponentMotionEnabled provides true,
                ) {
                    AppSwitch(
                        checked = false,
                        onCheckedChange = { changes.add(it) },
                        modifier = Modifier.testTag("standalone-switch"),
                    )
                }
            }
        }

        rule.mainClock.autoAdvance = false
        val control = rule.onNodeWithTag("standalone-switch")
        control.performTouchInput { click(Offset(width - 4.dp.toPx(), center.y)) }
        rule.mainClock.advanceTimeByFrame()
        control.assertIsOn()
        control.performTouchInput { click(Offset(4.dp.toPx(), center.y)) }
        rule.mainClock.advanceTimeByFrame()
        control.assertIsOff()
        rule.runOnIdle { assertEquals(listOf(true, false), changes) }
    }

    @Test
    fun tapCommitsOnBeforeTheThumbFinishesTravelling() {
        val checked = mutableStateOf(false)
        rule.setContent {
            MaterialTheme {
                CompositionLocalProvider(
                    LocalAppUiStyle provides AppUiStyle.MATERIAL3,
                    LocalAppThemeConfig provides AppThemeConfig(liquidGlassEnabled = true),
                    LocalComponentMotionEnabled provides true,
                ) {
                    AppSwitch(
                        checked = checked.value,
                        onCheckedChange = { checked.value = it },
                        modifier = Modifier.testTag("animated-switch"),
                        thumbContent = { Box(Modifier.size(4.dp).testTag("moving-thumb")) },
                    )
                }
            }
        }

        val control = rule.onNodeWithTag("animated-switch")
        val thumb = rule.onNodeWithTag("moving-thumb", useUnmergedTree = true)
        rule.mainClock.autoAdvance = false
        val offPosition = thumb.getBoundsInRoot().left
        control.performTouchInput { click() }
        rule.mainClock.advanceTimeByFrame()
        control.assertIsOn()

        rule.mainClock.advanceTimeBy(80)
        val movingPosition = thumb.getBoundsInRoot().left
        val activeLens = control.captureToImage().toPixelMap()
        rule.mainClock.advanceTimeBy(850)
        control.assertIsOn()
        val onPosition = thumb.getBoundsInRoot().left
        assertTrue("The thumb should be visibly travelling after the toggle", movingPosition > offPosition)
        assertTrue("The thumb should arrive continuously at the on position", movingPosition < onPosition)
        val restingThumb = control.captureToImage().toPixelMap()
        assertTrue(
            "The lens should still be visible after the switch has reached its on position",
            (0 until activeLens.height).any { y ->
                (0 until activeLens.width).any { x -> activeLens[x, y] != restingThumb[x, y] }
            },
        )
    }

    @Test
    fun rowAndSwitchTapsShowOffBeforeSettingsConfirm() {
        val changes = mutableListOf<Pair<String, Boolean>>()
        val rowTitle = "点按整行"
        val switchTitle = "点按开关"
        rule.setContent {
            MaterialTheme {
                CompositionLocalProvider(
                    LocalAppUiStyle provides AppUiStyle.MATERIAL3,
                    LocalAppListItemStyle provides AppListItemStyle.CUSTOM,
                    LocalAppThemeConfig provides AppThemeConfig(liquidGlassEnabled = true),
                    LocalComponentMotionEnabled provides false,
                    LocalLayoutDirection provides LayoutDirection.Ltr,
                ) {
                    Column(Modifier.width(288.dp)) {
                        listOf(rowTitle, switchTitle).forEach { title ->
                            AppSwitchPreference(
                                title = title,
                                checked = true,
                                onCheckedChange = { changes.add(title to it) },
                            )
                        }
                    }
                }
            }
        }

        fun trackStartColor(title: String): Color {
            val inset = with(rule.density) { 72.dp.roundToPx() }
            val pixels = rule.onNodeWithText(title).captureToImage().toPixelMap()
            // Near the start of the track, clear of the thumb until it moves left.
            return pixels[pixels.width - inset, pixels.height / 2]
        }

        val initialColor = trackStartColor(rowTitle)
        rule.onNodeWithText(rowTitle).performTouchInput {
            down(Offset(32.dp.toPx(), center.y))
            up()
        }
        val rowColor = trackStartColor(rowTitle)
        assertNotEquals(initialColor, rowColor)

        rule.onNodeWithText(switchTitle).performTouchInput {
            down(Offset(width - 48.dp.toPx(), center.y))
            up()
        }
        assertEquals(rowColor, trackStartColor(switchTitle))
        rule.runOnIdle { assertEquals(listOf(rowTitle to false, switchTitle to false), changes) }
    }

    @Test
    fun tapWithSmallHorizontalDriftAcrossTrackEdgeTogglesOnce() {
        val checked = mutableStateOf(false)
        val changes = mutableListOf<Boolean>()
        rule.setContent {
            MaterialTheme {
                CompositionLocalProvider(
                    LocalAppUiStyle provides AppUiStyle.MATERIAL3,
                    LocalAppListItemStyle provides AppListItemStyle.CUSTOM,
                    LocalAppThemeConfig provides AppThemeConfig(liquidGlassEnabled = true),
                    LocalComponentMotionEnabled provides false,
                    LocalLayoutDirection provides LayoutDirection.Ltr,
                ) {
                    Box(Modifier.width(288.dp)) {
                        AppSwitchPreference(
                            title = "定时深色模式",
                            checked = checked.value,
                            onCheckedChange = {
                                changes.add(it)
                                checked.value = it
                            },
                        )
                    }
                }
            }
        }

        val preference = rule.onNodeWithText("定时深色模式")
        preference.performTouchInput {
            val trackEnd = width - 16.dp.roundToPx()
            val drift = viewConfiguration.touchSlop / 4f
            down(Offset(trackEnd - drift, center.y))
            moveTo(Offset(trackEnd + drift, center.y))
            up()
        }
        preference.assertIsOn()
        rule.runOnIdle { assertEquals(listOf(true), changes) }
    }

    @Test
    fun tapWithHorizontalJitterPastTouchSlopStillTogglesOnce() {
        val checked = mutableStateOf(false)
        val changes = mutableListOf<Boolean>()
        rule.setContent {
            MaterialTheme {
                CompositionLocalProvider(
                    LocalAppUiStyle provides AppUiStyle.MATERIAL3,
                    LocalAppListItemStyle provides AppListItemStyle.CUSTOM,
                    LocalAppThemeConfig provides AppThemeConfig(liquidGlassEnabled = true),
                    LocalComponentMotionEnabled provides false,
                    LocalLayoutDirection provides LayoutDirection.Ltr,
                ) {
                    Box(Modifier.width(288.dp)) {
                        AppSwitchPreference(
                            title = "抖动点按开关",
                            checked = checked.value,
                            onCheckedChange = {
                                changes.add(it)
                                checked.value = it
                            },
                        )
                    }
                }
            }
        }

        val preference = rule.onNodeWithText("抖动点按开关")
        // 关闭状态下向左轻微抖动略超 touchSlop，仍应触发开启
        preference.performTouchInput {
            val switchCenterX = width - 48.dp.toPx()
            val jitterPastSlop = viewConfiguration.touchSlop + 2.dp.toPx()
            down(Offset(switchCenterX, center.y))
            moveTo(Offset(switchCenterX - jitterPastSlop, center.y))
            up()
        }
        preference.assertIsOn()

        // 开启状态下向左轻拨略超 touchSlop（未满半程）松手，仍应触发关闭
        preference.performTouchInput {
            val switchCenterX = width - 48.dp.toPx()
            val jitterPastSlop = viewConfiguration.touchSlop + 1.dp.toPx()
            down(Offset(switchCenterX, center.y))
            moveTo(Offset(switchCenterX - jitterPastSlop, center.y))
            up()
        }
        preference.assertIsOff()

        // 拖出后再拉回原侧松手，应取消切换并保持关闭
        preference.performTouchInput {
            val switchCenterX = width - 48.dp.toPx()
            down(Offset(switchCenterX, center.y))
            moveTo(Offset(switchCenterX + 16.dp.toPx(), center.y))
            moveTo(Offset(switchCenterX, center.y))
            up()
        }
        preference.assertIsOff()
        rule.runOnIdle { assertEquals(listOf(true, false), changes) }
    }
}
