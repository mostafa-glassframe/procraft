package io.github.artcraftandroid.procraft.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import io.github.artcraftandroid.procraft.canvas.CanvasViewModel
import io.github.artcraftandroid.procraft.canvas.DocumentScan
import java.io.File
import kotlinx.coroutines.launch

/**
 * A page on its way in: the shot, the file the squared page is written to, whose layer it goes on, and
 * whether it opens as a project of its own (the Projects screen's camera) rather than going in the
 * artwork open now (Insert > Scan a page).
 */
internal class ScanJob(
    val shot: File,
    val page: File,
    val privately: Boolean,
    val corners: FloatArray,
    val newProject: Boolean = false,
)

/** The page being lined up, while it is. */
internal object ScanAsk {

    val job = androidx.compose.runtime.mutableStateOf<ScanJob?>(null)

    /** [shot] on its way in: lined up from the corners the page was found with, then squared up. */
    fun start(shot: File, page: File, privately: Boolean, newProject: Boolean = false) {
        job.value = ScanJob(shot, page, privately, DocumentScan.cornersOf(shot), newProject)
    }
}

/**
 * A shot of a page, its corners where they were found and a handle on each to move: the page is
 * squared up from them when it goes in. Colour, grey or black and white, chosen here too.
 */
@Composable
fun ScanAdjust(vm: CanvasViewModel) {
    val job = ScanAsk.job.value ?: return
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val picture = remember(job) { DocumentScan.preview(job.shot) }
    if (picture == null) {
        // nothing to show: the shot goes in as it is
        LaunchedEffect(job) {
            ScanAsk.job.value = null
            runCatching {
                val uri = FileProvider.getUriForFile(context, context.packageName + ".files", job.shot)
                if (job.newProject) vm.newFromPicture(uri, scan = true) else vm.insertPicture(uri, job.privately)
            }
        }
        return
    }
    var corners by remember(job) { mutableStateOf(job.corners.copyOf()) }
    var mode by remember(job) { mutableStateOf(DocumentScan.Mode.COLOUR) }
    var busy by remember(job) { mutableStateOf(false) }
    val ink = Color(0xFFEDEDED)
    val dim = Color(0xFFBDBDBD)
    val accent = Color(0xFF3F9BFF)
    Dialog(
        onDismissRequest = { if (!busy) ScanAsk.job.value = null },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        val wide = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp >= 600
        // the picture on one side and its controls beside it, on a window wide enough for both
        val picturePane: @androidx.compose.runtime.Composable (Modifier) -> Unit = { pane ->
            BoxWithConstraints(pane, contentAlignment = Alignment.Center) {
                val ratio = picture.width.toFloat() / picture.height.toFloat()
                val byWidth = maxWidth
                val byWidthHeight = byWidth / ratio
                val fits = byWidthHeight <= maxHeight
                val boxW = if (fits) byWidth else maxHeight * ratio
                val boxH = if (fits) byWidthHeight else maxHeight
                Box(
                    Modifier.size(boxW, boxH).pointerInput(job) {
                        var held = -1
                        detectDragGestures(
                            onDragStart = { at ->
                                val w = size.width.toFloat()
                                val h = size.height.toFloat()
                                var best = -1
                                var bestD = Float.MAX_VALUE
                                for (i in 0 until 4) {
                                    val dx = corners[i * 2] * w - at.x
                                    val dy = corners[i * 2 + 1] * h - at.y
                                    val d = dx * dx + dy * dy
                                    if (d < bestD) {
                                        bestD = d
                                        best = i
                                    }
                                }
                                held = best
                            },
                            onDragEnd = { held = -1 },
                            onDragCancel = { held = -1 },
                            onDrag = { change, drag ->
                                change.consume()
                                val w = size.width.toFloat()
                                val h = size.height.toFloat()
                                if (held >= 0 && w > 0f && h > 0f) {
                                    val next = corners.copyOf()
                                    next[held * 2] = (next[held * 2] + drag.x / w).coerceIn(0f, 1f)
                                    next[held * 2 + 1] = (next[held * 2 + 1] + drag.y / h).coerceIn(0f, 1f)
                                    corners = next
                                }
                            },
                        )
                    },
                ) {
                    Image(
                        picture.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.FillBounds,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Canvas(Modifier.fillMaxSize()) {
                        val w = size.width
                        val h = size.height
                        val pts = (0 until 4).map { Offset(corners[it * 2] * w, corners[it * 2 + 1] * h) }
                        for (i in 0 until 4) {
                            drawLine(accent, pts[i], pts[(i + 1) % 4], strokeWidth = 2.dp.toPx())
                        }
                        for (p in pts) {
                            drawCircle(Color.White, radius = 8.dp.toPx(), center = p)
                            drawCircle(accent, radius = 4.5.dp.toPx(), center = p)
                        }
                    }
                }
            }
        }
        val controls: @androidx.compose.runtime.Composable (Modifier) -> Unit = { pane ->
            Column(pane, horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                for (choice in listOf(
                    DocumentScan.Mode.COLOUR to "Colour",
                    DocumentScan.Mode.GREY to "Grey",
                    DocumentScan.Mode.INK to "Black & white",
                )) {
                    val on = mode == choice.first
                    Text(
                        choice.second,
                        color = if (on) accent else dim,
                        fontSize = 15.sp,
                        modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { mode = choice.first }
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Cancel",
                    color = dim,
                    fontSize = 16.sp,
                    modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { if (!busy) ScanAsk.job.value = null }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                )
                Text(
                    if (busy) "Squaring up..." else "Done",
                    color = accent,
                    fontSize = 16.sp,
                    modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable {
                        if (busy) return@clickable
                        busy = true
                        val at = corners.copyOf()
                        val asMode = mode
                        scope.launch {
                            val made = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                DocumentScan.square(job.shot, at, asMode, job.page)
                            }
                            val out = if (made) job.page else job.shot
                            ScanAsk.job.value = null
                            // the page is shown before it goes anywhere: signed, kept as a file, or shot again
                            ScanResultAsk.show(out, job.privately, job.newProject)
                        }
                    }.padding(horizontal = 14.dp, vertical = 10.dp),
                )
            }
        
            }
        }
        Column(
            Modifier.fillMaxSize().background(Color(0xFF101010)).padding(horizontal = 18.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {

            Text("Line up the page's corners", color = ink, fontSize = 17.sp)
            Spacer(Modifier.height(4.dp))
            Text("Drag a corner onto the page's own", color = dim, fontSize = 13.sp)
            Spacer(Modifier.height(12.dp))
            if (wide) {
                Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    picturePane(Modifier.weight(1f).fillMaxWidth())
                    controls(Modifier.width(320.dp).fillMaxHeight())
                }
            } else {
                picturePane(Modifier.weight(1f).fillMaxWidth())
                controls(Modifier.fillMaxWidth())
            }
        }
    }
}
