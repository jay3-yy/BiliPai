package com.android.purebilibili.feature.settings

import android.content.Context
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.store.editSettingsAndCommitPrefs
import com.android.purebilibili.core.store.settingsDataStore
import com.android.purebilibili.core.theme.AppUiStyle

// 同一组互斥设置一起检查，只恢复实际改变的键。
internal class RecipeChange<T>(
    private val key: Preferences.Key<T>,
    private val old: T?,
    private val applied: T?,
) {
    val changed: Boolean get() = old != applied

    fun matches(current: Preferences) = current[key] == applied

    fun restore(current: MutablePreferences) {
        if (!changed) return
        if (old == null) current.remove(key) else current[key] = old
    }
}

internal class AppearanceUndo(
    val recipe: AppearanceSceneRecipe,
    private val changes: List<RecipeChange<*>>,
) {
    fun restore(current: MutablePreferences): Boolean {
        if (!changes.all { it.matches(current) }) return false
        changes.forEach { it.restore(current) }
        return true
    }
}

private fun <T> captureRecipeValue(
    key: Preferences.Key<T>,
    before: Preferences,
): (Preferences) -> RecipeChange<T> {
    val old = before[key]
    return { after -> RecipeChange(key, old, after[key]) }
}

private fun recipeKeys(recipe: AppearanceSceneRecipe): List<Preferences.Key<*>> = with(SettingsManager) {
    val colors = listOf(KEY_MD3_COLOR_SOURCE, KEY_DYNAMIC_COLOR)
    when (recipe) {
        AppearanceSceneRecipe.NATIVE_MD3 -> themePresentationKeys() + glassAndBlurKeys() + colors
        AppearanceSceneRecipe.FLUID_MIUIX -> themePresentationKeys() + glassAndBlurKeys()
        AppearanceSceneRecipe.LIQUID_GLASS -> glassAndBlurKeys() + colors
        AppearanceSceneRecipe.MIDNIGHT_AMOLED -> listOf(KEY_DARK_SCHEDULE_ENABLED, KEY_THEME_MODE, KEY_DARK_THEME_STYLE)
    }
}

internal fun applyAppearancePreferences(
    preferences: MutablePreferences,
    recipe: AppearanceSceneRecipe,
): AppearanceUndo? {
    val captures = recipeKeys(recipe).map { captureRecipeValue(it, preferences) }
    with(SettingsManager) {
        when (recipe) {
            AppearanceSceneRecipe.NATIVE_MD3 -> {
                updateThemePresentation(preferences, AppUiStyle.MATERIAL3, false)
                updateMd3ColorSelection(preferences, Md3ColorSource.FOLLOW_WALLPAPER)
            }
            AppearanceSceneRecipe.FLUID_MIUIX -> updateThemePresentation(preferences, AppUiStyle.MIUIX, false)
            AppearanceSceneRecipe.LIQUID_GLASS -> {
                updateLiquidGlassEnabled(preferences, true)
                updateMd3ColorSelection(preferences, Md3ColorSource.FOLLOW_WALLPAPER)
            }
            AppearanceSceneRecipe.MIDNIGHT_AMOLED -> {
                preferences[KEY_DARK_SCHEDULE_ENABLED] = false
                preferences[KEY_THEME_MODE] = AppThemeMode.DARK.value
                preferences[KEY_DARK_THEME_STYLE] = DarkThemeStyle.AMOLED.value
            }
        }
    }
    val changes = captures.map { it(preferences) }
    return if (changes.any { it.changed }) AppearanceUndo(recipe, changes) else null
}

internal suspend fun editAppearanceRecipe(
    context: Context,
    recipe: AppearanceSceneRecipe,
    edit: (MutablePreferences) -> Unit,
): Boolean {
    if (recipe != AppearanceSceneRecipe.MIDNIGHT_AMOLED) {
        context.settingsDataStore.edit { edit(it) }
        return true
    }

    // 启动缓存与定时深色沿用同一个串行写入器，夜间资源由 Activity 观察最终偏好后同步。
    var mode: Int? = null
    var style: Int? = null
    var scheduled = false
    return editSettingsAndCommitPrefs(
        context, "theme_cache",
        editSettings = {
            edit(this)
            mode = this[SettingsManager.KEY_THEME_MODE]
            style = this[SettingsManager.KEY_DARK_THEME_STYLE]
            scheduled = this[SettingsManager.KEY_DARK_SCHEDULE_ENABLED] == true
        },
        editPrefs = {
            putBoolean("dark_theme_schedule_enabled", scheduled)
            putInt("theme_mode", resolveThemeModePreference(mode ?: AppThemeMode.FOLLOW_SYSTEM.value).value)
            putInt("dark_theme_style", resolveDarkThemeStylePreference(style, mode).value)
        },
    )
}
