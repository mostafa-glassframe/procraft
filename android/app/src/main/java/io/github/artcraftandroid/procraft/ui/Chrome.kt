package io.github.artcraftandroid.procraft.ui

import androidx.compose.foundation.background
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.foundation.layout.wrapContentHeight
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.artcraftandroid.procraft.canvas.CanvasViewModel
import io.github.artcraftandroid.procraft.canvas.Panel
import io.github.artcraftandroid.procraft.core.LayerInfo
import io.github.artcraftandroid.procraft.core.ShadowStep
import io.github.artcraftandroid.procraft.core.SideSliderTap
import io.github.artcraftandroid.procraft.core.ToolKind
import io.github.artcraftandroid.procraft.core.sideSliderDragShare
import io.github.artcraftandroid.procraft.core.sideSliderShownPercent
import io.github.artcraftandroid.procraft.core.sideSliderDrags
import io.github.artcraftandroid.procraft.core.sideSliderLand
import io.github.artcraftandroid.procraft.core.sideSliderLift
import io.github.artcraftandroid.procraft.core.sideThumbShadow

private val SliderLeft = 5.dp
private val SizeTrackTop = 6.dp
private val OpacityTrackTop = 248.dp

/**
 * Whether window point [p] is over the top bar (down to [barBottom], window pixels) or the side bar
 * ([sideBar], where it is shown), with the bars shown ([hidden] not).
 */
internal fun overBars(p: Offset, barBottom: Float, sideBar: androidx.compose.ui.geometry.Rect?, hidden: Boolean): Boolean =
    !hidden && (p.y <= barBottom || sideBar?.contains(p) == true)

/**
 * Whether window point [p] is over the bars (see [overBars]) or one of [covers], the panels open over
 * the canvas (window pixels), however the bars show: the canvas under them isn't where the pen hovers.
 */
internal fun overInterface(
    p: Offset,
    barBottom: Float,
    sideBar: androidx.compose.ui.geometry.Rect?,
    hidden: Boolean,
    covers: Collection<androidx.compose.ui.geometry.Rect>,
): Boolean = overBars(p, barBottom, sideBar, hidden) || covers.any { it.contains(p) }

/** A tap target without a ripple: the bars show their state through colour alone. */
private fun Modifier.tap(enabled: Boolean = true, onClick: () -> Unit): Modifier = composed {
    clickable(remember { MutableInteractionSource() }, indication = null, enabled = enabled, onClick = onClick)
}

/**
 * A press let go soon does [action] once, as it is let go; held, it does it again every twentieth
 * of a second until let go (the shared core times it: [buttonRepeats], [buttonTapped]).
 */
private fun Modifier.repeating(enabled: Boolean, action: () -> Unit): Modifier = composed {
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val act by rememberUpdatedState(action)
    pointerInput(enabled) {
        if (!enabled) return@pointerInput
        awaitEachGesture {
            awaitFirstDown().consume()
            val start = System.nanoTime()
            val held = { (System.nanoTime() - start) / 1e9 }
            var done = 0u
            val repeating = scope.launch {
                while (true) {
                    val due = io.github.artcraftandroid.procraft.core.buttonRepeats(held())
                    while (done < due) {
                        act()
                        done++
                    }
                    delay(REPEAT_LOOK_MS)
                }
            }
            val up = waitForUpOrCancellation()
            repeating.cancel()
            if (up != null && io.github.artcraftandroid.procraft.core.buttonTapped(held())) {
                up.consume()
                act()
            }
        }
    }
}

/** How often a held button looks whether its next repeat is due, ms (a frame). */
private const val REPEAT_LOOK_MS = 16L

/**
 * The bar across the top of the canvas: the artwork's actions on the left, the painting tools on the
 * right, the arrow in the middle; its buttons [drop] lower, below a cutout over them (a camera's: see
 * [Cutouts]), its glass up over it.
 *
 * The row keeps only the six buttons that fit at a finger's size ([BarLeftKeys], [BarRightKeys]); the
 * rest of the bar's buttons live in the arrow's pane ([BarPaneKeys]), which is a wrapping grid of 48dp
 * targets under the bar. Ten buttons at 48dp along one row need about 570dp of window, which no phone
 * has, so this is where they go rather than being drawn too small to hit.
 */
@Composable
fun TopBar(vm: CanvasViewModel, modifier: Modifier = Modifier, drop: Dp = 0.dp) {
    // (a press on the bar between its buttons is the bar's: never a dot on the canvas, nor a colour picked)
    val more = BarMore.open.value
    BoxWithConstraints(modifier.fillMaxWidth().keepsItsTouches().padding(top = drop)) {
        // (held in a local: inside the bar's own box below, the constraints' maxWidth has no receiver)
        val barW = maxWidth
        val fit = Pc.barFit(barW)
        // the row's own buttons: 48dp each where the window has the room, and less only where it has not
        val room = barW - Pc.BarFloat * 2 - fit.margin * 2
        // (nine in the row: the four actions, the +, the arrow, and the two tools with the colour. The
        // arrow is one of them, its tile the row's own, so the row reads as one set of buttons; the
        // arrow's pane keeps only what will not fit in a row at all)
        val rowButton = ((room - fit.gap * 8) / 9).coerceAtMost(Pc.BarTouchHeight)
        // the bar's own box: its height is the row's, plus the arrow's pane while that is open (measured
        // here, inside the constraints, so the pane's rows are known)
        Box(Modifier.fillMaxWidth().height(Pc.BarHeight + if (more) barPaneHeight(barW) + 6.dp else 0.dp)) {
        // the bar's glass: a rounded pane floating clear of the window's edges, the canvas showing
        // through it, its edge lit and a shadow under it
        val shape = RoundedCornerShape(Pc.BarCornerRadius)
        Box(
            Modifier.align(Alignment.TopCenter).fillMaxWidth().height(Pc.BarHeight)
                .padding(horizontal = Pc.BarFloat, vertical = Pc.BarFloatY)
                .shadow(12.dp, shape, ambientColor = Pc.BarGlassShadow, spotColor = Pc.BarGlassShadow)
                .clip(shape)
                .background(Brush.verticalGradient(listOf(Pc.BarGlassLight, Pc.BarGlassTop, Pc.BarGlassBottom)))
                .border(1.dp, Pc.BarGlassEdge, shape),
        ) {
            Box(
                Modifier.align(Alignment.TopCenter).padding(top = 3.dp)
                    .size(34.dp, 3.dp).clip(CircleShape)
                    .background(Pc.BarGlassEdge.copy(alpha = 0.7f)),
            )
        }
        // the arrow's pane comes out first, so the bar's own row and its arrow stay over it: the
        // arrow is always the way to close it again
        if (more) {
            val pane = RoundedCornerShape(Pc.BarCornerRadius)
            Column(
                Modifier.align(Alignment.TopCenter).padding(top = Pc.BarHeight - Pc.BarFloatY + 4.dp)
                    .shadow(12.dp, pane, ambientColor = Pc.BarGlassShadow, spotColor = Pc.BarGlassShadow)
                    .clip(pane)
                    .background(Brush.verticalGradient(listOf(Pc.BarGlassLight, Pc.BarGlassTop, Pc.BarGlassBottom)))
                    .border(1.dp, Pc.BarGlassEdge, pane)
                    .keepsItsTouches(),
            ) {
                BarPane(vm, barW)
            }
        }
        // the bar's row sits in the glass, not in the taller box the arrow's pane makes: it keeps its
        // place when the pane opens, and so does the arrow. The arrow and the divide are children of
        // this row rather than drawn over it, so nothing here can cover a button: an offset moves what
        // is drawn and takes no room, which is how the arrow came to sit on top of the brush.
        Row(
            Modifier.align(Alignment.TopCenter).fillMaxWidth().height(Pc.BarHeight)
                .padding(horizontal = Pc.BarFloat + fit.margin),
            // one gap between every pair, the halves and the middle alike: no SpaceBetween, which
            // would leave whatever the buttons did not take piled up at the two seams
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(fit.gap),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BarHalf(vm, left = true, width = rowButton)
            }
            // the slot: it takes whatever the two halves leave, so the row fills the window it is in.
            // What is in it - the divide and the arrow - stays on the bar's own centre, as the sheet
            // has it.
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(fit.gap / 2f),
            ) {
                BarButton("Insert", vm, rowButton)
                Box(Modifier.size(1.dp, 20.dp).background(Pc.BarGlassEdge))
                // the small arrow in the middle: the bar's other buttons come out under it, and go again.
                // Its target, its tile and its glyph are the row's own - the same width, the same 36dp
                // tile in the same 10dp corner, on the same 48dp target - so it stands level with the
                // buttons either side of it instead of sitting in a smaller disc of its own
                Box(
                    Modifier.buttonSize(rowButton, upright = false).tapOrHold(
                        onClick = {
                            // and the + menu goes before this pane comes
                            val opening = !more
                            if (opening) InsertAsk.open.value = false
                            BarMore.open.value = opening
                        },
                        // held: the bars away, in one gesture rather than two
                        onHold = {
                            BarMore.open.value = false
                            vm.toggleBars()
                        },
                    ),
                    contentAlignment = Alignment.Center,
                ) {
                    val k = Pc.barGlyphScale(rowButton)
                    BarTile(lit = if (more) 1f else 0f, k = k, width = rowButton) {
                        Icon(
                            MaterialSymbols.ExpandMore,
                            contentDescription = if (more) "Hide the other tools" else "Show the other tools",
                            tint = Pc.BarTileGlyph,
                            modifier = Modifier.requiredSize(20.dp * k).graphicsLayer { rotationZ = if (more) 180f else 0f },
                        )
                    }
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(fit.gap),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BarHalf(vm, left = false, width = rowButton)
            }
        }
        }
    }
}

/** The row's left half: the way out to the gallery, undo and redo, and the text tool. */
internal val BarLeftKeys = listOf("Gallery", "Undo", "Redo", "Text")

/** The row's right half: the two tools he uses most, and the colour. */
internal val BarRightKeys = listOf("Paint", "Erase", "Colour")

/**
 * The arrow's pane, in the order it shows them: the tools and panels that will not fit in the row
 * (smudge, the layers, then the panels and the two tools' modes). Ten 48dp targets, wrapped into as
 * many rows as the window needs.
 */
internal val BarPaneKeys = listOf(
    "Smudge", "Layers",
    "FullView", "Brushes", "Actions", "Adjustments",
    "Selection", "Transform", "Fill", "Eyedropper",
)

/** How many of the pane's buttons fit across a bar [width] wide, at 48dp each. */
private fun barPaneColumns(width: Dp): Int {
    val room = width - Pc.BarFloat * 2 - TopBarHalfEnd * 2
    return (room / (Pc.BarTouchHeight + BarPaneGap)).toInt().coerceAtLeast(1)
}

/** The gap between the pane's buttons, across and down. */
private val BarPaneGap = 6.dp

/** How tall the arrow's pane stands on a bar [width] wide: its rows of 48dp targets and the gaps between. */
internal fun barPaneHeight(width: Dp): Dp {
    val cols = barPaneColumns(width)
    val rows = (BarPaneKeys.size + cols - 1) / cols
    return Pc.BarTouchHeight * rows + BarPaneGap * (rows - 1) + TopBarHalfEnd * 2
}

/** Half of the bar's row: the three actions on the left, the two tools and the colour on the right. */
@Composable
private fun BarHalf(vm: CanvasViewModel, left: Boolean, width: Dp, upright: Boolean = false) {
    (if (left) BarLeftKeys else BarRightKeys).forEach { BarButton(it, vm, width, upright) }
}

/** The arrow's pane: the bar's other buttons in rows, each a 48dp target. */
@Composable
private fun BarPane(vm: CanvasViewModel, width: Dp) {
    Column(
        Modifier.padding(horizontal = TopBarHalfEnd, vertical = TopBarHalfEnd),
        verticalArrangement = Arrangement.spacedBy(BarPaneGap),
    ) {
        BarPaneKeys.chunked(barPaneColumns(width)).forEach { row ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(BarPaneGap),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                row.forEach { BarButton(it, vm, Pc.BarTouchHeight) }
            }
        }
    }
}

/**
 * One of the bar's buttons, by name: drawn at [width] either on the row or in the arrow's pane, turned
 * to stand in a column while [upright] (a bar Edit layout moved to a side).
 */
@Composable
private fun BarButton(key: String, vm: CanvasViewModel, width: Dp, upright: Boolean = false) {
    // the layers and colour panels take the highlight from the current tool while open
    val panelOpen = vm.panel == Panel.LAYERS || vm.panel == Panel.COLOR || vm.transforming || vm.selecting || vm.adjustment != null
    when (key) {
        // the way back to the gallery: a picture rather than the word it used to be
        "Gallery" -> ActionButton(
            MaterialSymbols.Photo,
            "Gallery",
            width,
            upright = upright,
            house = true,
            onHold = { ToolHelp.showing.value = "Gallery" to toolWhat("Gallery") },
        ) { vm.closeArtwork() }
        // undo and redo in the bar where they are seen, dimmed while there is nothing to undo or redo
        "Undo" -> ActionButton(
            MaterialSymbols.Undo,
            "Undo",
            width,
            upright = upright,
            enabled = vm.canUndo,
            onHold = { ToolHelp.showing.value = "Undo" to toolWhat("Undo") },
        ) { vm.undo() }
        "Redo" -> ActionButton(
            MaterialSymbols.Redo,
            "Redo",
            width,
            upright = upright,
            enabled = vm.canRedo,
            onHold = { ToolHelp.showing.value = "Redo" to toolWhat("Redo") },
        ) { vm.redo() }
        // text: the tool he reaches for all the time, a plain T on the tile
        "Text" -> ActionButton(
            PcIcons.TextOutline,
            "Text",
            width,
            upright = upright,
            glyphText = "T",
            onHold = { ToolHelp.showing.value = "Text" to toolWhat("Text") },
        ) { vm.addText() }
        // the +: it brings something in from the bar itself, not from inside the Actions panel
        "Insert" -> ActionButton(
            MaterialSymbols.Add,
            "Insert",
            width,
            upright = upright,
            selected = InsertAsk.open.value,
            onHold = { ToolHelp.showing.value = "Insert" to toolWhat("Insert") },
            // the + says where it is, so its menu can hang under it
            modifier = Modifier.onGloballyPositioned { at ->
                val centre = at.positionInRoot().x + at.size.width / 2f
                val was = InsertAsk.centre.value
                if (was == null || kotlin.math.abs(was - centre) > 0.5f) InsertAsk.centre.value = centre
            },
        ) {
            // the bar's popups are one at a time: the arrow's pane goes before this one comes
            val opening = !InsertAsk.open.value
            if (opening) BarMore.open.value = false
            InsertAsk.open.value = opening
        }
        // the tools
        "Paint" -> ToolButton(
            if (vm.adjustPencil) PcIcons.BrushPaintedOn else MaterialSymbols.Brush,
            "Paint",
            width,
            selected = vm.adjustPencil || (!panelOpen && vm.tool == ToolKind.PAINT),
            onHold = { ToolHelp.showing.value = "Paint" to toolWhat("Paint") },
            upright = upright,
            // the brush shows the colour it paints with, not a fixed blue
            tint = CanvasSpace.color(vm.colorRgb()),
        ) {
            vm.toolPressed(ToolKind.PAINT)
        }
        "Smudge" -> ToolButton(MaterialSymbols.Gesture, "Smudge", width, selected = !panelOpen && vm.tool == ToolKind.SMUDGE, onHold = { ToolHelp.showing.value = "Smudge" to toolWhat("Smudge") }, upright = upright) {
            vm.toolPressed(ToolKind.SMUDGE)
        }
        "Erase" -> ToolButton(MaterialSymbols.InkEraser, "Erase", width, selected = !panelOpen && vm.tool == ToolKind.ERASE, onHold = { ToolHelp.showing.value = "Erase" to toolWhat("Erase") }, upright = upright) {
            vm.toolPressed(ToolKind.ERASE)
        }
        "Layers" -> ToolButton(MaterialSymbols.Layers, "Layers", width, selected = vm.panel == Panel.LAYERS, onHold = { ToolHelp.showing.value = "Layers" to toolWhat("Layers") }, upright = upright) { barPanelsClose(); vm.toggle(Panel.LAYERS) }
        "Colour" -> ColorButton(vm, width, upright)
        // the panels and the modes the arrow's pane holds
        "FullView" -> ActionButton(
            PcIcons.FullScreen,
            "Full view",
            width,
            selected = vm.barsHidden,
            upright = upright,
            onHold = { ToolHelp.showing.value = "Full view" to toolWhat("Full view") },
        ) { vm.toggleBars() }
        "Brushes" -> ActionButton(
            MaterialSymbols.Brush,
            "Brushes",
            width,
            selected = vm.panel == Panel.BRUSHES,
            upright = upright,
            onHold = { ToolHelp.showing.value = "Brushes" to toolWhat("Brushes") },
        ) { barPanelsClose(); vm.toggle(Panel.BRUSHES) }
        "Actions" -> ActionButton(
            MaterialSymbols.Apps,
            "Actions",
            width,
            selected = vm.panel == Panel.ACTIONS,
            upright = upright,
            onHold = { ToolHelp.showing.value = "Actions" to toolWhat("Actions") },
        ) { barPanelsClose(); vm.toggle(Panel.ACTIONS) }
        "Adjustments" -> ActionButton(
            MaterialSymbols.Tune,
            "Adjustments",
            width,
            selected = vm.panel == Panel.ADJUSTMENTS || vm.adjustment != null || vm.opacityLayer != null || vm.recoloring,
            upright = upright,
            onHold = { ToolHelp.showing.value = "Adjustments" to toolWhat("Adjustments") },
        ) { barPanelsClose(); vm.adjustmentsPressed() }
        "Selection" -> ActionButton(
            MaterialSymbols.SelectAll,
            "Selection",
            width,
            selected = vm.selecting || vm.hasSelection,
            upright = upright,
            onHold = { ToolHelp.showing.value = "Selection" to toolWhat("Selection") },
        ) { vm.toggleSelecting() }
        "Transform" -> ActionButton(
            MaterialSymbols.OpenWith,
            "Transform",
            width,
            selected = vm.transforming,
            upright = upright,
            onHold = { ToolHelp.showing.value = "Transform" to toolWhat("Transform") },
        ) { vm.toggleTransform() }
        "Fill" -> ActionButton(
            PcIcons.ColorFill,
            "Fill",
            width,
            selected = vm.dropBand == CanvasViewModel.DropBand.FILLING,
            upright = upright,
            onHold = { ToolHelp.showing.value = "Fill" to toolWhat("Fill") },
        ) { vm.fillPressed() }
        "Eyedropper" -> ActionButton(
            PcIcons.GestureEyedropper,
            "Eyedropper",
            width,
            selected = vm.pickNext,
            upright = upright,
            onHold = { ToolHelp.showing.value = "Eyedropper" to toolWhat("Eyedropper") },
        ) { vm.pickNext = !vm.pickNext }
    }
}

/**
 * The bar's popups are one at a time: a panel opening closes the + menu and the arrow's pane, so two
 * of them can never stand over the canvas together.
 */
internal fun barPanelsClose() {
    InsertAsk.open.value = false
    BarMore.open.value = false
}

/** How much narrower a bar button's tile is drawn than the button, so two side by side never touch. */
private val BarTileGap = 4.dp

/** The tab on the side bar's edge: how far out of the bar it stands, how tall it is, and how round its outer corners. */
private val SideTabOut = 24.dp
private val SideTabTall = 48.dp
private val SideTabCorner = 10.dp

/** The room at either end of half of the top bar moved by Edit layout, past its first and last buttons. */
val TopBarHalfEnd = 10.dp

/** How long half of the top bar is ([left], else the right), laid in a row on a bar [barWidth] wide: its buttons, gaps and ends. */
fun topBarHalfLength(left: Boolean, barWidth: Dp): Dp {
    val fit = Pc.barFit(barWidth)
    return if (left) {
        TopBarHalfEnd * 2 + (fit.button + fit.actionGap) * 3
    } else {
        TopBarHalfEnd * 2 + fit.button * 3 + fit.toolGap * 2
    }
}

/** How long a moved bar's corners take to turn square or round as it comes to an edge or leaves it. */
private const val BarCornerMillis = 150

/**
 * A bar's corners as Edit layout leaves it: [radius] round all round, but square on each side of it against the
 * window's edges ([sides], the bar's own way up), each easing over as the bar is dragged so none snaps. Top-left,
 * top-right, bottom-right, bottom-left.
 */
@Composable
internal fun barCorners(sides: io.github.artcraftandroid.procraft.core.BarSides, radius: Dp): List<Dp> {
    val square = listOf(sides.left || sides.top, sides.top || sides.right, sides.right || sides.bottom, sides.bottom || sides.left)
    return square.map {
        androidx.compose.animation.core.animateDpAsState(
            if (it) 0.dp else radius,
            androidx.compose.animation.core.tween(BarCornerMillis),
            label = "bar corner",
        ).value
    }
}

/**
 * [sides] of a bar as the window has them, as the bar's own: for one drawn lying down by turning it a quarter back
 * about its top-left (its own left lies at the window's bottom, its top at the left, and so on round).
 */
internal fun turnedSides(sides: io.github.artcraftandroid.procraft.core.BarSides): io.github.artcraftandroid.procraft.core.BarSides =
    io.github.artcraftandroid.procraft.core.BarSides(left = sides.bottom, top = sides.left, right = sides.top, bottom = sides.right)

/** [sides] of a bar against the window's edges as its glass reaches past them, [past] out (none: as a free bar's). */
internal fun pastEdges(sides: io.github.artcraftandroid.procraft.core.BarSides?, past: Dp, glass: BarGlass): BarGlass =
    if (sides == null) {
        glass
    } else {
        glass.copy(
            pastLeft = if (sides.left) past else 0.dp,
            pastRight = if (sides.right) past else 0.dp,
            pastBottom = if (sides.bottom) past else 0.dp,
            pastTop = if (sides.top) past else 0.dp,
        )
    }

/**
 * Half of the top bar ([left], else the right) where Edit layout moved it: on glass of its own, its buttons in a row,
 * or in a column while [upright] against a side; as long either way ([topBarHalfLength]). Round at its ends, square on
 * the sides of it against the window's edges ([edges]).
 */
@Composable
fun TopBarHalf(vm: CanvasViewModel, left: Boolean, upright: Boolean, barWidth: Dp, modifier: Modifier, edges: io.github.artcraftandroid.procraft.core.BarSides? = null) {
    val fit = Pc.barFit(barWidth)
    val gap = if (left) fit.actionGap else fit.toolGap
    val c = barCorners(edges ?: io.github.artcraftandroid.procraft.core.BarSides(left = false, top = false, right = false, bottom = false), Pc.BarCornerRadius)
    val glass = modifier.clip(RoundedCornerShape(c[0], c[1], c[2], c[3])).background(Pc.Bar).keepsItsTouches()
    if (upright) {
        androidx.compose.foundation.layout.Column(
            glass.size(Pc.BarHeight, topBarHalfLength(left, barWidth)).padding(vertical = TopBarHalfEnd),
            verticalArrangement = Arrangement.spacedBy(gap),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            BarHalf(vm, left = left, width = fit.button, upright = true)
        }
    } else {
        Row(
            glass.size(topBarHalfLength(left, barWidth), Pc.BarHeight).padding(horizontal = TopBarHalfEnd),
            horizontalArrangement = Arrangement.spacedBy(gap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BarHalf(vm, left = left, width = fit.button)
        }
    }
}

/**
 * A bar button's tile: a dark rounded square the glyph sits in, with the accent coming up off its
 * lower edge, so a white glyph reads wherever the bar's glass is. [lit] is the panel-open highlight,
 * 0 to 1; [k] scales it with the bar; it is drawn [BarTileGap] narrower than its [width], so the tiles
 * of two buttons side by side keep a gap at every bar size (as narrow as they get, they used to touch).
 */
@Composable
private fun BarTile(lit: Float, k: Float, width: Dp, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        Modifier.size(minOf(Pc.BarTileSize * k, width - BarTileGap)).clip(shape)
            .background(Pc.BarTile)
            .background(
                Brush.verticalGradient(
                    0.45f to Color.Transparent,
                    1f to Pc.BarTileGlow.copy(alpha = 0.32f + 0.34f * lit),
                ),
            )
            .border(1.dp, if (lit > 0.001f) Pc.BarTileGlow.copy(alpha = 0.5f + 0.45f * lit) else Pc.BarTileEdge, shape),
        contentAlignment = Alignment.Center,
    ) { content() }
}

/** An action button: its glyph on a dark disc, which turns blue while its panel is open. */
@Composable
private fun ActionButton(
    icon: ImageVector,
    label: String,
    width: Dp,
    selected: Boolean = false,
    glyph: Dp = 20.dp,
    // a letter for the glyph, where a word says the tool better than a drawing of it
    glyphText: String? = null,
    // the house glyph, drawn here rather than taken from the icon set (the way back to the gallery)
    house: Boolean = false,
    upright: Boolean = false,
    onHold: (() -> Unit)? = null,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {},
) {
    val lit = animateHighlight(selected && enabled)
    val k = Pc.barGlyphScale(width)
    val touch = when {
        !enabled -> Modifier.tap { }
        onHold != null -> Modifier.tapOrHold(onClick, onHold)
        else -> Modifier.tap(onClick = onClick)
    }
    Box(modifier.buttonSize(width, upright).then(touch), contentAlignment = Alignment.Center) {
        BarTile(lit = lit, k = k, width = width) {
            // the glyph is drawn in a 24 frame, shown [glyph] across; dimmed with nothing to do
            val ink = if (enabled) lerp(Pc.BarTileGlyph, Color.White, lit) else Pc.BarTileGlyph.copy(alpha = 0.34f)
            if (glyphText != null) {
                Text(glyphText, color = ink, fontSize = (glyph * k).value.sp, fontWeight = FontWeight.Bold)
            } else if (house) {
                HomeGlyph("home", ink, glyph * k)
            } else {
                Icon(icon, contentDescription = label.takeIf { enabled }, tint = ink, modifier = Modifier.requiredSize(glyph * k))
            }
        }
    }
}

/** A tap target that also does [onHold] when held instead. */
private fun Modifier.tapOrHold(onClick: () -> Unit, onHold: () -> Unit): Modifier = composed {
    val tap by rememberUpdatedState(onClick)
    val hold by rememberUpdatedState(onHold)
    pointerInput(Unit) { detectTapGestures(onLongPress = { hold() }, onTap = { tap() }) }
}

/** A tool button: tapped, the tool (or its brushes); held ([onHold]), it takes the current brush. */
@Composable
private fun ToolButton(icon: ImageVector, label: String, width: Dp, selected: Boolean, onHold: (() -> Unit)? = null, upright: Boolean = false, tint: androidx.compose.ui.graphics.Color? = null, onClick: () -> Unit) {
    val touch = if (onHold != null) Modifier.tapOrHold(onClick, onHold) else Modifier.tap(onClick = onClick)
    val lit = animateHighlight(selected)
    Box(Modifier.buttonSize(width, upright).then(touch), contentAlignment = Alignment.Center) {
        // a 24 frame shown 20 across in its tile (the brush in the colour it paints with)
        val glyph = lerp(tint ?: Pc.BarTileGlyph, Color.White, lit)
        BarTile(lit = lit, k = Pc.barGlyphScale(width), width = width) {
            Icon(icon, contentDescription = label, tint = glyph, modifier = Modifier.requiredSize(Pc.BarTileGlyphSize * Pc.barGlyphScale(width)))
        }
    }
}

/**
 * The tool a button is explaining now, if one is: its name and what it does, shown in a card under
 * the top bar. A button held sets it; the card clears it, tapped or a few seconds later.
 */
internal object ToolHelp {
    val showing = androidx.compose.runtime.mutableStateOf<Pair<String, String>?>(null)
}

/** Whether the bar's other buttons are out under it: the arrow in its middle opens and closes them. */
internal object BarMore {
    val open = androidx.compose.runtime.mutableStateOf(false)
}

/** What a tool's button says when it is held: what the tool does, in a line or two. */
internal fun toolWhat(label: String): String = when (label) {
    "Actions" -> "Everything else: bring in a photo or a file, add text, crop, guides, export and share."
    "Adjustments" -> "Changes a layer's colours: brightness, hue, saturation and the rest."
    "Selection" -> "Marks part of the canvas, so only that part is painted, moved or adjusted."
    "Transform" -> "Moves, scales, turns and flips a layer or the selection."
    "Paint" -> "Paints with the brush you picked. The Brushes button opens the library."
    "Brushes" -> "The brush library: the brushes you paint with, in sets."
    "Smudge" -> "Drags the colour already on the layer, as a wet finger would."
    "Erase" -> "Takes the layer's colour away, down to nothing."
    "Layers" -> "What the drawing is made of: add, hide, lock and put them in order."
    "Gallery" -> "Back to the gallery, where the drawings are kept. The one open is saved as it is."
    "Undo" -> "Takes back the last thing you did. Dimmed when there is nothing to take back."
    "Redo" -> "Puts back what undo took away. Dimmed when there is nothing to put back."
    "Insert" -> "Brings something in: a photo or a video, a file, or the camera."
    "Full view" -> "Takes the bars away, so the canvas is all there is. A tap on the canvas brings them back."
    "Text" -> "Puts type on the canvas: it lands in the middle and you type into it. It stays a layer you can move."
    "Fill" -> "Fills what you tap with the colour panel's colour. Tap as many places as you like, then the tick ends it."
    "Eyedropper" -> "Takes the colour under your finger off the canvas and makes it the colour you paint with."
    else -> ""
}

/** How long a tool's explanation stays up, milliseconds. */
private const val TOOL_HELP_MILLIS = 5200L

/**
 * A tool explained, in a small card under the top bar: its name over what it does. Tapped, or after
 * [TOOL_HELP_MILLIS], it goes.
 */
@Composable
internal fun ToolHelpCard(name: String, what: String, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    androidx.compose.runtime.LaunchedEffect(name) {
        delay(TOOL_HELP_MILLIS)
        onDismiss()
    }
    Box(
        modifier.padding(horizontal = 14.dp).widthIn(max = 340.dp)
            .clip(RoundedCornerShape(18.dp)).background(SliderPanelFill)
            .border(1.dp, Pc.GlassMenuEdge, RoundedCornerShape(18.dp))
            // a tap on it keeps it out of the canvas's way
            .tap(onClick = onDismiss)
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 13.dp),
    ) {
        Column {
            Text(name, color = SliderPanelInk, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text(
                what,
                color = SliderPanelInk.copy(alpha = 0.72f),
                fontSize = 13.sp,
                lineHeight = 18.sp,
                modifier = Modifier.padding(top = 5.dp),
            )
        }
    }
}

/**
 * A button of the top bar's: [width] along the bar, its height across; turned, in a column while
 * [upright]. Across, its touch area is [Pc.BarTouchHeight] rather than the tile's 32, so it is as
 * tall as a finger wants; along the bar it is the fitted width, which is all the row has to give.
 */
private fun Modifier.buttonSize(width: Dp, upright: Boolean): Modifier =
    if (upright) size(Pc.BarButtonHeight, width) else size(width, Pc.BarTouchHeight)

@Composable
private fun ColorButton(vm: CanvasViewModel, width: Dp, upright: Boolean = false) {
    val rgb = vm.colorRgb()
    // held a moment, the previous colour (and held again, back)
    // dragged out onto the canvas, it fills there (ColorDrop)
    Box(Modifier.buttonSize(width, upright).dropSource(vm, onHold = { vm.previousColor() }) { barPanelsClose(); vm.toggle(Panel.COLOR) }, contentAlignment = Alignment.Center) {
        val dot = Modifier.size(Pc.ColorDot * Pc.barGlyphScale(width)).clip(CircleShape).background(CanvasSpace.color(rgb))
        // the well is ringed always, as the sheet has it: the ring is what holds the colour on black
        // glass and on white, so it never reads as a bare dot stuck on the end of the bar
        Box(dot.border(1.5.dp, Pc.BarGlyph.copy(alpha = 0.8f), CircleShape))
    }
}

/**
 * The side bar's body across, in its own pixels ([width] wide from 0), stretched [stretch] toward the
 * finger: the bar is placed that far out from its edge, so its body reaches back as far on its edge
 * side (left, or right if [right]-handed) to stay against the window's edge. (left, right).
 */
internal fun sideBarBody(width: Float, stretch: Float, right: Boolean): Pair<Float, Float> {
    val s = stretch.coerceAtLeast(0f)
    return if (right) 0f to width + s else (0f - s) to width
}

/**
 * The side bar against the left edge (the right one, [right]-handed): brush size, the modify
 * button, opacity, undo and redo, its tracks [trackHeight] long. On the right everything is
 * mirrored but the glyphs. Stretched [stretch] toward the finger (its modify button dragged out),
 * it is placed that far out by its caller and its glass reaches back as far: its edge side stays
 * against the window's edge (see [sideBarBody]). Moved by Edit layout, it is square only on the sides of it against the
 * window's edges ([edges], its own way up), and round all round away from them. [turn] slides it into its side or lays
 * it down: its glass goes with it (what [modifier] does, as it slides out of sight, the glass follows by [shown]).
 */
@Composable
fun SideBar(
    vm: CanvasViewModel,
    modifier: Modifier = Modifier,
    turn: Modifier = Modifier,
    right: Boolean = false,
    trackHeight: Dp = Pc.SliderHeight,
    shown: Float = 1f,
    // the tab's slide into its side (a tap on its edge's tab), in the same pixels its glass moves by
    slid: Dp = 0.dp,
    stretch: Dp = 0.dp,
    edges: io.github.artcraftandroid.procraft.core.BarSides? = null,
    glassEdges: io.github.artcraftandroid.procraft.core.BarSides? = edges,
) {
    // a control's left edge, mirrored on the right
    fun x(left: Dp, width: Dp) = if (right) Pc.SideBarWidth - left - width else left
    // shorter tracks bring what is under each up with them
    val shorter = Pc.SliderHeight - trackHeight
    val opacityTop = OpacityTrackTop - shorter
    // its glass slides out with it as the interface hides, its screen side's corners off the screen
    val aside = with(androidx.compose.ui.platform.LocalDensity.current) { Pc.SideBarWidth.toPx() } * (1f - shown) * if (right) 1f else -1f
    // slid into its side by its tab, its glass goes with it and fades out: nothing of the bar is left
    // standing where it was (it used to stay, a blurred strip of its frost over the canvas)
    val slidAway = with(androidx.compose.ui.platform.LocalDensity.current) { slid.toPx() } * if (right) 1f else -1f
    val slidShare = if (Pc.SideBarWidth.value > 0f) (slid.value / Pc.SideBarWidth.value).coerceIn(0f, 1f) else 0f
    val glassShown = shown * (1f - slidShare)
    val moved = Offset(aside + slidAway, 0f)
    // its glass goes past the screen's edge (to take that side's corners off the screen), the
    // further for its stretch
    val past = Pc.SideBarCorner + stretch.coerceAtLeast(0.dp)
    // (its frost by the window's sides it touches: lying down, its own are turned)
    val body = pastEdges(glassEdges, past, BarGlass(glassShown, moved, pastLeft = if (right) 0.dp else past, pastRight = if (right) past else 0.dp))
    val corners = edges?.let { barCorners(it, Pc.SideBarCorner) }
    // the tracks' own thin glass, unless a plugin has them frosted as the bar is (which the bar's
    // glass under them is already)
    val track = BarGlass(glassShown, moved, window = true).takeIf { Pc.sliderLook.frosted != true }
    Box(
        // (its glass where it is drawn: laid down, across, not standing where it was laid out)
        turn.then(rememberFrost(Pc.SideBarCorner, body)).then(modifier).size(Pc.SideBarWidth, Pc.SideBarHeight - shorter * 2)
            // a touch on it keeps a slider's panel up
            .onGloballyPositioned { vm.sideBarOnWindow = it.boundsInWindow() }
            .drawBehind {
                // translucent, with windows where the slider tracks are: they show what is behind
                val r = Pc.SideBarCorner.toPx()
                val track = Size(Pc.SliderWidth.toPx(), trackHeight.toPx())
                val trackR = CornerRadius(Pc.SliderCorner.toPx())
                val windows = listOf(SizeTrackTop, opacityTop).map { top ->
                    val o = Offset(x(SliderLeft, Pc.SliderWidth).toPx(), top.toPx())
                    RoundRect(o.x, o.y, o.x + track.width, o.y + track.height, trackR)
                }
                val body = Path().apply {
                    fillType = PathFillType.EvenOdd
                    // square against the screen's edge, reaching back to it however it is stretched
                    val (left, rightSide) = sideBarBody(size.width, stretch.toPx(), right)
                    val (edge, outer) = CornerRadius.Zero to CornerRadius(r)
                    val each = corners?.map { CornerRadius(it.toPx()) }
                    addRoundRect(
                        when {
                            each != null -> RoundRect(left, 0f, rightSide, size.height, each[0], each[1], each[2], each[3])
                            right -> RoundRect(left, 0f, rightSide, size.height, outer, edge, edge, outer)
                            else -> RoundRect(left, 0f, rightSide, size.height, edge, outer, outer, edge)
                        },
                    )
                    windows.forEach { addRoundRect(it) }
                }
                drawPath(body, Pc.SideBar)
                // a darker hairline round each window
                val edge = Pc.SliderEdgeWidth.toPx()
                val ring = Path().apply {
                    fillType = PathFillType.EvenOdd
                    for (w in windows) {
                        addRoundRect(RoundRect(w.left - edge, w.top - edge, w.right + edge, w.bottom + edge, CornerRadius(trackR.x + edge)))
                        addRoundRect(w)
                    }
                }
                drawPath(ring, Pc.SliderEdge)
            },
    ) {
        Row(
            Modifier.align(Alignment.TopCenter).padding(top = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            repeat(3) {
                Box(Modifier.size(3.dp).clip(CircleShape).background(Pc.SideGlyph.copy(alpha = 0.55f)))
            }
        }
        BrushSlider(vm.size, vm::changeSize, Modifier.offset(x(SliderLeft, Pc.SliderWidth), SizeTrackTop).then(track?.let { rememberFrost(Pc.SliderCorner, it) } ?: Modifier), panel(vm, CanvasViewModel.SliderPanel.SIZE), vm.sizeNotches, trackHeight)
        // the modify button: the next touch on the canvas picks a colour
        // (where it is on the window as a touch goes on: the bar may move under the finger)
        val placed = remember { arrayOfNulls<androidx.compose.ui.layout.LayoutCoordinates>(1) }
        Box(
            Modifier.offset(x(5.dp, 40.dp), 191.dp - shorter).size(40.dp, 41.dp).onPlaced { placed[0] = it }.pointerInput(Unit) {
                // held, it changes what a canvas touch does; tapped, it does what Tap □ is set to;
                // dragged out from the bar's edge and then up or down, it moves the bar
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    // the window's pixels as the bar's points
                    fun onWindow(p: Offset): Offset = (placed[0]?.takeIf { it.isAttached }?.localToWindow(p) ?: p) / density
                    val first = onWindow(down.position)
                    val touch = vm.modifyTouch(down.id.value, first.x, first.y, down.uptimeMillis)
                    var lifted = false
                    try {
                        while (!lifted) {
                            val c = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: continue
                            if (!c.pressed) {
                                // a cancelled touch ends already consumed; a lift doesn't
                                touch.lifted(c.id.value, cancelled = c.isConsumed)
                                c.consume()
                                lifted = true
                            } else {
                                val on = c.position.x in 0f..size.width.toFloat() && c.position.y in 0f..size.height.toFloat()
                                val at = onWindow(c.position)
                                touch.moved(c.id.value, at.x, at.y, c.uptimeMillis, onButton = on)
                                c.consume()
                            }
                        }
                    } finally {
                        // the bar put away mid-touch: let go of it all the same
                        if (!lifted) touch.lifted(down.id.value, cancelled = true)
                    }
                }
            },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier.size(Pc.ModifySize).drawBehind {
                    val w = Pc.ModifyStroke.toPx()
                    drawRoundRect(
                        if (vm.pickNext) Pc.Accent else Pc.SideGlyph,
                        topLeft = Offset(w / 2f, w / 2f),
                        size = Size(size.width - w, size.height - w),
                        cornerRadius = CornerRadius(Pc.ModifyCorner.toPx() - w / 2f),
                        style = Stroke(w),
                    )
                },
            )
        }
        BrushSlider(vm.opacity, vm::changeOpacity, Modifier.offset(x(SliderLeft, Pc.SliderWidth), opacityTop).then(track?.let { rememberFrost(Pc.SliderCorner, it) } ?: Modifier), panel(vm, CanvasViewModel.SliderPanel.OPACITY), vm.opacityNotches, trackHeight)
        // beside the slider it belongs to, a little above it, outside the bar
        vm.sliderPanel?.let { which ->
            val top = if (which == CanvasViewModel.SliderPanel.SIZE) SizeTrackTop else opacityTop
            SliderPanel(vm, which, Modifier.offset(x(SliderLeft + Pc.SliderWidth + SliderPanelGap, SliderPanelSide), top - SliderPanelRise))
        }
        // the pan tool, in the strip the bar grew for it under the opacity rail: the same button as
        // the cross-arrows in the top bar, so the canvas is moved from here as it is moved from there
        SideButton(MaterialSymbols.OpenWith, "Transform", true, Modifier.offset(x(5.dp, 40.dp), 430.5.dp - shorter * 2)) { vm.toggleTransform() }
        // held, each goes on undoing or redoing until let go
        SideButton(PcIcons.Undo, "Undo", vm.canUndo, Modifier.offset(x(5.dp, 40.dp), 472.5.dp - shorter * 2), repeats = true) { vm.undo() }
        SideButton(PcIcons.Redo, "Redo", vm.canRedo, Modifier.offset(x(5.dp, 40.dp), 514.5.dp - shorter * 2), repeats = true) { vm.redo() }
        // the tab on its edge, at its middle: a tap slides the bar into its side, and the tab goes with it
        if (!vm.editingLayout) {
            val tab = if (right) RoundedCornerShape(topStart = SideTabCorner, bottomStart = SideTabCorner)
                else RoundedCornerShape(topEnd = SideTabCorner, bottomEnd = SideTabCorner)
            Box(
                Modifier.align(if (right) Alignment.CenterStart else Alignment.CenterEnd)
                    .offset(x = if (right) -SideTabOut else SideTabOut)
                    .size(SideTabOut, SideTabTall)
                    .clip(tab)
                    .background(Pc.Bar)
                    .tap { vm.toggleSideAway() }
                    .drawBehind {
                        // a chevron pointing into the bar while it shows, out of the screen's edge while it is away
                        val ink = Pc.BarGlyph
                        val reach = 4.dp.toPx()
                        val wide = 1.8.dp.toPx()
                        val way = (if (vm.sideAway) -1f else 1f) * (if (right) 1f else -1f)
                        val tip = Offset(center.x + way * reach * 0.5f, center.y)
                        drawLine(ink, Offset(tip.x - way * reach, tip.y - reach), tip, wide)
                        drawLine(ink, tip, Offset(tip.x - way * reach, tip.y + reach), wide)
                    },
            )
        }
    }
}

/** The opacity rail's width: a strip, not the window's width. */
val LayerRailWidth = 210.dp

/** The opacity rail's height: a strip along the bottom of the canvas. */
val LayerRailHeight = 44.dp

/** How far the rail stands off the bottom edge of the window. */
val LayerRailIn = 14.dp

/** How much further up the rail stands while the transform toolbar is out, so the two never meet. */
val LayerRailOverToolbar = 150.dp

/**
 * An inserted picture's opacity, a narrow strip along the bottom of the canvas: its name and its
 * value at the left, a slider across the rest, 1 at its right end. Dragged, it sets the layer's
 * opacity, a drag one undo step (see [CanvasViewModel.setLayerOpacity]), so he can fade the picture
 * and draw over its edges. Up only while such a picture is the current layer (see
 * [CanvasViewModel.insertedPicture]).
 */
@Composable
fun LayerOpacityRail(vm: CanvasViewModel, layer: LayerInfo, modifier: Modifier = Modifier) {
    // the value while it is dragged: the layer's own between drags
    val held = androidx.compose.runtime.remember(layer.id) { androidx.compose.runtime.mutableStateOf<Float?>(null) }
    val value = held.value ?: layer.opacity
    val thumb = Pc.ThumbWidth
    Row(
        modifier.size(LayerRailWidth, LayerRailHeight).keepsItsTouches()
            .clip(RoundedCornerShape(Pc.SliderCorner))
            .background(SliderPanelFill)
            .border(1.dp, Pc.GlassMenuEdge, RoundedCornerShape(Pc.SliderCorner))
            .padding(horizontal = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // its name, the first six of it where the rail cannot carry the whole, and its value
        Column(Modifier.width(58.dp), horizontalAlignment = Alignment.Start) {
            Text(
                if (layer.name.length <= 6) layer.name else layer.name.take(6),
                color = SliderPanelInk,
                fontSize = 9.sp,
                maxLines = 1,
            )
            Text(
                if (value >= 0.995f) "Max" else "${(value * 100).roundToInt()}%",
                color = SliderPanelInk,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
        }
        Box(
            Modifier.weight(1f).fillMaxHeight().padding(start = 4.dp)
                .pointerInput(layer.id) {
                    // 1 at the right, 0 at the left, the thumb's middle kept inside the rail
                    fun at(x: Float): Float {
                        val pad = thumb.toPx() / 2f
                        return ((x - pad) / (size.width - pad * 2f)).coerceIn(0f, 1f)
                    }
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        down.consume()
                        var v = at(down.position.x)
                        held.value = v
                        vm.setLayerOpacity(layer, v, done = false)
                        while (true) {
                            val c = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                            if (!c.pressed) break
                            v = at(c.position.x)
                            held.value = v
                            vm.setLayerOpacity(layer, v, done = false)
                            c.consume()
                        }
                        // let go: the drag is the undo step it ends
                        vm.setLayerOpacity(layer, v, done = true)
                        held.value = null
                    }
                }
                .drawBehind {
                    val middle = size.height / 2f
                    val thick = 8.dp.toPx()
                    val pad = thumb.toPx() / 2f
                    drawRoundRect(Pc.SliderRest, Offset(0f, middle - thick / 2f), Size(size.width, thick), CornerRadius(thick / 2f))
                    val x = pad + value.coerceIn(0f, 1f) * (size.width - pad * 2f)
                    val across = Pc.ThumbHeight.toPx()
                    drawRoundRect(
                        Pc.SliderThumb,
                        Offset(x - pad, middle - across / 2f),
                        Size(thumb.toPx(), across),
                        CornerRadius(across / 2f),
                    )
                },
        )
    }
}

@Composable
private fun SideButton(icon: ImageVector, label: String, enabled: Boolean, modifier: Modifier, repeats: Boolean = false, onClick: () -> Unit) {
    // turning on or off (a stroke kept, the last step undone) fades over 0.15 s either way, linear,
    // as measured: the lit glyph over the unlit one
    val lit = androidx.compose.animation.core.animateFloatAsState(if (enabled) 1f else 0f, Motion.highlightOff(), label = "enabled").value
    Box(modifier.size(40.dp, 41.dp).then(if (repeats) Modifier.repeating(enabled, onClick) else Modifier.tap(enabled, onClick)), contentAlignment = Alignment.Center) {
        // a 50 frame shown 36 across
        if (lit < 1f) Icon(icon, contentDescription = label.takeIf { lit <= 0f }, tint = Pc.SideGlyphDisabled, modifier = Modifier.requiredSize(36.dp))
        if (lit > 0f) Icon(icon, contentDescription = label, tint = Pc.SideGlyph.copy(alpha = Pc.SideGlyph.alpha * lit), modifier = Modifier.requiredSize(36.dp))
    }
}

/**
 * What a slider does with its panel: [show] it (dragged or held, it comes up and stays up when the
 * slider is let go, for its + to be tapped), [hide] it, and whether a slider's panel is [up].
 */
class SliderPanelHooks(val show: () -> Unit, val hide: () -> Unit, val up: () -> Boolean)

private fun panel(vm: CanvasViewModel, which: CanvasViewModel.SliderPanel) = SliderPanelHooks(
    show = { vm.sliderPanel = which },
    hide = { vm.sliderPanel = null },
    up = { vm.sliderPanel != null },
)

private val SliderPanelSide = 190.dp
private val SliderPanelGap = 8.dp
private val SliderPanelRise = 10.dp
// dark glass over the canvas (what is behind it blurred), or light
private val SliderPanelFill get() = if (Pc.light) Color(0xFFE7E7E7) else Color(0xC93E3E3E)
private val SliderPanelInk get() = if (Pc.light) Color(0xFF393939) else Color(0xFFFFFFFF)
// the dot is drawn in the interface's ink, not the brush's colour
private val SliderPanelDot get() = if (Pc.light) Color.Black else Color.White

/**
 * A slider's panel: its name and value ("Size 8%"), a button saving the value as a notch on the
 * slider ("+"; "-" takes away the notch it is on), and in the middle the brush's stamp as it would
 * paint now (soft where it is soft), its size on the screen (and at its opacity).
 */
@Composable
private fun SliderPanel(vm: CanvasViewModel, which: CanvasViewModel.SliderPanel, modifier: Modifier) {
    val size = which == CanvasViewModel.SliderPanel.SIZE
    val value = if (size) vm.size else vm.opacity
    val diameter = androidx.compose.runtime.remember(vm.size) { vm.brushScreenDiameter() }
    // the brush's stamp as it paints (soft where it is soft), as many pixels across as it shows
    val density = androidx.compose.ui.platform.LocalDensity.current
    val radius = with(density) { (diameter / 2f).coerceIn(1.5f, SliderPanelSide.toPx() / 2f - 8.dp.toPx()) }
    val side = (radius * 2f).roundToInt().coerceAtLeast(2)
    val stamp = androidx.compose.runtime.remember(vm.size, side) { vm.brushStamp(side) }
    // its own size, past the bar's edge (the bar's width would otherwise squeeze it)
    Box(
        modifier.wrapContentSize(Alignment.TopStart, unbounded = true).size(SliderPanelSide)
            // a touch on it keeps it up
            .onGloballyPositioned { vm.sliderPanelOnWindow = it.boundsInWindow() }
            .then(if (Pc.light) Modifier else rememberFrost(22.dp))
            .clip(RoundedCornerShape(22.dp)).background(SliderPanelFill)
            // a hairline rim, as measured (about 25 over the glass)
            .border(1.dp, Pc.GlassMenuEdge, RoundedCornerShape(22.dp)),
    ) {
        Text(
            androidx.compose.ui.text.buildAnnotatedString {
                pushStyle(androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.Bold))
                append(if (size) "Size" else "Opacity")
                pop()
                append(" ${sideSliderShownPercent(size, value)}%")
            },
            color = SliderPanelInk,
            fontSize = 19.sp,
            maxLines = 1,
            modifier = Modifier.offset(16.dp, 6.dp).height(32.dp).wrapContentHeight(Alignment.CenterVertically),
        )
        // read again as the notches change, so a value saved or taken away shows at once
        val notches = if (size) vm.sizeNotches else vm.opacityNotches
        val onNotch = androidx.compose.runtime.remember(notches, value) { vm.notchAt(size, value) != null }
        val canSave = androidx.compose.runtime.remember(notches, value) { vm.canSaveNotch(size) }
        if (onNotch || canSave) {
            Box(Modifier.offset(150.dp, 6.dp).size(32.dp).tap { vm.toggleNotch(size) }, contentAlignment = Alignment.Center) {
                Icon(
                    if (onNotch) PcIcons.NotchRemove else PcIcons.NotchAdd,
                    contentDescription = if (onNotch) "Remove" else "Save",
                    tint = SliderPanelInk,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
        androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
            val ink = SliderPanelDot.copy(alpha = if (size) 1f else value.coerceIn(0.02f, 1f))
            if (stamp == null) {
                drawCircle(ink, radius, center)
            } else {
                drawImage(
                    stamp,
                    topLeft = androidx.compose.ui.geometry.Offset(center.x - side / 2f, center.y - side / 2f),
                    colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(ink),
                )
            }
        }
    }
}

/**
 * An upright slider, 1 at the top, as the core's side slider rules say: a touch landing well off
 * the thumb takes it there at once (and its [panel] away), the pen's from closer by than a
 * finger's; one gone a few points along drags it from there, finer the farther out to the side the
 * finger goes, and so does one that lands on or near the thumb, from where the thumb is. Dragged
 * or held still, its panel comes up, and stays up when the finger lifts; its thumb tapped quickly
 * brings the panel up, or takes it away. Its [notches] (saved values) show as marks on the track;
 * a value dragged near one is pulled onto it, and a touch landing on one goes there. On a notch,
 * the thumb shows a blue bar.
 */
@Composable
fun BrushSlider(value: Float, onChange: (Float) -> Unit, modifier: Modifier = Modifier, panel: SliderPanelHooks? = null, notches: List<Float> = emptyList(), height: Dp = Pc.SliderHeight) {
    val current by rememberUpdatedState(value)
    val change by rememberUpdatedState(onChange)
    val hooks by rememberUpdatedState(panel)
    val marks by rememberUpdatedState(notches)
    fun near(v: Float, reach: Float = CanvasViewModel.NOTCH_NEAR) =
        marks.filter { kotlin.math.abs(it - v) < reach }.minByOrNull { kotlin.math.abs(it - v) }
    Box(
        modifier.size(Pc.SliderWidth, height)
            .pointerInput(height) {
                val travel = (height - Pc.ThumbHeight - Pc.ThumbInset * 2).toPx()
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    val inset = Pc.ThumbInset.toPx()
                    val half = Pc.ThumbHeight.toPx() / 2f
                    // the thumb's reach either side of its middle, in the slider's values
                    val reach = half / travel
                    // where a point on the track stands for (the thumb's middle there)
                    fun valueAt(y: Float) = 1f - (y - inset - half) / travel
                    // as it was when the touch landed
                    val from = current
                    val panelWasUp = hooks?.up?.invoke() == true
                    // where the finger has taken it, before a notch pulls it in
                    var raw = current
                    // landing well off the thumb (points from its middle; the pen's reach is
                    // shorter, landing where it points), the thumb goes there at once, onto a
                    // notch it lands on, and a panel up goes
                    val thumbY = inset + half + travel * (1f - from)
                    val off = kotlin.math.hypot(down.position.x - size.width / 2f, down.position.y - thumbY).toDp().value
                    val pen = down.type == PointerType.Stylus || down.type == PointerType.Eraser
                    val landed = sideSliderLand(valueAt(down.position.y), off, pen, reach, marks)
                    if (landed != null) {
                        raw = landed
                        change(landed)
                        hooks?.hide()
                    }
                    val jumped = landed != null
                    var last = down.position.y
                    var lastAt = down.position
                    var liftedAt = down.uptimeMillis
                    var dragged = false
                    var held = false
                    var lifted = false
                    // the system took the touch back (the pen coming near takes the screen from a
                    // finger): it wasn't lifted, so the panel stays up for the pen to tap its +
                    var taken = false
                    // follows the finger; false once it is lifted. Another pointer's event (the
                    // pen hovering in) isn't this touch's.
                    suspend fun AwaitPointerEventScope.follow(): Boolean {
                        val c = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: return true
                        lastAt = c.position
                        if (!c.pressed) {
                            liftedAt = c.uptimeMillis
                            // a cancelled touch ends already consumed; a lift doesn't
                            taken = c.isConsumed
                            return false
                        }
                        // gone a few points along, it drags the thumb: the whole way from where
                        // it landed (a finger's wobble as it taps moves nothing)
                        if (!dragged && sideSliderDrags((c.position.y - down.position.y).toDp().value)) {
                            dragged = true
                            hooks?.show()
                        }
                        val dy = c.position.y - last
                        if (dragged && dy != 0f) {
                            last = c.position.y
                            // the farther out to the side the finger is, the finer the thumb follows
                            val across = (c.position.x - size.width / 2f).toDp().value
                            raw = (raw - dy / travel * sideSliderDragShare(across)).coerceIn(0f, 1f)
                            change(near(raw) ?: raw)
                        }
                        c.consume()
                        return true
                    }
                    withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                        while (!lifted && !dragged) lifted = !follow()
                    }
                    // held still: the panel comes up
                    if (!lifted && !dragged) {
                        held = true
                        hooks?.show()
                    }
                    while (!lifted) lifted = !follow()
                    // let go, the panel stays up for its + (and so does it for a touch the pen took)
                    if (taken) {
                        hooks?.show()
                    } else if (!held) {
                        // a quick tap on the thumb brings the panel up or takes it away (a jump
                        // was done as it landed)
                        val seconds = (liftedAt - down.uptimeMillis) / 1000.0
                        when (sideSliderLift(valueAt(lastAt.y), from, reach, jumped, dragged, seconds, panelWasUp)) {
                            is SideSliderTap.Panel -> hooks?.show()
                            is SideSliderTap.ClosePanel -> hooks?.hide()
                            else -> Unit
                        }
                    }
                }
            }
            .drawBehind {
                val inset = Pc.ThumbInset.toPx()
                val thumb = Size(Pc.ThumbWidth.toPx(), Pc.ThumbHeight.toPx())
                val at = Offset((size.width - thumb.width) / 2f, inset + (size.height - thumb.height - inset * 2) * (1f - value))
                val knob = RoundRect(at.x, at.y, at.x + thumb.width, at.y + thumb.height, CornerRadius(thumb.height / 2f))
                // the track has a window where the thumb is, so the thumb shows over the bar alone;
                // a lighter rim runs round it
                val corner = Pc.SliderCorner.toPx()
                val rim = Pc.SliderRimWidth.toPx()
                val inside = RoundRect(rim, rim, size.width - rim, size.height - rim, CornerRadius(corner - rim))
                val track = Path().apply {
                    fillType = PathFillType.EvenOdd
                    addRoundRect(inside)
                    addRoundRect(knob)
                }
                drawPath(track, Pc.SliderTrack)
                val ring = Path().apply {
                    fillType = PathFillType.EvenOdd
                    addRoundRect(RoundRect(0f, 0f, size.width, size.height, CornerRadius(corner)))
                    addRoundRect(inside)
                }
                drawPath(ring, Pc.SliderRim)
                // the notches: short bars across the track; on one, the thumb shows a blue bar
                val bar = Size(NotchWidth.toPx(), NotchHeight.toPx())
                val travel = size.height - thumb.height - inset * 2
                for (n in notches) {
                    val y = inset + thumb.height / 2f + travel * (1f - n)
                    drawRoundRect(Pc.NotchMark, Offset((size.width - bar.width) / 2f, y - bar.height / 2f), bar, CornerRadius(bar.height / 2f))
                }
                // the thumb's soft shadow, a point below it: under the thumb, only its rim shows
                for (step in ThumbShadow) {
                    val grow = step.grow.dp.toPx()
                    drawRoundRect(
                        Color.Black.copy(alpha = step.alpha),
                        Offset(at.x - grow, at.y - grow + step.down.dp.toPx()),
                        Size(thumb.width + grow * 2f, thumb.height + grow * 2f),
                        CornerRadius(thumb.height / 2f + grow),
                    )
                }
                drawPath(Path().apply { addRoundRect(knob) }, Pc.SliderThumb)
                if (notches.any { kotlin.math.abs(it - value) < 1e-4f }) {
                    drawRoundRect(Pc.Accent, Offset((size.width - bar.width) / 2f, at.y + (thumb.height - bar.height) / 2f), bar, CornerRadius(bar.height / 2f))
                }
            },
    )
}

/** Liquify's ring: its reach as a thin dark circle with a light edge, a fine cross in its middle. */
@Composable
private fun LiquifyRing(vm: CanvasViewModel) {
    val at = vm.liquifyRingAt ?: return
    val r = vm.liquifyRingRadius
    androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
        for ((width, color) in listOf(3.dp.toPx() to Color.White, 1.dp.toPx() to Color.Black)) {
            drawCircle(color, r, at, style = Stroke(width))
            val arm = 5.dp.toPx()
            drawLine(color, at - Offset(arm, 0f), at + Offset(arm, 0f), width)
            drawLine(color, at - Offset(0f, arm), at + Offset(0f, arm), width)
        }
    }
}

private val NotchWidth = 20.dp
private val NotchHeight = 4.dp

/** How a side slider's thumb shadow is drawn: worked out once, the same on either look. */
private val ThumbShadow: List<ShadowStep> by lazy { sideThumbShadow() }

/**
 * The brush's outline where the pen paints or hovers, in the brush's own shape (the round tip's a
 * circle): a thin dark line with a light edge, or in the colour painted with. Hovering, the brush's
 * stamp fills it in the colour, as strong as the brush paints, if its Hover fill says so; and both
 * fade in once the pen has hovered a moment (none as it comes back from a stroke).
 */
@Composable
fun BrushCursor(vm: CanvasViewModel) {
    LiquifyRing(vm)
    val at = vm.cursorAt ?: return
    val r = vm.cursorRadius
    if (r < 2f) return
    val style = vm.cursorStyle
    val paint = CanvasSpace.color(vm.colorRgb())
    val shape = vm.cursorShape
    val turn = vm.cursorTurn
    val fill = vm.cursorFill.takeIf { vm.cursorHovering }
    // as the brush would paint at its estimated pressure: as strong, and as big; and as far as
    // the hover has faded in
    val look = vm.cursorFillLook
    val painted = hoverFillStrength(vm.opacity, look.opacity)
    val strength = hoverFillStrength(vm.opacity, look.opacity, vm.cursorFillShown)
    val lines = vm.cursorShown.coerceIn(0f, 1f)
    if (lines <= 0f && (fill == null || strength <= 0f)) return
    val fillR = r * look.size.coerceIn(0f, 1f)
    androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
        // the stamp under the outline, turned as the stamps are
        if (fill != null && fillR >= 1f && strength > 0f) {
            rotate(Math.toDegrees(turn.toDouble()).toFloat(), pivot = at) {
                drawImage(
                    fill,
                    dstOffset = androidx.compose.ui.unit.IntOffset((at.x - fillR).roundToInt(), (at.y - fillR).roundToInt()),
                    dstSize = androidx.compose.ui.unit.IntSize((2f * fillR).roundToInt(), (2f * fillR).roundToInt()),
                    alpha = strength,
                    colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(paint),
                )
            }
        }
        // its loops across the brush's diameter, about where it is, turned as the stamps are
        val (sin, cos) = kotlin.math.sin(turn) to kotlin.math.cos(turn)
        val paths = shape.map { ring ->
            Path().apply {
                for (i in 0 until ring.size / 2) {
                    val (dx, dy) = ring[i * 2] to ring[i * 2 + 1]
                    val x = at.x + (dx * cos - dy * sin) * r * 2f
                    val y = at.y + (dx * sin + dy * cos) * r * 2f
                    if (i == 0) moveTo(x, y) else lineTo(x, y)
                }
                close()
            }
        }
        fun outline(color: Color, width: Float) {
            val shown = color.copy(alpha = color.alpha * lines)
            if (paths.isEmpty()) drawCircle(shown, r, at, style = Stroke(width))
            for (p in paths) drawPath(p, shown, style = Stroke(width))
        }
        // (a fill at the faintest opacities is as good as none: the lines show with it; whether
        // it fills is what the brush paints, not how far it has faded in, so the lines don't
        // come and go as it does)
        if (lines > 0f) when (cursorLines(style, vm.cursorOutline, filled = fill != null && painted >= CURSOR_FILL_SEEN)) {
            CursorLines.NONE -> Unit
            CursorLines.CONTRAST -> { outline(Color.White, 3.dp.toPx()); outline(Color.Black, 1.dp.toPx()) }
            CursorLines.COLOUR -> { outline(Color(0x99FFFFFF), 3.dp.toPx()); outline(paint, 1.5.dp.toPx()) }
        }
    }
}

/** A hover fill drawn at least this strong (the brush's opacity) shows by itself. */
private const val CURSOR_FILL_SEEN = 0.1f

/**
 * How strongly the hover fill shows: the opacity painted with ([opacity]), times what the brush's
 * estimated hover pressure leaves of it ([atPressure]), times how far the hover has faded it in
 * ([shown]).
 */
internal fun hoverFillStrength(opacity: Float, atPressure: Float, shown: Float = 1f): Float =
    opacity.coerceIn(0f, 1f) * atPressure.coerceIn(0f, 1f) * shown.coerceIn(0f, 1f)

/** How the brush cursor's outline is drawn: not at all, a thin dark line with a light edge, or in the colour. */
internal enum class CursorLines { NONE, CONTRAST, COLOUR }

/**
 * The brush cursor's outline in [style], for a brush whose own outline is [brushOutline] (0 none,
 * 1 contrasting lines, 2 the colour), its hover fill shown under it if [filled]. Per brush, one
 * whose own is none shows its fill alone where it has one (hovering); painting, or with no fill,
 * it still shows contrasting lines, so a brush cursor turned on never goes missing.
 */
internal fun cursorLines(style: CanvasViewModel.CursorStyle, brushOutline: Int, filled: Boolean): CursorLines = when (style) {
    CanvasViewModel.CursorStyle.CONTRAST -> CursorLines.CONTRAST
    CanvasViewModel.CursorStyle.COLOR -> CursorLines.COLOUR
    CanvasViewModel.CursorStyle.BRUSH -> when (brushOutline) {
        0 -> if (filled) CursorLines.NONE else CursorLines.CONTRAST
        2 -> CursorLines.COLOUR
        else -> CursorLines.CONTRAST
    }
}
