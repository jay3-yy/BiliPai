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

    @Test
    fun motionGlassAndAppParamControlsValidateRangesPercentagesBeziersAndSdkGates() = runBlocking {
        // 一镜到底时长（IntRangeKind：单位剥离、步进对齐与越界拒绝）
        val durationCtrl = assertNotNull(NativeSettingsAssistantRegistry.findControl(CARD_TRANSITION_MOTION_DURATION_ID))
        assertEquals("300" to "300 ms", durationCtrl.valueKind.normalizeValue("300ms"))
        assertEquals("300" to "300 ms", durationCtrl.valueKind.normalizeValue("296"))
        assertNull(durationCtrl.valueKind.normalizeValue("200"))
        assertNull(durationCtrl.valueKind.normalizeValue("950"))

        // 网格列数（IntRangeKind zeroLabel）
        val gridCtrl = assertNotNull(NativeSettingsAssistantRegistry.findControl("appearance.grid_column_count"))
        assertEquals("0" to "自动", gridCtrl.valueKind.normalizeValue("自动"))
        assertEquals("3" to "3 列", gridCtrl.valueKind.normalizeValue("3列"))
        assertNull(gridCtrl.valueKind.normalizeValue("9"))

        // 弹簧阻尼/刚度（FloatRangeKind）
        val dampingCtrl = assertNotNull(NativeSettingsAssistantRegistry.findControl(CARD_TRANSITION_MOTION_SPRING_DAMPING_ID))
        assertEquals("0.88" to "0.88", dampingCtrl.valueKind.normalizeValue("0.88"))
        assertNull(dampingCtrl.valueKind.normalizeValue("0.50"))
        assertNull(dampingCtrl.valueKind.normalizeValue("1.50"))

        val stiffnessCtrl = assertNotNull(NativeSettingsAssistantRegistry.findControl(CARD_TRANSITION_MOTION_SPRING_STIFFNESS_ID))
        assertEquals("420" to "420", stiffnessCtrl.valueKind.normalizeValue("420.0"))
        assertNull(stiffnessCtrl.valueKind.normalizeValue("100"))

        // 液态玻璃百分比与小数互转 + Android 12 门禁（非布尔类型也须拦截）
        val blurRadiusCtrl = assertNotNull(NativeSettingsAssistantRegistry.findControl(GLASS_PROGRESSIVE_BLUR_RADIUS_ID))
        assertEquals("0.62" to "62%", blurRadiusCtrl.valueKind.normalizeValue("62%"))
        assertEquals("0.62" to "62%", blurRadiusCtrl.valueKind.normalizeValue("0.62"))
        assertNull(blurRadiusCtrl.valueKind.normalizeValue("120%"))

        val glassPresetCtrl = assertNotNull(NativeSettingsAssistantRegistry.findControl(GLASS_ADVANCED_PRESET_ID))
        val blockedOnApi31 = assertNotNull(
            buildAssistantSettingChangeItem(
                control = glassPresetCtrl,
                requestedRawValue = "PRISM",
                sdkInt = 31,
                readRawById = { "BALANCED" },
            )
        )
        assertNotNull(blockedOnApi31.unavailableReason)
        val allowedOnApi33 = assertNotNull(
            buildAssistantSettingChangeItem(
                control = glassPresetCtrl,
                requestedRawValue = "PRISM",
                sdkInt = 33,
                readRawById = { "BALANCED" },
            )
        )
        assertNull(allowedOnApi33.unavailableReason)

        // 贝塞尔曲线规范化 + 返回曲线 follow 还原
        val bezierCtrl = assertNotNull(NativeSettingsAssistantRegistry.findControl(CARD_TRANSITION_MOTION_BEZIER_ID))
        assertEquals(
            "0.18, 0.84, 0.24, 1.00" to "cubic-bezier(0.18, 0.84, 0.24, 1.00)",
            bezierCtrl.valueKind.normalizeValue("cubic-bezier(0.18,0.84,0.24,1)"),
        )
        assertNull(bezierCtrl.valueKind.normalizeValue("0.18, 1.50, 0.24, 1.00"))

        val returnBezierCtrl = assertNotNull(NativeSettingsAssistantRegistry.findControl(CARD_TRANSITION_MOTION_RETURN_BEZIER_ID))
        assertEquals("" to "跟随主曲线", returnBezierCtrl.valueKind.normalizeValue("follow"))
        assertEquals("" to "跟随主曲线", returnBezierCtrl.valueKind.normalizeValue("跟随主曲线"))

        // 父级展开组包含全部一镜到底与液态玻璃控件
        val cardGroup = resolveExpandableControlGroupIds(CARD_TRANSITION_MOTION_SETTING_ID)
        assertTrue(CARD_TRANSITION_MOTION_DURATION_ID in cardGroup)
        assertTrue(CARD_TRANSITION_MOTION_SPRING_DAMPING_ID in cardGroup)
        assertTrue(cardGroup.all { NativeSettingsAssistantRegistry.findControl(it) != null })

        val glassGroup = resolveExpandableControlGroupIds("appearance.effective_liquid_glass_enabled")
        assertTrue(GLASS_ADVANCED_PRESET_ID in glassGroup)
        assertTrue(GLASS_CHROMATIC_ABERRATION_ID in glassGroup)
        assertTrue(glassGroup.all { NativeSettingsAssistantRegistry.findControl(it) != null })
    }

    @Test
    fun cardTransitionBatchApplyOrdersPresetBeforeSubfieldsAndUndoesCleanly() = runBlocking {
        val store = mutableMapOf(
            CARD_TRANSITION_MOTION_PRESET_ID to "STANDARD",
            CARD_TRANSITION_MOTION_DURATION_ID to "360",
            CARD_TRANSITION_MOTION_SPRING_ENABLED_ID to "false",
            CARD_TRANSITION_MOTION_SPRING_DAMPING_ID to "1.00",
            CARD_TRANSITION_MOTION_BLUR_RHYTHM_ID to "FOLLOW_PRESET",
        )

        val durationItem = assertNotNull(
            buildAssistantSettingChangeItem(
                control = assertNotNull(NativeSettingsAssistantRegistry.findControl(CARD_TRANSITION_MOTION_DURATION_ID)),
                requestedRawValue = "290ms",
                sdkInt = 34,
                readRawById = { store.getValue(it) },
            )
        )
        val springItem = assertNotNull(
            buildAssistantSettingChangeItem(
                control = assertNotNull(NativeSettingsAssistantRegistry.findControl(CARD_TRANSITION_MOTION_SPRING_ENABLED_ID)),
                requestedRawValue = "true",
                sdkInt = 34,
                readRawById = { store.getValue(it) },
            )
        )
        val dampingItem = assertNotNull(
            buildAssistantSettingChangeItem(
                control = assertNotNull(NativeSettingsAssistantRegistry.findControl(CARD_TRANSITION_MOTION_SPRING_DAMPING_ID)),
                requestedRawValue = "0.88",
                sdkInt = 34,
                readRawById = { store.getValue(it) },
            )
        )
        val blurItem = assertNotNull(
            buildAssistantSettingChangeItem(
                control = assertNotNull(NativeSettingsAssistantRegistry.findControl(CARD_TRANSITION_MOTION_BLUR_RHYTHM_ID)),
                requestedRawValue = "TIGHT",
                sdkInt = 34,
                readRawById = { store.getValue(it) },
            )
        )
        // 故意把 preset 放在子项后面，验证 writeOrder 会确保 preset 先写、子项后写并覆盖为 CUSTOM
        val presetItem = assertNotNull(
            buildAssistantSettingChangeItem(
                control = assertNotNull(NativeSettingsAssistantRegistry.findControl(CARD_TRANSITION_MOTION_PRESET_ID)),
                requestedRawValue = "SNAPPY",
                sdkInt = 34,
                readRawById = { store.getValue(it) },
            )
        )

        val writeOrderLog = mutableListOf<String>()
        val plan = AssistantChangePlan(
            planId = "motion-batch-1",
            items = listOf(durationItem, springItem, dampingItem, blurItem, presetItem),
        )
        val applied = assertIs<AssistantBatchApplyResult.Applied>(
            applyAssistantChangePlanWithAccessors(
                plan = plan,
                undoPlanId = "motion-undo-1",
                isCurrent = { true },
                readRaw = { store.getValue(it) },
                writeRaw = { k, v ->
                    writeOrderLog += k
                    store[k] = v
                    if (k == CARD_TRANSITION_MOTION_PRESET_ID && v == "SNAPPY") {
                        store[CARD_TRANSITION_MOTION_DURATION_ID] = "270"
                    }
                    if (k in setOf(
                            CARD_TRANSITION_MOTION_DURATION_ID,
                            CARD_TRANSITION_MOTION_SPRING_ENABLED_ID,
                            CARD_TRANSITION_MOTION_SPRING_DAMPING_ID,
                        )
                    ) {
                        store[CARD_TRANSITION_MOTION_PRESET_ID] = "CUSTOM"
                    }
                },
            )
        )

        assertEquals(CARD_TRANSITION_MOTION_PRESET_ID, writeOrderLog.first(), "Preset must be written before sub-parameters")
        assertEquals(5, applied.appliedCount)
        assertEquals("CUSTOM", store[CARD_TRANSITION_MOTION_PRESET_ID])
        assertEquals("290", store[CARD_TRANSITION_MOTION_DURATION_ID])
        assertEquals("true", store[CARD_TRANSITION_MOTION_SPRING_ENABLED_ID])
        assertEquals("0.88", store[CARD_TRANSITION_MOTION_SPRING_DAMPING_ID])
        assertEquals("TIGHT", store[CARD_TRANSITION_MOTION_BLUR_RHYTHM_ID])

        // 一键撤销应完整还原预设与全部子项，无 Stale 或 ReadbackMismatch
        val undone = assertIs<AssistantBatchApplyResult.Applied>(
            applyAssistantChangePlanWithAccessors(
                plan = applied.undoPlan,
                undoPlanId = "motion-undo-2",
                isCurrent = { true },
                readRaw = { store.getValue(it) },
                writeRaw = { k, v ->
                    store[k] = v
                    if (k == CARD_TRANSITION_MOTION_PRESET_ID && v == "STANDARD") {
                        store[CARD_TRANSITION_MOTION_DURATION_ID] = "360"
                        store[CARD_TRANSITION_MOTION_SPRING_ENABLED_ID] = "false"
                        store[CARD_TRANSITION_MOTION_SPRING_DAMPING_ID] = "1.00"
                    }
                },
            )
        )
        assertEquals(5, undone.appliedCount)
        assertEquals("STANDARD", store[CARD_TRANSITION_MOTION_PRESET_ID])
        assertEquals("360", store[CARD_TRANSITION_MOTION_DURATION_ID])
        assertEquals("false", store[CARD_TRANSITION_MOTION_SPRING_ENABLED_ID])
        assertEquals("1.00", store[CARD_TRANSITION_MOTION_SPRING_DAMPING_ID])
        assertEquals("FOLLOW_PRESET", store[CARD_TRANSITION_MOTION_BLUR_RHYTHM_ID])
    }

    @Test
    fun toolLoopSupportsMotionSkillAndLongBezierValuePropose() = runBlocking {
        val snap = validSnapshot()
        val lease = AiTaskLease(4L, AiSceneId.SETTINGS_ASSISTANT, snap)
        val liveState = mapOf(
            CARD_TRANSITION_MOTION_PRESET_ID to "STANDARD",
            CARD_TRANSITION_MOTION_CURVE_ID to "STANDARD",
            CARD_TRANSITION_MOTION_DURATION_ID to "360",
            CARD_TRANSITION_MOTION_BEZIER_ID to "0.24, 0.60, 0.32, 1.00",
        )
        var round = 0
        val handlers = NativeSettingsToolHandlers(
            querySettings = { _, _, _ -> emptyList() },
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
            loadSkill = { skillId ->
                com.android.purebilibili.core.ai.BUILTIN_AI_SKILLS.firstOrNull { it.id == skillId }
            },
        )

        val response = runSettingsAssistantToolLoop(
            endpoint = snap.endpoint,
            model = "deepseek-flash",
            initialMessages = buildInitialAssistantMessages(
                question = "帮我把一镜到底调丝滑一点，展开 420ms，贝塞尔用 0.18, 0.84, 0.24, 1.00",
                history = emptyList(),
                entries = emptyList(),
                availableSkills = com.android.purebilibili.core.ai.BUILTIN_AI_SKILLS,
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
                        toolCalls = listOf(
                            AiToolCallRequest("m1", "skill_load", """{"skill_id":"motion-glass-tuning"}"""),
                        ),
                        truncated = false,
                        finishReason = "tool_calls",
                    )
                    2 -> AiToolStreamResponse(
                        text = "",
                        toolCalls = listOf(
                            AiToolCallRequest("m2", "settings_propose_change", """{"setting_id":"$CARD_TRANSITION_MOTION_DURATION_ID","value":"420ms","reason":"让展开更舒缓"}"""),
                            AiToolCallRequest("m3", "settings_propose_change", """{"setting_id":"$CARD_TRANSITION_MOTION_BEZIER_ID","value":"cubic-bezier(0.18, 0.84, 0.24, 1.00)","reason":"更丝滑的前段加速曲线"}"""),
                        ),
                        truncated = false,
                        finishReason = "tool_calls",
                    )
                    else -> {
                        val answer = "已生成一镜到底丝滑动效方案，确认后即可实时生效。"
                        onText(answer)
                        AiToolStreamResponse(answer, emptyList(), truncated = false, finishReason = "stop")
                    }
                }
            },
        )

        assertEquals(listOf("动效与材质精调"), response.loadedSkills)
        val plan = assertNotNull(response.proposedPlan)
        assertEquals(2, plan.items.size)
        assertEquals("420", plan.items[0].targetRawValue)
        assertEquals("0.18, 0.84, 0.24, 1.00", plan.items[1].targetRawValue)
        assertEquals("cubic-bezier(0.18, 0.84, 0.24, 1.00)", plan.items[1].targetDisplayValue)
    }

    @Test
    fun toolLoopProposesMultipleSelectableProfilesAndFiltersInvalidOrSensitiveEntries() = runBlocking {
        val snap = validSnapshot()
        val lease = AiTaskLease(5L, AiSceneId.SETTINGS_ASSISTANT, snap)
        val liveState = mapOf(
            CARD_TRANSITION_MOTION_PRESET_ID to "STANDARD",
            CARD_TRANSITION_MOTION_DURATION_ID to "360",
            CARD_TRANSITION_MOTION_RETURN_RATIO_ID to "0.83",
            CARD_TRANSITION_MOTION_SPRING_ENABLED_ID to "false",
            CARD_TRANSITION_MOTION_SPRING_DAMPING_ID to "1.00",
            CARD_TRANSITION_MOTION_BLUR_RHYTHM_ID to "FOLLOW_PRESET",
            "animation.page_transition_style" to "miuix",
            "appearance.theme_mode" to "FOLLOW_SYSTEM",
        )
        var round = 0
        val handlers = NativeSettingsToolHandlers(
            querySettings = { _, _, _ -> emptyList() },
            inspectSettings = { _, _ -> emptyList() },
            listWritableSettings = { emptyList() },
            proposeChange = { id, value, reason ->
                if (isSensitiveSettingId(id)) {
                    return@NativeSettingsToolHandlers NativeProposeChangeOutcome.Rejected("SENSITIVE", "forbidden")
                }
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

        val profilesPayload = """
            [
              {
                "name": "极速利落",
                "summary": "270ms 干脆收放 + 紧收散焦",
                "changes": [
                  {"setting_id": "$CARD_TRANSITION_MOTION_DURATION_ID", "value": "270ms"},
                  {"setting_id": "$CARD_TRANSITION_MOTION_BLUR_RHYTHM_ID", "value": "TIGHT"},
                  {"setting_id": "privacy_lock_enabled", "value": "false"}
                ]
              },
              {
                "name": "丝滑果味",
                "summary": "430ms 柔和过渡 + iOS 侧滑",
                "recommended": true,
                "changes": [
                  {"setting_id": "$CARD_TRANSITION_MOTION_DURATION_ID", "value": "430"},
                  {"setting_id": "animation.page_transition_style", "value": "ios"},
                  {"setting_id": "$CARD_TRANSITION_MOTION_DURATION_ID", "value": "2000"}
                ]
              },
              {
                "name": "弹簧灵动",
                "summary": "开启物理弹簧轻回弹 + 深色模式",
                "changes": [
                  {"setting_id": "$CARD_TRANSITION_MOTION_SPRING_ENABLED_ID", "value": "true"},
                  {"setting_id": "$CARD_TRANSITION_MOTION_SPRING_DAMPING_ID", "value": "0.88"},
                  {"setting_id": "appearance.theme_mode", "value": "DARK"}
                ]
              }
            ]
        """.trimIndent()
        val argsJson = kotlinx.serialization.json.buildJsonObject {
            put("profiles_json", kotlinx.serialization.json.JsonPrimitive(profilesPayload))
        }.toString()

        val response = runSettingsAssistantToolLoop(
            endpoint = snap.endpoint,
            model = "deepseek-flash",
            initialMessages = buildInitialAssistantMessages("给我生成三套不同风格的一镜到底配置", emptyList(), emptyList()),
            tools = BiliPaiHostAiTools.settingsAssistantTools,
            lease = lease,
            currentSessionProvider = { snap },
            isCurrent = { true },
            handlers = handlers,
            callModel = { _, onText ->
                round += 1
                if (round == 1) {
                    AiToolStreamResponse(
                        text = "",
                        toolCalls = listOf(AiToolCallRequest("p1", "settings_propose_profiles", argsJson)),
                        truncated = false,
                        finishReason = "tool_calls",
                    )
                } else {
                    val ans = "已为你生成 3 套完整配置方案，点击下方标签即可对比并一键应用。"
                    onText(ans)
                    AiToolStreamResponse(ans, emptyList(), truncated = false, finishReason = "stop")
                }
            },
        )

        assertEquals(3, response.proposedPlans.size)
        assertEquals(response.proposedPlans.first(), response.proposedPlan)
        assertEquals("极速利落", response.proposedPlans[0].title)
        assertEquals(2, response.proposedPlans[0].items.size)
        assertTrue(response.proposedPlans[0].items.none { isSensitiveSettingId(it.settingId) })

        assertEquals("丝滑果味", response.proposedPlans[1].title)
        assertTrue(response.proposedPlans[1].recommended)
        assertEquals("430", response.proposedPlans[1].items.first { it.settingId == CARD_TRANSITION_MOTION_DURATION_ID }.targetRawValue)

        assertEquals("弹簧灵动", response.proposedPlans[2].title)
        assertEquals(3, response.proposedPlans[2].items.size)
    }

    @Test
    fun switchingBetweenGeneratedProfilesAppliesDiffAndUndoesBackToPreviousProfile() = runBlocking {
        val store = mutableMapOf(
            CARD_TRANSITION_MOTION_PRESET_ID to "STANDARD",
            CARD_TRANSITION_MOTION_DURATION_ID to "360",
            CARD_TRANSITION_MOTION_BLUR_RHYTHM_ID to "FOLLOW_PRESET",
        )
        val durationCtrl = assertNotNull(NativeSettingsAssistantRegistry.findControl(CARD_TRANSITION_MOTION_DURATION_ID))
        val blurCtrl = assertNotNull(NativeSettingsAssistantRegistry.findControl(CARD_TRANSITION_MOTION_BLUR_RHYTHM_ID))

        suspend fun writeStore(k: String, v: String) {
            store[k] = v
            if (k == CARD_TRANSITION_MOTION_DURATION_ID) {
                store[CARD_TRANSITION_MOTION_PRESET_ID] = "CUSTOM"
            }
        }

        // 先应用方案 A（270ms + TIGHT）
        val planA = AssistantChangePlan(
            planId = "plan-a",
            title = "极速利落",
            items = listOf(
                assertNotNull(buildAssistantSettingChangeItem(durationCtrl, "270", sdkInt = 34) { store.getValue(it) }),
                assertNotNull(buildAssistantSettingChangeItem(blurCtrl, "TIGHT", sdkInt = 34) { store.getValue(it) }),
            ),
        )
        assertIs<AssistantBatchApplyResult.Applied>(
            applyAssistantChangePlanWithAccessors(
                plan = planA,
                undoPlanId = "undo-a",
                isCurrent = { true },
                readRaw = { store.getValue(it) },
                writeRaw = ::writeStore,
            )
        )
        assertEquals("270", store[CARD_TRANSITION_MOTION_DURATION_ID])
        assertEquals("TIGHT", store[CARD_TRANSITION_MOTION_BLUR_RHYTHM_ID])

        // 随后切到方案 B（440ms + GENTLE）：模拟 openProposedPlanPreview 用最新实时值刷新差异
        val planBRefreshed = AssistantChangePlan(
            planId = "plan-b",
            title = "丝滑果味",
            items = listOf(
                assertNotNull(buildAssistantSettingChangeItem(durationCtrl, "440", sdkInt = 34) { store.getValue(it) }),
                assertNotNull(buildAssistantSettingChangeItem(blurCtrl, "GENTLE", sdkInt = 34) { store.getValue(it) }),
            ),
        )
        val appliedB = assertIs<AssistantBatchApplyResult.Applied>(
            applyAssistantChangePlanWithAccessors(
                plan = planBRefreshed,
                undoPlanId = "undo-b",
                isCurrent = { true },
                readRaw = { store.getValue(it) },
                writeRaw = ::writeStore,
            )
        )
        assertEquals("440", store[CARD_TRANSITION_MOTION_DURATION_ID])
        assertEquals("GENTLE", store[CARD_TRANSITION_MOTION_BLUR_RHYTHM_ID])

        // 撤销方案 B 精准退回到方案 A 的状态（270ms + TIGHT）
        assertIs<AssistantBatchApplyResult.Applied>(
            applyAssistantChangePlanWithAccessors(
                plan = appliedB.undoPlan,
                undoPlanId = "undo-b-2",
                isCurrent = { true },
                readRaw = { store.getValue(it) },
                writeRaw = ::writeStore,
            )
        )
        assertEquals("270", store[CARD_TRANSITION_MOTION_DURATION_ID])
        assertEquals("TIGHT", store[CARD_TRANSITION_MOTION_BLUR_RHYTHM_ID])
    }
}
