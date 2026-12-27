# Lightbox and Focus Lens

[Components](../../README.md#components)  /  [简体中文](../zh_CN/components/spotlight.md)

Two ways to look closer at an image:

- `MochiLightbox`: tap a thumbnail to open it full screen. Double-tap to zoom, and drag the image to close.
- `MochiFocusLens`: magnifies the area under your finger and blurs the rest, for checking details.

## Backdrop Blur Architecture and Reduced Motion

- Place `MochiLightbox` next to the page and after it, not inside it, or the background can't be blurred.
- Skiko and AndroidX API 29+ (GLSL required on API 29–30) support backdrop blur. The renderer selects `1×`, `2×` or `4×` downsampling based on the radius and clamps samples to the edge. When `MochiGraphics.blur` is false or a required backdrop is missing, the component uses `fallbackScrimColor`.
- **Reduced motion (`LocalMochiReduceMotion`)**: When system animations are disabled or `LocalMochiReduceMotion` is `true`, open and close transitions snap directly to `0f` or `1f` without springs, and `MochiFocusLens` omits pop-in scaling and edge rubber-banding.

---

## Lightbox (`MochiLightbox` & `Modifier.mochiLightboxSource`)

### Usage

```kotlin
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiLightbox
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.mochiLightboxSource
import ui.feice.mochi.basic.rememberMochiLightboxState
import ui.feice.mochi.effect.glass.mochiBackdropSource
import ui.feice.mochi.effect.glass.rememberMochiBackdrop
import ui.feice.mochi.shape.MochiRoundedRectangle

val backdrop = rememberMochiBackdrop()
val lightboxState = rememberMochiLightboxState()

Box(Modifier.fillMaxSize()) {
    // 1. Underlying page recorded into backdrop
    Box(
        Modifier
            .fillMaxSize()
            .mochiBackdropSource(backdrop),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            for ((id, bitmap) in photos) {
                Box(
                    Modifier
                        .weight(1f)
                        .aspectRatio(1f)
                        .mochiLightboxSource(lightboxState, key = id, cornerRadius = 16.dp)
                        .clip(MochiRoundedRectangle(16.dp))
                        .clickable { lightboxState.open(id) },
                ) {
                    Image(
                        bitmap = bitmap,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }

    // 2. Sibling full-screen lightbox overlay
    MochiLightbox(
        state = lightboxState,
        backdrop = backdrop,
        caption = { key ->
            Text(text = titles[key].orEmpty(), color = Color.White)
        },
    ) { key ->
        val bitmap: ImageBitmap? = photos[key]
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}
```

### Morphing, Drag-to-Dismiss, and Zoom

- Add `Modifier.mochiLightboxSource` to a thumbnail and the image grows from it, then shrinks back when closed.
- While not zoomed in, drag or flick the image up or down to close it. Tapping outside, the close button and Back also work.
- **Double-tap zoom and pan**: Double-tapping zooms to `2.2f` (`MochiLightboxDefaults.DoubleTapZoom`) biased toward the tap location with `MochiMotionTokens.Pop`, or resets to `1f` when already zoomed. While zoomed in, single-finger drag pans within the expanded media bounds instead of dragging to dismiss.

### State and Parameters

`rememberMochiLightboxState()` takes no parameters and returns a remembered `MochiLightboxState`.

`MochiLightboxState` members:

| Name | Type / Signature | Description |
|---|---|---|
| `activeKey` | `Any?` | Currently open media key, or `null` when closed. |
| `open(key)` | `fun open(key: Any)` | Opens the media item matching `key` (resuming in place if called mid-close on the same key). |
| `dismiss()` | `fun dismiss()` | Closes the active media viewer and morphs back to its registered source thumbnail. |
| `isItemHidden(key)` | `fun isItemHidden(key: Any): Boolean` | Returns `true` while `key` is actively displayed or animating back to its source thumbnail. |

`Modifier.mochiLightboxSource` parameters:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `state` | `MochiLightboxState` | Required | Target `MochiLightbox` state controller. |
| `key` | `Any` | Required | Unique media identifier matching `state.open(key)`. |
| `cornerRadius` | `Dp` | `16.dp` | Source thumbnail corner radius used as the start/end radius of the morph. |

`MochiLightbox` parameters:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `state` | `MochiLightboxState` | Required | Lightbox state controller created via `rememberMochiLightboxState()`. |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the full-screen viewer host. |
| `backdrop` | `MochiBackdrop?` | `LocalMochiBackdrop.current` | Sibling page backdrop blurred behind the media stage when `MochiGraphics.blur` is true. |
| `blurRadius` | `Dp` | `MochiLightboxDefaults.BlurRadius` | Full-screen backdrop Gaussian blur radius. |
| `targetAspectRatio` | `Float` | `4f / 3f` | Width-to-height aspect ratio of the centered full-screen media stage (clamped to `>= 0.2f`). |
| `colors` | `MochiLightboxColors` | `MochiLightboxDefaults.colors()` | Scrim, close-button container, and foreground chrome colors. |
| `dragProgressOverride` | `(() -> Float)?` | `null` | Optional normalized downward drag progress override (`0f..1f`) for deterministic frame testing. |
| `caption` | `(@Composable (key: Any) -> Unit)?` | `null` | Optional bottom caption slot inset by navigation bars, provided with `colors.chromeContentColor`. |
| `content` | `@Composable (key: Any) -> Unit` | Required | Media rendering slot for the active `key`. |

`MochiLightboxDefaults` constants:

| Name | Value | Description |
|---|---|---|
| `BlurRadius` | `24.dp` | Full-screen backdrop Gaussian blur radius. |
| `DismissDragThreshold` | `104.dp` | Vertical drag distance required to commit dismissal on release. |
| `DismissVelocityThreshold` | `880.dp` | Vertical fling velocity per second required to commit dismissal on release. |
| `DoubleTapZoom` | `2.2f` | Target zoom multiplier on double tap. |

`MochiLightboxDefaults.colors(...)` parameters (returns `@Immutable data class MochiLightboxColors`):

| Parameter | Type | Default | Description |
|---|---|---|---|
| `frostedScrimColor` | `Color` | `Color(0xFF0E1015)` at `72%` alpha (dark) / `56%` alpha (light) | Scrim tint drawn over an active frosted backdrop. |
| `fallbackScrimColor` | `Color` | `Color(0xFF0E1015)` at `92%` alpha | High-opacity scrim used when blur or the backdrop is unavailable. |
| `chromeContainerColor` | `Color` | `Color.White` at `16%` alpha | Circular background color of the `44.dp` top-end close button. |
| `chromeContentColor` | `Color` | `Color.White` | Foreground color of the close glyph and bottom `caption` slot. |

---

## Focus Lens (`MochiFocusLens`)

### Usage

```kotlin
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiFocusLens
import ui.feice.mochi.basic.rememberMochiFocusLensState
import ui.feice.mochi.shape.MochiRoundedRectangle

val lensState = rememberMochiFocusLensState(pinned = false)

MochiFocusLens(
    state = lensState,
    modifier = Modifier
        .fillMaxWidth()
        .height(236.dp)
        .clip(MochiRoundedRectangle(28.dp)),
) {
    Box(Modifier.fillMaxSize()) {
        Image(
            bitmap = photoBitmap,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
    }
}
```

### Two ways to show it

- **Press-to-activate vs. pinned draggable loupe**:
  - **While pressing (`pinned = false`)**: appears while the content is pressed and goes away on release. The lens sits above your finger so it isn't covered.
  - **Always shown (`pinned = true`)**: the lens stays on screen. Drag it, or tap elsewhere to move it there.

### State and Parameters

`rememberMochiFocusLensState` parameters:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `pinned` | `Boolean` | `false` | Whether the lens starts pinned on the canvas (`true`) or activates only while pressed (`false`). |
| `initialCenter` | `Offset` | `Offset.Unspecified` | Initial focal center in container pixels; resolves to the container center when unspecified. |

`MochiFocusLensState` members:

| Name | Type / Signature | Description |
|---|---|---|
| `pinned` | `Boolean` | Mutable flag controlling whether the lens stays persistently visible as a draggable loupe. |
| `pressing` | `Boolean` | Read-only flag indicating whether an active press gesture is holding the lens open. |
| `center` | `Offset` | Target focal center in container pixel coordinates. |
| `isVisible` | `Boolean` | Computed visibility (`pinned \|\| pressing`). |
| `focusAt(position, keepPinned)` | `fun focusAt(position: Offset, keepPinned: Boolean = pinned)` | Moves `center` to `position` and activates the lens (`pinned = true` if `keepPinned`, else `pressing = true`). |
| `dismiss()` | `fun dismiss()` | Hides the lens, clearing both `pressing` and `pinned`. |

`MochiFocusLens` parameters:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `state` | `MochiFocusLensState` | Required | Focus lens state controller created via `rememberMochiFocusLensState`. |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the lens host container. |
| `enabled` | `Boolean` | `true` | Enables press and drag pointer gestures on the canvas. |
| `lensSize` | `DpSize` | `MochiFocusLensDefaults.LensSize` | Aperture viewport width and height (clamped to `85%` of host dimensions). |
| `cornerRadius` | `Dp` | `MochiFocusLensDefaults.CornerRadius` | Corner radius of the lens aperture (half of `136.dp` forms a circle by default). |
| `magnification` | `Float` | `MochiFocusLensDefaults.Magnification` | Zoom factor applied to the sharp content inside the aperture (clamped to `>= 1f`). |
| `backdropBlur` | `Dp` | `MochiFocusLensDefaults.BackdropBlur` | Gaussian blur radius applied to the defocused outer canvas. |
| `fingerOffset` | `Dp` | `MochiFocusLensDefaults.FingerOffset` | Upward offset from the touch point to the lens center in press-to-activate mode (`pinned = false`). |
| `colors` | `MochiFocusLensColors` | `MochiFocusLensDefaults.colors()` | Lens backing, inner/outer rim, and defocused backdrop scrim colors. |
| `progressOverride` | `(() -> Float)?` | `null` | Optional external activation progress override (`0f..1f`) for deterministic frame testing. |
| `content` | `@Composable BoxScope.() -> Unit` | Required | Inspected canvas content recorded once per frame while active. |

`MochiFocusLensDefaults` constants:

| Name | Value | Description |
|---|---|---|
| `LensSize` | `DpSize(136.dp, 136.dp)` | Default lens aperture width and height. |
| `CornerRadius` | `68.dp` | Default aperture corner radius (circular at `136.dp × 136.dp`). |
| `Magnification` | `1.65f` | Default focal magnification inside the lens aperture. |
| `BackdropBlur` | `10.dp` | Default Gaussian blur radius for the defocused outer canvas. |
| `FingerOffset` | `52.dp` | Default upward finger clearance offset in press-to-activate mode. |

`MochiFocusLensDefaults.colors(...)` parameters (returns `@Immutable data class MochiFocusLensColors`):

| Parameter | Type | Default | Description |
|---|---|---|---|
| `lensBackgroundColor` | `Color` | `MochiDefaults.groupedContainer()` | Opaque backing fill inside the aperture so translucent content does not bleed blurred pixels through. |
| `innerRimColor` | `Color` | `Color.White` at `42%` alpha (dark) / `85%` alpha (light) | Inner `1.25.dp` inset Fresnel highlight stroke color. |
| `outerRimColor` | `Color` | `Color.White` at `18%` alpha (dark) / `Color.Black` at `12%` alpha (light) | Outer `1.dp` boundary stroke color separating the lens from the defocused backdrop. |
| `scrimColor` | `Color` | `Color.Black` at `24%` alpha (dark) / `surface` at `12%` alpha (light) | Light tint overlaid on the blurred outer canvas. |
| `fallbackScrimColor` | `Color` | `Color.Black` at `50%` alpha (dark) / `28%` alpha (light) | Outer spotlight dimming scrim used when blur is unavailable or disabled. |
