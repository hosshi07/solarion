#!/usr/bin/env python3
"""Generate Gitogremitok's overhauled ~4-block-tall sculpted armor .geo.json model,
subdued pale-blue flame textures, 12-frame drifting & twinkling cosmic blade starlight overlays,
and a comprehensive UV-textured preview sheet (Front/Side/Back/Attack + 4-block scale ruler + sword close-up).

Does NOT modify starman or outer_fish assets.
"""
from __future__ import annotations

import json
import math
import random
from pathlib import Path
from typing import Any, Callable

import numpy as np
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src/main/resources/assets/solarion"
MOD_ENT = ASSETS / "models/entity"
TEX_ENT = ASSETS / "textures/entity"
PREV_BUILD = ROOT / "build/astral_cavern_previews"
PREV_ART = Path(r"C:\Users\hosshi\.gemini\antigravity\brain\9d24963a-da7b-4077-93d2-353cf25f61cc\astral_cavern_previews")

for d in (MOD_ENT, TEX_ENT, PREV_BUILD, PREV_ART):
    d.mkdir(parents=True, exist_ok=True)


def clamp(v: float, lo: float = 0.0, hi: float = 255.0) -> int:
    return int(max(lo, min(hi, round(v))))


def lerp_rgb(a: tuple[int, int, int], b: tuple[int, int, int], t: float) -> tuple[int, int, int]:
    t = max(0.0, min(1.0, t))
    return (
        clamp(a[0] + (b[0] - a[0]) * t),
        clamp(a[1] + (b[1] - a[1]) * t),
        clamp(a[2] + (b[2] - a[2]) * t),
    )


def rgba(c: tuple[int, int, int], a: int = 255) -> tuple[int, int, int, int]:
    return (c[0], c[1], c[2], clamp(a))


def load_font(size: int) -> ImageFont.ImageFont:
    for fp in (
        "C:/Windows/Fonts/meiryo.ttc",
        "C:/Windows/Fonts/YuGothM.ttc",
        "C:/Windows/Fonts/msgothic.ttc",
        "C:/Windows/Fonts/arial.ttf",
    ):
        if Path(fp).exists():
            try:
                return ImageFont.truetype(fp, size)
            except OSError:
                pass
    return ImageFont.load_default()


def noise2d(x: float, y: float, seed: int = 0) -> float:
    return (
        math.sin(x * 0.71 + y * 0.43 + seed * 1.7) * 0.45
        + math.cos(x * 0.39 - y * 0.87 + seed * 2.3) * 0.35
        + math.sin((x + y) * 1.21 + seed * 0.9) * 0.20
    ) * 0.5 + 0.5


# Subdued twilight navy steel & lowered-brightness pale-blue flame palettes
PAL = {
    "navy_plate":  ((10, 14, 28),   (22, 33, 66),   (44, 62, 108),  (82, 108, 152)),
    "navy_dark":   ((7, 10, 22),    (16, 24, 48),   (32, 46, 82),   (64, 86, 126)),
    "steel_trim":  ((26, 34, 52),   (54, 68, 96),   (92, 112, 144), (132, 152, 178)),
    "leather":     ((18, 16, 26),   (36, 30, 44),   (58, 48, 68),   (86, 72, 98)),
    "cape":        ((8, 12, 26),    (15, 22, 48),   (28, 42, 78),   (54, 78, 118)),
    "flame_dim":   ((22, 46, 78),   (36, 74, 116),  (54, 104, 148), (74, 134, 178)),
    "blade_void":  ((6, 9, 24),     (11, 18, 44),   (18, 30, 68),   (58, 86, 126)),
}


class UVPacker:
    def __init__(self, width: int = 256, height: int = 256):
        self.w = width
        self.h = height
        self.x = 1
        self.y = 1
        self.row_h = 0

    def alloc(self, bw: float, bh: float, bd: float) -> tuple[int, int]:
        wi = max(1, int(math.ceil(bw)))
        hi = max(1, int(math.ceil(bh)))
        di = max(1, int(math.ceil(bd)))
        rw = 2 * (wi + di)
        rh = hi + di
        if self.x + rw + 1 > self.w:
            self.x = 1
            self.y += self.row_h + 1
            self.row_h = 0
        if self.y + rh + 1 > self.h:
            raise RuntimeError(f"UV atlas overflow ({self.w}x{self.h}) while packing {rw}x{rh}")
        u, v = self.x, self.y
        self.x += rw + 1
        self.row_h = max(self.row_h, rh)
        return u, v


def face_rects(u: int, v: int, w: float, h: float, d_len: float) -> list[tuple[str, int, int, int, int, float]]:
    wi = max(1, int(math.ceil(w)))
    hi = max(1, int(math.ceil(h)))
    di = max(1, int(math.ceil(d_len)))
    return [
        ("up",    u + di,          v,      wi, di, 1.08),
        ("down",  u + di + wi,     v,      wi, di, 0.72),
        ("right", u,               v + di, di, hi, 0.88),
        ("front", u + di,          v + di, wi, hi, 1.02),
        ("left",  u + di + wi,     v + di, di, hi, 0.92),
        ("back",  u + 2 * di + wi, v + di, wi, hi, 0.80),
    ]


class GitogremitokBuilder:
    def __init__(self, tex_w: int = 256, tex_h: int = 256):
        self.tex_w = tex_w
        self.tex_h = tex_h
        self.packer = UVPacker(tex_w, tex_h)
        self.base = Image.new("RGBA", (tex_w, tex_h), (0, 0, 0, 0))
        self.glow = Image.new("RGBA", (tex_w, tex_h), (0, 0, 0, 0))
        self.blade_uv_rects: list[tuple[int, int, int, int, str]] = []
        self.parts: list[dict[str, Any]] = []
        self._part_map: dict[str, dict[str, Any]] = {}
        self._seed = 1

    def part(self, name: str, pivot: tuple[float, float, float], parent: str | None = None) -> "GitogremitokBuilder":
        p: dict[str, Any] = {
            "name": name,
            "pivot": [round(pivot[0], 3), round(pivot[1], 3), round(pivot[2], 3)],
            "boxes": [],
        }
        if parent:
            p["parent"] = parent
        self.parts.append(p)
        self._part_map[name] = p
        return self

    def box(
        self,
        part_name: str,
        origin: tuple[float, float, float],
        size: tuple[float, float, float],
        tone: str,
        mode: str = "plate",
        rotation: tuple[tuple[float, float, float], str, float] | None = None,
        is_blade_star: bool = False,
    ) -> "GitogremitokBuilder":
        ox, oy, oz = origin
        sx, sy, sz = size
        u, v = self.packer.alloc(sx, sy, sz)
        self._paint_box(u, v, sx, sy, sz, tone, mode, self._seed, is_blade_star)
        self._seed += 1
        bx: dict[str, Any] = {
            "origin": [round(ox, 3), round(oy, 3), round(oz, 3)],
            "size": [round(sx, 3), round(sy, 3), round(sz, 3)],
            "uv": [u, v],
            "tone": tone,
        }
        if rotation is not None:
            rp, axis, deg = rotation
            bx["rotation"] = [[round(rp[0], 3), round(rp[1], 3), round(rp[2], 3)], axis, round(deg, 2)]
        self._part_map[part_name]["boxes"].append(bx)
        return self

    def _paint_box(
        self, u: int, v: int, w: float, h: float, d_len: float,
        tone: str, mode: str, seed: int, is_blade_star: bool,
    ) -> None:
        p0, p1, p2, p3 = PAL[tone]
        for fname, x0, y0, fw, fh, shade in face_rects(u, v, w, h, d_len):
            if is_blade_star:
                self.blade_uv_rects.append((x0, y0, fw, fh, fname))
            for ly in range(fh):
                for lx in range(fw):
                    px, py = x0 + lx, y0 + ly
                    if px >= self.tex_w or py >= self.tex_h:
                        continue
                    n = noise2d(lx + seed * 0.7, ly + seed * 1.1, seed)
                    edge = (lx == 0 or ly == 0 or lx == fw - 1 or ly == fh - 1)
                    top_rim = (ly == 0 and fh >= 3)
                    bot_rim = (ly == fh - 1 and fh >= 3)

                    c = lerp_rgb(p0, p2, 0.22 + n * 0.62)
                    gc: tuple[int, int, int, int] | None = None

                    if mode == "plate":
                        if edge and fw >= 3 and fh >= 3:
                            c = p0
                        elif (lx == 1 or ly == 1) and fw >= 4 and fh >= 4:
                            c = lerp_rgb(c, p3, 0.45)
                        elif bot_rim:
                            c = lerp_rgb(c, p0, 0.40)
                        # Fine etched rivets & seam lines
                        if fw >= 5 and fh >= 5:
                            if (lx in (1, fw - 2) and ly in (1, fh - 2)):
                                c = PAL["steel_trim"][2]
                            elif ly == fh // 2 and lx % 3 != 0 and seed % 2 == 0:
                                c = lerp_rgb(c, p0, 0.38)
                            # Subtle muted cerulean engraving inlay (restrained brightness!)
                            elif (lx == fw // 2 and 2 <= ly <= fh - 3) and seed % 3 == 0:
                                c = lerp_rgb(c, PAL["flame_dim"][1], 0.55)
                                gc = rgba(PAL["flame_dim"][1], 95)

                    elif mode == "trim":
                        if edge:
                            c = p0
                        elif top_rim:
                            c = p3
                        elif fw >= 4 and fh >= 4 and lx % 3 == 0 and ly in (1, fh - 2):
                            c = p3

                    elif mode == "visor":
                        if fname == "front" and fw >= 6 and fh >= 6:
                            ey = fh // 2
                            if ly == ey and 1 <= lx <= fw - 2:
                                c = PAL["flame_dim"][3]
                                gc = rgba(PAL["flame_dim"][2], 175)
                            elif ly == ey - 1 and 1 <= lx <= fw - 2:
                                c = p0
                            elif ly == ey + 1 and lx in (fw // 2 - 1, fw // 2):
                                c = PAL["flame_dim"][2]
                                gc = rgba(PAL["flame_dim"][1], 140)
                            elif edge:
                                c = p0
                        elif edge and fw >= 3 and fh >= 3:
                            c = p0

                    elif mode == "flame_dim":
                        # Significantly lowered brightness — cold muted twilight cerulean fire!
                        t = 1.0 - (ly / max(1, fh - 1))
                        c = lerp_rgb(PAL["flame_dim"][0], PAL["flame_dim"][3], 0.15 + t * 0.72 + (n - 0.5) * 0.25)
                        gc = rgba(lerp_rgb(PAL["flame_dim"][0], PAL["flame_dim"][2], 0.25 + t * 0.65), 145)

                    elif mode == "core_dim":
                        r_d = math.hypot((lx + 0.5) / max(1, fw) - 0.5, (ly + 0.5) / max(1, fh) - 0.5)
                        t = max(0.0, 1.0 - r_d * 1.9)
                        c = lerp_rgb(PAL["flame_dim"][0], PAL["flame_dim"][3], t)
                        gc = rgba(lerp_rgb(PAL["flame_dim"][1], PAL["flame_dim"][3], t), int(115 + 55 * t))

                    elif mode == "cape":
                        t = ly / max(1, fh - 1)
                        c = lerp_rgb(PAL["cape"][0], PAL["cape"][2], 0.25 + t * 0.45 + n * 0.28)
                        if lx in (0, fw - 1) or ly == fh - 1:
                            c = PAL["steel_trim"][1]
                        if (lx in (1, fw - 2)) and ly % 4 == 0:
                            gc = rgba(PAL["flame_dim"][1], 90)

                    elif mode == "blade_cosmic":
                        # Deep dark midnight indigo base; ZERO static glow pixels (animated layer handles stars!)
                        swirl = math.sin(lx * 0.28 + ly * 0.22 + seed) * 0.5 + 0.5
                        c = lerp_rgb(PAL["blade_void"][0], PAL["blade_void"][2], swirl * 0.72 + n * 0.28)
                        # Keen beveled dark-steel edges along top/bottom of vertical blade face
                        if fname in ("right", "left") and (ly == 0 or ly == fh - 1):
                            c = PAL["steel_trim"][2]
                        elif fname in ("up", "down"):
                            c = lerp_rgb(PAL["steel_trim"][1], PAL["steel_trim"][2], 0.55)
                        gc = None

                    elif mode == "leather":
                        if ly % 2 == 0:
                            c = lerp_rgb(p0, p1, 0.5 + n * 0.4)
                        else:
                            c = lerp_rgb(p1, p2, 0.45 + n * 0.45)

                    c = (clamp(c[0] * shade), clamp(c[1] * shade), clamp(c[2] * shade))
                    self.base.putpixel((px, py), rgba(c))
                    if gc is not None and not is_blade_star:
                        self.glow.putpixel((px, py), gc)


def build_gitogremitok() -> tuple[dict[str, Any], list[tuple[int, int, int, int, str]]]:
    """Build towering 48.5px (4.00 blocks tall @ scale 1.32f!) knight with vertical colossal greatsword."""
    g = GitogremitokBuilder(256, 256)

    # Feet sit firmly at Y = 24.0; hip pivot Y = 4.0 (20px legs); torso 18px (-14..+4); head 10.5px (-24.5..-14)
    # Total to helm crown = 48.5px -> 48.5/16 * 1.32 = 4.00 blocks! (+ crest = ~4.42 blocks)
    g.part("body", (0.0, 4.0, 0.0))
    g.part("head", (0.0, -18.5, 0.0), "body")
    g.part("cape", (0.0, -17.5, 5.2), "body")
    g.part("right_arm", (-9.0, -15.5, 0.0), "body")
    g.part("left_arm", (9.0, -15.5, 0.0), "body")
    g.part("right_leg", (-4.4, 4.0, 0.0))
    g.part("left_leg", (4.4, 4.0, 0.0))
    # Dedicated articulated greatsword bones attached directly to right gauntlet hand!
    g.part("sword_hilt", (-3.8, 16.5, -1.8), "right_arm")
    g.part("sword_blade", (0.0, 0.0, -10.0), "sword_hilt")

    # ── TORSO (Sculpted multi-plate cuirass + caged subdued core + abdominal lames + 4 tassets + back spine) ──
    g.box("body", (-8.0, -18.0, -4.6), (16.0, 18.0, 9.2), "navy_dark", "plate")
    # Sculpted left/right beveled pectoral chest armor plates
    g.box("body", (-8.4, -17.2, -5.6), (6.4, 9.0, 1.4), "navy_plate", "plate")
    g.box("body", (2.0, -17.2, -5.6), (6.4, 9.0, 1.4), "navy_plate", "plate")
    # Raised gorget / collar frame
    g.box("body", (-5.8, -19.2, -5.2), (11.6, 2.0, 10.4), "steel_trim", "trim")
    # Recessed caged subdued pale-blue astral core + vertical rib bars
    g.box("body", (-2.6, -15.8, -5.1), (5.2, 6.8, 0.8), "flame_dim", "core_dim")
    g.box("body", (-0.6, -16.2, -5.65), (1.2, 7.6, 0.9), "steel_trim", "trim")
    g.box("body", (-2.8, -12.6, -5.65), (5.6, 1.0, 0.9), "steel_trim", "trim")
    # 3 stepped articulated abdominal lames
    for i, ly in enumerate((-8.2, -5.6, -3.0)):
        w_l = 13.8 - i * 0.8
        g.box("body", (-w_l / 2, ly, -5.0 + i * 0.12), (w_l, 2.2, 1.0), "navy_plate", "plate")
    # Heavy ornate knight belt & buckle
    g.box("body", (-8.6, -0.6, -5.2), (17.2, 2.8, 10.4), "steel_trim", "trim")
    g.box("body", (-2.4, -1.0, -5.7), (4.8, 3.6, 1.0), "steel_trim", "trim")
    g.box("body", (-1.1, 0.1, -6.0), (2.2, 1.4, 0.5), "flame_dim", "core_dim")
    # 4 distinct overlapping armored waist tassets (front-L, front-R, side-L, side-R)
    g.box("body", (-7.8, 2.0, -5.4), (6.4, 7.2, 1.2), "navy_plate", "plate", ((-4.6, 2.0, -4.8), "x", -8))
    g.box("body", (1.4, 2.0, -5.4), (6.4, 7.2, 1.2), "navy_plate", "plate", ((4.6, 2.0, -4.8), "x", -8))
    g.box("body", (-9.2, 1.8, -4.0), (1.4, 7.8, 8.0), "navy_plate", "plate", ((-8.6, 1.8, 0.0), "z", 8))
    g.box("body", (7.8, 1.8, -4.0), (1.4, 7.8, 8.0), "navy_plate", "plate", ((8.6, 1.8, 0.0), "z", -8))
    # Back armor: dorsal spine ridge + twin shoulder-blade exhaust vents (rich silhouette from behind!)
    g.box("body", (-1.5, -17.2, 4.4), (3.0, 16.0, 1.6), "steel_trim", "trim")
    for sx in (-6.6, 2.6):
        g.box("body", (sx, -16.8, 4.5), (4.0, 8.8, 1.5), "navy_plate", "plate")
        g.box("body", (sx + 0.8, -15.6, 5.2), (2.4, 3.2, 0.9), "flame_dim", "flame_dim")

    # ── HEAD (Faceted great helm, brow visor, cheek guards, swept 3-part horns, 3-tier dim flame crest) ──
    g.box("head", (-5.2, -10.5, -5.2), (10.4, 10.5, 10.4), "navy_plate", "visor")
    # Faceted brow overhang & ridge
    g.box("head", (-5.7, -7.2, -6.0), (11.4, 1.8, 2.2), "steel_trim", "trim")
    g.box("head", (-1.0, -10.8, -5.8), (2.0, 5.4, 1.2), "steel_trim", "trim")
    # Sculpted cheek guards
    g.box("head", (-5.8, -4.8, -5.6), (2.4, 5.2, 5.4), "navy_dark", "plate")
    g.box("head", (3.4, -4.8, -5.6), (2.4, 5.2, 5.4), "navy_dark", "plate")
    # 3-segment swept knight horns (left & right)
    for sign in (-1, 1):
        hx = sign * 5.2
        g.box("head", (hx - 1.2 if sign < 0 else hx - 1.0, -11.2, -1.6), (2.2, 3.4, 2.6), "steel_trim", "trim", ((hx, -8.5, 0.0), "z", sign * 24))
        g.box("head", (hx + sign * 1.4 - 1.0, -14.2, -0.8), (2.0, 3.6, 2.2), "navy_plate", "plate", ((hx + sign * 1.2, -11.5, 0.2), "z", sign * 14))
        g.box("head", (hx + sign * 2.4 - 0.8, -17.0, 0.2), (1.6, 3.4, 1.8), "flame_dim", "flame_dim", ((hx + sign * 2.2, -14.2, 0.8), "z", sign * 8))
    # 3-tier tapered subdued pale-blue flame helm crest
    g.box("head", (-1.2, -13.2, -4.2), (2.4, 2.8, 9.6), "flame_dim", "flame_dim")
    g.box("head", (-0.8, -15.8, -2.0), (1.6, 2.8, 8.2), "flame_dim", "flame_dim")
    g.box("head", (-0.5, -18.0, 0.6), (1.0, 2.4, 6.0), "flame_dim", "flame_dim")

    # ── CAPE (Split heraldic mantle drapes leaving detailed dorsal spine & back vents visible!) ──
    g.box("cape", (-8.8, 0.0, 0.2), (5.8, 25.0, 1.3), "cape", "cape")
    g.box("cape", (3.0, 0.0, 0.2), (5.8, 25.0, 1.3), "cape", "cape")
    g.box("cape", (-3.2, 16.5, 0.35), (6.4, 10.5, 1.1), "navy_dark", "cape")
    g.box("cape", (-8.2, 0.0, -0.1), (16.4, 4.2, 1.6), "steel_trim", "trim")

    # ── ARMS (3-tier layered pauldrons, elbow couters, fluted vambraces, gauntlets, dim flame plumes) ──
    for side_name, sign in (("right_arm", -1), ("left_arm", 1)):
        ax0 = -7.0 if sign < 0 else 0.0
        # Rerebrace & fluted vambrace
        g.box(side_name, (ax0 + 0.5, -1.5, -3.5), (6.0, 9.5, 7.0), "navy_dark", "plate")
        g.box(side_name, (ax0 + 0.1, 7.8, -3.9), (6.8, 8.4, 7.8), "navy_plate", "plate")
        # Elbow couter (joint armor cop with outer fin)
        g.box(side_name, (ax0 - 0.5 if sign < 0 else ax0 + 0.2, 5.8, -4.3), (7.3, 3.0, 8.6), "steel_trim", "trim")
        # Heavy armored gauntlet & knuckle guard
        g.box(side_name, (ax0 - 0.2, 15.0, -4.2), (7.4, 4.4, 8.4), "steel_trim", "trim")
        # 3-tier overlapping layered pauldron
        px_base = -8.8 if sign < 0 else -0.8
        g.box(side_name, (px_base, -4.6, -4.8), (9.6, 3.6, 9.6), "steel_trim", "trim")
        g.box(side_name, (px_base + (0.6 if sign < 0 else 0.0), -1.2, -4.5), (9.0, 3.0, 9.0), "navy_plate", "plate")
        g.box(side_name, (px_base + (1.2 if sign < 0 else 0.0), 1.6, -4.2), (8.4, 2.4, 8.4), "navy_dark", "plate")
        # Raised inner collar flange
        fx = -1.6 if sign < 0 else 0.2
        g.box(side_name, (fx, -6.8, -4.2), (1.4, 2.6, 8.4), "steel_trim", "trim")
        # 3-tier tapered subdued pale-blue flame plume rising off pauldron
        pl_x = -6.8 if sign < 0 else 1.4
        g.box(side_name, (pl_x, -7.2, -2.6), (5.4, 2.8, 5.2), "flame_dim", "flame_dim")
        g.box(side_name, (pl_x + 0.9, -10.0, -1.5), (3.6, 3.0, 3.6), "flame_dim", "flame_dim")
        g.box(side_name, (pl_x + 1.7, -12.4, -0.5), (2.0, 2.6, 2.2), "flame_dim", "flame_dim")

    # ── LEGS (Thigh cuisses, protruding knee poleyns, fluted shin greaves, armored sabatons) ──
    for leg_name in ("right_leg", "left_leg"):
        # Thigh cuisse
        g.box(leg_name, (-3.6, 0.0, -3.6), (7.2, 9.5, 7.2), "navy_dark", "plate")
        # Protruding knee poleyn with side flanges
        g.box(leg_name, (-4.1, 7.8, -4.5), (8.2, 3.6, 8.6), "steel_trim", "trim")
        # Fluted shin greave
        g.box(leg_name, (-3.9, 10.8, -3.9), (7.8, 6.8, 7.8), "navy_plate", "plate")
        # Armored sabaton (extended steel toe cap + heel guard)
        g.box(leg_name, (-4.0, 16.8, -5.8), (8.0, 3.2, 10.2), "steel_trim", "trim")

    # ── COLOSSAL VERTICAL 3D GREATSWORD (Edge-on vertical: thin X, TALL Y, LONG -Z!) ──
    # Local origin of sword_hilt = gauntlet grip center
    # Counterweight faceted pommel + subdued cerulean gem
    g.box("sword_hilt", (-1.5, -2.0, 7.6), (3.0, 4.0, 3.4), "steel_trim", "trim")
    g.box("sword_hilt", (-1.0, -1.2, 10.8), (2.0, 2.4, 1.8), "flame_dim", "core_dim")
    # Leather-and-steel ribbed two-handed grip
    g.box("sword_hilt", (-1.1, -1.3, -6.4), (2.2, 2.6, 14.2), "leather", "leather")
    g.box("sword_hilt", (-1.35, -1.55, 2.2), (2.7, 3.1, 1.2), "steel_trim", "trim")
    g.box("sword_hilt", (-1.35, -1.55, -2.2), (2.7, 3.1, 1.2), "steel_trim", "trim")
    # Grand vertical winged/horned steel crossguard (spanned along Y!)
    g.box("sword_hilt", (-2.0, -4.8, -9.8), (4.0, 9.6, 3.6), "steel_trim", "trim")
    g.box("sword_hilt", (-2.3, -2.0, -9.4), (4.6, 4.0, 2.8), "flame_dim", "core_dim")
    # Upper & lower swept guard wings extending vertically & forward toward blade
    g.box("sword_hilt", (-1.5, -10.8, -11.4), (3.0, 6.4, 2.6), "steel_trim", "trim", ((0.0, -5.0, -9.0), "x", 22))
    g.box("sword_hilt", (-1.5, 4.4, -11.4), (3.0, 6.4, 2.6), "steel_trim", "trim", ((0.0, 5.0, -9.0), "x", -22))
    # Ornate ricasso clamping collar
    g.box("sword_hilt", (-1.6, -4.2, -11.6), (3.2, 8.4, 2.2), "navy_plate", "plate")

    # ── BLADE (ALL boxes strictly marked is_blade_star=True for animated starlight ONLY!) ──
    # Broad base blade section (thin X=2.0, TALL Y=7.4, length Z=16.0)
    g.box("sword_blade", (-1.0, -3.7, -16.0), (2.0, 7.4, 16.0), "blade_void", "blade_cosmic", is_blade_star=True)
    # Sculpted mid blade stepping slightly narrower (thin X=1.8, TALL Y=6.6, length Z=16.0)
    g.box("sword_blade", (-0.9, -3.3, -32.0), (1.8, 6.6, 16.0), "blade_void", "blade_cosmic", is_blade_star=True)
    # Raised central fuller ridge running down both flat faces (X=2.5, Y=2.4, length Z=34.0)
    g.box("sword_blade", (-1.25, -1.2, -34.0), (2.5, 2.4, 34.0), "blade_void", "blade_cosmic", is_blade_star=True)
    # Upper tapering spear-point section
    g.box("sword_blade", (-0.8, -2.5, -39.0), (1.6, 5.0, 7.2), "blade_void", "blade_cosmic", is_blade_star=True)
    # Keen tip
    g.box("sword_blade", (-0.65, -1.4, -44.5), (1.3, 2.8, 5.8), "blade_void", "blade_cosmic", is_blade_star=True)

    geo = {"texture_size": [g.tex_w, g.tex_h], "parts": g.parts}
    (MOD_ENT / "gitogremitok.geo.json").write_text(json.dumps(geo, indent=2) + "\n", encoding="utf-8")
    g.base.save(TEX_ENT / "gitogremitok.png")
    g.glow.save(TEX_ENT / "gitogremitok_glow.png")
    return geo, g.blade_uv_rects


def make_blade_starlight_frames(blade_uv_rects: list[tuple[int, int, int, int, str]], num_frames: int = 12) -> list[Image.Image]:
    """Generate 12 seamless looping 256x256 RGBA starlight overlays STRICTLY masked to sword_blade UVs!
    Stars slowly drift along the blade length and twinkle smoothly with independent sinusoidal phases.
    """
    frames: list[Image.Image] = []
    # Build deterministic star catalog & nebula knots per UV rect
    rng = random.Random(94021)
    rect_stars = []
    for x0, y0, fw, fh, fname in blade_uv_rects:
        count = max(3, int(round((fw * fh) / 14.0)))
        stars = []
        for _ in range(count):
            sx = rng.uniform(0.0, float(fw))
            sy = rng.uniform(0.0, float(fh))
            # Stars drift slowly along the blade's long axis (fh if side/up, usually fw or fh)
            drift_v = 1 if fh >= fw else 0
            speed = rng.choice((1.0, 1.0, 2.0))
            phase = rng.uniform(0.0, math.tau)
            tw_freq = rng.choice((1, 2, 2, 3))
            kind = rng.random()  # >0.82 cross glint, >0.45 pale blue star, else indigo spark
            stars.append((sx, sy, drift_v, speed, phase, tw_freq, kind))
        rect_stars.append((x0, y0, fw, fh, fname, stars))

    for fi in range(num_frames):
        t = fi / float(num_frames)  # 0..1 seamless loop
        ph = t * math.tau
        img = Image.new("RGBA", (256, 256), (0, 0, 0, 0))
        px = img.load()

        for x0, y0, fw, fh, fname, stars in rect_stars:
            # 1. Soft slow-drifting nebula shimmer across blade face
            for ly in range(fh):
                for lx in range(fw):
                    neb = (
                        math.sin(lx * 0.42 + ly * 0.24 - ph) * 0.50
                        + math.cos(ly * 0.31 - lx * 0.19 + ph) * 0.35
                        + math.sin((lx + ly) * 0.17 + ph) * 0.15
                    ) * 0.5 + 0.5
                    if neb > 0.52:
                        k = (neb - 0.52) / 0.48
                        nr = clamp(32 + k * 48)
                        ng = clamp(66 + k * 84)
                        nb = clamp(128 + k * 102)
                        na = clamp(k * 128)
                        px[x0 + lx, y0 + ly] = (nr, ng, nb, na)

            # 2. Drifting & twinkling crisp stars strictly inside this rect
            for sx, sy, drift_v, speed, sph, tw_freq, kind in stars:
                if drift_v:
                    cy = (sy + t * speed * fh) % fh
                    cx = sx
                else:
                    cx = (sx + t * speed * fw) % fw
                    cy = sy
                tw = 0.22 + 0.78 * (0.5 + 0.5 * math.sin(ph * tw_freq + sph))
                if tw < 0.30:
                    continue
                if kind > 0.80:
                    col_rgb = (210, 232, 255)
                elif kind > 0.42:
                    col_rgb = (130, 192, 245)
                else:
                    col_rgb = (178, 152, 240)
                alpha = clamp(tw * 255)
                ix = x0 + int(cx)
                iy = y0 + int(cy)
                if x0 <= ix < x0 + fw and y0 <= iy < y0 + fh:
                    px[ix, iy] = (col_rgb[0], col_rgb[1], col_rgb[2], alpha)
                # Subtle twinkling 4-point cross halo on bright stars
                if kind > 0.82 and tw > 0.68:
                    ha = clamp((tw - 0.55) * 260)
                    for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                        nx, ny = ix + dx, iy + dy
                        if x0 <= nx < x0 + fw and y0 <= ny < y0 + fh:
                            old = px[nx, ny]
                            px[nx, ny] = (
                                max(old[0], clamp(col_rgb[0] * 0.85)),
                                max(old[1], clamp(col_rgb[1] * 0.90)),
                                max(old[2], col_rgb[2]),
                                max(old[3], ha),
                            )

        img.save(TEX_ENT / f"gitogremitok_blade_stars_{fi}.png")
        frames.append(img)
    return frames


# ---------------------------------------------------------------------------
# UV-Textured 3D Software Renderer (Reads Real .geo.json & Textures!)
# ---------------------------------------------------------------------------
def rot_axis(p: tuple[float, float, float], piv: tuple[float, float, float], axis: str, deg: float) -> tuple[float, float, float]:
    if abs(deg) < 1e-6:
        return p
    a = math.radians(deg)
    ca, sa = math.cos(a), math.sin(a)
    x, y, z = p[0] - piv[0], p[1] - piv[1], p[2] - piv[2]
    if axis == "x":
        return (x + piv[0], y * ca - z * sa + piv[1], y * sa + z * ca + piv[2])
    if axis == "y":
        return (x * ca + z * sa + piv[0], y + piv[1], -x * sa + z * ca + piv[2])
    return (x * ca - y * sa + piv[0], x * sa + y * ca + piv[1], z + piv[2])


def geo_to_quads(
    geo: dict[str, Any],
    base_tex: Image.Image,
    glow_tex: Image.Image,
    star_tex: Image.Image | None = None,
    pose: dict[str, tuple[float, float, float]] | None = None,
    only_parts: set[str] | None = None,
) -> list[tuple[list[tuple[float, float, float]], Image.Image, bool]]:
    pose = pose or {}
    part_map = {p["name"]: p for p in geo["parts"]}
    comp = base_tex.copy()
    comp.alpha_composite(glow_tex)
    if star_tex is not None:
        comp.alpha_composite(star_tex)

    def apply_chain(pname: str, pt: tuple[float, float, float]) -> tuple[float, float, float]:
        chain = []
        cur = pname
        while cur:
            chain.append(cur)
            cur = part_map[cur].get("parent")
        px, py, pz = pt
        for name in chain:
            p = part_map[name]
            pvx, pvy, pvz = p["pivot"]
            rx, ry, rz = pose.get(name, (0.0, 0.0, 0.0))
            lx, ly, lz = rot_axis((px, py, pz), (0.0, 0.0, 0.0), "z", rz)
            lx, ly, lz = rot_axis((lx, ly, lz), (0.0, 0.0, 0.0), "y", ry)
            lx, ly, lz = rot_axis((lx, ly, lz), (0.0, 0.0, 0.0), "x", rx)
            px, py, pz = lx + pvx, ly + pvy, lz + pvz
        return (px, py, pz)

    quads = []
    for p in geo["parts"]:
        pname = p["name"]
        if only_parts is not None and pname not in only_parts:
            continue
        for bx in p["boxes"]:
            ox, oy, oz = bx["origin"]
            sx, sy, sz = bx["size"]
            u, v = bx["uv"]
            wi, hi, di = max(1, int(math.ceil(sx))), max(1, int(math.ceil(sy))), max(1, int(math.ceil(sz)))
            x0, y0, z0 = ox, oy, oz
            x1, y1, z1 = ox + sx, oy + sy, oz + sz
            rot = bx.get("rotation")

            def xf(pt: tuple[float, float, float]) -> tuple[float, float, float]:
                if rot:
                    rp, ax, deg = rot
                    pt = rot_axis(pt, tuple(rp), ax, deg)
                return apply_chain(pname, pt)

            face_defs = [
                ([(x0, y0, z0), (x1, y0, z0), (x1, y1, z0), (x0, y1, z0)], (u + di, v + di, wi, hi)),
                ([(x1, y0, z1), (x0, y0, z1), (x0, y1, z1), (x1, y1, z1)], (u + 2 * di + wi, v + di, wi, hi)),
                ([(x0, y0, z1), (x0, y0, z0), (x0, y1, z0), (x0, y1, z1)], (u, v + di, di, hi)),
                ([(x1, y0, z0), (x1, y0, z1), (x1, y1, z1), (x1, y1, z0)], (u + di + wi, v + di, di, hi)),
                ([(x0, y0, z1), (x1, y0, z1), (x1, y0, z0), (x0, y0, z0)], (u + di, v, wi, di)),
                ([(x0, y1, z0), (x1, y1, z0), (x1, y1, z1), (x0, y1, z1)], (u + di + wi, v, wi, di)),
            ]
            for pts, (fu, fv, fw, fh) in face_defs:
                patch = comp.crop((fu, fv, min(comp.width, fu + fw), min(comp.height, fv + fh)))
                gp = glow_tex.crop((fu, fv, min(glow_tex.width, fu + fw), min(glow_tex.height, fv + fh)))
                sp = star_tex.crop((fu, fv, min(star_tex.width, fu + fw), min(star_tex.height, fv + fh))) if star_tex else None
                is_glow = (np.any(np.asarray(gp)[..., 3] > 20) if gp.width and gp.height else False) or (
                    sp is not None and sp.width and sp.height and np.any(np.asarray(sp)[..., 3] > 20)
                )
                quads.append(([xf(pt) for pt in pts], patch, bool(is_glow)))
    return quads


def render_quads(
    canvas: Image.Image,
    quads: list[tuple[list[tuple[float, float, float]], Image.Image, bool]],
    cx: float, cy: float, scale: float, yaw_deg: float, pitch_deg: float = 8.0,
) -> None:
    yaw, pitch = math.radians(yaw_deg), math.radians(pitch_deg)
    cyw, syw = math.cos(yaw), math.sin(yaw)
    cp, sp = math.cos(pitch), math.sin(pitch)

    def proj(p: tuple[float, float, float]) -> tuple[float, float, float]:
        x, y, z = p
        xr = x * cyw + z * syw
        zr = -x * syw + z * cyw
        yr = y * cp - zr * sp
        zf = y * sp + zr * cp
        return (cx + xr * scale, cy + yr * scale, zf)

    lx, ly, lz = -0.36, -0.78, -0.50
    ll = math.sqrt(lx * lx + ly * ly + lz * lz)
    lx, ly, lz = lx / ll, ly / ll, lz / ll

    draw_list = []
    for pts3, patch, is_glow in quads:
        pts2 = [proj(p) for p in pts3]
        depth = sum(p[2] for p in pts2) / 4.0
        ax, ay, az = pts3[1][0] - pts3[0][0], pts3[1][1] - pts3[0][1], pts3[1][2] - pts3[0][2]
        bx, by, bz = pts3[2][0] - pts3[0][0], pts3[2][1] - pts3[0][1], pts3[2][2] - pts3[0][2]
        nx, ny, nz = ay * bz - az * by, az * bx - ax * bz, ax * by - ay * bx
        nl = math.sqrt(nx * nx + ny * ny + nz * nz)
        if nl > 1e-6:
            nx, ny, nz = nx / nl, ny / nl, nz / nl
        dot = abs(nx * lx + ny * ly + nz * lz)
        shade = 1.06 if is_glow else (0.58 + 0.50 * dot)
        draw_list.append((depth, pts2, patch, shade, is_glow))

    draw_list.sort(key=lambda item: -item[0])
    d = ImageDraw.Draw(canvas)
    W, H = canvas.size
    for _, pts2, patch, shade, is_glow in draw_list:
        p0, p1, p2, p3 = pts2
        if max(p[0] for p in pts2) < 0 or min(p[0] for p in pts2) >= W or max(p[1] for p in pts2) < 0 or min(p[1] for p in pts2) >= H:
            continue
        pw, ph = patch.size
        if pw <= 0 or ph <= 0:
            continue
        su = min(pw, max(1, int(math.ceil(math.hypot(p1[0] - p0[0], p1[1] - p0[1]) / 1.8))))
        sv = min(ph, max(1, int(math.ceil(math.hypot(p3[0] - p0[0], p3[1] - p0[1]) / 1.8))))
        arr = patch.load()

        def bilerp(u: float, v: float) -> tuple[float, float]:
            tx = (1 - u) * p0[0] + u * p1[0]
            ty = (1 - u) * p0[1] + u * p1[1]
            bx = (1 - u) * p3[0] + u * p2[0]
            by = (1 - u) * p3[1] + u * p2[1]
            return ((1 - v) * tx + v * bx, (1 - v) * ty + v * by)

        for iv in range(sv):
            v0, v1 = iv / sv, (iv + 1) / sv
            py_i = min(ph - 1, int(((iv + 0.5) / sv) * ph))
            for iu in range(su):
                u0, u1 = iu / su, (iu + 1) / su
                px_i = min(pw - 1, int(((iu + 0.5) / su) * pw))
                col = arr[px_i, py_i]
                if col[3] <= 18:
                    continue
                fc = (clamp(col[0] * shade), clamp(col[1] * shade), clamp(col[2] * shade), 255)
                d.polygon([bilerp(u0, v0), bilerp(u1, v0), bilerp(u1, v1), bilerp(u0, v1)], fill=fc)
        ec = (120, 178, 224, 100) if is_glow else (8, 10, 18, 155)
        d.line([(p0[0], p0[1]), (p1[0], p1[1]), (p2[0], p2[1]), (p3[0], p3[1]), (p0[0], p0[1])], fill=ec, width=1)


def render_preview(geo: dict[str, Any], star_frames: list[Image.Image], blade_uv_rects: list[tuple[int, int, int, int, str]]) -> None:
    canvas = Image.new("RGBA", (1520, 860), (9, 11, 22, 255))
    d = ImageDraw.Draw(canvas)
    for gx in range(0, 1520, 40):
        d.line((gx, 0, gx, 860), fill=(15, 19, 36, 255))
    for gy in range(0, 860, 40):
        d.line((0, gy, 1520, gy), fill=(15, 19, 36, 255))

    f_title = load_font(22)
    f_sub = load_font(13)
    f_sec = load_font(15)
    f_sm = load_font(12)

    d.rectangle((0, 0, 1520, 56), fill=(14, 18, 36, 255))
    d.line((0, 56, 1520, 56), fill=(74, 118, 168, 255), width=2)
    d.text((20, 8), "ギトグレミトック 改修プレビュー（約4ブロック身長 / 緻密鎧 / 低輝度水色炎 / 縦向き大剣＋星座点滅）", font=f_title, fill=(216, 232, 248, 255))
    d.text((20, 35), "Scale 1.32× (4.00 blocks to crown, ~4.42 blocks w/ crest) • Multi-plate navy steel • Subdued cerulean flame • Vertical cosmic greatsword w/ 12-frame blade starlight", font=f_sub, fill=(138, 164, 196, 255))

    base_tex = Image.open(TEX_ENT / "gitogremitok.png").convert("RGBA")
    glow_tex = Image.open(TEX_ENT / "gitogremitok_glow.png").convert("RGBA")

    # Top panel: Front / Side / Back / Attack + 4-block height ruler & 1.8-block player silhouette
    d.rounded_rectangle((20, 70, 1500, 515), radius=8, fill=(14, 17, 32, 245), outline=(64, 96, 144, 255), width=2)
    d.text((34, 78), "全身 3Dモデル（正面 / 横 / 背面 / 攻撃）＋ プレイヤー身長比較 (1.8B vs 4.0B+)", font=f_sec, fill=(212, 228, 248, 255))

    # Height ruler on left: 1 block = 16 geo units; Gitogremitok renders at 1.32× -> 4.04B to crown (~4.66B w/ crest)!
    geo_scale = 2.68
    mc_scale = geo_scale * 1.32  # exact 1.32x live render scale!
    px_per_block = 16.0 * geo_scale  # 42.88 px/block (unscaled world block!)
    ground_y = 468
    d.line((55, ground_y, 1465, ground_y), fill=(68, 92, 134, 180), width=2)
    for b in range(6):
        ry = int(round(ground_y - b * px_per_block))
        if ry < 105:
            continue
        d.line((55, ry, 1465, ry), fill=(36, 50, 82, 140), width=1)
        d.text((28, ry - 9), f"{b}B", font=f_sm, fill=(146, 174, 212, 255))

    # Draw 1.8-block player silhouette for TRUE scale comparison
    p_x = 128
    p_h = int(round(1.8 * px_per_block))
    p_w = int(round(0.6 * px_per_block))
    d.rectangle((p_x - p_w // 2, ground_y - p_h, p_x + p_w // 2, ground_y), fill=(52, 66, 92, 200), outline=(128, 162, 204, 255), width=2)
    d.text((p_x - 36, ground_y + 12), "Player (1.8B)", font=f_sm, fill=(164, 190, 224, 255))

    idle_pose = {"right_arm": (-18.0, 0.0, 6.0), "sword_hilt": (-26.0, 0.0, 0.0)}
    atk_pose = {"body": (12.0, -24.0, 0.0), "right_arm": (-108.0, -14.0, 14.0), "left_arm": (-48.0, 14.0, -10.0), "sword_hilt": (-24.0, 0.0, 0.0), "right_leg": (20.0, 0.0, 0.0), "left_leg": (-22.0, 0.0, 0.0)}

    center_y = ground_y - 24.0 * mc_scale  # exact feet at ground_y!
    views = [
        ("正面 Front", 320, 12.0, idle_pose),
        ("横 Side",    680, -88.0, idle_pose),
        ("背面 Back",  1020, 168.0, idle_pose),
        ("攻撃 Attack", 1320, -26.0, atk_pose),
    ]
    for label, vx, yaw, pose in views:
        q = geo_to_quads(geo, base_tex, glow_tex, star_frames[0], pose=pose)
        render_quads(canvas, q, vx, center_y, mc_scale, yaw, 6.0)
        d.text((vx - 40, ground_y + 12), label, font=f_sm, fill=(168, 194, 226, 255))

    # Bottom-left panel: Vertical 3D Greatsword close-up (Broad Side / Edge / 3/4) — FULL length fits cleanly!
    d.rounded_rectangle((20, 535, 860, 840), radius=8, fill=(14, 17, 32, 245), outline=(64, 96, 144, 255), width=2)
    d.text((34, 543), "大剣 3Dクローズアップ（縦向き刀身・幅広面 / 刃先 / 斜め）", font=f_sec, fill=(212, 228, 248, 255))

    sword_pose = {"sword_hilt": (0.0, 0.0, 0.0)}
    sq_base = geo_to_quads(geo, base_tex, glow_tex, star_frames[3], pose=sword_pose, only_parts={"sword_hilt", "sword_blade"})
    # Re-center entire 66px greatsword (Z: +12.6 pommel .. -54.5 tip -> center Z=-21)
    def recenter(quads, dx=0.0, dy=0.0, dz=21.0):
        return [([(p[0] + dx, p[1] + dy, p[2] + dz) for p in q[0]], q[1], q[2]) for q in quads]
    sq_c = recenter(sq_base)
    sq_rot_vert = [([rot_axis(p, (0, 0, 0), "x", 90.0) for p in q[0]], q[1], q[2]) for q in sq_c]
    render_quads(canvas, sq_rot_vert, 195, 692, 3.25, 90.0, 4.0)
    d.text((135, 814), "刀身広面 (Broad Side)", font=f_sm, fill=(168, 194, 226, 255))

    render_quads(canvas, sq_rot_vert, 415, 692, 3.25, 0.0, 4.0)
    d.text((365, 814), "刃先・厚み (Edge)", font=f_sm, fill=(168, 194, 226, 255))

    render_quads(canvas, sq_rot_vert, 660, 692, 3.25, 52.0, 14.0)
    d.text((612, 814), "斜め (3/4 View)", font=f_sm, fill=(168, 194, 226, 255))

    # Bottom-right panel: 4 animated starlight frames of the BROAD blade face showing drift & twinkle!
    d.rounded_rectangle((880, 535, 1500, 840), radius=8, fill=(14, 17, 32, 245), outline=(64, 96, 144, 255), width=2)
    d.text((894, 543), "刀身 星光アニメーション（12フレーム循環のうち f0 / f3 / f6 / f9）", font=f_sec, fill=(212, 228, 248, 255))

    # Pick the largest broad SIDE face (right/left) of the blade!
    side_rects = [r for r in blade_uv_rects if r[4] in ("right", "left")]
    main_rect = max(side_rects, key=lambda r: r[2] * r[3])
    rx, ry, rw, rh, _ = main_rect
    for i, fi in enumerate((0, 3, 6, 9)):
        comp_f = base_tex.copy()
        comp_f.alpha_composite(star_frames[fi])
        # Rotate 90 deg so the long blade axis reads vertically in the preview strip!
        crop = comp_f.crop((rx, ry, rx + rw, ry + rh)).transpose(Image.Transpose.ROTATE_90).resize((88, 192), Image.Resampling.NEAREST)
        fx = 932 + i * 140
        fy = 596
        d.rounded_rectangle((fx - 3, fy - 3, fx + 91, fy + 195), radius=4, fill=(8, 10, 22), outline=(88, 134, 186), width=2)
        canvas.alpha_composite(crop, (fx, fy))
        d.text((fx + 22, fy + 206), f"Frame {fi}", font=f_sm, fill=(176, 206, 238, 255))

    for out_dir in (PREV_BUILD, PREV_ART):
        canvas.save(out_dir / "gitogremitok_preview.png")
    print(f"Saved gitogremitok_preview.png to {PREV_BUILD} and {PREV_ART}")


def main() -> None:
    geo, blade_uv_rects = build_gitogremitok()
    frames = make_blade_starlight_frames(blade_uv_rects, num_frames=12)
    render_preview(geo, frames, blade_uv_rects)
    print(f"Generated Gitogremitok model ({len(geo['parts'])} bones), subdued armor glow, and {len(frames)} blade starlight frames.")


if __name__ == "__main__":
    main()
