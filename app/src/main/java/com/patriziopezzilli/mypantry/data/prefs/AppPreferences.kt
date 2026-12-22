package com.patriziopezzilli.mypantry.data.prefs

import android.content.Context
import android.content.SharedPreferences

class AppPreferences(private val prefs: SharedPreferences) {
    var hasSeenOnboarding: Boolean
        get() = prefs.getBoolean("hasSeenOnboarding", false)
        set(value) = prefs.edit().putBoolean("hasSeenOnboarding", value).apply()

    var pantryCode: String?
        get() = prefs.getString("pantryCode", null)
        set(value) = prefs.edit().apply {
            if (value == null) remove("pantryCode") else putString("pantryCode", value)
        }.apply()

    fun getString(key: String, default: String? = null): String? = prefs.getString(key, default)
    fun setString(key: String, value: String?) = prefs.edit().apply {
        if (value == null) remove(key) else putString(key, value)
    }.apply()

    fun getBoolean(key: String, default: Boolean = false): Boolean = prefs.getBoolean(key, default)
    fun hasKey(key: String): Boolean = prefs.contains(key)
    fun setBoolean(key: String, value: Boolean) = prefs.edit().putBoolean(key, value).apply()

    fun getInt(key: String, default: Int = 0): Int = prefs.getInt(key, default)
    fun setInt(key: String, value: Int) = prefs.edit().putInt(key, value).apply()

    fun getLong(key: String, default: Long = 0L): Long = prefs.getLong(key, default)
    fun setLong(key: String, value: Long) = prefs.edit().putLong(key, value).apply()

    fun remove(key: String) = prefs.edit().remove(key).apply()

    fun getStringMap(key: String): MutableMap<String, String> {
        val raw = prefs.getString(key, null) ?: return mutableMapOf()
        val result = mutableMapOf<String, String>()
        raw.split("\n").forEach { line ->
            val idx = line.indexOf('=')
            if (idx > 0) {
                result[line.substring(0, idx)] = line.substring(idx + 1)
            }
        }
        return result
    }

    fun setStringMap(key: String, map: Map<String, String>) {
        val encoded = map.entries.joinToString("\n") { "${it.key}=${it.value}" }
        prefs.edit().putString(key, encoded).apply()
    }

    companion object {
        fun create(context: Context): AppPreferences {
            val prefs = context.getSharedPreferences("mypantry_prefs", Context.MODE_PRIVATE)
            return AppPreferences(prefs)
        }
    }
}
