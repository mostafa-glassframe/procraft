package io.github.artcraftandroid.procraft.gallery

/**
 * The cut itself, apart from Android: the subject's pixels with the mask's alpha, at the photo's own
 * size. Pure arrays, so it can be run and measured off the phone.
 *
 * The memory it takes is the point of this file: a photo read at the app's 1.5 megapixel cap is
 * 6 MB of pixels, and the guided filter that lands the edge on the real edge used to hold eight
 * more full-size arrays at once (48 MB) plus two scratch arrays per pass. It now holds four and one
 * scratch, computing each box mean in place, because this runs in the second after the photo picker
 * closes, when the phone is least willing to give memory away.
 */
object SubjectCut {

    /** A box mean of [src] into [dst], [r] to each side, the edges repeating; [rows] is scratch. */
    fun boxInto(dst: FloatArray, src: FloatArray, w: Int, h: Int, r: Int, rows: FloatArray) {
        val k = 2 * r + 1
        for (y in 0 until h) {
            var sum = 0f
            val base = y * w
            for (i in -r..r) sum += src[base + i.coerceIn(0, w - 1)]
            for (x in 0 until w) {
                rows[base + x] = sum / k
                sum += src[base + (x + r + 1).coerceIn(0, w - 1)] - src[base + (x - r).coerceIn(0, w - 1)]
            }
        }
        for (x in 0 until w) {
            var sum = 0f
            for (i in -r..r) sum += rows[i.coerceIn(0, h - 1) * w + x]
            for (y in 0 until h) {
                dst[y * w + x] = sum / k
                sum += rows[(y + r + 1).coerceIn(0, h - 1) * w + x] - rows[(y - r).coerceIn(0, h - 1) * w + x]
            }
        }
    }

    /**
     * [p], refined as a guided filter of the guide [i] would refine it: box means only, no Gaussians.
     * Four full-size arrays and one scratch, and every pass writes in place.
     */
    fun guidedAlpha(i: FloatArray, p: FloatArray, w: Int, h: Int, r: Int, eps: Float, rows: FloatArray): FloatArray {
        val n = w * h
        val mp = FloatArray(n)
        boxInto(mp, p, w, h, r, rows)
        val mi = FloatArray(n)
        boxInto(mi, i, w, h, r, rows)
        val mii = FloatArray(n)
        for (k in 0 until n) mii[k] = i[k] * i[k]
        boxInto(mii, mii, w, h, r, rows)
        val mip = FloatArray(n)
        for (k in 0 until n) mip[k] = i[k] * p[k]
        boxInto(mip, mip, w, h, r, rows)
        for (k in 0 until n) {
            val variance = mii[k] - mi[k] * mi[k]
            val covariance = mip[k] - mi[k] * mp[k]
            val a = covariance / (variance + eps)
            mii[k] = a
            mip[k] = mp[k] - a * mi[k]
        }
        boxInto(mii, mii, w, h, r, rows)
        boxInto(mip, mip, w, h, r, rows)
        for (k in 0 until n) mi[k] = mii[k] * i[k] + mip[k]
        return mi
    }

    /**
     * [a] with only the largest connected part of what is in front kept: the subject, not its litter.
     * [out] is written and returned, so no fifth array is made.
     */
    fun keepLargest(a: FloatArray, w: Int, h: Int, out: FloatArray): FloatArray {
        val n = w * h
        val label = IntArray(n)
        val stack = IntArray(n)
        var marks = 0
        var best = 0
        var bestSize = 0
        for (start in 0 until n) {
            if (a[start] < 0.5f || label[start] != 0) continue
            marks++
            var top = 0
            stack[top++] = start
            label[start] = marks
            var size = 0
            while (top > 0) {
                val at = stack[--top]
                size++
                val y = at / w
                val x = at % w
                for (dy in -1..1) {
                    for (dx in -1..1) {
                        val ny = y + dy
                        val nx = x + dx
                        if (ny < 0 || nx < 0 || ny >= h || nx >= w) continue
                        val at2 = ny * w + nx
                        if (a[at2] >= 0.5f && label[at2] == 0) {
                            label[at2] = marks
                            stack[top++] = at2
                        }
                    }
                }
            }
            if (size > bestSize) {
                bestSize = size
                best = marks
            }
        }
        java.util.Arrays.fill(out, 0f)
        if (best == 0) return out
        for (k in 0 until n) if (label[k] == best) out[k] = a[k]
        return out
    }

    /**
     * [pixels] of a [w] x [h] photo, its subject's alpha taken from [mask] ([side] square), [soft]
     * keeping the refined edge as it is and not [soft] cutting it clean with a pixel of anti-alias.
     * Returns the pixels, which may be the very array handed in; the caller makes the bitmap.
     */
    fun cutPixels(pixels: IntArray, w: Int, h: Int, mask: FloatArray, side: Int, soft: Boolean): IntArray {
        val n = w * h
        // the mask at the photo's own size
        var alpha = FloatArray(n)
        for (y in 0 until h) {
            val my = (y.toLong() * side / h).toInt().coerceIn(0, side - 1)
            for (x in 0 until w) {
                val mx = (x.toLong() * side / w).toInt().coerceIn(0, side - 1)
                alpha[y * w + x] = mask[my * side + mx]
            }
        }
        // refined against the photo's own luma, so the edge lands on the real edge
        val luma = FloatArray(n)
        for (i in 0 until n) {
            val p = pixels[i]
            luma[i] = (0.2126f * ((p shr 16) and 0xFF) + 0.7152f * ((p shr 8) and 0xFF) + 0.0722f * (p and 0xFF)) / 255f
        }
        val rows = FloatArray(n)
        alpha = guidedAlpha(luma, alpha, w, h, 8, 1e-3f, rows)
        alpha = keepLargest(alpha, w, h, rows)
        if (!soft) {
            for (i in 0 until n) alpha[i] = if (alpha[i] >= 0.5f) 1f else 0f
        }
        // the luma array is free again by now, and the box's scratch must not be the array it writes
        boxInto(alpha, alpha, w, h, 1, luma)
        // the photo's pixels are the output's own array: the caller is done with them, and one more
        // full-size array is one more megabyte the phone has to find at the worst moment
        for (i in 0 until n) {
            val a = (alpha[i].coerceIn(0f, 1f) * 255f).toInt()
            pixels[i] = if (a <= 0) 0 else (pixels[i] and 0x00FFFFFF) or (a shl 24)
        }
        return pixels
    }
}
