package com.android.purebilibili.core.store

import androidx.datastore.preferences.core.mutablePreferencesOf
import kotlin.test.Test
import kotlin.test.assertEquals

class ImportedSpeedGesturesTest {
    private val horizontal = SettingsManager.KEY_TWO_FINGER_HORIZONTAL_SPEED_ENABLED
    private val vertical = SettingsManager.KEY_TWO_FINGER_VERTICAL_SPEED_ENABLED

    @Test
    fun importingOneEnabledAxisReplacesTheOther() {
        val preferences = mutablePreferencesOf(vertical to true, horizontal to true)
        reconcileImportedSpeedGestures(preferences, listOf(horizontal.name))
        assertEquals(false, preferences[vertical])
        assertEquals(true, preferences[horizontal])
    }

    @Test
    fun conflictingProfileUsesTheSamePriorityAsThePlayerRegardlessOfImportOrder() {
        for (order in listOf(listOf(vertical.name, horizontal.name), listOf(horizontal.name, vertical.name))) {
            val preferences = mutablePreferencesOf(vertical to true, horizontal to true)
            reconcileImportedSpeedGestures(preferences, order)
            assertEquals(true, preferences[vertical])
            assertEquals(false, preferences[horizontal])
        }
    }
}
