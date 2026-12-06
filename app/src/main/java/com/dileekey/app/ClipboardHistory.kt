package com.dileekey.app

import android.content.ClipboardManager
import android.content.Context
import org.json.JSONArray

object ClipboardHistory {
    private const val PREF_NAME = "dilee_clipboard"
    private const val KEY_ITEMS = "items_json"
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
        val current = getItems(context).toMutableList()
        current.remove(clean)
        current.add(0, clean)
        val trimmed = current.take(MAX_ITEMS)
        val arr = JSONArray()
        for (item in trimmed) arr.put(item)
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ITEMS, arr.toString())
            .apply()
    }

    fun syncFromSystem(context: Context) {
        runCatching {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
            if (cm.hasPrimaryClip()) {
                val clip = cm.primaryClip
                if (clip != null && clip.itemCount > 0) {
                    val txt = clip.getItemAt(0).coerceToText(context)?.toString()
                    if (!txt.isNullOrBlank()) {
                        addItem(context, txt)
                    }
                }
            }
        }
    }

    fun removeItem(context: Context, text: String) {
        val current = getItems(context).toMutableList()
        current.remove(text)
        val arr = JSONArray()
        for (item in current) arr.put(item)
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ITEMS, arr.toString())
            .apply()
    }

    fun clear(context: Context) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ITEMS, "[]")
            .apply()
    }
}
