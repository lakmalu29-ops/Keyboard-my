package com.dileekey.app

import android.content.Context
import org.json.JSONObject
import java.util.concurrent.Executors
import kotlin.math.min

object WordPredictor {
    private const val DICT_PREF = "dilee_word_freq"
    private const val KEY_JSON = "freq_map"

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
        "ලංකාවේ", "කොළඹ", "නුවර", "ගාල්ල", "ගම", "ගමේ", "පාරේ", "කඩේ", "පාසල", "විභාගය",
        "පොත", "දුරකථනය", "සල්ලි", "කෑම", "වතුර", "තේ", "කෝපි", "බත්", "පාන්", "මස්", "මාළු",
        "එළවළු", "පළතුරු", "සතුටුයි", "දුකයි", "තරහයි", "බයයි", "අමාරුයි", "ලේසියි", "වේගවත්",
        "අලුත්", "පරණ", "ලොකු", "පොඩි", "හොඳ", "නරක", "සැමට", "ඔබට", "මට", "අපට", "එයාට", "කාටද",
        "ඉක්මනින්", "හෙමින්", "පසුව", "කලින්", "එක්ක", "නැතුව", "වගේ", "නිසා", "නම්", "විතරයි",
        "විතරක්", "කෙනෙක්", "දෙයක්", "ඔක්කොම", "සමාවෙන්න", "කරුණාකර", "බොහොම", "ගොඩක්", "ටිකක්",
        "වැඩියි", "අඩුයි", "සම්පූර්ණ", "එළ", "සුපිරි", "නියමයි", "මරු", "පට්ට", "අනේ", "අයියෝ",
        "ආදරෙයි", "මතකයි", "අමතක", "දන්නවා", "දන්නේ", "නොදනී", "හිතනවා", "හිතන්න", "තේරුණා",
        "තේරෙන්නේ", "හදන්න", "හදනවා", "හැදුවා", "එවන්න", "ගෙවන්න", "ලියනවා", "කියවනවා",
        "උදේ", "දවල්", "හවස", "රෑ", "වැස්ස", "කතා", "මැසේජ්", "කෝල්", "ෆොටෝ", "වීඩියෝ"
    )

    private val typoCorrections = mapOf(
        "කොහොමධ" to "කොහොමද",
        "හොදයි" to "හොඳයි",
        "හොද" to "හොඳ",
        "හොදට" to "හොඳට",
        "හොදම" to "හොඳම",
        "ස්තුතියි" to "ස්තූතියි",
        "ආයුබොවන්" to "ආයුබෝවන්",
        "ලස්සනඉ" to "ලස්සනයි",
        "අමාරුඉ" to "අමාරුයි",
        "ලේසිඉ" to "ලේසියි",
        "සුබ" to "සුභ",
        "පුලුවන්" to "පුළුවන්",
        "පුලුවං" to "පුළුවන්",
        "පුලුවන්ද" to "පුළුවන්ද",
        "තියනවා" to "තියෙනවා",
        "තියනව" to "තියෙනවා",
        "ලංකාවෙ" to "ලංකාවේ",
        "දන්නෙ" to "දන්නේ",
        "ඔනෙ" to "ඕනේ",
        "ඔන" to "ඕනේ",
        "ඕනෙ" to "ඕනේ",
        "මචන්" to "මචං",
        "එල" to "එළ",
        "නැද්ධ" to "නැද්ද",
        "මොකක්ධ" to "මොකක්ද",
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
        "තිබුනා" to "තිබුණා",
        "වුනා" to "වුණා",
        "කලා" to "කළා",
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
    @Volatile private var enDict = LinkedHashMap<String, Int>()

    private var cachedFreq: MutableMap<String, Int>? = null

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

    private fun saveFreq(context: Context, map: Map<String, Int>) {
        val trimmed = if (map.size > 500) {
            map.entries.sortedByDescending { it.value }.take(500).associate { it.key to it.value }
        } else map
        val obj = JSONObject()
        for ((k, v) in trimmed) obj.put(k, v)
        context.getSharedPreferences(DICT_PREF, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_JSON, obj.toString())
            .apply()
    }

    fun learnWord(context: Context, word: String, weight: Int = 1) {
        val clean = word.trim()
        if (clean.length < 2) return
        val map = loadFreq(context)
        map[clean] = (map[clean] ?: 0) + weight
        saveFreq(context, map)
    }

    fun clearLearned(context: Context) {
        cachedFreq = mutableMapOf()
        context.getSharedPreferences(DICT_PREF, Context.MODE_PRIVATE).edit().clear().apply()
    }

    fun getSuggestions(context: Context, prefix: String, isSinhala: Boolean): List<String> {
        initAsync(context)
        val freq = loadFreq(context)
        val q = prefix.trim()

        if (q.isEmpty()) {
            val learned = freq.entries
                .filter { if (isSinhala) containsSinhala(it.key) else !containsSinhala(it.key) }
                .sortedByDescending { it.value }
                .map { it.key }
            val defaults = if (isSinhala) listOf("කොහොමද", "මචං", "හොඳයි") else listOf("hello", "okay", "thanks")
            return (learned + defaults).distinct().take(3)
        }

        val results = ArrayList<String>(4)
        results.add(q)

        val qAlt = if (isSinhala && q.endsWith('\u0DCA') && q.length >= 2) q.dropLast(1) else q
        val qPhon = if (isSinhala) phoneticKey(qAlt) else ""

        val learnedMatches = freq.entries
            .filter { (w, _) ->
                w != q && (w.startsWith(q, ignoreCase = !isSinhala) ||
                    (isSinhala && qAlt != q && w.startsWith(qAlt)) ||
                    (isSinhala && qPhon.isNotEmpty() && phoneticKey(w).startsWith(qPhon)))
            }
            .sortedWith(
                compareByDescending<Map.Entry<String, Int>> { it.key.startsWith(q, ignoreCase = !isSinhala) }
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

        // 1. Explicit everyday typo table
        typoCorrections[w]?.let { return it }

        val freq = loadFreq(context)
        // 2. If user explicitly learned this word (>= 2 uses), keep it
        if ((freq[w] ?: 0) >= 2) return w

        val dictFreq = siDict[w] ?: 0
        // If it's a solidly established word in the dictionary or fallback list, keep it
        if (dictFreq >= 20 || fallbackSinhalaWords.contains(w)) return w

        if (w.length < 3) return w

        // 3. Phonetic / Sinhala confusion-group match in O(1)
        val pk = phoneticKey(w)
        val phoneticCands = siPhoneticIndex[pk]
        if (!phoneticCands.isNullOrEmpty()) {
            var bestCand = phoneticCands[0]
            var bestScore = (siDict[bestCand] ?: 1) + ((freq[bestCand] ?: 0) * 5000)
            for (i in 1 until phoneticCands.size) {
                val c = phoneticCands[i]
                val score = (siDict[c] ?: 1) + ((freq[c] ?: 0) * 5000)
                if (score > bestScore) {
                    bestScore = score
                    bestCand = c
                }
            }
            // If w was a rare noisy word (dictFreq < 20), only override if bestCand is clearly common
            if (dictFreq == 0 || (siDict[bestCand] ?: 0) >= dictFreq * 10) {
                return bestCand
            }
        }

        if (dictFreq > 0 || w.length < 4) return w

        // 4. Damerau-Levenshtein distance == 1 fallback (catches single missing/extra/wrong/swapped char)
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
