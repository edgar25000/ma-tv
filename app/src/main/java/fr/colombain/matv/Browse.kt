package fr.colombain.matv

import android.app.Activity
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

/** Élément affiché dans un écran Films / Séries / Épisodes. */
class Item(val title: String, val sub: String, val image: String, val group: String, val payload: Any)

/**
 * Écran générique « catégories à gauche, liste avec image à droite »,
 * partagé par Films, Séries et Épisodes pour garder le même look partout.
 */
abstract class BrowseActivity : Activity() {

    protected var items: List<Item> = emptyList()
    private var groups: List<String> = emptyList()
    private var shown: List<Item> = emptyList()
    private var groupIndex = -1
    private lateinit var rail: ListView
    private lateinit var list: ListView
    private lateinit var head: TextView
    protected lateinit var status: TextView
    private val railAdapter = RailAdapter()
    private val listAdapter = ItemAdapter()

    abstract val screenTitle: String
    open val allLabel = "Tout"
    open val posterShape = true   // affiche verticale (films, séries) ou vignette large
    abstract fun loadItems(): List<Item>
    abstract fun open(item: Item)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val d = { v: Float -> Ui.dp(this, v) }
        val noFrame = ColorDrawable(Color.TRANSPARENT)
        rail = ListView(this).apply {
            adapter = railAdapter
            divider = noFrame; dividerHeight = d(4f); selector = noFrame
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
            divider = noFrame; dividerHeight = d(6f); selector = noFrame
            setOnItemClickListener { _, _, pos, _ -> if (pos in shown.indices) open(shown[pos]) }
            setOnKeyListener { _, code, e ->
                if (e.action == KeyEvent.ACTION_DOWN && code == KeyEvent.KEYCODE_DPAD_LEFT) { rail.requestFocus(); true } else false
            }
        }
        for (lv in listOf(rail, list)) lv.onFocusChangeListener = View.OnFocusChangeListener { v, has ->
            (v as ListView).selector = if (has) frame() else noFrame
            railAdapter.notifyDataSetChanged()
        }

        val logo = Ui.text(this, screenTitle, 22f).apply { typeface = Typeface.DEFAULT_BOLD; setPadding(d(12f), 0, 0, d(20f)) }
        val left = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(d(20f), d(32f), d(16f), d(24f))
            addView(logo)
            addView(rail, LinearLayout.LayoutParams(-1, 0, 1f))
        }
        head = Ui.text(this, "", 24f).apply { typeface = Typeface.DEFAULT_BOLD }
        status = Ui.text(this, "", 15f, Ui.MUTED)
        val hint = Ui.text(this, "OK  Ouvrir      ◀  Catégories      Retour  Accueil", 14f, Color.parseColor("#6B7485"))
        val center = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(d(24f), d(32f), d(40f), d(16f))
            addView(head); addView(status)
            addView(list, LinearLayout.LayoutParams(-1, 0, 1f).apply { topMargin = d(14f) })
            addView(hint, LinearLayout.LayoutParams(-2, -2).apply { topMargin = d(12f) })
        }
        setContentView(LinearLayout(this).apply {
            setBackgroundColor(Ui.BG)
            addView(left, LinearLayout.LayoutParams(d(250f), -1))
            addView(View(context).apply { setBackgroundColor(Color.parseColor("#1E232C")) }, LinearLayout.LayoutParams(d(1f), -1))
            addView(center, LinearLayout.LayoutParams(0, -1, 1f))
        })
        showItems(loadItems())
        list.requestFocus()
    }

    protected fun showItems(l: List<Item>) {
        items = l
        groups = listOf(allLabel) + l.map { it.group }.distinct()
        groupIndex = -1
        railAdapter.notifyDataSetChanged()
        select(0)
    }

    override fun onRestart() {
        super.onRestart()
        listAdapter.notifyDataSetChanged()   // met à jour « reprise à X min »
    }

    private fun select(pos: Int) {
        if (pos == groupIndex || pos !in groups.indices) return
        groupIndex = pos
        val g = groups[pos]
        shown = if (pos == 0) items else items.filter { it.group == g }
        head.text = "$g  ·  ${shown.size}"
        railAdapter.notifyDataSetChanged()
        listAdapter.notifyDataSetChanged()
        list.setSelection(0)
    }

    open fun subtitle(item: Item): String = item.sub

    private fun frame() = GradientDrawable().apply {
        setColor(Color.parseColor("#1C2230"))
        cornerRadius = Ui.dp(this@BrowseActivity, 12f).toFloat()
        setStroke(Ui.dp(this@BrowseActivity, 2f), Ui.ACCENT)
    }

    private inner class RailAdapter : BaseAdapter() {
        override fun getCount() = groups.size
        override fun getItem(i: Int) = groups[i]
        override fun getItemId(i: Int) = i.toLong()
        override fun getView(i: Int, v: View?, parent: ViewGroup): View {
            val t = (v as? TextView) ?: TextView(this@BrowseActivity).apply {
                textSize = 16f; isSingleLine = true
                ellipsize = android.text.TextUtils.TruncateAt.END
                setPadding(Ui.dp(context, 12f), Ui.dp(context, 11f), Ui.dp(context, 12f), Ui.dp(context, 11f))
            }
            val on = i == groupIndex
            t.background = if (on && !rail.hasFocus()) Ui.rounded(Ui.SURFACE, Ui.dp(this@BrowseActivity, 10f).toFloat()) else null
            t.text = groups[i]
            t.setTextColor(if (on) Ui.TEXT else Ui.MUTED)
            t.typeface = if (on) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            return t
        }
    }

    private class Row(val image: ImageView, val letter: TextView, val name: TextView, val sub: TextView)

    private inner class ItemAdapter : BaseAdapter() {
        override fun getCount() = shown.size
        override fun getItem(i: Int) = shown[i]
        override fun getItemId(i: Int) = i.toLong()
        override fun getView(i: Int, v: View?, parent: ViewGroup): View {
            val view = v ?: build()
            val r = view.tag as Row
            val it = shown[i]
            r.name.text = it.title
            r.sub.text = subtitle(it)
            r.letter.text = it.title.take(1).uppercase()
            Logos.show(this@BrowseActivity, it.image, r.image, r.letter)
            return view
        }

        private fun build(): View {
            val c = this@BrowseActivity
            val d = { x: Float -> Ui.dp(c, x) }
            val letter = Ui.text(c, "", 22f, Color.parseColor("#56607A")).apply { gravity = Gravity.CENTER; typeface = Typeface.DEFAULT_BOLD }
            val image = ImageView(c).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
            val box = FrameLayout(c).apply {
                background = Ui.rounded(Ui.SURFACE2, d(8f).toFloat())
                clipToOutline = true
                addView(letter, FrameLayout.LayoutParams(-1, -1))
                addView(image, FrameLayout.LayoutParams(-1, -1))
            }
            val name = Ui.text(c, "", 18f).apply { typeface = Typeface.DEFAULT_BOLD; maxLines = 2 }
            val sub = Ui.text(c, "", 14f, Ui.MUTED).apply { isSingleLine = true }
            val texts = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL; addView(name); addView(sub) }
            return LinearLayout(c).apply {
                gravity = Gravity.CENTER_VERTICAL
                setPadding(d(12f), d(8f), d(16f), d(8f))
                addView(box, if (posterShape) LinearLayout.LayoutParams(d(56f), d(84f)) else LinearLayout.LayoutParams(d(96f), d(54f)))
                addView(texts, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = d(18f) })
                tag = Row(image, letter, name, sub)
            }
        }
    }
}
