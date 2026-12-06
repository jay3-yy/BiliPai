package com.android.purebilibili.core.ui.common

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.purebilibili.core.theme.AppUiStyle
import com.android.purebilibili.core.theme.LocalAppUiStyle
import com.android.purebilibili.core.ui.AppThemeConfig
import com.android.purebilibili.core.ui.LocalAppThemeConfig
import com.android.purebilibili.core.ui.components.AppHorizontalPager
import com.android.purebilibili.feature.home.homeHeroCarouselDrawerGesture
import com.android.purebilibili.feature.home.homeNativePagerDrawerGesture
import com.android.purebilibili.feature.home.HomeCategoryPager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HomeNestedPagerGestureTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun miuixCarouselKeepsTouchWhenHomePagerYields() = checkNestedPaging(AppUiStyle.MIUIX)

    @Test
    fun materialCarouselKeepsTouchWhenHomePagerYields() = checkNestedPaging(AppUiStyle.MATERIAL3)

    @Test
    fun glassCarouselHandsOffItsFirstPageToTheDrawer() =
        checkNestedPaging(AppUiStyle.MIUIX, glassEnabled = true)

    @Test
    fun nativePagerLeavesTheCarouselAndVerticalFeedInControlOfTheirGestures() =
        checkNestedPaging(AppUiStyle.MATERIAL3, nativeHome = true)

    @Test
    fun nativePagerKeepsMiuixCarouselGestures() = checkNestedPaging(AppUiStyle.MIUIX, nativeHome = true)

    @Test
    fun materialPopularPagerHandsEdgeSwipesToHome() =
        checkPopularPagerBoundaries(AppUiStyle.MATERIAL3, glassEnabled = false)

    @Test
    fun glassPopularPagerHandsEdgeSwipesToHomeOnMiuix() =
        checkPopularPagerBoundaries(AppUiStyle.MIUIX, glassEnabled = true)

    @Test
    fun materialDrawerAcceptsTheNextSwipeWhileTheFirstPageIsSettling() =
        checkDrawerHandoffDuringSettle(AppUiStyle.MATERIAL3, glassEnabled = false)

    @Test
    fun glassDrawerAcceptsTheNextSwipeWhileTheFirstPageIsSettling() =
        checkDrawerHandoffDuringSettle(AppUiStyle.MIUIX, glassEnabled = true)

    private fun checkDrawerHandoffDuringSettle(style: AppUiStyle, glassEnabled: Boolean) {
        lateinit var home: PagerState
        var drawerOpens = 0
        rule.setContent {
            CompositionLocalProvider(
                LocalAppUiStyle provides style,
                LocalAppThemeConfig provides AppThemeConfig(liquidGlassEnabled = glassEnabled),
            ) {
                home = rememberPagerState(initialPage = 1) { 2 }
                HomeCategoryPager(
                    state = home,
                    userScrollEnabled = false,
                    useNativeGestures = false,
                    modifier = Modifier.fillMaxSize().testTag("homePager").verticalPriorityHorizontalPagerSwipe(
                        state = home,
                        horizontalLockSlopMultiplier = HOME_PAGER_HORIZONTAL_LOCK_SLOP_MULTIPLIER,
                        onEdgeBackwardSwipe = {
                            drawerOpens++
                            true
                        },
                    ),
                ) { Box(Modifier.fillMaxSize()) }
            }
        }

        val pager = rule.onNodeWithTag("homePager")
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
        try {
            pager.performTouchInput {
                down(Offset(width * 0.1f, center.y))
                moveBy(Offset(width * 0.7f, 0f), delayMillis = 180)
                up()
            }
            rule.runOnIdle {
                assertEquals(0, home.currentPage)
                assertTrue(home.isScrollInProgress)
                assertTrue(home.canScrollBackward)
                assertEquals(0, drawerOpens)
            }

            pager.performTouchInput { swipeRight() }
            rule.runOnIdle {
                assertEquals(1, drawerOpens)
                assertEquals(0, home.settledPage)
                assertFalse(home.canScrollBackward)
            }
        } finally {
            rule.mainClock.autoAdvance = true
        }

        // A swipe starting on a neighboring tab may reach the boundary without opening the drawer.
        rule.runOnIdle { home.requestScrollToPage(1, pageOffsetFraction = -0.4f) }
        rule.runOnIdle { assertEquals(1, home.currentPage) }
        pager.performTouchInput { swipeRight(startX = width * 0.05f, endX = width * 0.95f) }
        rule.runOnIdle {
            assertEquals(0, home.settledPage)
            assertEquals(1, drawerOpens)
        }
    }

    private fun checkPopularPagerBoundaries(style: AppUiStyle, glassEnabled: Boolean) {
        lateinit var home: PagerState
        lateinit var popular: PagerState
        rule.setContent {
            CompositionLocalProvider(
                LocalAppUiStyle provides style,
                LocalAppThemeConfig provides AppThemeConfig(liquidGlassEnabled = glassEnabled),
            ) {
                home = rememberPagerState(initialPage = 1) { 3 }
                popular = rememberPagerState { 2 }
                HomeCategoryPager(
                    state = home,
                    userScrollEnabled = false,
                    useNativeGestures = false,
                    modifier = Modifier.fillMaxSize().verticalPriorityHorizontalPagerSwipe(
                        state = home,
                        horizontalLockSlopMultiplier = HOME_PAGER_HORIZONTAL_LOCK_SLOP_MULTIPLIER,
                    ),
                ) { page ->
                    if (page == 1) {
                        AppHorizontalPager(
                            state = popular,
                            userScrollEnabled = false,
                            modifier = Modifier.fillMaxSize().verticalPriorityHorizontalPagerSwipe(
                                state = popular,
                                yieldAtPageBoundary = true,
                            ),
                        ) { subPage ->
                            Box(Modifier.fillMaxSize().testTag("popular_$subPage"))
                        }
                    } else {
                        Box(Modifier.fillMaxSize().testTag("home_$page"))
                    }
                }
            }
        }

        rule.onNodeWithTag("popular_0").performTouchInput { swipeRight() }
        rule.runOnIdle { assertEquals(0, home.settledPage) }

        rule.onNodeWithTag("home_0").performTouchInput { swipeLeft() }
        rule.onNodeWithTag("popular_0").performTouchInput { swipeLeft() }
        rule.runOnIdle {
            assertEquals(1, home.settledPage)
            assertEquals(1, popular.settledPage)
        }

        rule.onNodeWithTag("popular_1").performTouchInput { swipeLeft() }
        rule.runOnIdle { assertEquals(2, home.settledPage) }
    }

    private fun checkNestedPaging(
        style: AppUiStyle,
        nativeHome: Boolean = false,
        glassEnabled: Boolean = false,
    ) {
        lateinit var home: PagerState
        lateinit var hero: PagerState
        lateinit var feed: LazyListState
        var touchSlop = 0f
        var shortFlingDistance = 0f
        var clicks = 0
        var drawerOpens = 0
        rule.setContent {
            CompositionLocalProvider(
                LocalAppUiStyle provides style,
                LocalAppThemeConfig provides AppThemeConfig(liquidGlassEnabled = glassEnabled),
            ) {
                home = rememberPagerState { 2 }
                hero = rememberPagerState { 3 }
                feed = rememberLazyListState(initialFirstVisibleItemIndex = 20)
                touchSlop = LocalViewConfiguration.current.touchSlop
                shortFlingDistance = touchSlop * HOME_PAGER_HORIZONTAL_LOCK_SLOP_MULTIPLIER +
                    with(LocalDensity.current) { 10.dp.toPx() }
                val heroPointerActive = remember { mutableStateOf(false) }
                val gesture = if (nativeHome) {
                    Modifier.homeNativePagerDrawerGesture(
                        canStart = { home.settledPage == 0 && !home.isScrollInProgress },
                        isAtStart = { !home.canScrollBackward },
                        shouldYield = { heroPointerActive.value },
                        onOpen = { drawerOpens++ },
                    )
                } else {
                    Modifier.verticalPriorityHorizontalPagerSwipe(
                        state = home,
                        horizontalLockSlopMultiplier = HOME_PAGER_HORIZONTAL_LOCK_SLOP_MULTIPLIER,
                        shouldYield = { heroPointerActive.value },
                    )
                }
                HomeCategoryPager(
                    state = home,
                    userScrollEnabled = nativeHome,
                    useNativeGestures = nativeHome,
                    modifier = Modifier.fillMaxSize().then(gesture),
                ) { page ->
                    if (page == 0) {
                        Column(Modifier.fillMaxSize()) {
                            Box(
                                Modifier.fillMaxWidth().height(160.dp).homeHeroCarouselDrawerGesture(hero) {
                                    drawerOpens++
                                    true
                                }.pointerInput(Unit) {
                                    awaitEachGesture {
                                        awaitFirstDown(false, PointerEventPass.Initial)
                                        heroPointerActive.value = true
                                        try {
                                            do {
                                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                            } while (event.changes.any { it.pressed })
                                        } finally {
                                            heroPointerActive.value = false
                                        }
                                    }
                                },
                            ) {
                                AppHorizontalPager(state = hero, modifier = Modifier.fillMaxSize()) {
                                    Box(Modifier.fillMaxSize().testTag("hero_$it").clickable { clicks++ })
                                }
                            }
                            LazyColumn(Modifier.fillMaxSize().testTag("feed"), state = feed) {
                                items(80) {
                                    Box(Modifier.fillMaxWidth().height(48.dp).clickable { clicks++ })
                                }
                            }
                        }
                    } else Box(Modifier.fillMaxSize())
                }
            }
        }

        // Hold the carousel touch across frames to exercise the full pointer cycle.
        rule.onNodeWithTag("hero_0").performTouchInput { down(center) }
        rule.waitForIdle()
        rule.onNodeWithTag("hero_0").performTouchInput { up() }
        rule.runOnIdle { assertEquals(1, clicks) }

        rule.onNodeWithTag("hero_0").performTouchInput {
            down(Offset(width * 0.85f, height * 0.5f))
        }
        rule.waitForIdle()
        rule.onNodeWithTag("hero_0").performTouchInput {
            moveTo(Offset(width * 0.15f, height * 0.5f), 300)
            up()
        }
        rule.runOnIdle {
            assertEquals(1, hero.currentPage)
            assertEquals(0, home.currentPage)
            assertEquals(1, clicks)
        }

        rule.onNodeWithTag("feed").performTouchInput {
            val start = Offset(width * 0.75f, height * 0.2f)
            down(start)
            moveTo(start + Offset(-touchSlop * 1.25f, touchSlop * 0.25f))
            moveTo(start + Offset(-touchSlop * 1.25f, touchSlop * 2f))
            moveTo(Offset(width * 0.4f, height * 0.8f), 200)
            up()
        }
        rule.runOnIdle {
            assertTrue(feed.firstVisibleItemIndex < 20)
            assertEquals(0, home.settledPage)
            assertEquals(1, clicks)
            assertEquals(0, drawerOpens)
        }

        if (nativeHome) {
            rule.onNodeWithTag("feed").performTouchInput {
                val start = center
                down(start)
                for (step in 1..4) {
                    moveTo(start + Offset(shortFlingDistance * step / 4, 0f), delayMillis = 8)
                }
                up()
            }
            rule.runOnIdle {
                assertEquals(1, drawerOpens)
                assertEquals(0, home.settledPage)
            }
            rule.onNodeWithTag("feed").performTouchInput { swipeRight() }
            rule.runOnIdle {
                assertEquals(2, drawerOpens)
                assertEquals(0, home.settledPage)
            }
        }

        val drawerOpensBeforeHeroSwipe = rule.runOnIdle { drawerOpens }
        rule.onNodeWithTag("hero_1").performTouchInput { swipeRight() }
        rule.runOnIdle {
            assertEquals(0, hero.settledPage)
            assertEquals(drawerOpensBeforeHeroSwipe, drawerOpens)
        }
        rule.onNodeWithTag("hero_0").performTouchInput { swipeRight() }
        rule.runOnIdle {
            assertEquals(0, hero.settledPage)
            assertEquals(0, home.settledPage)
            assertEquals(drawerOpensBeforeHeroSwipe + 1, drawerOpens)
            assertEquals(1, clicks)
        }

        // Outside the carousel, the home categories must still accept horizontal swipes.
        rule.onNodeWithTag("feed").performTouchInput { swipeLeft() }
        rule.runOnIdle { assertEquals(1, home.currentPage) }
    }
}
