package com.dileekey.app

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.inputmethodservice.InputMethodService
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import org.json.JSONArray
import java.text.BreakIterator
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class SinhalaImeService : InputMethodService() {

    private enum class KeyboardMode { SINHALA, ENGLISH, SYMBOLS }
    private enum class PanelMode { NONE, EMOJI, CLIPBOARD }

    private var mode = KeyboardMode.SINHALA
    private var panelMode = PanelMode.NONE
    private var emojiCategory = 0
    private var isShift = false
    private val singlishBuffer = StringBuilder()
    private val englishWordBuffer = StringBuilder()
    private var lastCommittedWord: String? = null
    private var cachedBgBitmap: Bitmap? = null
    private var cachedBgTs: Long = -1L
    private var lastAutoCorrectOriginal: String? = null
    private var lastAutoCorrectReplaced: String? = null

    private lateinit var rootFrame: FrameLayout
    private lateinit var snowfallView: SnowfallView
    private lateinit var bgImageView: ImageView
    private lateinit var bgDimView: View
    private lateinit var rootLayout: LinearLayout
    private lateinit var topBar: LinearLayout
    private lateinit var keysContainer: LinearLayout

    private val repeatHandler = Handler(Looper.getMainLooper())
    private var isDeleting = false
    private val deleteRunnable = object : Runnable {
        override fun run() {
            if (isDeleting) {
                performBackspace()
                repeatHandler.postDelayed(this, 55L)
            }
        }
    }

    private val clipListener = ClipboardManager.OnPrimaryClipChangedListener {
        ClipboardHistory.syncFromSystem(this)
        if (panelMode == PanelMode.CLIPBOARD && ::keysContainer.isInitialized) {
            rootLayout.post { renderKeys() }
        }
    }

    private val prefListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        if (::keysContainer.isInitialized) {
            rootLayout.post {
                renderKeys()
                updatePreviewAndSuggestions()
            }
        }
    }

    private val numberRow = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0")

    private val qwertyRows = listOf(
        listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p"),
        listOf("a", "s", "d", "f", "g", "h", "j", "k", "l"),
        listOf("SHIFT", "z", "x", "c", "v", "b", "n", "m", "DEL"),
        listOf("?123", "LANG", ",", "SPACE", ".", "ENTER")
    )

    private val symbolRows = listOf(
        listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0"),
        listOf("@", "#", "\$", "_", "&", "-", "+", "(", ")", "/"),
        listOf("!", "\"", "'", ":", ";", "?", "*", "=", "DEL"),
        listOf("ABC", "LANG", ",", "SPACE", ".", "ENTER")
    )

    override fun onCreate() {
        super.onCreate()
        WordPredictor.initAsync(this)
        getSharedPreferences(KeyboardPrefs.PREF_NAME, Context.MODE_PRIVATE)
            .registerOnSharedPreferenceChangeListener(prefListener)
        runCatching {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            cm?.addPrimaryClipChangedListener(clipListener)
        }
        ClipboardHistory.syncFromSystem(this)
    }

    override fun onDestroy() {
        isDeleting = false
        repeatHandler.removeCallbacks(deleteRunnable)
        getSharedPreferences(KeyboardPrefs.PREF_NAME, Context.MODE_PRIVATE)
            .unregisterOnSharedPreferenceChangeListener(prefListener)
        runCatching {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            cm?.removePrimaryClipChangedListener(clipListener)
        }
        super.onDestroy()
    }

    override fun onCreateInputView(): View {
        rootFrame = FrameLayout(this)

        bgImageView = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            adjustViewBounds = false
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, 0)
            visibility = View.GONE
        }

        bgDimView = View(this).apply {
            setBackgroundColor(Color.parseColor("#55000000"))
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, 0)
            visibility = View.GONE
        }

        rootLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            )
            setPadding(dp(6), dp(6), dp(6), dp(36))
            setOnApplyWindowInsetsListener { v, insets ->
                val navBottom = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    insets.getInsets(WindowInsets.Type.navigationBars()).bottom
                } else {
                    @Suppress("DEPRECATION")
                    insets.systemWindowInsetBottom
                }
                v.setPadding(dp(6), dp(4), dp(6), maxOf(navBottom, dp(22)))
                insets
            }
        }

        // Helakuru-style Dynamic Top Bar:
        // Idle: [⚙] [En] [සිං] [😊] [📋]
        // Typing: [⚙] [Suggestion 1] [Suggestion 2] [Suggestion 3]
        topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), dp(3), dp(4), dp(4))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(42)
            )
        }
        rootLayout.addView(topBar)

        keysContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        rootLayout.addView(keysContainer)

        rootLayout.addOnLayoutChangeListener { _, _, top, _, bottom, _, _, _, _ ->
            val h = (bottom - top).coerceAtLeast(0)
            if (bgImageView.layoutParams.height != h) {
                bgImageView.layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, h)
                bgDimView.layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, h)
                snowfallView.layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, h)
            }
        }

        snowfallView = SnowfallView(this).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, 0)
        }

        rootFrame.addView(bgImageView)
        rootFrame.addView(bgDimView)
        rootFrame.addView(rootLayout)
        rootFrame.addView(snowfallView)

        renderKeys()
        updatePreviewAndSuggestions()
        return rootFrame
    }

    private fun updateAutoShift() {
        if (mode != KeyboardMode.ENGLISH) return
        val ic = currentInputConnection
        val info = currentInputEditorInfo
        if (ic == null) {
            isShift = true
            return
        }
        val before = ic.getTextBeforeCursor(4, 0)?.toString() ?: ""
        val capsMode = if (info != null && info.inputType != 0) {
            ic.getCursorCapsMode(info.inputType)
        } else 0
        isShift = before.isEmpty() ||
            before.endsWith("\n") ||
            before.endsWith(". ") ||
            before.endsWith("! ") ||
            before.endsWith("? ") ||
            capsMode != 0
    }

    override fun onWindowHidden() {
        super.onWindowHidden()
        panelMode = PanelMode.NONE
        emojiCategory = 0
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        super.onFinishInputView(finishingInput)
        panelMode = PanelMode.NONE
    }

    override fun onWindowShown() {
        super.onWindowShown()
        ClipboardHistory.syncFromSystem(this)
        if (panelMode == PanelMode.CLIPBOARD && ::keysContainer.isInitialized) {
            renderKeys()
        }
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        panelMode = PanelMode.NONE
        RemoteConfigManager.fetchAsync(this) { if (::keysContainer.isInitialized) rootLayout.post { renderKeys() } }
        ClipboardHistory.syncFromSystem(this)
        repeatHandler.postDelayed({ ClipboardHistory.syncFromSystem(this) }, 180L)
        updateAutoShift()
        renderKeys()
        updatePreviewAndSuggestions()
    }

    override fun onStartInput(attribute: EditorInfo?, restarting: Boolean) {
        super.onStartInput(attribute, restarting)
        singlishBuffer.clear()
        englishWordBuffer.clear()
        lastAutoCorrectOriginal = null
        lastAutoCorrectReplaced = null
        lastCommittedWord = null
        updatePreviewAndSuggestions()
    }

    override fun onFinishInput() {
        super.onFinishInput()
        panelMode = PanelMode.NONE
        isDeleting = false
        repeatHandler.removeCallbacks(deleteRunnable)
        singlishBuffer.clear()
        englishWordBuffer.clear()
        lastAutoCorrectOriginal = null
        lastAutoCorrectReplaced = null
        lastCommittedWord = null
        updatePreviewAndSuggestions()
    }

    private fun openSettings() {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        startActivity(intent)
    }

    private fun toggleLanguage() {
        panelMode = PanelMode.NONE
        commitBuffer(applyAutoCorrect = false)
        englishWordBuffer.clear()
        mode = if (mode == KeyboardMode.SINHALA) KeyboardMode.ENGLISH else KeyboardMode.SINHALA
        isShift = false
        updateAutoShift()
        renderKeys()
        updatePreviewAndSuggestions()
    }

    private fun applyNavBarTheme(bgColorInt: Int, isLightTheme: Boolean) {
        val win = window?.window ?: return
        win.navigationBarColor = bgColorInt
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val controller = win.insetsController
            if (controller != null) {
                val mask = WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
                controller.setSystemBarsAppearance(if (isLightTheme) mask else 0, mask)
            }
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            @Suppress("DEPRECATION")
            val flags = win.decorView.systemUiVisibility
            @Suppress("DEPRECATION")
            win.decorView.systemUiVisibility = if (isLightTheme) {
                flags or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
            } else {
                flags and View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR.inv()
            }
        }
    }

    private fun renderKeys() {
        if (!::keysContainer.isInitialized) return
        if (::snowfallView.isInitialized) {
            snowfallView.setSnowEnabled(KeyboardPrefs.getSnowEffect(this) && RemoteConfigManager.isSnowAllowed(this))
        }
        keysContainer.removeAllViews()

        val themeIdx = KeyboardPrefs.getThemeIndex(this)
        val theme = KeyboardPrefs.getAllThemes(this)[themeIdx]
        val isLightTheme = (theme.name == "Light Clean")
        val keyHeightDp = KeyboardPrefs.getKeyHeightDp(this)
        val fontSizeSp = KeyboardPrefs.getFontSizeSp(this)
        val showNumberRow = false
        val customFontHex = KeyboardPrefs.getFontColorHex(this)

        val bgFile = KeyboardPrefs.getBgImageFile(this)
        val hasBgPhoto = bgFile.exists() && bgFile.length() > 0L

        if (hasBgPhoto) {
            val ts = getSharedPreferences(KeyboardPrefs.PREF_NAME, Context.MODE_PRIVATE).getLong("bg_image_ts", 0L)
            if (cachedBgBitmap == null || cachedBgTs != ts) {
                cachedBgBitmap = BitmapFactory.decodeFile(bgFile.absolutePath)
                cachedBgTs = ts
            }
            val bmp = cachedBgBitmap
            if (bmp != null) {
                val opacityPct = KeyboardPrefs.getKeyOpacityPercent(this)
                val dimAlpha = (opacityPct * 0.9f).toInt().coerceIn(0, 120)
                bgDimView.setBackgroundColor(Color.argb(dimAlpha, 0, 0, 0))
                bgImageView.setImageBitmap(bmp)
                bgImageView.visibility = View.VISIBLE
                bgDimView.visibility = View.VISIBLE
                rootFrame.setBackgroundColor(Color.BLACK)
                rootLayout.setBackgroundColor(Color.TRANSPARENT)
                applyNavBarTheme(Color.BLACK, false)
            } else {
                bgImageView.visibility = View.GONE
                bgDimView.visibility = View.GONE
                val bgColorInt = Color.parseColor(theme.bgHex)
                rootFrame.setBackgroundColor(bgColorInt)
                rootLayout.setBackgroundColor(bgColorInt)
                applyNavBarTheme(bgColorInt, isLightTheme)
            }
        } else {
            bgImageView.visibility = View.GONE
            bgDimView.visibility = View.GONE
            val bgColorInt = Color.parseColor(theme.bgHex)
            rootFrame.setBackgroundColor(bgColorInt)
            rootLayout.setBackgroundColor(bgColorInt)
            applyNavBarTheme(bgColorInt, isLightTheme)
        }

        val effectiveTextHex = if (customFontHex.isNotEmpty()) customFontHex else if (hasBgPhoto) "#FFFFFF" else theme.textHex
        val effectiveTextColor = Color.parseColor(effectiveTextHex)

        updatePreviewAndSuggestions()

        if (!RemoteConfigManager.isAppEnabled(this)) {
            val disabledTv = TextView(this).apply {
                text = RemoteConfigManager.getDisabledMessage(this@SinhalaImeService)
                textSize = 15f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.parseColor("#F87171"))
                gravity = Gravity.CENTER
                setPadding(dp(16), dp(48), dp(16), dp(48))
            }
            keysContainer.addView(disabledTv)
            return
        }

        if (panelMode == PanelMode.EMOJI) {
            renderEmojiPanel(theme, hasBgPhoto, effectiveTextColor, keyHeightDp)
            return
        }
        if (panelMode == PanelMode.CLIPBOARD) {
            renderClipboardPanel(theme, hasBgPhoto, effectiveTextColor, keyHeightDp)
            return
        }

        val rows = mutableListOf<List<String>>()
        if (mode != KeyboardMode.SYMBOLS && showNumberRow) {
            rows.add(numberRow)
        }
        rows.addAll(if (mode == KeyboardMode.SYMBOLS) symbolRows else qwertyRows)

        val numRowHeightDp = (keyHeightDp - 10).coerceAtLeast(36)

        for ((rowIdx, row) in rows.withIndex()) {
            val isNumRow = (mode != KeyboardMode.SYMBOLS && showNumberRow && rowIdx == 0)
            val rowLayout = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { setMargins(0, dp(3), 0, dp(3)) }
            }

            val isHomeRow = (row.size == 9 && row[0] == "a")
            if (isHomeRow) {
                rowLayout.addView(View(this).apply {
                    layoutParams = LinearLayout.LayoutParams(0, dp(1), 0.45f)
                })
            }

            for (key in row) {
                val weight = when (key) {
                    "SPACE" -> 3.4f
                    "SHIFT", "DEL", "?123", "ABC", "LANG" -> 1.35f
                    "ENTER" -> 1.25f
                    else -> 1f
                }

                val label = when (key) {
                    "SHIFT" -> if (isShift) "⬆" else "⇧"
                    "DEL" -> "⌫"
                    "LANG" -> "🌐"
                    "SPACE" -> if (mode == KeyboardMode.SINHALA) "සිංහල" else "English"
                    "ENTER" -> "↵"
                    else -> if (isShift && mode != KeyboardMode.SYMBOLS) key.uppercase() else key
                }

                val isSpecial = key in setOf("SHIFT", "DEL", "?123", "ABC", "LANG", "ENTER")
                val opacityPct = KeyboardPrefs.getKeyOpacityPercent(this)
                val keyAlpha = (opacityPct * 255 / 100).coerceIn(0, 255)
                val specialAlpha = (keyAlpha + 25).coerceIn(0, 255)
                val keyBgInt = when {
                    key == "ENTER" -> Color.parseColor(theme.accentHex)
                    hasBgPhoto -> if (isSpecial) Color.argb(specialAlpha, 15, 23, 42) else Color.argb(keyAlpha, 30, 41, 59)
                    isSpecial -> Color.parseColor(theme.specialKeyHex)
                    else -> Color.parseColor(theme.keyHex)
                }
                val btnTextColor = if (key == "ENTER") Color.parseColor("#0B1120") else effectiveTextColor

                val btn = Button(this).apply {
                    text = label
                    isAllCaps = false
                    typeface = Typeface.DEFAULT_BOLD
                    setTextColor(btnTextColor)
                    val size = when {
                        key == "SPACE" -> (fontSizeSp - 3f).coerceAtLeast(13f)
                        isNumRow -> (fontSizeSp - 2f).coerceAtLeast(14f)
                        else -> fontSizeSp
                    }
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, size)
                    background = pillDrawable(keyBgInt, when (key) { "ENTER" -> 22; "SPACE" -> 18; else -> 10 })
                    setPadding(0, 0, 0, 0)
                    minWidth = 0
                    minimumWidth = 0
                    minHeight = 0
                    minimumHeight = 0
                    val h = when {
                        key == "ENTER" -> (dp(keyHeightDp) - dp(4)).coerceAtLeast(dp(38))
                        key == "SPACE" -> (dp(keyHeightDp) - dp(6)).coerceAtLeast(dp(36))
                        isNumRow -> dp(numRowHeightDp)
                        else -> dp(keyHeightDp)
                    }
                    layoutParams = LinearLayout.LayoutParams(0, h, weight).apply {
                        setMargins(dp(3), 0, dp(3), 0)
                    }

                    if (key == "DEL") {
                        setOnTouchListener { v, event ->
                            when (event.action) {
                                MotionEvent.ACTION_DOWN -> {
                                    feedback(v)
                                    performBackspace()
                                    isDeleting = true
                                    repeatHandler.removeCallbacks(deleteRunnable)
                                    repeatHandler.postDelayed(deleteRunnable, 380L)
                                    true
                                }
                                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                                    isDeleting = false
                                    repeatHandler.removeCallbacks(deleteRunnable)
                                    true
                                }
                                else -> false
                            }
                        }
                    } else {
                        setOnTouchListener { v, event ->
                            when (event.actionMasked) {
                                MotionEvent.ACTION_DOWN -> {
                                    v.alpha = 0.65f
                                    feedback(v)
                                    handleKeyPress(key)
                                    true
                                }
                                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                                    v.alpha = 1f
                                    true
                                }
                                else -> false
                            }
                        }
                    }
                }
                rowLayout.addView(btn)
            }
            if (isHomeRow) {
                rowLayout.addView(View(this).apply {
                    layoutParams = LinearLayout.LayoutParams(0, dp(1), 0.45f)
                })
            }
            keysContainer.addView(rowLayout)
        }


    }

    private fun feedback(view: View) {
        if (KeyboardPrefs.getVibrate(this)) {
            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        }
        if (KeyboardPrefs.getSound(this)) {
            val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
            am.playSoundEffect(AudioManager.FX_KEY_CLICK, 0.6f)
        }
    }

    private fun isSinhalaSign(ch: Char): Boolean {
        return ch in '්'..'ෳ' || ch == 'ං' || ch == 'ඃ'
    }

    private fun deleteLastSinhalaSyllable(s: String): String {
        var i = s.length
        if (i == 0) return ""
        while (i > 0 && isSinhalaSign(s[i - 1])) {
            i--
        }
        if (i > 0) i--
        while (i >= 2 && s[i - 1] == '‍' && s[i - 2] == '්') {
            i -= 2
            if (i > 0) i--
        }
        return s.substring(0, i)
    }

    private fun performBackspace() {
        val ic = currentInputConnection ?: return
        val selected = ic.getSelectedText(0)
        if (!selected.isNullOrEmpty()) {
            singlishBuffer.clear()
            englishWordBuffer.clear()
            lastAutoCorrectOriginal = null
            lastAutoCorrectReplaced = null
            ic.commitText("", 1)
            updatePreviewAndSuggestions()
            return
        }
        val orig = lastAutoCorrectOriginal
        val repl = lastAutoCorrectReplaced
        if (orig != null && repl != null && singlishBuffer.isEmpty()) {
            lastAutoCorrectOriginal = null
            lastAutoCorrectReplaced = null
            ic.deleteSurroundingText(repl.length + 1, 0)
            ic.commitText(orig, 1)
            WordPredictor.learnWord(this, orig, weight = 3)
            updatePreviewAndSuggestions()
            return
        }
        lastAutoCorrectOriginal = null
        lastAutoCorrectReplaced = null
        if (mode == KeyboardMode.SINHALA && singlishBuffer.isNotEmpty()) {
            val currentSi = SinglishConverter.toSinhala(singlishBuffer.toString())
            val targetSi = deleteLastSinhalaSyllable(currentSi)
            if (targetSi.isEmpty()) {
                singlishBuffer.clear()
                ic.setComposingText("", 1)
            } else {
                while (singlishBuffer.isNotEmpty()) {
                    singlishBuffer.deleteCharAt(singlishBuffer.length - 1)
                    val nowSi = SinglishConverter.toSinhala(singlishBuffer.toString())
                    if (nowSi == targetSi || nowSi.length <= targetSi.length) {
                        break
                    }
                }
                if (singlishBuffer.isEmpty()) {
                    ic.setComposingText("", 1)
                } else {
                    ic.setComposingText(SinglishConverter.toSinhala(singlishBuffer.toString()), 1)
                }
            }
            updatePreviewAndSuggestions()
        } else {
            if (englishWordBuffer.isNotEmpty()) {
                englishWordBuffer.deleteCharAt(englishWordBuffer.length - 1)
            }
            val before = ic.getTextBeforeCursor(16, 0)?.toString() ?: ""
            if (before.isNotEmpty()) {
                val lastCh = before.last()
                val delCount = if (mode == KeyboardMode.SINHALA && (lastCh in '\u0D80'..'\u0DFF' || lastCh == '\u200D')) {
                    val after = deleteLastSinhalaSyllable(before)
                    (before.length - after.length).coerceAtLeast(1)
                } else {
                    val bi = BreakIterator.getCharacterInstance()
                    bi.setText(before)
                    val prev = bi.preceding(before.length)
                    if (prev != BreakIterator.DONE) (before.length - prev).coerceAtLeast(1) else 1
                }
                ic.deleteSurroundingText(delCount, 0)
            } else {
                ic.deleteSurroundingText(1, 0)
            }
            if (mode == KeyboardMode.ENGLISH) {
                val prevShift = isShift
                updateAutoShift()
                if (isShift != prevShift) renderKeys()
            }
            updatePreviewAndSuggestions()
        }
    }

    private fun handleKeyPress(key: String) {
        val ic = currentInputConnection ?: return
        when (key) {
            "SHIFT" -> {
                isShift = !isShift
                renderKeys()
            }
            "?123" -> {
                commitBuffer(applyAutoCorrect = false)
                englishWordBuffer.clear()
                mode = KeyboardMode.SYMBOLS
                renderKeys()
                updatePreviewAndSuggestions()
            }
            "ABC" -> {
                mode = KeyboardMode.SINHALA
                renderKeys()
                updatePreviewAndSuggestions()
            }
            "LANG" -> toggleLanguage()
            "DEL" -> performBackspace()
            "SPACE" -> {
                lastAutoCorrectOriginal = null
                lastAutoCorrectReplaced = null
                commitBuffer(applyAutoCorrect = false)
                if (englishWordBuffer.isNotEmpty()) {
                    var enW = englishWordBuffer.toString()
                    if (false) {
                        val correctedEn = WordPredictor.autoCorrectEnglish(this, enW)
                        if (correctedEn != enW) {
                            ic.deleteSurroundingText(enW.length, 0)
                            ic.commitText(correctedEn, 1)
                            enW = correctedEn
                        }
                    }
                    WordPredictor.learnWord(this, enW, prevWord = lastCommittedWord)
                    lastCommittedWord = enW
                    englishWordBuffer.clear()
                }
                ic.commitText(" ", 1)
                val prevShift = isShift
                updateAutoShift()
                if (isShift != prevShift) renderKeys()
                updatePreviewAndSuggestions()
            }
            "ENTER" -> {
                commitBuffer(applyAutoCorrect = false)
                if (englishWordBuffer.isNotEmpty()) {
                    val enW = englishWordBuffer.toString(); WordPredictor.learnWord(this, enW, prevWord = lastCommittedWord); lastCommittedWord = enW
                    englishWordBuffer.clear()
                }
                sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER)
                val prevShift = isShift
                updateAutoShift()
                if (isShift != prevShift) renderKeys()
                updatePreviewAndSuggestions()
            }
            else -> {
                lastAutoCorrectOriginal = null
                lastAutoCorrectReplaced = null
                val outChar = if (isShift && mode != KeyboardMode.SYMBOLS) key.uppercase() else key
                if (mode == KeyboardMode.SINHALA && outChar.length == 1 && outChar[0].isLetter()) {
                    singlishBuffer.append(outChar)
                    val sinhala = SinglishConverter.toSinhala(singlishBuffer.toString())
                    ic.setComposingText(sinhala, 1)
                    updatePreviewAndSuggestions()
                } else {
                    commitBuffer(applyAutoCorrect = false)
                    if (mode == KeyboardMode.ENGLISH && outChar.length == 1 && outChar[0].isLetter()) {
                        englishWordBuffer.append(outChar)
                    } else {
                        if (englishWordBuffer.isNotEmpty()) {
                            val enW = englishWordBuffer.toString(); WordPredictor.learnWord(this, enW, prevWord = lastCommittedWord); lastCommittedWord = enW
                            englishWordBuffer.clear()
                        }
                    }
                    ic.commitText(outChar, 1)
                    updatePreviewAndSuggestions()
                }
                if (isShift) {
                    isShift = false
                    renderKeys()
                }
            }
        }
    }

    private fun commitBuffer(applyAutoCorrect: Boolean) {
        val ic = currentInputConnection ?: return
        if (singlishBuffer.isNotEmpty()) {
            val original = SinglishConverter.toSinhala(singlishBuffer.toString())
            var sinhala = original
            if (applyAutoCorrect) {
                sinhala = WordPredictor.autoCorrectSinhala(this, original)
                if (sinhala != original) {
                    lastAutoCorrectOriginal = original
                    lastAutoCorrectReplaced = sinhala
                }
            }
            ic.commitText(sinhala, 1)
            WordPredictor.learnWord(this, sinhala, prevWord = lastCommittedWord)
            lastCommittedWord = sinhala
            singlishBuffer.clear()
            updatePreviewAndSuggestions()
        }
    }

    private fun applySuggestion(word: String) {
        val ic = currentInputConnection ?: return
        if (mode == KeyboardMode.SINHALA) {
            singlishBuffer.clear()
            ic.setComposingText("", 1)
            ic.commitText("$word ", 1)
        } else {
            if (englishWordBuffer.isNotEmpty()) {
                ic.deleteSurroundingText(englishWordBuffer.length, 0)
                englishWordBuffer.clear()
            }
            ic.commitText("$word ", 1)
        }
        WordPredictor.learnWord(this, word, weight = 2, prevWord = lastCommittedWord)
        lastCommittedWord = word
        updatePreviewAndSuggestions()
    }

    private fun updatePreviewAndSuggestions() {
        if (!::topBar.isInitialized) return
        topBar.removeAllViews()

        val theme = KeyboardPrefs.getAllThemes(this)[KeyboardPrefs.getThemeIndex(this)]
        val bgFile = KeyboardPrefs.getBgImageFile(this)
        val hasBg = bgFile.exists() && bgFile.length() > 0L
        val customFontHex = KeyboardPrefs.getFontColorHex(this)
        val effectiveTextHex = if (customFontHex.isNotEmpty()) customFontHex else if (hasBg) "#FFFFFF" else theme.textHex
        val effectiveTextColor = Color.parseColor(effectiveTextHex)

        val opacityPct = KeyboardPrefs.getKeyOpacityPercent(this)
        val btnAlpha = (opacityPct * 255 / 100).coerceIn(60, 255)
        val topBtnBg = if (hasBg) Color.argb(btnAlpha, 15, 23, 42) else Color.parseColor(theme.specialKeyHex)
        val activeBg = Color.parseColor(theme.accentHex)
        val activeText = Color.parseColor("#0B1120")

        fun makeTopIconBtn(label: String, isActive: Boolean = false, widthDp: Int = 38, onClick: (View) -> Unit): Button {
            return Button(this).apply {
                text = label
                isAllCaps = false
                textSize = if (label.length <= 2) 14f else 12f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(if (isActive) activeText else effectiveTextColor)
                background = pillDrawable(if (isActive) activeBg else topBtnBg)
                setPadding(0, 0, 0, 0)
                minWidth = 0
                minimumWidth = 0
                minHeight = 0
                minimumHeight = 0
                layoutParams = LinearLayout.LayoutParams(dp(widthDp), dp(34)).apply {
                    setMargins(dp(2), 0, dp(2), 0)
                }
                setOnClickListener {
                    feedback(it)
                    onClick(it)
                }
            }
        }

        // Settings gear on far left (always visible)
        topBar.addView(makeTopIconBtn("⚙", isActive = false, widthDp = 36) { openSettings() })

        val sinhalaPreview = if (singlishBuffer.isNotEmpty()) SinglishConverter.toSinhala(singlishBuffer.toString()) else ""
        val prefix = if (mode == KeyboardMode.SINHALA) sinhalaPreview else englishWordBuffer.toString()
        val showSug = KeyboardPrefs.getShowSuggestions(this) && mode != KeyboardMode.SYMBOLS && (prefix.isNotEmpty() || lastCommittedWord != null) && panelMode == PanelMode.NONE
        val suggestions = if (showSug) WordPredictor.getSuggestions(this, prefix, mode == KeyboardMode.SINHALA, lastCommittedWord) else emptyList()

        if (suggestions.isNotEmpty()) {
            val sugScroll = HorizontalScrollView(this).apply {
                isHorizontalScrollBarEnabled = false
                layoutParams = LinearLayout.LayoutParams(0, dp(34), 1f)
            }
            val sugRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            for (word in suggestions) {
                val chip = Button(this).apply {
                    text = word
                    isAllCaps = false
                    textSize = 13f
                    maxLines = 1
                    setTextColor(effectiveTextColor)
                    background = pillDrawable(topBtnBg)
                    setPadding(dp(12), dp(2), dp(12), dp(2))
                    minWidth = dp(72)
                    minimumWidth = dp(72)
                    minHeight = 0
                    minimumHeight = 0
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(32)).apply {
                        setMargins(dp(3), 0, dp(3), 0)
                    }
                    setOnClickListener {
                        feedback(it)
                        applySuggestion(word)
                    }
                }
                sugRow.addView(chip)
            }
            sugScroll.addView(sugRow)
            topBar.addView(sugScroll)
        } else {
            // Idle Helakuru-style bar: [⚙] [En] [සිං] [😊] [📋]
            topBar.addView(makeTopIconBtn("En", isActive = (mode == KeyboardMode.ENGLISH && panelMode == PanelMode.NONE), widthDp = 40) {
                if (mode != KeyboardMode.ENGLISH || panelMode != PanelMode.NONE) {
                    panelMode = PanelMode.NONE
                    commitBuffer(applyAutoCorrect = false)
                    englishWordBuffer.clear()
                    mode = KeyboardMode.ENGLISH
                    isShift = false
                    updateAutoShift()
                    renderKeys()
                }
            })
            topBar.addView(makeTopIconBtn("සිං", isActive = (mode == KeyboardMode.SINHALA && panelMode == PanelMode.NONE), widthDp = 40) {
                if (mode != KeyboardMode.SINHALA || panelMode != PanelMode.NONE) {
                    panelMode = PanelMode.NONE
                    englishWordBuffer.clear()
                    mode = KeyboardMode.SINHALA
                    isShift = false
                    renderKeys()
                }
            })
            topBar.addView(makeTopIconBtn("😊", isActive = (panelMode == PanelMode.EMOJI), widthDp = 38) {
                if (panelMode == PanelMode.EMOJI) {
                    panelMode = PanelMode.NONE
                } else {
                    emojiCategory = 0
                    panelMode = PanelMode.EMOJI
                }
                renderKeys()
            })
            topBar.addView(makeTopIconBtn("📋", isActive = (panelMode == PanelMode.CLIPBOARD), widthDp = 38) {
                ClipboardHistory.syncFromSystem(this@SinhalaImeService)
                panelMode = if (panelMode == PanelMode.CLIPBOARD) PanelMode.NONE else PanelMode.CLIPBOARD
                renderKeys()
            })
            topBar.addView(View(this).apply {
                layoutParams = LinearLayout.LayoutParams(0, dp(1), 1f)
            })
        }
    }

    private fun getRecentEmojis(): List<String> {
        val raw = getSharedPreferences(KeyboardPrefs.PREF_NAME, Context.MODE_PRIVATE)
            .getString("recent_emojis", "[]") ?: "[]"
        val list = mutableListOf<String>()
        runCatching {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val s = arr.optString(i, "")
                if (s.isNotEmpty()) list.add(s)
            }
        }
        return if (list.isEmpty()) {
            listOf("😀", "😂", "🤣", "❤️", "👍", "🙏", "🔥", "🥰", "😭", "🥳", "✨", "🇱🇰")
        } else list
    }

    private fun saveRecentEmoji(emoji: String) {
        val current = getRecentEmojis().toMutableList()
        current.remove(emoji)
        current.add(0, emoji)
        val arr = JSONArray()
        for (em in current.take(36)) arr.put(em)
        getSharedPreferences(KeyboardPrefs.PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString("recent_emojis", arr.toString())
            .apply()
    }

    private fun renderEmojiPanel(
        theme: KeyboardThemeColors,
        hasBgPhoto: Boolean,
        effectiveTextColor: Int,
        keyHeightDp: Int
    ) {
        val categories = listOf(
            "🕒" to getRecentEmojis(),
            "😀" to listOf(
                "😀", "😃", "😄", "😁", "😆", "😅", "🤣", "😂", "🙂", "🙃", "🫠", "😉",
                "😊", "😇", "🥰", "😍", "🤩", "😘", "😗", "☺️", "😚", "😙", "🥲", "😋",
                "😛", "😜", "🤪", "😝", "🤑", "🤗", "🤭", "🫢", "🫣", "🤫", "🤔", "🫡",
                "🤐", "🤨", "😐", "😑", "😶", "🫥", "😶‍🌫️", "😏", "😒", "🙄", "😬", "😮‍💨",
                "🤥", "😌", "😔", "😪", "🤤", "😴", "😷", "🤒", "🤕", "🤢", "🤮", "🤧",
                "🥵", "🥶", "🥴", "😵", "😵‍💫", "🤯", "🤠", "🥳", "🥸", "😎", "🤓", "🧐",
                "😕", "🫤", "😟", "🙁", "☹️", "😮", "😯", "😲", "😳", "🥺", "🥹", "😦",
                "😧", "😨", "😰", "😥", "😢", "😭", "😱", "😖", "😣", "😞", "😓", "😩",
                "😫", "🥱", "😤", "😡", "😠", "🤬", "😈", "👿", "💀", "☠️", "💩", "🤡",
                "👹", "👺", "👻", "👽", "👾", "🤖", "😺", "😸", "😹", "😻", "😼", "😽"
            ),
            "👋" to listOf(
                "👋", "🤚", "🖐️", "✋", "🖖", "🫱", "🫲", "🫳", "🫴", "👌", "🤌", "🤏",
                "✌️", "🤞", "🫰", "🤟", "🤘", "🤙", "👈", "👉", "👆", "🖕", "👇", "☝️",
                "🫵", "👍", "👎", "✊", "👊", "🤛", "🤜", "👏", "🙌", "🫶", "👐", "🤲",
                "🤝", "🙏", "✍️", "💅", "🤳", "💪", "🦾", "🦵", "🦶", "👂", "🦻", "👃",
                "🧠", "🫀", "🫁", "🦷", "🦴", "👀", "👁️", "👅", "👄", "🫦", "👶", "🧒",
                "👦", "👧", "🧑", "👱", "👨", "🧔", "👩", "🧓", "👴", "👵", "🙍", "🙎",
                "🙅", "🙆", "💁", "🙋", "🧏", "🙇", "🤦", "🤷", "👮", "🕵️", "💂", "🥷",
                "👷", "🫅", "🤴", "👸", "👳", "👲", "🧕", "🤵", "👰", "🤰", "🤱", "👼",
                "🎅", "🤶", "🦸", "🦹", "🧙", "🧚", "🧛", "🧜", "🧝", "🧞", "🧟", "💃"
            ),
            "❤️" to listOf(
                "❤️", "🩷", "🧡", "💛", "💚", "💙", "🩵", "💜", "🖤", "🩶", "🤍", "🤎",
                "💔", "❤️‍🔥", "❤️‍🩹", "❣️", "💕", "💞", "💓", "💗", "💖", "💘", "💝", "💟",
                "♥️", "💋", "💌", "💐", "🌹", "🥀", "🪷", "🌺", "🌸", "🌼", "🌻", "💍",
                "💎", "👑", "✨", "🌟", "💫", "⚡", "🔥", "💥", "💢", "💯", "💦", "💨",
                "🕊️", "🦋", "🧸", "🎀", "🎁", "🥂", "🍾", "🍫", "🍓", "🍒", "🎶", "🎵"
            ),
            "🐶" to listOf(
                "🐶", "🐱", "🐭", "🐹", "🐰", "🦊", "🐻", "🐼", "🐻‍❄️", "🐨", "🐯", "🦁",
                "🐮", "🐷", "🐽", "🐸", "🐵", "🙈", "🙉", "🙊", "🐒", "🐔", "🐧", "🐦",
                "🐤", "🐣", "🐥", "🦆", "🦅", "🦉", "🦇", "🐺", "🐗", "🐴", "🦄", "🐝",
                "🪱", "🐛", "🦋", "🐌", "🐞", "🐜", "🪰", "🪲", "🪳", "🦟", "🦗", "🕷️",
                "🦂", "🐢", "🐍", "🦎", "🦖", "🦕", "🐙", "🦑", "🦐", "🦞", "🦀", "🐡",
                "🐠", "🐟", "🐬", "🐳", "🐋", "🦈", "🐊", "🐅", "🐆", "🦓", "🦍", "🦧",
                "🐘", "🦛", "🦏", "🐪", "🐫", "🦒", "🦘", "🦬", "🐃", "🐂", "🐄", "🐎",
                "🐖", "🐏", "🐑", "🦙", "🐐", "🦌", "🐕", "🐩", "🦮", "🐈", "🦚", "🦜",
                "🌵", "🎄", "🌲", "🌳", "🌴", "🪵", "🌱", "🌿", "☘️", "🍀", "🍁", "🍂"
            ),
            "🍔" to listOf(
                "🍏", "🍎", "🍐", "🍊", "🍋", "🍌", "🍉", "🍇", "🍓", "🫐", "🍈", "🍒",
                "🍑", "🥭", "🍍", "🥥", "🥝", "🍅", "🍆", "🥑", "🥦", "🥬", "🥒", "🌶️",
                "🫑", "🌽", "🥕", "🫒", "🧄", "🧅", "🥔", "🍠", "🥐", "🥯", "🍞", "🥖",
                "🥨", "🧀", "🥚", "🍳", "🧈", "🥞", "🧇", "🥓", "🥩", "🍗", "🍖", "🌭",
                "🍔", "🍟", "🍕", "🫓", "🥪", "🥙", "🧆", "🌮", "🌯", "🫔", "🥗", "🥘",
                "🫕", "🍝", "🍜", "🍲", "🍛", "🍣", "🍱", "🥟", "🍤", "🍙", "🍚", "🍘",
                "🍦", "🍧", "🍨", "🍩", "🍪", "🎂", "🍰", "🧁", "🥧", "🍫", "🍬", "🍭",
                "🍮", "🍯", "🍼", "🥛", "☕", "🫖", "🍵", "🍶", "🍾", "🍷", "🍸", "🍹",
                "🍺", "🍻", "🥂", "🥃", "🥤", "🧋", "🧃", "🧉", "🧊", "🥢", "🍽️", "🍴"
            ),
            "⚽" to listOf(
                "⚽", "🏀", "🏈", "⚾", "🥎", "🎾", "🏐", "🏉", "🥏", "🎱", "🪀", "🏓",
                "🏸", "🏒", "🏑", "🥍", "🏏", "🪃", "🥅", "⛳", "🪁", "🏹", "🎣", "🤿",
                "🥊", "🥋", "🎽", "🛹", "🛼", "🛷", "⛸️", "🥌", "🎿", "⛷️", "🏂", "🪂",
                "🏋️", "🤼", "🤸", "⛹️", "🤺", "🤾", "🏌️", "🏇", "🧘", "🏄", "🏊", "🤽",
                "🚣", "🧗", "🚵", "🚴", "🏆", "🥇", "🥈", "🥉", "🏅", "🎖️", "🏵️", "🎗️",
                "🎫", "🎟️", "🎪", "🎭", "🎨", "🎬", "🎤", "🎧", "🎼", "🎹", "🥁", "🪘",
                "🎷", "🎺", "🪗", "🎸", "🪕", "🎻", "🎲", "♟️", "🎯", "🎳", "🎮", "🕹️"
            ),
            "🚗" to listOf(
                "🚗", "🚕", "🚙", "🚌", "🚎", "🏎️", "🚓", "🚑", "🚒", "🚐", "🛻", "🚚",
                "🚛", "🚜", "🦯", "🦽", "🦼", "🛴", "🚲", "🛵", "🏍️", "🛺", "🚨", "🚔",
                "🚍", "🚘", "🚖", "🛞", "🚡", "🚠", "🚟", "🚃", "🚋", "🚞", "🚝", "🚄",
                "🚅", "🚈", "🚂", "🚆", "🚇", "🚊", "🚉", "✈️", "🛫", "🛬", "🛩️", "💺",
                "🛰️", "🚀", "🛸", "🚁", "🛶", "⛵", "🚤", "🛥️", "🛳️", "⛴️", "🚢", "⚓",
                "⛽", "🚧", "🚦", "🚥", "🗺️", "🗽", "🗼", "🏰", "🏯", "🏟️", "🎡", "🎢",
                "🏠", "🏡", "🏢", "🏣", "🏥", "🏦", "🏨", "🏪", "🏫", "🏬", "🏭", "🕌",
                "🛕", "⛪", "🌆", "🌃", "🌉", "📱", "💻", "🖥️", "⌨️", "🖱️", "📷", "📸",
                "📹", "🎥", "📺", "📻", "🎙️", "⏱️", "⏰", "🔋", "🔌", "💡", "🔦", "💰"
            ),
            "🎉" to listOf(
                "🎉", "🎊", "🎈", "🎁", "🎀", "🪅", "🪄", "🪩", "☀️", "🌤️", "⛅", "🌥️",
                "☁️", "🌦️", "🌧️", "⛈️", "🌩️", "🌨️", "❄️", "☃️", "⛄", "🌬️", "💨", "💧",
                "💦", "☔", "☂️", "🌊", "🌫️", "🌙", "🌛", "🌜", "⭐", "🌟", "💫", "✨",
                "✅", "❌", "⭕", "🛑", "⛔", "📛", "🚫", "💯", "💢", "♨️", "❗", "❓",
                "‼️", "⁉️", "⚠️", "🚸", "🔱", "⚜️", "🔰", "♻️", "✳️", "❇️", "➕", "➖",
                "➗", "✖️", "♾️", "💲", "🔴", "🟠", "🟡", "🟢", "🔵", "🟣", "⚫", "⚪",
                "🇱🇰", "🇮🇳", "🇺🇸", "🇬🇧", "🇦🇺", "🇨🇦", "🇯🇵", "🇰🇷", "🇩🇪", "🇫🇷", "🇦🇪", "🇸🇬"
            )
        )

        val panelBg = if (hasBgPhoto) Color.parseColor("#AA0F172A") else Color.parseColor(theme.specialKeyHex)
        val cellBg = if (hasBgPhoto) Color.parseColor("#331E293B") else Color.TRANSPARENT
        val accentBg = Color.parseColor(theme.accentHex)

        val topBarRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(38)
            ).apply { setMargins(0, dp(2), 0, dp(4)) }
        }

        val catScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
        }
        val catRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        for (idx in categories.indices) {
            val tabBtn = Button(this).apply {
                text = categories[idx].first
                textSize = 18f
                isAllCaps = false
                background = pillDrawable(if (emojiCategory == idx) accentBg else panelBg)
                setPadding(dp(8), 0, dp(8), 0)
                minWidth = 0
                minimumWidth = 0
                minHeight = 0
                minimumHeight = 0
                layoutParams = LinearLayout.LayoutParams(dp(40), LinearLayout.LayoutParams.MATCH_PARENT).apply {
                    setMargins(dp(2), 0, dp(2), 0)
                }
                setOnClickListener {
                    feedback(it)
                    emojiCategory = idx
                    renderKeys()
                }
            }
            catRow.addView(tabBtn)
        }
        catScroll.addView(catRow)
        topBarRow.addView(catScroll)

        val backBtn = Button(this).apply {
            text = "ABC"
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(effectiveTextColor)
            background = pillDrawable(panelBg)
            setPadding(dp(10), 0, dp(10), 0)
            minWidth = 0
            minimumWidth = 0
            minHeight = 0
            minimumHeight = 0
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.MATCH_PARENT).apply {
                setMargins(dp(4), 0, dp(2), 0)
            }
            setOnClickListener {
                feedback(it)
                panelMode = PanelMode.NONE
                renderKeys()
            }
        }
        topBarRow.addView(backBtn)

        val delBtn = Button(this).apply {
            text = "⌫"
            textSize = 16f
            setTextColor(effectiveTextColor)
            background = pillDrawable(panelBg)
            setPadding(dp(10), 0, dp(10), 0)
            minWidth = 0
            minimumWidth = 0
            minHeight = 0
            minimumHeight = 0
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.MATCH_PARENT).apply {
                setMargins(dp(2), 0, dp(2), 0)
            }
            setOnClickListener {
                feedback(it)
                performBackspace()
            }
        }
        topBarRow.addView(delBtn)
        keysContainer.addView(topBarRow)

        val gridHeight = dp((keyHeightDp * 4 - 16).coerceAtLeast(180))
        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, gridHeight)
        }
        val gridCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        val emojis = categories[emojiCategory.coerceIn(0, categories.lastIndex)].second
        val cols = 6
        for (i in emojis.indices step cols) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    dp(50)
                ).apply { setMargins(0, dp(1), 0, dp(1)) }
            }
            for (c in 0 until cols) {
                val idx = i + c
                if (idx < emojis.size) {
                    val em = emojis[idx]
                    val btn = Button(this).apply {
                        text = em
                        textSize = 27f
                        background = pillDrawable(cellBg)
                        setPadding(0, 0, 0, 0)
                        minWidth = 0
                        minimumWidth = 0
                        minHeight = 0
                        minimumHeight = 0
                        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f).apply {
                            setMargins(dp(1), 0, dp(1), 0)
                        }
                        setOnClickListener {
                            feedback(it)
                            commitBuffer(applyAutoCorrect = false)
                            currentInputConnection?.commitText(em, 1)
                            saveRecentEmoji(em)
                        }
                    }
                    row.addView(btn)
                } else {
                    row.addView(View(this).apply {
                        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
                    })
                }
            }
            gridCol.addView(row)
        }
        scroll.addView(gridCol)
        keysContainer.addView(scroll)
    }

    private fun pasteTextSmartly(text: String) {
        val ic = currentInputConnection ?: return
        runCatching {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            cm?.setPrimaryClip(ClipData.newPlainText("D Board", text))
        }
        val pkg = currentInputEditorInfo?.packageName?.lowercase() ?: ""
        val isBrowser = pkg.contains("chrome") || pkg.contains("firefox") || pkg.contains("brave") ||
            pkg.contains("opera") || pkg.contains("edge") || pkg.contains("browser")
        if (!isBrowser) {
            if (ic.performContextMenuAction(android.R.id.paste)) return
        }
        // Chunked commitText (8 chars every 20ms) prevents xterm.js / mobile browser terminals from dropping chars
        val chunkSize = 8
        var idx = 0
        fun sendNextChunk() {
            val conn = currentInputConnection ?: return
            if (idx >= text.length) return
            val end = (idx + chunkSize).coerceAtMost(text.length)
            conn.commitText(text.substring(idx, end), 1)
            idx = end
            if (idx < text.length) {
                repeatHandler.postDelayed({ sendNextChunk() }, 20L)
            }
        }
        sendNextChunk()
    }

    private fun renderClipboardPanel(
        theme: KeyboardThemeColors,
        hasBgPhoto: Boolean,
        effectiveTextColor: Int,
        keyHeightDp: Int
    ) {
        val panelBg = if (hasBgPhoto) Color.parseColor("#AA0F172A") else Color.parseColor(theme.specialKeyHex)
        val cardBg = if (hasBgPhoto) Color.parseColor("#991E293B") else Color.parseColor(theme.keyHex)

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(38)
            ).apply { setMargins(dp(2), dp(2), dp(2), dp(4)) }
        }

        val title = TextView(this).apply {
            text = "📋 කොපි කරපු ඒවා (Clipboard)"
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(effectiveTextColor)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        val clearBtn = Button(this).apply {
            text = "Clear All"
            textSize = 12f
            isAllCaps = false
            setTextColor(effectiveTextColor)
            background = pillDrawable(panelBg)
            setPadding(dp(10), 0, dp(10), 0)
            minWidth = 0
            minimumWidth = 0
            minHeight = 0
            minimumHeight = 0
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(32)).apply {
                setMargins(0, 0, dp(6), 0)
            }
            setOnClickListener {
                feedback(it)
                ClipboardHistory.clear(this@SinhalaImeService)
                renderKeys()
            }
        }

        val backBtn = Button(this).apply {
            text = "ABC"
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#0B1120"))
            background = pillDrawable(Color.parseColor(theme.accentHex))
            setPadding(dp(12), 0, dp(12), 0)
            minWidth = 0
            minimumWidth = 0
            minHeight = 0
            minimumHeight = 0
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(32))
            setOnClickListener {
                feedback(it)
                panelMode = PanelMode.NONE
                renderKeys()
            }
        }

        header.addView(title)
        header.addView(clearBtn)
        header.addView(backBtn)
        keysContainer.addView(header)

        val listHeight = dp((keyHeightDp * 4 - 22).coerceAtLeast(160))
        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, listHeight)
        }
        val listCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        val items = ClipboardHistory.getItems(this)
        if (items.isEmpty()) {
            val emptyTv = TextView(this).apply {
                text = "තවම කොපි කරපු දේවල් නැහැ. Text එකක් copy කරාම මෙතන පෙන්නයි."
                textSize = 13f
                setTextColor(effectiveTextColor)
                gravity = Gravity.CENTER
                setPadding(dp(12), dp(36), dp(12), dp(12))
            }
            listCol.addView(emptyTv)
        } else {
            for (item in items) {
                val itemRow = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { setMargins(dp(2), dp(3), dp(2), dp(3)) }
                }

                val card = Button(this).apply {
                    text = item
                    isAllCaps = false
                    textSize = 13f
                    maxLines = 2
                    ellipsize = TextUtils.TruncateAt.END
                    gravity = Gravity.START or Gravity.CENTER_VERTICAL
                    setTextColor(effectiveTextColor)
                    background = pillDrawable(cardBg)
                    setPadding(dp(12), dp(8), dp(12), dp(8))
                    minHeight = 0
                    minimumHeight = 0
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                        setMargins(0, 0, dp(4), 0)
                    }
                    setOnClickListener {
                        feedback(it)
                        commitBuffer(applyAutoCorrect = false)
                        pasteTextSmartly(item)
                        panelMode = PanelMode.NONE
                        renderKeys()
                    }
                }

                val delItemBtn = Button(this).apply {
                    text = "🗑"
                    textSize = 14f
                    setTextColor(Color.parseColor("#F87171"))
                    background = pillDrawable(panelBg)
                    setPadding(0, 0, 0, 0)
                    minWidth = 0
                    minimumWidth = 0
                    minHeight = 0
                    minimumHeight = 0
                    layoutParams = LinearLayout.LayoutParams(dp(38), dp(38))
                    setOnClickListener {
                        feedback(it)
                        ClipboardHistory.removeItem(this@SinhalaImeService, item)
                        renderKeys()
                    }
                }

                val copyItemBtn = Button(this).apply {
                    text = "📄"
                    textSize = 14f
                    setTextColor(effectiveTextColor)
                    background = pillDrawable(panelBg)
                    setPadding(0, 0, 0, 0)
                    minWidth = 0
                    minimumWidth = 0
                    minHeight = 0
                    minimumHeight = 0
                    layoutParams = LinearLayout.LayoutParams(dp(36), dp(38)).apply {
                        setMargins(0, 0, dp(4), 0)
                    }
                    setOnClickListener {
                        feedback(it)
                        runCatching {
                            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(ClipData.newPlainText("D Board", item))
                        }
                        Toast.makeText(this@SinhalaImeService, "Copied!", Toast.LENGTH_SHORT).show()
                    }
                }

                itemRow.addView(card)
                itemRow.addView(copyItemBtn)
                itemRow.addView(delItemBtn)
                listCol.addView(itemRow)
            }
        }

        scroll.addView(listCol)
        keysContainer.addView(scroll)
    }

    private fun pillDrawable(colorInt: Int, radiusDp: Int = 8): GradientDrawable {
        return GradientDrawable().apply {
            setColor(colorInt)
            cornerRadius = dp(radiusDp).toFloat()
        }
    }

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }
}
