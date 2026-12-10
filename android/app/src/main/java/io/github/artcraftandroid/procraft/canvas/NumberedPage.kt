package io.github.artcraftandroid.procraft.canvas

/**
 * A numbered page: a template split into its regions by [Numbering], each region carrying the
 * palette colour it is to be filled with, which of them are done, and where its number goes.
 *
 * It lives with the project (see [toJson]), so a page reopened has the same regions, the same
 * numbers and the same ones filled. Pure Kotlin over arrays, so it can be made off the main thread
 * and read on it.
 */
class NumberedPage(
    val width: Int,
    val height: Int,
    /** The region each pixel belongs to, 1..[count]; 0 is line art or the paper round the page. */
    val labels: IntArray,
    val count: Int,
    /** The palette index of each region (see [Numbering.palette]); entry 0 is unused. */
    val colours: IntArray,
    /** The regions already filled, by index; entry 0 is unused. */
    val filled: BooleanArray,
    /** Where each region's number goes, in page pixels: [region * 2] is x, [region * 2 + 1] is y. */
    val poles: FloatArray,
    /** How wide each region is at its number, in page pixels; entry 0 is unused. */
    val radii: FloatArray,
    /**
     * The colour each region is filled with, as 0xRRGGBB; entry 0 is unused. A page keeps its own
     * colours, so a palette that changes later never recolours a page already saved. 0 means the
     * page has none of its own and [colours] is read against [Numbering.palette].
     */
    val argb: IntArray = IntArray(count + 1),
    /**
     * The regions filled with a colour he mixed rather than the page's own, by index; entry 0 is
     * unused. Such a shape is no longer the colour its number names, so it carries no number, and
     * [colourOfNumber] answers with the page's colour for that number rather than with his mix.
     */
    val mixed: BooleanArray = BooleanArray(count + 1),
) {
    /** The region under page pixel ([x], [y]), or 0 for ink, paper, or off the page. */
    fun regionAt(x: Int, y: Int): Int =
        if (x < 0 || y < 0 || x >= width || y >= height) 0 else labels[y * width + x]

    /**
     * The nearest region to page pixel ([x], [y]) within [reach] page pixels, or 0 where there is
     * none: a finger that lands on the line between two shapes, or a hair off one, still means the
     * shape it is nearest rather than nothing.
     */
    fun regionNear(x: Int, y: Int, reach: Int): Int {
        var best = 0
        var bestAt = Int.MAX_VALUE
        for (d in 1..reach) {
            for (dy in -d..d) {
                for (dx in -d..d) {
                    if (maxOf(if (dx < 0) -dx else dx, if (dy < 0) -dy else dy) != d) continue
                    val r = regionAt(x + dx, y + dy)
                    if (r == 0) continue
                    val far = dx * dx + dy * dy
                    if (far < bestAt) { bestAt = far; best = r }
                }
            }
            if (best != 0) return best
        }
        return best
    }

    /** The colour a region is filled with, as 0xRRGGBB, or null where there is no such region. */
    fun colourOf(region: Int): Int? {
        if (region <= 0 || region > count) return null
        val own = argb.getOrElse(region) { 0 }
        return if (own != 0) own else Numbering.palette.getOrNull(colours[region])
    }

    /** The colour the page gives number [index] + 1: the first region carrying it, or the palette's. */
    fun colourOfNumber(index: Int): Int? {
        for (r in 1..count) {
            // a shape he mixed a colour into is not the page's colour for that number
            if (colours[r] != index || mixed.getOrElse(r) { false }) continue
            val own = argb.getOrElse(r) { 0 }
            return if (own != 0) own else Numbering.palette.getOrNull(index)
        }
        return Numbering.palette.getOrNull(index)
    }

    /** How many regions are done. */
    fun done(): Int {
        var n = 0
        for (r in 1..count) if (filled[r]) n += 1
        return n
    }

    /** Marks [region] done; false where it was done already or there is no such region. */
    fun markFilled(region: Int): Boolean {
        if (region <= 0 || region > count || filled[region]) return false
        filled[region] = true
        return true
    }

    /** The page as text, for the project to keep beside its artwork: run-length labels, colours, done. */
    fun toJson(): String {
        val sb = StringBuilder(labels.size / 4)
        sb.append("{\"width\":").append(width)
        sb.append(",\"height\":").append(height)
        sb.append(",\"count\":").append(count)
        sb.append(",\"colours\":[")
        for (r in 1..count) {
            if (r > 1) sb.append(',')
            sb.append(colours[r])
        }
        sb.append("],\"argb\":[")
        for (r in 1..count) {
            if (r > 1) sb.append(',')
            sb.append(colourOf(r) ?: 0)
        }
        sb.append("],\"filled\":[")
        for (r in 1..count) {
            if (r > 1) sb.append(',')
            sb.append(if (filled[r]) '1' else '0')
        }
        sb.append("],\"mixed\":[")
        for (r in 1..count) {
            if (r > 1) sb.append(',')
            sb.append(if (mixed.getOrElse(r) { false }) '1' else '0')
        }
        // the labels run-length encoded: a region's own pixels are long runs, the ink between them short
        sb.append("],\"runs\":[")
        var at = 0
        var first = true
        while (at < labels.size) {
            val v = labels[at]
            var end = at + 1
            while (end < labels.size && labels[end] == v) end += 1
            if (!first) sb.append(',')
            first = false
            sb.append(v).append(':').append(end - at)
            at = end
        }
        sb.append("]}")
        return sb.toString()
    }

    companion object {
        /**
         * A page from [width] by [height] of [luminance] (0 black, 255 white), cut into the drawing's
         * own shapes, each with the palette colour its neighbours do not use, and with the widest
         * point of every region found for its number.
         */
        fun from(width: Int, height: Int, luminance: IntArray, touch: Int = 5): NumberedPage {
            val page = Numbering.split(width, height, luminance, touch = touch)
            val (poles, radii) = widestPoints(width, height, page.labels, page.count)
            val argb = IntArray(page.count + 1) { r -> if (r == 0) 0 else Numbering.palette.getOrElse(page.colours[r]) { 0 } }
            return NumberedPage(
                width, height, page.labels, page.count, page.colours,
                BooleanArray(page.count + 1), poles, radii, argb,
            )
        }

        /** A page back from [json], as [toJson] wrote it; null where it is not one. */
        fun fromJson(json: String): NumberedPage? {
            return try {
                val o = org.json.JSONObject(json)
                val width = o.getInt("width")
                val height = o.getInt("height")
                val count = o.getInt("count")
                val colours = IntArray(count + 1)
                val c = o.getJSONArray("colours")
                for (r in 1..count) colours[r] = c.getInt(r - 1)
                val argb = IntArray(count + 1)
                val own = o.optJSONArray("argb")
                if (own != null) {
                    for (r in 1..count) argb[r] = if (r - 1 < own.length()) own.getInt(r - 1) else 0
                } else {
                    // saved before a page kept its own colours: the palette it was numbered from
                    for (r in 1..count) argb[r] = Numbering.legacyPalette.getOrElse(colours[r]) { 0 }
                }
                val filled = BooleanArray(count + 1)
                val f = o.getJSONArray("filled")
                for (r in 1..count) filled[r] = f.getInt(r - 1) != 0
                val mixed = BooleanArray(count + 1)
                val m = o.optJSONArray("mixed")
                if (m != null) {
                    for (r in 1..count) mixed[r] = r - 1 < m.length() && m.getInt(r - 1) != 0
                }
                val labels = IntArray(width * height)
                val runs = o.getJSONArray("runs")
                var at = 0
                for (i in 0 until runs.length()) {
                    val run = runs.getString(i)
                    val cut = run.indexOf(':')
                    val v = run.substring(0, cut).toInt()
                    val n = run.substring(cut + 1).toInt()
                    java.util.Arrays.fill(labels, at, at + n, v)
                    at += n
                }
                if (at != labels.size) null else {
                    val (poles, radii) = widestPoints(width, height, labels, count)
                    NumberedPage(width, height, labels, count, colours, filled, poles, radii, argb, mixed)
                }
            } catch (e: Exception) {
                null
            }
        }

        /**
         * Each region's widest point and how wide it is there: the pixel furthest from any line art,
         * found by a two pass chamfer distance over the page (cheap, and exact enough for a number).
         */
        private fun widestPoints(width: Int, height: Int, labels: IntArray, count: Int): Pair<FloatArray, FloatArray> {
            val n = width * height
            val far = 1 shl 20
            val d = IntArray(n) { if (labels[it] == 0) 0 else far }
            // forward from the top left, then back from the bottom right; 10 and 14 are 1 and √2
            for (y in 0 until height) {
                for (x in 0 until width) {
                    val i = y * width + x
                    if (d[i] == 0) continue
                    var v = d[i]
                    if (x > 0) v = minOf(v, d[i - 1] + 10)
                    if (y > 0) {
                        v = minOf(v, d[i - width] + 10)
                        if (x > 0) v = minOf(v, d[i - width - 1] + 14)
                        if (x < width - 1) v = minOf(v, d[i - width + 1] + 14)
                    }
                    d[i] = v
                }
            }
            for (y in height - 1 downTo 0) {
                for (x in width - 1 downTo 0) {
                    val i = y * width + x
                    if (d[i] == 0) continue
                    var v = d[i]
                    if (x < width - 1) v = minOf(v, d[i + 1] + 10)
                    if (y < height - 1) {
                        v = minOf(v, d[i + width] + 10)
                        if (x < width - 1) v = minOf(v, d[i + width + 1] + 14)
                        if (x > 0) v = minOf(v, d[i + width - 1] + 14)
                    }
                    d[i] = v
                }
            }
            // the pixel furthest from any line art is a region's widest point: its number goes there,
            // as big as the region is wide there
            val poles = FloatArray((count + 1) * 2)
            val radii = FloatArray(count + 1)
            // [d] counts in tenths of a page pixel and [radii] holds page pixels, so the search keeps
            // its own tenths: comparing d against radii made every pixel beat the one before it (ten
            // beats one), so the last pixel of the region won and the number went to the outline with
            // a radius of one pixel, which is why every region took a dot instead of its digit
            val farthest = IntArray(count + 1)
            for (y in 0 until height) {
                for (x in 0 until width) {
                    val i = y * width + x
                    val r = labels[i]
                    if (r == 0) continue
                    if (d[i] > farthest[r]) {
                        farthest[r] = d[i]
                        radii[r] = d[i] / 10f
                        poles[r * 2] = x.toFloat()
                        poles[r * 2 + 1] = y.toFloat()
                    }
                }
            }
            return poles to radii
        }
    }
}
