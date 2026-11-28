package fr.colombain.matv

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// Module 4 : plein écran — zapping haut/bas, pavé numérique, bandeau d'info
@OptIn(UnstableApi::class)
class PlayerActivity : Activity() {

    private var player: ExoPlayer? = null
    private val ui = Handler(Looper.getMainLooper())

    private lateinit var banner: LinearLayout
    private lateinit var bNum: TextView
    private lateinit var bBadge: TextView
    private lateinit var bLogo: android.widget.ImageView
    private var previous: Channel? = null
    private lateinit var bGroup: TextView
    private lateinit var bName: TextView
    private lateinit var bQuality: TextView
    private lateinit var bState: TextView
    private lateinit var bNext: TextView
    private lateinit var clock: TextView
    private lateinit var digits: TextView
    private var typed = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val d = { v: Float -> Ui.dp(this, v) }

        val view = PlayerView(this).apply {
            useController = false
            setShutterBackgroundColor(Color.BLACK)
            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
            keepScreenOn = true
        }

        // ── Bandeau d'info (bas de l'écran) ────────────────────────────
        bNum = Ui.text(this, "", 18f, Ui.MUTED).apply { gravity = Gravity.END }
        bBadge = Ui.text(this, "", 14f, Color.parseColor("#C9D0DC")).apply {
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
        }
        bLogo = android.widget.ImageView(this).apply {
            scaleType = android.widget.ImageView.ScaleType.FIT_CENTER
            setPadding(d(5f), d(5f), d(5f), d(5f))
        }
        val badgeBox = FrameLayout(this).apply {
            background = Ui.rounded(Ui.SURFACE2, d(10f).toFloat())
            addView(bBadge, FrameLayout.LayoutParams(-1, -1))
            addView(bLogo, FrameLayout.LayoutParams(-1, -1))
        }
        val live = Ui.text(this, "EN DIRECT", 12f, Ui.BG).apply {
            typeface = Typeface.DEFAULT_BOLD
            letterSpacing = 0.08f
            background = Ui.rounded(Ui.ACCENT, d(6f).toFloat())
            setPadding(d(8f), d(3f), d(8f), d(3f))
        }
        bGroup = Ui.text(this, "", 16f, Ui.MUTED).apply { setPadding(d(10f), 0, 0, 0) }
        bName = Ui.text(this, "", 30f).apply {
            typeface = Typeface.DEFAULT_BOLD
            isSingleLine = true
            ellipsize = android.text.TextUtils.TruncateAt.END
        }
        val titles = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(LinearLayout(context).apply { gravity = Gravity.CENTER_VERTICAL; addView(live); addView(bGroup) })
            addView(bName, LinearLayout.LayoutParams(-1, -2).apply { topMargin = d(4f) })
        }
        bQuality = Ui.text(this, "", 14f, Ui.MUTED).apply {
            background = GradientDrawable().apply {
                cornerRadius = d(8f).toFloat(); setStroke(d(1f), Color.parseColor("#3A4252"))
            }
            setPadding(d(10f), d(5f), d(10f), d(5f))
        }
        val top = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(bNum, LinearLayout.LayoutParams(d(44f), -2))
            addView(badgeBox, LinearLayout.LayoutParams(d(72f), d(48f)).apply { marginStart = d(16f); marginEnd = d(18f) })
            addView(titles, LinearLayout.LayoutParams(0, -2, 1f))
            addView(bQuality)
        }
        bState = Ui.text(this, "", 16f, Ui.MUTED)
        bNext = Ui.text(this, "", 17f, Color.parseColor("#C9D0DC"))
        val help = Ui.text(this, "▲ ▼  Chaînes      ◀  Chaîne précédente      ▶  Audio / sous-titres      0-9  Numéro      OK  Infos      Retour  Liste",
            14f, Color.parseColor("#6B7485"))
        banner = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(d(48f), d(90f), d(48f), d(36f))
            background = GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP,
                intArrayOf(Color.parseColor("#F50A0C10"), Color.parseColor("#E00A0C10"), Color.TRANSPARENT))
            addView(top)
            addView(bNext, LinearLayout.LayoutParams(-1, -2).apply { topMargin = d(14f) })
            addView(bState, LinearLayout.LayoutParams(-1, -2).apply { topMargin = d(14f) })
            addView(help, LinearLayout.LayoutParams(-1, -2).apply { topMargin = d(10f) })
        }

        clock = Ui.text(this, "", 22f).apply { setShadowLayer(8f, 0f, 1f, Color.BLACK) }
        digits = Ui.text(this, "", 48f).apply {
            typeface = Typeface.DEFAULT_BOLD
            background = Ui.rounded(Color.parseColor("#CC171B22"), d(14f).toFloat())
            setPadding(d(22f), d(8f), d(22f), d(8f))
            visibility = View.GONE
        }

        setContentView(FrameLayout(this).apply {
            setBackgroundColor(Color.BLACK)
            addView(view)
            addView(banner, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))
            addView(clock, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.END).apply { setMargins(0, d(28f), d(40f), 0) })
            addView(digits, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.END).apply { setMargins(0, d(70f), d(40f), 0) })
        })

        val p = Players.create(this)
        player = p
        view.player = p
        p.addListener(object : Player.Listener {
            override fun onVideoSizeChanged(videoSize: VideoSize) = updateQuality()
            override fun onPlaybackStateChanged(state: Int) {
                bState.text = if (state == Player.STATE_BUFFERING) "Chargement…" else ""
            }
            override fun onPlayerError(error: PlaybackException) {
                bState.setTextColor(Color.parseColor("#FF8A80"))
                bState.text = "Chaîne indisponible pour le moment (${error.errorCodeName}). Change de chaîne avec ▲ ▼."
                showBanner(sticky = true)
            }
        })

        if (Session.shown.isEmpty()) { finish(); return }
        tune(Session.index.coerceIn(Session.shown.indices))
    }

    // Change de chaîne en gardant le même lecteur (plus rapide)
    private fun tune(i: Int) {
        val list = Session.shown
        if (list.isEmpty()) return
        val idx = ((i % list.size) + list.size) % list.size
        val old = list.getOrNull(Session.index)
        val ch = list[idx]
        if (old != null && old.url != ch.url && player?.currentMediaItem != null) previous = old
        Session.index = idx
        Store.prefs(this).edit().putString("last_url", ch.url).apply()

        bNum.text = Session.nums.getOrNull(idx)?.toString() ?: ""
        bBadge.text = MainActivity.short(ch.name)
        Logos.show(this, ch.logo, bLogo, bBadge)
        val (cur, next) = Epg.nowNext(ch.url)
        bGroup.text = if (cur != null) "${ch.name}  ·  ${Epg.hhmm(cur.start)} – ${Epg.hhmm(cur.stop)}" else ch.group
        bName.text = cur?.title ?: ch.name
        bNext.text = next?.let { "Ensuite  ·  ${Epg.hhmm(it.start)}  ·  ${it.title}" } ?: ""
        bNext.visibility = if (next != null) View.VISIBLE else View.GONE
        bQuality.visibility = View.GONE
        bState.setTextColor(Ui.MUTED)
        bState.text = "Chargement…"
        showBanner()

        player?.apply {
            stop()
            setMediaItem(MediaItem.fromUri(ch.url))
            playWhenReady = true
            prepare()
        }
    }

    private fun updateQuality() {
        val h = player?.videoSize?.height ?: 0
        bQuality.text = when {
            h >= 2000 -> "4K"; h >= 1000 -> "Full HD"; h >= 700 -> "HD"; h > 0 -> "SD"; else -> ""
        }
        bQuality.visibility = if (h > 0) View.VISIBLE else View.GONE
    }

    private val hideBanner = Runnable { banner.visibility = View.GONE; clock.visibility = View.GONE }

    private fun showBanner(sticky: Boolean = false) {
        clock.text = SimpleDateFormat("HH:mm", Locale.FRANCE).format(Date())
        banner.visibility = View.VISIBLE
        clock.visibility = View.VISIBLE
        ui.removeCallbacks(hideBanner)
        if (!sticky) ui.postDelayed(hideBanner, 4500)
    }

    // Pavé numérique : on tape le numéro, la chaîne change 1,5 s après le dernier chiffre
    private val applyDigits = Runnable {
        val n = typed.toIntOrNull()
        typed = ""
        digits.visibility = View.GONE
        if (n == null) return@Runnable
        var pos = Session.nums.indexOf(n)
        if (pos < 0 && n in 1..Session.all.size) { Session.useAll(); pos = n - 1 }
        if (pos >= 0) tune(pos)
    }

    // Retour à la chaîne précédente (alterner entre deux chaînes)
    private fun goPrevious() {
        val p = previous ?: return
        var pos = Session.shown.indexOfFirst { it.url == p.url }
        if (pos < 0) {
            Session.useAll()
            pos = Session.shown.indexOfFirst { it.url == p.url }
        }
        if (pos >= 0) tune(pos)
    }

    // Choix de la langue audio ou des sous-titres (quand la chaîne en propose plusieurs)
    private fun chooseTracks() {
        val p = player ?: return
        val groups = p.currentTracks.groups
        val audio = groups.count { it.type == androidx.media3.common.C.TRACK_TYPE_AUDIO }
        val text = groups.count { it.type == androidx.media3.common.C.TRACK_TYPE_TEXT }
        val options = ArrayList<Pair<String, Int>>()
        if (audio > 0) options.add("Langue audio ($audio)" to androidx.media3.common.C.TRACK_TYPE_AUDIO)
        if (text > 0) options.add("Sous-titres ($text)" to androidx.media3.common.C.TRACK_TYPE_TEXT)
        if (options.isEmpty() || (audio <= 1 && text == 0)) {
            bState.setTextColor(Ui.MUTED)
            bState.text = "Cette chaîne n'a qu'une seule piste audio et pas de sous-titres."
            showBanner()
            return
        }
        android.app.AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Audio et sous-titres")
            .setItems(options.map { it.first }.toTypedArray()) { _, which ->
                val type = options[which].second
                androidx.media3.ui.TrackSelectionDialogBuilder(this, options[which].first.substringBefore(" ("), p, type)
                    .setTheme(android.R.style.Theme_DeviceDefault_Dialog_Alert)
                    .setShowDisableOption(type == androidx.media3.common.C.TRACK_TYPE_TEXT)
                    .build().show()
            }
            .show()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        when (keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_LAST_CHANNEL -> { goPrevious(); return true }
            KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_MENU, KeyEvent.KEYCODE_CAPTIONS -> { chooseTracks(); return true }
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_CHANNEL_UP -> { tune(Session.index - 1); return true }
            KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_CHANNEL_DOWN -> { tune(Session.index + 1); return true }
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_INFO -> {
                if (banner.visibility == View.VISIBLE) hideBanner.run() else showBanner()
                return true
            }
        }
        if (keyCode in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9 && typed.length < 4) {
            typed += (keyCode - KeyEvent.KEYCODE_0).toString()
            digits.text = typed
            digits.visibility = View.VISIBLE
            ui.removeCallbacks(applyDigits)
            ui.postDelayed(applyDigits, 1500)
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onStop() {
        super.onStop()
        ui.removeCallbacksAndMessages(null)
        player?.release()
        player = null
        finish()
    }
}
