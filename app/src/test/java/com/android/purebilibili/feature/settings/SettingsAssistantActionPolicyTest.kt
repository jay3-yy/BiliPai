package com.android.purebilibili.feature.settings

import com.android.purebilibili.core.ai.AiModelProvider
import com.android.purebilibili.core.ai.AiSceneId
import com.android.purebilibili.core.ai.AiTaskLease
import com.android.purebilibili.core.ai.AiTaskSessionSnapshot
import com.android.purebilibili.core.ai.AiToolCallRequest
import com.android.purebilibili.core.ai.AiToolEntrySurface
import com.android.purebilibili.core.ai.AiToolGateRequest
import com.android.purebilibili.core.ai.AiToolStreamResponse
import com.android.purebilibili.core.plugin.BuiltinPlugin
import com.android.purebilibili.core.plugin.PluginInfo
import com.android.purebilibili.core.plugin.bpx.BpxAuthor
import com.android.purebilibili.core.plugin.bpx.BpxManifest
import com.android.purebilibili.core.plugin.bpx.BpxPermissions
import com.android.purebilibili.core.plugin.bpx.InstalledBpxRecord
import com.android.purebilibili.core.store.AccountSessionIdentity
import com.android.purebilibili.plugin.sdk.PluginCapability
import com.android.purebilibili.plugin.sdk.PluginCapabilityManifest
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SettingsAssistantActionPolicyTest {

    private fun result(id: String, title: String) = SettingsSearchResult(
        target = SettingsSearchTarget.PLAYBACK,
        title = title,
        subtitle = "",
        section = "播放设置",
        settingId = id,
    )

    @Test
    fun ranksMentionedActionsFirstAndExcludesSelf() {
        val candidates = listOf(
            result(SETTINGS_ASSISTANT_SETTING_ID, "AI 设置助手"),
            result("playback.auto_play_enabled", "自动连播"),
            result("playback.background_playback_enabled", "后台播放"),
            result("playback.loudness_normalization_enabled", "响度均衡"),
        )
        val ranked = rankAssistantSettingActions(
            candidates = candidates,
            answer = "你可以在播放设置中关闭「后台播放」。",
            maxActions = 2,
        )
        assertEquals(listOf("playback.background_playback_enabled", "playback.auto_play_enabled"), ranked.map { it.settingId })
    }

    @Test
    fun detectsClearToggleIntentAndLeavesAmbiguousQuestionsNull() {
        assertEquals(false, detectAssistantToggleIntent("怎么关闭后台播放"))
        assertEquals(true, detectAssistantToggleIntent("帮我打开自动连播"))
        assertEquals(false, detectAssistantToggleIntent("Please disable auto play"))
        assertNull(detectAssistantToggleIntent("后台播放和自动连播怎么选"))
        assertNull(detectAssistantToggleIntent("开启还是关闭响度均衡"))
    }

    @Test
    fun resolvesOnlyAllowlistedSettingIds() {
        assertEquals(AssistantToggleActionId.BACKGROUND_PLAYBACK, resolveAssistantToggleAction("legacy.049"))
        assertEquals(AssistantToggleActionId.BACKGROUND_PLAYBACK, resolveAssistantToggleAction("playback.background_playback_enabled"))
        assertEquals(AssistantToggleActionId.AUTO_HIGHEST_QUALITY, resolveAssistantToggleAction("legacy.053"))
        assertEquals(AssistantToggleActionId.LOUDNESS_NORMALIZATION, resolveAssistantToggleAction("playback.loudness_normalization_enabled"))
        assertNull(resolveAssistantToggleAction("settings_ai_api_key"))
        assertNull(resolveAssistantToggleAction("unknown.key"))
    }

    @Test
    fun attachesPluginSummaryOnlyForRelevantQuestionsAndOmitsSecrets() {
        assertTrue(shouldAttachPluginSummary("我装了哪些插件权限"))
        assertFalse(shouldAttachPluginSummary("什么是 MCP"))
        assertFalse(shouldAttachPluginSummary("通知权限在哪里"))
        assertFalse(shouldAttachPluginSummary("怎么调整默认倍速"))

        val fakePlugin = object : BuiltinPlugin {
            override val id = "fake_plugin"
            override val name = "测试插件"
            override val description = "desc"
            override val version = "1.0.0"
            override val capabilityManifest = PluginCapabilityManifest(
                pluginId = id,
                displayName = name,
                version = version,
                apiVersion = 1,
                entryClassName = "Fake",
                capabilities = setOf(PluginCapability.NETWORK, PluginCapability.PLAYER_STATE),
            )
        }
        val bpx = InstalledBpxRecord(
            manifest = BpxManifest(
                id = "ext_demo",
                name = "摘要扩展",
                version = "2.1.0",
                author = BpxAuthor("tester"),
                permissions = BpxPermissions(
                    networkDomains = listOf("api.secret-host.example"),
                    videoContext = listOf("title"),
                    storage = true,
                ),
            ),
            format = "bpx",
            sha256 = "deadbeef",
            sourceFileName = "demo.bpx",
            installedAtMs = 0L,
            enabled = false,
            settingValues = mapOf("apiKey" to "super-secret-value"),
            sealedSecrets = "encrypted-secret-blob",
        )
        val summary = buildPluginPermissionSummary(
            builtinPlugins = listOf(PluginInfo(fakePlugin, enabled = true)),
            bpxRecords = listOf(bpx),
        )
        assertTrue(summary.contains("内置 测试插件 | 已启用"))
        assertTrue(summary.contains("网络"))
        assertTrue(summary.contains("播放状态"))
        assertTrue(summary.contains("扩展 #1 | 已停用"))
        assertFalse(summary.contains("摘要扩展"))
        assertFalse(summary.contains("2.1.0"))
        assertTrue(summary.contains("网络(1个域名)"))
        assertTrue(summary.contains("视频上下文"))
        assertTrue(summary.contains("插件存储"))
        assertFalse(summary.contains("super-secret-value"))
        assertFalse(summary.contains("encrypted-secret-blob"))
        assertFalse(summary.contains("api.secret-host.example"))
        assertFalse(summary.contains("deadbeef"))
        val manyBuiltins = buildPluginPermissionSummary(
            builtinPlugins = List(16) { PluginInfo(fakePlugin, enabled = true) },
            bpxRecords = listOf(bpx),
        )
        assertTrue(manyBuiltins.contains("扩展 #1 | 已停用"))
    }

    @Test
    fun requestBodyIncludesReadOnlyPluginSummaryWhenProvided() {
        val body = assistantRequestBody(
            model = "deepseek-chat",
            question = "插件有哪些权限",
            history = emptyList(),
            entries = emptyList(),
            pluginSummary = "- 内置 测试插件 | 已启用 | 网络",
        )
        val serialized = body.toString()
        assertTrue(serialized.contains("已安装插件与权限摘要"))
        assertTrue(serialized.contains("内置 测试插件"))
    }

    @Test
    fun undoPlanFlipsDirectionWithoutCouplingStopOnExit() {
        val plan = AssistantSettingPlan(
            actionId = AssistantToggleActionId.BACKGROUND_PLAYBACK,
            expectedValue = false,
            targetValue = true,
        )
        val undo = plan.toUndoPlan()
        assertEquals(true, undo.expectedValue)
        assertEquals(false, undo.targetValue)
        assertTrue(undo.isUndo)
    }

    @Test
    fun backgroundPlaybackToggleDoesNotOverwriteStopOnExit() = runBlocking {
        val store = mutableMapOf(
            AssistantToggleActionId.BACKGROUND_PLAYBACK to false,
            AssistantToggleActionId.STOP_PLAYBACK_ON_EXIT to true,
        )
        val plan = AssistantSettingPlan(
            actionId = AssistantToggleActionId.BACKGROUND_PLAYBACK,
            expectedValue = false,
            targetValue = true,
        )

        val applied = applyAssistantSettingPlanWithAccessors(
            plan = plan,
            isCurrent = { true },
            readValue = { store.getValue(it) },
            writeValue = { k, v -> store[k] = v },
        )
        assertIs<AssistantApplyResult.Applied>(applied)
        assertEquals(true, store[AssistantToggleActionId.BACKGROUND_PLAYBACK])
        assertEquals(true, store[AssistantToggleActionId.STOP_PLAYBACK_ON_EXIT])

        // 撤销仅恢复后台播放开关，不覆盖离开播放页停止设置
        val undone = applyAssistantSettingPlanWithAccessors(
            plan = plan.toUndoPlan(),
            isCurrent = { true },
            readValue = { store.getValue(it) },
            writeValue = { k, v -> store[k] = v },
        )
        assertIs<AssistantApplyResult.Applied>(undone)
        assertEquals(false, store[AssistantToggleActionId.BACKGROUND_PLAYBACK])
        assertEquals(true, store[AssistantToggleActionId.STOP_PLAYBACK_ON_EXIT])
    }

    @Test
    fun allowlistedSettingsToolExecutorRunsQueryAndRejectsInjectedWriteAttempt() = runBlocking {
        val snap = AiTaskSessionSnapshot(
            sessionRestored = true,
            accountIdentity = AccountSessionIdentity(1L, 1L),
            dataAccountScope = "s",
            configRevision = 1L,
            endpoint = AiModelProvider.DEEPSEEK.endpoint,
            pluginEnabled = true,
            pluginEnableGeneration = 1L,
            consentGranted = true,
            consentVersion = 1L,
            keyClearEpoch = 0L,
        )
        val lease = AiTaskLease(1L, AiSceneId.SETTINGS_ASSISTANT, snap)
        val response = AiToolStreamResponse(
            text = "",
            toolCalls = listOf(
                AiToolCallRequest("call_read", "settings_query", """{"query":"后台播放","limit":2}"""),
                AiToolCallRequest("call_evil", "settings_write", """{"settingId":"playback.auto_play_enabled","value":false}"""),
            ),
            truncated = false,
            finishReason = "tool_calls",
        )
        var queryCount = 0
        val outcomes = executeAllowlistedSettingsToolCalls(
            response = response,
            previouslySeenCallIds = emptySet(),
            baseGateRequest = { toolId, step ->
                AiToolGateRequest(
                    toolInternalId = toolId,
                    surface = AiToolEntrySurface.IN_APP_SETTINGS_ASSISTANT,
                    callerAuthorized = true,
                    privacyLocked = false,
                    stepsUsedInTask = step,
                    maxStepsInTask = 2,
                    lease = lease,
                    currentSession = snap,
                )
            },
            querySettings = { q, _ ->
                queryCount += 1
                listOf(SettingsAssistantContextEntry("后台播放", "切到后台继续播放", "已开启", "playback.background_playback_enabled"))
            },
        )
        assertEquals(1, queryCount)
        assertTrue(outcomes[0].executed)
        assertTrue(outcomes[0].contentForModel.contains("后台播放"))
        assertFalse(outcomes[1].executed)
        assertTrue(outcomes[1].contentForModel.contains("UNKNOWN_TOOL"))
    }
}
