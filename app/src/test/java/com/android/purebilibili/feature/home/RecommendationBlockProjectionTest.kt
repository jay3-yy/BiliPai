package com.android.purebilibili.feature.home

import com.android.purebilibili.core.store.ContentFilterHistory
import com.android.purebilibili.core.store.ContentFilterReason
import com.android.purebilibili.core.store.ContentFilterScope
import com.android.purebilibili.core.store.ContentFilterSnapshot
import com.android.purebilibili.core.store.ContentVideoKeywordPolicy
import com.android.purebilibili.core.store.FilteredContentKind
import com.android.purebilibili.core.store.RecommendationBlockField
import com.android.purebilibili.core.store.RecommendationBlockRules
import com.android.purebilibili.data.model.response.Owner
import com.android.purebilibili.data.model.response.VideoItem
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Test
import kotlin.test.assertEquals

class RecommendationBlockProjectionTest {
    private val target = VideoItem(bvid = "BVname1", title = "游戏测评", owner = Owner(mid = 1, name = "神奇的宝贝"))
    private val other = VideoItem(bvid = "BVname2", title = "开箱", owner = Owner(mid = 2, name = "宝贝小屋"))
    private val control = VideoItem(bvid = "BVtitle", title = "神奇的宝贝", owner = Owner(mid = 3, name = "小明"))

    @Test
    fun prefillComesFromTheSelectedField() {
        assertEquals("神奇的宝贝", RecommendationBlockField.UP_NAME.prefill(target))
        assertEquals("游戏测评", RecommendationBlockField.TITLE.prefill(target))
        assertEquals("第一行 第二行", RecommendationBlockField.TITLE.prefill(target.copy(title = " 第一行\n第二行 ")))
        assertEquals("", RecommendationBlockField.UP_NAME.prefill(target.copy(owner = Owner())))
    }

    @Test
    fun editingNameAndTitleReprojectsLoadedRecommendationsOnly() = runBlocking {
        val original = persistentListOf(target, other, control)
        val content = CategoryContent(videos = original)
        val raw = MutableStateFlow(HomeUiState(
            categoryStates = persistentMapOf(HomeCategory.RECOMMEND to content, HomeCategory.FOLLOW to content),
        ))
        val snapshots = MutableStateFlow(ContentFilterSnapshot())
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val ui = raw.filteredHomeContent(scope = scope, snapshots = snapshots)
            suspend fun waitFor(vararg ids: String): HomeUiState = withTimeout(5000L) {
                ui.first { state -> state.videos.map { it.bvid } == ids.toList() }
            }
            waitFor("BVname1", "BVname2", "BVtitle")
            snapshots.value = ContentFilterSnapshot(upNameTerms = setOf("宝贝"))
            // 插件未启用(keywordFilteringEnabled=false)时 UP 名快捷名单不生效。
            assertEquals(original, waitFor("BVname1", "BVname2", "BVtitle").videos)
            snapshots.value = ContentFilterSnapshot(
                keywordFilteringEnabled = true, upNameTerms = setOf("宝贝"),
            )
            val hidden = waitFor("BVtitle")
            assertEquals(original, hidden.categoryStates[HomeCategory.FOLLOW]?.videos)
            assertEquals(original, raw.value.categoryStates[HomeCategory.RECOMMEND]?.videos)
            val hit = ContentFilterHistory.snapshot(FilteredContentKind.VIDEO).first { it.id == target.bvid }
            assertEquals(ContentFilterReason.RECOMMEND_UP_NAME, hit.reason)
            assertEquals("宝贝", hit.matchedRule)
            snapshots.value = ContentFilterSnapshot(
                keywordFilteringEnabled = true,
                scopes = setOf(ContentFilterScope.VIDEO),
                videoPolicy = ContentVideoKeywordPolicy(applyToPopular = true),
                videoTitlePattern = "宝贝",
            )
            waitFor("BVname1", "BVname2")
            snapshots.value = ContentFilterSnapshot()
            assertEquals(original, waitFor("BVname1", "BVname2", "BVtitle").videos)
        } finally {
            scope.cancel()
        }
    }
}
