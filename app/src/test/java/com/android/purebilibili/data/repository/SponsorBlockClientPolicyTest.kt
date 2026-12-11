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
        time = 29_999L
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

    private fun segmentLoader(
        nowMs: () -> Long = { 0L },
        execute: suspend (Request) -> Response,
    ) = SponsorBlockSegmentLoader(PRIMARY, BACKUP, Json { ignoreUnknownKeys = true }, nowMs, execute)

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
