package io.github.artcraftandroid.procraft.canvas

/**
 * A template's own colours: the colour every pixel of its page sits on, and the palette those
 * colours are named by. A template that ships one is numbered in its own colours instead of the
 * app's; a template without one is numbered exactly as it always was.
 *
 * The map is the page's own grid (the same pixels [Numbering] splits), run-length encoded the way a
 * saved page keeps its labels, so a whole template's colours are a few tens of kilobytes.
 */
class TemplateColours(
    val width: Int,
    val height: Int,
    /** The colour each index names, as 0xRRGGBB; entry 0 is a colour too, unlike a page's palette. */
    val palette: IntArray,
    /** The palette index each pixel of the page sits on. */
    val map: IntArray,
) {
    /**
     * The colour each of [count] regions sits on most, by index into [palette], or -1 for a region
     * the map does not cover: a shape the drawing has and the colours do not.
     */
    fun targets(labels: IntArray, count: Int): IntArray {
        val tally = Array(count + 1) { HashMap<Int, Int>() }
        for (i in labels.indices) {
            val r = labels[i]
            if (r <= 0 || r > count) continue
            val c = map[i]
            tally[r][c] = (tally[r][c] ?: 0) + 1
        }
        return IntArray(count + 1) { r ->
            if (r == 0) -1 else tally[r].maxByOrNull { it.value }?.key ?: -1
        }
    }

    companion object {
        /** The colours in [json], or null where it is not one; never throws. */
        fun fromJson(json: String): TemplateColours? = try {
            val o = org.json.JSONObject(json)
            val w = o.getInt("width")
            val h = o.getInt("height")
            val p = o.getJSONArray("palette")
            val palette = IntArray(p.length()) { i ->
                val s = p.getString(i).removePrefix("#")
                s.toInt(16) and 0xFFFFFF
            }
            val map = IntArray(w * h)
            val runs = o.getJSONArray("runs")
            var at = 0
            for (i in 0 until runs.length()) {
                val run = runs.getString(i)
                val cut = run.indexOf(':')
                val v = run.substring(0, cut).toInt()
                val n = run.substring(cut + 1).toInt()
                if (at + n > map.size) return null
                java.util.Arrays.fill(map, at, at + n, v)
                at += n
            }
            if (at != map.size) null else TemplateColours(w, h, palette, map)
        } catch (e: Exception) {
            null
        }
    }
}
