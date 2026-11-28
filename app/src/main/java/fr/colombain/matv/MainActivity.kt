package fr.colombain.matv

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView

// Module 1 : écran de test du lecteur (sera remplacé par l'accueil au module 3)
class MainActivity : Activity() {

    private val prefs by lazy { getSharedPreferences("matv", MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val dp = resources.displayMetrics.density

        val title = TextView(this).apply {
            text = "Ma TV — test du lecteur"
            textSize = 30f
            setTextColor(TEXT)
        }
        val version = TextView(this).apply {
            text = "Version ${packageManager.getPackageInfo(packageName, 0).versionName}"
            textSize = 16f
            setTextColor(MUTED)
            setPadding(0, (6 * dp).toInt(), 0, (28 * dp).toInt())
        }

        val testBtn = button("▶  Vidéo de test (internet)", ACCENT, BG) {
            play(TEST_STREAM)
        }

        val label = TextView(this).apply {
            text = "Ou colle le lien d'une de tes chaînes :"
            textSize = 16f
            setTextColor(MUTED)
            setPadding(0, (28 * dp).toInt(), 0, (8 * dp).toInt())
        }
        val field = EditText(this).apply {
            setText(prefs.getString("last_url", ""))
            hint = "http://…"
            setHintTextColor(Color.parseColor("#4B5466"))
            setTextColor(TEXT)
            textSize = 17f
            setSingleLine()
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
            background = rounded(SURFACE, 12 * dp)
            setPadding((18 * dp).toInt(), (14 * dp).toInt(), (18 * dp).toInt(), (14 * dp).toInt())
        }
        val linkBtn = button("▶  Lire ce lien", SURFACE2, TEXT) {
            val url = field.text.toString().trim()
            if (url.isNotEmpty()) {
                prefs.edit().putString("last_url", url).apply()
                play(url)
            }
        }

        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(title); addView(version); addView(testBtn)
            addView(label); addView(field)
            addView(linkBtn, LinearLayout.LayoutParams(-1, -2).apply { topMargin = (14 * dp).toInt() })
        }
        setContentView(LinearLayout(this).apply {
            gravity = Gravity.CENTER
            setBackgroundColor(BG)
            addView(column, LinearLayout.LayoutParams((620 * dp).toInt(), -2))
        })
        testBtn.requestFocus()
    }

    private fun play(url: String) {
        startActivity(Intent(this, PlayerActivity::class.java).putExtra("url", url))
    }

    private fun button(text: String, bg: Int, fg: Int, onClick: () -> Unit): Button {
        val dp = resources.displayMetrics.density
        return Button(this).apply {
            this.text = text
            isAllCaps = false
            textSize = 18f
            setTextColor(fg)
            gravity = Gravity.CENTER
            minHeight = (56 * dp).toInt()
            background = rounded(bg, 12 * dp)
            stateListAnimator = null
            setOnClickListener { onClick() }
            // Contour bleu quand le bouton a le focus télécommande
            onFocusChangeListener = View.OnFocusChangeListener { v, has ->
                (v.background as GradientDrawable).setStroke(if (has) (3 * dp).toInt() else 0, Color.WHITE)
            }
        }
    }

    private fun rounded(color: Int, radius: Float) = GradientDrawable().apply {
        setColor(color); cornerRadius = radius
    }

    companion object {
        // Flux de test public (Big Buck Bunny, fourni par Mux pour les développeurs)
        const val TEST_STREAM = "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8"
        val BG = Color.parseColor("#0E1116")
        val SURFACE = Color.parseColor("#171B22")
        val SURFACE2 = Color.parseColor("#232935")
        val TEXT = Color.parseColor("#F2F4F8")
        val MUTED = Color.parseColor("#8A93A3")
        val ACCENT = Color.parseColor("#5B8CFF")
    }
}
