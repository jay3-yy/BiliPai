package com.android.purebilibili.feature.settings

import java.net.SocketTimeoutException
import okio.Buffer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SettingsAssistantProtocolTest {

    @Test
    fun endpointValidationAllowsHttpsAndLocalHttpButRejectsPublicHttpAndCredentials() {
        assertEquals(
            "https://api.openai.com/v1/chat/completions",
            validateAssistantEndpoint("  https://api.openai.com/v1/chat/completions "),
        )
        assertEquals(
            "http://127.0.0.1:11434/v1/chat/completions",
            validateAssistantEndpoint("http://127.0.0.1:11434/v1/chat/completions"),
        )
        for (host in listOf("192.168.1.20", "10.0.0.5", "172.16.1.2", "model.local", "model.lan")) {
            assertEquals("http://$host/v1", validateAssistantEndpoint("http://$host/v1"))
        }
        assertFailsWith<AssistantConfigException> { validateAssistantEndpoint("http://x.localhost/v1") }
        assertFailsWith<AssistantConfigException> { validateAssistantEndpoint("https://example.com/api?key=secret") }
        assertTrue(isLocalHttpEndpoint("http://[::1]:11434/v1"))
        assertEquals(
            "http://localhost:8000/v1/chat/completions",
            validateAssistantEndpoint("http://localhost:8000/v1/chat/completions"),
        )
        assertTrue(isLocalHttpEndpoint("http://10.0.0.5:8080/v1/chat/completions"))
        assertFalse(isLocalHttpEndpoint("https://192.168.1.20/v1/chat/completions"))

        val publicHttp = runCatching { validateAssistantEndpoint("http://example.com/v1/chat/completions") }.exceptionOrNull()
        assertEquals(AssistantConfigErrorKind.INSECURE_PUBLIC_HTTP, (publicHttp as? AssistantConfigException)?.kind)

        val publicNearPrivate = runCatching { validateAssistantEndpoint("http://172.32.0.1/v1/chat/completions") }.exceptionOrNull()
        assertEquals(AssistantConfigErrorKind.INSECURE_PUBLIC_HTTP, (publicNearPrivate as? AssistantConfigException)?.kind)

        val withCreds = runCatching { validateAssistantEndpoint("https://user:pass@example.com/v1/chat/completions") }.exceptionOrNull()
        assertEquals(AssistantConfigErrorKind.INVALID_URL, (withCreds as? AssistantConfigException)?.kind)
    }

    @Test
    fun preventsSendingCredentialsButAllowsQuestionsAboutKeys() {
        for (text in listOf("SESSDATA=example", "bili_jct: sample", "Bearer example", "sk-0123456789ab", "api_key=test")) {
            assertTrue(containsAssistantSecret(text, emptyList(), emptyList(), ""))
        }
        assertFalse(containsAssistantSecret("如何配置 API Key？", emptyList(), emptyList(), ""))
        val turn = AssistantTurn(1L, "我的SESSDATA=sample", "test", AssistantStatus.COMPLETE)
        assertTrue(containsAssistantSecret("继续", listOf(turn), emptyList(), ""))
        val entry = SettingsAssistantContextEntry("test", "", "Cookie: example")
        assertTrue(containsAssistantSecret("设置", emptyList(), listOf(entry), ""))
    }

    @Test
    fun errorClassificationSeparatesHttpStatusesAndTimeout() {
        assertEquals(AssistantErrorKind.AUTH, classifyAssistantError(AssistantHttpError(401)))
        assertEquals(AssistantErrorKind.AUTH, classifyAssistantError(AssistantHttpError(403)))
        assertEquals(AssistantErrorKind.RATE_LIMIT, classifyAssistantError(AssistantHttpError(429)))
        assertEquals(AssistantErrorKind.NOT_FOUND, classifyAssistantError(AssistantHttpError(404)))
        assertEquals(AssistantErrorKind.BAD_REQUEST, classifyAssistantError(AssistantHttpError(400)))
        assertEquals(AssistantErrorKind.BAD_REQUEST, classifyAssistantError(AssistantHttpError(422)))
        assertEquals(AssistantErrorKind.REDIRECT, classifyAssistantError(AssistantHttpError(302)))
        assertEquals(AssistantErrorKind.SERVER, classifyAssistantError(AssistantHttpError(503)))
        assertEquals(AssistantErrorKind.TIMEOUT, classifyAssistantError(SocketTimeoutException("timeout")))
        assertEquals(AssistantErrorKind.EMPTY_ANSWER, classifyAssistantError(AssistantEmptyAnswerException()))
    }

    @Test
    fun streamParserHandlesKeepAliveCommentsReasoningAndTruncationWithoutLosingText() {
        val sse = buildString {
            append(": keep-alive\n\n")
            append("data: {\"choices\":[{\"delta\":{\"reasoning_content\":\"hmm\"}}]}\n\n")
            append("data: {\"choices\":[{\"delta\":{\"content\":\"你好\"}}]}\n\n")
            append("data: {\"choices\":[{\"delta\":{\"content\":\"，世界\"},\"finish_reason\":\"length\"}]}\n\n")
        }
        val chunks = mutableListOf<String>()
        var reasoningCount = 0
        val result = readAssistantResponse(
            source = Buffer().writeUtf8(sse),
            isJson = false,
            onReasoning = { reasoningCount += 1 },
            onText = { chunks += it },
        )
        assertEquals(1, reasoningCount)
        assertEquals("你好，世界", result.answer)
        assertTrue(result.truncated)
        assertEquals("你好，世界", chunks.last())
    }

    @Test
    fun jsonParserPreservesTruncatedAnswerAndFlagsIt() {
        val json = """{"choices":[{"message":{"content":"已输出内容"},"finish_reason":"length"}]}"""
        var received = ""
        val result = readAssistantResponse(
            source = Buffer().writeUtf8(json),
            isJson = true,
            onText = { received = it },
        )
        assertEquals("已输出内容", result.answer)
        assertEquals("已输出内容", received)
        assertTrue(result.truncated)
    }

    @Test
    fun pingRequestUsesMinimalNonStreamingPayload() {
        val deepseek = assistantPingRequestBody("deepseek-flash")
        assertEquals("\"deepseek-flash\"", deepseek["model"].toString())
        assertEquals("false", deepseek["stream"].toString())
        assertEquals("16", deepseek["max_tokens"].toString())

        val gpt5 = assistantPingRequestBody("gpt-5.4-mini")
        assertEquals("\"gpt-5.4-mini\"", gpt5["model"].toString())
        assertEquals("false", gpt5["stream"].toString())
        assertEquals("16", gpt5["max_completion_tokens"].toString())
    }

    @Test
    fun modelsEndpointResolutionAndParserHandleCompatibleProviders() {
        assertEquals(
            "https://api.openai.com/v1/models",
            resolveAssistantModelsEndpoint("https://api.openai.com/v1/chat/completions"),
        )
        assertEquals(
            "https://api.deepseek.com/models",
            resolveAssistantModelsEndpoint("https://api.deepseek.com/chat/completions"),
        )
        assertEquals(
            "https://generativelanguage.googleapis.com/v1beta/openai/models",
            resolveAssistantModelsEndpoint("https://generativelanguage.googleapis.com/v1beta/openai/chat/completions"),
        )
        assertEquals(
            "http://127.0.0.1:11434/v1/models",
            resolveAssistantModelsEndpoint("http://127.0.0.1:11434/v1/chat/completions"),
        )
        val parsed = parseAssistantModelsResponse(
            """{"data":[{"id":"gpt-5.4-mini"},{"id":"gpt-5.4-mini"},{"id":"  "},{"id":"gpt-5-mini"}]}""",
        )
        assertEquals(listOf("gpt-5.4-mini", "gpt-5-mini"), parsed)
    }

    @Test
    fun presetProvidersUseCurrentModelsAndIncludeRecommendations() {
        assertEquals("gpt-5.4-mini", AssistantProvider.OPEN_AI.defaultModel)
        assertEquals("deepseek-flash", AssistantProvider.DEEPSEEK.defaultModel)
        assertEquals("claude-sonnet-5-5", AssistantProvider.CLAUDE.defaultModel)
        assertEquals("gemini-helium", AssistantProvider.GEMINI.defaultModel)
        assertEquals("deepseek/deepseek-v4.1-flash", AssistantProvider.OPEN_ROUTER.defaultModel)
        assertEquals("glm-5.3-flash", AssistantProvider.ZHIPU.defaultModel)
        assertEquals("kimi-k3.1-pro", AssistantProvider.KIMI.defaultModel)
        assertEquals("grok-4.7", AssistantProvider.XAI.defaultModel)
        assertEquals(
            "https://api.anthropic.com/v1/models",
            resolveAssistantModelsEndpoint(AssistantProvider.CLAUDE.endpoint),
        )
        assertEquals(
            "https://openrouter.ai/api/v1/models",
            resolveAssistantModelsEndpoint(AssistantProvider.OPEN_ROUTER.endpoint),
        )
        for (provider in AssistantProvider.entries.filter { it != AssistantProvider.CUSTOM }) {
            assertTrue(provider.recommendedModels.contains(provider.defaultModel))
        }
    }

    @Test
    fun updateGeneratingTargetsMatchingIdEvenIfNotLast() {
        val list = listOf(
            AssistantTurn(1, "q1", status = AssistantStatus.GENERATING),
            AssistantTurn(2, "q2", status = AssistantStatus.COMPLETE),
        )
        val updated = list.updateGenerating(1) { it.copy(answer = "ok", status = AssistantStatus.COMPLETE) }
        assertEquals("ok", updated[0].answer)
        assertEquals(AssistantStatus.COMPLETE, updated[0].status)
        assertEquals(list[1], updated[1])
    }
}
