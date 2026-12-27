# Copyright 2026, mochi-compose contributors
# SPDX-License-Identifier: Apache-2.0
"""Writes the dot-matrix font of the web demo from Doto (SIL Open Font License 1.1).

Doto has the same advance width and cap height as the dot font in `mochi-nothing`. This fixes one weight with
round dots, keeps Latin and punctuation, and copies the line metrics so layouts stay the same.
Run with fontTools 4.63.0 and the variable font from https://github.com/google/fonts/tree/main/ofl/doto:
python example-web/tools/make_dot_font.py 'Doto[ROND,wght].ttf'
"""

import sys
from pathlib import Path

from fontTools import subset
from fontTools.ttLib import TTFont
from fontTools.varLib.instancer import instantiateVariableFont

TARGET = Path(__file__).resolve().parents[1] / "resources/font/doto.ttf"
RANGES = ((0x20, 0x17F), (0x2010, 0x2044), (0x20AC, 0x20AC), (0x2190, 0x2193), (0x2212, 0x2212))


def main():
    font = instantiateVariableFont(TTFont(sys.argv[1], recalcTimestamp=False), {"ROND": 100, "wght": 800})
    options = subset.Options()
    options.name_IDs = ["*"]
    options.notdef_outline = True
    builder = subset.Subsetter(options=options)
    builder.populate(unicodes=[c for start, end in RANGES for c in range(start, end + 1)])
    builder.subset(font)
    font["hhea"].ascent = font["OS/2"].sTypoAscender = font["OS/2"].usWinAscent = 1000
    font["OS/2"].usWinDescent = 200
    font["hhea"].descent = font["OS/2"].sTypoDescender = -200
    font["hhea"].lineGap = font["OS/2"].sTypoLineGap = 0
    font.save(TARGET)
    print(f"{TARGET.stat().st_size // 1024} KB")


if __name__ == "__main__":
    main()
