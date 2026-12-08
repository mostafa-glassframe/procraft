package io.github.artcraftandroid.procraft.canvas

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import kotlin.math.sqrt
import java.io.File
import java.io.FileOutputStream

/**
 * A photographed page made to look scanned: squared up from four corners the painter can move, the
 * light over it evened out, its levels stretched, and its colour kept, dropped to grey or taken to
 * black and white.
 *
 * What it does, exactly: it reads the picture at up to 2400 pixels on its long side, finds the page
 * as the largest bright area to offer as the corners to start from, then maps the four corners onto
 * a rectangle (a real perspective warp: each pixel of the page is read back out of the photograph),
 * evens out the light with a local background estimate so a shadow across the page lifts, and
 * stretches the levels so the paper comes out white and the ink dark.
 */
object DocumentScan {

    /** How a scanned page comes out. */
    enum class Mode { COLOUR, GREY, INK }

    /** The most pixels a scanned page is worked at, on its long side. */
    private const val MOST = 2400

    /** The most pixels the corner screen's picture is shown at, on its long side. */
    private const val PREVIEW_MOST = 1400

    /** The page's four corners, left-top, right-top, right-bottom, left-bottom, 0..1 of [src]'s sides. */
    fun cornersOf(src: File): FloatArray {
        val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(src.path, size)
        if (size.outWidth <= 0 || size.outHeight <= 0) return unitSquare()
        val small = decode(src, 900) ?: return unitSquare()
        val w = small.width
        val h = small.height
        val pixels = IntArray(w * h)
        small.getPixels(pixels, 0, w, 0, 0, w, h)
        small.recycle()
        val lum = FloatArray(w * h)
        for (i in pixels.indices) {
            val p = pixels[i]
            lum[i] = 0.299f * ((p shr 16) and 0xFF) + 0.587f * ((p shr 8) and 0xFF) + 0.114f * (p and 0xFF)
        }
        val page = pageIn(lum, w, h)
        val inset = 0.004f
        val left = (page[0].toFloat() / w + inset).coerceIn(0f, 1f)
        val top = (page[1].toFloat() / h + inset).coerceIn(0f, 1f)
        val right = (page[2].toFloat() / w - inset).coerceIn(0f, 1f)
        val bottom = (page[3].toFloat() / h - inset).coerceIn(0f, 1f)
        if (right - left < 0.05f || bottom - top < 0.05f) return unitSquare()
        return floatArrayOf(left, top, right, top, right, bottom, left, bottom)
    }

    /** The whole picture as its corners: no page stood out of what is around it. */
    private fun unitSquare(): FloatArray = floatArrayOf(0f, 0f, 1f, 0f, 1f, 1f, 0f, 1f)

    /** [src] small enough for the corner screen to show. */
    fun preview(src: File): Bitmap? = decode(src, PREVIEW_MOST)

    /** [src]'s page squared up from [quad] and scanned as [mode] into [dest]; false when it could not be read or written. */
    fun square(src: File, quad: FloatArray, mode: Mode, dest: File): Boolean {
        val bitmap = decode(src, MOST) ?: return false
        val squared = warped(bitmap, quad)
        bitmap.recycle()
        if (squared == null) return false
        val cleaned = cleaned(squared, mode)
        if (cleaned !== squared) squared.recycle()
        val written = runCatching {
            FileOutputStream(dest).use { cleaned.compress(Bitmap.CompressFormat.JPEG, 92, it) }
        }.isSuccess
        cleaned.recycle()
        return written
    }

    /** [src] scanned with the page as it was found, in colour. */
    fun scan(src: File, dest: File): Boolean = square(src, cornersOf(src), Mode.COLOUR, dest)

    /** [src] read at most [most] pixels on its long side. */
    private fun decode(src: File, most: Int): Bitmap? {
        val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(src.path, size)
        if (size.outWidth <= 0 || size.outHeight <= 0) return null
        var sample = 1
        while (maxOf(size.outWidth, size.outHeight) / (sample * 2) >= most) sample *= 2
        val raw = BitmapFactory.decodeFile(src.path, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return null
        val decoded = turned(raw, src)
        if (decoded.config == Bitmap.Config.ARGB_8888) return decoded
        val copy = decoded.copy(Bitmap.Config.ARGB_8888, false)
        decoded.recycle()
        return copy
    }

    /**
     * [bitmap] the way the camera held the phone, from the photo's EXIF orientation.
     *
     * The decode used to ignore the tag, so a photo whose EXIF says "turn this" was laid out
     * sideways: the same sheet could come out a quarter turn from one shot to the next.
     */
    private fun turned(bitmap: Bitmap, src: File): Bitmap {
        val degrees = runCatching {
            when (android.media.ExifInterface(src.path).getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION, android.media.ExifInterface.ORIENTATION_NORMAL)) {
                android.media.ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                android.media.ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                android.media.ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        }.getOrDefault(0f)
        if (degrees == 0f) return bitmap
        val matrix = android.graphics.Matrix().apply { postRotate(degrees) }
        val out = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (out != bitmap) bitmap.recycle()
        return out
    }

    /** [src]'s page, [quad] of its sides (0..1), laid out as a rectangle: each of its pixels read back out of [src]. */
    private fun warped(src: Bitmap, quad: FloatArray): Bitmap? {
        if (quad.size < 8) return null
        val w = src.width.toFloat()
        val h = src.height.toFloat()
        val p = FloatArray(8)
        for (i in 0 until 4) {
            p[i * 2] = quad[i * 2].coerceIn(0f, 1f) * w
            p[i * 2 + 1] = quad[i * 2 + 1].coerceIn(0f, 1f) * h
        }
        val top = length(p[0], p[1], p[2], p[3])
        val bottom = length(p[6], p[7], p[4], p[5])
        val left = length(p[0], p[1], p[6], p[7])
        val right = length(p[2], p[3], p[4], p[5])
        var outW = maxOf(top, bottom).toInt()
        var outH = maxOf(left, right).toInt()
        if (outW < 32 || outH < 32) return null
        val over = maxOf(outW, outH).toFloat() / MOST
        if (over > 1f) {
            outW = (outW / over).toInt().coerceAtLeast(32)
            outH = (outH / over).toInt().coerceAtLeast(32)
        }
        val m = homography(p) ?: return null
        val pixels = IntArray(src.width * src.height)
        src.getPixels(pixels, 0, src.width, 0, 0, src.width, src.height)
        val out = IntArray(outW * outH)
        for (y in 0 until outH) {
            val v = (y + 0.5f) / outH
            for (x in 0 until outW) {
                val u = (x + 0.5f) / outW
                val den = m[6] * u + m[7] * v + 1f
                if (den > -0.000001f && den < 0.000001f) continue
                val sx = (m[0] * u + m[1] * v + m[2]) / den
                val sy = (m[3] * u + m[4] * v + m[5]) / den
                out[y * outW + x] = sample(pixels, src.width, src.height, sx, sy)
            }
        }
        val made = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        made.setPixels(out, 0, outW, 0, 0, outW, outH)
        return made
    }

    /**
     * The transform taking the unit square onto [p] (left-top, right-top, right-bottom, left-bottom,
     * each x and y): a, b, c, d, e, f, g, h, as x = (a u + b v + c) / (g u + h v + 1).
     */
    private fun homography(p: FloatArray): FloatArray? {
        val x0 = p[0]
        val y0 = p[1]
        val x1 = p[2]
        val y1 = p[3]
        val x2 = p[4]
        val y2 = p[5]
        val x3 = p[6]
        val y3 = p[7]
        val a1 = x1 - x2
        val b1 = x3 - x2
        val c1 = x2 - x1 - x3 + x0
        val a2 = y1 - y2
        val b2 = y3 - y2
        val c2 = y2 - y1 - y3 + y0
        val det = a1 * b2 - a2 * b1
        var g = 0f
        var hh = 0f
        if (det > 0.000001f || det < -0.000001f) {
            g = (c1 * b2 - c2 * b1) / det
            hh = (a1 * c2 - a2 * c1) / det
        }
        if (!g.isFinite() || !hh.isFinite()) {
            g = 0f
            hh = 0f
        }
        val a = x1 - x0 + x1 * g
        val b = x3 - x0 + x3 * hh
        val c = x0
        val d = y1 - y0 + y1 * g
        val e = y3 - y0 + y3 * hh
        val f = y0
        return floatArrayOf(a, b, c, d, e, f, g, hh)
    }

    private fun length(x0: Float, y0: Float, x1: Float, y1: Float): Float {
        val dx = x1 - x0
        val dy = y1 - y0
        return kotlin.math.sqrt(dx * dx + dy * dy)
    }

    /** The colour at ([sx], [sy]) in [pixels], read between its pixels. */
    private fun sample(pixels: IntArray, w: Int, h: Int, sx: Float, sy: Float): Int {
        val x = sx.coerceIn(0f, w - 1.001f)
        val y = sy.coerceIn(0f, h - 1.001f)
        val x0 = x.toInt()
        val y0 = y.toInt()
        val x1 = (x0 + 1).coerceAtMost(w - 1)
        val y1 = (y0 + 1).coerceAtMost(h - 1)
        val tx = x - x0
        val ty = y - y0
        val p00 = pixels[y0 * w + x0]
        val p10 = pixels[y0 * w + x1]
        val p01 = pixels[y1 * w + x0]
        val p11 = pixels[y1 * w + x1]
        val r = mix(mix((p00 shr 16) and 0xFF, (p10 shr 16) and 0xFF, tx), mix((p01 shr 16) and 0xFF, (p11 shr 16) and 0xFF, tx), ty)
        val g = mix(mix((p00 shr 8) and 0xFF, (p10 shr 8) and 0xFF, tx), mix((p01 shr 8) and 0xFF, (p11 shr 8) and 0xFF, tx), ty)
        val b = mix(mix(p00 and 0xFF, p10 and 0xFF, tx), mix(p01 and 0xFF, p11 and 0xFF, tx), ty)
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }

    private fun mix(a: Int, b: Int, t: Float): Int = (a + (b - a) * t).toInt().coerceIn(0, 255)

    /**
     * [src] with the light over it evened out and the paper taken to white, as [mode] has it.
     *
     * The order matters and it is the whole of the scanner's look. The light is read as a coarse
     * grid of what is behind the page, and each cell is its HIGH percentile, not its mean: a mean
     * is dragged down by the ink in the cell, the gain then rises around every stroke, and that is
     * the bright ring that used to follow the writing. The page's white point is then taken from
     * the page itself, so the paper lands white whatever the light was and whatever else is in the
     * frame. Black and white is a local cut on that page rather than one number for the whole
     * sheet, with a soft edge, so a pencil line survives and the paper does not go black.
     */
    private fun cleaned(src: Bitmap, mode: Mode): Bitmap {
        val w = src.width
        val h = src.height
        val pixels = IntArray(w * h)
        src.getPixels(pixels, 0, w, 0, 0, w, h)
        val lum = FloatArray(w * h)
        for (i in pixels.indices) {
            val p = pixels[i]
            lum[i] = 0.299f * ((p shr 16) and 0xFF) + 0.587f * ((p shr 8) and 0xFF) + 0.114f * (p and 0xFF)
        }

        // what is behind the page, cell by cell: the cell's high percentile, so the ink inside the
        // cell cannot drag it down
        val cell = maxOf(8, minOf(w, h) / 20)
        val gw = (w + cell - 1) / cell
        val gh = (h + cell - 1) / cell
        val grid = FloatArray(gw * gh)
        val scratch = FloatArray(cell * cell)
        for (gy in 0 until gh) {
            for (gx in 0 until gw) {
                var n = 0
                val yEnd = minOf(h, (gy + 1) * cell)
                val xEnd = minOf(w, (gx + 1) * cell)
                for (y in gy * cell until yEnd) {
                    val base = y * w
                    for (x in gx * cell until xEnd) scratch[n++] = lum[base + x]
                }
                grid[gy * gw + gx] = if (n == 0) 255f else percentile(scratch, n, 0.85f)
            }
        }
        var total = 0.0
        for (g in grid.indices) total += grid[g]
        val mean = if (grid.isNotEmpty()) (total / grid.size).toFloat() else 128f

        // the page under even light: every pixel divided by what is behind it. The gain is read
        // again where it is used rather than kept in a page-sized array: at 2400 px one FloatArray
        // of this size is 23 MB, and the phone has to hold the bitmap as well.
        val lit = FloatArray(w * h)
        for (y in 0 until h) {
            val fy = (y + 0.5f) / cell - 0.5f
            val base = y * w
            for (x in 0 until w) {
                val fx = (x + 0.5f) / cell - 0.5f
                val behind = background(grid, gw, gh, fx, fy)
                lit[base + x] = lum[base + x] * gainOf(mean, behind)
            }
        }
        // the paper is most of a page: its 90th percentile is the white point, so the paper comes
        // out white and the ink keeps the distance from it that it had
        val sample = FloatArray((lit.size + 6) / 7)
        var taken = 0
        var at = 0
        while (at < lit.size) {
            sample[taken++] = lit[at]
            at += 7
        }
        val paper = maxOf(percentile(sample, taken, 0.90f), 24f)
        val toWhite = 252f / paper

        val out = IntArray(w * h)
        if (mode == Mode.INK) {
            val page = FloatArray(w * h)
            for (i in page.indices) page[i] = 255f * Math.pow((lit[i] * toWhite / 255f).coerceIn(0f, 1f).toDouble(), 1.15).toFloat()
            // the cut under each pixel is its neighbourhood's own, so a shadow and a bright patch
            // are read the same way; the soft edge keeps the strokes from stair-stepping
            val cutCell = maxOf(8, minOf(w, h) / 96)
            val cw = (w + cutCell - 1) / cutCell
            val ch = (h + cutCell - 1) / cutCell
            val cutGrid = FloatArray(cw * ch)
            for (cy in 0 until ch) {
                for (cx in 0 until cw) {
                    var n = 0.0
                    var sum = 0.0
                    var sumSq = 0.0
                    val yEnd = minOf(h, (cy + 1) * cutCell)
                    val xEnd = minOf(w, (cx + 1) * cutCell)
                    for (y in cy * cutCell until yEnd) {
                        val base = y * w
                        for (x in cx * cutCell until xEnd) {
                            val v = page[base + x].toDouble()
                            sum += v
                            sumSq += v * v
                            n += 1.0
                        }
                    }
                    val m = if (n > 0) (sum / n).toFloat() else 255f
                    val sd = if (n > 0) sqrt(maxOf(sumSq / n - (sum / n) * (sum / n), 0.0)).toFloat() else 0f
                    // Sauvola: the cut sits below the local mean, further below where the patch has
                    // texture (ink) and close to it where the patch is blank paper
                    cutGrid[cy * cw + cx] = m * (1f + 0.20f * (sd / 64f - 1f))
                }
            }
            for (y in 0 until h) {
                val fy = (y + 0.5f) / cutCell - 0.5f
                val base = y * w
                for (x in 0 until w) {
                    val fx = (x + 0.5f) / cutCell - 0.5f
                    val cut = background(cutGrid, cw, ch, fx, fy)
                    val soft = ((page[base + x] - cut) / 12f + 0.5f).coerceIn(0f, 1f)
                    val g = (255f * soft).toInt().coerceIn(0, 255)
                    out[base + x] = (0xFF shl 24) or (g shl 16) or (g shl 8) or g
                }
            }
            val made = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            made.setPixels(out, 0, w, 0, 0, w, h)
            return made
        }

        for (y in 0 until h) {
            val fy = (y + 0.5f) / cell - 0.5f
            val base = y * w
            for (x in 0 until w) {
                val i = base + x
                val gain = gainOf(mean, background(grid, gw, gh, (x + 0.5f) / cell - 0.5f, fy)) * toWhite
                val p = pixels[i]
                val r = shade(((p shr 16) and 0xFF) * gain)
                val g = shade(((p shr 8) and 0xFF) * gain)
                val b = shade((p and 0xFF) * gain)
                out[i] = when (mode) {
                    Mode.COLOUR -> (0xFF shl 24) or (r shl 16) or (g shl 8) or b
                    else -> {
                        val l = ((r * 299 + g * 587 + b * 114) / 1000).coerceIn(0, 255)
                        (0xFF shl 24) or (l shl 16) or (l shl 8) or l
                    }
                }
            }
        }
        val made = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        made.setPixels(out, 0, w, 0, 0, w, h)
        return made
    }

    /** How much the light behind a pixel is lifted, kept inside the range a page is lit in. */
    private fun gainOf(mean: Float, behind: Float): Float {
        var gain = mean / maxOf(behind, 16f)
        if (gain < 0.75f) gain = 0.75f
        if (gain > 1.6f) gain = 1.6f
        return gain
    }

    /** [v] with a little depth taken back into the ink, the way a page reads rather than flat. */
    private fun shade(v: Float): Int {
        val t = (v / 255f).coerceIn(0f, 1f)
        return (255f * Math.pow(t.toDouble(), 1.15).toFloat()).toInt().coerceIn(0, 255)
    }

    /** The [p] quantile of the first [n] values of [values], sorting it in place. */
    private fun percentile(values: FloatArray, n: Int, p: Float): Float {
        if (n <= 0) return 0f
        java.util.Arrays.sort(values, 0, n)
        val i = ((n - 1) * p).toInt().coerceIn(0, n - 1)
        return values[i]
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
        // a page stands out of its surround either way: a sheet is darker than the desk around it
        // as often as it is lighter, and this test only ever looked for a brighter one, so a sheet
        // on a white desk was never found and the frame came through whole
        val difference = middle - surround
        if (kotlin.math.abs(difference) < 18f) return whole
        val brighter = difference > 0f
        val between = (surround + middle) / 2f
        val rowCount = IntArray(h)
        val colCount = IntArray(w)
        for (y in 0 until h) {
            val base = y * w
            for (x in 0 until w) {
                val onPage = if (brighter) lum[base + x] > between else lum[base + x] < between
                if (onPage) {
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
