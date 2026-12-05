package io.github.artcraftandroid.procraft.canvas

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.File
import java.io.FileOutputStream

/**
 * A photographed page made to look scanned: the page found and cut out of the picture, the light
 * over it evened out, and its levels stretched, the way a scanner app leaves a sheet of paper.
 *
 * What it does, exactly: it reads the picture at up to 2000 pixels on its long side, finds the page
 * as the largest bright area in it and crops a rectangle round that area (a page photographed at an
 * angle is cropped to the box round it: its corners are not squared up), evens out the light with a
 * local background estimate so a shadow across the page lifts, and then stretches the levels so the
 * paper comes out white and the ink dark. Colour is kept as it was found.
 */
object DocumentScan {

    /** Scans [src] into [dest]; false when the picture could not be read or written. */
    fun scan(src: File, dest: File): Boolean {
        val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(src.path, size)
        if (size.outWidth <= 0 || size.outHeight <= 0) return false
        var sample = 1
        while (maxOf(size.outWidth, size.outHeight) / (sample * 2) >= 2000) sample *= 2
        val decoded = BitmapFactory.decodeFile(src.path, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return false
        val bitmap = if (decoded.config == Bitmap.Config.ARGB_8888) decoded else decoded.copy(Bitmap.Config.ARGB_8888, false) ?: return false
        val w = bitmap.width
        val h = bitmap.height
        if (w < 48 || h < 48) {
            bitmap.recycle()
            return false
        }
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        val lum = FloatArray(w * h)
        for (i in pixels.indices) {
            val p = pixels[i]
            lum[i] = 0.299f * ((p shr 16) and 0xFF) + 0.587f * ((p shr 8) and 0xFF) + 0.114f * (p and 0xFF)
        }
        val page = pageIn(lum, w, h)
        val left = page[0]
        val top = page[1]
        val cw = page[2] - page[0]
        val ch = page[3] - page[1]
        if (cw < 32 || ch < 32) {
            bitmap.recycle()
            return false
        }
        // the light over the page, as a coarse grid of what is behind it: read small enough that a
        // shadow across the page shows, and fine enough that the ink does not
        val cell = maxOf(8, minOf(cw, ch) / 20)
        val gw = (cw + cell - 1) / cell
        val gh = (ch + cell - 1) / cell
        val grid = FloatArray(gw * gh)
        val seen = IntArray(gw * gh)
        for (y in 0 until ch) {
            val gy = y / cell
            for (x in 0 until cw) {
                val g = gy * gw + x / cell
                grid[g] += lum[(top + y) * w + (left + x)]
                seen[g]++
            }
        }
        var total = 0.0
        var counted = 0
        for (g in grid.indices) {
            if (seen[g] == 0) continue
            grid[g] /= seen[g]
            total += grid[g].toDouble() * seen[g]
            counted += seen[g]
        }
        val mean = if (counted > 0) (total / counted).toFloat() else 128f
        val gains = FloatArray(cw * ch)
        val hist = IntArray(256)
        for (y in 0 until ch) {
            val fy = (y + 0.5f) / cell - 0.5f
            for (x in 0 until cw) {
                val fx = (x + 0.5f) / cell - 0.5f
                val behind = background(grid, gw, gh, fx, fy)
                var gain = mean / maxOf(behind, 16f)
                if (gain < 0.55f) gain = 0.55f
                if (gain > 1.9f) gain = 1.9f
                val lit = lum[(top + y) * w + (left + x)] * gain
                gains[y * cw + x] = gain
                hist[lit.toInt().coerceIn(0, 255)]++
            }
        }
        // where the paper sits and where the ink does, so the one comes out white and the other dark
        val count = cw * ch
        val lowCut = (count * 0.02f).toInt()
        val highCut = (count * 0.985f).toInt()
        var acc = 0
        var low = 0f
        var high = 255f
        for (b in 0 until 256) {
            acc += hist[b]
            if (acc <= lowCut) low = b.toFloat()
            if (acc <= highCut) high = b.toFloat()
        }
        var scale = if (high - low > 24f) 255f / (high - low) else 1f
        if (scale.isNaN() || scale <= 0f) scale = 1f
        val out = IntArray(count)
        for (y in 0 until ch) {
            for (x in 0 until cw) {
                val i = y * cw + x
                val gain = gains[i]
                val p = pixels[(top + y) * w + (left + x)]
                val r = (((p shr 16) and 0xFF) * gain - low) * scale
                val g = (((p shr 8) and 0xFF) * gain - low) * scale
                val b = ((p and 0xFF) * gain - low) * scale
                out[i] = (0xFF shl 24) or (level(r) shl 16) or (level(g) shl 8) or level(b)
            }
        }
        val scanned = Bitmap.createBitmap(cw, ch, Bitmap.Config.ARGB_8888)
        scanned.setPixels(out, 0, cw, 0, 0, cw, ch)
        val written = runCatching {
            FileOutputStream(dest).use { scanned.compress(Bitmap.CompressFormat.JPEG, 92, it) }
        }.isSuccess
        scanned.recycle()
        bitmap.recycle()
        return written
    }

    /**
     * The page in the picture: left, top, right and bottom, the last two out, a hair in from its
     * edge. The whole picture when no page stands out of what is around it.
     */
    private fun pageIn(lum: FloatArray, w: Int, h: Int): IntArray {
        val whole = intArrayOf(0, 0, w, h)
        val band = maxOf(2, minOf(w, h) / 25)
        var around = 0.0
        var aroundCount = 0
        for (y in 0 until h) {
            for (x in 0 until w) {
                if (x < band || y < band || x >= w - band || y >= h - band) {
                    around += lum[y * w + x]
                    aroundCount++
                }
            }
        }
        var inside = 0.0
        var insideCount = 0
        for (y in h / 4 until h - h / 4) {
            for (x in w / 4 until w - w / 4) {
                inside += lum[y * w + x]
                insideCount++
            }
        }
        if (aroundCount == 0 || insideCount == 0) return whole
        val surround = (around / aroundCount).toFloat()
        val middle = (inside / insideCount).toFloat()
        // no page standing out of its surround: the picture is the page
        if (middle < surround + 18f) return whole
        val between = (surround + middle) / 2f
        val rowCount = IntArray(h)
        val colCount = IntArray(w)
        for (y in 0 until h) {
            val base = y * w
            for (x in 0 until w) {
                if (lum[base + x] > between) {
                    rowCount[y]++
                    colCount[x]++
                }
            }
        }
        var top = -1
        var bottom = -1
        for (y in 0 until h) {
            if (rowCount[y] * 2 > w) {
                if (top < 0) top = y
                bottom = y + 1
            }
        }
        var left = -1
        var right = -1
        for (x in 0 until w) {
            if (colCount[x] * 2 > h) {
                if (left < 0) left = x
                right = x + 1
            }
        }
        if (top < 0 || left < 0) return whole
        // a sliver is a misread, not a page
        if (right - left < w * 0.35f || bottom - top < h * 0.35f) return whole
        val inset = maxOf(1, minOf(right - left, bottom - top) / 150)
        return intArrayOf(left + inset, top + inset, right - inset, bottom - inset)
    }

    /** What the light behind the page is, at [fx], [fy] in grid cells: the grid read between its cells. */
    private fun background(grid: FloatArray, gw: Int, gh: Int, fx: Float, fy: Float): Float {
        val x0 = fx.toInt().coerceIn(0, gw - 1)
        val y0 = fy.toInt().coerceIn(0, gh - 1)
        val x1 = (x0 + 1).coerceAtMost(gw - 1)
        val y1 = (y0 + 1).coerceAtMost(gh - 1)
        val tx = (fx - x0).coerceIn(0f, 1f)
        val ty = (fy - y0).coerceIn(0f, 1f)
        val a = grid[y0 * gw + x0] * (1f - tx) + grid[y0 * gw + x1] * tx
        val b = grid[y1 * gw + x0] * (1f - tx) + grid[y1 * gw + x1] * tx
        return a * (1f - ty) + b * ty
    }

    private fun level(v: Float): Int = when {
        v <= 0f -> 0
        v >= 255f -> 255
        else -> v.toInt()
    }
}
