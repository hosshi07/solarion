#!/usr/bin/env python3
"""Generate Galaxia (ギャラクシア) 3D cosmic sword model, faceted deep-navy crystal
atlas, 16-frame seamless swirling nebula blade texture + .mcmeta, and multi-angle
preview image.

Design strictly follows user specification:
  - NO solid metal blade: sword blade silhouette is formed purely by undulating,
    twisting ribbons of swirling deep-navy / blue / cyan / emerald nebula.
  - Hilt/grip is sculpted from faceted crystal shards.
  - From the central hilt, sharp deep-navy crystal spires sweep upward cradling
    and covering the lower blade.
  - Every element rotation uses valid vanilla MC angles {-45, -22.5, 0, 22.5, 45}
    and coordinates stay strictly inside [-16, 32].

Outputs:
  - src/main/resources/assets/solarion/textures/item/galaxia_crystal.png
  - src/main/resources/assets/solarion/textures/item/galaxia_nebula.png (+ .mcmeta)
  - src/main/resources/assets/solarion/models/item/galaxia.json
  - build/astral_cavern_previews/galaxia_preview.png
  - artifact astral_cavern_previews/galaxia_preview.png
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

for d in (TEX_ITM, MOD_ITM, PREV_BUILD):
    d.mkdir(parents=True, exist_ok=True)

VALID_ANGLES = {-45, -22.5, 0, 22.5, 45}


def clamp(v: float, lo: float = 0.0, hi: float = 255.0) -> int:
    return int(max(lo, min(hi, round(v))))


def lerp(a: tuple[int, int, int], b: tuple[int, int, int], t: float) -> tuple[int, int, int]:
    t = max(0.0, min(1.0, t))
    return (
        clamp(a[0] + (b[0] - a[0]) * t),
        clamp(a[1] + (b[1] - a[1]) * t),
        clamp(a[2] + (b[2] - a[2]) * t),
    )


def load_font(sz: int) -> ImageFont.ImageFont:
    for fp in ("C:/Windows/Fonts/meiryo.ttc", "C:/Windows/Fonts/YuGothM.ttc", "C:/Windows/Fonts/arial.ttf"):
        if Path(fp).exists():
            try:
                return ImageFont.truetype(fp, sz)
            except OSError:
                pass
    return ImageFont.load_default()


def noise2d(x: float, y: float, seed: int = 0) -> float:
    return (
        math.sin(x * 0.77 + y * 0.41 + seed * 1.9) * 0.44
        + math.cos(x * 0.37 - y * 0.89 + seed * 2.7) * 0.34
        + math.sin((x - y) * 1.13 + seed * 0.8) * 0.22
    ) * 0.5 + 0.5


def make_crystal_atlas() -> Image.Image:
    """64x64 faceted deep-navy / sapphire crystal atlas (4x4 tiles of 16x16, MC UV 0..4 steps).
    Row 0: [0] navy_shard | [1] navy_dark | [2] grip_crystal | [3] core_prism
    Row 1: [0] crystal_tip (bright sapphire-cyan gradient facet)
    """
    im = Image.new("RGBA", (64, 64), (10, 18, 44, 255))
    px = im.load()

    def fill_tile(tx: int, ty: int, mode: str) -> None:
        x0, y0 = tx * 16, ty * 16
        for ly in range(16):
            for lx in range(16):
                u = lx / 15.0
                v = ly / 15.0
                n = noise2d(lx * 0.9, ly * 0.9, tx * 11 + ty * 17 + 5)
                border = lx == 0 or ly == 0 or lx == 15 or ly == 15
                if mode == "navy_shard":
                    # Diagonal faceted deep-navy crystal with luminous cyan-blue ridges
                    facet = abs(u - 0.5) * 1.2 + (1.0 - v) * 0.38
                    diag = 1.0 - abs((u * 0.8 + v * 0.6) - 0.72) * 2.4
                    col = lerp((8, 15, 42), (24, 48, 108), max(0.0, 1.0 - facet * 0.85) + (n - 0.5) * 0.16)
                    if diag > 0.55:
                        col = lerp(col, (76, 138, 224), (diag - 0.55) * 1.35)
                    if v < 0.22:
                        col = lerp(col, (108, 184, 248), (0.22 - v) * 2.2)
                    if lx in (1, 14) or ly == 1:
                        col = lerp(col, (118, 192, 255), 0.48)
                    if border:
                        col = lerp((6, 10, 28), (48, 92, 168), 0.32 if ly < 5 else 0.0)
                elif mode == "navy_dark":
                    # Deeper obsidian-navy base crystal for dramatic contrast
                    t = (1.0 - v) * 0.45 + (1.0 - abs(u - 0.5) * 1.8) * 0.42 + (n - 0.5) * 0.15
                    col = lerp((5, 9, 28), (20, 38, 90), t)
                    if abs(u - 0.5) < 0.12 and v < 0.75:
                        col = lerp(col, (56, 114, 198), 0.55)
                    if lx == 1 and ly < 12:
                        col = lerp(col, (82, 148, 228), 0.45)
                    if border:
                        col = (4, 7, 22)
                elif mode == "grip_crystal":
                    # Translucent faceted indigo-sapphire crystal grip with spiral diamond bevels
                    dia = abs(((lx + ly) % 8) - 3.5) / 3.5
                    dia2 = abs(((lx - ly) % 8) - 3.5) / 3.5
                    ridge = min(dia, dia2)
                    col = lerp((12, 26, 64), (48, 102, 186), (1.0 - ridge) * 0.78 + (n - 0.5) * 0.14)
                    if ridge < 0.18:
                        col = lerp(col, (148, 220, 255), 0.62)
                    if lx in (0, 15):
                        col = (8, 16, 44)
                elif mode == "core_prism":
                    # Glowing sapphire-cyan-emerald prism heart at the hilt center
                    d = math.hypot((u - 0.5) * 2.0, (v - 0.5) * 2.0)
                    ang = math.atan2(v - 0.5, u - 0.5)
                    star = 0.5 + 0.5 * math.cos(ang * 4.0)
                    t = max(0.0, 1.0 - d * 0.92 + star * 0.12)
                    col = lerp((14, 34, 88), (62, 196, 232), t)
                    if d < 0.42:
                        col = lerp(col, (206, 248, 255), (0.42 - d) / 0.42 * 0.85)
                    elif v > 0.65:
                        col = lerp(col, (56, 206, 172), (v - 0.65) * 1.1)
                elif mode == "crystal_tip":
                    # Upper deep-navy crystal shard edge gleaming royal-sapphire -> cyan at very apex
                    t = max(0.0, (1.0 - v) * 0.78 + (1.0 - abs(u - 0.5) * 1.9) * 0.28)
                    col = lerp((8, 16, 48), (48, 128, 226), t)
                    if lx in (6, 7, 8) and v < 0.45:
                        col = lerp(col, (132, 212, 255), 0.52)
                    if border:
                        col = (6, 12, 36)
                else:
                    col = (12, 22, 56)
                px[x0 + lx, y0 + ly] = col + (255,)

    fill_tile(0, 0, "navy_shard")
    fill_tile(1, 0, "navy_dark")
    fill_tile(2, 0, "grip_crystal")
    fill_tile(3, 0, "core_prism")
    fill_tile(0, 1, "crystal_tip")
    im.save(TEX_ITM / "galaxia_crystal.png")
    return im


def make_nebula_sheet(num_frames: int = 16) -> list[Image.Image]:
    """32x32 per frame (32x512 vertical sheet) — seamless undulating swirling nebula
    with rich deep-navy, royal blue, cyan, emerald-green aurora ribbons & crisp stars.
    Kept rich and high-contrast so stacked translucent layers never wash out to white.
    """
    sz = 32
    sheet = Image.new("RGBA", (sz, sz * num_frames), (6, 10, 32, 0))
    rng = random.Random(77319)
    stars = [
        (rng.uniform(2.0, sz - 3.0), rng.uniform(0.0, sz), rng.choice((1.0, 1.0, 2.0)),
         rng.uniform(0.0, math.tau), rng.choice((1, 2, 3)), rng.random())
        for _ in range(42)
    ]

    frames: list[Image.Image] = []
    for fi in range(num_frames):
        t = fi / float(num_frames)
        ph = t * math.tau
        fr = Image.new("RGBA", (sz, sz), (6, 10, 32, 0))
        px = fr.load()
        for y in range(sz):
            vn = y / (sz - 1.0)
            for x in range(sz):
                un = x / (sz - 1.0)
                # Graceful S-curve undulating currents drifting smoothly upward along blade
                swirl_c1 = 0.50 + 0.25 * math.sin(vn * math.tau * 1.0 - ph)
                swirl_c2 = 0.50 - 0.23 * math.cos(vn * math.tau * 1.0 - ph + 0.7)
                d1 = abs(un - swirl_c1)
                d2 = abs(un - swirl_c2)
                band1 = max(0.0, 1.0 - d1 / 0.22)
                band2 = max(0.0, 1.0 - d2 / 0.19)

                tur = (
                    math.sin(x * 0.34 + y * 0.20 - ph) * 0.45
                    + math.cos(y * 0.26 - x * 0.22 + ph) * 0.35
                    + math.sin((x - y) * 0.25 + ph) * 0.20
                ) * 0.5 + 0.5

                # Rich deep cosmic palette (avoid pastel white-out!)
                col = lerp((4, 6, 24), (10, 22, 74), tur * 0.90)
                col = lerp(col, (18, 56, 172), (band1 ** 1.15) * 0.92)
                if band1 > 0.62:
                    col = lerp(col, (42, 146, 232), ((band1 - 0.62) / 0.38) * 0.80)
                if band2 > 0.28:
                    k = (band2 - 0.28) / 0.72
                    col = lerp(col, (16, 138, 134), k * 0.72)
                if band1 > 0.88 and band2 > 0.58:
                    col = lerp(col, (118, 218, 248), 0.68)

                edge_dist = min(un, 1.0 - un) * 2.0
                # Dense vibrant core, soft translucent feathered borders
                core_a = max(band1 * 0.95, band2 * 0.78, 0.52 * (edge_dist ** 0.8))
                alpha = clamp(min(1.0, core_a * min(1.0, 0.28 + 1.05 * edge_dist)) * 255.0)
                if edge_dist < 0.08:
                    alpha = clamp(alpha * 0.40)
                px[x, y] = col + (max(88, alpha),)

        # Crisp drifting cosmic stars
        for sx, sy, spd, sph, twf, kind in stars:
            cy = (sy - t * spd * sz) % sz
            tw = 0.25 + 0.75 * (0.5 + 0.5 * math.sin(ph * twf + sph))
            if tw < 0.35:
                continue
            ix, iy = int(sx) % sz, int(cy) % sz
            if kind > 0.82:
                sc = (224, 244, 255)
            elif kind > 0.46:
                sc = (96, 208, 255)
            elif kind > 0.20:
                sc = (82, 224, 186)
            else:
                sc = (128, 148, 248)
            old = px[ix, iy]
            px[ix, iy] = lerp(old[:3], sc, min(1.0, tw)) + (max(old[3], clamp(tw * 255)),)
            if kind > 0.86 and tw > 0.70:
                for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                    nx, ny = ix + dx, iy + dy
                    if 0 <= nx < sz and 0 <= ny < sz:
                        o2 = px[nx, ny]
                        px[nx, ny] = lerp(o2[:3], sc, (tw - 0.46) * 0.75) + (max(o2[3], clamp(tw * 210)),)

        sheet.paste(fr, (0, fi * sz))
        frames.append(fr)

    sheet.save(TEX_ITM / "galaxia_nebula.png")
    (TEX_ITM / "galaxia_nebula.png.mcmeta").write_text(
        json.dumps({"animation": {"frametime": 2, "interpolate": True}}, indent=2) + "\n",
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
    faces: tuple[str, ...] = ("up", "down", "north", "south", "east", "west"),
) -> dict[str, Any]:
    for v in frm + to:
        assert -16.0 <= v <= 32.0, f"MC coordinate out of range [-16, 32]: {v}"
    if rot is not None:
        assert rot["angle"] in VALID_ANGLES, f"Invalid MC rotation angle: {rot['angle']}"
    el: dict[str, Any] = {
        "from": [round(v, 3) for v in frm],
        "to": [round(v, 3) for v in to],
        "faces": {f: {"uv": uv, "texture": tex} for f in faces},
    }
    if rot is not None:
        el["rotation"] = rot
    if glow is not None:
        el["forge_data"] = {"block_light": glow, "sky_light": glow}
    return el


def build_model_json() -> dict[str, Any]:
    UV_SHARD = [0.15, 0.15, 3.85, 3.85]
    UV_DARK = [4.15, 0.15, 7.85, 3.85]
    UV_GRIP = [8.15, 0.15, 11.85, 3.85]
    UV_PRISM = [12.15, 0.15, 15.85, 3.85]
    UV_TIP = [0.15, 4.15, 3.85, 7.85]

    UV_NEB_A = [0.2, 0.2, 15.8, 15.8]
    UV_NEB_B = [1.2, 0.4, 14.8, 13.0]
    UV_NEB_C = [2.0, 3.6, 14.0, 15.6]
    UV_NEB_D = [0.5, 2.2, 12.6, 14.8]
    UV_NEB_TIP = [3.0, 0.2, 13.0, 9.2]

    els: list[dict[str, Any]] = [
        # ===== 1. COMPACT CRYSTAL POMMEL & GRIP (Y: -13.0 .. -1.4) =====
        make_box([7.4, -13.0, 7.4], [8.6, -11.2, 8.6], "#crystal", UV_TIP, glow=10),
        make_box([6.85, -11.5, 6.95], [9.15, -9.5, 9.05], "#crystal", UV_SHARD,
                 rot={"origin": [8.0, -10.5, 8.0], "axis": "z", "angle": 45}),
        make_box([7.4, -11.0, 6.65], [8.6, -9.9, 9.35], "#crystal", UV_PRISM, glow=13),
        # Compact octagonal faceted crystal grip (shortened so nebula blade dominates!)
        make_box([7.2, -9.6, 7.2], [8.8, -1.8, 8.8], "#crystal", UV_GRIP, glow=9),
        make_box([7.32, -9.3, 7.32], [8.68, -2.0, 8.68], "#crystal", UV_DARK,
                 rot={"origin": [8.0, -5.65, 8.0], "axis": "y", "angle": 45}),
        make_box([6.82, -8.0, 6.82], [9.18, -7.3, 9.18], "#crystal", UV_SHARD),
        make_box([6.86, -4.8, 6.86], [9.14, -4.1, 9.14], "#crystal", UV_SHARD),
        make_box([6.65, -2.3, 6.65], [9.35, -1.4, 9.35], "#crystal", UV_SHARD),

        # ===== 2. SHORT, SLEEK CRYSTAL GUARD CRADLE (Y: -1.6 .. +5.4 max, down from +16.4!) =====
        # Compact dark-navy chalice socket at the nebula root
        make_box([5.7, -1.6, 6.65], [10.3, 1.4, 9.35], "#crystal", UV_DARK),
        # Luminous central sapphire-emerald diamond prism core
        make_box([6.85, -0.8, 5.95], [9.15, 1.6, 10.05], "#crystal", UV_PRISM,
                 rot={"origin": [8.0, 0.4, 8.0], "axis": "z", "angle": 45}, glow=13),

        # Swept outward sharp crystal crossguard wings (sleek pointed thorns joined flush to chalice)
        make_box([2.2, -0.5, 7.15], [4.4, 3.0, 8.85], "#crystal", UV_SHARD,
                 rot={"origin": [4.4, 0.0, 8.0], "axis": "z", "angle": 22.5}, glow=7),
        make_box([11.6, -0.5, 7.15], [13.8, 3.0, 8.85], "#crystal", UV_SHARD,
                 rot={"origin": [11.6, 0.0, 8.0], "axis": "z", "angle": -22.5}, glow=7),
        make_box([2.75, 2.7, 7.35], [3.85, 4.9, 8.65], "#crystal", UV_TIP,
                 rot={"origin": [4.4, 0.0, 8.0], "axis": "z", "angle": 22.5}, glow=9),
        make_box([12.15, 2.7, 7.35], [13.25, 4.9, 8.65], "#crystal", UV_TIP,
                 rot={"origin": [11.6, 0.0, 8.0], "axis": "z", "angle": -22.5}, glow=9),
        make_box([3.05, 4.5, 7.55], [3.55, 5.7, 8.45], "#crystal", UV_TIP,
                 rot={"origin": [4.4, 0.0, 8.0], "axis": "z", "angle": 22.5}, glow=11),
        make_box([12.45, 4.5, 7.55], [12.95, 5.7, 8.45], "#crystal", UV_TIP,
                 rot={"origin": [11.6, 0.0, 8.0], "axis": "z", "angle": -22.5}, glow=11),

        # Short inner crystal fangs cradling only the very root of the nebula (tapered points!)
        make_box([4.5, 0.5, 6.85], [5.8, 3.7, 9.15], "#crystal", UV_SHARD, glow=8),
        make_box([10.2, 0.5, 6.85], [11.5, 3.7, 9.15], "#crystal", UV_SHARD, glow=8),
        make_box([4.75, 3.3, 7.10], [5.55, 5.1, 8.90], "#crystal", UV_TIP,
                 rot={"origin": [5.15, 3.5, 8.0], "axis": "z", "angle": -22.5}, glow=10),
        make_box([10.45, 3.3, 7.10], [11.25, 5.1, 8.90], "#crystal", UV_TIP,
                 rot={"origin": [10.85, 3.5, 8.0], "axis": "z", "angle": 22.5}, glow=10),

        # Short front & back central crystal clasp ribs
        make_box([6.95, 0.4, 6.18], [9.05, 3.0, 7.08], "#crystal", UV_DARK, glow=7),
        make_box([6.95, 0.4, 8.92], [9.05, 3.0, 9.82], "#crystal", UV_DARK, glow=7),
        make_box([7.4, 2.7, 6.38], [8.6, 3.85, 6.98], "#crystal", UV_TIP, glow=10),
        make_box([7.4, 2.7, 9.02], [8.6, 3.85, 9.62], "#crystal", UV_TIP, glow=10),

        # ===== 3. EXTENDED, DYNAMIC, UNDULATING NEBULA BLADE (Y: +1.0 .. +31.95!) =====
        # S-curve undulating core segments so the blade visibly flows & dances
        make_box([5.55, 1.0, 7.36], [10.25, 7.8, 8.64], "#nebula", UV_NEB_A, glow=13),
        make_box([5.10, 7.0, 7.40], [10.30, 14.0, 8.60], "#nebula", UV_NEB_B, glow=13),
        make_box([5.65, 13.2, 7.42], [10.95, 20.2, 8.58], "#nebula", UV_NEB_D, glow=13),
        make_box([5.25, 19.4, 7.46], [10.35, 25.0, 8.54], "#nebula", UV_NEB_A, glow=14),

        # 6 Staggered sweeping outer aurora-nebula edge ribbons (hugging core for cohesive fluid flame!)
        make_box([4.75, 3.0, 7.64], [6.65, 10.6, 8.36], "#nebula", UV_NEB_C,
                 rot={"origin": [5.9, 6.8, 8.0], "axis": "z", "angle": 22.5}, glow=13),
        make_box([9.40, 5.4, 7.64], [11.30, 13.0, 8.36], "#nebula", UV_NEB_D,
                 rot={"origin": [10.1, 9.2, 8.0], "axis": "z", "angle": -22.5}, glow=13),
        make_box([4.55, 11.2, 7.66], [6.50, 19.2, 8.34], "#nebula", UV_NEB_D,
                 rot={"origin": [5.6, 15.2, 8.0], "axis": "z", "angle": -22.5}, glow=13),
        make_box([9.50, 13.4, 7.66], [11.45, 21.4, 8.34], "#nebula", UV_NEB_C,
                 rot={"origin": [10.4, 17.4, 8.0], "axis": "z", "angle": 22.5}, glow=13),
        make_box([5.05, 19.2, 7.70], [6.75, 25.6, 8.30], "#nebula", UV_NEB_C,
                 rot={"origin": [6.0, 22.4, 8.0], "axis": "z", "angle": -22.5}, glow=14),
        make_box([9.25, 21.0, 7.70], [10.95, 27.6, 8.30], "#nebula", UV_NEB_TIP,
                 rot={"origin": [10.0, 24.3, 8.0], "axis": "z", "angle": 22.5}, glow=14),

        # Front/back 3D billowing nebula veil layers & twisted central cosmic spine
        make_box([6.75, 2.0, 7.05], [9.25, 28.2, 8.95], "#nebula", UV_NEB_A,
                 rot={"origin": [8.0, 15.1, 8.0], "axis": "y", "angle": 45}, glow=12),
        make_box([6.30, 5.2, 6.72], [8.85, 17.0, 7.52], "#nebula", UV_NEB_B,
                 rot={"origin": [7.6, 11.1, 7.12], "axis": "z", "angle": 22.5}, glow=13),
        make_box([7.15, 11.0, 8.48], [9.70, 23.0, 9.28], "#nebula", UV_NEB_D,
                 rot={"origin": [8.4, 17.0, 8.88], "axis": "z", "angle": -22.5}, glow=13),

        # Graceful tapering upper nebula blade + delicate upper wisps
        make_box([5.95, 22.5, 7.52], [10.05, 26.8, 8.48], "#nebula", UV_NEB_TIP, glow=14),
        make_box([6.65, 26.2, 7.62], [9.35, 29.2, 8.38], "#nebula", UV_NEB_TIP, glow=14),
        make_box([5.90, 25.0, 7.72], [7.25, 28.6, 8.28], "#nebula", UV_NEB_C,
                 rot={"origin": [6.8, 26.5, 8.0], "axis": "z", "angle": -22.5}, glow=14),
        make_box([8.75, 25.8, 7.72], [10.10, 29.0, 8.28], "#nebula", UV_NEB_D,
                 rot={"origin": [9.2, 27.2, 8.0], "axis": "z", "angle": 22.5}, glow=14),
        make_box([7.25, 28.6, 7.70], [8.75, 31.0, 8.30], "#nebula", UV_NEB_TIP, glow=14),
        # Razor-sharp luminous apex star-tip
        make_box([7.65, 30.4, 7.78], [8.35, 31.95, 8.22], "#nebula", UV_NEB_TIP, glow=15),
    ]

    model = {
        "parent": "minecraft:block/block",
        "textures": {
            "crystal": "solarion:item/galaxia_crystal",
            "nebula": "solarion:item/galaxia_nebula",
            "particle": "#nebula",
        },
        "display": {
            "gui": {"rotation": [10, -18, -42], "translation": [-0.5, -0.5, 0], "scale": [0.35, 0.35, 0.35]},
            "ground": {"rotation": [0, 0, 12], "translation": [0, 6.8, 0], "scale": [0.40, 0.40, 0.40]},
            "fixed": {"rotation": [0, 180, 0], "translation": [0, -1.2, 0], "scale": [0.42, 0.42, 0.42]},
            "firstperson_righthand": {"rotation": [-4, -96, 4], "translation": [2.0, 3.0, -4.2], "scale": [0.56, 0.56, 0.56]},
            "firstperson_lefthand": {"rotation": [-4, -96, 4], "translation": [2.0, 3.0, -4.2], "scale": [0.56, 0.56, 0.56]},
            "thirdperson_righthand": {"rotation": [0, -90, 0], "translation": [0, 9.8, 1.0], "scale": [0.88, 0.88, 0.88]},
            "thirdperson_lefthand": {"rotation": [0, 90, 0], "translation": [0, 9.8, 1.0], "scale": [0.88, 0.88, 0.88]},
        },
        "elements": els,
    }
    (MOD_ITM / "galaxia.json").write_text(json.dumps(model, indent=2) + "\n", encoding="utf-8")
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
    model: dict[str, Any], cry_tex: Image.Image, neb_tex: Image.Image,
    yaw: float, pitch: float, roll: float = 0.0, w: int = 220, h: int = 360, scale: float = 6.5,
    bg: tuple[int, int, int] = (14, 16, 28),
) -> Image.Image:
    im = Image.new("RGBA", (w, h), bg + (255,))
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
            if fname not in el["faces"]:
                continue
            fd = el["faces"][fname]
            pts = [wc[i] for i in idxs]
            e1 = (pts[1][0] - pts[0][0], pts[1][1] - pts[0][1], pts[1][2] - pts[0][2])
            e2 = (pts[3][0] - pts[0][0], pts[3][1] - pts[0][1], pts[3][2] - pts[0][2])
            nx = e1[1] * e2[2] - e1[2] * e2[1]
            ny = e1[2] * e2[0] - e1[0] * e2[2]
            nz = e1[0] * e2[1] - e1[1] * e2[0]
            nl = math.sqrt(nx * nx + ny * ny + nz * nz) or 1.0
            nx, ny, nz = nx / nl, ny / nl, nz / nl
            if nz > 0.14:
                continue
            is_neb = fd["texture"] == "#nebula"
            src = neb_tex if is_neb else cry_tex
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
            shade = (0.92 + 0.18 * dot) if is_neb else ((0.78 + 0.34 * dot) if is_glow else (0.58 + 0.56 * dot))
            z_avg = sum(p[2] for p in pts) / 4.0
            proj = [(w * 0.5 + p[0] * scale, h * 0.5 - p[1] * scale) for p in pts]
            quads.append((z_avg, proj, crop, shade, is_neb))

    quads.sort(key=lambda t: -t[0])
    for _, proj, crop, shade, is_neb in quads:
        layer = Image.new("RGBA", (w, h), (0, 0, 0, 0))
        ld = ImageDraw.Draw(layer)
        cw, ch = crop.size
        cpx = crop.load()
        if cw >= 6 and ch >= 6:
            steps_x, steps_y = min(8 if is_neb else 4, cw), min(12 if is_neb else 6, ch)
            for sy in range(steps_y):
                fv0, fv1 = sy / steps_y, (sy + 1) / steps_y
                py = min(ch - 1, int((sy + 0.5) / steps_y * ch))
                for sx in range(steps_x):
                    fu0, fu1 = sx / steps_x, (sx + 1) / steps_x
                    px_i = min(cw - 1, int((sx + 0.5) / steps_x * cw))
                    r, g, b, a = cpx[px_i, py]
                    def bl(uu: float, vv: float) -> tuple[float, float]:
                        tx = proj[0][0] * (1 - uu) + proj[1][0] * uu
                        ty = proj[0][1] * (1 - uu) + proj[1][1] * uu
                        bx = proj[3][0] * (1 - uu) + proj[2][0] * uu
                        by = proj[3][1] * (1 - uu) + proj[2][1] * uu
                        return (tx * (1 - vv) + bx * vv, ty * (1 - vv) + by * vv)
                    fa = clamp(a * (0.94 if is_neb else 1.0))
                    ld.polygon([bl(fu0, fv0), bl(fu1, fv0), bl(fu1, fv1), bl(fu0, fv1)],
                               fill=(clamp(r * shade), clamp(g * shade), clamp(b * shade), fa))
        if not is_neb:
            ld.line(proj + [proj[0]], fill=(10, 18, 42, 130), width=1)
        im = Image.alpha_composite(im, layer)
    return im


def make_preview(model: dict[str, Any], cry_tex: Image.Image, frames: list[Image.Image]) -> None:
    W, H = 1240, 620
    canvas = Image.new("RGBA", (W, H), (12, 15, 26, 255))
    d = ImageDraw.Draw(canvas)
    ft, fs, fx = load_font(20), load_font(14), load_font(12)
    d.text((22, 14), "Galaxia (ギャラクシア) — Supreme Cosmic Nebula Blade (Space / ATK 12 / Zero Terrain Break)",
           fill=(164, 224, 255), font=ft)

    views = [
        ("FRONT (Broad)", 0, 0, 0, 210, 360, 6.7),
        ("SIDE / EDGE", 90, 0, 0, 140, 360, 6.7),
        ("3/4 VIEW", 32, -12, 0, 210, 360, 6.5),
        ("BACK", 180, 0, 0, 200, 360, 6.7),
    ]
    x = 22
    for label, yaw, pitch, roll, vw, vh, sc in views:
        v = render_item_view(model, cry_tex, frames[2], yaw, pitch, roll, vw, vh, sc)
        canvas.paste(v, (x, 60))
        d.rectangle((x, 60, x + vw - 1, 60 + vh - 1), outline=(62, 102, 168))
        d.text((x + 8, 66), label, fill=(214, 238, 255), font=fx)
        x += vw + 16

    gx, gy = x + 10, 60
    d.rectangle((gx, gy, gx + 360, gy + 172), fill=(22, 26, 42), outline=(74, 112, 174))
    d.text((gx + 10, gy + 8), "GUI / Inventory Slot Preview", fill=(214, 238, 255), font=fs)
    slot_big = render_item_view(model, cry_tex, frames[4], -18, 10, -42, 128, 128, 2.7, bg=(46, 52, 68))
    canvas.paste(slot_big, (gx + 24, gy + 34))
    d.rectangle((gx + 24, gy + 34, gx + 151, gy + 161), outline=(126, 152, 194), width=2)
    slot_sm = slot_big.resize((32, 32), Image.NEAREST)
    canvas.paste(slot_sm, (gx + 190, gy + 78))
    d.rectangle((gx + 190, gy + 78, gx + 221, gy + 109), outline=(126, 152, 194))
    d.text((gx + 186, gy + 118), "Inventory scale", fill=(182, 206, 236), font=fx)

    ax, ay = gx, gy + 188
    d.rectangle((ax, ay, ax + 360, ay + 172), fill=(22, 26, 42), outline=(74, 112, 174))
    d.text((ax + 10, ay + 8), "Swirling Nebula Blade (16-frame loop)", fill=(214, 238, 255), font=fs)
    for idx, fi in enumerate((0, 4, 8, 12)):
        tile = frames[fi].resize((72, 112), Image.NEAREST)
        tx = ax + 18 + idx * 84
        bg_tile = Image.new("RGBA", (72, 112), (10, 14, 26, 255))
        bg_tile.alpha_composite(tile)
        canvas.paste(bg_tile, (tx, ay + 36))
        d.rectangle((tx, ay + 36, tx + 71, ay + 147), outline=(92, 142, 204))
        d.text((tx + 12, ay + 152), f"f{fi}", fill=(182, 224, 250), font=fx)

    d.rectangle((22, 444, W - 22, H - 22), fill=(20, 24, 38), outline=(64, 96, 152))
    lines = [
        "■ Recipe : Shaped [B][S][B]  (B = solarion:pseudo_black_hole ×2,  S = solarion:nebula_sword ×1)",
        "■ Combat : 空間属性 (Space) | 攻撃力 12 (耐久なし / Rarity.EPIC) | 地形破壊なし",
        "■ Hilt   : 結晶の柄・鍔を Y <= 5.4 に短縮（旧版 Y=16.4 から大幅短縮し刀身比率を改善）",
        "■ Blade  : 星雲刀身を Y = 1.0..31.95 まで伸長し、S字のうねり＋6本の外縁リボン＋立体ベールで動きを強調",
        "■ Right  : ダークネビュラ — 暗星と煙を吸収 → 星雲テクスチャ＋6螺旋腕＋48星のハイパーノヴァ（色調を剣と統一）",
    ]
    for i, line in enumerate(lines):
        d.text((38, 462 + i * 28), line, fill=(224, 236, 250), font=fs)

    canvas.save(PREV_BUILD / "galaxia_preview.png")


def make_nebula_vfx_preview(frames: list[Image.Image]) -> None:
    """Visual concept sheet of the upgraded Dark Nebula right-click Hypernova explosion."""
    W, H = 1040, 440
    canvas = Image.new("RGBA", (W, H), (8, 11, 22, 255))
    d = ImageDraw.Draw(canvas)
    ft, fs, fx = load_font(18), load_font(13), load_font(11)
    d.text((20, 12), "Dark Nebula Hypernova — Galaxia Palette Swirling Nebula Explosion Preview",
           fill=(164, 228, 255), font=ft)

    neb_tex = frames[2].convert("RGBA")
    star_cols = [
        (224, 244, 255),  # white-cyan starlight
        (96, 208, 255),   # sapphire-cyan
        (82, 224, 186),   # emerald-teal aurora
        (128, 148, 248),  # cosmic indigo
        (42, 146, 232),   # royal sapphire
    ]

    # Left: Spiral cosmic nebula burst (top-down / 3/4 composite)
    cx, cy = 270, 235
    d.rectangle((20, 48, 520, 420), fill=(6, 9, 20, 255), outline=(62, 102, 168))
    d.text((32, 56), "Explosion Composite (6 Spiral Nebula Arms + 48 Stars)", fill=(214, 238, 255), font=fs)

    # Dark void backdrop cloud + deep navy texture shell
    for rad, col, alpha in (
        (145, (10, 18, 52), 185),
        (120, (16, 36, 108), 145),
        (88, (22, 92, 138), 115),
    ):
        ov = Image.new("RGBA", (W, H), (0, 0, 0, 0))
        od = ImageDraw.Draw(ov)
        od.ellipse((cx - rad, cy - rad, cx + rad, cy + rad), fill=col + (alpha,))
        canvas = Image.alpha_composite(canvas, ov)

    # 6 Swirling nebula ribbon arms in Galaxia colors
    d = ImageDraw.Draw(canvas)
    for arm in range(6):
        ov = Image.new("RGBA", (W, H), (0, 0, 0, 0))
        od = ImageDraw.Draw(ov)
        base_a = arm * (math.tau / 6.0)
        is_em = (arm % 2 == 1)
        for step in range(28):
            u = step / 27.0
            r = 14 + u * 145
            a = base_a + u * 2.55
            px = cx + math.cos(a) * r
            py = cy + math.sin(a) * r * 0.86
            sz = 10 + (1.0 - abs(u - 0.55) * 1.4) * 20
            if u < 0.25:
                col = lerp((200, 246, 255), (82, 224, 186) if is_em else (64, 168, 248), u / 0.25)
            elif u < 0.7:
                col = lerp((56, 206, 172) if is_em else (28, 92, 212), (14, 34, 96), (u - 0.25) / 0.45)
            else:
                col = lerp((14, 34, 96), (6, 10, 32), (u - 0.7) / 0.3)
            alpha = clamp((1.0 - u * 0.72) * 115)
            od.ellipse((px - sz, py - sz * 0.75, px + sz, py + sz * 0.75), fill=col + (alpha,))
        canvas = Image.alpha_composite(canvas, ov)

    # Counter-tilted crisp shockwave rings
    ov = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    od = ImageDraw.Draw(ov)
    od.ellipse((cx - 158, cy - 110, cx + 158, cy + 110), outline=(42, 102, 224, 190), width=3)
    od.ellipse((cx - 126, cy - 82, cx + 126, cy + 82), outline=(82, 224, 186, 195), width=2)
    od.ellipse((cx - 98, cy - 128, cx + 98, cy + 128), outline=(96, 208, 255, 175), width=2)
    # Compact bright star flash core
    od.ellipse((cx - 26, cy - 26, cx + 26, cy + 26), fill=(118, 228, 255, 170))
    od.ellipse((cx - 13, cy - 13, cx + 13, cy + 13), fill=(236, 252, 255, 240))
    # 48 twinkling 4-point diamond stars
    rng = random.Random(2026)
    for i in range(48):
        u = (i + 0.5) / 48.0
        a = u * math.tau * 3.0 + rng.uniform(-0.3, 0.3)
        r = 24 + math.sqrt(u) * 145
        sx = cx + math.cos(a) * r
        sy = cy + math.sin(a) * r * 0.86
        slen = rng.choice((4, 6, 8, 10))
        col = star_cols[i % len(star_cols)]
        od.polygon([(sx, sy - slen), (sx + 2, sy), (sx, sy + slen), (sx - 2, sy)], fill=col + (245,))
        od.polygon([(sx - slen, sy), (sx, sy - 2), (sx + slen, sy), (sx, sy + 2)], fill=col + (245,))
        od.ellipse((sx - 1.5, sy - 1.5, sx + 1.5, sy + 1.5), fill=(255, 255, 255, 255))
    canvas = Image.alpha_composite(canvas, ov)

    # Right: Layer Breakdown & Palette Matching Galaxia Sword
    d = ImageDraw.Draw(canvas)
    rx, ry = 540, 48
    d.rectangle((rx, ry, W - 20, 420), fill=(18, 22, 36, 255), outline=(62, 102, 168))
    d.text((rx + 16, ry + 12), "Explosion Architecture (DarkNebulaRenderer)", fill=(164, 228, 255), font=fs)
    rows = [
        ("PHASE_ABSORB", "維持（暗星・煙・紺粒子の螺旋吸収）", (96, 128, 224)),
        ("Layer 1 (Tex)", "galaxia_nebula.png 雲ドーム + 6本の3D螺旋腕（通常ブレンド）", (18, 56, 172)),
        ("Layer 2 (Add)", "逆傾斜の星雲ベール円盤×2（エメラルド緑 / サファイア水色）", (56, 206, 172)),
        ("Layer 3 (Ring)", "衝撃波リング×3 + 短時間の小型スター閃光（青塗り潰し廃止）", (96, 208, 255)),
        ("Layer 4 (Star)", "4点星スパークル48個（白水色・水色・緑・藍・青）", (224, 244, 255)),
        ("Particles", "6螺旋腕バースト + 18tick残響星雲ドリフト（NOVA_DURATION=36）", (128, 148, 248)),
    ]
    for idx, (tag, desc, sw) in enumerate(rows):
        yy = ry + 48 + idx * 40
        d.rectangle((rx + 16, yy + 2, rx + 30, yy + 16), fill=sw + (255,), outline=(210, 232, 255))
        d.text((rx + 40, yy), tag, fill=(235, 244, 255), font=fs)
        d.text((rx + 40, yy + 16), desc, fill=(182, 204, 234), font=fx)

    # Embedded sword nebula swatch
    sw_img = neb_tex.resize((44, 44), Image.NEAREST)
    canvas.paste(sw_img, (rx + 16, ry + 306), sw_img)
    d.rectangle((rx + 16, ry + 306, rx + 59, ry + 349), outline=(120, 178, 242))
    d.text((rx + 72, ry + 312), "使用テクスチャ: galaxia_nebula.png (32×512 / 16f)", fill=(214, 236, 255), font=fx)
    d.text((rx + 72, ry + 330), "各フレームを V=[fi/16, (fi+1)/16] で切り出して回転描画", fill=(176, 200, 230), font=fx)

    canvas.save(PREV_BUILD / "galaxia_nebula_vfx_preview.png")


def main() -> None:
    cry = make_crystal_atlas()
    frames = make_nebula_sheet(16)
    model = build_model_json()
    make_preview(model, cry, frames)
    make_nebula_vfx_preview(frames)
    print(f"DONE! Galaxia 3D model ({len(model['elements'])} elements), previews saved to {PREV_BUILD}")


if __name__ == "__main__":
    main()
