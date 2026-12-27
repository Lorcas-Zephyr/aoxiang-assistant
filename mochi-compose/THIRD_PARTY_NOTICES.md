# Third-Party Notices

## Liquid Glass (`liquid.refract.im`)

- **Source**: https://liquid.refract.im/launch/
- **License**: Proprietary / no open-source license; ported and published with the author's permission.

The liquid glass shaders, recipe constants, press feedback curves, and morph trajectories in `mochi-compose/src/commonMain/kotlin/ui/feice/mochi/effect/glass/engine/` (`LiquidShaders.kt`, `LiquidRecipe.kt`, `LiquidPress.kt`, `LiquidTracks.kt`) and the bloom choreography in `mochi-compose/src/commonMain/kotlin/ui/feice/mochi/effect/glass/MochiGlassGroup.kt` are ported from the publicly deployed WebGL implementation at https://liquid.refract.im/launch/ (`GLASS_FS`, `DOWN_FS`, `recipe()`, `tintMatrix()`, `cornerK()`, `PRESS`, `PGLOW`, `TRACKS`, `MORPH_BLUR`), whose author derived the parameters from macOS 27 QuartzCore.

## Kyant Capsule

[Capsule](https://github.com/Kyant0/Capsule) by Kyant is distributed under the [Apache License 2.0](LICENSE). Android uses the published `io.github.kyant0:capsule:2.1.3` AAR.

For desktop, the `desktopCapsule` task in [mochi-compose/build.gradle.kts](mochi-compose/build.gradle.kts) adapts `capsule-2.1.3-sources.jar` at build time. Mochi contributors replaced Android `RectF` and native path calls in `com/kyant/capsule/path/PathSegment.kt` with Compose `Rect`, `Path.arcTo` and `Path.addOval`. The desktop JAR includes the compiled Capsule classes.

Kyant 的 Capsule 采用 [Apache License 2.0](LICENSE)。Android 直接依赖 Capsule 2.1.3 的 AAR。desktop 构建时，`desktopCapsule` 任务读取同版本源码包，将 `PathSegment.kt` 中的 Android `RectF` 和原生路径绘制调用转换为 Compose 的 `Rect`、`Path.arcTo` 和 `Path.addOval`。编译后的 Capsule 类随 desktop JAR 发布。

## Kyant Backdrop (`AndroidLiquidGlass`)

- **Author**: Kyant
- Android `io.github.kyant0:backdrop:1.0.6`
- desktop (Compose Multiplatform) `io.github.kyant0:backdrop:2.0.1`
- **Project**: https://github.com/Kyant0/AndroidLiquidGlass
- **License**: Apache License 2.0 (see [LICENSE](LICENSE))

Shared code under `mochi-compose/src/commonMain/kotlin/ui/feice/mochi/` uses Kyant Backdrop for capture and drawing in `effect/glass/` (`MochiBackdrop.kt`, `GlassMotion.kt`, `MochiVibrant.kt`, `engine/GlassBody.kt`, `engine/LiquidNode.kt`) and `basic/MochiGlassTabBar.kt`. `MochiCombinedBackdrop` in `GlassMotion.kt` adapts upstream `CombinedBackdrop` and exposes its layers for rigid-motion tracking.

玻璃和标签栏的背景采集与绘制使用 Kyant 的 Backdrop，采用 [Apache License 2.0](LICENSE)。Android 仍用 1.0.6，desktop 使用 2.0.1。`GlassMotion.kt` 中的 `MochiCombinedBackdrop` 改编自上游 `CombinedBackdrop`，公开各层供刚体运动跟踪使用。

Mochi’s pressed slider and switch adapt the track sampling, lens parameters, layer scaling and drag response from Kyant’s [LiquidSlider example](https://github.com/Kyant0/AndroidLiquidGlass/blob/e09a0cb02de6d566c9de0070fcd3329d759ea005/app/src/commonMain/kotlin/com/kyant/backdrop/catalog/components/LiquidSlider.kt) and [LiquidToggle example](https://github.com/Kyant0/AndroidLiquidGlass/blob/e09a0cb02de6d566c9de0070fcd3329d759ea005/app/src/commonMain/kotlin/com/kyant/backdrop/catalog/components/LiquidToggle.kt).

## Cresto / Glasense Overscroll

- **Authors**: Kyant & Nevoit (Nevodev/Cresto contributors)
- **Repository**: https://github.com/Nevodev/Cresto
- **Pinned revision**: `74564563a686106d76d7d9a403dd994a4fbcb6a7`
- **Source**: https://github.com/Nevodev/Cresto/tree/74564563a686106d76d7d9a403dd994a4fbcb6a7/glasense-ui/src/main/java/com/nevoit/glasense/core/interaction/overscroll
- **License**: Apache License 2.0 (see [`mochi-compose/src/androidMain/resources/META-INF/mochi-compose/LICENSE-Cresto.txt`](mochi-compose/src/androidMain/resources/META-INF/mochi-compose/LICENSE-Cresto.txt))

`mochi-compose/src/commonMain/kotlin/ui/feice/mochi/effect/overscroll/cresto/OffsetOverscrollEffect.kt` adapts `OffsetOverscrollEffect.kt` and the exponential progress formula from `util/ProgressConverter.kt`. Modifications by `mochi-compose` contributors:

- Package relocation and `internal` visibility, with Mochi's public overscroll API retained as a delegating facade.
- Live spring and curve parameters, plus observable visible offset and axis for collapsing titles and pull-to-refresh.
- Measured viewport sizing and standard Compose layer placement in place of `SingleLayout`.
- Optional external coroutine scope and visible-offset callbacks for custom dropdown scrolling.
- Programmatic reset support for dropdown positioning.

Upstream scroll handling, spring velocity handoff, frame-timing probing, and `isInProgress = false` semantics are preserved. Mochi's fling deceleration policy (`0.998`, stopping near rest at `1dp/s`) remains separate.

## Lucide (`mochi-icons` module)

- **Version**: `1.86.0` (npm package `lucide-static@1.86.0`, tarball SHA-256 `5c028c95218242e68cee6d1076756dc08bcf85283ea2321caebbcc7434bda681`)
- **Project**: https://github.com/lucide-icons/lucide
- **License**: ISC License, Copyright (c) for portions of Lucide are held by Cole Bemis 2013-2026 as part of Feather (MIT). All other copyright (c) for Lucide are held by Lucide Contributors 2026 (see [`mochi-icons/src/androidMain/assets/mochi-icons/LICENSE-lucide.txt`](mochi-icons/src/androidMain/assets/mochi-icons/LICENSE-lucide.txt) and [`mochi-icons/ASSET_NOTICES.md`](mochi-icons/ASSET_NOTICES.md))

`mochi-icons/tools/build_lucide.py` converts upstream `icons/*.svg` files on the `24x24` coordinate grid into compact vector path records at `1.5` base stroke width, synthesizes curated solid/even-odd cutout `@fill` records for closed symbols, and writes legacy Ionicons compatibility aliases (`lucide-aliases.txt` from `mochi-icons/tools/ionicons_map.py`). Chinese search keywords (`lucide-zh.txt`, generated by `mochi-icons/tools/zh_keywords.py`) are original to `mochi-compose`.

## JetBrains Markdown (`mochi-markdown` module)

- **Artifact**: `org.jetbrains:markdown:0.7.18`
- **Project**: https://github.com/JetBrains/markdown
- **License**: Apache License 2.0 (see [LICENSE](LICENSE))

The optional `mochi-markdown` module depends on the published parser and does not copy or modify its source. Applications that do not use `mochi-markdown` do not include it.

可选的 `mochi-markdown` 模块使用 JetBrains 的 Markdown 解析库，采用 [Apache License 2.0](LICENSE)，直接依赖发布版本，未改动源码。不使用该模块的应用不会包含它。

## Nothing Appearance Assets (`mochi-nothing` module)

Font provenance, firmware asset status, and the SIL Open Font License 1.1 notice for Inter (`mochi-nothing/src/androidMain/assets/licenses/Inter-OFL.txt`) in the optional `mochi-nothing` module are documented in [mochi-nothing/ASSET_NOTICES.md](mochi-nothing/ASSET_NOTICES.md).

## Input Method Dictionaries (`mochi-keyboard` & `mochi-ime` modules)

Dictionary source tables are fetched locally into `rust/target/dict-src/` by `rust/mochi-ime-dict/scripts/fetch_sources.sh` and `fetch_rime_ice.sh`, and their license files are packaged alongside the generated assets:

- **`mochi-keyboard` built-in dictionaries (permissive licenses only)**:
  - `fxsjy/jieba` (`dict.txt`) — MIT License
  - `mozillazg/pinyin-data` (`pinyin.txt`, `kTGHZ2013.txt`) — MIT License
  - `mozillazg/phrase-pinyin-data` (`pinyin.txt`) — MIT License
  - `hermitdave/FrequencyWords` (`en_50k.txt`) — MIT License
  - Unicode UCD Unihan (`kTGH` in `rust/mochi-ime-dict/data/tgh_8105.tsv`) & CLDR Emoji annotations — Unicode License v3
  - `BYVoid/OpenCC` (`STCharacters.txt`, `STPhrases.txt` -> `s2t.tsv`) — Apache License 2.0
- **`mochi-ime` application dictionaries (`assets/mochi-ime/pinyin.dict` & `special.tsv`)**:
  - `iDvel/rime-ice` (`8105`, `base`, `ext`, `tencent`, `cn_en`, `en`, `symbols_v`, OpenCC filters) — GPL-3.0
  - `gaboolic/rime-frost` (`base`, `ext`) — GPL-3.0
  - `amzxyz/rime-wanxiang-data` (`jichu.dict.yaml`) — CC BY 4.0
  - `felixonmars/fcitx5-pinyin-zhwiki` (`web-slang`, `zhwiki`) — CC BY-SA 4.0
  - `mirtlecn/rime-radical-pinyin` (`radical_pinyin.dict.yaml`) — GPL-3.0
  - `rime/rime-stroke` (`stroke.dict.yaml`) — LGPL-3.0
  - `chinese-poetry/chinese-poetry` — MIT License
  - `rtransformation/rime-opencc_emoji_symbols` — MIT License
  - `aoguai/rime_kaomoji_dict` — MIT License

## Windows native build / Windows 原生版

These components are used only by `native-win` and `example-native`. They are not part of the Maven artifacts.

以下组件只用于 `native-win` 与 `example-native`，不进入 Maven 产物。

- [Compose Multiplatform Core](https://github.com/JetBrains/compose-multiplatform-core) 1.12.2, Copyright The Android Open Source Project and JetBrains s.r.o., [Apache License 2.0](LICENSE). Sources are downloaded and compiled at build time.
- [Skiko](https://github.com/JetBrains/skiko) 0.150.2, Copyright JetBrains s.r.o., [Apache License 2.0](LICENSE). `native-win/scripts/build_skiko_dll.py` changes its export macro and one file-size comparison for Windows.
- [bitsycore/skiko](https://github.com/bitsycore/skiko) (Apache License 2.0) and [bitsycore/compose-desktop-native](https://github.com/bitsycore/compose-desktop-native) (MIT): the approach of isolating Skia in a C ABI DLL with a GNU import library.
- [Skia](https://skia.org/) m150, built by JetBrains, BSD 3-Clause License, reproduced below. The DLL also links libraries bundled with Skia, including HarfBuzz, ICU, libpng, libjpeg-turbo, libwebp, zlib and Expat, under their own permissive licenses.
- The executable links the Kotlin/Native runtime ([Apache License 2.0](LICENSE)), winpthreads (MIT) and the GCC runtime libraries (GPL 3.0 with the GCC Runtime Library Exception).
- The build downloads the Microsoft C runtime and Windows SDK through [xwin](https://github.com/Jake-Shadle/xwin). Microsoft license terms apply to them.

```text
Copyright (c) 2011 Google Inc. All rights reserved.

Redistribution and use in source and binary forms, with or without
modification, are permitted provided that the following conditions are
met:

  * Redistributions of source code must retain the above copyright
    notice, this list of conditions and the following disclaimer.

  * Redistributions in binary form must reproduce the above copyright
    notice, this list of conditions and the following disclaimer in
    the documentation and/or other materials provided with the
    distribution.

  * Neither the name of the copyright holder nor the names of its
    contributors may be used to endorse or promote products derived
    from this software without specific prior written permission.

THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS
"AS IS" AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT
LIMITED TO, THE IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR
A PARTICULAR PURPOSE ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT
OWNER OR CONTRIBUTORS BE LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL,
SPECIAL, EXEMPLARY, OR CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT
LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES; LOSS OF USE,
DATA, OR PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND ON ANY
THEORY OF LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT
(INCLUDING NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE
OF THIS SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
```

## Example fonts / 示例字体

The Windows example embeds subsets of [Noto Sans SC](https://github.com/google/fonts/tree/main/ofl/notosanssc) (weights 400 to 700) and [Noto Serif SC](https://github.com/google/fonts/tree/main/ofl/notoserifsc) (weights 400 to 700). Each family is one variable font, cut to the 400–700 weight range and subset with fontTools. The SIL Open Font License 1.1 and copyright notices are included in the Android and desktop resources for [Sans](example/src/commonMain/composeResources/files/raw/noto_sans_sc_license.txt) and [Serif](example/src/commonMain/composeResources/files/raw/noto_serif_sc_license.txt).

示例用 fontTools 把 Noto Sans SC 和 Noto Serif SC 可变字体裁到 400–700 字重范围，每个字族一个文件，只保留演示文案所需的字形。Windows 示例打包了 SIL Open Font License 1.1 和版权声明，安卓示例使用系统字体。字体只用于示例，不随组件库发布。

Code snippets use the regular weight of [Noto Sans Mono CJK SC](https://github.com/notofonts/noto-cjk/tree/main/Sans/Mono), subset with fontTools. The Windows apps include its [SIL Open Font License 1.1](example/src/commonMain/composeResources/files/raw/noto_mono_license.txt).

代码片段用 Noto Sans Mono CJK SC 常规字重子集，Windows 示例附带该字体的许可。

The Windows native package replaces the `mochi-nothing` copy of Inter with a Latin-only subset made by `example-native/tools/subset_nothing_inter.py`. The library itself keeps the full font.

Windows 原生包把 `mochi-nothing` 里的 Inter 换成只含拉丁字符的子集，由 `example-native/tools/subset_nothing_inter.py` 生成。组件库本身仍是完整字体。

The web demo uses the same subsets and adds `example-web/resources/font/noto_sans_common.ttf`, the remaining characters of GB 2312 from Noto Sans SC, for text that visitors type.

网页示例使用同一批子集，另附 `example-web/resources/font/noto_sans_common.ttf`，收录 Noto Sans SC 里其余的 GB 2312 汉字，用来显示访客输入的内容。

In the Nothing appearance, the web demo draws dot-matrix text with a subset of [Doto](https://github.com/oliverlalan/Doto), made by `example-web/tools/make_dot_font.py`, under the [SIL Open Font License 1.1](example-web/resources/licenses/Doto-OFL.txt).

网页示例的 Nothing 外观用 Doto 子集显示点阵文字，由 `example-web/tools/make_dot_font.py` 生成，附带 SIL Open Font License 1.1。

To refresh these subsets after a translation change, use fontTools 4.63.0 with the two variable fonts from Google Fonts and the regular CJK mono font linked above. The script copies the OS/2 typographic metrics into the horizontal header and sets USE_TYPO_METRICS so Android and DirectWrite read the same ascent and descent.

翻译增添生僻字后，用 fontTools 4.63.0 和上方链接中的三份原始字体重新生成子集。脚本将 OS/2 排印度量写入 hhea 表并设置 USE_TYPO_METRICS，让 Android 和 DirectWrite 读取相同的上升与下降距离。

```powershell
python example/tools/subset_fonts.py 'NotoSansSC[wght].ttf' 'NotoSerifSC[wght].ttf' NotoSansMonoCJKsc-Regular.otf
```
