package fr.colombain.matv

import android.content.Intent

// Rubrique Films
class FilmsActivity : BrowseActivity() {
    override val screenTitle = "Films"
    override val allLabel = "Tous les films"

    override fun loadItems() = Session.movies.map { Item(it.name, it.group, it.logo, it.group, it) }

    override fun subtitle(item: Item): String {
        val m = item.payload as Channel
        val pos = Store.prefs(this).getLong("pos:${m.url}", 0L)
        return if (pos > 30_000) "${m.group}  ·  reprise à ${pos / 60_000} min" else m.group
    }

    override fun open(item: Item) {
        startActivity(Intent(this, MovieActivity::class.java).putExtra("url", (item.payload as Channel).url))
    }
}
