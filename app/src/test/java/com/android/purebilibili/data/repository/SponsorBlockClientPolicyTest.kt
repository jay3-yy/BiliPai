package com.android.purebilibili.data.repository

import com.android.purebilibili.core.network.NetworkModule
import com.android.purebilibili.data.model.response.SponsorCategory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest
import java.time.Instant
import java.util.Collections
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer

class SponsorBlockClientPolicyTest {

    @Test
    fun sponsorBlockClientRequest_replacesSharedHeadersAndPreservesPayload() {
        val original = Request.Builder()
            .url("https://bsbsb.top/api/skipSegments?videoID=BV1xx411c7mD")
            .header("Origin", "https://www.bilibili.com")
            .header("User-Agent", "old-version")
            .build()

        val request = buildSponsorBlockClientRequest(original, "1.2.3-debug")

        assertEquals("https://github.com/jay3-yy/BiliPai", request.header("Origin"))
        assertEquals("1.2.3-debug", request.header("x-ext-version"))
        assertEquals("BiliPai/1.2.3-debug", request.header("User-Agent"))
        assertEquals(original.url, request.url)
        assertEquals(original.method, request.method)
        assertSame(original.body, request.body)
    }

    @Test
    fun sponsorBlockVoteBody_usesDocumentedVoteTypesAsJsonNumbers() {
        listOf(0, 1, 20).forEach { voteType ->
            val body = buildSponsorBlockVoteBody("private-user-id", "segment-id", voteType)

            assertEquals(
                buildJsonObject {
                    put("UUID", "segment-id")
                    put("userID", "private-user-id")
                    put("type", voteType)
                },
                Json.parseToJsonElement(body)
            )
        }
    }

    @Test
    fun sponsorBlockVoteBody_rejectsNegativeVoteType() {
        assertFailsWith<IllegalArgumentException> {
            buildSponsorBlockVoteBody("private-user-id", "segment-id", voteType = -1)
        }
    }

    @Test
    fun sponsorBlockVoteBody_categoryVoteOmitsType() {
        assertEquals(
            buildJsonObject {
                put("UUID", "segment-id")
                put("userID", "private-user-id")
                put("category", SponsorCategory.INTRO)
            },
            Json.parseToJsonElement(
                buildSponsorBlockVoteBody("private-user-id", "segment-id", category = SponsorCategory.INTRO)
            )
        )
    }

    @Test
    fun sponsorBlockVoteBody_requiresExactlyOneVoteKind() {
        assertFailsWith<IllegalArgumentException> {
            buildSponsorBlockVoteBody("private-user-id", "segment-id")
        }
        assertFailsWith<IllegalArgumentException> {
            buildSponsorBlockVoteBody("private-user-id", "segment-id", 0, SponsorCategory.INTRO)
        }
    }

    @Test
    fun sponsorBlockClient_reusesSharedNetworkStack() {
        val sharedClient = NetworkModule.okHttpClient
        val sponsorClient = buildSponsorBlockHttpClient(sharedClient)

        assertEquals(sharedClient.protocols, sponsorClient.protocols)
        assertSame(sharedClient.cache, sponsorClient.cache)
        assertEquals(5_000, sponsorClient.connectTimeoutMillis.toLong())
        assertEquals(5_000, sponsorClient.readTimeoutMillis.toLong())
    }

    @Test
    fun sponsorBlockSegmentsUrl_includesCidWhenAvailable() {
        val url = buildSponsorBlockSegmentsUrl(
            baseUrl = "https://bsbsb.top/api",
            bvid = "BV1xx411c7mD",
            cid = 1234L,
            categories = listOf(SponsorCategory.INTRO, SponsorCategory.SPONSOR)
        )

        assertEquals(
            "https://bsbsb.top/api/skipSegments?videoID=BV1xx411c7mD&cid=1234&category=intro&category=sponsor",
            url
        )
    }

    @Test
    fun sponsorBlockSegmentsUrl_omitsCidWhenMissing() {
        val url = buildSponsorBlockSegmentsUrl(
            baseUrl = "https://bsbsb.top/api",
            bvid = "BV1xx411c7mD",
            cid = 0L,
            categories = listOf(SponsorCategory.INTRO)
        )

        assertEquals(
            "https://bsbsb.top/api/skipSegments?videoID=BV1xx411c7mD&category=intro",
            url
        )
    }

    @Test
    fun feedBadge_rechecksEmptyBucketAndRespectsServerAndResponseExpiry() = runTest {
        val bvid = "BV1bY4y1v7Mb"
        var time = 0L
        var calls = 0
        val loader = segmentLoader(nowMs = { time }) { request ->
            calls++
            val category = if (request.url.host == "primary.example") "sponsor" else "selfpromo"
            val body = """[{"videoID":"$bvid","segments":[
                {"cid":"7","category":"$category","segment":[1,3],"UUID":"test"}
            ]}]"""
            if (calls == 1) response(request, 404) else response(request, 200, body)
        }
        assertFalse(loader.hasFeedBadge(bvid, PRIMARY))
        time = 119_999L
        assertFalse(loader.hasFeedBadge(bvid, "$PRIMARY/"))
        assertEquals(1, calls)
        time++
        assertTrue(loader.hasFeedBadge(bvid, PRIMARY))
        assertFalse(loader.hasFeedBadge(bvid, BACKUP))
        assertEquals(true, loader.peekFeedBadge(bvid, PRIMARY))
        assertEquals(300_000L, loader.feedBadgeRefreshDelayMs(bvid, PRIMARY))
        time += 300_000L
        assertNull(loader.peekFeedBadge(bvid, PRIMARY))
        assertNull(loader.feedBadgeRefreshDelayMs(bvid, PRIMARY))
        assertEquals(3, calls)
    }

    @Test
    fun feedBadge_sharesWaitersAndAllowsThreeDistinctRequests() = runTest {
        val entered = kotlinx.coroutines.channels.Channel<String>(kotlinx.coroutines.channels.Channel.UNLIMITED)
        val release = CompletableDeferred<Unit>()
        val calls = java.util.concurrent.atomic.AtomicInteger()
        val loader = segmentLoader { request ->
            calls.incrementAndGet()
            entered.send(request.url.encodedPath)
            release.await()
            response(request, 200, "[]")
        }
        fun request(bvid: String) = async(start = CoroutineStart.UNDISPATCHED) {
            loader.hasFeedBadge(bvid, PRIMARY)
        }
        val first = request("BV1bY4y1v7Mb")
        entered.receive()
        val duplicate = request("BV1bY4y1v7Mb")
        first.cancel()
        val others = listOf("BV1xx411c7mD", "BV17x411w7KC", "BV1GJ411x7h7").map { request(it) }
        entered.receive()
        entered.receive()
        assertEquals(3, calls.get())
        release.complete(Unit)
        assertFalse(duplicate.await())
        others.forEach { assertFalse(it.await()) }
        assertEquals(4, calls.get())
    }

    @Test
    fun hashBucketCache_revalidatesWithEtagAndReusesBodyOn304() = runTest {
        var time = 0L
        val conditionalHeaders = mutableListOf<String?>()
        val body = """[{"videoID":"BV1bY4y1v7Mb","segments":[
            {"cid":"7","category":"sponsor","segment":[1,3],"UUID":"etag-sponsor"}
        ]}]"""
        val loader = segmentLoader(nowMs = { time }) { request ->
            conditionalHeaders += request.header("If-None-Match")
            when (conditionalHeaders.size) {
                1 -> response(request, 200, body, "ETag" to "\"v1\"")
                2 -> response(request, 304, header = "ETag" to "\"v2\"")
                else -> response(request, 304, header = "ETag" to "\"v3\"")
            }
        }
        val bvid = "BV1bY4y1v7Mb"
        val categories = listOf(SponsorCategory.SPONSOR)

        assertEquals("etag-sponsor", loader.load(bvid, 0L, categories, PRIMARY).single().UUID)
        time = 300_001L
        assertEquals("etag-sponsor", loader.load(bvid, 0L, categories, PRIMARY).single().UUID)
        time = 600_002L
        assertEquals("etag-sponsor", loader.load(bvid, 0L, categories, PRIMARY).single().UUID)
        assertEquals(listOf(null, "\"v1\"", "\"v2\""), conditionalHeaders)
    }

    @Test
    fun feedBadge_clearDuringRequestPreventsLateRefillAndNoStoreIsRespected() = runTest {
        val bvid = "BV1bY4y1v7Mb"
        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val loader = segmentLoader { request ->
            if (started.complete(Unit)) {
                release.await()
                response(request, 200, "[]")
            } else {
                response(request, 200, "[]", "Cache-Control" to "no-store")
            }
        }
        val old = async { loader.hasFeedBadge(bvid, PRIMARY) }
        started.await()
        val revision = loader.feedRevision.value
        loader.clearCache()
        assertTrue(loader.feedRevision.value > revision)
        assertFalse(loader.hasFeedBadge(bvid, PRIMARY))
        assertNull(loader.peekFeedBadge(bvid, PRIMARY))
        release.complete(Unit)
        old.await()
        assertNull(loader.peekFeedBadge(bvid, PRIMARY))
    }

    @Test
    fun hashedSegments_shareOneRequestAcrossBadgePlaybackAndHashCollisions() = runTest {
        val bvid = "BV1bY4y1v7Mb"
        assertEquals("7520", sponsorBlockVideoHashPrefix(bvid))
        assertEquals("7520", sponsorBlockVideoHashPrefix("BV0000107750"))
        val body = """
            [
              {"videoID":"BV0000107750","segments":[
                {"cid":"564881041","category":"sponsor","segment":[3,5],"UUID":"other-video"}
              ]},
              {"videoID":"BV1bY4y1v7Mb","segments":[
                {"cid":"564881042","category":"sponsor","segment":[10,15],"UUID":"other-part"},
                {"cid":"564881041","category":"sponsor","segment":[18.913,32.876],"UUID":"sponsor"},
                {"cid":"564881041","category":"intro","segment":[1,3],"UUID":"disabled-intro"},
                {"cid":"564881041","category":"aigc_voiceover","actionType":"full","segment":[0,0],"UUID":"voiceover"}
              ]}
            ]
        """.trimIndent()
        val requests = Collections.synchronizedList(mutableListOf<String>())
        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val loader = segmentLoader {
            requests += it.url.encodedPath
            started.complete(Unit)
            release.await()
            response(it, 200, body)
        }
        val badge = async { loader.load(bvid, 0L, listOf(SponsorCategory.SPONSOR), PRIMARY) }
        started.await()
        val categories = listOf(SponsorCategory.SPONSOR, SponsorCategory.AIGC_VOICEOVER)
        val playback = async(start = CoroutineStart.UNDISPATCHED) {
            loader.load(bvid, 564881041L, categories, PRIMARY)
        }
        release.complete(Unit)

        assertEquals(listOf("other-part", "sponsor"), badge.await().map { it.UUID })
        val matched = playback.await()
        assertEquals(listOf("sponsor", "voiceover"), matched.map { it.UUID })
        assertTrue(loader.hasFeedBadge(bvid, PRIMARY))
        assertEquals("full", matched.last().actionType)
        assertEquals(listOf("other-video"), loader.load("BV0000107750", 564881041L, categories, PRIMARY).map { it.UUID })
        assertEquals(emptyList(), loader.load(bvid, 999L, categories, PRIMARY))
        assertEquals(listOf("/api/skipSegments/7520"), requests)
    }

    @Test
    fun customHashNode_sharesProbeAndBucketAcrossConsumersAndReturnsAllFourAiMarkers() = runTest {
        val bvid = "BV1bY4y1v7Mb"
        val body = """[{"videoID":"$bvid","segments":[
            {"cid":"42","category":"sponsor","segment":[3,5],"UUID":"sponsor"},
            {"cid":"42","category":"aigc_voiceover","actionType":"full","segment":[0,0],"UUID":"voiceover"},
            {"cid":"42","category":"aigc_script","actionType":"full","segment":[0,0],"UUID":"script"},
            {"cid":"42","category":"aigc_video","actionType":"full","segment":[0,0],"UUID":"video"},
            {"cid":"42","category":"aigc_overall","actionType":"full","segment":[0,0],"UUID":"overall"},
            {"cid":"43","category":"aigc_overall","actionType":"full","segment":[0,0],"UUID":"other-part"}
        ]}]"""
        val requests = Collections.synchronizedList(mutableListOf<String>())
        val probing = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val loader = segmentLoader {
            requests += it.url.toString()
            when (it.url.encodedPath) {
                "/api/skipSegments/0000" -> {
                    probing.complete(Unit)
                    release.await()
                    response(it, 200, "[]")
                }
                "/api/skipSegments/7520" -> response(it, 200, body)
                "/api/skipSegments/4df8" -> response(it, 200, "[]")
                else -> error("Unexpected request ${it.url}")
            }
        }

        val badge = async { loader.load(bvid, 0L, listOf(SponsorCategory.SPONSOR), CUSTOM) }
        probing.await()
        val playback = async(start = CoroutineStart.UNDISPATCHED) {
            loader.load(bvid, 42L, SponsorCategory.AIGC_CATEGORIES, "$CUSTOM/")
        }
        release.complete(Unit)

        assertEquals("sponsor", badge.await().single().UUID)
        val markers = playback.await()
        assertEquals(SponsorCategory.AIGC_CATEGORIES, markers.map { it.category })
        assertEquals(listOf("voiceover", "script", "video", "overall"), markers.map { it.UUID })
        assertEquals(List(4) { CUSTOM }, markers.map { it.remoteServerBaseUrl })
        assertEquals(emptyList(), loader.load("BV1xx411c7mD", 42L, SponsorCategory.AIGC_CATEGORIES, CUSTOM))
        assertEquals(listOf("$CUSTOM/skipSegments/0000", "$CUSTOM/skipSegments/7520", "$CUSTOM/skipSegments/4df8"), requests)
    }

    @Test
    fun customLegacyNode_keepsDirectLookupUntilTheNodeCanServeHashQueries() = runTest {
        var time = 0L
        var upgraded = false
        val otherApi = "https://custom.example/other/api"
        val requests = mutableListOf<String>()
        val loader = segmentLoader(nowMs = { time }) {
            requests += it.url.toString()
            when (it.url.encodedPath) {
                "/api/skipSegments/0000" -> if (upgraded) response(it, 200, "[]") else response(it, 404)
                "/api/skipSegments" -> response(it, 200, """[{"category":"sponsor","segment":[3,5],"UUID":"legacy"}]""")
                "/other/api/skipSegments/0000", "/other/api/skipSegments/7520", "/api/skipSegments/7520" -> response(it, 200, "[]")
                else -> error("Unexpected request ${it.url}")
            }
        }
        val bvid = "BV1bY4y1v7Mb"
        val categories = SponsorCategory.AIGC_CATEGORIES + SponsorCategory.SPONSOR

        assertEquals("legacy", loader.load(bvid, 42L, categories, CUSTOM).single().UUID)
        assertEquals("legacy", loader.load(bvid, 43L, categories, CUSTOM).single().UUID)
        assertNull(loader.peekFeedBadge(bvid, CUSTOM))
        assertEquals(emptyList(), loader.load(bvid, 42L, SponsorCategory.AIGC_CATEGORIES, CUSTOM))
        assertEquals(emptyList(), loader.load(bvid, 42L, categories, otherApi))
        upgraded = true
        time = 5 * 60 * 1_000L
        assertEquals(emptyList(), loader.load(bvid, 42L, categories, CUSTOM))
        assertEquals(
            listOf(
                "$CUSTOM/skipSegments/0000",
                "$CUSTOM/skipSegments?videoID=$bvid&cid=42&category=sponsor",
                "$CUSTOM/skipSegments?videoID=$bvid&cid=43&category=sponsor",
                "$otherApi/skipSegments/0000",
                "$otherApi/skipSegments/7520",
                "$CUSTOM/skipSegments/0000",
                "$CUSTOM/skipSegments/7520",
            ),
            requests,
        )
    }

    @Test
    fun customHashProbeRateLimit_doesNotSwitchToDirectLookup() = runTest {
        var time = 0L
        val cooldown = SponsorBlockServerCooldown(nowMs = { time })
        val requests = mutableListOf<String>()
        val loader = segmentLoader(nowMs = { time }) { request ->
            cooldown.execute(request) {
                requests += request.url.encodedPath
                when (requests.size) {
                    1 -> response(request, 429, header = "Retry-After" to "5")
                    else -> response(request, 200, "[]")
                }
            }
        }
        val bvid = "BV1bY4y1v7Mb"
        val categories = listOf(SponsorCategory.SPONSOR)

        assertEquals(429, assertFailsWith<SponsorBlockRepository.SponsorBlockRequestException> {
            loader.load(bvid, 42L, categories, CUSTOM)
        }.statusCode)
        assertEquals(429, assertFailsWith<SponsorBlockRepository.SponsorBlockRequestException> {
            loader.load(bvid, 42L, categories, CUSTOM)
        }.statusCode)
        time = 5_000L
        assertEquals(emptyList(), loader.load(bvid, 42L, categories, CUSTOM))
        assertEquals(listOf("/api/skipSegments/0000", "/api/skipSegments/0000", "/api/skipSegments/7520"), requests)
    }

    @Test
    fun hashBucketCacheExpiresAndHonorsNoStore() = runTest {
        var time = 0L
        var requests = 0
        val loader = segmentLoader(nowMs = { time }) {
            requests++
            if (requests == 1) response(it, 404)
            else response(it, 200, "[]", "Cache-Control" to "no-store")
        }
        val categories = listOf(SponsorCategory.SPONSOR)

        assertEquals(emptyList(), loader.load("BV1bY4y1v7Mb", 1L, categories, PRIMARY))
        time = 119_999L
        assertEquals(emptyList(), loader.load("BV1bY4y1v7Mb", 2L, categories, PRIMARY))
        assertEquals(1, requests)
        time++
        assertEquals(emptyList(), loader.load("BV1bY4y1v7Mb", 2L, categories, PRIMARY))
        assertEquals(emptyList(), loader.load("BV1bY4y1v7Mb", 3L, categories, PRIMARY))
        assertEquals(3, requests)
    }

    @Test
    fun recoverableFailureReusesBackupHashAndKeepsItsSource() = runTest {
        val requests = mutableListOf<String>()
        val body = """[{"videoID":"BV1bY4y1v7Mb","segments":[
            {"cid":"12","category":"sponsor","segment":[3,5],"UUID":"backup-segment"}
        ]}]"""
        val loader = segmentLoader {
            requests += it.url.host
            if (it.url.host == "primary.example") response(it, 503)
            else response(it, 200, body)
        }
        val categories = listOf(SponsorCategory.SPONSOR)
        val badge = loader.load("BV1bY4y1v7Mb", 0L, categories, PRIMARY).single()
        val playback = loader.load("BV1bY4y1v7Mb", 12L, categories, PRIMARY).single()
        val backup = loader.load("BV1bY4y1v7Mb", 12L, categories, BACKUP).single()

        assertEquals(BACKUP, badge.remoteServerBaseUrl)
        assertEquals(badge, playback)
        assertEquals(badge, backup)
        assertEquals(listOf("primary.example", "backup.example"), requests)
    }

    @Test
    fun rateLimitedPrimaryBlocksNewWorkWithoutFallingBackAndResumesAfterRetryAfter() = runTest {
        var time = 1_000L
        val cooldown = SponsorBlockServerCooldown(nowMs = { time })
        val requests = mutableListOf<String>()
        val loader = segmentLoader(nowMs = { time }) { request ->
            cooldown.execute(request) {
                requests += request.url.host
                if (requests.size == 1) response(request, 429, header = "Retry-After" to "5")
                else response(request, 404)
            }
        }
        val categories = listOf(SponsorCategory.SPONSOR)
        val firstError = assertFailsWith<SponsorBlockRepository.SponsorBlockRequestException> {
            loader.load("BV1bY4y1v7Mb", 1L, categories, PRIMARY)
        }
        assertEquals(429, firstError.statusCode)
        time = 5_999L
        val cooledError = assertFailsWith<SponsorBlockRepository.SponsorBlockRequestException> {
            loader.load("BV1xx411c7mD", 1L, categories, PRIMARY)
        }
        assertEquals(429, cooledError.statusCode)
        assertEquals(listOf("primary.example"), requests)
        assertEquals(emptyList(), loader.load("BV1xx411c7mD", 1L, categories, BACKUP))
        time++
        assertEquals(emptyList(), loader.load("BV1xx411c7mD", 1L, categories, PRIMARY))
        assertEquals(listOf("primary.example", "backup.example", "primary.example"), requests)
    }

    @Test
    fun cooldownCoversOtherRoutesAndHonorsHttpDateOrMissingHeader() = runTest {
        var time = 0L
        val cooldown = SponsorBlockServerCooldown(
            nowMs = { time },
            now = { Instant.parse("2026-12-11T00:00:00Z") },
        )
        val segments = Request.Builder().url("$PRIMARY/skipSegments/7520").build()
        val status = Request.Builder().url("$PRIMARY/status/uptime").build()
        cooldown.execute(segments) {
            response(segments, 429, header = "Retry-After" to "Fri, 11 Dec 2026 00:00:10 GMT")
        }.close()

        time = 9_999L
        assertFailsWith<SponsorBlockRepository.SponsorBlockRequestException> {
            cooldown.execute(status) { error("Request during cooldown") }
        }
        time++
        cooldown.execute(status) { response(status, 429) }.close()
        time = 39_999L
        assertFailsWith<SponsorBlockRepository.SponsorBlockRequestException> {
            cooldown.execute(segments) { error("Request during cooldown") }
        }
        time++
        cooldown.execute(segments) { response(segments, 200) }.use { assertEquals(200, it.code) }
    }

    @Test
    fun hashedLinks_selectsExactVideoAndPart() {
        val body = """
            [
              {"bvID":"BV0000107750","cid":"564881041","ytbID":"other-video"},
              {"bvID":"BV1bY4y1v7Mb","cid":"564881042","ytbID":"other-part"},
              {"bvID":"BV1bY4y1v7Mb","cid":"564881041","ytbID":"matched"}
            ]
        """.trimIndent()

        assertEquals("matched", decodeSponsorBlockHashedLink(Json, body, "BV1bY4y1v7Mb", 564881041L))
        assertNull(decodeSponsorBlockHashedLink(Json, body, "BV1bY4y1v7Mb", 999L))
    }

    @Test
    fun cidReplacementUsesNodeCapabilityAndOnlyQueriesVipByPublicId() = runTest {
        val publicId = sponsorBlockPublicUserId("synthetic-Community-ID-for-tests")
        assertEquals("4c6abb71a6c77c78b7829390fe686a8171e306825c46df6bb09bb1c98332ef68", publicId)
        val requests = mutableListOf<Request>()
        val api = SponsorBlockCidReplacementApi(Json { ignoreUnknownKeys = true }, { 0L }) { request, _ ->
            requests += request
            when (request.url.encodedPath) {
                "/api/capabilities" -> response(request, 200, """{"cidReplacement":{"reporting":true,"requiresVIP":true}}""")
                "/mirror/api/capabilities" -> response(request, 200, """{"cidReplacement":{"reporting":false,"requiresVIP":true}}""")
                "/api/userInfo" -> response(request, 200, """{"vip":true}""")
                else -> error("Unexpected endpoint ${request.url.encodedPath}")
            }
        }

        repeat(2) {
            assertTrue(api.supportsReporting(CUSTOM))
            assertTrue(api.isFormalVip(CUSTOM, publicId))
        }
        assertFalse(api.supportsReporting("https://custom.example/mirror/api"))
        assertEquals(listOf("/api/capabilities", "/api/userInfo", "/mirror/api/capabilities"), requests.map { it.url.encodedPath })
        assertEquals(setOf("value", "publicUserID"), requests[1].url.queryParameterNames)
        assertEquals("vip", requests[1].url.queryParameter("value"))
        assertEquals(publicId, requests[1].url.queryParameter("publicUserID"))
        assertTrue(requests.all { it.header("Authorization") == null })
    }

    @Test
    fun cidReplacementPinsBearerAndAcceptsOnlyTheRequestedPair() = runTest {
        val privateId = "synthetic-Community-ID-for-tests"
        val candidate = SponsorBlockCidReplacement("BV1bY4y1v7Mb", "41", "42")
        val api = SponsorBlockCidReplacementApi(Json { ignoreUnknownKeys = true }, { 0L }) { request, timeout ->
            assertEquals("Bearer $privateId", request.header("Authorization"))
            assertEquals("/api/cidReplacement", request.url.encodedPath)
            if (request.method == "POST") {
                assertEquals(90L, timeout)
                assertNull(request.url.query)
                val body = requireNotNull(request.body)
                assertTrue(body.isOneShot())
                val buffer = Buffer()
                body.writeTo(buffer)
                assertEquals(Json.encodeToString(SponsorBlockCidReplacement.serializer(), candidate), buffer.readUtf8())
                response(request, 200, """{"videoID":"BV1bY4y1v7Mb","oldCid":"41","newCid":"42","status":"migrated","reason":"segments_partially_migrated"}""")
            } else {
                assertEquals("GET", request.method)
                assertEquals(15L, timeout)
                assertEquals(setOf("videoID", "oldCid", "newCid"), request.url.queryParameterNames)
                assertEquals("42", request.url.queryParameter("newCid"))
                response(request, 200, """{"videoID":"BV1bY4y1v7Mb","oldCid":"41","newCid":"43","status":"migrated"}""")
            }
        }

        assertEquals("migrated", api.request(CUSTOM, privateId, candidate).result?.status)
        assertNull(api.request(CUSTOM, privateId, candidate, statusOnly = true).result)
    }

    @Test
    fun cidMigrationReusesTheHashBucketThenRefreshesOnlyTheCurrentCid() = runTest {
        val bvid = "BV1bY4y1v7Mb"
        val requests = mutableListOf<Request>()
        val loader = segmentLoader { request ->
            requests += request
            val newCid = if (requests.size == 1) "41" else "42"
            response(request, 200, """[{"videoID":"$bvid","segments":[
                {"cid":"$newCid","category":"sponsor","segment":[3,5],"UUID":"migrated","videoDuration":100},
                {"cid":"41","category":"intro","segment":[0,3],"UUID":"stays-old","videoDuration":100}
            ]}]""")
        }
        val categories = listOf(SponsorCategory.SPONSOR, SponsorCategory.INTRO)
        val initial = loader.loadPlayback(bvid, 42L, categories, PRIMARY, includeOtherParts = true)
        assertTrue(initial.current.isEmpty())
        assertEquals(listOf(41L, 41L), initial.otherParts.map { it.cid })
        assertTrue(loader.load(bvid, 42L, categories, PRIMARY).isEmpty())

        val refreshed = loader.loadPlayback(bvid, 42L, categories, PRIMARY, refreshAfterMigration = true)
        assertEquals(listOf("migrated"), refreshed.current.map { it.UUID })
        assertEquals(refreshed.current, loader.load(bvid, 42L, categories, PRIMARY))
        assertEquals(2, requests.size)
        assertTrue(requests.last().cacheControl.noCache)
    }

    @Test
    fun parseServerCatalog_ordersPrimaryFirstDeduplicatesAndSkipsInvalidEntries() {
        val raw = """
            {
              "schemaVersion": 4,
              "updatedAt": "2026-12-12",
              "servers": [
                {
                  "url": "https://mirror-a.example",
                  "role": "mirror",
                  "region": "CN",
                  "mode": "upstream-first",
                  "ipStack": "IPv4",
                  "provider": { "name": "MirrorA" },
                  "referenceLatency": { "approxLatencyMs": 42.6 }
                },
                {
                  "url": "https://primary.example/",
                  "role": "primary",
                  "region": "SG",
                  "mode": "read-write"
                },
                {
                  "url": "https://mirror-a.example/api",
                  "role": "mirror",
                  "region": "DUPLICATE"
                },
                {
                  "url": "ftp://invalid.example",
                  "role": "mirror"
                },
                {
                  "url": "https://bad.example?token=1",
                  "role": "mirror"
                }
              ]
            }
        """.trimIndent()

        val snapshot = requireNotNull(parseSponsorBlockServerCatalog(raw, Json { ignoreUnknownKeys = true }, "https://catalog.test"))

        assertEquals("2026-12-12", snapshot.updatedAt)
        assertEquals(listOf("https://primary.example/api", "https://mirror-a.example/api"), snapshot.nodes.map { it.baseUrl })
        assertTrue(snapshot.nodes[0].isPrimary)
        assertEquals("MirrorA", snapshot.nodes[1].providerName)
        assertEquals(43, snapshot.nodes[1].referenceLatencyMs)
    }

    @Test
    fun serverCatalogClient_fallsBackAcrossCatalogUrlsAndCachesUntilForceRefresh() = runTest {
        var time = 1_000L
        val requestedUrls = mutableListOf<String>()
        val client = SponsorBlockServerCatalogClient(
            json = Json { ignoreUnknownKeys = true },
            nowMs = { time },
            catalogUrls = listOf("https://catalog-primary.test/servers.json", "https://catalog-fallback.test/servers.json"),
        ) { request ->
            requestedUrls += request.url.toString()
            if (request.url.host == "catalog-primary.test") {
                response(request, 502)
            } else {
                response(request, 200, """{"updatedAt":"2026-12-12","servers":[{"url":"https://mirror.example","role":"mirror","region":"HK"}]}""")
            }
        }

        val first = client.fetchCatalog().getOrThrow()
        assertEquals(listOf("https://mirror.example/api"), first.nodes.map { it.baseUrl })
        assertEquals(
            listOf("https://catalog-primary.test/servers.json", "https://catalog-fallback.test/servers.json"),
            requestedUrls,
        )

        // Cached within TTL
        time += 60_000L
        assertEquals(first, client.fetchCatalog().getOrThrow())
        assertEquals(2, requestedUrls.size)

        // Force refresh hits network again
        client.fetchCatalog(forceRefresh = true).getOrThrow()
        assertEquals(4, requestedUrls.size)
    }

    @Test
    fun serverProbe_usesReadyEndpointAndFallsBackToUptimeOnlyOn404Or405() = runTest {
        var clock = 100L
        val probed = mutableListOf<Request>()
        val client = SponsorBlockServerCatalogClient(
            json = Json { ignoreUnknownKeys = true },
            nowMs = { clock },
        ) { request ->
            probed += request
            when (request.url.toString()) {
                "https://modern.example/api/ready" -> {
                    clock += 85L
                    response(request, 200, "OK")
                }
                "https://legacy.example/api/ready" -> {
                    clock += 10L
                    response(request, 404)
                }
                "https://legacy.example/api/status/uptime" -> {
                    clock += 140L
                    response(request, 200, "12345")
                }
                "https://broken.example/api/ready" -> {
                    clock += 50L
                    response(request, 503)
                }
                else -> error("Unexpected probe ${request.url}")
            }
        }

        val modern = client.probeServer("https://modern.example/api")
        assertTrue(modern.reachable)
        assertEquals(85L, modern.latencyMs)

        val legacy = client.probeServer("https://legacy.example/api")
        assertTrue(legacy.reachable)
        assertEquals(140L, legacy.latencyMs)

        val broken = client.probeServer("https://broken.example/api")
        assertFalse(broken.reachable)
        assertNull(broken.latencyMs)
        assertEquals("HTTP 503", broken.message)

        assertTrue(probed.all { it.cacheControl.noCache })
        assertEquals(
            listOf(
                "https://modern.example/api/ready",
                "https://legacy.example/api/ready",
                "https://legacy.example/api/status/uptime",
                "https://broken.example/api/ready",
            ),
            probed.map { it.url.toString() },
        )
    }

    @Test
    fun benchmarkServers_capsConcurrencyAndReportsIncrementalResults() = runTest {
        var inFlight = 0
        var maxObserved = 0
        val gate = CompletableDeferred<Unit>()
        val reported = Collections.synchronizedList(mutableListOf<String>())
        val client = SponsorBlockServerCatalogClient(
            json = Json { ignoreUnknownKeys = true },
            nowMs = { 0L },
        ) { request ->
            val current = synchronized(this) {
                inFlight += 1
                maxObserved = maxOf(maxObserved, inFlight)
                inFlight
            }
            if (current == 2) gate.complete(Unit)
            gate.await()
            synchronized(this) { inFlight -= 1 }
            response(request, 200, "OK")
        }

        val urls = listOf(
            "https://n1.example/api",
            "https://n2.example/api",
            "https://n3.example/api",
            "https://n4.example/api",
        )
        val results = client.benchmarkServers(urls, maxConcurrency = 2) { url, _ ->
            reported += url
        }

        assertEquals(2, maxObserved)
        assertEquals(urls.toSet(), results.keys)
        assertEquals(urls.toSet(), reported.toSet())
    }

    @Test
    fun pickFastestAndSortNodes_prefersWritableFastestAndOrdersByReachability() {
        val readOnlyFast = SponsorBlockServerNode("https://ro.example/api", role = SponsorBlockServerRole.MIRROR, mode = SponsorBlockServerMode.READ_ONLY)
        val writableFast = SponsorBlockServerNode("https://rw-fast.example/api", role = SponsorBlockServerRole.MIRROR, mode = SponsorBlockServerMode.READ_WRITE)
        val writableSlow = SponsorBlockServerNode("https://rw-slow.example/api", role = SponsorBlockServerRole.PRIMARY, mode = SponsorBlockServerMode.READ_WRITE)
        val untested = SponsorBlockServerNode("https://untested.example/api", role = SponsorBlockServerRole.MIRROR)
        val failed = SponsorBlockServerNode("https://failed.example/api", role = SponsorBlockServerRole.MIRROR)
        val nodes = listOf(failed, untested, writableSlow, readOnlyFast, writableFast)
        val statuses = mapOf(
            readOnlyFast.baseUrl to SponsorBlockRepository.ServerStatus(true, "OK", latencyMs = 20L),
            writableFast.baseUrl to SponsorBlockRepository.ServerStatus(true, "OK", latencyMs = 55L),
            writableSlow.baseUrl to SponsorBlockRepository.ServerStatus(true, "OK", latencyMs = 180L),
            failed.baseUrl to SponsorBlockRepository.ServerStatus(false, "HTTP 502"),
        )

        assertEquals(writableFast, pickFastestReachableSponsorServer(nodes, statuses))
        assertEquals(
            readOnlyFast,
            pickFastestReachableSponsorServer(listOf(readOnlyFast, failed), statuses),
        )
        assertEquals(
            listOf(readOnlyFast, writableFast, writableSlow, untested, failed),
            sortSponsorServerNodesByLatency(nodes, statuses),
        )
    }

    @Test
    fun serverRouter_opensCircuitWithBackoffSkipsReadOnlyOnWritesAndRespectsPrivateCustomServer() {
        var time = 0L
        val router = SponsorBlockServerRouter(
            nowMs = { time },
            backoffScheduleMs = listOf(10_000L, 30_000L),
        )
        val mirror1 = "https://mirror1.example/api"
        val mirror2 = "https://mirror2.example/api"

        // Private custom server with no fallbacks never leaks traffic to official backup.
        assertEquals(
            listOf(CUSTOM),
            router.resolveCandidatePool(CUSTOM, emptyList(), PRIMARY, BACKUP),
        )
        // Default primary without explicit fallbacks preserves built-in backup fallback.
        assertEquals(
            listOf(PRIMARY, BACKUP),
            router.resolveCandidatePool(PRIMARY, emptyList(), PRIMARY, BACKUP),
        )

        val pool = listOf(PRIMARY, mirror1, mirror2)
        router.recordFailure(PRIMARY)
        assertEquals(SponsorBlockNodeHealthState.OPEN, router.statusSnapshot(pool)[PRIMARY]?.healthState)
        assertEquals(listOf(mirror1, mirror2), router.selectReadCandidates(pool))

        // After backoff expires, node enters RECOVERING and becomes eligible again.
        time = 10_000L
        assertEquals(SponsorBlockNodeHealthState.RECOVERING, router.statusSnapshot(pool)[PRIMARY]?.healthState)
        router.recordSuccess(mirror1, pool)
        assertEquals(listOf(mirror1, PRIMARY, mirror2), router.selectReadCandidates(pool))

        // When all nodes are open, router still returns the earliest expiring node instead of deadlocking.
        router.recordFailure(mirror1)
        time += 1_000L
        router.recordFailure(mirror2)
        time += 1_000L
        router.recordFailure(PRIMARY)
        assertEquals(mirror1, router.selectReadCandidates(pool).first())

        // Write resolution skips read-only mirrors.
        router.reset()
        val knownNodes = listOf(
            SponsorBlockServerNode(PRIMARY, role = SponsorBlockServerRole.PRIMARY, mode = SponsorBlockServerMode.READ_WRITE),
            SponsorBlockServerNode(mirror1, role = SponsorBlockServerRole.MIRROR, mode = SponsorBlockServerMode.READ_ONLY),
            SponsorBlockServerNode(mirror2, role = SponsorBlockServerRole.MIRROR, mode = SponsorBlockServerMode.READ_WRITE),
        )
        assertEquals(
            mirror2,
            router.resolveWritableServer(mirror1, listOf(mirror2), knownNodes, PRIMARY, BACKUP),
        )
        assertEquals(
            PRIMARY,
            router.resolveWritableServer(mirror1, emptyList(), knownNodes, PRIMARY, BACKUP),
        )
    }

    @Test
    fun segmentLoader_failsOverAcrossMultipleConfiguredMirrorsAndPinsActiveHealthyNode() = runTest {
        var time = 0L
        val mirror1 = "https://mirror1.example/api"
        val mirror2 = "https://mirror2.example/api"
        val router = SponsorBlockServerRouter(nowMs = { time })
        val requests = mutableListOf<String>()
        val body = """[{"videoID":"BV1bY4y1v7Mb","segments":[
            {"cid":"12","category":"sponsor","segment":[3,5],"UUID":"mirror2-seg"}
        ]}]"""
        val loader = SponsorBlockSegmentLoader(
            primaryServer = PRIMARY,
            backupServer = BACKUP,
            json = Json { ignoreUnknownKeys = true },
            nowMs = { time },
            router = router,
            fallbackServersProvider = { listOf(mirror1, mirror2) },
        ) { request ->
            requests += request.url.host
            when (request.url.host) {
                "primary.example" -> response(request, 503)
                "mirror1.example" -> throw java.io.IOException("timeout")
                "mirror2.example" -> response(request, 200, body)
                else -> error("Unexpected host ${request.url.host}")
            }
        }

        val first = loader.load("BV1bY4y1v7Mb", 12L, listOf(SponsorCategory.SPONSOR), PRIMARY).single()
        assertEquals("mirror2-seg", first.UUID)
        assertEquals(mirror2, first.remoteServerBaseUrl)
        assertEquals(listOf("primary.example", "mirror1.example", "mirror2.example"), requests)

        // Subsequent query for a different video routes straight to active healthy mirror2 without hitting open nodes.
        loader.load("BV1xx411c7mD", 1L, listOf(SponsorCategory.SPONSOR), PRIMARY)
        assertEquals(
            listOf("primary.example", "mirror1.example", "mirror2.example", "mirror2.example"),
            requests,
        )
    }

    @Test
    fun wrappedModel_parsesValidPayloadRejectsMalformedAndFollowsTaipeiWindow() {
        val raw = """
            {
              "apiVersion": 1,
              "year": 2025,
              "userName": "Tester",
              "submissions": 12,
              "videos": 9,
              "skips": 340,
              "savedMs": 95000,
              "categories": [{"category": "sponsor", "segments": 10}, {"category": "intro", "segments": 2}],
              "months": [1,0,2,0,3,0,0,4,0,1,0,1],
              "busiestDay": {"date": "2025-08-12", "submissions": 3},
              "firstSubmission": "2025-01-05",
              "topVideos": [{"videoID": "BV1xx411c7mD", "title": "示例视频", "skips": 200}],
              "fastest": {"videoID": "BV1xx411c7mD", "title": null, "afterPublishMs": 45000}
            }
        """.trimIndent()

        val parsed = requireNotNull(parseSponsorBlockWrapped(raw, Json { ignoreUnknownKeys = true }))
        assertEquals(2025, parsed.year)
        assertEquals("Tester", parsed.userName)
        assertEquals(12L, parsed.submissions)
        assertEquals(12, parsed.months.size)
        assertEquals("2025-08-12", parsed.busiestDay?.date)
        assertEquals("BV1xx411c7mD", parsed.topVideos.single().videoId)
        assertEquals(45_000L, parsed.fastest?.afterPublishMs)

        // Wrong months length or apiVersion rejected.
        assertNull(parseSponsorBlockWrapped(raw.replace("\"apiVersion\": 1", "\"apiVersion\": 2"), Json))
        assertNull(parseSponsorBlockWrapped(raw.replace("[1,0,2,0,3,0,0,4,0,1,0,1]", "[1,2,3]"), Json))

        // Taipei window checks: 2026-12-31 UTC+8 -> 2026; 2027-02-06 UTC+8 (Lunar New Year) -> 2026; 2027-02-13 UTC+8 -> closed.
        assertEquals(2026, sponsorBlockWrappedWindowYear(Instant.parse("2026-12-31T01:00:00Z").toEpochMilli()))
        assertEquals(2026, sponsorBlockWrappedWindowYear(Instant.parse("2027-02-06T00:00:00Z").toEpochMilli()))
        assertNull(sponsorBlockWrappedWindowYear(Instant.parse("2027-02-13T00:00:00Z").toEpochMilli()))
        assertEquals(2026, defaultSponsorBlockWrappedYear(Instant.parse("2027-02-13T00:00:00Z").toEpochMilli()))
    }

    private fun segmentLoader(
        nowMs: () -> Long = { 0L },
        execute: suspend (Request) -> Response,
    ) = SponsorBlockSegmentLoader(PRIMARY, BACKUP, Json { ignoreUnknownKeys = true }, nowMs, execute = execute)

    private fun response(
        request: Request,
        code: Int,
        body: String = "",
        header: Pair<String, String>? = null,
    ): Response = Response.Builder()
        .request(request)
        .protocol(Protocol.HTTP_1_1)
        .code(code)
        .message("SponsorBlock")
        .body(body.toResponseBody())
        .apply { header?.let { (name, value) -> this.header(name, value) } }
        .build()

    private companion object {
        const val PRIMARY = "https://primary.example/api"
        const val BACKUP = "https://backup.example/api"
        const val CUSTOM = "https://custom.example/api"
    }

}
