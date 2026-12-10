package io.github.artcraftandroid.procraft.ui

import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.draw.shadow

import androidx.compose.animation.togetherWith
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.activity.compose.BackHandler
import android.graphics.BitmapFactory
import android.graphics.BlurMaskFilter
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.ui.draganddrop.toAndroidDragEvent
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewModelScope
import io.github.artcraftandroid.procraft.canvas.CanvasViewModel
import io.github.artcraftandroid.procraft.gallery.Artwork
import io.github.artcraftandroid.procraft.gallery.GalleryEntry
import io.github.artcraftandroid.procraft.gallery.CanvasPreset
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import io.github.artcraftandroid.procraft.core.GalleryAction

/**
 * A gallery cell's sizes: its pitch both ways (the screen's width over the columns, three upright
 * and four on its side, two on a phone: [galleryColumns]), the content's width (40 less) and the
 * thumbnail box's height (82 less).
 */
private data class CellSize(val pitch: Dp, val width: Dp, val thumb: Dp)

private fun cellSize(screenWidth: Dp, columns: Int): CellSize {
    val pitch = screenWidth / columns
    return CellSize(pitch, pitch - 40.dp, pitch - 82.dp)
}

private val LocalCell = androidx.compose.runtime.staticCompositionLocalOf { cellSize(747.dp, 3) }
private val NewCanvasWidth = 347.dp
/** The tallest the presets get when there is room for them (the panel is usually given less). */
private val NewCanvasListMax = 376.dp
/** What the panel holds above the presets: its title, the screen row, and its edges. */
private val NewCanvasHead = 112.dp

/** The gap between the New canvas list and the card it hangs from. */
private val NewCanvasGap = 8.dp
/** The air the new-canvas list keeps under its last row, over the bar: its rows are never cut off and never crowd the tabs. */
private val NewCanvasBarRoom = 18.dp

/** How long an artwork can take to open before the gallery says it is opening. */
private const val SLOW_OPENING_MS = 500L

/** The gallery: every artwork as a thumbnail; + makes a new canvas. */
@OptIn(ExperimentalFoundationApi::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun GalleryScreen(vm: CanvasViewModel) {
    var newCanvas by remember { mutableStateOf(false) }
    // the camera: a shot straight into a new project. The permission is asked for on the tap, never
    // at start; refused, the button says so in place and stays where it is
    val cameraContext = androidx.compose.ui.platform.LocalContext.current
    var cameraRefused by remember { mutableStateOf(false) }
    val shotDir = remember { java.io.File(cameraContext.cacheDir, "exports").apply { mkdirs() } }
    val shotFile = remember { java.io.File(shotDir, "scan.jpg") }
    val shotUri = remember {
        androidx.core.content.FileProvider.getUriForFile(cameraContext, cameraContext.packageName + ".files", shotFile)
    }
    // the shot is lined up on its corners before it opens, as a page scanned into a new project:
    // the same scanner Insert > Scan a page uses, and the same squared-up page at the end of it
    val scanPage = remember { java.io.File(shotDir, "scan-page.jpg") }
    val shoot = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.TakePicture(),
    ) { taken -> if (taken) ScanAsk.start(shotFile, scanPage, false, newProject = true) }
    val askCamera = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) runCatching { shoot.launch(shotUri) } else cameraRefused = true
    }
    // a scan of a page into a new project, from the button in the corner or the empty Scan tab
    val startScan: () -> Unit = {
        val allowed = androidx.core.content.ContextCompat.checkSelfPermission(
            cameraContext, android.Manifest.permission.CAMERA,
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        if (allowed) {
            runCatching { shoot.launch(shotUri) }
        } else {
            askCamera.launch(android.Manifest.permission.CAMERA)
        }
    }
    // the New canvas list: whether the home's card opened it (else the title row's +), that card's
    // frame in the window, and how tall the list laid out (to know whether it fits under the card)
    var newFromCard by remember { mutableStateOf(false) }
    var createAt by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    var newHeight by remember { mutableStateOf(0.dp) }
    // which of the bar's pages shows: the studio opens on the home his reference draws
    var tab by remember { mutableStateOf(TAB_HOME) }
    // the chip over the home's cards
    var chip by remember { mutableStateOf(CHIP_ALL) }
    // the Projects screen's own controls: the name typed for a new project, the search, whether the
    // order is by name, and the card whose menu is open
    var newName by remember { mutableStateOf("") }
    var query by remember { mutableStateOf("") }
    var byName by remember { mutableStateOf(false) }
    var cardMenu by remember { mutableStateOf<Artwork?>(null) }
    // the name typed and waiting on his paper: white or black, then the canvas opens
    // what the size and quality choices settled on, kept until the paper is picked
    var pendingName by remember { mutableStateOf("") }
    // the paper question: the thing that makes the artwork, run with the paper he picked
    var paperFor by remember { mutableStateOf<((Boolean) -> Unit)?>(null) }
    // back on the gallery's own page: asked before the app closes
    var leavingApp by remember { mutableStateOf(false) }
    // where each stack's cell is (window pixels), for its artworks to fly out of as it opens
    val stackCellAt = remember { mutableMapOf<String, androidx.compose.ui.geometry.Rect>() }
    var renaming by remember { mutableStateOf<Artwork?>(null) }
    // a stack renamed as an artwork is: its name tapped
    var renamingStack by remember { mutableStateOf<io.github.artcraftandroid.procraft.gallery.Stack?>(null) }
    // the app's name tapped: what it is and its version, over the gallery
    var about by remember { mutableStateOf(false) }
    // Gallery Recovery's card: how far its pie has come while it shows, and whether it is done
    var recovery by remember { mutableStateOf<Float?>(null) }
    var recovered by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<Artwork?>(null) }
    // the artwork (by folder) whose actions a swipe left is showing
    var swiped by remember { mutableStateOf<String?>(null) }
    // a drag in the gallery: the artwork dragged, and the cell it would be stacked onto (by folder);
    // where it can go, and the way back out of a stack lit while it rests there
    var dragging by remember { mutableStateOf<String?>(null) }
    var dropOnto by remember { mutableStateOf<String?>(null) }
    val dropPlaces = remember { DropPlaces() }
    var backLit by remember { mutableStateOf(false) }
    // Select: the artworks and stacks picked, by folder
    var selecting by remember { mutableStateOf(false) }
    val selected = remember { mutableStateListOf<String>() }
    var moreOpen by remember { mutableStateOf(false) }
    // Share's formats, open for these artworks
    var sharing by remember { mutableStateOf<GalleryShare?>(null) }
    // artworks waiting for their PDF's quality (several go into one, named as the share says)
    var pdfFor by remember { mutableStateOf<GalleryShare?>(null) }
    // a stack swiped to, asked about deleting
    var deletingStack by remember { mutableStateOf<io.github.artcraftandroid.procraft.gallery.Stack?>(null) }
    // what Select's Delete is asking about
    var deletingSelected by remember { mutableStateOf<io.github.artcraftandroid.procraft.gallery.Pick?>(null) }
    var previewing by remember { mutableStateOf<List<Artwork>?>(null) }
    // which of them Preview starts on
    var previewFrom by remember { mutableIntStateOf(0) }
    // an artwork two fingers are spreading open into Preview
    var opening by remember { mutableStateOf<PinchOpening?>(null) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    // what Select's actions act on now (the shared core's rules)
    fun picked() = vm.store.pick(vm.galleryEntries, selected, vm.openStack != null)

    // several shared as one PDF are named after the stack open, or the one stack picked alone
    fun shareName(p: io.github.artcraftandroid.procraft.gallery.Pick) =
        (p.entries.singleOrNull() as? io.github.artcraftandroid.procraft.gallery.Stack)?.name ?: galleryShareName(vm.openStack?.name)
    fun endSelecting() {
        selecting = false
        selected.clear()
        moreOpen = false
    }
    // several at once, as a model's material file and images come with it
    val importFile = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) vm.importFiles(uris)
    }
    val photo = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let(vm::newFromPicture)
    }
    // everything the gallery can have open over itself, closed together: leaving a destination
    // leaves nothing of it behind, and back closes one of these before it moves anywhere
    fun closeSurfaces(): Boolean {
        var closed = false
        if (newCanvas) { newCanvas = false; closed = true }
        if (paperFor != null) { paperFor = null; closed = true }
        if (previewing != null) { previewing = null; closed = true }
        if (about) { about = false; closed = true }
        if (renaming != null) { renaming = null; closed = true }
        if (renamingStack != null) { renamingStack = null; closed = true }
        if (cardMenu != null) { cardMenu = null; closed = true }
        if (deleting != null) { deleting = null; closed = true }
        if (deletingStack != null) { deletingStack = null; closed = true }
        if (deletingSelected != null) { deletingSelected = null; closed = true }
        if (sharing != null) { sharing = null; closed = true }
        if (pdfFor != null) { pdfFor = null; closed = true }
        if (recovery != null) { recovery = null; closed = true }
        if (moreOpen) { moreOpen = false; closed = true }
        if (vm.customCanvasOpen) { vm.closeCustomCanvas(); closed = true }
        if (vm.openStack != null) { vm.showStack(null); closed = true }
        if (selecting) { endSelecting(); closed = true }
        return closed
    }
    // a destination opens clean: whatever was open on the one he left goes with it, and tapping the
    // destination he is already on closes what is open over it
    fun goTab(t: Int) {
        closeSurfaces()
        tab = t
    }
    // back: what is open first, then the home destination; on the gallery's own page it asks before
    // the app closes
    BackHandler {
        when {
            closeSurfaces() -> {}
            tab != TAB_HOME -> tab = TAB_HOME
            else -> leavingApp = true
        }
    }
    // the band kept clear of the status bar and camera in the gallery's own colour
    ClearBandShows(Pc.GalleryBackground)
    BoxWithConstraints(
        Modifier.fillMaxSize().background(if (Pc.light) Pc.GalleryBackground else Color.Transparent),
    ) {
        // the theme: his wave behind the cards, with the light interface left exactly as it is. It is
        // given the whole window by a box of its own rather than the parent's size, so nothing that
        // measures this screen small can crop it to a band
        if (!Pc.light) {
            Box(Modifier.fillMaxSize()) {
                Image(
                    androidx.compose.ui.res.painterResource(io.github.artcraftandroid.procraft.R.drawable.theme_room),
                    contentDescription = null,
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        val (screenWidth, screenHeight) = maxWidth to maxHeight
        vm.windowPx = androidx.compose.ui.unit.IntSize(constraints.maxWidth, constraints.maxHeight)
        // out of focus while an artwork is being renamed
        val blur by androidx.compose.animation.core.animateDpAsState(
            if (renaming != null || renamingStack != null || about) RenameBlur else 0.dp,
            if (renaming != null || renamingStack != null || about) tween(300) else tween(150),
            label = "blur",
        )
        // the shared core's columns: by the way the screen is turned, or in a narrow window by its width
        val columns = if (screenWidth.value >= 1000f && screenWidth > screenHeight) 5
            else io.github.artcraftandroid.procraft.core.galleryColumns(screenWidth.value, screenWidth > screenHeight).toInt()
        val dropCell = cellSize(screenWidth, columns)
        // the title row laid out for the window (the shared core's rules): the buttons that fit,
        // the rest under More, and the title on one line, shrunk to fit beside them
        val titleText = vm.openStack?.name ?: "ProCraft"
        val titleStyle = androidx.compose.material3.LocalTextStyle.current.merge(androidx.compose.ui.text.TextStyle(fontSize = 36.sp, fontWeight = FontWeight.Bold))
        val titleMeasurer = androidx.compose.ui.text.rememberTextMeasurer()
        val titleSize = remember(titleText, titleStyle) { titleMeasurer.measure(titleText, titleStyle, softWrap = false, maxLines = 1).size }
        val headerDensity = LocalDensity.current
        val headerConfig = androidx.compose.ui.platform.LocalConfiguration.current
        val fit = io.github.artcraftandroid.procraft.core.galleryHeaderFit(
            screenWidth.value,
            // in a stack the name follows the way back; selecting, it stands alone
            if (vm.openStack != null && !selecting) 60f else 32f,
            with(headerDensity) { titleSize.width.toDp().value },
            selecting,
            headerConfig.screenWidthDp > headerConfig.screenHeightDp,
            vm.openStack != null,
        )
        val titleHeight = with(headerDensity) { titleSize.height.toDp() }
        // what the search leaves, in the order picked: the gallery's own (newest first) or by name
        val shownEntries = remember(vm.galleryEntries, query, byName) {
            val q = query.trim()
            val found = if (q.isEmpty()) vm.galleryEntries else vm.galleryEntries.filter { it.name.contains(q, ignoreCase = true) }
            if (byName) found.sortedBy { it.name.lowercase() } else found
        }
        // the band the system keeps at the top, its status bar and the camera in it: the studio's
        // rows start right under that band and take no room of their own above them (his reference
        // has the mark just below the band, and a quarter of a screen of black above it was ours)
        val bandTop = with(LocalDensity.current) {
            WindowInsets.statusBarsIgnoringVisibility.union(WindowInsets.displayCutout).getTop(this).toDp()
        }
        val headerDrop = bandTop
        // the middle of the dots in the title row, for its list to hang from: measured as the row is laid
        var dotsCentre by remember { mutableStateOf(-1f) }
        val moreCentre = if (dotsCentre >= 0f) dotsCentre.dp else maxWidth - 132.dp
        Column(
            Modifier.fillMaxSize().then(if (blur > 0.dp) Modifier.blur(blur) else Modifier).then(
                galleryDrop(
                    dropPlaces, vm.galleryEntries, dropCell, stacking = vm.openStack == null,
                    onBack = { vm.showStack(null) },
                    onOpen = vm::showStack,
                    onBackLit = { backLit = it },
                    onOver = { dropOnto = it },
                    onEnded = {
                        dragging = null
                        dropOnto = null
                    },
                    onMove = vm::moveInGallery,
                    onTakeOut = vm::takeOutOfStack,
                    onStack = vm::dropOnto,
                    onFiles = vm::importFiles,
                ),
            ).padding(top = if (tab == TAB_PROJECTS) headerDrop + ProjectsBarHeight else headerDrop),
        ) {
            if (tab != TAB_PROJECTS) {
                StudioPage(
                    tab = tab,
                    vm = vm,
                    entries = shownEntries,
                    version = vm.galleryVersion,
                    query = query,
                    onQuery = { query = it },
                    byName = byName,
                    onSort = { byName = it },
                    chip = chip,
                    onChip = { chip = it },
                    onCreate = {
                        pendingName = ""
                        // the card at the top of the home opened the list: it hangs from that card
                        newFromCard = true
                        newCanvas = true
                    },
                    onCardAt = { createAt = it },
                    onOpen = { vm.openArtwork(it) },
                    onOpenStack = { vm.showStack(it) },
                    onRename = { renaming = it },
                    onDuplicate = { vm.duplicateArtwork(it) },
                    onDelete = { deleting = it },
                    onShare = { sharing = GalleryShare(listOf(it), null, it.name) },
                    onSeeAll = { tab = TAB_PROJECTS },
                    onScan = startScan,
                    onAbout = { about = true },
                )
            }
            if (tab == TAB_PROJECTS) {
            if (selecting) {
                val pick = picked()
                SelectHeader(
                    title = vm.openStack?.name ?: "ProCraft",
                    fit = fit,
                    titleHeight = titleHeight,
                    count = pick.entries.size,
                    canStack = pick.canStack,
                    onStack = {
                        vm.stackPicked(picked().entries)
                        endSelecting()
                    },
                    onPreview = {
                        previewFrom = 0
                        previewing = picked().artworks
                    },
                    onShare = { picked().let { p -> sharing = GalleryShare(p.artworks, null, shareName(p)) } },
                    onDuplicate = {
                        vm.duplicateEntries(picked().entries)
                        endSelecting()
                    },
                    onDelete = { deletingSelected = picked() },
                    onMore = { moreOpen = !moreOpen },
                    onDone = ::endSelecting,
                )
            } else {
                StudioHeader(
                    stack = vm.openStack?.name,
                    fit = fit,
                    backLit = backLit,
                    onBackPlaced = { dropPlaces.back = it },
                    onBack = { vm.showStack(null) },
                    // the studio is where the app opens, so the X goes on with the drawing he was in
                    // rather than out of the app: the most recent project, or the stack it is in
                    canClose = shownEntries.isNotEmpty(),
                    onClose = {
                        when (val first = shownEntries.firstOrNull()) {
                            is io.github.artcraftandroid.procraft.gallery.Stack -> vm.showStack(first)
                            is Artwork -> vm.openArtwork(first)
                            else -> Unit
                        }
                    },
                    onDotsPlaced = { dotsCentre = it },
                    onMore = { moreOpen = !moreOpen },
                    canShare = shownEntries.isNotEmpty(),
                    // one project, not everything on screen: the most recent, which is the first card,
                    // and a stack shares its artworks as it does everywhere else
                    onShare = {
                        val first = shownEntries.firstOrNull()
                        val one = when (first) {
                            is io.github.artcraftandroid.procraft.gallery.Stack -> first.artworks
                            is Artwork -> listOf(first)
                            else -> emptyList()
                        }
                        if (one.isNotEmpty()) sharing = GalleryShare(one, null, first?.name ?: "ProCraft")
                    },
                )
            }
            // into a stack the gallery goes at once and the stack's artworks fly out of its cell to
            // their places; back out, they fly back into it as the gallery grows back into place
            // under them, fading in
            androidx.compose.animation.AnimatedContent(
                targetState = vm.openStack to shownEntries,
                contentKey = { it.first?.dir?.path },
                transitionSpec = {
                    if (targetState.first != null && initialState.first == null) {
                        androidx.compose.animation.EnterTransition.None togetherWith androidx.compose.animation.fadeOut(snap())
                    } else {
                        // the stack's artworks fly over the gallery coming back
                        androidx.compose.animation.ContentTransform(
                            androidx.compose.animation.fadeIn(Motion.stackPop()) +
                                androidx.compose.animation.scaleIn(Motion.stackPop(), initialScale = Motion.STACK_POP_SCALE),
                            androidx.compose.animation.ExitTransition.KeepUntilTransitionsFinished,
                            targetContentZIndex = -1f,
                            sizeTransform = null,
                        )
                    }
                },
                label = "stack",
            ) { (stack, entries) ->
                // where the stack's cell was, for its artworks to fly out of (and back into)
                val stackFrom = remember(stack) { stack?.let { stackCellAt[it.dir.name] } }
                val leaving = transition.targetState == androidx.compose.animation.EnterExitState.PostExit
                if (entries.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("Name a project above, then tap Create", color = Pc.GalleryText, fontSize = 17.sp)
                    }
                } else {
                    val cell = cellSize(screenWidth, columns)
                    androidx.compose.runtime.CompositionLocalProvider(LocalCell provides cell) {
                    // the whole screen under the header, so artworks flying in from a stack lower down
                    // aren't clipped by a grid of one short row
                    val grid = if (stack == null) vm.galleryGrid else androidx.compose.foundation.lazy.grid.rememberLazyGridState()
                    LazyVerticalGrid(
                        // the grid showing (not one going) is where drags land
                        modifier = Modifier.fillMaxSize().onGloballyPositioned {
                            if (stack?.dir == vm.openStack?.dir) {
                                dropPlaces.grid = grid
                                dropPlaces.gridAt = it.positionInRoot()
                                dropPlaces.gridHeight = it.size.height.toFloat()
                            }
                        },
                        state = grid,
                        columns = GridCells.Fixed(columns),
                        contentPadding = PaddingValues(bottom = 24.dp + StudioBarRoom),
                        flingBehavior = rememberScrollFling(),
                        overscrollEffect = rememberScrollEdges(),
                    ) {
                        items(entries, key = { it.dir.name }) { entry ->
                            if (entry is io.github.artcraftandroid.procraft.gallery.Stack) {
                                val faint = androidx.compose.animation.core.animateFloatAsState(
                                    if (dragging == entry.dir.name) DRAGGED_ALPHA else 1f, Motion.artworkLift(), label = "dragged",
                                )
                                val view = LocalView.current
                                val density = androidx.compose.ui.platform.LocalDensity.current
                                // swiped open, it fades back and its actions grow in over it, as an artwork's
                                val open = androidx.compose.animation.core.animateFloatAsState(
                                    if (swiped == entry.dir.name) 1f else 0f, Motion.swipeActions(), label = "swipe",
                                ).value
                                // selecting, a tap picks it (or lets it go), as an artwork's
                                val stackChosen = entry.dir.name in selected
                                Box(Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null)) {
                                    StackCell(
                                        entry, vm.galleryVersion, chosen = if (selecting) stackChosen else null, wash = dropOnto == entry.dir.name,
                                        modifier = Modifier.fillMaxWidth().graphicsLayer { alpha = faint.value * (1f - SWIPED_FADE * open.coerceIn(0f, 1f)) },
                                        onPlaced = { stackCellAt[entry.dir.name] = it },
                                        onSwipe = { dx, dy -> swipeOpens(dx, dy, selecting)?.let { opens -> swiped = if (opens) entry.dir.name else null } },
                                        onDrag = { touch ->
                                            // its top artwork's picture, lifted, held where the finger is on it
                                            val placed = stackCellAt[entry.dir.name]
                                            val top = entry.artworks.firstOrNull()
                                            if (!selecting && placed != null && top != null) {
                                                val box = with(density) {
                                                    androidx.compose.ui.geometry.Rect(
                                                        placed.center.x - cell.width.toPx() / 2f, placed.top + 39.dp.toPx(),
                                                        placed.center.x + cell.width.toPx() / 2f, placed.top + 39.dp.toPx() + cell.thumb.toPx(),
                                                    )
                                                }
                                                val picture = fitted(box, top)
                                                val held = (touch - picture.topLeft) * Motion.ARTWORK_LIFTED
                                                val w = (picture.width * Motion.ARTWORK_LIFTED).toInt()
                                                val h = (picture.height * Motion.ARTWORK_LIFTED).toInt()
                                                if (io.github.artcraftandroid.procraft.gallery.startStackDrag(view, entry, w, h, android.graphics.Point(held.x.toInt(), held.y.toInt()))) {
                                                    dragging = entry.dir.name
                                                }
                                            }
                                        },
                                        onRename = {
                                            // a tap puts away the actions showing; selecting, it picks the stack
                                            when {
                                                swiped != null -> swiped = null
                                                !selecting -> renamingStack = entry
                                                stackChosen -> selected.remove(entry.dir.name)
                                                else -> selected.add(entry.dir.name)
                                            }
                                        },
                                    ) {
                                        when {
                                            swiped != null -> swiped = null
                                            !selecting -> vm.showStack(entry)
                                            stackChosen -> selected.remove(entry.dir.name)
                                            else -> selected.add(entry.dir.name)
                                        }
                                    }
                                    if (open > 0f) {
                                        // a stack's act on every artwork in it
                                        SwipeActions(
                                            open,
                                            Modifier.align(Alignment.TopCenter).padding(top = 39.dp + cell.thumb / 2 - SwipePillHeight / 2),
                                            onShare = { at -> sharing = GalleryShare(entry.artworks, at, entry.name) },
                                            onDuplicate = {
                                                swiped = null
                                                vm.duplicateStack(entry)
                                            },
                                            onDelete = {
                                                swiped = null
                                                deletingStack = entry
                                            },
                                        )
                                    }
                                }
                                return@items
                            }
                            val a = entry as Artwork
                            val chosen = a.dir.name in selected
                            val view = LocalView.current
                            // swiped open, it fades back and its actions grow in over it
                            val open = androidx.compose.animation.core.animateFloatAsState(
                                if (swiped == a.dir.name) 1f else 0f, Motion.swipeActions(), label = "swipe",
                            ).value
                            // held, its thumbnail shrinks, then lifts (to be dragged), and settles when let go
                            val lift = remember { androidx.compose.animation.core.Animatable(1f) }
                            val cellScope = rememberCoroutineScope()
                            // dragged, it stays behind faint
                            val faint = androidx.compose.animation.core.animateFloatAsState(
                                if (dragging == a.dir.name) DRAGGED_ALPHA else 1f, Motion.artworkLift(), label = "dragged",
                            )
                            // where the cell is in the window, for where the drag picture is held
                            val cellAt = remember { arrayOf(Offset.Zero) }
                            Box(Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null).flyIn(stackFrom, Motion.stackPushMove()).flyOut(stackFrom, leaving, Motion.stackPop())) {
                                // across the whole column, so the thumbnail sits in its middle as a stack's does
                                Column(
                                    Modifier.fillMaxWidth().height(cell.pitch).onGloballyPositioned { cellAt[0] = it.positionInWindow() }.graphicsLayer {
                                        alpha = (1f - SWIPED_FADE * open.coerceIn(0f, 1f)) * faint.value *
                                            (if (opening?.artwork?.dir?.name == a.dir.name) 0f else 1f)
                                    }.pointerInput(a, selecting, chosen) {
                                        // a tap opens it (or picks it), and on its name renames it; swiped left, its
                                        // actions show (right, they go); held and moved, it is dragged: within the
                                        // gallery to move it or stack it, or out to other apps; two fingers spread
                                        // on it open it in Preview
                                        awaitEachGesture {
                                            val down = awaitFirstDown()
                                            // a moment held before it shrinks, so a scroll starting on it leaves it be
                                            val press = cellScope.launch {
                                                kotlinx.coroutines.delay(Motion.ARTWORK_PRESS_DELAY_MS)
                                                lift.animateTo(Motion.ARTWORK_PRESSED, Motion.artworkPress())
                                            }
                                            try {
                                                var up: androidx.compose.ui.input.pointer.PointerInputChange? = null
                                                var moved: Offset? = null
                                                var pinched = false
                                                val held = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                                                    while (up == null && moved == null) {
                                                        val e = awaitPointerEvent()
                                                        if (e.changes.count { it.pressed } >= 2) {
                                                            pinched = true
                                                            break
                                                        }
                                                        val c = e.changes.firstOrNull { it.id == down.id } ?: break
                                                        val d = c.position - down.position
                                                        if (!c.pressed) up = c else if (d.getDistance() > viewConfiguration.touchSlop) moved = d
                                                    }
                                                    false
                                                } ?: true
                                                if (pinched) {
                                                    // the picture comes out of its place and follows the fingers, the
                                                    // gallery darkening behind it; let go, it opens or goes back
                                                    press.cancel()
                                                    val shown = vm.thumbAt[a.dir.name]
                                                    if (selecting || shown == null) return@awaitEachGesture
                                                    val o = PinchOpening(a, shown).also { opening = it }
                                                    var from: Float? = null
                                                    var middle: Offset? = null
                                                    while (true) {
                                                        val e = awaitPointerEvent()
                                                        val fingers = e.changes.filter { it.pressed }
                                                        if (fingers.size < 2) break
                                                        e.changes.forEach { it.consume() }
                                                        val apart = (fingers[0].position - fingers[1].position).getDistance()
                                                        val between = (fingers[0].position + fingers[1].position) / 2f
                                                        val start = from ?: apart.also { from = it }
                                                        val first = middle ?: between.also { middle = it }
                                                        o.scale = (apart / start.coerceAtLeast(1f)).coerceAtLeast(PINCH_LEAST)
                                                        o.moved = between - first
                                                    }
                                                    o.letGo = true
                                                    return@awaitEachGesture
                                                }
                                                val d = moved
                                                if (d != null) {
                                                    swipeOpens(d.x, d.y, selecting)?.let { opens -> swiped = if (opens) a.dir.name else null }
                                                    return@awaitEachGesture
                                                }
                                                if (!held) {
                                                    up?.let {
                                                        it.consume()
                                                        when {
                                                            // a tap puts away the actions showing
                                                            swiped != null -> swiped = null
                                                            !selecting && it.position.y > (39.dp + cell.thumb + 8.dp).toPx() -> renaming = a
                                                            !selecting -> vm.openArtwork(a)
                                                            chosen -> selected.remove(a.dir.name)
                                                            else -> selected.add(a.dir.name)
                                                        }
                                                    }
                                                    return@awaitEachGesture
                                                }
                                                if (selecting) return@awaitEachGesture
                                                view.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS)
                                                cellScope.launch { lift.animateTo(Motion.ARTWORK_LIFTED, Motion.artworkLift()) }
                                                while (true) {
                                                    val c = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                                                    c.consume()
                                                    if (!c.pressed) break
                                                    if ((c.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                                                        // the picture as big as the lifted thumbnail, held where the finger is on it
                                                        val shown = vm.thumbAt[a.dir.name]
                                                        val scale = Motion.ARTWORK_LIFTED / lift.value
                                                        val w = ((shown?.width ?: cell.width.toPx()) * scale).toInt()
                                                        val h = ((shown?.height ?: cell.thumb.toPx()) * scale).toInt()
                                                        val touch = cellAt[0] + c.position - (shown?.topLeft ?: cellAt[0])
                                                        val held = android.graphics.Point((touch.x * scale).toInt(), (touch.y * scale).toInt())
                                                        if (io.github.artcraftandroid.procraft.gallery.startArtworkDrag(view, a, vm.store.root, w, h, held)) dragging = a.dir.name
                                                        break
                                                    }
                                                }
                                            } finally {
                                                press.cancel()
                                                cellScope.launch { lift.animateTo(1f, Motion.artworkDrop()) }
                                            }
                                        }
                                    },
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Box(
                                        Modifier.padding(top = 39.dp).size(cell.width, cell.thumb)
                                            // the box it is fitted in, for the cell it will be once its canvas is turned
                                            .onGloballyPositioned { if (vm.galleryZoom == null) vm.thumbBoxAt[a.dir.name] = it.boundsInWindow() }
                                            .graphicsLayer {
                                                scaleX = lift.value
                                                scaleY = lift.value
                                            },
                                        contentAlignment = Alignment.BottomCenter,
                                    ) {
                                        // where it is, for zooming into it, unless the gallery is zooming itself
                                        Thumbnail(a, vm.galleryVersion, if (selecting) chosen else null, wash = dropOnto == a.dir.name) {
                                            if (vm.galleryZoom == null) vm.thumbAt[a.dir.name] = it
                                        }
                                    }
                                    Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Box(Modifier.requiredSize(7.dp).clip(CircleShape).background(Pc.Accent))
                                        Spacer(Modifier.width(7.dp))
                                        Text(
                                            a.name,
                                            color = Color.White,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Box {
                                            Icon(
                                                PcIcons.More,
                                                contentDescription = "This project's menu",
                                                tint = Pc.GallerySize,
                                                modifier = Modifier.requiredSize(16.dp).clickable { cardMenu = a },
                                            )
                                            DropdownMenu(expanded = cardMenu?.dir?.name == a.dir.name, onDismissRequest = { cardMenu = null }) {
                                                DropdownMenuItem(text = { Text("Rename", color = Pc.GalleryText) }, onClick = { cardMenu = null; renaming = a })
                                                DropdownMenuItem(text = { Text("Duplicate", color = Pc.GalleryText) }, onClick = { cardMenu = null; vm.duplicateArtwork(a) })
                                                DropdownMenuItem(text = { Text("Delete", color = Pc.GalleryText) }, onClick = { cardMenu = null; deleting = a })
                                            }
                                        }
                                    }
                                    Text(
                                        updatedAgo(a.modified),
                                        color = Pc.GallerySize,
                                        fontSize = 10.sp,
                                        modifier = Modifier.fillMaxWidth().padding(start = 14.dp, top = 2.dp),
                                    )
                                }
                                if (open > 0f) {
                                    SwipeActions(
                                        open,
                                        // centred on the thumbnail's frame
                                        Modifier.align(Alignment.TopCenter).padding(top = 39.dp + cell.thumb / 2 - SwipePillHeight / 2),
                                        onShare = { at -> sharing = GalleryShare(listOf(a), at, a.name) },
                                        onDuplicate = {
                                            swiped = null
                                            vm.duplicateArtwork(a)
                                        },
                                        onDelete = {
                                            swiped = null
                                            deleting = a
                                        },
                                    )
                                }
                            }
                        }
                    }
                    }
                }
            }
            }
        }

        if (newCanvas) Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { newCanvas = false } })
        // its Clipboard row follows the system's clipboard while it is open
        LaunchedEffect(newCanvas) { vm.newCanvasListShown(newCanvas) }
        // where the list hangs from: under the card that opened it, its left edge on the card's and
        // the arrow at the card's middle; or, opened from the title row's +, under that row
        val card = createAt.takeIf { newFromCard }
        val cardTop = with(LocalDensity.current) { (card?.top ?: 0f).toDp() }
        val cardBottom = with(LocalDensity.current) { (card?.bottom ?: 0f).toDp() }
        val cardLeft = with(LocalDensity.current) { (card?.left ?: 0f).toDp() }
        val cardCentre = with(LocalDensity.current) { (card?.center?.x ?: 0f).toDp() }
        // nothing of the list goes above the title row: the header and the chips stay uncovered
        val contentTop = 56.5.dp + headerDrop
        val belowY = if (card != null) cardBottom + NewCanvasGap else contentTop
        val aboveY = cardTop - NewCanvasGap - newHeight
        // the bar under the pages: the list ends above it, with a little air, so no row of it is cut
        // off under the tabs and the last one does not crowd them
        val bottomLimit = maxHeight - StudioBarRoom - NewCanvasBarRoom
        // under the card where it fits, over it where that fits and the header stays clear, else under
        val flip = card != null && newHeight > 0.dp && belowY + newHeight > bottomLimit - 6.dp && aboveY >= contentTop
        val newY = if (flip) aboveY else belowY
        // the room the presets have where it hangs, the title and the screen row above them counted out
        val listMax = (((if (flip) cardTop - NewCanvasGap else bottomLimit - 6.dp) - newY) - NewCanvasHead).coerceAtLeast(150.dp)
        val newLeft = (if (card != null) cardLeft else maxWidth - 2.dp - NewCanvasWidth)
            .coerceIn(8.dp, (maxWidth - NewCanvasWidth - 8.dp).coerceAtLeast(8.dp))
        val newArrow = (if (card != null) cardCentre - newLeft else maxWidth - 49.dp - newLeft)
            .coerceIn(30.dp, NewCanvasWidth - 30.dp)
        MenuPresence(newCanvas, androidx.compose.ui.graphics.TransformOrigin(newArrow / NewCanvasWidth, if (flip) 1f else 0f)) { look ->
            NewCanvasPanel(
                Modifier.offset(x = newLeft, y = newY).then(look), arrowX = newArrow, presets = vm.canvasPresets,
                side = if (flip) ArrowSide.BOTTOM else ArrowSide.TOP, onHeight = { newHeight = it }, listMax = listMax,
                // Custom Canvas opens over the list, which is still there when it closes
                onCustom = { vm.openCustomCanvas() },
                onEdit = { vm.openCustomCanvas(it) },
                onDelete = vm::deletePreset,
                onPick = { preset ->
                    newCanvas = false
                    paperFor = { white -> vm.newPresetArtwork(preset, pendingName, white) }
                },
                kinds = vm.plugins.kinds(),
                onKind = { kind, w, h ->
                    newCanvas = false
                    paperFor = { white -> vm.newArtwork(w, h, kind.key, pendingName, white) }
                },
                clipboard = vm.clipboardPicture,
                onClipboard = {
                    newCanvas = false
                    vm.newFromClipboard()
                },
            ) { w, h ->
                newCanvas = false
                paperFor = { white -> vm.newArtwork(w, h, name = pendingName, whitePaper = white) }
            }
        }
        if (moreOpen) Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { moreOpen = false } })
        // under More, kept 4 from the screen's edge: what the title row has no room for
        val morePlace = popoverPlace(250.dp, moreCentre, maxWidth, minRight = 4.dp)
        // Share's formats under Select's Share, or under More when Share is in its list
        val shareCentre = if (fit.buttons.any { it.action == GalleryAction.SHARE }) selectShareCentre(maxWidth) else moreCentre
        MenuPresence(moreOpen, androidx.compose.ui.graphics.TransformOrigin(morePlace.arrowX / 250.dp, 0f)) { look ->
            val place = morePlace
            // the dots' list: what the title row no longer holds as buttons, and the way to the presets
            // (the inline name and Create below is the everyday way to a new project)
            val rows = listOf(
                MoreRow("Select", true) {
                    moreOpen = false
                    selecting = true
                },
                MoreRow("Import", true) {
                    moreOpen = false
                    importFile.launch(arrayOf("*/*"))
                },
                MoreRow("Photo", true) {
                    moreOpen = false
                    photo.launch(androidx.activity.result.PickVisualMediaRequest(androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                MoreRow("New canvas", true) {
                    moreOpen = false
                    pendingName = ""
                    // from the title row's list: the + there, not the home's card
                    newFromCard = false
                    newCanvas = true
                },
                MoreRow("About ProCraft", true) {
                    moreOpen = false
                    about = true
                },
            )
            MoreOptions(Modifier.offset(x = place.left, y = 60.dp + headerDrop).then(look), place.arrowX, rows)
        }
        // Share's formats: beside a swiped artwork's Share, or under Select's
        var shown by remember { mutableStateOf<GalleryShare?>(null) }
        sharing?.let { shown = it }
        if (sharing != null) Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { sharing = null } })
        shown?.let { share ->
            val density = LocalDensity.current.density
            val from = share.from?.let { r -> androidx.compose.ui.geometry.Rect(r.left / density, r.top / density, r.right / density, r.bottom / density) }
            val place = formatsPlace(from, maxWidth, maxHeight, shareCentre)
            MenuPresence(sharing != null, place.origin) { look ->
                // (under Select's Share, down with the title row; beside a swiped artwork, where it is)
                val down = if (from == null) headerDrop else 0.dp
                ImageFormats(Modifier.offset(x = place.left, y = place.top + down).then(look), place.side, place.arrowAt) { format ->
                    sharing = null
                    swiped = null
                    val animated = CanvasViewModel.Animated.entries.firstOrNull { it.title == format }
                    if (animated != null) {
                        share.artworks.firstOrNull()?.let { vm.openForAnimatedExport(it, animated) }
                        if (selecting) endSelecting()
                    } else if (format == "PDF") {
                        pdfFor = share
                    } else {
                        // with the export card; a failure is told, a cancel shares nothing
                        vm.viewModelScope.launch {
                            vm.shareFromGallery(share.artworks, format)?.let { (files, mime) -> offerToShare(vm, context, files, mime) }
                        }
                    }
                }
            }
        }
        PdfQualityAlert(pdfFor != null, onCancel = { pdfFor = null }) { quality ->
            val share = pdfFor ?: return@PdfQualityAlert
            pdfFor = null
            vm.viewModelScope.launch {
                vm.shareFromGallery(share.artworks, "PDF", quality.jpeg, share.group)?.let { (files, mime) -> offerToShare(vm, context, files, mime) }
            }
        }
        // his reference's Projects bar, in the layout and behind nothing: the name and Create, then
        // the search, the order and the archived filter. No header state and no select mode can take
        // the create control away, which is how the studio came to have no way to add a drawing.
        if (tab == TAB_PROJECTS) ProjectsBar(
            name = newName,
            onName = { newName = it },
            onCreate = {
                // the size and the quality choices come first, as they always did; the paper is asked
                // after them, and the canvas opens when he has said which
                pendingName = newName.trim()
                // the gallery's own +: the title row's, not the home's card
                newFromCard = false
                newCanvas = true
            },
            query = query,
            onQuery = { query = it },
            byName = byName,
            onSort = { byName = it },
            modifier = Modifier.align(Alignment.TopCenter).padding(top = headerDrop + 6.dp),
        )
        // the one question a new project asks: white paper or black, then it opens
        paperFor?.let { make ->
            Box(Modifier.fillMaxSize().background(Color(0x99000000)).clickable { paperFor = null })
            Column(
                Modifier.align(Alignment.Center).width(280.dp).clip(RoundedCornerShape(22.dp))
                    .background(Pc.GalleryPopover).padding(20.dp),
            ) {
                Text("Paper", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(14.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PaperChoice("White", Color(0xFFF4F4F4), Color.White) {
                        paperFor = null
                        make(true)
                        pendingName = ""
                        newName = ""
                    }
                    PaperChoice("Black", Color(0xFF101012), Color.White) {
                        paperFor = null
                        make(false)
                        pendingName = ""
                        newName = ""
                    }
                }
            }
        }
        opening?.let { o ->
            PinchOpeningOverlay(o, vm.galleryVersion) { opened ->
                if (opened) {
                    val all = vm.artworks
                    previewFrom = all.indexOfFirst { it.dir.name == o.artwork.dir.name }.coerceAtLeast(0)
                    previewing = all
                }
                opening = null
            }
        }
        previewing?.let { list -> ArtworkPreview(list, vm.galleryVersion, previewFrom, playing = vm.inFront) { previewing = null } }
        // a sheet sliding up over the gallery, and back down
        androidx.compose.animation.AnimatedVisibility(
            vm.customCanvasOpen,
            enter = androidx.compose.animation.slideInVertically(Motion.studioIn()) { it },
            exit = androidx.compose.animation.slideOutVertically(Motion.studioOut()) { it },
        ) { CustomCanvasScreen(vm) { newCanvas = false } }
        // only a slow artwork (a big one) shows it is being opened; a quick one just zooms in
        var slowOpening by remember { mutableStateOf(false) }
        LaunchedEffect(vm.opening) {
            slowOpening = false
            if (vm.opening) {
                delay(SLOW_OPENING_MS)
                slowOpening = true
            }
        }
        if (vm.opening && slowOpening) {
            Box(Modifier.fillMaxSize().background(Color(0x66000000)), contentAlignment = Alignment.Center) {
                Text("Opening…", color = Pc.Text, fontSize = 17.sp)
            }
        }
        vm.message?.let { text ->
            LaunchedEffect(text) {
                delay(3000)
                vm.message = null
            }
        }
        FadingValue(renaming, Motion.renameFade()) { a, shown ->
            RenameArtwork(a, vm.galleryVersion, vm.thumbAt[a.dir.name], closing = renaming == null, shown = shown) { name ->
                if (name != a.name) vm.renameArtwork(a, name)
                renaming = null
            }
        }
        // a stack: its top artwork shown, under the stack's name
        FadingValue(renamingStack, Motion.renameFade()) { st, shown ->
            val top = st.artworks.firstOrNull()
            if (top == null) {
                renamingStack = null
                return@FadingValue
            }
            RenameArtwork(top.copy(name = st.name), vm.galleryVersion, vm.thumbAt[top.dir.name], closing = renamingStack == null, shown = shown) { name ->
                if (name != st.name) vm.renameStack(st, name)
                renamingStack = null
            }
        }
        FadingValue(vm.message, Motion.message()) { text, shown ->
            Text(
                text,
                color = Pc.Text,
                modifier = Modifier.align(Alignment.BottomCenter).graphicsLayer { alpha = shown }.padding(start = 32.dp, end = 32.dp, bottom = StudioBarRoom + 8.dp).clip(RoundedCornerShape(10.dp))
                    .background(Pc.Panel).padding(horizontal = 18.dp, vertical = 12.dp),
            )
        }
        if (cameraRefused) {
            androidx.compose.runtime.LaunchedEffect(cameraRefused) {
                kotlinx.coroutines.delay(5000)
                cameraRefused = false
            }
            Text(
                "Camera not allowed. Turn it on in Settings to scan.",
                color = Pc.Text,
                modifier = Modifier.align(Alignment.BottomEnd).padding(end = 20.dp, bottom = StudioBarRoom + 68.dp)
                    .clip(RoundedCornerShape(10.dp)).background(Pc.Panel).padding(horizontal = 14.dp, vertical = 10.dp),
            )
        }
        // above the bar, at the far end: a shot into a new project. It stands aside while something is
        // open over the corner it sits in - the new-canvas list, the custom canvas sheet, the paper
        // question, the artwork preview - so it can never land on the last row of what is open
        // and it is not there at all on the other pages: the home is the one page it belongs to, so it
        // can never sit on a template, a project or a profile row
        val overTheButton = newCanvas || vm.customCanvasOpen || paperFor != null || previewing != null || tab != TAB_HOME
        if (!overTheButton) Box(
            Modifier.align(Alignment.BottomEnd).padding(end = 20.dp, bottom = StudioBarRoom + 6.dp)
                .shadow(10.dp, CircleShape)
                .size(56.dp).clip(CircleShape).background(HomeAccent)
                .clickable { startScan() },
            contentAlignment = Alignment.Center,
        ) {
            HomeGlyph("scan", Color.White, 26.dp)
        }
        // the bar under every page, with its own room kept clear under them: nothing scrolls behind it
        StudioBar(tab, { goTab(it) }, Modifier.align(Alignment.BottomCenter))
        androidx.compose.animation.AnimatedVisibility(
            about,
            enter = androidx.compose.animation.fadeIn(tween(300)),
            exit = androidx.compose.animation.fadeOut(tween(150)),
        ) {
            AboutApp(
                onRecover = {
                    if (recovery == null) {
                        scope.launch {
                            // the card shows long enough to be read, however quick the search
                            recovery = 0f
                            val pie = launch { androidx.compose.animation.core.animate(0f, 0.95f, animationSpec = tween(RECOVERY_SEARCH_MS)) { v, _ -> recovery = v } }
                            vm.recoverLostArtworks()
                            pie.join()
                            recovered = true
                            kotlinx.coroutines.delay(RECOVERY_DONE_MS)
                            recovery = null
                            recovered = false
                            about = false
                        }
                    }
                },
                onShareLog = { shareLog(context, vm.viewModelScope) { vm.message = LOG_NOT_READY } },
            ) { about = false }
        }
        RecoveryProgress(recovery, recovered)
    }

    // back on the gallery: asked before the app closes
    Alert(
        if (leavingApp) true else null,
        title = { "Leave ProCraft?" },
        message = { "The app closes. Your drawings stay in the gallery." },
        action = "Leave",
        cancel = "Stay",
        destructive = false,
        onCancel = { leavingApp = false },
        onAction = {
            leavingApp = false
            context.activity()?.finish()
        },
    )
    // deleting what Select picked (a stack with its artworks), or one swiped to
    Alert(
        deletingSelected,
        title = { p -> p.deleteTitle },
        message = { p -> p.deleteMessage },
        action = "Delete",
        icon = PcIcons.Trash,
        onCancel = { deletingSelected = null },
        onAction = { p ->
            vm.deleteEntries(p.entries)
            deletingSelected = null
            endSelecting()
        },
    )
    Alert(
        deletingStack,
        title = { st -> "Delete “${st.name}”?" },
        message = { st -> "Its ${st.artworks.size} artworks go with it. This can't be undone." },
        action = "Delete",
        icon = PcIcons.Trash,
        onCancel = { deletingStack = null },
        onAction = { st ->
            vm.deleteStack(st)
            deletingStack = null
        },
    )
    Alert(
        deleting,
        title = { a -> "Delete “${a.name}”?" },
        message = { "This can't be undone." },
        action = "Delete",
        icon = PcIcons.Trash,
        onCancel = { deleting = null },
        onAction = { a ->
            vm.deleteArtwork(a)
            deleting = null
        },
    )
    // an artwork whose opening closed the app last time: opened again only when asked to (it can
    // be shared, duplicated or deleted from the gallery meanwhile); its log (that run's, kept for
    // it) shared from here, with no canvas to open for Help's
    Alert(
        vm.openingEndedApp,
        title = { io.github.artcraftandroid.procraft.core.openingEndedAppTitle() },
        // how that run ended, where Android kept it: short of memory, a crash (the log asked for), or
        // not known (the log asked for too)
        message = { o -> io.github.artcraftandroid.procraft.core.openingEndedAppSaidAfter(o.end) },
        action = "Open Anyway",
        destructive = false,
        extra = "Share Log",
        onExtra = { shareLog(context, vm.viewModelScope) { vm.message = LOG_NOT_READY } },
        onCancel = { vm.openingEndedApp = null },
        onAction = { o ->
            vm.openingEndedApp = null
            vm.openArtwork(o.artwork, anyway = true, then = o.then)
        },
    )
}

/**
 * The studio's title row as his Projects reference draws it: the way out at the left, and at the
 * right the dots that hold what the row no longer shows and the white Share pill. No wordmark and
 * no +: the create control lives in the Projects bar below, where no header state can take it away.
 */
@Composable
private fun StudioHeader(
    stack: String?,
    fit: io.github.artcraftandroid.procraft.core.GalleryHeaderFit,
    backLit: Boolean,
    onBackPlaced: (androidx.compose.ui.geometry.Rect) -> Unit,
    onBack: () -> Unit,
    onDotsPlaced: (Float) -> Unit,
    onMore: () -> Unit,
    canClose: Boolean,
    onClose: () -> Unit,
    canShare: Boolean,
    onShare: () -> Unit,
) {
    Box(Modifier.fillMaxWidth().height(55.dp)) {
        if (stack == null) {
            // the way out of the studio: a round press rather than a word
            Box(
                Modifier.padding(start = 20.dp, top = 10.dp).size(44.dp).clip(CircleShape)
                    .background(if (canClose) Pc.Capsule else Pc.GalleryPopover)
                    .clickable(enabled = canClose, onClick = onClose),
                contentAlignment = Alignment.Center,
            ) { Icon(PcIcons.Cross, contentDescription = "Close", tint = if (canClose) Pc.GalleryTitle else Pc.GallerySize, modifier = Modifier.size(20.dp)) }
        } else {
            // in a stack the same place goes back to the gallery, as the title row always has
            val touch = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
            val density = LocalDensity.current
            val ink = if (heldOf(touch) || backLit) Pc.Accent else Pc.GalleryTitle
            Row(
                Modifier.padding(start = 20.dp, top = 12.dp).height(41.dp).onGloballyPositioned {
                    // a drag takes the way back as the title row's whole height there, from the edge
                    val b = it.boundsInRoot()
                    val pad = with(density) { 12.dp.toPx() to 20.dp.toPx() }
                    onBackPlaced(androidx.compose.ui.geometry.Rect(b.left - pad.second, b.top - pad.first, b.right, b.top - pad.first + with(density) { 55.dp.toPx() }))
                }
                    .clickable(touch, indication = null, onClick = onBack),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.width(40.dp), contentAlignment = Alignment.Center) {
                    Icon(PcIcons.ChevronLeft, contentDescription = "Back", tint = ink, modifier = Modifier.size(28.dp))
                }
                GalleryTitle(stack, ink, fit, Modifier)
            }
        }
        Row(Modifier.align(Alignment.TopEnd).padding(top = 10.dp, end = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            val density = LocalDensity.current
            Box(
                Modifier.size(40.dp).clip(CircleShape).background(Pc.Capsule).clickable(onClick = onMore)
                    .onGloballyPositioned { onDotsPlaced(with(density) { it.boundsInRoot().center.x.toDp().value }) },
                contentAlignment = Alignment.Center,
            ) { Icon(PcIcons.More, contentDescription = "More options", tint = Pc.GalleryTitle, modifier = Modifier.size(20.dp)) }
            Spacer(Modifier.width(12.dp))
            // the pill he drew: white, its word black, dimmed when there is nothing to share
            Box(
                Modifier.height(38.dp).clip(CircleShape).background(if (canShare) Color.White else Color(0xFF2A2A2C))
                    .clickable(enabled = canShare, onClick = onShare).padding(horizontal = 20.dp),
                contentAlignment = Alignment.Center,
            ) { Text("Share", color = if (canShare) Color(0xFF101012) else Pc.GallerySize, fontSize = 15.sp, fontWeight = FontWeight.Bold) }
        }
    }
}

/** The title's name ([text]), on one line at its size shrunk as [fit] says, cut short if even then too long. */
@Composable
private fun GalleryTitle(text: String, ink: Color, fit: io.github.artcraftandroid.procraft.core.GalleryHeaderFit, modifier: Modifier) {
    Text(
        text,
        color = ink,
        fontSize = 36.sp * fit.titleScale,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.widthIn(max = fit.titleRoom.dp).then(modifier),
    )
}

/** A capsule button's face: its name, or, More alone in the capsule, its glyph. */
@Composable
private fun CapsuleLabel(b: io.github.artcraftandroid.procraft.core.GalleryButton, fit: io.github.artcraftandroid.procraft.core.GalleryHeaderFit, ink: Color) {
    if (b.action == GalleryAction.MORE && fit.buttons.size == 1) {
        Icon(PcIcons.More, contentDescription = b.label, tint = ink, modifier = Modifier.size(24.dp))
    } else {
        Text(b.label, color = ink, fontSize = 16.sp)
    }
}

/**
 * Select's title row: upright, Share, Delete and More; on a wide screen Stack, Preview, Share,
 * Duplicate and Delete side by side (in a stack no Stack); in a narrow window More alone, as [fit]
 * lays it out. Each is dimmed until it can act on the [count] picked artworks and stacks (Stack on
 * two or more, [canStack]; More always opens, its rows greyed). Then the blue round button that
 * ends selecting.
 */
@Composable
private fun SelectHeader(
    title: String,
    fit: io.github.artcraftandroid.procraft.core.GalleryHeaderFit,
    titleHeight: Dp,
    count: Int,
    canStack: Boolean,
    onStack: () -> Unit,
    onPreview: () -> Unit,
    onShare: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    onMore: () -> Unit,
    onDone: () -> Unit,
) {
    val any = count > 0
    Box(Modifier.fillMaxWidth().height(55.dp)) {
        Box(Modifier.padding(start = 32.dp, top = 11.dp).size(fit.titleRoom.dp, titleHeight), contentAlignment = Alignment.CenterStart) {
            GalleryTitle(title, Pc.GalleryTitle, fit, Modifier)
        }
        Row(Modifier.align(Alignment.TopEnd).padding(top = 10.dp, end = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.height(45.dp).clip(CircleShape).background(Pc.Capsule).border(1.dp, Pc.CapsuleEdge, CircleShape), verticalAlignment = Alignment.CenterVertically) {
                for (b in fit.buttons) {
                    val (enabled, action) = when (b.action) {
                        GalleryAction.STACK -> canStack to onStack
                        GalleryAction.PREVIEW -> any to onPreview
                        GalleryAction.SHARE -> any to onShare
                        GalleryAction.DUPLICATE -> any to onDuplicate
                        GalleryAction.DELETE -> any to onDelete
                        else -> true to onMore
                    }
                    Box(Modifier.width(b.width.dp).height(45.dp).clickable(enabled = enabled, onClick = action), contentAlignment = Alignment.Center) {
                        CapsuleLabel(b, fit, if (enabled) Pc.GalleryTitle else Pc.GallerySize)
                    }
                }
            }
            Box(Modifier.padding(start = 13.dp).size(44.dp, 45.dp).clip(CircleShape).background(Pc.tinted(Color(0xFF0190FF))).clickable(onClick = onDone), contentAlignment = Alignment.Center) {
                Icon(PcIcons.DoneTick, contentDescription = "Done", tint = Color.White, modifier = Modifier.requiredSize(40.dp))
            }
        }
    }
}

private val RenameBlur = 20.dp

/** Where a renamed artwork rises to: fitted in a 281 x 280 frame 20 from the top, the field 20 under it. */
private val RenameFrameWidth = 281.dp
private val RenameFrameHeight = 280.dp
private val RenameTop = 20.dp
private val RenameArtMargin = 12.dp
private val RenameFieldGap = 20.dp
private val RenameFieldWidth = 262.dp
private val RenameFieldHeight = 38.dp
private val RenameFieldFill = Color(0x14FFFFFF)

/**
 * Renaming an artwork: it rises from its cell ([from], window pixels) to the top middle, enlarged,
 * with its name in a field under it and the keyboard up. Done, or tapped away, it calls [onDone]
 * with the name and fades away ([closing], [shown]).
 */
@Composable
private fun RenameArtwork(a: Artwork, version: Int, from: androidx.compose.ui.geometry.Rect?, closing: Boolean, shown: Float, onDone: (String) -> Unit) {
    // the last one decoded shows while it loads again (an artwork opened or closed, saved meanwhile),
    // so a canvas of another colour never flashes white
    val image by produceState(ThumbnailsShown.get(a.thumbnail.path), a.dir.path, a.modified, version) {
        val decoded = withContext(Dispatchers.IO) { BitmapFactory.decodeFile(a.thumbnail.path)?.asImageBitmap() }
        if (decoded != null) ThumbnailsShown.put(a.thumbnail.path, decoded)
        value = decoded ?: value
    }
    var text by remember(a) { mutableStateOf(androidx.compose.ui.text.input.TextFieldValue(a.name, androidx.compose.ui.text.TextRange(0, a.name.length))) }
    val rise = remember(a) { androidx.compose.animation.core.Animatable(if (from == null) 1f else 0f) }
    LaunchedEffect(a) { rise.animateTo(1f, Motion.renameRise()) }
    val focus = remember { androidx.compose.ui.focus.FocusRequester() }
    LaunchedEffect(a) { focus.requestFocus() }
    var done by remember(a) { mutableStateOf(false) }
    // losing the focus it had (not the lack of it before it is first given) ends the renaming
    var focused by remember(a) { mutableStateOf(false) }
    fun finish() {
        if (done) return
        done = true
        onDone(text.text.trim().ifEmpty { a.name })
    }
    BackHandler(enabled = !closing) { finish() }
    val ratio = a.ratio
    BoxWithConstraints(
        Modifier.fillMaxSize().graphicsLayer { alpha = if (closing) shown else 1f }
            .pointerInput(a) { detectTapGestures { finish() } },
    ) {
        val density = LocalDensity.current
        var origin by remember { mutableStateOf(Offset.Zero) }
        // the art fitted in its frame, centred across the screen
        val (fw, fh) = (RenameFrameWidth - RenameArtMargin * 2) to (RenameFrameHeight - RenameArtMargin * 2)
        val (aw, ah) = if (ratio > fw / fh) fw to fw / ratio else fh * ratio to fh
        val to = with(density) {
            val left = (maxWidth - aw).toPx() / 2f
            val top = (RenameTop + (RenameFrameHeight - ah) / 2).toPx()
            androidx.compose.ui.geometry.Rect(left, top, left + aw.toPx(), top + ah.toPx())
        }
        val start = from?.translate(-origin) ?: to
        Canvas(Modifier.fillMaxSize().onGloballyPositioned { origin = it.positionInWindow() }) {
            val at = androidx.compose.ui.geometry.lerp(start, to, rise.value)
            val corner = 8.dp.toPx()
            val outline = androidx.compose.ui.graphics.Path().apply {
                addRoundRect(androidx.compose.ui.geometry.RoundRect(at, androidx.compose.ui.geometry.CornerRadius(corner)))
            }
            drawPath(outline, Color.White)
            image?.let { img ->
                clipPath(outline) {
                    drawImage(
                        img,
                        dstOffset = IntOffset(at.left.toInt(), at.top.toInt()),
                        dstSize = IntSize(at.width.toInt().coerceAtLeast(1), at.height.toInt().coerceAtLeast(1)),
                        filterQuality = thumbnailFilter(img, at.width, density.density),
                    )
                }
            }
        }
        androidx.compose.foundation.text.BasicTextField(
            value = text,
            onValueChange = { text = it },
            singleLine = true,
            textStyle = androidx.compose.material3.LocalTextStyle.current.copy(color = Pc.Text, fontSize = 17.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center),
            cursorBrush = androidx.compose.ui.graphics.SolidColor(Pc.Accent),
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Done),
            keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { finish() }),
            modifier = Modifier.align(Alignment.TopCenter).padding(top = RenameTop + RenameFrameHeight + RenameFieldGap)
                .size(RenameFieldWidth, RenameFieldHeight).graphicsLayer { alpha = rise.value }
                .clip(RoundedCornerShape(10.dp)).background(RenameFieldFill).focusRequester(focus)
                .onFocusChanged {
                    if (it.isFocused) focused = true else if (focused) finish()
                },
            decorationBox = { field -> Box(Modifier.fillMaxSize().padding(horizontal = 12.dp), contentAlignment = Alignment.Center) { field() } },
        )
    }
}

/** How far a swiped artwork fades back under its actions. */
private const val SWIPED_FADE = 0.64f

/** How faint an artwork's cell stays while it is dragged. */
private const val DRAGGED_ALPHA = 0.3f

/** The blue over an artwork (or stack) a dragged artwork would be stacked with. */
private val DropWash = Color(0x800064DC)

/** How long a dragged artwork rests on a stack (or a stack's way back) before it opens (the gallery): the shared core's. */
private val SPRING_MS = io.github.artcraftandroid.procraft.core.gallerySpringMs()

/** Where the gallery's own drags land: the grid showing (its state, and its place and height in the root), and a stack's way back. */
private class DropPlaces {
    var grid: androidx.compose.foundation.lazy.grid.LazyGridState? = null
    var gridAt = Offset.Zero
    var gridHeight = 0f
    var back: androidx.compose.ui.geometry.Rect? = null
}

/** How near the grid's top or bottom a drag scrolls it, and how far each frame. */
private val DragScrollEdge = 60.dp
private val DragScrollStep = 12.dp

/** Artwork [a]'s picture as it sits in its thumbnail's [box]: fitted, standing on the box's bottom. */
private fun fitted(box: androidx.compose.ui.geometry.Rect, a: Artwork): androidx.compose.ui.geometry.Rect = fittedIn(box, a.ratio)

/** A picture [ratio] wide to its height as it sits in a thumbnail's [box]: fitted, standing on the box's bottom. */
fun fittedIn(box: androidx.compose.ui.geometry.Rect, ratio: Float): androidx.compose.ui.geometry.Rect {
    val w = if (ratio <= box.width / box.height) box.height * ratio else box.width
    val h = w / ratio
    return androidx.compose.ui.geometry.Rect(box.center.x - w / 2f, box.bottom - h, box.center.x + w / 2f, box.bottom)
}

/** Where a drag over the gallery's grid is: the cell it would be stacked onto, or else the slot it would go in. */
private data class DropAt(val onto: String?, val slot: Int)

/**
 * Where point [p] (the grid's pixels) is over [entries] laid out in [grid]: over another's picture
 * (the thumbnail as it sits in its box, or a stack's box) it is that one, when [stacking]; anywhere
 * else the slot between cells it is nearest, before a cell's middle or after it.
 */
private fun dropAt(grid: androidx.compose.foundation.lazy.grid.LazyGridState, entries: List<GalleryEntry>, dragged: String, p: Offset, top: Float, box: androidx.compose.ui.geometry.Size, stacking: Boolean): DropAt? {
    val items = grid.layoutInfo.visibleItemsInfo
    for (info in items) {
        val x = info.offset.x.toFloat()
        val y = info.offset.y.toFloat()
        if (p.x < x || p.x >= x + info.size.width || p.y < y || p.y >= y + info.size.height) continue
        val e = entries.getOrNull(info.index) ?: return null
        val left = x + (info.size.width - box.width) / 2f
        val inBox = androidx.compose.ui.geometry.Rect(left, y + top, left + box.width, y + top + box.height)
        val picture = if (e is Artwork) fitted(inBox, e) else inBox
        if (stacking && e.dir.name != dragged && picture.contains(p)) return DropAt(e.dir.name, info.index)
        return DropAt(null, if (p.x < x + info.size.width / 2f) info.index else info.index + 1)
    }
    // past the last cell: last
    val last = items.lastOrNull() ?: return null
    return if (last.index == entries.size - 1 && (p.y >= last.offset.y + last.size.height || (p.y >= last.offset.y && p.x >= last.offset.x + last.size.width))) DropAt(null, entries.size) else null
}

/**
 * The gallery taking its own drags: let go over another artwork's picture (or a stack's), the
 * dragged artwork is stacked with it ([onOver] names it meanwhile), anywhere else on the grid it
 * goes where it is let go. Near the grid's top or bottom the grid scrolls. An artwork resting on a
 * stack opens it ([onOpen]) and, in a stack, on the way back ([onBackLit] meanwhile) opens the
 * gallery ([onBack]), the drag going on, so it can be put in a stack where it is let go, or taken
 * out of one; let go on the way back at once, it is taken out to the gallery's front ([onTakeOut]).
 */
@Composable
private fun galleryDrop(
    places: DropPlaces,
    entries: List<GalleryEntry>,
    cell: CellSize,
    stacking: Boolean,
    onBack: () -> Unit,
    onOpen: (io.github.artcraftandroid.procraft.gallery.Stack) -> Unit,
    onBackLit: (Boolean) -> Unit,
    onOver: (String?) -> Unit,
    onEnded: () -> Unit,
    onMove: (GalleryEntry, Int) -> Unit,
    onTakeOut: (GalleryEntry) -> Unit,
    onStack: (Artwork, GalleryEntry) -> Unit,
    onFiles: (List<android.net.Uri>) -> Unit,
): Modifier {
    val now = androidx.compose.runtime.rememberUpdatedState(entries)
    val inGallery = androidx.compose.runtime.rememberUpdatedState(stacking)
    val back = androidx.compose.runtime.rememberUpdatedState(onBack)
    val open = androidx.compose.runtime.rememberUpdatedState(onOpen)
    val backLit = androidx.compose.runtime.rememberUpdatedState(onBackLit)
    val over = androidx.compose.runtime.rememberUpdatedState(onOver)
    val ended = androidx.compose.runtime.rememberUpdatedState(onEnded)
    val move = androidx.compose.runtime.rememberUpdatedState(onMove)
    val takeOut = androidx.compose.runtime.rememberUpdatedState(onTakeOut)
    val stack = androidx.compose.runtime.rememberUpdatedState(onStack)
    // files dragged in from another app are imported, as Import's
    val files = androidx.compose.runtime.rememberUpdatedState(onFiles)
    val activity = androidx.compose.ui.platform.LocalContext.current.activity()
    val density = androidx.compose.ui.platform.LocalDensity.current
    val sizes = androidx.compose.runtime.rememberUpdatedState(
        with(density) { Triple(39.dp.toPx(), androidx.compose.ui.geometry.Size(cell.width.toPx(), cell.thumb.toPx()), DragScrollEdge.toPx()) },
    )
    val scope = rememberCoroutineScope()
    // -1 scrolling up, 1 down
    var edge by remember { mutableIntStateOf(0) }
    LaunchedEffect(edge) {
        val step = with(density) { DragScrollStep.toPx() }
        while (edge != 0) {
            places.grid?.scrollBy(edge * step)
            androidx.compose.runtime.withFrameNanos { }
        }
    }
    val target = remember {
        object : androidx.compose.ui.draganddrop.DragAndDropTarget {
            var at: DropAt? = null
            var spring: kotlinx.coroutines.Job? = null

            // what it rests on: "" the way back, else a stack (by folder)
            var springOn: String? = null

            // over the way back out of the stack open
            var onBackNow = false

            fun stopSpring() {
                spring?.cancel()
                spring = null
                springOn = null
                backLit.value(false)
            }

            /** After a moment resting on [on] (the same each time it moves), [then]. */
            fun springOn(on: String, then: () -> Unit) {
                if (springOn == on) return
                stopSpring()
                springOn = on
                backLit.value(on.isEmpty())
                spring = scope.launch {
                    kotlinx.coroutines.delay(SPRING_MS)
                    stopSpring()
                    then()
                }
            }

            fun dragged(e: androidx.compose.ui.draganddrop.DragAndDropEvent) = (e.toAndroidDragEvent().localState as? io.github.artcraftandroid.procraft.gallery.GalleryDrag)?.entry

            fun track(e: androidx.compose.ui.draganddrop.DragAndDropEvent) {
                val d = e.toAndroidDragEvent()
                val entry = dragged(e) ?: return
                val r = Offset(d.x, d.y)
                onBackNow = !inGallery.value && places.back?.contains(r) == true
                if (onBackNow) {
                    at = null
                    edge = 0
                    over.value(null)
                    springOn("") { back.value() }
                    return
                }
                val p = r - places.gridAt
                val (top, box, near) = sizes.value
                edge = when {
                    p.y < near -> -1
                    p.y > places.gridHeight - near -> 1
                    else -> 0
                }
                at = places.grid?.let { dropAt(it, now.value, entry.dir.name, p, top, box, inGallery.value && entry is Artwork) }
                over.value(at?.onto)
                val stack = at?.onto?.let { name -> now.value.firstOrNull { it.dir.name == name } } as? io.github.artcraftandroid.procraft.gallery.Stack
                if (stack != null) springOn(stack.dir.name) { open.value(stack) } else stopSpring()
            }

            override fun onEntered(event: androidx.compose.ui.draganddrop.DragAndDropEvent) = track(event)

            override fun onMoved(event: androidx.compose.ui.draganddrop.DragAndDropEvent) = track(event)

            override fun onExited(event: androidx.compose.ui.draganddrop.DragAndDropEvent) {
                at = null
                onBackNow = false
                edge = 0
                stopSpring()
                over.value(null)
            }

            override fun onDrop(event: androidx.compose.ui.draganddrop.DragAndDropEvent): Boolean {
                val e = dragged(event) ?: run {
                    val uris = event.droppedFiles(activity)
                    if (uris.isNotEmpty()) files.value(uris)
                    return uris.isNotEmpty()
                }
                // let go on the way back before it opened the gallery: out to the gallery's front
                if (onBackNow && !inGallery.value) {
                    takeOut.value(e)
                    return true
                }
                val drop = at ?: return true
                val list = now.value
                val onto = drop.onto?.let { name -> list.firstOrNull { it.dir.name == name } }
                if (onto != null && e is Artwork) {
                    stack.value(e, onto)
                } else {
                    // from a stack it comes in at the slot; from here, the slot counted without it
                    val from = list.indexOfFirst { it.dir.name == e.dir.name }
                    val to = if (from >= 0 && drop.slot > from) drop.slot - 1 else drop.slot
                    if (from < 0 || to != from) move.value(e, to)
                }
                return true
            }

            override fun onEnded(event: androidx.compose.ui.draganddrop.DragAndDropEvent) {
                at = null
                onBackNow = false
                edge = 0
                stopSpring()
                ended.value()
            }
        }
    }
    return Modifier.dragAndDropTarget(
        shouldStartDragAndDrop = { it.toAndroidDragEvent().localState is io.github.artcraftandroid.procraft.gallery.GalleryDrag || it.fromElsewhere() },
        target = target,
    )
}
private val SwipePillWidth = 94.dp
private val SwipePillHeight = 56.dp
private val SwipePillFill get() = if (Pc.light) Color(0xFFF5F5F5) else Color(0xDB1C1C1C)
private val SwipePillInk get() = if (Pc.light) Color(0xFF575757) else Color(0xFFA9A9A9)
private val SwipeDeleteFill = Color(0xFFFE604D)

/**
 * An artwork's actions, Share, Duplicate and Delete, in a row over it: they grow in from the right
 * as it is swiped open ([open], 0..1, springing), and shrink back as it closes.
 */
@Composable
private fun SwipeActions(open: Float, modifier: Modifier, onShare: (androidx.compose.ui.geometry.Rect) -> Unit, onDuplicate: () -> Unit, onDelete: () -> Unit) {
    var shareAt by remember { mutableStateOf(androidx.compose.ui.geometry.Rect.Zero) }
    Row(
        modifier.requiredWidth(SwipePillWidth * 3 + 6.dp).height(SwipePillHeight).graphicsLayer {
            val k = 0.2f + 0.8f * open
            scaleX = k
            scaleY = k
            alpha = open.coerceIn(0f, 1f)
            transformOrigin = androidx.compose.ui.graphics.TransformOrigin(1f, 0.5f)
        },
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        for ((label, delete, action) in listOf(Triple("Share", false, { onShare(shareAt) }), Triple("Duplicate", false, onDuplicate), Triple("Delete", true, onDelete))) {
            Box(
                Modifier.size(SwipePillWidth, SwipePillHeight)
                    .then(if (label == "Share") Modifier.onGloballyPositioned { shareAt = it.boundsInWindow() } else Modifier)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (delete) SwipeDeleteFill else SwipePillFill).clickable(onClick = action),
                contentAlignment = Alignment.Center,
            ) {
                Text(label, color = if (delete) Color.White else SwipePillInk, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
        }
    }
}

/**
 * Artworks to share, the swiped Share button's place (window pixels; none from Select), and what
 * several of them shared as one PDF are named.
 */
private class GalleryShare(val artworks: List<Artwork>, val from: androidx.compose.ui.geometry.Rect?, val group: String)

private val FormatsWidth = 260.dp
private val FormatsTitleHeight = 55.dp
private val FormatsRow = 40.dp
private val FormatsHeight = FormatsTitleHeight + FormatsRow * CanvasViewModel.SHARE_FORMATS.size + (CanvasViewModel.SHARE_FORMATS.size - 1).dp + 10.dp

/** Where Share's formats go: their top left, the arrow's side and place, and where they grow from. */
private class FormatsPlace(val left: Dp, val top: Dp, val side: ArrowSide, val arrowAt: Dp, val origin: androidx.compose.ui.graphics.TransformOrigin)

/** Select's Share button's centre: left of Delete and More, in the capsule 77 from the right. */
private fun selectShareCentre(screenWidth: Dp): Dp = screenWidth - 20.dp - 44.dp - 13.dp - 61.dp - 70.dp - 65.dp / 2

/**
 * Beside a swiped artwork's Share ([from], dp), pointing at it, on its right where they fit and
 * else on its left, kept 2 inside the screen; with no button, under Select's Share, centred on it
 * and 15 below it, kept 4 inside.
 */
private fun formatsPlace(from: androidx.compose.ui.geometry.Rect?, screenWidth: Dp, screenHeight: Dp, selectShare: Dp): FormatsPlace {
    if (from == null) {
        val left = (selectShare - FormatsWidth / 2).coerceIn(4.dp, (screenWidth - 4.dp - FormatsWidth).coerceAtLeast(4.dp))
        return FormatsPlace(left, 69.dp, ArrowSide.NONE, 0.dp, androidx.compose.ui.graphics.TransformOrigin((selectShare - left) / FormatsWidth, 0f))
    }
    val gap = 2.dp
    val centreY = from.center.y.dp
    val top = (centreY - FormatsHeight / 2).coerceIn(2.dp, (screenHeight - 2.dp - FormatsHeight).coerceAtLeast(2.dp))
    val arrowAt = (centreY - top).coerceIn(Pc.PopoverCorner + Pc.ArrowHeight, FormatsHeight - Pc.PopoverCorner - Pc.ArrowHeight)
    val total = FormatsWidth + Pc.ArrowHeight
    val y = arrowAt / FormatsHeight
    // on the side of the pill with more room (right of a pill left of the middle), the other if
    // that side is too narrow
    val roomRight = screenWidth - 2.dp - from.right.dp - gap
    val roomLeft = from.left.dp - gap - 2.dp
    val right = if (roomRight >= roomLeft) roomRight >= total || roomLeft < total else roomLeft < total && roomRight >= total
    return if (right) {
        FormatsPlace(from.right.dp + gap, top, ArrowSide.LEFT, arrowAt, androidx.compose.ui.graphics.TransformOrigin(0f, y))
    } else {
        FormatsPlace((from.left.dp - gap - total).coerceAtLeast(2.dp), top, ArrowSide.RIGHT, arrowAt, androidx.compose.ui.graphics.TransformOrigin(1f, y))
    }
}

/** Share's formats, the animated ones last: a tap on one shares in it. */
@Composable
private fun ImageFormats(modifier: Modifier, side: ArrowSide, arrowAt: Dp, onPick: (String) -> Unit) {
    Popover(FormatsWidth, arrowAt, modifier, fill = Pc.GalleryPopover, side = side) {
        Box(Modifier.height(FormatsTitleHeight).padding(start = 22.dp), contentAlignment = Alignment.CenterStart) {
            Text("Image Format", color = Pc.PanelTitle, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        }
        Column(Modifier.padding(start = 10.dp, end = 10.dp, bottom = 10.dp).clip(RoundedCornerShape(18.dp)).background(Pc.ActionsGroup)) {
            for ((i, format) in CanvasViewModel.SHARE_FORMATS.withIndex()) {
                if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(Pc.ActionsSeparator))
                Box(Modifier.fillMaxWidth().height(FormatsRow).clickable { onPick(format) }.padding(start = 16.dp), contentAlignment = Alignment.CenterStart) {
                    Text(format, color = Pc.PanelTitle, fontSize = 17.sp)
                }
            }
        }
    }
}

/** A row of More's list: its name, whether it can act now (else greyed), and what it does. */
private class MoreRow(val label: String, val enabled: Boolean, val onClick: () -> Unit)

/**
 * More's list, of what the title row has no room for: selecting, Preview, Stack (two or more;
 * none in a stack) and Duplicate, and in a narrow window Share and Delete too; else Import and
 * Photo, and in a narrow window Select too.
 */
@Composable
private fun MoreOptions(modifier: Modifier, arrowX: Dp, rows: List<MoreRow>) {
    Popover(250.dp, arrowX, modifier, fill = Pc.GalleryPopover) {
        Text("More Options", color = Pc.PanelTitle, fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 24.dp, top = 14.dp, bottom = 12.dp))
        Column(Modifier.padding(start = 10.dp, end = 10.dp, bottom = 12.dp).clip(RoundedCornerShape(18.dp)).background(Pc.ActionsGroup)) {
            for ((i, row) in rows.withIndex()) {
                if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(Pc.ActionsSeparator))
                Box(Modifier.fillMaxWidth().height(44.dp).clickable(enabled = row.enabled, onClick = row.onClick).padding(start = 16.dp), contentAlignment = Alignment.CenterStart) {
                    Text(row.label, color = if (row.enabled) Pc.PanelTitle else Pc.ActionsDisabled, fontSize = 17.sp)
                }
            }
        }
    }
}

/**
 * A stack: its newest artwork on two more cards, the name, and how many it holds; a tap opens it.
 * While selecting ([chosen] not null) its top card has an artwork's mark, filled when picked.
 */
@Composable
private fun StackCell(
    s: io.github.artcraftandroid.procraft.gallery.Stack,
    version: Int,
    chosen: Boolean?,
    wash: Boolean,
    modifier: Modifier,
    onPlaced: (androidx.compose.ui.geometry.Rect) -> Unit,
    onSwipe: (Float, Float) -> Unit,
    onDrag: (Offset) -> Unit,
    onRename: () -> Unit,
    onOpen: () -> Unit,
) {
    val top = s.artworks.firstOrNull()
    val cell = LocalCell.current
    val view = LocalView.current
    // where the cell is in the window, for where the drag picture is held
    val cellAt = remember { arrayOf(Offset.Zero) }
    Column(
        modifier.height(cell.pitch).onGloballyPositioned {
            onPlaced(it.boundsInWindow())
            cellAt[0] = it.positionInWindow()
        }.pointerInput(s, chosen) {
            // a tap opens it (on its name, renames it); moved across, it is swiped ([onSwipe], how
            // far across and down); held and moved, it is dragged ([onDrag], with the finger's
            // place in the window)
            awaitEachGesture {
                val down = awaitFirstDown()
                var up: androidx.compose.ui.input.pointer.PointerInputChange? = null
                var moved: Offset? = null
                val held = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                    while (up == null && moved == null) {
                        val c = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        val d = c.position - down.position
                        if (!c.pressed) up = c else if (d.getDistance() > viewConfiguration.touchSlop) moved = d
                    }
                    false
                } ?: true
                moved?.let { d ->
                    onSwipe(d.x, d.y)
                    return@awaitEachGesture
                }
                if (!held) {
                    up?.let {
                        it.consume()
                        if (it.position.y > (39.dp + cell.thumb + 8.dp).toPx()) onRename() else onOpen()
                    }
                    return@awaitEachGesture
                }
                view.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS)
                while (true) {
                    val c = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                    c.consume()
                    if (!c.pressed) break
                    if ((c.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                        onDrag(cellAt[0] + c.position)
                        break
                    }
                }
            }
        },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.padding(top = 39.dp).size(cell.width, cell.thumb), contentAlignment = Alignment.BottomCenter) {
            val cover = top
            if (cover == null) {
                // a project with nothing in it yet: its own cover, so the card is never blank
                DefaultCover(s.dir.name, Modifier.size(cell.width, cell.thumb).clip(RoundedCornerShape(8.dp)))
            } else if (s.artworks.size > 1) {
                // several drawings in the one stack: four of them in a mosaic, as ibis shows what an
                // album holds, so the card says what is inside it and not only what is on top
                Mosaic(s.artworks.take(4), version, chosen, wash, Modifier.size(cell.width, cell.thumb))
            } else {
                Thumbnail(cover, version, chosen, wash = wash)
            }
        }
        Text(s.name, color = if (chosen == true) Color.White else Pc.GalleryText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, modifier = Modifier.padding(top = 12.dp))
        Text("${s.artworks.size} artworks", color = Pc.GallerySize, fontSize = 10.sp)
    }
}

/**
 * A stack's own pictures, four of them in a 2x2, the way ibis shows what an album holds: the card
 * says what is inside it, not only what is on top. Fewer than four drawings leave the rest of the
 * mosaic empty rather than repeating one.
 */
@Composable
private fun Mosaic(artworks: List<Artwork>, version: Int, chosen: Boolean?, wash: Boolean, modifier: Modifier) {
    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier.clip(shape)
            .border(1.5.dp, ThumbRim, shape)
            .background(Color(0xFF101010)),
    ) {
        Column(Modifier.fillMaxSize()) {
            for (row in 0..1) {
                Row(Modifier.weight(1f).fillMaxWidth()) {
                    for (col in 0..1) {
                        MosaicCell(artworks.getOrNull(row * 2 + col), version, Modifier.weight(1f).fillMaxHeight())
                        if (col == 0) Box(Modifier.width(2.dp).fillMaxHeight())
                    }
                }
                if (row == 0) Box(Modifier.height(2.dp).fillMaxWidth())
            }
        }
        // blue while an artwork dragged over it would be stacked with it
        if (wash) Box(Modifier.matchParentSize().background(DropWash))
        if (chosen == true) Box(Modifier.matchParentSize().border(2.dp, Pc.Accent, shape))
    }
}

/** One cell of a mosaic: its drawing's thumbnail, filled to the cell. */
@Composable
private fun MosaicCell(a: Artwork?, version: Int, modifier: Modifier) {
    Box(modifier) {
        if (a == null) return@Box
        val image by produceState(ThumbnailsShown.get(a.thumbnail.path), a.dir.path, a.modified, version) {
            val decoded = withContext(Dispatchers.IO) { BitmapFactory.decodeFile(a.thumbnail.path)?.asImageBitmap() }
            if (decoded != null) ThumbnailsShown.put(a.thumbnail.path, decoded)
            value = decoded ?: value
        }
        image?.let { ThumbnailImage(it, a.name, ContentScale.Crop, smooth = true) }
    }
}

/**
 * An artwork two fingers are spreading open: its thumbnail where it showed (window pixels), how far
 * the fingers have spread it and moved, and whether they have let go.
 */
private class PinchOpening(val artwork: Artwork, val from: androidx.compose.ui.geometry.Rect) {
    var scale by mutableFloatStateOf(1f)
    var moved by mutableStateOf(Offset.Zero)
    var letGo by mutableStateOf(false)
}

/** Pinched in, an artwork being spread open shrinks no further than this. */
private const val PINCH_LEAST = 0.6f

/**
 * An artwork spread open by two fingers ([o]): its picture follows them out of its thumbnail's
 * place, the gallery darkening behind it as it nears the whole screen; let go, it settles fitted
 * over black and [done] is told true (Preview takes over), or, spread too little, back into its
 * place and [done] is told false.
 */
@Composable
private fun PinchOpeningOverlay(o: PinchOpening, version: Int, done: (Boolean) -> Unit) {
    val image by produceState<ImageBitmap?>(null, o.artwork.dir.path, version) {
        value = withContext(Dispatchers.IO) { BitmapFactory.decodeFile(o.artwork.thumbnail.path)?.asImageBitmap() }
    }
    // after the fingers let go: from where they left it (0) to where it settles (1)
    val settle = remember { androidx.compose.animation.core.Animatable(0f) }
    var held by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    var opens by remember { mutableStateOf(false) }
    val density = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val screen = with(density) { androidx.compose.ui.geometry.Size(maxWidth.toPx(), maxHeight.toPx()) }
        val from = o.from
        // fitted to the screen, as Preview shows it
        val fit = minOf(screen.width / from.width, screen.height / from.height)
        val full = androidx.compose.ui.geometry.Rect(
            Offset((screen.width - from.width * fit) / 2f, (screen.height - from.height * fit) / 2f),
            androidx.compose.ui.geometry.Size(from.width * fit, from.height * fit),
        )
        // following the fingers: grown about the thumbnail's middle and moved with them
        val following = androidx.compose.ui.geometry.Rect(
            from.center + o.moved - Offset(from.width * o.scale / 2f, from.height * o.scale / 2f),
            androidx.compose.ui.geometry.Size(from.width * o.scale, from.height * o.scale),
        )
        LaunchedEffect(o.letGo) {
            if (!o.letGo) return@LaunchedEffect
            held = following
            opens = o.scale >= Motion.ARTWORK_PINCH_OPEN
            settle.animateTo(1f, Motion.pinchSettle())
            done(opens)
        }
        val rect = held?.let { start -> androidx.compose.ui.geometry.lerp(start, if (opens) full else from, settle.value) } ?: following
        // how near the whole screen it is: the gallery darkens as far
        val near = ((rect.width - from.width) / (full.width - from.width).coerceAtLeast(1f)).coerceIn(0f, 1f)
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = near }.background(Color.Black))
        Box(
            Modifier.offset { IntOffset(rect.left.roundToInt(), rect.top.roundToInt()) }
                .size(with(density) { rect.width.toDp() }, with(density) { rect.height.toDp() })
                .clip(RoundedCornerShape(8.dp * (1f - near))),
        ) {
            image?.let { ThumbnailImage(it, o.artwork.name, ContentScale.FillBounds) }
        }
    }
}

/**
 * Artworks one at a time over the whole screen, from the one at [start]: the picked ones, or the
 * gallery's from a thumbnail spread open; swiped through, closed by its cross (pinching in doesn't
 * close it, as measured).
 */
@Composable
private fun ArtworkPreview(list: List<Artwork>, version: Int, start: Int, playing: Boolean, onClose: () -> Unit) {
    var index by remember(list, start) { mutableIntStateOf(start) }
    // a tap shows (or hides) the close button and the arrows to the other picked artworks
    var controls by remember { mutableStateOf(false) }
    val a = list.getOrNull(index) ?: return onClose()
    BackHandler(onBack = onClose)
    // the screen's pixels Preview fills
    var box by remember { mutableStateOf(IntSize.Zero) }
    Box(
        Modifier.fillMaxSize().background(Color.Black).onSizeChanged { box = it }.pointerInput(list) {
            var moved = 0f
            detectHorizontalDragGestures(
                onDragStart = { moved = 0f },
                onDragEnd = {
                    if (moved < -60f && index < list.size - 1) index++ else if (moved > 60f && index > 0) index--
                },
            ) { c, dx ->
                c.consume()
                moved += dx
            }
        }.pointerInput(Unit) { detectTapGestures { controls = !controls } },
        contentAlignment = Alignment.Center,
    ) {
        val image by produceState<ImageBitmap?>(null, a.dir.path, version) {
            value = withContext(Dispatchers.IO) { BitmapFactory.decodeFile(a.thumbnail.path)?.asImageBitmap() }
        }
        // the artwork itself, as large as it shows: drawn whole on a thread of its own (the
        // thumbnail, 512 pixels, enlarged till then)
        val sharp by produceState<ImageBitmap?>(null, a.dir.path, version, box) {
            value = null
            if (box.width > 0 && box.height > 0) value = withContext(Dispatchers.Default) { previewPicture(a, box) }
        }
        // an animated artwork plays as its settings say, its thumbnail showing until its frames are read
        val side = androidx.compose.ui.platform.LocalConfiguration.current.let { with(androidx.compose.ui.platform.LocalDensity.current) { maxOf(it.screenWidthDp, it.screenHeightDp).dp.roundToPx() } }
        val played by produceState<PlayedFrames?>(null, a.dir.path, version) {
            value = null
            value = withContext(Dispatchers.Default) { readFrames(a.dir.path, side) }
        }
        var frame by remember(played) { mutableStateOf<ImageBitmap?>(null) }
        // (held while the app is away)
        androidx.compose.runtime.LaunchedEffect(played, playing) {
            val p = played ?: return@LaunchedEffect
            var at = 0u
            var step = 1
            while (playing) {
                frame = p.pictures.getOrNull(p.order.getOrElse(at.toInt()) { 0 })
                kotlinx.coroutines.delay(1000L / p.fps.coerceAtLeast(1))
                // round again, turned back, or (a single pass) staying on its last frame
                val next = io.github.artcraftandroid.procraft.core.animationNextStep(p.playback, p.order.size.toUInt(), at, step) ?: break
                at = next.at
                step = next.step
            }
        }
        // (the thumbnail enlarged smoothly while the artwork is drawn, not in squares)
        (frame ?: sharp ?: image)?.let { ThumbnailImage(it, a.name, ContentScale.Fit, smooth = it === image && previewLoads(a, box)) }
        androidx.compose.animation.AnimatedVisibility(controls, Modifier.fillMaxSize(), enter = androidx.compose.animation.fadeIn(), exit = androidx.compose.animation.fadeOut()) {
            Box(Modifier.fillMaxSize()) {
                // a light disc with a black cross, 41 in from the top right
                Box(
                    Modifier.align(Alignment.TopEnd).offset(x = (-41).dp + 22.dp, y = 22.dp - 22.dp).size(44.dp).clickable(onClick = onClose),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(Modifier.size(23.5.dp).clip(CircleShape).background(PreviewClose), contentAlignment = Alignment.Center) {
                        Icon(PcIcons.Cross, contentDescription = "Close", tint = Color.Black, modifier = Modifier.size(15.dp))
                    }
                }
                PreviewArrow(left = true, Modifier.align(Alignment.CenterStart)) { if (index > 0) index-- }
                PreviewArrow(left = false, Modifier.align(Alignment.CenterEnd)) { if (index < list.size - 1) index++ }
            }
        }
    }
}

/** The gallery thumbnail's longest side (the shared core's project.rs): an artwork shown no larger has its thumbnail to show. */
private const val THUMBNAIL_SIDE = 512u

/** The longest side [a] is drawn at for Preview filling [box] (pixels), turned as it shows. */
private fun previewSide(a: Artwork, box: IntSize): UInt {
    val (w, h) = if (a.turns % 2 != 0) a.height to a.width else a.width to a.height
    return io.github.artcraftandroid.procraft.core.previewSide(w.coerceAtLeast(1).toUInt(), h.coerceAtLeast(1).toUInt(), box.width.toUInt(), box.height.toUInt())
}

/** Whether Preview would draw [a] whole for [box]: it shows larger than its thumbnail. */
private fun previewLoads(a: Artwork, box: IntSize): Boolean = box.width > 0 && box.height > 0 && previewSide(a, box) > THUMBNAIL_SIDE

/**
 * [a] as Preview shows it filling [box] (pixels): the whole picture at a pixel of its own a screen
 * pixel, as its thumbnail is made (the shared core's `artwork_preview_png`), never larger than the
 * screen. None where its thumbnail shows as much, it plays, opening it ended the app before (it
 * isn't opened again unasked), or it can't be drawn. Slow: the artwork is opened whole, then let go.
 */
private fun previewPicture(a: Artwork, box: IntSize): ImageBitmap? {
    val dir = a.dir.path
    if (!previewLoads(a, box)) return null
    if (io.github.artcraftandroid.procraft.core.artworkPlays(dir) || io.github.artcraftandroid.procraft.core.openingEndedApp(dir)) return null
    val png = io.github.artcraftandroid.procraft.core.artworkPreviewPng(dir, previewSide(a, box)) ?: return null
    return BitmapFactory.decodeByteArray(png, 0, png.size)?.asImageBitmap()
}

/** An artwork's frames as read for Preview, and how they play. */
private class PlayedFrames(val pictures: List<ImageBitmap>, val order: List<Int>, val fps: Int, val playback: io.github.artcraftandroid.procraft.core.AnimationPlayback)

/** The most memory (bytes) an animation's frames take in Preview: past it they are smaller. */
private const val PLAYED_MOST = 256e6

/** The frames of the artwork in [dir] if it is animated, at no more than [side] pixels. Slow. */
private fun readFrames(dir: String, side: Int): PlayedFrames? {
    if (!io.github.artcraftandroid.procraft.core.artworkPlays(dir)) return null
    val s = runCatching { io.github.artcraftandroid.procraft.core.CanvasSession.open(dir) }.getOrNull() ?: return null
    try {
        if (s.modelInfo() != null) return readTurntable(s, side)
        val settings = s.animationSettings()?.takeIf { !it.pages } ?: return null
        if (!s.drawWithoutWindow()) return null
        val count = s.animationFrameCount()
        val fit = kotlin.math.sqrt(PLAYED_MOST / 4.0 / count.coerceAtLeast(1u).toDouble()).toInt()
        val pictures = (0u until count).mapNotNull { i ->
            s.animationFrame(i, false, minOf(side, fit).toUInt())?.let { t ->
                val bitmap = CanvasSpace.tag(android.graphics.Bitmap.createBitmap(t.width.toInt(), t.height.toInt(), android.graphics.Bitmap.Config.ARGB_8888))
                bitmap.copyPixelsFromBuffer(java.nio.ByteBuffer.wrap(t.rgba))
                bitmap.asImageBitmap()
            }
        }
        return PlayedFrames(pictures, s.animationPlayOrder().map { it.toInt() }, settings.fps.toInt(), settings.playback)
    } finally {
        s.destroy()
    }
}

/** A model going round, opened in [s], at no more than [side] pixels. */
private fun readTurntable(s: io.github.artcraftandroid.procraft.core.CanvasSession, side: Int): PlayedFrames? {
    if (!s.drawWithoutWindow()) return null
    val count = s.modelPreviewFrames()
    val fit = kotlin.math.sqrt(PLAYED_MOST / 4.0 / count.coerceAtLeast(1u).toDouble()).toInt()
    val pictures = (0u until count).mapNotNull { i ->
        s.modelPreviewPicture(i, minOf(side, fit).toUInt())?.let { t ->
            val bitmap = CanvasSpace.tag(android.graphics.Bitmap.createBitmap(t.width.toInt(), t.height.toInt(), android.graphics.Bitmap.Config.ARGB_8888))
            bitmap.copyPixelsFromBuffer(java.nio.ByteBuffer.wrap(t.rgba))
            bitmap.asImageBitmap()
        }
    }
    return PlayedFrames(pictures, pictures.indices.toList(), s.modelPreviewFps().toInt(), io.github.artcraftandroid.procraft.core.AnimationPlayback.LOOP)
}

private val PreviewClose = Color(0xFFD7D7D7)
private val PreviewArrowInk = Color(0xFFB4B4B4)

/** One of Preview's arrows: a 13.5 x 23.5 chevron 40 in from its side, in a 44 wide touch area. */
@Composable
private fun PreviewArrow(left: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier.padding(start = if (left) 18.dp else 0.dp, end = if (left) 0.dp else 18.dp).size(44.dp, 60.dp).clickable(onClick = onClick)
            .drawBehind {
                // drawn a little larger than the 13.5 x 23.5 it shows (the stroke's edges soften)
                val w = 14.5.dp.toPx()
                val h = 25.5.dp.toPx()
                val stroke = 4.dp.toPx()
                val cx = size.width / 2f
                val tip = if (left) cx - w / 2f + stroke / 2f else cx + w / 2f - stroke / 2f
                val back = if (left) cx + w / 2f - stroke / 2f else cx - w / 2f + stroke / 2f
                val top = size.height / 2f - h / 2f + stroke / 2f
                val bottom = size.height / 2f + h / 2f - stroke / 2f
                val path = androidx.compose.ui.graphics.Path().apply {
                    moveTo(back, top)
                    lineTo(tip, size.height / 2f)
                    lineTo(back, bottom)
                }
                drawPath(path, PreviewArrowInk, style = androidx.compose.ui.graphics.drawscope.Stroke(stroke, join = androidx.compose.ui.graphics.StrokeJoin.Miter))
            },
    )
}

/**
 * How a thumbnail drawn [shown] pixels wide is filtered: at 100% or more (each of its pixels a
 * point or larger) a square of its own colour, as the canvas shows them; smaller, smoothed.
 */
private fun thumbnailFilter(image: ImageBitmap, shown: Float, density: Float) =
    if (shown >= image.width * density * 0.999f) FilterQuality.None else FilterQuality.Low

/** An artwork's thumbnail fitted in its box (or filling it, by [scale]), filtered by [thumbnailFilter] (or [smooth]ly). */
@Composable
private fun ThumbnailImage(image: ImageBitmap, name: String, scale: ContentScale, smooth: Boolean = false) {
    val density = LocalDensity.current.density
    var shown by remember { mutableFloatStateOf(0f) }
    // made again when the filter changes (Image(bitmap) keeps its first)
    val filter = if (smooth) FilterQuality.Low else thumbnailFilter(image, shown, density)
    val painter = remember(image, filter) { androidx.compose.ui.graphics.painter.BitmapPainter(image, filterQuality = filter) }
    Image(
        painter,
        contentDescription = name,
        contentScale = scale,
        modifier = Modifier.fillMaxSize().onSizeChanged {
            // fitted, as wide as the box lets its height
            shown = minOf(it.width.toFloat(), it.height * image.width / image.height.coerceAtLeast(1).toFloat())
        },
    )
}

// as measured: a thumbnail's shadow dropped below it, and the rim round it
private val ThumbShadowDrop = 5.dp
private val ThumbShadow get() = if (Pc.light) Color(0x1D000000) else Color(0x45000000)
private val ThumbRim get() = if (Pc.light) Color(0xFFB0B0B0) else Color(0xFF6E6E6E)

/**
 * The thumbnails last decoded, by file: shown while one loads again. Held to a share of the heap
 * rather than to a count of pictures: a 512 square thumbnail is a megabyte, so the 128 pictures it
 * used to keep could come to 128 MB, and how many are worth keeping depends on the phone.
 */
private val ThumbnailsShown = object : android.util.LruCache<String, ImageBitmap>(
    (Runtime.getRuntime().maxMemory() / 16).coerceIn(16L shl 20, 64L shl 20).toInt(),
) {
    override fun sizeOf(key: String, value: ImageBitmap): Int = value.width * value.height * 4
}

/** Lets go of every thumbnail decoded so far: each is read again from its file as the gallery asks. */
internal fun letGoOfGalleryThumbnails() {
    ThumbnailsShown.evictAll()
}

/**
 * An artwork's thumbnail, as large as fits in its cell's box, with a soft shadow; while selecting,
 * a circle at its top right ([chosen]: filled blue with a tick).
 */
@Composable
private fun Thumbnail(a: Artwork, version: Int, chosen: Boolean? = null, wash: Boolean = false, onPlaced: (androidx.compose.ui.geometry.Rect) -> Unit = {}) {
    // the last one decoded shows while it loads again (an artwork opened or closed, saved meanwhile),
    // so a canvas of another colour never flashes white
    val image by produceState(ThumbnailsShown.get(a.thumbnail.path), a.dir.path, a.modified, version) {
        val decoded = withContext(Dispatchers.IO) { BitmapFactory.decodeFile(a.thumbnail.path)?.asImageBitmap() }
        if (decoded != null) ThumbnailsShown.put(a.thumbnail.path, decoded)
        value = decoded ?: value
    }
    val ratio = a.ratio
    val cell = LocalCell.current
    val tall = ratio <= cell.width / cell.thumb
    Box(
        Modifier.then(if (tall) Modifier.fillMaxHeight() else Modifier.fillMaxWidth())
            .aspectRatio(ratio, matchHeightConstraintsFirst = tall)
            .onGloballyPositioned { onPlaced(it.boundsInWindow()) }
            .drawBehind {
                drawIntoCanvas { canvas ->
                    val shadow = Paint().apply {
                        color = ThumbShadow
                        // a Gaussian 2 across (the blur's radius as the framework takes it)
                        asFrameworkPaint().maskFilter = BlurMaskFilter((2.dp.toPx() - 0.5f) / 0.57735f, BlurMaskFilter.Blur.NORMAL)
                    }
                    val drop = ThumbShadowDrop.toPx()
                    canvas.drawRoundRect(0f, drop, size.width, size.height + drop, 8.dp.toPx(), 8.dp.toPx(), shadow)
                }
            }
            .clip(RoundedCornerShape(8.dp))
            // the card round the artwork is clear with a grey edge: what the drawing leaves empty
            // shows the gallery's black through it, and the picture sits in from the frame
            .border(1.5.dp, ThumbRim, RoundedCornerShape(8.dp))
            .background(if (image == null) Color.White else Color.Transparent)
            .padding(6.dp),
    ) {
        image?.let { ThumbnailImage(it, a.name, ContentScale.FillBounds) }
        // blue while an artwork dragged over it would be stacked with it
        if (wash) Box(Modifier.matchParentSize().background(DropWash))
        // the marks fade in as Select starts, and out as it ends
        FadingValue(chosen, Motion.selectMode()) { chosen, shown ->
            Box(
                Modifier.align(Alignment.TopEnd).padding(top = 12.dp, end = 12.dp).size(14.dp).graphicsLayer { alpha = shown }.clip(CircleShape)
                    // unpicked, a thin light ring
                    .background(if (chosen) Color(0xFF0F7EFD) else Color.Transparent)
                    .then(if (chosen) Modifier else Modifier.border(1.dp, Color(0xFFCCCCCC), CircleShape)),
                contentAlignment = Alignment.Center,
            ) {
                if (chosen) Icon(PcIcons.MenuTick, contentDescription = "Picked", tint = Color.White, modifier = Modifier.size(10.dp))
            }
        }
    }
}

/**
 * The new-canvas list: the screen's size first, and under it, while the system's clipboard holds a
 * picture, Clipboard (an artwork of that picture, its size); then the presets, each with its colour
 * profile and size; a preset row swiped left shows Edit and Delete. Under them, a row for each kind
 * of artwork a plugin on makes, the screen's size.
 */
@Composable
private fun NewCanvasPanel(
    modifier: Modifier,
    arrowX: Dp,
    presets: List<CanvasPreset>,
    side: ArrowSide = ArrowSide.TOP,
    onHeight: (Dp) -> Unit = {},
    listMax: Dp = NewCanvasListMax,
    onCustom: () -> Unit,
    onEdit: (Int) -> Unit,
    onDelete: (Int) -> Unit,
    onPick: (CanvasPreset) -> Unit,
    kinds: List<io.github.artcraftandroid.procraft.core.PluginKind> = emptyList(),
    onKind: (io.github.artcraftandroid.procraft.core.PluginKind, Int, Int) -> Unit = { _, _, _ -> },
    clipboard: io.github.artcraftandroid.procraft.canvas.CanvasViewModel.ClipboardPicture? = null,
    onClipboard: () -> Unit = {},
    onScreenSize: (Int, Int) -> Unit,
) {
    // the screen as it is turned now (2560 x 1600 in landscape, 1600 x 2560 upright)
    val root = LocalView.current.rootView
    val (sw, sh) = root.width.coerceAtLeast(1) to root.height.coerceAtLeast(1)
    // the row swiped open, if one is
    var opened by remember { mutableStateOf<Int?>(null) }
    val density = LocalDensity.current
    Popover(NewCanvasWidth, arrowX, modifier.onSizeChanged { onHeight(with(density) { it.height.toDp() }) }, fill = Pc.LightPanel, corner = 32.dp, side = side) {
        Box(Modifier.fillMaxWidth()) {
            Text(
                "New canvas",
                color = Pc.LightText,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 23.dp, top = 16.dp, bottom = 12.dp),
            )
            // the button that makes a custom canvas
            Box(
                Modifier.align(Alignment.TopEnd).padding(top = 14.dp, end = 13.dp).size(44.dp, 34.dp).clickable(onClick = onCustom),
                contentAlignment = Alignment.Center,
            ) {
            Box(
                Modifier.size(27.dp, 16.dp).drawBehind {
                    drawRoundRect(Pc.LightText, cornerRadius = CornerRadius(4.dp.toPx()))
                    val w = 1.6.dp.toPx()
                    val c = Offset(8.dp.toPx(), size.height / 2f)
                    val arm = 3.6.dp.toPx()
                    drawLine(Pc.LightPanel, c - Offset(arm, 0f), c + Offset(arm, 0f), w, StrokeCap.Round)
                    drawLine(Pc.LightPanel, c - Offset(0f, arm), c + Offset(0f, arm), w, StrokeCap.Round)
                },
            )
            }
        }
        PresetRow("Screen Size", "$sw × ${sh}px", CanvasPreset.P3, Modifier.padding(horizontal = 9.dp).height(36.dp).clip(CircleShape).background(Pc.LightRowStrong)) { onScreenSize(sw, sh) }
        // 1 under it, as tall: the picture on the clipboard, its size and profile
        if (clipboard != null) {
            PresetRow(
                "Clipboard", "${clipboard.width} × ${clipboard.height}px", if (clipboard.p3) CanvasPreset.P3 else CanvasPreset.SRGB,
                Modifier.padding(start = 9.dp, end = 9.dp, top = 1.dp).height(36.dp).clip(CircleShape).background(Pc.LightRowStrong),
                onClipboard,
            )
        }
        // the presets take the room there is, and scroll inside it past that
        Column(
            Modifier.padding(start = 9.dp, end = 9.dp, top = 7.dp, bottom = if (kinds.isEmpty()) 10.dp else 0.dp).heightIn(max = listMax).clip(RoundedCornerShape(24.dp)).background(Pc.LightRow)
                .kineticVerticalScroll(rememberScrollState()),
        ) {
            presets.forEachIndexed { i, p ->
                if (i > 0) Box(Modifier.padding(start = 16.dp).fillMaxWidth().height(1.dp).background(Pc.LightSeparator))
                SwipeRow(
                    p, Modifier.height(38.dp), open = opened == i, onOpen = { opened = if (it) i else null },
                    onEdit = {
                        opened = null
                        onEdit(i)
                    },
                    onDelete = {
                        opened = null
                        onDelete(i)
                    },
                ) {
                    if (opened != null) opened = null else onPick(p)
                }
            }
        }
        // the plugins' kinds of artwork, each the screen's size
        kinds.forEachIndexed { k, kind ->
            val bottom = if (k == kinds.lastIndex) 30.dp else 0.dp
            PresetRow(
                kind.label, "$sw × ${sh}px", CanvasPreset.P3,
                Modifier.padding(start = 9.dp, end = 9.dp, top = 7.dp, bottom = bottom).height(36.dp).clip(CircleShape).background(Pc.LightRowStrong),
            ) { onKind(kind, sw, sh) }
        }
    }
}

// A swiped preset row: how far it slides, and the two buttons it shows
private val SwipeReveal = 159.dp
private val SwipeBehind = Color(0xFFD6D6D6)
private val EditFill = Color(0xFFC6C6C6)
private val EditInk = Color(0xFF575757)
private val DeleteFill = Color(0xFFFE604D)

/** A preset row that slides left under a finger to show Edit and Delete; a tap picks it (or closes it, open). */
@Composable
private fun SwipeRow(p: CanvasPreset, modifier: Modifier, open: Boolean, onOpen: (Boolean) -> Unit, onEdit: () -> Unit, onDelete: () -> Unit, onClick: () -> Unit) {
    val reveal = with(LocalDensity.current) { SwipeReveal.toPx() }
    var dragging by remember { mutableStateOf(false) }
    var dragX by remember { mutableFloatStateOf(0f) }
    val x by animateFloatAsState(if (dragging) dragX else if (open) -reveal else 0f, if (dragging) snap() else Motion.swipeSettle(), label = "swipe")
    Box(modifier.fillMaxWidth()) {
        Row(
            Modifier.matchParentSize().background(SwipeBehind).padding(end = 13.dp),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SwipeButton("Edit", EditFill, EditInk, onEdit)
            Spacer(Modifier.width(3.dp))
            SwipeButton("Delete", DeleteFill, Color.White, onDelete)
        }
        PresetRow(
            p.name, p.label, p.profile,
            Modifier.fillMaxSize().offset { IntOffset(x.roundToInt(), 0) }.background(Pc.LightRow).pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = {
                        dragX = x
                        dragging = true
                    },
                    onDragEnd = {
                        dragging = false
                        onOpen(dragX < -reveal / 2f)
                    },
                    onDragCancel = { dragging = false },
                ) { change, dx ->
                    change.consume()
                    dragX = (dragX + dx).coerceIn(-reveal, 0f)
                }
            },
            onClick,
        )
    }
}

@Composable
private fun SwipeButton(label: String, fill: Color, ink: Color, onClick: () -> Unit) {
    Box(Modifier.size(69.dp, 33.dp).clip(RoundedCornerShape(7.dp)).background(fill).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Text(label, color = ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun PresetRow(name: String, label: String, profile: String, modifier: Modifier, onClick: () -> Unit) {
    Row(modifier.fillMaxWidth().clickable(onClick = onClick).padding(start = 17.dp, end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(name, color = Pc.LightText, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        Chip(CanvasPreset.chip(profile))
        Chip(label, Modifier.padding(start = 4.dp))
    }
}

@Composable
private fun Chip(text: String, modifier: Modifier = Modifier) {
    Box(modifier.height(18.dp).clip(CircleShape).background(Pc.LightChip).padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
        Text(text, color = Pc.LightText, fontSize = 13.sp, maxLines = 1)
    }
}

/**
 * What the app is, over the gallery (blurred and dimmed under it): its icon 300 across, its name,
 * its version; a round button at the top right closes it, as back does. The version held shares the
 * app's log ([onShareLog]): the gallery's way to it with no canvas open, and nothing added to see.
 */
@Composable
private fun AboutApp(onRecover: () -> Unit, onShareLog: () -> Unit, onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    val context = androidx.compose.ui.platform.LocalContext.current
    val version = remember {
        runCatching {
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            "Version ${info.versionName} Build ${androidx.core.content.pm.PackageInfoCompat.getLongVersionCode(info)}"
        }.getOrDefault("")
    }
    Box(Modifier.fillMaxSize().background(AboutVeil).pointerInput(Unit) { awaitEachGesture { awaitFirstDown().consume() } }) {
        Column(Modifier.fillMaxWidth().padding(top = 95.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            // the launcher icon: its field, and its picture drawn at the adaptive icon's full size
            Box(Modifier.size(300.dp).clip(RoundedCornerShape(67.dp)).background(AboutIconField), contentAlignment = Alignment.Center) {
                androidx.compose.foundation.Image(
                    androidx.compose.ui.res.painterResource(io.github.artcraftandroid.procraft.R.drawable.icon_art_foreground),
                    contentDescription = null,
                    modifier = Modifier.requiredSize(450.dp),
                )
            }
            Text("ProCraft", color = Color.White, fontSize = 64.sp, fontWeight = FontWeight.Bold, maxLines = 1, modifier = Modifier.padding(top = 12.dp))
            Text(
                version,
                color = AboutInk,
                fontSize = 13.sp,
                maxLines = 1,
                modifier = Modifier.padding(top = 14.dp).pointerInput(Unit) { detectTapGestures(onLongPress = { onShareLog() }) },
            )
        }
        Box(
            Modifier.align(Alignment.TopCenter).padding(top = AboutButtonTop).size(220.dp, 38.dp).clip(RoundedCornerShape(8.dp))
                .background(AboutButtonFill).clickable(onClick = onRecover),
            contentAlignment = Alignment.Center,
        ) {
            Text("Start Gallery Recovery", color = AboutButtonInk, fontSize = 15.sp, maxLines = 1)
        }
        Box(
            Modifier.align(Alignment.TopEnd).padding(top = 31.dp, end = 31.5.dp).size(22.5.dp).clip(CircleShape).background(AboutClose)
                .clickable(onClick = onClose),
            contentAlignment = Alignment.Center,
        ) {
            androidx.compose.foundation.Canvas(Modifier.size(8.dp)) {
                val w = 1.8.dp.toPx()
                drawLine(AboutCloseInk, androidx.compose.ui.geometry.Offset.Zero, androidx.compose.ui.geometry.Offset(size.width, size.height), w, cap = androidx.compose.ui.graphics.StrokeCap.Round)
                drawLine(AboutCloseInk, androidx.compose.ui.geometry.Offset(size.width, 0f), androidx.compose.ui.geometry.Offset(0f, size.height), w, cap = androidx.compose.ui.graphics.StrokeCap.Round)
            }
        }
    }
}

// as measured: the gallery under a near-black veil, the light round close button
private val AboutVeil = Color(0xD90B0B0B)
private val AboutIconField = Color(0xFF0B0B0C)
private val AboutInk = Color(0xFFBDBDBD)
private val AboutClose = Color(0xFFE3E3E3)
private val AboutCloseInk = Color(0xFF1C1C1C)
// the button 520 under the icon's top, 220 x 38
private val AboutButtonTop = 615.dp
private val AboutButtonFill = Color(0xFF1A1A1A)
private val AboutButtonInk = Color(0xFFC4C4C4)
private const val RECOVERY_SEARCH_MS = 700
private const val RECOVERY_DONE_MS = 900L

/** The Projects bar's height: its two rows and the gaps round them. */
private val ProjectsBarHeight = 104.dp

/** How long ago an artwork was last saved, as his reference shows it: "Updated 2m ago". */
private fun updatedAgo(modified: Long): String {
    val secs = ((System.currentTimeMillis() - modified) / 1000).coerceAtLeast(0)
    val how = when {
        secs < 60 -> "just now"
        secs < 3_600 -> "${secs / 60}m ago"
        secs < 86_400 -> "${secs / 3_600}h ago"
        secs < 604_800 -> "${secs / 86_400}d ago"
        else -> "${secs / 604_800}w ago"
    }
    return "Updated $how"
}

/**
 * The Projects bar: a name and Create, then the search, the order and the archived filter. It is
 * part of the layout rather than of the header, so nothing can take the create control away.
 */
@Composable
private fun ProjectsBar(
    name: String,
    onName: (String) -> Unit,
    onCreate: () -> Unit,
    query: String,
    onQuery: (String) -> Unit,
    byName: Boolean,
    onSort: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val field = Pc.GalleryPopover
    Column(modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // his reference's title, on the name field's own row
            Icon(PcIcons.Folder, contentDescription = null, tint = Pc.GalleryTitle, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(7.dp))
            Text("Projects", color = Pc.GalleryTitle, fontSize = 19.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.width(10.dp))
            androidx.compose.foundation.text.BasicTextField(
                value = name,
                onValueChange = onName,
                singleLine = true,
                textStyle = androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = 13.sp),
                cursorBrush = androidx.compose.ui.graphics.SolidColor(Pc.Accent),
                modifier = Modifier.weight(1f).height(40.dp).clip(RoundedCornerShape(12.dp)).background(field).padding(horizontal = 12.dp),
                decorationBox = { inner ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (name.isEmpty()) Text("New project name\u2026", color = Pc.GallerySize, fontSize = 13.sp)
                        inner()
                    }
                },
            )
            Spacer(Modifier.width(8.dp))
            Box(
                Modifier.height(40.dp).clip(RoundedCornerShape(12.dp)).background(Pc.Accent).clickable(onClick = onCreate).padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center,
            ) { Text("Create", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold) }
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.foundation.text.BasicTextField(
                value = query,
                onValueChange = onQuery,
                singleLine = true,
                textStyle = androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = 12.sp),
                cursorBrush = androidx.compose.ui.graphics.SolidColor(Pc.Accent),
                modifier = Modifier.weight(1f).height(36.dp).clip(RoundedCornerShape(10.dp)).background(field).padding(horizontal = 12.dp),
                decorationBox = { inner ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (query.isEmpty()) Text("Search projects\u2026", color = Pc.GallerySize, fontSize = 12.sp)
                        inner()
                    }
                },
            )
            Spacer(Modifier.width(8.dp))
            Box(
                Modifier.height(36.dp).clip(RoundedCornerShape(10.dp)).background(field).clickable { onSort(!byName) }.padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if (byName) "Name A\u2013Z" else "Recent first", color = Pc.GalleryText, fontSize = 12.sp)
                    Spacer(Modifier.width(6.dp))
                    Icon(PcIcons.ChevronDown, contentDescription = null, tint = Pc.GalleryText, modifier = Modifier.size(14.dp))
                }
            }
            // (Archived is out of the bar until there is an archive behind it: a control that does
            // nothing is worse than one that is not there, and the 30-day trash comes with it)
        }
    }
}

/** One of the two papers a new project can open on: the sheet's own colour, named under it. */
@Composable
private fun androidx.compose.foundation.layout.RowScope.PaperChoice(name: String, paper: Color, ink: Color, onPick: () -> Unit) {
    Column(Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).clickable(onClick = onPick), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth().height(96.dp).clip(RoundedCornerShape(12.dp)).background(paper).border(1.dp, Pc.CapsuleEdge, RoundedCornerShape(12.dp)))
        Text(name, color = ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp))
    }
}

// ---------------------------------------------------------------------------------------------
// The studio's home, page for page from his reference.
// ---------------------------------------------------------------------------------------------

/** The reference's ground: near black, the cards a shade above it, one red for what is picked. */
// The studio's colours: one place that decides them, dark or the light interface's (Prefs), so the
// toggle on Profile changes every page at once: the ground, the cards, the fields, the words, the
// edges and the bar under them.
private val HomeBackground get() = if (Pc.light) Color(0xFFF3F3F5) else Color(0xFF0B0B0C)

/**
 * What a page of the gallery paints behind its content: the light interface's paper, and in the
 * theme nothing at all. The picture is drawn once, filling the window, and every page used to lay
 * its own dark fill over it from the band down; with that fill gone the picture runs behind the
 * header, the search row, the chips and the cards. The page is still readable because the picture
 * is dark where the text sits (its brightest pixel in those rows is 85 of 255) and because the
 * rows of text that are not white on the picture sit on a card, a pill or the capsule of the bar,
 * each with its own fill.
 */
private val PageGround get() = if (Pc.light) HomeBackground else Color.Transparent
private val HomeCard get() = if (Pc.light) Color(0xFFFFFFFF) else Color(0xFF141416)
private val HomeField get() = if (Pc.light) Color(0xFFE9E9EE) else Color(0xFF17171A)
private val HomeAccent = Color(0xFFE8102F)
private val HomeInk get() = if (Pc.light) Color(0xFF16161A) else Color(0xFFF6F6F8)
private val HomeDim get() = if (Pc.light) Color(0xFF6C6C76) else Color(0xFF8A8A93)
private val HomeEdge get() = if (Pc.light) Color(0xFFDFDFE4) else Color(0xFF26262B)
private val HomeBarFill get() = if (Pc.light) Color(0xF7FFFFFF) else Color(0xF2161619)

/** A card's ground that is not a card's own: dimmer than the ground behind it, on either interface. */
private val HomeRecess get() = if (Pc.light) Color(0xFFE4E4EA) else Color(0xFF23232A)

/** The bar under the pages: how tall it is, how far it stands off the bottom, and what a page keeps clear for it. */
private val StudioBarHeight = 74.dp

/** The most the bar is across: past it (a tablet) it stays a width a hand reaches across. */
private val StudioBarWidest = 560.dp
private val StudioBarGap = 14.dp
private val StudioBarRoom = StudioBarHeight + StudioBarGap + 14.dp

/** Room the camera button keeps at the foot of the home's cards, so its last row never sits under it. */
private val CameraRoom = 62.dp

/** The four pages the bar switches between: the home, the projects, the templates and the profile. */
private const val TAB_HOME = 0
private const val TAB_PROJECTS = 1
private const val TAB_TEMPLATES = 2
private const val TAB_PROFILE = 3

/** What the chips over the cards keep: everything, the library's drawings, pictures brought in, or drawn here. */
private const val CHIP_ALL = "all"
private const val CHIP_DESIGN = "design"
private const val CHIP_PHOTO = "photo"
private const val CHIP_DRAWING = "drawing"
private const val CHIP_SCAN = "scan"

/** What a stack is, as its first artwork is. */
private fun kindOf(vm: CanvasViewModel, e: GalleryEntry): String = when (e) {
    is Artwork -> vm.artworkKind(e.dir.path)
    is io.github.artcraftandroid.procraft.gallery.Stack -> e.artworks.firstOrNull()?.let { vm.artworkKind(it.dir.path) } ?: CHIP_DRAWING
}

/** The pages other than Projects, which is the studio as it was. */
@Composable
private fun StudioPage(
    tab: Int,
    vm: CanvasViewModel,
    entries: List<GalleryEntry>,
    version: Int,
    query: String,
    onQuery: (String) -> Unit,
    byName: Boolean,
    onSort: (Boolean) -> Unit,
    chip: String,
    onChip: (String) -> Unit,
    onCreate: () -> Unit,
    onCardAt: (androidx.compose.ui.geometry.Rect) -> Unit,
    onOpen: (Artwork) -> Unit,
    onOpenStack: (io.github.artcraftandroid.procraft.gallery.Stack) -> Unit,
    onRename: (Artwork) -> Unit,
    onDuplicate: (Artwork) -> Unit,
    onDelete: (Artwork) -> Unit,
    onShare: (Artwork) -> Unit,
    onSeeAll: () -> Unit,
    onAbout: () -> Unit,
    onScan: () -> Unit,
) {
    when (tab) {
        TAB_HOME -> HomePage(
            vm, entries, version, query, onQuery, byName, onSort, chip, onChip, onCreate, onCardAt, onOpen, onOpenStack,
            onRename, onDuplicate, onDelete, onShare, onSeeAll, onAbout, onScan,
        )
        TAB_TEMPLATES -> TemplatesPage(vm)
        TAB_PROFILE -> ProfilePage(vm, onAbout)
        else -> Unit
    }
}

/** The home: his reference's top row, search, chips, a card that starts a project and the projects. */
@Composable
private fun HomePage(
    vm: CanvasViewModel,
    entries: List<GalleryEntry>,
    version: Int,
    query: String,
    onQuery: (String) -> Unit,
    byName: Boolean,
    onSort: (Boolean) -> Unit,
    chip: String,
    onChip: (String) -> Unit,
    onCreate: () -> Unit,
    onCardAt: (androidx.compose.ui.geometry.Rect) -> Unit,
    onOpen: (Artwork) -> Unit,
    onOpenStack: (io.github.artcraftandroid.procraft.gallery.Stack) -> Unit,
    onRename: (Artwork) -> Unit,
    onDuplicate: (Artwork) -> Unit,
    onDelete: (Artwork) -> Unit,
    onShare: (Artwork) -> Unit,
    onSeeAll: () -> Unit,
    onAbout: () -> Unit,
    onScan: () -> Unit,
) {
    // what the search and the chip leave, in the order picked
    val shown = remember(entries, query, byName, chip) {
        val q = query.trim()
        val found = entries.filter { e -> (q.isEmpty() || e.name.contains(q, ignoreCase = true)) && (chip == CHIP_ALL || kindOf(vm, e) == chip) }
        if (byName) found.sortedBy { it.name.lowercase() } else found
    }
    val newest = shown.firstOrNull()
    val rest = if (shown.size > 1) shown.drop(1) else emptyList()
    Column(Modifier.fillMaxSize().background(PageGround)) {
        // the row that stays: the mark, the name, and the two round buttons at the far end
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            HomeLogo()
            Spacer(Modifier.width(10.dp))
            Text("ProCraft", color = HomeInk, fontSize = 25.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            Spacer(Modifier.weight(1f))
            Box(Modifier.size(40.dp).clip(CircleShape).clickable(onClick = onSeeAll), contentAlignment = Alignment.Center) {
                Box {
                    HomeGlyph("bell", HomeInk, 24.dp)
                    // the red dot on the bell's shoulder, as his reference has it
                    Box(Modifier.align(Alignment.TopEnd).offset(x = 1.dp, y = (-1).dp).size(8.dp).clip(CircleShape).background(HomeAccent))
                }
            }
            Spacer(Modifier.width(6.dp))
            // the interface's own switch, the last button in the row: a sun in dark (a tap for the
            // light interface), a moon in light (a tap back to dark), the same state the Profile row sets
            Box(
                Modifier.size(40.dp).clip(CircleShape).clickable { vm.changeLightInterface(!vm.lightInterface) },
                contentAlignment = Alignment.Center,
            ) {
                HomeGlyph(if (vm.lightInterface) "moon" else "sun", HomeInk, 24.dp)
            }
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.fillMaxWidth().weight(1f),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = StudioBarRoom + CameraRoom),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                HomeSearchRow(query, onQuery, byName, onSort)
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                HomeChips(chip, onChip)
            }
            // the Scan tab with nothing in it yet: what it will hold, and the way to make the first
            if (chip == CHIP_SCAN && shown.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    ScanEmpty(onScan)
                }
            } else {
                item {
                    CreateProjectCard(Modifier.onGloballyPositioned { onCardAt(it.boundsInRoot()) }) { onCreate() }
                }
            }
            if (newest != null) {
                item(key = "first-" + newest.dir.name) {
                    HomeEntryCard(vm, newest, version, onOpen, onOpenStack, onRename, onDuplicate, onDelete, onShare)
                }
            }
            if (rest.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    HomeSection("Recent Projects", onSeeAll)
                }
                items(rest, key = { it.dir.name }) { e ->
                    HomeEntryCard(vm, e, version, onOpen, onOpenStack, onRename, onDuplicate, onDelete, onShare)
                }
            }
        }
    }
}

/** The search field and the order beside it, as his reference draws them: two pills on one row. */
@Composable
private fun HomeSearchRow(query: String, onQuery: (String) -> Unit, byName: Boolean, onSort: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.weight(1f).height(50.dp).clip(CircleShape).background(HomeField).padding(start = 18.dp, end = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HomeGlyph("search", HomeDim, 21.dp)
            Spacer(Modifier.width(10.dp))
            androidx.compose.foundation.text.BasicTextField(
                value = query,
                onValueChange = onQuery,
                singleLine = true,
                textStyle = androidx.compose.ui.text.TextStyle(color = HomeInk, fontSize = 15.sp),
                cursorBrush = androidx.compose.ui.graphics.SolidColor(HomeAccent),
                modifier = Modifier.weight(1f),
                decorationBox = { inner ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (query.isEmpty()) Text("Search projects\u2026", color = HomeDim, fontSize = 15.sp, maxLines = 1)
                        inner()
                    }
                },
            )
        }
        Spacer(Modifier.width(10.dp))
        Row(
            Modifier.height(50.dp).clip(CircleShape).background(HomeField).clickable { onSort(!byName) }.padding(start = 16.dp, end = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(if (byName) "Name A\u2013Z" else "Recent first", color = HomeInk, fontSize = 14.sp, maxLines = 1)
            Spacer(Modifier.width(7.dp))
            Icon(PcIcons.ChevronDown, contentDescription = null, tint = HomeInk, modifier = Modifier.size(17.dp))
        }
    }
}

/** The chips: everything, and the four kinds of project the app makes. */
@Composable
private fun HomeChips(chip: String, onChip: (String) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(top = 4.dp).horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HomeChip("All", chip == CHIP_ALL) { onChip(CHIP_ALL) }
        HomeChip("Design", chip == CHIP_DESIGN) { onChip(CHIP_DESIGN) }
        HomeChip("Photo", chip == CHIP_PHOTO) { onChip(CHIP_PHOTO) }
        HomeChip("Drawing", chip == CHIP_DRAWING) { onChip(CHIP_DRAWING) }
        HomeChip("Scan", chip == CHIP_SCAN) { onChip(CHIP_SCAN) }
    }
}

@Composable
private fun HomeChip(label: String, on: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.height(40.dp).clip(CircleShape).background(if (on) HomeAccent else HomeField).clickable(onClick = onClick)
            .padding(horizontal = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = if (on) Color.White else HomeInk, fontSize = 14.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal, maxLines = 1)
    }
}

/**
 * The Scan tab with nothing in it yet: the mark, what the tab will hold, and the one way to fill it.
 * Its button goes where the camera button in the corner goes, so the permission is asked for on the
 * tap either way.
 */
@Composable
private fun ScanEmpty(onScan: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(top = 84.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(92.dp).clip(CircleShape).background(HomeField), contentAlignment = Alignment.Center) {
            HomeGlyph("scan", HomeDim, 42.dp)
        }
        Spacer(Modifier.height(26.dp))
        Text("No scans yet", color = HomeInk, fontSize = 23.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Spacer(Modifier.height(10.dp))
        Text(
            "Anything you scan from now on appears here.",
            color = HomeDim, fontSize = 15.sp, maxLines = 2,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
        Box(
            Modifier.height(48.dp).clip(CircleShape).background(HomeAccent).clickable { onScan() }.padding(horizontal = 26.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text("Scan a page", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}

/** The card that starts a project: a dashed frame, a red plus, and the two lines his reference has. */
@Composable
private fun CreateProjectCard(modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.fillMaxWidth().aspectRatio(1.16f).clip(RoundedCornerShape(16.dp)).background(HomeCard).clickable(onClick = onClick)
            .drawBehind {
                val dash = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(7.dp.toPx(), 6.dp.toPx()), 0f)
                drawRoundRect(
                    color = Color(0xFF3A3A40),
                    cornerRadius = CornerRadius(16.dp.toPx()),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.4.dp.toPx(), pathEffect = dash),
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            HomeGlyph("plus", HomeAccent, 38.dp)
            Spacer(Modifier.height(12.dp))
            Text("Create New Project", color = HomeInk, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            Spacer(Modifier.height(4.dp))
            Text("Start from scratch", color = HomeDim, fontSize = 13.sp, maxLines = 1)
        }
    }
}

/** A project as a card: its picture, its name, its dots and when it was last touched. */
@Composable
private fun HomeEntryCard(
    vm: CanvasViewModel,
    e: GalleryEntry,
    version: Int,
    onOpen: (Artwork) -> Unit,
    onOpenStack: (io.github.artcraftandroid.procraft.gallery.Stack) -> Unit,
    onRename: (Artwork) -> Unit,
    onDuplicate: (Artwork) -> Unit,
    onDelete: (Artwork) -> Unit,
    onShare: (Artwork) -> Unit,
) {
    val name = e.name
    val stamp = updatedAgo(e.modified)
    // the dots' list, hung on the card itself so it opens where he pressed
    var menu by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth()) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(1.16f).clip(RoundedCornerShape(16.dp)).background(HomeCard)
                .clickable {
                    when (e) {
                        is Artwork -> onOpen(e)
                        is io.github.artcraftandroid.procraft.gallery.Stack -> onOpenStack(e)
                    }
                },
        ) {
            when (e) {
                is Artwork -> CardPicture(e, version, Modifier.matchParentSize())
                is io.github.artcraftandroid.procraft.gallery.Stack -> Mosaic(e.artworks, version, null, false, Modifier.matchParentSize())
            }
            if (e is io.github.artcraftandroid.procraft.gallery.Stack) {
                // a stack says how many it holds, in the corner its dots would be
                Box(Modifier.align(Alignment.TopEnd).padding(10.dp).clip(CircleShape).background(Color(0xCC101012)).padding(horizontal = 9.dp, vertical = 3.dp)) {
                    Text("${e.artworks.size}", color = HomeInk, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(name, color = HomeInk, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Box(contentAlignment = Alignment.Center) {
                Box(
                    Modifier.size(28.dp).clip(CircleShape).clickable(enabled = e is Artwork) { menu = true },
                    contentAlignment = Alignment.Center,
                ) { Icon(PcIcons.More, contentDescription = "Project options", tint = HomeDim, modifier = Modifier.size(19.dp)) }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    val a = e as? Artwork
                    if (a != null) {
                        DropdownMenuItem(text = { Text("Rename", color = HomeInk) }, onClick = { menu = false; onRename(a) })
                        DropdownMenuItem(text = { Text("Share", color = HomeInk) }, onClick = { menu = false; onShare(a) })
                        DropdownMenuItem(text = { Text("Duplicate", color = HomeInk) }, onClick = { menu = false; onDuplicate(a) })
                        DropdownMenuItem(text = { Text("Delete", color = HomeInk) }, onClick = { menu = false; onDelete(a) })
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 1.dp), verticalAlignment = Alignment.CenterVertically) {
            HomeGlyph("clock", HomeDim, 14.dp)
            Spacer(Modifier.width(6.dp))
            Text(stamp, color = HomeDim, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** An artwork's picture, edge to edge in its card. */
@Composable
private fun CardPicture(a: Artwork, version: Int, modifier: Modifier) {
    val image by produceState(ThumbnailsShown.get(a.thumbnail.path), a.dir.path, a.modified, version) {
        val decoded = withContext(Dispatchers.IO) { BitmapFactory.decodeFile(a.thumbnail.path)?.asImageBitmap() }
        if (decoded != null) ThumbnailsShown.put(a.thumbnail.path, decoded)
        value = decoded ?: value
    }
    val picture = image
    if (picture == null) {
        Box(modifier.background(HomeCard))
    } else {
        androidx.compose.foundation.Image(picture, contentDescription = a.name, contentScale = ContentScale.Crop, modifier = modifier)
    }
}

/** A section's name over the cards, with the red bar his reference puts before it and See all at its end. */
@Composable
private fun HomeSection(title: String, onSeeAll: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(4.dp).height(22.dp).clip(RoundedCornerShape(2.dp)).background(HomeAccent))
        Spacer(Modifier.width(10.dp))
        Text(title, color = HomeInk, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Spacer(Modifier.weight(1f))
        Row(Modifier.clip(CircleShape).clickable(onClick = onSeeAll).padding(start = 8.dp, end = 2.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("See all", color = HomeDim, fontSize = 13.sp, maxLines = 1)
            Icon(PcIcons.ChevronRight, contentDescription = null, tint = HomeDim, modifier = Modifier.size(16.dp))
        }
    }
}

/**
 * His mark: the app icon's whole artwork, its field and its brush together, from the drawable made
 * for the interface (procraft_icon, tools/app-icon/make_icon.py). Not the adaptive icon's
 * foreground: that picture is drawn to be masked by the launcher, so it carries the safe zone's
 * clear margin and, drawn here on its own, a piece of it stood outside the row and was cut. This
 * one is the tile as the launcher shows it with 4% of clear canvas round it, drawn at its box's own
 * size, so it is never clipped, and its dark field carries it on the light page as well as the dark
 * one instead of leaning on the page's colour for its edges.
 */
@Composable
private fun HomeLogo() {
    androidx.compose.foundation.Image(
        androidx.compose.ui.res.painterResource(io.github.artcraftandroid.procraft.R.drawable.procraft_icon),
        contentDescription = null,
        modifier = Modifier.size(30.dp),
    )
}

/** The small marks the reference uses that the app's own set has no glyph for: drawn here, in its weight. */
@Composable
internal fun HomeGlyph(kind: String, tint: Color, box: Dp) {
    androidx.compose.foundation.Canvas(Modifier.size(box)) {
        val side = this.size.minDimension
        val u = side / 24f
        val stroke = androidx.compose.ui.graphics.drawscope.Stroke(
            width = 1.9f * u,
            cap = StrokeCap.Round,
            join = androidx.compose.ui.graphics.StrokeJoin.Round,
        )
        when (kind) {
            "search" -> {
                drawCircle(tint, radius = 6.4f * u, center = Offset(10.4f * u, 10.4f * u), style = stroke)
                drawLine(tint, Offset(15.3f * u, 15.3f * u), Offset(20.4f * u, 20.4f * u), strokeWidth = 1.9f * u, cap = StrokeCap.Round)
            }
            "bell" -> {
                val bell = Path().apply {
                    moveTo(6.2f * u, 17.2f * u)
                    lineTo(17.8f * u, 17.2f * u)
                    lineTo(16.4f * u, 14.9f * u)
                    lineTo(16.4f * u, 10.6f * u)
                    cubicTo(16.4f * u, 7.7f * u, 14.5f * u, 5.6f * u, 12f * u, 5.6f * u)
                    cubicTo(9.5f * u, 5.6f * u, 7.6f * u, 7.7f * u, 7.6f * u, 10.6f * u)
                    lineTo(7.6f * u, 14.9f * u)
                    close()
                }
                drawPath(bell, tint, style = stroke)
                drawLine(tint, Offset(10.3f * u, 19.7f * u), Offset(13.7f * u, 19.7f * u), strokeWidth = 1.9f * u, cap = StrokeCap.Round)
            }
            "gear" -> {
                drawCircle(tint, radius = 4.1f * u, center = Offset(12f * u, 12f * u), style = stroke)
                for (i in 0 until 8) {
                    val a = i * 0.7853982f
                    val cx = kotlin.math.cos(a)
                    val cy = kotlin.math.sin(a)
                    drawLine(
                        tint,
                        Offset((12f + cx * 7.3f) * u, (12f + cy * 7.3f) * u),
                        Offset((12f + cx * 10.1f) * u, (12f + cy * 10.1f) * u),
                        strokeWidth = 1.9f * u,
                        cap = StrokeCap.Round,
                    )
                }
            }
            "sun" -> {
                drawCircle(tint, radius = 4.6f * u, center = Offset(12f * u, 12f * u), style = stroke)
                for (i in 0 until 8) {
                    val a = i * 0.7853982f
                    val cx = kotlin.math.cos(a)
                    val cy = kotlin.math.sin(a)
                    drawLine(
                        tint,
                        Offset((12f + cx * 7.4f) * u, (12f + cy * 7.4f) * u),
                        Offset((12f + cx * 10.2f) * u, (12f + cy * 10.2f) * u),
                        strokeWidth = 1.9f * u,
                        cap = StrokeCap.Round,
                    )
                }
            }
            "moon" -> {
                // a crescent: a disk with a second, deeper disk cut out of it, so both ends meet in a point
                // (the bite's circle reaches past the disk's edge, which is what makes the tips sharp)
                val disk = Path().apply {
                    addOval(androidx.compose.ui.geometry.Rect(Offset(2.8f * u, 2.8f * u), Offset(21.2f * u, 21.2f * u)))
                }
                val bite = Path().apply {
                    addOval(androidx.compose.ui.geometry.Rect(Offset(8f * u, (-2f) * u), Offset(27.2f * u, 17.2f * u)))
                }
                val crescent = Path().apply { op(disk, bite, androidx.compose.ui.graphics.PathOperation.Difference) }
                drawPath(crescent, tint, style = stroke)
            }
            "camera" -> {
                val body = Path().apply {
                    addRoundRect(
                        androidx.compose.ui.geometry.RoundRect(
                            left = 3.2f * u, top = 7.4f * u, right = 20.8f * u, bottom = 19.6f * u,
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(2.6f * u),
                        ),
                    )
                }
                drawPath(body, tint, style = stroke)
                // the raised part over the lens
                drawLine(tint, Offset(9.4f * u, 7.4f * u), Offset(10.6f * u, 4.6f * u), strokeWidth = 1.9f * u, cap = StrokeCap.Round)
                drawLine(tint, Offset(10.6f * u, 4.6f * u), Offset(13.4f * u, 4.6f * u), strokeWidth = 1.9f * u, cap = StrokeCap.Round)
                drawLine(tint, Offset(13.4f * u, 4.6f * u), Offset(14.6f * u, 7.4f * u), strokeWidth = 1.9f * u, cap = StrokeCap.Round)
                drawCircle(tint, radius = 4.1f * u, center = Offset(12f * u, 13.5f * u), style = stroke)
            }
            "scan" -> {
                // a page being taken in: its four corners bracketed, the sheet inside, and the line
                // the scan reads across it
                val corners = listOf(
                    Offset(4.6f, 9.4f) to Offset(4.6f, 4.6f),
                    Offset(4.6f, 4.6f) to Offset(9.4f, 4.6f),
                    Offset(14.6f, 4.6f) to Offset(19.4f, 4.6f),
                    Offset(19.4f, 4.6f) to Offset(19.4f, 9.4f),
                    Offset(19.4f, 14.6f) to Offset(19.4f, 19.4f),
                    Offset(19.4f, 19.4f) to Offset(14.6f, 19.4f),
                    Offset(9.4f, 19.4f) to Offset(4.6f, 19.4f),
                    Offset(4.6f, 19.4f) to Offset(4.6f, 14.6f),
                )
                for ((a, b) in corners) {
                    drawLine(tint, Offset(a.x * u, a.y * u), Offset(b.x * u, b.y * u), strokeWidth = 1.9f * u, cap = StrokeCap.Round)
                }
                drawRoundRect(
                    tint,
                    topLeft = Offset(8.2f * u, 8.2f * u),
                    size = androidx.compose.ui.geometry.Size(7.6f * u, 7.6f * u),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(1.3f * u),
                    style = stroke,
                )
                drawLine(tint, Offset(9.9f * u, 12f * u), Offset(14.1f * u, 12f * u), strokeWidth = 1.5f * u, cap = StrokeCap.Round)
            }
            "plus" -> {
                drawLine(tint, Offset(12f * u, 3.5f * u), Offset(12f * u, 20.5f * u), strokeWidth = 2.6f * u, cap = StrokeCap.Round)
                drawLine(tint, Offset(3.5f * u, 12f * u), Offset(20.5f * u, 12f * u), strokeWidth = 2.6f * u, cap = StrokeCap.Round)
            }
            "clock" -> {
                drawCircle(tint, radius = 8.4f * u, center = Offset(12f * u, 12f * u), style = stroke)
                drawLine(tint, Offset(12f * u, 7.4f * u), Offset(12f * u, 12.2f * u), strokeWidth = 1.7f * u, cap = StrokeCap.Round)
                drawLine(tint, Offset(12f * u, 12.2f * u), Offset(15.4f * u, 14.2f * u), strokeWidth = 1.7f * u, cap = StrokeCap.Round)
            }
            "home" -> {
                val roof = Path().apply {
                    moveTo(4.2f * u, 10.6f * u)
                    lineTo(12f * u, 4.2f * u)
                    lineTo(19.8f * u, 10.6f * u)
                    moveTo(6.6f * u, 12.4f * u)
                    lineTo(6.6f * u, 19.6f * u)
                    lineTo(17.4f * u, 19.6f * u)
                    lineTo(17.4f * u, 12.4f * u)
                }
                drawPath(roof, tint, style = stroke)
            }
        }
    }
}

/** The bar under the pages: four tabs, the one showing in red with a line under it, as his reference has it. */
@Composable
private fun StudioBar(tab: Int, onTab: (Int) -> Unit, modifier: Modifier = Modifier) {
    // a phone's width and under it fills the screen; wider than that (a tablet) it keeps a width a
    // hand can cross and stays in the middle, rather than stretching four tabs to the far corners
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
    Row(
        Modifier.widthIn(max = StudioBarWidest).fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = StudioBarGap).height(StudioBarHeight)
            .clip(RoundedCornerShape(StudioBarHeight / 2f)).background(HomeBarFill)
            .border(1.dp, HomeEdge, RoundedCornerShape(StudioBarHeight / 2f)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StudioTabItem("Home", "home", tab == TAB_HOME, Modifier.weight(1f)) { onTab(TAB_HOME) }
        StudioTabItem("Projects", "projects", tab == TAB_PROJECTS, Modifier.weight(1f)) { onTab(TAB_PROJECTS) }
        StudioTabItem("Templates", "templates", tab == TAB_TEMPLATES, Modifier.weight(1f)) { onTab(TAB_TEMPLATES) }
        StudioTabItem("Profile", "profile", tab == TAB_PROFILE, Modifier.weight(1f)) { onTab(TAB_PROFILE) }
    }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.StudioTabItem(label: String, mark: String, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val ink = if (on) HomeAccent else HomeDim
    Column(modifier.height(StudioBarHeight).clickable(onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        when (mark) {
            "home" -> HomeGlyph("home", ink, 24.dp)
            "projects" -> Icon(PcIcons.Folder, contentDescription = null, tint = ink, modifier = Modifier.size(23.dp))
            "templates" -> Icon(PcIcons.MenuGrid, contentDescription = null, tint = ink, modifier = Modifier.size(22.dp))
            else -> Icon(PcIcons.Person, contentDescription = null, tint = ink, modifier = Modifier.size(23.dp))
        }
        Spacer(Modifier.height(4.dp))
        Text(label, color = ink, fontSize = 11.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal, maxLines = 1)
        Spacer(Modifier.height(4.dp))
        // the line under the tab showing, only under it
        Box(Modifier.width(24.dp).height(2.5.dp).clip(RoundedCornerShape(2.dp)).background(if (on) HomeAccent else Color.Transparent))
    }
}

/** The Templates page: the library the app ships, on its shelves, each one opening as a project to paint on. */
@Composable
private fun TemplatesPage(vm: CanvasViewModel) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val templates = remember(context) { TemplateLibrary.all(context) }
    val shelves = remember(templates) { TemplateLibrary.shelves(templates) }
    var shelf by remember { mutableStateOf(shelves.firstOrNull() ?: "All") }
    // the shelves side by side: the cards slide from one to the next under the finger, the chips
    // follow them and a chip tap moves them, so the two are one state; each shelf keeps its place
    val pager = androidx.compose.foundation.pager.rememberPagerState(pageCount = { shelves.size })
    val shelfGrids = remember { mutableMapOf<String, androidx.compose.foundation.lazy.grid.LazyGridState>() }
    LaunchedEffect(pager.currentPage) {
        shelves.getOrNull(pager.currentPage)?.let { if (it != shelf) shelf = it }
    }
    // the one waiting on Plain or Numbered, and the one being opened
    var choosing by remember { mutableStateOf<StudioTemplate?>(null) }
    var making by remember { mutableStateOf<String?>(null) }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().background(PageGround)) {
            Text("Templates", color = HomeInk, fontSize = 26.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 10.dp))
            Text(
                if (templates.isEmpty()) "The template pack is not in this build yet."
                else "Line art ready to paint over. Tap one and choose plain or numbered.",
                color = HomeDim, fontSize = 13.sp, lineHeight = 18.sp,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 6.dp),
            )
            // the shelves, across, past the edge of the screen when there are more than fit
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 12.dp, start = 20.dp, end = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for (each in shelves) {
                    val on = each == shelf
                    Box(
                        Modifier.clip(CircleShape).background(if (on) HomeAccent else HomeCard)
                            .clickable {
                                shelf = each
                                scope.launch { pager.animateScrollToPage(shelves.indexOf(each)) }
                            }.padding(horizontal = 16.dp, vertical = 9.dp),
                    ) {
                        Text(
                            TemplateLibrary.shelfName(each),
                            color = if (on) Color.White else HomeDim, fontSize = 13.sp,
                            fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                        )
                    }
                }
            }
            // where on the shelves he is, under the chips
            Row(Modifier.fillMaxWidth().padding(top = 9.dp), horizontalArrangement = Arrangement.Center) {
                for (i in shelves.indices) {
                    Box(
                        Modifier.padding(horizontal = 3.dp).size(if (i == pager.currentPage) 7.dp else 5.dp)
                            .clip(CircleShape).background(if (i == pager.currentPage) HomeAccent else HomeDim.copy(alpha = 0.4f)),
                    )
                }
            }
            // two cells on a phone, more across a tablet, so the pages stay a size he can read
            val cells = when {
                androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp >= 1000 -> 5
                androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp >= 760 -> 4
                androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp >= 600 -> 3
                else -> 2
            }
            androidx.compose.foundation.pager.HorizontalPager(
                state = pager,
                modifier = Modifier.fillMaxWidth().weight(1f),
                key = { page -> shelves.getOrNull(page) ?: page.toString() },
            ) { page ->
            val each = shelves.getOrNull(page) ?: return@HorizontalPager
            val shown = if (each == "All") templates else templates.filter { it.category == each }
            LazyVerticalGrid(
                state = shelfGrids.getOrPut(each) { androidx.compose.foundation.lazy.grid.LazyGridState() },
                columns = GridCells.Fixed(cells),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = StudioBarRoom),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                items(shown, key = { it.file }) { t ->
                    Column(Modifier.fillMaxWidth()) {
                        Box(
                            // the sheet is white, as the artwork is: what he sees is what the layer is
                            Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(16.dp)).background(Color.White)
                                .clickable(enabled = making == null) { choosing = t },
                            contentAlignment = Alignment.Center,
                        ) {
                            val thumb = remember(t.file) { TemplateLibrary.thumb(context, t) }
                            if (thumb != null) {
                                androidx.compose.foundation.Image(
                                    bitmap = thumb.asImageBitmap(),
                                    contentDescription = t.name,
                                    contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                            if (making == t.file) {
                                Box(Modifier.fillMaxSize().background(Color(0x99000000)), contentAlignment = Alignment.Center) {
                                    Text("Opening\u2026", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                        Text(t.name, color = HomeInk, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 9.dp))
                    }
                }
            }
            }
        }
        // plain, numbered or neon: a style that is not built says so rather than opening something broken
        choosing?.let { t ->
            Box(
                Modifier.fillMaxSize().background(Color(0x99000000)).clickable { choosing = null },
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    Modifier.padding(24.dp).fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(HomeCard).padding(20.dp)
                        .clickable { },
                ) {
                    Text(t.name, color = HomeInk, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("How do you want to paint it?", color = HomeDim, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp, bottom = 10.dp))
                    // the colour the template's lines are drawn in, kept for the next template: plain
                    // and numbered keep the template's own lines, so it is their colour; neon draws its
                    // own from its ramp, so it takes none
                    Row(
                        Modifier.fillMaxWidth().padding(bottom = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text("Line colour", color = HomeDim, fontSize = 12.sp, modifier = Modifier.weight(1f))
                        // a colour is a filled disc; None is an empty one with a slash through it, so the
                        // outline can be switched off as well as coloured
                        for ((rgb, name) in io.github.artcraftandroid.procraft.canvas.LineColour.swatches) {
                            val none = rgb == io.github.artcraftandroid.procraft.canvas.LineColour.NONE
                            Box(
                                Modifier.size(22.dp).clip(CircleShape)
                                    .background(if (none) HomeCard else Color(0xFF000000.toInt() or rgb))
                                    .then(
                                        if (vm.lineColour == rgb) Modifier.border(2.dp, HomeAccent, CircleShape)
                                        else Modifier.border(1.dp, HomeRecess, CircleShape)
                                    )
                                    .clickable { vm.pickLineColour(rgb) },
                            ) {
                                if (none) {
                                    Canvas(Modifier.fillMaxSize()) {
                                        drawLine(
                                            HomeDim,
                                            Offset(size.width * 0.24f, size.height * 0.76f),
                                            Offset(size.width * 0.76f, size.height * 0.24f),
                                            strokeWidth = 1.4.dp.toPx(),
                                            cap = StrokeCap.Round,
                                        )
                                    }
                                }
                            }
                        }
                    }
                    TemplateChoice("Plain", "Opens as it is: paint over the lines.", true) {
                        choosing = null
                        making = t.file
                        scope.launch {
                            val picture = withContext(Dispatchers.IO) { TemplateLibrary.picture(context, t) }
                            if (picture != null) vm.newFromBitmap(picture, t.name)
                            making = null
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    TemplateChoice("Numbered", "Colour by numbers: ${io.github.artcraftandroid.procraft.canvas.Numbering.palette.size} colours, numbered areas to fill.", true) {
                        choosing = null
                        making = t.file
                        scope.launch {
                            val picture = withContext(Dispatchers.IO) { TemplateLibrary.picture(context, t) }
                            if (picture != null) vm.newNumberedFromBitmap(picture, t.name)
                            making = null
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    TemplateChoice("Neon", "Lit lines on black paper: every shape fills from one colour ramp. No numbers.", true) {
                        choosing = null
                        making = t.file
                        scope.launch {
                            val picture = withContext(Dispatchers.IO) { TemplateLibrary.picture(context, t) }
                            if (picture != null) vm.newNeonFromBitmap(picture, t.name)
                            making = null
                        }
                    }
                }
            }
        }
    }
}

/** One of the two ways to open a template: its name, what it does, and dimmed while it cannot be taken. */
@Composable
private fun TemplateChoice(title: String, note: String, ready: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(if (ready) HomeAccent else HomeRecess)
            .clickable(enabled = ready, onClick = onClick).padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = if (ready) Color.White else HomeDim, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text(note, color = if (ready) Color(0xE6FFFFFF) else HomeDim, fontSize = 12.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 2.dp))
        }
        if (!ready) {
            Text("Soon", color = HomeDim, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

/** The Profile page: the settings that are real, not a place held open. */
@Composable
private fun ProfilePage(vm: CanvasViewModel, onAbout: () -> Unit) {
    Column(
        Modifier.fillMaxSize().background(PageGround).padding(horizontal = 20.dp)
            .verticalScroll(rememberScrollState()),
    ) {
        Text("Profile", color = HomeInk, fontSize = 26.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 10.dp))
        Spacer(Modifier.height(18.dp))
        ProfileRow("Light interface", if (vm.lightInterface) "Pale panels, dark text" else "Dark panels, pale text", vm.lightInterface) {
            vm.changeLightInterface(!vm.lightInterface)
        }
        Spacer(Modifier.height(12.dp))
        ProfileRow("About ProCraft", "Version, recovery and the log", null, onAbout)
        Spacer(Modifier.height(12.dp))
        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(HomeCard).padding(16.dp)) {
            Column {
                Text("Projects", color = HomeInk, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                Text("${vm.galleryEntries.size} in the studio", color = HomeDim, fontSize = 13.sp)
            }
        }
        Spacer(Modifier.height(StudioBarRoom))
    }
}

/** One of the profile's rows: its name, what it does, and a switch where it is something that is on or off. */
@Composable
private fun ProfileRow(title: String, note: String, on: Boolean?, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(HomeCard).clickable(onClick = onClick).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = HomeInk, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(3.dp))
            Text(note, color = HomeDim, fontSize = 12.sp)
        }
        if (on != null) {
            val slide by androidx.compose.animation.core.animateDpAsState(if (on) 20.dp else 0.dp, tween(160), label = "switch")
            Box(
                Modifier.width(46.dp).height(26.dp).clip(CircleShape).background(if (on) HomeAccent else if (Pc.light) Color(0xFFCFCFD8) else Color(0xFF2A2A30)).padding(3.dp),
            ) {
                Box(Modifier.offset(x = slide).size(20.dp).clip(CircleShape).background(Color.White))
            }
        } else {
            Icon(PcIcons.ChevronRight, contentDescription = null, tint = HomeDim, modifier = Modifier.size(18.dp))
        }
    }
}

