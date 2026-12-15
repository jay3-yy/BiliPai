package com.android.purebilibili.core.ui

import com.android.purebilibili.R
import com.android.purebilibili.core.store.SettingsIconGlyphs
import com.android.purebilibili.feature.home.components.BottomNavItem
import com.android.purebilibili.feature.home.components.resolvePhosphorBottomNavigationResource
import com.android.purebilibili.feature.settings.IconGlyphPreviewSample
import com.android.purebilibili.feature.settings.SettingsIconRole
import com.android.purebilibili.feature.settings.resolveIconGlyphPreviewPlan
import com.android.purebilibili.feature.settings.resolveSettingsIconResource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class GlobalPhosphorIconPolicyTest {

    @Test
    fun `storage parsing defaults to follow-theme original and supports all phosphor scopes`() {
        assertEquals(SettingsIconGlyphs.ORIGINAL, SettingsIconGlyphs.fromStorageValue(null))
        assertEquals(SettingsIconGlyphs.ORIGINAL, SettingsIconGlyphs.fromStorageValue("ORIGINAL"))
        assertEquals(SettingsIconGlyphs.PHOSPHOR, SettingsIconGlyphs.fromStorageValue("PHOSPHOR"))
        assertEquals(SettingsIconGlyphs.PHOSPHOR_GLOBAL, SettingsIconGlyphs.fromStorageValue("PHOSPHOR_GLOBAL"))
        assertEquals(SettingsIconGlyphs.ORIGINAL, SettingsIconGlyphs.fromStorageValue("UNKNOWN"))
    }

    @Test
    fun `global phosphor resolver is active only for PHOSPHOR_GLOBAL`() {
        assertNull(resolveGlobalPhosphorDrawableResolver(SettingsIconGlyphs.ORIGINAL))
        assertNull(resolveGlobalPhosphorDrawableResolver(SettingsIconGlyphs.PHOSPHOR))

        val resolver = resolveGlobalPhosphorDrawableResolver(SettingsIconGlyphs.PHOSPHOR_GLOBAL)
        assertNotNull(resolver)
        assertEquals(R.drawable.ph_arrow_left_24, resolver("ArrowBack", false))
        assertEquals(R.drawable.ph_arrow_up_24, resolver("ArrowUpward", false))
        assertEquals(R.drawable.ph_x_24, resolver("Close", false))
        assertEquals(R.drawable.ph_dots_three_vertical_24, resolver("MoreVert", false))
        assertEquals(R.drawable.ph_caret_left_24, resolver("KeyboardArrowLeft", false))
        assertEquals(R.drawable.ph_caret_right_24, resolver("KeyboardArrowRight", false))
        assertEquals(R.drawable.ph_caret_up_down_24, resolver("UnfoldMore", false))
        assertEquals(R.drawable.ph_sign_out_24, resolver("ExitToApp", false))
        assertEquals(R.drawable.ph_magnifying_glass_24, resolver("Search", false))
        assertEquals(R.drawable.ph_gear_24, resolver("Settings", false))
        assertEquals(R.drawable.ph_check_24, resolver("Check", false))
        assertEquals(R.drawable.ph_skip_back_24, resolver("SkipPrevious", true))
        assertEquals(R.drawable.ph_skip_forward_24, resolver("SkipNext", true))
    }

    @Test
    fun `global phosphor mapping distinguishes regular and fill variants for stateful interaction icons`() {
        assertEquals(R.drawable.ph_thumbs_up_24, resolveGlobalPhosphorDrawableRes("ThumbUpOffAlt", filled = false))
        assertEquals(R.drawable.ph_thumbs_up_fill_24, resolveGlobalPhosphorDrawableRes("ThumbUp", filled = true))
        assertEquals(R.drawable.ph_thumbs_down_24, resolveGlobalPhosphorDrawableRes("ThumbDown", filled = false))
        assertEquals(R.drawable.ph_thumbs_down_fill_24, resolveGlobalPhosphorDrawableRes("ThumbDown", filled = true))
        assertEquals(R.drawable.ph_heart_24, resolveGlobalPhosphorDrawableRes("FavoriteBorder", filled = false))
        assertEquals(R.drawable.ph_heart_fill_24, resolveGlobalPhosphorDrawableRes("Favorite", filled = true))
        assertEquals(R.drawable.ph_star_24, resolveGlobalPhosphorDrawableRes("StarBorder", filled = false))
        assertEquals(R.drawable.ph_star_fill_24, resolveGlobalPhosphorDrawableRes("Star", filled = true))
        assertEquals(R.drawable.ph_bookmark_simple_24, resolveGlobalPhosphorDrawableRes("BookmarkBorder", filled = false))
        assertEquals(R.drawable.ph_bookmark_simple_fill_24, resolveGlobalPhosphorDrawableRes("Bookmark", filled = true))
        assertEquals(R.drawable.ph_push_pin_24, resolveGlobalPhosphorDrawableRes("PushPin", filled = false))
        assertEquals(R.drawable.ph_push_pin_fill_24, resolveGlobalPhosphorDrawableRes("PushPin", filled = true))
        assertNull(resolveGlobalPhosphorDrawableRes("Bolt", filled = false))
    }

    @Test
    fun `bottom navigation phosphor icons provide distinct regular and fill states for every tab`() {
        BottomNavItem.entries.forEach { item ->
            val unselected = resolvePhosphorBottomNavigationResource(item, selected = false)
            val selected = resolvePhosphorBottomNavigationResource(item, selected = true)
            assertNotEquals(unselected, selected, "Expected distinct regular/fill Phosphor icons for $item")
        }
    }

    @Test
    fun `settings semantic roles use phosphor for both PHOSPHOR and PHOSPHOR_GLOBAL`() {
        val role = SettingsIconRole.NAVIGATION
        assertEquals(role.original, resolveSettingsIconResource(role))
        assertEquals(role.original, resolveSettingsIconResource(role, SettingsIconGlyphs.ORIGINAL))
        assertEquals(role.phosphor, resolveSettingsIconResource(role, SettingsIconGlyphs.PHOSPHOR))
        assertEquals(role.phosphor, resolveSettingsIconResource(role, SettingsIconGlyphs.PHOSPHOR_GLOBAL))
    }

    @Test
    fun `icon glyph preview strip differentiates original, global phosphor, and settings-only phosphor`() {
        val originalMiuix = resolveIconGlyphPreviewPlan(SettingsIconGlyphs.ORIGINAL, AppSemanticIconFamily.MIUIX)
        assertEquals(listOf(IconGlyphPreviewSample.BACK, IconGlyphPreviewSample.SEARCH, IconGlyphPreviewSample.LIKE, IconGlyphPreviewSample.SETTINGS), originalMiuix.map { it.sample })
        assertEquals(listOf(null, null, null, null), originalMiuix.map { it.phosphorResId })
        assertEquals(0.8f, originalMiuix[1].opticalScale)

        val globalPhosphor = resolveIconGlyphPreviewPlan(SettingsIconGlyphs.PHOSPHOR_GLOBAL, AppSemanticIconFamily.MIUIX)
        assertEquals(
            listOf(
                R.drawable.ph_arrow_left_24,
                R.drawable.ph_magnifying_glass_24,
                R.drawable.ph_thumbs_up_24,
                R.drawable.ph_gear_24,
            ),
            globalPhosphor.map { it.phosphorResId },
        )
        assertEquals(listOf(true, true, true, true), globalPhosphor.map { it.accentTint })
        assertEquals(1f, globalPhosphor[1].opticalScale)

        val settingsOnly = resolveIconGlyphPreviewPlan(SettingsIconGlyphs.PHOSPHOR, AppSemanticIconFamily.MATERIAL)
        assertEquals(listOf(null, null, null, R.drawable.ph_gear_24), settingsOnly.map { it.phosphorResId })
        assertEquals(listOf(false, false, false, true), settingsOnly.map { it.accentTint })
        assertEquals(1f, settingsOnly[1].opticalScale)
    }
}
