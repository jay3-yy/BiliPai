@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.android.purebilibili.feature.plugin.bpx

import android.app.Application
import android.os.SystemClock
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.purebilibili.BuildConfig
import com.android.purebilibili.core.ai.AiModelConfigStore
import com.android.purebilibili.core.ai.AiSceneAuthorization
import com.android.purebilibili.core.ai.AiSceneId
import com.android.purebilibili.core.ai.AiSessionRuntime
import com.android.purebilibili.core.ai.AiSharedModelConfig
import com.android.purebilibili.core.ai.AiTextBudget
import com.android.purebilibili.core.ai.classifyAiRequestError
import com.android.purebilibili.core.plugin.bpx.BPX_MANAGED_AI_MIN_APP_VERSION_CODE
import com.android.purebilibili.core.plugin.bpx.BpxExternalSubtitleCue
import com.android.purebilibili.core.plugin.bpx.BpxInstaller
import com.android.purebilibili.core.plugin.bpx.BpxManagedAiDecisionReason
import com.android.purebilibili.core.plugin.bpx.BpxManagedAiLease
import com.android.purebilibili.core.plugin.bpx.BpxManagedAiRequest
import com.android.purebilibili.core.plugin.bpx.BpxManagedAiRuntimeState
import com.android.purebilibili.core.plugin.bpx.BpxManagedAiTaskKind
import com.android.purebilibili.core.plugin.bpx.BpxRuntimeLogStore
import com.android.purebilibili.core.plugin.bpx.BpxSheetBlock
import com.android.purebilibili.core.plugin.bpx.BpxTimestampAnchor
import com.android.purebilibili.core.plugin.bpx.InstalledBpxRecord
import com.android.purebilibili.core.plugin.bpx.buildBpxManagedSummaryMessages
import com.android.purebilibili.core.plugin.bpx.evaluateBpxManagedAiGate
import com.android.purebilibili.core.plugin.bpx.extractVerifiedBpxSummaryAnchors
import com.android.purebilibili.core.plugin.bpx.formatBpxManagedAiSec
import com.android.purebilibili.core.plugin.bpx.inspectBpxManagedAiPermissionAudit
import com.android.purebilibili.core.plugin.bpx.selectAuthorizedWindowCues
import com.android.purebilibili.core.plugin.web.PluginSafety
import com.android.purebilibili.core.store.TokenManager
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.components.AppPrimaryButton
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.data.model.response.ViewInfo
import com.android.purebilibili.data.repository.SubtitleContentRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * M4 宿主托管 AI 摘要块：
 * - 扩展短调用先结束，只返回区间请求，由宿主展示目的地、征求用户点击、组织字幕并执行流式推理；
 * - 脚本不接触 API Key、模型端点、原始字幕或任意提示词；
 * - 切号、停用扩展、清密钥或关闭面板立即取消在途请求，日志只记录元数据。
 */
@Composable
internal fun BpxManagedAiBlock(
    record: InstalledBpxRecord,
    block: BpxSheetBlock,
    videoInfo: ViewInfo?,
    onTimestampClick: ((Long) -> Unit)?,
    onDismissSheet: () -> Unit,
) {
    val context = LocalContext.current
    val app = context.applicationContext as Application
    val scope = rememberCoroutineScope()
    val startSec = (block.windowStartSec ?: 0.0).coerceAtLeast(0.0)
    val endSec = (block.windowEndSec ?: (startSec + 180.0)).coerceAtLeast(startSec)
    val rangeLabel = remember(startSec, endSec) {
        "${formatBpxManagedAiSec(startSec)} – ${formatBpxManagedAiSec(endSec)}"
    }
    val auditFlags = remember(record.manifest) { inspectBpxManagedAiPermissionAudit(record.manifest) }

    val accessFlow = remember(app) { AiModelConfigStore.sceneAccessFlow(app, AiSceneId.BPX_MANAGED_AI) }
    val initialAccess = remember {
        val id = TokenManager.accountIdentity.value
        AiSharedModelConfig(identity = id) to AiSceneAuthorization(identity = id, scene = AiSceneId.BPX_MANAGED_AI)
    }
    val accessPair by accessFlow.collectAsState(initial = initialAccess)
    val modelConfig = accessPair.first
    val sceneAuth = accessPair.second
    val keyClearEpoch by AiSessionRuntime.keyClearEpoch.collectAsState()
    val paused by PluginSafety.paused.collectAsState()

    var runningJob by remember(record.manifest.id, videoInfo?.bvid, videoInfo?.cid, startSec, endSec) {
        mutableStateOf<Job?>(null)
    }
    var summaryText by remember(record.manifest.id, videoInfo?.bvid, videoInfo?.cid, startSec, endSec) {
        mutableStateOf("")
    }
    var anchors by remember(record.manifest.id, videoInfo?.bvid, videoInfo?.cid, startSec, endSec) {
        mutableStateOf<List<BpxTimestampAnchor>>(emptyList())
    }
    var statusError by remember(record.manifest.id, videoInfo?.bvid, videoInfo?.cid, startSec, endSec) {
        mutableStateOf<String?>(null)
    }
    var isThinking by remember(record.manifest.id, videoInfo?.bvid, videoInfo?.cid, startSec, endSec) {
        mutableStateOf(false)
    }

    DisposableEffect(record.manifest.id, videoInfo?.bvid, videoInfo?.cid, startSec, endSec) {
        onDispose { runningJob?.cancel() }
    }
    LaunchedEffect(keyClearEpoch, paused, modelConfig.identity, record.activationId, record.enabled) {
        if (paused || !BpxInstaller.isCurrent(record)) {
            runningJob?.cancel()
            runningJob = null
        }
    }

    fun startManagedSummary() {
        if (runningJob?.isActive == true) return
        val info = videoInfo
        if (info == null || info.bvid.isBlank() || info.cid <= 0L) {
            statusError = "当前页面缺少视频上下文，无法执行托管摘要"
            return
        }
        if (!modelConfig.isReady) {
            statusError = "尚未配置 BiliPai AI 模型，请先在「设置 → 插件中心 → BiliPai AI」完成配置"
            return
        }
        statusError = null
        summaryText = ""
        anchors = emptyList()
        isThinking = true
        val startEpoch = keyClearEpoch
        val expectedAccount = modelConfig.identity
        val request = BpxManagedAiRequest(
            extensionId = record.manifest.id,
            taskKind = BpxManagedAiTaskKind.SUMMARIZE_AUTHORIZED_WINDOW,
            bvid = info.bvid,
            cid = info.cid,
            windowStartMs = (startSec * 1000.0).toLong().coerceAtLeast(0L),
            windowEndMs = (endSec * 1000.0).toLong().coerceAtLeast(0L),
        )
        runningJob = scope.launch {
            val startedMs = SystemClock.elapsedRealtime()
            var inputChars = 0
            var outputChars = 0
            var auditOk = false
            var errorCat: String? = null
            try {
                val store = AiModelConfigStore(expectedAccount)
                val activeAuth = if (sceneAuth.isValidFor(modelConfig)) {
                    sceneAuth
                } else {
                    store.grantSceneAuthorization(app, AiSceneId.BPX_MANAGED_AI, modelConfig)
                }
                val lease = BpxManagedAiLease(
                    extensionId = record.manifest.id,
                    sha256 = record.sha256,
                    activationId = record.activationId,
                    accountIdentity = expectedAccount,
                    consentVersion = activeAuth.consentVersion,
                    taskId = AiSessionRuntime.allocateTaskId(),
                )
                fun currentGate(): BpxManagedAiDecisionReason {
                    val liveRecord = BpxInstaller.extensionsFlow.value.firstOrNull { it.manifest.id == record.manifest.id }
                    return evaluateBpxManagedAiGate(
                        request = request,
                        lease = lease,
                        runtime = BpxManagedAiRuntimeState(
                            hostManagedAiEnabled = !PluginSafety.paused.value,
                            hostAppVersionCode = BuildConfig.VERSION_CODE,
                            installedRecord = liveRecord,
                            accountIdentity = TokenManager.accountIdentity.value,
                            consentGranted = activeAuth.granted && AiSessionRuntime.keyClearEpoch.value == startEpoch,
                            consentVersion = activeAuth.consentVersion,
                        ),
                    )
                }
                val initialDecision = currentGate()
                if (initialDecision != BpxManagedAiDecisionReason.ALLOWED) {
                    errorCat = "GENERIC"
                    statusError = managedAiDecisionMessage(initialDecision)
                    return@launch
                }

                val rawCues = withContext(Dispatchers.IO) {
                    runCatching {
                        val playerInfo = SubtitleContentRepository.playerInfo(info.bvid, info.cid).getOrNull()
                        val firstSub = playerInfo?.subtitle?.subtitles?.firstOrNull()
                        if (firstSub != null && firstSub.subtitleUrl.isNotBlank()) {
                            SubtitleContentRepository.cues(
                                subtitleUrl = firstSub.subtitleUrl,
                                bvid = info.bvid,
                                cid = info.cid,
                                subtitleId = firstSub.id,
                                subtitleIdStr = firstSub.idStr,
                                subtitleLan = firstSub.lan,
                            ).getOrDefault(emptyList())
                        } else emptyList()
                    }.onFailure { if (it is CancellationException) throw it }.getOrDefault(emptyList())
                }
                val windowCues = selectAuthorizedWindowCues(
                    cues = rawCues.map {
                        BpxExternalSubtitleCue(
                            fromSec = it.startMs / 1000.0,
                            toSec = it.endMs / 1000.0,
                            content = it.content,
                        )
                    },
                    windowStartSec = startSec,
                    windowEndSec = endSec,
                )
                if (windowCues.isEmpty()) {
                    errorCat = "EMPTY_ANSWER"
                    statusError = "区间 $rangeLabel 内未找到可用字幕，无法生成可核对摘要"
                    return@launch
                }
                val messages = buildBpxManagedSummaryMessages(
                    videoTitle = info.title,
                    windowStartSec = startSec,
                    windowEndSec = endSec,
                    indexedCues = windowCues,
                )
                inputChars = messages.sumOf { it.content.length }
                val response = store.streamChat(
                    context = app,
                    config = modelConfig,
                    messages = messages,
                    authorization = activeAuth,
                    budget = AiTextBudget(maxInputChars = 10_000, maxAnswerChars = 4_096),
                    current = { currentGate() == BpxManagedAiDecisionReason.ALLOWED },
                    onReasoning = { isThinking = true },
                    onText = { partial ->
                        isThinking = false
                        summaryText = partial
                    },
                )
                if (currentGate() != BpxManagedAiDecisionReason.ALLOWED) {
                    statusError = "授权或扩展状态已变化，已丢弃结果"
                    return@launch
                }
                summaryText = if (response.truncated) {
                    "${response.answer}\n\n（输出已达上限，以上为截断结果）"
                } else {
                    response.answer
                }
                outputChars = response.answer.length
                anchors = extractVerifiedBpxSummaryAnchors(response.answer, windowCues)
                auditOk = true
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (err: Exception) {
                val kind = classifyAiRequestError(err)
                errorCat = kind.name
                statusError = when (kind) {
                    com.android.purebilibili.core.ai.AiRequestErrorKind.RATE_LIMIT -> "模型服务限流（429），请稍后重试"
                    com.android.purebilibili.core.ai.AiRequestErrorKind.RISK_CONTROL -> "模型服务触发风控，请检查接口状态"
                    com.android.purebilibili.core.ai.AiRequestErrorKind.AUTH -> "BiliPai AI 密钥无效或已过期，请前往设置检查"
                    com.android.purebilibili.core.ai.AiRequestErrorKind.TIMEOUT -> "托管推理超时，请重试"
                    else -> "托管摘要未能完成（${kind.name}）"
                }
            } finally {
                isThinking = false
                runningJob = null
                BpxRuntimeLogStore.recordManagedAiAudit(
                    extensionId = record.manifest.id,
                    slot = "detail.companion",
                    taskKind = BpxManagedAiTaskKind.SUMMARIZE_AUTHORIZED_WINDOW.wireName,
                    durationMs = (SystemClock.elapsedRealtime() - startedMs).coerceAtLeast(0L),
                    ok = auditOk,
                    inputChars = inputChars,
                    outputChars = outputChars,
                    errorCategory = errorCat,
                )
            }
        }
    }

    AppSurface(
        shape = AppShapes.container(ContainerLevel.Card),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AppText(
                text = block.title?.takeIf { it.isNotBlank() } ?: "宿主托管 AI 区间摘要",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = AppContentColors.primaryText(),
            )
            AppText(
                text = "授权区间：$rangeLabel · 将仅发送该区间字幕给 BiliPai AI（${modelConfig.model.ifBlank { "未配置模型" }}），扩展无法访问你的密钥或修改提示词。",
                style = MaterialTheme.typography.bodySmall,
                color = AppContentColors.secondaryText(),
            )
            if (auditFlags.hasDualSubtitleAndNetworkFlow) {
                AppText(
                    text = "安全提示：该扩展同时声明了字幕读取与外部网络权限，请注意区分宿主托管摘要与扩展自身网络请求。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val active = runningJob?.isActive == true
                AppPrimaryButton(
                    text = if (active) "生成中…" else (block.submitLabel?.takeIf { it.isNotBlank() } ?: "使用 BiliPai AI 总结此区间"),
                    enabled = !active && !paused,
                    isLoading = active,
                    onClick = { startManagedSummary() },
                    modifier = Modifier.weight(1f),
                )
                if (active) {
                    AppTextButton(
                        onClick = {
                            runningJob?.cancel()
                            runningJob = null
                            isThinking = false
                        }
                    ) {
                        AppText("停止")
                    }
                }
            }
            if (isThinking && summaryText.isBlank()) {
                AppText(
                    text = "正在由宿主读取区间字幕并请求模型…",
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText(),
                )
            }
            statusError?.let { err ->
                AppText(
                    text = err,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            if (summaryText.isNotBlank()) {
                AppText(
                    text = summaryText,
                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
                    color = AppContentColors.primaryText(),
                )
            }
            if (anchors.isNotEmpty() && onTimestampClick != null) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    anchors.forEach { anchor ->
                        AppSurface(
                            onClick = {
                                onTimestampClick((anchor.timeSec * 1000.0).toLong().coerceAtLeast(0L))
                                onDismissSheet()
                            },
                            shape = AppShapes.container(ContainerLevel.Chip),
                            color = MaterialTheme.colorScheme.primaryContainer,
                        ) {
                            AppText(
                                text = "▶ ${formatBpxManagedAiSec(anchor.timeSec)} ${anchor.label}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun managedAiDecisionMessage(reason: BpxManagedAiDecisionReason): String = when (reason) {
    BpxManagedAiDecisionReason.HOST_VERSION_TOO_OLD ->
        "当前版本暂未开放扩展托管 AI（要求版本码 ≥ $BPX_MANAGED_AI_MIN_APP_VERSION_CODE）"
    BpxManagedAiDecisionReason.HOST_MANAGED_AI_DISABLED ->
        "扩展运行已暂停，无法执行托管摘要"
    BpxManagedAiDecisionReason.EXTENSION_NOT_INSTALLED_OR_DISABLED ->
        "扩展已停用或已卸载"
    BpxManagedAiDecisionReason.EXTENSION_MODIFIED_OR_REACTIVATED ->
        "扩展状态已更新，请重新打开面板后再试"
    BpxManagedAiDecisionReason.ACCOUNT_CHANGED ->
        "账号会话已切换，已取消托管摘要"
    BpxManagedAiDecisionReason.CONSENT_NOT_GRANTED_OR_REVOKED ->
        "托管摘要授权已撤销，请重新确认"
    BpxManagedAiDecisionReason.EXTERNAL_AGENT_TOOL_FORBIDDEN ->
        "该扩展声明了未获批的外部工具能力，已拒绝托管推理"
    BpxManagedAiDecisionReason.INVALID_WINDOW ->
        "请求的时间区间无效"
    BpxManagedAiDecisionReason.ALLOWED -> ""
}
