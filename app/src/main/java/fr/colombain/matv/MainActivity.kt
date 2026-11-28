package fr.colombain.matv

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import kotlin.concurrent.thread

// Module 2 : écran de test (sera remplacé par le vrai accueil au module 3)
class MainActivity : Activity() {

    private var channels: List<Channel> = emptyList()
    private lateinit var status: TextView
    private lateinit var list: ListView
    private lateinit var updateBtn: android.widget.Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pad = Ui.dp(this, 40f)

        val title = Ui.text(this, "Ma TV", 30f)
        val version = Ui.text(this, "Version ${packageManager.getPackageInfo(packageName, 0).versionName}", 15f, Ui.MUTED)
        val head = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(title); addView(version)
        }

        val sourceBtn = Ui.button(this, "Source") { openSource() }
        val refreshBtn = Ui.button(this, "Actualiser") { refresh() }
        val testBtn = Ui.button(this, "Vidéo de test") { play(TEST_STREAM) }
        updateBtn = Ui.button(this, "Mettre à jour l'appli") { checkUpdate() }
        val bar = LinearLayout(this).apply {
            for ((i, b) in listOf(sourceBtn, refreshBtn, testBtn, updateBtn).withIndex()) {
                addView(b, LinearLayout.LayoutParams(-2, -2).apply { if (i > 0) marginStart = Ui.dp(context, 10f) })
            }
        }

        status = Ui.text(this, "", 16f, Ui.MUTED).apply { setPadding(0, Ui.dp(context, 18f), 0, Ui.dp(context, 10f)) }

        list = ListView(this).apply {
            divider = ColorDrawable(Color.TRANSPARENT)
            dividerHeight = Ui.dp(context, 4f)
            selector = Ui.rounded(Ui.SURFACE2, Ui.dp(context, 10f).toFloat())
            isFastScrollEnabled = true
            setOnItemClickListener { _, _, pos, _ -> play(channels[pos].url) }
        }

        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Ui.BG)
            setPadding(pad, Ui.dp(context, 32f), pad, Ui.dp(context, 24f))
            addView(head)
            addView(bar, LinearLayout.LayoutParams(-2, -2).apply { topMargin = Ui.dp(context, 20f) })
            addView(status)
            addView(list, LinearLayout.LayoutParams(-1, 0, 1f))
        })

        loadFromBox()
        if (Store.prefs(this).getString("type", null) == null) openSource() else sourceBtn.requestFocus()
    }

    // Relit les chaînes enregistrées sur le boîtier (démarrage instantané)
    private fun loadFromBox() {
        val t0 = SystemClock.elapsedRealtime()
        thread {
            val loaded = Store.load(this)
            val ms = SystemClock.elapsedRealtime() - t0
            runOnUiThread { show(loaded, if (loaded.isEmpty()) "Aucune source enregistrée." else
                String.format("%,d chaînes · %d catégories · relues en %d ms", loaded.size, loaded.map { it.group }.distinct().size, ms)) }
        }
    }

    private fun show(l: List<Channel>, msg: String) {
        channels = l
        status.setTextColor(Ui.MUTED)
        status.text = msg
        list.adapter = Adapter(l)
    }

    private fun refresh() {
        val p = Store.prefs(this)
        val type = p.getString("type", null) ?: return openSource()
        status.text = "Actualisation…"
        val t0 = SystemClock.elapsedRealtime()
        thread {
            try {
                val l = if (type == "xtream") SourceLoader.loadXtream(p.getString("server", "")!!, p.getString("user", "")!!, p.getString("pass", "")!!)
                else SourceLoader.loadM3u(p.getString("m3u", "")!!)
                Store.save(this, l)
                val s = (SystemClock.elapsedRealtime() - t0) / 1000.0
                runOnUiThread { show(l, String.format("%,d chaînes · actualisées en %.1f s", l.size, s)) }
            } catch (e: Exception) {
                runOnUiThread { status.setTextColor(Color.parseColor("#FF8A80")); status.text = "Échec : ${e.message}" }
            }
        }
    }

    private fun checkUpdate() {
        if (!Updater.ensurePermission(this)) {
            status.text = "Autorise « Ma TV » à installer des applis, puis reviens et réappuie sur Mettre à jour."
            return
        }
        updateBtn.isEnabled = false
        status.setTextColor(Ui.MUTED)
        status.text = "Recherche d'une nouvelle version…"
        thread {
            try {
                val last = Updater.latest()
                val cur = Updater.currentVersion(this)
                if (last == null || last.first <= cur) {
                    runOnUiThread { status.text = "Tu as déjà la dernière version."; updateBtn.isEnabled = true }
                } else {
                    runOnUiThread { status.text = "Téléchargement de la version ${last.first}…" }
                    Updater.downloadAndInstall(this, last.second)
                    runOnUiThread { status.text = "Confirme l'installation à l'écran."; updateBtn.isEnabled = true }
                }
            } catch (e: Exception) {
                runOnUiThread { status.text = "Mise à jour impossible : ${e.message}"; updateBtn.isEnabled = true }
            }
        }
    }

    private fun openSource() = startActivityForResult(Intent(this, SourceActivity::class.java), 1)

    @Deprecated("API simple suffisante ici")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (requestCode == 1 && resultCode == RESULT_OK) loadFromBox()
    }

    private fun play(url: String) = startActivity(Intent(this, PlayerActivity::class.java).putExtra("url", url))

    // Liste simple : « Catégorie · Nom de la chaîne »
    private inner class Adapter(val items: List<Channel>) : BaseAdapter() {
        override fun getCount() = items.size
        override fun getItem(i: Int) = items[i]
        override fun getItemId(i: Int) = i.toLong()
        override fun getView(i: Int, v: View?, parent: ViewGroup): View {
            val t = (v as? TextView) ?: TextView(this@MainActivity).apply {
                textSize = 17f
                setTextColor(Ui.TEXT)
                setPadding(Ui.dp(context, 16f), Ui.dp(context, 12f), Ui.dp(context, 16f), Ui.dp(context, 12f))
                isSingleLine = true
            }
            val ch = items[i]
            t.text = "${i + 1}.  ${ch.name}    ·  ${ch.group}"
            return t
        }
    }

    companion object {
        // Flux de test public (Big Buck Bunny, fourni par Mux pour les développeurs)
        const val TEST_STREAM = "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8"
    }
}
