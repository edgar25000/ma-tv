package fr.colombain.matv

// Distingue les films (vidéo à la demande) des chaînes en direct
object Vod {
    private val videoExt = Regex("\\.(mp4|mkv|avi|mov|m4v|wmv|webm)(\\?.*)?$", RegexOption.IGNORE_CASE)
    private val vodGroup = Regex("\\b(vod|films?|movies?|cin[ée]ma à la demande)\\b", RegexOption.IGNORE_CASE)

    fun isMovie(ch: Channel): Boolean =
        ch.url.contains("/movie/") || videoExt.containsMatchIn(ch.url) || vodGroup.containsMatchIn(ch.group)
}
