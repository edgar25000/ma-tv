package fr.colombain.matv

// Distingue les chaînes en direct, les films et les séries — uniquement d'après l'adresse
// (les noms de catégories ne sont pas fiables : « FR | Films » peut être une chaîne en direct).
object Vod {
    private val videoExt = Regex("\\.(mp4|mkv|avi|mov|m4v|wmv|webm)(\\?.*)?$", RegexOption.IGNORE_CASE)
    private val episode = Regex("\\bS(\\d{1,2})\\s*[ .]?E(\\d{1,4})\\b", RegexOption.IGNORE_CASE)

    const val XTREAM_SERIES = "xtream-series:"

    fun isSeries(ch: Channel): Boolean =
        ch.url.startsWith(XTREAM_SERIES) || ch.url.contains("/series/") ||
            (videoExt.containsMatchIn(ch.url) && episode.containsMatchIn(ch.name))

    fun isMovie(ch: Channel): Boolean =
        !isSeries(ch) && (ch.url.contains("/movie/") || videoExt.containsMatchIn(ch.url))

    /** Nom de la série d'un épisode : « Dark S02 E05 » → « Dark ». */
    fun showName(ch: Channel): String {
        if (ch.url.startsWith(XTREAM_SERIES)) return ch.name
        val m = episode.find(ch.name) ?: return ch.name
        return ch.name.substring(0, m.range.first).trim().trimEnd('-', '|', ':', '.').trim().ifEmpty { ch.name }
    }

    /** (saison, épisode) d'un nom, ou (0, 0). */
    fun numbers(name: String): Pair<Int, Int> {
        val m = episode.find(name) ?: return 0 to 0
        return m.groupValues[1].toInt() to m.groupValues[2].toInt()
    }
}
