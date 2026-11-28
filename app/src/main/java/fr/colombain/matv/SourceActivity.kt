package fr.colombain.matv

import android.app.Activity
import android.os.Bundle
import android.os.SystemClock
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.concurrent.thread

// Module 2 : saisie de la source (une seule fois), chargement et enregistrement des chaînes
class SourceActivity : Activity() {

    private var mode = "xtream"   // "xtream", "m3u" ou "file"
    private lateinit var xBox: LinearLayout
    private lateinit var mBox: LinearLayout
    private lateinit var tabX: android.widget.Button
    private lateinit var tabM: android.widget.Button
    private lateinit var tabF: android.widget.Button
    private lateinit var fBox: LinearLayout
    // Mémorise ce qui est tapé (même si la connexion échoue) pour ne pas avoir à le retaper
    private var saveDraft: () -> Unit = {}

    override fun onPause() {
        saveDraft()
        super.onPause()
    }
    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = Store.prefs(this)
        mode = prefs.getString("type", "xtream") ?: "xtream"
        val gap = Ui.dp(this, 14f)

        val title = Ui.text(this, "Ajouter une source", 30f)
        val sub = Ui.text(this, "Une seule fois. L'appli s'occupe du reste.", 16f, Ui.MUTED).apply {
            setPadding(0, Ui.dp(context, 6f), 0, Ui.dp(context, 22f))
        }

        tabX = Ui.button(this, "Xtream") { setMode("xtream") }
        tabM = Ui.button(this, "Lien M3U") { setMode("m3u") }
        tabF = Ui.button(this, "Fichier M3U") { setMode("file") }
        val tabs = LinearLayout(this).apply {
            addView(tabX, LinearLayout.LayoutParams(0, -2, 1f))
            addView(tabM, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = Ui.dp(context, 10f) })
            addView(tabF, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = Ui.dp(context, 10f) })
        }

        val server = Ui.field(this, "Adresse du serveur  (ex. http://exemple.com:8080)", prefs.getString("server", "")!!)
        val user = Ui.field(this, "Identifiant", prefs.getString("user", "")!!)
        val pass = Ui.field(this, "Mot de passe", prefs.getString("pass", "")!!, password = true)
        xBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(server)
            addView(user, lp(gap)); addView(pass, lp(gap))
        }

        val m3u = Ui.field(this, "Lien de la playlist M3U  (https://…)", prefs.getString("m3u", "")!!)
        val freebox = Ui.button(this, "Abonné Free : utiliser les chaînes de ma Freebox") {
            m3u.setText(SourceLoader.FREEBOX)
        }
        val testList = Ui.button(this, "Playlist de test légale (chaînes officielles gratuites)") {
            m3u.setText(SourceLoader.TEST_PLAYLIST)
        }
        mBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(m3u)
            addView(freebox, lp(gap))
            addView(testList, lp(gap))
        }

        status = Ui.text(this, "", 16f, Ui.MUTED)

        // Fichier : on choisit un fichier .m3u déjà présent sur le boîtier
        val pick = Ui.button(this, "Choisir le fichier sur le boîtier") { pickFile() }
        fBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(Ui.text(context, "Mets d'abord le fichier .m3u sur le boîtier (par exemple dans « Téléchargements »), puis choisis-le ici.", 16f, Ui.MUTED))
            addView(pick, LinearLayout.LayoutParams(-1, -2).apply { topMargin = Ui.dp(context, 14f) })
        }

        lateinit var connect: android.widget.Button
        connect = Ui.button(this, "Connecter", Ui.ACCENT, Ui.BG) {
            if (mode == "file") { pickFile(); return@button }
            val isX = mode == "xtream"
            val s = server.text.toString().trim(); val u = user.text.toString().trim()
            val p = pass.text.toString().trim(); val m = m3u.text.toString().trim()
            saveDraft()
            if (isX && (s.isEmpty() || u.isEmpty() || p.isEmpty())) { status.text = "Remplis les 3 cases."; return@button }
            if (!isX && m.isEmpty()) { status.text = "Colle le lien M3U."; return@button }

            connect.isEnabled = false
            status.setTextColor(Ui.MUTED)
            status.text = "Connexion et chargement des chaînes…"
            val t0 = SystemClock.elapsedRealtime()
            thread {
                try {
                    val list = if (isX) SourceLoader.loadXtream(s, u, p) else SourceLoader.loadM3u(m)
                    Store.save(this, list)
                    prefs.edit().putString("type", if (isX) "xtream" else "m3u")
                        .putString("server", s).putString("user", u).putString("pass", p).putString("m3u", m)
                        .putLong("loaded_at", System.currentTimeMillis())
                        .putString("epg_url", if (isX) "" else SourceLoader.lastEpgUrl).apply()
                    Epg.clear(this)
                    val secs = (SystemClock.elapsedRealtime() - t0) / 1000.0
                    runOnUiThread {
                        status.text = String.format("%,d chaînes chargées en %.1f s", list.size, secs)
                        setResult(RESULT_OK)
                        status.postDelayed({ finish() }, 1200)
                    }
                } catch (e: Exception) {
                    runOnUiThread {
                        connect.isEnabled = true
                        status.setTextColor(android.graphics.Color.parseColor("#FF8A80"))
                        status.text = "Échec : ${e.message ?: e.javaClass.simpleName}"
                    }
                }
            }
        }

        val actions = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(connect)
            addView(status, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = Ui.dp(context, 18f) })
        }

        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(title); addView(sub); addView(tabs)
            addView(xBox, lp(Ui.dp(context, 22f))); addView(mBox, lp(Ui.dp(context, 22f))); addView(fBox, lp(Ui.dp(context, 22f)))
            addView(actions, lp(Ui.dp(context, 26f)))
        }
        setContentView(LinearLayout(this).apply {
            gravity = Gravity.CENTER
            setBackgroundColor(Ui.BG)
            addView(column, LinearLayout.LayoutParams(Ui.dp(context, 640f), -2))
        })
        saveDraft = {
            prefs.edit().putString("server", server.text.toString().trim()).putString("user", user.text.toString().trim())
                .putString("pass", pass.text.toString().trim()).putString("m3u", m3u.text.toString().trim()).apply()
        }
        setMode(mode)
        when (mode) { "xtream" -> server.requestFocus(); "m3u" -> m3u.requestFocus(); else -> pick.requestFocus() }

    }

    private fun setMode(m: String) {
        mode = m
        xBox.visibility = if (m == "xtream") View.VISIBLE else View.GONE
        mBox.visibility = if (m == "m3u") View.VISIBLE else View.GONE
        fBox.visibility = if (m == "file") View.VISIBLE else View.GONE
        tint(tabX, m == "xtream"); tint(tabM, m == "m3u"); tint(tabF, m == "file")
    }

    // Ouvre le sélecteur de fichiers d'Android (ou le gestionnaire de fichiers du boîtier)
    private fun pickFile() {
        val open = android.content.Intent(android.content.Intent.ACTION_OPEN_DOCUMENT)
            .addCategory(android.content.Intent.CATEGORY_OPENABLE).setType("*/*")
        val get = android.content.Intent(android.content.Intent.ACTION_GET_CONTENT)
            .addCategory(android.content.Intent.CATEGORY_OPENABLE).setType("*/*")
        for (i in listOf(open, get)) {
            try { startActivityForResult(i, PICK); return } catch (_: android.content.ActivityNotFoundException) {}
        }
        status.setTextColor(android.graphics.Color.parseColor("#FF8A80"))
        status.text = "Aucun gestionnaire de fichiers sur le boîtier. Installe-en un (ex. « File Commander ») puis réessaie."
    }

    @Deprecated("API simple suffisante ici")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: android.content.Intent?) {
        val uri = data?.data
        if (requestCode != PICK || resultCode != RESULT_OK || uri == null) return
        status.setTextColor(Ui.MUTED)
        status.text = "Lecture du fichier…"
        val t0 = SystemClock.elapsedRealtime()
        thread {
            try {
                // Copie locale, puis lecture de la copie
                val copy = Store.importedFile(this)
                contentResolver.openInputStream(uri)!!.use { input -> copy.outputStream().use { input.copyTo(it) } }
                val list = SourceLoader.parseM3u(copy.inputStream())
                Store.save(this, list)
                Store.prefs(this).edit().putString("type", "file")
                    .putString("epg_url", SourceLoader.lastEpgUrl)
                    .putLong("loaded_at", System.currentTimeMillis()).apply()
                Epg.clear(this)
                val secs = (SystemClock.elapsedRealtime() - t0) / 1000.0
                runOnUiThread {
                    status.text = String.format("%,d chaînes chargées en %.1f s", list.size, secs)
                    setResult(RESULT_OK)
                    status.postDelayed({ finish() }, 1200)
                }
            } catch (e: Exception) {
                runOnUiThread {
                    status.setTextColor(android.graphics.Color.parseColor("#FF8A80"))
                    status.text = "Échec : ${e.message ?: "fichier illisible"}"
                }
            }
        }
    }

    companion object { private const val PICK = 7 }

    private fun tint(b: android.widget.Button, on: Boolean) {
        (b.background as android.graphics.drawable.GradientDrawable).setColor(if (on) Ui.SURFACE2 else Ui.SURFACE)
        b.setTextColor(if (on) Ui.TEXT else Ui.MUTED)
    }

    private fun lp(top: Int) = LinearLayout.LayoutParams(-1, -2).apply { topMargin = top }
}
