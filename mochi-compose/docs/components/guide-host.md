# Guided actions

[Components](../../README.md#components)  /  [简体中文](../zh_CN/components/guide-host.md)

`ui.feice.mochi.navigation.MochiGuideHost` places a tip beside a control and dims the surrounding area. Users interact with the control itself. The app decides when to begin, when to advance and whether to save progress. For a single button, consider a [tooltip](tooltip.md) or a [tip popover](popover.md).

## Advance after an action

The photo actions below show the first tip when the user selects Start tour. After the user changes photos, the tip moves to the favorite button. For an operation that needs server confirmation, advance in the success callback.

```kotlin
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.Text
import ui.feice.mochi.navigation.MochiGuideHost
import ui.feice.mochi.navigation.MochiGuideStep
import ui.feice.mochi.navigation.mochiGuideAnchor

@Composable
fun PhotoActions(next: () -> Unit, favorite: () -> Unit) {
    var stage by rememberSaveable { mutableIntStateOf(0) }
    val step = when (stage) {
        1 -> MochiGuideStep("next", "View the next photo")
        2 -> MochiGuideStep("favorite", "Save this photo to favorites")
        else -> null
    }
    MochiGuideHost(step, onDismiss = { stage = 0 }, modifier = Modifier.fillMaxSize()) {
        Row(Modifier.align(Alignment.Center), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MochiButton(
                onClick = {
                    next()
                    if (stage == 1) stage = 2
                },
                modifier = Modifier.mochiGuideAnchor("next"),
            ) { Text("Next") }
            MochiButton(
                onClick = {
                    favorite()
                    if (stage == 2) stage = 0
                },
                modifier = Modifier.mochiGuideAnchor("favorite"),
            ) { Text("Favorite") }
            MochiButton(onClick = { stage = 1 }, style = MochiButtonStyle.Text) { Text("Start tour") }
        }
    }
}
```

## Anchors and dismissal

Apply `Modifier.mochiGuideAnchor(key)` to the target’s hit area. Each host owns its anchors. Use unique keys within a host. For list items, use stable data identifiers so reordering preserves the intended target.

While an anchor awaits layout, is recycled or scrolls completely out of view, the host waits without intercepting touches. The app can scroll to a lazy item before showing a step. The guide uses [MochiTipCard](popover.md) and the popover placement rules. It prefers the space below the target and moves above it when needed. Long tips can scroll.

Closing the tip, tapping the scrim or pressing Back calls `onDismiss`. Set `step` to `null` to finish. The guide stays inside its host and respects the safe drawing insets. The tip uses the theme’s solid grouped surface, including when glass is enabled.

## Parameters

`MochiGuideHost` parameters:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `step` | `MochiGuideStep?` | Required | Current step (`null` hides the guide). |
| `onDismiss` | `() -> Unit` | Required | User requests cancellation. |
| `modifier` | `Modifier` | `Modifier` | Host bounds. |
| `tipWidth` | `Dp` | `MochiGuideDefaults.TipWidth` | Positive, finite width. Defaults to `300.dp`. |
| `scrim` | `Color` | `MochiGuideDefaults.scrim()` | Theme scrim around the target. |
| `content` | `@Composable BoxScope.() -> Unit` | Required | Page containing the targets. |

`MochiGuideStep` and `Modifier.mochiGuideAnchor` parameters:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `MochiGuideStep.anchorKey` | `String` | Required | Non-blank key matching a target's `mochiGuideAnchor(key)` (throws `IllegalArgumentException` if blank). |
| `MochiGuideStep.title` | `String` | Required | Non-blank tip heading (throws `IllegalArgumentException` if blank). |
| `MochiGuideStep.message` | `String?` | `null` | Optional secondary body text shown beneath `title`. |
| `mochiGuideAnchor(key)` | `String` | Required | Non-blank identifier registering the modified node's bounds within the nearest `MochiGuideHost` (throws `IllegalArgumentException` if blank). |

## MochiGuideDefaults

| Name | Value | Description |
|---|---|---|
| `TipWidth` | `MochiPopoverDefaults.Width` (300dp) | Preferred tip width. Narrow windows constrain it. |
| `Gap` | `12.dp` | Space between the tip and its target. |
| `scrim()` | `MochiDefaults.scrim()` | Black at 30% opacity in light mode and 50% in dark mode. |
