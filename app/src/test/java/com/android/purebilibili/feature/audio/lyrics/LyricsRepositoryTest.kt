package com.android.purebilibili.feature.audio.lyrics

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import java.util.concurrent.Executors
import kotlin.coroutines.CoroutineContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertTrue

class LyricsRepositoryTest {

    @Test
    fun `manual cache wins without contacting providers`() = runTest {
        val cached = parseSplLyrics("[00:01.00]Manual", source = LyricSource.MANUAL)
            .copy(manuallySelected = true)
        val cache = FakeLyricsCache(cached)
        val provider = FakeLyricsProvider(LyricSource.NETEASE)
        val repository = createRepository(listOf(provider), cache)

        val result = repository.load("au:1", query(), bilibiliLyrics = "[00:01.00]Bilibili")

        assertEquals(cached, assertIs<LyricsLoadResult.Found>(result).document)
        assertEquals(0, provider.searchCalls)
    }

    @Test
    fun `timed bilibili lyrics win before external providers`() = runTest {
        val cache = FakeLyricsCache()
        val provider = FakeLyricsProvider(LyricSource.NETEASE)
        val repository = createRepository(listOf(provider), cache)

        val result = repository.load("au:1", query(), bilibiliLyrics = "[00:01.00]Bilibili")

        val document = assertIs<LyricsLoadResult.Found>(result).document
        assertEquals("Bilibili", document.lines.single().text)
        assertEquals(LyricSource.BILIBILI, document.source)
        assertEquals(0, provider.searchCalls)
        assertEquals(document, cache.saved)
    }

    @Test
    fun `external providers are searched and best candidate is fetched`() = runTest {
        val wrong = FakeLyricsProvider(
            source = LyricSource.KUGOU,
            candidates = listOf(candidate(LyricSource.KUGOU, "wrong", artist = "Someone")),
            rawLyrics = RawLyrics("[00:01.00]Wrong")
        )
        val best = FakeLyricsProvider(
            source = LyricSource.QQ_MUSIC,
            candidates = listOf(candidate(LyricSource.QQ_MUSIC, "best")),
            rawLyrics = RawLyrics("[00:01.00]Matched", translation = "[00:01.00]匹配")
        )
        val repository = createRepository(listOf(wrong, best), FakeLyricsCache())

        val result = repository.load("video:BV1:2", query(), bilibiliLyrics = null)

        val document = assertIs<LyricsLoadResult.Found>(result).document
        assertEquals("Matched", document.lines.single().text)
        assertEquals(listOf("匹配"), document.lines.single().translations)
        assertEquals(LyricSource.QQ_MUSIC, document.source)
        assertEquals(0, wrong.fetchCalls)
        assertEquals(1, best.fetchCalls)
    }

    @Test
    fun `provider failures are distinct from no matching lyrics`() = runTest {
        val provider = FakeLyricsProvider(
            source = LyricSource.NETEASE,
            failure = IllegalStateException("offline")
        )
        val repository = createRepository(listOf(provider), FakeLyricsCache())

        val result = repository.load("video:BV1:2", query(), bilibiliLyrics = null)

        assertEquals("Failed", result::class.simpleName)
    }

    @Test
    fun `successful empty provider search remains not found`() = runTest {
        val provider = FakeLyricsProvider(source = LyricSource.NETEASE)
        val repository = createRepository(listOf(provider), FakeLyricsCache())

        val result = repository.load("video:BV1:2", query(), bilibiliLyrics = null)

        assertIs<LyricsLoadResult.NotFound>(result)
    }

    @Test
    fun `automatic matching retries artist title videos with swapped metadata`() = runTest {
        val expected = candidate(
            source = LyricSource.KUGOU,
            id = "sunny-day",
            artist = "周杰伦"
        ).copy(title = "晴天")
        val provider = FakeLyricsProvider(
            source = LyricSource.KUGOU,
            queryResults = { lyricQuery ->
                if (lyricQuery.title == "晴天" && lyricQuery.artist == "周杰伦") {
                    listOf(expected)
                } else {
                    emptyList()
                }
            },
            rawLyrics = RawLyrics("[00:01.00]故事的小黄花")
        )
        val repository = createRepository(listOf(provider), FakeLyricsCache())

        val result = repository.load(
            cacheKey = "video:BV1:2",
            query = LyricQuery("周杰伦", "晴天", 180_000L),
            bilibiliLyrics = null
        )

        assertEquals("故事的小黄花", assertIs<LyricsLoadResult.Found>(result).document.lines.single().text)
        assertTrue(provider.searchedQueries.any { it.title == "晴天" && it.artist == "周杰伦" })
    }

    @Test
    fun `adjusted lyric offset is persisted without losing manual selection`() = runTest {
        val cache = FakeLyricsCache()
        val repository = createRepository(emptyList(), cache)
        val adjusted = parseSplLyrics("[00:01.00]Manual", source = LyricSource.MANUAL)
            .copy(manuallySelected = true)
            .withOffset(2_000L)

        repository.save("au:1", adjusted)

        assertEquals(adjusted, cache.saved)
        assertEquals(true, cache.saved?.manuallySelected)
        assertEquals(2_000L, cache.saved?.offsetMs)
    }

    @Test fun `provider cancellation propagates without writing a failure or cache`() = runTest {
        val cache = FakeLyricsCache()
        val provider = FakeLyricsProvider(LyricSource.NETEASE, failure = CancellationException("changed video"))
        val repository = createRepository(listOf(provider), cache)
        assertFailsWith<CancellationException> {
            repository.load("video:BV1:2", query(), bilibiliLyrics = null)
        }
        assertEquals(null, cache.saved)
    }

    @Test fun `automatic candidates keep original recording version after query cleanup`() = runTest {
        val provider = FakeLyricsProvider(
            LyricSource.NETEASE,
            candidates = listOf(candidate(LyricSource.NETEASE, "studio")),
            rawLyrics = RawLyrics("[00:01.00]Wrong version"),
        )
        val repository = createRepository(listOf(provider), FakeLyricsCache())
        assertIs<LyricsLoadResult.NotFound>(repository.load(
            "video:BV1:2", query().copy(originalTitle = "Song Live"), bilibiliLyrics = null,
        ))
        assertEquals(0, provider.fetchCalls)
    }

    @Test fun `automatic cache is reevaluated when actual duration changes`() = runTest {
        val provider = FakeLyricsProvider(
            LyricSource.NETEASE,
            candidates = listOf(candidate(LyricSource.NETEASE, "song")),
            rawLyrics = RawLyrics("[00:01.00]Matched"),
        )
        val repository = createRepository(listOf(provider), FakeLyricsCache())
        assertIs<LyricsLoadResult.Found>(repository.load("video:BV1:2", query(), null))
        val previousSearches = provider.searchCalls
        assertIs<LyricsLoadResult.NotFound>(repository.load("video:BV1:2", query().copy(durationMs = 210_000L), null))
        assertTrue(provider.searchCalls > previousSearches)
    }

    @Test fun `manual search still offers versions excluded from automatic duration matching`() = runTest {
        val live = candidate(LyricSource.NETEASE, "live").copy(title = "Song Live", durationMs = 260_000L)
        val provider = FakeLyricsProvider(LyricSource.NETEASE, candidates = listOf(live))
        val repository = createRepository(listOf(provider), FakeLyricsCache())
        assertTrue(live in repository.search(query()))
    }

    @Test fun `load and search offload ranking and parsing onto computation dispatcher`() = runTest {
        var dispatchCount = 0
        val trackingDispatcher = object : CoroutineDispatcher() {
            override fun dispatch(context: CoroutineContext, block: Runnable) {
                dispatchCount += 1
                block.run()
            }
        }
        val duplicate = candidate(LyricSource.NETEASE, "same-id")
        val provider = FakeLyricsProvider(
            source = LyricSource.NETEASE,
            candidates = listOf(duplicate, duplicate, duplicate),
            rawLyrics = RawLyrics("[00:01.00]Offloaded"),
        )
        val repository = LyricsRepository(
            providers = listOf(provider),
            cache = FakeLyricsCache(),
            computationDispatcher = trackingDispatcher,
        )

        val result = repository.load("video:BV1:99", query(), bilibiliLyrics = null)
        assertEquals("Offloaded", assertIs<LyricsLoadResult.Found>(result).document.lines.single().text)
        assertTrue(dispatchCount >= 3, "expected queries, ranking, and parsing to dispatch off caller")

        val beforeSearchDispatches = dispatchCount
        val searched = repository.search(query())
        assertEquals(listOf(duplicate), searched)
        assertTrue(dispatchCount >= beforeSearchDispatches + 2)
    }

    @Test fun `default constructor completes load and search with real default dispatcher`() {
        val callerThreadName = "lyrics-caller-main-sim"
        val executor = Executors.newSingleThreadExecutor { runnable ->
            Thread(runnable, callerThreadName)
        }
        val callerDispatcher = executor.asCoroutineDispatcher()
        try {
            runBlocking(callerDispatcher) {
                val provider = FakeLyricsProvider(
                    source = LyricSource.NETEASE,
                    candidates = listOf(candidate(LyricSource.NETEASE, "off-main")),
                    rawLyrics = RawLyrics("[00:01.00]Background"),
                )
                val repository = LyricsRepository(
                    providers = listOf(provider),
                    cache = FakeLyricsCache(),
                )
                val result = repository.load("video:BV1:default", query(), bilibiliLyrics = null)
                assertEquals("Background", assertIs<LyricsLoadResult.Found>(result).document.lines.single().text)
                assertTrue(Thread.currentThread().name.startsWith(callerThreadName))
            }
        } finally {
            callerDispatcher.close()
        }
    }

    private fun TestScope.createRepository(
        providers: List<LyricsProvider>,
        cache: LyricsCache,
    ) = LyricsRepository(
        providers = providers,
        cache = cache,
        computationDispatcher = StandardTestDispatcher(testScheduler),
    )

    private fun query() = LyricQuery("Song", "Artist", 180_000L)

    private fun candidate(
        source: LyricSource,
        id: String,
        artist: String = "Artist"
    ) = LyricCandidate(source, id, "Song", artist, 180_000L)
}

private class FakeLyricsCache(
    private val initial: LyricDocument? = null
) : LyricsCache {
    var saved: LyricDocument? = null

    override suspend fun read(key: String): LyricDocument? = saved ?: initial

    override suspend fun write(key: String, document: LyricDocument) {
        saved = document
    }
}

private class FakeLyricsProvider(
    override val source: LyricSource,
    private val candidates: List<LyricCandidate> = emptyList(),
    private val rawLyrics: RawLyrics = RawLyrics(""),
    private val failure: Throwable? = null,
    private val queryResults: ((LyricQuery) -> List<LyricCandidate>)? = null
) : LyricsProvider {
    var searchCalls = 0
    var fetchCalls = 0
    val searchedQueries = mutableListOf<LyricQuery>()

    override suspend fun search(query: LyricQuery): List<LyricCandidate> {
        searchCalls += 1
        searchedQueries += query
        failure?.let { throw it }
        return queryResults?.invoke(query) ?: candidates
    }

    override suspend fun fetch(candidate: LyricCandidate): RawLyrics {
        fetchCalls += 1
        failure?.let { throw it }
        return rawLyrics
    }
}
