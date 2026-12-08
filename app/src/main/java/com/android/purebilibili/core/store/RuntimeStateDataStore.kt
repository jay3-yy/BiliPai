package com.android.purebilibili.core.store

import android.content.Context
import androidx.datastore.core.DataMigration
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.android.purebilibili.core.ui.foldable.FOLDABLE_UNFOLD_DEFAULT_SWAP_DEGREES
import com.android.purebilibili.core.ui.foldable.FoldableFormFactor
import com.android.purebilibili.core.ui.foldable.FoldableLearnedHingeProfile
import com.android.purebilibili.feature.video.ui.overlay.WeakNetworkAdaptiveState
import com.android.purebilibili.feature.video.ui.overlay.WeakNetworkBucket
import com.android.purebilibili.feature.video.ui.overlay.WeakNetworkLearningState
import com.android.purebilibili.feature.video.ui.overlay.WeakNetworkPromptOutcome
import com.android.purebilibili.feature.video.ui.overlay.recordWeakNetworkPromptOutcome as updateWeakNetworkLearningState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private const val RUNTIME_STATE_PREFS_NAME = "runtime_state_prefs"
private const val AUDIO_LAST_SESSION_KEY_PREFIX = "audio_last_session_v1_"

internal val RUNTIME_STATE_MIGRATED_FROM_SETTINGS_V1_KEY =
    booleanPreferencesKey("_migrated_from_settings_prefs_v1")

private val RUNTIME_STATE_MIGRATED_EXACT_KEYS: Set<String> = setOf(
    "external_playlist_import_checkpoint_v1",
    "back_to_top_button_offset_x_dp",
    "back_to_top_button_offset_y_dp",
    "last_auto_cache_clear_at",
    "foldable_learned_swap_degrees",
    "foldable_learned_swap_samples",
    "foldable_splits_long",
    "foldable_form_factor",
    "foldable_imu_physical_side",
    "weak_network_prompt_strictness",
    "weak_network_prompt_consecutive_negative",
    "weak_network_prompt_accepted_count",
    "weak_network_prompt_dismissed_count",
    "weak_network_prompt_ignored_count",
    "weak_network_prompt_cooldown_until",
    "weak_network_prompt_mobile_strictness",
    "weak_network_prompt_mobile_consecutive_negative",
    "weak_network_prompt_mobile_accepted_count",
    "weak_network_prompt_mobile_dismissed_count",
    "weak_network_prompt_mobile_ignored_count",
    "weak_network_prompt_mobile_cooldown_until",
)

internal fun isMigratedRuntimeStateKeyName(name: String): Boolean =
    name in RUNTIME_STATE_MIGRATED_EXACT_KEYS || name.startsWith(AUDIO_LAST_SESSION_KEY_PREFIX)

internal fun shouldMigrateRuntimeStateFromSettings(current: Preferences): Boolean =
    current[RUNTIME_STATE_MIGRATED_FROM_SETTINGS_V1_KEY] != true

@Suppress("UNCHECKED_CAST")
internal fun copyRuntimeStateKeysFromSettings(
    legacy: Preferences,
    current: Preferences,
): Preferences {
    val mutable = current.toMutablePreferences()
    for ((key, value) in legacy.asMap()) {
        if (!isMigratedRuntimeStateKeyName(key.name)) continue
        val typedKey = key as Preferences.Key<Any>
        if (!mutable.contains(typedKey)) {
            mutable[typedKey] = value
        }
    }
    mutable[RUNTIME_STATE_MIGRATED_FROM_SETTINGS_V1_KEY] = true
    return mutable.toPreferences()
}

private class RuntimeStateLegacyMigration(
    private val appContext: Context,
) : DataMigration<Preferences> {
    override suspend fun shouldMigrate(currentData: Preferences): Boolean =
        shouldMigrateRuntimeStateFromSettings(currentData)

    override suspend fun migrate(currentData: Preferences): Preferences {
        val legacy = appContext.settingsDataStore.data.first()
        return copyRuntimeStateKeysFromSettings(legacy = legacy, current = currentData)
    }

    override suspend fun cleanUp() = Unit
}

/**
 * 独立运行态持久化存储：承接高频或自动写入的续播会话、导入断点、自适应学习计数、
 * 折叠屏铰链学习、悬浮按钮偏移与缓存清理时间戳，避免写入时触发 400+ 键主设置文件的
 * 整包序列化与全局设置订阅扇出。
 */
internal val Context.runtimeStateDataStore by preferencesDataStore(
    name = RUNTIME_STATE_PREFS_NAME,
    produceMigrations = { context ->
        listOf(RuntimeStateLegacyMigration(context.applicationContext))
    },
)

internal object RuntimeStateStore {
    private val keyLastAutoCacheClearAt = longPreferencesKey("last_auto_cache_clear_at")

    private val keyFoldableLearnedSwapDegrees = floatPreferencesKey("foldable_learned_swap_degrees")
    private val keyFoldableLearnedSwapSamples = intPreferencesKey("foldable_learned_swap_samples")
    private val keyFoldableSplitsLong = booleanPreferencesKey("foldable_splits_long")
    private val keyFoldableFormFactor = stringPreferencesKey("foldable_form_factor")
    private val keyFoldableImuPhysicalSide = intPreferencesKey("foldable_imu_physical_side")

    private val keyWeakNetworkPromptStrictness = intPreferencesKey("weak_network_prompt_strictness")
    private val keyWeakNetworkPromptConsecutiveNegative =
        intPreferencesKey("weak_network_prompt_consecutive_negative")
    private val keyWeakNetworkPromptAcceptedCount = intPreferencesKey("weak_network_prompt_accepted_count")
    private val keyWeakNetworkPromptDismissedCount = intPreferencesKey("weak_network_prompt_dismissed_count")
    private val keyWeakNetworkPromptIgnoredCount = intPreferencesKey("weak_network_prompt_ignored_count")
    private val keyWeakNetworkPromptCooldownUntil = longPreferencesKey("weak_network_prompt_cooldown_until")
    private val keyWeakNetworkPromptMobileStrictness =
        intPreferencesKey("weak_network_prompt_mobile_strictness")
    private val keyWeakNetworkPromptMobileConsecutiveNegative =
        intPreferencesKey("weak_network_prompt_mobile_consecutive_negative")
    private val keyWeakNetworkPromptMobileAcceptedCount =
        intPreferencesKey("weak_network_prompt_mobile_accepted_count")
    private val keyWeakNetworkPromptMobileDismissedCount =
        intPreferencesKey("weak_network_prompt_mobile_dismissed_count")
    private val keyWeakNetworkPromptMobileIgnoredCount =
        intPreferencesKey("weak_network_prompt_mobile_ignored_count")
    private val keyWeakNetworkPromptMobileCooldownUntil =
        longPreferencesKey("weak_network_prompt_mobile_cooldown_until")

    fun getWeakNetworkAdaptiveLearningState(context: Context): Flow<WeakNetworkAdaptiveState> =
        context.runtimeStateDataStore.data
            .map { prefs ->
                WeakNetworkAdaptiveState(
                    wifi = WeakNetworkLearningState(
                        strictnessScore = prefs[keyWeakNetworkPromptStrictness] ?: 0,
                        consecutiveNegativeCount = prefs[keyWeakNetworkPromptConsecutiveNegative] ?: 0,
                        acceptedCount = prefs[keyWeakNetworkPromptAcceptedCount] ?: 0,
                        dismissedCount = prefs[keyWeakNetworkPromptDismissedCount] ?: 0,
                        ignoredCount = prefs[keyWeakNetworkPromptIgnoredCount] ?: 0,
                        cooldownUntilEpochMs = prefs[keyWeakNetworkPromptCooldownUntil] ?: 0L,
                    ),
                    cellular = WeakNetworkLearningState(
                        strictnessScore = prefs[keyWeakNetworkPromptMobileStrictness] ?: 0,
                        consecutiveNegativeCount = prefs[keyWeakNetworkPromptMobileConsecutiveNegative] ?: 0,
                        acceptedCount = prefs[keyWeakNetworkPromptMobileAcceptedCount] ?: 0,
                        dismissedCount = prefs[keyWeakNetworkPromptMobileDismissedCount] ?: 0,
                        ignoredCount = prefs[keyWeakNetworkPromptMobileIgnoredCount] ?: 0,
                        cooldownUntilEpochMs = prefs[keyWeakNetworkPromptMobileCooldownUntil] ?: 0L,
                    ),
                )
            }
            .distinctUntilChanged()

    suspend fun clearWeakNetworkPromptCooldowns(context: Context) {
        context.runtimeStateDataStore.edit { prefs ->
            prefs[keyWeakNetworkPromptCooldownUntil] = 0L
            prefs[keyWeakNetworkPromptMobileCooldownUntil] = 0L
        }
    }

    suspend fun recordWeakNetworkPromptOutcome(
        context: Context,
        bucket: WeakNetworkBucket,
        outcome: WeakNetworkPromptOutcome,
        nowEpochMs: Long = System.currentTimeMillis(),
    ) {
        context.runtimeStateDataStore.edit { prefs ->
            when (bucket) {
                WeakNetworkBucket.WIFI -> {
                    val current = WeakNetworkLearningState(
                        strictnessScore = prefs[keyWeakNetworkPromptStrictness] ?: 0,
                        consecutiveNegativeCount = prefs[keyWeakNetworkPromptConsecutiveNegative] ?: 0,
                        acceptedCount = prefs[keyWeakNetworkPromptAcceptedCount] ?: 0,
                        dismissedCount = prefs[keyWeakNetworkPromptDismissedCount] ?: 0,
                        ignoredCount = prefs[keyWeakNetworkPromptIgnoredCount] ?: 0,
                        cooldownUntilEpochMs = prefs[keyWeakNetworkPromptCooldownUntil] ?: 0L,
                    )
                    val updated = updateWeakNetworkLearningState(
                        state = current,
                        outcome = outcome,
                        nowEpochMs = nowEpochMs,
                    )
                    prefs[keyWeakNetworkPromptStrictness] = updated.strictnessScore
                    prefs[keyWeakNetworkPromptConsecutiveNegative] = updated.consecutiveNegativeCount
                    prefs[keyWeakNetworkPromptAcceptedCount] = updated.acceptedCount
                    prefs[keyWeakNetworkPromptDismissedCount] = updated.dismissedCount
                    prefs[keyWeakNetworkPromptIgnoredCount] = updated.ignoredCount
                    prefs[keyWeakNetworkPromptCooldownUntil] = updated.cooldownUntilEpochMs
                }

                WeakNetworkBucket.CELLULAR -> {
                    val current = WeakNetworkLearningState(
                        strictnessScore = prefs[keyWeakNetworkPromptMobileStrictness] ?: 0,
                        consecutiveNegativeCount = prefs[keyWeakNetworkPromptMobileConsecutiveNegative] ?: 0,
                        acceptedCount = prefs[keyWeakNetworkPromptMobileAcceptedCount] ?: 0,
                        dismissedCount = prefs[keyWeakNetworkPromptMobileDismissedCount] ?: 0,
                        ignoredCount = prefs[keyWeakNetworkPromptMobileIgnoredCount] ?: 0,
                        cooldownUntilEpochMs = prefs[keyWeakNetworkPromptMobileCooldownUntil] ?: 0L,
                    )
                    val updated = updateWeakNetworkLearningState(
                        state = current,
                        outcome = outcome,
                        nowEpochMs = nowEpochMs,
                    )
                    prefs[keyWeakNetworkPromptMobileStrictness] = updated.strictnessScore
                    prefs[keyWeakNetworkPromptMobileConsecutiveNegative] = updated.consecutiveNegativeCount
                    prefs[keyWeakNetworkPromptMobileAcceptedCount] = updated.acceptedCount
                    prefs[keyWeakNetworkPromptMobileDismissedCount] = updated.dismissedCount
                    prefs[keyWeakNetworkPromptMobileIgnoredCount] = updated.ignoredCount
                    prefs[keyWeakNetworkPromptMobileCooldownUntil] = updated.cooldownUntilEpochMs
                }
            }
        }
    }

    suspend fun resetWeakNetworkPromptLearning(context: Context) {
        context.runtimeStateDataStore.edit { prefs ->
            prefs.remove(keyWeakNetworkPromptStrictness)
            prefs.remove(keyWeakNetworkPromptConsecutiveNegative)
            prefs.remove(keyWeakNetworkPromptAcceptedCount)
            prefs.remove(keyWeakNetworkPromptDismissedCount)
            prefs.remove(keyWeakNetworkPromptIgnoredCount)
            prefs.remove(keyWeakNetworkPromptCooldownUntil)
            prefs.remove(keyWeakNetworkPromptMobileStrictness)
            prefs.remove(keyWeakNetworkPromptMobileConsecutiveNegative)
            prefs.remove(keyWeakNetworkPromptMobileAcceptedCount)
            prefs.remove(keyWeakNetworkPromptMobileDismissedCount)
            prefs.remove(keyWeakNetworkPromptMobileIgnoredCount)
            prefs.remove(keyWeakNetworkPromptMobileCooldownUntil)
        }
    }

    fun getFoldableLearnedHingeProfile(context: Context): Flow<FoldableLearnedHingeProfile> =
        context.runtimeStateDataStore.data
            .map { preferences ->
                FoldableLearnedHingeProfile(
                    swapHingeDegrees = preferences[keyFoldableLearnedSwapDegrees]
                        ?: FOLDABLE_UNFOLD_DEFAULT_SWAP_DEGREES,
                    swapSamples = preferences[keyFoldableLearnedSwapSamples] ?: 0,
                    foldSplitsLong = preferences[keyFoldableSplitsLong],
                    formFactor = FoldableFormFactor.fromStorageValue(preferences[keyFoldableFormFactor]),
                    imuPhysicalSide = (preferences[keyFoldableImuPhysicalSide] ?: 0).coerceIn(-1, 1),
                )
            }
            .distinctUntilChanged()

    suspend fun saveFoldableLearnedHingeProfile(
        context: Context,
        profile: FoldableLearnedHingeProfile,
    ) {
        context.runtimeStateDataStore.edit { preferences ->
            preferences[keyFoldableLearnedSwapDegrees] = profile.swapHingeDegrees
            preferences[keyFoldableLearnedSwapSamples] = profile.swapSamples
            profile.foldSplitsLong?.let { splitsLong ->
                preferences[keyFoldableSplitsLong] = splitsLong
            }
            if (profile.formFactor != FoldableFormFactor.UNKNOWN) {
                preferences[keyFoldableFormFactor] = profile.formFactor.storageValue
            }
            if (profile.imuPhysicalSide != 0) {
                preferences[keyFoldableImuPhysicalSide] = profile.imuPhysicalSide.coerceIn(-1, 1)
            }
        }
    }

    suspend fun getLastAutoCacheClearAt(context: Context): Long =
        context.runtimeStateDataStore.data.first()[keyLastAutoCacheClearAt] ?: 0L

    suspend fun setLastAutoCacheClearAt(context: Context, timestamp: Long) {
        context.runtimeStateDataStore.edit { preferences ->
            preferences[keyLastAutoCacheClearAt] = timestamp.coerceAtLeast(0L)
        }
    }
}
