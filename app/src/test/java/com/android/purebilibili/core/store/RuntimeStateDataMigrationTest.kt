package com.android.purebilibili.core.store

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.preferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RuntimeStateDataMigrationTest {

    @Test
    fun `copies runtime state and dynamic audio session keys without importing user settings`() {
        val offsetXKey = floatPreferencesKey("back_to_top_button_offset_x_dp")
        val strictnessKey = intPreferencesKey("weak_network_prompt_strictness")
        val cacheClearKey = longPreferencesKey("last_auto_cache_clear_at")
        val audioSessionKey = stringPreferencesKey("audio_last_session_v1_42")
        val unrelatedSettingKey = booleanPreferencesKey("danmaku_enabled")

        val legacy = preferencesOf(
            offsetXKey to 24f,
            strictnessKey to 3,
            cacheClearKey to 1_700_000_000_000L,
            audioSessionKey to """{"bvid":"BV1xx"}""",
            unrelatedSettingKey to false,
        )
        val migrated = copyRuntimeStateKeysFromSettings(
            legacy = legacy,
            current = preferencesOf(),
        )

        assertEquals(24f, migrated[offsetXKey])
        assertEquals(3, migrated[strictnessKey])
        assertEquals(1_700_000_000_000L, migrated[cacheClearKey])
        assertEquals("""{"bvid":"BV1xx"}""", migrated[audioSessionKey])
        assertNull(migrated[unrelatedSettingKey])
        assertTrue(migrated[RUNTIME_STATE_MIGRATED_FROM_SETTINGS_V1_KEY] == true)
        assertFalse(shouldMigrateRuntimeStateFromSettings(migrated))
    }

    @Test
    fun `preserves existing runtime values and skips migration once sentinel is present`() {
        val offsetXKey = floatPreferencesKey("back_to_top_button_offset_x_dp")
        val offsetYKey = floatPreferencesKey("back_to_top_button_offset_y_dp")

        val current = preferencesOf(offsetXKey to 99f)
        assertTrue(shouldMigrateRuntimeStateFromSettings(current))

        val migrated = copyRuntimeStateKeysFromSettings(
            legacy = preferencesOf(offsetXKey to 12f, offsetYKey to 34f),
            current = current,
        )

        assertEquals(99f, migrated[offsetXKey])
        assertEquals(34f, migrated[offsetYKey])
        assertFalse(shouldMigrateRuntimeStateFromSettings(migrated))
    }
}
