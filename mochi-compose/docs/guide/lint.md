# Lint checks

[Guides](../../README.md#guides)  /  [简体中文](../zh_CN/guide/lint.md)

`mochi-compose` ships Android Lint checks for layout, copy, corner shapes, shadows and borders, press feedback and content transitions. The checks follow [Application integration](application-integration.md) and [Design principles](design-principles.md).

## Setup

None. The checks are packaged in the `mochi-compose` AAR as `lint.jar`, so any module that depends on `mochi-compose` picks them up. They run with `./gradlew lint` (or `lintDebug`, `lintRelease`) and show up as inline warnings in Android Studio. Issue IDs start with `Mochi`.

Only calls that resolve to functions in `ui.feice.mochi.*` count as Mochi calls. Copy checks look at string literals and the constant parts of string templates passed to Mochi composables or to any `Text(...)`.

## Rules

| ID | Severity | Flags | Do instead |
|---|---|---|---|
| `MochiNestedCard` | Warning | `MochiListCard`, `MochiListSection` or `mochiListSection` inside the content of another of these | Keep one card layer: flatten the inner group into rows or make it a sibling section separated by `MochiDefaults.SectionSpacing` |
| `MochiMultipleHeroButtons` | Warning | More than one `MochiHeroIconButton` in one function | Keep one visual focal point; use 48dp / 36dp `MochiIconButton` for secondary actions |
| `MochiTooManyCards` | Informational | More than four card calls in one function | Lower the density; put hero media, readouts, primary action stages and empty states directly on `MochiDefaults.groupedBackground()` |
| `MochiDotJoinedText` | Warning | Text containing `·` or ` • ` | Put counts or short states in the row's trailing `value`, explanations in `subtitle`, other facts in their own rows |
| `MochiEmojiText` | Warning | Text containing emoji | Write the fact in words; use `MochiLucideIcon` where a glyph carries meaning |
| `MochiGradientBackground` | Warning | A `Brush.*Gradient(...)` passed to `Modifier.background(...)`, directly or through a local `val`, in files that import from `ui.feice.mochi` | Take background colors from the theme (`MochiDefaults.groupedBackground()`, `MochiTheme.colorScheme`, glass materials) |
| `MochiFullWidthButton` | Informational | `MochiButton` whose `modifier` calls `fillMaxWidth` | Let body buttons wrap their content width |
| `MochiIconTextButton` | Informational | `MochiButton` whose content has both a `MochiLucideIcon` / `MochiIonicon` / `MochiIcon` and a `Text` | Keep text buttons text-only; use `MochiIconButton` with `contentDescription` for universal glyphs |
| `MochiCircularCorner` | Warning | Direct calls to Compose `RoundedCornerShape` or `drawRoundRect` in a function or lambda, excluding `CircleShape`, `MochiIcon` artwork and Mochi shadow internals | Use `MochiRoundedRectangle` or `MochiCapsule`. Library drawing code can use `drawG2RoundRect` or `drawG2Capsule` |
| `MochiDefaultClickable` | Warning | Foundation `clickable` omits `indication` and its modifier chain has no Mochi press feedback | Pass `indication = mochiPressIndication()` or use `mochiPressGlow` |
| `MochiListRowPress` | Warning | `MochiListRow` or a sibling list row receives `clickable`, `combinedClickable`, `selectable`, `toggleable`, `triStateToggleable` or `indication` with a non-null `indication` on its `modifier` | Use the row's built-in `onClick` (with `selected`, `toggleableState`, and `role`) or `MochiSelectableRow` |
| `MochiInstantIcon` | Warning | A two-branch `if` or `when` with an `else` shows a single, different Material or Mochi icon in each branch | Use `MochiMorphIcon` or, for very different silhouettes, `MochiBlurCrossfade` |
| `MochiInstantCounter` | Warning | Material or Mochi `Text` directly displays the result of calling `toString()` on an `Int` or `Long` reference | Show changing integers with `MochiCounterText(count.toLong())` |
| `MochiDoubleSizeAnimation` | Warning | `animateContentSize` on `MochiBlurText`, `MochiCounterText` or a Compose foundation layout with that text as its only child | Remove the outer size animation so the text controls its own size |
| `MochiInlineMotion` | Informational | Direct calls to Compose `spring` or `tween` in an Android application module’s `@Composable` functions, excluding non-`Float` animations and explicit `LinearEasing` timelines | Choose a spec from `MochiMotionTokens`, such as `Control` for movement or `Fade` for opacity |
| `MochiUnauthorizedShadow` | Warning | `drawMochiShadow`, `drawRoundRectShadow`, non-`None` `drawMochiMetaball` `shadow`, `Modifier.shadow`, `Modifier.dropShadow`, or non-zero `shadowElevation` outside the floating shadow whitelist (tab bar and floating rail outer frames, FABs, menus, overlays, control thumbs, and lifted drag items) | Remove shadows from body cards, list rows, buttons, and selection indicators; reuse library overlay containers for floating UI |
| `MochiHardcodedShadow` | Warning | Inline `MochiMetaballShadow` / `MochiMetaballShadow.elevated` or `MochiShadowLevel` construction outside `MochiShadows.kt` / `MochiMetaball.kt`, direct `drawRoundRectShadow` / `Paint.setShadowLayer` calls, or `Modifier.shadow` / `Modifier.dropShadow` / non-zero `shadowElevation` | Resolve a semantic tier from `MochiTheme.shadows` with `MochiTheme.colorScheme.shadow` and draw via `drawMochiShadow` |
| `MochiUnauthorizedBorder` | Warning | `mochiBorder` or `Modifier.border` inside non-allowlisted library components, or passed on `modifier` to `MochiListCard`, `MochiListSection`, `MochiListRow`, `MochiCardStack`, `MochiSegmentedControl`, `MochiTabBar`, `MochiNavigationRail`, etc. | Remove decorative hairlines and separate layers by surface luminance (`groupedBackground`, `groupedContainer`, `MochiDefaults.selectedIndicator()`) |

The press check skips explicit `indication` arguments (including `null`) and calls with `enabled` fixed to `false`. The icon and counter checks skip content inside `MochiBlurCrossfade`, `AnimatedContent` or `Crossfade`. The counter check also skips constants, concatenation and conversions with a radix argument.

## Suppressing

Suppress a single declaration or call site with the standard annotation:

```kotlin
@Suppress("MochiFullWidthButton")
@Composable
fun CheckoutBar() {
    MochiButton(onClick = onPay, modifier = Modifier.fillMaxWidth()) { Text("Pay 42.00") }
}
```

Turn a rule off or change its severity for a whole module in `build.gradle.kts`:

```kotlin
android {
    lint {
        disable += "MochiTooManyCards"
        warning += "MochiFullWidthButton"
    }
}
```

`lint.xml` and baselines work as with any other lint issue.

## Limits

The checks are heuristics. They count calls inside one function and read string literals; they do not see layouts assembled across several functions, text loaded from resources, or what is actually on screen. A clean lint run does not mean a screen follows the design guidelines, and a warning can be wrong for a deliberate design. Treat findings as prompts to review the screen against [Design principles](design-principles.md), and suppress them where the layout is intentional.
