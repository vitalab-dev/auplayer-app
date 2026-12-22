package com.example.ui.theme

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color as AndroidColor
import android.net.Uri
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Pure-Kotlin dominant accent color extractor from album artwork URIs.
 * Zero extra dependencies (replaces Palette SDK).
 */
object AlbumColorExtractor {

    suspend fun extractAccent(context: Context, artUri: Uri?): Color? = withContext(Dispatchers.IO) {
        if (artUri == null) return@withContext null
        val bitmap = decodeSmallBitmap(context, artUri) ?: return@withContext null
        try {
            computeDominantAccent(bitmap)
        } finally {
            bitmap.recycle()
        }
    }

    private fun decodeSmallBitmap(context: Context, uri: Uri): Bitmap? {
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null

            val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
            var sampleSize = 1
            while (maxDim / sampleSize > 64) {
                sampleSize *= 2
            }
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, opts)
            }
        }.getOrNull()
    }

    private fun computeDominantAccent(bitmap: Bitmap): Color? {
        val bucketCount = 24 // 15-degree hue buckets
        val bucketWeight = FloatArray(bucketCount)
        val bucketR = FloatArray(bucketCount)
        val bucketG = FloatArray(bucketCount)
        val bucketB = FloatArray(bucketCount)
        val hsv = FloatArray(3)

        val width = bitmap.width
        val height = bitmap.height
        val step = maxOf(1, minOf(width, height) / 36)

        var y = 0
        while (y < height) {
            var x = 0
            while (x < width) {
                val pixel = bitmap.getPixel(x, y)
                if (AndroidColor.alpha(pixel) >= 180) {
                    val r = AndroidColor.red(pixel)
                    val g = AndroidColor.green(pixel)
                    val b = AndroidColor.blue(pixel)
                    AndroidColor.RGBToHSV(r, g, b, hsv)
                    val hue = hsv[0]
                    val sat = hsv[1]
                    val value = hsv[2]
                    // Filter out muddy darks, washed-out whites, and grays
                    if (sat >= 0.22f && value in 0.20f..0.96f) {
                        val bucket = ((hue / 360f) * bucketCount).toInt().coerceIn(0, bucketCount - 1)
                        val vibrancy = sat * sat * (1f - kotlin.math.abs(value - 0.62f))
                        val weight = 0.25f + vibrancy * 3.0f
                        bucketWeight[bucket] += weight
                        bucketR[bucket] += r * weight
                        bucketG[bucket] += g * weight
                        bucketB[bucket] += b * weight
                    }
                }
                x += step
            }
            y += step
        }

        var bestBucket = -1
        var bestWeight = 0f
        for (i in 0 until bucketCount) {
            if (bucketWeight[i] > bestWeight) {
                bestWeight = bucketWeight[i]
                bestBucket = i
            }
        }
        if (bestBucket < 0 || bestWeight <= 0.1f) return null

        val avgR = (bucketR[bestBucket] / bestWeight).toInt().coerceIn(0, 255)
        val avgG = (bucketG[bestBucket] / bestWeight).toInt().coerceIn(0, 255)
        val avgB = (bucketB[bestBucket] / bestWeight).toInt().coerceIn(0, 255)
        return Color(AndroidColor.rgb(avgR, avgG, avgB))
    }
}
