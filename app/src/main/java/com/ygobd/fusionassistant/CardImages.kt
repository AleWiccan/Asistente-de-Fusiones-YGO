package com.ygobd.fusionassistant

import android.content.Context
import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Handler
import android.os.Looper
import android.util.LruCache
import android.widget.ImageView
import java.util.concurrent.Executors

/**
 * Carga de imagenes desde los assets, con cache en memoria y decodificado
 * ajustado al tamano de destino.
 *
 * Assets:  img/<password>.jpg  ·  types/<CardType>.webp  ·  attribute/<ATTR>.webp
 */
object CardImages {

    private val cache = object : LruCache<String, Bitmap>(8 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    private val pool = Executors.newFixedThreadPool(4)
    private val main = Handler(Looper.getMainLooper())

    private var assets: AssetManager? = null
    private val cardFiles = HashMap<String, String>()   // password -> "img/xxx.jpg"
    private val otherFiles = HashSet<String>()          // "types/Dragon.webp"

    @Synchronized
    fun init(context: Context) {
        if (assets != null) return
        assets = context.assets
        val am = context.assets
        cardFiles.clear()
        otherFiles.clear()
        am.list("img")?.forEach { name ->
            val dot = name.lastIndexOf('.')
            if (dot > 0) cardFiles[name.substring(0, dot)] = "img/$name"
        }
        for (dir in listOf("types", "attribute")) {
            am.list(dir)?.forEach { name -> otherFiles.add("$dir/$name") }
        }
    }

    /** Ruta del asset de arte para la clave [password], o null si no existe. */
    fun path(password: String?): String? = if (password == null) null else cardFiles[password]

    /** Ruta de un asset auxiliar (iconos) si existe. */
    fun asset(relPath: String?): String? =
        if (relPath != null && otherFiles.contains(relPath)) relPath else null

    fun load(path: String?, iv: ImageView, reqW: Int, reqH: Int) {
        iv.tag = path
        if (path == null) {
            iv.setImageDrawable(null)
            return
        }
        val cached = cache.get(path)
        if (cached != null) {
            iv.setImageBitmap(cached)
            return
        }
        iv.setImageDrawable(null)
        pool.execute {
            val bmp = decode(path, reqW, reqH) ?: return@execute
            cache.put(path, bmp)
            main.post { if (iv.tag == path) iv.setImageBitmap(bmp) }
        }
    }

    private fun decode(path: String, reqW: Int, reqH: Int): Bitmap? {
        val am = assets ?: return null
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            am.open(path).use { BitmapFactory.decodeStream(it, null, bounds) }

            var sample = 1
            var w = bounds.outWidth
            var h = bounds.outHeight
            val tw = if (reqW > 0) reqW else 1
            val th = if (reqH > 0) reqH else 1
            while (w / 2 >= tw && h / 2 >= th) {
                w /= 2
                h /= 2
                sample *= 2
            }

            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            am.open(path).use { BitmapFactory.decodeStream(it, null, opts) }
        } catch (t: Throwable) {
            null
        }
    }
}
