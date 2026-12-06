package com.dileekey.app

object SinglishConverter {

    private val vowels = listOf(
        "aae" to "ඈ",
        "AA" to "ඈ",
        "Aa" to "ඈ",
        "aa" to "ආ",
        "ae" to "ඇ",
        "ai" to "ඓ",
        "au" to "ඖ",
        "ou" to "ඖ",
        "ee" to "ඒ",
        "ea" to "ඒ",
        "ii" to "ඊ",
        "ie" to "ඊ",
        "oo" to "ඕ",
        "oe" to "ඕ",
        "uu" to "ඌ",
        "Ru" to "ඎ",
        "R" to "ඍ",
        "a" to "අ",
        "A" to "ඇ",
        "e" to "එ",
        "E" to "ඒ",
        "i" to "ඉ",
        "I" to "ඊ",
        "o" to "ඔ",
        "O" to "ඕ",
        "u" to "උ",
        "U" to "ඌ"
    )

    private val vowelSigns = listOf(
        "aae" to "ෑ",
        "AA" to "ෑ",
        "Aa" to "ෑ",
        "aa" to "ා",
        "ae" to "ැ",
        "ai" to "ෛ",
        "au" to "ෞ",
        "ou" to "ෞ",
        "ee" to "ේ",
        "ea" to "ේ",
        "ii" to "ී",
        "ie" to "ී",
        "oo" to "ෝ",
        "oe" to "ෝ",
        "uu" to "ූ",
        "Ruu" to "ෲ",
        "Ru" to "ෘ",
        "a" to "",
        "A" to "ැ",
        "e" to "ෙ",
        "E" to "ේ",
        "i" to "ි",
        "I" to "ී",
        "o" to "ො",
        "O" to "ෝ",
        "u" to "ු",
        "U" to "ූ"
    )

    private val consonants = listOf(
        "nndh" to "ඳ",
        "nnDh" to "ඳ",
        "zdh" to "ඳ",
        "nnd" to "ඬ",
        "nnD" to "ඬ",
        "zd" to "ඬ",
        "nng" to "ඟ",
        "zg" to "ඟ",
        "mmb" to "ඹ",
        "nnj" to "ඦ",
        "zj" to "ඦ",
        "zk" to "ඤ",
        "zh" to "ඥ",
        "chh" to "ඡ",
        "thh" to "ථ",
        "dhh" to "ධ",
        "dh" to "ද",
        "Dh" to "ධ",
        "th" to "ත",
        "Th" to "ථ",
        "kh" to "ඛ",
        "gh" to "ඝ",
        "jh" to "ඣ",
        "ph" to "ඵ",
        "bh" to "භ",
        "sh" to "ශ",
        "Sh" to "ෂ",
        "ch" to "ච",
        "kn" to "ඤ",
        "gn" to "ඥ",
        "ng" to "ං",
        "zn" to "ං",
        "q" to "ද",
        "Q" to "ධ",
        "k" to "ක",
        "g" to "ග",
        "c" to "ච",
        "j" to "ජ",
        "J" to "ඣ",
        "t" to "ට",
        "T" to "ඨ",
        "d" to "ඩ",
        "D" to "ඪ",
        "n" to "න",
        "N" to "ණ",
        "p" to "ප",
        "b" to "බ",
        "B" to "ඹ",
        "m" to "ම",
        "y" to "ය",
        "r" to "ර",
        "l" to "ල",
        "L" to "ළ",
        "v" to "ව",
        "w" to "ව",
        "s" to "ස",
        "S" to "ෂ",
        "h" to "හ",
        "f" to "ෆ",
        "x" to "ං",
        "X" to "ඞ",
        "H" to "ඃ"
    )

    private const val HAL = "\u0DCA"
    private const val ZWJ = "\u200D"

    private fun isVowelChar(ch: Char): Boolean = ch in "aAeEiIoOuU"

    fun toSinhala(input: String): String {
        if (input.isEmpty()) return ""
        val sb = StringBuilder()
        var i = 0
        val n = input.length

        while (i < n) {
            val ch = input[i]
            if (!ch.isLetter()) {
                sb.append(ch)
                i++
                continue
            }

            val consMatch = consonants.firstOrNull { (key, _) ->
                if (key == "ng" && input.startsWith("ng", i)) {
                    val afterNg = i + 2
                    afterNg >= n || !isVowelChar(input[afterNg])
                } else {
                    input.startsWith(key, i)
                }
            }

            if (consMatch != null) {
                val (cKey, cChar) = consMatch
                if (cChar == "ං" || cChar == "ඃ") {
                    sb.append(cChar)
                    i += cKey.length
                    continue
                }

                sb.append(cChar)
                i += cKey.length

                var hasJoiner = false
                if (i < n && (input[i] == 'y' || input[i] == 'r') && cKey != "y" && cKey != "r") {
                    val nextAfter = i + 1
                    val nextVowel = if (nextAfter < n) {
                        vowelSigns.firstOrNull { (vKey, _) -> input.startsWith(vKey, nextAfter) }
                    } else null
                    if (nextVowel != null) {
                        if (input[i] == 'y') sb.append(HAL).append(ZWJ).append("ය")
                        else sb.append(HAL).append(ZWJ).append("ර")
                        i++
                        hasJoiner = true
                    }
                }

                val vMatch = if (i < n) {
                    vowelSigns.firstOrNull { (vKey, _) -> input.startsWith(vKey, i) }
                } else null

                if (vMatch != null) {
                    sb.append(vMatch.second)
                    i += vMatch.first.length
                } else if (!hasJoiner) {
                    sb.append(HAL)
                } else {
                    sb.append(HAL)
                }
                continue
            }

            val vMatch = vowels.firstOrNull { (vKey, _) -> input.startsWith(vKey, i) }
            if (vMatch != null) {
                sb.append(vMatch.second)
                i += vMatch.first.length
                continue
            }

            sb.append(ch)
            i++
        }

        return sb.toString()
    }
}
