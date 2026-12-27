# Mochi spring system

[Guides](../../README.md#guides)  /  [简体中文](../zh_CN/guide/spring-system.md)

During a drag the finger owns the position. On release the spring inherits the measured velocity. A new target takes over from the current position and velocity. Both apps and library components use `ui.feice.mochi.anim`.

## Choose a driver

| Situation | Driver |
| --- | --- |
| A single property follows a Boolean | `animateFloatAsState` with `MochiMotionTokens` |
| Reversal, gesture handoff, velocity-based deformation or a pulse | `remember { MochiSpringState(initialValue) }` for each independent axis |
| Several properties move together | Map one state to each range. Pass matching specs across components with `ProvideMochiTransition` |
| A moving target in two dimensions | `MochiFollowSpring` for a follower. Keep the object under the finger directly attached to the gesture |
| Glass items expand or retract together | `MochiGlassGroupState.bloom` preserves each item's position, size and velocity |
| Color, timed actions and loops | Keep the timing of palettes, hold-to-confirm, handwriting, progress cycles and blinking carets |

`MochiSpringState` uses Compose `Animatable` and saves the last frame's velocity for the next coroutine. Use a plain target for simple state changes. Keep an explicit state when handing off a gesture.

## Choose a token

| Token | Response (s) | Damping ratio | Typical use |
| --- | ---: | ---: | --- |
| `Page` | 0.42 | 1.00 | Page motion and containers that must cover their background |
| `Present` | 0.42 | 0.86 | Sheet presentation |
| `Pop` | 0.36 | 0.78 | Bubbles and small overlays |
| `Control` | 0.34 | 0.86 | Slider stops and control travel |
| `Settle` | 0.28 | 1.00 | Collapse, layout height, landing |
| `QuickSettle` | 0.16 | 1.00 | Short exits and menu content dismissal |
| `Bounce` | 0.34 | 0.55 | Selection feedback and elastic separation |
| `PressDown` / `PressRelease` | 0.22 / 0.38 | 0.62 | Press and release |

Response controls the natural period. Settling time depends on displacement and initial speed. For unit mass, stiffness is `(2π / response)²`. Damping below 1 permits overshoot. Critical damping (1) gives a monotonic response from rest, though a high initial speed can still carry the value past its target. Clamp opacity, clipping, radius and domain values at their outputs while preserving spatial displacement.

Apps can also use [spring presets](content-transitions.md) such as `MochiSprings.snappy<Float>()` or `MochiTheme.motionScheme`. Prefer the table inside the library. Document units, sources and bounds for specialized physical models.

## Reverse in flight

```kotlin
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.anim.MochiSpringState
import ui.feice.mochi.anim.mochiReduceMotion

@Composable
fun SlidingThumb(on: Boolean, travelPx: Float, modifier: Modifier = Modifier) {
    val progress = remember { MochiSpringState(if (on) 1f else 0f) }
    val reduce = mochiReduceMotion()
    LaunchedEffect(on, reduce) {
        val target = if (on) 1f else 0f
        if (reduce) progress.snapTo(target)
        else progress.animateTo(target, MochiMotionTokens.Control)
    }
    Box(modifier.graphicsLayer { translationX = progress.value * travelPx })
}
```

Changing `on` cancels the old coroutine. Keep the same state so `animateTo` inherits its velocity. Pass `initialVelocity = 0f` to start from rest. Repeatedly tap the [focus switch in the elasticity demo](../../example/src/commonMain/kotlin/ui/feice/mochi/demo/pages/ElasticPage.kt) to try it.

## Interaction guidelines

1. **Drag and release.** Use `snapTo(position)` to take over and clear old velocity. On release call `animateTo(end, initialVelocity = vxPxPerSecond / travelPx)`. This example uses normalized progress and positive travel. Match the sign to the actual movement direction in RTL. A pixel state takes pixels per second directly.
2. **One-shot feedback.** Call `scale.pulse(restValue = 1f, amplitude = -0.2f)` from an event coroutine. From rest the scale reaches about 0.8, crosses 1 and settles. Retriggering preserves the position and supplies a fresh velocity. Skip pulses with reduced motion.
3. **Shape and visibility.** Derive stretch from velocity or the difference between two spring positions. The inner toolbar button follows the outer one. The [selection list](../components/dropdown.md) uses distinct opening and closing spring curves. The platter, corners and droplet share one clock. Check both the order and amplitude of their peaks. Use independent `Fade` / `FadeOut` or bounded effects for content so a rebound cannot bring back old labels.
4. **Lifecycle.** Initialize only on first appearance. Clean up after normal completion. A cancelled job must never reset the next animation. Join coupled animations with `coroutineScope` and remove layers when motion finishes. Zero system duration scale snaps immediately. Observe the app override with `mochiReduceMotion()`.
5. **Performance.** Read values in placement, layer or draw callbacks where possible. Advance coupled axes together using elapsed frame time and small integration steps. Drawing only reads the result. Avoid frame-indexed playback and double smoothing on direct manipulation.

## Verification

Exercise rapid changes, handoff halfway through, release and reversal, disabled motion, slow frames and high refresh rates. Check peak, rebound, velocity direction, exact landing and job completion. Inspect the first frame, peak deformation, reversal and rest in rendered output.

```shell
./gradlew :mochi-compose:testDebugUnitTest --tests "*MochiSpringStateTest" --tests "*GlassGroupMotionTest" --tests "*SharedBarMotionTest" --tests "*DropdownMorphTest" --tests "*SubmenuCloseAnimationTest"
```
