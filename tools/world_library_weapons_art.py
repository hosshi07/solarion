"""Generate art assets, JSON item models, and studio previews for:
  1. solarion:optimus_core (オプティマスコア) — 2D crisp 32x32 pixel-art clockwork core material
  2. solarion:zapinator    (ザピネーター)     — World Library 3D arcane rail-pistol + 64x64 atlas

Run from repo root: python tools/world_library_weapons_art.py
"""
from __future__ import annotations

import json
import math
from pathlib import Path
from typing import Any

import numpy as np
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[1]
MODEL_DIR = ROOT / "src/main/resources/assets/solarion/models/item"
TEX_DIR = ROOT / "src/main/resources/assets/solarion/textures/item"
ARTIFACT_DIR = Path(
    r"C:\Users\tossh\.gemini\antigravity\brain\29beaf00-80b7-43be-a113-d901612868be"
)
for d in (MODEL_DIR, TEX_DIR, ARTIFACT_DIR):
    d.mkdir(parents=True, exist_ok=True)


def hx(s: str, a: int = 255) -> tuple[int, int, int, int]:
    s = s.lstrip("#")
    return (int(s[0:2], 16), int(s[2:4], 16), int(s[4:6], 16), a)


def h2(x: int, y: int, seed: int = 0) -> float:
    n = (x * 374761393 + y * 668265263 + seed * 1442695041) & 0xFFFFFFFF
    n = ((n ^ (n >> 13)) * 1274126177) & 0xFFFFFFFF
    return ((n ^ (n >> 16)) & 0xFFFF) / 65535.0


# ---------------------------------------------------------------------------
# Shared World Library Palette (Ivory / Indigo-Obsidian / Gold / Walnut / Sky-Cyan)
# ---------------------------------------------------------------------------
OBS_0 = hx("#0c101d")
OBS_1 = hx("#171d32")
OBS_2 = hx("#252f4d")
OBS_3 = hx("#39466d")

GOLD_0 = hx("#754e13")
GOLD_1 = hx("#ae7c26")
GOLD_2 = hx("#e3b956")
GOLD_3 = hx("#ffe89c")

IVORY_0 = hx("#a89c86")
IVORY_1 = hx("#cdc2aa")
IVORY_2 = hx("#e8e0cc")
IVORY_3 = hx("#faf5e8")

WALNUT_0 = hx("#342014")
WALNUT_1 = hx("#523421")
WALNUT_2 = hx("#6e472e")
WALNUT_3 = hx("#8f6041")

CYAN_0 = hx("#167aa8")
CYAN_1 = hx("#3ec7f0")
CYAN_2 = hx("#8cf0ff")
CYAN_W = hx("#f2ffff")


# ---------------------------------------------------------------------------
# 1. Optimus Core (2D 32x32 Pixel-Art Icon)
# ---------------------------------------------------------------------------
def build_optimus_core() -> Image.Image:
    W = 32
    img = Image.new("RGBA", (W, W), (0, 0, 0, 0))
    px = img.load()
    cx, cy = 15.5, 15.5

    for y in range(W):
        for x in range(W):
            dx = x - cx
            dy = y - cy
            dist = math.hypot(dx, dy)
            ang = math.atan2(dy, dx)
            # 8 interlocking clockwork teeth around octagonal brass/obsidian housing
            tooth_wave = math.cos(ang * 8.0)
            oct_d = max(abs(dx), abs(dy), (abs(dx) + abs(dy)) * 0.72)
            # 4 diagonal cardinal lugs protrude slightly further
            lug_wave = math.cos((ang - math.pi * 0.25) * 4.0)

            r_outer = 12.6 + (1.7 if tooth_wave > 0.35 else 0.0) + (0.9 if lug_wave > 0.72 else 0.0)
            if oct_d > 14.3 and dist > r_outer:
                continue

            # Crisp dark outline
            if dist > r_outer - 1.05 or (oct_d > 13.3 and dist > r_outer - 1.1):
                px[x, y] = OBS_0
                continue

            # Recessed brass gear tooth ring (outer halo)
            if dist > 9.9:
                shade = (dx * -0.55 + dy * -0.65) / 14.0
                if tooth_wave > 0.35:
                    if shade > 0.18:
                        px[x, y] = GOLD_3
                    elif shade > -0.15:
                        px[x, y] = GOLD_2
                    elif shade > -0.45:
                        px[x, y] = GOLD_1
                    else:
                        px[x, y] = GOLD_0
                else:
                    # Alternating obsidian gear notches & cyan pin accents
                    if abs(math.sin(ang * 4.0)) < 0.16 and 10.6 < dist < 12.2:
                        px[x, y] = CYAN_2
                    elif shade > 0.15:
                        px[x, y] = OBS_3
                    else:
                        px[x, y] = OBS_1
                continue

            # Inner octagonal gilded bezel ring
            if dist > 7.7:
                bevel = (dx * -0.6 + dy * -0.7) / 10.0
                if 8.5 < dist < 9.3:
                    px[x, y] = GOLD_3 if bevel > 0.1 else GOLD_2 if bevel > -0.2 else GOLD_1
                elif dist <= 8.5:
                    px[x, y] = OBS_0
                else:
                    px[x, y] = GOLD_1 if bevel > 0 else GOLD_0
                continue

            # Recessed dark ring & tiny silver/gold crosshair prongs framing the crystal nucleus
            if dist > 6.2:
                cardinal = abs(dx) < 1.1 or abs(dy) < 1.1
                if cardinal:
                    px[x, y] = GOLD_3 if (dx + dy) < 0 else GOLD_1
                else:
                    px[x, y] = CYAN_0 if dist < 7.0 else OBS_1
                continue

            # Faceted luminous sky-cyan diamond power nucleus
            diamond_d = abs(dx) + abs(dy)
            if diamond_d < 2.2:
                px[x, y] = CYAN_W
            elif diamond_d < 4.2:
                px[x, y] = CYAN_2 if (dx < 0 and dy < 0) else CYAN_1
            elif dist < 6.2:
                px[x, y] = CYAN_1 if (dx + dy) < 1.0 else CYAN_0

    # Crisp specular sparkle pixels on upper-left lens & rim
    px[13, 13] = (255, 255, 255, 255)
    px[14, 12] = (255, 255, 255, 235)
    px[12, 14] = (232, 255, 255, 230)
    # 4 corner micro ivory-gold rivets on the housing
    for rx, ry in ((9, 9), (22, 9), (9, 22), (22, 22)):
        px[rx, ry] = GOLD_3 if rx + ry < 32 else GOLD_2
        px[rx, ry + 1] = OBS_0

    return img


def make_optimus_preview(icon: Image.Image) -> Image.Image:
    W, H = 560, 260
    canvas = Image.new("RGB", (W, H), (14, 18, 34))
    draw = ImageDraw.Draw(canvas)
    draw.text((16, 12), "Optimus Core (32x32 2D Item Icon)", fill=(228, 246, 255))

    # Left: crisp 5x enlarged icon on subtle grid backdrop
    big = icon.resize((160, 160), Image.Resampling.NEAREST)
    bx, by = 32, 52
    draw.rectangle([bx - 4, by - 4, bx + 164, by + 164], fill=(22, 27, 46), outline=(74, 92, 132))
    canvas.paste(big, (bx, by), big)
    draw.text((bx, 222), "5x Nearest (Pixel Crisp)", fill=(168, 198, 230))

    # Middle: dark inventory slot (3x)
    sx, sy = 250, 74
    draw.rectangle([sx - 10, sy - 10, sx + 106, sy + 106], fill=(56, 56, 62), outline=(145, 145, 155), width=2)
    mid = icon.resize((96, 96), Image.Resampling.NEAREST)
    canvas.paste(mid, (sx, sy), mid)
    draw.text((sx - 8, 192), "Inventory Slot (3x)", fill=(168, 198, 230))

    # Right: light & actual 1x/2x sizes
    rx, ry = 415, 74
    draw.rectangle([rx - 10, ry - 10, rx + 74, ry + 74], fill=(214, 210, 198), outline=(120, 114, 102), width=2)
    s2 = icon.resize((64, 64), Image.Resampling.NEAREST)
    canvas.paste(s2, (rx, ry), s2)
    draw.rectangle([rx - 10, ry + 92, rx + 26, ry + 128], fill=(32, 34, 44), outline=(110, 118, 136))
    canvas.paste(icon, (rx - 8, ry + 94), icon)
    draw.text((rx + 36, ry + 104), "1x (32px)", fill=(168, 198, 230))
    draw.text((rx - 8, 154), "Light BG (2x)", fill=(168, 198, 230))
    return canvas


# ---------------------------------------------------------------------------
# 2. Zapinator (64x64 Material Atlas + Detailed 3D Arcane Rail-Pistol)
# ---------------------------------------------------------------------------
# Atlas layout: 4x2 grid of 16x16 material tiles (MC UV coords in [0..16], each tile = 4x4 UV units!)
TILES = {
    "obsidian": (0, 0),    # (0,0)-(4,4)
    "gold":     (4, 0),    # (4,0)-(8,4)
    "ivory":    (8, 0),    # (8,0)-(12,4)
    "walnut":   (12, 0),   # (12,0)-(16,4)
    "cyan":     (0, 4),    # (0,4)-(4,8)   glowing plasma conduit & Optimus Core
    "lens":     (4, 4),    # (4,4)-(8,8)   optical scope sapphire-cyan glass
    "brass_rib":(8, 4),    # (8,4)-(12,8)  fluted gilded rail with dark recesses
    "core_win": (12, 4),   # (12,4)-(16,8) recessed Optimus Core chamber window
}


def build_zapinator_texture() -> Image.Image:
    S = 64
    img = Image.new("RGBA", (S, S), (0, 0, 0, 255))
    px = img.load()

    def fill_tile(name: str, fn):
        ux, vy = TILES[name]
        x0, y0 = ux * 4, vy * 4
        for dy in range(16):
            for dx in range(16):
                px[x0 + dx, y0 + dy] = fn(dx, dy)

    fill_tile("obsidian", lambda x, y: (
        GOLD_2 if (x == 0 or y == 0 or x == 15 or y == 15) and (x + y) % 3 == 0 else
        OBS_3 if (x == 1 or y == 1) else
        OBS_0 if (x == 14 or y == 14) else
        OBS_2 if h2(x, y, 11) > 0.62 else OBS_1 if h2(x, y, 11) > 0.18 else OBS_0
    ))
    fill_tile("gold", lambda x, y: (
        GOLD_3 if (y <= 1 or (x == 1 and y < 12)) else
        GOLD_0 if (y >= 14 or x == 15) else
        GOLD_2 if (y % 4 != 3 and h2(x, y, 19) > 0.25) else GOLD_1
    ))
    fill_tile("ivory", lambda x, y: (
        GOLD_1 if (x == 0 or x == 15 or y == 0 or y == 15) else
        IVORY_3 if (y <= 2 or (x <= 2 and y < 10)) else
        IVORY_0 if (y >= 13 or x >= 13) else
        IVORY_2 if h2(x, y, 23) > 0.35 else IVORY_1
    ))
    fill_tile("walnut", lambda x, y: (
        WALNUT_3 if (y % 5 == 0 and h2(x, y, 29) > 0.45) else
        WALNUT_0 if (x % 4 == 0 and y % 4 == 0) else
        WALNUT_2 if (x + y) % 3 == 0 else WALNUT_1
    ))
    fill_tile("cyan", lambda x, y: (
        CYAN_W if (5 <= x <= 10 and (y % 8 in (2, 3, 4))) else
        CYAN_2 if (3 <= x <= 12) else
        CYAN_1 if (1 <= x <= 14) else CYAN_0
    ))
    fill_tile("lens", lambda x, y: (
        (255, 255, 255, 255) if (3 <= x <= 5 and 3 <= y <= 5) else
        CYAN_2 if (math.hypot(x - 7.5, y - 7.5) < 4.5) else
        CYAN_1 if (math.hypot(x - 7.5, y - 7.5) < 6.4) else GOLD_2
    ))
    fill_tile("brass_rib", lambda x, y: (
        OBS_1 if (x % 4 == 0 and 2 <= y <= 13) else
        GOLD_3 if (y <= 2) else
        GOLD_0 if (y >= 13) else
        GOLD_2 if (x % 4 in (1, 2)) else GOLD_1
    ))
    # Core chamber window: dark octagonal frame + luminous cyan Optimus Core jewel inside
    def core_win(x, y):
        d = math.hypot(x - 7.5, y - 7.5)
        if x in (0, 15) or y in (0, 15):
            return GOLD_2 if (x + y) % 2 == 0 else GOLD_1
        if d > 6.2:
            return OBS_1
        if d > 5.0:
            return GOLD_3 if x + y < 15 else GOLD_1
        if abs(x - 7.5) + abs(y - 7.5) < 2.2:
            return CYAN_W
        if d < 3.5:
            return CYAN_2
        return CYAN_1
    fill_tile("core_win", core_win)
    return img


def tile_uv(name: str, pad: float = 0.08) -> list[float]:
    ux, vy = TILES[name]
    return [ux + pad, vy + pad, ux + 4 - pad, vy + 4 - pad]


def box_elem(frm, to, tile_map, rot=None, shade: bool = True) -> dict[str, Any]:
    faces = {}
    default_t = tile_map if isinstance(tile_map, str) else tile_map.get("all", "obsidian")
    for f in ("north", "south", "east", "west", "up", "down"):
        tname = default_t if isinstance(tile_map, str) else tile_map.get(f, default_t)
        faces[f] = {"uv": tile_uv(tname), "texture": "#tex"}
    el: dict[str, Any] = {"from": frm, "to": to, "shade": shade, "faces": faces}
    if rot is not None:
        el["rotation"] = rot
    return el


def build_zapinator_model() -> dict[str, Any]:
    # Oriented with muzzle facing -Z (Z=-7.0), grip at +Z (Z=12..15.5), centered at X=8.0
    els = [
        # --- Pistol Grip (Walnut + Brass Trigger Guard & Flush Pommel Cap, 112.5° handgun rake) ---
        box_elem([6.9, 1.8, 10.6], [9.1, 7.6, 13.4], "walnut",
                 rot={"origin": [8.0, 7.4, 11.4], "axis": "x", "angle": -22.5}),
        box_elem([6.7, 0.8, 10.3], [9.3, 2.0, 13.7], "gold",
                 rot={"origin": [8.0, 7.4, 11.4], "axis": "x", "angle": -22.5}),
        # Trigger guard & tiny brass trigger
        box_elem([7.45, 5.2, 6.2], [8.55, 5.8, 10.8], "gold"),
        box_elem([7.45, 5.8, 6.2], [8.55, 7.6, 6.9], "gold"),
        box_elem([7.7, 6.0, 8.7], [8.3, 7.8, 9.4], "gold",
                 rot={"origin": [8.0, 7.6, 9.0], "axis": "x", "angle": -22.5}),

        # --- Lower Obsidian & Ivory Receiver Body ---
        box_elem([6.5, 7.2, 3.6], [9.5, 10.4, 13.4],
                 {"all": "obsidian", "east": "ivory", "west": "ivory", "south": "gold"}),
        # Gilded rear grip shroud / thumb rest
        box_elem([6.8, 8.4, 13.0], [9.2, 10.8, 14.8], "gold"),
        box_elem([7.2, 8.8, 14.4], [8.8, 10.4, 15.2], "cyan", shade=False),

        # --- Visible Optimus Core Chamber Window (hero centerpiece!) ---
        box_elem([6.0, 7.4, 7.2], [10.0, 11.0, 11.2],
                 {"all": "gold", "east": "core_win", "west": "core_win"}),
        box_elem([6.7, 7.9, 7.7], [9.3, 10.5, 10.7], "cyan", shade=False),
        # Brass retaining collar rings fore & aft of the chamber
        box_elem([6.1, 7.3, 6.6], [9.9, 11.1, 7.3], "brass_rib"),
        box_elem([6.1, 7.3, 11.1], [9.9, 11.1, 11.8], "brass_rib"),

        # --- Upper Receiver Bridge & Ivory Library Spine ---
        box_elem([6.6, 10.4, 1.8], [9.4, 11.7, 12.6],
                 {"all": "obsidian", "up": "ivory"}),
        box_elem([6.2, 10.9, 2.2], [6.8, 11.8, 11.6], "gold"),
        box_elem([9.2, 10.9, 2.2], [9.8, 11.8, 11.6], "gold"),

        # --- Twin Arcane Accelerator Barrel Rails & Glowing Plasma Channel ---
        # Central glowing sky-cyan plasma conduit
        box_elem([7.35, 8.5, -5.2], [8.65, 9.8, 6.8], "cyan", shade=False),
        # Upper ivory-trimmed barrel rail
        box_elem([6.9, 10.0, -4.6], [9.1, 11.2, 6.6],
                 {"all": "obsidian", "up": "ivory", "east": "ivory", "west": "ivory"}),
        box_elem([7.1, 11.0, -4.2], [8.9, 11.4, 6.2], "gold"),
        # Lower gilded accelerator rail
        box_elem([7.0, 7.3, -4.4], [9.0, 8.3, 6.8],
                 {"all": "obsidian", "down": "gold", "east": "brass_rib", "west": "brass_rib"}),

        # --- 3 Brass Induction Collar Rings along barrel ---
        box_elem([6.6, 7.1, 2.4], [9.4, 11.4, 3.2], "brass_rib"),
        box_elem([6.7, 7.3, -0.4], [9.3, 11.2, 0.3], "brass_rib"),
        box_elem([6.8, 7.4, -3.2], [9.2, 11.0, -2.5], "gold"),

        # --- Tapered Ivory & Gold Muzzle Crown + 4 Clockwork Astrolabe Fins ---
        box_elem([6.9, 7.9, -6.2], [9.1, 10.5, -4.8], "ivory"),
        box_elem([7.25, 8.35, -7.0], [8.75, 10.05, -6.0], "cyan", shade=False),
        # 4 sleek projecting muzzle fins (up, down, left, right)
        box_elem([7.7, 10.4, -6.6], [8.3, 12.1, -3.4], "gold"),
        box_elem([7.7, 6.3, -6.4], [8.3, 7.9, -3.6], "gold"),
        box_elem([5.3, 8.85, -6.4], [6.9, 9.45, -3.6], "gold"),
        box_elem([9.1, 8.85, -6.4], [10.7, 9.45, -3.6], "gold"),

        # --- Compact Optical Zoom Scope / Brass Astrolabe Sight (Right-Click Zoom!) ---
        box_elem([7.55, 11.6, 6.2], [8.45, 12.5, 7.2], "gold"),
        box_elem([7.55, 11.6, 10.2], [8.45, 12.5, 11.2], "gold"),
        box_elem([7.05, 12.3, 4.4], [8.95, 14.0, 12.2],
                 {"all": "obsidian", "up": "gold"}),
        box_elem([6.85, 12.15, 4.0], [9.15, 14.15, 4.6], "gold"),
        box_elem([6.85, 12.15, 11.9], [9.15, 14.15, 12.5], "gold"),
        # Exposed glowing sapphire-cyan optical glass lenses at both ends of scope
        box_elem([7.2, 12.5, 3.92], [8.8, 13.8, 4.05], "lens", shade=False),
        box_elem([7.2, 12.5, 12.45], [8.8, 13.8, 12.58], "lens", shade=False),
    ]

    return {
        "parent": "minecraft:block/block",
        "textures": {
            "tex": "solarion:item/zapinator",
            "particle": "#tex",
        },
        "display": {
            "gui": {
                "rotation": [12, 148, 0],
                "translation": [0.4, -0.8, 0],
                "scale": [0.76, 0.76, 0.76],
            },
            "ground": {
                "rotation": [0, 0, 14],
                "translation": [0, 4.0, 0],
                "scale": [0.65, 0.65, 0.65],
            },
            "fixed": {
                "rotation": [0, -90, 0],
                "translation": [0, -0.5, 0],
                "scale": [0.85, 0.85, 0.85],
            },
            "firstperson_righthand": {
                "rotation": [0, 0, 0],
                "translation": [-1.2, 2.2, -1.5],
                "scale": [0.62, 0.62, 0.62],
            },
            "firstperson_lefthand": {
                "rotation": [0, 0, 0],
                "translation": [-1.2, 2.2, -1.5],
                "scale": [0.62, 0.62, 0.62],
            },
            "thirdperson_righthand": {
                "rotation": [0, 0, 0],
                "translation": [0, 2.4, -2.5],
                "scale": [0.68, 0.68, 0.68],
            },
            "thirdperson_lefthand": {
                "rotation": [0, 0, 0],
                "translation": [0, 2.4, -2.5],
                "scale": [0.68, 0.68, 0.68],
            },
        },
        "elements": els,
    }


# ---------------------------------------------------------------------------
# Lightweight Textured Z-Buffer Preview Renderer for MC Block Elements
# ---------------------------------------------------------------------------
def rot_axis(axis: str, deg: float) -> np.ndarray:
    r = math.radians(deg); c, s = math.cos(r), math.sin(r)
    if axis == "x":
        return np.array([[1, 0, 0], [0, c, -s], [0, s, c]], dtype=np.float64)
    if axis == "y":
        return np.array([[c, 0, s], [0, 1, 0], [-s, 0, c]], dtype=np.float64)
    return np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]], dtype=np.float64)


def elem_faces(el: dict[str, Any]):
    x0, y0, z0 = el["from"]
    x1, y1, z1 = el["to"]
    pts = [
        np.array([x0, y0, z0]), np.array([x1, y0, z0]), np.array([x1, y1, z0]), np.array([x0, y1, z0]),
        np.array([x0, y0, z1]), np.array([x1, y0, z1]), np.array([x1, y1, z1]), np.array([x0, y1, z1]),
    ]
    if "rotation" in el:
        rot = el["rotation"]
        orig = np.array(rot["origin"], dtype=np.float64)
        R = rot_axis(rot["axis"], rot["angle"])
        pts = [orig + R @ (p - orig) for p in pts]
    return [
        ("north", [pts[3], pts[2], pts[1], pts[0]], (0, 0, -1)),
        ("south", [pts[6], pts[7], pts[4], pts[5]], (0, 0, 1)),
        ("west",  [pts[7], pts[3], pts[0], pts[4]], (-1, 0, 0)),
        ("east",  [pts[2], pts[6], pts[5], pts[1]], (1, 0, 0)),
        ("up",    [pts[7], pts[6], pts[2], pts[3]], (0, 1, 0)),
        ("down",  [pts[0], pts[1], pts[5], pts[4]], (0, -1, 0)),
    ]


def raster_mc_quad(buf, zbuf, p2, z4, uv_rect, arr, shade):
    h, w = zbuf.shape
    xs = [p[0] for p in p2]; ys = [p[1] for p in p2]
    x0 = max(0, int(math.floor(min(xs)))); x1 = min(w - 1, int(math.ceil(max(xs))))
    y0 = max(0, int(math.floor(min(ys)))); y1 = min(h - 1, int(math.ceil(max(ys))))
    if x0 > x1 or y0 > y1:
        return
    S = arr.shape[0]
    u0, v0, u1, v1 = [c * (S / 16.0) for c in uv_rect]
    gx = np.arange(x0, x1 + 1, dtype=np.float64) + 0.5
    gy = np.arange(y0, y1 + 1, dtype=np.float64) + 0.5
    px_g, py_g = np.meshgrid(gx, gy)
    tris = [(0, 1, 2, (u0, v0), (u1, v0), (u1, v1)), (0, 2, 3, (u0, v0), (u1, v1), (u0, v1))]
    for i0, i1, i2, t0, t1, t2 in tris:
        ax, ay = p2[i0]; bx, by = p2[i1]; cx, cy = p2[i2]
        denom = (by - cy) * (ax - cx) + (cx - bx) * (ay - cy)
        if abs(denom) < 1e-6:
            continue
        w0 = ((by - cy) * (px_g - cx) + (cx - bx) * (py_g - cy)) / denom
        w1 = ((cy - ay) * (px_g - cx) + (ax - cx) * (py_g - cy)) / denom
        w2 = 1.0 - w0 - w1
        mask = (w0 >= -1e-4) & (w1 >= -1e-4) & (w2 >= -1e-4)
        if not np.any(mask):
            continue
        zv = w0 * z4[i0] + w1 * z4[i1] + w2 * z4[i2]
        sub_z = zbuf[y0:y1 + 1, x0:x1 + 1]
        vis = mask & (zv < sub_z)
        if not np.any(vis):
            continue
        tu = np.clip((w0[vis] * t0[0] + w1[vis] * t1[0] + w2[vis] * t2[0]), 0, S - 1).astype(np.int32)
        tv = np.clip((w0[vis] * t0[1] + w1[vis] * t1[1] + w2[vis] * t2[1]), 0, S - 1).astype(np.int32)
        col = np.clip(arr[tv, tu, :3].astype(np.float64) * shade, 0, 255).astype(np.uint8)
        sub_buf = buf[y0:y1 + 1, x0:x1 + 1]
        sub_buf[vis] = col
        sub_z[vis] = zv[vis]


def render_zapinator_view(model, arr, yaw, pitch, zoom, label, tgt=(8.0, 9.0, 4.2), size=(420, 320)):
    w, h = size
    buf = np.full((h, w, 3), (14, 18, 34), dtype=np.uint8)
    zbuf = np.full((h, w), 1e9, dtype=np.float64)
    cam = rot_axis("x", pitch) @ rot_axis("y", yaw)
    ld = np.array([-0.42, 0.72, -0.55]); ld /= np.linalg.norm(ld)
    tvec = np.array(tgt, dtype=np.float64)
    cx, cy = w * 0.5, h * 0.54
    for el in model["elements"]:
        shaded = el.get("shade", True)
        for fn, wpts, nrm in elem_faces(el):
            uv = el["faces"][fn]["uv"]
            cpts = [cam @ (p - tvec) for p in wpts]
            wn = np.array(nrm, dtype=np.float64)
            if "rotation" in el:
                wn = rot_axis(el["rotation"]["axis"], el["rotation"]["angle"]) @ wn
            shade = 1.0 if not shaded else (0.62 + 0.38 * max(0.0, float(np.dot(wn, ld)) * 0.65 + abs(float(np.dot(wn, ld))) * 0.35))
            p2 = [(cx + p[0] * zoom, cy - p[1] * zoom) for p in cpts]
            z4 = [p[2] for p in cpts]
            raster_mc_quad(buf, zbuf, p2, z4, uv, arr, shade)
    im = Image.fromarray(buf, "RGB")
    dr = ImageDraw.Draw(im)
    dr.rectangle([6, 6, len(label) * 7 + 16, 26], fill=(10, 12, 26))
    dr.text((12, 10), label, fill=(228, 246, 255))
    return im


def main() -> None:
    # 1. Optimus Core
    opt_img = build_optimus_core()
    opt_img.save(TEX_DIR / "optimus_core.png")
    (MODEL_DIR / "optimus_core.json").write_text(json.dumps({
        "parent": "minecraft:item/generated",
        "textures": {"layer0": "solarion:item/optimus_core"},
    }, indent=2), encoding="utf-8")
    make_optimus_preview(opt_img).save(ARTIFACT_DIR / "optimus_core_preview.png")

    # 2. Zapinator
    zap_tex = build_zapinator_texture()
    zap_tex.save(TEX_DIR / "zapinator.png")
    zap_model = build_zapinator_model()
    (MODEL_DIR / "zapinator.json").write_text(json.dumps(zap_model, indent=2), encoding="utf-8")

    arr = np.array(zap_tex.convert("RGBA"))
    sheet = Image.new("RGB", (1284, 656), (8, 11, 24))
    specs = [
        ("Side Profile (-X/+Z)", 90, 4, 15.0, (8.0, 8.6, 4.2)),
        ("3/4 Hero Iso", 132, -16, 15.5, (8.0, 8.8, 4.2)),
        ("Muzzle Front (-Z)", 0, -6, 22.0, (8.0, 9.5, 0.0)),
        ("First-Person Aim", -168, -10, 19.0, (8.0, 11.2, 6.0)),
        ("Top Optical Sight", 118, -56, 14.5, (8.0, 10.5, 4.2)),
        ("Rear Core Chamber", -148, -12, 18.0, (8.0, 9.8, 8.2)),
    ]
    for i, (lbl, yaw, pitch, zm, tgt) in enumerate(specs):
        v = render_zapinator_view(zap_model, arr, yaw, pitch, zm, lbl, tgt=tgt)
        sheet.paste(v, ((i % 3) * 426 + 4, (i // 3) * 326 + 4))
    sheet.save(ARTIFACT_DIR / "zapinator_views.png")
    print("Generated optimus_core & zapinator assets and studio previews!")


if __name__ == "__main__":
    main()
