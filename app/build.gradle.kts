import java.net.HttpURLConnection
import java.net.URL

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val downloadDictionaries by tasks.registering {
    val assetsDir = file("src/main/assets")
    val siDictFile = File(assetsDir, "si_dict.txt")
    val enDictFile = File(assetsDir, "en_dict.txt")

    outputs.files(siDictFile, enDictFile)

    doLast {
        assetsDir.mkdirs()

        fun fetchLines(urlStr: String): List<String> {
            return runCatching {
                val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15000
                    readTimeout = 30000
                    setRequestProperty("User-Agent", "DileeKey-Builder/1.0")
                }
                if (conn.responseCode in 200..299) {
                    conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readLines() }
                } else {
                    emptyList()
                }
            }.getOrDefault(emptyList())
        }

        fun isSinhalaWord(w: String): Boolean {
            if (w.length < 2 || w.length > 32) return false
            var hasSi = false
            for (ch in w) {
                if (ch in '\u0D80'..'\u0DFF') {
                    hasSi = true
                } else if (ch != '\u200D' && ch != '\u200C') {
                    return false
                }
            }
            return hasSi
        }

        if (!siDictFile.exists() || siDictFile.length() < 10_000L) {
            val freqMap = LinkedHashMap<String, Int>(100_000)

            // 1. Spoken/Subtitle Sinhala Frequency Words (~12k words with real frequencies)
            val siFreqLines = fetchLines("https://raw.githubusercontent.com/hermitdave/FrequencyWords/master/content/2018/si/si_full.txt")
            for (line in siFreqLines) {
                val parts = line.trim().split(' ')
                if (parts.size >= 2) {
                    val w = parts[0]
                    val f = parts[1].toIntOrNull() ?: 1
                    if (isSinhalaWord(w)) {
                        freqMap[w] = maxOf(freqMap[w] ?: 0, f + 50)
                    }
                }
            }

            // 2. Sinhala Words List (~25k words)
            val siListLines = fetchLines("https://raw.githubusercontent.com/slwdc/Sinhala-Words-List/master/si.txt")
            for (line in siListLines) {
                val w = line.trim()
                if (isSinhalaWord(w) && !freqMap.containsKey(w)) {
                    freqMap[w] = 10
                }
            }

            // 3. University of Moratuwa Verified Sinhala Word List (up to 80k words)
            var uomLines = fetchLines("https://raw.githubusercontent.com/nlpcuom/Word-Frequency-List-for-Sinhala/master/verified_word_list_200K.si")
            if (uomLines.isEmpty()) {
                uomLines = fetchLines("https://raw.githubusercontent.com/nlpcuom/Word-Frequency-List-for-Sinhala/main/verified_word_list_200K.si")
            }
            var addedUom = 0
            for (line in uomLines) {
                if (addedUom >= 80_000) break
                val w = line.trim().split('\t', ' ').firstOrNull() ?: continue
                if (isSinhalaWord(w) && !freqMap.containsKey(w)) {
                    freqMap[w] = 5
                    addedUom++
                }
            }

            if (freqMap.isNotEmpty()) {
                val sorted = freqMap.entries.sortedByDescending { it.value }.take(100_000)
                siDictFile.bufferedWriter(Charsets.UTF_8).use { writer ->
                    for ((w, f) in sorted) {
                        writer.write("$w\t$f\n")
                    }
                }
                println("DileeKey: Bundled ${sorted.size} Sinhala dictionary words.")
            } else {
                siDictFile.writeText("", Charsets.UTF_8)
                println("DileeKey: Warning - could not download Sinhala dictionary; using built-in fallback.")
            }
        }

        if (!enDictFile.exists() || enDictFile.length() < 10_000L) {
            val enLines = fetchLines("https://raw.githubusercontent.com/hermitdave/FrequencyWords/master/content/2018/en/en_50k.txt")
            if (enLines.isNotEmpty()) {
                enDictFile.bufferedWriter(Charsets.UTF_8).use { writer ->
                    var count = 0
                    for (line in enLines) {
                        if (count >= 15_000) break
                        val parts = line.trim().split(' ')
                        if (parts.size >= 2) {
                            val w = parts[0]
                            val f = parts[1].toIntOrNull() ?: 1
                            if (w.length >= 2 && w.all { it in 'a'..'z' || it in 'A'..'Z' || it == '\'' }) {
                                writer.write("$w\t$f\n")
                                count++
                            }
                        }
                    }
                }
            } else {
                enDictFile.writeText("", Charsets.UTF_8)
            }
        }
    }
}

tasks.named("preBuild") {
    dependsOn(downloadDictionaries)
}

android {
    namespace = "com.dileekey.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.dileekey.app"
        minSdk = 26
        targetSdk = 35
        val runNum = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 1
        versionCode = runNum + 1
        versionName = "2.$runNum"
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.10.01")
    implementation(composeBom)
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    debugImplementation("androidx.compose.ui:ui-tooling")
}
