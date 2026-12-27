# Icons

[Components](../../README.md#components)  /  [简体中文](../zh_CN/components/icons.md)

Show icons by name, with 2,170 [Lucide](https://lucide.dev/icons) icons built in. Add the separate `mochi-icons` module to use them.

Use `MochiLucideIcon` in new code. Each icon comes in outline, filled and sharp styles. The older `MochiIonicon` and its icon names still work.

Usage is the same on every platform, except for methods that take a `Context`: desktop leaves that parameter out, for example `MochiLucide.vector("heart")`.

```kotlin
dependencies {
    implementation("io.github.feice11:mochi-icons:<version>")
}
```

## Usage

```kotlin
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import ui.feice.mochi.effect.content.MochiMorphIcon
import ui.feice.mochi.icons.MochiIconStyle
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.icons.rememberMochiLucideIcon

MochiLucideIcon("heart")                                   // Outline (1.5dp stroke), 22dp, current content color
MochiLucideIcon("heart", style = MochiIconStyle.Filled)    // Filled variant
MochiLucideIcon("chevron-right", optical = false)          // Glyph sized to typographic bounds
MochiLucideIcon("trash", contentDescription = "Delete")    // Accessibility label when icon is the sole button content

// Obtain an ImageVector for MochiMorphIcon or custom vector consumers
var liked by remember { mutableStateOf(false) }
val vector = rememberMochiLucideIcon(if (liked) "heart" else "heart-off")
if (vector != null) {
    MochiMorphIcon(vector)
}
```

## Parameters

### `MochiLucideIcon`

Draws a built-in Lucide icon (legacy alias: `MochiIonicon`). If `name` does not match any catalog entry or compatibility alias, Android debuggable builds (`FLAG_DEBUGGABLE`) throw an `IllegalStateException` so typos are caught early, whereas Android release builds and desktop JVM draw nothing silently.

| Parameter | Type | Default | Description |
|---|---|---|---|
| `name` | `String` | Required | Canonical Lucide name (such as `"heart"` or `"chevron-right"`), or a legacy Ionicons name / `-outline` / `-sharp` suffixed alias. |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the icon layout box. |
| `style` | `MochiIconStyle` | `LocalMochiIconStyle.current` | Icon style; overridden when `name` explicitly ends with `-outline` or `-sharp`. |
| `tint` | `Color` | `LocalContentColor.current` | Tint color applied to the vector painter. |
| `size` | `Dp` | `MochiLucideDefaults.Size` | Width and height of the icon. |
| `contentDescription` | `String?` | `null` | Accessibility label for screen readers; leave `null` when adjacent text already labels the control. |
| `optical` | `Boolean` | `true` | Normalizes perceived ink area and visual center when `true`. |

### `rememberMochiLucideIcon`

Gets an icon by name, or `null` if there is none. If you provided your own icons with `ProvideMochiIcons`, those come first.

| Parameter | Type | Default | Description |
|---|---|---|---|
| `name` | `String` | Required | Canonical Lucide name or legacy alias; returns `null` when unknown. |
| `style` | `MochiIconStyle` | `LocalMochiIconStyle.current` | Icon style. |
| `optical` | `Boolean` | `true` | Enables ink-area optical normalization when `true`. |

### `MochiLucide` and `MochiIconInfo`

The `MochiLucide` singleton exposes non-composable catalog inspection, search, vector construction, background preloading, and a ready-made `MochiIconProvider`:

| Member | Signature | Description |
|---|---|---|
| `Provider` | `val Provider: MochiIconProvider` | Built-in `MochiIconProvider` backed by the Lucide store for `ProvideMochiIcons(MochiLucide.Provider)`. |
| `catalog` | `fun catalog(context: Context): List<MochiIconInfo>` | Returns all 2,170 canonical icon metadata entries sorted by name (reads asset files on first call; run off the main thread). |
| `exists` | `fun exists(context: Context, name: String): Boolean` | Returns `true` if the canonical Lucide name or legacy alias resolves. |
| `resolveName` | `fun resolveName(context: Context, name: String): String?` | Resolves an icon name, official alias, or legacy Ionicons name to its canonical Lucide name, or `null` if unknown. |
| `vector` | `fun vector(context: Context, name: String, style: MochiIconStyle = MochiIconStyle.Outline, weight: FontWeight = FontWeight.Normal, optical: Boolean = true): ImageVector?` | Builds or retrieves a cached `ImageVector`; returns `null` if `name` is unknown. |
| `search` | `fun search(catalog: List<MochiIconInfo>, query: String): List<MochiIconInfo>` | Performs case-insensitive multi-term AND matching across `name`, English `tags`, and Chinese `keywordsZh`. |
| `preload` | `suspend fun preload(context: Context)` | Warms the raw path table, alias map, and bilingual search index on `Dispatchers.IO`. |

`MochiIonicons`, used by older code, still finds icons by their old names. Use `MochiLucide` in new code.

`MochiIconInfo` describes a single catalog entry:

| Member | Type / Signature | Description |
|---|---|---|
| `name` | `String` | Canonical Lucide icon name (such as `"heart"`). |
| `tags` | `List<String>` | Upstream Lucide English search tags. |
| `keywordsZh` | `List<String>` | Built-in Chinese search keywords. |
| `has` | `fun has(style: MochiIconStyle): Boolean` | Returns `true` if this icon supports the specified `MochiIconStyle`. |

### Theme Icon Hooks (`ui.feice.mochi.theme`)

The core library provides the following interfaces, composables, and `CompositionLocal`s for app-wide style defaults, custom icon packs, symbol stroke weights, and draw-in animations:

| Name | Type / Signature | Description |
|---|---|---|
| `MochiIconProvider` | `fun interface` (`@Composable fun resolve(key: String, filled: Boolean): ImageVector?`) | Resolves custom vectors by semantic key or Lucide name; return `null` to keep the default icon. |
| `ProvideMochiIcons` | `@Composable fun ProvideMochiIcons(provider: MochiIconProvider?, content: @Composable () -> Unit)` | Installs a `MochiIconProvider` for `content` without altering component geometry or interaction. |
| `MochiIcon` | `@Composable fun MochiIcon(key: String, modifier: Modifier = Modifier, tint: Color = LocalContentColor.current, filled: Boolean = false, contentDescription: String? = null, fallback: @Composable (Modifier) -> Unit)` | Internal component icon slot helper: draws the vector from `LocalMochiIconProvider` if resolved, or invokes `fallback` directly. |

| `CompositionLocal` | Type | Default | Description |
|---|---|---|---|
| `LocalMochiIconStyle` | `ProvidableCompositionLocal<MochiIconStyle>` | `MochiIconStyle.Outline` | Default `MochiIconStyle` read by `MochiLucideIcon` and `rememberMochiLucideIcon` (in `ui.feice.mochi.icons`). |
| `LocalMochiIconProvider` | `ProvidableCompositionLocal<MochiIconProvider?>` | `null` | Currently installed custom icon provider. |
| `LocalMochiSymbolWeight` | `ProvidableCompositionLocal<FontWeight>` | `FontWeight.Normal` | Typographic weight tracked by stroke icons; list rows automatically provide their title weight. |
| `LocalMochiIconDraw` | `ProvidableCompositionLocal<(() -> Float)?>` | `null` | Draw-in progress lambda (`0f..1f`); `null` renders the completed icon immediately. |

## Defaults

| Name | Value | Description |
|---|---|---|
| `MochiLucideDefaults.Size` | `22.dp` | Standard symbol frame size next to `17sp` body text (also `MochiIoniconDefaults.Size`). |
| `MochiLucide.Version` | `"1.86.0"` | Bundled Lucide release version (also `MochiIonicons.Version`). |

## Styles

`MochiIconStyle` selects between three drawing styles synthesized from Lucide's `24×24` geometry:

| Style | Typical Placement |
|---|---|
| `MochiIconStyle.Outline` | Menu items, toolbar buttons, unselected bottom tabs, and leading list symbols (`MochiListLeadingStyle.Symbol`) using `1.5dp` rounded strokes. |
| `MochiIconStyle.Filled` | Settings-style colored icon tiles (`MochiListLeadingStyle.Tile`), selected bottom tabs, and active toggles. Frequently used closed shapes (`heart`, `star`, `bell`, `play`, `pause`, `lock`, `shield-check`, `pin`, `bookmark`, etc.) use true filled variants with even-odd inner cutouts; other open line icons increase stroke width to `2.25dp` (`1.5×`) so they do not look thin on colored tiles and selected tabs. |
| `MochiIconStyle.Sharp` | Square-capped (`StrokeCap.Square`), miter-joined (`StrokeJoin.Miter`, `strokeLineMiter = 4f`) stroke geometry; when the whole app uses it, provide it once via `LocalMochiIconStyle`, and do not mix with `Outline` or `Filled`. |

Passing an explicit legacy suffixed name such as `"heart-outline"` or `"heart-sharp"` honors that suffix and ignores `style`.

## Size, Weight, and Optical Normalization

`MochiLucideIcon` defaults to `22.dp`, matching the symbol proportion next to `17sp` iOS body text. Inside `MochiListRow`, the row container manages leading icon sizing (`28.dp` icon tiles or `24.dp` symbol slots).

Stroke paths read `LocalMochiSymbolWeight` and interpolate stroke width across `FontWeight` `100..900` (`FontWeight.Normal` = `1f`), so symbols next to bold or semibold titles get thicker, as in SF Symbols. Solid fill contours keep their outer bounds.

When `optical = true`, the builder measures the ink bounding box (including half stroke width), scales each icon to a uniform target ink area (clamped to `0.85f..1.3f` within a maximum side bound), and aligns the midpoint between the bounding-box center and the rendered ink centroid to the canvas center. Pass `optical = false` for chevrons, checkmarks, close buttons, and plus signs that must stay locked to typographic cap bounds.

## Catalog Search and Preloading

The example app's Icons screen groups all 2,170 entries alphabetically with a scrubbable index bar, supports English and Chinese search, previews all three styles and stroke weights, and copies call-site snippets.

Programmatically, `MochiLucide.search(catalog, query)` splits whitespace-separated terms, requires every term to match, and ranks results into four tiers: exact name match, name prefix, name substring, and English tag prefix or Chinese keyword substring, breaking ties alphabetically.

Icons are read on first use. To show the first screen sooner, call `MochiLucide.preload(context)` in a background coroutine after the app starts.

## Custom Icon Providers and Draw-In Animation

To use your own icons, add `ProvideMochiIcons(provider)` at the root and return `null` for any you don't supply to keep the built-in ones. With `MochiLucide.Provider`, icons inside components such as the search bar and back button also come from `mochi-icons`.

In the `icon` slot of `MochiDialog`, icons are drawn stroke by stroke. Outline icons such as `"triangle-exclamation-point"` show it best. Your own icons can read `LocalMochiIconDraw.current` to do the same.

## Anti-Patterns

- Do not pull in Material Icons, hand-draw raw `Path`s for standard UI glyphs, or use emoji or text characters (such as checkmarks, crosses, or angle brackets) as icons.
- Do not use a `sparkles` icon as a generic label for AI features; pick an icon that communicates the specific action or content.
- Do not mix `Outline`, `Filled`, and `Sharp` icons on the same screen for decorative variety.
