package fr.colombain.matv

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.os.SystemClock
import android.view.Gravity
import android.widget.LinearLayout
import kotlin.concurrent.thread

// Réglages : source, actualisation, mise à jour de l'appli
class SettingsActivity : Activity() {

    private lateinit var status: android.widget.TextView
    private lateinit var updateBtn: android.widget.Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val gap = Ui.dp(this, 12f)
        val title = Ui.text(this, "Réglages", 30f)
        val version = Ui.text(this, "Ma TV — version ${packageManager.getPackageInfo(packageName, 0).versionName}", 15f, Ui.MUTED)
            .apply { setPadding(0, Ui.dp(context, 6f), 0, Ui.dp(context, 24f)) }

        val sourceBtn = Ui.button(this, "Changer de source") {
            startActivityForResult(Intent(this, SourceActivity::class.java), 1)
        }
        val refreshBtn = Ui.button(this, "Actualiser la liste des chaînes") { refresh() }
        val filtersBtn = Ui.button(this, "Pays et catégories affichés") {
            startActivityForResult(Intent(this, FiltersActivity::class.java), 3)
        }
        updateBtn = Ui.button(this, "Mettre à jour l'appli") { checkUpdate() }
        val demoBtn = Ui.button(this, "Revenir aux chaînes de démo") {
            Store.clear(this)
            Epg.clear(this)
            Store.prefs(this).edit().remove("type").remove("epg_url").apply()
            status.text = "Chaînes de démo rétablies."
            setResult(RESULT_OK)
        }
        status = Ui.text(this, "", 16f, Ui.MUTED).apply { setPadding(0, Ui.dp(context, 20f), 0, 0) }

        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(title); addView(version)
            for (b in listOf(updateBtn, sourceBtn, filtersBtn, refreshBtn, demoBtn)) {
                addView(b, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = gap })
            }
            addView(status)
        }
        setContentView(LinearLayout(this).apply {
            gravity = Gravity.CENTER
            setBackgroundColor(Ui.BG)
            addView(column, LinearLayout.LayoutParams(Ui.dp(context, 520f), -2))
        })
        updateBtn.requestFocus()
    }

    @Deprecated("API simple suffisante ici")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (resultCode == RESULT_OK) {
            status.text = if (requestCode == 3) "Affichage mis à jour." else "Source enregistrée."
            setResult(RESULT_OK)
        }
    }

    private fun refresh() {
        val p = Store.prefs(this)
        val type = p.getString("type", null)
        if (type == null) { status.text = "Aucune source enregistrée : ce sont les chaînes de démo."; return }
        status.setTextColor(Ui.MUTED)
        status.text = "Actualisation…"
        val t0 = SystemClock.elapsedRealtime()
        thread {
            try {
                val l = when (type) {
                    "xtream" -> SourceLoader.loadXtream(p.getString("server", "")!!, p.getString("user", "")!!, p.getString("pass", "")!!)
                    "file" -> SourceLoader.parseM3u(Store.importedFile(this).inputStream())
                    else -> SourceLoader.loadM3u(p.getString("m3u", "")!!)
                }
                Store.save(this, l)
                if (type != "xtream") p.edit().putString("epg_url", SourceLoader.lastEpgUrl).apply()
                Epg.clear(this)
                val s = (SystemClock.elapsedRealtime() - t0) / 1000.0
                runOnUiThread { status.text = String.format("%,d chaînes actualisées en %.1f s", l.size, s); setResult(RESULT_OK) }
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
}
