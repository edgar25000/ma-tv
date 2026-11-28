package fr.colombain.matv

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.BaseAdapter
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.concurrent.thread

// Module 3 : écran d'accueil (catégories · liste des chaînes · aperçu en direct)
class MainActivity : Activity() {

    private var all: List<Channel> = emptyList()
    private var shown: List<Channel> = emptyList()
    private var shownNums: IntArray = IntArray(0)
    private var groups: List<String> = listOf(SEARCH, SETTINGS, ALL, FAVS)
    private val base get() = groups.indexOf(ALL).coerceAtLeast(0)   // les entrées avant « Toutes » sont des actions
    private var favs: Set<String> = emptySet()
    private var groupIndex = 0
    private var isDemo = true

    private lateinit var rail: ListView
    private lateinit var list: ListView
    private lateinit var catTitle: TextView
    private lateinit var clock: TextView
    private lateinit var previewView: PlayerView
    private lateinit var previewBox: FrameLayout
    private lateinit var prevName: TextView
    private lateinit var prevGroup: TextView
    private lateinit var prevHint: TextView
    private lateinit var prevNext: TextView
    private lateinit var progDone: View
    private lateinit var progLeft: View
    private lateinit var progBar: LinearLayout

    private var preview: ExoPlayer? = null
    private var splash: View? = null
    private var splashShownAt = 0L
    private var previewUrl: String? = null
    private val ui = Handler(Looper.getMainLooper())
    private val railAdapter = RailAdapter()
    private val listAdapter = ChannelAdapter()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val d = { v: Float -> Ui.dp(this, v) }

        // ── Colonne de gauche : catégories ─────────────────────────────
        val logo = Ui.text(this, "Ma TV", 22f).apply {
            typeface = Typeface.DEFAULT_BOLD
            setPadding(d(12f), 0, 0, d(20f))
        }
        rail = ListView(this).apply {
            adapter = railAdapter
            divider = ColorDrawable(Color.TRANSPARENT)
            dividerHeight = d(4f)
            selector = focusDrawable()
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(p: AdapterView<*>?, v: View?, pos: Int, id: Long) { selectGroup(pos) }
                override fun onNothingSelected(p: AdapterView<*>?) {}
            }
            setOnItemClickListener { _, _, pos, _ ->
                when (groups.getOrNull(pos)) {
                    SEARCH -> openSearch()
                    SETTINGS -> startActivityForResult(Intent(this@MainActivity, SettingsActivity::class.java), 2)
                    else -> { selectGroup(pos); list.requestFocus() }
                }
            }
            setOnKeyListener { _, code, e ->
                if (e.action == KeyEvent.ACTION_DOWN && code == KeyEvent.KEYCODE_DPAD_RIGHT) { list.requestFocus(); true } else false
            }
        }
        val left = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(d(20f), d(32f), d(16f), d(24f))
            addView(logo)
            addView(rail, LinearLayout.LayoutParams(-1, 0, 1f))
        }

        // ── Centre : en-tête + liste des chaînes ───────────────────────
        catTitle = Ui.text(this, ALL, 24f).apply { typeface = Typeface.DEFAULT_BOLD }
        clock = Ui.text(this, "", 20f)
        val header = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(catTitle, LinearLayout.LayoutParams(0, -2, 1f))
            addView(clock)
        }
        list = ListView(this).apply {
            adapter = listAdapter
            divider = ColorDrawable(Color.TRANSPARENT)
            dividerHeight = d(4f)
            selector = focusDrawable()
            isFastScrollEnabled = false
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(p: AdapterView<*>?, v: View?, pos: Int, id: Long) { onChannelFocused(pos) }
                override fun onNothingSelected(p: AdapterView<*>?) {}
            }
            setOnItemClickListener { _, _, pos, _ -> watch(pos) }
            setOnItemLongClickListener { _, _, pos, _ -> channelMenu(pos); true }
            setOnKeyListener { _, code, e ->
                if (e.action == KeyEvent.ACTION_DOWN && code == KeyEvent.KEYCODE_DPAD_LEFT) { rail.requestFocus(); true } else false
            }
        }
        val center = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(d(24f), d(32f), d(16f), d(16f))
            addView(header)
            addView(list, LinearLayout.LayoutParams(-1, 0, 1f).apply { topMargin = d(18f) })
            addView(Ui.text(context, "OK  Regarder      Appui long OK  Favori / Masquer      ◀  Catégories", 14f, Color.parseColor("#6B7485")),
                LinearLayout.LayoutParams(-2, -2).apply { topMargin = d(12f) })
        }

        // ── Droite : aperçu en direct ──────────────────────────────────
        previewView = PlayerView(this).apply {
            useController = false
            setShutterBackgroundColor(Color.parseColor("#1A1F28"))
            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
        }
        prevHint = Ui.text(this, "Aperçu en direct", 15f, Color.parseColor("#56607A")).apply { gravity = Gravity.CENTER }
        previewBox = FrameLayout(this).apply {
            background = Ui.rounded(Color.parseColor("#1A1F28"), d(16f).toFloat())
            clipToOutline = true
            addView(previewView)
            addView(prevHint, FrameLayout.LayoutParams(-1, -1))
        }
        val live = Ui.text(this, "EN DIRECT", 12f, Ui.BG).apply {
            typeface = Typeface.DEFAULT_BOLD
            letterSpacing = 0.08f
            background = Ui.rounded(Ui.ACCENT, d(6f).toFloat())
            setPadding(d(8f), d(3f), d(8f), d(3f))
        }
        prevGroup = Ui.text(this, "", 15f, Ui.MUTED).apply { setPadding(d(10f), 0, 0, 0) }
        val liveRow = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(live); addView(prevGroup)
        }
        prevName = Ui.text(this, "", 24f).apply { typeface = Typeface.DEFAULT_BOLD; maxLines = 2 }
        prevNext = Ui.text(this, "", 15f, Ui.MUTED)
        progDone = View(this).apply { background = Ui.rounded(Ui.ACCENT, d(2f).toFloat()) }
        progLeft = View(this)
        progBar = LinearLayout(this).apply {
            background = Ui.rounded(Ui.SURFACE2, d(2f).toFloat())
            addView(progDone, LinearLayout.LayoutParams(0, -1, 0f))
            addView(progLeft, LinearLayout.LayoutParams(0, -1, 1f))
        }
        val right = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(d(16f), d(84f), d(32f), d(24f))
            addView(previewBox, LinearLayout.LayoutParams(-1, d(10f)))
            addView(liveRow, LinearLayout.LayoutParams(-2, -2).apply { topMargin = d(18f) })
            addView(prevName, LinearLayout.LayoutParams(-1, -2).apply { topMargin = d(8f) })
            addView(progBar, LinearLayout.LayoutParams(-1, d(4f)).apply { topMargin = d(12f) })
            addView(prevNext, LinearLayout.LayoutParams(-1, -2).apply { topMargin = d(10f) })
        }
        // Cadre d'aperçu au format 16:9, calé sur la largeur disponible
        right.post {
            val w = right.width - right.paddingLeft - right.paddingRight
            previewBox.layoutParams = (previewBox.layoutParams as LinearLayout.LayoutParams).apply { height = w * 9 / 16 }
            previewBox.requestLayout()
        }

        // ── Assemblage ─────────────────────────────────────────────────
        val divider = View(this).apply { setBackgroundColor(Color.parseColor("#1E232C")) }
        val home = LinearLayout(this).apply {
            setBackgroundColor(Ui.BG)
            addView(left, LinearLayout.LayoutParams(d(210f), -1))
            addView(divider, LinearLayout.LayoutParams(d(1f), -1))
            addView(center, LinearLayout.LayoutParams(0, -1, 1.15f))
            addView(right, LinearLayout.LayoutParams(0, -1, 1f))
        }

        // ── Écran de lancement « FRED TV » (seulement à l'ouverture de l'appli) ──
        val word = android.text.SpannableString("FRED TV").apply {
            setSpan(android.text.style.ForegroundColorSpan(Ui.ACCENT), 5, 7, 0)
        }
        val brand = Ui.text(this, "", 84f).apply {
            text = word
            typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
            letterSpacing = 0.06f
            gravity = Gravity.CENTER
        }
        val line = View(this).apply { background = Ui.rounded(Ui.ACCENT, d(2f).toFloat()) }
        splash = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Ui.BG)
            isClickable = true
            addView(brand)
            addView(line, LinearLayout.LayoutParams(d(120f), d(4f)).apply { topMargin = d(18f) })
            visibility = View.GONE   // l'écran de lancement est sur l'accueil général
        }
        splashShownAt = System.currentTimeMillis()
        setContentView(FrameLayout(this).apply {
            setBackgroundColor(Ui.BG)
            addView(home, FrameLayout.LayoutParams(-1, -1))
            addView(splash, FrameLayout.LayoutParams(-1, -1))
        })

        val noFrame = ColorDrawable(Color.TRANSPARENT)
        for (lv in listOf(rail, list)) {
            lv.selector = noFrame
            lv.onFocusChangeListener = View.OnFocusChangeListener { v, has ->
                (v as ListView).selector = if (has) focusDrawable() else noFrame
                railAdapter.notifyDataSetChanged()
            }
        }

        tickClock()
        loadChannels()
    }

    // Relit les chaînes enregistrées (ou la démo) — démarrage instantané
    private fun loadChannels(autoplay: Boolean = false) {
        thread {
            Session.reload(this)
            Epg.load(this)
            val demo = Session.isDemo
            val l = Session.all
            val g = listOf(SEARCH, SETTINGS, ALL, FAVS) + l.map { it.group }.distinct()
            runOnUiThread {
                all = l; isDemo = demo; groups = g
                favs = Favorites.all(this)
                railAdapter.notifyDataSetChanged()
                groupIndex = -1
                selectGroup(base)
                rail.setSelection(base)
                list.requestFocus()
                // Reprend la dernière chaîne regardée si elle existe encore
                val last = Store.prefs(this).getString("last_url", null)
                val pos = shown.indexOfFirst { it.url == last }
                if (pos >= 0) list.setSelection(pos)
                onChannelFocused(if (pos >= 0) pos else 0)
                if (autoplay && pos >= 0) watch(pos)
                refreshGuideIfNeeded()
                hideSplash()
            }
        }
    }

    private fun hideSplash() {
        val v = splash ?: return
        if (v.visibility != View.VISIBLE) return
        val wait = (1200 - (System.currentTimeMillis() - splashShownAt)).coerceAtLeast(0)
        ui.postDelayed({
            v.animate().alpha(0f).setDuration(350).withEndAction { v.visibility = View.GONE }.start()
        }, wait)
    }

    // Guide des programmes : mis à jour en arrière-plan s'il a plus de 20 h
    private fun refreshGuideIfNeeded() {
        val url = Epg.url(this, isDemo) ?: return
        if (!Epg.needsUpdate(this, url)) return
        val channels = all
        thread {
            try {
                Epg.update(this, channels, url)
                runOnUiThread { refreshInfo() }
            } catch (_: Exception) { /* pas de guide : l'appli fonctionne sans */ }
        }
    }

    private fun refreshInfo() {
        listAdapter.notifyDataSetChanged()
        val pos = list.selectedItemPosition
        if (pos in shown.indices) showInfo(shown[pos])
    }

    private fun showInfo(ch: Channel) {
        val (cur, next) = Epg.nowNext(ch.url)
        if (cur != null) {
            prevGroup.text = "${ch.name}  ·  ${Epg.hhmm(cur.start)} – ${Epg.hhmm(cur.stop)}"
            prevName.text = cur.title
            val total = (cur.stop - cur.start).coerceAtLeast(1)
            val done = ((System.currentTimeMillis() - cur.start).toFloat() / total).coerceIn(0f, 1f)
            (progDone.layoutParams as LinearLayout.LayoutParams).weight = done
            (progLeft.layoutParams as LinearLayout.LayoutParams).weight = 1f - done
            progBar.requestLayout()
            progBar.visibility = View.VISIBLE
        } else {
            prevGroup.text = ch.group
            prevName.text = ch.name
            progBar.visibility = View.GONE
        }
        prevNext.text = when {
            next != null -> "Ensuite  ·  ${Epg.hhmm(next.start)}  ·  ${next.title}"
            cur == null -> "Pas de guide des programmes pour cette chaîne."
            else -> ""
        }
    }

    private fun selectGroup(pos: Int, force: Boolean = false) {
        if ((pos == groupIndex && !force) || pos !in groups.indices || pos < base) return
        groupIndex = pos
        val g = groups[pos]
        val idx = all.indices.filter {
            when (pos) { base -> true; base + 1 -> all[it].url in favs; else -> all[it].group == g }
        }
        shown = idx.map { all[it] }
        shownNums = IntArray(idx.size) { idx[it] + 1 }
        catTitle.text = when {
            pos == base + 1 && shown.isEmpty() -> "Favoris — appui long sur OK sur une chaîne pour l'ajouter"
            isDemo && pos == base -> "Toutes (démo)"
            else -> g
        }
        railAdapter.notifyDataSetChanged()
        listAdapter.notifyDataSetChanged()
        list.setSelection(0)
    }

    // Aperçu : démarre ~0,7 s après l'arrêt sur une chaîne (évite de charger en zappant vite)
    private val startPreview = Runnable {
        val pos = list.selectedItemPosition
        if (pos in shown.indices) playPreview(shown[pos].url)
    }

    private fun onChannelFocused(pos: Int) {
        if (pos !in shown.indices) return
        showInfo(shown[pos])
        ui.removeCallbacks(startPreview)
        ui.postDelayed(startPreview, 700)
    }

    private fun playPreview(url: String) {
        if (url == previewUrl) return
        val p = preview ?: Players.create(this).also {
            it.volume = 0f
            previewView.player = it
            preview = it
        }
        previewUrl = url
        prevHint.visibility = View.GONE
        p.setMediaItem(MediaItem.fromUri(url))
        p.playWhenReady = true
        p.prepare()
    }

    private fun channelMenu(pos: Int) {
        if (pos !in shown.indices) return
        val ch = shown[pos]
        val fav = ch.url in favs
        android.app.AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle(ch.name)
            .setItems(arrayOf(if (fav) "Retirer des favoris" else "Ajouter aux favoris", "Masquer cette chaîne")) { _, which ->
                if (which == 0) toggleFav(pos) else {
                    Filters.hideChannel(this, ch.url)
                    android.widget.Toast.makeText(this, "Chaîne masquée (Réglages › Pays et catégories pour la réafficher)", android.widget.Toast.LENGTH_LONG).show()
                    loadChannels()
                }
            }.show()
    }

    private fun toggleFav(pos: Int) {
        if (pos !in shown.indices) return
        val on = Favorites.toggle(this, shown[pos].url)
        favs = Favorites.all(this)
        android.widget.Toast.makeText(this, if (on) "★ Ajoutée aux favoris" else "Retirée des favoris", android.widget.Toast.LENGTH_SHORT).show()
        if (groupIndex == base + 1) { selectGroup(base + 1, force = true) } else listAdapter.notifyDataSetChanged()
    }

    private fun openSearch() {
        Session.all = all
        startActivity(Intent(this, SearchActivity::class.java))
    }

    private fun watch(pos: Int) {
        if (pos !in shown.indices) return
        val ch = shown[pos]
        Store.prefs(this).edit().putString("last_url", ch.url).apply()
        Session.all = all
        Session.shown = shown
        Session.nums = shownNums
        Session.index = pos
        startActivity(Intent(this, PlayerActivity::class.java))
    }

    override fun onRestart() {
        super.onRestart()
        if (Session.shown === shown) {
            val i = Session.index
            if (i in shown.indices && i != list.selectedItemPosition) { list.setSelection(i); onChannelFocused(i) }
        } else if (Session.shown === all && all.isNotEmpty()) {
            // Le pavé numérique a basculé sur « Toutes »
            groupIndex = -1; selectGroup(base); rail.setSelection(base)
            val i = Session.index
            if (i in shown.indices) { list.setSelection(i); onChannelFocused(i) }
        }
    }

    override fun onStart() {
        super.onStart()
        val pos = list.selectedItemPosition
        if (pos in shown.indices) { ui.removeCallbacks(startPreview); ui.postDelayed(startPreview, 400) }
    }

    override fun onStop() {
        super.onStop()
        ui.removeCallbacks(startPreview)
        preview?.release()
        preview = null
        previewView.player = null
        previewUrl = null
        prevHint.visibility = View.VISIBLE
    }

    @Deprecated("API simple suffisante ici")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (requestCode == 2 && resultCode == RESULT_OK) loadChannels()
    }

    private fun tickClock() {
        val t = SimpleDateFormat("HH:mm", Locale.FRANCE).format(Date())
        if (t != clock.text.toString()) { clock.text = t; if (shown.isNotEmpty()) refreshInfo() }
        ui.postDelayed({ tickClock() }, 15_000)
    }

    private fun focusDrawable() = GradientDrawable().apply {
        setColor(Color.parseColor("#1C2230"))
        cornerRadius = Ui.dp(this@MainActivity, 12f).toFloat()
        setStroke(Ui.dp(this@MainActivity, 2f), Ui.ACCENT)
    }

    // ── Listes ─────────────────────────────────────────────────────────
    private inner class RailAdapter : BaseAdapter() {
        override fun getCount() = groups.size
        override fun getItem(i: Int) = groups[i]
        override fun getItemId(i: Int) = i.toLong()
        override fun getView(i: Int, v: View?, parent: ViewGroup): View {
            val t = (v as? TextView) ?: TextView(this@MainActivity).apply {
                textSize = 16f
                isSingleLine = true
                ellipsize = android.text.TextUtils.TruncateAt.END
                setPadding(Ui.dp(context, 12f), Ui.dp(context, 11f), Ui.dp(context, 12f), Ui.dp(context, 11f))
            }
            val on = i == groupIndex
            t.background = if (on && !rail.hasFocus()) Ui.rounded(Ui.SURFACE, Ui.dp(this@MainActivity, 10f).toFloat()) else null
            t.text = groups[i]
            t.setTextColor(if (on) Ui.TEXT else Ui.MUTED)
            t.typeface = if (on) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            return t
        }
    }

    private class Row(val num: TextView, val badge: TextView, val logo: android.widget.ImageView,
                      val name: TextView, val sub: TextView, val star: TextView)

    private inner class ChannelAdapter : BaseAdapter() {
        override fun getCount() = shown.size
        override fun getItem(i: Int) = shown[i]
        override fun getItemId(i: Int) = i.toLong()
        override fun getView(i: Int, v: View?, parent: ViewGroup): View {
            val view = v ?: build()
            val r = view.tag as Row
            val ch = shown[i]
            r.num.text = shownNums[i].toString()
            r.badge.text = short(ch.name)
            Logos.show(this@MainActivity, ch.logo, r.logo, r.badge)
            r.name.text = ch.name
            r.sub.text = Epg.nowNext(ch.url).first?.title ?: ch.group
            r.star.visibility = if (ch.url in favs) View.VISIBLE else View.GONE
            return view
        }

        private fun build(): View {
            val c = this@MainActivity
            val num = Ui.text(c, "", 14f, Color.parseColor("#6B7485")).apply { gravity = Gravity.END }
            val badge = Ui.text(c, "", 11f, Color.parseColor("#C9D0DC")).apply {
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
            }
            val logo = android.widget.ImageView(c).apply {
                scaleType = android.widget.ImageView.ScaleType.FIT_CENTER
                val p = Ui.dp(c, 4f); setPadding(p, p, p, p)
            }
            val badgeBox = FrameLayout(c).apply {
                background = Ui.rounded(Ui.SURFACE2, Ui.dp(c, 8f).toFloat())
                addView(badge, FrameLayout.LayoutParams(-1, -1))
                addView(logo, FrameLayout.LayoutParams(-1, -1))
            }
            val name = Ui.text(c, "", 17f).apply {
                typeface = Typeface.DEFAULT_BOLD
                isSingleLine = true
                ellipsize = android.text.TextUtils.TruncateAt.END
            }
            val sub = Ui.text(c, "", 14f, Ui.MUTED).apply { isSingleLine = true }
            val star = Ui.text(c, "★", 20f, Color.parseColor("#F5B544"))
            val texts = LinearLayout(c).apply {
                orientation = LinearLayout.VERTICAL
                addView(name); addView(sub)
            }
            return LinearLayout(c).apply {
                gravity = Gravity.CENTER_VERTICAL
                minimumHeight = Ui.dp(c, 62f)
                setPadding(Ui.dp(c, 12f), Ui.dp(c, 8f), Ui.dp(c, 16f), Ui.dp(c, 8f))
                addView(num, LinearLayout.LayoutParams(Ui.dp(c, 34f), -2))
                addView(badgeBox, LinearLayout.LayoutParams(Ui.dp(c, 54f), Ui.dp(c, 36f)).apply {
                    marginStart = Ui.dp(c, 12f); marginEnd = Ui.dp(c, 14f)
                })
                addView(texts, LinearLayout.LayoutParams(0, -2, 1f))
                addView(star)
                tag = Row(num, badge, logo, name, sub, star)
            }
        }
    }

    companion object {
        const val ALL = "Toutes"
        const val FAVS = "Favoris"
        const val SEARCH = "Rechercher"
        const val SETTINGS = "Réglages"
        const val FILMS = "Films"

        /** Sigle de la chaîne pour la vignette (ex. « France 24 English » → « F24 »). */
        fun short(name: String): String {
            val words = name.split(' ', '-', '_').filter { it.isNotBlank() }
            if (words.isEmpty()) return "TV"
            if (words.size == 1) return words[0].take(4).uppercase()
            val digits = words.drop(1).firstOrNull { w -> w.all { it.isDigit() } }
            return if (digits != null) (words[0].take(1) + digits).uppercase().take(4)
            else words.take(3).joinToString("") { it.take(1) }.uppercase()
        }
    }
}
