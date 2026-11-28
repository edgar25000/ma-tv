package fr.colombain.matv

// Liste en cours partagée entre l'accueil et le plein écran (pour zapper sans tout recharger)
object Session {
    var all: List<Channel> = emptyList()
    var shown: List<Channel> = emptyList()
    var movies: List<Channel> = emptyList()
    var series: List<Channel> = emptyList()   // épisodes (M3U) ou fiches de séries (Xtream)
    var nums: IntArray = IntArray(0)   // numéro de chaîne (dans « Toutes ») de chaque élément affiché
    var index = 0

    var isDemo = true

    /** Relit la source, applique les filtres et répartit TV / films / séries. Bloquant. */
    fun reload(c: android.content.Context) {
        val saved = Store.load(c)
        isDemo = saved.isEmpty()
        val h = Filters.hidden(c)
        val visible = (if (isDemo) Demo.channels else saved).filter { !Filters.isHidden(it, h) }
        series = visible.filter { Vod.isSeries(it) }
        movies = visible.filter { !Vod.isSeries(it) && Vod.isMovie(it) }
        all = visible.filter { !Vod.isSeries(it) && !Vod.isMovie(it) }
    }

    fun useAll() {
        shown = all
        nums = IntArray(all.size) { it + 1 }
    }
}
