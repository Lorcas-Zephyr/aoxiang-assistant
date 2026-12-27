#!/usr/bin/env python3
# Copyright 2026, mochi-compose contributors
# SPDX-License-Identifier: Apache-2.0
"""
验证 lucide.txt 中全部 @fill 实心变体：
1. 对比线条版与实心版紧致外接框，差异 > 0.1 viewBox 单位的数量必须为 0；
2. 检查实心路径中长度 < 0.05 单位的连续短线段串（多边形化特征），数量必须为 0；
3. 渲染顶部 3 个代表图标 8 倍放大图 + 全部 @fill 图标（线条 / 实心 / 叠加）总表到 build/fill-compare.png。
"""

import math
import sys
from pathlib import Path

import skia

from build_lucide import tokenize_d

ZOOM_ICONS = ("circle-check", "house", "bell")


def d_to_skia_path(d_str):
    toks = tokenize_d(d_str)
    sp = skia.Path()
    idx = 0
    cur_cmd, prev_cmd = "", ""
    cx = cy = sx = sy = lcx = lcy = 0.0

    def nf():
        nonlocal idx
        v = float(toks[idx])
        idx += 1
        return v

    while idx < len(toks):
        t = toks[idx]
        if t.isalpha():
            cur_cmd = t
            idx += 1
            if cur_cmd in "zZ":
                sp.close()
                cx, cy = sx, sy
                prev_cmd = cur_cmd
                continue
        if cur_cmd == "M":
            cx, cy = nf(), nf()
            sp.moveTo(cx, cy)
            sx, sy = cx, cy
            cur_cmd = "L"
        elif cur_cmd == "m":
            cx += nf()
            cy += nf()
            sp.moveTo(cx, cy)
            sx, sy = cx, cy
            cur_cmd = "l"
        elif cur_cmd == "L":
            cx, cy = nf(), nf()
            sp.lineTo(cx, cy)
        elif cur_cmd == "l":
            cx += nf()
            cy += nf()
            sp.lineTo(cx, cy)
        elif cur_cmd == "H":
            cx = nf()
            sp.lineTo(cx, cy)
        elif cur_cmd == "h":
            cx += nf()
            sp.lineTo(cx, cy)
        elif cur_cmd == "V":
            cy = nf()
            sp.lineTo(cx, cy)
        elif cur_cmd == "v":
            cy += nf()
            sp.lineTo(cx, cy)
        elif cur_cmd == "C":
            x1, y1, x2, y2, x, y = nf(), nf(), nf(), nf(), nf(), nf()
            sp.cubicTo(x1, y1, x2, y2, x, y)
            lcx, lcy, cx, cy = x2, y2, x, y
        elif cur_cmd == "c":
            x1, y1 = cx + nf(), cy + nf()
            x2, y2 = cx + nf(), cy + nf()
            x, y = cx + nf(), cy + nf()
            sp.cubicTo(x1, y1, x2, y2, x, y)
            lcx, lcy, cx, cy = x2, y2, x, y
        elif cur_cmd in "Ss":
            x1, y1 = (2.0 * cx - lcx, 2.0 * cy - lcy) if prev_cmd in "CcSs" else (cx, cy)
            if cur_cmd == "S":
                x2, y2, x, y = nf(), nf(), nf(), nf()
            else:
                x2, y2 = cx + nf(), cy + nf()
                x, y = cx + nf(), cy + nf()
            sp.cubicTo(x1, y1, x2, y2, x, y)
            lcx, lcy, cx, cy = x2, y2, x, y
        elif cur_cmd in "Qq":
            if cur_cmd == "Q":
                x1, y1, x, y = nf(), nf(), nf(), nf()
            else:
                x1, y1 = cx + nf(), cy + nf()
                x, y = cx + nf(), cy + nf()
            sp.quadTo(x1, y1, x, y)
            lcx, lcy, cx, cy = x1, y1, x, y
        elif cur_cmd in "Tt":
            x1, y1 = (2.0 * cx - lcx, 2.0 * cy - lcy) if prev_cmd in "QqTt" else (cx, cy)
            if cur_cmd == "T":
                x, y = nf(), nf()
            else:
                x, y = cx + nf(), cy + nf()
            sp.quadTo(x1, y1, x, y)
            lcx, lcy, cx, cy = x1, y1, x, y
        elif cur_cmd in "Aa":
            rx, ry, rot = nf(), nf(), nf()
            large, sweep = int(nf()), int(nf())
            if cur_cmd == "A":
                x, y = nf(), nf()
            else:
                x, y = cx + nf(), cy + nf()
            sp.arcTo(
                rx,
                ry,
                rot,
                skia.Path.kLarge_ArcSize if large else skia.Path.kSmall_ArcSize,
                skia.PathDirection.kCW if sweep else skia.PathDirection.kCCW,
                x,
                y,
            )
            cx, cy = x, y
        else:
            raise ValueError(f"不支持的命令：{cur_cmd}")
        prev_cmd = cur_cmd
    return sp


def count_short_line_chains(d_str, threshold=0.05):
    """统计路径中长度 < threshold 的连续直线段串数与单条短直线数"""
    toks = tokenize_d(d_str)
    idx = 0
    cur_cmd = ""
    cx = cy = sx = sy = 0.0
    consec = 0
    chains = 0
    singles = 0

    def nf():
        nonlocal idx
        v = float(toks[idx])
        idx += 1
        return v

    def on_non_line():
        nonlocal consec, chains
        if consec >= 2:
            chains += 1
        consec = 0

    def on_line(nx, ny):
        nonlocal cx, cy, consec, singles
        length = math.hypot(nx - cx, ny - cy)
        if 1e-9 < length < threshold:
            singles += 1
            consec += 1
        else:
            on_non_line()
        cx, cy = nx, ny

    while idx < len(toks):
        t = toks[idx]
        if t.isalpha():
            cur_cmd = t
            idx += 1
            if cur_cmd in "zZ":
                if math.hypot(sx - cx, sy - cy) > 1e-6:
                    on_line(sx, sy)
                on_non_line()
                cx, cy = sx, sy
                continue
        if cur_cmd == "M":
            on_non_line()
            cx, cy = nf(), nf()
            sx, sy = cx, cy
            cur_cmd = "L"
        elif cur_cmd == "m":
            on_non_line()
            cx += nf()
            cy += nf()
            sx, sy = cx, cy
            cur_cmd = "l"
        elif cur_cmd == "L":
            on_line(nf(), nf())
        elif cur_cmd == "l":
            on_line(cx + nf(), cy + nf())
        elif cur_cmd == "H":
            on_line(nf(), cy)
        elif cur_cmd == "h":
            on_line(cx + nf(), cy)
        elif cur_cmd == "V":
            on_line(cx, nf())
        elif cur_cmd == "v":
            on_line(cx, cy + nf())
        elif cur_cmd in "Cc":
            on_non_line()
            vals = [nf() for _ in range(6)]
            cx, cy = (vals[4], vals[5]) if cur_cmd == "C" else (cx + vals[4], cy + vals[5])
        elif cur_cmd in "SsQq":
            on_non_line()
            vals = [nf() for _ in range(4)]
            cx, cy = (vals[2], vals[3]) if cur_cmd.isupper() else (cx + vals[2], cy + vals[3])
        elif cur_cmd in "Tt":
            on_non_line()
            vals = [nf() for _ in range(2)]
            cx, cy = (vals[0], vals[1]) if cur_cmd == "T" else (cx + vals[0], cy + vals[1])
        elif cur_cmd in "Aa":
            on_non_line()
            vals = [nf() for _ in range(7)]
            cx, cy = (vals[5], vals[6]) if cur_cmd == "A" else (cx + vals[5], cy + vals[6])
        else:
            raise ValueError(f"不支持的命令：{cur_cmd}")
    on_non_line()
    return chains, singles


def tight_bounds_of_records(recs):
    stroke_paint = skia.Paint(
        Style=skia.Paint.kStroke_Style,
        StrokeCap=skia.Paint.kRound_Cap,
        StrokeJoin=skia.Paint.kRound_Join,
    )
    box = None

    def merge(tb):
        nonlocal box
        b = (tb.left(), tb.top(), tb.right(), tb.bottom())
        box = b if box is None else (min(box[0], b[0]), min(box[1], b[1]), max(box[2], b[2]), max(box[3], b[3]))

    for r in recs:
        hd, rd = r.split("|", 1)
        fl_s, w_s = hd.split(",", 1)[:2]
        fl, w = int(fl_s), float(w_s)
        sp = d_to_skia_path(rd)
        if fl & 1:
            merge(sp.computeTightBounds())
        if fl & 2:
            stroke_paint.setStrokeWidth(w)
            dst = skia.Path()
            stroke_paint.getFillPath(sp, dst, None, 16.0)
            merge(dst.computeTightBounds())
    return box


def draw_records(canvas, recs, color, ox, oy, scale):
    canvas.save()
    canvas.translate(ox, oy)
    canvas.scale(scale, scale)
    for r in recs:
        hd, rd = r.split("|", 1)
        fl_s, w_s = hd.split(",", 1)[:2]
        fl, w = int(fl_s), float(w_s)
        sp = d_to_skia_path(rd)
        sp.setFillType(skia.PathFillType.kEvenOdd if (fl & 4) else skia.PathFillType.kWinding)
        if fl & 1:
            canvas.drawPath(sp, skia.Paint(AntiAlias=True, Style=skia.Paint.kFill_Style, Color=color))
        if fl & 2:
            canvas.drawPath(
                sp,
                skia.Paint(
                    AntiAlias=True,
                    Style=skia.Paint.kStroke_Style,
                    StrokeWidth=w,
                    StrokeCap=skia.Paint.kRound_Cap,
                    StrokeJoin=skia.Paint.kRound_Join,
                    Color=color,
                ),
            )
    canvas.restore()


def render_compare_png(base_map, fill_map, diffs, out_png):
    names = sorted(fill_map.keys())
    cols = 4
    rows = math.ceil(len(names) / cols)

    pad = 24
    zoom_scale = 8.0  # 24 * 8 = 192px (8x viewBox)
    zoom_box = int(24 * zoom_scale)
    header_h = 64
    zoom_section_h = zoom_box + 76

    cell_icon = 48
    cell_w = 340
    cell_h = 84
    width = max(cols * cell_w + pad * 2, len(ZOOM_ICONS) * (zoom_box * 3 + 48) + pad * 2)
    height = header_h + zoom_section_h + rows * cell_h + pad * 2

    surface = skia.Surface(width, height)
    canvas = surface.getCanvas()
    canvas.clear(skia.Color(248, 250, 252, 255))

    tf_bold = skia.Typeface.MakeFromName("Segoe UI", skia.FontStyle.Bold())
    tf_mono = skia.Typeface.MakeFromName("Consolas", skia.FontStyle.Normal())
    f_title = skia.Font(tf_bold, 20)
    f_sub = skia.Font(tf_bold, 14)
    f_label = skia.Font(tf_mono, 12)
    f_small = skia.Font(tf_mono, 11)

    ink_dark = skia.Color(15, 23, 42, 255)
    ink_muted = skia.Color(100, 116, 139, 255)
    col_fill_ov = skia.Color(14, 116, 244, 175)
    col_out_ov = skia.Color(239, 68, 68, 175)

    p_text = skia.Paint(AntiAlias=True, Color=ink_dark)
    p_muted = skia.Paint(AntiAlias=True, Color=ink_muted)
    p_card = skia.Paint(AntiAlias=True, Color=skia.Color(255, 255, 255, 255))
    p_border = skia.Paint(AntiAlias=True, Color=skia.Color(226, 232, 240, 255), Style=skia.Paint.kStroke_Style, StrokeWidth=1)
    p_vbox = skia.Paint(AntiAlias=True, Color=skia.Color(203, 213, 225, 255), Style=skia.Paint.kStroke_Style, StrokeWidth=1)

    max_d = max(diffs.values()) if diffs else 0.0
    canvas.drawString(
        f"Mochi Lucide @fill Verification ({len(names)} icons, max bbox diff = {max_d:.4f}) — Outline | Filled | Overlay",
        pad,
        38,
        f_title,
        p_text,
    )

    zy = header_h
    group_w = (width - pad * 2 - 24 * (len(ZOOM_ICONS) - 1)) / len(ZOOM_ICONS)
    for idx, zname in enumerate(ZOOM_ICONS):
        gx = pad + idx * (group_w + 24)
        canvas.drawRoundRect(skia.Rect.MakeXYWH(gx, zy, group_w, zoom_box + 56), 12, 12, p_card)
        canvas.drawRoundRect(skia.Rect.MakeXYWH(gx, zy, group_w, zoom_box + 56), 12, 12, p_border)
        canvas.drawString(f"{zname} (8x: 192x192px, diff={diffs[zname]:.4f})", gx + 14, zy + 24, f_sub, p_text)

        inner_gap = (group_w - 3 * zoom_box) / 4.0
        for m, lbl in enumerate(("Outline", "Filled", "Overlay")):
            ix = gx + inner_gap + m * (zoom_box + inner_gap)
            iy = zy + 36
            canvas.drawRect(skia.Rect.MakeXYWH(ix, iy, zoom_box, zoom_box), p_vbox)
            if m == 0:
                draw_records(canvas, base_map[zname], ink_dark, ix, iy, zoom_scale)
            elif m == 1:
                draw_records(canvas, fill_map[zname], ink_dark, ix, iy, zoom_scale)
            else:
                draw_records(canvas, fill_map[zname], col_fill_ov, ix, iy, zoom_scale)
                draw_records(canvas, base_map[zname], col_out_ov, ix, iy, zoom_scale)
            canvas.drawString(lbl, ix + 4, iy + zoom_box + 14, f_small, p_muted)

    gy0 = header_h + zoom_section_h
    grid_col_w = (width - pad * 2) / cols
    icon_s = cell_icon / 24.0
    for idx, name in enumerate(names):
        r, c = divmod(idx, cols)
        cx = pad + c * grid_col_w
        cy = gy0 + r * cell_h
        canvas.drawRoundRect(skia.Rect.MakeXYWH(cx + 4, cy + 4, grid_col_w - 8, cell_h - 8), 8, 8, p_card)
        canvas.drawRoundRect(skia.Rect.MakeXYWH(cx + 4, cy + 4, grid_col_w - 8, cell_h - 8), 8, 8, p_border)

        iy = cy + (cell_h - cell_icon) / 2.0
        ix0 = cx + 14
        for m in range(3):
            mx = ix0 + m * (cell_icon + 10)
            canvas.drawRect(skia.Rect.MakeXYWH(mx, iy, cell_icon, cell_icon), p_vbox)
            if m == 0:
                draw_records(canvas, base_map[name], ink_dark, mx, iy, icon_s)
            elif m == 1:
                draw_records(canvas, fill_map[name], ink_dark, mx, iy, icon_s)
            else:
                draw_records(canvas, fill_map[name], col_fill_ov, mx, iy, icon_s)
                draw_records(canvas, base_map[name], col_out_ov, mx, iy, icon_s)

        tx = ix0 + 3 * (cell_icon + 10) + 6
        canvas.drawString(name, tx, cy + 36, f_label, p_text)
        canvas.drawString(f"diff={diffs[name]:.4f}", tx, cy + 54, f_small, p_muted)

    out_png.parent.mkdir(parents=True, exist_ok=True)
    surface.makeImageSnapshot().save(str(out_png), skia.kPNG)


def main():
    mod_dir = Path(__file__).resolve().parent.parent
    lucide_txt = mod_dir / "src" / "androidMain" / "assets" / "mochi-icons" / "lucide.txt"
    out_png = mod_dir / "build" / "fill-compare.png"

    base_map = {}
    fill_map = {}
    for line in lucide_txt.read_text(encoding="utf-8").splitlines():
        if not line or line.startswith("#"):
            continue
        parts = line.split("\t")
        key, recs = parts[0], parts[1:]
        if key.endswith("@fill"):
            fill_map[key[:-5]] = recs
        else:
            base_map[key] = recs

    diffs = {}
    bbox_violations = []
    short_chain_violations = []
    short_single_violations = []

    for name in sorted(fill_map):
        ob = tight_bounds_of_records(base_map[name])
        fb = tight_bounds_of_records(fill_map[name])
        diff = max(abs(ob[i] - fb[i]) for i in range(4))
        diffs[name] = diff
        if diff > 0.1:
            bbox_violations.append((name, diff, ob, fb))

        for rec in fill_map[name]:
            chains, singles = count_short_line_chains(rec.split("|", 1)[1], threshold=0.05)
            if chains > 0:
                short_chain_violations.append((name, chains))
            if singles > 0:
                short_single_violations.append((name, singles))

    render_compare_png(base_map, fill_map, diffs, out_png)

    max_diff = max(diffs.values()) if diffs else 0.0
    print(f"已检查 {len(fill_map)} 个 @fill 图标：")
    print(f"  最大外接框差异：{max_diff:.5f} viewBox 单位")
    print(f"  外接框差异 > 0.1 数量：{len(bbox_violations)}")
    for item in bbox_violations:
        print(f"    [BBOX] {item}")
    print(f"  连续短线段串 (< 0.05) 数量：{len(short_chain_violations)}")
    for item in short_chain_violations:
        print(f"    [SHORT_CHAIN] {item}")
    print(f"  单条短线段 (< 0.05) 数量：{len(short_single_violations)}")
    print(f"  对比总表：{out_png}")

    if bbox_violations or short_chain_violations:
        sys.exit(1)


if __name__ == "__main__":
    main()
