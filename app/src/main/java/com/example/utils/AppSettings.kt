package com.example.utils

import android.content.Context
import android.content.SharedPreferences

object AppSettings {
    private const val PREF_NAME = "app_settings_prefs"
    private const val KEY_GEMINI_MODEL = "gemini_model"
    private const val KEY_CATEGORY_LOG = "category_log"
    private const val KEY_CATEGORY_OVERRIDES = "category_overrides"
    const val DEFAULT_MODEL = "gemini-3.6-flash"

    private fun getPrefs(context: Context): SharedPreferences {
        return context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
    }

    fun getGeminiModel(context: Context): String {
        return getPrefs(context).getString(KEY_GEMINI_MODEL, DEFAULT_MODEL) ?: DEFAULT_MODEL
    }

    fun setGeminiModel(context: Context, model: String) {
        getPrefs(context).edit().putString(KEY_GEMINI_MODEL, model.trim()).apply()
    }

    // --- Custom Category Overrides ---
    fun getCustomCategoryMap(context: Context): Map<String, String> {
        val raw = getPrefs(context).getString(KEY_CATEGORY_OVERRIDES, "") ?: ""
        if (raw.isBlank()) return emptyMap()
        return raw.split("\n")
            .filter { it.contains("->") }
            .mapNotNull { line ->
                val parts = line.split("->")
                if (parts.size == 2) {
                    parts[0].trim().lowercase() to parts[1].trim()
                } else null
            }.toMap()
    }

    fun setCustomCategory(context: Context, articleName: String, categoryName: String) {
        val map = getCustomCategoryMap(context).toMutableMap()
        map[articleName.trim().lowercase()] = categoryName.trim()
        val formatted = map.entries.joinToString("\n") { "${it.key} -> ${it.value}" }
        getPrefs(context).edit().putString(KEY_CATEGORY_OVERRIDES, formatted).apply()
    }

    // --- Category Log ---
    fun addCategoryLogEntry(context: Context, articleName: String, categoryName: String) {
        val currentLog = getCategoryLogText(context)
        val entry = "${articleName.trim()} -> ${categoryName.trim()}"
        val newLog = if (currentLog.isBlank()) entry else "$currentLog\n$entry"
        getPrefs(context).edit().putString(KEY_CATEGORY_LOG, newLog).apply()
    }

    fun getCategoryLogText(context: Context): String {
        return getPrefs(context).getString(KEY_CATEGORY_LOG, "") ?: ""
    }

    fun clearCategoryLog(context: Context) {
        getPrefs(context).edit().remove(KEY_CATEGORY_LOG).apply()
    }
}

