package com.dileekey.app

import android.content.Context

data class KeyboardThemeColors(
    val name: String,
    val bgHex: String,
    val keyHex: String,
    val specialKeyHex: String,
    val accentHex: String,
    val textHex: String
)

object KeyboardPrefs {
    private const val PREF_NAME = "dilee_key_prefs"

    val themes = listOf(
        KeyboardThemeColors("Cyber Dark", "#0B1120", "#283548", "#1E293B", "#38BDF8", "#FFFFFF"),
        KeyboardThemeColors("AMOLED Black", "#000000", "#1A1A1A", "#111111", "#10B981", "#FFFFFF"),
        KeyboardThemeColors("Midnight Purple", "#130924", "#2D1B4E", "#1E1136", "#C084FC", "#FFFFFF"),
        KeyboardThemeColors("Crimson Gamer", "#14090D", "#2E151D", "#1F0D13", "#FB7185", "#FFFFFF"),
        KeyboardThemeColors("Light Clean", "#E2E8F0", "#FFFFFF", "#CBD5E1", "#0284C7", "#0F172A")
    )

    fun getKeyHeightDp(context: Context): Int =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).getInt("key_height", 54)

    fun setKeyHeightDp(context: Context, value: Int) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit().putInt("key_height", value).apply()
    }

    fun getFontSizeSp(context: Context): Float =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).getFloat("font_size", 18f)

    fun setFontSizeSp(context: Context, value: Float) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit().putFloat("font_size", value).apply()
    }

    fun getThemeIndex(context: Context): Int =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).getInt("theme_idx", 0)
            .coerceIn(0, themes.lastIndex)

    fun setThemeIndex(context: Context, idx: Int) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit().putInt("theme_idx", idx).apply()
    }

    fun getShowNumberRow(context: Context): Boolean =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).getBoolean("num_row", true)

    fun setShowNumberRow(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit().putBoolean("num_row", enabled).apply()
    }

    fun getVibrate(context: Context): Boolean =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).getBoolean("vibrate", true)

    fun setVibrate(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit().putBoolean("vibrate", enabled).apply()
    }

    fun getSound(context: Context): Boolean =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).getBoolean("sound", false)

    fun setSound(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit().putBoolean("sound", enabled).apply()
    }
}
