"""Generate masterwork 3D cuboid models, crisp discrete pixel-art atlases, 8-frame
animated furnace-core textures, multi-ability UI theme sprites, buff icon, and
studio preview sheets for the Volcano Core Weapons (no armor yet):

  - solarion:volcano_magma_blade  (熔岩の刃)
  - solarion:volcano_greathammer  (熾火の大槌)

Outputs:
  models/item/volcano_magma_blade.json
  models/item/volcano_greathammer.json
  textures/item/volcano_magma_blade.png        (64x64 pixel atlas, 4x4 16px tiles)
  textures/item/volcano_magma_blade_anim.png   (32x256, 8 frames, 2-beat pulse)
  textures/item/volcano_magma_blade_anim.png.mcmeta
  textures/item/volcano_greathammer.png        (64x64 pixel atlas, 4x4 16px tiles)
  textures/item/volcano_greathammer_anim.png   (32x256, 8 frames, 2-beat pulse)
  textures/item/volcano_greathammer_anim.png.mcmeta
  textures/gui/abilities/volcano_blade.png       (40x40)
  textures/gui/abilities/volcano_blade_crown.png (40x40)
  textures/gui/abilities/arms_rain.png           (24x24)
  textures/gui/abilities/forge_buff.png          (24x24)
  textures/mob_effect/forge_empower.png          (18x18)
  build/volcano_core_previews/volcano_core_weapons_preview.png
  build/volcano_core_previews/volcano_core_abilities_preview.png

Run: python tools/volcano_core_weapons_art.py
"""
from __future__ import annotations

import json
import math
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "src/main/resources/assets/solarion"
MODELS = ASSETS / "models/item"
TEX_ITEM = ASSETS / "textures/item"
TEX_GUI = ASSETS / "textures/gui/abilities"
TEX_EFF = ASSETS / "textures/mob_effect"
PREVIEWS = ROOT / "build/volcano_core_previews"

for d in (MODELS, TEX_ITEM, TEX_GUI, TEX_EFF, PREVIEWS):
    d.mkdir(parents=True, exist_ok=True)


def h2(x: int, y: int, seed: int) -> float:
    n = (x * 374761393 + y * 668265263 + seed * 1442695041) & 0xFFFFFFFF
    n = ((n ^ (n >> 13)) * 1274126177) & 0xFFFFFFFF
    return ((n ^ (n >> 16)) & 0xFFFF) / 65535.0


def clamp8(v: float) -> int:
    return max(0, min(255, int(round(v))))


def outline_px(img: Image.Image, bias=(18, 10, 26), alpha_thr=180) -> Image.Image:
    out = img.copy()
    src = img.load()
    dst = out.load()
    w, h = img.size
    for y in range(h):
        for x in range(w):
            if src[x, y][3] > 20:
                continue
            rs = gs = bs = n = 0
            for dx, dy in ((-1, 0), (1, 0), (0, -1), (0, 1)):
                nx, ny = x + dx, y + dy
                if 0 <= nx < w and 0 <= ny < h and src[nx, ny][3] > alpha_thr:
                    c = src[nx, ny]
                    rs += c[0]
                    gs += c[1]
                    bs += c[2]
                    n += 1
            if n:
                dst[x, y] = (
                    max(12, min(68, int((rs / n) * 0.25 + bias[0] * 0.55))),
                    max(8, min(52, int((gs / n) * 0.22 + bias[1] * 0.55))),
                    max(12, min(72, int((bs / n) * 0.25 + bias[2] * 0.55))),
                    255,
                )
    return out


# ===========================================================================
# 1. Discrete Pixel-Art 64x64 Material Atlases (4x4 grid of 16x16 tiles)
# ===========================================================================
TILE_NAMES = {
    "basalt_dark": (0, 0),
    "basalt_mid": (1, 0),
    "basalt_cracked": (2, 0),
    "obsidian_leather": (3, 0),
    "steel_lit": (0, 1),
    "steel_mid": (1, 1),
    "steel_dark": (2, 1),
    "steel_edge": (3, 1),
    "gold_mid": (0, 2),
    "gold_hi": (1, 2),
    "gold_band": (2, 2),
    "gold_dark": (3, 2),
    "iron_rivet": (0, 3),
    "magma_lip": (1, 3),
    "ruby_gem": (2, 3),
    "ember_tip": (3, 3),
}


def tile_uv(name: str, sub: tuple[float, float, float, float] | None = None) -> list[float]:
    cx, cy = TILE_NAMES[name]
    u0, v0 = cx * 4.0, cy * 4.0
    if sub is None:
        return [u0 + 0.05, v0 + 0.05, u0 + 3.95, v0 + 3.95]
    return [
        round(u0 + sub[0] * 4.0, 3),
        round(v0 + sub[1] * 4.0, 3),
        round(u0 + sub[2] * 4.0, 3),
        round(v0 + sub[3] * 4.0, 3),
    ]


def paint_tile(atlas: Image.Image, name: str, fn) -> None:
    cx, cy = TILE_NAMES[name]
    px = atlas.load()
    ox, oy = cx * 16, cy * 16
    for y in range(16):
        for x in range(16):
            r, g, b = fn(x, y)
            px[ox + x, oy + y] = (clamp8(r), clamp8(g), clamp8(b), 255)


def make_weapon_atlas(variant: str) -> Image.Image:
    im = Image.new("RGBA", (64, 64), (0, 0, 0, 255))

    # Discrete palettes (no smooth gradients!)
    basalt = [(18, 13, 24), (28, 22, 36), (44, 35, 54), (66, 54, 78)]
    cracks = [(150, 26, 36), (228, 56, 38), (255, 168, 56)]
    leather = [(26, 16, 26), (42, 24, 36), (62, 34, 48), (86, 48, 60)]
    steel = [(38, 40, 56), (62, 66, 86), (98, 106, 130), (146, 158, 186), (206, 218, 238)]
    gold = [(88, 50, 14), (148, 92, 24), (208, 148, 42), (244, 200, 88), (255, 246, 182)]
    crimson = [(88, 10, 28), (168, 18, 40), (238, 46, 52), (255, 154, 58), (255, 246, 196)]

    # Basalt dark: chiseled dark rock shell with stepped edge bevel
    def basalt_dark(x, y):
        border = x in (0, 15) or y in (0, 15)
        n = h2(x, y, 11)
        if border:
            return basalt[0]
        if (x + y) % 5 == 0 and n > 0.65:
            return basalt[2]
        if x < 3 or y < 3:
            return basalt[2] if n > 0.35 else basalt[1]
        return basalt[1] if n > 0.28 else basalt[0]

    def basalt_mid(x, y):
        border = x in (0, 15) or y in (0, 15)
        n = h2(x, y, 17)
        if border:
            return basalt[0]
        if (x in (1, 2) or y in (1, 2)) and n > 0.2:
            return basalt[3]
        if x in (13, 14) or y in (13, 14):
            return basalt[1]
        strata = (y // 3 + int(n > 0.7)) % 3
        return basalt[1 + (strata if strata < 2 else 1)]

    def basalt_cracked(x, y):
        base = basalt_mid(x, y)
        # Sharp pixel magma vein diagonal + fork
        d1 = abs((x - y) - 1)
        d2 = abs((x + y) - 15)
        if d1 == 0 and 1 <= y <= 14:
            return cracks[2] if (y in (6, 7, 10)) else cracks[1]
        if d2 == 0 and 5 <= x <= 12:
            return cracks[1] if x % 2 == 0 else cracks[0]
        if (d1 == 1 and 2 <= y <= 13 and h2(x, y, 29) > 0.65) or (d2 == 1 and 5 <= x <= 11 and h2(x, y, 31) > 0.72):
            return cracks[0]
        return base

    def obsidian_leather(x, y):
        # Diagonal wrap bands
        band = (x + y * 2) % 6
        if band == 0:
            return leather[0]
        if band in (1, 2):
            return leather[2] if h2(x, y, 41) > 0.45 else leather[1]
        if band == 3:
            return leather[3] if (x + y) % 4 == 0 else leather[2]
        return leather[1]

    def steel_lit(x, y):
        n = h2(x, y, 53)
        if x == 0 or y == 0:
            return steel[4]
        if x in (1, 2) or y == 1:
            return steel[3]
        if x == 15 or y == 15:
            return steel[1]
        # Crisp diagonal fuller sheen
        diag = (x - y) % 8
        if diag == 0:
            return steel[4] if n > 0.4 else steel[3]
        if diag in (1, 2):
            return steel[3] if n > 0.35 else steel[2]
        return steel[2] if n > 0.25 else steel[1]

    def steel_mid(x, y):
        n = h2(x, y, 59)
        if x == 0 or y == 0:
            return steel[3]
        if x == 15 or y == 15:
            return steel[0]
        if (x + y) % 7 == 0 and n > 0.55:
            return steel[2]
        return steel[1] if n > 0.6 else steel[2]

    def steel_dark(x, y):
        n = h2(x, y, 67)
        if x == 0 or y == 0:
            return steel[2]
        if x == 15 or y == 15:
            return steel[0]
        return steel[0] if n > 0.45 else steel[1]

    def steel_edge(x, y):
        # Razor bright bevel edge with crisp spark pixels
        if variant == "blade":
            if x <= 3 or x >= 12:
                return steel[4] if (y % 4 != 0) else (255, 232, 168)
            if x in (4, 11):
                return steel[3]
            return steel[2] if (y + x) % 3 else steel[3]
        if x in (0, 1, 14, 15) or y in (0, 1, 14, 15):
            return steel[3]
        return steel[2] if h2(x, y, 71) > 0.3 else steel[1]

    def gold_mid(x, y):
        n = h2(x, y, 79)
        if x == 0 or y == 0:
            return gold[3]
        if x == 15 or y == 15:
            return gold[0]
        if (x - y) % 6 == 0 and n > 0.45:
            return gold[3]
        return gold[2] if n > 0.3 else gold[1]

    def gold_hi(x, y):
        if x in (0, 15) or y in (0, 15):
            return gold[1]
        if x < 4 or y < 4:
            return gold[4] if (x + y) < 4 else gold[3]
        if x > 12 or y > 12:
            return gold[1]
        return gold[3] if (x + y) % 5 == 0 else gold[2]

    def gold_band(x, y):
        # Engraved runic-style antique gold band
        if y in (0, 15):
            return gold[0]
        if y in (1, 14):
            return gold[3] if y == 1 else gold[1]
        if y in (2, 13):
            return gold[2]
        if y in (7, 8) and x % 4 in (1, 2):
            return gold[4]
        if y in (5, 10) and x % 4 == 0:
            return gold[0]
        if (x + y) % 4 == 0 and 4 <= y <= 11:
            return gold[0]
        return gold[2] if (x % 2 == 0) else gold[1]

    def gold_dark(x, y):
        n = h2(x, y, 89)
        if x == 0 or y == 0:
            return gold[2]
        if x == 15 or y == 15:
            return gold[0]
        return gold[1] if n > 0.38 else gold[0]

    def iron_rivet(x, y):
        if x in (0, 15) or y in (0, 15):
            return basalt[0]
        if (x in (2, 3, 12, 13)) and (y in (2, 3, 12, 13)):
            return gold[3] if (x in (2, 12) and y in (2, 12)) else gold[1]
        if x in (1, 14) or y in (1, 14):
            return steel[2] if (x == 1 or y == 1) else steel[0]
        return steel[1] if h2(x, y, 97) > 0.4 else basalt[1]

    def magma_lip(x, y):
        # Hot glowing rim adjacent to core socket
        edge = min(x, y, 15 - x, 15 - y)
        if edge <= 1:
            return basalt[1]
        if edge == 2:
            return cracks[0]
        if edge == 3:
            return cracks[1]
        return cracks[2] if (x + y) % 3 == 0 else cracks[1]

    def ruby_gem(x, y):
        d = abs(x - 7.5) + abs(y - 7.5)
        if d > 8.5:
            return gold[1]
        if d <= 2.2:
            return crimson[4] if (x <= 7 and y <= 7) else crimson[3]
        if d <= 4.6:
            return crimson[3] if (x + y < 15) else crimson[2]
        if d <= 6.8:
            return crimson[2] if (x < 9 and y < 9) else crimson[1]
        return crimson[0]

    def ember_tip(x, y):
        # Razor hot incandescent edge for sword tip / hammer vent
        d = abs(x - 7.5)
        if y < 4:
            return crimson[4] if d < 2.5 else crimson[3]
        if y < 9:
            return crimson[3] if d < 3.5 else crimson[2]
        if y < 13:
            return crimson[2] if d < 4.5 else crimson[1]
        return steel[4] if d < 2.0 else crimson[0]

    paint_tile(im, "basalt_dark", basalt_dark)
    paint_tile(im, "basalt_mid", basalt_mid)
    paint_tile(im, "basalt_cracked", basalt_cracked)
    paint_tile(im, "obsidian_leather", obsidian_leather)
    paint_tile(im, "steel_lit", steel_lit)
    paint_tile(im, "steel_mid", steel_mid)
    paint_tile(im, "steel_dark", steel_dark)
    paint_tile(im, "steel_edge", steel_edge)
    paint_tile(im, "gold_mid", gold_mid)
    paint_tile(im, "gold_hi", gold_hi)
    paint_tile(im, "gold_band", gold_band)
    paint_tile(im, "gold_dark", gold_dark)
    paint_tile(im, "iron_rivet", iron_rivet)
    paint_tile(im, "magma_lip", magma_lip)
    paint_tile(im, "ruby_gem", ruby_gem)
    paint_tile(im, "ember_tip", ember_tip)
    return im


def make_core_anim_strip(variant: str) -> Image.Image:
    """8-frame 32x256 double-heartbeat crimson molten core strip (no blur)."""
    beats = [0.18, 0.42, 0.96, 0.48, 0.80, 0.34, 0.14, 0.08]
    pal = [
        (56, 6, 20),      # 0 deep clotted rim
        (124, 14, 30),    # 1 dark arterial crimson
        (202, 26, 44),    # 2 vivid furnace red
        (248, 72, 42),    # 3 blazing magma orange-red
        (255, 178, 56),   # 4 incandescent amber
        (255, 250, 206),  # 5 white-gold spark heart
    ]
    strip = Image.new("RGBA", (32, 256), (0, 0, 0, 255))
    for f, b in enumerate(beats):
        frame = Image.new("RGBA", (32, 32), (0, 0, 0, 255))
        px = frame.load()
        for y in range(32):
            for x in range(32):
                nx = (x - 15.5) / 15.5
                ny = (y - 15.5) / 15.5
                # Faceted diamond-octagon furnace core
                oct_d = max(abs(nx), abs(ny), (abs(nx) + abs(ny)) * 0.72)
                dia_d = abs(nx) + abs(ny)
                d = 0.55 * oct_d + 0.45 * dia_d
                # Shifting crisp ember cells
                cell = math.sin(x * 0.62 + f * 0.85) * math.cos(y * 0.58 - f * 0.6)
                spark = (h2(x // 2, y // 2, 131 + f) - 0.5) * 0.25
                heat = (1.12 - d) * (0.65 + 0.52 * b) + 0.12 * cell + spark
                if variant == "hammer":
                    # Add crisp horizontal heat-slit banding on furnace core
                    if y % 6 in (2, 3):
                        heat += 0.18 * b
                else:
                    # Crisp vertical molten vein running down blade fuller
                    if abs(x - 15.5) <= 2.2:
                        heat += 0.22 * (0.5 + 0.5 * b)
                if heat >= 1.00:
                    c = pal[5]
                elif heat >= 0.82:
                    c = pal[4]
                elif heat >= 0.62:
                    c = pal[3]
                elif heat >= 0.40:
                    c = pal[2]
                elif heat >= 0.22:
                    c = pal[1]
                else:
                    c = pal[0]
                px[x, y] = (c[0], c[1], c[2], 255)
        # Pixel sparkles on peak frames
        if b >= 0.75:
            for sx, sy in ((15, 15), (16, 15), (15, 16), (14, 15), (15, 14)):
                px[sx, sy] = (255, 252, 224, 255)
        strip.paste(frame, (0, f * 32))
    return strip


def write_mcmeta(path: Path, frametime: int = 3) -> None:
    path.write_text(
        json.dumps({"animation": {"frametime": frametime, "interpolate": False}}, indent=2) + "\n",
        encoding="utf-8",
    )


# ===========================================================================
# 2. Cuboid Model Builder Helpers
# ===========================================================================
def box(
    name: str,
    x0: float, y0: float, z0: float,
    x1: float, y1: float, z1: float,
    tex: str,
    tile: str | dict[str, str],
    rot: tuple[list[float], str, float] | None = None,
    shade: bool = True,
    emissive: bool = False,
) -> dict:
    # Enforce strict ordering
    fx0, fx1 = min(x0, x1), max(x0, x1)
    fy0, fy1 = min(y0, y1), max(y0, y1)
    fz0, fz1 = min(z0, z1), max(z0, z1)
    faces = {}
    for f in ("north", "south", "east", "west", "up", "down"):
        if tex == "#fx":
            uv = [0.5, 0.5, 15.5, 15.5]
        elif isinstance(tile, dict):
            uv = tile_uv(tile.get(f, tile["default"]))
        else:
            uv = tile_uv(tile)
        faces[f] = {"uv": uv, "texture": tex}
    el: dict = {
        "name": name,
        "from": [round(fx0, 3), round(fy0, 3), round(fz0, 3)],
        "to": [round(fx1, 3), round(fy1, 3), round(fz1, 3)],
        "faces": faces,
    }
    if not shade or emissive:
        el["shade"] = False
    if rot is not None:
        orig, axis, angle = rot
        assert angle in (-45, -22.5, 0, 22.5, 45), f"Illegal Minecraft rotation {angle}"
        el["rotation"] = {
            "origin": [round(v, 3) for v in orig],
            "axis": axis,
            "angle": angle,
        }
    return el


def mirror_x(el: dict, name_suffix: str = "_l") -> dict:
    cx = 8.0
    x0, y0, z0 = el["from"]
    x1, y1, z1 = el["to"]
    ne = {
        "name": el["name"] + name_suffix,
        "from": [round(2 * cx - x1, 3), y0, z0],
        "to": [round(2 * cx - x0, 3), y1, z1],
        "faces": dict(el["faces"]),
    }
    if "shade" in el:
        ne["shade"] = el["shade"]
    if "rotation" in el:
        r = el["rotation"]
        ox, oy, oz = r["origin"]
        ang = -r["angle"] if r["axis"] in ("y", "z") else r["angle"]
        ne["rotation"] = {"origin": [round(2 * cx - ox, 3), oy, oz], "axis": r["axis"], "angle": ang}
    return ne


def mirror_z(el: dict, name_suffix: str = "_b") -> dict:
    cz = 8.0
    x0, y0, z0 = el["from"]
    x1, y1, z1 = el["to"]
    ne = {
        "name": el["name"] + name_suffix,
        "from": [x0, y0, round(2 * cz - z1, 3)],
        "to": [x1, y1, round(2 * cz - z0, 3)],
        "faces": dict(el["faces"]),
    }
    if "shade" in el:
        ne["shade"] = el["shade"]
    if "rotation" in el:
        r = el["rotation"]
        ox, oy, oz = r["origin"]
        ang = -r["angle"] if r["axis"] in ("x", "y") else r["angle"]
        ne["rotation"] = {"origin": [ox, oy, round(2 * cz - oz, 3)], "axis": r["axis"], "angle": ang}
    return ne


# ===========================================================================
# 3. 熔岩の刃 (volcano_magma_blade) — 3D Furnace-Core Greatsword
# ===========================================================================
def build_magma_blade_model() -> dict:
    els: list[dict] = []
    # Centerline: X=8, Z=8. Blade flat faces +/-Z, cutting edges +/-X.
    # --- Pommel (y: -9.5 to -4.5) ---
    els.append(box("pommel_tip", 7.35, -9.8, 7.35, 8.65, -8.5, 8.65, "#fx", "", emissive=True))
    els.append(box("pommel_core", 6.65, -8.5, 6.75, 9.35, -5.8, 9.25, "#mat", "basalt_dark"))
    els.append(box("pommel_collar", 6.3, -6.2, 6.5, 9.7, -5.2, 9.5, "#mat", "gold_band"))
    # Side pommel claw prongs
    for side in (-1, 1):
        cx = 8.0 + side * 1.45
        els.append(box(f"pommel_prong_{side}", cx - 0.35, -8.2, 7.55, cx + 0.35, -5.8, 8.45,
                       "#mat", "gold_hi", rot=([cx, -6.0, 8.0], "z", -22.5 * side)))

    # --- Grip (y: -5.2 to 2.2) ---
    els.append(box("grip_main", 7.0, -5.2, 7.1, 9.0, 2.2, 8.9, "#mat", "obsidian_leather"))
    for gy in (-3.6, -1.6, 0.4):
        els.append(box(f"grip_band_{gy}", 6.78, gy, 6.88, 9.22, gy + 0.62, 9.12, "#mat", "gold_band"))
    els.append(box("grip_neck", 6.6, 1.5, 6.7, 9.4, 2.6, 9.3, "#mat", "steel_dark"))

    # --- Crossguard housing the embedded Furnace Heart Core (y: 2.2 to 6.8) ---
    els.append(box("guard_shell_top", 5.2, 5.5, 6.1, 10.8, 6.85, 9.9, "#mat", "basalt_cracked"))
    els.append(box("guard_shell_bot", 5.2, 2.1, 6.2, 10.8, 3.45, 9.8, "#mat", "basalt_dark"))
    els.append(box("guard_shell_l", 4.6, 2.5, 6.2, 6.45, 6.45, 9.8, "#mat", "basalt_mid"))
    els.append(box("guard_shell_r", 9.55, 2.5, 6.2, 11.4, 6.45, 9.8, "#mat", "basalt_mid"))
    # Pulsing embedded core inside the crossguard
    els.append(box("guard_core_chamber", 6.35, 3.3, 6.55, 9.65, 5.65, 9.45, "#fx", "", emissive=True))
    els.append(box("guard_core_rim_f", 6.1, 3.15, 6.3, 9.9, 3.5, 6.65, "#mat", "magma_lip"))
    els.append(box("guard_core_rim_ft", 6.1, 5.45, 6.3, 9.9, 5.8, 6.65, "#mat", "magma_lip"))
    els.append(box("guard_core_rim_b", 6.1, 3.15, 9.35, 9.9, 3.5, 9.7, "#mat", "magma_lip"))
    els.append(box("guard_core_rim_bt", 6.1, 5.45, 9.35, 9.9, 5.8, 9.7, "#mat", "magma_lip"))
    # 4 Gold corner claw clasps gripping the core on front AND back
    for sx in (-1, 1):
        for sy in (-1, 1):
            px = 8.0 + sx * 1.65
            py = 4.48 + sy * 1.15
            cl_f = box(f"guard_claw_{sx}_{sy}", px - 0.34, py - 0.42, 6.02, px + 0.34, py + 0.42, 6.65,
                       "#mat", "gold_hi", rot=([px, py, 6.3], "z", 22.5 * sx * sy))
            els.append(cl_f)
            els.append(mirror_z(cl_f))

    # Swept sculpted winged quillons (distinct wide boss silhouette!)
    q1 = box("quillon_inner", 10.7, 3.35, 6.65, 13.7, 5.55, 9.35, "#mat", "basalt_cracked",
             rot=([10.9, 4.4, 8.0], "z", 22.5))
    q2 = box("quillon_gold", 12.6, 4.0, 6.95, 15.2, 5.75, 9.05, "#mat", "gold_mid",
             rot=([12.8, 4.8, 8.0], "z", 45))
    q3 = box("quillon_horn", 13.8, 5.1, 7.25, 16.0, 6.9, 8.75, "#mat", "steel_lit",
             rot=([14.2, 5.6, 8.0], "z", 22.5))
    q4 = box("quillon_ember", 15.1, 6.2, 7.55, 16.0, 7.6, 8.45, "#fx", "",
             rot=([15.2, 6.4, 8.0], "z", 22.5), emissive=True)
    for q in (q1, q2, q3, q4):
        els.append(q)
        els.append(mirror_x(q))

    # --- Ricasso volcanic collar (y: 6.4 to 10.0) ---
    els.append(box("ricasso_core", 5.8, 6.4, 6.75, 10.2, 9.5, 9.25, "#mat", "basalt_cracked"))
    els.append(box("ricasso_band", 5.45, 7.6, 6.55, 10.55, 8.5, 9.45, "#mat", "gold_band"))
    rc_fin = box("ricasso_fin", 10.1, 6.9, 7.35, 12.0, 9.4, 8.65, "#mat", "gold_hi",
                 rot=([10.2, 7.4, 8.0], "z", 22.5))
    els.append(rc_fin)
    els.append(mirror_x(rc_fin))

    # --- Sculpted Diamond-Ridge Blade with Lit/Shadow Bevels & Glowing Fuller (y: 9.0 to 25.5) ---
    # Left bevel (-X) bright cool steel, Right bevel (+X) darker contrast steel -> razor sharp silhouette!
    els.append(box("blade_ridge_f", 7.42, 9.0, 6.90, 8.58, 25.2, 7.48, "#mat", "steel_lit"))
    els.append(box("blade_ridge_b", 7.42, 9.0, 8.52, 8.58, 25.2, 9.10, "#mat", "steel_mid"))
    # Recessed pulsing crimson molten fuller groove running up the heart of the blade
    els.append(box("blade_fuller", 7.52, 8.8, 7.18, 8.48, 24.4, 8.82, "#fx", "", emissive=True))
    # Lower thick half (y: 9.0 to 16.8)
    els.append(box("blade_bevel_l_lo", 5.95, 9.0, 7.30, 7.52, 16.8, 8.70, "#mat",
                   {"default": "steel_lit", "west": "steel_edge", "east": "steel_mid"}))
    els.append(box("blade_bevel_r_lo", 8.48, 9.0, 7.30, 10.05, 16.8, 8.70, "#mat",
                   {"default": "steel_dark", "east": "steel_edge", "west": "steel_mid"}))
    # Sharp cutting edge plates (thin gleaming outer edges)
    els.append(box("blade_edge_l_lo", 5.05, 9.2, 7.72, 6.08, 16.8, 8.28, "#mat", "steel_edge", shade=False))
    els.append(box("blade_edge_r_lo", 9.92, 9.2, 7.72, 10.95, 16.8, 8.28, "#mat", "steel_edge", shade=False))
    # Mid serrated notch accents (boss weapon identity!)
    for ny in (11.2, 14.2):
        tooth = box(f"blade_tooth_{ny}", 10.2, ny, 7.66, 11.75, ny + 1.45, 8.34, "#mat", "basalt_cracked",
                    rot=([10.3, ny + 0.7, 8.0], "z", 22.5))
        els.append(tooth)
        els.append(mirror_x(tooth))
    # Gold spine clamp at mid-blade
    els.append(box("blade_mid_clamp", 6.2, 16.5, 6.82, 9.8, 17.55, 9.18, "#mat", "gold_band"))

    # Upper sleek half (y: 17.2 to 23.6)
    els.append(box("blade_bevel_l_hi", 6.3, 17.2, 7.40, 7.52, 23.6, 8.60, "#mat",
                   {"default": "steel_lit", "west": "steel_edge"}))
    els.append(box("blade_bevel_r_hi", 8.48, 17.2, 7.40, 9.7, 23.6, 8.60, "#mat",
                   {"default": "steel_dark", "east": "steel_edge"}))
    els.append(box("blade_edge_l_hi", 5.45, 17.2, 7.74, 6.40, 23.4, 8.26, "#mat", "steel_edge", shade=False))
    els.append(box("blade_edge_r_hi", 9.60, 17.2, 7.74, 10.55, 23.4, 8.26, "#mat", "steel_edge", shade=False))

    # --- Tapered Incandescent Tip (y: 23.0 to 31.2) ---
    els.append(box("tip_collar", 6.25, 22.8, 7.36, 9.75, 24.4, 8.64, "#mat", "steel_mid"))
    els.append(box("tip_l", 6.1, 23.4, 7.52, 8.02, 27.6, 8.48, "#mat", "steel_lit",
                   rot=([7.6, 23.6, 8.0], "z", -22.5)))
    els.append(box("tip_r", 7.98, 23.4, 7.52, 9.9, 27.6, 8.48, "#mat", "steel_dark",
                   rot=([8.4, 23.6, 8.0], "z", 22.5)))
    els.append(box("tip_hot_core", 7.15, 24.6, 7.46, 8.85, 28.4, 8.54, "#mat", "ember_tip", emissive=True))
    els.append(box("tip_needle", 7.58, 27.8, 7.72, 8.42, 31.2, 8.28, "#fx", "", emissive=True))

    return {
        "parent": "minecraft:block/block",
        "textures": {
            "mat": "solarion:item/volcano_magma_blade",
            "fx": "solarion:item/volcano_magma_blade_anim",
            "particle": "#mat",
        },
        "display": {
            "gui": {"rotation": [8, -14, -44], "translation": [-1.0, -1.6, 0], "scale": [0.36, 0.36, 0.36]},
            "ground": {"rotation": [0, 0, 12], "translation": [0, 7.5, 0], "scale": [0.40, 0.40, 0.40]},
            "fixed": {"rotation": [0, 180, 0], "translation": [0, -2.0, 0], "scale": [0.42, 0.42, 0.42]},
            # Matched to sword_of_light / dark_knight_sword 1st-person stance (Minecraft mirrors lefthand automatically)
            "firstperson_righthand": {"rotation": [-4, -98, 3], "translation": [2.0, 3.4, -4.4], "scale": [0.56, 0.56, 0.56]},
            "firstperson_lefthand": {"rotation": [-4, -98, 3], "translation": [2.0, 3.4, -4.4], "scale": [0.56, 0.56, 0.56]},
            "thirdperson_righthand": {"rotation": [6, -90, 8], "translation": [0, 5.2, 1.0], "scale": [0.68, 0.68, 0.68]},
            "thirdperson_lefthand": {"rotation": [6, 90, -8], "translation": [0, 5.2, 1.0], "scale": [0.68, 0.68, 0.68]},
        },
        "elements": els,
    }


# ===========================================================================
# 4. 熾火の大槌 (volcano_greathammer) — 3D Blast-Furnace Core Warhammer
# ===========================================================================
def build_greathammer_model() -> dict:
    els: list[dict] = []
    # Centerline: X=8, Z=8. Hammer striking face points -Z (forward!), back exhaust spike +Z.
    # --- Pommel (y: -10.0 to -5.5) ---
    els.append(box("pommel_gem", 7.35, -10.2, 7.35, 8.65, -8.8, 8.65, "#fx", "", emissive=True))
    els.append(box("pommel_cap", 6.5, -8.8, 6.5, 9.5, -6.2, 9.5, "#mat", "basalt_dark"))
    els.append(box("pommel_band", 6.2, -6.6, 6.2, 9.8, -5.5, 9.8, "#mat", "gold_band"))

    # --- Long reinforced haft (y: -5.5 to 16.0) ---
    els.append(box("haft_core", 6.95, -5.5, 6.95, 9.05, 16.2, 9.05, "#mat", "steel_dark"))
    els.append(box("haft_grip_lo", 6.72, -3.5, 6.72, 9.28, 3.8, 9.28, "#mat", "obsidian_leather"))
    for gy in (-2.4, 0.2, 2.8, 7.8, 12.2):
        els.append(box(f"haft_ring_{gy}", 6.52, gy, 6.52, 9.48, gy + 0.72, 9.48, "#mat", "gold_band"))
    # Upper lava-cracked sleeve bracing the colossal head
    els.append(box("haft_sleeve", 6.3, 13.0, 6.3, 9.7, 16.4, 9.7, "#mat", "basalt_cracked"))
    els.append(box("haft_collar_top", 5.8, 15.6, 5.8, 10.2, 16.9, 10.2, "#mat", "gold_hi"))

    # --- Blast-Furnace Hammer Head Chamber (x: 3.4..12.6, y: 16.8..25.6, z: 3.2..12.8) ---
    # Open hollow chamber showing the pulsing crimson Furnace Heart Core from BOTH sides!
    els.append(box("chamber_bot", 3.6, 16.8, 3.6, 12.4, 18.6, 12.4, "#mat", "basalt_dark"))
    els.append(box("chamber_top", 3.6, 23.8, 3.6, 12.4, 25.6, 12.4, "#mat", "basalt_cracked"))
    # Corner structural basalt pillars framing the glowing side windows
    for sx in (0, 1):
        for sz in (0, 1):
            px0 = 3.6 if sx == 0 else 10.6
            pz0 = 3.6 if sz == 0 else 10.6
            els.append(box(f"chamber_post_{sx}_{sz}", px0, 18.5, pz0, px0 + 1.8, 23.9, pz0 + 1.8,
                           "#mat", "basalt_mid"))
    # Inner pulsing crimson Furnace Heart Core suspended inside the open furnace chamber
    els.append(box("furnace_core", 4.75, 18.65, 4.95, 11.25, 23.75, 11.05, "#fx", "", emissive=True))
    # Magma-lit inner window lips framing the core left & right
    for sx in (-1, 1):
        lx = 3.42 if sx == -1 else 12.05
        els.append(box(f"core_lip_b_{sx}", lx, 18.4, 5.2, lx + 0.52, 18.95, 10.8, "#mat", "magma_lip"))
        els.append(box(f"core_lip_t_{sx}", lx, 23.45, 5.2, lx + 0.52, 24.0, 10.8, "#mat", "magma_lip"))
        # 4 Gold corner claw clamps on left & right core windows
        for sy in (-1, 1):
            for sz in (-1, 1):
                py = 21.2 + sy * 2.1
                pz = 8.0 + sz * 2.3
                els.append(box(f"claw_{sx}_{sy}_{sz}", lx - 0.25 if sx == -1 else lx + 0.22,
                               py - 0.65, pz - 0.55,
                               lx + 0.35 if sx == -1 else lx + 0.82,
                               py + 0.65, pz + 0.55,
                               "#mat", "gold_hi", rot=([lx, py, pz], "x", 22.5 * sy * sz)))

    # Engraved Gold Arch Bands clamping the hammer head front/back
    els.append(box("head_band_f", 3.1, 16.5, 4.6, 12.9, 25.9, 5.6, "#mat", "gold_band"))
    els.append(box("head_band_b", 3.1, 16.5, 10.4, 12.9, 25.9, 11.4, "#mat", "gold_band"))

    # --- MASSIVE Front Striking Face (-Z direction: z: 0.1..4.2) ---
    els.append(box("face_collar", 2.8, 16.2, 2.2, 13.2, 26.2, 4.0, "#mat", "iron_rivet"))
    els.append(box("face_ram", 2.1, 16.9, 0.25, 13.9, 25.5, 2.45, "#mat",
                   {"default": "steel_mid", "north": "steel_lit", "west": "steel_edge", "east": "steel_edge"}))
    # Horizontal & vertical glowing magma impact slits on the striking face
    els.append(box("face_slit_h", 2.6, 20.6, 0.08, 13.4, 21.8, 0.65, "#fx", "", emissive=True))
    els.append(box("face_slit_v", 7.4, 17.5, 0.08, 8.6, 24.9, 0.65, "#fx", "", emissive=True))
    # Chamfered gold rim corners on striking face
    for sx in (-1, 1):
        for sy in (-1, 1):
            px = 8.0 + sx * 5.4
            py = 21.2 + sy * 4.2
            els.append(box(f"face_corner_{sx}_{sy}", px - 0.85, py - 0.85, 0.4,
                           px + 0.85, py + 0.85, 2.7, "#mat", "gold_hi"))

    # --- Brutal Rear Counterweight Spike & Twin Exhaust Vents (+Z direction: z: 12.0..17.6) ---
    els.append(box("back_plate", 3.6, 17.2, 12.0, 12.4, 25.2, 13.4, "#mat", "iron_rivet"))
    els.append(box("back_base", 5.0, 18.6, 13.1, 11.0, 23.8, 14.9, "#mat", "basalt_cracked"))
    els.append(box("back_spike_mid", 6.2, 19.6, 14.5, 9.8, 22.8, 16.4, "#mat", "steel_dark"))
    els.append(box("back_spike_tip", 7.1, 20.4, 16.0, 8.9, 22.0, 17.8, "#mat", "ember_tip", emissive=True))
    # Twin angled magma exhaust chimneys on the back
    for sx in (-1, 1):
        ex = 8.0 + sx * 2.8
        els.append(box(f"exhaust_{sx}", ex - 0.9, 22.8, 12.4, ex + 0.9, 26.8, 14.2, "#mat", "basalt_dark",
                       rot=([ex, 23.0, 13.2], "x", 22.5)))
        els.append(box(f"exhaust_glow_{sx}", ex - 0.55, 25.9, 13.2, ex + 0.55, 27.1, 14.4, "#fx", "",
                       rot=([ex, 23.0, 13.2], "x", 22.5), emissive=True))

    # --- Top Crucible Crown Crest (y: 25.4..28.8) ---
    els.append(box("crown_base", 5.0, 25.4, 5.2, 11.0, 26.8, 10.8, "#mat", "gold_mid"))
    els.append(box("crown_ember", 6.2, 26.4, 6.4, 9.8, 27.4, 9.6, "#fx", "", emissive=True))
    els.append(box("crown_spike", 7.1, 26.8, 7.1, 8.9, 29.0, 8.9, "#mat", "gold_hi",
                   rot=([8.0, 27.5, 8.0], "y", 45)))

    return {
        "parent": "minecraft:block/block",
        "textures": {
            "mat": "solarion:item/volcano_greathammer",
            "fx": "solarion:item/volcano_greathammer_anim",
            "particle": "#mat",
        },
        "display": {
            "gui": {"rotation": [10, -24, -40], "translation": [-0.8, -2.0, 0], "scale": [0.34, 0.34, 0.34]},
            "ground": {"rotation": [0, 0, 12], "translation": [0, 7.2, 0], "scale": [0.38, 0.38, 0.38]},
            "fixed": {"rotation": [0, 180, 0], "translation": [0, -2.0, 0], "scale": [0.40, 0.40, 0.40]},
            # Greathammer faces -Z (90 deg from sword axes): ry=-8 points striking face forward and open core toward eyes
            "firstperson_righthand": {"rotation": [-6, -8, 4], "translation": [2.0, 2.8, -4.4], "scale": [0.54, 0.54, 0.54]},
            "firstperson_lefthand": {"rotation": [-6, -8, 4], "translation": [2.0, 2.8, -4.4], "scale": [0.54, 0.54, 0.54]},
            "thirdperson_righthand": {"rotation": [0, 0, 0], "translation": [0, 7.2, 1.0], "scale": [0.76, 0.76, 0.76]},
            "thirdperson_lefthand": {"rotation": [0, 0, 0], "translation": [0, 7.2, 1.0], "scale": [0.76, 0.76, 0.76]},
        },
        "elements": els,
    }


# ===========================================================================
# 5. Multi-Ability UI Theme Frames (40x40), Ability Icons (24x24), Buff (18x18)
# ===========================================================================
def build_ui_sprites() -> None:
    gold_dk = (96, 54, 16, 255)
    gold_md = (178, 118, 30, 255)
    gold_hi = (242, 194, 78, 255)
    gold_sp = (255, 246, 184, 255)
    rock_dk = (24, 18, 30, 255)
    rock_md = (48, 38, 56, 255)
    rock_hi = (78, 62, 86, 255)
    red_dk = (118, 14, 30, 255)
    red_md = (212, 34, 48, 255)
    red_hi = (255, 112, 48, 255)
    red_sp = (255, 232, 146, 255)

    def make_frame(selected: bool) -> Image.Image:
        im = Image.new("RGBA", (40, 40), (0, 0, 0, 0))
        px = im.load()
        # Beveled volcanic rock octagonal border (open center 26x26)
        for y in range(4, 36):
            for x in range(4, 36):
                dx = min(x - 4, 35 - x)
                dy = min(y - 4, 35 - y)
                edge = min(dx, dy)
                corner = dx + dy
                if corner < 2 or edge > 3:
                    continue
                if edge == 0:
                    px[x, y] = gold_md if selected else rock_dk
                elif edge == 1:
                    px[x, y] = gold_hi if (selected and (x < 24 or y < 24)) else (rock_hi if x < 18 or y < 18 else rock_md)
                elif edge == 2:
                    px[x, y] = red_md if (selected and (x in (19, 20) or y in (19, 20))) else rock_md
                else:
                    px[x, y] = gold_dk if selected else rock_dk
        # 4 Corner gold claw clasps
        for cx in (4, 32):
            for cy in (4, 32):
                for dy in range(4):
                    for dx in range(4):
                        if (dx in (0, 3) and dy in (0, 3)):
                            continue
                        col = gold_sp if (selected and dx == 1 and dy == 1) else (gold_hi if dx + dy <= 2 else gold_md)
                        px[cx + dx, cy + dy] = col
        # Selected crown crest: glowing crimson Furnace Heart Core at top!
        if selected:
            for dy in range(0, 7):
                for dx in range(-4, 5):
                    d = abs(dx) + abs(dy - 3)
                    if d <= 4:
                        px[20 + dx, 1 + dy] = (
                            red_sp if d <= 1 else (red_hi if d == 2 else (red_md if d == 3 else gold_hi))
                        )
            for dx in (-6, -5, 5, 6):
                px[20 + dx, 4] = gold_hi
                px[20 + dx, 5] = gold_dk
        return outline_px(im, bias=(20, 10, 22))

    # 24x24 Arms Rain icon: 4 crisp separated parallel diagonal falling molten blades
    def make_arms_rain() -> Image.Image:
        im = Image.new("RGBA", (24, 24), (0, 0, 0, 0))
        d = ImageDraw.Draw(im)
        # Uniform parallel angle (top-right to bottom-left rain!) well separated for 1x clarity
        blades = [
            (7, 3, 2, 12, (255, 198, 86, 255), (218, 42, 42, 255)),
            (13, 2, 6, 15, (255, 246, 186, 255), (248, 86, 42, 255)),
            (19, 4, 11, 19, (255, 232, 146, 255), (236, 56, 44, 255)),
            (21, 11, 16, 20, (255, 198, 86, 255), (206, 36, 42, 255)),
        ]
        for x0, y0, x1, y1, edge_c, body_c in blades:
            d.line([(x0, y0), (x1, y1)], fill=body_c, width=2)
            d.line([(x0, y0), (x1, y1)], fill=edge_c, width=1)
            # Crisp gold hilt crossbar perpendicular to diagonal blade
            hx = x0 - 1
            hy = y0 + 2
            d.line([(hx - 2, hy - 1), (hx + 2, hy + 1)], fill=(242, 188, 68, 255), width=1)
            # White-hot blade tip
            im.putpixel((x1, y1), (255, 252, 226, 255))
        # Subtle pixel impact sparks (detached so silhouettes stay crisp!)
        for sx, sy, col in (
            (3, 17, (255, 168, 56, 255)),
            (8, 20, (255, 232, 138, 255)),
            (14, 21, (242, 64, 44, 255)),
            (19, 21, (255, 138, 48, 255)),
        ):
            im.putpixel((sx, sy), col)
        return outline_px(im, bias=(28, 10, 16))

    # 24x24 Forge buff icon: dark anvil + rising golden-order empowerment chevron
    def make_forge_buff() -> Image.Image:
        im = Image.new("RGBA", (24, 24), (0, 0, 0, 0))
        d = ImageDraw.Draw(im)
        # Rising golden aura diamond / chevron behind anvil
        d.line([(12, 3), (6, 9)], fill=(255, 212, 92, 255), width=2)
        d.line([(12, 3), (18, 9)], fill=(255, 212, 92, 255), width=2)
        d.line([(12, 7), (8, 11)], fill=(255, 248, 198, 255), width=1)
        d.line([(12, 7), (16, 11)], fill=(255, 248, 198, 255), width=1)
        # Anvil body (sculpted charcoal-steel + warm glowing top rim)
        d.polygon([(5, 12), (19, 12), (20, 14), (16, 15), (15, 18), (18, 20), (6, 20), (9, 18), (8, 15), (4, 14)],
                  fill=(56, 62, 82, 255))
        d.line([(5, 12), (19, 12)], fill=(255, 232, 138, 255), width=1)
        d.line([(7, 13), (17, 13)], fill=(142, 156, 184, 255), width=1)
        # Glowing furnace-heart rune dot on anvil waist
        for rx, ry, c in ((11, 16, (255, 158, 52, 255)), (12, 16, (255, 248, 194, 255)),
                          (12, 15, (238, 52, 46, 255)), (12, 17, (238, 52, 46, 255))):
            im.putpixel((rx, ry), c)
        # Side spark pixels
        for sx, sy in ((5, 6), (19, 6), (12, 2)):
            im.putpixel((sx, sy), (255, 246, 174, 255))
        return outline_px(im, bias=(18, 14, 26))

    # 18x18 MobEffect icon (forge_empower): forged gold/crimson shield + upward arrow
    def make_buff_effect() -> Image.Image:
        im = Image.new("RGBA", (18, 18), (0, 0, 0, 0))
        d = ImageDraw.Draw(im)
        # Dark-iron + gold shield silhouette
        d.polygon([(9, 2), (15, 4), (15, 10), (12, 14), (9, 16), (6, 14), (3, 10), (3, 4)],
                  fill=(44, 34, 52, 255), outline=(238, 186, 66, 255))
        # Inner crimson-ember heart
        d.polygon([(9, 5), (12, 8), (9, 13), (6, 8)], fill=(214, 38, 46, 255))
        # Bright golden upward empowerment arrow
        d.line([(9, 4), (9, 12)], fill=(255, 246, 176, 255), width=1)
        d.line([(9, 4), (6, 7)], fill=(255, 212, 88, 255), width=1)
        d.line([(9, 4), (12, 7)], fill=(255, 212, 88, 255), width=1)
        im.putpixel((9, 5), (255, 255, 232, 255))
        return outline_px(im, bias=(20, 12, 18))

    make_frame(False).save(TEX_GUI / "volcano_blade.png")
    make_frame(True).save(TEX_GUI / "volcano_blade_crown.png")
    make_arms_rain().save(TEX_GUI / "arms_rain.png")
    make_forge_buff().save(TEX_GUI / "forge_buff.png")
    make_buff_effect().save(TEX_EFF / "forge_empower.png")


# ===========================================================================
# 6. Software 3D Cuboid Rasterizer for Studio Previews (exact model JSON!)
# ===========================================================================
def rot_mat(rx_deg: float, ry_deg: float, rz_deg: float) -> np.ndarray:
    rx, ry, rz = map(math.radians, (rx_deg, ry_deg, rz_deg))
    cx, sx = math.cos(rx), math.sin(rx)
    cy, sy = math.cos(ry), math.sin(ry)
    cz, sz = math.cos(rz), math.sin(rz)
    mx = np.array([[1, 0, 0], [0, cx, -sx], [0, sx, cx]], dtype=np.float64)
    my = np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]], dtype=np.float64)
    mz = np.array([[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]], dtype=np.float64)
    return mx @ my @ mz


def elem_quads(el: dict, mat_img: np.ndarray, fx_frame: np.ndarray):
    x0, y0, z0 = el["from"]
    x1, y1, z1 = el["to"]
    face_verts = {
        "north": ([(x1, y1, z0), (x0, y1, z0), (x0, y0, z0), (x1, y0, z0)], np.array([0.0, 0.0, -1.0])),
        "south": ([(x0, y1, z1), (x1, y1, z1), (x1, y0, z1), (x0, y0, z1)], np.array([0.0, 0.0, 1.0])),
        "west":  ([(x0, y1, z0), (x0, y1, z1), (x0, y0, z1), (x0, y0, z0)], np.array([-1.0, 0.0, 0.0])),
        "east":  ([(x1, y1, z1), (x1, y1, z0), (x1, y0, z0), (x1, y0, z1)], np.array([1.0, 0.0, 0.0])),
        "up":    ([(x0, y1, z0), (x1, y1, z0), (x1, y1, z1), (x0, y1, z1)], np.array([0.0, 1.0, 0.0])),
        "down":  ([(x0, y0, z1), (x1, y0, z1), (x1, y0, z0), (x0, y0, z0)], np.array([0.0, -1.0, 0.0])),
    }
    rot_info = el.get("rotation")
    if rot_info:
        orig = np.array(rot_info["origin"], dtype=np.float64)
        ax, ang = rot_info["axis"], rot_info["angle"]
        rm = rot_mat(ang if ax == "x" else 0, ang if ax == "y" else 0, ang if ax == "z" else 0)
    else:
        orig = None
        rm = None
    unshaded = el.get("shade") is False
    out = []
    for fname, fdata in el["faces"].items():
        verts, norm = face_verts[fname]
        pts = np.array(verts, dtype=np.float64)
        if rm is not None:
            pts = (pts - orig) @ rm.T + orig
            norm = rm @ norm
        tex = fx_frame if fdata["texture"] == "#fx" else mat_img
        uv = fdata["uv"]
        out.append((pts, norm, tex, uv, unshaded))
    return out


def render_model_view(
    model: dict,
    atlas: Image.Image,
    fx_strip: Image.Image,
    frame_idx: int,
    size: tuple[int, int],
    rot_xyz: tuple[float, float, float],
    scale: float,
    bg=(22, 20, 30),
    cam_pos: tuple[float, float] | None = None,
) -> Image.Image:
    w, h = size
    buf = np.zeros((h, w, 3), dtype=np.uint8)
    buf[:, :] = bg
    zbuf = np.full((h, w), -1e9, dtype=np.float64)

    mat_np = np.array(atlas.convert("RGB"))
    fx_np = np.array(fx_strip.crop((0, frame_idx * 32, 32, frame_idx * 32 + 32)).convert("RGB"))

    center = np.array([8.0, 9.0, 8.0], dtype=np.float64)
    rm = rot_mat(*rot_xyz)
    light = np.array([-0.42, 0.72, -0.55], dtype=np.float64)
    light /= np.linalg.norm(light)
    ox, oy = cam_pos if cam_pos else (w * 0.5, h * 0.52)

    for el in model["elements"]:
        for pts, norm, tex, uv, unshaded in elem_quads(el, mat_np, fx_np):
            tp = (pts - center) @ rm.T
            tn = rm @ norm
            if tn[2] > 0.05:
                continue  # back-face cull (viewer looks toward +Z, camera at -Z)
            shade = 1.0 if unshaded else (0.52 + 0.48 * max(0.0, float(np.dot(tn, light))))
            # Screen projection
            sx = ox + tp[:, 0] * scale
            sy = oy - tp[:, 1] * scale
            sz = -tp[:, 2]
            th, tw, _ = tex.shape
            u0, v0, u1, v1 = [c / 16.0 for c in uv]
            # Rasterize quad as two triangles (0,1,2) and (0,2,3)
            tri_uvs = [((u0, v0), (u1, v0), (u1, v1)), ((u0, v0), (u1, v1), (u0, v1))]
            for idxs, uvs in (((0, 1, 2), tri_uvs[0]), ((0, 2, 3), tri_uvs[1])):
                i0, i1, i2 = idxs
                x0, y0, z0 = sx[i0], sy[i0], sz[i0]
                x1, y1, z1 = sx[i1], sy[i1], sz[i1]
                x2, y2, z2 = sx[i2], sy[i2], sz[i2]
                minx = max(0, int(math.floor(min(x0, x1, x2))))
                maxx = min(w - 1, int(math.ceil(max(x0, x1, x2))))
                miny = max(0, int(math.floor(min(y0, y1, y2))))
                maxy = min(h - 1, int(math.ceil(max(y0, y1, y2))))
                if minx > maxx or miny > maxy:
                    continue
                denom = (y1 - y2) * (x0 - x2) + (x2 - x1) * (y0 - y2)
                if abs(denom) < 1e-6:
                    continue
                yy, xx = np.mgrid[miny:maxy + 1, minx:maxx + 1]
                l0 = ((y1 - y2) * (xx - x2) + (x2 - x1) * (yy - y2)) / denom
                l1 = ((y2 - y0) * (xx - x2) + (x0 - x2) * (yy - y2)) / denom
                l2 = 1.0 - l0 - l1
                mask = (l0 >= -1e-4) & (l1 >= -1e-4) & (l2 >= -1e-4)
                if not np.any(mask):
                    continue
                zz = l0 * z0 + l1 * z1 + l2 * z2
                upd = mask & (zz > zbuf[miny:maxy + 1, minx:maxx + 1])
                if not np.any(upd):
                    continue
                uu = l0 * uvs[0][0] + l1 * uvs[1][0] + l2 * uvs[2][0]
                vv = l0 * uvs[0][1] + l1 * uvs[1][1] + l2 * uvs[2][1]
                tx = np.clip((uu[upd] * tw).astype(np.int32), 0, tw - 1)
                ty = np.clip((vv[upd] * th).astype(np.int32), 0, th - 1)
                col = np.clip(tex[ty, tx].astype(np.float64) * shade, 0, 255).astype(np.uint8)
                sub = buf[miny:maxy + 1, minx:maxx + 1]
                sub[upd] = col
                subz = zbuf[miny:maxy + 1, minx:maxx + 1]
                subz[upd] = zz[upd]
    return Image.fromarray(buf, "RGB")


def resolve_model_textures(model: dict) -> dict[str, np.ndarray]:
    """Load every texture key in a Minecraft item model JSON (cropping animated strips to peak/first frame)."""
    raw = model.get("textures", {})
    loaded: dict[str, np.ndarray] = {}

    def load_ref(ref: str, depth: int = 0) -> np.ndarray:
        if depth > 6:
            return np.full((16, 16, 4), 255, dtype=np.uint8)
        if ref.startswith("#"):
            key = ref[1:]
            if key in loaded:
                return loaded[key]
            if key in raw:
                return load_ref(raw[key], depth + 1)
            return np.full((16, 16, 4), 255, dtype=np.uint8)
        # e.g. "solarion:item/sword_of_light"
        if ":" in ref:
            ns, path = ref.split(":", 1)
        else:
            ns, path = "minecraft", ref
        p = ROOT / f"src/main/resources/assets/{ns}/textures/{path}.png"
        if not p.exists():
            return np.full((16, 16, 4), (200, 0, 200, 255), dtype=np.uint8)
        im = Image.open(p).convert("RGBA")
        # Crop animated vertical strips (e.g. 32x256) to one frame
        if im.height > im.width and im.height % im.width == 0:
            frames = im.height // im.width
            fi = 2 if frames >= 3 else 0
            im = im.crop((0, fi * im.width, im.width, (fi + 1) * im.width))
        return np.array(im, dtype=np.uint8)

    for k, v in raw.items():
        if k == "particle":
            continue
        loaded[k] = load_ref(v)
    return loaded


def render_mc_firstperson_view(
    model: dict,
    tex_map: dict[str, np.ndarray],
    size: tuple[int, int] = (320, 180),
    override_fp: dict | None = None,
    bg=(36, 48, 66),
    fov_deg: float = 70.0,
) -> Image.Image:
    """True Minecraft 1.20.1 ItemInHandRenderer + ItemTransform.apply(leftHand=false) perspective view."""
    w, h = size
    buf = np.zeros((h, w, 3), dtype=np.uint8)
    buf[:, :] = bg
    # Subtle horizon sky/ground gradient hint for spatial readability
    horizon = int(h * 0.50)
    buf[:horizon, :] = (46, 60, 82)
    buf[horizon:, :] = (34, 42, 48)
    zbuf = np.full((h, w), 1e9, dtype=np.float64)  # positive distance = -z

    fp = override_fp if override_fp is not None else model["display"]["firstperson_righthand"]
    rot = fp.get("rotation", [0, 0, 0])
    trans = fp.get("translation", [0, 0, 0])
    sc = np.array(fp.get("scale", [1, 1, 1]), dtype=np.float64)

    rm = rot_mat(rot[0], rot[1], rot[2])
    t_vec = np.array(trans, dtype=np.float64) / 16.0
    hand_anchor = np.array([0.56, -0.52, -0.72], dtype=np.float64)
    tan_y = math.tan(math.radians(fov_deg * 0.5))
    tan_x = tan_y * (w / float(h))

    light = np.array([-0.38, 0.78, 0.50], dtype=np.float64)
    light /= np.linalg.norm(light)

    face_verts = {
        "north": ([(1, 1, 0), (0, 1, 0), (0, 0, 0), (1, 0, 0)], np.array([0.0, 0.0, -1.0])),
        "south": ([(0, 1, 1), (1, 1, 1), (1, 0, 1), (0, 0, 1)], np.array([0.0, 0.0, 1.0])),
        "west":  ([(0, 1, 0), (0, 1, 1), (0, 0, 1), (0, 0, 0)], np.array([-1.0, 0.0, 0.0])),
        "east":  ([(1, 1, 1), (1, 1, 0), (1, 0, 0), (1, 0, 1)], np.array([1.0, 0.0, 0.0])),
        "up":    ([(0, 1, 0), (1, 1, 0), (1, 1, 1), (0, 1, 1)], np.array([0.0, 1.0, 0.0])),
        "down":  ([(0, 0, 1), (1, 0, 1), (1, 0, 0), (0, 0, 0)], np.array([0.0, -1.0, 0.0])),
    }
    fallback_tex = next(iter(tex_map.values()), np.full((16, 16, 4), 255, dtype=np.uint8))

    for el in model.get("elements", []):
        x0, y0, z0 = el["from"]
        x1, y1, z1 = el["to"]
        rot_info = el.get("rotation")
        if rot_info:
            orig = np.array(rot_info["origin"], dtype=np.float64)
            ax, ang = rot_info["axis"], rot_info["angle"]
            el_rm = rot_mat(ang if ax == "x" else 0, ang if ax == "y" else 0, ang if ax == "z" else 0)
        else:
            orig = None
            el_rm = None
        unshaded = el.get("shade") is False or el.get("forge_data", {}).get("block_light", 0) >= 12
        for fname, fdata in el.get("faces", {}).items():
            funit, norm = face_verts[fname]
            pts = np.array([
                [x1 if ux else x0, y1 if uy else y0, z1 if uz else z0]
                for (ux, uy, uz) in funit
            ], dtype=np.float64)
            if el_rm is not None:
                pts = (pts - orig) @ el_rm.T + orig
                norm = el_rm @ norm
            # Exact Mojang ItemInHandRenderer -> ItemTransform.apply(leftHand=false) chain
            v = ((pts / 16.0) - 0.5) * sc
            v = v @ rm.T + t_vec + hand_anchor
            vn = (rm @ norm)
            # Clip faces behind near plane
            if np.any(v[:, 2] >= -0.05):
                continue
            # Camera-space back-face culling (view ray from origin to face center)
            fc = v.mean(axis=0)
            if float(np.dot(vn, -fc)) <= -0.01:
                continue
            shade = 1.0 if unshaded else (0.56 + 0.44 * max(0.0, float(np.dot(vn / max(1e-6, np.linalg.norm(vn)), light))))
            tex_ref = fdata.get("texture", "")
            tex_key = tex_ref[1:] if tex_ref.startswith("#") else tex_ref
            tex = tex_map.get(tex_key, fallback_tex)
            th, tw, _ = tex.shape
            uv = fdata.get("uv", [0, 0, 16, 16])
            u0, v0, u1, v1 = [c / 16.0 for c in uv]
            tri_uvs = [((u0, v0), (u1, v0), (u1, v1)), ((u0, v0), (u1, v1), (u0, v1))]

            depth = -v[:, 2]
            inv_z = 1.0 / depth
            sx = (v[:, 0] / (depth * tan_x) * 0.5 + 0.5) * w
            sy = (0.5 - v[:, 1] / (depth * tan_y) * 0.5) * h

            for idxs, uvs in (((0, 1, 2), tri_uvs[0]), ((0, 2, 3), tri_uvs[1])):
                i0, i1, i2 = idxs
                x0s, y0s, d0, iz0 = sx[i0], sy[i0], depth[i0], inv_z[i0]
                x1s, y1s, d1, iz1 = sx[i1], sy[i1], depth[i1], inv_z[i1]
                x2s, y2s, d2, iz2 = sx[i2], sy[i2], depth[i2], inv_z[i2]
                minx = max(0, int(math.floor(min(x0s, x1s, x2s))))
                maxx = min(w - 1, int(math.ceil(max(x0s, x1s, x2s))))
                miny = max(0, int(math.floor(min(y0s, y1s, y2s))))
                maxy = min(h - 1, int(math.ceil(max(y0s, y1s, y2s))))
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
                # Perspective-correct interpolation
                iz = l0 * iz0 + l1 * iz1 + l2 * iz2
                dd = 1.0 / np.maximum(iz, 1e-6)
                upd = mask & (dd < zbuf[miny:maxy + 1, minx:maxx + 1])
                if not np.any(upd):
                    continue
                uu = (l0 * uvs[0][0] * iz0 + l1 * uvs[1][0] * iz1 + l2 * uvs[2][0] * iz2) * dd
                vv = (l0 * uvs[0][1] * iz0 + l1 * uvs[1][1] * iz1 + l2 * uvs[2][1] * iz2) * dd
                tx = np.clip((uu[upd] * tw).astype(np.int32), 0, tw - 1)
                ty = np.clip((vv[upd] * th).astype(np.int32), 0, th - 1)
                samp = tex[ty, tx]
                opaque = samp[:, 3] > 20
                if not np.any(opaque):
                    continue
                col = np.clip(samp[:, :3].astype(np.float64) * shade, 0, 255).astype(np.uint8)
                sub = buf[miny:maxy + 1, minx:maxx + 1]
                subz = zbuf[miny:maxy + 1, minx:maxx + 1]
                # Apply only opaque texels
                ys_u, xs_u = np.nonzero(upd)
                ys_o, xs_o = ys_u[opaque], xs_u[opaque]
                sub[ys_o, xs_o] = col[opaque]
                subz[ys_o, xs_o] = dd[upd][opaque]

    img = Image.fromarray(buf, "RGB")
    dr = ImageDraw.Draw(img)
    # Subtle hotbar silhouette at bottom center
    hb_w = int(w * 0.42)
    hb_h = max(10, int(h * 0.085))
    hx0 = (w - hb_w) // 2
    hy0 = h - hb_h - 3
    dr.rectangle([hx0, hy0, hx0 + hb_w, hy0 + hb_h], outline=(110, 120, 138), width=1)
    # Subtle center crosshair
    cx, cy = w // 2, h // 2
    dr.line([(cx - 5, cy), (cx + 5, cy)], fill=(230, 236, 245), width=1)
    dr.line([(cx, cy - 5), (cx, cy + 5)], fill=(230, 236, 245), width=1)
    return img


def render_firstperson_comparison(blade_m, blade_a, blade_fx, ham_m, ham_a, ham_fx) -> None:
    try:
        font = ImageFont.truetype("C:/Windows/Fonts/meiryo.ttc", 14)
        font_sm = ImageFont.truetype("C:/Windows/Fonts/meiryo.ttc", 11)
    except Exception:
        font = ImageFont.load_default()
        font_sm = font

    pw, ph = 320, 180
    gap = 14
    cols = 4
    CW = 20 + cols * (pw + gap) - gap + 20
    CH = 780
    sheet = Image.new("RGB", (CW, CH), (16, 14, 22))
    dr = ImageDraw.Draw(sheet)
    dr.text((20, 12), "Minecraft 1.20.1 First-Person Perspective Comparison (FOV 70°, Hand Anchor +0.56/-0.52/-0.72)", fill=(255, 226, 146), font=font)

    def load_item(wid: str):
        m = json.loads((MODELS / f"{wid}.json").read_text(encoding="utf-8"))
        return m, resolve_model_textures(m)

    def paste_fp(img, col, y, title, border=(82, 56, 46)):
        x = 20 + col * (pw + gap)
        sheet.paste(img, (x, y))
        dr.rectangle([x - 1, y - 1, x + img.width, y + img.height], outline=border, width=1)
        dr.text((x + 4, y + img.height + 3), title, fill=(224, 218, 236), font=font_sm)

    # Row 1: Reference weapons
    dr.text((20, 44), "参考武器 (Reference — sword_of_light / dark_knight_sword / guapal_scythe / demon_lord_spear)", fill=(150, 218, 255), font=font)
    for col, (wid, label) in enumerate([
        ("sword_of_light", "光の剣 (ry=-98, tz=-4.4, s=0.56)"),
        ("dark_knight_sword", "黒騎士の剣 (ry=-98, tz=-4.4, s=0.56)"),
        ("guapal_scythe", "死神の鎌 (ry=-84, tz=-3.8, s=0.50)"),
        ("demon_lord_spear", "魔王の槍 (ry=86, tz=0.5, s=0.62)"),
    ]):
        m, tmap = load_item(wid)
        paste_fp(render_mc_firstperson_view(m, tmap, (pw, ph)), col, 70, label, border=(78, 128, 168))

    # Row 2: BEFORE (previous bad transforms)
    dr.text((20, 286), "改善前 (BEFORE)", fill=(255, 132, 132), font=font)
    blade_tmap = {"mat": np.array(blade_a.convert("RGBA")), "fx": np.array(blade_fx.crop((0, 64, 32, 96)).convert("RGBA"))}
    ham_tmap = {"mat": np.array(ham_a.convert("RGBA")), "fx": np.array(ham_fx.crop((0, 64, 32, 96)).convert("RGBA"))}
    rf_m, rf_tmap = load_item("red_flower_blade")

    paste_fp(render_mc_firstperson_view(blade_m, blade_tmap, (pw, ph),
             override_fp={"rotation": [-12, -34, 8], "translation": [2.2, 2.8, -2.4], "scale": [0.54, 0.54, 0.54]}),
             0, 312, "熔岩の刃 BEFORE (ry=-34, tz=-2.4)", border=(152, 68, 68))
    paste_fp(render_mc_firstperson_view(ham_m, ham_tmap, (pw, ph),
             override_fp={"rotation": [-12, -52, 8], "translation": [2.2, 2.2, -2.8], "scale": [0.50, 0.50, 0.50]}),
             1, 312, "熾火の大槌 BEFORE (ry=-52, tz=-2.8)", border=(152, 68, 68))
    paste_fp(render_mc_firstperson_view(rf_m, rf_tmap, (pw, ph),
             override_fp={"rotation": [0, -32, 12], "translation": [-0.25, 7, -2], "scale": [0.59, 0.59, 0.59]}),
             2, 312, "赤い花の剣 BEFORE (tx=-0.25, ty=7, ry=-32)", border=(152, 68, 68))

    # Row 3: AFTER (improved transforms)
    dr.text((20, 528), "改善後 (AFTER — 参考武器準拠)", fill=(138, 255, 168), font=font)
    for col, (m, tmap, name) in enumerate([
        (blade_m, blade_tmap, "熔岩の刃 AFTER"),
        (ham_m, ham_tmap, "熾火の大槌 AFTER"),
        (rf_m, rf_tmap, "赤い花の剣 AFTER"),
    ]):
        fp = m["display"]["firstperson_righthand"]
        r, t, s = fp["rotation"], fp["translation"], fp["scale"]
        paste_fp(render_mc_firstperson_view(m, tmap, (pw, ph)),
                 col, 554, f"{name} (r={r}, t={t}, s={s[0]})", border=(78, 168, 96))

    sheet.save(PREVIEWS / "firstperson_comparison_preview.png")


def render_previews(blade_m, blade_a, blade_fx, ham_m, ham_a, ham_fx) -> None:
    try:
        font = ImageFont.truetype("C:/Windows/Fonts/meiryo.ttc", 14)
        font_sm = ImageFont.truetype("C:/Windows/Fonts/meiryo.ttc", 11)
    except Exception:
        font = ImageFont.load_default()
        font_sm = font

    # --- Preview 1: Both 3D Weapons Studio Sheet ---
    W, H = 1280, 760
    sheet = Image.new("RGB", (W, H), (16, 14, 22))
    dr = ImageDraw.Draw(sheet)
    dr.text((20, 12), "Volcano Core Weapons — 3D Models & Views (Peak Pulse Frame F2)", fill=(255, 226, 146), font=font)

    def paste_panel(img, x, y, title, border=(82, 56, 46)):
        sheet.paste(img, (x, y))
        dr.rectangle([x - 1, y - 1, x + img.width, y + img.height], outline=border, width=1)
        dr.text((x + 4, y + img.height + 3), title, fill=(220, 214, 232), font=font_sm)

    rows = [
        ("熔岩の刃 (volcano_magma_blade)", blade_m, blade_a, blade_fx, 44, (8, -14, -44)),
        ("熾火の大槌 (volcano_greathammer)", ham_m, ham_a, ham_fx, 380, (10, -24, -40)),
    ]
    for label, m, a, fx, ry, gui_rot in rows:
        dr.text((20, ry), label, fill=(255, 168, 86), font=font)
        y = ry + 24
        paste_panel(render_model_view(m, a, fx, 2, (168, 250), (0, 0, 0), 5.6, (26, 22, 34)), 20, y, "Front (正面)")
        paste_panel(render_model_view(m, a, fx, 2, (168, 250), (0, 90, 0), 5.6, (26, 22, 34)), 200, y, "Side (側面)")
        paste_panel(render_model_view(m, a, fx, 2, (168, 250), (0, 180, 0), 5.6, (26, 22, 34)), 380, y, "Back (背面)")
        paste_panel(render_model_view(m, a, fx, 2, (168, 250), (14, -38, 0), 5.4, (26, 22, 34)), 560, y, "3/4 Hero (斜め)")
        # True Minecraft 1.20.1 16:9 1st-person perspective view (letterboxed cleanly inside 190x250 slot)
        tmap = {"mat": np.array(a.convert("RGBA")), "fx": np.array(fx.crop((0, 64, 32, 96)).convert("RGBA"))}
        fp_169 = render_mc_firstperson_view(m, tmap, (320, 180), fov_deg=70.0).resize((190, 107), Image.NEAREST)
        fp_img = Image.new("RGB", (190, 250), (18, 16, 26))
        fp_img.paste(fp_169, (0, (250 - 107) // 2))
        paste_panel(fp_img, 740, y, "1st-Person (MC 16:9実寸)")
        # GUI 4x + 1x slot + Ground + Far
        gui_bg = (52, 50, 62)
        gui_big = render_model_view(m, a, fx, 2, (132, 132), tuple(gui_rot), 2.9, gui_bg, (66, 68))
        paste_panel(gui_big, 944, y, "GUI (4x / インベントリ)")
        # 1x 16px inside slot frame + ground + far
        slot = Image.new("RGB", (60, 60), (40, 38, 48))
        sd = ImageDraw.Draw(slot)
        sd.rectangle([2, 2, 57, 57], fill=(139, 139, 139), outline=(55, 55, 55))
        g16 = render_model_view(m, a, fx, 2, (32, 32), tuple(gui_rot), 0.72, (139, 139, 139), (16, 17))
        slot.paste(g16, (14, 14))
        paste_panel(slot, 1090, y, "GUI 1x")
        far = render_model_view(m, a, fx, 2, (100, 100), (8, -22, 0), 1.35, (42, 48, 60), (50, 56))
        paste_panel(far, 1160, y, "Far (遠距離)")
        tp = m["display"]["thirdperson_righthand"]["rotation"]
        tp_img = render_model_view(m, a, fx, 2, (150, 104), (tp[0], tp[1], tp[2]), 2.2, (34, 38, 48), (75, 56))
        paste_panel(tp_img, 944, y + 150, "3rd-Person (三人称)")
        gr_img = render_model_view(m, a, fx, 2, (150, 104), (0, 20, 12), 2.1, (48, 40, 34), (75, 56))
        paste_panel(gr_img, 1108, y + 150, "Ground (地面)")

    sheet.save(PREVIEWS / "volcano_core_weapons_preview.png")

    # --- Preview 2: Abilities, 16-Sigil Eruption Layout, VFX & Multi-Ability UI ---
    AW, AH = 1280, 680
    ab = Image.new("RGB", (AW, AH), (16, 14, 22))
    ad = ImageDraw.Draw(ab)
    ad.text((20, 12), "Volcano Core Weapons — Abilities, Sigils (r=1.5 circle+square), VFX & Multi-Ability UI", fill=(255, 226, 146), font=font)

    # Panel A: Multi-Ability UI theme & icons (4x & 1x)
    ad.rectangle([20, 44, 410, 320], fill=(26, 22, 34), outline=(120, 82, 46))
    ad.text((32, 54), "Multi-Ability UI (volcano_magma_blade)", fill=(255, 198, 92), font=font)
    f_norm = Image.open(TEX_GUI / "volcano_blade.png").convert("RGBA")
    f_sel = Image.open(TEX_GUI / "volcano_blade_crown.png").convert("RGBA")
    ic_ar = Image.open(TEX_GUI / "arms_rain.png").convert("RGBA")
    ic_fg = Image.open(TEX_GUI / "forge_buff.png").convert("RGBA")
    ic_bf = Image.open(TEX_EFF / "forge_empower.png").convert("RGBA")

    def comp_slot(frame, icon, mult):
        sz = 40 * mult
        c = Image.new("RGBA", (sz, sz), (24, 18, 28, 255))
        fr_r = frame.resize((sz, sz), Image.NEAREST)
        ic_r = icon.resize((24 * mult, 24 * mult), Image.NEAREST)
        c.alpha_composite(fr_r)
        c.alpha_composite(ic_r, (8 * mult, 8 * mult))
        return c.convert("RGB")

    ab.paste(comp_slot(f_sel, ic_ar, 3), (44, 96))
    ad.text((40, 224), "アームズレイン (選択中)", fill=(255, 226, 168), font=font_sm)
    ab.paste(comp_slot(f_norm, ic_fg, 3), (192, 96))
    ad.text((206, 224), "フォージ", fill=(214, 206, 226), font=font_sm)
    # 1x actual size strip
    ab.paste(comp_slot(f_sel, ic_ar, 1), (44, 260))
    ab.paste(comp_slot(f_norm, ic_fg, 1), (92, 260))
    ab.paste(ic_bf.resize((36, 36), Image.NEAREST).convert("RGB"), (332, 130))
    ad.text((314, 174), "強化 (18×18)", fill=(255, 214, 118), font=font_sm)
    ad.text((150, 272), "← 1x 実寸 HUD 表示", fill=(180, 174, 196), font=font_sm)

    # Panel B: Arms Rain Concept (4 falling molten weapons + thin-line rotating sigil)
    ad.rectangle([430, 44, 840, 320], fill=(24, 18, 28), outline=(146, 72, 42))
    ad.text((442, 54), "アームズレイン (4本投擲 / 無敵貫通 / 炎上)", fill=(255, 168, 86), font=font)
    cx, cy = 635, 160
    # Thin-line double ring + square sigil
    ad.ellipse([cx - 58, cy - 18, cx + 58, cy + 18], outline=(255, 186, 76), width=2)
    ad.ellipse([cx - 42, cy - 12, cx + 42, cy + 12], outline=(255, 86, 48), width=1)
    ad.polygon([(cx - 44, cy), (cx, cy - 14), (cx + 44, cy), (cx, cy + 14)], outline=(255, 232, 138))
    # 4 mini molten swords aimed down-outward
    for dx, dy in ((-88, 18), (-32, 8), (32, 8), (88, 18)):
        mini = render_model_view(blade_m, blade_a, blade_fx, 2, (58, 72), (16, -24, 152 if dx > 0 else -152), 1.35, (24, 18, 28))
        ab.paste(mini, (cx + dx - 29, cy + dy - 18))
    ad.text((488, 284), "敵4体以上: 分散 / 1〜3体: 残りを照準最寄りへ集中", fill=(224, 210, 228), font=font_sm)

    # Panel C: Forge Buff Concept (golden-order sigil + upward sparks)
    ad.rectangle([860, 44, 1260, 320], fill=(24, 20, 30), outline=(176, 138, 62))
    ad.text((872, 54), "フォージ (秩序 / 12秒 攻撃+20%・防御+20%)", fill=(255, 234, 148), font=font)
    fcx, fcy = 1060, 198
    ad.ellipse([fcx - 74, fcy - 22, fcx + 74, fcy + 22], outline=(255, 226, 118), width=2)
    ad.polygon([(fcx - 54, fcy), (fcx, fcy - 17), (fcx + 54, fcy), (fcx, fcy + 17)], outline=(255, 250, 212))
    ad.polygon([(fcx - 38, fcy - 12), (fcx + 38, fcy - 12), (fcx + 38, fcy + 12), (fcx - 38, fcy + 12)], outline=(242, 168, 56))
    ab.paste(ic_bf.resize((54, 54), Image.NEAREST).convert("RGB"), (fcx - 27, fcy - 86))
    for ox, oy in ((-48, -42), (-26, -68), (28, -62), (48, -36), (0, -102)):
        ad.rectangle([fcx + ox - 3, fcy + oy - 3, fcx + ox + 3, fcy + oy + 3], fill=(255, 240, 152))

    # Panel D: Greathammer 16-Sigil Eruption Top-Down Layout (4 dirs x 4 chained)
    ad.rectangle([20, 340, 620, 656], fill=(20, 18, 26), outline=(146, 72, 42))
    ad.text((32, 350), "熾火の大槌 — 噴火 Top-Down 配置 (前後左右×4 = 計16個の半径1.5魔法陣)", fill=(255, 168, 86), font=font)
    ecx, ecy = 320, 496
    # Player marker at center
    ad.rectangle([ecx - 8, ecy - 8, ecx + 8, ecy + 8], fill=(112, 218, 255), outline=(255, 255, 255))
    ad.text((ecx - 4, ecy - 7), "P", fill=(16, 18, 28), font=font_sm)
    for ddx, ddy in ((0, -1), (0, 1), (-1, 0), (1, 0)):
        for step in range(1, 5):
            px = ecx + ddx * step * 27
            py = ecy + ddy * step * 27
            r = 11
            ad.ellipse([px - r, py - r, px + r, py + r], outline=(255, 168, 62), width=2)
            # Inner rotated square
            ad.polygon([(px - r + 2, py), (px, py - r + 2), (px + r - 2, py), (px, py + r - 2)], outline=(255, 242, 168))
            ad.rectangle([px - 2, py - 2, px + 2, py + 2], fill=(255, 76, 44))
    ad.text((40, 630), "間隔: 2.8b (仮置き) / 半径: 1.5b / 自然ダメージ8 + 炎上", fill=(214, 206, 224), font=font_sm)

    # Panel E: Eruption Side-View Pixel Flame Pillar + 3D Square/Circle Sigil
    ad.rectangle([640, 340, 1260, 656], fill=(20, 18, 26), outline=(146, 72, 42))
    ad.text((652, 350), "噴火サイドビュー — 立体薄線魔法陣 + 四角断面ピクセル炎柱（滑らかぼかし不使用）", fill=(255, 168, 86), font=font)
    for idx, sx in enumerate((760, 950, 1140)):
        by = 602
        # Multi-layer rotating thin-line circle + square base
        ad.ellipse([sx - 56, by - 14, sx + 56, by + 14], outline=(255, 122, 42), width=2)
        ad.polygon([(sx - 44, by), (sx, by - 12), (sx + 44, by), (sx, by + 12)], outline=(255, 226, 118))
        ad.ellipse([sx - 38, by - 20, sx + 38, by - 2], outline=(255, 246, 184), width=1)
        # Stepped pixel/square flame column (distinct heights to show pulsing eruption)
        h_col = (130, 185, 155)[idx]
        # Outer red-orange square segments
        ad.rectangle([sx - 24, by - h_col * 0.55, sx + 24, by - 6], fill=(224, 58, 36), outline=(255, 134, 48))
        ad.rectangle([sx - 16, by - h_col * 0.85, sx + 16, by - 10], fill=(255, 134, 42), outline=(255, 222, 92))
        ad.rectangle([sx - 8, by - h_col, sx + 8, by - 12], fill=(255, 238, 152))
        # Flying pixel ember cubes
        for ex, ey, esz, ec in (
            (-34, -h_col * 0.72, 4, (255, 122, 42)),
            (30, -h_col * 0.86, 5, (255, 212, 86)),
            (-18, -h_col - 18, 4, (255, 244, 178)),
            (22, -h_col - 8, 3, (238, 68, 42)),
        ):
            ad.rectangle([sx + ex, by + ey, sx + ex + esz, by + ey + esz], fill=ec)

    ab.save(PREVIEWS / "volcano_core_abilities_preview.png")


def main() -> None:
    blade_atlas = make_weapon_atlas("blade")
    blade_fx = make_core_anim_strip("blade")
    ham_atlas = make_weapon_atlas("hammer")
    ham_fx = make_core_anim_strip("hammer")

    blade_atlas.save(TEX_ITEM / "volcano_magma_blade.png")
    blade_fx.save(TEX_ITEM / "volcano_magma_blade_anim.png")
    write_mcmeta(TEX_ITEM / "volcano_magma_blade_anim.png.mcmeta", frametime=3)

    ham_atlas.save(TEX_ITEM / "volcano_greathammer.png")
    ham_fx.save(TEX_ITEM / "volcano_greathammer_anim.png")
    write_mcmeta(TEX_ITEM / "volcano_greathammer_anim.png.mcmeta", frametime=3)

    blade_model = build_magma_blade_model()
    ham_model = build_greathammer_model()

    (MODELS / "volcano_magma_blade.json").write_text(json.dumps(blade_model, indent=2) + "\n", encoding="utf-8")
    (MODELS / "volcano_greathammer.json").write_text(json.dumps(ham_model, indent=2) + "\n", encoding="utf-8")

    build_ui_sprites()
    render_previews(blade_model, blade_atlas, blade_fx, ham_model, ham_atlas, ham_fx)
    render_firstperson_comparison(blade_model, blade_atlas, blade_fx, ham_model, ham_atlas, ham_fx)

    print(f"volcano_magma_blade elements: {len(blade_model['elements'])}")
    print(f"volcano_greathammer elements: {len(ham_model['elements'])}")
    print(f"Previews saved to {PREVIEWS}")


if __name__ == "__main__":
    main()
