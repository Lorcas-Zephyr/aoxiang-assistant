# Typed navigation

[Guides](../../README.md#guides)  /  [简体中文](../zh_CN/guide/typed-navigation.md)

`ui.feice.mochi.navigation.typed` (Maven `io.github.feice11:mochi-nav-typed`) types the routes of [`MochiNavHost`](navigation.md). Each destination is a `@Serializable` key instead of a hand-built string, so a mistyped route is a compile error, arguments travel inside the key, and the whole stack survives rotation and process death. The typed layer is a thin veneer over `MochiNavigator`: all fifteen [`MochiPageTransition`](navigation.md#page-transition-presets-mochipagetransition) presets, the shared toolbar (`navId`/`contentKey`), `mochiNavSource` container morphs and predictive back work unchanged.

Use this module when `MochiNavHost` should own the page stack and save it for you. If your app already uses Navigation 3, needs a ViewModel per page, or owns its page list, see [Use your own page list or Navigation 3](navigation3.md).

<!-- snippet: typed-nav -->
```kotlin
@Serializable
object HomeKey

@Serializable
data class DetailKey(val id: Long)

@Composable
fun TypedNavScreen() {
    val nav = rememberMochiTypedNavigator(HomeKey)
    MochiTypedNavHost(nav) {
        entry<HomeKey> {
            TypedHomePage(onOpen = { id -> nav.push(DetailKey(id)) })
        }
        entry<DetailKey>(transition = MochiPageTransition.IosPush) { key ->
            TypedDetailPage(key.id)
        }
    }
}
```

This module is not on Maven Central yet. Once released, add it beside `mochi-compose` (same version), plus the Kotlin serialization plugin for the modules that declare keys:

```kotlin
// build.gradle.kts (app)
plugins { kotlin("plugin.serialization") }
dependencies { implementation("io.github.feice11:mochi-nav-typed:<version>") }
```

## Keys

A key is any `@Serializable` type: an `object` for a static destination, a `data class` for a destination with arguments. Keys do not implement any interface and need no registration beyond the `entry<T>` calls in the host.

- The route stored underneath is `<serialName>:<json>`; treat it as opaque. The JSON encoding honors field defaults.
- `@SerialName("mail")` keeps the route stable when the class is renamed.
- When a key type gains a field with a default value, routes saved by older app versions still restore (missing fields fall back to their defaults).
- A key held in a variable of a shared parent type opens the page of its actual class: with `val key: Screen = DetailKey(42)`, `push(key)` opens `entry<DetailKey>`. Declare the parent as `@Serializable sealed`. Register each concrete class; `entry<Screen>` on a sealed or abstract parent is an error.
- `serialName` must not contain `:` (encoding fails fast with a clear error).

## Navigate

`MochiTypedNavigator` mirrors `MochiNavigator`, with typed keys in and out:

| API | Description |
|---|---|
| `rememberMochiTypedNavigator(root)` | Creates the stack and saves it across rotation and process recreation via the underlying `MochiNavigator` saver |
| `push(key)` / `push(key, from = sourceKey)` | Pushes a page; morphs from a registered `mochiNavSource` container when `from` is given |
| `push(key, transition, from)` | Pushes with an explicit `MochiPageTransition` preset (overrides the `entry` declaration) |
| `pop()` / `popTo(index)` | Pops one page, or pops back to `backStack[index]` |
| `backStack` / `current` | Typed view of the stack. Reads require the host's entry registry, so call them after `MochiTypedNavHost` has composed (inside entry content, or in event handlers) |
| `canPop` / `isTransitioning` / `durationScale` | Same as `MochiNavigator` |
| `decodeRoute(route)` | Decodes a raw route string back to its key, or `null` when the type is not registered. For read-only uses such as back-history titles |
| `mochiNavigator` | The underlying string-route navigator, for `MochiSheet` multi-page navigation and other direct host integrations |

`MochiBackButton` works as is. To show titles in its long-press history, decode the routes:

```kotlin
MochiBackButton(history = { route -> nav.decodeRoute(route)?.let(::titleFor) ?: route })
```

## MochiTypedNavHost and entries

`MochiTypedNavHost` takes the same parameters as `MochiNavHost` (`spec`, `corners`, `predictiveBack`, `windowGlass`, `defaultTransition`, `durationScale`) and registers destinations with an entry DSL:

```kotlin
MochiTypedNavHost(nav, fallback = { route -> UnavailablePage(route) }) {
    entry<HomeKey> { HomePage() }
    entry<DetailKey>(transition = MochiPageTransition.IosPush) { key -> DetailPage(key.id) }
}
```

- `entry<T>(transition, content)` registers the page for key type `T`. `transition` is that type's default preset; an explicit `push(key, transition)` wins. Registering the same type twice is an error.
- The `entry` declarations double as the serialization registry: after process death, saved routes decode back to keys through them, and each page's `rememberSaveable` state is restored by the host's per-entry state holder as before.
- `fallback` renders routes that cannot be decoded (for example, a key type removed by an app update). Without `fallback`, an undecodable page renders empty, and typed reads (`backStack`/`current`) throw `IllegalStateException` on it.

## Shared toolbar and source morphs

Toolbar pairing is route-independent, so it works unchanged: register `MochiBarGroup`, `MochiBarIconButton` and `MochiBarButton` on both pages with stable `navId` and icon `contentKey` values; `MochiBackButton` registers `"mochi.back"` automatically. Source morphs keep their existing contract: mark the card with `Modifier.mochiNavSource(key, radius, color)` and `nav.push(detailKey, from = key)`.

## Not in this module

- Per-entry `LifecycleOwner` / `ViewModelStore`: `MochiNavHost` scopes state with `rememberSaveable` only, and the typed layer does not add more. Pages that need view models can keep using the app's own scoping.
- Nav3's multi-pane `Scene` model: the Mochi counterpart is [`MochiListDetailScaffold`](../components/list-detail.md).
- `String` routes keep working; the typed layer is additive. Mixed stacks interoperate through `mochiNavigator` and `decodeRoute`.
