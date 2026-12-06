package com.dileekey.app

import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import org.json.JSONArray

object ClipboardHistory {
    private const val PREF_NAME = "dilee_clipboard"
    private const val KEY_ITEMS = "items_json"
    private const val KEY_IGNORED = "ignored_clip"
    private const val MAX_ITEMS = 20

    fun getItems(context: Context): List<String> {
        val raw = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getString(KEY_ITEMS, "[]") ?: "[]"
        val list = mutableListOf<String>()
        runCatching {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val s = arr.optString(i, "")
                if (s.isNotBlank()) list.add(s)
            }
        }
        return list
    }

    fun addItem(context: Context, text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val current = getItems(context).toMutableList()
        current.remove(clean)
        current.add(0, clean)
        val trimmed = current.take(MAX_ITEMS)
        val arr = JSONArray()
        for (item in trimmed) arr.put(item)
        prefs.edit()
            .putString(KEY_ITEMS, arr.toString())
            .remove(KEY_IGNORED)
            .apply()
    }

    fun syncFromSystem(context: Context) {
        runCatching {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
            if (cm.hasPrimaryClip()) {
                val clip = cm.primaryClip
                if (clip != null && clip.itemCount > 0) {
                    val txt = clip.getItemAt(0).coerceToText(context)?.toString()?.trim()
                    if (!txt.isNullOrBlank()) {
                        val ignored = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                            .getString(KEY_IGNORED, null)
                        if (txt != ignored) {
                            addItem(context, txt)
                        }
                    }
                }
            }
        }
    }

    fun removeItem(context: Context, text: String) {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val current = getItems(context).toMutableList()
        current.remove(text)
        val arr = JSONArray()
        for (item in current) arr.put(item)

        val editor = prefs.edit().putString(KEY_ITEMS, arr.toString())
        val sysText = currentSystemClip(context)
        if (sysText == text.trim()) {
            editor.putString(KEY_IGNORED, sysText)
            clearSystemClipSafely(context)
        }
        editor.apply()
    }

    fun clear(context: Context) {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val editor = prefs.edit().putString(KEY_ITEMS, "[]")
        val sysText = currentSystemClip(context)
        if (!sysText.isNullOrBlank()) {
            editor.putString(KEY_IGNORED, sysText)
        }
        clearSystemClipSafely(context)
        editor.apply()
    }

    private fun currentSystemClip(context: Context): String? {
        return runCatching {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return null
            if (!cm.hasPrimaryClip()) return null
            cm.primaryClip?.takeIf { it.itemCount > 0 }
                ?.getItemAt(0)?.coerceToText(context)?.toString()?.trim()
        }.getOrNull()
    }

    private fun clearSystemClipSafely(context: Context) {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                cm?.clearPrimaryClip()
            }
        }
    }
}
