package io.github.artcraftandroid.procraft.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke

/**
 * A project's cover when it holds no artwork yet: one of a small set of drawings in the app's own
 * style, the same red and near-black the rest of the interface uses. Which one is the project's
 * own and stays its own - the choice comes from a hash of the project's name, not a random pick -
 * so a card never comes back with a different picture than the one it had the time before, and no
 * card in the gallery is ever blank.
 */
private val CoverInk = Color(0xFF141013)

/** How many covers there are. */
private const val CoverCount = 8

private fun coverPick(seed: String): Int {
    var h = 7
    for (c in seed) h = h * 31 + c.code
    return (h and 0x7fffffff) % CoverCount
}

@Composable
fun DefaultCover(seed: String, modifier: Modifier = Modifier) {
    val red = Pc.Accent
    val which = coverPick(seed)
    Canvas(modifier) {
        drawRect(CoverInk)
        coverDraw(which, red)
    }
}

private fun DrawScope.coverDraw(which: Int, red: Color) {
    val w = size.width
    val h = size.height
    val least = minOf(w, h)
    val faint = red.copy(alpha = 0.38f)
    val dim = red.copy(alpha = 0.22f)
    when (which) {
        // rings rising from under the bottom edge
        0 -> {
            for (i in 0..3) {
                val r = least * (0.42f + 0.26f * i)
                drawArc(
                    color = if (i == 3) red else faint,
                    startAngle = 195f,
                    sweepAngle = 150f,
                    useCenter = false,
                    topLeft = Offset(w * 0.12f - r, h * 0.98f - r),
                    size = Size(r * 2f, r * 2f),
                    style = Stroke(width = least * 0.014f * (3 - i) + least * 0.004f),
                )
            }
        }
        // a diamond lattice with one ring on it
        1 -> {
            val step = least * 0.26f
            var x = -h
            while (x < w + h) {
                drawLine(dim, Offset(x, 0f), Offset(x + h, h), strokeWidth = least * 0.008f)
                drawLine(dim, Offset(x, h), Offset(x + h, 0f), strokeWidth = least * 0.008f)
                x += step
            }
            drawCircle(red, radius = least * 0.26f, center = Offset(w * 0.52f, h * 0.5f), style = Stroke(width = least * 0.014f))
        }
        // one disc, held off centre
        2 -> {
            drawCircle(red, radius = least * 0.3f, center = Offset(w * 0.5f, h * 0.47f))
            val dot = least * 0.012f
            for (i in 0 until 7) {
                drawCircle(faint, radius = dot, center = Offset(w * (0.14f + 0.12f * i), h * (0.16f + 0.1f * (i % 3))))
            }
        }
        // waves across it
        3 -> {
            var y = h * 0.18f
            var row = 0
            while (y < h) {
                val path = androidx.compose.ui.graphics.Path()
                path.moveTo(0f, y)
                val amp = least * 0.06f
                val step = w / 6f
                var i = 0
                while (i < 6) {
                    val x0 = step * i
                    path.quadraticBezierTo(x0 + step * 0.25f, y - amp, x0 + step * 0.5f, y)
                    path.quadraticBezierTo(x0 + step * 0.75f, y + amp, x0 + step, y)
                    i++
                }
                drawPath(path, if (row % 2 == 0) red else faint, style = Stroke(width = least * 0.011f))
                y += h * 0.16f
                row++
            }
        }
        // lines fanning from the bottom left corner
        4 -> {
            val from = Offset(-w * 0.05f, h * 1.02f)
            for (i in 0..9) {
                val t = i / 9f
                drawLine(
                    color = if (i % 3 == 0) red else faint,
                    start = from,
                    end = Offset(w * (0.1f + t * 1.05f), h * (1.0f - t * 1.05f)),
                    strokeWidth = least * (if (i % 3 == 0) 0.013f else 0.007f),
                )
            }
        }
        // quarter arcs stacked in the top right
        5 -> {
            for (i in 0..3) {
                val r = least * (0.24f + 0.2f * i)
                drawArc(
                    color = if (i % 2 == 0) red else faint,
                    startAngle = 180f,
                    sweepAngle = 90f,
                    useCenter = false,
                    topLeft = Offset(w * 1.02f - r, -r * 0.04f),
                    size = Size(r * 2f, r * 2f),
                    style = Stroke(width = least * 0.012f),
                )
            }
        }
        // a field of dots, thinning to the right
        6 -> {
            val step = least * 0.14f
            var gy = step * 0.6f
            while (gy < h) {
                var gx = step * 0.6f
                while (gx < w) {
                    val k = 1f - (gx / w) * 0.55f
                    drawCircle(if (k > 0.7f) red else faint, radius = least * 0.018f * k, center = Offset(gx, gy))
                    gx += step
                }
                gy += step
            }
        }
        // a triangle standing on the bottom edge
        else -> {
            val path = androidx.compose.ui.graphics.Path()
            path.moveTo(w * 0.5f, h * 0.2f)
            path.lineTo(w * 0.92f, h * 0.86f)
            path.lineTo(w * 0.08f, h * 0.86f)
            path.close()
            drawPath(path, red, style = Stroke(width = least * 0.013f))
            drawCircle(red, radius = least * 0.05f, center = Offset(w * 0.5f, h * 0.58f))
        }
    }
}
