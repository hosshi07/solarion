"""Generate GeckoLib 4 assets and studio previews for Red Flower Blade (solarion:red_flower_blade):
  - src/main/resources/assets/solarion/geo/red_flower_blade.geo.json
  - src/main/resources/assets/solarion/textures/item/red_flower_blade_gecko.png
  - src/main/resources/assets/solarion/textures/item/red_flower_blade_gecko_glow.png
  - src/main/resources/assets/solarion/animations/red_flower_blade.animation.json
  - scratch/red_flower_blade_gecko_views.png

Coordinates align 1:1 with models/item/red_flower_blade.json shifted by (x-8, y-8, z-8) to match
GeoItemRenderer's (+0.5, +0.51, +0.5) preRender translation.

Run from repo root: python tools/red_flower_blade_geckolib_art.py
"""
from __future__ import annotations

import json
import math
from pathlib import Path
from typing import Any

import numpy as np
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[1]
GEO_PATH = ROOT / "src/main/resources/assets/solarion/geo/red_flower_blade.geo.json"
ANIM_PATH = ROOT / "src/main/resources/assets/solarion/animations/red_flower_blade.animation.json"
TEX_PATH = ROOT / "src/main/resources/assets/solarion/textures/item/red_flower_blade_gecko.png"
GLOW_PATH = ROOT / "src/main/resources/assets/solarion/textures/item/red_flower_blade_gecko_glow.png"

PREVIEW_DIR = Path(
    r"C:\Users\tossh\.gemini\antigravity\brain\29beaf00-80b7-43be-a113-d901612868be\scratch"
)
PREVIEW_DIR.mkdir(parents=True, exist_ok=True)

ATLAS_W, ATLAS_H = 128, 128
TWO_PI = math.pi * 2.0


def r3(v: float) -> float:
    return round(float(v), 3)


def clamp01(t: float) -> float:
    return max(0.0, min(1.0, t))


def smooth(t: float) -> float:
    t = clamp01(t)
    return t * t * (3.0 - 2.0 * t)


def sin_w(t: float, period: float, phase_s: float = 0.0) -> float:
    return math.sin(TWO_PI * (t - phase_s) / period)


def hex_rgba(h: str, a: int = 255) -> tuple[int, int, int, int]:
    h = h.lstrip("#")
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a)


def hash2(x: int, y: int, seed: int = 0) -> float:
    n = (x * 374761393 + y * 668265263 + seed * 1442695041) & 0xFFFFFFFF
    n = ((n ^ (n >> 13)) * 1274126177) & 0xFFFFFFFF
    n = n ^ (n >> 16)
    return (n & 0xFFFF) / 65535.0


def box_uv_rects(u: int, v: int, w: int, h: int, d: int) -> dict[str, tuple[int, int, int, int]]:
    return {
        "east": (u, v + d, d, h),
        "north": (u + d, v + d, w, h),
        "west": (u + d + w, v + d, d, h),
        "south": (u + 2 * d + w, v + d, w, h),
        "up": (u + d, v, w, d),
        "down": (u + d + w, v, w, d),
    }


def paint_box(img: Image.Image, u: int, v: int, w: int, h: int, d: int, fn_by_face) -> None:
    rects = box_uv_rects(u, v, w, h, d)
    px = img.load()
    for face, (x0, y0, rw, rh) in rects.items():
        if rw <= 0 or rh <= 0:
            continue
        for py in range(rh):
            for pxx in range(rw):
                uu = pxx / max(1, rw - 1) if rw > 1 else 0.5
                vv = py / max(1, rh - 1) if rh > 1 else 0.5
                c = fn_by_face(face, pxx, py, rw, rh, uu, vv)
                if c is not None and 0 <= x0 + pxx < ATLAS_W and 0 <= y0 + py < ATLAS_H:
                    px[x0 + pxx, y0 + py] = c


# ---------------------------------------------------------------------------
# Discrete Pixel-Art Palettes (Crimson Flower Blade: rose steel, antique gold, emerald vine, ruby bloom)
# ---------------------------------------------------------------------------
STEEL_DARK = hex_rgba("#463848")
STEEL_MID = hex_rgba("#8a7d91")
STEEL_LIGHT = hex_rgba("#d8cbd8")
STEEL_EDGE = hex_rgba("#fff0f2")
FULLER_DARK = hex_rgba("#6e1830")
FULLER_MID = hex_rgba("#b8294c")
FULLER_BRIGHT = hex_rgba("#f0546e")

GOLD_DARK = hex_rgba("#7a4b1f")
GOLD_MID = hex_rgba("#c98d32")
GOLD_LIGHT = hex_rgba("#f7d469")
GOLD_SPEC = hex_rgba("#fff6c4")

STEM_DARK = hex_rgba("#183321")
STEM_MID = hex_rgba("#2b5c37")
STEM_LIGHT = hex_rgba("#4c8c4a")
LEAF_SHADOW = hex_rgba("#1a4229")
LEAF_MID = hex_rgba("#388549")
LEAF_LIGHT = hex_rgba("#74bf5e")
LEAF_TIP = hex_rgba("#b2e37d")

PETAL_BASE = hex_rgba("#691224")
PETAL_DARK = hex_rgba("#9e1c38")
PETAL_MID = hex_rgba("#db2e50")
PETAL_LIGHT = hex_rgba("#f7657a")
PETAL_TIP = hex_rgba("#ffb3b8")

PETAL_IN_BASE = hex_rgba("#821830")
PETAL_IN_MID = hex_rgba("#ed3e61")
PETAL_IN_TIP = hex_rgba("#ffd6d1")

CORE_DARK = hex_rgba("#c45816")
CORE_MID = hex_rgba("#ffaa2b")
CORE_BRIGHT = hex_rgba("#ffe97a")
CORE_WHITE = hex_rgba("#fffce0")


def blade_tex(face: str, px: int, py: int, rw: int, rh: int, u: float, v: float):
    n = hash2(px, py, 11)
    if face in ("north", "south"):
        cx = abs(u - 0.5) * 2.0
        # Gleaming bevel edge on left & right; deep crimson fuller channel near base-center
        if cx > 0.72:
            return STEEL_EDGE if (v < 0.75 or px % 2 == 0) else STEEL_LIGHT
        if cx > 0.45:
            return STEEL_LIGHT if v < 0.45 else STEEL_MID
        if cx < 0.24 and v > 0.12:
            return FULLER_BRIGHT if v < 0.35 else FULLER_MID if n > 0.3 else FULLER_DARK
        return STEEL_MID if n > 0.28 else STEEL_DARK
    if face in ("east", "west"):
        return STEEL_EDGE if v < 0.7 else STEEL_LIGHT
    return STEEL_EDGE


def stem_grip_tex(face: str, px: int, py: int, rw: int, rh: int, u: float, v: float):
    wrap = ((px + py) % 4) < 2
    if face in ("up", "down"):
        return STEM_DARK
    return STEM_MID if wrap else STEM_DARK if (py % 3 == 0) else STEM_LIGHT


def gold_tex(face: str, px: int, py: int, rw: int, rh: int, u: float, v: float):
    if face == "up" or (v < 0.28 and face in ("north", "south")):
        return GOLD_SPEC if (px + py) % 3 == 0 else GOLD_LIGHT
    if v > 0.78:
        return GOLD_DARK
    return GOLD_MID if hash2(px, py, 23) > 0.3 else GOLD_LIGHT


def leaf_blade_tex(face: str, px: int, py: int, rw: int, rh: int, u: float, v: float):
    cx = abs(u - 0.5) * 2.0
    if face in ("north", "south", "up"):
        if u > 0.80 or u < 0.20:
            return LEAF_TIP if v < 0.35 else LEAF_LIGHT
        if cx < 0.22:
            return LEAF_LIGHT
        return LEAF_MID if hash2(px, py, 37) > 0.3 else LEAF_SHADOW
    return LEAF_SHADOW


def petal_tex(face: str, px: int, py: int, rw: int, rh: int, u: float, v: float, inner: bool = False):
    n = hash2(px, py, 59 if inner else 43)
    base = PETAL_IN_BASE if inner else PETAL_BASE
    mid = PETAL_IN_MID if inner else PETAL_MID
    light = PETAL_LIGHT
    tip = PETAL_IN_TIP if inner else PETAL_TIP
    if face in ("north", "south"):
        cx = abs(u - 0.5) * 2.0
        # v=0 is outer petal tip, v=1 is flower center base
        if v < 0.22:
            return tip if n > 0.2 else light
        if v > 0.78:
            return base
        if cx < 0.24:
            return light if v < 0.6 else mid
        return mid if n > 0.25 else PETAL_DARK
    if face == "up":
        return tip
    return base if v > 0.6 else mid


def core_tex(face: str, px: int, py: int, rw: int, rh: int, u: float, v: float):
    r = math.hypot((u - 0.5) * 2.0, (v - 0.5) * 2.0)
    if r < 0.38:
        return CORE_WHITE
    if r < 0.72:
        return CORE_BRIGHT
    return CORE_MID if hash2(px, py, 71) > 0.25 else CORE_DARK


def build_assets() -> tuple[dict[str, Any], Image.Image, Image.Image]:
    tex = Image.new("RGBA", (ATLAS_W, ATLAS_H), (0, 0, 0, 0))
    glow = Image.new("RGBA", (ATLAS_W, ATLAS_H), (0, 0, 0, 0))

    # Non-overlapping UV slots in 128x128
    UV_GRIP = (0, 0)         # 2x10x2  -> w=8, h=12
    UV_RING = (12, 0)        # 2x1x2   -> w=8, h=3
    UV_POMMEL = (24, 0)      # 3x2x3   -> w=12, h=5
    UV_POMMEL_GEM = (40, 0)  # 2x2x2   -> w=8, h=4

    UV_BLADE_LOW = (0, 16)   # 4x12x1  -> w=10, h=13
    UV_BLADE_MID = (14, 16)  # 3x5x1   -> w=8, h=6
    UV_BLADE_TIP = (26, 16)  # 2x3x1   -> w=6, h=4
    UV_BLADE_PT = (36, 16)   # 1x2x1   -> w=4, h=3
    UV_FULLER = (44, 16)     # 2x13x2  -> w=8, h=15
    UV_EDGE_RIB = (56, 16)   # 1x10x1  -> w=4, h=11

    UV_LEAF_A = (0, 36)      # 4x2x2   -> w=12, h=4
    UV_LEAF_B = (16, 36)     # 3x2x2   -> w=10, h=4
    UV_CALYX = (32, 36)      # 4x4x3   -> w=14, h=7

    UV_PET_OUT_A = (0, 48)   # 3x4x1   -> w=8, h=5
    UV_PET_OUT_B = (12, 48)  # 2x2x1   -> w=6, h=3
    UV_PET_IN_A = (24, 48)   # 2x3x1   -> w=6, h=4
    UV_PET_IN_B = (34, 48)   # 2x2x1   -> w=6, h=3

    UV_CORE = (0, 60)        # 3x3x4   -> w=14, h=7
    UV_CORE_DOT = (20, 60)   # 2x2x5   -> w=14, h=7

    # Paint base atlas
    paint_box(tex, *UV_GRIP, 2, 10, 2, stem_grip_tex)
    paint_box(tex, *UV_RING, 2, 1, 2, gold_tex)
    paint_box(tex, *UV_POMMEL, 3, 2, 3, gold_tex)
    paint_box(tex, *UV_POMMEL_GEM, 2, 2, 2, lambda f, px, py, rw, rh, u, v: FULLER_BRIGHT if (px == 0 or py == 0) else FULLER_DARK)

    paint_box(tex, *UV_BLADE_LOW, 4, 12, 1, blade_tex)
    paint_box(tex, *UV_BLADE_MID, 3, 5, 1, blade_tex)
    paint_box(tex, *UV_BLADE_TIP, 2, 3, 1, blade_tex)
    paint_box(tex, *UV_BLADE_PT, 1, 2, 1, lambda f, px, py, rw, rh, u, v: STEEL_EDGE)
    paint_box(tex, *UV_FULLER, 2, 13, 2, lambda f, px, py, rw, rh, u, v: (
        FULLER_BRIGHT if v < 0.25 else FULLER_MID if v < 0.7 else FULLER_DARK
    ))
    paint_box(tex, *UV_EDGE_RIB, 1, 10, 1, gold_tex)

    paint_box(tex, *UV_LEAF_A, 4, 2, 2, leaf_blade_tex)
    paint_box(tex, *UV_LEAF_B, 3, 2, 2, leaf_blade_tex)
    paint_box(tex, *UV_CALYX, 4, 4, 3, lambda f, px, py, rw, rh, u, v: STEM_LIGHT if v < 0.4 else STEM_DARK)

    paint_box(tex, *UV_PET_OUT_A, 3, 4, 1, lambda f, px, py, rw, rh, u, v: petal_tex(f, px, py, rw, rh, u, v, False))
    paint_box(tex, *UV_PET_OUT_B, 2, 2, 1, lambda f, px, py, rw, rh, u, v: petal_tex(f, px, py, rw, rh, u, v, False))
    paint_box(tex, *UV_PET_IN_A, 2, 3, 1, lambda f, px, py, rw, rh, u, v: petal_tex(f, px, py, rw, rh, u, v, True))
    paint_box(tex, *UV_PET_IN_B, 2, 2, 1, lambda f, px, py, rw, rh, u, v: petal_tex(f, px, py, rw, rh, u, v, True))

    paint_box(tex, *UV_CORE, 3, 3, 4, core_tex)
    paint_box(tex, *UV_CORE_DOT, 2, 2, 5, lambda f, px, py, rw, rh, u, v: CORE_WHITE)

    # Emissive glow layer (flower core, subtle crimson fuller vein, tiny pommel ruby)
    paint_box(glow, *UV_CORE, 3, 3, 4, lambda f, px, py, rw, rh, u, v: (255, 224, 110, 235))
    paint_box(glow, *UV_CORE_DOT, 2, 2, 5, lambda f, px, py, rw, rh, u, v: (255, 252, 218, 255))
    paint_box(glow, *UV_FULLER, 2, 13, 2, lambda f, px, py, rw, rh, u, v: (255, 92, 120, 125) if f in ("north", "south") else None)
    paint_box(glow, *UV_POMMEL_GEM, 2, 2, 2, lambda f, px, py, rw, rh, u, v: (255, 96, 128, 175))

    # --- Geometry bones (shifted by y-8.0 relative to models/item/red_flower_blade.json) ---
    # Guard flower sits at (0, -6.0, 0). Pommel bottom at y=-16.4. Blade tip at y=+16.2.
    bones: list[dict[str, Any]] = [
        {"name": "root", "pivot": [0, -6, 0]},
        # Stem / hilt grip + gold binding rings + ruby pommel
        {
            "name": "stem",
            "parent": "root",
            "pivot": [0, -6, 0],
            "cubes": [
                {"origin": [-1.0, -15.2, -1.0], "size": [2, 10, 2], "uv": list(UV_GRIP)},
                {"origin": [-1.15, -14.8, -1.15], "size": [2.3, 0.7, 2.3], "uv": list(UV_RING)},
                {"origin": [-1.15, -12.6, -1.15], "size": [2.3, 0.7, 2.3], "uv": list(UV_RING)},
                {"origin": [-1.15, -10.4, -1.15], "size": [2.3, 0.7, 2.3], "uv": list(UV_RING)},
                {"origin": [-1.15, -8.2, -1.15], "size": [2.3, 0.7, 2.3], "uv": list(UV_RING)},
                {"origin": [-1.5, -16.2, -1.5], "size": [3, 1.8, 3], "uv": list(UV_POMMEL)},
                {"origin": [-0.85, -16.9, -0.85], "size": [1.7, 1.5, 1.7], "uv": list(UV_POMMEL_GEM)},
            ],
        },
        # Sculpted tapered crimson-silver blade with emerald-gold fuller & edge filigree
        {
            "name": "blade",
            "parent": "root",
            "pivot": [0, -6, 0],
            "cubes": [
                {"origin": [-2.0, -6.0, -0.48], "size": [4, 12.2, 0.96], "uv": list(UV_BLADE_LOW)},
                {"origin": [-1.5, 6.2, -0.46], "size": [3, 4.6, 0.92], "uv": list(UV_BLADE_MID)},
                {"origin": [-1.0, 10.8, -0.44], "size": [2, 2.6, 0.88], "uv": list(UV_BLADE_TIP)},
                {"origin": [-0.5, 13.4, -0.40], "size": [1, 2.1, 0.80], "uv": list(UV_BLADE_PT)},
                {"origin": [-0.26, 15.3, -0.32], "size": [0.52, 1.1, 0.64], "uv": list(UV_BLADE_PT)},
                # Raised crimson fuller spine running up the blade
                {"origin": [-0.65, -4.8, -0.68], "size": [1.3, 13.2, 1.36], "uv": list(UV_FULLER)},
                {"origin": [-0.32, 8.2, -0.60], "size": [0.64, 3.6, 1.20], "uv": list(UV_FULLER)},
                # Gold edge filigree rails flanking lower blade
                {"origin": [-2.28, -3.5, -0.52], "size": [0.55, 9.8, 1.04], "uv": list(UV_EDGE_RIB)},
                {"origin": [1.73, -3.5, -0.52], "size": [0.55, 9.8, 1.04], "uv": list(UV_EDGE_RIB)},
            ],
        },
        # Sweeping guard leaves framing the centerpiece red flower
        {
            "name": "leaf_left",
            "parent": "root",
            "pivot": [-1.5, -6.0, 0],
            "rotation": [0, 0, -24],
            "cubes": [
                {"origin": [-5.2, -7.0, -0.9], "size": [4.0, 2.0, 1.8], "uv": list(UV_LEAF_A)},
                {"origin": [-7.4, -6.5, -0.7], "size": [2.8, 1.6, 1.4], "uv": list(UV_LEAF_B),
                 "pivot": [-4.8, -6.0, 0], "rotation": [0, 0, 16]},
            ],
        },
        {
            "name": "leaf_right",
            "parent": "root",
            "pivot": [1.5, -6.0, 0],
            "rotation": [0, 0, 24],
            "cubes": [
                {"origin": [1.2, -7.0, -0.9], "size": [4.0, 2.0, 1.8], "uv": list(UV_LEAF_A)},
                {"origin": [4.6, -6.5, -0.7], "size": [2.8, 1.6, 1.4], "uv": list(UV_LEAF_B),
                 "pivot": [4.8, -6.0, 0], "rotation": [0, 0, -16]},
            ],
        },
        # Centerpiece guard flower mount
        {
            "name": "flower",
            "parent": "root",
            "pivot": [0, -6.0, 0],
            "cubes": [
                {"origin": [-2.0, -8.0, -1.45], "size": [4, 4, 2.9], "uv": list(UV_CALYX)},
            ],
        },
        # Glowing stamen core visible on both sides of the sword guard
        {
            "name": "core",
            "parent": "flower",
            "pivot": [0, -6.0, 0],
            "cubes": [
                {"origin": [-1.35, -7.35, -2.05], "size": [2.7, 2.7, 4.1], "uv": list(UV_CORE)},
                {"origin": [-0.85, -6.85, -2.35], "size": [1.7, 1.7, 4.7], "uv": list(UV_CORE_DOT)},
            ],
        },
    ]

    # 8 Layered petals around the guard flower center (slightly cupped in rest pose; blooms wide in bind!)
    for i in range(8):
        inner = i % 2 == 1
        ang = i * 45.0
        # Slight alternating Z depth for natural overlapping lotus silhouette on BOTH front & back faces
        if inner:
            # Cup slightly forward around the core (Z negative & positive mirrored for double-sided read)
            z_off = -1.65
            cup_x = 18.0
            cubes = [
                {"origin": [-1.1, -5.6, z_off - 0.45], "size": [2.2, 3.0, 0.9], "uv": list(UV_PET_IN_A)},
                {"origin": [-0.85, -3.1, z_off - 0.4], "size": [1.7, 1.8, 0.8], "uv": list(UV_PET_IN_B),
                 "pivot": [0, -3.0, z_off], "rotation": [14, 0, 0]},
                # Mirror pair on +Z face so back side reads identically rich
                {"origin": [-1.1, -5.6, -z_off - 0.45], "size": [2.2, 3.0, 0.9], "uv": list(UV_PET_IN_A)},
                {"origin": [-0.85, -3.1, -z_off - 0.4], "size": [1.7, 1.8, 0.8], "uv": list(UV_PET_IN_B),
                 "pivot": [0, -3.0, -z_off], "rotation": [-14, 0, 0]},
            ]
        else:
            z_off = -1.25
            cup_x = 10.0
            cubes = [
                {"origin": [-1.45, -5.4, z_off - 0.45], "size": [2.9, 3.6, 0.9], "uv": list(UV_PET_OUT_A)},
                {"origin": [-1.05, -2.3, z_off - 0.4], "size": [2.1, 2.0, 0.8], "uv": list(UV_PET_OUT_B),
                 "pivot": [0, -2.2, z_off], "rotation": [12, 0, 0]},
                {"origin": [-1.45, -5.4, -z_off - 0.45], "size": [2.9, 3.6, 0.9], "uv": list(UV_PET_OUT_A)},
                {"origin": [-1.05, -2.3, -z_off - 0.4], "size": [2.1, 2.0, 0.8], "uv": list(UV_PET_OUT_B),
                 "pivot": [0, -2.2, -z_off], "rotation": [-12, 0, 0]},
            ]
        bones.append({
            "name": f"petal_{i}",
            "parent": "flower",
            "pivot": [0, -6.0, 0],
            "rotation": [0, 0, r3(ang)],
            "cubes": cubes,
            # Store baseline cup scale/hint solely in animation poses (keep geo radial cleanly!)
        })

    geo = {
        "format_version": "1.12.0",
        "minecraft:geometry": [{
            "description": {
                "identifier": "geometry.solarion.red_flower_blade",
                "texture_width": ATLAS_W,
                "texture_height": ATLAS_H,
                "visible_bounds_width": 3,
                "visible_bounds_height": 3,
                "visible_bounds_offset": [0, 0.0, 0],
            },
            "bones": bones,
        }],
    }
    return geo, tex, glow


# ---------------------------------------------------------------------------
# Animation generation (exact 3 required clips: idle, slash, bind)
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

    # 1. IDLE (3.6s seamless loop)
    # CRITICAL: root, blade, stem MUST stay completely still (NO tracks) — only leaves, petals & core breathe!
    def idle_pose(t: float) -> dict[str, Any]:
        p: dict[str, Any] = {
            "leaf_left": {"rotation": [2.2 * sin_w(t, 3.6, 0.2), 0.0, -4.5 * sin_w(t, 3.6, 0.0)]},
            "leaf_right": {"rotation": [-2.2 * sin_w(t, 3.6, 0.2), 0.0, 4.5 * sin_w(t, 3.6, 0.45)]},
            "core": {
                "scale": [
                    1.0 + 0.06 * sin_w(t, 3.6, 0.0),
                    1.0 + 0.06 * sin_w(t, 3.6, 0.0),
                    1.0 + 0.04 * sin_w(t, 3.6, 0.0),
                ]
            },
        }
        # Rest petals slightly cupped/closed in gentle staggered breathing
        for i in range(8):
            phase = i * 0.42
            base_cup = (0.86 if i % 2 == 1 else 0.94) + 0.04 * sin_w(t, 3.6, phase)
            p[f"petal_{i}"] = {
                "rotation": [0.0, 0.0, 3.0 * sin_w(t, 3.6, phase)],
                "scale": [base_cup * 0.96, base_cup, 1.0],
            }
        return p

    anims["animation.red_flower_blade.idle"] = sample_clip(3.6, 0.3, True, idle_pose)

    # 2. SLASH (0.45s crisp flourish + petal trail)
    def slash_pose(t: float) -> dict[str, Any]:
        wind = smooth(t / 0.10) if t < 0.10 else 1.0
        snap = smooth((t - 0.10) / 0.10) if t >= 0.10 else 0.0
        ret = smooth((t - 0.24) / 0.21) if t >= 0.24 else 0.0

        p: dict[str, Any] = {
            "root": {
                "rotation": [
                    -10.0 * wind + 26.0 * snap - 16.0 * ret,
                    14.0 * wind - 30.0 * snap + 16.0 * ret,
                    -12.0 * wind + 28.0 * snap - 16.0 * ret,
                ]
            },
            "leaf_left": {"rotation": [0.0, 0.0, 12.0 * snap * (1.0 - ret)]},
            "leaf_right": {"rotation": [0.0, 0.0, -12.0 * snap * (1.0 - ret)]},
            "core": {
                "scale": [
                    1.0 + 0.18 * snap * (1.0 - ret),
                    1.0 + 0.18 * snap * (1.0 - ret),
                    1.0 + 0.12 * snap * (1.0 - ret),
                ]
            },
        }
        for i in range(8):
            flare = 1.0 + 0.24 * snap * (1.0 - ret)
            p[f"petal_{i}"] = {
                "rotation": [0.0, 0.0, 10.0 * snap * (1.0 - ret) * (1 if i % 2 == 0 else -1)],
                "scale": [flare, flare, 1.0],
            }
        return p

    anims["animation.red_flower_blade.slash"] = sample_clip(0.45, 0.05, False, slash_pose)

    # 3. BIND (0.90s centerpiece red flower blooms WIDE OPEN, core surges, leaves flare!)
    def bind_pose(t: float) -> dict[str, Any]:
        open_env = smooth(t / 0.22) if t < 0.22 else 1.0
        hold = 1.0 if t < 0.56 else 1.0 - smooth((t - 0.56) / 0.34)
        bloom = open_env * hold

        p: dict[str, Any] = {
            "leaf_left": {"rotation": [0.0, 0.0, -18.0 * bloom]},
            "leaf_right": {"rotation": [0.0, 0.0, 18.0 * bloom]},
            "flower": {
                "rotation": [0.0, 0.0, 22.0 * smooth(t / 0.90) * (1.0 - smooth((t - 0.65) / 0.25))],
            },
            "core": {
                "scale": [
                    1.0 + 0.28 * bloom,
                    1.0 + 0.28 * bloom,
                    1.0 + 0.20 * bloom,
                ]
            },
        }
        for i in range(8):
            lag = (i % 2) * 0.05
            e = smooth((t - lag) / 0.22) if t < 0.56 else 1.0 - smooth((t - 0.56) / 0.32)
            ee = clamp01(e)
            # Gracefully unfold into a crisp radiant blossom (elongate without ballooning wide)
            sw = 1.0 + (0.14 if i % 2 == 0 else 0.10) * ee
            sh = 1.0 + (0.30 if i % 2 == 0 else 0.22) * ee
            p[f"petal_{i}"] = {
                "rotation": [0.0, 0.0, (12.0 if i % 2 == 0 else -14.0) * ee],
                "scale": [sw, sh, 1.0 + 0.10 * ee],
            }
        return p

    anims["animation.red_flower_blade.bind"] = sample_clip(0.90, 0.06, False, bind_pose)

    return {"format_version": "1.8.0", "animations": anims}


# ---------------------------------------------------------------------------
# Preview Renderer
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


def cube_faces(cube: dict[str, Any]):
    ox, oy, oz = cube["origin"]
    sx, sy, sz = cube["size"]
    x1, y1, z1 = ox + sx, oy + sy, oz + sz
    v = [
        np.array([ox, oy, oz, 1.0]), np.array([x1, oy, oz, 1.0]),
        np.array([x1, y1, oz, 1.0]), np.array([ox, y1, oz, 1.0]),
        np.array([ox, oy, z1, 1.0]), np.array([x1, oy, z1, 1.0]),
        np.array([x1, y1, z1, 1.0]), np.array([ox, y1, z1, 1.0]),
    ]
    return [
        ("north", [v[0], v[1], v[2], v[3]]),
        ("south", [v[5], v[4], v[7], v[6]]),
        ("east", [v[4], v[0], v[3], v[7]]),
        ("west", [v[1], v[5], v[6], v[2]]),
        ("up", [v[3], v[2], v[6], v[7]]),
        ("down", [v[4], v[5], v[1], v[0]]),
    ]


def render_view(geo, tex_img, clip, t, cam_yaw, cam_pitch, size=(280, 400), label="", target_y=0.0, zoom=10.5):
    w, h = size
    canvas = Image.new("RGB", (w, h), (30, 34, 42))
    draw = ImageDraw.Draw(canvas)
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

    target = np.array([0.0, target_y, 0.0, 1.0])
    cam_rot = np.eye(4, dtype=np.float64)
    cam_rot[:3, :3] = rot_x(cam_pitch) @ rot_y(cam_yaw)
    light_dir = np.array([-0.4, 0.7, -0.6])
    light_dir /= np.linalg.norm(light_dir)

    quads = []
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
            rects = box_uv_rects(int(u), int(v), max(1, int(round(cw))), max(1, int(round(ch))), max(1, int(round(cd))))
            for fname, pts in cube_faces(cube):
                wpts = [cm @ p for p in pts]
                cpts = [cam_rot @ (wp - target) for wp in wpts]
                wn = np.cross(wpts[1][:3] - wpts[0][:3], wpts[2][:3] - wpts[0][:3])
                nl = np.linalg.norm(wn)
                if nl < 1e-6:
                    continue
                wn /= nl
                depth = sum(p[2] for p in cpts) / 4.0
                shade = 0.62 + 0.38 * max(0.0, float(np.dot(wn, light_dir)))
                col = tuple(min(255, max(0, int(c * shade))) for c in sample_face_color(tex_arr, rects[fname]))
                quads.append((depth, [(cx + p[0] * zoom, cy_scr - p[1] * zoom) for p in cpts], col))

    quads.sort(key=lambda q: q[0], reverse=True)
    for _, pts2d, col in quads:
        draw.polygon(pts2d, fill=col)

    if label:
        draw.rectangle([6, 6, len(label) * 7 + 16, 26], fill=(16, 20, 26))
        draw.text((12, 10), label, fill=(240, 238, 224))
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

    sheet = Image.new("RGB", (1420, 420), (20, 24, 30))
    specs = [
        ("Front (Idle)", "animation.red_flower_blade.idle", 0.0, 0, 0, -0.5, 10.5),
        ("Side", "animation.red_flower_blade.idle", 0.0, 90, 0, -0.5, 10.5),
        ("3/4 Iso (Rest)", "animation.red_flower_blade.idle", 0.0, 32, 14, -0.5, 10.5),
        ("Guard Close-Up (Rest)", "animation.red_flower_blade.idle", 0.0, 12, 8, -6.0, 22.0),
        ("Guard Bloomed (Bind)", "animation.red_flower_blade.bind", 0.36, 12, 8, -6.0, 22.0),
    ]
    for i, (lbl, cname, tt, yaw, pitch, ty, zm) in enumerate(specs):
        panel = render_view(geo, tex, anims["animations"][cname], tt, yaw, pitch, (276, 404), lbl, ty, zm)
        sheet.paste(panel, (i * 283 + 4, 8))
    out = PREVIEW_DIR / "red_flower_blade_gecko_views.png"
    sheet.save(out)

    print(f"Wrote {GEO_PATH} ({len(geo['minecraft:geometry'][0]['bones'])} bones)")
    print(f"Wrote {ANIM_PATH} ({len(anims['animations'])} clips)")
    print(f"Wrote {TEX_PATH} and {GLOW_PATH}")
    print(f"Wrote {out}")


if __name__ == "__main__":
    main()
