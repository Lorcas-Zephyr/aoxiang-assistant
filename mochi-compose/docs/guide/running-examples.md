# Run the example app

[Guides](../../README.md#guides)  /  [简体中文](../zh_CN/guide/running-examples.md)

The example app demonstrates every component. To just look around, download the APK or the Windows build from the [latest GitHub release](https://github.com/feice11/mochi-compose/releases/latest). This page covers running it from source.

| Platform | Requires | Command |
|---|---|---|
| Android | JDK 17 or later, Android SDK 36 | `./gradlew :example:installDebug` |
| Windows | JDK 21 | `./gradlew :example-desktop:run` |
| Windows native | See [Windows native build](windows-native.md) | `./gradlew :example-native:packageNativeZip` |
| Web | See [Web version](web.md) | `./gradlew -Pmochi.web :example-web:wasmJsBrowserDistribution` |

## Android

Connect a phone or start an emulator, then run this from the repository root.

```bash
./gradlew :example:installDebug
```

To check that the code compiles, run `./gradlew :example:compileDebugKotlin`. It needs no device.

A debug build cannot install over the release APK because their signatures differ. Uninstall the release first.

## Windows

The desktop target is in Alpha. Use it to preview and debug components, not in production apps.

```powershell
./gradlew :example-desktop:run
```

The window opens at up to 420 × 840 dp and fits the desktop work area. Its minimum size is 320 × 400 dp. Drag the title bar to move the window, or double-click it to maximize and restore. Scroll the catalog with the mouse wheel, or press Tab to move between entries and Enter to open one.

Two things differ from Android: wallpaper colors use the default palette, and the browser demo has no embedded web page.

### Package

```powershell
./gradlew :example-desktop:packageDistributionForCurrentOS
```

Copy the entire `example-desktop/build/compose/binaries/main/app/Mochi/` directory, including its bundled runtime. Start `Mochi.exe` inside it.

### Hot reload

The window updates when you save, with no restart.

```powershell
./gradlew :example-desktop:hotRunDesktop -Pmochi.startPage=NavigationRail -Pmochi.windowSize=960x700
```

- `mochi.startPage` opens one page directly. Use a page name, route or title, such as `NavigationRail`, `wide-screen` or `theme/Colors`.
- `mochi.windowSize` sets the initial window size.
- `@Composable` bodies, defaults and theme values reload and keep the page state. Restart after changing Gradle files, startup code in `Main.kt`, enum entries or bundled assets.

When several worktrees share one build lock, use these commands instead. Gradle exits as soon as the first one opens the window. Run the second after each edit.

```powershell
./gradlew :example-desktop:hotRunDesktopAsync -Pmochi.hotAutoReload=false -Pmochi.startPage=NavigationRail
./gradlew :example-desktop:reload
```

## Where the source lives

| Directory | Contents |
|---|---|
| `example/src/commonMain/kotlin` | Pages shared by every platform |
| `example/src/main/java` | Android entry point and platform code |
| `example-desktop/src/main/kotlin` | Windows entry point and platform code |
| `example-native/` | Native Windows entry point and self-checks |

The example is a component catalog, not a page template. To start an app, copy [MochiAppStarter.kt](../../example/src/main/java/ui/feice/mochi/starter/MochiAppStarter.kt). For window setup in your own desktop app, see [Desktop window](../components/desktop-window.md).
