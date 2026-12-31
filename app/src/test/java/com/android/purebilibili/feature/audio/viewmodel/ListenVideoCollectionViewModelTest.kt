package com.android.purebilibili.feature.audio.viewmodel

import com.android.purebilibili.data.model.response.FavFolder
import com.android.purebilibili.data.model.response.FavoriteData
import com.android.purebilibili.data.model.response.FavoriteResourceData
import com.android.purebilibili.data.model.response.FavoriteUpper
import com.android.purebilibili.feature.audio.library.ListenVideoCollectedFoldersPage
import com.android.purebilibili.feature.audio.library.ListenVideoLibraryDataSource
import com.android.purebilibili.feature.audio.library.ListenVideoLibraryLoader
import com.android.purebilibili.feature.video.player.PlaylistItem
import com.android.purebilibili.feature.video.player.PlaylistManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class ListenVideoCollectionViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        PlaylistManager.clearPlaylist()
    }

    @AfterTest
    fun tearDown() {
        PlaylistManager.clearPlaylist()
        Dispatchers.resetMain()
    }

    @Test
    fun openFolder_batchesBackgroundPagesAndKeepsCurrentItemStable() = runTest(testDispatcher) {
        val source = FakeFolderDataSource(
            pages = mapOf(
                1 to pageData(start = 1, count = 2, hasMore = true),
                2 to pageData(start = 3, count = 2, hasMore = true),
                3 to pageData(start = 5, count = 2, hasMore = false),
            )
        )
        val loader = ListenVideoLibraryLoader(
            source = source,
            minimumRequestIntervalMillis = 0L,
            delayAction = {},
        )
        val viewModel = ListenVideoCollectionViewModel(
            source = source,
            loader = loader,
            workerDispatcher = testDispatcher,
            mainDispatcher = testDispatcher,
            backgroundFlushBatchSize = 10,
        )

        val playlistEmissions = mutableListOf<List<PlaylistItem>>()
        val currentItemEmissions = mutableListOf<PlaylistItem?>()
        val playlistJob = launch(UnconfinedTestDispatcher(testScheduler)) {
            PlaylistManager.playlist.toList(playlistEmissions)
        }
        val currentItemJob = launch(UnconfinedTestDispatcher(testScheduler)) {
            PlaylistManager.currentItem.toList(currentItemEmissions)
        }

        viewModel.open(mediaId = 42L, seasonId = 0L)
        advanceUntilIdle()

        assertEquals("BV1", viewModel.state.value.firstTrack?.bvid)
        assertEquals(6, viewModel.state.value.loadedTrackCount)
        assertEquals(false, viewModel.state.value.isLoading)
        assertEquals(listOf("BV1", "BV2", "BV3", "BV4", "BV5", "BV6"), PlaylistManager.playlist.value.map { it.bvid })
        // Initial empty + page 1 (2 items) + single batched flush (6 items); pages 2 & 3 do not spam per page.
        assertEquals(listOf(0, 2, 6), playlistEmissions.map { it.size })
        // Current item only transitions from null -> BV1; appending pages 2 & 3 never re-emits it.
        assertEquals(listOf(null, "BV1"), currentItemEmissions.map { it?.bvid })

        playlistJob.cancel()
        currentItemJob.cancel()
    }

    private fun pageData(start: Int, count: Int, hasMore: Boolean): FavoriteResourceData {
        val medias = (start until start + count).map { idx ->
            FavoriteData(
                id = idx.toLong(),
                type = 2,
                title = "Track $idx",
                cover = "https://example.com/$idx.jpg",
                bvid = "BV$idx",
                duration = 120,
                upper = FavoriteUpper(mid = 100L + idx, name = "Artist $idx", face = ""),
            )
        }
        return FavoriteResourceData(medias = medias, has_more = hasMore)
    }

    private class FakeFolderDataSource(
        private val pages: Map<Int, FavoriteResourceData>,
    ) : ListenVideoLibraryDataSource {
        override suspend fun ownedFolders(mid: Long): Result<List<FavFolder>> = Result.success(emptyList())
        override suspend fun collectedFolders(mid: Long, page: Int): Result<ListenVideoCollectedFoldersPage> =
            Result.success(ListenVideoCollectedFoldersPage(emptyList(), false))
        override suspend fun folderPage(mediaId: Long, page: Int): Result<FavoriteResourceData> =
            Result.success(pages[page] ?: FavoriteResourceData(medias = emptyList(), has_more = false))
        override suspend fun albumPage(seasonId: Long, page: Int): Result<FavoriteResourceData> =
            Result.success(FavoriteResourceData(medias = emptyList(), has_more = false))
    }
}
