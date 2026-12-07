package io.github.artcraftandroid.procraft.canvas

/**
 * The numbering engine's core: a page of line art split into its enclosed regions, coloured so that
 * no two touching regions share a colour.
 *
 * Pure Kotlin over a luminance array: it runs off the main thread and needs no Android types, so it
 * can be checked on its own. It is the port of the prototype that produced the numbered mandala page
 * approved for the templates.
 */
object Numbering {

    /**
     * The colours every page numbers from, the same for every template, in the order the palette
     * legend reads. The first sixteen are the ones the app shipped with: a page saved then keeps
     * its numbers and its colours, so colours are only ever added after them, never moved.
     */
    val palette = intArrayOf(
        0xFFD64550.toInt(), 0xFFE8892B.toInt(), 0xFFF2C14E.toInt(), 0xFF8FBF5A.toInt(),
        0xFF3FA796.toInt(), 0xFF4A90D9.toInt(), 0xFF7B6FD0.toInt(), 0xFFC86FC9.toInt(),
        0xFFB07C5A.toInt(), 0xFF9AA5B1.toInt(), 0xFFF2A0B5.toInt(), 0xFF5C6B73.toInt(),
        0xFF2F6B4F.toInt(), 0xFFE0D24A.toInt(), 0xFF8E5BA6.toInt(), 0xFF3B7D8C.toInt(),
        // the twelve added after them: deep and pale against the sixteen's middle tones
        0xFF8C2F39.toInt(), 0xFFF7DCC0.toInt(), 0xFF25406B.toInt(), 0xFFA8D8F0.toInt(),
        0xFF6B4A2F.toInt(), 0xFFC9E07A.toInt(), 0xFF5A2E52.toInt(), 0xFFF2B49B.toInt(),
        0xFF9BE0C8.toInt(), 0xFF4B5A2F.toInt(), 0xFFD0A8F0.toInt(), 0xFF2A2F3A.toInt(),
    )

    /** How far apart two regions can be, in pixels, and still count as touching across the ink. */
    private const val TOUCH = 18

    /** Anything smaller than this share of the page is a speck, and joins the region beside it. */
    private const val SPECK = 0.0005

    class Page(
        val width: Int,
        val height: Int,
        /** The region each pixel belongs to, 1..[count]; 0 is line art or the paper round the page. */
        val labels: IntArray,
        val count: Int,
        /** The palette index of each region; entry 0 is unused. */
        val colours: IntArray,
        /** The regions each region touches, by index; entry 0 is empty. */
        val touches: Array<IntArray>,
    )

    /**
     * [width] by [height] of [luminance] (0 black, 255 white) split into about [target] regions:
     * every enclosed white area of the drawing, specks folded into the region beside them, the
     * smallest folded until the count fits, and the paper round the page left out.
     */
    fun split(width: Int, height: Int, luminance: IntArray, target: Int, ink: Int = 128, touch: Int = TOUCH): Page {
        val n = width * height
        val paper = BooleanArray(n)
        for (i in 0 until n) paper[i] = luminance[i] > ink

        // one label per joined patch of paper: two passes of union-find over four neighbours
        val labels = IntArray(n)
        val parent = IntArray(n) { it }
        fun find(a: Int): Int {
            var x = a
            while (parent[x] != x) {
                parent[x] = parent[parent[x]]
                x = parent[x]
            }
            return x
        }
        var next = 0
        for (y in 0 until height) {
            for (x in 0 until width) {
                val i = y * width + x
                if (!paper[i]) continue
                val left = if (x > 0) labels[i - 1] else 0
                val up = if (y > 0) labels[i - width] else 0
                if (left != 0 && up != 0) {
                    labels[i] = left
                    val a = find(left)
                    val b = find(up)
                    if (a != b) parent[b] = a
                } else if (left != 0) {
                    labels[i] = left
                } else if (up != 0) {
                    labels[i] = up
                } else {
                    next += 1
                    labels[i] = next
                }
            }
        }
        for (i in 0 until n) if (labels[i] != 0) labels[i] = find(labels[i])

        val live = LinkedHashMap<Int, Int>()
        for (i in 0 until n) {
            val l = labels[i]
            if (l != 0) live[l] = (live[l] ?: 0) + 1
        }
        if (live.isEmpty()) return Page(width, height, IntArray(n), 0, IntArray(1), arrayOf(IntArray(0)))

        // how many pixels of each other region a region lies against: its neighbours, ranked
        fun neighboursOf(label: Int): Map<Int, Int> {
            val counts = HashMap<Int, Int>()
            for (y in 0 until height) {
                for (x in 0 until width) {
                    val i = y * width + x
                    if (labels[i] != label) continue
                    if (x > 0) {
                        val o = labels[i - 1]
                        if (o != 0 && o != label) counts[o] = (counts[o] ?: 0) + 1
                    }
                    if (x < width - 1) {
                        val o = labels[i + 1]
                        if (o != 0 && o != label) counts[o] = (counts[o] ?: 0) + 1
                    }
                    if (y > 0) {
                        val o = labels[i - width]
                        if (o != 0 && o != label) counts[o] = (counts[o] ?: 0) + 1
                    }
                    if (y < height - 1) {
                        val o = labels[i + width]
                        if (o != 0 && o != label) counts[o] = (counts[o] ?: 0) + 1
                    }
                }
            }
            return counts
        }

        fun merge(from: Int, into: Int) {
            for (i in 0 until n) if (labels[i] == from) labels[i] = into
        }

        // the biggest region beside this one, the one it is most against if they are the same size
        fun biggestBeside(label: Int): Int? {
            val counts = neighboursOf(label)
            if (counts.isEmpty()) return null
            return counts.entries.maxWithOrNull(
                compareBy<Map.Entry<Int, Int>>({ live[it.key] ?: 0 }, { it.value }),
            )?.key
        }

        val speck = (SPECK * n).toInt().coerceAtLeast(1)
        repeat(6) {
            val small = live.entries.filter { it.value < speck }.map { it.key }
            if (small.isEmpty()) return@repeat
            for (l in small) {
                if (!live.containsKey(l)) continue
                val into = biggestBeside(l) ?: continue
                merge(l, into)
                live[into] = (live[into] ?: 0) + (live[l] ?: 0)
                live.remove(l)
            }
        }

        // fold the smallest regions away until the count fits, never one with nothing beside it:
        // that one is a line's own island and belongs to the ink
        while (live.size > target) {
            val l = live.entries.minByOrNull { it.value }?.key ?: break
            val into = biggestBeside(l)
            if (into == null) {
                for (i in 0 until n) if (labels[i] == l) labels[i] = 0
                live.remove(l)
                continue
            }
            merge(l, into)
            live[into] = (live[into] ?: 0) + (live[l] ?: 0)
            live.remove(l)
        }

        // the paper the page is printed on runs off its edges: not a region, not numbered
        val border = HashSet<Int>()
        for (x in 0 until width) {
            if (labels[x] != 0) border.add(labels[x])
            val b = (height - 1) * width + x
            if (labels[b] != 0) border.add(labels[b])
        }
        for (y in 0 until height) {
            if (labels[y * width] != 0) border.add(labels[y * width])
            val r = y * width + width - 1
            if (labels[r] != 0) border.add(labels[r])
        }
        for (b in border) live.remove(b)

        // numbered by size, the biggest first
        val order = live.entries.sortedByDescending { it.value }.map { it.key }
        val remap = HashMap<Int, Int>()
        order.forEachIndexed { index, l -> remap[l] = index + 1 }
        val out = IntArray(n)
        for (i in 0 until n) {
            val l = labels[i]
            if (l != 0) out[i] = remap[l] ?: 0
        }
        val count = order.size
        if (count == 0) return Page(width, height, out, 0, IntArray(1), arrayOf(IntArray(0)))

        // what touches what: regions that come within the ink's width of each other
        val neighbours = Array(count + 1) { HashSet<Int>() }
        fun pair(a: Int, b: Int) {
            if (a != 0 && b != 0 && a != b) {
                neighbours[a].add(b)
                neighbours[b].add(a)
            }
        }
        for (y in 0 until height) {
            for (x in 0 until width) {
                val a = out[y * width + x]
                if (a == 0) continue
                if (x + touch < width) pair(a, out[y * width + x + touch])
                if (y + touch < height) pair(a, out[(y + touch) * width + x])
                if (x + touch < width && y + touch < height) pair(a, out[(y + touch) * width + x + touch])
                if (x + touch < width && y - touch >= 0) pair(a, out[(y - touch) * width + x + touch])
            }
        }

        // colours: the busiest region first, each taking the palette colour its neighbours use least
        val colour = IntArray(count + 1) { -1 }
        val spread = IntArray(palette.size)
        val busiest = (1..count).sortedByDescending { neighbours[it].size }
        for (r in busiest) {
            val taken = HashSet<Int>()
            for (nb in neighbours[r]) if (colour[nb] >= 0) taken.add(colour[nb])
            var pick = -1
            var best = Int.MAX_VALUE
            for (c in palette.indices) {
                if (c in taken) continue
                if (spread[c] < best) {
                    best = spread[c]
                    pick = c
                }
            }
            if (pick < 0) pick = 0
            colour[r] = pick
            spread[pick] += 1
        }

        return Page(width, height, out, count, colour, Array(count + 1) { neighbours[it].toIntArray() })
    }
}
