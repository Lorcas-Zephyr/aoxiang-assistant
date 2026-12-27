# Copyright 2026, mochi-compose contributors
# SPDX-License-Identifier: Apache-2.0
"""Build the example fonts from local Noto sources. See THIRD_PARTY_NOTICES.md."""

import argparse
from pathlib import Path

from fontTools import subset
from fontTools.ttLib import TTFont
from fontTools.varLib.instancer import instantiateVariableFont


ROOT = Path(__file__).resolve().parents[2]
FONTS = ROOT / "example/src/commonMain/composeResources/files/font"
WEB_FONTS = ROOT / "example-web/resources/font"


def characters():
    # Include Latin, punctuation and fullwidth forms even if a locale omits them.
    codes = set(range(32, 0x250)) | set(range(0x2000, 0x2070))
    codes.update(range(0x3000, 0x3040))
    codes.update(range(0xFF01, 0xFF61))
    for directory in (
        "example/src/commonMain", "example/src/main/java", "example-desktop/src/main/kotlin", "example-web/src",
        "mochi-compose/src/commonMain", "mochi-icons/src/commonMain",
    ):
        for path in (ROOT / directory).rglob("*.kt"):
            codes.update(map(ord, path.read_text("utf-8")))
    return codes


def common_hanzi():
    """The 6763 characters of GB 2312, which also covers most names, for text that visitors type into the web demo."""
    rows = range(0xB0, 0xF8)
    return {ord(bytes((row, cell)).decode("gb2312")) for row in rows for cell in range(0xA1, 0xFF) if row != 0xD7 or cell < 0xFA}


def subset_font(path, codes):
    font = TTFont(path, recalcTimestamp=False)
    options = subset.Options()
    options.name_IDs = ["*"]
    builder = subset.Subsetter(options=options)
    builder.populate(unicodes=codes)
    builder.subset(font)
    return font


def save(font, path):
    # Android treats hhea as a minimum line height. Use the font's own typographic
    # metrics so that the shared Compose line height applies on both platforms.
    metrics = font["OS/2"]
    # DirectWrite otherwise uses the Windows clipping bounds as line metrics.
    # OS/2 v4 introduced USE_TYPO_METRICS. v3 and v4 share the same fields.
    metrics.version = max(4, metrics.version)
    metrics.fsSelection |= 1 << 7
    font["hhea"].ascent = metrics.sTypoAscender
    font["hhea"].descent = metrics.sTypoDescender
    font["hhea"].lineGap = metrics.sTypoLineGap
    font.save(path)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("sans", type=Path)
    parser.add_argument("serif", type=Path)
    parser.add_argument("mono", type=Path)
    parser.add_argument("--output", type=Path, default=FONTS)
    args = parser.parse_args()
    args.output.mkdir(exist_ok=True, parents=True)
    codes = characters()
    # One variable font per family instead of a file per weight: the four sans weights
    # take about 0.9 MB together instead of 2.1 MB. The app picks weights with FontVariation.
    for name, source in (("sans", args.sans), ("serif", args.serif)):
        font = subset_font(source, codes)
        face = instantiateVariableFont(font, {"wght": (400, 700)}, updateFontNames=True)
        save(face, args.output / f"noto_{name}.ttf")
    save(subset_font(args.mono, codes), args.output / "noto_mono.otf")
    # A browser canvas cannot use system fonts, so the web demo downloads the remaining characters.
    WEB_FONTS.mkdir(exist_ok=True, parents=True)
    rest = instantiateVariableFont(subset_font(args.sans, common_hanzi() - codes), {"wght": 400}, updateFontNames=True)
    save(rest, WEB_FONTS / "noto_sans_common.ttf")


if __name__ == "__main__":
    main()
