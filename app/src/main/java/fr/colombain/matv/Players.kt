package fr.colombain.matv

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory

// Fabrique commune du lecteur (aperçu et plein écran) : réglages pour un démarrage rapide
object Players {
    @OptIn(UnstableApi::class)
    fun create(c: Context, seekStepMs: Long = 0): ExoPlayer {
        val http = DefaultHttpDataSource.Factory()
            .setUserAgent("MaTV/1.0")
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(8000)
            .setReadTimeoutMs(8000)
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(15_000, 50_000, 1_000, 2_000)
            .build()
        val renderers = DefaultRenderersFactory(c).setEnableDecoderFallback(true)
        val b = ExoPlayer.Builder(c, renderers)
        if (seekStepMs > 0) b.setSeekBackIncrementMs(seekStepMs).setSeekForwardIncrementMs(seekStepMs * 3)
        return b
            .setLoadControl(loadControl)
            .setMediaSourceFactory(DefaultMediaSourceFactory(DefaultDataSource.Factory(c, http)))
            .build()
    }
}
