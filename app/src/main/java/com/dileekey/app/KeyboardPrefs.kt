package com.dileekey.app

import android.content.Context
import java.io.File

data class KeyboardThemeColors(
    val name: String,
    val bgHex: String,
    val keyHex: String,
    val specialKeyHex: String,
    val accentHex: String,
    val textHex: String
)

object KeyboardPrefs {
    const val PREF_NAME = "dilee_key_prefs"

    val themes = listOf(
        KeyboardThemeColors("Cyber Dark", "#0B1120", "#283548", "#1E293B", "#38BDF8", "#FFFFFF"),
        KeyboardThemeColors("AMOLED Black", "#000000", "#1A1A1A", "#111111", "#10B981", "#FFFFFF"),
        KeyboardThemeColors("Midnight Purple", "#130924", "#2D1B4E", "#1E1136", "#C084FC", "#FFFFFF"),
        KeyboardThemeColors("Crimson Gamer", "#14090D", "#2E151D", "#1F0D13", "#FB7185", "#FFFFFF"),
        KeyboardThemeColors("Light Clean", "#E2E8F0", "#FFFFFF", "#CBD5E1", "#0284C7", "#0F172A")
    )

    val fontColorOptions = listOf(
        "Auto" to "",
        "White" to "#FFFFFF",
        "Cyan" to "#38BDF8",
        "Green" to "#34D399",
        "Gold" to "#FBBF24",
        "Pink" to "#F472B6",
        "Red" to "#F87171",
        "Purple" to "#C084FC",
        "Black" to "#0F172A"
    )

    fun getKeyHeightDp(context: Context): Int =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).getInt("key_height", 46)

    fun setKeyHeightDp(context: Context, value: Int) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit().putInt("key_height", value).apply()
    }

    fun getFontSizeSp(context: Context): Float =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).getFloat("font_size", 18f)

    fun setFontSizeSp(context: Context, value: Float) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit().putFloat("font_size", value).apply()
    }

    fun getAllThemes(context: Context): List<KeyboardThemeColors> {
        val remote = RemoteConfigManager.getRemoteThemes(context)
        return if (remote.isEmpty()) themes else themes + remote
    }

    fun getThemeIndex(context: Context): Int {
        val all = getAllThemes(context)
        return context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).getInt("theme_idx", 0)
            .coerceIn(0, all.lastIndex)
    }

    fun setThemeIndex(context: Context, idx: Int) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit().putInt("theme_idx", idx).apply()
    }

    fun getFontColorHex(context: Context): String =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).getString("font_color", "") ?: ""

    fun setFontColorHex(context: Context, hex: String) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit().putString("font_color", hex).apply()
    }

    fun getShowNumberRow(context: Context): Boolean =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).getBoolean("num_row", false)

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


    fun getAutoCorrect(context: Context): Boolean =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).getBoolean("auto_correct", false)

    fun setAutoCorrect(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit().putBoolean("auto_correct", enabled).apply()
    }

    fun getKeyOpacityPercent(context: Context): Int =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).getInt("key_opacity", 55).coerceIn(0, 100)

    fun setKeyOpacityPercent(context: Context, value: Int) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit().putInt("key_opacity", value.coerceIn(0, 100)).apply()
    }

    fun getSnowEffect(context: Context): Boolean =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).getBoolean("snow_effect", true)

    fun setSnowEffect(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit().putBoolean("snow_effect", enabled).apply()
    }

    fun getShowSuggestions(context: Context): Boolean =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).getBoolean("show_suggestions", true)

    fun setShowSuggestions(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit().putBoolean("show_suggestions", enabled).apply()
    }

    fun getBgImageFile(context: Context): File = File(context.filesDir, "kb_bg.jpg")

    fun notifyBgImageChanged(context: Context) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putLong("bg_image_ts", System.currentTimeMillis())
            .apply()
    }

    fun clearBgImage(context: Context) {
        getBgImageFile(context).delete()
        notifyBgImageChanged(context)
    }
}
