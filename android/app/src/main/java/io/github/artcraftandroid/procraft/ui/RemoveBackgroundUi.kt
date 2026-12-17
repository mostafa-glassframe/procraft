package io.github.artcraftandroid.procraft.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.artcraftandroid.procraft.canvas.CanvasViewModel

/**
 * The subject a photo gave, on nothing, before it is kept: the cut on the dark, the edge it was cut
 * with, and the two ways on. It runs on the phone and nothing leaves it, which the sheet says.
 */
@Composable
fun RemoveBackgroundSheet(vm: CanvasViewModel) {
    val shown = vm.subjectPreview ?: return
    Dialog(onDismissRequest = { vm.dismissSubject() }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(Color(0xFF101010)).padding(horizontal = 16.dp, vertical = 24.dp)) {
            Row(Modifier.fillMaxWidth().height(56.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(start = 4.dp)) {
                    Text(
                        "Remove background", color = Pc.PanelTitle, fontSize = 17.sp, fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                    // what state he is in, in words: the cutout is done and can be added, or it is not
                    Text("Cutout ready", color = Pc.Accent, fontSize = 12.sp, maxLines = 1)
                }
                Text(
                    "Cancel", color = Pc.Accent, fontSize = 15.sp, maxLines = 1,
                    modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { vm.dismissSubject() }.padding(horizontal = 6.dp, vertical = 8.dp),
                )
            }
            Spacer(Modifier.height(8.dp))
            Box(
                // the picture is the way on, not a picture to look at: a tap anywhere on it adds the
                // cutout as a layer, which is what he tried first and what a sheet that shows a result
                // should do
                Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0xFF1B1B1B)).padding(10.dp)
                    .clickable { vm.addSubjectLayer() },
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    shown.cut.asImageBitmap(), contentDescription = "The subject, the rest see-through",
                    contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize(),
                )
            }
            Spacer(Modifier.height(14.dp))
            Text("The subject stays, the rest is see-through. Tap the picture to add it as a layer.", color = Pc.PanelInkDim, fontSize = 13.sp)
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Edge", color = Pc.PanelTitle, fontSize = 15.sp, modifier = Modifier.weight(1f))
                for (soft in listOf(false, true)) {
                    val on = shown.soft == soft
                    Text(
                        if (soft) "Soft" else "Hard",
                        color = if (on) Color.White else Pc.PanelTitle,
                        fontSize = 14.sp,
                        fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                        modifier = Modifier.padding(start = 8.dp).clip(RoundedCornerShape(16.dp))
                            .background(if (on) Pc.Accent else Pc.SetCell)
                            .clickable { vm.setSubjectEdge(soft) }
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Text("Hard is a clean cut. Soft follows the photo's own edge and can halo.", color = Pc.PanelInkDim, fontSize = 12.sp)
            Spacer(Modifier.height(4.dp))
            Text("Hair comes out as a clean cut, not as strands.", color = Pc.PanelInkDim, fontSize = 12.sp)
            Spacer(Modifier.height(6.dp))
            Text("Runs on the phone. Nothing is uploaded.", color = Pc.PanelInkDim, fontSize = 12.sp)
            Spacer(Modifier.height(16.dp))
            Box(
                Modifier.fillMaxWidth().height(46.dp).clip(RoundedCornerShape(23.dp)).background(Pc.Accent).clickable { vm.addSubjectLayer() },
                contentAlignment = Alignment.Center,
            ) {
                Text("Add as layer", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
