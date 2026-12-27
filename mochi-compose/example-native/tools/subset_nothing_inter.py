# Copyright 2026, mochi-compose contributors
# SPDX-License-Identifier: Apache-2.0
"""Writes the Latin-only copy of Inter that the Windows native package ships.

The library keeps the full font for apps. The demo only shows Latin text in Inter and
falls back to the Chinese fonts for the rest, so the package needs Latin, punctuation,
currency and number forms. All OpenType features stay, including tabular figures.
Run with fontTools 4.63.0: python example-native/tools/subset_nothing_inter.py
"""

from pathlib import Path

from fontTools import subset
from fontTools.ttLib import TTFont

ROOT = Path(__file__).resolve().parents[2]
SOURCE = ROOT / "mochi-nothing/src/androidMain/res/font/nothing_inter.ttf"
TARGET = ROOT / "example-native/resources/font/nothing_inter.ttf"

RANGES = (
    (0x20, 0x24F),  # Latin, Latin-1, Latin Extended-A/B
    (0x2B0, 0x36F),  # spacing modifiers, combining marks
    (0x1E00, 0x1EFF),  # Latin Extended Additional
    (0x2000, 0x206F),  # general punctuation
    (0x2070, 0x209F),  # superscripts and subscripts
    (0x20A0, 0x20CF),  # currency
    (0x2100, 0x215F),  # letterlike symbols, number forms
    (0x2190, 0x21FF),  # arrows
    (0x2200, 0x22FF),  # math operators
)


def main():
    font = TTFont(SOURCE, recalcTimestamp=False)
    options = subset.Options()
    options.name_IDs = ["*"]
    options.layout_features = ["*"]
    options.notdef_outline = True
    builder = subset.Subsetter(options=options)
    builder.populate(unicodes=[c for start, end in RANGES for c in range(start, end + 1)])
    builder.subset(font)
    TARGET.parent.mkdir(parents=True, exist_ok=True)
    font.save(TARGET)
    print(f"{SOURCE.stat().st_size // 1024} KB -> {TARGET.stat().st_size // 1024} KB")


if __name__ == "__main__":
    main()
