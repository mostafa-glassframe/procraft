package io.github.artcraftandroid.procraft.canvas

/**
 * The ready-made sets a numbered page can be coloured from: 24 colours each, six families of four,
 * light step to dark step inside a family. The families are what the rule reads: two touching
 * regions never take the same family at the same step, and every family sits on one lightness
 * ladder, so any two of them meet at a known value.
 *
 * ProCraft, the default, is not here: it is the palette [Numbering] has always numbered from, ten
 * families of 34 colours, and it stays exactly as it is.
 *
 * Not wired up yet: the rule in [Numbering] still reads its own palette. A set carries its colours
 * and its families; which families have a hue is worked out from the colours, not listed by hand.
 */
class PaletteSet(val id: String, val name: String, val colors: IntArray, val family: IntArray)

object PaletteSets {

    /** Jewel Tones: 6 families of 4. */
    val JewelTones = PaletteSet(
        "jewel-tones",
        "Jewel Tones",
        intArrayOf(
            0xFF6B6B.toInt(), 0xE23A3A.toInt(), 0xB01F2F.toInt(), 0x7A1220.toInt(), // family 1
            0xFFB347.toInt(), 0xF08A1E.toInt(), 0xC25E0F.toInt(), 0x8A3E08.toInt(), // family 2
            0x4FD1A5.toInt(), 0x22A87C.toInt(), 0x13795A.toInt(), 0x0B4B39.toInt(), // family 3
            0x6AA9FF.toInt(), 0x3A72E0.toInt(), 0x2350A8.toInt(), 0x16336B.toInt(), // family 4
            0xB98CFF.toInt(), 0x8A5CE0.toInt(), 0x6437A8.toInt(), 0x3F226B.toInt(), // family 5
            0xFFE08A.toInt(), 0xF2C34B.toInt(), 0xC9992A.toInt(), 0x8A6A16.toInt(), // family 6
        ),
        intArrayOf(
            0, 0, 0, 0, 1, 1, 1, 1, 2, 2, 2, 2,
            3, 3, 3, 3, 4, 4, 4, 4, 5, 5, 5, 5,
        ),
    )

    /** Pastel: 6 families of 4. */
    val Pastel = PaletteSet(
        "pastel",
        "Pastel",
        intArrayOf(
            0xFFE3E8.toInt(), 0xFFC2CD.toInt(), 0xF79CAE.toInt(), 0xE07A90.toInt(), // family 1
            0xFFEEDD.toInt(), 0xFFD5B5.toInt(), 0xF7B183.toInt(), 0xE08A5A.toInt(), // family 2
            0xFFF7D9.toInt(), 0xFFEBA8.toInt(), 0xF5D877.toInt(), 0xDFBB4C.toInt(), // family 3
            0xE3F7EC.toInt(), 0xC2EBD6.toInt(), 0x96D9B8.toInt(), 0x6BBE93.toInt(), // family 4
            0xE4F1FB.toInt(), 0xC2DEF5.toInt(), 0x94C2E8.toInt(), 0x6A9FD0.toInt(), // family 5
            0xEFE7FB.toInt(), 0xD8C9F5.toInt(), 0xB9A2E8.toInt(), 0x9078C9.toInt(), // family 6
        ),
        intArrayOf(
            0, 0, 0, 0, 1, 1, 1, 1, 2, 2, 2, 2,
            3, 3, 3, 3, 4, 4, 4, 4, 5, 5, 5, 5,
        ),
    )

    /** Vibrant: 6 families of 4. */
    val Vibrant = PaletteSet(
        "vibrant",
        "Vibrant",
        intArrayOf(
            0xFF5FD1.toInt(), 0xE22FAE.toInt(), 0xB01B86.toInt(), 0x7A115C.toInt(), // family 1
            0xFF9A3C.toInt(), 0xF2701A.toInt(), 0xC2500C.toInt(), 0x8A3606.toInt(), // family 2
            0xB6F542.toInt(), 0x8CD41A.toInt(), 0x6AA80C.toInt(), 0x487506.toInt(), // family 3
            0x4FE8E0.toInt(), 0x1FC0B8.toInt(), 0x128F8A.toInt(), 0x0A5F5C.toInt(), // family 4
            0x8A5CFF.toInt(), 0x6A35E0.toInt(), 0x4E22A8.toInt(), 0x33166B.toInt(), // family 5
            0xFF4D4D.toInt(), 0xE02424.toInt(), 0xB01414.toInt(), 0x7A0B0B.toInt(), // family 6
        ),
        intArrayOf(
            0, 0, 0, 0, 1, 1, 1, 1, 2, 2, 2, 2,
            3, 3, 3, 3, 4, 4, 4, 4, 5, 5, 5, 5,
        ),
    )

    /** Earthy: 6 families of 4. */
    val Earthy = PaletteSet(
        "earthy",
        "Earthy",
        intArrayOf(
            0xF0D5C0.toInt(), 0xD9A985.toInt(), 0xB57F58.toInt(), 0x7E5537.toInt(), // family 1
            0xDDE0B0.toInt(), 0xBCC178.toInt(), 0x8E9450.toInt(), 0x5F6434.toInt(), // family 2
            0xC7D3B5.toInt(), 0x9BAE86.toInt(), 0x6E8259.toInt(), 0x48583A.toInt(), // family 3
            0xE3A48A.toInt(), 0xC4704E.toInt(), 0x9A4B2E.toInt(), 0x6B301B.toInt(), // family 4
            0xEFE3CC.toInt(), 0xD8C4A0.toInt(), 0xB49B72.toInt(), 0x7E6A48.toInt(), // family 5
            0xC9CFD6.toInt(), 0x9AA4AE.toInt(), 0x6E7883.toInt(), 0x474F58.toInt(), // family 6
        ),
        intArrayOf(
            0, 0, 0, 0, 1, 1, 1, 1, 2, 2, 2, 2,
            3, 3, 3, 3, 4, 4, 4, 4, 5, 5, 5, 5,
        ),
    )

    /** Classic: 6 families of 4. */
    val Classic = PaletteSet(
        "classic",
        "Classic",
        intArrayOf(
            0xFFD24D.toInt(), 0xFFB020.toInt(), 0xE08A00.toInt(), 0xA85F00.toInt(), // family 1
            0xFF6A4D.toInt(), 0xE8412A.toInt(), 0xB92A18.toInt(), 0x7E1B0E.toInt(), // family 2
            0x5A7BFF.toInt(), 0x2F52E0.toInt(), 0x1F3AA8.toInt(), 0x14266B.toInt(), // family 3
            0x2FA98A.toInt(), 0x1A8570.toInt(), 0x0F6353.toInt(), 0x094138.toInt(), // family 4
            0xC97B4A.toInt(), 0xA85A2E.toInt(), 0x7E401F.toInt(), 0x542A14.toInt(), // family 5
            0xFFF6E6.toInt(), 0xE8D9BF.toInt(), 0xC0AE8F.toInt(), 0x8A7A5E.toInt(), // family 6
        ),
        intArrayOf(
            0, 0, 0, 0, 1, 1, 1, 1, 2, 2, 2, 2,
            3, 3, 3, 3, 4, 4, 4, 4, 5, 5, 5, 5,
        ),
    )

    /** Every set he can choose, in the order the sheet shows them. */
    val all: List<PaletteSet> = listOf(JewelTones, Pastel, Vibrant, Earthy, Classic)

    fun byId(id: String): PaletteSet? = all.firstOrNull { it.id == id }
}
