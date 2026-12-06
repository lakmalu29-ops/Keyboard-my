package com.dileekey.app

import android.content.Context
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

object RemoteConfigManager {
    private const val PREF_NAME = "dilee_remote_cfg"
    private const val KEY_RAW_JSON = "raw_json"
    private const val KEY_LAST_FETCH = "last_fetch_ms"
    private const val FETCH_INTERVAL_MS = 30 * 1000L

    private val configUrls = listOf(
        "https://raw.githubusercontent.com/lakmalu29-ops/Keyboard-my/main/remote_config.json",
        "https://raw.githubusercontent.com/lakmalu29-ops/Keyboard-/main/remote_config.json"
    )

    private val executor = Executors.newSingleThreadExecutor()
    @Volatile private var cachedObj: JSONObject? = null
    @Volatile private var cachedThemes: List<KeyboardThemeColors>? = null
    @Volatile private var cachedTypos: Map<String, String>? = null

    private fun getObj(context: Context): JSONObject {
        cachedObj?.let { return it }
        val raw = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getString(KEY_RAW_JSON, "{}") ?: "{}"
        val obj = runCatching { JSONObject(raw) }.getOrDefault(JSONObject())
        cachedObj = obj
        return obj
    }

    fun fetchAsync(context: Context, force: Boolean = false, onDone: (() -> Unit)? = null) {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val last = prefs.getLong(KEY_LAST_FETCH, 0L)
        val now = System.currentTimeMillis()
        if (!force && (now - last) < FETCH_INTERVAL_MS) {
            onDone?.invoke()
            return
        }
        val appCtx = context.applicationContext
        executor.execute {
            for (urlStr in configUrls) {
                val success = runCatching {
                    val bustUrl = "$urlStr?t=${System.currentTimeMillis()}"
                    val conn = (URL(bustUrl).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 6000
                        readTimeout = 6000
                        useCaches = false
                        setRequestProperty("Cache-Control", "no-cache")
                    }
                    if (conn.responseCode in 200..299) {
                        val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                        val parsed = JSONObject(body)
                        cachedObj = parsed
                        cachedThemes = null
                        cachedTypos = null
                        appCtx.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                            .edit()
                            .putString(KEY_RAW_JSON, parsed.toString())
                            .putLong(KEY_LAST_FETCH, System.currentTimeMillis())
                            .apply()
                        appCtx.getSharedPreferences(KeyboardPrefs.PREF_NAME, Context.MODE_PRIVATE).edit().putLong("remote_cfg_ts", System.currentTimeMillis()).apply()
                        true
                    } else false
                }.getOrDefault(false)
                if (success) break
            }
            onDone?.invoke()
        }
    }

    fun isAppEnabled(context: Context): Boolean = getObj(context).optBoolean("app_enabled", true)

    fun isSnowAllowed(context: Context): Boolean = getObj(context).optBoolean("snow_effect", true)

    fun getDisabledMessage(context: Context): String =
        getObj(context).optString("disabled_message", "මෙම Dilee Key සංස්කරණය තාවකාලිකව අක්‍රිය කර ඇත.")

    fun getNoticeBanner(context: Context): String =
        getObj(context).optString("notice_banner", "").trim()

    fun getLatestVersionCode(context: Context): Int =
        getObj(context).optInt("latest_version_code", 0)

    fun getUpdateUrl(context: Context): String =
        getObj(context).optString("update_url", "").trim()

    fun getUpdateMessage(context: Context): String =
        getObj(context).optString("update_message", "අලුත් Dilee Key update එකක් ඇවිත් තියෙනවා!")

    fun getRemoteThemes(context: Context): List<KeyboardThemeColors> {
        cachedThemes?.let { return it }
        val list = mutableListOf<KeyboardThemeColors>()
        runCatching {
            val arr = getObj(context).optJSONArray("remote_themes") ?: return@runCatching
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val name = o.optString("name", "")
                val bg = o.optString("bgHex", "")
                val key = o.optString("keyHex", "")
                val sp = o.optString("specialKeyHex", "")
                val acc = o.optString("accentHex", "")
                val txt = o.optString("textHex", "")
                if (name.isNotBlank() && bg.startsWith("#") && key.startsWith("#") &&
                    sp.startsWith("#") && acc.startsWith("#") && txt.startsWith("#")) {
                    list.add(KeyboardThemeColors(name, bg, key, sp, acc, txt))
                }
            }
        }
        cachedThemes = list
        return list
    }

    fun getExtraTypos(context: Context): Map<String, String> {
        cachedTypos?.let { return it }
        val map = mutableMapOf<String, String>()
        runCatching {
            val obj = getObj(context).optJSONObject("extra_sinhala_typos") ?: return@runCatching
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next().trim()
                val v = obj.optString(k, "").trim()
                if (k.isNotEmpty() && v.isNotEmpty()) map[k] = v
            }
        }
        cachedTypos = map
        return map
    }
}
