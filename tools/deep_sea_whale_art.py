"""Generate GeckoLib 4 model, 512x512 organic whale-skin pixel-art texture + localized
bioluminescent vein glow layer, 13 animation clips, and textured multi-angle/pose studio
previews for the Whale Boss:
  - solarion:deep_sea_whale (ザ・アビス / The Abyss)

Visual overhaul:
  - Replaced brick/masonry plate grid with organic deep-sea cetacean hide:
    multi-octave mottled indigo-violet skin, hydrodynamic counter-shading,
    weathered pale-lavender whale scars & sparse barnacle clusters, undulating
    wavy transition into a supple deep-navy pleated rorqual belly, delicate
    sinuous bioluminescent flank veins, and keratin-striated purple spines.
  - Added 3 new boss attack clips: attack_pillars, attack_barrage, attack_maelstrom.

Model is authored at geo scale where renderScale = 2.0 in DeepSeaWhaleGeoRenderer:
  1 geo unit = 2.0 / 16.0 = 0.125 world blocks (8 geo units = 1 block).
Run from repo root: python tools/deep_sea_whale_art.py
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
ARTIFACT_DIR = Path(
    r"C:\Users\tossh\.gemini\antigravity\brain\29beaf00-80b7-43be-a113-d901612868be"
)
for d in (GEO_DIR, ANIM_DIR, TEX_DIR, ARTIFACT_DIR):
    d.mkdir(parents=True, exist_ok=True)

ATLAS = 512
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


def vnoise(x: float, y: float, seed: int = 0) -> float:
    """Smooth bilinear value noise for organic cetacean mottling (zero grid lines)."""
    ix = math.floor(x)
    iy = math.floor(y)
    fx = x - ix
    fy = y - iy
    ux = fx * fx * (3.0 - 2.0 * fx)
    uy = fy * fy * (3.0 - 2.0 * fy)
    a = h2(ix, iy, seed)
    b = h2(ix + 1, iy, seed)
    c = h2(ix, iy + 1, seed)
    d = h2(ix + 1, iy + 1, seed)
    return a + (b - a) * ux + (c - a) * uy + (a - b - c + d) * ux * uy


def fbm(x: float, y: float, seed: int = 0) -> float:
    return (
        0.55 * vnoise(x, y, seed)
        + 0.30 * vnoise(x * 2.1 + 7.3, y * 2.1 - 3.1, seed + 19)
        + 0.15 * vnoise(x * 4.3 - 2.7, y * 4.3 + 5.9, seed + 47)
    )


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


# ---------------------------------------------------------------------------
# Palette: Organic Deep-Sea Indigo-Violet Whale Hide + Deep Navy Pleated Belly
# ---------------------------------------------------------------------------
# Discrete stepped whale-skin shades (smooth organic mottling, NOT bricks!)
HIDE_0 = hx("#130a24")   # deepest dorsal abyss shadow
HIDE_1 = hx("#1e123b")   # dark cetacean indigo-violet
HIDE_2 = hx("#2d1b57")   # primary mottled whale skin
HIDE_3 = hx("#402875")   # mid flank violet-indigo
HIDE_4 = hx("#583899")   # softly lit flank / callosity rim
HIDE_5 = hx("#7550b8")   # weathered sea-scar / ridge highlight

# Deep navy rorqual belly pleats
NAVY_0 = hx("#07112a")   # soft dark throat groove crease
NAVY_1 = hx("#0d204d")   # deep whale belly navy
NAVY_2 = hx("#163573")   # supple cobalt-navy belly
NAVY_3 = hx("#224b94")   # raised pleat crest
NAVY_4 = hx("#3464b3")   # subtle water-caustic rim

# Organic osteoderm spines / horns / barnacles
PUR_0 = hx("#220e3d")
PUR_1 = hx("#3c1b6b")
PUR_2 = hx("#5c2e9c")
PUR_3 = hx("#8749cf")
PUR_4 = hx("#b679f2")
PUR_5 = hx("#dfa8ff")

BONE_0 = hx("#69628a")
BONE_1 = hx("#a59ec9")
BONE_2 = hx("#e8e4fa")

EYE_CYAN = hx("#7cf6ff")
EYE_CORE = hx("#f7ffff")
GLOW_VIO = hx("#cf70ff")
GLOW_MAG = hx("#f280ff")
GLOW_BLU = hx("#58d6ff")


def is_flank_vein(face: str, uu: float, vv: float, seed: int) -> bool:
    """Delicate sinuous bioluminescent line flowing horizontally along whale flanks."""
    if face not in ("east", "west"):
        return False
    curve1 = 0.44 + 0.08 * math.sin(uu * math.pi * 2.2 + seed * 0.7)
    curve2 = 0.27 + 0.05 * math.cos(uu * math.pi * 1.8 + seed * 1.1)
    if abs(vv - curve1) < 0.030 and (0.08 < uu < 0.92):
        return True
    if abs(vv - curve2) < 0.020 and (0.20 < uu < 0.80) and math.sin(uu * 19.0 + seed) > 0.2:
        return True
    return False


def is_whale_scar(px: int, py: int, seed: int) -> bool:
    """Sparse pale-lavender giant-squid sucker scars / battle scratches on whale hide."""
    c = vnoise(px * 0.22 + py * 0.14, py * 0.48 - px * 0.10, seed + 131)
    fine = h2(px, py, seed + 77)
    return c > 0.81 and fine > 0.42


def whale_hide_fn(seed: int, allow_belly_blend: bool = True, barnacles: bool = False):
    """Authentic organic deep-sea whale hide with zero masonry/brick lines."""
    def fn(f, px, py, rw, rh, uu, vv):
        n_coarse = fbm(px * 0.11, py * 0.11, seed)
        n_mid = fbm(px * 0.26, py * 0.18, seed + 33)
        pore = h2(px, py, seed + 91)

        if f == "down":
            # Soft longitudinal navy belly grooves with organic mottling
            pleat = (px + int(round((n_coarse - 0.5) * 1.4))) % 5
            if pleat == 0:
                return NAVY_0
            if pleat == 2:
                return NAVY_3 if n_mid > 0.42 else NAVY_2
            return NAVY_1 if n_coarse < 0.45 else NAVY_2

        if f == "up":
            # Hydrodynamic dark indigo-violet dorsal skin, gently mottling outward
            dist_center = abs(uu - 0.5) * 2.0
            tone = n_coarse * 0.72 + n_mid * 0.28 + dist_center * 0.12
            if dist_center < 0.08 and n_mid > 0.58:
                return PUR_3
            if is_whale_scar(px, py, seed):
                return HIDE_5 if pore > 0.5 else HIDE_4
            if barnacles and n_coarse > 0.74 and pore > 0.88:
                return BONE_1 if pore > 0.94 else BONE_0
            if tone < 0.34:
                return HIDE_0
            if tone < 0.48:
                return HIDE_1
            if tone < 0.64:
                return HIDE_2
            if tone < 0.78:
                return HIDE_3
            return HIDE_4

        # Sides / front / back: organic counter-shading + wavy transition into navy belly
        if allow_belly_blend and f in ("east", "west"):
            wave = 0.70 + 0.06 * math.sin(uu * math.pi * 2.5 + seed) + 0.04 * (n_coarse - 0.5)
            if vv > wave:
                # Wavy dappled transition rim
                if vv < wave + 0.055:
                    return HIDE_3 if pore > 0.45 else NAVY_2
                # Supple horizontal throat/belly pleat lines
                pleat = (py + int(round((n_mid - 0.5) * 0.8))) % 4
                if pleat == 0:
                    return NAVY_0
                if pleat == 2:
                    return NAVY_3 if n_coarse > 0.35 else NAVY_2
                return NAVY_2 if n_mid > 0.42 else NAVY_1

        # Delicate glowing bioluminescent vein markings on flanks
        if is_flank_vein(f, uu, vv, seed):
            return GLOW_VIO if (px + py) % 3 != 0 else GLOW_BLU

        # Scars & sparse organic barnacle flecks
        if is_whale_scar(px, py, seed):
            return HIDE_5 if pore > 0.45 else HIDE_4
        if barnacles and n_coarse > 0.70 and pore > 0.90:
            return BONE_2 if pore > 0.97 else BONE_1

        # Smooth organic counter-shading: darker dorsal -> richer violet-indigo flank
        tone = n_coarse * 0.58 + n_mid * 0.28 + vv * 0.28
        if pore > 0.95:
            tone += 0.09
        elif pore < 0.05:
            tone -= 0.09
        if tone < 0.34:
            return HIDE_0
        if tone < 0.48:
            return HIDE_1
        if tone < 0.63:
            return HIDE_2
        if tone < 0.77:
            return HIDE_3
        return HIDE_4
    return fn


def belly_pleat_fn(seed: int):
    """Supple deep-navy rorqual ventral pleats with soft mottled shading."""
    def fn(f, px, py, rw, rh, uu, vv):
        n = fbm(px * 0.14, py * 0.14, seed)
        p = h2(px, py, seed + 55)
        if f == "up":
            return NAVY_0 if px % 4 == 0 else NAVY_1
        pleat = (px % 4) if f in ("down", "north", "south") else (py % 4)
        if pleat == 0:
            return NAVY_0 if p > 0.15 else NAVY_1
        if pleat == 1:
            return NAVY_1 if n < 0.52 else NAVY_2
        if pleat == 2:
            return NAVY_3 if n > 0.30 else NAVY_4
        return NAVY_2 if n > 0.38 else NAVY_1
    return fn


def osteoderm_spine_fn(seed: int):
    """Organic keratin-striated spiky purple dorsal armor ridges (NO brick lines)."""
    def fn(f, px, py, rw, rh, uu, vv):
        striation = fbm(px * 0.55, py * 0.12, seed)
        p = h2(px, py, seed + 17)
        if vv < 0.18:
            return PUR_5 if (striation > 0.42 or p > 0.5) else GLOW_MAG
        if vv < 0.46:
            if abs(uu - 0.5) < 0.28 and striation > 0.48:
                return GLOW_VIO if p > 0.35 else PUR_4
            return PUR_4 if striation > 0.58 else PUR_3
        if vv > 0.80:
            return HIDE_1 if p > 0.4 else PUR_0
        return PUR_2 if striation > 0.42 else PUR_1
    return fn


def organic_fin_fn(seed: int):
    """Hydrodynamic purple-navy whale flipper / fluke skin with smooth mottling (zero boxy borders)."""
    def fn(f, px, py, rw, rh, uu, vv):
        n = fbm(px * 0.14, py * 0.14, seed)
        pore = h2(px, py, seed + 61)
        if f == "down":
            return NAVY_2 if n > 0.45 else NAVY_1
        # Soft trailing/outer edge bevel only (never a 4-sided rectangle border!)
        if vv > 0.88 and n > 0.35:
            return PUR_4 if pore > 0.35 else PUR_3
        if is_whale_scar(px, py, seed):
            return HIDE_5
        # Subtle curved organic mottling (no straight % 7 lines)
        tone = n * 0.78 + vv * 0.22 + (0.06 if pore > 0.92 else -0.05 if pore < 0.08 else 0.0)
        if tone < 0.34:
            return HIDE_0
        if tone < 0.50:
            return HIDE_1
        if tone < 0.66:
            return HIDE_2
        if tone < 0.80:
            return HIDE_3
        return HIDE_4
    return fn


def hide_glow_fn(seed: int):
    """Strictly localized glowing veins along the whale's flanks & dorsal ridge."""
    def fn(f, px, py, rw, rh, uu, vv):
        if is_flank_vein(f, uu, vv, seed):
            return (207, 112, 255, 215) if (px + py) % 3 != 0 else (112, 232, 255, 210)
        if f == "up" and abs(uu - 0.5) < 0.045:
            n = fbm(px * 0.22, py * 0.18, seed + 5)
            if n > 0.68:
                return (204, 110, 255, 190)
        return None
    return fn


def belly_glow_fn(f, px, py, rw, rh, uu, vv):
    if f == "down":
        if (px % 8 == 0) and (py % 10 == 4):
            return (88, 214, 255, 180)
    return None


def spine_glow_fn(f, px, py, rw, rh, uu, vv):
    if vv < 0.16:
        return (242, 128, 255, 240)
    if vv < 0.52 and abs(uu - 0.5) < 0.20:
        n = h2(px, py, 203)
        if n > 0.45:
            return (207, 112, 255, 205)
    return None


def build_whale():
    tex = Image.new("RGBA", (ATLAS, ATLAS), (0, 0, 0, 0))
    glow = Image.new("RGBA", (ATLAS, ATLAS), (0, 0, 0, 0))

    UV_HEAD      = (0, 0)       # 56x34x48 -> 208x82
    UV_SNOUT     = (216, 0)     # 44x22x30 -> 148x52
    UV_PROW      = (372, 0)     # 34x16x16 -> 100x32
    UV_BROW      = (372, 40)    # 44x8x16  -> 120x24
    UV_JAW       = (0, 90)      # 46x15x52 -> 196x67
    UV_THROAT    = (206, 90)    # 42x13x48 -> 180x61
    UV_TEETH     = (396, 90)    # 40x6x8   -> 96x14
    UV_EYE       = (396, 112)   # 4x8x10   -> 28x18

    UV_MID       = (0, 166)     # 48x30x42 -> 180x72
    UV_REAR      = (188, 166)   # 36x24x34 -> 140x58
    UV_TAIL1     = (336, 166)   # 24x18x24 -> 96x42
    UV_TAIL2     = (336, 216)   # 14x13x20 -> 68x33

    UV_BELLY_F   = (0, 250)     # 44x12x48 -> 184x60
    UV_BELLY_M   = (192, 250)   # 36x10x38 -> 148x48
    UV_BELLY_R   = (348, 250)   # 24x8x28  -> 104x36

    UV_PEC_BASE  = (0, 320)     # 34x7x22  -> 112x29
    UV_PEC_TIP   = (120, 320)   # 28x5x16  -> 88x21
    UV_FLUKE_L   = (216, 320)   # 38x5x22  -> 120x27
    UV_FLUKE_TIP = (344, 320)   # 22x4x14  -> 72x18

    UV_SPINE_LG  = (0, 360)     # 6x14x12  -> 36x26
    UV_SPINE_TP  = (44, 360)    # 4x15x7   -> 22x22
    UV_SPINE_MD  = (74, 360)    # 5x11x10  -> 30x21
    UV_SPINE_SM  = (112, 360)   # 4x10x7   -> 22x17
    UV_THORN     = (142, 360)   # 10x5x6   -> 32x11
    UV_HORN      = (182, 360)   # 8x8x24   -> 64x32
    UV_PLATE     = (254, 360)   # 50x6x38  -> 176x44
    UV_FIN_EDGE  = (438, 360)   # 12x4x8   -> 40x12

    packed = [
        ("head", UV_HEAD, 56, 34, 48),
        ("snout", UV_SNOUT, 44, 22, 30),
        ("prow", UV_PROW, 34, 16, 16),
        ("brow", UV_BROW, 44, 8, 16),
        ("jaw", UV_JAW, 46, 15, 52),
        ("throat", UV_THROAT, 42, 13, 48),
        ("teeth", UV_TEETH, 40, 6, 8),
        ("eye", UV_EYE, 4, 8, 10),
        ("mid", UV_MID, 48, 30, 42),
        ("rear", UV_REAR, 36, 24, 34),
        ("tail1", UV_TAIL1, 24, 18, 24),
        ("tail2", UV_TAIL2, 14, 13, 20),
        ("belly_f", UV_BELLY_F, 44, 12, 48),
        ("belly_m", UV_BELLY_M, 36, 10, 38),
        ("belly_r", UV_BELLY_R, 24, 8, 28),
        ("pec_base", UV_PEC_BASE, 34, 7, 22),
        ("pec_tip", UV_PEC_TIP, 28, 5, 16),
        ("fluke_l", UV_FLUKE_L, 38, 5, 22),
        ("fluke_tip", UV_FLUKE_TIP, 22, 4, 14),
        ("spine_lg", UV_SPINE_LG, 6, 14, 12),
        ("spine_tp", UV_SPINE_TP, 4, 15, 7),
        ("spine_md", UV_SPINE_MD, 5, 11, 10),
        ("spine_sm", UV_SPINE_SM, 4, 10, 7),
        ("thorn", UV_THORN, 10, 5, 6),
        ("horn", UV_HORN, 8, 8, 24),
        ("plate", UV_PLATE, 50, 6, 38),
        ("fin_edge", UV_FIN_EDGE, 12, 4, 8),
    ]
    boxes = []
    for nm, (u, v), w, h, d in packed:
        rw, rh = 2 * (w + d), d + h
        assert u + rw <= ATLAS and v + rh <= ATLAS, f"{nm} overflows atlas: {(u, v, u+rw, v+rh)}"
        for onm, ox0, oy0, ox1, oy1 in boxes:
            assert (u + rw <= ox0 or ox1 <= u or v + rh <= oy0 or oy1 <= v), f"{nm} overlaps {onm}"
        boxes.append((nm, u, v, u + rw, v + rh))

    # Paint organic mottled deep-sea whale skin (zero masonry/brick lines!)
    paint_box(tex, *UV_HEAD, 56, 34, 48, whale_hide_fn(11, True, True))
    paint_box(tex, *UV_SNOUT, 44, 22, 30, whale_hide_fn(17, True, True))
    paint_box(tex, *UV_PROW, 34, 16, 16, whale_hide_fn(19, False, True))
    paint_box(tex, *UV_BROW, 44, 8, 16, whale_hide_fn(21, False, True))
    paint_box(tex, *UV_JAW, 46, 15, 52, lambda f, px, py, rw, rh, u, v: belly_pleat_fn(23)(f, px, py, rw, rh, u, v) if f == "down" or (f in ("east", "west") and v > 0.36) else HIDE_1 if f == "up" else whale_hide_fn(29, False, True)(f, px, py, rw, rh, u, v))
    paint_box(tex, *UV_THROAT, 42, 13, 48, belly_pleat_fn(31))
    paint_box(tex, *UV_TEETH, 40, 6, 8, lambda f, px, py, rw, rh, u, v: BONE_2 if (px % 3 != 0 and v < 0.72) else BONE_0 if px % 3 != 0 else HIDE_0)
    paint_box(tex, *UV_EYE, 4, 8, 10, lambda f, px, py, rw, rh, u, v: EYE_CORE if (f in ("east", "west") and 3 <= px <= 5 and 3 <= py <= 4) else EYE_CYAN if (f in ("east", "west") and 2 <= px <= 7 and 2 <= py <= 5) else HIDE_0)

    paint_box(tex, *UV_MID, 48, 30, 42, whale_hide_fn(37, True, False))
    paint_box(tex, *UV_REAR, 36, 24, 34, whale_hide_fn(41, True, False))
    paint_box(tex, *UV_TAIL1, 24, 18, 24, whale_hide_fn(43, True, False))
    paint_box(tex, *UV_TAIL2, 14, 13, 20, whale_hide_fn(47, False, False))

    paint_box(tex, *UV_BELLY_F, 44, 12, 48, belly_pleat_fn(53))
    paint_box(tex, *UV_BELLY_M, 36, 10, 38, belly_pleat_fn(59))
    paint_box(tex, *UV_BELLY_R, 24, 8, 28, belly_pleat_fn(61))

    paint_box(tex, *UV_PEC_BASE, 34, 7, 22, organic_fin_fn(67))
    paint_box(tex, *UV_PEC_TIP, 28, 5, 16, organic_fin_fn(71))
    paint_box(tex, *UV_FLUKE_L, 38, 5, 22, organic_fin_fn(73))
    paint_box(tex, *UV_FLUKE_TIP, 22, 4, 14, organic_fin_fn(79))

    paint_box(tex, *UV_SPINE_LG, 6, 14, 12, osteoderm_spine_fn(83))
    paint_box(tex, *UV_SPINE_TP, 4, 15, 7, osteoderm_spine_fn(85))
    paint_box(tex, *UV_SPINE_MD, 5, 11, 10, osteoderm_spine_fn(89))
    paint_box(tex, *UV_SPINE_SM, 4, 10, 7, osteoderm_spine_fn(97))
    paint_box(tex, *UV_THORN, 10, 5, 6, osteoderm_spine_fn(101))
    paint_box(tex, *UV_HORN, 8, 8, 24, osteoderm_spine_fn(103))
    paint_box(tex, *UV_PLATE, 50, 6, 38, whale_hide_fn(107, False, True))
    paint_box(tex, *UV_FIN_EDGE, 12, 4, 8, osteoderm_spine_fn(109))

    # Localized sinuous glowing veins & spine tips (keeps dark whale hide rich & organic)
    paint_box(glow, *UV_HEAD, 56, 34, 48, hide_glow_fn(11))
    paint_box(glow, *UV_SNOUT, 44, 22, 30, hide_glow_fn(17))
    paint_box(glow, *UV_MID, 48, 30, 42, hide_glow_fn(37))
    paint_box(glow, *UV_REAR, 36, 24, 34, hide_glow_fn(41))
    paint_box(glow, *UV_TAIL1, 24, 18, 24, hide_glow_fn(43))
    paint_box(glow, *UV_EYE, 4, 8, 10, lambda f, px, py, rw, rh, u, v: (250, 255, 255, 255) if (f in ("east", "west") and 3 <= px <= 5 and 3 <= py <= 4) else (124, 246, 255, 245) if (f in ("east", "west") and 2 <= px <= 7 and 2 <= py <= 5) else None)
    paint_box(glow, *UV_THROAT, 42, 13, 48, belly_glow_fn)
    paint_box(glow, *UV_BELLY_F, 44, 12, 48, belly_glow_fn)
    paint_box(glow, *UV_SPINE_LG, 6, 14, 12, spine_glow_fn)
    paint_box(glow, *UV_SPINE_TP, 4, 15, 7, spine_glow_fn)
    paint_box(glow, *UV_SPINE_MD, 5, 11, 10, spine_glow_fn)
    paint_box(glow, *UV_SPINE_SM, 4, 10, 7, spine_glow_fn)
    paint_box(glow, *UV_HORN, 8, 8, 24, lambda f, px, py, rw, rh, u, v: (242, 128, 255, 235) if f == "south" else (207, 112, 255, 175) if (py == 0 and h2(px, py, 211) > 0.45) else None)
    paint_box(glow, *UV_FLUKE_TIP, 22, 4, 14, lambda f, px, py, rw, rh, u, v: (207, 112, 255, 210) if (px == 0 or px == rw - 1) else None)
    paint_box(glow, *UV_PEC_TIP, 28, 5, 16, lambda f, px, py, rw, rh, u, v: (124, 246, 255, 195) if (f == "north" and px % 4 == 1) else None)

    def spiked_pair(uv_base, uv_tip, x_w, h_base, h_tip, z_d, y0, z_center, pitch_deg):
        return [
            {"origin": [-x_w / 2, y0, z_center - z_d / 2], "size": [x_w, h_base, z_d], "uv": list(uv_base),
             "pivot": [0, y0, z_center], "rotation": [pitch_deg, 0, 0]},
            {"origin": [-x_w * 0.34, y0 + h_base - 2, z_center - z_d * 0.25 + 2.5], "size": [x_w * 0.68, h_tip, z_d * 0.58], "uv": list(uv_tip),
             "pivot": [0, y0, z_center], "rotation": [pitch_deg + 8, 0, 0]},
        ]

    # Same proven silhouette & swept flipper/fluke orientation!
    bones = [
        {"name": "root", "pivot": [0, 32, 0]},
        {
            "name": "body_front", "parent": "root", "pivot": [0, 32, -18],
            "cubes": [
                {"origin": [-28, 18, -58], "size": [56, 34, 48], "uv": list(UV_HEAD)},
                {"origin": [-25, 48, -52], "size": [50, 6, 38], "uv": list(UV_PLATE)},
                {"origin": [-22, 24, -88], "size": [44, 22, 30], "uv": list(UV_SNOUT)},
                {"origin": [-17, 25, -102], "size": [34, 16, 16], "uv": list(UV_PROW)},
                {"origin": [-22, 44, -80], "size": [44, 8, 16], "uv": list(UV_BROW)},
                {"origin": [-22, 8, -54], "size": [44, 12, 48], "uv": list(UV_BELLY_F)},
                {"origin": [-20, 20, -86], "size": [40, 6, 8], "uv": list(UV_TEETH)},
                {"origin": [-30, 31, -57], "size": [4, 8, 10], "uv": list(UV_EYE)},
                {"origin": [26, 31, -57], "size": [4, 8, 10], "uv": list(UV_EYE)},
                {"origin": [-29, 44, -56], "size": [8, 8, 24], "uv": list(UV_HORN), "pivot": [-25, 48, -56], "rotation": [20, -28, 0]},
                {"origin": [21, 44, -56], "size": [8, 8, 24], "uv": list(UV_HORN), "pivot": [25, 48, -56], "rotation": [20, 28, 0]},
                {"origin": [-36, 27, -46], "size": [10, 5, 6], "uv": list(UV_THORN), "pivot": [-27, 29, -43], "rotation": [0, 24, -12]},
                {"origin": [26, 27, -46], "size": [10, 5, 6], "uv": list(UV_THORN), "pivot": [27, 29, -43], "rotation": [0, -24, 12]},
                {"origin": [-37, 34, -26], "size": [10, 5, 6], "uv": list(UV_THORN), "pivot": [-28, 36, -23], "rotation": [0, 26, -16]},
                {"origin": [27, 34, -26], "size": [10, 5, 6], "uv": list(UV_THORN), "pivot": [28, 36, -23], "rotation": [0, -26, 16]},
            ],
        },
        {
            "name": "jaw", "parent": "body_front", "pivot": [0, 20, -40],
            "cubes": [
                {"origin": [-23, 6, -92], "size": [46, 15, 52], "uv": list(UV_JAW)},
                {"origin": [-20, 19, -90], "size": [40, 6, 8], "uv": list(UV_TEETH)},
            ],
        },
        {
            "name": "throat", "parent": "jaw", "pivot": [0, 12, -52],
            "cubes": [{"origin": [-21, 4, -84], "size": [42, 13, 48], "uv": list(UV_THROAT)}],
        },
        {
            "name": "spine_crown_0", "parent": "body_front", "pivot": [0, 50, -48],
            "cubes": spiked_pair(UV_SPINE_LG, UV_SPINE_TP, 6, 14, 15, 12, 50, -48, 22),
        },
        {
            "name": "spine_crown_1", "parent": "body_front", "pivot": [0, 50, -24],
            "cubes": spiked_pair(UV_SPINE_MD, UV_SPINE_SM, 5, 11, 10, 10, 50, -24, 28),
        },
        {
            "name": "pectoral_left", "parent": "body_front", "pivot": [-26, 24, -28], "rotation": [0, -24, 16],
            "cubes": [
                {"origin": [-58, 20, -39], "size": [34, 7, 22], "uv": list(UV_PEC_BASE)},
                {"origin": [-46, 21.5, -43], "size": [12, 4, 8], "uv": list(UV_FIN_EDGE), "pivot": [-40, 23.5, -39], "rotation": [0, 10, 0]},
            ],
        },
        {
            "name": "pectoral_left_tip", "parent": "pectoral_left", "pivot": [-56, 23, -28], "rotation": [0, -18, 8],
            "cubes": [{"origin": [-82, 21, -35], "size": [28, 5, 16], "uv": list(UV_PEC_TIP)}],
        },
        {
            "name": "pectoral_right", "parent": "body_front", "pivot": [26, 24, -28], "rotation": [0, 24, -16],
            "cubes": [
                {"origin": [24, 20, -39], "size": [34, 7, 22], "uv": list(UV_PEC_BASE)},
                {"origin": [34, 21.5, -43], "size": [12, 4, 8], "uv": list(UV_FIN_EDGE), "pivot": [40, 23.5, -39], "rotation": [0, -10, 0]},
            ],
        },
        {
            "name": "pectoral_right_tip", "parent": "pectoral_right", "pivot": [56, 23, -28], "rotation": [0, 18, -8],
            "cubes": [{"origin": [54, 21, -35], "size": [28, 5, 16], "uv": list(UV_PEC_TIP)}],
        },
        {
            "name": "body_mid", "parent": "body_front", "pivot": [0, 32, -10],
            "cubes": [
                {"origin": [-24, 17, -12], "size": [48, 30, 42], "uv": list(UV_MID)},
                {"origin": [-18, 9, -10], "size": [36, 10, 38], "uv": list(UV_BELLY_M)},
                {"origin": [-33, 28, 4], "size": [10, 5, 6], "uv": list(UV_THORN), "pivot": [-24, 30, 7], "rotation": [0, 26, -12]},
                {"origin": [23, 28, 4], "size": [10, 5, 6], "uv": list(UV_THORN), "pivot": [24, 30, 7], "rotation": [0, -26, 12]},
            ],
        },
        {
            "name": "spine_mid_0", "parent": "body_mid", "pivot": [0, 45, 0],
            "cubes": spiked_pair(UV_SPINE_LG, UV_SPINE_TP, 6, 14, 14, 12, 45, 0, 26),
        },
        {
            "name": "spine_mid_1", "parent": "body_mid", "pivot": [0, 45, 20],
            "cubes": spiked_pair(UV_SPINE_MD, UV_SPINE_SM, 5, 11, 10, 10, 45, 20, 32),
        },
        {
            "name": "body_rear", "parent": "body_mid", "pivot": [0, 30, 28],
            "cubes": [
                {"origin": [-18, 18, 26], "size": [36, 24, 34], "uv": list(UV_REAR)},
                {"origin": [-12, 12, 28], "size": [24, 8, 28], "uv": list(UV_BELLY_R)},
                {"origin": [-26, 28, 39], "size": [10, 5, 6], "uv": list(UV_THORN), "pivot": [-18, 30, 42], "rotation": [0, 28, -12]},
                {"origin": [16, 28, 39], "size": [10, 5, 6], "uv": list(UV_THORN), "pivot": [18, 30, 42], "rotation": [0, -28, 12]},
            ],
        },
        {
            "name": "spine_rear_0", "parent": "body_rear", "pivot": [0, 40, 36],
            "cubes": spiked_pair(UV_SPINE_MD, UV_SPINE_SM, 5, 11, 10, 10, 40, 36, 32),
        },
        {
            "name": "spine_rear_1", "parent": "body_rear", "pivot": [0, 39, 52],
            "cubes": [{"origin": [-2, 39, 48], "size": [4, 10, 7], "uv": list(UV_SPINE_SM), "pivot": [0, 39, 52], "rotation": [36, 0, 0]}],
        },
        {
            "name": "tail_1", "parent": "body_rear", "pivot": [0, 30, 58],
            "cubes": [
                {"origin": [-12, 21, 56], "size": [24, 18, 24], "uv": list(UV_TAIL1)},
                {"origin": [-2, 37, 64], "size": [4, 10, 7], "uv": list(UV_SPINE_SM), "pivot": [0, 37, 68], "rotation": [40, 0, 0]},
            ],
        },
        {
            "name": "tail_2", "parent": "tail_1", "pivot": [0, 29, 78],
            "cubes": [{"origin": [-7, 22, 76], "size": [14, 13, 20], "uv": list(UV_TAIL2)}],
        },
        {
            "name": "tail_fluke", "parent": "tail_2", "pivot": [0, 28, 92],
            "cubes": [
                {"origin": [-37, 26, 89], "size": [38, 5, 22], "uv": list(UV_FLUKE_L), "pivot": [0, 28, 92], "rotation": [0, -18, 3]},
                {"origin": [-1, 26, 89], "size": [38, 5, 22], "uv": list(UV_FLUKE_L), "pivot": [0, 28, 92], "rotation": [0, 18, -3]},
                {"origin": [-51, 26.5, 96], "size": [22, 4, 14], "uv": list(UV_FLUKE_TIP), "pivot": [-32, 28.5, 100], "rotation": [0, -26, 6]},
                {"origin": [29, 26.5, 96], "size": [22, 4, 14], "uv": list(UV_FLUKE_TIP), "pivot": [32, 28.5, 100], "rotation": [0, 26, -6]},
            ],
        },
    ]

    geo = {
        "format_version": "1.12.0",
        "minecraft:geometry": [{
            "description": {
                "identifier": "geometry.solarion.deep_sea_whale",
                "texture_width": ATLAS,
                "texture_height": ATLAS,
                "visible_bounds_width": 38,
                "visible_bounds_height": 15,
                "visible_bounds_offset": [0, 4.5, 0],
            },
            "bones": bones,
        }],
    }

    # -----------------------------------------------------------------------
    # 13 Animation Clips (10 existing + 3 new: pillars, barrage, maelstrom)
    # -----------------------------------------------------------------------
    def whale_idle(t):
        P = 3.6
        return {
            "body_front": {"position": [0, 2.2 * sin_w(t, P, 0.0), 0], "rotation": [2.2 * sin_w(t, P, 0.3), 0, 1.5 * sin_w(t, P, 0.6)]},
            "jaw": {"rotation": [3.5 + 2.5 * sin_w(t, P, 0.2), 0, 0]},
            "pectoral_left": {"rotation": [0, 4.0 * sin_w(t, P, 0.2), 6.0 * sin_w(t, P, 0.0)]},
            "pectoral_right": {"rotation": [0, -4.0 * sin_w(t, P, 0.2), -6.0 * sin_w(t, P, 0.0)]},
            "body_mid": {"rotation": [3.5 * sin_w(t, P, 0.45), 0, 0]},
            "body_rear": {"rotation": [5.0 * sin_w(t, P, 0.85), 0, 0]},
            "tail_1": {"rotation": [7.0 * sin_w(t, P, 1.25), 0, 0]},
            "tail_2": {"rotation": [9.0 * sin_w(t, P, 1.65), 0, 0]},
            "tail_fluke": {"rotation": [12.0 * sin_w(t, P, 2.05), 0, 0]},
        }

    def whale_swim(t):
        P = 2.8
        return {
            "body_front": {"position": [0, 3.0 * sin_w(t, P, 0.0), 0], "rotation": [4.5 * sin_w(t, P, 0.25), 2.5 * sin_w(t, P, 0.0), 2.0 * sin_w(t, P, 0.4)]},
            "jaw": {"rotation": [2.0 * sin_w(t, P, 0.2), 0, 0]},
            "pectoral_left": {"rotation": [8.0 * sin_w(t, P, 0.3), 6.0 * cos_w(t, P, 0.0), 10.0 * sin_w(t, P, 0.1)]},
            "pectoral_right": {"rotation": [8.0 * sin_w(t, P, 0.3), -6.0 * cos_w(t, P, 0.0), -10.0 * sin_w(t, P, 0.1)]},
            "body_mid": {"rotation": [8.0 * sin_w(t, P, 0.38), 0, 0]},
            "body_rear": {"rotation": [12.0 * sin_w(t, P, 0.72), 0, 0]},
            "tail_1": {"rotation": [16.0 * sin_w(t, P, 1.08), 0, 0]},
            "tail_2": {"rotation": [20.0 * sin_w(t, P, 1.42), 0, 0]},
            "tail_fluke": {"rotation": [26.0 * sin_w(t, P, 1.78), 0, 0]},
        }

    def whale_turn(sign: float):
        def fn(t):
            P = 2.0
            bob = 1.6 * sin_w(t, P, 0.0)
            return {
                "body_front": {"position": [0, bob, 0], "rotation": [2.0 * sin_w(t, P, 0.2), sign * 6.0, sign * 14.0]},
                "pectoral_left": {"rotation": [0, sign * 10.0, sign * 14.0 + 6.0 * sin_w(t, P, 0.0)]},
                "pectoral_right": {"rotation": [0, sign * 10.0, sign * 14.0 - 6.0 * sin_w(t, P, 0.0)]},
                "body_mid": {"rotation": [4.0 * sin_w(t, P, 0.3), sign * 10.0, 0]},
                "body_rear": {"rotation": [7.0 * sin_w(t, P, 0.6), sign * 13.0, 0]},
                "tail_1": {"rotation": [10.0 * sin_w(t, P, 0.9), sign * 15.0, 0]},
                "tail_2": {"rotation": [13.0 * sin_w(t, P, 1.2), sign * 12.0, 0]},
                "tail_fluke": {"rotation": [16.0 * sin_w(t, P, 1.45), sign * 8.0, 0]},
            }
        return fn

    def whale_rush(t):
        if t < 1.4:
            u = smooth(t / 1.4)
            fold, lunge, flare = u, 0.0, u
        elif t < 2.5:
            u = (t - 1.4) / 1.1
            fold, lunge, flare = 1.0, 1.0, 1.0 - 0.25 * u
        else:
            u = smooth((t - 2.5) / 0.7)
            fold, lunge, flare = 1.0 - u, 1.0 - u, 0.75 * (1.0 - u)
        vib = math.sin(t * 24.0) * 6.0 * lunge
        return {
            "body_front": {"position": [0, 0, -4.0 * lunge + 3.0 * (fold - lunge)], "rotation": [3.0 * (fold - lunge), 0, 0]},
            "pectoral_left": {"rotation": [0, -32.0 * fold, -12.0 * fold]},
            "pectoral_right": {"rotation": [0, 32.0 * fold, 12.0 * fold]},
            "pectoral_left_tip": {"rotation": [0, -18.0 * fold, 0]},
            "pectoral_right_tip": {"rotation": [0, 18.0 * fold, 0]},
            "jaw": {"rotation": [10.0 * lunge, 0, 0]},
            "spine_crown_0": {"scale": [1.0 + 0.14 * flare, 1.0 + 0.34 * flare, 1.0 + 0.14 * flare]},
            "spine_crown_1": {"scale": [1.0 + 0.12 * flare, 1.0 + 0.30 * flare, 1.0 + 0.12 * flare]},
            "spine_mid_0": {"scale": [1.0 + 0.14 * flare, 1.0 + 0.36 * flare, 1.0 + 0.14 * flare]},
            "spine_mid_1": {"scale": [1.0 + 0.12 * flare, 1.0 + 0.30 * flare, 1.0 + 0.12 * flare]},
            "spine_rear_0": {"scale": [1.0 + 0.12 * flare, 1.0 + 0.28 * flare, 1.0 + 0.12 * flare]},
            "body_mid": {"rotation": [vib * 0.4, 0, 0]},
            "tail_1": {"rotation": [vib * 1.4, 0, 0]},
            "tail_2": {"rotation": [vib * 2.0, 0, 0]},
            "tail_fluke": {"rotation": [vib * 2.6, 0, 0]},
        }

    def whale_tail_sweep(t):
        if t < 1.1:
            u = smooth(t / 1.1)
            yaw_b, yaw_t, bank = -14.0 * u, -28.0 * u, -16.0 * u
        elif t < 1.8:
            u = smooth((t - 1.1) / 0.7)
            yaw_b = -14.0 + 38.0 * u
            yaw_t = -28.0 + 66.0 * u
            bank = -16.0 + 36.0 * u
        else:
            u = smooth((t - 1.8) / 0.8)
            yaw_b, yaw_t, bank = 24.0 * (1.0 - u), 38.0 * (1.0 - u), 20.0 * (1.0 - u)
        return {
            "body_front": {"rotation": [0, -yaw_b * 0.4, bank * 0.5]},
            "body_mid": {"rotation": [0, yaw_b, bank * 0.3]},
            "body_rear": {"rotation": [0, yaw_t * 0.75, 0]},
            "tail_1": {"rotation": [0, yaw_t * 0.95, 0]},
            "tail_2": {"rotation": [0, yaw_t * 0.85, 0]},
            "tail_fluke": {"rotation": [0, yaw_t * 0.65, bank * 0.6]},
            "pectoral_left": {"rotation": [0, 14.0, -bank * 0.4]},
            "pectoral_right": {"rotation": [0, -14.0, -bank * 0.4]},
        }

    def whale_roar(t):
        if t < 1.2:
            u = smooth(t / 1.2)
            open_k, swell, pulse = u, u, 0.0
        elif t < 2.0:
            open_k = 1.0
            swell = 1.0 + 0.25 * math.sin((t - 1.2) * 20.0)
            pulse = 1.0
        else:
            u = smooth((t - 2.0) / 0.8)
            open_k, swell, pulse = 1.0 - u, 1.0 - u, 1.0 - u
        return {
            "body_front": {"rotation": [-12.0 * open_k + 4.0 * pulse * math.sin(t * 18.0), 0, 0]},
            "jaw": {"rotation": [40.0 * open_k, 0, 0]},
            "throat": {"scale": [1.0 + 0.32 * swell, 1.0 + 0.55 * swell, 1.0 + 0.14 * swell]},
            "pectoral_left": {"rotation": [-12.0 * open_k, -14.0 * open_k, 22.0 * pulse]},
            "pectoral_right": {"rotation": [-12.0 * open_k, 14.0 * open_k, -22.0 * pulse]},
            "spine_crown_0": {"scale": [1.0, 1.0 + 0.28 * swell, 1.0]},
            "spine_mid_0": {"scale": [1.0, 1.0 + 0.25 * swell, 1.0]},
            "tail_1": {"rotation": [8.0 * pulse * math.sin(t * 14.0), 0, 0]},
            "tail_fluke": {"rotation": [12.0 * pulse * math.sin(t * 14.0), 0, 0]},
        }

    # NEW 4: Abyssal Light Pillars (3.0s = 60t): arched ascent, wings spread, spines flare
    def whale_pillars(t):
        if t < 1.2:
            u = smooth(t / 1.2)
            lift, arch, flare = u, u, u
        elif t < 2.3:
            u = (t - 1.2) / 1.1
            lift = 1.0 + 0.12 * math.sin(u * math.pi)
            arch = 1.0
            flare = 1.0 + 0.28 * math.sin(u * math.pi * 2.0)
        else:
            u = smooth((t - 2.3) / 0.7)
            lift, arch, flare = 1.0 - u, 1.0 - u, 1.0 - u
        return {
            "body_front": {"position": [0, 6.0 * lift, 0], "rotation": [-10.0 * arch, 0, 0]},
            "pectoral_left": {"rotation": [-10.0 * arch, 18.0 * arch, 18.0 * arch]},
            "pectoral_right": {"rotation": [-10.0 * arch, -18.0 * arch, -18.0 * arch]},
            "jaw": {"rotation": [14.0 * arch, 0, 0]},
            "spine_crown_0": {"scale": [1.0 + 0.12 * flare, 1.0 + 0.42 * flare, 1.0 + 0.12 * flare]},
            "spine_crown_1": {"scale": [1.0 + 0.12 * flare, 1.0 + 0.42 * flare, 1.0 + 0.12 * flare]},
            "spine_mid_0": {"scale": [1.0 + 0.12 * flare, 1.0 + 0.45 * flare, 1.0 + 0.12 * flare]},
            "spine_mid_1": {"scale": [1.0 + 0.12 * flare, 1.0 + 0.40 * flare, 1.0 + 0.12 * flare]},
            "spine_rear_0": {"scale": [1.0 + 0.12 * flare, 1.0 + 0.36 * flare, 1.0 + 0.12 * flare]},
            "body_mid": {"rotation": [8.0 * arch, 0, 0]},
            "body_rear": {"rotation": [8.0 * arch, 0, 0]},
            "tail_1": {"rotation": [-10.0 * arch, 0, 0]},
            "tail_fluke": {"rotation": [-14.0 * arch, 0, 0]},
        }

    # NEW 5: Spine Orb Barrage (2.8s = 56t): traveling tail->head spine ripple
    def whale_barrage(t):
        def wave(delay):
            u = (t - delay) / 0.55
            return math.sin(clamp01(u) * math.pi) if 0.0 <= u <= 1.0 else 0.0
        env = smooth(t / 0.5) * (1.0 - smooth((t - 2.2) / 0.6))
        return {
            "body_front": {"position": [0, 1.8 * math.sin(t * 4.5) * env, 0], "rotation": [5.0 * math.sin(t * 5.0) * env, 0, 0]},
            "body_mid": {"rotation": [9.0 * math.sin(t * 5.0 - 0.6) * env, 0, 0]},
            "body_rear": {"rotation": [12.0 * math.sin(t * 5.0 - 1.2) * env, 0, 0]},
            "tail_1": {"rotation": [15.0 * math.sin(t * 5.0 - 1.8) * env, 0, 0]},
            "pectoral_left": {"rotation": [12.0 * env, -12.0 * env, 14.0 * math.sin(t * 6.0) * env]},
            "pectoral_right": {"rotation": [12.0 * env, 12.0 * env, -14.0 * math.sin(t * 6.0) * env]},
            "spine_rear_0": {"scale": [1.0 + 0.25 * wave(0.5), 1.0 + 0.65 * wave(0.5), 1.0 + 0.25 * wave(0.5)]},
            "spine_mid_1": {"scale": [1.0 + 0.25 * wave(0.85), 1.0 + 0.65 * wave(0.85), 1.0 + 0.25 * wave(0.85)]},
            "spine_mid_0": {"scale": [1.0 + 0.25 * wave(1.2), 1.0 + 0.70 * wave(1.2), 1.0 + 0.25 * wave(1.2)]},
            "spine_crown_1": {"scale": [1.0 + 0.25 * wave(1.55), 1.0 + 0.70 * wave(1.55), 1.0 + 0.25 * wave(1.55)]},
            "spine_crown_0": {"scale": [1.0 + 0.25 * wave(1.9), 1.0 + 0.75 * wave(1.9), 1.0 + 0.25 * wave(1.9)]},
        }

    # NEW 6: Abyssal Light Maelstrom (3.6s = 72t): deep banking coil + implosion burst
    def whale_maelstrom(t):
        if t < 2.1:
            u = smooth(t / 2.1)
            coil, open_k, flare = u, u, u
        elif t < 2.8:
            u = smooth((t - 2.1) / 0.7)
            coil = 1.0 - 1.35 * u
            open_k = 1.0
            flare = 1.0 + 0.35 * math.sin(u * math.pi)
        else:
            u = smooth((t - 2.8) / 0.8)
            coil = -0.35 * (1.0 - u)
            open_k = 1.0 - u
            flare = 1.0 - u
        return {
            "body_front": {"position": [0, 3.5 * coil, 0], "rotation": [-14.0 * open_k, 16.0 * coil, 18.0 * coil]},
            "jaw": {"rotation": [42.0 * open_k, 0, 0]},
            "throat": {"scale": [1.0 + 0.36 * open_k, 1.0 + 0.60 * open_k, 1.0 + 0.16 * open_k]},
            "pectoral_left": {"rotation": [-10.0 * open_k, 20.0 * coil, 24.0 * open_k]},
            "pectoral_right": {"rotation": [-10.0 * open_k, -20.0 * coil, -24.0 * open_k]},
            "body_mid": {"rotation": [8.0 * open_k, 18.0 * coil, 0]},
            "body_rear": {"rotation": [12.0 * open_k, 20.0 * coil, 0]},
            "tail_1": {"rotation": [14.0 * open_k, 22.0 * coil, 0]},
            "tail_fluke": {"rotation": [18.0 * open_k, 14.0 * coil, 0]},
            "spine_crown_0": {"scale": [1.0, 1.0 + 0.38 * flare, 1.0]},
            "spine_mid_0": {"scale": [1.0, 1.0 + 0.38 * flare, 1.0]},
        }

    def whale_returning(t):
        P = 2.4
        return {
            "body_front": {"position": [0, 1.8 * sin_w(t, P, 0.0), 0], "rotation": [2.5 * sin_w(t, P, 0.2), 0, 1.5 * sin_w(t, P, 0.5)]},
            "pectoral_left": {"rotation": [5.0 * sin_w(t, P, 0.2), 4.0, 8.0 * sin_w(t, P, 0.0)]},
            "pectoral_right": {"rotation": [5.0 * sin_w(t, P, 0.2), -4.0, -8.0 * sin_w(t, P, 0.0)]},
            "body_mid": {"rotation": [5.0 * sin_w(t, P, 0.35), 0, 0]},
            "body_rear": {"rotation": [8.0 * sin_w(t, P, 0.7), 0, 0]},
            "tail_1": {"rotation": [11.0 * sin_w(t, P, 1.05), 0, 0]},
            "tail_2": {"rotation": [14.0 * sin_w(t, P, 1.4), 0, 0]},
            "tail_fluke": {"rotation": [18.0 * sin_w(t, P, 1.75), 0, 0]},
        }

    def whale_hurt(t):
        u = 1.0 - t / 0.5
        return {
            "body_front": {"rotation": [-7.0 * u, 6.0 * u, -8.0 * u]},
            "jaw": {"rotation": [16.0 * u, 0, 0]},
        }

    def whale_death(t):
        u = smooth(t / 2.6)
        return {
            "body_front": {"position": [0, -14.0 * u, 0], "rotation": [14.0 * u, 0, 48.0 * u]},
            "jaw": {"rotation": [26.0 * u, 0, 0]},
            "pectoral_left": {"rotation": [0, 10.0 * u, -30.0 * u]},
            "pectoral_right": {"rotation": [0, -10.0 * u, 30.0 * u]},
            "body_mid": {"rotation": [-6.0 * u, 0, 0]},
            "body_rear": {"rotation": [-8.0 * u, 0, 0]},
            "tail_1": {"rotation": [-12.0 * u, 0, 0]},
            "tail_fluke": {"rotation": [-10.0 * u, 0, 0]},
        }

    anims = {
        "animation.deep_sea_whale.idle": sample_clip(3.6, 0.3, True, whale_idle),
        "animation.deep_sea_whale.swim": sample_clip(2.8, 0.2, True, whale_swim),
        "animation.deep_sea_whale.turn_left": sample_clip(2.0, 0.2, True, whale_turn(-1.0)),
        "animation.deep_sea_whale.turn_right": sample_clip(2.0, 0.2, True, whale_turn(1.0)),
        "animation.deep_sea_whale.attack_rush": sample_clip(3.2, 0.16, "hold_on_last_frame", whale_rush),
        "animation.deep_sea_whale.attack_tail_sweep": sample_clip(2.6, 0.13, "hold_on_last_frame", whale_tail_sweep),
        "animation.deep_sea_whale.attack_roar": sample_clip(2.8, 0.14, "hold_on_last_frame", whale_roar),
        "animation.deep_sea_whale.attack_pillars": sample_clip(3.0, 0.15, "hold_on_last_frame", whale_pillars),
        "animation.deep_sea_whale.attack_barrage": sample_clip(2.8, 0.14, "hold_on_last_frame", whale_barrage),
        "animation.deep_sea_whale.attack_maelstrom": sample_clip(3.6, 0.18, "hold_on_last_frame", whale_maelstrom),
        "animation.deep_sea_whale.returning": sample_clip(2.4, 0.2, True, whale_returning),
        "animation.deep_sea_whale.hurt": sample_clip(0.5, 0.05, False, whale_hurt),
        "animation.deep_sea_whale.death": sample_clip(3.0, 0.2, "hold_on_last_frame", whale_death),
    }

    return geo, {"format_version": "1.8.0", "animations": anims}, tex, glow


# ---------------------------------------------------------------------------
# Textured Z-Buffer Studio Preview Renderer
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


def cube_faces(cube):
    ox, oy, oz = cube["origin"]; sx, sy, sz = cube["size"]
    x1, y1, z1 = ox + sx, oy + sy, oz + sz
    v = [np.array([ox, oy, oz, 1.]), np.array([x1, oy, oz, 1.]), np.array([x1, y1, oz, 1.]), np.array([ox, y1, oz, 1.]),
         np.array([ox, oy, z1, 1.]), np.array([x1, oy, z1, 1.]), np.array([x1, y1, z1, 1.]), np.array([ox, y1, z1, 1.])]
    return [
        ("north", [v[3], v[2], v[1], v[0]]),
        ("south", [v[6], v[7], v[4], v[5]]),
        ("east",  [v[7], v[3], v[0], v[4]]),
        ("west",  [v[2], v[6], v[5], v[1]]),
        ("up",    [v[7], v[6], v[2], v[3]]),
        ("down",  [v[0], v[1], v[5], v[4]]),
    ]


def raster_quad(buf, zbuf, p2, z4, rect, arr, glow_arr, shade):
    h, w = zbuf.shape
    xs = [p[0] for p in p2]; ys = [p[1] for p in p2]
    x_min = max(0, int(math.floor(min(xs)))); x_max = min(w - 1, int(math.ceil(max(xs))))
    y_min = max(0, int(math.floor(min(ys)))); y_max = min(h - 1, int(math.ceil(max(ys))))
    if x_min > x_max or y_min > y_max:
        return
    u0, v0, rw, rh = rect
    tris = [(0, 1, 2, (0, 0), (1, 0), (1, 1)), (0, 2, 3, (0, 0), (1, 1), (0, 1))]
    gx = np.arange(x_min, x_max + 1, dtype=np.float64) + 0.5
    gy = np.arange(y_min, y_max + 1, dtype=np.float64) + 0.5
    px_g, py_g = np.meshgrid(gx, gy)
    for i0, i1, i2, uv0, uv1, uv2 in tris:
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
        sub_z = zbuf[y_min:y_max + 1, x_min:x_max + 1]
        vis = mask & (zv < sub_z)
        if not np.any(vis):
            continue
        tu = np.clip((w0[vis] * uv0[0] + w1[vis] * uv1[0] + w2[vis] * uv2[0]) * rw, 0, max(0, rw - 1)).astype(np.int32)
        tv = np.clip((w0[vis] * uv0[1] + w1[vis] * uv1[1] + w2[vis] * uv2[1]) * rh, 0, max(0, rh - 1)).astype(np.int32)
        base = arr[v0 + tv, u0 + tu, :3].astype(np.float64) * shade
        if glow_arr is not None:
            g_a = glow_arr[v0 + tv, u0 + tu, 3:4].astype(np.float64) / 255.0
            g_rgb = glow_arr[v0 + tv, u0 + tu, :3].astype(np.float64)
            col = np.clip(base * (1.0 - g_a * 0.45) + g_rgb * g_a * 0.95, 0, 255).astype(np.uint8)
        else:
            col = np.clip(base, 0, 255).astype(np.uint8)
        sub_buf = buf[y_min:y_max + 1, x_min:x_max + 1]
        sub_buf[vis] = col
        sub_z[vis] = zv[vis]


def render_view(geo, arr, glow_arr, clip, t, yaw, pitch, size=(420, 340), label="", ty=30.0, tz=6.0, zoom=1.65, show_player=False):
    w, h = size
    buf = np.full((h, w, 3), (10, 17, 40), dtype=np.uint8)
    zbuf = np.full((h, w), 1e9, dtype=np.float64)
    bones = geo["minecraft:geometry"][0]["bones"]
    wm = {}
    for b in bones:
        nm = b["name"]; par = b.get("parent"); piv = b.get("pivot", [0, 0, 0]); br = b.get("rotation", [0, 0, 0])
        ar = eval_clip(clip, nm, "rotation", t); ap = eval_clip(clip, nm, "position", t); asc = eval_clip(clip, nm, "scale", t)
        loc = mat_t([-ap[0], ap[1], ap[2]]) @ mat_t(piv) @ mat_rg([br[i] + ar[i] for i in range(3)]) @ np.diag([asc[0], asc[1], asc[2], 1.]) @ mat_t([-piv[0], -piv[1], -piv[2]])
        wm[nm] = (wm[par] @ loc) if par else loc
    tgt = np.array([0., ty, tz, 1.])
    cam = np.eye(4); cam[:3, :3] = rot_x(pitch) @ rot_y(yaw)
    ld = np.array([-0.42, 0.72, -0.55]); ld /= np.linalg.norm(ld)
    cx, cy = w * 0.5, h * 0.52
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
                if nl < 1e-6:
                    continue
                wn /= nl
                shade = 0.62 + 0.38 * max(0., abs(float(np.dot(wn, ld))) * 0.3 + float(np.dot(wn, ld)) * 0.7)
                p2 = [(cx + p[0] * zoom, cy - p[1] * zoom) for p in cpts]
                z4 = [p[2] for p in cpts]
                raster_quad(buf, zbuf, p2, z4, rects[fn], arr, glow_arr, shade)
    canvas = Image.fromarray(buf, "RGB")
    draw = ImageDraw.Draw(canvas)
    if show_player:
        for pc in ({"origin": [-2, 0, -110], "size": [4, 12, 4]}, {"origin": [-2, 12, -110], "size": [4, 4, 4]}):
            for _, pts in cube_faces(pc):
                cpts = [cam @ (p - tgt) for p in pts]
                draw.polygon([(cx + p[0] * zoom, cy - p[1] * zoom) for p in cpts], fill=(255, 224, 120))
    if label:
        draw.rectangle([6, 6, len(label) * 7 + 16, 26], fill=(8, 12, 26))
        draw.text((12, 10), label, fill=(238, 228, 255))
    return canvas


def main() -> None:
    geo, anim, tex, glow = build_whale()
    (GEO_DIR / "deep_sea_whale.geo.json").write_text(json.dumps(geo, indent=2), encoding="utf-8")
    (ANIM_DIR / "deep_sea_whale.animation.json").write_text(json.dumps(anim, indent=2), encoding="utf-8")
    tex.save(TEX_DIR / "deep_sea_whale.png")
    glow.save(TEX_DIR / "deep_sea_whale_glow.png")

    xs, ys, zs = [], [], []
    for b in geo["minecraft:geometry"][0]["bones"]:
        for c in b.get("cubes", []):
            ox, oy, oz = c["origin"]; sx, sy, sz = c["size"]
            xs += [ox, ox + sx]; ys += [oy, oy + sy]; zs += [oz, oz + sz]
    f = 2.0 / 16.0
    print(f"Whale geo bounds: X[{min(xs)}..{max(xs)}] Y[{min(ys)}..{max(ys)}] Z[{min(zs)}..{max(zs)}]")
    print(f"Whale world bounds (@2.0x): X[{(max(xs)-min(xs))*f:.2f}b] Y[{min(ys)*f:.2f}..{max(ys)*f:.2f} ({(max(ys)-min(ys))*f:.2f}b)] Z[{min(zs)*f:.2f}..{max(zs)*f:.2f} ({(max(zs)-min(zs))*f:.2f}b)]")

    arr = np.array(tex.convert("RGBA"))
    glow_arr = np.array(glow.convert("RGBA"))

    views = Image.new("RGB", (1290, 700), (6, 10, 24))
    view_specs = [
        ("Front", 0, -6, 2.05, False, 30, -20),
        ("Side (organic whale hide)", 90, -6, 1.52, True, 28, 4),
        ("Back", 180, -8, 2.05, False, 30, 20),
        ("Top", 90, -88, 1.44, False, 30, 4),
        ("Bottom (navy belly pleats)", 90, 82, 1.44, False, 30, 4),
        ("3/4 Hero Iso", 36, -18, 1.62, True, 28, 4),
    ]
    for i, (lbl, yaw, pitch, zm, pl, ty, tz) in enumerate(view_specs):
        img = render_view(geo, arr, glow_arr, anim["animations"]["animation.deep_sea_whale.idle"], 0.0,
                          yaw, pitch, (420, 340), lbl, ty=ty, tz=tz, zoom=zm, show_player=pl)
        views.paste(img, ((i % 3) * 428 + 4, (i // 3) * 348 + 4))
    views.save(ARTIFACT_DIR / "deep_sea_whale_views.png")

    poses = Image.new("RGB", (1290, 700), (6, 10, 24))
    pose_specs = [
        ("Rush Windup", "attack_rush", 1.3, 52, -16, 1.48),
        ("Tail Sweep", "attack_tail_sweep", 1.55, 118, -28, 1.42),
        ("Pressure Roar", "attack_roar", 1.45, 28, 10, 1.72),
        ("Light Pillars (ascend)", "attack_pillars", 1.5, 58, -14, 1.46),
        ("Spine Orb Barrage", "attack_barrage", 1.45, 62, -18, 1.48),
        ("Abyssal Maelstrom (coil)", "attack_maelstrom", 1.85, 36, -24, 1.45),
    ]
    for i, (lbl, cl, tt, yaw, pitch, zm) in enumerate(pose_specs):
        img = render_view(geo, arr, glow_arr, anim["animations"][f"animation.deep_sea_whale.{cl}"], tt,
                          yaw, pitch, (420, 340), lbl, ty=28, tz=4, zoom=zm, show_player=False)
        poses.paste(img, ((i % 3) * 428 + 4, (i // 3) * 348 + 4))
    poses.save(ARTIFACT_DIR / "deep_sea_whale_poses.png")
    print("Wrote organic-skin deep_sea_whale assets (13 clips) and previews!")


if __name__ == "__main__":
    main()
