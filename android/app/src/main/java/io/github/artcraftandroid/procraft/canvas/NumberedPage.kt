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
    /** The angle of each region's own long axis, in radians; entry 0 is unused. */
    val axis: FloatArray = FloatArray(count + 1),
    /**
     * How far a region reaches from its number's place along its own long axis, and across it, in
     * page pixels; entry 0 is unused. A number is sized to these rather than to the region's widest
     * circle: a petal or a palm frond has a tiny circle however long it is, which is why such a
     * shape carried no number at all.
     */
    val reachMajor: FloatArray = FloatArray(count + 1),
    val reachMinor: FloatArray = FloatArray(count + 1),
    /**
     * The light behind each region's number, 0..255: the page's own pixels round its place, its ink
     * included. A number takes its colour from this, so a number on a dark head is not dark on dark.
     */
    val behind: FloatArray = FloatArray(count + 1),
    /**
     * The page's own palette, when its template brought one; entry 0 is unused. Empty on a page
     * numbered from the app's palette, which is every page without a template of its own, and
     * [colours] then reads against [Numbering.palette] as it always has.
     */
    val palette: IntArray = IntArray(0),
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

    /** The colour the page itself gives [region], before anything he mixed into it. */
    fun ownColour(region: Int): Int {
        if (region <= 0 || region > count) return 0
        val index = colours.getOrElse(region) { 0 }
        return if (palette.isNotEmpty()) palette.getOrElse(index) { 0 }
        else Numbering.palette.getOrElse(index) { 0 }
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
        if (palette.isNotEmpty()) {
            sb.append(",\"palette\":[")
            for (i in 1 until palette.size) {
                if (i > 1) sb.append(',')
                sb.append(palette[i])
            }
            sb.append(']')
        }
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
        sb.append("],\"behind\":[")
        for (r in 1..count) {
            if (r > 1) sb.append(',')
            sb.append(behind.getOrElse(r) { 255f }.toInt())
        }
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
        fun from(
            width: Int,
            height: Int,
            luminance: IntArray,
            touch: Int = 5,
            templateColours: TemplateColours? = null,
            /**
             * Cells a shape of the drawing is known to stand on and the ink reading above leaves no
             * cell of: see [Numbering.split]'s seeds. The page's caller finds them at the picture's
             * own resolution, so a shape one cell wide still gets a number.
             */
            seeds: IntArray = IntArray(0),
        ): NumberedPage {
            // every page the app numbers seals: its gaps closed by 2 cells and its enclosed shapes
            // kept, so a pupil, a nostril or a petal the drawing closed off is a shape of its own and
            // can be coloured. It does not wait for a template's colours: a page whose colours did
            // not load is still sealed, and no shape of it is left as bare paper. A page numbered
            // before this keeps the labels it was saved with, so nothing already coloured is
            // renumbered.
            val page = Numbering.split(
                width, height, luminance, touch = touch,
                enclosed = true, close = GAP_CLOSE, seeds = seeds,
            )
            val mapped = templateColours != null &&
                templateColours.width == width && templateColours.height == height
            val shapes = shapesOf(width, height, page.labels, page.count, luminance)
            // a template with colours of its own keeps the shapes the drawing has, and takes the
            // colours the template names, stepped so no two shapes that touch share one; without
            // them nothing below differs from the page this app has always numbered
            val own = if (templateColours != null && templateColours.width == width && templateColours.height == height) {
                NumberingOwn.stepped(page, templateColours.targets(page.labels, page.count), templateColours.palette)
            } else null
            val colours = own?.colours ?: page.colours
            val palette = own?.palette ?: IntArray(0)
            val argb = IntArray(page.count + 1) { r ->
                when {
                    r == 0 -> 0
                    palette.isNotEmpty() -> palette.getOrElse(colours[r]) { 0 }
                    else -> Numbering.palette.getOrElse(colours[r]) { 0 }
                }
            }
            return NumberedPage(
                width, height, page.labels, page.count, colours,
                BooleanArray(page.count + 1), shapes.poles, shapes.radii, argb,
                BooleanArray(page.count + 1), shapes.axis, shapes.major, shapes.minor, shapes.behind,
                palette,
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
                val savedPalette = o.optJSONArray("palette")
                val palette = if (savedPalette == null) IntArray(0) else IntArray(savedPalette.length() + 1) { i ->
                    if (i == 0) 0 else savedPalette.getInt(i - 1)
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
                    val shapes = shapesOf(width, height, labels, count, null)
                    val behind = FloatArray(count + 1) { 255f }
                    val kept = o.optJSONArray("behind")
                    if (kept != null) {
                        for (r in 1..count) {
                            behind[r] = if (r - 1 < kept.length()) kept.getInt(r - 1).toFloat() else 255f
                        }
                    } else {
                        for (r in 1..count) behind[r] = shapes.behind[r]
                    }
                    NumberedPage(
                        width, height, labels, count, colours, filled, shapes.poles, shapes.radii, argb,
                        mixed, shapes.axis, shapes.major, shapes.minor, behind, palette,
                    )
                }
            } catch (e: Exception) {
                null
            }
        }

        /** How far, in page cells, a mapped template's ink is closed to seal a drawing gap. */
        private const val GAP_CLOSE = 2

        /** What a page's regions are, for putting a number in each: where, which way, how far, and on what. */
        private class Shapes(
            val poles: FloatArray,
            val radii: FloatArray,
            val axis: FloatArray,
            val major: FloatArray,
            val minor: FloatArray,
            val behind: FloatArray,
        )

        /**
         * Each region's number's place and the room it has there: the pixel furthest from any line
         * art (a two pass chamfer distance over the page, cheap and exact enough for a number), the
         * region's own long axis from its second moments, how far it reaches each way along that
         * axis and across it, and the light of the page round that place, its ink included.
         */
        private fun shapesOf(width: Int, height: Int, labels: IntArray, count: Int, lum: IntArray?): Shapes {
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
            // the region's own long axis: the direction its pixels are most spread along, turned
            // round where it would read right to left
            val cnt = IntArray(count + 1)
            val sx = DoubleArray(count + 1)
            val sy = DoubleArray(count + 1)
            val sxx = DoubleArray(count + 1)
            val sxy = DoubleArray(count + 1)
            val syy = DoubleArray(count + 1)
            for (y in 0 until height) {
                val row = y * width
                for (x in 0 until width) {
                    val r = labels[row + x]
                    if (r == 0) continue
                    cnt[r] += 1
                    sx[r] += x
                    sy[r] += y
                    sxx[r] += x.toDouble() * x
                    sxy[r] += x.toDouble() * y
                    syy[r] += y.toDouble() * y
                }
            }
            val axis = FloatArray(count + 1)
            for (r in 1..count) {
                val pixels = cnt[r].toDouble()
                if (pixels < 4.0) continue
                val mx = sx[r] / pixels
                val my = sy[r] / pixels
                val cxx = sxx[r] / pixels - mx * mx
                val cyy = syy[r] / pixels - my * my
                val cxy = sxy[r] / pixels - mx * my
                var a = 0.5 * Math.atan2(2.0 * cxy, cxx - cyy)
                if (Math.cos(a) < 0.0) a += Math.PI
                axis[r] = a.toFloat()
            }

            // how far the region reaches each way from its number's place, along that axis and
            // across it: what a number is sized to, so a long shape can hold one
            val major = FloatArray(count + 1)
            val minor = FloatArray(count + 1)
            for (r in 1..count) {
                val px = poles[r * 2]
                val py = poles[r * 2 + 1]
                if (px < 0f || py < 0f) continue
                val ux = Math.cos(axis[r].toDouble()).toFloat()
                val uy = Math.sin(axis[r].toDouble()).toFloat()
                fun reach(dx: Float, dy: Float): Float {
                    var d = 0f
                    while (d < 512f) {
                        val x = (px + dx * (d + 1f)).toInt()
                        val y = (py + dy * (d + 1f)).toInt()
                        if (x < 0 || y < 0 || x >= width || y >= height) break
                        if (labels[y * width + x] != r) break
                        d += 1f
                    }
                    return d
                }
                major[r] = minOf(reach(ux, uy), reach(-ux, -uy))
                minor[r] = minOf(reach(-uy, ux), reach(uy, -ux))
            }

            // the light behind a number: the page's own pixels round its place, the ink in them too,
            // so a number on a dark head is drawn light rather than dark on dark
            val behind = FloatArray(count + 1) { 255f }
            if (lum != null) {
                for (r in 1..count) {
                    val px = poles[r * 2].toInt()
                    val py = poles[r * 2 + 1].toInt()
                    if (px < 0 || py < 0) continue
                    val rad = (radii[r].toInt() + 2).coerceAtLeast(2)
                    var sum = 0L
                    var seen = 0L
                    for (y in maxOf(0, py - rad)..minOf(height - 1, py + rad)) {
                        val row = y * width
                        for (x in maxOf(0, px - rad)..minOf(width - 1, px + rad)) {
                            sum += lum[row + x]
                            seen += 1
                        }
                    }
                    if (seen > 0) behind[r] = (sum.toDouble() / seen).toFloat()
                }
            }
            return Shapes(poles, radii, axis, major, minor, behind)
        }
    }
}
