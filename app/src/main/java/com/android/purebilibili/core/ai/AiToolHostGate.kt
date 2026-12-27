package com.android.purebilibili.core.ai

import java.util.UUID
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.JsonObject

/**
 * 数据与动作影响分级：把“读写影响”与“数据隐私范围”分开建模。
 */
internal enum class AiToolDataScope {
    PUBLIC_DATA,
    APP_LOCAL_STATE,
    ACCOUNT_PRIVATE_DATA,
    REMOTE_ACCOUNT_WRITE,
}

internal enum class AiToolEntrySurface {
    IN_APP_SETTINGS_ASSISTANT,
    IN_APP_VIDEO_COMPANION,
    ANDROID_APP_FUNCTIONS,
    LOCAL_MCP_PILOT,
}

internal data class AiToolDescriptor(
    val internalId: String,
    val adapterName: String = AiToolNameMapper.defaultAdapterName(internalId),
    val description: String,
    val dataScope: AiToolDataScope,
    val allowedSurfaces: Set<AiToolEntrySurface>,
    val requiresUserConfirmation: Boolean,
    val argRules: List<AiToolArgRule>,
    val parametersSchema: JsonObject,
)

internal data class AiToolGateRequest(
    val toolInternalId: String,
    val surface: AiToolEntrySurface,
    val callerAuthorized: Boolean,
    val privacyLocked: Boolean,
    val stepsUsedInTask: Int,
    val maxStepsInTask: Int = 2,
    val lease: AiTaskLease,
    val currentSession: AiTaskSessionSnapshot,
)

internal enum class AiToolDenialReason {
    UNKNOWN_TOOL,
    SURFACE_NOT_ALLOWED,
    DATA_SCOPE_FORBIDDEN_FOR_SURFACE,
    CALLER_NOT_AUTHORIZED,
    SESSION_INVALIDATED,
    PRIVACY_LOCKED,
    BUDGET_EXHAUSTED,
    CONFIRMATION_REQUIRED,
}

internal sealed interface AiToolGateDecision {
    data class Allowed(val descriptor: AiToolDescriptor) : AiToolGateDecision
    data class Denied(val reason: AiToolDenialReason, val detail: String) : AiToolGateDecision
}

/**
 * 外部入口（新增 AppFunctions / MCP 试点）首版严格只允许公开数据，不开放私有或远端写入。
 */
private fun isDataScopeAllowedOnSurface(
    scope: AiToolDataScope,
    surface: AiToolEntrySurface,
): Boolean = when (surface) {
    AiToolEntrySurface.ANDROID_APP_FUNCTIONS,
    AiToolEntrySurface.LOCAL_MCP_PILOT,
    -> scope == AiToolDataScope.PUBLIC_DATA

    AiToolEntrySurface.IN_APP_VIDEO_COMPANION ->
        scope == AiToolDataScope.PUBLIC_DATA || scope == AiToolDataScope.APP_LOCAL_STATE

    AiToolEntrySurface.IN_APP_SETTINGS_ASSISTANT ->
        scope != AiToolDataScope.REMOTE_ACCOUNT_WRITE
}

/**
 * 宿主授权按策略交集裁决：
 * 工具定义 × 入口白名单 × 数据范围边界 × 调用方授权 × 会话租约 × 隐私锁 × 插件状态 × 步数预算。
 * 模型或脚本自报的风险等级、确认标志永远不被接受。
 */
internal fun evaluateAiToolAuthorization(
    registry: Map<String, AiToolDescriptor>,
    request: AiToolGateRequest,
    hasHostIssuedConfirmation: Boolean = false,
): AiToolGateDecision {
    val descriptor = registry[request.toolInternalId]
        ?: return AiToolGateDecision.Denied(
            AiToolDenialReason.UNKNOWN_TOOL,
            "未注册工具：${request.toolInternalId}",
        )
    if (request.surface !in descriptor.allowedSurfaces) {
        return AiToolGateDecision.Denied(
            AiToolDenialReason.SURFACE_NOT_ALLOWED,
            "入口 ${request.surface} 不允许调用 ${descriptor.internalId}",
        )
    }
    if (!isDataScopeAllowedOnSurface(descriptor.dataScope, request.surface)) {
        return AiToolGateDecision.Denied(
            AiToolDenialReason.DATA_SCOPE_FORBIDDEN_FOR_SURFACE,
            "数据范围 ${descriptor.dataScope} 禁止暴露给 ${request.surface}",
        )
    }
    if (!request.callerAuthorized) {
        return AiToolGateDecision.Denied(
            AiToolDenialReason.CALLER_NOT_AUTHORIZED,
            "调用方未获得授权",
        )
    }
    val sessionInvalid = validateAiTaskLease(request.lease, request.currentSession)
    if (sessionInvalid != null) {
        return AiToolGateDecision.Denied(
            AiToolDenialReason.SESSION_INVALIDATED,
            "会话租约已失效：$sessionInvalid",
        )
    }
    if (request.privacyLocked && descriptor.dataScope != AiToolDataScope.PUBLIC_DATA) {
        return AiToolGateDecision.Denied(
            AiToolDenialReason.PRIVACY_LOCKED,
            "隐私锁已开启，拒绝访问非公开能力",
        )
    }
    if (request.stepsUsedInTask >= request.maxStepsInTask) {
        return AiToolGateDecision.Denied(
            AiToolDenialReason.BUDGET_EXHAUSTED,
            "单次任务工具调用步数已达上限",
        )
    }
    if (descriptor.requiresUserConfirmation && !hasHostIssuedConfirmation) {
        return AiToolGateDecision.Denied(
            AiToolDenialReason.CONFIRMATION_REQUIRED,
            "该操作必须由宿主签发一次性用户确认后执行",
        )
    }
    return AiToolGateDecision.Allowed(descriptor)
}

/**
 * 只能由宿主签发的一次性确认票据，绑定调用方、动作、规范化参数、目标、旧值快照、账号代次与有效期。
 */
internal data class AiOneTimeConfirmation(
    val confirmationId: String,
    val surface: AiToolEntrySurface,
    val toolInternalId: String,
    val normalizedArgsJson: String,
    val targetId: String,
    val expectedStateSnapshot: Map<String, String>,
    val accountGeneration: Long,
    val expiresAtMs: Long,
)

internal enum class AiConfirmationConsumeFailure {
    NOT_FOUND_OR_ALREADY_USED,
    EXPIRED,
    CALLER_MISMATCH,
    TOOL_MISMATCH,
    TARGET_MISMATCH,
    ACCOUNT_CHANGED,
    STATE_STALE,
}

internal sealed interface AiConfirmationExecutionResult<out T> {
    data class Executed<T>(val value: T) : AiConfirmationExecutionResult<T>
    data class Rejected(val reason: AiConfirmationConsumeFailure) : AiConfirmationExecutionResult<Nothing>
}

internal class AiConfirmationRegistry(
    private val clockMs: () -> Long = System::currentTimeMillis,
) {
    private val mutex = Mutex()
    private val pending = linkedMapOf<String, AiOneTimeConfirmation>()

    suspend fun issue(
        surface: AiToolEntrySurface,
        toolInternalId: String,
        normalizedArgsJson: String,
        targetId: String,
        expectedStateSnapshot: Map<String, String>,
        accountGeneration: Long,
        ttlMs: Long = 120_000L,
    ): AiOneTimeConfirmation = mutex.withLock {
        val now = clockMs()
        pending.entries.removeAll { it.value.expiresAtMs <= now }
        val confirmation = AiOneTimeConfirmation(
            confirmationId = UUID.randomUUID().toString(),
            surface = surface,
            toolInternalId = toolInternalId,
            normalizedArgsJson = normalizedArgsJson,
            targetId = targetId,
            expectedStateSnapshot = expectedStateSnapshot.toMap(),
            accountGeneration = accountGeneration,
            expiresAtMs = now + ttlMs.coerceAtLeast(1_000L),
        )
        pending[confirmation.confirmationId] = confirmation
        confirmation
    }

    suspend fun revoke(confirmationId: String) = mutex.withLock {
        pending.remove(confirmationId)
    }

    suspend fun revokeAllForAccount(accountGeneration: Long) = mutex.withLock {
        pending.entries.removeAll { it.value.accountGeneration == accountGeneration }
    }

    /**
     * 消费与执行在互斥锁内串行，防止重复提交与并发交错。过期、变更或已消费一律拒绝执行。
     */
    suspend fun <T> consumeAndExecute(
        confirmationId: String,
        surface: AiToolEntrySurface,
        toolInternalId: String,
        targetId: String,
        currentAccountGeneration: Long,
        readCurrentStateSnapshot: suspend () -> Map<String, String>,
        execute: suspend (AiOneTimeConfirmation) -> T,
    ): AiConfirmationExecutionResult<T> = mutex.withLock {
        val token = pending.remove(confirmationId)
            ?: return@withLock AiConfirmationExecutionResult.Rejected(
                AiConfirmationConsumeFailure.NOT_FOUND_OR_ALREADY_USED
            )
        if (clockMs() > token.expiresAtMs) {
            return@withLock AiConfirmationExecutionResult.Rejected(AiConfirmationConsumeFailure.EXPIRED)
        }
        if (token.surface != surface) {
            return@withLock AiConfirmationExecutionResult.Rejected(AiConfirmationConsumeFailure.CALLER_MISMATCH)
        }
        if (token.toolInternalId != toolInternalId) {
            return@withLock AiConfirmationExecutionResult.Rejected(AiConfirmationConsumeFailure.TOOL_MISMATCH)
        }
        if (token.targetId != targetId) {
            return@withLock AiConfirmationExecutionResult.Rejected(AiConfirmationConsumeFailure.TARGET_MISMATCH)
        }
        if (token.accountGeneration != currentAccountGeneration) {
            return@withLock AiConfirmationExecutionResult.Rejected(AiConfirmationConsumeFailure.ACCOUNT_CHANGED)
        }
        val latestState = readCurrentStateSnapshot()
        if (latestState != token.expectedStateSnapshot) {
            return@withLock AiConfirmationExecutionResult.Rejected(AiConfirmationConsumeFailure.STATE_STALE)
        }
        AiConfirmationExecutionResult.Executed(execute(token))
    }
}
