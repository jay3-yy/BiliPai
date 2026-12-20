package com.android.purebilibili.core.store

import androidx.datastore.core.DataMigration
import androidx.datastore.preferences.core.Preferences

// Device-wide preview credentials have no verified owner and cannot be assigned on first login.
private val legacyAssistantKeys = setOf(
    "settings_ai_endpoint", "settings_ai_model", "settings_ai_api_key", "settings_ai_revision",
)

internal fun Preferences.withoutLegacyAssistantConfig(): Preferences {
    val legacy = asMap().keys.filter { it.name in legacyAssistantKeys }
    if (legacy.isEmpty()) return this
    return toMutablePreferences().apply { legacy.forEach { remove(it) } }
}

internal object LegacyAssistantPreferences : DataMigration<Preferences> {
    override suspend fun shouldMigrate(currentData: Preferences) =
        currentData.asMap().keys.any { it.name in legacyAssistantKeys }

    override suspend fun migrate(currentData: Preferences) = currentData.withoutLegacyAssistantConfig()

    override suspend fun cleanUp() = Unit
}
