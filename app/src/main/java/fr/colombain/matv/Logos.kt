package fr.colombain.matv

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Handler
import android.os.Looper
import android.util.LruCache
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import java.io.File
import java.util.concurrent.Executors

// Logos des chaînes : téléchargés une fois, réduits, gardés en mémoire et sur le boîtier.
// Tant que le logo n'est pas là (ou s'il n'existe pas), on affiche le sigle.
object Logos {
    private val mem = object : LruCache<String, Bitmap>(8 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }
    private val failed = HashSet<String>()
    private val pool = Executors.newFixedThreadPool(2)
    private val main = Handler(Looper.getMainLooper())

    fun show(c: Context, url: String, image: ImageView, fallback: TextView) {
        image.tag = url
        val hit = if (url.isBlank()) null else mem.get(url)
        if (hit != null) { setLogo(image, fallback, hit); return }
        image.setImageDrawable(null)
        image.visibility = View.GONE
        fallback.visibility = View.VISIBLE
        if (url.isBlank() || url in failed) return
        val app = c.applicationContext
        pool.execute {
            val bmp = try { fetch(app, url) } catch (e: Exception) { null }
            main.post {
                if (bmp == null) failed.add(url) else mem.put(url, bmp)
                if (bmp != null && image.tag == url) setLogo(image, fallback, bmp)
            }
        }
    }

    private fun setLogo(image: ImageView, fallback: TextView, bmp: Bitmap) {
        image.setImageBitmap(bmp)
        image.visibility = View.VISIBLE
        fallback.visibility = View.GONE
    }

    private fun fetch(c: Context, url: String): Bitmap? {
        val dir = File(c.cacheDir, "logos").apply { mkdirs() }
        val f = File(dir, Integer.toHexString(url.hashCode()) + ".png")
        if (f.exists()) BitmapFactory.decodeFile(f.path)?.let { return it }

        val bytes = SourceLoader.get(url).use { it.readBytes() }
        if (bytes.size > 2_000_000) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0) return null
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= 160 && bounds.outHeight / (sample * 2) >= 90) sample *= 2
        val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
            ?: return null
        f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return bmp
    }
}
