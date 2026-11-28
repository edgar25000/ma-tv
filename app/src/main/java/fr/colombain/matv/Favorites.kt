package fr.colombain.matv

import android.content.Context
import java.text.Normalizer

// Favoris (mémorisés par lien de chaîne) + outil de recherche sans accents
object Favorites {
    private const val KEY = "favorites"

    fun all(c: Context): Set<String> = Store.prefs(c).getStringSet(KEY, emptySet()) ?: emptySet()

    /** Ajoute ou retire ; renvoie true si la chaîne est maintenant en favori. */
    fun toggle(c: Context, url: String): Boolean {
        val s = HashSet(all(c))
        val now = if (s.remove(url)) false else { s.add(url); true }
        Store.prefs(c).edit().putStringSet(KEY, s).apply()
        return now
    }

    fun fold(s: String): String =
        Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "").lowercase()
}
