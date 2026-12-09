package io.github.artcraftandroid.procraft.ui

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.artcraftandroid.procraft.canvas.Numbering

// The five first-run screens, as he approved them: a near-black ground with two red slabs, a
// white canvas card carrying one picture, a huge count, one row and four previews, then the same
// system with the rest of what the app does. Everything is measured in his phone's pixels (582
// wide) and scaled by the window's width, so a wider phone gets the same picture, bigger.

private val OnbGround = Color(0xFF070709)
private val OnbInk = Color(0xFFF5F5F7)
private val OnbDim = Color(0xFF96969E)
private val OnbSub = Color(0xFFA0A0A8)
private val OnbRed = Color(0xFFEA0F2F)
private val OnbRowFill = Color(0xFF121215)
private val OnbRowEdge = Color(0xDC60121E)
private val OnbDot = Color(0xFF5A5A63)
// the dots sit on the red band, so they carry their own dark pill: a grey dot on red was
// unreadable and the current one, red on red, was invisible
private val OnbDotPill = Color(0xCC0B0B0C)
// the icon's own field, the colour the launcher's adaptive icon uses behind its picture
private val OnbIconField = Color(0xFF0B0B0C)

/**
 * The first run's surfaces, named so the app's own interface can take the same ones: the ground it
 * sits on, the card's lit rim, and the glossy face of the one primary button. Gloss belongs to the
 * hero number and that button only; everything else stays clean, or nothing pulls the eye.
 */
// the ground picture's own shape: a window close to it fills and crops, a wider one keeps the dark
private const val OnbSilkShape = 841f / 1870f
// the card's rim, lit along its top and left and dark along its bottom and right, as the icons are lit
private val OnbCardRim = Brush.linearGradient(listOf(Color(0xA6FFFFFF), Color(0x14FFFFFF), Color(0x33000000)))
// the primary button: a specular sweep across its top third over the red, and an edge that holds it
private val OnbButtonGloss = Brush.verticalGradient(0.00f to Color(0x4DFFFFFF), 0.34f to Color(0x00FFFFFF), 1.00f to Color(0x3D000000))
private val OnbButtonEdge = Brush.verticalGradient(listOf(Color(0x6BFFFFFF), Color(0x1F000000)))
// the hero number's sheen, and only the hero number's
private val OnbNumberSheen = Brush.verticalGradient(listOf(Color(0xFFFF7C7C), OnbRed, Color(0xFF8E0010)))
// the way out of the first run: a dark pill, because the top ribbon runs behind it
private val OnbSkipPill = Color(0xE60C0C0E)
private val OnbSkipEdge = Color(0x1EFFFFFF)
private val OnbSkipInk = Color(0xFFE8E8EC)

/** The design's pixels, as this window's: one base pixel is 1/582 of the width. */
private class Onb(val width: Dp) {
    /** A length from the design, in this window. */
    fun d(px: Float): Dp = width * (px / 582f)

    /** A type size from the design, in this window. */
    fun t(px: Float): TextUnit = (width.value * px / 582f).sp
}

private fun asset(context: Context, path: String): ImageBitmap? =
    runCatching { context.assets.open(path).use { BitmapFactory.decodeStream(it) } }.getOrNull()?.asImageBitmap()

/** The screens' words: the count in red, then the rest of the line, the caption under it. */
private data class OnbPage(
    val count: String?,
    val rest: String,
    val caption: String,
    val card: String,
    val strip: String,
    val rowTitle: String,
    val rowSub: String,
)

private fun onbPages(templates: Int, shelves: Int) = listOf(
    OnbPage("615", "Brushes", "38 sets, each with its own touch taper.",
        "onboarding/card1.webp", "onboarding/strip1.webp", "38 Brush Sets", "615 Brushes"),
    OnbPage(templates.toString(), "Templates", "$shelves shelves, every one ready to colour.",
        "onboarding/card2.webp", "onboarding/strip2.webp", "$shelves Shelves", "$templates Templates"),
    OnbPage(null, "Numbered pages", "Tap a number and it fills with its colour.",
        "onboarding/card3.webp", "onboarding/strip3.webp", "${Numbering.palette.size} Colours", "One palette, numbered"),
    OnbPage("6", "Formats", "A picture, a layered file, or clean vector lines.",
        "onboarding/card4.webp", "onboarding/strip4.webp", "PSD, PDF, JPEG", "PNG, TIFF, SVG"),
)

private enum class OnbGlyph { Scan, Signature, Timelapse, Layers }

private val OnbExtras = listOf(
    Triple("Scan a page", "A photo of paper becomes a canvas", OnbGlyph.Scan),
    Triple("Signature", "Sign once, place it anywhere", OnbGlyph.Signature),
    Triple("Time-lapse", "The whole painting, recorded", OnbGlyph.Timelapse),
    Triple("Layers and blending", "Masks, groups, blend modes", OnbGlyph.Layers),
)

/**
 * The first run: five screens over the app, the last one's button opening the gallery. A tap
 * anywhere moves on, as the button does.
 */
@Composable
fun Onboarding(onDone: () -> Unit) {
    val context = LocalContext.current
    val bold = remember { FontFamily(Font("fonts/Quicksand-Bold.ttf", context.assets, FontWeight.Bold)) }
    val medium = remember { FontFamily(Font("fonts/Quicksand-Medium.ttf", context.assets, FontWeight.Medium)) }
    var page by remember { mutableStateOf(0) }
    // the pack itself decides the numbers on these screens: a design added is a file and a line in the
    // manifest, and the epic screen counts what is there rather than a number written here
    val library = remember { TemplateLibrary.all(context) }
    val epic = remember(library) { library.filter { it.category == "epic" } }
    val pages = remember(library) { onbPages(library.size, TemplateLibrary.shelves(library).size - 1) }
    val first = if (epic.isEmpty()) 0 else 1
    val screens = pages.size + first
    val next: () -> Unit = { if (page < screens) page += 1 else onDone() }
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(OnbGround)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { next() },
    ) {
        val m = Onb(maxWidth)
        // the ground: his own red silk, filled to the window and cropped, the black taking the
        // overflow; a window far from the picture's own shape keeps the flat dark rather than
        // stretching the ribbons into a smear. It goes down before anything that sits on it.
        val silk = remember { asset(context, "onboarding/silk.webp") }
        val windowShape = maxWidth / maxHeight
        if (silk != null && windowShape > OnbSilkShape * 0.82f && windowShape < OnbSilkShape * 1.30f) {
            Image(silk, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
        // a way out of the first run from its first screen, without tapping through all of it; the
        // pill is there because the ribbons run behind it, and plain text on them cannot be read
        Text(
            "Skip",
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = m.d(26f), end = m.d(30f))
                .background(OnbSkipPill, RoundedCornerShape(percent = 50))
                .border(m.d(1.2f), OnbSkipEdge, RoundedCornerShape(percent = 50))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onDone() }
                .padding(horizontal = m.d(26f), vertical = m.d(12f)),
            color = OnbSkipInk,
            fontFamily = bold,
            fontWeight = FontWeight.Bold,
            fontSize = m.t(21f),
        )
        Column(Modifier.fillMaxSize()) {
            if (page < first) {
                EpicIntro(m, bold, medium, epic)
            } else if (page - first < pages.size) {
                val p = pages[page - first]
                Spacer(Modifier.height(m.d(85f)))
                // the card's turned bounding box, so the space under it is the same on every screen
                Box(Modifier.fillMaxWidth().height(m.d(406f)), contentAlignment = Alignment.Center) {
                    val art = remember(p.card) { asset(context, p.card) }
                    Box(
                        Modifier
                            .width(m.d(540f))
                            .height(m.d(366f))
                            .graphicsLayer {
                                rotationZ = -4.5f
                                shadowElevation = m.d(26f).toPx()
                                shape = RoundedCornerShape(m.d(26f))
                                clip = true
                            }
                            .background(Color.White)
                            .border(m.d(2f), OnbCardRim, RoundedCornerShape(m.d(26f))),
                    ) {
                        art?.let { Image(it, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                        // the numbered page's legend is drawn here, from the palette itself, so the
                        // count in the row and the numbers on this card cannot drift apart
                        if (p.card.endsWith("card3.webp")) PaletteColumn()
                        // the style the card shows, named on the card itself: the same pill the formats
                        // card's badges are drawn in, in the interface's own text so it stays sharp at any
                        // density and can be reworded without exporting the art again
                        if (p.card.endsWith("card2.webp")) {
                            Box(
                                Modifier.align(Alignment.TopEnd).padding(top = m.d(25f), end = m.d(19f))
                                    .clip(RoundedCornerShape(m.d(15f)))
                                    .background(Color(0xFFF2F2F5))
                                    .padding(horizontal = m.d(13f), vertical = m.d(8f)),
                            ) {
                                Text("Neon", color = Color(0xFF3D3C41), fontFamily = bold, fontWeight = FontWeight.Bold, fontSize = m.t(13.5f))
                            }
                        }
                    }
                }
                Spacer(Modifier.height(m.d(16f)))
                Headline(m, bold, p.count, p.rest)
                Spacer(Modifier.height(m.d(14f)))
                Text(
                    p.caption,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = m.d(40f)),
                    textAlign = TextAlign.Center,
                    color = OnbDim,
                    fontFamily = medium,
                    fontSize = m.t(21f),
                    lineHeight = m.t(29f),
                )
                Spacer(Modifier.height(m.d(36f)))
                OnbRow(m, bold, medium, icon = true, glyph = null, title = p.rowTitle, sub = p.rowSub, height = 112f)
                Spacer(Modifier.height(m.d(36f)))
                val strip = remember(p.strip) { asset(context, p.strip) }
                strip?.let {
                    Image(
                        it,
                        contentDescription = null,
                        modifier = Modifier.width(m.d(508f)).height(m.d(118f)).align(Alignment.CenterHorizontally),
                        contentScale = ContentScale.FillBounds,
                    )
                }
            } else {
                Spacer(Modifier.height(m.d(300f)))
                Text(
                    "Also inside",
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center,
                    color = OnbInk,
                    fontFamily = bold,
                    fontWeight = FontWeight.Bold,
                    fontSize = m.t(58f),
                    lineHeight = m.t(70f),
                )
                Spacer(Modifier.height(m.d(96f)))
                OnbExtras.forEachIndexed { i, (title, sub, glyph) ->
                    if (i > 0) Spacer(Modifier.height(m.d(24f)))
                    OnbRow(m, bold, medium, icon = false, glyph = glyph, title = title, sub = sub, height = 104f)
                }
            }
            Spacer(Modifier.weight(1f))
            Bottom(m, bold, page, if (page < screens) "Next" else "Start drawing", next, screens)
            Spacer(Modifier.height(m.d(64f)))
        }
    }
}

/**
 * The first screen now: the epic shelf and the designs drawn for it, before the four screens that
 * count what the app holds. The pictures are read from the templates folder the manifest names, so
 * a design redrawn is a file replaced, not a change here.
 */
@Composable
private fun EpicIntro(m: Onb, bold: FontFamily, medium: FontFamily, epic: List<StudioTemplate>) {
    val context = LocalContext.current
    Spacer(Modifier.height(m.d(85f)))
    Box(Modifier.fillMaxWidth().height(m.d(406f)), contentAlignment = Alignment.Center) {
        val art = remember(epic) { epic.firstOrNull()?.let { asset(context, "templates/" + it.file) } }
        Box(
            Modifier
                .width(m.d(540f))
                .height(m.d(366f))
                .graphicsLayer {
                    rotationZ = -4.5f
                    shadowElevation = m.d(26f).toPx()
                    shape = RoundedCornerShape(m.d(26f))
                    clip = true
                }
                .background(Color.White)
                .border(m.d(2f), OnbCardRim, RoundedCornerShape(m.d(26f))),
        ) {
            art?.let { Image(it, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit) }
        }
    }
    Spacer(Modifier.height(m.d(16f)))
    Headline(m, bold, epic.size.toString(), "Epic designs")
    Spacer(Modifier.height(m.d(14f)))
    Text(
        "Dense line art made to be coloured, in a shelf of its own.",
        modifier = Modifier.fillMaxWidth().padding(horizontal = m.d(40f)),
        textAlign = TextAlign.Center,
        color = OnbDim,
        fontFamily = medium,
        fontSize = m.t(21f),
        lineHeight = m.t(29f),
    )
    Spacer(Modifier.height(m.d(28f)))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
        // the three on the card: the ones drawn for this screen when the pack has them, so a shelf
        // that grows or is reordered still shows its best three
        val picked = remember(epic) {
            val slugs = epic.map { it.file.substringAfterLast('/').removeSuffix(".png") }
            val shown = listOf("epic-cat", "epic-octopus", "epic-butterfly").filter { it in slugs }
            (shown + slugs.filter { it !in shown }).take(3)
        }
        for (name in picked) {
            val thumb = remember(name) { asset(context, "templates/epic/$name-thumb.png") }
            Box(
                Modifier
                    .padding(horizontal = m.d(9f))
                    .size(m.d(150f))
                    .clip(RoundedCornerShape(m.d(14f)))
                    .background(Color.White),
            ) {
                thumb?.let { Image(it, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
            }
        }
    }
    Spacer(Modifier.height(m.d(26f)))
    OnbRow(m, bold, medium, icon = true, glyph = null, title = "Epic Shelf", sub = "${epic.size} Designs", height = 112f)
}

@Composable
private fun Headline(m: Onb, bold: FontFamily, count: String?, rest: String) {
    Text(
        text = buildAnnotatedString {
            // the sheen is the number's alone: the small copy stays clean
            if (count != null) withStyle(SpanStyle(brush = OnbNumberSheen)) { append(count) }
            withStyle(SpanStyle(color = OnbInk)) {
                if (count != null) append(" ")
                append(rest)
            }
        },
        modifier = Modifier.fillMaxWidth(),
        textAlign = TextAlign.Center,
        color = OnbInk,
        fontFamily = bold,
        fontWeight = FontWeight.Bold,
        fontSize = m.t(62f),
        lineHeight = m.t(74f),
    )
}

/**
 * The numbered page's legend, over the card art where the art's own column used to be.
 *
 * The art is 1040x720 drawn into this card with Crop, so the column's place is the art's own
 * measurements scaled by that crop, taken from the file rather than eyeballed: swatch 42 by 25
 * art pixels with a 5 pixel radius, rows 29.5 apart, the digit 13 pixels from its swatch and 13
 * pixels tall, columns 86 apart, the column's top at 195 and its bottom at 667. The numbers are
 * the palette's own order, so the card shows exactly what the app's strip shows.
 */
@Composable
private fun PaletteColumn() {
    Canvas(Modifier.fillMaxSize()) {
        val scale = maxOf(size.width / 1040f, size.height / 720f)
        val left = (size.width - 1040f * scale) / 2f
        val top = (size.height - 720f * scale) / 2f
        val sw = 42f * scale
        val sh = 25f * scale
        val rad = 5f * scale
        val pitch = 29.5f * scale
        val digit = 18.6f * scale
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF3E3E40.toInt()
            textSize = digit
        }
        val rim = Color(0x463E3E40)
        val palette = io.github.artcraftandroid.procraft.canvas.Numbering.palette
        for (i in palette.indices) {
            val column = if (i < 17) 0 else 1
            val row = if (column == 0) i else i - 17
            val x = left + (635f + column * 86f) * scale
            val y = top + (195f + row * 29.5f) * scale
            val colour = Color(palette[i])
            drawRoundRect(colour, Offset(x, y), Size(sw, sh), CornerRadius(rad, rad))
            // a near-white swatch on the white card reads as a hole without a hairline; the
            // saturated ones are left alone so their edge stays as clean as the art's
            val light = ((palette[i] shr 16 and 0xFF) * 299 + (palette[i] shr 8 and 0xFF) * 587 + (palette[i] and 0xFF) * 114) / 1000
            if (light > 175) drawRoundRect(rim, Offset(x, y), Size(sw, sh), CornerRadius(rad, rad), style = Stroke(maxOf(1f, scale)))
            drawIntoCanvas { c -> c.nativeCanvas.drawText((i + 1).toString(), x + 55f * scale, y + sh / 2f + digit * 0.36f, paint) }
        }
    }
}

/** A row of the app's own: the app's mark in its tile, a title over a subtitle, a chevron. */
@Composable
private fun OnbRow(
    m: Onb,
    bold: FontFamily,
    medium: FontFamily,
    icon: Boolean,
    glyph: OnbGlyph?,
    title: String,
    sub: String,
    height: Float,
) {
    val shape = RoundedCornerShape(m.d(26f))
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = m.d(40f))
            .height(m.d(height))
            .background(OnbRowFill, shape)
            .border(m.d(2f), OnbRowEdge, shape)
            .padding(horizontal = m.d(18f)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon) {
            // the launcher icon itself, drawn the way the About card draws it: the icon's own field
            // and its picture at the adaptive icon's full size, so the row shows the icon he taps
            // rather than a copy with a white plate baked behind it
            Box(
                Modifier.size(m.d(76f)).clip(RoundedCornerShape(m.d(17f))).background(OnbIconField),
                contentAlignment = Alignment.Center,
            ) {
                androidx.compose.foundation.Image(
                    androidx.compose.ui.res.painterResource(io.github.artcraftandroid.procraft.R.drawable.icon_art_foreground),
                    contentDescription = null,
                    modifier = Modifier.requiredSize(m.d(114f)),
                )
            }
        } else if (glyph != null) {
            Glyph(glyph, m.d(52f))
        }
        Spacer(Modifier.width(m.d(26f)))
        Column(Modifier.weight(1f)) {
            Text(title, color = OnbInk, fontFamily = bold, fontWeight = FontWeight.Bold, fontSize = m.t(24f), lineHeight = m.t(29f), maxLines = 1)
            Spacer(Modifier.height(m.d(6f)))
            Text(sub, color = OnbSub, fontFamily = medium, fontSize = m.t(19f), lineHeight = m.t(24f), maxLines = 1)
        }
        Chevron(m.d(22f), OnbDim)
        Spacer(Modifier.width(m.d(24f)))
    }
}

@Composable
private fun Chevron(size: Dp, colour: Color) {
    Canvas(Modifier.size(size)) {
        val w = this.size.width
        val path = Path().apply {
            moveTo(w * 0.16f, w * 0.02f)
            lineTo(w * 0.74f, w * 0.5f)
            lineTo(w * 0.16f, w * 0.98f)
        }
        drawPath(path, colour, style = Stroke(width = w * 0.14f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/** The four glyphs of the last screen, in white, as the app's own rows have them. */
@Composable
private fun Glyph(glyph: OnbGlyph, size: Dp) {
    Canvas(Modifier.size(size)) {
        val r = this.size.width / 2f
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        val stroke = Stroke(width = maxOf(2f, r * 0.13f), cap = StrokeCap.Round, join = StrokeJoin.Round)
        when (glyph) {
            OnbGlyph.Scan -> {
                val arm = r * 0.62f
                for (sx in listOf(-1f, 1f)) {
                    for (sy in listOf(-1f, 1f)) {
                        val x = cx + sx * arm
                        val y = cy + sy * arm
                        drawLine(Color.White, Offset(x, y - sy * r * 0.34f), Offset(x, y), strokeWidth = stroke.width, cap = StrokeCap.Round)
                        drawLine(Color.White, Offset(x - sx * r * 0.34f, y), Offset(x, y), strokeWidth = stroke.width, cap = StrokeCap.Round)
                    }
                }
                val wave = Path().apply {
                    moveTo(cx - r * 0.34f, cy + r * 0.06f)
                    lineTo(cx - r * 0.12f, cy - r * 0.18f)
                    lineTo(cx + r * 0.08f, cy + r * 0.12f)
                    lineTo(cx + r * 0.34f, cy - r * 0.16f)
                }
                drawPath(wave, Color.White, style = stroke)
            }
            OnbGlyph.Signature -> {
                val line = Path()
                for (i in 0..40) {
                    val t = i / 40f
                    val x = cx - r * 0.66f + r * 1.32f * t
                    val y = cy + r * 0.24f * kotlin.math.sin(t * 6.4f) - r * 0.16f * kotlin.math.sin(t * 13f) - r * 0.05f
                    if (i == 0) line.moveTo(x, y) else line.lineTo(x, y)
                }
                drawPath(line, Color.White, style = stroke)
                drawLine(Color.White, Offset(cx - r * 0.66f, cy - r * 0.30f), Offset(cx - r * 0.66f, cy + r * 0.26f), strokeWidth = stroke.width, cap = StrokeCap.Round)
            }
            OnbGlyph.Timelapse -> {
                drawCircle(Color.White, radius = r * 0.66f, center = Offset(cx, cy), style = stroke)
                val play = Path().apply {
                    moveTo(cx - r * 0.16f, cy - r * 0.34f)
                    lineTo(cx + r * 0.36f, cy)
                    lineTo(cx - r * 0.16f, cy + r * 0.34f)
                    close()
                }
                drawPath(play, Color.White)
            }
            OnbGlyph.Layers -> {
                listOf(r * 0.52f to false, 0f to false, -r * 0.52f to true).forEach { (dy, filled) ->
                    val path = Path().apply {
                        moveTo(cx, cy + dy - r * 0.17f)
                        lineTo(cx + r * 0.60f, cy + dy)
                        lineTo(cx, cy + dy + r * 0.17f)
                        lineTo(cx - r * 0.60f, cy + dy)
                        close()
                    }
                    if (filled) drawPath(path, Color.White) else drawPath(path, Color.White, style = stroke)
                }
            }
        }
    }
}

/** The page's dots, and the button that opens the next screen or the gallery. */
@Composable
private fun Bottom(m: Onb, bold: FontFamily, page: Int, label: String, onNext: () -> Unit, screens: Int) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = m.d(40f)).height(m.d(76f)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier
                .padding(start = m.d(4f))
                .background(OnbDotPill, RoundedCornerShape(m.d(17f)))
                .padding(horizontal = m.d(14f), vertical = m.d(9f)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            for (i in 0 until screens) {
                Box(Modifier.width(m.d(26f)), contentAlignment = Alignment.Center) {
                    val r = if (i == page) 7f else 6f
                    Box(Modifier.size(m.d(r * 2f)).background(if (i == page) OnbRed else OnbDot, CircleShape))
                }
            }
        }
        Spacer(Modifier.weight(1f))
        Row(
            Modifier
                .height(m.d(76f))
                .background(OnbRed, RoundedCornerShape(m.d(38f)))
                .background(OnbButtonGloss, RoundedCornerShape(m.d(38f)))
                .border(m.d(1.5f), OnbButtonEdge, RoundedCornerShape(m.d(38f)))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onNext() }
                .padding(horizontal = m.d(32f)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, color = Color.White, fontFamily = bold, fontWeight = FontWeight.Bold, fontSize = m.t(22f))
            Spacer(Modifier.width(m.d(18f)))
            Chevron(m.d(20f), Color.White)
        }
    }
}
