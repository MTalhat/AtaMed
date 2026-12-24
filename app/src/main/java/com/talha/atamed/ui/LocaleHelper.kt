package com.talha.atamed.ui

import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import java.util.Locale

object LocaleHelper {
    private const val PREFS_NAME = "atamed_locale_mirror"
    private const val KEY_LANG_TAG = "lang_tag"
    private const val KEY_CLASS_CODE = "class_code"

    /**
     * Resolves the effective app language tag:
     * - Manual override ("tr" or "en") always wins.
     * - Auto ("") maps 1TR/2TR/3TR -> "tr" and 1EN/2EN/3EN -> "en" regardless of device locale.
     * - Returns null only before a class has been selected (falls back to system locale).
     */
    fun resolveEffectiveTag(manualLanguageTag: String, selectedClass: String): String? {
        if (manualLanguageTag == "tr" || manualLanguageTag == "en") return manualLanguageTag
        if (selectedClass.endsWith("TR", ignoreCase = true)) return "tr"
        if (selectedClass.endsWith("EN", ignoreCase = true)) return "en"
        return null
    }

    /**
     * Persists manual language choice + class code and updates LocaleManager on API 33+
     * only when the effective locale actually differs (avoids recreation loops).
     * Returns true if the caller on API 26–32 should recreate the Activity.
     */
    fun saveAndApply(
        context: Context,
        manualLanguageTag: String,
        selectedClass: String,
    ): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val oldEffective = resolveEffectiveTag(
            prefs.getString(KEY_LANG_TAG, "").orEmpty(),
            prefs.getString(KEY_CLASS_CODE, "").orEmpty(),
        )
        val newEffective = resolveEffectiveTag(manualLanguageTag, selectedClass)

        prefs.edit()
            .putString(KEY_LANG_TAG, manualLanguageTag)
            .putString(KEY_CLASS_CODE, selectedClass)
            .apply()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val localeManager = context.getSystemService(LocaleManager::class.java)
            val currentTag = localeManager?.applicationLocales?.toLanguageTags().orEmpty()
            val targetTag = newEffective.orEmpty()
            if (currentTag != targetTag) {
                localeManager?.applicationLocales = if (targetTag.isEmpty()) {
                    LocaleList.getEmptyLocaleList()
                } else {
                    LocaleList.forLanguageTags(targetTag)
                }
            }
            return false
        }
        return oldEffective != newEffective
    }

    fun getSavedTag(context: Context): String =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_LANG_TAG, "")
            .orEmpty()

    fun getSavedClass(context: Context): String =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_CLASS_CODE, "")
            .orEmpty()

    fun wrapContext(base: Context): Context {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) return base
        val effective = resolveEffectiveTag(getSavedTag(base), getSavedClass(base)) ?: return base
        val locale = Locale.forLanguageTag(effective)
        Locale.setDefault(locale)
        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        return base.createConfigurationContext(config)
    }
}
