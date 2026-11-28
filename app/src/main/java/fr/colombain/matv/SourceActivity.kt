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

    private var xtream = true
    private lateinit var xBox: LinearLayout
    private lateinit var mBox: LinearLayout
    private lateinit var tabX: android.widget.Button
    private lateinit var tabM: android.widget.Button
    private lateinit var status: TextView
    private var remote: RemoteForm? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = Store.prefs(this)
        xtream = prefs.getString("type", "xtream") == "xtream"
        val gap = Ui.dp(this, 14f)

        val title = Ui.text(this, "Ajouter une source", 30f)
        val sub = Ui.text(this, "Une seule fois. L'appli s'occupe du reste.", 16f, Ui.MUTED).apply {
            setPadding(0, Ui.dp(context, 6f), 0, Ui.dp(context, 22f))
        }

        tabX = Ui.button(this, "Xtream") { setMode(true) }
        tabM = Ui.button(this, "Lien M3U") { setMode(false) }
        val tabs = LinearLayout(this).apply {
            addView(tabX, LinearLayout.LayoutParams(0, -2, 1f))
            addView(tabM, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = Ui.dp(context, 10f) })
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
        mBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(m3u)
        }

        status = Ui.text(this, "", 16f, Ui.MUTED)

        // Saisie depuis le Mac ou le téléphone (même Wi-Fi)
        val ips = RemoteForm.localIps()
        val remoteHint = Ui.text(this,
            if (ips.isNotEmpty()) "Plus simple : sur ton Mac ou téléphone (même Wi-Fi), ouvre  " +
                ips.take(3).joinToString("   ou   ") { "http://$it:8765" }
            else "Saisie à distance indisponible (boîtier non connecté au réseau).", 16f, Ui.ACCENT)

        lateinit var connect: android.widget.Button
        connect = Ui.button(this, "Connecter", Ui.ACCENT, Ui.BG) {
            val isX = xtream
            val s = server.text.toString().trim(); val u = user.text.toString().trim()
            val p = pass.text.toString().trim(); val m = m3u.text.toString().trim()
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
            addView(xBox, lp(Ui.dp(context, 22f))); addView(mBox, lp(Ui.dp(context, 22f)))
            addView(actions, lp(Ui.dp(context, 26f)))
            addView(remoteHint, lp(Ui.dp(context, 28f)))
        }
        setContentView(LinearLayout(this).apply {
            gravity = Gravity.CENTER
            setBackgroundColor(Ui.BG)
            addView(column, LinearLayout.LayoutParams(Ui.dp(context, 640f), -2))
        })
        setMode(xtream)
        (if (xtream) server else m3u).requestFocus()

        remote = RemoteForm { f ->
            runOnUiThread {
                val m = f["m3u"].orEmpty().trim()
                if (m.isNotEmpty()) {
                    m3u.setText(m); setMode(false)
                } else {
                    server.setText(f["server"].orEmpty().trim()); user.setText(f["user"].orEmpty().trim())
                    pass.setText(f["pass"].orEmpty().trim()); setMode(true)
                }
                status.text = "Reçu depuis ton Mac / téléphone…"
                connect.performClick()
            }
        }.also { it.start() }
    }

    override fun onDestroy() {
        remote?.stop()
        super.onDestroy()
    }

    private fun setMode(x: Boolean) {
        xtream = x
        xBox.visibility = if (x) View.VISIBLE else View.GONE
        mBox.visibility = if (x) View.GONE else View.VISIBLE
        tint(tabX, x); tint(tabM, !x)
    }

    private fun tint(b: android.widget.Button, on: Boolean) {
        (b.background as android.graphics.drawable.GradientDrawable).setColor(if (on) Ui.SURFACE2 else Ui.SURFACE)
        b.setTextColor(if (on) Ui.TEXT else Ui.MUTED)
    }

    private fun lp(top: Int) = LinearLayout.LayoutParams(-1, -2).apply { topMargin = top }
}
