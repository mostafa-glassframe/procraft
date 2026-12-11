package io.github.artcraftandroid.procraft.canvas

/**
 * A page numbered in its template's own colours.
 *
 * The template says which colour each shape sits on; that is all it says. A drawing has many more
 * shapes than a picture has colours, and two shapes that touch must not share one or the page reads
 * as a single flat mass with no numbers in it. So each of the template's colours is stepped light,
 * base and dark, and every shape takes the step of its own colour that none of its neighbours has.
 *
 * One number is still one colour: [colours] indexes [palette], which is this page's own.
 */
class Own(val palette: IntArray, val colours: IntArray)

object NumberingOwn {

    /**
     * The colours for [page], whose shapes sit on [target] (an index into [own]), stepped so that no
     * two shapes that touch share one. A shape the map does not cover ([target] below zero) takes the
     * nearest colour that fits beside its neighbours.
     */
    fun stepped(page: Numbering.Page, target: IntArray, own: IntArray): Own {
        val count = page.count
        val areas = IntArray(count + 1)
        for (l in page.labels) if (l in 1..count) areas[l] += 1
        val families = Array(own.size) { i -> steps(own[i]) }
        // the biggest shapes choose first, so the steps a page has most of are the ones it shows
        val order = (1..count).sortedWith(compareByDescending<Int> { areas[it] }.thenBy { it })
        val taken = IntArray(count + 1)
        val palette = ArrayList<Int>()
        palette.add(0)
        for (r in order) {
            // the colours a neighbour already wears, not the palette slots they sit in: taken holds
            // indices, so the index has to be resolved before it can be compared with a colour
            val near = HashSet<Int>()
            for (n in page.touches.getOrElse(r) { IntArray(0) }) {
                if (n == r) continue
                val t = taken[n]
                if (t > 0 && t < palette.size) near.add(palette[t])
            }
            val base = target.getOrElse(r) { -1 }
            var pick = 0
            var best = Double.MAX_VALUE
            for (i in families.indices) {
                // the shape's own colour first, and its base step before its lighter and darker ones
                val away = if (base < 0) 0.0 else distance(families[i][1], own[if (base < own.size) base else 0])
                for (k in 0 until 3) {
                    val c = families[i][k]
                    if (c in near) continue
                    // the base step first, then its lighter one, then its darker: a page of nothing
                    // but the lightest step reads washed out
                    val step = when (k) { 1 -> 0.0; 0 -> 1.5; else -> 3.0 }
                    val cost = (if (i == base) 0.0 else 60.0) + away + step
                    if (cost < best) { best = cost; pick = c }
                }
            }
            if (pick == 0) pick = own.getOrElse(if (base < 0) 0 else base) { 0 }
            var index = palette.indexOf(pick)
            if (index <= 0) { palette.add(pick); index = palette.size - 1 }
            taken[r] = index
        }
        return Own(palette.toIntArray(), taken)
    }

    /** [c] lightened, [c] itself, and [c] darkened: the three a shape may take. */
    private fun steps(c: Int): IntArray {
        val r = (c shr 16) and 0xFF
        val g = (c shr 8) and 0xFF
        val b = c and 0xFF
        val max = maxOf(r, g, b).toDouble() / 255.0
        val min = minOf(r, g, b).toDouble() / 255.0
        var h = 0.0
        var s = if (max <= 0.0) 0.0 else (max - min) / max
        val v = max
        if (max > min) {
            // the chroma in the same 0..1 units as the channels: a divisor 255 times too large here
        // collapsed every colour's hue towards red, so a blue stepped into a pink
        val d = max - min
            h = when (max) {
                r / 255.0 -> 60.0 * (((g - b) / 255.0) / d % 6.0)
                g / 255.0 -> 60.0 * (((b - r) / 255.0) / d + 2.0)
                else -> 60.0 * (((r - g) / 255.0) / d + 4.0)
            }
            if (h < 0) h += 360.0
        }
        // light, base and a very slight darker step: the page should read pastel and airy, not heavy.
        // A colour already dark is stepped up instead of further down, so nothing goes muddy.
        val third = if (v < 0.35) hsv(h, maxOf(0.0, s - 0.10), minOf(1.0, v + 0.32))
        else hsv(h, minOf(1.0, s + 0.03), maxOf(0.0, v - 0.07))
        return intArrayOf(
            hsv(h, maxOf(0.0, s - 0.06), minOf(1.0, v + 0.16)),
            hsv(h, s, v),
            third,
        )
    }

    private fun hsv(h: Double, s: Double, v: Double): Int {
        val c = v * s
        val x = c * (1 - Math.abs((h / 60.0) % 2 - 1))
        val m = v - c
        val (r, g, b) = when {
            h < 60 -> Triple(c, x, 0.0)
            h < 120 -> Triple(x, c, 0.0)
            h < 180 -> Triple(0.0, c, x)
            h < 240 -> Triple(0.0, x, c)
            h < 300 -> Triple(x, 0.0, c)
            else -> Triple(c, 0.0, x)
        }
        return (((r + m) * 255).toInt() shl 16) or (((g + m) * 255).toInt() shl 8) or ((b + m) * 255).toInt()
    }

    private fun distance(a: Int, b: Int): Double {
        val dr = ((a shr 16) and 0xFF) - ((b shr 16) and 0xFF)
        val dg = ((a shr 8) and 0xFF) - ((b shr 8) and 0xFF)
        val db = (a and 0xFF) - (b and 0xFF)
        return Math.sqrt((dr * dr + dg * dg + db * db).toDouble())
    }
}
