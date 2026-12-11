package com.android.purebilibili.data.repository

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okio.BufferedSink
import okio.ByteString.Companion.encodeUtf8
import java.io.IOException

@Serializable
internal data class SponsorBlockCidReplacement(val videoID: String, val oldCid: String, val newCid: String)

@Serializable
internal data class SponsorBlockCidReplacementResult(
    val videoID: String,
    val oldCid: String,
    val newCid: String,
    val status: String,
    val retryAfter: Long = 0L,
)

internal data class SponsorBlockCidReplacementResponse(
    val httpCode: Int,
    val retryAfterHeader: String?,
    val result: SponsorBlockCidReplacementResult?,
)

internal class SponsorBlockCidReplacementApi(
    private val json: Json,
    nowMs: () -> Long,
    private val execute: suspend (Request, Long) -> Response,
) {
    @Serializable
    private data class Capabilities(val cidReplacement: MigrationCapability? = null)

    @Serializable
    private data class MigrationCapability(val reporting: Boolean = false, val requiresVIP: Boolean = false)

    @Serializable
    private data class UserInfo(val vip: Boolean = false)

    private data class VipKey(val server: String, val publicId: String)

    private val capabilities = OnDemandRequestCache<String, Boolean>(16, CACHE_MS, nowMs = nowMs)
    private val vip = OnDemandRequestCache<VipKey, Boolean>(16, CACHE_MS, nowMs = nowMs)

    suspend fun supportsReporting(server: String): Boolean = capabilities.getOrLoad(server) {
        val request = Request.Builder().url("$server/capabilities").build()
        execute(request, 5).use { response ->
            when (response.code) {
                200 -> decode<Capabilities>(response).cidReplacement?.let { it.reporting && it.requiresVIP } == true
                404, 405, 429, 500, 501, 502, 503, 504 -> false
                else -> throw SponsorBlockRepository.SponsorBlockRequestException(response.code)
            }
        }
    }

    suspend fun isFormalVip(server: String, publicId: String): Boolean = vip.getOrLoad(VipKey(server, publicId)) {
        val url = "$server/userInfo".toHttpUrl().newBuilder()
            .addQueryParameter("publicUserID", publicId)
            .addQueryParameter("value", "vip")
            .build()
        execute(Request.Builder().url(url).build(), 5).use { response ->
            when (response.code) {
                200 -> decode<UserInfo>(response).vip
                403, 404, 429, 500, 502, 503, 504 -> false
                else -> throw SponsorBlockRepository.SponsorBlockRequestException(response.code)
            }
        }
    }

    suspend fun request(
        server: String,
        privateId: String,
        candidate: SponsorBlockCidReplacement,
        statusOnly: Boolean = false,
    ): SponsorBlockCidReplacementResponse = withContext(Dispatchers.IO) {
        val endpoint = "$server/cidReplacement".toHttpUrl()
        require(endpoint.isHttps)
        val builder = Request.Builder().header("Authorization", "Bearer $privateId")
        if (statusOnly) {
            builder.url(endpoint.newBuilder()
                .addQueryParameter("videoID", candidate.videoID)
                .addQueryParameter("oldCid", candidate.oldCid)
                .addQueryParameter("newCid", candidate.newCid)
                .build())
        } else {
            val body = json.encodeToString(SponsorBlockCidReplacement.serializer(), candidate)
                .toRequestBody("application/json".toMediaType())
            builder.url(endpoint).post(object : RequestBody() {
                override fun contentType() = body.contentType()
                override fun contentLength() = body.contentLength()
                override fun isOneShot() = true
                override fun writeTo(sink: BufferedSink) = body.writeTo(sink)
            })
        }
        execute(builder.build(), if (statusOnly) 15 else 90).use { response ->
            val result = if (response.code == 200) decodeResult(response, candidate) else null
            SponsorBlockCidReplacementResponse(response.code, response.header("Retry-After"), result)
        }
    }

    private fun decodeResult(response: Response, candidate: SponsorBlockCidReplacement): SponsorBlockCidReplacementResult? =
        try {
            decode<SponsorBlockCidReplacementResult>(response).takeIf {
                it.videoID == candidate.videoID && it.oldCid == candidate.oldCid && it.newCid == candidate.newCid &&
                    it.status in setOf("migrated", "rejected", "inconclusive")
            }
        } catch (_: SerializationException) {
            null
        }

    private inline fun <reified T> decode(response: Response): T {
        val bytes = response.peekBody(MAX_RESPONSE_BYTES + 1).bytes()
        if (bytes.size > MAX_RESPONSE_BYTES) throw IOException("CID replacement response too large")
        return json.decodeFromString(bytes.decodeToString())
    }

    private companion object {
        const val CACHE_MS = 5 * 60 * 1_000L
        const val MAX_RESPONSE_BYTES = 1024 * 1024L
    }
}

internal suspend fun sponsorBlockPublicUserId(privateId: String): String = withContext(Dispatchers.Default) {
    var hash = privateId
    repeat(5_000) { hash = hash.encodeUtf8().sha256().hex() }
    hash
}
