package fr.colombain.matv

import android.content.Context

// Ce que l'utilisateur a choisi de ne plus voir : pays, catégories, chaînes
object Filters {
    class Hidden(val countries: Set<String>, val groups: Set<String>, val channels: Set<String>)

    private val prefix = Regex("^[^A-Za-z]*([A-Za-z]{2,3})\\s*[|:\\-]")

    /** Pays (préfixe) d'une catégorie : « FR | Sport » → « FR », « UK: News » → « UK ». */
    fun countryOf(group: String): String? = prefix.find(group)?.groupValues?.get(1)?.uppercase()

    fun hidden(c: Context): Hidden {
        val p = Store.prefs(c)
        return Hidden(p.getStringSet("hidden_countries", emptySet())!!, p.getStringSet("hidden_groups", emptySet())!!,
            p.getStringSet("hidden_channels", emptySet())!!)
    }

    fun isHidden(ch: Channel, h: Hidden) =
        ch.group in h.groups || ch.url in h.channels || (countryOf(ch.group)?.let { it in h.countries } ?: false)

    fun toggle(c: Context, key: String, value: String): Boolean {
        val p = Store.prefs(c)
        val s = HashSet(p.getStringSet(key, emptySet())!!)
        val hiddenNow = if (s.remove(value)) false else { s.add(value); true }
        p.edit().putStringSet(key, s).apply()
        return hiddenNow
    }

    fun hideChannel(c: Context, url: String) {
        val p = Store.prefs(c)
        val s = HashSet(p.getStringSet("hidden_channels", emptySet())!!); s.add(url)
        p.edit().putStringSet("hidden_channels", s).apply()
    }

    fun clearAll(c: Context) =
        Store.prefs(c).edit().remove("hidden_countries").remove("hidden_groups").remove("hidden_channels").apply()
}
