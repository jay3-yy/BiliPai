package com.android.purebilibili.core.ai

import com.android.purebilibili.core.store.AccountSessionIdentity
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AiModelEndpointAndImportTest {

    @Test
    fun normalizesBaseUrlsAndVersionedPathsWhilePreservingPresetsAndExactHash() {
        // 全部预设地址保持原样不变
        for (provider in AiModelProvider.entries.filter { it != AiModelProvider.CUSTOM }) {
            assertEquals(provider.endpoint, normalizeAiChatEndpoint(provider.endpoint))
        }

        // 常见中转站 Base URL 自动补全
        assertEquals(
            "https://relay.example.com/v1/chat/completions",
            normalizeAiChatEndpoint("https://relay.example.com"),
        )
        assertEquals(
            "https://relay.example.com/v1/chat/completions",
            normalizeAiChatEndpoint("https://relay.example.com/"),
        )
        assertEquals(
            "https://relay.example.com/v1/chat/completions",
            normalizeAiChatEndpoint("https://relay.example.com/v1"),
        )
        assertEquals(
            "https://relay.example.com/v1/chat/completions",
            normalizeAiChatEndpoint("https://relay.example.com/v1/"),
        )
        assertEquals(
            "https://relay.example.com/proxy/v1/chat/completions",
            normalizeAiChatEndpoint("https://relay.example.com/proxy"),
        )
        assertEquals(
            "http://127.0.0.1:11434/v1/chat/completions",
            normalizeAiChatEndpoint("http://127.0.0.1:11434"),
        )
        // 末尾单个 `#` 强制原样保留路径
        assertEquals(
            "https://relay.example.com/custom/chat",
            normalizeAiChatEndpoint("https://relay.example.com/custom/chat#"),
        )
        // 非法公网 HTTP 或带 query/fragment 依然拒绝
        assertFailsWith<AiConfigException> { normalizeAiChatEndpoint("http://relay.example.com/v1") }
        assertFailsWith<AiConfigException> { normalizeAiChatEndpoint("https://relay.example.com/v1#frag") }
    }

    @Test
    fun modelsEndpointResolvesFromBothBaseUrlsAndFullChatPaths() {
        assertEquals("https://relay.example.com/v1/models", resolveAiModelsEndpoint("https://relay.example.com"))
        assertEquals("https://relay.example.com/v1/models", resolveAiModelsEndpoint("https://relay.example.com/v1"))
        assertEquals("https://relay.example.com/proxy/v1/models", resolveAiModelsEndpoint("https://relay.example.com/proxy"))
        assertEquals("http://127.0.0.1:11434/v1/models", resolveAiModelsEndpoint("http://127.0.0.1:11434"))
    }

    @Test
    fun loopbackEndpointsAllowOptionalKeyWhilePublicHttpsRequiresKey() {
        assertFalse(requiresApiKeyForEndpoint("http://127.0.0.1:11434/v1/chat/completions"))
        assertFalse(requiresApiKeyForEndpoint("http://localhost:11434"))
        assertFalse(requiresApiKeyForEndpoint("http://[::1]:8000/v1"))
        assertTrue(requiresApiKeyForEndpoint("https://api.openai.com/v1/chat/completions"))

        val localConfig = AiSharedModelConfig(
            identity = AccountSessionIdentity(1L, 1L),
            endpoint = "http://127.0.0.1:11434/v1/chat/completions",
            model = "qwen3:8b",
            hasApiKey = false,
            provider = AiModelProvider.CUSTOM,
        )
        assertTrue(localConfig.isReady)

        val publicNoKey = localConfig.copy(endpoint = AiModelProvider.DEEPSEEK.endpoint)
        assertFalse(publicNoKey.isReady)
    }

    @Test
    fun clipboardParserExtractsRelayBaseUrlKeyAndModelSafely() {
        val relayText = """
            API地址：https://oneapi.example.com/v1
            API Key: sk-proj-0123456789abcdef
            model: deepseek-flash
        """.trimIndent()
        val parsed = assertNotNull(parseClipboardAiImport(relayText))
        assertEquals(AiModelProvider.CUSTOM, parsed.provider)
        assertEquals("https://oneapi.example.com/v1/chat/completions", parsed.endpoint)
        assertEquals("sk-proj-0123456789abcdef", parsed.apiKey)
        assertEquals("deepseek-flash", parsed.model)

        // 仅粘贴 Anthropic Key 时自动推断 Claude
        val keyOnly = assertNotNull(parseClipboardAiImport("sk-ant-api03-abcdefghijklmno"))
        assertEquals(AiModelProvider.CLAUDE, keyOnly.provider)
        assertNull(keyOnly.endpoint)
        assertEquals("sk-ant-api03-abcdefghijklmno", keyOnly.apiKey)

        // 粘贴不安全公网 HTTP 地址会被忽略，不产生非法端点
        assertNull(parseClipboardAiImport("http://public-insecure.example.com/v1"))
        assertNull(parseClipboardAiImport("普通中文文本，不含配置"))
    }

    @Test
    fun providerSlotSnapshotReportsCustomEndpointAndLocalReadiness() {
        val customPresetSlot = AiProviderSlotSnapshot(
            provider = AiModelProvider.OPEN_AI,
            endpoint = "https://relay.example.com/v1/chat/completions",
            model = "gpt-5.4-mini",
            hasApiKey = true,
            isActive = true,
        )
        assertTrue(customPresetSlot.isCustomEndpoint)
        assertTrue(customPresetSlot.isReady)

        val defaultPresetSlot = customPresetSlot.copy(endpoint = AiModelProvider.OPEN_AI.endpoint)
        assertFalse(defaultPresetSlot.isCustomEndpoint)
    }

    @Test
    fun infersModelVendorAndVisionSupportAcrossDirectAndAggregatedModelIds() {
        assertEquals(AiModelVendor.ANTHROPIC, inferAiModelVendor("anthropic/claude-sonnet-5-5", AiModelProvider.OPEN_ROUTER))
        assertEquals(AiModelVendor.OPENAI, inferAiModelVendor("openai/gpt-5.4-mini", AiModelProvider.OPEN_ROUTER))
        assertEquals(AiModelVendor.DEEPSEEK, inferAiModelVendor("deepseek/deepseek-v4.1-flash", AiModelProvider.OPEN_ROUTER))
        assertEquals(AiModelVendor.GOOGLE, inferAiModelVendor("gemini-3.8-flash", AiModelProvider.CUSTOM))
        assertEquals(AiModelVendor.ZHIPU, inferAiModelVendor("Pro/zai-org/GLM-5.1", AiModelProvider.SILICON_FLOW))
        assertEquals(AiModelVendor.QWEN, inferAiModelVendor("Qwen/Qwen2.5-VL-72B", AiModelProvider.SILICON_FLOW))
        assertEquals(AiModelVendor.META, inferAiModelVendor("meta-llama/llama-3.3-70b", AiModelProvider.OPEN_ROUTER))

        assertEquals(true, inferModelSupportsVision("gpt-5.4-mini"))
        assertEquals(true, inferModelSupportsVision("anthropic/claude-sonnet-5-5"))
        assertEquals(true, inferModelSupportsVision("gemini-helium"))
        assertEquals(true, inferModelSupportsVision("Qwen/Qwen2.5-VL-72B"))
        assertEquals(false, inferModelSupportsVision("deepseek-chat"))
        assertNull(inferModelSupportsVision("custom-internal-model"))
    }

    @Test
    fun multimodalRequestEncodesImageUrlPartsAndEnforcesImageBudget() {
        val img = AiImageAttachment(
            mimeType = "image/jpeg",
            base64Data = "AQID",
            width = 960,
            height = 540,
            byteSize = 40_000,
            label = "BV1xx @ 01:10",
        )
        val body = buildAiChatRequestBody(
            model = "gpt-5.4-mini",
            messages = listOf(
                AiChatMessage("system", "sys"),
                AiChatMessage("user", "解释画面里的代码", attachments = listOf(img)),
            ),
        )
        val serialized = body.toString()
        assertTrue(serialized.contains("\"type\":\"image_url\""))
        assertTrue(serialized.contains("data:image/jpeg;base64,AQID"))
        assertTrue(serialized.contains("解释画面里的代码"))

        // 图片缩放计算
        assertEquals(960 to 540, resolveScaledImageDimensions(1920, 1080, maxLongEdge = 960))
        assertEquals(640 to 360, resolveScaledImageDimensions(640, 360, maxLongEdge = 960))

        // 图片数量与体积超预算拦截
        val oversized = img.copy(byteSize = 500 * 1024)
        assertFailsWith<AiBudgetExceededException> {
            validateAiInputBudget(listOf(AiChatMessage("user", "hi", listOf(oversized))), AiTextBudget())
        }
        assertFailsWith<AiBudgetExceededException> {
            validateAiInputBudget(listOf(AiChatMessage("user", "hi", listOf(img, img, img))), AiTextBudget(maxImages = 2))
        }
    }

    @Test
    fun parsesCcSwitchDeepLinkJsonAndEnvImportsWithKeyMasking() {
        val deepLink = parseClipboardAiImport(
            "ccswitch://v1/import?resource=provider&name=DeepSeek&endpoint=https%3A%2F%2Frelay.deepseek.example%2Fv1&apiKey=sk-deepseek-1234567890&model=deepseek-v4-pro"
        )
        assertNotNull(deepLink)
        assertEquals("CC Switch 链接", deepLink.sourceLabel)
        assertEquals(AiModelProvider.DEEPSEEK, deepLink.provider)
        assertEquals("https://relay.deepseek.example/v1/chat/completions", deepLink.endpoint)
        assertEquals("sk-deepseek-1234567890", deepLink.apiKey)
        assertEquals("deepseek-v4-pro", deepLink.model)

        val jsonBlock = parseClipboardAiImport(
            """{"provider":"claude","base_url":"https://relay.claude.example/v1","api_key":"sk-ant-9876543210abcd","model":"claude-sonnet-4-5"}"""
        )
        assertNotNull(jsonBlock)
        assertEquals("JSON 配置", jsonBlock.sourceLabel)
        assertEquals(AiModelProvider.CLAUDE, jsonBlock.provider)
        assertEquals("https://relay.claude.example/v1/chat/completions", jsonBlock.endpoint)
        assertEquals("sk-ant-9876543210abcd", jsonBlock.apiKey)
        assertEquals("claude-sonnet-4-5", jsonBlock.model)

        val envBlock = parseClipboardAiImport(
            """
            export OPENAI_BASE_URL="https://proxy.example.com/v1"
            export OPENAI_API_KEY="sk-proj-abcdef1234567890"
            """.trimIndent()
        )
        assertNotNull(envBlock)
        assertEquals("环境变量", envBlock.sourceLabel)
        assertEquals("https://proxy.example.com/v1/chat/completions", envBlock.endpoint)
        assertEquals("sk-proj-abcdef1234567890", envBlock.apiKey)

        assertEquals("sk-p••••7890", maskAiApiKeyForPreview("sk-proj-abcdef1234567890"))
        assertEquals(
            AiModelVendor.OLLAMA,
            inferAiProviderSlotVendor(AiModelProvider.CUSTOM, "http://127.0.0.1:11434/v1/chat/completions", "qwen2.5:7b"),
        )
    }
}
