package fr.colombain.matv

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import kotlin.concurrent.thread

// Réglages › Pays et catégories : OK sur une ligne pour l'afficher ou la masquer
class FiltersActivity : Activity() {

    private class Row(val title: String, val key: String?, val value: String, val count: Int, val header: Boolean = false)

    private var rows: List<Row> = emptyList()
    private lateinit var hidden: Filters.Hidden
    private val adapter = RowAdapter()
    private lateinit var info: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val d = { v: Float -> Ui.dp(this, v) }
        hidden = Filters.hidden(this)
        val title = Ui.text(this, "Pays et catégories", 28f).apply { typeface = Typeface.DEFAULT_BOLD }
        info = Ui.text(this, "Chargement…", 15f, Ui.MUTED)
        val reset = Ui.button(this, "Tout réafficher (y compris les chaînes masquées)") {
            Filters.clearAll(this); hidden = Filters.hidden(this); adapter.notifyDataSetChanged()
            setResult(RESULT_OK)
        }
        val list = ListView(this).apply {
            adapter = this@FiltersActivity.adapter
            divider = ColorDrawable(Color.TRANSPARENT); dividerHeight = d(4f)
            selector = GradientDrawable().apply {
                setColor(Color.parseColor("#1C2230")); cornerRadius = d(12f).toFloat(); setStroke(d(2f), Ui.ACCENT)
            }
            setOnItemClickListener { _, _, pos, _ ->
                val r = rows[pos]
                if (r.key != null) {
                    Filters.toggle(this@FiltersActivity, r.key, r.value)
                    hidden = Filters.hidden(this@FiltersActivity)
                    this@FiltersActivity.adapter.notifyDataSetChanged()
                    setResult(RESULT_OK)
                }
            }
        }
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Ui.BG)
            setPadding(d(64f), d(32f), d(64f), d(20f))
            addView(title)
            addView(info, LinearLayout.LayoutParams(-1, -2).apply { topMargin = d(6f) })
            addView(reset, LinearLayout.LayoutParams(-2, -2).apply { topMargin = d(14f); bottomMargin = d(10f) })
            addView(list, LinearLayout.LayoutParams(-1, 0, 1f))
        })

        thread {
            val all = Store.load(this).ifEmpty { Demo.channels }
            val byGroup = all.groupingBy { it.group }.eachCount()
            val byCountry = HashMap<String, Int>()
            for ((g, n) in byGroup) Filters.countryOf(g)?.let { byCountry[it] = (byCountry[it] ?: 0) + n }
            val r = ArrayList<Row>()
            if (byCountry.size > 1) {
                r.add(Row("PAYS — masque d'un coup toutes les catégories d'un pays", null, "", 0, header = true))
                byCountry.entries.sortedByDescending { it.value }.forEach { r.add(Row(it.key, "hidden_countries", it.key, it.value)) }
            }
            r.add(Row("CATÉGORIES", null, "", 0, header = true))
            byGroup.entries.sortedBy { it.key.lowercase() }.forEach { r.add(Row(it.key, "hidden_groups", it.key, it.value)) }
            runOnUiThread {
                rows = r
                info.text = "OK sur une ligne pour l'afficher ou la masquer. Les changements s'appliquent dès le retour à l'accueil."
                adapter.notifyDataSetChanged()
            }
        }
    }

    private inner class RowAdapter : BaseAdapter() {
        override fun getCount() = rows.size
        override fun getItem(i: Int) = rows[i]
        override fun getItemId(i: Int) = i.toLong()
        override fun isEnabled(i: Int) = !rows[i].header
        override fun areAllItemsEnabled() = false
        override fun getView(i: Int, v: View?, parent: ViewGroup): View {
            val c = this@FiltersActivity
            val r = rows[i]
            if (r.header) return Ui.text(c, r.title, 14f, Ui.ACCENT).apply {
                typeface = Typeface.DEFAULT_BOLD; letterSpacing = 0.06f
                setPadding(Ui.dp(c, 12f), Ui.dp(c, 18f), 0, Ui.dp(c, 6f))
            }
            val off = when (r.key) {
                "hidden_countries" -> r.value in hidden.countries
                else -> r.value in hidden.groups || (Filters.countryOf(r.value)?.let { it in hidden.countries } ?: false)
            }
            val name = Ui.text(c, r.title, 17f, if (off) Ui.MUTED else Ui.TEXT).apply { isSingleLine = true }
            val count = Ui.text(c, "${r.count}", 14f, Ui.MUTED).apply { setPadding(Ui.dp(c, 12f), 0, Ui.dp(c, 16f), 0) }
            val state = Ui.text(c, if (off) "Masqué" else "Affiché", 14f, if (off) Color.parseColor("#FF8A80") else Color.parseColor("#3DD6B5"))
            return LinearLayout(c).apply {
                gravity = Gravity.CENTER_VERTICAL
                setPadding(Ui.dp(c, 16f), Ui.dp(c, 12f), Ui.dp(c, 16f), Ui.dp(c, 12f))
                addView(name, LinearLayout.LayoutParams(0, -2, 1f))
                addView(count); addView(state)
            }
        }
    }
}
