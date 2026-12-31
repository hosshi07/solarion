"""Generate GeckoLib 4 assets and studio previews for Flower Guardian (solarion:flower_guardian):
  - src/main/resources/assets/solarion/geo/flower_guardian.geo.json
  - src/main/resources/assets/solarion/textures/entity/flower_guardian_gecko.png
  - src/main/resources/assets/solarion/textures/entity/flower_guardian_gecko_glow.png
  - src/main/resources/assets/solarion/animations/flower_guardian.animation.json
  - scratch/flower_guardian_gecko_views.png
  - scratch/flower_guardian_gecko_poses.png

Run from repo root: python tools/flower_guardian_geckolib_art.py
"""
from __future__ import annotations

import json
import math
from pathlib import Path
from typing import Any

import numpy as np
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parents[1]
GEO_PATH = ROOT / "src/main/resources/assets/solarion/geo/flower_guardian.geo.json"
ANIM_PATH = ROOT / "src/main/resources/assets/solarion/animations/flower_guardian.animation.json"
TEX_PATH = ROOT / "src/main/resources/assets/solarion/textures/entity/flower_guardian_gecko.png"
GLOW_PATH = ROOT / "src/main/resources/assets/solarion/textures/entity/flower_guardian_gecko_glow.png"

PREVIEW_DIR = Path(
    r"C:\Users\tossh\.gemini\antigravity\brain\29beaf00-80b7-43be-a113-d901612868be\scratch"
)
PREVIEW_DIR.mkdir(parents=True, exist_ok=True)

ATLAS_W, ATLAS_H = 256, 256
TWO_PI = math.pi * 2.0


def r4(v: float) -> float:
    return round(float(v), 4)


def r3(v: float) -> float:
    return round(float(v), 3)


def clamp01(t: float) -> float:
    return max(0.0, min(1.0, t))


def smooth(t: float) -> float:
    t = clamp01(t)
    return t * t * (3.0 - 2.0 * t)


def sin_w(t: float, period: float, phase_s: float = 0.0) -> float:
    return math.sin(TWO_PI * (t - phase_s) / period)


# ---------------------------------------------------------------------------
# Color helpers (discrete pixel-art palettes)
# ---------------------------------------------------------------------------
def hex_rgba(h: str, a: int = 255) -> tuple[int, int, int, int]:
    h = h.lstrip("#")
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a)


def mix(c1: tuple[int, int, int, int], c2: tuple[int, int, int, int], t: float) -> tuple[int, int, int, int]:
    t = clamp01(t)
    return tuple(int(round(c1[i] + (c2[i] - c1[i]) * t)) for i in range(4))  # type: ignore[return-value]


def hash2(x: int, y: int, seed: int = 0) -> float:
    n = (x * 374761393 + y * 668265263 + seed * 1442695041) & 0xFFFFFFFF
    n = ((n ^ (n >> 13)) * 1274126177) & 0xFFFFFFFF
    n = n ^ (n >> 16)
    return (n & 0xFFFF) / 65535.0


def box_uv_rects(u: int, v: int, w: int, h: int, d: int) -> dict[str, tuple[int, int, int, int]]:
    """Standard Bedrock box UV face rectangles (x, y, width, height)."""
    return {
        "east": (u, v + d, d, h),
        "north": (u + d, v + d, w, h),
        "west": (u + d + w, v + d, d, h),
        "south": (u + 2 * d + w, v + d, w, h),
        "up": (u + d, v, w, d),
        "down": (u + d + w, v, w, d),
    }


def paint_rect(
    img: Image.Image,
    rect: tuple[int, int, int, int],
    fn,
) -> None:
    x0, y0, rw, rh = rect
    if rw <= 0 or rh <= 0:
        return
    px = img.load()
    for py in range(rh):
        for pxx in range(rw):
            u = pxx / max(1, rw - 1) if rw > 1 else 0.5
            v = py / max(1, rh - 1) if rh > 1 else 0.5
            c = fn(pxx, py, rw, rh, u, v)
            if c is not None and 0 <= x0 + pxx < ATLAS_W and 0 <= y0 + py < ATLAS_H:
                px[x0 + pxx, y0 + py] = c


def paint_box(img: Image.Image, u: int, v: int, w: int, h: int, d: int, fn_by_face) -> None:
    rects = box_uv_rects(u, v, w, h, d)
    for face, r in rects.items():
        paint_rect(img, r, lambda px, py, rw, rh, uu, vv, f=face: fn_by_face(f, px, py, rw, rh, uu, vv))


# ---------------------------------------------------------------------------
# Palettes (rich meadow guardian: deep bark-emerald stem, sunlit rose-crimson petals, ivory-gold crown)
# ---------------------------------------------------------------------------
STEM_DARK = hex_rgba("#1e3522")
STEM_MID = hex_rgba("#2f5532")
STEM_LIGHT = hex_rgba("#4d7c45")
STEM_RIM = hex_rgba("#76a85c")
MOSS = hex_rgba("#64964c")
ROOT_DARK = hex_rgba("#382b22")
ROOT_MID = hex_rgba("#513d2e")

LEAF_SHADOW = hex_rgba("#1a3e28")
LEAF_DARK = hex_rgba("#265d36")
LEAF_MID = hex_rgba("#3c8446")
LEAF_LIGHT = hex_rgba("#66ab54")
LEAF_TIP = hex_rgba("#9dd16d")
LEAF_VEIN = hex_rgba("#8bc263")

CROWN_SHADOW = hex_rgba("#b88d5c")
CROWN_MID = hex_rgba("#e2c28b")
CROWN_LIGHT = hex_rgba("#f5e1b6")
CROWN_CREAM = hex_rgba("#fff3d4")
CROWN_GOLD = hex_rgba("#e09c38")
CROWN_AMBER = hex_rgba("#f8c852")
CALYX_DARK = hex_rgba("#28552f")
CALYX_LIGHT = hex_rgba("#4f9147")
EYE_CORE = hex_rgba("#fff6a8")
EYE_IRIS = hex_rgba("#ffd23f")
EYE_SOCKET = hex_rgba("#3d221c")
EYE_BROW = hex_rgba("#6b4428")
BLUSH = hex_rgba("#d97268")

PETAL_BASE = hex_rgba("#6e1427")
PETAL_DARK = hex_rgba("#9e1c36")
PETAL_MID = hex_rgba("#d6314c")
PETAL_LIGHT = hex_rgba("#f15c6e")
PETAL_TIP = hex_rgba("#ff9ca3")
PETAL_VEIN = hex_rgba("#b8243e")
PETAL_GLOW = hex_rgba("#ff828e")

PETAL_IN_BASE = hex_rgba("#851b32")
PETAL_IN_DARK = hex_rgba("#bf2646")
PETAL_IN_MID = hex_rgba("#eb4660")
PETAL_IN_LIGHT = hex_rgba("#ff7a85")
PETAL_IN_TIP = hex_rgba("#ffc7c2")

THORN_DARK = hex_rgba("#3a221d")
THORN_MID = hex_rgba("#5c362c")
THORN_TIP = hex_rgba("#8a5846")


def stem_tex(face: str, px: int, py: int, rw: int, rh: int, u: float, v: float, seed: int = 1):
    if face in ("up", "down"):
        cx, cy = (u - 0.5) * 2, (v - 0.5) * 2
        r = math.hypot(cx, cy)
        return STEM_DARK if r < 0.35 else STEM_MID if r < 0.7 else STEM_LIGHT
    # Vertical fibrous bark ridges with mossy flecks
    ridge = math.sin(px * 0.9 + seed) * 0.5 + 0.5
    n = hash2(px, py // 2, seed)
    shade = 0.0
    if v > 0.75:
        shade -= 0.25  # ground contact shadow
    if v < 0.22:
        shade += 0.15  # near crown warmth
    if face == "north":
        shade += 0.08
    elif face == "south":
        shade -= 0.08
    val = ridge * 0.5 + n * 0.35 + shade
    if v > 0.82 and n > 0.4:
        return ROOT_DARK if n < 0.7 else ROOT_MID
    if val < 0.28:
        return STEM_DARK
    if val < 0.56:
        return STEM_MID
    if val < 0.80:
        return STEM_LIGHT if (px + py) % 5 != 0 else MOSS
    return STEM_RIM


def root_tex(face: str, px: int, py: int, rw: int, rh: int, u: float, v: float, seed: int = 7):
    n = hash2(px, py, seed)
    if face == "down":
        return ROOT_DARK
    if v > 0.62:
        return ROOT_DARK if n < 0.5 else ROOT_MID
    if face == "up" or v < 0.22:
        return MOSS if n > 0.45 else STEM_LIGHT
    return STEM_DARK if n < 0.35 else STEM_MID if n < 0.75 else ROOT_MID


def leaf_tex(face: str, px: int, py: int, rw: int, rh: int, u: float, v: float, outer: bool = True):
    n = hash2(px, py, 19 if outer else 31)
    edge = min(u, 1.0 - u, v, 1.0 - v)
    if face in ("up", "down"):
        cx = abs(u - 0.5) * 2.0
        # Midrib and angled diagonal veins
        midrib = cx < (0.14 if face == "up" else 0.18)
        vein = abs(((v * 4.2 + cx * 2.1) % 1.0) - 0.5) < 0.09 and cx > 0.12
        if v > 0.84:
            return LEAF_TIP if n > 0.25 else LEAF_LIGHT
        if midrib:
            return LEAF_VEIN if face == "up" else LEAF_DARK
        if vein:
            return LEAF_LIGHT if face == "up" else LEAF_SHADOW
        if edge < 0.12:
            return LEAF_DARK if face == "up" else LEAF_SHADOW
        if v > 0.55:
            return LEAF_LIGHT if n > 0.35 else LEAF_MID
        return LEAF_MID if n > 0.32 else LEAF_DARK
    # Side edges
    return LEAF_LIGHT if (face in ("north", "south") and v < 0.35) else LEAF_DARK if n < 0.6 else LEAF_SHADOW


def crown_face_tex(face: str, px: int, py: int, rw: int, rh: int, u: float, v: float):
    n = hash2(px, py, 51)
    if face == "down":
        return CALYX_DARK if math.hypot(u - 0.5, v - 0.5) < 0.45 else CROWN_SHADOW
    if face == "up":
        # Golden pollen cap swirl
        r = math.hypot(u - 0.5, v - 0.5)
        if r < 0.18:
            return CROWN_AMBER
        if r < 0.33:
            return CROWN_GOLD if n > 0.3 else CROWN_AMBER
        if r < 0.46:
            return CROWN_CREAM if n > 0.35 else CROWN_LIGHT
        return CROWN_MID
    if face == "north":
        # Front face: serene radiant guardian visage
        dist = math.hypot((u - 0.5) * 1.1, (v - 0.52) * 1.1)
        if dist > 0.58:
            return CROWN_SHADOW
        # Subtle petal frame near border
        if dist > 0.48:
            return CROWN_MID if n > 0.35 else CROWN_SHADOW
        # Rosy cheek accents
        if (abs(u - 0.25) < 0.11 or abs(u - 0.75) < 0.11) and abs(v - 0.62) < 0.08:
            return mix(CROWN_LIGHT, BLUSH, 0.55)
        # Warm golden forehead mark
        if abs(u - 0.5) < 0.08 and 0.16 <= v <= 0.30:
            return CROWN_AMBER if abs(u - 0.5) < 0.04 else CROWN_GOLD
        # Soft brow lines
        if (0.20 <= u <= 0.38 or 0.62 <= u <= 0.80) and 0.34 <= v <= 0.39:
            return EYE_BROW
        # Delicate serene smile/mark
        if 0.40 <= u <= 0.60 and 0.72 <= v <= 0.77:
            return EYE_SOCKET if abs(u - 0.5) < 0.07 else EYE_BROW
        return CROWN_CREAM if (dist < 0.34 and n > 0.4) else CROWN_LIGHT
    # Sides / back
    if v > 0.80:
        return CALYX_DARK if (px % 2 == 0) else CALYX_LIGHT
    if v < 0.22:
        return CROWN_GOLD if (px + py) % 3 == 0 else CROWN_LIGHT
    return CROWN_MID if n < 0.65 else CROWN_SHADOW


def petal_tex(face: str, px: int, py: int, rw: int, rh: int, u: float, v: float, inner: bool = False):
    n = hash2(px, py, 73 if inner else 61)
    if inner:
        base, dark, mid, light, tip = PETAL_IN_BASE, PETAL_IN_DARK, PETAL_IN_MID, PETAL_IN_LIGHT, PETAL_IN_TIP
    else:
        base, dark, mid, light, tip = PETAL_BASE, PETAL_DARK, PETAL_MID, PETAL_LIGHT, PETAL_TIP

    if face in ("north", "south"):
        # v=0 is top (tip), v=1 is bottom (base attached to crown)
        center = abs(u - 0.5) * 2.0
        vein = abs(((center * 2.8 - v * 0.5) % 1.0) - 0.5) < 0.075 and v > 0.25 and v < 0.88
        if v > 0.80:
            return base if n < 0.7 else dark
        if v < 0.14:
            return tip if n > 0.2 else light
        if v < 0.32:
            return light if center < 0.72 else mid
        if vein and face == "north":
            return PETAL_GLOW if inner else PETAL_VEIN
        if center > 0.78:
            return dark if v > 0.45 else mid
        if center < 0.20 and face == "north" and v < 0.70:
            return light if n > 0.4 else mid
        return mid if n > 0.28 else dark
    # Edges
    if face == "up":
        return tip
    if face == "down":
        return base
    return dark if v > 0.5 else mid


def thorn_tex(face: str, px: int, py: int, rw: int, rh: int, u: float, v: float):
    if v < 0.35:
        return THORN_TIP
    return THORN_MID if hash2(px, py, 97) > 0.4 else THORN_DARK


# ---------------------------------------------------------------------------
# Build Atlas + Glow Atlas + Geometry JSON
# ---------------------------------------------------------------------------
def build_assets() -> tuple[dict[str, Any], Image.Image, Image.Image]:
    tex = Image.new("RGBA", (ATLAS_W, ATLAS_H), (0, 0, 0, 0))
    glow = Image.new("RGBA", (ATLAS_W, ATLAS_H), (0, 0, 0, 0))

    # --- UV tile slots (carefully non-overlapping inside 256x256) ---
    # Row 0 (y=0..63): Stem segments & root buttresses
    UV_STEM_LOW = (0, 0)       # 12x24x12 -> w=48, h=36
    UV_STEM_MID = (52, 0)      # 10x20x10 -> w=40, h=30
    UV_STEM_UP = (96, 0)       # 8x18x8   -> w=32, h=26
    UV_ROOT_BASE = (132, 0)    # 18x10x18 -> w=72, h=28
    UV_THORN = (208, 0)        # 4x4x6    -> w=20, h=10
    UV_STEM_RING = (208, 14)   # 14x4x14  -> w=56? wait keep within 256!
    # Move UV_STEM_RING safely:
    UV_STEM_RING = (132, 32)   # 14x4x14  -> w=56, h=18 (x=132..188, y=32..50)
    UV_CALYX = (0, 40)         # 16x6x16  -> w=64, h=22 (x=0..64, y=40..62)
    UV_ROOT_CLAW = (68, 40)    # 6x7x10   -> w=32, h=17 (x=68..100, y=40..57)

    # Row 1 (y=68..132): Crown & Face & Eyes & Crest
    UV_CROWN = (0, 68)         # 24x24x14 -> w=76, h=38 (x=0..76, y=68..106)
    UV_FACE_PLATE = (80, 68)   # 20x20x4  -> w=48, h=24 (x=80..128, y=68..92)
    UV_EYE = (132, 68)         # 4x7x2    -> w=12, h=9
    UV_EYE_GLINT = (148, 68)   # 2x4x1    -> w=6, h=5
    UV_CREST = (160, 68)       # 12x5x10  -> w=44, h=15 (x=160..204, y=68..83)
    UV_CREST_GEM = (208, 68)   # 6x6x6    -> w=24, h=12 (x=208..232, y=68..80)
    UV_COLLAR_TIP = (80, 96)   # 8x6x8    -> w=32, h=14 (x=80..112, y=96..110)

    # Row 2 (y=118..178): Leaves (outer broad & inner arched)
    UV_LEAF_BASE = (0, 118)      # 10x4x16 -> w=52, h=20 (x=0..52, y=118..138)
    UV_LEAF_MID = (56, 118)      # 8x4x12  -> w=40, h=16 (x=56..96, y=118..134)
    UV_LEAF_TIP = (100, 118)     # 5x3x8   -> w=26, h=11 (x=100..126, y=118..129)
    UV_LEAF_IN_BASE = (132, 118) # 8x3x13  -> w=42, h=16 (x=132..174, y=118..134)
    UV_LEAF_IN_TIP = (178, 118)  # 5x3x9   -> w=28, h=12 (x=178..206, y=118..130)

    # Row 3 (y=148..250): Petals (outer crimson & inner rose-crimson) — fuller rounded-diamond bloom silhouette
    UV_PET_OUT_BASE = (0, 152)   # 10x11x4 -> w=28, h=15
    UV_PET_OUT_MID = (34, 152)   # 12x13x4 -> w=32, h=17
    UV_PET_OUT_TIP = (72, 152)   # 8x8x3   -> w=22, h=11
    UV_PET_OUT_RIB = (98, 152)   # 2x14x2  -> w=8, h=16

    UV_PET_IN_BASE = (114, 152)  # 9x10x4  -> w=26, h=14
    UV_PET_IN_MID = (146, 152)   # 10x11x3 -> w=26, h=14
    UV_PET_IN_TIP = (176, 152)   # 6x7x2   -> w=16, h=9
    UV_PET_IN_RIB = (196, 152)   # 2x11x2  -> w=8, h=13

    # Paint all base texture tiles
    paint_box(tex, *UV_STEM_LOW, 12, 24, 12, lambda f, px, py, rw, rh, u, v: stem_tex(f, px, py, rw, rh, u, v, 1))
    paint_box(tex, *UV_STEM_MID, 10, 20, 10, lambda f, px, py, rw, rh, u, v: stem_tex(f, px, py, rw, rh, u, v, 2))
    paint_box(tex, *UV_STEM_UP, 8, 18, 8, lambda f, px, py, rw, rh, u, v: stem_tex(f, px, py, rw, rh, u, v, 3))
    paint_box(tex, *UV_ROOT_BASE, 18, 10, 18, lambda f, px, py, rw, rh, u, v: root_tex(f, px, py, rw, rh, u, v, 5))
    paint_box(tex, *UV_ROOT_CLAW, 6, 7, 10, lambda f, px, py, rw, rh, u, v: root_tex(f, px, py, rw, rh, u, v, 9))
    paint_box(tex, *UV_STEM_RING, 14, 4, 14, lambda f, px, py, rw, rh, u, v: CALYX_LIGHT if (f in ("up", "north") and (px % 3 != 0)) else CALYX_DARK)
    paint_box(tex, *UV_THORN, 4, 4, 6, thorn_tex)
    paint_box(tex, *UV_CALYX, 16, 6, 16, lambda f, px, py, rw, rh, u, v: CALYX_LIGHT if (f == "up" or (v < 0.45 and hash2(px, py, 13) > 0.3)) else CALYX_DARK)
    paint_box(tex, *UV_COLLAR_TIP, 8, 6, 8, lambda f, px, py, rw, rh, u, v: LEAF_TIP if v < 0.25 else LEAF_LIGHT if v < 0.6 else CALYX_DARK)

    paint_box(tex, *UV_CROWN, 24, 24, 14, crown_face_tex)
    paint_box(tex, *UV_FACE_PLATE, 20, 20, 4, crown_face_tex)
    paint_box(tex, *UV_EYE, 4, 7, 2, lambda f, px, py, rw, rh, u, v: (
        EYE_CORE if (f == "north" and 1 <= px <= 2 and 1 <= py <= 4)
        else EYE_IRIS if f == "north" and py < 6
        else EYE_SOCKET
    ))
    paint_box(tex, *UV_EYE_GLINT, 2, 4, 1, lambda f, px, py, rw, rh, u, v: EYE_CORE if py < 2 else EYE_IRIS)
    paint_box(tex, *UV_CREST, 12, 5, 10, lambda f, px, py, rw, rh, u, v: CROWN_AMBER if (f == "up" or v < 0.4) else CROWN_GOLD)
    paint_box(tex, *UV_CREST_GEM, 6, 6, 6, lambda f, px, py, rw, rh, u, v: EYE_CORE if (1 <= px <= 4 and 1 <= py <= 4) else CROWN_AMBER)

    paint_box(tex, *UV_LEAF_BASE, 10, 4, 16, lambda f, px, py, rw, rh, u, v: leaf_tex(f, px, py, rw, rh, u, v, True))
    paint_box(tex, *UV_LEAF_MID, 8, 4, 12, lambda f, px, py, rw, rh, u, v: leaf_tex(f, px, py, rw, rh, u, v, True))
    paint_box(tex, *UV_LEAF_TIP, 5, 3, 8, lambda f, px, py, rw, rh, u, v: leaf_tex(f, px, py, rw, rh, u, v, True))
    paint_box(tex, *UV_LEAF_IN_BASE, 8, 3, 13, lambda f, px, py, rw, rh, u, v: leaf_tex(f, px, py, rw, rh, u, v, False))
    paint_box(tex, *UV_LEAF_IN_TIP, 5, 3, 9, lambda f, px, py, rw, rh, u, v: leaf_tex(f, px, py, rw, rh, u, v, False))

    paint_box(tex, *UV_PET_OUT_BASE, 10, 11, 4, lambda f, px, py, rw, rh, u, v: petal_tex(f, px, py, rw, rh, u, v, False))
    paint_box(tex, *UV_PET_OUT_MID, 12, 13, 4, lambda f, px, py, rw, rh, u, v: petal_tex(f, px, py, rw, rh, u, v, False))
    paint_box(tex, *UV_PET_OUT_TIP, 8, 8, 3, lambda f, px, py, rw, rh, u, v: petal_tex(f, px, py, rw, rh, u, v, False))
    paint_box(tex, *UV_PET_OUT_RIB, 2, 14, 2, lambda f, px, py, rw, rh, u, v: PETAL_GLOW if v < 0.55 else PETAL_LIGHT)

    paint_box(tex, *UV_PET_IN_BASE, 9, 10, 4, lambda f, px, py, rw, rh, u, v: petal_tex(f, px, py, rw, rh, u, v, True))
    paint_box(tex, *UV_PET_IN_MID, 10, 11, 3, lambda f, px, py, rw, rh, u, v: petal_tex(f, px, py, rw, rh, u, v, True))
    paint_box(tex, *UV_PET_IN_TIP, 6, 7, 2, lambda f, px, py, rw, rh, u, v: petal_tex(f, px, py, rw, rh, u, v, True))
    paint_box(tex, *UV_PET_IN_RIB, 2, 11, 2, lambda f, px, py, rw, rh, u, v: PETAL_IN_TIP if v < 0.5 else PETAL_GLOW)

    # Emissive glow layer (eyes, crest jewel, inner petal rib veins ONLY — crisp focal accents)
    paint_box(glow, *UV_EYE, 4, 7, 2, lambda f, px, py, rw, rh, u, v: (
        (255, 246, 175, 255) if (f == "north" and 1 <= px <= 2 and 1 <= py <= 4)
        else (255, 198, 66, 200) if (f == "north" and 0 <= px <= 3 and 1 <= py <= 5)
        else None
    ))
    paint_box(glow, *UV_EYE_GLINT, 2, 4, 1, lambda f, px, py, rw, rh, u, v: (255, 252, 210, 255) if f == "north" else None)
    paint_box(glow, *UV_CREST_GEM, 6, 6, 6, lambda f, px, py, rw, rh, u, v: (255, 232, 140, 230) if (1 <= px <= 4 and 1 <= py <= 4) else (255, 190, 64, 140))
    paint_box(glow, *UV_PET_OUT_RIB, 2, 14, 2, lambda f, px, py, rw, rh, u, v: (255, 120, 130, 115) if f == "north" else None)
    paint_box(glow, *UV_PET_IN_RIB, 2, 11, 2, lambda f, px, py, rw, rh, u, v: (255, 185, 170, 135) if f == "north" else None)

    # --- Geometry bones (GeckoLib Bedrock 1.12.0, Y-up, -Z forward) ---
    bones: list[dict[str, Any]] = []

    bones.append({"name": "root", "pivot": [0, 0, 0]})

    # Stem (base at Y=0, rises to crown pivot at Y=46; rich tiered silhouette with root claws & thorns)
    stem_cubes: list[dict[str, Any]] = [
        # Rooted base mound
        {"origin": [-9, 0, -9], "size": [18, 10, 18], "uv": list(UV_ROOT_BASE)},
        # Lower sturdy trunk
        {"origin": [-6, 8, -6], "size": [12, 24, 12], "uv": list(UV_STEM_LOW)},
        # Mid collar ring
        {"origin": [-7, 29, -7], "size": [14, 4, 14], "uv": list(UV_STEM_RING)},
        # Mid stem
        {"origin": [-5, 31, -5], "size": [10, 20, 10], "uv": list(UV_STEM_MID)},
        # Upper neck supporting crown
        {"origin": [-4, 40, -4], "size": [8, 18, 8], "uv": list(UV_STEM_UP)},
    ]
    # 4 splayed root claws firmly resting at ground Y=0 (symmetrical around stem center)
    for i in range(4):
        ang = i * 90 + 45
        stem_cubes.append({
            "origin": [-3, 0, -15],
            "size": [6, 7, 10],
            "uv": list(UV_ROOT_CLAW),
            "pivot": [0, 0, 0],
            "rotation": [0, ang, 0],
        })
    # Subtle alternating stem thorns for silhouette break-up
    for idx, (ty, ang) in enumerate([(15, 25), (23, 155), (34, -45), (39, 115)]):
        stem_cubes.append({
            "origin": [-2, ty, -10],
            "size": [4, 4, 6],
            "uv": list(UV_THORN),
            "pivot": [0, ty + 2, 0],
            "rotation": [-18, ang, 0],
        })
    bones.append({"name": "stem", "parent": "root", "pivot": [0, 0, 0], "cubes": stem_cubes})

    # 8 Leaves (2 staggered whorls of 4 around stem — gracefully arching outward above ground)
    for i in range(8):
        upper = i % 2 == 1
        yaw = i * 45.0
        py = 24.0 if upper else 12.0
        pitch = 10.0 if upper else 6.0
        if upper:
            cubes = [
                {"origin": [-4, py - 1.5, -17], "size": [8, 3, 13], "uv": list(UV_LEAF_IN_BASE)},
                {"origin": [-2.5, py - 1.5, -24.5], "size": [5, 3, 9], "uv": list(UV_LEAF_IN_TIP),
                 "pivot": [0, py, -16], "rotation": [-14, 0, 0]},
            ]
        else:
            cubes = [
                {"origin": [-5, py - 2.0, -21], "size": [10, 4, 16], "uv": list(UV_LEAF_BASE)},
                {"origin": [-4, py - 2.0, -31], "size": [8, 4, 12], "uv": list(UV_LEAF_MID),
                 "pivot": [0, py, -20], "rotation": [-10, 0, 0]},
                {"origin": [-2.5, py - 2.0, -37], "size": [5, 3, 8], "uv": list(UV_LEAF_TIP),
                 "pivot": [0, py - 0.5, -29], "rotation": [-16, 0, 0]},
            ]
        bones.append({
            "name": f"leaf_{i}",
            "parent": "stem",
            "pivot": [0, r3(py), 0],
            "rotation": [r3(pitch), r3(yaw), 0],
            "cubes": cubes,
        })

    # Crown (pivot at top of neck Y=52, facing -Z)
    cy = 52.0
    crown_cubes: list[dict[str, Any]] = [
        # Green calyx cup beneath blossom head
        {"origin": [-8, cy - 12, -8], "size": [16, 6, 16], "uv": list(UV_CALYX)},
        # Main blossom face head
        {"origin": [-12, cy - 8, -7], "size": [24, 24, 14], "uv": list(UV_CROWN)},
        # Sculpted front face relief plate (-Z front)
        {"origin": [-10, cy - 6, -9.5], "size": [20, 20, 4], "uv": list(UV_FACE_PLATE)},
        # Expressive recessed golden eyes
        {"origin": [-6.5, cy + 1, -10.5], "size": [4, 7, 2], "uv": list(UV_EYE)},
        {"origin": [2.5, cy + 1, -10.5], "size": [4, 7, 2], "uv": list(UV_EYE)},
        {"origin": [-5.5, cy + 2.5, -11.0], "size": [2, 4, 1], "uv": list(UV_EYE_GLINT)},
        {"origin": [3.5, cy + 2.5, -11.0], "size": [2, 4, 1], "uv": list(UV_EYE_GLINT)},
        # Royal golden pollen crest atop head
        {"origin": [-6, cy + 15.5, -5], "size": [12, 5, 10], "uv": list(UV_CREST)},
        {"origin": [-3, cy + 19.0, -3], "size": [6, 6, 6], "uv": list(UV_CREST_GEM)},
    ]
    # 4 calyx sepals flaring slightly behind crown
    for s_ang in [0, 90, 180, 270]:
        crown_cubes.append({
            "origin": [-4, cy - 13, -11],
            "size": [8, 6, 8],
            "uv": list(UV_COLLAR_TIP),
            "pivot": [0, cy - 10, 0],
            "rotation": [28, s_ang, 0],
        })
    bones.append({
        "name": "crown",
        "parent": "stem",
        "pivot": [0, r3(cy - 6), 0],
        "cubes": crown_cubes,
    })

    # 12 Layered Petals radiating cleanly around crown center (cy + 4 = 56), framing the face without obscuring it
    p_cy = cy + 4.0
    for i in range(12):
        inner = i % 2 == 1
        roll = i * 30.0
        pz = 1.5 if inner else 4.8
        cup_pitch = -4.0 if inner else 4.0  # inner frames crown gently, outer flares proudly open
        if inner:
            cubes = [
                {"origin": [-4.5, p_cy + 11, pz - 2], "size": [9, 10, 4], "uv": list(UV_PET_IN_BASE)},
                {"origin": [-5.0, p_cy + 19, pz - 1.8], "size": [10, 11, 3], "uv": list(UV_PET_IN_MID),
                 "pivot": [0, p_cy + 19, pz], "rotation": [-6, 0, 0]},
                {"origin": [-3.0, p_cy + 28.5, pz - 1.6], "size": [6, 7, 2], "uv": list(UV_PET_IN_TIP),
                 "pivot": [0, p_cy + 28, pz - 0.5], "rotation": [-12, 0, 0]},
                {"origin": [-1, p_cy + 12.5, pz - 2.6], "size": [2, 11, 2], "uv": list(UV_PET_IN_RIB)},
            ]
        else:
            cubes = [
                {"origin": [-5.0, p_cy + 11, pz - 2], "size": [10, 11, 4], "uv": list(UV_PET_OUT_BASE)},
                {"origin": [-6.0, p_cy + 20, pz - 2.0], "size": [12, 13, 4], "uv": list(UV_PET_OUT_MID),
                 "pivot": [0, p_cy + 20, pz], "rotation": [-6, 0, 0]},
                {"origin": [-4.0, p_cy + 31.5, pz - 2.0], "size": [8, 8, 3], "uv": list(UV_PET_OUT_TIP),
                 "pivot": [0, p_cy + 31, pz - 0.5], "rotation": [-12, 0, 0]},
                {"origin": [-1, p_cy + 13, pz - 2.8], "size": [2, 14, 2], "uv": list(UV_PET_OUT_RIB)},
            ]
        bones.append({
            "name": f"petal_{i}",
            "parent": "crown",
            "pivot": [0, r3(p_cy), r3(pz)],
            "rotation": [r3(cup_pitch), 0, r3(roll)],
            "cubes": cubes,
        })

    geo = {
        "format_version": "1.12.0",
        "minecraft:geometry": [{
            "description": {
                "identifier": "geometry.solarion.flower_guardian",
                "texture_width": ATLAS_W,
                "texture_height": ATLAS_H,
                "visible_bounds_width": 6,
                "visible_bounds_height": 6,
                "visible_bounds_offset": [0, 2.5, 0],
            },
            "bones": bones,
        }],
    }
    return geo, tex, glow


# ---------------------------------------------------------------------------
# Animation generation (exact 6 required clips; STRIKE_S = 1.6s = 32t, LEN = 2.5s = 50t)
# ---------------------------------------------------------------------------
def key_str(t: float) -> str:
    s = f"{t:.2f}".rstrip("0").rstrip(".")
    return s if "." in s else s + ".0"


def sample_clip(length: float, step: float, loop: bool | str, pose_fn) -> dict[str, Any]:
    times: list[float] = []
    t = 0.0
    while t < length - 1e-6:
        times.append(round(t, 4))
        t += step
    times.append(round(length, 4))

    bone_tracks: dict[str, dict[str, dict[str, list[float]]]] = {}
    for ts in times:
        k = key_str(ts)
        # Ensure exact seam match on looping clips
        eff_t = 0.0 if (loop is True and abs(ts - length) < 1e-5) else ts
        p = pose_fn(eff_t)
        for bname, channels in p.items():
            bt = bone_tracks.setdefault(bname, {})
            for ch, vec in channels.items():
                bt.setdefault(ch, {})[k] = [r3(vec[0]), r3(vec[1]), r3(vec[2])]

    return {
        "loop": loop,
        "animation_length": round(length, 3),
        "bones": bone_tracks,
    }


def build_animations() -> dict[str, Any]:
    anims: dict[str, Any] = {}

    # 1. IDLE (4.0s seamless loop: stem breathing, subtle crown tilt, phase-staggered leaves & petals)
    def idle_pose(t: float) -> dict[str, Any]:
        p: dict[str, Any] = {
            "root": {"position": [0.0, 0.0, 0.0]},
            "stem": {
                "rotation": [
                    1.6 * sin_w(t, 4.0, 0.0),
                    1.8 * sin_w(t, 4.0, 0.65),
                    2.1 * sin_w(t, 4.0, 0.25),
                ],
                "scale": [
                    1.0 + 0.018 * sin_w(t, 4.0, 0.1),
                    1.0 + 0.022 * sin_w(t, 4.0, 0.9),
                    1.0 + 0.018 * sin_w(t, 4.0, 0.1),
                ],
            },
            "crown": {
                "rotation": [
                    3.0 * sin_w(t, 4.0, 0.45),
                    2.6 * sin_w(t, 4.0, 1.15),
                    3.8 * sin_w(t, 4.0, 0.75),
                ],
                "position": [0.0, 0.45 * sin_w(t, 4.0, 0.3), 0.0],
            },
        }
        for i in range(8):
            phase = i * 0.48
            amp = 6.2 if i % 2 == 0 else 8.4
            p[f"leaf_{i}"] = {
                "rotation": [
                    amp * sin_w(t, 4.0, phase),
                    2.5 * sin_w(t, 4.0, phase + 0.5),
                    3.0 * sin_w(t, 4.0, phase + 0.9),
                ]
            }
        for i in range(12):
            phase = i * 0.33
            cup_wave = (8.5 if i % 2 == 0 else 11.0) * sin_w(t, 4.0, phase)
            p[f"petal_{i}"] = {
                "rotation": [
                    cup_wave,
                    0.0,
                    1.8 * sin_w(t, 4.0, phase + 0.6),
                ]
            }
        return p

    anims["animation.flower_guardian.idle"] = sample_clip(4.0, 0.25, True, idle_pose)

    # 2. ATTACK_ROOTS (2.5s; strike at 1.6s = tick 32)
    # Sink & lean crown toward target during windup -> drive force downward at impact -> petals open with follow-through
    def roots_pose(t: float) -> dict[str, Any]:
        wind = smooth(t / 1.48) if t < 1.48 else 1.0
        strike = smooth((t - 1.48) / 0.14) if t >= 1.48 else 0.0
        settle = smooth((t - 1.72) / 0.78) if t >= 1.72 else 0.0
        rebound = math.sin(clamp01((t - 1.62) / 0.88) * math.pi) * (1.0 - settle * 0.35)

        stem_pitch = -14.0 * wind + 30.0 * strike - 16.0 * settle
        stem_y = -4.2 * wind - 2.6 * strike + 6.8 * settle
        crown_pitch = -16.0 * wind + 36.0 * strike - 20.0 * settle
        p: dict[str, Any] = {
            "root": {"position": [0.0, stem_y, 0.0]},
            "stem": {
                "rotation": [stem_pitch, 0.0, 0.0],
                "scale": [
                    1.0 + 0.08 * wind - 0.10 * strike + 0.02 * settle,
                    1.0 - 0.08 * wind + 0.10 * strike - 0.02 * settle,
                    1.0 + 0.08 * wind - 0.10 * strike + 0.02 * settle,
                ],
            },
            "crown": {
                "rotation": [crown_pitch, 0.0, 2.5 * sin_w(t, 0.8, 0.1) * wind],
                "position": [0.0, -2.0 * wind + 2.5 * strike - 0.5 * settle, -3.5 * strike * (1.0 - settle)],
            },
        }
        for i in range(8):
            lag = i * 0.06
            lw = smooth((t - lag * 0.5) / 1.45) if t < 1.45 else 1.0
            ls = smooth((t - 1.48 - lag) / 0.18) if t >= 1.48 + lag else 0.0
            lr = smooth((t - 1.75 - lag) / 0.72) if t >= 1.75 + lag else 0.0
            p[f"leaf_{i}"] = {
                "rotation": [22.0 * lw - 44.0 * ls + 22.0 * lr, 0.0, 0.0]
            }
        for i in range(12):
            lag = (i % 4) * 0.045
            ps = smooth((t - 1.50 - lag) / 0.20) if t >= 1.50 + lag else 0.0
            pr = smooth((t - 1.80 - lag) / 0.68) if t >= 1.80 + lag else 0.0
            p[f"petal_{i}"] = {
                "rotation": [
                    -16.0 * wind + (44.0 + 6.0 * (i % 2)) * ps - 26.0 * pr + 5.0 * rebound * math.sin(i),
                    0.0,
                    0.0,
                ]
            }
        return p

    anims["animation.flower_guardian.attack_roots"] = sample_clip(2.5, 0.1, "hold_on_last_frame", roots_pose)

    # 3. ATTACK_VINES (2.5s; strike at 1.6s = tick 32)
    # Pull crown & leaves sideways -> sweeping lash forward across arc -> trailing leaf/petal follow-through
    def vines_pose(t: float) -> dict[str, Any]:
        wind = smooth(t / 1.42) if t < 1.42 else 1.0
        sweep = smooth((t - 1.42) / 0.22) if t >= 1.42 else 0.0
        settle = smooth((t - 1.76) / 0.74) if t >= 1.76 else 0.0

        yaw = 44.0 * wind - 96.0 * sweep + 52.0 * settle
        roll = 14.0 * wind - 28.0 * sweep + 14.0 * settle
        pitch = -8.0 * wind + 18.0 * sweep - 10.0 * settle
        p: dict[str, Any] = {
            "root": {"position": [0.0, 0.0, 0.0]},
            "stem": {
                "rotation": [pitch * 0.65, yaw * 0.72, roll * 0.7],
                "scale": [1.0, 1.0, 1.0],
            },
            "crown": {
                "rotation": [pitch * 0.85, yaw * 0.68, roll * 0.9],
                "position": [
                    -3.0 * wind + 6.0 * sweep - 3.0 * settle,
                    0.0,
                    -2.5 * sweep * (1.0 - settle),
                ],
            },
        }
        for i in range(8):
            lag = i * 0.045
            lw = smooth((t - lag * 0.3) / 1.42) if t < 1.42 else 1.0
            ls = smooth((t - 1.44 - lag) / 0.22) if t >= 1.44 + lag else 0.0
            lr = smooth((t - 1.78 - lag) / 0.68) if t >= 1.78 + lag else 0.0
            side_sign = 1.0 if i < 4 else -1.0
            p[f"leaf_{i}"] = {
                "rotation": [
                    -10.0 * lw + 26.0 * ls - 16.0 * lr,
                    (24.0 * lw - 54.0 * ls + 30.0 * lr) * side_sign,
                    12.0 * lw - 24.0 * ls + 12.0 * lr,
                ]
            }
        for i in range(12):
            lag = (i % 6) * 0.035
            ps = smooth((t - 1.46 - lag) / 0.24) if t >= 1.46 + lag else 0.0
            pr = smooth((t - 1.80 - lag) / 0.68) if t >= 1.80 + lag else 0.0
            p[f"petal_{i}"] = {
                "rotation": [
                    -12.0 * wind + 32.0 * ps - 20.0 * pr,
                    0.0,
                    (10.0 * wind - 22.0 * ps + 12.0 * pr) * (1.0 if i % 2 == 0 else -1.0),
                ]
            }
        return p

    anims["animation.flower_guardian.attack_vines"] = sample_clip(2.5, 0.1, "hold_on_last_frame", vines_pose)

    # 4. ATTACK_POLLEN (2.5s; strike at 1.6s = tick 32)
    # Gather petals tightly inward like a pressurized bud -> burst wide open -> graceful wave settle
    def pollen_pose(t: float) -> dict[str, Any]:
        wind = smooth(t / 1.46) if t < 1.46 else 1.0
        burst = smooth((t - 1.46) / 0.16) if t >= 1.46 else 0.0
        settle = smooth((t - 1.78) / 0.72) if t >= 1.78 else 0.0

        shake = math.sin(t * 28.0) * 1.8 * smooth((t - 0.85) / 0.55) * (1.0 - burst)
        p: dict[str, Any] = {
            "root": {"position": [0.0, 2.2 * wind + 1.4 * burst - 3.6 * settle, 0.0]},
            "stem": {
                "rotation": [-6.0 * wind + 12.0 * burst - 6.0 * settle, shake * 0.5, shake],
                "scale": [
                    1.0 - 0.06 * wind + 0.12 * burst - 0.06 * settle,
                    1.0 + 0.08 * wind - 0.04 * burst - 0.04 * settle,
                    1.0 - 0.06 * wind + 0.12 * burst - 0.06 * settle,
                ],
            },
            "crown": {
                "rotation": [-18.0 * wind + 26.0 * burst - 8.0 * settle, shake, shake * 0.8],
                "position": [0.0, 1.5 * wind - 1.5 * burst, 0.0],
            },
        }
        for i in range(8):
            lag = (i % 4) * 0.035
            lb = smooth((t - 1.48 - lag) / 0.18) if t >= 1.48 + lag else 0.0
            lr = smooth((t - 1.82 - lag) / 0.65) if t >= 1.82 + lag else 0.0
            p[f"leaf_{i}"] = {
                "rotation": [16.0 * wind - 36.0 * lb + 20.0 * lr, 0.0, 0.0]
            }
        for i in range(12):
            lag = (i % 2) * 0.05 + (i // 2) * 0.015
            pb = smooth((t - 1.46 - lag) / 0.16) if t >= 1.46 + lag else 0.0
            pr = smooth((t - 1.80 - lag) / 0.68) if t >= 1.80 + lag else 0.0
            # Close tight inward (-34 deg) then blast wide open (+62 deg)!
            open_deg = -34.0 * wind + 96.0 * pb - 58.0 * pr
            p[f"petal_{i}"] = {
                "rotation": [open_deg, 0.0, 0.0]
            }
        return p

    anims["animation.flower_guardian.attack_pollen"] = sample_clip(2.5, 0.1, "hold_on_last_frame", pollen_pose)

    # 5. HURT (0.45s crisp flinch recoil)
    def hurt_pose(t: float) -> dict[str, Any]:
        env = math.sin(clamp01(t / 0.45) * math.pi)
        snap = smooth(t / 0.09) if t < 0.09 else 1.0 - smooth((t - 0.09) / 0.36)
        p: dict[str, Any] = {
            "stem": {"rotation": [-10.0 * snap, 0.0, 7.5 * snap]},
            "crown": {"rotation": [-16.0 * snap, 8.0 * env, -6.0 * snap]},
        }
        for i in range(8):
            p[f"leaf_{i}"] = {"rotation": [14.0 * snap * (1.0 if i % 2 == 0 else -0.6), 0.0, 0.0]}
        for i in range(12):
            p[f"petal_{i}"] = {"rotation": [-18.0 * snap + 6.0 * math.sin(i + t * 24.0) * env, 0.0, 0.0]}
        return p

    anims["animation.flower_guardian.hurt"] = sample_clip(0.45, 0.05, False, hurt_pose)

    # 6. DEATH (1.4s wilting droop onto ground without sinking underground)
    def death_pose(t: float) -> dict[str, Any]:
        wilt = smooth(t / 1.15)
        drop = smooth((t - 0.15) / 1.15)
        p: dict[str, Any] = {
            "root": {"position": [0.0, -1.6 * drop, 0.0]},
            "stem": {
                "rotation": [-24.0 * wilt, 6.0 * wilt, 12.0 * wilt],
                "scale": [1.0 + 0.06 * wilt, 1.0 - 0.16 * wilt, 1.0 + 0.06 * wilt],
            },
            "crown": {
                "rotation": [-44.0 * wilt, -8.0 * wilt, 18.0 * wilt],
                "position": [0.0, -2.5 * drop, 0.0],
            },
        }
        for i in range(8):
            lag = i * 0.05
            lw = smooth((t - lag) / 1.0)
            p[f"leaf_{i}"] = {"rotation": [-18.0 * lw, 0.0, 5.0 * lw * (1 if i % 2 == 0 else -1)]}
        for i in range(12):
            lag = (i % 6) * 0.06
            pw = smooth((t - lag) / 1.1)
            p[f"petal_{i}"] = {"rotation": [-38.0 * pw, 0.0, 0.0]}
        return p

    anims["animation.flower_guardian.death"] = sample_clip(1.4, 0.1, "hold_on_last_frame", death_pose)

    return {"format_version": "1.8.0", "animations": anims}


# ---------------------------------------------------------------------------
# Software Preview Renderer (matches GeckoLib ZYX bone transform order)
# ---------------------------------------------------------------------------
def rot_x(deg: float) -> np.ndarray:
    r = math.radians(deg)
    c, s = math.cos(r), math.sin(r)
    return np.array([[1, 0, 0], [0, c, -s], [0, s, c]], dtype=np.float64)


def rot_y(deg: float) -> np.ndarray:
    r = math.radians(deg)
    c, s = math.cos(r), math.sin(r)
    return np.array([[c, 0, s], [0, 1, 0], [-s, 0, c]], dtype=np.float64)


def rot_z(deg: float) -> np.ndarray:
    r = math.radians(deg)
    c, s = math.cos(r), math.sin(r)
    return np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]], dtype=np.float64)


def mat_trans(v: list[float]) -> np.ndarray:
    m = np.eye(4, dtype=np.float64)
    m[0, 3], m[1, 3], m[2, 3] = v[0], v[1], v[2]
    return m


def mat_rot_zyx(rot_deg: list[float]) -> np.ndarray:
    m = np.eye(4, dtype=np.float64)
    # Match GeckoLib RenderUtils (note Bedrock X/Y sign convention for preview fidelity)
    m[:3, :3] = rot_z(rot_deg[2]) @ rot_y(rot_deg[1]) @ rot_x(rot_deg[0])
    return m


def eval_clip_bone(clip: dict[str, Any] | None, bone: str, ch: str, t: float) -> list[float]:
    if not clip:
        return [1, 1, 1] if ch == "scale" else [0, 0, 0]
    track = clip.get("bones", {}).get(bone, {}).get(ch)
    if not track:
        return [1, 1, 1] if ch == "scale" else [0, 0, 0]
    pts = sorted((float(k), v) for k, v in track.items())
    if t <= pts[0][0]:
        return list(pts[0][1])
    if t >= pts[-1][0]:
        return list(pts[-1][1])
    for i in range(len(pts) - 1):
        t0, v0 = pts[i]
        t1, v1 = pts[i + 1]
        if t0 <= t <= t1:
            a = (t - t0) / max(1e-6, t1 - t0)
            return [v0[j] + (v1[j] - v0[j]) * a for j in range(3)]
    return list(pts[-1][1])


def sample_face_color(img_arr: np.ndarray, rect: tuple[int, int, int, int]) -> tuple[int, int, int]:
    x0, y0, rw, rh = rect
    patch = img_arr[max(0, y0):min(ATLAS_H, y0 + rh), max(0, x0):min(ATLAS_W, x0 + rw)]
    if patch.size == 0:
        return (128, 128, 128)
    rgb = patch[..., :3].reshape(-1, 3)
    return tuple(int(round(c)) for c in rgb.mean(axis=0))  # type: ignore[return-value]


def cube_faces(cube: dict[str, Any]) -> list[tuple[str, list[np.ndarray]]]:
    ox, oy, oz = cube["origin"]
    sx, sy, sz = cube["size"]
    x1, y1, z1 = ox + sx, oy + sy, oz + sz
    verts = [
        np.array([ox, oy, oz, 1.0]),  # 0
        np.array([x1, oy, oz, 1.0]),  # 1
        np.array([x1, y1, oz, 1.0]),  # 2
        np.array([ox, y1, oz, 1.0]),  # 3
        np.array([ox, oy, z1, 1.0]),  # 4
        np.array([x1, oy, z1, 1.0]),  # 5
        np.array([x1, y1, z1, 1.0]),  # 6
        np.array([ox, y1, z1, 1.0]),  # 7
    ]
    return [
        ("north", [verts[0], verts[1], verts[2], verts[3]]),
        ("south", [verts[5], verts[4], verts[7], verts[6]]),
        ("east", [verts[4], verts[0], verts[3], verts[7]]),
        ("west", [verts[1], verts[5], verts[6], verts[2]]),
        ("up", [verts[3], verts[2], verts[6], verts[7]]),
        ("down", [verts[4], verts[5], verts[1], verts[0]]),
    ]


def render_view(
    geo: dict[str, Any],
    tex_img: Image.Image,
    clip: dict[str, Any] | None,
    t: float,
    cam_yaw: float,
    cam_pitch: float,
    size: tuple[int, int] = (340, 380),
    label: str = "",
) -> Image.Image:
    w, h = size
    canvas = Image.new("RGB", (w, h), (34, 42, 48))
    draw = ImageDraw.Draw(canvas)
    # Subtle studio floor grid line
    draw.rectangle([0, h - 70, w, h], fill=(42, 52, 56))
    draw.line([0, h - 70, w, h - 70], fill=(70, 92, 86), width=1)

    tex_arr = np.array(tex_img)
    bones = geo["minecraft:geometry"][0]["bones"]
    world_mats: dict[str, np.ndarray] = {}
    for b in bones:
        name = b["name"]
        parent = b.get("parent")
        piv = b.get("pivot", [0, 0, 0])
        base_rot = b.get("rotation", [0, 0, 0])
        anim_rot = eval_clip_bone(clip, name, "rotation", t)
        anim_pos = eval_clip_bone(clip, name, "position", t)
        anim_scl = eval_clip_bone(clip, name, "scale", t)
        m_scl = np.diag([anim_scl[0], anim_scl[1], anim_scl[2], 1.0])
        local = (
            mat_trans(anim_pos)
            @ mat_trans(piv)
            @ mat_rot_zyx([base_rot[i] + anim_rot[i] for i in range(3)])
            @ m_scl
            @ mat_trans([-piv[0], -piv[1], -piv[2]])
        )
        world_mats[name] = (world_mats[parent] @ local) if parent else local

    # Camera transform (looking at model center [0, 40, 0], front is -Z)
    target = np.array([0.0, 42.0, 0.0, 1.0])
    cam_rot = np.eye(4, dtype=np.float64)
    cam_rot[:3, :3] = rot_x(cam_pitch) @ rot_y(cam_yaw)
    light_dir = np.array([-0.38, 0.72, -0.58])
    light_dir /= np.linalg.norm(light_dir)

    quads = []
    scale = min(w, h) / 118.0
    cx, cy_scr = w * 0.5, h * 0.52

    for b in bones:
        bm = world_mats[b["name"]]
        for cube in b.get("cubes", []):
            cm = bm
            if "rotation" in cube:
                cp = cube.get("pivot", [0, 0, 0])
                cm = bm @ mat_trans(cp) @ mat_rot_zyx(cube["rotation"]) @ mat_trans([-cp[0], -cp[1], -cp[2]])
            u, v = cube["uv"]
            cw, ch, cd = cube["size"]
            rects = box_uv_rects(int(u), int(v), int(round(cw)), int(round(ch)), int(round(cd)))
            for fname, pts in cube_faces(cube):
                wpts = [cm @ p for p in pts]
                cpts = [cam_rot @ (wp - target) for wp in wpts]
                e1 = cpts[1][:3] - cpts[0][:3]
                e2 = cpts[2][:3] - cpts[0][:3]
                wn = np.cross(wpts[1][:3] - wpts[0][:3], wpts[2][:3] - wpts[0][:3])
                nl = np.linalg.norm(wn)
                if nl < 1e-6:
                    continue
                wn /= nl
                # Average depth (smaller Z = closer to camera when viewing +Z->-Z)
                depth = sum(p[2] for p in cpts) / 4.0
                # Painter's algorithm with gentle directional lighting
                shade = 0.58 + 0.42 * max(0.0, float(np.dot(wn, light_dir)))
                base_col = sample_face_color(tex_arr, rects[fname])
                col = tuple(min(255, max(0, int(c * shade))) for c in base_col)
                pts2d = [(cx + p[0] * scale, cy_scr - p[1] * scale) for p in cpts]
                quads.append((depth, pts2d, col))

    quads.sort(key=lambda q: q[0], reverse=True)
    for _, pts2d, col in quads:
        draw.polygon(pts2d, fill=col)

    if label:
        draw.rectangle([6, 6, len(label) * 7 + 16, 26], fill=(18, 22, 26))
        draw.text((12, 10), label, fill=(240, 238, 220))
    return canvas


def main() -> None:
    geo, tex, glow = build_assets()
    anims = build_animations()

    GEO_PATH.parent.mkdir(parents=True, exist_ok=True)
    ANIM_PATH.parent.mkdir(parents=True, exist_ok=True)
    TEX_PATH.parent.mkdir(parents=True, exist_ok=True)

    GEO_PATH.write_text(json.dumps(geo, indent=2), encoding="utf-8")
    ANIM_PATH.write_text(json.dumps(anims, indent=2), encoding="utf-8")
    tex.save(TEX_PATH)
    glow.save(GLOW_PATH)

    # Render multi-angle views preview
    views_sheet = Image.new("RGB", (1360, 410), (24, 28, 34))
    view_specs = [
        ("Front (-Z)", 0, 8),
        ("Side (East)", 90, 8),
        ("Back (+Z)", 180, 8),
        ("3/4 Iso", 38, 20),
    ]
    for idx, (lbl, yaw, pitch) in enumerate(view_specs):
        panel = render_view(geo, tex, anims["animations"]["animation.flower_guardian.idle"], 0.0, yaw, pitch, (332, 390), lbl)
        views_sheet.paste(panel, (idx * 340 + 4, 10))
    views_path = PREVIEW_DIR / "flower_guardian_gecko_views.png"
    views_sheet.save(views_path)

    # Render animation key poses sheet
    poses_sheet = Image.new("RGB", (1360, 800), (24, 28, 34))
    pose_specs = [
        ("Idle t=0.0", "animation.flower_guardian.idle", 0.0, 22, 10),
        ("Roots wind t=1.3", "animation.flower_guardian.attack_roots", 1.3, 35, 14),
        ("Roots strike t=1.6", "animation.flower_guardian.attack_roots", 1.6, 35, 14),
        ("Vines wind t=1.3", "animation.flower_guardian.attack_vines", 1.3, 22, 12),
        ("Vines strike t=1.6", "animation.flower_guardian.attack_vines", 1.6, 22, 12),
        ("Pollen wind t=1.4", "animation.flower_guardian.attack_pollen", 1.4, 20, 12),
        ("Pollen strike t=1.65", "animation.flower_guardian.attack_pollen", 1.65, 20, 12),
        ("Death t=1.3", "animation.flower_guardian.death", 1.3, 35, 14),
    ]
    for idx, (lbl, cname, tt, yaw, pitch) in enumerate(pose_specs):
        col = idx % 4
        row = idx // 4
        panel = render_view(geo, tex, anims["animations"][cname], tt, yaw, pitch, (332, 386), lbl)
        poses_sheet.paste(panel, (col * 340 + 4, row * 398 + 6))
    poses_path = PREVIEW_DIR / "flower_guardian_gecko_poses.png"
    poses_sheet.save(poses_path)

    print(f"Wrote {GEO_PATH} ({len(geo['minecraft:geometry'][0]['bones'])} bones)")
    print(f"Wrote {ANIM_PATH} ({len(anims['animations'])} clips)")
    print(f"Wrote {TEX_PATH} and {GLOW_PATH}")
    print(f"Wrote {views_path} and {poses_path}")


if __name__ == "__main__":
    main()
