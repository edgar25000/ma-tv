package fr.colombain.matv

import android.content.Context
import java.io.File

data class Channel(val group: String, val name: String, val url: String, val epgId: String, val logo: String)

// Enregistrement local des chaînes : un fichier texte simple, très rapide à relire au démarrage
object Store {
    private fun file(c: Context) = File(c.filesDir, "channels.tsv")

    fun save(c: Context, list: List<Channel>) {
        val tmp = File(c.filesDir, "channels.tmp")
        tmp.bufferedWriter().use { w ->
            for (ch in list) {
                w.append(clean(ch.group)).append('\t').append(clean(ch.name)).append('\t')
                    .append(clean(ch.url)).append('\t').append(clean(ch.epgId)).append('\t')
                    .append(clean(ch.logo)).append('\n')
            }
        }
        tmp.renameTo(file(c))
    }

    fun load(c: Context): List<Channel> {
        val f = file(c)
        if (!f.exists()) return emptyList()
        val out = ArrayList<Channel>(4096)
        f.bufferedReader().useLines { lines ->
            for (line in lines) {
                val p = line.split('\t')
                if (p.size >= 3) out.add(Channel(p[0], p[1], p[2], p.getOrElse(3) { "" }, p.getOrElse(4) { "" }))
            }
        }
        return out
    }

    fun clear(c: Context) { file(c).delete() }

    /** Copie locale du fichier M3U importé (pour pouvoir le relire). */
    fun importedFile(c: Context) = File(c.filesDir, "source.m3u")

    private fun clean(s: String) = s.replace('\t', ' ').replace('\n', ' ').replace('\r', ' ')

    // Identifiants de la source (restent uniquement sur le boîtier)
    fun prefs(c: Context) = c.getSharedPreferences("matv", Context.MODE_PRIVATE)
}
