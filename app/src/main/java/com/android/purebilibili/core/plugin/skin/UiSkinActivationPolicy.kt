package com.android.purebilibili.core.plugin.skin

import com.android.purebilibili.core.store.HomeHeaderBlurMode
import com.android.purebilibili.core.store.HomeSettings
import com.android.purebilibili.core.ui.AppLiquidGlassScene

/**
 * Describes which appearance/navigation settings are temporarily overridden while
 * a UI skin is active. Stored user preferences are never mutated; turning off the
 * skin restores all user preferences automatically.
 */
data class UiSkinSettingRestrictions(
    val isSkinActive: Boolean = false,
    val activeSkinName: String? = null,
    val restrictBottomBarFloating: Boolean = false,
    val restrictBottomBarGlassAndBlur: Boolean = false,
    val restrictTopBarGlassAndBlur: Boolean = false,
    val restrictAccentColor: Boolean = false,
) {
    val hasAnyRestriction: Boolean
        get() = restrictBottomBarFloating ||
            restrictBottomBarGlassAndBlur ||
            restrictTopBarGlassAndBlur ||
            restrictAccentColor

    fun isGlassSceneRestricted(scene: AppLiquidGlassScene): Boolean = when (scene) {
        AppLiquidGlassScene.BOTTOM_DOCK -> restrictBottomBarGlassAndBlur
        AppLiquidGlassScene.HOME_TOP_BAR,
        AppLiquidGlassScene.HOME_SEARCH -> restrictTopBarGlassAndBlur
        else -> false
    }
}

/**
 * Resolves a `#RRGGBB` global accent seed hex from the active skin's color tokens.
 * Returns `null` when no skin is active or the skin provides no accent/theme color token.
 */
fun resolveUiSkinAccentColorHex(
    uiSkinState: UiSkinState,
    darkTheme: Boolean = false,
): String? {
    val colors = uiSkinState.activeSkin?.takeIf { uiSkinState.enabled }?.manifest?.colors
        ?: return null
    val candidates = if (darkTheme) {
        listOf(
            colors.bottomBarSelectedDarkTint,
            colors.bottomBarSelectedTint,
            colors.coverTint,
            colors.topAtmosphereTint,
            colors.bottomBarTrimTint,
        )
    } else {
        listOf(
            colors.bottomBarSelectedTint,
            colors.coverTint,
            colors.topAtmosphereTint,
            colors.bottomBarTrimTint,
        )
    }
    return candidates.firstNotNullOfOrNull(::normalizeSkinHexRgbOrNull)
}

private fun normalizeSkinHexRgbOrNull(raw: String?): String? {
    val cleaned = raw?.trim()?.removePrefix("#") ?: return null
    val rgb = when (cleaned.length) {
        6 -> cleaned
        8 -> cleaned.substring(2)
        else -> return null
    }
    if (!rgb.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) return null
    return "#${rgb.uppercase()}"
}

fun resolveUiSkinSettingRestrictions(uiSkinState: UiSkinState): UiSkinSettingRestrictions {
    val activeSkin = uiSkinState.activeSkin?.takeIf { uiSkinState.enabled }
        ?: return UiSkinSettingRestrictions()
    val hasBottomBarSkin = uiSkinState.isSurfaceEnabled(UiSkinSurface.HOME_BOTTOM_BAR)
    val hasTopChromeSkin = uiSkinState.isSurfaceEnabled(UiSkinSurface.HOME_TOP_CHROME)
    val hasAccentColor = resolveUiSkinAccentColorHex(uiSkinState, darkTheme = false) != null ||
        resolveUiSkinAccentColorHex(uiSkinState, darkTheme = true) != null
    return UiSkinSettingRestrictions(
        isSkinActive = true,
        activeSkinName = activeSkin.displayName,
        restrictBottomBarFloating = hasBottomBarSkin,
        restrictBottomBarGlassAndBlur = hasBottomBarSkin,
        restrictTopBarGlassAndBlur = hasTopChromeSkin,
        restrictAccentColor = hasAccentColor,
    )
}

fun resolveUiSkinState(
    selection: UiSkinSelection,
    installedSkins: List<InstalledUiSkinPackage>
): UiSkinState {
    val normalizedFanNumber = selection.customFanNumber
        .filter(Char::isDigit)
        .take(8)
        .ifBlank { "000088" }
        .padStart(6, '0')
    if (!selection.enabled) {
        return UiSkinState(
            enabled = false,
            disabledSurfaces = selection.disabledSurfaces,
            customFanNumber = normalizedFanNumber,
            tonePolicy = selection.tonePolicy,
        )
    }
    val selectedInstallId = selection.selectedInstallId
    val rawSkin = if (!selectedInstallId.isNullOrBlank()) {
        installedSkins.firstOrNull { it.installId == selectedInstallId }
    } else {
        val selectedSkinId = selection.selectedSkinId
        if (selectedSkinId.isNullOrBlank()) {
            null
        } else {
            installedSkins.firstOrNull { it.manifest.skinId == selectedSkinId }
        }
    }
        ?: return UiSkinState(
            enabled = false,
            disabledSurfaces = selection.disabledSurfaces,
            customFanNumber = normalizedFanNumber,
            tonePolicy = selection.tonePolicy,
        )

    val supportedSurfaces = rawSkin.manifest.surfaces.filterTo(linkedSetOf()) { it.isSupportedSurface() }
    val activeSurfaces = if (selection.disabledSurfaces.isEmpty()) {
        supportedSurfaces
    } else {
        supportedSurfaces - selection.disabledSurfaces
    }
    val forcedColorMode = when (selection.tonePolicy) {
        UiSkinTonePolicy.AUTO -> rawSkin.manifest.colors.colorMode
        UiSkinTonePolicy.FORCE_LIGHT_BG -> "light"
        UiSkinTonePolicy.FORCE_DARK_BG -> "dark"
    }
    val effectiveManifest = rawSkin.manifest.copy(
        surfaces = activeSurfaces,
        colors = if (forcedColorMode != rawSkin.manifest.colors.colorMode) {
            rawSkin.manifest.colors.copy(colorMode = forcedColorMode)
        } else {
            rawSkin.manifest.colors
        }
    )
    val effectiveSkin = if (effectiveManifest == rawSkin.manifest) {
        rawSkin
    } else {
        rawSkin.copy(manifest = effectiveManifest)
    }
    return UiSkinState(
        enabled = true,
        activeSkin = effectiveSkin,
        availableSurfaces = supportedSurfaces,
        disabledSurfaces = selection.disabledSurfaces.filterTo(linkedSetOf()) { it.isSupportedSurface() },
        customFanNumber = normalizedFanNumber,
        tonePolicy = selection.tonePolicy,
    )
}

fun resolveUiSkinHomeSettings(
    homeSettings: HomeSettings,
    uiSkinState: UiSkinState
): HomeSettings {
    val restrictions = resolveUiSkinSettingRestrictions(uiSkinState)
    if (!restrictions.hasAnyRestriction) {
        return homeSettings
    }
    var effectiveGlassScenes = homeSettings.liquidGlassScenes
    if (restrictions.restrictBottomBarGlassAndBlur) {
        effectiveGlassScenes = effectiveGlassScenes.withEnabled(AppLiquidGlassScene.BOTTOM_DOCK, false)
    }
    if (restrictions.restrictTopBarGlassAndBlur) {
        effectiveGlassScenes = effectiveGlassScenes
            .withEnabled(AppLiquidGlassScene.HOME_TOP_BAR, false)
            .withEnabled(AppLiquidGlassScene.HOME_SEARCH, false)
    }
    return homeSettings.copy(
        isBottomBarFloating = if (restrictions.restrictBottomBarFloating) false else homeSettings.isBottomBarFloating,
        isBottomBarBlurEnabled = if (restrictions.restrictBottomBarGlassAndBlur) false else homeSettings.isBottomBarBlurEnabled,
        isBottomBarLiquidGlassEnabled = if (restrictions.restrictBottomBarGlassAndBlur) false else homeSettings.isBottomBarLiquidGlassEnabled,
        isHeaderBlurEnabled = if (restrictions.restrictTopBarGlassAndBlur) false else homeSettings.isHeaderBlurEnabled,
        headerBlurMode = if (restrictions.restrictTopBarGlassAndBlur) HomeHeaderBlurMode.ALWAYS_OFF else homeSettings.headerBlurMode,
        isTopBarLiquidGlassEnabled = if (restrictions.restrictTopBarGlassAndBlur) false else homeSettings.isTopBarLiquidGlassEnabled,
        isHomeSearchLiquidGlassEnabled = if (restrictions.restrictTopBarGlassAndBlur) false else homeSettings.isHomeSearchLiquidGlassEnabled,
        liquidGlassScenes = effectiveGlassScenes,
    )
}
