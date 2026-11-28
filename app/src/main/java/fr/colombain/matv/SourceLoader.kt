package fr.colombain.matv

import android.util.JsonReader
import android.util.JsonToken
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

// Téléchargement de la liste des chaînes (Xtream ou M3U) — à appeler hors du fil principal
object SourceLoader {

    fun normalizeServer(raw: String): String {
        var s = raw.trim().trimEnd('/')
        if (!s.startsWith("http://") && !s.startsWith("https://")) s = "http://$s"
        return s
    }

    fun loadXtream(serverRaw: String, user: String, pass: String): List<Channel> {
        val server = normalizeServer(serverRaw)
        val u = URLEncoder.encode(user, "UTF-8")
        val p = URLEncoder.encode(pass, "UTF-8")
        val base = "$server/player_api.php?username=$u&password=$p"

        // 1. Vérifie les identifiants
        val auth = get(base).bufferedReader().use { it.readText() }
        if (auth.contains("\"auth\":0") || !auth.contains("user_info")) {
            throw IllegalStateException("Identifiants refusés par le serveur")
        }

        // 2. Catégories
        val cats = HashMap<String, String>()
        JsonReader(InputStreamReader(get("$base&action=get_live_categories"), "UTF-8")).use { r ->
            r.beginArray()
            while (r.hasNext()) {
                var id = ""; var name = ""
                r.beginObject()
                while (r.hasNext()) {
                    when (r.nextName()) {
                        "category_id" -> id = str(r)
                        "category_name" -> name = str(r)
                        else -> r.skipValue()
                    }
                }
                r.endObject()
                cats[id] = name
            }
            r.endArray()
        }

        // 3. Chaînes en direct
        val out = ArrayList<Channel>(4096)
        JsonReader(InputStreamReader(get("$base&action=get_live_streams"), "UTF-8")).use { r ->
            r.beginArray()
            while (r.hasNext()) {
                var id = ""; var name = ""; var cat = ""; var epg = ""; var logo = ""
                r.beginObject()
                while (r.hasNext()) {
                    when (r.nextName()) {
                        "stream_id" -> id = str(r)
                        "name" -> name = str(r)
                        "category_id" -> cat = str(r)
                        "epg_channel_id" -> epg = str(r)
                        "stream_icon" -> logo = str(r)
                        else -> r.skipValue()
                    }
                }
                r.endObject()
                if (id.isNotEmpty()) {
                    out.add(Channel(cats[cat] ?: "Autres", name.trim(), "$server/live/$user/$pass/$id.ts", epg, logo))
                }
            }
            r.endArray()
        }

        // 4. Films (vidéo à la demande) — facultatif : certains abonnements n'en ont pas
        try {
            val vcats = HashMap<String, String>()
            JsonReader(InputStreamReader(get("$base&action=get_vod_categories"), "UTF-8")).use { r ->
                r.beginArray()
                while (r.hasNext()) {
                    var id = ""; var name = ""
                    r.beginObject()
                    while (r.hasNext()) when (r.nextName()) {
                        "category_id" -> id = str(r); "category_name" -> name = str(r); else -> r.skipValue()
                    }
                    r.endObject()
                    vcats[id] = name
                }
                r.endArray()
            }
            JsonReader(InputStreamReader(get("$base&action=get_vod_streams"), "UTF-8")).use { r ->
                r.beginArray()
                while (r.hasNext()) {
                    var id = ""; var name = ""; var cat = ""; var logo = ""; var ext = "mp4"
                    r.beginObject()
                    while (r.hasNext()) when (r.nextName()) {
                        "stream_id" -> id = str(r); "name" -> name = str(r); "category_id" -> cat = str(r)
                        "stream_icon" -> logo = str(r); "container_extension" -> ext = str(r).ifEmpty { "mp4" }
                        else -> r.skipValue()
                    }
                    r.endObject()
                    if (id.isNotEmpty()) out.add(Channel(vcats[cat] ?: "Films", name.trim(), "$server/movie/$user/$pass/$id.$ext", "", logo))
                }
                r.endArray()
            }
        } catch (_: Exception) { }

        // 5. Séries (la liste des épisodes est chargée à l'ouverture d'une série)
        try {
            val scats = HashMap<String, String>()
            JsonReader(InputStreamReader(get("$base&action=get_series_categories"), "UTF-8")).use { r ->
                r.beginArray()
                while (r.hasNext()) {
                    var id = ""; var name = ""
                    r.beginObject()
                    while (r.hasNext()) when (r.nextName()) {
                        "category_id" -> id = str(r); "category_name" -> name = str(r); else -> r.skipValue()
                    }
                    r.endObject()
                    scats[id] = name
                }
                r.endArray()
            }
            JsonReader(InputStreamReader(get("$base&action=get_series"), "UTF-8")).use { r ->
                r.beginArray()
                while (r.hasNext()) {
                    var id = ""; var name = ""; var cat = ""; var cover = ""
                    r.beginObject()
                    while (r.hasNext()) when (r.nextName()) {
                        "series_id" -> id = str(r); "name" -> name = str(r); "category_id" -> cat = str(r)
                        "cover" -> cover = str(r); else -> r.skipValue()
                    }
                    r.endObject()
                    if (id.isNotEmpty()) out.add(Channel(scats[cat] ?: "Séries", name.trim(), Vod.XTREAM_SERIES + id, "", cover))
                }
                r.endArray()
            }
        } catch (_: Exception) { }
        return out
    }

    /** Épisodes d'une série Xtream (bloquant). */
    fun xtreamEpisodes(c: android.content.Context, seriesId: String): List<Channel> {
        val p = Store.prefs(c)
        val server = normalizeServer(p.getString("server", "")!!)
        val user = p.getString("user", "")!!; val pass = p.getString("pass", "")!!
        val u = URLEncoder.encode(user, "UTF-8"); val w = URLEncoder.encode(pass, "UTF-8")
        val json = org.json.JSONObject(get("$server/player_api.php?username=$u&password=$w&action=get_series_info&series_id=$seriesId")
            .bufferedReader().use { it.readText() })
        val eps = json.optJSONObject("episodes") ?: return emptyList()
        val out = ArrayList<Channel>()
        for (season in eps.keys()) {
            val arr = eps.optJSONArray(season) ?: continue
            for (i in 0 until arr.length()) {
                val e = arr.getJSONObject(i)
                val id = e.optString("id"); if (id.isEmpty()) continue
                val sn = e.optString("season", season).toIntOrNull() ?: 0
                val en = e.optString("episode_num").toIntOrNull() ?: (i + 1)
                val ext = e.optString("container_extension").ifEmpty { "mp4" }
                val title = e.optString("title").ifEmpty { "Épisode $en" }
                out.add(Channel("Saison $sn", String.format("S%02d E%02d · %s", sn, en, title), "$server/series/$user/$pass/$id.$ext", "", ""))
            }
        }
        return out.sortedWith(compareBy({ Vod.numbers(it.name).first }, { Vod.numbers(it.name).second }))
    }

    /** Lien du guide trouvé dans l'en-tête de la dernière playlist M3U (url-tvg / x-tvg-url). */
    @Volatile var lastEpgUrl: String = ""

    const val FREEBOX = "http://mafreebox.freebox.fr/freeboxtv/playlist.m3u"
    /** Playlist de test : uniquement des flux gratuits diffusés par les chaînes elles-mêmes. */
    const val TEST_PLAYLIST = "https://raw.githubusercontent.com/edgar25000/ma-tv/main/playlists/legale.m3u"

    fun loadM3u(urlRaw: String): List<Channel> {
        val list = parseM3u(get(urlRaw.trim()))
        return if (list.any { it.url.contains("mafreebox.freebox.fr") }) cleanFreebox(list) else list
    }

    /**
     * La playlist Freebox propose chaque chaîne en plusieurs versions (auto, HD, bas débit, TNT…).
     * On garde une seule version par chaîne (de préférence « auto ») et un nom propre : « 2 - France 2 (auto) » → « France 2 ».
     */
    fun cleanFreebox(list: List<Channel>): List<Channel> {
        fun rank(n: String) = when {
            n.contains("(auto)", true) -> 0
            n.contains("HD", false) && !n.contains("TNT") -> 1
            n.contains("(standard)", true) -> 2
            n.contains("TNT") -> 4
            else -> 3
        }
        val byNumber = LinkedHashMap<String, Channel>()
        for (ch in list) {
            val num = Regex("^(\\d+)\\s*-").find(ch.name)?.groupValues?.get(1) ?: ch.name
            val best = byNumber[num]
            if (best == null || rank(ch.name) < rank(best.name)) byNumber[num] = ch
        }
        return byNumber.values.map { ch ->
            val clean = ch.name.replace(Regex("^\\d+\\s*-\\s*"), "").replace(Regex("\\s*\\(.*?\\)"), "")
                .replace(Regex("\\s+HD$"), "").trim()
            ch.copy(name = clean, group = if (ch.group == "Autres") "Freebox TV" else ch.group)
        }
    }

    /** Lit une playlist M3U depuis n'importe quelle source (lien ou fichier). */
    fun parseM3u(stream: InputStream): List<Channel> {
        val out = ArrayList<Channel>(4096)
        lastEpgUrl = ""
        BufferedReader(InputStreamReader(stream, "UTF-8")).use { r ->
            var name = ""; var group = "Autres"; var epg = ""; var logo = ""
            var pending = false
            while (true) {
                val line = r.readLine()?.trim() ?: break
                if (line.isEmpty()) continue
                if (line.startsWith("#EXTM3U")) {
                    lastEpgUrl = attr(line, "url-tvg").ifEmpty { attr(line, "x-tvg-url") }.split(',').first().trim()
                } else if (line.startsWith("#EXTINF")) {
                    name = line.substringAfterLast(',').trim()
                    group = attr(line, "group-title").ifEmpty { "Autres" }
                    epg = attr(line, "tvg-id")
                    logo = attr(line, "tvg-logo")
                    if (name.isEmpty()) name = attr(line, "tvg-name")
                    pending = true
                } else if (line.startsWith("#EXTGRP:")) {
                    group = line.removePrefix("#EXTGRP:").trim()
                } else if (!line.startsWith("#") && pending) {
                    out.add(Channel(group, name, line, epg, logo))
                    pending = false
                }
            }
        }
        if (out.isEmpty()) throw IllegalStateException("Aucune chaîne trouvée dans ce lien")
        return out
    }

    private fun attr(line: String, key: String): String {
        val i = line.indexOf("$key=\"")
        if (i < 0) return ""
        val start = i + key.length + 2
        val end = line.indexOf('"', start)
        return if (end > start) line.substring(start, end).trim() else ""
    }

    private fun str(r: JsonReader): String = when (r.peek()) {
        JsonToken.NULL -> { r.nextNull(); "" }
        JsonToken.STRING, JsonToken.NUMBER -> r.nextString()
        JsonToken.BOOLEAN -> r.nextBoolean().toString()
        else -> { r.skipValue(); "" }
    }

    fun get(url: String, redirects: Int = 5): InputStream {
        return try {
            getStandard(url, redirects)
        } catch (e: java.io.IOException) {
            // Certains petits serveurs (dont celui de la Freebox) ferment la connexion
            // d'une façon que le client standard d'Android n'aime pas : on réessaie en HTTP simple.
            if (url.startsWith("http://")) rawGet(url, redirects) else throw e
        }
    }

    private fun getStandard(url: String, redirects: Int): InputStream {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 10_000
        c.readTimeout = 30_000
        c.instanceFollowRedirects = false
        c.setRequestProperty("User-Agent", "MaTV/1.0")
        c.setRequestProperty("Connection", "close")
        c.setRequestProperty("Accept-Encoding", "identity")
        val code = c.responseCode
        if (code in 300..399 && redirects > 0) {
            val loc = c.getHeaderField("Location") ?: throw IllegalStateException("Redirection sans adresse")
            c.disconnect()
            return get(URL(URL(url), loc).toString(), redirects - 1)
        }
        if (code !in 200..299) throw IllegalStateException("Le serveur répond : erreur $code")
        return c.inputStream
    }

    /** Requête HTTP/1.0 minimale, lue directement sur la connexion réseau. */
    private fun rawGet(url: String, redirects: Int): InputStream {
        val u = URL(url)
        val port = if (u.port > 0) u.port else 80
        val sock = java.net.Socket()
        sock.connect(java.net.InetSocketAddress(u.host, port), 10_000)
        sock.soTimeout = 30_000
        val path = (u.path.ifEmpty { "/" }) + (u.query?.let { "?$it" } ?: "")
        sock.getOutputStream().apply {
            write("GET $path HTTP/1.0\r\nHost: ${u.host}\r\nUser-Agent: MaTV/1.0\r\nAccept: */*\r\nConnection: close\r\n\r\n".toByteArray())
            flush()
        }
        val input = java.io.BufferedInputStream(sock.getInputStream(), 64 * 1024)
        fun line(): String {
            val sb = StringBuilder()
            while (true) {
                val c = input.read()
                if (c < 0 || c == '\n'.code) return sb.toString().trimEnd('\r')
                sb.append(c.toChar())
            }
        }
        val status = line()
        val code = status.split(' ').getOrNull(1)?.toIntOrNull()
        var location: String? = null
        while (true) {
            val h = line()
            if (h.isEmpty()) break
            if (h.lowercase().startsWith("location:")) location = h.substringAfter(':').trim()
        }
        if (code == null) {
            // Pas d'en-tête HTTP : le serveur envoie directement le contenu
            sock.close()
            throw IllegalStateException("Réponse inattendue du serveur")
        }
        if (code in 300..399 && location != null && redirects > 0) {
            sock.close()
            return get(URL(u, location).toString(), redirects - 1)
        }
        if (code !in 200..299) { sock.close(); throw IllegalStateException("Le serveur répond : erreur $code") }
        return object : java.io.FilterInputStream(input) {
            override fun close() { try { super.close() } finally { sock.close() } }
        }
    }
}
