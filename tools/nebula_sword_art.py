#!/usr/bin/env python3
"""Generate Nebula Sword (星雲の剣) 3D item model faithfully matching Gitogremitok's
cosmic greatsword, complete with multi-material atlas, 12-frame animated twinkling
nebula blade texture, .mcmeta, and multi-angle UV-textured preview sheet.

Outputs:
  - src/main/resources/assets/solarion/models/item/nebula_sword.json
  - src/main/resources/assets/solarion/textures/item/nebula_sword.png
  - src/main/resources/assets/solarion/textures/item/nebula_sword_stars.png (+ .mcmeta)
  - build/astral_cavern_previews/nebula_sword_preview.png
  - artifact astral_cavern_previews/nebula_sword_preview.png
"""
from __future__ import annotations

import json
import math
import random
from pathlib import Path
from typing import Any

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src/main/resources/assets/solarion"
TEX_ITM = ASSETS / "textures/item"
MOD_ITM = ASSETS / "models/item"
PREV_BUILD = ROOT / "build/astral_cavern_previews"
PREV_ART = Path(r"C:\Users\hosshi\.gemini\antigravity\brain\9d24963a-da7b-4077-93d2-353cf25f61cc\astral_cavern_previews")

for d in (TEX_ITM, MOD_ITM, PREV_BUILD, PREV_ART):
    d.mkdir(parents=True, exist_ok=True)


def clamp(v: float, lo: float = 0.0, hi: float = 255.0) -> int:
    return int(max(lo, min(hi, round(v))))


def lerp(a: tuple[int, int, int], b: tuple[int, int, int], t: float) -> tuple[int, int, int]:
    t = max(0.0, min(1.0, t))
    return (
        clamp(a[0] + (b[0] - a[0]) * t),
        clamp(a[1] + (b[1] - a[1]) * t),
        clamp(a[2] + (b[2] - a[2]) * t),
    )


def noise2d(x: float, y: float, seed: int = 0) -> float:
    return (
        math.sin(x * 0.71 + y * 0.43 + seed * 1.7) * 0.45
        + math.cos(x * 0.39 - y * 0.87 + seed * 2.3) * 0.35
        + math.sin((x + y) * 1.21 + seed * 0.9) * 0.20
    ) * 0.5 + 0.5


def load_font(sz: int) -> ImageFont.ImageFont:
    for fp in ("C:/Windows/Fonts/meiryo.ttc", "C:/Windows/Fonts/YuGothM.ttc", "C:/Windows/Fonts/arial.ttf"):
        if Path(fp).exists():
            try:
                return ImageFont.truetype(fp, sz)
            except OSError:
                pass
    return ImageFont.load_default()


# Palette faithfully matching tools/gitogremitok_art.py!
PAL = {
    "navy_plate": ((10, 14, 28),  (22, 33, 66),  (44, 62, 108), (82, 108, 152)),
    "steel_trim": ((26, 34, 52),  (54, 68, 96),  (92, 112, 144), (138, 160, 188)),
    "leather":    ((18, 14, 26),  (38, 29, 46),  (62, 48, 72),  (92, 74, 106)),
    "blade_edge": ((38, 52, 82),  (74, 96, 134), (124, 152, 192), (178, 208, 240)),
    "core_gem":   ((26, 62, 108), (52, 118, 174), (92, 176, 224), (176, 232, 255)),
}


def make_material_atlas() -> Image.Image:
    """64x64 texture atlas divided into 4x4 grid of 16x16 tiles (UV in MC 0..16 units).
    Row 0 (y=0..4 UV):  [0..4] steel_trim | [4..8] navy_plate | [8..12] leather | [12..16] blade_edge
    Row 1 (y=4..8 UV):  [0..4] core_gem
    """
    im = Image.new("RGBA", (64, 64), (16, 20, 34, 255))
    px = im.load()

    def fill_tile(tx: int, ty: int, key: str, mode: str) -> None:
        c0, c1, c2, c3 = PAL[key]
        x0, y0 = tx * 16, ty * 16
        for ly in range(16):
            for lx in range(16):
                n = noise2d(lx * 0.8, ly * 0.8, tx * 7 + ty * 13 + 3)
                edge = (lx == 0 or ly == 0 or lx == 15 or ly == 15)
                if mode == "steel":
                    t = 0.28 + n * 0.48
                    col = lerp(c0, c2, t)
                    if lx == 1 or ly == 1:
                        col = lerp(col, c3, 0.55)
                    elif edge:
                        col = c0
                    elif lx in (2, 13) and ly in (2, 13):
                        col = c3
                elif mode == "navy":
                    t = 0.25 + n * 0.55
                    col = lerp(c0, c2, t)
                    if edge:
                        col = c0
                    elif lx == 7 or lx == 8:
                        col = lerp(col, PAL["core_gem"][1], 0.48)
                elif mode == "leather":
                    rib = 0.5 + 0.5 * math.sin(ly * 1.45)
                    col = lerp(c0, c2, 0.22 + rib * 0.56 + (n - 0.5) * 0.20)
                    if lx in (0, 15):
                        col = c0
                elif mode == "edge":
                    grad = 1.0 - abs(lx - 7.5) / 7.5
                    col = lerp(c0, c3, 0.20 + grad * 0.68 + (n - 0.5) * 0.14)
                    if ly in (0, 15):
                        col = lerp(col, c1, 0.35)
                elif mode == "gem":
                    d = math.hypot((lx - 7.5) / 7.5, (ly - 7.5) / 7.5)
                    t = max(0.0, 1.0 - d * 0.92)
                    col = lerp(c0, c3, t ** 1.15)
                    if 5 <= lx <= 7 and 4 <= ly <= 6:
                        col = lerp(col, (238, 250, 255), 0.72)
                px[x0 + lx, y0 + ly] = col + (255,)

    fill_tile(0, 0, "steel_trim", "steel")
    fill_tile(1, 0, "navy_plate", "navy")
    fill_tile(2, 0, "leather", "leather")
    fill_tile(3, 0, "blade_edge", "edge")
    fill_tile(0, 1, "core_gem", "gem")
    im.save(TEX_ITM / "nebula_sword.png")
    return im


def make_blade_stars_sheet(num_frames: int = 12) -> list[Image.Image]:
    """32x32 per frame (vertical sheet 32x384), seamless drifting nebula & twinkling stars
    strictly matching Gitogremitok's cosmic blade palette.
    """
    sz = 32
    sheet = Image.new("RGBA", (sz, sz * num_frames), (6, 9, 24, 255))
    rng = random.Random(94021)
    stars = []
    for _ in range(38):
        stars.append((
            rng.uniform(1.0, sz - 2.0),
            rng.uniform(0.0, sz),
            rng.choice((1.0, 1.0, 2.0)),  # drift loops per cycle
            rng.uniform(0.0, math.tau),   # twinkle phase
            rng.choice((1, 2, 2, 3)),     # twinkle freq
            rng.random(),                 # color/cross type
        ))

    frames: list[Image.Image] = []
    for fi in range(num_frames):
        t = fi / float(num_frames)
        ph = t * math.tau
        fr = Image.new("RGBA", (sz, sz), (6, 9, 24, 255))
        px = fr.load()
        for y in range(sz):
            for x in range(sz):
                # Subtle cosmic edge darkening so blade outline stays razor sharp
                edge_d = min(x, sz - 1 - x) / (sz * 0.5)
                neb1 = (
                    math.sin(x * 0.34 + y * 0.20 - ph) * 0.48
                    + math.cos(y * 0.26 - x * 0.16 + ph) * 0.34
                    + math.sin((x + y) * 0.19 + ph) * 0.18
                ) * 0.5 + 0.5
                neb2 = (
                    math.sin(x * 0.22 - y * 0.31 + ph) * 0.55
                    + math.cos(y * 0.18 + x * 0.24 - ph) * 0.45
                ) * 0.5 + 0.5
                base = lerp((6, 9, 24), (16, 28, 62), neb1 * 0.85)
                if neb2 > 0.52:
                    k = (neb2 - 0.52) / 0.48
                    base = lerp(base, (68, 92, 168), k * 0.62)
                if neb1 > 0.64:
                    k = (neb1 - 0.64) / 0.36
                    base = lerp(base, (72, 142, 204), k * 0.58)
                # Subtle metallic sheen along center fuller & edges
                if edge_d < 0.12:
                    base = lerp(base, (92, 128, 178), 0.42)
                px[x, y] = base + (255,)

        # Crisp drifting & twinkling stars
        for sx, sy, spd, sph, twf, kind in stars:
            cy = (sy - t * spd * sz) % sz
            tw = 0.20 + 0.80 * (0.5 + 0.5 * math.sin(ph * twf + sph))
            if tw < 0.32:
                continue
            ix, iy = int(sx) % sz, int(cy) % sz
            if kind > 0.80:
                col = (224, 240, 255)
            elif kind > 0.42:
                col = (132, 196, 248)
            else:
                col = (188, 156, 246)
            old = px[ix, iy][:3]
            px[ix, iy] = lerp(old, col, min(1.0, tw)) + (255,)
            if kind > 0.83 and tw > 0.66:
                for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                    nx, ny = ix + dx, iy + dy
                    if 0 <= nx < sz and 0 <= ny < sz:
                        old2 = px[nx, ny][:3]
                        px[nx, ny] = lerp(old2, col, (tw - 0.45) * 0.85) + (255,)

        sheet.paste(fr, (0, fi * sz))
        frames.append(fr)

    sheet.save(TEX_ITM / "nebula_sword_stars.png")
    (TEX_ITM / "nebula_sword_stars.png.mcmeta").write_text(
        json.dumps({"animation": {"frametime": 4, "interpolate": True}}, indent=2) + "\n",
        encoding="utf-8",
    )
    return frames


def make_box(
    frm: list[float],
    to: list[float],
    tex: str,
    uv: list[float],
    rot: dict[str, Any] | None = None,
    glow: int | None = None,
) -> dict[str, Any]:
    el: dict[str, Any] = {
        "from": frm,
        "to": to,
        "faces": {f: {"uv": uv, "texture": tex} for f in ("up", "down", "north", "south", "east", "west")},
    }
    if rot is not None:
        el["rotation"] = rot
    if glow is not None:
        el["forge_data"] = {"block_light": glow, "sky_light": glow}
    return el


def build_model_json() -> dict[str, Any]:
    UV_STEEL = [0.15, 0.15, 3.85, 3.85]
    UV_NAVY = [4.15, 0.15, 7.85, 3.85]
    UV_LEATHER = [8.15, 0.15, 11.85, 3.85]
    UV_EDGE = [12.15, 0.15, 15.85, 3.85]
    UV_GEM = [0.15, 4.15, 3.85, 7.85]

    UV_STAR_FULL = [0.2, 0.2, 15.8, 15.8]
    UV_STAR_LOWER = [0.5, 8.0, 15.5, 15.8]
    UV_STAR_UPPER = [1.0, 0.5, 15.0, 8.5]
    UV_STAR_TIP = [3.0, 0.2, 13.0, 5.2]

    # Built vertical along +Y (grip centered near y=-4, broad blade flat in X-Y plane, thin along Z),
    # matching dark_knight_sword.json conventions so firstperson/thirdperson align naturally!
    els: list[dict[str, Any]] = [
        # --- Pommel & subdued cerulean counterweight gem ---
        make_box([6.3, -11.8, 6.7], [9.7, -9.2, 9.3], "#mat", UV_STEEL),
        make_box([6.8, -12.6, 7.1], [9.2, -11.6, 8.9], "#mat", UV_STEEL),
        make_box([6.9, -11.4, 6.4], [9.1, -9.6, 9.6], "#mat", UV_GEM, glow=11),

        # --- Two-handed ribbed leather grip & steel collars ---
        make_box([7.0, -9.2, 7.1], [9.0, 0.6, 8.9], "#mat", UV_LEATHER),
        make_box([6.6, -9.2, 6.7], [9.4, -8.4, 9.3], "#mat", UV_STEEL),
        make_box([6.7, -5.0, 6.8], [9.3, -4.2, 9.2], "#mat", UV_STEEL),
        make_box([6.6, -0.4, 6.7], [9.4, 0.5, 9.3], "#mat", UV_STEEL),

        # --- Grand winged/horned steel crossguard (faithful to Gitogremitok!) ---
        make_box([3.2, 0.4, 6.4], [12.8, 3.0, 9.6], "#mat", UV_STEEL),
        make_box([6.0, -0.2, 6.1], [10.0, 3.4, 9.9], "#mat", UV_STEEL),
        # Central glowing pale-blue core gem protruding front & back
        make_box([6.6, 0.6, 5.7], [9.4, 2.8, 10.3], "#mat", UV_GEM, glow=12),
        # Swept left & right crossguard wings angled upward toward blade (+22° / -22°)
        make_box([-0.8, 0.9, 6.8], [4.2, 3.0, 9.2], "#mat", UV_STEEL,
                 rot={"origin": [3.6, 1.6, 8.0], "axis": "z", "angle": -22.5}),
        make_box([11.8, 0.9, 6.8], [16.8, 3.0, 9.2], "#mat", UV_STEEL,
                 rot={"origin": [12.4, 1.6, 8.0], "axis": "z", "angle": 22.5}),
        # Outer steel wing tips aligned flush to rotated wing ends
        make_box([-1.3, 2.5, 7.05], [0.5, 4.9, 8.95], "#mat", UV_EDGE,
                 rot={"origin": [-0.4, 3.4, 8.0], "axis": "z", "angle": 22.5}),
        make_box([15.5, 2.5, 7.05], [17.3, 4.9, 8.95], "#mat", UV_EDGE,
                 rot={"origin": [16.4, 3.4, 8.0], "axis": "z", "angle": -22.5}),

        # --- Ornate navy ricasso clamping collar ---
        make_box([4.8, 2.8, 6.6], [11.2, 4.6, 9.4], "#mat", UV_NAVY),
        make_box([5.5, 4.4, 6.9], [10.5, 5.4, 9.1], "#mat", UV_STEEL),

        # --- Cosmic greatsword blade (animated twinkling nebula starlight!) ---
        # Lower broad cosmic blade section
        make_box([5.1, 4.6, 7.25], [10.9, 15.8, 8.75], "#stars", UV_STAR_LOWER, glow=12),
        # Lower metallic edge bevel strips
        make_box([4.5, 4.6, 7.5], [5.2, 15.8, 8.5], "#mat", UV_EDGE),
        make_box([10.8, 4.6, 7.5], [11.5, 15.8, 8.5], "#mat", UV_EDGE),

        # Mid sculpted cosmic blade section (slightly narrower)
        make_box([5.4, 15.6, 7.3], [10.6, 25.0, 8.7], "#stars", UV_STAR_UPPER, glow=12),
        make_box([4.85, 15.6, 7.55], [5.45, 24.8, 8.45], "#mat", UV_EDGE),
        make_box([10.55, 15.6, 7.55], [11.15, 24.8, 8.45], "#mat", UV_EDGE),

        # Raised central cosmic fuller ridge running along both broad faces
        make_box([6.8, 4.8, 6.92], [9.2, 26.2, 9.08], "#stars", UV_STAR_FULL, glow=13),

        # Spear-point upper taper & keen tip
        make_box([6.0, 24.8, 7.42], [10.0, 28.4, 8.58], "#stars", UV_STAR_TIP, glow=12),
        make_box([5.5, 24.8, 7.62], [6.05, 28.0, 8.38], "#mat", UV_EDGE),
        make_box([9.95, 24.8, 7.62], [10.5, 28.0, 8.38], "#mat", UV_EDGE),
        make_box([6.8, 28.2, 7.55], [9.2, 30.8, 8.45], "#stars", UV_STAR_TIP, glow=13),
        make_box([7.35, 30.4, 7.68], [8.65, 31.9, 8.32], "#mat", UV_EDGE),
    ]

    model = {
        "parent": "minecraft:block/block",
        "textures": {
            "mat": "solarion:item/nebula_sword",
            "stars": "solarion:item/nebula_sword_stars",
            "particle": "#mat",
        },
        "display": {
            "gui": {"rotation": [10, -18, -42], "translation": [-0.5, -0.5, 0], "scale": [0.36, 0.36, 0.36]},
            "ground": {"rotation": [0, 0, 12], "translation": [0, 6.6, 0], "scale": [0.40, 0.40, 0.40]},
            "fixed": {"rotation": [0, 180, 0], "translation": [0, -1.2, 0], "scale": [0.42, 0.42, 0.42]},
            "firstperson_righthand": {"rotation": [-4, -96, 4], "translation": [2.0, 3.0, -4.2], "scale": [0.56, 0.56, 0.56]},
            "firstperson_lefthand": {"rotation": [-4, -96, 4], "translation": [2.0, 3.0, -4.2], "scale": [0.56, 0.56, 0.56]},
            "thirdperson_righthand": {"rotation": [0, -90, 0], "translation": [0, 9.8, 1.0], "scale": [0.88, 0.88, 0.88]},
            "thirdperson_lefthand": {"rotation": [0, 90, 0], "translation": [0, 9.8, 1.0], "scale": [0.88, 0.88, 0.88]},
        },
        "elements": els,
    }
    (MOD_ITM / "nebula_sword.json").write_text(json.dumps(model, indent=2) + "\n", encoding="utf-8")
    return model


def rot_vec(v: tuple[float, float, float], axis: str, deg: float) -> tuple[float, float, float]:
    r = math.radians(deg)
    c, s = math.cos(r), math.sin(r)
    x, y, z = v
    if axis == "x":
        return (x, y * c - z * s, y * s + z * c)
    if axis == "y":
        return (x * c + z * s, y, -x * s + z * c)
    return (x * c - y * s, x * s + y * c, z)


def render_item_view(
    model: dict[str, Any], mat_tex: Image.Image, star_tex: Image.Image,
    yaw: float, pitch: float, roll: float = 0.0, w: int = 230, h: int = 340, scale: float = 6.2,
    bg: tuple[int, int, int] = (20, 24, 38),
) -> Image.Image:
    im = Image.new("RGBA", (w, h), bg + (255,))
    d = ImageDraw.Draw(im)
    quads = []
    cx, cy, cz = 8.0, 9.6, 8.0
    light = (0.35, 0.68, -0.64)

    for el in model["elements"]:
        x0, y0, z0 = el["from"]
        x1, y1, z1 = el["to"]
        corners = [
            (x0, y0, z0), (x1, y0, z0), (x1, y1, z0), (x0, y1, z0),
            (x0, y0, z1), (x1, y0, z1), (x1, y1, z1), (x0, y1, z1),
        ]
        if "rotation" in el:
            ro = el["rotation"]
            ox, oy, oz = ro["origin"]
            ax, deg = ro["axis"], ro["angle"]
            corners = [
                tuple(a + b for a, b in zip(rot_vec((c[0] - ox, c[1] - oy, c[2] - oz), ax, deg), (ox, oy, oz)))
                for c in corners
            ]
        wc = [(c[0] - cx, c[1] - cy, c[2] - cz) for c in corners]
        wc = [rot_vec(rot_vec(rot_vec(p, "z", roll), "y", yaw), "x", pitch) for p in wc]

        face_idxs = {
            "north": [0, 1, 2, 3],
            "south": [5, 4, 7, 6],
            "west":  [4, 0, 3, 7],
            "east":  [1, 5, 6, 2],
            "up":    [3, 2, 6, 7],
            "down":  [4, 5, 1, 0],
        }
        for fname, idxs in face_idxs.items():
            fd = el["faces"][fname]
            pts = [wc[i] for i in idxs]
            e1 = (pts[1][0] - pts[0][0], pts[1][1] - pts[0][1], pts[1][2] - pts[0][2])
            e2 = (pts[3][0] - pts[0][0], pts[3][1] - pts[0][1], pts[3][2] - pts[0][2])
            nx = e1[1] * e2[2] - e1[2] * e2[1]
            ny = e1[2] * e2[0] - e1[0] * e2[2]
            nz = e1[0] * e2[1] - e1[1] * e2[0]
            nl = math.sqrt(nx * nx + ny * ny + nz * nz) or 1.0
            nx, ny, nz = nx / nl, ny / nl, nz / nl
            if nz > 0.12:
                continue
            src = star_tex if fd["texture"] == "#stars" else mat_tex
            sw, sh = src.size
            u0, v0, u1, v1 = fd["uv"]
            crop = src.crop((
                clamp(u0 / 16.0 * sw, 0, sw - 1),
                clamp(v0 / 16.0 * sh, 0, sh - 1),
                clamp(u1 / 16.0 * sw, 1, sw),
                clamp(v1 / 16.0 * sh, 1, sh),
            ))
            dot = max(0.0, -(nx * light[0] + ny * light[1] - nz * light[2]))
            is_glow = "forge_data" in el
            shade = (0.85 + 0.25 * dot) if is_glow else (0.58 + 0.52 * dot)
            z_avg = sum(p[2] for p in pts) / 4.0
            proj = [(w * 0.5 + p[0] * scale, h * 0.5 - p[1] * scale) for p in pts]
            quads.append((z_avg, proj, crop, shade, is_glow))

    quads.sort(key=lambda t: -t[0])
    for _, proj, crop, shade, is_glow in quads:
        cw, ch = crop.size
        cpx = crop.load()
        rs = gs = bs = cnt = 0
        for yy in range(ch):
            for xx in range(cw):
                r, g, b, _ = cpx[xx, yy]
                rs += r; gs += g; bs += b; cnt += 1
        avg = (clamp(rs / cnt * shade), clamp(gs / cnt * shade), clamp(bs / cnt * shade), 255)
        d.polygon(proj, fill=avg)
        # Render crisp starlight/nebula detail grid on cosmic blade faces
        if is_glow and cw >= 8 and ch >= 8:
            steps_x, steps_y = min(8, cw), min(12, ch)
            for sy in range(steps_y):
                fv0, fv1 = sy / steps_y, (sy + 1) / steps_y
                py = min(ch - 1, int((sy + 0.5) / steps_y * ch))
                for sx in range(steps_x):
                    fu0, fu1 = sx / steps_x, (sx + 1) / steps_x
                    px_i = min(cw - 1, int((sx + 0.5) / steps_x * cw))
                    r, g, b, _ = cpx[px_i, py]
                    def bl(uu: float, vv: float) -> tuple[float, float]:
                        tx = proj[0][0] * (1 - uu) + proj[1][0] * uu
                        ty = proj[0][1] * (1 - uu) + proj[1][1] * uu
                        bx = proj[3][0] * (1 - uu) + proj[2][0] * uu
                        by = proj[3][1] * (1 - uu) + proj[2][1] * uu
                        return (tx * (1 - vv) + bx * vv, ty * (1 - vv) + by * vv)
                    d.polygon([bl(fu0, fv0), bl(fu1, fv0), bl(fu1, fv1), bl(fu0, fv1)],
                              fill=(clamp(r * shade), clamp(g * shade), clamp(b * shade), 255))
        d.line(proj + [proj[0]], fill=(14, 18, 28, 120), width=1)
    return im


def make_preview(model: dict[str, Any], mat_tex: Image.Image, frames: list[Image.Image]) -> None:
    W, H = 1220, 620
    canvas = Image.new("RGBA", (W, H), (16, 19, 30, 255))
    d = ImageDraw.Draw(canvas)
    ft, fs, fx = load_font(20), load_font(14), load_font(12)
    d.text((22, 14), "Nebula Sword (星雲の剣) — Gitogremitok's Cosmic Greatsword (Space / ATK 11 / 5% Drop)",
           fill=(196, 224, 255), font=ft)

    views = [
        ("BROAD SIDE (Front)", 0, 0, 0, 210, 360, 6.8),
        ("EDGE / SIDE", 90, 0, 0, 140, 360, 6.8),
        ("3/4 VIEW", 34, -14, 0, 210, 360, 6.6),
        ("BACK", 180, 0, 0, 200, 360, 6.8),
    ]
    x = 22
    for label, yaw, pitch, roll, vw, vh, sc in views:
        v = render_item_view(model, mat_tex, frames[0], yaw, pitch, roll, vw, vh, sc)
        canvas.paste(v, (x, 60))
        d.rectangle((x, 60, x + vw - 1, 60 + vh - 1), outline=(72, 92, 134))
        d.text((x + 8, 66), label, fill=(238, 220, 152), font=fx)
        x += vw + 16

    # GUI Slot preview (diagonal like dark_knight_sword!)
    gx, gy = x + 10, 60
    d.rectangle((gx, gy, gx + 340, gy + 172), fill=(26, 30, 44), outline=(88, 108, 154))
    d.text((gx + 10, gy + 8), "GUI / Inventory Slot Preview", fill=(214, 232, 255), font=fs)
    slot_big = render_item_view(model, mat_tex, frames[3], -18, 10, -42, 128, 128, 2.75, bg=(56, 60, 74))
    canvas.paste(slot_big, (gx + 24, gy + 34))
    d.rectangle((gx + 24, gy + 34, gx + 151, gy + 161), outline=(146, 156, 178), width=2)
    slot_sm = slot_big.resize((32, 32), Image.NEAREST)
    canvas.paste(slot_sm, (gx + 190, gy + 78))
    d.rectangle((gx + 190, gy + 78, gx + 221, gy + 109), outline=(146, 156, 178))
    d.text((gx + 186, gy + 118), "Inventory scale", fill=(182, 198, 224), font=fx)

    # 12-frame blade animation preview (f0 / f3 / f6 / f9)
    ax, ay = gx, gy + 188
    d.rectangle((ax, ay, ax + 340, ay + 172), fill=(26, 30, 44), outline=(88, 108, 154))
    d.text((ax + 10, ay + 8), "Cosmic Blade Starlight (12-frame loop)", fill=(214, 232, 255), font=fs)
    for idx, fi in enumerate((0, 3, 6, 9)):
        tile = frames[fi].resize((68, 112), Image.NEAREST)
        tx = ax + 16 + idx * 78
        canvas.paste(tile, (tx, ay + 36))
        d.rectangle((tx, ay + 36, tx + 67, ay + 147), outline=(104, 134, 186))
        d.text((tx + 12, ay + 152), f"f{fi}", fill=(188, 212, 246), font=fx)

    # Summary spec bar at bottom
    d.rectangle((22, 444, W - 22, H - 22), fill=(24, 28, 42), outline=(68, 86, 128))
    lines = [
        "■ Drop Source : solarion:gitogremitok  —  5% random_chance (data/solarion/loot_tables/entities/gitogremitok.json)",
        "■ Combat Spec : 属性：空間 (Space)  |  攻撃力：11 (ATK 11.0, SPD -2.4, 耐久なし / Unbreakable)  |  左クリック通常攻撃",
        "■ Space Scaling: Encounters.factor(SPACE) × AffinityScaling.power(SPACE) × Passives.power()  +  星屑ヒット粒子",
        "■ Model Match : Gitogremitok の大剣と同一意匠（鋼鉄の翼鍔＋淡青宝珠＋紺色リカッソ＋中央フラー＋12フレーム星座点滅刃）",
        "■ Display     : 一人称/三人称で刃を前方へ向け、視界を塞がないよう dark_knight_sword 基準でスケール・角度調整済み",
    ]
    for i, line in enumerate(lines):
        d.text((38, 462 + i * 28), line, fill=(224, 234, 248), font=fs)

    canvas.save(PREV_BUILD / "nebula_sword_preview.png")
    canvas.save(PREV_ART / "nebula_sword_preview.png")


def main() -> None:
    mat = make_material_atlas()
    frames = make_blade_stars_sheet(12)
    model = build_model_json()
    make_preview(model, mat, frames)
    print("DONE! Nebula Sword assets & preview saved.")


if __name__ == "__main__":
    main()
