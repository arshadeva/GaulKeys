package com.oscarmandala.gaulkeys

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    private lateinit var prefs: Prefs
    private lateinit var content: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        val pad = (20 * resources.displayMetrics.density).toInt()
        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
        }
        setContentView(ScrollView(this).apply {
            fitsSystemWindows = true
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.parseColor("#2A1660"), Color.parseColor("#0D0820")))
            addView(content)
        })

        text("GaulKeys", 30f)
        text("Ketik Indonesia, keluar English gaul.\nby Oscar Mandala", 15f)

        button("1. Aktifkan keyboard") {
            startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
        }
        button("2. Jadikan keyboard utama") {
            (getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager)
                .showInputMethodPicker()
        }

        text("3. API key Gemini (buat gratis di aistudio.google.com/apikey)", 15f)
        val key = input("Tempel API key", prefs.apiKey, true)
        text("Model (ganti kalau model sudah tidak tersedia)", 13f)
        val model = input(Prefs.DEFAULT_MODEL, prefs.model, false)

        val vibrate = CheckBox(this).apply {
            text = "Getar saat ngetik"
            setTextColor(Color.WHITE)
            isChecked = prefs.vibrate
        }
        content.addView(vibrate)

        button("Simpan") {
            prefs.apiKey = key.text.toString()
            prefs.model = model.text.toString()
            prefs.vibrate = vibrate.isChecked
            Toast.makeText(this, "Tersimpan", Toast.LENGTH_SHORT).show()
        }

        text("Coba di sini:", 15f)
        input("aku lagi gabut banget, nongkrong yuk", "", false)

        text("Privasi: teks hanya dikirim ke Google saat kamu menekan Translate. " +
            "Di paket gratis, Google bisa memakai data itu untuk mengembangkan produknya. " +
            "Jangan translate data rahasia.", 12f)
    }

    private fun text(value: String, size: Float) {
        content.addView(TextView(this).apply {
            text = value
            textSize = size
            setTextColor(Color.WHITE)
            setPadding(0, 16, 0, 16)
        })
    }

    private fun button(value: String, onTap: () -> Unit) {
        content.addView(Button(this).apply {
            text = value
            isAllCaps = false
            setOnClickListener(View.OnClickListener { onTap() })
        })
    }

    private fun input(hintText: String, value: String, secret: Boolean) = EditText(this).apply {
        hint = hintText
        setText(value)
        setTextColor(Color.WHITE)
        setHintTextColor(Color.LTGRAY)
        inputType = InputType.TYPE_CLASS_TEXT or
            (if (secret) InputType.TYPE_TEXT_VARIATION_PASSWORD else 0)
        content.addView(this)
    }
}
