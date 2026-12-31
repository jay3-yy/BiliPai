package com.android.purebilibili.feature.profile

import kotlin.test.Test
import kotlin.test.assertEquals

class ProfileModuleCustomizationPolicyTest {

    @Test
    fun `parseProfileLayoutCustomization deduplicates skips unknown ids and appends missing modules`() {
        val parsed = parseProfileLayoutCustomization(
            dashboardOrderRaw = "personal_recap,unknown,personal_recap,quick_shortcuts",
            hiddenDashboardRaw = "annual_report,invalid",
            homeOrderRaw = "services,coin_videos,unknown",
            hiddenHomeRaw = "like_videos,unknown",
        )

        assertEquals(
            listOf(
                ProfileDashboardModule.PERSONAL_RECAP,
                ProfileDashboardModule.QUICK_SHORTCUTS,
                ProfileDashboardModule.ANNUAL_REPORT,
                ProfileDashboardModule.FAVORITE_SHORTCUTS,
            ),
            parsed.dashboardOrder,
        )
        assertEquals(setOf(ProfileDashboardModule.ANNUAL_REPORT), parsed.hiddenDashboardModules)
        assertEquals(
            listOf(
                ProfileHomeModule.SERVICES,
                ProfileHomeModule.COIN_VIDEOS,
                ProfileHomeModule.BANGUMI,
                ProfileHomeModule.LIKE_VIDEOS,
                ProfileHomeModule.CONTRIBUTIONS,
            ),
            parsed.homeOrder,
        )
        assertEquals(setOf(ProfileHomeModule.LIKE_VIDEOS), parsed.hiddenHomeModules)
        assertEquals(2, parsed.hiddenCount)
    }

    @Test
    fun `moveProfileDashboardModule and moveProfileHomeModule clamp at bounds`() {
        val moved = moveProfileDashboardModule(
            ProfileDashboardModule.entries,
            ProfileDashboardModule.ANNUAL_REPORT,
            -1,
        )
        assertEquals(ProfileDashboardModule.ANNUAL_REPORT, moved.first())
        assertEquals(moved, moveProfileDashboardModule(moved, ProfileDashboardModule.ANNUAL_REPORT, -1))

        val movedHome = moveProfileHomeModule(
            ProfileHomeModule.entries,
            ProfileHomeModule.SERVICES,
            1,
        )
        assertEquals(ProfileHomeModule.entries, movedHome)
    }

    @Test
    fun `moveProfileDashboardModuleTo and moveProfileHomeModuleTo handle multi-step moves and bounds`() {
        val dashMoved = moveProfileDashboardModuleTo(
            ProfileDashboardModule.entries,
            ProfileDashboardModule.entries.lastIndex,
            0,
        )
        assertEquals(ProfileDashboardModule.FAVORITE_SHORTCUTS, dashMoved.first())
        assertEquals(dashMoved, moveProfileDashboardModuleTo(dashMoved, 99, 0))
        assertEquals(
            ProfileDashboardModule.FAVORITE_SHORTCUTS,
            moveProfileDashboardModuleTo(dashMoved, 0, 99).last(),
        )

        val homeMoved = moveProfileHomeModuleTo(
            ProfileHomeModule.entries,
            0,
            ProfileHomeModule.entries.lastIndex,
        )
        assertEquals(ProfileHomeModule.BANGUMI, homeMoved.last())
        assertEquals(homeMoved, moveProfileHomeModuleTo(homeMoved, -1, 2))
        assertEquals(
            ProfileHomeModule.BANGUMI,
            moveProfileHomeModuleTo(homeMoved, homeMoved.lastIndex, -5).first(),
        )
    }

    @Test
    fun `applyProfileHomeSectionCustomization reorders and hides only requested sections while keeping favorites`() {
        val available = listOf(
            ProfileSpaceHomeSection.FAVORITES,
            ProfileSpaceHomeSection.BANGUMI,
            ProfileSpaceHomeSection.COIN_VIDEOS,
            ProfileSpaceHomeSection.LIKE_VIDEOS,
            ProfileSpaceHomeSection.SERVICES,
        )
        val customization = ProfileLayoutCustomization(
            homeOrder = listOf(
                ProfileHomeModule.SERVICES,
                ProfileHomeModule.COIN_VIDEOS,
                ProfileHomeModule.BANGUMI,
                ProfileHomeModule.LIKE_VIDEOS,
                ProfileHomeModule.CONTRIBUTIONS,
            ),
            hiddenHomeModules = setOf(ProfileHomeModule.BANGUMI, ProfileHomeModule.LIKE_VIDEOS),
        )

        assertEquals(
            listOf(
                ProfileSpaceHomeSection.FAVORITES,
                ProfileSpaceHomeSection.SERVICES,
                ProfileSpaceHomeSection.COIN_VIDEOS,
            ),
            applyProfileHomeSectionCustomization(available, customization),
        )
    }

    @Test
    fun `quick shortcuts and profile tabs support parsing serialization reordering hiding and hiddenCount`() {
        val parsed = parseProfileLayoutCustomization(
            dashboardOrderRaw = null,
            hiddenDashboardRaw = "annual_report",
            homeOrderRaw = null,
            hiddenHomeRaw = null,
            quickShortcutOrderRaw = "watch_later,unknown,history,watch_later",
            hiddenQuickShortcutsRaw = "subscriptions,bad",
            tabOrderRaw = "contribution,unknown,home,dynamic",
            hiddenTabsRaw = "bangumi,favorite,invalid",
        )

        assertEquals(
            listOf(
                ProfileQuickShortcut.WATCH_LATER,
                ProfileQuickShortcut.HISTORY,
                ProfileQuickShortcut.OFFLINE_CACHE,
                ProfileQuickShortcut.SUBSCRIPTIONS,
            ),
            parsed.quickShortcutOrder,
        )
        assertEquals(setOf(ProfileQuickShortcut.SUBSCRIPTIONS), parsed.hiddenQuickShortcuts)
        assertEquals(
            listOf(
                ProfileQuickShortcut.WATCH_LATER,
                ProfileQuickShortcut.HISTORY,
                ProfileQuickShortcut.OFFLINE_CACHE,
            ),
            resolveVisibleProfileQuickShortcuts(parsed),
        )
        assertEquals(
            "watch_later,history,offline_cache,subscriptions",
            serializeProfileQuickShortcutOrder(parsed.quickShortcutOrder),
        )
        assertEquals("subscriptions", serializeProfileQuickShortcutHidden(parsed.hiddenQuickShortcuts))

        assertEquals(
            listOf(
                ProfileSpaceMainTab.CONTRIBUTION,
                ProfileSpaceMainTab.HOME,
                ProfileSpaceMainTab.DYNAMIC,
                ProfileSpaceMainTab.FAVORITE,
                ProfileSpaceMainTab.BANGUMI,
            ),
            parsed.tabOrder,
        )
        assertEquals(
            listOf(
                ProfileSpaceMainTab.CONTRIBUTION,
                ProfileSpaceMainTab.HOME,
                ProfileSpaceMainTab.DYNAMIC,
            ),
            resolveVisibleProfileSpaceTabs(parsed).map { it.tab },
        )
        assertEquals(
            "contribution,home,dynamic,favorite,bangumi",
            serializeProfileTabOrder(parsed.tabOrder),
        )
        assertEquals("favorite,bangumi", serializeProfileTabHidden(parsed.hiddenTabs))
        assertEquals(4, parsed.hiddenCount)

        val movedShortcut = moveProfileQuickShortcutTo(ProfileQuickShortcut.entries, 3, 0)
        assertEquals(ProfileQuickShortcut.WATCH_LATER, movedShortcut.first())
        assertEquals(
            ProfileQuickShortcut.OFFLINE_CACHE,
            moveProfileQuickShortcut(ProfileQuickShortcut.entries, ProfileQuickShortcut.OFFLINE_CACHE, 2)[2],
        )

        val movedTab = moveProfileTabTo(ProfileSpaceMainTab.entries, 4, 0)
        assertEquals(ProfileSpaceMainTab.BANGUMI, movedTab.first())
        assertEquals(
            ProfileSpaceMainTab.DYNAMIC,
            moveProfileTab(ProfileSpaceMainTab.entries, ProfileSpaceMainTab.DYNAMIC, -1).first(),
        )

        val allTabsHidden = parsed.copy(hiddenTabs = ProfileSpaceMainTab.entries.toSet())
        assertEquals(emptyList(), resolveVisibleProfileSpaceTabs(allTabsHidden))
    }
}
