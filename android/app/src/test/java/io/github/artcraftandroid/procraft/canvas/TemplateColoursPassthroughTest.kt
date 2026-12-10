package io.github.artcraftandroid.procraft.canvas

import java.io.File
import javax.imageio.ImageIO
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A template that ships no colours must number exactly as it did before templates could have any:
 * the same regions, the same numbers, the same palette colours, byte for byte. And a template that
 * does ship colours must keep every one of those regions and numbers, changing only the colours.
 *
 * The golden file is the engine's own output for this drawing, recorded before this change.
 */
class TemplateColoursPassthroughTest {

    private fun resource(name: String): ByteArray =
        checkNotNull(javaClass.getResourceAsStream(name)) { "missing test resource $name" }.use { it.readBytes() }

    /** The page's luminance grid, built the way the app builds it from a template picture. */
    private fun lum(): Triple<IntArray, Int, Int> {
        val file = File.createTempFile("template", ".png")
        file.writeBytes(resource("/templates/anime-girl-twin-tails.png"))
        val img = ImageIO.read(file)
        file.delete()
        val block = ((maxOf(img.width, img.height) + 511) / 512).coerceAtLeast(1)
        val pw = img.width / block
        val ph = img.height / block
        val lum = IntArray(pw * ph)
        for (y in 0 until ph) for (x in 0 until pw) {
            var low = 255
            for (dy in 0 until block) for (dx in 0 until block) {
                val c = img.getRGB(x * block + dx, y * block + dy)
                val a = (c ushr 24) and 0xFF
                val l = (((c shr 16) and 0xFF) * 299 + ((c shr 8) and 0xFF) * 587 + (c and 0xFF) * 114) / 1000
                val v = (l * a + 255 * (255 - a)) / 255
                if (v < low) low = v
            }
            lum[y * pw + x] = low
        }
        return Triple(lum, pw, ph)
    }

    /** The page written the way the golden was written, so the two can be compared as bytes. */
    private fun text(page: Numbering.Page, w: Int, h: Int, touch: Int): String {
        val sb = StringBuilder()
        sb.append("{\"width\":").append(w).append(",\"height\":").append(h)
        sb.append(",\"count\":").append(page.count).append(",\"touch\":").append(touch)
        sb.append(",\"palette\":[")
        Numbering.palette.forEachIndexed { i, v ->
            if (i > 0) sb.append(',')
            sb.append('"').append(String.format("#%06X", v and 0xFFFFFF)).append('"')
        }
        sb.append("],\"colours\":[")
        for (r in 1..page.count) {
            if (r > 1) sb.append(',')
            sb.append(page.colours[r])
        }
        sb.append("],\"runs\":[")
        var at = 0
        var first = true
        while (at < page.labels.size) {
            val v = page.labels[at]
            var end = at + 1
            while (end < page.labels.size && page.labels[end] == v) end += 1
            if (!first) sb.append(',')
            first = false
            sb.append(v).append(':').append(end - at)
            at = end
        }
        sb.append("]}")
        return sb.toString()
    }

    @Test
    fun noColoursNumbersExactlyAsBefore() {
        val (lum, pw, ph) = lum()
        val block = ((2048 + 511) / 512).coerceAtLeast(1)
        val touch = if (block >= 4) 5 else 18 / block
        val page = Numbering.split(pw, ph, lum, touch = touch)
        val golden = resource("/templates/anime-girl-twin-tails-engine.json").decodeToString()
        assertEquals("a template with no colours must number byte for byte as it did", golden, text(page, pw, ph, touch))
        val plain: NumberedPage = checkNotNull(NumberedPage.from(pw, ph, lum, touch = touch))
        assertTrue("a page with no template colours has no palette of its own", plain.palette.isEmpty())
        for (r in 1..plain.count) assertEquals(Numbering.palette.getOrElse(plain.colours[r]) { 0 }, plain.ownColour(r))
    }

    @Test
    fun coloursKeepEveryShapeAndNumberAndChangeOnlyTheColours() {
        val (lum, pw, ph) = lum()
        val touch = 5
        val plain: NumberedPage = checkNotNull(NumberedPage.from(pw, ph, lum, touch = touch))
        // a page with a colour map is also sealed: gaps closed by 2 cells and enclosed shapes kept
        val sealed = Numbering.split(pw, ph, lum, touch = touch, enclosed = true, close = 2)
        assertTrue("the seal may add shapes but must never lose one", sealed.count >= plain.count)
        // the drawing's own shapes decide the colours, so a map made of them is a fair stand-in for
        // a template that ships one
        val palette = intArrayOf(0xEAD1AB, 0x8F5C41, 0xFCADA5, 0x3E8B5B, 0xC8C0B6)
        val map = IntArray(sealed.labels.size) {
            if (sealed.labels[it] in 1..sealed.count) sealed.labels[it] % palette.size else 0
        }
        val own: NumberedPage = checkNotNull(
            NumberedPage.from(pw, ph, lum, touch = touch, templateColours = TemplateColours(pw, ph, palette, map))
        )

        assertEquals("a colour map must not add or remove a shape", sealed.count, own.count)
        assertTrue("a colour map must not move a shape", sealed.labels.contentEquals(own.labels))
        assertTrue("a page with template colours carries its own palette", own.palette.isNotEmpty())
        var changed = 0
        for (r in 1..own.count) if (plain.colours.getOrElse(r) { 0 } != own.colours[r]) changed += 1
        assertTrue("a colour map must change at least one colour", changed > 0)
        // two shapes that touch must not share a colour, or the page reads as one flat mass
        for (r in 1..own.count) {
            val mine = own.ownColour(r)
            for (n in sealed.touches.getOrElse(r) { IntArray(0) }) {
                if (n != r && n in 1..own.count) assertTrue("shapes $r and $n touch and share a colour", mine != own.ownColour(n))
            }
        }
    }
}
