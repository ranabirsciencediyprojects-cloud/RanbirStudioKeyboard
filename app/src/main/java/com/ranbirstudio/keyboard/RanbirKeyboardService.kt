package com.ranbirstudio.keyboard

import android.Manifest
import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.inputmethodservice.InputMethodService
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class RanbirKeyboardService : InputMethodService() {

    private enum class ShiftState { OFF, SHIFTED, CAPS_LOCK }
    private enum class KeyMode { ALPHA, NUMBERS, SYMBOLS }
    private enum class PopupMode { NONE, EMOJI, CLIPBOARD }

    private var rootView: View? = null
    private var shiftState = ShiftState.SHIFTED
    private var keyMode = KeyMode.ALPHA
    private var popupMode = PopupMode.NONE
    private var lastShiftTapTime = 0L

    private lateinit var db: VaultDbHelper
    private lateinit var clipboardManager: ClipboardManager
    private var speechRecognizer: SpeechRecognizer? = null
    private var isListening = false
    private var continuousVoiceMode = false

    private val mainHandler = Handler(Looper.getMainLooper())
    private var backspaceRepeatRunnable: Runnable? = null
    private var statusHideRunnable: Runnable? = null

    private val letterKeys = mutableListOf<TextView>()
    private val clipListener = ClipboardManager.OnPrimaryClipChangedListener {
        captureCurrentClip()
    }

    private val alphaChars = listOf(
        "q", "w", "e", "r", "t", "y", "u", "i", "o", "p",
        "a", "s", "d", "f", "g", "h", "j", "k", "l",
        "z", "x", "c", "v", "b", "n", "m"
    )

    private val numberChars = listOf(
        "1", "2", "3", "4", "5", "6", "7", "8", "9", "0",
        "@", "#", "\u20B9", "_", "&", "-", "+", "(", ")",
        "*", "\"", "'", ":", ";", "!", "?"
    )

    private val symbolChars = listOf(
        "~", "`", "|", "\u2022", "\u221A", "\u03C0", "\u00F7", "\u00D7", "\u00B6", "\u0394",
        "\u00A3", "\u00A2", "\u20AC", "\u00A5", "^", "\u00B0", "=", "{", "}",
        "\\", "%", "\u00A9", "\u00AE", "\u2122", "[", "]"
    )

    private val emojiList = listOf(
        "\uD83D\uDE00", "\uD83D\uDE02", "\uD83E\uDD23", "\uD83D\uDE0A", "\uD83D\uDE0D", "\uD83D\uDE18", "\uD83D\uDE0E", "\uD83E\uDD14",
        "\uD83D\uDC4D", "\uD83D\uDC4E", "\uD83D\uDC4F", "\uD83D\uDE4F", "\uD83D\uDCAA", "\uD83D\uDD25", "\u2764\uFE0F", "\uD83D\uDC9A",
        "\uD83D\uDE2D", "\uD83D\uDE21", "\uD83D\uDE31", "\uD83E\uDD73", "\uD83E\uDD29", "\uD83D\uDE34", "\uD83D\uDE4C", "\uD83E\uDD1D",
        "\u2705", "\u274C", "\u26A0\uFE0F", "\u2B50", "\uD83C\uDF89", "\uD83C\uDFAC", "\uD83C\uDFAE", "\uD83D\uDE80",
        "\uD83D\uDCF1", "\uD83D\uDCBB", "\uD83C\uDFA4", "\uD83D\uDCF8", "\uD83C\uDFB5", "\uD83D\uDCA1", "\uD83D\uDD12", "\uD83D\uDCB0",
        "\uD83C\uDDEE\uD83C\uDDF3", "\uD83D\uDC51", "\uD83D\uDC8E", "\u26A1", "\uD83C\uDF1F", "\uD83D\uDE42", "\uD83D\uDE09", "\uD83D\uDC4C"
    )

    override fun onCreate() {
        super.onCreate()
        db = VaultDbHelper(this)
        clipboardManager = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
        clipboardManager.addPrimaryClipChangedListener(clipListener)
        captureCurrentClip()
    }

    @SuppressLint("InflateParams")
    override fun onCreateInputView(): View {
        val view = layoutInflater.inflate(R.layout.keyboard_view, null)
        rootView = view

        bindTopBar(view)
        bindControlBar(view)
        bindKeyboardRows(view)
        bindPopupControls(view)

        val badge = view.findViewById<TextView>(R.id.badge_update)
        badge.visibility = if (Prefs.isUpdateSeen(this)) View.GONE else View.VISIBLE

        applyKeyLabels()
        updateShiftVisual()
        return view
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        rootView?.let { v ->
            val badge = v.findViewById<TextView>(R.id.badge_update)
            badge.visibility = if (Prefs.isUpdateSeen(this)) View.GONE else View.VISIBLE
        }
        val inputType = info?.inputType ?: 0
        if (inputType and EditorInfo.TYPE_MASK_CLASS == EditorInfo.TYPE_CLASS_NUMBER ||
            inputType and EditorInfo.TYPE_MASK_CLASS == EditorInfo.TYPE_CLASS_PHONE
        ) {
            keyMode = KeyMode.NUMBERS
        } else {
            keyMode = KeyMode.ALPHA
        }
        closePopup()
        applyKeyLabels()
    }

    private fun bindTopBar(v: View) {
        // 4 Original Logos
        v.findViewById<View>(R.id.btn_logo_ranbir).setOnClickListener {
            tapFeedback(it); ShortcutLauncher.openUrl(this, ShortcutLauncher.URL_CHANNEL_KDM)
        }
        v.findViewById<View>(R.id.btn_logo_upone).setOnClickListener {
            tapFeedback(it); ShortcutLauncher.openUrl(this, ShortcutLauncher.URL_CHANNEL_KDM)
        }
        v.findViewById<View>(R.id.btn_logo_amr_yt).setOnClickListener {
            tapFeedback(it); ShortcutLauncher.openUrl(this, ShortcutLauncher.URL_CHANNEL_AMR)
        }
        v.findViewById<View>(R.id.btn_logo_amr_fb).setOnClickListener {
            tapFeedback(it); ShortcutLauncher.openFacebookProfile(this)
        }

        // 8 App Shortcuts
        v.findViewById<View>(R.id.btn_app_telegram).setOnClickListener {
            tapFeedback(it); ShortcutLauncher.openTelegram(this)
        }
        v.findViewById<View>(R.id.btn_app_whatsapp).setOnClickListener {
            tapFeedback(it); ShortcutLauncher.openWhatsAppBusiness(this)
        }
        v.findViewById<View>(R.id.btn_app_yt_studio).setOnClickListener {
            tapFeedback(it); ShortcutLauncher.openYtStudio(this)
        }
        v.findViewById<View>(R.id.btn_app_gemini).setOnClickListener {
            tapFeedback(it); ShortcutLauncher.openGemini(this)
        }
        v.findViewById<View>(R.id.btn_app_chatgpt).setOnClickListener {
            tapFeedback(it); ShortcutLauncher.openChatGpt(this)
        }
        v.findViewById<View>(R.id.btn_app_call).setOnClickListener {
            tapFeedback(it); ShortcutLauncher.openDialer(this)
        }
        v.findViewById<View>(R.id.btn_app_vault).setOnClickListener {
            tapFeedback(it); ShortcutLauncher.openNumbersVault(this)
        }
        v.findViewById<View>(R.id.btn_app_settings).setOnClickListener {
            tapFeedback(it); ShortcutLauncher.openSettings(this)
        }
    }

    private fun bindControlBar(v: View) {
        v.findViewById<View>(R.id.btn_ctrl_copy).setOnClickListener {
            tapFeedback(it)
            currentInputConnection?.performContextMenuAction(android.R.id.copy)
            showStatus("Copy किया गया", 1500)
        }
        v.findViewById<View>(R.id.btn_ctrl_paste).setOnClickListener {
            tapFeedback(it)
            val ok = currentInputConnection?.performContextMenuAction(android.R.id.paste) ?: false
            if (!ok) {
                val clip = clipboardManager.primaryClip?.getItemAt(0)?.coerceToText(this)?.toString()
                if (!clip.isNullOrEmpty()) currentInputConnection?.commitText(clip, 1)
            }
            showStatus("Paste किया गया", 1500)
        }
        v.findViewById<View>(R.id.btn_ctrl_cut).setOnClickListener {
            tapFeedback(it)
            currentInputConnection?.performContextMenuAction(android.R.id.cut)
            showStatus("Cut किया गया", 1500)
        }
        v.findViewById<View>(R.id.btn_ctrl_select_all).setOnClickListener {
            tapFeedback(it)
            currentInputConnection?.performContextMenuAction(android.R.id.selectAll)
            showStatus("सब Select किया गया", 1500)
        }
        v.findViewById<View>(R.id.btn_ctrl_undo).setOnClickListener {
            tapFeedback(it)
            sendCtrlKey(KeyEvent.KEYCODE_Z)
            showStatus("Undo (Ctrl+Z) भेजा गया", 1500)
        }
        v.findViewById<View>(R.id.btn_ctrl_redo).setOnClickListener {
            tapFeedback(it)
            sendCtrlKey(KeyEvent.KEYCODE_Y)
            showStatus("Redo (Ctrl+Y) भेजा गया", 1500)
        }
        v.findViewById<View>(R.id.btn_ctrl_clipboard).setOnClickListener {
            tapFeedback(it)
            togglePopup(PopupMode.CLIPBOARD)
        }
        v.findViewById<View>(R.id.btn_ctrl_emoji).setOnClickListener {
            tapFeedback(it)
            togglePopup(PopupMode.EMOJI)
        }
        v.findViewById<View>(R.id.btn_ctrl_mic).setOnClickListener {
            tapFeedback(it)
            toggleVoiceTyping(true)
        }
        v.findViewById<View>(R.id.btn_ctrl_update).setOnClickListener {
            tapFeedback(it)
            Prefs.setUpdateSeen(this, true)
            v.findViewById<TextView>(R.id.badge_update).visibility = View.GONE
            showStatus("Ranbir Keyboard v1.0.0 — Latest Local Build (RS-MASTER)", 3500)
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun bindKeyboardRows(v: View) {
        val letterIds = listOf(
            R.id.key_q, R.id.key_w, R.id.key_e, R.id.key_r, R.id.key_t,
            R.id.key_y, R.id.key_u, R.id.key_i, R.id.key_o, R.id.key_p,
            R.id.key_a, R.id.key_s, R.id.key_d, R.id.key_f, R.id.key_g,
            R.id.key_h, R.id.key_j, R.id.key_k, R.id.key_l,
            R.id.key_z, R.id.key_x, R.id.key_c, R.id.key_v, R.id.key_b,
            R.id.key_n, R.id.key_m
        )

        letterKeys.clear()
        for (id in letterIds) {
            val tv = v.findViewById<TextView>(id)
            letterKeys.add(tv)
            tv.setOnClickListener {
                tapFeedback(it)
                val out = tv.text.toString()
                if (out.isNotEmpty()) {
                    currentInputConnection?.commitText(out, 1)
                    updateSuggestions()
                    if (keyMode == KeyMode.ALPHA && shiftState == ShiftState.SHIFTED) {
                        shiftState = ShiftState.OFF
                        applyKeyLabels()
                        updateShiftVisual()
                    }
                }
            }
        }

        // Repeating Backspace
        val btnBack = v.findViewById<ImageButton>(R.id.key_backspace)
        btnBack.setOnTouchListener { view, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    view.isPressed = true
                    tapFeedback(view)
                    deleteOneChar()
                    startBackspaceRepeat()
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    view.isPressed = false
                    stopBackspaceRepeat()
                    true
                }
                else -> false
            }
        }

        // Smart Enter
        v.findViewById<ImageButton>(R.id.key_enter).setOnClickListener {
            tapFeedback(it)
            handleEnterKey()
        }

        // 123 Toggle
        v.findViewById<TextView>(R.id.key_123).setOnClickListener {
            tapFeedback(it)
            closePopup()
            keyMode = if (keyMode == KeyMode.NUMBERS) KeyMode.ALPHA else KeyMode.NUMBERS
            applyKeyLabels()
        }

        // #!? Toggle
        v.findViewById<TextView>(R.id.key_sym).setOnClickListener {
            tapFeedback(it)
            closePopup()
            keyMode = if (keyMode == KeyMode.SYMBOLS) KeyMode.ALPHA else KeyMode.SYMBOLS
            applyKeyLabels()
        }

        // Comma, Period, ?!, Ellipsis
        v.findViewById<TextView>(R.id.key_comma).setOnClickListener {
            tapFeedback(it); currentInputConnection?.commitText(",", 1)
        }
        v.findViewById<TextView>(R.id.key_period).setOnClickListener {
            tapFeedback(it); currentInputConnection?.commitText(".", 1)
        }
        v.findViewById<TextView>(R.id.key_punct).setOnClickListener {
            tapFeedback(it); currentInputConnection?.commitText("?!", 1)
        }
        v.findViewById<TextView>(R.id.key_ellipsis).setOnClickListener {
            tapFeedback(it); currentInputConnection?.commitText("...", 1)
        }

        // Shift (double-tap for Caps Lock)
        v.findViewById<ImageButton>(R.id.key_shift).setOnClickListener {
            tapFeedback(it)
            if (keyMode != KeyMode.ALPHA) {
                keyMode = KeyMode.ALPHA
                shiftState = ShiftState.SHIFTED
            } else {
                val now = System.currentTimeMillis()
                shiftState = when {
                    shiftState == ShiftState.CAPS_LOCK -> ShiftState.OFF
                    now - lastShiftTapTime < 350L -> ShiftState.CAPS_LOCK
                    shiftState == ShiftState.SHIFTED -> ShiftState.OFF
                    else -> ShiftState.SHIFTED
                }
                lastShiftTapTime = now
            }
            applyKeyLabels()
            updateShiftVisual()
        }

        // Row 4: Emoji, Globe, Space, Mic Ring, Hide KB
        v.findViewById<ImageButton>(R.id.key_emoji).setOnClickListener {
            tapFeedback(it)
            togglePopup(PopupMode.EMOJI)
        }
        v.findViewById<ImageButton>(R.id.key_globe).setOnClickListener {
            tapFeedback(it)
            val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                if (!switchToNextInputMethod(false)) {
                    imm.showInputMethodPicker()
                }
            } else {
                imm.showInputMethodPicker()
            }
        }
        v.findViewById<TextView>(R.id.key_space).setOnClickListener {
            tapFeedback(it)
            currentInputConnection?.commitText(" ", 1)
            updateSuggestions()
        }
        v.findViewById<ImageButton>(R.id.key_mic).setOnClickListener {
            tapFeedback(it)
            toggleVoiceTyping(false)
        }
        v.findViewById<ImageButton>(R.id.key_hide).setOnClickListener {
            tapFeedback(it)
            requestHideSelf(0)
        }
    }

    private fun bindPopupControls(v: View) {
        v.findViewById<View>(R.id.btn_panel_close).setOnClickListener {
            tapFeedback(it)
            closePopup()
        }
        v.findViewById<View>(R.id.btn_panel_clear).setOnClickListener {
            tapFeedback(it)
            db.clearAllClips()
            populateClipboardPanel()
        }
        v.findViewById<View>(R.id.btn_status_close).setOnClickListener {
            v.findViewById<View>(R.id.status_strip).visibility = View.GONE
        }
    }

    private fun applyKeyLabels() {
        val v = rootView ?: return
        val source = when (keyMode) {
            KeyMode.ALPHA -> alphaChars
            KeyMode.NUMBERS -> numberChars
            KeyMode.SYMBOLS -> symbolChars
        }
        for (i in letterKeys.indices) {
            val tv = letterKeys[i]
            val raw = if (i < source.size) source[i] else ""
            if (raw.isEmpty()) {
                tv.visibility = View.INVISIBLE
            } else {
                tv.visibility = View.VISIBLE
                tv.text = if (keyMode == KeyMode.ALPHA && shiftState != ShiftState.OFF) {
                    raw.uppercase()
                } else {
                    raw
                }
            }
        }
        v.findViewById<TextView>(R.id.key_123).text = if (keyMode == KeyMode.NUMBERS) "ABC" else "123"
        v.findViewById<TextView>(R.id.key_sym).text = if (keyMode == KeyMode.SYMBOLS) "ABC" else "#!?"
    }

    private fun updateSuggestions() {
        val v = rootView ?: return
        val bar = v.findViewById<View>(R.id.suggestion_bar) ?: return
        val before = currentInputConnection?.getTextBeforeCursor(48, 0)?.toString().orEmpty()
        val prefix = before.takeLastWhile { it.isLetter() }
        val ids = listOf(R.id.suggestion_one, R.id.suggestion_two, R.id.suggestion_three)
        if (prefix.length < 2) {
            bar.visibility = View.GONE
            return
        }
        val words = listOf("the", "this", "that", "there", "then", "thanks", "think", "typing", "today", "tomorrow", "please", "project", "keyboard", "phone", "application", "Android", "Google", "GitHub", "voice", "है", "हैं", "हूँ", "हो", "कर", "करना", "मुझे", "आप", "और", "लेकिन", "कैसे", "काम", "अभी", "मेरा", "मेरे", "कीबोर्ड", "टेक्स्ट", "लिंक", "इमेज")
        val matches = words.filter { it.startsWith(prefix, ignoreCase = true) && !it.equals(prefix, true) }.take(3)
        if (matches.isEmpty()) {
            bar.visibility = View.GONE
            return
        }
        bar.visibility = View.VISIBLE
        ids.forEachIndexed { index, id ->
            val button = v.findViewById<TextView>(id)
            val word = matches.getOrNull(index)
            button.text = word ?: ""
            button.visibility = if (word == null) View.INVISIBLE else View.VISIBLE
            button.setOnClickListener {
                val ic = currentInputConnection ?: return@setOnClickListener
                ic.deleteSurroundingText(prefix.length, 0)
                ic.commitText("$word ", 1)
                bar.visibility = View.GONE
            }
        }
    }

    private fun updateShiftVisual() {
        val v = rootView ?: return
        val shiftBtn = v.findViewById<ImageButton>(R.id.key_shift)
        when (shiftState) {
            ShiftState.OFF -> {
                shiftBtn.alpha = 0.72f
                shiftBtn.setColorFilter(Color.parseColor("#D8F5E3"))
            }
            ShiftState.SHIFTED -> {
                shiftBtn.alpha = 1.0f
                shiftBtn.setColorFilter(Color.WHITE)
            }
            ShiftState.CAPS_LOCK -> {
                shiftBtn.alpha = 1.0f
                shiftBtn.setColorFilter(Color.parseColor("#FFE629"))
            }
        }
    }

    private fun deleteOneChar() {
        val ic = currentInputConnection ?: return
        val selected = ic.getSelectedText(0)
        if (!selected.isNullOrEmpty()) {
            ic.commitText("", 1)
        } else {
            ic.deleteSurroundingText(1, 0)
        }
    }

    private fun startBackspaceRepeat() {
        stopBackspaceRepeat()
        val r = object : Runnable {
            override fun run() {
                deleteOneChar()
                mainHandler.postDelayed(this, 60L)
            }
        }
        backspaceRepeatRunnable = r
        mainHandler.postDelayed(r, 400L)
    }

    private fun stopBackspaceRepeat() {
        backspaceRepeatRunnable?.let { mainHandler.removeCallbacks(it) }
        backspaceRepeatRunnable = null
    }

    private fun handleEnterKey() {
        val ic = currentInputConnection ?: return
        val info = currentInputEditorInfo
        val action = info?.imeOptions?.and(EditorInfo.IME_MASK_ACTION) ?: EditorInfo.IME_ACTION_UNSPECIFIED
        val noEnterAction = (info?.imeOptions ?: 0) and EditorInfo.IME_FLAG_NO_ENTER_ACTION != 0

        if (!noEnterAction && action in listOf(
                EditorInfo.IME_ACTION_GO,
                EditorInfo.IME_ACTION_SEARCH,
                EditorInfo.IME_ACTION_SEND,
                EditorInfo.IME_ACTION_NEXT,
                EditorInfo.IME_ACTION_DONE
            )
        ) {
            ic.performEditorAction(action)
        } else {
            ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER))
            ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ENTER))
        }
    }

    private fun sendCtrlKey(keyCode: Int) {
        val ic = currentInputConnection ?: return
        val meta = KeyEvent.META_CTRL_ON or KeyEvent.META_CTRL_LEFT_ON
        val now = System.currentTimeMillis()
        ic.sendKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0, meta))
        ic.sendKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0, meta))
    }

    private fun togglePopup(mode: PopupMode) {
        if (popupMode == mode) {
            closePopup()
            return
        }
        val v = rootView ?: return
        popupMode = mode
        v.findViewById<View>(R.id.panel_popup).visibility = View.VISIBLE
        v.findViewById<View>(R.id.zone_qwerty).visibility = View.GONE
        val title = v.findViewById<TextView>(R.id.tv_panel_title)
        val clearBtn = v.findViewById<View>(R.id.btn_panel_clear)

        if (mode == PopupMode.EMOJI) {
            title.text = "Emoji (Offline)"
            clearBtn.visibility = View.GONE
            populateEmojiPanel()
        } else {
            title.text = "Clipboard History (Offline)"
            clearBtn.visibility = View.VISIBLE
            populateClipboardPanel()
        }
    }

    private fun closePopup() {
        val v = rootView ?: return
        popupMode = PopupMode.NONE
        v.findViewById<View>(R.id.panel_popup).visibility = View.GONE
        v.findViewById<View>(R.id.zone_qwerty).visibility = View.VISIBLE
    }

    private fun populateEmojiPanel() {
        val container = rootView?.findViewById<LinearLayout>(R.id.panel_content) ?: return
        container.removeAllViews()
        val perRow = 8
        for (rowStart in emojiList.indices step perRow) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, dp(42)
                )
            }
            for (i in rowStart until minOf(rowStart + perRow, emojiList.size)) {
                val em = emojiList[i]
                val cell = TextView(this).apply {
                    text = em
                    textSize = 23f
                    gravity = Gravity.CENTER
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
                    setOnClickListener {
                        tapFeedback(it)
                        currentInputConnection?.commitText(em, 1)
                    }
                }
                row.addView(cell)
            }
            container.addView(row)
        }
    }

    private fun populateClipboardPanel() {
        val container = rootView?.findViewById<LinearLayout>(R.id.panel_content) ?: return
        container.removeAllViews()
        captureCurrentClip()
        val clips = db.listClips()
        if (clips.isEmpty()) {
            container.addView(TextView(this).apply {
                text = "अभी Clipboard खाली है। कुछ Copy करने पर यहाँ दिखेगा।"
                setTextColor(Color.parseColor("#B8D4C5"))
                textSize = 12.5f
                gravity = Gravity.CENTER
                setPadding(dp(12), dp(26), dp(12), dp(26))
            })
            return
        }
        for (clip in clips) {
            val tv = TextView(this).apply {
                text = clip
                setTextColor(Color.WHITE)
                textSize = 13f
                maxLines = 2
                setBackgroundResource(R.drawable.bg_topbar_slot)
                setPadding(dp(10), dp(8), dp(10), dp(8))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(4) }
                setOnClickListener {
                    tapFeedback(it)
                    currentInputConnection?.commitText(clip, 1)
                    closePopup()
                }
            }
            container.addView(tv)
        }
    }

    private fun captureCurrentClip() {
        try {
            val clip: ClipData? = clipboardManager.primaryClip
            if (clip != null && clip.itemCount > 0) {
                val txt = clip.getItemAt(0).coerceToText(this)?.toString()
                if (!txt.isNullOrBlank()) {
                    db.putClip(txt)
                }
            }
        } catch (_: Exception) { }
    }

    private fun toggleVoiceTyping(continuous: Boolean) {
        continuousVoiceMode = continuous
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M &&
            checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED
        ) {
            showStatus("पहले Settings/App में Mic Permission चालू करें", 3500)
            Toast.makeText(this, "Mic Permission दें (Ranbir Keyboard App खोलें)", Toast.LENGTH_LONG).show()
            return
        }

        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            showStatus("इस फोन में Voice Service उपलब्ध नहीं है", 3000)
            return
        }

        if (isListening) {
            stopVoiceListening()
            return
        }

        try {
            if (speechRecognizer == null) {
                speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this).apply {
                    setRecognitionListener(object : RecognitionListener {
                        override fun onReadyForSpeech(params: Bundle?) {
                            isListening = true
                            showStatus("बोलिए... (Listening)", 0)
                            setMicActiveVisual(true)
                        }
                        override fun onBeginningOfSpeech() {}
                        override fun onRmsChanged(rmsdB: Float) {}
                        override fun onBufferReceived(buffer: ByteArray?) {}
                        override fun onEndOfSpeech() {
                            isListening = false
                            setMicActiveVisual(false)
                        }
                        override fun onError(error: Int) {
                            isListening = false
                            setMicActiveVisual(false)
                            showStatus("Voice रुक गया (कोड: $error)", 2500)
                        }
                        override fun onResults(results: Bundle?) {
                            isListening = false
                            setMicActiveVisual(false)
                            val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            val best = matches?.firstOrNull()
                            if (!best.isNullOrBlank()) {
                                currentInputConnection?.commitText("$best ", 1)
                                updateSuggestions()
                                showStatus(if (continuousVoiceMode) "लिखा गया — बोलते रहें" else "लिखा गया: $best", if (continuousVoiceMode) 0 else 2000)
                            } else if (!continuousVoiceMode) {
                                showStatus("आवाज़ समझ नहीं आई", 2000)
                            }
                            if (continuousVoiceMode) {
                                mainHandler.postDelayed({
                                    try {
                                        val nextIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                                            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                                            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                                        }
                                        speechRecognizer?.startListening(nextIntent)
                                    } catch (_: Exception) {
                                        continuousVoiceMode = false
                                        showStatus("लगातार Voice Typing रुक गया", 2000)
                                    }
                                }, 300L)
                            }
                        }
                        override fun onPartialResults(partialResults: Bundle?) {}
                        override fun onEvent(eventType: Int, params: Bundle?) {}
                    })
                }
            }

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }
            speechRecognizer?.startListening(intent)
        } catch (_: Exception) {
            isListening = false
            setMicActiveVisual(false)
            showStatus("Voice शुरू नहीं हो सका", 2500)
        }
    }

    private fun stopVoiceListening() {
        continuousVoiceMode = false
        try {
            speechRecognizer?.stopListening()
        } catch (_: Exception) { }
        isListening = false
        setMicActiveVisual(false)
        rootView?.findViewById<View>(R.id.status_strip)?.visibility = View.GONE
    }

    private fun setMicActiveVisual(active: Boolean) {
        val mic = rootView?.findViewById<ImageButton>(R.id.key_mic) ?: return
        if (active) {
            mic.setColorFilter(Color.parseColor("#FF453A"))
        } else {
            mic.clearColorFilter()
        }
    }

    private fun showStatus(msg: String, autoHideMs: Long) {
        val v = rootView ?: return
        val strip = v.findViewById<View>(R.id.status_strip)
        val tv = v.findViewById<TextView>(R.id.tv_status_msg)
        tv.text = msg
        strip.visibility = View.VISIBLE
        statusHideRunnable?.let { mainHandler.removeCallbacks(it) }
        if (autoHideMs > 0L) {
            val r = Runnable { strip.visibility = View.GONE }
            statusHideRunnable = r
            mainHandler.postDelayed(r, autoHideMs)
        }
    }

    private fun tapFeedback(view: View) {
        if (Prefs.isHapticEnabled(this)) {
            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            try {
                @Suppress("DEPRECATION")
                val vib = getSystemService(VIBRATOR_SERVICE) as? Vibrator
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vib?.vibrate(VibrationEffect.createOneShot(18, VibrationEffect.DEFAULT_AMPLITUDE))
                } else {
                    @Suppress("DEPRECATION")
                    vib?.vibrate(18)
                }
            } catch (_: Exception) { }
        }
        if (Prefs.isSoundEnabled(this)) {
            try {
                val am = getSystemService(AUDIO_SERVICE) as? AudioManager
                am?.playSoundEffect(AudioManager.FX_KEY_CLICK, 0.5f)
            } catch (_: Exception) { }
        }
    }

    private fun dp(value: Int): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP, value.toFloat(), resources.displayMetrics
    ).toInt()

    override fun onDestroy() {
        stopBackspaceRepeat()
        statusHideRunnable?.let { mainHandler.removeCallbacks(it) }
        try { clipboardManager.removePrimaryClipChangedListener(clipListener) } catch (_: Exception) { }
        try { speechRecognizer?.destroy() } catch (_: Exception) { }
        try { db.close() } catch (_: Exception) { }
        super.onDestroy()
    }
}
