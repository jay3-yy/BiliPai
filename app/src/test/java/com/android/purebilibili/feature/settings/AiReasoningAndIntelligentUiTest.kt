package com.android.purebilibili.feature.settings

import com.android.purebilibili.core.ai.AiChatMessage
import com.android.purebilibili.core.ai.AiModelProvider
import com.android.purebilibili.core.ai.AiReasoningEffort
import com.android.purebilibili.core.ai.AiTemperaturePreset
import com.android.purebilibili.core.ai.AiToolCallRequest
import com.android.purebilibili.core.ai.buildAiChatRequestBody
import com.android.purebilibili.core.ai.resolveAiReasoningControlProfile
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AiReasoningAndIntelligentUiTest {

    private val sampleMessages = listOf(AiChatMessage("user", "你好"))

    @Test
    fun emitsOfficialProviderReasoningParametersPerDocumentation() {
        // DeepSeek: OFF -> thinking.type=disabled; HIGH -> reasoning_effort=high; omits temperature when thinking active
        val deepseekOff = buildAiChatRequestBody(
            model = "deepseek-flash",
            messages = sampleMessages,
            reasoningEffort = AiReasoningEffort.OFF,
            temperaturePreset = AiTemperaturePreset.PRECISE,
            provider = AiModelProvider.DEEPSEEK,
            endpoint = AiModelProvider.DEEPSEEK.endpoint,
        )
        assertEquals("disabled", deepseekOff["thinking"]?.jsonObject?.get("type")?.jsonPrimitive?.content)
        assertEquals("0.2", deepseekOff["temperature"]?.jsonPrimitive?.content)

        val deepseekHigh = buildAiChatRequestBody(
            model = "deepseek-v4-pro",
            messages = sampleMessages,
            reasoningEffort = AiReasoningEffort.HIGH,
            temperaturePreset = AiTemperaturePreset.PRECISE,
            provider = AiModelProvider.DEEPSEEK,
            endpoint = AiModelProvider.DEEPSEEK.endpoint,
        )
        assertEquals("high", deepseekHigh["reasoning_effort"]?.jsonPrimitive?.content)
        assertFalse("temperature" in deepseekHigh, "DeepSeek thinking mode should omit temperature")

        // OpenAI: MAX -> xhigh, OFF -> none
        val openAiMax = buildAiChatRequestBody(
            model = "gpt-5.4-mini",
            messages = sampleMessages,
            reasoningEffort = AiReasoningEffort.MAX,
            provider = AiModelProvider.OPEN_AI,
            endpoint = AiModelProvider.OPEN_AI.endpoint,
        )
        assertEquals("xhigh", openAiMax["reasoning_effort"]?.jsonPrimitive?.content)

        // OpenRouter: nested reasoning.effort object
        val openRouterHigh = buildAiChatRequestBody(
            model = "openai/gpt-5.4-mini",
            messages = sampleMessages,
            reasoningEffort = AiReasoningEffort.HIGH,
            provider = AiModelProvider.OPEN_ROUTER,
            endpoint = AiModelProvider.OPEN_ROUTER.endpoint,
        )
        assertEquals("high", openRouterHigh["reasoning"]?.jsonObject?.get("effort")?.jsonPrimitive?.content)

        val openRouterOff = buildAiChatRequestBody(
            model = "openai/gpt-5.4-mini",
            messages = sampleMessages,
            reasoningEffort = AiReasoningEffort.OFF,
            provider = AiModelProvider.OPEN_ROUTER,
            endpoint = AiModelProvider.OPEN_ROUTER.endpoint,
        )
        assertEquals("none", openRouterOff["reasoning"]?.jsonObject?.get("effort")?.jsonPrimitive?.content)
        assertEquals(true, openRouterOff["reasoning"]?.jsonObject?.get("exclude")?.jsonPrimitive?.booleanOrNull)

        // DashScope Qwen: enable_thinking + thinking_budget
        val qwenMedium = buildAiChatRequestBody(
            model = "qwen-plus",
            messages = sampleMessages,
            reasoningEffort = AiReasoningEffort.MEDIUM,
            provider = AiModelProvider.QWEN,
            endpoint = AiModelProvider.QWEN.endpoint,
        )
        assertEquals(true, qwenMedium["enable_thinking"]?.jsonPrimitive?.booleanOrNull)
        assertEquals(8192, qwenMedium["thinking_budget"]?.jsonPrimitive?.intOrNull)

        val qwenOff = buildAiChatRequestBody(
            model = "qwen-plus",
            messages = sampleMessages,
            reasoningEffort = AiReasoningEffort.OFF,
            provider = AiModelProvider.QWEN,
            endpoint = AiModelProvider.QWEN.endpoint,
        )
        assertEquals(false, qwenOff["enable_thinking"]?.jsonPrimitive?.booleanOrNull)

        // Zhipu GLM: thinking.type=enabled + reasoning_effort
        val zhipuHigh = buildAiChatRequestBody(
            model = "glm-5.3",
            messages = sampleMessages,
            reasoningEffort = AiReasoningEffort.HIGH,
            provider = AiModelProvider.ZHIPU,
            endpoint = AiModelProvider.ZHIPU.endpoint,
        )
        assertEquals("enabled", zhipuHigh["thinking"]?.jsonObject?.get("type")?.jsonPrimitive?.content)
        assertEquals("high", zhipuHigh["reasoning_effort"]?.jsonPrimitive?.content)

        // Kimi K3 always-on vs K2 toggleable
        val kimiK3Profile = resolveAiReasoningControlProfile(AiModelProvider.KIMI, AiModelProvider.KIMI.endpoint, "kimi-k3.1-pro")
        assertFalse(kimiK3Profile.supportsOff)
        val kimiK2Profile = resolveAiReasoningControlProfile(AiModelProvider.KIMI, AiModelProvider.KIMI.endpoint, "kimi-k2.6")
        assertTrue(kimiK2Profile.supportsOff)

        // SiliconFlow: enable_thinking + thinking_budget
        val sfLow = buildAiChatRequestBody(
            model = "Pro/zai-org/GLM-5.1",
            messages = sampleMessages,
            reasoningEffort = AiReasoningEffort.LOW,
            provider = AiModelProvider.SILICON_FLOW,
            endpoint = AiModelProvider.SILICON_FLOW.endpoint,
        )
        assertEquals(true, sfLow["enable_thinking"]?.jsonPrimitive?.booleanOrNull)
        assertEquals(2048, sfLow["thinking_budget"]?.jsonPrimitive?.intOrNull)

        // Interleaved thinking preserves reasoning_content on tool call assistant message
        val toolCallMsg = buildAssistantToolCallMessage(
            assistantText = "",
            toolCalls = listOf(AiToolCallRequest("call_1", "settings_query", """{"query":"夜间"}""")),
            reasoningContent = "先查询夜间模式设置",
        )
        assertEquals("先查询夜间模式设置", toolCallMsg["reasoning_content"]?.jsonPrimitive?.content)
    }

    @Test
    fun parsesIntelligentUiSpecsAndStreamingPendingBlocksSafely() {
        val streamingRaw = """
            先给你看对比：
            ```bili-ui
            {"type":"bar_chart","title":"编码压缩率
        """.trimIndent()
        val streamingBlocks = parseAssistantMarkdownBlocks(streamingRaw, isStreaming = true)
        assertEquals(2, streamingBlocks.size)
        assertIs<AssistantMarkdownBlock.RichText>(streamingBlocks[0])
        assertEquals(AssistantMarkdownBlock.IntelligentUiPending, streamingBlocks[1])

        val completedRaw = """
            结果如下：
            ```bili-ui
            {"type":"bar_chart","title":"编码压缩率对比","unit":"%","items":[{"label":"AV1","value":100,"highlight":true},{"label":"HEVC","value":78}]}
            ```
        """.trimIndent()
        val completedBlocks = parseAssistantMarkdownBlocks(completedRaw, isStreaming = false)
        assertEquals(2, completedBlocks.size)
        val uiBlock = assertIs<AssistantMarkdownBlock.IntelligentUi>(completedBlocks[1])
        val chart = assertIs<IntelligentUiSpec.BarChart>(uiBlock.spec)
        assertEquals("编码压缩率对比", chart.title)
        assertEquals(2, chart.items.size)
        assertTrue(chart.items[0].highlight)

        // Checklist & ActionGroup & secret/sensitive rejection
        val checklist = assertNotNull(
            parseIntelligentUiSpec("""{"type":"checklist","title":"排查步骤","items":[{"title":"开启硬解","checked":true},{"title":"检查网络"}]}""")
        )
        assertIs<IntelligentUiSpec.Checklist>(checklist)
        assertEquals(2, checklist.items.size)

        // Rejects leaked secret in UI JSON
        assertNull(parseIntelligentUiSpec("""{"type":"callout","title":"Key","body":"sk-proj-1234567890abcdef"}"""))

        // Rejects sensitive setting action
        val sensitiveActionGroup = parseIntelligentUiSpec(
            """{"type":"action_group","title":"操作","actions":[{"kind":"preview_setting","label":"改隐私","setting_id":"privacy.lock_pin","value":"false"}]}"""
        )
        assertNull(sensitiveActionGroup)

        // Video Timeline + SeekVideo parsing
        val timeline = assertNotNull(
            parseIntelligentUiSpec(
                """{"type":"timeline","title":"视频章节要点","items":[{"time":"01:25","title":"核心架构","detail":"介绍解码流水线"},{"time_sec":210,"title":"性能对比"}]}"""
            )
        )
        val parsedTimeline = assertIs<IntelligentUiSpec.Timeline>(timeline)
        assertEquals(2, parsedTimeline.items.size)
        assertEquals(85L, parsedTimeline.items[0].timeSec)
        assertEquals("03:30", parsedTimeline.items[1].timeLabel)

        val seekGroup = assertNotNull(
            parseIntelligentUiSpec(
                """{"type":"action_group","title":"跳转","actions":[{"kind":"seek_video","label":"跳到总结","time":"04:10"}]}"""
            )
        )
        val parsedSeekGroup = assertIs<IntelligentUiSpec.ActionGroup>(seekGroup)
        val seekAct = assertIs<IntelligentUiAction.SeekVideo>(parsedSeekGroup.actions.first())
        assertEquals(250L, seekAct.timeSec)

        // Blockquote Markdown block
        val quoteBlocks = parseAssistantMarkdownBlocks("> 小补充：选对编码就行", isStreaming = false)
        assertEquals(1, quoteBlocks.size)
        assertIs<AssistantMarkdownBlock.Blockquote>(quoteBlocks[0])
    }

    @Test
    fun historySessionSortingSanitizationAndRoundTripWorkCleanly() {
        val turn = AssistantTurn(
            id = 7L,
            question = "对比一下 AV1 和 HEVC 的码率与解码功耗",
            answer = "AV1 压缩率更高",
            modelLabel = "DeepSeek · deepseek-flash",
            status = AssistantStatus.COMPLETE,
        )
        val restored = turn.toPersistedTurn().toLiveTurn()
        assertEquals("DeepSeek · deepseek-flash", restored.modelLabel)
        assertEquals(AssistantStatus.COMPLETE, restored.status)

        val s1 = AssistantSessionRecord(
            id = "a",
            title = deriveAssistantSessionTitle(turn.question),
            updatedAtMs = 1_000L,
            pinned = false,
            turns = listOf(turn.toPersistedTurn()),
        )
        val s2 = s1.copy(id = "b", updatedAtMs = 500L, pinned = true)
        val s3 = s1.copy(id = "c", updatedAtMs = 2_000L, pinned = false)
        assertEquals(listOf("b", "c", "a"), sortAssistantSessions(listOf(s1, s2, s3)).map { it.id })

        // Rejects turns containing leaked API key when persisting
        val leaked = s1.copy(
            turns = listOf(AssistantPersistedTurn(id = 1L, question = "my key is sk-proj-0123456789abcdef")),
        )
        assertNull(sanitizeSessionForPersistence(leaked))
    }

    @Test
    fun parsesMarkdownTableAlignmentsAndComputesAlignedColumnWidths() {
        val raw = """
            | # | 标题 | UP 主 | 时长 |
            | :---: | --- | --- | ---: |
            | 1 | 【毕导】看了这个视频，你会释怀你倒霉的一生 | 毕导 | 9:12 |
            | 2 | 为什么人类会喝酒，酒精为什么是一级致癌物 | 鹿哥Gust | 8:45 |
            | 4 | 宇宙中最罕见的恒星 | 西瓜新视界 | 8:00 |
        """.trimIndent()
        val blocks = parseAssistantMarkdownBlocks(raw, isStreaming = false)
        assertEquals(1, blocks.size)
        val table = assertIs<AssistantMarkdownBlock.Table>(blocks[0])
        assertEquals(
            listOf(
                MarkdownTableAlignment.CENTER,
                MarkdownTableAlignment.START,
                MarkdownTableAlignment.START,
                MarkdownTableAlignment.END,
            ),
            table.alignments,
        )

        // 常见手机屏宽（328dp 卡片宽度）下 4 列表可完整显示且每列有统一确定宽度，序号列紧凑、标题列最宽
        val phoneMetrics = computeMarkdownTableLayoutMetrics(
            headers = table.headers,
            rows = table.rows,
            availableWidthDp = 328f,
        )
        assertEquals(4, phoneMetrics.columnWidthsDp.size)
        assertFalse(phoneMetrics.horizontalScrollRequired, "4-column playlist table should fit phone width without clipping")
        assertTrue(phoneMetrics.columnWidthsDp[0] < 45f, "Index column should stay compact, got ${phoneMetrics.columnWidthsDp[0]}")
        assertTrue(phoneMetrics.columnWidthsDp[1] > phoneMetrics.columnWidthsDp[2], "Title column should be wider than author column")
        assertTrue(phoneMetrics.columnWidthsDp[3] >= 44f, "Duration column should fit 8:00 cleanly")

        // 7 列超宽表自动启用横向滚动并保持整表统一列宽
        val wideHeaders = listOf("#", "标题", "UP 主", "分区", "播放量", "点赞", "时长")
        val wideRows = listOf(listOf("1", "超长视频标题测试文本内容展示", "测试UP主名称", "科普", "128.5万", "10.2万", "12:34"))
        val wideMetrics = computeMarkdownTableLayoutMetrics(
            headers = wideHeaders,
            rows = wideRows,
            availableWidthDp = 320f,
        )
        assertEquals(7, wideMetrics.columnWidthsDp.size)
        assertTrue(wideMetrics.horizontalScrollRequired)
        assertTrue(wideMetrics.totalTableWidthDp > 320f)
    }
}
