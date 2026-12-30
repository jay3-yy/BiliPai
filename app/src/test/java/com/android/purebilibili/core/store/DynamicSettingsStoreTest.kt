package com.android.purebilibili.core.store

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.mutablePreferencesOf
import com.android.purebilibili.core.store.home.DynamicSettingsStore
import com.android.purebilibili.core.store.home.dynamicCommentPreviewVisiblePreferencesKey
import com.android.purebilibili.core.store.home.dynamicUpListRedDotSinkPreferencesKey
import com.android.purebilibili.core.store.home.dynamicUpListShowSelfPreferencesKey
import com.android.purebilibili.core.store.home.dynamicUpUpdateRedDotVisiblePreferencesKey
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DynamicSettingsStoreTest {
    @Test
    fun commentPreviewDefaultsToHidden() {
        assertFalse(DynamicSettingsStore.resolveCommentPreviewVisible(mutablePreferencesOf()))
    }

    @Test
    fun unrelatedExistingPreferencesKeepCommentPreviewHidden() {
        val preferences = mutablePreferencesOf(
            booleanPreferencesKey("dynamic_image_preview_text_visible") to true,
        )

        assertFalse(DynamicSettingsStore.resolveCommentPreviewVisible(preferences))
    }

    @Test
    fun savedCommentPreviewChoiceIsRespected() {
        assertTrue(
            DynamicSettingsStore.resolveCommentPreviewVisible(
                mutablePreferencesOf(dynamicCommentPreviewVisiblePreferencesKey to true),
            ),
        )
        assertFalse(
            DynamicSettingsStore.resolveCommentPreviewVisible(
                mutablePreferencesOf(dynamicCommentPreviewVisiblePreferencesKey to false),
            ),
        )
    }

    @Test
    fun upUpdateRedDotDefaultsToVisible() {
        assertTrue(DynamicSettingsStore.resolveUpUpdateRedDotVisible(mutablePreferencesOf()))
        val unrelated = mutablePreferencesOf(
            booleanPreferencesKey("dynamic_up_list_visible") to false,
        )
        assertTrue(DynamicSettingsStore.resolveUpUpdateRedDotVisible(unrelated))
    }

    @Test
    fun upListRedDotSinkDefaultsToDisabled() {
        assertFalse(DynamicSettingsStore.resolveUpListRedDotSink(mutablePreferencesOf()))
    }

    @Test
    fun savedUpListRedDotSinkChoiceIsRespected() {
        assertTrue(
            DynamicSettingsStore.resolveUpListRedDotSink(
                mutablePreferencesOf(dynamicUpListRedDotSinkPreferencesKey to true),
            ),
        )
        assertFalse(
            DynamicSettingsStore.resolveUpListRedDotSink(
                mutablePreferencesOf(dynamicUpListRedDotSinkPreferencesKey to false),
            ),
        )
    }

    @Test
    fun savedUpUpdateRedDotChoiceIsRespected() {
        assertFalse(
            DynamicSettingsStore.resolveUpUpdateRedDotVisible(
                mutablePreferencesOf(dynamicUpUpdateRedDotVisiblePreferencesKey to false),
            ),
        )
        assertTrue(
            DynamicSettingsStore.resolveUpUpdateRedDotVisible(
                mutablePreferencesOf(dynamicUpUpdateRedDotVisiblePreferencesKey to true),
            ),
        )
    }

    @Test
    fun upListShowSelfDefaultsToVisibleAndRespectsSavedChoice() {
        assertTrue(DynamicSettingsStore.resolveUpListShowSelf(mutablePreferencesOf()))
        assertFalse(
            DynamicSettingsStore.resolveUpListShowSelf(
                mutablePreferencesOf(dynamicUpListShowSelfPreferencesKey to false),
            ),
        )
        assertTrue(
            DynamicSettingsStore.resolveUpListShowSelf(
                mutablePreferencesOf(dynamicUpListShowSelfPreferencesKey to true),
            ),
        )
    }
}
