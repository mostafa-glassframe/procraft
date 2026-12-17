package io.github.artcraftandroid.procraft.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import io.github.artcraftandroid.procraft.canvas.TemplateColours
import org.json.JSONObject

/**
 * A template the app ships: the picture in the assets, what it is called, and the shelf it belongs on.
 * Nothing here draws anything: the artwork is a file, and the app only opens it.
 */
data class StudioTemplate(
    val file: String,
    val name: String,
    val category: String,
    /**
     * The template's own colours, as the file they live in, or null for a template numbered in the
     * app's palette. Optional: a pack that ships no colours numbers exactly as it always did.
     */
    val colours: String? = null,
)

/**
 * The templates the app ships, read from `assets/templates/templates.json` (the manifest the artwork is
 * delivered with), and the pictures behind them. A template whose file is missing is dropped rather than
 * shown as an empty card, and a category the app has never heard of still shows, on its own shelf, so a
 * new pack never disappears.
 */
object TemplateLibrary {
    /** Where the manifest is, under the app's assets. */
    private const val Manifest = "templates/templates.json"

    /** The shelves, in the order they are shown: these first, then any the manifest adds, alphabetically. */
    // the shelves in the order the tabs read: All comes before these, then whatever else the pack
    // brings, in its own name order. Epic sits first after All, as he asked for it.
    private val Shelves = listOf("epic", "anime", "geometric", "mandala", "plants")

    private var manifest: List<StudioTemplate>? = null

    /** The thumbnails decoded so far, by file: the grid asks for one per cell as it scrolls past. */
    private val thumbs = HashMap<String, Bitmap?>()

    /** Every template the app ships; empty when the pack has not been added yet. */
    fun all(context: Context): List<StudioTemplate> = manifest ?: read(context).also { manifest = it }

    /** The shelves to show for [templates]: All, then the ones the app knows, then the rest. */
    fun shelves(templates: List<StudioTemplate>): List<String> {
        val there = templates.map { it.category }.filter { it.isNotEmpty() }.distinct()
        val known = Shelves.filter { it in there }
        val other = there.filter { it !in Shelves }.sorted()
        return listOf("All") + known + other
    }

    /** What a shelf is called on screen. */
    fun shelfName(shelf: String): String = when (shelf) {
        "All" -> "All"
        "anime" -> "Anime"
        "geometric" -> "Geometric"
        "mandala" -> "Mandala"
        "plants" -> "Plants"
        else -> shelf.replaceFirstChar { it.uppercase() }
    }

    /** The template's picture as it is shipped, or null when its file is not in the pack. */
    fun picture(context: Context, template: StudioTemplate): Bitmap? = runCatching {
        context.assets.open("templates/" + template.file).use { BitmapFactory.decodeStream(it) }
    }.getOrNull()

    /**
     * The thumbnail the grid shows: the `<slug>-thumb.png` beside the picture, and the picture itself
     * scaled down only if the pack came without one, so a cell never decodes the full-size drawing.
     */
    fun thumb(context: Context, template: StudioTemplate): Bitmap? {
        thumbs[template.file]?.let { return it }
        val small = runCatching {
            val beside = "templates/" + template.file.removeSuffix(".png") + "-thumb.png"
            context.assets.open(beside).use { BitmapFactory.decodeStream(it) }
        }.getOrNull()
        val picture = small ?: picture(context, template)?.let { full ->
            val side = minOf(full.width, full.height).coerceAtLeast(1)
            val step = (side / 384).coerceAtLeast(1)
            Bitmap.createScaledBitmap(full, (full.width / step).coerceAtLeast(1), (full.height / step).coerceAtLeast(1), true)
        }
        thumbs[template.file] = picture
        return picture
    }

    /**
     * The colours the template brought, or null for one that brought none. A file that is missing or
     * unreadable is the same as none: the page is then numbered as it always was, never left blank.
     */
    fun colours(context: Context, template: StudioTemplate): TemplateColours? {
        val file = template.colours ?: return null
        return runCatching {
            context.assets.open("templates/" + file).use { TemplateColours.fromJson(it.readBytes().decodeToString()) }
        }.getOrNull()
    }

    /**
     * The colours shipped beside [file]'s picture (`<name>-colours.json`), whether or not the
     * manifest names them: the same file by the same rule, so a manifest that missed a template
     * cannot leave its page in the app's palette.
     */
    fun coloursBeside(context: Context, file: String): TemplateColours? = runCatching {
        context.assets.open("templates/" + file.removeSuffix(".png") + "-colours.json").use {
            TemplateColours.fromJson(it.readBytes().decodeToString())
        }
    }.getOrNull()

    private fun read(context: Context): List<StudioTemplate> = runCatching {
        val text = context.assets.open(Manifest).bufferedReader().use { it.readText() }
        val list = JSONObject(text).getJSONArray("templates")
        (0 until list.length()).mapNotNull { i ->
            val one = list.getJSONObject(i)
            val file = one.optString("file").trim()
            if (!file.endsWith(".png")) return@mapNotNull null
            val name = one.optString("name").trim().ifBlank {
                file.substringAfterLast('/').removeSuffix(".png").replace('-', ' ').replaceFirstChar { it.uppercase() }
            }
            val colours = one.optString("colours").trim()
            StudioTemplate(
                file, name, one.optString("category").trim().lowercase(),
                colours.ifBlank { null },
            )
        }
    }.getOrDefault(emptyList())
}
