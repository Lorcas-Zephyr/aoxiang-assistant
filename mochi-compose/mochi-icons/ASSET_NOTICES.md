# Mochi Icons Third-Party Asset Notices (`mochi-icons`)

## Lucide Icons

- **Version**: `1.86.0` (npm package `lucide-static@1.86.0`, tarball SHA-256 `5c028c95218242e68cee6d1076756dc08bcf85283ea2321caebbcc7434bda681`)
- **Project**: https://lucide.dev · https://github.com/lucide-icons/lucide
- **License**: ISC License, Copyright (c) 2026 Lucide Icons and Contributors; portions derived from Feather Icons under the MIT License, Copyright (c) 2013-present Cole Bemis (see [`src/androidMain/assets/mochi-icons/LICENSE-lucide.txt`](src/androidMain/assets/mochi-icons/LICENSE-lucide.txt))

### Asset Pipeline & Modifications

1. [`tools/build_lucide.py`](tools/build_lucide.py) converts upstream `icons/*.svg` (`24×24` viewBox) into compact vector path records in `src/androidMain/assets/mochi-icons/lucide.txt`:
   - Basic SVG primitives (`rect`, `circle`, `ellipse`, `line`, `polyline`, `polygon`) are converted to standard path strings, and compressed arc flags are re-spaced for Compose's `PathParser`.
   - Default stroke width is scaled from `2.0` to `1.5` (`1.5dp` at `24dp` icon size) to match Mochi's typographic and control stroke weight, while retaining true `<stroke>` geometry for `LocalMochiSymbolWeight` and `LocalMochiIconDraw`.
   - Curated `@fill` solid/even-odd cutout variants are generated for common filled-state glyphs (badges, media controls, favorites, list tiles), while all remaining icons render with a heavier stroke weight (`2.25`) under `MochiIconStyle.Filled` and square/miter joins under `MochiIconStyle.Sharp`.
2. [`tools/ionicons_map.py`](tools/ionicons_map.py) and `src/androidMain/assets/mochi-icons/lucide-aliases.txt` combine Lucide's upstream icon aliases with a complete compatibility map for legacy Ionicons `8.1.0` names (including `-outline` and `-sharp` variants).
3. [`tools/zh_keywords.py`](tools/zh_keywords.py) generates original Chinese search keywords (`src/androidMain/assets/mochi-icons/lucide-zh.txt`) for `mochi-compose`.
