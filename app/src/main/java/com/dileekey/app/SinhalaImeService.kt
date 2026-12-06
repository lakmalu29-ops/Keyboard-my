package com.dileekey.app

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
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
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

class SinhalaImeService : InputMethodService() {

    private enum class KeyboardMode { SINHALA, ENGLISH, SYMBOLS }

    private var mode = KeyboardMode.SINHALA
    private var isShift = false
    private val singlishBuffer = StringBuilder()
    private val englishWordBuffer = StringBuilder()
    private var lastAutoCorrectOriginal: String? = null
    private var lastAutoCorrectReplaced: String? = null

    private lateinit var rootFrame: FrameLayout
    private lateinit var bgImageView: ImageView
    private lateinit var bgDimView: View
    private lateinit var rootLayout: LinearLayout
    private lateinit var previewText: TextView
    private lateinit var modeBadge: Button
    private lateinit var settingsBtn: Button
    private lateinit var suggestionStrip: LinearLayout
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
    }

    override fun onDestroy() {
        isDeleting = false
        repeatHandler.removeCallbacks(deleteRunnable)
        getSharedPreferences(KeyboardPrefs.PREF_NAME, Context.MODE_PRIVATE)
            .unregisterOnSharedPreferenceChangeListener(prefListener)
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
            setPadding(dp(4), dp(6), dp(4), dp(36))
            setOnApplyWindowInsetsListener { v, insets ->
                val navBottom = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    insets.getInsets(WindowInsets.Type.navigationBars()).bottom
                } else {
                    @Suppress("DEPRECATION")
                    insets.systemWindowInsetBottom
                }
                v.setPadding(dp(4), dp(6), dp(4), maxOf(navBottom, dp(28)))
                insets
            }
        }

        // Top Bar: Live Preview + Mode Badge + Settings Icon
        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(2), dp(6), dp(4))
        }

        previewText = TextView(this).apply {
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            text = "සිංග්ලිශ් (Singlish Ready)"
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        modeBadge = Button(this).apply {
            text = "සිංහල"
            textSize = 12f
            isAllCaps = false
            setPadding(dp(12), dp(4), dp(12), dp(4))
            minHeight = 0
            minimumHeight = 0
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(32))
                .apply { setMargins(0, 0, dp(6), 0) }
            setOnClickListener { toggleLanguage() }
        }

        settingsBtn = Button(this).apply {
            text = "⚙"
            textSize = 17f
            isAllCaps = false
            setPadding(0, 0, 0, 0)
            minWidth = 0
            minimumWidth = 0
            minHeight = 0
            minimumHeight = 0
            layoutParams = LinearLayout.LayoutParams(dp(36), dp(32))
            setOnClickListener { openSettings() }
        }

        topBar.addView(previewText)
        topBar.addView(modeBadge)
        topBar.addView(settingsBtn)
        rootLayout.addView(topBar)

        // Word Suggestion Strip
        suggestionStrip = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), dp(2), dp(4), dp(4))
        }
        rootLayout.addView(suggestionStrip)

        keysContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        rootLayout.addView(keysContainer)

        rootLayout.addOnLayoutChangeListener { _, _, top, _, bottom, _, _, _, _ ->
            val h = (bottom - top).coerceAtLeast(0)
            if (bgImageView.layoutParams.height != h) {
                bgImageView.layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, h)
                bgDimView.layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, h)
            }
        }

        rootFrame.addView(bgImageView)
        rootFrame.addView(bgDimView)
        rootFrame.addView(rootLayout)

        renderKeys()
        updatePreviewAndSuggestions()
        return rootFrame
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        renderKeys()
        updatePreviewAndSuggestions()
    }

    override fun onStartInput(attribute: EditorInfo?, restarting: Boolean) {
        super.onStartInput(attribute, restarting)
        singlishBuffer.clear()
        englishWordBuffer.clear()
        lastAutoCorrectOriginal = null
        lastAutoCorrectReplaced = null
        updatePreviewAndSuggestions()
    }

    override fun onFinishInput() {
        super.onFinishInput()
        isDeleting = false
        repeatHandler.removeCallbacks(deleteRunnable)
        singlishBuffer.clear()
        englishWordBuffer.clear()
        lastAutoCorrectOriginal = null
        lastAutoCorrectReplaced = null
        updatePreviewAndSuggestions()
    }

    private fun openSettings() {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        startActivity(intent)
    }

    private fun toggleLanguage() {
        commitBuffer(applyAutoCorrect = false)
        englishWordBuffer.clear()
        mode = if (mode == KeyboardMode.SINHALA) KeyboardMode.ENGLISH else KeyboardMode.SINHALA
        isShift = false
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
        keysContainer.removeAllViews()

        val themeIdx = KeyboardPrefs.getThemeIndex(this)
        val theme = KeyboardPrefs.themes[themeIdx]
        val isLightTheme = (theme.name == "Light Clean")
        val keyHeightDp = KeyboardPrefs.getKeyHeightDp(this)
        val fontSizeSp = KeyboardPrefs.getFontSizeSp(this)
        val showNumberRow = KeyboardPrefs.getShowNumberRow(this)
        val customFontHex = KeyboardPrefs.getFontColorHex(this)

        val bgFile = KeyboardPrefs.getBgImageFile(this)
        val hasBgPhoto = bgFile.exists() && bgFile.length() > 0L

        if (hasBgPhoto) {
            val bmp = BitmapFactory.decodeFile(bgFile.absolutePath)
            if (bmp != null) {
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

        previewText.setTextColor(Color.parseColor(theme.accentHex))
        modeBadge.setTextColor(Color.parseColor("#0B1120"))
        modeBadge.background = pillDrawable(Color.parseColor(theme.accentHex))
        settingsBtn.setTextColor(effectiveTextColor)
        settingsBtn.background = pillDrawable(
            if (hasBgPhoto) Color.parseColor("#AA111827") else Color.parseColor(theme.specialKeyHex)
        )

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

            for (key in row) {
                val weight = when (key) {
                    "SPACE" -> 3.8f
                    "SHIFT", "DEL", "?123", "ABC", "LANG", "ENTER" -> 1.4f
                    else -> 1f
                }

                val label = when (key) {
                    "SHIFT" -> if (isShift) "⬆" else "⇧"
                    "DEL" -> "⌫"
                    "LANG" -> if (mode == KeyboardMode.SINHALA) "EN" else "සිං"
                    "SPACE" -> if (mode == KeyboardMode.SINHALA) "සිංහල" else "English"
                    "ENTER" -> "↵"
                    else -> if (isShift && mode != KeyboardMode.SYMBOLS) key.uppercase() else key
                }

                val isSpecial = key in setOf("SHIFT", "DEL", "?123", "ABC", "LANG", "ENTER")
                val keyBgInt = when {
                    key == "ENTER" -> Color.parseColor(theme.accentHex)
                    hasBgPhoto -> Color.parseColor(if (isSpecial) "#AA0F172A" else "#991E293B")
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
                    background = pillDrawable(keyBgInt)
                    setPadding(0, 0, 0, 0)
                    minWidth = 0
                    minimumWidth = 0
                    minHeight = 0
                    minimumHeight = 0
                    val h = if (isNumRow) dp(numRowHeightDp) else dp(keyHeightDp)
                    layoutParams = LinearLayout.LayoutParams(0, h, weight).apply {
                        setMargins(dp(2), 0, dp(2), 0)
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
                        setOnClickListener {
                            feedback(it)
                            handleKeyPress(key)
                        }
                    }
                }
                rowLayout.addView(btn)
            }
            keysContainer.addView(rowLayout)
        }

        if (::modeBadge.isInitialized) {
            modeBadge.text = when (mode) {
                KeyboardMode.SINHALA -> "සිංහල"
                KeyboardMode.ENGLISH -> "English"
                KeyboardMode.SYMBOLS -> "123"
            }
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

    private fun performBackspace() {
        val ic = currentInputConnection ?: return
        val orig = lastAutoCorrectOriginal
        val repl = lastAutoCorrectReplaced
        if (orig != null && repl != null && singlishBuffer.isEmpty()) {
            lastAutoCorrectOriginal = null
            lastAutoCorrectReplaced = null
            ic.deleteSurroundingText(repl.length + 1, 0)
            ic.commitText(orig, 1)
            WordPredictor.learnWord(this, orig)
            updatePreviewAndSuggestions()
            return
        }
        lastAutoCorrectOriginal = null
        lastAutoCorrectReplaced = null
        if (mode == KeyboardMode.SINHALA && singlishBuffer.isNotEmpty()) {
            singlishBuffer.deleteCharAt(singlishBuffer.length - 1)
            if (singlishBuffer.isEmpty()) {
                ic.setComposingText("", 1)
            } else {
                ic.setComposingText(SinglishConverter.toSinhala(singlishBuffer.toString()), 1)
            }
            updatePreviewAndSuggestions()
        } else {
            if (englishWordBuffer.isNotEmpty()) {
                englishWordBuffer.deleteCharAt(englishWordBuffer.length - 1)
            }
            ic.deleteSurroundingText(1, 0)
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
                commitBuffer(applyAutoCorrect = KeyboardPrefs.getAutoCorrect(this))
                if (englishWordBuffer.isNotEmpty()) {
                    WordPredictor.learnWord(this, englishWordBuffer.toString())
                    englishWordBuffer.clear()
                }
                ic.commitText(" ", 1)
                updatePreviewAndSuggestions()
            }
            "ENTER" -> {
                commitBuffer(applyAutoCorrect = false)
                if (englishWordBuffer.isNotEmpty()) {
                    WordPredictor.learnWord(this, englishWordBuffer.toString())
                    englishWordBuffer.clear()
                }
                sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER)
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
                            WordPredictor.learnWord(this, englishWordBuffer.toString())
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
            WordPredictor.learnWord(this, sinhala)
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
        WordPredictor.learnWord(this, word)
        updatePreviewAndSuggestions()
    }

    private fun updatePreviewAndSuggestions() {
        if (!::previewText.isInitialized || !::suggestionStrip.isInitialized) return

        val sinhalaPreview = if (singlishBuffer.isNotEmpty()) SinglishConverter.toSinhala(singlishBuffer.toString()) else ""
        previewText.text = when {
            mode == KeyboardMode.ENGLISH -> "English Mode"
            mode == KeyboardMode.SYMBOLS -> "Symbols"
            singlishBuffer.isNotEmpty() -> "$singlishBuffer → $sinhalaPreview"
            else -> "සිංග්ලිශ් (Singlish Ready)"
        }

        suggestionStrip.removeAllViews()
        if (!KeyboardPrefs.getShowSuggestions(this) || mode == KeyboardMode.SYMBOLS) {
            suggestionStrip.visibility = View.GONE
            return
        }
        suggestionStrip.visibility = View.VISIBLE

        val theme = KeyboardPrefs.themes[KeyboardPrefs.getThemeIndex(this)]
        val bgFile = KeyboardPrefs.getBgImageFile(this)
        val hasBg = bgFile.exists() && bgFile.length() > 0L
        val chipBg = if (hasBg) Color.parseColor("#AA111827") else Color.parseColor(theme.specialKeyHex)
        val chipText = Color.parseColor(if (hasBg) "#FFFFFF" else theme.textHex)

        val prefix = if (mode == KeyboardMode.SINHALA) sinhalaPreview else englishWordBuffer.toString()
        val suggestions = WordPredictor.getSuggestions(this, prefix, mode == KeyboardMode.SINHALA)

        for (word in suggestions) {
            val chip = Button(this).apply {
                text = word
                isAllCaps = false
                textSize = 13f
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                setTextColor(chipText)
                background = pillDrawable(chipBg)
                setPadding(dp(8), dp(2), dp(8), dp(2))
                minHeight = 0
                minimumHeight = 0
                layoutParams = LinearLayout.LayoutParams(0, dp(32), 1f).apply {
                    setMargins(dp(3), 0, dp(3), 0)
                }
                setOnClickListener {
                    feedback(it)
                    applySuggestion(word)
                }
            }
            suggestionStrip.addView(chip)
        }
    }

    private fun pillDrawable(colorInt: Int): GradientDrawable {
        return GradientDrawable().apply {
            setColor(colorInt)
            cornerRadius = dp(8).toFloat()
        }
    }

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }
}
