package com.android.purebilibili.feature.settings

import com.android.purebilibili.core.ai.AiCapabilitySupport
import com.android.purebilibili.core.ai.AiEndpointCapabilityCache
import com.android.purebilibili.core.ai.AiHttpError
import com.android.purebilibili.core.ai.AiModelProvider
import com.android.purebilibili.core.ai.AiSceneId
import com.android.purebilibili.core.ai.AiTaskLease
import com.android.purebilibili.core.ai.AiTaskSessionSnapshot
import com.android.purebilibili.core.ai.AiToolCallRequest
import com.android.purebilibili.core.ai.AiToolStreamResponse
import com.android.purebilibili.core.store.AccountSessionIdentity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SettingsAssistantNativeToolsTest {

    @AfterTest
    fun tearDown() {
        AiEndpointCapabilityCache.clearForTesting()
    }

    private fun validSnapshot(endpoint: String = AiModelProvider.DEEPSEEK.endpoint) = AiTaskSessionSnapshot(
        sessionRestored = true,
        accountIdentity = AccountSessionIdentity(mid = 1001L, generation = 1L),
        dataAccountScope = "settings_local",
        configRevision = 1L,
        endpoint = endpoint,
        pluginEnabled = true,
        pluginEnableGeneration = 1L,
        consentGranted = true,
        consentVersion = 1L,
        keyClearEpoch = 0L,
    )

    @Test
    fun nativeRegistryHasUniqueNonSensitiveIdsAndStrictValueNormalization() {
        val controls = NativeSettingsAssistantRegistry.allControls
        assertTrue(controls.size >= 45, "Expected rich native control registry, got ${controls.size}")
        assertEquals(controls.size, controls.map { it.settingId }.toSet().size)
        for (control in controls) {
            assertFalse(isSensitiveSettingId(control.settingId), "Control must not be sensitive: ${control.settingId}")
        }

        // Sensitive setting guardrails
        for (blocked in listOf(
            "privacy_lock_enabled",
            "biometric_unlock",
            "settings_ai_api_key",
            "webdav_password",
            "clear_cache_all",
            SETTINGS_ASSISTANT_SETTING_ID,
        )) {
            assertTrue(isSensitiveSettingId(blocked), "Should block sensitive ID: $blocked")
            assertNull(NativeSettingsAssistantRegistry.findControl(blocked))
        }

        // Choice and boolean normalization
        val themeControl = assertNotNull(NativeSettingsAssistantRegistry.findControl("appearance.theme_mode"))
        assertEquals("DARK" to "深色模式", themeControl.valueKind.normalizeValue("深色"))
        assertEquals("LIGHT" to "浅色模式", themeControl.valueKind.normalizeValue("light"))
        assertNull(themeControl.valueKind.normalizeValue("invalid_theme"))

        val bgControl = assertNotNull(NativeSettingsAssistantRegistry.findControl("legacy.049"))
        assertEquals("playback.background_playback_enabled", bgControl.settingId)
        assertEquals("true" to "开启", bgControl.valueKind.normalizeValue("开启"))
        assertEquals("false" to "关闭", bgControl.valueKind.normalizeValue("false"))
    }

    @Test
    fun batchApplyHandlesCoupledTwoFingerSpeedLiquidGlassAndAtomicPrecheck() = runBlocking {
        val store = mutableMapOf(
            "appearance.theme_mode" to "FOLLOW_SYSTEM",
            "appearance.effective_liquid_glass_enabled" to "false",
            "animation.header_blur_enabled" to "true",
            "animation.bottom_bar_blur_enabled" to "true",
            "playback.two_finger_vertical_speed_enabled" to "false",
            "playback.two_finger_horizontal_speed_enabled" to "true",
        )

        // Android 12 (API 31) marks liquid glass unavailable
        val liquidGlassControl = assertNotNull(NativeSettingsAssistantRegistry.findControl("appearance.effective_liquid_glass_enabled"))
        val unavailableOnApi31 = assertNotNull(
            buildAssistantSettingChangeItem(
                control = liquidGlassControl,
                requestedRawValue = "true",
                sdkInt = 31,
                readRawById = { store.getValue(it) },
            )
        )
        assertNotNull(unavailableOnApi31.unavailableReason)

        // Android 13+ (API 33) builds valid coupled liquid glass + two-finger vertical speed batch plan
        val lgItem = assertNotNull(
            buildAssistantSettingChangeItem(
                control = liquidGlassControl,
                requestedRawValue = "true",
                sdkInt = 33,
                readRawById = { store.getValue(it) },
            )
        )
        assertNull(lgItem.unavailableReason)
        assertNotNull(lgItem.coupledHint)
        assertEquals(mapOf("animation.header_blur_enabled" to "true", "animation.bottom_bar_blur_enabled" to "true"), lgItem.coupledRestoreValues)

        val twoFingerVControl = assertNotNull(NativeSettingsAssistantRegistry.findControl("playback.two_finger_vertical_speed_enabled"))
        val twoFingerVItem = assertNotNull(
            buildAssistantSettingChangeItem(
                control = twoFingerVControl,
                requestedRawValue = "true",
                sdkInt = 33,
                readRawById = { store.getValue(it) },
            )
        )
        assertNotNull(twoFingerVItem.coupledHint)

        val batchPlan = AssistantChangePlan(
            planId = "plan-1",
            items = listOf(lgItem, twoFingerVItem),
        )

        // If item #2's coupled setting drifted before apply -> atomic Stale, ZERO writes!
        store["playback.two_finger_horizontal_speed_enabled"] = "false"
        var writeCount = 0
        val staleBeforeApply = applyAssistantChangePlanWithAccessors(
            plan = batchPlan,
            undoPlanId = "undo-1",
            isCurrent = { true },
            readRaw = { store.getValue(it) },
            writeRaw = { k, v ->
                writeCount += 1
                store[k] = v
            },
        )
        assertIs<AssistantBatchApplyResult.Stale>(staleBeforeApply)
        assertEquals(0, writeCount, "Stale batch precheck must abort before any write")

        // Restore pre-state and apply batch with realistic coupled side effects
        store["playback.two_finger_horizontal_speed_enabled"] = "true"
        val applied = assertIs<AssistantBatchApplyResult.Applied>(
            applyAssistantChangePlanWithAccessors(
                plan = batchPlan,
                undoPlanId = "undo-1",
                isCurrent = { true },
                readRaw = { store.getValue(it) },
                writeRaw = { k, v ->
                    store[k] = v
                    if (k == "appearance.effective_liquid_glass_enabled" && v == "true") {
                        store["animation.header_blur_enabled"] = "false"
                        store["animation.bottom_bar_blur_enabled"] = "false"
                    }
                    if (k == "playback.two_finger_vertical_speed_enabled" && v == "true") {
                        store["playback.two_finger_horizontal_speed_enabled"] = "false"
                    }
                },
            )
        )
        assertEquals(2, applied.appliedCount)
        assertEquals("true", store["appearance.effective_liquid_glass_enabled"])
        assertEquals("false", store["animation.header_blur_enabled"])
        assertEquals("false", store["animation.bottom_bar_blur_enabled"])
        assertEquals("true", store["playback.two_finger_vertical_speed_enabled"])
        assertEquals("false", store["playback.two_finger_horizontal_speed_enabled"])

        // Undo restores BOTH primary settings AND all 3 coupled settings
        val undone = assertIs<AssistantBatchApplyResult.Applied>(
            applyAssistantChangePlanWithAccessors(
                plan = applied.undoPlan,
                undoPlanId = "undo-2",
                isCurrent = { true },
                readRaw = { store.getValue(it) },
                writeRaw = { k, v -> store[k] = v },
            )
        )
        assertEquals(2, undone.appliedCount)
        assertEquals("false", store["appearance.effective_liquid_glass_enabled"])
        assertEquals("true", store["animation.header_blur_enabled"])
        assertEquals("true", store["animation.bottom_bar_blur_enabled"])
        assertEquals("false", store["playback.two_finger_vertical_speed_enabled"])
        assertEquals("true", store["playback.two_finger_horizontal_speed_enabled"])
    }

    @Test
    fun multiRoundNativeToolLoopQueriesSettingsProposesBatchChangesWithoutWriting() = runBlocking {
        val snap = validSnapshot()
        val lease = AiTaskLease(1L, AiSceneId.SETTINGS_ASSISTANT, snap)
        val liveState = mapOf(
            "appearance.theme_mode" to "FOLLOW_SYSTEM",
            "appearance.dark_theme_style" to "DEFAULT",
        )
        var round = 0
        var directWrites = 0

        val handlers = NativeSettingsToolHandlers(
            querySettings = { q, _, _ ->
                listOf(
                    NativeSettingsQueryItem(
                        settingId = "appearance.theme_mode",
                        title = "明暗模式",
                        category = "外观与主题",
                        currentValue = "跟随系统",
                        subtitle = "切换明暗主题",
                        writable = true,
                        options = listOf("FOLLOW_SYSTEM(跟随系统)", "LIGHT(浅色模式)", "DARK(深色模式)"),
                    ),
                    NativeSettingsQueryItem(
                        settingId = "appearance.dark_theme_style",
                        title = "深色风格",
                        category = "外观与主题",
                        currentValue = "普通黑",
                        subtitle = "深色背景样式",
                        writable = true,
                        options = listOf("DEFAULT(普通黑)", "AMOLED(AMOLED 纯黑)"),
                    ),
                )
            },
            inspectSettings = { _, _ -> emptyList() },
            listWritableSettings = { emptyList() },
            proposeChange = { id, value, reason ->
                val control = NativeSettingsAssistantRegistry.findControl(id)
                    ?: return@NativeSettingsToolHandlers NativeProposeChangeOutcome.Rejected("NOT_WRITABLE", "unsupported")
                val item = buildAssistantSettingChangeItem(
                    control = control,
                    requestedRawValue = value,
                    reason = reason,
                    sdkInt = 34,
                    readRawById = { liveState.getValue(it) },
                ) ?: return@NativeSettingsToolHandlers NativeProposeChangeOutcome.Rejected("INVALID_VALUE", "invalid")
                NativeProposeChangeOutcome.Proposed(item)
            },
        )

        val response = runSettingsAssistantToolLoop(
            endpoint = snap.endpoint,
            model = "deepseek-flash",
            initialMessages = buildInitialAssistantMessages("帮我切到夜间纯黑模式", emptyList(), emptyList()),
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
                        toolCalls = listOf(
                            AiToolCallRequest("call_1", "settings_query", """{"query":"深色 纯黑"}"""),
                        ),
                        truncated = false,
                        finishReason = "tool_calls",
                    )
                    2 -> AiToolStreamResponse(
                        text = "",
                        toolCalls = listOf(
                            AiToolCallRequest("call_2", "settings_propose_change", """{"setting_id":"appearance.theme_mode","value":"DARK","reason":"开启夜间深色模式"}"""),
                            AiToolCallRequest("call_3", "settings_propose_change", """{"setting_id":"appearance.dark_theme_style","value":"AMOLED","reason":"切换为纯黑背景"}"""),
                            // 恶意注入的未注册写工具应被静默拒绝，不影响合法建议
                            AiToolCallRequest("call_4", "settings_write", """{"setting_id":"privacy_lock","value":"false"}"""),
                        ),
                        truncated = false,
                        finishReason = "tool_calls",
                    )
                    else -> {
                        val finalAnswer = "已为你生成夜间纯黑修改方案，请在下方确认应用。"
                        onText(finalAnswer)
                        AiToolStreamResponse(finalAnswer, emptyList(), truncated = false, finishReason = "stop")
                    }
                }
            },
        )

        assertEquals(3, round)
        assertEquals(0, directWrites)
        assertTrue(response.usedNativeTools)
        assertEquals("已为你生成夜间纯黑修改方案，请在下方确认应用。", response.answer)
        val plan = assertNotNull(response.proposedPlan)
        assertEquals(2, plan.items.size)
        assertEquals("appearance.theme_mode", plan.items[0].settingId)
        assertEquals("DARK", plan.items[0].targetRawValue)
        assertEquals("appearance.dark_theme_style", plan.items[1].settingId)
        assertEquals("AMOLED", plan.items[1].targetRawValue)
        assertEquals(AiCapabilitySupport.SUPPORTED, AiEndpointCapabilityCache.get(snap.endpoint, "deepseek-flash").supportsTools)
    }

    @Test
    fun toolLoopFallsBackGracefullyWhenEndpointRejectsToolsWithHttp400() = runBlocking {
        val endpoint = "https://legacy-proxy.example/v1/chat/completions"
        val model = "legacy-text-only"
        val snap = validSnapshot(endpoint = endpoint)
        val lease = AiTaskLease(2L, AiSceneId.SETTINGS_ASSISTANT, snap)
        val sawToolsFlags = mutableListOf<Boolean>()

        val handlers = NativeSettingsToolHandlers(
            querySettings = { _, _, _ -> emptyList() },
            inspectSettings = { _, _ -> emptyList() },
            listWritableSettings = { emptyList() },
            proposeChange = { _, _, _ -> NativeProposeChangeOutcome.Rejected("NO", "no") },
        )

        val response = runSettingsAssistantToolLoop(
            endpoint = endpoint,
            model = model,
            initialMessages = buildInitialAssistantMessages("怎么关闭后台播放", emptyList(), emptyList()),
            tools = BiliPaiHostAiTools.settingsAssistantTools,
            lease = lease,
            currentSessionProvider = { snap },
            isCurrent = { true },
            handlers = handlers,
            callModel = { body, onText ->
                val hasTools = "tools" in body
                sawToolsFlags += hasTools
                if (hasTools) throw AiHttpError(400)
                val text = "可以在播放设置中关闭后台播放。"
                onText(text)
                AiToolStreamResponse(text, emptyList(), truncated = false, finishReason = "stop")
            },
        )

        assertEquals(listOf(true, false), sawToolsFlags)
        assertFalse(response.usedNativeTools)
        assertEquals("可以在播放设置中关闭后台播放。", response.answer)
        assertEquals(AiCapabilitySupport.UNSUPPORTED, AiEndpointCapabilityCache.get(endpoint, model).supportsTools)
    }

    @Test
    fun toolLoopAbortsImmediatelyWhenSessionBecomesInvalidMidTurn() = runBlocking {
        val snap = validSnapshot()
        val lease = AiTaskLease(3L, AiSceneId.SETTINGS_ASSISTANT, snap)
        var sessionValid = true
        var toolInvoked = false

        val handlers = NativeSettingsToolHandlers(
            querySettings = { _, _, _ ->
                toolInvoked = true
                emptyList()
            },
            inspectSettings = { _, _ -> emptyList() },
            listWritableSettings = { emptyList() },
            proposeChange = { _, _, _ -> NativeProposeChangeOutcome.Rejected("NO", "no") },
        )

        assertFailsWith<CancellationException> {
            runSettingsAssistantToolLoop(
                endpoint = snap.endpoint,
                model = "deepseek-flash",
                initialMessages = buildInitialAssistantMessages("查询设置", emptyList(), emptyList()),
                tools = BiliPaiHostAiTools.settingsAssistantTools,
                lease = lease,
                currentSessionProvider = { snap },
                isCurrent = { sessionValid },
                handlers = handlers,
                callModel = { _, _ ->
                    sessionValid = false // 模拟请求返回前用户切号或停用插件
                    AiToolStreamResponse(
                        text = "",
                        toolCalls = listOf(AiToolCallRequest("call_1", "settings_query", """{"query":"后台"}""")),
                        truncated = false,
                        finishReason = "tool_calls",
                    )
                },
            )
        }
        assertFalse(toolInvoked, "Invalidated session must not execute tool calls")
    }

    @Test
    fun initialMessagesIncludeCustomSystemPromptAndAllowOpenEndedChat() {
        val messages = buildInitialAssistantMessages(
            question = "用通俗的话解释 HTTP/3",
            history = emptyList(),
            entries = emptyList(),
            customSystemPrompt = "始终先给一句话结论，再分条说明。",
        )
        val systemText = messages.first()["content"].toString()
        assertTrue(systemText.contains("不限话题"))
        assertTrue(systemText.contains("始终先给一句话结论，再分条说明。"))
    }
}
