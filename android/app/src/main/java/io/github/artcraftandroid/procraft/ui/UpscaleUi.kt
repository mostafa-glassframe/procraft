package io.github.artcraftandroid.procraft.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.artcraftandroid.procraft.canvas.CanvasViewModel

/**
 * A photo made bigger, before it is kept: the size it will be, the choice of 2x or 3x, and the
 * picture itself, held down to see what it was. A resample and a little sharpening, and it says so.
 */
@Composable
fun UpscaleSheet(vm: CanvasViewModel) {
    val shown = vm.upscalePreview ?: return
    var holding by remember(shown) { mutableStateOf(false) }
    Dialog(onDismissRequest = { vm.dismissUpscale() }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(Color(0xFF101010)).padding(horizontal = 16.dp, vertical = 24.dp)) {
            Row(Modifier.fillMaxWidth().height(56.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Upscale", color = Pc.PanelTitle, fontSize = 17.sp, fontWeight = FontWeight.Bold,
                    maxLines = 1, modifier = Modifier.weight(1f).padding(start = 4.dp),
                )
                for (scale in listOf(2, 3)) {
                    val on = shown.scale == scale
                    Text(
                        "${scale}x", color = if (on) Color.White else Pc.PanelTitle, fontSize = 14.sp,
                        fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                        modifier = Modifier.padding(start = 8.dp).clip(RoundedCornerShape(16.dp))
                            .background(if (on) Pc.Accent else Pc.SetCell)
                            .clickable { vm.setUpscaleScale(scale) }
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                    )
                }
                Text(
                    "Cancel", color = Pc.Accent, fontSize = 15.sp, maxLines = 1,
                    modifier = Modifier.padding(start = 12.dp).clip(RoundedCornerShape(10.dp))
                        .clickable { vm.dismissUpscale() }.padding(horizontal = 4.dp, vertical = 8.dp),
                )
            }
            Spacer(Modifier.height(8.dp))
            Box(
                Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0xFF1B1B1B)).padding(10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    (if (holding) shown.photo else shown.scaled).asImageBitmap(),
                    contentDescription = if (holding) "The photo as it was" else "The photo, bigger",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize().pointerInput(shown) {
                        detectTapGestures(onPress = {
                            holding = true
                            tryAwaitRelease()
                            holding = false
                        })
                    },
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                "${shown.photo.width} x ${shown.photo.height}  ->  ${shown.scaled.width} x ${shown.scaled.height}",
                color = Pc.PanelTitle, fontSize = 14.sp,
            )
            Spacer(Modifier.height(8.dp))
            Text(if (holding) "That is the photo as it was." else "Hold the picture to see it before and after.", color = Pc.PanelInkDim, fontSize = 13.sp)
            Spacer(Modifier.height(10.dp))
            Text("A better resample, with a little sharpening.", color = Pc.PanelTitle, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            Text("Bigger and crisper. No detail is invented: a soft edge stays soft.", color = Pc.PanelInkDim, fontSize = 13.sp)
            Spacer(Modifier.height(4.dp))
            Text("Runs on the phone. Nothing is uploaded.", color = Pc.PanelInkDim, fontSize = 13.sp)
            Spacer(Modifier.height(16.dp))
            Box(
                Modifier.fillMaxWidth().height(46.dp).clip(RoundedCornerShape(23.dp)).background(Pc.Accent).clickable { vm.addUpscaledLayer() },
                contentAlignment = Alignment.Center,
            ) {
                Text("Add as layer", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
