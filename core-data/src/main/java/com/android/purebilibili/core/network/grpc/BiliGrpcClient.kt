package com.android.purebilibili.core.network.grpc

import com.android.purebilibili.core.network.CoreDataLog
import com.android.purebilibili.core.network.NetworkModule
import com.android.purebilibili.core.network.purposeAccount
import com.android.purebilibili.core.store.AccountPurpose
import com.android.purebilibili.core.store.TokenManager
import okhttp3.CookieJar
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import java.util.Base64
import java.util.UUID
import com.android.purebilibili.data.core.R
import com.android.purebilibili.core.util.coreDataLocalizedString

private const val GRPC_HD_USER_AGENT =
    "Mozilla/5.0 BiliDroid/2.0.1 (bbcallen@gmail.com) os/android model/android_hd mobi_app/android_hd build/2001100 channel/master innerVer/2001100 osVer/15 network/2"
private const val GRPC_SEARCH_USER_AGENT =
    "Mozilla/5.0 BiliDroid/8.43.0 (bbcallen@gmail.com) os/android model/android mobi_app/android build/8430300 channel/master innerVer/8430300 osVer/15 network/2"

private const val GRPC_HD_USER_AGENT =
    "Mozilla/5.0 BiliDroid/2.0.1 (bbcallen@gmail.com) os/android model/android_hd mobi_app/android_hd build/2001100 channel/master innerVer/2001100 osVer/15 network/2"
private const val GRPC_SEARCH_USER_AGENT =
    "Mozilla/5.0 BiliDroid/8.43.0 (bbcallen@gmail.com) os/android model/android mobi_app/android build/8430300 channel/master innerVer/8430300 osVer/15 network/2"

enum class BiliGrpcProfile(
    internal val deviceMobiApp: String,
    internal val includeAccount: Boolean,
    internal val build: Int = 2001100,
    internal val version: String = "2.0.1",
    internal val userAgent: String = GRPC_HD_USER_AGENT,
) {
    ANDROID_HD("android_hd", true),
    // 公开动态摘要由 Device.mobi_app 选择主端结构，不携带或切换用户登录凭据。
    DYNAMIC_PREVIEW_GUEST("android", false),
    // 搜索主链对齐官方 Android 客户端版本，避免被服务端按 HD 旧版本降级。
    ANDROID_SEARCH(
        deviceMobiApp = "android",
        includeAccount = true,
        build = 8430300,
        version = "8.43.0",
        userAgent = GRPC_SEARCH_USER_AGENT,
    ),
}

/** Keep transport status and numeric Bilibili business errors separate from display text. */
class BiliGrpcException(
    val httpCode: Int,
    val grpcStatus: String?,
    val grpcMessage: String?,
) : IllegalStateException(coreDataLocalizedString(R.string.cd_grpc_req_fail_fmt, "请求失败：HTTP $httpCode，gRPC $grpcStatus，${grpcMessage.orEmpty()}", httpCode, grpcStatus.orEmpty(), grpcMessage.orEmpty())) {
    val businessCode: Int? =
        if (httpCode in 200..299 && grpcStatus == "2") grpcMessage?.toIntOrNull() else null
}

// gRPC 直连客户端为共享网络能力，手机与 TV 的评论、私信分享均通过它调用。
object BiliGrpcClient {
    private const val TRACE_ID = "11111111111111111111111111111111:1111111111111111:0:0"
    private val grpcMediaType = "application/grpc".toMediaType()
    private val dynamicPreviewClient by lazy {
        NetworkModule.guestOkHttpClient.newBuilder()
            // App gRPC 不能经过游客 Web 的 UA/Origin/Referer 或 CookieJar 改写。
            .cookieJar(CookieJar.NO_COOKIES)
            .apply { interceptors().clear() }
            .build()
    }

    internal data class GrpcAccountSnapshot(
        val buvid: String,
        val sessData: String?,
        val csrf: String?,
        val mid: Long?,
        val accessToken: String?,
    )

    internal fun snapshotAccountCredentials(
        includeAccount: Boolean,
        expectedAccountMid: Long? = null,
        accountPurpose: AccountPurpose? = null,
    ): GrpcAccountSnapshot {
        if (includeAccount) {
            TokenManager.awaitRestore()
            if (accountPurpose != null && expectedAccountMid == null) {
                purposeAccount(accountPurpose)?.let { dedicated ->
                    val buvid = dedicated.buvid3.takeIf { it.isNotBlank() } ?: resolveBuvid()
                    return GrpcAccountSnapshot(
                        buvid = buvid,
                        sessData = dedicated.sessData.takeIf { it.isNotBlank() },
                        csrf = dedicated.csrf.takeIf { it.isNotBlank() },
                        mid = dedicated.mid.takeIf { it > 0L },
                        accessToken = dedicated.accessToken.takeIf { it.isNotBlank() },
                    )
                }
            }
        }
        return synchronized(TokenManager) {
            val buvid = resolveBuvid()
            if (!includeAccount) {
                GrpcAccountSnapshot(
                    buvid = buvid,
                    sessData = null,
                    csrf = null,
                    mid = null,
                    accessToken = null,
                )
            } else {
                val mid = TokenManager.midCache?.takeIf { it > 0L }
                if (expectedAccountMid != null) {
                    check(mid == expectedAccountMid) { coreDataLocalizedString(R.string.cd_acct_switched_retry, "账号已切换，请重新操作") }
                }
                GrpcAccountSnapshot(
                    buvid = buvid,
                    sessData = TokenManager.sessDataCache?.takeIf { it.isNotBlank() },
                    csrf = TokenManager.csrfCache?.takeIf { it.isNotBlank() },
                    mid = mid,
                    accessToken = TokenManager.accessTokenCache?.takeIf { it.isNotBlank() },
                )
            }
        }
    }

    /** 请求随调用方协程取消，取消关联覆盖响应体读取阶段。 */
    suspend fun requestCancellable(
        path: String,
        message: ByteArray,
        profile: BiliGrpcProfile = BiliGrpcProfile.ANDROID_HD,
        baseUrl: String = "https://app.bilibili.com",
        expectedAccountMid: Long? = null,
        accountPurpose: AccountPurpose? = null,
    ): ByteArray {
        val request = buildRequest(
            path = path,
            body = ProtoWire.frame(message).toRequestBody(grpcMediaType),
            profile = profile,
            baseUrl = baseUrl,
            expectedAccountMid = expectedAccountMid,
            accountPurpose = accountPurpose,
        )
        val client = if (profile.includeAccount) NetworkModule.okHttpClient else dynamicPreviewClient
        return client.newCall(request).awaitGrpcPayload(path)
    }

    internal fun buildRequest(
        path: String,
        body: okhttp3.RequestBody,
        profile: BiliGrpcProfile = BiliGrpcProfile.ANDROID_HD,
        baseUrl: String = "https://app.bilibili.com",
        expectedAccountMid: Long? = null,
        accountPurpose: AccountPurpose? = null,
    ): Request {
        val url = "$baseUrl$path"
        val snapshot = snapshotAccountCredentials(
            includeAccount = profile.includeAccount,
            expectedAccountMid = expectedAccountMid,
            accountPurpose = accountPurpose,
        )
        val buvid = snapshot.buvid
        return Request.Builder()
            .url(url)
            .post(body)
            .header("content-type", "application/grpc")
            .header("grpc-encoding", "gzip")
            .header("gzip-accept-encoding", "gzip,identity")
            .header("user-agent", profile.userAgent)
            .header("bili-http-engine", "cronet")
            .header("x-bili-trace-id", TRACE_ID)
            .header("buvid", buvid)
            .header("cookie", if (profile.includeAccount) buildCookieHeader(snapshot) else "buvid3=$buvid")
            .header("x-bili-metadata-bin", buildMetadataHeader(buvid, profile, snapshot.accessToken))
            .header("x-bili-device-bin", buildDeviceHeader(buvid, profile))
            .header("x-bili-fawkes-req-bin", buildFawkesHeader(profile))
            .header("x-bili-network-bin", buildNetworkHeader())
            .header("x-bili-locale-bin", buildLocaleHeader())
            .apply {
                if (profile.includeAccount && !snapshot.accessToken.isNullOrBlank()) {
                    header("authorization", "identify_v1 ${snapshot.accessToken}")
                }
            }
            .build()
    }

    internal fun buildMetadataHeader(
        buvid: String = resolveBuvid(),
        profile: BiliGrpcProfile = BiliGrpcProfile.ANDROID_HD,
        accessToken: String? = TokenManager.accessTokenCache,
    ): String {
        val accessKey = accessToken?.takeIf { profile.includeAccount && it.isNotBlank() }
        val fields = mutableListOf<ByteArray>()
        if (!accessKey.isNullOrBlank()) {
            fields += ProtoWire.string(1, accessKey)
        }
        val mobiApp = if (profile == BiliGrpcProfile.DYNAMIC_PREVIEW_GUEST) "android_hd" else profile.deviceMobiApp
        fields += ProtoWire.string(2, mobiApp)
        fields += ProtoWire.string(3, "android")
        fields += ProtoWire.int32(4, profile.build)
        fields += ProtoWire.string(5, "master")
        fields += ProtoWire.string(6, buvid)
        fields += ProtoWire.string(7, "android")
        return encodeBase64(ProtoWire.message(*fields.toTypedArray()))
    }

    internal fun buildDeviceHeader(
        buvid: String = resolveBuvid(),
        profile: BiliGrpcProfile = BiliGrpcProfile.ANDROID_HD,
    ): String {
        val fields = arrayOf(
            ProtoWire.int32(1, 5),
            ProtoWire.int32(2, profile.build),
            ProtoWire.string(3, buvid),
            ProtoWire.string(4, profile.deviceMobiApp),
            ProtoWire.string(5, "android"),
            ProtoWire.string(6, "android"),
            ProtoWire.string(7, "master"),
            ProtoWire.string(8, "android"),
            ProtoWire.string(9, "android"),
            ProtoWire.string(10, "15"),
            ProtoWire.string(13, profile.version)
        )
        return encodeBase64(ProtoWire.message(*fields))
    }

    internal fun buildFawkesHeader(profile: BiliGrpcProfile = BiliGrpcProfile.ANDROID_HD): String {
        val sessionId = UUID.randomUUID().toString().replace("-", "").take(8)
        val appKey = if (profile == BiliGrpcProfile.DYNAMIC_PREVIEW_GUEST) "android_hd" else profile.deviceMobiApp
        val fields = arrayOf(
            ProtoWire.string(1, appKey),
            ProtoWire.string(2, "prod"),
            ProtoWire.string(3, sessionId)
        )
        return encodeBase64(ProtoWire.message(*fields))
    }

    internal fun buildNetworkHeader(): String {
        return encodeBase64(ProtoWire.message(ProtoWire.int32(1, 1)))
    }

    internal fun buildLocaleHeader(): String {
        val localeIds = ProtoWire.message(
            ProtoWire.string(1, "zh"),
            ProtoWire.string(2, "Hans"),
            ProtoWire.string(3, "CN")
        )
        val locale = ProtoWire.message(
            ProtoWire.bytes(1, localeIds),
            ProtoWire.bytes(2, localeIds),
            ProtoWire.string(3, "Asia/Shanghai")
        )
        return encodeBase64(locale)
    }

    internal fun buildCookieHeader(
        snapshot: GrpcAccountSnapshot = snapshotAccountCredentials(includeAccount = true),
    ): String {
        val cookies = mutableListOf("buvid3=${snapshot.buvid}")
        snapshot.sessData?.takeIf { it.isNotBlank() }?.let {
            cookies += "SESSDATA=$it"
        }
        snapshot.csrf?.takeIf { it.isNotBlank() }?.let {
            cookies += "bili_jct=$it"
        }
        snapshot.mid?.takeIf { it > 0L }?.let {
            cookies += "DedeUserID=$it"
        }
        return cookies.joinToString("; ")
    }

    internal fun resolveBuvid(): String {
        val cached = TokenManager.buvid3Cache
        if (!cached.isNullOrBlank()) return cached
        val generated = UUID.randomUUID().toString().replace("-", "") + "infoc"
        TokenManager.buvid3Cache = generated
        return generated
    }

    internal fun encodeBase64(bytes: ByteArray): String {
        return Base64.getEncoder().encodeToString(bytes)
    }
}

internal suspend fun Call.awaitGrpcPayload(path: String): ByteArray = suspendCancellableCoroutine { continuation ->
    continuation.invokeOnCancellation { cancel() }
    enqueue(object : Callback {
        override fun onFailure(call: Call, e: IOException) {
            continuation.resumeWithException(e)
        }

        override fun onResponse(call: Call, response: Response) {
            val payload = try {
                response.use {
                    if (!continuation.isActive) return
                    decodeGrpcResponse(it, path)
                }
            } catch (error: Exception) {
                continuation.resumeWithException(error)
                return
            }
            continuation.resume(payload)
        }
    })
}

private fun decodeGrpcResponse(response: Response, path: String): ByteArray {
    val body = response.body.bytes()
    val trailers = runCatching { response.trailers() }.getOrNull()
    val grpcStatus = response.header("grpc-status") ?: trailers?.get("grpc-status")
    val grpcMessage = response.header("grpc-message") ?: trailers?.get("grpc-message")
    if (!response.isSuccessful || grpcStatus != null && grpcStatus != "0") {
        CoreDataLog.w(
            "BiliGrpc",
            "gRPC request failed: path=$path http=${response.code} grpc=$grpcStatus message=${grpcMessage.orEmpty()}"
        )
        throw BiliGrpcException(response.code, grpcStatus, grpcMessage)
    }
    return ProtoWire.unframe(body)
}
