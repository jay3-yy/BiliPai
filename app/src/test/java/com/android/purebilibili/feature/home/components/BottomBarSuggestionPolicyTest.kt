package com.android.purebilibili.feature.home.components

import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.store.BottomBarSearchLayoutMode
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BottomBarSuggestionPolicyTest {

    @Test
    fun `suggestion follows toggle expanded state and non blank query`() {
        assertTrue(
            shouldShowBottomBarSuggestions(
                suggestionEnabled = true,
                expanded = true,
                query = "129",
                dismissed = false,
            )
        )
        assertFalse(
            shouldShowBottomBarSuggestions(
                suggestionEnabled = false,
                expanded = true,
                query = "129",
                dismissed = false,
            )
        )
        assertFalse(
            shouldShowBottomBarSuggestions(
                suggestionEnabled = true,
                expanded = false,
                query = "129",
                dismissed = false,
            )
        )
        assertFalse(
            shouldShowBottomBarSuggestions(
                suggestionEnabled = true,
                expanded = true,
                query = "   ",
                dismissed = false,
            )
        )
        assertFalse(
            shouldShowBottomBarSuggestions(
                suggestionEnabled = true,
                expanded = true,
                query = "129",
                dismissed = true,
            )
        )
    }

    @Test
    fun `FULL_DOCK capsule expansion still enables suggestion gate`() {
        // 真机 bug 核心回归：联想展开判据不得被 HOME_AND_SEARCH 布局模式绑架。
        val gateExpanded = resolveBottomBarSuggestionGateExpanded(
            effectiveExpanded = true,
            searchLayoutMode = BottomBarSearchLayoutMode.FULL_DOCK,
        )
        assertTrue(gateExpanded)
        assertTrue(
            shouldShowBottomBarSuggestions(
                suggestionEnabled = true,
                expanded = gateExpanded,
                query = "原神",
                dismissed = false,
            )
        )
        // 视觉展开态在 FULL_DOCK 下依旧为 false，保证胶囊外形不回归；
        // 但它不再决定联想是否显示。
        assertFalse(
            resolveBiliPaiBottomBarSearchFieldExpanded(
                searchExpanded = true,
                searchLayoutMode = BottomBarSearchLayoutMode.FULL_DOCK,
            )
        )
        assertTrue(
            resolveBiliPaiBottomBarSearchFieldExpanded(
                searchExpanded = true,
                searchLayoutMode = BottomBarSearchLayoutMode.HOME_AND_SEARCH,
            )
        )
        assertFalse(
            resolveBottomBarSuggestionGateExpanded(
                effectiveExpanded = false,
                searchLayoutMode = BottomBarSearchLayoutMode.FULL_DOCK,
            )
        )
    }

    @Test
    fun `suggestion gate is wired to effective expansion not visual expansion`() {
        val bottomBar = loadSource(
            "app/src/main/java/com/android/purebilibili/feature/home/components/BottomBar.kt"
        )
        val slotCall = bottomBar
            .substringAfter("BiliPaiBottomBarSearchSlot(")
            .substringBefore("shape = resolveSharedBottomBarCapsuleShape()")
        assertTrue(
            slotCall.contains("suggestionExpanded = suggestionExpanded"),
            "slot call must pass the effective-expansion gate",
        )
        assertTrue(
            slotCall.contains("expanded = visualSearchExpanded"),
            "capsule visuals must still use the layout-aware expansion",
        )
        val slotBody = bottomBar.substringAfter("private fun BiliPaiBottomBarSearchSlot(")
        val gateSection = slotBody.substringBefore("LaunchedEffect(query)")
        assertTrue(
            gateSection.contains("expanded = suggestionExpanded"),
            "shouldShowBottomBarSuggestions must use suggestionExpanded",
        )
    }

    @Test
    fun `inline fallback keeps clipped surface inside a non clipping overflow box`() {
        val bottomBar = loadSource(
            "app/src/main/java/com/android/purebilibili/feature/home/components/BottomBar.kt"
        )
        val inline = bottomBar
            .substringAfter("private fun BottomBarSuggestionInline(")
            .substringBefore("private fun BiliPaiBottomBarSearchCapsule(")
        val layoutIndex = inline.indexOf("layout(placeable.width, 0)")
        val surfaceIndex = inline.indexOf("AppSurface(")
        assertTrue(layoutIndex >= 0 && surfaceIndex >= 0)
        assertTrue(
            layoutIndex < surfaceIndex,
            "zero-height negative placement must wrap AppSurface, not be applied to it",
        )
        assertTrue(inline.contains("maxHeight = maxHeightPx"))
    }

    @Test
    fun `anchor places popup bottom above capsule after host overlap and height`() {
        val capsuleTop = 1800f
        val gapPx = 36f
        val overlapPx = 24f
        val popupHeightPx = 960f
        val anchor = resolveBottomBarSuggestionAnchor(
            capsuleLeft = 100f,
            capsuleTop = capsuleTop,
            capsuleRight = 900f,
            gapPx = gapPx,
            overlapPx = overlapPx,
            popupHeightPx = popupHeightPx,
        )

        assertEquals(100f, anchor.left)
        assertEquals(900f, anchor.right)
        assertEquals(anchor.top, anchor.bottom)
        // 宿主 y = anchor.top - overlap 是弹窗上沿；下沿 = 上沿 + 弹窗高度。
        val popupTop = anchor.top - overlapPx
        assertEquals(capsuleTop - gapPx, popupTop + popupHeightPx)
        assertTrue(popupTop + popupHeightPx < capsuleTop)
    }

    @Test
    fun `suggestion toggle expands capsule in place instead of opening search screen`() {
        assertEquals(
            BottomBarSearchExpansionOverride.EXPANDED,
            resolveBottomBarSearchExpansionOverrideOnSuggestionClick(
                suggestionEnabled = true,
                currentItem = BottomNavItem.HOME,
                searchEnabled = true,
            ),
        )
        assertEquals(
            null,
            resolveBottomBarSearchExpansionOverrideOnSuggestionClick(
                suggestionEnabled = false,
                currentItem = BottomNavItem.HOME,
                searchEnabled = true,
            ),
        )
        assertEquals(
            null,
            resolveBottomBarSearchExpansionOverrideOnSuggestionClick(
                suggestionEnabled = true,
                currentItem = BottomNavItem.DYNAMIC,
                searchEnabled = true,
            ),
        )
        assertTrue(
            resolveBottomBarInlineSearchFieldExpanded(
                layoutAwareExpanded = false,
                inlineSuggestionActive = true,
                effectiveExpanded = true,
            )
        )
        assertFalse(
            resolveBottomBarInlineSearchFieldExpanded(
                layoutAwareExpanded = false,
                inlineSuggestionActive = true,
                effectiveExpanded = false,
            )
        )
        assertFalse(
            resolveBottomBarInlineSearchFieldExpanded(
                layoutAwareExpanded = false,
                inlineSuggestionActive = false,
                effectiveExpanded = true,
            )
        )
    }

    @Test
    fun `FULL_DOCK allocates expanded capsule width for inline suggestions`() {
        val containerWidth = 400.dp
        val collapsed = resolveBiliPaiBottomBarSearchLayout(
            containerWidth = containerWidth,
            itemCount = 5,
            minEdgePadding = 8.dp,
            searchEnabled = true,
            searchExpanded = true,
            searchLayoutMode = BottomBarSearchLayoutMode.FULL_DOCK,
        )
        val expanded = resolveBiliPaiBottomBarSearchLayout(
            containerWidth = containerWidth,
            itemCount = 5,
            minEdgePadding = 8.dp,
            searchEnabled = true,
            searchExpanded = true,
            searchLayoutMode = BottomBarSearchLayoutMode.FULL_DOCK,
            forceExpandedSearchWidth = true,
        )
        assertTrue(expanded.searchWidth > collapsed.searchWidth)
        assertTrue(expanded.dockWidth < collapsed.dockWidth)
    }

    @Test
    fun `inline suggestion override survives auto expand reset`() {
        assertTrue(
            shouldResetBottomBarSearchExpansionOverride(
                currentItem = BottomNavItem.HOME,
                bottomBarSearchEnabled = true,
                shouldAutoExpand = false,
                isPastTopThreshold = true,
            )
        )
        assertFalse(
            shouldResetBottomBarSearchExpansionOverride(
                currentItem = BottomNavItem.HOME,
                bottomBarSearchEnabled = true,
                shouldAutoExpand = false,
                isPastTopThreshold = true,
                inlineSuggestionActive = true,
            )
        )
    }

    @Test
    fun `capsule click uses inline suggestion override instead of search navigation`() {
        val bottomBar = loadSource(
            "app/src/main/java/com/android/purebilibili/feature/home/components/BottomBar.kt"
        )
        val click = bottomBar
            .substringAfter("onCompactClick = {")
            .substringBefore("onSubmit = {")
        assertTrue(
            click.contains("resolveBottomBarSearchExpansionOverrideOnSuggestionClick"),
            "click must expand inline capsule when the toggle is on",
        )
        assertTrue(click.contains("stage=click"))
        val visual = bottomBar
            .substringAfter("val visualSearchExpanded =")
            .substringBefore("// 联想门控用真实输入展开态")
        assertTrue(
            visual.contains("resolveBottomBarInlineSearchFieldExpanded"),
            "FULL_DOCK must render a real input field when inline suggestions are active",
        )
    }

    @Test
    fun `toggle is plumbed through every bottom bar hop`() {
        val bottomBar = loadSource(
            "app/src/main/java/com/android/purebilibili/feature/home/components/BottomBar.kt"
        )
        for (signature in listOf(
            "fun FrostedBottomBar(",
            "private fun MaterialBottomBar(",
            "private fun MiuixBottomBar(",
            "private fun BiliPaiFloatingBottomBar(",
            "private fun BiliPaiFloatingBottomBarChrome(",
        )) {
            val declaration = bottomBar.substringAfter(signature).substringBefore(") {")
            assertTrue(
                declaration.contains("bottomBarSearchSuggestionEnabled"),
                "missing toggle parameter in $signature",
            )
        }
        // Frosted→Material/Miuix、Material/Miuix→Floating、Floating→Chrome 共五处，
        // 再加 Material/Miuix→LinkedBottomDock 两处（首页胶囊真正的宿主）共七处。
        val assignment = "bottomBarSearchSuggestionEnabled = bottomBarSearchSuggestionEnabled,"
        assertEquals(7, bottomBar.windowed(assignment.length).count { it == assignment })
        assertTrue(bottomBar.contains("suggestionEnabled = bottomBarSearchSuggestionEnabled"))

        val navigation = loadSource(
            "app/src/main/java/com/android/purebilibili/navigation/AppNavigation.kt"
        )
        assertTrue(navigation.contains("bottomBarSearchSuggestionEnabled = bottomBarSearchPanelEnabled"))
        val chrome = loadSource(
            "app/src/main/java/com/android/purebilibili/navigation/AppNavigationBottomChrome.kt"
        )
        assertTrue(chrome.contains("bottomBarSearchSuggestionEnabled = bottomBarSearchSuggestionEnabled"))
    }

    @Test
    fun `LinkedBottomDock capsule actually drives suggestion loading and overlay`() {
        // 真机根因回归：首页搜索开启时胶囊由 LinkedBottomDock 渲染，
        // Chrome 里的 BiliPaiBottomBarSearchSlot 根本不组合。必须在本组件内
        // 接 ViewModel.updateQuery 与联想浮层，否则输入永远不发 main/suggest。
        val dock = loadSource(
            "app/src/main/java/com/android/purebilibili/feature/home/components/LinkedBottomDock.kt"
        )
        assertTrue(
            dock.contains("bottomBarSearchSuggestionEnabled: Boolean = false"),
            "LinkedBottomDock must accept the suggestion toggle",
        )
        assertTrue(
            dock.contains("suggestionViewModel.updateQuery(next)"),
            "capsule input must reach the suggestion ViewModel",
        )
        assertTrue(
            dock.contains("BottomBarSuggestionOverlay("),
            "capsule host must mount the suggestion overlay",
        )
        assertTrue(
            dock.contains("expanded = phase == LinkedDockPhase.Search"),
            "suggestion gate must use the real input phase",
        )

        val bottomBar = loadSource(
            "app/src/main/java/com/android/purebilibili/feature/home/components/BottomBar.kt"
        )
        assertEquals(
            2,
            bottomBar.windowed(
                "bottomBarSearchSuggestionEnabled = bottomBarSearchSuggestionEnabled,".length
            ).count {
                it == "bottomBarSearchSuggestionEnabled = bottomBarSearchSuggestionEnabled,"
            } - 5,
            "exactly two LinkedBottomDock call sites must receive the toggle",
        )
        assertTrue(
            bottomBar.contains("internal fun BottomBarSuggestionOverlay("),
            "overlay must be shared by both capsule hosts",
        )
    }

    @Test
    fun `suggestion source switches to followed up only on dynamic scoped search`() {
        assertEquals(
            BottomBarSuggestionSource.FOLLOWED_UP,
            resolveBottomBarSuggestionSource(
                currentNavItem = BottomNavItem.DYNAMIC,
                bottomBarSearchSuggestionEnabled = true,
                listScopedSearchActive = true,
            )
        )
        assertEquals(
            BottomBarSuggestionSource.GLOBAL_SUGGEST,
            resolveBottomBarSuggestionSource(
                currentNavItem = BottomNavItem.DYNAMIC,
                bottomBarSearchSuggestionEnabled = false,
                listScopedSearchActive = true,
            )
        )
        assertEquals(
            BottomBarSuggestionSource.GLOBAL_SUGGEST,
            resolveBottomBarSuggestionSource(
                currentNavItem = BottomNavItem.DYNAMIC,
                bottomBarSearchSuggestionEnabled = true,
                listScopedSearchActive = false,
            )
        )
        assertEquals(
            BottomBarSuggestionSource.GLOBAL_SUGGEST,
            resolveBottomBarSuggestionSource(
                currentNavItem = BottomNavItem.HOME,
                bottomBarSearchSuggestionEnabled = true,
                listScopedSearchActive = true,
            )
        )
    }

    private fun loadSource(path: String): String {
        val normalizedPath = path.removePrefix("app/")
        return listOf(File(path), File(normalizedPath)).firstOrNull(File::exists)?.readText()
            ?: error("Cannot locate $path from ${File(".").absolutePath}")
    }
}
