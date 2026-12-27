# Expressive Shapes and Morphing

[Components](../../README.md#components)  /  [简体中文](../zh_CN/components/shapes.md)

Smooth corners used by cards and buttons, plus shapes such as petals and stars that can morph into each other.

- Ordinary corners and capsules: `MochiRoundedRectangle` and `MochiCapsule`. Most of the time, use `MochiTheme.shapes`.
- 40 ready-made shapes: `MochiExpressiveShapes`, which can clip images directly.
- Animate between shapes: `rememberMochiMorphShape`. When you also need a background and clicks, use `MochiMorphBox`.
- A morphing loading icon: `MochiMorphIndicator`.

## Relationship with Theme Shapes

Choose a shape by purpose:

| API | Appearance | Use for |
|---|---|---|
| `MochiTheme.shapes`, `MochiRoundedRectangle`, `MochiCapsule` | Rounded rectangles and capsules whose straight edges flow smoothly into the corners. See [Theme](../guide/theme.md#mochishapes) | Cards, lists, dialogs, sheets, menus and buttons |
| `MochiSuperellipse` | A square with slightly curved sides, like a home screen icon | Square app icons and badges |
| `MochiPolygon`, `MochiExpressiveShapes`, `MochiShapeMorph` | Petals, stars and similar shapes that can rotate and morph into each other | Avatars, badges, buttons that change shape when pressed, and loading icons |

For rounded blocks inside a rounded card, use `MochiConcentric` to get a matching radius; see [Concentric corners](../guide/theme.md#concentric-corners).

## Usage

```kotlin
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiContainedMorphIndicator
import ui.feice.mochi.basic.MochiMorphBox
import ui.feice.mochi.basic.MochiMorphIndicator
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.shape.MochiExpressiveShapes
import ui.feice.mochi.shape.MochiPolygon
import ui.feice.mochi.shape.MochiShapeCategory
import ui.feice.mochi.shape.mochiBorder
import ui.feice.mochi.shape.rememberMochiAnimatedCornerShape
import ui.feice.mochi.shape.rememberMochiInteractivePolygonShape
import ui.feice.mochi.shape.rememberMochiMorphShape
import ui.feice.mochi.theme.MochiTheme

// 1. Use a preset shape directly as a Compose Shape for clipping and antialiased borders
Image(
    bitmap = avatarBitmap,
    contentDescription = null,
    contentScale = ContentScale.Crop,
    modifier = Modifier
        .size(64.dp)
        .clip(MochiExpressiveShapes.Cookie9Sided)
        .mochiBorder(1.5.dp, MochiTheme.colorScheme.outlineVariant, MochiExpressiveShapes.Cookie9Sided),
)

// 2. Build a custom regular or star polygon and keep aspect ratio centered inside a rectangle
val badgePolygon = remember {
    MochiPolygon.star(verticesPerRadius = 8, innerRadius = 0.72f, rounding = 0.2f).rotated(15f)
}
Box(
    modifier = Modifier
        .size(width = 96.dp, height = 56.dp)
        .background(MochiTheme.colorScheme.secondaryContainer, badgePolygon.aspectFitted()),
)

// 3. State-driven smooth polygon morphing and interactive three-state morphing
var favorited by remember { mutableStateOf(false) }
val morphShape = rememberMochiMorphShape(
    target = if (favorited) MochiExpressiveShapes.Heart else MochiExpressiveShapes.Circle,
)

val interactionSource = remember { MutableInteractionSource() }
val pressed by interactionSource.collectIsPressedAsState()
val interactiveShape = rememberMochiInteractivePolygonShape(
    pressed = pressed,
    selected = favorited,
    restShape = MochiExpressiveShapes.Square,
    pressedShape = MochiExpressiveShapes.Cookie4Sided,
    selectedShape = MochiExpressiveShapes.Clover4Leaf,
)

// 4. Animate corner radii with a spatial spring
val cardShape = rememberMochiAnimatedCornerShape(radius = if (favorited) 28.dp else 12.dp)

// 5. Morphing loading indicators and interactive morphing container
MochiMorphIndicator()                                    // Indeterminate cycling morph
MochiMorphIndicator(progress = { downloadProgress })     // Determinate morph across 0f..1f
MochiContainedMorphIndicator()                           // Morph indicator inside a circular container

MochiMorphBox(
    selected = favorited,
    onClick = { favorited = !favorited },
    modifier = Modifier.size(56.dp),
) {
    MochiLucideIcon("star", contentDescription = "Favorite")
}

// 6. Bilingual catalog search and case/hyphen-insensitive lookup
val cookies = MochiExpressiveShapes.search("cookie", category = MochiShapeCategory.CookieAndOrganic)
val nineSided = MochiExpressiveShapes.get("cookie-9-sided")
```

## Preset Shape Catalog

`MochiExpressiveShapes` has 40 ready-made shapes: 35 from Material 3 Expressive and 5 added by Mochi. `MochiShapeCategory` splits them into four groups:

| Category (`MochiShapeCategory`) | Material 3 Expressive Shapes (35) | Mochi Extended Shapes (5) | Typical Placement |
|---|---|---|---|
| `Geometric` (`"Geometric"`) | `Circle`, `Square`, `Slanted`, `Arch`, `Fan`, `Arrow`, `SemiCircle`, `Oval`, `Pill`, `Triangle`, `Diamond`, `ClamShell`, `Pentagon`, `Gem` | `Squircle`, `Hexagon`, `Octagon` | Avatar frames, geometric index tiles, directional markers, decorative corner badges, and baseline resting states. |
| `CookieAndOrganic` (`"Cookie & Organic"`) | `Cookie4Sided`, `Cookie6Sided`, `Cookie7Sided`, `Cookie9Sided`, `Cookie12Sided`, `Clover4Leaf`, `Clover8Leaf`, `Flower`, `Puffy`, `PuffyDiamond` | — | Sticker and photo cutouts, soft badge backings, media artwork frames, and intermediate morph stages. |
| `BurstAndStar` (`"Burst & Star"`) | `Sunny`, `VerySunny`, `Burst`, `SoftBurst`, `Boom`, `SoftBoom` | — | New-item or featured callout badges, achievement emblems, and highlight markers. |
| `PlayfulAndSymbol` (`"Playful & Symbol"`) | `Ghostish`, `PixelCircle`, `PixelTriangle`, `Bun`, `Heart` | `Shield`, `Drop` | Like and favorite state morphs, security badges, droplet markers, and stylized stickers. |

> [!NOTE]
> `Oval` and `Pill` carry an intrinsic non-square aspect ratio inside the normalized unit box: with the default `aspectFit = false`, placing them inside a square box stretches both axes to fill the square; call `.aspectFitted(true)` to preserve their natural oval or pill proportions inside a square frame.

## Parameters

### `MochiPolygon` and Factory Functions

`MochiPolygon` implements `androidx.compose.ui.graphics.Shape`, exposing `rotationDegrees: Float` and `aspectFit: Boolean` alongside derivation methods that share the underlying geometry and an allocation-free path writer:

| Member | Signature | Description |
|---|---|---|
| `rotationDegrees` | `val rotationDegrees: Float` | Clockwise rotation angle in degrees around the target box center. |
| `aspectFit` | `val aspectFit: Boolean` | Scales uniformly by `min(width, height)` and centers inside `size` when `true`; scales width and height independently to fill `size` when `false`. |
| `rotated` | `fun rotated(degrees: Float): MochiPolygon` | Returns a new `MochiPolygon` sharing the same normalized geometry with `rotationDegrees` set to `degrees`. |
| `aspectFitted` | `fun aspectFitted(fit: Boolean = true): MochiPolygon` | Returns a new `MochiPolygon` sharing the same normalized geometry with `aspectFit` set to `fit`. |
| `writePath` | `fun writePath(path: Path, size: Size, rotationDegrees: Float = this.rotationDegrees, scaleFactor: Float = 1f, aspectFit: Boolean = this.aspectFit)` | Rewinds `path` and writes the transformed closed cubic Bézier contour fitted to `size` for per-frame `DrawScope` reuse. |

`writePath` parameters:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `path` | `Path` | Required | Destination `Path` instance (rewound automatically before writing). |
| `size` | `Size` | Required | Target pixel width and height; leaves `path` empty when width or height is `<= 0f`. |
| `rotationDegrees` | `Float` | `this.rotationDegrees` | Clockwise rotation angle in degrees for this write call. |
| `scaleFactor` | `Float` | `1f` | Additional uniform scale factor applied around the geometric center. |
| `aspectFit` | `Boolean` | `this.aspectFit` | Whether to fit proportionally inside `size` and center along the longer axis. |

The `MochiPolygon` companion object provides 5 normalized polygon factory functions:

#### `MochiPolygon.circle`

| Parameter | Type | Default | Description |
|---|---|---|---|
| `vertices` | `Int` | `10` | How many points form the circle, at least `3`. More points look better when morphing into a star with many tips |

#### `MochiPolygon.regular`

| Parameter | Type | Default | Description |
|---|---|---|---|
| `vertices` | `Int` | Required | Number of polygon sides (at least `3`). |
| `rounding` | `Float` | `0.2f` | Corner rounding radius ratio relative to the normalized circumradius. |
| `smoothing` | `Float` | `0.6f` | Corner-to-edge smoothing factor (`0f..1f`). |
| `rotationDegrees` | `Float` | `-90f` | Initial rotation in degrees; `-90f` places the first vertex at 12 o'clock. |

#### `MochiPolygon.star`

| Parameter | Type | Default | Description |
|---|---|---|---|
| `verticesPerRadius` | `Int` | Required | Number of outer star tips (total vertices equal `2 * verticesPerRadius`). |
| `innerRadius` | `Float` | `0.65f` | Ratio of inner valley radius to outer tip radius. |
| `rounding` | `Float` | `0.25f` | Corner rounding ratio on outer convex tips. |
| `smoothing` | `Float` | `0.6f` | Smoothing factor on outer convex tips. |
| `innerRounding` | `Float` | `rounding` | Corner rounding ratio on inner concave valleys. |
| `innerSmoothing` | `Float` | `smoothing` | Smoothing factor on inner concave valleys. |
| `rotationDegrees` | `Float` | `-90f` | Initial rotation in degrees; `-90f` aligns the first outer tip to 12 o'clock. |

#### `MochiPolygon.pill`

| Parameter | Type | Default | Description |
|---|---|---|---|
| `width` | `Float` | `1.6f` | Pre-normalization relative width of the pill. |
| `height` | `Float` | `1f` | Pre-normalization relative height of the pill. |
| `smoothing` | `Float` | `0.6f` | Cap smoothing factor. |

#### `MochiPolygon.vertices`

Available in `FloatArray` and `List<Offset>` overloads:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `points` | `FloatArray` / `List<Offset>` | Required | Interleaved `[x0, y0, x1, y1, ...]` coordinates (even length `>= 6`) or `Offset` list (at least 3 vertices), normalized into the unit box. |
| `rounding` | `Float` | `0f` | Uniform corner rounding ratio applied to every vertex. |
| `smoothing` | `Float` | `0.6f` | Corner smoothing factor (`0f..1f`). |

### `MochiExpressiveShapes` and Catalog Search

The `MochiExpressiveShapes` singleton exposes preset catalogs, corner-scale metadata, and ID / keyword lookup APIs:

| Member | Signature | Description |
|---|---|---|
| `Version` | `const val Version: String` | Catalog specification version (`"MD3E-Mochi-1.0"`). |
| `catalog` | `val catalog: ImmutableList<MochiShapeInfo>` | Metadata for all 40 preset shapes (35 MD3 Expressive + 5 Mochi extended). |
| `materialCatalog` | `val materialCatalog: ImmutableList<MochiShapeInfo>` | Subset containing only the 35 standard Material 3 Expressive shapes. |
| `cornerScaleCatalog` | `val cornerScaleCatalog: ImmutableList<MochiCornerScaleInfo>` | Metadata for all 9 corner tiers in `MochiTheme.shapes` (`extraSmall` through `full`). |
| `byId` | `fun byId(id: String): MochiShapeInfo?` | Resolves an entry by `PascalCase` ID or `kebab-case` name (case-, hyphen-, and underscore-insensitive); returns `null` if unknown. |
| `get` | `operator fun get(name: String): MochiPolygon?` | Resolves the `MochiPolygon` directly by name; returns `null` if unknown. |
| `search` | `fun search(query: String, category: MochiShapeCategory? = null, source: List<MochiShapeInfo> = catalog): List<MochiShapeInfo>` | Performs optional category filtering and ranked multi-term AND search across English and Chinese metadata. |
| `searchCorners` | `fun searchCorners(query: String): List<MochiCornerScaleInfo>` | Searches the 9 corner-scale tokens by tier name, `dp` value, or English/Chinese usage keywords. |

`MochiExpressiveShapes.search` parameters:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `query` | `String` | Required | Search query string (blank queries return all entries matching `source` and `category`). |
| `category` | `MochiShapeCategory?` | `null` | Optional category filter; `null` searches across all four categories. |
| `source` | `List<MochiShapeInfo>` | `catalog` | Entry list to search (pass `materialCatalog` to restrict results to the 35 standard shapes). |

`MochiShapeInfo` describes a single catalog entry:

| Member | Type | Description |
|---|---|---|
| `id` | `String` | Unique `PascalCase` identifier matching the singleton property name (such as `"Cookie9Sided"`). |
| `kebabName` | `String` | Lowercase hyphenated identifier (such as `"cookie-9-sided"`). |
| `titleZh` | `String` | Localized Chinese display title (such as `"九角曲奇"`). |
| `titleEn` | `String` | English display title (such as `"9-Sided Cookie"`). |
| `category` | `MochiShapeCategory` | Assigned category (`Geometric`, `CookieAndOrganic`, `BurstAndStar`, or `PlayfulAndSymbol`). |
| `shape` | `MochiPolygon` | Immutable polygon instance. |
| `tags` | `ImmutableList<String>` | English search tags. |
| `keywordsZh` | `ImmutableList<String>` | Chinese search keywords. |
| `isMaterialExpressive` | `Boolean` | `true` for the 35 standard Material 3 Expressive shapes; `false` for Mochi extended shapes. |

`MochiCornerScaleInfo` describes one corner size:

| Member | Type | Description |
|---|---|---|
| `id` | `String` | Token identifier matching `MochiTheme.shapes` property names (such as `"extraLarge"` or `"full"`). |
| `titleZh` | `String` | Localized Chinese scale name (such as `"特大圆角"`). |
| `radiusDp` | `Int` | Corner radius in `dp` (`-1` for capsule `full`, meaning half of the shorter side). |
| `usageZh` | `String` | Typical placement summary in Chinese. |
| `keywords` | `ImmutableList<String>` | Bilingual search keywords and `dp` literals. |

### `MochiShapeMorph` and Dynamic Shape State Functions

#### `MochiShapeMorph`

Computes feature correspondence between `start` and `end` once at construction time so repeated evaluations at arbitrary progress values require no topology re-matching:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `start` | `MochiPolygon` | Required | Starting polygon at `progress = 0f`. |
| `end` | `MochiPolygon` | Required | Target polygon at `progress = 1f`. |

`MochiShapeMorph.writePath` and `MochiShapeMorph.shape` parameters:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `progress` | `Float` | Required | Morph progress (nominally `0f..1f`, with built-in spring overshoot and `NaN` protection). |
| `path` | `Path` | Required (`writePath` only) | Destination `Path` receiving the interpolated contour. |
| `size` | `Size` | Required (`writePath` only) | Target pixel dimensions. |
| `rotationDegrees` | `Float` | `0f` | Clockwise rotation angle in degrees applied to the interpolated contour. |
| `scaleFactor` | `Float` | `1f` (`writePath` only) | Additional uniform scale factor around the center. |
| `aspectFit` | `Boolean` | `false` | Whether to fit proportionally by `min(width, height)` and center. |

#### `rememberMochiMorphShape`

Observes `target` changes and drives a continuous spring-animated morph from the previous polygon to the new `target`, returning a `Shape` suitable for `Modifier.clip`, `Modifier.background`, or `Modifier.graphicsLayer`:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `target` | `MochiPolygon` | Required | Active target polygon; changing it animates from the prior contour. |
| `spec` | `AnimationSpec<Float>` | `MochiShapeMorphDefaults.Spring` | Animation spec driving morph progress. |
| `rotationDegrees` | `Float` | `0f` | Additional clockwise rotation in degrees. |
| `aspectFit` | `Boolean` | `false` | Enables aspect-preserving centered fitting when `true`. |

#### `rememberMochiInteractivePolygonShape`

Morphs between three polygons based on `pressed` and `selected` control states (`pressed` takes precedence over `selected`):

| Parameter | Type | Default | Description |
|---|---|---|---|
| `pressed` | `Boolean` | Required | Whether the control is currently pressed. |
| `selected` | `Boolean` | `false` | Whether the control is currently selected or toggled on. |
| `restShape` | `MochiPolygon` | `MochiExpressiveShapes.Circle` | Resting polygon contour. |
| `pressedShape` | `MochiPolygon` | `MochiExpressiveShapes.Cookie4Sided` | Pressed polygon contour. |
| `selectedShape` | `MochiPolygon` | `MochiExpressiveShapes.Square` | Selected polygon contour. |
| `rotationDegrees` | `Float` | `0f` | Additional clockwise rotation in degrees. |
| `aspectFit` | `Boolean` | `false` | Enables aspect-preserving centered fitting when `true`. |

#### `rememberMochiAnimatedCornerShape`

Animates changes in corner size, either for all corners together or for each one:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `radius` | `Dp` | Required (uniform overload) | Target continuous corner radius shared by all four corners. |
| `topLeft` | `Dp` | Required (per-corner overload) | Target top-left corner radius. |
| `topRight` | `Dp` | Required (per-corner overload) | Target top-right corner radius. |
| `bottomRight` | `Dp` | Required (per-corner overload) | Target bottom-right corner radius. |
| `bottomLeft` | `Dp` | Required (per-corner overload) | Target bottom-left corner radius. |
| `spec` | `AnimationSpec<Dp>` | `MochiShapeMorphDefaults.CornerSpring` | Animation spec applied to each corner radius. |

### Border, Focus Ring, Superellipse, and Concentric Helpers (`ui.feice.mochi.shape`)

#### `Modifier.mochiBorder`

Draws an antialiased stroke inset by half the stroke width along `shape` without `clipPath` stair-stepping:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `width` | `Dp` | Required | Border stroke width; `<= 0.dp` skips drawing. |
| `color` | `Color` | Required | Border stroke color; `alpha == 0f` skips drawing. |
| `shape` | `Shape` | Required | Target `Shape` whose inset outline is stroked (`MochiRoundedRectangle`, `MochiCapsule`, `MochiPolygon`, etc.). |

#### `Modifier.mochiFocusRing`

An outline shown only when focus moves with the keyboard, not on mouse clicks or touch:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `shape` | `Shape` | `MochiCapsule` | Base outline from which the concentric ring radii are derived (`inset + width / 2`). |
| `width` | `Dp` | `MochiFocusRingDefaults.Width` | Stroke width of the focus ring (`<= 0.dp` skips drawing). |
| `inset` | `Dp` | `0.dp` | Signed radial offset relative to `shape` (positive insets inward, negative expands outward). |
| `color` | `Color` | `Color.Unspecified` | Ring stroke color; resolves `MochiFocusRingDefaults.color()` when `Color.Unspecified`. |

#### `MochiSuperellipse`

| Parameter | Type | Default | Description |
|---|---|---|---|
| `exponent` | `Float` | `5f` | Lamé exponent $n$ (clamped to `>= 2f`; `4f` is rounder, `5f` matches iOS app icon tiles, `>= 8f` approaches a square). |

#### `MochiConcentric` and `MochiConcentricContainer`

`MochiConcentric` members:

| Member | Signature | Description |
|---|---|---|
| `Minimum` | `val Minimum: Dp` | Minimum inner corner radius (`4.dp`) when `inset` exceeds `outer`. |
| `inner` | `fun inner(outer: Dp, inset: Dp, minimum: Dp = Minimum): Dp` | Computes `(outer - inset).coerceAtLeast(minimum)`. |
| `current` | `val current: Dp?` | Current concentric inner radius provided by an enclosing `MochiConcentricContainer`, or `null` outside one. |
| `shape` | `@Composable fun shape(fallback: Dp = 16.dp, extraInset: Dp = 0.dp): Shape` | Returns a shape concentric with the container, or `fallback` when there is none |

`MochiConcentricContainer` parameters:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `corner` | `Dp` | Required | Outer container corner radius. |
| `padding` | `Dp` | Required | Uniform inset between the outer container and nested child surfaces. |
| `content` | `@Composable () -> Unit` | Required | Child content receiving `MochiConcentric.inner(corner, padding)` via `MochiConcentric.current`. |

### Morphing Indicators and Morph Box (`ui.feice.mochi.basic`)

#### `MochiMorphIndicator`

Loading and progress indicator that morphs continuously across a sequence of polygons while rotating, with indeterminate and determinate (`progress: () -> Float`) overloads:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `progress` | `() -> Float` | Required for the version with progress | Current progress, `0f..1f` |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the indicator canvas. |
| `size` | `Dp` | `MochiMorphIndicatorDefaults.Size` | Overall width and height of the indicator. |
| `color` | `Color` | `Color.Unspecified` | Single-color override for the indicator glyph; falls back to `colors.indicatorColor` when `Color.Unspecified`. |
| `colors` | `MochiMorphIndicatorColors` | `MochiMorphIndicatorDefaults.colors()` | Foreground indicator color and container color pair. |
| `containerShape` | `Shape` | `MochiMorphIndicatorDefaults.ContainerShape` | Clip shape applied when `colors.containerColor` has non-zero alpha. |
| `polygons` | `ImmutableList<MochiPolygon>` | `MochiMorphIndicatorDefaults.IndeterminatePolygons` / `DeterminatePolygons` | Ordered polygon sequence (at least 2 items) traversed during cycling or progress mapping. |

#### `MochiContainedMorphIndicator`

Places `MochiMorphIndicator` inside a high-contrast circular backing container for legibility over imagery or busy cards, providing indeterminate and determinate overloads:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `progress` | `() -> Float` | Required (determinate overload) | Lambda returning current progress in `0f..1f`. |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the outer container. |
| `containerSize` | `Dp` | `MochiMorphIndicatorDefaults.ContainerSize` | Outer diameter of the backing container. |
| `indicatorSize` | `Dp` | `MochiMorphIndicatorDefaults.ContainedIndicatorSize` | Inner width and height of the morphing glyph. |
| `colors` | `MochiMorphIndicatorColors` | `MochiMorphIndicatorDefaults.containedColors()` | Foreground glyph and container colors (`onPrimaryContainer` on `primaryContainer` by default). |
| `containerShape` | `Shape` | `MochiMorphIndicatorDefaults.ContainerShape` | Clip shape of the outer backing container (`MochiCapsule`). |
| `polygons` | `ImmutableList<MochiPolygon>` | `MochiMorphIndicatorDefaults.IndeterminatePolygons` / `DeterminatePolygons` | Ordered polygon sequence used for morphing. |

`MochiMorphIndicatorColors` fields (`MochiMorphIndicatorDefaults.colors(...)` / `containedColors(...)`):

| Field | Default (`colors()` / `containedColors()`) | Description |
|---|---|---|
| `indicatorColor` | `colorScheme.primary` / `colorScheme.onPrimaryContainer` | Fill color of the morphing polygon glyph. |
| `containerColor` | `Color.Transparent` / `colorScheme.primaryContainer` | Background fill color of the outer container. |

#### `MochiMorphBox`

A container that changes shape. It either becomes `pressedShape` while pressed, or switches between `restShape` and `selectedShape` with `selected`. Without `onClick` it can't be tapped.

Single-target overload (`MochiMorphBox(shape, ...)`):

| Parameter | Type | Default | Description |
|---|---|---|---|
| `shape` | `MochiPolygon` | Required | Target polygon contour; changing it morphs in place. |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the box. |
| `onClick` | `(() -> Unit)?` | `null` | Optional click callback; `null` attaches no click gesture. |
| `enabled` | `Boolean` | `true` | Interactive enabled state; dims content and disables clicks when `false`. |
| `pressedShape` | `MochiPolygon?` | `null` | Optional polygon contour morphed into while pressed (`onClick != null && enabled`). |
| `colors` | `MochiMorphBoxColors` | `MochiMorphBoxDefaults.colors()` | Container, content, and border colors (`containerColor`, `contentColor`, `borderColor`). |
| `borderWidth` | `Dp` | `0.dp` | Antialiased border width drawn with `colors.borderColor` when `> 0.dp`. |
| `rotationDegrees` | `Float` | `0f` | Additional clockwise rotation angle in degrees. |
| `aspectFit` | `Boolean` | `false` | Preserves natural polygon aspect ratio centered inside non-square bounds when `true`. |
| `spec` | `AnimationSpec<Float>` | `MochiShapeMorphDefaults.Spring` | Animation spec for `shape` changes (press/release with `pressedShape` uses `PressDownSpring` / `PressReleaseSpring`). |
| `contentAlignment` | `Alignment` | `Alignment.Center` | Alignment of child content inside the box. |
| `content` | `@Composable BoxScope.() -> Unit` | `{}` | Box content slot (receives `colors.contentColor` via `LocalContentColor`). |

Three-state overload (`MochiMorphBox(selected = ..., ...)`):

| Parameter | Type | Default | Description |
|---|---|---|---|
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the box. |
| `onClick` | `(() -> Unit)?` | `null` | Optional click callback; `null` attaches no click gesture. |
| `selected` | `Boolean` | `false` | Whether the box is in the selected state (drives both shape and color transitions). |
| `enabled` | `Boolean` | `true` | Interactive enabled state; dims content and disables clicks when `false`. |
| `restShape` | `MochiPolygon` | `MochiMorphBoxDefaults.RestShape` | Resting polygon contour. |
| `pressedShape` | `MochiPolygon` | `MochiMorphBoxDefaults.PressedShape` | Pressed polygon contour. |
| `selectedShape` | `MochiPolygon` | `MochiMorphBoxDefaults.SelectedShape` | Selected polygon contour. |
| `colors` | `MochiMorphBoxColors` | `MochiMorphBoxDefaults.colors()` | Container, content, and border colors for resting and selected states. |
| `borderWidth` | `Dp` | `0.dp` | Antialiased border width drawn with `colors.borderColor` when `> 0.dp`. |
| `rotationDegrees` | `Float` | `0f` | Additional clockwise rotation angle in degrees. |
| `aspectFit` | `Boolean` | `false` | Preserves natural polygon aspect ratio centered inside non-square bounds when `true`. |
| `contentAlignment` | `Alignment` | `Alignment.Center` | Alignment of child content inside the box. |
| `content` | `@Composable BoxScope.() -> Unit` | Required | Box content slot (receives the animated state foreground color via `LocalContentColor`). |

`MochiMorphBoxColors` fields (`MochiMorphBoxDefaults.colors(...)`):

| Field | Default | Description |
|---|---|---|
| `containerColor` | `MochiTheme.colorScheme.secondaryContainer` | Resting container background color. |
| `contentColor` | `MochiTheme.colorScheme.onSecondaryContainer` | Resting foreground content color. |
| `selectedContainerColor` | `MochiTheme.colorScheme.primary` | Selected container background color (three-state overload). |
| `selectedContentColor` | `MochiTheme.colorScheme.onPrimary` | Selected foreground content color (three-state overload). |
| `borderColor` | `Color.Transparent` | Stroke color used when `borderWidth > 0.dp`. |

## Defaults

| Name | Value | Description |
|---|---|---|
| `MochiFocusRingDefaults.Width` | `2.dp` | Default stroke width of `Modifier.mochiFocusRing`. |
| `MochiFocusRingDefaults.color()` | `MochiTheme.colorScheme.primary` | Default focus ring color resolved from the active theme. |
| `MochiShapeMorphDefaults.Spring` | `MochiSprings.snappy(300)` | Default discrete polygon morph spring (`300ms` snappy response). |
| `MochiShapeMorphDefaults.PressDownSpring` | `MochiMotionTokens.PressDown` | Spring used when morphing into `pressedShape` on pointer down. |
| `MochiShapeMorphDefaults.PressReleaseSpring` | `MochiMotionTokens.PressRelease` | Spring used when releasing from `pressedShape`. |
| `MochiShapeMorphDefaults.SelectSpring` | `MochiMotionTokens.Control` | Spring used when toggling between `restShape` and `selectedShape`. |
| `MochiShapeMorphDefaults.CornerSpring` | `spring(dampingRatio = 0.8f, stiffness = 380f)` | Default spatial spring for animated corner radii. |
| `MochiMorphIndicatorDefaults.Size` | `38.dp` | Default width and height of standalone `MochiMorphIndicator`. |
| `MochiMorphIndicatorDefaults.ContainerSize` | `48.dp` | Outer container diameter of `MochiContainedMorphIndicator` (alias: `ContainedSize`). |
| `MochiMorphIndicatorDefaults.ContainedIndicatorSize` | `28.dp` | Inner morphing glyph size of `MochiContainedMorphIndicator`. |
| `MochiMorphIndicatorDefaults.ActiveIndicatorScale` | `38f / 48f` | Inner glyph ratio when `MochiMorphIndicator` draws a non-transparent `containerColor`. |
| `MochiMorphIndicatorDefaults.ContainerShape` | `MochiCapsule` | Default outer container clip shape for morphing indicators. |
| `MochiMorphIndicatorDefaults.IndeterminatePolygons` | 7-polygon `ImmutableList` | Default cycle: `SoftBurst`, `Cookie9Sided`, `Pentagon`, `Pill`, `Sunny`, `Cookie4Sided`, `Oval`. |
| `MochiMorphIndicatorDefaults.DeterminatePolygons` | 2-polygon `ImmutableList` | Default `0f..1f` progression from `Circle.rotated(18f)` to `SoftBurst`. |
| `MochiMorphBoxDefaults.Size` | `56.dp` | Recommended default side length for `MochiMorphBox`. |
| `MochiMorphBoxDefaults.RestShape` | `MochiExpressiveShapes.Circle` | Default resting contour in the three-state `MochiMorphBox`. |
| `MochiMorphBoxDefaults.PressedShape` | `MochiExpressiveShapes.Cookie4Sided` | Default pressed contour in the three-state `MochiMorphBox`. |
| `MochiMorphBoxDefaults.SelectedShape` | `MochiExpressiveShapes.Square` | Default selected contour in the three-state `MochiMorphBox`. |

## Geometry, Caching, and Spring Overshoot Protection

- **Keeping proportions**: shapes stretch to fill their container by default. To keep the original proportions in a rectangle, set `aspectFit = true`.
- **Springs that overshoot**: these are safe to use. The shape stays valid when progress goes slightly below `0f` or above `1f`.

## Search Ranking and Reduced Motion

- **Searching shapes**: `MochiExpressiveShapes.search` accepts English and Chinese names and several keywords. Results must match every keyword and are ordered as follows:
  1. Exact match on `id`, `kebabName`, `titleEn`, or `titleZh` (for example, `"sunny"` ranks `Sunny` ahead of `VerySunny`, and `"burst"` ranks `Burst` ahead of `SoftBurst`);
  2. Prefix match on identifier or title (for example, `"cir"` ranks `Circle` ahead of `SemiCircle` and `PixelCircle`);
  3. Substring match on identifier or title;
  4. Prefix/substring match on English `tags` or substring match on Chinese `keywordsZh` (such as `"曲奇"`, `"幽灵"`, `"四叶草"`, or `"像素"`).
  Ties preserve the deterministic order of `catalog`. `byId` and `get` resolve `"Cookie9Sided"`, `"cookie-9-sided"`, and `"cookie_9_sided"` identically.
- **Reduced motion and screen-reader semantics**: All dynamic shape state helpers and morphing indicators read `mochiReduceMotion()` (honoring `LocalMochiReduceMotion` first and falling back to system animator duration scale):
  - When reduced motion is active, `rememberMochiMorphShape`, `rememberMochiInteractivePolygonShape`, and `rememberMochiAnimatedCornerShape` snap immediately to the target contour without spring interpolation;
  - With reduced motion, loading icons stop rotating and morphing. Screen readers still announce loading and progress.

## Anti-Patterns

- Do not replace `MochiTheme.shapes` on cards, grouped list sections (`MochiListSection`), dialogs, or bottom sheets with `MochiPolygon`: large scrolling surfaces rely on `MochiRoundedRectangle`'s strictly convex paths for fast GPU rasterization.
- Do not clip multi-line body text directly to deeply concave star or cookie shapes (such as `Burst`, `VerySunny`, or `Clover8Leaf`), whose valleys truncate corner glyphs.
- Do not place multiple continuously spinning indeterminate `MochiMorphIndicator` instances on the same screen; for single-row inline loading inside lists, continue using `MochiListRow(loading = true)` or `MochiActivityIndicator` (see [Pull to refresh, empty state, and loading](refresh.md)).
