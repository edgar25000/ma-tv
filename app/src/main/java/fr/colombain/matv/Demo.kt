package fr.colombain.matv

// Chaînes de démonstration : uniquement des flux gratuits diffusés par les éditeurs eux-mêmes.
// Servent tant qu'aucune source n'est enregistrée.
object Demo {
    val channels = listOf(
        Channel("Infos", "Euronews", "https://cdn-euronews.akamaized.net/live/eds/euronews-fr/25026/index.m3u8", "", ""),
        Channel("Infos", "BFM TV", "https://live-cdn-stream-euw1.bfmtv.bct.nextradiotv.com/master.m3u8", "", ""),
        Channel("Infos", "20 Minutes TV", "https://live-20minutestv.digiteka.com/1961167769/index.m3u8", "", ""),
        Channel("Infos", "Africanews", "https://cdn-euronews.akamaized.net/live/eds/africanews-fr/25050/index.m3u8", "", ""),
        Channel("Culture", "Arte", "https://artesimulcast.akamaized.net/hls/live/2031003/artelive_fr/index.m3u8", "", ""),
        Channel("International", "France 24 English", "https://live.france24.com/hls/live/2037218/F24_EN_HI_HLS/master_5000.m3u8", "", ""),
        Channel("International", "France 24 Español", "https://live.france24.com/hls/live/2037220/F24_ES_HI_HLS/master_5000.m3u8", "", ""),
        Channel("International", "France 24 Arabic", "https://live.france24.com/hls/live/2037222/F24_AR_HI_HLS/master_5000.m3u8", "", ""),
        Channel("International", "Euronews English", "https://cdn-euronews.akamaized.net/live/eds/euronews-en/25002/index.m3u8", "", ""),
        Channel("Test", "Vidéo de test (4K)", "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8", "", "")
    )
}
