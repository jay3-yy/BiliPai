package com.android.purebilibili.feature.home

import android.view.View
import android.view.ViewConfiguration
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.width
import com.android.purebilibili.core.theme.AppUiStyle
import com.android.purebilibili.core.theme.LocalAppUiStyle
import com.android.purebilibili.core.ui.AppThemeConfig
import com.android.purebilibili.core.ui.ProvideAppThemeConfig
import com.android.purebilibili.core.ui.components.AppGlassMenuPresenter
import com.android.purebilibili.core.ui.components.AppGlassMenuRequest
import com.android.purebilibili.core.ui.components.LocalAppGlassMenuPresenter
import com.android.purebilibili.core.ui.components.LocalPageImageLoadingAllowed
import com.android.purebilibili.data.model.response.Owner
import com.android.purebilibili.data.model.response.VideoItem
import com.android.purebilibili.feature.home.components.cards.ElegantVideoCard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import top.yukonga.miuix.kmp.theme.MiuixTheme

class HomeVideoCardMenuTest {
    @get:Rule val rule = createComposeRule()

    @Test fun materialMenuDispatchesAndReopens() = checkNativeMenu(AppUiStyle.MATERIAL3)
    @Test fun miuixMenuDispatchesAndReopens() = checkNativeMenu(AppUiStyle.MIUIX)

    private fun checkNativeMenu(style: AppUiStyle) {
        var watchLater = 0
        var dismissed = 0
        var navigated = 0
        rule.setContent {
            CompositionLocalProvider(
                LocalAppUiStyle provides style,
                LocalPageImageLoadingAllowed provides false,
            ) {
                ProvideAppThemeConfig(AppThemeConfig(liquidGlassEnabled = false)) {
                    MiuixTheme {
                        MaterialTheme {
                            Box(Modifier.width(240.dp).testTag("menu_card")) {
                                ElegantVideoCard(
                                    video = VideoItem(bvid = "BV_menu", title = "菜单测试", owner = Owner(name = "UP")),
                                    index = 0,
                                    animationEnabled = false,
                                    transitionEnabled = false,
                                    onWatchLater = { watchLater++ },
                                    onDismiss = { dismissed++ },
                                    onClick = { _, _ -> navigated++ },
                                )
                            }
                        }
                    }
                }
            }
        }
        rule.onNodeWithText("稍后再看").assertDoesNotExist()
        val card = rule.onNodeWithTag("menu_card").getUnclippedBoundsInRoot()
        val overflow = rule.onNodeWithContentDescription("更多操作").getUnclippedBoundsInRoot()
        assertTrue(overflow.left.value > card.left.value + card.width.value / 2f)
        rule.onNodeWithContentDescription("更多操作").performClick()
        rule.onNodeWithText("稍后再看").performClick()
        rule.runOnIdle { assertEquals(1, watchLater) }
        rule.onNodeWithText("稍后再看").assertDoesNotExist()
        rule.onNodeWithContentDescription("更多操作").performClick()
        rule.onNodeWithText("不感兴趣").performClick()
        rule.runOnIdle {
            assertEquals(1, dismissed)
            assertEquals(0, navigated)
        }
    }

    @Test
    fun glassMenuWaitsForReleaseAndLetsADeferredDragScroll() {
        val requests = mutableListOf<AppGlassMenuRequest>()
        val scrollState = ScrollState(0)
        rule.setContent {
            val view = LocalView.current
            val presenter = remember(view) {
                object : AppGlassMenuPresenter {
                    override val ownerView: View = view
                    override fun show(owner: Any, request: AppGlassMenuRequest) { requests.add(request) }
                    override fun dismiss(owner: Any) = Unit
                }
            }
            CompositionLocalProvider(
                LocalPageImageLoadingAllowed provides false,
                LocalAppGlassMenuPresenter provides presenter,
            ) {
                ProvideAppThemeConfig(AppThemeConfig(liquidGlassEnabled = true)) {
                    MaterialTheme {
                        Column(Modifier.width(240.dp).height(260.dp).verticalScroll(scrollState)) {
                            ElegantVideoCard(
                                video = VideoItem(bvid = "BV_glass_menu", title = "菜单测试", owner = Owner(name = "UP")),
                                index = 0,
                                animationEnabled = false,
                                transitionEnabled = false,
                                onDismiss = {},
                                onClick = { _, _ -> },
                            )
                            Spacer(Modifier.height(400.dp))
                        }
                    }
                }
            }
        }
        rule.runOnIdle { assertEquals(0, requests.size) }
        val overflow = rule.onNodeWithContentDescription("更多操作")
        val holdTime = ViewConfiguration.getTapTimeout().toLong() + 32L
        overflow.performTouchInput { down(center) }
        rule.mainClock.advanceTimeBy(holdTime)
        rule.runOnIdle { assertEquals(0, requests.size) }
        overflow.performTouchInput { advanceEventTime(holdTime); up() }
        rule.waitUntil { requests.size == 1 }
        rule.runOnIdle {
            assertNotNull(requests.last().sourceLayer)
            assertNotNull(requests.last().anchor())
            requests.last().onDismissRequest()
        }
        rule.waitForIdle()
        overflow.performClick()
        rule.waitUntil { requests.size == 2 }
        rule.runOnIdle {
            assertNotNull(requests.last().sourceLayer)
            requests.last().onDismissRequest()
        }
        overflow.performTouchInput { down(center) }
        rule.mainClock.advanceTimeBy(holdTime)
        overflow.performTouchInput {
            advanceEventTime(holdTime)
            moveBy(Offset(0f, -64f))
            moveBy(Offset(0f, -64f))
            up()
        }
        rule.runOnIdle {
            assertTrue(scrollState.value > 0)
            assertEquals(2, requests.size)
        }
    }
}
