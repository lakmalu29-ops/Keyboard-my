package com.dileekey.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.Executors
import kotlin.math.min

object WordPredictor {
    private const val DICT_PREF = "dilee_word_freq"
    private const val KEY_JSON = "freq_map"
    private const val KEY_RECENT = "recent_list"
    private const val KEY_BIGRAM = "bigram_map"
    private const val PERSONAL_FILE = "personal_words.tsv"
    private const val MAX_PERSONAL_WORDS = 50_000

    private val fallbackSinhalaWords = listOf(
        "මචං", "කොහොමද", "හොඳයි", "ස්තූතියි", "ආයුබෝවන්", "සුභ", "උදෑසනක්", "රාත්‍රියක්",
        "දවසක්", "ලස්සනයි", "හරි", "නෑ", "නැහැ", "ඔව්", "මම", "ඔයා", "අපි", "එයා", "ඔහු", "ඇය",
        "කරන්න", "කරන්නේ", "කරපු", "කළා", "කරා", "වෙන්න", "වෙන්නේ", "වුණා", "ගන්න", "ගන්නේ",
        "දෙන්න", "දෙන්නේ", "දුන්නා", "බලන්න", "බලන්නේ", "බැලුවා", "කියන්න", "කියන්නේ", "කිව්වා",
        "අහන්න", "ඇහුවා", "යන්න", "යන්නේ", "ගියා", "එන්න", "එන්නේ", "ආවා", "ඉන්න", "ඉන්නේ", "හිටියා",
        "තියෙනවා", "තියෙන්නේ", "තිබුණා", "නැද්ද", "පුළුවන්", "පුළුවන්ද", "බෑ", "බැරි", "ඕනේ", "එපා",
        "දැන්", "හෙට", "අද", "ඊයේ", "ගෙදර", "වැඩ", "වැඩක්", "වැඩේ", "මොකද", "මොකක්ද", "මොනවද",
        "ඇයි", "කවදාද", "කොහෙද", "කීයද", "කවුද", "තමා", "තමයි", "මෙහෙම", "ඔහොම", "කොහොම",
        "අම්මා", "තාත්තා", "අයියා", "අක්කා", "නංගි", "මල්ලි", "යාළුවා", "සිංහල", "ලංකාව",
        "ලංකාවේ", "ඉන්දියා", "ඉන්දියාව", "කොළඹ", "නුවර", "ගාල්ල", "ගම", "ගමේ", "පාරේ", "කඩේ",
        "පාසල", "විභාගය", "පොත", "දුරකථනය", "සල්ලි", "කෑම", "වතුර", "තේ", "කෝපි", "බත්", "පාන්",
        "සතුටුයි", "දුකයි", "තරහයි", "බයයි", "අමාරුයි", "ලේසියි", "වේගවත්", "සුන්දර", "කරුණාකර",
        "අලුත්", "පරණ", "ලොකු", "පොඩි", "හොඳ", "නරක", "සැමට", "ඔබට", "මට", "අපට", "එයාට", "කාටද",
        "ඉක්මනින්", "හෙමින්", "පසුව", "කලින්", "එක්ක", "නැතුව", "වගේ", "නිසා", "නම්", "විතරයි",
        "විතරක්", "කෙනෙක්", "දෙයක්", "ඔක්කොම", "සමාවෙන්න", "බොහොම", "ගොඩක්", "ටිකක්",
        "වැඩියි", "අඩුයි", "සම්පූර්ණ", "එළ", "සුපිරි", "නියමයි", "මරු", "පට්ට", "අනේ", "අයියෝ",
        "ආදරෙයි", "මතකයි", "අමතක", "දන්නවා", "දන්නේ", "නොදනී", "හිතනවා", "හිතන්න", "තේරුණා",
        "තේරෙන්නේ", "හදන්න", "හදනවා", "හැදුවා", "එවන්න", "ගෙවන්න", "ලියනවා", "කියවනවා",
        "ලැබුණා", "ගිහින්", "එහෙනම්", "නැත්නම්", "ඇත්තද", "උදේ", "දවල්", "හවස", "රෑ", "වැස්ස"
    )

    private val typoCorrections = mapOf(
        "ඉන්ඩියා" to "ඉන්දියා",
        "ඉඳියා" to "ඉන්දියා",
        "ඉන්ඩියාව" to "ඉන්දියාව",
        "ඉඳියාව" to "ඉන්දියාව",
        "කොහොමධ" to "කොහොමද",
        "කොහොමඩ" to "කොහොමද",
        "කොහොමඩ්" to "කොහොමද",
        "කොහොම්ද්" to "කොහොමද",
        "හොදයි" to "හොඳයි",
        "හොඩයි" to "හොඳයි",
        "හොදය්" to "හොඳයි",
        "හොඩය්" to "හොඳයි",
        "හොදි" to "හොඳයි",
        "හොඳඉ" to "හොඳයි",
        "හොද" to "හොඳ",
        "හොදට" to "හොඳට",
        "හොදම" to "හොඳම",
        "ස්තුතියි" to "ස්තූතියි",
        "ස්තුතිය්" to "ස්තූතියි",
        "ස්තූතිය්" to "ස්තූතියි",
        "ආයුබොවන්" to "ආයුබෝවන්",
        "ආයුබොව්න්" to "ආයුබෝවන්",
        "ලස්සනඉ" to "ලස්සනයි",
        "ලස්සනය්" to "ලස්සනයි",
        "ලස්සනි" to "ලස්සනයි",
        "සුපිරිය්" to "සුපිරියි",
        "සුපිරිඉ" to "සුපිරියි",
        "අමාරුඉ" to "අමාරුයි",
        "අමාරුය්" to "අමාරුයි",
        "ලේසිඉ" to "ලේසියි",
        "ලේසිය්" to "ලේසියි",
        "විතරය්" to "විතරයි",
        "විතරඉ" to "විතරයි",
        "සුබ" to "සුභ",
        "පුලුවන්" to "පුළුවන්",
        "පුලුවං" to "පුළුවන්",
        "පුළුවං" to "පුළුවන්",
        "පුලුව්න්" to "පුළුවන්",
        "පුලුවන්ද" to "පුළුවන්ද",
        "තියනවා" to "තියෙනවා",
        "තියනව" to "තියෙනවා",
        "තියෙනව" to "තියෙනවා",
        "තියෙන්ව්" to "තියෙනවා",
        "ටියනවා" to "තියෙනවා",
        "ටියෙනවා" to "තියෙනවා",
        "කරනව" to "කරනවා",
        "වෙනව" to "වෙනවා",
        "ඉන්නව" to "ඉන්නවා",
        "යනව" to "යනවා",
        "එනව" to "එනවා",
        "දන්නව" to "දන්නවා",
        "ඩන්නවා" to "දන්නවා",
        "දන්න්ව්" to "දන්නවා",
        "බලනව" to "බලනවා",
        "ගන්නව" to "ගන්නවා",
        "දෙනව" to "දෙනවා",
        "හිතනව" to "හිතනවා",
        "කියල" to "කියලා",
        "දාල" to "දාලා",
        "හදල" to "හදලා",
        "ගිහිල්ල" to "ගිහිල්ලා",
        "ඉස්සෙල්ල" to "ඉස්සෙල්ලා",
        "ලංකාවෙ" to "ලංකාවේ",
        "දන්නෙ" to "දන්නේ",
        "කරන්නෙ" to "කරන්නේ",
        "වෙන්නෙ" to "වෙන්නේ",
        "තියෙන්නෙ" to "තියෙන්නේ",
        "පස්සෙ" to "පස්සේ",
        "හැමොම" to "හැමෝම",
        "ඔක්කොම්" to "ඔක්කොම",
        "ඔනෙ" to "ඕනේ",
        "ඔන" to "ඕනේ",
        "ඕනෙ" to "ඕනේ",
        "මචන්" to "මචං",
        "මච්න්" to "මචං",
        "එල" to "එළ",
        "නැද්ධ" to "නැද්ද",
        "නැද්ඩ" to "නැද්ද",
        "නැඩ්ඩ" to "නැද්ද",
        "මොකක්ධ" to "මොකක්ද",
        "මොකක්ඩ" to "මොකක්ද",
        "මොකඩ්ඩ" to "මොකක්ද",
        "මොකඩ" to "මොකද",
        "මොක්ඩ්" to "මොකද",
        "කවුඩ" to "කවුද",
        "කව්ඩ්" to "කවුද",
        "කොහෙඩ" to "කොහෙද",
        "කොහෙධ" to "කොහෙද",
        "කවදාඩ" to "කවදාද",
        "කවදද" to "කවදාද",
        "කීයඩ" to "කීයද",
        "ඇත්තඩ" to "ඇත්තද",
        "ගෙඩර" to "ගෙදර",
        "ගෙඩ්‍ර්" to "ගෙදර",
        "ගෙද්‍ර්" to "ගෙදර",
        "සමාවෙන්ඩ" to "සමාවෙන්න",
        "සමාවෙන්න්" to "සමාවෙන්න",
        "කරන්ඩ" to "කරන්න",
        "කරන්න්" to "කරන්න",
        "යන්ඩ" to "යන්න",
        "යන්න්" to "යන්න",
        "එන්ඩ" to "එන්න",
        "එන්න්" to "එන්න",
        "ගන්ඩ" to "ගන්න",
        "ගන්න්" to "ගන්න",
        "බලන්ඩ" to "බලන්න",
        "බලන්න්" to "බලන්න",
        "දෙන්ඩ" to "දෙන්න",
        "දෙන්න්" to "දෙන්න",
        "කියන්ඩ" to "කියන්න",
        "කියන්න්" to "කියන්න",
        "අහන්ඩ" to "අහන්න",
        "අහන්න්" to "අහන්න",
        "ඉන්ඩ" to "ඉන්න",
        "ඉන්න්" to "ඉන්න",
        "හදන්ඩ" to "හදන්න",
        "හදන්න්" to "හදන්න",
        "හඩන්න" to "හදන්න",
        "වැඩ්ක්" to "වැඩක්",
        "ගොඩ්ක්" to "ගොඩක්",
        "ටික්ක්" to "ටිකක්",
        "මුකුට්" to "මුකුත්",
        "ඩැන්ම" to "දැන්ම",
        "තේරුනා" to "තේරුණා",
        "තේරුන" to "තේරුණා",
        "තිබුනා" to "තිබුණා",
        "තිබුන" to "තිබුණා",
        "ලැබුනා" to "ලැබුණා",
        "ලැබුන" to "ලැබුණා",
        "වුනා" to "වුණා",
        "උනා" to "වුණා",
        "කලා" to "කළා",
        "සුන්ඩර" to "සුන්දර",
        "සුඳර" to "සුන්දර",
        "කරුනාකර" to "කරුණාකර",
        "එහෙනන්" to "එහෙනම්",
        "එහෙන්ම්" to "එහෙනම්",
        "නැත්තන්" to "නැත්නම්",
        "නැත්තම්" to "නැත්නම්",
        "අනිවාර්යෙන්" to "අනිවාර්යයෙන්",
        "ශ්‍රි" to "ශ්‍රී",
        "විශේස" to "විශේෂ"
    )

    private val builtInNextWords = mapOf(
        "ගූඩ්" to listOf("මෝනිං", "නයිට්", "ලක්"),
        "ගුඩ්" to listOf("මෝනිං", "නයිට්", "ලක්"),
        "සුභ" to listOf("උදෑසනක්", "රාත්‍රියක්", "දවසක්"),
        "කොහොමද" to listOf("ඉතින්", "මචං", "ඔයාට"),
        "ඔයා" to listOf("කොහොමද", "මොකද", "ඉන්නවද"),
        "මම" to listOf("ගෙදර", "යනවා", "එනවා"),
        "අපි" to listOf("යමු", "බලමු", "කතා"),
        "බොහොම" to listOf("ස්තූතියි", "හොඳයි", "පින්"),
        "හැමෝටම" to listOf("සුභ", "ආයුබෝවන්", "ස්තූතියි"),
        "තැන්ක්" to listOf("යූ"),
        "good" to listOf("morning", "night", "luck"),
        "thank" to listOf("you", "god"),
        "happy" to listOf("birthday", "new", "anniversary"),
        "how" to listOf("are", "is", "much"),
        "what" to listOf("is", "are", "about"),
        "see" to listOf("you", "soon", "later")
    )

    private val fallbackEnglishWords = listOf(
        "hello", "thanks", "thank", "please", "sorry", "good", "morning", "night",
        "how", "are", "you", "what", "when", "where", "why", "okay", "yes", "no",
        "brother", "friend", "home", "work", "time", "today", "tomorrow", "love"
    )

    private val loaderExecutor = Executors.newSingleThreadExecutor()
    private val ioExecutor = Executors.newSingleThreadExecutor()
    @Volatile private var dictsLoaded = false
    @Volatile private var dictsLoading = false

    @Volatile private var siDict = LinkedHashMap<String, Int>()
    @Volatile private var siTopList = emptyList<String>()
    @Volatile private var siPhoneticIndex = HashMap<String, MutableList<String>>()
    @Volatile private var enDict = LinkedHashMap<String, Int>()
    @Volatile private var siPrefixIndex = HashMap<Char, MutableList<String>>()
    @Volatile private var enPrefixIndex = HashMap<Char, MutableList<String>>()

    private var cachedFreq: MutableMap<String, Int>? = null
    private var cachedRecent: MutableList<String>? = null
    private var cachedBigrams: MutableMap<String, MutableMap<String, Int>>? = null

    fun initAsync(context: Context) {
        if (dictsLoaded || dictsLoading) return
        dictsLoading = true
        val appCtx = context.applicationContext
        loaderExecutor.execute {
            try {
                loadFreq(appCtx)
                loadBundledDictionaries(appCtx)
            } finally {
                dictsLoaded = true
                dictsLoading = false
            }
        }
    }

    private fun loadBundledDictionaries(context: Context) {
        val newSiDict = LinkedHashMap<String, Int>(300_000)
        val newPhonetic = HashMap<String, MutableList<String>>(50_000)

        runCatching {
            context.assets.open("si_dict.txt").bufferedReader(Charsets.UTF_8).use { reader ->
                var line = reader.readLine()
                while (line != null) {
                    val tab = line.indexOf('\t')
                    if (tab > 0) {
                        val w = line.substring(0, tab)
                        val f = line.substring(tab + 1).toIntOrNull() ?: 1
                        newSiDict[w] = f
                    }
                    line = reader.readLine()
                }
            }
        }

        for (w in fallbackSinhalaWords) {
            if (!newSiDict.containsKey(w)) {
                newSiDict[w] = 500
            }
        }

        var indexed = 0
        for (w in newSiDict.keys) {
            if (indexed >= 50_000) break
            val pk = phoneticKey(w)
            if (pk.isNotEmpty()) {
                val list = newPhonetic.getOrPut(pk) { ArrayList(2) }
                if (list.size < 6) list.add(w)
            }
            indexed++
        }

        val newEnDict = LinkedHashMap<String, Int>(16_000)
        runCatching {
            context.assets.open("en_dict.txt").bufferedReader(Charsets.UTF_8).use { reader ->
                var line = reader.readLine()
                while (line != null) {
                    val tab = line.indexOf('\t')
                    if (tab > 0) {
                        val w = line.substring(0, tab)
                        val f = line.substring(tab + 1).toIntOrNull() ?: 1
                        newEnDict[w] = f
                    }
                    line = reader.readLine()
                }
            }
        }
        for (w in fallbackEnglishWords) {
            if (!newEnDict.containsKey(w)) newEnDict[w] = 500
        }

        val newSiPrefix = HashMap<Char, MutableList<String>>(64)
        var pCount = 0
        for (w in newSiDict.keys) {
            if (pCount >= 60_000) break
            val fc = w[0]
            val list = newSiPrefix.getOrPut(fc) { ArrayList(64) }
            if (list.size < 400) list.add(w)
            pCount++
        }
        val newEnPrefix = HashMap<Char, MutableList<String>>(32)
        for (w in newEnDict.keys) {
            val fc = w[0].lowercaseChar()
            val list = newEnPrefix.getOrPut(fc) { ArrayList(64) }
            if (list.size < 400) list.add(w)
        }

        siDict = newSiDict
        siTopList = newSiDict.keys.take(25_000)
        siPhoneticIndex = newPhonetic
        enDict = newEnDict
        siPrefixIndex = newSiPrefix
        enPrefixIndex = newEnPrefix
    }

    @Synchronized
    private fun loadFreq(context: Context): MutableMap<String, Int> {
        cachedFreq?.let { return it }
        val map = LinkedHashMap<String, Int>(1024)
        val file = File(context.filesDir, PERSONAL_FILE)
        if (file.exists()) {
            runCatching {
                file.bufferedReader(Charsets.UTF_8).useLines { lines ->
                    lines.forEach { line ->
                        val tab = line.indexOf('\t')
                        if (tab > 0) {
                            val w = line.substring(0, tab)
                            val c = line.substring(tab + 1).toIntOrNull() ?: 1
                            if (w.isNotBlank()) map[w] = c
                        }
                    }
                }
            }
        } else {
            // Migrate any legacy SharedPreferences words
            val raw = context.getSharedPreferences(DICT_PREF, Context.MODE_PRIVATE).getString(KEY_JSON, "{}") ?: "{}"
            runCatching {
                val obj = JSONObject(raw)
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    map[k] = obj.optInt(k, 1)
                }
            }
            if (map.isNotEmpty()) savePersonalFileAsync(context, map)
        }
        cachedFreq = map
        return map
    }

    private fun savePersonalFileAsync(context: Context, map: Map<String, Int>) {
        val appCtx = context.applicationContext
        val snapshot = if (map.size > MAX_PERSONAL_WORDS) {
            map.entries.sortedByDescending { it.value }.take(MAX_PERSONAL_WORDS).map { it.key to it.value }
        } else {
            map.entries.map { it.key to it.value }
        }
        ioExecutor.execute {
            runCatching {
                val file = File(appCtx.filesDir, PERSONAL_FILE)
                file.bufferedWriter(Charsets.UTF_8).use { writer ->
                    for ((w, c) in snapshot) {
                        writer.write("$w\t$c\n")
                    }
                }
            }
        }
    }

    private fun loadRecent(context: Context): MutableList<String> {
        cachedRecent?.let { return it }
        val list = mutableListOf<String>()
        val raw = context.getSharedPreferences(DICT_PREF, Context.MODE_PRIVATE).getString(KEY_RECENT, "[]") ?: "[]"
        runCatching {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val s = arr.optString(i, "")
                if (s.isNotBlank()) list.add(s)
            }
        }
        cachedRecent = list
        return list
    }

    private fun loadBigrams(context: Context): MutableMap<String, MutableMap<String, Int>> {
        cachedBigrams?.let { return it }
        val map = mutableMapOf<String, MutableMap<String, Int>>()
        val raw = context.getSharedPreferences(DICT_PREF, Context.MODE_PRIVATE).getString(KEY_BIGRAM, "{}") ?: "{}"
        runCatching {
            val obj = JSONObject(raw)
            val keys = obj.keys()
            while (keys.hasNext()) {
                val prev = keys.next()
                val subObj = obj.optJSONObject(prev) ?: continue
                val subMap = mutableMapOf<String, Int>()
                val subKeys = subObj.keys()
                while (subKeys.hasNext()) {
                    val nxt = subKeys.next()
                    subMap[nxt] = subObj.optInt(nxt, 1)
                }
                map[prev] = subMap
            }
        }
        cachedBigrams = map
        return map
    }

    private fun saveRecentAndBigrams(context: Context, recent: List<String>, bigrams: Map<String, Map<String, Int>>) {
        val recArr = JSONArray()
        for (r in recent.take(25)) recArr.put(r)

        val biObj = JSONObject()
        for ((prev, nextMap) in bigrams.entries.take(200)) {
            val sub = JSONObject()
            for ((nxt, cnt) in nextMap.entries.sortedByDescending { it.value }.take(5)) {
                sub.put(nxt, cnt)
            }
            biObj.put(prev, sub)
        }

        context.getSharedPreferences(DICT_PREF, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_RECENT, recArr.toString())
            .putString(KEY_BIGRAM, biObj.toString())
            .apply()
    }

    fun learnWord(context: Context, word: String, weight: Int = 1, prevWord: String? = null) {
        val clean = word.trim()
        if (clean.length < 2) return
        val freq = loadFreq(context)
        freq[clean] = (freq[clean] ?: 0) + weight

        val recent = loadRecent(context)
        recent.remove(clean)
        recent.add(0, clean)
        if (recent.size > 25) recent.subList(25, recent.size).clear()

        val bigrams = loadBigrams(context)
        val prevClean = prevWord?.trim()
        if (!prevClean.isNullOrEmpty() && prevClean.length >= 2 && prevClean != clean) {
            val sub = bigrams.getOrPut(prevClean) { mutableMapOf() }
            sub[clean] = (sub[clean] ?: 0) + 1
        }

        savePersonalFileAsync(context, freq)
        saveRecentAndBigrams(context, recent, bigrams)
    }

    fun getPersonalWords(context: Context, isSinhala: Boolean): List<Pair<String, Int>> {
        val freq = loadFreq(context)
        return freq.entries
            .filter { if (isSinhala) containsSinhala(it.key) else !containsSinhala(it.key) }
            .sortedByDescending { it.value }
            .map { it.key to it.value }
    }

    fun removePersonalWord(context: Context, word: String) {
        val freq = loadFreq(context)
        freq.remove(word)
        val recent = loadRecent(context)
        recent.remove(word)
        savePersonalFileAsync(context, freq)
        saveRecentAndBigrams(context, recent, loadBigrams(context))
    }

    fun exportBackupJson(context: Context): String {
        val freq = loadFreq(context)
        val obj = JSONObject()
        for ((w, c) in freq) obj.put(w, c)
        return obj.toString()
    }

    fun importBackupJson(context: Context, jsonStr: String): Int {
        val freq = loadFreq(context)
        var added = 0
        runCatching {
            val obj = JSONObject(jsonStr)
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next().trim()
                val v = obj.optInt(k, 1).coerceAtLeast(1)
                if (k.length >= 2) {
                    freq[k] = maxOf(freq[k] ?: 0, v)
                    added++
                }
            }
        }
        if (added > 0) savePersonalFileAsync(context, freq)
        return added
    }

    fun clearLearned(context: Context) {
        cachedFreq = LinkedHashMap()
        cachedRecent = mutableListOf()
        cachedBigrams = mutableMapOf()
        File(context.filesDir, PERSONAL_FILE).delete()
        context.getSharedPreferences(DICT_PREF, Context.MODE_PRIVATE).edit().clear().apply()
    }

    fun getSuggestions(context: Context, prefix: String, isSinhala: Boolean, prevWord: String? = null): List<String> {
        initAsync(context)
        val freq = loadFreq(context)
        val recent = loadRecent(context)
        val bigrams = loadBigrams(context)
        val q = prefix.trim()

        if (q.isEmpty()) {
            val prevClean = prevWord?.trim() ?: return emptyList()
            if (prevClean.isEmpty()) return emptyList()
            val results = ArrayList<String>(3)
            val userNexts = (bigrams[prevClean] ?: bigrams[prevClean.lowercase()])?.entries
                ?.filter { if (isSinhala) containsSinhala(it.key) else !containsSinhala(it.key) }
                ?.sortedByDescending { it.value }
                ?.map { it.key }
                .orEmpty()
            for (n in userNexts) {
                if (results.size >= 6) break
                if (!results.contains(n)) results.add(n)
            }
            val builtIns = builtInNextWords[prevClean] ?: builtInNextWords[prevClean.lowercase()].orEmpty()
            for (b in builtIns) {
                if (results.size >= 6) break
                val langOk = if (isSinhala) containsSinhala(b) else !containsSinhala(b)
                if (langOk && !results.contains(b)) results.add(b)
            }
            return results.take(6)
        }

        val results = ArrayList<String>(4)
        results.add(q)

        val qAlt = if (isSinhala && q.endsWith('\u0DCA') && q.length >= 2) q.dropLast(1) else q
        val qPhon = if (isSinhala) phoneticKey(qAlt) else ""

        // Match personal saved words immediately (even on 1st character, including vowel variants like අ->ආ/ඇ)
        val learnedMatches = freq.entries
            .filter { (w, _) ->
                if (w == q) return@filter false
                if (isSinhala && !containsSinhala(w)) return@filter false
                if (!isSinhala && containsSinhala(w)) return@filter false
                w.startsWith(q, ignoreCase = !isSinhala) ||
                    (isSinhala && qAlt != q && w.startsWith(qAlt)) ||
                    (isSinhala && qPhon.isNotEmpty() && phoneticKey(w).startsWith(qPhon))
            }
            .sortedWith(
                compareByDescending<Map.Entry<String, Int>> { it.key.startsWith(q, ignoreCase = !isSinhala) }
                    .thenByDescending { recent.indexOf(it.key).let { idx -> if (idx >= 0) 25 - idx else 0 } }
                    .thenByDescending { it.value }
            )
            .map { it.key }

        for (m in learnedMatches) {
            if (results.size >= 6) break
            if (!results.contains(m)) results.add(m)
        }

        if (isSinhala && results.size < 6 && !siDict.containsKey(q)) {
            val corrected = autoCorrectSinhala(context, q)
            if (corrected != q && !results.contains(corrected)) {
                results.add(corrected)
            }
        }

        if (results.size < 6) {
            val pool: List<String> = if (isSinhala) {
                siPrefixIndex[q[0]] ?: fallbackSinhalaWords
            } else {
                enPrefixIndex[q[0].lowercaseChar()] ?: fallbackEnglishWords
            }
            for (w in pool) {
                val match = w != q && (w.startsWith(q, ignoreCase = !isSinhala) ||
                    (isSinhala && qAlt != q && w.startsWith(qAlt)))
                if (match && !results.contains(w)) {
                    results.add(w)
                    if (results.size >= 6) break
                }
            }
        }

        return results.take(6)
    }

    fun autoCorrectSinhala(context: Context, word: String): String {
        initAsync(context)
        val w = word.trim()
        if (w.length < 2) return w

        // 1. Remote & built-in explicit typo tables
        RemoteConfigManager.getExtraTypos(context)[w]?.let { return it }
        typoCorrections[w]?.let { return it }

        // 2. Trailing Singlish shorthand & suffix fixes (e.g. හොඩය් -> හොඳයි, කරන්න් -> කරන්න, ලියනව -> ලියනවා, කරන්නෙ -> කරන්නේ)
        val normalizedCandidates = mutableListOf(w)
        if (w.endsWith("ය\u0DCA")) {
            normalizedCandidates.add(w.dropLast(1) + "\u0DD2")
        }
        if (w.endsWith("\u0DCA") && w.length >= 3) {
            normalizedCandidates.add(w.dropLast(1))
        }
        if (w.endsWith("නව") && w.length >= 4) {
            normalizedCandidates.add(w + "\u0DCF")
        }
        if (w.endsWith("න්නෙ") && w.length >= 5) {
            normalizedCandidates.add(w.dropLast(1) + "\u0DDA")
        }
        if (w.endsWith("ගෙ") && w.length >= 3) {
            normalizedCandidates.add(w.dropLast(1) + "\u0DDA")
        }
        for (candW in normalizedCandidates) {
            typoCorrections[candW]?.let { return it }
        }

        val freq = loadFreq(context)
        if ((freq[w] ?: 0) >= 2) return w
        for (candW in normalizedCandidates) {
            if (candW != w && (siDict[candW] ?: 0) > (siDict[w] ?: 0) * 3 && (siDict[candW] ?: 0) >= 20) {
                return candW
            }
        }
        if (siDict.containsKey(w) || fallbackSinhalaWords.contains(w)) return w

        for (candW in normalizedCandidates) {
            if (candW != w && (siDict.containsKey(candW) || fallbackSinhalaWords.contains(candW))) {
                return candW
            }
        }

        if (w.length < 3) return w

        // 3. Phonetic match in O(1) against verified Sinhala words
        for (candW in normalizedCandidates) {
            val pk = phoneticKey(candW)
            val phoneticCands = siPhoneticIndex[pk]
            if (!phoneticCands.isNullOrEmpty()) {
                return pickBestCandidate(phoneticCands, freq)
            }
        }

        if (w.length < 4) return w

        val pk = phoneticKey(w)
        val firstPhon = phoneticChar(w[0])
        var bestMatch: String? = null
        var bestScore = -1

        // 4. User's own frequently typed words (dist == 1)
        for ((cand, count) in freq) {
            if (count < 2 || !containsSinhala(cand)) continue
            if (kotlin.math.abs(cand.length - w.length) > 1) continue
            if (phoneticChar(cand[0]) != firstPhon) continue
            if (damerauLevenshtein(w, cand) == 1) {
                val score = count * 5000
                if (score > bestScore) {
                    bestScore = score
                    bestMatch = cand
                }
            }
        }
        if (bestMatch != null) return bestMatch

        // 5. Phonetic-key distance == 1 against top 15,000 verified words (catches missing/extra vowel or halant)
        val topPool = if (siTopList.isNotEmpty()) siTopList else fallbackSinhalaWords
        for (cand in topPool.take(15_000)) {
            val cFreq = siDict[cand] ?: 100
            if (cFreq < 30) continue
            val cPk = phoneticKey(cand)
            if (kotlin.math.abs(cPk.length - pk.length) > 1) continue
            if (phoneticChar(cand[0]) != firstPhon) continue
            if (damerauLevenshtein(pk, cPk) == 1) {
                if (cFreq > bestScore) {
                    bestScore = cFreq
                    bestMatch = cand
                }
            }
        }
        if (bestMatch != null) return bestMatch

        // 6. Phonetic-key distance == 2 (excluding halant) against top 3,000 most common words
        // (catches Singlish dropped vowels like කොහොම්ද් -> කොහොමද, පුලුව්න් -> පුළුවන්)
        val pkNoHal = pk.replace("\u0DCA", "")
        for (cand in topPool.take(3_000)) {
            val cFreq = siDict[cand] ?: 100
            if (cFreq < 100) continue
            val cPkNoHal = phoneticKey(cand).replace("\u0DCA", "")
            if (kotlin.math.abs(cPkNoHal.length - pkNoHal.length) > 2) continue
            if (phoneticChar(cand[0]) != firstPhon) continue
            if (damerauLevenshtein(pkNoHal, cPkNoHal) <= 1) {
                if (cFreq > bestScore) {
                    bestScore = cFreq
                    bestMatch = cand
                }
            }
        }

        return bestMatch ?: w
    }

    fun autoCorrectEnglish(context: Context, word: String): String {
        initAsync(context)
        val w = word.trim()
        if (w.length < 3) return w
        val lower = w.lowercase()
        val freq = loadFreq(context)
        if ((freq[w] ?: 0) >= 2 || (freq[lower] ?: 0) >= 2) return w
        if (enDict.containsKey(lower) || fallbackEnglishWords.contains(lower)) return w

        val pool = enPrefixIndex[lower[0]] ?: fallbackEnglishWords
        var best: String? = null
        var bestFreq = -1
        for (cand in pool) {
            if (kotlin.math.abs(cand.length - lower.length) > 1) continue
            if (damerauLevenshtein(lower, cand) == 1) {
                val f = enDict[cand] ?: 10
                if (f > bestFreq) {
                    bestFreq = f
                    best = cand
                }
            }
        }
        if (best == null) return w
        return if (w[0].isUpperCase()) best.replaceFirstChar { it.uppercase() } else best
    }

    private fun pickBestCandidate(cands: List<String>, freq: Map<String, Int>): String {
        var bestCand = cands[0]
        var bestScore = (siDict[bestCand] ?: 1) + ((freq[bestCand] ?: 0) * 5000)
        for (i in 1 until cands.size) {
            val c = cands[i]
            val score = (siDict[c] ?: 1) + ((freq[c] ?: 0) * 5000)
            if (score > bestScore) {
                bestScore = score
                bestCand = c
            }
        }
        return bestCand
    }

    private fun phoneticChar(ch: Char): Char {
        return when (ch) {
            'ධ', 'ඳ', 'ඩ', 'ඪ', 'ඬ' -> 'ද'
            'ථ', 'ට', 'ඨ' -> 'ත'
            'ණ', 'ඤ', 'ඥ' -> 'න'
            'ළ' -> 'ල'
            'ශ', 'ෂ' -> 'ස'
            'ඵ' -> 'ප'
            'භ' -> 'බ'
            'ඛ' -> 'ක'
            'ඝ', 'ඟ' -> 'ග'
            'ඡ' -> 'ච'
            'ඣ' -> 'ජ'
            'ඹ' -> 'බ'
            'ඈ', 'ඇ' -> 'ඇ'
            'ආ' -> 'අ'
            'ඊ' -> 'ඉ'
            'ඌ' -> 'උ'
            'ඒ' -> 'එ'
            'ඕ' -> 'ඔ'
            'ෑ' -> 'ැ'
            'ී' -> 'ි'
            'ූ' -> 'ු'
            'ේ' -> 'ෙ'
            'ෝ', 'ෞ' -> 'ො'
            else -> ch
        }
    }

    private fun phoneticKey(word: String): String {
        if (word.isEmpty()) return ""
        val sb = StringBuilder(word.length)
        for (i in word.indices) {
            val ch = word[i]
            if (ch == '\u200D' || ch == '\u200C') continue
            if (ch == 'ං') {
                sb.append("න්")
            } else if (i == word.length - 1 && ch == 'ඉ') {
                sb.append("යි")
            } else {
                sb.append(phoneticChar(ch))
            }
        }
        return sb.toString()
    }

    private fun containsSinhala(s: String): Boolean = s.any { it in '\u0D80'..'\u0DFF' }

    private fun damerauLevenshtein(a: String, b: String): Int {
        val m = a.length
        val n = b.length
        if (kotlin.math.abs(m - n) > 2) return 3
        val dp = Array(m + 1) { IntArray(n + 1) }
        for (i in 0..m) dp[i][0] = i
        for (j in 0..n) dp[0][j] = j
        for (i in 1..m) {
            for (j in 1..n) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                var v = min(min(dp[i - 1][j] + 1, dp[i][j - 1] + 1), dp[i - 1][j - 1] + cost)
                if (i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) {
                    v = min(v, dp[i - 2][j - 2] + 1)
                }
                dp[i][j] = v
            }
        }
        return dp[m][n]
    }
}
