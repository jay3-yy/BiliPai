package com.android.purebilibili.core.ai

import java.nio.charset.StandardCharsets
import java.util.Base64
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import okio.Buffer
import com.android.purebilibili.feature.settings.AiProviderLatencyState
import com.android.purebilibili.feature.settings.formatAiContextWindowUsageLabel
import com.android.purebilibili.feature.settings.runBatchProfileLatencyTests
import com.android.purebilibili.feature.settings.toSortKey

class AiOpenImportAndProtocolTest {

    @Test
    fun supportsPrivateLanAndTailscaleHttpWhileBlockingPublicHttp() {
        assertTrue(isLocalOrPrivateAiHost("192.168.1.100"))
        assertTrue(isLocalOrPrivateAiHost("10.0.0.8"))
        assertTrue(isLocalOrPrivateAiHost("172.16.5.2"))
        assertTrue(isLocalOrPrivateAiHost("100.64.12.34"))
        assertTrue(isLocalOrPrivateAiHost("macbook-pro.local"))
        assertFalse(isLocalOrPrivateAiHost("172.32.0.1"))
        assertFalse(isLocalOrPrivateAiHost("api.example.com"))

        assertEquals(
            "http://192.168.1.100:11434/v1/chat/completions",
            normalizeAiEndpointForFormat("http://192.168.1.100:11434", AiApiFormat.OPENAI_CHAT),
        )
        assertFalse(requiresApiKeyForEndpoint("http://192.168.1.100:11434/v1/chat/completions"))
        assertFalse(requiresApiKeyForEndpoint("http://100.64.1.2:3425/v1/chat/completions"))
        assertTrue(isPrivateLanHttpEndpoint("http://192.168.1.100:11434/v1/chat/completions"))
        assertFalse(isPrivateLanHttpEndpoint("http://127.0.0.1:11434/v1/chat/completions"))

        assertFailsWith<AiConfigException> {
            normalizeAiEndpointForFormat("http://public-relay.example.com/v1", AiApiFormat.OPENAI_CHAT)
        }

        // Azure OpenAI query string preserved with exact `#`
        val azureUrl = "https://my-res.openai.azure.com/openai/deployments/gpt4/chat/completions?api-version=2024-10-21#"
        assertEquals(
            "https://my-res.openai.azure.com/openai/deployments/gpt4/chat/completions?api-version=2024-10-21",
            normalizeAiEndpointForFormat(azureUrl, AiApiFormat.OPENAI_CHAT),
        )
    }

    @Test
    fun normalizesEndpointsAndModelsUrlsAcrossAllFourApiFormats() {
        assertEquals(
            "https://api.acme.example/v1/responses",
            normalizeAiEndpointForFormat("https://api.acme.example/v1", AiApiFormat.OPENAI_RESPONSES),
        )
        assertEquals(
            "https://api.acme.example/v1/models",
            resolveAiModelsEndpointForFormat("https://api.acme.example/v1/responses", AiApiFormat.OPENAI_RESPONSES),
        )

        // Magpie anthropic= uses root without /v1
        assertEquals(
            "https://api.acme.example/v1/messages",
            normalizeAiEndpointForFormat("https://api.acme.example", AiApiFormat.ANTHROPIC_MESSAGES),
        )
        assertEquals(
            "https://api.acme.example/v1/models",
            resolveAiModelsEndpointForFormat("https://api.acme.example/v1/messages", AiApiFormat.ANTHROPIC_MESSAGES),
        )

        // Gemini native base + streaming request URL
        val geminiBase = normalizeAiEndpointForFormat("https://generativelanguage.googleapis.com", AiApiFormat.GEMINI_NATIVE)
        assertEquals("https://generativelanguage.googleapis.com/v1beta", geminiBase)
        assertEquals(
            "https://generativelanguage.googleapis.com/v1beta/models",
            resolveAiModelsEndpointForFormat(geminiBase, AiApiFormat.GEMINI_NATIVE),
        )
        assertEquals(
            "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-pro:streamGenerateContent?alt=sse",
            resolveAiRequestUrl(geminiBase, AiApiFormat.GEMINI_NATIVE, "gemini-2.5-pro", stream = true),
        )
        assertEquals(
            "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-pro:generateContent",
            resolveAiRequestUrl(geminiBase, AiApiFormat.GEMINI_NATIVE, "gemini-2.5-pro", stream = false),
        )
    }

    @Test
    fun parsesMagpieMultiEndpointFragmentLinkAndFiltersModelsPerProtocol() {
        val magpieUrl = "https://usemagpie.ai/import#name=Acme%20Relay&chat=https%3A%2F%2Fapi.acme.example%2Fv1&anthropic=https%3A%2F%2Fapi.acme.example&gemini=https%3A%2F%2Fapi.acme.example%2Fv1beta&key=sk-magpie-1234567890&models=gpt-5,claude-sonnet-4-5,gemini-2.5-pro"
        assertTrue(isSupportedAiImportDeepLink(magpieUrl))
        assertEquals(magpieUrl, extractSupportedAiImportDeepLink("点击导入：$magpieUrl"))

        val batch = assertNotNull(parseUniversalAiImport(magpieUrl))
        assertEquals("Magpie 链接", batch.sourceLabel)
        assertEquals(3, batch.items.size)

        val chatItem = batch.items.first { it.apiFormat == AiApiFormat.OPENAI_CHAT }
        assertEquals("Acme Relay (OpenAI Chat)", chatItem.name)
        assertEquals("https://api.acme.example/v1/chat/completions", chatItem.endpoint)
        assertEquals("sk-magpie-1234567890", chatItem.apiKey)
        assertEquals(3, chatItem.savedModels.size)

        val claudeItem = batch.items.first { it.apiFormat == AiApiFormat.ANTHROPIC_MESSAGES }
        assertEquals("Acme Relay (Anthropic)", claudeItem.name)
        assertEquals("https://api.acme.example/v1/messages", claudeItem.endpoint)
        assertEquals("claude-sonnet-4-5", claudeItem.model)

        val geminiItem = batch.items.first { it.apiFormat == AiApiFormat.GEMINI_NATIVE }
        assertEquals("https://api.acme.example/v1beta", geminiItem.endpoint)
        assertEquals("gemini-2.5-pro", geminiItem.model)
    }

    @Test
    fun parsesCcSwitchFailoverEndpointsBearerTokenAndBase64Config() {
        val ccLink = "ccswitch://v1/import?resource=provider&app=claude&name=RelayClaude&bearerToken=sk-ant-998877665544&endpoint=https%3A%2F%2Fmain.relay.example,https%3A%2F%2Fbackup.relay.example&apiFormat=anthropic&sonnetModel=claude-sonnet-4-5&haikuModel=claude-haiku-4-5"
        assertTrue(isSupportedAiImportDeepLink(ccLink))

        val batch = assertNotNull(parseUniversalAiImport(ccLink))
        assertEquals("CC Switch 链接", batch.sourceLabel)
        val item = batch.items.single()
        assertEquals("RelayClaude", item.name)
        assertEquals(AiApiFormat.ANTHROPIC_MESSAGES, item.apiFormat)
        assertEquals("https://main.relay.example/v1/messages", item.endpoint)
        assertEquals(listOf("https://backup.relay.example/v1/messages"), item.fallbackEndpoints)
        assertEquals("sk-ant-998877665544", item.apiKey)
        assertEquals("claude-sonnet-4-5", item.model)
        assertEquals(listOf("claude-sonnet-4-5", "claude-haiku-4-5"), item.savedModels)

        // Base64 config payload (Claude Code settings.json)
        val claudeJson = """{"env":{"ANTHROPIC_AUTH_TOKEN":"sk-ant-b64-abcdef1234","ANTHROPIC_BASE_URL":"https://proxy.claude.example","ANTHROPIC_MODEL":"claude-opus-4-5"}}"""
        val b64 = Base64.getUrlEncoder().withoutPadding().encodeToString(claudeJson.toByteArray(StandardCharsets.UTF_8))
        val b64Link = "ccswitch://v1/import?resource=provider&name=MyB64Claude&config=$b64"
        val b64Batch = assertNotNull(parseUniversalAiImport(b64Link))
        val b64Item = b64Batch.items.single()
        assertEquals("MyB64Claude", b64Item.name)
        assertEquals(AiApiFormat.ANTHROPIC_MESSAGES, b64Item.apiFormat)
        assertEquals("https://proxy.claude.example/v1/messages", b64Item.endpoint)
        assertEquals("sk-ant-b64-abcdef1234", b64Item.apiKey)
        assertEquals("claude-opus-4-5", b64Item.model)
    }

    @Test
    fun parsesCodexTomlOpenCodeJsonAndMultiProviderBatchFiles() {
        val codexToml = """
            model_provider = "my_codex"
            model = "gpt-5.4-codex"

            [model_providers.my_codex]
            name = "My Codex Relay"
            base_url = "https://codex.relay.example/v1"
            wire_api = "responses"
            api_key = "sk-codex-1234567890"
        """.trimIndent()
        val tomlBatch = assertNotNull(parseUniversalAiImport(codexToml))
        assertEquals("Codex TOML", tomlBatch.sourceLabel)
        val codexItem = tomlBatch.items.single()
        assertEquals("My Codex Relay", codexItem.name)
        assertEquals(AiApiFormat.OPENAI_RESPONSES, codexItem.apiFormat)
        assertEquals("https://codex.relay.example/v1/responses", codexItem.endpoint)
        assertEquals("gpt-5.4-codex", codexItem.model)

        val openCodeJson = """
            {
              "provider": {
                "local-ollama": {
                  "options": {
                    "baseURL": "http://192.168.1.50:11434/v1"
                  },
                  "models": {
                    "qwen3:14b": {},
                    "deepseek-r1:14b": {}
                  }
                }
              }
            }
        """.trimIndent()
        val ocBatch = assertNotNull(parseUniversalAiImport(openCodeJson))
        assertEquals("OpenCode 配置", ocBatch.sourceLabel)
        val ocItem = ocBatch.items.single()
        assertEquals("local-ollama", ocItem.name)
        assertEquals("http://192.168.1.50:11434/v1/chat/completions", ocItem.endpoint)
        assertEquals("qwen3:14b", ocItem.model)
        assertTrue(ocItem.canDirectSave) // LAN HTTP needs no key
    }

    @Test
    fun exportsRedactedByDefaultAndRoundTripsAllFormats() {
        val profile = AiProviderProfile(
            name = "Test Relay",
            provider = AiModelProvider.CLAUDE,
            apiFormat = AiApiFormat.ANTHROPIC_MESSAGES,
            endpoint = "https://relay.example.com/v1/messages",
            fallbackEndpoints = listOf("https://backup.example.com/v1/messages"),
            model = "claude-sonnet-4-5",
            savedModels = listOf("claude-sonnet-4-5", "claude-haiku-4-5"),
            customHeaders = mapOf("X-Title" to "BiliPai", "X-Api-Key" to "secret-header-val"),
            customTemperature = 0.6,
            topP = 0.9,
            maxOutputTokens = 8192,
        )

        // Default export strips API key and sensitive headers
        val redactedJson = exportAiProfile(profile, apiKey = "sk-ant-secret-key", format = AiExportFormat.JSON_CONFIG, includeSecrets = false)
        assertFalse(redactedJson.contains("sk-ant-secret-key"))
        assertFalse(redactedJson.contains("secret-header-val"))
        assertTrue(redactedJson.contains("X-Title"))

        // Opt-in export with secrets round-trips through BiliPai / CC Switch / Magpie links
        for (fmt in listOf(AiExportFormat.BILIPAI_LINK, AiExportFormat.CC_SWITCH_LINK, AiExportFormat.MAGPIE_LINK, AiExportFormat.JSON_CONFIG)) {
            val exported = exportAiProfile(profile, apiKey = "sk-ant-roundtrip-9999", format = fmt, includeSecrets = true)
            val reimported = assertNotNull(parseUniversalAiImport(exported), "Failed to re-import $fmt: $exported")
            val item = reimported.items.single()
            assertEquals(AiApiFormat.ANTHROPIC_MESSAGES, item.apiFormat)
            assertEquals("https://relay.example.com/v1/messages", item.endpoint)
            assertEquals("sk-ant-roundtrip-9999", item.apiKey)
            assertEquals("claude-sonnet-4-5", item.model)
        }
    }

    @Test
    fun adaptsRequestsAndParsesStreamingResponsesForAnthropicResponsesAndGemini() {
        val baseOpenAi = buildAiChatRequestBody(
            model = "claude-sonnet-4-5",
            messages = listOf(
                AiChatMessage("system", "You are helpful"),
                AiChatMessage(
                    role = "user",
                    content = "Look at this",
                    attachments = listOf(
                        AiImageAttachment("image/jpeg", "AQID", 100, 100, 3)
                    ),
                ),
            ),
        )
        val overridden = applyAiProfileRequestOverrides(
            requestBody = baseOpenAi,
            customTemperature = 0.55,
            topP = 0.92,
            maxOutputTokens = 2048,
            extraBodyJson = """{"presence_penalty": 0.3, "model": "should_not_override"}""",
        )
        assertEquals("claude-sonnet-4-5", (overridden["model"] as JsonPrimitive).contentOrNull)
        assertEquals(0.55, (overridden["temperature"] as JsonPrimitive).doubleOrNull)
        assertEquals(0.92, (overridden["top_p"] as JsonPrimitive).doubleOrNull)
        assertEquals(2048, (overridden["max_tokens"] as JsonPrimitive).intOrNull)
        assertEquals(0.3, (overridden["presence_penalty"] as JsonPrimitive).doubleOrNull)

        // Anthropic request adaptation (block-array system with ephemeral cache_control)
        val anthropicReq = adaptAiRequestBodyForFormat(overridden, AiApiFormat.ANTHROPIC_MESSAGES)
        val anthropicSystem = anthropicReq["system"] as JsonArray
        assertEquals(1, anthropicSystem.size)
        val anthropicSystemBlock = anthropicSystem.first() as JsonObject
        assertEquals("text", (anthropicSystemBlock["type"] as JsonPrimitive).contentOrNull)
        assertEquals("You are helpful", (anthropicSystemBlock["text"] as JsonPrimitive).contentOrNull)
        assertEquals(
            "ephemeral",
            ((anthropicSystemBlock["cache_control"] as JsonObject)["type"] as JsonPrimitive).contentOrNull,
        )
        assertEquals(2048, (anthropicReq["max_tokens"] as JsonPrimitive).intOrNull)
        assertTrue(anthropicReq.toString().contains("\"type\":\"base64\""))

        // Anthropic SSE stream parsing (thinking + text + tool_use + usage)
        val anthropicSse = """
            event: message_start
            data: {"type":"message_start","message":{"usage":{"input_tokens":120,"cache_read_input_tokens":40}}}

            event: content_block_delta
            data: {"type":"content_block_delta","index":0,"delta":{"type":"thinking_delta","thinking":"step 1"}}

            event: content_block_delta
            data: {"type":"content_block_delta","index":1,"delta":{"type":"text_delta","text":"Hello "}}

            event: content_block_delta
            data: {"type":"content_block_delta","index":1,"delta":{"type":"text_delta","text":"Claude"}}

            event: content_block_start
            data: {"type":"content_block_start","index":2,"content_block":{"type":"tool_use","id":"toolu_1","name":"settings_query"}}

            event: content_block_delta
            data: {"type":"content_block_delta","index":2,"delta":{"type":"input_json_delta","partial_json":"{\"q\":\"dark\"}"}}

            event: message_delta
            data: {"type":"message_delta","delta":{"stop_reason":"tool_use"},"usage":{"output_tokens":35}}

            event: message_stop
            data: {"type":"message_stop"}

        """.trimIndent()
        val antResp = readAiResponseWithToolsForFormat(
            source = Buffer().writeUtf8(anthropicSse),
            isJson = false,
            format = AiApiFormat.ANTHROPIC_MESSAGES,
        )
        assertEquals("Hello Claude", antResp.text)
        assertEquals("step 1", antResp.reasoning)
        assertEquals(1, antResp.toolCalls.size)
        assertEquals("toolu_1", antResp.toolCalls.single().callId)
        assertEquals("settings_query", antResp.toolCalls.single().adapterName)
        assertEquals("""{"q":"dark"}""", antResp.toolCalls.single().rawArgumentsJson)
        assertEquals(120, antResp.usage?.promptTokens)
        assertEquals(35, antResp.usage?.completionTokens)
        assertEquals(40, antResp.usage?.cachedPromptTokens)

        // OpenAI Responses SSE stream parsing
        val responsesReq = adaptAiRequestBodyForFormat(overridden, AiApiFormat.OPENAI_RESPONSES)
        assertEquals("You are helpful", (responsesReq["instructions"] as JsonPrimitive).contentOrNull)
        assertTrue(responsesReq["input"] is JsonArray)

        val responsesSse = """
            data: {"type":"response.reasoning_summary_text.delta","delta":"thinking..."}

            data: {"type":"response.output_text.delta","delta":"Hi "}

            data: {"type":"response.output_text.delta","delta":"Responses"}

            data: {"type":"response.completed","response":{"status":"completed","usage":{"input_tokens":50,"output_tokens":10,"total_tokens":60}}}

        """.trimIndent()
        val respParsed = readAiResponseWithToolsForFormat(
            source = Buffer().writeUtf8(responsesSse),
            isJson = false,
            format = AiApiFormat.OPENAI_RESPONSES,
        )
        assertEquals("Hi Responses", respParsed.text)
        assertEquals("thinking...", respParsed.reasoning)
        assertEquals(60, respParsed.usage?.totalTokens)

        // Gemini native request & SSE parsing
        val geminiReq = adaptAiRequestBodyForFormat(overridden, AiApiFormat.GEMINI_NATIVE)
        assertTrue(geminiReq["systemInstruction"] is JsonObject)
        assertTrue(geminiReq.toString().contains("\"inlineData\""))

        val geminiSse = """
            data: {"candidates":[{"content":{"parts":[{"thought":true,"text":"plan"},{"text":"Hello Gemini"}]}}]}

            data: {"candidates":[{"content":{"parts":[{"functionCall":{"name":"settings_query","args":{"query":"theme"}}}]},"finishReason":"STOP"}],"usageMetadata":{"promptTokenCount":80,"candidatesTokenCount":20,"totalTokenCount":100}}

        """.trimIndent()
        val gemParsed = readAiResponseWithToolsForFormat(
            source = Buffer().writeUtf8(geminiSse),
            isJson = false,
            format = AiApiFormat.GEMINI_NATIVE,
        )
        assertEquals("Hello Gemini", gemParsed.text)
        assertEquals("plan", gemParsed.reasoning)
        assertEquals(1, gemParsed.toolCalls.size)
        assertEquals("settings_query", gemParsed.toolCalls.single().adapterName)
        assertEquals(100, gemParsed.usage?.totalTokens)
    }

    @Test
    fun parsesCustomHeadersAndValidatesExtraBodyJson() {
        val headers = parseCustomHeadersText(
            """
            # comment
            HTTP-Referer: https://bilipai.app
            X-Title = BiliPai
            """.trimIndent()
        )
        assertEquals("https://bilipai.app", headers["HTTP-Referer"])
        assertEquals("BiliPai", headers["X-Title"])

        assertNull(validateExtraBodyJson("   "))
        assertNotNull(validateExtraBodyJson("""{"presence_penalty": 0.2}"""))
        assertFailsWith<IllegalArgumentException> { validateExtraBodyJson("[1, 2, 3]") }
        assertFailsWith<IllegalArgumentException> { validateExtraBodyJson("{invalid") }
    }

    @Test
    fun mergesExtraBodyAfterProtocolAdaptationAndBlocksSensitiveQueryParams() {
        val openAiBase = buildAiChatRequestBody(
            model = "claude-sonnet-4-5",
            messages = listOf(AiChatMessage("user", "hi")),
        )
        val extra = """{"top_k": 40, "messages": [], "contents": [], "input": []}"""
        for (format in listOf(AiApiFormat.ANTHROPIC_MESSAGES, AiApiFormat.OPENAI_RESPONSES, AiApiFormat.GEMINI_NATIVE)) {
            val adapted = mergeAiExtraBodyIntoAdaptedRequest(
                adaptAiRequestBodyForFormat(openAiBase, format),
                extra,
            )
            assertEquals(40, (adapted["top_k"] as JsonPrimitive).intOrNull)
            when (format) {
                AiApiFormat.ANTHROPIC_MESSAGES -> assertTrue((adapted["messages"] as JsonArray).isNotEmpty())
                AiApiFormat.OPENAI_RESPONSES -> assertTrue((adapted["input"] as JsonArray).isNotEmpty())
                AiApiFormat.GEMINI_NATIVE -> assertTrue((adapted["contents"] as JsonArray).isNotEmpty())
                AiApiFormat.OPENAI_CHAT -> Unit
            }
        }

        // Sensitive query params blocked; Azure api-version allowed
        assertFailsWith<AiConfigException> { validateOpenAiCompatibleEndpoint("https://api.example.com/v1?api_key=sk-123") }
        assertFailsWith<AiConfigException> { validateOpenAiCompatibleEndpoint("https://api.example.com/v1?token=abc") }
        assertEquals(
            "https://my.openai.azure.com/openai/deployments/gpt4/chat/completions?api-version=2024-10-21",
            validateOpenAiCompatibleEndpoint("https://my.openai.azure.com/openai/deployments/gpt4/chat/completions?api-version=2024-10-21"),
        )
    }

    @Test
    fun sortsProfilesByManualLatencyNameAndUpdatedTimestamp() {
        val p1 = AiProviderProfileSnapshot(
            profile = AiProviderProfile(
                id = "p1",
                name = "Zeta Slow",
                endpoint = "https://z.example.com/v1/chat/completions",
                model = "m1",
                updatedAtMs = 100L,
            ),
            hasApiKey = true,
            isActive = true,
        )
        val p2 = AiProviderProfileSnapshot(
            profile = AiProviderProfile(
                id = "p2",
                name = "Alpha Fast",
                endpoint = "https://a.example.com/v1/chat/completions",
                model = "m2",
                updatedAtMs = 300L,
            ),
            hasApiKey = true,
            isActive = false,
        )
        val p3 = AiProviderProfileSnapshot(
            profile = AiProviderProfile(
                id = "p3",
                name = "Beta Untested",
                endpoint = "https://b.example.com/v1/chat/completions",
                model = "m3",
                updatedAtMs = 200L,
            ),
            hasApiKey = true,
            isActive = false,
        )
        val p4 = AiProviderProfileSnapshot(
            profile = AiProviderProfile(
                id = "p4",
                name = "Gamma Failed",
                endpoint = "https://g.example.com/v1/chat/completions",
                model = "m4",
                updatedAtMs = 400L,
            ),
            hasApiKey = true,
            isActive = false,
        )
        val list = listOf(p1, p2, p3, p4)
        val latencies = mapOf(
            "p1" to AiProfileLatencySortKey(successLatencyMs = 420L),
            "p2" to AiProfileLatencySortKey(successLatencyMs = 115L),
            "p4" to AiProfileLatencySortKey(failed = true),
        )

        assertEquals(
            listOf("p2", "p1", "p3", "p4"),
            sortAiProviderProfiles(list, AiProfileSortMode.LATENCY_ASC, latencies).map { it.id },
        )
        assertEquals(
            listOf("p2", "p3", "p4", "p1"),
            sortAiProviderProfiles(list, AiProfileSortMode.NAME_ASC, latencies).map { it.id },
        )
        assertEquals(
            listOf("p4", "p2", "p3", "p1"),
            sortAiProviderProfiles(list, AiProfileSortMode.UPDATED_DESC, latencies).map { it.id },
        )
        assertEquals(
            listOf("p1", "p2", "p3", "p4"),
            sortAiProviderProfiles(list, AiProfileSortMode.MANUAL, latencies).map { it.id },
        )
    }

    @Test
    fun batchLatencyRunnerEnforcesConcurrencyIsolatesErrorsAndFeedsLatencySort() = runBlocking {
        val snaps = (1..6).map { idx ->
            AiProviderProfileSnapshot(
                profile = AiProviderProfile(
                    id = "prof_$idx",
                    name = "Relay $idx",
                    endpoint = "https://relay$idx.example.com/v1/chat/completions",
                    model = "m$idx",
                ),
                hasApiKey = true,
                isActive = idx == 1,
            )
        }
        val activeCount = AtomicInteger(0)
        val maxObserved = AtomicInteger(0)
        val recorded = mutableMapOf<String, AiProviderLatencyState>()

        runBatchProfileLatencyTests(
            targets = snaps,
            maxConcurrency = 3,
            measure = { snap ->
                val curr = activeCount.incrementAndGet()
                maxObserved.accumulateAndGet(curr, ::maxOf)
                try {
                    delay(20)
                    when (snap.id) {
                        "prof_3" -> throw AiHttpError(401)
                        "prof_5" -> 42L
                        "prof_2" -> 120L
                        "prof_1" -> 310L
                        "prof_4" -> 85L
                        else -> 210L
                    }
                } finally {
                    activeCount.decrementAndGet()
                }
            },
            onItemFinished = { id, state ->
                synchronized(recorded) { recorded[id] = state }
            },
        )

        assertTrue(maxObserved.get() in 1..3, "Expected bounded concurrency <= 3, saw ${maxObserved.get()}")
        assertEquals(6, recorded.size)
        assertTrue(recorded["prof_3"] is AiProviderLatencyState.Failed)
        assertEquals(42L, (recorded["prof_5"] as AiProviderLatencyState.Success).latencyMs)

        val sortedIds = sortAiProviderProfiles(
            profiles = snaps,
            mode = AiProfileSortMode.LATENCY_ASC,
            latencyById = recorded.mapValues { (_, st) -> st.toSortKey() },
        ).map { it.id }
        assertEquals(listOf("prof_5", "prof_4", "prof_2", "prof_6", "prof_1", "prof_3"), sortedIds)
    }

    @Test
    fun filtersProviderPresetsByQueryAndCategoryWithoutDuplicateProtocolSubtitles() {
        assertEquals(AiProviderPresetCatalog.presets.size, AiProviderPresetCatalog.filter("", null).size)

        val localOnly = AiProviderPresetCatalog.filter("", AiPresetCategory.LOCAL_GATEWAY)
        assertTrue(localOnly.isNotEmpty())
        assertTrue(localOnly.all { it.category == AiPresetCategory.LOCAL_GATEWAY })

        val ollamaMatches = AiProviderPresetCatalog.filter("ollama")
        assertTrue(ollamaMatches.any { it.id == "ollama_local" })
        assertTrue(ollamaMatches.any { it.id == "ollama_lan" })

        val aiApiMatches = AiProviderPresetCatalog.filter("aiapi.network", AiPresetCategory.AGGREGATOR_CLOUD)
        assertEquals(listOf("aiapi_network"), aiApiMatches.map { it.id })
        assertEquals("https://api.aiapi.network/v1/chat/completions", aiApiMatches.single().endpoint)

        val responsesMatches = AiProviderPresetCatalog.filter("responses")
        assertTrue(responsesMatches.any { it.id == "openai_responses" })

        // Verify no preset subtitle redundantly repeats the protocol shortLabel like "· OpenAI Chat"
        for (preset in AiProviderPresetCatalog.presets) {
            assertFalse(
                preset.subtitle.contains("· ${preset.apiFormat.shortLabel}", ignoreCase = true),
                "Preset ${preset.id} subtitle should not repeat protocol shortLabel: ${preset.subtitle}",
            )
        }
    }

    @Test
    fun formatsContextWindowUsageRatioCleanly() {
        assertNull(formatAiContextWindowUsageLabel(0, 128_000))
        assertNull(formatAiContextWindowUsageLabel(1_200, null))
        assertEquals("上下文 600/128K (<1%)", formatAiContextWindowUsageLabel(600, 128_000))
        assertEquals("上下文 12.4k/128K (9.7%)", formatAiContextWindowUsageLabel(12_400, 128_000))
        assertEquals("上下文 64.0k/128K (50%)", formatAiContextWindowUsageLabel(64_000, 128_000))
    }

    @Test
    fun addsAnthropicCacheControlBreakpointsAndPreservesBatchHistoryPrefix() {
        val multiTurn = buildJsonObject {
            put("model", "claude-sonnet-4-5")
            put("stream", true)
            putJsonArray("messages") {
                addJsonObject {
                    put("role", "system")
                    put("content", "System rules")
                }
                addJsonObject {
                    put("role", "user")
                    put("content", "Turn 1")
                }
                addJsonObject {
                    put("role", "assistant")
                    put("content", "Reply 1")
                }
                addJsonObject {
                    put("role", "user")
                    put("content", "Turn 2")
                }
            }
            putJsonArray("tools") {
                addJsonObject {
                    put("type", "function")
                    putJsonObject("function") {
                        put("name", "tool_a")
                        put("description", "A")
                        putJsonObject("parameters") { put("type", "object") }
                    }
                }
                addJsonObject {
                    put("type", "function")
                    putJsonObject("function") {
                        put("name", "tool_b")
                        put("description", "B")
                        putJsonObject("parameters") { put("type", "object") }
                    }
                }
            }
        }
        val adapted = adaptAiRequestBodyForFormat(multiTurn, AiApiFormat.ANTHROPIC_MESSAGES)
        val systemArr = adapted["system"] as JsonArray
        assertEquals(
            "ephemeral",
            (((systemArr.last() as JsonObject)["cache_control"] as JsonObject)["type"] as JsonPrimitive).contentOrNull,
        )
        val toolsArr = adapted["tools"] as JsonArray
        assertNull((toolsArr[0] as JsonObject)["cache_control"])
        assertEquals(
            "ephemeral",
            (((toolsArr[1] as JsonObject)["cache_control"] as JsonObject)["type"] as JsonPrimitive).contentOrNull,
        )
        val msgArr = adapted["messages"] as JsonArray
        assertEquals(3, msgArr.size)
        val penultimateBlocks = (msgArr[1] as JsonObject)["content"] as JsonArray
        assertEquals(
            "ephemeral",
            (((penultimateBlocks.last() as JsonObject)["cache_control"] as JsonObject)["type"] as JsonPrimitive).contentOrNull,
        )
        val lastBlocks = (msgArr[2] as JsonObject)["content"] as JsonArray
        assertNull((lastBlocks.last() as JsonObject)["cache_control"])

        // Ping has no system/tools/history so it should not inject cache_control
        val ping = buildAiPingRequestBodyForFormat("claude-sonnet-4-5", AiApiFormat.ANTHROPIC_MESSAGES)
        assertFalse(ping.toString().contains("cache_control"))

        // Batch-trimming hysteresis keeps history prefix stable across 4-turn blocks
        val turns11 = (1..11).toList()
        val turns12 = (1..12).toList()
        val turns14 = (1..14).toList()
        val turns15 = (1..15).toList()
        assertEquals((5..11).toList(), selectCacheFriendlyHistoryWindow(turns11, maxTurns = 10, trimBatch = 4))
        assertEquals((5..12).toList(), selectCacheFriendlyHistoryWindow(turns12, maxTurns = 10, trimBatch = 4))
        assertEquals((5..14).toList(), selectCacheFriendlyHistoryWindow(turns14, maxTurns = 10, trimBatch = 4))
        assertEquals((9..15).toList(), selectCacheFriendlyHistoryWindow(turns15, maxTurns = 10, trimBatch = 4))
    }
}
