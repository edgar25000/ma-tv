package fr.colombain.matv

// Liste en cours partagée entre l'accueil et le plein écran (pour zapper sans tout recharger)
object Session {
    var all: List<Channel> = emptyList()
    var shown: List<Channel> = emptyList()
    var movies: List<Channel> = emptyList()
    var nums: IntArray = IntArray(0)   // numéro de chaîne (dans « Toutes ») de chaque élément affiché
    var index = 0

    fun useAll() {
        shown = all
        nums = IntArray(all.size) { it + 1 }
    }
}
