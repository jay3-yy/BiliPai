package com.android.purebilibili.data.repository

import com.android.purebilibili.core.network.NetworkModule
import com.android.purebilibili.data.model.response.SponsorCategory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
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
    }

}
