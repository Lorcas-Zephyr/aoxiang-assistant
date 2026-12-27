<p align="center">
  <img src="docs/assets/mochi-cover.svg" width="100%" alt="Mochi Compose">
</p>

<p align="center">Android UI components for Jetpack Compose</p>

<p align="center">
  <a href="README.zh-CN.md">简体中文</a> &nbsp; <a href="https://feice11.github.io/mochi-compose/?lang=en">Live demo</a> &nbsp; <a href="https://mosky.cc/en/mochi/">Docs</a> &nbsp; <a href="#installation">Installation</a> &nbsp; <a href="#components">Components</a> &nbsp; <a href="#guides">Guides</a> &nbsp; <a href="https://github.com/feice11/mochi-compose/releases/latest">Demo APK</a> &nbsp; <a href="https://t.me/mochicompose">Telegram</a>
</p>

<p align="center">
  <a href="https://afdian.com/a/feice"><img src="docs/assets/sponsor-en.svg" alt="Sponsor Mochi on afdian" height="68"></a>
</p>

Mochi pairs Android wallpaper colors and Material 3 Expressive shapes with iOS-style grouped lists, collapsing titles and menus that expand from their triggers. The core module works without a `material3` dependency.

Mochi targets Jetpack Compose (AndroidX) first. The Compose Multiplatform desktop target is in Alpha. Its API and behavior may change in any release. The Maven Central artifacts include the desktop variant.

**See it first.** [Try every component in your browser](https://feice11.github.io/mochi-compose/?lang=en), with nothing to install. For haptics and real device performance, install the [demo APK](https://github.com/feice11/mochi-compose/releases/latest). The Windows version is on the same page.

| I want to… | Start here |
|---|---|
| Use Mochi for the first time | [Getting started](docs/guide/getting-started.md), a tutorial that builds a small app |
| Look up a component | [Component list](#components) |
| Move a Material 3 app over screen by screen | [Material 3](docs/guide/material3.md) |
| Check what an upgrade affects | [API stability](docs/guide/api-stability.md) and the [changelog](CHANGELOG.md) |

## Installation

Add `mavenCentral()` to `repositories` in `settings.gradle.kts`. Then add Mochi to your app module’s `build.gradle.kts`:

```kotlin
dependencies {
    implementation("io.github.feice11:mochi-compose:0.7.1")
}
```

You need `minSdk` 23 or higher, `compileSdk` 36 and Kotlin 2.3. Add the modules below if you need them, and keep every module on the same version.

| Module | Use it for |
|---|---|
| `io.github.feice11:mochi-icons` | Lucide icons |
| `io.github.feice11:mochi-ios` | iOS appearance |
| `io.github.feice11:mochi-nothing` | Nothing appearance |
| `io.github.feice11:mochi-material3` | Keeping an existing Material 3 theme while you migrate |
| `io.github.feice11:mochi-navigation3` | Showing a Navigation 3 back stack with Mochi transitions |
| `io.github.feice11:mochi-nav-typed` | Typed `@Serializable` routes for `MochiNavHost`, saved for you |
| `io.github.feice11:mochi-markdown` | Markdown changelogs, agreements and READMEs with the Mochi theme |

## Usage

Put components inside `MochiTheme`. This example shows one setting with a switch:

```kotlin
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        mochiEnableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            MochiTheme { PlaybackScreen() }
        }
    }
}
```

<!-- snippet: playback -->
```kotlin
@Composable
fun PlaybackScreen() {
    var autoplay by rememberSaveable { mutableStateOf(false) }

    MochiLargeTitleScaffold(title = "Playback") {
        MochiListSection {
            MochiListRow(
                title = "Play next episode automatically",
                trailing = { MochiSwitch(checked = autoplay, onCheckedChange = { autoplay = it }) },
            )
        }
    }
}
```

For navigation, dialogs, toasts and colors, see [Getting started](docs/guide/getting-started.md). For a new project you can also copy the [app starter](https://github.com/feice11/mochi-compose/blob/v0.7.1/example/src/main/java/ui/feice/mochi/starter/MochiAppStarter.kt).

## Components

| Category | Reference |
|---|---|
| Navigation | [Titles and search](docs/components/navbar.md), [Tab bar](docs/components/tabbar.md), [Page tabs](docs/components/tab-row.md), [Sidebar](docs/components/sidebar.md), [Navigation rail](docs/components/navigation-rail.md), [Desktop window](docs/components/desktop-window.md), [List and detail](docs/components/list-detail.md), [Guided actions](docs/components/guide-host.md), [Toolbars](docs/components/toolbar.md) |
| Lists | [Groups, editing and index](docs/components/list.md), [Load more](docs/components/load-more.md), [Editable grids](docs/components/editable-grid.md), [Refresh and progress](docs/components/refresh.md), [Task progress](docs/components/task-progress-card.md), [Marquee text](docs/components/marquee-text.md), [Scroll effects](docs/components/scroll-effects.md) |
| Actions | [Buttons and groups](docs/components/button.md), [Loading button](docs/components/loading-button.md), [Chips](docs/components/chip.md), [Segmented control](docs/components/segmented.md), [Switches and tri-state checkboxes](docs/components/switch.md), [Radio button](docs/components/radio-button.md), [M3 controls](docs/components/m3-controls.md) |
| Values | [Horizontal and vertical sliders](docs/components/slider.md), [Intensity slider](docs/components/intensity-slider.md), [Stepper](docs/components/stepper.md) |
| Input | [Text field](docs/components/textfield.md), [Integer field](docs/components/int-field.md), [Suggestion field](docs/components/suggestion-field.md), [Composer and attachments](docs/components/composer-bar.md), [Message bubble](docs/components/message-bubble.md), [Edit menu](docs/components/edit-menu.md) |
| Menus | [Dropdown](docs/components/dropdown.md), [Context menu and preview](docs/components/context-menu.md), [Popovers and radial menus](docs/components/popover.md) |
| Feedback | [Dialogs](docs/components/dialog.md), [Toast queues, undo and banners](docs/components/toast.md), [Tooltip](docs/components/tooltip.md), [Notification stack](docs/components/card-stack.md) |
| Sheets | [Bottom sheets and lazy lists](docs/components/sheet.md), [Sharing](docs/components/share-sheet.md), [Browser](docs/components/browser-sheet.md) |
| Pickers | [Wheels, date and time](docs/components/picker.md), [Date range](docs/components/date-range-field.md), [Calendar](docs/components/calendar.md), [Color](docs/components/color-picker.md), [Selection cards](docs/components/select-frame.md) |
| Display | [Carousel](docs/components/pager.md), [Lightbox and lens](docs/components/spotlight.md), [Badges, avatars and gauges](docs/components/badge.md), [Log view](docs/components/log-view.md), [Stat](docs/components/stat.md), [Expandable text](docs/components/expandable-text.md), [Markdown](docs/components/markdown.md), [Charts](docs/components/chart.md) |
| Graphics | [Icons](docs/components/icons.md), [Symbol effects](docs/components/symbol-effects.md), [Privacy masking](docs/components/privacy.md), [Shapes and morphing](docs/components/shapes.md), [Surface and dividers](docs/components/surface.md) |

## Guides

You can also read these on the [docs site](https://mosky.cc/en/mochi/), with search and a dark theme.

| Category | Reference |
|---|---|
| Start | [Getting started](docs/guide/getting-started.md), [Integration guide](docs/guide/application-integration.md), [Use Mochi in an existing Material 3 app](docs/guide/material3.md), [Android support](docs/guide/compatibility.md) |
| Design | [Design philosophy](docs/guide/philosophy.md), [Design principles](docs/guide/design-principles.md), [Layout from content](docs/guide/layout-patterns.md), [Wide screens and landscape](docs/guide/wide-screens.md), [Draft mode](docs/guide/draft-mode.md) |
| Style | [Theme and materials](docs/guide/theme.md), [iOS](docs/guide/ios-theme.md), [Nothing](docs/guide/nothing-theme.md) |
| Navigation | [Transitions and predictive back](docs/guide/navigation.md), [Typed navigation](docs/guide/typed-navigation.md), [Typed pages, nested stacks and Navigation 3](docs/guide/navigation3.md) |
| Animate | [Spring system](docs/guide/spring-system.md), [Effects](docs/guide/effects.md), [Content transitions and streaming text](docs/guide/content-transitions.md), [Overscroll](docs/guide/overscroll.md) |
| Build your own | [Custom controls](docs/guide/custom-controls.md), [Lint checks](docs/guide/lint.md) |
| Maintain | [API stability](docs/guide/api-stability.md), [Run the example app](docs/guide/running-examples.md), [Adding a component](docs/guide/adding-components.md), [Windows native build](docs/guide/windows-native.md), [Web version](docs/guide/web.md) |

Give your coding assistant [llms.txt](llms.txt) for the project index. Say `draft mode` to agree on the focal point, navigation and omissions in a wireframe before implementation.

## Compatibility

Every component works on Android 6 and later. Newer versions show fuller glass and blur effects. Older ones switch to a simpler look automatically, so you don’t need version checks. See [Android support](docs/guide/compatibility.md) for the full rules.

| Android (AndroidX) | Glass surfaces | Color and motion |
|---|---|---|
| 13+ | AGSL refraction and fusion | Wallpaper colors and system blur |
| 12–12L | Frosted glass with system blur | Wallpaper colors and system blur |
| 10–11 | Frosted glass with GLSL blur | Seed palette and GLSL blur |
| 6–9 | Solid surfaces | Seed palette, fade and scale transitions |

To enable refraction on older versions or turn GLSL off, see [the shader settings](docs/guide/compatibility.md#subsystem-fallback-details).

Use `LocalMochiReduceMotion` to override reduced motion within a subtree. Liquid glass is in beta. See [API stability](docs/guide/api-stability.md) for how public APIs change.

## Building

<p align="center">
  <a href="https://central.sonatype.com/artifact/io.github.feice11/mochi-compose"><img src="https://img.shields.io/maven-central/v/io.github.feice11/mochi-compose?label=Maven%20Central" alt="Maven Central"></a>
  <a href="https://github.com/feice11/mochi-compose/actions/workflows/build.yml"><img src="https://github.com/feice11/mochi-compose/actions/workflows/build.yml/badge.svg" alt="Build"></a>
  <img src="https://img.shields.io/badge/minSdk-23-3DDC84?logo=android&logoColor=white" alt="minSdk 23">
  <img src="https://img.shields.io/badge/Kotlin-2.3-7F52FF?logo=kotlin&logoColor=white" alt="Kotlin 2.3">
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-Apache_2.0-blue.svg" alt="License"></a>
</p>

```bash
./gradlew :example:installDebug     # Android example
./gradlew :example-desktop:run      # Windows example, the desktop target is in Alpha
```

See [Run the example app](docs/guide/running-examples.md) for requirements, packaging and hot reload. To change Mochi itself, start with [Contributing](CONTRIBUTING.md).

## Community

Join [Mochi Community](https://t.me/mochicompose) on Telegram for questions, feedback and projects.

<details>
<summary>Star history</summary>

<a href="https://star-history.com/#feice11/mochi-compose&Date">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="https://api.star-history.com/svg?repos=feice11/mochi-compose&type=Date&theme=dark">
    <img alt="Star history chart" src="https://api.star-history.com/svg?repos=feice11/mochi-compose&type=Date" width="600">
  </picture>
</a>

</details>

## Sponsors

Mochi is maintained by one person in spare time. You can sponsor it on [afdian](https://afdian.com/a/feice). The sponsor list below updates daily.

<a href="https://afdian.com/a/feice"><img src="docs/assets/sponsor-en.svg" alt="Sponsor Mochi on afdian" height="68"></a>

<!-- sponsors:start -->
<table>
  <tr>
    <td align="center"><img src="https://pic1.afdiancdn.com/user/d1676108cac211f18b7252540025c377/avatar/f6eae4f52d41374ec53ec52086ea0f82_w650_h650_s580.png?imageView2/1/w/120/h/120" width="64" height="64" alt="虚言_Xenith"><br><sub>虚言_Xenith</sub></td>
    <td align="center"><img src="https://pic1.afdiancdn.com/user/ba19a0909c5311eb8ebb52540025c377/avatar/dfb1d6a1f872b590f06b0a3c81e60c06_w1000_h1000_s858.png?imageView2/1/w/120/h/120" width="64" height="64" alt="hrsthrt74"><br><sub>hrsthrt74</sub></td>
    <td align="center"><img src="https://pic1.afdiancdn.com/user/5bd4b31acb1111f1a76f5254001e7c00/avatar/8a418c5d7086900eee258a1f2127257b_w1080_h810_s795.jpeg?imageView2/1/w/120/h/120" width="64" height="64" alt="Cremy_2449"><br><sub>Cremy_2449</sub></td>
    <td align="center"><img src="https://pic1.afdiancdn.com/default/avatar/avatar-purple.png?imageView2/1/" width="64" height="64" alt="爱发电用户_19bf3"><br><sub>爱发电用户_19bf3</sub></td>
    <td align="center"><img src="https://pic1.afdiancdn.com/default/avatar/avatar-purple.png?imageView2/1/w/120/h/120" width="64" height="64" alt="蔡徐坤"><br><sub>蔡徐坤</sub></td>
    <td align="center"><img src="https://pic1.afdiancdn.com/user/fff9d61edead11f186265254001e7c00/avatar/4d7b5a7348bd952dcca05c823b940a5d_w1254_h1254_s1138.png?imageView2/1/w/120/h/120" width="64" height="64" alt="zitong"><br><sub>zitong</sub></td>
  </tr>
  <tr>
    <td align="center"><img src="https://pic1.afdiancdn.com/user/1196f4a204ce11ec8d8352540025c377/avatar/2f8aa601052af3bffa965295ee9b8e3e_w853_h853_s31.jpg?imageView2/1/w/120/h/120" width="64" height="64" alt="小蜂-MCsmallbee"><br><sub>小蜂-MCsmallbee</sub></td>
    <td align="center"><img src="https://pic1.afdiancdn.com/user/cf3db9307fd911ef9dad52540025c377/avatar/b466f6da7c8e05cdd04f54186f320d9c_w1254_h1254_s1206.png?imageView2/1/w/120/h/120" width="64" height="64" alt="洛茜不嘻嘻"><br><sub>洛茜不嘻嘻</sub></td>
    <td align="center"><img src="https://pic1.afdiancdn.com/default/avatar/avatar-yellow.png?imageView2/1/w/120/h/120" width="64" height="64" alt="爱发电用户_wtBf"><br><sub>爱发电用户_wtBf</sub></td>
    <td align="center"><img src="https://pic1.afdiancdn.com/user/1a173b46eb2d11f19e1d52540025c377/avatar/d1e6cd8f2201c2bc4cb5e60d8ddce480_w1064_h1064_s538.jpeg?imageView2/1/w/120/h/120" width="64" height="64" alt="夜里种花白天开"><br><sub>夜里种花白天开</sub></td>
    <td align="center"><img src="https://pic1.afdiancdn.com/user/user_upload_osl/9a65584b310246ad7657d7b685d36b81_w132_h132_s2.jpeg?imageView2/1/w/120/h/120" width="64" height="64" alt="锅锅头吉吉"><br><sub>锅锅头吉吉</sub></td>
    <td align="center"><img src="https://pic1.afdiancdn.com/default/avatar/avatar-purple.png?imageView2/1/" width="64" height="64" alt="爱发电用户_80836"><br><sub>爱发电用户_80836</sub></td>
  </tr>
  <tr>
    <td align="center"><img src="https://pic1.afdiancdn.com/user/user_upload_osl/3bc7017a97de308a0d5ea7a9c56aa46a_w100_h100_s3.jpeg?imageView2/1/w/120/h/120" width="64" height="64" alt="袖珍"><br><sub>袖珍</sub></td>
    <td align="center"><img src="https://pic1.afdiancdn.com/user/2e3eeafaf70e11f1963a52540083324c/avatar/faef6f557f96a32716a5617be17a9ed4_w1424_h1424_s159.jpeg?imageView2/1/w/120/h/120" width="64" height="64" alt="Hyemylover"><br><sub>Hyemylover</sub></td>
    <td align="center"><img src="https://pic1.afdiancdn.com/user/05de504aaabf11ed814a52540025c377/avatar/139016c0d1f5d70834f4b729c839c522_w600_h600_s572.png?imageView2/1/w/120/h/120" width="64" height="64" alt="墨北MovTery"><br><sub>墨北MovTery</sub></td>
    <td align="center"><img src="https://pic1.afdiancdn.com/user/4c270a7234dd11ed8ca652540025c377/avatar/bcf95d611ff4ad742a84135404083fda_w4032_h3024_s4799.jpeg?imageView2/1/w/120/h/120" width="64" height="64" alt="te💥at"><br><sub>te💥at</sub></td>
    <td align="center"><img src="https://pic1.afdiancdn.com/default/avatar/avatar-yellow.png?imageView2/1/w/120/h/120" width="64" height="64" alt="lht"><br><sub>lht</sub></td>
  </tr>
</table>
<!-- sponsors:end -->

## Credits

- [Kyant0/Capsule](https://github.com/Kyant0/Capsule): G2 continuous-corner shapes
- [Kyant0/AndroidLiquidGlass](https://github.com/Kyant0/AndroidLiquidGlass): backdrop layer capture (`io.github.kyant0:backdrop`)
- [Nevodev/Cresto](https://github.com/Nevodev/Cresto): overscroll spring and curve adaptation
- [liquid.refract.im](https://liquid.refract.im/launch/): WebGL liquid glass shader and recipe source (ported with permission)
- [miuix](https://github.com/compose-miuix-ui/miuix): project and API conventions
- [Lucide](https://lucide.dev) (ISC): icon artwork for `mochi-icons`

Thanks also to [Bear](https://github.com/mif9499), [MovTery](https://github.com/MovTery), [N.F](https://github.com/aliencodingjava), [Xenith](https://github.com/xenith198) and [yushu789](https://github.com/yushu789).

## License

Licensed under the [Apache License 2.0](LICENSE). Third-party notices and attributions are listed in [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).
