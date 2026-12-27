# Contributing

[简体中文](CONTRIBUTING.zh-CN.md)

Issues and pull requests in English or Chinese are welcome.

## Building an app

To build an app with Mochi, read [Application integration](docs/guide/application-integration.md) and start from [MochiAppStarter.kt](example/src/main/java/ui/feice/mochi/starter/MochiAppStarter.kt). Shared toolbar registration on push pages is the standard application baseline, not a demo-only effect. This guide covers changes to Mochi itself.

## Project layout

```text
mochi-compose/        Kotlin Multiplatform core, Maven Central io.github.feice11:mochi-compose
  src/androidMain/kotlin/ui/feice/mochi/  Android implementations and Android-only APIs
  src/desktopMain/kotlin/ui/feice/mochi/  Desktop JVM implementations (Skiko)
  src/commonMain/kotlin/ui/feice/mochi/   Shared components and platform contracts, packages below
  theme/              MochiTheme, color scheme, control palette, materials, shadow levels, text styles/metrics, system bars, shapes, motion
  basic/              controls and overlays: buttons, dropdown, popover, radial menu, sheet, dialog, tab bar, toolbars, slider, switch, ...
    menu/             shared menu engine for dropdown, context menu, and popover (internal)
    parts/            shared control primitives: thumbs, glyphs, touch-target expansion (internal)
  list/               grouped list sections, rows, swipe rows, reorder, index bar
  navigation/         MochiNavHost, navigator, transitions, predictive back, title scaffolds, tab scaffold, sidebar
  picker/             wheel pickers, date/time/duration pickers, calendar, color picker
  chart/              Swift Charts-style bar, line, and sector/donut charts
  effect/             standalone public visual effects, one subpackage per effect
    content/          content transitions: blur crossfade/text/visibility/reveal/portal, counters, motion ticker, progressive image, morphing icons, theme reveal
    elastic/          press deformation, rubber band, follow springs
    glass/            liquid glass surfaces, groups, capsules, vibrancy, and backdrops, with rendering in engine/
    glow/             press glow highlights
    mask/             progressive edge blur, scroll fade masks, smooth gradients
    metaball/         metaball union and procedural shadows
    overscroll/       overscroll and fling; cresto/ holds the adapted Cresto overscroll (internal)
    scroll/           auto-hiding scrubbable scrollbars, scroll transitions, stretchy headers, velocity blur
    shadow/           procedural shadow drawing
    symbol/           SF Symbols-style discrete/indefinite icon effects, visibility, and variable color
  gesture/            press-and-slide gesture controllers and touch rhythm primitives (internal)
  anim/               MochiMotion / MochiMotions / MochiSprings presets and reduce-motion tokens
  shape/              G2 continuous-corner paths, capsule, superellipse, concentric radii, expressive polygons, and morphing
  overlay/            InWindowOverlay (Android DecorView, desktop Popup, internal)
  utils/              haptics facade, window coordinates, edge-to-edge, prerendering
mochi-ios/            optional iOS appearance (io.github.feice11:mochi-ios): system palette, vibrancy, iosMaterials
mochi-nothing/        optional Nothing appearance (io.github.feice11:mochi-nothing)
mochi-material3/      optional Material 3 migration bridge (io.github.feice11:mochi-material3)
mochi-navigation3/    optional Navigation 3 display (io.github.feice11:mochi-navigation3)
mochi-nav-typed/      typed @Serializable routes for MochiNavHost (io.github.feice11:mochi-nav-typed)
mochi-markdown/       optional Markdown rendering with the Mochi theme (io.github.feice11:mochi-markdown)
mochi-icons/          full Lucide vector set (io.github.feice11:mochi-icons)
mochi-lint/           Android Lint checks shipped inside the mochi-compose AAR (lintPublish)
example/              Android catalog and shared demo sources
  src/commonMain/kotlin/ui/feice/mochi/demo/  shared app shell and appearance settings
    catalog/          catalog registry, sections, grid, and search
    pages/            one demo page per component family
    theme/            appearance, palette, and glass preset pages
    common/           demo-only helpers (DemoPage, DemoSection, ...); consumer apps must not copy them
    onboarding/ about/  first-run onboarding and about page
    tablet/           sidebar shell for tablets and wide windows
    strings/          English and Spanish dictionaries keyed by the Chinese source text
  src/commonMain/composeResources/  shared demo assets
  src/main/java/ui/feice/mochi/
    demo/             MainActivity, WebView page and Android adapters
    starter/          MochiAppStarter, self-contained copyable app skeleton
example-desktop/      Windows catalog, window and desktop adapters
native-win/           Windows Kotlin/Native port: Skia bridge, Compose modules, window host (not published, Windows only)
example-native/       native Windows entry point and self-checks; pages are shared
docs/                 English documentation; docs/zh_CN/ holds 1:1 Chinese counterparts
llms.txt              compact reference index for coding assistants
spotless/             Apache-2.0 license header templates
artifacts/            local debug captures and reference material (git-ignored, never committed)
```

### Where new files go

Keep shared Compose code in `commonMain`. Isolate platform calls behind `expect`/`actual` declarations or interfaces. Keep the same package in `androidMain` and `desktopMain`. When moving public Android functions, preserve their JVM signatures and file names.

`ComponentActivity.mochiEnableEdgeToEdge()` and `ProvideMochiTextToolbar` are Android-only. On desktop the host manages system bars, refresh rate and window color mode. The desktop target has no WebView. See [browser behavior](docs/components/browser-sheet.md) for the available stubs.

1. Put each public component in `basic/` or its domain package (`list/`, `navigation/`, `picker/`, `chart/`) as a focused file group: `MochiXxx.kt`, `MochiXxxDefaults.kt`, and any component-private `internal` helpers (for example `SheetGeometry.kt`) beside it.
2. Place `internal` utilities shared by two or more components in a dedicated subpackage (`basic/menu/`, `basic/parts/`, `effect/glass/engine/`), never loose in `basic/`.
3. Expose standalone visual effects in `effect/<name>/` with public API and KDoc so components share one implementation.
4. Keep appearance-specific tokens and helpers in their own modules (`mochi-ios`, `mochi-nothing`); `mochi-compose` never depends on them.
5. Mirror production packages in tests. In `mochi-compose`, put math and Robolectric/Roborazzi tests in `src/androidUnitTest/kotlin` and instrumentation tests and render benchmarks in `src/androidInstrumentedTest/kotlin`. Place shared JVM tests in `src/commonTest/kotlin` and Skia tests in `src/desktopTest/kotlin`.
6. Keep individual source files around 600 lines or fewer. When a component grows larger, split state holders, geometry math, or subcomponents into sibling files in the same package (`TabBarState.kt`, `NavGeometry.kt`, `MochiListRow.kt`).
7. Keep the repository root clean. Store local debug screenshots and comparison captures under `artifacts/`.

## Before you start

1. Read [Design philosophy](docs/guide/philosophy.md) and [Design principles](docs/guide/design-principles.md). All visual, geometric, and motion changes are reviewed against those rules and their priority order.
2. When building a new component, follow [Adding a component](docs/guide/adding-components.md) and compose existing effects and the menu engine without duplicating gesture or shader logic.
3. Open an issue before starting large API or architectural changes so we can align on the design first.

## Public API and dependencies

Keep Compose Material and Material 3 out of `mochi-compose`, `mochi-ios`, `mochi-nothing` and `mochi-icons` on both targets. Use Compose Foundation for controls. Put integrations with an existing Material theme in the optional `mochi-material3` module. Check dependency changes in review.

**Existing public APIs do not change.** Add beside them and keep old signatures. Removing or changing one needs the maintainer’s approval first. List every API addition, deprecation or change in the pull request. `python .github/scripts/check_api_compat.py` compares the API with the latest release, and CI runs it. See [API stability](docs/guide/api-stability.md).

Use semantic versioning. Patches fix bugs, minor releases add compatible APIs, and breaking changes require a major release. Mark a public API with `@Deprecated` and a usable `ReplaceWith` before removal. Keep it callable throughout at least the next minor series. For example, an API deprecated in 0.6 must remain available throughout 0.7. Keep types from alpha dependencies and experimental APIs out of public signatures, including generic arguments, receivers and callbacks. Check both source and each target's `.api` snapshot.

## Code

- Kotlin Explicit API mode is enabled across library modules: every public declaration requires explicit visibility (`public`), explicit return types, and KDoc.
- Composable parameter order (following miuix conventions):
  1. Required state and callbacks
  2. `modifier: Modifier = Modifier`
  3. `enabled: Boolean = true`
  4. Visual and behavioral parameters defaulted from `MochiXxxDefaults`
  5. Trailing `@Composable` content slot
- Read colors, typography, and shapes exclusively from `MochiTheme`. Use `kotlinx.collections.immutable` (`ImmutableList`) for collection parameters in public APIs.
- Write comments that explain **why**, not what. Existing source comments are mostly in Chinese; English or Chinese is fine for new comments.
- Format before committing with `./gradlew spotlessApply`; CI enforces `./gradlew spotlessCheck` (ktlint + Compose rules + Apache-2.0 license headers).
- Each published module tracks public binary signatures under `<module>/api/`. CI runs `./gradlew apiCheck` to verify them. After an intentional public API change, run `./gradlew apiDump` and include the `.api` diff in the same commit.
- Liquid glass shaders and recipe constants in `effect/glass/engine/` are ported directly from the [liquid.refract.im](https://liquid.refract.im/launch/) WebGL renderer (see [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)). Preserve the upstream constants; `LiquidRecipeTest` verifies them against reference outputs from the original JavaScript implementation.
- After adding or renaming classes in `mochi-compose` or `example`, run `./gradlew updateBaselineProfiles` to regenerate `baseline-prof.txt` (Android packaging tools require per-class rules and do not expand package wildcards).

## Docs and demo

Write for a developer who is new to Mochi.

- Open each page with what the component does, in plain words, and a short example that works when pasted. Details, parameters and edge cases come later.
- Mark opening examples with `<!-- snippet: name -->` and keep their source in `example/src/main/java/ui/feice/mochi/starter/`. `check_docs.py` compares the two, so examples always compile.
- Keep one idea per paragraph. Use a list when a table cell needs more than one sentence.

### KDoc

KDoc is what people read in the editor while calling the API. Write it for them, in Chinese like the existing docs.

- Start with what the component does and where to use it. When similar components exist, say how to choose.
- Then cover what callers must know: who holds the state, when callbacks run, what `null` means, and any limits.
- Describe each parameter in one sentence, including its unit. Self-explanatory ones such as `modifier` and `content` can be left out.
- Give main components a short example.
- Leave out the development process: how it used to work, why it changed, what it was based on, where numbers came from. Put implementation details in regular comments inside the function body.
- For APIs kept only for older code, name the replacement.

```kotlin
// Don't
/** 步进器（iOS UIStepper 逆向尺寸），旧版长按会多加一次，现已修复。@param step 步长 */

// Do
/**
 * 用减号和加号按钮调整一个整数，适合份数、人数这类范围不大的值。
 * 范围很大时用 [MochiIntField] 直接输入。
 *
 * @param step 每次加减多少。
 */
```

Run `python .github/scripts/check_kdoc.py` before committing. It reports missing descriptions, wrong parameter names and development history.

### Keep related files in sync

When changing a component's public API, defaults, or visible behavior, update all of the following together:

- `docs/` (English reference and guides)
- `docs/zh_CN/` (1:1 Chinese reference and guides)
- Corresponding demo page under `example/`
- `EXAMPLE_VERSION_CODE` in `gradle.properties`: increment by `1` when runtime demo behavior changes; pure documentation edits or starter changes that do not alter the launched demo app do not require a bump.

### Example app

Every platform compiles the pages in `example/src/commonMain/kotlin`, so edit shared pages there. Keep platform code in the same package under `example/src/main/java` and `example-desktop/src/main/kotlin`. See [Run the example app](docs/guide/running-examples.md) for commands, packaging and hot reload.

Page text is written in Chinese in the source. Add its English and Spanish translations to the matching pair of files in `demo/strings/`.

## Verification scope

Always honor the verification scope requested for the current task. Clean compilation is not proof of interactive or on-device behavior, and this checklist does not authorize operating connected devices when acceptance testing is reserved by the user. Report formatting/build checks, automated JVM tests, and device verification separately.

### Fast verification while iterating

Check only what the change can affect; every push runs the full suite in CI (`.github/workflows/build.yml`). Use debug builds locally; build release only to inspect R8 output or measure performance. Locally, `spotlessCheck` only looks at files changed against `origin/main`; pass `-PspotlessAll` to check the whole repository as CI does.

| Change | Run locally |
|---|---|
| Docs only | Run `python .github/scripts/check_docs.py` for local links, translations and README coverage. |
| Component code | `./gradlew spotlessCheck :mochi-compose:compileDebugKotlinAndroid :mochi-compose:compileKotlinDesktop`, plus related tests |
| Visible appearance | `./gradlew :mochi-compose:testDebugUnitTest -Proborazzi.test.verify=true --tests "*ScreenshotTestClass*"` |
| Shared demo page | `./gradlew :example:compileDebugKotlin :example-desktop:compileKotlin` |
| Android demo or starter | `./gradlew :example:compileDebugKotlin` (use `:example:assembleDebug` when you need to install it) |
| Desktop demo | `./gradlew :example-desktop:compileKotlin` (`:example-desktop:hotRunDesktop -Pmochi.startPage=<Page>` for live UI checks) |
| Public API | Add `./gradlew apiCheck` (`apiDump` after adding APIs) and `python .github/scripts/check_api_compat.py` |
| Lint rules | `./gradlew :mochi-lint:test` |
| Release builds, all screenshots, baseline profiles | Leave to CI, or run before tagging a release |

## Testing

- Build release artifacts:
  `./gradlew :mochi-compose:assembleRelease :example:assembleRelease`
- Run unit and JVM screenshot tests (requires JDK 21):
  `./gradlew :mochi-compose:verifyRoborazziDebug :mochi-ios:testReleaseUnitTest :mochi-nothing:testReleaseUnitTest :mochi-icons:testReleaseUnitTest :mochi-material3:verifyRoborazziDebug :mochi-material3:testReleaseUnitTest :mochi-material3:desktopTest :mochi-markdown:verifyRoborazziDebug :mochi-markdown:desktopTest`
  Robolectric and Roborazzi render core components in light and dark mode on the JVM and compare against baselines in `<module>/src/androidUnitTest/screenshots/` (used by `mochi-compose`, `mochi-material3` and `mochi-markdown`) without an emulator. After an intentional visual change, run `./gradlew :mochi-compose:recordRoborazziDebug` (`:mochi-material3:recordRoborazziDebug` for the M3 controls, `:mochi-markdown:recordRoborazziDebug` for Markdown), inspect every changed PNG diff, and commit the updated baselines.
- Compile instrumentation tests (also run in CI):
  `./gradlew :mochi-compose:compileDebugAndroidTestKotlinAndroid :example:compileDebugAndroidTestKotlin`
- Manual verification in the catalog app: check light and dark themes, scaled-up system font sizes, and system animations disabled in Developer Options.
- When modifying metaball shaders, add a corresponding scene to `MochiRenderBenchmark` and run `./gradlew :mochi-compose:connectedDebugAndroidTest`.

The `example` `release` build enables R8 code shrinking by default (Kotlin 2.3.21 with AGP 9.0.1). Pass `-PmochiMinify=false` only for explicit diagnostics; resource shrinking is disabled to preserve calibration assets resolved dynamically by name. Never mix performance numbers from R8-minified and unminified builds.

Instrumentation tests target `debug` by default. Passing `-PmochiTestBuildType=release` runs them against the R8-optimized `release` app and loads `example/proguard-benchmark-target.pro` to keep shared entry points reached only by test runners; record whether this flag was set alongside any benchmark APK hash.

## Releasing

Pushing a `v<version>` tag (such as `v0.3.0`) triggers `.github/workflows/publish.yml`, which runs `apiCheck` and unit/screenshot tests, publishes `mochi-compose`, `mochi-icons`, `mochi-ios`, `mochi-nothing`, `mochi-material3`, `mochi-navigation3`, `mochi-nav-typed`, and `mochi-markdown` to Maven Central as `io.github.feice11:<module>:<version>`, and creates a GitHub Release attaching the signed example APK with release notes extracted from that version's section in [CHANGELOG.md](CHANGELOG.md).

Before tagging a release, rename `## Unreleased / 未发布` in `CHANGELOG.md` to `## <version> — <date>` (the workflow aborts if `## <version>` is missing) and advance `VERSION_NAME` in `gradle.properties` to the next `-SNAPSHOT`. Maven POM metadata lives in `gradle.properties`; CI requires repository secrets `MAVEN_CENTRAL_USERNAME`, `MAVEN_CENTRAL_PASSWORD` (Sonatype Central Portal user token), `SIGNING_KEY`, and `SIGNING_KEY_PASSWORD`. For local dry runs without GPG signing, run `./gradlew publishToMavenLocal -PVERSION_NAME=0.3.0`.

## Commits

Use `<scope>: <summary>` where `<scope>` is one of `library`, `docs`, `example`, `build`, or `fix`. Separate core library changes from example and documentation updates into distinct commits when practical.

## License

By contributing, you agree that your contributions are licensed under the [Apache License 2.0](LICENSE). New source files require the standard copyright header (added automatically by `./gradlew spotlessApply`).
