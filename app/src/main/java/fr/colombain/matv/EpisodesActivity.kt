package fr.colombain.matv

import android.content.Intent
import kotlin.concurrent.thread

// Épisodes d'une série, classés par saison ; lecture avec reprise
class EpisodesActivity : BrowseActivity() {
    override val screenTitle: String get() = show?.name ?: "Série"
    override val allLabel = "Tous les épisodes"
    override val posterShape = false

    override fun loadItems(): List<Item> {
        val s = show ?: return emptyList()
        if (s.xtreamId != null && s.episodes.isEmpty()) {
            // Série Xtream : on charge les épisodes maintenant
            status.text = "Chargement des épisodes…"
            thread {
                val eps = try { SourceLoader.xtreamEpisodes(this, s.xtreamId) } catch (e: Exception) { null }
                runOnUiThread {
                    if (eps == null) { status.text = "Impossible de charger les épisodes."; return@runOnUiThread }
                    status.text = ""
                    showItems(eps.map { toItem(it, it.group) })
                }
            }
            return emptyList()
        }
        return s.episodes.map { ch ->
            val (sn, _) = Vod.numbers(ch.name)
            toItem(ch, if (sn > 0) "Saison $sn" else "Épisodes")
        }
    }

    private fun toItem(ch: Channel, group: String) = Item(ch.name, group, ch.logo.ifBlank { show?.image ?: "" }, group, ch)

    override fun subtitle(item: Item): String {
        val ch = item.payload as Channel
        val pos = Store.prefs(this).getLong("pos:${ch.url}", 0L)
        return if (pos > 30_000) "${item.sub}  ·  reprise à ${pos / 60_000} min" else item.sub
    }

    override fun open(item: Item) {
        startActivity(Intent(this, MovieActivity::class.java).putExtra("url", (item.payload as Channel).url))
    }

    companion object { var show: Show? = null }
}
