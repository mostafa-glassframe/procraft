package io.github.artcraftandroid.procraft.canvas

import android.graphics.Bitmap

/**
 * The neon style: black paper, every region one flat colour taken from a single vertical ramp, and
 * the lines drawn in a brighter twin of the same ramp with a tight halo under them.
 *
 * The halo is not a change to how the canvas draws. The lines are the template's picture on a locked
 * layer, so the picture is rendered once, when the page is made, with the neon lines and their halo
 * baked in: [lineLayer]. From then on the canvas draws it as it draws any template, and a region
 * filled with [fill] is a plain flat fill.
 */
object Neon {
    /** The ramp's stops by height down the page: deep red at the top, through magenta and purple, to blue. */
    private val Stops = listOf(
        0.00f to 0x8E0010,
        0.25f to 0xC4004A,
        0.50f to 0x9B008A,
        0.72f to 0x5A18D8,
        1.00f to 0x0A7BD8,
    )

    /** How wide the halo reaches, in pixels of a 2048 page, and how strong it is under the lines. */
    private const val HaloSide = 2048f
    private const val HaloReach = 9f
    private const val HaloStrength = 1.9f
    private const val HaloUnder = 0.85f

    /** The ramp's colour at [t] down the page: 0 at its top, 1 at its bottom. */
    fun colour(t: Float): Int {
        val at = if (t < 0f) 0f else if (t > 1f) 1f else t
        for (i in 0 until Stops.size - 1) {
            val (from, a) = Stops[i]
            val (to, b) = Stops[i + 1]
            if (at < from || at > to) continue
            val k = if (to > from) (at - from) / (to - from) else 0f
            val r = ((a shr 16 and 0xFF) + ((b shr 16 and 0xFF) - (a shr 16 and 0xFF)) * k).toInt()
            val g = ((a shr 8 and 0xFF) + ((b shr 8 and 0xFF) - (a shr 8 and 0xFF)) * k).toInt()
            val bl = ((a and 0xFF) + ((b and 0xFF) - (a and 0xFF)) * k).toInt()
            return (r shl 16) or (g shl 8) or bl
        }
        return Stops.last().second
    }

    /** The same colour, brightened for a line drawn in it: the twin the halo is made of. */
    fun brighter(rgb: Int): Int {
        fun up(v: Int): Int = (v * 1.30f + 45f).toInt().coerceAtMost(255)
        return (up(rgb shr 16 and 0xFF) shl 16) or (up(rgb shr 8 and 0xFF) shl 8) or up(rgb and 0xFF)
    }

    /**
     * How far a region's colour is nudged along the ramp, by its index: two regions beside each other
     * at the same height would otherwise come out the same colour and read as one shape. Fixed, not
     * random, so a page looks the same every time it is opened.
     */
    fun nudge(region: Int): Float = ((region * 37) % 11 - 5) / 100f

    /** The colour a region is filled with: the ramp where its number sits, nudged by [region]. */
    fun fill(t: Float, region: Int): Int = colour(t + nudge(region))

    /**
     * [picture] as the neon line layer: black paper, its lines in the bright twin of the ramp, and a
     * halo of the same colour under them, tight to the lines, which is what makes them read as light
     * rather than as paint. Opaque, so it covers the paper it sits on.
     */
    fun lineLayer(picture: Bitmap): Bitmap {
        val w = picture.width
        val h = picture.height
        val px = IntArray(w * h)
        picture.getPixels(px, 0, w, 0, 0, w, h)
        val ink = ByteArray(w * h)
        for (i in 0 until w * h) {
            val c = px[i]
            val a = c ushr 24 and 0xFF
            val lum = (((c shr 16 and 0xFF) * 299 + (c shr 8 and 0xFF) * 587 + (c and 0xFF) * 114) / 1000)
            val v = (lum * a + 255 * (255 - a)) / 255
            ink[i] = if (v < 128) 1 else 0
        }
        val reach = (HaloReach * maxOf(w, h) / HaloSide).toInt().coerceAtLeast(1)
        val halo = blur(ink, w, h, reach)
        // the ramp down the page, one row at a time: the line's colour and its halo are the same row's
        val out = IntArray(w * h)
        for (y in 0 until h) {
            val base = brighter(colour(y / (h - 1).toFloat().coerceAtLeast(1f)))
            val line = (0xFF shl 24) or base
            for (x in 0 until w) {
                val i = y * w + x
                if (ink[i].toInt() != 0) {
                    out[i] = line
                    continue
                }
                val glow = (halo[i] * HaloStrength).coerceIn(0f, 1f) * HaloUnder
                if (glow <= 0f) {
                    out[i] = 0xFF000000.toInt()
                    continue
                }
                fun mix(v: Int): Int = (v * glow).toInt().coerceIn(0, 255)
                out[i] = (0xFF shl 24) or (mix(base shr 16 and 0xFF) shl 16) or
                    (mix(base shr 8 and 0xFF) shl 8) or mix(base and 0xFF)
            }
        }
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
    }

    /** [mask] (1 where ink) blurred to a 0..1 falloff over [reach] pixels: a box blur, twice. */
    private fun blur(mask: ByteArray, w: Int, h: Int, reach: Int): FloatArray {
        val one = FloatArray(w * h)
        for (i in mask.indices) one[i] = if (mask[i].toInt() != 0) 1f else 0f
        var a = one
        repeat(2) { a = box(a, w, h, reach) }
        return a
    }

    /** [src] blurred across and down by [reach] pixels, edges held. */
    private fun box(src: FloatArray, w: Int, h: Int, reach: Int): FloatArray {
        val across = FloatArray(w * h)
        val span = reach * 2 + 1
        for (y in 0 until h) {
            val row = y * w
            var sum = 0f
            for (x in -reach..reach) sum += src[row + x.coerceIn(0, w - 1)]
            for (x in 0 until w) {
                across[row + x] = sum / span
                sum -= src[row + (x - reach).coerceIn(0, w - 1)]
                sum += src[row + (x + reach + 1).coerceIn(0, w - 1)]
            }
        }
        val down = FloatArray(w * h)
        for (x in 0 until w) {
            var sum = 0f
            for (y in -reach..reach) sum += across[y.coerceIn(0, h - 1) * w + x]
            for (y in 0 until h) {
                down[y * w + x] = sum / span
                sum -= across[(y - reach).coerceIn(0, h - 1) * w + x]
                sum += across[(y + reach + 1).coerceIn(0, h - 1) * w + x]
            }
        }
        return down
    }
}
