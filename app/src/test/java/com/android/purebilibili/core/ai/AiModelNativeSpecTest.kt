package com.android.purebilibili.core.ai

import com.android.purebilibili.feature.settings.AssistantStatus
import com.android.purebilibili.feature.settings.AssistantTurn
import com.android.purebilibili.feature.settings.estimateAssistantSessionContextUsage
import com.android.purebilibili.feature.settings.formatAiModelChipLabel
import com.android.purebilibili.feature.settings.formatEstimatedTokens
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AiModelNativeSpecTest {

    @AfterTest
    fun tearDown() {
        AiModelMetadataCache.clearForTesting()
        AiEndpointCapabilityCache.clearForTesting()
    }

    @Test
    fun formatsBinaryAndDecimalTokenCountsWithoutRoundingRegression() {
        assertEquals("128K", formatAiTokenCount(128_000))
        assertEquals("128K", formatAiTokenCount(131_072))
        assertEquals("200K", formatAiTokenCount(200_000))
        assertEquals("256K", formatAiTokenCount(256_000))
        assertEquals("256K", formatAiTokenCount(262_144))
        assertEquals("400K", formatAiTokenCount(400_000))
        assertEquals("64K", formatAiTokenCount(64_000))
        assertEquals("64K", formatAiTokenCount(65_536))
        assertEquals("16K", formatAiTokenCount(16_384))
        assertEquals("8K", formatAiTokenCount(8_192))
        assertEquals("1M", formatAiTokenCount(1_000_000))
        assertEquals("1M", formatAiTokenCount(1_048_576))
        assertEquals("1M", formatAiTokenCount(1_047_576))
        assertEquals("2M", formatAiTokenCount(2_097_152))
        assertNull(formatAiTokenCount(null))
        assertNull(formatAiTokenCount(0))
        assertNull(formatAiTokenCount(-128))
    }

    @Test
    fun resolvesOfficialVendorSpecsForAllPresetProvidersAndNeverFabricatesUnknownContext() {
        for (provider in AiModelProvider.entries.filter { it != AiModelProvider.CUSTOM }) {
            for (modelId in provider.recommendedModels) {
                val spec = resolveAiModelNativeSpec(
                    modelId = modelId,
                    provider = provider,
                    endpoint = provider.endpoint,
                )
                assertEquals(
                    AiModelSpecSource.VENDOR_OFFICIAL,
                    spec.source,
                    "Expected official spec for $provider / $modelId",
                )
                assertNotNull(spec.contextWindowTokens, "Expected native context window for $modelId")
                assertTrue(spec.features.isNotEmpty(), "Expected native features for $modelId")
            }
        }

        val gemini = resolveAiModelNativeSpec("gemini-helium", AiModelProvider.GEMINI, AiModelProvider.GEMINI.endpoint)
        assertEquals("1M", gemini.contextWindowLabel)
        assertEquals("64K", gemini.maxOutputLabel)
        assertTrue(AiModelFeature.VISION in gemini.features)
        assertTrue(AiModelFeature.AUDIO in gemini.features)
        assertTrue(AiModelFeature.VIDEO in gemini.features)
        assertTrue(AiModelFeature.WEB_SEARCH in gemini.features)
        assertEquals(true, gemini.reasoningToggleable)

        val kimiK3 = resolveAiModelNativeSpec("kimi-k3.1-pro", AiModelProvider.KIMI, AiModelProvider.KIMI.endpoint)
        assertEquals("256K", kimiK3.contextWindowLabel)
        assertEquals(false, kimiK3.reasoningToggleable)

        val unknown = resolveAiModelNativeSpec("my-private-lora-v1", AiModelProvider.CUSTOM, "https://relay.example.com/v1/chat/completions")
        assertEquals(AiModelSpecSource.INFERRED, unknown.source)
        assertNull(unknown.contextWindowTokens)
        assertNull(unknown.maxOutputTokens)
        assertNull(unknown.contextWindowLabel)
    }

    @Test
    fun parsesRemoteModelsMetadataAcrossOpenRouterAnthropicGeminiAndOllamaFormats() {
        val openRouterPayload = """
            {
              "data": [
                {
                  "id": "custom/super-model",
                  "context_length": 512000,
                  "top_provider": { "max_completion_tokens": 32768 },
                  "architecture": { "input_modalities": ["text", "image", "file"] },
                  "supported_parameters": ["tools", "reasoning", "structured_outputs", "web_search_options"]
                }
              ]
            }
        """.trimIndent()
        val orMeta = parseAiModelsWithMetadata(openRouterPayload)
        assertEquals(1, orMeta.size)
        val m = orMeta.single()
        assertEquals("custom/super-model", m.id)
        assertEquals(512_000, m.contextWindowTokens)
        assertEquals(32_768, m.maxOutputTokens)
        assertEquals(true, m.supportsVision)
        assertEquals(true, m.supportsDocument)
        assertEquals(true, m.supportsTools)
        assertEquals(true, m.supportsReasoning)
        assertEquals(true, m.supportsStructuredOutput)
        assertEquals(true, m.supportsWebSearch)

        val endpoint = "https://openrouter.ai/api/v1/chat/completions"
        AiModelMetadataCache.putAll(endpoint, orMeta)
        val resolved = resolveAiModelNativeSpec("custom/super-model", AiModelProvider.OPEN_ROUTER, endpoint)
        assertEquals(AiModelSpecSource.REMOTE_METADATA, resolved.source)
        assertEquals("512K", resolved.contextWindowLabel)
        assertEquals("32K", resolved.maxOutputLabel)
        assertTrue(AiModelFeature.VISION in resolved.features)
        assertTrue(AiModelFeature.DOCUMENT in resolved.features)
        assertTrue(AiModelFeature.WEB_SEARCH in resolved.features)

        // Isolated by endpoint: another endpoint must not inherit cached metadata
        val otherEndpointResolved = resolveAiModelNativeSpec(
            "custom/super-model",
            AiModelProvider.CUSTOM,
            "https://other.example.com/v1/chat/completions",
        )
        assertEquals(AiModelSpecSource.INFERRED, otherEndpointResolved.source)
        assertNull(otherEndpointResolved.contextWindowTokens)

        // Anthropic capabilities object format
        val anthropicPayload = """
            {
              "data": [
                {
                  "id": "claude-custom-preview",
                  "max_input_tokens": 300000,
                  "max_tokens": 64000,
                  "capabilities": {
                    "image_input": { "supported": true },
                    "thinking": { "supported": true },
                    "tools": { "supported": true },
                    "pdf_input": { "supported": true }
                  }
                }
              ]
            }
        """.trimIndent()
        val claudeMeta = parseAiModelsWithMetadata(anthropicPayload).single()
        assertEquals(300_000, claudeMeta.contextWindowTokens)
        assertEquals(64_000, claudeMeta.maxOutputTokens)
        assertEquals(true, claudeMeta.supportsVision)
        assertEquals(true, claudeMeta.supportsReasoning)
        assertEquals(true, claudeMeta.supportsDocument)

        // Gemini models array format
        val geminiPayload = """
            {
              "models": [
                {
                  "name": "models/gemini-exp-long",
                  "inputTokenLimit": 2097152,
                  "outputTokenLimit": 65536
                }
              ]
            }
        """.trimIndent()
        val geminiMeta = parseAiModelsWithMetadata(geminiPayload).single()
        assertEquals("gemini-exp-long", geminiMeta.id)
        assertEquals(2_097_152, geminiMeta.contextWindowTokens)
        assertEquals(65_536, geminiMeta.maxOutputTokens)

        // Ollama array capabilities format
        val ollamaPayload = """
            {
              "data": [
                {
                  "id": "qwen3-local:14b",
                  "context_window": 65536,
                  "capabilities": ["completion", "vision", "tools", "thinking"]
                }
              ]
            }
        """.trimIndent()
        val ollamaMeta = parseAiModelsWithMetadata(ollamaPayload).single()
        assertEquals(65_536, ollamaMeta.contextWindowTokens)
        assertEquals(true, ollamaMeta.supportsVision)
        assertEquals(true, ollamaMeta.supportsTools)
        assertEquals(true, ollamaMeta.supportsReasoning)
    }

    @Test
    fun runtimeProbedUnsupportedCapabilitiesOverrideOfficialSpecHonestly() {
        val endpoint = AiModelProvider.DEEPSEEK.endpoint
        val model = "deepseek-v4-pro"
        AiEndpointCapabilityCache.recordToolsSupport(endpoint, model, AiCapabilitySupport.UNSUPPORTED)
        AiEndpointCapabilityCache.recordReasoningParamSupport(endpoint, model, AiCapabilitySupport.UNSUPPORTED)

        val spec = resolveAiModelNativeSpec(model, AiModelProvider.DEEPSEEK, endpoint)
        assertFalse(AiModelFeature.TOOLS in spec.features)
        assertTrue(AiModelFeature.TOOLS in spec.unsupportedByProbe)
        assertTrue(spec.reasoningParamUnsupportedByProbe)
    }

    @Test
    fun estimatesSessionContextUsageAndFormatsSummariesCleanly() {
        val turns = listOf(
            AssistantTurn(
                id = 1L,
                question = "请帮我检查当前播放器和外观设置",
                answer = "当前主题为跟随系统，硬解已开启，后台播放已关闭。",
                status = AssistantStatus.COMPLETE,
            ),
            AssistantTurn(
                id = 2L,
                question = "Failed turn should be ignored",
                answer = "",
                status = AssistantStatus.FAILED,
            ),
        )
        val usage = estimateAssistantSessionContextUsage(
            turns = turns,
            draft = "帮我切到深色模式",
            nativeContextWindowTokens = 128_000,
        )
        assertEquals(1, usage.activeHistoryTurns)
        assertTrue(usage.estimatedTokens > 0)
        assertNotNull(usage.usageRatio)
        assertEquals("0", formatEstimatedTokens(0))
        assertEquals("850", formatEstimatedTokens(850))
        assertEquals("1.5K", formatEstimatedTokens(1_500))
        assertEquals("12K", formatEstimatedTokens(12_400))

        val spec = resolveAiModelNativeSpec("gpt-5.4-mini", AiModelProvider.OPEN_AI, AiModelProvider.OPEN_AI.endpoint)
        assertEquals("gpt-5.4-mini · 400K", formatAiModelChipLabel("gpt-5.4-mini", spec))
        val summary = formatAiModelNativeInlineSummary(spec, includeOutput = true, maxFeatureCount = 3)
        assertTrue(summary.contains("400K 上下文"))
        assertTrue(summary.contains("128K 输出"))
        assertTrue(summary.contains("视觉/思考/工具"))
    }
}
