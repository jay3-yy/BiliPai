package com.android.purebilibili.core.store

import android.content.Context
import com.android.purebilibili.feature.audio.player.SLEEP_TIMER_FADE_DURATION_DEFAULT_SEC
import com.android.purebilibili.feature.audio.player.normalizeSleepTimerFadeDurationSec
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.Preferences
import com.android.purebilibili.core.store.SettingsManager.DataSaverMode
import com.android.purebilibili.core.store.SettingsManager.FeedApiType
import com.android.purebilibili.core.store.SettingsManager.MiniPlayerMode
import com.android.purebilibili.core.ui.resolveAppIconStylePreference
import com.android.purebilibili.core.ui.resolveAppListItemStylePreference
import com.android.purebilibili.core.store.home.dynamicUpListVisiblePreferencesKey
import com.android.purebilibili.core.store.home.dynamicUpListShowSelfPreferencesKey
import com.android.purebilibili.core.store.home.dynamicCommentPreviewVisiblePreferencesKey
import com.android.purebilibili.core.store.home.glassPopupPalettePreferencesKey
import com.android.purebilibili.core.store.home.liquidGlassReadabilityModePreferencesKey
import com.android.purebilibili.core.store.navigation.miuixPredictiveBackMaxProgressPercentPreferencesKey
import com.android.purebilibili.core.store.navigation.phoneDockPlacementPreferencesKey
import com.android.purebilibili.core.store.player.PlayerSettingsStore
import com.android.purebilibili.core.store.player.defaultAudioQualityPreferenceKey
import com.android.purebilibili.core.store.player.longPressSpeedPreferenceKey
import com.android.purebilibili.core.store.player.playbackSpeedOptionsPreferenceKey
import com.android.purebilibili.feature.settings.share.SettingsShareApplyResult
import com.android.purebilibili.feature.settings.share.SettingsShareEntryDefinition
import com.android.purebilibili.feature.settings.share.SettingsShareSection
import com.android.purebilibili.feature.settings.AppLanguage
import com.android.purebilibili.feature.settings.AppThemeMode
import com.android.purebilibili.feature.settings.DarkThemeStyle
import com.android.purebilibili.feature.video.ui.components.CollectionSortMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

private sealed interface ShareablePreferenceDefinition {
    val entryDefinition: SettingsShareEntryDefinition

    fun read(preferences: Preferences): JsonElement?

    fun write(preferences: MutablePreferences, value: JsonElement): Boolean
}

private class BooleanShareablePreferenceDefinition(
    internal val key: Preferences.Key<Boolean>,
    section: SettingsShareSection
) : ShareablePreferenceDefinition {
    override val entryDefinition = SettingsShareEntryDefinition(
        storageKey = key.name,
        section = section
    )

    override fun read(preferences: Preferences): JsonElement? {
        return preferences[key]?.let(::JsonPrimitive)
    }

    override fun write(preferences: MutablePreferences, value: JsonElement): Boolean {
        val parsed = value.jsonPrimitive.booleanOrNull ?: return false
        preferences[key] = parsed
        return true
    }
}

private class IntShareablePreferenceDefinition(
    private val key: Preferences.Key<Int>,
    section: SettingsShareSection
) : ShareablePreferenceDefinition {
    override val entryDefinition = SettingsShareEntryDefinition(
        storageKey = key.name,
        section = section
    )

    override fun read(preferences: Preferences): JsonElement? {
        return preferences[key]?.let(::JsonPrimitive)
    }

    override fun write(preferences: MutablePreferences, value: JsonElement): Boolean {
        val parsed = value.jsonPrimitive.intOrNull ?: return false
        preferences[key] = parsed
        return true
    }
}

private class FloatShareablePreferenceDefinition(
    private val key: Preferences.Key<Float>,
    section: SettingsShareSection
) : ShareablePreferenceDefinition {
    override val entryDefinition = SettingsShareEntryDefinition(
        storageKey = key.name,
        section = section
    )

    override fun read(preferences: Preferences): JsonElement? {
        return preferences[key]?.let(::JsonPrimitive)
    }

    override fun write(preferences: MutablePreferences, value: JsonElement): Boolean {
        val parsed = value.jsonPrimitive.content.toFloatOrNull() ?: return false
        preferences[key] = parsed
        return true
    }
}

private class StringShareablePreferenceDefinition(
    private val key: Preferences.Key<String>,
    section: SettingsShareSection
) : ShareablePreferenceDefinition {
    override val entryDefinition = SettingsShareEntryDefinition(
        storageKey = key.name,
        section = section
    )

    override fun read(preferences: Preferences): JsonElement? {
        return preferences[key]?.let(::JsonPrimitive)
    }

    override fun write(preferences: MutablePreferences, value: JsonElement): Boolean {
        preferences[key] = value.jsonPrimitive.content
        return true
    }
}

internal fun mapHomeSettingsFromPreferences(preferences: Preferences): HomeSettings {
    return SettingsManager.mapHomeSettingsFromPreferences(preferences)
}

internal fun mapAppThemeSettingsFromPreferences(preferences: Preferences): AppThemeSettings {
    return SettingsManager.mapAppThemeSettingsFromPreferences(preferences)
}

internal fun mapDanmakuSettingsFromPreferences(
    preferences: Preferences,
    scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
): DanmakuSettings {
    return SettingsManager.mapDanmakuSettingsFromPreferences(preferences, scope)
}

internal fun mapAppNavigationSettingsFromPreferences(
    preferences: Preferences,
    defaultTabletUseSidebar: Boolean = false
): AppNavigationSettings {
    return SettingsManager.mapAppNavigationSettingsFromPreferences(
        preferences = preferences,
        defaultTabletUseSidebar = defaultTabletUseSidebar
    )
}

/**
 * 平板导航首启默认值：按设备类型预设（平板默认侧栏，手机默认底栏）。
 * 与 [SettingsManager.getHorizontalAdaptationEnabled] 的 isTablet 预设机制一致。
 */
internal fun defaultTabletUseSidebar(isTabletDevice: Boolean): Boolean = isTabletDevice

internal fun mapHomeTopTabSettingsFromPreferences(preferences: Preferences): HomeTopTabSettings {
    return SettingsManager.mapHomeTopTabSettingsFromPreferences(preferences)
}

internal fun mapPlayerInteractionSettingsFromPreferences(
    preferences: Preferences
): PlayerInteractionSettings {
    return SettingsManager.mapPlayerInteractionSettingsFromPreferences(preferences)
}

internal fun decodeCollectionSubscriptionIds(rawValue: String?): Set<String> {
    return rawValue
        ?.split(",")
        ?.map { it.trim() }
        ?.filter { it.isNotBlank() }
        ?.toSet()
        ?: emptySet()
}

internal fun encodeCollectionSubscriptionIds(collectionIds: Set<String>): String {
    return collectionIds
        .filter { it.isNotBlank() }
        .sorted()
        .joinToString(",")
}

internal fun toggleCollectionSubscription(
    subscribedCollectionIds: Set<String>,
    collectionId: Long
): Set<String> {
    val normalizedId = collectionId.takeIf { it > 0L }?.toString() ?: return subscribedCollectionIds
    return if (normalizedId in subscribedCollectionIds) {
        subscribedCollectionIds - normalizedId
    } else {
        subscribedCollectionIds + normalizedId
    }
}

internal fun setCollectionSubscription(
    subscribedCollectionIds: Set<String>,
    collectionId: Long,
    subscribed: Boolean
): Set<String> {
    val normalizedId = collectionId.takeIf { it > 0L }?.toString() ?: return subscribedCollectionIds
    return if (subscribed) {
        subscribedCollectionIds + normalizedId
    } else {
        subscribedCollectionIds - normalizedId
    }
}

internal fun buildAccountScopedCollectionSubscriptionKey(
    accountMid: Long?,
    collectionId: Long,
): String? {
    val validMid = accountMid?.takeIf { it > 0L } ?: return null
    val validCollectionId = collectionId.takeIf { it > 0L } ?: return null
    return "${validMid}_$validCollectionId"
}

internal fun resolveAccountCollectionSubscriptionState(
    subscribedIds: Set<String>,
    knownIds: Set<String>,
    accountMid: Long?,
    collectionId: Long,
): Boolean? {
    val key = buildAccountScopedCollectionSubscriptionKey(accountMid, collectionId) ?: return null
    return when {
        key in subscribedIds -> true
        key in knownIds -> false
        else -> null
    }
}

internal fun toggleAccountCollectionSubscription(
    subscribedCollectionIds: Set<String>,
    accountMid: Long?,
    collectionId: Long,
): Set<String> {
    val key = buildAccountScopedCollectionSubscriptionKey(accountMid, collectionId)
        ?: return subscribedCollectionIds
    return if (key in subscribedCollectionIds) {
        subscribedCollectionIds - key
    } else {
        subscribedCollectionIds + key
    }
}

internal fun setAccountCollectionSubscription(
    subscribedCollectionIds: Set<String>,
    accountMid: Long?,
    collectionId: Long,
    subscribed: Boolean,
): Set<String> {
    val key = buildAccountScopedCollectionSubscriptionKey(accountMid, collectionId)
        ?: return subscribedCollectionIds
    return if (subscribed) {
        subscribedCollectionIds + key
    } else {
        subscribedCollectionIds - key
    }
}

internal fun decodeCollectionSortPreferences(rawValue: String?): Map<Long, CollectionSortMode> {
    if (rawValue.isNullOrBlank()) return emptyMap()
    return runCatching {
        Json.parseToJsonElement(rawValue).jsonObject.entries.mapNotNull { (key, value) ->
            val collectionId = key.toLongOrNull() ?: return@mapNotNull null
            val sortMode = runCatching {
                CollectionSortMode.valueOf(value.jsonPrimitive.content)
            }.getOrNull() ?: return@mapNotNull null
            collectionId to sortMode
        }.toMap()
    }.getOrDefault(emptyMap())
}

internal fun encodeCollectionSortPreferences(
    preferences: Map<Long, CollectionSortMode>
): String {
    if (preferences.isEmpty()) return "{}"
    return preferences.entries
        .sortedBy { it.key }
        .joinToString(
            separator = ",",
            prefix = "{",
            postfix = "}"
        ) { entry ->
            "\"${entry.key}\":\"${entry.value.name}\""
        }
}

internal fun reconcileImportedSpeedGestures(preferences: MutablePreferences, appliedKeys: Collection<String>) {
    val vertical = SettingsManager.KEY_TWO_FINGER_VERTICAL_SPEED_ENABLED
    val horizontal = SettingsManager.KEY_TWO_FINGER_HORIZONTAL_SPEED_ENABLED
    // 单项导入与手动开启一致。旧文件两项都开时沿用播放器的纵向优先策略。
    when {
        vertical.name in appliedKeys && preferences[vertical] == true -> preferences[horizontal] = false
        horizontal.name in appliedKeys && preferences[horizontal] == true -> preferences[vertical] = false
    }
}

internal object SettingsShareRegistry {
    private val shareableSettingDefinitions: List<ShareablePreferenceDefinition> by lazy {
        with(SettingsManager) {
        listOf(
            StringShareablePreferenceDefinition(KEY_THEME_SELECTION, SettingsShareSection.APPEARANCE),
            StringShareablePreferenceDefinition(AboutAppearanceStore.modeKey, SettingsShareSection.APPEARANCE),
            IntShareablePreferenceDefinition(AboutAppearanceStore.topColorKey, SettingsShareSection.APPEARANCE),
            IntShareablePreferenceDefinition(AboutAppearanceStore.bottomColorKey, SettingsShareSection.APPEARANCE),
            IntShareablePreferenceDefinition(AboutAppearanceStore.glowColorKey, SettingsShareSection.APPEARANCE),
            IntShareablePreferenceDefinition(KEY_THEME_MODE, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(KEY_DARK_SCHEDULE_ENABLED, SettingsShareSection.APPEARANCE),
            IntShareablePreferenceDefinition(KEY_DARK_SCHEDULE_START, SettingsShareSection.APPEARANCE),
            IntShareablePreferenceDefinition(KEY_DARK_SCHEDULE_END, SettingsShareSection.APPEARANCE),
            IntShareablePreferenceDefinition(KEY_DARK_THEME_STYLE, SettingsShareSection.APPEARANCE),
            IntShareablePreferenceDefinition(KEY_APP_LANGUAGE, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(KEY_DYNAMIC_COLOR, SettingsShareSection.APPEARANCE),
            StringShareablePreferenceDefinition(KEY_MD3_COLOR_SOURCE, SettingsShareSection.APPEARANCE),
            StringShareablePreferenceDefinition(KEY_MD3_CUSTOM_COLOR_HEX, SettingsShareSection.APPEARANCE),
            *wallpaperPalettePreferenceKeys.values.map {
                StringShareablePreferenceDefinition(it, SettingsShareSection.APPEARANCE)
            }.toTypedArray(),
            BooleanShareablePreferenceDefinition(KEY_THEME_ROLE_OVERRIDES_ENABLED, SettingsShareSection.APPEARANCE),
            StringShareablePreferenceDefinition(KEY_THEME_LIGHT_BACKGROUND, SettingsShareSection.APPEARANCE),
            StringShareablePreferenceDefinition(KEY_THEME_LIGHT_PRIMARY_TEXT, SettingsShareSection.APPEARANCE),
            StringShareablePreferenceDefinition(KEY_THEME_LIGHT_SECONDARY_TEXT, SettingsShareSection.APPEARANCE),
            StringShareablePreferenceDefinition(KEY_THEME_LIGHT_CONTROL_ACCENT, SettingsShareSection.APPEARANCE),
            StringShareablePreferenceDefinition(KEY_THEME_DARK_BACKGROUND, SettingsShareSection.APPEARANCE),
            StringShareablePreferenceDefinition(KEY_THEME_DARK_PRIMARY_TEXT, SettingsShareSection.APPEARANCE),
            StringShareablePreferenceDefinition(KEY_THEME_DARK_SECONDARY_TEXT, SettingsShareSection.APPEARANCE),
            StringShareablePreferenceDefinition(KEY_THEME_DARK_CONTROL_ACCENT, SettingsShareSection.APPEARANCE),
            StringShareablePreferenceDefinition(KEY_SEED_PALETTE_STYLE, SettingsShareSection.APPEARANCE),
            StringShareablePreferenceDefinition(KEY_THEME_COLOR_STYLE, SettingsShareSection.APPEARANCE),
            StringShareablePreferenceDefinition(KEY_THEME_COLOR_SPEC, SettingsShareSection.APPEARANCE),
            StringShareablePreferenceDefinition(KEY_THEME_COLOR_CONTRAST, SettingsShareSection.APPEARANCE),
            StringShareablePreferenceDefinition(
                KEY_SINGLE_CHOICE_PRESENTATION,
                SettingsShareSection.APPEARANCE,
            ),
            StringShareablePreferenceDefinition(
                KEY_THEME_SWITCH_TRANSITION_STYLE,
                SettingsShareSection.APPEARANCE,
            ),
            IntShareablePreferenceDefinition(KEY_THEME_COLOR_INDEX, SettingsShareSection.APPEARANCE),
            StringShareablePreferenceDefinition(KEY_APP_ICON, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(KEY_APP_ICON_DARK_OVERRIDE_ENABLED, SettingsShareSection.APPEARANCE),
            StringShareablePreferenceDefinition(KEY_APP_ICON_DARK, SettingsShareSection.APPEARANCE),
            IntShareablePreferenceDefinition(KEY_APP_ICON_APPEARANCE, SettingsShareSection.APPEARANCE),
            StringShareablePreferenceDefinition(KEY_APP_ICON_STYLE, SettingsShareSection.APPEARANCE),
            IntShareablePreferenceDefinition(KEY_APP_LINE_ICON_COLOR, SettingsShareSection.APPEARANCE),
            StringShareablePreferenceDefinition(KEY_APP_LIST_ITEM_STYLE, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(KEY_BOTTOM_BAR_FLOATING, SettingsShareSection.APPEARANCE),
            StringShareablePreferenceDefinition(
                com.android.purebilibili.core.store.navigation.phoneDockPlacementPreferencesKey,
                SettingsShareSection.APPEARANCE,
            ),
            BooleanShareablePreferenceDefinition(
                KEY_NAVIGATION_ICON_CROSS_SCALE_ENABLED,
                SettingsShareSection.APPEARANCE,
            ),
            IntShareablePreferenceDefinition(KEY_BOTTOM_BAR_LABEL_MODE, SettingsShareSection.APPEARANCE),
            IntShareablePreferenceDefinition(KEY_TOP_TAB_LABEL_MODE, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(KEY_PARTITION_SIDE_RAIL_ON_RIGHT, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(KEY_HIDE_TOP_TABS, SettingsShareSection.APPEARANCE),
            IntShareablePreferenceDefinition(KEY_HOME_TOP_RIGHT_ACTION, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(KEY_HOME_AVATAR_DRAWER_ENABLED, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(KEY_HOME_TOP_TAB_SWIPE_DRAWER_ENABLED, SettingsShareSection.APPEARANCE),
            StringShareablePreferenceDefinition(KEY_HOME_DRAWER_ITEM_ORDER, SettingsShareSection.APPEARANCE),
            StringShareablePreferenceDefinition(KEY_HOME_DRAWER_HIDDEN_ITEMS, SettingsShareSection.APPEARANCE),
            StringShareablePreferenceDefinition(KEY_TOP_TAB_ORDER, SettingsShareSection.APPEARANCE),
            StringShareablePreferenceDefinition(KEY_TOP_TAB_VISIBLE_TABS, SettingsShareSection.APPEARANCE),
            StringShareablePreferenceDefinition(KEY_DYNAMIC_TAB_VISIBLE_TABS, SettingsShareSection.APPEARANCE),
            StringShareablePreferenceDefinition(KEY_DYNAMIC_TAB_ORDER, SettingsShareSection.APPEARANCE),
            IntShareablePreferenceDefinition(KEY_DYNAMIC_DETAIL_IMAGE_LAYOUT, SettingsShareSection.APPEARANCE),
            IntShareablePreferenceDefinition(KEY_DYNAMIC_FEED_LAYOUT_MODE, SettingsShareSection.APPEARANCE),
            IntShareablePreferenceDefinition(KEY_APP_FONT_SIZE_PRESET, SettingsShareSection.APPEARANCE),
            IntShareablePreferenceDefinition(KEY_APP_FONT_WEIGHT, SettingsShareSection.APPEARANCE),
            IntShareablePreferenceDefinition(KEY_APP_LINE_HEIGHT_PRESET, SettingsShareSection.APPEARANCE),
            IntShareablePreferenceDefinition(KEY_APP_READING_FONT_SIZE_PRESET, SettingsShareSection.APPEARANCE),
            IntShareablePreferenceDefinition(KEY_APP_UI_SCALE_PRESET, SettingsShareSection.APPEARANCE),
            StringShareablePreferenceDefinition(KEY_SETTINGS_ICON_GLYPHS, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(KEY_HEADER_BLUR_ENABLED, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(KEY_PROGRESSIVE_TOP_BLUR_ENABLED, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(KEY_PROGRESSIVE_TOP_FADE_ENABLED, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(KEY_BOTTOM_BAR_BLUR_ENABLED, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(KEY_BOTTOM_BAR_SEARCH_ENABLED, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(
                KEY_TOP_BAR_LIQUID_GLASS_ENABLED,
                SettingsShareSection.APPEARANCE,
            ),
            BooleanShareablePreferenceDefinition(
                KEY_HOME_SEARCH_LIQUID_GLASS_ENABLED,
                SettingsShareSection.APPEARANCE,
            ),
            BooleanShareablePreferenceDefinition(KEY_BOTTOM_BAR_LIQUID_GLASS_ENABLED, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(KEY_LIQUID_CONTROLS_USE_THEME_COLOR, SettingsShareSection.APPEARANCE),
            IntShareablePreferenceDefinition(KEY_BOTTOM_BAR_SEARCH_LAYOUT_MODE, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(
                KEY_ANDROID_NATIVE_LIQUID_GLASS_ENABLED,
                SettingsShareSection.APPEARANCE
            ),
            IntShareablePreferenceDefinition(KEY_LIQUID_GLASS_SCENES_DISABLED, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(KEY_LIQUID_GLASS_ENABLED, SettingsShareSection.APPEARANCE),
            IntShareablePreferenceDefinition(KEY_LIQUID_GLASS_STYLE, SettingsShareSection.APPEARANCE),
            IntShareablePreferenceDefinition(KEY_LIQUID_GLASS_MODE, SettingsShareSection.APPEARANCE),
            FloatShareablePreferenceDefinition(
                KEY_LIQUID_GLASS_STRENGTH,
                SettingsShareSection.APPEARANCE,
            ),
            FloatShareablePreferenceDefinition(
                KEY_LIQUID_GLASS_PROGRESS,
                SettingsShareSection.APPEARANCE,
            ),
            IntShareablePreferenceDefinition(
                KEY_LIQUID_GLASS_ADVANCED_PRESET,
                SettingsShareSection.APPEARANCE,
            ),
            FloatShareablePreferenceDefinition(
                KEY_LIQUID_GLASS_PROGRESSIVE_BLUR_RADIUS,
                SettingsShareSection.APPEARANCE,
            ),
            FloatShareablePreferenceDefinition(
                KEY_LIQUID_GLASS_PROGRESSIVE_BLUR_EXTENT,
                SettingsShareSection.APPEARANCE,
            ),
            FloatShareablePreferenceDefinition(
                KEY_LIQUID_GLASS_PROGRESSIVE_BLUR_CURVE,
                SettingsShareSection.APPEARANCE,
            ),
            IntShareablePreferenceDefinition(
                liquidGlassReadabilityModePreferencesKey,
                SettingsShareSection.APPEARANCE,
            ),
            IntShareablePreferenceDefinition(glassPopupPalettePreferencesKey, SettingsShareSection.APPEARANCE),
            FloatShareablePreferenceDefinition(
                KEY_LIQUID_GLASS_CONTENT_READABILITY,
                SettingsShareSection.APPEARANCE,
            ),
            FloatShareablePreferenceDefinition(
                KEY_LIQUID_GLASS_CHROMATIC_ABERRATION,
                SettingsShareSection.APPEARANCE,
            ),
            BooleanShareablePreferenceDefinition(
                KEY_LIQUID_GLASS_FULL_EDGE_DRAG_DISPERSION,
                SettingsShareSection.APPEARANCE,
            ),
            FloatShareablePreferenceDefinition(
                KEY_LIQUID_GLASS_CONTENT_DISTORTION,
                SettingsShareSection.APPEARANCE,
            ),
            StringShareablePreferenceDefinition(KEY_BLUR_INTENSITY, SettingsShareSection.APPEARANCE),
            IntShareablePreferenceDefinition(KEY_DISPLAY_MODE, SettingsShareSection.APPEARANCE),
            IntShareablePreferenceDefinition(KEY_GRID_COLUMN_COUNT, SettingsShareSection.APPEARANCE),
            IntShareablePreferenceDefinition(KEY_GRID_COLUMN_COUNT_COMPACT, SettingsShareSection.APPEARANCE),
            IntShareablePreferenceDefinition(KEY_GRID_COLUMN_COUNT_WIDE_PORTRAIT, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(KEY_GRID_COLUMN_CUSTOMIZATION_ENABLED, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(KEY_GRID_COLUMNS_SHARED_ACROSS_PAGES, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(
                KEY_PINCH_TO_CHANGE_GRID_COLUMNS_ENABLED,
                SettingsShareSection.APPEARANCE
            ),
            IntShareablePreferenceDefinition(
                KEY_HOME_FEED_CARD_WIDTH_PRESET,
                SettingsShareSection.APPEARANCE
            ),
            IntShareablePreferenceDefinition(KEY_HOME_FEED_CARD_STYLE, SettingsShareSection.APPEARANCE),
            IntShareablePreferenceDefinition(KEY_SINGLE_COLUMN_CARD_STYLE, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(KEY_HOME_HERO_CAROUSEL_ENABLED, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(KEY_HOME_HERO_CAROUSEL_AUTOPLAY_ENABLED, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(KEY_CARD_ANIMATION_ENABLED, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(SkeletonSettingsStore.breathingKey, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(KEY_UI_ENTRANCE_ANIMATION_ENABLED, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(KEY_FOLDABLE_UNFOLD_EFFECT_ENABLED, SettingsShareSection.APPEARANCE),
            StringShareablePreferenceDefinition(KEY_FOLDABLE_UNFOLD_EFFECT_INTENSITY, SettingsShareSection.APPEARANCE),
            StringShareablePreferenceDefinition(KEY_FOLDABLE_UNFOLD_EFFECT_MODE, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(KEY_GLOBAL_DRAG_FEEDBACK_ENABLED, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(KEY_EXTERNAL_DRAG_SHARE_ENABLED, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(KEY_STATUS_PILL_ENABLED, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(KEY_MODAL_SHEET_DEPTH_ENABLED, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(KEY_INTERACTIVE_IME_SCROLL_ENABLED, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(KEY_SEEK_PREVIEW_PENDULUM_ENABLED, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(KEY_COMMENT_SORT_BLUR_ENABLED, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(
                com.android.purebilibili.core.store.navigation.liquidIndicatorWobblePreferencesKey,
                SettingsShareSection.APPEARANCE,
            ),
            BooleanShareablePreferenceDefinition(KEY_CARD_TRANSITION_ENABLED, SettingsShareSection.APPEARANCE),
            StringShareablePreferenceDefinition(KEY_CARD_TRANSITION_MOTION_PRESET, SettingsShareSection.APPEARANCE),
            StringShareablePreferenceDefinition(KEY_CARD_TRANSITION_MOTION_CURVE, SettingsShareSection.APPEARANCE),
            IntShareablePreferenceDefinition(KEY_CARD_TRANSITION_MOTION_DURATION_MS, SettingsShareSection.APPEARANCE),
            FloatShareablePreferenceDefinition(KEY_CARD_TRANSITION_MOTION_RETURN_RATIO, SettingsShareSection.APPEARANCE),
            FloatShareablePreferenceDefinition(KEY_CARD_TRANSITION_MOTION_BEZIER_X1, SettingsShareSection.APPEARANCE),
            FloatShareablePreferenceDefinition(KEY_CARD_TRANSITION_MOTION_BEZIER_Y1, SettingsShareSection.APPEARANCE),
            FloatShareablePreferenceDefinition(KEY_CARD_TRANSITION_MOTION_BEZIER_X2, SettingsShareSection.APPEARANCE),
            FloatShareablePreferenceDefinition(KEY_CARD_TRANSITION_MOTION_BEZIER_Y2, SettingsShareSection.APPEARANCE),
            StringShareablePreferenceDefinition(KEY_CARD_TRANSITION_MOTION_RETURN_BEZIER, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(KEY_CARD_TRANSITION_MOTION_SPRING_ENABLED, SettingsShareSection.APPEARANCE),
            FloatShareablePreferenceDefinition(KEY_CARD_TRANSITION_MOTION_SPRING_DAMPING, SettingsShareSection.APPEARANCE),
            FloatShareablePreferenceDefinition(KEY_CARD_TRANSITION_MOTION_SPRING_STIFFNESS, SettingsShareSection.APPEARANCE),
            StringShareablePreferenceDefinition(KEY_CARD_TRANSITION_MOTION_CUSTOM_DRAFT, SettingsShareSection.APPEARANCE),
            StringShareablePreferenceDefinition(KEY_CARD_TRANSITION_MOTION_BLUR_RHYTHM, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(KEY_CARD_TRANSITION_MOTION_LARGE_SCREEN_SCALING, SettingsShareSection.APPEARANCE),
            StringShareablePreferenceDefinition(KEY_CARD_TRANSITION_SAVED_PRESETS, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(KEY_CARD_REMOVAL_DISSOLVE_ENABLED, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(KEY_CARD_REMOVAL_DISSOLVE_QUICK, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(KEY_LIVE_SURFACE_CARD_TRANSITION_ENABLED, SettingsShareSection.APPEARANCE),

            BooleanShareablePreferenceDefinition(
                KEY_VIDEO_TRANSITION_REALTIME_BLUR_ENABLED,
                SettingsShareSection.APPEARANCE
            ),
            BooleanShareablePreferenceDefinition(
                KEY_MIUIX_TRANSITION_BLUR_ENABLED,
                SettingsShareSection.APPEARANCE,
            ),
            IntShareablePreferenceDefinition(
                miuixPredictiveBackMaxProgressPercentPreferencesKey,
                SettingsShareSection.APPEARANCE,
            ),


            BooleanShareablePreferenceDefinition(KEY_COMPACT_VIDEO_STATS_ON_COVER, SettingsShareSection.APPEARANCE),
            StringShareablePreferenceDefinition(KEY_HOME_WALLPAPER_URI, SettingsShareSection.APPEARANCE),
            FloatShareablePreferenceDefinition(KEY_HOME_WALLPAPER_SCALE_MOBILE, SettingsShareSection.APPEARANCE),
            FloatShareablePreferenceDefinition(KEY_HOME_WALLPAPER_OFFSET_X_MOBILE, SettingsShareSection.APPEARANCE),
            FloatShareablePreferenceDefinition(KEY_HOME_WALLPAPER_OFFSET_Y_MOBILE, SettingsShareSection.APPEARANCE),
            FloatShareablePreferenceDefinition(KEY_HOME_WALLPAPER_SCALE_TABLET, SettingsShareSection.APPEARANCE),
            FloatShareablePreferenceDefinition(KEY_HOME_WALLPAPER_OFFSET_X_TABLET, SettingsShareSection.APPEARANCE),
            FloatShareablePreferenceDefinition(KEY_HOME_WALLPAPER_OFFSET_Y_TABLET, SettingsShareSection.APPEARANCE),
            StringShareablePreferenceDefinition(KEY_HOME_WALLPAPER_DARK_URI, SettingsShareSection.APPEARANCE),
            FloatShareablePreferenceDefinition(KEY_HOME_WALLPAPER_DARK_SCALE_MOBILE, SettingsShareSection.APPEARANCE),
            FloatShareablePreferenceDefinition(KEY_HOME_WALLPAPER_DARK_OFFSET_X_MOBILE, SettingsShareSection.APPEARANCE),
            FloatShareablePreferenceDefinition(KEY_HOME_WALLPAPER_DARK_OFFSET_Y_MOBILE, SettingsShareSection.APPEARANCE),
            FloatShareablePreferenceDefinition(KEY_HOME_WALLPAPER_DARK_SCALE_TABLET, SettingsShareSection.APPEARANCE),
            FloatShareablePreferenceDefinition(KEY_HOME_WALLPAPER_DARK_OFFSET_X_TABLET, SettingsShareSection.APPEARANCE),
            FloatShareablePreferenceDefinition(KEY_HOME_WALLPAPER_DARK_OFFSET_Y_TABLET, SettingsShareSection.APPEARANCE),
            IntShareablePreferenceDefinition(KEY_HOME_WALLPAPER_EFFECT_MODE, SettingsShareSection.APPEARANCE),
            IntShareablePreferenceDefinition(KEY_HOME_WALLPAPER_EFFECT_SCOPE, SettingsShareSection.APPEARANCE),
            FloatShareablePreferenceDefinition(KEY_HOME_WALLPAPER_CUSTOM_BLUR_DP, SettingsShareSection.APPEARANCE),
            IntShareablePreferenceDefinition(KEY_HOME_WALLPAPER_DIM_PERCENT, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(KEY_HOME_UP_BADGES_VISIBLE, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(ContentDisplayPreferences.rememberPlayerAdjustmentsKey, SettingsShareSection.PLAYBACK),
            IntShareablePreferenceDefinition(ContentDisplayPreferences.rotationSensitivityKey, SettingsShareSection.PLAYBACK),
            IntShareablePreferenceDefinition(ContentDisplayPreferences.playerControlsTimeoutKey, SettingsShareSection.PLAYBACK),
            IntShareablePreferenceDefinition(ContentDisplayPreferences.danmakuRefreshModeKey, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(ContentDisplayPreferences.dynamicVisibilityCheckKey, SettingsShareSection.NAVIGATION),
            IntShareablePreferenceDefinition(ContentDisplayPreferences.listQualityKey, SettingsShareSection.APPEARANCE),
            IntShareablePreferenceDefinition(ContentDisplayPreferences.previewQualityKey, SettingsShareSection.APPEARANCE),
            IntShareablePreferenceDefinition(ContentDisplayPreferences.darkDimKey, SettingsShareSection.APPEARANCE),
            IntShareablePreferenceDefinition(ContentDisplayPreferences.springKey, SettingsShareSection.APPEARANCE),
            StringShareablePreferenceDefinition(
                com.android.purebilibili.core.store.navigation.NavigationSettingsStore.keyPagerSwipeSensitivity,
                SettingsShareSection.GESTURE,
            ),
            BooleanShareablePreferenceDefinition(ContentDisplayPreferences.keepRecommendKey, SettingsShareSection.NAVIGATION),
            IntShareablePreferenceDefinition(ContentDisplayPreferences.homeBackgroundAutoRefreshMinutesKey, SettingsShareSection.NAVIGATION),
            BooleanShareablePreferenceDefinition(KEY_HOME_REFRESH_TIP_VISIBLE, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(KEY_REFRESH_LOCATOR_BUTTON_VISIBLE, SettingsShareSection.APPEARANCE),
            IntShareablePreferenceDefinition(KEY_REFRESH_LOCATOR_DURATION, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(KEY_HOME_REFRESH_UNDO_VISIBLE, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(KEY_HOME_UP_AVATARS_VISIBLE, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(KEY_HOME_PUBLISH_TIME_VISIBLE, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(KEY_FULL_VIDEO_CARD_CONTENT_VISIBLE, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(KEY_VIDEO_CARD_LONG_PRESS_ACTION_ENABLED, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(KEY_VIDEO_CARD_OPEN_UP_SPACE, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(KEY_HOME_VIDEO_DURATION_BADGES_VISIBLE, SettingsShareSection.APPEARANCE),
            IntShareablePreferenceDefinition(KEY_HOME_DURATION_STYLE, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(KEY_SHOW_PROFILE_EDIT_BUTTON, SettingsShareSection.APPEARANCE),
            StringShareablePreferenceDefinition(KEY_PROFILE_DASHBOARD_ORDER, SettingsShareSection.APPEARANCE),
            StringShareablePreferenceDefinition(KEY_PROFILE_DASHBOARD_HIDDEN, SettingsShareSection.APPEARANCE),
            StringShareablePreferenceDefinition(KEY_PROFILE_QUICK_SHORTCUT_ORDER, SettingsShareSection.APPEARANCE),
            StringShareablePreferenceDefinition(KEY_PROFILE_QUICK_SHORTCUT_HIDDEN, SettingsShareSection.APPEARANCE),
            StringShareablePreferenceDefinition(KEY_PROFILE_TAB_ORDER, SettingsShareSection.APPEARANCE),
            StringShareablePreferenceDefinition(KEY_PROFILE_TAB_HIDDEN, SettingsShareSection.APPEARANCE),
            StringShareablePreferenceDefinition(KEY_PROFILE_HOME_ORDER, SettingsShareSection.APPEARANCE),
            StringShareablePreferenceDefinition(KEY_PROFILE_HOME_HIDDEN, SettingsShareSection.APPEARANCE),

            IntShareablePreferenceDefinition(KEY_LIVE_WIFI_QUALITY, SettingsShareSection.PLAYBACK),
            IntShareablePreferenceDefinition(KEY_LIVE_MOBILE_QUALITY, SettingsShareSection.PLAYBACK),
            StringShareablePreferenceDefinition(KEY_LIVE_CDN_HOST, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(KEY_LIVE_SUPER_CHAT_ENABLED, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(KEY_LIVE_AUTO_MINI_PLAYER_ENABLED, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(KEY_SHOW_DETAIL_RELATED_VIDEOS, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(KEY_NEXT_WATCH_HINT_ENABLED, SettingsShareSection.PLAYBACK),
            IntShareablePreferenceDefinition(KEY_END_SCREEN_NEXT_PROMPT_MODE, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(
                KEY_COMPLETION_KEEPSAKE_PROMPT_ENABLED,
                SettingsShareSection.PLAYBACK,
            ),
            BooleanShareablePreferenceDefinition(KEY_FOCUS_VIEWING_HIDE_STATS_ENABLED, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(KEY_AUTO_PLAY, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(KEY_EXTERNAL_PLAYLIST_AUTO_CONTINUE, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(KEY_SPACE_COLLECTION_CONTINUE_TO_UPLOADS, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(KEY_LOUDNESS_NORMALIZATION_ENABLED, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(KEY_SLEEP_TIMER_FADE_OUT_ENABLED, SettingsShareSection.PLAYBACK),
            IntShareablePreferenceDefinition(KEY_SLEEP_TIMER_FADE_DURATION_SEC, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(KEY_AUDIO_SPECTRUM_ENABLED, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(KEY_LISTEN_VIDEO_AUTO_RESUME, SettingsShareSection.PLAYBACK),
            StringShareablePreferenceDefinition(KEY_LISTEN_VIDEO_HIDDEN_SECTIONS, SettingsShareSection.PLAYBACK),
            StringShareablePreferenceDefinition(KEY_LISTEN_VIDEO_DEFAULT_SECTION, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(KEY_AUDIO_NOW_PLAYING_BAR_ENABLED, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(KEY_VIDEO_AMBIENT_ENABLED, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(KEY_HDR_SOFTENING_ENABLED, SettingsShareSection.PLAYBACK),
            IntShareablePreferenceDefinition(KEY_VIDEO_AMBIENT_STRENGTH, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(KEY_VIDEO_AMBIENT_SAVING, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(KEY_RESILIENT_VIDEO_BUFFER, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(KEY_WEAK_NETWORK_DEGRADE_PROMPT_ENABLED, SettingsShareSection.PLAYBACK),
            IntShareablePreferenceDefinition(KEY_PLAYBACK_COMPLETION_BEHAVIOR, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(KEY_HW_DECODE, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(KEY_BG_PLAY, SettingsShareSection.PLAYBACK),
            IntShareablePreferenceDefinition(KEY_MINI_PLAYER_MODE, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(KEY_AUDIO_MODE_AUTO_PIP_ENABLED, SettingsShareSection.PLAYBACK),
            FloatShareablePreferenceDefinition(KEY_DEFAULT_PLAYBACK_SPEED, SettingsShareSection.PLAYBACK),
            StringShareablePreferenceDefinition(playbackSpeedOptionsPreferenceKey, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(KEY_REMEMBER_LAST_PLAYBACK_SPEED, SettingsShareSection.PLAYBACK),
            IntShareablePreferenceDefinition(KEY_COMMENT_DEFAULT_SORT_MODE, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(KEY_COMMENT_FRAUD_DETECTION_ENABLED, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(KEY_COMMENT_AVATAR_PUSH_ENABLED, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(KEY_COMMENT_MEMBER_DECORATIONS_ENABLED, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(KEY_COMMENT_IP_LOCATION_ENABLED, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(KEY_COMMENT_PICTURE_BADGE_ENABLED, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(KEY_COMMENT_SEX_ENABLED, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(KEY_DETAILED_COMMENT_TIME_ENABLED, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(KEY_IMAGE_PREVIEW_LONG_PRESS_SAVE_ENABLED, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(KEY_IMAGE_PREVIEW_3D_PAGE_ENABLED, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(KEY_STOP_PLAYBACK_ON_EXIT, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(KEY_BACKGROUND_PLAYBACK_ENABLED, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(KEY_SUPER_ISLAND_MEDIA_SHARE_ENABLED, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(KEY_AUDIO_FOCUS_ENABLED, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(KEY_AUDIO_NOW_PLAYING_BAR_DELETE_BUTTON, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(
                KEY_AUDIO_NOW_PLAYING_BAR_OPENS_AUDIO_MODE,
                SettingsShareSection.PLAYBACK,
            ),
            IntShareablePreferenceDefinition(KEY_MUSIC_PLAYER_UI_STYLE, SettingsShareSection.PLAYBACK),
            IntShareablePreferenceDefinition(KEY_MUSIC_LYRICS_UI_STYLE, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(KEY_VIDEO_AI_SUMMARY_ENTRY_ENABLED, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(KEY_VIDEO_NOTE_ENABLED, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(KEY_VIDEO_NOTE_DEFAULT_COLLAPSED, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(KEY_VIDEO_INFO_DEFAULT_EXPANDED, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(KEY_VIDEO_ARGUE_MSG_SHOWN, SettingsShareSection.PLAYBACK),
            IntShareablePreferenceDefinition(KEY_VIDEO_TAG_SIZE_PRESET, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(
                KEY_VIDEO_DETAIL_CHROME_SCROLL_HIDE_ENABLED,
                SettingsShareSection.PLAYBACK,
            ),
            BooleanShareablePreferenceDefinition(KEY_CLICK_TO_PLAY, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(KEY_RESUME_PLAYBACK_PROMPT_ENABLED, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(
                KEY_SPACE_PLAYED_VIDEO_LOCATE_PROMPT_ENABLED,
                SettingsShareSection.PLAYBACK
            ),
            BooleanShareablePreferenceDefinition(KEY_AUTO_ROTATE_ENABLED, SettingsShareSection.PLAYBACK),
            IntShareablePreferenceDefinition(KEY_WIFI_QUALITY, SettingsShareSection.PLAYBACK),
            IntShareablePreferenceDefinition(KEY_MOBILE_QUALITY, SettingsShareSection.PLAYBACK),
            StringShareablePreferenceDefinition(KEY_VIDEO_CODEC, SettingsShareSection.PLAYBACK),
            StringShareablePreferenceDefinition(KEY_VIDEO_SECOND_CODEC, SettingsShareSection.PLAYBACK),
            IntShareablePreferenceDefinition(KEY_AUDIO_QUALITY, SettingsShareSection.PLAYBACK),
            IntShareablePreferenceDefinition(defaultAudioQualityPreferenceKey, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(KEY_AUTO_HIGHEST_QUALITY, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(KEY_SPONSOR_BLOCK_ENABLED, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(KEY_SPONSOR_BLOCK_AUTO_SKIP, SettingsShareSection.PLAYBACK),
            IntShareablePreferenceDefinition(KEY_DATA_SAVER_MODE, SettingsShareSection.PLAYBACK),
            IntShareablePreferenceDefinition(KEY_PLAYBACK_MEDIA_CACHE_LIMIT_MB, SettingsShareSection.PLAYBACK),
            IntShareablePreferenceDefinition(KEY_PLAYBACK_BANDWIDTH_LIMIT_PRESET, SettingsShareSection.PLAYBACK),
            IntShareablePreferenceDefinition(KEY_PLAYBACK_BANDWIDTH_LIMIT_SCOPE, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(KEY_PORTRAIT_FULLSCREEN_ENABLED, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(KEY_VIDEO_PAGE_STORY, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(KEY_SHOW_PHONE_THEATER_BUTTON, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(KEY_AUTO_PORTRAIT_FULLSCREEN, SettingsShareSection.PLAYBACK),
            FloatShareablePreferenceDefinition(KEY_VERTICAL_VIDEO_RATIO, SettingsShareSection.PLAYBACK),
            IntShareablePreferenceDefinition(KEY_FULLSCREEN_MODE, SettingsShareSection.PLAYBACK),
            IntShareablePreferenceDefinition(KEY_FULLSCREEN_ASPECT_RATIO, SettingsShareSection.PLAYBACK),
            IntShareablePreferenceDefinition(KEY_SUBTITLE_AUTO_PREFERENCE, SettingsShareSection.PLAYBACK),
            IntShareablePreferenceDefinition(KEY_CHAPTER_DISPLAY_MODE, SettingsShareSection.PLAYBACK),
            IntShareablePreferenceDefinition(KEY_CHAPTER_BAR_POSITION, SettingsShareSection.PLAYBACK),
            IntShareablePreferenceDefinition(KEY_BOTTOM_PROGRESS_BEHAVIOR, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(
                KEY_PROGRESS_PEAK_DANMAKU_ENABLED,
                SettingsShareSection.PLAYBACK,
            ),
            BooleanShareablePreferenceDefinition(KEY_HORIZONTAL_ADAPTATION, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(KEY_LANDSCAPE_BACK_COMMENTS, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(KEY_HIDE_VIDEO_PAGE_STATUS_BAR, SettingsShareSection.PLAYBACK),
            IntShareablePreferenceDefinition(KEY_TABLET_COMMENT_PANEL_WIDTH_PRESET, SettingsShareSection.PLAYBACK),
            IntShareablePreferenceDefinition(KEY_TABLET_SECONDARY_DEFAULT_TAB, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(
                KEY_TABLET_SECONDARY_DANMAKU_ACTIONS_ENABLED,
                SettingsShareSection.PLAYBACK,
            ),
            BooleanShareablePreferenceDefinition(KEY_SHOW_CARD_ONLINE_COUNT, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(KEY_SHOW_ONLINE_COUNT, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(
                KEY_SHOW_VIDEO_DETAIL_COMMENT_COUNT,
                SettingsShareSection.PLAYBACK,
            ),
            IntShareablePreferenceDefinition(KEY_COMMENT_COLLAPSED_REPLY_PREVIEW_LIMIT, SettingsShareSection.PLAYBACK),

            BooleanShareablePreferenceDefinition(KEY_HAPTIC_FEEDBACK_ENABLED, SettingsShareSection.GESTURE),
            IntShareablePreferenceDefinition(KEY_HAPTIC_SCENES_DISABLED, SettingsShareSection.GESTURE),
            StringShareablePreferenceDefinition(KEY_HAPTIC_TEXTURE, SettingsShareSection.GESTURE),
            BooleanShareablePreferenceDefinition(KEY_OFFICIAL_VIBRATION_TRACK_ENABLED, SettingsShareSection.GESTURE),
            BooleanShareablePreferenceDefinition(
                KEY_GLOBAL_TEXT_TAP_COPY_ENABLED,
                SettingsShareSection.GESTURE,
            ),
            FloatShareablePreferenceDefinition(KEY_GESTURE_SENSITIVITY, SettingsShareSection.GESTURE),
            BooleanShareablePreferenceDefinition(KEY_SLIDE_VOLUME_BRIGHTNESS_ENABLED, SettingsShareSection.GESTURE),
            BooleanShareablePreferenceDefinition(KEY_SET_SYSTEM_BRIGHTNESS, SettingsShareSection.GESTURE),
            IntShareablePreferenceDefinition(KEY_VOLUME_GESTURE_MAX_PERCENT, SettingsShareSection.GESTURE),
            BooleanShareablePreferenceDefinition(KEY_VOLUME_GESTURE_DARK_CAP_ENABLED, SettingsShareSection.GESTURE),
            IntShareablePreferenceDefinition(KEY_VOLUME_GESTURE_DARK_MAX_PERCENT, SettingsShareSection.GESTURE),
            BooleanShareablePreferenceDefinition(KEY_DOUBLE_TAP_SEEK_ENABLED, SettingsShareSection.GESTURE),
            IntShareablePreferenceDefinition(KEY_SEEK_FORWARD_SECONDS, SettingsShareSection.GESTURE),
            IntShareablePreferenceDefinition(KEY_SEEK_BACKWARD_SECONDS, SettingsShareSection.GESTURE),
            FloatShareablePreferenceDefinition(longPressSpeedPreferenceKey, SettingsShareSection.GESTURE),
            BooleanShareablePreferenceDefinition(KEY_LONG_PRESS_SPEED_LOCK_ENABLED, SettingsShareSection.GESTURE),
            BooleanShareablePreferenceDefinition(
                KEY_LONG_PRESS_SPEED_LOCK_FEEDBACK_ENABLED,
                SettingsShareSection.GESTURE,
            ),
            BooleanShareablePreferenceDefinition(KEY_LONG_PRESS_SPEED_HINT_HIDDEN, SettingsShareSection.GESTURE),
            StringShareablePreferenceDefinition(KEY_LONG_PRESS_SPEED_HINT_STYLE, SettingsShareSection.GESTURE),
            FloatShareablePreferenceDefinition(
                KEY_SUBTITLE_VERTICAL_OFFSET_FRACTION,
                SettingsShareSection.GESTURE
            ),
            FloatShareablePreferenceDefinition(
                KEY_SUBTITLE_PORTRAIT_VERTICAL_OFFSET_FRACTION,
                SettingsShareSection.GESTURE
            ),
            BooleanShareablePreferenceDefinition(
                KEY_SUBTITLE_POSITION_LOCKED,
                SettingsShareSection.GESTURE
            ),
            BooleanShareablePreferenceDefinition(KEY_PIP_NO_DANMAKU, SettingsShareSection.GESTURE),
            BooleanShareablePreferenceDefinition(KEY_DOUBLE_TAP_LIKE, SettingsShareSection.GESTURE),
            BooleanShareablePreferenceDefinition(KEY_SWIPE_HIDE_PLAYER, SettingsShareSection.GESTURE),
            IntShareablePreferenceDefinition(KEY_PORTRAIT_PLAYER_COLLAPSE_MODE, SettingsShareSection.GESTURE),
            BooleanShareablePreferenceDefinition(KEY_PAUSE_ON_PLAYER_COLLAPSE, SettingsShareSection.GESTURE),
            BooleanShareablePreferenceDefinition(KEY_PORTRAIT_SWIPE_TO_FULLSCREEN, SettingsShareSection.GESTURE),
            StringShareablePreferenceDefinition(KEY_PORTRAIT_SINGLE_TAP_ACTION, SettingsShareSection.GESTURE),
            BooleanShareablePreferenceDefinition(KEY_CENTER_SWIPE_TO_FULLSCREEN, SettingsShareSection.GESTURE),
            BooleanShareablePreferenceDefinition(KEY_FULLSCREEN_SWIPE_SEEK_ENABLED, SettingsShareSection.GESTURE),
            IntShareablePreferenceDefinition(KEY_SWIPE_SEEK_SECONDS, SettingsShareSection.GESTURE),
            BooleanShareablePreferenceDefinition(KEY_FULLSCREEN_GESTURE_REVERSE, SettingsShareSection.GESTURE),
            BooleanShareablePreferenceDefinition(KEY_AUTO_ENTER_FULLSCREEN, SettingsShareSection.GESTURE),
            BooleanShareablePreferenceDefinition(KEY_AUTO_EXIT_FULLSCREEN, SettingsShareSection.GESTURE),
            IntShareablePreferenceDefinition(KEY_AUTO_EXIT_FULLSCREEN_MODE, SettingsShareSection.GESTURE),
            BooleanShareablePreferenceDefinition(KEY_SHOW_FULLSCREEN_LOCK_BUTTON, SettingsShareSection.GESTURE),
            BooleanShareablePreferenceDefinition(KEY_SHOW_FULLSCREEN_SCREENSHOT_BUTTON, SettingsShareSection.GESTURE),
            BooleanShareablePreferenceDefinition(KEY_SHOW_FULLSCREEN_BATTERY_LEVEL, SettingsShareSection.GESTURE),
            BooleanShareablePreferenceDefinition(KEY_SHOW_FULLSCREEN_TIME, SettingsShareSection.GESTURE),
            BooleanShareablePreferenceDefinition(KEY_SHOW_FULLSCREEN_ACTION_ITEMS, SettingsShareSection.GESTURE),
            BooleanShareablePreferenceDefinition(KEY_LONG_PRESS_SPEED_SLIDE_ADJUST_ENABLED, SettingsShareSection.GESTURE),
            BooleanShareablePreferenceDefinition(KEY_DOUBLE_TAP_JUMP_AHEAD_ENABLED, SettingsShareSection.GESTURE),
            BooleanShareablePreferenceDefinition(KEY_PROGRESS_FINE_SCRUBBING_ENABLED, SettingsShareSection.GESTURE),
            BooleanShareablePreferenceDefinition(KEY_PROGRESS_SNAP_AND_ORIGIN_CANCEL_ENABLED, SettingsShareSection.GESTURE),
            BooleanShareablePreferenceDefinition(KEY_PROGRESS_RELATIVE_DRAG_ENABLED, SettingsShareSection.GESTURE),
            BooleanShareablePreferenceDefinition(KEY_FULLSCREEN_SWIPE_UP_MORE_ENABLED, SettingsShareSection.GESTURE),
            BooleanShareablePreferenceDefinition(KEY_END_SCREEN_NEXT_COUNTDOWN_ENABLED, SettingsShareSection.GESTURE),
            BooleanShareablePreferenceDefinition(KEY_PINCH_ZOOM_SNAP_AND_BADGE_ENABLED, SettingsShareSection.GESTURE),
            BooleanShareablePreferenceDefinition(KEY_TWO_FINGER_VERTICAL_SPEED_ENABLED, SettingsShareSection.GESTURE),
            BooleanShareablePreferenceDefinition(KEY_TWO_FINGER_HORIZONTAL_SPEED_ENABLED, SettingsShareSection.GESTURE),
            BooleanShareablePreferenceDefinition(KEY_TWO_FINGER_CHAPTER_SKIP_ENABLED, SettingsShareSection.GESTURE),
            BooleanShareablePreferenceDefinition(KEY_PORTRAIT_SWIPE_DOWN_MINIMIZE_ENABLED, SettingsShareSection.GESTURE),
            BooleanShareablePreferenceDefinition(KEY_COLLECTION_SWIPE_SWITCH_ENABLED, SettingsShareSection.GESTURE),

            BooleanShareablePreferenceDefinition(com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.KEY_DANMAKU_ENABLED, SettingsShareSection.DANMAKU),
            FloatShareablePreferenceDefinition(com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.KEY_DANMAKU_OPACITY, SettingsShareSection.DANMAKU),
            FloatShareablePreferenceDefinition(com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.KEY_DANMAKU_FONT_SCALE, SettingsShareSection.DANMAKU),
            FloatShareablePreferenceDefinition(com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.KEY_DANMAKU_SPEED, SettingsShareSection.DANMAKU),
            FloatShareablePreferenceDefinition(com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.KEY_DANMAKU_AREA, SettingsShareSection.DANMAKU),
            IntShareablePreferenceDefinition(com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.KEY_DANMAKU_FONT_WEIGHT, SettingsShareSection.DANMAKU),
            FloatShareablePreferenceDefinition(com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.KEY_DANMAKU_STROKE_WIDTH, SettingsShareSection.DANMAKU),
            FloatShareablePreferenceDefinition(com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.KEY_DANMAKU_LINE_HEIGHT, SettingsShareSection.DANMAKU),
            FloatShareablePreferenceDefinition(
                com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.KEY_DANMAKU_SCROLL_DURATION_SECONDS,
                SettingsShareSection.DANMAKU
            ),
            FloatShareablePreferenceDefinition(
                com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.KEY_DANMAKU_STATIC_DURATION_SECONDS,
                SettingsShareSection.DANMAKU
            ),
            BooleanShareablePreferenceDefinition(
                com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.KEY_DANMAKU_SCROLL_FIXED_VELOCITY,
                SettingsShareSection.DANMAKU
            ),
            BooleanShareablePreferenceDefinition(
                com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.KEY_DANMAKU_STATIC_TO_SCROLL,
                SettingsShareSection.DANMAKU
            ),
            BooleanShareablePreferenceDefinition(com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.KEY_DANMAKU_MASSIVE_MODE, SettingsShareSection.DANMAKU),
            BooleanShareablePreferenceDefinition(com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.KEY_DANMAKU_ALLOW_SCROLL, SettingsShareSection.DANMAKU),
            BooleanShareablePreferenceDefinition(com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.KEY_DANMAKU_ALLOW_TOP, SettingsShareSection.DANMAKU),
            BooleanShareablePreferenceDefinition(com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.KEY_DANMAKU_ALLOW_BOTTOM, SettingsShareSection.DANMAKU),
            BooleanShareablePreferenceDefinition(com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.KEY_DANMAKU_ALLOW_COLORFUL, SettingsShareSection.DANMAKU),
            BooleanShareablePreferenceDefinition(com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.KEY_DANMAKU_ALLOW_SPECIAL, SettingsShareSection.DANMAKU),
            BooleanShareablePreferenceDefinition(com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.KEY_DANMAKU_TAP_INTERACTION_ENABLED, SettingsShareSection.DANMAKU),
            BooleanShareablePreferenceDefinition(com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.KEY_DANMAKU_BLOCK_ATTENTION_COMMANDS, SettingsShareSection.DANMAKU),
            BooleanShareablePreferenceDefinition(com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.KEY_DANMAKU_SMART_OCCLUSION, SettingsShareSection.DANMAKU),
            StringShareablePreferenceDefinition(com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.KEY_DANMAKU_BLOCK_RULES, SettingsShareSection.DANMAKU),
            BooleanShareablePreferenceDefinition(com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.KEY_DANMAKU_MERGE_DUPLICATES, SettingsShareSection.DANMAKU),
            IntShareablePreferenceDefinition(com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.KEY_DANMAKU_DUPLICATE_MERGE_WINDOW_MS, SettingsShareSection.DANMAKU),
            IntShareablePreferenceDefinition(
                com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.KEY_DANMAKU_DUPLICATE_MERGE_COUNT_THRESHOLD,
                SettingsShareSection.DANMAKU
            ),

            StringShareablePreferenceDefinition(KEY_BOTTOM_BAR_ORDER, SettingsShareSection.NAVIGATION),
            StringShareablePreferenceDefinition(KEY_BOTTOM_BAR_VISIBLE_TABS, SettingsShareSection.NAVIGATION),
            StringShareablePreferenceDefinition(KEY_BOTTOM_BAR_ITEM_COLORS, SettingsShareSection.NAVIGATION),
            IntShareablePreferenceDefinition(KEY_BOTTOM_BAR_VISIBILITY_MODE, SettingsShareSection.NAVIGATION),
            IntShareablePreferenceDefinition(KEY_HOME_TOP_LAYOUT_ORDER, SettingsShareSection.NAVIGATION),
            IntShareablePreferenceDefinition(KEY_HOME_HEADER_COLLAPSE_MODE, SettingsShareSection.NAVIGATION),
            IntShareablePreferenceDefinition(
                KEY_COMMON_LIST_HEADER_COLLAPSE_MODE,
                SettingsShareSection.NAVIGATION
            ),
            BooleanShareablePreferenceDefinition(KEY_HEADER_COLLAPSE_ENABLED, SettingsShareSection.NAVIGATION),
            BooleanShareablePreferenceDefinition(KEY_BOTTOM_BAR_SCROLL_COMPACT_ENABLED, SettingsShareSection.NAVIGATION),
            BooleanShareablePreferenceDefinition(KEY_BOTTOM_BAR_SEARCH_INSIDE_DOCK, SettingsShareSection.NAVIGATION),
            BooleanShareablePreferenceDefinition(KEY_SHOW_PGC_TIMELINE, SettingsShareSection.NAVIGATION),
            BooleanShareablePreferenceDefinition(KEY_TABLET_NAVIGATION_MODE, SettingsShareSection.NAVIGATION),
            BooleanShareablePreferenceDefinition(KEY_VIDEO_COMPANION_ENABLED, SettingsShareSection.NAVIGATION),
            BooleanShareablePreferenceDefinition(KEY_SIDEBAR_EXPANDED, SettingsShareSection.NAVIGATION),
            BooleanShareablePreferenceDefinition(
                KEY_SIDEBAR_ACCOUNT_SWITCHER_ENABLED,
                SettingsShareSection.NAVIGATION
            ),
            IntShareablePreferenceDefinition(KEY_DYNAMIC_PAGE_LAYOUT_DIRECTION, SettingsShareSection.NAVIGATION),
            IntShareablePreferenceDefinition(KEY_FEED_API_TYPE, SettingsShareSection.NAVIGATION),
            StringShareablePreferenceDefinition(KEY_FEED_SOURCES, SettingsShareSection.NAVIGATION),
            IntShareablePreferenceDefinition(KEY_HOME_REFRESH_COUNT, SettingsShareSection.NAVIGATION),
            BooleanShareablePreferenceDefinition(KEY_INCREMENTAL_TIMELINE_REFRESH, SettingsShareSection.NAVIGATION),
            BooleanShareablePreferenceDefinition(
                KEY_DYNAMIC_IMAGE_PREVIEW_TEXT_VISIBLE,
                SettingsShareSection.NAVIGATION
            ),
            BooleanShareablePreferenceDefinition(dynamicUpListVisiblePreferencesKey, SettingsShareSection.NAVIGATION),
            BooleanShareablePreferenceDefinition(dynamicUpListShowSelfPreferencesKey, SettingsShareSection.NAVIGATION),
            BooleanShareablePreferenceDefinition(
                dynamicCommentPreviewVisiblePreferencesKey,
                SettingsShareSection.NAVIGATION
            ),
            BooleanShareablePreferenceDefinition(
                KEY_DYNAMIC_TOP_BAR_COLLAPSE_ON_SCROLL,
                SettingsShareSection.NAVIGATION
            ),
        )
        }
    }

    fun getShareableSettingsEntryDefinitions(): List<SettingsShareEntryDefinition> {
        return shareableSettingDefinitions.map { it.entryDefinition }
    }

    private val liquidGlassShareableStorageKeys: Set<String> by lazy {
        with(SettingsManager) {
        setOf(
            KEY_ANDROID_NATIVE_LIQUID_GLASS_ENABLED.name,
            KEY_LIQUID_GLASS_SCENES_DISABLED.name,
            KEY_LIQUID_CONTROLS_USE_THEME_COLOR.name,
            KEY_LIQUID_GLASS_ENABLED.name,
            KEY_TOP_BAR_LIQUID_GLASS_ENABLED.name,
            KEY_HOME_SEARCH_LIQUID_GLASS_ENABLED.name,
            KEY_BOTTOM_BAR_LIQUID_GLASS_ENABLED.name,
            KEY_LIQUID_GLASS_STYLE.name,
            KEY_LIQUID_GLASS_MODE.name,
            KEY_LIQUID_GLASS_STRENGTH.name,
            KEY_LIQUID_GLASS_PROGRESS.name,
            KEY_LIQUID_GLASS_ADVANCED_PRESET.name,
            KEY_LIQUID_GLASS_PROGRESSIVE_BLUR_RADIUS.name,
            KEY_LIQUID_GLASS_PROGRESSIVE_BLUR_EXTENT.name,
            KEY_LIQUID_GLASS_PROGRESSIVE_BLUR_CURVE.name,
            liquidGlassReadabilityModePreferencesKey.name,
            glassPopupPalettePreferencesKey.name,
            KEY_LIQUID_GLASS_CONTENT_READABILITY.name,
            KEY_LIQUID_GLASS_CHROMATIC_ABERRATION.name,
            KEY_LIQUID_GLASS_FULL_EDGE_DRAG_DISPERSION.name,
            KEY_LIQUID_GLASS_CONTENT_DISTORTION.name,
        )
        }
    }

    fun getLiquidGlassShareableSettingsEntryDefinitions(): List<SettingsShareEntryDefinition> {
        return getShareableSettingsEntryDefinitions().filter { definition ->
            definition.storageKey in liquidGlassShareableStorageKeys
        }
    }

    suspend fun exportShareableSettingsSnapshot(context: Context): Map<String, JsonElement> {
        with(SettingsManager) {
        val preferences = context.settingsDataStore.data.first()
        return linkedMapOf<String, JsonElement>().apply {
            shareableSettingDefinitions.forEach { definition ->
                definition.read(preferences)?.let { value ->
                    put(definition.entryDefinition.storageKey, value)
                }
            }
        }
            }
    }

    suspend fun exportLiquidGlassShareableSettingsSnapshot(
        context: Context,
    ): Map<String, JsonElement> {
        with(SettingsManager) {
        val preferences = context.settingsDataStore.data.first()
        val legacyEnabled = preferences[KEY_LIQUID_GLASS_ENABLED] ?: false
        val topBarEnabled = preferences[KEY_TOP_BAR_LIQUID_GLASS_ENABLED] ?: false
        val homeSearchEnabled = preferences[KEY_HOME_SEARCH_LIQUID_GLASS_ENABLED]
            ?: topBarEnabled
        val bottomBarEnabled = preferences[KEY_BOTTOM_BAR_LIQUID_GLASS_ENABLED]
            ?: legacyEnabled
        val progress = resolveStoredLiquidGlassProgress(
            progress = preferences[KEY_LIQUID_GLASS_PROGRESS],
            legacyModeValue = preferences[KEY_LIQUID_GLASS_MODE],
            legacyStrength = preferences[KEY_LIQUID_GLASS_STRENGTH],
            legacyStyleValue = preferences[KEY_LIQUID_GLASS_STYLE],
        )
        val advancedSettings = resolveLiquidGlassAdvancedSettings(
            presetValue = preferences[KEY_LIQUID_GLASS_ADVANCED_PRESET],
            progressiveBlurRadius = preferences[KEY_LIQUID_GLASS_PROGRESSIVE_BLUR_RADIUS],
            progressiveBlurExtent = preferences[KEY_LIQUID_GLASS_PROGRESSIVE_BLUR_EXTENT],
            progressiveBlurCurve = preferences[KEY_LIQUID_GLASS_PROGRESSIVE_BLUR_CURVE],
            contentReadability = preferences[KEY_LIQUID_GLASS_CONTENT_READABILITY],
            chromaticAberration = preferences[KEY_LIQUID_GLASS_CHROMATIC_ABERRATION],
            contentDistortion = preferences[KEY_LIQUID_GLASS_CONTENT_DISTORTION],
            fullEdgeDragDispersion = preferences[KEY_LIQUID_GLASS_FULL_EDGE_DRAG_DISPERSION],
        )
        return linkedMapOf(
            KEY_LIQUID_CONTROLS_USE_THEME_COLOR.name to JsonPrimitive(
                preferences[KEY_LIQUID_CONTROLS_USE_THEME_COLOR] ?: false
            ),
            KEY_LIQUID_GLASS_SCENES_DISABLED.name to JsonPrimitive(preferences[KEY_LIQUID_GLASS_SCENES_DISABLED] ?: 0),
            KEY_ANDROID_NATIVE_LIQUID_GLASS_ENABLED.name to JsonPrimitive(
                preferences[KEY_ANDROID_NATIVE_LIQUID_GLASS_ENABLED] ?: false
            ),
            KEY_LIQUID_GLASS_ENABLED.name to JsonPrimitive(bottomBarEnabled),
            KEY_TOP_BAR_LIQUID_GLASS_ENABLED.name to JsonPrimitive(topBarEnabled),
            KEY_HOME_SEARCH_LIQUID_GLASS_ENABLED.name to JsonPrimitive(homeSearchEnabled),
            KEY_BOTTOM_BAR_LIQUID_GLASS_ENABLED.name to JsonPrimitive(bottomBarEnabled),
            KEY_LIQUID_GLASS_STYLE.name to JsonPrimitive(
                resolveLegacyLiquidGlassStyleFromProgress(progress).value
            ),
            KEY_LIQUID_GLASS_MODE.name to JsonPrimitive(
                resolveLiquidGlassModeFromProgress(progress).value
            ),
            KEY_LIQUID_GLASS_STRENGTH.name to JsonPrimitive(
                resolveLiquidGlassStrengthFromProgress(progress)
            ),
            KEY_LIQUID_GLASS_PROGRESS.name to JsonPrimitive(progress),
            KEY_LIQUID_GLASS_ADVANCED_PRESET.name to JsonPrimitive(
                advancedSettings.preset.value
            ),
            KEY_LIQUID_GLASS_PROGRESSIVE_BLUR_RADIUS.name to JsonPrimitive(
                advancedSettings.progressiveBlurRadius
            ),
            KEY_LIQUID_GLASS_PROGRESSIVE_BLUR_EXTENT.name to JsonPrimitive(
                advancedSettings.progressiveBlurExtent
            ),
            KEY_LIQUID_GLASS_PROGRESSIVE_BLUR_CURVE.name to JsonPrimitive(
                advancedSettings.progressiveBlurCurve
            ),
            glassPopupPalettePreferencesKey.name to JsonPrimitive(preferences[glassPopupPalettePreferencesKey] ?: 0),
            liquidGlassReadabilityModePreferencesKey.name to JsonPrimitive(
                preferences[liquidGlassReadabilityModePreferencesKey]
                    ?: LiquidGlassReadabilityMode.STABLE.value
            ),
            KEY_LIQUID_GLASS_CONTENT_READABILITY.name to JsonPrimitive(
                advancedSettings.contentReadability
            ),
            KEY_LIQUID_GLASS_CHROMATIC_ABERRATION.name to JsonPrimitive(
                advancedSettings.chromaticAberration
            ),
            KEY_LIQUID_GLASS_FULL_EDGE_DRAG_DISPERSION.name to JsonPrimitive(
                advancedSettings.fullEdgeDragDispersion
            ),
            KEY_LIQUID_GLASS_CONTENT_DISTORTION.name to JsonPrimitive(
                advancedSettings.contentDistortion
            ),
        )
            }
    }

    internal data class AutoWritableBooleanSetting(
        val storageKey: String,
        val section: SettingsShareSection,
    )

    private val autoBridgeExcludedBooleanKeys: Set<String> by lazy {
        with(SettingsManager) {
            setOf(
                KEY_CARD_REMOVAL_DISSOLVE_ENABLED.name,
                KEY_NEXT_WATCH_HINT_ENABLED.name,
                KEY_END_SCREEN_NEXT_COUNTDOWN_ENABLED.name,
            )
        }
    }

    internal fun listAutoWritableBooleanSettings(): List<AutoWritableBooleanSetting> =
        shareableSettingDefinitions
            .filterIsInstance<BooleanShareablePreferenceDefinition>()
            .map { def ->
                AutoWritableBooleanSetting(
                    storageKey = def.entryDefinition.storageKey,
                    section = def.entryDefinition.section,
                )
            }
            .filter { it.storageKey !in autoBridgeExcludedBooleanKeys }

    internal suspend fun readStoredBooleanSetting(
        context: Context,
        storageKey: String,
    ): Boolean? {
        if (storageKey in autoBridgeExcludedBooleanKeys) return null
        val def = shareableSettingDefinitions
            .filterIsInstance<BooleanShareablePreferenceDefinition>()
            .firstOrNull { it.entryDefinition.storageKey == storageKey }
            ?: return null
        return context.settingsDataStore.data.first()[def.key]
    }

    internal suspend fun writeBooleanSetting(
        context: Context,
        storageKey: String,
        value: Boolean,
    ): Boolean {
        if (storageKey in autoBridgeExcludedBooleanKeys) return false
        val def = shareableSettingDefinitions
            .filterIsInstance<BooleanShareablePreferenceDefinition>()
            .firstOrNull { it.entryDefinition.storageKey == storageKey }
            ?: return false
        with(SettingsManager) {
            val appliedKeys = mutableListOf(storageKey)
            val updated = context.settingsDataStore.edit { preferences ->
                preferences[def.key] = value
                reconcileImportedSpeedGestures(preferences, appliedKeys)
            }
            ContentDisplayPreferences.syncRememberPlayerAdjustments(updated)
            syncSettingsCaches(context, updated, appliedKeys.toSet())
        }
        return true
    }

    suspend fun applyShareableSettingsSnapshot(
        context: Context,
        settings: Map<String, JsonElement>
    ): SettingsShareApplyResult {
        with(SettingsManager) {
        val definitionsByKey = shareableSettingDefinitions.associateBy { it.entryDefinition.storageKey }
        val appliedKeys = mutableListOf<String>()
        val skippedKeys = mutableListOf<String>()
        val playbackSpeedKeys = setOf(
            KEY_DEFAULT_PLAYBACK_SPEED.name,
            KEY_REMEMBER_LAST_PLAYBACK_SPEED.name,
            longPressSpeedPreferenceKey.name,
            playbackSpeedOptionsPreferenceKey.name
        )
        var playbackSpeedChanged = false

        val updated = context.settingsDataStore.edit { preferences ->
            settings.forEach { (key, value) ->
                val definition = definitionsByKey[key]
                when {
                    definition == null -> skippedKeys += key
                    definition.write(preferences, value) -> {
                        appliedKeys += key
                        if (key in playbackSpeedKeys) playbackSpeedChanged = true
                    }
                    else -> skippedKeys += key
                }
            }
            reconcileImportedSpeedGestures(preferences, appliedKeys)
            if (playbackSpeedChanged) {
                PlayerSettingsStore.reconcilePlaybackSpeedSelections(preferences)
            }
            when {
                KEY_END_SCREEN_NEXT_PROMPT_MODE.name in appliedKeys -> {
                    val mode = EndScreenNextPromptMode.fromValue(
                        preferences[KEY_END_SCREEN_NEXT_PROMPT_MODE] ?: EndScreenNextPromptMode.BOTTOM_RIGHT_COUNTDOWN.value
                    )
                    preferences[KEY_END_SCREEN_NEXT_PROMPT_MODE] = mode.value
                    val legacyFlags = resolveLegacyEndScreenPromptFlags(mode)
                    preferences[KEY_NEXT_WATCH_HINT_ENABLED] = legacyFlags.nextWatchHintEnabled
                    preferences[KEY_END_SCREEN_NEXT_COUNTDOWN_ENABLED] = legacyFlags.endScreenNextCountdownEnabled
                }
                KEY_NEXT_WATCH_HINT_ENABLED.name in appliedKeys ||
                    KEY_END_SCREEN_NEXT_COUNTDOWN_ENABLED.name in appliedKeys -> {
                    val migratedMode = resolveEndScreenNextPromptMode(
                        storedModeValue = null,
                        legacyNextWatchHintEnabled = preferences[KEY_NEXT_WATCH_HINT_ENABLED],
                        legacyEndScreenCountdownEnabled = preferences[KEY_END_SCREEN_NEXT_COUNTDOWN_ENABLED],
                    )
                    preferences[KEY_END_SCREEN_NEXT_PROMPT_MODE] = migratedMode.value
                    val legacyFlags = resolveLegacyEndScreenPromptFlags(migratedMode)
                    preferences[KEY_NEXT_WATCH_HINT_ENABLED] = legacyFlags.nextWatchHintEnabled
                    preferences[KEY_END_SCREEN_NEXT_COUNTDOWN_ENABLED] = legacyFlags.endScreenNextCountdownEnabled
                }
            }
            when {
                KEY_FEED_SOURCES.name in appliedKeys -> {
                    val resolved = decodeFeedSources(preferences[KEY_FEED_SOURCES])
                    preferences[KEY_FEED_SOURCES] = encodeFeedSources(resolved)
                    preferences[KEY_FEED_API_TYPE] = deriveLegacyFeedApiType(resolved).value
                }
                KEY_FEED_API_TYPE.name in appliedKeys -> {
                    val legacy = FeedApiType.fromValue(preferences[KEY_FEED_API_TYPE] ?: FeedApiType.WEB.value)
                    val resolved = resolveFeedSourcesFromLegacyType(legacy)
                    preferences[KEY_FEED_SOURCES] = encodeFeedSources(resolved)
                    preferences[KEY_FEED_API_TYPE] = deriveLegacyFeedApiType(resolved).value
                }
            }
        }
        ContentDisplayPreferences.syncRememberPlayerAdjustments(updated)
        if (playbackSpeedChanged) {
            PlayerSettingsStore.syncPlaybackSpeedCache(context, updated)
        }
        syncSettingsCaches(context, updated, appliedKeys.toSet())

        return SettingsShareApplyResult(
            appliedKeys = appliedKeys.distinct().sorted(),
            skippedKeys = skippedKeys.distinct().sorted()
        )
            }
    }

    internal suspend fun reconcileRestoredSettings(context: Context) {
        with(SettingsManager) {
        val preferences = context.settingsDataStore.data.first()
        syncSettingsCaches(context, preferences, appliedKeys = null)
        ContentDisplayPreferences.syncRememberPlayerAdjustments(preferences)
        PlayerSettingsStore.syncPlaybackSpeedCache(context, preferences)
        val telemetry = telemetryPreferences(preferences)
        context.getSharedPreferences("privacy_mode", Context.MODE_PRIVATE).edit()
            .putBoolean("enabled", telemetry.privacyModeEnabled)
            .putBoolean("search_history_recording_enabled", preferences[KEY_SEARCH_HISTORY_RECORDING_ENABLED] ?: true)
            .apply()
        context.getSharedPreferences("crash_tracking", Context.MODE_PRIVATE).edit()
            .putBoolean("enabled", telemetry.crashTrackingEnabled).apply()
        context.getSharedPreferences("analytics_tracking", Context.MODE_PRIVATE).edit()
            .putBoolean("enabled", telemetry.analyticsEnabled).apply()
        val agreementAccepted = com.android.purebilibili.feature.agreement.UserAgreementStore.isAccepted(context)
        withContext(Dispatchers.Main.immediate) {
            val crashEnabled = com.android.purebilibili.feature.agreement.shouldEnableStartupTelemetry(
                agreementAccepted, telemetry.crashTrackingEnabled,
            )
            com.android.purebilibili.core.util.CrashReporter.setEnabled(crashEnabled)
            com.android.purebilibili.core.performance.Android17Diagnostics.updateEnabled(context, crashEnabled)
            com.android.purebilibili.core.util.AnalyticsHelper.setEnabled(
                com.android.purebilibili.feature.agreement.shouldEnableStartupTelemetry(
                    agreementAccepted, telemetry.analyticsEnabled,
                ),
            )
            com.android.purebilibili.feature.tile.IncognitoModeTileService.requestListeningState(context)
        }
            }
    }

    private fun syncSettingsCaches(context: Context, preferences: Preferences, appliedKeys: Set<String>?) {
        with(SettingsManager) {
        fun <T> imported(key: Preferences.Key<T>, default: T): T? =
            if (appliedKeys == null || key.name in appliedKeys) preferences[key] ?: default else null

        context.getSharedPreferences("quality_settings", Context.MODE_PRIVATE).edit().apply {
            imported(KEY_WIFI_QUALITY, 80)?.let { putInt("wifi_quality", it) }
            imported(KEY_MOBILE_QUALITY, 64)?.let { putInt("mobile_quality", it) }
            imported(KEY_VIDEO_CODEC, "hev1")?.let { putString("video_codec", it) }
            imported(KEY_VIDEO_SECOND_CODEC, "avc1")?.let { putString("video_second_codec", it) }
            imported(KEY_AUDIO_QUALITY, -1)?.let { putInt("audio_quality", it) }
            imported(defaultAudioQualityPreferenceKey, com.android.purebilibili.core.store.player.DEFAULT_AUDIO_QUALITY_FOLLOW_LAST)
                ?.let { putInt("default_audio_quality", it) }
            imported(KEY_AUTO_HIGHEST_QUALITY, false)?.let { putBoolean("auto_highest_quality", it) }
        }.apply()
        context.getSharedPreferences("mini_player", Context.MODE_PRIVATE).edit().apply {
            imported(KEY_MINI_PLAYER_MODE, MiniPlayerMode.OFF.value)?.let { putInt("mode", it) }
            imported(KEY_STOP_PLAYBACK_ON_EXIT, true)?.let { putBoolean("stop_playback_on_exit", it) }
            imported(KEY_BACKGROUND_PLAYBACK_ENABLED, false)?.let { putBoolean("background_playback_enabled", it) }
            imported(KEY_LOUDNESS_NORMALIZATION_ENABLED, false)?.let { putBoolean(KEY_LOUDNESS_NORMALIZATION_ENABLED.name, it) }
            imported(KEY_SLEEP_TIMER_FADE_OUT_ENABLED, true)?.let { putBoolean(KEY_SLEEP_TIMER_FADE_OUT_ENABLED.name, it) }
            imported(KEY_SLEEP_TIMER_FADE_DURATION_SEC, SLEEP_TIMER_FADE_DURATION_DEFAULT_SEC)?.let {
                putInt(KEY_SLEEP_TIMER_FADE_DURATION_SEC.name, normalizeSleepTimerFadeDurationSec(it))
            }
            imported(KEY_AUDIO_SPECTRUM_ENABLED, false)?.let { putBoolean(KEY_AUDIO_SPECTRUM_ENABLED.name, it) }
            imported(KEY_AUDIO_NOW_PLAYING_BAR_ENABLED, true)?.let { putBoolean(KEY_AUDIO_NOW_PLAYING_BAR_ENABLED.name, it) }
            imported(KEY_AUDIO_FOCUS_ENABLED, true)?.let { putBoolean("audio_focus_enabled", it) }
            imported(KEY_AUDIO_MODE_AUTO_PIP_ENABLED, false)?.let { putBoolean("audio_mode_auto_pip_enabled", it) }
        }.apply()
        context.getSharedPreferences("auto_play_cache", Context.MODE_PRIVATE).edit().apply {
            imported(KEY_AUTO_PLAY, true)?.let { putBoolean("auto_play_enabled", it) }
            imported(KEY_EXTERNAL_PLAYLIST_AUTO_CONTINUE, true)?.let { putBoolean(CACHE_KEY_EXTERNAL_PLAYLIST_AUTO_CONTINUE, it) }
            imported(KEY_SPACE_COLLECTION_CONTINUE_TO_UPLOADS, false)?.let { putBoolean(CACHE_KEY_SPACE_COLLECTION_CONTINUE_TO_UPLOADS, it) }
            imported(KEY_CLICK_TO_PLAY, true)?.let { putBoolean("click_to_play_enabled", it) }
            imported(KEY_RESILIENT_VIDEO_BUFFER, false)?.let { putBoolean(CACHE_KEY_RESILIENT_VIDEO_BUFFER, it) }
        }.apply()
        imported(KEY_PLAYBACK_COMPLETION_BEHAVIOR, PlaybackCompletionBehavior.CONTINUE_CURRENT_LOGIC.value)?.let {
            syncPlaybackCompletionCache(context, PlaybackCompletionBehavior.fromValue(it))
        }
        context.getSharedPreferences(LONG_PRESS_SPEED_LOCK_CACHE_PREFS, Context.MODE_PRIVATE).edit().apply {
            imported(KEY_LONG_PRESS_SPEED_LOCK_ENABLED, false)?.let { putBoolean(CACHE_KEY_LONG_PRESS_SPEED_LOCK_ENABLED, it) }
            imported(KEY_LONG_PRESS_SPEED_LOCK_FEEDBACK_ENABLED, true)?.let { putBoolean(CACHE_KEY_LONG_PRESS_SPEED_LOCK_FEEDBACK_ENABLED, it) }
            imported(KEY_LONG_PRESS_SPEED_HINT_HIDDEN, false)?.let { putBoolean(CACHE_KEY_LONG_PRESS_SPEED_HINT_HIDDEN, it) }
            imported(KEY_LONG_PRESS_SPEED_HINT_STYLE, LongPressSpeedHintStyle.RING.storageValue)?.let {
                putString(CACHE_KEY_LONG_PRESS_SPEED_HINT_STYLE, LongPressSpeedHintStyle.fromStorageValue(it).storageValue)
            }
        }.apply()
        imported(KEY_PORTRAIT_SINGLE_TAP_ACTION, PortraitSingleTapAction.TOGGLE_CONTROLS.storageValue)?.let {
            context.getSharedPreferences(PORTRAIT_INTERACTION_CACHE_PREFS, Context.MODE_PRIVATE)
                .edit()
                .putString(CACHE_KEY_PORTRAIT_SINGLE_TAP_ACTION, PortraitSingleTapAction.fromStorageValue(it).storageValue)
                .apply()
        }
        fun syncToggle(key: Preferences.Key<Boolean>, file: String, cacheKey: String, default: Boolean) {
            imported(key, default)?.let {
                context.getSharedPreferences(file, Context.MODE_PRIVATE).edit().putBoolean(cacheKey, it).apply()
            }
        }
        syncToggle(KEY_AUTO_ROTATE_ENABLED, "auto_rotate_cache", "enabled", false)
        syncToggle(KEY_HAPTIC_FEEDBACK_ENABLED, "haptic_cache", "enabled", true)
        syncToggle(KEY_SHOW_ONLINE_COUNT, "video_overlay_cache", "show_online_count", false)
        syncToggle(KEY_HIDE_VIDEO_PAGE_STATUS_BAR, VIDEO_PAGE_STATUS_BAR_CACHE_PREFS, CACHE_KEY_HIDE_VIDEO_PAGE_STATUS_BAR, false)
        if (appliedKeys == null || KEY_HORIZONTAL_ADAPTATION.name in appliedKeys) {
            context.getSharedPreferences(HORIZONTAL_ADAPTATION_CACHE_PREFS, Context.MODE_PRIVATE).edit().apply {
                val enabled = preferences[KEY_HORIZONTAL_ADAPTATION]
                if (enabled == null) remove(CACHE_KEY_HORIZONTAL_ADAPTATION)
                else putBoolean(CACHE_KEY_HORIZONTAL_ADAPTATION, enabled)
            }.apply()
        }
        imported(KEY_COMMENT_DEFAULT_SORT_MODE, 3)?.let {
            context.getSharedPreferences("comment_settings", Context.MODE_PRIVATE).edit().putInt("default_sort_mode", it).apply()
        }
        context.getSharedPreferences("theme_cache", Context.MODE_PRIVATE).edit().apply {
            imported(KEY_THEME_MODE, AppThemeMode.FOLLOW_SYSTEM.value)?.let { putInt("theme_mode", it) }
            imported(KEY_DARK_THEME_STYLE, DarkThemeStyle.DEFAULT.value)?.let { putInt("dark_theme_style", it) }
            imported(KEY_DARK_SCHEDULE_ENABLED, false)?.let { putBoolean("dark_theme_schedule_enabled", it) }
            imported(KEY_DARK_SCHEDULE_START, 22 * 60)?.let { putInt("dark_theme_schedule_start_minute", it) }
            imported(KEY_DARK_SCHEDULE_END, 7 * 60)?.let { putInt("dark_theme_schedule_end_minute", it) }
            imported(KEY_APP_LANGUAGE, AppLanguage.FOLLOW_SYSTEM.value)?.let { putInt("app_language", it) }
            imported(KEY_APP_ICON_STYLE, resolveAppIconStylePreference(null).name)?.let { putString("app_icon_style", it) }
            imported(KEY_APP_LIST_ITEM_STYLE, resolveAppListItemStylePreference(null).name)?.let { putString("app_list_item_style", it) }
            imported(KEY_SETTINGS_ICON_GLYPHS, SettingsIconGlyphs.fromStorageValue(null).name)?.let { putString(KEY_SETTINGS_ICON_GLYPHS.name, it) }
        }.apply()
        val dataSaverPrefs = context.getSharedPreferences("data_saver", Context.MODE_PRIVATE)
        dataSaverPrefs.edit().apply {
            imported(KEY_DATA_SAVER_MODE, DataSaverMode.OFF.value)?.let { putInt("mode", it) }
            imported(KEY_PLAYBACK_MEDIA_CACHE_LIMIT_MB, PlaybackMediaCacheLimitPreset.DEFAULT_LIMIT_MB)?.let {
                putInt("playback_media_cache_limit_mb", it)
            }
            imported(KEY_PLAYBACK_BANDWIDTH_LIMIT_PRESET, PlaybackBandwidthLimitPreset.OFF.value)?.let {
                putInt("playback_bandwidth_limit_preset", it)
            }
            imported(KEY_PLAYBACK_BANDWIDTH_LIMIT_SCOPE, PlaybackBandwidthLimitScope.FOLLOW_DATA_SAVER.value)?.let {
                putInt("playback_bandwidth_limit_scope", it)
            }
        }.apply()
        imported(KEY_HW_DECODE, true)?.let { PlayerSettingsCache.setHwDecodeEnabled(context, it) }
        imported(KEY_RESUME_PLAYBACK_PROMPT_ENABLED, true)?.let {
            context.getSharedPreferences(RESUME_PROMPT_CACHE_PREFS, Context.MODE_PRIVATE).edit()
                .putBoolean(CACHE_KEY_RESUME_PROMPT_ENABLED, it).apply()
        }
        context.getSharedPreferences(VIDEO_NOTE_CACHE_PREFS, Context.MODE_PRIVATE).edit().apply {
            imported(KEY_VIDEO_NOTE_ENABLED, true)?.let { putBoolean(CACHE_KEY_VIDEO_NOTE_ENABLED, it) }
            imported(KEY_VIDEO_NOTE_DEFAULT_COLLAPSED, true)?.let { putBoolean(CACHE_KEY_VIDEO_NOTE_DEFAULT_COLLAPSED, it) }
        }.apply()
        if (appliedKeys == null ||
            KEY_FEED_SOURCES.name in appliedKeys ||
            KEY_FEED_API_TYPE.name in appliedKeys ||
            KEY_HOME_REFRESH_COUNT.name in appliedKeys
        ) {
            val legacy = preferences[KEY_FEED_API_TYPE]?.let(FeedApiType::fromValue)
            val resolvedSources = decodeFeedSources(preferences[KEY_FEED_SOURCES], legacy)
            val encodedSources = encodeFeedSources(resolvedSources)
            val derivedLegacy = deriveLegacyFeedApiType(resolvedSources)
            context.getSharedPreferences("feed_api", Context.MODE_PRIVATE).edit().apply {
                if (appliedKeys == null || KEY_FEED_SOURCES.name in appliedKeys || KEY_FEED_API_TYPE.name in appliedKeys) {
                    putString("sources", encodedSources)
                    putInt("type", derivedLegacy.value)
                }
                imported(KEY_HOME_REFRESH_COUNT, DEFAULT_HOME_REFRESH_COUNT)?.let {
                    putInt("home_refresh_count", normalizeHomeRefreshCount(it))
                }
            }.apply()
        }
            }
    }
}
