package fr.colombain.matv

import android.content.Context
import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.io.BufferedInputStream
import java.io.File
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.zip.GZIPInputStream

data class Prog(val start: Long, val stop: Long, val title: String)

// Module 6 : guide des programmes (format XMLTV), téléchargé 1×/jour, gardé seulement pour nos chaînes
object Epg {
    const val DEMO_URL = "https://xmltvfr.fr/xmltv/xmltv_tnt.xml"
    private const val MAX_AGE = 20L * 3600 * 1000

    private fun file(c: Context) = File(c.filesDir, "epg.tsv")
    @Volatile private var cache: Map<String, List<Prog>> = emptyMap()

    /** Lien du guide selon la source : démo, lien fourni par la playlist, ou serveur Xtream. */
    fun url(c: Context, demo: Boolean): String? {
        if (demo) return DEMO_URL
        val p = Store.prefs(c)
        p.getString("epg_url", null)?.takeIf { it.isNotBlank() }?.let { return it }
        if (p.getString("m3u", "")!!.contains("mafreebox.freebox.fr") && p.getString("type", null) == "m3u") return DEMO_URL
        if (p.getString("type", null) == "xtream") {
            val s = SourceLoader.normalizeServer(p.getString("server", "")!!)
            val u = java.net.URLEncoder.encode(p.getString("user", "")!!, "UTF-8")
            val w = java.net.URLEncoder.encode(p.getString("pass", "")!!, "UTF-8")
            return "$s/xmltv.php?username=$u&password=$w"
        }
        return null
    }

    fun needsUpdate(c: Context, url: String): Boolean {
        val f = file(c)
        val p = Store.prefs(c)
        return !f.exists() || System.currentTimeMillis() - f.lastModified() > MAX_AGE || p.getString("epg_from", "") != url
    }

    /** Clé de comparaison d'un nom de chaîne : « BFM TV HD » → « bfmtv ». */
    fun key(name: String): String {
        var k = Favorites.fold(name).replace(Regex("^[a-z]{2}\\s*[:|]\\s*"), "")
            .replace(Regex("^\\d+\\s*-\\s*"), "").replace(Regex("\\(.*?\\)"), "")
        k = k.replace(Regex("\\b(hd|fhd|uhd|4k|sd|hevc|h265|fr|france)\\b"), "")
        return k.replace(Regex("[^a-z0-9]"), "")
    }

    /** Télécharge et filtre le guide (bloquant : hors fil principal). Renvoie le nombre de chaînes couvertes. */
    fun update(c: Context, channels: List<Channel>, url: String): Int {
        val byEpgId = HashMap<String, MutableList<String>>()
        val byName = HashMap<String, MutableList<String>>()
        for (ch in channels) {
            if (ch.epgId.isNotBlank()) byEpgId.getOrPut(ch.epgId.lowercase()) { ArrayList() }.add(ch.url)
            byName.getOrPut(key(ch.name)) { ArrayList() }.add(ch.url)
        }
        val now = System.currentTimeMillis()
        val from = now - 3600_000
        val until = now + 30 * 3600_000L
        val idToUrls = HashMap<String, List<String>>()
        val out = HashMap<String, MutableList<Prog>>()

        open(SourceLoader.get(url)).use { input ->
            val x = Xml.newPullParser()
            x.setInput(input, null)
            var ev = x.eventType
            while (ev != XmlPullParser.END_DOCUMENT) {
                if (ev == XmlPullParser.START_TAG) when (x.name) {
                    "channel" -> {
                        val id = x.getAttributeValue(null, "id") ?: ""
                        val names = ArrayList<String>()
                        while (!(x.next() == XmlPullParser.END_TAG && x.name == "channel")) {
                            if (x.eventType == XmlPullParser.START_TAG && x.name == "display-name") names.add(x.nextText())
                        }
                        val urls = LinkedHashSet<String>()
                        byEpgId[id.lowercase()]?.let { urls.addAll(it) }
                        for (n in names + id) byName[key(n)]?.let { urls.addAll(it) }
                        if (urls.isNotEmpty()) idToUrls[id] = urls.toList()
                    }
                    "programme" -> {
                        val id = x.getAttributeValue(null, "channel") ?: ""
                        val urls = idToUrls[id] ?: byEpgId[id.lowercase()]
                        if (urls != null) {
                            val start = time(x.getAttributeValue(null, "start"))
                            val stop = time(x.getAttributeValue(null, "stop"))
                            var title = ""
                            while (!(x.next() == XmlPullParser.END_TAG && x.name == "programme")) {
                                if (x.eventType == XmlPullParser.START_TAG && x.name == "title" && title.isEmpty()) title = x.nextText().trim()
                            }
                            if (stop > from && start < until && title.isNotEmpty()) {
                                for (u in urls) out.getOrPut(u) { ArrayList() }.add(Prog(start, stop, title))
                            }
                        }
                    }
                }
                ev = x.next()
            }
        }

        val tmp = File(c.filesDir, "epg.tmp")
        tmp.bufferedWriter().use { w ->
            for ((u, list) in out) for (p in list.sortedBy { it.start }) {
                w.append(u).append('\t').append(p.start.toString()).append('\t').append(p.stop.toString())
                    .append('\t').append(p.title.replace('\t', ' ').replace('\n', ' ')).append('\n')
            }
        }
        tmp.renameTo(file(c))
        Store.prefs(c).edit().putString("epg_from", url).apply()
        cache = out.mapValues { (_, v) -> v.sortedBy { it.start } }
        return out.size
    }

    /** Relit le guide enregistré sur le boîtier. */
    fun load(c: Context) {
        val f = file(c)
        if (!f.exists()) { cache = emptyMap(); return }
        val m = HashMap<String, MutableList<Prog>>()
        f.bufferedReader().useLines { lines ->
            for (l in lines) {
                val p = l.split('\t')
                if (p.size >= 4) m.getOrPut(p[0]) { ArrayList() }.add(Prog(p[1].toLong(), p[2].toLong(), p[3]))
            }
        }
        cache = m
    }

    fun clear(c: Context) { file(c).delete(); cache = emptyMap() }

    /** Programme en cours et suivant pour une chaîne. */
    fun nowNext(url: String, now: Long = System.currentTimeMillis()): Pair<Prog?, Prog?> {
        val l = cache[url] ?: return null to null
        val i = l.indexOfFirst { it.stop > now }
        if (i < 0) return null to null
        val cur = l[i].takeIf { it.start <= now }
        val next = if (cur != null) l.getOrNull(i + 1) else l[i]
        return cur to next
    }

    fun hhmm(t: Long): String = SimpleDateFormat("HH:mm", Locale.FRANCE).format(java.util.Date(t))

    private val fmtZ = ThreadLocal.withInitial { SimpleDateFormat("yyyyMMddHHmmss Z", Locale.US) }
    private val fmt = ThreadLocal.withInitial { SimpleDateFormat("yyyyMMddHHmmss", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") } }

    private fun time(s: String?): Long {
        if (s == null) return 0
        return try { fmtZ.get()!!.parse(s.trim())!!.time } catch (e: Exception) {
            try { fmt.get()!!.parse(s.trim().take(14))!!.time } catch (e2: Exception) { 0 }
        }
    }

    /** Décompresse automatiquement si le fichier est en .gz. */
    private fun open(raw: InputStream): InputStream {
        val b = BufferedInputStream(raw, 64 * 1024)
        b.mark(2)
        val m1 = b.read(); val m2 = b.read()
        b.reset()
        return if (m1 == 0x1f && m2 == 0x8b) GZIPInputStream(b, 64 * 1024) else b
    }
}
