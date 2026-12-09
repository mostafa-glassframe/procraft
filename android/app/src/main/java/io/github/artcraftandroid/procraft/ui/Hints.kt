package io.github.artcraftandroid.procraft.ui

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * The hints: one short line each, shown once and remembered by its id, so a thing is said the first
 * time and never again. The words live here, in [lines], and nowhere else: edit them here.
 */
internal object Hints {
    /**
     * Each hint: the id it is remembered by, and its one line. Edit the words freely; the ids are
     * what the app remembers, so changing an id shows that hint again.
     */
    val lines: List<Pair<String, String>> = listOf(
        "fullview" to "Long-press the arrow for full view. Swipe down from the top to bring the bars back.",
        "layerlock" to "Long-press a layer to lock it, so the eraser cannot eat the template lines.",
        "savefile" to "Long-press a saved file to select it and get save and share.",
        "toolhelp" to "Long-press any tool to hear what it does.",
    )

    /** The app's own preferences file the shown flags are kept in: one flag each, across launches. */
    private const val STORE = "hints"

    fun seen(context: Context, id: String): Boolean =
        context.getSharedPreferences(STORE, Context.MODE_PRIVATE).getBoolean(id, false)

    fun remember(context: Context, id: String) {
        context.getSharedPreferences(STORE, Context.MODE_PRIVATE).edit().putBoolean(id, true).apply()
    }

    /** The first hint not shown yet, if one is left. */
    fun next(context: Context): Pair<String, String>? = lines.firstOrNull { !seen(context, it.first) }
}

/**
 * The one hint still to be shown, as a small note over the canvas. It takes no touch but its own
 * dismiss, and a dismiss remembers it for good and moves on to the next one.
 */
@Composable
internal fun HintNote(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var showing by remember { mutableStateOf(Hints.next(context)) }
    val hint = showing ?: return
    Row(
        modifier
            .widthIn(max = 430.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xE6242428))
            .padding(start = 14.dp, end = 6.dp, top = 9.dp, bottom = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            hint.second,
            color = Color(0xFFF3F3F3),
            fontSize = 13.sp,
            lineHeight = 17.sp,
            modifier = Modifier.weight(1f, fill = false),
        )
        Box(
            Modifier.clip(RoundedCornerShape(10.dp)).clickable {
                Hints.remember(context, hint.first)
                showing = Hints.next(context)
            }.padding(horizontal = 9.dp, vertical = 5.dp),
        ) {
            Text("Got it", color = Color(0xFF9ECBFF), fontSize = 13.sp, fontWeight = FontWeight.Medium)
        }
    }
}
