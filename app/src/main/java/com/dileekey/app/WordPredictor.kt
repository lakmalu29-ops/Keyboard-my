package com.dileekey.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.Executors
import kotlin.math.min

object WordPredictor {
    private const val DICT_PREF = "dilee_word_freq"
    private const val KEY_JSON = "freq_map"
    private const val KEY_RECENT = "recent_list"
    private const val KEY_BIGRAM = "bigram_map"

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
        "හොදයි" to "හොඳයි",
        "හොඩයි" to "හොඳයි",
        "හොදි" to "හොඳයි",
        "හොද" to "හොඳ",
        "හොදට" to "හොඳට",
        "හොදම" to "හොඳම",
        "ස්තුතියි" to "ස්තූතියි",
        "ආයුබොවන්" to "ආයුබෝවන්",
        "ලස්සනඉ" to "ලස්සනයි",
        "ලස්සනි" to "ලස්සනයි",
        "අමාරුඉ" to "අමාරුයි",
        "ලේසිඉ" to "ලේසියි",
        "සුබ" to "සුභ",
        "පුලුවන්" to "පුළුවන්",
        "පුලුවං" to "පුළුවන්",
        "පුලුවන්ද" to "පුළුවන්ද",
        "තියනවා" to "තියෙනවා",
        "තියනව" to "තියෙනවා",
        "තියෙනව" to "තියෙනවා",
        "කරනව" to "කරනවා",
        "වෙනව" to "වෙනවා",
        "ඉන්නව" to "ඉන්නවා",
        "යනව" to "යනවා",
        "එනව" to "එනවා",
        "දන්නව" to "දන්නවා",
        "බලනව" to "බලනවා",
        "ගන්නව" to "ගන්නවා",
        "දෙනව" to "දෙනවා",
        "හිතනව" to "හිතනවා",
        "කියල" to "කියලා",
        "දාල" to "දාලා",
        "හදල" to "හදලා",
        "ගිහිල්ල" to "ගිහිල්ලා",
        "ලංකාවෙ" to "ලංකාවේ",
        "දන්නෙ" to "දන්නේ",
        "කරන්නෙ" to "කරන්නේ",
        "වෙන්නෙ" to "වෙන්නේ",
        "තියෙන්නෙ" to "තියෙන්නේ",
        "ඔනෙ" to "ඕනේ",
        "ඔන" to "ඕනේ",
        "ඕනෙ" to "ඕනේ",
        "මචන්" to "මචං",
        "එල" to "එළ",
        "නැද්ධ" to "නැද්ද",
        "නැද්ඩ" to "නැද්ද",
        "මොකක්ධ" to "මොකක්ද",
        "මොකක්ඩ" to "මොකක්ද",
        "මොකඩ" to "මොකද",
        "කවුඩ" to "කවුද",
        "කොහෙඩ" to "කොහෙද",
        "ඇත්තඩ" to "ඇත්තද",
        "සමාවෙන්ඩ" to "සමාවෙන්න",
        "කරන්ඩ" to "කරන්න",
        "යන්ඩ" to "යන්න",
        "එන්ඩ" to "එන්න",
        "ගන්ඩ" to "ගන්න",
        "බලන්ඩ" to "බලන්න",
        "දෙන්ඩ" to "දෙන්න",
        "කියන්ඩ" to "කියන්න",
        "අහන්ඩ" to "අහන්න",
        "ඉන්ඩ" to "ඉන්න",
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
        "නැත්තන්" to "නැත්නම්",
        "ශ්‍රි" to "ශ්‍රී",
        "විශේස" to "විශේෂ"
    )

    private val fallbackEnglishWords = listOf(
        "hello", "thanks", "thank", "please", "sorry", "good", "morning", "night",
        "how", "are", "you", "what", "when", "where", "why", "okay", "yes", "no",
        "brother", "friend", "home", "work", "time", "today", "tomorrow", "love"
    )

    private val loaderExecutor = Executors.newSingleThreadExecutor()
    @Volatile private var dictsLoaded = false
    @Volatile private var dictsLoading = false

    @Volatile private var siDict = LinkedHashMap<String, Int>()
    @Volatile private var siTopList = emptyList<String>()
    @Volatile private var siPhoneticIndex = HashMap<String, MutableList<String>>()
    @Volatile private var siLooseIndex = HashMap<String, MutableList<String>>()
    @Volatile private var enDict = LinkedHashMap<String, Int>()

    private var cachedFreq: MutableMap<String, Int>? = null
    private var cachedRecent: MutableList<String>? = null
    private var cachedBigrams: MutableMap<String, MutableMap<String, Int>>? = null

    fun initAsync(context: Context) {
        if (dictsLoaded || dictsLoading) return
        dictsLoading = true
        val appCtx = context.applicationContext
        loaderExecutor.execute {
            try {
                loadBundledDictionaries(appCtx)
            } finally {
                dictsLoaded = true
                dictsLoading = false
            }
        }
    }

    private fun loadBundledDictionaries(context: Context) {
        val newSiDict = LinkedHashMap<String, Int>(100_000)
        val newPhonetic = HashMap<String, MutableList<String>>(60_000)
        val newLoose = HashMap<String, MutableList<String>>(50_000)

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

        for (w in newSiDict.keys) {
            val pk = phoneticKey(w)
            if (pk.isNotEmpty()) {
                val list = newPhonetic.getOrPut(pk) { ArrayList(2) }
                if (list.size < 6) list.add(w)
            }
            val lk = looseKey(w)
            if (lk.length >= 3) {
                val list2 = newLoose.getOrPut(lk) { ArrayList(2) }
                if (list2.size < 6) list2.add(w)
            }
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

        siDict = newSiDict
        siTopList = newSiDict.keys.take(25_000)
        siPhoneticIndex = newPhonetic
        siLooseIndex = newLoose
        enDict = newEnDict
    }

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

    private fun saveAllUserStats(context: Context, freq: Map<String, Int>, recent: List<String>, bigrams: Map<String, Map<String, Int>>) {
        val trimmed = if (freq.size > 500) {
            freq.entries.sortedByDescending { it.value }.take(500).associate { it.key to it.value }
        } else freq
        val obj = JSONObject()
        for ((k, v) in trimmed) obj.put(k, v)

        val recArr = JSONArray()
        for (r in recent.take(25)) recArr.put(r)

        val biObj = JSONObject()
        for ((prev, nextMap) in bigrams.entries.take(150)) {
            val sub = JSONObject()
            for ((nxt, cnt) in nextMap.entries.sortedByDescending { it.value }.take(5)) {
                sub.put(nxt, cnt)
            }
            biObj.put(prev, sub)
        }

        context.getSharedPreferences(DICT_PREF, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_JSON, obj.toString())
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

        saveAllUserStats(context, freq, recent, bigrams)
    }

    fun clearLearned(context: Context) {
        cachedFreq = mutableMapOf()
        cachedRecent = mutableListOf()
        cachedBigrams = mutableMapOf()
        context.getSharedPreferences(DICT_PREF, Context.MODE_PRIVATE).edit().clear().apply()
    }

    fun getSuggestions(context: Context, prefix: String, isSinhala: Boolean, prevWord: String? = null): List<String> {
        initAsync(context)
        val freq = loadFreq(context)
        val recent = loadRecent(context)
        val bigrams = loadBigrams(context)
        val q = prefix.trim()

        if (q.isEmpty()) {
            val results = ArrayList<String>(4)
            // 1. Next-word prediction based on prevWord
            val prevClean = prevWord?.trim()
            if (!prevClean.isNullOrEmpty()) {
                val nexts = bigrams[prevClean]?.entries
                    ?.filter { if (isSinhala) containsSinhala(it.key) else !containsSinhala(it.key) }
                    ?.sortedByDescending { it.value }
                    ?.map { it.key }
                    .orEmpty()
                for (n in nexts) {
                    if (results.size >= 3) break
                    if (!results.contains(n)) results.add(n)
                }
            }
            // 2. Recently used words (so suggestions stay dynamic & fresh!)
            for (r in recent) {
                if (results.size >= 3) break
                val langOk = if (isSinhala) containsSinhala(r) else !containsSinhala(r)
                if (langOk && r != prevClean && !results.contains(r)) {
                    results.add(r)
                }
            }
            // 3. Fallback defaults
            val defaults = if (isSinhala) listOf("කොහොමද", "මචං", "හොඳයි") else listOf("hello", "okay", "thanks")
            for (d in defaults) {
                if (results.size >= 3) break
                if (!results.contains(d)) results.add(d)
            }
            return results.take(3)
        }

        val results = ArrayList<String>(4)
        results.add(q)

        val qAlt = if (isSinhala && q.endsWith('\u0DCA') && q.length >= 2) q.dropLast(1) else q
        val qPhon = if (isSinhala) phoneticKey(qAlt) else ""

        // Prioritize recently used & high-frequency learned words matching prefix
        val learnedMatches = freq.entries
            .filter { (w, _) ->
                w != q && (w.startsWith(q, ignoreCase = !isSinhala) ||
                    (isSinhala && qAlt != q && w.startsWith(qAlt)) ||
                    (isSinhala && qPhon.isNotEmpty() && phoneticKey(w).startsWith(qPhon)))
            }
            .sortedWith(
                compareByDescending<Map.Entry<String, Int>> { it.key.startsWith(q, ignoreCase = !isSinhala) }
                    .thenByDescending { recent.indexOf(it.key).let { idx -> if (idx >= 0) 25 - idx else 0 } }
                    .thenByDescending { it.value }
            )
            .map { it.key }

        for (m in learnedMatches) {
            if (results.size >= 3) break
            if (!results.contains(m)) results.add(m)
        }

        if (isSinhala && results.size < 3 && !siDict.containsKey(q)) {
            val corrected = autoCorrectSinhala(context, q)
            if (corrected != q && !results.contains(corrected)) {
                results.add(corrected)
            }
        }

        if (results.size < 3) {
            val corpus = if (isSinhala) {
                if (siDict.isNotEmpty()) siDict.keys else fallbackSinhalaWords
            } else {
                if (enDict.isNotEmpty()) enDict.keys else fallbackEnglishWords
            }
            var scanned = 0
            for (w in corpus) {
                val match = w != q && (w.startsWith(q, ignoreCase = !isSinhala) ||
                    (isSinhala && qAlt != q && w.startsWith(qAlt)))
                if (match && !results.contains(w)) {
                    results.add(w)
                    if (results.size >= 3) break
                }
                scanned++
                if (scanned >= 50_000) break
            }
        }

        return results.take(3)
    }

    fun autoCorrectSinhala(context: Context, word: String): String {
        initAsync(context)
        val w = word.trim()
        if (w.length < 2) return w

        // 1. Explicit everyday Sri Lankan typo table
        typoCorrections[w]?.let { return it }

        val freq = loadFreq(context)
        if ((freq[w] ?: 0) >= 2) return w

        val dictFreq = siDict[w] ?: 0
        if (dictFreq >= 20 || fallbackSinhalaWords.contains(w)) return w

        if (w.length < 3) return w

        // 2. Tier-1 Phonetic match in O(1)
        val pk = phoneticKey(w)
        val phoneticCands = siPhoneticIndex[pk]
        if (!phoneticCands.isNullOrEmpty()) {
            val best = pickBestCandidate(phoneticCands, freq)
            if (dictFreq == 0 || (siDict[best] ?: 0) >= dictFreq * 10) {
                return best
            }
        }

        if (dictFreq > 0) return w

        // 3. Tier-2 Loose vowel-length/aa-stripped match in O(1) for 4+ char unknown words
        if (w.length >= 4) {
            val lk = looseKey(w)
            val looseCands = siLooseIndex[lk]
            if (!looseCands.isNullOrEmpty()) {
                var bestMatch: String? = null
                var bestScore = -1
                for (c in looseCands) {
                    val dist = damerauLevenshtein(w, c)
                    if (dist <= 2) {
                        val score = (siDict[c] ?: 1) + ((freq[c] ?: 0) * 5000)
                        if (score > bestScore) {
                            bestScore = score
                            bestMatch = c
                        }
                    }
                }
                if (bestMatch != null) return bestMatch
            }
        }

        if (w.length < 4) return w

        // 4. Damerau-Levenshtein distance == 1 fallback across user words & top 25,000 corpus words
        var bestMatch: String? = null
        var bestScore = -1

        for ((cand, count) in freq) {
            if (count < 2 || !containsSinhala(cand)) continue
            if (kotlin.math.abs(cand.length - w.length) > 1) continue
            if (damerauLevenshtein(w, cand) == 1) {
                val score = count * 5000
                if (score > bestScore) {
                    bestScore = score
                    bestMatch = cand
                }
            }
        }
        if (bestMatch != null) return bestMatch

        val topPool = if (siTopList.isNotEmpty()) siTopList else fallbackSinhalaWords
        for (cand in topPool) {
            val cFreq = siDict[cand] ?: 100
            if (cFreq < 25) continue
            if (kotlin.math.abs(cand.length - w.length) > 1) continue
            if (damerauLevenshtein(w, cand) == 1) {
                if (cFreq > bestScore) {
                    bestScore = cFreq
                    bestMatch = cand
                }
            }
        }

        return bestMatch ?: w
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

    private fun looseKey(word: String): String {
        if (word.isEmpty()) return ""
        val sb = StringBuilder(word.length)
        for (i in word.indices) {
            val ch = word[i]
            if (ch == '\u200D' || ch == '\u200C' || ch == '\u0DCF') continue
            if (ch == 'ං') {
                sb.append("න")
            } else if (i == word.length - 1 && ch == 'ඉ') {
                sb.append("ය")
            } else {
                val pc = phoneticChar(ch)
                if (pc == '\u0DCA' || pc == '\u0DD0' || pc == '\u0DD2' || pc == '\u0DD4' || pc == '\u0DD9' || pc == '\u0DDC') {
                    continue
                }
                sb.append(pc)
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
