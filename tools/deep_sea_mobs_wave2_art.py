"""Generate GeckoLib 4 models, 256x256 pixel-art textures + emissive glow layers,
animations, and studio previews for the 3 newly approved Deep Sea enemies:
  - solarion:deep_sea_angler (Abyssal Anglerfish / 深海チョウチンアンコウ)
  - solarion:deep_sea_jellyfish (Abyssal Violet Jellyfish / 深海紫クラゲ)
  - solarion:deep_sea_isopod (Abyssal Giant Isopod / 深海ダイオウグソクムシ)

Run from repo root: python tools/deep_sea_mobs_wave2_art.py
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


def box_uv_rects(u: int, v: int, w: int, h: int, d: int):
    return {
        "east": (u, v + d, d, h),
        "north": (u + d, v + d, w, h),
        "west": (u + d + w, v + d, d, h),
        "south": (u + 2 * d + w, v + d, w, h),
        "up": (u + d, v, w, d),
        "down": (u + d + w, v, w, d),
    }


def paint_box(img: Image.Image, u: int, v: int, w: int, h: int, d: int, fn) -> None:
    px = img.load()
    for face, (x0, y0, rw, rh) in box_uv_rects(u, v, w, h, d).items():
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


# Unified Deep Sea Purple palette
IND_0 = hx("#131028")
IND_1 = hx("#221b40")
IND_2 = hx("#382861")
IND_3 = hx("#523a8a")
VIO_0 = hx("#29153f")
VIO_1 = hx("#4a256e")
VIO_2 = hx("#733ba0")
VIO_3 = hx("#a566d6")
VIO_4 = hx("#d7a3f7")
SLATE_0 = hx("#4f466e")
SLATE_1 = hx("#7c72a3")
SLATE_2 = hx("#b6aed6")
GLOW_C = hx("#70f2ff")
GLOW_M = hx("#ff6ce8")
GLOW_V = hx("#cf73ff")
GLOW_G = hx("#ffe77a")
GLOW_W = hx("#f8f4ff")
TOOTH = hx("#f3f0fa")


# ---------------------------------------------------------------------------
# 1. ABYSSAL ANGLERFISH (solarion:deep_sea_angler)
# ---------------------------------------------------------------------------
def build_angler():
    tex = Image.new("RGBA", (ATLAS, ATLAS), (0, 0, 0, 0))
    glow = Image.new("RGBA", (ATLAS, ATLAS), (0, 0, 0, 0))

    UV_BODY = (0, 0)         # 14x13x15 -> w=58, h=28
    UV_REAR = (62, 0)        # 10x10x8  -> w=36, h=18
    UV_JAW = (102, 0)        # 13x4x9   -> w=44, h=13
    UV_TEETH = (150, 0)      # 12x3x6   -> w=36, h=9
    UV_EYE = (190, 0)        # 2x4x4    -> w=12, h=8
    UV_STALK = (0, 32)       # 2x10x2   -> w=8, h=12
    UV_BULB = (12, 32)       # 4x4x4    -> w=16, h=8
    UV_FIN = (32, 32)        # 9x6x2    -> w=22, h=8
    UV_SPINE = (58, 32)      # 2x5x3    -> w=10, h=8
    UV_TAIL = (72, 32)       # 2x10x7   -> w=18, h=17

    def skin_fn(f, px, py, rw, rh, u, v):
        n = h2(px, py, 17)
        if f == "down":
            return SLATE_1 if n > 0.4 else SLATE_0
        if f in ("east", "west") and (px % 4 == 1 and py % 4 == 2):
            return GLOW_V
        return IND_1 if n < 0.3 else VIO_1 if n < 0.72 else VIO_2

    def fin_fn(f, px, py, rw, rh, u, v):
        if u > 0.75 or v < 0.22:
            return GLOW_M if (px + py) % 2 == 0 else VIO_4
        return VIO_2 if h2(px, py, 31) > 0.3 else IND_2

    paint_box(tex, *UV_BODY, 14, 13, 15, skin_fn)
    paint_box(tex, *UV_REAR, 10, 10, 8, skin_fn)
    paint_box(tex, *UV_JAW, 13, 4, 9, lambda f, px, py, rw, rh, u, v: SLATE_1 if f == "down" else VIO_0 if f == "up" else IND_2)
    paint_box(tex, *UV_TEETH, 12, 3, 6, lambda f, px, py, rw, rh, u, v: TOOTH if (px % 2 == 0) else IND_0)
    paint_box(tex, *UV_EYE, 2, 4, 4, lambda f, px, py, rw, rh, u, v: GLOW_G if (f in ("east", "west") and 1 <= px <= 2 and 1 <= py <= 2) else IND_0)
    paint_box(tex, *UV_STALK, 2, 10, 2, lambda f, px, py, rw, rh, u, v: GLOW_C if py % 3 == 1 else VIO_3)
    paint_box(tex, *UV_BULB, 4, 4, 4, lambda f, px, py, rw, rh, u, v: GLOW_W if (1 <= px <= 2 and 1 <= py <= 2) else GLOW_G if (px + py) % 2 == 0 else GLOW_C)
    paint_box(tex, *UV_FIN, 9, 6, 2, fin_fn)
    paint_box(tex, *UV_SPINE, 2, 5, 3, lambda f, px, py, rw, rh, u, v: GLOW_M if v < 0.3 else VIO_3)
    paint_box(tex, *UV_TAIL, 2, 10, 7, fin_fn)

    paint_box(glow, *UV_BODY, 14, 13, 15, lambda f, px, py, rw, rh, u, v: (207, 115, 255, 195) if (f in ("east", "west") and px % 4 == 1 and py % 4 == 2) else None)
    paint_box(glow, *UV_EYE, 2, 4, 4, lambda f, px, py, rw, rh, u, v: (255, 231, 122, 255) if (f in ("east", "west") and 1 <= px <= 2 and 1 <= py <= 2) else None)
    paint_box(glow, *UV_STALK, 2, 10, 2, lambda f, px, py, rw, rh, u, v: (112, 242, 255, 210) if py % 3 == 1 else None)
    paint_box(glow, *UV_BULB, 4, 4, 4, lambda f, px, py, rw, rh, u, v: (255, 248, 196, 255))
    paint_box(glow, *UV_SPINE, 2, 5, 3, lambda f, px, py, rw, rh, u, v: (255, 108, 232, 190) if v < 0.35 else None)
    paint_box(glow, *UV_TAIL, 2, 10, 7, lambda f, px, py, rw, rh, u, v: (255, 108, 232, 165) if u > 0.72 else None)

    bones = [
        {"name": "root", "pivot": [0, 9, 0]},
        {
            "name": "body", "parent": "root", "pivot": [0, 10, 0],
            "cubes": [
                {"origin": [-7, 4, -8], "size": [14, 13, 15], "uv": list(UV_BODY)},
                {"origin": [-5, 5.5, 6], "size": [10, 10, 8], "uv": list(UV_REAR)},
                # Upper needle teeth ridge inside gape
                {"origin": [-6, 6.2, -9.2], "size": [12, 3, 6], "uv": list(UV_TEETH)},
                # Glowing sunken predator eyes
                {"origin": [-7.5, 11.2, -6.5], "size": [2, 4, 4], "uv": list(UV_EYE)},
                {"origin": [5.5, 11.2, -6.5], "size": [2, 4, 4], "uv": list(UV_EYE)},
                # Dorsal amethyst spines sweeping backward
                {"origin": [-1, 16.5, -2.5], "size": [2, 5, 3], "uv": list(UV_SPINE), "pivot": [0, 16.5, -1], "rotation": [24, 0, 0]},
                {"origin": [-1, 15.8, 3.0], "size": [2, 4.5, 3], "uv": list(UV_SPINE), "pivot": [0, 15.8, 4], "rotation": [28, 0, 0]},
            ],
        },
        {
            "name": "jaw", "parent": "body", "pivot": [0, 5.5, -2.0], "rotation": [12, 0, 0],
            "cubes": [
                {"origin": [-6.5, 2.5, -11.0], "size": [13, 4, 9], "uv": list(UV_JAW)},
                {"origin": [-6.0, 5.6, -10.8], "size": [12, 3, 6], "uv": list(UV_TEETH)},
            ],
        },
        {
            "name": "lure_stalk", "parent": "body", "pivot": [0, 16.5, -5.0], "rotation": [-24, 0, 0],
            "cubes": [
                {"origin": [-1, 16.0, -6.0], "size": [2, 9.5, 2], "uv": list(UV_STALK)},
                {"origin": [-0.9, 23.5, -12.0], "size": [1.8, 2, 8.0], "uv": list(UV_STALK),
                 "pivot": [0, 24.5, -5.0], "rotation": [0, 0, 0]},
            ],
        },
        {
            "name": "lure_bulb", "parent": "lure_stalk", "pivot": [0, 23.5, -12.0],
            "cubes": [
                {"origin": [-2, 20.5, -14.0], "size": [4, 4, 4], "uv": list(UV_BULB)},
            ],
        },
        {
            "name": "fin_left", "parent": "body", "pivot": [-7, 9, -1], "rotation": [0, 24, 14],
            "cubes": [{"origin": [-15.5, 6, -2], "size": [9, 6, 2], "uv": list(UV_FIN)}],
        },
        {
            "name": "fin_right", "parent": "body", "pivot": [7, 9, -1], "rotation": [0, -24, -14],
            "cubes": [{"origin": [6.5, 6, -2], "size": [9, 6, 2], "uv": list(UV_FIN)}],
        },
        {
            "name": "tail_base", "parent": "body", "pivot": [0, 10, 13.5],
            "cubes": [{"origin": [-1, 5.5, 13.5], "size": [2, 10, 7], "uv": list(UV_TAIL)}],
        },
        {
            "name": "tail_fin", "parent": "tail_base", "pivot": [0, 10, 20.0],
            "cubes": [
                {"origin": [-0.8, 10.0, 19.5], "size": [1.6, 6.5, 5], "uv": list(UV_TAIL), "pivot": [0, 10, 20], "rotation": [-24, 0, 0]},
                {"origin": [-0.8, 4.5, 19.5], "size": [1.6, 6.5, 5], "uv": list(UV_TAIL), "pivot": [0, 10, 20], "rotation": [24, 0, 0]},
            ],
        },
    ]

    geo = {"format_version": "1.12.0", "minecraft:geometry": [{"description": {
        "identifier": "geometry.solarion.deep_sea_angler", "texture_width": ATLAS, "texture_height": ATLAS,
        "visible_bounds_width": 4, "visible_bounds_height": 3, "visible_bounds_offset": [0, 1.0, 0],
    }, "bones": bones}]}

    anims = {
        "animation.deep_sea_angler.idle": sample_clip(3.0, 0.2, True, lambda t: {
            "body": {"position": [0.0, 0.9 * sin_w(t, 3.0, 0.0), 0.0], "rotation": [2.0 * sin_w(t, 3.0, 0.3), 3.0 * sin_w(t, 3.0, 0.0), 0.0]},
            "jaw": {"rotation": [5.0 + 4.0 * max(0.0, sin_w(t, 3.0, 0.5)), 0.0, 0.0]},
            "lure_stalk": {"rotation": [6.0 * sin_w(t, 3.0, 0.2), 0.0, 6.0 * cos_w(t, 3.0, 0.1)]},
            "lure_bulb": {"scale": [1.0 + 0.14 * sin_w(t, 3.0, 0.0)] * 3},
            "fin_left": {"rotation": [0.0, 12.0 * sin_w(t, 3.0, 0.1), 0.0]},
            "fin_right": {"rotation": [0.0, -12.0 * sin_w(t, 3.0, 0.1), 0.0]},
            "tail_base": {"rotation": [0.0, 12.0 * sin_w(t, 3.0, 0.25), 0.0]},
            "tail_fin": {"rotation": [0.0, 16.0 * sin_w(t, 3.0, 0.55), 0.0]},
        }),
        "animation.deep_sea_angler.swim": sample_clip(1.2, 0.1, True, lambda t: {
            "body": {"rotation": [2.0 * sin_w(t, 1.2, 0.0), 7.0 * sin_w(t, 1.2, 0.0), 0.0]},
            "lure_stalk": {"rotation": [10.0 * sin_w(t, 1.2, 0.2), 0.0, 8.0 * cos_w(t, 1.2, 0.0)]},
            "fin_left": {"rotation": [0.0, 22.0 * sin_w(t, 1.2, 0.0), 0.0]},
            "fin_right": {"rotation": [0.0, -22.0 * sin_w(t, 1.2, 0.0), 0.0]},
            "tail_base": {"rotation": [0.0, 22.0 * sin_w(t, 1.2, 0.2), 0.0]},
            "tail_fin": {"rotation": [0.0, 28.0 * sin_w(t, 1.2, 0.45), 0.0]},
        }),
        "animation.deep_sea_angler.attack_lure": sample_clip(1.4, 0.07, "hold_on_last_frame", lambda t: {
            "lure_stalk": {"rotation": [-18.0 * smooth(t / 0.5) * (1.0 - smooth((t - 1.0) / 0.4)), 0.0, 10.0 * math.sin(t * 10.0)]},
            "lure_bulb": {"scale": [1.0 + 0.55 * smooth(t / 0.5) * (1.0 - smooth((t - 1.0) / 0.4))] * 3},
            "jaw": {"rotation": [24.0 * smooth(t / 0.6) * (1.0 - smooth((t - 1.0) / 0.4)), 0.0, 0.0]},
            "tail_base": {"rotation": [0.0, 18.0 * math.sin(t * 12.0), 0.0]},
        }),
        "animation.deep_sea_angler.attack_chomp": sample_clip(0.8, 0.05, "hold_on_last_frame", lambda t: {
            "body": {"position": [0.0, 0.0, -5.0 * smooth((t - 0.25) / 0.14) * (1.0 - smooth((t - 0.48) / 0.32))]},
            "jaw": {"rotation": [40.0 * (smooth(t / 0.24) if t < 0.24 else 1.0 - smooth((t - 0.26) / 0.14)), 0.0, 0.0]},
            "lure_stalk": {"rotation": [22.0 * smooth((t - 0.24) / 0.15) * (1.0 - smooth((t - 0.5) / 0.3)), 0.0, 0.0]},
            "tail_base": {"rotation": [0.0, 22.0 * math.sin(t * 18.0), 0.0]},
        }),
        "animation.deep_sea_angler.hurt": sample_clip(0.4, 0.05, False, lambda t: {
            "body": {"rotation": [10.0 * (1.0 - t / 0.4), -12.0 * (1.0 - t / 0.4), 0.0]},
            "jaw": {"rotation": [20.0 * (1.0 - t / 0.4), 0.0, 0.0]},
        }),
        "animation.deep_sea_angler.death": sample_clip(1.2, 0.1, "hold_on_last_frame", lambda t: {
            "body": {"position": [0.0, -2.0 * smooth(t / 1.0), 0.0], "rotation": [12.0 * smooth(t / 1.0), 0.0, 160.0 * smooth(t / 1.0)]},
            "jaw": {"rotation": [28.0 * smooth(t / 1.0), 0.0, 0.0]},
        }),
    }
    return geo, {"format_version": "1.8.0", "animations": anims}, tex, glow


# ---------------------------------------------------------------------------
# 2. ABYSSAL VIOLET JELLYFISH (solarion:deep_sea_jellyfish)
# ---------------------------------------------------------------------------
def build_jellyfish():
    tex = Image.new("RGBA", (ATLAS, ATLAS), (0, 0, 0, 0))
    glow = Image.new("RGBA", (ATLAS, ATLAS), (0, 0, 0, 0))

    UV_BELL = (0, 0)         # 14x7x14 -> w=56, h=21
    UV_CAP = (60, 0)         # 10x4x10 -> w=40, h=14
    UV_RIM = (104, 0)        # 16x3x16 -> w=64, h=19
    UV_CORE = (0, 28)        # 6x6x6   -> w=24, h=12
    UV_FRILL = (28, 28)      # 2x12x2  -> w=8, h=14
    UV_TENT = (40, 28)       # 1x16x1  -> w=4, h=17

    def bell_fn(f, px, py, rw, rh, u, v):
        if f in ("north", "south", "east", "west"):
            if v > 0.72:
                return GLOW_M if (px % 2 == 0) else GLOW_C
            if px % 3 == 0:
                return VIO_4
            return VIO_2 if h2(px, py, 23) > 0.3 else VIO_1
        return VIO_3 if math.hypot(u - 0.5, v - 0.5) < 0.35 else VIO_2

    paint_box(tex, *UV_BELL, 14, 7, 14, bell_fn)
    paint_box(tex, *UV_CAP, 10, 4, 10, lambda f, px, py, rw, rh, u, v: GLOW_V if (px + py) % 4 == 0 else VIO_3)
    paint_box(tex, *UV_RIM, 16, 3, 16, lambda f, px, py, rw, rh, u, v: GLOW_M if py == 2 else VIO_2 if (px % 2 == 0) else IND_2)
    paint_box(tex, *UV_CORE, 6, 6, 6, lambda f, px, py, rw, rh, u, v: GLOW_W if (2 <= px <= 3 and 2 <= py <= 3) else GLOW_C)
    paint_box(tex, *UV_FRILL, 2, 12, 2, lambda f, px, py, rw, rh, u, v: GLOW_M if py % 3 == 0 else VIO_3)
    paint_box(tex, *UV_TENT, 1, 16, 1, lambda f, px, py, rw, rh, u, v: GLOW_C if py > 12 else GLOW_V if py % 4 == 0 else VIO_2)

    paint_box(glow, *UV_RIM, 16, 3, 16, lambda f, px, py, rw, rh, u, v: (255, 108, 232, 230) if py == 2 else (207, 115, 255, 120))
    paint_box(glow, *UV_BELL, 14, 7, 14, lambda f, px, py, rw, rh, u, v: (112, 242, 255, 150) if (f in ("north", "south", "east", "west") and px % 3 == 0 and v > 0.3) else None)
    paint_box(glow, *UV_CORE, 6, 6, 6, lambda f, px, py, rw, rh, u, v: (160, 248, 255, 255))
    paint_box(glow, *UV_TENT, 1, 16, 1, lambda f, px, py, rw, rh, u, v: (112, 242, 255, 230) if py > 11 else None)

    bones = [
        {"name": "root", "pivot": [0, 14, 0]},
        {
            "name": "bell", "parent": "root", "pivot": [0, 22, 0],
            "cubes": [
                {"origin": [-7, 20, -7], "size": [14, 7, 14], "uv": list(UV_BELL)},
                {"origin": [-5, 26, -5], "size": [10, 4, 10], "uv": list(UV_CAP)},
                {"origin": [-8, 18, -8], "size": [16, 3, 16], "uv": list(UV_RIM)},
                # Glowing bioluminescent inner nucleus
                {"origin": [-3, 16.5, -3], "size": [6, 6, 6], "uv": list(UV_CORE)},
            ],
        },
    ]
    for i in range(4):
        ang = i * 90.0 + 45.0
        rad = math.radians(ang)
        px, pz = r3(math.sin(rad) * 2.5), r3(-math.cos(rad) * 2.5)
        bones.append({
            "name": f"frill_{i}", "parent": "bell", "pivot": [px, 18.5, pz],
            "cubes": [{"origin": [px - 1, 6.5, pz - 1], "size": [2, 12, 2], "uv": list(UV_FRILL)}],
        })
    for i in range(8):
        ang = i * 45.0
        rad = math.radians(ang)
        px, pz = r3(math.sin(rad) * 6.5), r3(-math.cos(rad) * 6.5)
        bones.append({
            "name": f"tentacle_{i}", "parent": "bell", "pivot": [px, 18.5, pz],
            "cubes": [{"origin": [px - 0.5, 2.5, pz - 0.5], "size": [1, 16, 1], "uv": list(UV_TENT)}],
        })

    geo = {"format_version": "1.12.0", "minecraft:geometry": [{"description": {
        "identifier": "geometry.solarion.deep_sea_jellyfish", "texture_width": ATLAS, "texture_height": ATLAS,
        "visible_bounds_width": 4, "visible_bounds_height": 4, "visible_bounds_offset": [0, 1.1, 0],
    }, "bones": bones}]}

    def jf_idle(t):
        sq = sin_w(t, 3.2, 0.0)
        p = {"bell": {"position": [0.0, 2.0 * sq, 0.0], "scale": [1.0 + 0.08 * sq, 1.0 - 0.07 * sq, 1.0 + 0.08 * sq]}}
        for i in range(4):
            ph = i * 0.6
            p[f"frill_{i}"] = {"rotation": [12.0 * sin_w(t, 3.2, ph), 0.0, 10.0 * cos_w(t, 3.2, ph)]}
        for i in range(8):
            ph = i * 0.35
            p[f"tentacle_{i}"] = {"rotation": [14.0 * sin_w(t, 3.2, ph), 0.0, 14.0 * cos_w(t, 3.2, ph)]}
        return p

    def jf_swim(t):
        sq = sin_w(t, 1.6, 0.0)
        p = {"bell": {"position": [0.0, 2.8 * sq, 0.0], "scale": [1.0 + 0.16 * sq, 1.0 - 0.14 * sq, 1.0 + 0.16 * sq]}}
        for i in range(4):
            p[f"frill_{i}"] = {"rotation": [18.0 * sin_w(t, 1.6, i * 0.25), 0.0, 12.0 * cos_w(t, 1.6, i * 0.25)]}
        for i in range(8):
            p[f"tentacle_{i}"] = {"rotation": [20.0 * sin_w(t, 1.6, i * 0.18), 0.0, 16.0 * cos_w(t, 1.6, i * 0.18)]}
        return p

    def jf_sting(t):
        wind = smooth(t / 0.45) if t < 0.45 else 1.0
        burst = smooth((t - 0.45) / 0.18) if t >= 0.45 else 0.0
        ret = smooth((t - 0.85) / 0.35) if t >= 0.85 else 0.0
        p = {"bell": {"scale": [
            1.0 - 0.18 * wind + 0.32 * burst - 0.14 * ret,
            1.0 + 0.18 * wind - 0.22 * burst + 0.04 * ret,
            1.0 - 0.18 * wind + 0.32 * burst - 0.14 * ret,
        ]}}
        for i in range(4):
            ang = math.radians(i * 90.0 + 45.0)
            p[f"frill_{i}"] = {"rotation": [r3(-math.cos(ang) * 44.0 * burst * (1.0 - ret)), 0.0, r3(-math.sin(ang) * 44.0 * burst * (1.0 - ret))]}
        for i in range(8):
            ang = math.radians(i * 45.0)
            flare = (-18.0 * wind * (1.0 - burst)) + (62.0 * burst * (1.0 - ret))
            p[f"tentacle_{i}"] = {"rotation": [r3(math.cos(ang) * flare), 0.0, r3(-math.sin(ang) * flare)]}
        return p

    anims = {
        "animation.deep_sea_jellyfish.idle": sample_clip(3.2, 0.2, True, jf_idle),
        "animation.deep_sea_jellyfish.swim": sample_clip(1.6, 0.1, True, jf_swim),
        "animation.deep_sea_jellyfish.attack_sting": sample_clip(1.2, 0.06, "hold_on_last_frame", jf_sting),
        "animation.deep_sea_jellyfish.hurt": sample_clip(0.4, 0.05, False, lambda t: {
            "bell": {"scale": [1.0 + 0.18 * (1.0 - t / 0.4), 1.0 - 0.16 * (1.0 - t / 0.4), 1.0 + 0.18 * (1.0 - t / 0.4)]},
        }),
        "animation.deep_sea_jellyfish.death": sample_clip(1.2, 0.1, "hold_on_last_frame", lambda t: {
            "bell": {"position": [0.0, -4.0 * smooth(t / 1.1), 0.0], "rotation": [75.0 * smooth(t / 1.1), 0.0, 18.0 * smooth(t / 1.1)], "scale": [1.0 - 0.22 * smooth(t / 1.1)] * 3},
        }),
    }
    return geo, {"format_version": "1.8.0", "animations": anims}, tex, glow


# ---------------------------------------------------------------------------
# 3. ABYSSAL GIANT ISOPOD (solarion:deep_sea_isopod)
# ---------------------------------------------------------------------------
def build_isopod():
    tex = Image.new("RGBA", (ATLAS, ATLAS), (0, 0, 0, 0))
    glow = Image.new("RGBA", (ATLAS, ATLAS), (0, 0, 0, 0))

    UV_HEAD = (0, 0)         # 14x6x9  -> w=46, h=15
    UV_SEG = (50, 0)         # 18x7x9  -> w=54, h=16
    UV_TAIL = (108, 0)       # 15x5x9  -> w=48, h=14
    UV_ANT = (0, 24)         # 1x1x12  -> w=26, h=13
    UV_LEG = (32, 24)        # 5x3x2   -> w=14, h=5

    def shell_fn(f, px, py, rw, rh, u, v):
        n = h2(px, py, 61)
        if f == "down":
            return SLATE_0
        if v < 0.15 or v > 0.85:
            return GLOW_V if (px % 3 == 0) else VIO_4
        return IND_2 if n < 0.25 else VIO_1 if n < 0.65 else SLATE_1

    def head_fn(f, px, py, rw, rh, u, v):
        if f == "north" and 1 <= py <= 2 and (1 <= px <= 3 or rw - 4 <= px <= rw - 2):
            return GLOW_C
        return shell_fn(f, px, py, rw, rh, u, v)

    paint_box(tex, *UV_HEAD, 14, 6, 9, head_fn)
    paint_box(tex, *UV_SEG, 18, 7, 9, shell_fn)
    paint_box(tex, *UV_TAIL, 15, 5, 9, shell_fn)
    paint_box(tex, *UV_ANT, 1, 1, 12, lambda f, px, py, rw, rh, u, v: GLOW_C if u < 0.25 else SLATE_2)
    paint_box(tex, *UV_LEG, 5, 3, 2, lambda f, px, py, rw, rh, u, v: IND_1 if px % 2 == 0 else VIO_2)

    paint_box(glow, *UV_HEAD, 14, 6, 9, lambda f, px, py, rw, rh, u, v: (112, 242, 255, 255) if (f == "north" and 1 <= py <= 2 and (1 <= px <= 3 or rw - 4 <= px <= rw - 2)) else None)
    paint_box(glow, *UV_SEG, 18, 7, 9, lambda f, px, py, rw, rh, u, v: (207, 115, 255, 195) if (f != "down" and (v < 0.12 or v > 0.88) and px % 3 == 0) else None)
    paint_box(glow, *UV_ANT, 1, 1, 12, lambda f, px, py, rw, rh, u, v: (112, 242, 255, 200) if u < 0.2 else None)

    bones = [
        {"name": "root", "pivot": [0, 3, 0]},
        {
            "name": "seg_1", "parent": "root", "pivot": [0, 5.5, -5.0],
            "cubes": [{"origin": [-9, 2.5, -9.0], "size": [18, 7, 9], "uv": list(UV_SEG)}],
        },
        {
            "name": "head", "parent": "seg_1", "pivot": [0, 4.5, -8.5],
            "cubes": [{"origin": [-7, 1.5, -17.0], "size": [14, 6, 9], "uv": list(UV_HEAD)}],
        },
        {
            "name": "antenna_left", "parent": "head", "pivot": [-4.5, 4.0, -16.5], "rotation": [10, -28, 0],
            "cubes": [{"origin": [-5.0, 3.5, -28.0], "size": [1, 1, 12], "uv": list(UV_ANT)}],
        },
        {
            "name": "antenna_right", "parent": "head", "pivot": [4.5, 4.0, -16.5], "rotation": [10, 28, 0],
            "cubes": [{"origin": [4.0, 3.5, -28.0], "size": [1, 1, 12], "uv": list(UV_ANT)}],
        },
        {
            "name": "seg_2", "parent": "seg_1", "pivot": [0, 5.5, 0.0],
            "cubes": [{"origin": [-9, 2.5, -0.5], "size": [18, 7, 9], "uv": list(UV_SEG)}],
        },
        {
            "name": "seg_3", "parent": "seg_2", "pivot": [0, 5.5, 8.0],
            "cubes": [{"origin": [-9, 2.5, 7.5], "size": [18, 7, 9], "uv": list(UV_SEG)}],
        },
        {
            "name": "tail_plate", "parent": "seg_3", "pivot": [0, 4.5, 16.0], "rotation": [10, 0, 0],
            "cubes": [{"origin": [-7.5, 1.5, 15.5], "size": [15, 5, 9], "uv": list(UV_TAIL)}],
        },
    ]
    for i, zpos in enumerate([-10.5, -3.5, 3.5, 10.5]):
        parent_seg = "seg_1" if i < 2 else "seg_2" if i == 2 else "seg_3"
        bones.append({
            "name": f"leg_l{i}", "parent": parent_seg, "pivot": [-8.0, 3.0, zpos], "rotation": [0, 0, 28],
            "cubes": [{"origin": [-12.5, 1.5, zpos - 1], "size": [5, 3, 2], "uv": list(UV_LEG)}],
        })
        bones.append({
            "name": f"leg_r{i}", "parent": parent_seg, "pivot": [8.0, 3.0, zpos], "rotation": [0, 0, -28],
            "cubes": [{"origin": [7.5, 1.5, zpos - 1], "size": [5, 3, 2], "uv": list(UV_LEG)}],
        })

    geo = {"format_version": "1.12.0", "minecraft:geometry": [{"description": {
        "identifier": "geometry.solarion.deep_sea_isopod", "texture_width": ATLAS, "texture_height": ATLAS,
        "visible_bounds_width": 5, "visible_bounds_height": 3, "visible_bounds_offset": [0, 0.7, 0],
    }, "bones": bones}]}

    def iso_idle(t):
        p = {
            "seg_1": {"position": [0.0, 0.35 * sin_w(t, 3.0, 0.0), 0.0]},
            "antenna_left": {"rotation": [6.0 * sin_w(t, 3.0, 0.0), 10.0 * cos_w(t, 3.0, 0.3), 0.0]},
            "antenna_right": {"rotation": [6.0 * sin_w(t, 3.0, 0.4), -10.0 * cos_w(t, 3.0, 0.7), 0.0]},
        }
        return p

    def iso_walk(t):
        p = {
            "seg_1": {"position": [0.0, 0.55 * abs(sin_w(t, 1.0, 0.0)), 0.0], "rotation": [0.0, 3.0 * sin_w(t, 1.0, 0.0), 2.5 * cos_w(t, 1.0, 0.0)]},
            "antenna_left": {"rotation": [8.0 * sin_w(t, 1.0, 0.0), 8.0 * cos_w(t, 1.0, 0.0), 0.0]},
            "antenna_right": {"rotation": [-8.0 * sin_w(t, 1.0, 0.0), -8.0 * cos_w(t, 1.0, 0.0), 0.0]},
        }
        for i in range(4):
            sw = 24.0 * sin_w(t, 1.0, i * 0.25)
            p[f"leg_l{i}"] = {"rotation": [0.0, sw, 0.0]}
            p[f"leg_r{i}"] = {"rotation": [0.0, sw, 0.0]}
        return p

    def iso_curl(t):
        c = smooth(t / 0.32) if t < 0.85 else 1.0 - smooth((t - 0.85) / 0.45)
        return {
            "seg_1": {"position": [0.0, 6.0 * c, 0.0], "rotation": [18.0 * c, 0.0, 0.0]},
            "head": {"rotation": [48.0 * c, 0.0, 0.0]},
            "seg_2": {"rotation": [-42.0 * c, 0.0, 0.0]},
            "seg_3": {"rotation": [-44.0 * c, 0.0, 0.0]},
            "tail_plate": {"rotation": [-42.0 * c, 0.0, 0.0]},
        }

    anims = {
        "animation.deep_sea_isopod.idle": sample_clip(3.0, 0.25, True, iso_idle),
        "animation.deep_sea_isopod.walk": sample_clip(1.0, 0.1, True, iso_walk),
        "animation.deep_sea_isopod.attack_ram": sample_clip(0.9, 0.06, "hold_on_last_frame", lambda t: {
            "seg_1": {"position": [0.0, 0.0, -6.0 * smooth((t - 0.25) / 0.2) * (1.0 - smooth((t - 0.55) / 0.35))], "rotation": [12.0 * smooth(t / 0.25) * (1.0 - smooth((t - 0.55) / 0.35)), 0.0, 0.0]},
            "head": {"rotation": [18.0 * smooth(t / 0.25) * (1.0 - smooth((t - 0.55) / 0.35)), 0.0, 0.0]},
        }),
        "animation.deep_sea_isopod.attack_curl": sample_clip(1.3, 0.07, "hold_on_last_frame", iso_curl),
        "animation.deep_sea_isopod.hurt": sample_clip(0.4, 0.05, False, lambda t: {
            "seg_1": {"position": [0.0, 1.2 * (1.0 - t / 0.4), 0.0], "rotation": [-8.0 * (1.0 - t / 0.4), 0.0, 0.0]},
        }),
        "animation.deep_sea_isopod.death": sample_clip(1.2, 0.1, "hold_on_last_frame", lambda t: {
            "seg_1": {"position": [0.0, 5.0 * smooth(t / 1.0), 0.0], "rotation": [0.0, 0.0, 175.0 * smooth(t / 1.0)]},
        }),
    }
    return geo, {"format_version": "1.8.0", "animations": anims}, tex, glow


# ---------------------------------------------------------------------------
# Preview Renderer
# ---------------------------------------------------------------------------
def rot_x(d):
    r = math.radians(d); c, s = math.cos(r), math.sin(r)
    return np.array([[1, 0, 0], [0, c, -s], [0, s, c]], dtype=np.float64)


def rot_y(d):
    r = math.radians(d); c, s = math.cos(r), math.sin(r)
    return np.array([[c, 0, s], [0, 1, 0], [-s, 0, c]], dtype=np.float64)


def rot_z(d):
    r = math.radians(d); c, s = math.cos(r), math.sin(r)
    return np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]], dtype=np.float64)


def mat_t(v):
    m = np.eye(4, dtype=np.float64); m[0, 3], m[1, 3], m[2, 3] = v; return m


def mat_rg(deg):
    m = np.eye(4, dtype=np.float64); m[:3, :3] = rot_z(deg[2]) @ rot_y(-deg[1]) @ rot_x(-deg[0]); return m


def eval_clip(clip, bone, ch, t):
    if not clip:
        return [1, 1, 1] if ch == "scale" else [0, 0, 0]
    tr = clip.get("bones", {}).get(bone, {}).get(ch)
    if not tr:
        return [1, 1, 1] if ch == "scale" else [0, 0, 0]
    pts = sorted((float(k), v) for k, v in tr.items())
    if t <= pts[0][0]: return list(pts[0][1])
    if t >= pts[-1][0]: return list(pts[-1][1])
    for i in range(len(pts) - 1):
        t0, v0 = pts[i]; t1, v1 = pts[i + 1]
        if t0 <= t <= t1:
            a = (t - t0) / max(1e-6, t1 - t0)
            return [v0[j] + (v1[j] - v0[j]) * a for j in range(3)]
    return list(pts[-1][1])


def sample_col(arr, rect):
    x0, y0, rw, rh = rect
    p = arr[max(0, y0):min(ATLAS, y0 + rh), max(0, x0):min(ATLAS, x0 + rw)]
    return (120, 80, 160) if p.size == 0 else tuple(int(round(c)) for c in p[..., :3].reshape(-1, 3).mean(axis=0))


def cube_faces(cube):
    ox, oy, oz = cube["origin"]; sx, sy, sz = cube["size"]
    x1, y1, z1 = ox + sx, oy + sy, oz + sz
    v = [np.array([ox, oy, oz, 1.]), np.array([x1, oy, oz, 1.]), np.array([x1, y1, oz, 1.]), np.array([ox, y1, oz, 1.]),
         np.array([ox, oy, z1, 1.]), np.array([x1, oy, z1, 1.]), np.array([x1, y1, z1, 1.]), np.array([ox, y1, z1, 1.])]
    return [("north", [v[0], v[1], v[2], v[3]]), ("south", [v[5], v[4], v[7], v[6]]),
            ("east", [v[4], v[0], v[3], v[7]]), ("west", [v[1], v[5], v[6], v[2]]),
            ("up", [v[3], v[2], v[6], v[7]]), ("down", [v[4], v[5], v[1], v[0]])]


def render_view(geo, arr, clip, t, yaw, pitch, size=(332, 364), label="", ty=12.0, zoom=5.2):
    w, h = size
    canvas = Image.new("RGB", (w, h), (16, 18, 36))
    draw = ImageDraw.Draw(canvas)
    bones = geo["minecraft:geometry"][0]["bones"]
    wm = {}
    for b in bones:
        nm = b["name"]; par = b.get("parent"); piv = b.get("pivot", [0, 0, 0]); br = b.get("rotation", [0, 0, 0])
        ar = eval_clip(clip, nm, "rotation", t); ap = eval_clip(clip, nm, "position", t); asc = eval_clip(clip, nm, "scale", t)
        loc = mat_t([-ap[0], ap[1], ap[2]]) @ mat_t(piv) @ mat_rg([br[i] + ar[i] for i in range(3)]) @ np.diag([asc[0], asc[1], asc[2], 1.]) @ mat_t([-piv[0], -piv[1], -piv[2]])
        wm[nm] = (wm[par] @ loc) if par else loc
    tgt = np.array([0., ty, 0., 1.])
    cam = np.eye(4); cam[:3, :3] = rot_x(pitch) @ rot_y(yaw)
    ld = np.array([-0.4, 0.7, -0.6]); ld /= np.linalg.norm(ld)
    quads = []; cx, cy = w * 0.5, h * 0.52
    for b in bones:
        bm = wm[b["name"]]
        for cube in b.get("cubes", []):
            cm = bm
            if "rotation" in cube:
                cp = cube.get("pivot", [0, 0, 0])
                cm = bm @ mat_t(cp) @ mat_rg(cube["rotation"]) @ mat_t([-cp[0], -cp[1], -cp[2]])
            u, v = cube["uv"]; cw, ch, cd = cube["size"]
            rects = box_uv_rects(int(u), int(v), max(1, math.ceil(cw)), max(1, math.ceil(ch)), max(1, math.ceil(cd)))
            for fn, pts in cube_faces(cube):
                wpts = [cm @ p for p in pts]; cpts = [cam @ (wp - tgt) for wp in wpts]
                wn = np.cross(wpts[1][:3] - wpts[0][:3], wpts[2][:3] - wpts[0][:3])
                nl = np.linalg.norm(wn)
                if nl < 1e-6: continue
                wn /= nl
                col = tuple(min(255, max(0, int(c * (0.62 + 0.38 * max(0., float(np.dot(wn, ld))))))) for c in sample_col(arr, rects[fn]))
                quads.append((sum(p[2] for p in cpts) / 4., [(cx + p[0] * zoom, cy - p[1] * zoom) for p in cpts], col))
    quads.sort(key=lambda q: q[0], reverse=True)
    for _, pts2d, col in quads:
        draw.polygon(pts2d, fill=col)
    if label:
        draw.rectangle([6, 6, len(label) * 7 + 16, 26], fill=(10, 12, 24))
        draw.text((12, 10), label, fill=(238, 224, 255))
    return canvas


def main() -> None:
    items = [
        ("deep_sea_angler", build_angler(), 12.0, 5.8, "idle"),
        ("deep_sea_jellyfish", build_jellyfish(), 16.0, 6.2, "idle"),
        ("deep_sea_isopod", build_isopod(), 6.0, 5.2, "idle"),
    ]
    built = {}
    for name, (geo, anim, tex, glow), ty, zm, idle_k in items:
        (GEO_DIR / f"{name}.geo.json").write_text(json.dumps(geo, indent=2), encoding="utf-8")
        (ANIM_DIR / f"{name}.animation.json").write_text(json.dumps(anim, indent=2), encoding="utf-8")
        tex.save(TEX_DIR / f"{name}.png")
        glow.save(TEX_DIR / f"{name}_glow.png")
        arr = np.array(tex.convert("RGBA"))
        built[name] = (geo, anim, arr, ty, zm)
        sheet = Image.new("RGB", (1360, 380), (10, 12, 26))
        for i, (lbl, yaw, pitch) in enumerate([("Front", 0, -10), ("Side", 90, -10), ("Back", 180, -10), ("3/4 Iso", 40, -22)]):
            sheet.paste(render_view(geo, arr, anim["animations"][f"animation.{name}.{idle_k}"], 0.0, yaw, pitch, (332, 364), lbl, ty, zm), (i * 340 + 4, 8))
        sheet.save(PREVIEW_DIR / f"{name}_views.png")

    poses = Image.new("RGB", (1360, 760), (10, 12, 26))
    specs = [
        ("Angler Idle", "deep_sea_angler", "idle", 0.0, 42, -14),
        ("Angler Lure", "deep_sea_angler", "attack_lure", 0.6, 52, -14),
        ("Angler Chomp", "deep_sea_angler", "attack_chomp", 0.24, 38, -12),
        ("Jellyfish Idle", "deep_sea_jellyfish", "idle", 0.0, 28, -12),
        ("Jellyfish Sting", "deep_sea_jellyfish", "attack_sting", 0.65, 28, -12),
        ("Isopod Walk", "deep_sea_isopod", "walk", 0.25, 48, -24),
        ("Isopod Ram", "deep_sea_isopod", "attack_ram", 0.42, 42, -20),
        ("Isopod Curl", "deep_sea_isopod", "attack_curl", 0.55, 62, -18),
    ]
    for i, (lbl, nm, cl, tt, yaw, pitch) in enumerate(specs):
        geo, anim, arr, ty, zm = built[nm]
        poses.paste(render_view(geo, arr, anim["animations"][f"animation.{nm}.{cl}"], tt, yaw, pitch, (332, 368), lbl, ty, zm), ((i % 4) * 340 + 4, (i // 4) * 378 + 6))
    poses.save(PREVIEW_DIR / "deep_sea_wave2_poses.png")
    print("Wrote deep_sea_angler, deep_sea_jellyfish, deep_sea_isopod assets and previews!")


if __name__ == "__main__":
    main()
