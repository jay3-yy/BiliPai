package com.android.purebilibili.feature.plugin

import android.content.Context
import com.android.purebilibili.core.plugin.BuiltinPluginIds
import com.android.purebilibili.core.plugin.PluginStore
import com.android.purebilibili.data.repository.SponsorBlockRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val SponsorBlockConfigJson = Json { ignoreUnknownKeys = true }
private val SponsorBlockConfigMutex = Mutex()

internal fun sponsorBlockPlaybackConfigFlow(context: Context): Flow<SponsorBlockConfig?> =
    PluginStore.isEnabledFlow(context, BuiltinPluginIds.SPONSOR_BLOCK)
        .combine(PluginStore.getConfigJsonFlow(context, BuiltinPluginIds.SPONSOR_BLOCK)) { enabled, raw ->
            if (!enabled) null else {
                val config = raw?.let { SponsorBlockConfigJson.decodeFromString<SponsorBlockConfig>(it) }
                    ?: SponsorBlockConfig.default()
                config.normalized(generateUserId = false).also {
                    SponsorBlockRepository.syncFallbackServers(it.fallbackServerBaseUrls)
                }
            }
        }.distinctUntilChanged()

/** Serialize the full read/migrate/write cycle so every consumer shares one persisted identity. */
internal suspend fun loadSponsorBlockConfig(
    context: Context,
    current: SponsorBlockConfig? = null,
): SponsorBlockConfig = SponsorBlockConfigMutex.withLock {
    val raw = PluginStore.getConfigJson(context, BuiltinPluginIds.SPONSOR_BLOCK)
    val decoded = raw?.let { SponsorBlockConfigJson.decodeFromString<SponsorBlockConfig>(it) }
    val loaded = decoded ?: current ?: SponsorBlockConfig.default()
    val normalized = loaded.copy(
        userId = loaded.userId.ifBlank { current?.userId.orEmpty() },
    ).normalized()
    if (decoded == null || decoded.userId.isBlank()) {
        PluginStore.setConfigJson(
            context,
            BuiltinPluginIds.SPONSOR_BLOCK,
            SponsorBlockConfigJson.encodeToString(normalized),
        )
    }
    SponsorBlockRepository.syncFallbackServers(normalized.fallbackServerBaseUrls)
    normalized
}

internal data class SponsorBlockFeedBadgeConfig(
    val enabled: Boolean,
    val dataSourceMode: SponsorBlockDataSourceMode,
    val serverBaseUrl: String,
)

internal fun sponsorBlockFeedBadgeConfigFlow(context: Context): Flow<SponsorBlockFeedBadgeConfig> =
    PluginStore.getConfigJsonFlow(context, BuiltinPluginIds.SPONSOR_BLOCK).map { raw ->
        val config = (raw?.let { SponsorBlockConfigJson.decodeFromString<SponsorBlockConfig>(it) }
            ?: SponsorBlockConfig()).normalized(generateUserId = false)
        SponsorBlockRepository.syncFallbackServers(config.fallbackServerBaseUrls)
        SponsorBlockFeedBadgeConfig(
            enabled = config.feedBadgeEnabled,
            dataSourceMode = config.dataSourceMode,
            serverBaseUrl = config.serverBaseUrl,
        )
    }.distinctUntilChanged()
