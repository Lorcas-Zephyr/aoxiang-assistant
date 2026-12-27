# Privacy Masking

[Components](../../README.md#components)  /  [简体中文](../zh_CN/components/privacy.md)

Hides sensitive content such as balances, phone numbers and photos until it is tapped. While hidden, the original is not drawn on screen, can't be recovered from a screenshot, and isn't read by screen readers.

- Hide a small piece of content: `Modifier.mochiPrivacy`.
- When the content could be selected and copied: `MochiPrivacyBox`.
- Hide the whole page when the app goes to the background: `MochiPrivacyScreen`. For just one area, use `Modifier.mochiPrivacyOnBackground`.

## Usage

```kotlin
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.Text
import ui.feice.mochi.effect.privacy.MochiPrivacyBox
import ui.feice.mochi.effect.privacy.MochiPrivacyScreen
import ui.feice.mochi.effect.privacy.MochiPrivacyStyle
import ui.feice.mochi.effect.privacy.mochiPrivacy
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.shape.MochiRoundedRectangle

var codeHidden by rememberSaveable { mutableStateOf(true) }
var balanceHidden by rememberSaveable { mutableStateOf(true) }
var noteHidden by rememberSaveable { mutableStateOf(true) }

// 1. Screen-scoped background masking: active only while this route is mounted
MochiPrivacyScreen(enabled = true) {
    // 2. Inline list rows with distinct styles and style-specific transitions
    MochiListSection(header = "Account") {
        MochiListRow(
            title = "Verification Code",
            onClick = { codeHidden = !codeHidden },
            trailing = {
                Text(
                    text = "492 817",
                    modifier = Modifier.mochiPrivacy(
                        hidden = codeHidden,
                        style = MochiPrivacyStyle.Particles,
                        shape = MochiRoundedRectangle(6.dp),
                    ),
                )
            },
        )
        MochiListRow(
            title = "Available Balance",
            onClick = { balanceHidden = !balanceHidden },
            trailing = {
                Text(
                    text = "¥ 128,450.00",
                    modifier = Modifier.mochiPrivacy(
                        hidden = balanceHidden,
                        style = MochiPrivacyStyle.Frosted,
                        shape = MochiRoundedRectangle(6.dp),
                    ),
                )
            },
        )
    }
}

// 3. Box container: also blocks outer SelectionContainer text selection and copying
MochiPrivacyBox(
    hidden = noteHidden,
    style = MochiPrivacyStyle.Particles,
    onClick = { noteHidden = !noteHidden },
    hiddenContentDescription = "Masked note text, tap to reveal",
) {
    Text("Gate code 2408#, Wi-Fi passphrase K9m4-Qp72")
}
```

## Styles, Transitions, and Anti-Recovery Design

| Style | Appearance | Interruptible Spring Transition |
|---|---|---|
| `MochiPrivacyStyle.Particles` | Default. Tiny drifting particles, in a color close to the text, or over a blurred background on images | Spreads out from where you tap, and gathers again when hidden |
| `MochiPrivacyStyle.Frosted` | Evaluates 4-tap cubic B-spline interpolation, vibrancy boost, and triangular anti-banding dither over the Gaussian-preblurred low-resolution grid, producing smooth frosted glass with no grid blocks, no color banding, and no glyph detail. | Uniformly retracts the optical Gaussian blur radius from `24.dp` down to `0.dp` as content focuses into clarity; blurs back out when re-hidden. |
| `MochiPrivacyStyle.Redacted` | Covers the shape with an opaque continuous-corner block derived from the theme surface without reading any color from the underlying content. | Wipes open horizontally from the leading edge (left-to-right in LTR, right-to-left in RTL) like erasing a strip; wipes back across when re-hidden. |

- **Nothing to recover**: only a little color information is used while hidden, so the length of the text isn't visible and a screenshot can't be restored.
- **Switch at any time**: the animation can be reversed mid-way, and parts not yet revealed never show early.
- **Reduced motion**: When system animations are disabled or `LocalMochiReduceMotion` is `true`, state changes settle immediately and particles render a static frame with no frame loop.

## Auto-Masking in Background and Platform Boundaries

`MochiPrivacyScreen` and `Modifier.mochiPrivacyOnBackground` observe host state while mounted with `enabled = true` and restore window flags via per-`Activity` reference counting when unmounted or disabled, leaving other screens unaffected.

| Platform / API | UI Masking Timing | Recents Thumbnail and Screenshot Boundaries |
|---|---|---|
| Android 13+ | The page is hidden immediately and shown again on return | By default no page thumbnail is shown, and screenshots still work in the foreground. With `SecureWindow`, screenshots and recordings are blocked too |
| Android 6–12L | Same as above | By default screenshots of the page are blocked as well, because the system can't hide the thumbnail on its own. To allow screenshots, pass `RecentsOnly`, but the thumbnail isn't guaranteed to be hidden |
| Desktop (Alpha) | Hidden when the window loses focus or is minimized, and shown again when it regains focus | The operating system controls thumbnails in the task view, so `MochiRecentsPolicy` has no effect |

## Performance

- **Older devices**: Android 6–9 show fewer particles and simpler animation. Content is hidden just as well.
- **Battery**: particles stop when they are off screen, when the content is shown, or when the app is in the background.

## Parameters

### `Modifier.mochiPrivacy`

| Parameter | Type | Default | Description |
|---|---|---|---|
| `hidden` | `Boolean` | Required | Whether the content is masked. |
| `style` | `MochiPrivacyStyle` | `MochiPrivacyStyle.Particles` | Visual masking style (`Particles`, `Frosted`, or `Redacted`). |
| `shape` | `Shape` | `MochiPrivacyDefaults.Shape` | Clipping outline for the mask. |
| `onClick` | `(() -> Unit)?` | `null` | Handles taps on the mask when non-`null` while preserving ancestor scroll gestures. |
| `hiddenContentDescription` | `String?` | `null` | Replacement accessibility label exposed while hidden; hides the node from accessibility when `null` and `onClick` is `null`. |
| `blockTouchesWhenHidden` | `Boolean` | `false` | Intercepts pointer gestures targeting child controls while `hidden = true` and `onClick == null`. |
| `revealOrigin` | `Offset` | `Offset.Unspecified` | Local pixel origin for the `Particles` scatter transition; uses the latest touch point or bounds center when unspecified. |

### `MochiPrivacyBox`

| Parameter | Type | Default | Description |
|---|---|---|---|
| `hidden` | `Boolean` | Required | Whether `content` is masked; wraps `content` in `DisableSelection` while `true`. |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the container. |
| `style` | `MochiPrivacyStyle` | `MochiPrivacyStyle.Particles` | Visual masking style. |
| `shape` | `Shape` | `MochiPrivacyDefaults.Shape` | Clipping outline for the mask. |
| `onClick` | `(() -> Unit)?` | `null` | Optional tap callback. |
| `hiddenContentDescription` | `String?` | `null` | Replacement accessibility label exposed while hidden. |
| `blockTouchesWhenHidden` | `Boolean` | `true` | Intercepts child touch input while `hidden = true` and `onClick == null`. |
| `contentAlignment` | `Alignment` | `Alignment.TopStart` | Alignment of children inside the box. |
| `content` | `@Composable BoxScope.() -> Unit` | Required | Protected content slot. |

### `MochiPrivacyScreen` and `Modifier.mochiPrivacyOnBackground`

| Parameter | Type | Default | Description |
|---|---|---|---|
| `modifier` | `Modifier` | `Modifier` | Outer modifier for `MochiPrivacyScreen`. |
| `enabled` | `Boolean` | `true` | Enables automatic background masking and system Recents thumbnail protection. |
| `style` | `MochiPrivacyStyle` | `MochiPrivacyStyle.Particles` | Mask style used while backgrounded. |
| `recentsPolicy` | `MochiRecentsPolicy` | `MochiRecentsPolicy.Auto` | System Recents protection policy (`Auto`, `RecentsOnly`, `SecureWindow`, or `None`). |
| `shape` | `Shape` | `RectangleShape` | Mask outline shape on `mochiPrivacyOnBackground`. |
| `onBackgroundPrivacyChange` | `((Boolean) -> Unit)?` | `null` | Optional callback invoked when background masking activates or clears. |
| `content` | `@Composable BoxScope.() -> Unit` | Required | Screen content slot for `MochiPrivacyScreen`. |

## Defaults

### `MochiPrivacyDefaults`

| Name | Value | Description |
|---|---|---|
| `CornerRadius` | `8.dp` | Default corner radius for privacy masks. |
| `Shape` | `MochiRoundedRectangle(8.dp)` | Default mask shape. |
| `MinSampleCellSize` | `14.dp` | Minimum width and height of each low-resolution sampled color cell. |
| `MaxSampleGrid` | `16` | Maximum macro grid cells per axis (at most `16×16`). |
| `MaxParticleCount` | `1800` | Logical particle threshold above which shader particle spacing widens on large surfaces. |
| `MaxFallbackParticles` | `220` | Maximum particles drawn per node in the non-shader Canvas batch fallback. |
| `RevealFeather` | `32.dp` | Feather width along the expanding or collapsing particle scatter front. |
| `FrostedBlurRadius` | `24.dp` | Peak optical Gaussian blur radius during `Frosted` reveal and hide transitions. |
| `RedactedWipeFeather` | `14.dp` | Feather width along the leading erase edge of `Redacted` side-wipe transitions. |
| `redactedColor()` | Theme-derived `Color` | Opaque container fill used by `MochiPrivacyStyle.Redacted` in light and dark modes. |
