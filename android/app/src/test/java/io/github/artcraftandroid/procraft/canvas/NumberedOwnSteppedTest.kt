package io.github.artcraftandroid.procraft.canvas

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A page numbered in a template's own colours: the two rules the page lives by, held to on a
 * drawing small enough to reason about.
 *
 * The first rule is that two shapes which touch never wear one colour, or the page reads as a single
 * flat mass with no numbers in it. The second is that a shape's colour comes from its own template
 * colour: its hue is the template's, only the lightness steps.
 */
class NumberedOwnSteppedTest {

    /** Two shapes side by side, sharing one ink line, on one template colour. */
    private fun twoShapes(): Numbering.Page {
        val w = 60
        val h = 30
        val lum = IntArray(w * h) { 255 }
        for (y in 4..26) {
            lum[y * w + 4] = 0
            lum[y * w + 56] = 0
        }
        for (x in 4..56) {
            lum[4 * w + x] = 0
            lum[26 * w + x] = 0
        }
        for (y in 5..25) lum[y * w + 30] = 0
        return Numbering.split(w, h, lum, touch = 5, enclosed = false, close = 0)
    }

    private fun hue(c: Int): Double {
        val r = ((c shr 16) and 0xFF) / 255.0
        val g = ((c shr 8) and 0xFF) / 255.0
        val b = (c and 0xFF) / 255.0
        val max = maxOf(r, g, b)
        val min = minOf(r, g, b)
        if (max == min) return -1.0
        val d = max - min
        val h = when (max) {
            r -> 60.0 * (((g - b) / d) % 6.0)
            g -> 60.0 * (((b - r) / d) + 2.0)
            else -> 60.0 * (((r - g) / d) + 4.0)
        }
        return if (h < 0) h + 360.0 else h
    }

    private val brown = 0x784828

    @Test
    fun touchingShapesOnOneColourTakeDifferentSteps() {
        val page = twoShapes()
        assertEquals("the drawing splits into two shapes", 2, page.count)
        assertTrue("the two shapes touch", page.touches[1].contains(2) || page.touches[2].contains(1))
        val stepped = NumberingOwn.stepped(page, IntArray(page.count + 1) { 0 }, intArrayOf(brown))
        assertNotEquals(
            "two shapes that touch must not wear one colour",
            stepped.colours[1], stepped.colours[2],
        )
    }

    @Test
    fun everyStepKeepsTheTemplatesHue() {
        val page = twoShapes()
        val stepped = NumberingOwn.stepped(page, IntArray(page.count + 1) { 0 }, intArrayOf(brown))
        val want = hue(brown)
        for (r in 1..page.count) {
            val c = stepped.palette[stepped.colours[r]]
            val got = hue(c)
            assertTrue(
                "shape $r wears #" + String.format("%06X", c) + " at hue " + got +
                    ", not the template's " + want,
                kotlin.math.abs(got - want) < 12.0,
            )
        }
    }

    @Test
    fun theBaseStepComesBeforeTheLighterOne() {
        val page = twoShapes()
        val stepped = NumberingOwn.stepped(page, IntArray(page.count + 1) { 0 }, intArrayOf(brown))
        // the biggest shape chooses first, and chooses its own colour itself rather than a step of it
        assertEquals(
            "the first shape to choose takes the template's own colour, not a lighter step",
            brown, stepped.palette[stepped.colours[1]],
        )
    }
}
