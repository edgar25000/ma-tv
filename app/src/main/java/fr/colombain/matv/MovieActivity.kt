package fr.colombain.matv

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.view.WindowManager
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView

// Films : lecture avec avance/retour rapide, pause, et reprise là où on s'était arrêté
@OptIn(UnstableApi::class)
class MovieActivity : Activity() {

    private var player: ExoPlayer? = null
    private var url = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        url = intent.getStringExtra("url") ?: return finish()

        val view = PlayerView(this).apply {
            useController = true
            controllerShowTimeoutMs = 4000
            setShowFastForwardButton(true)
            setShowRewindButton(true)
            setShowNextButton(false)
            setShowPreviousButton(false)
            setShutterBackgroundColor(Color.BLACK)
            keepScreenOn = true
        }
        setContentView(view)

        val p = Players.create(this, seekStepMs = 10_000)
        player = p
        view.player = p
        p.addListener(object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                android.widget.Toast.makeText(this@MovieActivity,
                    "Lecture impossible (${error.errorCodeName})", android.widget.Toast.LENGTH_LONG).show()
            }
        })
        p.setMediaItem(MediaItem.fromUri(url))
        // Reprise : on repart de la dernière position enregistrée
        val resume = Store.prefs(this).getLong("pos:$url", 0L)
        if (resume > 30_000) p.seekTo(resume)
        p.playWhenReady = true
        p.prepare()
        view.showController()
    }

    override fun onStop() {
        super.onStop()
        player?.let { p ->
            val pos = p.currentPosition
            val dur = p.duration
            val e = Store.prefs(this).edit()
            // Film presque fini : on oublie la position ; sinon on la garde
            if (dur > 0 && pos > dur - 120_000) e.remove("pos:$url") else e.putLong("pos:$url", pos)
            e.apply()
            p.release()
        }
        player = null
        finish()
    }
}
