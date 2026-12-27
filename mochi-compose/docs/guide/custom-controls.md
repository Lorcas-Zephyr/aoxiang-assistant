# Custom controls

[Guides](../../README.md#guides)  /  [简体中文](../zh_CN/guide/custom-controls.md)

Custom controls need only `mochi-compose` and Compose Foundation. Put them under [MochiTheme](theme.md) to share colors, text styles and shapes with built-in controls. Use the standard [button](../components/button.md) and [list row](../components/list.md) when they fit.

## Theme values

| Purpose | Public API |
|---|---|
| Colors | Pair `primary` with `onPrimary` and `primaryContainer` with `onPrimaryContainer` in `MochiTheme.colorScheme`. Use `MochiDefaults.groupedBackground()` for a grouped page and `groupedContainer()` for cards. |
| Text | Use `MochiTheme.textStyles.body` for row titles and `subhead` for subtitles. Call `emphasized()` for a heavier weight. |
| Shapes | Shapes such as `MochiTheme.shapes.medium` use continuous G2 corners by default. `full` is a capsule. Use `MochiRoundedRectangle(radius)` for a specific radius; separate solid surfaces via container luminance without decorative `0.5dp`/`1dp` hairlines or body shadows (`Modifier.mochiBorder` is reserved for explicit outlined buttons, unchecked toggle rings, and contrast swatches). |
| Dimensions | `MochiButtonDefaults.Height` is 48dp. `ContentPadding` defaults to 24dp horizontally and 12dp vertically. `MochiListDefaults.RowMinHeight` is 52dp, `RowPadding` is 16dp and `RowVerticalPadding` is 15dp. |
| State colors | `MochiControlDefaults.colors()` returns `MochiControlColors`. The default pair uses the grouped container and `onSurface`. Selection uses the primary container and its content color (custom bar/menu selection pills reuse `MochiDefaults.selectedIndicator()` and `MochiDefaults.selectedContent(glass)`). Disabled controls use `onSurface` at 12% for the container and 38% for content. |
| Press feedback | `mochiPressIndication()` returns a Foundation `IndicationNodeFactory` for `clickable`, `toggleable`, `selectable` or `LocalIndication`. |
| Keyboard focus | `Modifier.mochiFocusRing(shape, width = MochiFocusRingDefaults.Width, inset = 0.dp, color = Color.Unspecified)` (`Width = 2.dp`, `MochiFocusRingDefaults.color()` = `primary`) draws a concentric G2 focus ring only during keyboard navigation such as `Tab` or arrow keys, never on mouse or touch clicks. |

`containerColor(enabled, selected, pressed)` checks whether the control is enabled, chooses a base and composites the pressed overlay. Disabled colors take precedence over selection and presses. Use `contentColor(enabled, selected)` for text and icons. Set `pressed = true` when drawing the pressed state on a canvas. Leave it false with `mochiPressIndication` to avoid drawing the overlay twice.

The default overlay uses `onSurface` at 10% with a glow at the press position. Keyboard focus uses the same overlay and hover uses half its opacity. Put `background` before the click modifier so the overlay appears above the background. For a glow that follows a drag, use [mochiPressGlow](effects.md) and set the click modifier’s `indication` to null.

## A button and a list row

Paste the following code into one Kotlin file and call `FileTypeSelection()` inside the theme. Each row has one toggle action. `MochiSelectionCheck` only draws the indicator. Clearing the selection disables the button and its press deformation. `heightIn` sets a minimum height so controls can grow when text wraps.

```kotlin
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import ui.feice.mochi.basic.MochiButtonDefaults
import ui.feice.mochi.basic.MochiSelectionCheck
import ui.feice.mochi.basic.Text
import ui.feice.mochi.effect.elastic.mochiPressDeform
import ui.feice.mochi.effect.glow.mochiPressIndication
import ui.feice.mochi.list.MochiListDefaults
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.shape.mochiFocusRing
import ui.feice.mochi.theme.MochiControlDefaults
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.emphasized

@Composable
fun FileTypeSelection(modifier: Modifier = Modifier) {
    var photos by rememberSaveable { mutableStateOf(true) }
    var videos by rememberSaveable { mutableStateOf(false) }
    var documents by rememberSaveable { mutableStateOf(true) }
    val shape = remember { MochiRoundedRectangle(MochiListDefaults.SectionCorner) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(MochiListDefaults.SectionSpacing)) {
        Column(Modifier.clip(shape)) {
            FileTypeRow("Photos", photos, { photos = it })
            FileTypeRow("Videos", videos, { videos = it })
            FileTypeRow("Documents", documents, { documents = it })
        }
        ClearButton(
            "Deselect all",
            onClick = {
                photos = false
                videos = false
                documents = false
            },
            modifier = Modifier.align(Alignment.CenterHorizontally),
            enabled = photos || videos || documents,
        )
    }
}

@Composable
private fun ClearButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val colors = MochiButtonDefaults.colors()
    val shape = MochiTheme.shapes.full
    val background by animateColorAsState(if (enabled) colors.container else colors.disabledContainer, label = "button")
    val content by animateColorAsState(if (enabled) colors.content else colors.disabledContent, label = "label")
    Box(
        modifier
            .then(if (enabled) Modifier.mochiPressDeform() else Modifier)
            .background(background, shape)
            .mochiFocusRing(shape)
            .clickable(
                interactionSource = null,
                indication = mochiPressIndication(shape, glow = colors.glow),
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .heightIn(min = MochiButtonDefaults.Height)
            .padding(MochiButtonDefaults.ContentPadding),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = MochiTheme.textStyles.body.emphasized(), color = content)
    }
}

@Composable
private fun FileTypeRow(
    title: String,
    selected: Boolean,
    onSelectedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = MochiControlDefaults.colors()
    val background by animateColorAsState(colors.containerColor(enabled, selected), label = "row")
    val content by animateColorAsState(colors.contentColor(enabled, selected), label = "title")
    Row(
        modifier
            .fillMaxWidth()
            .background(background)
            .toggleable(
                value = selected,
                interactionSource = null,
                indication = mochiPressIndication(overlay = colors.pressedOverlay),
                enabled = enabled,
                role = Role.Checkbox,
                onValueChange = onSelectedChange,
            )
            .heightIn(min = MochiListDefaults.RowMinHeight)
            .padding(horizontal = MochiListDefaults.RowPadding, vertical = MochiListDefaults.RowVerticalPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, Modifier.weight(1f), style = MochiTheme.textStyles.body, color = content)
        MochiSelectionCheck(selected, Modifier.padding(start = MochiListDefaults.SymbolGap))
    }
}
```

## Floating bar materials

Keep body content solid. Use `rememberMochiBarBackdrop()` and `Modifier.mochiBackdropSource` to record the content behind a custom bar. Place the bar outside the recording area to avoid sampling itself. When the theme disables glass controls, the backdrop skips recording and `MochiGlassSurface` falls back to a solid color. The caller handles system bar insets for the bottom actions.

```kotlin
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import ui.feice.mochi.effect.glass.MochiGlassSurface
import ui.feice.mochi.effect.glass.mochiBackdropSource
import ui.feice.mochi.effect.glass.rememberMochiBarBackdrop
import ui.feice.mochi.theme.MochiTheme

@Composable
fun FloatingBar(body: @Composable () -> Unit, actions: @Composable () -> Unit) {
    val backdrop = rememberMochiBarBackdrop()
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().mochiBackdropSource(backdrop)) { body() }
        MochiGlassSurface(
            modifier = Modifier.align(Alignment.BottomCenter),
            material = MochiTheme.materials.controlGlass,
            backdrop = backdrop,
        ) { actions() }
    }
}
```

To merge multiple glass surfaces, register them with `MochiGlassGroup` and `Modifier.mochiGlassItem`. See [Effects](effects.md).
