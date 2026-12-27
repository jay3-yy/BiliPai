package com.android.purebilibili.feature.settings

import com.android.purebilibili.core.ai.AiConfirmationConsumeFailure
import com.android.purebilibili.core.ai.AiConfirmationExecutionResult
import com.android.purebilibili.core.ai.AiConfirmationRegistry
import com.android.purebilibili.core.ai.AiModelProvider
import com.android.purebilibili.core.ai.AiSceneId
import com.android.purebilibili.core.ai.AiTaskLease
import com.android.purebilibili.core.ai.AiTaskSessionSnapshot
import com.android.purebilibili.core.ai.AiToolCallRequest
import com.android.purebilibili.core.ai.AiToolDataScope
import com.android.purebilibili.core.ai.AiToolDenialReason
import com.android.purebilibili.core.ai.AiToolEntrySurface
import com.android.purebilibili.core.ai.AiToolGateDecision
import com.android.purebilibili.core.ai.AiToolGateRequest
import com.android.purebilibili.core.ai.AiToolStreamResponse
import com.android.purebilibili.core.ai.evaluateAiToolAuthorization
import com.android.purebilibili.core.store.AccountSessionIdentity
import com.android.purebilibili.data.model.response.FavFolder
import com.android.purebilibili.data.model.response.FavoriteData
import com.android.purebilibili.data.model.response.FollowingUser
import com.android.purebilibili.data.model.response.HistoryData
import com.android.purebilibili.data.model.response.HistoryPage
import com.android.purebilibili.data.model.response.OfficialVerify
import com.android.purebilibili.data.model.response.Owner
import com.android.purebilibili.data.model.response.RelationTagItem
import com.android.purebilibili.data.model.response.Upper
import com.android.purebilibili.data.model.response.VideoItem
import java.time.ZoneOffset
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AssistantPersonalContextPolicyTest {

    @Test
    fun accessGuardRespectsPrivacyLockAndLoginState() {
        assertEquals(
            PersonalContextAccessStatus.PRIVACY_LOCKED,
            evaluatePersonalContextAccess(isLoggedIn = true, privacyLocked = true),
        )
        assertEquals(
            PersonalContextAccessStatus.PRIVACY_LOCKED,
            evaluatePersonalContextAccess(isLoggedIn = false, privacyLocked = true),
        )
        assertEquals(
            PersonalContextAccessStatus.NOT_LOGGED_IN,
            evaluatePersonalContextAccess(isLoggedIn = false, privacyLocked = false),
        )
        assertEquals(
            PersonalContextAccessStatus.ALLOWED,
            evaluatePersonalContextAccess(isLoggedIn = true, privacyLocked = false),
        )
    }

    @Test
    fun endpointNoticeDistinguishesLocalLoopbackFromRemoteProvider() {
        val local = resolvePersonalContextEndpointNotice("http://127.0.0.1:11434/v1/chat/completions")
        assertTrue(local.isLocal)
        assertTrue(local.summary.contains("本机"))

        val remote = resolvePersonalContextEndpointNotice("https://api.deepseek.com/chat/completions")
        assertFalse(remote.isLocal)
        assertEquals("api.deepseek.com", remote.hostLabel)
        assertTrue(remote.summary.contains("api.deepseek.com"))
    }

    @Test
    fun watchHistorySummaryHidesRawTitlesAndSampleAllowsPerItemExclusion() {
        val nowMs = 1_750_000_000_000L
        val nowSec = nowMs / 1000L
        val items = listOf(
            HistoryData(
                title = "私密敏感测试视频A",
                author_name = "创作者甲",
                duration = 1200,
                progress = 600,
                view_at = nowSec - 3600,
                history = HistoryPage(oid = 101L, business = "archive"),
            ),
            HistoryData(
                title = "Rust 异步运行时深度解析",
                author_name = "创作者甲",
                duration = 900,
                progress = -1,
                view_at = nowSec - 7200,
                history = HistoryPage(oid = 102L, business = "archive"),
            ),
        )

        val summaryOnly = buildWatchHistoryPersonalContext(
            items = items,
            window = PersonalContextHistoryWindow.LAST_7_DAYS,
            granularity = PersonalContextGranularity.SUMMARY_ONLY,
            accountDisplayLabel = "小号历史",
            accountPurposeLabel = "观看历史用途账号（小号历史）",
            dataAccountScope = "watch_history_mid_2002_gen_3",
            accountGeneration = 3L,
            nowMs = nowMs,
            zoneId = ZoneOffset.UTC,
        )

        val summaryRendered = renderPersonalContextForModel(summaryOnly)
        assertTrue(summaryRendered.contains("观看历史用途账号"))
        assertTrue(summaryRendered.contains("未看完的长视频") || summaryRendered.contains("尚未看完的长视频"))
        assertFalse(summaryRendered.contains("私密敏感测试视频A"))
        assertFalse(summaryRendered.contains("Rust 异步运行时深度解析"))

        // Switch to scoped sample and uncheck the sensitive item
        val sensitiveId = summaryOnly.sampleItems.first { it.title.contains("私密敏感") }.id
        val scoped = summaryOnly
            .withGranularity(PersonalContextGranularity.SCOPED_SAMPLE)
            .toggleSampleItem(sensitiveId)

        assertEquals(1, scoped.includedSampleCount)
        val scopedRendered = renderPersonalContextForModel(scoped)
        assertFalse(scopedRendered.contains("私密敏感测试视频A"))
        assertTrue(scopedRendered.contains("Rust 异步运行时深度解析"))

        // Unchecking all items falls back cleanly to summary-only note
        val noneIncluded = scoped.setAllSampleItemsIncluded(false)
        val noneRendered = renderPersonalContextForModel(noneIncluded)
        assertFalse(noneRendered.contains("Rust 异步运行时深度解析"))
        assertTrue(noneRendered.contains("已手动取消全部明细样本"))
    }

    @Test
    fun favoriteContextHardExcludesPrivateFoldersAndInvalidItems() {
        val publicFolder = FavFolder(id = 1L, title = "技术学习", media_count = 12, attr = 0)
        val privateFolderA = FavFolder(id = 2L, title = "绝密私藏", media_count = 99, attr = 1)
        val privateFolderB = FavFolder(id = 3L, title = "私密二号", media_count = 15, attr = 23)

        // Overview excludes private folders completely
        val overview = buildFavoritePersonalContext(
            allFolders = listOf(publicFolder, privateFolderA, privateFolderB),
            selectedFolder = privateFolderA, // even if mistakenly passed, must be ignored!
            selectedFolderItems = listOf(FavoriteData(id = 999L, title = "不该泄露的私密视频")),
            granularity = PersonalContextGranularity.SCOPED_SAMPLE,
            accountDisplayLabel = "主号",
            dataAccountScope = "favorites_mid_1001_gen_1",
            accountGeneration = 1L,
        )
        assertEquals(2, overview.excludedPrivateCount)
        val overviewText = renderPersonalContextForModel(overview)
        assertTrue(overviewText.contains("技术学习"))
        assertFalse(overviewText.contains("绝密私藏"))
        assertFalse(overviewText.contains("私密二号"))
        assertFalse(overviewText.contains("不该泄露的私密视频"))

        // Public folder detail excludes invalid/deleted videos from samples while counting them
        val detail = buildFavoritePersonalContext(
            allFolders = listOf(publicFolder, privateFolderA),
            selectedFolder = publicFolder,
            selectedFolderItems = listOf(
                FavoriteData(id = 11L, title = "Kotlin 协程实战", duration = 700, upper = Upper(name = "UP甲")),
                FavoriteData(id = 12L, title = "已失效视频", attr = 9),
            ),
            granularity = PersonalContextGranularity.SCOPED_SAMPLE,
            accountDisplayLabel = "主号",
            dataAccountScope = "favorites_mid_1001_gen_1",
            accountGeneration = 1L,
        )
        val detailText = renderPersonalContextForModel(detail)
        assertTrue(detailText.contains("Kotlin 协程实战"))
        assertTrue(detailText.contains("失效"))
        assertEquals(1, detail.sampleItems.size)
    }

    @Test
    fun followingsAndLikesAggregatorsAndSecretRedactionWork() {
        val followCtx = buildFollowingPersonalContext(
            tags = listOf(RelationTagItem(tagid = 1, name = "科技数码", count = 18)),
            recentFollowings = listOf(
                FollowingUser(
                    mid = 10L,
                    uname = "测试UP",
                    sign = "SESSDATA=leaked_secret_token_value",
                    officialVerify = OfficialVerify(type = 0, desc = "知名UP主"),
                ),
                FollowingUser(
                    mid = 11L,
                    uname = "正常UP",
                    sign = "每周分享摄影技巧",
                    officialVerify = OfficialVerify(type = -1),
                ),
            ),
            totalFollowingCount = 42,
            granularity = PersonalContextGranularity.SCOPED_SAMPLE,
            accountDisplayLabel = "主号",
            dataAccountScope = "followings_mid_1001_gen_1",
            accountGeneration = 1L,
        )
        val followText = renderPersonalContextForModel(followCtx)
        assertTrue(followText.contains("科技数码(tag_id=1, 18人)"))
        assertTrue(followText.contains("正常UP"))
        assertTrue(followText.contains("mid=11"))
        assertFalse(followText.contains("leaked_secret_token_value"))

        val followSummaryOnly = buildFollowingPersonalContext(
            tags = listOf(RelationTagItem(tagid = 1, name = "科技数码", count = 18)),
            recentFollowings = listOf(FollowingUser(mid = 11L, uname = "正常UP")),
            totalFollowingCount = 42,
            granularity = PersonalContextGranularity.SUMMARY_ONLY,
            accountDisplayLabel = "主号",
            dataAccountScope = "followings_mid_1001_gen_1",
            accountGeneration = 1L,
        )
        val followSummaryText = renderPersonalContextForModel(followSummaryOnly)
        assertTrue(followSummaryText.contains("科技数码(18人)"))
        assertFalse(followSummaryText.contains("tag_id="))
        assertFalse(followSummaryText.contains("mid=11"))

        val likesCtx = buildLikedVideosPersonalContext(
            items = listOf(
                VideoItem(id = 1L, title = "胶片摄影入门", tname = "数码", duration = 420, owner = Owner(name = "作者A")),
                VideoItem(id = 2L, title = "镜头评测", tname = "数码", duration = 800, owner = Owner(name = "作者A")),
            ),
            totalLikedCount = 120,
            granularity = PersonalContextGranularity.SUMMARY_ONLY,
            accountDisplayLabel = "主号",
            dataAccountScope = "liked_mid_1001_gen_1",
            accountGeneration = 1L,
        )
        val likesText = renderPersonalContextForModel(likesCtx)
        assertTrue(likesText.contains("数码 2条"))
        assertFalse(likesText.contains("胶片摄影入门"))
    }

    @Test
    fun personalContextOnlyEntersCurrentTurnMessageAndNeverLeaksIntoHistory() {
        val prevTurn = AssistantTurn(
            id = 1L,
            question = "分析一下我最近的观看历史",
            answer = "你最近主要关注技术与纪录片。",
            status = AssistantStatus.COMPLETE,
            attachedPersonalContextLabel = "已附带：观看历史（近 7 天） · 统计摘要",
        )
        val persisted = prevTurn.toPersistedTurn()
        assertEquals(prevTurn.attachedPersonalContextLabel, persisted.attachedPersonalContextLabel)
        assertEquals(prevTurn.attachedPersonalContextLabel, persisted.toLiveTurn().attachedPersonalContextLabel)

        // Next turn without personal context must not carry any personal snapshot block
        val nextMessages = buildInitialAssistantMessages(
            question = "AV1 和 HEVC 有什么区别？",
            history = listOf(prevTurn),
            entries = emptyList(),
            personalContextBlock = "",
        )
        val allMessageText = nextMessages.joinToString("\n") { it["content"]?.jsonPrimitive?.content.orEmpty() }
        assertFalse(allMessageText.contains("用户主动附带的 BiliPai 个人数据快照"))

        // Current turn with personal context attaches it to the final user message only
        val withPersonal = buildInitialAssistantMessages(
            question = "帮我看看收藏夹",
            history = listOf(prevTurn),
            entries = emptyList(),
            personalContextBlock = "[用户主动附带的 BiliPai 个人数据快照]\n数据类型：公开收藏夹",
        )
        val lastUserText = withPersonal.last()["content"]?.jsonPrimitive?.content.orEmpty()
        assertTrue(lastUserText.contains("公开收藏夹"))
    }

    @Test
    fun toolLoopDeniesNonPublicToolsWhenPrivacyLocked() = runBlocking {
        val snap = AiTaskSessionSnapshot(
            sessionRestored = true,
            accountIdentity = AccountSessionIdentity(mid = 1001L, generation = 1L),
            dataAccountScope = "settings_local",
            configRevision = 1L,
            endpoint = AiModelProvider.DEEPSEEK.endpoint,
            pluginEnabled = true,
            pluginEnableGeneration = 1L,
            consentGranted = true,
            consentVersion = 1L,
            keyClearEpoch = 0L,
        )
        val lease = AiTaskLease(taskId = 77L, scene = AiSceneId.SETTINGS_ASSISTANT, snapshot = snap)
        var round = 0
        var handlerInvoked = false
        var secondRoundSawPrivacyLockedError = false

        val response = runSettingsAssistantToolLoop(
            endpoint = AiModelProvider.DEEPSEEK.endpoint,
            model = AiModelProvider.DEEPSEEK.defaultModel,
            initialMessages = buildInitialAssistantMessages("查设置", emptyList(), emptyList()),
            tools = BiliPaiHostAiTools.settingsAssistantTools,
            lease = lease,
            currentSessionProvider = { snap },
            isCurrent = { true },
            privacyLocked = true,
            handlers = NativeSettingsToolHandlers(
                querySettings = { _, _, _ ->
                    handlerInvoked = true
                    emptyList()
                },
                inspectSettings = { _, _ -> emptyList() },
                listWritableSettings = { emptyList() },
                proposeChange = { _, _, _ -> NativeProposeChangeOutcome.Rejected("NO", "no") },
            ),
            callModel = { body, onText ->
                round += 1
                if (round == 1) {
                    AiToolStreamResponse(
                        text = "",
                        toolCalls = listOf(
                            AiToolCallRequest(
                                callId = "call_priv_1",
                                adapterName = SETTINGS_QUERY_TOOL_ADAPTER_NAME,
                                rawArgumentsJson = """{"query":"后台播放"}""",
                            )
                        ),
                        truncated = false,
                        finishReason = "tool_calls",
                    )
                } else {
                    secondRoundSawPrivacyLockedError = body.toString().contains("PRIVACY_LOCKED")
                    onText("隐私锁已开启，暂无法读取本机状态。")
                    AiToolStreamResponse(
                        text = "隐私锁已开启，暂无法读取本机状态。",
                        toolCalls = emptyList(),
                        truncated = false,
                        finishReason = "stop",
                    )
                }
            },
        )

        assertFalse(handlerInvoked, "Privacy lock must block APP_LOCAL_STATE tool execution")
        assertTrue(secondRoundSawPrivacyLockedError, "Model should receive PRIVACY_LOCKED denial")
        assertTrue(response.answer.contains("隐私锁"))
    }

    @Test
    fun personalContextRequestToolIsStrictlyScopedToInAppAssistantAndEmitsPendingAuthCard() = runBlocking {
        assertEquals(
            AiToolDataScope.ACCOUNT_PRIVATE_DATA,
            BiliPaiHostAiTools.personalRequestContextDescriptor.dataScope,
        )
        val snap = AiTaskSessionSnapshot(
            sessionRestored = true,
            accountIdentity = AccountSessionIdentity(mid = 1001L, generation = 5L),
            dataAccountScope = "settings_local",
            configRevision = 1L,
            endpoint = AiModelProvider.DEEPSEEK.endpoint,
            pluginEnabled = true,
            pluginEnableGeneration = 1L,
            consentGranted = true,
            consentVersion = 1L,
            keyClearEpoch = 0L,
        )
        val lease = AiTaskLease(taskId = 88L, scene = AiSceneId.SETTINGS_ASSISTANT, snapshot = snap)

        // External surfaces and video companion must be denied by host gate
        for (forbiddenSurface in listOf(
            AiToolEntrySurface.ANDROID_APP_FUNCTIONS,
            AiToolEntrySurface.LOCAL_MCP_PILOT,
            AiToolEntrySurface.IN_APP_VIDEO_COMPANION,
        )) {
            val decision = evaluateAiToolAuthorization(
                registry = BiliPaiHostAiTools.registry,
                request = AiToolGateRequest(
                    toolInternalId = PERSONAL_REQUEST_CONTEXT_TOOL_INTERNAL_ID,
                    surface = forbiddenSurface,
                    callerAuthorized = true,
                    privacyLocked = false,
                    stepsUsedInTask = 0,
                    lease = lease,
                    currentSession = snap,
                ),
            )
            assertIs<AiToolGateDecision.Denied>(decision)
        }

        // In-app assistant with privacyLocked=true must deny with PRIVACY_LOCKED
        val lockedDecision = evaluateAiToolAuthorization(
            registry = BiliPaiHostAiTools.registry,
            request = AiToolGateRequest(
                toolInternalId = PERSONAL_REQUEST_CONTEXT_TOOL_INTERNAL_ID,
                surface = AiToolEntrySurface.IN_APP_SETTINGS_ASSISTANT,
                callerAuthorized = true,
                privacyLocked = true,
                stepsUsedInTask = 0,
                lease = lease,
                currentSession = snap,
            ),
        )
        val deniedLocked = assertIs<AiToolGateDecision.Denied>(lockedDecision)
        assertEquals(AiToolDenialReason.PRIVACY_LOCKED, deniedLocked.reason)

        // Tool loop emits pending request without reading any personal data
        var round = 0
        var sawAwaitingStatus = false
        val response = runSettingsAssistantToolLoop(
            endpoint = AiModelProvider.DEEPSEEK.endpoint,
            model = AiModelProvider.DEEPSEEK.defaultModel,
            initialMessages = buildInitialAssistantMessages("分析我近7天都在看啥", emptyList(), emptyList()),
            tools = BiliPaiHostAiTools.settingsAssistantTools,
            lease = lease,
            currentSessionProvider = { snap },
            isCurrent = { true },
            privacyLocked = false,
            handlers = NativeSettingsToolHandlers(
                querySettings = { _, _, _ -> emptyList() },
                inspectSettings = { _, _ -> emptyList() },
                listWritableSettings = { emptyList() },
                proposeChange = { _, _, _ -> NativeProposeChangeOutcome.Rejected("NO", "no") },
            ),
            callModel = { body, onText ->
                round += 1
                if (round == 1) {
                    AiToolStreamResponse(
                        text = "",
                        toolCalls = listOf(
                            AiToolCallRequest(
                                callId = "call_personal_1",
                                adapterName = PERSONAL_REQUEST_CONTEXT_TOOL_ADAPTER_NAME,
                                rawArgumentsJson = """{"source":"watch_history","window":"7d","reason":"分析近7天观影偏好"}""",
                            )
                        ),
                        truncated = false,
                        finishReason = "tool_calls",
                    )
                } else {
                    sawAwaitingStatus = body.toString().contains("AWAITING_USER_AUTHORIZATION")
                    onText("请在下方卡片确认本次读取范围与粒度。")
                    AiToolStreamResponse(
                        text = "请在下方卡片确认本次读取范围与粒度。",
                        toolCalls = emptyList(),
                        truncated = false,
                        finishReason = "stop",
                    )
                }
            },
        )
        assertTrue(sawAwaitingStatus)
        val pending = assertNotNull(response.pendingPersonalContextRequest)
        assertEquals(PersonalContextSource.WATCH_HISTORY, pending.source)
        assertEquals(PersonalContextHistoryWindow.LAST_7_DAYS, pending.historyWindow)
        assertEquals("分析近7天观影偏好", pending.reason)
    }

    @Test
    fun oneTimeConfirmationBlocksReplayStalePurposeAndAccountSwitch() = runBlocking {
        var nowMs = 10_000L
        val registry = AiConfirmationRegistry(clockMs = { nowMs })
        val initialState = mapOf(
            "privacyLocked" to "false",
            "accountMid" to "1001",
            "watchHistoryPurposeMid" to "2002",
        )
        val token = registry.issue(
            surface = AiToolEntrySurface.IN_APP_SETTINGS_ASSISTANT,
            toolInternalId = PERSONAL_REQUEST_CONTEXT_TOOL_INTERNAL_ID,
            normalizedArgsJson = "WATCH_HISTORY:LAST_30_DAYS:all",
            targetId = "req-1",
            expectedStateSnapshot = initialState,
            accountGeneration = 4L,
            ttlMs = 60_000L,
        )

        // State stale (purpose account changed) rejects without executing
        var executedCount = 0
        val staleResult = registry.consumeAndExecute(
            confirmationId = token.confirmationId,
            surface = AiToolEntrySurface.IN_APP_SETTINGS_ASSISTANT,
            toolInternalId = PERSONAL_REQUEST_CONTEXT_TOOL_INTERNAL_ID,
            targetId = "req-1",
            currentAccountGeneration = 4L,
            readCurrentStateSnapshot = { initialState + ("watchHistoryPurposeMid" to "3003") },
            execute = { executedCount += 1; "ok" },
        )
        assertEquals(AiConfirmationConsumeFailure.STATE_STALE, assertIs<AiConfirmationExecutionResult.Rejected>(staleResult).reason)
        assertEquals(0, executedCount)

        // Fresh token executes once and blocks replay
        val token2 = registry.issue(
            surface = AiToolEntrySurface.IN_APP_SETTINGS_ASSISTANT,
            toolInternalId = PERSONAL_REQUEST_CONTEXT_TOOL_INTERNAL_ID,
            normalizedArgsJson = "WATCH_HISTORY:LAST_30_DAYS:all",
            targetId = "req-2",
            expectedStateSnapshot = initialState,
            accountGeneration = 4L,
            ttlMs = 60_000L,
        )
        val okResult = registry.consumeAndExecute(
            confirmationId = token2.confirmationId,
            surface = AiToolEntrySurface.IN_APP_SETTINGS_ASSISTANT,
            toolInternalId = PERSONAL_REQUEST_CONTEXT_TOOL_INTERNAL_ID,
            targetId = "req-2",
            currentAccountGeneration = 4L,
            readCurrentStateSnapshot = { initialState },
            execute = { executedCount += 1; "ok" },
        )
        assertIs<AiConfirmationExecutionResult.Executed<String>>(okResult)
        assertEquals(1, executedCount)

        val replayResult = registry.consumeAndExecute(
            confirmationId = token2.confirmationId,
            surface = AiToolEntrySurface.IN_APP_SETTINGS_ASSISTANT,
            toolInternalId = PERSONAL_REQUEST_CONTEXT_TOOL_INTERNAL_ID,
            targetId = "req-2",
            currentAccountGeneration = 4L,
            readCurrentStateSnapshot = { initialState },
            execute = { executedCount += 1; "ok" },
        )
        assertEquals(AiConfirmationConsumeFailure.NOT_FOUND_OR_ALREADY_USED, assertIs<AiConfirmationExecutionResult.Rejected>(replayResult).reason)
        assertEquals(1, executedCount)
    }

    @Test
    fun entryBusEnforcesOneShotAccountGenerationAndTtl() {
        AssistantPersonalContextEntryBus.clear()
        val req = AssistantPersonalContextEntryRequest(
            source = PersonalContextSource.FAVORITE_FOLDERS,
            selectedFolderId = 888L,
            accountGeneration = 9L,
            createdAtMs = 1_000L,
            expiresAtMs = 31_000L,
        )
        AssistantPersonalContextEntryBus.stage(req)
        val consumed = assertNotNull(
            AssistantPersonalContextEntryBus.consumeIfValid(currentAccountGeneration = 9L, nowMs = 5_000L)
        )
        assertEquals(888L, consumed.selectedFolderId)
        assertNull(AssistantPersonalContextEntryBus.consumeIfValid(currentAccountGeneration = 9L, nowMs = 5_001L))

        // Account generation mismatch drops request
        AssistantPersonalContextEntryBus.stage(req)
        assertNull(AssistantPersonalContextEntryBus.consumeIfValid(currentAccountGeneration = 10L, nowMs = 5_000L))

        // Expired request drops request
        AssistantPersonalContextEntryBus.stage(req)
        assertNull(AssistantPersonalContextEntryBus.consumeIfValid(currentAccountGeneration = 9L, nowMs = 32_000L))
    }

    @Test
    fun intelligentUiParsesSafePersonalNavigationActionsAndRejectsInvalidIds() {
        val validJson = """
            {
              "type": "action_group",
              "title": "快捷直达",
              "actions": [
                {"kind": "open_video", "label": "继续看", "bvid": "BV1xx411c7mD"},
                {"kind": "open_space", "label": "看UP主", "mid": 123456},
                {"kind": "open_personal_page", "label": "去历史记录", "page": "history"},
                {"kind": "open_personal_page", "label": "打开技术夹", "page": "favorite_folder", "folder_id": 9988},
                {"kind": "open_video", "label": "非法BV", "bvid": "javascript:alert(1)"},
                {"kind": "open_space", "label": "非法MID", "mid": -5},
                {"kind": "open_personal_page", "label": "缺ID夹", "page": "favorite_folder"},
                {"kind": "open_personal_page", "label": "越权页", "page": "settings_secret"}
              ]
            }
        """.trimIndent()
        val spec = assertIs<IntelligentUiSpec.ActionGroup>(assertNotNull(parseIntelligentUiSpec(validJson)))
        assertEquals(4, spec.actions.size)
        assertEquals("BV1xx411c7mD", assertIs<IntelligentUiAction.OpenVideo>(spec.actions[0]).bvid)
        assertEquals(123456L, assertIs<IntelligentUiAction.OpenSpace>(spec.actions[1]).mid)
        assertEquals("history", assertIs<IntelligentUiAction.OpenPersonalPage>(spec.actions[2]).page)
        val folderAction = assertIs<IntelligentUiAction.OpenPersonalPage>(spec.actions[3])
        assertEquals("favorite_folder", folderAction.page)
        assertEquals(9988L, folderAction.folderId)
    }

    @Test
    fun sampleReferencesOnlyAppearInScopedSampleMode() {
        val nowMs = 1_750_000_000_000L
        val items = listOf(
            HistoryData(
                title = "编译原理精讲",
                author_name = "老师A",
                author_mid = 5566L,
                duration = 1500,
                progress = 500,
                view_at = nowMs / 1000L - 600,
                history = HistoryPage(oid = 888L, bvid = "BV1ab411c7xy", business = "archive"),
            )
        )
        val summary = buildWatchHistoryPersonalContext(
            items = items,
            window = PersonalContextHistoryWindow.LAST_7_DAYS,
            granularity = PersonalContextGranularity.SUMMARY_ONLY,
            accountDisplayLabel = "主号",
            accountPurposeLabel = "主账号",
            dataAccountScope = "watch_history_mid_1001_gen_1",
            accountGeneration = 1L,
            nowMs = nowMs,
            zoneId = ZoneOffset.UTC,
        )
        assertFalse(renderPersonalContextForModel(summary).contains("BV1ab411c7xy"))

        val scoped = summary.withGranularity(PersonalContextGranularity.SCOPED_SAMPLE)
        assertTrue(renderPersonalContextForModel(scoped).contains("bvid=BV1ab411c7xy"))
    }

    @Test
    fun organizationPrechecksBlockPrivateFoldersUnfollowedUsersAndUnknownGroups() {
        val publicFolder = FavFolder(id = 10L, title = "技术干货", attr = 0)
        val privateFolder = FavFolder(id = 20L, title = "私密夹", attr = 1)

        // Private folder is strictly forbidden
        val privateRejected = buildFavoriteOrganizationItem(
            bvid = "BV1xx411c7mD",
            targetAid = 170001L,
            targetLabel = "测试视频",
            targetFolderId = 20L,
            ownedFolders = listOf(publicFolder, privateFolder),
            videoFolderMembership = emptyList(),
            reason = "归类",
        )
        assertEquals("PRIVATE_FOLDER_FORBIDDEN", assertIs<ProposePersonalOrganizationOutcome.Rejected>(privateRejected).code)

        // Public folder works and detects already-in-folder state
        val alreadyIn = buildFavoriteOrganizationItem(
            bvid = "BV1xx411c7mD",
            targetAid = 170001L,
            targetLabel = "测试视频",
            targetFolderId = 10L,
            ownedFolders = listOf(publicFolder),
            videoFolderMembership = listOf(publicFolder.copy(fav_state = 1)),
            reason = "归类",
        )
        assertTrue(assertIs<ProposePersonalOrganizationOutcome.Proposed>(alreadyIn).item.alreadyAtTarget)

        val tags = listOf(
            RelationTagItem(tagid = 101L, name = "编程", count = 5),
            RelationTagItem(tagid = 102L, name = "摄影", count = 3),
        )
        // Unfollowed user cannot be modified
        val unfollowed = buildFollowGroupOrganizationItem(
            targetMid = 777L,
            targetLabel = "陌生UP",
            requestedTagIds = listOf(101L),
            availableTags = tags,
            isCurrentlyFollowing = false,
            currentTagIds = emptySet(),
            reason = "归类",
        )
        assertEquals("NOT_FOLLOWING", assertIs<ProposePersonalOrganizationOutcome.Rejected>(unfollowed).code)

        // Unknown group ID is rejected
        val unknownTag = buildFollowGroupOrganizationItem(
            targetMid = 777L,
            targetLabel = "已关注UP",
            requestedTagIds = listOf(999L),
            availableTags = tags,
            isCurrentlyFollowing = true,
            currentTagIds = setOf(102L),
            reason = "归类",
        )
        assertEquals("UNKNOWN_FOLLOW_GROUP", assertIs<ProposePersonalOrganizationOutcome.Rejected>(unknownTag).code)

        // Valid group move captures previousTagIds for undo
        val validMove = buildFollowGroupOrganizationItem(
            targetMid = 777L,
            targetLabel = "已关注UP",
            requestedTagIds = listOf(101L),
            availableTags = tags,
            isCurrentlyFollowing = true,
            currentTagIds = setOf(102L),
            reason = "按领域分组",
        )
        val item = assertIs<ProposePersonalOrganizationOutcome.Proposed>(validMove).item
        assertFalse(item.alreadyAtTarget)
        assertEquals(listOf(102L), item.previousTagIds)
        assertEquals(listOf(101L), item.targetTagIds)
        assertEquals("摄影", item.currentStateLabel)
        assertEquals("编程", item.proposedStateLabel)
    }

    @Test
    fun organizationToolIsDraftOnlyAndApplyUndoRespectSessionAndFailures() = runBlocking {
        val snap = AiTaskSessionSnapshot(
            sessionRestored = true,
            accountIdentity = AccountSessionIdentity(mid = 1001L, generation = 5L),
            dataAccountScope = "settings_local",
            configRevision = 1L,
            endpoint = AiModelProvider.DEEPSEEK.endpoint,
            pluginEnabled = true,
            pluginEnableGeneration = 1L,
            consentGranted = true,
            consentVersion = 1L,
            keyClearEpoch = 0L,
        )
        val lease = AiTaskLease(taskId = 99L, scene = AiSceneId.SETTINGS_ASSISTANT, snapshot = snap)

        // External surfaces and privacy lock must block personal.propose_organization
        val mcpDenied = evaluateAiToolAuthorization(
            registry = BiliPaiHostAiTools.registry,
            request = AiToolGateRequest(
                toolInternalId = PERSONAL_PROPOSE_ORG_TOOL_INTERNAL_ID,
                surface = AiToolEntrySurface.LOCAL_MCP_PILOT,
                callerAuthorized = true,
                privacyLocked = false,
                stepsUsedInTask = 0,
                lease = lease,
                currentSession = snap,
            ),
        )
        assertIs<AiToolGateDecision.Denied>(mcpDenied)

        val lockedDenied = evaluateAiToolAuthorization(
            registry = BiliPaiHostAiTools.registry,
            request = AiToolGateRequest(
                toolInternalId = PERSONAL_PROPOSE_ORG_TOOL_INTERNAL_ID,
                surface = AiToolEntrySurface.IN_APP_SETTINGS_ASSISTANT,
                callerAuthorized = true,
                privacyLocked = true,
                stepsUsedInTask = 0,
                lease = lease,
                currentSession = snap,
            ),
        )
        assertEquals(AiToolDenialReason.PRIVACY_LOCKED, assertIs<AiToolGateDecision.Denied>(lockedDenied).reason)

        // Apply & Undo behavior: session invalidation aborts remaining items; undo runs in reverse order
        val item1 = PersonalOrganizationItem(
            itemKey = "fav:1:10",
            kind = PersonalOrganizationActionKind.ADD_VIDEO_TO_FAVORITE,
            targetLabel = "视频1",
            currentStateLabel = "未加入",
            proposedStateLabel = "加入技术夹",
            targetAid = 1L,
            targetFolderId = 10L,
        )
        val item2 = PersonalOrganizationItem(
            itemKey = "follow_group:200",
            kind = PersonalOrganizationActionKind.SET_FOLLOW_GROUP,
            targetLabel = "UP2",
            currentStateLabel = "默认分组",
            proposedStateLabel = "编程",
            targetMid = 200L,
            targetTagIds = listOf(101L),
            previousTagIds = emptyList(),
        )
        val plan = PersonalOrganizationPlan(planId = "org-1", items = listOf(item1, item2))
        val executedKeys = mutableListOf<String>()
        var sessionValid = true
        val applyRes = applyPersonalOrganizationPlan(
            plan = plan,
            isCurrent = { sessionValid },
            executeItem = { item ->
                executedKeys += item.itemKey
                if (item.itemKey == item1.itemKey) sessionValid = false
                Result.success(Unit)
            },
        )
        assertTrue(applyRes.abortedBySession)
        assertEquals(listOf("fav:1:10"), executedKeys)

        val undoneKeys = mutableListOf<String>()
        val undoRes = undoPersonalOrganizationItems(
            items = listOf(item1, item2),
            isCurrent = { true },
            undoItem = { item ->
                undoneKeys += item.itemKey
                Result.success(Unit)
            },
        )
        assertTrue(undoRes.isFullSuccess)
        assertEquals(listOf("follow_group:200", "fav:1:10"), undoneKeys)
    }
}
