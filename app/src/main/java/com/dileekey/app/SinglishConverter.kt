package com.dileekey.app

object SinglishConverter {

    private val vowels = listOf(
        "aae" to "ඈ",
        "aa" to "ආ",
        "ae" to "ඇ",
        "ai" to "ඓ",
        "au" to "ඖ",
        "ee" to "ඒ",
        "ea" to "ඒ",
        "ii" to "ඊ",
        "ie" to "ඊ",
        "oo" to "ඕ",
        "oe" to "ඕ",
        "uu" to "ඌ",
        "ru" to "ඍ",
        "a" to "අ",
        "A" to "ආ",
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
        "aa" to "ා",
        "ae" to "ැ",
        "ai" to "ෛ",
        "au" to "ෞ",
        "ee" to "ේ",
        "ea" to "ේ",
        "ii" to "ී",
        "ie" to "ී",
        "oo" to "ෝ",
        "oe" to "ෝ",
        "uu" to "ූ",
        "ru" to "ෘ",
        "a" to "",
        "A" to "ා",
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
        "nng" to "ඟ",
        "chh" to "ඡ",
        "thh" to "ථ",
        "nDh" to "ඬ",
        "ndh" to "ඳ",
        "ng" to "ං",
        "sh" to "ශ",
        "Sh" to "ෂ",
        "ch" to "ච",
        "th" to "ත",
        "dh" to "ද",
        "Dh" to "ධ",
        "Th" to "ථ",
        "kh" to "ඛ",
        "gh" to "ඝ",
        "jh" to "ඣ",
        "ph" to "ඵ",
        "bh" to "භ",
        "kn" to "ඤ",
        "gn" to "ඥ",
        "nj" to "ඦ",
        "mb" to "ඹ",
        "nd" to "ඳ",
        "nD" to "ඬ",
        "k" to "ක",
        "g" to "ග",
        "c" to "ච",
        "j" to "ජ",
        "t" to "ට",
        "T" to "ඨ",
        "d" to "ඩ",
        "D" to "ඪ",
        "n" to "න",
        "N" to "ණ",
        "p" to "ප",
        "b" to "බ",
        "m" to "ම",
        "y" to "ය",
        "r" to "ර",
        "l" to "ල",
        "L" to "ළ",
        "v" to "ව",
        "w" to "ව",
        "s" to "ස",
        "h" to "හ",
        "f" to "ෆ",
        "x" to "ං",
        "H" to "ඃ"
    )

    private const val HAL = "්"
    private const val ZWJ = "‍"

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

            // Try matching a consonant first
            val consMatch = consonants.firstOrNull { (key, _) ->
                input.startsWith(key, i)
            }

            if (consMatch != null) {
                val (cKey, cChar) = consMatch
                // Special: Anusvara (ං) and Visarga (ඃ) do not take halanta or vowel signs
                if (cChar == "ං" || cChar == "ඃ") {
                    sb.append(cChar)
                    i += cKey.length
                    continue
                }

                sb.append(cChar)
                i += cKey.length

                // Check Yansaya (Consonant + y + vowel) or Rakaransaya (Consonant + r + vowel)
                var hasJoiner = false
                if (i < n && (input[i] == 'y' || input[i] == 'r') && cKey != "y" && cKey != "r") {
                    val nextAfter = i + 1
                    val nextVowel = if (nextAfter < n) {
                        vowelSigns.firstOrNull { (vKey, _) -> input.startsWith(vKey, nextAfter) }
                    } else null
                    if (nextVowel != null) {
                        if (input[i] == 'y') {
                            sb.append(HAL).append(ZWJ).append("ය")
                        } else {
                            sb.append(HAL).append(ZWJ).append("ර")
                        }
                        i++
                        hasJoiner = true
                    }
                }

                // Check for a vowel sign after the consonant (or joiner)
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

            // Try matching an independent vowel
            val vMatch = vowels.firstOrNull { (vKey, _) ->
                input.startsWith(vKey, i)
            }
            if (vMatch != null) {
                sb.append(vMatch.second)
                i += vMatch.first.length
                continue
            }

            // Fallback
            sb.append(ch)
            i++
        }

        return sb.toString()
    }
}
