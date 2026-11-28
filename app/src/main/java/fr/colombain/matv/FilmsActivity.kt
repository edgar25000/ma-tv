package fr.colombain.matv

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.BaseAdapter
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView

// Rubrique Films : catégories à gauche, affiches et titres à droite
class FilmsActivity : Activity() {

    private var groups: List<String> = emptyList()
    private var shown: List<Channel> = emptyList()
    private var groupIndex = -1
    private lateinit var rail: ListView
    private lateinit var list: ListView
    private lateinit var title: TextView
    private val railAdapter = RailAdapter()
    private val listAdapter = FilmAdapter()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val d = { v: Float -> Ui.dp(this, v) }
        val movies = Session.movies
        groups = listOf(ALL) + movies.map { it.group }.distinct()

        val noFrame = ColorDrawable(Color.TRANSPARENT)
        rail = ListView(this).apply {
            adapter = railAdapter
            divider = noFrame; dividerHeight = d(4f)
            selector = noFrame
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(p: AdapterView<*>?, v: View?, pos: Int, id: Long) { select(pos) }
                override fun onNothingSelected(p: AdapterView<*>?) {}
            }
            setOnItemClickListener { _, _, pos, _ -> select(pos); list.requestFocus() }
            setOnKeyListener { _, code, e ->
                if (e.action == KeyEvent.ACTION_DOWN && code == KeyEvent.KEYCODE_DPAD_RIGHT) { list.requestFocus(); true } else false
            }
        }
        list = ListView(this).apply {
            adapter = listAdapter
            divider = noFrame; dividerHeight = d(6f)
            selector = noFrame
            setOnItemClickListener { _, _, pos, _ -> play(pos) }
            setOnKeyListener { _, code, e ->
                if (e.action == KeyEvent.ACTION_DOWN && code == KeyEvent.KEYCODE_DPAD_LEFT) { rail.requestFocus(); true } else false
            }
        }
        // Cadre bleu uniquement sur la colonne active
        for (lv in listOf(rail, list)) lv.onFocusChangeListener = View.OnFocusChangeListener { v, has ->
            (v as ListView).selector = if (has) frame() else noFrame
            railAdapter.notifyDataSetChanged()
        }

        val logo = Ui.text(this, "Films", 22f).apply { typeface = Typeface.DEFAULT_BOLD; setPadding(d(12f), 0, 0, d(20f)) }
        val left = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(d(20f), d(32f), d(16f), d(24f))
            addView(logo)
            addView(rail, LinearLayout.LayoutParams(-1, 0, 1f))
        }
        title = Ui.text(this, ALL, 24f).apply { typeface = Typeface.DEFAULT_BOLD }
        val hint = Ui.text(this, "OK  Regarder      ◀  Catégories      Retour  Chaînes TV", 14f, Color.parseColor("#6B7485"))
        val center = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(d(24f), d(32f), d(40f), d(16f))
            addView(title)
            addView(list, LinearLayout.LayoutParams(-1, 0, 1f).apply { topMargin = d(18f) })
            addView(hint, LinearLayout.LayoutParams(-2, -2).apply { topMargin = d(12f) })
        }
        setContentView(LinearLayout(this).apply {
            setBackgroundColor(Ui.BG)
            addView(left, LinearLayout.LayoutParams(d(250f), -1))
            addView(View(context).apply { setBackgroundColor(Color.parseColor("#1E232C")) }, LinearLayout.LayoutParams(d(1f), -1))
            addView(center, LinearLayout.LayoutParams(0, -1, 1f))
        })
        select(0)
        list.requestFocus()
    }

    private fun select(pos: Int) {
        if (pos == groupIndex || pos !in groups.indices) return
        groupIndex = pos
        val g = groups[pos]
        shown = if (pos == 0) Session.movies else Session.movies.filter { it.group == g }
        title.text = "$g  ·  ${shown.size} film(s)"
        railAdapter.notifyDataSetChanged()
        listAdapter.notifyDataSetChanged()
        list.setSelection(0)
    }

    private fun play(pos: Int) {
        if (pos !in shown.indices) return
        startActivity(Intent(this, MovieActivity::class.java).putExtra("url", shown[pos].url))
    }

    private fun frame() = GradientDrawable().apply {
        setColor(Color.parseColor("#1C2230"))
        cornerRadius = Ui.dp(this@FilmsActivity, 12f).toFloat()
        setStroke(Ui.dp(this@FilmsActivity, 2f), Ui.ACCENT)
    }

    private inner class RailAdapter : BaseAdapter() {
        override fun getCount() = groups.size
        override fun getItem(i: Int) = groups[i]
        override fun getItemId(i: Int) = i.toLong()
        override fun getView(i: Int, v: View?, parent: ViewGroup): View {
            val t = (v as? TextView) ?: TextView(this@FilmsActivity).apply {
                textSize = 16f; isSingleLine = true
                ellipsize = android.text.TextUtils.TruncateAt.END
                setPadding(Ui.dp(context, 12f), Ui.dp(context, 11f), Ui.dp(context, 12f), Ui.dp(context, 11f))
            }
            val on = i == groupIndex
            t.background = if (on && !rail.hasFocus()) Ui.rounded(Ui.SURFACE, Ui.dp(this@FilmsActivity, 10f).toFloat()) else null
            t.text = groups[i]
            t.setTextColor(if (on) Ui.TEXT else Ui.MUTED)
            t.typeface = if (on) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            return t
        }
    }

    private class Row(val poster: ImageView, val letter: TextView, val name: TextView, val sub: TextView)

    private inner class FilmAdapter : BaseAdapter() {
        override fun getCount() = shown.size
        override fun getItem(i: Int) = shown[i]
        override fun getItemId(i: Int) = i.toLong()
        override fun getView(i: Int, v: View?, parent: ViewGroup): View {
            val view = v ?: build()
            val r = view.tag as Row
            val m = shown[i]
            r.name.text = m.name
            r.letter.text = m.name.take(1).uppercase()
            val pos = Store.prefs(this@FilmsActivity).getLong("pos:${m.url}", 0L)
            r.sub.text = if (pos > 30_000) "${m.group}  ·  reprise à ${pos / 60_000} min" else m.group
            Logos.show(this@FilmsActivity, m.logo, r.poster, r.letter)
            return view
        }

        private fun build(): View {
            val c = this@FilmsActivity
            val d = { x: Float -> Ui.dp(c, x) }
            val letter = Ui.text(c, "", 22f, Color.parseColor("#56607A")).apply { gravity = Gravity.CENTER; typeface = Typeface.DEFAULT_BOLD }
            val poster = ImageView(c).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
            val box = FrameLayout(c).apply {
                background = Ui.rounded(Ui.SURFACE2, d(8f).toFloat())
                clipToOutline = true
                addView(letter, FrameLayout.LayoutParams(-1, -1))
                addView(poster, FrameLayout.LayoutParams(-1, -1))
            }
            val name = Ui.text(c, "", 18f).apply { typeface = Typeface.DEFAULT_BOLD; maxLines = 2 }
            val sub = Ui.text(c, "", 14f, Ui.MUTED).apply { isSingleLine = true }
            val texts = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL; addView(name); addView(sub) }
            return LinearLayout(c).apply {
                gravity = Gravity.CENTER_VERTICAL
                setPadding(d(12f), d(8f), d(16f), d(8f))
                addView(box, LinearLayout.LayoutParams(d(56f), d(84f)))
                addView(texts, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = d(18f) })
                tag = Row(poster, letter, name, sub)
            }
        }
    }

    companion object { const val ALL = "Tous les films" }
}
