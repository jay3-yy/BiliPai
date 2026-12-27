package com.android.purebilibili.core.ai

import com.android.purebilibili.core.store.AccountSessionIdentity
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.buildJsonObject
import okio.Buffer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AiToolProtocolAndGateTest {

    private fun validSnapshot(
        mid: Long = 1001L,
        generation: Long = 1L,
        pluginEnabled: Boolean = true,
        pluginGen: Long = 1L,
    ) = AiTaskSessionSnapshot(
        sessionRestored = true,
        accountIdentity = AccountSessionIdentity(mid = mid, generation = generation),
        dataAccountScope = "scope-1",
        configRevision = 1L,
        endpoint = AiModelProvider.DEEPSEEK.endpoint,
        pluginEnabled = pluginEnabled,
        pluginEnableGeneration = pluginGen,
        consentGranted = true,
        consentVersion = 1L,
        keyClearEpoch = 0L,
    )

    @Test
    fun nameMapperEnforcesOpenAiFormatAndDetectsCollisions() {
        val mapper = AiToolNameMapper(
            listOf(
                AiToolNameBinding("settings.query", "settings_query"),
                AiToolNameBinding("bangumi.query_today", "bangumi_query_today"),
            )
        )
        assertEquals("settings_query", mapper.toAdapterName("settings.query"))
        assertEquals("settings.query", mapper.toInternalId("settings_query"))
        assertNull(mapper.toInternalId("unknown_tool"))

        // 重名冲突检测
        assertFailsWith<IllegalArgumentException> {
            AiToolNameMapper(
                listOf(
                    AiToolNameBinding("a.b", "same_name"),
                    AiToolNameBinding("c.d", "same_name"),
                )
            )
        }
        // 非法 OpenAI 函数名（含点号或超 64 字符）
        assertFailsWith<IllegalArgumentException> {
            AiToolNameMapper(listOf(AiToolNameBinding("a.b", "a.b")))
        }
        assertFailsWith<IllegalArgumentException> {
            AiToolNameMapper(listOf(AiToolNameBinding("a.b", "a".repeat(65))))
        }
    }

    @Test
    fun streamParserAssemblesFragmentedToolCallsAndRejectsTruncatedOrDuplicateCalls() {
        val sse = buildString {
            append("data: {\"choices\":[{\"delta\":{\"tool_calls\":[{\"index\":0,\"id\":\"call_1\",\"function\":{\"name\":\"settings_\",\"arguments\":\"{\\\"query\\\":\\\"\"}}]}}]}\n\n")
            append("data: {\"choices\":[{\"delta\":{\"tool_calls\":[{\"index\":0,\"function\":{\"name\":\"query\",\"arguments\":\"后台播放\\\",\\\"limit\\\":3}\"}}]},\"finish_reason\":\"tool_calls\"}]}\n\n")
        }
        val parsed = readAiResponseWithTools(source = Buffer().writeUtf8(sse), isJson = false)
        assertEquals(1, parsed.toolCalls.size)
        assertEquals("call_1", parsed.toolCalls[0].callId)
        assertEquals("settings_query", parsed.toolCalls[0].adapterName)
        assertEquals("{\"query\":\"后台播放\",\"limit\":3}", parsed.toolCalls[0].rawArgumentsJson)

        val mapper = AiToolNameMapper(listOf(AiToolNameBinding("settings.query", "settings_query")))
        val rules = mapOf(
            "settings.query" to listOf(
                AiToolArgRule("query", AiToolArgType.STRING, required = true, maxLength = 50),
                AiToolArgRule("limit", AiToolArgType.INT, required = false, minInt = 1, maxInt = 6),
            )
        )
        val validated = validateAiToolCalls(parsed, mapper, rules)
        val valid = assertIs<AiToolValidationResult.Valid>(validated.single())
        assertEquals("settings.query", valid.internalId)
        assertEquals("后台播放", valid.normalizedArgs["query"]?.content)

        // 截断响应必须拒绝全部工具调用
        val truncatedInvalid = validateAiToolCalls(parsed.copy(truncated = true), mapper, rules)
        val errTruncated = assertIs<AiToolValidationResult.Invalid>(truncatedInvalid.single())
        assertEquals(AiToolCallValidationError.TRUNCATED_RESPONSE, errTruncated.error)

        // 重复 callId 必须拒绝
        val duplicateInvalid = validateAiToolCalls(parsed, mapper, rules, previouslySeenCallIds = setOf("call_1"))
        val errDup = assertIs<AiToolValidationResult.Invalid>(duplicateInvalid.single())
        assertEquals(AiToolCallValidationError.DUPLICATE_CALL_ID, errDup.error)

        // 未声明字段与凭据注入必须拒绝
        val extraFieldResp = parsed.copy(
            toolCalls = listOf(AiToolCallRequest("call_2", "settings_query", """{"query":"后台","confirmed":true}"""))
        )
        val errField = assertIs<AiToolValidationResult.Invalid>(validateAiToolCalls(extraFieldResp, mapper, rules).single())
        assertEquals(AiToolCallValidationError.UNALLOWED_FIELD, errField.error)

        val secretResp = parsed.copy(
            toolCalls = listOf(AiToolCallRequest("call_3", "settings_query", """{"query":"SESSDATA=leaked"}"""))
        )
        val errSecret = assertIs<AiToolValidationResult.Invalid>(validateAiToolCalls(secretResp, mapper, rules).single())
        assertEquals(AiToolCallValidationError.SECRET_DETECTED, errSecret.error)
    }

    @Test
    fun hostAuthorizationEnforcesSurfaceDataScopePrivacyAndConfirmationIntersection() {
        val settingsTool = AiToolDescriptor(
            internalId = "settings.query",
            description = "read settings",
            dataScope = AiToolDataScope.APP_LOCAL_STATE,
            allowedSurfaces = setOf(AiToolEntrySurface.IN_APP_SETTINGS_ASSISTANT),
            requiresUserConfirmation = false,
            argRules = emptyList(),
            parametersSchema = buildJsonObject {},
        )
        val bangumiTool = AiToolDescriptor(
            internalId = "bangumi.query_today",
            description = "public bangumi",
            dataScope = AiToolDataScope.PUBLIC_DATA,
            allowedSurfaces = setOf(AiToolEntrySurface.LOCAL_MCP_PILOT, AiToolEntrySurface.ANDROID_APP_FUNCTIONS),
            requiresUserConfirmation = false,
            argRules = emptyList(),
            parametersSchema = buildJsonObject {},
        )
        val writeTool = AiToolDescriptor(
            internalId = "settings.apply",
            description = "mutate local setting",
            dataScope = AiToolDataScope.APP_LOCAL_STATE,
            allowedSurfaces = setOf(AiToolEntrySurface.IN_APP_SETTINGS_ASSISTANT),
            requiresUserConfirmation = true,
            argRules = emptyList(),
            parametersSchema = buildJsonObject {},
        )
        val registry = listOf(settingsTool, bangumiTool, writeTool).associateBy { it.internalId }
        val snap = validSnapshot()
        val lease = AiTaskLease(1L, AiSceneId.SETTINGS_ASSISTANT, snap)

        // 允许设置助手查询设置
        assertIs<AiToolGateDecision.Allowed>(
            evaluateAiToolAuthorization(
                registry,
                AiToolGateRequest("settings.query", AiToolEntrySurface.IN_APP_SETTINGS_ASSISTANT, true, false, 0, 2, lease, snap),
            )
        )
        // MCP 试点严禁调用非公开设置工具
        val mcpDenied = assertIs<AiToolGateDecision.Denied>(
            evaluateAiToolAuthorization(
                registry,
                AiToolGateRequest("settings.query", AiToolEntrySurface.LOCAL_MCP_PILOT, true, false, 0, 2, lease, snap),
            )
        )
        assertEquals(AiToolDenialReason.SURFACE_NOT_ALLOWED, mcpDenied.reason)

        // MCP 试点允许公开番剧，即使隐私锁开启
        assertIs<AiToolGateDecision.Allowed>(
            evaluateAiToolAuthorization(
                registry,
                AiToolGateRequest("bangumi.query_today", AiToolEntrySurface.LOCAL_MCP_PILOT, true, true, 0, 2, lease, snap),
            )
        )
        // 写工具缺少宿主一次性确认必须拒绝
        val confirmDenied = assertIs<AiToolGateDecision.Denied>(
            evaluateAiToolAuthorization(
                registry,
                AiToolGateRequest("settings.apply", AiToolEntrySurface.IN_APP_SETTINGS_ASSISTANT, true, false, 0, 2, lease, snap),
                hasHostIssuedConfirmation = false,
            )
        )
        assertEquals(AiToolDenialReason.CONFIRMATION_REQUIRED, confirmDenied.reason)
    }

    @Test
    fun oneTimeConfirmationBlocksReplayExpiryAccountSwitchAndStaleState() = runBlocking {
        var fakeClock = 1_000L
        val registry = AiConfirmationRegistry(clockMs = { fakeClock })

        val token = registry.issue(
            surface = AiToolEntrySurface.IN_APP_SETTINGS_ASSISTANT,
            toolInternalId = "settings.apply",
            normalizedArgsJson = """{"target":true}""",
            targetId = "playback.background_playback_enabled",
            expectedStateSnapshot = mapOf("bg" to "false", "stop_exit" to "true"),
            accountGeneration = 7L,
            ttlMs = 10_000L,
        )
        var executions = 0
        val first = registry.consumeAndExecute(
            confirmationId = token.confirmationId,
            surface = AiToolEntrySurface.IN_APP_SETTINGS_ASSISTANT,
            toolInternalId = "settings.apply",
            targetId = "playback.background_playback_enabled",
            currentAccountGeneration = 7L,
            readCurrentStateSnapshot = { mapOf("bg" to "false", "stop_exit" to "true") },
            execute = {
                executions += 1
                "applied"
            },
        )
        assertIs<AiConfirmationExecutionResult.Executed<String>>(first)
        assertEquals(1, executions)

        // 重复提交同一确认票据被拒绝且不再次执行
        val replay = assertIs<AiConfirmationExecutionResult.Rejected>(
            registry.consumeAndExecute(
                confirmationId = token.confirmationId,
                surface = AiToolEntrySurface.IN_APP_SETTINGS_ASSISTANT,
                toolInternalId = "settings.apply",
                targetId = "playback.background_playback_enabled",
                currentAccountGeneration = 7L,
                readCurrentStateSnapshot = { mapOf("bg" to "false", "stop_exit" to "true") },
                execute = {
                    executions += 1
                    "replayed"
                },
            )
        )
        assertEquals(AiConfirmationConsumeFailure.NOT_FOUND_OR_ALREADY_USED, replay.reason)
        assertEquals(1, executions)

        // 联动状态在确认前被手动改过 -> STATE_STALE
        val tokenStale = registry.issue(
            surface = AiToolEntrySurface.IN_APP_SETTINGS_ASSISTANT,
            toolInternalId = "settings.apply",
            normalizedArgsJson = """{"target":true}""",
            targetId = "playback.background_playback_enabled",
            expectedStateSnapshot = mapOf("bg" to "false", "stop_exit" to "true"),
            accountGeneration = 7L,
            ttlMs = 10_000L,
        )
        val staleResult = assertIs<AiConfirmationExecutionResult.Rejected>(
            registry.consumeAndExecute(
                confirmationId = tokenStale.confirmationId,
                surface = AiToolEntrySurface.IN_APP_SETTINGS_ASSISTANT,
                toolInternalId = "settings.apply",
                targetId = "playback.background_playback_enabled",
                currentAccountGeneration = 7L,
                readCurrentStateSnapshot = { mapOf("bg" to "false", "stop_exit" to "false") },
                execute = { executions += 1 },
            )
        )
        assertEquals(AiConfirmationConsumeFailure.STATE_STALE, staleResult.reason)

        // 过期票据 -> EXPIRED
        val tokenExpired = registry.issue(
            surface = AiToolEntrySurface.IN_APP_SETTINGS_ASSISTANT,
            toolInternalId = "settings.apply",
            normalizedArgsJson = "{}",
            targetId = "t",
            expectedStateSnapshot = emptyMap(),
            accountGeneration = 7L,
            ttlMs = 5_000L,
        )
        fakeClock += 6_000L
        val expiredResult = assertIs<AiConfirmationExecutionResult.Rejected>(
            registry.consumeAndExecute(
                confirmationId = tokenExpired.confirmationId,
                surface = AiToolEntrySurface.IN_APP_SETTINGS_ASSISTANT,
                toolInternalId = "settings.apply",
                targetId = "t",
                currentAccountGeneration = 7L,
                readCurrentStateSnapshot = { emptyMap() },
                execute = { executions += 1 },
            )
        )
        assertEquals(AiConfirmationConsumeFailure.EXPIRED, expiredResult.reason)
        assertEquals(1, executions)
    }

    @Test
    fun toolResultSanitizerRedactsSecretsAndTruncatesOversizedOutput() {
        val redacted = sanitizeAiToolResultForModel("cookie=abc SESSDATA=secret123")
        assertTrue(redacted.contains("redacted"))
        val clipped = sanitizeAiToolResultForModel("x".repeat(500), maxChars = 100)
        assertTrue(clipped.length < 130 && clipped.endsWith("…(truncated)"))
    }
}
