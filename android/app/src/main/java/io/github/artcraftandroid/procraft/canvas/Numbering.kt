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
     * The colours every page numbers from, in family order. A family is two to four steps of one
     * material from its light step to its dark one, and every family sits on the same lightness
     * ladder, so a blue and an orange meet at a known value instead of at a random one. The order
     * is the order the legend reads: neutral, earth, red, orange, yellow, green, teal, blue,
     * violet, pink.
     */
    val palette = intArrayOf(
        0xFFECE8E0.toInt(), 0xFFC8C0B6.toInt(), 0xFFA4A09B.toInt(), 0xFF524A44.toInt(), // neutral: paper, linen, stone, ink
        0xFFEAD1AB.toInt(), 0xFFCC9D6D.toInt(), 0xFF8F5C41.toInt(), 0xFF5F311C.toInt(), // earth: sand, clay, bark, loam
        0xFFFCADA5.toInt(), 0xFFFF8170.toInt(), 0xFFD65E52.toInt(), 0xFF8C3A41.toInt(), // red: blush, coral, red, wine
        0xFFFFC9A6.toInt(), 0xFFE7C4BD.toInt(), 0xFFF18249.toInt(), 0xFFB7826E.toInt(), // orange: peach, shell, orange, terracotta
        0xFFF5E78F.toInt(), 0xFFE3B62D.toInt(), // yellow: butter, gold
        0xFFC1D6A7.toInt(), 0xFF7EB674.toInt(), 0xFF928E54.toInt(), 0xFF3E8B5B.toInt(), 0xFF18604B.toInt(), // green: sage, leaf, olive, forest, pine
        0xFFA3E6E5.toInt(), 0xFF3DB0B8.toInt(), 0xFF007381.toInt(), // teal: aqua, teal, deep teal
        0xFF8DC8ED.toInt(), 0xFF508FD1.toInt(), 0xFF3A4F81.toInt(), // blue: sky, azure, navy
        0xFFDEBAEA.toInt(), 0xFF9379C6.toInt(), 0xFF744A7C.toInt(), // violet: lilac, violet, plum
        0xFFFFCDDC.toInt(), 0xFFE97EB1.toInt(), // pink: pale pink, rose
    )

    /**
     * The palette pages were numbered from before [palette] became families, kept only to read a
     * page saved then: such a page holds palette indices and no colours of its own, and resolving
     * them here is what makes it open looking exactly as it did. Never edit this, and never use it
     * for anything else: changing one value silently recolours his saved work.
     */
    val legacyPalette = intArrayOf(
        0xFFD64550.toInt(), 0xFFE8892B.toInt(), 0xFFF2C14E.toInt(), 0xFF8FBF5A.toInt(),
        0xFF3FA796.toInt(), 0xFF4A90D9.toInt(), 0xFF7B6FD0.toInt(), 0xFFC86FC9.toInt(),
        0xFFB07C5A.toInt(), 0xFF9AA5B1.toInt(), 0xFFF2A0B5.toInt(), 0xFF5C6B73.toInt(),
        0xFF2F6B4F.toInt(), 0xFFE0D24A.toInt(), 0xFF8E5BA6.toInt(), 0xFF3B7D8C.toInt(),
        0xFF8C2F39.toInt(), 0xFFF7DCC0.toInt(), 0xFF25406B.toInt(), 0xFFA8D8F0.toInt(),
        0xFF6B4A2F.toInt(), 0xFFC9E07A.toInt(), 0xFF5A2E52.toInt(), 0xFFF2B49B.toInt(),
        0xFF9BE0C8.toInt(), 0xFF4B5A2F.toInt(), 0xFFD0A8F0.toInt(), 0xFF2A2F3A.toInt(),
    )

    /** Which family each colour in [palette] belongs to, in its order; 0 is the neutral. */
    private val FAMILY = intArrayOf(
        0, 0, 0, 0, 1, 1, 1, 1, 2, 2, 2, 2, 3, 3, 3, 3, 4, 4, 5, 5, 5, 5, 5, 6, 6, 6, 7, 7, 7, 8, 8, 8, 9, 9,
    )

    /** The families that have a hue, which the page's key family is picked from. */
    private val CHROMATIC = intArrayOf(1, 2, 3, 4, 5, 6, 7, 8, 9)

    private const val NEUTRAL = 0

    /**
     * The luminance a pixel has to be under to be line: the same cut a numbered page's fill uses.
     * A pour stops at any pixel carrying ink, down to a twentieth of the colour range, which is 12 of
     * 255, so a pixel at 242 carries ink it stops at and a pixel at 243 does not. The
     * split reads the page's lines at this cut, so a line the fill stops at is a line the page is
     * numbered on: a shape's edge is its edge for both, and two shapes never share one number
     * because the line between them was too faint to count as line.
     */
    const val INK = 242

    /** How far apart two regions can be, in pixels, and still count as touching across the ink. */
    private const val TOUCH = 18

    /** Anything smaller than this share of the page is a speck, and joins the region beside it. */
    private const val SPECK = 0.0005

    /**
     * How far out a crumb buried in the line art is looked for, in pixels, when it has no shape
     * beside it at [TOUCH]: wide enough to clear any line a template draws, and no wider.
     */
    private const val CRUMB_REACH = 80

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
     * [width] by [height] of [luminance] (0 black, 255 white) split into the drawing's own shapes:
     * every enclosed white area of it, each speck folded into the shape beside it, and the paper
     * round the page left out. The count is the drawing's own, never forced to a number: a page with
     * fewer shapes than a target is a page that has fewer shapes.
     */
    fun split(
        width: Int,
        height: Int,
        luminance: IntArray,
        /** Under this, a pixel is line; see [INK], which is what a page the app numbers passes. */
        ink: Int = INK,
        touch: Int = TOUCH,
        /**
         * Keep a shape that sits inside another shape (a pupil inside its iris, a nostril, a button)
         * instead of folding it away as a speck. Every page the app numbers turns this on (see
         * [NumberedPage.from]): a button the drawing closed off is a shape he can colour, and the
         * count above the strip is the page's own.
         */
        enclosed: Boolean = false,
        /**
         * Seal gaps in the ink before numbering: the ink is closed by this many cells, so a shape the
         * drawing left open to the page becomes a region. Zero by default, which is every page
         * without a colour map; a mapped page asks for it, because its template says the shape has a
         * colour and the drawing's gap would otherwise leave it paper.
         */
        close: Int = 0,
        /**
         * Cells a shape of its own is known to stand on: a clean area of the drawing's paper that
         * the ink reading above leaves no cell of. Each one is paper whatever its neighbours read,
         * and is never folded away as a speck, so a shape the drawing has and the page would skip
         * keeps a number of its own. The page's own caller finds them at the picture's resolution,
         * where a shape one cell wide is still a shape.
         */
        seeds: IntArray = IntArray(0),
    ): Page {
        val n = width * height
        var mask = BooleanArray(n)
        for (i in 0 until n) mask[i] = luminance[i] > ink
        if (close > 0) mask = closeGaps(mask, width, height, close)
        for (s in seeds) if (s in 0 until n) mask[s] = true
        val paper = mask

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

        // the paper the page is printed on runs off its edges: not a region, not numbered, and not
        // somewhere a shape may be folded into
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

        fun merge(from: Int, into: Int) {
            for (i in 0 until n) if (labels[i] == from) labels[i] = into
        }

        // A speck is not a shape. A crumb of paper the width of a hair, caught between two lines,
        // takes a number and a place in the count, and a busy template holds hundreds of them: that
        // is where a page's five hundred shapes came from, and why the count ran from one to five
        // hundred across templates drawn with the same care. Each crumb joins the shape beside it,
        // and the count becomes the shapes a person can see and colour.
        //
        // The ink round a crumb can be wider than the usual reach, and a crumb with nothing beside it
        // is the one shape a page used to keep and could never fill. So a crumb that finds nothing at
        // [touch] is looked for further out, for that crumb alone, until it reaches a shape. Real
        // shapes are never folded away: forcing a count is what merged a whole sunflower into four
        // blobs.
        val speck = (SPECK * n).toInt().coerceAtLeast(1)
        val firstPixel = HashMap<Int, Int>()
        if (enclosed) {
            for (i in 0 until n) {
                val l = labels[i]
                if (l != 0 && !firstPixel.containsKey(l)) firstPixel[l] = i
            }
        }
        val wide = HashMap<Int, HashMap<Int, HashMap<Int, Int>>>()
        val seeded = HashSet<Int>()
        for (s in seeds) if (s in 0 until n && labels[s] != 0) seeded.add(labels[s])
        repeat(6) {
            val small = live.entries.filter { it.value < speck && it.key !in border && it.key !in seeded }.map { it.key }
            if (small.isEmpty()) return@repeat
            val near = nearMap(labels, width, height, touch)
            for (l in small) {
                if (!live.containsKey(l)) continue
                if (enclosed && (live[l] ?: 0) >= 20 && sitsInside(l, near[l], labels, width, height, firstPixel)) continue
                val into = crumbTarget(l, near[l], labels, width, height, touch, live, border, wide) ?: continue
                merge(l, into)
                live[into] = (live[into] ?: 0) + (live[l] ?: 0)
                live.remove(l)
            }
        }

        for (b in border) live.remove(b)

        // numbered by size, the biggest first, then by where a region starts, so the same page
        // always numbers the same way
        val top = HashMap<Int, Int>()
        val left = HashMap<Int, Int>()
        for (y in 0 until height) {
            for (x in 0 until width) {
                val l = labels[y * width + x]
                if (l == 0 || !live.containsKey(l) || top.containsKey(l)) continue
                top[l] = y
                left[l] = x
            }
        }
        val order = live.keys.sortedWith(
            compareByDescending<Int> { live[it] ?: 0 }
                .thenBy { top[it] ?: 0 }
                .thenBy { left[it] ?: 0 }
                .thenBy { it }
        )
        val remap = HashMap<Int, Int>()
        order.forEachIndexed { index, l -> remap[l] = index + 1 }
        val out = IntArray(n)
        for (i in 0 until n) {
            val l = labels[i]
            if (l != 0) out[i] = remap[l] ?: 0
        }
        val count = order.size
        if (count == 0) return Page(width, height, out, 0, IntArray(1), arrayOf(IntArray(0)))

        // how big each region is, and where its middle is: the order colours go in, and the light
        val areas = IntArray(count + 1)
        val sumX = DoubleArray(count + 1)
        val sumY = DoubleArray(count + 1)
        for (y in 0 until height) {
            for (x in 0 until width) {
                val r = out[y * width + x]
                if (r == 0) continue
                areas[r] += 1
                sumX[r] += x
                sumY[r] += y
            }
        }

        // what touches what, and how much of each region's edge it shares with the other: regions
        // that come within the ink's width of each other
        val side = count + 1
        val shared = IntArray(side * side)
        fun pair(a: Int, b: Int) {
            if (a != 0 && b != 0 && a != b) {
                shared[a * side + b] += 1
                shared[b * side + a] += 1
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

        // the page's own key, from its own picture: the family it leans on is the same every time
        // this template is numbered, and differs between templates
        var key = 1125899906842597L
        for (v in luminance) key = 31L * key + v
        key = 31L * key + width
        key = 31L * key + height
        val keyFamily = CHROMATIC[(((key % CHROMATIC.size) + CHROMATIC.size) % CHROMATIC.size).toInt()]

        val colour = coloursFor(count, areas, shared, sumX, sumY, keyFamily)
        val neighbours = Array(count + 1) { r ->
            (1..count).filter { m -> shared[r * side + m] > 0 }.toIntArray()
        }
        return Page(width, height, out, count, colour, neighbours)
    }

    /**
     * Every region each region comes within [reach] pixels of, and how much of the page it is against
     * the other at that distance: the same four offsets the page's own touch sampling uses, so a
     * region's neighbours here are the ones it can join.
     */
    /**
     * Whether shape [l] sits inside another shape: cast a ray from one of its pixels to the page's
     * edge and count the runs of a neighbour it crosses. An odd count is a neighbour the ray went
     * into and did not come back out of, so that neighbour closes around [l].
     */
    /**
     * [paper] with gaps in the ink sealed, but only where the ink meets the page background: the
     * close can therefore seal the figure's outline against the page and nothing inside the figure,
     * which is where a drawing's open outline leaves a shape that can never be coloured.
     */
    private fun closeGaps(paper: BooleanArray, width: Int, height: Int, r: Int): BooleanArray {
        val ink = BooleanArray(paper.size) { !paper[it] }
        fun spread(src: BooleanArray, radius: Int, want: Boolean): BooleanArray {
            val out = BooleanArray(src.size)
            for (y in 0 until height) for (x in 0 until width) {
                var found = false
                for (dy in -radius..radius) {
                    if (found) break
                    val yy = y + dy
                    if (yy < 0 || yy >= height) continue
                    for (dx in -radius..radius) {
                        if (dx * dx + dy * dy > radius * radius) continue
                        val xx = x + dx
                        if (xx < 0 || xx >= width) continue
                        if (src[yy * width + xx] == want) { found = true; break }
                    }
                }
                out[y * width + x] = found
            }
            return out
        }
        // the paper that runs off the page's edges: the background, not a shape
        val background = BooleanArray(paper.size)
        val queue = IntArray(paper.size)
        var head = 0
        var tail = 0
        fun push(i: Int) {
            if (paper[i] && !background[i]) {
                background[i] = true
                queue[tail] = i
                tail += 1
            }
        }
        for (x in 0 until width) {
            push(x)
            push((height - 1) * width + x)
        }
        for (y in 0 until height) {
            push(y * width)
            push(y * width + width - 1)
        }
        while (head < tail) {
            val i = queue[head]
            head += 1
            val x = i % width
            val y = i / width
            if (x > 0) push(i - 1)
            if (x + 1 < width) push(i + 1)
            if (y > 0) push(i - width)
            if (y + 1 < height) push(i + width)
        }
        val outline = spread(background, r + 1, true)
        val grown = spread(ink, r, true)
        val closed = spread(grown, r, false)
        return BooleanArray(paper.size) { i -> if (outline[i]) closed[i] else paper[i] }
    }

    private fun sitsInside(
        l: Int,
        near: HashMap<Int, Int>?,
        labels: IntArray,
        width: Int,
        height: Int,
        firstPixel: HashMap<Int, Int>,
    ): Boolean {
        if (near == null || near.isEmpty()) return false
        val at = firstPixel[l] ?: return false
        val row = (at / width) * width
        for (q in near.keys) {
            if (q == l) continue
            var runs = 0
            var inRun = false
            for (x in (at % width) until width) {
                if (labels[row + x] == q) {
                    if (!inRun) {
                        runs += 1
                        inRun = true
                    }
                } else {
                    inRun = false
                }
            }
            if (runs % 2 == 1) return true
        }
        return false
    }

    private fun nearMap(labels: IntArray, width: Int, height: Int, reach: Int): HashMap<Int, HashMap<Int, Int>> {
        val near = HashMap<Int, HashMap<Int, Int>>()
        fun against(a: Int, b: Int) {
            if (a == 0 || b == 0 || a == b) return
            val toA = near.getOrPut(a) { HashMap() }
            toA[b] = (toA[b] ?: 0) + 1
            val toB = near.getOrPut(b) { HashMap() }
            toB[a] = (toB[a] ?: 0) + 1
        }
        for (y in 0 until height) {
            val row = y * width
            for (x in 0 until width) {
                val a = labels[row + x]
                if (a == 0) continue
                if (x + reach < width) against(a, labels[row + x + reach])
                if (y + reach < height) {
                    against(a, labels[row + reach * width + x])
                    if (x + reach < width) against(a, labels[row + reach * width + x + reach])
                    if (x - reach >= 0) against(a, labels[row + reach * width + x - reach])
                }
            }
        }
        return near
    }

    /**
     * The shape a crumb of [live] joins: the biggest one beside it, or, where the ink round it is
     * wider than [touch], the biggest one within a reach wide enough to clear that ink. Null where it
     * has no shape beside it at all, and the page keeps it rather than lose a shape he can see.
     */
    private fun crumbTarget(
        crumb: Int,
        beside: Map<Int, Int>?,
        labels: IntArray,
        width: Int,
        height: Int,
        touch: Int,
        live: Map<Int, Int>,
        border: Set<Int>,
        wide: HashMap<Int, HashMap<Int, HashMap<Int, Int>>>,
    ): Int? {
        biggestBeside(beside, crumb, live, border)?.let { return it }
        var reach = touch * 2
        while (reach <= CRUMB_REACH) {
            val map = wide.getOrPut(reach) { nearMap(labels, width, height, reach) }
            biggestBeside(map[crumb], crumb, live, border)?.let { return it }
            reach *= 2
        }
        return null
    }

    /** The biggest of the regions [beside] holds, the one it is most against if two are the same size. */
    private fun biggestBeside(beside: Map<Int, Int>?, label: Int, live: Map<Int, Int>, border: Set<Int>): Int? {
        if (beside == null) return null
        var best: Int? = null
        var bestArea = -1
        var bestShared = -1
        for ((other, shared) in beside) {
            if (other == label || !live.containsKey(other) || other in border) continue
            val area = live[other] ?: 0
            if (area > bestArea || (area == bestArea && shared > bestShared)) {
                best = other
                bestArea = area
                bestShared = shared
            }
        }
        return best
    }

    // ---- the colours a page's numbers take ------------------------------------------------------

    /** A colour of [palette] as the rule sees it: where it sits on the ladder, and in its family. */
    private class Look(val l: Double, val c: Double, val h: Double, val family: Int, val step: Int)

    private val looks: Array<Look> = run {
        val steps = IntArray(palette.size)
        val seen = HashMap<Int, Int>()
        for (i in palette.indices) {
            val f = FAMILY[i]
            val n = seen[f] ?: 0
            steps[i] = n
            seen[f] = n + 1
        }
        Array(palette.size) { i ->
            val lab = lab(palette[i])
            val c = Math.hypot(lab[1], lab[2])
            var h = Math.toDegrees(Math.atan2(lab[2], lab[1]))
            if (h < 0) h += 360.0
            Look(lab[0], c, h, FAMILY[i], steps[i])
        }
    }

    private val labs: Array<DoubleArray> = Array(palette.size) { lab(palette[it]) }

    /** How far apart every two colours are, by CIE00: the one table the rule reads. */
    private val apart: Array<DoubleArray> = Array(palette.size) { i ->
        DoubleArray(palette.size) { j -> if (i == j) 0.0 else deltaE00(labs[i], labs[j]) }
    }

    /** How many steps each family has. */
    private val familySize: IntArray = IntArray(10) { f -> FAMILY.count { it == f } }

    /** [argb] as CIELAB under D65. */
    private fun lab(argb: Int): DoubleArray {
        fun lin(v: Int): Double {
            val s = v / 255.0
            return if (s <= 0.04045) s / 12.92 else Math.pow((s + 0.055) / 1.055, 2.4)
        }
        val r = lin((argb shr 16) and 0xFF)
        val g = lin((argb shr 8) and 0xFF)
        val b = lin(argb and 0xFF)
        val x = (0.4124564 * r + 0.3575761 * g + 0.1804375 * b) / 0.95047
        val y = 0.2126729 * r + 0.7151522 * g + 0.0721750 * b
        val z = (0.0193339 * r + 0.1191920 * g + 0.9503041 * b) / 1.08883
        fun f(t: Double) = if (t > 216.0 / 24389.0) Math.cbrt(t) else 841.0 / 108.0 * t + 4.0 / 29.0
        val fx = f(x)
        val fy = f(y)
        val fz = f(z)
        return doubleArrayOf(116.0 * fy - 16.0, 500.0 * (fx - fy), 200.0 * (fy - fz))
    }

    /** The CIE00 distance between two Lab colours (Sharma's form of the 2000 formula). */
    private fun deltaE00(a: DoubleArray, b: DoubleArray): Double {
        val c1 = Math.hypot(a[1], a[2])
        val c2 = Math.hypot(b[1], b[2])
        val cbar = (c1 + c2) / 2.0
        val c7 = Math.pow(cbar, 7.0)
        val g = 0.5 * (1.0 - Math.sqrt(c7 / (c7 + Math.pow(25.0, 7.0))))
        val a1 = (1.0 + g) * a[1]
        val a2 = (1.0 + g) * b[1]
        val p1 = Math.hypot(a1, a[2])
        val p2 = Math.hypot(a2, b[2])
        fun hue(x: Double, y: Double): Double {
            if (x == 0.0 && y == 0.0) return 0.0
            var h = Math.toDegrees(Math.atan2(y, x))
            if (h < 0.0) h += 360.0
            return h
        }
        val h1 = hue(a1, a[2])
        val h2 = hue(a2, b[2])
        val dl = b[0] - a[0]
        val dc = p2 - p1
        var dh = 0.0
        if (p1 * p2 != 0.0) {
            dh = h2 - h1
            if (dh > 180.0) dh -= 360.0 else if (dh < -180.0) dh += 360.0
        }
        val dH = 2.0 * Math.sqrt(p1 * p2) * Math.sin(Math.toRadians(dh / 2.0))
        val lbar = (a[0] + b[0]) / 2.0
        val pbar = (p1 + p2) / 2.0
        var hbar = h1 + h2
        if (p1 * p2 != 0.0) {
            hbar = when {
                Math.abs(h1 - h2) <= 180.0 -> (h1 + h2) / 2.0
                h1 + h2 < 360.0 -> (h1 + h2 + 360.0) / 2.0
                else -> (h1 + h2 - 360.0) / 2.0
            }
        }
        val t = 1.0 - 0.17 * Math.cos(Math.toRadians(hbar - 30.0)) +
            0.24 * Math.cos(Math.toRadians(2.0 * hbar)) +
            0.32 * Math.cos(Math.toRadians(3.0 * hbar + 6.0)) -
            0.20 * Math.cos(Math.toRadians(4.0 * hbar - 63.0))
        val theta = 30.0 * Math.exp(-Math.pow((hbar - 275.0) / 25.0, 2.0))
        val p7 = Math.pow(pbar, 7.0)
        val rc = 2.0 * Math.sqrt(p7 / (p7 + Math.pow(25.0, 7.0)))
        val sl = 1.0 + 0.015 * Math.pow(lbar - 50.0, 2.0) / Math.sqrt(20.0 + Math.pow(lbar - 50.0, 2.0))
        val sc = 1.0 + 0.045 * pbar
        val sh = 1.0 + 0.015 * pbar * t
        val rt = -Math.sin(Math.toRadians(2.0 * theta)) * rc
        val l = dl / sl
        val c = dc / sc
        val h = dH / sh
        return Math.sqrt(l * l + c * c + h * h + rt * c * h)
    }

    /** The middle step of [family], the one its seed region takes. */
    private fun middleOf(family: Int): Int {
        val members = palette.indices.filter { FAMILY[it] == family }
        return members[(members.size - 1) / 2]
    }

    /**
     * The palette index each region takes. Numbers are placed by relation, not by difference: a
     * region wants a colour its neighbours are not, and one that sits beside theirs in the same
     * family or a step away on the ladder, so the page reads as families with tonal steps rather
     * than as a scatter of hues. [shared] counts, for every two regions, how much edge they share;
     * the weights below are those counts as a share of each region's own edge.
     */
    private fun coloursFor(
        count: Int,
        areas: IntArray,
        shared: IntArray,
        sumX: DoubleArray,
        sumY: DoubleArray,
        keyFamily: Int,
    ): IntArray {
        val side = count + 1
        val weight = DoubleArray(side * side)
        for (r in 1..count) {
            var sum = 0.0
            for (m in 1..count) sum += shared[r * side + m].toDouble()
            if (sum > 0.0) for (m in 1..count) weight[r * side + m] = shared[r * side + m] / sum
        }
        val totalArea = (1..count).sumOf { areas[it] }.toDouble().coerceAtLeast(1.0)
        val colour = IntArray(side) { -1 }
        val use = IntArray(palette.size)
        val familyUse = IntArray(10)
        val colourArea = DoubleArray(palette.size)
        val familyArea = DoubleArray(10)

        fun take(c: Int, r: Int) {
            colour[r] = c
            use[c] += 1
            familyUse[FAMILY[c]] += 1
            colourArea[c] += areas[r]
            familyArea[FAMILY[c]] += areas[r]
        }

        fun release(r: Int) {
            val c = colour[r]
            if (c < 0) return
            use[c] -= 1
            familyUse[FAMILY[c]] -= 1
            colourArea[c] -= areas[r]
            familyArea[FAMILY[c]] -= areas[r]
            colour[r] = -1
        }

        fun cost(c: Int, r: Int): Double {
            val look = looks[c]
            val family = FAMILY[c]
            var p = 0.0
            for (m in 1..count) {
                val w = weight[r * side + m]
                if (w <= 0.0) continue
                val cm = colour[m]
                if (cm < 0) continue
                val other = looks[cm]
                val dl = Math.abs(look.l - other.l)
                p += w * (
                    3.0 * Math.max(0.0, (6.0 - apart[c][cm]) / 6.0) +
                        1.0 * Math.max(0.0, (8.0 - dl) / 8.0) +
                        hueTerm(look, other, dl) +
                        0.5 * Math.abs(look.c - other.c) / 80.0 +
                        0.5 * lightTerm(look, other, r, m, sumX, sumY, areas)
                    )
            }
            // The suggested set is a hint, never a cap: these four are nudges a colour that fits the
            // page better outweighs, so no colour in the palette is closed off to a page and he can
            // fill any shape with any of them. They used to be ten times this, which held a page to
            // about five families and left most of the palette unused on it.
            val share = (colourArea[c] + areas[r]) / totalArea
            p += 0.20 * Math.max(0.0, (share - 0.30) / 0.30)
            val famShare = (familyArea[family] + areas[r]) / totalArea
            p += 0.20 * Math.max(0.0, (famShare - 0.55) / 0.45)
            if (familyUse[family] == 0) {
                val inUse = familyUse.count { it > 0 }
                if (inUse >= 5) p += 0.06 else if (inUse >= 2) p += 0.015
            }
            if (family == keyFamily) p -= 0.012
            p += 0.10 * Math.max(0, use[c] - 3)
            return p
        }

        fun best(r: Int): Int {
            var pick = 0
            var low = Double.MAX_VALUE
            for (c in palette.indices) {
                val p = cost(c, r)
                if (p < low - 1e-12) {
                    low = p
                    pick = c
                }
            }
            return pick
        }

        // the biggest region opens the page in the middle of its key family
        if (count >= 1) take(middleOf(keyFamily), 1)
        for (r in 2..count) take(best(r), r)

        // three passes over the page, taking any colour that is strictly better than the one it
        // holds, and stopping as soon as a pass changes nothing
        for (pass in 0 until 3) {
            var changed = false
            for (r in 1..count) {
                val held = colour[r]
                release(r)
                val c = best(r)
                if (c != held && cost(c, r) < cost(held, r) - 1e-12) {
                    take(c, r)
                    changed = true
                } else {
                    take(held, r)
                }
            }
            if (!changed) break
        }
        return colour
    }

    /** What a neighbour's hue costs: a family beside a family, never a hue across the wheel. */
    private fun hueTerm(look: Look, other: Look, dl: Double): Double {
        if (look.c >= 12.0 && other.c >= 12.0) {
            if (look.family == other.family) return 0.4 * Math.max(0.0, (12.0 - dl) / 12.0)
            var gap = Math.abs(look.h - other.h)
            if (gap > 180.0) gap = 360.0 - gap
            return when {
                gap <= 45.0 -> 0.0
                gap <= 100.0 -> 0.8 * (gap - 45.0) / 55.0
                else -> 1.6
            }
        }
        return 0.5 * Math.max(0.0, (12.0 - dl) / 12.0)
    }

    /**
     * The light comes from the upper left: of two regions in one family, the one nearer it should
     * hold the lighter step. Weighted low on purpose: it breaks a tie inside a family and never
     * justifies a clash.
     */
    private fun lightTerm(
        look: Look,
        other: Look,
        r: Int,
        m: Int,
        sumX: DoubleArray,
        sumY: DoubleArray,
        areas: IntArray,
    ): Double {
        if (look.family != other.family) return 0.0
        val rx = sumX[r] / areas[r].coerceAtLeast(1)
        val ry = sumY[r] / areas[r].coerceAtLeast(1)
        val mx = sumX[m] / areas[m].coerceAtLeast(1)
        val my = sumY[m] / areas[m].coerceAtLeast(1)
        // the neighbour is up and to the left of this region: it should be the lighter of the two
        if (mx + my >= rx + ry) return 0.0
        return Math.max(0.0, look.l - other.l) / 50.0
    }
}
