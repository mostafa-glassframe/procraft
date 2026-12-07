package io.github.artcraftandroid.procraft.ui

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.pdf.PdfDocument
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import io.github.artcraftandroid.procraft.SaveToGalleryActivity
import io.github.artcraftandroid.procraft.canvas.CanvasViewModel
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * A page that came out of the scanner, waiting to be kept: the file it was squared up into, and the
 * way it came in, so that saving it can put it where it was going.
 */
internal class ScanOutcome(
    val page: File,
    val privately: Boolean,
    val newProject: Boolean,
)

/** The scan result, while it shows: the page just scanned, before it goes into the artwork or a file. */
internal object ScanResultAsk {

    val showing = androidx.compose.runtime.mutableStateOf<ScanOutcome?>(null)

    fun show(page: File, privately: Boolean, newProject: Boolean) {
        showing.value = ScanOutcome(page, privately, newProject)
    }
}

/** What a scan is kept as. */
private enum class ScanFormat(val ext: String, val mime: String, val label: String) {
    PDF("pdf", "application/pdf", "PDF"),
    JPG("jpg", "image/jpeg", "JPG"),
    PNG("png", "image/png", "PNG"),
}

/**
 * The page the scanner squared up, shown at the size it will be seen at: signed if a signature is
 * put on it, saved as a PDF, a JPG or a PNG, or shot again. Saving it puts it in the artwork it was
 * scanned into, as it always went in, and the file beside it in the gallery (or in Downloads, for a
 * PDF). Nothing goes in until Save is tapped: Retake, or the way back out, leaves the artwork as it
 * was.
 */
@Composable
fun ScanResult(vm: CanvasViewModel) {
    val outcome = ScanResultAsk.showing.value ?: return
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val page = remember(outcome) {
        runCatching { BitmapFactory.decodeFile(outcome.page.path) }.getOrNull()
    }
    var format by remember(outcome) { mutableStateOf(ScanFormat.PDF) }
    var busy by remember(outcome) { mutableStateOf(false) }
    var signed by remember(outcome) { mutableStateOf<Bitmap?>(null) }
    var signing by remember(outcome) { mutableStateOf(false) }
    // where the signature sits on the page, as a share of its width and height, and how wide it is:
    // he drags and pinches it into place, and the saved file puts it exactly there
    var sigAt by remember(outcome) { mutableStateOf(androidx.compose.ui.geometry.Offset(0.74f, 0.88f)) }
    var sigScale by remember(outcome) { mutableStateOf(0.42f) }
    val dir = remember { File(context.cacheDir, "exports").apply { mkdirs() } }
    // the camera writes its picture to a file of ours, as it does on the way in
    var shot by remember(outcome) { mutableStateOf<File?>(null) }
    val takePicture = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { taken ->
        val written = shot
        shot = null
        if (taken && written != null) {
            // lined up again from its corners, and back here when it is squared up
            ScanResultAsk.showing.value = null
            ScanAsk.start(written, File(dir, "camera-page.jpg"), outcome.privately, outcome.newProject)
        }
    }
    fun shoot() {
        val file = File(dir, "camera-scan.jpg")
        shot = file
        runCatching {
            takePicture.launch(FileProvider.getUriForFile(context, context.packageName + ".files", file))
        }.onFailure { shot = null; vm.showNotice("The camera didn't open", warning = true) }
    }
    val askCamera = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) shoot() else vm.showNotice("The camera needs its leave to shoot again", warning = true)
    }
    fun retake() {
        // the camera's leave is asked for on the tap, never at start
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        if (granted) shoot() else askCamera.launch(Manifest.permission.CAMERA)
    }
    fun save() {
        val picture = page ?: return
        if (busy) return
        busy = true
        val asFormat = format
        val signature = signed
        val name = "scan-" + SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        val dest = File(dir, "$name.${asFormat.ext}")
        val goingIn = File(dir, "scan-page.jpg")
        scope.launch {
            val at = sigAt
            val wide = sigScale
            val written = withContext(Dispatchers.IO) { writeScan(picture, signature, at, wide, asFormat, dest, goingIn) }
            busy = false
            if (written == null) {
                vm.showNotice("Couldn't save the scan", warning = true)
                return@launch
            }
            runCatching { context.startActivity(SaveToGalleryActivity.intent(context, listOf(written.first), asFormat.mime)) }
            runCatching {
                val uri = FileProvider.getUriForFile(context, context.packageName + ".files", written.second)
                if (outcome.newProject) vm.newFromPicture(uri) else vm.insertPicture(uri, outcome.privately)
            }
            ScanResultAsk.showing.value = null
        }
    }
    val ink = Color(0xFFEDEDED)
    val dim = Color(0xFFBDBDBD)
    val accent = Color(0xFF3F9BFF)
    Dialog(
        onDismissRequest = { if (!busy) ScanResultAsk.showing.value = null },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            Modifier.fillMaxSize().background(Color(0xFF101010)).padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 24.dp),
        ) {
            // the title's row, its name at the left and the way to shoot it again at the right
            Row(Modifier.fillMaxWidth().height(56.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Your scan", color = ink, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1, modifier = Modifier.weight(1f).padding(start = 4.dp))
                Text(
                    "Retake",
                    color = accent,
                    fontSize = 15.sp,
                    maxLines = 1,
                    modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { if (!busy) retake() }.padding(horizontal = 6.dp, vertical = 8.dp),
                )
            }
            Spacer(Modifier.height(8.dp))
            // the page, on its card, with the signature on it once there is one
            Box(
                Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0xFF1B1B1B)).padding(12.dp),
            ) {
                Box(Modifier.fillMaxSize().clip(RoundedCornerShape(6.dp)).background(Color.White)) {
                    if (page != null) {
                        Image(
                            page.asImageBitmap(),
                            contentDescription = "The page scanned",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    signed?.let { signature ->
                        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
                            // the page as this box draws it (ContentScale.Fit), so the signature sits
                            // where the saved file will put it, not where the box happens to end
                            val pageRatio = (page?.width ?: 1).toFloat() / (page?.height ?: 1).coerceAtLeast(1).toFloat()
                            val boxRatio = maxWidth.value / maxHeight.value.coerceAtLeast(0.001f)
                            val drawnW = if (boxRatio > pageRatio) maxHeight * pageRatio else maxWidth
                            val drawnH = if (boxRatio > pageRatio) maxHeight else maxWidth / pageRatio
                            val left = (maxWidth - drawnW) / 2
                            val top = (maxHeight - drawnH) / 2
                            val sigW = drawnW * sigScale
                            val sigH = sigW / (signature.width.toFloat() / signature.height.coerceAtLeast(1).toFloat())
                            Image(
                                signature.asImageBitmap(),
                                contentDescription = "Your signature: drag it where you want it",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .offset(x = left + drawnW * sigAt.x - sigW / 2, y = top + drawnH * sigAt.y - sigH / 2)
                                    .size(sigW, sigH)
                                    .pointerInput(Unit) {
                                        androidx.compose.foundation.gestures.detectTransformGestures { _, pan, zoom, _ ->
                                            val dx = pan.x.toDp().value / drawnW.value
                                            val dy = pan.y.toDp().value / drawnH.value
                                            sigAt = androidx.compose.ui.geometry.Offset(
                                                (sigAt.x + dx).coerceIn(0.02f, 0.98f),
                                                (sigAt.y + dy).coerceIn(0.02f, 0.98f),
                                            )
                                            sigScale = (sigScale * zoom).coerceIn(0.12f, 0.95f)
                                        }
                                    },
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(19.dp))
            // signing it, a pill under the page
            Row(
                Modifier.fillMaxWidth().height(44.dp).clip(RoundedCornerShape(22.dp)).border(1.dp, Color(0xFF3A3A3A), RoundedCornerShape(22.dp))
                    .clickable { if (!busy) signing = true },
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Canvas(Modifier.size(14.dp, 14.dp)) {
                    drawLine(accent, Offset(size.width * 0.1f, size.height * 0.9f), Offset(size.width * 0.9f, size.height * 0.1f), strokeWidth = 1.6.dp.toPx(), cap = StrokeCap.Round)
                }
                Spacer(Modifier.width(9.dp))
                Text(if (signed == null) "Sign this page" else "Signed", color = ink, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            }
            Spacer(Modifier.height(14.dp))
            Text("Save as", color = dim, fontSize = 12.sp, maxLines = 1, modifier = Modifier.padding(start = 2.dp))
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                for (choice in ScanFormat.values()) {
                    val on = format == choice
                    Box(
                        Modifier.height(34.dp).clip(RoundedCornerShape(17.dp))
                            .background(if (on) accent else Color.Transparent)
                            .border(1.dp, if (on) accent else Color(0xFF3A3A3A), RoundedCornerShape(17.dp))
                            .clickable { if (!busy) format = choice }
                            .padding(horizontal = 18.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            choice.label,
                            color = if (on) Color(0xFF0A1A2A) else ink,
                            fontSize = 13.sp,
                            fontWeight = if (on) FontWeight.Bold else FontWeight.Normal,
                            maxLines = 1,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                }
                Spacer(Modifier.weight(1f))
                Text("1 page", color = dim, fontSize = 12.sp, maxLines = 1)
            }
            Spacer(Modifier.height(18.dp))
            Box(
                Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(14.dp))
                    .background(if (busy) accent.copy(alpha = 0.6f) else accent)
                    .clickable { save() },
                contentAlignment = Alignment.Center,
            ) {
                Text(if (busy) "Saving..." else "Save", color = Color(0xFF0A1A2A), fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            }
        }
    }
    if (signing) {
        SignatureSheet(
            onCancel = { signing = false },
            onUse = { signature ->
                signed = signature
                signing = false
            },
        )
    }
}

/**
 * The signature drawn with a finger, on a white sheet: kept for the next scan when its switch is on,
 * so that signing a page is a tap after the first time. What comes back is the ink alone, on nothing,
 * as big as the sheet it was drawn on.
 */
@Composable
private fun SignatureSheet(onCancel: () -> Unit, onUse: (Bitmap) -> Unit) {
    val context = LocalContext.current
    val keptFile = remember { File(context.filesDir, "signature.png") }
    val kept = remember { runCatching { if (keptFile.isFile) BitmapFactory.decodeFile(keptFile.path) else null }.getOrNull() }
    var strokes by remember { mutableStateOf<List<List<Offset>>>(emptyList()) }
    var keep by remember { mutableStateOf(true) }
    var box by remember { mutableStateOf(IntSize.Zero) }
    val ink = Color(0xFFEDEDED)
    val dim = Color(0xFFBDBDBD)
    val accent = Color(0xFF3F9BFF)
    val usingKept = strokes.isEmpty() && kept != null
    Dialog(onDismissRequest = onCancel, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(Color(0xCC000000)), contentAlignment = Alignment.Center) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 17.dp).clip(RoundedCornerShape(24.dp)).background(Color(0xFF1C1C1C))
                    .padding(start = 24.dp, end = 24.dp, top = 22.dp, bottom = 20.dp),
            ) {
                Text("Sign here", color = ink, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                Spacer(Modifier.height(6.dp))
                Text("Draw with your finger, then place it on the page.", color = dim, fontSize = 15.sp)
                Spacer(Modifier.height(16.dp))
                Box(
                    Modifier.fillMaxWidth().height(301.dp).clip(RoundedCornerShape(10.dp)).background(Color.White)
                        .onSizeChanged { box = it }
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDragStart = { at -> strokes = strokes + listOf(listOf(at)) },
                                onDrag = { change, _ ->
                                    change.consume()
                                    val last = strokes.lastOrNull() ?: return@detectDragGestures
                                    strokes = strokes.dropLast(1) + listOf(last + change.position)
                                },
                            )
                        },
                ) {
                    if (usingKept && kept != null) {
                        Image(
                            kept.asImageBitmap(),
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize().padding(12.dp),
                        )
                    }
                    Canvas(Modifier.fillMaxSize()) {
                        for (stroke in strokes) {
                            if (stroke.isEmpty()) continue
                            if (stroke.size == 1) {
                                drawCircle(Color.Black, radius = 1.8.dp.toPx(), center = stroke[0])
                                continue
                            }
                            val path = Path()
                            path.moveTo(stroke[0].x, stroke[0].y)
                            for (i in 1 until stroke.size) path.lineTo(stroke[i].x, stroke[i].y)
                            drawPath(path, Color.Black, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Keep this signature for next time", color = ink, fontSize = 15.sp, maxLines = 1, modifier = Modifier.weight(1f))
                    // the switch, drawn here: its track turns blue when it is on
                    Box(
                        Modifier.size(48.dp, 28.dp).clip(RoundedCornerShape(14.dp))
                            .background(if (keep) accent else Color(0xFF3A3A3A)).clickable { keep = !keep },
                        contentAlignment = if (keep) Alignment.CenterEnd else Alignment.CenterStart,
                    ) {
                        Box(Modifier.padding(3.dp).size(22.dp).clip(RoundedCornerShape(11.dp)).background(Color.White))
                    }
                }
                Spacer(Modifier.height(18.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Cancel",
                        color = dim,
                        fontSize = 15.sp,
                        maxLines = 1,
                        modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { onCancel() }.padding(horizontal = 12.dp, vertical = 10.dp),
                    )
                    Spacer(Modifier.weight(1f))
                    val ready = strokes.isNotEmpty() || kept != null
                    Box(
                        Modifier.width(135.dp).height(44.dp).clip(RoundedCornerShape(22.dp))
                            .background(if (ready) accent else accent.copy(alpha = 0.35f))
                            .clickable {
                                if (!ready) return@clickable
                                val made = if (strokes.isEmpty()) kept else drawnSignature(strokes, box.width, box.height)
                                if (made == null) return@clickable
                                if (keep) runCatching {
                                    FileOutputStream(keptFile).use { made.compress(Bitmap.CompressFormat.PNG, 100, it) }
                                }
                                onUse(made)
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("Use it", color = Color(0xFF0A1A2A), fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            }
        }
    }
}

/** [strokes], drawn at the size they were drawn at: black ink on nothing. */
private fun drawnSignature(strokes: List<List<Offset>>, width: Int, height: Int): Bitmap? {
    if (width <= 0 || height <= 0) return null
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.BLACK
        style = Paint.Style.STROKE
        strokeWidth = maxOf(2f, height * 0.012f)
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    val dot = Paint(paint).apply { style = Paint.Style.FILL }
    for (stroke in strokes) {
        if (stroke.isEmpty()) continue
        if (stroke.size == 1) {
            canvas.drawCircle(stroke[0].x, stroke[0].y, paint.strokeWidth / 2f, dot)
            continue
        }
        val path = android.graphics.Path()
        path.moveTo(stroke[0].x, stroke[0].y)
        for (i in 1 until stroke.size) path.lineTo(stroke[i].x, stroke[i].y)
        canvas.drawPath(path, paint)
    }
    return bitmap
}

/** [signature] put on [page] where the sheet showed it: its middle at [at] (a share of the page) and
 * [wide] of the page across. */
private fun withSignature(page: Bitmap, signature: Bitmap, at: androidx.compose.ui.geometry.Offset, wide: Float): Bitmap {
    val out = runCatching { page.copy(Bitmap.Config.ARGB_8888, true) }.getOrNull() ?: return page
    val w = (out.width * wide).coerceAtLeast(1f)
    val h = (w / (signature.width.toFloat() / signature.height.coerceAtLeast(1))).coerceAtLeast(1f)
    val cx = out.width * at.x
    val cy = out.height * at.y
    android.graphics.Canvas(out).drawBitmap(
        signature, null,
        android.graphics.RectF(cx - w / 2f, cy - h / 2f, cx + w / 2f, cy + h / 2f),
        Paint(Paint.FILTER_BITMAP_FLAG),
    )
    return out
}

/**
 * [page] (signed if [signature] is not null) written as [format] into [dest], and the page itself as
 * a JPEG into [goingIn] for the artwork to take. The file saved and the page that goes in; null when
 * it could not be written.
 */
private fun writeScan(page: Bitmap, signature: Bitmap?, at: androidx.compose.ui.geometry.Offset, wide: Float, format: ScanFormat, dest: File, goingIn: File): Pair<File, File>? = runCatching {
    val sheet = if (signature == null) page else withSignature(page, signature, at, wide)
    FileOutputStream(goingIn).use { sheet.compress(Bitmap.CompressFormat.JPEG, 92, it) }
    when (format) {
        ScanFormat.JPG -> goingIn.copyTo(dest, overwrite = true)
        ScanFormat.PNG -> FileOutputStream(dest).use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
        ScanFormat.PDF -> writePdf(sheet, dest)
    }
    if (sheet !== page) sheet.recycle()
    dest to goingIn
}.getOrNull()

/** [page] on a page of a PDF, as long as A4's long side, at [dest]. */
private fun writePdf(page: Bitmap, dest: File) {
    val scale = 842f / maxOf(page.width, page.height).coerceAtLeast(1)
    val w = (page.width * scale).toInt().coerceAtLeast(1)
    val h = (page.height * scale).toInt().coerceAtLeast(1)
    val document = PdfDocument()
    val info = PdfDocument.PageInfo.Builder(w, h, 1).create()
    val sheet = document.startPage(info)
    sheet.canvas.drawBitmap(page, null, Rect(0, 0, w, h), Paint(Paint.FILTER_BITMAP_FLAG))
    document.finishPage(sheet)
    FileOutputStream(dest).use { document.writeTo(it) }
    document.close()
}
