package io.github.artcraftandroid.procraft.gallery

/** Thirty swatches a palette holds: ten across, three down (the shared core keeps them). */
const val PALETTE_SLOTS = 30

/** The most pixels a picture is read at for a palette made from it: past it, it's read smaller. */
const val PALETTE_PICTURE_MOST = 8_000_000L

/**
 * How much smaller a [width] × [height] picture is read for a palette made from it: whole (1), so
 * its colours come exactly as they are, unless it has more than [PALETTE_PICTURE_MOST] pixels;
 * then the least power of two that brings it within them.
 */
fun paletteSampleSize(width: Int, height: Int): Int {
    var sample = 1
    while ((width / sample).toLong() * (height / sample) > PALETTE_PICTURE_MOST) sample *= 2
    return sample
}

/**
 * [bitmap]'s pixels as the shared core takes a picture for a palette: four bytes a pixel (alpha,
 * red, green, blue), straight, in sRGB; read a strip of rows at a time.
 */
fun paletteArgb(bitmap: android.graphics.Bitmap): ByteArray {
    val (w, h) = bitmap.width to bitmap.height
    val out = java.nio.ByteBuffer.allocate(w * h * 4)
    val ints = out.asIntBuffer()
    val rows = maxOf(1, 65_536 / maxOf(1, w))
    val strip = IntArray(w * rows)
    var y = 0
    while (y < h) {
        val n = minOf(rows, h - y)
        bitmap.getPixels(strip, 0, w, 0, y, w, n)
        ints.put(strip, 0, w * n)
        y += n
    }
    return out.array()
}

/** A named set of swatches (0xRRGGBB, or null for an empty slot). */
data class Palette(val name: String, val colors: List<Int?>) {
    init {
        require(colors.size == PALETTE_SLOTS)
    }
}

/** What a palette made from a photo is called when the photo's own name says no day. */
const val PALETTE_NAME_NONE = "Palette from photo"

/** The most a photo is shown at in the sheet: past it, a smaller copy is made to show. */
const val PALETTE_PREVIEW_MOST = 720

/**
 * The name a palette made from a photo gets: the day the photo's own name says ("Palette 7 Dec
 * 2026"), else [PALETTE_NAME_NONE]. Only the day is taken from the name, and nothing is guessed: a
 * name with no day in it gives the plain name rather than an invented place.
 */
fun paletteNameFor(displayName: String?): String {
    val months = arrayOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
    val found = Regex("(19|20)(\\d\\d)[-_. ]?([01]\\d)[-_. ]?([0-3]\\d)").find(displayName ?: "")
        ?: return PALETTE_NAME_NONE
    val month = found.groupValues[3].toInt()
    val day = found.groupValues[4].toInt()
    if (month !in 1..12 || day !in 1..31) return PALETTE_NAME_NONE
    return "Palette $day ${months[month - 1]} ${found.groupValues[1]}${found.groupValues[2]}"
}

/**
 * The colours a photo gave, as the sheet shows them before they are kept: the colours, the name they
 * would be kept under, and a small copy of the photo itself.
 */
data class PalettePreview(val colours: List<Int>, val name: String, val picture: android.graphics.Bitmap?)

/** The name the picker knows the picture at [uri] by, or null where it says none. */
fun paletteDisplayName(resolver: android.content.ContentResolver, uri: android.net.Uri): String? =
    runCatching {
        resolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { found ->
            if (found.moveToFirst()) found.getString(0) else null
        }
    }.getOrNull()

/** [bitmap] as the sheet shows it: itself where it is small enough, a smaller copy where it isn't. */
fun paletteThumbnail(bitmap: android.graphics.Bitmap): android.graphics.Bitmap {
    val longest = maxOf(bitmap.width, bitmap.height)
    if (longest <= PALETTE_PREVIEW_MOST) return bitmap.copy(android.graphics.Bitmap.Config.ARGB_8888, false)
    val k = PALETTE_PREVIEW_MOST.toFloat() / longest
    return android.graphics.Bitmap.createScaledBitmap(
        bitmap,
        (bitmap.width * k).toInt().coerceAtLeast(1),
        (bitmap.height * k).toInt().coerceAtLeast(1),
        true,
    )
}
