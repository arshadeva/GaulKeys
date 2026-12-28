package com.oscarmandala.gaulkeys

import android.content.Context

class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("gaulkeys", Context.MODE_PRIVATE)

    var apiKey: String
        get() = sp.getString("api_key", "") ?: ""
        set(v) = sp.edit().putString("api_key", v.trim()).apply()

    var model: String
        get() = sp.getString("model", DEFAULT_MODEL) ?: DEFAULT_MODEL
        set(v) = sp.edit().putString("model", v.trim().ifEmpty { DEFAULT_MODEL }).apply()

    var uk: Boolean
        get() = sp.getBoolean("uk", false)
        set(v) = sp.edit().putBoolean("uk", v).apply()

    /** 0 = santai, 1 = gaul, 2 = slang berat */
    var level: Int
        get() = sp.getInt("level", 1)
        set(v) = sp.edit().putInt("level", v).apply()

    var theme: Int
        get() = sp.getInt("theme", 0)
        set(v) = sp.edit().putInt("theme", v).apply()

    var vibrate: Boolean
        get() = sp.getBoolean("vibrate", true)
        set(v) = sp.edit().putBoolean("vibrate", v).apply()

    var recentEmoji: List<String>
        get() = (sp.getString("recent_emoji", "") ?: "").split(" ").filter { it.isNotEmpty() }
        set(v) = sp.edit().putString("recent_emoji", v.joinToString(" ")).apply()

    companion object {
        const val DEFAULT_MODEL = "gemini-3.5-flash-lite"
        val LEVELS = listOf("Santai", "Gaul", "Slang")
    }
}
