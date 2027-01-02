"""Generate GeckoLib 4 model, 512x512 crisp pixel-art texture + localized emissive glow layer,
10 graceful animation clips, and GeckoLib-faithful multi-angle/pose studio previews for the
World Library rooftop Grand Boss:
  - solarion:library_deus_ex_machina (デウス・エクス・マキナ / Deus ex Machina)

Refined design:
  - Cute, focused porcelain human face: 2x2 anime eyes (shadowed/crisp sclera + dark-to-cyan
    vertical iris gradient), crisp lashes, rosy cheeks, ZERO mouth pixels.
  - Slightly longer ice-blue silver medium-short bob (#D4F2FF -> #5C93B5) reaching the
    collarbone/shoulders (~Y=29.5), with 3D feathered bangs, sleek slim crown hairband
    behind the bangs, and articulated side/back hair tip bones.
  - Black & ornate gold feminine robotic armor dress (corset bodice, cyan sternum core,
    flared 4-panel armor skirt, slender thigh-high heeled greaves).
  - True graceful side-saddle riding posture: BOTH legs neatly together off one side of
    the black & gold mechanical magic broom (zero straddling), right hand gripping the
    broom shaft ahead of her, left hand resting gracefully on her lap/knees.
  - Poised, restrained, sensible animations across all 10 clips with staggered gentle hair sway.
  - Preview renderer uses GeckoLib 4's exact X-negated transform convention (matching
    tools/elisabeth_geckolib_art.py) so previews match in-game Minecraft 1:1.

Run from repo root: python tools/library_deus_ex_machina_art.py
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


def box_uv_rects(u: int, v: int, w: int, h: int, d: int):
    # Standard Bedrock box UV matching Minecraft/GeckoLib 4:
    # east (+X in flipped space = char right), north (-Z = front),
    # west (-X in flipped space = char left), south (+Z = back).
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
# Palette: Ice-Blue Silver Hair + Porcelain Human Face + Obsidian/Gold Armor + Sky-Cyan Core
# ---------------------------------------------------------------------------
SKIN_0 = hx("#e5ccc2")
SKIN_1 = hx("#f3dfd7")
SKIN_2 = hx("#fbf0ea")
BLUSH  = hx("#f4c7ca")

LASH_OUT = hx("#5d7d99")
LASH_IN  = hx("#1e2940")
SCLERA_U = hx("#cbd6e2")
SCLERA_L = hx("#f6fbff")
IRIS_TOP = hx("#133457")
IRIS_BOT = hx("#5ce4ff")

# Ice-blue silver medium-short bob hair
HAIR_0 = hx("#5c93b5")
HAIR_1 = hx("#82bcdb")
HAIR_2 = hx("#b0e0f7")
HAIR_3 = hx("#d4f2ff")
HAIR_4 = hx("#f0fbff")

# Black obsidian ceramic-composite armor
OBS_0  = hx("#0d0f18")
OBS_1  = hx("#181c2b")
OBS_2  = hx("#262d42")

# Ornate brushed gold trim / mechanical frames
GOLD_0 = hx("#8a611b")
GOLD_1 = hx("#bd8e32")
GOLD_2 = hx("#e6bd5c")
GOLD_3 = hx("#ffe391")

# Glowing sky-cyan core / thruster plasma
CYAN_0 = hx("#2da8d6")
CYAN_1 = hx("#6eeeff")
CYAN_W = hx("#f4ffff")


def hair_fn(seed: int, taper_tip: bool = False, sheen_lo: float = 0.28, sheen_hi: float = 0.44):
    def fn(f, px, py, rw, rh, uu, vv):
        # Taper bottom corners on articulated hair tips for delicate anime locks
        if taper_tip and f in ("north", "south") and py == rh - 1:
            if rw >= 3 and px in (0, rw - 1):
                return (0, 0, 0, 0)
            if rw == 2 and px == 1 and seed % 2 == 0:
                return (0, 0, 0, 0)
        n = h2(px, py, seed)
        # Vertical strand shading + soft glossy highlight band
        strand = (px % 2 == 0)
        if sheen_lo < vv < sheen_hi and (strand or n > 0.35):
            return HAIR_4 if n > 0.48 else HAIR_3
        if vv > 0.82:
            return HAIR_0 if strand else HAIR_1
        if vv < 0.14:
            return HAIR_3 if n > 0.42 else HAIR_2
        return HAIR_2 if (px % 3 != 0) else HAIR_1
    return fn


def bang_fn(seed: int, cut_cols: tuple[int, ...]):
    base = hair_fn(seed, taper_tip=False, sheen_lo=0.22, sheen_hi=0.45)

    def fn(f, px, py, rw, rh, uu, vv):
        if f in ("north", "south") and py == rh - 1 and px in cut_cols:
            return (0, 0, 0, 0)
        return base(f, px, py, rw, rh, uu, vv)
    return fn


def head_fn(f, px, py, rw, rh, uu, vv):
    if f == "north":
        # Cute, focused porcelain face framed by soft ice-blue silver bob — NO mouth!
        if py <= 1:
            return HAIR_2 if px % 2 == 0 else HAIR_3
        if py == 2:
            if px in (0, 7):
                return HAIR_1
            return SKIN_2
        # Crisp brows / upper lash line
        if py == 3:
            if px in (0, 7):
                return HAIR_1
            if px in (1, 6):
                return LASH_OUT
            if px in (2, 5):
                return LASH_IN
            return SKIN_2
        # Focused 2x2 anime eyes — upper row (outer shadowed sclera + inner dark sapphire iris)
        if py == 4:
            if px in (0, 7):
                return HAIR_1
            if px in (1, 6):
                return SCLERA_U
            if px in (2, 5):
                return IRIS_TOP
            return SKIN_2
        # Focused 2x2 anime eyes — lower row (outer bright sclera + inner vivid sky-cyan iris)
        if py == 5:
            if px in (0, 7):
                return HAIR_0
            if px in (1, 6):
                return SCLERA_L
            if px in (2, 5):
                return IRIS_BOT
            return SKIN_1
        # Soft rosy blush, clean porcelain skin — NO mouth!
        if py == 6:
            if px in (0, 7):
                return SKIN_0
            if px in (1, 6):
                return BLUSH
            return SKIN_1
        # Soft chin shading
        if px in (0, 1, 6, 7):
            return SKIN_0
        return SKIN_1
    if f in ("east", "west"):
        # Side of head mostly covered by hair, subtle cheek near front edge
        front_edge = (px == rw - 1) if f == "east" else (px == 0)
        if front_edge and py >= 3:
            return SKIN_1 if py < 6 else SKIN_0
        return hair_fn(13)(f, px, py, rw, rh, uu, vv)
    return hair_fn(13)(f, px, py, rw, rh, uu, vv)


def head_glow_fn(f, px, py, rw, rh, uu, vv):
    # Selective iris-only emissive glow (NO sclera glow, preserving crisp focus!)
    if f == "north":
        if py == 4 and px in (2, 5):
            return (24, 92, 148, 190)
        if py == 5 and px in (2, 5):
            return (110, 240, 255, 255)
    return None


def obsidian_gold_armor_fn(seed: int, trim_top: bool = True, trim_bot: bool = True, circuit: bool = False):
    def fn(f, px, py, rw, rh, uu, vv):
        n = h2(px, py, seed)
        if trim_top and py == 0:
            return GOLD_3 if px % 3 == 0 else GOLD_2
        if trim_bot and py == rh - 1:
            return GOLD_2 if px % 2 == 0 else GOLD_1
        if (px == 0 or px == rw - 1) and rw >= 4 and (trim_top or trim_bot):
            return GOLD_1 if py % 2 == 0 else GOLD_0
        if circuit and f in ("north", "south") and abs(uu - 0.5) < 0.14 and 0.25 < vv < 0.78:
            return CYAN_1 if py % 2 == 0 else CYAN_0
        return OBS_2 if n > 0.65 else OBS_1 if n > 0.22 else OBS_0
    return fn


def gold_metal_fn(seed: int):
    def fn(f, px, py, rw, rh, uu, vv):
        n = h2(px, py, seed)
        if py == 0 or (uu < 0.18 and n > 0.4):
            return GOLD_3
        if py == rh - 1:
            return GOLD_0
        return GOLD_2 if n > 0.38 else GOLD_1
    return fn


def bodice_fn(f, px, py, rw, rh, uu, vv):
    n = h2(px, py, 29)
    if f == "north":
        if py == 0:
            return GOLD_2 if px % 2 == 0 else OBS_2
        if py in (2, 3) and px in (3, 4):
            return CYAN_W if (py == 2 and px == 3) else CYAN_1
        if py in (1, 4) and px in (3, 4):
            return GOLD_3
        if py in (2, 3) and px in (2, 5):
            return GOLD_2
        if px in (1, 6) and 2 <= py <= 6:
            return GOLD_1
        if py == rh - 1:
            return GOLD_2
        return OBS_2 if n > 0.6 else OBS_1
    if f == "south":
        if py == 0 or py == rh - 1:
            return GOLD_2
        if px in (3, 4) and 1 <= py <= rh - 2:
            return CYAN_1 if py % 2 == 0 else GOLD_2
        return OBS_1 if n > 0.3 else OBS_2
    return obsidian_gold_armor_fn(31, True, True, False)(f, px, py, rw, rh, uu, vv)


def bodice_glow_fn(f, px, py, rw, rh, uu, vv):
    if f == "north" and py in (2, 3) and px in (3, 4):
        return (160, 248, 255, 255)
    if f == "south" and px in (3, 4) and 2 <= py <= rh - 3 and py % 2 == 0:
        return (110, 238, 255, 225)
    return None


def skirt_panel_fn(seed: int):
    def fn(f, px, py, rw, rh, uu, vv):
        n = h2(px, py, seed)
        if py == 0:
            return GOLD_2
        if py >= rh - 2:
            return GOLD_3 if py == rh - 2 and px % 2 == 0 else GOLD_1
        if px == 0 or px == rw - 1:
            return GOLD_2 if py % 2 == 0 else GOLD_0
        if f in ("north", "south") and abs(uu - 0.5) < 0.16 and py % 3 == 1:
            return CYAN_1
        return OBS_1 if n < 0.55 else OBS_2
    return fn


def skirt_glow_fn(f, px, py, rw, rh, uu, vv):
    if f in ("north", "south") and abs(uu - 0.5) < 0.16 and py % 3 == 1 and 1 <= py < rh - 2:
        return (110, 238, 255, 215)
    return None


def build_deus_ex_machina():
    tex = Image.new("RGBA", (ATLAS, ATLAS), (0, 0, 0, 0))
    glow = Image.new("RGBA", (ATLAS, ATLAS), (0, 0, 0, 0))

    # Non-overlapping 512x512 atlas layout
    UV_HEAD          = (0, 0)     # 8x8x8   -> 32x16
    UV_HAIR_CAP      = (40, 0)    # 9x3x9   -> 36x12
    UV_HAIR_CREST    = (84, 0)    # 7x1x7   -> 28x8
    UV_HAIRBAND      = (120, 0)   # 10x2x3  -> 26x5
    UV_HAIRBAND_GEM  = (154, 0)   # 2x2x1   -> 6x3
    UV_EAR_FIN       = (168, 0)   # 1x4x3   -> 8x7

    UV_BANG_C        = (186, 0)   # 3x3x1   -> 8x4
    UV_BANG_L        = (202, 0)   # 2x4x1   -> 6x5
    UV_BANG_R        = (216, 0)   # 2x4x1   -> 6x5

    UV_H_SIDE        = (232, 0)   # 2x7x5   -> 14x12
    UV_H_SIDE_TIP    = (254, 0)   # 2x5x4   -> 12x9
    UV_H_BACK_C      = (274, 0)   # 5x7x2   -> 14x9
    UV_H_BACK_C_TIP  = (296, 0)   # 5x6x2   -> 14x8
    UV_H_BACK_S      = (318, 0)   # 3x7x2   -> 10x9
    UV_H_BACK_S_TIP  = (336, 0)   # 3x5x2   -> 10x7

    UV_NECK          = (0, 24)    # 3x3x3   -> 12x6
    UV_BODICE        = (20, 24)   # 8x9x5   -> 26x14
    UV_WAIST         = (54, 24)   # 6x5x4   -> 20x9
    UV_PELVIS        = (82, 24)   # 7x4x5   -> 24x9
    UV_BUST          = (114, 24)  # 7x4x2   -> 18x6
    UV_COLLAR        = (140, 24)  # 9x2x6   -> 30x8

    UV_SKIRT_FB      = (0, 48)    # 7x11x1  -> 16x12
    UV_SKIRT_BACK    = (24, 48)   # 7x12x1  -> 16x13
    UV_SKIRT_LR      = (48, 48)   # 1x11x6  -> 14x17
    UV_HIP_PLATE     = (70, 48)   # 2x6x5   -> 14x11

    UV_ARM_U         = (0, 76)    # 3x7x3   -> 12x10
    UV_ARM_L         = (20, 76)   # 3x7x3   -> 12x10
    UV_SHOULDER      = (40, 76)   # 4x3x4   -> 16x7

    UV_THIGH         = (0, 96)    # 3x9x3   -> 12x12
    UV_SHIN          = (20, 96)   # 3x9x3   -> 12x12
    UV_BOOT          = (40, 96)   # 3x3x4   -> 14x7

    UV_HALO          = (0, 120)   # 16x16x1 -> 34x17
    UV_WING_A        = (44, 120)  # 12x3x1  -> 26x4
    UV_WING_B        = (78, 120)  # 9x2x1   -> 20x3

    # Mechanical Magic Broom
    UV_B_SHAFT       = (0, 150)   # 2x2x42  -> 88x44
    UV_B_PROW        = (98, 150)  # 4x4x8   -> 24x12
    UV_B_TIP         = (130, 150) # 2x2x5   -> 14x7
    UV_B_CORE        = (152, 150) # 3x3x8   -> 22x11
    UV_B_COLLAR      = (182, 150) # 4x4x3   -> 14x7
    UV_B_GYRO        = (0, 206)   # 9x9x1   -> 20x10
    UV_B_VANE_L      = (28, 206)  # 2x5x15  -> 34x20
    UV_B_VANE_S      = (70, 206)  # 2x4x11  -> 26x15

    # Verify zero overlap strictly
    packed = [
        ("head", UV_HEAD, 8, 8, 8),
        ("hair_cap", UV_HAIR_CAP, 9, 3, 9),
        ("hair_crest", UV_HAIR_CREST, 7, 1, 7),
        ("hairband", UV_HAIRBAND, 10, 2, 3),
        ("hairband_gem", UV_HAIRBAND_GEM, 2, 2, 1),
        ("ear_fin", UV_EAR_FIN, 1, 4, 3),
        ("bang_c", UV_BANG_C, 3, 3, 1),
        ("bang_l", UV_BANG_L, 2, 4, 1),
        ("bang_r", UV_BANG_R, 2, 4, 1),
        ("h_side", UV_H_SIDE, 2, 7, 5),
        ("h_side_tip", UV_H_SIDE_TIP, 2, 5, 4),
        ("h_back_c", UV_H_BACK_C, 5, 7, 2),
        ("h_back_c_tip", UV_H_BACK_C_TIP, 5, 6, 2),
        ("h_back_s", UV_H_BACK_S, 3, 7, 2),
        ("h_back_s_tip", UV_H_BACK_S_TIP, 3, 5, 2),
        ("neck", UV_NECK, 3, 3, 3),
        ("bodice", UV_BODICE, 8, 9, 5),
        ("waist", UV_WAIST, 6, 5, 4),
        ("pelvis", UV_PELVIS, 7, 4, 5),
        ("bust", UV_BUST, 7, 4, 2),
        ("collar", UV_COLLAR, 9, 2, 6),
        ("skirt_fb", UV_SKIRT_FB, 7, 11, 1),
        ("skirt_back", UV_SKIRT_BACK, 7, 12, 1),
        ("skirt_lr", UV_SKIRT_LR, 1, 11, 6),
        ("hip_plate", UV_HIP_PLATE, 2, 6, 5),
        ("arm_u", UV_ARM_U, 3, 7, 3),
        ("arm_l", UV_ARM_L, 3, 7, 3),
        ("shoulder", UV_SHOULDER, 4, 3, 4),
        ("thigh", UV_THIGH, 3, 9, 3),
        ("shin", UV_SHIN, 3, 9, 3),
        ("boot", UV_BOOT, 3, 3, 4),
        ("halo", UV_HALO, 16, 16, 1),
        ("wing_a", UV_WING_A, 12, 3, 1),
        ("wing_b", UV_WING_B, 9, 2, 1),
        ("b_shaft", UV_B_SHAFT, 2, 2, 42),
        ("b_prow", UV_B_PROW, 4, 4, 8),
        ("b_tip", UV_B_TIP, 2, 2, 5),
        ("b_core", UV_B_CORE, 3, 3, 8),
        ("b_collar", UV_B_COLLAR, 4, 4, 3),
        ("b_gyro", UV_B_GYRO, 9, 9, 1),
        ("b_vane_l", UV_B_VANE_L, 2, 5, 15),
        ("b_vane_s", UV_B_VANE_S, 2, 4, 11),
    ]
    boxes = []
    for nm, (u, v), w, h, d in packed:
        rw, rh = 2 * (w + d), d + h
        assert u + rw <= ATLAS and v + rh <= ATLAS, f"{nm} overflows atlas"
        for onm, ox0, oy0, ox1, oy1 in boxes:
            assert (u + rw <= ox0 or ox1 <= u or v + rh <= oy0 or oy1 <= v), f"{nm} overlaps {onm}"
        boxes.append((nm, u, v, u + rw, v + rh))

    # Paint base texture
    paint_box(tex, *UV_HEAD, 8, 8, 8, head_fn)
    paint_box(tex, *UV_HAIR_CAP, 9, 3, 9, hair_fn(17, sheen_lo=0.32, sheen_hi=0.52))
    paint_box(tex, *UV_HAIR_CREST, 7, 1, 7, hair_fn(21, sheen_lo=0.1, sheen_hi=0.7))
    paint_box(tex, *UV_HAIRBAND, 10, 2, 3, lambda f, px, py, rw, rh, u, v: (
        GOLD_3 if (py == 0 and px % 2 == 0) else GOLD_2 if py == 0 else OBS_1
    ))
    paint_box(tex, *UV_HAIRBAND_GEM, 2, 2, 1, lambda f, px, py, rw, rh, u, v: (
        CYAN_W if (px == 0 and py == 0) else CYAN_1 if py == 0 else GOLD_2
    ))
    paint_box(tex, *UV_EAR_FIN, 1, 4, 3, lambda f, px, py, rw, rh, u, v: (
        CYAN_1 if (py == 1 and u > 0.4) else GOLD_2 if py == 0 else OBS_1
    ))

    # 3D Feathered front bangs
    paint_box(tex, *UV_BANG_C, 3, 3, 1, bang_fn(101, (0, 2)))
    paint_box(tex, *UV_BANG_L, 2, 4, 1, bang_fn(103, (0,)))  # taper inner edge (px=0 faces center on left)
    paint_box(tex, *UV_BANG_R, 2, 4, 1, bang_fn(105, (1,)))  # taper inner edge (px=1 faces center on right)

    # Longer articulated medium-short bob locks
    paint_box(tex, *UV_H_SIDE, 2, 7, 5, hair_fn(19))
    paint_box(tex, *UV_H_SIDE_TIP, 2, 5, 4, hair_fn(23, taper_tip=True, sheen_lo=0.12, sheen_hi=0.28))
    paint_box(tex, *UV_H_BACK_C, 5, 7, 2, hair_fn(25))
    paint_box(tex, *UV_H_BACK_C_TIP, 5, 6, 2, hair_fn(27, taper_tip=True, sheen_lo=0.10, sheen_hi=0.24))
    paint_box(tex, *UV_H_BACK_S, 3, 7, 2, hair_fn(31))
    paint_box(tex, *UV_H_BACK_S_TIP, 3, 5, 2, hair_fn(33, taper_tip=True, sheen_lo=0.12, sheen_hi=0.26))

    paint_box(tex, *UV_NECK, 3, 3, 3, lambda f, px, py, rw, rh, u, v: SKIN_1 if py < 2 else GOLD_2)
    paint_box(tex, *UV_BODICE, 8, 9, 5, bodice_fn)
    paint_box(tex, *UV_WAIST, 6, 5, 4, obsidian_gold_armor_fn(37, True, True, True))
    paint_box(tex, *UV_PELVIS, 7, 4, 5, obsidian_gold_armor_fn(41, True, True, False))
    paint_box(tex, *UV_BUST, 7, 4, 2, obsidian_gold_armor_fn(43, True, False, False))
    paint_box(tex, *UV_COLLAR, 9, 2, 6, gold_metal_fn(47))

    paint_box(tex, *UV_SKIRT_FB, 7, 11, 1, skirt_panel_fn(53))
    paint_box(tex, *UV_SKIRT_BACK, 7, 12, 1, skirt_panel_fn(55))
    paint_box(tex, *UV_SKIRT_LR, 1, 11, 6, skirt_panel_fn(59))
    paint_box(tex, *UV_HIP_PLATE, 2, 6, 5, obsidian_gold_armor_fn(61, True, True, False))

    # Slender open-shoulder armored sleeves with delicate porcelain hands at wrist tip
    paint_box(tex, *UV_ARM_U, 3, 7, 3, lambda f, px, py, rw, rh, u, v: SKIN_2 if py <= 1 else OBS_1 if py < 6 else GOLD_2)
    paint_box(tex, *UV_ARM_L, 3, 7, 3, lambda f, px, py, rw, rh, u, v: (
        SKIN_2 if (py >= rh - 2 and f != "up") else (
            GOLD_2 if py in (0, rh - 3) else obsidian_gold_armor_fn(67, True, False, True)(f, px, py, rw, rh, u, v)
        )
    ))
    paint_box(tex, *UV_SHOULDER, 4, 3, 4, obsidian_gold_armor_fn(71, True, True, False))

    paint_box(tex, *UV_THIGH, 3, 9, 3, lambda f, px, py, rw, rh, u, v: SKIN_1 if py <= 1 else GOLD_2 if py == 2 else OBS_1)
    paint_box(tex, *UV_SHIN, 3, 9, 3, obsidian_gold_armor_fn(73, True, True, True))
    paint_box(tex, *UV_BOOT, 3, 3, 4, lambda f, px, py, rw, rh, u, v: GOLD_2 if py == 0 else OBS_0)

    paint_box(tex, *UV_HALO, 16, 16, 1, lambda f, px, py, rw, rh, u, v: (
        None if f not in ("north", "south") or not (0.35 < math.hypot(u - 0.5, v - 0.5) < 0.49) else (
            CYAN_1 if abs(math.hypot(u - 0.5, v - 0.5) - 0.42) < 0.036 else GOLD_3 if (px + py) % 2 == 0 else GOLD_1
        )
    ))
    paint_box(tex, *UV_WING_A, 12, 3, 1, lambda f, px, py, rw, rh, u, v: CYAN_1 if (py == 1 and u > 0.65) else GOLD_2 if py == 0 else OBS_1)
    paint_box(tex, *UV_WING_B, 9, 2, 1, lambda f, px, py, rw, rh, u, v: CYAN_1 if u > 0.72 else GOLD_2 if py == 0 else OBS_2)

    # Mechanical magic broom textures
    paint_box(tex, *UV_B_SHAFT, 2, 2, 42, lambda f, px, py, rw, rh, u, v: (
        GOLD_2 if (py % 9 == 0 or (f in ("east", "west") and px % 9 == 0)) else OBS_1 if (px + py) % 2 == 0 else OBS_2
    ))
    paint_box(tex, *UV_B_PROW, 4, 4, 8, obsidian_gold_armor_fn(83, True, True, True))
    paint_box(tex, *UV_B_TIP, 2, 2, 5, lambda f, px, py, rw, rh, u, v: CYAN_W if u < 0.35 else CYAN_1 if u < 0.75 else GOLD_2)
    paint_box(tex, *UV_B_CORE, 3, 3, 8, lambda f, px, py, rw, rh, u, v: CYAN_W if (py == 1 and 0.25 < u < 0.75) else CYAN_1)
    paint_box(tex, *UV_B_COLLAR, 4, 4, 3, gold_metal_fn(89))
    paint_box(tex, *UV_B_GYRO, 9, 9, 1, lambda f, px, py, rw, rh, u, v: (
        None if f not in ("north", "south") or not (0.29 < math.hypot(u - 0.5, v - 0.5) < 0.49) else (
            CYAN_1 if abs(math.hypot(u - 0.5, v - 0.5) - 0.39) < 0.05 else GOLD_3
        )
    ))
    paint_box(tex, *UV_B_VANE_L, 2, 5, 15, lambda f, px, py, rw, rh, u, v: CYAN_1 if (u > 0.78 and 1 <= py <= 3) else GOLD_2 if (py == 0 or u < 0.14) else OBS_1)
    paint_box(tex, *UV_B_VANE_S, 2, 4, 11, lambda f, px, py, rw, rh, u, v: CYAN_1 if u > 0.78 else GOLD_2 if py == 0 else OBS_2)

    # Paint localized emissive glow mask
    paint_box(glow, *UV_HEAD, 8, 8, 8, head_glow_fn)
    paint_box(glow, *UV_HAIRBAND_GEM, 2, 2, 1, lambda f, px, py, rw, rh, u, v: (125, 244, 255, 240) if py == 0 else None)
    paint_box(glow, *UV_EAR_FIN, 1, 4, 3, lambda f, px, py, rw, rh, u, v: (110, 238, 255, 240) if (py == 1 and u > 0.4) else None)
    paint_box(glow, *UV_BODICE, 8, 9, 5, bodice_glow_fn)
    paint_box(glow, *UV_SKIRT_FB, 7, 11, 1, skirt_glow_fn)
    paint_box(glow, *UV_SKIRT_BACK, 7, 12, 1, skirt_glow_fn)
    paint_box(glow, *UV_SKIRT_LR, 1, 11, 6, skirt_glow_fn)
    paint_box(glow, *UV_HALO, 16, 16, 1, lambda f, px, py, rw, rh, u, v: (
        (124, 244, 255, 240) if f in ("north", "south") and abs(math.hypot(u - 0.5, v - 0.5) - 0.42) < 0.038 else (
            (255, 224, 132, 165) if f in ("north", "south") and (0.35 < math.hypot(u - 0.5, v - 0.5) < 0.49 and (px + py) % 3 == 0) else None
        )
    ))
    paint_box(glow, *UV_WING_A, 12, 3, 1, lambda f, px, py, rw, rh, u, v: (110, 238, 255, 230) if (py == 1 and u > 0.65) else None)
    paint_box(glow, *UV_WING_B, 9, 2, 1, lambda f, px, py, rw, rh, u, v: (110, 238, 255, 230) if u > 0.72 else None)
    paint_box(glow, *UV_B_TIP, 2, 2, 5, lambda f, px, py, rw, rh, u, v: (180, 250, 255, 255) if u < 0.75 else None)
    paint_box(glow, *UV_B_CORE, 3, 3, 8, lambda f, px, py, rw, rh, u, v: (140, 248, 255, 255))
    paint_box(glow, *UV_B_GYRO, 9, 9, 1, lambda f, px, py, rw, rh, u, v: (110, 238, 255, 235) if f in ("north", "south") and abs(math.hypot(u - 0.5, v - 0.5) - 0.39) < 0.06 else None)
    paint_box(glow, *UV_B_VANE_L, 2, 5, 15, lambda f, px, py, rw, rh, u, v: (110, 238, 255, 230) if (u > 0.78 and 1 <= py <= 3) else None)
    paint_box(glow, *UV_B_VANE_S, 2, 4, 11, lambda f, px, py, rw, rh, u, v: (110, 238, 255, 230) if u > 0.78 else None)

    # -----------------------------------------------------------------------
    # Bone Rig: True Side-Saddle Humanoid Maiden on Mechanical Magic Broom
    # Standard Bedrock naming (-X = char's RIGHT, +X = char's LEFT).
    # Facing -Z; head crown Y ≈ 44.2 (2.76 blocks tall, matching Elisabeth!).
    # -----------------------------------------------------------------------
    bones = [
        {"name": "root", "pivot": [0, 14, 0]},

        # --- Mechanical Magic Broom ---
        {
            "name": "broom_root", "parent": "root", "pivot": [0, 14, 0],
            "cubes": [
                {"origin": [-1, 13, -18], "size": [2, 2, 42], "uv": list(UV_B_SHAFT)},
                {"origin": [-2, 12, -23], "size": [4, 4, 8], "uv": list(UV_B_PROW)},
                {"origin": [-1, 13, -27], "size": [2, 2, 5], "uv": list(UV_B_TIP)},
                {"origin": [-2, 12, -8], "size": [4, 4, 3], "uv": list(UV_B_COLLAR)},
                {"origin": [-2, 12, 8], "size": [4, 4, 3], "uv": list(UV_B_COLLAR)},
                {"origin": [-1.5, 12.5, 14], "size": [3, 3, 8], "uv": list(UV_B_CORE)},
                {"origin": [-2, 12, 21], "size": [4, 4, 3], "uv": list(UV_B_COLLAR)},
            ],
        },
        {
            "name": "broom_gyro", "parent": "broom_root", "pivot": [0, 14, -18],
            "cubes": [
                {"origin": [-4.5, 9.5, -18.5], "size": [9, 9, 1], "uv": list(UV_B_GYRO)},
            ],
        },
    ]
    for i in range(6):
        ang = i * 60.0
        rad = math.radians(ang)
        is_long = (i % 2 == 0)
        uv = UV_B_VANE_L if is_long else UV_B_VANE_S
        sz = [2, 5, 15] if is_long else [2, 4, 11]
        ox = r3(math.cos(rad) * 2.4) - 1.0
        oy = r3(14.0 + math.sin(rad) * 2.4) - sz[1] / 2.0
        z_off = 22.0 + i * 0.2
        bones.append({
            "name": f"broom_vane_{i}", "parent": "broom_root", "pivot": [0, 14, z_off],
            "rotation": [r3(-math.sin(rad) * 20.0), r3(math.cos(rad) * 20.0), r3(ang)],
            "cubes": [{"origin": [ox, oy, z_off], "size": sz, "uv": list(uv)}],
        })

    # --- True Side-Saddle Humanoid Android Maiden ---
    # body_root rotated ry=-72 -> in GeckoLib (-ry = +72 in flipped space), BOTH legs
    # extend neatly off her LEFT side (viewer's RIGHT in Front view) — zero straddling!
    bones.extend([
        {
            "name": "body_root", "parent": "root", "pivot": [0, 15.5, 0], "rotation": [0, -72, 0],
            "cubes": [
                {"origin": [-3.5, 15.0, -2.5], "size": [7, 4, 5], "uv": list(UV_PELVIS)},
                {"origin": [-3.0, 18.4, -2.0], "size": [6, 5, 4], "uv": list(UV_WAIST)},
            ],
        },
        # Upper torso gracefully twists toward forward (-Z): net yaw = -72 + 44 = -28 deg
        {
            "name": "torso", "parent": "body_root", "pivot": [0, 22.5, 0], "rotation": [5, 44, 0],
            "cubes": [
                {"origin": [-4.0, 22.5, -2.5], "size": [8, 9, 5], "uv": list(UV_BODICE)},
                {"origin": [-3.5, 25.5, -3.1], "size": [7, 4, 2], "uv": list(UV_BUST)},
                {"origin": [-4.5, 30.8, -3.0], "size": [9, 2, 6], "uv": list(UV_COLLAR)},
                {"origin": [-1.5, 31.8, -1.5], "size": [3, 3, 3], "uv": list(UV_NECK)},
            ],
        },
        # Head looks straight forward (-Z): net yaw = -72 + 44 + 28 = 0 deg
        {
            "name": "head", "parent": "torso", "pivot": [0, 34.5, 0], "rotation": [-3, 28, 0],
            "cubes": [
                {"origin": [-4.0, 34.5, -4.0], "size": [8, 8, 8], "uv": list(UV_HEAD)},
                # Rounded ice-blue silver crown
                {"origin": [-4.5, 40.5, -4.5], "size": [9, 3, 9], "uv": list(UV_HAIR_CAP)},
                {"origin": [-3.5, 43.2, -3.5], "size": [7, 1, 7], "uv": list(UV_HAIR_CREST)},
                # 3D feathered front bangs framing brow & eyes delicately
                {"origin": [-1.5, 39.2, -4.55], "size": [3, 3, 1], "uv": list(UV_BANG_C)},
                {"origin": [2.0, 38.0, -4.55], "size": [2, 4, 1], "uv": list(UV_BANG_L)},
                {"origin": [-4.0, 38.0, -4.55], "size": [2, 4, 1], "uv": list(UV_BANG_R)},
                # Sleek slim cyber hairband resting cleanly on the crown BEHIND the bangs
                {"origin": [-4.8, 41.6, -1.8], "size": [9.6, 1.4, 3.0], "uv": list(UV_HAIRBAND)},
                {"origin": [-1.0, 42.6, -2.1], "size": [2, 1.6, 1], "uv": list(UV_HAIRBAND_GEM)},
                # Compact ear-fins tucked neatly behind side hair
                {"origin": [-5.2, 37.5, 0.2], "size": [1, 4, 3], "uv": list(UV_EAR_FIN), "pivot": [-4.7, 38.5, 1.2], "rotation": [-14, -10, -8]},
                {"origin": [4.2, 37.5, 0.2], "size": [1, 4, 3], "uv": list(UV_EAR_FIN), "pivot": [4.7, 38.5, 1.2], "rotation": [-14, 10, 8]},
            ],
        },
        # Slightly longer articulated medium-short bob (reaches collarbone/shoulders Y ≈ 29.5)
        {
            "name": "hair_side_right", "parent": "head", "pivot": [-4.2, 41.2, -0.5], "rotation": [0, 0, 2],
            "cubes": [{"origin": [-5.1, 34.2, -2.8], "size": [2, 7, 5], "uv": list(UV_H_SIDE)}],
        },
        {
            "name": "hair_side_right_tip", "parent": "hair_side_right", "pivot": [-4.2, 34.4, -0.5], "rotation": [2, 0, -5],
            "cubes": [{"origin": [-5.0, 29.8, -2.3], "size": [2, 5, 4], "uv": list(UV_H_SIDE_TIP)}],
        },
        {
            "name": "hair_side_left", "parent": "head", "pivot": [4.2, 41.2, -0.5], "rotation": [0, 0, -2],
            "cubes": [{"origin": [3.1, 34.2, -2.8], "size": [2, 7, 5], "uv": list(UV_H_SIDE)}],
        },
        {
            "name": "hair_side_left_tip", "parent": "hair_side_left", "pivot": [4.2, 34.4, -0.5], "rotation": [2, 0, 5],
            "cubes": [{"origin": [3.0, 29.8, -2.3], "size": [2, 5, 4], "uv": list(UV_H_SIDE_TIP)}],
        },
        {
            "name": "hair_back_center", "parent": "head", "pivot": [0, 41.5, 3.6], "rotation": [4, 0, 0],
            "cubes": [{"origin": [-2.5, 34.5, 2.5], "size": [5, 7, 2], "uv": list(UV_H_BACK_C)}],
        },
        {
            "name": "hair_back_center_tip", "parent": "hair_back_center", "pivot": [0, 34.8, 3.6], "rotation": [5, 0, 0],
            "cubes": [{"origin": [-2.5, 29.5, 2.7], "size": [5, 5.5, 1.5], "uv": list(UV_H_BACK_C_TIP)}],
        },
        {
            "name": "hair_back_right", "parent": "head", "pivot": [-3.4, 41.2, 3.0], "rotation": [4, 6, 3],
            "cubes": [{"origin": [-4.8, 34.2, 2.0], "size": [3, 7, 2], "uv": list(UV_H_BACK_S)}],
        },
        {
            "name": "hair_back_right_tip", "parent": "hair_back_right", "pivot": [-3.4, 34.5, 3.0], "rotation": [4, 0, 2],
            "cubes": [{"origin": [-4.6, 29.8, 2.2], "size": [2.6, 5, 1.5], "uv": list(UV_H_BACK_S_TIP)}],
        },
        {
            "name": "hair_back_left", "parent": "head", "pivot": [3.4, 41.2, 3.0], "rotation": [4, -6, -3],
            "cubes": [{"origin": [1.8, 34.2, 2.0], "size": [3, 7, 2], "uv": list(UV_H_BACK_S)}],
        },
        {
            "name": "hair_back_left_tip", "parent": "hair_back_left", "pivot": [3.4, 34.5, 3.0], "rotation": [4, 0, -2],
            "cubes": [{"origin": [2.0, 29.8, 2.2], "size": [2.6, 5, 1.5], "uv": list(UV_H_BACK_S_TIP)}],
        },

        # Floating mechanical golden halo & delicate sleek wing-blades
        {
            "name": "halo_ring", "parent": "torso", "pivot": [0, 37.0, 6.2],
            "cubes": [
                {"origin": [-8.0, 29.0, 5.8], "size": [16, 16, 1], "uv": list(UV_HALO)},
            ],
        },
        {
            "name": "wing_right", "parent": "torso", "pivot": [-4.4, 29.5, 3.6], "rotation": [0, 14, -10],
            "cubes": [
                {"origin": [-15.8, 28.5, 3.2], "size": [12, 3, 1], "uv": list(UV_WING_A)},
                {"origin": [-13.2, 24.5, 3.4], "size": [9, 2, 1], "uv": list(UV_WING_B), "pivot": [-4.4, 25.5, 3.8], "rotation": [0, 0, -18]},
            ],
        },
        {
            "name": "wing_left", "parent": "torso", "pivot": [4.4, 29.5, 3.6], "rotation": [0, -14, 10],
            "cubes": [
                {"origin": [3.8, 28.5, 3.2], "size": [12, 3, 1], "uv": list(UV_WING_A)},
                {"origin": [4.2, 24.5, 3.4], "size": [9, 2, 1], "uv": list(UV_WING_B), "pivot": [4.4, 25.5, 3.8], "rotation": [0, 0, 18]},
            ],
        },

        # Flared 4-panel black-and-gold armored skirt draping naturally over side-saddle thighs
        {
            "name": "skirt_front", "parent": "body_root", "pivot": [0, 18.0, -2.2], "rotation": [-74, 0, 0],
            "cubes": [{"origin": [-3.5, 7.2, -2.8], "size": [7, 11, 1], "uv": list(UV_SKIRT_FB)}],
        },
        {
            "name": "skirt_back", "parent": "body_root", "pivot": [0, 18.0, 2.2], "rotation": [22, 0, 0],
            "cubes": [{"origin": [-3.5, 6.2, 1.8], "size": [7, 12, 1], "uv": list(UV_SKIRT_BACK)}],
        },
        {
            "name": "skirt_right", "parent": "body_root", "pivot": [-3.5, 18.0, 0], "rotation": [0, 0, 20],
            "cubes": [
                {"origin": [-4.0, 7.2, -3.0], "size": [1, 11, 6], "uv": list(UV_SKIRT_LR)},
                {"origin": [-5.0, 12.2, -2.5], "size": [2, 6, 5], "uv": list(UV_HIP_PLATE)},
            ],
        },
        {
            "name": "skirt_left", "parent": "body_root", "pivot": [3.5, 18.0, 0], "rotation": [0, 0, -20],
            "cubes": [
                {"origin": [3.0, 7.2, -3.0], "size": [1, 11, 6], "uv": list(UV_SKIRT_LR)},
                {"origin": [3.0, 12.2, -2.5], "size": [2, 6, 5], "uv": list(UV_HIP_PLATE)},
            ],
        },

        # Ladylike slender arms: RIGHT hand grips broom shaft in front (Y~15.5, X~0, Z~-8),
        # LEFT hand rests calmly on her lap/thighs (Y~17.5, X~-5, Z~-3).
        {
            "name": "arm_right", "parent": "torso", "pivot": [-4.5, 30.0, 0], "rotation": [-28, 18, -11],
            "cubes": [
                {"origin": [-6.5, 29.0, -2.0], "size": [4, 3, 4], "uv": list(UV_SHOULDER)},
                {"origin": [-6.2, 22.5, -1.5], "size": [3, 7, 3], "uv": list(UV_ARM_U)},
            ],
        },
        {
            "name": "forearm_right", "parent": "arm_right", "pivot": [-4.7, 22.8, 0], "rotation": [-8, -8, -14],
            "cubes": [{"origin": [-6.2, 16.0, -1.5], "size": [3, 7, 3], "uv": list(UV_ARM_L)}],
        },
        {
            "name": "arm_left", "parent": "torso", "pivot": [4.5, 30.0, 0], "rotation": [-12, -8, 6],
            "cubes": [
                {"origin": [2.5, 29.0, -2.0], "size": [4, 3, 4], "uv": list(UV_SHOULDER)},
                {"origin": [3.2, 22.5, -1.5], "size": [3, 7, 3], "uv": list(UV_ARM_U)},
            ],
        },
        {
            "name": "forearm_left", "parent": "arm_left", "pivot": [4.7, 22.8, 0], "rotation": [-26, 16, 10],
            "cubes": [{"origin": [3.2, 16.0, -1.5], "size": [3, 7, 3], "uv": list(UV_ARM_L)}],
        },

        # True side-saddle legs pressed neatly TOGETHER off one side of the broom!
        {
            "name": "leg_right", "parent": "body_root", "pivot": [-1.45, 16.0, 0], "rotation": [-82, 0, -2],
            "cubes": [{"origin": [-2.95, 7.2, -1.5], "size": [3, 9, 3], "uv": list(UV_THIGH)}],
        },
        {
            "name": "shin_right", "parent": "leg_right", "pivot": [-1.45, 7.5, 0], "rotation": [86, 0, 2],
            "cubes": [
                {"origin": [-2.95, -1.2, -1.5], "size": [3, 9, 3], "uv": list(UV_SHIN)},
                {"origin": [-2.95, -3.2, -2.5], "size": [3, 3, 4], "uv": list(UV_BOOT)},
            ],
        },
        {
            "name": "leg_left", "parent": "body_root", "pivot": [1.45, 16.0, 0], "rotation": [-81, 0, 1],
            "cubes": [{"origin": [-0.05, 7.2, -1.5], "size": [3, 9, 3], "uv": list(UV_THIGH)}],
        },
        {
            "name": "shin_left", "parent": "leg_left", "pivot": [1.45, 7.5, 0], "rotation": [90, 0, -1],
            "cubes": [
                {"origin": [-0.05, -1.2, -1.5], "size": [3, 9, 3], "uv": list(UV_SHIN)},
                {"origin": [-0.05, -3.2, -2.5], "size": [3, 3, 4], "uv": list(UV_BOOT)},
            ],
        },
    ])

    geo = {
        "format_version": "1.12.0",
        "minecraft:geometry": [{
            "description": {
                "identifier": "geometry.solarion.library_deus_ex_machina",
                "texture_width": ATLAS,
                "texture_height": ATLAS,
                "visible_bounds_width": 5,
                "visible_bounds_height": 4,
                "visible_bounds_offset": [0, 1.5, 0],
            },
            "bones": bones,
        }],
    }

    # -----------------------------------------------------------------------
    # 10 Graceful, Restrained, Sensible Animation Clips
    # -----------------------------------------------------------------------
    def hair_sway(t: float, period: float, amp: float, trail_x: float = 0.0) -> dict[str, Any]:
        return {
            "hair_side_right": {"rotation": [trail_x * 0.55 + amp * 0.4 * sin_w(t, period, 0.2), 0, amp * 0.25 * sin_w(t, period, 0.3)]},
            "hair_side_right_tip": {"rotation": [trail_x * 0.8 + amp * 0.7 * sin_w(t, period, 0.55), 0, amp * 0.4 * sin_w(t, period, 0.65)]},
            "hair_side_left": {"rotation": [trail_x * 0.55 + amp * 0.4 * sin_w(t, period, 0.4), 0, -amp * 0.25 * sin_w(t, period, 0.5)]},
            "hair_side_left_tip": {"rotation": [trail_x * 0.8 + amp * 0.7 * sin_w(t, period, 0.75), 0, -amp * 0.4 * sin_w(t, period, 0.85)]},
            "hair_back_center": {"rotation": [trail_x * 0.6 + amp * 0.45 * sin_w(t, period, 0.1), 0, amp * 0.2 * sin_w(t, period, 0.4)]},
            "hair_back_center_tip": {"rotation": [trail_x * 1.0 + amp * 0.8 * sin_w(t, period, 0.45), 0, amp * 0.35 * sin_w(t, period, 0.75)]},
            "hair_back_right": {"rotation": [trail_x * 0.55 + amp * 0.4 * sin_w(t, period, 0.3), 0, amp * 0.25 * sin_w(t, period, 0.2)]},
            "hair_back_right_tip": {"rotation": [trail_x * 0.9 + amp * 0.75 * sin_w(t, period, 0.65), 0, amp * 0.35 * sin_w(t, period, 0.55)]},
            "hair_back_left": {"rotation": [trail_x * 0.55 + amp * 0.4 * sin_w(t, period, 0.5), 0, -amp * 0.25 * sin_w(t, period, 0.4)]},
            "hair_back_left_tip": {"rotation": [trail_x * 0.9 + amp * 0.75 * sin_w(t, period, 0.85), 0, -amp * 0.35 * sin_w(t, period, 0.75)]},
        }

    def d_idle(t):
        P = 4.0
        pose = {
            "root": {"position": [0, 0.75 * sin_w(t, P, 0.0), 0]},
            "broom_root": {"rotation": [1.2 * sin_w(t, P, 0.3), 0, 1.0 * cos_w(t, P, 0.0)]},
            "broom_gyro": {"rotation": [0, 0, 18.0 * sin_w(t, P, 0.0)]},
            "halo_ring": {"rotation": [0, 0, 10.0 * sin_w(t, P, 0.5)]},
            "wing_left": {"rotation": [0, 3.5 * sin_w(t, P, 0.2), 2.5 * cos_w(t, P, 0.0)]},
            "wing_right": {"rotation": [0, -3.5 * sin_w(t, P, 0.2), -2.5 * cos_w(t, P, 0.0)]},
            "torso": {"rotation": [1.2 * sin_w(t, P, 0.4), 0, 0]},
            "head": {"rotation": [1.3 * sin_w(t, P, 0.6), 1.6 * sin_w(t, P, 0.3), 0]},
            "shin_right": {"rotation": [2.6 * sin_w(t, P, 0.35), 0, 0]},
            "shin_left": {"rotation": [-2.2 * sin_w(t, P, 0.55), 0, 0]},
            "skirt_back": {"rotation": [2.2 * sin_w(t, P, 0.4), 0, 0]},
        }
        pose.update(hair_sway(t, P, 3.6, 0.0))
        return pose

    def d_fly(t):
        P = 2.4
        pose = {
            "root": {"position": [0, 0.9 * sin_w(t, P, 0.0), 0], "rotation": [4.5, 0, 2.0 * sin_w(t, P, 0.2)]},
            "broom_gyro": {"rotation": [0, 0, 28.0 * sin_w(t, P, 0.0)]},
            "halo_ring": {"rotation": [0, 0, 14.0 * sin_w(t, P, 0.3)]},
            "wing_left": {"rotation": [4.0, -7.0, 4.0 * sin_w(t, P, 0.0)]},
            "wing_right": {"rotation": [4.0, 7.0, -4.0 * sin_w(t, P, 0.0)]},
            "skirt_back": {"rotation": [8.5 + 3.0 * sin_w(t, P, 0.3), 0, 0]},
            "torso": {"rotation": [2.5, 0, 0]},
            "head": {"rotation": [-2.0, 0, 0]},
            "shin_right": {"rotation": [5.5 + 2.0 * sin_w(t, P, 0.2), 0, 0]},
            "shin_left": {"rotation": [4.5 - 2.0 * sin_w(t, P, 0.4), 0, 0]},
        }
        pose.update(hair_sway(t, P, 4.2, 8.5))
        return pose

    def d_arcane_array(t):
        # Right hand stays calmly steadying broom; left hand lifts gracefully to chest/shoulder height
        u = smooth(t / 0.42) * (1.0 - smooth((t - 1.22) / 0.38))
        pose = {
            "root": {"position": [0, 1.0 * u, 0]},
            "torso": {"rotation": [-1.5 * u, -5.0 * u, 0]},
            "head": {"rotation": [0, 4.0 * u, -1.5 * u]},
            "arm_left": {"rotation": [-36.0 * u, 6.0 * u, 5.0 * u]},
            "forearm_left": {"rotation": [-12.0 * u, -10.0 * u, -8.0 * u]},
            "wing_left": {"rotation": [0, 8.0 * u, 6.0 * u]},
            "wing_right": {"rotation": [0, -8.0 * u, -6.0 * u]},
            "halo_ring": {"rotation": [0, 0, 140.0 * smooth(t / 1.6)]},
            "broom_gyro": {"rotation": [0, 0, 180.0 * smooth(t / 1.6)]},
        }
        pose.update(hair_sway(t, 1.6, 3.0, 3.5 * u))
        return pose

    def d_orbital_beam(t):
        # Right hand steadies broom; left arm extends gracefully forward aiming the lance
        u = smooth(t / 0.58) * (1.0 - smooth((t - 2.15) / 0.45))
        pose = {
            "root": {"position": [0, 1.6 * u, 0]},
            "broom_root": {"rotation": [-3.0 * u, 0, 0]},
            "torso": {"rotation": [1.5 * u, -8.0 * u, 0]},
            "head": {"rotation": [3.0 * u, 7.0 * u, 0]},
            "arm_left": {"rotation": [-56.0 * u, 4.0 * u, 4.0 * u]},
            "forearm_left": {"rotation": [-6.0 * u, -12.0 * u, -8.0 * u]},
            "wing_left": {"rotation": [-4.0 * u, 12.0 * u, 10.0 * u]},
            "wing_right": {"rotation": [-4.0 * u, -12.0 * u, -10.0 * u]},
            "halo_ring": {"rotation": [0, 0, 270.0 * smooth(t / 2.6)]},
            "broom_gyro": {"rotation": [0, 0, 360.0 * smooth(t / 2.6)]},
        }
        pose.update(hair_sway(t, 2.6, 3.5, 5.0 * u))
        return pose

    def d_broom_sweep(t):
        # Sleek leaning glide; left hand reaches smoothly toward broom to steady during flight
        u = smooth(t / 0.45) * (1.0 - smooth((t - 1.72) / 0.48))
        bank = 8.0 * math.sin(clamp01(t / 2.2) * math.pi * 2.0) * u
        pose = {
            "root": {"position": [0, 1.0 * u, 0], "rotation": [8.0 * u, 0, bank]},
            "torso": {"rotation": [4.0 * u, 0, 0]},
            "head": {"rotation": [-5.0 * u, 0, -bank * 0.4]},
            "arm_left": {"rotation": [-24.0 * u, -6.0 * u, -8.0 * u]},
            "forearm_left": {"rotation": [26.0 * u, -10.0 * u, -8.0 * u]},
            "wing_left": {"rotation": [6.0 * u, -10.0 * u, 0]},
            "wing_right": {"rotation": [6.0 * u, 10.0 * u, 0]},
            "skirt_back": {"rotation": [14.0 * u, 0, 0]},
            "shin_right": {"rotation": [8.0 * u, 0, 0]},
            "shin_left": {"rotation": [7.0 * u, 0, 0]},
            "broom_gyro": {"rotation": [0, 0, 480.0 * smooth(t / 2.2)]},
        }
        pose.update(hair_sway(t, 2.2, 4.0, 14.0 * u))
        return pose

    def d_summon(t):
        # Right hand stays on broom; left hand lifts elegantly to collarbone height (no banzai!)
        u = smooth(t / 0.50) * (1.0 - smooth((t - 1.38) / 0.42))
        pose = {
            "root": {"position": [0, 1.4 * u, 0]},
            "torso": {"rotation": [-2.0 * u, -4.0 * u, 0]},
            "head": {"rotation": [-4.0 * u, 3.0 * u, 1.5 * u]},
            "arm_left": {"rotation": [-48.0 * u, 6.0 * u, 7.0 * u]},
            "forearm_left": {"rotation": [-16.0 * u, -10.0 * u, -8.0 * u]},
            "wing_left": {"rotation": [0, 10.0 * u, 8.0 * u]},
            "wing_right": {"rotation": [0, -10.0 * u, -8.0 * u]},
            "halo_ring": {"rotation": [0, 0, 180.0 * smooth(t / 1.8)]},
        }
        pose.update(hair_sway(t, 1.8, 3.2, 4.0 * u))
        return pose

    def d_judgment(t):
        # Serene conductor poise: left arm leads upward, right hand lifts gently above broom
        u = smooth(t / 0.72) * (1.0 - smooth((t - 2.25) / 0.55))
        pose = {
            "root": {"position": [0, 2.0 * u, 0]},
            "torso": {"rotation": [-2.5 * u, -3.0 * u, 0]},
            "head": {"rotation": [-3.0 * u, 3.0 * u, 0]},
            "arm_left": {"rotation": [-56.0 * u, 4.0 * u, 7.0 * u]},
            "forearm_left": {"rotation": [-10.0 * u, -10.0 * u, -8.0 * u]},
            "arm_right": {"rotation": [-22.0 * u, -4.0 * u, -5.0 * u]},
            "forearm_right": {"rotation": [-8.0 * u, 0, 6.0 * u]},
            "wing_left": {"rotation": [-5.0 * u, 14.0 * u, 14.0 * u]},
            "wing_right": {"rotation": [-5.0 * u, -14.0 * u, -14.0 * u]},
            "halo_ring": {"rotation": [0, 0, 360.0 * smooth(t / 2.8)]},
            "broom_gyro": {"rotation": [0, 0, 360.0 * smooth(t / 2.8)]},
        }
        pose.update(hair_sway(t, 2.8, 4.0, 5.5 * u))
        return pose

    def d_phase_shift(t):
        u = math.sin(clamp01(t / 1.8) * math.pi)
        pose = {
            "root": {"position": [0, 2.8 * u, 0]},
            "torso": {"rotation": [-6.0 * u, 0, 0]},
            "head": {"rotation": [-5.0 * u, 0, 0]},
            "arm_left": {"rotation": [-20.0 * u, 0, 8.0 * u]},
            "arm_right": {"rotation": [-18.0 * u, 0, -8.0 * u]},
            "wing_left": {"rotation": [0, 18.0 * u, 18.0 * u]},
            "wing_right": {"rotation": [0, -18.0 * u, -18.0 * u]},
            "skirt_back": {"rotation": [12.0 * u, 0, 0]},
            "halo_ring": {"rotation": [0, 0, 360.0 * smooth(t / 1.8)]},
            "broom_gyro": {"rotation": [0, 0, 360.0 * smooth(t / 1.8)]},
        }
        pose.update(hair_sway(t, 1.8, 5.0, 9.0 * u))
        return pose

    def d_hurt(t):
        u = 1.0 - t / 0.4
        return {
            "torso": {"rotation": [-5.0 * u, 4.0 * u, 0]},
            "head": {"rotation": [-6.0 * u, -4.0 * u, 0]},
            "hair_back_center_tip": {"rotation": [7.0 * u, 0, 0]},
            "hair_side_right_tip": {"rotation": [5.0 * u, 0, 3.0 * u]},
            "hair_side_left_tip": {"rotation": [5.0 * u, 0, -3.0 * u]},
        }

    def d_death(t):
        u = smooth(t / 2.1)
        return {
            "root": {"position": [0, -7.0 * u, 0], "rotation": [8.0 * u, 0, 14.0 * u]},
            "broom_root": {"rotation": [10.0 * u, 0, -10.0 * u]},
            "torso": {"rotation": [12.0 * u, 0, 0]},
            "head": {"rotation": [18.0 * u, 0, 8.0 * u]},
            "arm_left": {"rotation": [12.0 * u, 0, -4.0 * u]},
            "arm_right": {"rotation": [12.0 * u, 0, 4.0 * u]},
            "wing_left": {"rotation": [0, -18.0 * u, -18.0 * u]},
            "wing_right": {"rotation": [0, 18.0 * u, 18.0 * u]},
            "hair_back_center": {"rotation": [-12.0 * u, 0, 0]},
            "hair_side_right": {"rotation": [-10.0 * u, 0, 0]},
            "hair_side_left": {"rotation": [-10.0 * u, 0, 0]},
        }

    anims = {
        "animation.library_deus_ex_machina.idle": sample_clip(4.0, 0.2, True, d_idle),
        "animation.library_deus_ex_machina.fly": sample_clip(2.4, 0.2, True, d_fly),
        "animation.library_deus_ex_machina.attack_arcane_array": sample_clip(1.6, 0.1, "hold_on_last_frame", d_arcane_array),
        "animation.library_deus_ex_machina.attack_orbital_beam": sample_clip(2.6, 0.13, "hold_on_last_frame", d_orbital_beam),
        "animation.library_deus_ex_machina.attack_broom_sweep": sample_clip(2.2, 0.11, "hold_on_last_frame", d_broom_sweep),
        "animation.library_deus_ex_machina.attack_summon_minions": sample_clip(1.8, 0.1, "hold_on_last_frame", d_summon),
        "animation.library_deus_ex_machina.attack_clockwork_judgment": sample_clip(2.8, 0.14, "hold_on_last_frame", d_judgment),
        "animation.library_deus_ex_machina.phase_shift": sample_clip(1.8, 0.1, "hold_on_last_frame", d_phase_shift),
        "animation.library_deus_ex_machina.hurt": sample_clip(0.4, 0.05, False, d_hurt),
        "animation.library_deus_ex_machina.death": sample_clip(2.4, 0.15, "hold_on_last_frame", d_death),
    }

    return geo, {"format_version": "1.8.0", "animations": anims}, tex, glow


# ---------------------------------------------------------------------------
# GeckoLib 4–Faithful X-Mirrored Studio Rasterizer
# (Exact sign convention matching tools/elisabeth_geckolib_art.py & RenderUtils)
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


def mat_r_zyx_rad(rx, ry, rz):
    m = np.eye(4, dtype=np.float64)
    m[:3, :3] = rot_z(math.degrees(rz)) @ rot_y(math.degrees(ry)) @ rot_x(math.degrees(rx))
    return m


def eval_clip(clip, bone, ch, t):
    if not clip:
        return [1, 1, 1] if ch == "scale" else [0, 0, 0]
    tr = clip.get("bones", {}).get(bone, {}).get(ch)
    if not tr:
        return [1, 1, 1] if ch == "scale" else [0, 0, 0]
    pts = sorted((float(k), v) for k, v in tr.items())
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


def eval_bone_mats(geo, clip, t):
    bones = geo["minecraft:geometry"][0]["bones"]
    wm = {}
    for b in bones:
        nm = b["name"]
        par = b.get("parent")
        px, py, pz = b.get("pivot", [0, 0, 0])
        brx, bry, brz = b.get("rotation", [0, 0, 0])
        arx, ary, arz = eval_clip(clip, nm, "rotation", t)
        apx, apy, apz = eval_clip(clip, nm, "position", t)
        asc = eval_clip(clip, nm, "scale", t)

        # Match GeckoLib Builtin.constructBone & RenderUtils.prepMatrixForBone
        bp = [-px, py, pz]
        tr = [-apx, apy, apz]
        tot_rx = math.radians(-(brx + arx))
        tot_ry = math.radians(-(bry + ary))
        tot_rz = math.radians(brz + arz)

        loc = (
            mat_t(tr)
            @ mat_t(bp)
            @ mat_r_zyx_rad(tot_rx, tot_ry, tot_rz)
            @ np.diag([asc[0], asc[1], asc[2], 1.0])
            @ mat_t([-bp[0], -bp[1], -bp[2]])
        )
        wm[nm] = (wm[par] @ loc) if par else loc
    return wm


def cube_world_faces(cube, bm):
    cm = bm
    if "rotation" in cube:
        cpx, cpy, cpz = cube.get("pivot", [0, 0, 0])
        crx, cry, crz = cube["rotation"]
        cp = [-cpx, cpy, cpz]
        cm = (
            bm
            @ mat_t(cp)
            @ mat_r_zyx_rad(math.radians(-crx), math.radians(-cry), math.radians(crz))
            @ mat_t([-cp[0], -cp[1], -cp[2]])
        )
    ox, oy, oz = cube["origin"]
    sx, sy, sz = cube["size"]
    # Mirror X to match GeckoLib constructCube: x spans [-(ox+sx), -ox]
    x0, x1 = -(ox + sx), -ox
    y0, y1 = oy, oy + sy
    z0, z1 = oz, oz + sz
    # Face vertices ordered TL, TR, BR, BL matching uv (0,0), (1,0), (1,1), (0,1)
    # and matching tools/elisabeth_geckolib_art.py lines 1105-1112 exactly.
    faces = [
        ("up",    [(x0, y1, z1), (x1, y1, z1), (x1, y1, z0), (x0, y1, z0)], (0, 1, 0)),
        ("down",  [(x0, y0, z0), (x1, y0, z0), (x1, y0, z1), (x0, y0, z1)], (0, -1, 0)),
        ("east",  [(x1, y1, z1), (x1, y1, z0), (x1, y0, z0), (x1, y0, z1)], (1, 0, 0)),
        ("north", [(x1, y1, z0), (x0, y1, z0), (x0, y0, z0), (x1, y0, z0)], (0, 0, -1)),
        ("west",  [(x0, y1, z0), (x0, y1, z1), (x0, y0, z1), (x0, y0, z0)], (-1, 0, 0)),
        ("south", [(x0, y1, z1), (x1, y1, z1), (x1, y0, z1), (x0, y0, z1)], (0, 0, 1)),
    ]
    R = cm[:3, :3]
    out = []
    for fn, verts, nrm in faces:
        wpts = [cm @ np.array([p[0], p[1], p[2], 1.0], dtype=np.float64) for p in verts]
        wn = R @ np.array(nrm, dtype=np.float64)
        nl = np.linalg.norm(wn)
        if nl > 1e-6:
            wn /= nl
        out.append((fn, wpts, wn))
    return out


def raster_quad(buf, zbuf, p2, z4, rect, arr, glow_arr, shade):
    h, w = zbuf.shape
    xs = [p[0] for p in p2]; ys = [p[1] for p in p2]
    x_min = max(0, int(math.floor(min(xs)))); x_max = min(w - 1, int(math.ceil(max(xs))))
    y_min = max(0, int(math.floor(min(ys)))); y_max = min(h - 1, int(math.ceil(max(ys))))
    if x_min > x_max or y_min > y_max:
        return
    u0, v0, rw, rh = rect
    if rw <= 0 or rh <= 0:
        return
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
        alpha_mask = arr[v0 + tv, u0 + tu, 3] > 20
        if not np.any(alpha_mask):
            continue
        base = arr[v0 + tv, u0 + tu, :3].astype(np.float64) * shade
        if glow_arr is not None:
            g_a = glow_arr[v0 + tv, u0 + tu, 3:4].astype(np.float64) / 255.0
            g_rgb = glow_arr[v0 + tv, u0 + tu, :3].astype(np.float64)
            col = np.clip(base * (1.0 - g_a * 0.45) + g_rgb * g_a * 0.95, 0, 255).astype(np.uint8)
        else:
            col = np.clip(base, 0, 255).astype(np.uint8)
        sub_buf = buf[y_min:y_max + 1, x_min:x_max + 1]
        ys_idx, xs_idx = np.where(vis)
        ys_idx = ys_idx[alpha_mask]; xs_idx = xs_idx[alpha_mask]
        sub_buf[ys_idx, xs_idx] = col[alpha_mask]
        sub_z[ys_idx, xs_idx] = zv[vis][alpha_mask]


def render_view(geo, arr, glow_arr, clip, t, yaw, pitch, size=(420, 380), label="", ty=24.0, tz=0.0, zoom=6.2):
    w, h = size
    buf = np.full((h, w, 3), (14, 18, 36), dtype=np.uint8)
    zbuf = np.full((h, w), 1e9, dtype=np.float64)
    bones = geo["minecraft:geometry"][0]["bones"]
    wm = eval_bone_mats(geo, clip, t)
    tgt = np.array([0.0, ty, tz, 1.0])
    # Camera at -Z looking toward +Z; negate screen X so +X (char right) is on viewer's LEFT.
    cam = np.eye(4); cam[:3, :3] = rot_x(-pitch) @ rot_y(yaw)
    ld = np.array([0.36, 0.56, -0.74]); ld /= np.linalg.norm(ld)
    cx, cy = w * 0.5, h * 0.52
    for b in bones:
        bm = wm[b["name"]]
        for cube in b.get("cubes", []):
            u, v = cube["uv"]; cw, ch, cd = cube["size"]
            rects = box_uv_rects(int(u), int(v), max(1, int(round(cw))), max(1, int(round(ch))), max(1, int(round(cd))))
            for fn, wpts, wn in cube_world_faces(cube, bm):
                cpts = [cam @ (wp - tgt) for wp in wpts]
                shade = 0.65 + 0.35 * max(0.0, abs(float(np.dot(wn, ld))) * 0.35 + float(np.dot(wn, ld)) * 0.65)
                p2 = [(cx - p[0] * zoom, cy - p[1] * zoom) for p in cpts]
                z4 = [p[2] for p in cpts]
                raster_quad(buf, zbuf, p2, z4, rects[fn], arr, glow_arr, shade)
    canvas = Image.fromarray(buf, "RGB")
    draw = ImageDraw.Draw(canvas)
    if label:
        draw.rectangle([6, 6, len(label) * 7 + 16, 26], fill=(10, 12, 26))
        draw.text((12, 10), label, fill=(228, 246, 255))
    return canvas


def print_contact_report(geo, clip, t=0.0):
    wm = eval_bone_mats(geo, clip, t)
    bones = {b["name"]: b for b in geo["minecraft:geometry"][0]["bones"]}

    def cube_tip(bname, corner_y):
        c = bones[bname]["cubes"][0]
        ox, oy, oz = c["origin"]; sx, sy, sz = c["size"]
        pt = np.array([-(ox + sx * 0.5), oy + sy * corner_y, oz + sz * 0.5, 1.0])
        return (wm[bname] @ pt)[:3]

    hr = cube_tip("forearm_right", 0.08)
    hl = cube_tip("forearm_left", 0.08)
    kr = cube_tip("leg_right", 0.08)
    kl = cube_tip("leg_left", 0.08)
    hbt = cube_tip("hair_back_center_tip", 0.0)
    print(f"Contact check (GeckoLib model space, broom shaft X[-1..1] Y[13..15] Z[-18..24]):")
    print(f"  Right hand tip : X={hr[0]:+.2f} Y={hr[1]:+.2f} Z={hr[2]:+.2f}")
    print(f"  Left hand tip  : X={hl[0]:+.2f} Y={hl[1]:+.2f} Z={hl[2]:+.2f}")
    print(f"  Right knee     : X={kr[0]:+.2f} Y={kr[1]:+.2f} Z={kr[2]:+.2f}")
    print(f"  Left knee      : X={kl[0]:+.2f} Y={kl[1]:+.2f} Z={kl[2]:+.2f}")
    print(f"  Hair back tip  : X={hbt[0]:+.2f} Y={hbt[1]:+.2f} Z={hbt[2]:+.2f}")


def main() -> None:
    geo, anim, tex, glow = build_deus_ex_machina()
    (GEO_DIR / "library_deus_ex_machina.geo.json").write_text(json.dumps(geo, indent=2), encoding="utf-8")
    (ANIM_DIR / "library_deus_ex_machina.animation.json").write_text(json.dumps(anim, indent=2), encoding="utf-8")
    tex.save(TEX_DIR / "library_deus_ex_machina.png")
    glow.save(TEX_DIR / "library_deus_ex_machina_glow.png")

    xs, ys, zs = [], [], []
    for b in geo["minecraft:geometry"][0]["bones"]:
        for c in b.get("cubes", []):
            ox, oy, oz = c["origin"]; sx, sy, sz = c["size"]
            xs += [ox, ox + sx]; ys += [oy, oy + sy]; zs += [oz, oz + sz]
    print(f"Deus geo bounds: X[{min(xs):.1f}..{max(xs):.1f}] ({(max(xs)-min(xs))/16:.2f}b) "
          f"Y[{min(ys):.1f}..{max(ys):.1f}] ({(max(ys)-min(ys))/16:.2f}b) "
          f"Z[{min(zs):.1f}..{max(zs):.1f}] ({(max(zs)-min(zs))/16:.2f}b)")

    idle_clip = anim["animations"]["animation.library_deus_ex_machina.idle"]
    print_contact_report(geo, idle_clip, 0.0)

    arr = np.array(tex.convert("RGBA"))
    glow_arr = np.array(glow.convert("RGBA"))

    views = Image.new("RGB", (1290, 778), (8, 11, 24))
    view_specs = [
        ("Front", 0, 8, 6.2, 24, 0),
        ("Side (broom profile)", -90, 4, 5.4, 23, 2),
        ("Back (halo & hair)", 180, 10, 6.2, 26, 0),
        ("3/4 Hero Iso", -32, 16, 5.8, 24, 0),
        ("Face & Hair Close-Up", -10, 4, 13.0, 36.5, -1),
        ("Side-Saddle & Hands", 56, 18, 6.8, 17, -1),
    ]
    for i, (lbl, yaw, pitch, zm, ty, tz) in enumerate(view_specs):
        img = render_view(geo, arr, glow_arr, idle_clip, 0.0,
                          yaw, pitch, (420, 380), lbl, ty=ty, tz=tz, zoom=zm)
        views.paste(img, ((i % 3) * 428 + 4, (i // 3) * 388 + 4))
    views.save(ARTIFACT_DIR / "deus_ex_machina_views.png")

    poses = Image.new("RGB", (1290, 778), (8, 11, 24))
    pose_specs = [
        ("Hover Idle", "idle", 0.0, -28, 12, 6.0),
        ("Flight", "fly", 0.6, -58, 12, 5.6),
        ("Arcane Array", "attack_arcane_array", 0.8, -24, 10, 5.8),
        ("Orbital Beam", "attack_orbital_beam", 1.3, -34, 12, 5.6),
        ("Summon Command", "attack_summon_minions", 0.9, -22, 8, 5.8),
        ("Clockwork Judgment", "attack_clockwork_judgment", 1.4, -38, 14, 5.4),
    ]
    for i, (lbl, cl, tt, yaw, pitch, zm) in enumerate(pose_specs):
        img = render_view(geo, arr, glow_arr, anim["animations"][f"animation.library_deus_ex_machina.{cl}"], tt,
                          yaw, pitch, (420, 380), lbl, ty=25, tz=1, zoom=zm)
        poses.paste(img, ((i % 3) * 428 + 4, (i // 3) * 388 + 4))
    poses.save(ARTIFACT_DIR / "deus_ex_machina_poses.png")
    print("Wrote refined library_deus_ex_machina assets and previews!")


if __name__ == "__main__":
    main()
