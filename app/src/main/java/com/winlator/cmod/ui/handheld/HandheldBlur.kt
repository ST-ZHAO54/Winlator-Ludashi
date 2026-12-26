package com.winlator.cmod.ui.handheld

import android.graphics.Bitmap
import android.graphics.Color
import android.util.LruCache
import com.winlator.cmod.ui.library.LibraryImageCache
import java.io.File
import kotlin.math.max
import kotlin.math.min

/**
 * Downscaled blurred artwork + ambient tint cache for the handheld launcher backdrop.
 * Uses a pure-Kotlin fast box-blur pass on a small bitmap so the frosted backdrop looks
 * equally smooth on every Android version (no API 31+ RenderEffect requirement).
 */
object HandheldBlurCache {
    data class BackdropArt(
        val blurred: Bitmap,
        val accentColor: Int
    )

    private val cache = object : LruCache<String, BackdropArt>(24) {}

    fun keyFor(path: String?): String? {
        if (path.isNullOrEmpty()) return null
        val file = File(path)
        if (!file.isFile) return null
        return "$path|${file.lastModified()}|hh_blur_v1"
    }

    fun peek(path: String?): BackdropArt? = keyFor(path)?.let { cache.get(it) }

    fun load(path: String?): BackdropArt? {
        val key = keyFor(path) ?: return null
        cache.get(key)?.let { return it }

        val src = LibraryImageCache.loadThumbnail(path) ?: return null
        val targetW = 96
        val aspect = src.height.toFloat() / src.width.coerceAtLeast(1).toFloat()
        val targetH = (targetW * aspect).toInt().coerceIn(54, 144)

        val small = runCatching {
            Bitmap.createScaledBitmap(src, targetW, targetH, true)
                .copy(Bitmap.Config.ARGB_8888, true)
        }.getOrNull() ?: return null

        val accent = extractAccentColor(small)
        val blurred = fastBlur(small, radius = 8, passes = 2)
        val result = BackdropArt(blurred, accent)
        cache.put(key, result)
        return result
    }

    /** Picks a rich, readable ambient tint color from the cover image. */
    private fun extractAccentColor(bitmap: Bitmap): Int {
        val w = bitmap.width
        val h = bitmap.height
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)

        var rSum = 0L
        var gSum = 0L
        var bSum = 0L
        var weightSum = 0L
        val hsv = FloatArray(3)

        val step = max(1, pixels.size / 400)
        var i = 0
        while (i < pixels.size) {
            val c = pixels[i]
            val r = Color.red(c)
            val g = Color.green(c)
            val b = Color.blue(c)
            Color.RGBToHSV(r, g, b, hsv)
            val weight = (1 + (hsv[1] * 6f).toInt() + if (hsv[2] in 0.25f..0.9f) 3 else 0).toLong()
            rSum += r * weight
            gSum += g * weight
            bSum += b * weight
            weightSum += weight
            i += step
        }

        if (weightSum <= 0L) return Color.rgb(100, 181, 246)
        val r = (rSum / weightSum).toInt().coerceIn(0, 255)
        val g = (gSum / weightSum).toInt().coerceIn(0, 255)
        val b = (bSum / weightSum).toInt().coerceIn(0, 255)
        Color.RGBToHSV(r, g, b, hsv)
        hsv[1] = hsv[1].coerceIn(0.32f, 0.78f)
        hsv[2] = hsv[2].coerceIn(0.68f, 0.96f)
        return Color.HSVToColor(hsv)
    }

    /** Separable horizontal + vertical sliding-window box blur (approximates Gaussian in 2 passes). */
    private fun fastBlur(bitmap: Bitmap, radius: Int, passes: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        val pixels = IntArray(w * h)
        val temp = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)

        val div = radius * 2 + 1
        repeat(passes) {
            // Horizontal pass
            for (y in 0 until h) {
                val rowOffset = y * w
                var rSum = 0
                var gSum = 0
                var bSum = 0
                for (k in -radius..radius) {
                    val c = pixels[rowOffset + k.coerceIn(0, w - 1)]
                    rSum += (c shr 16) and 0xFF
                    gSum += (c shr 8) and 0xFF
                    bSum += c and 0xFF
                }
                for (x in 0 until w) {
                    temp[rowOffset + x] = (0xFF shl 24) or
                        ((rSum / div) shl 16) or
                        ((gSum / div) shl 8) or
                        (bSum / div)

                    val removeX = (x - radius).coerceIn(0, w - 1)
                    val addX = (x + radius + 1).coerceIn(0, w - 1)
                    val cRem = pixels[rowOffset + removeX]
                    val cAdd = pixels[rowOffset + addX]
                    rSum += ((cAdd shr 16) and 0xFF) - ((cRem shr 16) and 0xFF)
                    gSum += ((cAdd shr 8) and 0xFF) - ((cRem shr 8) and 0xFF)
                    bSum += (cAdd and 0xFF) - (cRem and 0xFF)
                }
            }
            // Vertical pass
            for (x in 0 until w) {
                var rSum = 0
                var gSum = 0
                var bSum = 0
                for (k in -radius..radius) {
                    val c = temp[k.coerceIn(0, h - 1) * w + x]
                    rSum += (c shr 16) and 0xFF
                    gSum += (c shr 8) and 0xFF
                    bSum += c and 0xFF
                }
                for (y in 0 until h) {
                    pixels[y * w + x] = (0xFF shl 24) or
                        ((rSum / div) shl 16) or
                        ((gSum / div) shl 8) or
                        (bSum / div)

                    val removeY = (y - radius).coerceIn(0, h - 1)
                    val addY = (y + radius + 1).coerceIn(0, h - 1)
                    val cRem = temp[removeY * w + x]
                    val cAdd = temp[addY * w + x]
                    rSum += ((cAdd shr 16) and 0xFF) - ((cRem shr 16) and 0xFF)
                    gSum += ((cAdd shr 8) and 0xFF) - ((cRem shr 8) and 0xFF)
                    bSum += (cAdd and 0xFF) - (cRem and 0xFF)
                }
            }
        }
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setPixels(pixels, 0, w, 0, 0, w, h)
        if (!bitmap.isRecycled && bitmap !== out) bitmap.recycle()
        return out
    }
}
