#!/usr/bin/env python3
# Copyright 2026, mochi-compose contributors
# SPDX-License-Identifier: Apache-2.0
"""
把 Lucide 静态 SVG 包转成 mochi-icons 资源（lucide.txt / lucide-index.txt / lucide-aliases.txt / LICENSE-lucide.txt）。
实心变体 `<name>@fill` 由原 Lucide 几何经 skia-pathops 曲线布尔运算直接推导，保持 1.5 线宽圆头圆角外轮廓零偏移。

用法：python build_lucide.py <lucide-static package 目录> <输出目录>
"""

import json
import math
import re
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

import pathops

from ionicons_map import combined_legacy_map

NS = "{http://www.w3.org/2000/svg}"
STROKE_SCALE = 0.75  # Lucide 2.0 -> Mochi 1.5 默认线宽
STROKE_WIDTH = 2.0 * STROKE_SCALE
STROKE_OVERSAMPLE = 8.0  # 放大 8 倍求描边偏移再缩回，消除三次贝塞尔偏移容差

TOKEN = re.compile(r"[A-Za-z]|[-+]?(?:\d+\.?\d*|\.\d+)(?:[eE][-+]?\d+)?")
INHERITED = ("fill", "stroke", "stroke-width", "stroke-linecap", "stroke-linejoin", "fill-rule")


def num(v, default=0.0):
    return default if v is None else float(v.replace("px", ""))


def fmt(v):
    s = f"{v:.3f}".rstrip("0").rstrip(".")
    return "0" if s in ("-0", "") else s


def tokenize_d(d):
    out = []
    i, n = 0, len(d)
    cmd, arg = "", 0
    while i < n:
        c = d[i]
        if c in " ,\n\t\r":
            i += 1
            continue
        if c.isalpha() and c not in "eE":
            cmd, arg = c, 0
            out.append(c)
            i += 1
            continue
        if cmd in "aA" and arg % 7 in (3, 4):
            out.append(c)
            i += 1
            arg += 1
            continue
        m = TOKEN.match(d, i)
        if not m:
            raise ValueError(f"无法解析路径：{d[i:i + 24]}")
        out.append(m.group(0))
        i = m.end()
        arg += 1
    return out


def normalize_path(d, scale=1.0):
    """逐命令规整坐标并将圆弧 large/sweep 标志拆开，避免 PathParser 误读压缩连写"""
    raw = tokenize_d(d)
    out = []
    cmd, arg = "", 0
    for t in raw:
        if t.isalpha():
            cmd, arg = t, 0
            out.append(t)
            continue
        if cmd in "aA" and arg % 7 in (3, 4):
            out.append(t)
        elif scale != 1.0 and not (cmd in "aA" and arg % 7 == 2):
            out.append(fmt(float(t) * scale))
        else:
            out.append(fmt(float(t)))
        arg += 1
    s = []
    for t in out:
        if s and not t.isalpha() and not s[-1].isalpha():
            s.append(" ")
        s.append(t)
    return "".join(s)


def rect_d(x, y, w, h, rx=0.0, ry=None):
    if ry is None:
        ry = rx
    rx, ry = min(rx, w / 2), min(ry, h / 2)
    if rx <= 0 or ry <= 0:
        return f"M{fmt(x)} {fmt(y)}h{fmt(w)}v{fmt(h)}h{fmt(-w)}z"
    a = f"a{fmt(rx)} {fmt(ry)} 0 0 1"
    return (
        f"M{fmt(x + rx)} {fmt(y)}h{fmt(w - 2 * rx)}{a} {fmt(rx)} {fmt(ry)}"
        f"v{fmt(h - 2 * ry)}{a} {fmt(-rx)} {fmt(ry)}"
        f"h{fmt(-(w - 2 * rx))}{a} {fmt(-rx)} {fmt(-ry)}"
        f"v{fmt(-(h - 2 * ry))}{a} {fmt(rx)} {fmt(-ry)}z"
    )


def rect_path(e):
    rx_attr, ry_attr = e.get("rx"), e.get("ry")
    rx = num(rx_attr if rx_attr is not None else ry_attr)
    ry = num(ry_attr if ry_attr is not None else rx_attr)
    return rect_d(num(e.get("x")), num(e.get("y")), num(e.get("width")), num(e.get("height")), rx, ry)


def ellipse_d(cx, cy, rx, ry):
    return (
        f"M{fmt(cx - rx)} {fmt(cy)}a{fmt(rx)} {fmt(ry)} 0 1 0 {fmt(2 * rx)} 0"
        f"a{fmt(rx)} {fmt(ry)} 0 1 0 {fmt(-2 * rx)} 0z"
    )


def circle_d(cx, cy, r):
    return ellipse_d(cx, cy, r, r)


def line_path(e):
    return f"M{fmt(num(e.get('x1')))} {fmt(num(e.get('y1')))}L{fmt(num(e.get('x2')))} {fmt(num(e.get('y2')))}"


def poly_path(e, closed):
    nums = [float(m.group(0)) for m in TOKEN.finditer(e.get("points", "")) if not m.group(0).isalpha()]
    if len(nums) < 4:
        return ""
    segs = [f"M{fmt(nums[0])} {fmt(nums[1])}"]
    for i in range(2, len(nums) - 1, 2):
        segs.append(f"L{fmt(nums[i])} {fmt(nums[i + 1])}")
    if closed:
        segs.append("z")
    return "".join(segs)


def element_paths(svg):
    vb = [float(v) for v in svg.get("viewBox", "0 0 24 24").split()]
    scale = 24.0 / vb[2]
    root = {k: svg.get(k) for k in INHERITED if svg.get(k) is not None}
    paths = []
    for e in svg.iter():
        tag = e.tag.replace(NS, "")
        if tag == "path":
            d = normalize_path(e.get("d"), scale)
        elif tag == "rect":
            d = normalize_path(rect_path(e), scale)
        elif tag == "circle":
            d = normalize_path(circle_d(num(e.get("cx")), num(e.get("cy")), num(e.get("r"))), scale)
        elif tag == "ellipse":
            d = normalize_path(ellipse_d(num(e.get("cx")), num(e.get("cy")), num(e.get("rx")), num(e.get("ry"))), scale)
        elif tag == "line":
            d = normalize_path(line_path(e), scale)
        elif tag == "polyline":
            d = normalize_path(poly_path(e, closed=False), scale)
        elif tag == "polygon":
            d = normalize_path(poly_path(e, closed=True), scale)
        elif tag in ("svg", "title", "g"):
            continue
        else:
            raise ValueError(f"不支持的元素：{tag}")
        if not d:
            continue

        def attr(k, default=None):
            return e.get(k, root.get(k, default))

        flags = 0
        if attr("fill", "currentColor") != "none":
            flags |= 1
        stroke = attr("stroke")
        width = 0.0
        if stroke and stroke != "none":
            flags |= 2
            width = num(attr("stroke-width"), 2.0) * scale * STROKE_SCALE
        if flags == 0:
            continue
        if attr("fill-rule") == "evenodd":
            flags |= 4
        flags |= {"round": 8, "square": 16}.get(attr("stroke-linecap"), 0)
        flags |= {"round": 32, "bevel": 64}.get(attr("stroke-linejoin"), 0)
        paths.append(f"{flags},{fmt(width)}|{d}")
    return paths


# --- 基于 skia-pathops 的曲线布尔推导与交点平滑圆角 ---


def _dist(a, b):
    return math.hypot(b[0] - a[0], b[1] - a[1])


def _unit(dx, dy):
    l = math.hypot(dx, dy)
    return (dx / l, dy / l) if l > 1e-9 else (0.0, 0.0)


def _quad_to_cubic_ctrl(p0, p1, p2):
    return (
        (p0[0] + (2.0 / 3.0) * (p1[0] - p0[0]), p0[1] + (2.0 / 3.0) * (p1[1] - p0[1])),
        (p2[0] + (2.0 / 3.0) * (p1[0] - p2[0]), p2[1] + (2.0 / 3.0) * (p1[1] - p2[1])),
    )


def _conic_to_cubics(p0, p1, p2, w):
    """有理二次曲线（圆弧/椭圆弧）经有理中点细分后精确匹配端点切线与中点转为三次贝塞尔"""
    if w < 0.85:
        ql = ((p0[0] + w * p1[0]) / (1.0 + w), (p0[1] + w * p1[1]) / (1.0 + w))
        qr = ((w * p1[0] + p2[0]) / (1.0 + w), (w * p1[1] + p2[1]) / (1.0 + w))
        m = ((p0[0] + 2.0 * w * p1[0] + p2[0]) / (2.0 * (1.0 + w)), (p0[1] + 2.0 * w * p1[1] + p2[1]) / (2.0 * (1.0 + w)))
        w2 = math.sqrt((1.0 + w) * 0.5)
        return _conic_to_cubics(p0, ql, m, w2) + _conic_to_cubics(m, qr, p2, w2)
    lam = 4.0 * w / (3.0 * (1.0 + w))
    c1 = (p0[0] + lam * (p1[0] - p0[0]), p0[1] + lam * (p1[1] - p0[1]))
    c2 = (p2[0] + lam * (p1[0] - p2[0]), p2[1] + lam * (p1[1] - p2[1]))
    return [("C", p0, c1, c2, p2)]


def svg_to_pathops(d, force_close=False):
    """解析 SVG d 到 pathops.Path；输入二次曲线升阶为三次，使输出中的 QUAD/CONIC 仅源于圆弧偏移"""
    tokens = tokenize_d(d)
    p = pathops.Path()
    idx = 0
    cur_cmd, prev_cmd = "", ""
    cx = cy = sx = sy = lcx = lcy = 0.0
    open_sub = False

    def nf():
        nonlocal idx
        v = float(tokens[idx])
        idx += 1
        return v

    while idx < len(tokens):
        t = tokens[idx]
        if t.isalpha():
            cur_cmd = t
            idx += 1
            if cur_cmd in "zZ":
                p.close()
                open_sub = False
                cx, cy = sx, sy
                prev_cmd = cur_cmd
                continue
        if cur_cmd == "M":
            if open_sub and force_close:
                p.close()
            cx, cy = nf(), nf()
            p.moveTo(cx, cy)
            sx, sy = cx, cy
            open_sub = True
            cur_cmd = "L"
        elif cur_cmd == "m":
            if open_sub and force_close:
                p.close()
            cx += nf()
            cy += nf()
            p.moveTo(cx, cy)
            sx, sy = cx, cy
            open_sub = True
            cur_cmd = "l"
        elif cur_cmd == "L":
            cx, cy = nf(), nf()
            p.lineTo(cx, cy)
        elif cur_cmd == "l":
            cx += nf()
            cy += nf()
            p.lineTo(cx, cy)
        elif cur_cmd == "H":
            cx = nf()
            p.lineTo(cx, cy)
        elif cur_cmd == "h":
            cx += nf()
            p.lineTo(cx, cy)
        elif cur_cmd == "V":
            cy = nf()
            p.lineTo(cx, cy)
        elif cur_cmd == "v":
            cy += nf()
            p.lineTo(cx, cy)
        elif cur_cmd == "C":
            x1, y1, x2, y2, x, y = nf(), nf(), nf(), nf(), nf(), nf()
            p.cubicTo(x1, y1, x2, y2, x, y)
            lcx, lcy, cx, cy = x2, y2, x, y
        elif cur_cmd == "c":
            x1, y1 = cx + nf(), cy + nf()
            x2, y2 = cx + nf(), cy + nf()
            x, y = cx + nf(), cy + nf()
            p.cubicTo(x1, y1, x2, y2, x, y)
            lcx, lcy, cx, cy = x2, y2, x, y
        elif cur_cmd in "Ss":
            x1, y1 = (2.0 * cx - lcx, 2.0 * cy - lcy) if prev_cmd in "CcSs" else (cx, cy)
            if cur_cmd == "S":
                x2, y2, x, y = nf(), nf(), nf(), nf()
            else:
                x2, y2 = cx + nf(), cy + nf()
                x, y = cx + nf(), cy + nf()
            p.cubicTo(x1, y1, x2, y2, x, y)
            lcx, lcy, cx, cy = x2, y2, x, y
        elif cur_cmd in "Qq":
            if cur_cmd == "Q":
                x1, y1, x, y = nf(), nf(), nf(), nf()
            else:
                x1, y1 = cx + nf(), cy + nf()
                x, y = cx + nf(), cy + nf()
            c1, c2 = _quad_to_cubic_ctrl((cx, cy), (x1, y1), (x, y))
            p.cubicTo(c1[0], c1[1], c2[0], c2[1], x, y)
            lcx, lcy, cx, cy = x1, y1, x, y
        elif cur_cmd in "Tt":
            x1, y1 = (2.0 * cx - lcx, 2.0 * cy - lcy) if prev_cmd in "QqTt" else (cx, cy)
            if cur_cmd == "T":
                x, y = nf(), nf()
            else:
                x, y = cx + nf(), cy + nf()
            c1, c2 = _quad_to_cubic_ctrl((cx, cy), (x1, y1), (x, y))
            p.cubicTo(c1[0], c1[1], c2[0], c2[1], x, y)
            lcx, lcy, cx, cy = x1, y1, x, y
        elif cur_cmd in "Aa":
            rx, ry, rot = nf(), nf(), nf()
            large, sweep = int(nf()), int(nf())
            if cur_cmd == "A":
                x, y = nf(), nf()
            else:
                x, y = cx + nf(), cy + nf()
            p.arcTo(
                rx,
                ry,
                rot,
                pathops.ArcSize.LARGE if large else pathops.ArcSize.SMALL,
                pathops.Direction.CW if sweep else pathops.Direction.CCW,
                x,
                y,
            )
            cx, cy = x, y
        else:
            raise ValueError(f"不支持的路径命令：{cur_cmd}")
        prev_cmd = cur_cmd
    if open_sub and force_close:
        p.close()
    return p


def _eval_cubic(p0, p1, p2, p3, t):
    u = 1.0 - t
    b0, b1, b2, b3 = u * u * u, 3.0 * u * u * t, 3.0 * u * t * t, t * t * t
    return (
        b0 * p0[0] + b1 * p1[0] + b2 * p2[0] + b3 * p3[0],
        b0 * p0[1] + b1 * p1[1] + b2 * p2[1] + b3 * p3[1],
    )


def _split_cubic(p0, p1, p2, p3, t):
    def lerp(a, b):
        return (a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t)

    q0, q1, q2 = lerp(p0, p1), lerp(p1, p2), lerp(p2, p3)
    r0, r1 = lerp(q0, q1), lerp(q1, q2)
    s = lerp(r0, r1)
    return (p0, q0, r0, s), (s, r1, q2, p3)


def _seg_len(seg, steps=16):
    if seg[0] == "L":
        return _dist(seg[1], seg[2])
    _, p0, p1, p2, p3 = seg
    total = 0.0
    prev = p0
    for i in range(1, steps + 1):
        cur = _eval_cubic(p0, p1, p2, p3, i / steps)
        total += _dist(prev, cur)
        prev = cur
    return total


def _start_tan(seg):
    if seg[0] == "L":
        return _unit(seg[2][0] - seg[1][0], seg[2][1] - seg[1][1])
    _, p0, p1, p2, p3 = seg
    for q in (p1, p2, p3):
        if _dist(p0, q) > 1e-6:
            return _unit(q[0] - p0[0], q[1] - p0[1])
    return (0.0, 0.0)


def _end_tan(seg):
    if seg[0] == "L":
        return _unit(seg[2][0] - seg[1][0], seg[2][1] - seg[1][1])
    _, p0, p1, p2, p3 = seg
    for q in (p2, p1, p0):
        if _dist(q, p3) > 1e-6:
            return _unit(p3[0] - q[0], p3[1] - q[1])
    return (0.0, 0.0)


def _trim_end(seg, d):
    length = _seg_len(seg, 24)
    if d <= 1e-6 or length <= 1e-6:
        return seg
    if seg[0] == "L":
        r = max(0.0, 1.0 - d / length)
        p0, p1 = seg[1], seg[2]
        return ("L", p0, (p0[0] + (p1[0] - p0[0]) * r, p0[1] + (p1[1] - p0[1]) * r))
    lo, hi = 0.0, 1.0
    _, p0, p1, p2, p3 = seg
    for _ in range(18):
        mid = 0.5 * (lo + hi)
        _, right = _split_cubic(p0, p1, p2, p3, mid)
        if _seg_len(("C", *right), 12) > d:
            lo = mid
        else:
            hi = mid
    left, _ = _split_cubic(p0, p1, p2, p3, 0.5 * (lo + hi))
    return ("C", *left)


def _trim_start(seg, d):
    length = _seg_len(seg, 24)
    if d <= 1e-6 or length <= 1e-6:
        return seg
    if seg[0] == "L":
        r = min(1.0, d / length)
        p0, p1 = seg[1], seg[2]
        return ("L", (p0[0] + (p1[0] - p0[0]) * r, p0[1] + (p1[1] - p0[1]) * r), p1)
    lo, hi = 0.0, 1.0
    _, p0, p1, p2, p3 = seg
    for _ in range(18):
        mid = 0.5 * (lo + hi)
        left, _ = _split_cubic(p0, p1, p2, p3, mid)
        if _seg_len(("C", *left), 12) < d:
            lo = mid
        else:
            hi = mid
    _, right = _split_cubic(p0, p1, p2, p3, 0.5 * (lo + hi))
    return ("C", *right)


def _extract_contours(p, restore_arcs=True):
    contours, cur = [], []
    cx = cy = sx = sy = 0.0
    for verb, pts in p:
        if verb == pathops.PathVerb.MOVE:
            if cur:
                contours.append(cur)
                cur = []
            cx, cy = pts[0]
            sx, sy = cx, cy
        elif verb == pathops.PathVerb.LINE:
            nx, ny = pts[0]
            if _dist((cx, cy), (nx, ny)) > 1e-6:
                cur.append(("L", (cx, cy), (nx, ny)))
            cx, cy = nx, ny
        elif verb == pathops.PathVerb.QUAD:
            p0, p1, p2 = (cx, cy), pts[0], pts[1]
            d1, d2 = _dist(p0, p1), _dist(p1, p2)
            if restore_arcs and abs(d1 - d2) <= 0.025 * max(d1, d2, 1e-6):
                u1 = _unit(p1[0] - p0[0], p1[1] - p0[1])
                u2 = _unit(p2[0] - p1[0], p2[1] - p1[1])
                ang = math.acos(max(-1.0, min(1.0, u1[0] * u2[0] + u1[1] * u2[1])))
                cur.extend(_conic_to_cubics(p0, p1, p2, math.cos(ang * 0.5)))
            else:
                c1, c2 = _quad_to_cubic_ctrl(p0, p1, p2)
                cur.append(("C", p0, c1, c2, p2))
            cx, cy = p2
        elif verb == pathops.PathVerb.CONIC:
            cur.extend(_conic_to_cubics((cx, cy), pts[0], pts[1], pts[2]))
            cx, cy = pts[1]
        elif verb == pathops.PathVerb.CUBIC:
            cur.append(("C", (cx, cy), pts[0], pts[1], pts[2]))
            cx, cy = pts[2]
        elif verb == pathops.PathVerb.CLOSE:
            if _dist((cx, cy), (sx, sy)) > 1e-5:
                cur.append(("L", (cx, cy), (sx, sy)))
            if cur:
                contours.append(cur)
                cur = []
            cx, cy = sx, sy
    if cur:
        contours.append(cur)
    return contours


def _smooth_contour(segs, fillet_r=0.42):
    """清理浮点微短段，合并共线边，并对布尔交点尖角做三次贝塞尔平滑圆角与切线连续对齐"""
    cleaned = list(segs)
    changed = True
    while changed and len(cleaned) > 2:
        changed = False
        for i, s in enumerate(cleaned):
            if _seg_len(s, 8) < 0.058:
                prev_i = (i - 1) % len(cleaned)
                mid = (0.5 * (s[1][0] + s[-1][0]), 0.5 * (s[1][1] + s[-1][1]))
                ps = cleaned[prev_i]
                if ps[0] == "L":
                    cleaned[prev_i] = ("L", ps[1], mid)
                else:
                    dx, dy = mid[0] - ps[4][0], mid[1] - ps[4][1]
                    cleaned[prev_i] = ("C", ps[1], ps[2], (ps[3][0] + dx, ps[3][1] + dy), mid)
                cleaned.pop(i)
                next_i = i % len(cleaned)
                ns = cleaned[next_i]
                if ns[0] == "L":
                    cleaned[next_i] = ("L", mid, ns[2])
                else:
                    dx, dy = mid[0] - ns[1][0], mid[1] - ns[1][1]
                    cleaned[next_i] = ("C", mid, (ns[2][0] + dx, ns[2][1] + dy), ns[3], ns[4])
                changed = True
                break

    i = 0
    while i < len(cleaned) and len(cleaned) > 2:
        nxt = (i + 1) % len(cleaned)
        if nxt != i and cleaned[i][0] == "L" and cleaned[nxt][0] == "L":
            t1, t2 = _end_tan(cleaned[i]), _start_tan(cleaned[nxt])
            if t1[0] * t2[0] + t1[1] * t2[1] > 0.9998:
                merged = ("L", cleaned[i][1], cleaned[nxt][2])
                if nxt > i:
                    cleaned[i] = merged
                    cleaned.pop(nxt)
                else:
                    cleaned[0] = merged
                    cleaned.pop()
                continue
        i += 1

    m = len(cleaned)
    if m < 2 or fillet_r <= 0:
        return cleaned

    lengths = [_seg_len(s, 20) for s in cleaned]
    trims = [0.0] * m
    for i in range(m):
        t_in, t_out = _end_tan(cleaned[i - 1]), _start_tan(cleaned[i])
        ang = math.acos(max(-1.0, min(1.0, t_in[0] * t_out[0] + t_in[1] * t_out[1])))
        if ang > math.radians(10.0):
            want = fillet_r * math.tan(min(ang * 0.5, math.radians(82.0)))
            max_allow = min(0.42 * min(lengths[i - 1], lengths[i]), max(0.0, min(lengths[i - 1], lengths[i]) - 0.12))
            d = min(want, max_allow, 0.5)
            if d >= 0.04:
                trims[i] = d

    for i in range(m):
        nxt = (i + 1) % m
        if lengths[i] - trims[i] - trims[nxt] < 0.08 and (trims[i] + trims[nxt]) > 0:
            scale = max(0.0, (lengths[i] - 0.08) / (trims[i] + trims[nxt]))
            trims[i] = trims[i] * scale if trims[i] * scale >= 0.035 else 0.0
            trims[nxt] = trims[nxt] * scale if trims[nxt] * scale >= 0.035 else 0.0

    trimmed = []
    for i in range(m):
        s = cleaned[i]
        if trims[i] > 0:
            s = _trim_start(s, trims[i])
        if trims[(i + 1) % m] > 0:
            s = _trim_end(s, trims[(i + 1) % m])
        trimmed.append(s)

    out = []
    for i in range(m):
        if trims[i] > 0:
            prev_s, curr_s = trimmed[i - 1], trimmed[i]
            a, b = prev_s[-1], curr_s[1]
            ua, ub = _end_tan(prev_s), _start_tan(curr_s)
            chord = _dist(a, b)
            if chord > 1e-4:
                ang = math.acos(max(-0.99, min(0.99, ua[0] * ub[0] + ua[1] * ub[1])))
                w = math.cos(ang * 0.5)
                h = (chord / max(2.0 * w, 0.25)) * min(0.66, (4.0 * w / (3.0 * (1.0 + w))) * 1.06)
                out.append(("C", a, (a[0] + h * ua[0], a[1] + h * ua[1]), (b[0] - h * ub[0], b[1] - h * ub[1]), b))
        out.append(trimmed[i])

    k = len(out)
    for i in range(k):
        prev_s, curr_s = out[i - 1], out[i]
        t_in, t_out = _end_tan(prev_s), _start_tan(curr_s)
        ang = math.acos(max(-1.0, min(1.0, t_in[0] * t_out[0] + t_in[1] * t_out[1])))
        if 1e-4 < ang <= math.radians(10.0):
            joint = prev_s[-1]
            if prev_s[0] == "L" and curr_s[0] == "C":
                hl = _dist(curr_s[1], curr_s[2])
                out[i] = ("C", joint, (joint[0] + hl * t_in[0], joint[1] + hl * t_in[1]), curr_s[3], curr_s[4])
            elif prev_s[0] == "C" and curr_s[0] == "L":
                hl = _dist(prev_s[3], prev_s[4])
                out[i - 1] = ("C", prev_s[1], prev_s[2], (joint[0] - hl * t_out[0], joint[1] - hl * t_out[1]), joint)
            elif prev_s[0] == "C" and curr_s[0] == "C":
                avg = _unit(t_in[0] + t_out[0], t_in[1] + t_out[1])
                h1, h2 = _dist(prev_s[3], prev_s[4]), _dist(curr_s[1], curr_s[2])
                out[i - 1] = ("C", prev_s[1], prev_s[2], (joint[0] - h1 * avg[0], joint[1] - h1 * avg[1]), joint)
                out[i] = ("C", joint, (joint[0] + h2 * avg[0], joint[1] + h2 * avg[1]), curr_s[3], curr_s[4])
    return out


def _contours_to_d(contours):
    parts = []
    for segs in contours:
        if not segs:
            continue
        p0 = segs[0][1]
        cmds = [f"M{fmt(p0[0])} {fmt(p0[1])}"]
        for i, s in enumerate(segs):
            last = i == len(segs) - 1
            if s[0] == "L":
                if last and _dist(s[2], p0) < 0.055:
                    continue
                cmds.append(f"L{fmt(s[2][0])} {fmt(s[2][1])}")
            else:
                _, _, c1, c2, p3 = s
                end = p0 if (last and _dist(p3, p0) < 0.055) else p3
                cmds.append(f"C{fmt(c1[0])} {fmt(c1[1])} {fmt(c2[0])} {fmt(c2[1])} {fmt(end[0])} {fmt(end[1])}")
        cmds.append("z")
        parts.append("".join(cmds))
    return " ".join(parts)


def _op_union(*paths):
    acc = None
    for p in paths:
        acc = pathops.Path(p) if acc is None else pathops.op(acc, p, pathops.PathOp.UNION, fix_winding=False, keep_starting_points=False)
    return acc if acc is not None else pathops.Path()


def _op_diff(a, b):
    return pathops.op(a, b, pathops.PathOp.DIFFERENCE, fix_winding=False, keep_starting_points=False)


def _round_stroke(p, w=STROKE_WIDTH):
    s = p.transform(STROKE_OVERSAMPLE, 0.0, 0.0, STROKE_OVERSAMPLE, 0.0, 0.0)
    s.stroke(w * STROKE_OVERSAMPLE, pathops.LineCap.ROUND_CAP, pathops.LineJoin.ROUND_JOIN, 4.0)
    inv = 1.0 / STROKE_OVERSAMPLE
    return s.transform(inv, 0.0, 0.0, inv, 0.0, 0.0)


def _solid_body(d, w=STROKE_WIDTH):
    fill = svg_to_pathops(d, force_close=True)
    return _op_union(fill, _round_stroke(fill, w))


def _open_stroke(d, w=STROKE_WIDTH):
    return _round_stroke(svg_to_pathops(d, force_close=False), w)


def _extend_open(d, ext_start=3.0, ext_end=3.0):
    segs = _extract_contours(svg_to_pathops(d, force_close=False), restore_arcs=False)[0]
    if ext_start > 0:
        u0 = _start_tan(segs[0])
        p0 = segs[0][1]
        segs = [("L", (p0[0] - ext_start * u0[0], p0[1] - ext_start * u0[1]), p0)] + segs
    elif ext_start < 0:
        segs[0] = _trim_start(segs[0], -ext_start)
    if ext_end > 0:
        u1 = _end_tan(segs[-1])
        p1 = segs[-1][-1]
        segs = segs + [("L", p1, (p1[0] + ext_end * u1[0], p1[1] + ext_end * u1[1]))]
    elif ext_end < 0:
        segs[-1] = _trim_end(segs[-1], -ext_end)
    out = pathops.Path()
    out.moveTo(*segs[0][1])
    for s in segs:
        if s[0] == "L":
            out.lineTo(*s[2])
        else:
            out.cubicTo(*s[2], *s[3], *s[4])
    return out


def _close_arc_circle(d):
    toks = tokenize_d(d)
    x0, y0 = float(toks[1]), float(toks[2])
    rx, ry, rot = float(toks[4]), float(toks[5]), float(toks[6])
    sweep = int(toks[8])
    return f"{d}A{fmt(rx)} {fmt(ry)} {fmt(rot)} 0 {sweep} {fmt(x0)} {fmt(y0)}z"


# 单闭合主体或独立闭合块：全部子段闭合填充 ∪ 1.5 圆头圆角描边
PURE_SOLID_ICONS = {
    "bookmark", "circle", "cloud", "diamond", "droplet", "fast-forward",
    "flame", "folder", "heart", "hexagon", "layout-grid", "message-circle",
    "message-square", "moon", "navigation", "octagon", "pause", "pentagon",
    "phone", "play", "rewind", "shield", "square", "star", "triangle",
    "volume", "zap",
}

# 按原 SVG 子路径序号声明拓扑角色（无手写坐标）
FILL_TOPOLOGY = {
    "bell": {"solid": [1], "stroke": [0]},
    "lightbulb": {"solid": [0], "stroke": [1, 2]},
    "lock": {"solid": [0], "stroke": [1]},
    "lock-open": {"solid": [0], "stroke": [1]},
    "mic": {"solid": [2], "stroke": [0, 1]},
    "monitor": {"solid": [0], "stroke": [1, 2]},
    "pin": {"solid": [1], "stroke": [0]},
    "skip-back": {"solid": [0], "stroke": [1]},
    "skip-forward": {"solid": [1], "stroke": [0]},
    "sparkles": {"solid": [0, 3], "stroke": [1, 2]},
    "sun": {"solid": [0], "stroke": [1, 2, 3, 4, 5, 6, 7, 8]},
    "tv": {"solid": [1], "stroke": [0]},
    "user": {"solid": [0, 1]},
    "users": {"solid": [0, 3], "stroke": [1, 2]},
    "video": {"solid": [0, 1]},
    "volume-1": {"solid": [0], "stroke": [1]},
    "volume-2": {"solid": [0], "stroke": [1, 2]},
    "volume-x": {"solid": [0], "stroke": [1, 2]},
    "camera": {"solid": [0], "cut_ring": [1]},
    "eye": {"solid": [0], "cut_ring": [1]},
    "settings": {"solid": [0], "cut_solid": [1]},
    "cog": {"solid": [13], "stroke_before_cut": [0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11], "cut_solid": [12]},
    "house": {"solid": [1], "cut_open_solid": [0]},
    "shield-check": {"solid": [0], "cut_stroke": [1]},
    "circle-check": {"solid": [0], "cut_stroke": [1]},
    "square-check": {"solid": [0], "cut_stroke": [1]},
    "circle-x": {"solid": [0], "cut_stroke": [1, 2]},
    "circle-plus": {"solid": [0], "cut_stroke": [1, 2]},
    "circle-minus": {"solid": [0], "cut_stroke": [1]},
    "circle-exclamation-point": {"solid": [0], "cut_stroke": [1, 2]},
    "triangle-exclamation-point": {"solid": [0], "cut_stroke": [1, 2]},
    "info": {"solid": [0], "cut_stroke": [1, 2]},
    "circle-pause": {"solid": [0], "cut_stroke": [1, 2]},
    "circle-play": {"solid": [1], "cut_half_solid": [0]},
    "circle-stop": {"solid": [0], "cut_half_solid": [1]},
    "compass": {"solid": [0], "cut_solid": [1]},
    "circle-chevron-down": {"solid": [0], "cut_stroke": [1]},
    "circle-chevron-up": {"solid": [0], "cut_stroke": [1]},
    "circle-chevron-left": {"solid": [0], "cut_stroke": [1]},
    "circle-chevron-right": {"solid": [0], "cut_stroke": [1]},
    "delete": {"solid": [0], "cut_stroke": [1, 2]},
    "tag": {"solid": [0], "cut_solid": [1]},
    "tags": {"solid": [0], "cut_solid": [2], "stroke": [1]},
    "toggle-right": {"solid": [1], "cut_solid": [0]},
    "file": {"solid": [0], "cut_split": [1]},
    "file-text": {"solid": [0], "cut_split": [1], "cut_stroke": [2, 3, 4]},
    "mail": {"solid": [1], "cut_split": [0]},
    "credit-card": {"solid": [0], "cut_split": [1], "cut_stroke": [2]},
    "grid-2x2": {"solid": [2], "cut_split": [0, 1]},
    "thumbs-up": {"solid": [0], "cut_split": [1]},
    "thumbs-down": {"solid": [0], "cut_split": [1]},
}

SPECIAL_FILL_ICONS = {"flag", "circle-check-big", "circle-dot", "send", "pyramid", "trash"}


def _derive_fill_path(name, ds):
    w = STROKE_WIDTH
    if name in PURE_SOLID_ICONS:
        return _op_union(*(_solid_body(d, w) for d in ds))
    if name == "flag":
        return _op_union(svg_to_pathops(ds[0], force_close=True), _open_stroke(ds[0], w))
    if name == "circle-check-big":
        disc = _solid_body(_close_arc_circle(ds[0]), w)
        return _op_union(_op_diff(disc, _open_stroke(ds[1], 3.0 * w)), _open_stroke(ds[1], w))
    if name == "circle-dot":
        return _op_union(_op_diff(_solid_body(ds[1], w), _solid_body(ds[0], 5.0 * w)), _solid_body(ds[0], 2.0 * w))
    if name == "send":
        return _op_diff(_solid_body(ds[0], w), _round_stroke(_extend_open(ds[1], -2.2 * w, 2.0 * w), w))
    if name == "pyramid":
        segs = _extract_contours(svg_to_pathops(ds[1]), restore_arcs=False)[0]
        pa, pb = segs[0][1], segs[-1][-1]
        dx, dy = pb[0] - pa[0], pb[1] - pa[1]
        nx, ny = -dy, dx
        hp = pathops.Path()
        hp.moveTo(pa[0] - dx, pa[1] - dy)
        hp.lineTo(pb[0] + dx, pb[1] + dy)
        hp.lineTo(pb[0] + dx + nx * 2.0, pb[1] + dy + ny * 2.0)
        hp.lineTo(pa[0] - dx + nx * 2.0, pa[1] - dy + ny * 2.0)
        hp.close()
        half = pathops.op(svg_to_pathops(ds[0], force_close=True), hp, pathops.PathOp.INTERSECTION, fix_winding=False, keep_starting_points=False)
        return _op_union(half, _open_stroke(ds[0], w), _open_stroke(ds[1], w))
    if name == "trash":
        body = _solid_body(ds[2], w)
        cuts = _op_union(_open_stroke(ds[3], 2.8 * w), _open_stroke(ds[0], w), _open_stroke(ds[1], w))
        return _op_union(_op_diff(body, cuts), _open_stroke(ds[3], w), _open_stroke(ds[4], w))

    spec = FILL_TOPOLOGY[name]
    res = _op_union(*(_solid_body(ds[i], w) for i in spec["solid"]))
    if "stroke_before_cut" in spec:
        res = _op_union(res, *(_open_stroke(ds[i], w) for i in spec["stroke_before_cut"]))
    cuts = []
    for i in spec.get("cut_stroke", []):
        cuts.append(_open_stroke(ds[i], w))
    for i in spec.get("cut_solid", []):
        cuts.append(_solid_body(ds[i], w))
    for i in spec.get("cut_half_solid", []):
        cuts.append(_solid_body(ds[i], 0.5 * w))
    for i in spec.get("cut_ring", []):
        cuts.append(_open_stroke(ds[i], w))
    for i in spec.get("cut_split", []):
        cuts.append(_round_stroke(_extend_open(ds[i], 2.0 * w, 2.0 * w), w))
    for i in spec.get("cut_open_solid", []):
        ext = _extend_open(ds[i], 2.0 * w, 2.0 * w)
        ext.close()
        cuts.append(_op_union(ext, _round_stroke(ext, w)))
    if cuts:
        res = _op_diff(res, _op_union(*cuts))
    if "stroke" in spec:
        res = _op_union(res, *(_open_stroke(ds[i], w) for i in spec["stroke"]))
    return res


def build_curated_fills(base_records):
    """从原图标几何直接布尔推导生成 `<name>@fill` 实心镂空路径（flags=5: fill + evenOdd）"""
    all_fill_names = sorted(PURE_SOLID_ICONS | set(FILL_TOPOLOGY.keys()) | SPECIAL_FILL_ICONS)
    fills = {}
    for name in all_fill_names:
        if name not in base_records:
            continue
        ds = [r.split("|", 1)[1] for r in base_records[name]]
        raw_path = _derive_fill_path(name, ds)
        contours = [_smooth_contour(c, 0.42) for c in _extract_contours(raw_path, restore_arcs=True)]
        fills[f"{name}@fill"] = [f"5,0|{_contours_to_d(contours)}"]
    return fills


def normalized_svg_body(svg_path):
    return "\n".join(
        line.strip()
        for line in svg_path.read_text(encoding="utf-8").splitlines()
        if not line.strip().startswith("class=") and not line.strip().startswith("<!--")
    )


def main():
    pkg, out = Path(sys.argv[1]), Path(sys.argv[2])
    out.mkdir(parents=True, exist_ok=True)
    version = json.loads((pkg / "package.json").read_text(encoding="utf-8"))["version"]
    tags_json = json.loads((pkg / "tags.json").read_text(encoding="utf-8"))

    all_svgs = {f.stem: f for f in sorted((pkg / "icons").glob("*.svg"))}
    canonical_names = sorted(tags_json.keys())

    base_records = {}
    body_to_canonical = {}
    for name in canonical_names:
        svg_file = all_svgs[name]
        recs = element_paths(ET.parse(svg_file).getroot())
        if not recs:
            raise ValueError(f"{name} 解析出空路径")
        base_records[name] = recs
        body_to_canonical.setdefault(normalized_svg_body(svg_file), name)

    lucide_aliases = {}
    reverse_aliases = {name: set() for name in canonical_names}
    for stem, svg_file in sorted(all_svgs.items()):
        if stem not in tags_json:
            target = body_to_canonical[normalized_svg_body(svg_file)]
            lucide_aliases[stem] = target
            reverse_aliases[target].add(stem)

    legacy_map = combined_legacy_map()
    alias_entries = dict(lucide_aliases)
    for old_name, target in sorted(legacy_map.items()):
        if target not in tags_json:
            raise ValueError(f"兼容映射目标不存在于 Lucide 主目录：{old_name} -> {target}")
        if old_name in tags_json:
            if old_name != target:
                alias_entries[f"@ion:{old_name}"] = target
                reverse_aliases[target].add(old_name)
        else:
            alias_entries[old_name] = target
            reverse_aliases[target].add(old_name)

    curated_fills = build_curated_fills(base_records)
    data_lines = [f"{name}\t" + "\t".join(base_records[name]) for name in canonical_names]
    for fill_key in sorted(curated_fills):
        data_lines.append(f"{fill_key}\t" + "\t".join(curated_fills[fill_key]))
    (out / "lucide.txt").write_text(
        f"# lucide {version}\n" + "\n".join(data_lines) + "\n",
        encoding="utf-8",
        newline="\n",
    )

    index_lines = []
    for name in canonical_names:
        word_set = set()
        for phrase in tags_json[name]:
            for w in phrase.lower().split():
                if w and w != name:
                    word_set.add(w)
        for al in reverse_aliases[name]:
            if al != name and "." not in al:
                word_set.add(al)
        index_lines.append(f"{name}\t7\t{' '.join(sorted(word_set))}")
    (out / "lucide-index.txt").write_text(
        f"# lucide {version}\n" + "\n".join(index_lines) + "\n",
        encoding="utf-8",
        newline="\n",
    )

    alias_lines = [f"{k}\t{alias_entries[k]}" for k in sorted(alias_entries)]
    (out / "lucide-aliases.txt").write_text(
        f"# lucide {version} aliases & ionicons compatibility\n" + "\n".join(alias_lines) + "\n",
        encoding="utf-8",
        newline="\n",
    )

    license_src = pkg / "LICENSE"
    if license_src.exists():
        (out / "LICENSE-lucide.txt").write_text(license_src.read_text(encoding="utf-8"), encoding="utf-8", newline="\n")

    print(
        f"lucide {version}: {len(canonical_names)} 个主图标, "
        f"{len(curated_fills)} 个实心变体, {len(alias_lines)} 条兼容别名",
    )


if __name__ == "__main__":
    main()
