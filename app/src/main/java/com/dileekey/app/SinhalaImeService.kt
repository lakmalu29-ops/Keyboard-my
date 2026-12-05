package com.dileekey.app

import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.inputmethodservice.InputMethodService
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class SinhalaImeService : InputMethodService() {

    private enum class KeyboardMode { SINHALA, ENGLISH, SYMBOLS }

    private var mode = KeyboardMode.SINHALA
    private var isShift = false
    private val singlishBuffer = StringBuilder()

    private lateinit var rootLayout: LinearLayout
    private lateinit var previewText: TextView
    private lateinit var modeBadge: Button
    private lateinit var keysContainer: LinearLayout

    private val qwertyRows = listOf(
        listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p"),
        listOf("a", "s", "d", "f", "g", "h", "j", "k", "l"),
        listOf("SHIFT", "z", "x", "c", "v", "b", "n", "m", "DEL"),
        listOf("?123", "LANG", "SPACE", ".", "ENTER")
    )

    private val symbolRows = listOf(
        listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0"),
        listOf("@", "#", "\$", "_", "&", "-", "+", "(", ")", "/"),
        listOf("!", "\"", "'", ":", ";", "?", ",", "*", "DEL"),
        listOf("ABC", "LANG", "SPACE", ".", "ENTER")
    )

    override fun onCreateInputView(): View {
        rootLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#0B1120"))
            setPadding(dp(4), dp(6), dp(4), dp(8))
        }

        // Top Suggestion / Singlish Preview Bar
        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(2), dp(8), dp(6))
        }

        previewText = TextView(this).apply {
            setTextColor(Color.parseColor("#38BDF8"))
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            text = "සිංග්ලිශ් (Singlish Ready)"
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        modeBadge = Button(this).apply {
            text = "සිංහල"
            textSize = 12f
            isAllCaps = false
            setTextColor(Color.parseColor("#0B1120"))
            background = pillDrawable("#10B981")
            setPadding(dp(12), dp(4), dp(12), dp(4))
            minHeight = 0
            minimumHeight = 0
            setOnClickListener { toggleLanguage() }
        }

        topBar.addView(previewText)
        topBar.addView(modeBadge)
        rootLayout.addView(topBar)

        keysContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        rootLayout.addView(keysContainer)

        renderKeys()
        return rootLayout
    }

    override fun onStartInput(attribute: EditorInfo?, restarting: Boolean) {
        super.onStartInput(attribute, restarting)
        singlishBuffer.clear()
        updatePreview()
    }

    override fun onFinishInput() {
        super.onFinishInput()
        singlishBuffer.clear()
        updatePreview()
    }

    private fun toggleLanguage() {
        commitBuffer()
        mode = if (mode == KeyboardMode.SINHALA) KeyboardMode.ENGLISH else KeyboardMode.SINHALA
        isShift = false
        renderKeys()
        updatePreview()
    }

    private fun renderKeys() {
        if (!::keysContainer.isInitialized) return
        keysContainer.removeAllViews()

        val rows = if (mode == KeyboardMode.SYMBOLS) symbolRows else qwertyRows
        for (row in rows) {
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
                    "SPACE" -> 4.2f
                    "SHIFT", "DEL", "?123", "ABC", "LANG", "ENTER" -> 1.5f
                    else -> 1f
                }

                val label = when (key) {
                    "SHIFT" -> if (isShift) "⬆" else "⇧"
                    "DEL" -> "⌫"
                    "LANG" -> if (mode == KeyboardMode.SINHALA) "EN" else "සිං"
                    "SPACE" -> if (mode == KeyboardMode.SINHALA) "සිංහල (Space)" else "English (Space)"
                    "ENTER" -> "↵"
                    else -> if (isShift && mode != KeyboardMode.SYMBOLS) key.uppercase() else key
                }

                val isSpecial = key in setOf("SHIFT", "DEL", "?123", "ABC", "LANG", "ENTER")
                val bgColor = when (key) {
                    "ENTER" -> "#0284C7"
                    "LANG" -> "#0F766E"
                    else -> if (isSpecial) "#1E293B" else "#283548"
                }

                val btn = Button(this).apply {
                    text = label
                    isAllCaps = false
                    setTextColor(Color.WHITE)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, if (key == "SPACE") 13f else 16f)
                    background = pillDrawable(bgColor)
                    setPadding(0, 0, 0, 0)
                    minWidth = 0
                    minimumWidth = 0
                    layoutParams = LinearLayout.LayoutParams(0, dp(46), weight).apply {
                        setMargins(dp(2), 0, dp(2), 0)
                    }
                    setOnClickListener { handleKeyPress(key) }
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

    private fun handleKeyPress(key: String) {
        val ic = currentInputConnection ?: return
        when (key) {
            "SHIFT" -> {
                isShift = !isShift
                renderKeys()
            }
            "?123" -> {
                commitBuffer()
                mode = KeyboardMode.SYMBOLS
                renderKeys()
            }
            "ABC" -> {
                mode = KeyboardMode.SINHALA
                renderKeys()
            }
            "LANG" -> toggleLanguage()
            "DEL" -> {
                if (mode == KeyboardMode.SINHALA && singlishBuffer.isNotEmpty()) {
                    singlishBuffer.deleteCharAt(singlishBuffer.length - 1)
                    if (singlishBuffer.isEmpty()) {
                        ic.setComposingText("", 1)
                    } else {
                        ic.setComposingText(SinglishConverter.toSinhala(singlishBuffer.toString()), 1)
                    }
                    updatePreview()
                } else {
                    ic.deleteSurroundingText(1, 0)
                }
            }
            "SPACE" -> {
                commitBuffer()
                ic.commitText(" ", 1)
            }
            "ENTER" -> {
                commitBuffer()
                sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER)
            }
            else -> {
                val outChar = if (isShift && mode != KeyboardMode.SYMBOLS) key.uppercase() else key
                if (mode == KeyboardMode.SINHALA && outChar.length == 1 && outChar[0].isLetter()) {
                    singlishBuffer.append(outChar)
                    val sinhala = SinglishConverter.toSinhala(singlishBuffer.toString())
                    ic.setComposingText(sinhala, 1)
                    updatePreview()
                } else {
                    commitBuffer()
                    ic.commitText(outChar, 1)
                }
                if (isShift) {
                    isShift = false
                    renderKeys()
                }
            }
        }
    }

    private fun commitBuffer() {
        val ic = currentInputConnection ?: return
        if (singlishBuffer.isNotEmpty()) {
            val sinhala = SinglishConverter.toSinhala(singlishBuffer.toString())
            ic.commitText(sinhala, 1)
            singlishBuffer.clear()
            updatePreview()
        }
    }

    private fun updatePreview() {
        if (!::previewText.isInitialized) return
        previewText.text = when {
            mode == KeyboardMode.ENGLISH -> "English Mode"
            mode == KeyboardMode.SYMBOLS -> "Symbols"
            singlishBuffer.isNotEmpty() -> "$singlishBuffer → ${SinglishConverter.toSinhala(singlishBuffer.toString())}"
            else -> "සිංග්ලිශ් (Singlish Ready)"
        }
    }

    private fun pillDrawable(hex: String): GradientDrawable {
        return GradientDrawable().apply {
            setColor(Color.parseColor(hex))
            cornerRadius = dp(8).toFloat()
        }
    }

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }
}
