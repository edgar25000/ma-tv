package fr.colombain.matv

import android.content.Intent

/** Une série : soit ses épisodes (M3U), soit un identifiant Xtream à charger à l'ouverture. */
class Show(val name: String, val group: String, val image: String, val episodes: List<Channel>, val xtreamId: String?)

// Rubrique Séries : la liste des séries, regroupées par nom
class SeriesActivity : BrowseActivity() {
    override val screenTitle = "Séries"
    override val allLabel = "Toutes les séries"

    override fun loadItems(): List<Item> {
        val shows = LinkedHashMap<String, MutableList<Channel>>()
        val stubs = ArrayList<Show>()
        for (ch in Session.series) {
            if (ch.url.startsWith(Vod.XTREAM_SERIES)) {
                stubs.add(Show(ch.name, ch.group, ch.logo, emptyList(), ch.url.removePrefix(Vod.XTREAM_SERIES)))
            } else shows.getOrPut(Vod.showName(ch)) { ArrayList() }.add(ch)
        }
        val fromM3u = shows.map { (name, eps) ->
            Show(name, eps.first().group, eps.firstOrNull { it.logo.isNotBlank() }?.logo ?: "",
                eps.sortedWith(compareBy({ Vod.numbers(it.name).first }, { Vod.numbers(it.name).second })), null)
        }
        return (fromM3u + stubs).map { s ->
            Item(s.name, if (s.xtreamId == null) "${s.group}  ·  ${s.episodes.size} épisode(s)" else s.group, s.image, s.group, s)
        }
    }

    override fun open(item: Item) {
        EpisodesActivity.show = item.payload as Show
        startActivity(Intent(this, EpisodesActivity::class.java))
    }
}
