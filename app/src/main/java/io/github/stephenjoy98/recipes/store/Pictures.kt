package io.github.stephenjoy98.recipes.store

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.util.LruCache
import androidx.exifinterface.media.ExifInterface
import java.io.File
import java.io.InputStream
import kotlin.math.max
import kotlin.math.sqrt

/** Decoding, resizing and caching pictures. */
object Pictures {
    /**
     * Decodes [read] (called twice: once for the size, once for the pixels), turns it upright from its EXIF data,
     * shrinks it to at most [maxSide] px on its long side and [maxPixels] in all, and saves it as a JPEG.
     * Returns false if it isn't a picture.
     */
    fun saveJpeg(read: () -> InputStream?, dst: File, maxSide: Int = 1600, maxPixels: Int = 2_600_000, quality: Int = 85): Boolean {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        read()?.use { BitmapFactory.decodeStream(it, null, bounds) } ?: return false
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return false
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= maxSide || bounds.outHeight / (sample * 2) >= maxSide ||
            bounds.outWidth.toLong() * bounds.outHeight / ((sample * 2L) * (sample * 2L)) >= maxPixels * 2L
        ) sample *= 2
        var bmp = read()?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }) } ?: return false
        val rotation = read()?.use { runCatching { ExifInterface(it).rotationDegrees }.getOrDefault(0) } ?: 0
        val longSide = max(bmp.width, bmp.height)
        val scale = minOf(1.0, maxSide.toDouble() / longSide, sqrt(maxPixels.toDouble() / (bmp.width.toLong() * bmp.height)))
        if (scale < 0.999 || rotation != 0) {
            val m = Matrix().apply {
                if (scale < 0.999) postScale(scale.toFloat(), scale.toFloat())
                if (rotation != 0) postRotate(rotation.toFloat())
            }
            val next = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
            if (next != bmp) bmp.recycle()
            bmp = next
        }
        dst.parentFile?.mkdirs()
        dst.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, quality, it) }
        bmp.recycle()
        return true
    }

    /** Decoded, downsampled bitmaps for the screens, keyed by file, size and modification time. */
    private val cache = object : LruCache<String, Bitmap>((Runtime.getRuntime().maxMemory() / 8).toInt()) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }

    /** [file] decoded at about [targetPx] on its short side (never upscaled), or null. Call off the main thread. */
    fun load(file: File, targetPx: Int): Bitmap? {
        if (!file.exists()) return null
        val key = "${file.path}:$targetPx:${file.lastModified()}"
        cache.get(key)?.let { return it }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        if (bounds.outWidth <= 0) return null
        var sample = 1
        while (minOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= targetPx) sample *= 2
        val bmp = BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return null
        cache.put(key, bmp)
        return bmp
    }
}
