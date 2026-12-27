# Use your own page list or Navigation 3

[Guides](../../README.md#guides)  /  [简体中文](../zh_CN/guide/navigation3.md)

`MochiNavDisplay` lets your app own the list of open pages. Add an item to open a page, remove it to go back. Pages can be any type, so arguments are ordinary properties and the compiler checks them.

If your app already uses AndroidX Navigation 3, `MochiNav3Display` takes the place of `NavDisplay`. Your `NavKey` classes, back stack, `entryProvider` and per-page ViewModels stay as they are.

String routes with [`MochiNavHost`](navigation.md) keep working, and [`mochi-nav-typed`](typed-navigation.md) adds types to them and saves the stack for you. Use whichever suits the app.

## Pages as types

This only needs `mochi-compose`.

```kotlin
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import ui.feice.mochi.navigation.MochiNavDisplay

sealed interface Screen {
    data object Maps : Screen
    data class MapDetail(val id: Long) : Screen
}

@Composable
fun MapNavigation(
    maps: @Composable (onOpen: (Long) -> Unit) -> Unit,
    details: @Composable (id: Long) -> Unit,
) {
    val stack = remember { mutableStateListOf<Screen>(Screen.Maps) }
    MochiNavDisplay(stack, onBack = { stack.removeAt(stack.lastIndex) }) { screen ->
        when (screen) {
            Screen.Maps -> maps { id -> stack += Screen.MapDetail(id) }
            is Screen.MapDetail -> details(screen.id)
        }
    }
}
```

- `remember` loses the list when the system recreates the activity. Keep it in a ViewModel or save it with `rememberSaveable`. Navigation 3's `rememberNavBackStack` also saves it for you.
- Replace the last item to replace the current page. Pages added or removed below the top change without an animation.
- To block going back, for example while there are unsaved edits, leave the list unchanged in `onBack`. The page slides back into place.
- The list must not start empty. If it becomes empty later, the last page stays on screen.

## Replace NavDisplay

Add the optional module. It brings in `mochi-compose` and `navigation3-runtime`. It works with Navigation 3 1.0.1 or later, and your app's own version is used if it is newer.

```kotlin
dependencies {
    implementation(project(":mochi-navigation3"))
}
```

```kotlin
import androidx.compose.runtime.Composable
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import ui.feice.mochi.navigation3.MochiNav3Display

data object Maps : NavKey
data class MapDetail(val id: Long) : NavKey

@Composable
fun MapNavigation(
    backStack: NavBackStack<NavKey>,
    maps: @Composable (onOpen: (Long) -> Unit) -> Unit,
    details: @Composable (id: Long) -> Unit,
) {
    MochiNav3Display(
        backStack = backStack,
        onBack = { backStack.removeAt(backStack.lastIndex) },
        entryProvider = entryProvider {
            entry<Maps> { maps { id -> backStack.add(MapDetail(id)) } }
            entry<MapDetail> { key -> details(key.id) }
        },
    )
}
```

| In `NavDisplay` | In `MochiNav3Display` |
|---|---|
| `backStack`, `onBack`, `entryProvider`, `entryDecorators` | The same. Pass `rememberViewModelStoreNavEntryDecorator()` in `entryDecorators` to give each page its own ViewModels |
| `transitionSpec`, `popTransitionSpec`, `predictivePopTransitionSpec` | One `defaultTransition` covers opening, going back and the back gesture |
| Transitions in `metadata` | `MochiNav3Metadata.transition(MochiPageTransition.IosModal)` |
| `sceneStrategy` | Not supported. Only the top page is shown |

## Nested stacks

Put one display inside a page of another. No extra setup is needed.

- Back closes pages in the inner stack first. When one page is left there, back applies to the outer stack. Both follow the finger.
- An inner stack that is covered by another page, or whose page is closing, does not take the back gesture.
- Covered pages keep their `rememberSaveable` state and ViewModels. These are cleared when the page leaves the list.

This works for `MochiNavDisplay`, `MochiNav3Display` and `MochiNavHost`, in any combination. The outer `onBack` only needs to remove its own last page.

## Open from a card

Mark the card with `Modifier.mochiNavSource("map-42", …)` and give the page the same key:

- `MochiNavDisplay`: `source = { (it as? Screen.MapDetail)?.let { map -> "map-${map.id}" } }`
- `MochiNav3Display`: `entry<MapDetail>(metadata = { MochiNav3Metadata.source("map-${it.id}") }) { … }`. Building metadata from the key needs Navigation 3 1.1.0 or later

See [source container morphs](navigation.md#source-container-morph) for the card itself.

## MochiNavDisplay parameters

| Parameter | Type | Default | Description |
|---|---|---|---|
| `backStack` | `List<K>` | Required | Pages from bottom to top. Use an observable list, or pass a new list each time |
| `onBack` | `() -> Unit` | Required | Remove the last page here. Called several times when jumping back from the back button's history menu |
| `contentKey` | `(K) -> Any` | The page itself | Identity of a page. The same identity updates the page without a transition. To restore state inside pages after process recreation, its `toString()` must be stable, as it is for data classes |
| `source` | `(K) -> String?` | `null` | Key of the card or icon to open from |
| `pageTransition` | `(K) -> MochiPageTransition?` | `null` | Transition for one page. `null` uses `defaultTransition` |
| `defaultTransition`, `spec`, `corners`, `predictiveBack`, `windowGlass` | | | The same as in [`MochiNavHost`](navigation.md#mochinavhost-and-transition-parameters) |

Inside a page, `MochiNavigator.current` still works for `pop()` and `popTo()`, and `MochiBackButton` needs no changes. `push()` and `popToRootImmediately()` throw, because the list belongs to your app.
