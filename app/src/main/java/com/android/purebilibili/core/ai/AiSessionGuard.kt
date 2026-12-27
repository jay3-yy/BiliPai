package com.android.purebilibili.core.ai

import com.android.purebilibili.core.store.AccountSessionIdentity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/**
 * 固定一次 AI 任务的完整会话与授权边界。
 * A -> B -> A 切号、同账号换凭据、插件关闭再开启、端点变化或撤权均会使旧租约失效。
 */
internal data class AiTaskSessionSnapshot(
    val sessionRestored: Boolean,
    val accountIdentity: AccountSessionIdentity,
    val dataAccountScope: String,
    val configRevision: Long,
    val endpoint: String,
    val pluginEnabled: Boolean,
    val pluginEnableGeneration: Long,
    val consentGranted: Boolean,
    val consentVersion: Long,
    val keyClearEpoch: Long,
)

internal data class AiTaskLease(
    val taskId: Long,
    val scene: AiSceneId,
    val snapshot: AiTaskSessionSnapshot,
)

internal enum class AiSessionInvalidationReason {
    SESSION_NOT_RESTORED,
    ACCOUNT_CHANGED,
    DATA_SCOPE_CHANGED,
    CONFIG_CHANGED,
    ENDPOINT_CHANGED,
    PLUGIN_DISABLED_OR_TOGGLED,
    CONSENT_REVOKED_OR_CHANGED,
    KEY_CLEARED,
}

internal fun validateAiTaskLease(
    lease: AiTaskLease,
    current: AiTaskSessionSnapshot,
): AiSessionInvalidationReason? {
    if (!current.sessionRestored) return AiSessionInvalidationReason.SESSION_NOT_RESTORED
    val expected = lease.snapshot
    if (!expected.sessionRestored) return AiSessionInvalidationReason.SESSION_NOT_RESTORED
    if (current.accountIdentity != expected.accountIdentity) return AiSessionInvalidationReason.ACCOUNT_CHANGED
    if (current.dataAccountScope != expected.dataAccountScope) return AiSessionInvalidationReason.DATA_SCOPE_CHANGED
    if (current.keyClearEpoch != expected.keyClearEpoch) return AiSessionInvalidationReason.KEY_CLEARED
    if (current.configRevision != expected.configRevision) return AiSessionInvalidationReason.CONFIG_CHANGED
    if (current.endpoint != expected.endpoint) return AiSessionInvalidationReason.ENDPOINT_CHANGED
    if (!current.pluginEnabled || current.pluginEnableGeneration != expected.pluginEnableGeneration) {
        return AiSessionInvalidationReason.PLUGIN_DISABLED_OR_TOGGLED
    }
    if (!current.consentGranted || current.consentVersion != expected.consentVersion) {
        return AiSessionInvalidationReason.CONSENT_REVOKED_OR_CHANGED
    }
    return null
}

/**
 * 运行时跨场景协调器：
 * - 记录每个内置插件的启用代次（关闭再开启立即推进代次，旧确认失效）；
 * - 广播共享密钥清除事件（立即取消所有场景的在途模型请求）。
 */
internal object AiSessionRuntime {
    private val nextTaskId = AtomicLong(0L)
    private val pluginGenerations = ConcurrentHashMap<String, AtomicLong>()
    private val _pluginGenerationFlow = MutableStateFlow<Map<String, Long>>(emptyMap())
    val pluginGenerationFlow: StateFlow<Map<String, Long>> = _pluginGenerationFlow.asStateFlow()

    private val _keyClearEpoch = MutableStateFlow(0L)
    val keyClearEpoch: StateFlow<Long> = _keyClearEpoch.asStateFlow()

    fun allocateTaskId(): Long = nextTaskId.incrementAndGet()

    fun currentPluginGeneration(pluginId: String): Long =
        pluginGenerations[pluginId]?.get() ?: 0L

    fun onPluginToggleChanged(pluginId: String): Long {
        val next = pluginGenerations.computeIfAbsent(pluginId) { AtomicLong(0L) }.incrementAndGet()
        _pluginGenerationFlow.update { it + (pluginId to next) }
        return next
    }

    fun onSharedKeyCleared(): Long {
        var nextValue = 0L
        _keyClearEpoch.update { current ->
            nextValue = current + 1L
            nextValue
        }
        return nextValue
    }
}
