# Windows native build

[Guides](../../README.md#guides)  /  [简体中文](../zh_CN/guide/windows-native.md)

The Windows native build compiles Mochi and the catalog to an `.exe` with Kotlin/Native. It does not need a Java runtime. The native modules are not published to Maven Central, and their API may change at any time. Apps that depend on Mochi should use the [JVM desktop target](../components/desktop-window.md).

## Run the catalog

Download `mochi-native-windows-x64-<version>.zip` from the [latest GitHub release](https://github.com/feice11/mochi-compose/releases/latest). Unzip it and open `MochiNative.exe`. Keep the other files in the same folder.

It needs 64-bit Windows 10 or 11. OpenGL draws the window. If OpenGL is unavailable, the app draws on the CPU.

## Build from source

The build only runs on Windows. Other systems skip the native modules when Gradle loads the project.

1. Install JDK 21, Python 3.11 or later, and an Android NDK. Set `ANDROID_HOME` if the SDK is not in its default folder.
2. Keep at least 10 GB of free disk space.
3. Run the package task from the repository root.

```powershell
./gradlew :example-native:packageNativeZip
```

The package is written to `example-native/build/distributions/`.

The first build downloads Skia, Skiko and Compose Multiplatform sources, plus the Microsoft C runtime and Windows SDK. Running the build accepts the Microsoft license terms for those files. Versions and SHA-256 checksums of the open-source downloads are fixed in `native-win/scripts/`. The Microsoft files come from the current Visual Studio release.

The optimized link takes about 16 minutes on a 12-thread laptop. Add `-Pmochi.native.fast` while developing to reduce it to about 7 minutes. That build is slower at run time, so do not ship it.

## Source layout

| Path | Contents |
| --- | --- |
| `native-win/skiko` | Builds the Skia bridge DLL and its Kotlin bindings |
| `native-win/compose-*` | Compose modules: upstream sources synced at build time plus Windows implementations |
| `native-win/compose-ui/.../nativewin` | Window, input, IME, rendering and memory management |
| `native-win/mochi-compose` | Compiles the shared Mochi sources with Windows implementations |
| `example-native` | Entry point and self-checks; pages come from `example` and `example-desktop` |

Edit shared pages and components in their original modules. Files under `build/` are generated again on each sync.

## Mouse and wheel

Horizontal content and pagers (`LazyRow`, `HorizontalPager`, `horizontalScroll`, `MochiCarousel`) scroll in these ways without extra code:

- Drag sideways with the left button. On release the content keeps gliding or settles on a page.
- Swipe sideways on a touchpad, or tilt a horizontal mouse wheel.
- Hold `Shift` and turn the normal wheel.
- Turn the normal wheel when nothing under the pointer scrolls vertically.

One wheel notch turns one page of a pager. Dragging inside a text field still selects text.

## Self-checks

Pass one of these arguments to `MochiNative.exe`. Each opens a window, prints the result and exits.

| Argument | Checks |
| --- | --- |
| `--verify-window=<folder>` | Keyboard, resize and DPI changes |
| `--verify-frame=<folder>` | Title bar buttons, maximize and restore |
| `--verify-ime=<folder>` | Input method composition and commit |
| `--verify-pointer` | Click position after resizing; leave the mouse alone while it runs |
| `--verify-scroll=<folder>` | Frame times and missed frames |
| `--verify-motion=<folder>` | Text while moving and scaling, shared element frame times, sideways dragging and wheel; keep the mouse still inside the window while it runs |
| `--verify-pages=<folder>` | Opens every page and saves a screenshot |

## Known limits

- Screen readers cannot read the window yet.
- From `mochi-material3`, only `M3Switch`, `M3Checkbox` and `M3TriStateCheckbox` are included. The rest works alongside Google's Material 3 library, which has no native Windows build.
- The first time an effect appears, it can stall for tens of milliseconds while the graphics driver compiles shaders. Compiled shaders are kept in `%LOCALAPPDATA%\<program name>\ShaderCache` and reused on the next start. You can delete that folder at any time.
