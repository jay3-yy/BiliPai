package com.android.bilipai.tv

import android.app.Activity
import android.app.LocaleManager
import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import java.util.Locale

internal object TvLocaleHelper {
    private const val PREFS_NAME = "tv_preferences"
    private const val KEY_APP_LANGUAGE = "app_language"

    fun wrapContext(base: Context): Context {
        val tag = base.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_APP_LANGUAGE, "")
            .orEmpty()
            .trim()
        if (tag.isEmpty()) return base
        val locale = Locale.forLanguageTag(tag)
        val config = Configuration(base.resources.configuration)
        config.setLocales(LocaleList(locale))
        return base.createConfigurationContext(config)
    }

    fun applyAppLanguage(context: Context, languageTag: String) {
        TvPreferences(context).appLanguage = languageTag
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val localeManager = context.getSystemService(LocaleManager::class.java)
            if (localeManager != null) {
                val locales = if (languageTag.isBlank()) {
                    LocaleList.getEmptyLocaleList()
                } else {
                    LocaleList(Locale.forLanguageTag(languageTag))
                }
                localeManager.applicationLocales = locales
            }
        }
        findActivity(context)?.recreate()
    }

    private tailrec fun findActivity(context: Context): Activity? = when (context) {
        is Activity -> context
        is ContextWrapper -> findActivity(context.baseContext)
        else -> null
    }
}
