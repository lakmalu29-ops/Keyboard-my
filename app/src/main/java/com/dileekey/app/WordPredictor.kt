package com.dileekey.app

import android.content.Context
import org.json.JSONObject
import kotlin.math.min

object WordPredictor {
    private const val DICT_PREF = "dilee_word_freq"
    private const val KEY_JSON = "freq_map"

    private val commonSinhalaWords = listOf(
        "මචං", "කොහොමද", "හොඳයි", "ස්තූතියි", "ආයුබෝවන්", "සුභ", "උදෑසනක්", "රාත්‍රියක්",
        "දවසක්", "ලස්සනයි", "හරි", "නෑ", "ඔව්", "මම", "ඔයා", "අපි", "එයා", "ඔහු", "ඇය",
        "කරන්න", "වෙන්න", "ගන්න", "දෙන්න", "බලන්න", "කියන්න", "අහන්න", "යන්න", "එන්න", "ඉන්න",
        "තියෙනවා", "නැද්ද", "පුළුවන්", "බෑ", "ඕනේ", "එපා", "දැන්", "හෙට", "අද", "ඊයේ",
        "ගෙදර", "වැඩ", "මොකද", "මොකක්ද", "ඇයි", "කවදාද", "කොහෙද", "කීයද", "කවුද",
        "අම්මා", "තාත්තා", "අයියා", "අක්කා", "නංගි", "මල්ලි", "යාළුවා", "සිංහල", "ලංකාව",
        "ලංකාවේ", "කොළඹ", "නුවර", "ගාල්ල", "ගම", "පාසල", "විභාගය", "පොත", "දුරකථනය",
        "කෑම", "වතුර", "තේ", "කෝපි", "බත්", "පාන්", "මස්", "මාළු", "එළවළු", "පළතුරු",
        "සතුටුයි", "දුකයි", "තරහයි", "බයයි", "අමාරුයි", "ලේසියි", "වේගවත්", "අලුත්", "පරණ",
        "ලොකු", "පොඩි", "හොඳ", "නරක", "සැමට", "ඔබට", "මට", "අපට", "එයාට", "කාටද",
        "ඉක්මනින්", "හෙමින්", "පසුව", "කලින්", "එක්ක", "නැතුව", "වගේ", "නිසා", "නම්", "විතරයි",
        "සමාවෙන්න", "කරුණාකර", "බොහොම", "ගොඩක්", "ටිකක්", "වැඩියි", "අඩුයි", "සම්පූර්ණ",
        "වැඩේ", "ගොඩ", "එළ", "සුපිරි", "නියමයි", "මරු", "ආදරෙයි", "මතකයි", "අමතක",
        "දන්නවා", "දන්නේ", "නොදනී", "හිතනවා", "කරනවා", "වෙනවා", "යනවා", "එනවා", "ඉන්නවා",
        "බලනවා", "කියනවා", "ලියනවා", "කියවනවා", "අහනවා", "ගන්නවා", "දෙනවා", "හදනවා"
    )

    private val typoCorrections = mapOf(
        "කොහොමධ" to "කොහොමද",
        "හොදයි" to "හොඳයි",
        "හොද" to "හොඳ",
        "ස්තුතියි" to "ස්තූතියි",
        "ආයුබොවන්" to "ආයුබෝවන්",
        "ලස්සනඉ" to "ලස්සනයි",
        "සුබ" to "සුභ",
        "පුලුවන්" to "පුළුවන්",
        "පුලුවං" to "පුළුවන්",
        "තියනවා" to "තියෙනවා",
        "ලංකාවෙ" to "ලංකාවේ",
        "දන්නෙ" to "දන්නේ",
        "ඔනෙ" to "ඕනේ",
        "ඔන" to "ඕනේ",
        "මචන්" to "මචං",
        "එල" to "එළ",
        "නැද්ධ" to "නැද්ද",
        "මොකක්ධ" to "මොකක්ද",
        "සමාවෙන්ඩ" to "සමාවෙන්න",
        "කරන්ඩ" to "කරන්න",
        "යන්ඩ" to "යන්න",
        "එන්ඩ" to "එන්න",
        "ගන්ඩ" to "ගන්න",
        "බලන්ඩ" to "බලන්න"
    )

    private val commonEnglishWords = listOf(
        "hello", "thanks", "thank", "please", "sorry", "good", "morning", "night",
        "how", "are", "you", "what", "when", "where", "why", "okay", "yes", "no",
        "brother", "friend", "home", "work", "time", "today", "tomorrow", "love"
    )

    private var cachedFreq: MutableMap<String, Int>? = null

    private fun loadFreq(context: Context): MutableMap<String, Int> {
        cachedFreq?.let { return it }
        val map = mutableMapOf<String, Int>()
        val raw = context.getSharedPreferences(DICT_PREF, Context.MODE_PRIVATE).getString(KEY_JSON, "{}") ?: "{}"
        runCatching {
            val obj = JSONObject(raw)
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                map[k] = obj.optInt(k, 1)
            }
        }
        cachedFreq = map
        return map
    }

    private fun saveFreq(context: Context, map: Map<String, Int>) {
        // Keep top 400 most used words so storage stays tiny & fast
        val trimmed = if (map.size > 400) {
            map.entries.sortedByDescending { it.value }.take(400).associate { it.key to it.value }
        } else map
        val obj = JSONObject()
        for ((k, v) in trimmed) obj.put(k, v)
        context.getSharedPreferences(DICT_PREF, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_JSON, obj.toString())
            .apply()
    }

    fun learnWord(context: Context, word: String) {
        val clean = word.trim()
        if (clean.length < 2) return
        val map = loadFreq(context)
        map[clean] = (map[clean] ?: 0) + 1
        saveFreq(context, map)
    }

    fun clearLearned(context: Context) {
        cachedFreq = mutableMapOf()
        context.getSharedPreferences(DICT_PREF, Context.MODE_PRIVATE).edit().clear().apply()
    }

    fun getSuggestions(context: Context, prefix: String, isSinhala: Boolean): List<String> {
        val freq = loadFreq(context)
        val q = prefix.trim()

        if (q.isEmpty()) {
            // Show top frequently typed words when idle
            val learned = freq.entries
                .filter { if (isSinhala) containsSinhala(it.key) else !containsSinhala(it.key) }
                .sortedByDescending { it.value }
                .map { it.key }
            val defaults = if (isSinhala) listOf("කොහොමද", "මචං", "හොඳයි") else listOf("hello", "okay", "thanks")
            return (learned + defaults).distinct().take(3)
        }

        val learnedMatches = freq.entries
            .filter { it.key.startsWith(q, ignoreCase = !isSinhala) && it.key != q }
            .sortedByDescending { it.value }
            .map { it.key }

        val dict = if (isSinhala) commonSinhalaWords else commonEnglishWords
        val dictMatches = dict.filter { it.startsWith(q, ignoreCase = !isSinhala) && it != q }

        return (listOf(q) + learnedMatches + dictMatches).distinct().take(3)
    }

    fun autoCorrectSinhala(context: Context, word: String): String {
        val w = word.trim()
        if (w.length < 2) return w

        // 1. Direct typo table check
        typoCorrections[w]?.let { return it }

        val freq = loadFreq(context)
        // 2. If already known in user's learned words or built-in dictionary, keep it!
        if (freq.containsKey(w) || commonSinhalaWords.contains(w)) return w

        // 3. Fuzzy match against learned words (freq >= 2) + common dictionary
        val candidates = freq.filter { it.value >= 2 && containsSinhala(it.key) }.keys + commonSinhalaWords
        val maxDist = if (w.length >= 5) 2 else 1

        var bestMatch: String? = null
        var bestDist = maxDist + 1

        for (cand in candidates) {
            if (kotlin.math.abs(cand.length - w.length) > maxDist) continue
            val d = levenshtein(w, cand)
            if (d < bestDist) {
                bestDist = d
                bestMatch = cand
            }
        }
        return bestMatch ?: w
    }

    private fun containsSinhala(s: String): Boolean = s.any { it in '඀'..'෿' }

    private fun levenshtein(a: String, b: String): Int {
        val dp = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            var prev = i - 1
            dp[0] = i
            for (j in 1..b.length) {
                val temp = dp[j]
                dp[j] = if (a[i - 1] == b[j - 1]) prev else 1 + min(prev, min(dp[j], dp[j - 1]))
                prev = temp
            }
        }
        return dp[b.length]
    }
}
