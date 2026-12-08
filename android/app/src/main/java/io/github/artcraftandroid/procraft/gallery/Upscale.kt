package io.github.artcraftandroid.procraft.gallery

import android.graphics.Bitmap

/**
 * The most pixels an upscale may produce. It keeps the biggest result at a 3000 x 2000 kind of
 * size: a resample that size is already past what a 1.5 megapixel photo can honestly support.
 */
const val UPSCALE_MOST = 6_000_000L

/** How much smaller a [width] x [height] photo is read so that [scale]x of it stays within [UPSCALE_MOST]. */
fun upscaleSampleSize(width: Int, height: Int, scale: Int): Int {
    var sample = 1
    val times = scale.toLong() * scale
    while ((width / sample).toLong() * (height / sample) * times > UPSCALE_MOST) sample *= 2
    return sample
}

/** The Lanczos-3 window at [t]: one at zero, zero from three taps out. */
private fun lanczos(t: Double): Double {
    if (t == 0.0) return 1.0
    if (t <= -3.0 || t >= 3.0) return 0.0
    val p = Math.PI * t
    return (Math.sin(p) / p) * (Math.sin(p / 3.0) / (p / 3.0))
}

private fun byte(v: Double): Int = if (v <= 0.0) 0 else if (v >= 255.0) 255 else v.toInt()

/**
 * [src] resampled [scale] times wider and taller with Lanczos-3, then sharpened a little. It is a
 * resample, not a model: it makes the picture bigger and its edges cleaner, and it invents nothing.
 */
fun upscale(src: Bitmap, scale: Int): Bitmap {
    val w = src.width
    val h = src.height
    val pixels = IntArray(w * h)
    src.getPixels(pixels, 0, w, 0, 0, w, h)
    val w2 = w * scale
    val h2 = h * scale
    val taps = 3

    // the horizontal pass: every source row becomes a row [scale] times as wide
    val across = IntArray(w2 * h)
    for (y in 0 until h) {
        val row = y * w
        for (x2 in 0 until w2) {
            val sx = (x2 + 0.5) / scale - 0.5
            val first = Math.floor(sx).toInt() - taps + 1
            var r = 0.0
            var g = 0.0
            var b = 0.0
            var sum = 0.0
            for (k in 0 until taps * 2) {
                val at = first + k
                val weight = lanczos(sx - at)
                if (weight == 0.0) continue
                val p = pixels[row + at.coerceIn(0, w - 1)]
                r += weight * ((p shr 16) and 0xFF)
                g += weight * ((p shr 8) and 0xFF)
                b += weight * (p and 0xFF)
                sum += weight
            }
            val inv = if (sum != 0.0) 1.0 / sum else 0.0
            across[y * w2 + x2] = (0xFF shl 24) or (byte(r * inv) shl 16) or (byte(g * inv) shl 8) or byte(b * inv)
        }
    }

    // the vertical pass
    val out = IntArray(w2 * h2)
    for (y2 in 0 until h2) {
        val sy = (y2 + 0.5) / scale - 0.5
        val first = Math.floor(sy).toInt() - taps + 1
        for (x2 in 0 until w2) {
            var r = 0.0
            var g = 0.0
            var b = 0.0
            var sum = 0.0
            for (k in 0 until taps * 2) {
                val at = first + k
                val weight = lanczos(sy - at)
                if (weight == 0.0) continue
                val p = across[at.coerceIn(0, h - 1) * w2 + x2]
                r += weight * ((p shr 16) and 0xFF)
                g += weight * ((p shr 8) and 0xFF)
                b += weight * (p and 0xFF)
                sum += weight
            }
            val inv = if (sum != 0.0) 1.0 / sum else 0.0
            out[y2 * w2 + x2] = (0xFF shl 24) or (byte(r * inv) shl 16) or (byte(g * inv) shl 8) or byte(b * inv)
        }
    }

    sharpenMild(out, w2, h2)
    return Bitmap.createBitmap(out, w2, h2, Bitmap.Config.ARGB_8888)
}

/**
 * [px] sharpened a little: a [1 2 1] blur either way, and 60% of what the blur took away put back,
 * but only where the difference is over two levels, so flat areas and noise are left alone.
 */
private fun sharpenMild(px: IntArray, w: Int, h: Int) {
    val blur = IntArray(w * h)
    for (shift in intArrayOf(16, 8, 0)) {
        // across
        val row = IntArray(w)
        for (y in 0 until h) {
            val at = y * w
            for (x in 0 until w) {
                val l = (px[at + (x - 1).coerceIn(0, w - 1)] shr shift) and 0xFF
                val c = (px[at + x] shr shift) and 0xFF
                val r = (px[at + (x + 1).coerceIn(0, w - 1)] shr shift) and 0xFF
                row[x] = l + 2 * c + r
            }
            for (x in 0 until w) blur[at + x] = row[x]
        }
        // down
        for (y in 0 until h) {
            val at = y * w
            val up = ((y - 1).coerceIn(0, h - 1)) * w
            val down = ((y + 1).coerceIn(0, h - 1)) * w
            for (x in 0 until w) {
                val sum = blur[up + x] + 2 * blur[at + x] + blur[down + x]
                val soft = (sum + 8) / 16
                val sharp = (px[at + x] shr shift) and 0xFF
                val detail = sharp - soft
                if (detail > 2 || detail < -2) {
                    val kept = sharp + (detail * 3) / 5
                    val clamped = if (kept < 0) 0 else if (kept > 255) 255 else kept
                    px[at + x] = (px[at + x] and (0xFF shl shift).inv()) or (clamped shl shift)
                }
            }
        }
    }
}

/** The photo, the bigger copy of it and the scale it was made at, while the sheet shows them. */
class UpscalePreview(val uri: android.net.Uri, val photo: Bitmap, val scaled: Bitmap, val scale: Int)
