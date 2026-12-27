# Design philosophy

[Guides](../../README.md#guides)  /  [简体中文](../zh_CN/guide/philosophy.md)

The [design principles](design-principles.md) define the concrete geometric, material, and motion rules; the [application integration guide](application-integration.md) provides an itemized checklist for consuming apps. This page explains the engineering rationale behind those rules.

When a scenario is not covered by the rules, derive the answer from the eight principles below. If a derived answer conflicts with the specification, the specification and its [priority order](design-principles.md#priorities-who-wins-when-rules-conflict) take precedence, and the missing case should be added to the rules.

Each principle lists how the library implements it, common anti-patterns, and a self-check question.

## Core thesis

> The interface behaves like a physical object: it responds to touch immediately, moves continuously and reversibly, and returns elements to where they came from. The library owns the interaction mechanics; the application describes domain logic.

Mochi starts from Android Monet dynamic color and Material 3 Expressive palettes, typography, and polygon shapes, with Kyant's G2 continuous-curvature corners. Layout conventions, components, touch interaction, interruptible spring motion, and optional liquid glass follow iOS 26. Project and API conventions follow miuix. The sections below explain how Mochi resolves conflicts between these sources.

---

## 1. Continuity: one evolving object

State changes transition the same element continuously across space and form, avoiding abrupt frame cuts.

- In-place content transitions:
  - `MochiBlurText` for text updates.
  - `MochiMorphIcon` for icon swaps.
  - `MochiRoomVisibility` when an element joins or leaves a row or column, `Modifier.mochiShift` when it changes place.
  - `MochiBlurVisibility` for floating elements that appear or disappear.
  - `MochiCounterText` for numeric changes.
  - `mochiAnimateHeight` for card height changes.
- Return to origin: menus bloom out of their trigger button and collapse back along the same path; pages expand from a source card (`mochiNavSource`) to full screen and shrink back into that card on Back.
- Always interruptible: springs drive spatial progress directly. Reversing mid-flight or tapping again continues from the current position and velocity without snapping back to the start.
- Lay out first, then animate: newly composed content finishes composition, layout, initial draw, and frame-rate stabilization before its entrance animation begins (built into Mochi's pages, bottom sheets, dialogs, and tab transitions). Running layout on the first animation frame causes a visible jump past the start state.
- Continuous occlusion: when a card underneath a floating bar expands into a page, the bar fades behind the morphing container in step with open progress (`mochiNavOccluder`), avoiding an abrupt cut or clip on frame one.

**Anti-patterns**:
- Switching branches directly with `if (loading) Spinner() else Content()`.
- Calling `snapTo` immediately after updating a target state.
- Replaying a reverse animation from the beginning on close.
- Mutating numeric labels in place without a counter transition.

**Self-check**: between this frame and the previous frame, did any pixel appear or vanish out of nowhere?

## 2. Tracking first: zero-frame lag while the finger moves

Finger tracking is first in the global priority order and outranks every transition effect.

- Drag gestures track 1:1 and hand their release velocity directly to the settling spring.
- Live readouts that update every frame during a drag render directly without counter animations; transitions run only when code updates a value after release.
- Scrolling outranks pressing: inside scroll containers, press feedback waits briefly and retracts immediately once a scroll gesture claims the pointer (`awaitMochiPress`).
- Overscroll applies rubber-band resistance (`ProvideMochiOverscroll`, `MochiScrollDefaults.flingBehavior()`) with no hard stop.
- When system animations are disabled, elastic effects turn off automatically while all functionality remains intact.

**Anti-patterns**:
- Continuing a previous animation while the finger is actively dragging.
- Smoothing slider movement so the thumb trails behind the finger.
- Pausing briefly after finger release before starting the spring return.

**Self-check**: on the exact frame the finger stops, does the UI stop with it?

## 3. Geometry before feel: establish mathematical alignment, then fine-tune optically

Derive sizes and positions from geometric relationships instead of hand-tuned magic numbers.

- G2 continuous-curvature corners: use `MochiRoundedRectangle` and `MochiCapsule` with radii read from `MochiTheme.shapes`; never use `RoundedCornerShape`.
- Concentric insets: a rounded element inset by padding inside a rounded container uses inner radius = outer radius − inset (`MochiConcentric`).
- Equal capsule end margins: an icon inside a capsule sits at the same distance from the outer end as from the top and bottom edges.
- Optical balance within geometric bounds: icons center by actual glyph ink and text aligns symmetrically by line-box centers; optical adjustments fine-tune placement without overriding concentric geometry.
- Layout absorbs whitespace without scaling content: overflowing text wraps and grows container height naturally without shrinking font sizes, clipping to a fixed height, or deriving scale factors from container bounds.

**Anti-patterns**:
- Adding an isolated `offset(y = 2.dp)` to make one row look centered.
- Back-calculating a scale factor from card height or row count.
- Hardcoding `RoundedCornerShape(12.dp)`.

**Self-check**: can this dimension be derived from surrounding geometry? If not, should it be promoted to a semantic token?

## 4. Grounded canvas, breathing room, and disciplined materials

Pages rest on a solid canvas (`groupedBackground`). Hero visuals, large focal readouts, single-action stages, and empty states can sit directly on that canvas, separated by spacing and size contrast; use solid grouped cards (`groupedContainer`) when clustering settings, key-value attributes, or homogeneous rows, keeping at most one card layer in the body without nesting child cards or wrapping body content in decorative glass or gradients. Floating chrome above content (bars, menus, bottom sheets, dialogs, and bar controls) supports optional liquid glass (`MochiGlass`) and scroll-edge blur (`MochiScrollEdge`, enabled by default) through `MochiTheme(materials = …)`.

- Read colors from `MochiTheme.colorScheme` and `MochiDefaults`, supporting both light and dark modes without hardcoded color literals inside components.
- Keep material boundaries clear: `MochiMaterials` styles floating bars and overlays while lists and body cards remain solid; body buttons default to solid styles (`Filled`, `Tonal`) and render liquid glass when explicitly given a glass style (`MochiButtonStyle.ProminentGlass` / `Glass`) with control glass enabled in the theme.
- Separate solid surfaces by container luminance (`groupedBackground`, `groupedContainer`, `MochiDefaults.selectedIndicator()`) without `0.5dp` / `1dp` decorative borders or body drop shadows; reserve `MochiTheme.shadows` (no heavier than `raised`) for floating bar outer frames, FABs, menus, overlays, control thumbs, and lifted drag items.
- Reserve gradients for functional solid-to-transparent fades (scroll-edge effects, fade masks) built with S-curve `MochiSmoothGradient` rather than surface decoration.
- Express press feedback through a soft fingertip glow and subtle follow deformation (`mochiPressGlow`, `mochiPressDeform`), without bright rim outlines or blown-out white spots.
- Fire haptics only when discrete state commits or an action threshold is crossed.

**Anti-patterns**:
- Boxing every section into a card or nesting rounded plates and capsules inside an outer card.
- Applying colorful gradients or decorative background blur to body cards.
- Using translucent solid fills as button backgrounds.

**Self-check**: if this outer card box or visual decoration is removed, does the screen's focal point actually stand out more clearly? If so, remove it.

## 5. Implement once, reuse everywhere: the library owns control mechanics

Each interactive control has a canonical implementation in the library. Reusing interactive controls brings press physics, drag-out cancellation, and accessibility handling automatically, while overall screen composition, spacing, and visual hierarchy remain free to fit the product.

- Reuse complete interactive controls without redrawing partial shells:
  - `MochiDropdown` / `MochiContextMenu` for dropdown and context menus.
  - `MochiIconButton` (icon-only and large circular hero actions), `MochiButton` (text-only actions), and `MochiBarIconButton` (top-bar actions) matched to action semantics.
  - `MochiListSection` / `MochiListRow` for settings and key-value rows.
- Centralize shared visual and gesture primitives in `effect/` (glow, deformation, liquid glass, metaball, content transitions, fade masks) for both library components and apps.
- One animation owner per property: dimensions such as height or offset are driven by a single animation at a time; outer containers never chase inner intermediate frames or stack a second smoothing pass.
- Fix defects at the source: resolve visual or alignment issues in library tokens or components and record the rule in the specification; never patch padding on a single screen.

**Anti-patterns**:
- Pairing a plain button with a custom popup surface to mimic a menu.
- Adding one-off padding to a demo card to hide a corner-alignment bug.
- Wrapping self-animating content inside an outer `animateContentSize`.

**Self-check**: when another screen needs this exact interaction, can my implementation be reused directly?

## 6. Visual effects degrade gracefully; functionality stays complete

Across OS versions and hardware tiers, gesture tracking, motion cadence, and functional outcomes stay identical; lower tiers simplify only expensive rendering passes (liquid glass, metaball, soft shadows).

- Gate visual effects by graphics tier and API level while preserving full feature parity (see [Compatibility](compatibility.md)).
- Drive transitions through `graphicsLayer` properties without per-frame relayout.
- Enable offscreen compositing buffers only while active and size them tightly to the required bounds.
- Place offscreen compositing outside elastic deformations so jelly or rubber-band motion is never clipped to straight box edges.
- Keep heavy work (network I/O, bitmap decoding) out of composition and measurement; defer until `rememberMochiNavSettled()` reports transition completion and display `MochiSkeleton` meanwhile.

**Anti-patterns**:
- Hiding an application feature on older Android versions.
- Allocating a full-screen `saveLayer` on every frame.
- Decoding large bitmaps synchronously inside `remember {}` or layout measurement.

**Self-check**: on the slowest supported device, is the interaction flow still complete?

## 7. Ground in real scenarios: express domain workflows, minimize tuning knobs

Judge a component in a real workflow, not on a screen full of tuning sliders.

- Demo screens:
  - Frame realistic scenarios (lock-screen notifications, Control Center, inbox lists, photo albums).
  - Keep interactions live and responsive.
  - Expose at most one or two parameters that meaningfully shape tactile feel.
- App integration: select components strictly for real product workflows and report only the capabilities actually wired with their code locations; skip listing unused components as "not applicable + reason", and never invent features just to exercise extra widgets.
- Defaults are the recommendation: `XxxDefaults` values are already tuned; override them only when the domain requires it.

**Anti-patterns**:
- A demo page filled with stiffness, damping, and offset sliders over placeholder boxes.
- Crowding unrelated widgets onto a screen just to check off more items in a component table.

**Self-check**: with all explanatory captions hidden, can the user immediately recognize what workflow the screen serves?

## 8. Keep the specification alive: diagnose, fix at the source, document

Every investigation should answer one question: what mechanism stops this class of problem from coming back.

- Resolve defects in the library layer; when public behavior changes, update Chinese docs, English docs, and the sample app together.
- Codify newly discovered invariants in [Design principles](design-principles.md) under the governing priority tier.
- Report verification tracks separately: formatting/compilation, automated unit tests, and on-device visual/gesture validation are distinct; a clean build never substitutes for visual or tactile verification.

---

## Resolving conflicts between principles

When principles pull in opposite directions, apply the [priority order](design-principles.md#priorities-who-wins-when-rules-conflict):

**Tracking and usability > zero clipping or overexposure > geometry > optical balance > no instant swaps > iOS fidelity > performance and compatibility.**

Examples:
- Slider readouts update directly on every drag frame (tracking > no instant swaps).

## Decision order when writing code

1. Identify the workflow: separate "building an app with Mochi" from "modifying the Mochi library" and follow the corresponding checklist.
2. Establish focal point and whitespace rhythm first: pick a single visual anchor per screen, set clear primary-to-secondary size contrast, and decide which sections sit directly on the page canvas versus which belong in a single-layer grouped card instead of mechanically repeating `"header + card + caption"`.
3. Match existing interactive controls: choose circular icon-only hero buttons, icon-only utility buttons, or text-only buttons by action semantics, reusing library controls and `effect/` modifiers directly rather than redrawing partial lookalikes.
4. Read semantic tokens: obtain colors, typography, corner radii, materials, spacing, and motion specs from `MochiTheme` or `XxxDefaults`.
5. Verify continuity: assign an explicit transition to changing values (Principle 1); ensure animations are interruptible, preserve velocity, and have a single owner per property.
6. Verify tracking: confirm drag gestures move 1:1 with the pointer and transfer release velocity into springs.
7. Verify geometry: check concentric corner radii, equal capsule end insets, and natural multi-line growth without clipping.
8. Verify occlusion and layer order: register floating chrome with `mochiNavOccluder()` and keep offscreen compositing outside elastic transforms.
9. Report verification tracks distinctly: state what compiled, what passed automated tests, and what requires on-device inspection.

## Anti-pattern quick reference

| Anti-pattern | Principle violated | Recommended approach |
|---|---|---|
| `if (a) A() else B()` branch swap | Continuity | `MochiBlurCrossfade` in place, `MochiRoomVisibility` when neighbors have to move |
| `Text(count.toString())` in-place mutation | Continuity | `MochiCounterText` |
| `RoundedCornerShape(n.dp)` | Geometry | `MochiTheme.shapes.*` / `MochiRoundedRectangle` |
| Hardcoded `Color(0xFF…)` | Material restraint | `MochiTheme.colorScheme` / `MochiDefaults` |
| Wall-to-wall cards, nested cards, or decorative gradients/glass on body cards | Grounded canvas & breathing room | Place hero and primary stages directly on `groupedBackground`; use at most one layer of solid `groupedContainer` cards |
| Drop shadows or decorative hairlines on body cards, rows, buttons, or selection indicators | Material restraint | Separate layers via container luminance (`groupedBackground`, `groupedContainer`, `MochiDefaults.selectedIndicator()`); reserve `MochiTheme.shadows` for floating chrome and control thumbs |
| Pairing icons with text on every button or forcing equal-weight twin pills | Grounded canvas & breathing room | Use `MochiIconButton` for universal glyphs (`56–72dp` circle for hero actions) and text-only `MochiButton` for labeled actions |
| `clickable` with default Material ripple | Material restraint | `mochiPressDeform` + `mochiPressGlow` with `indication = null` |
| Plain button + custom popup surface | Reuse | `MochiDropdown` / `MochiPopoverButton` |
| Bare `Row`s inside a generic card for settings | Reuse | `MochiListSection` / `MochiListRow` |
| Wrapping self-resizing content in `animateContentSize` | Single animation owner | Keep a single size animation |
| Per-screen padding tweaks to mask alignment bugs | Root-cause ownership | Update the library token or component and document the rule |
| Starting entrance animations before layout settles | Lay out before animating | Use library transitions or wait for frame stabilization |
| Unregistered custom floating bar | Continuous occlusion | Add `mochiNavOccluder()` on the bar's outermost modifier |
| Demo screen composed solely of tuning sliders | Real scenarios | Ground in a real workflow with one or two key controls |

## Code comparison

```kotlin
// ✗ Don't: hardcoded color and circular corners, default ripple, instant text swap
Box(
    Modifier
        .background(Color(0xFFEFEFEF), RoundedCornerShape(16.dp))
        .clickable { on = !on },
) { Text(if (on) "On" else "Off") }

// ✓ Do: theme tokens and G2 corners, press deformation + fingertip glow, blurred text transition
val shape = MochiTheme.shapes.extraLarge
Box(
    Modifier
        .mochiPressDeform()
        .background(MochiDefaults.groupedContainer(), shape)
        .mochiPressGlow(rememberMochiGlowState(), shape)
        .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
        ) { on = !on },
) { MochiBlurText(if (on) "On" else "Off") }
```

## Read next

- [Design principles](design-principles.md): complete rules, metrics, and pre-submission checklist.
- [Application integration guide](application-integration.md): itemized requirements for consuming apps.
- [Adding components](adding-components.md): library contribution and review workflow.
- [Content transitions](content-transitions.md), [Effects](effects.md), [Navigation](navigation.md).
