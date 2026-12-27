# Getting started

[Guides](../../README.md#guides)  /  [简体中文](../zh_CN/guide/getting-started.md)

In this tutorial you build a small notes app. It has a list, a detail page and a way to delete a note. Along the way you use the parts of Mochi you will need most often: the theme, lists, navigation, buttons, dialogs and toasts.

You should know the basics of Jetpack Compose and have a Compose project that runs. If you don’t have one, create an Empty Activity project in Android Studio.

## 1. Add the dependency

Check that `repositories` in `settings.gradle.kts` includes `mavenCentral()`. Then add Mochi to your app module’s `build.gradle.kts`:

```kotlin
dependencies {
    implementation("io.github.feice11:mochi-compose:0.7.1")
    implementation("io.github.feice11:mochi-icons:0.7.1") // Icons, optional
}
```

Your project needs `minSdk` 23 or higher and `compileSdk` 36. You can keep the Material 3 dependency from the project template. The two work side by side.

## 2. Write the entry point

<!-- snippet: activity -->
```kotlin
class NotesActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        mochiEnableEdgeToEdge() // Call this before super.onCreate
        super.onCreate(savedInstanceState)
        setContent { NotesApp() }
    }
}
```

`mochiEnableEdgeToEdge()` draws your app behind the status and navigation bars. Use it in place of `enableEdgeToEdge()` from the template.

Point the launcher activity in `AndroidManifest.xml` to `NotesActivity`, or put this code in the activity you already have.

## 3. Set up the app

<!-- snippet: app -->
```kotlin
@Composable
fun NotesApp() {
    val notes = remember { mutableStateListOf("Buy milk", "Call Mom", "Send the report on Friday") }
    MochiTheme {
        val nav = rememberMochiNavigator("notes") // Name of the first page
        val toast = rememberMochiToastState()
        ProvideMochiOverscroll {
            MochiNavHost(nav) { route ->
                if (route == "notes") {
                    NotesScreen(notes, onOpen = { note -> nav.push("note/$note") })
                } else {
                    val note = route.removePrefix("note/")
                    NoteScreen(
                        note = note,
                        onDelete = {
                            notes.remove(note)
                            nav.pop()
                            toast.show("Deleted")
                        },
                    )
                }
            }
            MochiToastHost(toast) // Outside the nav host, so the message stays visible after going back
        }
    }
}
```

There are four layers, from the outside in:

- `MochiTheme` provides colors, text styles and shapes. Use it once for the whole app.
- `ProvideMochiOverscroll` makes lists bounce when you scroll past the end.
- `MochiNavHost` shows the current page. Call `nav.push("name")` to open a page and `nav.pop()` to go back. The system back gesture already works.
- `MochiToastHost` shows short messages. Call `toast.show("text")` to display one.

Page names are plain strings. To pass a value, add it to the name, as in `note/Buy milk` here.

## 4. Write the list page

<!-- snippet: list -->
```kotlin
@Composable
fun NotesScreen(notes: List<String>, onOpen: (String) -> Unit) {
    MochiLazyLargeTitleScaffold(title = "Notes") {
        mochiListSection(key = "notes") {
            rows(notes, key = { it }) { note ->
                MochiListRow(title = note, chevron = true, onClick = { onOpen(note) })
            }
        }
    }
}
```

`MochiLazyLargeTitleScaffold` is a scrolling page with a large title that collapses into the top bar. It already leaves room for the status and navigation bars, so you don’t need extra padding.

`mochiListSection` draws one rounded card. Each item in `rows` becomes a row in that card.

## 5. Write the detail page

<!-- snippet: detail -->
```kotlin
@Composable
fun NoteScreen(note: String, onDelete: () -> Unit) {
    var asking by remember { mutableStateOf(false) }
    MochiLazyCompactTitleScaffold(
        title = "Note",
        navigationIcon = { MochiBackButton() },
    ) {
        item { Text(note, style = MochiTheme.textStyles.headlineSmall) }
        item {
            MochiButton(onClick = { asking = true }, style = MochiButtonStyle.Tonal) {
                Text("Delete this note")
            }
        }
    }
    MochiDialog(
        visible = asking,
        onDismissRequest = { asking = false },
        title = "Delete this note?",
        message = "You can’t undo this.",
        actions = persistentListOf(
            MochiDialogAction("Cancel", MochiDialogActionRole.Cancel),
            MochiDialogAction("Delete", MochiDialogActionRole.Destructive) { onDelete() },
        ),
    )
}
```

`MochiDialog` asks for confirmation before deleting. `MochiBackButton` returns to the previous page.

The first page has a large title. Pages opened from it use `MochiLazyCompactTitleScaffold`, which keeps the title in the top bar, so the content stands out instead.

Run the app. Tap a note and its page slides in from the right. Delete it and you return to the list, with “Deleted” shown at the top.

The complete code, including every `import`, is in [GettingStarted.kt](https://github.com/feice11/mochi-compose/blob/main/example/src/main/java/ui/feice/mochi/starter/GettingStarted.kt).

## 6. Use your own color

On Android 12 and later, Mochi takes its colors from the system wallpaper by default. To always use your brand color, pass `ColorSchemeMode.System` together with the color:

<!-- snippet: theme-color -->
```kotlin
val controller = remember { ThemeController(ColorSchemeMode.System, keyColor = Color(0xFF3F7D58)) }

MochiTheme(controller = controller) {
    NotesScreen(notes = emptyList(), onOpen = {})
}
```

If you pass only `keyColor`, nothing changes on Android 12 and later because wallpaper colors take priority.

To add liquid glass to top bars, menus and dialogs, pass glass materials to the theme:

<!-- snippet: theme-glass -->
```kotlin
MochiTheme(materials = mochiGlassMaterials()) {
    NotesScreen(notes = emptyList(), onOpen = {})
}
```

Glass needs a background to refract. `MochiNavHost` and the title scaffolds provide one. For pages you lay out yourself, see [Effects](effects.md).

## Common problems

**`Text` is missing, or its color is wrong.** Check that you imported `ui.feice.mochi.basic.Text`. Android Studio may have picked the Material 3 function with the same name.

**Content starts too far from the top.** The safe area may be applied twice. Remove `innerPadding` from a Material `Scaffold`, or `safeDrawingPadding()`. Mochi’s title scaffolds handle it.

**`persistentListOf` is unresolved.** It comes from `kotlinx.collections.immutable`, which `mochi-compose` already includes. Add the `import`.

## Where to go next

| I want to… | Read |
|---|---|
| Find a component | [Component list](../../README.md#components) |
| Add a bottom tab bar | [Tab bar](../components/tabbar.md) |
| Change colors, text styles or dark mode | [Theme and materials](theme.md) |
| Change page transitions or open a page from a card | [Navigation](navigation.md) |
| Replace screens one by one in a Material 3 app | [Material 3](material3.md) |
| Check my app before release | [Integration guide](application-integration.md) |
| Know whether an upgrade can break my code | [API stability](api-stability.md) |
