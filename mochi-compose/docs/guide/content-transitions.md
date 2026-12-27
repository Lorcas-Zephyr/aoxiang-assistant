# Content transitions

[Guides](../../README.md#guides)  /  [简体中文](../zh_CN/guide/content-transitions.md)

Discrete content changes in Mochi components do not swap abruptly: icons, labels, badges, and numbers change through in-place path morphing, blur replacement, or rolling digit wheels. Values that change every frame during a drag (such as a live slider readout) update immediately so they do not lag behind the finger. Content transition APIs live in `ui.feice.mochi.effect.content` (with spring and accessibility helpers in `ui.feice.mochi.anim`).

| Scenario | API | Behavior |
|---|---|---|
| Icon swap | `MochiMorphIcon` | In-place contour-paired path morphing (SF Symbols Magic Replace style) with a subtle midpoint blur |
| Icon draw | `MochiDrawIcon` | Draws or erases stroked contours sequentially along their path (SF Symbols Draw On / Off style) while fading fills |
| Icon bounce | `Modifier.mochiBounce` | Quick squash followed by an underdamped spring rebound whenever `trigger` changes (SF Symbols Bounce style) |
| Text change | `MochiBlurText` | Blurs, shrinks, and fades old text out while sharpening new text in place |
| Appear / disappear next to other content | `MochiRoomVisibility` | Opens the space first and pushes neighbors away, then brings the content in. No blur |
| Change place | `Modifier.mochiShift` | Slides from the old position to the new one after wrapping, removal or sorting |
| Text with a direction | `MochiRollText` | The old text leaves on one side, the new one follows from the other, and the width animates |
| Appear / disappear when floating | `MochiBlurVisibility` | Grows from a smaller, blurred, transparent state and reverses on exit, smoothly pushing neighbors |
| Arbitrary content | `MochiBlurCrossfade` | General-purpose in-place blur crossfade underlying `MochiBlurText` and `MochiBlurVisibility` |
| Numeric change | `MochiCounterText` | Changed digits turn on `0–9` arc wheels with speed-linked blur and a slight landing bounce |
| Streaming text | `MochiFlyInText` | Appended characters fly in from up close like a curling paper strip and flatten on landing; replaced text backs away and fades |
| Paced streaming text | `MochiStreamingText` | Reveal a transcript at regular intervals as batches arrive and apply corrections to the visible text immediately |
| Staggered text reveal | `MochiBlurRevealText` | Reveals or hides text unit by unit (`Character`, `Word`, `Line`) with staggered blur and vertical slide |
| Scroll-linked reveal | `Modifier.mochiBlurReveal` | Drives alpha, blur, and vertical offset directly from a continuous `0f..1f` progress with zero timer lag |
| Depth portal swap | `MochiBlurPortal` | Transitions full panes along the z-axis (`0.92f` far / `1.06f` near) with continuous blur and optional swipe-back |
| Progressive image | `MochiProgressiveImage` | Sharpens a loaded `ImageBitmap` out of a blurred thumbnail or placeholder (`createMochiBlurThumbnail`) |
| Directional blur | `Modifier.mochiAxisBlur` | Applies independent horizontal and vertical Gaussian blur radii (`radiusX`, `radiusY`) |

## Making room, changing places and rolling text

When a badge joins a row or a filter is removed, the content around it should step aside or close the gap. These three animations use no blur and share one rhythm, so they work together.

```kotlin
// Pushes the text after it away, then lets it come back. Keep the gap inside the content
Row {
    Text("Inbox")
    MochiRoomVisibility(hasUnread) {
        Text("3 new", Modifier.padding(start = 8.dp))
    }
    Text("Today")
}

// Each row slides to its new place when the order changes
Column {
    cities.forEach { city ->
        key(city.id) { CityRow(city, Modifier.mochiShift()) }
    }
}

// Going back moves the other way
MochiRollText(dayName, forward = movedForward)
```

- Pass `axis = MochiRoomAxis.Vertical` inside a `Column`.
- `mochiShift` relies on `key` to recognize an element. Without it you see content being swapped, not moved.
- Lazy lists and grids have their own `Modifier.animateItem()`. Do not add `mochiShift` there.
- `MochiChipGroup` already moves its chips. Wrap each chip in `key` when chips can be added or removed.
- With reduced motion on, all three jump straight to the end.

### Which one to use

Choose by how the element relates to its surroundings. Do not use blur for everything.

| What happens | Use |
|---|---|
| An element squeezes in beside others, or leaves | `MochiRoomVisibility` |
| The element stays but moves elsewhere | `Modifier.mochiShift` |
| Text has an order, such as dates, steps or tab names | `MochiRollText` |
| A status changes in place with no direction, such as "Connecting" to "Connected" | `MochiBlurText` |
| It floats above content and nothing has to move, such as a hint | `MochiBlurVisibility` |
| A number changes | `MochiCounterText` |

## Icon morph, draw & bounce

### In-place morph (`MochiMorphIcon`)

```kotlin
MochiMorphIcon(
    icon = if (isDark) moonVector else sunVector,
    tint = MochiTheme.colorScheme.onSurface,
    size = 24.dp,
)
```

`MochiMorphIcon` decomposes an `ImageVector` into contours (applying group translations, scales, and rotations) and samples `96` evenly spaced points along each contour:

- **Same-kind contour pairing**: Filled contours pair only with fills and stroked contours pair only with strokes, matched greedily by center distance plus arc-length difference. Closed contours rotate their start index to minimize point travel while preserving winding direction so cut-out holes stay intact.
- **Unpaired strokes & midpoint blur**: Unpaired contours grow from or collapse into their own centroid while stroke widths interpolate continuously. A continuous sine-shaped blur via `mochiBlur(continuous = true)` padded by `3σ` (`1.75dp` peak by default) softens intermediate geometry. Changing `icon` mid-animation retargets from the current interpolated shape.
- **Dissimilar icons**: When two icons share too little geometry for a clean path morph, use blur replacement instead: `MochiBlurCrossfade(iconName) { MochiLucideIcon(it, size = 24.dp) }`.

| Parameter | Type | Default | Description |
|---|---|---|---|
| `icon` | `ImageVector` | Required | Target vector icon |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the icon canvas |
| `tint` | `Color` | `LocalContentColor.current` | Uniform tint color applied across the icon |
| `size` | `Dp` | `24.dp` | Icon side length; the vector's own viewport scales to fit |
| `spec` | `AnimationSpec<Float>` | `MochiMorphIconDefaults.Spring` | Morph spring, defaulting to `mochiSpring(440, bounce = 0.10)` |
| `blur` | `Dp` | `MochiMorphIconDefaults.Blur` (`1.75.dp`) | Peak continuous blur radius at the midpoint of the morph when `MochiGraphics.blur` is true |

### Sequential stroke draw (`MochiDrawIcon`)

```kotlin
MochiDrawIcon(
    icon = checkVector,
    drawn = isCompleted,
    size = 32.dp,
    initiallyDrawn = false,
)
```

When `drawn` becomes `true`, stroked contours trace from start to end along their path direction, staggered by `stagger` (`0.12f` of total progress by default); when `false`, strokes erase in reverse while filled contours fade in and out. Pass `initiallyDrawn = false` to animate the draw-on immediately on first composition. Defaults to the critically damped `MochiDrawIconDefaults.Spring` (`0.7s` response, `1f` damping).

### Triggered bounce (`Modifier.mochiBounce`)

```kotlin
MochiLucideIcon(
    name = "heart",
    modifier = Modifier.mochiBounce(trigger = tapCount.takeIf { it > 0 }, depth = 0.2f),
)
```

Whenever `trigger` changes to a new non-`null`, non-`false` value, the element compresses to `1 - depth` (`0.8f` by default) over `70ms` and rebounds to `1f` with `MochiMotionTokens.Bounce` (`0.34s` response, `0.55f` damping ratio). Initial composition does not trigger a bounce. Commonly applied to tapped action icons and newly selected tab bar icons.

## Blur replacement

`MochiBlurText`, `MochiBlurVisibility`, and `MochiBlurCrossfade` overlap outgoing and incoming content in place:

```kotlin
// Text replacement (identical text does not replay)
MochiBlurText(
    text = statusText,
    style = MochiTheme.textStyles.body,
)

// Appear / disappear (occupied size interpolates smoothly between 0 and content size)
MochiBlurVisibility(visible = hasUnread) {
    MochiBadge(text = "New")
}

// Arbitrary state replacement
MochiBlurCrossfade(
    targetState = currentStage,
    transition = MochiBlurTransitions.Replace,
    contentAlignment = Alignment.CenterStart,
) { stage ->
    StageSummary(stage)
}
```

Outgoing and incoming layers overlap with asymmetric timing and phase-staggered curves: the outgoing slot exits in `280ms` (critically damped) so it clears early, while the incoming slot settles in `480ms` (critically damped, aligned with SwiftUI `Spring.smooth`). Alpha follows `smoothstep(0f, 0.86f, p)` to reach full contrast before sharpening finishes, while blur follows `blur * (1f - p^1.6f)` continuously—defocusing outgoing edges immediately and pulling incoming content into sharp focus without a mid-transition contrast drop. The offscreen blur layer pads all four sides by `3σ + overflow` and applies layer alpha directly to that padded buffer so soft halos are not clipped to the element's tight bounds. When outgoing and incoming items share identical dimensions, parent relayout is skipped; when sizes differ, occupied width and height blend by visibility weight. Reverting to a previous state mid-flight resumes from the current progress and velocity.

### `MochiBlurTransition` parameters

| Parameter | Type | Default | Description |
|---|---|---|---|
| `blur` | `Dp` | `7.dp` | Blur radius when hidden when `MochiGraphics.blur` is true (approximate fit to iOS `.blurReplace`). Without blur, transitions keep alpha, scale, and slide. |
| `scale` | `Float` | `0.86f` | Initial scale for incoming content (also outgoing target scale by default, matching `.blurReplace(.downUp)`) |
| `slide` | `Float` | `0f` | Vertical offset when hidden as a fraction of content height along `direction` (`+1` up, `-1` down, `0` in place) |
| `enter` | `AnimationSpec<Float>` | `MochiSprings.smooth(480)` | Incoming animation spec (critically damped by default; presets with bounce clamp alpha and blur to `0..1` while scale and slide reflect the slight overshoot) |
| `exit` | `AnimationSpec<Float>` | `MochiSprings.smooth(280)` | Outgoing animation spec, faster than `enter` so old content clears early |
| `overflow` | `Dp` | `0.dp` | Extra margin drawn outside layout bounds in addition to automatic `3σ` blur padding; pass `mochiGlassOverflow()` when wrapping liquid glass so outer shadows are not clipped |
| `exitScale` | `Float` | `scale` | Outgoing target scale; set above `1f` (such as `1.12f`) for `.blurReplace(.upUp)` forward-dissolve scaling, or pair with `scale` for depth transitions |

### `MochiBlurTransitions` presets

| Preset | `blur` | `scale` / `exitScale` | `slide` | Enter / exit timing | Primary use case |
|---|---|---|---|---|---|
| `Replace` | `7.dp` | `0.86f` / `0.86f` | `0f` | `smooth(480)` / `smooth(280)` | Standard button labels, trailing row values, and icon swaps (default for `MochiBlurText` and `MochiBlurCrossfade`) |
| `Appear` | `9.dp` | `0.78f` / `0.78f` | `0f` | `mochiSpring(460, 0.08)` / `smooth(280)` | Badges, inline hints, and status chips appearing or disappearing (default for `MochiBlurVisibility`) |
| `Subtle` | `3.5.dp` | `0.96f` / `0.96f` | `0f` | `smooth(320)` / `smooth(200)` | High-frequency multi-item text updates while typing (IME candidates, search suggestions, live filters) |
| `Depth` | `0.dp` | `1.04f` / `0.95f` | `0f` | `60ms` delayed `smooth(380)` / `smooth(220)` | Receding-depth panel swaps (such as keyboard to emoji panel) or zero-blur rapid switches; use `Depth.copy(blur = 4.dp)` on a focal element if blur is desired |
| `Counter` | `5.dp` | `0.94f` / `0.94f` | `0.55f` | `mochiSpring(440, 0.14)` / `smooth(280)` | Directional vertical slide with restrained landing bounce for companion symbols and digits (default for `MochiCounterText`) |

## Counter text

`MochiCounterText` animates numeric strings digit by digit for counts, prices, timers, and percentages:

```kotlin
// Automatic direction from absolute value comparison (up when growing, down when shrinking)
MochiCounterText(value = count.toLong())

// Custom currency or thousands formatting
MochiCounterText(
    value = cents,
    format = { "$" + NumberFormat.getInstance().format(it / 100) },
)

// Pre-formatted string with explicit direction (+1 forward, -1 backward, 0 shortest path)
MochiCounterText(
    text = "%02d:%02d".format(minutes, seconds),
    direction = 1,
)
```

- **Right-aligned digit wheels**: Characters align from the right so only changed places roll. Each digit is a `0–9` cyclic wheel rendered along an arc (changing `6` to `1` rolls through `5, 4, 3, 2`); higher rotational speed shrinks, fades, and blurs the wheel via continuous `mochiBlur`, sharpening completely at rest.
- **Consistent overshoot & momentum**: The wheel spring solves from remaining steps and current velocity so a 1-step roll and a 9-step roll overshoot by the same ~`0.09` steps without dragging on long jumps. Rapid updates preserve momentum, and direction reversals hold the motion-blur level so digits never flash sharp mid-turn.
- **Digit count & tabular alignment**: Added leading digits rise from below while expanding width from `0`, and removed digits sink back to `0` width, sliding neighbors smoothly. Non-digit characters (`$`, commas, units) blur-replace using `transition`. Tabular numerals (`tnum`) are enabled automatically to prevent horizontal jitter, and accessibility semantics expose the full string as one node.

## Streaming fly-in text (`MochiFlyInText`)

`MochiFlyInText` animates single-line text that grows incrementally, such as live speech transcripts, token-streamed replies, or composing pinyin. Use `MochiBlurText` when replacing an entire phrase at once.

```kotlin
MochiFlyInText(text = partialTranscript)

MochiFlyInText(
    text = composingPinyin,
    style = MochiTheme.textStyles.body,
    leadingGap = 8.dp,
    motionBlur = false,
)
```

| Parameter | Type | Default | Description |
|---|---|---|---|
| `text` | `String` | Required | Current streaming text (split by Unicode code points so surrogate pairs stay intact) |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the line |
| `color` | `Color` | `Color.Unspecified` | Text color; falls back to `style.color` then `LocalContentColor.current` |
| `style` | `TextStyle` | `LocalTextStyle.current` | Single-line text style |
| `leadingGap` | `Dp` | `0.dp` | Leading spacing reserved when `text` is non-empty; collapses to `0` when empty |
| `motionBlur` | `Boolean` | `true` | Blends pre-blurred glyph bitmaps at high velocity; set `false` for short, rapidly mutating text such as composing pinyin |

- **Soft paper-strip flight & mid-stream edits**: Unchanged leading characters stay fixed while appended characters launch left-to-right `45ms` apart, curling flat from the baseline through a perspective `drawBitmapMesh` grid and landing on a `0.45`-damped spring with ~`20%` overshoot squash. When earlier characters are revised, settled old segments recede upward and fade out while characters replaced mid-flight hand their spring progress directly to the incoming glyph and fade over `140ms` without interrupting the wave.
- **Single-line overflow & clip bounds**: When text exceeds available width, the latest characters stay right-aligned with a `28dp` left fade mask and spring-driven horizontal scroll; clearing `text` fades old glyphs away and shrinks width to `0`. Because flying glyphs project larger and lower than the resting line, avoid clipping the top, bottom, or left edges on parent containers.
- Both targets mix sharp and half-resolution blurred glyph bitmaps according to velocity. The LRU cache holds `96` glyphs. Settled text uses a single text draw. This works even on AndroidX below API 31 because it does not require `RenderEffect`.

## Paced streaming text (`MochiStreamingText`)

Use `ui.feice.mochi.effect.content.MochiStreamingText` for a single-line transcript that arrives in batches. Pass the **full text so far** on each update, for example “Thursday” followed by “Thursday at 3 pm”. If the source emits fragments, append them to the transcript before passing it in.

```kotlin
MochiStreamingText(
    text = partialTranscript,
    style = MochiTheme.textStyles.body,
    intervalMillis = 60,
)
```

Text present on first composition appears immediately. Appending a batch extends the queue without restarting the clock. Correcting “3 pm” to “4 pm” updates the visible portion immediately and replaces any pending text. Pass an empty string to clear the queue. Reduced motion shows the whole line at once. Turning motion back on leaves it in place. Screen readers always get the full transcript received so far.

The line uses the same flight, correction and overflow effects as `MochiFlyInText` with or without glass materials. Line breaks become spaces. The platform’s character boundaries keep surrogate pairs and accented letters together, with extra handling for common zero-width joiner sequences. A trailing high surrogate or joiner waits for the next batch.

| Parameter | Type | Default | Description |
|---|---|---|---|
| `text` | `String` | Required | Full transcript so far |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the line |
| `color` | `Color` | `Color.Unspecified` | Falls back to `style.color` and then `LocalContentColor.current` |
| `style` | `TextStyle` | `LocalTextStyle.current` | Single-line text style |
| `leadingGap` | `Dp` | `0.dp` | Space at the start of a non-empty line |
| `motionBlur` | `Boolean` | `true` | Enables motion blur during flight without changing the output rate |
| `intervalMillis` | `Int` | `MochiStreamingTextDefaults.IntervalMillis` | Positive interval in milliseconds between character groups |

| Name | Value | Description |
|---|---|---|
| `MochiStreamingTextDefaults.IntervalMillis` | `45` | Matches the default flight interval of `MochiFlyInText` |

## Scroll-linked reveal (`mochiBlurReveal`)

Use `mochiBlurReveal` for elements whose visibility tracks scroll position continuously (such as collapsing large titles and navigation bar titles), mapping a `0f..1f` progress directly to alpha, blur, and vertical offset with no timer:

```kotlin
// Preferred: Modifier version caches blurred textures across scroll translations
Text(
    text = title,
    modifier = Modifier.mochiBlurReveal(
        visible = { collapseProgress() },
        blur = 4.dp,
        rise = 6.dp,
    ),
)

// Combine with scale or other transforms in an outer graphicsLayer
Box(
    Modifier
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .mochiBlurReveal(visible = { progress }),
)
```

`visible` is evaluated during placement and draw without recomposing. Prefer `Modifier.mochiBlurReveal` for blur on all supported renderers. `GraphicsLayerScope.mochiBlurReveal(visible, blur = 4.dp, rise = 0.dp)` sets properties on an existing `graphicsLayer`. On AndroidX API 29–30 this overload cannot capture the layer for GLSL, so it skips blur. On API 31+ a moving or scaling layer with `RenderEffect` may recompute blur each frame.

### Staggered text reveal (`MochiBlurRevealText`)

`MochiBlurRevealText` reveals or hides static text unit by unit (`MochiBlurRevealUnit.Character`, `Word`, or `Line`) with staggered blur, opacity, and vertical slide—or scrubs continuously when `progress` (`0f..1f`) is supplied:

```kotlin
MochiBlurRevealText(
    text = headline,
    visible = shown,
    unit = MochiBlurRevealUnit.Word,
    style = MochiTheme.textStyles.headlineSmall,
)
```

| Parameter | Type | Default | Description |
|---|---|---|---|
| `text` | `String` | Required | Text to segment and reveal |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the text layout |
| `visible` | `Boolean` | `true` | Target visibility when driven by internal spring timing |
| `trigger` | `Any` | `Unit` | Replays the staggered reveal when changed while `visible` is `true` |
| `progress` | `(() -> Float)?` | `null` | Optional manual `0f..1f` progress lambda overriding internal timing |
| `unit` | `MochiBlurRevealUnit` | `MochiBlurRevealUnit.Character` | Segmentation unit: `Character`, `Word`, or `Line` |
| `maxBlur` | `Dp` | `MochiBlurRevealDefaults.MaxBlur` (`10.dp`) | Peak blur radius while hidden |
| `slideOffset` | `Dp` | `MochiBlurRevealDefaults.SlideOffset` (`8.dp`) | Vertical slide distance while hidden |
| `staggerMillis` | `Int` | `75` for `Line`, `28` otherwise | Delay in milliseconds between consecutive units |
| `color` | `Color` | `Color.Unspecified` | Text color override |
| `style` | `TextStyle` | `LocalTextStyle.current` | Text style |
| `maxLines` | `Int` | `Int.MAX_VALUE` | Maximum line count |

## Depth portal & progressive image

### Depth portal (`MochiBlurPortal`)

`MochiBlurPortal` transitions sub-panes or drill-down stages along depth (`FarScale = 0.92f` to `NearScale = 1.06f`) with continuous defocus (`MaxBlur = 14.dp`) and optional horizontal swipe-back preview:

```kotlin
MochiBlurPortal(
    targetState = step,
    forward = step >= previousStep,
    swipeBackEnabled = step > 0,
    previousState = (step - 1).takeIf { it >= 0 },
    onSwipeBack = { step-- },
) { current ->
    StepPane(current)
}
```

| Parameter | Type | Default | Description |
|---|---|---|---|
| `targetState` | `T` | Required | Active pane state |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the portal container |
| `forward` | `Boolean` | `true` | `true` drills deeper (incoming from `0.92f`, outgoing to `1.06f`); `false` reverses |
| `maxBlur` | `Dp` | `MochiBlurPortalDefaults.MaxBlur` (`14.dp`) | Peak continuous blur radius during the transition |
| `containerColor` | `Color` | `MochiDefaults.groupedBackground()` | Opaque backdrop color behind transitioning panes |
| `spec` | `FiniteAnimationSpec<Float>` | `MochiMotionTokens.Page` | Transition animation spec |
| `swipeBackEnabled` | `Boolean` | `false` | Enables interactive right-swipe back to `previousState` |
| `previousState` | `T?` | `null` | Underlying state previewed during a swipe-back gesture |
| `onSwipeBack` | `(() -> Unit)?` | `null` | Callback invoked when a swipe-back gesture commits |
| `contentAlignment` | `Alignment` | `Alignment.Center` | Alignment of pane content |
| `content` | `@Composable (T) -> Unit` | Required | Composable rendering a given state |

### Progressive image (`MochiProgressiveImage`)

`MochiProgressiveImage` transitions from a solid placeholder or low-resolution thumbnail (`ImageBitmap.createMochiBlurThumbnail(maxDimension = 36)`) into the full-resolution `ImageBitmap` over `MochiProgressiveImageDefaults.DurationMillis` (`420ms`), clearing `MaxBlur` (`18.dp`) smoothly:

```kotlin
MochiProgressiveImage(
    image = fullBitmap,
    thumbnail = thumbBitmap,
    contentDescription = null,
    modifier = Modifier.size(160.dp),
)
```

| Parameter | Type | Default | Description |
|---|---|---|---|
| `image` | `ImageBitmap?` | Required | Full-resolution bitmap (`null` while loading) |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the clipped image box |
| `thumbnail` | `ImageBitmap?` | `null` | Optional low-resolution preview shown blurred before `image` arrives |
| `contentDescription` | `String?` | `null` | Accessibility description |
| `contentScale` | `ContentScale` | `ContentScale.Crop` | Image scaling mode |
| `shape` | `Shape` | `MochiRoundedRectangle(20.dp)` | Clipping shape |
| `maxBlur` | `Dp` | `MochiProgressiveImageDefaults.MaxBlur` (`18.dp`) | Initial blur radius when sharpening `image` |
| `skipIfCached` | `Boolean` | `true` | Renders immediately without blur animation if `image` is already non-null on initial composition |
| `placeholderColor` | `Color` | `MochiTheme.colorScheme.surfaceContainerHighest` | Fill shown when both `image` and `thumbnail` are `null` |
| `revealOverride` | `(() -> Float)?` | `null` | Optional `0f..1f` progress override (`1f` = fully sharp) |

## Font crossfade & reduced motion

### Local font crossfade (`LocalMochiFontCrossfade`)

```kotlin
CompositionLocalProvider(LocalMochiFontCrossfade provides true) {
    OnboardingPreviewCard()
}
```

Providing `LocalMochiFontCrossfade provides true` (from `ui.feice.mochi.basic`) causes Mochi `Text` composables in the subtree to blur-replace in place whenever typesetting attributes (font family, weight, size) change, while pure color changes continue to follow color-scheme interpolation. It defaults to `false` so full pages do not allocate blur layers for every label simultaneously; enable it on compact preview cards (such as theme/font onboarding), and use [`MochiThemeRevealState.crossfade`](effects.md#theme-reveal) for full-screen style switches.

### Reduced motion (`LocalMochiReduceMotion`)

`LocalMochiReduceMotion` defaults to `null`. AndroidX checks the system animator scale. Skiko reads Compose `MotionDurationScale` and uses `1f` when the host supplies no scale. A zero scale skips transitions. Set `CompositionLocalProvider(LocalMochiReduceMotion provides true)` to request reduced motion explicitly. Custom animations can read `ui.feice.mochi.anim.mochiReduceMotion()`.

## Blur performance & `MochiSprings`

### Cached & downsampled blur (`mochiBlur`)

`Modifier.mochiBlur` uses Skia filters on Skiko, system `RenderEffect` on AndroidX API 31+ and GLSL on API 29–30 with OpenGL ES 3. Without blur, transitions retain opacity, scale and movement. A zero radius needs no blur layer.

```kotlin
val overflow = mochiGlassOverflow()

Box(
    Modifier
        .graphicsLayer {
            mochiBlurAlpha(alpha = currentAlpha, blur = currentRadius)
            scaleX = currentScale
            scaleY = currentScale
        }
        .mochiBlur(overflow = overflow) { currentRadius },
)
```

- **Adaptive downsampling with full-DPI vector preservation**: Compact content such as text, icons, badges, and digit wheels (short side `< 128px` or area `< 120,000px²`) always blurs at full native resolution so glyph hinting and thin strokes do not collapse or mosaic; only large panels downsample to `1/2` (`sigma >= 6.5`) or `1/4` (`sigma >= 14`), subtracting bilinear upscaling softness from the low-resolution Gaussian radius before scaling back up.
- **Stepped texture cache vs. continuous mode**: By default (`continuous = false`), radii are quantized into `1.5x` steps for scroll-linked caching (`mochiBlurReveal`). In-place animated transitions (`MochiBlurCrossfade`, `MochiMorphIcon`, `MochiCounterText`, `MochiBlurPortal`) pass `continuous = true` to vary blur radius smoothly every frame down to `0.15px` inside a `3σ + overflow` padded layer. On AndroidX API 31+, `MochiTheme` warms up blur on a background thread. Skiko skips this Android-specific step.
- **Zero-layer alpha modulation (`mochiBlurAlpha`)**: Call `mochiBlurAlpha(alpha, blur, continuous)` in the outer `graphicsLayer`. While blur is active, it selects the platform's nested-layer alpha compositing strategy to avoid unnecessary extra offscreen passes on mobile GPUs.
- **Glass shadow overflow & clipping**: Pass `overflow = mochiGlassOverflow()` (or `MochiBlurTransition.copy(overflow = mochiGlassOverflow())`) when blurring liquid-glass controls so outer shadows are recorded inside the blur margin without clipping to a rectangle. Place `clip` modifiers outside `mochiBlur` to trim blur spill, or inside `mochiBlur` to preserve soft spill edges.
- **Directional axis blur (`Modifier.mochiAxisBlur`)**: `Modifier.mochiAxisBlur(overflow = 0.dp, radiusX = { 0.dp }, radiusY = { 0.dp })` evaluates separate horizontal and vertical blur radii during draw without recomposing (used by [`Modifier.mochiVelocityBlur`](../components/scroll-effects.md) for directional fling motion blur).

### `MochiSprings` presets

`ui.feice.mochi.anim.MochiSprings` and `mochiSpring(durationMillis, bounce, visibilityThreshold)` parameterize springs by perceptual duration and bounce (stiffness $k = (2\pi / \text{duration})^2$; damping ratio $\zeta = 1 - \text{bounce}$ for $\text{bounce} \ge 0$, or $\zeta = 1 / (1 + \text{bounce})$ for $\text{bounce} < 0$):

| Preset | Base `bounce` | Default `durationMillis` | Notes |
|---|---|---|---|
| `MochiSprings.smooth` | `0.0` | `500` | Critically damped with zero overshoot; default family for blur replacement (`smooth(480)` enter, `smooth(280)` exit) |
| `MochiSprings.crisp` | `0.1` | `300` | Quick settle with minimal rebound |
| `MochiSprings.snappy` | `0.15` | `500` | Quick response with light rebound |
| `MochiSprings.bouncy` | `0.3` | `500` | Pronounced spring rebound (adjustable via `extraBounce`) |
