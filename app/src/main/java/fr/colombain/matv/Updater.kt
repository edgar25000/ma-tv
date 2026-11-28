package fr.colombain.matv

import android.app.Activity
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.provider.Settings
import org.json.JSONObject

// Mise à jour depuis GitHub : vérifie la dernière version, la télécharge et lance l'installation
object Updater {
    private const val API = "https://api.github.com/repos/edgar25000/ma-tv/releases/latest"

    private const val LATEST_PAGE = "https://github.com/edgar25000/ma-tv/releases/latest"

    /** Renvoie (numéro de version, lien du fichier) de la dernière version, ou null. */
    fun latest(): Pair<Int, String>? = try { latestFromApi() } catch (e: Exception) { latestFromPage() }

    /**
     * Méthode de secours (sans l'API GitHub, limitée en nombre d'appels) :
     * la page « latest » redirige vers « …/tag/vNN », ce qui donne le numéro.
     */
    private fun latestFromPage(): Pair<Int, String>? {
        var url = LATEST_PAGE
        repeat(5) {
            val c = java.net.URL(url).openConnection() as java.net.HttpURLConnection
            c.instanceFollowRedirects = false
            c.connectTimeout = 10_000; c.readTimeout = 10_000
            c.setRequestProperty("User-Agent", "MaTV/1.0")
            val loc = c.getHeaderField("Location"); c.disconnect()
            if (loc == null) return null
            val tag = Regex("/tag/v(\\d+)").find(loc)?.groupValues?.get(1)?.toIntOrNull()
            if (tag != null) return tag to "https://github.com/edgar25000/ma-tv/releases/download/v$tag/ma-tv.apk"
            url = java.net.URL(java.net.URL(url), loc).toString()
        }
        return null
    }

    private fun latestFromApi(): Pair<Int, String>? {
        val json = JSONObject(SourceLoader.get(API).bufferedReader().use { it.readText() })
        val num = json.optString("tag_name").removePrefix("v").toIntOrNull() ?: return null
        val assets = json.optJSONArray("assets") ?: return null
        for (i in 0 until assets.length()) {
            val a = assets.getJSONObject(i)
            if (a.optString("name").endsWith(".apk")) return num to a.getString("browser_download_url")
        }
        return null
    }

    fun currentVersion(c: Context): Int {
        val info = c.packageManager.getPackageInfo(c.packageName, 0)
        return if (Build.VERSION.SDK_INT >= 28) info.longVersionCode.toInt() else @Suppress("DEPRECATION") info.versionCode
    }

    /** Android doit autoriser Ma TV à installer des applis ; sinon on ouvre le bon réglage. */
    fun ensurePermission(a: Activity): Boolean {
        if (Build.VERSION.SDK_INT < 26 || a.packageManager.canRequestPackageInstalls()) return true
        try {
            a.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${a.packageName}")))
        } catch (e: Exception) {
            a.startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS))
        }
        return false
    }

    /** Télécharge et installe (bloquant : hors fil principal). */
    fun downloadAndInstall(c: Context, url: String) {
        val installer = c.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
        val id = installer.createSession(params)
        installer.openSession(id).use { s ->
            SourceLoader.get(url).use { input ->
                s.openWrite("ma-tv.apk", 0, -1).use { out ->
                    input.copyTo(out, 64 * 1024)
                    s.fsync(out)
                }
            }
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
            val pi = PendingIntent.getBroadcast(c, id, Intent(c, InstallReceiver::class.java), flags)
            s.commit(pi.intentSender)
        }
    }
}

// Reçoit la réponse d'Android pendant l'installation et affiche l'écran de confirmation
class InstallReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, intent: Intent) {
        when (val st = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, -99)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                @Suppress("DEPRECATION")
                val confirm = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT) ?: return
                c.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            PackageInstaller.STATUS_SUCCESS -> {}
            else -> {
                val msg = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE) ?: "code $st"
                android.widget.Toast.makeText(c, "Installation refusée : $msg", android.widget.Toast.LENGTH_LONG).show()
            }
        }
    }
}
