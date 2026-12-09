package io.github.artcraftandroid.procraft.canvas

import android.graphics.Bitmap

/**
 * The colour a template's lines are drawn in, for the styles that keep the template's own lines:
 * plain and numbered. The ink takes the colour and the paper is left alone, so a page opens with its
 * lines in the colour he chose instead of black.
 *
 * Neon draws its own lines from its ramp and takes no line colour.
 */
object LineColour {
    /**
     * No outline at all: the ink is taken out of the picture rather than coloured, so a page opens as
     * bare paper. Not a colour, so it never reaches the mix in [tint].
     */
    const val NONE: Int = -1

    /**
     * The colours offered, black first: the one a template opens in unless he has picked another,
     * which is remembered for the next one. [NONE] last: the outline switched off.
     */
    val swatches: List<Pair<Int, String>> = listOf(
        0x000000 to "Black",
        0x1E4F8F to "Blue",
        0x8E1B2E to "Crimson",
        0x1F5C3A to "Green",
        0x4B2A6B to "Violet",
        0x7A4A1E to "Brown",
        NONE to "None",
    )

    /**
     * [picture] with its ink in [rgb]: each pixel is mixed towards the colour by how dark it is, so
     * black lines come out the colour whole, a soft edge keeps its softness, and the paper is left
     * as it was. Black is the picture itself, given back untouched. [NONE] paints the ink out to the
     * paper instead: every pixel with ink in it comes back white, so no line and no soft edge is left.
     */
    fun tint(picture: Bitmap, rgb: Int): Bitmap {
        if (rgb == 0) return picture
        val w = picture.width
        val h = picture.height
        val px = IntArray(w * h)
        picture.getPixels(px, 0, w, 0, 0, w, h)
        val r = (rgb shr 16) and 0xFF
        val g = (rgb shr 8) and 0xFF
        val b = rgb and 0xFF
        val out = IntArray(w * h)
        for (i in px.indices) {
            val c = px[i]
            val a = (c ushr 24) and 0xFF
            val red = (c shr 16) and 0xFF
            val green = (c shr 8) and 0xFF
            val blue = c and 0xFF
            val lum = (red * 299 + green * 587 + blue * 114) / 1000
            // clear paper reads as white, as the page's own reading of the picture does
            val v = (lum * a + 255 * (255 - a)) / 255
            val t = 1f - v / 255f
            out[i] = if (t <= 0.02f) c else if (rgb == NONE) {
                // no outline: the ink is painted out to the paper rather than coloured, so not even a
                // soft edge of it is left. Fading its opacity instead left a grey ghost of every line
                (a shl 24) or 0x00FFFFFF
            } else {
                fun mix(base: Int, to: Int): Int = (base + (to - base) * t).toInt().coerceIn(0, 255)
                (a shl 24) or (mix(red, r) shl 16) or (mix(green, g) shl 8) or mix(blue, b)
            }
        }
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
    }

    /**
     * [picture] as ink and nothing else: each pixel comes back in [rgb], as opaque as its ink is dark,
     * and the paper round it is left clear. A page drawn from this carries no sheet of its own, so the
     * sheet it shows is the canvas's background colour, whatever he sets that to, and a background
     * left with no colour leaves the page with none either. The clear paper is kept white under its
     * clearness rather than black: a fill reads the paper's tone to know where a shape stops, and a
     * black it read as the ink's would walk straight through the lines.
     */
    fun inkOnly(picture: Bitmap, rgb: Int): Bitmap {
        val w = picture.width
        val h = picture.height
        val px = IntArray(w * h)
        picture.getPixels(px, 0, w, 0, 0, w, h)
        val r = (rgb shr 16) and 0xFF
        val g = (rgb shr 8) and 0xFF
        val b = rgb and 0xFF
        val out = IntArray(w * h)
        for (i in px.indices) {
            if (rgb == NONE) {
                out[i] = 0
                continue
            }
            val c = px[i]
            val a = (c ushr 24) and 0xFF
            val lum = (((c shr 16) and 0xFF) * 299 + ((c shr 8) and 0xFF) * 587 + (c and 0xFF) * 114) / 1000
            // clear paper reads as white, as tint reads it
            val v = (lum * a + 255 * (255 - a)) / 255
            val ink = 255 - v
            out[i] = if (ink <= 0) 0x00FFFFFF else (ink shl 24) or (r shl 16) or (g shl 8) or b
        }
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
    }
}
