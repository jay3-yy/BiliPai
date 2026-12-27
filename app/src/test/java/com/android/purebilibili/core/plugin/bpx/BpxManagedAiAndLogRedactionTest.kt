package com.android.purebilibili.core.plugin.bpx

import com.android.purebilibili.core.store.AccountSessionIdentity
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BpxManagedAiAndLogRedactionTest {

    @AfterTest
    fun tearDown() {
        BpxRuntimeLogStore.clearAll()
    }

    private fun sampleRecord(
        id: String = "community.ai.managed_summary",
        enabled: Boolean = true,
        sha256: String = "sha-v1",
        activationId: String = "act-1",
        mounts: List<BpxMount> = listOf(BpxMount(slot = "detail.companion")),
        permissions: BpxPermissions = BpxPermissions(videoContext = listOf("subtitles")),
        settings: List<BpxSettingField> = emptyList(),
    ) = InstalledBpxRecord(
        manifest = BpxManifest(
            bpxVersion = 2,
            id = id,
            name = "托管摘要示例",
            version = "1.0.0",
            author = BpxAuthor("tester"),
            mounts = mounts,
            permissions = permissions,
            settings = settings,
        ),
        format = "js",
        sha256 = sha256,
        sourceFileName = "managed.bpx.js",
        installedAtMs = 1L,
        enabled = enabled,
        activationId = activationId,
    )

    @Test
    fun secretlessSensitiveAndManagedAiExtensionsStillRedactLogsAndTraces() {
        val subtitleOnlyPerms = BpxPermissions(videoContext = listOf("subtitles"))
        assertEquals(
            BpxTraceRedactionReason.SENSITIVE_CONTENT,
            resolveBpxTraceRedactionReason(hasSecrets = false, permissions = subtitleOnlyPerms, isManagedAiTask = false),
        )
        assertEquals(
            BpxTraceRedactionReason.MANAGED_AI_TASK,
            resolveBpxTraceRedactionReason(hasSecrets = false, permissions = BpxPermissions(), isManagedAiTask = true),
        )

        // 托管 AI 任务失败时仅记录类别、耗时、状态、用量与错误分类，不留原文或密钥
        BpxRuntimeLogStore.recordManagedAiAudit(
            extensionId = "community.ai.managed_summary",
            slot = "detail.companion",
            taskKind = BpxManagedAiTaskKind.SUMMARIZE_AUTHORIZED_WINDOW.wireName,
            durationMs = 420L,
            ok = false,
            inputChars = 1500,
            outputChars = 0,
            errorCategory = "RATE_LIMIT",
        )
        val traces = BpxRuntimeLogStore.tracesFor("community.ai.managed_summary")
        assertEquals(1, traces.size)
        assertTrue(traces[0].redacted)
        assertEquals("RATE_LIMIT", traces[0].errorMessage)
        assertFalse(traces[0].inputSummary.contains("字幕原文"))

        // 脚本主动输出含密钥日志时必须脱敏
        BpxRuntimeLogStore.append(
            extensionId = "community.ai.managed_summary",
            slot = "detail.companion",
            level = BpxLogLevel.ERROR,
            message = "debug leak sk-0123456789abcdef",
        )
        val logs = BpxRuntimeLogStore.logsFor("community.ai.managed_summary")
        assertFalse(logs.any { it.message.contains("sk-0123456789abcdef") })
    }

    @Test
    fun plainSubtitleTextCannotLeakThroughErrorMessagesOrAuditFields() {
        val id = "community.ai.private"
        val text = "未公开的字幕片段"
        BpxRuntimeLogStore.recordTrace(
            extensionId = id, slot = "detail.companion", entryFunction = "onOpenSheet",
            durationMs = 1, ok = false, inputSummary = text, outputPreview = text, errorMessage = text,
            redactionReason = BpxTraceRedactionReason.SENSITIVE_CONTENT,
        )
        BpxRuntimeLogStore.recordManagedAiAudit(id, "detail.companion", text, 2, false, 12, 0, text)
        assertFalse(BpxRuntimeLogStore.logsFor(id).toString().contains(text))
        assertFalse(BpxRuntimeLogStore.tracesFor(id).toString().contains(text))
    }

    @Test
    fun managedAiGateEnforcesKillSwitchVersionFloorRevocationAndBlocksFakeAgentTool() {
        val account = AccountSessionIdentity(mid = 2002L, generation = 5L)
        val record = sampleRecord()
        val request = BpxManagedAiRequest(
            extensionId = record.manifest.id,
            taskKind = BpxManagedAiTaskKind.SUMMARIZE_AUTHORIZED_WINDOW,
            bvid = "BV1xx411c7mD",
            cid = 1001L,
            windowStartMs = 0L,
            windowEndMs = 180_000L,
        )
        val lease = BpxManagedAiLease(
            extensionId = record.manifest.id,
            sha256 = record.sha256,
            activationId = record.activationId,
            accountIdentity = account,
            consentVersion = 1L,
            taskId = 10L,
        )
        val validRuntime = BpxManagedAiRuntimeState(
            hostManagedAiEnabled = true,
            hostAppVersionCode = BPX_MANAGED_AI_MIN_APP_VERSION_CODE,
            installedRecord = record,
            accountIdentity = account,
            consentGranted = true,
            consentVersion = 1L,
        )

        assertEquals(BpxManagedAiDecisionReason.ALLOWED, evaluateBpxManagedAiGate(request, lease, validRuntime))
        assertEquals(
            BpxManagedAiDecisionReason.EXTENSION_MODIFIED_OR_REACTIVATED,
            evaluateBpxManagedAiGate(request, lease.copy(extensionId = "other.plugin"), validRuntime),
        )
        assertEquals(
            BpxManagedAiDecisionReason.INVALID_WINDOW,
            evaluateBpxManagedAiGate(request.copy(windowEndMs = 0L), lease, validRuntime),
        )
        // 宿主可独立关闭托管能力
        assertEquals(
            BpxManagedAiDecisionReason.HOST_MANAGED_AI_DISABLED,
            evaluateBpxManagedAiGate(request, lease, validRuntime.copy(hostManagedAiEnabled = false)),
        )
        // 旧宿主版本拒绝不兼容包
        assertEquals(
            BpxManagedAiDecisionReason.HOST_VERSION_TOO_OLD,
            evaluateBpxManagedAiGate(request, lease, validRuntime.copy(hostAppVersionCode = 700)),
        )
        // 插件运行中撤权 -> 拒绝交付结果
        assertEquals(
            BpxManagedAiDecisionReason.CONSENT_NOT_GRANTED_OR_REVOKED,
            evaluateBpxManagedAiGate(request, lease, validRuntime.copy(consentGranted = false)),
        )
        assertEquals(
            BpxManagedAiDecisionReason.CONSENT_NOT_GRANTED_OR_REVOKED,
            evaluateBpxManagedAiGate(request, lease, validRuntime.copy(consentVersion = 2L)),
        )
        // 插件停用或重新激活 -> 拒绝交付结果
        assertEquals(
            BpxManagedAiDecisionReason.EXTENSION_NOT_INSTALLED_OR_DISABLED,
            evaluateBpxManagedAiGate(request, lease, validRuntime.copy(installedRecord = record.copy(enabled = false))),
        )
        assertEquals(
            BpxManagedAiDecisionReason.EXTENSION_MODIFIED_OR_REACTIVATED,
            evaluateBpxManagedAiGate(request, lease, validRuntime.copy(installedRecord = record.copy(activationId = "act-2"))),
        )
        // 伪造只读 agent.tool 挂载槽 -> 拒绝
        val fakeToolRecord = sampleRecord(mounts = listOf(BpxMount(slot = "agent.tool")))
        assertEquals(
            BpxManagedAiDecisionReason.EXTERNAL_AGENT_TOOL_FORBIDDEN,
            evaluateBpxManagedAiGate(request, lease, validRuntime.copy(installedRecord = fakeToolRecord)),
        )
    }

    @Test
    fun permissionAuditFlagsDualSubtitleAndNetworkFlowAndLegacySecrets() {
        val dualManifest = BpxManifest(
            bpxVersion = 2,
            id = "community.ai.dual",
            name = "双通道示例",
            version = "1.0.0",
            author = BpxAuthor("tester"),
            mounts = listOf(BpxMount(slot = "detail.companion")),
            permissions = BpxPermissions(
                videoContext = listOf("subtitles"),
                networkDomains = listOf("api.example.com"),
            ),
            settings = listOf(BpxSettingField(key = "apiKey", type = "secret", title = "Key")),
        )
        val flags = inspectBpxManagedAiPermissionAudit(dualManifest)
        assertTrue(flags.hasDualSubtitleAndNetworkFlow)
        assertTrue(flags.legacyScriptSecretsMustNotBeImported)
    }

    @Test
    fun managedAiSheetBlockWindowSelectionAndVerifiedCitationsEnforceBoundaries() {
        val validSrc = """
            globalThis.BPX = {
              manifest: {
                bpxVersion: 2,
                id: "community.ai.managed_block",
                name: "托管区块",
                version: "1.0.0",
                author: { name: "tester" },
                mounts: [{ slot: "detail.companion" }],
                permissions: { managedAi: ["summarize_authorized_window"], videoContext: ["metadata"] }
              },
              handlers: { onOpenSheet() { return { blocks: [] }; } }
            };
        """.trimIndent()
        val parsed = BpxOfflineCodec.parseBpxSource(validSrc).getOrThrow()
        assertEquals(
            BpxTraceRedactionReason.MANAGED_AI_TASK,
            resolveBpxTraceRedactionReason(hasSecrets = false, permissions = parsed.manifest.permissions),
        )

        val validSheet = BpxSheetDocument(
            blocks = listOf(
                BpxSheetBlock(
                    type = "managedAi",
                    title = "总结片段",
                    managedAiTask = BpxManagedAiTaskKind.SUMMARIZE_AUTHORIZED_WINDOW.wireName,
                    windowStartSec = 30.0,
                    windowEndSec = 150.0,
                )
            )
        )
        parsed.manifest.permissions.checkSheet(validSheet)

        // 未声明 permissions.managedAi 时必须拒绝 managedAi 区块
        val deniedPerms = BpxPermissions(videoContext = listOf("metadata"))
        assertTrue(runCatching { deniedPerms.checkSheet(validSheet) }.isFailure)

        // 只选取授权区间内的字幕，且仅按真实存在的 [S#] 编号生成跳转锚点
        val cues = listOf(
            BpxExternalSubtitleCue(fromSec = 5.0, toSec = 10.0, content = "区间外前段"),
            BpxExternalSubtitleCue(fromSec = 35.0, toSec = 42.0, content = "核心观点一"),
            BpxExternalSubtitleCue(fromSec = 90.0, toSec = 98.0, content = "核心观点二"),
            BpxExternalSubtitleCue(fromSec = 200.0, toSec = 210.0, content = "区间外后段"),
        )
        val selected = selectAuthorizedWindowCues(cues, windowStartSec = 30.0, windowEndSec = 150.0)
        assertEquals(2, selected.size)
        assertEquals("核心观点一", selected[0].content)
        assertEquals(1, selected[0].index)

        val messages = buildBpxManagedSummaryMessages("测试视频", 30.0, 150.0, selected)
        assertEquals(2, messages.size)
        assertTrue(messages[1].content.contains("[S1]"))
        assertFalse(messages[1].content.contains("区间外前段"))

        val anchors = extractVerifiedBpxSummaryAnchors("要点一 [S1]，伪造 [S99]，要点二 [S2] 与重复 [S1]", selected)
        assertEquals(2, anchors.size)
        assertEquals(35.0, anchors[0].timeSec)
        assertEquals(90.0, anchors[1].timeSec)
    }
}
