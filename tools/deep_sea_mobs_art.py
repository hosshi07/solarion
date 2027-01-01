"""Generate GeckoLib 4 models, 256x256 pixel-art textures + emissive glow layers,
animations, and studio previews for the 2 decided Deep Sea surrounding enemies:
  - solarion:deep_sea_squid (Abyssal Violet Squid)
  - solarion:deep_sea_shark (Abyssal Violet Shark)

Run from repo root: python tools/deep_sea_mobs_art.py
"""
from __future__ import annotations

import json
import math
from pathlib import Path
from typing import Any

import numpy as np
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[1]
GEO_DIR = ROOT / "src/main/resources/assets/solarion/geo"
ANIM_DIR = ROOT / "src/main/resources/assets/solarion/animations"
TEX_DIR = ROOT / "src/main/resources/assets/solarion/textures/entity"
PREVIEW_DIR = Path(
    r"C:\Users\tossh\.gemini\antigravity\brain\29beaf00-80b7-43be-a113-d901612868be\scratch"
)
for d in (GEO_DIR, ANIM_DIR, TEX_DIR, PREVIEW_DIR):
    d.mkdir(parents=True, exist_ok=True)

ATLAS = 256
TWO_PI = math.pi * 2.0


def r3(v: float) -> float:
    return round(float(v), 3)


def clamp01(t: float) -> float:
    return max(0.0, min(1.0, t))


def smooth(t: float) -> float:
    t = clamp01(t)
    return t * t * (3.0 - 2.0 * t)


def sin_w(t: float, period: float, phase: float = 0.0) -> float:
    return math.sin(TWO_PI * (t - phase) / period)


def cos_w(t: float, period: float, phase: float = 0.0) -> float:
    return math.cos(TWO_PI * (t - phase) / period)


def hx(s: str, a: int = 255) -> tuple[int, int, int, int]:
    s = s.lstrip("#")
    return (int(s[0:2], 16), int(s[2:4], 16), int(s[4:6], 16), a)


def h2(x: int, y: int, seed: int = 0) -> float:
    n = (x * 374761393 + y * 668265263 + seed * 1442695041) & 0xFFFFFFFF
    n = ((n ^ (n >> 13)) * 1274126177) & 0xFFFFFFFF
    return ((n ^ (n >> 16)) & 0xFFFF) / 65535.0


def box_uv_rects(u: int, v: int, w: int, h: int, d: int) -> dict[str, tuple[int, int, int, int]]:
    return {
        "east": (u, v + d, d, h),
        "north": (u + d, v + d, w, h),
        "west": (u + d + w, v + d, d, h),
        "south": (u + 2 * d + w, v + d, w, h),
        "up": (u + d, v, w, d),
        "down": (u + d + w, v, w, d),
    }


def paint_box(img: Image.Image, u: int, v: int, w: int, h: int, d: int, fn) -> None:
    rects = box_uv_rects(u, v, w, h, d)
    px = img.load()
    for face, (x0, y0, rw, rh) in rects.items():
        if rw <= 0 or rh <= 0:
            continue
        for py in range(rh):
            for pxx in range(rw):
                uu = pxx / max(1, rw - 1) if rw > 1 else 0.5
                vv = py / max(1, rh - 1) if rh > 1 else 0.5
                c = fn(face, pxx, py, rw, rh, uu, vv)
                if c is not None and 0 <= x0 + pxx < ATLAS and 0 <= y0 + py < ATLAS:
                    px[x0 + pxx, y0 + py] = c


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
    return {"loop": loop, "animation_length": round(length, 3), "bones": bone_tracks}


# ---------------------------------------------------------------------------
# Palettes (Unified Deep Sea Purple + Abyssal Indigo + Bioluminescent Cyan/Magenta)
# ---------------------------------------------------------------------------
IND_0 = hx("#14122a")
IND_1 = hx("#231c42")
IND_2 = hx("#392864")
IND_3 = hx("#563b8c")
VIO_0 = hx("#2b1742")
VIO_1 = hx("#4c2670")
VIO_2 = hx("#753da3")
VIO_3 = hx("#a566d6")
VIO_4 = hx("#d49ff5")
BELLY_0 = hx("#635b8a")
BELLY_1 = hx("#938ab8")
BELLY_2 = hx("#c4bce0")
GLOW_C = hx("#70f2ff")
GLOW_M = hx("#ff6ce8")
GLOW_V = hx("#cf73ff")
GLOW_A = hx("#ffe27a")
GLOW_W = hx("#f5f0ff")
TOOTH = hx("#f0eef7")


# ---------------------------------------------------------------------------
# 1. ABYSSAL VIOLET SQUID (solarion:deep_sea_squid)
# ---------------------------------------------------------------------------
def build_squid() -> tuple[dict[str, Any], dict[str, Any], Image.Image, Image.Image]:
    tex = Image.new("RGBA", (ATLAS, ATLAS), (0, 0, 0, 0))
    glow = Image.new("RGBA", (ATLAS, ATLAS), (0, 0, 0, 0))

    UV_MANTLE = (0, 0)         # 10x14x10 -> w=40, h=24
    UV_MANTLE_MID = (44, 0)    # 8x8x8    -> w=32, h=16
    UV_MANTLE_TIP = (80, 0)    # 4x6x4    -> w=16, h=10
    UV_HEAD = (100, 0)         # 9x6x9    -> w=36, h=15
    UV_EYE = (140, 0)          # 2x4x4    -> w=12, h=8
    UV_CREST = (156, 0)        # 2x14x3   -> w=10, h=17

    UV_FIN = (0, 32)           # 9x12x2   -> w=22, h=14
    UV_ARM_A = (28, 32)        # 2x10x2   -> w=8, h=12
    UV_ARM_B = (40, 32)        # 2x7x2    -> w=8, h=9
    UV_HUNT_A = (52, 32)       # 2x14x2   -> w=8, h=16
    UV_HUNT_CLUB = (64, 32)    # 4x7x3    -> w=14, h=10

    def mantle_fn(f, px, py, rw, rh, u, v):
        n = h2(px, py, 13)
        if f in ("north", "south", "east", "west"):
            if v < 0.22:
                return VIO_3 if n > 0.35 else VIO_2
            if v > 0.80:
                return IND_1 if n > 0.3 else IND_0
            spot = (px % 4 == 2 and py % 5 == 2)
            if spot:
                return GLOW_C if (px + py) % 2 == 0 else GLOW_M
            return VIO_2 if n > 0.55 else VIO_1 if n > 0.2 else IND_2
        return VIO_3 if f == "up" else VIO_0

    def head_fn(f, px, py, rw, rh, u, v):
        n = h2(px, py, 29)
        if f == "north" and py in (2, 3) and px in (2, 3, 5, 6):
            return GLOW_V
        return IND_2 if n > 0.45 else VIO_1

    def eye_fn(f, px, py, rw, rh, u, v):
        if f in ("east", "west"):
            if 1 <= px <= 2 and 1 <= py <= 2:
                return GLOW_A if (px == 1 and py == 1) else GLOW_C
            return IND_0
        return IND_1

    def fin_fn(f, px, py, rw, rh, u, v):
        edge = u > 0.72 or u < 0.22 or v < 0.16
        if edge:
            return GLOW_M if ((px + py) % 2 == 0) else VIO_4
        return VIO_2 if h2(px, py, 41) > 0.35 else VIO_1

    def arm_fn(f, px, py, rw, rh, u, v):
        if f == "south" or f == "north":
            if py % 3 == 1:
                return GLOW_C if v > 0.65 else VIO_4
        return VIO_2 if v < 0.5 else IND_2 if h2(px, py, 53) > 0.4 else VIO_1

    def club_fn(f, px, py, rw, rh, u, v):
        if v > 0.35 and (px % 2 == 1):
            return GLOW_M
        return GLOW_C if v > 0.72 else VIO_3

    paint_box(tex, *UV_MANTLE, 10, 14, 10, mantle_fn)
    paint_box(tex, *UV_MANTLE_MID, 8, 8, 8, mantle_fn)
    paint_box(tex, *UV_MANTLE_TIP, 4, 6, 4, lambda f, px, py, rw, rh, u, v: GLOW_M if v < 0.3 else VIO_3)
    paint_box(tex, *UV_HEAD, 9, 6, 9, head_fn)
    paint_box(tex, *UV_EYE, 2, 4, 4, eye_fn)
    paint_box(tex, *UV_CREST, 2, 14, 3, lambda f, px, py, rw, rh, u, v: GLOW_C if (py % 4 < 2) else VIO_4)
    paint_box(tex, *UV_FIN, 9, 12, 2, fin_fn)
    paint_box(tex, *UV_ARM_A, 2, 10, 2, arm_fn)
    paint_box(tex, *UV_ARM_B, 2, 7, 2, arm_fn)
    paint_box(tex, *UV_HUNT_A, 2, 14, 2, arm_fn)
    paint_box(tex, *UV_HUNT_CLUB, 4, 7, 3, club_fn)

    # Emissive glow overlay (spots, crest, eyes, fin rims, hunting clubs)
    paint_box(glow, *UV_MANTLE, 10, 14, 10, lambda f, px, py, rw, rh, u, v: (
        (112, 242, 255, 210) if (f in ("north", "south", "east", "west") and px % 4 == 2 and py % 5 == 2 and (px + py) % 2 == 0)
        else (255, 108, 232, 210) if (f in ("north", "south", "east", "west") and px % 4 == 2 and py % 5 == 2)
        else None
    ))
    paint_box(glow, *UV_MANTLE_TIP, 4, 6, 4, lambda f, px, py, rw, rh, u, v: (255, 108, 232, 220) if v < 0.35 else None)
    paint_box(glow, *UV_EYE, 2, 4, 4, lambda f, px, py, rw, rh, u, v: (
        (255, 230, 122, 255) if (f in ("east", "west") and 1 <= px <= 2 and 1 <= py <= 2) else None
    ))
    paint_box(glow, *UV_CREST, 2, 14, 3, lambda f, px, py, rw, rh, u, v: (112, 242, 255, 225) if (py % 4 < 2) else None)
    paint_box(glow, *UV_FIN, 9, 12, 2, lambda f, px, py, rw, rh, u, v: (255, 108, 232, 170) if (u > 0.78 or u < 0.18) else None)
    paint_box(glow, *UV_HUNT_CLUB, 4, 7, 3, lambda f, px, py, rw, rh, u, v: (255, 108, 232, 220) if v > 0.35 else (112, 242, 255, 160))

    bones: list[dict[str, Any]] = [
        {"name": "root", "pivot": [0, 12, 0]},
        {
            "name": "body",
            "parent": "root",
            "pivot": [0, 18, 0],
            "cubes": [
                # Tapered royal-purple mantle
                {"origin": [-5, 15, -5], "size": [10, 14, 10], "uv": list(UV_MANTLE)},
                {"origin": [-4, 28, -4], "size": [8, 8, 8], "uv": list(UV_MANTLE_MID)},
                {"origin": [-2, 35, -2], "size": [4, 6, 4], "uv": list(UV_MANTLE_TIP)},
                # Glowing dorsal bioluminescent keel
                {"origin": [-1, 18, 4.5], "size": [2, 14, 3], "uv": list(UV_CREST)},
                # Lower head + side predator eyes
                {"origin": [-4.5, 10, -4.5], "size": [9, 6, 9], "uv": list(UV_HEAD)},
                {"origin": [-5.6, 11.2, -3.5], "size": [2, 4, 4], "uv": list(UV_EYE)},
                {"origin": [3.6, 11.2, -3.5], "size": [2, 4, 4], "uv": list(UV_EYE)},
            ],
        },
        {
            "name": "fin_left",
            "parent": "body",
            "pivot": [-4.5, 29, 0],
            "rotation": [0, 0, 0],
            "cubes": [
                {"origin": [-10.0, 24.5, -1], "size": [6, 10, 2], "uv": list(UV_FIN)},
                {"origin": [-14.0, 27.5, -0.8], "size": [5, 5, 1.6], "uv": list(UV_FIN),
                 "pivot": [-9.5, 29, 0], "rotation": [0, 0, -22]},
                {"origin": [-8.0, 32.5, -0.8], "size": [4, 4, 1.6], "uv": list(UV_FIN)},
            ],
        },
        {
            "name": "fin_right",
            "parent": "body",
            "pivot": [4.5, 29, 0],
            "rotation": [0, 0, 0],
            "cubes": [
                {"origin": [4.0, 24.5, -1], "size": [6, 10, 2], "uv": list(UV_FIN)},
                {"origin": [9.0, 27.5, -0.8], "size": [5, 5, 1.6], "uv": list(UV_FIN),
                 "pivot": [9.5, 29, 0], "rotation": [0, 0, 22]},
                {"origin": [4.0, 32.5, -0.8], "size": [4, 4, 1.6], "uv": list(UV_FIN)},
            ],
        },
    ]

    # 8 outer tentacles arranged radially around head bottom (y=10)
    for i in range(8):
        ang = i * 45.0
        rad = math.radians(ang)
        px = r3(math.sin(rad) * 3.2)
        pz = r3(-math.cos(rad) * 3.2)
        bones.append({
            "name": f"tentacle_{i}",
            "parent": "body",
            "pivot": [px, 10.5, pz],
            "rotation": [r3(-math.cos(rad) * 14.0), r3(ang), r3(math.sin(rad) * 10.0)],
            "cubes": [
                {"origin": [px - 1, 1.5, pz - 1], "size": [2, 10, 2], "uv": list(UV_ARM_A)},
                {"origin": [px - 1, -4.5, pz - 1], "size": [2, 7, 2], "uv": list(UV_ARM_B),
                 "pivot": [px, 1.5, pz], "rotation": [12, 0, 0]},
            ],
        })

    # 2 elongated glowing-club hunting tentacles
    for sname, sx in (("hunter_left", -2.8), ("hunter_right", 2.8)):
        bones.append({
            "name": sname,
            "parent": "body",
            "pivot": [sx, 10.5, -3.5],
            "rotation": [-18, 0, -6 if sx < 0 else 6],
            "cubes": [
                {"origin": [sx - 1, -3.0, -4.5], "size": [2, 14, 2], "uv": list(UV_HUNT_A)},
                {"origin": [sx - 2, -9.5, -5.0], "size": [4, 7, 3], "uv": list(UV_HUNT_CLUB)},
            ],
        })

    geo = {
        "format_version": "1.12.0",
        "minecraft:geometry": [{
            "description": {
                "identifier": "geometry.solarion.deep_sea_squid",
                "texture_width": ATLAS,
                "texture_height": ATLAS,
                "visible_bounds_width": 4,
                "visible_bounds_height": 4,
                "visible_bounds_offset": [0, 1.2, 0],
            },
            "bones": bones,
        }],
    }

    # Animations
    anims: dict[str, Any] = {}

    def sq_idle(t):
        p: dict[str, Any] = {
            "body": {
                "position": [0.0, 1.8 * sin_w(t, 3.2, 0.0), 0.0],
                "rotation": [10.0 + 4.0 * sin_w(t, 3.2, 0.4), 0.0, 3.5 * cos_w(t, 3.2, 0.2)],
            },
            "fin_left": {"rotation": [0.0, 14.0 * sin_w(t, 3.2, 0.0), -10.0 * cos_w(t, 3.2, 0.0)]},
            "fin_right": {"rotation": [0.0, -14.0 * sin_w(t, 3.2, 0.0), 10.0 * cos_w(t, 3.2, 0.0)]},
            "hunter_left": {"rotation": [12.0 * sin_w(t, 3.2, 0.2), 0.0, -8.0 * cos_w(t, 3.2, 0.3)]},
            "hunter_right": {"rotation": [12.0 * sin_w(t, 3.2, 0.6), 0.0, 8.0 * cos_w(t, 3.2, 0.7)]},
        }
        for i in range(8):
            ph = i * 0.40
            p[f"tentacle_{i}"] = {"rotation": [14.0 * sin_w(t, 3.2, ph), 0.0, 8.0 * cos_w(t, 3.2, ph + 0.3)]}
        return p

    def sq_swim(t):
        pulse = sin_w(t, 1.4, 0.0)
        p: dict[str, Any] = {
            "body": {
                "position": [0.0, 0.8 * pulse, 2.2 * cos_w(t, 1.4, 0.0)],
                "rotation": [58.0 + 8.0 * pulse, 0.0, 0.0],
                "scale": [1.0 + 0.12 * pulse, 1.0 - 0.08 * pulse, 1.0 + 0.12 * pulse],
            },
            "fin_left": {"rotation": [0.0, 26.0 * sin_w(t, 1.4, 0.15), -18.0 * pulse]},
            "fin_right": {"rotation": [0.0, -26.0 * sin_w(t, 1.4, 0.15), 18.0 * pulse]},
            "hunter_left": {"rotation": [18.0 * sin_w(t, 1.4, 0.25), 0.0, -5.0]},
            "hunter_right": {"rotation": [18.0 * sin_w(t, 1.4, 0.55), 0.0, 5.0]},
        }
        for i in range(8):
            ph = i * 0.18
            p[f"tentacle_{i}"] = {"rotation": [16.0 * sin_w(t, 1.4, ph), 0.0, 4.0 * cos_w(t, 1.4, ph)]}
        return p

    def sq_ink(t):
        wind = smooth(t / 0.32) if t < 0.32 else 1.0
        fire = smooth((t - 0.32) / 0.14) if t >= 0.32 else 0.0
        ret = smooth((t - 0.55) / 0.35) if t >= 0.55 else 0.0
        e = wind * (1.0 - ret)
        p: dict[str, Any] = {
            "body": {
                "position": [0.0, 0.0, 5.0 * fire * (1.0 - ret)],
                "rotation": [28.0 * wind - 44.0 * fire + 16.0 * ret, 0.0, 0.0],
                "scale": [1.0 + 0.20 * wind - 0.26 * fire + 0.06 * ret] * 3,
            },
            "fin_left": {"rotation": [0.0, 32.0 * e, 0.0]},
            "fin_right": {"rotation": [0.0, -32.0 * e, 0.0]},
            "hunter_left": {"rotation": [-42.0 * fire * (1.0 - ret), 0.0, -28.0 * e]},
            "hunter_right": {"rotation": [-42.0 * fire * (1.0 - ret), 0.0, 28.0 * e]},
        }
        for i in range(8):
            p[f"tentacle_{i}"] = {"rotation": [-36.0 * fire * (1.0 - ret) + 18.0 * wind * (1.0 - fire), 0.0, 0.0]}
        return p

    def sq_lash(t):
        wind = smooth(t / 0.26) if t < 0.26 else 1.0
        whip = smooth((t - 0.26) / 0.16) if t >= 0.26 else 0.0
        ret = smooth((t - 0.52) / 0.28) if t >= 0.52 else 0.0
        spin = -120.0 * wind + 360.0 * whip * (1.0 - ret * 0.2)
        p: dict[str, Any] = {
            "body": {"rotation": [12.0 * whip * (1.0 - ret), spin, 0.0]},
            "fin_left": {"rotation": [0.0, 30.0 * whip * (1.0 - ret), 0.0]},
            "fin_right": {"rotation": [0.0, -30.0 * whip * (1.0 - ret), 0.0]},
            "hunter_left": {"rotation": [-52.0 * whip * (1.0 - ret), 0.0, -48.0 * whip * (1.0 - ret)]},
            "hunter_right": {"rotation": [-52.0 * whip * (1.0 - ret), 0.0, 48.0 * whip * (1.0 - ret)]},
        }
        for i in range(8):
            p[f"tentacle_{i}"] = {"rotation": [-48.0 * whip * (1.0 - ret), 0.0, 22.0 * whip * (1.0 - ret)]}
        return p

    def sq_hurt(t):
        s = smooth(t / 0.08) if t < 0.08 else 1.0 - smooth((t - 0.08) / 0.32)
        p = {"body": {"rotation": [-18.0 * s, 0.0, 12.0 * s]}}
        for i in range(8):
            p[f"tentacle_{i}"] = {"rotation": [24.0 * s, 0.0, 0.0]}
        return p

    def sq_death(t):
        f = smooth(t / 1.0)
        p: dict[str, Any] = {
            "body": {"position": [0.0, -4.0 * f, 0.0], "rotation": [82.0 * f, 0.0, 22.0 * f]},
            "hunter_left": {"rotation": [-18.0 * f, 0.0, 0.0]},
            "hunter_right": {"rotation": [-18.0 * f, 0.0, 0.0]},
        }
        for i in range(8):
            p[f"tentacle_{i}"] = {"rotation": [-22.0 * f, 0.0, 0.0]}
        return p

    anims["animation.deep_sea_squid.idle"] = sample_clip(3.2, 0.2, True, sq_idle)
    anims["animation.deep_sea_squid.swim"] = sample_clip(1.4, 0.1, True, sq_swim)
    anims["animation.deep_sea_squid.attack_ink"] = sample_clip(0.9, 0.06, "hold_on_last_frame", sq_ink)
    anims["animation.deep_sea_squid.attack_lash"] = sample_clip(0.8, 0.05, "hold_on_last_frame", sq_lash)
    anims["animation.deep_sea_squid.hurt"] = sample_clip(0.4, 0.05, False, sq_hurt)
    anims["animation.deep_sea_squid.death"] = sample_clip(1.2, 0.1, "hold_on_last_frame", sq_death)

    return geo, {"format_version": "1.8.0", "animations": anims}, tex, glow


# ---------------------------------------------------------------------------
# 2. ABYSSAL VIOLET SHARK (solarion:deep_sea_shark)
# ---------------------------------------------------------------------------
def build_shark() -> tuple[dict[str, Any], dict[str, Any], Image.Image, Image.Image]:
    tex = Image.new("RGBA", (ATLAS, ATLAS), (0, 0, 0, 0))
    glow = Image.new("RGBA", (ATLAS, ATLAS), (0, 0, 0, 0))

    UV_TORSO = (0, 0)          # 12x10x20 -> w=64, h=30
    UV_SNOUT = (68, 0)         # 10x6x12  -> w=44, h=18
    UV_SNOUT_TIP = (116, 0)    # 7x4x6    -> w=26, h=10
    UV_JAW = (146, 0)          # 9x4x10   -> w=38, h=14
    UV_TEETH = (188, 0)        # 8x2x8    -> w=32, h=10

    UV_DORSAL = (0, 36)        # 2x12x11  -> w=26, h=23
    UV_DORSAL2 = (30, 36)      # 2x5x5    -> w=14, h=10
    UV_PECT = (50, 36)         # 14x2x8   -> w=44, h=10
    UV_PELVIC = (100, 36)      # 6x2x5    -> w=22, h=7

    UV_TAIL_A = (0, 64)        # 9x8x12   -> w=42, h=20
    UV_TAIL_B = (46, 64)       # 6x6x11   -> w=34, h=17
    UV_CAUDAL_UP = (86, 64)    # 2x16x8   -> w=20, h=24
    UV_CAUDAL_DN = (110, 64)   # 2x11x6   -> w=16, h=17

    def body_fn(f, px, py, rw, rh, u, v):
        n = h2(px, py, 71)
        if f == "down":
            return BELLY_1 if n > 0.35 else BELLY_0
        if f in ("east", "west"):
            # Glowing gill slits near front (low v? no, u is along Z!)
            if 0.14 <= u <= 0.34 and (px % 3 == 1) and 0.30 <= v <= 0.72:
                return GLOW_C
            if v > 0.70:
                return BELLY_1 if n > 0.4 else BELLY_0
            if v < 0.25:
                return IND_0 if n < 0.3 else IND_1
            if (px + py) % 7 == 0 and v < 0.55:
                return GLOW_V
            return VIO_2 if n > 0.55 else IND_2 if n > 0.2 else VIO_1
        return IND_1 if n < 0.4 else VIO_1 if n < 0.75 else VIO_2

    def snout_fn(f, px, py, rw, rh, u, v):
        n = h2(px, py, 83)
        if f in ("east", "west") and 0.32 <= u <= 0.50 and 0.22 <= v <= 0.45:
            return GLOW_A if (px % 2 == 0) else GLOW_M
        if f == "down":
            return BELLY_2
        return IND_2 if n > 0.4 else VIO_1

    def fin_edge_fn(f, px, py, rw, rh, u, v):
        if v < 0.22 or u > 0.78:
            return GLOW_M if (px + py) % 2 == 0 else VIO_4
        return VIO_2 if h2(px, py, 91) > 0.3 else IND_2

    paint_box(tex, *UV_TORSO, 12, 10, 20, body_fn)
    paint_box(tex, *UV_SNOUT, 10, 6, 12, snout_fn)
    paint_box(tex, *UV_SNOUT_TIP, 7, 4, 6, lambda f, px, py, rw, rh, u, v: BELLY_1 if f == "down" else IND_2)
    paint_box(tex, *UV_JAW, 9, 4, 10, lambda f, px, py, rw, rh, u, v: BELLY_2 if f in ("down", "north") else VIO_0)
    paint_box(tex, *UV_TEETH, 8, 2, 8, lambda f, px, py, rw, rh, u, v: TOOTH if (px % 2 == 0) else IND_0)
    paint_box(tex, *UV_DORSAL, 2, 12, 11, fin_edge_fn)
    paint_box(tex, *UV_DORSAL2, 2, 5, 5, fin_edge_fn)
    paint_box(tex, *UV_PECT, 14, 2, 8, fin_edge_fn)
    paint_box(tex, *UV_PELVIC, 6, 2, 5, fin_edge_fn)
    paint_box(tex, *UV_TAIL_A, 9, 8, 12, body_fn)
    paint_box(tex, *UV_TAIL_B, 6, 6, 11, body_fn)
    paint_box(tex, *UV_CAUDAL_UP, 2, 16, 8, fin_edge_fn)
    paint_box(tex, *UV_CAUDAL_DN, 2, 11, 6, fin_edge_fn)

    # Emissive glow overlay (gill slits, eyes, dorsal/pectoral/caudal luminous edges)
    paint_box(glow, *UV_TORSO, 12, 10, 20, lambda f, px, py, rw, rh, u, v: (
        (112, 242, 255, 235) if (f in ("east", "west") and 0.14 <= u <= 0.34 and px % 3 == 1 and 0.30 <= v <= 0.72)
        else (207, 115, 255, 160) if (f in ("east", "west") and (px + py) % 7 == 0 and v < 0.55)
        else None
    ))
    paint_box(glow, *UV_SNOUT, 10, 6, 12, lambda f, px, py, rw, rh, u, v: (
        (255, 226, 122, 255) if (f in ("east", "west") and 0.32 <= u <= 0.50 and 0.22 <= v <= 0.45) else None
    ))
    paint_box(glow, *UV_DORSAL, 2, 12, 11, lambda f, px, py, rw, rh, u, v: (255, 108, 232, 185) if v < 0.20 else None)
    paint_box(glow, *UV_PECT, 14, 2, 8, lambda f, px, py, rw, rh, u, v: (207, 115, 255, 155) if (u > 0.76 or u < 0.20) else None)
    paint_box(glow, *UV_CAUDAL_UP, 2, 16, 8, lambda f, px, py, rw, rh, u, v: (255, 108, 232, 195) if v < 0.22 else None)

    bones: list[dict[str, Any]] = [
        {"name": "root", "pivot": [0, 8, 0]},
        {
            "name": "body",
            "parent": "root",
            "pivot": [0, 9, 0],
            "cubes": [
                # Main muscular hydrodynamic body
                {"origin": [-6, 4, -10], "size": [12, 10, 20], "uv": list(UV_TORSO)},
                # Sleek upper snout & nose tip
                {"origin": [-5, 7, -21], "size": [10, 6, 12], "uv": list(UV_SNOUT)},
                {"origin": [-3.5, 8.2, -26.5], "size": [7, 4, 6], "uv": list(UV_SNOUT_TIP)},
                # Upper tooth ridge
                {"origin": [-4, 5.4, -19.5], "size": [8, 2, 8], "uv": list(UV_TEETH)},
            ],
        },
        {
            "name": "jaw",
            "parent": "body",
            "pivot": [0, 6.2, -10.5],
            "cubes": [
                {"origin": [-4.0, 3.6, -19.2], "size": [8, 2.8, 9.2], "uv": list(UV_JAW)},
                {"origin": [-3.6, 5.8, -18.8], "size": [7.2, 1.6, 8.0], "uv": list(UV_TEETH)},
            ],
        },
        {
            "name": "dorsal_fin",
            "parent": "body",
            "pivot": [0, 14, -2],
            "rotation": [-24, 0, 0],
            "cubes": [
                {"origin": [-1, 13.0, -5.0], "size": [2, 8.5, 9.5], "uv": list(UV_DORSAL)},
                {"origin": [-0.8, 20.5, -3.0], "size": [1.6, 5.5, 6.0], "uv": list(UV_DORSAL),
                 "pivot": [0, 20.5, 0], "rotation": [-18, 0, 0]},
            ],
        },
        {
            "name": "pectoral_left",
            "parent": "body",
            "pivot": [-6, 6.5, -6],
            "rotation": [0, 26, 16],
            "cubes": [
                {"origin": [-14.0, 5.5, -8.5], "size": [9, 2, 7.5], "uv": list(UV_PECT)},
                {"origin": [-20.5, 5.7, -7.0], "size": [7, 1.6, 4.8], "uv": list(UV_PECT)},
            ],
        },
        {
            "name": "pectoral_right",
            "parent": "body",
            "pivot": [6, 6.5, -6],
            "rotation": [0, -26, -16],
            "cubes": [
                {"origin": [5.0, 5.5, -8.5], "size": [9, 2, 7.5], "uv": list(UV_PECT)},
                {"origin": [13.5, 5.7, -7.0], "size": [7, 1.6, 4.8], "uv": list(UV_PECT)},
            ],
        },
        {
            "name": "pelvic_left",
            "parent": "body",
            "pivot": [-5, 5, 5],
            "rotation": [0, 20, 20],
            "cubes": [
                {"origin": [-10.5, 4, 3], "size": [6, 2, 5], "uv": list(UV_PELVIC)},
            ],
        },
        {
            "name": "pelvic_right",
            "parent": "body",
            "pivot": [5, 5, 5],
            "rotation": [0, -20, -20],
            "cubes": [
                {"origin": [4.5, 4, 3], "size": [6, 2, 5], "uv": list(UV_PELVIC)},
            ],
        },
        {
            "name": "tail_base",
            "parent": "body",
            "pivot": [0, 9, 9.5],
            "cubes": [
                {"origin": [-4.5, 5, 9.0], "size": [9, 8, 12], "uv": list(UV_TAIL_A)},
                {"origin": [-1, 12.5, 13.0], "size": [2, 5, 5], "uv": list(UV_DORSAL2),
                 "pivot": [0, 13, 14], "rotation": [-24, 0, 0]},
            ],
        },
        {
            "name": "tail_mid",
            "parent": "tail_base",
            "pivot": [0, 9, 20.5],
            "cubes": [
                {"origin": [-3, 6, 20.0], "size": [6, 6, 11], "uv": list(UV_TAIL_B)},
            ],
        },
        {
            "name": "tail_fin",
            "parent": "tail_mid",
            "pivot": [0, 9, 30.5],
            "cubes": [
                {"origin": [-1, 9.5, 29.0], "size": [2, 10, 7.5], "uv": list(UV_CAUDAL_UP),
                 "pivot": [0, 9, 30.5], "rotation": [-30, 0, 0]},
                {"origin": [-0.8, 18.0, 29.5], "size": [1.6, 7.5, 4.8], "uv": list(UV_CAUDAL_UP),
                 "pivot": [0, 9, 30.5], "rotation": [-38, 0, 0]},
                {"origin": [-1, 0.5, 29.0], "size": [2, 9, 5.5], "uv": list(UV_CAUDAL_DN),
                 "pivot": [0, 9, 30.5], "rotation": [28, 0, 0]},
            ],
        },
    ]

    geo = {
        "format_version": "1.12.0",
        "minecraft:geometry": [{
            "description": {
                "identifier": "geometry.solarion.deep_sea_shark",
                "texture_width": ATLAS,
                "texture_height": ATLAS,
                "visible_bounds_width": 6,
                "visible_bounds_height": 3,
                "visible_bounds_offset": [0, 0.9, 0],
            },
            "bones": bones,
        }],
    }

    anims: dict[str, Any] = {}

    def sh_idle(t):
        return {
            "body": {
                "position": [0.0, 0.8 * sin_w(t, 2.8, 0.0), 0.0],
                "rotation": [0.0, 4.0 * sin_w(t, 2.8, 0.0), 2.5 * cos_w(t, 2.8, 0.3)],
            },
            "jaw": {"rotation": [3.0 + 4.0 * max(0.0, sin_w(t, 2.8, 0.5)), 0.0, 0.0]},
            "pectoral_left": {"rotation": [0.0, 0.0, 6.0 * sin_w(t, 2.8, 0.2)]},
            "pectoral_right": {"rotation": [0.0, 0.0, -6.0 * sin_w(t, 2.8, 0.2)]},
            "tail_base": {"rotation": [0.0, 10.0 * sin_w(t, 2.8, 0.25), 0.0]},
            "tail_mid": {"rotation": [0.0, 14.0 * sin_w(t, 2.8, 0.55), 0.0]},
            "tail_fin": {"rotation": [0.0, 18.0 * sin_w(t, 2.8, 0.85), 0.0]},
        }

    def sh_swim(t):
        return {
            "body": {
                "position": [0.0, 0.5 * sin_w(t, 1.1, 0.0), 0.0],
                "rotation": [2.0 * sin_w(t, 1.1, 0.0), 7.0 * sin_w(t, 1.1, 0.0), 3.5 * cos_w(t, 1.1, 0.0)],
            },
            "jaw": {"rotation": [4.0, 0.0, 0.0]},
            "pectoral_left": {"rotation": [0.0, 0.0, 8.0 * sin_w(t, 1.1, 0.1)]},
            "pectoral_right": {"rotation": [0.0, 0.0, -8.0 * sin_w(t, 1.1, 0.1)]},
            "tail_base": {"rotation": [0.0, 18.0 * sin_w(t, 1.1, 0.15), 0.0]},
            "tail_mid": {"rotation": [0.0, 24.0 * sin_w(t, 1.1, 0.35), 0.0]},
            "tail_fin": {"rotation": [0.0, 30.0 * sin_w(t, 1.1, 0.55), 0.0]},
        }

    def sh_bite(t):
        open_j = smooth(t / 0.22) if t < 0.22 else 1.0 - smooth((t - 0.26) / 0.14)
        snap = smooth((t - 0.24) / 0.10) if t >= 0.24 else 0.0
        ret = smooth((t - 0.42) / 0.28) if t >= 0.42 else 0.0
        return {
            "body": {
                "position": [0.0, 0.0, -5.0 * snap * (1.0 - ret)],
                "rotation": [-6.0 * open_j + 8.0 * snap * (1.0 - ret), 0.0, 0.0],
            },
            "jaw": {"rotation": [36.0 * max(0.0, open_j), 0.0, 0.0]},
            "pectoral_left": {"rotation": [0.0, 18.0 * snap * (1.0 - ret), 16.0 * open_j]},
            "pectoral_right": {"rotation": [0.0, -18.0 * snap * (1.0 - ret), -16.0 * open_j]},
            "tail_base": {"rotation": [0.0, 16.0 * math.sin(t * 14.0), 0.0]},
            "tail_mid": {"rotation": [0.0, 22.0 * math.sin(t * 14.0 - 0.5), 0.0]},
            "tail_fin": {"rotation": [0.0, 28.0 * math.sin(t * 14.0 - 1.0), 0.0]},
        }

    def sh_rush(t):
        wind = smooth(t / 0.45) if t < 0.45 else 1.0
        dart = smooth((t - 0.45) / 0.18) if t >= 0.45 else 0.0
        thrash = math.sin(t * 28.0) * dart
        return {
            "body": {
                "position": [0.0, 0.0, 4.0 * wind - 10.0 * dart],
                "rotation": [0.0, 18.0 * wind * (1.0 - dart) + 8.0 * thrash, 0.0],
            },
            "jaw": {"rotation": [30.0 * wind * (1.0 - 0.2 * dart), 0.0, 0.0]},
            "pectoral_left": {"rotation": [0.0, 22.0 * dart, -14.0 * dart]},
            "pectoral_right": {"rotation": [0.0, -22.0 * dart, 14.0 * dart]},
            "tail_base": {"rotation": [0.0, -24.0 * wind * (1.0 - dart) + 26.0 * thrash, 0.0]},
            "tail_mid": {"rotation": [0.0, -30.0 * wind * (1.0 - dart) + 32.0 * math.sin(t * 28.0 - 0.5) * dart, 0.0]},
            "tail_fin": {"rotation": [0.0, -34.0 * wind * (1.0 - dart) + 38.0 * math.sin(t * 28.0 - 1.0) * dart, 0.0]},
        }

    def sh_hurt(t):
        s = smooth(t / 0.08) if t < 0.08 else 1.0 - smooth((t - 0.08) / 0.32)
        return {
            "body": {"rotation": [6.0 * s, -12.0 * s, 10.0 * s]},
            "jaw": {"rotation": [22.0 * s, 0.0, 0.0]},
            "tail_base": {"rotation": [0.0, 22.0 * s, 0.0]},
        }

    def sh_death(t):
        f = smooth(t / 1.1)
        return {
            "body": {"position": [0.0, -2.5 * f, 0.0], "rotation": [10.0 * f, 0.0, 165.0 * f]},
            "jaw": {"rotation": [18.0 * f, 0.0, 0.0]},
            "tail_base": {"rotation": [-8.0 * f, 12.0 * f, 0.0]},
            "tail_mid": {"rotation": [-10.0 * f, 10.0 * f, 0.0]},
        }

    anims["animation.deep_sea_shark.idle"] = sample_clip(2.8, 0.2, True, sh_idle)
    anims["animation.deep_sea_shark.swim"] = sample_clip(1.1, 0.1, True, sh_swim)
    anims["animation.deep_sea_shark.attack_bite"] = sample_clip(0.7, 0.05, "hold_on_last_frame", sh_bite)
    anims["animation.deep_sea_shark.attack_rush"] = sample_clip(1.1, 0.06, "hold_on_last_frame", sh_rush)
    anims["animation.deep_sea_shark.hurt"] = sample_clip(0.4, 0.05, False, sh_hurt)
    anims["animation.deep_sea_shark.death"] = sample_clip(1.3, 0.1, "hold_on_last_frame", sh_death)

    return geo, {"format_version": "1.8.0", "animations": anims}, tex, glow


# ---------------------------------------------------------------------------
# Studio Preview Renderer
# ---------------------------------------------------------------------------
def rot_x(deg):
    r = math.radians(deg); c, s = math.cos(r), math.sin(r)
    return np.array([[1, 0, 0], [0, c, -s], [0, s, c]], dtype=np.float64)


def rot_y(deg):
    r = math.radians(deg); c, s = math.cos(r), math.sin(r)
    return np.array([[c, 0, s], [0, 1, 0], [-s, 0, c]], dtype=np.float64)


def rot_z(deg):
    r = math.radians(deg); c, s = math.cos(r), math.sin(r)
    return np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]], dtype=np.float64)


def mat_trans(v):
    m = np.eye(4, dtype=np.float64)
    m[0, 3], m[1, 3], m[2, 3] = v[0], v[1], v[2]
    return m


def mat_rot_gecko(deg):
    m = np.eye(4, dtype=np.float64)
    m[:3, :3] = rot_z(deg[2]) @ rot_y(-deg[1]) @ rot_x(-deg[0])
    return m


def eval_clip(clip, bone, ch, t):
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
        t0, v0 = pts[i]; t1, v1 = pts[i + 1]
        if t0 <= t <= t1:
            a = (t - t0) / max(1e-6, t1 - t0)
            return [v0[j] + (v1[j] - v0[j]) * a for j in range(3)]
    return list(pts[-1][1])


def sample_color(arr, rect):
    x0, y0, rw, rh = rect
    patch = arr[max(0, y0):min(ATLAS, y0 + rh), max(0, x0):min(ATLAS, x0 + rw)]
    if patch.size == 0:
        return (120, 80, 160)
    return tuple(int(round(c)) for c in patch[..., :3].reshape(-1, 3).mean(axis=0))


def cube_faces(cube):
    ox, oy, oz = cube["origin"]; sx, sy, sz = cube["size"]
    x1, y1, z1 = ox + sx, oy + sy, oz + sz
    v = [
        np.array([ox, oy, oz, 1.0]), np.array([x1, oy, oz, 1.0]),
        np.array([x1, y1, oz, 1.0]), np.array([ox, y1, oz, 1.0]),
        np.array([ox, oy, z1, 1.0]), np.array([x1, oy, z1, 1.0]),
        np.array([x1, y1, z1, 1.0]), np.array([ox, y1, z1, 1.0]),
    ]
    return [
        ("north", [v[0], v[1], v[2], v[3]]), ("south", [v[5], v[4], v[7], v[6]]),
        ("east", [v[4], v[0], v[3], v[7]]), ("west", [v[1], v[5], v[6], v[2]]),
        ("up", [v[3], v[2], v[6], v[7]]), ("down", [v[4], v[5], v[1], v[0]]),
    ]


def render_view(geo, tex_arr, clip, t, yaw, pitch, size=(332, 360), label="", target_y=14.0, zoom=5.2):
    w, h = size
    canvas = Image.new("RGB", (w, h), (16, 18, 36))
    draw = ImageDraw.Draw(canvas)
    bones = geo["minecraft:geometry"][0]["bones"]
    wm = {}
    for b in bones:
        nm = b["name"]; par = b.get("parent"); piv = b.get("pivot", [0, 0, 0])
        br = b.get("rotation", [0, 0, 0])
        ar = eval_clip(clip, nm, "rotation", t)
        ap = eval_clip(clip, nm, "position", t)
        asc = eval_clip(clip, nm, "scale", t)
        local = (
            mat_trans([-ap[0], ap[1], ap[2]])
            @ mat_trans(piv)
            @ mat_rot_gecko([br[i] + ar[i] for i in range(3)])
            @ np.diag([asc[0], asc[1], asc[2], 1.0])
            @ mat_trans([-piv[0], -piv[1], -piv[2]])
        )
        wm[nm] = (wm[par] @ local) if par else local

    target = np.array([0.0, target_y, 0.0, 1.0])
    cam = np.eye(4, dtype=np.float64); cam[:3, :3] = rot_x(pitch) @ rot_y(yaw)
    ld = np.array([-0.4, 0.7, -0.6]); ld /= np.linalg.norm(ld)

    quads = []
    cx, cy = w * 0.5, h * 0.52
    for b in bones:
        bm = wm[b["name"]]
        for cube in b.get("cubes", []):
            cm = bm
            if "rotation" in cube:
                cp = cube.get("pivot", [0, 0, 0])
                cm = bm @ mat_trans(cp) @ mat_rot_gecko(cube["rotation"]) @ mat_trans([-cp[0], -cp[1], -cp[2]])
            u, v = cube["uv"]; cw, ch, cd = cube["size"]
            rects = box_uv_rects(int(u), int(v), max(1, math.ceil(cw)), max(1, math.ceil(ch)), max(1, math.ceil(cd)))
            for fn, pts in cube_faces(cube):
                wpts = [cm @ p for p in pts]
                cpts = [cam @ (wp - target) for wp in wpts]
                wn = np.cross(wpts[1][:3] - wpts[0][:3], wpts[2][:3] - wpts[0][:3])
                nl = np.linalg.norm(wn)
                if nl < 1e-6:
                    continue
                wn /= nl
                shade = 0.62 + 0.38 * max(0.0, float(np.dot(wn, ld)))
                col = tuple(min(255, max(0, int(c * shade))) for c in sample_color(tex_arr, rects[fn]))
                quads.append((sum(p[2] for p in cpts) / 4.0, [(cx + p[0] * zoom, cy - p[1] * zoom) for p in cpts], col))

    quads.sort(key=lambda q: q[0], reverse=True)
    for _, pts2d, col in quads:
        draw.polygon(pts2d, fill=col)
    if label:
        draw.rectangle([6, 6, len(label) * 7 + 16, 26], fill=(10, 12, 24))
        draw.text((12, 10), label, fill=(238, 224, 255))
    return canvas


def main() -> None:
    sq_geo, sq_anim, sq_tex, sq_glow = build_squid()
    sh_geo, sh_anim, sh_tex, sh_glow = build_shark()

    (GEO_DIR / "deep_sea_squid.geo.json").write_text(json.dumps(sq_geo, indent=2), encoding="utf-8")
    (ANIM_DIR / "deep_sea_squid.animation.json").write_text(json.dumps(sq_anim, indent=2), encoding="utf-8")
    sq_tex.save(TEX_DIR / "deep_sea_squid.png")
    sq_glow.save(TEX_DIR / "deep_sea_squid_glow.png")

    (GEO_DIR / "deep_sea_shark.geo.json").write_text(json.dumps(sh_geo, indent=2), encoding="utf-8")
    (ANIM_DIR / "deep_sea_shark.animation.json").write_text(json.dumps(sh_anim, indent=2), encoding="utf-8")
    sh_tex.save(TEX_DIR / "deep_sea_shark.png")
    sh_glow.save(TEX_DIR / "deep_sea_shark_glow.png")

    sq_arr = np.array(sq_tex.convert("RGBA"))
    sh_arr = np.array(sh_tex.convert("RGBA"))

    # Squid views
    sq_sheet = Image.new("RGB", (1360, 380), (10, 12, 26))
    for i, (lbl, yaw, pitch) in enumerate([("Front", 0, 8), ("Side", 90, 8), ("Back", 180, 8), ("3/4 Iso", 36, 16)]):
        sq_sheet.paste(render_view(sq_geo, sq_arr, sq_anim["animations"]["animation.deep_sea_squid.idle"], 0.0, yaw, pitch, (332, 364), lbl, 14.0, 5.6), (i * 340 + 4, 8))
    sq_sheet.save(PREVIEW_DIR / "deep_sea_squid_views.png")

    # Shark views
    sh_sheet = Image.new("RGB", (1360, 380), (10, 12, 26))
    for i, (lbl, yaw, pitch) in enumerate([("Front", 0, 8), ("Side", 90, 8), ("Back", 180, 8), ("3/4 Iso", 48, 16)]):
        sh_sheet.paste(render_view(sh_geo, sh_arr, sh_anim["animations"]["animation.deep_sea_shark.idle"], 0.0, yaw, pitch, (332, 364), lbl, 10.0, 4.6), (i * 340 + 4, 8))
    sh_sheet.save(PREVIEW_DIR / "deep_sea_shark_views.png")

    # Combined motion poses sheet
    poses = Image.new("RGB", (1360, 760), (10, 12, 26))
    specs = [
        ("Squid Idle", sq_geo, sq_arr, sq_anim["animations"]["animation.deep_sea_squid.idle"], 0.0, 28, 12, 14.0, 5.4),
        ("Squid Swim", sq_geo, sq_arr, sq_anim["animations"]["animation.deep_sea_squid.swim"], 0.35, 72, 12, 14.0, 5.0),
        ("Squid Ink Cast", sq_geo, sq_arr, sq_anim["animations"]["animation.deep_sea_squid.attack_ink"], 0.44, 34, 10, 14.0, 5.2),
        ("Squid Tentacle Lash", sq_geo, sq_arr, sq_anim["animations"]["animation.deep_sea_squid.attack_lash"], 0.40, 32, 14, 14.0, 5.2),
        ("Shark Idle", sh_geo, sh_arr, sh_anim["animations"]["animation.deep_sea_shark.idle"], 0.0, 55, 14, 10.0, 4.6),
        ("Shark Swim", sh_geo, sh_arr, sh_anim["animations"]["animation.deep_sea_shark.swim"], 0.3, 62, 12, 10.0, 4.6),
        ("Shark Bite", sh_geo, sh_arr, sh_anim["animations"]["animation.deep_sea_shark.attack_bite"], 0.22, 38, 10, 10.0, 4.8),
        ("Shark Rush", sh_geo, sh_arr, sh_anim["animations"]["animation.deep_sea_shark.attack_rush"], 0.65, 58, 14, 10.0, 4.4),
    ]
    for i, (lbl, geo, arr, cl, tt, yaw, pitch, ty, zm) in enumerate(specs):
        poses.paste(render_view(geo, arr, cl, tt, yaw, pitch, (332, 368), lbl, ty, zm), ((i % 4) * 340 + 4, (i // 4) * 378 + 6))
    poses.save(PREVIEW_DIR / "deep_sea_mobs_poses.png")

    print("Wrote deep_sea_squid & deep_sea_shark GeckoLib assets and previews!")


if __name__ == "__main__":
    main()
