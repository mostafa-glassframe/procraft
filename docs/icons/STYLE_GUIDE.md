# ProCraft icon style guide

The rules for ProCraft's interface icons, every one of them drawn for ProCraft: by us, or by a
contributor. `LucideIcons` keeps the Lucide set beside them.

## Where an icon comes from

- **Draw from the idea, never from another app's icon.** Start from what the control does ("a
  wrench", "a brush", "two stacked sheets") and build it from this guide's shapes. Don't trace,
  redraw, adapt or work beside another app's glyph, and don't feed one to a tool.
- **What we match is the slot, not the drawing.** Each icon's frame, its ink box in that frame
  (where and how big it sits), its colour and its states are measured facts, kept in
  [`assets/icons/slots.tsv`](../../assets/icons/slots.tsv). An icon fills its slot's ink box;
  nothing else about the old glyph is used.
- **A distinctive mark gets our own idea.** Where a control's usual picture is one app's own
  invention rather than a common metaphor, pick a different, plain idea.
- **Every drawing is recorded.** Its master SVG lives in `assets/icons/procraft/`, it is made by
  `tools/icons/draw_icons.py`, and it has a line in `ATTRIBUTION.md` as original work.
- **A contributor's drawing** keeps its own SVG in `assets/icons/contributed/<who>/`, on this grid
  and under the same first rule. `draw_icons.py` rounds its corners to the set's smallest round and
  places it in its slot like ours; it is checked to weigh what its neighbours do where it is shown,
  and `ATTRIBUTION.md` credits who drew it.

## Grid and shapes

- A 24-unit square; the drawing stays inside the live area 2 to 22. It is then scaled into its
  slot's ink box, keeping its proportions and centring it there.
- Solid, filled shapes in one colour (white; the interface tints it, blue when chosen). No
  outlines-only icons, gradients, shadows or text.
- Built from plain geometry: circles, capsules (a line with round ends), rounded rectangles,
  triangles with rounded corners, arcs. Outer corners are rounded by 1 unit, inner ones by 0.5.
- Details are knockouts: gaps cut through a shape, 1.2 units wide (1 for small parts). Nothing
  solid is thinner than 1.6 units, so it survives at 22 px.
- Long tools (brush, pencil, wand) lie on the diagonal from lower left to upper right, writing
  end down.

## Weight

- A square-ish icon's ink box is about 18 units across; a diagonal tool runs about 20.
- Line-like parts (capsules, arcs, arrows) are 2.4 units thick; small accents (sparkles, dots)
  1.6 to 3 units across.

## The bar (first drawings)

| Control | Idea |
|---|---|
| Actions | an open-end wrench with a hole in its handle |
| Adjustments | a wand with a banded tip and three sparkles (lork's drawing) |
| Selection | a dashed curve: a selection's marching path (lork's drawing) |
| Transform | a notched arrowhead on a long tail, pointing up and to the right (lork's drawing, its head shortened) |
| Paint | a long tapering handle and a curled tip (lork's drawing) |
| Smudge | a hand pointing down to the left (lork's drawing) |
| Erase | an eraser block with a band at its lower end (lork's drawing, its end drawn whole) |
| Layers | two rounded sheets, the back one up to the right (lork's drawing, set further apart) |
| Undo / Redo | a U-turn arrow: a line along the bottom turning up round a half circle and back to a head pointing back / forward (Josh's drawing; Redo is Undo mirrored) |

## The Actions panel's tabs

| Tab | Idea |
|---|---|
| Add | a plus |
| Canvas | a canvas's frame with a stroke across it |
| Share | a tray with an arrow rising out of it |
| Video | a camera, its body and its lens |
| Preferences | a switch, turned on |
| Help | a question mark in a ring |

## The Selection toolbar

| Control | Idea |
|---|---|
| Automatic | a wand with a banded tip and three sparkles |
| Freehand | a lasso's loop with its tail |
| Rectangle / Ellipse | a dashed rectangle / ellipse |
| Add / Subtract | a plus / minus cut out of a disc |
| Invert | a disc, one half solid, the other its outline |
| Copy and paste | two sheets, the front one solid |
| Feather | a feather, its vane split by the shaft |
| Save and load | a tray with an arrow coming down into it |
| Colour fill | a tipped bucket and a drop falling from it |
| Clear | a cross |

## The Transform toolbar

| Control | Idea |
|---|---|
| Freeform | a frame stretched across: a two-headed arrow inside |
| Uniform | a square frame scaled corner to corner |
| Distort | a skewed four-sided frame with a handle at each corner |
| Warp | a frame whose inner lines bend |
| Snapping | an upright magnet, its poles cut off |
| Flip horizontal / vertical | a solid triangle facing its hollow mirror image |
| Rotate | a tilted square with an arrow turning over it |
| Fit to canvas | four arrows pointing out to the corners |
| Interpolation | three square pixels and a round one |
| Reset | a turning arrow back, round a dot |

## The Adjustments menu

| Adjustment | Idea |
|---|---|
| Hue, Saturation, Brightness | a colour wheel, six segments round a hole |
| Colour Balance | a balance, a pan hanging from each end of its beam |
| Curves | a graph's two axes and an S-curve rising between them |
| Gradient Map | a bar breaking into narrower and narrower strips |
| Gaussian Blur | a dot with two rings of smaller dots round it |
| Motion Blur | a disc with speed lines trailing behind it |
| Perspective Blur | a tunnel of squares, smaller toward the middle |
| Noise | dots of a few sizes scattered over a square |
| Sharpen | a cut gem, its facets knocked out |
| Bloom | a bright disc caught in a four-point glint |
| Glitch | a block cut into three bands, each slipped sideways |
| Halftone | a grid of dots growing toward one corner |
| Chromatic Aberration | a prism, one ray in and three spreading out |
| Liquify | a block melting, three drips running off it |
| Clone | a rubber stamp over the mark it leaves |

## The colour panel's modes

| Mode | Idea |
|---|---|
| Disc | a disc with a picker's ring on it |
| Classic | a square field with its picker, a slider under it |
| Harmony | a disc with two opposite points joined across it |
| Value | three upright sliders set at different heights |
| Palettes | a painter's palette, its thumb hole and paints cut out |

## The adjustment menus

| Control | Idea |
|---|---|
| Layer / Pencil | a single sheet / a pencil, point down to the left |
| Apply / Cancel | a tick / a cross cut out of a disc |
| Preview | an eye, its outline and its pupil |
| Undo / Reset | the bar's Undo arrow / the Transform toolbar's Reset |
| Adjust (Liquify) | a knurled knob with its pointer |

## The Brush Studio's tabs

| Tab | Idea |
|---|---|
| Stroke path | a stroke's dabs, a row of dots along a curve |
| Stabilization | a shaky line whose shake dies away |
| Taper | a stroke that thins out at both ends |
| Shape | a circle, a square and a triangle |
| Grain | a tile pitted with holes of a few sizes |
| Rendering | a paint roller |
| Wet Mix | two drops, a small one beside a large one |
| Color dynamics | three overlapping circles, their edges cut through |
| Dynamics | three chevrons, heavier as they go |
| Stylus | a pen-shaped stylus, point down to the left |
| Properties | a gear |
| Materials | a ball with a rim of light round its shaded side |
| Preview | the adjustment menus' eye |
| About this brush | a name tag with its hole and two lines of writing |

## Canvas information, menus and panels

| Control | Idea |
|---|---|
| About this artwork | the Brush Studio's name tag |
| Dimensions | a ruler, its marks cut in from one edge |
| Layers | two stacked sheets, the top one solid |
| Colour profile | a triangle of colours inside the ring of all colours |
| Video settings | the Actions tab's camera |
| Statistics | a pie chart with one slice pulled out |
| New brush | our round brush (handle, ferrule, bristles) with a plus beside it |
| New set | a folder with a plus cut out of it |
| New layer | a single sheet with a plus cut out of it |
| Libraries | three volumes on a shelf, the last leaning |
| New library | two volumes on a shelf, a plus beside them |
| Share (menus) | the Actions tab's tray and rising arrow |
| Open / disclose | a chevron, right / down |
| Done | a tick |
| Add | a plus |
| Full screen | a two-headed arrow from corner to corner |
| Compact / stacked cards | three bars / a card in front of another |
| Folder | a folder, its tab up to the left |
| Clear the colour history | a bin, its lid and two slots |
| Keyboard | a keyboard, its keys and space bar cut out |

## Gesture controls

| Gesture | Idea |
|---|---|
| Assisted Drawing | a straight line between two handles |
| Eyedropper | a dropper, its tip down to the left |
| QuickShape | the Brush Studio's circle, square and triangle |
| QuickMenu | six buttons round a centre |
| Full Screen | the menus' corner-to-corner arrow |
| Clear Layer | the colour history's bin |
| Copy & Paste | the Selection toolbar's two sheets |
| Layer Select | two stacked sheets, the top one solid |
| Hover | a stylus held just above the glass |
| General | the Actions tab's switch |

## The copy and paste panel

| Button | Idea |
|---|---|
| Cut | scissors, open, handles down |
| Copy | the two sheets |
| Copy All | three sheets, one behind another |
| Duplicate | the two sheets, a plus cut out of the front one |
| Cut & Paste | a sheet with an arrow leaping off it |
| Paste | a clipboard, its clip and two lines of writing |

## Text

| Control | Idea |
|---|---|
| Cut / Copy / Paste | the copy and paste panel's scissors / two sheets / clipboard |
| Align left, centre, right, justified | four lines of text, long and short, set that way |
| Underline | a block of text with a line under it |
| Outline | a shape with its outline drawn round it |
| Vertical | three columns of writing, the first running down to an arrowhead |
| Keyboard | the keyboard |

## QuickShape and the drawing guides

| Control | Idea |
|---|---|
| Line / Polyline | a line between its end points / three joined lines, a dot at each corner |
| Ellipse, Circle, Triangle, Equilateral, Quadrilateral, Rectangle, Square | the shape itself, solid |
| Grid | nine squares in three rows |
| Isometric | a cube, its three faces apart |
| Symmetry | a pair of wings and their mirror image across a dashed axis |

## The adjustments' kinds, grain modes and the rest

| Control | Idea |
|---|---|
| Clouds / Billows / Ridges (Noise) | wisps of mist / two rows of rounded humps / a range of sharp peaks |
| Full colour / Screen / Newspaper (Halftone) | big and small dots in a checker / dots set out in a diamond / a page with a picture and columns |
| Perspective / Displace (Chromatic Aberration) | four arrows out from a centre / a disc with its outline copy shifted off it |
| Positional / Directional (Perspective Blur) | a dot with rays streaming out of it all round / the same rays fanning out one way only |
| Artifact / Wave / Signal / Diverge (Glitch) | a mosaic of blocks / a square wave / a screen with broken lines / a line that splits in two |
| Moving / Texturized (grain) | rows of grain with an arrow along under them / the pitted Grain tile |
| Paint, painting an adjustment on | our round brush with an adjustment ring |
| Brush swipe: Share / Duplicate | the tray and rising arrow / the Duplicate sheets |
| Recent set | an hourglass, its sand run down |
| Recent swipe: Find / Pin / Unpin / Clear | a target / a thumbtack standing on its point / the tack struck through / a broom sweeping two specks |
| A pinned brush's mark | the standing thumbtack |
| An alert's question | a disc with a question mark cut out |

## Brush set icons

Each of the 48 is the object its name says, drawn plainly in this guide's shapes (`SET_ICONS` in
`tools/icons/draw_icons.py`, in the picker's order). Where the name is a way of working, the icon is
its tool: Sketching a pencil, Inking an ink bottle, Painting the palette, Airbrushing a spray can,
Charcoals a stick of charcoal, Textures the pitted Grain tile. Brush, Wand and Checkmark are the
round brush, the Automatic wand and Done's tick.

## Blend modes

The arithmetic modes are two overlapping discs: Multiply two rings solid through their overlap,
Overlay two rings, Exclusion two discs with the overlap cut away, Difference one disc with the
other's share taken out. The rest picture their idea: Normal a disc; Darken and Darker Color a
disc and a swatch with a chevron cut pointing down, Lighter Color a swatch's outline with one
pointing up; Shade a sun half sunk; Color Burn a flame, Linear Burn a campfire; Lighten a sun,
Screen a disc ringed with dots; Color Dodge a sparkle; Add a plus in a ring; Soft Light a lamp,
Hard Light a spotlight, Vivid Light a bolt, Linear Light a torch, Pin Light a thumbtack; Hard Mix
four squares; Subtract a minus, Divide a division sign; Hue the colour wheel, Saturation a drop
filled halfway, Color three overlapping circles, Luminosity a disc half solid on the slant; Behind
a solid sheet behind an outline; Height an arrow standing on a base, Linear Height a ramp.


## Google Material Symbols (the top bar's glyphs)

The top bar's glyphs are Google's, not ours: Material Symbols, outlined, from
google/material-design-icons at `symbols/web/<name>/materialsymbolsoutlined/<name>_24px.svg`,
under the Apache License 2.0 (the licence text ships with the app, in `assets/licenses.txt`).
Their path data is compiled into `ui/Icons.kt` (`object MaterialSymbols`) unchanged, on the same
960-unit grid the files use, and shown at 20dp inside a 32dp tile. The files are kept here one for
one so a glyph can be checked against upstream without a network round trip.

Each is the upstream file exactly as it is published.

### image_24px.svg

```svg
<svg xmlns="http://www.w3.org/2000/svg" height="24" viewBox="0 -960 960 960" width="24"><path d="M200-120q-33 0-56.5-23.5T120-200v-560q0-33 23.5-56.5T200-840h560q33 0 56.5 23.5T840-760v560q0 33-23.5 56.5T760-120H200Zm0-80h560v-560H200v560Zm40-80h480L570-480 450-320l-90-120-120 160Zm-40 80v-560 560Z"/></svg>
```

### undo_24px.svg

```svg
<svg xmlns="http://www.w3.org/2000/svg" height="24" viewBox="0 -960 960 960" width="24"><path d="M280-200v-80h284q63 0 109.5-40T720-420q0-60-46.5-100T564-560H312l104 104-56 56-200-200 200-200 56 56-104 104h252q97 0 166.5 63T800-420q0 94-69.5 157T564-200H280Z"/></svg>
```

### redo_24px.svg

```svg
<svg xmlns="http://www.w3.org/2000/svg" height="24" viewBox="0 -960 960 960" width="24"><path d="M396-200q-97 0-166.5-63T160-420q0-94 69.5-157T396-640h252L544-744l56-56 200 200-200 200-56-56 104-104H396q-63 0-109.5 40T240-420q0 60 46.5 100T396-280h284v80H396Z"/></svg>
```

### add_24px.svg

```svg
<svg xmlns="http://www.w3.org/2000/svg" height="24" viewBox="0 -960 960 960" width="24"><path d="M440-440H200v-80h240v-240h80v240h240v80H520v240h-80v-240Z"/></svg>
```

### expand_more_24px.svg

```svg
<svg xmlns="http://www.w3.org/2000/svg" height="24" viewBox="0 -960 960 960" width="24"><path d="M480-345 240-585l56-56 184 184 184-184 56 56-240 240Z"/></svg>
```

### brush_24px.svg

```svg
<svg xmlns="http://www.w3.org/2000/svg" height="24" viewBox="0 -960 960 960" width="24"><path d="M240-120q-45 0-89-22t-71-58q26 0 53-20.5t27-59.5q0-50 35-85t85-35q50 0 85 35t35 85q0 66-47 113t-113 47Zm0-80q33 0 56.5-23.5T320-280q0-17-11.5-28.5T280-320q-17 0-28.5 11.5T240-280q0 23-5.5 42T220-202q5 2 10 2h10Zm230-160L360-470l358-358q11-11 27.5-11.5T774-828l54 54q12 12 12 28t-12 28L470-360Zm-190 80Z"/></svg>
```

### gesture_24px.svg

```svg
<svg xmlns="http://www.w3.org/2000/svg" height="24" viewBox="0 -960 960 960" width="24"><path d="M554-120q-54 0-91-37t-37-89q0-76 61.5-137.5T641-460q-3-36-18-54.5T582-533q-30 0-65 25t-83 82q-78 93-114.5 121T241-277q-51 0-86-38t-35-92q0-54 23.5-110.5T223-653q19-26 28-44t9-29q0-7-2.5-10.5T250-740q-10 0-25 12.5T190-689l-70-71q32-39 65-59.5t65-20.5q46 0 78 32t32 80q0 29-15 64t-50 84q-38 54-56.5 95T220-413q0 17 5.5 26.5T241-377q10 0 17.5-5.5T286-409q13-14 31-34.5t44-50.5q63-75 114-107t107-32q67 0 110 45t49 123h99v100h-99q-8 112-58.5 178.5T554-120Zm2-100q32 0 54-36.5T640-358q-46 11-80 43.5T526-250q0 14 8 22t22 8Z"/></svg>
```

### layers_24px.svg

```svg
<svg xmlns="http://www.w3.org/2000/svg" height="24" viewBox="0 -960 960 960" width="24"><path d="M480-118 120-398l66-50 294 228 294-228 66 50-360 280Zm0-202L120-600l360-280 360 280-360 280Zm0-280Zm0 178 230-178-230-178-230 178 230 178Z"/></svg>
```

### apps_24px.svg

```svg
<svg xmlns="http://www.w3.org/2000/svg" height="24" viewBox="0 -960 960 960" width="24"><path d="M240-160q-33 0-56.5-23.5T160-240q0-33 23.5-56.5T240-320q33 0 56.5 23.5T320-240q0 33-23.5 56.5T240-160Zm240 0q-33 0-56.5-23.5T400-240q0-33 23.5-56.5T480-320q33 0 56.5 23.5T560-240q0 33-23.5 56.5T480-160Zm240 0q-33 0-56.5-23.5T640-240q0-33 23.5-56.5T720-320q33 0 56.5 23.5T800-240q0 33-23.5 56.5T720-160ZM240-400q-33 0-56.5-23.5T160-480q0-33 23.5-56.5T240-560q33 0 56.5 23.5T320-480q0 33-23.5 56.5T240-400Zm240 0q-33 0-56.5-23.5T400-480q0-33 23.5-56.5T480-560q33 0 56.5 23.5T560-480q0 33-23.5 56.5T480-400Zm240 0q-33 0-56.5-23.5T640-480q0-33 23.5-56.5T720-560q33 0 56.5 23.5T800-480q0 33-23.5 56.5T720-400ZM240-640q-33 0-56.5-23.5T160-720q0-33 23.5-56.5T240-800q33 0 56.5 23.5T320-720q0 33-23.5 56.5T240-640Zm240 0q-33 0-56.5-23.5T400-720q0-33 23.5-56.5T480-800q33 0 56.5 23.5T560-720q0 33-23.5 56.5T480-640Zm240 0q-33 0-56.5-23.5T640-720q0-33 23.5-56.5T720-800q33 0 56.5 23.5T800-720q0 33-23.5 56.5T720-640Z"/></svg>
```

### tune_24px.svg

```svg
<svg xmlns="http://www.w3.org/2000/svg" height="24" viewBox="0 -960 960 960" width="24"><path d="M440-120v-240h80v80h320v80H520v80h-80Zm-320-80v-80h240v80H120Zm160-160v-80H120v-80h160v-80h80v240h-80Zm160-80v-80h400v80H440Zm160-160v-240h80v80h160v80H680v80h-80Zm-480-80v-80h400v80H120Z"/></svg>
```

### select_all_24px.svg

```svg
<svg xmlns="http://www.w3.org/2000/svg" height="24" viewBox="0 -960 960 960" width="24"><path d="M280-280v-400h400v400H280Zm80-80h240v-240H360v240ZM200-200v80q-33 0-56.5-23.5T120-200h80Zm-80-80v-80h80v80h-80Zm0-160v-80h80v80h-80Zm0-160v-80h80v80h-80Zm80-160h-80q0-33 23.5-56.5T200-840v80Zm80 640v-80h80v80h-80Zm0-640v-80h80v80h-80Zm160 640v-80h80v80h-80Zm0-640v-80h80v80h-80Zm160 640v-80h80v80h-80Zm0-640v-80h80v80h-80Zm160 640v-80h80q0 33-23.5 56.5T760-120Zm0-160v-80h80v80h-80Zm0-160v-80h80v80h-80Zm0-160v-80h80v80h-80Zm0-160v-80q33 0 56.5 23.5T840-760h-80Z"/></svg>
```

### open_with_24px.svg

```svg
<svg xmlns="http://www.w3.org/2000/svg" height="24" viewBox="0 -960 960 960" width="24"><path d="M480-80 310-250l57-57 73 73v-166h80v165l72-73 58 58L480-80ZM250-310 80-480l169-169 57 57-72 72h166v80H235l73 72-58 58Zm460 0-57-57 73-73H560v-80h165l-73-72 58-58 170 170-170 170ZM440-560v-166l-73 73-57-57 170-170 170 170-57 57-73-73v166h-80Z"/></svg>
```

### ink_eraser_24px.svg

```svg
<svg xmlns="http://www.w3.org/2000/svg" height="24" viewBox="0 -960 960 960" width="24"><path d="M690-240h190v80H610l80-80Zm-500 80-85-85q-23-23-23.5-57t22.5-58l440-456q23-24 56.5-24t56.5 23l199 199q23 23 23 57t-23 57L520-160H190Zm296-80 314-322-198-198-442 456 64 64h262Zm-6-240Z"/></svg>
```
