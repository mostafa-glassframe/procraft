package io.github.artcraftandroid.procraft.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.artcraftandroid.procraft.core.InterfacePart

/** Interface colours and sizes. Sizes in dp equal the measured points. */
object Pc {
    /** The light interface (Prefs) is on: panels and bars go light grey with dark text. */
    var light by mutableStateOf(false)

    /**
     * The canvas under the panels is light. Panels follow the canvas rather than the phone's own
     * theme: dark glass over white paper can only read grey, so over light paper they are drawn
     * pale with dark ink, and over a dark canvas dark with light ink, as glass does.
     */
    var canvasPale by mutableStateOf(false)

    /** A panel's colour: the pale one where the canvas under it is light (or the light interface is on). */
    private fun panelPick(dark: Long, light: Long) = Color(if (canvasPale || this.light) light else dark)

    /** A colour for the interface as it is now: [dark], or [light] when the light interface is on. */
    private fun pick(dark: Long, light: Long) = Color(if (this.light) light else dark)

    // grey, not near-black: he asked for a grey surface with pure white on it
    val Panel: Color get() = panelPick(0xF73A3A3C, 0xF7E6E6E6)
    val Row: Color get() = panelPick(0xFF303030, 0xFFD8D8D8)

    /** A plugin has the colour panel's Classic show a triangle in place of its square. */
    var colourTriangle by mutableStateOf(false)

    /** A plugin has the colour panel's sliders step one unit at a tap on either end. */
    var colourSteps by mutableStateOf(false)

    /** A plugin has the colour panel's swatch show the colour as the panel opened beside the colour now. */
    var colourBefore by mutableStateOf(false)

    /** A picker plugin's Classic square, while one is on: its picture, and where touches land and the knob sits. */
    var picker by mutableStateOf<ClassicPicker?>(null)

    /** How big each part of the interface shows next to the rest of it, as a plugin says (1: as the rest), in [InterfacePart]'s order. */
    var partScales by mutableStateOf(List(InterfacePart.entries.size) { 1f })

    /**
     * How much bigger the whole interface is on this window: 1 on a phone, up to 1.5 on a tablet. Set
     * by the canvas screen from the window's own size, so the bars, the panels and their words are
     * not a phone's sizes on a big screen.
     */
    var chrome by mutableStateOf(1f)

    /** How big [part] shows next to the rest of the interface, on a window this size. */
    fun partScale(part: InterfacePart): Float = partScales.getOrElse(part.ordinal) { 1f } * chrome

    /**
     * How far the top bar's buttons sit below the window's top to clear a cutout over them (a
     * camera's: see [Cutouts]); its glass reaches up over the cutout. Set by the canvas screen.
     */
    var barDrop by mutableStateOf(0.dp)

    /**
     * How far in from its edge the side bar stands to clear a cutout beside it (see [Cutouts]). Set
     * by the canvas screen.
     */
    var sideBarShift by mutableStateOf(0.dp)

    /** How far down the top bar reaches, as it shows: what hangs from it hangs from there. */
    val barShown: Dp get() = barDrop + BarHeight * partScale(InterfacePart.TOP_BAR)

    /** How far in from its edge the side bar reaches, as it shows: what keeps clear of it keeps clear of that. */
    val sideBarShown: Dp get() = sideBarShift + SideBarWidth * partScale(InterfacePart.SIDE_BAR)

    /** A plugin has the floating colour window show Classic's picker alone: no title or mode icons. */
    var floatingPickerOnly by mutableStateOf(false)

    /** Plugins' menus with choices for Classic's corner, while any has: a button there opens them. */
    var classicMenu by mutableStateOf<ClassicMenu?>(null)

    /** The panels a plugin lets be torn off into windows of their own. */
    var floatingPanels by mutableStateOf(emptySet<io.github.artcraftandroid.procraft.core.FloatingPanel>())

    /** The notices that show, as the plugins say: one of something done may not; one of something gone wrong always does. */
    var noticesShown by mutableStateOf(io.github.artcraftandroid.procraft.core.NoticeKind.entries.toSet())

    /** The accent a plugin gives the interface, if one does: drawn in place of the interface's blues. */
    var accentGiven by mutableStateOf<Color?>(null)

    /** [blue], one of the interface's own blues, or the accent a plugin gives in its place (its alpha kept). */
    fun tinted(blue: Color): Color = accentGiven?.copy(alpha = blue.alpha) ?: blue

    /** The accent [plugins] give, if any. */
    fun accentOf(plugins: io.github.artcraftandroid.procraft.core.Plugins): Color? =
        plugins.accentColour()?.let { Color(0xFF000000L or it.toLong()) }

    val RowSelected: Color get() = Accent
    /**
     * The interface's one accent: dark red, everywhere an accent is needed. It carries white text
     * (6.5:1) and stands off black (3.2:1) and off a white canvas.
     */
    val Accent: Color get() = tinted(Color(0xFFB02A2A))
    val Text: Color get() = pick(0xFFFFFFFF, 0xFF222222)
    val TextDim: Color get() = pick(0x99FFFFFF, 0x99000000)
    val Disabled: Color get() = pick(0x4DFFFFFF, 0x4D000000)
    val Divider: Color get() = panelPick(0x26FFFFFF, 0x1F000000)
    val Surround = Color(0xFF1C1C1C)

    // the bar across the top of the canvas
    /** Translucent: #333333 over white, as the bar measures. */
    // light, see-through enough to read 226 over the light surround and 235 over white
    val Bar: Color get() = pick(0xE61C1C1C, 0xCFE6E6E6)
    /** The bar's glass, from its top (where the light catches it) down to its bottom. */
    val BarGlassTop: Color get() = pick(0xE63E3E44, 0xD9F4F4F6)
    val BarGlassBottom: Color get() = pick(0xE638383E, 0xE6E2E2E6)
    /** The hairline round the glass, and the light along its top edge. */
    val BarGlassEdge: Color get() = pick(0x33FFFFFF, 0x66FFFFFF)
    val BarGlassLight: Color get() = pick(0x2EFFFFFF, 0x80FFFFFF)
    /** The shadow the glass casts on the canvas under it. */
    val BarGlassShadow: Color get() = pick(0x66000000, 0x2E000000)
    /** How far the bar's glass floats in from the window's edges, and from its own top and bottom. */
    // the bar's corners: a real radius rather than a capsule, which is what read as the 2013 toolbar
    val BarCornerRadius = 16.dp
    val BarFloat = 9.dp
    val BarFloatY = 5.dp
    val BarText: Color get() = pick(0xFFAAAAAA, 0xFF3B3B3B)
    val BarGlyph: Color get() = pick(0xFFEFEFEF, 0xFF2A2A2A)
    val BarGlyphSelected: Color get() = Accent
    val ActionDisc: Color get() = pick(0xFF141414, 0xFFEDEDED)
    val ActionGlyph: Color get() = pick(0xFF969696, 0xFF646464)
    val ColorRing: Color get() = pick(0xFF969696, 0xFF696969)
    // a bar button is a tile: a dark square the glyph sits in, lit red along its lower edge, so the
    // glyph is white on black wherever the bar's glass is (Google's Material Symbols inside it)
    val BarTile = Color(0xFF17171A)
    val BarTileEdge: Color get() = pick(0x40FFFFFF, 0x40000000)
    val BarTileGlow: Color get() = Accent
    val BarTileGlyph = Color(0xFFF4F4F6)
    val BarTileSize = 36.dp
    val BarTileGlyphSize = 22.dp

    val BarHeight = 54.dp
    val BarMargin = 40.dp
    val BarButtonWidth = 42.dp

    /** The bar's own slot for its divide and its arrow: half of it empty, the divide, 9dp, the
     *  arrow's 30dp. The buttons are fitted around it, so the arrow owns real room in the row and
     *  cannot be drawn over a button (the sheet puts the arrow 25dp right of the divide). */
    val BarArrowSlot = 80.dp
    val BarButtonHeight = 38.dp

    /**
     * How tall a bar button's touch area is: the bar is 50, so a 48 touch area fits inside it and the
     * tile drawn in it (32) does not move. Its width stays the fitted button width: ten buttons at 48
     * wide would need 480 plus the arrow's slot, more than a phone's window.
     */
    val BarTouchHeight = 48.dp
    val GalleryWidth = 58.dp
    val ActionDiscSize = 32.dp
    val ColorDot = 28.dp

    // the panels hanging from the top bar
    val PopoverFill: Color get() = panelPick(0xFF383838, 0xFFE6E6E6)
    /** A panel's own material over the canvas: what is behind it shows through, blurred. */
    val PopoverFrost: Color get() = if (canvasPale) Color(0xD9F2F2F4) else pick(0xF23A3A3C, 0xFFE6E6E6)
    /**
     * The gallery's popovers: their glass as it shows over the gallery's dark (nothing blurs what
     * is behind them there, and unblurred it shows through too sharply).
     */
    val GalleryPopover: Color get() = pick(0xFF212121, 0xFFE6E6E6)
    val PopoverShadow: Color get() = pick(0x38000000, 0x24000000)
    val PopoverShadowRadius = 51.dp
    val PopoverCorner = 35.dp
    val PopoverGap = 12.dp
    val ArrowHeight = 12.dp
    val ArrowShift = 2.dp
    val PanelTitle: Color get() = panelPick(0xFFFFFFFF, 0xFF393939)

    /**
     * A panel's words on pale glass: near black, at full strength, because pale glass under a light
     * canvas is the one place the interface's own light ink is too faint. On dark glass it is the
     * theme's ink. [PanelInkDim] is the same, dimmed rather than dropped away.
     */
    val PanelInk: Color get() = if (canvasPale) Color(0xFF1A1A1A) else pick(0xFFFFFFFF, 0xFF1A1A1A)
    val PanelInkDim: Color get() = if (canvasPale) Color(0xB31A1A1A) else pick(0xD9FFFFFF, 0xB31A1A1A)
    val PanelGlyph: Color get() = panelPick(0xFFFFFFFF, 0xFF393939)
    /** A panel's own close control: the disc behind its cross, and its size. */
    val PanelCloseFill: Color get() = panelPick(0x1FFFFFFF, 0x14000000)
    val PanelCloseSize = 30.dp
    val ChevronDisc: Color get() = panelPick(0xFF4C4C4C, 0xFFCFCFCF)
    val ChevronGlyph: Color get() = panelPick(0xFF2E2E2E, 0xFFE6E6E6)
    // a little white over the panel, so they follow its frosting
    val LayerRow: Color get() = panelPick(0x0DFFFFFF, 0xFFD8D8D8)
    val BackgroundRow: Color get() = panelPick(0x0DFFFFFF, 0xFFD8D8D8)
    val CheckFill: Color get() = panelPick(0xFFC7C7C7, 0xFF575757)
    val ThumbBackground: Color get() = panelPick(0xFF4F4F4F, 0xFFC8C8C8)
    /** A text layer's glyph on its thumbnail. */
    val TextLayerGlyph: Color get() = panelPick(0xFFB8B8B8, 0xFF000000)
    // the brush library is glass like the other panels: the sets on the panel's own frost, the
    // brushes a shade darker, the set cells a little lighter (measured over white and over the
    // dark surround: 58 / 31, 52 / 26, 64 / 42)
    val SetColumn: Color get() = panelPick(0x00000000, 0xFFE6E6E6)
    val SetCell: Color get() = panelPick(0x2E5B5B5B, 0xFFD7D7D7)
    val BrushColumn: Color get() = panelPick(0x26000000, 0xFFE0E0E0)
    val Grabber: Color get() = panelPick(0x7AC6C6C6, 0xFFB0B0B0)
    val SwatchEdge: Color get() = panelPick(0xFF5A5A5A, 0xFFC0C0C0)
    /** The colour model's button left of the colour panel's swatches. */
    val ModelButton: Color get() = panelPick(0xFF3A3A3A, 0xFFDCDCDC)
    val SaturationGrey = Color(0xFF7F7F7F)
    val ClearText: Color get() = panelPick(0xFFB5B5B5, 0xFF4A4A4A)
    val EmptySwatch: Color get() = panelPick(0xFF2A2A2A, 0xFFD9D9D9)
    val ValueGroup: Color get() = panelPick(0xFF434343, 0xFFD5D5D5)
    val HexRow: Color get() = panelPick(0xFF414141, 0xFFD8D8D8)
    val HexField: Color get() = panelPick(0xFF4B4B4B, 0xFFCFCFCF)
    /**
     * A menu's surface. Dark grey rather than the mid grey it was: even pure black ink reads only
     * 3.12 on #5A5C5B, so a danger row could never reach 4.5 there. On this it reads 5.35.
     */
    val MenuFill: Color get() = panelPick(0xFF2E2E30, 0xFFF0F0F0)
    /** A menu's words: white, black on the light interface's menus. */
    val MenuInk: Color get() = panelPick(0xFFFFFFFF, 0xFF000000)
    /** The small frosted menus: over the canvas what is behind shows through, blurred. */
    val GlassMenu: Color get() = panelPick(0xA32C2C31, 0xFAF0F0F0)
    /** A small menu over a panel: the panel can't show through blurred, so it is nearly solid, grey. */
    val GlassMenuOverPanel: Color get() = panelPick(0xFA222222, 0xFAF0F0F0)
    val GlassMenuEdge: Color get() = panelPick(0x24FFFFFF, 0x14000000)
    val RadioRing: Color get() = panelPick(0xFF606060, 0xFFB0B0B0)
    /**
     * A menu's destructive row. Light red on the dark menus, where a medium red cannot pass: 5.02 on
     * the darkest grey menu (BrushLibrary's #303335), 5.35 on MenuFill, 5.49 on the glass menu. Dark
     * red on the light menus, 4.67 on their fill.
     */
    val MenuDanger: Color get() = pick(0xFF7A75, 0xFFC9302C)
    val MenuLine: Color get() = pick(0x33FFFFFF, 0x26000000)
    val MenuDisabled: Color get() = pick(0x66FFFFFF, 0x66000000)
    val SliderRest: Color get() = pick(0xFF5A5A5A, 0xFFBEBEBE)
    val EmptySlot: Color get() = pick(0xFF555555, 0xFFC8C8C8)
    // a dark wash on the panel's glass (26 over the dark surround, 44 over white)
    val ActionsGroup: Color get() = pick(0x420C0C0C, 0xFFE8E8E8)
    // a faint lightening of whatever the glass shows (+5 over the dark surround, +8 over white)
    val ActionsSeparator: Color get() = pick(0x06FFFFFF, 0xFFE2E2E2)
    /** An Actions row's text: dimmer than the panel's title (#a8a8a8 against #c7c7c7). */
    val ActionsRow: Color get() = pick(0xFFA8A8A8, 0xFF393939)
    val ActionsDisabled: Color get() = pick(0xFF5E5E5E, 0xFFABABAB)
    val TabIdle: Color get() = pick(0xFFA3A3A3, 0xFF404040)
    val SwitchOff: Color get() = pick(0xFF747377, 0xFFA9A8AC)
    val MessageBar: Color get() = pick(0xFF606060, 0xFFD0D0D0)
    val MessageText: Color get() = pick(0xFFB5B5B5, 0xFF3B3B3B)
    val LoupeEdge = Color(0xFF808080)
    val SlideLabel: Color get() = pick(0xFFC1C1C1, 0xFF3D3D3D)
    val SlideValue: Color get() = pick(0xFFEDEDED, 0xFF3D3D3D)
    val SlideTrack: Color get() = pick(0xFF414141, 0xFFBEBEBE)
    val SwitchFixed: Color get() = pick(0xFF404040, 0xFFD2D2D2)
    val SwitchFixedKnob: Color get() = pick(0xFF525252, 0xFFE9E9E9)

    /** The centre of tool button [index] (0 is the colour button, counting leftwards), from the bar's right edge. */
    fun toolCentreFromRight(index: Int, barWidth: Dp): Dp {
        val fit = barFit(barWidth)
        return fit.margin + fit.button / 2 + (fit.button + fit.toolGap) * index
    }

    /** The centre of action button [index] (0 is actions, counting rightwards), from the bar's left edge. */
    fun actionCentre(index: Int, barWidth: Dp): Dp {
        val fit = barFit(barWidth)
        return fit.margin + fit.button + fit.actionGap + fit.button / 2 + (fit.button + fit.actionGap) * index
    }

    // the gallery; light, near white with dark grey inks and a frosted white capsule
    val GalleryBackground: Color get() = pick(0xFF000000, 0xFFF0F0F0)
    val GalleryTitle: Color get() = pick(0xFFF0F0F0, 0xFF3C3C3C)
    val GalleryText: Color get() = pick(0xFFAAAAAA, 0xFF595959)
    /** An artwork's size line: 6.08 on the gallery's black, 4.66 on its popovers, 5.87 on the light gallery's white. */
    val GallerySize: Color get() = pick(0xFF8A8A8A, 0xFF5C5C5C)
    val Capsule: Color get() = pick(0xFF1C1C1C, 0xF0F7F7F7)
    val CapsuleEdge: Color get() = pick(0xFF393939, 0x0F000000)
    val LightPanel = Color(0xFFD5D5D5)
    val LightText = Color(0xFF393939)
    val LightRowStrong = Color(0xFFE1E1E1)
    val LightRow = Color(0xFFDEDEDE)
    val LightSeparator = Color(0xFFD2D2D2)
    val LightChip = Color(0xFFD6D6D6)

    // the side bar
    // the bar and the tracks translucent, each straight over what is behind (#2d2d2d and #676767
    // over white; light 235 and 244); the thumbs opaque (#a6a6a6 over white and over the dark
    // surround alike; white on the light look), each with a soft shadow a point below it
    val SideBar: Color get() = pick(0xE7171717, 0xCFE5E5E5)
    val SliderTrack: Color get() = pick(0xC93E3E3E, 0xBFF0F0F0).let { c -> sliderLook.trackOpacity?.let { c.copy(alpha = it) } ?: c }

    /** How the side bar's slider tracks look as a plugin says (their opacity, and whether what is behind is frosted). */
    var sliderLook by mutableStateOf(io.github.artcraftandroid.procraft.core.SliderLook(null, null))
    // a lighter rim round each track, more of what is behind showing through it (#5a5a5a over the
    // dark surround, #969696 over white; light 249 over white)
    val SliderRim: Color get() = pick(0xB96E6E6E, 0xB9F7F7F7)
    val SliderRimWidth = 0.8.dp
    // a hairline round each track's window in the bar, a little darker than the bar (38 against
    // the dark bar's 45 over white, about 220 against the light bar's 235)
    val SliderEdge: Color get() = pick(0x28000000, 0x10000000)
    val SliderEdgeWidth = 0.5.dp
    val SliderThumb: Color get() = pick(0xFFA6A6A6, 0xFFFFFFFF)
    /**
     * A value saved on a slider (a notch): a short bar across the track, mid grey and see-through
     * on either look, so that it shows on the dark track and the light one (119 over the dark
     * track's 103 and 162 over the light one's 244, over white).
     */
    val NotchMark = Color(0xB3808080)
    // the modify outline and undo and redo: light, the dark look's grey turned over (105 and
    // about 204 over the light bar)
    val SideGlyph: Color get() = pick(0xFF969696, 0xFF696969)
    val SideGlyphDisabled: Color get() = pick(0x1AFFFFFF, 0x22000000)
    val SideBarWidth = 51.dp
    /** The side bar's own height: his reference's 519, and the strip the pan button sits in below it. */
    val SideBarHeight = 561.dp
    val SideBarCorner = 20.dp
    val SliderWidth = 40.dp
    val SliderHeight = 170.dp
    val SliderCorner = 13.dp
    val ThumbWidth = 32.dp
    val ThumbHeight = 18.dp
    val ThumbInset = 4.dp
    val ModifySize = 22.5.dp
    val ModifyStroke = 2.4.dp
    val ModifyCorner = 6.dp

    /**
     * The top bar's spacing: its margin at either end, one gap between every pair of buttons, and
     * how wide those buttons are.
     *
     * There is one gap for the whole bar, not one for the actions and another for the tools: the
     * row is laid out with it between every pair, so nothing is left over to collect at the seams
     * (which is what made the space before the text button, round the divide and before the colour
     * swatch read as three different numbers).
     */
    data class BarFit(val margin: Dp, val gap: Dp, val button: Dp) {
        /** The bar's two halves, still named apart: they are the same gap now. */
        val toolGap: Dp get() = gap
        val actionGap: Dp get() = gap

        /** The width it takes: ten buttons, the arrow's 30, ten gaps and both margins. */
        val needs: Dp get() = margin * 2 + button * 10 + 30.dp + gap * 10
    }

    /** How much smaller than drawn a top bar button [width] wide draws its glyph: none down to 32. */
    fun barGlyphScale(width: Dp): Float = (width / 32.dp).coerceAtMost(1f)

    /**
     * The spacing of a top bar on a [width] wide window: the widest button that leaves a gap worth
     * having, then the gap grows into whatever is left, so the row always fills the bar and every
     * pair of buttons is the same distance apart. Too narrow for that, the gap gives way first,
     * then the margin, then the button itself: the buttons never overlap and never leave the bar.
     */
    fun barFit(width: Dp): BarFit {
        val room = width - BarFloat * 2
        val margin = 8.dp
        val widest = ((room - margin * 2 - 30.dp) / 10 - 6.dp).coerceAtMost(BarButtonWidth)
        if (widest >= 26.dp) {
            val gap = ((room - margin * 2 - 30.dp - widest * 10) / 10).coerceIn(6.dp, 14.dp)
            return BarFit(margin, gap, widest)
        }
        for (gap in listOf(4.dp, 2.dp, 0.dp)) {
            val b = (room - margin * 2 - 30.dp - gap * 10) / 10
            if (b >= 26.dp) return BarFit(margin, gap, b)
        }
        for (m in listOf(4.dp, 2.dp)) {
            val b = (room - m * 2 - 30.dp) / 10
            if (b >= 22.dp) return BarFit(m, 0.dp, b)
        }
        return BarFit(2.dp, 0.dp, 22.dp)
    }

}

/**
 * The open canvas's colour space: its colours (0xRRGGBB values) are Display P3 numbers or sRGB
 * ones. The window is in wide colour, so P3 colours show as they are.
 */
object CanvasSpace {
    var p3 by mutableStateOf(false)
        private set

    /**
     * How the canvas shows a colour of its own, when not as its numbers say: as a CMYK canvas's
     * press prints it, or an imported profile's colour in Display P3.
     */
    private var shown by mutableStateOf<((Int) -> Int)?>(null)
    private val seen = HashMap<Int, Int>()
    private val displayP3 by lazy { android.graphics.ColorSpace.get(android.graphics.ColorSpace.Named.DISPLAY_P3) }

    /** The canvas's colours are Display P3 numbers (else sRGB), shown through [shown] if given. */
    fun set(p3: Boolean, shown: ((Int) -> Int)? = null) {
        seen.clear()
        this.p3 = p3
        this.shown = shown
    }

    /** A canvas colour, in the canvas's space. */
    fun color(rgb: Int): Color {
        val f = shown
        val c = if (f == null) rgb else seen.getOrPut(rgb) { f(rgb) }
        return if (p3) {
            Color(((c shr 16) and 0xFF) / 255f, ((c shr 8) and 0xFF) / 255f, (c and 0xFF) / 255f, 1f, androidx.compose.ui.graphics.colorspace.ColorSpaces.DisplayP3)
        } else {
            Color(0xFF000000 or c.toLong())
        }
    }

    /** [bitmap], of the canvas's colours, marked with the canvas's space (before Android 10, a copy so marked). */
    fun tag(bitmap: android.graphics.Bitmap): android.graphics.Bitmap {
        if (!p3) return bitmap
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            bitmap.setColorSpace(displayP3)
            return bitmap
        }
        // a bitmap's space can't be changed before Android 10: its pixels go into one made in it
        val config = bitmap.config ?: android.graphics.Bitmap.Config.ARGB_8888
        val tagged = android.graphics.Bitmap.createBitmap(bitmap.width, bitmap.height, config, true, displayP3)
        val pixels = java.nio.ByteBuffer.allocate(bitmap.byteCount)
        bitmap.copyPixelsToBuffer(pixels)
        pixels.rewind()
        tagged.copyPixelsFromBuffer(pixels)
        return tagged
    }
}

/**
 * A picker plugin's Classic square: [pick] gives the saturation and brightness at a point and [point] where they sit
 * (points 0..1 across and down); [picture] draws it for a hue, a side in pixels, premultiplied RGBA (none if it
 * couldn't be drawn: its plugin goes off). If it picks the hue too, on a ring of its own: [hue] gives the hue a touch
 * starting at a point picks (none where it picks saturation and brightness), and [huePoint] where a hue's knob sits
 * (none while the hue slider has the hue).
 */
class ClassicPicker(
    val pick: (Float, Float) -> List<Float>?,
    val point: (Float, Float) -> List<Float>?,
    val picture: (Float, Int) -> ByteArray?,
    val hue: (Float, Float) -> Float? = { _, _ -> null },
    val huePoint: (Float) -> List<Float>? = { null },
)

/** Plugins' menus at Classic's corner: their [choices] (each its icon, words and whether it stands now), and [choose], which picks one by its key. */
class ClassicMenu(
    val choices: List<io.github.artcraftandroid.procraft.core.PluginChoice>,
    val choose: (String) -> Unit,
)


// ----------------------------------------------------------------
// tablet widths: where the interface docks instead of floating
/**
 * The least width a window is drawn at as a tablet's.
 *
 * Under it the interface is exactly the phone's: every panel floats where it always has, and
 * nothing here is read. At it and over the colour and the layers dock against an edge with the
 * drawing fitting beside them instead of under them, and the actions menu widens. Under it a
 * dock would take too much of the drawing for what is left to be worth drawing on.
 *
 * The scan screen's two panes and the text sheet work out their own widths: both need less room
 * than this.
 */
val TabletLeast: Dp = 720.dp

/** Whether a window [width] wide is a tablet's. */
fun isTabletWidth(width: Dp): Boolean = width >= TabletLeast

/**
 * How much bigger the interface's own sizes are on a window [width] by [height]: a phone's is 1, and a
 * tablet's grows with its shorter side up to 1.5, so a bar, a panel or a word is a finger's size and
 * an eye's size on the screen it is on rather than a phone's on every screen.
 */
fun chromeScale(width: Dp, height: Dp): Float {
    val shortSide = minOf(width, height).value
    return if (shortSide < 600f) 1f else (shortSide / 680f).coerceIn(1.05f, 1.45f)
}

/** The most a docked panel is wide: the colour's and the layers' own width. */
val TabletDockWidth: Dp = 384.dp

/** How tall the shelf of docked panels is, the window upright. */
val TabletShelfHeight: Dp = 300.dp

/** Where a docked panel goes: against the right side, or in a shelf under everything upright. */
data class TabletDock(val left: Dp, val top: Dp, val width: Dp, val height: Dp)

/** How wide a docked panel is on this window: the colour's and the layers' own width, a tablet's larger. */
val dockedPanelWidth: Dp get() = TabletDockWidth * Pc.chrome

/** The place a docked panel takes on a window [maxWidth] by [maxHeight], under the top bar. */
fun tabletDock(maxWidth: Dp, maxHeight: Dp, rightHanded: Boolean, barShown: Dp): TabletDock {
    val wide = dockedPanelWidth
    if (maxHeight > maxWidth) {
        val dockW = (maxWidth - 24.dp).coerceAtMost(maxOf(wide, 520.dp)).coerceAtLeast(280.dp)
        val shelf = (maxHeight * 0.34f).coerceIn(260.dp, 360.dp)
        return TabletDock(
            left = ((maxWidth - dockW) / 2f).coerceAtLeast(0.dp),
            top = (maxHeight - shelf - 8.dp).coerceAtLeast(barShown),
            width = dockW,
            height = shelf,
        )
    }
    val edgeGap = 8.dp
    return TabletDock(
        left = if (rightHanded) edgeGap else (maxWidth - wide - edgeGap).coerceAtLeast(0.dp),
        top = barShown + 4.dp,
        width = wide,
        height = (maxHeight - barShown - 12.dp).coerceAtLeast(240.dp),
    )
}

/**
 * The room a docked panel takes from the drawing while it is open, in pixels: the page is fitted
 * clear of it rather than under it. The editor sets it; the canvas reads it when it fits.
 */
object TabletRoom {
    var right: Float by mutableStateOf(0f)
    var bottom: Float by mutableStateOf(0f)

    /** Nothing docked: the drawing may use the whole window again. */
    fun clear() {
        right = 0f
        bottom = 0f
    }
}
