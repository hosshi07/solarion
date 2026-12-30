"""Generate high-craft evolved Furnace-Core models, bespoke pixel-art textures,
animated core strips, 2D animated chestplate icon, upgraded 3D worn chestplate
geo + texture overlays, and side-by-side studio comparison previews:

  1) 炉心熔岩の刃 (volcano_magma_blade_core)
     - models/item/volcano_magma_blade_core.json
     - textures/item/volcano_magma_blade_core.png        (64x64 pixel atlas)
     - textures/item/volcano_magma_blade_core_anim.png   (32x256, 8f, interpolate=false)
     - textures/item/volcano_magma_blade_core_anim.png.mcmeta
  2) 炉心熾火の大槌 (volcano_greathammer_core)
     - models/item/volcano_greathammer_core.json
     - textures/item/volcano_greathammer_core.png        (64x64 pixel atlas)
     - textures/item/volcano_greathammer_core_anim.png   (32x256, 8f, interpolate=false)
     - textures/item/volcano_greathammer_core_anim.png.mcmeta
  3) 炉心火山の胸甲 (volcano_chestplate_core + 3D worn coreOnly armor)
     - models/item/volcano_chestplate_core.json          (2D minecraft:item/generated)
     - textures/item/volcano_chestplate_core.png         (32x256, 8f, interpolate=false)
     - textures/item/volcano_chestplate_core.png.mcmeta
     - models/armor/volcano_armor_3d.geo.json            (base boxes preserved; coreOnly replaced)
     - textures/models/armor/volcano_armor_3d.png        (y=0..64 preserved; y=68..250 painted)
     - textures/models/armor/volcano_armor_3d_glow.png   (y=0..64 preserved; y=68..250 painted)
  4) Studio previews:
     - build/volcano_core_previews/evolved_weapons_preview.png
     - build/volcano_core_previews/evolved_chestplate_preview.png

Run: python tools/volcano_core_evolved_art.py
"""
from __future__ import annotations

import json
import math
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFont

SCRIPT_DIR = Path(__file__).resolve().parent
if str(SCRIPT_DIR) not in sys.path:
    sys.path.insert(0, str(SCRIPT_DIR))

import volcano_core_weapons_art as base_art

ROOT = SCRIPT_DIR.parent
ASSETS = ROOT / "src/main/resources/assets/solarion"
MODELS_ITM = ASSETS / "models/item"
TEX_ITM = ASSETS / "textures/item"
ARMOR_GEO = ASSETS / "models/armor/volcano_armor_3d.geo.json"
ARMOR_TEX = ASSETS / "textures/models/armor/volcano_armor_3d.png"
ARMOR_GLOW = ASSETS / "textures/models/armor/volcano_armor_3d_glow.png"
PREVIEWS = ROOT / "build/volcano_core_previews"
PREVIEWS.mkdir(parents=True, exist_ok=True)


def h2(x: int, y: int, seed: int) -> float:
    return base_art.h2(x, y, seed)


def c8(v: float) -> int:
    return max(0, min(255, int(round(v))))


# ===========================================================================
# 1. Bespoke Evolved 64x64 Pixel-Art Atlases (ZERO vanilla block textures!)
# ===========================================================================
TILE_NAMES = base_art.TILE_NAMES


def tile_uv(name: str) -> list[float]:
    return base_art.tile_uv(name)


def make_evolved_atlas(variant: str) -> Image.Image:
    """Richer, higher-contrast sovereign-furnace palette unmistakably evolved from base."""
    im = Image.new("RGBA", (64, 64), (0, 0, 0, 255))

    # Deeper volcanic obsidian with hot ember undertones
    obsidian = [(12, 8, 18), (22, 14, 28), (38, 24, 44), (62, 42, 66)]
    cracks = [(178, 22, 34), (248, 62, 36), (255, 198, 66), (255, 248, 192)]
    leather = [(24, 12, 20), (42, 18, 28), (68, 28, 36), (98, 42, 46)]
    # Overheated dark-tempered royal steel (brighter razor rim)
    steel = [(32, 30, 48), (58, 56, 80), (102, 102, 132), (162, 168, 200), (228, 236, 252)]
    # Radiant sovereign antique gold (richer warmer saturation than base)
    gold = [(98, 46, 10), (176, 98, 20), (232, 164, 42), (255, 218, 96), (255, 250, 206)]
    crimson = [(104, 10, 28), (192, 18, 42), (252, 54, 44), (255, 178, 62), (255, 252, 218)]

    def paint(name: str, fn):
        cx, cy = TILE_NAMES[name]
        px = im.load()
        ox, oy = cx * 16, cy * 16
        for y in range(16):
            for x in range(16):
                r, g, b = fn(x, y)
                px[ox + x, oy + y] = (c8(r), c8(g), c8(b), 255)

    def basalt_dark(x, y):
        border = x in (0, 15) or y in (0, 15)
        n = h2(x, y, 211)
        if border:
            return obsidian[0]
        if (x + y) % 6 == 0 and n > 0.72:
            return cracks[0]
        if x < 3 or y < 3:
            return obsidian[2] if n > 0.3 else obsidian[1]
        return obsidian[1] if n > 0.25 else obsidian[0]

    def basalt_mid(x, y):
        border = x in (0, 15) or y in (0, 15)
        n = h2(x, y, 223)
        if border:
            return obsidian[0]
        if (x in (1, 2) or y in (1, 2)) and n > 0.2:
            return obsidian[3]
        if x in (13, 14) or y in (13, 14):
            return obsidian[0]
        # Subtle glowing seam running across obsidian plate
        if y == 8 and 3 <= x <= 12 and x % 2 == 0:
            return cracks[1]
        return obsidian[2] if (y // 3 + int(n > 0.65)) % 2 else obsidian[1]

    def basalt_cracked(x, y):
        base = basalt_mid(x, y)
        d1 = abs((x - y) - 1)
        d2 = abs((x + y) - 15)
        if d1 == 0 and 1 <= y <= 14:
            return cracks[3] if y in (7, 8) else (cracks[2] if y % 3 == 0 else cracks[1])
        if d2 == 0 and 2 <= x <= 13:
            return cracks[2] if x % 3 == 0 else cracks[1]
        if d1 == 1 and 2 <= y <= 13 and h2(x, y, 229) > 0.55:
            return cracks[0]
        if d2 == 1 and 3 <= x <= 12 and h2(x, y, 233) > 0.62:
            return cracks[0]
        return base

    def obsidian_leather(x, y):
        band = (x + y * 2) % 6
        if band == 0:
            return leather[0]
        if band == 3 and (x + y) % 4 == 0:
            return gold[2]  # subtle gold thread stitching
        if band in (1, 2):
            return leather[2] if h2(x, y, 241) > 0.45 else leather[1]
        return leather[3] if (x + y) % 5 == 0 else leather[1]

    def steel_lit(x, y):
        n = h2(x, y, 251)
        if x == 0 or y == 0:
            return steel[4]
        if x in (1, 2) or y == 1:
            return steel[3]
        if x == 15 or y == 15:
            return steel[1]
        diag = (x - y) % 7
        if diag == 0:
            return (255, 226, 162) if n > 0.65 else steel[4]
        if diag == 1:
            return steel[3]
        return steel[2] if n > 0.25 else steel[1]

    def steel_mid(x, y):
        n = h2(x, y, 257)
        if x == 0 or y == 0:
            return steel[3]
        if x == 15 or y == 15:
            return steel[0]
        # Subtle crimson reflection along forged edge
        if (x + y) % 8 == 0 and n > 0.52:
            return (126, 56, 72)
        return steel[2] if n > 0.45 else steel[1]

    def steel_dark(x, y):
        n = h2(x, y, 263)
        if x == 0 or y == 0:
            return steel[2]
        if x == 15 or y == 15:
            return obsidian[0]
        return steel[1] if n > 0.5 else steel[0]

    def steel_edge(x, y):
        if variant == "blade":
            if x <= 3 or x >= 12:
                return (255, 242, 188) if y % 3 == 0 else steel[4]
            if x in (4, 11):
                return cracks[2] if y % 4 == 0 else steel[3]
            return steel[2]
        if x in (0, 1, 14, 15) or y in (0, 1, 14, 15):
            return gold[3] if (x + y) % 4 == 0 else steel[4]
        return steel[2] if h2(x, y, 269) > 0.3 else steel[1]

    def gold_mid(x, y):
        n = h2(x, y, 271)
        if x == 0 or y == 0:
            return gold[4]
        if x == 15 or y == 15:
            return gold[0]
        if (x - y) % 5 == 0 and n > 0.4:
            return gold[3]
        return gold[2] if n > 0.25 else gold[1]

    def gold_hi(x, y):
        if x in (0, 15) or y in (0, 15):
            return gold[1]
        if x < 4 or y < 4:
            return gold[4] if (x + y) < 5 else gold[3]
        if x > 12 or y > 12:
            return gold[1]
        return gold[4] if (x + y) % 6 == 0 else (gold[3] if (x + y) % 3 == 0 else gold[2])

    def gold_band(x, y):
        # Sovereign solar filigree band with tiny crimson ember inlays
        if y in (0, 15):
            return gold[0]
        if y in (1, 14):
            return gold[4] if y == 1 else gold[1]
        if y in (7, 8) and x % 4 == 2:
            return cracks[2]
        if y in (7, 8) and x % 4 in (1, 3):
            return gold[4]
        if (x + y) % 4 == 0 and 3 <= y <= 12:
            return gold[0]
        return gold[3] if x % 2 == 0 else gold[2]

    def gold_dark(x, y):
        n = h2(x, y, 277)
        if x == 0 or y == 0:
            return gold[3]
        if x == 15 or y == 15:
            return gold[0]
        return gold[1] if n > 0.35 else gold[0]

    def iron_rivet(x, y):
        if x in (0, 15) or y in (0, 15):
            return obsidian[0]
        if (x in (2, 3, 12, 13)) and (y in (2, 3, 12, 13)):
            return gold[4] if (x in (2, 12) and y in (2, 12)) else gold[2]
        if (x == 7 or x == 8) and (y == 7 or y == 8):
            return cracks[2]
        if x in (1, 14) or y in (1, 14):
            return steel[3] if (x == 1 or y == 1) else steel[0]
        return steel[1] if h2(x, y, 281) > 0.4 else obsidian[1]

    def magma_lip(x, y):
        edge = min(x, y, 15 - x, 15 - y)
        if edge == 0:
            return obsidian[1]
        if edge == 1:
            return cracks[0]
        if edge == 2:
            return cracks[1]
        if edge == 3:
            return cracks[2]
        return cracks[3] if (x + y) % 3 == 0 else cracks[2]

    def ruby_gem(x, y):
        d = abs(x - 7.5) + abs(y - 7.5)
        if d > 8.5:
            return gold[2]
        if d <= 2.0:
            return crimson[4]
        if d <= 4.2:
            return crimson[3] if (x + y < 15) else crimson[2]
        if d <= 6.6:
            return crimson[2] if (x < 9 and y < 9) else crimson[1]
        return crimson[0]

    def ember_tip(x, y):
        d = abs(x - 7.5)
        if y < 4:
            return crimson[4] if d < 3.0 else crimson[3]
        if y < 9:
            return crimson[3] if d < 4.0 else crimson[2]
        if y < 13:
            return crimson[2] if d < 5.0 else crimson[1]
        return steel[4] if d < 2.2 else crimson[0]

    for name, fn in (
        ("basalt_dark", basalt_dark),
        ("basalt_mid", basalt_mid),
        ("basalt_cracked", basalt_cracked),
        ("obsidian_leather", obsidian_leather),
        ("steel_lit", steel_lit),
        ("steel_mid", steel_mid),
        ("steel_dark", steel_dark),
        ("steel_edge", steel_edge),
        ("gold_mid", gold_mid),
        ("gold_hi", gold_hi),
        ("gold_band", gold_band),
        ("gold_dark", gold_dark),
        ("iron_rivet", iron_rivet),
        ("magma_lip", magma_lip),
        ("ruby_gem", ruby_gem),
        ("ember_tip", ember_tip),
    ):
        paint(name, fn)
    return im


def make_evolved_anim_strip(variant: str) -> Image.Image:
    """Overdriven 8-frame 32x256 crimson-gold-white double-heartbeat plasma core."""
    beats = [0.28, 0.56, 1.00, 0.62, 0.90, 0.44, 0.24, 0.16]
    pal = [
        (78, 8, 22),      # 0 deep clotted crimson
        (158, 16, 32),    # 1 vivid arterial red
        (232, 36, 40),    # 2 furnace scarlet
        (255, 108, 40),   # 3 solar orange-red
        (255, 204, 68),   # 4 incandescent gold
        (255, 252, 220),  # 5 white-gold plasma heart
    ]
    strip = Image.new("RGBA", (32, 256), (0, 0, 0, 255))
    for f, b in enumerate(beats):
        frame = Image.new("RGBA", (32, 32), (0, 0, 0, 255))
        px = frame.load()
        for y in range(32):
            for x in range(32):
                nx = (x - 15.5) / 15.5
                ny = (y - 15.5) / 15.5
                oct_d = max(abs(nx), abs(ny), (abs(nx) + abs(ny)) * 0.72)
                dia_d = abs(nx) + abs(ny)
                d = 0.48 * oct_d + 0.52 * dia_d
                cell = math.sin(x * 0.68 + f * 0.95) * math.cos(y * 0.62 - f * 0.7)
                spark = (h2(x // 2, y // 2, 307 + f) - 0.5) * 0.22
                heat = (1.18 - d) * (0.72 + 0.54 * b) + 0.14 * cell + spark
                if variant == "hammer":
                    if y % 5 in (2, 3) or x % 8 in (3, 4):
                        heat += 0.16 * b
                else:
                    if abs(x - 15.5) <= 2.6:
                        heat += 0.26 * (0.55 + 0.45 * b)
                if heat >= 1.00:
                    c = pal[5]
                elif heat >= 0.80:
                    c = pal[4]
                elif heat >= 0.58:
                    c = pal[3]
                elif heat >= 0.38:
                    c = pal[2]
                elif heat >= 0.20:
                    c = pal[1]
                else:
                    c = pal[0]
                px[x, y] = (c[0], c[1], c[2], 255)
        if b >= 0.78:
            for sx, sy in ((15, 15), (16, 15), (15, 16), (16, 16), (15, 13), (15, 18), (13, 15), (18, 15)):
                px[sx, sy] = (255, 255, 236, 255)
        strip.paste(frame, (0, f * 32))
    return strip


# ===========================================================================
# 2. 炉心熔岩の刃 (volcano_magma_blade_core) — Sovereign Evolved Greatsword
# ===========================================================================
box = base_art.box
mirror_x = base_art.mirror_x
mirror_z = base_art.mirror_z


def build_magma_blade_core_model() -> dict:
    els: list[dict] = []

    # --- Evolved Pommel: Twin gold claws cradling a pulsing core gem ---
    els.append(box("pommel_tip", 7.2, -10.4, 7.2, 8.8, -8.7, 8.8, "#fx", "", emissive=True))
    els.append(box("pommel_core", 6.5, -8.8, 6.6, 9.5, -5.8, 9.4, "#mat", "basalt_cracked"))
    els.append(box("pommel_crown", 6.1, -6.2, 6.3, 9.9, -5.1, 9.7, "#mat", "gold_band"))
    for side in (-1, 1):
        cx = 8.0 + side * 1.65
        els.append(box(f"pommel_claw_{side}", cx - 0.38, -9.2, 7.45, cx + 0.38, -5.8, 8.55,
                       "#mat", "gold_hi", rot=([cx, -6.0, 8.0], "z", -22.5 * side)))
        els.append(box(f"pommel_fin_{side}", cx - 0.25, -7.8, 6.95, cx + 0.25, -6.4, 9.05,
                       "#fx", "", rot=([cx, -6.5, 8.0], "z", -45 * side), emissive=True))

    # --- Reinforced Sovereign Grip ---
    els.append(box("grip_main", 6.95, -5.1, 7.05, 9.05, 2.0, 8.95, "#mat", "obsidian_leather"))
    els.append(box("grip_vein_f", 7.65, -4.6, 6.94, 8.35, 1.8, 7.20, "#fx", "", emissive=True))
    els.append(box("grip_vein_b", 7.65, -4.6, 8.80, 8.35, 1.8, 9.06, "#fx", "", emissive=True))
    for gy in (-3.8, -1.7, 0.3):
        els.append(box(f"grip_band_{gy}", 6.65, gy, 6.75, 9.35, gy + 0.65, 9.25, "#mat", "gold_band"))
    els.append(box("grip_neck", 6.3, 1.5, 6.45, 9.7, 2.7, 9.55, "#mat", "steel_dark"))

    # --- Awakened Crucible Crossguard (larger octagonal furnace-heart housing!) ---
    els.append(box("guard_top", 4.6, 5.75, 5.9, 11.4, 7.15, 10.1, "#mat", "basalt_cracked"))
    els.append(box("guard_bot", 4.6, 2.05, 6.0, 11.4, 3.35, 10.0, "#mat", "basalt_dark"))
    els.append(box("guard_l", 4.1, 2.55, 5.95, 6.05, 6.65, 10.05, "#mat", "basalt_mid"))
    els.append(box("guard_r", 9.95, 2.55, 5.95, 11.9, 6.65, 10.05, "#mat", "basalt_mid"))
    # Beveled gold octagonal collar hugging the awakened core
    els.append(box("guard_gold_frame_f", 5.5, 2.9, 5.75, 10.5, 6.3, 6.45, "#mat", "gold_band"))
    els.append(box("guard_gold_frame_b", 5.5, 2.9, 9.55, 10.5, 6.3, 10.25, "#mat", "gold_band"))
    # Large pulsing Furnace Heart Core protruding slightly for sovereign relic presence
    els.append(box("guard_core", 6.1, 3.2, 5.65, 9.9, 6.0, 10.35, "#fx", "", emissive=True))
    els.append(box("guard_core_diamond", 6.85, 3.55, 5.38, 9.15, 5.65, 10.62, "#fx", "",
                   rot=([8.0, 4.6, 8.0], "z", 45), emissive=True))
    # 4 Sharp gold corner claws gripping core front AND back
    for sx in (-1, 1):
        for sy in (-1, 1):
            px = 8.0 + sx * 1.9
            py = 4.6 + sy * 1.35
            cl_f = box(f"guard_claw_{sx}_{sy}", px - 0.36, py - 0.48, 5.35, px + 0.36, py + 0.48, 6.28,
                       "#mat", "gold_hi", rot=([px, py, 5.8], "z", 22.5 * sx * sy))
            els.append(cl_f)
            els.append(mirror_z(cl_f))

    # --- Multi-Tiered Swept Volcanic-Gold Pinion Wings (unmistakable evolved silhouette!) ---
    w1 = box("wing_base", 11.4, 3.3, 6.45, 14.8, 5.9, 9.55, "#mat", "basalt_cracked",
             rot=([11.5, 4.6, 8.0], "z", 22.5))
    w2 = box("wing_gold_mid", 13.4, 4.2, 6.8, 16.4, 6.2, 9.2, "#mat", "gold_hi",
             rot=([13.5, 5.0, 8.0], "z", 45))
    w3 = box("wing_blade_hi", 14.8, 5.8, 7.1, 17.6, 8.2, 8.9, "#mat", "steel_lit",
             rot=([14.9, 6.2, 8.0], "z", 22.5))
    w4 = box("wing_feather_glow", 15.8, 6.8, 7.45, 17.8, 9.4, 8.55, "#fx", "",
             rot=([15.9, 7.2, 8.0], "z", 22.5), emissive=True)
    w5 = box("wing_lower_spur", 13.2, 2.2, 7.25, 15.8, 4.0, 8.75, "#mat", "gold_mid",
             rot=([13.4, 3.4, 8.0], "z", -22.5))
    w6 = box("wing_lower_tip", 15.0, 1.4, 7.55, 16.6, 2.9, 8.45, "#fx", "",
             rot=([15.2, 2.4, 8.0], "z", -22.5), emissive=True)
    for w in (w1, w2, w3, w4, w5, w6):
        els.append(w)
        els.append(mirror_x(w))

    # --- Ricasso Royal Collar & Twin Floating Ember Crystal Spurs ---
    els.append(box("ricasso_core", 5.2, 6.8, 6.65, 10.8, 9.8, 9.35, "#mat", "basalt_cracked"))
    els.append(box("ricasso_band", 4.85, 7.8, 6.45, 11.15, 8.85, 9.55, "#mat", "gold_band"))
    spur = box("ricasso_spur", 11.2, 7.4, 7.35, 13.2, 11.4, 8.65, "#mat", "gold_hi",
               rot=([11.3, 8.0, 8.0], "z", 22.5))
    spur_core = box("ricasso_spur_glow", 11.6, 9.2, 7.55, 12.8, 12.8, 8.45, "#fx", "",
                    rot=([11.3, 8.0, 8.0], "z", 22.5), emissive=True)
    # Floating detached ember shard flanking upper blade
    flt = box("float_shard", 13.0, 14.5, 7.55, 14.1, 18.2, 8.45, "#fx", "",
              rot=([13.5, 16.3, 8.0], "z", 22.5), emissive=True)
    flt_cap = box("float_shard_cap", 12.8, 13.8, 7.35, 14.3, 15.2, 8.65, "#mat", "gold_hi",
                  rot=([13.5, 16.3, 8.0], "z", 22.5))
    for f in (spur, spur_core, flt, flt_cap):
        els.append(f)
        els.append(mirror_x(f))

    # --- Evolved Twin-Channel Diamond-Ridge Greatsword Blade (Y: 9.2..26.0) ---
    els.append(box("blade_ridge_f", 7.3, 9.2, 6.72, 8.7, 25.8, 7.38, "#mat", "steel_lit"))
    els.append(box("blade_ridge_b", 7.3, 9.2, 8.62, 8.7, 25.8, 9.28, "#mat", "steel_mid"))
    # Central blazing molten river running down the heart of the blade
    els.append(box("blade_fuller", 7.42, 9.0, 7.08, 8.58, 25.0, 8.92, "#fx", "", emissive=True))
    # Twin parallel crimson-ember energy veins inside the bevels
    vein = box("blade_vein", 9.15, 9.8, 7.32, 9.75, 22.8, 8.68, "#fx", "", emissive=True)
    els.append(vein)
    els.append(mirror_x(vein))

    # Broad lower sculpted bevels & razor incandescent edges
    els.append(box("blade_bevel_l_lo", 5.55, 9.2, 7.26, 7.45, 17.0, 8.74, "#mat",
                   {"default": "steel_lit", "west": "steel_edge", "east": "steel_mid"}))
    els.append(box("blade_bevel_r_lo", 8.55, 9.2, 7.26, 10.45, 17.0, 8.74, "#mat",
                   {"default": "steel_dark", "east": "steel_edge", "west": "steel_mid"}))
    els.append(box("blade_edge_l_lo", 4.5, 9.4, 7.70, 5.7, 17.0, 8.30, "#mat", "steel_edge", shade=False))
    els.append(box("blade_edge_r_lo", 10.3, 9.4, 7.70, 11.5, 17.0, 8.30, "#mat", "steel_edge", shade=False))

    # Swept serrated flame-fins along blade edges
    for idx, ny in enumerate((11.0, 14.0, 19.2, 22.0)):
        out_x = 10.7 if idx < 2 else 10.1
        fin = box(f"blade_fin_{ny}", out_x, ny, 7.62, out_x + 1.85, ny + 1.75, 8.38,
                  "#mat", "basalt_cracked" if idx % 2 == 0 else "gold_hi",
                  rot=([out_x + 0.1, ny + 0.85, 8.0], "z", 22.5))
        els.append(fin)
        els.append(mirror_x(fin))

    # Sculpted mid-blade sovereign gold crown clamp
    els.append(box("mid_crown", 5.7, 16.5, 6.68, 10.3, 17.8, 9.32, "#mat", "gold_band"))
    els.append(box("mid_crown_gem", 7.1, 16.3, 6.50, 8.9, 18.0, 9.50, "#fx", "",
                   rot=([8.0, 17.15, 8.0], "z", 45), emissive=True))

    # Upper sleek half (Y: 17.6..24.2)
    els.append(box("blade_bevel_l_hi", 5.95, 17.6, 7.36, 7.45, 24.2, 8.64, "#mat",
                   {"default": "steel_lit", "west": "steel_edge"}))
    els.append(box("blade_bevel_r_hi", 8.55, 17.6, 7.36, 10.05, 24.2, 8.64, "#mat",
                   {"default": "steel_dark", "east": "steel_edge"}))
    els.append(box("blade_edge_l_hi", 5.05, 17.6, 7.72, 6.1, 24.0, 8.28, "#mat", "steel_edge", shade=False))
    els.append(box("blade_edge_r_hi", 9.9, 17.6, 7.72, 10.95, 24.0, 8.28, "#mat", "steel_edge", shade=False))

    # --- Multi-Tiered Incandescent Lance-Tip (Y: 23.4..31.9) ---
    els.append(box("tip_collar", 5.8, 23.4, 7.28, 10.2, 24.9, 8.72, "#mat", "gold_mid"))
    els.append(box("tip_l", 5.85, 24.0, 7.50, 7.95, 28.4, 8.50, "#mat", "steel_lit",
                   rot=([7.6, 24.2, 8.0], "z", -22.5)))
    els.append(box("tip_r", 8.05, 24.0, 7.50, 10.15, 28.4, 8.50, "#mat", "steel_dark",
                   rot=([8.4, 24.2, 8.0], "z", 22.5)))
    els.append(box("tip_hot_core", 7.05, 25.0, 7.42, 8.95, 29.0, 8.58, "#mat", "ember_tip", emissive=True))
    els.append(box("tip_needle", 7.5, 28.2, 7.68, 8.5, 31.9, 8.32, "#fx", "", emissive=True))

    return {
        "parent": "minecraft:block/block",
        "textures": {
            "mat": "solarion:item/volcano_magma_blade_core",
            "fx": "solarion:item/volcano_magma_blade_core_anim",
            "particle": "#mat",
        },
        "display": {
            "gui": {"rotation": [8, -14, -44], "translation": [-1.0, -1.6, 0], "scale": [0.34, 0.34, 0.34]},
            "ground": {"rotation": [0, 0, 12], "translation": [0, 7.5, 0], "scale": [0.40, 0.40, 0.40]},
            "fixed": {"rotation": [0, 180, 0], "translation": [0, -2.0, 0], "scale": [0.42, 0.42, 0.42]},
            "firstperson_righthand": {"rotation": [-4, -98, 3], "translation": [2.0, 3.4, -4.4], "scale": [0.56, 0.56, 0.56]},
            "firstperson_lefthand": {"rotation": [-4, -98, 3], "translation": [2.0, 3.4, -4.4], "scale": [0.56, 0.56, 0.56]},
            "thirdperson_righthand": {"rotation": [6, -90, 8], "translation": [0, 5.2, 1.0], "scale": [0.68, 0.68, 0.68]},
            "thirdperson_lefthand": {"rotation": [6, 90, -8], "translation": [0, 5.2, 1.0], "scale": [0.68, 0.68, 0.68]},
        },
        "elements": els,
    }


# ===========================================================================
# 3. 炉心熾火の大槌 (volcano_greathammer_core) — Sovereign Furnace Warhammer
# ===========================================================================
def build_greathammer_core_model() -> dict:
    els: list[dict] = []

    # --- Evolved Pommel & Glowing Conduit Haft ---
    els.append(box("pommel_gem", 7.15, -10.8, 7.15, 8.85, -8.8, 8.85, "#fx", "", emissive=True))
    els.append(box("pommel_cap", 6.3, -9.0, 6.3, 9.7, -6.0, 9.7, "#mat", "basalt_cracked"))
    els.append(box("pommel_band", 5.95, -6.6, 5.95, 10.05, -5.3, 10.05, "#mat", "gold_band"))
    for s in (-1, 1):
        els.append(box(f"pommel_prong_{s}", 8.0 + s * 1.4 - 0.35, -9.4, 7.45, 8.0 + s * 1.4 + 0.35, -6.2, 8.55,
                       "#mat", "gold_hi", rot=([8.0 + s * 1.4, -6.3, 8.0], "z", -22.5 * s)))

    els.append(box("haft_core", 6.9, -5.3, 6.9, 9.1, 16.0, 9.1, "#mat", "steel_dark"))
    els.append(box("haft_grip_lo", 6.65, -3.5, 6.65, 9.35, 3.8, 9.35, "#mat", "obsidian_leather"))
    # Glowing molten conduit running up all 4 sides of the upper haft into the furnace chamber
    els.append(box("haft_conduit_x", 6.72, 4.2, 7.55, 9.28, 15.8, 8.45, "#fx", "", emissive=True))
    els.append(box("haft_conduit_z", 7.55, 4.2, 6.72, 8.45, 15.8, 9.28, "#fx", "", emissive=True))
    for gy in (-2.5, 0.2, 2.9, 6.8, 10.2, 13.4):
        els.append(box(f"haft_ring_{gy}", 6.42, gy, 6.42, 9.58, gy + 0.78, 9.58, "#mat", "gold_band"))
    els.append(box("haft_sleeve", 5.8, 12.6, 5.8, 10.2, 16.4, 10.2, "#mat", "basalt_cracked"))
    els.append(box("haft_collar_top", 5.2, 15.3, 5.2, 10.8, 16.9, 10.8, "#mat", "gold_hi"))

    # --- Overdriven Open Furnace Reactor Chamber (X: 3.1..12.9, Y: 16.8..25.8, Z: 3.1..12.9) ---
    els.append(box("chamber_bot", 3.1, 16.6, 3.1, 12.9, 18.5, 12.9, "#mat", "basalt_dark"))
    els.append(box("chamber_top", 3.1, 24.0, 3.1, 12.9, 25.9, 12.9, "#mat", "basalt_cracked"))
    for sx in (0, 1):
        for sz in (0, 1):
            px0 = 3.1 if sx == 0 else 10.9
            pz0 = 3.1 if sz == 0 else 10.9
            els.append(box(f"post_{sx}_{sz}", px0, 18.4, pz0, px0 + 2.0, 24.1, pz0 + 2.0, "#mat", "basalt_mid"))
    # Larger overdriven pulsing Furnace Heart Core!
    els.append(box("furnace_core", 4.15, 18.55, 4.35, 11.85, 23.95, 11.65, "#fx", "", emissive=True))
    els.append(box("furnace_core_inner", 3.65, 19.6, 5.9, 12.35, 22.9, 10.1, "#fx", "", emissive=True))
    # Floating angled golden ember-vent plates & 8 corner dragon claws on BOTH sides
    for sx in (-1, 1):
        lx = 2.85 if sx == -1 else 12.55
        els.append(box(f"lip_b_{sx}", lx, 18.2, 5.0, lx + 0.62, 18.85, 11.0, "#mat", "magma_lip"))
        els.append(box(f"lip_t_{sx}", lx, 23.65, 5.0, lx + 0.62, 24.3, 11.0, "#mat", "magma_lip"))
        # Floating outward-flared gold vent wing protecting side reactor core
        vx0 = 0.9 if sx == -1 else 14.1
        els.append(box(f"vent_wing_top_{sx}", vx0, 23.0, 5.0, vx0 + 1.0, 25.4, 11.0, "#mat", "gold_hi",
                       rot=([vx0 + 0.5, 24.2, 8.0], "z", -22.5 * sx)))
        els.append(box(f"vent_wing_bot_{sx}", vx0, 17.1, 5.0, vx0 + 1.0, 19.5, 11.0, "#mat", "gold_hi",
                       rot=([vx0 + 0.5, 18.3, 8.0], "z", 22.5 * sx)))
        els.append(box(f"vent_glow_bar_{sx}", vx0 + (0.2 if sx == -1 else 0.35), 20.6, 5.4,
                       vx0 + (0.65 if sx == -1 else 0.8), 21.9, 10.6, "#fx", "", emissive=True))
        for sy in (-1, 1):
            for sz in (-1, 1):
                py = 21.25 + sy * 2.25
                pz = 8.0 + sz * 2.45
                els.append(box(f"claw_{sx}_{sy}_{sz}",
                               lx - 0.55 if sx == -1 else lx + 0.25,
                               py - 0.72, pz - 0.62,
                               lx + 0.32 if sx == -1 else lx + 1.12,
                               py + 0.72, pz + 0.62,
                               "#mat", "gold_hi", rot=([lx, py, pz], "x", 22.5 * sy * sz)))

    # Engraved royal-gold arch bands
    els.append(box("band_f", 2.6, 16.3, 4.3, 13.4, 26.2, 5.4, "#mat", "gold_band"))
    els.append(box("band_b", 2.6, 16.3, 10.6, 13.4, 26.2, 11.7, "#mat", "gold_band"))

    # --- Colossal Crowned Anvil Ram (front -Z: z: -0.6..4.0) ---
    els.append(box("face_collar", 2.2, 15.9, 1.9, 13.8, 26.6, 3.8, "#mat", "iron_rivet"))
    els.append(box("face_ram", 1.4, 16.6, -0.35, 14.6, 25.9, 2.25, "#mat",
                   {"default": "steel_mid", "north": "steel_lit", "west": "steel_edge", "east": "steel_edge"}))
    # 8-point blazing furnace cross + diagonal star grille on striking face!
    els.append(box("face_slit_h", 1.9, 20.55, -0.58, 14.1, 21.95, 0.3, "#fx", "", emissive=True))
    els.append(box("face_slit_v", 7.3, 17.2, -0.58, 8.7, 25.3, 0.3, "#fx", "", emissive=True))
    els.append(box("face_star_diag", 5.8, 19.05, -0.68, 10.2, 23.45, 0.25, "#fx", "",
                   rot=([8.0, 21.25, -0.2], "z", 45), emissive=True))
    # Chamfered gold corner rams + twin forward-swept horn blades framing striking face
    for sx in (-1, 1):
        for sy in (-1, 1):
            px = 8.0 + sx * 5.95
            py = 21.25 + sy * 4.5
            els.append(box(f"face_corner_{sx}_{sy}", px - 1.0, py - 1.0, -0.15,
                           px + 1.0, py + 1.0, 2.55, "#mat", "gold_hi"))
        hx = 8.0 + sx * 6.8
        els.append(box(f"horn_blade_{sx}", hx - 0.6, 24.4, -1.2, hx + 0.6, 28.4, 1.8, "#mat", "gold_hi",
                       rot=([hx, 25.0, 1.0], "x", -22.5)))
        els.append(box(f"horn_glow_{sx}", hx - 0.35, 27.6, -1.6, hx + 0.35, 29.3, 0.4, "#fx", "",
                       rot=([hx, 25.0, 1.0], "x", -22.5), emissive=True))

    # --- Rear War-Spike & Twin-Tier Blast Exhaust Chimneys (+Z: z: 12.0..19.2) ---
    els.append(box("back_plate", 3.1, 16.9, 12.0, 12.9, 25.6, 13.6, "#mat", "iron_rivet"))
    els.append(box("back_base", 4.6, 18.2, 13.2, 11.4, 24.3, 15.3, "#mat", "basalt_cracked"))
    els.append(box("back_spike_mid", 5.9, 19.3, 14.9, 10.1, 23.2, 17.2, "#mat", "steel_dark"))
    els.append(box("back_spike_gold", 6.4, 19.8, 16.2, 9.6, 22.7, 17.5, "#mat", "gold_band"))
    els.append(box("back_spike_tip", 7.0, 20.4, 17.1, 9.0, 22.1, 19.4, "#fx", "", emissive=True))
    # 4 Angled twin-tier exhaust stacks venting blazing crimson fire!
    for sx in (-1, 1):
        ex = 8.0 + sx * 3.1
        els.append(box(f"exhaust_hi_{sx}", ex - 0.95, 23.4, 12.3, ex + 0.95, 28.0, 14.3, "#mat", "basalt_dark",
                       rot=([ex, 23.6, 13.3], "x", 22.5)))
        els.append(box(f"exhaust_hi_band_{sx}", ex - 1.08, 26.2, 12.18, ex + 1.08, 27.1, 14.42, "#mat", "gold_hi",
                       rot=([ex, 23.6, 13.3], "x", 22.5)))
        els.append(box(f"exhaust_hi_glow_{sx}", ex - 0.6, 27.2, 13.1, ex + 0.6, 28.8, 14.6, "#fx", "",
                       rot=([ex, 23.6, 13.3], "x", 22.5), emissive=True))
        # Lower side exhaust pods
        els.append(box(f"exhaust_lo_{sx}", ex - 0.8, 15.8, 12.4, ex + 0.8, 19.2, 14.2, "#mat", "basalt_mid",
                       rot=([ex, 18.8, 13.3], "x", -22.5)))
        els.append(box(f"exhaust_lo_glow_{sx}", ex - 0.5, 14.8, 12.8, ex + 0.5, 16.3, 14.0, "#fx", "",
                       rot=([ex, 18.8, 13.3], "x", -22.5), emissive=True))

    # --- Sovereign Crucible Diadem Crown (top +Y: y: 25.6..31.4) ---
    els.append(box("crown_base", 4.4, 25.6, 4.6, 11.6, 27.2, 11.4, "#mat", "gold_band"))
    els.append(box("crown_ember", 5.8, 26.8, 6.0, 10.2, 28.0, 10.0, "#fx", "", emissive=True))
    els.append(box("crown_prism", 6.9, 28.0, 6.9, 9.1, 31.3, 9.1, "#fx", "",
                   rot=([8.0, 29.6, 8.0], "y", 45), emissive=True))
    for sx in (-1, 1):
        cx = 8.0 + sx * 2.5
        els.append(box(f"crown_prong_{sx}", cx - 0.55, 26.8, 7.2, cx + 0.55, 29.8, 8.8, "#mat", "gold_hi",
                       rot=([cx, 27.0, 8.0], "z", -22.5 * sx)))

    return {
        "parent": "minecraft:block/block",
        "textures": {
            "mat": "solarion:item/volcano_greathammer_core",
            "fx": "solarion:item/volcano_greathammer_core_anim",
            "particle": "#mat",
        },
        "display": {
            "gui": {"rotation": [10, -24, -40], "translation": [-0.8, -2.0, 0], "scale": [0.32, 0.32, 0.32]},
            "ground": {"rotation": [0, 0, 12], "translation": [0, 7.2, 0], "scale": [0.38, 0.38, 0.38]},
            "fixed": {"rotation": [0, 180, 0], "translation": [0, -2.0, 0], "scale": [0.40, 0.40, 0.40]},
            "firstperson_righthand": {"rotation": [-6, -8, 4], "translation": [2.0, 2.8, -4.4], "scale": [0.54, 0.54, 0.54]},
            "firstperson_lefthand": {"rotation": [-6, -8, 4], "translation": [2.0, 2.8, -4.4], "scale": [0.54, 0.54, 0.54]},
            "thirdperson_righthand": {"rotation": [0, 0, 0], "translation": [0, 7.2, 1.0], "scale": [0.76, 0.76, 0.76]},
            "thirdperson_lefthand": {"rotation": [0, 0, 0], "translation": [0, 7.2, 1.0], "scale": [0.76, 0.76, 0.76]},
        },
        "elements": els,
    }


# ===========================================================================
# 4. 炉心火山の胸甲 — 2D Animated Inventory Icon (32x256, 8 frames)
# ===========================================================================
def build_chestplate_core_2d() -> Image.Image:
    beats = [0.22, 0.48, 1.00, 0.56, 0.86, 0.38, 0.20, 0.14]
    obs_dk = (20, 13, 26, 255)
    obs_md = (40, 28, 48, 255)
    obs_hi = (70, 52, 80, 255)
    obs_rm = (98, 76, 108, 255)
    gold_dk = (112, 54, 14, 255)
    gold_md = (196, 118, 26, 255)
    gold_hi = (248, 198, 72, 255)
    gold_sp = (255, 246, 186, 255)
    core_pal = [
        (108, 12, 28, 255),
        (188, 22, 38, 255),
        (248, 66, 40, 255),
        (255, 168, 56, 255),
        (255, 250, 206, 255),
    ]

    strip = Image.new("RGBA", (32, 256), (0, 0, 0, 0))
    for f, b in enumerate(beats):
        im = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
        d = ImageDraw.Draw(im)
        # Main obsidian cuirass torso silhouette
        d.polygon([(9, 7), (22, 7), (24, 12), (23, 26), (18, 28), (13, 28), (8, 26), (7, 12)], fill=obs_md)
        # Top-left sculpted bevel & shadow right flank
        d.line([(9, 8), (9, 25)], fill=obs_hi, width=1)
        d.line([(10, 8), (10, 24)], fill=obs_rm, width=1)
        d.line([(22, 8), (22, 25)], fill=obs_dk, width=1)
        d.line([(21, 9), (21, 25)], fill=obs_dk, width=1)

        # Swept winged horned royal-gold pauldrons (distinct from base!)
        # Left pauldron
        d.polygon([(1, 9), (5, 4), (10, 6), (10, 14), (4, 15), (2, 13)], fill=obs_md)
        d.polygon([(1, 9), (5, 4), (9, 6), (7, 8), (3, 11)], fill=gold_hi)
        d.line([(2, 10), (9, 7)], fill=gold_sp, width=1)
        d.line([(3, 13), (8, 12)], fill=core_pal[3 if b > 0.7 else 2], width=1)
        d.line([(2, 12), (8, 14)], fill=gold_md, width=1)
        # Right pauldron
        d.polygon([(30, 9), (26, 4), (21, 6), (21, 14), (27, 15), (29, 13)], fill=obs_md)
        d.polygon([(30, 9), (26, 4), (22, 6), (24, 8), (28, 11)], fill=gold_hi)
        d.line([(29, 10), (22, 7)], fill=gold_md, width=1)
        d.line([(28, 13), (23, 12)], fill=core_pal[2 if b > 0.7 else 1], width=1)
        d.line([(29, 12), (23, 14)], fill=gold_dk, width=1)

        # Royal-gold gorget collar & V-neck notch
        d.polygon([(10, 6), (13, 9), (18, 9), (21, 6), (21, 8), (18, 11), (13, 11), (10, 8)], fill=gold_hi)
        d.line([(10, 6), (13, 9)], fill=gold_sp, width=1)
        d.line([(18, 9), (21, 6)], fill=gold_md, width=1)

        # Waist belt + molten seam + angled front tasset plates
        d.rectangle([8, 22, 23, 24], fill=gold_md)
        d.line([(8, 22), (23, 22)], fill=gold_hi, width=1)
        d.rectangle([14, 21, 17, 25], fill=gold_hi)
        d.line([(11, 25), (14, 27)], fill=core_pal[2 if b > 0.6 else 1], width=1)
        d.line([(20, 25), (17, 27)], fill=core_pal[2 if b > 0.6 else 1], width=1)
        d.rectangle([10, 26, 13, 27], fill=gold_dk)
        d.rectangle([18, 26, 21, 27], fill=gold_dk)

        # Recessed pulsing Furnace Heart Core in chest center!
        px = im.load()
        for y in range(11, 21):
            for x in range(11, 21):
                dd = abs(x - 15.5) + abs(y - 16.0)
                if dd <= 4.7:
                    if dd <= 1.4 and b >= 0.45:
                        px[x, y] = core_pal[4]
                    elif dd <= 2.3:
                        px[x, y] = core_pal[3 if b >= 0.4 else 2]
                    elif dd <= 3.5:
                        px[x, y] = core_pal[2 if b >= 0.55 else 1]
                    else:
                        px[x, y] = core_pal[0]
        # 4 Gold corner claw clasps gripping the furnace heart core
        for cx, cy in ((12, 13), (18, 13), (12, 18), (18, 18)):
            px[cx, cy] = gold_sp if cx == 12 and cy == 13 else gold_hi
            px[cx + (1 if cx == 12 else -1), cy] = gold_md
        # Thin gold rib-grate bars across heart edges
        for gy in (14, 15, 16, 17):
            px[12, gy] = gold_md
            px[19, gy] = gold_dk
        # Subtle sparkle on peak heartbeat
        if b >= 0.8:
            px[15, 15] = (255, 255, 240, 255)
            px[5, 3] = (255, 242, 174, 255)
            px[26, 3] = (255, 224, 128, 255)

        im = base_art.outline_px(im, bias=(22, 10, 24))
        strip.paste(im, (0, f * 32))
    return strip


# ===========================================================================
# 5. High-Craft 3D Worn Core Chestplate (geo + non-overlapping UV atlas)
# ===========================================================================
def build_evolved_chestplate_3d() -> tuple[dict, Image.Image, Image.Image]:
    """Keep ALL base armor boxes & texture rows y=0..64 verbatim; replace coreOnly
    boxes on body / right_arm / left_arm with sculpted, angled, multi-layered
    sovereign furnace-core armor painted in y=68..250 of the 256x256 textures.
    """
    geo = json.loads(ARMOR_GEO.read_text(encoding="utf-8"))
    base_tex = Image.open(ARMOR_TEX).convert("RGBA")
    base_glow = Image.open(ARMOR_GLOW).convert("RGBA")
    assert base_tex.size == (256, 256) and base_glow.size == (256, 256)

    # Clear ONLY the unused lower canvas y=66..255 so base armor y=0..64 is 100% preserved!
    tex = base_tex.copy()
    glow = base_glow.copy()
    td = ImageDraw.Draw(tex)
    gd = ImageDraw.Draw(glow)
    td.rectangle([0, 66, 255, 255], fill=(0, 0, 0, 0))
    gd.rectangle([0, 66, 255, 255], fill=(0, 0, 0, 0))

    # Shelf packer inside y=68..252
    cur_x = 2
    cur_y = 68
    row_h = 0

    def alloc_uv(sx: float, sy: float, sz: float) -> tuple[int, int, int, int, int]:
        nonlocal cur_x, cur_y, row_h
        wi = max(1, int(math.ceil(sx)))
        hi = max(1, int(math.ceil(sy)))
        di = max(1, int(math.ceil(sz)))
        uw = 2 * di + 2 * wi
        uh = di + hi
        if cur_x + uw + 2 > 254:
            cur_x = 2
            cur_y += row_h + 2
            row_h = 0
        assert cur_y + uh + 2 <= 255, f"Armor UV atlas overflow at ({cur_x}, {cur_y}) for {sx}x{sy}x{sz}"
        u, v = cur_x, cur_y
        cur_x += uw + 2
        row_h = max(row_h, uh)
        return u, v, wi, hi, di

    def paint_box_uv(u: int, v: int, w: int, h: int, d: int, tone: str):
        tpx = tex.load()
        gpx = glow.load()
        uw = 2 * d + 2 * w
        uh = d + h
        for dy in range(uh):
            for dx in range(uw):
                # Skip empty top corners of Minecraft box UV net
                if dy < d and (dx < d or dx >= d + 2 * w):
                    continue
                x = u + dx
                y = v + dy
                n = h2(x, y, 401)
                edge = dx in (0, uw - 1) or dy in (0, uh - 1) or (dy == d and d <= dx < d + 2 * w)
                if tone == "obsidian":
                    if edge:
                        tpx[x, y] = (14, 10, 20, 255)
                    elif n > 0.78 and (x + y) % 5 == 0:
                        tpx[x, y] = (54, 38, 66, 255)
                    elif (x + y) % 4 == 0:
                        tpx[x, y] = (34, 24, 46, 255)
                    else:
                        tpx[x, y] = (24, 17, 34, 255)
                elif tone == "obsidian_vein":
                    # Sculpted dark obsidian with subtle thin ember hairline cracks (never gaudy red stripes!)
                    if edge:
                        tpx[x, y] = (14, 10, 20, 255)
                    elif (dx + dy * 2) % 13 == 0 and (dx + dy) % 2 == 0 and n > 0.55:
                        tpx[x, y] = (232, 68, 36, 255)
                        gpx[x, y] = (224, 178, 128, 255)
                    elif n > 0.80 and (x + y) % 5 == 0:
                        tpx[x, y] = (54, 38, 68, 255)
                    else:
                        tpx[x, y] = (34, 24, 46, 255) if n > 0.45 else (22, 15, 32, 255)
                elif tone == "gold":
                    if edge:
                        tpx[x, y] = (118, 56, 14, 255)
                    elif (dx == 1 or dy == d + 1) and n > 0.2:
                        tpx[x, y] = (255, 244, 178, 255)
                    elif (x - y) % 4 == 0 and n > 0.45:
                        tpx[x, y] = (248, 206, 82, 255)
                    else:
                        tpx[x, y] = (212, 146, 34, 255) if n > 0.35 else (172, 106, 22, 255)
                elif tone == "iron":
                    if edge:
                        tpx[x, y] = (28, 28, 42, 255)
                    elif (dx % 4 == 1 and dy % 4 == 1):
                        tpx[x, y] = (232, 186, 68, 255)  # brass rivet
                    else:
                        tpx[x, y] = (72, 74, 98, 255) if n > 0.45 else (52, 54, 74, 255)
                elif tone == "core_glow":
                    # Painted bright white-gold in glow layer so VolcanoArmor core tint (1, .28, .06) burns vivid scarlet-orange!
                    cx = d + w * 0.5
                    cy = d + h * 0.5
                    rad = max(1.0, min(w, h) * 0.5)
                    dist = abs(dx - cx) + abs(dy - cy)
                    if dist <= rad * 0.65:
                        tpx[x, y] = (255, 252, 220, 255)
                        gpx[x, y] = (255, 255, 255, 255)
                    elif dist <= rad * 1.15:
                        tpx[x, y] = (255, 198, 68, 255)
                        gpx[x, y] = (255, 232, 178, 255)
                    else:
                        tpx[x, y] = (232, 54, 38, 255)
                        gpx[x, y] = (232, 178, 128, 255)
                elif tone == "magma_slit":
                    if edge:
                        tpx[x, y] = (182, 34, 32, 255)
                        gpx[x, y] = (206, 152, 108, 255)
                    else:
                        tpx[x, y] = (255, 228, 118, 255)
                        gpx[x, y] = (255, 248, 212, 255)

    def cbox(origin, size, tone: str, rot=None) -> dict:
        u, v, wi, hi, di = alloc_uv(*size)
        paint_box_uv(u, v, wi, hi, di, tone)
        b = {"origin": [round(x, 3) for x in origin], "size": [round(x, 3) for x in size],
             "uv": [u, v], "tone": tone, "coreOnly": True}
        if rot is not None:
            b["rotation"] = rot
        return b

    # Sculpted evolved coreOnly plates (Y=0 shoulders, Y=12 waist, -Z front, +Z back)
    body_core = [
        # --- Armored Sovereign Gorget Collar ---
        cbox([-4.8, -0.9, -3.1], [9.6, 1.3, 1.0], "gold"),
        cbox([-4.9, -0.8, 2.2], [9.8, 1.3, 1.0], "gold"),
        cbox([-5.0, -1.2, -2.5], [1.2, 1.6, 5.2], "obsidian_vein"),
        cbox([3.8, -1.2, -2.5], [1.2, 1.6, 5.2], "obsidian_vein"),

        # --- Sculpted Upper Pectoral Plates (angled V-silhouette) ---
        cbox([-4.5, 0.2, -3.45], [3.5, 2.4, 1.1], "obsidian_vein", rot=[[-2.8, 1.4, -2.9], "z", 12]),
        cbox([1.0, 0.2, -3.45], [3.5, 2.4, 1.1], "obsidian_vein", rot=[[2.8, 1.4, -2.9], "z", -12]),
        cbox([-4.6, 0.0, -3.65], [3.4, 0.65, 0.75], "gold", rot=[[-2.9, 0.3, -3.2], "z", 12]),
        cbox([1.2, 0.0, -3.65], [3.4, 0.65, 0.75], "gold", rot=[[2.9, 0.3, -3.2], "z", -12]),

        # --- Awakened Crucible Chest Core Housing (-Z sternum) ---
        cbox([-2.8, 1.7, -3.55], [5.6, 4.8, 1.15], "obsidian"),
        cbox([-2.6, 1.5, -3.85], [5.2, 0.6, 0.85], "gold"),
        cbox([-2.6, 6.1, -3.85], [5.2, 0.6, 0.85], "gold"),
        cbox([-3.0, 2.0, -3.85], [0.7, 4.2, 0.85], "gold"),
        cbox([2.3, 2.0, -3.85], [0.7, 4.2, 0.85], "gold"),
        # Pulsing Furnace Heart Core!
        cbox([-1.95, 2.25, -4.1], [3.9, 3.7, 0.85], "core_glow"),
        # 4 Angled Gold Corner Claws gripping the heart core
        cbox([-2.25, 1.85, -4.35], [1.1, 1.1, 0.6], "gold", rot=[[-1.7, 2.4, -4.0], "z", -28]),
        cbox([1.15, 1.85, -4.35], [1.1, 1.1, 0.6], "gold", rot=[[1.7, 2.4, -4.0], "z", 28]),
        cbox([-2.25, 5.25, -4.35], [1.1, 1.1, 0.6], "gold", rot=[[-1.7, 5.8, -4.0], "z", 28]),
        cbox([1.15, 5.25, -4.35], [1.1, 1.1, 0.6], "gold", rot=[[1.7, 5.8, -4.0], "z", -28]),
        # Thin twin outer crucible rib bars (leaving glowing core diamond completely clear!)
        cbox([-1.35, 2.2, -4.32], [0.35, 3.8, 0.35], "gold"),
        cbox([1.0, 2.2, -4.32], [0.35, 3.8, 0.35], "gold"),

        # --- Lower Abdominal Plates, Molten Waist Seam & Front Tasset ---
        cbox([-3.6, 6.8, -3.15], [7.2, 2.6, 0.8], "iron"),
        cbox([-4.7, 9.3, -3.1], [9.4, 1.4, 6.2], "gold"),
        cbox([-1.4, 9.0, -3.55], [2.8, 2.0, 0.75], "core_glow"),
        cbox([-4.2, 10.6, -3.05], [2.6, 2.4, 0.6], "obsidian_vein", rot=[[-2.9, 10.6, -2.75], "x", -10]),
        cbox([1.6, 10.6, -3.05], [2.6, 2.4, 0.6], "obsidian_vein", rot=[[2.9, 10.6, -2.75], "x", -10]),

        # --- Dorsal Twin-Vent Furnace Reactor Backpack (+Z back!) ---
        cbox([-3.2, 1.2, 2.55], [6.4, 7.6, 1.6], "obsidian_vein"),
        cbox([-2.2, 2.2, 3.65], [4.4, 4.6, 1.0], "core_glow"),
        cbox([-2.6, 1.7, 3.9], [5.2, 0.6, 0.8], "gold"),
        cbox([-2.6, 6.7, 3.9], [5.2, 0.6, 0.8], "gold"),
        # Twin angled sovereign exhaust stacks flaring gently outward & upward (flush to pack!)
        cbox([-4.0, -1.2, 2.9], [1.9, 6.2, 1.9], "obsidian", rot=[[-3.05, 4.6, 3.85], "z", -14]),
        cbox([-4.15, -0.5, 2.75], [2.2, 0.8, 2.2], "gold", rot=[[-3.05, 4.6, 3.85], "z", -14]),
        cbox([-3.6, -2.0, 3.3], [1.1, 1.1, 1.1], "magma_slit", rot=[[-3.05, 4.6, 3.85], "z", -14]),
        cbox([2.1, -1.2, 2.9], [1.9, 6.2, 1.9], "obsidian", rot=[[3.05, 4.6, 3.85], "z", 14]),
        cbox([1.95, -0.5, 2.75], [2.2, 0.8, 2.2], "gold", rot=[[3.05, 4.6, 3.85], "z", 14]),
        cbox([2.5, -2.0, 3.3], [1.1, 1.1, 1.1], "magma_slit", rot=[[3.05, 4.6, 3.85], "z", 14]),
        # Compact golden dorsal stabilizer fins
        cbox([-4.2, 2.6, 3.85], [1.6, 4.2, 0.55], "gold", rot=[[-2.8, 4.7, 4.1], "y", -22]),
        cbox([2.6, 2.6, 3.85], [1.6, 4.2, 0.55], "gold", rot=[[2.8, 4.7, 4.1], "y", 22]),
    ]

    def arm_core(side: int) -> list[dict]:
        # side=-1 right_arm (outer X=-4.4), side=+1 left_arm (outer X=+4.4)
        # Note: in MC EntityModel space, +Y is DOWN, -Y is UP.
        # Keep pauldron plates seated tightly onto the shoulder with ZERO floating gaps!
        out_x = -4.6 if side == -1 else -1.2
        layer_x = -5.4 if side == -1 else 2.2
        trim_x = -5.6 if side == -1 else 2.4
        vent_x = -5.5 if side == -1 else 4.9
        horn_x = -5.6 if side == -1 else 4.0
        cuff_x = -4.1 if side == -1 else -1.4
        piv_sh = [-3.8 if side == -1 else 3.8, -1.6, 0.0]
        return [
            # Multi-tiered Sculpted Winged Pauldron (flush seated on shoulder!)
            cbox([out_x, -3.55, -3.15], [5.8, 1.3, 6.3], "gold"),
            cbox([layer_x, -3.9, -3.2], [3.2, 3.9, 6.4], "obsidian_vein", rot=[piv_sh, "z", side * 8]),
            cbox([trim_x, -4.25, -3.35], [3.2, 0.85, 6.7], "gold", rot=[piv_sh, "z", side * 8]),
            cbox([trim_x, -0.75, -3.32], [3.2, 0.65, 6.64], "gold", rot=[piv_sh, "z", side * 8]),
            # Recessed horizontal magma vent slit facing outward
            cbox([vent_x, -2.55, -2.4], [0.6, 0.9, 4.8], "magma_slit", rot=[piv_sh, "z", side * 8]),
            # Upward-swept horned shoulder crest anchored right inside the pauldron top
            cbox([horn_x, -5.8, -1.1], [1.6, 2.5, 2.2], "gold", rot=[piv_sh, "z", side * 14]),
            cbox([horn_x + 0.3, -6.5, -0.65], [1.0, 1.2, 1.3], "magma_slit", rot=[piv_sh, "z", side * 14]),
            # Sculpted Forearm Vambrace with gold bands & crisp glowing outer ridge
            cbox([cuff_x, 5.2, -3.05], [5.5, 4.6, 6.1], "obsidian_vein"),
            cbox([cuff_x - 0.15, 5.0, -3.2], [5.8, 0.75, 6.4], "gold"),
            cbox([cuff_x - 0.15, 9.2, -3.2], [5.8, 0.75, 6.4], "gold"),
            cbox([(-4.35 if side == -1 else 3.7), 5.8, -0.9], [0.65, 3.2, 1.8], "magma_slit"),
        ]

    for part in geo["parts"]:
        name = part["name"]
        # Strip only old coreOnly boxes; preserve ALL base armor boxes verbatim!
        kept = [b for b in part["boxes"] if not b.get("coreOnly")]
        if name == "body":
            part["boxes"] = body_core + kept
        elif name == "right_arm":
            part["boxes"] = arm_core(-1) + kept
        elif name == "left_arm":
            part["boxes"] = arm_core(1) + kept
        else:
            part["boxes"] = kept

    return geo, tex, glow


# ===========================================================================
# 6. Software 3D Humanoid Armor Previewer + Side-by-Side Comparison Sheets
# ===========================================================================
def render_armor_view(
    geo: dict,
    tex_img: Image.Image,
    glow_img: Image.Image,
    core: bool,
    size: tuple[int, int],
    yaw_deg: float,
    pitch_deg: float = 8.0,
    scale: float = 6.2,
) -> Image.Image:
    w, h = size
    buf = np.zeros((h, w, 3), dtype=np.uint8)
    buf[:, :] = (24, 20, 32)
    zbuf = np.full((h, w), -1e9, dtype=np.float64)

    t_np = np.array(tex_img.convert("RGBA"))
    g_np = np.array(glow_img.convert("RGBA"))
    rm_cam = base_art.rot_mat(pitch_deg, yaw_deg, 0.0)
    light = np.array([-0.38, 0.65, -0.66], dtype=np.float64)
    light /= np.linalg.norm(light)
    glow_tint = np.array([1.0, 0.28, 0.06] if core else [1.0, 1.0, 1.0], dtype=np.float64)

    # Humanoid center Y≈6 (since Y=0 shoulders, Y=12 waist, Y=24 feet)
    center = np.array([0.0, 6.2, 0.0], dtype=np.float64)
    ox, oy = w * 0.5, h * 0.52

    # Subtle dark mannequin silhouette blocks so empty chest/arm gaps read clearly
    def emit_cuboid(ox0, oy0, oz0, sx, sy, sz, u, v, rot=None, mannequin=False):
        x0, x1 = ox0, ox0 + sx
        y0, y1 = oy0, oy0 + sy
        z0, z1 = oz0, oz0 + sz
        wi, hi, di = max(1, int(math.ceil(sx))), max(1, int(math.ceil(sy))), max(1, int(math.ceil(sz)))
        # Minecraft box-UV net offsets
        # Note: Y points DOWN in EntityModel space! Convert to Y-up for camera by flipping y -> -y.
        faces = [
            ("north", [(x1, y0, z0), (x0, y0, z0), (x0, y1, z0), (x1, y1, z0)], np.array([0, 0, -1.0]), (u + di, v + di, wi, hi)),
            ("south", [(x0, y0, z1), (x1, y0, z1), (x1, y1, z1), (x0, y1, z1)], np.array([0, 0, 1.0]), (u + 2 * di + wi, v + di, wi, hi)),
            ("west",  [(x0, y0, z0), (x0, y0, z1), (x0, y1, z1), (x0, y1, z0)], np.array([-1.0, 0, 0]), (u, v + di, di, hi)),
            ("east",  [(x1, y0, z1), (x1, y0, z0), (x1, y1, z0), (x1, y1, z1)], np.array([1.0, 0, 0]), (u + di + wi, v + di, di, hi)),
            ("up",    [(x0, y0, z1), (x1, y0, z1), (x1, y0, z0), (x0, y0, z0)], np.array([0, -1.0, 0]), (u + di, v, wi, di)),
            ("down",  [(x0, y1, z0), (x1, y1, z0), (x1, y1, z1), (x0, y1, z1)], np.array([0, 1.0, 0]), (u + di + wi, v, wi, di)),
        ]
        if rot is not None:
            piv = np.array(rot[0], dtype=np.float64)
            ax, ang = rot[1], rot[2]
            rm_b = base_art.rot_mat(ang if ax == "x" else 0, ang if ax == "y" else 0, ang if ax == "z" else 0)
        else:
            piv = None
            rm_b = None
        for _, verts, norm, (fu, fv, fw, fh) in faces:
            pts = np.array(verts, dtype=np.float64)
            n = norm.copy()
            if rm_b is not None:
                pts = (pts - piv) @ rm_b.T + piv
                n = rm_b @ n
            # Convert Y-down model space to Y-up view space
            pts_up = np.stack([pts[:, 0] - center[0], -(pts[:, 1] - center[1]), pts[:, 2] - center[2]], axis=1)
            n_up = np.array([n[0], -n[1], n[2]], dtype=np.float64)
            tp = pts_up @ rm_cam.T
            tn = rm_cam @ n_up
            if tn[2] > 0.08:
                continue
            shade = 0.55 + 0.45 * max(0.0, float(np.dot(tn / max(1e-6, np.linalg.norm(tn)), light)))
            scr_x = ox + tp[:, 0] * scale
            scr_y = oy - tp[:, 1] * scale
            scr_z = -tp[:, 2]
            tri_uvs = [((fu, fv), (fu + fw, fv), (fu + fw, fv + fh)), ((fu, fv), (fu + fw, fv + fh), (fu, fv + fh))]
            for idxs, uvs in (((0, 1, 2), tri_uvs[0]), ((0, 2, 3), tri_uvs[1])):
                i0, i1, i2 = idxs
                x0s, y0s, z0s = scr_x[i0], scr_y[i0], scr_z[i0]
                x1s, y1s, z1s = scr_x[i1], scr_y[i1], scr_z[i1]
                x2s, y2s, z2s = scr_x[i2], scr_y[i2], scr_z[i2]
                minx, maxx = max(0, int(math.floor(min(x0s, x1s, x2s)))), min(w - 1, int(math.ceil(max(x0s, x1s, x2s))))
                miny, maxy = max(0, int(math.floor(min(y0s, y1s, y2s)))), min(h - 1, int(math.ceil(max(y0s, y1s, y2s))))
                if minx > maxx or miny > maxy:
                    continue
                denom = (y1s - y2s) * (x0s - x2s) + (x2s - x1s) * (y0s - y2s)
                if abs(denom) < 1e-6:
                    continue
                yy, xx = np.mgrid[miny:maxy + 1, minx:maxx + 1]
                l0 = ((y1s - y2s) * (xx - x2s) + (x2s - x1s) * (yy - y2s)) / denom
                l1 = ((y2s - y0s) * (xx - x2s) + (x0s - x2s) * (yy - y2s)) / denom
                l2 = 1.0 - l0 - l1
                mask = (l0 >= -1e-4) & (l1 >= -1e-4) & (l2 >= -1e-4)
                if not np.any(mask):
                    continue
                zz = l0 * z0s + l1 * z1s + l2 * z2s
                upd = mask & (zz > zbuf[miny:maxy + 1, minx:maxx + 1])
                if not np.any(upd):
                    continue
                sub = buf[miny:maxy + 1, minx:maxx + 1]
                subz = zbuf[miny:maxy + 1, minx:maxx + 1]
                if mannequin:
                    col = np.clip(np.array([66, 62, 76], dtype=np.float64) * shade, 0, 255).astype(np.uint8)
                    sub[upd] = col
                    subz[upd] = zz[upd]
                else:
                    uu = l0 * uvs[0][0] + l1 * uvs[1][0] + l2 * uvs[2][0]
                    vv = l0 * uvs[0][1] + l1 * uvs[1][1] + l2 * uvs[2][1]
                    tx = np.clip(uu[upd].astype(np.int32), 0, 255)
                    ty = np.clip(vv[upd].astype(np.int32), 0, 255)
                    samp = t_np[ty, tx]
                    gsamp = g_np[ty, tx]
                    opaque = samp[:, 3] > 20
                    if not np.any(opaque):
                        continue
                    lit = samp[:, :3].astype(np.float64) * shade
                    em = gsamp[:, :3].astype(np.float64) * (gsamp[:, 3:4].astype(np.float64) / 255.0) * glow_tint
                    col = np.clip(np.maximum(lit, em), 0, 255).astype(np.uint8)
                    ys_u, xs_u = np.nonzero(upd)
                    ys_o, xs_o = ys_u[opaque], xs_u[opaque]
                    sub[ys_o, xs_o] = col[opaque]
                    subz[ys_o, xs_o] = zz[upd][opaque]

    # Simple head/legs mannequin silhouette
    emit_cuboid(-4, -8, -4, 8, 8, 8, 0, 0, mannequin=True)
    emit_cuboid(-4, 12, -2, 4, 12, 4, 0, 0, mannequin=True)
    emit_cuboid(0, 12, -2, 4, 12, 4, 0, 0, mannequin=True)

    for part in geo["parts"]:
        name = part["name"]
        if name not in ("body", "right_arm", "left_arm"):
            continue
        pv = part["pivot"]
        for bx in part["boxes"]:
            if bx.get("coreOnly") and not core:
                continue
            ori = bx["origin"]
            sz = bx["size"]
            uv = bx["uv"]
            rot = bx.get("rotation")
            rot_w = [[rot[0][0] + pv[0], rot[0][1] + pv[1], rot[0][2] + pv[2]], rot[1], rot[2]] if rot else None
            emit_cuboid(ori[0] + pv[0], ori[1] + pv[1], ori[2] + pv[2], sz[0], sz[1], sz[2], uv[0], uv[1], rot_w)

    return Image.fromarray(buf, "RGB")


def render_evolved_previews(
    bm_base, bm_core, ba_core, bfx_core,
    hm_base, hm_core, ha_core, hfx_core,
    cp_strip: Image.Image,
    armor_geo: dict, armor_tex: Image.Image, armor_glow: Image.Image,
) -> None:
    try:
        font = ImageFont.truetype("C:/Windows/Fonts/meiryo.ttc", 14)
        font_sm = ImageFont.truetype("C:/Windows/Fonts/meiryo.ttc", 11)
    except Exception:
        font = ImageFont.load_default()
        font_sm = font

    # --- Preview 1: Evolved Weapons (Base vs Core) ---
    W, H = 1320, 760
    sheet = Image.new("RGB", (W, H), (14, 12, 20))
    dr = ImageDraw.Draw(sheet)
    dr.text((20, 10), "Furnace-Core Evolved Weapons — Bespoke 3D Models (ZERO vanilla blocks, F2 Peak Pulse)", fill=(255, 224, 136), font=font)

    def paste_p(img, x, y, title, border=(110, 72, 46)):
        sheet.paste(img, (x, y))
        dr.rectangle([x - 1, y - 1, x + img.width, y + img.height], outline=border, width=1)
        dr.text((x + 3, y + img.height + 3), title, fill=(224, 218, 236), font=font_sm)

    # Load base atlases
    ba_base = Image.open(TEX_ITM / "volcano_magma_blade.png").convert("RGBA")
    bfx_base = Image.open(TEX_ITM / "volcano_magma_blade_anim.png").convert("RGBA")
    ha_base = Image.open(TEX_ITM / "volcano_greathammer.png").convert("RGBA")
    hfx_base = Image.open(TEX_ITM / "volcano_greathammer_anim.png").convert("RGBA")

    rows = [
        ("炉心熔岩の刃 (volcano_magma_blade_core)", bm_base, ba_base, bfx_base, bm_core, ba_core, bfx_core, 40, (8, -14, -44)),
        ("炉心熾火の大槌 (volcano_greathammer_core)", hm_base, ha_base, hfx_base, hm_core, ha_core, hfx_core, 396, (10, -24, -40)),
    ]
    for label, mb, ab, fxb, mc, ac, fxc, ry, gui_rot in rows:
        dr.text((20, ry), label, fill=(255, 168, 86), font=font)
        y = ry + 24
        paste_p(base_art.render_model_view(mb, ab, fxb, 2, (148, 252), (0, 0, 0), 5.1, (26, 22, 34)), 20, y, "通常版 (Base)", (82, 82, 102))
        paste_p(base_art.render_model_view(mc, ac, fxc, 2, (164, 252), (0, 0, 0), 5.2, (26, 20, 32)), 180, y, "炉心 Front (正面)", (206, 128, 52))
        paste_p(base_art.render_model_view(mc, ac, fxc, 2, (148, 252), (0, 90, 0), 5.2, (26, 20, 32)), 356, y, "炉心 Side (側面)", (206, 128, 52))
        paste_p(base_art.render_model_view(mc, ac, fxc, 2, (164, 252), (0, 180, 0), 5.2, (26, 20, 32)), 516, y, "炉心 Back (背面)", (206, 128, 52))
        paste_p(base_art.render_model_view(mc, ac, fxc, 2, (168, 252), (14, -38, 0), 5.0, (26, 20, 32)), 692, y, "炉心 3/4 Hero", (206, 128, 52))
        # MC 16:9 1st-person
        tmap = {"mat": np.array(ac.convert("RGBA")), "fx": np.array(fxc.crop((0, 64, 32, 96)).convert("RGBA"))}
        fp_169 = base_art.render_mc_firstperson_view(mc, tmap, (320, 180), fov_deg=70.0).resize((266, 150), Image.NEAREST)
        paste_p(fp_169, 874, y, "炉心 1st-Person (MC 16:9実寸)", (226, 148, 56))
        # GUI 4x & 1x + Far
        gui4 = base_art.render_model_view(mc, ac, fxc, 2, (92, 92), tuple(gui_rot), 2.0, (52, 48, 62), (46, 48))
        paste_p(gui4, 874, y + 174, "GUI 4x", (150, 108, 62))
        slot = Image.new("RGB", (52, 52), (40, 38, 48))
        sd = ImageDraw.Draw(slot)
        sd.rectangle([2, 2, 49, 49], fill=(139, 139, 139), outline=(55, 55, 55))
        g16 = base_art.render_model_view(mc, ac, fxc, 2, (32, 32), tuple(gui_rot), 0.72, (139, 139, 139), (16, 17))
        slot.paste(g16, (10, 10))
        paste_p(slot, 982, y + 174, "1x", (150, 108, 62))
        far = base_art.render_model_view(mc, ac, fxc, 2, (92, 92), (8, -22, 0), 1.32, (42, 48, 60), (46, 52))
        paste_p(far, 1048, y + 174, "Far (遠距離)", (150, 108, 62))

    sheet.save(PREVIEWS / "evolved_weapons_preview.png")

    # --- Preview 2: Evolved Chestplate (2D Animated Icon + 3D Worn Armor) ---
    CW, CH = 1280, 620
    cs = Image.new("RGB", (CW, CH), (14, 12, 20))
    cd = ImageDraw.Draw(cs)
    cd.text((20, 10), "炉心火山の胸甲 (volcano_chestplate_core) — 2D Animated Inventory Icon + High-Craft 3D Worn Armor", fill=(255, 224, 136), font=font)

    def paste_c(img, x, y, title, border=(206, 128, 52)):
        cs.paste(img, (x, y))
        cd.rectangle([x - 1, y - 1, x + img.width, y + img.height], outline=border, width=1)
        cd.text((x + 3, y + img.height + 3), title, fill=(224, 218, 236), font=font_sm)

    # Top strip: Base 2D vs Core 2D (F0, F2, F4, F6 + 1x slot)
    cd.text((20, 42), "インベントリ用 2D アイコン (minecraft:item/generated / 32×256 8フレーム)", fill=(255, 186, 102), font=font)
    b_icon = Image.open(TEX_ITM / "volcano_chestplate.png").convert("RGBA")
    bg_b = Image.new("RGBA", (96, 96), (48, 44, 58, 255))
    bg_b.alpha_composite(b_icon.resize((96, 96), Image.NEAREST))
    paste_c(bg_b.convert("RGB"), 20, 68, "通常版 2D (3x)", (92, 92, 114))

    for idx, fi in enumerate((0, 2, 4, 6)):
        fr = cp_strip.crop((0, fi * 32, 32, (fi + 1) * 32))
        bg_c = Image.new("RGBA", (96, 96), (48, 44, 58, 255))
        bg_c.alpha_composite(fr.resize((96, 96), Image.NEAREST))
        paste_c(bg_c.convert("RGB"), 138 + idx * 114, 68, f"炉心 2D F{fi} (3x)")

    # 1x MC slot comparison
    sl_w = Image.new("RGB", (60, 60), (40, 38, 48))
    sd = ImageDraw.Draw(sl_w)
    sd.rectangle([2, 2, 57, 57], fill=(139, 139, 139), outline=(55, 55, 55))
    f2_32 = cp_strip.crop((0, 64, 32, 96))
    sl_c = Image.new("RGBA", (32, 32), (139, 139, 139, 255))
    sl_c.alpha_composite(f2_32)
    sl_w.paste(sl_c.convert("RGB"), (14, 14))
    paste_c(sl_w, 606, 86, "1x 実寸")

    # Note panel
    cd.rectangle([690, 68, 1260, 164], fill=(24, 20, 34), outline=(140, 92, 52))
    cd.text((706, 78), "■ インベントリ: 2D生成アイテム (minecraft:item/generated)", fill=(255, 224, 148), font=font)
    cd.text((706, 102), "■ 着用時 3D: volcano_armor_3d.geo.json (coreOnly差し替え)", fill=(232, 220, 240), font=font_sm)
    cd.text((706, 122), "■ 通常版防具のテクスチャ領域 (y=0..64) と通常ジオメトリは完全保持", fill=(198, 192, 214), font=font_sm)
    cd.text((706, 140), "■ 発光オーバーレイ (y=68..250): ゲーム内core色 (1.0, 0.28, 0.06) を乗算確認済", fill=(198, 192, 214), font=font_sm)

    # Bottom: 3D Worn Chestplate (Base vs Core: Front, Side, Back, 3/4)
    cd.text((20, 204), "着用時 3D モデル (通常版 vs 炉心強化版 / 発光ティント適用)", fill=(255, 186, 102), font=font)
    paste_c(render_armor_view(armor_geo, armor_tex, armor_glow, False, (206, 338), 0, 8, 8.2), 20, 232, "通常版 Front", (92, 92, 114))
    paste_c(render_armor_view(armor_geo, armor_tex, armor_glow, True, (240, 338), 0, 8, 8.2), 246, 232, "炉心 Front (正面)")
    paste_c(render_armor_view(armor_geo, armor_tex, armor_glow, True, (240, 338), 90, 8, 8.2), 506, 232, "炉心 Side (側面)")
    paste_c(render_armor_view(armor_geo, armor_tex, armor_glow, True, (240, 338), 180, 8, 8.2), 766, 232, "炉心 Back (背面 / 炉心バックパック)")
    paste_c(render_armor_view(armor_geo, armor_tex, armor_glow, True, (234, 338), -34, 10, 7.9), 1026, 232, "炉心 3/4 Hero")

    cs.save(PREVIEWS / "evolved_chestplate_preview.png")


def main() -> None:
    # 1. Evolved weapons
    b_atlas = make_evolved_atlas("blade")
    b_fx = make_evolved_anim_strip("blade")
    b_atlas.save(TEX_ITM / "volcano_magma_blade_core.png")
    b_fx.save(TEX_ITM / "volcano_magma_blade_core_anim.png")
    base_art.write_mcmeta(TEX_ITM / "volcano_magma_blade_core_anim.png.mcmeta", frametime=2)
    bm_core = build_magma_blade_core_model()
    (MODELS_ITM / "volcano_magma_blade_core.json").write_text(json.dumps(bm_core, indent=2) + "\n", encoding="utf-8")

    h_atlas = make_evolved_atlas("hammer")
    h_fx = make_evolved_anim_strip("hammer")
    h_atlas.save(TEX_ITM / "volcano_greathammer_core.png")
    h_fx.save(TEX_ITM / "volcano_greathammer_core_anim.png")
    base_art.write_mcmeta(TEX_ITM / "volcano_greathammer_core_anim.png.mcmeta", frametime=2)
    hm_core = build_greathammer_core_model()
    (MODELS_ITM / "volcano_greathammer_core.json").write_text(json.dumps(hm_core, indent=2) + "\n", encoding="utf-8")

    # 2. Evolved chestplate 2D inventory icon
    cp_strip = build_chestplate_core_2d()
    cp_strip.save(TEX_ITM / "volcano_chestplate_core.png")
    base_art.write_mcmeta(TEX_ITM / "volcano_chestplate_core.png.mcmeta", frametime=3)
    cp_model = {
        "parent": "minecraft:item/generated",
        "textures": {"layer0": "solarion:item/volcano_chestplate_core"},
    }
    (MODELS_ITM / "volcano_chestplate_core.json").write_text(json.dumps(cp_model, indent=2) + "\n", encoding="utf-8")

    # 3. Evolved chestplate 3D worn armor
    armor_geo, armor_tex, armor_glow = build_evolved_chestplate_3d()
    ARMOR_GEO.write_text(json.dumps(armor_geo, indent=2) + "\n", encoding="utf-8")
    armor_tex.save(ARMOR_TEX)
    armor_glow.save(ARMOR_GLOW)

    # 4. Studio comparison previews
    bm_base = json.loads((MODELS_ITM / "volcano_magma_blade.json").read_text(encoding="utf-8"))
    hm_base = json.loads((MODELS_ITM / "volcano_greathammer.json").read_text(encoding="utf-8"))
    render_evolved_previews(bm_base, bm_core, b_atlas, b_fx, hm_base, hm_core, h_atlas, h_fx,
                            cp_strip, armor_geo, armor_tex, armor_glow)

    core_boxes = sum(1 for p in armor_geo["parts"] for b in p["boxes"] if b.get("coreOnly"))
    print(f"volcano_magma_blade_core elements: {len(bm_core['elements'])}")
    print(f"volcano_greathammer_core elements: {len(hm_core['elements'])}")
    print(f"volcano_armor_3d coreOnly boxes: {core_boxes}")
    print(f"Previews saved to {PREVIEWS}")


if __name__ == "__main__":
    main()
