package com.android.purebilibili.core.store.danmaku

import android.content.Context
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.android.purebilibili.core.coroutines.AppScope
import com.android.purebilibili.core.store.DanmakuPanelWidthMode
import com.android.purebilibili.core.store.DanmakuSettings
import com.android.purebilibili.core.store.DanmakuSettingsScope
import com.android.purebilibili.core.store.PortraitDanmakuDisplayAreaMode
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.store.normalizeDanmakuDisplayArea
import com.android.purebilibili.core.store.normalizeDanmakuFontScale
import com.android.purebilibili.core.store.normalizeDanmakuFullscreenPanelWidthMode
import com.android.purebilibili.core.store.settingsDataStore
import com.android.purebilibili.core.util.Logger
import com.android.purebilibili.feature.video.danmaku.DANMAKU_DEFAULT_OPACITY
import com.android.purebilibili.feature.video.danmaku.normalizeDanmakuOpacity
import com.android.purebilibili.feature.video.danmaku.parseDanmakuBlockRules
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

/**
 * 弹幕设置独立领域存储：承接分作用域（竖屏/横屏）弹幕键、默认值规范化与全部读写流。
 * [com.android.purebilibili.core.store.SettingsManager] 仅保留薄委托入口与导出键引用。
 */
const val DANMAKU_TEXT_COLOR_AUTO_CONTRAST = 1

object DanmakuSettingsStore {
    // ==========  弹幕设置 ==========
    private val cachedSettings = ConcurrentHashMap<DanmakuSettingsScope, DanmakuSettings>()
    private var cacheObserver: Job? = null

    fun getCachedDanmakuSettings(scope: DanmakuSettingsScope): DanmakuSettings? =
        cachedSettings[scope]

    @Synchronized
    fun startDanmakuSettingsCache(context: Context) {
        if (cacheObserver?.isActive == true) return
        val appContext = context.applicationContext
        cacheObserver = AppScope.ioScope.launch {
            appContext.settingsDataStore.data
                .catch { error ->
                    if (error !is IOException) throw error
                    Logger.w("DanmakuSettingsCache", "读取弹幕设置失败，继续使用可用配置", error)
                    emit(emptyPreferences())
                }
                .collect { preferences ->
                    DanmakuSettingsScope.entries.forEach { scope ->
                        cachedSettings[scope] = mapDanmakuSettingsFromPreferences(preferences, scope)
                    }
                }
        }
    }
    
    private const val DANMAKU_DEFAULTS_VERSION = 6
    private const val DEFAULT_DANMAKU_OPACITY = DANMAKU_DEFAULT_OPACITY
    private const val DEFAULT_DANMAKU_FONT_SCALE =
        com.android.purebilibili.feature.video.danmaku.DANMAKU_DEFAULT_FONT_SCALE
    private const val DEFAULT_DANMAKU_SPEED =
        com.android.purebilibili.feature.video.danmaku.DANMAKU_DEFAULT_SPEED
    private const val DEFAULT_DANMAKU_AREA =
        com.android.purebilibili.feature.video.danmaku.DANMAKU_DEFAULT_DISPLAY_AREA
    private const val DEFAULT_DANMAKU_FONT_WEIGHT =
        com.android.purebilibili.feature.video.danmaku.DANMAKU_DEFAULT_FONT_WEIGHT
    private const val DEFAULT_DANMAKU_STROKE_WIDTH =
        com.android.purebilibili.feature.video.danmaku.DANMAKU_DEFAULT_STROKE_WIDTH
    private const val DEFAULT_DANMAKU_LINE_HEIGHT =
        com.android.purebilibili.feature.video.danmaku.DANMAKU_DEFAULT_LINE_HEIGHT
    private const val DEFAULT_DANMAKU_SCROLL_DURATION_SECONDS =
        com.android.purebilibili.feature.video.danmaku.DANMAKU_DEFAULT_SCROLL_DURATION_SECONDS
    private const val DEFAULT_DANMAKU_STATIC_DURATION_SECONDS =
        com.android.purebilibili.feature.video.danmaku.DANMAKU_DEFAULT_STATIC_DURATION_SECONDS
    private const val DEFAULT_DANMAKU_DUPLICATE_MERGE_WINDOW_MS =
        com.android.purebilibili.feature.video.danmaku.DANMAKU_DEFAULT_DUPLICATE_MERGE_WINDOW_MS
    private const val DEFAULT_DANMAKU_DUPLICATE_MERGE_COUNT_THRESHOLD =
        com.android.purebilibili.feature.video.danmaku.DANMAKU_DEFAULT_DUPLICATE_MERGE_COUNT_THRESHOLD

    private fun normalizeDanmakuFontWeight(value: Int?): Int {
        return (value ?: DEFAULT_DANMAKU_FONT_WEIGHT).coerceIn(1, 9)
    }

    private fun normalizeDanmakuStrokeWidth(value: Float?): Float {
        val raw = value ?: DEFAULT_DANMAKU_STROKE_WIDTH
        if (!raw.isFinite()) return DEFAULT_DANMAKU_STROKE_WIDTH
        return raw.coerceIn(0f, 5f)
    }

    private fun normalizeDanmakuTextColor(value: Int?): Int = when {
        value == null || value == 0 -> 0
        value == DANMAKU_TEXT_COLOR_AUTO_CONTRAST -> DANMAKU_TEXT_COLOR_AUTO_CONTRAST
        else -> value or 0xFF000000.toInt()
    }

    private fun normalizeDanmakuLineHeight(value: Float?): Float {
        val raw = value ?: DEFAULT_DANMAKU_LINE_HEIGHT
        if (!raw.isFinite()) return DEFAULT_DANMAKU_LINE_HEIGHT
        return raw.coerceIn(1.0f, 3.0f)
    }

    private fun normalizeDanmakuScrollDurationSeconds(value: Float?): Float {
        val raw = value ?: DEFAULT_DANMAKU_SCROLL_DURATION_SECONDS
        if (!raw.isFinite()) return DEFAULT_DANMAKU_SCROLL_DURATION_SECONDS
        return raw.coerceIn(1.0f, 50.0f)
    }

    private fun normalizeDanmakuStaticDurationSeconds(value: Float?): Float {
        val raw = value ?: DEFAULT_DANMAKU_STATIC_DURATION_SECONDS
        if (!raw.isFinite()) return DEFAULT_DANMAKU_STATIC_DURATION_SECONDS
        return raw.coerceIn(1.0f, 50.0f)
    }

    private fun normalizeDanmakuDuplicateMergeWindowMs(value: Int?): Int {
        val raw = value ?: DEFAULT_DANMAKU_DUPLICATE_MERGE_WINDOW_MS
        return raw.coerceIn(1_000, 15_000)
    }

    private fun normalizeDanmakuDuplicateMergeCountThreshold(value: Int?): Int {
        val raw = value ?: DEFAULT_DANMAKU_DUPLICATE_MERGE_COUNT_THRESHOLD
        return raw.coerceIn(2, 10)
    }

    private fun buildScopedDanmakuKeyName(
        scope: DanmakuSettingsScope,
        suffix: String
    ): String {
        // Keep the existing fullscreen values authoritative across playback modes.
        val shared = suffix == "enabled" ||
            suffix == "line_height" || suffix == "area" ||
            suffix == "text_color" || suffix == "font_weight" || suffix == "stroke_width"
        val prefix = if (shared) DanmakuSettingsScope.LANDSCAPE.keyPrefix else scope.keyPrefix
        return "danmaku_${prefix}_$suffix"
    }
    
    internal val KEY_DANMAKU_ENABLED = booleanPreferencesKey("danmaku_enabled")
    internal val KEY_DANMAKU_OPACITY = floatPreferencesKey("danmaku_opacity")
    internal val KEY_DANMAKU_FONT_SCALE = floatPreferencesKey("danmaku_font_scale")
    internal val KEY_DANMAKU_SPEED = floatPreferencesKey("danmaku_speed")
    internal val KEY_DANMAKU_AREA = floatPreferencesKey("danmaku_area")
    internal val KEY_DANMAKU_FONT_WEIGHT = intPreferencesKey("danmaku_font_weight")
    internal val KEY_DANMAKU_STROKE_WIDTH = floatPreferencesKey("danmaku_stroke_width")
    internal val KEY_DANMAKU_DARK_BG_ADAPTIVE_STROKE = booleanPreferencesKey("danmaku_dark_bg_adaptive_stroke")
    internal val KEY_DANMAKU_TEXT_COLOR = intPreferencesKey("danmaku_text_color")
    internal val KEY_DANMAKU_LINE_HEIGHT = floatPreferencesKey("danmaku_line_height")
    internal val KEY_DANMAKU_SCROLL_DURATION_SECONDS =
        floatPreferencesKey("danmaku_scroll_duration_seconds")
    internal val KEY_DANMAKU_STATIC_DURATION_SECONDS =
        floatPreferencesKey("danmaku_static_duration_seconds")
    internal val KEY_DANMAKU_SCROLL_FIXED_VELOCITY =
        booleanPreferencesKey("danmaku_scroll_fixed_velocity")
    internal val KEY_DANMAKU_STATIC_TO_SCROLL =
        booleanPreferencesKey("danmaku_static_to_scroll")
    internal val KEY_DANMAKU_MASSIVE_MODE = booleanPreferencesKey("danmaku_massive_mode")
    internal val KEY_DANMAKU_ALLOW_SCROLL = booleanPreferencesKey("danmaku_allow_scroll")
    internal val KEY_DANMAKU_ALLOW_TOP = booleanPreferencesKey("danmaku_allow_top")
    internal val KEY_DANMAKU_ALLOW_BOTTOM = booleanPreferencesKey("danmaku_allow_bottom")
    internal val KEY_DANMAKU_ALLOW_COLORFUL = booleanPreferencesKey("danmaku_allow_colorful")
    internal val KEY_DANMAKU_ALLOW_SPECIAL = booleanPreferencesKey("danmaku_allow_special")
    internal val KEY_DANMAKU_TAP_INTERACTION_ENABLED = booleanPreferencesKey("danmaku_tap_interaction_enabled")
    internal val KEY_DANMAKU_BLOCK_ATTENTION_COMMANDS =
        booleanPreferencesKey("danmaku_block_attention_commands")
    internal val KEY_DANMAKU_SMART_OCCLUSION = booleanPreferencesKey("danmaku_smart_occlusion")
    internal val KEY_DANMAKU_WEIGHT_FILTER_LEVEL = intPreferencesKey("danmaku_weight_filter_level")
    internal val KEY_DANMAKU_FULLSCREEN_PANEL_WIDTH_MODE =
        intPreferencesKey("danmaku_fullscreen_panel_width_mode")
    internal val KEY_DANMAKU_BLOCK_RULES = stringPreferencesKey("danmaku_block_rules")
    internal val KEY_DANMAKU_MERGE_DUPLICATES = booleanPreferencesKey("danmaku_merge_duplicates")
    internal val KEY_DANMAKU_DUPLICATE_MERGE_WINDOW_MS =
        intPreferencesKey("danmaku_duplicate_merge_window_ms")
    internal val KEY_DANMAKU_DUPLICATE_MERGE_COUNT_THRESHOLD =
        intPreferencesKey("danmaku_duplicate_merge_count_threshold")
    internal val KEY_DANMAKU_SEND_COLOR = intPreferencesKey("danmaku_send_color")
    internal val KEY_DANMAKU_SEND_MODE = intPreferencesKey("danmaku_send_mode")
    internal val KEY_DANMAKU_SEND_FONT_SIZE = intPreferencesKey("danmaku_send_font_size")
    internal val KEY_DANMAKU_DEFAULTS_VERSION = intPreferencesKey("danmaku_defaults_version")

    private fun keyDanmakuEnabled(scope: DanmakuSettingsScope) =
        booleanPreferencesKey(buildScopedDanmakuKeyName(scope, "enabled"))
    private fun keyDanmakuOpacity(scope: DanmakuSettingsScope) =
        floatPreferencesKey(buildScopedDanmakuKeyName(scope, "opacity"))
    private fun keyDanmakuFontScale(scope: DanmakuSettingsScope) =
        floatPreferencesKey(buildScopedDanmakuKeyName(scope, "font_scale"))
    private fun keyDanmakuSpeed(scope: DanmakuSettingsScope) =
        floatPreferencesKey(buildScopedDanmakuKeyName(scope, "speed"))
    private fun keyDanmakuArea(scope: DanmakuSettingsScope) =
        floatPreferencesKey(buildScopedDanmakuKeyName(scope, "area"))
    private fun keyDanmakuPortraitDisplayAreaMode() =
        intPreferencesKey(
            buildScopedDanmakuKeyName(DanmakuSettingsScope.PORTRAIT, "display_area_mode")
        )
    private fun keyDanmakuFontWeight(scope: DanmakuSettingsScope) =
        intPreferencesKey(buildScopedDanmakuKeyName(scope, "font_weight"))
    private fun keyDanmakuLegacyPortraitFontWeight() =
        intPreferencesKey("danmaku_${DanmakuSettingsScope.PORTRAIT.keyPrefix}_font_weight")
    private fun keyDanmakuStrokeWidth(scope: DanmakuSettingsScope) =
        floatPreferencesKey(buildScopedDanmakuKeyName(scope, "stroke_width"))
    private fun keyDanmakuLegacyPortraitStrokeWidth() =
        floatPreferencesKey("danmaku_${DanmakuSettingsScope.PORTRAIT.keyPrefix}_stroke_width")
    private fun keyDanmakuTextColor(scope: DanmakuSettingsScope) =
        intPreferencesKey(buildScopedDanmakuKeyName(scope, "text_color"))
    private fun keyDanmakuLegacyPortraitTextColor() =
        intPreferencesKey("danmaku_${DanmakuSettingsScope.PORTRAIT.keyPrefix}_text_color")
    private fun keyDanmakuLineHeight(scope: DanmakuSettingsScope) =
        floatPreferencesKey(buildScopedDanmakuKeyName(scope, "line_height"))
    private fun keyDanmakuScrollDurationSeconds(scope: DanmakuSettingsScope) =
        floatPreferencesKey(buildScopedDanmakuKeyName(scope, "scroll_duration_seconds"))
    private fun keyDanmakuLegacyPortraitEnabled() =
        booleanPreferencesKey("danmaku_portrait_enabled")
    private fun keyDanmakuLegacyPortraitLineHeight() =
        floatPreferencesKey("danmaku_portrait_line_height")
    private fun keyDanmakuLegacyPortraitArea() =
        floatPreferencesKey("danmaku_portrait_area")

    private fun <T> readSharedDanmakuPreference(
        preferences: Preferences,
        scopeKey: Preferences.Key<T>,
        legacyPortraitKey: Preferences.Key<T>,
        legacyKey: Preferences.Key<T>,
        defaultValue: T
    ): T {
        return preferences[scopeKey]
            ?: preferences[legacyPortraitKey]
            ?: preferences[legacyKey]
            ?: defaultValue
    }

    private fun oppositeDanmakuScope(scope: DanmakuSettingsScope): DanmakuSettingsScope =
        if (scope == DanmakuSettingsScope.PORTRAIT) DanmakuSettingsScope.LANDSCAPE
        else DanmakuSettingsScope.PORTRAIT

    private fun readDanmakuOpacity(preferences: Preferences, scope: DanmakuSettingsScope): Float =
        normalizeDanmakuOpacity(
            preferences[keyDanmakuOpacity(scope)]
                ?: preferences[keyDanmakuOpacity(oppositeDanmakuScope(scope))]
                ?: preferences[KEY_DANMAKU_OPACITY]
        )

    private fun readDanmakuFontScale(preferences: Preferences, scope: DanmakuSettingsScope): Float =
        normalizeDanmakuFontScale(
            preferences[keyDanmakuFontScale(scope)]
                ?: preferences[keyDanmakuFontScale(oppositeDanmakuScope(scope))]
                ?: preferences[KEY_DANMAKU_FONT_SCALE]
                ?: DEFAULT_DANMAKU_FONT_SCALE
        )

    internal fun updateDanmakuFontScalePreferences(
        preferences: MutablePreferences,
        value: Float,
        scope: DanmakuSettingsScope,
    ) {
        // Old installs may only have a shared/fullscreen value. Freeze the other
        // orientation's effective value before changing this one, in the same edit.
        val oppositeScope = oppositeDanmakuScope(scope)
        val oppositeKey = keyDanmakuFontScale(oppositeScope)
        if (preferences[oppositeKey] == null) {
            preferences[oppositeKey] = readDanmakuFontScale(preferences, oppositeScope)
        }
        preferences[keyDanmakuFontScale(scope)] = normalizeDanmakuFontScale(value)
    }

    private fun keyDanmakuStaticDurationSeconds(scope: DanmakuSettingsScope) =
        floatPreferencesKey(buildScopedDanmakuKeyName(scope, "static_duration_seconds"))
    private fun keyDanmakuScrollFixedVelocity(scope: DanmakuSettingsScope) =
        booleanPreferencesKey(buildScopedDanmakuKeyName(scope, "scroll_fixed_velocity"))
    private fun keyDanmakuStaticToScroll(scope: DanmakuSettingsScope) =
        booleanPreferencesKey(buildScopedDanmakuKeyName(scope, "static_to_scroll"))
    private fun keyDanmakuMassiveMode(scope: DanmakuSettingsScope) =
        booleanPreferencesKey(buildScopedDanmakuKeyName(scope, "massive_mode"))
    private fun keyDanmakuAllowScroll(scope: DanmakuSettingsScope) =
        booleanPreferencesKey(buildScopedDanmakuKeyName(scope, "allow_scroll"))
    private fun keyDanmakuAllowTop(scope: DanmakuSettingsScope) =
        booleanPreferencesKey(buildScopedDanmakuKeyName(scope, "allow_top"))
    private fun keyDanmakuAllowBottom(scope: DanmakuSettingsScope) =
        booleanPreferencesKey(buildScopedDanmakuKeyName(scope, "allow_bottom"))
    private fun keyDanmakuAllowColorful(scope: DanmakuSettingsScope) =
        booleanPreferencesKey(buildScopedDanmakuKeyName(scope, "allow_colorful"))
    private fun keyDanmakuAllowSpecial(scope: DanmakuSettingsScope) =
        booleanPreferencesKey(buildScopedDanmakuKeyName(scope, "allow_special"))

    private fun keyDanmakuSmartOcclusion(scope: DanmakuSettingsScope) =
        booleanPreferencesKey(buildScopedDanmakuKeyName(scope, "smart_occlusion"))

    private fun readDanmakuSmartOcclusion(preferences: Preferences): Boolean {
        val shared = preferences[KEY_DANMAKU_SMART_OCCLUSION] ?: false
        val nonFullscreen = preferences[keyDanmakuSmartOcclusion(DanmakuSettingsScope.PORTRAIT)]
        val fullscreen = preferences[keyDanmakuSmartOcclusion(DanmakuSettingsScope.LANDSCAPE)]
        // Preserve an existing opt-in when merging the two former playback profiles.
        return (nonFullscreen ?: shared) || (fullscreen ?: shared)
    }

    private fun keyDanmakuBlockRules(scope: DanmakuSettingsScope) =
        stringPreferencesKey(buildScopedDanmakuKeyName(scope, "block_rules"))
    private fun keyDanmakuMergeDuplicates(scope: DanmakuSettingsScope) =
        booleanPreferencesKey(buildScopedDanmakuKeyName(scope, "merge_duplicates"))
    private fun keyDanmakuDuplicateMergeWindowMs(scope: DanmakuSettingsScope) =
        intPreferencesKey(buildScopedDanmakuKeyName(scope, "duplicate_merge_window_ms"))
    private fun keyDanmakuDuplicateMergeCountThreshold(scope: DanmakuSettingsScope) =
        intPreferencesKey(buildScopedDanmakuKeyName(scope, "duplicate_merge_count_threshold"))

    private fun <T> readScopedDanmakuPreference(
        preferences: Preferences,
        scopeKey: Preferences.Key<T>,
        legacyKey: Preferences.Key<T>,
        defaultValue: T
    ): T {
        return preferences[scopeKey] ?: preferences[legacyKey] ?: defaultValue
    }

    internal fun mapDanmakuSettingsFromPreferences(
        preferences: Preferences,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ): DanmakuSettings {
        val blockRulesRaw = readScopedDanmakuPreference(
            preferences = preferences,
            scopeKey = keyDanmakuBlockRules(scope),
            legacyKey = KEY_DANMAKU_BLOCK_RULES,
            defaultValue = ""
        )
        return DanmakuSettings(
            enabled = readDanmakuEnabled(preferences, scope),
            opacity = readDanmakuOpacity(preferences, scope),
            fontScale = readDanmakuFontScale(preferences, scope),
            speed = readScopedDanmakuPreference(
                preferences = preferences,
                scopeKey = keyDanmakuSpeed(scope),
                legacyKey = KEY_DANMAKU_SPEED,
                defaultValue = DEFAULT_DANMAKU_SPEED
            ),
            displayArea = normalizeDanmakuDisplayArea(
                readSharedDanmakuPreference(
                    preferences = preferences,
                    scopeKey = keyDanmakuArea(scope),
                    legacyPortraitKey = keyDanmakuLegacyPortraitArea(),
                    legacyKey = KEY_DANMAKU_AREA,
                    defaultValue = DEFAULT_DANMAKU_AREA
                )
            ),
            fontWeight = normalizeDanmakuFontWeight(
                readSharedDanmakuPreference(
                    preferences = preferences,
                    scopeKey = keyDanmakuFontWeight(scope),
                    legacyPortraitKey = keyDanmakuLegacyPortraitFontWeight(),
                    legacyKey = KEY_DANMAKU_FONT_WEIGHT,
                    defaultValue = DEFAULT_DANMAKU_FONT_WEIGHT
                )
            ),
            strokeWidth = normalizeDanmakuStrokeWidth(
                readSharedDanmakuPreference(
                    preferences = preferences,
                    scopeKey = keyDanmakuStrokeWidth(scope),
                    legacyPortraitKey = keyDanmakuLegacyPortraitStrokeWidth(),
                    legacyKey = KEY_DANMAKU_STROKE_WIDTH,
                    defaultValue = DEFAULT_DANMAKU_STROKE_WIDTH
                )
            ),
            darkBgAdaptiveStroke = preferences[KEY_DANMAKU_DARK_BG_ADAPTIVE_STROKE] ?: false,
            textColor = normalizeDanmakuTextColor(
                readSharedDanmakuPreference(
                    preferences = preferences,
                    scopeKey = keyDanmakuTextColor(scope),
                    legacyPortraitKey = keyDanmakuLegacyPortraitTextColor(),
                    legacyKey = KEY_DANMAKU_TEXT_COLOR,
                    defaultValue = 0
                )
            ),
            lineHeight = normalizeDanmakuLineHeight(
                readSharedDanmakuPreference(
                    preferences = preferences,
                    scopeKey = keyDanmakuLineHeight(scope),
                    legacyPortraitKey = keyDanmakuLegacyPortraitLineHeight(),
                    legacyKey = KEY_DANMAKU_LINE_HEIGHT,
                    defaultValue = DEFAULT_DANMAKU_LINE_HEIGHT
                )
            ),
            scrollDurationSeconds = normalizeDanmakuScrollDurationSeconds(
                readScopedDanmakuPreference(
                    preferences = preferences,
                    scopeKey = keyDanmakuScrollDurationSeconds(scope),
                    legacyKey = KEY_DANMAKU_SCROLL_DURATION_SECONDS,
                    defaultValue = DEFAULT_DANMAKU_SCROLL_DURATION_SECONDS
                )
            ),
            staticDurationSeconds = normalizeDanmakuStaticDurationSeconds(
                readScopedDanmakuPreference(
                    preferences = preferences,
                    scopeKey = keyDanmakuStaticDurationSeconds(scope),
                    legacyKey = KEY_DANMAKU_STATIC_DURATION_SECONDS,
                    defaultValue = DEFAULT_DANMAKU_STATIC_DURATION_SECONDS
                )
            ),
            scrollFixedVelocity = readScopedDanmakuPreference(
                preferences = preferences,
                scopeKey = keyDanmakuScrollFixedVelocity(scope),
                legacyKey = KEY_DANMAKU_SCROLL_FIXED_VELOCITY,
                defaultValue = false
            ),
            staticDanmakuToScroll = readScopedDanmakuPreference(
                preferences = preferences,
                scopeKey = keyDanmakuStaticToScroll(scope),
                legacyKey = KEY_DANMAKU_STATIC_TO_SCROLL,
                defaultValue = false
            ),
            massiveMode = readScopedDanmakuPreference(
                preferences = preferences,
                scopeKey = keyDanmakuMassiveMode(scope),
                legacyKey = KEY_DANMAKU_MASSIVE_MODE,
                defaultValue = false
            ),
            mergeDuplicates = readScopedDanmakuPreference(
                preferences = preferences,
                scopeKey = keyDanmakuMergeDuplicates(scope),
                legacyKey = KEY_DANMAKU_MERGE_DUPLICATES,
                defaultValue = true
            ),
            duplicateMergeWindowMs = normalizeDanmakuDuplicateMergeWindowMs(
                readScopedDanmakuPreference(
                    preferences = preferences,
                    scopeKey = keyDanmakuDuplicateMergeWindowMs(scope),
                    legacyKey = KEY_DANMAKU_DUPLICATE_MERGE_WINDOW_MS,
                    defaultValue = DEFAULT_DANMAKU_DUPLICATE_MERGE_WINDOW_MS
                )
            ),
            duplicateMergeCountThreshold = normalizeDanmakuDuplicateMergeCountThreshold(
                readScopedDanmakuPreference(
                    preferences = preferences,
                    scopeKey = keyDanmakuDuplicateMergeCountThreshold(scope),
                    legacyKey = KEY_DANMAKU_DUPLICATE_MERGE_COUNT_THRESHOLD,
                    defaultValue = DEFAULT_DANMAKU_DUPLICATE_MERGE_COUNT_THRESHOLD
                )
            ),
            duplicateSuppressThreshold = (preferences[KEY_DANMAKU_DUPLICATE_SUPPRESS_THRESHOLD] ?: 0).coerceIn(0, 20),
            allowScroll = readScopedDanmakuPreference(
                preferences = preferences,
                scopeKey = keyDanmakuAllowScroll(scope),
                legacyKey = KEY_DANMAKU_ALLOW_SCROLL,
                defaultValue = true
            ),
            allowTop = readScopedDanmakuPreference(
                preferences = preferences,
                scopeKey = keyDanmakuAllowTop(scope),
                legacyKey = KEY_DANMAKU_ALLOW_TOP,
                defaultValue = true
            ),
            allowBottom = readScopedDanmakuPreference(
                preferences = preferences,
                scopeKey = keyDanmakuAllowBottom(scope),
                legacyKey = KEY_DANMAKU_ALLOW_BOTTOM,
                defaultValue = true
            ),
            allowColorful = readScopedDanmakuPreference(
                preferences = preferences,
                scopeKey = keyDanmakuAllowColorful(scope),
                legacyKey = KEY_DANMAKU_ALLOW_COLORFUL,
                defaultValue = true
            ),
            allowSpecial = readScopedDanmakuPreference(
                preferences = preferences,
                scopeKey = keyDanmakuAllowSpecial(scope),
                legacyKey = KEY_DANMAKU_ALLOW_SPECIAL,
                defaultValue = true
            ),
            weightFilterLevel = (preferences[KEY_DANMAKU_WEIGHT_FILTER_LEVEL] ?: 0).coerceIn(0, 11),
            tapInteractionEnabled = preferences[KEY_DANMAKU_TAP_INTERACTION_ENABLED] ?: true,
            hideInteractiveCommands = preferences[KEY_DANMAKU_BLOCK_ATTENTION_COMMANDS] ?: false,
            blockAttentionCommands = preferences[KEY_DANMAKU_BLOCK_ATTENTION_COMMANDS] ?: false,
            smartOcclusion = readDanmakuSmartOcclusion(preferences),
            // Profiles distinguish inline/fullscreen; this option is still portrait-only
            // at the renderer, so preserve it for portrait fullscreen's shared profile.
            portraitDisplayAreaMode = PortraitDanmakuDisplayAreaMode.fromValue(
                preferences[keyDanmakuPortraitDisplayAreaMode()]
                    ?: PortraitDanmakuDisplayAreaMode.SCREEN_TOP.value
            ),
            fullscreenPanelWidthMode = normalizeDanmakuFullscreenPanelWidthMode(
                DanmakuPanelWidthMode.fromValue(
                    preferences[KEY_DANMAKU_FULLSCREEN_PANEL_WIDTH_MODE]
                        ?: DanmakuPanelWidthMode.THIRD.value
                )
            ),
            blockRulesRaw = blockRulesRaw,
            blockRules = parseDanmakuBlockRules(blockRulesRaw)
        )
    }

    fun getDanmakuSettings(
        context: Context,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ): Flow<DanmakuSettings> {
        return context.settingsDataStore.data
            .map { preferences -> mapDanmakuSettingsFromPreferences(preferences, scope) }
            .distinctUntilChanged()
            .onEach { settings -> cachedSettings[scope] = settings }
    }
    
    // --- 弹幕开关 ---
    fun getDanmakuEnabled(
        context: Context,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ): Flow<Boolean> = context.settingsDataStore.data
        .map { readDanmakuEnabled(it, scope) }.distinctUntilChanged()

    internal fun readDanmakuEnabled(preferences: Preferences, scope: DanmakuSettingsScope): Boolean =
        readSharedDanmakuPreference(
            preferences = preferences,
            scopeKey = keyDanmakuEnabled(scope),
            legacyPortraitKey = keyDanmakuLegacyPortraitEnabled(),
            legacyKey = KEY_DANMAKU_ENABLED,
            defaultValue = true,
        )

    suspend fun setDanmakuEnabled(
        context: Context,
        value: Boolean,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ) {
        context.settingsDataStore.edit { preferences ->
            preferences[keyDanmakuEnabled(scope)] = value
        }
    }
    
    // 未单独设置的播放模式沿用另一模式的不透明度。
    fun getDanmakuOpacity(
        context: Context,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ): Flow<Float> = context.settingsDataStore.data
        .map { preferences -> readDanmakuOpacity(preferences, scope) }.distinctUntilChanged()

    suspend fun setDanmakuOpacity(
        context: Context,
        value: Float,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ) {
        context.settingsDataStore.edit { preferences ->
            preferences[keyDanmakuOpacity(scope)] = normalizeDanmakuOpacity(value)
        }
    }

    /** 提交滑块后立即入队，切换播放器宿主时继续完成写入。 */
    internal fun saveDanmakuOpacity(context: Context, value: Float, scope: DanmakuSettingsScope) {
        val appContext = context.applicationContext
        SettingsManager.preferenceWriteScope.launch(start = CoroutineStart.UNDISPATCHED) {
            setDanmakuOpacity(appContext, value, scope)
        }
    }
    
    // --- 弹幕字体大小 (0.3 ~ 2.0, 默认 1.0) ---
    fun getDanmakuFontScale(
        context: Context,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ): Flow<Float> = context.settingsDataStore.data
        .map { preferences ->
            readDanmakuFontScale(preferences, scope)
        }.distinctUntilChanged()

    suspend fun setDanmakuFontScale(
        context: Context,
        value: Float,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ) {
        context.settingsDataStore.edit { preferences ->
            updateDanmakuFontScalePreferences(preferences, value, scope)
        }
    }
    
    // --- 弹幕速度 (0.5 ~ 3.0, 默认 1.0 适中) ---
    fun getDanmakuSpeed(
        context: Context,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ): Flow<Float> = context.settingsDataStore.data
        .map { preferences ->
            readScopedDanmakuPreference(
                preferences = preferences,
                scopeKey = keyDanmakuSpeed(scope),
                legacyKey = KEY_DANMAKU_SPEED,
                defaultValue = DEFAULT_DANMAKU_SPEED
            )
        }.distinctUntilChanged()

    suspend fun setDanmakuSpeed(
        context: Context,
        value: Float,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ) {
        context.settingsDataStore.edit { preferences ->
            preferences[keyDanmakuSpeed(scope)] = value.coerceIn(0.5f, 3.0f)
        }
    }
    
    // --- 弹幕显示区域 (1/8 至全屏，每档增加 1/8，默认 0.5) ---
    fun getDanmakuArea(
        context: Context,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ): Flow<Float> = context.settingsDataStore.data
        .map { preferences ->
            normalizeDanmakuDisplayArea(
                readSharedDanmakuPreference(
                    preferences = preferences,
                    scopeKey = keyDanmakuArea(scope),
                    legacyPortraitKey = keyDanmakuLegacyPortraitArea(),
                    legacyKey = KEY_DANMAKU_AREA,
                    defaultValue = DEFAULT_DANMAKU_AREA
                )
            )
        }.distinctUntilChanged()

    suspend fun setDanmakuArea(
        context: Context,
        value: Float,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ) {
        context.settingsDataStore.edit { preferences ->
            preferences[keyDanmakuArea(scope)] = normalizeDanmakuDisplayArea(value)
        }
    }

    suspend fun setPortraitDanmakuDisplayAreaMode(
        context: Context,
        value: PortraitDanmakuDisplayAreaMode
    ) {
        context.settingsDataStore.edit { preferences ->
            preferences[keyDanmakuPortraitDisplayAreaMode()] = value.value
        }
    }

    fun getDanmakuFontWeight(
        context: Context,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ): Flow<Int> = context.settingsDataStore.data
        .map { preferences ->
            normalizeDanmakuFontWeight(
                readSharedDanmakuPreference(
                    preferences = preferences,
                    scopeKey = keyDanmakuFontWeight(scope),
                    legacyPortraitKey = keyDanmakuLegacyPortraitFontWeight(),
                    legacyKey = KEY_DANMAKU_FONT_WEIGHT,
                    defaultValue = DEFAULT_DANMAKU_FONT_WEIGHT
                )
            )
        }.distinctUntilChanged()

    suspend fun setDanmakuFontWeight(
        context: Context,
        value: Int,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ) {
        context.settingsDataStore.edit { preferences ->
            preferences[keyDanmakuFontWeight(scope)] = normalizeDanmakuFontWeight(value)
        }
    }

    fun getDanmakuStrokeWidth(
        context: Context,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ): Flow<Float> = context.settingsDataStore.data
        .map { preferences ->
            normalizeDanmakuStrokeWidth(
                readSharedDanmakuPreference(
                    preferences = preferences,
                    scopeKey = keyDanmakuStrokeWidth(scope),
                    legacyPortraitKey = keyDanmakuLegacyPortraitStrokeWidth(),
                    legacyKey = KEY_DANMAKU_STROKE_WIDTH,
                    defaultValue = DEFAULT_DANMAKU_STROKE_WIDTH
                )
            )
        }.distinctUntilChanged()

    suspend fun setDanmakuStrokeWidth(
        context: Context,
        value: Float,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ) {
        context.settingsDataStore.edit { preferences ->
            preferences[keyDanmakuStrokeWidth(scope)] = normalizeDanmakuStrokeWidth(value)
        }
    }

    fun getDanmakuTextColor(
        context: Context,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ): Flow<Int> = context.settingsDataStore.data
        .map { preferences ->
            normalizeDanmakuTextColor(
                readSharedDanmakuPreference(
                    preferences = preferences,
                    scopeKey = keyDanmakuTextColor(scope),
                    legacyPortraitKey = keyDanmakuLegacyPortraitTextColor(),
                    legacyKey = KEY_DANMAKU_TEXT_COLOR,
                    defaultValue = 0
                )
            )
        }.distinctUntilChanged()

    suspend fun setDanmakuTextColor(
        context: Context,
        value: Int,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ) {
        context.settingsDataStore.edit { preferences ->
            preferences[keyDanmakuTextColor(scope)] = normalizeDanmakuTextColor(value)
        }
    }

    fun getDanmakuLineHeight(
        context: Context,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ): Flow<Float> = context.settingsDataStore.data
        .map { preferences ->
            normalizeDanmakuLineHeight(
                readSharedDanmakuPreference(
                    preferences = preferences,
                    scopeKey = keyDanmakuLineHeight(scope),
                    legacyPortraitKey = keyDanmakuLegacyPortraitLineHeight(),
                    legacyKey = KEY_DANMAKU_LINE_HEIGHT,
                    defaultValue = DEFAULT_DANMAKU_LINE_HEIGHT
                )
            )
        }.distinctUntilChanged()

    suspend fun setDanmakuLineHeight(
        context: Context,
        value: Float,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ) {
        context.settingsDataStore.edit { preferences ->
            preferences[keyDanmakuLineHeight(scope)] = normalizeDanmakuLineHeight(value)
        }
    }

    fun getDanmakuScrollDurationSeconds(
        context: Context,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ): Flow<Float> = context.settingsDataStore.data
        .map { preferences ->
            normalizeDanmakuScrollDurationSeconds(
                readScopedDanmakuPreference(
                    preferences = preferences,
                    scopeKey = keyDanmakuScrollDurationSeconds(scope),
                    legacyKey = KEY_DANMAKU_SCROLL_DURATION_SECONDS,
                    defaultValue = DEFAULT_DANMAKU_SCROLL_DURATION_SECONDS
                )
            )
        }.distinctUntilChanged()

    suspend fun setDanmakuScrollDurationSeconds(
        context: Context,
        value: Float,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ) {
        context.settingsDataStore.edit { preferences ->
            preferences[keyDanmakuScrollDurationSeconds(scope)] =
                normalizeDanmakuScrollDurationSeconds(value)
        }
    }

    fun getDanmakuStaticDurationSeconds(
        context: Context,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ): Flow<Float> = context.settingsDataStore.data
        .map { preferences ->
            normalizeDanmakuStaticDurationSeconds(
                readScopedDanmakuPreference(
                    preferences = preferences,
                    scopeKey = keyDanmakuStaticDurationSeconds(scope),
                    legacyKey = KEY_DANMAKU_STATIC_DURATION_SECONDS,
                    defaultValue = DEFAULT_DANMAKU_STATIC_DURATION_SECONDS
                )
            )
        }.distinctUntilChanged()

    suspend fun setDanmakuStaticDurationSeconds(
        context: Context,
        value: Float,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ) {
        context.settingsDataStore.edit { preferences ->
            preferences[keyDanmakuStaticDurationSeconds(scope)] =
                normalizeDanmakuStaticDurationSeconds(value)
        }
    }

    fun getDanmakuScrollFixedVelocity(
        context: Context,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences ->
            readScopedDanmakuPreference(
                preferences = preferences,
                scopeKey = keyDanmakuScrollFixedVelocity(scope),
                legacyKey = KEY_DANMAKU_SCROLL_FIXED_VELOCITY,
                defaultValue = false
            )
        }.distinctUntilChanged()

    suspend fun setDanmakuScrollFixedVelocity(
        context: Context,
        value: Boolean,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ) {
        context.settingsDataStore.edit { preferences ->
            preferences[keyDanmakuScrollFixedVelocity(scope)] = value
        }
    }

    fun getDanmakuStaticToScroll(
        context: Context,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences ->
            readScopedDanmakuPreference(
                preferences = preferences,
                scopeKey = keyDanmakuStaticToScroll(scope),
                legacyKey = KEY_DANMAKU_STATIC_TO_SCROLL,
                defaultValue = false
            )
        }.distinctUntilChanged()

    suspend fun setDanmakuStaticToScroll(
        context: Context,
        value: Boolean,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ) {
        context.settingsDataStore.edit { preferences ->
            preferences[keyDanmakuStaticToScroll(scope)] = value
        }
    }

    fun getDanmakuMassiveMode(
        context: Context,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences ->
            readScopedDanmakuPreference(
                preferences = preferences,
                scopeKey = keyDanmakuMassiveMode(scope),
                legacyKey = KEY_DANMAKU_MASSIVE_MODE,
                defaultValue = false
            )
        }.distinctUntilChanged()

    suspend fun setDanmakuMassiveMode(
        context: Context,
        value: Boolean,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ) {
        context.settingsDataStore.edit { preferences ->
            preferences[keyDanmakuMassiveMode(scope)] = value
        }
    }

    // --- 弹幕类型过滤 (true=显示/不屏蔽) ---
    fun getDanmakuAllowScroll(
        context: Context,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences ->
            readScopedDanmakuPreference(
                preferences = preferences,
                scopeKey = keyDanmakuAllowScroll(scope),
                legacyKey = KEY_DANMAKU_ALLOW_SCROLL,
                defaultValue = true
            )
        }.distinctUntilChanged()

    suspend fun setDanmakuAllowScroll(
        context: Context,
        value: Boolean,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ) {
        context.settingsDataStore.edit { preferences ->
            preferences[keyDanmakuAllowScroll(scope)] = value
        }
    }

    // --- 弹幕智能云屏蔽等级 (0=关闭, 1~10) ---
    fun getDanmakuWeightFilterLevel(context: Context): Flow<Int> =
        context.settingsDataStore.data.map { preferences ->
            (preferences[KEY_DANMAKU_WEIGHT_FILTER_LEVEL] ?: 0).coerceIn(0, 11)
        }.distinctUntilChanged()

    suspend fun setDanmakuWeightFilterLevel(context: Context, value: Int) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_DANMAKU_WEIGHT_FILTER_LEVEL] = value.coerceIn(0, 11)
        }
    }

    fun getDanmakuAllowTop(
        context: Context,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences ->
            readScopedDanmakuPreference(
                preferences = preferences,
                scopeKey = keyDanmakuAllowTop(scope),
                legacyKey = KEY_DANMAKU_ALLOW_TOP,
                defaultValue = true
            )
        }.distinctUntilChanged()

    suspend fun setDanmakuAllowTop(
        context: Context,
        value: Boolean,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ) {
        context.settingsDataStore.edit { preferences ->
            preferences[keyDanmakuAllowTop(scope)] = value
        }
    }

    fun getDanmakuAllowBottom(
        context: Context,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences ->
            readScopedDanmakuPreference(
                preferences = preferences,
                scopeKey = keyDanmakuAllowBottom(scope),
                legacyKey = KEY_DANMAKU_ALLOW_BOTTOM,
                defaultValue = true
            )
        }.distinctUntilChanged()

    suspend fun setDanmakuAllowBottom(
        context: Context,
        value: Boolean,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ) {
        context.settingsDataStore.edit { preferences ->
            preferences[keyDanmakuAllowBottom(scope)] = value
        }
    }

    fun getDanmakuAllowColorful(
        context: Context,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences ->
            readScopedDanmakuPreference(
                preferences = preferences,
                scopeKey = keyDanmakuAllowColorful(scope),
                legacyKey = KEY_DANMAKU_ALLOW_COLORFUL,
                defaultValue = true
            )
        }.distinctUntilChanged()

    suspend fun setDanmakuAllowColorful(
        context: Context,
        value: Boolean,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ) {
        context.settingsDataStore.edit { preferences ->
            preferences[keyDanmakuAllowColorful(scope)] = value
        }
    }

    fun getDanmakuAllowSpecial(
        context: Context,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences ->
            readScopedDanmakuPreference(
                preferences = preferences,
                scopeKey = keyDanmakuAllowSpecial(scope),
                legacyKey = KEY_DANMAKU_ALLOW_SPECIAL,
                defaultValue = true
            )
        }.distinctUntilChanged()

    suspend fun setDanmakuAllowSpecial(
        context: Context,
        value: Boolean,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ) {
        context.settingsDataStore.edit { preferences ->
            preferences[keyDanmakuAllowSpecial(scope)] = value
        }
    }

    fun getDanmakuTapInteractionEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { it[KEY_DANMAKU_TAP_INTERACTION_ENABLED] ?: true }
        .distinctUntilChanged()

    suspend fun setDanmakuTapInteractionEnabled(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { it[KEY_DANMAKU_TAP_INTERACTION_ENABLED] = enabled }
    }

    fun getDanmakuHideInteractiveCommands(context: Context): Flow<Boolean> =
        context.settingsDataStore.data
            .map { preferences -> preferences[KEY_DANMAKU_BLOCK_ATTENTION_COMMANDS] ?: false }
            .distinctUntilChanged()

    suspend fun setDanmakuHideInteractiveCommands(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_DANMAKU_BLOCK_ATTENTION_COMMANDS] = value
        }
    }

    fun getDanmakuBlockAttentionCommands(context: Context): Flow<Boolean> =
        getDanmakuHideInteractiveCommands(context)

    suspend fun setDanmakuBlockAttentionCommands(context: Context, value: Boolean) {
        setDanmakuHideInteractiveCommands(context, value)
    }

    fun getDanmakuSmartOcclusion(context: Context): Flow<Boolean> =
        context.settingsDataStore.data.map(::readDanmakuSmartOcclusion).distinctUntilChanged()

    suspend fun setDanmakuSmartOcclusion(
        context: Context,
        value: Boolean
    ) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_DANMAKU_SMART_OCCLUSION] = value
            preferences.remove(keyDanmakuSmartOcclusion(DanmakuSettingsScope.PORTRAIT))
            preferences.remove(keyDanmakuSmartOcclusion(DanmakuSettingsScope.LANDSCAPE))
        }
    }

    fun getDanmakuFullscreenPanelWidthMode(context: Context): Flow<DanmakuPanelWidthMode> =
        context.settingsDataStore.data.map { preferences ->
            normalizeDanmakuFullscreenPanelWidthMode(
                DanmakuPanelWidthMode.fromValue(
                    preferences[KEY_DANMAKU_FULLSCREEN_PANEL_WIDTH_MODE]
                        ?: DanmakuPanelWidthMode.THIRD.value
                )
            )
        }.distinctUntilChanged()

    suspend fun setDanmakuFullscreenPanelWidthMode(
        context: Context,
        value: DanmakuPanelWidthMode
    ) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_DANMAKU_FULLSCREEN_PANEL_WIDTH_MODE] =
                normalizeDanmakuFullscreenPanelWidthMode(value).value
        }
    }

    fun getDanmakuBlockRulesRaw(
        context: Context,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ): Flow<String> = context.settingsDataStore.data
        .map { preferences ->
            readScopedDanmakuPreference(
                preferences = preferences,
                scopeKey = keyDanmakuBlockRules(scope),
                legacyKey = KEY_DANMAKU_BLOCK_RULES,
                defaultValue = ""
            )
        }.distinctUntilChanged()

    fun getDanmakuBlockRules(
        context: Context,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ): Flow<List<String>> = context.settingsDataStore.data
        .map { preferences ->
            parseDanmakuBlockRules(
                readScopedDanmakuPreference(
                    preferences = preferences,
                    scopeKey = keyDanmakuBlockRules(scope),
                    legacyKey = KEY_DANMAKU_BLOCK_RULES,
                    defaultValue = ""
                )
            )
        }.distinctUntilChanged()

    suspend fun setDanmakuBlockRulesRaw(
        context: Context,
        value: String,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ) {
        val trailingNewlines = value.takeLastWhile { it == '\n' || it == '\r' }
        val parsed = parseDanmakuBlockRules(value)
        val normalized = if (parsed.isEmpty()) {
            if (value.isBlank()) "" else value
        } else {
            parsed.joinToString(separator = "\n") + trailingNewlines
        }
        context.settingsDataStore.edit { preferences ->
            preferences[keyDanmakuBlockRules(scope)] = normalized
        }
    }

    internal data class SendPreferences(
        val color: Int = 16_777_215,
        val mode: Int = 1,
        val fontSize: Int = 25,
    )

    internal fun sendPreferences(context: Context): Flow<SendPreferences> =
        context.settingsDataStore.data.map { preferences ->
            SendPreferences(
                color = preferences[KEY_DANMAKU_SEND_COLOR] ?: 16_777_215,
                mode = preferences[KEY_DANMAKU_SEND_MODE] ?: 1,
                fontSize = preferences[KEY_DANMAKU_SEND_FONT_SIZE] ?: 25,
            )
        }.distinctUntilChanged()

    fun getDanmakuSendColor(context: Context): Flow<Int> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_DANMAKU_SEND_COLOR] ?: 16777215 }.distinctUntilChanged()

    suspend fun setDanmakuSendColor(context: Context, value: Int) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_DANMAKU_SEND_COLOR] = value
        }
    }

    fun getDanmakuSendMode(context: Context): Flow<Int> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_DANMAKU_SEND_MODE] ?: 1 }.distinctUntilChanged()

    suspend fun setDanmakuSendMode(context: Context, value: Int) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_DANMAKU_SEND_MODE] = value
        }
    }

    fun getDanmakuSendFontSize(context: Context): Flow<Int> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_DANMAKU_SEND_FONT_SIZE] ?: 25 }.distinctUntilChanged()

    suspend fun setDanmakuSendFontSize(context: Context, value: Int) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_DANMAKU_SEND_FONT_SIZE] = value
        }
    }
    
    // --- 弹幕合并重复 (默认开启) ---
    fun getDanmakuMergeDuplicates(
        context: Context,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences ->
            readScopedDanmakuPreference(
                preferences = preferences,
                scopeKey = keyDanmakuMergeDuplicates(scope),
                legacyKey = KEY_DANMAKU_MERGE_DUPLICATES,
                defaultValue = true
            )
        }.distinctUntilChanged()
        
    suspend fun setDanmakuMergeDuplicates(
        context: Context,
        value: Boolean,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ) {
        context.settingsDataStore.edit { preferences -> 
            preferences[keyDanmakuMergeDuplicates(scope)] = value
        }
    }

    fun getDanmakuDuplicateMergeWindowMs(
        context: Context,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ): Flow<Int> = context.settingsDataStore.data
        .map { preferences ->
            normalizeDanmakuDuplicateMergeWindowMs(
                readScopedDanmakuPreference(
                    preferences = preferences,
                    scopeKey = keyDanmakuDuplicateMergeWindowMs(scope),
                    legacyKey = KEY_DANMAKU_DUPLICATE_MERGE_WINDOW_MS,
                    defaultValue = DEFAULT_DANMAKU_DUPLICATE_MERGE_WINDOW_MS
                )
            )
        }.distinctUntilChanged()

    suspend fun setDanmakuDuplicateMergeWindowMs(
        context: Context,
        value: Int,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ) {
        context.settingsDataStore.edit { preferences ->
            preferences[keyDanmakuDuplicateMergeWindowMs(scope)] =
                normalizeDanmakuDuplicateMergeWindowMs(value)
        }
    }

    fun getDanmakuDuplicateMergeCountThreshold(
        context: Context,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ): Flow<Int> = context.settingsDataStore.data
        .map { preferences ->
            normalizeDanmakuDuplicateMergeCountThreshold(
                readScopedDanmakuPreference(
                    preferences = preferences,
                    scopeKey = keyDanmakuDuplicateMergeCountThreshold(scope),
                    legacyKey = KEY_DANMAKU_DUPLICATE_MERGE_COUNT_THRESHOLD,
                    defaultValue = DEFAULT_DANMAKU_DUPLICATE_MERGE_COUNT_THRESHOLD
                )
            )
        }.distinctUntilChanged()

    suspend fun setDanmakuDuplicateMergeCountThreshold(
        context: Context,
        value: Int,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ) {
        context.settingsDataStore.edit { preferences ->
            preferences[keyDanmakuDuplicateMergeCountThreshold(scope)] =
                normalizeDanmakuDuplicateMergeCountThreshold(value)
        }
    }
    
    internal fun removeLegacyDanmakuCloudSyncPreference(
        preferences: MutablePreferences
    ): Boolean {
        if (!preferences.contains(KEY_LEGACY_DANMAKU_CLOUD_SYNC_ENABLED)) return false
        preferences.remove(KEY_LEGACY_DANMAKU_CLOUD_SYNC_ENABLED)
        return true
    }

    // 强制更新弹幕默认值（覆盖已有设置，版本升级时触发一次），并清理已下线的历史弹幕云同步键
    suspend fun forceDanmakuDefaults(context: Context) {
        val snapshot = context.settingsDataStore.data.first()
        val needsDefaultsMigration =
            (snapshot[KEY_DANMAKU_DEFAULTS_VERSION] ?: 0) < DANMAKU_DEFAULTS_VERSION
        val hasLegacyCloudSyncKey = snapshot.contains(KEY_LEGACY_DANMAKU_CLOUD_SYNC_ENABLED)
        if (!needsDefaultsMigration && !hasLegacyCloudSyncKey) return
        context.settingsDataStore.edit { preferences ->
            removeLegacyDanmakuCloudSyncPreference(preferences)
            val currentVersion = preferences[KEY_DANMAKU_DEFAULTS_VERSION] ?: 0
            if (currentVersion < DANMAKU_DEFAULTS_VERSION) {
                preferences[KEY_DANMAKU_OPACITY] = DEFAULT_DANMAKU_OPACITY
                preferences[KEY_DANMAKU_FONT_SCALE] = DEFAULT_DANMAKU_FONT_SCALE
                preferences[KEY_DANMAKU_SPEED] = DEFAULT_DANMAKU_SPEED
                preferences[KEY_DANMAKU_AREA] = DEFAULT_DANMAKU_AREA
                preferences[KEY_DANMAKU_FONT_WEIGHT] = DEFAULT_DANMAKU_FONT_WEIGHT
                preferences[KEY_DANMAKU_STROKE_WIDTH] = DEFAULT_DANMAKU_STROKE_WIDTH
                preferences[KEY_DANMAKU_LINE_HEIGHT] = DEFAULT_DANMAKU_LINE_HEIGHT
                preferences[KEY_DANMAKU_SCROLL_DURATION_SECONDS] =
                    DEFAULT_DANMAKU_SCROLL_DURATION_SECONDS
                preferences[KEY_DANMAKU_STATIC_DURATION_SECONDS] =
                    DEFAULT_DANMAKU_STATIC_DURATION_SECONDS
                preferences[KEY_DANMAKU_SCROLL_FIXED_VELOCITY] = false
                preferences[KEY_DANMAKU_STATIC_TO_SCROLL] = false
                preferences[KEY_DANMAKU_MASSIVE_MODE] = false
                preferences[KEY_DANMAKU_DUPLICATE_MERGE_WINDOW_MS] =
                    DEFAULT_DANMAKU_DUPLICATE_MERGE_WINDOW_MS
                preferences[KEY_DANMAKU_DUPLICATE_MERGE_COUNT_THRESHOLD] =
                    DEFAULT_DANMAKU_DUPLICATE_MERGE_COUNT_THRESHOLD
                preferences[KEY_DANMAKU_ALLOW_SCROLL] = true
                preferences[KEY_DANMAKU_ALLOW_TOP] = true
                preferences[KEY_DANMAKU_ALLOW_BOTTOM] = true
                preferences[KEY_DANMAKU_ALLOW_COLORFUL] = true
                preferences[KEY_DANMAKU_ALLOW_SPECIAL] = true
                preferences[KEY_DANMAKU_SMART_OCCLUSION] = false
                preferences[KEY_DANMAKU_DEFAULTS_VERSION] = DANMAKU_DEFAULTS_VERSION
            }
        }
    }

    // 已下线的「同步弹幕设置到账号」历史键，仅用于启动时清理旧持久化数据
    internal val KEY_LEGACY_DANMAKU_CLOUD_SYNC_ENABLED = booleanPreferencesKey("danmaku_cloud_sync_enabled")
    internal val KEY_DANMAKU_DUPLICATE_SUPPRESS_THRESHOLD = intPreferencesKey("danmaku_duplicate_suppress_threshold")

    fun getDanmakuDuplicateSuppressThreshold(context: Context): Flow<Int> =
        context.settingsDataStore.data
            .map { preferences -> (preferences[KEY_DANMAKU_DUPLICATE_SUPPRESS_THRESHOLD] ?: 0).coerceIn(0, 20) }
            .distinctUntilChanged()

    suspend fun setDanmakuDuplicateSuppressThreshold(context: Context, threshold: Int) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_DANMAKU_DUPLICATE_SUPPRESS_THRESHOLD] = threshold.coerceIn(0, 20)
        }
    }

    fun observeDarkBgAdaptiveStroke(context: Context): Flow<Boolean> =
        context.settingsDataStore.data
            .map { preferences -> preferences[KEY_DANMAKU_DARK_BG_ADAPTIVE_STROKE] ?: false }
            .distinctUntilChanged()

    suspend fun setDarkBgAdaptiveStroke(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_DANMAKU_DARK_BG_ADAPTIVE_STROKE] = enabled
        }
    }
}
