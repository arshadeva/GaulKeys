package com.oscarmandala.gaulkeys

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import java.text.BreakIterator
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.inputmethodservice.InputMethodService
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.text.TextUtils
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.graphics.Paint
import android.view.ViewGroup
import android.widget.AbsListView
import android.widget.BaseAdapter
import android.widget.GridView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import java.util.concurrent.Executors

private class Theme(val name: String, val bgTop: Int, val bgBottom: Int,
                    val key: Int, val special: Int, val accent: Int)

private fun hex(s: String) = Color.parseColor(s)

private val THEMES = listOf(
    Theme("Ungu Neon", hex("#1B1035"), hex("#0D0820"), hex("#2E2156"), hex("#221842"), hex("#8B5CF6")),
    Theme("Ocean", hex("#06283D"), hex("#03131F"), hex("#0F4060"), hex("#0A2D45"), hex("#0EA5E9")),
    Theme("Sunset", hex("#3D1420"), hex("#1C0810"), hex("#5C2233"), hex("#451826"), hex("#F4511E")),
    Theme("Hitam", hex("#000000"), hex("#000000"), hex("#1F1F1F"), hex("#121212"), hex("#16A34A"))
)

class GaulKeyboardService : InputMethodService() {

    private lateinit var prefs: Prefs
    private val main = Handler(Looper.getMainLooper())
    private val worker = Executors.newSingleThreadExecutor()

    private var shift = false
    private var capsLock = false
    private var lastShiftTap = 0L
    private var page = 0 // 0 huruf, 1 angka, 2 simbol, 3 emoji
    private var requestId = 0

    private var source = ""
    private var fromSelection = false
    private var result = ""
    private var applied = ""

    private lateinit var keys: LinearLayout
    private lateinit var preview: TextView
    private lateinit var action: LinearLayout
    private lateinit var actionIcon: ImageView
    private lateinit var actionText: TextView
    private var emojiTab = -1 // -1 = terakhir dipakai
    private val letterViews = mutableListOf<TextView>()
    private var shiftView: ImageView? = null

    private val palette get() = THEMES[prefs.theme.coerceIn(0, THEMES.size - 1)]

    override fun onCreate() {
        super.onCreate()
        prefs = Prefs(this)
    }

    override fun onDestroy() {
        main.removeCallbacksAndMessages(null)
        worker.shutdownNow()
        super.onDestroy()
    }

    // Keyboard tetap di bawah, tidak mode layar penuh saat landscape.
    override fun onEvaluateFullscreenMode() = false

    override fun onCreateInputView(): View = buildKeyboard()

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        requestId++
        val cls = (info?.inputType ?: 0) and InputType.TYPE_MASK_CLASS
        page = if (cls == InputType.TYPE_CLASS_NUMBER || cls == InputType.TYPE_CLASS_PHONE) 1 else 0
        shift = false
        capsLock = false
        setInputView(buildKeyboard()) // ambil setting terbaru
        autoCaps()
    }

    override fun onFinishInput() {
        super.onFinishInput()
        requestId++ // hasil lama tidak boleh masuk ke aplikasi lain
    }

    // ---------- tampilan ----------

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun box(color: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(9).toFloat()
    }

    private fun label(text: String, size: Float) = TextView(this).apply {
        this.text = text
        textSize = size
        setTextColor(Color.WHITE)
        gravity = Gravity.CENTER
    }

    private fun row(height: Int) = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        layoutParams = LinearLayout.LayoutParams(-1, dp(height))
    }

    private fun buildKeyboard(): View {
        val t = palette
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(t.bgTop, t.bgBottom))
            setPadding(dp(3), dp(6), dp(3), dp(4))
        }

        val options = row(36)
        options.addView(chip(R.drawable.ic_globe, if (prefs.uk) "UK" else "US", t.special) {
            prefs.uk = !prefs.uk
            refresh()
        })
        options.addView(chip(R.drawable.ic_flame, Prefs.LEVELS[prefs.level], t.special) {
            prefs.level = (prefs.level + 1) % Prefs.LEVELS.size
            refresh()
        })
        options.addView(chip(R.drawable.ic_palette, "", t.special) {
            prefs.theme = (prefs.theme + 1) % THEMES.size
            refresh()
        })
        options.addView(chip(R.drawable.ic_gear, "", t.special) {
            startActivity(Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        })
        root.addView(options)

        val bar = row(44)
        preview = label("", 14f).apply {
            gravity = Gravity.CENTER_VERTICAL
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
            setPadding(dp(10), 0, dp(6), 0)
        }
        bar.addView(preview, LinearLayout.LayoutParams(0, -1, 1f))
        preview.compoundDrawablePadding = dp(8)
        actionIcon = ImageView(this)
        actionText = label("", 14f).apply {
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(6), 0, 0, 0)
        }
        action = LinearLayout(this).apply {
            gravity = Gravity.CENTER
            background = InsetDrawable(box(t.accent), dp(3))
            setPadding(dp(16), 0, dp(16), 0)
            addView(actionIcon)
            addView(actionText)
            setOnClickListener { onAction() }
        }
        bar.addView(action, LinearLayout.LayoutParams(-2, -1))
        root.addView(bar)

        keys = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(keys)

        root.addView(label("GaulKeys by Oscar Mandala", 10f).apply { alpha = 0.55f })
        buildKeys()
        resetBar()
        return root
    }

    /** Ganti setting: hasil terjemahan lama dibuang. */
    private fun refresh() {
        requestId++
        setInputView(buildKeyboard())
    }

    private fun icon(res: Int) = ImageView(this).apply {
        setImageResource(res)
        scaleType = ImageView.ScaleType.CENTER
    }

    private fun chip(res: Int, text: String, color: Int, onTap: () -> Unit) =
        LinearLayout(this).apply {
            gravity = Gravity.CENTER
            background = InsetDrawable(box(color), dp(3))
            layoutParams = LinearLayout.LayoutParams(0, -1, 1f)
            addView(ImageView(context).apply { setImageResource(res) },
                LinearLayout.LayoutParams(dp(18), dp(18)))
            if (text.isNotEmpty()) addView(label(text, 13f).apply { setPadding(dp(6), 0, 0, 0) })
            setOnClickListener { onTap() }
        }

    private fun buildKeys() {
        keys.removeAllViews()
        letterViews.clear()
        shiftView = null
        if (page == 3) return buildEmoji()
        val rows = when (page) {
            0 -> listOf("qwertyuiop", "asdfghjkl", "zxcvbnm")
            1 -> listOf("1234567890", "@#\$_&-+()", "*\"':;!?")
            else -> listOf("~`|•√π÷×{}", "£€¥^°=[]%", "\\<>©®™…")
        }
        rows.forEachIndexed { i, chars ->
            val r = row(50)
            if (i == 1 && page == 0) r.addView(View(this), LinearLayout.LayoutParams(0, -1, 0.5f))
            if (i == 2) {
                if (page == 0) {
                    val v = icon(R.drawable.ic_shift)
                    shiftView = v
                    r.addView(key(v, 1.5f, true) { toggleShift() })
                } else {
                    r.addView(key(if (page == 1) "=\\<" else "?123", 1.5f, true) {
                        page = if (page == 1) 2 else 1
                        buildKeys()
                    })
                }
            }
            for (c in chars) {
                val v = key(c.toString(), 1f, false) { type(c) }
                if (page == 0) letterViews.add(v)
                r.addView(v)
            }
            if (i == 1 && page == 0) r.addView(View(this), LinearLayout.LayoutParams(0, -1, 0.5f))
            if (i == 2) r.addView(key(icon(R.drawable.ic_backspace), 1.5f, true, repeat = true) { backspace() })
            keys.addView(r)
        }

        val bottom = row(50)
        bottom.addView(key(if (page == 0) "?123" else "ABC", 1.5f, true) {
            page = if (page == 0) 1 else 0
            buildKeys()
        })
        bottom.addView(key(icon(R.drawable.ic_globe), 1f, true) { switchKeyboard() })
        bottom.addView(key(icon(R.drawable.ic_smile), 1f, true) {
            page = 3
            emojiTab = -1
            buildKeys()
        })
        bottom.addView(key(",", 1f, false) { type(',') })
        bottom.addView(key("spasi", 3f, false) { type(' ') })
        bottom.addView(key(".", 1f, false) { type('.') })
        bottom.addView(key(icon(R.drawable.ic_enter), 1.5f, true) { enter() })
        keys.addView(bottom)
        updateShift()
    }

    private fun key(text: String, weight: Float, special: Boolean,
                    repeat: Boolean = false, onPress: () -> Unit): TextView {
        val v = label(text, if (text.length > 1) 14f else 21f)
        key(v, weight, special, repeat, onPress)
        return v
    }

    /** Area sentuh penuh (tanpa celah), kotaknya saja yang diberi jarak. */
    private fun <T : View> key(v: T, weight: Float, special: Boolean,
                               repeat: Boolean = false, onPress: () -> Unit): T {
        val t = palette
        v.layoutParams = LinearLayout.LayoutParams(0, -1, weight)
        val normal = InsetDrawable(box(if (special) t.special else t.key), dp(2), dp(4), dp(2), dp(4))
        val pressed = InsetDrawable(box(t.accent), dp(2), dp(4), dp(2), dp(4))
        v.background = normal
        val repeater = object : Runnable {
            override fun run() {
                onPress()
                main.postDelayed(this, 55)
            }
        }
        v.setOnTouchListener { view, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    view.background = pressed
                    if (prefs.vibrate) view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    onPress()
                    if (repeat) main.postDelayed(repeater, 400)
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    view.background = normal
                    main.removeCallbacks(repeater)
                }
            }
            true
        }
        return v
    }

    // ---------- emoji ----------

    private fun buildEmoji() {
        val paint = Paint()
        val recent = prefs.recentEmoji
        if (emojiTab == -1 && recent.isEmpty()) emojiTab = 0
        // emoji yang tidak didukung HP disembunyikan (tidak jadi kotak kosong)
        val list = if (emojiTab == -1) recent
                   else Emojis.categories[emojiTab].second.filter { paint.hasGlyph(it) }

        val grid = GridView(this).apply {
            numColumns = 8
            adapter = object : BaseAdapter() {
                override fun getCount() = list.size
                override fun getItem(position: Int) = list[position]
                override fun getItemId(position: Int) = position.toLong()
                override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
                    val v = convertView as? TextView ?: label("", 27f).apply {
                        layoutParams = AbsListView.LayoutParams(-1, dp(44))
                    }
                    v.text = list[position]
                    return v
                }
            }
            setOnItemClickListener { _, _, position, _ -> typeEmoji(list[position]) }
        }
        keys.addView(grid, LinearLayout.LayoutParams(-1, dp(156)))

        val bar = row(44)
        bar.addView(key("ABC", 1.6f, true) {
            page = 0
            buildKeys()
            autoCaps()
        })
        val tabs = listOf(-1 to R.drawable.ic_clock) +
            Emojis.categories.mapIndexed { i, c -> i to c.first }
        for ((index, res) in tabs) {
            val tab = icon(res).apply {
                alpha = if (index == emojiTab) 1f else 0.45f
                layoutParams = LinearLayout.LayoutParams(0, -1, 1f)
                setOnClickListener {
                    emojiTab = index
                    buildKeys()
                }
            }
            bar.addView(tab)
        }
        bar.addView(key(icon(R.drawable.ic_backspace), 1.6f, true, repeat = true) { backspace() })
        keys.addView(bar)
    }

    private fun typeEmoji(emoji: String) {
        currentInputConnection?.commitText(emoji, 1)
        prefs.recentEmoji = (listOf(emoji) + prefs.recentEmoji.filter { it != emoji }).take(32)
        textChanged()
    }

    // ---------- mengetik ----------

    private fun type(c: Char) {
        val out = if (page == 0 && c.isLetter() && (shift || capsLock)) c.uppercaseChar() else c
        currentInputConnection?.commitText(out.toString(), 1)
        textChanged()
        shift = false
        autoCaps()
    }

    private fun backspace() {
        val ic = currentInputConnection ?: return
        if (!ic.getSelectedText(0).isNullOrEmpty()) {
            ic.commitText("", 1)
        } else {
            // hapus satu karakter utuh supaya emoji tidak terpotong
            val before = ic.getTextBeforeCursor(32, 0)?.toString().orEmpty()
            val it = BreakIterator.getCharacterInstance()
            it.setText(before)
            val end = it.last()
            val start = it.previous()
            ic.deleteSurroundingText(if (start == BreakIterator.DONE) 1 else end - start, 0)
        }
        textChanged()
        autoCaps()
    }

    private fun enter() {
        val options = currentInputEditorInfo?.imeOptions ?: 0
        val act = options and EditorInfo.IME_MASK_ACTION
        if ((options and EditorInfo.IME_FLAG_NO_ENTER_ACTION) == 0 &&
            act != EditorInfo.IME_ACTION_NONE && act != EditorInfo.IME_ACTION_UNSPECIFIED) {
            currentInputConnection?.performEditorAction(act)
        } else {
            sendDownUpKeyEvents(android.view.KeyEvent.KEYCODE_ENTER)
        }
        textChanged()
    }

    private fun toggleShift() {
        val now = System.currentTimeMillis()
        if (capsLock) {
            capsLock = false
            shift = false
        } else if (shift && now - lastShiftTap < 350) {
            capsLock = true
        } else {
            shift = !shift
        }
        lastShiftTap = now
        updateShift()
    }

    private fun autoCaps() {
        val type = currentInputEditorInfo?.inputType ?: 0
        if (!capsLock && page == 0 && type != InputType.TYPE_NULL) {
            shift = (currentInputConnection?.getCursorCapsMode(type) ?: 0) != 0
        }
        updateShift()
    }

    private fun updateShift() {
        val upper = shift || capsLock
        letterViews.forEach {
            val s = it.text.toString()
            it.text = if (upper) s.uppercase() else s.lowercase()
        }
        shiftView?.setImageResource(
            if (capsLock) R.drawable.ic_shift_lock
            else if (shift) R.drawable.ic_shift_on else R.drawable.ic_shift)
    }

    private fun switchKeyboard() {
        (getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager).showInputMethodPicker()
    }

    // ---------- translate ----------

    private fun setAction(res: Int, text: String) {
        actionIcon.setImageResource(res)
        actionText.text = text
    }

    private fun resetBar(message: String = "Ketik bahasa Indonesia, lalu tekan Translate", res: Int = 0) {
        preview.setCompoundDrawablesRelativeWithIntrinsicBounds(res, 0, 0, 0)
        result = ""
        applied = ""
        preview.text = message
        preview.setOnClickListener(null)
        setAction(R.drawable.ic_bolt, "Translate")
        action.isEnabled = true
    }

    private fun textChanged() {
        if (result.isNotEmpty() || applied.isNotEmpty() || !action.isEnabled) {
            requestId++
            resetBar()
        }
    }

    private fun isPassword(): Boolean {
        val type = currentInputEditorInfo?.inputType ?: return false
        val cls = type and InputType.TYPE_MASK_CLASS
        val v = type and InputType.TYPE_MASK_VARIATION
        return (cls == InputType.TYPE_CLASS_TEXT && (
                v == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
                v == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD ||
                v == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD)) ||
            (cls == InputType.TYPE_CLASS_NUMBER && v == InputType.TYPE_NUMBER_VARIATION_PASSWORD)
    }

    private fun onAction() {
        when {
            applied.isNotEmpty() -> undo()
            result.isNotEmpty() -> applyResult()
            else -> startTranslate()
        }
    }

    private fun startTranslate() {
        val ic = currentInputConnection ?: return
        if (isPassword()) return resetBar("Translate mati di kolom password", R.drawable.ic_lock)
        if (prefs.apiKey.isEmpty()) return resetBar("Isi API key dulu lewat menu setting", R.drawable.ic_gear)

        val selected = ic.getSelectedText(0)?.toString().orEmpty()
        fromSelection = selected.isNotBlank()
        source = if (fromSelection) selected
                 else ic.getTextBeforeCursor(2000, 0)?.toString().orEmpty()
        if (source.isBlank()) return resetBar("Belum ada teks buat di-translate")

        val id = ++requestId
        val text = source
        val key = prefs.apiKey
        val model = prefs.model
        val uk = prefs.uk
        val level = prefs.level
        preview.setCompoundDrawablesRelativeWithIntrinsicBounds(0, 0, 0, 0)
        preview.text = "Lagi di-translate..."
        setAction(R.drawable.ic_wait, "Tunggu")
        action.isEnabled = false

        worker.execute {
            val outcome = runCatching { Translator.translate(text.trim(), key, model, uk, level) }
            main.post {
                if (id != requestId) return@post
                outcome.onSuccess { out ->
                    result = out
                    preview.text = out
                    preview.setOnClickListener { applyResult() }
                    setAction(R.drawable.ic_check, "Pakai")
                    action.isEnabled = true
                }.onFailure { e ->
                    val msg = if (e is java.net.UnknownHostException) "Tidak ada internet"
                              else e.message ?: "Gagal"
                    resetBar(msg, R.drawable.ic_warn)
                }
            }
        }
    }

    private fun applyResult() {
        val ic = currentInputConnection ?: return
        if (result.isEmpty()) return
        if (fromSelection) {
            if (ic.getSelectedText(0)?.toString() != source) return resetBar("Teks berubah, translate lagi")
        } else {
            val now = ic.getTextBeforeCursor(source.length, 0)?.toString()
            if (!ic.getSelectedText(0).isNullOrEmpty() || now != source) {
                return resetBar("Teks berubah, translate lagi")
            }
        }
        ic.beginBatchEdit()
        if (!fromSelection) ic.deleteSurroundingText(source.length, 0)
        ic.commitText(result, 1)
        ic.endBatchEdit()
        applied = result
        result = ""
        preview.setOnClickListener(null)
        setAction(R.drawable.ic_undo, "Undo")
    }

    private fun undo() {
        val ic = currentInputConnection ?: return
        if (ic.getTextBeforeCursor(applied.length, 0)?.toString() != applied) return resetBar()
        ic.beginBatchEdit()
        ic.deleteSurroundingText(applied.length, 0)
        ic.commitText(source, 1)
        ic.endBatchEdit()
        resetBar()
    }
}
