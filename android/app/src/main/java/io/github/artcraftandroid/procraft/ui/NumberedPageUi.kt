package io.github.artcraftandroid.procraft.ui

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.artcraftandroid.procraft.canvas.CanvasViewModel
import io.github.artcraftandroid.procraft.canvas.NumberedPage
import io.github.artcraftandroid.procraft.canvas.Panel
import io.github.artcraftandroid.procraft.canvas.Numbering
import kotlin.math.hypot

/**
 * The page's numbers over the canvas: each region's palette number at its widest point, at one size on
 * the screen however the drawing is sized (12sp at the zoom the page opened at, growing as it is zoomed
 * in), fading away over a moment once the region is filled.
 *
 * Every region that has the room says its number: one too small for the full size gets a smaller one,
 * fitted along the region's own long axis and turned to it, and never smaller than the size that still
 * reads. A region too thin for that carries no mark rather than a dot, which read as a smear sitting
 * on the line art.
 */
@Composable
fun NumberedNumbers(vm: CanvasViewModel) {
    val page = vm.numbered ?: return
    // read again as regions are done
    val rev = vm.numberedRev
    val m = vm.viewMatrix
    // screen pixels one page pixel is, now
    val screen = hypot(m[2], m[3]) * vm.numberedStep
    val density = androidx.compose.ui.platform.LocalDensity.current
    // the numbers keep one size on the screen whatever the zoom, a legible one taken from how wide the
    // page is drawn: zooming in then lets more regions carry a number rather than making them bigger
    val pageWidth = page.width * screen
    val base = maxOf(with(density) { 12.sp.toPx() }, pageWidth * 0.038f)
    // the smallest a number is drawn and still read: under this the region takes a dot instead. A
    // region's room is its widest circle, so the floor is what decides how many of a page's shapes
    // carry a number at all: at 0.85 most pages showed a handful and dotted the rest, which is the
    // "the numbers are short" he reported. 0.45 of the base, about 5.4dp, is the lowest that still
    // reads on a phone and the highest that gets the most templates to his 28 numbers
    val legible = base * 0.45f
    val biggest = base * 1.45f
    val textSize = base
    val paint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.DEFAULT_BOLD
        }
    }
    val fading = vm.numberedFill.values.any { android.os.SystemClock.uptimeMillis() - it < FadeMs }
    // a tap that found no shape leaves a cross where it was taken for, for a moment
    val missLive = vm.numberedMiss != null && android.os.SystemClock.uptimeMillis() - vm.numberedMissAt < MissMs
    // a frame counter: a fade draws again each frame, and stops once nothing is fading
    val tick = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(0L) }
    androidx.compose.runtime.LaunchedEffect(rev, fading, missLive) {
        while (vm.numberedFill.values.any { android.os.SystemClock.uptimeMillis() - it < FadeMs } ||
            (vm.numberedMiss != null && android.os.SystemClock.uptimeMillis() - vm.numberedMissAt < MissMs)
        ) {
            androidx.compose.runtime.withFrameNanos { tick.value = it }
        }
        vm.clearNumberedMiss()
        tick.value = 0L
    }
    Canvas(Modifier.fillMaxSize()) {
        // (read so a frame of a fade draws the page again)
        val now = android.os.SystemClock.uptimeMillis() + (tick.value * 0L)
        drawIntoCanvas { c ->
            val native = c.nativeCanvas
            // the page's own rectangle in the window, so a number is never drawn off the paper
            val originAt = vm.numberedToCanvas(0f, 0f)
            val farAt = vm.numberedToCanvas(page.width.toFloat(), page.height.toFloat())
            val originOn = originAt?.let { vm.canvasToWindow(it) }
            val farOn = farAt?.let { vm.canvasToWindow(it) }
            val paperLeft = originOn?.x ?: 0f
            val paperTop = originOn?.y ?: 0f
            val paperRight = farOn?.x ?: size.width
            val paperBottom = farOn?.y ?: size.height
            // the sheet's edge: a line just inside the paper, in an ink that reads on it and only part
            // solid, so the page's end is seen against the room whatever colour the sheet is
            run {
                val sheet = vm.paperShown
                val lightSheet = !sheet.visible || (sheet.r * 299f + sheet.g * 587f + sheet.b * 114f) / 1000f > 0.5f
                val w = 1.5f * density.density
                paint.color = if (lightSheet) 0xFF1A1A1A.toInt() else 0xFFFFFFFF.toInt()
                paint.alpha = 120
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = w
                native.drawRect(paperLeft + w / 2f, paperTop + w / 2f, paperRight - w / 2f, paperBottom - w / 2f, paint)
                paint.style = Paint.Style.FILL
                paint.strokeWidth = 0f
                paint.alpha = 255
            }
            // a neon page carries no numbers: its colour comes from where the shape sits, not from a palette
            val labels = if (vm.numberedNeon) IntRange.EMPTY else 1..page.count
            // the shapes with the most room say their number first, so a small one gives way to a big one
            // and never the other way round
            val order = labels.sortedByDescending { page.radii.getOrElse(it) { 0f } }
            // the boxes the numbers have taken on the screen, so that no two ever touch
            val taken = ArrayList<FloatArray>(order.size)
            for (r in order) {
                var alpha = 235
                // a filled shape has no number left to say: its colour is the page's own, or the one
                // he mixed into it, and either way the number it was given is no longer true of it
                if (page.filled.getOrElse(r) { false }) {
                    val t = vm.numberedFill[r] ?: continue
                    val k = (now - t) / FadeMs.toFloat()
                    if (k >= 1f) continue
                    alpha = (235 * (1f - k)).toInt()
                }
                val label = (page.colours[r] + 1).toString()
                // the room the shape has at its own long axis, in screen pixels: how far it reaches
                // from its number's place each way along that axis and across it, less a margin off
                // the line. A petal or a palm frond has a tiny circle however long it is, and a number
                // fitted to that circle had no room at all on such a shape
                val along = page.reachMajor.getOrElse(r) { 0f } * 2f * screen - 4f * density.density
                val across = page.reachMinor.getOrElse(r) { 0f } * 2f * screen - 4f * density.density
                val wide = 0.62f * label.length
                // the digits run along the shape's own axis: their length takes the room along it,
                // their height 80% of the room across it, which is what keeps them off the line art
                val fits = if (wide > 0f && across > 0f) minOf(along / wide, across * 0.80f) else 0f
                // a region too thin to hold a digit at a size that reads carries no mark at all: no dot,
                // which he read as a smear on the line art. It is still a region: tapping it fills it, its
                // colour is in the strip, and the count above the strip counts it.
                if (fits < legible) continue
                // a number at a size that reads
                val natural = minOf(fits, biggest)
                // a crowded shape gets a smaller number rather than none: he would rather see a squeezed
                // number than a missing one, so a number with no clear place at its own size tries again
                // smaller, down to the smallest size that still reads. Only a shape with no room for even
                // that size goes without
                val sizes = ArrayList<Float>(5)
                var s = natural
                while (sizes.size < 4 && s > legible) {
                    sizes.add(s)
                    s *= 0.78f
                }
                if (sizes.isEmpty() || sizes[sizes.size - 1] > legible) sizes.add(legible)
                var numberSize = natural
                // the digits take their colour from what they sit on: dark on a light fill, light on
                // a dark one, so the number reads whatever colour the region is given, whether that
                // colour is the page's own or one he picked. A shape not yet filled sits on the
                // page's sheet, and the sheet is the background's own colour now, so the ink is
                // taken from that as well: on a black sheet the numbers go light
                val sheet = vm.paperShown
                // what is behind the number: the fill once the shape is coloured, and while it is
                // bare, the page's own sheet under the page's own ink there. A number on the
                // sunflower's dark head used to be dark on dark
                val bare = if (!sheet.visible) 0f else {
                    val sheetLight = ((sheet.r * 299f + sheet.g * 587f + sheet.b * 114f) / 1000f).coerceIn(0f, 1f)
                    sheetLight * page.behind.getOrElse(r) { 255f }
                }
                val light = if (page.filled.getOrElse(r) { false }) {
                    val under = page.colourOf(r) ?: 0xFFFFFFFF.toInt()
                    ((under shr 16 and 0xFF) * 299 + (under shr 8 and 0xFF) * 587 + (under and 0xFF) * 114) / 1000
                } else {
                    bare.toInt()
                }
                // white and #1A1A1A cross at a luma of 124, so the ink turns over there: below it the
                // white reads better, above it the dark. At the turnover the better of the two reads 4.2,
                // where the old 140 left a band just under it at 3.4
                paint.color = if (light < 123) 0xFFFFFFFF.toInt() else 0xFF1A1A1A.toInt()
                paint.alpha = alpha
                val gap = 2f * density.density
                val reach = page.radii.getOrElse(r) { 0f } * 0.75f
                val axisRad = page.axis.getOrElse(r) { 0f }
                val cosA = kotlin.math.cos(axisRad)
                val sinA = kotlin.math.sin(axisRad)
                // where the number stands: the region's widest point first, then rings out from it that
                // are still inside the shape, taking the first place no other number has taken, so two
                // numbers never touch whatever the page is drawn in. A size that finds no such place
                // gives way to the next size down, so a crowded number is squeezed rather than dropped
                var spot: FloatArray? = null
                for (atSize in sizes) {
                    if (spot != null) break
                    paint.textSize = atSize
                    // the glyph box stays inside the page: a region against the edge would otherwise
                    // put half its number outside the paper
                    val halfW = paint.measureText(label) / 2f
                    val halfH = atSize * 0.5f
                    val leftEdge = paperLeft + halfW
                    val rightEdge = paperRight - halfW
                    val topEdge = paperTop + halfH
                    val bottomEdge = paperBottom - halfH
                    for (step in 0..3) {
                        if (spot != null) break
                        val ring = if (step == 0) 0f else reach * (step / 3f)
                        val ways = if (step == 0) 1 else 8
                        for (i in 0 until ways) {
                            val px: Float
                            val py: Float
                            if (step == 0) {
                                px = page.poles[r * 2]
                                py = page.poles[r * 2 + 1]
                            } else {
                                val angle = i * (Math.PI / 4.0)
                                px = page.poles[r * 2] + (ring * kotlin.math.cos(angle)).toFloat()
                                py = page.poles[r * 2 + 1] + (ring * kotlin.math.sin(angle)).toFloat()
                                // only where it is still the same shape's own paper
                                if (page.regionAt(px.toInt(), py.toInt()) != r) continue
                            }
                            val on = vm.numberedToCanvas(px, py)?.let { vm.canvasToWindow(it) } ?: continue
                            if (on.x < -80f || on.y < -80f || on.x > size.width + 80f || on.y > size.height + 80f) continue
                            val nx = if (leftEdge <= rightEdge) on.x.coerceIn(leftEdge, rightEdge) else (paperLeft + paperRight) / 2f
                            val ny = if (topEdge <= bottomEdge) on.y.coerceIn(topEdge, bottomEdge) else (paperTop + paperBottom) / 2f
                            // the box, turned to the shape's own axis, has to sit on the shape: a
                            // number that crosses the line art is not one he can read
                            if (!numberOnShape(
                                    page, r, (nx - paperLeft) / screen, (ny - paperTop) / screen,
                                    halfW / screen, halfH / screen, cosA, sinA,
                                )
                            ) continue
                            // the box a turned number takes, for telling it from the numbers already there
                            val ex = kotlin.math.abs(halfW * cosA) + kotlin.math.abs(halfH * sinA)
                            val ey = kotlin.math.abs(halfW * sinA) + kotlin.math.abs(halfH * cosA)
                            val l = nx - ex - gap
                            val t = ny - ey - gap
                            val rt = nx + ex + gap
                            val bt = ny + ey + gap
                            var clear = true
                            for (box in taken) {
                                if (rt > box[0] && l < box[2] && bt > box[1] && t < box[3]) {
                                    clear = false
                                    break
                                }
                            }
                            if (!clear) continue
                            spot = floatArrayOf(nx, ny, l, t, rt, bt)
                            break
                        }
                    }
                    if (spot != null) numberSize = atSize
                }
                // no place it could stand, even squeezed to the smallest size that reads, without
                // touching another number: it says nothing rather than print two numbers over each other
                val at = spot ?: continue
                taken.add(floatArrayOf(at[2], at[3], at[4], at[5]))
                paint.textSize = numberSize
                // the digits run along the shape's own long axis
                native.save()
                native.rotate(Math.toDegrees(axisRad.toDouble()).toFloat(), at[0], at[1])
                native.drawText(label, at[0], at[1] + numberSize * 0.36f, paint)
                native.restore()
            }
        }
    }
}

/**
 * Whether a number's box, turned to region [r]'s own axis, sits on that region's paper: its four
 * corners and the middle of each side, all in page pixels, [cx] and [cy] being where it stands and
 * [w] and [h] half its width and half its height. A number that crosses the line art is not one he
 * can read, so a box that does gives way to a smaller one.
 */
private fun numberOnShape(
    page: NumberedPage, r: Int, cx: Float, cy: Float, w: Float, h: Float, cosA: Float, sinA: Float,
): Boolean {
    for (k in 0 until 8) {
        val dx = when (k) { 0 -> -w; 1 -> w; 2 -> -w; 3 -> w; 4 -> 0f; 5 -> 0f; 6 -> -w; else -> w }
        val dy = when (k) { 0 -> -h; 1 -> -h; 2 -> h; 3 -> h; 4 -> -h; 5 -> h; 6 -> 0f; else -> 0f }
        val px = (cx + dx * cosA - dy * sinA).toInt()
        val py = (cy + dx * sinA + dy * cosA).toInt()
        if (page.regionAt(px, py) != r) return false
    }
    return true
}

private const val FadeMs = 450L

/** How long the cross a refused tap leaves stays on the page, in ms. */
private const val MissMs = 2200L

/**
 * The page's palette beside the canvas: every colour it numbers from, in the palette's own order,
 * and how many regions are done. The whole palette stands in the strip, two to a row; 34 colours are
 * taller than the panel, so the colours scroll while the swatches keep the size they are.
 */
@Composable
fun NumberedLegend(
    vm: CanvasViewModel,
    modifier: Modifier = Modifier,
    tall: androidx.compose.ui.unit.Dp = 470.dp,
    swatch: androidx.compose.ui.unit.Dp = 23.dp,
    rowTall: androidx.compose.ui.unit.Dp = 0.dp,
) {
    val page = vm.numbered ?: return
    // a tablet gives every colour a target a finger can hit, which makes the strip wider rather than
    // the swatches smaller: two columns of 48dp and a row as tall as the target
    val wide = if (rowTall > 0.dp) swatch * 2 + 8.dp else 56.dp
    if (vm.numberedNeon) {
        NeonLegend(vm, page, modifier, tall, wide)
        return
    }
    val fill = if (Pc.light) Color(0xF2E7E7E7) else Color(0xE63E3E3E)
    val ink = if (Pc.light) Color(0xFF393939) else Color(0xFFFFFFFF)
    Column(
        modifier.size(wide, tall).keepsItsTouches()
            .clip(RoundedCornerShape(Pc.SliderCorner))
            .background(fill)
            .padding(top = 8.dp, bottom = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("${vm.numberedRev.let { page.done() }} of ${page.count}", color = ink, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Spacer(Modifier.height(5.dp))
        // the ball: the page's colours still to do, and the way to all of them at once
        NumberedBall(vm, ink, if (rowTall > 0.dp) 48.dp else 34.dp)
        if (vm.numberedCustom) Text("custom", color = ink, fontSize = 9.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Spacer(Modifier.height(7.dp))
        // every colour is a button: he picks one, it shows as picked, and the next shape he taps is
        // filled with it; tapping the same colour again lets it go and the shapes go back to their own.
        // Two to a row, as he wants them. 34 colours are 17 rows, taller than the panel: the colours
        // scroll rather than the swatches shrinking into targets hard to hit
        val columns = 2
        val rows = (Numbering.palette.size + columns - 1) / columns
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            for (r in 0 until rows) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.Top) {
                    for (k in 0 until columns) {
                        val i = r + k * rows
                        if (i >= Numbering.palette.size) {
                            Spacer(Modifier.width(swatch))
                            continue
                        }
                        val picked = vm.numberedPicked == i
                        Column(
                            Modifier.width(swatch).then(if (rowTall > 0.dp) Modifier.height(rowTall) else Modifier)
                                .clip(RoundedCornerShape(6.dp)).clickable { vm.pickNumbered(i) },
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(
                                Modifier.size(if (rowTall > 0.dp) 24.dp else 14.dp)
                                    .then(if (picked) Modifier.border(2.dp, ink, RoundedCornerShape(4.dp)) else Modifier)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(Color(page.colourOfNumber(i) ?: Numbering.palette[i])),
                            )
                            Text(
                                "${i + 1}", color = ink, maxLines = 1,
                                fontSize = if (rowTall > 0.dp) 11.sp else 8.sp,
                                fontWeight = if (picked) FontWeight.Bold else FontWeight.Normal,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(1.dp))
            }
        }
    }
}

/**
 * The strip's ball: a small circle made of the colours still needing work - a tick once the page is
 * done - which opens the page's whole palette. Tapping it is the only way to the grid; the colours
 * themselves stay in the strip below it.
 */
@Composable
private fun NumberedBall(vm: CanvasViewModel, ink: Color, dia: androidx.compose.ui.unit.Dp = 34.dp) {
    // read so a filled shape redraws the ball: the revision changes with every fill
    val rev = vm.numberedRev
    val page = vm.numbered
    val left = (0 until Numbering.palette.size).filter { i -> rev >= 0 && vm.numberedLeft(i) > 0 }
    Box(
        Modifier.size(dia).clip(RoundedCornerShape(dia / 2)).clickable { vm.openNumberedBall() },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(dia * 0.82f)) {
            if (left.isEmpty()) {
                // nothing left: a tick rather than a wheel, so the strip itself says the page is done
                val w = size.minDimension * 0.13f
                drawLine(ink, Offset(size.width * 0.20f, size.height * 0.52f), Offset(size.width * 0.42f, size.height * 0.74f), w, androidx.compose.ui.graphics.StrokeCap.Round)
                drawLine(ink, Offset(size.width * 0.42f, size.height * 0.74f), Offset(size.width * 0.80f, size.height * 0.26f), w, androidx.compose.ui.graphics.StrokeCap.Round)
            } else {
                val shown = left.take(6)
                val sweep = 360f / shown.size
                for ((k, i) in shown.withIndex()) {
                    drawArc(Color(page?.colourOfNumber(i) ?: Numbering.palette[i]), k * sweep - 90f, sweep + 0.6f, true)
                }
                drawArc(ink.copy(alpha = 0.55f), 0f, 360f, false, style = androidx.compose.ui.graphics.drawscope.Stroke(width = size.minDimension * 0.06f))
            }
        }
    }
}

/**
 * The page's whole palette, opened from the ball: one large cell per colour, with its number and how
 * many of its shapes are still to do. The colours the page leans on are the ones it suggests, and a
 * finished one reads done; a colour the page does not suggest is still there to pick, so nothing in
 * the palette is closed off to a page.
 */
@Composable
private fun NumberedColourGrid(vm: CanvasViewModel) {
    val page = vm.numbered ?: return
    // read so a filled shape updates the cells: the revision changes with every fill
    val rev = vm.numberedRev
    val ink = if (Pc.light) Color(0xFF262626) else Color(0xFFFFFFFF)
    val panel = if (Pc.light) Color(0xFFF2F2F2) else Color(0xFF333333)
    val dim = if (Pc.light) Color(0xFF6A6A6A) else Color(0xFFB4B4B4)
    Box(
        Modifier.fillMaxSize().background(Color(0x66000000)).clickable { vm.closeNumberedBall() },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.width(344.dp).clip(RoundedCornerShape(24.dp)).background(panel).padding(16.dp).clickable { },
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Page colours", color = ink, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    Text(
                        "${vm.numberedRev.let { page.done() }} of ${page.count} done · ${Numbering.palette.size} colours",
                        color = dim, fontSize = 12.sp, maxLines = 1,
                    )
                }
                Box(
                    Modifier.size(30.dp).clip(RoundedCornerShape(15.dp)).background(Color(0x22000000)).clickable { vm.closeNumberedBall() },
                    contentAlignment = Alignment.Center,
                ) {
                    Text("✕", color = ink, fontSize = 15.sp, maxLines = 1)
                }
            }
            Spacer(Modifier.height(12.dp))
            val perRow = 4
            val gridRows = (Numbering.palette.size + perRow - 1) / perRow
            for (row in 0 until gridRows) {
                Row {
                    for (col in 0 until perRow) {
                        val i = row * perRow + col
                        if (i >= Numbering.palette.size) continue
                        // what is left of it, read through the revision so a fill updates the cell
                        val left = vm.numberedLeft(i)
                        // the page suggests the colours its numbers name; the rest are still his to
                        // pick, so a colour it does not use is never shown as done or greyed out
                        val suggested = vm.numberedTotal(i) > 0
                        val done = suggested && left == 0
                        val face = if (done) Color(page.colourOfNumber(i) ?: Numbering.palette[i]).copy(alpha = 0.32f) else Color(page.colourOfNumber(i) ?: Numbering.palette[i])
                        Column(
                            Modifier.padding(end = 5.dp, bottom = 5.dp).size(72.dp, 60.dp)
                                .clip(RoundedCornerShape(14.dp)).background(face)
                                .clickable { vm.pickNumbered(i) }.padding(start = 8.dp, top = 6.dp),
                        ) {
                            Text("${i + 1}", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                            Spacer(Modifier.weight(1f))
                            Text(
                                if (!suggested) "" else if (done) "done" else "$left left",
                                color = Color.White.copy(alpha = 0.92f), fontSize = 11.sp, maxLines = 1,
                            )
                            Spacer(Modifier.height(6.dp))
                        }
                    }
                }
            }
            Spacer(Modifier.height(2.dp))
            // the way out of the page's colours: a colour he mixes himself
            Row(
                Modifier.fillMaxWidth().height(42.dp).clip(RoundedCornerShape(12.dp)).background(Color(0x22000000))
                    .clickable { vm.pickNumberedCustom() }.padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Custom colour", color = ink, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                Spacer(Modifier.weight(1f))
                Text("mix one", color = dim, fontSize = 12.sp, maxLines = 1)
            }
        }
    }
}

/** The legend's place: against the side the side bar is not on, level with the top of the page. */
@Composable
fun NumberedLegendAt(vm: CanvasViewModel) {
    val page = vm.numbered ?: return
    if (page.count == 0) return
    // the strip fits what height the window has: the phone on its side leaves less than its 470dp,
    // so it takes the room there is and its colours scroll inside it
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
        // the strip's top edge: the top bar's bottom edge and the gap the strip always had under it, so
        // it keeps that gap wherever the bar sits (the bar drops below the status bar and the camera)
        val top = Pc.barShown - Pc.BarFloatY + PaletteStripGap
        val room = (maxHeight - top - 12.dp).coerceAtLeast(200.dp)
        val tall = if (room < 470.dp) room else 470.dp
        // the side the strip is on: the side the side bar is not
        val right = !vm.rightHanded
        // a tablet gives the strip a finger's target for every colour, and its own place: a docked
        // panel takes that edge too, and the strip stands clear of it rather than inside it
        val tablet = isTabletWidth(maxWidth)
        val swatch = if (tablet) 48.dp else 23.dp
        val rowTall = if (tablet) 48.dp else 0.dp
        val stripWide = if (tablet) swatch * 2 + 8.dp else 56.dp
        val docked = tablet && maxWidth > maxHeight && (vm.panel == Panel.COLOR || vm.panel == Panel.LAYERS)
        val inset = if (docked) dockedPanelWidth + 12.dp else 12.dp
        if (!vm.paletteAway) {
            NumberedLegend(
                vm,
                Modifier.align(if (right) Alignment.TopEnd else Alignment.TopStart)
                    .padding(top = top, start = if (right) 12.dp else inset, end = if (right) inset else 12.dp),
                tall = tall,
                swatch = swatch,
                rowTall = rowTall,
            )
        }
        // the tab under the strip's own bottom edge, centred on the strip: a tap puts the strip away and
        // leaves the tab there to bring it back. It is the strip's, not the window's, so it never sits
        // out over the page the way a tab on the window's edge did. Held inside the window when the
        // strip runs the window's full height, so it stays tappable on a short screen
        PaletteTab(
            vm,
            Modifier.align(if (right) Alignment.TopEnd else Alignment.TopStart)
                .padding(
                    // under the strip's bottom edge while it shows; with the strip put away, at the top
                    // edge where the palette now ends, so the tab never hangs mid-screen
                    top = if (vm.paletteAway) top else (top + tall).coerceAtMost(maxHeight - PaletteTabTall - 4.dp),
                    start = if (right) 0.dp else (inset + (stripWide - PaletteTabWide) / 2),
                    end = if (right) (inset + (stripWide - PaletteTabWide) / 2) else 0.dp,
                ),
        )
        // the ball's grid, over the page while he picks from the whole palette
        if (vm.numberedBallOpen) NumberedColourGrid(vm)
    }
}

/**
 * The tab under the palette's bottom edge: a tap puts the strip away and leaves the tab there to
 * bring it back. It hangs under the strip, centred on it, so it reads as the strip's own handle.
 */
@Composable
private fun PaletteTab(vm: CanvasViewModel, modifier: Modifier = Modifier) {
    // the top corners stay square so the tab meets the strip's bottom edge without a seam
    val tab = RoundedCornerShape(bottomStart = PaletteTabCorner, bottomEnd = PaletteTabCorner)
    Box(
        modifier.size(PaletteTabWide, PaletteTabTall)
            .keepsItsTouches()
            .clip(tab)
            .background(Pc.Bar)
            .tap { vm.togglePaletteAway() }
            .drawBehind {
                // a chevron pointing down the way the strip goes while it shows, and up the way it comes
                // back while it is put away
                val ink = Pc.BarGlyph
                val reach = 4.dp.toPx()
                val wide = 1.8.dp.toPx()
                val way = if (vm.paletteAway) -1f else 1f
                val tip = Offset(center.x, center.y + way * reach * 0.5f)
                drawLine(ink, Offset(tip.x - reach, tip.y - way * reach), tip, wide)
                drawLine(ink, tip, Offset(tip.x + reach, tip.y - way * reach), wide)
            },
    )
}

/** The gap between the top bar's bottom edge and the palette's strip (see [NumberedLegendAt]). */
private val PaletteStripGap = 51.dp

/**
 * The palette's tab: a finger's target, 48dp each way, centred on the strip's own width wherever the
 * strip stands.
 */
private val PaletteTabWide = 48.dp
private val PaletteTabTall = 48.dp
private val PaletteTabCorner = 10.dp

/**
 * A neon page's strip: the ramp it fills from, top of the page to bottom, and how many shapes are
 * done. The swatches are a picture of the ramp, not buttons: the colour of a shape comes from where
 * it sits, so there is nothing here to pick.
 */
@Composable
private fun NeonLegend(
    vm: CanvasViewModel,
    page: io.github.artcraftandroid.procraft.canvas.NumberedPage,
    modifier: Modifier = Modifier,
    tall: androidx.compose.ui.unit.Dp = 470.dp,
    wide: androidx.compose.ui.unit.Dp = 56.dp,
) {
    val fill = if (Pc.light) Color(0xF2E7E7E7) else Color(0xE63E3E3E)
    val ink = if (Pc.light) Color(0xFF393939) else Color(0xFFFFFFFF)
    Column(
        modifier.size(wide, tall).keepsItsTouches()
            .clip(RoundedCornerShape(Pc.SliderCorner))
            .background(fill)
            .padding(top = 8.dp, bottom = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("${vm.numberedRev.let { page.done() }} of ${page.count}", color = ink, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Spacer(Modifier.height(7.dp))
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            for (i in 0 until 14) {
                Box(
                    Modifier.size(width = 22.dp, height = 17.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(Color(0xFF000000.toInt() or io.github.artcraftandroid.procraft.canvas.Neon.colour(i / 13f))),
                )
                Spacer(Modifier.height(3.dp))
            }
        }
    }
}
