package com.android.purebilibili.feature.dynamic

import java.io.File
import kotlin.test.Test
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue

class DynamicScreenStructureTest {

    @Test
    fun `dynamic staggered grid provides stable content types`() {
        val source = File("src/main/java/com/android/purebilibili/feature/dynamic/DynamicScreen.kt")
            .readText()
        val gridSource = source
            .substringAfter("FeedVerticalStaggeredGrid(")
            .substringBefore("@Composable\nprivate fun OldContentDivider")

        assertTrue(gridSource.contains("contentType = \"dynamic_empty_state\""))
        assertTrue(gridSource.contains("contentType = { index -> \"dynamic_card_\${filteredItems[index].type}\" }"))
        assertTrue(gridSource.contains("contentType = \"dynamic_old_content_divider\""))
        assertTrue(gridSource.contains("contentType = \"dynamic_loading_footer\""))
        assertTrue(gridSource.contains("contentType = \"dynamic_no_more_footer\""))
        assertTrue(source.contains("visibleItemsInfo?.maxOfOrNull { it.index }"))
        assertTrue(source.contains("shouldLoadMoreDynamicFeed("))
    }

    @Test
    fun `report dialog and additional cards use shared native components`() {
        val screenSource = File("src/main/java/com/android/purebilibili/feature/dynamic/DynamicScreen.kt")
            .readText()
        val cardSource = File(
            "src/main/java/com/android/purebilibili/feature/dynamic/components/DynamicCard.kt"
        ).readText()
        val sidebarSource = File(
            "src/main/java/com/android/purebilibili/feature/dynamic/components/DynamicSidebar.kt"
        ).readText()

        assertTrue(screenSource.contains("AppListItem("))
        assertTrue(screenSource.contains("AppRadioButton("))
        assertTrue(cardSource.contains("AppContentCard("))
        assertTrue(sidebarSource.contains("AppTextButton("))
    }

    @Test
    fun `bottom bar submit defers author search until the glass host is idle`() {
        val screenSource = File(
            "src/main/java/com/android/purebilibili/feature/dynamic/DynamicScreen.kt"
        ).readText()
        val collectBlock = screenSource
            .substringAfter("listScopedSearchChannel?.receiveAsFlow()?.collect { query ->")
            .substringBefore("\n    }")

        assertTrue(
            "screen must observe the active glass menu host",
            screenSource.contains("LocalAppGlassMenuActive.current"),
        )
        assertTrue(
            "busy host must log a redacted defer stage",
            screenSource.contains("stage=defer"),
        )
        assertTrue(
            "deferred open must log a redacted idle stage",
            screenSource.contains("stage=openAfterIdle"),
        )
        assertTrue(
            "channel collect must route through the shared opener",
            collectBlock.contains("latestRequestAuthorSearch.value("),
        )
        assertFalse(
            "channel collect must not open the panel immediately",
            collectBlock.contains("showAuthorSearch = true"),
        )
        assertTrue(
            "idle effect must recheck the host after a frame",
            screenSource.contains("withFrameNanos { }") &&
                screenSource.contains("latestGlassMenuBusy.value"),
        )
        assertTrue(
            "pending open intent must not survive state restoration",
            screenSource.contains("pendingAuthorSearchOpen by remember(selfUid)") &&
                !screenSource.contains("pendingAuthorSearchOpen by rememberSaveable"),
        )
        assertTrue(
            "already-open panel must only refresh the prefill",
            screenSource.contains("stage=alreadyOpen") &&
                screenSource.contains("if (showAuthorSearch)"),
        )
        assertTrue(
            "content composition must confirm a successful open",
            screenSource.contains("authorSearchAwaitingContent") &&
                screenSource.contains("onComposed = onAuthorSearchComposed") &&
                screenSource.contains("stage=contentObserved"),
        )
        assertTrue(
            "rejected open and timeout must clear the pending intent",
            screenSource.contains("stage=rejectAfterIdle") &&
                screenSource.contains("stage=deferCancelled") &&
                screenSource.contains("reason=timeout"),
        )
    }

    @Test
    fun `fold bar unfolds related dynamics in place instead of opening detail`() {
        val screenSource = File(
            "src/main/java/com/android/purebilibili/feature/dynamic/DynamicScreen.kt"
        ).readText()
        val cardSource = File(
            "src/main/java/com/android/purebilibili/feature/dynamic/components/DynamicCard.kt"
        ).readText()
        val foldBlock = cardSource
            .substringAfter("private fun DynamicCardFeedFooter(")
            .substringBefore("\n@Composable")

        assertTrue(screenSource.contains("onUnfoldRelatedClick = unfoldRelatedDynamics"))
        assertTrue(foldBlock.contains("onUnfoldRelatedClick?.invoke(item.id_str)"))
        assertFalse(foldBlock.contains("openDynamicDetail"))
    }
}
