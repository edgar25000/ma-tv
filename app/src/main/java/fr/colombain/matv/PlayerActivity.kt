package fr.colombain.matv

import android.app.Activity
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.TextView
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView

// Module 1 : lecture plein écran d'un flux + mesure du temps de démarrage
@OptIn(UnstableApi::class)
class PlayerActivity : Activity() {

    private var player: ExoPlayer? = null
    private lateinit var info: TextView
    private var startedAt = 0L
    private var firstFrameMs = -1L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val view = PlayerView(this).apply {
            useController = false
            setShutterBackgroundColor(Color.BLACK)
            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
            keepScreenOn = true
        }
        val dp = resources.displayMetrics.density
        info = TextView(this).apply {
            textSize = 16f
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.parseColor("#B30E1116"))
            setPadding((16 * dp).toInt(), (10 * dp).toInt(), (16 * dp).toInt(), (10 * dp).toInt())
            text = "Chargement…"
        }
        setContentView(FrameLayout(this).apply {
            setBackgroundColor(Color.BLACK)
            addView(view)
            addView(info, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.START).apply {
                setMargins((24 * dp).toInt(), (24 * dp).toInt(), 0, 0)
            })
        })

        // Réseau : se présente comme un lecteur, suit les redirections http ↔ https
        val http = DefaultHttpDataSource.Factory()
            .setUserAgent("MaTV/1.0")
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(8000)
            .setReadTimeoutMs(8000)

        // Démarrage rapide : on lance l'image dès ~1 s de vidéo en réserve
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(15_000, 50_000, 1_000, 2_000)
            .build()

        // Décodeur matériel en priorité, bascule automatique si un format coince
        val renderers = DefaultRenderersFactory(this).setEnableDecoderFallback(true)

        val p = ExoPlayer.Builder(this, renderers)
            .setLoadControl(loadControl)
            .setMediaSourceFactory(DefaultMediaSourceFactory(DefaultDataSource.Factory(this, http)))
            .build()
        player = p
        view.player = p

        p.addListener(object : Player.Listener {
            override fun onRenderedFirstFrame() {
                if (firstFrameMs < 0) firstFrameMs = SystemClock.elapsedRealtime() - startedAt
                updateInfo()
            }
            override fun onVideoSizeChanged(videoSize: VideoSize) = updateInfo()
            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_BUFFERING && firstFrameMs >= 0) info.text = "Mise en mémoire…"
                else updateInfo()
            }
            override fun onPlayerError(error: PlaybackException) {
                info.text = "Erreur : ${error.errorCodeName}\n${error.cause?.message ?: error.message ?: ""}"
                info.visibility = View.VISIBLE
            }
        })

        val url = intent.getStringExtra("url") ?: return finish()
        startedAt = SystemClock.elapsedRealtime()
        p.setMediaItem(MediaItem.fromUri(Uri.parse(url)))
        p.playWhenReady = true
        p.prepare()

        // Le bandeau d'info disparaît après 8 s
        info.postDelayed({ if (player?.playerError == null) info.visibility = View.GONE }, 8000)
    }

    private fun updateInfo() {
        val p = player ?: return
        val size = p.videoSize
        val res = if (size.height > 0) "${size.width}×${size.height}" else "?"
        val start = if (firstFrameMs >= 0) String.format("%.1f s", firstFrameMs / 1000.0) else "…"
        info.text = "Démarrage : $start   ·   Image : $res"
    }

    // OK sur la télécommande : réaffiche le bandeau d'info
    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER) {
            info.visibility = View.VISIBLE
            updateInfo()
            info.postDelayed({ if (player?.playerError == null) info.visibility = View.GONE }, 5000)
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onStop() {
        super.onStop()
        player?.release()
        player = null
        finish()
    }
}
