package fr.colombain.matv

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.SpannableString
import android.text.style.ForegroundColorSpan
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.concurrent.thread

// Accueil général : TV · Films · Séries (+ Rechercher, Réglages) — comme les grands lecteurs IPTV
class HubActivity : Activity() {

    private val ui = Handler(Looper.getMainLooper())
    private lateinit var tvCount: TextView
    private lateinit var filmCount: TextView
    private lateinit var seriesCount: TextView
    private lateinit var clock: TextView
    private lateinit var splash: View
    private var shownAt = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val d = { v: Float -> Ui.dp(this, v) }

        fun brand(size: Float) = Ui.text(this, "", size).apply {
            text = SpannableString("FRED TV").apply { setSpan(ForegroundColorSpan(Ui.ACCENT), 5, 7, 0) }
            typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
            letterSpacing = 0.06f
        }

        clock = Ui.text(this, "", 22f)
        val top = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(brand(34f), LinearLayout.LayoutParams(0, -2, 1f))
            addView(clock)
        }

        val tv = tile("TV en direct", "Chaînes, guide, favoris").also { tvCount = it.second }
        val films = tile("Films", "Affiches, reprise").also { filmCount = it.second }
        val series = tile("Séries", "Saisons et épisodes").also { seriesCount = it.second }
        tv.first.setOnClickListener { startActivity(Intent(this, MainActivity::class.java)) }
        films.first.setOnClickListener {
            if (Session.movies.isEmpty()) toast("Aucun film dans ta source.") else startActivity(Intent(this, FilmsActivity::class.java))
        }
        series.first.setOnClickListener {
            if (Session.series.isEmpty()) toast("Aucune série dans ta source.") else startActivity(Intent(this, SeriesActivity::class.java))
        }
        val tiles = LinearLayout(this).apply {
            for ((i, t) in listOf(tv, films, series).withIndex()) {
                addView(t.first, LinearLayout.LayoutParams(0, d(220f), 1f).apply { if (i > 0) marginStart = d(24f) })
            }
        }

        val search = Ui.button(this, "Rechercher") { startActivity(Intent(this, SearchActivity::class.java)) }
        val settings = Ui.button(this, "Réglages") { startActivityForResult(Intent(this, SettingsActivity::class.java), 1) }
        val actions = LinearLayout(this).apply {
            addView(search)
            addView(settings, LinearLayout.LayoutParams(-2, -2).apply { marginStart = d(12f) })
        }

        val home = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Ui.BG)
            setPadding(d(64f), d(40f), d(64f), d(40f))
            addView(top)
            addView(View(context), LinearLayout.LayoutParams(-1, 0, 1f))
            addView(tiles)
            addView(actions, LinearLayout.LayoutParams(-2, -2).apply { topMargin = d(28f) })
            addView(View(context), LinearLayout.LayoutParams(-1, 0, 1f))
        }

        // Écran de lancement « FRED TV »
        splash = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Ui.BG)
            isClickable = true
            addView(brand(84f))
            addView(View(context).apply { background = Ui.rounded(Ui.ACCENT, d(2f).toFloat()) },
                LinearLayout.LayoutParams(d(120f), d(4f)).apply { topMargin = d(18f) })
            visibility = if (savedInstanceState == null) View.VISIBLE else View.GONE
        }
        shownAt = System.currentTimeMillis()
        setContentView(FrameLayout(this).apply {
            setBackgroundColor(Ui.BG)
            addView(home, FrameLayout.LayoutParams(-1, -1))
            addView(splash, FrameLayout.LayoutParams(-1, -1))
        })
        tv.first.requestFocus()
        tick()
        load()
    }

    // Charge la source et la répartit entre TV, films et séries
    private fun load() {
        thread {
            Session.reload(this)
            val live = Session.all.size
            val movies = Session.movies
            val showCount = Session.series.map { Vod.showName(it) }.distinct().size
            runOnUiThread {
                tvCount.text = "$live chaîne(s)"
                filmCount.text = "${movies.size} film(s)"
                seriesCount.text = "$showCount série(s)"
                hideSplash()
            }
        }
    }

    private fun hideSplash() {
        if (splash.visibility != View.VISIBLE) return
        val wait = (1200 - (System.currentTimeMillis() - shownAt)).coerceAtLeast(0)
        ui.postDelayed({ splash.animate().alpha(0f).setDuration(350).withEndAction { splash.visibility = View.GONE }.start() }, wait)
    }

    override fun onRestart() {
        super.onRestart()
        load()   // la source ou les filtres ont pu changer
    }

    private fun tick() {
        clock.text = SimpleDateFormat("HH:mm", Locale.FRANCE).format(Date())
        ui.postDelayed({ tick() }, 20_000)
    }

    private fun toast(s: String) = android.widget.Toast.makeText(this, s, android.widget.Toast.LENGTH_SHORT).show()

    /** Grande tuile : titre, description, compteur ; cadre bleu quand elle a le focus. */
    private fun tile(title: String, desc: String): Pair<LinearLayout, TextView> {
        val d = { v: Float -> Ui.dp(this, v) }
        val count = Ui.text(this, "…", 16f, Ui.ACCENT)
        val bg = GradientDrawable().apply { setColor(Ui.SURFACE); cornerRadius = d(20f).toFloat() }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.BOTTOM
            background = bg
            setPadding(d(28f), d(24f), d(28f), d(24f))
            isFocusable = true
            isClickable = true
            addView(Ui.text(context, title, 30f).apply { typeface = Typeface.DEFAULT_BOLD })
            addView(Ui.text(context, desc, 15f, Ui.MUTED), LinearLayout.LayoutParams(-2, -2).apply { topMargin = d(6f) })
            addView(count, LinearLayout.LayoutParams(-2, -2).apply { topMargin = d(14f) })
            onFocusChangeListener = View.OnFocusChangeListener { v, has ->
                bg.setColor(if (has) Color.parseColor("#1C2230") else Ui.SURFACE)
                bg.setStroke(if (has) d(3f) else 0, Ui.ACCENT)
                v.animate().scaleX(if (has) 1.04f else 1f).scaleY(if (has) 1.04f else 1f).setDuration(120).start()
            }
        }
        return box to count
    }
}
