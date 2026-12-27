# Web version

[Guides](../../README.md#guides)  /  [简体中文](../zh_CN/guide/web.md)

The web version compiles Mochi and the example catalog to WebAssembly, so anyone can try each component from a link without installing anything. It is Alpha and meant for demos. The web modules are not published to Maven Central.

**Try it: [feice11.github.io/mochi-compose](https://feice11.github.io/mochi-compose/)**

## Open a specific page

Add parameters to the address to open a page directly, for sharing or embedding in documentation.

| Parameter | Purpose | Example |
| --- | --- | --- |
| `page` | Route of the page to open | `?page=slider` |
| `lang` | Interface language: `zh`, `en` or `es` | `?page=slider&lang=en` |

Use an `iframe` to embed it in another page:

```html
<iframe src="https://feice11.github.io/mochi-compose/?page=slider" width="390" height="720" title="Mochi slider"></iframe>
```

## Browser requirements

| Browser | Minimum version |
| --- | --- |
| Chrome, Edge | 119 |
| Firefox | 120 |
| Safari on iPhone and Mac | 18.2 |

The first visit downloads about 10 MB. The browser caches it afterwards.

## Build from source

You need JDK 21. The web modules are left out of the build unless you pass `-Pmochi.web`.

```bash
./gradlew -Pmochi.web :example-web:wasmJsBrowserDistribution
```

The site is written to `example-web/build/dist/wasmJs/productionExecutable/` and works on any static host. Opening `index.html` from disk does not work. Start a local web server to view it:

```bash
python -m http.server 8000 --directory example-web/build/dist/wasmJs/productionExecutable
```

### Keep moving text steady

The published Skia runtime snaps small text to whole pixels, so text jitters during page transitions. Build a corrected runtime first and the site picks it up automatically. It needs Linux or macOS and Emscripten 4.0.7, and takes about 5 minutes:

```bash
python3 web/scripts/build_skiko_web.py
```

The Web workflow on GitHub already includes this step, and publishes the site after each change to `main`. The site also builds without it, but text will jitter.

## Source layout

| Path | Contents |
| --- | --- |
| `web/mochi-compose` | Compiles the shared Mochi sources and adds the browser parts |
| `web/scripts` | Builds the corrected Skia runtime |
| `example-web` | Page entry point; pages come from `example` |

Edit shared pages and components in their original modules.

## Known limits

- A browser canvas cannot read system fonts. The bundled font covers everyday Simplified Chinese. Rare characters, Arabic and emoji may appear blank.
- The first time an effect appears, it can stall briefly while the browser compiles shaders.
- The Nothing appearance uses the open-source Doto font for dot-matrix text, so its glyphs differ slightly from Android.
- There is no built-in browser or web preview. Links open in a new tab.
