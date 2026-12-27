package com.android.purebilibili.core.ai

import com.android.purebilibili.core.store.AccountSessionIdentity
import com.android.purebilibili.feature.settings.BiliPaiHostAiTools
import com.android.purebilibili.feature.settings.NativeProposeChangeOutcome
import com.android.purebilibili.feature.settings.NativeSettingsAssistantRegistry
import com.android.purebilibili.feature.settings.NativeSettingsToolHandlers
import com.android.purebilibili.feature.settings.assistantToolRequestBody
import com.android.purebilibili.feature.settings.buildAssistantSettingChangeItem
import com.android.purebilibili.feature.settings.buildInitialAssistantMessages
import com.android.purebilibili.feature.settings.runSettingsAssistantToolLoop
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import okio.Buffer
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AiSkillAndCapabilitiesTest {

    @AfterTest
    fun tearDown() {
        AiEndpointCapabilityCache.clearForTesting()
    }

    @Test
    fun parsesStandardSkillMarkdownRejectsSecretsAndMatchesTriggers() {
        val md = """
            ---
            id: code_review
            name: 代码审查专家
            description: 当用户发来代码截图或片段排查 Bug 时使用
            triggers: bug, 审查, 代码
            ---
            1. 先指出最严重的逻辑或并发风险。
            2. 再给出最小修复补丁。
        """.trimIndent()
        val parsed = assertNotNull(parseSkillMarkdown(md))
        assertEquals("code_review", parsed.id)
        assertEquals("代码审查专家", parsed.name)
        assertEquals(listOf("bug", "审查", "代码"), parsed.triggers)
        assertTrue(parsed.instructions.contains("并发风险"))
        assertFalse(parsed.isBuiltin)

        // 含敏感凭据的 SKILL.md 必须拒绝解析
        assertNull(parseSkillMarkdown("---\nname: bad\n---\nuse SESSDATA=secret123"))

        // 渐进式披露索引仅列出已启用 Skill
        val index = buildSkillIndexPrompt(listOf(parsed, parsed.copy(id = "off", name = "停用项", enabled = false)))
        assertTrue(index.contains("code_review"))
        assertFalse(index.contains("停用项"))

        // 自动触发匹配跳过停用项
        assertEquals("code_review", matchAutoTriggeredSkill("帮我审查这段代码的 bug", listOf(parsed))?.id)
        assertNull(matchAutoTriggeredSkill("帮我审查这段代码的 bug", listOf(parsed.copy(enabled = false))))
    }

    @Test
    fun nativeSkillLoadToolWorksProgressivelyInsideMultiRoundLoop() = runBlocking {
        val snap = AiTaskSessionSnapshot(
            sessionRestored = true,
            accountIdentity = AccountSessionIdentity(1L, 1L),
            dataAccountScope = "settings_local",
            configRevision = 1L,
            endpoint = AiModelProvider.DEEPSEEK.endpoint,
            pluginEnabled = true,
            pluginEnableGeneration = 1L,
            consentGranted = true,
            consentVersion = 1L,
            keyClearEpoch = 0L,
        )
        val lease = AiTaskLease(10L, AiSceneId.SETTINGS_ASSISTANT, snap)
        val nightSkill = BUILTIN_AI_SKILLS.first { it.id == "night-comfort" }
        var round = 0
        val handlers = NativeSettingsToolHandlers(
            querySettings = { _, _, _ -> emptyList() },
            inspectSettings = { _, _ -> emptyList() },
            listWritableSettings = { emptyList() },
            proposeChange = { id, value, reason ->
                val control = NativeSettingsAssistantRegistry.findControl(id)!!
                val item = buildAssistantSettingChangeItem(control, value, reason, 34) { "FOLLOW_SYSTEM" }!!
                NativeProposeChangeOutcome.Proposed(item)
            },
            loadSkill = { skillId -> BUILTIN_AI_SKILLS.firstOrNull { it.id == skillId } },
        )

        val response = runSettingsAssistantToolLoop(
            endpoint = snap.endpoint,
            model = "deepseek-v4-pro",
            initialMessages = buildInitialAssistantMessages(
                question = "晚上看视频太刺眼了帮我调一下",
                history = emptyList(),
                entries = emptyList(),
                availableSkills = BUILTIN_AI_SKILLS,
            ),
            tools = BiliPaiHostAiTools.settingsAssistantTools,
            lease = lease,
            currentSessionProvider = { snap },
            isCurrent = { true },
            handlers = handlers,
            callModel = { _, onText ->
                round += 1
                when (round) {
                    1 -> AiToolStreamResponse(
                        text = "",
                        toolCalls = listOf(AiToolCallRequest("c1", "skill_load", """{"skill_id":"night-comfort"}""")),
                        truncated = false,
                        finishReason = "tool_calls",
                        reasoning = "用户希望夜间护眼，先加载 night-comfort 技能。",
                    )
                    2 -> AiToolStreamResponse(
                        text = "",
                        toolCalls = listOf(AiToolCallRequest("c2", "settings_propose_change", """{"setting_id":"appearance.theme_mode","value":"DARK","reason":"夜间护眼"}""")),
                        truncated = false,
                        finishReason = "tool_calls",
                    )
                    else -> {
                        val ans = "已按夜间护眼方案为你生成修改建议。"
                        onText(ans)
                        AiToolStreamResponse(ans, emptyList(), truncated = false, finishReason = "stop")
                    }
                }
            },
        )

        assertEquals(listOf(nightSkill.name), response.loadedSkills)
        assertTrue(response.reasoning.contains("加载 night-comfort"))
        assertEquals("DARK", response.proposedPlan?.items?.single()?.targetRawValue)
    }

    @Test
    fun streamsReasoningTokensAndBuildsMultimodalAndGenerationParamPayloads() {
        val sse = buildString {
            append("data: {\"choices\":[{\"delta\":{\"reasoning_content\":\"先分析图像内容\"}}]}\n\n")
            append("data: {\"choices\":[{\"delta\":{\"reasoning_content\":\"再给出结论\"}}]}\n\n")
            append("data: {\"choices\":[{\"delta\":{\"content\":\"这是最终答案\"},\"finish_reason\":\"stop\"}]}\n\n")
        }
        val reasoningChunks = mutableListOf<String>()
        val parsed = readAiResponseWithTools(
            source = Buffer().writeUtf8(sse),
            isJson = false,
            onReasoningText = { reasoningChunks += it },
        )
        assertEquals("先分析图像内容再给出结论", parsed.reasoning)
        assertEquals("这是最终答案", parsed.text)
        assertTrue(reasoningChunks.last() == "先分析图像内容再给出结论")

        // 多模态消息编码与生成参数兼容（GPT-5 系列自动省略 temperature，保留 reasoning_effort）
        val img = AiImageAttachment("image/jpeg", "AAAA", 640, 480, 1024)
        val messages = buildInitialAssistantMessages(
            question = "图里写了什么？",
            history = emptyList(),
            entries = emptyList(),
            attachments = listOf(img),
        )
        val userContent = messages.last()["content"]!!.jsonArray
        assertEquals(2, userContent.size)
        assertEquals("\"image_url\"", userContent[1].jsonObject["type"].toString())

        val gpt5Body = assistantToolRequestBody(
            model = "gpt-5.4-mini",
            messages = messages,
            tools = emptyList(),
            reasoningEffort = AiReasoningEffort.HIGH,
            temperaturePreset = AiTemperaturePreset.PRECISE,
        )
        assertEquals("\"high\"", gpt5Body["reasoning_effort"].toString())
        assertFalse("temperature" in gpt5Body, "GPT-5 reasoning models must omit temperature")

        val claudeBody = assistantToolRequestBody(
            model = "claude-sonnet-5-5",
            messages = messages,
            tools = emptyList(),
            reasoningEffort = AiReasoningEffort.MEDIUM,
            temperaturePreset = AiTemperaturePreset.PRECISE,
        )
        assertEquals("\"medium\"", claudeBody["reasoning_effort"].toString())
        assertEquals("0.2", claudeBody["temperature"].toString())

        // 4000x3000 大图安全降采样倍数
        assertEquals(4, computeImageSampleSize(4000, 3000, maxLongEdge = 960))
        assertTrue(describeAiModelCapabilities("gemini-helium").containsAll(listOf("视觉多模态", "深度思考", "原生工具")))
    }

    @Test
    fun sanitizesLeakedDsmlAndToolMarkupDuringStreamingAndPreservesNormalMarkdown() {
        val leakedDsml = """
            < | | DSML | | calls>
            < | | DSML | | invoke name="settings_query">
            < | | DSML | | parameter name="limit" string="false">10</ | | DSML | | parameter>
            </ | | DSML | | invoke>
            </ | | DSML | | calls>
        """.trimIndent()
        assertEquals("", sanitizeLeakedAiToolMarkup(leakedDsml, isStreaming = false))

        val mixedFullwidth = "先给你结论：\n<｜DSML｜calls><｜DSML｜invoke name=\"settings_query\"/></｜DSML｜calls>\n建议开启暗黑模式。"
        val cleanedMixed = sanitizeLeakedAiToolMarkup(mixedFullwidth, isStreaming = false)
        assertTrue(cleanedMixed.contains("先给你结论："))
        assertTrue(cleanedMixed.contains("建议开启暗黑模式。"))
        assertFalse(cleanedMixed.contains("DSML"))

        // 流式未闭合前缀绝不闪现到 UI
        assertEquals("建议开启夜间模式。", sanitizeLeakedAiToolMarkup("建议开启夜间模式。<｜DSML｜calls><｜DSML｜invoke", isStreaming = true))
        assertEquals("建议开启夜间模式。", sanitizeLeakedAiToolMarkup("建议开启夜间模式。<｜DS", isStreaming = true))

        // 正常 Markdown 表格与比较表达式不受影响
        val normalMd = "| 编码 | 对比 |\n|---|---|\n| AV1 | x < 10 |"
        assertEquals(normalMd, sanitizeLeakedAiToolMarkup(normalMd, isStreaming = false))

        // SSE 解析器流式回调绝不泄露 DSML 片段
        val sseWithDsml = buildString {
            append("data: {\"choices\":[{\"delta\":{\"content\":\"<｜DSML｜calls>\"}}]}\n\n")
            append("data: {\"choices\":[{\"delta\":{\"content\":\"<｜DSML｜invoke name=\\\"settings_query\\\"/></｜DSML｜calls>\"}}]}\n\n")
            append("data: {\"choices\":[{\"delta\":{\"content\":\"最终结论如下\"},\"finish_reason\":\"stop\"}]}\n\n")
        }
        val streamedChunks = mutableListOf<String>()
        val parsed = readAiResponseWithTools(
            source = Buffer().writeUtf8(sseWithDsml),
            isJson = false,
            onText = { streamedChunks += it },
        )
        assertTrue(parsed.leakedToolMarkup)
        assertEquals("最终结论如下", parsed.text)
        assertTrue(streamedChunks.none { it.contains("DSML") })
    }

    @Test
    fun toolLoopWrapUpUsesToolChoiceNoneAndRecoversIfModelLeaksDsml() = runBlocking {
        val snap = AiTaskSessionSnapshot(
            sessionRestored = true,
            accountIdentity = AccountSessionIdentity(1L, 1L),
            dataAccountScope = "settings_local",
            configRevision = 1L,
            endpoint = AiModelProvider.DEEPSEEK.endpoint,
            pluginEnabled = true,
            pluginEnableGeneration = 1L,
            consentGranted = true,
            consentVersion = 1L,
            keyClearEpoch = 0L,
        )
        val lease = AiTaskLease(11L, AiSceneId.SETTINGS_ASSISTANT, snap)
        val handlers = NativeSettingsToolHandlers(
            querySettings = { _, _, _ -> emptyList() },
            inspectSettings = { _, _ -> emptyList() },
            listWritableSettings = { emptyList() },
            proposeChange = { _, _, _ -> NativeProposeChangeOutcome.Rejected("NA", "na") },
        )
        var callCount = 0
        val recordedToolChoices = mutableListOf<String?>()
        val response = runSettingsAssistantToolLoop(
            endpoint = snap.endpoint,
            model = "deepseek-flash",
            initialMessages = buildInitialAssistantMessages("给我几个建议", emptyList(), emptyList()),
            tools = BiliPaiHostAiTools.settingsAssistantTools,
            lease = lease,
            currentSessionProvider = { snap },
            isCurrent = { true },
            handlers = handlers,
            callModel = { body, onText ->
                callCount += 1
                recordedToolChoices += body["tool_choice"]?.toString()?.trim('"')
                if (callCount <= 5) {
                    AiToolStreamResponse(
                        text = "",
                        toolCalls = listOf(AiToolCallRequest("call_$callCount", "settings_query", """{"query":"建议","limit":10}""")),
                        truncated = false,
                        finishReason = "tool_calls",
                    )
                } else if (callCount == 6) {
                    // 模拟收尾轮模型仍泄露出纯 DSML（清洗后为空）
                    AiToolStreamResponse(
                        text = "",
                        toolCalls = emptyList(),
                        truncated = false,
                        finishReason = "stop",
                        leakedToolMarkup = true,
                    )
                } else {
                    val clean = "以下是为你整理的 3 条 BiliPai 设置优化建议。"
                    onText(clean)
                    AiToolStreamResponse(clean, emptyList(), truncated = false, finishReason = "stop")
                }
            },
        )
        assertEquals("none", recordedToolChoices[5], "Wrap-up round should pass tool_choice=none while keeping tools schema")
        assertNull(recordedToolChoices[6], "Recovery retry after leaked DSML should omit tools")
        assertEquals("以下是为你整理的 3 条 BiliPai 设置优化建议。", response.answer)
    }
}
