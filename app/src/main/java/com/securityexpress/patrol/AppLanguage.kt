package com.securityexpress.patrol

import android.content.Context
import android.content.res.Configuration
import java.util.Locale

internal object AppLanguage {
    private const val PREFS = "app_language"
    private const val KEY_TAG = "tag"

    fun isChosen(context: Context): Boolean = currentTag(context) != null

    fun apply(context: Context, languageTag: String) {
        prefs(context).edit().putString(KEY_TAG, languageTag).commit()
    }

    fun wrap(context: Context): Context {
        val tag = currentTag(context) ?: return context
        val locale = Locale.forLanguageTag(tag)
        val config = Configuration(context.resources.configuration)
        config.setLocale(locale)
        config.setLayoutDirection(locale)
        return context.createConfigurationContext(config)
    }

    private fun currentTag(context: Context): String? {
        return prefs(context).getString(KEY_TAG, null)?.takeIf { it.isNotBlank() }
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
