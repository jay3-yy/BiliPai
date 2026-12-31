package com.android.purebilibili.core.plugin.bpx

import com.android.purebilibili.core.plugin.web.SandboxHttpCalls
import kotlinx.coroutines.runBlocking
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/**
 * QuickJS 沙盒端到端行为测试：
 * 覆盖脚本执行、SSE 流式回调、Jsoup `BiliPai.html.parse`、加密原语、
 * `permissions.storage` 强制拦截、死循环超时中断与语法校验。
 */
class BpxQuickJsEngineTest {

    private class FakeHttpExecutor(
        private val onGet: (String) -> BpxHttpResponse = { BpxHttpResponse(200, "<html><title>Mock</title><body><p class='msg'>Hello QuickJS</p></body></html>") },
        private val sseChunks: List<String> = listOf("""{"delta":"第一段"}""", """{"delta":"第二段"}"""),
    ) : BpxHttpExecutor {
        override suspend fun get(
            url: String,
            headers: Map<String, String>,
            allowedDomains: Set<String>,
            calls: SandboxHttpCalls,
        ): BpxHttpResponse {
            BpxNetworkGuard.validateUrl(url, allowedDomains)
            return onGet(url)
        }

        override suspend fun post(
            url: String,
            body: String,
            headers: Map<String, String>,
            allowedDomains: Set<String>,
            calls: SandboxHttpCalls,
        ): BpxHttpResponse {
            BpxNetworkGuard.validateUrl(url, allowedDomains)
            return BpxHttpResponse(200, """{"echo":$body}""")
        }

        override suspend fun request(
            url: String,
            method: String,
            body: String?,
            headers: Map<String, String>,
            allowedDomains: Set<String>,
            calls: SandboxHttpCalls,
            followRedirects: Boolean,
        ): BpxHttpResponse {
            BpxNetworkGuard.validateUrl(url, allowedDomains)
            val normalized = method.trim().uppercase()
            require(normalized in OkHttpBpxHttpExecutor.ALLOWED_HTTP_METHODS) {
                "不支持的 HTTP 方法: $normalized"
            }
            return BpxHttpResponse(
                status = 200,
                body = if (normalized == "HEAD") "" else """{"method":"$normalized","body":"${body.orEmpty()}"}""",
                headers = mapOf("x-method" to normalized),
            )
        }

        override suspend fun streamSse(
            url: String,
            method: String,
            body: String,
            headers: Map<String, String>,
            allowedDomains: Set<String>,
            calls: SandboxHttpCalls,
            onEvent: suspend (String) -> Unit,
        ) {
            BpxNetworkGuard.validateUrl(url, allowedDomains)
            for (chunk in sseChunks) {
                onEvent(chunk)
            }
        }
    }

    @Test
    fun quickJsEngine_executesHtmlCryptoStorageSseAndCapturesLogs() = runBlocking {
        val storageDir: File = Files.createTempDirectory("bpx_qjs_storage").toFile()
        BpxRuntimeLogStore.clear("community.test.qjs")
        try {
            val engine = BpxQuickJsEngine(httpExecutor = FakeHttpExecutor())
            val emitted = mutableListOf<String>()
            val script = """
                globalThis.BPX = {
                  manifest: { bpxVersion: 2, id: "community.test.qjs", name: "QJS", author: { name: "T" }, mounts: [{ slot: "detail.companion", entry: "run" }] },
                  handlers: {
                    async run(ctx, settings, emit) {
                      BiliPai.log("info", "start:" + ctx.bvid);
                      const resp = await BiliPai.http.get("https://api.example.com/page");
                      if (!resp.ok || resp.status !== 200) throw new Error("expected ok=true");
                      const doc = BiliPai.html.parse(resp.body);
                      const msg = doc.selectOne("p.msg")?.text || "";
                      await BiliPai.storage.set("last", msg);
                      const cached = await BiliPai.storage.get("last");
                      const hash = BiliPai.crypto.sha256("abc");
                      let streamed = "";
                      await BiliPai.http.streamSse("https://api.example.com/sse", { method: "POST", body: "{}" }, (ev) => {
                        streamed += JSON.parse(ev.data).delta;
                        emit({ partial: streamed });
                      });
                      return { title: doc.title, cached, hashPrefix: hash.slice(0, 8), streamed, limit: settings.limit };
                    }
                  }
                };
            """.trimIndent()

            val result = engine.execute(
                BpxQuickJsExecutionRequest(
                    extensionId = "community.test.qjs",
                    slot = "detail.companion",
                    script = script,
                    entryFunction = "run",
                    arg1Json = """{"bvid":"BV1xx"}""",
                    arg2Json = """{"limit":800}""",
                    allowedDomains = setOf("api.example.com"),
                    allowStorage = true,
                    storageDir = storageDir,
                    timeoutMs = 5_000L,
                    onEmit = { emitted.add(it) },
                )
            )

            assertTrue(result.contains("Hello QuickJS"))
            assertTrue(result.contains("ba7816bf")) // sha256("abc")
            assertTrue(result.contains("第一段第二段"))
            assertTrue(result.contains("800"))
            assertEquals(2, emitted.size)
            val logs = BpxRuntimeLogStore.logsFor("community.test.qjs")
            assertTrue(logs.any { it.message.contains("start:BV1xx") })
        } finally {
            storageDir.deleteRecursively()
        }
    }

    @Test
    fun quickJsEngine_blocksUndeclaredStorageAndInterruptsInfiniteLoop() = runBlocking {
        val storageDir: File = Files.createTempDirectory("bpx_qjs_perm").toFile()
        try {
            val engine = BpxQuickJsEngine(httpExecutor = FakeHttpExecutor())
            val storageScript = """
                globalThis.BPX = {
                  handlers: {
                    async run() {
                      await BiliPai.storage.set("k", "v");
                      return { ok: true };
                    }
                  }
                };
            """.trimIndent()

            val permError = assertFailsWith<Exception> {
                engine.execute(
                    BpxQuickJsExecutionRequest(
                        extensionId = "community.test.nostorage",
                        slot = "detail.companion",
                        script = storageScript,
                        entryFunction = "run",
                        arg1Json = "{}",
                        arg2Json = "{}",
                        allowedDomains = emptySet(),
                        allowStorage = false,
                        storageDir = storageDir,
                        timeoutMs = 3_000L,
                    )
                )
            }
            assertTrue(permError.message.orEmpty().contains("permissions.storage"))

            val infiniteLoopScript = """
                globalThis.BPX = {
                  handlers: {
                    run() {
                      while (true) {}
                    }
                  }
                };
            """.trimIndent()
            val timeoutError = assertFailsWith<IllegalStateException> {
                engine.execute(
                    BpxQuickJsExecutionRequest(
                        extensionId = "community.test.loop",
                        slot = "home.lens",
                        script = infiniteLoopScript,
                        entryFunction = "run",
                        arg1Json = "{}",
                        arg2Json = "{}",
                        allowedDomains = emptySet(),
                        allowStorage = false,
                        storageDir = storageDir,
                        timeoutMs = 600L,
                    )
                )
            }
            assertTrue(timeoutError.message.orEmpty().contains("超时") || timeoutError.message.orEmpty().contains("中止"))

            assertTrue(engine.verifySyntax("globalThis.BPX = { handlers: {} };").isSuccess)
            assertTrue(engine.verifySyntax("function broken( {").isFailure)
        } finally {
            storageDir.deleteRecursively()
        }
    }

    @Test
    fun quickJsEngine_logsSseCallbackErrorWithoutBreakingStream() = runBlocking {
        val storageDir: File = Files.createTempDirectory("bpx_qjs_sse_err").toFile()
        BpxRuntimeLogStore.clear("community.test.sse_err")
        try {
            val engine = BpxQuickJsEngine(httpExecutor = FakeHttpExecutor())
            val script = """
                globalThis.BPX = {
                  handlers: {
                    async run() {
                      let count = 0;
                      await BiliPai.http.streamSse("https://api.example.com/sse", { method: "POST", body: "{}" }, () => {
                        count++;
                        if (count === 1) throw new Error("callback boom");
                      });
                      return { count };
                    }
                  }
                };
            """.trimIndent()
            val result = engine.execute(
                BpxQuickJsExecutionRequest(
                    extensionId = "community.test.sse_err",
                    slot = "detail.companion",
                    script = script,
                    entryFunction = "run",
                    arg1Json = "{}",
                    arg2Json = "{}",
                    allowedDomains = setOf("api.example.com"),
                    allowStorage = false,
                    storageDir = storageDir,
                    timeoutMs = 3_000L,
                )
            )
            assertTrue(result.contains("\"count\":2"))
            val logs = BpxRuntimeLogStore.logsFor("community.test.sse_err")
            assertTrue(logs.any { it.level == BpxLogLevel.WARN && it.message.contains("callback boom") })
        } finally {
            storageDir.deleteRecursively()
        }
    }

    @Test
    fun htmlSession_rejectsOversizedFragmentAndReusesCachedFragment() {
        val session = BpxHtmlSession(maxHtmlBytes = 128, maxFragmentCacheDocs = 2, maxCacheableFragmentBytes = 128)
        session.use {
            val fragment = "<div class='card'><a class='t'>Hi</a><span class='s'>12</span></div>"
            assertTrue(it.selectOneFragment(fragment, "a.t").contains("Hi"))
            assertTrue(it.selectOneFragment(fragment, "span.s").contains("12"))
            val oversized = "<p>" + "x".repeat(200) + "</p>"
            assertFailsWith<IllegalArgumentException> {
                it.selectFragment(oversized, "p")
            }
            assertFailsWith<IllegalArgumentException> {
                it.selectOneFragment(oversized, "p")
            }
        }
    }

    @Test
    fun quickJsEngine_supportsHttpRequestMethodsAndStorageClear() = runBlocking {
        val storageDir: File = Files.createTempDirectory("bpx_qjs_req_clear").toFile()
        try {
            val engine = BpxQuickJsEngine(httpExecutor = FakeHttpExecutor())
            val script = """
                globalThis.BPX = {
                  handlers: {
                    async run() {
                      const putRes = await BiliPai.http.request("https://api.example.com/note/1", {
                        method: "PUT",
                        body: "updated",
                        headers: { "X-Test": "1" }
                      });
                      const headRes = await BiliPai.http.request("https://api.example.com/note/1", { method: "HEAD" });
                      await BiliPai.storage.set("k1", "v1");
                      await BiliPai.storage.set("k2", "v2");
                      await BiliPai.storage.clear();
                      const k1 = await BiliPai.storage.get("k1");
                      const k2 = await BiliPai.storage.get("k2");
                      return {
                        putBody: putRes.body,
                        headHeader: headRes.headers["x-method"],
                        headBody: headRes.body,
                        cleared: k1 === null && k2 === null
                      };
                    }
                  }
                };
            """.trimIndent()

            val result = engine.execute(
                BpxQuickJsExecutionRequest(
                    extensionId = "community.test.req_clear",
                    slot = "detail.companion",
                    script = script,
                    entryFunction = "run",
                    arg1Json = "{}",
                    arg2Json = "{}",
                    allowedDomains = setOf("api.example.com"),
                    allowStorage = true,
                    storageDir = storageDir,
                    timeoutMs = 5_000L,
                )
            )
            assertTrue(result.contains("PUT"))
            assertTrue(result.contains("updated"))
            assertTrue(result.contains("HEAD"))
            assertTrue(result.contains("\"cleared\":true"))

            val badMethodScript = """
                globalThis.BPX = {
                  handlers: {
                    async run() {
                      return await BiliPai.http.request("https://api.example.com/x", { method: "TRACE" });
                    }
                  }
                };
            """.trimIndent()
            assertFailsWith<Exception> {
                engine.execute(
                    BpxQuickJsExecutionRequest(
                        extensionId = "community.test.bad_method",
                        slot = "detail.companion",
                        script = badMethodScript,
                        entryFunction = "run",
                        arg1Json = "{}",
                        arg2Json = "{}",
                        allowedDomains = setOf("api.example.com"),
                        allowStorage = false,
                        storageDir = storageDir,
                        timeoutMs = 3_000L,
                    )
                )
            }
        } finally {
            storageDir.deleteRecursively()
        }
    }
}
