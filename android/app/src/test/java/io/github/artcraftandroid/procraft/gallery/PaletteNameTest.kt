package io.github.artcraftandroid.procraft.gallery

import org.junit.Assert.assertEquals
import org.junit.Test

class PaletteNameTest {
    /** A photo's own name says the day it was taken, and that day names the palette. */
    @Test
    fun aPhotosNameGivesItsDay() {
        assertEquals("Palette 7 Dec 2026", paletteNameFor("IMG_20261207_064449.jpg"))
        assertEquals("Palette 7 Dec 2026", paletteNameFor("2026-12-07 06.44.49.jpg"))
        assertEquals("Palette 1 Mar 2019", paletteNameFor("holiday_20190301_1.jpg"))
    }

    /** A name with no day in it gives the plain name rather than an invented one. */
    @Test
    fun aNameWithNoDayGivesThePlainName() {
        assertEquals(PALETTE_NAME_NONE, paletteNameFor(null))
        assertEquals(PALETTE_NAME_NONE, paletteNameFor("screenshot.png"))
        assertEquals(PALETTE_NAME_NONE, paletteNameFor("IMG_20261345.jpg"))
    }
}
