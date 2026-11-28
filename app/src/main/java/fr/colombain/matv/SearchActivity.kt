package fr.colombain.matv

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import java.util.IdentityHashMap

// Module 5 : recherche d'une chaîne par son nom (sans tenir compte des accents ni des majuscules)
class SearchActivity : Activity() {

    private var results: List<Channel> = emptyList()
    private val numbers = IdentityHashMap<Channel, Int>()
    private val folded = IdentityHashMap<Channel, String>()
    private lateinit var count: TextView
    private val adapter = ResultAdapter()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val all = Session.all
        all.forEachIndexed { i, ch -> numbers[ch] = i + 1; folded[ch] = Favorites.fold(ch.name) }
        Session.movies.forEach { folded[it] = Favorites.fold(it.name) }
        Session.series.forEach { folded[it] = Favorites.fold(it.name) }
        val d = { v: Float -> Ui.dp(this, v) }

        val title = Ui.text(this, "Rechercher", 28f)
        val field = Ui.field(this, "Nom de la chaîne…", "")
        count = Ui.text(this, "", 15f, Ui.MUTED)
        val list = ListView(this).apply {
            adapter = this@SearchActivity.adapter
            divider = ColorDrawable(Color.TRANSPARENT)
            dividerHeight = d(4f)
            selector = GradientDrawable().apply {
                setColor(Color.parseColor("#1C2230")); cornerRadius = d(12f).toFloat(); setStroke(d(2f), Ui.ACCENT)
            }
            setOnItemClickListener { _, _, pos, _ -> watch(pos) }
        }
        field.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) = filter(s?.toString().orEmpty())
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        })
        // Bas depuis la case de saisie → résultats
        field.setOnKeyListener { _, code, e ->
            if (e.action == KeyEvent.ACTION_DOWN && code == KeyEvent.KEYCODE_DPAD_DOWN && results.isNotEmpty()) {
                list.requestFocus(); list.setSelection(0); true
            } else false
        }

        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Ui.BG)
            setPadding(d(64f), d(36f), d(64f), d(24f))
            addView(title)
            addView(field, LinearLayout.LayoutParams(-1, -2).apply { topMargin = d(18f) })
            addView(count, LinearLayout.LayoutParams(-1, -2).apply { topMargin = d(12f); bottomMargin = d(8f) })
            addView(list, LinearLayout.LayoutParams(-1, 0, 1f))
        })
        filter("")
        field.requestFocus()
    }

    private fun filter(q: String) {
        val words = Favorites.fold(q).split(' ').filter { it.isNotBlank() }
        results = if (words.isEmpty()) emptyList()
        else (Session.all + Session.movies + Session.series).filter { ch -> val n = folded[ch] ?: ""; words.all { n.contains(it) } }.take(300)
        count.text = when {
            words.isEmpty() -> "Tape quelques lettres, par exemple « arte » ou « 24 »."
            results.isEmpty() -> "Aucune chaîne trouvée."
            else -> "${results.size} résultat(s) — ▼ pour les parcourir"
        }
        adapter.notifyDataSetChanged()
    }

    private fun watch(pos: Int) {
        if (pos !in results.indices) return
        val r = results[pos]
        if (Vod.isSeries(r)) {   // une série : on ouvre ses épisodes
            val name = Vod.showName(r)
            EpisodesActivity.show = if (r.url.startsWith(Vod.XTREAM_SERIES))
                Show(r.name, r.group, r.logo, emptyList(), r.url.removePrefix(Vod.XTREAM_SERIES))
            else Show(name, r.group, r.logo, Session.series.filter { Vod.showName(it) == name }
                .sortedWith(compareBy({ Vod.numbers(it.name).first }, { Vod.numbers(it.name).second })), null)
            startActivity(Intent(this, EpisodesActivity::class.java))
            return
        }
        if (numbers[r] == null) {   // un film
            startActivity(Intent(this, MovieActivity::class.java).putExtra("url", r.url))
            return
        }
        Session.shown = results
        Session.nums = IntArray(results.size) { numbers[results[it]] ?: 0 }
        Session.index = pos
        startActivity(Intent(this, PlayerActivity::class.java))
    }

    private inner class ResultAdapter : BaseAdapter() {
        override fun getCount() = results.size
        override fun getItem(i: Int) = results[i]
        override fun getItemId(i: Int) = i.toLong()
        override fun getView(i: Int, v: View?, parent: ViewGroup): View {
            val t = (v as? TextView) ?: TextView(this@SearchActivity).apply {
                textSize = 18f
                setTextColor(Ui.TEXT)
                isSingleLine = true
                setPadding(Ui.dp(context, 16f), Ui.dp(context, 14f), Ui.dp(context, 16f), Ui.dp(context, 14f))
            }
            val ch = results[i]
            t.text = numbers[ch]?.let { "$it.   ${ch.name}      ·  ${ch.group}" }
                ?: "${if (Vod.isSeries(ch)) "Série" else "Film"}   ${ch.name}      ·  ${ch.group}"
            return t
        }
    }
}
