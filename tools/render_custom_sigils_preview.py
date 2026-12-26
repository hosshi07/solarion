"""Render exact side-by-side geometric & 3D depth comparison preview for the 3 redesigned
original sigils directly from assets/solarion/vfx/sigils.json:
  1. demon_grimoire_sigil (5-Fold Abyssal Pentagram & Demonic Eye Seal)
  2. red_devil_gate       (4/8-Fold Crimson Lance Accelerator Reticle)
  3. apocalypse_sky_sigil (12/9-Fold Sovereign Blood-Moon Cathedral Astrolabe)
"""
from __future__ import annotations

import json
import math
from pathlib import Path
import numpy as np
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parents[1]
SIGILS_PATH = ROOT / "src/main/resources/assets/solarion/vfx/sigils.json"
OUT_DIRS = [
    ROOT / "build/vfx_previews",
    Path(r"C:/Users/hosshi/.gemini/antigravity/brain/9d24963a-da7b-4077-93d2-353cf25f61cc/vfx_previews"),
]
for d in OUT_DIRS:
    d.mkdir(parents=True, exist_ok=True)


def hex_rgb(h: str):
    h = h.lstrip("#")
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16))


def rot_z(p, a):
    c, s = math.cos(a), math.sin(a)
    return (p[0] * c - p[1] * s, p[0] * s + p[1] * c, p[2])


def rot_x(p, a):
    c, s = math.cos(a), math.sin(a)
    return (p[0], p[1] * c - p[2] * s, p[1] * s + p[2] * c)


def rot_y(p, a):
    c, s = math.cos(a), math.sin(a)
    return (p[0] * c + p[2] * s, p[1], -p[0] * s + p[2] * c)


def build_strokes(part, glyphs, segs=96):
    t = part["type"]
    r = part["radius"]
    tau = math.tau
    out = []

    def polar(rad, ang):
        return (rad * math.sin(ang), rad * math.cos(ang), 0.0)

    if t == "point":
        for i in range(4):
            a = i * tau / 4
            out.append(((0, 0, 0), polar(r, a), True))
            out.append((polar(r * 0.76, a), polar(r * 0.76, a + tau / 4), True))
    elif t in ("ring", "polygon", "star"):
        cnt = segs if t == "ring" else part["count"]
        skip = part.get("skip", 1) if t == "star" else 1
        for i in range(cnt):
            a0 = tau * i * skip / cnt
            a1 = tau * (i + 1) * skip / cnt
            out.append((polar(r, a0), polar(r, a1), False))
    elif t in ("ticks", "rays"):
        cnt = part["count"]
        is_tick = (t == "ticks")
        for i in range(cnt):
            ang = tau * i / cnt
            length = (0.082 if i % 3 == 0 else 0.037) if is_tick else r * (1.0 if i % 2 == 0 else 0.7)
            out.append((polar(r if is_tick else 0.04, ang), polar(r + length if is_tick else length, ang), i % 4 == 0))
    elif t == "diamonds":
        cnt = part["count"]
        for i in range(cnt):
            a = tau * i / cnt
            for sgn in (-1, 1):
                c = rot_z((sgn * 0.045, r, 0), a)
                out.append((rot_z((0, r - 0.075, 0), a), c, False))
                out.append((c, rot_z((0, r + 0.11, 0), a), True))
    elif t in ("runes", "symbols"):
        cnt = part["count"]
        sz = part["size"]
        floating = (t == "symbols")
        for i in range(cnt):
            a = tau * i / cnt
            zz = 0.09 * math.sin(3 * a) if floating else 0.0
            glyph = glyphs[i % len(glyphs)]
            for path in glyph.split(" "):
                prev = None
                for j in range(0, len(path), 2):
                    x = (int(path[j]) - 2) * sz / 6.0
                    y = (3 - int(path[j + 1])) * sz / 6.0
                    pos = rot_z((x, r + y, zz), -a)
                    if prev is not None:
                        out.append((prev, pos, i % 3 == 0))
                    prev = pos
    elif t == "bloom":
        cnt = part["count"]
        for i in range(cnt):
            a = i * tau / cnt
            for sgn in (-1, 1):
                mid = rot_z((sgn * r * 0.125, r * 0.265, 0), a)
                out.append(((0, 0, 0), mid, True))
                out.append((mid, rot_z((0, r, 0), a), True))
    return out


def draw_add_line(arr, x0, y0, x1, y1, w, rgb, alpha):
    h, ww, _ = arr.shape
    pad = int(math.ceil(w)) + 2
    minx = max(0, int(min(x0, x1)) - pad)
    maxx = min(ww - 1, int(max(x0, x1)) + pad)
    miny = max(0, int(min(y0, y1)) - pad)
    maxy = min(h - 1, int(max(y0, y1)) + pad)
    if minx > maxx or miny > maxy:
        return
    xs = np.arange(minx, maxx + 1, dtype=np.float32)[None, :]
    ys = np.arange(miny, maxy + 1, dtype=np.float32)[:, None]
    dx, dy = x1 - x0, y1 - y0
    l2 = dx * dx + dy * dy
    if l2 < 1e-6:
        return
    t = np.clip(((xs - x0) * dx + (ys - y0) * dy) / l2, 0.0, 1.0)
    dist = np.sqrt((xs - (x0 + t * dx)) ** 2 + (ys - (y0 + t * dy)) ** 2)
    cov = np.clip(1.0 - (dist - w * 0.5) / 0.9, 0.0, 1.0) * alpha
    for c in range(3):
        arr[miny:maxy + 1, minx:maxx + 1, c] += cov * rgb[c]


def render_sigil(arr, data, key, cx, cy, rad_px, tilt_deg=0.0):
    st = data["styles"][key]
    palette = [hex_rgb(c) for c in st["palette"]]
    glyphs = data["glyphs"]
    depth_mul = st["depth"] * 0.72
    white = (255, 253, 246)
    piece_idx = 0
    for plane in st["planes"]:
        pz = plane["z"]
        for part in plane["parts"]:
            color = palette[piece_idx % len(palette)]
            piece_idx += 1
            ox = part.get("x", 0.0)
            oy = part.get("y", 0.0)
            oz = (pz + part.get("z", 0.0)) * depth_mul
            phase = math.radians(part.get("phase", 0.0))
            lw = max(1.1, rad_px * part["width"])
            alpha = part.get("alpha", 1.0)
            for a, b, hi in build_strokes(part, glyphs):
                pa = rot_z(a, phase)
                pb = rot_z(b, phase)
                pa = (pa[0] + ox, pa[1] + oy, pa[2] + oz)
                pb = (pb[0] + ox, pb[1] + oy, pb[2] + oz)
                if tilt_deg != 0.0:
                    pa = rot_x(pa, math.radians(tilt_deg))
                    pb = rot_x(pb, math.radians(tilt_deg))
                x0, y0 = cx + pa[0] * rad_px, cy - pa[1] * rad_px
                x1, y1 = cx + pb[0] * rad_px, cy - pb[1] * rad_px
                draw_add_line(arr, x0, y0, x1, y1, lw * 2.2, color, 0.28 * alpha)
                draw_add_line(arr, x0, y0, x1, y1, lw, color, 0.78 * alpha)
                draw_add_line(arr, x0, y0, x1, y1, max(0.7, lw * 0.34), white, (0.72 if hi else 0.38) * alpha)


def load_font(size):
    for p in (r"C:\Windows\Fonts\meiryob.ttc", r"C:\Windows\Fonts\msgothic.ttc", r"C:\Windows\Fonts\arialbd.ttf"):
        if Path(p).exists():
            return ImageFont.truetype(p, size)
    return ImageFont.load_default()


def main():
    data = json.loads(SIGILS_PATH.read_text("utf-8"))
    W, H = 1380, 820
    buf = np.zeros((H, W, 3), dtype=np.float32)
    buf[:, :, 0] = 12
    buf[:, :, 1] = 8
    buf[:, :, 2] = 18

    entries = [
        ("demon_grimoire_sigil", "魔人の魔導書\n5芒星＋衛星魔陣5基＋魔眼放射"),
        ("red_devil_gate", "レッドデビル\n4/8角照準レティクル＋双正方形"),
        ("apocalypse_sky_sigil", "アポカリプス\n12/9/7角・4衛星窓＋6衛星節点"),
    ]

    for i, (key, _) in enumerate(entries):
        cx = 230 + i * 460
        # Top row: flat top-down / head-on geometry comparison
        render_sigil(buf, data, key, cx, 260, 155, tilt_deg=0.0)
        # Bottom row: 3D tilted view showing exact layer spacing!
        tilt = 66.0 if key != "red_devil_gate" else 34.0
        render_sigil(buf, data, key, cx, 608, 155, tilt_deg=tilt)

    img = Image.fromarray(np.clip(buf, 0, 255).astype(np.uint8), mode="RGB")
    d = ImageDraw.Draw(img)
    title_f = load_font(21)
    sec_f = load_font(14)
    lbl_f = load_font(12)

    d.text((28, 18), "Custom Redesigned Magic Circles — Silhouette & 3D Layer Depth Verification",
           fill=(255, 224, 172), font=title_f)
    d.text((28, 48), "Top: Head-on / Top-down silhouette   |   Bottom: 3D tilted view showing exact layer separation from sigils.json",
           fill=(192, 182, 208), font=lbl_f)

    for i, (key, desc) in enumerate(entries):
        st = data["styles"][key]
        zs = [p["z"] for p in st["planes"]]
        span_m = (max(zs) - min(zs)) * st["depth"] * 0.72 * st["scale"]
        gap_m = span_m / max(1, len(zs) - 1)
        x0 = 28 + i * 460
        d.rounded_rectangle([x0, 80, x0 + 404, 444], radius=10, outline=(104, 48, 72), width=2)
        d.rounded_rectangle([x0, 464, x0 + 404, 788], radius=10, outline=(104, 48, 72), width=2)
        d.multiline_text((x0 + 202, 404), desc, fill=(255, 206, 214), font=sec_f, anchor="ma", align="center")
        d.text((x0 + 202, 748),
               f"scale={st['scale']}  depth={st['depth']}  全{len(zs)}層  全厚≈{span_m:.2f}m (層間≈{gap_m:.2f}m)",
               fill=(255, 212, 148), font=lbl_f, anchor="mt")

    for out_dir in OUT_DIRS:
        img.save(out_dir / "custom_sigils_preview.png")
    print("Saved custom_sigils_preview.png")


if __name__ == "__main__":
    main()
