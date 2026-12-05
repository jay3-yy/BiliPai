package com.Android.purebilibili.core.store

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.android.purebilibili.core.store.AppThemeSettings
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.theme.AppUiScalePreset
import com.android.purebilibili.core.theme.resolveEffectiveDensityMultiplier
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppUiScaleSettingsTest {
    @Test
    fun selectingPreviouslySavedPresetReplacesActiveFineTuning() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val original = SettingsManager.getAppThemeSettings(context).first()
        try {
            val preset = AppUiScalePreset.LARGE
            SettingsManager.setAppUiScalePreset(context, preset)
            SettingsManager.setAppDpiOverridePercent(context, 100)

            val fineTuning = SettingsManager.getAppThemeSettings(context).first()
            assertEquals(1f, effectiveScale(fineTuning), 0f)

            SettingsManager.setAppUiScalePreset(context, preset)

            val activePreset = SettingsManager.getAppThemeSettings(context).first()
            assertEquals(preset, activePreset.appUiScalePreset)
            assertEquals(0, activePreset.appDpiOverridePercent)
            assertEquals(1.08f, effectiveScale(activePreset), 0f)
        } finally {
            SettingsManager.setAppUiScalePreset(context, original.appUiScalePreset)
            SettingsManager.setAppDpiOverridePercent(context, original.appDpiOverridePercent)
        }
    }

    private fun effectiveScale(settings: AppThemeSettings): Float = resolveEffectiveDensityMultiplier(
        settings.appUiScalePreset,
        settings.appDpiOverridePercent.takeIf { it > 0 },
    )
}
