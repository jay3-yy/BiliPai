package com.android.purebilibili.core.network

import com.android.purebilibili.data.repository.encodeCommentMentions
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

class CommentPostRequestTest {
    @Test
    fun `plain and nested posts use the selected session and preserve user input`() = runBlocking {
        val requests = mutableListOf<Request>()
        // 终端拦截器直接返回回执，验证 Retrofit 表单经过账号处理后的最终请求。
        val client = OkHttpClient.Builder().addInterceptor(AccountCookieInterceptor()).addInterceptor { chain ->
            val request = chain.request()
            requests.add(request)
            Response.Builder().request(request).protocol(Protocol.HTTP_1_1).code(200).message("OK")
                .body("""{"code":0,"data":{"rpid_str":"42"}}""".toResponseBody("application/json".toMediaType()))
                .build()
        }.build()
        try {
            val api = Retrofit.Builder().baseUrl("https://api.bilibili.com/").client(client)
                .addConverterFactory(Json.asConverterFactory("application/json".toMediaType()))
                .build().create(BilibiliApi::class.java)
            val session = AccountCookieSession.from("session-${java.util.UUID.randomUUID()}", "test-csrf", 5L, "device")
            val message = "文字 + & [微笑]"
            val pictures = """[{"img_src":"https://example.invalid/p.png"}]"""
            val response = api.addReply(oid = 11, message = message, atNameToMid = encodeCommentMentions(emptyMap()), csrf = "test-csrf", session = session)
            assertEquals("42", response.data?.rpidStr)
            api.addReply(
                oid = 11, type = 17, message = "$message @小明 ", root = 30, parent = 31, pictures = pictures,
                atNameToMid = encodeCommentMentions(mapOf("小明" to 5000000001L)),
                syncToDynamic = 1, csrf = "test-csrf", session = session,
            )
            val forms = requests.map { request ->
                assertEquals("/x/v2/reply/add", request.url.encodedPath)
                assertEquals("POST", request.method)
                assertSame(session, request.tag(AccountCookieSession::class.java))
                assertEquals("5", request.header("x-bili-mid"))
                assertEquals("android64", request.header("app-key"))
                val form = request.body as FormBody
                (0 until form.size).associate { form.name(it) to form.value(it) }
            }
            val plain = mapOf("oid" to "11", "type" to "1", "message" to message, "csrf" to "test-csrf")
            assertEquals(listOf(plain, plain + mapOf(
                "message" to "$message @小明 ", "at_name_to_mid" to """{"小明":5000000001}""",
                "type" to "17", "root" to "30", "parent" to "31", "pictures" to pictures, "sync_to_dynamic" to "1",
            )), forms)
        } finally {
            client.dispatcher.executorService.shutdown()
            client.connectionPool.evictAll()
        }
    }
}
